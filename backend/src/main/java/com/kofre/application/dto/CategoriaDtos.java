package com.kofre.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class CategoriaDtos {

    private CategoriaDtos() {
    }

    public record CategoriaRequest(
            @NotBlank String nome,
            @NotBlank String cor,
            @NotBlank String icone,
            String tipo,
            String grupo,
            Boolean ocultarRelatorios,
            String tipoDespesa) {
    }

    public record GrupoCategoriaRequest(
            @NotBlank String grupo) {
    }

    public record GrupoCategoriaVisibilityRequest(
            @NotNull Boolean ocultarRelatorios) {
    }

    public record CategoriaResponse(
            String id,
            String nome,
            String cor,
            String icone,
            String tipo,
            String grupo,
            Boolean ocultarRelatorios,
            String tipoDespesa) {
    }
}
