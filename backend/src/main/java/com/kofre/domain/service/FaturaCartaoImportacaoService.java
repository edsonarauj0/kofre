package com.kofre.domain.service;

import com.kofre.application.dto.FaturaImportacaoDtos.AnaliseFaturaResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.ItemIgnoradoResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.ItemPreviewResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.ItemProcessarRequest;
import com.kofre.application.dto.FaturaImportacaoDtos.ProcessarFaturaRequest;
import com.kofre.application.dto.FaturaImportacaoDtos.ProcessarFaturaResponse;
import com.kofre.application.dto.FaturaImportacaoDtos.ResumoAnaliseResponse;
import com.kofre.application.dto.TransacaoDtos.TransacaoRequest;
import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.TipoCategoria;
import com.kofre.domain.model.TipoDespesaCategoria;
import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.ContaRepository;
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
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter SHORT_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yy");
    private static final DateTimeFormatter HYPHEN_DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    // Data de vencimento: aceita DD/MM/YYYY (Santander) e DD-MM-YYYY com : opcional (PicPay, Nubank)
    private static final Pattern DUE_DATE_PATTERN = Pattern.compile(
            "(?:Vencimento|Venc\\.):?\\s*(\\d{2}[/\\-]\\d{2}[/\\-]\\d{4})");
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
    private static final Pattern TOTAL_BB = Pattern.compile("(?i)total\\s+(?:da\\s+)?nota\\s*(?:R\\$)?\\s*([0-9\\.,]+)");
    private static final Pattern TOTAL_VALOR_RS = Pattern.compile("(?i)(?:valor|total)\\s*R\\$\\s*([0-9]{1,3}(?:\\.\\d{3})*,\\d{2})");
    private static final Pattern PERIOD_PATTERN = Pattern.compile("Esta Fatura\\s*(\\d{2}/\\d{2}/\\d{2})\\s*a\\s*(\\d{2}/\\d{2}/\\d{2})");
    private static final Pattern CARD_FINAL_PATTERN = Pattern.compile("XXXX\\s+XXXX\\s+(\\d{4})");
    private static final Pattern TRANSACTION_LINE_PATTERN = Pattern.compile(
            "^(?:\\d+\\s+)?(?<data>\\d{2}/\\d{2})\\s+(?<descricao>.+?)(?:\\s+(?<parcela>\\d{2}/\\d{2}))?\\s+(?<valor>-?\\d{1,3}(?:\\.\\d{3})*,\\d{2})$");

    private static final String FONTE_GEMINI_VISION = "gemini_vision";
    private static final String FONTE_PARSER_REGEX = "parser_regex";

    private final ContaRepository contaRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;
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

        List<Categoria> categorias = categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(
                usuarioId,
                perfilFinanceiro.getId());
        ClassificacaoResult classificacao = classificarItens(parseResult.itens(), categorias);

        List<ItemPreviewResponse> itensPreview = parseResult.itens().stream()
                .map(item -> montarItemPreview(item, classificacao.sugestoesPorItem(), categorias))
                .sorted(Comparator.comparing(ItemPreviewResponse::dataLancamento).thenComparing(ItemPreviewResponse::descricao))
                .toList();

        BigDecimal valorSelecionado = itensPreview.stream()
                .filter(item -> Boolean.TRUE.equals(item.selecionado()))
                .map(ItemPreviewResponse::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal valorIgnorado = parseResult.itensIgnorados().stream()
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
                parseResult.referencia(),
                parseResult.cartaoFinal(),
                parseResult.vencimento(),
                parseResult.periodoInicio(),
                parseResult.periodoFim(),
                parseResult.totalFatura(),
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
                parseResult.itensIgnorados().stream()
                        .map(item -> new ItemIgnoradoResponse(item.descricao(), item.valor(), item.secaoOrigem().name(), item.motivo()))
                        .toList());
    }

    @Transactional
    public ProcessarFaturaResponse processar(UUID usuarioId, String perfilId, ProcessarFaturaRequest request) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Conta conta = buscarConta(usuarioId, perfilFinanceiro.getId(), request.contaId());
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RegraDeNegocioException("Usuário não encontrado"));

        List<ItemProcessarRequest> selecionados = request.itens().stream()
                .filter(item -> Boolean.TRUE.equals(item.selecionado()))
                .toList();

        if (selecionados.isEmpty()) {
            throw new RegraDeNegocioException("Selecione ao menos um lançamento para processar");
        }

        List<Categoria> categorias = new ArrayList<>(categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(
                usuarioId,
                perfilFinanceiro.getId()));
        List<String> transacoesCriadasIds = new ArrayList<>();
        List<String> categoriasCriadasNomes = new ArrayList<>();
        BigDecimal valorTotal = BigDecimal.ZERO;

        for (ItemProcessarRequest item : selecionados) {
            boolean categoriaJaExistiaPorNome = item.categoriaId() != null && !item.categoriaId().isBlank()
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

            Transacao transacao = transacaoService.criar(usuarioId, perfilId, new TransacaoRequest(
                    montarDescricao(item),
                    TipoTransacao.DESPESA,
                    item.valor().setScale(2, RoundingMode.HALF_UP),
                    item.dataLancamento(),
                    montarObservacao(item, request.referencia(), request.cartaoFinal()),
                    "CREDITO",
                    conta.getId().toString(),
                    categoria.getId().toString(),
                    null,
                    null));

            transacoesCriadasIds.add(transacao.getId().toString());
            valorTotal = valorTotal.add(item.valor());
        }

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

    private Conta buscarConta(UUID usuarioId, UUID perfilFinanceiroId, String contaId) {
        return contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        UUID.fromString(contaId),
                        usuarioId,
                        perfilFinanceiroId)
                .orElseThrow(() -> new RegraDeNegocioException("Conta ou cartão não encontrado"));
    }

    /** Exposto para diagnóstico via endpoint de debug. */
    public String extrairTextoPdfPublico(MultipartFile arquivo) {
        return extrairTextoPdfDeBytes(obterBytesArquivo(arquivo), arquivo.getOriginalFilename());
    }

    private byte[] obterBytesArquivo(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException ex) {
            throw new RegraDeNegocioException("Não foi possível ler o PDF da fatura");
        }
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
                vencimento = LocalDate.parse(vision.vencimento(), DATE_FORMAT);
            } catch (DateTimeParseException e) {
                try {
                    vencimento = LocalDate.parse(vision.vencimento(), HYPHEN_DATE_FORMAT);
                } catch (DateTimeParseException ignored) {
                    // será tratado abaixo
                }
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

            if (secao == InvoiceSection.CREDITOS || itemVision.valor() < 0) {
                ignorados.add(new FaturaIgnoredItem(
                        itemVision.descricao().trim(),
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
            item.setDescricao(itemVision.descricao().trim().replaceAll("\\s{2,}", " "));
            item.setValor(valor);
            item.setDataCompraOriginal(dataCompra);
            item.setDataLancamento(dataLancamento);
            item.setSecaoOrigem(secao == InvoiceSection.NENHUMA ? InvoiceSection.DESPESAS : secao);
            item.setParcelaAtual(itemVision.parcelaAtual());
            item.setTotalParcelas(itemVision.totalParcelas());
            item.setTipoParcelamento(
                    secao == InvoiceSection.PARCELAMENTOS
                            ? InstallmentKind.PARCELADA_EXTERNA
                            : itemVision.parcelaAtual() != null && itemVision.totalParcelas() != null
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

        return new FaturaParseResult(
                referencia.toString(),
                null,
                vencimento,
                null,
                null,
                totalFinal,
                itens,
                ignorados);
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

            Matcher matcher = TRANSACTION_LINE_PATTERN.matcher(linha);
            if (!matcher.matches()) {
                continue;
            }

            String descricao = matcher.group("descricao").trim().replaceAll("\\s{2,}", " ");
            String parcela = matcher.group("parcela");
            BigDecimal valor = parseValor(matcher.group("valor"));

            Integer parcelaAtual = null;
            Integer totalParcelas = null;
            if (parcela != null && !parcela.isBlank()) {
                String[] partes = parcela.split("/");
                parcelaAtual = Integer.parseInt(partes[0]);
                totalParcelas = Integer.parseInt(partes[1]);
            }

            LocalDate dataCompra = inferirData(matcher.group("data"), periodoInicio, periodoFim, secaoAtual);
            LocalDate dataLancamento = secaoAtual == InvoiceSection.PARCELAMENTOS
                    ? Optional.ofNullable(periodoFim).orElse(vencimento)
                    : dataCompra;

            if (secaoAtual == InvoiceSection.CREDITOS || valor.signum() < 0) {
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

        return new FaturaParseResult(
                referencia.toString(),
                cartaoFinal,
                vencimento,
                periodoInicio,
                periodoFim,
                totalFaturaFinal,
                itens,
                ignorados);
    }

    private int encontrarInicioDetalhamento(List<String> linhas) {
        for (int indice = 0; indice < linhas.size(); indice++) {
            if (linhas.get(indice).startsWith("Detalhamento da Fatura")) {
                return indice;
            }
        }
        return 0;
    }

    private boolean deveIgnorarLinha(String linha) {
        return linha.isBlank()
                || linha.matches("^\\d+/\\d+$")
                || linha.startsWith("Compra Data")
                || linha.startsWith("VALOR TOTAL")
                || linha.startsWith("Detalhamento da Fatura")
                || linha.startsWith("EDSON ")
                || linha.startsWith("@ ")
                || linha.contains("XXXX XXXX")
                || linha.startsWith("Seu cartão Elite")
                || linha.startsWith("O VALOR DA SUA ANUIDADE")
                || linha.startsWith("CONHECA AS CONDICOES")
                || linha.startsWith("WWW.SANTANDER")
                || linha.startsWith("DECLARAÇÃO ANUAL");
    }

    private LocalDate inferirData(
            String diaMes,
            LocalDate periodoInicio,
            LocalDate periodoFim,
            InvoiceSection secaoAtual) {

        String[] partes = diaMes.split("/");
        int dia = Integer.parseInt(partes[0]);
        int mes = Integer.parseInt(partes[1]);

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
                .map(data -> {
                    // Suporta DD/MM/YYYY (Santander) e DD-MM-YYYY (PicPay, Nubank)
                    try {
                        return LocalDate.parse(data, DATE_FORMAT);
                    } catch (DateTimeParseException e) {
                        return LocalDate.parse(data, HYPHEN_DATE_FORMAT);
                    }
                })
                .orElseThrow(() -> new RegraDeNegocioException("Não foi possível identificar " + campo));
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
        if (item.categoriaId() != null && !item.categoriaId().isBlank()) {
            UUID categoriaId = UUID.fromString(item.categoriaId());
            return categorias.stream()
                    .filter(categoria -> categoria.getId().equals(categoriaId))
                    .findFirst()
                    .orElseGet(() -> categoriaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                                    categoriaId,
                                    usuario.getId(),
                                    perfilFinanceiro.getId())
                            .orElseThrow(() -> new RegraDeNegocioException("Categoria selecionada não encontrada")));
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

    private String montarObservacao(ItemProcessarRequest item, String referencia, String cartaoFinal) {
        List<String> partes = new ArrayList<>();
        partes.add("Importado da fatura " + referencia);
        if (cartaoFinal != null && !cartaoFinal.isBlank()) {
            partes.add("Cartão final " + cartaoFinal);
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

    private BigDecimal parseValor(String texto) {
        String normalizado = texto.replace("R$", "").replace(" ", "").replace(".", "").replace(",", ".");
        try {
            return new BigDecimal(normalizado).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new RegraDeNegocioException("Valor inválido encontrado na fatura: " + texto);
        }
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
