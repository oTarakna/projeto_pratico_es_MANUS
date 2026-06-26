package com.seupix.assisted.service;

import com.seupix.assisted.model.AssistedAccountLink;
import com.seupix.assisted.model.SuspiciousAlert;
import com.seupix.assisted.repository.AssistedAccountLinkRepository;
import com.seupix.assisted.repository.SuspiciousAlertRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Serviço de conta assistida do SeuPix.
 *
 * Implementa:
 * - US20: Configuração de notificações por valor mínimo (tutor)
 * - US21: Modo conta assistida (somente leitura)
 * - US22: Validação de acesso via link/código/QR Code
 * - US26: Envio de aviso de transação suspeita
 * - US28: Ativação do modo assistido (idoso)
 * - US29: Adição de responsável
 * - US30: Remoção de responsável
 * - US31: Configuração de níveis de acesso
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AssistedAccountService {

    private final AssistedAccountLinkRepository linkRepository;
    private final SuspiciousAlertRepository alertRepository;
    private final RabbitTemplate rabbitTemplate;

    /** Duração do link temporário em minutos (US29 CA2) */
    private static final int LINK_EXPIRY_MINUTES = 15;

    /** Intervalo mínimo entre avisos duplicados em minutos (US26 RN5) */
    private static final int DUPLICATE_ALERT_INTERVAL_MINUTES = 5;

    // ============================================================
    // US28 - Ativação do Modo Assistido (Idoso)
    // ============================================================

    /**
     * Ativa o modo de conta assistida (US28).
     * Requer consentimento LGPD (US28 RN1).
     * Ativação não concede titularidade ao responsável (US28 RN2).
     *
     * @param elderlyUserId ID do idoso
     * @param lgpdConsent consentimento LGPD
     */
    @Transactional
    public void activateAssistedMode(UUID elderlyUserId, boolean lgpdConsent) {
        if (!lgpdConsent) {
            throw new IllegalArgumentException(
                "É necessário aceitar o consentimento de compartilhamento de dados (LGPD) para ativar o modo assistido");
        }

        // Verificar se já existe vínculo ativo
        List<AssistedAccountLink> existingLinks = linkRepository
            .findByElderlyUserIdAndStatus(elderlyUserId, AssistedAccountLink.LinkStatus.ACTIVE);

        if (!existingLinks.isEmpty()) {
            throw new IllegalStateException("O modo assistido já está ativo para esta conta");
        }

        log.info("Modo assistido ativado para idoso: {}", elderlyUserId);
        publishEvent("ASSISTED_MODE_ACTIVATED", elderlyUserId.toString(), null);
    }

    // ============================================================
    // US29 - Adição de Responsável (Idoso)
    // ============================================================

    /**
     * Gera código/link para adição de responsável (US29).
     * 3 formas: link temporário, QR Code ou código de 6 dígitos.
     *
     * @param elderlyUserId ID do idoso
     * @param validationType tipo de validação
     * @return código de validação gerado
     */
    @Transactional
    public AddResponsibleResponse generateAddResponsibleCode(
        UUID elderlyUserId, AssistedAccountLink.ValidationType validationType) {

        // Verificar se já existe responsável (US29 RN1 - apenas um responsável)
        List<AssistedAccountLink> activeLinks = linkRepository
            .findByElderlyUserIdAndStatus(elderlyUserId, AssistedAccountLink.LinkStatus.ACTIVE);

        if (!activeLinks.isEmpty()) {
            throw new IllegalStateException(
                "Já existe um responsável vinculado a esta conta. Remova o atual antes de adicionar outro.");
        }

        // Gerar código de validação
        String code = generateValidationCode(validationType);
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(LINK_EXPIRY_MINUTES);

        // Criar vínculo pendente
        AssistedAccountLink link = AssistedAccountLink.builder()
            .elderlyUserId(elderlyUserId)
            .status(AssistedAccountLink.LinkStatus.PENDING)
            .accessLevel(AssistedAccountLink.AccessLevel.BASIC) // US29 RN4 - permissões mínimas
            .validationCode(code)
            .validationType(validationType)
            .validationExpiresAt(expiresAt)
            .build();

        link = linkRepository.save(link);

        log.info("Código de adição de responsável gerado: elderlyId={}, tipo={}", elderlyUserId, validationType);

        return AddResponsibleResponse.builder()
            .linkId(link.getId())
            .code(code)
            .validationType(validationType)
            .expiresAt(expiresAt)
            .message(String.format("Compartilhe este código com seu responsável. Expira em %d minutos.", LINK_EXPIRY_MINUTES))
            .build();
    }

    /**
     * Tutor usa o código para se vincular ao idoso (US22, US29).
     * Acesso apenas após validação bem-sucedida (US22 CA2).
     *
     * @param tutorUserId ID do tutor
     * @param tutorName nome do tutor
     * @param validationCode código recebido do idoso
     */
    @Transactional
    public void acceptResponsibleInvitation(UUID tutorUserId, String tutorName, String validationCode) {
        AssistedAccountLink link = linkRepository.findByValidationCode(validationCode)
            .orElseThrow(() -> new IllegalArgumentException(
                "Código inválido. Solicite um novo código ao seu familiar."));

        if (link.getStatus() != AssistedAccountLink.LinkStatus.PENDING) {
            throw new IllegalStateException("Este código já foi utilizado ou expirou");
        }

        if (link.isValidationCodeExpired()) {
            throw new IllegalStateException(
                String.format("Código expirado. Os códigos são válidos por %d minutos. Solicite um novo.", LINK_EXPIRY_MINUTES));
        }

        // Verificar se tutor já tem vínculo (US19 RN04 - tutor vinculado a apenas um idoso)
        List<AssistedAccountLink> tutorLinks = linkRepository
            .findByTutorUserIdAndStatus(tutorUserId, AssistedAccountLink.LinkStatus.ACTIVE);
        if (!tutorLinks.isEmpty()) {
            throw new IllegalStateException("Um responsável pode estar vinculado a apenas um idoso por vez");
        }

        link.setTutorUserId(tutorUserId);
        link.setStatus(AssistedAccountLink.LinkStatus.ACTIVE);
        link.setAssistedModeActive(true);
        link.setAssistedModeActivatedAt(LocalDateTime.now());
        link.setValidationCode(null); // Invalidar código após uso
        linkRepository.save(link);

        // Notificar idoso (US29 CA3 - notificação push, US29 CA4 - pop-up)
        publishEvent("RESPONSIBLE_ADDED",
            link.getElderlyUserId().toString(),
            String.format("{\"tutorId\":\"%s\",\"tutorName\":\"%s\"}", tutorUserId, tutorName));

        log.info("Responsável vinculado: tutorId={}, elderlyId={}", tutorUserId, link.getElderlyUserId());
    }

    // ============================================================
    // US30 - Remoção de Responsável (Idoso)
    // ============================================================

    /**
     * Remove responsável vinculado (US30).
     * Permissões revogadas imediatamente (US30 RN1).
     * Registrado em logs de auditoria (US30 RN2).
     *
     * @param elderlyUserId ID do idoso
     * @param tutorUserId ID do tutor a ser removido
     */
    @Transactional
    public void removeResponsible(UUID elderlyUserId, UUID tutorUserId) {
        AssistedAccountLink link = linkRepository
            .findByElderlyUserIdAndTutorUserIdAndStatus(
                elderlyUserId, tutorUserId, AssistedAccountLink.LinkStatus.ACTIVE)
            .orElseThrow(() -> new IllegalArgumentException("Vínculo não encontrado"));

        link.setStatus(AssistedAccountLink.LinkStatus.REMOVED);
        link.setAssistedModeActive(false);
        linkRepository.save(link);

        // Notificar tutor sobre remoção
        publishEvent("RESPONSIBLE_REMOVED",
            elderlyUserId.toString(),
            String.format("{\"tutorId\":\"%s\"}", tutorUserId));

        log.info("Responsável removido: tutorId={}, elderlyId={}", tutorUserId, elderlyUserId);
    }

    // ============================================================
    // US31 - Configuração de Níveis de Acesso (Idoso)
    // ============================================================

    /**
     * Configura nível de acesso do responsável (US31).
     * Toda alteração registrada em logs (US31 RN2).
     * Responsável não pode ter permissões para ações críticas (US31 RN1).
     *
     * @param elderlyUserId ID do idoso
     * @param tutorUserId ID do tutor
     * @param accessLevel novo nível de acesso
     * @param customPermissions permissões personalizadas (modo CUSTOM)
     */
    @Transactional
    public void configureAccessLevel(UUID elderlyUserId, UUID tutorUserId,
                                      AssistedAccountLink.AccessLevel accessLevel,
                                      String customPermissions) {
        AssistedAccountLink link = linkRepository
            .findByElderlyUserIdAndTutorUserIdAndStatus(
                elderlyUserId, tutorUserId, AssistedAccountLink.LinkStatus.ACTIVE)
            .orElseThrow(() -> new IllegalArgumentException("Vínculo não encontrado"));

        // Validar permissões proibidas (US31 RN1)
        if (accessLevel == AssistedAccountLink.AccessLevel.CUSTOM && customPermissions != null) {
            validateCustomPermissions(customPermissions);
        }

        AssistedAccountLink.AccessLevel oldLevel = link.getAccessLevel();
        link.setAccessLevel(accessLevel);
        if (accessLevel == AssistedAccountLink.AccessLevel.CUSTOM) {
            link.setCustomPermissions(customPermissions);
        } else {
            link.setCustomPermissions(null);
        }
        linkRepository.save(link);

        // Notificar responsável e idoso (US31 CA7)
        publishEvent("ACCESS_LEVEL_CHANGED",
            elderlyUserId.toString(),
            String.format("{\"tutorId\":\"%s\",\"oldLevel\":\"%s\",\"newLevel\":\"%s\"}",
                tutorUserId, oldLevel, accessLevel));

        log.info("Nível de acesso alterado: tutorId={}, {} -> {}", tutorUserId, oldLevel, accessLevel);
    }

    // ============================================================
    // US20 - Configuração de Notificações (Tutor)
    // ============================================================

    /**
     * Configura valor mínimo para notificações (US20).
     * R$ 0,00 = notificações desativadas (US20 RN1).
     *
     * @param tutorUserId ID do tutor
     * @param elderlyUserId ID do idoso
     * @param minValue valor mínimo para notificação
     */
    @Transactional
    public void configureNotificationThreshold(UUID tutorUserId, UUID elderlyUserId, BigDecimal minValue) {
        // Validar range (US20 RN2)
        if (minValue.compareTo(BigDecimal.ZERO) < 0 || minValue.compareTo(new BigDecimal("100000.00")) > 0) {
            throw new IllegalArgumentException("Valor deve estar entre R$ 0,00 e R$ 100.000,00");
        }

        AssistedAccountLink link = linkRepository
            .findByElderlyUserIdAndTutorUserIdAndStatus(
                elderlyUserId, tutorUserId, AssistedAccountLink.LinkStatus.ACTIVE)
            .orElseThrow(() -> new IllegalArgumentException("Vínculo não encontrado"));

        link.setNotificationMinValue(minValue);
        linkRepository.save(link);

        String message = minValue.compareTo(BigDecimal.ZERO) == 0
            ? "Notificações desativadas"
            : String.format("Você será notificado para transações acima de R$ %.2f", minValue);

        log.info("Threshold de notificação configurado: tutorId={}, minValue={}", tutorUserId, minValue);
    }

    // ============================================================
    // US21 - Sessão do Tutor (Modo Conta Assistida)
    // ============================================================

    /**
     * Inicia sessão do tutor no modo conta assistida (US21).
     * Tutor não pode fazer alterações, apenas visualizar (US21 CA1).
     *
     * @param tutorUserId ID do tutor
     * @param elderlyUserId ID do idoso
     */
    @Transactional
    public TutorSessionResponse startTutorSession(UUID tutorUserId, UUID elderlyUserId) {
        AssistedAccountLink link = linkRepository
            .findByElderlyUserIdAndTutorUserIdAndStatus(
                elderlyUserId, tutorUserId, AssistedAccountLink.LinkStatus.ACTIVE)
            .orElseThrow(() -> new IllegalArgumentException(
                "Acesso não autorizado. Vínculo não encontrado ou inativo."));

        link.setTutorSessionStartedAt(LocalDateTime.now());
        linkRepository.save(link);

        LocalDateTime sessionExpiresAt = LocalDateTime.now().plusMinutes(link.getMaxSessionMinutes());

        log.info("Sessão do tutor iniciada: tutorId={}, elderlyId={}", tutorUserId, elderlyUserId);

        return TutorSessionResponse.builder()
            .sessionStartedAt(link.getTutorSessionStartedAt())
            .sessionExpiresAt(sessionExpiresAt)
            .maxSessionMinutes(link.getMaxSessionMinutes())
            .accessLevel(link.getAccessLevel())
            .message(String.format("Sessão ativa por %d minutos. Requer confirmação do titular para continuar.",
                link.getMaxSessionMinutes()))
            .build();
    }

    // ============================================================
    // US26 - Envio de Aviso de Transação Suspeita (Tutor)
    // ============================================================

    /**
     * Envia aviso de transação suspeita ao idoso (US26).
     * Impede avisos duplicados em curto intervalo (US26 RN5).
     *
     * @param tutorUserId ID do tutor
     * @param tutorName nome do tutor
     * @param elderlyUserId ID do idoso
     * @param transactionId ID da transação (opcional)
     * @param amount valor da transação
     * @param description descrição do aviso
     */
    @Transactional
    public void sendSuspiciousAlert(UUID tutorUserId, String tutorName, UUID elderlyUserId,
                                     UUID transactionId, BigDecimal amount, String description) {
        // Verificar vínculo ativo (US26 RN1)
        linkRepository.findByElderlyUserIdAndTutorUserIdAndStatus(
            elderlyUserId, tutorUserId, AssistedAccountLink.LinkStatus.ACTIVE)
            .orElseThrow(() -> new IllegalArgumentException(
                "Você não tem permissão para enviar avisos para este usuário"));

        // Verificar duplicidade (US26 RN5)
        LocalDateTime recentWindow = LocalDateTime.now().minusMinutes(DUPLICATE_ALERT_INTERVAL_MINUTES);
        boolean hasDuplicateAlert = alertRepository
            .existsByTutorUserIdAndElderlyUserIdAndTransactionIdAndCreatedAtAfter(
                tutorUserId, elderlyUserId, transactionId, recentWindow);

        if (hasDuplicateAlert) {
            throw new IllegalStateException(
                String.format("Um aviso similar já foi enviado nos últimos %d minutos. Aguarde antes de enviar novamente.",
                    DUPLICATE_ALERT_INTERVAL_MINUTES));
        }

        // Criar alerta (US26 RN3)
        SuspiciousAlert alert = SuspiciousAlert.builder()
            .elderlyUserId(elderlyUserId)
            .tutorUserId(tutorUserId)
            .tutorName(tutorName)
            .transactionId(transactionId)
            .transactionAmount(amount)
            .description(description)
            .build();

        alertRepository.save(alert);

        // Notificação em tempo real (US26 CA3)
        publishEvent("SUSPICIOUS_ALERT_SENT",
            elderlyUserId.toString(),
            String.format("{\"tutorName\":\"%s\",\"description\":\"%s\",\"amount\":%s}",
                tutorName, description, amount));

        log.info("Aviso de transação suspeita enviado: tutorId={}, elderlyId={}", tutorUserId, elderlyUserId);
    }

    // ============================================================
    // Métodos auxiliares
    // ============================================================

    /** Gera código de validação conforme tipo */
    private String generateValidationCode(AssistedAccountLink.ValidationType type) {
        return switch (type) {
            case CODE -> generateAlphanumericCode(6);
            case LINK -> "https://app.seupix.com.br/link/" + generateAlphanumericCode(32);
            case QR_CODE -> generateAlphanumericCode(32);
        };
    }

    /** Gera código alfanumérico aleatório */
    private String generateAlphanumericCode(int length) {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder code = new StringBuilder();
        java.util.Random random = new java.util.Random();
        for (int i = 0; i < length; i++) {
            code.append(chars.charAt(random.nextInt(chars.length())));
        }
        return code.toString();
    }

    /**
     * Valida que permissões personalizadas não incluem ações proibidas (US31 RN1).
     * Responsável não pode ter: encerramento de conta, alteração de CPF/senha,
     * cadastro/remoção de biometria, cadastro/remoção de chaves PIX.
     */
    private void validateCustomPermissions(String customPermissions) {
        String[] prohibited = {
            "closeAccount", "changeCpf", "changePassword",
            "manageBiometric", "managePixKeys"
        };
        for (String perm : prohibited) {
            if (customPermissions.contains("\"" + perm + "\":true")) {
                throw new IllegalArgumentException(
                    String.format("Permissão '%s' não pode ser concedida ao responsável (US31 RN1)", perm));
            }
        }
    }

    /** Publica evento no RabbitMQ */
    private void publishEvent(String eventType, String userId, String details) {
        try {
            String message = String.format(
                "{\"eventType\":\"%s\",\"userId\":\"%s\",\"details\":%s,\"timestamp\":\"%s\"}",
                eventType, userId, details != null ? details : "null", LocalDateTime.now());
            rabbitTemplate.convertAndSend("assisted.events", message);
        } catch (Exception e) {
            log.warn("Falha ao publicar evento: {}", e.getMessage());
        }
    }

    /** DTO de resposta de adição de responsável */
    @lombok.Builder @lombok.Data
    public static class AddResponsibleResponse {
        private UUID linkId;
        private String code;
        private AssistedAccountLink.ValidationType validationType;
        private LocalDateTime expiresAt;
        private String message;
    }

    /** DTO de resposta de sessão do tutor */
    @lombok.Builder @lombok.Data
    public static class TutorSessionResponse {
        private LocalDateTime sessionStartedAt;
        private LocalDateTime sessionExpiresAt;
        private int maxSessionMinutes;
        private AssistedAccountLink.AccessLevel accessLevel;
        private String message;
    }
}
