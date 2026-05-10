package com.kofre.domain.service;

import com.kofre.application.dto.AuthDtos.CadastroRequest;
import com.kofre.application.dto.AuthDtos.LoginRequest;
import com.kofre.application.dto.AuthDtos.RefreshTokenRequest;
import com.kofre.application.dto.AuthDtos.TokenResponse;
import com.kofre.application.dto.AuthDtos.UsuarioAutenticadoResponse;
import com.kofre.application.dto.AuthDtos.AtualizarPreferenciasRequest;
import com.kofre.domain.model.TokenAtualizacao;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.TokenAtualizacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.infrastructure.cache.CacheSessaoService;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import com.kofre.interfaces.security.HashTokenService;
import com.kofre.interfaces.security.JwtProperties;
import com.kofre.interfaces.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final TokenAtualizacaoRepository tokenAtualizacaoRepository;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final HashTokenService hashTokenService;
    private final CacheSessaoService cacheSessaoService;
    private final PerfilFinanceiroService perfilFinanceiroService;

    @Transactional
    public UsuarioAutenticadoResponse cadastrar(CadastroRequest request) {
        usuarioRepository.findByEmailAndExcluidoFalse(request.email())
                .ifPresent(usuario -> {
                    throw new RegraDeNegocioException("Já existe um usuário com este email");
                });

        Usuario usuario = new Usuario();
        usuario.setNome(request.nome());
        usuario.setEmail(request.email());
        usuario.setSenha(passwordEncoder.encode(request.senha()));
        usuario = usuarioRepository.save(usuario);
        perfilFinanceiroService.inicializarPerfilPadrao(usuario);

        return new UsuarioAutenticadoResponse(
                usuario.getId().toString(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getMoedaPadrao(),
                usuario.getFusoHorario());
    }

    @Transactional
    public TokenResponse autenticar(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.senha()));

        Usuario usuario = usuarioRepository.findByEmailAndExcluidoFalse(request.email())
                .orElseThrow(() -> new RegraDeNegocioException("Credenciais inválidas"));

        return gerarTokens(usuario);
    }

    @Transactional
    public TokenResponse renovarToken(RefreshTokenRequest request) {
        if (!jwtService.ehRefreshToken(request.refreshToken())) {
            throw new RegraDeNegocioException("Token de atualização inválido");
        }

        String refreshTokenHash = hashTokenService.gerarHash(request.refreshToken());

        TokenAtualizacao tokenAtualizacao = tokenAtualizacaoRepository.findByTokenAndRevogadoFalse(refreshTokenHash)
                .orElseThrow(() -> new RegraDeNegocioException("Refresh token não encontrado ou revogado"));

        Usuario usuario = tokenAtualizacao.getUsuario();

        if (!cacheSessaoService.sessaoValida(usuario.getId().toString(), refreshTokenHash)) {
            throw new RegraDeNegocioException("Sessão expirada ou inválida");
        }

        tokenAtualizacao.setRevogado(true);
        tokenAtualizacaoRepository.save(tokenAtualizacao);

        return gerarTokens(usuario);
    }

    @Transactional
    public void logout(String refreshToken) {
        String refreshTokenHash = hashTokenService.gerarHash(refreshToken);

        tokenAtualizacaoRepository.findByTokenAndRevogadoFalse(refreshTokenHash)
                .ifPresent(token -> {
                    token.setRevogado(true);
                    tokenAtualizacaoRepository.save(token);
                    cacheSessaoService.invalidarSessao(token.getUsuario().getId().toString());
                });
    }

    private TokenResponse gerarTokens(Usuario usuario) {
        String accessToken = jwtService.gerarAccessToken(usuario.getEmail());
        String refreshToken = jwtService.gerarRefreshToken(usuario.getEmail());
        String refreshTokenHash = hashTokenService.gerarHash(refreshToken);

        TokenAtualizacao tokenAtualizacao = new TokenAtualizacao();
        tokenAtualizacao.setToken(refreshTokenHash);
        tokenAtualizacao.setUsuario(usuario);
        tokenAtualizacao.setExpiraEm(jwtService.extrairExpiracao(refreshToken));
        tokenAtualizacaoRepository.save(tokenAtualizacao);

        cacheSessaoService.registrarSessao(
                usuario.getId().toString(),
                refreshTokenHash,
                jwtProperties.expiracaoRefreshToken());

        return new TokenResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtProperties.expiracaoAccessToken().toSeconds());
    }

    @Transactional(readOnly = true)
    public UsuarioAutenticadoResponse obterSessaoPorEmail(String email) {
        Usuario usuario = usuarioRepository.findByEmailAndExcluidoFalse(email)
                .orElseThrow(() -> new RegraDeNegocioException("Usuário autenticado não encontrado"));

        return new UsuarioAutenticadoResponse(
                usuario.getId().toString(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getMoedaPadrao(),
                usuario.getFusoHorario());
    }

    @Transactional
    public UsuarioAutenticadoResponse atualizarPreferencias(String email, AtualizarPreferenciasRequest request) {
        Usuario usuario = usuarioRepository.findByEmailAndExcluidoFalse(email)
                .orElseThrow(() -> new RegraDeNegocioException("Usuário autenticado não encontrado"));

        usuario.setMoedaPadrao(request.moedaPadrao().trim().toUpperCase());
        usuario.setFusoHorario(request.fusoHorario().trim());
        usuario = usuarioRepository.save(usuario);

        return new UsuarioAutenticadoResponse(
                usuario.getId().toString(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getMoedaPadrao(),
                usuario.getFusoHorario());
    }
}
