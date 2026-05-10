package com.kofre.interfaces.rest;

import com.kofre.application.dto.PerfilFinanceiroDtos.PerfilFinanceiroRequest;
import com.kofre.application.dto.PerfilFinanceiroDtos.PerfilFinanceiroResponse;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.service.PerfilFinanceiroService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/perfis-financeiros")
@RequiredArgsConstructor
@Tag(name = "Perfis financeiros")
public class PerfilFinanceiroController extends BaseController {

    private final PerfilFinanceiroService perfilFinanceiroService;

    @GetMapping
    @Operation(summary = "Listar perfis financeiros da assinatura")
    public List<PerfilFinanceiroResponse> listar(Authentication authentication) {
        return perfilFinanceiroService.listar(obterUsuarioId(authentication))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Criar novo perfil financeiro")
    public PerfilFinanceiroResponse criar(
            Authentication authentication,
            @RequestBody @Valid PerfilFinanceiroRequest request) {
        return toResponse(perfilFinanceiroService.criar(obterUsuarioId(authentication), request.nome()));
    }

    @DeleteMapping("/{perfilId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir perfil financeiro")
    public void excluir(
            Authentication authentication,
            @PathVariable UUID perfilId) {
        perfilFinanceiroService.excluir(obterUsuarioId(authentication), perfilId);
    }

    private PerfilFinanceiroResponse toResponse(PerfilFinanceiro perfil) {
        return new PerfilFinanceiroResponse(
                perfil.getId().toString(),
                perfil.getNome(),
                Boolean.TRUE.equals(perfil.getPadrao()));
    }
}
