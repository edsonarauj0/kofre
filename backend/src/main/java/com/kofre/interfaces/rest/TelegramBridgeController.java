package com.kofre.interfaces.rest;

import com.kofre.application.dto.TelegramDtos.TelegramBridgeConnectRequest;
import com.kofre.application.dto.TelegramDtos.TelegramBridgeContextResponse;
import com.kofre.domain.service.TelegramService;
import com.kofre.interfaces.security.TelegramProperties;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@Hidden
@RestController
@RequestMapping("/api/v1/telegram/bridge")
@RequiredArgsConstructor
public class TelegramBridgeController {

    private final TelegramService telegramService;
    private final TelegramProperties telegramProperties;

    @PostMapping("/connect")
    public TelegramBridgeContextResponse conectar(
            @RequestHeader("X-Kofre-Internal-Secret") String internalSecret,
            @RequestBody TelegramBridgeConnectRequest request) {

        validarSecret(internalSecret);
        telegramService.vincularPorToken(
                request.token(),
                request.telegramChatId(),
                request.telegramUserId());

        return telegramService.consultarContextoBot(request.telegramUserId(), request.telegramChatId());
    }

    @GetMapping("/context")
    public TelegramBridgeContextResponse contexto(
            @RequestHeader("X-Kofre-Internal-Secret") String internalSecret,
            @RequestParam String telegramChatId,
            @RequestParam String telegramUserId) {

        validarSecret(internalSecret);
        return telegramService.consultarContextoBot(telegramUserId, telegramChatId);
    }

    private void validarSecret(String internalSecret) {
        if (telegramProperties.bridgeSecret() == null
                || telegramProperties.bridgeSecret().isBlank()
                || !telegramProperties.bridgeSecret().equals(internalSecret)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Chave interna do gateway Telegram invalida");
        }
    }
}
