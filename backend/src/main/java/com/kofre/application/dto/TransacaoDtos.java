package com.kofre.application.dto;

import com.kofre.domain.model.TipoTransacao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class TransacaoDtos {

    private TransacaoDtos() {
    }

    public record TransacaoRequest(
            @NotBlank String descricao,
            @NotNull TipoTransacao tipo,
            @NotNull BigDecimal valor,
            @NotNull LocalDate dataLancamento,
            String observacao,
            @NotBlank String contaId,
            @NotBlank String categoriaId) {
    }

    public record TransacaoResponse(
            String id,
            String descricao,
            TipoTransacao tipo,
            BigDecimal valor,
            LocalDate dataLancamento,
            String observacao,
            String contaId,
            String categoriaId) {
    }
}
