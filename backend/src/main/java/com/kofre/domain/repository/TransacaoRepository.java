package com.kofre.domain.repository;

import com.kofre.domain.model.Transacao;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface TransacaoRepository extends JpaRepository<Transacao, UUID> {
    @EntityGraph(attributePaths = {"conta", "contaPagamento", "categoria", "perfilFinanceiro", "divisoes", "divisoes.perfilFinanceiro"})
    List<Transacao> findByUsuarioIdAndExcluidoFalseOrderByDataLancamentoDesc(UUID usuarioId);

    @EntityGraph(attributePaths = {"conta", "contaPagamento", "categoria", "perfilFinanceiro", "divisoes", "divisoes.perfilFinanceiro"})
    Optional<Transacao> findByIdAndUsuarioIdAndExcluidoFalse(UUID id, UUID usuarioId);

    List<Transacao> findByIdInAndUsuarioIdAndExcluidoFalse(List<UUID> ids, UUID usuarioId);
    long countByCategoriaIdAndUsuarioIdAndExcluidoFalse(UUID categoriaId, UUID usuarioId);
    long countByCategoriaIdInAndUsuarioIdAndExcluidoFalse(List<UUID> categoriaIds, UUID usuarioId);

    @EntityGraph(attributePaths = {"conta", "contaPagamento", "categoria", "perfilFinanceiro", "divisoes", "divisoes.perfilFinanceiro"})
    List<Transacao> findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByDataLancamentoDesc(UUID usuarioId, UUID perfilFinanceiroId);

    List<Transacao> findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(UUID usuarioId, UUID perfilFinanceiroId);

    List<Transacao> findByUsuarioIdAndGrupoCompartilhamentoIdAndExcluidoFalse(UUID usuarioId, UUID grupoCompartilhamentoId);
    List<Transacao> findByUsuarioIdAndGrupoParcelamentoIdAndExcluidoFalse(UUID usuarioId, UUID grupoParcelamentoId);

    @EntityGraph(attributePaths = {"conta", "contaPagamento", "categoria", "perfilFinanceiro", "divisoes", "divisoes.perfilFinanceiro"})
    Optional<Transacao> findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(UUID id, UUID usuarioId, UUID perfilFinanceiroId);

    long countByCategoriaIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(UUID categoriaId, UUID usuarioId, UUID perfilFinanceiroId);
    long countByCategoriaIdInAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(List<UUID> categoriaIds, UUID usuarioId, UUID perfilFinanceiroId);
    List<Transacao> findByUsuarioIdAndPerfilFinanceiroIsNullAndExcluidoFalseOrderByDataLancamentoDesc(UUID usuarioId);
}
