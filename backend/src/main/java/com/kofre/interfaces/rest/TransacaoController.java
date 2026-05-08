package com.kofre.interfaces.rest;

import com.kofre.application.dto.TransacaoDtos.TransacaoRequest;
import com.kofre.application.dto.TransacaoDtos.TransacaoResponse;
import com.kofre.application.mapper.TransacaoMapper;
import com.kofre.domain.service.TransacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transacoes")
@RequiredArgsConstructor
@Tag(name = "Transações")
public class TransacaoController extends BaseController {

    private final TransacaoService transacaoService;
    private final TransacaoMapper transacaoMapper;

    @GetMapping
    @Operation(summary = "Listar transações do usuário")
    public List<TransacaoResponse> listar(Authentication authentication) {
        return transacaoService.listar(obterUsuarioId(authentication))
                .stream()
                .map(transacaoMapper::toResponse)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Criar transação")
    public TransacaoResponse criar(Authentication authentication, @RequestBody @Valid TransacaoRequest request) {
        return transacaoMapper.toResponse(transacaoService.criar(obterUsuarioId(authentication), request));
    }

    @PutMapping("/{transacaoId}")
    @Operation(summary = "Atualizar transação")
    public TransacaoResponse atualizar(
            Authentication authentication,
            @PathVariable String transacaoId,
            @RequestBody @Valid TransacaoRequest request) {
        return transacaoMapper.toResponse(
                transacaoService.atualizar(obterUsuarioId(authentication), java.util.UUID.fromString(transacaoId), request));
    }

    @DeleteMapping("/{transacaoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir transação")
    public void excluir(Authentication authentication, @PathVariable String transacaoId) {
        transacaoService.excluir(obterUsuarioId(authentication), java.util.UUID.fromString(transacaoId));
    }
}
