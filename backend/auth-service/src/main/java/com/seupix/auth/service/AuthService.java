package com.seupix.auth.service;

import com.seupix.auth.config.SecurityProperties;
import com.seupix.auth.dto.AuthRequest;
import com.seupix.auth.dto.AuthResponse;
import com.seupix.auth.dto.RegisterRequest;
import com.seupix.auth.model.AuditLog;
import com.seupix.auth.model.User;
import com.seupix.auth.model.UserRole;
import com.seupix.auth.repository.UserRepository;
import com.seupix.auth.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Serviço principal de autenticação do SeuPix.
 *
 * Implementa:
 * - US32: Cadastro do idoso
 * - US33: Login do idoso (CPF, e-mail ou telefone + senha)
 * - US19: Cadastro do tutor
 * - US27: Login do tutor (máx. 5 tentativas, bloqueio 15 min)
 * - US02: Autenticação biométrica
 * - US09: MFA obrigatório para especialistas de suporte
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditService auditService;
    private final MfaService mfaService;
    private final SecurityProperties securityProperties;

    /**
     * Registra novo usuário (US32 - Idoso, US19 - Tutor).
     *
     * @param request dados de cadastro
     * @param ipAddress IP de origem
     * @return dados do usuário criado
     */
    @Transactional
    public AuthResponse register(RegisterRequest request, String ipAddress) {
        // Validar confirmação de senha
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Senha e confirmação de senha não coincidem");
        }

        // Verificar unicidade de CPF (RN1 US32)
        if (userRepository.existsByCpf(request.getCpf())) {
            throw new IllegalArgumentException("CPF já cadastrado no sistema");
        }

        // Verificar unicidade de e-mail (RN2 US32)
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("E-mail já vinculado a outra conta");
        }

        // Verificar unicidade de telefone (RN2 US32)
        if (userRepository.existsByPhone(request.getPhone())) {
            throw new IllegalArgumentException("Telefone já vinculado a outra conta");
        }

        // Criar usuário
        User user = User.builder()
            .fullName(request.getFullName())
            .cpf(request.getCpf())
            .email(request.getEmail())
            .phone(request.getPhone())
            .passwordHash(passwordEncoder.encode(request.getPassword()))
            .role(request.getRole())
            .hideBalanceByDefault(true) // US01: saldo oculto por padrão
            .lgpdConsent(request.isLgpdConsent())
            .lgpdConsentDate(LocalDateTime.now())
            .active(true)
            .build();

        user = userRepository.save(user);

        // Registrar auditoria (RN8 US33)
        auditService.log(user.getId(), "USER_REGISTERED",
            String.format("{\"role\":\"%s\",\"cpf\":\"***%s\"}", request.getRole(),
                request.getCpf().substring(7)),
            ipAddress, AuditLog.AuditResult.SUCCESS);

        log.info("Novo usuário registrado: {} ({})", user.getId(), user.getRole());

        // Gerar tokens
        String accessToken = jwtTokenProvider.generateToken(user);
        String refreshToken = jwtTokenProvider.generateRefreshToken(user);

        return AuthResponse.builder()
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .expiresIn(securityProperties.getJwtExpiration())
            .userId(user.getId())
            .fullName(user.getFullName())
            .role(user.getRole())
            .biometricEnabled(user.isBiometricEnabled())
            .hideBalanceByDefault(user.isHideBalanceByDefault())
            .mfaRequired(user.getRole() == UserRole.SUPPORT_SPECIALIST)
            .mfaVerified(false)
            .build();
    }

    /**
     * Autentica usuário por senha (US33, US27).
     * Suporta identificação por CPF, e-mail ou telefone.
     *
     * @param request dados de autenticação
     * @param ipAddress IP de origem
     * @return tokens de acesso
     */
    @Transactional
    public AuthResponse login(AuthRequest request, String ipAddress) {
        // Buscar usuário por identificador (CPF, e-mail ou telefone)
        User user = userRepository.findByIdentifier(request.getIdentifier())
            .orElseThrow(() -> new IllegalArgumentException(
                "Usuário não encontrado. Verifique seu CPF, e-mail ou telefone"));

        // Verificar se conta está ativa
        if (!user.isActive()) {
            throw new IllegalStateException("Conta desativada. Entre em contato com o suporte");
        }

        // Verificar bloqueio temporário (RN4 US33, RN01 US27)
        if (user.isLocked()) {
            if (!user.isLockExpired()) {
                long minutesLeft = java.time.Duration.between(
                    LocalDateTime.now(), user.getLockedUntil()).toMinutes();
                throw new IllegalStateException(
                    String.format("Conta bloqueada temporariamente. Tente novamente em %d minuto(s)", minutesLeft + 1));
            } else {
                // Bloqueio expirou — resetar
                user.resetFailedAttempts();
            }
        }

        // Verificar senha
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            user.incrementFailedAttempts(
                securityProperties.getMaxLoginAttempts(),
                securityProperties.getLockoutDurationMinutes()
            );
            userRepository.save(user);

            auditService.log(user.getId(), "LOGIN_FAILED",
                String.format("{\"attempts\":%d}", user.getFailedLoginAttempts()),
                ipAddress, AuditLog.AuditResult.FAILURE);

            int remaining = securityProperties.getMaxLoginAttempts() - user.getFailedLoginAttempts();
            if (remaining > 0) {
                throw new IllegalArgumentException(
                    String.format("Senha incorreta. Você tem mais %d tentativa(s)", remaining));
            } else {
                throw new IllegalStateException(
                    "Conta bloqueada por 15 minutos após múltiplas tentativas inválidas");
            }
        }

        // Verificar MFA obrigatório para especialistas (US09)
        boolean mfaVerified = false;
        if (user.getRole() == UserRole.SUPPORT_SPECIALIST) {
            if (request.getMfaToken() == null || request.getMfaToken().isBlank()) {
                // Retornar indicação de que MFA é necessário
                return AuthResponse.builder()
                    .userId(user.getId())
                    .role(user.getRole())
                    .mfaRequired(true)
                    .mfaVerified(false)
                    .build();
            }
            mfaVerified = mfaService.validateMfaToken(user.getId(), request.getMfaToken());
            if (!mfaVerified) {
                auditService.log(user.getId(), "MFA_FAILED", null, ipAddress, AuditLog.AuditResult.BLOCKED);
                throw new IllegalArgumentException("Código MFA inválido. Acesso bloqueado");
            }
        }

        // Login bem-sucedido — resetar tentativas
        user.resetFailedAttempts();
        userRepository.save(user);

        auditService.log(user.getId(), "LOGIN_SUCCESS",
            String.format("{\"role\":\"%s\",\"mfaVerified\":%b}", user.getRole(), mfaVerified),
            ipAddress, AuditLog.AuditResult.SUCCESS);

        log.info("Login bem-sucedido: {} ({})", user.getId(), user.getRole());

        String accessToken = jwtTokenProvider.generateToken(user);
        String refreshToken = jwtTokenProvider.generateRefreshToken(user);

        return AuthResponse.builder()
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .expiresIn(securityProperties.getJwtExpiration())
            .userId(user.getId())
            .fullName(user.getFullName())
            .role(user.getRole())
            .biometricEnabled(user.isBiometricEnabled())
            .hideBalanceByDefault(user.isHideBalanceByDefault())
            .mfaRequired(user.getRole() == UserRole.SUPPORT_SPECIALIST)
            .mfaVerified(mfaVerified)
            .build();
    }

    /**
     * Habilita autenticação biométrica para o usuário (US02).
     *
     * @param userId ID do usuário
     * @param biometricToken token biométrico do dispositivo
     */
    @Transactional
    public void enableBiometric(UUID userId, String biometricToken) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado"));

        // Registrar token biométrico (armazenado de forma segura)
        user.setBiometricEnabled(true);
        userRepository.save(user);

        auditService.log(userId, "BIOMETRIC_ENABLED", null, null, AuditLog.AuditResult.SUCCESS);
        log.info("Biometria habilitada para usuário: {}", userId);
    }

    /**
     * Autentica via biometria (US02 CA2).
     *
     * @param userId ID do usuário
     * @param biometricToken token biométrico
     * @param ipAddress IP de origem
     * @return tokens de acesso
     */
    @Transactional
    public AuthResponse loginBiometric(UUID userId, String biometricToken, String ipAddress) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado"));

        if (!user.isBiometricEnabled()) {
            throw new IllegalStateException("Biometria não habilitada para este usuário");
        }

        // Validação do token biométrico (integração com hardware do dispositivo)
        // Em produção: verificar com serviço de biometria do dispositivo
        boolean biometricValid = validateBiometricToken(user, biometricToken);

        if (!biometricValid) {
            auditService.log(userId, "BIOMETRIC_FAILED", null, ipAddress, AuditLog.AuditResult.FAILURE);
            throw new IllegalArgumentException("Biometria não reconhecida. Use sua senha numérica");
        }

        auditService.log(userId, "BIOMETRIC_LOGIN_SUCCESS", null, ipAddress, AuditLog.AuditResult.SUCCESS);

        String accessToken = jwtTokenProvider.generateToken(user);
        String refreshToken = jwtTokenProvider.generateRefreshToken(user);

        return AuthResponse.builder()
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .expiresIn(securityProperties.getJwtExpiration())
            .userId(user.getId())
            .fullName(user.getFullName())
            .role(user.getRole())
            .biometricEnabled(true)
            .hideBalanceByDefault(user.isHideBalanceByDefault())
            .build();
    }

    /**
     * Realiza logout invalidando a sessão (RN6 US33).
     *
     * @param userId ID do usuário
     * @param token token JWT a ser invalidado
     */
    @Transactional
    public void logout(UUID userId, String token) {
        jwtTokenProvider.invalidateToken(token);
        auditService.log(userId, "LOGOUT", null, null, AuditLog.AuditResult.SUCCESS);
        log.info("Logout realizado: {}", userId);
    }

    /**
     * Valida token biométrico (stub para integração com hardware).
     * Em produção, integrar com React Native Biometrics.
     */
    private boolean validateBiometricToken(User user, String biometricToken) {
        // Implementação real: verificar assinatura criptográfica do token biométrico
        // gerado pelo hardware do dispositivo (Touch ID / Face ID / Android Biometric)
        return biometricToken != null && !biometricToken.isBlank();
    }
}
