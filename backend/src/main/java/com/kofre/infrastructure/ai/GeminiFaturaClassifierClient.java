package com.kofre.infrastructure.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
@Slf4j
@RequiredArgsConstructor
public class GeminiFaturaClassifierClient {

    private static final String JSON_RESPONSE_SHAPE = """
            {
              "itens": [
                {
                  "id": "string",
                  "categoriaNome": "string",
                  "grupoCategoria": "string",
                  "tipoDespesaCategoria": "FIXA|VARIAVEL"
                }
              ]
            }
            """;

    private final GeminiProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient = RestClient.builder().build();

    public Optional<RespostaCategorizacaoGemini> categorizar(
            List<ItemParaClassificar> itens,
            List<CategoriaDisponivel> categoriasDisponiveis) {

        if (!properties.configurado() || itens.isEmpty()) {
            return Optional.empty();
        }

        try {
            String prompt = montarPrompt(itens, categoriasDisponiveis);
            Map<String, Object> payload = Map.of(
                    "contents", List.of(Map.of(
                            "parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", Map.of(
                            "temperature", 0.15,
                            "maxOutputTokens", 4096));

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
                return Optional.empty();
            }

            String json = extrairJson(texto);
            return Optional.of(objectMapper.readValue(json, RespostaCategorizacaoGemini.class));
        } catch (Exception ex) {
            log.warn("Falha ao categorizar fatura com Gemini: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private String montarPrompt(
            List<ItemParaClassificar> itens,
            List<CategoriaDisponivel> categoriasDisponiveis) throws Exception {

        String categoriasJson = objectMapper.writeValueAsString(categoriasDisponiveis);
        String itensJson = objectMapper.writeValueAsString(itens);

        return """
                Você está categorizando lançamentos de uma fatura de cartão de crédito em PT-BR.
                Responda APENAS com JSON válido, sem markdown, sem comentários e sem texto extra.

                Estrutura esperada:
                %s

                Regras:
                - Todas as linhas representam despesas.
                - Se existir uma categoria adequada na lista fornecida, reutilize exatamente o nome existente.
                - Se não existir categoria adequada, proponha um nome curto em português.
                - Parcelamentos continuam na mesma categoria da compra original.
                - Use grupoCategoria curto e objetivo.
                - tipoDespesaCategoria deve ser FIXA ou VARIAVEL.
                - Não invente IDs.

                Categorias existentes:
                %s

                Itens da fatura:
                %s
                """.formatted(JSON_RESPONSE_SHAPE, categoriasJson, itensJson);
    }

    @SuppressWarnings("unchecked")
    private String extrairTextoResposta(Map<String, Object> resposta) {
        if (resposta == null) {
            return null;
        }

        Object candidatesObject = resposta.get("candidates");
        if (!(candidatesObject instanceof List<?> candidates) || candidates.isEmpty()) {
            return null;
        }

        Object firstCandidate = candidates.get(0);
        if (!(firstCandidate instanceof Map<?, ?> candidateMap)) {
            return null;
        }

        Object contentObject = candidateMap.get("content");
        if (!(contentObject instanceof Map<?, ?> contentMap)) {
            return null;
        }

        Object partsObject = contentMap.get("parts");
        if (!(partsObject instanceof List<?> parts) || parts.isEmpty()) {
            return null;
        }

        StringBuilder builder = new StringBuilder();
        for (Object part : parts) {
            if (part instanceof Map<?, ?> partMap) {
                Object text = partMap.get("text");
                if (text instanceof String texto) {
                    builder.append(texto);
                }
            }
        }

        return builder.toString();
    }

    private String extrairJson(String texto) {
        int inicio = texto.indexOf('{');
        int fim = texto.lastIndexOf('}');

        if (inicio < 0 || fim <= inicio) {
            return texto;
        }

        return texto.substring(inicio, fim + 1);
    }

    public record ItemParaClassificar(
            String id,
            String descricao,
            String secaoOrigem,
            String tipoParcelamento,
            Integer parcelaAtual,
            Integer totalParcelas) {
    }

    public record CategoriaDisponivel(
            String id,
            String nome,
            String grupo,
            String tipoDespesa) {
    }

    public record RespostaCategorizacaoGemini(
            List<ItemCategoriaGemini> itens) {
    }

    public record ItemCategoriaGemini(
            String id,
            String categoriaNome,
            String grupoCategoria,
            String tipoDespesaCategoria) {
    }
}
