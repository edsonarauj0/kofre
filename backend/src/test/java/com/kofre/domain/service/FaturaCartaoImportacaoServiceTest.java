package com.kofre.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.kofre.domain.model.ImportacaoFaturaCartao;
import com.kofre.domain.model.ImportacaoFaturaCartaoItem;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FaturaCartaoImportacaoServiceTest {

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
                null);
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
    void removerItensJaImportadosDeveIgnorarParcelaJaRegistradaNoHistorico() throws Exception {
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
                Map.class);
        removerItensJaImportados.setAccessible(true);
        Object resultadoFiltrado = removerItensJaImportados.invoke(service, resultado, historico);

        List<?> itensDisponiveis = (List<?>) itensMethod.invoke(resultadoFiltrado);
        Method ignoradosMethod = resultadoFiltrado.getClass().getDeclaredMethod("itensIgnorados");
        ignoradosMethod.setAccessible(true);
        List<?> ignorados = (List<?>) ignoradosMethod.invoke(resultadoFiltrado);

        assertThat(itensDisponiveis).hasSize(1);
        assertThat(ignorados).hasSize(1);

        Method getDescricao = itensDisponiveis.get(0).getClass().getDeclaredMethod("getDescricao");
        getDescricao.setAccessible(true);
        assertThat(getDescricao.invoke(itensDisponiveis.get(0))).isEqualTo("YOUSE Emissao Brasilia");

        Method motivoIgnorado = ignorados.get(0).getClass().getDeclaredMethod("motivo");
        motivoIgnorado.setAccessible(true);
        assertThat(String.valueOf(motivoIgnorado.invoke(ignorados.get(0)))).contains("2026-05");
    }
}
