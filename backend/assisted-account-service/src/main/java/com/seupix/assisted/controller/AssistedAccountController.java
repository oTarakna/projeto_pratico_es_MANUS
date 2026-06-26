package com.seupix.assisted.controller;

import com.seupix.assisted.model.AssistedAccountLink;
import com.seupix.assisted.service.AssistedAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Controller de conta assistida do SeuPix.
 *
 * Endpoints para Idoso:
 * - POST /assisted/activate — US28 (Ativar modo assistido)
 * - POST /assisted/responsible/generate — US29 (Gerar código para responsável)
 * - POST /assisted/responsible/remove — US30 (Remover responsável)
 * - PATCH /assisted/responsible/access-level — US31 (Configurar nível de acesso)
 *
 * Endpoints para Tutor:
 * - POST /assisted/responsible/accept — US22, US29 (Aceitar convite)
 * - POST /assisted/session/start — US21 (Iniciar sessão modo assistido)
 * - PATCH /assisted/notifications — US20 (Configurar notificações)
 * - POST /assisted/alerts — US26 (Enviar aviso de transação suspeita)
 */
@RestController
@RequestMapping("/v1/assisted")
@RequiredArgsConstructor
@Tag(name = "Conta Assistida", description = "Gerenciamento do modo de conta assistida entre idoso e tutor")
public class AssistedAccountController {

    private final AssistedAccountService assistedAccountService;

    // ============================================================
    // Endpoints do Idoso
    // ============================================================

    /**
     * Ativa modo de conta assistida (US28).
     */
    @PostMapping("/activate")
    @Operation(summary = "Ativar modo assistido",
        description = "Ativa o modo de conta assistida com consentimento LGPD (US28).")
    public ResponseEntity<Map<String, String>> activateAssistedMode(
        @RequestHeader("X-User-Id") UUID elderlyUserId,
        @RequestParam boolean lgpdConsent
    ) {
        assistedAccountService.activateAssistedMode(elderlyUserId, lgpdConsent);
        return ResponseEntity.ok(Map.of("message", "Modo assistido ativado com sucesso"));
    }

    /**
     * Gera código para adição de responsável (US29).
     */
    @PostMapping("/responsible/generate")
    @Operation(summary = "Gerar código para responsável",
        description = "Gera link temporário, código de 6 dígitos ou QR Code para vincular responsável (US29).")
    public ResponseEntity<AssistedAccountService.AddResponsibleResponse> generateAddResponsibleCode(
        @RequestHeader("X-User-Id") UUID elderlyUserId,
        @RequestParam AssistedAccountLink.ValidationType validationType
    ) {
        return ResponseEntity.ok(
            assistedAccountService.generateAddResponsibleCode(elderlyUserId, validationType));
    }

    /**
     * Remove responsável vinculado (US30).
     */
    @DeleteMapping("/responsible/{tutorUserId}")
    @Operation(summary = "Remover responsável",
        description = "Remove responsável vinculado. Permissões revogadas imediatamente (US30).")
    public ResponseEntity<Map<String, String>> removeResponsible(
        @RequestHeader("X-User-Id") UUID elderlyUserId,
        @PathVariable UUID tutorUserId
    ) {
        assistedAccountService.removeResponsible(elderlyUserId, tutorUserId);
        return ResponseEntity.ok(Map.of("message", "Responsável removido com sucesso"));
    }

    /**
     * Configura nível de acesso do responsável (US31).
     */
    @PatchMapping("/responsible/{tutorUserId}/access-level")
    @Operation(summary = "Configurar nível de acesso",
        description = "Define nível de acesso: Básico, Supervisionado, Dependente ou Personalizado (US31).")
    public ResponseEntity<Map<String, String>> configureAccessLevel(
        @RequestHeader("X-User-Id") UUID elderlyUserId,
        @PathVariable UUID tutorUserId,
        @RequestParam AssistedAccountLink.AccessLevel accessLevel,
        @RequestParam(required = false) String customPermissions
    ) {
        assistedAccountService.configureAccessLevel(elderlyUserId, tutorUserId, accessLevel, customPermissions);
        return ResponseEntity.ok(Map.of("message", "Nível de acesso atualizado com sucesso"));
    }

    // ============================================================
    // Endpoints do Tutor
    // ============================================================

    /**
     * Aceita convite de responsável (US22, US29).
     */
    @PostMapping("/responsible/accept")
    @Operation(summary = "Aceitar convite de responsável",
        description = "Tutor usa código para se vincular ao idoso. Valida link/código/QR Code (US22, US29).")
    public ResponseEntity<Map<String, String>> acceptResponsibleInvitation(
        @RequestHeader("X-User-Id") UUID tutorUserId,
        @RequestParam String tutorName,
        @RequestParam String validationCode
    ) {
        assistedAccountService.acceptResponsibleInvitation(tutorUserId, tutorName, validationCode);
        return ResponseEntity.ok(Map.of("message", "Vínculo estabelecido com sucesso. Bem-vindo ao modo assistido!"));
    }

    /**
     * Inicia sessão no modo conta assistida (US21).
     */
    @PostMapping("/session/start")
    @Operation(summary = "Iniciar sessão modo assistido",
        description = "Tutor inicia sessão de somente leitura. Expira em 15 minutos sem confirmação do idoso (US21).")
    public ResponseEntity<AssistedAccountService.TutorSessionResponse> startTutorSession(
        @RequestHeader("X-User-Id") UUID tutorUserId,
        @RequestParam UUID elderlyUserId
    ) {
        return ResponseEntity.ok(assistedAccountService.startTutorSession(tutorUserId, elderlyUserId));
    }

    /**
     * Configura valor mínimo para notificações (US20).
     */
    @PatchMapping("/notifications")
    @Operation(summary = "Configurar notificações",
        description = "Define valor mínimo para notificações de transações. R$ 0,00 = desativado (US20).")
    public ResponseEntity<Map<String, String>> configureNotifications(
        @RequestHeader("X-User-Id") UUID tutorUserId,
        @RequestParam UUID elderlyUserId,
        @RequestParam BigDecimal minValue
    ) {
        assistedAccountService.configureNotificationThreshold(tutorUserId, elderlyUserId, minValue);
        String message = minValue.compareTo(BigDecimal.ZERO) == 0
            ? "Notificações desativadas"
            : String.format("Você será notificado para transações acima de R$ %.2f", minValue);
        return ResponseEntity.ok(Map.of("message", message));
    }

    /**
     * Envia aviso de transação suspeita (US26).
     */
    @PostMapping("/alerts")
    @Operation(summary = "Enviar aviso de transação suspeita",
        description = "Tutor envia aviso ao idoso sobre transação suspeita com notificação em tempo real (US26).")
    public ResponseEntity<Map<String, String>> sendSuspiciousAlert(
        @RequestHeader("X-User-Id") UUID tutorUserId,
        @RequestParam String tutorName,
        @RequestParam UUID elderlyUserId,
        @RequestParam(required = false) UUID transactionId,
        @RequestParam(required = false) BigDecimal amount,
        @RequestParam String description
    ) {
        assistedAccountService.sendSuspiciousAlert(
            tutorUserId, tutorName, elderlyUserId, transactionId, amount, description);
        return ResponseEntity.ok(Map.of("message", "Aviso enviado com sucesso"));
    }
}
