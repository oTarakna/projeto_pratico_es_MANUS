package com.seupix.pix.integration;

import com.seupix.pix.dto.RecipientInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Integração com o DICT (Diretório de Identificadores de Contas Transacionais) do BACEN.
 *
 * Histórias relacionadas:
 * - US05: Consulta ao DICT em tempo real para confirmação de dados do destinatário
 * - US14: Consulta ao motor de antifraude e API do BACEN em tempo real
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DictIntegration {

    private final RestTemplate restTemplate;

    @Value("${bacen.dict.url:https://bacen.gov.br/api/pix/dict/v1}")
    private String dictBaseUrl;

    @Value("${bacen.dict.client-id:seupix-client}")
    private String clientId;

    /**
     * Consulta chave Pix no DICT em tempo real (US05 RN).
     *
     * @param pixKey chave Pix a ser consultada
     * @return informações do titular da chave
     */
    public RecipientInfo lookupKey(String pixKey) {
        log.info("Consultando DICT para chave Pix (tipo: {})", detectKeyType(pixKey));

        try {
            // Em produção: chamar API real do BACEN com certificado digital
            // String url = dictBaseUrl + "/entries/" + pixKey;
            // DictResponse response = restTemplate.getForObject(url, DictResponse.class);
            // return mapToRecipientInfo(response);

            // Stub para desenvolvimento
            return buildStubRecipient(pixKey);
        } catch (Exception e) {
            log.error("Erro ao consultar DICT: {}", e.getMessage());
            throw new RuntimeException("Não foi possível consultar os dados do destinatário. Tente novamente.");
        }
    }

    /**
     * Detecta o tipo de chave Pix.
     *
     * @param pixKey chave Pix
     * @return tipo da chave
     */
    public String detectKeyType(String pixKey) {
        if (pixKey == null) return "UNKNOWN";
        if (pixKey.matches("\\d{11}")) return "CPF";
        if (pixKey.matches("\\d{14}")) return "CNPJ";
        if (pixKey.contains("@")) return "EMAIL";
        if (pixKey.matches("\\+55\\d{10,11}")) return "PHONE";
        return "RANDOM";
    }

    /** Stub de resposta do DICT para desenvolvimento */
    private RecipientInfo buildStubRecipient(String pixKey) {
        return RecipientInfo.builder()
            .pixKey(pixKey)
            .pixKeyType(detectKeyType(pixKey))
            .fullName("João da Silva Santos")
            .cpf("12345678901")
            .cpfMasked("***.456.***-**")
            .bankName("Banco do Brasil")
            .bankCode("001")
            .agency("0001")
            .accountNumber("12345-6")
            .build();
    }
}
