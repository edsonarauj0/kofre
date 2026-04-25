package com.kofre.interfaces.rest;

import com.kofre.application.dto.TelegramDtos.TelegramUpdateRequest;
import com.kofre.domain.service.TelegramBotService;
import com.kofre.interfaces.security.TelegramProperties;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
@RequestMapping("/webhook/telegram")
@RequiredArgsConstructor
public class TelegramWebhookController {

    private final TelegramBotService telegramBotService;
    private final TelegramProperties telegramProperties;

    @PostMapping
    public ResponseEntity<Void> receber(
            @RequestHeader(value = "X-Telegram-Bot-Api-Secret-Token", required = false) String secret,
            @RequestBody TelegramUpdateRequest update) {

        if (!telegramProperties.enabled()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        if (secret == null || !secret.equals(telegramProperties.webhookSecret())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        telegramBotService.processar(update);
        return ResponseEntity.ok().build();
    }
}
