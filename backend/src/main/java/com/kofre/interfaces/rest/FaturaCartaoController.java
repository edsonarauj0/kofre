package com.kofre.interfaces.rest;

import com.kofre.application.dto.FaturaImportacaoDtos.AnaliseFaturaResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.ProcessarFaturaRequest;
import com.kofre.application.dto.FaturaImportacaoDtos.ProcessarFaturaResponse;
import com.kofre.domain.service.FaturaCartaoImportacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/faturas-cartao")
@RequiredArgsConstructor
@Tag(name = "Importação de fatura")
public class FaturaCartaoController extends BaseController {

    private final FaturaCartaoImportacaoService faturaCartaoImportacaoService;

    @PostMapping(path = "/analisar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Analisar PDF da fatura e montar prévia editável")
    public AnaliseFaturaResponse analisar(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @RequestPart("arquivo") MultipartFile arquivo,
            @RequestPart("contaId") String contaId) {
        return faturaCartaoImportacaoService.analisar(obterUsuarioId(authentication), perfilId, contaId, arquivo);
    }

    @PostMapping("/processar")
    @Operation(summary = "Processar os lançamentos aprovados da fatura")
    public ProcessarFaturaResponse processar(
            Authentication authentication,
            @RequestHeader(value = "X-Kofre-Perfil-Id", required = false) String perfilId,
            @RequestBody @Valid ProcessarFaturaRequest request) {
        return faturaCartaoImportacaoService.processar(obterUsuarioId(authentication), perfilId, request);
    }
}
