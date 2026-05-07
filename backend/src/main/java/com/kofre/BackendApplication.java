package com.kofre;

import com.kofre.infrastructure.ai.GeminiProperties;
import com.kofre.interfaces.security.JwtProperties;
import com.kofre.interfaces.security.CookieProperties;
import com.kofre.interfaces.security.FirebaseProperties;
import com.kofre.interfaces.security.TelegramProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({
        JwtProperties.class,
        CookieProperties.class,
        TelegramProperties.class,
        FirebaseProperties.class,
        GeminiProperties.class
})
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }
}
