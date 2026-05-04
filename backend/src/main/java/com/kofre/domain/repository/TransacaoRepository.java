package com.kofre.domain.repository;

import com.kofre.domain.model.Transacao;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransacaoRepository extends JpaRepository<Transacao, UUID> {
    List<Transacao> findByUsuarioIdAndExcluidoFalseOrderByDataLancamentoDesc(UUID usuarioId);
    Optional<Transacao> findByIdAndUsuarioIdAndExcluidoFalse(UUID id, UUID usuarioId);
    List<Transacao> findByIdInAndUsuarioIdAndExcluidoFalse(List<UUID> ids, UUID usuarioId);
}
