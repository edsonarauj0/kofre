package com.kofre.domain.service;

import com.kofre.application.dto.TelegramDtos.TelegramEventProcessingResponse;
import com.kofre.application.dto.TelegramDtos.TelegramPendingStructuredEvent;
import com.kofre.application.dto.TransacaoDtos.TransacaoRequest;
import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import com.kofre.interfaces.security.TelegramProperties;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class TelegramEventProcessorService {

    private static final String DEFAULT_CATEGORY_COLOR = "#14b8a6";
    private static final String DEFAULT_CATEGORY_ICON = "tag";

    private final FirebaseTelegramService firebaseTelegramService;
    private final TelegramProperties telegramProperties;
    private final UsuarioRepository usuarioRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final TransacaoService transacaoService;

    @Scheduled(fixedDelayString = "${integracoes.telegram.event-processing-delay-ms:30000}")
    public void processarEventosAgendados() {
        if (!telegramProperties.enabled() || !telegramProperties.eventProcessingEnabled()) {
            return;
        }

        TelegramEventProcessingResponse resultado = processarEventosPendentes(20);
        if (resultado.processados() > 0 || resultado.falhas() > 0) {
            log.info(
                    "Processamento Telegram concluido. processados={}, ignorados={}, falhas={}",
                    resultado.processados(),
                    resultado.ignorados(),
                    resultado.falhas());
        }
    }

    @Transactional
    public TelegramEventProcessingResponse processarEventosPendentes(int limite) {
        List<TelegramPendingStructuredEvent> eventos = firebaseTelegramService.listarEventosEstruturadosPendentes(limite);

        int processados = 0;
        int ignorados = 0;
        int falhas = 0;

        for (TelegramPendingStructuredEvent evento : eventos) {
            try {
                ResultadoEvento resultado = processarEvento(evento);
                if (resultado == ResultadoEvento.PROCESSADO) {
                    processados++;
                } else {
                    ignorados++;
                }
            } catch (Exception ex) {
                falhas++;
                marcarFalha(evento, ex.getMessage());
                log.warn("Falha ao processar evento Telegram {}: {}", evento.id(), ex.getMessage());
            }
        }

        return new TelegramEventProcessingResponse(processados, ignorados, falhas);
    }

    private ResultadoEvento processarEvento(TelegramPendingStructuredEvent evento) {
        Map<String, Object> metadata = evento.metadata() != null
                ? new HashMap<>(evento.metadata())
                : new HashMap<>();

        String intentType = asString(metadata.get("intentType"));
        if (!"create_transaction".equals(intentType)) {
            metadata.put("processorStatus", "ignored");
            metadata.put("processorReason", "intent_not_supported");
            firebaseTelegramService.removerEventoTelegram(evento.appUserId(), evento.id());
            return ResultadoEvento.IGNORADO;
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> transaction = metadata.get("transaction") instanceof Map<?, ?>
                ? (Map<String, Object>) metadata.get("transaction")
                : null;

        if (transaction == null || transaction.isEmpty()) {
            metadata.put("processorStatus", "ignored");
            metadata.put("processorReason", "transaction_missing");
            firebaseTelegramService.removerEventoTelegram(evento.appUserId(), evento.id());
            return ResultadoEvento.IGNORADO;
        }

        Usuario usuario = usuarioRepository.findById(UUID.fromString(evento.appUserId()))
                .orElseThrow(() -> new RegraDeNegocioException("Usuario do evento Telegram nao encontrado"));

        Conta conta = contaRepository.findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(usuario.getId()).stream()
                .findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Nenhuma conta ativa disponivel para o usuario"));

        TipoTransacao tipo = parseTipo(transaction.get("tipo"));
        BigDecimal valorTotal = parseValor(transaction.get("valor"));
        String descricaoBase = Optional.ofNullable(asString(transaction.get("descricao")))
                .filter(valor -> !valor.isBlank())
                .orElse(evento.text());
        LocalDate dataLancamento = parseData(transaction.get("dataLancamento"));
        int parcelas = parseParcelas(transaction.get("parcelas"));
        String categoriaNome = Optional.ofNullable(asString(transaction.get("categoriaSugerida")))
                .filter(valor -> !valor.isBlank())
                .orElse("Telegram");

        Categoria categoria = resolverOuCriarCategoria(usuario, categoriaNome);
        List<Transacao> transacoesCriadas = criarTransacoesParceladas(
                usuario,
                conta,
                categoria,
                tipo,
                valorTotal,
                dataLancamento,
                parcelas,
                descricaoBase,
                asString(transaction.get("observacao")));

        metadata.put("processorStatus", "processed");
        metadata.put("processorReason", "transaction_created");
        metadata.put("resolvedContaId", conta.getId().toString());
        metadata.put("resolvedContaNome", conta.getNome());
        metadata.put("resolvedCategoriaId", categoria.getId().toString());
        metadata.put("resolvedCategoriaNome", categoria.getNome());
        metadata.put("createdTransactionIds", transacoesCriadas.stream().map(transacao -> transacao.getId().toString()).toList());
        metadata.put("processedInstallments", parcelas);

        firebaseTelegramService.removerEventoTelegram(evento.appUserId(), evento.id());
        return ResultadoEvento.PROCESSADO;
    }

    private List<Transacao> criarTransacoesParceladas(
            Usuario usuario,
            Conta conta,
            Categoria categoria,
            TipoTransacao tipo,
            BigDecimal valorTotal,
            LocalDate dataLancamento,
            int parcelas,
            String descricaoBase,
            String observacao) {

        List<Transacao> criadas = new ArrayList<>();
        BigDecimal valorParcelaBase = valorTotal.divide(BigDecimal.valueOf(parcelas), 2, RoundingMode.DOWN);
        BigDecimal acumulado = BigDecimal.ZERO;

        for (int indice = 1; indice <= parcelas; indice++) {
            BigDecimal valorParcela = indice == parcelas
                    ? valorTotal.subtract(acumulado)
                    : valorParcelaBase;
            acumulado = acumulado.add(valorParcela);

            String descricao = parcelas > 1
                    ? "%s %d/%d".formatted(descricaoBase, indice, parcelas)
                    : descricaoBase;

            String observacaoParcela = parcelas > 1
                    ? combinarObservacao(observacao, "Lancamento parcelado %d/%d".formatted(indice, parcelas))
                    : observacao;

            TransacaoRequest request = new TransacaoRequest(
                    descricao,
                    tipo,
                    valorParcela,
                    dataLancamento.plusMonths(indice - 1L),
                    observacaoParcela,
                    conta.getId().toString(),
                    categoria.getId().toString());

            criadas.add(transacaoService.criar(usuario.getId(), request));
        }

        return criadas;
    }

    private Categoria resolverOuCriarCategoria(Usuario usuario, String categoriaNome) {
        return categoriaRepository.findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(usuario.getId()).stream()
                .filter(categoria -> normalizar(categoria.getNome()).equals(normalizar(categoriaNome)))
                .findFirst()
                .orElseGet(() -> criarCategoria(usuario, categoriaNome));
    }

    private Categoria criarCategoria(Usuario usuario, String categoriaNome) {
        Categoria categoria = new Categoria();
        categoria.setNome(categoriaNome);
        categoria.setCor(DEFAULT_CATEGORY_COLOR);
        categoria.setIcone(DEFAULT_CATEGORY_ICON);
        categoria.setUsuario(usuario);
        return categoriaRepository.save(categoria);
    }

    private TipoTransacao parseTipo(Object valor) {
        String texto = asString(valor);
        if (texto == null) {
            throw new RegraDeNegocioException("Tipo da transacao ausente");
        }

        try {
            TipoTransacao tipo = TipoTransacao.valueOf(texto.toUpperCase(Locale.ROOT));
            if (tipo == TipoTransacao.TRANSFERENCIA) {
                throw new RegraDeNegocioException("Transferencias nao sao suportadas pelo processamento Telegram");
            }
            return tipo;
        } catch (IllegalArgumentException ex) {
            throw new RegraDeNegocioException("Tipo da transacao invalido: " + texto);
        }
    }

    private BigDecimal parseValor(Object valor) {
        if (valor instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        }

        String texto = asString(valor);
        if (texto == null || texto.isBlank()) {
            throw new RegraDeNegocioException("Valor da transacao ausente");
        }

        try {
            String normalizado = texto.replace("R$", "").replace(" ", "").replace(".", "").replace(",", ".");
            return new BigDecimal(normalizado).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new RegraDeNegocioException("Valor da transacao invalido: " + texto);
        }
    }

    private LocalDate parseData(Object valor) {
        String texto = asString(valor);
        if (texto == null || texto.isBlank()) {
            return LocalDate.now();
        }

        return LocalDate.parse(texto);
    }

    private int parseParcelas(Object valor) {
        if (valor instanceof Number number) {
            return Math.max(1, number.intValue());
        }

        String texto = asString(valor);
        if (texto == null || texto.isBlank()) {
            return 1;
        }

        try {
            return Math.max(1, Integer.parseInt(texto));
        } catch (NumberFormatException ex) {
            return 1;
        }
    }

    private void marcarFalha(TelegramPendingStructuredEvent evento, String mensagemErro) {
        Map<String, Object> metadata = evento.metadata() != null
                ? new HashMap<>(evento.metadata())
                : new HashMap<>();
        metadata.put("processorStatus", "failed");
        metadata.put("processorReason", mensagemErro);
        firebaseTelegramService.atualizarEventoTelegram(evento.appUserId(), evento.id(), "failed", metadata);
    }

    private String combinarObservacao(String observacaoBase, String sufixo) {
        if (observacaoBase == null || observacaoBase.isBlank()) {
            return sufixo;
        }

        return observacaoBase + " | " + sufixo;
    }

    private String asString(Object valor) {
        return valor instanceof String texto ? texto : null;
    }

    private String normalizar(String valor) {
        return valor == null ? "" : valor.trim().toLowerCase(Locale.ROOT);
    }

    private enum ResultadoEvento {
        PROCESSADO,
        IGNORADO
    }
}
