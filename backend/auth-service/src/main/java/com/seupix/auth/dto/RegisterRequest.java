package com.seupix.auth.dto;

import com.seupix.auth.model.UserRole;
import jakarta.validation.constraints.*;
import lombok.Data;

/**
 * DTO de cadastro de novo usuário.
 * Usado por US32 (Cadastro Idoso) e US19 (Cadastro Tutor).
 */
@Data
public class RegisterRequest {

    @NotBlank(message = "Nome completo é obrigatório")
    @Size(min = 3, max = 150, message = "Nome deve ter entre 3 e 150 caracteres")
    private String fullName;

    /**
     * CPF sem pontuação — 11 dígitos (RN1 US32).
     */
    @NotBlank(message = "CPF é obrigatório")
    @Pattern(regexp = "\\d{11}", message = "CPF deve conter 11 dígitos numéricos")
    private String cpf;

    @NotBlank(message = "E-mail é obrigatório")
    @Email(message = "Formato de e-mail inválido")
    private String email;

    /**
     * Telefone com DDD — formato: DDDnúmero (10 ou 11 dígitos).
     */
    @NotBlank(message = "Telefone é obrigatório")
    @Pattern(regexp = "\\d{10,11}", message = "Telefone deve conter DDD + número (10 ou 11 dígitos)")
    private String phone;

    /**
     * Senha com requisitos mínimos (RN01 US19, RN3 US32):
     * - Mínimo 8 caracteres
     * - Pelo menos uma letra maiúscula
     * - Pelo menos um número
     * - Pelo menos um caractere especial
     */
    @NotBlank(message = "Senha é obrigatória")
    @Pattern(
        regexp = "^(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$",
        message = "Senha deve ter mínimo 8 caracteres, uma maiúscula, um número e um caractere especial"
    )
    private String password;

    @NotBlank(message = "Confirmação de senha é obrigatória")
    private String confirmPassword;

    /**
     * Papel do usuário: ELDERLY ou TUTOR.
     */
    @NotNull(message = "Tipo de conta é obrigatório")
    private UserRole role;

    /**
     * Consentimento LGPD obrigatório (RN4 US32).
     */
    @AssertTrue(message = "É necessário aceitar os termos de uso e política de privacidade (LGPD)")
    private boolean lgpdConsent;
}
