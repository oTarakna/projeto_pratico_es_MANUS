package com.seupix.account.controller;

import com.seupix.account.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Controller de contas bancárias do SeuPix.
 *
 * Endpoints:
 * - GET /balance — US01 (Consulta saldo com ocultação)
 * - PATCH /balance/preference — US01 (Preferência de ocultar saldo)
 * - POST /limit/reduce — US03 (Redução imediata de limite)
 * - POST /limit/increase — US03 (Solicitação de aumento com janela BACEN)
 */
@RestController
@RequestMapping("/v1/accounts")
@RequiredArgsConstructor
@Tag(name = "Contas", description = "Gerenciamento de contas, saldo e limites")
public class AccountController {

    private final AccountService accountService;

    /**
     * Consulta saldo (US01).
     * Por padrão retorna saldo mascarado. Parâmetro reveal=true exibe o valor.
     */
    @GetMapping("/{userId}/balance")
    @Operation(summary = "Consultar saldo",
        description = "Retorna saldo mascarado por padrão (US01). Use reveal=true para exibir o valor real.")
    public ResponseEntity<AccountService.BalanceResponse> getBalance(
        @PathVariable UUID userId,
        @RequestParam(defaultValue = "false") boolean reveal
    ) {
        return ResponseEntity.ok(accountService.getBalance(userId, reveal));
    }

    /**
     * Atualiza preferência de ocultar saldo (US01 RN).
     */
    @PatchMapping("/{userId}/balance/preference")
    @Operation(summary = "Configurar ocultação de saldo",
        description = "Salva preferência de ocultar saldo no perfil do usuário (US01).")
    public ResponseEntity<Map<String, String>> updateHideBalancePreference(
        @PathVariable UUID userId,
        @RequestParam boolean hideBalance
    ) {
        accountService.updateHideBalancePreference(userId, hideBalance);
        String message = hideBalance
            ? "Saldo será ocultado por padrão"
            : "Saldo será exibido por padrão";
        return ResponseEntity.ok(Map.of("message", message));
    }

    /**
     * Redução imediata de limite diário (US03 RN).
     */
    @PostMapping("/{userId}/limit/reduce")
    @Operation(summary = "Reduzir limite diário",
        description = "Redução de limite é imediata (US03). Informe o novo limite desejado.")
    public ResponseEntity<AccountService.LimitUpdateResponse> reduceDailyLimit(
        @PathVariable UUID userId,
        @RequestParam BigDecimal newLimit
    ) {
        return ResponseEntity.ok(accountService.reduceDailyLimit(userId, newLimit));
    }

    /**
     * Solicitação de aumento de limite (US03 CA3).
     * Exige janela de segurança de 24h–48h (norma BACEN).
     */
    @PostMapping("/{userId}/limit/increase")
    @Operation(summary = "Solicitar aumento de limite",
        description = "Aumento de limite exige aprovação de 24h a 48h conforme norma BACEN (US03).")
    public ResponseEntity<AccountService.LimitUpdateResponse> requestLimitIncrease(
        @PathVariable UUID userId,
        @RequestParam BigDecimal requestedLimit
    ) {
        return ResponseEntity.ok(accountService.requestLimitIncrease(userId, requestedLimit));
    }
}
