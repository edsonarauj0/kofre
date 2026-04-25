package com.kofre.interfaces.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "seguranca.jwt")
public record JwtProperties(
        String emissor,
        String segredo,
        Duration expiracaoAccessToken,
        Duration expiracaoRefreshToken) {
}
