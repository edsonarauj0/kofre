package com.kofre.interfaces.rest;

import com.kofre.application.dto.TelegramDtos.TelegramConnectTokenResponse;
import com.kofre.application.dto.TelegramDtos.TelegramEventProcessingResponse;
import com.kofre.application.dto.TelegramDtos.TelegramFirestoreEventResponse;
import com.kofre.application.dto.TelegramDtos.TelegramFirestoreMessageResponse;
import com.kofre.application.dto.TelegramDtos.TelegramLinkStatusResponse;
import com.kofre.application.dto.TelegramDtos.TelegramSendRequest;
import com.kofre.domain.service.FirebaseTelegramService;
import com.kofre.domain.service.TelegramEventProcessorService;
import com.kofre.domain.service.TelegramFinancialSnapshotService;
import com.kofre.domain.service.TelegramGatewayService;
import com.kofre.domain.service.TelegramService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api/v1/telegram")
@RequiredArgsConstructor
@Tag(name = "Telegram")
public class TelegramController extends BaseController {

    private final TelegramService telegramService;
    private final FirebaseTelegramService firebaseTelegramService;
    private final TelegramGatewayService telegramGatewayService;
    private final TelegramEventProcessorService telegramEventProcessorService;
    private final TelegramFinancialSnapshotService telegramFinancialSnapshotService;

    @PostMapping("/connect-token")
    @Operation(summary = "Gerar token temporario para conectar o Telegram")
    public TelegramConnectTokenResponse gerarToken(
            Authentication authentication,
            @RequestParam(defaultValue = "false") boolean forceNew) {
        return telegramService.gerarTokenDeConexao(obterUsuarioId(authentication), forceNew);
    }

    @GetMapping("/status")
    @Operation(summary = "Consultar status do vinculo Telegram")
    public TelegramLinkStatusResponse status(Authentication authentication) {
        return telegramService.consultarStatus(obterUsuarioId(authentication));
    }

    @DeleteMapping("/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desvincular conta Telegram")
    public void desvincular(Authentication authentication) {
        telegramService.desvincular(obterUsuarioId(authentication));
    }

    @GetMapping("/messages")
    @Operation(summary = "Listar mensagens do Telegram salvas no Firebase")
    public List<TelegramFirestoreMessageResponse> listarMensagens(
            Authentication authentication,
            @RequestParam(defaultValue = "50") int limit) {

        return firebaseTelegramService.listarMensagens(obterUsuarioId(authentication).toString(), limit);
    }

    @GetMapping("/events")
    @Operation(summary = "Listar eventos pendentes do Telegram salvos no Firebase")
    public List<TelegramFirestoreEventResponse> listarEventos(
            Authentication authentication,
            @RequestParam(defaultValue = "50") int limit) {

        return firebaseTelegramService.listarEventos(obterUsuarioId(authentication).toString(), limit);
    }

    @PostMapping("/send")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Enviar mensagem para o Telegram pelo gateway TypeScript")
    public void enviarMensagem(Authentication authentication, @RequestBody TelegramSendRequest request) {
        telegramGatewayService.enviarMensagemUsuario(obterUsuario(authentication), request.texto());
    }

    @PostMapping("/process-events")
    @Operation(summary = "Processar eventos estruturados do Telegram salvos no Firebase")
    public TelegramEventProcessingResponse processarEventos(
            Authentication authentication,
            @RequestParam(defaultValue = "20") int limit) {

        obterUsuarioId(authentication);
        return telegramEventProcessorService.processarEventosPendentes(limit);
    }

    @PostMapping("/sync-summary")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Sincronizar resumo financeiro Telegram no Firebase")
    public void sincronizarResumo(Authentication authentication) {
        telegramFinancialSnapshotService.sincronizarUsuario(obterUsuarioId(authentication));
    }
}
