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
import com.kofre.domain.repository.TransacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import com.kofre.interfaces.security.TelegramProperties;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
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
    private static final Locale LOCALE_PT_BR = new Locale("pt", "BR");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final FirebaseTelegramService firebaseTelegramService;
    private final TelegramGatewayService telegramGatewayService;
    private final TelegramProperties telegramProperties;
    private final UsuarioRepository usuarioRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final TransacaoService transacaoService;
    private final TransacaoRepository transacaoRepository;

    @Scheduled(fixedDelayString = "${integracoes.telegram.event-processing-delay-ms:30000}")
    @Transactional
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
        return switch (intentType) {
            case "create_transaction" -> processarCriacao(evento, metadata);
            case "update_transaction" -> processarAtualizacao(evento, metadata);
            case "delete_transaction" -> processarExclusao(evento, metadata);
            case "query_balance" -> processarConsulta(evento, metadata);
            default -> ignorarEvento(evento, metadata, "intent_not_supported");
        };
    }

    private ResultadoEvento processarCriacao(TelegramPendingStructuredEvent evento, Map<String, Object> metadata) {
        Map<String, Object> transaction = extrairMapa(metadata, "transaction");
        if (transaction.isEmpty()) {
            return ignorarEvento(evento, metadata, "transaction_missing");
        }

        Usuario usuario = carregarUsuario(evento.appUserId());
        Conta conta = resolverContaPadrao(usuario);
        TipoTransacao tipo = exigirTipo(parseTipo(transaction.get("tipo")));
        BigDecimal valorTotal = exigirValor(parseValor(transaction.get("valor")));
        LocalDate dataLancamento = resolverData(parseData(transaction.get("dataLancamento")), evento.text());
        int parcelas = parseParcelas(transaction.get("parcelas"));
        String descricao = Optional.ofNullable(asString(transaction.get("descricao")))
                .filter(valor -> !valor.isBlank())
                .orElse(evento.text());
        String categoriaNome = Optional.ofNullable(asString(transaction.get("categoriaSugerida")))
                .filter(valor -> !valor.isBlank())
                .orElse("Telegram");
        Categoria categoria = resolverOuCriarCategoria(usuario, categoriaNome);

        List<Transacao> criadas = criarTransacoesParceladas(
                usuario,
                conta,
                categoria,
                tipo,
                valorTotal,
                dataLancamento,
                parcelas,
                descricao,
                asString(transaction.get("observacao")));

        metadata.put("processorStatus", "processed");
        metadata.put("processorReason", "transaction_created");
        metadata.put("resolvedContaId", conta.getId().toString());
        metadata.put("resolvedContaNome", conta.getNome());
        metadata.put("resolvedCategoriaId", categoria.getId().toString());
        metadata.put("resolvedCategoriaNome", categoria.getNome());
        metadata.put("createdTransactionIds", criadas.stream().map(transacao -> transacao.getId().toString()).toList());
        metadata.put("processedInstallments", parcelas);

        atualizarUltimasTransacoesNoFirebase(evento.appUserId(), criadas, "create_transaction");
        firebaseTelegramService.removerEventoTelegram(evento.appUserId(), evento.id());
        notificarUsuarioSilenciosamente(usuario, montarMensagemCriacao(criadas));
        return ResultadoEvento.PROCESSADO;
    }

    private ResultadoEvento processarAtualizacao(TelegramPendingStructuredEvent evento, Map<String, Object> metadata) {
        Map<String, Object> transaction = extrairMapa(metadata, "transaction");
        if (transaction.isEmpty()) {
            return ignorarEvento(evento, metadata, "transaction_missing");
        }

        Usuario usuario = carregarUsuario(evento.appUserId());
        List<Transacao> alvos = localizarTransacoesAlvo(usuario, transaction);
        if (alvos.isEmpty()) {
            throw new RegraDeNegocioException("Nenhuma transacao correspondente encontrada para atualizar");
        }

        alvos = alvos.stream()
                .sorted(Comparator.comparing(Transacao::getDataLancamento).thenComparing(Transacao::getCriadoEm))
                .toList();

        Transacao referencia = alvos.get(0);
        Categoria categoria = Optional.ofNullable(asString(transaction.get("categoriaSugerida")))
                .filter(valor -> !valor.isBlank())
                .map(nome -> resolverOuCriarCategoria(usuario, nome))
                .orElse(referencia.getCategoria());

        TipoTransacao tipo = Optional.ofNullable(parseTipo(transaction.get("tipo")))
                .orElse(referencia.getTipo());
        BigDecimal valorTotal = exigirValor(parseValor(transaction.get("valor")));
        LocalDate dataBase = Optional.ofNullable(resolverData(parseData(transaction.get("dataLancamento")), evento.text()))
                .orElse(referencia.getDataLancamento());
        String descricao = Optional.ofNullable(asString(transaction.get("descricao")))
                .filter(valor -> !valor.isBlank())
                .orElse(referencia.getDescricao());
        int parcelas = transaction.containsKey("parcelas")
                ? parseParcelas(transaction.get("parcelas"))
                : alvos.size();
        if (parcelas <= 1) {
            parcelas = alvos.size();
        }

        if (parcelas != alvos.size()) {
            throw new RegraDeNegocioException("Nao foi possivel atualizar: quantidade de parcelas diferente da transacao encontrada");
        }

        List<Transacao> atualizadas = new ArrayList<>();
        BigDecimal valorParcelaBase = valorTotal.divide(BigDecimal.valueOf(parcelas), 2, RoundingMode.DOWN);
        BigDecimal acumulado = BigDecimal.ZERO;

        for (int indice = 0; indice < alvos.size(); indice++) {
            Transacao alvo = alvos.get(indice);
            int numeroParcela = indice + 1;
            BigDecimal valorParcela = numeroParcela == parcelas
                    ? valorTotal.subtract(acumulado)
                    : valorParcelaBase;
            acumulado = acumulado.add(valorParcela);

            String descricaoParcela = parcelas > 1
                    ? "%s %d/%d".formatted(descricao, numeroParcela, parcelas)
                    : descricao;
            String observacao = parcelas > 1
                    ? combinarObservacao(asString(transaction.get("observacao")), "Lancamento parcelado %d/%d".formatted(numeroParcela, parcelas))
                    : Optional.ofNullable(asString(transaction.get("observacao"))).orElse(alvo.getObservacao());

            TransacaoRequest request = new TransacaoRequest(
                    descricaoParcela,
                    tipo,
                    valorParcela,
                    dataBase.plusMonths(numeroParcela - 1L),
                    observacao,
                    false,
                    null,
                    alvo.getConta().getId().toString(),
                    categoria.getId().toString(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null);

            atualizadas.add(transacaoService.atualizar(usuario.getId(), null, alvo.getId(), request));
        }

        metadata.put("processorStatus", "processed");
        metadata.put("processorReason", "transaction_updated");
        metadata.put("updatedTransactionIds", atualizadas.stream().map(transacao -> transacao.getId().toString()).toList());
        metadata.put("resolvedCategoriaId", categoria.getId().toString());
        metadata.put("resolvedCategoriaNome", categoria.getNome());

        atualizarUltimasTransacoesNoFirebase(evento.appUserId(), atualizadas, "update_transaction");
        firebaseTelegramService.removerEventoTelegram(evento.appUserId(), evento.id());
        notificarUsuarioSilenciosamente(usuario, montarMensagemAtualizacao(atualizadas));
        return ResultadoEvento.PROCESSADO;
    }

    private ResultadoEvento processarExclusao(TelegramPendingStructuredEvent evento, Map<String, Object> metadata) {
        Map<String, Object> transaction = extrairMapa(metadata, "transaction");
        if (transaction.isEmpty()) {
            return ignorarEvento(evento, metadata, "transaction_missing");
        }

        Usuario usuario = carregarUsuario(evento.appUserId());
        List<Transacao> alvos = localizarTransacoesAlvo(usuario, transaction);
        if (alvos.isEmpty()) {
            throw new RegraDeNegocioException("Nenhuma transacao correspondente encontrada para excluir");
        }

        alvos.forEach(transacao -> transacaoService.excluir(usuario.getId(), null, transacao.getId()));

        metadata.put("processorStatus", "processed");
        metadata.put("processorReason", "transaction_deleted");
        metadata.put("deletedTransactionIds", alvos.stream().map(transacao -> transacao.getId().toString()).toList());

        firebaseTelegramService.atualizarEstadoUsuarioTelegram(evento.appUserId(), Map.of(
                "lastTelegramTransactionIds", List.of(),
                "lastTelegramTransactionType", "delete_transaction",
                "lastTelegramTransactionDescricao", ""));
        firebaseTelegramService.removerEventoTelegram(evento.appUserId(), evento.id());
        notificarUsuarioSilenciosamente(usuario, montarMensagemExclusao(alvos));
        return ResultadoEvento.PROCESSADO;
    }

    private ResultadoEvento processarConsulta(TelegramPendingStructuredEvent evento, Map<String, Object> metadata) {
        Map<String, Object> query = extrairMapa(metadata, "query");
        Usuario usuario = carregarUsuario(evento.appUserId());
        ConsultaSaldo consulta = parseConsulta(query, evento.text());
        String resposta = montarRespostaConsulta(usuario, consulta);

        metadata.put("processorStatus", "processed");
        metadata.put("processorReason", "query_answered");

        firebaseTelegramService.removerEventoTelegram(evento.appUserId(), evento.id());
        notificarUsuarioSilenciosamente(usuario, resposta);
        return ResultadoEvento.PROCESSADO;
    }

    private ResultadoEvento ignorarEvento(TelegramPendingStructuredEvent evento, Map<String, Object> metadata, String motivo) {
        metadata.put("processorStatus", "ignored");
        metadata.put("processorReason", motivo);
        firebaseTelegramService.removerEventoTelegram(evento.appUserId(), evento.id());
        return ResultadoEvento.IGNORADO;
    }

    private Usuario carregarUsuario(String appUserId) {
        return usuarioRepository.findById(UUID.fromString(appUserId))
                .orElseThrow(() -> new RegraDeNegocioException("Usuario do evento Telegram nao encontrado"));
    }

    private Conta resolverContaPadrao(Usuario usuario) {
        return contaRepository.findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(usuario.getId()).stream()
                .findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Nenhuma conta ativa disponivel para o usuario"));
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
        LocalDate dataBase = dataLancamento != null ? dataLancamento : LocalDate.now();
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
                    dataBase.plusMonths(indice - 1L),
                    observacaoParcela,
                    false,
                    null,
                    conta.getId().toString(),
                    categoria.getId().toString(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null);

            criadas.add(transacaoService.criar(usuario.getId(), null, request));
        }

        return criadas;
    }

    private List<Transacao> localizarTransacoesAlvo(Usuario usuario, Map<String, Object> transaction) {
        List<Transacao> recentes = carregarUltimasTransacoesDoUsuario(usuario);
        boolean possuiFiltros = possuiFiltrosTransacao(transaction);

        if (!possuiFiltros && !recentes.isEmpty()) {
            return recentes;
        }

        BigDecimal valor = parseValor(transaction.get("valor"));
        TipoTransacao tipo = parseTipo(transaction.get("tipo"));
        LocalDate data = parseData(transaction.get("dataLancamento"));
        String descricao = asString(transaction.get("descricao"));
        String categoriaNome = asString(transaction.get("categoriaSugerida"));
        List<String> recentesIds = recentes.stream().map(transacao -> transacao.getId().toString()).toList();

        List<TransacaoPontuada> pontuadas = transacaoRepository
                .findByUsuarioIdAndExcluidoFalseOrderByDataLancamentoDesc(usuario.getId()).stream()
                .limit(200)
                .map(transacao -> new TransacaoPontuada(transacao, pontuarTransacao(transacao, valor, tipo, data, descricao, categoriaNome, recentesIds)))
                .filter(item -> item.pontuacao() > 0)
                .sorted(Comparator.comparingInt(TransacaoPontuada::pontuacao).reversed()
                        .thenComparing(item -> item.transacao().getDataLancamento(), Comparator.reverseOrder())
                        .thenComparing(item -> item.transacao().getCriadoEm(), Comparator.reverseOrder()))
                .toList();

        if (!pontuadas.isEmpty()) {
            int quantidade = (!recentes.isEmpty() && !possuiFiltros) ? recentes.size() : 1;
            return pontuadas.stream()
                    .limit(quantidade)
                    .map(TransacaoPontuada::transacao)
                    .toList();
        }

        return recentes;
    }

    private int pontuarTransacao(
            Transacao transacao,
            BigDecimal valor,
            TipoTransacao tipo,
            LocalDate data,
            String descricao,
            String categoriaNome,
            List<String> recentesIds) {

        int pontos = 0;

        if (tipo != null) {
            if (transacao.getTipo() != tipo) {
                return 0;
            }
            pontos += 20;
        }

        if (data != null) {
            long diferencaDias = Math.abs(transacao.getDataLancamento().toEpochDay() - data.toEpochDay());
            if (diferencaDias == 0) {
                pontos += 35;
            } else if (diferencaDias == 1) {
                pontos += 12;
            } else {
                return 0;
            }
        }

        if (valor != null) {
            BigDecimal diferenca = transacao.getValor().subtract(valor).abs();
            if (diferenca.compareTo(BigDecimal.ZERO) == 0) {
                pontos += 35;
            } else if (diferenca.compareTo(new BigDecimal("1.00")) <= 0) {
                pontos += 25;
            } else if (diferenca.compareTo(new BigDecimal("5.00")) <= 0) {
                pontos += 15;
            } else if (valor.compareTo(BigDecimal.ZERO) > 0
                    && diferenca.compareTo(valor.multiply(new BigDecimal("0.25"))) <= 0) {
                pontos += 8;
            } else if (descricao == null && categoriaNome == null && data == null) {
                return 0;
            }
        }

        if (descricao != null && !descricao.isBlank()) {
            String descricaoNormalizada = normalizar(descricao);
            String transacaoNormalizada = normalizar(transacao.getDescricao());
            if (transacaoNormalizada.contains(descricaoNormalizada) || descricaoNormalizada.contains(transacaoNormalizada)) {
                pontos += 35;
            } else {
                return 0;
            }
        }

        if (categoriaNome != null && !categoriaNome.isBlank()) {
            String categoriaNormalizada = normalizar(categoriaNome);
            String categoriaTransacao = normalizar(transacao.getCategoria().getNome());
            if (categoriaTransacao.contains(categoriaNormalizada) || categoriaNormalizada.contains(categoriaTransacao)) {
                pontos += 25;
            } else {
                return 0;
            }
        }

        if (recentesIds.contains(transacao.getId().toString())) {
            pontos += 18;
        }

        return pontos;
    }

    private ConsultaSaldo parseConsulta(Map<String, Object> query, String textoOriginal) {
        String metric = asString(query.get("metric"));
        String scope = asString(query.get("scope"));
        LocalDate hoje = LocalDate.now();
        LocalDate dataInicio = parseData(query.get("dataInicio"));
        LocalDate dataFim = parseData(query.get("dataFim"));

        if ("day".equals(scope)) {
            LocalDate dataBase = textoContem(textoOriginal, "ontem") ? hoje.minusDays(1) : hoje;
            dataInicio = dataInicio != null ? dataInicio : dataBase;
            dataFim = dataFim != null ? dataFim : dataBase;
        }

        if ("month".equals(scope)) {
            dataInicio = dataInicio != null ? dataInicio : hoje.withDayOfMonth(1);
            dataFim = dataFim != null ? dataFim : hoje;
        }

        return new ConsultaSaldo(
                metric != null ? metric : "summary",
                scope,
                dataInicio,
                dataFim,
                asString(query.get("categoriaSugerida")),
                parseTipo(query.get("tipo")),
                asString(query.get("descricao")));
    }

    private String montarRespostaConsulta(Usuario usuario, ConsultaSaldo consulta) {
        if ("balance".equals(consulta.metric())
                && consulta.dataInicio() == null
                && consulta.dataFim() == null
                && (consulta.categoriaSugerida() == null || consulta.categoriaSugerida().isBlank())
                && (consulta.descricao() == null || consulta.descricao().isBlank())
                && consulta.tipo() == null) {

            BigDecimal saldoAtual = contaRepository.findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(usuario.getId()).stream()
                    .map(Conta::getSaldoAtual)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            return "Seu saldo atual consolidado esta em %s.".formatted(formatarMoeda(saldoAtual));
        }

        List<Transacao> filtradas = filtrarTransacoesParaConsulta(usuario, consulta);
        if (filtradas.isEmpty()) {
            return "Nao encontrei transacoes para essa consulta no Kofre.";
        }

        BigDecimal receitas = somarPorTipo(filtradas, TipoTransacao.RECEITA);
        BigDecimal despesas = somarPorTipo(filtradas, TipoTransacao.DESPESA);
        BigDecimal liquido = receitas.subtract(despesas);
        String contexto = montarContextoConsulta(consulta);

        return switch (consulta.metric()) {
            case "expense_total" -> "Suas despesas%s somam %s em %d transacoes."
                    .formatted(contexto, formatarMoeda(despesas), contarTipo(filtradas, TipoTransacao.DESPESA));
            case "income_total" -> "Suas receitas%s somam %s em %d transacoes."
                    .formatted(contexto, formatarMoeda(receitas), contarTipo(filtradas, TipoTransacao.RECEITA));
            default -> "Resumo%s: receitas %s, despesas %s, saldo liquido %s em %d transacoes."
                    .formatted(contexto, formatarMoeda(receitas), formatarMoeda(despesas), formatarMoeda(liquido), filtradas.size());
        };
    }

    private List<Transacao> filtrarTransacoesParaConsulta(Usuario usuario, ConsultaSaldo consulta) {
        return transacaoRepository.findByUsuarioIdAndExcluidoFalseOrderByDataLancamentoDesc(usuario.getId()).stream()
                .filter(transacao -> consulta.dataInicio() == null || !transacao.getDataLancamento().isBefore(consulta.dataInicio()))
                .filter(transacao -> consulta.dataFim() == null || !transacao.getDataLancamento().isAfter(consulta.dataFim()))
                .filter(transacao -> consulta.tipo() == null || transacao.getTipo() == consulta.tipo())
                .filter(transacao -> consulta.categoriaSugerida() == null
                        || consulta.categoriaSugerida().isBlank()
                        || normalizar(transacao.getCategoria().getNome()).contains(normalizar(consulta.categoriaSugerida())))
                .filter(transacao -> consulta.descricao() == null
                        || consulta.descricao().isBlank()
                        || normalizar(transacao.getDescricao()).contains(normalizar(consulta.descricao())))
                .toList();
    }

    private BigDecimal somarPorTipo(List<Transacao> transacoes, TipoTransacao tipo) {
        return transacoes.stream()
                .filter(transacao -> transacao.getTipo() == tipo)
                .map(Transacao::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private long contarTipo(List<Transacao> transacoes, TipoTransacao tipo) {
        return transacoes.stream().filter(transacao -> transacao.getTipo() == tipo).count();
    }

    private String montarContextoConsulta(ConsultaSaldo consulta) {
        List<String> partes = new ArrayList<>();
        if (consulta.categoriaSugerida() != null && !consulta.categoriaSugerida().isBlank()) {
            partes.add(" na categoria " + consulta.categoriaSugerida());
        }
        if (consulta.descricao() != null && !consulta.descricao().isBlank()) {
            partes.add(" com filtro " + consulta.descricao());
        }
        if (consulta.dataInicio() != null && consulta.dataFim() != null) {
            if (consulta.dataInicio().equals(consulta.dataFim())) {
                partes.add(" em " + consulta.dataInicio().format(DATE_FORMATTER));
            } else {
                partes.add(" de " + consulta.dataInicio().format(DATE_FORMATTER) + " ate " + consulta.dataFim().format(DATE_FORMATTER));
            }
        } else if (consulta.dataInicio() != null) {
            partes.add(" a partir de " + consulta.dataInicio().format(DATE_FORMATTER));
        } else if (consulta.dataFim() != null) {
            partes.add(" ate " + consulta.dataFim().format(DATE_FORMATTER));
        }
        return partes.isEmpty() ? "" : partes.stream().reduce("", String::concat);
    }

    private List<Transacao> carregarUltimasTransacoesDoUsuario(Usuario usuario) {
        Map<String, Object> estadoUsuario = firebaseTelegramService.buscarUsuarioTelegram(usuario.getId().toString());
        List<UUID> ids = extrairUltimasTransacoesIds(estadoUsuario);
        if (ids.isEmpty()) {
            return List.of();
        }

        return transacaoRepository.findByIdInAndUsuarioIdAndExcluidoFalse(ids, usuario.getId());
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
        if (texto == null || texto.isBlank()) {
            return null;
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

    private TipoTransacao exigirTipo(TipoTransacao tipo) {
        if (tipo == null) {
            throw new RegraDeNegocioException("Tipo da transacao ausente");
        }
        return tipo;
    }

    private BigDecimal parseValor(Object valor) {
        if (valor instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        }

        String texto = asString(valor);
        if (texto == null || texto.isBlank()) {
            return null;
        }

        try {
            String normalizado = texto.replace("R$", "").replace(" ", "").replace(".", "").replace(",", ".");
            return new BigDecimal(normalizado).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new RegraDeNegocioException("Valor da transacao invalido: " + texto);
        }
    }

    private BigDecimal exigirValor(BigDecimal valor) {
        if (valor == null) {
            throw new RegraDeNegocioException("Valor da transacao ausente");
        }
        return valor;
    }

    private LocalDate parseData(Object valor) {
        String texto = asString(valor);
        if (texto == null || texto.isBlank()) {
            return null;
        }

        return LocalDate.parse(texto);
    }

    private LocalDate resolverData(LocalDate dataInformada, String textoOriginal) {
        if (dataInformada != null) {
            return dataInformada;
        }
        if (textoContem(textoOriginal, "ontem")) {
            return LocalDate.now().minusDays(1);
        }
        if (textoContem(textoOriginal, "hoje")) {
            return LocalDate.now();
        }
        return null;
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

    @SuppressWarnings("unchecked")
    private Map<String, Object> extrairMapa(Map<String, Object> metadata, String chave) {
        return metadata.get(chave) instanceof Map<?, ?> mapa
                ? (Map<String, Object>) mapa
                : Map.of();
    }

    private boolean possuiFiltrosTransacao(Map<String, Object> transaction) {
        return parseValor(transaction.get("valor")) != null
                || parseTipo(transaction.get("tipo")) != null
                || parseData(transaction.get("dataLancamento")) != null
                || possuiTexto(transaction.get("descricao"))
                || possuiTexto(transaction.get("categoriaSugerida"));
    }

    private boolean possuiTexto(Object valor) {
        return valor instanceof String texto && !texto.isBlank();
    }

    private boolean textoContem(String textoOriginal, String alvo) {
        return normalizar(textoOriginal).contains(normalizar(alvo));
    }

    private String normalizar(String valor) {
        if (valor == null) {
            return "";
        }

        return Normalizer.normalize(valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    private List<UUID> extrairUltimasTransacoesIds(Map<String, Object> estadoUsuario) {
        if (estadoUsuario == null || !(estadoUsuario.get("lastTelegramTransactionIds") instanceof List<?> ids)) {
            return List.of();
        }

        return ids.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(UUID::fromString)
                .toList();
    }

    private void atualizarUltimasTransacoesNoFirebase(String appUserId, List<Transacao> transacoes, String intentType) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("lastTelegramTransactionIds", transacoes.stream().map(transacao -> transacao.getId().toString()).toList());
        payload.put("lastTelegramTransactionType", intentType);
        payload.put("lastTelegramTransactionDescricao", transacoes.isEmpty() ? null : transacoes.get(0).getDescricao());
        firebaseTelegramService.atualizarEstadoUsuarioTelegram(appUserId, payload);
    }

    private void notificarUsuarioSilenciosamente(Usuario usuario, String texto) {
        try {
            telegramGatewayService.enviarMensagemUsuario(usuario, texto);
        } catch (Exception ex) {
            log.warn("Nao foi possivel enviar resposta final do Telegram ao usuario {}: {}", usuario.getId(), ex.getMessage());
        }
    }

    private String montarMensagemCriacao(List<Transacao> transacoes) {
        if (transacoes.isEmpty()) {
            return "Sua transacao foi registrada no Kofre.";
        }

        Transacao primeira = transacoes.get(0);
        if (transacoes.size() == 1) {
            return "%s de %s com %s em %s adicionada."
                    .formatted(
                            primeira.getTipo() == TipoTransacao.RECEITA ? "Receita" : "Despesa",
                            formatarMoeda(primeira.getValor()),
                            primeira.getDescricao(),
                            primeira.getDataLancamento().format(DATE_FORMATTER));
        }

        BigDecimal total = transacoes.stream().map(Transacao::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
        return "%s parcelada de %s com %s registrada em %d parcelas."
                .formatted(
                        primeira.getTipo() == TipoTransacao.RECEITA ? "Receita" : "Despesa",
                        formatarMoeda(total),
                        primeira.getDescricao(),
                        transacoes.size());
    }

    private String montarMensagemAtualizacao(List<Transacao> transacoes) {
        if (transacoes.isEmpty()) {
            return "Sua transacao foi atualizada no Kofre.";
        }

        Transacao primeira = transacoes.get(0);
        if (transacoes.size() == 1) {
            return "%s com %s atualizada para %s em %s."
                    .formatted(
                            primeira.getTipo() == TipoTransacao.RECEITA ? "Receita" : "Despesa",
                            primeira.getDescricao(),
                            formatarMoeda(primeira.getValor()),
                            primeira.getDataLancamento().format(DATE_FORMATTER));
        }

        BigDecimal total = transacoes.stream().map(Transacao::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
        return "As %d parcelas de %s foram atualizadas. Novo total: %s."
                .formatted(transacoes.size(), primeira.getDescricao(), formatarMoeda(total));
    }

    private String montarMensagemExclusao(List<Transacao> transacoes) {
        if (transacoes.isEmpty()) {
            return "A transacao foi removida do Kofre.";
        }

        Transacao primeira = transacoes.get(0);
        if (transacoes.size() == 1) {
            return "%s com %s de %s em %s foi excluida."
                    .formatted(
                            primeira.getTipo() == TipoTransacao.RECEITA ? "Receita" : "Despesa",
                            primeira.getDescricao(),
                            formatarMoeda(primeira.getValor()),
                            primeira.getDataLancamento().format(DATE_FORMATTER));
        }

        BigDecimal total = transacoes.stream().map(Transacao::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
        return "%d transacoes relacionadas a %s foram excluidas, totalizando %s."
                .formatted(transacoes.size(), primeira.getDescricao(), formatarMoeda(total));
    }

    private String formatarMoeda(BigDecimal valor) {
        NumberFormat format = NumberFormat.getCurrencyInstance(LOCALE_PT_BR);
        return format.format(valor);
    }

    private enum ResultadoEvento {
        PROCESSADO,
        IGNORADO
    }

    private record ConsultaSaldo(
            String metric,
            String scope,
            LocalDate dataInicio,
            LocalDate dataFim,
            String categoriaSugerida,
            TipoTransacao tipo,
            String descricao) {
    }

    private record TransacaoPontuada(
            Transacao transacao,
            int pontuacao) {
    }
}
