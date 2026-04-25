package com.kofre.application.dto;

import jakarta.validation.constraints.NotBlank;

public final class CategoriaDtos {

    private CategoriaDtos() {
    }

    public record CategoriaRequest(
            @NotBlank String nome,
            @NotBlank String cor,
            @NotBlank String icone) {
    }

    public record CategoriaResponse(
            String id,
            String nome,
            String cor,
            String icone) {
    }
}
