package com.kofre.application.dto;

import java.time.OffsetDateTime;
import java.util.Map;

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
            String botUsername,
            TelegramConnectTokenResponse tokenConexao) {
    }

    public record TelegramBridgeConnectRequest(
            String token,
            String telegramChatId,
            String telegramUserId) {
    }

    public record TelegramBridgeContextResponse(
            boolean vinculado,
            boolean sessaoAtiva,
            String appUserId,
            String appUserNome,
            String telegramChatId,
            String telegramUserId,
            OffsetDateTime sessaoExpiraEm) {
    }

    public record TelegramFirestoreMessageResponse(
            String id,
            String direction,
            String text,
            String status,
            String source,
            Long telegramUpdateId,
            OffsetDateTime createdAt,
            Map<String, Object> metadata) {
    }

    public record TelegramFirestoreEventResponse(
            String id,
            String text,
            String status,
            String source,
            Long telegramUpdateId,
            OffsetDateTime createdAt,
            Map<String, Object> metadata) {
    }

    public record TelegramPendingStructuredEvent(
            String id,
            String appUserId,
            String text,
            String status,
            Long telegramUpdateId,
            OffsetDateTime createdAt,
            Map<String, Object> metadata) {
    }

    public record TelegramEventProcessingResponse(
            int processados,
            int ignorados,
            int falhas) {
    }

    public record TelegramSendRequest(
            String texto) {
    }

    public record TelegramGatewaySendRequest(
            String appUserId,
            String chatId,
            String text,
            Map<String, Object> metadata) {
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
