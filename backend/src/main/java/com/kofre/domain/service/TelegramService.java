package com.kofre.domain.service;

import com.kofre.application.dto.TelegramDtos.TelegramConnectTokenResponse;
import com.kofre.application.dto.TelegramDtos.TelegramBridgeContextResponse;
import com.kofre.application.dto.TelegramDtos.TelegramLinkStatusResponse;
import com.kofre.domain.model.TelegramConnectionToken;
import com.kofre.domain.model.TelegramSession;
import com.kofre.domain.model.TelegramUserLink;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.TelegramConnectionTokenRepository;
import com.kofre.domain.repository.TelegramUserLinkRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import com.kofre.interfaces.security.HashTokenService;
import com.kofre.interfaces.security.TelegramProperties;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class TelegramService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UsuarioRepository usuarioRepository;
    private final TelegramConnectionTokenRepository telegramConnectionTokenRepository;
    private final TelegramUserLinkRepository telegramUserLinkRepository;
    private final TelegramSessionService telegramSessionService;
    private final HashTokenService hashTokenService;
    private final TelegramProperties telegramProperties;
    private final FirebaseTelegramService firebaseTelegramService;

    @Transactional
    public TelegramConnectTokenResponse gerarTokenDeConexao(UUID usuarioId) {
        return gerarTokenDeConexao(usuarioId, false);
    }

    @Transactional
    public TelegramConnectTokenResponse gerarTokenDeConexao(UUID usuarioId, boolean forcarNovoToken) {
        validarIntegracaoHabilitada();

        Usuario usuario = buscarUsuario(usuarioId);
        Optional<TelegramConnectionToken> tokenExistente = buscarTokenConexaoAtivo(usuarioId);
        if (tokenExistente.isPresent()) {
            TelegramConnectionToken connectionToken = tokenExistente.get();
            if (!forcarNovoToken && connectionToken.getTokenValor() != null && !connectionToken.getTokenValor().isBlank()) {
                return montarRespostaToken(connectionToken.getTokenValor(), connectionToken.getExpiraEm());
            }

            invalidarTokenExistente(connectionToken);
        }

        String token = String.format("%06d", RANDOM.nextInt(1_000_000));
        OffsetDateTime expiracao = OffsetDateTime.now(ZoneOffset.UTC).plus(telegramProperties.connectionTokenTtl());

        TelegramConnectionToken connectionToken = new TelegramConnectionToken();
        connectionToken.setUsuario(usuario);
        String tokenHash = hashTokenService.gerarHash(token);
        connectionToken.setTokenHash(tokenHash);
        connectionToken.setTokenValor(token);
        connectionToken.setExpiraEm(expiracao);
        connectionToken.setUtilizado(false);
        telegramConnectionTokenRepository.save(connectionToken);
        publicarTokenFirebaseSeConfigurado(usuario, tokenHash, expiracao);

        return montarRespostaToken(token, expiracao);
    }

    @Transactional(readOnly = true)
    public TelegramLinkStatusResponse consultarStatus(UUID usuarioId) {
        TelegramLinkStatusResponse statusFirebase = consultarStatusNoFirebase(usuarioId);
        if (statusFirebase != null) {
            return statusFirebase;
        }

        Optional<TelegramUserLink> link = telegramUserLinkRepository.findByUsuarioIdAndAtivoTrueAndExcluidoFalse(usuarioId);
        Optional<TelegramSession> sessao = link.flatMap(item -> telegramSessionService.buscarSessaoAtiva(item.getTelegramUserId()));

        return new TelegramLinkStatusResponse(
                link.isPresent(),
                sessao.isPresent(),
                link.map(TelegramUserLink::getTelegramChatId).map(this::mascarar).orElse(null),
                link.map(TelegramUserLink::getTelegramUserId).map(this::mascarar).orElse(null),
                sessao.map(TelegramSession::getExpiraEm).orElse(null),
                telegramProperties.botUsername(),
                buscarTokenAtivoParaStatus(usuarioId));
    }

    @Transactional
    public void desvincular(UUID usuarioId) {
        Optional<TelegramUserLink> linkOpt = telegramUserLinkRepository.findByUsuarioIdAndAtivoTrueAndExcluidoFalse(usuarioId);
        if (linkOpt.isEmpty()) {
            return;
        }

        TelegramUserLink link = linkOpt.get();
        link.setAtivo(false);
        link.setExcluido(true);
        telegramUserLinkRepository.save(link);
        telegramSessionService.invalidarSessoesDoUsuario(link.getUsuario());
        marcarDesvinculadoFirebaseSeConfigurado(link.getUsuario().getId().toString());
    }

    @Transactional
    public Usuario vincularPorToken(String token, String telegramChatId, String telegramUserId) {
        validarIntegracaoHabilitada();
        validarWhitelist(telegramUserId);

        String tokenHash = hashTokenService.gerarHash(token);
        TelegramConnectionToken connectionToken = telegramConnectionTokenRepository
                .findByTokenHashAndUtilizadoFalseAndExpiraEmAfter(tokenHash, OffsetDateTime.now(ZoneOffset.UTC))
                .orElseThrow(() -> new RegraDeNegocioException("Codigo de conexao invalido ou expirado"));

        Usuario usuario = connectionToken.getUsuario();

        telegramUserLinkRepository.findByUsuarioIdAndAtivoTrueAndExcluidoFalse(usuario.getId())
                .ifPresent(linkExistente -> {
                    linkExistente.setAtivo(false);
                    linkExistente.setExcluido(true);
                    telegramUserLinkRepository.save(linkExistente);
                });

        connectionToken.setUtilizado(true);
        telegramConnectionTokenRepository.save(connectionToken);

        TelegramUserLink link = new TelegramUserLink();
        link.setUsuario(usuario);
        link.setTelegramChatId(telegramChatId);
        link.setTelegramUserId(telegramUserId);
        link.setAtivo(true);
        telegramUserLinkRepository.save(link);

        telegramSessionService.criarOuRenovar(usuario, telegramUserId);
        log.info("Conta Telegram vinculada ao usuario {}", usuario.getId());
        return usuario;
    }

    @Transactional(readOnly = true)
    public TelegramBridgeContextResponse consultarContextoBot(String telegramUserId, String telegramChatId) {
        Optional<TelegramUserLink> linkOpt = telegramUserLinkRepository
                .findByTelegramUserIdAndTelegramChatIdAndAtivoTrueAndExcluidoFalse(telegramUserId, telegramChatId);

        if (linkOpt.isEmpty()) {
            return new TelegramBridgeContextResponse(
                    false,
                    false,
                    null,
                    null,
                    telegramChatId,
                    telegramUserId,
                    null);
        }

        TelegramUserLink link = linkOpt.get();
        Optional<TelegramSession> sessao = telegramSessionService.buscarSessaoAtiva(telegramUserId);

        return new TelegramBridgeContextResponse(
                true,
                sessao.isPresent(),
                link.getUsuario().getId().toString(),
                link.getUsuario().getNome(),
                link.getTelegramChatId(),
                link.getTelegramUserId(),
                sessao.map(TelegramSession::getExpiraEm).orElse(null));
    }

    @Transactional(readOnly = true)
    public boolean usuarioEstaVinculado(String telegramUserId, String telegramChatId) {
        return telegramUserLinkRepository
                .findByTelegramUserIdAndTelegramChatIdAndAtivoTrueAndExcluidoFalse(telegramUserId, telegramChatId)
                .isPresent();
    }

    @Transactional(readOnly = true)
    public boolean temSessaoAtiva(String telegramUserId) {
        return telegramSessionService.buscarSessaoAtiva(telegramUserId).isPresent();
    }

    private Usuario buscarUsuario(UUID usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .filter(usuario -> !Boolean.TRUE.equals(usuario.getExcluido()))
                .orElseThrow(() -> new RegraDeNegocioException("Usuario nao encontrado"));
    }

    private void validarIntegracaoHabilitada() {
        if (!telegramProperties.enabled()) {
            throw new RegraDeNegocioException("Integracao Telegram desabilitada");
        }
    }

    private void publicarTokenFirebaseSeConfigurado(Usuario usuario, String tokenHash, OffsetDateTime expiracao) {
        try {
            firebaseTelegramService.publicarTokenConexao(
                    tokenHash,
                    usuario.getId().toString(),
                    usuario.getNome(),
                    expiracao);
        } catch (RegraDeNegocioException ex) {
            log.debug("Token Telegram nao publicado no Firebase: {}", ex.getMessage());
        }
    }

    private TelegramLinkStatusResponse consultarStatusNoFirebase(UUID usuarioId) {
        try {
            TelegramBridgeContextResponse contexto = firebaseTelegramService.consultarContextoUsuario(usuarioId.toString());
            if (contexto.appUserId() == null) {
                return null;
            }

            return new TelegramLinkStatusResponse(
                    contexto.vinculado(),
                    contexto.sessaoAtiva(),
                    contexto.telegramChatId() != null ? mascarar(contexto.telegramChatId()) : null,
                    contexto.telegramUserId() != null ? mascarar(contexto.telegramUserId()) : null,
                    contexto.sessaoExpiraEm(),
                    telegramProperties.botUsername(),
                    buscarTokenAtivoParaStatus(usuarioId));
        } catch (RegraDeNegocioException ex) {
            log.debug("Status Telegram nao lido do Firebase: {}", ex.getMessage());
            return null;
        }
    }

    private void marcarDesvinculadoFirebaseSeConfigurado(String appUserId) {
        try {
            firebaseTelegramService.marcarDesvinculado(appUserId);
        } catch (RegraDeNegocioException ex) {
            log.debug("Desvinculo Telegram nao refletido no Firebase: {}", ex.getMessage());
        }
    }

    private void validarWhitelist(String telegramUserId) {
        if (telegramProperties.possuiAllowedUserId() && !telegramProperties.allowedUserId().equals(telegramUserId)) {
            throw new RegraDeNegocioException("Usuario Telegram nao autorizado");
        }
    }

    private Optional<TelegramConnectionToken> buscarTokenConexaoAtivo(UUID usuarioId) {
        return telegramConnectionTokenRepository
                .findFirstByUsuarioIdAndUtilizadoFalseAndExcluidoFalseAndExpiraEmAfterOrderByExpiraEmDesc(
                        usuarioId,
                        OffsetDateTime.now(ZoneOffset.UTC));
    }

    private TelegramConnectTokenResponse buscarTokenAtivoParaStatus(UUID usuarioId) {
        return buscarTokenConexaoAtivo(usuarioId)
                .filter(token -> token.getTokenValor() != null && !token.getTokenValor().isBlank())
                .map(token -> montarRespostaToken(token.getTokenValor(), token.getExpiraEm()))
                .orElse(null);
    }

    private TelegramConnectTokenResponse montarRespostaToken(String token, OffsetDateTime expiracao) {
        String comando = telegramProperties.botUsername() != null && !telegramProperties.botUsername().isBlank()
                ? "/conectar " + token + " @" + telegramProperties.botUsername()
                : "/conectar " + token;

        return new TelegramConnectTokenResponse(token, expiracao, comando);
    }

    private void invalidarTokenExistente(TelegramConnectionToken connectionToken) {
        connectionToken.setExcluido(true);
        connectionToken.setUtilizado(true);
        telegramConnectionTokenRepository.save(connectionToken);
        invalidarTokenFirebaseSeConfigurado(connectionToken.getTokenHash());
    }

    private String mascarar(String valor) {
        if (valor == null || valor.length() <= 4) {
            return valor;
        }

        return "*".repeat(Math.max(0, valor.length() - 4)) + valor.substring(valor.length() - 4);
    }

    private void invalidarTokenFirebaseSeConfigurado(String tokenHash) {
        try {
            firebaseTelegramService.invalidarTokenConexao(tokenHash);
        } catch (RegraDeNegocioException ex) {
            log.debug("Token Telegram nao invalidado no Firebase: {}", ex.getMessage());
        }
    }
}
