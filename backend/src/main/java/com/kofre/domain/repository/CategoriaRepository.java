package com.kofre.domain.repository;

import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.TipoCategoria;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, UUID> {
    List<Categoria> findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(UUID usuarioId);
    Optional<Categoria> findByIdAndUsuarioIdAndExcluidoFalse(UUID id, UUID usuarioId);
    List<Categoria> findByUsuarioIdAndGrupoAndExcluidoFalseOrderByNomeAsc(UUID usuarioId, String grupo);
    List<Categoria> findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(UUID usuarioId, UUID perfilFinanceiroId);
    List<Categoria> findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(UUID usuarioId, UUID perfilFinanceiroId);
    Optional<Categoria> findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(UUID id, UUID usuarioId, UUID perfilFinanceiroId);
    Optional<Categoria> findFirstByUsuarioIdAndPerfilFinanceiroIdAndNomeIgnoreCaseAndTipoAndExcluidoFalse(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            String nome,
            TipoCategoria tipo);
    List<Categoria> findByUsuarioIdAndPerfilFinanceiroIdAndGrupoAndExcluidoFalseOrderByNomeAsc(UUID usuarioId, UUID perfilFinanceiroId, String grupo);
    List<Categoria> findByUsuarioIdAndPerfilFinanceiroIsNullAndExcluidoFalseOrderByNomeAsc(UUID usuarioId);
}
