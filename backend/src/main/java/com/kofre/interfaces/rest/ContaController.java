package com.kofre.interfaces.rest;

import com.kofre.application.dto.ContaDtos.ContaRequest;
import com.kofre.application.dto.ContaDtos.ContaResponse;
import com.kofre.application.dto.ContaDtos.ContaUpdateRequest;
import com.kofre.application.mapper.ContaMapper;
import com.kofre.domain.service.ContaService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/contas")
@RequiredArgsConstructor
@Tag(name = "Contas")
public class ContaController extends BaseController {

    private final ContaService contaService;
    private final ContaMapper contaMapper;

    @GetMapping
    @Operation(summary = "Listar contas do usuário autenticado")
    public List<ContaResponse> listar(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId) {
        return contaService.listar(obterUsuarioId(authentication), perfilId)
                .stream()
                .map(contaMapper::toResponse)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Criar conta")
    public ContaResponse criar(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @RequestBody @Valid ContaRequest request) {
        return contaMapper.toResponse(contaService.criar(obterUsuarioId(authentication), perfilId, request));
    }

    @PatchMapping("/{contaId}")
    @Operation(summary = "Atualizar nome, instituicao e limite da conta")
    public ContaResponse atualizar(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @PathVariable UUID contaId,
            @RequestBody @Valid ContaUpdateRequest request) {
        return contaMapper.toResponse(
                contaService.atualizar(obterUsuarioId(authentication), perfilId, contaId, request));
    }

    @DeleteMapping("/{contaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir conta por soft delete")
    public void excluir(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @PathVariable UUID contaId) {
        contaService.excluir(obterUsuarioId(authentication), perfilId, contaId);
    }

    @PostMapping("/{contaId}/recalcular-saldo")
    @Operation(summary = "Recalcular saldo da conta a partir das transacoes reais")
    public ContaResponse recalcularSaldo(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @PathVariable UUID contaId) {
        return contaMapper.toResponse(
                contaService.recalcularSaldo(obterUsuarioId(authentication), perfilId, contaId));
    }
}
