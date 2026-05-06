package com.kofre.application.mapper;

import com.kofre.application.dto.CategoriaDtos;
import com.kofre.domain.model.Categoria;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface CategoriaMapper {

    @Mapping(target = "id", expression = "java(categoria.getId().toString())")
    @Mapping(target = "tipo", expression = "java(categoria.getTipo() != null ? categoria.getTipo().name() : null)")
    @Mapping(target = "tipoDespesa", expression = "java(categoria.getTipoDespesa() != null ? categoria.getTipoDespesa().name() : null)")
    CategoriaDtos.CategoriaResponse toResponse(Categoria categoria);
}
