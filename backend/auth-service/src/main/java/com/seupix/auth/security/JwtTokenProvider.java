package com.seupix.auth.security;

import com.seupix.auth.model.User;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Provedor de tokens JWT para autenticação stateless.
 * Implementa geração, validação e invalidação de tokens (RN6 US33).
 */
@Component
@Slf4j
public class JwtTokenProvider {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    @Value("${jwt.refresh-expiration}")
    private long refreshExpiration;

    /** Conjunto de tokens invalidados (blacklist) — em produção usar Redis */
    private final Set<String> invalidatedTokens = new HashSet<>();

    private Key getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes());
    }

    /**
     * Gera token de acesso JWT.
     *
     * @param user usuário autenticado
     * @return token JWT
     */
    public String generateToken(User user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + jwtExpiration);

        return Jwts.builder()
            .setSubject(user.getId().toString())
            .claim("role", user.getRole().name())
            .claim("fullName", user.getFullName())
            .claim("cpf", maskCpf(user.getCpf()))
            .setIssuedAt(now)
            .setExpiration(expiry)
            .signWith(getSigningKey(), SignatureAlgorithm.HS256)
            .compact();
    }

    /**
     * Gera refresh token de longa duração.
     *
     * @param user usuário autenticado
     * @return refresh token JWT
     */
    public String generateRefreshToken(User user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + refreshExpiration);

        return Jwts.builder()
            .setSubject(user.getId().toString())
            .claim("type", "REFRESH")
            .setIssuedAt(now)
            .setExpiration(expiry)
            .signWith(getSigningKey(), SignatureAlgorithm.HS256)
            .compact();
    }

    /**
     * Valida token JWT.
     *
     * @param token token a ser validado
     * @return true se válido
     */
    public boolean validateToken(String token) {
        if (invalidatedTokens.contains(token)) {
            return false;
        }
        try {
            Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Token JWT inválido: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Extrai ID do usuário do token.
     *
     * @param token token JWT
     * @return UUID do usuário
     */
    public UUID getUserIdFromToken(String token) {
        Claims claims = Jwts.parserBuilder()
            .setSigningKey(getSigningKey())
            .build()
            .parseClaimsJws(token)
            .getBody();
        return UUID.fromString(claims.getSubject());
    }

    /**
     * Extrai papel do usuário do token.
     *
     * @param token token JWT
     * @return papel do usuário
     */
    public String getRoleFromToken(String token) {
        Claims claims = Jwts.parserBuilder()
            .setSigningKey(getSigningKey())
            .build()
            .parseClaimsJws(token)
            .getBody();
        return claims.get("role", String.class);
    }

    /**
     * Invalida token (logout) — RN6 US33.
     * Em produção: armazenar em Redis com TTL igual ao tempo restante do token.
     *
     * @param token token a ser invalidado
     */
    public void invalidateToken(String token) {
        invalidatedTokens.add(token);
    }

    /** Mascara CPF para logs (LGPD) */
    private String maskCpf(String cpf) {
        if (cpf == null || cpf.length() < 11) return "***";
        return "***." + cpf.substring(3, 6) + ".***-**";
    }
}
