package com.seupix.pix.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Integração com o motor antifraude Python do SeuPix.
 *
 * Histórias relacionadas:
 * - US14: Consulta ao motor de antifraude e API do BACEN em tempo real
 *   - Alerta acionado se chave Pix com score de risco elevado
 *   - Bloqueio definitivo se risco "Crítico"
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AntiFraudIntegration {

    private final RestTemplate restTemplate;

    @Value("${antifraude.service.url:http://localhost:8090}")
    private String antiFraudServiceUrl;

    /**
     * Calcula score de risco para uma transação Pix (US14 RN).
     *
     * Score:
     * - 0.0 a 0.49: Baixo risco (transação normal)
     * - 0.50 a 0.89: Risco elevado (exibe alerta - US14 CA1)
     * - 0.90 a 1.0: Risco crítico (bloqueia definitivamente - US14 RN)
     *
     * @param senderUserId ID do remetente
     * @param receiverPixKey chave Pix do destinatário
     * @param amount valor da transação
     * @return score de risco entre 0.0 e 1.0
     */
    public BigDecimal calculateRiskScore(UUID senderUserId, String receiverPixKey, BigDecimal amount) {
        try {
            String url = antiFraudServiceUrl + "/api/v1/risk/score";
            Map<String, Object> request = Map.of(
                "sender_user_id", senderUserId.toString(),
                "receiver_pix_key", receiverPixKey,
                "amount", amount,
                "timestamp", java.time.Instant.now().toString()
            );

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(url, request, Map.class);

            if (response != null && response.containsKey("risk_score")) {
                return new BigDecimal(response.get("risk_score").toString());
            }
        } catch (Exception e) {
            log.warn("Serviço antifraude indisponível, usando score padrão: {}", e.getMessage());
        }

        // Fallback: score baixo se serviço indisponível
        return new BigDecimal("0.1");
    }

    /**
     * Reporta transação suspeita ao motor antifraude.
     *
     * @param transactionId ID da transação
     * @param reportedByTutor se foi reportada pelo tutor (US26)
     */
    public void reportSuspiciousTransaction(UUID transactionId, boolean reportedByTutor) {
        try {
            String url = antiFraudServiceUrl + "/api/v1/reports";
            Map<String, Object> request = Map.of(
                "transaction_id", transactionId.toString(),
                "reported_by_tutor", reportedByTutor,
                "timestamp", java.time.Instant.now().toString()
            );
            restTemplate.postForObject(url, request, Map.class);
            log.info("Transação reportada ao antifraude: {}", transactionId);
        } catch (Exception e) {
            log.warn("Falha ao reportar transação suspeita: {}", e.getMessage());
        }
    }
}
