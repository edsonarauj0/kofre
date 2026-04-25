package com.kofre.domain.repository;

import com.kofre.domain.model.TelegramSession;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TelegramSessionRepository extends JpaRepository<TelegramSession, UUID> {
    Optional<TelegramSession> findByTelegramUserIdAndAtivaTrueAndExcluidoFalseAndExpiraEmAfter(
            String telegramUserId,
            OffsetDateTime agora);

    @Modifying
    @Query("""
            update TelegramSession sessao
               set sessao.ativa = false
             where sessao.telegramUserId = :telegramUserId
               and sessao.ativa = true
               and sessao.excluido = false
            """)
    void invalidarSessoesAtivas(@Param("telegramUserId") String telegramUserId);

    @Modifying
    @Query("""
            update TelegramSession sessao
               set sessao.ativa = false
             where sessao.usuario.id = :usuarioId
               and sessao.ativa = true
               and sessao.excluido = false
            """)
    void invalidarSessoesDoUsuario(@Param("usuarioId") UUID usuarioId);
}
