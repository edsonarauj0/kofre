package com.kofre.domain.repository;

import com.kofre.domain.model.PerfilFinanceiro;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerfilFinanceiroRepository extends JpaRepository<PerfilFinanceiro, UUID> {
    List<PerfilFinanceiro> findByUsuarioIdAndExcluidoFalseOrderByCriadoEmAsc(UUID usuarioId);
    List<PerfilFinanceiro> findByUsuarioIdAndPadraoTrueAndExcluidoFalseOrderByCriadoEmAsc(UUID usuarioId);
    Optional<PerfilFinanceiro> findByIdAndUsuarioIdAndExcluidoFalse(UUID perfilId, UUID usuarioId);
    boolean existsByUsuarioIdAndNomeIgnoreCaseAndExcluidoFalse(UUID usuarioId, String nome);
}
