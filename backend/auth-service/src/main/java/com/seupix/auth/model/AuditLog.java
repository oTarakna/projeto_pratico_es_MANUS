package com.seupix.auth.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Log de auditoria para rastreabilidade de todas as ações do sistema.
 *
 * Histórias relacionadas: US09 (Auditoria Suporte), US33 (RN8 Login),
 * US31 (RN2 Conta Assistida), US30 (RN2 Remoção Responsável)
 */
@Entity
@Table(name = "audit_logs",
    indexes = {
        @Index(name = "idx_audit_user_id", columnList = "user_id"),
        @Index(name = "idx_audit_created_at", columnList = "created_at"),
        @Index(name = "idx_audit_action", columnList = "action")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** ID do usuário que realizou a ação */
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    /** Ação realizada */
    @Column(name = "action", nullable = false, length = 100)
    private String action;

    /** Detalhes da ação em formato JSON */
    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    /** IP de origem da requisição */
    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    /** User-Agent do cliente */
    @Column(name = "user_agent", length = 500)
    private String userAgent;

    /** Resultado da ação (SUCCESS, FAILURE, BLOCKED) */
    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false)
    private AuditResult result;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum AuditResult {
        SUCCESS, FAILURE, BLOCKED
    }
}
