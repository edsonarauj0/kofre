package com.kofre.application.dto;

import com.kofre.domain.model.TipoConta;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public final class ContaDtos {

    private ContaDtos() {
    }

    public record ContaRequest(
            @NotBlank String nome,
            @NotNull TipoConta tipo,
            @NotBlank String instituicao,
            @NotNull BigDecimal saldoAtual,
            BigDecimal limiteCredito,
            Integer diaFechamento,
            Integer diaVencimento) {
    }

    public record ContaUpdateRequest(
            @NotBlank String nome,
            @NotBlank String instituicao,
            @NotNull BigDecimal saldoAtual,
            BigDecimal limiteCredito,
            Integer diaFechamento,
            Integer diaVencimento) {
    }

    public record ContaResponse(
            String id,
            String nome,
            TipoConta tipo,
            String instituicao,
            BigDecimal saldoAtual,
            BigDecimal limiteCredito,
            Integer diaFechamento,
            Integer diaVencimento) {
    }
}
