package com.seupix.pix.service;

import com.seupix.pix.model.PixTransaction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

/**
 * Serviço de geração de comprovantes de transações Pix.
 *
 * Histórias relacionadas:
 * - US13: Comprovante ampliado (fonte mínima 20px, alto contraste)
 * - US15: Compartilhamento de comprovante via apps do dispositivo
 */
@Service
@Slf4j
public class ReceiptService {

    private static final DateTimeFormatter DATE_FORMATTER =
        DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

    /**
     * Gera comprovante da transação (US13).
     * Retorna URL do comprovante em PDF ou imagem de alta resolução.
     *
     * Critérios de aceitação US13:
     * - CA1: Informações principais com fonte mínima de 20px
     * - CA2: Contraste seguindo padrões de acessibilidade (WCAG AA)
     * - CA3: Botão "Imprimir/Salvar PDF" mantendo formatação legível
     *
     * @param transaction transação concluída
     * @return URL do comprovante gerado
     */
    public String generateReceipt(PixTransaction transaction) {
        log.info("Gerando comprovante para transação: {}", transaction.getId());

        // Em produção: gerar PDF com iText/Apache PDFBox e armazenar no S3
        // Garantir: fonte mínima 20px, alto contraste, formatação acessível

        String receiptData = buildReceiptData(transaction);

        // Simular URL do S3
        String receiptUrl = String.format(
            "https://seupix-receipts.s3.amazonaws.com/receipts/%s.pdf",
            transaction.getId());

        log.info("Comprovante gerado: {}", receiptUrl);
        return receiptUrl;
    }

    /**
     * Constrói dados do comprovante em formato estruturado.
     * Usado para geração de PDF e compartilhamento (US15).
     *
     * @param transaction transação
     * @return dados formatados do comprovante
     */
    public String buildReceiptData(PixTransaction transaction) {
        StringBuilder receipt = new StringBuilder();
        receipt.append("=== COMPROVANTE PIX ===\n\n");
        receipt.append(String.format("Valor: R$ %.2f\n", transaction.getAmount()));
        receipt.append(String.format("Para: %s\n", transaction.getReceiverName()));
        receipt.append(String.format("CPF: %s\n", transaction.getReceiverCpfMasked()));
        receipt.append(String.format("Chave Pix: %s\n", maskPixKey(transaction.getReceiverPixKey())));

        if (transaction.getCompletedAt() != null) {
            receipt.append(String.format("Data: %s\n",
                transaction.getCompletedAt().format(DATE_FORMATTER)));
        }

        if (transaction.getEndToEndId() != null) {
            receipt.append(String.format("ID da transação: %s\n", transaction.getEndToEndId()));
        }

        if (transaction.getDescription() != null && !transaction.getDescription().isBlank()) {
            receipt.append(String.format("Descrição: %s\n", transaction.getDescription()));
        }

        receipt.append("\nSeuPix - Banco Digital para Todos");
        return receipt.toString();
    }

    private String maskPixKey(String key) {
        if (key == null || key.length() < 4) return "***";
        return key.substring(0, 3) + "***" + key.substring(key.length() - 3);
    }
}
