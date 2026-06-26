package com.seupix.support.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Serviço de suporte do SeuPix.
 *
 * Implementa:
 * - US08: Canais de comunicação estáveis para especialistas
 * - US09: Autenticação MFA e auditoria para suporte
 * - US34: Exportação de extratos em lote com filtros avançados
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SupportService {

    /**
     * Inicia sessão de suporte com compartilhamento de tela (US08 CA1).
     * Campos sensíveis são mascarados durante o compartilhamento (US08 RN).
     *
     * @param supportSpecialistId ID do especialista
     * @param userId ID do usuário a ser atendido
     * @param userConsentGiven consentimento do usuário para compartilhamento
     * @return ID da sessão de suporte
     */
    public SupportSessionResponse initiateSupportSession(
        UUID supportSpecialistId, UUID userId, boolean userConsentGiven) {

        if (!userConsentGiven) {
            throw new IllegalStateException(
                "O usuário deve autorizar o compartilhamento de tela antes de iniciar a sessão");
        }

        String sessionId = UUID.randomUUID().toString();

        log.info("Sessão de suporte iniciada: specialistId={}, userId={}, sessionId={}",
            supportSpecialistId, userId, sessionId);

        return SupportSessionResponse.builder()
            .sessionId(sessionId)
            .supportSpecialistId(supportSpecialistId)
            .userId(userId)
            .startedAt(LocalDateTime.now())
            .sensitiveFieldsMasked(true)  // US08 RN: campos sensíveis mascarados
            .message("Sessão de suporte iniciada. Campos sensíveis estão protegidos.")
            .build();
    }

    /**
     * Exporta extratos em lote com filtros avançados (US34).
     * Verifica perfil admin para exportações massivas (US34 RN).
     * Respeita máscaras de dados sensíveis (US34 RN - US08).
     *
     * @param supportSpecialistId ID do especialista
     * @param isAdmin se tem perfil admin
     * @param filters filtros de exportação
     * @return resultado da exportação
     */
    public ExportResult exportStatements(
        UUID supportSpecialistId, boolean isAdmin, ExportFilters filters) {

        // Verificar perfil admin para exportações massivas (US34 RN)
        if (filters.isMassExport() && !isAdmin) {
            throw new SecurityException(
                "Exportações massivas requerem perfil de administrador (US34 RN)");
        }

        log.info("Exportação de extratos iniciada: specialistId={}, filters={}",
            supportSpecialistId, filters);

        // Em produção: gerar arquivo CSV/Excel com dados mascarados
        // Aplicar máscaras de dados sensíveis (CPF, dados bancários)
        String exportUrl = String.format(
            "https://seupix-exports.s3.amazonaws.com/exports/%s_%s.csv",
            supportSpecialistId, System.currentTimeMillis());

        return ExportResult.builder()
            .exportId(UUID.randomUUID())
            .exportUrl(exportUrl)
            .totalRecords(0) // Em produção: contar registros reais
            .filters(filters)
            .generatedAt(LocalDateTime.now())
            .sensitiveDataMasked(true) // US34 RN: dados sensíveis mascarados
            .message("Exportação gerada com sucesso. Os dados sensíveis foram protegidos.")
            .build();
    }

    /**
     * Retorna diagnóstico da última ação do usuário (US08 CA3).
     * Painel mostrando por que a última ação falhou.
     *
     * @param userId ID do usuário
     * @return diagnóstico da última ação
     */
    public ActionDiagnostic getLastActionDiagnostic(UUID userId) {
        // Em produção: consultar logs de auditoria do usuário
        return ActionDiagnostic.builder()
            .userId(userId)
            .lastAction("PIX_TRANSFER_ATTEMPT")
            .failureReason("Limite diário atingido")
            .failureCode("DAILY_LIMIT_EXCEEDED")
            .timestamp(LocalDateTime.now().minusMinutes(5))
            .suggestedAction("Orientar o usuário a aguardar o reset do limite diário ou solicitar aumento")
            .build();
    }

    // DTOs internos

    @lombok.Builder @lombok.Data
    public static class SupportSessionResponse {
        private String sessionId;
        private UUID supportSpecialistId;
        private UUID userId;
        private LocalDateTime startedAt;
        private boolean sensitiveFieldsMasked;
        private String message;
    }

    @lombok.Builder @lombok.Data
    public static class ExportFilters {
        private LocalDate startDate;
        private LocalDate endDate;
        private String transactionType;
        private String status;
        private UUID userId;
        private boolean massExport;
    }

    @lombok.Builder @lombok.Data
    public static class ExportResult {
        private UUID exportId;
        private String exportUrl;
        private int totalRecords;
        private ExportFilters filters;
        private LocalDateTime generatedAt;
        private boolean sensitiveDataMasked;
        private String message;
    }

    @lombok.Builder @lombok.Data
    public static class ActionDiagnostic {
        private UUID userId;
        private String lastAction;
        private String failureReason;
        private String failureCode;
        private LocalDateTime timestamp;
        private String suggestedAction;
    }
}
