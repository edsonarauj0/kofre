package com.kofre.domain.repository;

import com.kofre.domain.model.Conta;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContaRepository extends JpaRepository<Conta, UUID> {
    List<Conta> findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(UUID usuarioId);
    Optional<Conta> findByIdAndUsuarioIdAndExcluidoFalse(UUID id, UUID usuarioId);
    List<Conta> findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(UUID usuarioId, UUID perfilFinanceiroId);
    List<Conta> findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(UUID usuarioId, UUID perfilFinanceiroId);
    Optional<Conta> findFirstByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(UUID usuarioId, UUID perfilFinanceiroId);
    Optional<Conta> findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(UUID id, UUID usuarioId, UUID perfilFinanceiroId);
    List<Conta> findByUsuarioIdAndPerfilFinanceiroIsNullAndExcluidoFalseOrderByNomeAsc(UUID usuarioId);
}
