package com.seupix.account.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidade de conta bancária do SeuPix.
 *
 * Histórias relacionadas:
 * - US01: Ocultação de saldo por padrão
 * - US03: Limite diário transacional
 * - US16: Extrato com nomes amigáveis
 */
@Entity
@Table(name = "accounts",
    indexes = {
        @Index(name = "idx_account_user_id", columnList = "user_id"),
        @Index(name = "idx_account_number", columnList = "account_number")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** ID do usuário proprietário da conta */
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    /** Número da conta */
    @Column(name = "account_number", nullable = false, unique = true, length = 20)
    private String accountNumber;

    /** Agência */
    @Column(name = "agency", nullable = false, length = 10)
    private String agency;

    /** Saldo atual */
    @Column(name = "balance", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal balance = BigDecimal.ZERO;

    /**
     * Limite diário de transações (US03).
     * Padrão: R$ 1.000,00
     */
    @Column(name = "daily_limit", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal dailyLimit = new BigDecimal("1000.00");

    /**
     * Limite diário noturno (22h–6h) - norma BACEN.
     * Padrão: R$ 1.000,00
     */
    @Column(name = "daily_limit_night", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal dailyLimitNight = new BigDecimal("1000.00");

    /** Valor já utilizado do limite hoje */
    @Column(name = "daily_used", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal dailyUsed = BigDecimal.ZERO;

    /** Data de reset do limite diário */
    @Column(name = "daily_reset_date")
    private LocalDateTime dailyResetDate;

    /**
     * Solicitação de aumento de limite pendente (US03 CA3).
     * Aumentos exigem janela de 24h–48h (norma BACEN).
     */
    @Column(name = "pending_limit_increase", precision = 15, scale = 2)
    private BigDecimal pendingLimitIncrease;

    /** Data de aprovação do aumento de limite pendente */
    @Column(name = "pending_limit_approval_date")
    private LocalDateTime pendingLimitApprovalDate;

    /**
     * Preferência de ocultar saldo (US01 RN).
     * Salva no perfil do usuário.
     */
    @Column(name = "hide_balance", nullable = false)
    @Builder.Default
    private boolean hideBalance = true;

    /** Conta ativa */
    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Tipo de conta */
    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false)
    @Builder.Default
    private AccountType accountType = AccountType.CHECKING;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * Verifica se o limite diário foi atingido.
     *
     * @param amount valor da transação
     * @return true se dentro do limite
     */
    public boolean isWithinDailyLimit(BigDecimal amount) {
        resetDailyLimitIfNeeded();
        return dailyUsed.add(amount).compareTo(dailyLimit) <= 0;
    }

    /**
     * Consome parte do limite diário.
     *
     * @param amount valor consumido
     */
    public void consumeDailyLimit(BigDecimal amount) {
        resetDailyLimitIfNeeded();
        this.dailyUsed = this.dailyUsed.add(amount);
    }

    /** Reseta limite diário se necessário */
    private void resetDailyLimitIfNeeded() {
        LocalDateTime now = LocalDateTime.now();
        if (dailyResetDate == null || now.toLocalDate().isAfter(dailyResetDate.toLocalDate())) {
            this.dailyUsed = BigDecimal.ZERO;
            this.dailyResetDate = now;
        }
    }

    /** Limite disponível restante */
    public BigDecimal getAvailableLimit() {
        resetDailyLimitIfNeeded();
        return dailyLimit.subtract(dailyUsed);
    }

    public enum AccountType {
        CHECKING, SAVINGS
    }
}
