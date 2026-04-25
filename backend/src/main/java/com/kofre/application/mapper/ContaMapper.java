package com.kofre.application.mapper;

import com.kofre.application.dto.ContaDtos;
import com.kofre.domain.model.Conta;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ContaMapper {

    @Mapping(target = "id", expression = "java(conta.getId().toString())")
    ContaDtos.ContaResponse toResponse(Conta conta);
}
