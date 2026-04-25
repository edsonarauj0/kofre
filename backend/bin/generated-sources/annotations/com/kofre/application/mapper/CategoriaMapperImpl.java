package com.kofre.application.mapper;

import com.kofre.application.dto.CategoriaDtos;
import com.kofre.domain.model.Categoria;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-04-27T22:36:03-0300",
    comments = "version: 1.6.2, compiler: Eclipse JDT (IDE) 3.46.0.v20260407-0427, environment: Java 21.0.10 (Eclipse Adoptium)"
)
@Component
public class CategoriaMapperImpl implements CategoriaMapper {

    @Override
    public CategoriaDtos.CategoriaResponse toResponse(Categoria categoria) {
        if ( categoria == null ) {
            return null;
        }

        String nome = null;
        String cor = null;
        String icone = null;

        nome = categoria.getNome();
        cor = categoria.getCor();
        icone = categoria.getIcone();

        String id = categoria.getId().toString();

        CategoriaDtos.CategoriaResponse categoriaResponse = new CategoriaDtos.CategoriaResponse( id, nome, cor, icone );

        return categoriaResponse;
    }
}
