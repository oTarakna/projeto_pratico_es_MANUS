package com.seupix.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Propriedades de segurança configuráveis via application.yml.
 */
@Component
@ConfigurationProperties(prefix = "security")
@Data
public class SecurityProperties {

    /** Máximo de tentativas de login antes do bloqueio (US33 RN4, US27 RN01) */
    private int maxLoginAttempts = 5;

    /** Duração do bloqueio em minutos (US27 RN01) */
    private int lockoutDurationMinutes = 15;

    /** Biometria habilitada globalmente (US02) */
    private boolean biometricEnabled = true;

    /** Papéis que exigem MFA (US09) */
    private List<String> mfaRequiredRoles = List.of("SUPPORT_SPECIALIST");

    /** Janela de segurança para aumento de limites em horas (US03) */
    private int limitIncreaseWindowHours = 48;

    /** Expiração do JWT em milissegundos */
    private long jwtExpiration = 86400000L;
}
