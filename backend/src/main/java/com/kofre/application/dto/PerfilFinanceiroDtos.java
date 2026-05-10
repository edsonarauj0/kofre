package com.kofre.application.dto;

import jakarta.validation.constraints.NotBlank;

public final class PerfilFinanceiroDtos {

    private PerfilFinanceiroDtos() {
    }

    public record PerfilFinanceiroRequest(
            @NotBlank String nome) {
    }

    public record PerfilFinanceiroResponse(
            String id,
            String nome,
            boolean padrao) {
    }
}
