package com.kofre.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record CadastroRequest(
            @NotBlank String nome,
            @NotBlank @Email String email,
            @NotBlank String senha) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String senha) {
    }

    public record RefreshTokenRequest(
            @NotBlank String refreshToken) {
    }

    public record TokenResponse(
            String accessToken,
            String refreshToken,
            String tipo,
            long expiresIn) {
    }

    public record UsuarioAutenticadoResponse(
            String id,
            String nome,
            String email,
            String moedaPadrao,
            String fusoHorario) {
    }

    public record AtualizarPreferenciasRequest(
            @NotBlank String moedaPadrao,
            @NotBlank String fusoHorario) {
    }
}
