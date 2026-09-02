package com.kofre.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class FaturaImportacaoDtos {

    private FaturaImportacaoDtos() {
    }

    public record AnaliseFaturaResponse(
            String contaId,
            String contaNome,
            String nomeArquivo,
            String referencia,
            String cartaoFinal,
            LocalDate vencimento,
            LocalDate periodoInicio,
            LocalDate periodoFim,
            BigDecimal totalFatura,
            BigDecimal totalComprasIdentificadas,
            String provedorCategorizacao,
            String fonteExtracao,
            ResumoAnaliseResponse resumo,
            List<ItemPreviewResponse> itens,
            List<ItemIgnoradoResponse> itensIgnorados) {
    }

    public record ResumoAnaliseResponse(
            int totalItens,
            int totalSelecionados,
            int totalCategoriasNovas,
            int totalParceladasBanco,
            int totalParceladasExternas,
            int totalAvista,
            BigDecimal valorSelecionado,
            BigDecimal valorIgnorado) {
    }

    public record ItemPreviewResponse(
            String id,
            String descricao,
            BigDecimal valor,
            LocalDate dataLancamento,
            LocalDate dataCompraOriginal,
            String categoriaId,
            String categoriaNome,
            Boolean categoriaNova,
            String grupoCategoria,
            String tipoDespesaCategoria,
            String secaoOrigem,
            String tipoParcelamento,
            Integer parcelaAtual,
            Integer totalParcelas,
            Boolean selecionado,
            String observacao) {
    }

    public record ItemIgnoradoResponse(
            String descricao,
            BigDecimal valor,
            String secaoOrigem,
            String motivo) {
    }

    public record HistoricoImportacaoResponse(
            String id,
            String contaId,
            String contaNome,
            String referencia,
            String cartaoFinal,
            String nomeArquivo,
            LocalDate vencimento,
            BigDecimal totalFatura,
            BigDecimal valorImportadoPdf,
            int totalItensImportados,
            int totalLancamentosGerados,
            OffsetDateTime importadoEm,
            List<HistoricoImportacaoItemResponse> transacoes) {
    }

    public record HistoricoImportacaoItemResponse(
            String id,
            String descricao,
            BigDecimal valor,
            LocalDate dataReferencia,
            Integer parcelaAtual,
            Integer totalParcelas) {
    }

    public record ProcessarFaturaRequest(
            @NotBlank String contaId,
            @NotBlank String referencia,
            String nomeArquivo,
            String cartaoFinal,
            LocalDate vencimento,
            BigDecimal totalFatura,
            @NotEmpty List<@Valid ItemProcessarRequest> itens) {
    }

    public record ItemProcessarRequest(
            @NotBlank String id,
            @NotBlank String descricao,
            @NotNull BigDecimal valor,
            @NotNull LocalDate dataLancamento,
            LocalDate dataCompraOriginal,
            String categoriaId,
            String categoriaNome,
            Boolean categoriaNova,
            String grupoCategoria,
            String tipoDespesaCategoria,
            String secaoOrigem,
            String tipoParcelamento,
            Integer parcelaAtual,
            Integer totalParcelas,
            @Valid List<TransacaoDtos.TransacaoDivisaoRequest> divisoes,
            Boolean selecionado,
            String observacao) {
    }

    public record ProcessarFaturaResponse(
            String contaId,
            String contaNome,
            String referencia,
            int totalProcessado,
            BigDecimal valorTotalProcessado,
            int categoriasCriadas,
            List<String> categoriasCriadasNomes,
            List<String> transacaoIdsCriadas) {
    }
}
