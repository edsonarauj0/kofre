package com.kofre.domain.service;

import com.kofre.application.dto.TelegramDtos.TelegramGatewaySendRequest;
import com.kofre.domain.model.TelegramUserLink;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.TelegramUserLinkRepository;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import com.kofre.interfaces.security.TelegramProperties;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
@RequiredArgsConstructor
public class TelegramGatewayService {

    private final TelegramUserLinkRepository telegramUserLinkRepository;
    private final TelegramProperties telegramProperties;
    private final FirebaseTelegramService firebaseTelegramService;

    public void enviarMensagemUsuario(Usuario usuario, String texto) {
        if (telegramProperties.gatewayBaseUrl() == null || telegramProperties.gatewayBaseUrl().isBlank()) {
            throw new RegraDeNegocioException("Gateway Telegram nao configurado");
        }

        DestinoTelegram destino = resolverDestino(usuario);

        RestClient.create(telegramProperties.gatewayBaseUrl())
                .post()
                .uri("/api/telegram/send")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Kofre-Internal-Secret", telegramProperties.bridgeSecret())
                .body(new TelegramGatewaySendRequest(
                        usuario.getId().toString(),
                        destino.chatId(),
                        texto,
                        Map.of("origin", "backend_java")))
                .retrieve()
                .toBodilessEntity();
    }

    private DestinoTelegram resolverDestino(Usuario usuario) {
        return telegramUserLinkRepository.findByUsuarioIdAndAtivoTrueAndExcluidoFalse(usuario.getId())
                .map(link -> new DestinoTelegram(link.getTelegramChatId(), link.getTelegramUserId()))
                .orElseGet(() -> buscarDestinoNoFirebase(usuario.getId()));
    }

    private DestinoTelegram buscarDestinoNoFirebase(UUID usuarioId) {
        Map<String, Object> estado = firebaseTelegramService.buscarUsuarioTelegram(usuarioId.toString());
        String chatId = estado.get("currentTelegramChatId") instanceof String valor ? valor : null;
        String userId = estado.get("currentTelegramUserId") instanceof String valor ? valor : null;

        if (chatId == null || chatId.isBlank() || userId == null || userId.isBlank()) {
            throw new RegraDeNegocioException("Usuario ainda nao vinculou o Telegram");
        }

        return new DestinoTelegram(chatId, userId);
    }

    private record DestinoTelegram(
            String chatId,
            String userId) {
    }
}
