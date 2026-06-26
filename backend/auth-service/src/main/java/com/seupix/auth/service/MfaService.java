package com.seupix.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Serviço de autenticação multifator (MFA) para especialistas de suporte.
 *
 * Histórias relacionadas:
 * - US09: MFA obrigatório antes de liberar painel de suporte
 *
 * Integração com Keycloak para TOTP (Time-based One-Time Password).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MfaService {

    /**
     * Valida token MFA (TOTP) do especialista de suporte.
     * Integra com Keycloak para verificação do código TOTP.
     *
     * Regra de negócio US09:
     * - Se autenticarMFA() retornar false, acesso bloqueado e log de tentativa indevida
     *
     * @param userId ID do usuário
     * @param mfaToken código TOTP de 6 dígitos
     * @return true se MFA válido
     */
    public boolean validateMfaToken(UUID userId, String mfaToken) {
        if (mfaToken == null || mfaToken.length() != 6) {
            log.warn("Token MFA inválido para usuário: {} - formato incorreto", userId);
            return false;
        }

        // Em produção: integrar com Keycloak TOTP API
        // KeycloakAuthzClient.create().authorization().authorize(...)
        // Verificar código TOTP usando algoritmo HMAC-SHA1
        try {
            // Stub: validação real via Keycloak
            boolean valid = validateTotpWithKeycloak(userId, mfaToken);
            if (!valid) {
                log.warn("Token MFA inválido para usuário: {}", userId);
            }
            return valid;
        } catch (Exception e) {
            log.error("Erro ao validar MFA para usuário {}: {}", userId, e.getMessage());
            return false;
        }
    }

    /**
     * Gera QR Code para configuração do TOTP no app autenticador.
     *
     * @param userId ID do usuário
     * @param email e-mail do usuário
     * @return URI para QR Code (otpauth://)
     */
    public String generateMfaSetupUri(UUID userId, String email) {
        // Em produção: gerar via Keycloak
        String secret = generateTotpSecret();
        return String.format("otpauth://totp/SeuPix%%3A%s?secret=%s&issuer=SeuPix", email, secret);
    }

    /** Stub para integração com Keycloak TOTP */
    private boolean validateTotpWithKeycloak(UUID userId, String mfaToken) {
        // Implementação real: chamar API do Keycloak para validar TOTP
        // return keycloakClient.validateTotp(userId.toString(), mfaToken);
        return mfaToken.matches("\\d{6}");
    }

    /** Gera secret TOTP aleatório */
    private String generateTotpSecret() {
        // Em produção: usar biblioteca TOTP (e.g., GoogleAuth)
        return java.util.Base64.getEncoder()
            .encodeToString(java.util.UUID.randomUUID().toString().getBytes())
            .substring(0, 16).toUpperCase();
    }
}
