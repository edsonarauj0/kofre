package com.kofre.domain.service;

import com.kofre.domain.model.Conta;
import com.kofre.domain.model.StatusPagamentoTransacao;
import com.kofre.domain.model.TipoConta;
import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.Transacao;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class SaldoTransacaoCalculator {

    public Map<UUID, BigDecimal> calcularImpactosPorConta(Transacao transacao) {
        Map<UUID, BigDecimal> impactos = new LinkedHashMap<>();
        if (transacao == null || transacao.getConta() == null || transacao.getValor() == null) {
            return impactos;
        }

        StatusPagamentoTransacao status = transacao.getStatusPagamento() != null
                ? transacao.getStatusPagamento()
                : StatusPagamentoTransacao.PAGO;
        Conta contaPrincipal = transacao.getConta();
        Conta contaPagamento = transacao.getContaPagamento();
        BigDecimal valor = transacao.getValor();

        if (transacao.getTipo() == TipoTransacao.RECEITA) {
            if (status == StatusPagamentoTransacao.PAGO) {
                adicionarImpacto(impactos, contaPagamento != null ? contaPagamento : contaPrincipal, valor);
            }
            return impactos;
        }

        if (transacao.getTipo() == TipoTransacao.DESPESA
                && contaPrincipal.getTipo() == TipoConta.CARTAO_CREDITO) {
            if (status == StatusPagamentoTransacao.PAGO) {
                if (contaPagamento != null) {
                    adicionarImpacto(impactos, contaPagamento, valor.negate());
                }
            } else {
                adicionarImpacto(impactos, contaPrincipal, valor.negate());
            }
            return impactos;
        }

        if (status == StatusPagamentoTransacao.PAGO) {
            Conta contaEfetiva = contaPagamento != null ? contaPagamento : contaPrincipal;
            BigDecimal delta = transacao.getTipo() == TipoTransacao.RECEITA
                    ? valor
                    : valor.negate();
            adicionarImpacto(impactos, contaEfetiva, delta);
        }

        return impactos;
    }

    private void adicionarImpacto(Map<UUID, BigDecimal> impactos, Conta conta, BigDecimal valor) {
        if (conta == null || conta.getId() == null || valor == null || valor.compareTo(BigDecimal.ZERO) == 0) {
            return;
        }
        impactos.merge(conta.getId(), valor, BigDecimal::add);
    }
}
