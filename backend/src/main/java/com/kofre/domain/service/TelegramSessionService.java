package com.kofre.domain.service;

import com.kofre.domain.model.TelegramSession;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.TelegramSessionRepository;
import com.kofre.interfaces.security.TelegramProperties;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TelegramSessionService {

    private final TelegramSessionRepository telegramSessionRepository;
    private final TelegramProperties telegramProperties;

    @Transactional
    public TelegramSession criarOuRenovar(Usuario usuario, String telegramUserId) {
        telegramSessionRepository.invalidarSessoesAtivas(telegramUserId);

        TelegramSession sessao = new TelegramSession();
        sessao.setUsuario(usuario);
        sessao.setTelegramUserId(telegramUserId);
        sessao.setExpiraEm(OffsetDateTime.now(ZoneOffset.UTC).plus(telegramProperties.sessionTtl()));
        sessao.setAtiva(true);
        return telegramSessionRepository.save(sessao);
    }

    @Transactional(readOnly = true)
    public Optional<TelegramSession> buscarSessaoAtiva(String telegramUserId) {
        return telegramSessionRepository.findByTelegramUserIdAndAtivaTrueAndExcluidoFalseAndExpiraEmAfter(
                telegramUserId,
                OffsetDateTime.now(ZoneOffset.UTC));
    }

    @Transactional
    public void invalidarSessoesDoUsuario(Usuario usuario) {
        telegramSessionRepository.invalidarSessoesDoUsuario(usuario.getId());
    }
}
