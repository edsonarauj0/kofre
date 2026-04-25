package com.kofre.interfaces.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Slf4j
@RequiredArgsConstructor
public class FiltroJwt extends OncePerRequestFilter {

    private static final Set<String> ROTAS_PUBLICAS = Set.of(
            "/api/v1/autenticacao/login",
            "/api/v1/autenticacao/cadastro",
            "/api/v1/autenticacao/refresh",
            "/api/v1/autenticacao/csrf",
            "/swagger-ui.html",
            "/api-docs");

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final CookieAuthService cookieAuthService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
                || ROTAS_PUBLICAS.stream().anyMatch(servletPath::startsWith);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        String tokenCookie = cookieAuthService.extrairAccessToken(request).orElse(null);
        String token = extrairTokenBearer(authorizationHeader);

        if (token == null || token.isBlank()) {
            token = tokenCookie;
        }

        if (token == null || token.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        if (token.chars().filter(caractere -> caractere == '.').count() != 2) {
            SecurityContextHolder.clearContext();
            filterChain.doFilter(request, response);
            return;
        }

        try {
            String email = jwtService.extrairSubject(token);

            if (email != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(email);
                if (jwtService.tokenValido(token, userDetails.getUsername()) && !jwtService.ehRefreshToken(token)) {
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            userDetails,
                            null,
                            userDetails.getAuthorities());
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    cookieAuthService.adicionarAccessToken(response, jwtService.gerarAccessToken(userDetails.getUsername()));
                }
            }
        } catch (JwtException | IllegalArgumentException ex) {
            SecurityContextHolder.clearContext();
            cookieAuthService.limparAccessToken(response);
            log.debug("Token JWT ignorado por formato inválido ou expirado: {}", ex.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private String extrairTokenBearer(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return null;
        }

        return authorizationHeader.substring(7);
    }
}
