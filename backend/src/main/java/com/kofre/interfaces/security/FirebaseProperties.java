package com.kofre.interfaces.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "integracoes.firebase")
public record FirebaseProperties(
        boolean enabled,
        String projectId,
        String clientEmail,
        String clientId,
        String privateKeyId,
        String privateKey) {

    public boolean configurado() {
        return enabled
                && projectId != null && !projectId.isBlank()
                && clientEmail != null && !clientEmail.isBlank()
                && privateKey != null && !privateKey.isBlank();
    }
}
