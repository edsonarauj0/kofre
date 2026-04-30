package com.kofre.interfaces.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "integracoes.telegram")
public record TelegramProperties(
        boolean enabled,
        String botToken,
        String webhookSecret,
        String allowedUserId,
        String bridgeSecret,
        String gatewayBaseUrl,
        Duration connectionTokenTtl,
        Duration sessionTtl,
        String botUsername,
        boolean eventProcessingEnabled,
        long eventProcessingDelayMs) {

    public boolean possuiAllowedUserId() {
        return allowedUserId != null && !allowedUserId.isBlank();
    }
}
