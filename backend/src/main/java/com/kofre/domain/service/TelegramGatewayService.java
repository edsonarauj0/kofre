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

    public void enviarMensagemUsuario(Usuario usuario, String texto) {
        if (telegramProperties.gatewayBaseUrl() == null || telegramProperties.gatewayBaseUrl().isBlank()) {
            throw new RegraDeNegocioException("Gateway Telegram nao configurado");
        }

        TelegramUserLink link = telegramUserLinkRepository.findByUsuarioIdAndAtivoTrueAndExcluidoFalse(usuario.getId())
                .orElseThrow(() -> new RegraDeNegocioException("Usuario ainda nao vinculou o Telegram"));

        RestClient.create(telegramProperties.gatewayBaseUrl())
                .post()
                .uri("/api/telegram/send")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Kofre-Internal-Secret", telegramProperties.bridgeSecret())
                .body(new TelegramGatewaySendRequest(
                        usuario.getId().toString(),
                        link.getTelegramChatId(),
                        texto,
                        Map.of("origin", "backend_java")))
                .retrieve()
                .toBodilessEntity();
    }
}
