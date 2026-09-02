package com.kofre.application.dto;

import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.StatusPagamentoTransacao;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class TransacaoDtos {

    private TransacaoDtos() {
    }

    public record TransacaoRequest(
            @NotBlank String descricao,
            @NotNull TipoTransacao tipo,
            @NotNull BigDecimal valor,
            @NotNull LocalDate dataLancamento,
            String observacao,
            Boolean recorrente,
            String meioPagamento,
            @NotBlank String contaId,
            @NotBlank String categoriaId,
            Integer quantidadeParcelas,
            List<TransacaoDivisaoRequest> divisoes,
            StatusPagamentoTransacao statusPagamento,
            LocalDate dataVencimento,
            LocalDate dataAgendamentoPagamento,
            LocalDate dataPagamento,
            String contaPagamentoId,
            @Min(1) @Max(31) Integer diaRecorrenciaMensal) {
    }

    public record TransacaoDivisaoRequest(
            String nome,
            BigDecimal valor,
            BigDecimal percentual,
            String perfilId) {
    }

    public record TransacaoResponse(
            String id,
            String descricao,
            TipoTransacao tipo,
            BigDecimal valor,
            BigDecimal valorOriginal,
            LocalDate dataLancamento,
            String observacao,
            Boolean recorrente,
            String meioPagamento,
            String contaId,
            String contaPagamentoId,
            String categoriaId,
            StatusPagamentoTransacao statusPagamento,
            LocalDate dataVencimento,
            Integer diaRecorrenciaMensal,
            LocalDate dataAgendamentoPagamento,
            LocalDate dataPagamento,
            Boolean compartilhada,
            String grupoCompartilhamentoId,
            Boolean parcelada,
            Integer parcelaNumero,
            Integer parcelaTotal,
            String grupoParcelamentoId,
            List<TransacaoDivisaoResponse> divisoes) {
    }

    public record TransacaoDivisaoResponse(
            String id,
            String nome,
            BigDecimal valor,
            BigDecimal percentual,
            String perfilId,
            String perfilNome) {
    }

    public record StatusPagamentoUpdateRequest(
            @NotNull StatusPagamentoTransacao statusPagamento,
            LocalDate dataAgendamentoPagamento,
            LocalDate dataPagamento,
            String contaPagamentoId) {
    }
}
