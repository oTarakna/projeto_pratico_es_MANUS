package com.seupix.pix.controller;

import com.seupix.pix.dto.PixTransferRequest;
import com.seupix.pix.dto.PixTransferResponse;
import com.seupix.pix.dto.RecipientInfo;
import com.seupix.pix.service.PixService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Controller de transferências Pix do SeuPix.
 *
 * Endpoints:
 * - GET /recipient — US05 (Consultar destinatário no DICT)
 * - POST /transfer — US05, US07 (Iniciar transferência com validação antifraude)
 * - POST /transfer/{id}/confirm — US05 CA2 (Confirmar dados)
 * - GET /qrcode/receive — US17 (Gerar QR Code para recebimento)
 * - POST /qrcode/decode — US06 (Decodificar QR Code lido)
 */
@RestController
@RequestMapping("/v1/pix")
@RequiredArgsConstructor
@Tag(name = "Pix", description = "Transferências, QR Code e comprovantes Pix")
public class PixController {

    private final PixService pixService;

    /**
     * Consulta dados do destinatário no DICT (US05).
     * Retorna nome em negrito e CPF mascarado para confirmação.
     */
    @GetMapping("/recipient")
    @Operation(summary = "Consultar destinatário Pix",
        description = "Busca nome e CPF do destinatário no DICT em tempo real (US05).")
    public ResponseEntity<RecipientInfo> lookupRecipient(@RequestParam String pixKey) {
        return ResponseEntity.ok(pixService.lookupRecipient(pixKey));
    }

    /**
     * Inicia transferência Pix com validação antifraude (US05, US07, US14).
     */
    @PostMapping("/transfer")
    @Operation(summary = "Iniciar transferência Pix",
        description = "Valida destinatário, verifica limite e score de risco antifraude (US05, US07, US14).")
    public ResponseEntity<PixTransferResponse> initiateTransfer(
        @Valid @RequestBody PixTransferRequest request,
        @RequestHeader("X-User-Id") UUID senderUserId
    ) {
        return ResponseEntity.ok(pixService.initiateTransfer(request, senderUserId));
    }

    /**
     * Confirma transferência após revisão (US05 CA2).
     * Usuário clicou em "Sim, os dados estão corretos".
     */
    @PostMapping("/transfer/{transactionId}/confirm")
    @Operation(summary = "Confirmar transferência Pix",
        description = "Confirma após revisão dos dados do destinatário (US05 CA2).")
    public ResponseEntity<PixTransferResponse> confirmTransfer(
        @PathVariable UUID transactionId,
        @RequestParam(defaultValue = "false") boolean confirmedDespiteRisk
    ) {
        return ResponseEntity.ok(pixService.confirmTransfer(transactionId, confirmedDespiteRisk));
    }

    /**
     * Gera QR Code para recebimento (US17).
     * QR Code dinâmico com valor e chave Pix principal.
     */
    @GetMapping("/qrcode/receive")
    @Operation(summary = "Gerar QR Code para recebimento",
        description = "Gera QR Code ampliado com valor da cobrança e Pix Copia e Cola (US17).")
    public ResponseEntity<PixService.QrCodeResponse> generateReceivingQrCode(
        @RequestHeader("X-User-Id") UUID userId,
        @RequestParam String pixKey,
        @RequestParam(required = false) BigDecimal amount
    ) {
        return ResponseEntity.ok(pixService.generateReceivingQrCode(userId, pixKey, amount));
    }

    /**
     * Decodifica QR Code Pix lido pela câmera (US06).
     */
    @PostMapping("/qrcode/decode")
    @Operation(summary = "Decodificar QR Code Pix",
        description = "Extrai dados de pagamento do QR Code lido pela câmera (US06).")
    public ResponseEntity<PixTransferRequest> decodeQrCode(@RequestParam String qrCodeData) {
        return ResponseEntity.ok(pixService.decodeQrCode(qrCodeData));
    }
}
