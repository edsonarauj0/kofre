package com.kofre.application.dto;

import java.time.OffsetDateTime;

public final class TelegramDtos {

    private TelegramDtos() {
    }

    public record TelegramConnectTokenResponse(
            String token,
            OffsetDateTime expiraEm,
            String comando) {
    }

    public record TelegramLinkStatusResponse(
            boolean vinculado,
            boolean sessaoAtiva,
            String telegramChatIdMascarado,
            String telegramUserIdMascarado,
            OffsetDateTime sessaoExpiraEm,
            String botUsername) {
    }

    public record TelegramUpdateRequest(
            TelegramMessage message) {
    }

    public record TelegramMessage(
            String text,
            TelegramChat chat,
            TelegramFrom from) {
    }

    public record TelegramChat(
            String id) {
    }

    public record TelegramFrom(
            String id) {
    }
}
