package com.seupix.account.service;

import com.seupix.account.model.Account;
import com.seupix.account.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Serviço de contas bancárias do SeuPix.
 *
 * Implementa:
 * - US01: Ocultação de saldo (preferência salva no perfil)
 * - US03: Limite diário transacional com janela BACEN de 24h–48h
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccountService {

    private final AccountRepository accountRepository;
    private final RabbitTemplate rabbitTemplate;

    /** Janela de segurança BACEN para aumento de limites (US03 CA3) */
    private static final int LIMIT_INCREASE_WINDOW_HOURS = 48;

    /**
     * Consulta saldo da conta.
     * Retorna saldo mascarado se hideBalance = true (US01).
     *
     * @param userId ID do usuário
     * @param reveal se true, revela o saldo (botão "Ver Saldo" - US01 CA2)
     * @return saldo ou asteriscos
     */
    @Transactional(readOnly = true)
    public BalanceResponse getBalance(UUID userId, boolean reveal) {
        Account account = findAccountByUserId(userId);

        if (account.isHideBalance() && !reveal) {
            // US01 CA1: Saldo substituído por asteriscos
            return BalanceResponse.builder()
                .masked(true)
                .displayValue("R$ ****")
                .build();
        }

        return BalanceResponse.builder()
            .masked(false)
            .balance(account.getBalance())
            .displayValue(formatCurrency(account.getBalance()))
            .availableLimit(account.getAvailableLimit())
            .build();
    }

    /**
     * Atualiza preferência de ocultar saldo (US01 RN).
     *
     * @param userId ID do usuário
     * @param hideBalance true para ocultar por padrão
     */
    @Transactional
    public void updateHideBalancePreference(UUID userId, boolean hideBalance) {
        Account account = findAccountByUserId(userId);
        account.setHideBalance(hideBalance);
        accountRepository.save(account);
        log.info("Preferência de saldo atualizada: userId={}, hideBalance={}", userId, hideBalance);
    }

    /**
     * Solicita redução de limite diário (US03).
     * Reduções são imediatas (US03 RN).
     *
     * @param userId ID do usuário
     * @param newLimit novo limite diário
     */
    @Transactional
    public LimitUpdateResponse reduceDailyLimit(UUID userId, BigDecimal newLimit) {
        Account account = findAccountByUserId(userId);

        if (newLimit.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Limite não pode ser negativo");
        }

        if (newLimit.compareTo(account.getDailyLimit()) >= 0) {
            throw new IllegalArgumentException(
                "Para reduzir o limite, informe um valor menor que o limite atual de " +
                formatCurrency(account.getDailyLimit()));
        }

        BigDecimal oldLimit = account.getDailyLimit();
        account.setDailyLimit(newLimit);
        accountRepository.save(account);

        // Publicar evento de alteração de limite
        publishLimitChangeEvent(userId, oldLimit, newLimit, "REDUCTION", true);

        log.info("Limite reduzido imediatamente: userId={}, {} -> {}", userId, oldLimit, newLimit);

        return LimitUpdateResponse.builder()
            .success(true)
            .immediate(true)
            .newLimit(newLimit)
            .message("Limite reduzido com sucesso para " + formatCurrency(newLimit))
            .build();
    }

    /**
     * Solicita aumento de limite diário (US03 CA3).
     * Aumentos exigem janela de segurança de 24h–48h (norma BACEN).
     *
     * @param userId ID do usuário
     * @param requestedLimit novo limite solicitado
     */
    @Transactional
    public LimitUpdateResponse requestLimitIncrease(UUID userId, BigDecimal requestedLimit) {
        Account account = findAccountByUserId(userId);

        if (requestedLimit.compareTo(account.getDailyLimit()) <= 0) {
            throw new IllegalArgumentException(
                "Para aumentar o limite, informe um valor maior que o limite atual de " +
                formatCurrency(account.getDailyLimit()));
        }

        // Verificar se já existe solicitação pendente
        if (account.getPendingLimitIncrease() != null) {
            LocalDateTime approvalDate = account.getPendingLimitApprovalDate();
            if (approvalDate != null && LocalDateTime.now().isBefore(approvalDate)) {
                long hoursLeft = java.time.Duration.between(LocalDateTime.now(), approvalDate).toHours();
                throw new IllegalStateException(
                    String.format("Já existe uma solicitação de aumento pendente. " +
                        "Será processada em aproximadamente %d hora(s)", hoursLeft + 1));
            }
        }

        // Agendar aprovação após janela de segurança BACEN (24h–48h)
        LocalDateTime approvalDate = LocalDateTime.now().plusHours(LIMIT_INCREASE_WINDOW_HOURS);
        account.setPendingLimitIncrease(requestedLimit);
        account.setPendingLimitApprovalDate(approvalDate);
        accountRepository.save(account);

        // Publicar evento para processamento assíncrono via RabbitMQ
        publishLimitChangeEvent(userId, account.getDailyLimit(), requestedLimit, "INCREASE_REQUESTED", false);

        log.info("Aumento de limite solicitado: userId={}, {} -> {}, aprovação em {}",
            userId, account.getDailyLimit(), requestedLimit, approvalDate);

        return LimitUpdateResponse.builder()
            .success(true)
            .immediate(false)
            .newLimit(requestedLimit)
            .approvalDate(approvalDate)
            .message(String.format(
                "Solicitação registrada. O aumento de limite para %s será processado em até 48 horas, " +
                "conforme normas do Banco Central do Brasil.",
                formatCurrency(requestedLimit)))
            .build();
    }

    /**
     * Processa aprovação de aumento de limite pendente (job agendado).
     *
     * @param accountId ID da conta
     */
    @Transactional
    public void processPendingLimitIncrease(UUID accountId) {
        Account account = accountRepository.findById(accountId)
            .orElseThrow(() -> new IllegalArgumentException("Conta não encontrada"));

        if (account.getPendingLimitIncrease() == null) return;

        LocalDateTime approvalDate = account.getPendingLimitApprovalDate();
        if (approvalDate != null && LocalDateTime.now().isAfter(approvalDate)) {
            BigDecimal oldLimit = account.getDailyLimit();
            account.setDailyLimit(account.getPendingLimitIncrease());
            account.setPendingLimitIncrease(null);
            account.setPendingLimitApprovalDate(null);
            accountRepository.save(account);

            publishLimitChangeEvent(account.getUserId(), oldLimit, account.getDailyLimit(), "INCREASE_APPROVED", true);
            log.info("Aumento de limite aprovado: accountId={}", accountId);
        }
    }

    /** Busca conta por userId */
    private Account findAccountByUserId(UUID userId) {
        return accountRepository.findByUserIdAndActive(userId, true)
            .orElseThrow(() -> new IllegalArgumentException("Conta não encontrada para o usuário"));
    }

    /** Publica evento de alteração de limite no RabbitMQ */
    private void publishLimitChangeEvent(UUID userId, BigDecimal oldLimit,
                                          BigDecimal newLimit, String type, boolean immediate) {
        try {
            String message = String.format(
                "{\"userId\":\"%s\",\"type\":\"%s\",\"oldLimit\":%s,\"newLimit\":%s,\"immediate\":%b}",
                userId, type, oldLimit, newLimit, immediate);
            rabbitTemplate.convertAndSend("account.events", message);
        } catch (Exception e) {
            log.warn("Falha ao publicar evento de limite: {}", e.getMessage());
        }
    }

    /** Formata valor em moeda brasileira */
    private String formatCurrency(BigDecimal value) {
        return String.format("R$ %,.2f", value);
    }

    /** DTO de resposta de saldo */
    @lombok.Builder
    @lombok.Data
    public static class BalanceResponse {
        private boolean masked;
        private BigDecimal balance;
        private String displayValue;
        private BigDecimal availableLimit;
    }

    /** DTO de resposta de atualização de limite */
    @lombok.Builder
    @lombok.Data
    public static class LimitUpdateResponse {
        private boolean success;
        private boolean immediate;
        private BigDecimal newLimit;
        private LocalDateTime approvalDate;
        private String message;
    }
}
