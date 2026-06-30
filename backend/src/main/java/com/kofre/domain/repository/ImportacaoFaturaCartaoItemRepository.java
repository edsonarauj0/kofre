package com.kofre.domain.repository;

import com.kofre.domain.model.ImportacaoFaturaCartaoItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ImportacaoFaturaCartaoItemRepository extends JpaRepository<ImportacaoFaturaCartaoItem, UUID> {

    @Query("""
            select item
            from ImportacaoFaturaCartaoItem item
            join fetch item.importacao importacao
            where item.excluido = false
              and importacao.excluido = false
              and importacao.usuario.id = :usuarioId
              and importacao.perfilFinanceiro.id = :perfilFinanceiroId
              and importacao.conta.id = :contaId
            order by importacao.criadoEm desc, item.criadoEm desc
            """)
    List<ImportacaoFaturaCartaoItem> listarHistoricoPorConta(
            @Param("usuarioId") UUID usuarioId,
            @Param("perfilFinanceiroId") UUID perfilFinanceiroId,
            @Param("contaId") UUID contaId);
}
