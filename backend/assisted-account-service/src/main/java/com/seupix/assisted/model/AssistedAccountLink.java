package com.seupix.assisted.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidade de vínculo entre conta assistida (idoso) e responsável (tutor).
 *
 * Histórias relacionadas:
 * - US28: Ativação do modo assistido
 * - US29: Adição de responsável
 * - US30: Remoção de responsável
 * - US31: Configuração de níveis de acesso
 * - US21: Modo conta assistida (somente leitura)
 * - US22: Validação de acesso
 */
@Entity
@Table(name = "assisted_account_links",
    indexes = {
        @Index(name = "idx_link_elderly_id", columnList = "elderly_user_id"),
        @Index(name = "idx_link_tutor_id", columnList = "tutor_user_id"),
        @Index(name = "idx_link_status", columnList = "status")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssistedAccountLink {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** ID do usuário idoso (proprietário da conta) */
    @Column(name = "elderly_user_id", nullable = false)
    private UUID elderlyUserId;

    /** ID do tutor/responsável */
    @Column(name = "tutor_user_id", nullable = false)
    private UUID tutorUserId;

    /** Status do vínculo */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private LinkStatus status = LinkStatus.PENDING;

    /**
     * Nível de acesso do responsável (US31).
     * Padrão: BASIC ao adicionar responsável (US29 RN4, US31 CA4).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "access_level", nullable = false)
    @Builder.Default
    private AccessLevel accessLevel = AccessLevel.BASIC;

    /**
     * Permissões personalizadas em JSON (US31 CA5 - modo Personalizado).
     * Ex: {"viewBalance":true,"viewTransactions":true,"sendAlerts":true}
     */
    @Column(name = "custom_permissions", columnDefinition = "TEXT")
    private String customPermissions;

    /**
     * Código de validação de acesso (US22, US29).
     * Pode ser link temporário, código de 6 dígitos ou QR Code.
     */
    @Column(name = "validation_code", length = 100)
    private String validationCode;

    /** Tipo do código de validação */
    @Enumerated(EnumType.STRING)
    @Column(name = "validation_type")
    private ValidationType validationType;

    /** Expiração do código de validação (US29 CA2 - link expira em 15 min) */
    @Column(name = "validation_expires_at")
    private LocalDateTime validationExpiresAt;

    /**
     * Modo assistido ativo (US28).
     * Consentimento LGPD para compartilhamento (US28 RN1).
     */
    @Column(name = "assisted_mode_active", nullable = false)
    @Builder.Default
    private boolean assistedModeActive = false;

    /** Data de ativação do modo assistido */
    @Column(name = "assisted_mode_activated_at")
    private LocalDateTime assistedModeActivatedAt;

    /**
     * Valor mínimo para notificações configurado pelo tutor (US20).
     * R$ 0,00 = notificações desativadas (US20 RN1).
     */
    @Column(name = "notification_min_value", precision = 15, scale = 2)
    @Builder.Default
    private java.math.BigDecimal notificationMinValue = new java.math.BigDecimal("100.00");

    /** Sessão ativa do tutor (US21 CA2 - máx 15 min sem confirmação) */
    @Column(name = "tutor_session_started_at")
    private LocalDateTime tutorSessionStartedAt;

    /** Duração máxima da sessão do tutor em minutos (US21 CA2) */
    @Column(name = "max_session_minutes", nullable = false)
    @Builder.Default
    private int maxSessionMinutes = 15;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * Verifica se a sessão do tutor expirou (US21 CA2).
     * Tutor não navega por mais de 15 minutos sem confirmação do idoso.
     */
    public boolean isTutorSessionExpired() {
        if (tutorSessionStartedAt == null) return true;
        return LocalDateTime.now().isAfter(
            tutorSessionStartedAt.plusMinutes(maxSessionMinutes));
    }

    /**
     * Verifica se o código de validação expirou (US29 CA2).
     */
    public boolean isValidationCodeExpired() {
        if (validationExpiresAt == null) return true;
        return LocalDateTime.now().isAfter(validationExpiresAt);
    }

    public enum LinkStatus {
        PENDING,   // Aguardando validação do idoso
        ACTIVE,    // Vínculo ativo
        SUSPENDED, // Suspenso temporariamente
        REMOVED    // Removido pelo idoso (US30)
    }

    public enum AccessLevel {
        BASIC,        // Permissões mínimas (US31 CA4)
        SUPERVISED,   // Supervisionado
        DEPENDENT,    // Dependente
        CUSTOM        // Personalizado (US31 CA5)
    }

    public enum ValidationType {
        LINK,     // Link temporário (US29 CA1)
        CODE,     // Código de 6 dígitos alfanuméricos (US29 CA1)
        QR_CODE   // QR Code (US22, US29 CA1)
    }
}
