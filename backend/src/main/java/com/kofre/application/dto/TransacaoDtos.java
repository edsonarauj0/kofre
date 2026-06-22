package com.kofre.application.dto;

import com.kofre.domain.model.TipoTransacao;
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
            String meioPagamento,
            @NotBlank String contaId,
            @NotBlank String categoriaId,
            Integer quantidadeParcelas,
            List<TransacaoDivisaoRequest> divisoes) {
    }

    public record TransacaoDivisaoRequest(
            String nome,
            @NotNull BigDecimal valor,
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
            String meioPagamento,
            String contaId,
            String categoriaId,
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
            String perfilId,
            String perfilNome) {
    }
}
