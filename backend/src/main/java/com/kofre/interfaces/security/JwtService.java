package com.kofre.interfaces.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final JwtProperties jwtProperties;
    private final SecretKey key;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.key = Keys.hmacShaKeyFor(jwtProperties.segredo().getBytes(StandardCharsets.UTF_8));
    }

    public String gerarAccessToken(String subject) {
        Instant agora = Instant.now();
        Instant expiracao = agora.plus(jwtProperties.expiracaoAccessToken());
        return Jwts.builder()
                .subject(subject)
                .issuer(jwtProperties.emissor())
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiracao))
                .claim("tipo", "access")
                .id(UUID.randomUUID().toString())
                .signWith(key)
                .compact();
    }

    public String gerarRefreshToken(String subject) {
        Instant agora = Instant.now();
        Instant expiracao = agora.plus(jwtProperties.expiracaoRefreshToken());
        return Jwts.builder()
                .subject(subject)
                .issuer(jwtProperties.emissor())
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiracao))
                .claim("tipo", "refresh")
                .id(UUID.randomUUID().toString())
                .signWith(key)
                .compact();
    }

    public String extrairSubject(String token) {
        return extrairClaims(token).getSubject();
    }

    public OffsetDateTime extrairExpiracao(String token) {
        return OffsetDateTime.ofInstant(extrairClaims(token).getExpiration().toInstant(), ZoneOffset.UTC);
    }

    public boolean ehRefreshToken(String token) {
        return "refresh".equals(extrairClaims(token).get("tipo", String.class));
    }

    public boolean tokenValido(String token, String subject) {
        Claims claims = extrairClaims(token);
        return claims.getSubject().equals(subject) && claims.getExpiration().after(new Date());
    }

    private Claims extrairClaims(String token) {
        if (token == null || token.isBlank()) {
            throw new MalformedJwtException("JWT vazio ou ausente");
        }

        long quantidadeDePontos = token.chars().filter(caractere -> caractere == '.').count();
        if (quantidadeDePontos != 2) {
            throw new MalformedJwtException(
                    "JWT inválido: esperado token com 2 pontos e recebido " + quantidadeDePontos);
        }

        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
