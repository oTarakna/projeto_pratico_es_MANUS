package com.seupix.auth.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * Entidade de usuário do SeuPix.
 * Suporta as personas: Idoso (ELDERLY), Tutor (TUTOR) e Especialista de Suporte (SUPPORT_SPECIALIST).
 *
 * Histórias relacionadas: US32 (Cadastro Idoso), US33 (Login Idoso),
 * US19 (Cadastro Tutor), US27 (Login Tutor), US09 (Autenticação Suporte)
 */
@Entity
@Table(name = "users",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = "cpf"),
        @UniqueConstraint(columnNames = "email"),
        @UniqueConstraint(columnNames = "phone")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /** CPF do usuário — identificador único (RN1 US32) */
    @Column(name = "cpf", nullable = false, length = 11)
    private String cpf;

    /** E-mail vinculado a apenas uma conta ativa (RN2 US32) */
    @Column(name = "email", nullable = false)
    private String email;

    /** Telefone vinculado a apenas uma conta ativa (RN2 US32) */
    @Column(name = "phone", nullable = false, length = 20)
    private String phone;

    /** Nome completo do usuário */
    @Column(name = "full_name", nullable = false)
    private String fullName;

    /** Senha armazenada com hash BCrypt (RN3 US32) */
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    /** Papel do usuário no sistema */
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private UserRole role;

    /** Biometria habilitada (US02) */
    @Column(name = "biometric_enabled", nullable = false)
    @Builder.Default
    private boolean biometricEnabled = false;

    /** Preferência de ocultar saldo por padrão (US01) */
    @Column(name = "hide_balance_by_default", nullable = false)
    @Builder.Default
    private boolean hideBalanceByDefault = true;

    /** Conta ativa */
    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Conta bloqueada temporariamente (RN4 US33) */
    @Column(name = "locked", nullable = false)
    @Builder.Default
    private boolean locked = false;

    /** Timestamp de desbloqueio após tentativas inválidas */
    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    /** Contador de tentativas de login inválidas */
    @Column(name = "failed_login_attempts", nullable = false)
    @Builder.Default
    private int failedLoginAttempts = 0;

    /** Consentimento LGPD aceito (RN4 US32) */
    @Column(name = "lgpd_consent", nullable = false)
    @Builder.Default
    private boolean lgpdConsent = false;

    /** Data de aceite do consentimento LGPD */
    @Column(name = "lgpd_consent_date")
    private LocalDateTime lgpdConsentDate;

    /** Keycloak user ID para integração MFA */
    @Column(name = "keycloak_id")
    private String keycloakId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** Incrementa tentativas de login e bloqueia se necessário (RN4 US33, RN01 US27) */
    public void incrementFailedAttempts(int maxAttempts, int lockoutMinutes) {
        this.failedLoginAttempts++;
        if (this.failedLoginAttempts >= maxAttempts) {
            this.locked = true;
            this.lockedUntil = LocalDateTime.now().plusMinutes(lockoutMinutes);
        }
    }

    /** Reseta tentativas após login bem-sucedido */
    public void resetFailedAttempts() {
        this.failedLoginAttempts = 0;
        this.locked = false;
        this.lockedUntil = null;
    }

    /** Verifica se o bloqueio temporário expirou */
    public boolean isLockExpired() {
        return this.lockedUntil != null && LocalDateTime.now().isAfter(this.lockedUntil);
    }
}
