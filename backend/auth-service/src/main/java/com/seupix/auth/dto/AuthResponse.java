package com.seupix.auth.dto;

import com.seupix.auth.model.UserRole;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

/**
 * DTO de resposta de autenticação bem-sucedida.
 */
@Data
@Builder
public class AuthResponse {
    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private long expiresIn;
    private UUID userId;
    private String fullName;
    private UserRole role;
    private boolean biometricEnabled;
    private boolean hideBalanceByDefault;
    private boolean mfaRequired;
    private boolean mfaVerified;
}
