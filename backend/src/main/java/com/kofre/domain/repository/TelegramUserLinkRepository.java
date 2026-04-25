package com.kofre.domain.repository;

import com.kofre.domain.model.TelegramUserLink;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TelegramUserLinkRepository extends JpaRepository<TelegramUserLink, UUID> {
    Optional<TelegramUserLink> findByUsuarioIdAndAtivoTrueAndExcluidoFalse(UUID usuarioId);

    Optional<TelegramUserLink> findByTelegramUserIdAndTelegramChatIdAndAtivoTrueAndExcluidoFalse(
            String telegramUserId,
            String telegramChatId);
}
