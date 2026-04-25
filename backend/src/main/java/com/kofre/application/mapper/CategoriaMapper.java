package com.kofre.application.mapper;

import com.kofre.application.dto.CategoriaDtos;
import com.kofre.domain.model.Categoria;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface CategoriaMapper {

    @Mapping(target = "id", expression = "java(categoria.getId().toString())")
    CategoriaDtos.CategoriaResponse toResponse(Categoria categoria);
}
