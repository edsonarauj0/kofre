package com.kofre.domain.repository;

import com.kofre.domain.model.TelegramConnectionToken;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TelegramConnectionTokenRepository extends JpaRepository<TelegramConnectionToken, UUID> {
    Optional<TelegramConnectionToken> findByTokenHashAndUtilizadoFalseAndExpiraEmAfter(String tokenHash, OffsetDateTime agora);

    Optional<TelegramConnectionToken> findFirstByUsuarioIdAndUtilizadoFalseAndExcluidoFalseAndExpiraEmAfterOrderByExpiraEmDesc(
            UUID usuarioId,
            OffsetDateTime agora);

    @Modifying
    @Query("""
            update TelegramConnectionToken token
               set token.excluido = true
             where token.usuario.id = :usuarioId
               and token.utilizado = false
               and token.excluido = false
            """)
    void invalidarTokensAtivosDoUsuario(@Param("usuarioId") UUID usuarioId);
}
