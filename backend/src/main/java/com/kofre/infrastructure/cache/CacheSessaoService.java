package com.kofre.infrastructure.cache;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class CacheSessaoService {

    private final StringRedisTemplate redisTemplate;

    public void registrarSessao(String usuarioId, String refreshToken, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(chave(usuarioId), refreshToken, ttl);
        } catch (DataAccessException ex) {
            log.warn("Nao foi possivel registrar sessao no Redis para o usuario {}: {}", usuarioId, ex.getMessage());
        }
    }

    public boolean sessaoValida(String usuarioId, String refreshToken) {
        try {
            String tokenAtual = redisTemplate.opsForValue().get(chave(usuarioId));
            return refreshToken.equals(tokenAtual);
        } catch (DataAccessException ex) {
            log.warn("Nao foi possivel validar sessao no Redis para o usuario {}: {}", usuarioId, ex.getMessage());
            return false;
        }
    }

    public void invalidarSessao(String usuarioId) {
        try {
            redisTemplate.delete(chave(usuarioId));
        } catch (DataAccessException ex) {
            log.warn("Nao foi possivel invalidar sessao no Redis para o usuario {}: {}", usuarioId, ex.getMessage());
        }
    }

    private String chave(String usuarioId) {
        return "sessao:usuario:" + usuarioId;
    }
}
