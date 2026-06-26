package com.seupix.pix.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidade de transação Pix.
 *
 * Histórias relacionadas:
 * - US05: Confirmação de dados do destinatário
 * - US06: Leitura de QR Code
 * - US07: Teclado numérico para valores
 * - US13: Comprovante ampliado
 * - US14: Alerta de risco antifraude
 * - US15: Compartilhamento de comprovante
 * - US16: Extrato com nomes amigáveis
 */
@Entity
@Table(name = "pix_transactions",
    indexes = {
        @Index(name = "idx_pix_sender_id", columnList = "sender_user_id"),
        @Index(name = "idx_pix_receiver_key", columnList = "receiver_pix_key"),
        @Index(name = "idx_pix_created_at", columnList = "created_at"),
        @Index(name = "idx_pix_status", columnList = "status"),
        @Index(name = "idx_pix_end_to_end_id", columnList = "end_to_end_id")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PixTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** ID do usuário remetente */
    @Column(name = "sender_user_id", nullable = false)
    private UUID senderUserId;

    /** Chave Pix do remetente */
    @Column(name = "sender_pix_key", nullable = false, length = 255)
    private String senderPixKey;

    /** Chave Pix do destinatário */
    @Column(name = "receiver_pix_key", nullable = false, length = 255)
    private String receiverPixKey;

    /** Nome do destinatário (vindo do DICT - US05) */
    @Column(name = "receiver_name", nullable = false)
    private String receiverName;

    /** CPF parcial do destinatário mascarado (US05 CA1, LGPD) */
    @Column(name = "receiver_cpf_masked", length = 14)
    private String receiverCpfMasked;

    /** Valor da transação */
    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    /** Descrição/mensagem da transação */
    @Column(name = "description", length = 140)
    private String description;

    /** Status da transação */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private TransactionStatus status = TransactionStatus.PENDING;

    /** Tipo de iniciação da transação */
    @Enumerated(EnumType.STRING)
    @Column(name = "initiation_type", nullable = false)
    @Builder.Default
    private InitiationType initiationType = InitiationType.MANUAL;

    /** ID end-to-end do BACEN */
    @Column(name = "end_to_end_id", unique = true, length = 32)
    private String endToEndId;

    /**
     * Score de risco do motor antifraude (US14).
     * 0.0 = sem risco, 1.0 = risco crítico
     */
    @Column(name = "fraud_score", precision = 5, scale = 4)
    private BigDecimal fraudScore;

    /**
     * Alerta de risco exibido ao usuário (US14).
     */
    @Column(name = "fraud_alert_shown", nullable = false)
    @Builder.Default
    private boolean fraudAlertShown = false;

    /**
     * Usuário confirmou mesmo com alerta de risco (US14 CA2).
     */
    @Column(name = "user_confirmed_despite_risk", nullable = false)
    @Builder.Default
    private boolean userConfirmedDespiteRisk = false;

    /** Dados do QR Code (US06, US17) */
    @Column(name = "qr_code_data", columnDefinition = "TEXT")
    private String qrCodeData;

    /** Comprovante gerado (URL ou base64 - US13, US15) */
    @Column(name = "receipt_url", length = 500)
    private String receiptUrl;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public enum TransactionStatus {
        PENDING,           // Aguardando confirmação
        AWAITING_CONFIRM,  // Aguardando confirmação do usuário (US05)
        RISK_ALERT,        // Alerta de risco exibido (US14)
        PROCESSING,        // Em processamento no BACEN
        COMPLETED,         // Concluída com sucesso
        FAILED,            // Falhou
        CANCELLED,         // Cancelada pelo usuário
        BLOCKED            // Bloqueada por risco crítico (US14)
    }

    public enum InitiationType {
        MANUAL,    // Digitação manual da chave
        QR_CODE,   // Leitura de QR Code (US06)
        COPY_PASTE // Pix Copia e Cola (US06 CA5)
    }
}
