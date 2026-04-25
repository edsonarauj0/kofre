package com.kofre.application.mapper;

import com.kofre.application.dto.TransacaoDtos.TransacaoResponse;
import com.kofre.domain.model.Transacao;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TransacaoMapper {

    @Mapping(target = "id", expression = "java(transacao.getId().toString())")
    @Mapping(target = "contaId", expression = "java(transacao.getConta().getId().toString())")
    @Mapping(target = "categoriaId", expression = "java(transacao.getCategoria().getId().toString())")
    TransacaoResponse toResponse(Transacao transacao);
}
