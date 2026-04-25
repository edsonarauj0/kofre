package com.kofre.interfaces.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CookieAuthService {

    private static final String PATH_APLICACAO = "/";
    private static final String PATH_AUTENTICACAO = "/api/v1/autenticacao";

    private final CookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    public void adicionarAccessToken(HttpServletResponse response, String token) {
        adicionarCookie(
                response,
                cookieProperties.accessTokenNome(),
                token,
                PATH_APLICACAO,
                jwtProperties.expiracaoAccessToken(),
                true);
    }

    public void adicionarRefreshToken(HttpServletResponse response, String token) {
        adicionarCookie(
                response,
                cookieProperties.refreshTokenNome(),
                token,
                PATH_AUTENTICACAO,
                jwtProperties.expiracaoRefreshToken(),
                true);
    }

    public void limparCookiesAutenticacao(HttpServletResponse response) {
        limparAccessToken(response);
        expirarCookie(response, cookieProperties.refreshTokenNome(), PATH_AUTENTICACAO, true);
    }

    public void limparAccessToken(HttpServletResponse response) {
        expirarCookie(response, cookieProperties.accessTokenNome(), PATH_APLICACAO, true);
    }

    public Optional<String> extrairAccessToken(HttpServletRequest request) {
        return extrairCookie(request, cookieProperties.accessTokenNome());
    }

    public Optional<String> extrairRefreshToken(HttpServletRequest request) {
        return extrairCookie(request, cookieProperties.refreshTokenNome());
    }

    private Optional<String> extrairCookie(HttpServletRequest request, String nome) {
        if (request.getCookies() == null) {
            return Optional.empty();
        }

        return Arrays.stream(request.getCookies())
                .filter(cookie -> nome.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(valor -> valor != null && !valor.isBlank())
                .findFirst();
    }

    private void expirarCookie(HttpServletResponse response, String nome, String path, boolean httpOnly) {
        adicionarCookie(response, nome, "", path, Duration.ZERO, httpOnly);
    }

    private void adicionarCookie(
            HttpServletResponse response,
            String nome,
            String valor,
            String path,
            Duration maxAge,
            boolean httpOnly) {

        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(nome, valor)
                .httpOnly(httpOnly)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path(path)
                .maxAge(maxAge);

        if (cookieProperties.possuiDomainConfigurado()) {
            builder.domain(cookieProperties.domain());
        }

        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }
}
