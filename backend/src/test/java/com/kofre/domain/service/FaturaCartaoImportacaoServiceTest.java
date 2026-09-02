package com.kofre.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kofre.application.dto.FaturaImportacaoDtos.ItemProcessarRequest;
import com.kofre.application.dto.FaturaImportacaoDtos.ProcessarFaturaRequest;
import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.ImportacaoFaturaCartao;
import com.kofre.domain.model.ImportacaoFaturaCartaoItem;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.TipoCategoria;
import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.ImportacaoFaturaCartaoItemRepository;
import com.kofre.domain.repository.ImportacaoFaturaCartaoRepository;
import com.kofre.domain.repository.TransacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.infrastructure.ai.GeminiVisionFaturaClient.FaturaVisionResult;
import com.kofre.infrastructure.ai.GeminiVisionFaturaClient.ItemVision;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FaturaCartaoImportacaoServiceTest {

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ImportacaoFaturaCartaoRepository importacaoFaturaCartaoRepository;

    @Mock
    private ImportacaoFaturaCartaoItemRepository importacaoFaturaCartaoItemRepository;

    @Mock
    private TransacaoRepository transacaoRepository;

    @Mock
    private TransacaoService transacaoService;

    @Mock
    private PerfilFinanceiroService perfilFinanceiroService;

    private FaturaCartaoImportacaoService criarService() {
        return new FaturaCartaoImportacaoService(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    private FaturaCartaoImportacaoService criarServiceComMocks() {
        return new FaturaCartaoImportacaoService(
                contaRepository,
                usuarioRepository,
                categoriaRepository,
                importacaoFaturaCartaoRepository,
                importacaoFaturaCartaoItemRepository,
                transacaoRepository,
                transacaoService,
                null,
                null,
                perfilFinanceiroService);
    }

    @Test
    void processarDeveCriarNovaCategoriaDespesaMesmoQuandoJaExisteCategoriaComMesmoNomeEmOutroTipo() {
        FaturaCartaoImportacaoService service = criarServiceComMocks();
        UUID usuarioId = UUID.randomUUID();
        UUID perfilFinanceiroId = UUID.randomUUID();
        UUID contaId = UUID.randomUUID();

        Usuario usuario = new Usuario();
        usuario.setId(usuarioId);

        PerfilFinanceiro perfilFinanceiro = new PerfilFinanceiro();
        perfilFinanceiro.setId(perfilFinanceiroId);
        perfilFinanceiro.setNome("Principal");

        Conta conta = new Conta();
        conta.setId(contaId);
        conta.setNome("Cartao");

        Categoria categoriaReceita = new Categoria();
        categoriaReceita.setId(UUID.randomUUID());
        categoriaReceita.setNome("Vestiario");
        categoriaReceita.setTipo(TipoCategoria.RECEITA);

        when(perfilFinanceiroService.resolver(usuarioId, "perfil")).thenReturn(perfilFinanceiro);
        when(contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                contaId,
                usuarioId,
                perfilFinanceiroId)).thenReturn(Optional.of(conta));
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(
                usuarioId,
                perfilFinanceiroId)).thenReturn(List.of(categoriaReceita));
        AtomicReference<UUID> categoriaCriadaId = new AtomicReference<>();
        when(categoriaRepository.save(any(Categoria.class))).thenAnswer(invocation -> {
            Categoria categoria = invocation.getArgument(0);
            UUID novoId = UUID.randomUUID();
            categoriaCriadaId.set(novoId);
            categoria.setId(novoId);
            return categoria;
        });
        when(transacaoService.criar(eq(usuarioId), eq("perfil"), any())).thenAnswer(invocation -> {
            Transacao transacao = new Transacao();
            transacao.setId(UUID.randomUUID());
            transacao.setTipo(TipoTransacao.DESPESA);
            transacao.setValor(invocation.getArgument(2, com.kofre.application.dto.TransacaoDtos.TransacaoRequest.class).valor());
            return transacao;
        });
        when(importacaoFaturaCartaoRepository.save(any(ImportacaoFaturaCartao.class))).thenAnswer(invocation -> {
            ImportacaoFaturaCartao importacao = invocation.getArgument(0);
            importacao.setId(UUID.randomUUID());
            return importacao;
        });
        when(importacaoFaturaCartaoItemRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ProcessarFaturaRequest request = new ProcessarFaturaRequest(
                contaId.toString(),
                "06/2026",
                "fatura.pdf",
                "1234",
                LocalDate.of(2026, 6, 17),
                new BigDecimal("51.39"),
                List.of(new ItemProcessarRequest(
                        "item-1",
                        "LOJAS RENASCER",
                        new BigDecimal("51.39"),
                        LocalDate.of(2026, 6, 6),
                        LocalDate.of(2026, 6, 5),
                        null,
                        "Vestiario",
                        true,
                        "Vestiario",
                        "VARIAVEL",
                        "DESPESAS",
                        "AVISTA",
                        null,
                        null,
                        null,
                        true,
                        null)));

        var resposta = service.processar(usuarioId, "perfil", request);

        assertThat(resposta.categoriasCriadas()).isEqualTo(1);
        assertThat(resposta.categoriasCriadasNomes()).containsExactly("Vestiario");
        verify(categoriaRepository).save(argThat(categoria ->
                categoria.getTipo() == TipoCategoria.DESPESA
                        && "Vestiario".equals(categoria.getNome())));
        verify(transacaoService).criar(eq(usuarioId), eq("perfil"), argThat(transacaoRequest ->
                transacaoRequest.tipo() == TipoTransacao.DESPESA
                        && categoriaCriadaId.get() != null
                        && categoriaCriadaId.get().toString().equals(transacaoRequest.categoriaId())));
    }

    @Test
    void parsearFaturaDeveReconhecerParcelaExtensaEManterPagamentoComoIgnorado() throws Exception {
        FaturaCartaoImportacaoService service = criarService();

        String texto = """
                Edson Alves Do Carmo Araujo
                Vencimento: 17/06/2026
                Detalhes de consumo
                Movimentações na fatura
                Data Movimentações Valor em R$
                17/05 Pagamento da fatura de maio/2026 R$ 521,36
                Cartão Visa [************6758]
                Data Movimentações Valor em R$
                09/01 MERCADOLIVRE*MERCADOLI Parcela 6 de 12 R$ 5,72
                12/05 MP*MELIMAIS R$ 9,90
                Total R$ 579,32
                """;

        Method parsearFatura = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "parsearFatura",
                String.class,
                String.class);
        parsearFatura.setAccessible(true);
        Object resultado = parsearFatura.invoke(service, texto, "mercado-pago.pdf");

        Method itensMethod = resultado.getClass().getDeclaredMethod("itens");
        itensMethod.setAccessible(true);
        List<?> itens = (List<?>) itensMethod.invoke(resultado);

        Method ignoradosMethod = resultado.getClass().getDeclaredMethod("itensIgnorados");
        ignoradosMethod.setAccessible(true);
        List<?> ignorados = (List<?>) ignoradosMethod.invoke(resultado);

        assertThat(itens).hasSize(2);
        assertThat(ignorados).hasSize(1);

        Object itemParcelado = itens.get(0);
        Method getDescricao = itemParcelado.getClass().getDeclaredMethod("getDescricao");
        Method getParcelaAtual = itemParcelado.getClass().getDeclaredMethod("getParcelaAtual");
        Method getTotalParcelas = itemParcelado.getClass().getDeclaredMethod("getTotalParcelas");
        Method getTipoParcelamento = itemParcelado.getClass().getDeclaredMethod("getTipoParcelamento");
        Method getValor = itemParcelado.getClass().getDeclaredMethod("getValor");
        Method getDataLancamento = itemParcelado.getClass().getDeclaredMethod("getDataLancamento");
        getDescricao.setAccessible(true);
        getParcelaAtual.setAccessible(true);
        getTotalParcelas.setAccessible(true);
        getTipoParcelamento.setAccessible(true);
        getValor.setAccessible(true);
        getDataLancamento.setAccessible(true);

        assertThat(getDescricao.invoke(itemParcelado)).isEqualTo("MERCADOLIVRE*MERCADOLI");
        assertThat(getParcelaAtual.invoke(itemParcelado)).isEqualTo(6);
        assertThat(getTotalParcelas.invoke(itemParcelado)).isEqualTo(12);
        assertThat(String.valueOf(getTipoParcelamento.invoke(itemParcelado))).isEqualTo("PARCELADA_EXTERNA");
        assertThat(getValor.invoke(itemParcelado)).isEqualTo(new BigDecimal("5.72"));
        assertThat(getDataLancamento.invoke(itemParcelado)).isEqualTo(LocalDate.of(2026, 1, 9));

        Object itemIgnorado = ignorados.get(0);
        Method descricaoIgnorada = itemIgnorado.getClass().getDeclaredMethod("descricao");
        descricaoIgnorada.setAccessible(true);
        assertThat(descricaoIgnorada.invoke(itemIgnorado)).isEqualTo("Pagamento da fatura de maio/2026");
    }

    @Test
    void parsearFaturaBradescoDeveCombinarLinhasQuebradasEIgnorarCreditosComSinalNoFim() throws Exception {
        FaturaCartaoImportacaoService service = criarService();

        String texto = """
                Fatura Mensal
                Total de fatura
                R$ 7.834,74
                Vencimento
                18/06/2026
                Resumo da fatura
                Saldo anterior......................... R$ 5.544,44
                (-) Créditos/Pagamentos..... R$ 6.826,41
                (+)Compras/Débitos............ R$ 9.116,71
                (=)Total.................................... R$ 7.834,74
                Lançamentos
                Data Histórico de Lançamentos Cidade US$ Cotação
                do Dólar R$
                17/05 PAGTO ANTECIPADO PIX 4.294,98 -
                30/06 MERCADOPAGO*QCONCURS12/1
                2
                OSASCO 23,90
                22/05 DEUSCOM-LPP.C+ EUR 5,06 BOULOGNE-
                BILL
                6,13 5,2800 32,37
                05/06 REVERSAO DE COMPRA A VIST A 113,08 -
                Total da fatura em real 7.834,74
                """;

        Method parsearFatura = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "parsearFatura",
                String.class,
                String.class);
        parsearFatura.setAccessible(true);
        Object resultado = parsearFatura.invoke(service, texto, "bradesco.pdf");

        Method itensMethod = resultado.getClass().getDeclaredMethod("itens");
        itensMethod.setAccessible(true);
        List<?> itens = (List<?>) itensMethod.invoke(resultado);

        Method ignoradosMethod = resultado.getClass().getDeclaredMethod("itensIgnorados");
        ignoradosMethod.setAccessible(true);
        List<?> ignorados = (List<?>) ignoradosMethod.invoke(resultado);

        Method totalFaturaMethod = resultado.getClass().getDeclaredMethod("totalFatura");
        totalFaturaMethod.setAccessible(true);

        assertThat(itens).hasSize(2);
        assertThat(ignorados).hasSize(2);
        assertThat(totalFaturaMethod.invoke(resultado)).isEqualTo(new BigDecimal("7834.74"));

        BigDecimal somaItens = itens.stream()
                .map(item -> {
                    try {
                        Method getValor = item.getClass().getDeclaredMethod("getValor");
                        getValor.setAccessible(true);
                        return (BigDecimal) getValor.invoke(item);
                    } catch (ReflectiveOperationException ex) {
                        throw new RuntimeException(ex);
                    }
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(somaItens).isEqualTo(new BigDecimal("56.27"));

        BigDecimal somaIgnorados = ignorados.stream()
                .map(item -> {
                    try {
                        Method valorIgnorado = item.getClass().getDeclaredMethod("valor");
                        valorIgnorado.setAccessible(true);
                        return (BigDecimal) valorIgnorado.invoke(item);
                    } catch (ReflectiveOperationException ex) {
                        throw new RuntimeException(ex);
                    }
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(somaIgnorados).isEqualTo(new BigDecimal("4408.06"));
    }

    @Test
    void parsearFaturaBradescoDeveReconhecerParcelasNoMeioDaDescricaoENaLinhaSeguinte() throws Exception {
        FaturaCartaoImportacaoService service = criarService();

        String texto = """
                Fatura Mensal
                Total de fatura
                R$ 300,00
                Vencimento
                18/06/2026
                Lançamentos
                10/01 PICPAY*EDSON ALVES D05/12 Sao Paulo 40,17
                17/05 YOUSE Emissao Brasilia 48,20
                01/06 ANUIDADE DIFERENCIADA 61,00
                12/12
                Total da fatura em real 300,00
                """;

        Method parsearFatura = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "parsearFatura",
                String.class,
                String.class);
        parsearFatura.setAccessible(true);
        Object resultado = parsearFatura.invoke(service, texto, "bradesco-parcelas.pdf");

        Method itensMethod = resultado.getClass().getDeclaredMethod("itens");
        itensMethod.setAccessible(true);
        List<?> itens = (List<?>) itensMethod.invoke(resultado);

        assertThat(itens).hasSize(3);

        Object itemPicPay = itens.get(0);
        Method getDescricao = itemPicPay.getClass().getDeclaredMethod("getDescricao");
        Method getParcelaAtual = itemPicPay.getClass().getDeclaredMethod("getParcelaAtual");
        Method getTotalParcelas = itemPicPay.getClass().getDeclaredMethod("getTotalParcelas");
        Method getTipoParcelamento = itemPicPay.getClass().getDeclaredMethod("getTipoParcelamento");
        getDescricao.setAccessible(true);
        getParcelaAtual.setAccessible(true);
        getTotalParcelas.setAccessible(true);
        getTipoParcelamento.setAccessible(true);

        assertThat(getDescricao.invoke(itemPicPay)).isEqualTo("PICPAY*EDSON ALVES D Sao Paulo");
        assertThat(getParcelaAtual.invoke(itemPicPay)).isEqualTo(5);
        assertThat(getTotalParcelas.invoke(itemPicPay)).isEqualTo(12);
        assertThat(String.valueOf(getTipoParcelamento.invoke(itemPicPay))).isEqualTo("PARCELADA_EXTERNA");

        Object itemYouse = itens.get(1);
        assertThat(getParcelaAtual.invoke(itemYouse)).isNull();
        assertThat(getTotalParcelas.invoke(itemYouse)).isNull();
        assertThat(String.valueOf(getTipoParcelamento.invoke(itemYouse))).isEqualTo("AVISTA");

        Object itemAnuidade = itens.get(2);
        assertThat(getDescricao.invoke(itemAnuidade)).isEqualTo("ANUIDADE DIFERENCIADA");
        assertThat(getParcelaAtual.invoke(itemAnuidade)).isEqualTo(12);
        assertThat(getTotalParcelas.invoke(itemAnuidade)).isEqualTo(12);
        assertThat(String.valueOf(getTipoParcelamento.invoke(itemAnuidade))).isEqualTo("PARCELADA_EXTERNA");
    }

    @Test
    void removerItensJaImportadosNaoDeveBloquearParcelaJaImportadaQuandoElaPrecisaSerAtualizada() throws Exception {
        FaturaCartaoImportacaoService service = criarService();

        String texto = """
                Fatura Mensal
                Total de fatura
                R$ 300,00
                Vencimento
                18/06/2026
                Lançamentos
                10/01 PICPAY*EDSON ALVES D06/12 Sao Paulo 40,17
                17/05 YOUSE Emissao Brasilia 48,20
                Total da fatura em real 300,00
                """;

        Method parsearFatura = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "parsearFatura",
                String.class,
                String.class);
        parsearFatura.setAccessible(true);
        Object resultado = parsearFatura.invoke(service, texto, "bradesco-duplicado.pdf");

        Method itensMethod = resultado.getClass().getDeclaredMethod("itens");
        itensMethod.setAccessible(true);
        List<?> itens = (List<?>) itensMethod.invoke(resultado);

        Object itemDuplicado = itens.get(0);
        Method gerarFingerprintHistorico = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "gerarFingerprintHistorico",
                itemDuplicado.getClass());
        gerarFingerprintHistorico.setAccessible(true);
        String fingerprint = (String) gerarFingerprintHistorico.invoke(service, itemDuplicado);

        ImportacaoFaturaCartao importacao = new ImportacaoFaturaCartao();
        importacao.setReferencia("2026-05");
        ImportacaoFaturaCartaoItem itemHistorico = new ImportacaoFaturaCartaoItem();
        itemHistorico.setFingerprint(fingerprint);
        itemHistorico.setImportacao(importacao);

        Map<String, List<ImportacaoFaturaCartaoItem>> historico = new LinkedHashMap<>();
        historico.put(fingerprint, new ArrayList<>(List.of(itemHistorico)));

        Method removerItensJaImportados = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "removerItensJaImportados",
                resultado.getClass(),
                Map.class,
                Map.class);
        removerItensJaImportados.setAccessible(true);
        Object resultadoFiltrado = removerItensJaImportados.invoke(service, resultado, historico, Map.of());

        List<?> itensDisponiveis = (List<?>) itensMethod.invoke(resultadoFiltrado);
        Method ignoradosMethod = resultadoFiltrado.getClass().getDeclaredMethod("itensIgnorados");
        ignoradosMethod.setAccessible(true);
        List<?> ignorados = (List<?>) ignoradosMethod.invoke(resultadoFiltrado);

        assertThat(itensDisponiveis).hasSize(2);
        assertThat(ignorados).isEmpty();

        Method getDescricao = itensDisponiveis.get(0).getClass().getDeclaredMethod("getDescricao");
        getDescricao.setAccessible(true);
        assertThat(getDescricao.invoke(itensDisponiveis.get(0))).isEqualTo("PICPAY*EDSON ALVES D Sao Paulo");
    }

    @Test
    void processarDeveSubstituirParcelasProjetadasJaImportadasAoReprocessarFaturaDoMes() {
        FaturaCartaoImportacaoService service = criarServiceComMocks();
        UUID usuarioId = UUID.randomUUID();
        UUID perfilFinanceiroId = UUID.randomUUID();
        UUID contaId = UUID.randomUUID();
        UUID categoriaId = UUID.randomUUID();

        Usuario usuario = new Usuario();
        usuario.setId(usuarioId);

        PerfilFinanceiro perfilFinanceiro = new PerfilFinanceiro();
        perfilFinanceiro.setId(perfilFinanceiroId);
        perfilFinanceiro.setNome("Principal");

        Conta conta = new Conta();
        conta.setId(contaId);
        conta.setNome("Santander");

        Categoria categoria = new Categoria();
        categoria.setId(categoriaId);
        categoria.setNome("Compras");
        categoria.setTipo(TipoCategoria.DESPESA);

        Transacao parcelaSeis = new Transacao();
        parcelaSeis.setId(UUID.randomUUID());
        parcelaSeis.setConta(conta);
        parcelaSeis.setDescricao("PICPAY*EDSON ALVES D 06/12");
        parcelaSeis.setValor(new BigDecimal("40.17"));
        parcelaSeis.setDataLancamento(LocalDate.of(2026, 7, 10));
        parcelaSeis.setObservacao("Importado da fatura 06/2026 | Parcela 6/12 | Compra original em 10/01/2026");
        parcelaSeis.setParcelada(true);
        parcelaSeis.setParcelaNumero(6);
        parcelaSeis.setParcelaTotal(12);

        Transacao parcelaSete = new Transacao();
        parcelaSete.setId(UUID.randomUUID());
        parcelaSete.setConta(conta);
        parcelaSete.setDescricao("PICPAY*EDSON ALVES D 07/12");
        parcelaSete.setValor(new BigDecimal("40.17"));
        parcelaSete.setDataLancamento(LocalDate.of(2026, 8, 10));
        parcelaSete.setObservacao("Importado da fatura 06/2026 | Parcela 7/12 | Compra original em 10/01/2026");
        parcelaSete.setParcelada(true);
        parcelaSete.setParcelaNumero(7);
        parcelaSete.setParcelaTotal(12);

        when(perfilFinanceiroService.resolver(usuarioId, "perfil")).thenReturn(perfilFinanceiro);
        when(contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                contaId,
                usuarioId,
                perfilFinanceiroId)).thenReturn(Optional.of(conta));
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(transacaoRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(usuarioId, perfilFinanceiroId))
                .thenReturn(List.of(parcelaSeis, parcelaSete));
        when(categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(
                usuarioId,
                perfilFinanceiroId)).thenReturn(List.of(categoria));
        when(importacaoFaturaCartaoRepository.findByUsuarioIdAndPerfilFinanceiroIdAndContaIdAndReferenciaAndExcluidoFalse(
                usuarioId,
                perfilFinanceiroId,
                contaId,
                "07/2026")).thenReturn(List.of());
        when(importacaoFaturaCartaoRepository.save(any(ImportacaoFaturaCartao.class))).thenAnswer(invocation -> {
            ImportacaoFaturaCartao importacao = invocation.getArgument(0);
            importacao.setId(UUID.randomUUID());
            return importacao;
        });
        when(importacaoFaturaCartaoItemRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(transacaoService.criarParcelamentoImportado(
                eq(usuarioId),
                eq("perfil"),
                eq(contaId.toString()),
                eq(categoriaId.toString()),
                eq("PICPAY*EDSON ALVES D"),
                eq(new BigDecimal("40.17")),
                eq(LocalDate.of(2026, 7, 10)),
                eq(LocalDate.of(2026, 7, 20)),
                any(),
                eq("CREDITO"),
                eq(6),
                eq(12),
                eq(null)))
                .thenReturn(List.of(parcelaSeis, parcelaSete));

        ProcessarFaturaRequest request = new ProcessarFaturaRequest(
                contaId.toString(),
                "07/2026",
                "santander-julho.pdf",
                "1234",
                LocalDate.of(2026, 7, 20),
                new BigDecimal("40.17"),
                List.of(new ItemProcessarRequest(
                        "item-1",
                        "PICPAY*EDSON ALVES D",
                        new BigDecimal("40.17"),
                        LocalDate.of(2026, 7, 10),
                        LocalDate.of(2026, 1, 10),
                        categoriaId.toString(),
                        "Compras",
                        false,
                        "Compras",
                        "VARIAVEL",
                        "DESPESAS",
                        "PARCELADA_EXTERNA",
                        6,
                        12,
                        null,
                        true,
                        null)));

        service.processar(usuarioId, "perfil", request);

        verify(transacaoService).excluir(usuarioId, "perfil", parcelaSeis.getId());
        verify(transacaoService).excluir(usuarioId, "perfil", parcelaSete.getId());
        verify(transacaoService).criarParcelamentoImportado(
                eq(usuarioId),
                eq("perfil"),
                eq(contaId.toString()),
                eq(categoriaId.toString()),
                eq("PICPAY*EDSON ALVES D"),
                eq(new BigDecimal("40.17")),
                eq(LocalDate.of(2026, 7, 10)),
                eq(LocalDate.of(2026, 7, 20)),
                any(),
                eq("CREDITO"),
                eq(6),
                eq(12),
                eq(null));
    }

    @Test
    void parsearFaturaNubankDeveReconhecerDatasTextuaisDoVencimentoPeriodoECompras() throws Exception {
        FaturaCartaoImportacaoService service = criarService();

        String texto = """
                Olá, Edson Alves.
                Esta é a sua fatura de
                junho, no valor de
                R$ 319,27
                Data de vencimento: 23 JUN 2026
                Período vigente: 16 MAI a 16 JUN
                Limite total do cartão de crédito: R$ 3.200,01
                EDSON ALVES DO CARMO ARAÚJO
                FATURA 23 JUN 2026 EMISSÃO E ENVIO 16 JUN 2026
                TRANSAÇÕES DE 16 MAI A 16 JUN
                Edson A C Araujo R$ 248,00
                16 MAI •••• 4642 Picpay*Edson Alves D - Parcela 6/12 R$ 248,00
                Pagamentos e Financiamentos -R$ 253,60
                25 MAI Pagamento em 25 MAI −R$ 109,31
                16 MAI Drogaria Sao Paulo - Parcela 2/3
                Total a pagar: R$ 92,46 (valor da transação de R$ 86,10 + R$ 0,62 de IOF +
                R$ 5,74 de juros) divididos em 3 parcelas de R$ 30,82.
                16 MAI Parcelamento de Compra "Itabaiana2" - Parcela 5/6
                Total a pagar: R$ 242,71 (valor da transação de R$ 200,00 + R$ 2,01 de IOF +
                R$ 40,70 de juros) divididos em 6 parcelas de R$ 40,45.
                25 MAI Crédito de parcelamento −R$ 215,57
                """;

        Method parsearFatura = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "parsearFatura",
                String.class,
                String.class);
        parsearFatura.setAccessible(true);
        Object resultado = parsearFatura.invoke(service, texto, "nubank.pdf");

        Method vencimentoMethod = resultado.getClass().getDeclaredMethod("vencimento");
        Method periodoInicioMethod = resultado.getClass().getDeclaredMethod("periodoInicio");
        Method periodoFimMethod = resultado.getClass().getDeclaredMethod("periodoFim");
        Method totalFaturaMethod = resultado.getClass().getDeclaredMethod("totalFatura");
        Method itensMethod = resultado.getClass().getDeclaredMethod("itens");
        Method ignoradosMethod = resultado.getClass().getDeclaredMethod("itensIgnorados");
        vencimentoMethod.setAccessible(true);
        periodoInicioMethod.setAccessible(true);
        periodoFimMethod.setAccessible(true);
        totalFaturaMethod.setAccessible(true);
        itensMethod.setAccessible(true);
        ignoradosMethod.setAccessible(true);

        List<?> itens = (List<?>) itensMethod.invoke(resultado);
        List<?> ignorados = (List<?>) ignoradosMethod.invoke(resultado);

        assertThat(vencimentoMethod.invoke(resultado)).isEqualTo(LocalDate.of(2026, 6, 23));
        assertThat(periodoInicioMethod.invoke(resultado)).isEqualTo(LocalDate.of(2026, 5, 16));
        assertThat(periodoFimMethod.invoke(resultado)).isEqualTo(LocalDate.of(2026, 6, 16));
        assertThat(totalFaturaMethod.invoke(resultado)).isEqualTo(new BigDecimal("319.27"));
        assertThat(itens).hasSize(3);
        assertThat(ignorados).hasSize(2);

        Method getDescricao = itens.get(0).getClass().getDeclaredMethod("getDescricao");
        Method getParcelaAtual = itens.get(0).getClass().getDeclaredMethod("getParcelaAtual");
        Method getTotalParcelas = itens.get(0).getClass().getDeclaredMethod("getTotalParcelas");
        Method getDataLancamento = itens.get(0).getClass().getDeclaredMethod("getDataLancamento");
        Method getValor = itens.get(0).getClass().getDeclaredMethod("getValor");
        getDescricao.setAccessible(true);
        getParcelaAtual.setAccessible(true);
        getTotalParcelas.setAccessible(true);
        getDataLancamento.setAccessible(true);
        getValor.setAccessible(true);

        assertThat(getDescricao.invoke(itens.get(0))).isEqualTo("Picpay*Edson Alves D - Parcela");
        assertThat(getParcelaAtual.invoke(itens.get(0))).isEqualTo(6);
        assertThat(getTotalParcelas.invoke(itens.get(0))).isEqualTo(12);
        assertThat(getDataLancamento.invoke(itens.get(0))).isEqualTo(LocalDate.of(2026, 5, 16));
        assertThat(getValor.invoke(itens.get(0))).isEqualTo(new BigDecimal("248.00"));

        assertThat(getDescricao.invoke(itens.get(1))).isEqualTo("Drogaria Sao Paulo - Parcela");
        assertThat(getParcelaAtual.invoke(itens.get(1))).isEqualTo(2);
        assertThat(getTotalParcelas.invoke(itens.get(1))).isEqualTo(3);
        assertThat(getValor.invoke(itens.get(1))).isEqualTo(new BigDecimal("30.82"));

        assertThat(getDescricao.invoke(itens.get(2))).isEqualTo("Parcelamento de Compra \"Itabaiana2\" - Parcela");
        assertThat(getParcelaAtual.invoke(itens.get(2))).isEqualTo(5);
        assertThat(getTotalParcelas.invoke(itens.get(2))).isEqualTo(6);
        assertThat(getValor.invoke(itens.get(2))).isEqualTo(new BigDecimal("40.45"));
    }

    @Test
    void parsearFaturaItauDeveIgnorarSecaoDeProximasFaturas() throws Exception {
        FaturaCartaoImportacaoService service = criarService();

        String texto = """
                Resumo da fatura em R$
                Total desta Fatura R$ 854,78
                Vencimento: 17/06/2026
                Lançamentos: compras e saques
                DATA ESTABELECIMENTO VALOR EM R$
                14/04 IPHONE PRA SEM 14/21 240,56
                10/01 Shopee*SHOPEE* 05/12 6,05
                10/06 MULTA 13,23
                Lançamentos: produtos e serviços
                DATA PRODUTOS/SERVIÇOS VALOR EM R$
                25/05 PARCELA DE REF 01/04 195,83
                25/05 CREDITO POR PARCELAMENT -604,60
                01/06 IOF 2,95
                Compras parceladas - próximas faturas
                DATA ESTABELECIMENTO VALOR EM R$
                14/04 IPHONE PRA SEM 15/21 240,56
                10/01 Shopee*SHOPEE* 06/12 6,05
                25/05 PARCELA DE REF 02/04 195,83
                Próxima fatura 810,20
                """;

        Method parsearFatura = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "parsearFatura",
                String.class,
                String.class);
        parsearFatura.setAccessible(true);
        Object resultado = parsearFatura.invoke(service, texto, "itau.pdf");

        Method itensMethod = resultado.getClass().getDeclaredMethod("itens");
        itensMethod.setAccessible(true);
        List<?> itens = (List<?>) itensMethod.invoke(resultado);

        Method ignoradosMethod = resultado.getClass().getDeclaredMethod("itensIgnorados");
        ignoradosMethod.setAccessible(true);
        List<?> ignorados = (List<?>) ignoradosMethod.invoke(resultado);

        assertThat(itens).hasSize(5);
        assertThat(ignorados).hasSize(4);

        Method getDescricao = itens.get(0).getClass().getDeclaredMethod("getDescricao");
        Method getParcelaAtual = itens.get(0).getClass().getDeclaredMethod("getParcelaAtual");
        Method getTotalParcelas = itens.get(0).getClass().getDeclaredMethod("getTotalParcelas");
        getDescricao.setAccessible(true);
        getParcelaAtual.setAccessible(true);
        getTotalParcelas.setAccessible(true);

        List<String> descricoes = itens.stream().map(item -> {
            try {
                return String.valueOf(getDescricao.invoke(item));
            } catch (ReflectiveOperationException ex) {
                throw new RuntimeException(ex);
            }
        }).toList();

        List<String> parcelas = itens.stream().map(item -> {
            try {
                Object atual = getParcelaAtual.invoke(item);
                Object total = getTotalParcelas.invoke(item);
                if (atual == null || total == null) {
                    return "avista";
                }
                return atual + "/" + total;
            } catch (ReflectiveOperationException ex) {
                throw new RuntimeException(ex);
            }
        }).toList();

        assertThat(descricoes).contains("IPHONE PRA SEM", "Shopee*SHOPEE*", "PARCELA DE REF", "IOF", "MULTA");
        assertThat(parcelas).contains("14/21", "5/12", "1/4");
        assertThat(parcelas).doesNotContain("15/21", "6/12", "2/4");
    }

    @Test
    void parsearFaturaInterDeveReconhecerDatasTextuaisComAnoEValoresComSinalPrefixado() throws Exception {
        FaturaCartaoImportacaoService service = criarService();

        String texto = """
                Resumo da fatura
                Total da sua fatura
                R$ 2.570,22
                Data de Vencimento
                20/06/2026
                Despesas da fatura
                CARTÃO 2306****5795
                Data Movimentação Beneficiário Valor
                20 de mai. 2026 DEB AUT PARCIAL - + R$ 246,70
                22 de mai. 2026 PARCELA NEGOC AMIGAVEL (Parcela 01 de 09)
                Principal (R$ 294,02) + Juros (R$ 393,61)
                - R$ 687,63
                27 de mai. 2026 OPENAI *CHATGPT SUBSCR - R$ 99,90
                21 de set. 2025 GRUPO CASAS BAHIA S.A (Parcela 09 de 12) - R$ 153,42
                05 de jun. 2026 TOTALPASS - R$ 62,93
                Total CARTÃO 2306****5795 R$ 949,90
                """;

        Method parsearFatura = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "parsearFatura",
                String.class,
                String.class);
        parsearFatura.setAccessible(true);
        Object resultado = parsearFatura.invoke(service, texto, "inter.pdf");

        Method itensMethod = resultado.getClass().getDeclaredMethod("itens");
        Method ignoradosMethod = resultado.getClass().getDeclaredMethod("itensIgnorados");
        itensMethod.setAccessible(true);
        ignoradosMethod.setAccessible(true);

        List<?> itens = (List<?>) itensMethod.invoke(resultado);
        List<?> ignorados = (List<?>) ignoradosMethod.invoke(resultado);

        assertThat(itens).hasSize(4);
        assertThat(ignorados).hasSize(1);

        Method getDescricao = itens.get(0).getClass().getDeclaredMethod("getDescricao");
        Method getValor = itens.get(0).getClass().getDeclaredMethod("getValor");
        Method getParcelaAtual = itens.get(0).getClass().getDeclaredMethod("getParcelaAtual");
        Method getTotalParcelas = itens.get(0).getClass().getDeclaredMethod("getTotalParcelas");
        Method getDataLancamento = itens.get(0).getClass().getDeclaredMethod("getDataLancamento");
        getDescricao.setAccessible(true);
        getValor.setAccessible(true);
        getParcelaAtual.setAccessible(true);
        getTotalParcelas.setAccessible(true);
        getDataLancamento.setAccessible(true);

        assertThat(itens.stream().map(item -> {
            try {
                return String.valueOf(getDescricao.invoke(item));
            } catch (ReflectiveOperationException ex) {
                throw new RuntimeException(ex);
            }
        }).toList()).containsExactly(
                "PARCELA NEGOC AMIGAVEL",
                "OPENAI *CHATGPT SUBSCR",
                "GRUPO CASAS BAHIA S.A",
                "TOTALPASS");

        assertThat(getValor.invoke(itens.get(0))).isEqualTo(new BigDecimal("687.63"));
        assertThat(getParcelaAtual.invoke(itens.get(0))).isEqualTo(1);
        assertThat(getTotalParcelas.invoke(itens.get(0))).isEqualTo(9);
        assertThat(getDataLancamento.invoke(itens.get(0))).isEqualTo(LocalDate.of(2026, 5, 22));
        assertThat(getDataLancamento.invoke(itens.get(2))).isEqualTo(LocalDate.of(2025, 9, 21));

        Object itemIgnorado = ignorados.get(0);
        Method descricaoIgnorada = itemIgnorado.getClass().getDeclaredMethod("descricao");
        descricaoIgnorada.setAccessible(true);
        assertThat(descricaoIgnorada.invoke(itemIgnorado)).isEqualTo("DEB AUT PARCIAL -");
    }

    @Test
    void parsearFaturaVisionDeveDescartarParcelasProjetadasConsecutivas() throws Exception {
        FaturaCartaoImportacaoService service = criarService();

        FaturaVisionResult vision = new FaturaVisionResult(
                "17/06/2026",
                260.56,
                List.of(
                        new ItemVision("IPHONE PRA SEM 14/21", 240.56, "14/04", 14, 21, "DESPESAS"),
                        new ItemVision("IPHONE PRA SEM 15/21", 240.56, "14/04", 15, 21, "DESPESAS"),
                        new ItemVision("MULTA", 20.00, "10/06", null, null, "DESPESAS")));

        Method parsearFaturaVision = FaturaCartaoImportacaoService.class.getDeclaredMethod(
                "parsearFaturaVision",
                FaturaVisionResult.class,
                String.class);
        parsearFaturaVision.setAccessible(true);
        Object resultado = parsearFaturaVision.invoke(service, vision, "itau-vision.pdf");

        Method itensMethod = resultado.getClass().getDeclaredMethod("itens");
        itensMethod.setAccessible(true);
        List<?> itens = (List<?>) itensMethod.invoke(resultado);

        Method ignoradosMethod = resultado.getClass().getDeclaredMethod("itensIgnorados");
        ignoradosMethod.setAccessible(true);
        List<?> ignorados = (List<?>) ignoradosMethod.invoke(resultado);

        assertThat(itens).hasSize(2);
        assertThat(ignorados).hasSize(1);

        Method getDescricao = itens.get(0).getClass().getDeclaredMethod("getDescricao");
        Method getParcelaAtual = itens.get(0).getClass().getDeclaredMethod("getParcelaAtual");
        getDescricao.setAccessible(true);
        getParcelaAtual.setAccessible(true);

        assertThat(itens.stream().map(item -> {
            try {
                return String.valueOf(getDescricao.invoke(item));
            } catch (ReflectiveOperationException ex) {
                throw new RuntimeException(ex);
            }
        }).toList()).containsExactlyInAnyOrder("IPHONE PRA SEM", "MULTA");

        assertThat(itens.stream().map(item -> {
            try {
                return getParcelaAtual.invoke(item);
            } catch (ReflectiveOperationException ex) {
                throw new RuntimeException(ex);
            }
        }).toList()).contains(14).doesNotContain(15);
    }
}
