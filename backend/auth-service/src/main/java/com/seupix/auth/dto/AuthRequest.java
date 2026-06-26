package com.seupix.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * DTO de requisição de autenticação.
 * Aceita CPF, e-mail ou telefone como identificador (US33 CA1, US27 CA1).
 */
@Data
public class AuthRequest {

    /**
     * Identificador do usuário: CPF, e-mail ou telefone.
     * Exemplos: "12345678901", "usuario@email.com", "11999998888"
     */
    @NotBlank(message = "Identificador é obrigatório (CPF, e-mail ou telefone)")
    private String identifier;

    /**
     * Senha do usuário.
     */
    @NotBlank(message = "Senha é obrigatória")
    private String password;

    /**
     * Token MFA (obrigatório para SUPPORT_SPECIALIST - US09).
     */
    private String mfaToken;

    /**
     * Token biométrico (US02).
     */
    private String biometricToken;

    /**
     * Tipo de autenticação: PASSWORD, BIOMETRIC, MFA.
     */
    private String authType = "PASSWORD";
}
