package com.kofre.interfaces.rest;

import com.kofre.application.dto.CategoriaDtos.CategoriaRequest;
import com.kofre.application.dto.CategoriaDtos.CategoriaResponse;
import com.kofre.application.dto.CategoriaDtos.GrupoCategoriaRequest;
import com.kofre.application.dto.CategoriaDtos.GrupoCategoriaVisibilityRequest;
import com.kofre.application.mapper.CategoriaMapper;
import com.kofre.domain.service.CategoriaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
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
    public List<CategoriaResponse> listar(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId) {
        return categoriaService.listar(obterUsuarioId(authentication), perfilId)
                .stream()
                .map(categoriaMapper::toResponse)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Criar categoria")
    public CategoriaResponse criar(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @RequestBody @Valid CategoriaRequest request) {
        return categoriaMapper.toResponse(categoriaService.criar(obterUsuarioId(authentication), perfilId, request));
    }

    @PutMapping("/{categoriaId}")
    @Operation(summary = "Atualizar categoria")
    public CategoriaResponse atualizar(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @PathVariable UUID categoriaId,
            @RequestBody @Valid CategoriaRequest request) {
        return categoriaMapper.toResponse(categoriaService.atualizar(obterUsuarioId(authentication), perfilId, categoriaId, request));
    }

    @DeleteMapping("/{categoriaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir categoria")
    public void excluir(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @PathVariable UUID categoriaId) {
        categoriaService.excluir(obterUsuarioId(authentication), perfilId, categoriaId);
    }

    @PutMapping("/grupos/{grupoAtual}")
    @Operation(summary = "Renomear grupo de categorias")
    public List<CategoriaResponse> atualizarGrupo(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @PathVariable String grupoAtual,
            @RequestBody @Valid GrupoCategoriaRequest request) {
        return categoriaService.atualizarGrupo(obterUsuarioId(authentication), perfilId, grupoAtual, request.grupo())
                .stream()
                .map(categoriaMapper::toResponse)
                .toList();
    }

    @PatchMapping("/grupos/{grupoAtual}/ocultar-relatorios")
    @Operation(summary = "Atualizar visibilidade do grupo nos relatórios")
    public List<CategoriaResponse> atualizarVisibilidadeGrupo(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @PathVariable String grupoAtual,
            @RequestBody @Valid GrupoCategoriaVisibilityRequest request) {
        return categoriaService.atualizarVisibilidadeGrupo(
                        obterUsuarioId(authentication),
                        perfilId,
                        grupoAtual,
                        request.ocultarRelatorios())
                .stream()
                .map(categoriaMapper::toResponse)
                .toList();
    }

    @DeleteMapping("/grupos/{grupoAtual}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir grupo de categorias")
    public void excluirGrupo(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @PathVariable String grupoAtual) {
        categoriaService.excluirGrupo(obterUsuarioId(authentication), perfilId, grupoAtual);
    }
}
