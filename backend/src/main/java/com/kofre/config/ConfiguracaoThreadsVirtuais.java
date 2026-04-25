package com.kofre.config;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

@Configuration
@EnableAsync
public class ConfiguracaoThreadsVirtuais {

    @Bean(name = "executorAplicacao")
    public Executor executorAplicacao() {
        try {
            return (Executor) Executors.class
                    .getMethod("newVirtualThreadPerTaskExecutor")
                    .invoke(null);
        } catch (ReflectiveOperationException ex) {
            return Executors.newCachedThreadPool();
        }
    }
}
