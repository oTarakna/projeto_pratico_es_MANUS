package com.seupix.pix.dto;

import lombok.Builder;
import lombok.Data;

/**
 * DTO de informações do destinatário Pix.
 * Retornado pelo DICT para exibição na tela de confirmação (US05).
 */
@Data
@Builder
public class RecipientInfo {
    /** Chave Pix consultada */
    private String pixKey;
    /** Tipo da chave */
    private String pixKeyType;
    /** Nome completo do destinatário — exibido em negrito 20pt (US05 CA1) */
    private String fullName;
    /** CPF completo (uso interno apenas) */
    private String cpf;
    /** CPF mascarado para exibição (LGPD - US05 CA1) */
    private String cpfMasked;
    /** Nome do banco */
    private String bankName;
    /** Código do banco */
    private String bankCode;
    /** Agência */
    private String agency;
    /** Número da conta */
    private String accountNumber;
}
