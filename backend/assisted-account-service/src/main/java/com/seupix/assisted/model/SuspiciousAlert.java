package com.seupix.assisted.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidade de aviso de transação suspeita enviado pelo tutor ao idoso.
 *
 * Histórias relacionadas:
 * - US26: Envio de aviso de transação suspeita
 *   - RN3: Armazenamento com data, hora, tutor e descrição
 *   - RN4: Idoso vê apenas seus próprios alertas
 *   - RN5: Impedimento de avisos duplicados em curto intervalo
 */
@Entity
@Table(name = "suspicious_alerts",
    indexes = {
        @Index(name = "idx_alert_elderly_id", columnList = "elderly_user_id"),
        @Index(name = "idx_alert_tutor_id", columnList = "tutor_user_id"),
        @Index(name = "idx_alert_created_at", columnList = "created_at")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuspiciousAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** ID do idoso destinatário do aviso */
    @Column(name = "elderly_user_id", nullable = false)
    private UUID elderlyUserId;

    /** ID do tutor que enviou o aviso */
    @Column(name = "tutor_user_id", nullable = false)
    private UUID tutorUserId;

    /** Nome do tutor para exibição */
    @Column(name = "tutor_name", nullable = false)
    private String tutorName;

    /** ID da transação suspeita (opcional) */
    @Column(name = "transaction_id")
    private UUID transactionId;

    /** Valor da transação suspeita */
    @Column(name = "transaction_amount", precision = 15, scale = 2)
    private java.math.BigDecimal transactionAmount;

    /** Descrição do aviso */
    @Column(name = "description", nullable = false, length = 500)
    private String description;

    /** Aviso lido pelo idoso */
    @Column(name = "read_by_elderly", nullable = false)
    @Builder.Default
    private boolean readByElderly = false;

    /** Data de leitura */
    @Column(name = "read_at")
    private LocalDateTime readAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
