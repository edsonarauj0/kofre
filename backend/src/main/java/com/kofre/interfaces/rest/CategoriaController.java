package com.kofre.interfaces.rest;

import com.kofre.application.dto.CategoriaDtos.CategoriaRequest;
import com.kofre.application.dto.CategoriaDtos.CategoriaResponse;
import com.kofre.application.mapper.CategoriaMapper;
import com.kofre.domain.service.CategoriaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categorias")
@RequiredArgsConstructor
@Tag(name = "Categorias")
public class CategoriaController extends BaseController {

    private final CategoriaService categoriaService;
    private final CategoriaMapper categoriaMapper;

    @GetMapping
    @Operation(summary = "Listar categorias do usuário")
    public List<CategoriaResponse> listar(Authentication authentication) {
        return categoriaService.listar(obterUsuarioId(authentication))
                .stream()
                .map(categoriaMapper::toResponse)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Criar categoria")
    public CategoriaResponse criar(Authentication authentication, @RequestBody @Valid CategoriaRequest request) {
        return categoriaMapper.toResponse(categoriaService.criar(obterUsuarioId(authentication), request));
    }
}
