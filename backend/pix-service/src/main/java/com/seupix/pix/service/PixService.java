package com.seupix.pix.service;

import com.seupix.pix.dto.PixTransferRequest;
import com.seupix.pix.dto.PixTransferResponse;
import com.seupix.pix.dto.RecipientInfo;
import com.seupix.pix.integration.DictIntegration;
import com.seupix.pix.integration.AntiFraudIntegration;
import com.seupix.pix.model.PixTransaction;
import com.seupix.pix.repository.PixTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Serviço de transferências Pix do SeuPix.
 *
 * Implementa:
 * - US05: Confirmação de dados do destinatário (consulta DICT em tempo real)
 * - US06: Leitura de QR Code Pix
 * - US07: Validação de valor (teclado numérico)
 * - US14: Alerta de risco antifraude
 * - US17: Geração de QR Code para recebimento
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PixService {

    private final PixTransactionRepository pixTransactionRepository;
    private final DictIntegration dictIntegration;
    private final AntiFraudIntegration antiFraudIntegration;
    private final QrCodeService qrCodeService;
    private final ReceiptService receiptService;
    private final RabbitTemplate rabbitTemplate;

    /** Score de risco que aciona alerta (US14) */
    private static final BigDecimal RISK_ALERT_THRESHOLD = new BigDecimal("0.5");
    /** Score de risco que bloqueia definitivamente (US14 RN) */
    private static final BigDecimal RISK_CRITICAL_THRESHOLD = new BigDecimal("0.9");

    /**
     * Consulta dados do destinatário no DICT (US05 RN).
     * Retorna nome e CPF parcial em destaque para confirmação.
     *
     * @param pixKey chave Pix do destinatário
     * @return informações do destinatário
     */
    @Transactional(readOnly = true)
    public RecipientInfo lookupRecipient(String pixKey) {
        log.info("Consultando DICT para chave: {}", maskPixKey(pixKey));

        RecipientInfo recipient = dictIntegration.lookupKey(pixKey);

        if (recipient == null) {
            throw new IllegalArgumentException(
                "Chave Pix não encontrada. Verifique os dados e tente novamente");
        }

        // Mascarar CPF (LGPD) — exibir apenas parte (US05 CA1)
        recipient.setCpfMasked(maskCpf(recipient.getCpf()));

        return recipient;
    }

    /**
     * Inicia transferência Pix com validação antifraude (US05, US14).
     *
     * @param request dados da transferência
     * @param senderUserId ID do usuário remetente
     * @return resposta com status e possível alerta de risco
     */
    @Transactional
    public PixTransferResponse initiateTransfer(PixTransferRequest request, UUID senderUserId) {
        // Validar valor (US07 RN)
        if (request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Valor deve ser maior que R$ 0,00");
        }

        // Consultar DICT (US05 RN)
        RecipientInfo recipient = lookupRecipient(request.getReceiverPixKey());

        // Verificar score de risco antifraude (US14 RN)
        BigDecimal fraudScore = antiFraudIntegration.calculateRiskScore(
            senderUserId, request.getReceiverPixKey(), request.getAmount());

        log.info("Score de risco para transação: {} (chave: {})",
            fraudScore, maskPixKey(request.getReceiverPixKey()));

        // Bloquear se risco crítico (US14 RN - Bloqueio definitivo)
        if (fraudScore.compareTo(RISK_CRITICAL_THRESHOLD) >= 0) {
            PixTransaction blockedTx = PixTransaction.builder()
                .senderUserId(senderUserId)
                .senderPixKey(request.getSenderPixKey())
                .receiverPixKey(request.getReceiverPixKey())
                .receiverName(recipient.getFullName())
                .receiverCpfMasked(recipient.getCpfMasked())
                .amount(request.getAmount())
                .description(request.getDescription())
                .status(PixTransaction.TransactionStatus.BLOCKED)
                .initiationType(request.getInitiationType())
                .fraudScore(fraudScore)
                .fraudAlertShown(true)
                .build();
            pixTransactionRepository.save(blockedTx);

            publishPixEvent(blockedTx, "PIX_BLOCKED");

            return PixTransferResponse.builder()
                .status(PixTransaction.TransactionStatus.BLOCKED)
                .fraudScore(fraudScore)
                .riskAlert(true)
                .riskCritical(true)
                .message("Esta transação foi bloqueada por apresentar risco muito alto de fraude. " +
                    "Se precisar de ajuda, acione o suporte.")
                .build();
        }

        // Criar transação pendente
        PixTransaction transaction = PixTransaction.builder()
            .senderUserId(senderUserId)
            .senderPixKey(request.getSenderPixKey())
            .receiverPixKey(request.getReceiverPixKey())
            .receiverName(recipient.getFullName())
            .receiverCpfMasked(recipient.getCpfMasked())
            .amount(request.getAmount())
            .description(request.getDescription())
            .status(PixTransaction.TransactionStatus.AWAITING_CONFIRM)
            .initiationType(request.getInitiationType())
            .fraudScore(fraudScore)
            .qrCodeData(request.getQrCodeData())
            .build();

        // Exibir alerta se score elevado (US14)
        boolean riskAlert = fraudScore.compareTo(RISK_ALERT_THRESHOLD) >= 0;
        if (riskAlert) {
            transaction.setFraudAlertShown(true);
            transaction.setStatus(PixTransaction.TransactionStatus.RISK_ALERT);
        }

        transaction = pixTransactionRepository.save(transaction);

        return PixTransferResponse.builder()
            .transactionId(transaction.getId())
            .status(transaction.getStatus())
            .recipientInfo(recipient)
            .amount(request.getAmount())
            .fraudScore(fraudScore)
            .riskAlert(riskAlert)
            .riskCritical(false)
            .message(riskAlert
                ? "Atenção! Esta transação apresenta características suspeitas. Revise os dados antes de confirmar."
                : "Confirme os dados da transferência")
            .build();
    }

    /**
     * Confirma transferência após revisão do usuário (US05 CA2).
     * Usuário clicou em "Sim, os dados estão corretos".
     *
     * @param transactionId ID da transação
     * @param confirmedDespiteRisk true se confirmou mesmo com alerta (US14 CA2)
     */
    @Transactional
    public PixTransferResponse confirmTransfer(UUID transactionId, boolean confirmedDespiteRisk) {
        PixTransaction transaction = pixTransactionRepository.findById(transactionId)
            .orElseThrow(() -> new IllegalArgumentException("Transação não encontrada"));

        if (transaction.getStatus() == PixTransaction.TransactionStatus.BLOCKED) {
            throw new IllegalStateException("Esta transação foi bloqueada por risco crítico");
        }

        if (transaction.isFraudAlertShown() && !confirmedDespiteRisk) {
            throw new IllegalStateException("Confirmação necessária para prosseguir com alerta de risco");
        }

        transaction.setUserConfirmedDespiteRisk(confirmedDespiteRisk);
        transaction.setStatus(PixTransaction.TransactionStatus.PROCESSING);
        transaction = pixTransactionRepository.save(transaction);

        // Publicar para processamento assíncrono via RabbitMQ
        publishPixEvent(transaction, "PIX_CONFIRMED");

        log.info("Transferência confirmada: {} (risco: {})", transactionId, transaction.getFraudScore());

        // Simular processamento (em produção: integrar com BACEN SPI)
        transaction.setStatus(PixTransaction.TransactionStatus.COMPLETED);
        transaction.setCompletedAt(LocalDateTime.now());
        transaction.setEndToEndId(generateEndToEndId());

        // Gerar comprovante (US13)
        String receiptUrl = receiptService.generateReceipt(transaction);
        transaction.setReceiptUrl(receiptUrl);
        transaction = pixTransactionRepository.save(transaction);

        publishPixEvent(transaction, "PIX_COMPLETED");

        return PixTransferResponse.builder()
            .transactionId(transaction.getId())
            .status(PixTransaction.TransactionStatus.COMPLETED)
            .amount(transaction.getAmount())
            .endToEndId(transaction.getEndToEndId())
            .receiptUrl(transaction.getReceiptUrl())
            .message("Pix enviado com sucesso!")
            .build();
    }

    /**
     * Gera QR Code para recebimento de Pix (US17).
     *
     * @param userId ID do usuário
     * @param pixKey chave Pix do usuário
     * @param amount valor da cobrança (opcional)
     * @return QR Code em base64 e código Pix Copia e Cola
     */
    @Transactional
    public QrCodeResponse generateReceivingQrCode(UUID userId, String pixKey, BigDecimal amount) {
        String pixPayload = buildPixPayload(pixKey, amount);
        byte[] qrCodeImage = qrCodeService.generateQrCode(pixPayload, 400, 400);

        log.info("QR Code gerado para recebimento: userId={}, amount={}", userId, amount);

        return QrCodeResponse.builder()
            .qrCodeBase64(java.util.Base64.getEncoder().encodeToString(qrCodeImage))
            .pixCopyPaste(pixPayload)
            .pixKey(pixKey)
            .amount(amount)
            .build();
    }

    /**
     * Decodifica QR Code Pix (US06).
     *
     * @param qrCodeData dados do QR Code lido
     * @return informações do pagamento
     */
    public PixTransferRequest decodeQrCode(String qrCodeData) {
        return qrCodeService.decodePixQrCode(qrCodeData);
    }

    /** Constrói payload Pix (EMV) para QR Code */
    private String buildPixPayload(String pixKey, BigDecimal amount) {
        // Implementação do padrão EMV QR Code do BACEN
        StringBuilder payload = new StringBuilder();
        payload.append("000201"); // Payload Format Indicator
        payload.append("010212"); // Point of Initiation Method: dynamic
        // Merchant Account Information (Pix)
        String pixInfo = "0014BR.GOV.BCB.PIX01" + pixKey.length() + pixKey;
        payload.append(String.format("26%02d%s", pixInfo.length(), pixInfo));
        payload.append("52040000"); // Merchant Category Code
        payload.append("5303986"); // Transaction Currency (BRL)
        if (amount != null && amount.compareTo(BigDecimal.ZERO) > 0) {
            String amountStr = String.format("%.2f", amount);
            payload.append(String.format("54%02d%s", amountStr.length(), amountStr));
        }
        payload.append("5802BR"); // Country Code
        payload.append("6304"); // CRC16 placeholder
        // Em produção: calcular CRC16 real
        return payload.toString();
    }

    /** Publica evento Pix no RabbitMQ */
    private void publishPixEvent(PixTransaction tx, String eventType) {
        try {
            String message = String.format(
                "{\"eventType\":\"%s\",\"transactionId\":\"%s\",\"senderUserId\":\"%s\"," +
                "\"amount\":%s,\"status\":\"%s\"}",
                eventType, tx.getId(), tx.getSenderUserId(), tx.getAmount(), tx.getStatus());
            rabbitTemplate.convertAndSend("pix.events", message);
        } catch (Exception e) {
            log.warn("Falha ao publicar evento Pix: {}", e.getMessage());
        }
    }

    /** Gera ID end-to-end do BACEN */
    private String generateEndToEndId() {
        return "E" + UUID.randomUUID().toString().replace("-", "").substring(0, 31);
    }

    /** Mascara chave Pix para logs */
    private String maskPixKey(String key) {
        if (key == null || key.length() < 4) return "***";
        return key.substring(0, 3) + "***" + key.substring(key.length() - 3);
    }

    /** Mascara CPF (LGPD) */
    private String maskCpf(String cpf) {
        if (cpf == null || cpf.length() < 11) return "***";
        return "***." + cpf.substring(3, 6) + ".***-**";
    }

    /** DTO de resposta de QR Code */
    @lombok.Builder
    @lombok.Data
    public static class QrCodeResponse {
        private String qrCodeBase64;
        private String pixCopyPaste;
        private String pixKey;
        private BigDecimal amount;
    }
}
