package com.seupix.support.controller;

import com.seupix.support.service.SupportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Controller de suporte do SeuPix.
 *
 * Endpoints:
 * - POST /support/session — US08 (Iniciar sessão de suporte com compartilhamento de tela)
 * - POST /support/export — US34 (Exportar extratos em lote)
 * - GET /support/diagnostic/{userId} — US08 CA3 (Diagnóstico da última ação)
 *
 * Todos os endpoints requerem MFA (US09).
 */
@RestController
@RequestMapping("/v1/support")
@RequiredArgsConstructor
@Tag(name = "Suporte", description = "Ferramentas para especialistas de suporte (requer MFA)")
public class SupportController {

    private final SupportService supportService;

    /**
     * Inicia sessão de suporte com compartilhamento de tela (US08).
     * Campos sensíveis são mascarados automaticamente (US08 RN).
     */
    @PostMapping("/session")
    @Operation(summary = "Iniciar sessão de suporte",
        description = "Inicia compartilhamento de tela com o usuário. Campos sensíveis mascarados (US08).")
    public ResponseEntity<SupportService.SupportSessionResponse> initiateSupportSession(
        @RequestHeader("X-User-Id") UUID supportSpecialistId,
        @RequestParam UUID userId,
        @RequestParam boolean userConsentGiven
    ) {
        return ResponseEntity.ok(
            supportService.initiateSupportSession(supportSpecialistId, userId, userConsentGiven));
    }

    /**
     * Exporta extratos em lote com filtros avançados (US34).
     */
    @PostMapping("/export")
    @Operation(summary = "Exportar extratos em lote",
        description = "Exporta extratos com filtros de período, tipo e status. Admin requerido para exportações massivas (US34).")
    public ResponseEntity<SupportService.ExportResult> exportStatements(
        @RequestHeader("X-User-Id") UUID supportSpecialistId,
        @RequestParam(defaultValue = "false") boolean isAdmin,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
        @RequestParam(required = false) String transactionType,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) UUID userId,
        @RequestParam(defaultValue = "false") boolean massExport
    ) {
        SupportService.ExportFilters filters = SupportService.ExportFilters.builder()
            .startDate(startDate)
            .endDate(endDate)
            .transactionType(transactionType)
            .status(status)
            .userId(userId)
            .massExport(massExport)
            .build();

        return ResponseEntity.ok(supportService.exportStatements(supportSpecialistId, isAdmin, filters));
    }

    /**
     * Diagnóstico da última ação do usuário (US08 CA3).
     */
    @GetMapping("/diagnostic/{userId}")
    @Operation(summary = "Diagnóstico da última ação",
        description = "Exibe por que a última ação do usuário falhou para auxiliar o suporte (US08 CA3).")
    public ResponseEntity<SupportService.ActionDiagnostic> getLastActionDiagnostic(
        @PathVariable UUID userId
    ) {
        return ResponseEntity.ok(supportService.getLastActionDiagnostic(userId));
    }
}
