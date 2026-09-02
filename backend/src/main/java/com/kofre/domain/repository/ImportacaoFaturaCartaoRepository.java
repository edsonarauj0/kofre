package com.kofre.domain.repository;

import com.kofre.domain.model.ImportacaoFaturaCartao;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImportacaoFaturaCartaoRepository extends JpaRepository<ImportacaoFaturaCartao, UUID> {

    @EntityGraph(attributePaths = {"conta", "itens"})
    List<ImportacaoFaturaCartao> findTop12ByUsuarioIdAndPerfilFinanceiroIdAndContaIdAndExcluidoFalseOrderByCriadoEmDesc(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            UUID contaId);

    @EntityGraph(attributePaths = {"itens"})
    List<ImportacaoFaturaCartao> findByUsuarioIdAndPerfilFinanceiroIdAndContaIdAndReferenciaAndExcluidoFalse(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            UUID contaId,
            String referencia);
}
