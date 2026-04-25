package com.kofre.domain.service;

import com.kofre.application.dto.TelegramDtos.TelegramMessage;
import com.kofre.application.dto.TelegramDtos.TelegramUpdateRequest;
import com.kofre.domain.model.Usuario;
import com.kofre.interfaces.security.TelegramProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
@Slf4j
@RequiredArgsConstructor
public class TelegramBotService {

    private final TelegramService telegramService;
    private final TelegramProperties telegramProperties;

    public void processar(TelegramUpdateRequest update) {
        TelegramMessage message = update.message();
        if (message == null || message.text() == null || message.chat() == null || message.from() == null) {
            return;
        }

        String texto = message.text().trim();
        String chatId = message.chat().id();
        String telegramUserId = message.from().id();

        if (texto.startsWith("/conectar")) {
            processarConexao(texto, chatId, telegramUserId);
            return;
        }

        if (!telegramService.usuarioEstaVinculado(telegramUserId, chatId)) {
            enviarMensagem(chatId, "Voce precisa conectar sua conta primeiro com /conectar CODIGO.");
            return;
        }

        if (!telegramService.temSessaoAtiva(telegramUserId)) {
            enviarMensagem(chatId, "Sessao expirada. Gere um novo codigo no app e conecte novamente.");
            return;
        }

        enviarMensagem(chatId, "Mensagem recebida com seguranca. O processamento financeiro via Telegram sera habilitado em seguida.");
    }

    private void processarConexao(String texto, String chatId, String telegramUserId) {
        String token = texto.replace("/conectar", "").trim();
        if (token.contains(" ")) {
            token = token.split("\\s+")[0];
        }
        if (token.contains("@")) {
            token = token.substring(0, token.indexOf('@'));
        }
        if (token.isBlank()) {
            enviarMensagem(chatId, "Envie o comando no formato /conectar 123456.");
            return;
        }

        try {
            Usuario usuario = telegramService.vincularPorToken(token, chatId, telegramUserId);
            enviarMensagem(chatId, "Conta conectada com sucesso ao usuario " + usuario.getNome() + ".");
        } catch (RuntimeException ex) {
            log.warn("Falha ao vincular Telegram para userId {}: {}", telegramUserId, ex.getMessage());
            enviarMensagem(chatId, "Nao foi possivel validar o codigo informado.");
        }
    }

    public void enviarMensagem(String chatId, String texto) {
        if (!telegramProperties.enabled() || telegramProperties.botToken() == null || telegramProperties.botToken().isBlank()) {
            log.info("Mensagem Telegram nao enviada porque a integracao esta desabilitada");
            return;
        }

        RestClient.create("https://api.telegram.org")
                .post()
                .uri("/bot{token}/sendMessage", telegramProperties.botToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TelegramSendMessageRequest(chatId, texto))
                .retrieve()
                .toBodilessEntity();
    }

    private record TelegramSendMessageRequest(
            String chat_id,
            String text) {
    }
}
