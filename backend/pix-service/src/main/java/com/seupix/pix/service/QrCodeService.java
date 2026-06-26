package com.seupix.pix.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.seupix.pix.dto.PixTransferRequest;
import com.seupix.pix.model.PixTransaction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Serviço de geração e decodificação de QR Code Pix.
 *
 * Histórias relacionadas:
 * - US06: Leitura de QR Code (decodificação)
 * - US17: Geração de QR Code para recebimento (tamanho ampliado - CA2)
 */
@Service
@Slf4j
public class QrCodeService {

    /**
     * Gera imagem de QR Code a partir de dados Pix (US17 CA2).
     * QR Code em tamanho ampliado no centro da tela.
     *
     * @param data payload Pix (EMV)
     * @param width largura em pixels
     * @param height altura em pixels
     * @return imagem PNG em bytes
     */
    public byte[] generateQrCode(String data, int width, int height) {
        try {
            QRCodeWriter qrCodeWriter = new QRCodeWriter();
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 2);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");

            BitMatrix bitMatrix = qrCodeWriter.encode(data, BarcodeFormat.QR_CODE, width, height, hints);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", outputStream);
            return outputStream.toByteArray();
        } catch (WriterException | IOException e) {
            log.error("Erro ao gerar QR Code: {}", e.getMessage());
            throw new RuntimeException("Não foi possível gerar o QR Code. Tente novamente.");
        }
    }

    /**
     * Decodifica payload de QR Code Pix (US06).
     * Extrai chave Pix, valor e outros dados do payload EMV.
     *
     * @param qrCodeData dados do QR Code lido pela câmera
     * @return requisição de transferência pré-preenchida
     */
    public PixTransferRequest decodePixQrCode(String qrCodeData) {
        if (qrCodeData == null || qrCodeData.isBlank()) {
            throw new IllegalArgumentException("Dados do QR Code inválidos ou vazios");
        }

        PixTransferRequest request = new PixTransferRequest();
        request.setQrCodeData(qrCodeData);
        request.setInitiationType(PixTransaction.InitiationType.QR_CODE);

        // Parser simplificado do payload EMV Pix
        // Em produção: usar biblioteca especializada para parsing completo
        try {
            String pixKey = extractPixKeyFromPayload(qrCodeData);
            BigDecimal amount = extractAmountFromPayload(qrCodeData);

            request.setReceiverPixKey(pixKey);
            if (amount != null) {
                request.setAmount(amount);
            }
        } catch (Exception e) {
            log.warn("Erro ao decodificar QR Code Pix: {}", e.getMessage());
            throw new IllegalArgumentException(
                "Não foi possível ler o QR Code. Verifique se é um código Pix válido ou use o Pix Copia e Cola.");
        }

        return request;
    }

    /** Extrai chave Pix do payload EMV */
    private String extractPixKeyFromPayload(String payload) {
        // Buscar campo 26 (Merchant Account Information) e extrair chave
        // Formato: 26XX0014BR.GOV.BCB.PIX01YYchave
        int idx = payload.indexOf("BR.GOV.BCB.PIX");
        if (idx == -1) {
            throw new IllegalArgumentException("QR Code não é um código Pix válido");
        }
        // Extrair chave após "01" + tamanho
        int keyStart = idx + "BR.GOV.BCB.PIX".length() + 4; // 01 + 2 dígitos de tamanho
        int keyLength = Integer.parseInt(payload.substring(keyStart - 2, keyStart));
        return payload.substring(keyStart, keyStart + keyLength);
    }

    /** Extrai valor do payload EMV */
    private BigDecimal extractAmountFromPayload(String payload) {
        // Campo 54: Transaction Amount
        int idx = payload.indexOf("54");
        if (idx == -1) return null;
        try {
            int length = Integer.parseInt(payload.substring(idx + 2, idx + 4));
            String amountStr = payload.substring(idx + 4, idx + 4 + length);
            return new BigDecimal(amountStr);
        } catch (Exception e) {
            return null;
        }
    }
}
