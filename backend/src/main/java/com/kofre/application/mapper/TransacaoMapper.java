package com.kofre.application.mapper;

import com.kofre.application.dto.TransacaoDtos.TransacaoResponse;
import com.kofre.application.dto.TransacaoDtos.TransacaoDivisaoResponse;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.model.TransacaoDivisao;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TransacaoMapper {

    @Mapping(target = "id", expression = "java(transacao.getId().toString())")
    @Mapping(target = "contaId", expression = "java(transacao.getConta().getId().toString())")
    @Mapping(target = "contaPagamentoId", expression = "java(transacao.getContaPagamento() != null ? transacao.getContaPagamento().getId().toString() : null)")
    @Mapping(target = "categoriaId", expression = "java(transacao.getCategoria().getId().toString())")
    @Mapping(target = "grupoCompartilhamentoId", expression = "java(transacao.getGrupoCompartilhamentoId() != null ? transacao.getGrupoCompartilhamentoId().toString() : null)")
    @Mapping(target = "grupoParcelamentoId", expression = "java(transacao.getGrupoParcelamentoId() != null ? transacao.getGrupoParcelamentoId().toString() : null)")
    TransacaoResponse toResponse(Transacao transacao);

    @Mapping(target = "id", expression = "java(divisao.getId().toString())")
    @Mapping(target = "perfilId", expression = "java(divisao.getPerfilFinanceiro() != null ? divisao.getPerfilFinanceiro().getId().toString() : null)")
    @Mapping(target = "perfilNome", expression = "java(divisao.getPerfilFinanceiro() != null ? divisao.getPerfilFinanceiro().getNome() : null)")
    TransacaoDivisaoResponse toDivisaoResponse(TransacaoDivisao divisao);
}
