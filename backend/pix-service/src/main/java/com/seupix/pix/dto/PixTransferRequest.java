package com.seupix.pix.dto;

import com.seupix.pix.model.PixTransaction;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

/**
 * DTO de requisição de transferência Pix.
 * Usado por US05 (confirmação), US06 (QR Code), US07 (valor).
 */
@Data
public class PixTransferRequest {

    /** Chave Pix do remetente */
    @NotBlank(message = "Chave Pix do remetente é obrigatória")
    private String senderPixKey;

    /** Chave Pix do destinatário */
    @NotBlank(message = "Chave Pix do destinatário é obrigatória")
    private String receiverPixKey;

    /**
     * Valor da transferência (US07 RN).
     * Deve ser > R$ 0,00 e ≤ saldo/limite disponível.
     */
    @NotNull(message = "Valor é obrigatório")
    @DecimalMin(value = "0.01", message = "Valor deve ser maior que R$ 0,00")
    @DecimalMax(value = "999999.99", message = "Valor excede o máximo permitido")
    private BigDecimal amount;

    /** Descrição/mensagem (opcional, máx. 140 caracteres) */
    @Size(max = 140, message = "Descrição deve ter no máximo 140 caracteres")
    private String description;

    /** Tipo de iniciação */
    private PixTransaction.InitiationType initiationType = PixTransaction.InitiationType.MANUAL;

    /** Dados do QR Code (US06) */
    private String qrCodeData;
}
