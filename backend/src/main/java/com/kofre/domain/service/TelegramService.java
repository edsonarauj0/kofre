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
import java.util.HexFormat;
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

    @Transactional
    public TelegramConnectTokenResponse gerarTokenDeConexao(UUID usuarioId) {
        validarIntegracaoHabilitada();

        Usuario usuario = buscarUsuario(usuarioId);
        telegramConnectionTokenRepository.invalidarTokensAtivosDoUsuario(usuarioId);

        String token = String.format("%06d", RANDOM.nextInt(1_000_000));
        OffsetDateTime expiracao = OffsetDateTime.now(ZoneOffset.UTC).plus(telegramProperties.connectionTokenTtl());

        TelegramConnectionToken connectionToken = new TelegramConnectionToken();
        connectionToken.setUsuario(usuario);
        connectionToken.setTokenHash(hashTokenService.gerarHash(token));
        connectionToken.setExpiraEm(expiracao);
        connectionToken.setUtilizado(false);
        telegramConnectionTokenRepository.save(connectionToken);

        String comando = telegramProperties.botUsername() != null && !telegramProperties.botUsername().isBlank()
                ? "/conectar " + token + " @" + telegramProperties.botUsername()
                : "/conectar " + token;

        return new TelegramConnectTokenResponse(token, expiracao, comando);
    }

    @Transactional(readOnly = true)
    public TelegramLinkStatusResponse consultarStatus(UUID usuarioId) {
        Optional<TelegramUserLink> link = telegramUserLinkRepository.findByUsuarioIdAndAtivoTrueAndExcluidoFalse(usuarioId);
        Optional<TelegramSession> sessao = link.flatMap(item -> telegramSessionService.buscarSessaoAtiva(item.getTelegramUserId()));

        return new TelegramLinkStatusResponse(
                link.isPresent(),
                sessao.isPresent(),
                link.map(TelegramUserLink::getTelegramChatId).map(this::mascarar).orElse(null),
                link.map(TelegramUserLink::getTelegramUserId).map(this::mascarar).orElse(null),
                sessao.map(TelegramSession::getExpiraEm).orElse(null),
                telegramProperties.botUsername());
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

    private void validarWhitelist(String telegramUserId) {
        if (telegramProperties.possuiAllowedUserId() && !telegramProperties.allowedUserId().equals(telegramUserId)) {
            throw new RegraDeNegocioException("Usuario Telegram nao autorizado");
        }
    }

    private String mascarar(String valor) {
        if (valor == null || valor.length() <= 4) {
            return valor;
        }

        return "*".repeat(Math.max(0, valor.length() - 4)) + valor.substring(valor.length() - 4);
    }
}
