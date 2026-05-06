package com.kofre.domain.repository;

import com.kofre.domain.model.Categoria;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, UUID> {
    List<Categoria> findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(UUID usuarioId);
    Optional<Categoria> findByIdAndUsuarioIdAndExcluidoFalse(UUID id, UUID usuarioId);
    List<Categoria> findByUsuarioIdAndGrupoAndExcluidoFalseOrderByNomeAsc(UUID usuarioId, String grupo);
}
