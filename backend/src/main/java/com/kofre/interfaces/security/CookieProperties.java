package com.kofre.interfaces.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "seguranca.cookies")
public record CookieProperties(
        String accessTokenNome,
        String refreshTokenNome,
        String sameSite,
        boolean secure,
        String domain) {

    public boolean possuiDomainConfigurado() {
        return domain != null && !domain.isBlank();
    }
}
