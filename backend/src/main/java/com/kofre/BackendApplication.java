package com.kofre;

import com.kofre.interfaces.security.JwtProperties;
import com.kofre.interfaces.security.CookieProperties;
import com.kofre.interfaces.security.FirebaseProperties;
import com.kofre.interfaces.security.TelegramProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({JwtProperties.class, CookieProperties.class, TelegramProperties.class, FirebaseProperties.class})
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }
}
