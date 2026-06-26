package com.seupix.pix.dto;

import com.seupix.pix.model.PixTransaction;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * DTO de resposta de transferência Pix.
 * Inclui informações de risco para exibição de alertas (US14).
 */
@Data
@Builder
public class PixTransferResponse {
    private UUID transactionId;
    private PixTransaction.TransactionStatus status;
    private RecipientInfo recipientInfo;
    private BigDecimal amount;
    private String endToEndId;
    private String receiptUrl;

    /** Score de risco calculado pelo antifraude (US14) */
    private BigDecimal fraudScore;

    /**
     * Indica se deve exibir alerta de risco (US14 CA1).
     * Fundo amarelo, texto mínimo 20pt, temporizador 5s.
     */
    private boolean riskAlert;

    /**
     * Indica risco crítico — transação bloqueada (US14 RN).
     */
    private boolean riskCritical;

    /** Mensagem para exibição ao usuário (linguagem acessível - US14 RN) */
    private String message;
}
