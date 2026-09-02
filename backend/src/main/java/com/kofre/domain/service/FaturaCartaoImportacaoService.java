package com.kofre.domain.service;

import com.kofre.application.dto.FaturaImportacaoDtos.AnaliseFaturaResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.HistoricoImportacaoItemResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.HistoricoImportacaoResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.ItemIgnoradoResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.ItemPreviewResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.ItemProcessarRequest;
import com.kofre.application.dto.FaturaImportacaoDtos.ProcessarFaturaRequest;
import com.kofre.application.dto.FaturaImportacaoDtos.ProcessarFaturaResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.ResumoAnaliseResponse;
import com.kofre.application.dto.TransacaoDtos.TransacaoRequest;
import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.ImportacaoFaturaCartao;
import com.kofre.domain.model.ImportacaoFaturaCartaoItem;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.TipoCategoria;
import com.kofre.domain.model.TipoDespesaCategoria;
import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.ImportacaoFaturaCartaoItemRepository;
import com.kofre.domain.repository.ImportacaoFaturaCartaoRepository;
import com.kofre.domain.repository.TransacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.infrastructure.ai.GeminiFaturaClassifierClient;
import com.kofre.infrastructure.ai.GeminiVisionFaturaClient;
import com.kofre.infrastructure.ai.GeminiVisionFaturaClient.FaturaVisionResult;
import com.kofre.infrastructure.ai.GeminiVisionFaturaClient.ItemVision;
import com.kofre.infrastructure.ai.GeminiFaturaClassifierClient.CategoriaDisponivel;
import com.kofre.infrastructure.ai.GeminiFaturaClassifierClient.ItemCategoriaGemini;
import com.kofre.infrastructure.ai.GeminiFaturaClassifierClient.ItemParaClassificar;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class FaturaCartaoImportacaoService {

    private static final String DEFAULT_CATEGORY_COLOR = "#14b8a6";
    private static final String DEFAULT_CATEGORY_ICON = "tag";
    private static final String DEFAULT_CATEGORY_GROUP = "Importadas por fatura";
    private static final String REVIEW_CATEGORY_NAME = "Para revisar IA";
    private static final String REVIEW_CATEGORY_GROUP = "Revisao IA";
    private static final Set<String> GENERIC_REVIEW_CATEGORY_NAMES = Set.of(
            "",
            "compras diversas",
            "outras despesas",
            "despesas diversas",
            "nao identificada");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter SHORT_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yy");
    private static final DateTimeFormatter HYPHEN_DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final Map<String, Integer> MONTHS_PT_BR = Map.ofEntries(
            Map.entry("JAN", 1),
            Map.entry("FEV", 2),
            Map.entry("MAR", 3),
            Map.entry("ABR", 4),
            Map.entry("MAI", 5),
            Map.entry("JUN", 6),
            Map.entry("JUL", 7),
            Map.entry("AGO", 8),
            Map.entry("SET", 9),
            Map.entry("OUT", 10),
            Map.entry("NOV", 11),
            Map.entry("DEZ", 12));
    private static final String DATE_TOKEN_PATTERN =
            "\\d{2}(?:/\\d{2}(?:/\\d{2,4})?|(?:\\s+de)?\\s+\\p{L}{3,}\\.?(?:\\s+\\d{4})?)";
    private static final Pattern TEXTUAL_FULL_DATE_PATTERN =
            Pattern.compile("(?i)(\\d{1,2})(?:\\s+de)?\\s+(\\p{L}{3,})\\.?\\s+(\\d{4})");
    private static final Pattern TEXTUAL_DAY_MONTH_PATTERN =
            Pattern.compile("(?i)(\\d{1,2})(?:\\s+de)?\\s+(\\p{L}{3,})\\.?");
    // Data de vencimento: aceita DD/MM/YYYY, DD-MM-YYYY e DD MMM YYYY (como Nubank: 23 JUN 2026)
    private static final Pattern DUE_DATE_PATTERN = Pattern.compile(
            "(?i)(?:data\\s+de\\s+)?(?:vencimento|venc\\.)\\s*:?\\s*(\\d{2}(?:[/\\-]\\d{2}[/\\-]\\d{4}|\\s+\\p{L}{3,}\\s+\\d{4}))");
    // Padrões Santander
    private static final Pattern INVOICE_TOTAL_PATTERN = Pattern.compile("Total desta Fatura\\s*R\\$\\s*([0-9\\.,]+)");
    private static final Pattern INVOICE_BALANCE_PATTERN = Pattern.compile("Saldo Desta Fatura\\s*([0-9\\.,]+)");
    private static final Pattern PAYMENT_OPTION_TOTAL_PATTERN = Pattern.compile("1\\s+Pagamento Total\\s+R\\$\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_PATTERN = Pattern.compile("Total a Pagar\\s*R\\$\\s*([0-9\\.,]+)");
    // Padrões PicPay
    private static final Pattern TOTAL_PICPAY_SUA_FATURA = Pattern.compile("(?i)total\\s+da\\s+sua\\s+fatura[\\s\\S]{0,20}?R\\$\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_PAGAMENTO_TOTAL = Pattern.compile("(?i)pagamento\\s+total[\\s\\S]{0,20}?R\\$\\s*([0-9\\.,]+)");
    private static final Pattern DESPESAS_MES = Pattern.compile("(?i)despesas\\s+do\\s+m[eê]s\\s+([0-9\\.,]+)");
    // Padrões genéricos — outros bancos
    private static final Pattern TOTAL_FATURA_GENERICO = Pattern.compile("(?i)(?:total\\s+(?:da\\s+)?fatura|valor\\s+total|total\\s+(?:a\\s+)?pagar|total\\s+do\\s+mes)\\s*(?:R\\$)?\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_NUBANK = Pattern.compile("(?i)total\\s+em\\s+[a-z]+\\s+de\\s+\\d{4}\\s*R\\$\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_ITAU = Pattern.compile("(?i)total\\s+(?:geral\\s+)?(?:das\\s+)?(?:compras|despesas)\\s*(?:R\\$)?\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_BRADESCO = Pattern.compile("(?i)total\\s+da\\s+fatura\\s+(?:atual|do\\s+m.s)\\s*(?:R\\$)?\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_BRADESCO_PDF = Pattern.compile("(?i)total\\s+de\\s+fatura[\\s\\S]{0,20}?R\\$\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_BRADESCO_EM_REAL = Pattern.compile("(?i)total\\s+da\\s+fatura\\s+em\\s+real\\s*(?:R\\$)?\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_BB = Pattern.compile("(?i)total\\s+(?:da\\s+)?nota\\s*(?:R\\$)?\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_VALOR_RS = Pattern.compile("(?i)(?:valor|total)\\s*R\\$\\s*([0-9]{1,3}(?:\\.\\d{3})*,\\d{2})");
    private static final Pattern PERIOD_PATTERN = Pattern.compile("Esta Fatura\\s*(\\d{2}/\\d{2}/\\d{2})\\s*a\\s*(\\d{2}/\\d{2}/\\d{2})");
    private static final Pattern TEXTUAL_PERIOD_PATTERN = Pattern.compile(
            "(?i)(?:per[ií]odo\\s+vigente|transa[cç][oõ]es\\s+de|total\\s+de\\s+compras\\s+de\\s+todos\\s+os\\s+cart[oõ]es,?)\\s*:?\\s*(\\d{2}\\s+\\p{L}{3})\\s+a\\s*(\\d{2}\\s+\\p{L}{3})");
    private static final Pattern CARD_FINAL_PATTERN = Pattern.compile("XXXX\\s+XXXX\\s+(\\d{4})");
    private static final Pattern TRANSACTION_LINE_PATTERN = Pattern.compile(
            "^(?:\\d+\\s+)?(?<data>" + DATE_TOKEN_PATTERN + ")\\s+(?:(?:[•*X]{2,}|\\.{2,})\\s*\\d{4}\\s+)?(?<descricao>.+?)\\s+(?<valor>[+−-]?\\s*(?:R\\$\\s*)?\\d{1,3}(?:\\.\\d{3})*,\\d{2})(?<natureza>[DC])?(?<sinalNegativo>\\s+[−-])?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TRANSACTION_LINE_WITHOUT_VALUE_PATTERN = Pattern.compile(
            "^(?:\\d+\\s+)?(?<data>" + DATE_TOKEN_PATTERN + ")\\s+(?:(?:[•*X]{2,}|\\.{2,})\\s*\\d{4}\\s+)?(?<descricao>.+)$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern INSTALLMENT_VALUE_DETAIL_PATTERN = Pattern.compile(
            "(?i)dividid[oa]s?\\s+em\\s+\\d+\\s+parcelas?\\s+de\\s+R\\$\\s*([0-9\\.,]+)");
    private static final Pattern INSTALLMENT_SUFFIX_PATTERN = Pattern.compile(
            "(?i)^(?<descricao>.+?)(?:\\s+Parcela\\s+(?<atualExtenso>\\d{1,2})\\s+de\\s+(?<totalExtenso>\\d{1,2})|\\s*(?<atualCompacto>\\d{1,2})/(?<totalCompacto>\\d{1,2}))\\s*$");
    private static final Pattern INSTALLMENT_INLINE_TEXT_PATTERN = Pattern.compile(
            "(?i)\\bParcela\\s+(?<atual>\\d{1,2})\\s+de\\s+(?<total>\\d{1,2})\\b");
    private static final Pattern INSTALLMENT_INLINE_LABEL_COMPACT_PATTERN = Pattern.compile(
            "(?i)\\bParcela\\s+(?<atual>\\d{1,2})/(?<total>\\d{1,2})\\b");
    private static final Pattern INSTALLMENT_INLINE_DE_PATTERN = Pattern.compile(
            "(?i)(?<!\\d)(?<atual>\\d{1,2})\\s+de\\s+(?<total>\\d{1,2})(?!\\d)");
    private static final Pattern INSTALLMENT_INLINE_COMPACT_PATTERN = Pattern.compile(
            "(?<!\\d)(?<atual>\\d{1,2})/(?<total>\\d{1,2})(?!\\d)");
    private static final Pattern IMPORTED_INVOICE_REFERENCE_PATTERN = Pattern.compile(
            "(?i)importado\\s+da\\s+fatura\\s+([^|]+)");
    private static final Pattern ORIGINAL_PURCHASE_DATE_PATTERN = Pattern.compile(
            "(?i)compra\\s+original\\s+em\\s+(\\d{2}/\\d{2}/\\d{4})");

    private static final String FONTE_GEMINI_VISION = "gemini_vision";
    private static final String FONTE_PARSER_REGEX = "parser_regex";

    private final ContaRepository contaRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;
    private final ImportacaoFaturaCartaoRepository importacaoFaturaCartaoRepository;
    private final ImportacaoFaturaCartaoItemRepository importacaoFaturaCartaoItemRepository;
    private final TransacaoRepository transacaoRepository;
    private final TransacaoService transacaoService;
    private final GeminiFaturaClassifierClient geminiFaturaClassifierClient;
    private final GeminiVisionFaturaClient geminiVisionFaturaClient;
    private final PerfilFinanceiroService perfilFinanceiroService;

    @Transactional(readOnly = true)
    public AnaliseFaturaResponse analisar(UUID usuarioId, String perfilId, String contaId, MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraDeNegocioException("Envie um arquivo PDF de fatura para continuar");
        }

        String nomeArquivo = Optional.ofNullable(arquivo.getOriginalFilename()).orElse("fatura.pdf");
        if (!nomeArquivo.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new RegraDeNegocioException("A importação de fatura aceita apenas arquivos PDF");
        }

        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Conta conta = buscarConta(usuarioId, perfilFinanceiro.getId(), contaId);
        Map<String, Integer> fingerprintsExistentes =
                carregarFingerprintsTransacoesManuaisExistentes(usuarioId, perfilFinanceiro.getId(), conta.getId());

        // Tenta Gemini Vision primeiro; fallback para parser de regex se não configurado ou em erro
        byte[] pdfBytes = obterBytesArquivo(arquivo);
        Optional<FaturaVisionResult> visionResult = geminiVisionFaturaClient.analisar(pdfBytes);

        FaturaParseResult parseResult;
        String fonteExtracao;
        if (visionResult.isPresent()) {
            parseResult = parsearFaturaVision(visionResult.get(), nomeArquivo);
            fonteExtracao = FONTE_GEMINI_VISION;
        } else {
            String texto = extrairTextoPdfDeBytes(pdfBytes, nomeArquivo);
            parseResult = parsearFatura(texto, nomeArquivo);
            fonteExtracao = FONTE_PARSER_REGEX;
        }

        FaturaParseResult parseResultSemDuplicados = removerItensJaImportados(
                parseResult,
                Map.of(),
                fingerprintsExistentes);

        List<Categoria> categorias = filtrarCategoriasDespesa(
                categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(
                        usuarioId,
                        perfilFinanceiro.getId()));
        ClassificacaoResult classificacao = classificarItens(parseResultSemDuplicados.itens(), categorias);

        List<ItemPreviewResponse> itensPreview = parseResultSemDuplicados.itens().stream()
                .map(item -> montarItemPreview(item, classificacao.sugestoesPorItem(), categorias))
                .sorted(Comparator.comparing(ItemPreviewResponse::dataLancamento).thenComparing(ItemPreviewResponse::descricao))
                .toList();

        BigDecimal valorSelecionado = itensPreview.stream()
                .filter(item -> Boolean.TRUE.equals(item.selecionado()))
                .map(ItemPreviewResponse::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal valorIgnorado = parseResultSemDuplicados.itensIgnorados().stream()
                .map(FaturaIgnoredItem::valor)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int totalParceladasBanco = (int) itensPreview.stream()
                .filter(item -> "PARCELADA_BANCO".equals(item.tipoParcelamento()))
                .count();
        int totalParceladasExternas = (int) itensPreview.stream()
                .filter(item -> "PARCELADA_EXTERNA".equals(item.tipoParcelamento()))
                .count();
        int totalAvista = (int) itensPreview.stream()
                .filter(item -> "AVISTA".equals(item.tipoParcelamento()))
                .count();
        int totalCategoriasNovas = (int) itensPreview.stream()
                .filter(item -> Boolean.TRUE.equals(item.categoriaNova()))
                .count();

        return new AnaliseFaturaResponse(
                conta.getId().toString(),
                conta.getNome(),
                nomeArquivo,
                parseResultSemDuplicados.referencia(),
                parseResultSemDuplicados.cartaoFinal(),
                parseResultSemDuplicados.vencimento(),
                parseResultSemDuplicados.periodoInicio(),
                parseResultSemDuplicados.periodoFim(),
                parseResultSemDuplicados.totalFatura(),
                valorSelecionado,
                classificacao.provedor(),
                fonteExtracao,
                new ResumoAnaliseResponse(
                        itensPreview.size(),
                        (int) itensPreview.stream().filter(item -> Boolean.TRUE.equals(item.selecionado())).count(),
                        totalCategoriasNovas,
                        totalParceladasBanco,
                        totalParceladasExternas,
                        totalAvista,
                        valorSelecionado,
                        valorIgnorado),
                itensPreview,
                parseResultSemDuplicados.itensIgnorados().stream()
                        .map(item -> new ItemIgnoradoResponse(item.descricao(), item.valor(), item.secaoOrigem().name(), item.motivo()))
                        .toList());
    }

    @Transactional
    public ProcessarFaturaResponse processar(UUID usuarioId, String perfilId, ProcessarFaturaRequest request) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Conta conta = buscarConta(usuarioId, perfilFinanceiro.getId(), request.contaId());
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RegraDeNegocioException("Usuário não encontrado"));
        List<Transacao> transacoesExistentesConta = carregarTransacoesConta(usuarioId, perfilFinanceiro.getId(), conta.getId());
        Map<String, Integer> fingerprintsManuaisExistentes = carregarFingerprintsTransacoesManuaisExistentes(transacoesExistentesConta);

        List<ItemProcessarRequest> itensSelecionados = request.itens().stream()
                .filter(item -> Boolean.TRUE.equals(item.selecionado()))
                .toList();

        if (itensSelecionados.isEmpty()) {
            throw new RegraDeNegocioException("Selecione ao menos um lançamento para processar");
        }

        List<Categoria> categorias = new ArrayList<>(filtrarCategoriasDespesa(
                categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(
                        usuarioId,
                        perfilFinanceiro.getId())));
        List<String> transacoesCriadasIds = new ArrayList<>();
        List<String> categoriasCriadasNomes = new ArrayList<>();
        BigDecimal valorTotal = BigDecimal.ZERO;
        BigDecimal valorImportadoPdf = BigDecimal.ZERO;
        List<HistoricoItemImportado> itensHistorico = new ArrayList<>();
        int totalItensProcessados = 0;

        for (ItemProcessarRequest item : itensSelecionados) {
            List<Transacao> transacoesImportadasSubstituidas =
                    localizarTransacoesImportadasParaSubstituir(transacoesExistentesConta, item);
            if (!transacoesImportadasSubstituidas.isEmpty()) {
                for (Transacao transacaoExistente : transacoesImportadasSubstituidas) {
                    transacaoService.excluir(usuarioId, perfilId, transacaoExistente.getId());
                }
                transacoesExistentesConta.removeIf(transacao ->
                        transacoesImportadasSubstituidas.stream()
                                .anyMatch(removida -> removida.getId().equals(transacao.getId())));
            } else if (consumirFingerprintExistente(fingerprintsManuaisExistentes, gerarFingerprintHistorico(item))) {
                continue;
            }

            boolean categoriaPendenteRevisao = deveMarcarCategoriaParaRevisao(item);
            boolean categoriaJaExistiaPorNome = categoriaPendenteRevisao
                    || item.categoriaId() != null && !item.categoriaId().isBlank()
                    || categorias.stream().anyMatch(categoria ->
                            normalizar(categoria.getNome()).equals(normalizar(item.categoriaNome())));
            Categoria categoria = resolverOuCriarCategoria(usuario, perfilFinanceiro, categorias, item);
            if (categorias.stream().noneMatch(existente -> existente.getId().equals(categoria.getId()))) {
                categorias.add(categoria);
            }
            if (!categoriaJaExistiaPorNome) {
                if (categoriasCriadasNomes.stream().noneMatch(nome -> normalizar(nome).equals(normalizar(categoria.getNome())))) {
                    categoriasCriadasNomes.add(categoria.getNome());
                }
            }

            String observacao = montarObservacao(item, request.referencia(), request.cartaoFinal());
            List<Transacao> transacoesCriadas;
            if (deveGerarParcelasFuturas(item)) {
                transacoesCriadas = transacaoService.criarParcelamentoImportado(
                        usuarioId,
                        perfilId,
                        conta.getId().toString(),
                        categoria.getId().toString(),
                        montarDescricaoBaseParcelada(item),
                        item.valor().setScale(2, RoundingMode.HALF_UP),
                        item.dataLancamento(),
                        request.vencimento(),
                        observacao,
                        "CREDITO",
                        item.parcelaAtual(),
                        item.totalParcelas(),
                        item.divisoes());
            } else {
                transacoesCriadas = List.of(transacaoService.criar(usuarioId, perfilId, new TransacaoRequest(
                        montarDescricao(item),
                        TipoTransacao.DESPESA,
                        item.valor().setScale(2, RoundingMode.HALF_UP),
                        item.dataLancamento(),
                        observacao,
                        false,
                        "CREDITO",
                        conta.getId().toString(),
                        categoria.getId().toString(),
                        null,
                        item.divisoes(),
                        com.kofre.domain.model.StatusPagamentoTransacao.PENDENTE,
                        request.vencimento(),
                        null,
                        null,
                        null,
                        null)));
            }

            transacoesCriadasIds.addAll(transacoesCriadas.stream()
                    .map(transacao -> transacao.getId().toString())
                    .toList());
            valorTotal = valorTotal.add(transacoesCriadas.stream()
                    .map(Transacao::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            valorImportadoPdf = valorImportadoPdf.add(item.valor());
            itensHistorico.addAll(montarItensHistorico(item));
            totalItensProcessados++;
            transacoesExistentesConta.addAll(transacoesCriadas);
        }

        if (transacoesCriadasIds.isEmpty()) {
            throw new RegraDeNegocioException("Todos os lançamentos selecionados já foram importados ou cadastrados manualmente para este cartão");
        }

        registrarHistoricoImportacao(
                usuario,
                perfilFinanceiro,
                conta,
                request,
                valorImportadoPdf,
                totalItensProcessados,
                transacoesCriadasIds.size(),
                itensHistorico);

        return new ProcessarFaturaResponse(
                conta.getId().toString(),
                conta.getNome(),
                request.referencia(),
                transacoesCriadasIds.size(),
                valorTotal,
                categoriasCriadasNomes.size(),
                categoriasCriadasNomes,
                transacoesCriadasIds);
    }

    @Transactional(readOnly = true)
    public List<HistoricoImportacaoResponse> listarHistorico(UUID usuarioId, String perfilId, String contaId) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Conta conta = buscarConta(usuarioId, perfilFinanceiro.getId(), contaId);

        return importacaoFaturaCartaoRepository
                .findTop12ByUsuarioIdAndPerfilFinanceiroIdAndContaIdAndExcluidoFalseOrderByCriadoEmDesc(
                        usuarioId,
                        perfilFinanceiro.getId(),
                        conta.getId())
                .stream()
                .map(importacao -> new HistoricoImportacaoResponse(
                        importacao.getId().toString(),
                        conta.getId().toString(),
                        conta.getNome(),
                        importacao.getReferencia(),
                        importacao.getCartaoFinal(),
                        importacao.getNomeArquivo(),
                        importacao.getVencimento(),
                        importacao.getTotalFatura(),
                        importacao.getValorImportadoPdf(),
                        Optional.ofNullable(importacao.getTotalItensImportados()).orElse(0),
                        Optional.ofNullable(importacao.getTotalLancamentosGerados()).orElse(0),
                        importacao.getCriadoEm(),
                        importacao.getItens().stream()
                                .sorted(Comparator.comparing(ImportacaoFaturaCartaoItem::getDataReferencia)
                                        .thenComparing(ImportacaoFaturaCartaoItem::getDescricao))
                                .map(item -> new HistoricoImportacaoItemResponse(
                                        item.getId().toString(),
                                        item.getDescricao(),
                                        item.getValor(),
                                        item.getDataReferencia(),
                                        item.getParcelaAtual(),
                                        item.getTotalParcelas()))
                                .toList()))
                .toList();
    }

    private Conta buscarConta(UUID usuarioId, UUID perfilFinanceiroId, String contaId) {
        return contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        UUID.fromString(contaId),
                        usuarioId,
                        perfilFinanceiroId)
                .orElseThrow(() -> new RegraDeNegocioException("Conta ou cartão não encontrado"));
    }

    private Map<String, List<ImportacaoFaturaCartaoItem>> carregarHistoricoPorFingerprint(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            UUID contaId) {
        return importacaoFaturaCartaoItemRepository
                .listarHistoricoPorConta(usuarioId, perfilFinanceiroId, contaId)
                .stream()
                .collect(Collectors.groupingBy(
                        ImportacaoFaturaCartaoItem::getFingerprint,
                        LinkedHashMap::new,
                        Collectors.toCollection(ArrayList::new)));
    }

    private List<Transacao> carregarTransacoesConta(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            UUID contaId) {
        return transacaoRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(usuarioId, perfilFinanceiroId)
                .stream()
                .filter(transacao -> transacao.getConta() != null && contaId.equals(transacao.getConta().getId()))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private Map<String, Integer> carregarFingerprintsTransacoesManuaisExistentes(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            UUID contaId) {
        return carregarFingerprintsTransacoesManuaisExistentes(
                carregarTransacoesConta(usuarioId, perfilFinanceiroId, contaId));
    }

    private Map<String, Integer> carregarFingerprintsTransacoesManuaisExistentes(List<Transacao> transacoesConta) {
        Map<String, Integer> fingerprints = new LinkedHashMap<>();

        transacoesConta.stream()
                .filter(transacao -> !isTransacaoImportadaDeFatura(transacao))
                .forEach(transacao -> gerarFingerprintsTransacaoExistente(transacao)
                        .forEach(fingerprint -> fingerprints.merge(fingerprint, 1, Integer::sum)));

        return fingerprints;
    }

    private List<Transacao> localizarTransacoesImportadasParaSubstituir(
            List<Transacao> transacoesConta,
            ItemProcessarRequest item) {
        String chaveEstrita = gerarChaveImportacaoAtualizavel(
                item.descricao(),
                item.valor(),
                resolverDataReferenciaHistorico(item.dataCompraOriginal(), item.dataLancamento()),
                item.totalParcelas(),
                true);
        String chaveAmpla = gerarChaveImportacaoAtualizavel(
                item.descricao(),
                item.valor(),
                resolverDataReferenciaHistorico(item.dataCompraOriginal(), item.dataLancamento()),
                item.totalParcelas(),
                false);

        List<Transacao> correspondenciasEstritas = transacoesConta.stream()
                .filter(this::isTransacaoImportadaDeFatura)
                .filter(transacao -> correspondeItemImportado(transacao, item, chaveEstrita, true))
                .toList();

        if (!correspondenciasEstritas.isEmpty()) {
            return correspondenciasEstritas;
        }

        return transacoesConta.stream()
                .filter(this::isTransacaoImportadaDeFatura)
                .filter(transacao -> correspondeItemImportado(transacao, item, chaveAmpla, false))
                .toList();
    }

    private FaturaParseResult removerItensJaImportados(
            FaturaParseResult parseResult,
            Map<String, List<ImportacaoFaturaCartaoItem>> historicoPorFingerprint,
            Map<String, Integer> fingerprintsExistentes) {
        if (historicoPorFingerprint.isEmpty() && fingerprintsExistentes.isEmpty()) {
            return parseResult;
        }

        List<FaturaLineItem> itensDisponiveis = new ArrayList<>();
        List<FaturaIgnoredItem> itensIgnorados = new ArrayList<>(parseResult.itensIgnorados());

        for (FaturaLineItem item : parseResult.itens()) {
            String fingerprint = gerarFingerprintHistorico(item);
            Integer quantidadeExistente = fingerprintsExistentes.get(fingerprint);
            if (quantidadeExistente == null || quantidadeExistente <= 0) {
                itensDisponiveis.add(item);
                continue;
            }

            fingerprintsExistentes.put(fingerprint, quantidadeExistente - 1);
            itensIgnorados.add(new FaturaIgnoredItem(
                    item.getDescricao(),
                    item.getValor(),
                    item.getSecaoOrigem(),
                    "Lançamento já cadastrado manualmente no sistema para este cartão"));
        }

        return new FaturaParseResult(
                parseResult.referencia(),
                parseResult.cartaoFinal(),
                parseResult.vencimento(),
                parseResult.periodoInicio(),
                parseResult.periodoFim(),
                parseResult.totalFatura(),
                itensDisponiveis,
                itensIgnorados);
    }

    private boolean consumirFingerprintExistente(Map<String, Integer> fingerprintsExistentes, String fingerprint) {
        Integer quantidadeExistente = fingerprintsExistentes.get(fingerprint);
        if (quantidadeExistente == null || quantidadeExistente <= 0) {
            return false;
        }
        fingerprintsExistentes.put(fingerprint, quantidadeExistente - 1);
        return true;
    }

    private boolean correspondeItemImportado(
            Transacao transacao,
            ItemProcessarRequest item,
            String chaveEsperada,
            boolean incluirValor) {
        String chaveTransacao = gerarChaveImportacaoAtualizavel(
                transacao.getDescricao(),
                transacao.getValor(),
                resolverDataReferenciaHistorico(
                        extrairDataCompraOriginalObservacao(transacao.getObservacao()),
                        transacao.getDataLancamento()),
                transacao.getParcelaTotal(),
                incluirValor);
        if (!Objects.equals(chaveTransacao, chaveEsperada)) {
            return false;
        }

        if (item.parcelaAtual() == null || item.totalParcelas() == null) {
            return transacao.getParcelaNumero() == null && transacao.getParcelaTotal() == null;
        }

        return Objects.equals(transacao.getParcelaTotal(), item.totalParcelas())
                && transacao.getParcelaNumero() != null
                && transacao.getParcelaNumero() >= item.parcelaAtual()
                && transacao.getParcelaNumero() <= item.totalParcelas();
    }

    private String gerarChaveImportacaoAtualizavel(
            String descricao,
            BigDecimal valor,
            LocalDate dataReferencia,
            Integer totalParcelas,
            boolean incluirValor) {
        List<String> partes = new ArrayList<>();
        partes.add(normalizarDescricaoParaFingerprint(descricao));
        partes.add(Optional.ofNullable(dataReferencia).map(LocalDate::toString).orElse(""));
        partes.add(Optional.ofNullable(totalParcelas).map(String::valueOf).orElse("avista"));
        if (incluirValor) {
            partes.add(Optional.ofNullable(valor)
                    .orElse(BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP)
                    .toPlainString());
        }
        return String.join("|", partes);
    }

    private boolean isTransacaoImportadaDeFatura(Transacao transacao) {
        String observacao = Optional.ofNullable(transacao.getObservacao()).orElse("");
        return IMPORTED_INVOICE_REFERENCE_PATTERN.matcher(observacao).find();
    }

    private LocalDate extrairDataCompraOriginalObservacao(String observacao) {
        if (observacao == null || observacao.isBlank()) {
            return null;
        }

        Matcher matcher = ORIGINAL_PURCHASE_DATE_PATTERN.matcher(observacao);
        if (!matcher.find()) {
            return null;
        }

        try {
            return LocalDate.parse(matcher.group(1), DATE_FORMAT);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private List<String> gerarFingerprintsTransacaoExistente(Transacao transacao) {
        LocalDate dataReferencia = resolverDataReferenciaHistorico(null, transacao.getDataLancamento());
        List<BigDecimal> valoresCandidatos = new ArrayList<>();
        valoresCandidatos.add(transacao.getValor());

        if (Boolean.TRUE.equals(transacao.getCompartilhada())
                && transacao.getDivisoes() != null
                && !transacao.getDivisoes().isEmpty()) {
            BigDecimal valorIntegralDaCompra = transacao.getDivisoes().stream()
                    .map(divisao -> Optional.ofNullable(divisao.getValor()).orElse(BigDecimal.ZERO))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (valorIntegralDaCompra.compareTo(BigDecimal.ZERO) > 0) {
                valoresCandidatos.add(valorIntegralDaCompra);
            }
        }

        if (Boolean.TRUE.equals(transacao.getCompartilhada())
                && !Boolean.TRUE.equals(transacao.getParcelada())
                && transacao.getValorOriginal() != null
                && transacao.getValorOriginal().compareTo(BigDecimal.ZERO) > 0) {
            valoresCandidatos.add(transacao.getValorOriginal());
        }

        return valoresCandidatos.stream()
                .map(valor -> gerarFingerprintHistorico(
                        transacao.getDescricao(),
                        valor,
                        dataReferencia,
                        transacao.getParcelaNumero(),
                        transacao.getParcelaTotal()))
                .distinct()
                .toList();
    }

    private void registrarHistoricoImportacao(
            Usuario usuario,
            PerfilFinanceiro perfilFinanceiro,
            Conta conta,
            ProcessarFaturaRequest request,
            BigDecimal valorImportadoPdf,
            int totalItensImportados,
            int totalLancamentosGerados,
            List<HistoricoItemImportado> itensHistorico) {
        invalidarHistoricoImportacaoAnteriorMesmaReferencia(
                usuario.getId(),
                perfilFinanceiro.getId(),
                conta.getId(),
                request.referencia());

        ImportacaoFaturaCartao importacao = new ImportacaoFaturaCartao();
        importacao.setReferencia(request.referencia());
        importacao.setCartaoFinal(request.cartaoFinal());
        importacao.setNomeArquivo(Optional.ofNullable(request.nomeArquivo()).filter(valor -> !valor.isBlank()).orElse("fatura.pdf"));
        importacao.setVencimento(request.vencimento());
        importacao.setTotalFatura(request.totalFatura());
        importacao.setValorImportadoPdf(valorImportadoPdf.setScale(2, RoundingMode.HALF_UP));
        importacao.setTotalItensImportados(totalItensImportados);
        importacao.setTotalLancamentosGerados(totalLancamentosGerados);
        importacao.setConta(conta);
        importacao.setUsuario(usuario);
        importacao.setPerfilFinanceiro(perfilFinanceiro);
        ImportacaoFaturaCartao importacaoSalva = importacaoFaturaCartaoRepository.save(importacao);

        List<ImportacaoFaturaCartaoItem> itens = itensHistorico.stream()
                .map(item -> {
                    ImportacaoFaturaCartaoItem entidade = new ImportacaoFaturaCartaoItem();
                    entidade.setFingerprint(item.fingerprint());
                    entidade.setDescricao(item.descricao());
                    entidade.setValor(item.valor());
                    entidade.setDataReferencia(item.dataReferencia());
                    entidade.setParcelaAtual(item.parcelaAtual());
                    entidade.setTotalParcelas(item.totalParcelas());
                    entidade.setImportacao(importacaoSalva);
                    return entidade;
                })
                .toList();
        importacaoFaturaCartaoItemRepository.saveAll(itens);
    }

    private void invalidarHistoricoImportacaoAnteriorMesmaReferencia(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            UUID contaId,
            String referencia) {
        importacaoFaturaCartaoRepository
                .findByUsuarioIdAndPerfilFinanceiroIdAndContaIdAndReferenciaAndExcluidoFalse(
                        usuarioId,
                        perfilFinanceiroId,
                        contaId,
                        referencia)
                .forEach(importacaoExistente -> {
                    importacaoExistente.setExcluido(true);
                    importacaoExistente.getItens().forEach(item -> item.setExcluido(true));
                });
    }

    private List<HistoricoItemImportado> montarItensHistorico(ItemProcessarRequest item) {
        LocalDate dataReferencia = resolverDataReferenciaHistorico(item.dataCompraOriginal(), item.dataLancamento());
        if (item.parcelaAtual() != null
                && item.totalParcelas() != null
                && item.totalParcelas() > 1
                && item.parcelaAtual() >= 1
                && item.parcelaAtual() <= item.totalParcelas()) {
            List<HistoricoItemImportado> itens = new ArrayList<>();
            for (int numeroParcela = item.parcelaAtual(); numeroParcela <= item.totalParcelas(); numeroParcela++) {
                itens.add(new HistoricoItemImportado(
                        gerarFingerprintHistorico(item.descricao(), item.valor(), dataReferencia, numeroParcela, item.totalParcelas()),
                        item.descricao().trim(),
                        item.valor().setScale(2, RoundingMode.HALF_UP),
                        dataReferencia,
                        numeroParcela,
                        item.totalParcelas()));
            }
            return itens;
        }

        return List.of(new HistoricoItemImportado(
                gerarFingerprintHistorico(item.descricao(), item.valor(), dataReferencia, null, null),
                item.descricao().trim(),
                item.valor().setScale(2, RoundingMode.HALF_UP),
                dataReferencia,
                null,
                null));
    }

    /** Exposto para diagnóstico via endpoint de debug. */
    public String extrairTextoPdfPublico(MultipartFile arquivo) {
        return extrairTextoPdfDeBytes(obterBytesArquivo(arquivo), arquivo.getOriginalFilename());
    }

    private byte[] obterBytesArquivo(MultipartFile arquivo) {
        try {
            return sanitizarBytesPdf(arquivo.getBytes());
        } catch (IOException ex) {
            throw new RegraDeNegocioException("Não foi possível ler o PDF da fatura");
        }
    }

    private byte[] sanitizarBytesPdf(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return bytes;
        }

        byte[] pdfHeader = "%PDF".getBytes(StandardCharsets.US_ASCII);
        for (int indice = 0; indice <= bytes.length - pdfHeader.length; indice++) {
            boolean cabecalhoEncontrado = true;
            for (int offset = 0; offset < pdfHeader.length; offset++) {
                if (bytes[indice + offset] != pdfHeader[offset]) {
                    cabecalhoEncontrado = false;
                    break;
                }
            }
            if (cabecalhoEncontrado) {
                return indice == 0 ? bytes : Arrays.copyOfRange(bytes, indice, bytes.length);
            }
        }

        return bytes;
    }

    private String extrairTextoPdfDeBytes(byte[] bytes, String nomeArquivo) {
        try (PDDocument document = PDDocument.load(bytes)) {
            return new PDFTextStripper().getText(document);
        } catch (IOException ex) {
            throw new RegraDeNegocioException("Não foi possível ler o PDF da fatura: " + nomeArquivo);
        }
    }

    private String extrairTextoPdf(MultipartFile arquivo) {
        return extrairTextoPdfDeBytes(obterBytesArquivo(arquivo), arquivo.getOriginalFilename());
    }

    /**
     * Converte o resultado do Gemini Vision em FaturaParseResult,
     * reutilizando os enums e a lógica de data existentes.
     */
    private FaturaParseResult parsearFaturaVision(FaturaVisionResult vision, String nomeArquivo) {
        LocalDate vencimento = null;
        if (vision.vencimento() != null && !vision.vencimento().isBlank()) {
            try {
                vencimento = parseDataFlexivel(vision.vencimento());
            } catch (RegraDeNegocioException ignored) {
                // será tratado abaixo
            }
        }
        if (vencimento == null) {
            throw new RegraDeNegocioException("Não foi possível identificar o vencimento da fatura via IA");
        }

        BigDecimal totalFatura = vision.totalFatura() != null
                ? BigDecimal.valueOf(vision.totalFatura()).setScale(2, RoundingMode.HALF_UP)
                : null;

        YearMonth referencia = YearMonth.from(vencimento);
        List<FaturaLineItem> itens = new ArrayList<>();
        List<FaturaIgnoredItem> ignorados = new ArrayList<>();

        for (ItemVision itemVision : vision.itens()) {
            if (itemVision.descricao() == null || itemVision.valor() == null) {
                continue;
            }

            InvoiceSection secao = parsearSecao(itemVision.secao());
            BigDecimal valor = BigDecimal.valueOf(itemVision.valor()).abs().setScale(2, RoundingMode.HALF_UP);
            InstallmentDetails parcela = extrairDetalhesParcela(itemVision.descricao());
            String descricaoNormalizada = parcela.descricaoLimpa();

            if (secao == InvoiceSection.CREDITOS || itemVision.valor() < 0 || isPagamentoOuCredito(descricaoNormalizada)) {
                ignorados.add(new FaturaIgnoredItem(
                        descricaoNormalizada,
                        valor,
                        InvoiceSection.CREDITOS,
                        "Pagamento ou crédito identificado e mantido fora da importação automática"));
                continue;
            }

            LocalDate dataCompra = inferirDataVision(itemVision.data(), vencimento);
            LocalDate dataLancamento = secao == InvoiceSection.PARCELAMENTOS
                    ? vencimento
                    : dataCompra;

            FaturaLineItem item = new FaturaLineItem();
            item.setId(UUID.randomUUID().toString());
            item.setDescricao(descricaoNormalizada);
            item.setValor(valor);
            item.setDataCompraOriginal(dataCompra);
            item.setDataLancamento(dataLancamento);
            item.setSecaoOrigem(secao == InvoiceSection.NENHUMA ? InvoiceSection.DESPESAS : secao);
            Integer parcelaAtual = itemVision.parcelaAtual() != null ? itemVision.parcelaAtual() : parcela.parcelaAtual();
            Integer totalParcelas = itemVision.totalParcelas() != null ? itemVision.totalParcelas() : parcela.totalParcelas();
            item.setParcelaAtual(parcelaAtual);
            item.setTotalParcelas(totalParcelas);
            item.setTipoParcelamento(
                    secao == InvoiceSection.PARCELAMENTOS
                            ? InstallmentKind.PARCELADA_EXTERNA
                            : parcelaAtual != null && totalParcelas != null
                                    ? InstallmentKind.PARCELADA_EXTERNA
                                    : InstallmentKind.AVISTA);
            if (secao == InvoiceSection.PARCELAMENTOS && dataCompra != null) {
                item.setObservacao("Compra original em " + dataCompra.format(DATE_FORMAT));
            }

            itens.add(item);
        }

        if (itens.isEmpty()) {
            throw new RegraDeNegocioException("Não encontrei compras válidas no detalhamento da fatura " + nomeArquivo);
        }

        BigDecimal totalFinal = totalFatura != null
                ? totalFatura
                : itens.stream().map(FaturaLineItem::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);

        return removerParcelasProjetadasDuplicadas(new FaturaParseResult(
                referencia.toString(),
                null,
                vencimento,
                null,
                null,
                totalFinal,
                itens,
                ignorados));
    }

    private InvoiceSection parsearSecao(String secao) {
        if (secao == null) return InvoiceSection.DESPESAS;
        return switch (secao.toUpperCase(Locale.ROOT)) {
            case "PARCELAMENTOS" -> InvoiceSection.PARCELAMENTOS;
            case "CREDITOS" -> InvoiceSection.CREDITOS;
            default -> InvoiceSection.DESPESAS;
        };
    }

    private LocalDate inferirDataVision(String diaMes, LocalDate vencimento) {
        if (diaMes == null || diaMes.isBlank()) return vencimento;
        try {
            String[] partes = diaMes.trim().split("[/\\-]");
            if (partes.length < 2) return vencimento;
            int dia = Integer.parseInt(partes[0]);
            int mes = Integer.parseInt(partes[1]);
            // Usa o ano do vencimento; se o mês da compra for posterior ao vencimento, subtrai 1 ano
            LocalDate candidata = LocalDate.of(vencimento.getYear(), mes, dia);
            if (candidata.isAfter(vencimento)) {
                candidata = candidata.minusYears(1);
            }
            return candidata;
        } catch (Exception ex) {
            return vencimento;
        }
    }

    private FaturaParseResult parsearFatura(String texto, String nomeArquivo) {
        LocalDate vencimento = extrairDataObrigatoria(texto, DUE_DATE_PATTERN, "vencimento da fatura");
        // Tenta extrair o total com padrões específicos (Santander, PicPay) e genéricos (outros bancos)
        Optional<BigDecimal> totalOpcional = extrairValorOpcional(texto, INVOICE_TOTAL_PATTERN)
                .or(() -> extrairValorOpcional(texto, INVOICE_BALANCE_PATTERN))
                .or(() -> extrairValorOpcional(texto, PAYMENT_OPTION_TOTAL_PATTERN))
                .or(() -> extrairValorOpcional(texto, TOTAL_PATTERN))
                // PicPay
                .or(() -> extrairValorOpcional(texto, TOTAL_PICPAY_SUA_FATURA))
                .or(() -> extrairValorOpcional(texto, TOTAL_PAGAMENTO_TOTAL))
                .or(() -> extrairValorOpcional(texto, DESPESAS_MES))
                // Genéricos
                .or(() -> extrairValorOpcional(texto, TOTAL_FATURA_GENERICO))
                .or(() -> extrairValorOpcional(texto, TOTAL_NUBANK))
                .or(() -> extrairValorOpcional(texto, TOTAL_ITAU))
                .or(() -> extrairValorOpcional(texto, TOTAL_BRADESCO))
                .or(() -> extrairValorOpcional(texto, TOTAL_BRADESCO_PDF))
                .or(() -> extrairValorOpcional(texto, TOTAL_BRADESCO_EM_REAL))
                .or(() -> extrairValorOpcional(texto, TOTAL_BB))
                .or(() -> extrairValorOpcional(texto, TOTAL_VALOR_RS));
        // totalFatura será calculado como fallback após extração dos itens caso não encontrado
        BigDecimal totalFatura = totalOpcional.orElse(null);
        Matcher periodMatcher = PERIOD_PATTERN.matcher(texto);
        LocalDate periodoInicio = null;
        LocalDate periodoFim = null;
        if (periodMatcher.find()) {
            periodoInicio = LocalDate.parse(periodMatcher.group(1), SHORT_DATE_FORMAT);
            periodoFim = LocalDate.parse(periodMatcher.group(2), SHORT_DATE_FORMAT);
        } else {
            Matcher periodMatcherTextual = TEXTUAL_PERIOD_PATTERN.matcher(texto);
            if (periodMatcherTextual.find()) {
                periodoFim = inferirDataComAno(periodMatcherTextual.group(2), vencimento);
                periodoInicio = inferirDataNoMesmoPeriodo(periodMatcherTextual.group(1), periodoFim);
            }
        }

        String cartaoFinal = extrairTexto(texto, CARD_FINAL_PATTERN).orElse(null);
        YearMonth referencia = YearMonth.from(vencimento);
        List<String> linhas = texto.lines()
                .map(String::trim)
                .filter(linha -> !linha.isBlank())
                .toList();

        int inicioDetalhamento = encontrarInicioDetalhamento(linhas);
        List<FaturaLineItem> itens = new ArrayList<>();
        List<FaturaIgnoredItem> ignorados = new ArrayList<>();
        InvoiceSection secaoAtual = InvoiceSection.NENHUMA;
        FaturaLineItem ultimoParcelamento = null;

        for (int indice = inicioDetalhamento; indice < linhas.size(); indice++) {
            String linha = linhas.get(indice).replace('\u00A0', ' ').trim();

            if (linha.startsWith("Resumo da Fatura")) {
                break;
            }
            if (linha.equalsIgnoreCase("Demonstrativo")) {
                secaoAtual = InvoiceSection.DESPESAS;
                continue;
            }
            if (linha.equalsIgnoreCase("Pagamento e Demais Créditos")) {
                secaoAtual = InvoiceSection.CREDITOS;
                continue;
            }
            if (linha.equalsIgnoreCase("Despesas")) {
                secaoAtual = InvoiceSection.DESPESAS;
                continue;
            }
            if (linha.equalsIgnoreCase("Parcelamentos")) {
                secaoAtual = InvoiceSection.PARCELAMENTOS;
                continue;
            }
            String linhaNormalizada = normalizar(linha);
            if (linhaNormalizada.startsWith("compras parceladas")) {
                secaoAtual = InvoiceSection.PARCELAMENTOS;
                continue;
            }
            if (linhaNormalizada.startsWith("guia de consumo")
                    || linhaNormalizada.startsWith("outros")
                    || linhaNormalizada.startsWith("anuidade")) {
                secaoAtual = InvoiceSection.DESPESAS;
                continue;
            }
            if (isInicioSecaoProximasFaturas(linha)) {
                break;
            }
            if (deveIgnorarLinha(linha)) {
                continue;
            }
            if (linha.startsWith("*Juros")) {
                if (ultimoParcelamento != null) {
                    ultimoParcelamento.setTipoParcelamento(InstallmentKind.PARCELADA_BANCO);
                    ultimoParcelamento.setObservacao(
                            combinarTexto(ultimoParcelamento.getObservacao(), linha.replace("*", "")));
                }
                continue;
            }

            TransactionMatch transactionMatch = casarTransacao(linhas, indice);
            if (transactionMatch == null) {
                continue;
            }
            int linhasConsumidas = transactionMatch.linhasConsumidas();

            String descricaoBruta = transactionMatch.descricao().trim().replaceAll("\\s{2,}", " ");
            BigDecimal valor = parseValorAbsoluto(transactionMatch.valor());
            if (transactionMatch.creditoPorMarcacao()) {
                valor = valor.negate();
            }
            InstallmentDetails parcela = extrairDetalhesParcela(descricaoBruta);
            if (parcela.parcelaAtual() == null
                    && indice + linhasConsumidas + 1 < linhas.size()
                    && isLinhaSomenteParcela(linhas.get(indice + linhasConsumidas + 1))) {
                InstallmentDetails parcelaComLinhaSeguinte = extrairDetalhesParcela(
                        descricaoBruta + " " + linhas.get(indice + linhasConsumidas + 1).trim());
                if (parcelaComLinhaSeguinte.parcelaAtual() != null && parcelaComLinhaSeguinte.totalParcelas() != null) {
                    parcela = parcelaComLinhaSeguinte;
                    linhasConsumidas++;
                }
            }
            indice += linhasConsumidas;
            String descricao = parcela.descricaoLimpa();
            Integer parcelaAtual = parcela.parcelaAtual();
            Integer totalParcelas = parcela.totalParcelas();

            LocalDate dataCompra = inferirData(transactionMatch.data(), periodoInicio, periodoFim, secaoAtual);
            LocalDate dataLancamento = secaoAtual == InvoiceSection.PARCELAMENTOS
                    ? Optional.ofNullable(periodoFim).orElse(vencimento)
                    : dataCompra;

            if (secaoAtual == InvoiceSection.CREDITOS || valor.signum() < 0 || isPagamentoOuCredito(descricao)) {
                ignorados.add(new FaturaIgnoredItem(
                        descricao,
                        valor.abs(),
                        InvoiceSection.CREDITOS,
                        "Pagamento ou crédito identificado e mantido fora da importação automática"));
                continue;
            }

            FaturaLineItem item = new FaturaLineItem();
            item.setId(UUID.randomUUID().toString());
            item.setDescricao(descricao);
            item.setValor(valor.abs());
            item.setDataCompraOriginal(dataCompra);
            item.setDataLancamento(dataLancamento);
            item.setSecaoOrigem(secaoAtual == InvoiceSection.NENHUMA ? InvoiceSection.DESPESAS : secaoAtual);
            item.setTipoParcelamento(secaoAtual == InvoiceSection.PARCELAMENTOS
                    ? InstallmentKind.PARCELADA_EXTERNA
                    : parcelaAtual != null && totalParcelas != null
                            ? InstallmentKind.PARCELADA_EXTERNA
                            : InstallmentKind.AVISTA);
            item.setParcelaAtual(parcelaAtual);
            item.setTotalParcelas(totalParcelas);
            if (secaoAtual == InvoiceSection.PARCELAMENTOS && dataCompra != null) {
                item.setObservacao("Compra original em " + dataCompra.format(DATE_FORMAT));
            }

            itens.add(item);
            ultimoParcelamento = secaoAtual == InvoiceSection.PARCELAMENTOS ? item : null;
        }

        if (itens.isEmpty()) {
            throw new RegraDeNegocioException("Não encontrei compras válidas no detalhamento da fatura " + nomeArquivo);
        }

        // Se o total não foi identificado nos padrões conhecidos, usa a soma dos itens extraídos como fallback
        BigDecimal totalFaturaFinal = totalFatura != null
                ? totalFatura
                : itens.stream().map(FaturaLineItem::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);

        return removerParcelasProjetadasDuplicadas(new FaturaParseResult(
                referencia.toString(),
                cartaoFinal,
                vencimento,
                periodoInicio,
                periodoFim,
                totalFaturaFinal,
                itens,
                ignorados));
    }

    private FaturaParseResult removerParcelasProjetadasDuplicadas(FaturaParseResult parseResult) {
        Map<String, List<FaturaLineItem>> grupos = parseResult.itens().stream()
                .collect(Collectors.groupingBy(
                        this::gerarChaveAgrupamentoParcelasProjetadas,
                        LinkedHashMap::new,
                        Collectors.toCollection(ArrayList::new)));

        List<FaturaLineItem> itensFiltrados = new ArrayList<>();
        List<FaturaIgnoredItem> ignorados = new ArrayList<>(parseResult.itensIgnorados());

        for (List<FaturaLineItem> grupo : grupos.values()) {
            List<FaturaLineItem> ordenados = grupo.stream()
                    .sorted(Comparator.comparing(FaturaLineItem::getParcelaAtual, Comparator.nullsLast(Integer::compareTo))
                            .thenComparing(item -> resolverDataReferenciaHistorico(item.getDataCompraOriginal(), item.getDataLancamento()))
                            .thenComparing(FaturaLineItem::getDescricao))
                    .toList();

            FaturaLineItem ultimoMantido = null;
            for (FaturaLineItem item : ordenados) {
                if (ultimoMantido != null && saoParcelasProjetadasDaMesmaCompra(ultimoMantido, item)) {
                    ignorados.add(new FaturaIgnoredItem(
                            item.getDescricao(),
                            item.getValor(),
                            item.getSecaoOrigem(),
                            "Parcela projetada para próxima fatura ignorada para evitar duplicidade na importação"));
                    continue;
                }

                itensFiltrados.add(item);
                ultimoMantido = item;
            }
        }

        return new FaturaParseResult(
                parseResult.referencia(),
                parseResult.cartaoFinal(),
                parseResult.vencimento(),
                parseResult.periodoInicio(),
                parseResult.periodoFim(),
                parseResult.totalFatura(),
                itensFiltrados,
                ignorados);
    }

    private String gerarChaveAgrupamentoParcelasProjetadas(FaturaLineItem item) {
        LocalDate dataReferencia = resolverDataReferenciaHistorico(item.getDataCompraOriginal(), item.getDataLancamento());
        String descricaoNormalizada = normalizarDescricaoParaFingerprint(item.getDescricao());
        String valor = Optional.ofNullable(item.getValor())
                .orElse(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString();
        String data = Optional.ofNullable(dataReferencia).map(LocalDate::toString).orElse("");
        String totalParcelas = Optional.ofNullable(item.getTotalParcelas()).map(String::valueOf).orElse("avista");
        return String.join("|", descricaoNormalizada, valor, data, totalParcelas);
    }

    private boolean saoParcelasProjetadasDaMesmaCompra(FaturaLineItem atual, FaturaLineItem proxima) {
        if (atual.getParcelaAtual() == null
                || proxima.getParcelaAtual() == null
                || atual.getTotalParcelas() == null
                || proxima.getTotalParcelas() == null) {
            return false;
        }

        if (!Objects.equals(atual.getTotalParcelas(), proxima.getTotalParcelas())) {
            return false;
        }

        if (!Objects.equals(
                resolverDataReferenciaHistorico(atual.getDataCompraOriginal(), atual.getDataLancamento()),
                resolverDataReferenciaHistorico(proxima.getDataCompraOriginal(), proxima.getDataLancamento()))) {
            return false;
        }

        return proxima.getParcelaAtual() == atual.getParcelaAtual() + 1;
    }

    private int encontrarInicioDetalhamento(List<String> linhas) {
        for (int indice = 0; indice < linhas.size(); indice++) {
            if (linhas.get(indice).startsWith("Detalhamento da Fatura")
                    || linhas.get(indice).equalsIgnoreCase("Demonstrativo")
                    || linhas.get(indice).equalsIgnoreCase("Lançamentos")
                    || linhas.get(indice).toUpperCase(Locale.ROOT).startsWith("TRANSAÇÕES DE ")) {
                return indice;
            }
        }
        return 0;
    }

    private TransactionMatch casarTransacao(List<String> linhas, int indice) {
        String linhaAtual = linhas.get(indice).replace('\u00A0', ' ').trim();
        Matcher matcherDireto = TRANSACTION_LINE_PATTERN.matcher(linhaAtual);
        if (matcherDireto.matches()) {
            return new TransactionMatch(
                    matcherDireto.group("data"),
                    matcherDireto.group("descricao"),
                    matcherDireto.group("valor"),
                    isCreditoPorMarcacao(
                            matcherDireto.group("valor"),
                            matcherDireto.group("natureza"),
                            matcherDireto.group("sinalNegativo")),
                    0);
        }

        if (indice + 1 >= linhas.size()) {
            return casarTransacaoParceladaSemValor(linhas, indice);
        }

        String linhaCombinada = combinarLinhasQuebradas(linhaAtual, linhas.get(indice + 1));
        Matcher matcherComUmaLinha = TRANSACTION_LINE_PATTERN.matcher(linhaCombinada);
        if (matcherComUmaLinha.matches()) {
            return new TransactionMatch(
                    matcherComUmaLinha.group("data"),
                    matcherComUmaLinha.group("descricao"),
                    matcherComUmaLinha.group("valor"),
                    isCreditoPorMarcacao(
                            matcherComUmaLinha.group("valor"),
                            matcherComUmaLinha.group("natureza"),
                            matcherComUmaLinha.group("sinalNegativo")),
                    1);
        }

        if (indice + 2 >= linhas.size()) {
            return casarTransacaoParceladaSemValor(linhas, indice);
        }

        String linhaComDuasQuebras = combinarLinhasQuebradas(linhaCombinada, linhas.get(indice + 2));
        Matcher matcherComDuasLinhas = TRANSACTION_LINE_PATTERN.matcher(linhaComDuasQuebras);
        if (matcherComDuasLinhas.matches()) {
            return new TransactionMatch(
                    matcherComDuasLinhas.group("data"),
                    matcherComDuasLinhas.group("descricao"),
                    matcherComDuasLinhas.group("valor"),
                    isCreditoPorMarcacao(
                            matcherComDuasLinhas.group("valor"),
                            matcherComDuasLinhas.group("natureza"),
                            matcherComDuasLinhas.group("sinalNegativo")),
                    2);
        }

        return casarTransacaoParceladaSemValor(linhas, indice);
    }

    private TransactionMatch casarTransacaoParceladaSemValor(List<String> linhas, int indice) {
        String linhaAtual = linhas.get(indice).replace('\u00A0', ' ').trim();
        Matcher matcherSemValor = TRANSACTION_LINE_WITHOUT_VALUE_PATTERN.matcher(linhaAtual);
        if (!matcherSemValor.matches()) {
            return null;
        }

        if (indice + 1 >= linhas.size()) {
            return null;
        }

        String detalheUmaLinha = linhas.get(indice + 1).replace('\u00A0', ' ').trim();
        Matcher matcherValorParcela = INSTALLMENT_VALUE_DETAIL_PATTERN.matcher(detalheUmaLinha);
        int linhasConsumidas = 1;
        if (!matcherValorParcela.find()) {
            if (indice + 2 >= linhas.size()) {
                return null;
            }
            String detalheDuasLinhas = combinarLinhasQuebradas(detalheUmaLinha, linhas.get(indice + 2));
            matcherValorParcela = INSTALLMENT_VALUE_DETAIL_PATTERN.matcher(detalheDuasLinhas);
            if (!matcherValorParcela.find()) {
                return null;
            }
            linhasConsumidas = 2;
        }

        return new TransactionMatch(
                matcherSemValor.group("data"),
                matcherSemValor.group("descricao"),
                matcherValorParcela.group(1),
                false,
                linhasConsumidas);
    }

    private String combinarLinhasQuebradas(String atual, String proxima) {
        String linhaAtual = atual.replace('\u00A0', ' ').trim();
        String proximaLinha = proxima.replace('\u00A0', ' ').trim();

        if (linhaAtual.matches(".*\\d{1,2}/\\d$")
                && proximaLinha.matches("^\\d{1,2}$")) {
            return linhaAtual + proximaLinha;
        }

        return linhaAtual + " " + proximaLinha;
    }

    private boolean isCreditoPorMarcacao(String valorBruto, String natureza, String sinalNegativo) {
        String valor = valorBruto == null ? "" : valorBruto.trim();
        boolean valorNegativoCompacto = valor.startsWith("-R$")
                || valor.startsWith("−R$")
                || valor.matches("^[−-]\\d.*");

        return valor.startsWith("+")
                || valor.startsWith("+R$")
                || "C".equalsIgnoreCase(natureza)
                || sinalNegativo != null
                || valorNegativoCompacto;
    }

    private boolean isLinhaSomenteParcela(String linha) {
        return linha != null && linha.trim().matches("^\\d{1,2}/\\d{1,2}$");
    }

    private boolean deveIgnorarLinha(String linha) {
        return linha.isBlank()
                || linha.matches("^\\d+/\\d+$")
                || linha.equalsIgnoreCase("Crédito/Débito R$")
                || linha.toUpperCase(Locale.ROOT).startsWith("NULL DATA DESCRIÇÃO")
                || linha.startsWith("Compra Data")
                || linha.startsWith("VALOR TOTAL")
                || linha.startsWith("Valor total desta fatura")
                || linha.startsWith("Detalhamento da Fatura")
                || linha.startsWith("Total ")
                || linha.startsWith("Total final ")
                || linha.startsWith("EDSON ")
                || linha.startsWith("@ ")
                || linha.contains("XXXX XXXX")
                || linha.startsWith("Seu cartão Elite")
                || linha.startsWith("O VALOR DA SUA ANUIDADE")
                || linha.startsWith("CONHECA AS CONDICOES")
                || linha.startsWith("WWW.SANTANDER")
                || linha.startsWith("DECLARAÇÃO ANUAL");
    }

    private boolean isInicioSecaoProximasFaturas(String linha) {
        String normalizada = normalizar(linha);
        return normalizada.contains("compras parceladas")
                && normalizada.contains("proximas faturas");
    }

    private LocalDate inferirData(
            String diaMes,
            LocalDate periodoInicio,
            LocalDate periodoFim,
            InvoiceSection secaoAtual) {
        Optional<LocalDate> dataCompleta = tentarParseDataFlexivel(diaMes);
        if (dataCompleta.isPresent()) {
            return dataCompleta.get();
        }

        DiaMes diaMesExtraido = extrairDiaMes(diaMes);
        int dia = diaMesExtraido.dia();
        int mes = diaMesExtraido.mes();

        if (periodoFim == null) {
            return LocalDate.of(LocalDate.now().getYear(), mes, dia);
        }

        if (secaoAtual == InvoiceSection.PARCELAMENTOS) {
            LocalDate candidataMesmoAno = LocalDate.of(periodoFim.getYear(), mes, dia);
            if (!candidataMesmoAno.isAfter(periodoFim)) {
                return candidataMesmoAno;
            }
            return candidataMesmoAno.minusYears(1);
        }

        List<LocalDate> candidatas = List.of(
                LocalDate.of(periodoInicio != null ? periodoInicio.getYear() : periodoFim.getYear(), mes, dia),
                LocalDate.of(periodoFim.getYear(), mes, dia),
                LocalDate.of(periodoFim.getYear() - 1, mes, dia),
                LocalDate.of(periodoFim.getYear() + 1, mes, dia));

        return candidatas.stream()
                .filter(data -> periodoInicio == null || (!data.isBefore(periodoInicio) && !data.isAfter(periodoFim)))
                .findFirst()
                .orElse(LocalDate.of(periodoFim.getYear(), mes, dia));
    }

    private Optional<String> extrairTexto(String texto, Pattern pattern) {
        Matcher matcher = pattern.matcher(texto);
        if (matcher.find()) {
            return Optional.ofNullable(matcher.group(1));
        }
        return Optional.empty();
    }

    private LocalDate extrairDataObrigatoria(String texto, Pattern pattern, String campo) {
        return extrairTexto(texto, pattern)
                .map(this::parseDataFlexivel)
                .orElseThrow(() -> new RegraDeNegocioException("Não foi possível identificar " + campo));
    }

    private LocalDate parseDataFlexivel(String valor) {
        String data = valor == null ? "" : valor.trim().replaceAll("\\s+", " ");
        if (data.isBlank()) {
            throw new RegraDeNegocioException("Data inválida encontrada na fatura: " + valor);
        }
        try {
            return LocalDate.parse(data, DATE_FORMAT);
        } catch (DateTimeParseException ignored) {
            // tenta abaixo
        }
        try {
            return LocalDate.parse(data, HYPHEN_DATE_FORMAT);
        } catch (DateTimeParseException ignored) {
            // tenta abaixo
        }

        Matcher matcher = TEXTUAL_FULL_DATE_PATTERN.matcher(data);
        if (matcher.matches()) {
            int dia = Integer.parseInt(matcher.group(1));
            int mes = resolverMesTexto(matcher.group(2));
            int ano = Integer.parseInt(matcher.group(3));
            return LocalDate.of(ano, mes, dia);
        }

        throw new RegraDeNegocioException("Data inválida encontrada na fatura: " + valor);
    }

    private Optional<LocalDate> tentarParseDataFlexivel(String valor) {
        try {
            return Optional.of(parseDataFlexivel(valor));
        } catch (RegraDeNegocioException ex) {
            return Optional.empty();
        }
    }

    private LocalDate inferirDataComAno(String diaMes, LocalDate referencia) {
        DiaMes valor = extrairDiaMes(diaMes);
        LocalDate candidata = LocalDate.of(referencia.getYear(), valor.mes(), valor.dia());
        if (candidata.isAfter(referencia)) {
            candidata = candidata.minusYears(1);
        }
        return candidata;
    }

    private LocalDate inferirDataNoMesmoPeriodo(String diaMes, LocalDate periodoFim) {
        DiaMes valor = extrairDiaMes(diaMes);
        LocalDate candidata = LocalDate.of(periodoFim.getYear(), valor.mes(), valor.dia());
        if (candidata.isAfter(periodoFim)) {
            candidata = candidata.minusYears(1);
        }
        return candidata;
    }

    private DiaMes extrairDiaMes(String valor) {
        String diaMes = valor == null ? "" : valor.trim().replaceAll("\\s+", " ");
        if (diaMes.contains("/")) {
            String[] partes = diaMes.split("/");
            return new DiaMes(Integer.parseInt(partes[0]), Integer.parseInt(partes[1]));
        }

        Matcher matcher = TEXTUAL_DAY_MONTH_PATTERN.matcher(diaMes);
        if (matcher.matches()) {
            return new DiaMes(Integer.parseInt(matcher.group(1)), resolverMesTexto(matcher.group(2)));
        }

        throw new RegraDeNegocioException("Data inválida encontrada na fatura: " + valor);
    }

    private int resolverMesTexto(String valor) {
        String chave = normalizar(valor)
                .replaceAll("[^a-z0-9]", "")
                .toUpperCase(Locale.ROOT);
        Integer mes = MONTHS_PT_BR.get(chave);
        if (mes == null) {
            throw new RegraDeNegocioException("Mês inválido encontrado na fatura: " + valor);
        }
        return mes;
    }

    private Optional<BigDecimal> extrairValorOpcional(String texto, Pattern pattern) {
        return extrairTexto(texto, pattern).map(this::parseValor);
    }

    private ClassificacaoResult classificarItens(List<FaturaLineItem> itens, List<Categoria> categorias) {
        Map<String, SugestaoCategoria> heuristicas = itens.stream()
                .collect(Collectors.toMap(FaturaLineItem::getId, item -> sugerirCategoriaHeuristica(item, categorias)));

        List<CategoriaDisponivel> categoriasDisponiveis = categorias.stream()
                .map(categoria -> new CategoriaDisponivel(
                        categoria.getId().toString(),
                        categoria.getNome(),
                        categoria.getGrupo(),
                        categoria.getTipoDespesa() != null ? categoria.getTipoDespesa().name() : null))
                .toList();

        List<ItemParaClassificar> itensParaClassificar = itens.stream()
                .map(item -> new ItemParaClassificar(
                        item.getId(),
                        item.getDescricao(),
                        item.getSecaoOrigem().name(),
                        item.getTipoParcelamento().name(),
                        item.getParcelaAtual(),
                        item.getTotalParcelas()))
                .toList();

        Optional<GeminiFaturaClassifierClient.RespostaCategorizacaoGemini> respostaGemini =
                geminiFaturaClassifierClient.categorizar(itensParaClassificar, categoriasDisponiveis);

        if (respostaGemini.isEmpty() || respostaGemini.get().itens() == null || respostaGemini.get().itens().isEmpty()) {
            return new ClassificacaoResult(heuristicas, "heuristica");
        }

        Map<String, SugestaoCategoria> combinadas = new HashMap<>(heuristicas);
        for (ItemCategoriaGemini itemCategoriaGemini : respostaGemini.get().itens()) {
            if (itemCategoriaGemini == null || itemCategoriaGemini.id() == null || itemCategoriaGemini.id().isBlank()) {
                continue;
            }
            String nomeCategoria = Optional.ofNullable(itemCategoriaGemini.categoriaNome())
                    .filter(valor -> !valor.isBlank())
                    .orElseGet(() -> Optional.ofNullable(heuristicas.get(itemCategoriaGemini.id()))
                            .map(SugestaoCategoria::nome)
                            .orElse("Compras diversas"));
            combinadas.put(itemCategoriaGemini.id(), new SugestaoCategoria(
                    nomeCategoria,
                    Optional.ofNullable(itemCategoriaGemini.grupoCategoria())
                            .filter(valor -> !valor.isBlank())
                            .orElseGet(() -> Optional.ofNullable(heuristicas.get(itemCategoriaGemini.id()))
                                    .map(SugestaoCategoria::grupo)
                                    .orElse(DEFAULT_CATEGORY_GROUP)),
                    Optional.ofNullable(itemCategoriaGemini.tipoDespesaCategoria())
                            .filter(valor -> !valor.isBlank())
                            .orElseGet(() -> Optional.ofNullable(heuristicas.get(itemCategoriaGemini.id()))
                                    .map(SugestaoCategoria::tipoDespesa)
                                    .orElse(TipoDespesaCategoria.VARIAVEL.name()))));
        }

        return new ClassificacaoResult(combinadas, "gemini");
    }

    private ItemPreviewResponse montarItemPreview(
            FaturaLineItem item,
            Map<String, SugestaoCategoria> sugestoesPorItem,
            List<Categoria> categorias) {

        SugestaoCategoria sugestao = sugestoesPorItem.getOrDefault(
                item.getId(),
                new SugestaoCategoria("Compras diversas", DEFAULT_CATEGORY_GROUP, TipoDespesaCategoria.VARIAVEL.name()));
        Optional<Categoria> categoriaExistente = categorias.stream()
                .filter(categoria -> normalizar(categoria.getNome()).equals(normalizar(sugestao.nome())))
                .findFirst();

        return new ItemPreviewResponse(
                item.getId(),
                item.getDescricao(),
                item.getValor(),
                item.getDataLancamento(),
                item.getDataCompraOriginal(),
                categoriaExistente.map(categoria -> categoria.getId().toString()).orElse(null),
                categoriaExistente.map(Categoria::getNome).orElse(sugestao.nome()),
                categoriaExistente.isEmpty(),
                categoriaExistente.map(Categoria::getGrupo).orElse(sugestao.grupo()),
                categoriaExistente.map(categoria -> categoria.getTipoDespesa() != null
                                ? categoria.getTipoDespesa().name()
                                : TipoDespesaCategoria.VARIAVEL.name())
                        .orElse(sugestao.tipoDespesa()),
                item.getSecaoOrigem().name(),
                item.getTipoParcelamento().name(),
                item.getParcelaAtual(),
                item.getTotalParcelas(),
                true,
                item.getObservacao());
    }

    private SugestaoCategoria sugerirCategoriaHeuristica(FaturaLineItem item, List<Categoria> categorias) {
        String descricao = normalizar(item.getDescricao());

        Optional<Categoria> categoriaExistente = categorias.stream()
                .filter(categoria -> !normalizar(categoria.getNome()).isBlank())
                .filter(categoria -> descricao.contains(normalizar(categoria.getNome())))
                .findFirst();
        if (categoriaExistente.isPresent()) {
            Categoria categoria = categoriaExistente.get();
            return new SugestaoCategoria(
                    categoria.getNome(),
                    categoria.getGrupo(),
                    categoria.getTipoDespesa() != null ? categoria.getTipoDespesa().name() : TipoDespesaCategoria.VARIAVEL.name());
        }

        if (possuiAlgum(descricao, "uber", "posto", "gas", "ipiranga", "shell", "99")) {
            return new SugestaoCategoria("Transporte", "Mobilidade", TipoDespesaCategoria.VARIAVEL.name());
        }
        if (possuiAlgum(descricao, "mercado", "supermercado", "atacadista", "carrefour", "krill")) {
            return new SugestaoCategoria("Supermercado", "Alimentação", TipoDespesaCategoria.VARIAVEL.name());
        }
        if (possuiAlgum(descricao, "ifd", "keeta", "bar", "restaura", "pastel", "cha online", "lanch")) {
            return new SugestaoCategoria("Restaurantes", "Alimentação", TipoDespesaCategoria.VARIAVEL.name());
        }
        if (possuiAlgum(descricao, "shopee", "mercadolivre", "americanas", "panorama", "utilidades")) {
            return new SugestaoCategoria("Compras online", "Compras", TipoDespesaCategoria.VARIAVEL.name());
        }
        if (possuiAlgum(descricao, "leroy", "sodimac")) {
            return new SugestaoCategoria("Casa e melhorias", "Casa", TipoDespesaCategoria.VARIAVEL.name());
        }
        if (possuiAlgum(descricao, "apple", "netflix", "spotify")) {
            return new SugestaoCategoria("Assinaturas", "Serviços digitais", TipoDespesaCategoria.FIXA.name());
        }
        if (possuiAlgum(descricao, "anuidade")) {
            return new SugestaoCategoria("Tarifas do cartão", "Financeiro", TipoDespesaCategoria.FIXA.name());
        }
        if (item.getTipoParcelamento() == InstallmentKind.PARCELADA_BANCO) {
            return new SugestaoCategoria("Parcelados do banco", "Financeiro", TipoDespesaCategoria.VARIAVEL.name());
        }
        return new SugestaoCategoria("Compras diversas", DEFAULT_CATEGORY_GROUP, TipoDespesaCategoria.VARIAVEL.name());
    }

    private boolean possuiAlgum(String valor, String... termos) {
        for (String termo : termos) {
            if (valor.contains(normalizar(termo))) {
                return true;
            }
        }
        return false;
    }

    private Categoria resolverOuCriarCategoria(
            Usuario usuario,
            PerfilFinanceiro perfilFinanceiro,
            List<Categoria> categorias,
            ItemProcessarRequest item) {
        if (deveMarcarCategoriaParaRevisao(item)) {
            return resolverOuCriarCategoriaRevisao(usuario, perfilFinanceiro, categorias);
        }

        if (item.categoriaId() != null && !item.categoriaId().isBlank()) {
            UUID categoriaId = UUID.fromString(item.categoriaId());
            Categoria categoriaSelecionada = categorias.stream()
                    .filter(categoria -> categoria.getId().equals(categoriaId))
                    .findFirst()
                    .orElseGet(() -> categoriaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                                    categoriaId,
                                    usuario.getId(),
                                    perfilFinanceiro.getId())
                            .orElseThrow(() -> new RegraDeNegocioException("Categoria selecionada não encontrada")));
            validarCategoriaDespesa(categoriaSelecionada);
            return categoriaSelecionada;
        }

        String categoriaNome = Optional.ofNullable(item.categoriaNome())
                .map(String::trim)
                .filter(valor -> !valor.isBlank())
                .orElseThrow(() -> new RegraDeNegocioException("Informe a categoria para todos os lançamentos selecionados"));

        return categorias.stream()
                .filter(categoria -> normalizar(categoria.getNome()).equals(normalizar(categoriaNome)))
                .findFirst()
                .orElseGet(() -> {
                    Categoria categoria = new Categoria();
                    categoria.setNome(categoriaNome);
                    categoria.setCor(DEFAULT_CATEGORY_COLOR);
                    categoria.setIcone(DEFAULT_CATEGORY_ICON);
                    categoria.setTipo(TipoCategoria.DESPESA);
                    categoria.setGrupo(Optional.ofNullable(item.grupoCategoria())
                            .filter(valor -> !valor.isBlank())
                            .orElse(DEFAULT_CATEGORY_GROUP));
                    categoria.setOcultarRelatorios(false);
                    categoria.setTipoDespesa(parseTipoDespesa(item.tipoDespesaCategoria()));
                    categoria.setUsuario(usuario);
                    categoria.setPerfilFinanceiro(perfilFinanceiro);
                    Categoria salva = categoriaRepository.save(categoria);
                    categorias.add(salva);
                    return salva;
                });
    }

    private List<Categoria> filtrarCategoriasDespesa(List<Categoria> categorias) {
        return categorias.stream()
                .filter(categoria -> categoria.getTipo() == TipoCategoria.DESPESA)
                .toList();
    }

    private void validarCategoriaDespesa(Categoria categoria) {
        if (categoria.getTipo() != TipoCategoria.DESPESA) {
            throw new RegraDeNegocioException("A categoria selecionada não corresponde ao tipo da transação");
        }
    }

    private boolean deveMarcarCategoriaParaRevisao(ItemProcessarRequest item) {
        if (item.categoriaId() != null && !item.categoriaId().isBlank()) {
            return false;
        }

        if (normalizar(REVIEW_CATEGORY_NAME).equals(normalizar(item.categoriaNome()))) {
            return true;
        }

        if (!Boolean.TRUE.equals(item.categoriaNova())) {
            return false;
        }

        return GENERIC_REVIEW_CATEGORY_NAMES.contains(normalizar(item.categoriaNome()));
    }

    private Categoria resolverOuCriarCategoriaRevisao(
            Usuario usuario,
            PerfilFinanceiro perfilFinanceiro,
            List<Categoria> categorias) {
        return categorias.stream()
                .filter(categoria -> categoria.getTipo() == TipoCategoria.DESPESA)
                .filter(categoria -> normalizar(categoria.getNome()).equals(normalizar(REVIEW_CATEGORY_NAME)))
                .findFirst()
                .orElseGet(() -> categoriaRepository
                        .findFirstByUsuarioIdAndPerfilFinanceiroIdAndNomeIgnoreCaseAndTipoAndExcluidoFalse(
                                usuario.getId(),
                                perfilFinanceiro.getId(),
                                REVIEW_CATEGORY_NAME,
                                TipoCategoria.DESPESA)
                        .orElseGet(() -> {
                            Categoria categoria = new Categoria();
                            categoria.setNome(REVIEW_CATEGORY_NAME);
                            categoria.setCor("#f59e0b");
                            categoria.setIcone("alert-triangle");
                            categoria.setTipo(TipoCategoria.DESPESA);
                            categoria.setGrupo(REVIEW_CATEGORY_GROUP);
                            categoria.setOcultarRelatorios(true);
                            categoria.setTipoDespesa(TipoDespesaCategoria.VARIAVEL);
                            categoria.setUsuario(usuario);
                            categoria.setPerfilFinanceiro(perfilFinanceiro);
                            Categoria salva = categoriaRepository.save(categoria);
                            categorias.add(salva);
                            return salva;
                        }));
    }

    private TipoDespesaCategoria parseTipoDespesa(String valor) {
        if (valor == null || valor.isBlank()) {
            return TipoDespesaCategoria.VARIAVEL;
        }
        try {
            return TipoDespesaCategoria.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return TipoDespesaCategoria.VARIAVEL;
        }
    }

    private String montarDescricao(ItemProcessarRequest item) {
        if (item.parcelaAtual() == null || item.totalParcelas() == null) {
            return item.descricao().trim();
        }

        String sufixo = "%02d/%02d".formatted(item.parcelaAtual(), item.totalParcelas());
        if (item.descricao().contains(sufixo)) {
            return item.descricao().trim();
        }
        return (item.descricao().trim() + " " + sufixo).trim();
    }

    private boolean deveGerarParcelasFuturas(ItemProcessarRequest item) {
        return item.parcelaAtual() != null
                && item.totalParcelas() != null
                && item.totalParcelas() > 1
                && item.parcelaAtual() >= 1
                && item.parcelaAtual() <= item.totalParcelas();
    }

    private String montarDescricaoBaseParcelada(ItemProcessarRequest item) {
        String descricao = Optional.ofNullable(item.descricao()).orElse("").trim();
        if (descricao.isBlank()) {
            return descricao;
        }

        if (item.parcelaAtual() != null && item.totalParcelas() != null) {
            String sufixoAtual = "%02d/%02d".formatted(item.parcelaAtual(), item.totalParcelas());
            if (descricao.endsWith(sufixoAtual)) {
                return descricao.substring(0, descricao.length() - sufixoAtual.length()).trim();
            }
        }

        return descricao.replaceFirst("\\s+\\d{1,2}/\\d{1,2}$", "").trim();
    }

    private String montarObservacao(ItemProcessarRequest item, String referencia, String cartaoFinal) {
        List<String> partes = new ArrayList<>();
        partes.add("Importado da fatura " + referencia);
        if (cartaoFinal != null && !cartaoFinal.isBlank()) {
            partes.add("Cartão final " + cartaoFinal);
        }
        if (item.parcelaAtual() != null && item.totalParcelas() != null) {
            partes.add("Parcela " + item.parcelaAtual() + "/" + item.totalParcelas());
        }
        if (item.secaoOrigem() != null && !item.secaoOrigem().isBlank()) {
            partes.add("Seção " + item.secaoOrigem());
        }
        if (item.tipoParcelamento() != null && !"AVISTA".equals(item.tipoParcelamento())) {
            partes.add("Tipo " + item.tipoParcelamento());
        }
        if (item.dataCompraOriginal() != null) {
            partes.add("Compra original em " + item.dataCompraOriginal().format(DATE_FORMAT));
        }
        if (item.observacao() != null && !item.observacao().isBlank()) {
            partes.add(item.observacao().trim());
        }
        return String.join(" | ", partes);
    }

    private String combinarTexto(String textoBase, String adicional) {
        if (textoBase == null || textoBase.isBlank()) {
            return adicional;
        }
        return textoBase + " | " + adicional;
    }

    private InstallmentDetails extrairDetalhesParcela(String descricao) {
        if (descricao == null) {
            return new InstallmentDetails("", null, null);
        }

        String normalizada = descricao.trim().replaceAll("\\s{2,}", " ");
        Matcher matcher = INSTALLMENT_SUFFIX_PATTERN.matcher(normalizada);
        if (matcher.matches()) {
            Integer parcelaAtual = parseInteiroOpcional(
                    firstNonBlank(matcher.group("atualExtenso"), matcher.group("atualCompacto")));
            Integer totalParcelas = parseInteiroOpcional(
                    firstNonBlank(matcher.group("totalExtenso"), matcher.group("totalCompacto")));

            if (isParcelaValida(parcelaAtual, totalParcelas)) {
                return new InstallmentDetails(
                        matcher.group("descricao").trim(),
                        parcelaAtual,
                        totalParcelas);
            }
        }

        Matcher matcherExtenso = INSTALLMENT_INLINE_TEXT_PATTERN.matcher(normalizada);
        if (matcherExtenso.find()) {
            Integer parcelaAtual = parseInteiroOpcional(matcherExtenso.group("atual"));
            Integer totalParcelas = parseInteiroOpcional(matcherExtenso.group("total"));
            if (isParcelaValida(parcelaAtual, totalParcelas)) {
                return new InstallmentDetails(
                        removerTrechoParcela(normalizada, matcherExtenso.start(), matcherExtenso.end()),
                        parcelaAtual,
                        totalParcelas);
            }
        }

        Matcher matcherRotuloCompacto = INSTALLMENT_INLINE_LABEL_COMPACT_PATTERN.matcher(normalizada);
        if (matcherRotuloCompacto.find()) {
            Integer parcelaAtual = parseInteiroOpcional(matcherRotuloCompacto.group("atual"));
            Integer totalParcelas = parseInteiroOpcional(matcherRotuloCompacto.group("total"));
            if (isParcelaValida(parcelaAtual, totalParcelas)) {
                return new InstallmentDetails(
                        removerTrechoParcela(normalizada, matcherRotuloCompacto.start(), matcherRotuloCompacto.end()),
                        parcelaAtual,
                        totalParcelas);
            }
        }

        Matcher matcherDe = INSTALLMENT_INLINE_DE_PATTERN.matcher(normalizada);
        while (matcherDe.find()) {
            Integer parcelaAtual = parseInteiroOpcional(matcherDe.group("atual"));
            Integer totalParcelas = parseInteiroOpcional(matcherDe.group("total"));
            if (isParcelaValida(parcelaAtual, totalParcelas)) {
                return new InstallmentDetails(
                        removerTrechoParcela(normalizada, matcherDe.start(), matcherDe.end()),
                        parcelaAtual,
                        totalParcelas);
            }
        }

        Matcher matcherCompacto = INSTALLMENT_INLINE_COMPACT_PATTERN.matcher(normalizada);
        while (matcherCompacto.find()) {
            Integer parcelaAtual = parseInteiroOpcional(matcherCompacto.group("atual"));
            Integer totalParcelas = parseInteiroOpcional(matcherCompacto.group("total"));
            if (isParcelaValida(parcelaAtual, totalParcelas)) {
                return new InstallmentDetails(
                        removerTrechoParcela(normalizada, matcherCompacto.start(), matcherCompacto.end()),
                        parcelaAtual,
                        totalParcelas);
            }
        }

        return new InstallmentDetails(normalizada, null, null);
    }

    private boolean isParcelaValida(Integer parcelaAtual, Integer totalParcelas) {
        return parcelaAtual != null
                && totalParcelas != null
                && parcelaAtual >= 1
                && totalParcelas > 1
                && parcelaAtual <= totalParcelas;
    }

    private String removerTrechoParcela(String descricao, int inicio, int fim) {
        String descricaoSemParcela = (descricao.substring(0, inicio) + " " + descricao.substring(fim))
                .replaceAll("\\s{2,}", " ")
                .trim();
        return descricaoSemParcela
                .replaceAll("\\s+([,.;:\\-])", "$1")
                .replaceAll("\\(\\s*\\)", "")
                .replaceAll("(?i)\\s+principal\\s*\\(R\\$[^\\)]*\\)\\s*\\+\\s*juros\\s*\\(R\\$[^\\)]*\\)", "")
                .replaceAll("(?i)\\s*[-–—]?\\s*parcela\\s*$", "")
                .replaceAll("\\s*[-–—]\\s*$", "")
                .replaceAll("\\s{2,}", " ")
                .trim();
    }

    private Integer parseInteiroOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return Integer.parseInt(valor);
    }

    private String firstNonBlank(String... valores) {
        for (String valor : valores) {
            if (valor != null && !valor.isBlank()) {
                return valor;
            }
        }
        return null;
    }

    private boolean isPagamentoOuCredito(String descricao) {
        String normalizada = normalizar(descricao);
        return normalizada.startsWith("pagamento da fatura")
                || normalizada.startsWith("pagamento ")
                || normalizada.startsWith("obrigado pelo pagamento")
                || normalizada.startsWith("total da fatura anterior")
                || normalizada.startsWith("saldo anterior")
                || normalizada.contains(" credito devolvido");
    }

    private String gerarFingerprintHistorico(FaturaLineItem item) {
        return gerarFingerprintHistorico(
                item.getDescricao(),
                item.getValor(),
                resolverDataReferenciaHistorico(item.getDataCompraOriginal(), item.getDataLancamento()),
                item.getParcelaAtual(),
                item.getTotalParcelas());
    }

    private String gerarFingerprintHistorico(ItemProcessarRequest item) {
        return gerarFingerprintHistorico(
                item.descricao(),
                item.valor(),
                resolverDataReferenciaHistorico(item.dataCompraOriginal(), item.dataLancamento()),
                item.parcelaAtual(),
                item.totalParcelas());
    }

    private String gerarFingerprintHistorico(
            String descricao,
            BigDecimal valor,
            LocalDate dataReferencia,
            Integer parcelaAtual,
            Integer totalParcelas) {
        BigDecimal valorNormalizado = Optional.ofNullable(valor)
                .orElse(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        String descricaoNormalizada = normalizarDescricaoParaFingerprint(descricao);
        String dataTexto = Optional.ofNullable(dataReferencia).map(LocalDate::toString).orElse("");
        String parcelaTexto = parcelaAtual != null && totalParcelas != null
                ? parcelaAtual + "/" + totalParcelas
                : "avista";
        return String.join("|", descricaoNormalizada, valorNormalizado.toPlainString(), dataTexto, parcelaTexto);
    }

    private String normalizarDescricaoParaFingerprint(String descricao) {
        InstallmentDetails detalhes = extrairDetalhesParcela(Optional.ofNullable(descricao).orElse(""));
        return normalizar(detalhes.descricaoLimpa());
    }

    private LocalDate resolverDataReferenciaHistorico(LocalDate dataCompraOriginal, LocalDate dataLancamento) {
        return Optional.ofNullable(dataCompraOriginal).orElse(dataLancamento);
    }

    private BigDecimal parseValor(String texto) {
        String normalizado = texto.replace("−", "-")
                .replace("R$", "")
                .replace(" ", "")
                .replace(".", "")
                .replace(",", ".");
        try {
            return new BigDecimal(normalizado).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new RegraDeNegocioException("Valor inválido encontrado na fatura: " + texto);
        }
    }

    private BigDecimal parseValorAbsoluto(String texto) {
        return parseValor(texto.replace("+", "").replace("-", "")).abs();
    }

    private String normalizar(String valor) {
        if (valor == null) {
            return "";
        }
        return Normalizer.normalize(valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private record FaturaParseResult(
            String referencia,
            String cartaoFinal,
            LocalDate vencimento,
            LocalDate periodoInicio,
            LocalDate periodoFim,
            BigDecimal totalFatura,
            List<FaturaLineItem> itens,
            List<FaturaIgnoredItem> itensIgnorados) {
    }

    private record DiaMes(int dia, int mes) {
    }


    private record FaturaIgnoredItem(
            String descricao,
            BigDecimal valor,
            InvoiceSection secaoOrigem,
            String motivo) {
    }

    private record SugestaoCategoria(
            String nome,
            String grupo,
            String tipoDespesa) {
    }

    private record ClassificacaoResult(
            Map<String, SugestaoCategoria> sugestoesPorItem,
            String provedor) {
    }

    private record InstallmentDetails(
            String descricaoLimpa,
            Integer parcelaAtual,
            Integer totalParcelas) {
    }

    private record HistoricoItemImportado(
            String fingerprint,
            String descricao,
            BigDecimal valor,
            LocalDate dataReferencia,
            Integer parcelaAtual,
            Integer totalParcelas) {
    }

    private record TransactionMatch(
            String data,
            String descricao,
            String valor,
            boolean creditoPorMarcacao,
            int linhasConsumidas) {
    }

    private enum InvoiceSection {
        NENHUMA,
        CREDITOS,
        DESPESAS,
        PARCELAMENTOS
    }

    private enum InstallmentKind {
        AVISTA,
        PARCELADA_EXTERNA,
        PARCELADA_BANCO
    }

    private static final class FaturaLineItem {
        private String id;
        private String descricao;
        private BigDecimal valor;
        private LocalDate dataLancamento;
        private LocalDate dataCompraOriginal;
        private InvoiceSection secaoOrigem;
        private InstallmentKind tipoParcelamento;
        private Integer parcelaAtual;
        private Integer totalParcelas;
        private String observacao;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getDescricao() {
            return descricao;
        }

        public void setDescricao(String descricao) {
            this.descricao = descricao;
        }

        public BigDecimal getValor() {
            return valor;
        }

        public void setValor(BigDecimal valor) {
            this.valor = valor;
        }

        public LocalDate getDataLancamento() {
            return dataLancamento;
        }

        public void setDataLancamento(LocalDate dataLancamento) {
            this.dataLancamento = dataLancamento;
        }

        public LocalDate getDataCompraOriginal() {
            return dataCompraOriginal;
        }

        public void setDataCompraOriginal(LocalDate dataCompraOriginal) {
            this.dataCompraOriginal = dataCompraOriginal;
        }

        public InvoiceSection getSecaoOrigem() {
            return secaoOrigem;
        }

        public void setSecaoOrigem(InvoiceSection secaoOrigem) {
            this.secaoOrigem = secaoOrigem;
        }

        public InstallmentKind getTipoParcelamento() {
            return tipoParcelamento;
        }

        public void setTipoParcelamento(InstallmentKind tipoParcelamento) {
            this.tipoParcelamento = tipoParcelamento;
        }

        public Integer getParcelaAtual() {
            return parcelaAtual;
        }

        public void setParcelaAtual(Integer parcelaAtual) {
            this.parcelaAtual = parcelaAtual;
        }

        public Integer getTotalParcelas() {
            return totalParcelas;
        }

        public void setTotalParcelas(Integer totalParcelas) {
            this.totalParcelas = totalParcelas;
        }

        public String getObservacao() {
            return observacao;
        }

        public void setObservacao(String observacao) {
            this.observacao = observacao;
        }
    }
}
