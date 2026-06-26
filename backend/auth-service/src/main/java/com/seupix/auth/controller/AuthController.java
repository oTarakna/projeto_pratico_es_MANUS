package com.seupix.auth.controller;

import com.seupix.auth.dto.AuthRequest;
import com.seupix.auth.dto.AuthResponse;
import com.seupix.auth.dto.RegisterRequest;
import com.seupix.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * Controller de autenticação do SeuPix.
 *
 * Endpoints:
 * - POST /register — US32 (Cadastro Idoso), US19 (Cadastro Tutor)
 * - POST /login — US33 (Login Idoso), US27 (Login Tutor), US09 (Login Suporte com MFA)
 * - POST /login/biometric — US02 (Autenticação Biométrica)
 * - POST /logout — US33 RN6 (Logout invalida sessão)
 * - POST /biometric/enable — US02 (Habilitar biometria)
 */
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
@Tag(name = "Autenticação", description = "Endpoints de cadastro, login e autenticação biométrica")
public class AuthController {

    private final AuthService authService;

    /**
     * Cadastro de novo usuário (US32 - Idoso, US19 - Tutor).
     */
    @PostMapping("/register")
    @Operation(summary = "Cadastrar novo usuário",
        description = "Registra idoso ou tutor. Valida CPF, e-mail, telefone e senha. Exige consentimento LGPD.")
    public ResponseEntity<AuthResponse> register(
        @Valid @RequestBody RegisterRequest request,
        HttpServletRequest httpRequest
    ) {
        AuthResponse response = authService.register(request, getClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Login por senha (US33, US27, US09).
     * Aceita CPF, e-mail ou telefone como identificador.
     */
    @PostMapping("/login")
    @Operation(summary = "Login com senha",
        description = "Autentica por CPF/e-mail/telefone + senha. MFA obrigatório para especialistas.")
    public ResponseEntity<AuthResponse> login(
        @Valid @RequestBody AuthRequest request,
        HttpServletRequest httpRequest
    ) {
        AuthResponse response = authService.login(request, getClientIp(httpRequest));
        return ResponseEntity.ok(response);
    }

    /**
     * Login biométrico (US02).
     */
    @PostMapping("/login/biometric")
    @Operation(summary = "Login biométrico",
        description = "Autentica via biometria digital ou facial. Fallback para senha se falhar.")
    public ResponseEntity<AuthResponse> loginBiometric(
        @RequestParam UUID userId,
        @RequestParam String biometricToken,
        HttpServletRequest httpRequest
    ) {
        AuthResponse response = authService.loginBiometric(userId, biometricToken, getClientIp(httpRequest));
        return ResponseEntity.ok(response);
    }

    /**
     * Logout — invalida sessão (US33 RN6).
     */
    @PostMapping("/logout")
    @Operation(summary = "Logout",
        description = "Invalida o token JWT atual, encerrando a sessão do usuário.")
    public ResponseEntity<Map<String, String>> logout(
        @RequestHeader("Authorization") String authHeader,
        @RequestParam UUID userId
    ) {
        String token = authHeader.replace("Bearer ", "");
        authService.logout(userId, token);
        return ResponseEntity.ok(Map.of("message", "Logout realizado com sucesso"));
    }

    /**
     * Habilitar biometria (US02 CA1).
     */
    @PostMapping("/biometric/enable")
    @Operation(summary = "Habilitar autenticação biométrica",
        description = "Ativa biometria após primeiro login bem-sucedido por senha.")
    public ResponseEntity<Map<String, String>> enableBiometric(
        @RequestParam UUID userId,
        @RequestParam String biometricToken
    ) {
        authService.enableBiometric(userId, biometricToken);
        return ResponseEntity.ok(Map.of("message", "Biometria habilitada com sucesso"));
    }

    /** Extrai IP real do cliente (considera proxies) */
    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
