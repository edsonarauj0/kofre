package com.kofre.interfaces.rest;

import com.kofre.application.dto.AuthDtos.CadastroRequest;
import com.kofre.application.dto.AuthDtos.AtualizarPreferenciasRequest;
import com.kofre.application.dto.AuthDtos.LoginRequest;
import com.kofre.application.dto.AuthDtos.RefreshTokenRequest;
import com.kofre.application.dto.AuthDtos.TokenResponse;
import com.kofre.application.dto.AuthDtos.UsuarioAutenticadoResponse;
import com.kofre.domain.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import com.kofre.interfaces.exception.SessaoInvalidaException;
import com.kofre.interfaces.security.CookieAuthService;

@RestController
@RequestMapping("/api/v1/autenticacao")
@RequiredArgsConstructor
@Tag(name = "Autenticação")
public class AutenticacaoController {

    private final AuthService authService;
    private final CookieAuthService cookieAuthService;

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastrar novo usuário")
    public UsuarioAutenticadoResponse cadastrar(@RequestBody @Valid CadastroRequest request) {
        return authService.cadastrar(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Realizar login com access token e refresh token")
    public ResponseEntity<TokenResponse> login(
            @RequestBody @Valid LoginRequest request,
            HttpServletResponse response) {
        TokenResponse tokens = authService.autenticar(request);
        return respostaAutenticacao(response, tokens);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renovar access token a partir do refresh token")
    public ResponseEntity<TokenResponse> refresh(
            @RequestBody(required = false) RefreshTokenRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse response) {
        TokenResponse tokens = authService.renovarToken(new RefreshTokenRequest(obterRefreshToken(request, servletRequest)));
        return respostaAutenticacao(response, tokens);
    }

    @PostMapping("/logout")
    @Operation(summary = "Invalidar sessão atual")
    public ResponseEntity<Void> logout(
            @RequestBody(required = false) RefreshTokenRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse response) {
        authService.logout(obterRefreshToken(request, servletRequest));
        cookieAuthService.limparCookiesAutenticacao(response);
        definirCabecalhosSemCache(response);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sessao")
    @Operation(summary = "Obter usuário autenticado da sessão atual")
    public UsuarioAutenticadoResponse sessao(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new SessaoInvalidaException("Sessão inválida ou expirada. Faça login novamente.");
        }
        return authService.obterSessaoPorEmail(authentication.getName());
    }

    @PutMapping("/preferencias")
    @Operation(summary = "Atualizar preferências do usuário autenticado")
    public UsuarioAutenticadoResponse atualizarPreferencias(
            Authentication authentication,
            @RequestBody @Valid AtualizarPreferenciasRequest request) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new SessaoInvalidaException("Sessão inválida ou expirada. Faça login novamente.");
        }
        return authService.atualizarPreferencias(authentication.getName(), request);
    }

    @GetMapping("/csrf")
    @Operation(summary = "Inicializar token CSRF para clientes web")
    public Map<String, String> csrf(CsrfToken csrfToken) {
        return Map.of(
                "headerName", csrfToken.getHeaderName(),
                "parameterName", csrfToken.getParameterName());
    }

    private String obterRefreshToken(RefreshTokenRequest request, HttpServletRequest servletRequest) {
        if (request != null && request.refreshToken() != null && !request.refreshToken().isBlank()) {
            return request.refreshToken();
        }

        return cookieAuthService.extrairRefreshToken(servletRequest)
                .orElseThrow(() -> new RegraDeNegocioException("Refresh token ausente"));
    }

    private ResponseEntity<TokenResponse> respostaAutenticacao(HttpServletResponse response, TokenResponse tokens) {
        definirCabecalhosSemCache(response);
        if (tokens.accessToken() != null) {
            cookieAuthService.adicionarAccessToken(response, tokens.accessToken());
        }
        if (tokens.refreshToken() != null) {
            cookieAuthService.adicionarRefreshToken(response, tokens.refreshToken());
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new TokenResponse(
                        null,
                        null,
                        tokens.tipo(),
                        tokens.expiresIn()));
    }

    private void definirCabecalhosSemCache(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");
    }
}
