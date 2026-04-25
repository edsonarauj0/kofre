package com.kofre.interfaces.rest;

import com.kofre.application.dto.TelegramDtos.TelegramConnectTokenResponse;
import com.kofre.application.dto.TelegramDtos.TelegramLinkStatusResponse;
import com.kofre.domain.service.TelegramService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/telegram")
@RequiredArgsConstructor
@Tag(name = "Telegram")
public class TelegramController extends BaseController {

    private final TelegramService telegramService;

    @PostMapping("/connect-token")
    @Operation(summary = "Gerar token temporario para conectar o Telegram")
    public TelegramConnectTokenResponse gerarToken(Authentication authentication) {
        return telegramService.gerarTokenDeConexao(obterUsuarioId(authentication));
    }

    @GetMapping("/status")
    @Operation(summary = "Consultar status do vinculo Telegram")
    public TelegramLinkStatusResponse status(Authentication authentication) {
        return telegramService.consultarStatus(obterUsuarioId(authentication));
    }

    @DeleteMapping("/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desvincular conta Telegram")
    public void desvincular(Authentication authentication) {
        telegramService.desvincular(obterUsuarioId(authentication));
    }
}
