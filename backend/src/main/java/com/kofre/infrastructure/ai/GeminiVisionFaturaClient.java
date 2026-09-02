package com.kofre.infrastructure.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Envia o PDF da fatura diretamente para o Gemini Vision (inline_data base64)
 * e obtém os lançamentos estruturados. Usado como caminho principal na análise;
 * o parser de regex é mantido como fallback.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class GeminiVisionFaturaClient {

    private static final String PROMPT = """
            Você é um analisador de faturas de cartão de crédito brasileiro.
            Analise o PDF da fatura e retorne APENAS JSON válido, sem markdown, sem comentários.

            Estrutura esperada:
            {
              "vencimento": "dd/MM/yyyy",
              "totalFatura": 0.00,
              "itens": [
                {
                  "descricao": "string",
                  "valor": 0.00,
                  "data": "dd/MM",
                  "parcelaAtual": null,
                  "totalParcelas": null,
                  "secao": "DESPESAS|PARCELAMENTOS|CREDITOS"
                }
              ]
            }

            Regras:
            - Inclua TODOS os lançamentos visíveis no detalhamento, incluindo créditos e pagamentos.
            - Para compras parceladas (ex: 01/12), preencha parcelaAtual e totalParcelas.
            - secao deve ser DESPESAS para compras normais, PARCELAMENTOS para parcelamentos anteriores
              e CREDITOS para pagamentos/estornos.
            - valor sempre positivo (número decimal com ponto, ex: 123.45).
            - data no formato dd/MM sem o ano.
            - vencimento no formato dd/MM/yyyy.
            - totalFatura é o total da fatura (valor a pagar). Se não encontrar, some os itens de DESPESAS e PARCELAMENTOS.
            - Não inclua linhas de cabeçalho, subtotais ou rodapé como itens.
            - Não inclua itens da seção "Compras parceladas - próximas faturas" ou qualquer projeção de ciclos futuros.
            - Se um campo não existir, use null.
            """;

    private final GeminiProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient = RestClient.builder().build();

    public Optional<FaturaVisionResult> analisar(byte[] pdfBytes) {
        if (!properties.configurado()) {
            log.debug("Gemini Vision não configurado, usando fallback regex");
            return Optional.empty();
        }

        try {
            String pdfBase64 = Base64.getEncoder().encodeToString(pdfBytes);

            Map<String, Object> payload = Map.of(
                    "contents", List.of(Map.of(
                            "parts", List.of(
                                    Map.of("inline_data", Map.of(
                                            "mime_type", "application/pdf",
                                            "data", pdfBase64)),
                                    Map.of("text", PROMPT)))),
                    "generationConfig", Map.of(
                            "temperature", 0.1,
                            "maxOutputTokens", 8192));

            @SuppressWarnings("unchecked")
            Map<String, Object> resposta = restClient.post()
                    .uri("%s/models/%s:generateContent?key=%s".formatted(
                            properties.baseUrl(),
                            properties.model(),
                            properties.apiKey()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            String texto = extrairTextoResposta(resposta);
            if (texto == null || texto.isBlank()) {
                log.warn("Gemini Vision retornou resposta vazia");
                return Optional.empty();
            }

            String json = extrairJson(texto);
            FaturaVisionResult result = objectMapper.readValue(json, FaturaVisionResult.class);

            if (result.itens() == null || result.itens().isEmpty()) {
                log.warn("Gemini Vision não identificou itens na fatura");
                return Optional.empty();
            }

            log.info("Gemini Vision extraiu {} itens da fatura", result.itens().size());
            return Optional.of(result);

        } catch (Exception ex) {
            log.warn("Falha na análise via Gemini Vision: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @SuppressWarnings("unchecked")
    private String extrairTextoResposta(Map<String, Object> resposta) {
        if (resposta == null) return null;

        Object candidates = resposta.get("candidates");
        if (!(candidates instanceof List<?> list) || list.isEmpty()) return null;

        Object first = list.get(0);
        if (!(first instanceof Map<?, ?> candidateMap)) return null;

        Object content = candidateMap.get("content");
        if (!(content instanceof Map<?, ?> contentMap)) return null;

        Object parts = contentMap.get("parts");
        if (!(parts instanceof List<?> partsList) || partsList.isEmpty()) return null;

        StringBuilder sb = new StringBuilder();
        for (Object part : partsList) {
            if (part instanceof Map<?, ?> partMap) {
                Object text = partMap.get("text");
                if (text instanceof String s) sb.append(s);
            }
        }
        return sb.toString();
    }

    private String extrairJson(String texto) {
        int inicio = texto.indexOf('{');
        int fim = texto.lastIndexOf('}');
        if (inicio < 0 || fim <= inicio) return texto;
        return texto.substring(inicio, fim + 1);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FaturaVisionResult(
            String vencimento,
            Double totalFatura,
            List<ItemVision> itens) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemVision(
            String descricao,
            Double valor,
            String data,
            Integer parcelaAtual,
            Integer totalParcelas,
            String secao) {
    }
}
