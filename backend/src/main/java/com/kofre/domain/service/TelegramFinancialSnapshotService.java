package com.kofre.domain.service;

import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.TransacaoRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class TelegramFinancialSnapshotService {

    private final ContaRepository contaRepository;
    private final TransacaoRepository transacaoRepository;
    private final FirebaseTelegramService firebaseTelegramService;

    public void sincronizarUsuario(UUID usuarioId) {
        try {
            Map<String, Object> snapshot = montarSnapshot(usuarioId);
            firebaseTelegramService.atualizarResumoFinanceiroTelegram(usuarioId.toString(), snapshot);
        } catch (Exception ex) {
            log.warn("Nao foi possivel sincronizar resumo financeiro Telegram do usuario {}: {}", usuarioId, ex.getMessage());
        }
    }

    private Map<String, Object> montarSnapshot(UUID usuarioId) {
        LocalDate hoje = LocalDate.now();
        List<Conta> contas = contaRepository.findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(usuarioId);
        List<Transacao> transacoes = transacaoRepository.findByUsuarioIdAndExcluidoFalseOrderByDataLancamentoDesc(usuarioId);

        BigDecimal saldoAtual = contas.stream()
                .map(Conta::getSaldoAtual)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        List<Transacao> transacoesHoje = transacoes.stream()
                .filter(transacao -> transacao.getDataLancamento().equals(hoje))
                .toList();

        List<Transacao> transacoesMes = transacoes.stream()
                .filter(transacao -> !transacao.getDataLancamento().isBefore(hoje.withDayOfMonth(1)))
                .filter(transacao -> !transacao.getDataLancamento().isAfter(hoje))
                .toList();

        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("currentBalance", saldoAtual);
        snapshot.put("today", montarResumoPeriodo(hoje.toString(), transacoesHoje));
        snapshot.put("month", montarResumoPeriodo(hoje.getYear() + "-" + String.format("%02d", hoje.getMonthValue()), transacoesMes));
        snapshot.put("updatedAt", OffsetDateTime.now(ZoneOffset.UTC).toString());
        return snapshot;
    }

    private Map<String, Object> montarResumoPeriodo(String reference, List<Transacao> transacoes) {
        BigDecimal receitas = somarPorTipo(transacoes, TipoTransacao.RECEITA);
        BigDecimal despesas = somarPorTipo(transacoes, TipoTransacao.DESPESA);
        BigDecimal net = receitas.subtract(despesas).setScale(2, RoundingMode.HALF_UP);

        Map<String, CategoriaResumo> categorias = new LinkedHashMap<>();
        for (Transacao transacao : transacoes) {
            Categoria categoria = transacao.getCategoria();
            String nome = categoria != null ? categoria.getNome() : "Sem categoria";
            CategoriaResumo resumo = categorias.computeIfAbsent(nome, chave -> new CategoriaResumo());
            resumo.transactionCount++;
            if (transacao.getTipo() == TipoTransacao.RECEITA) {
                resumo.incomeTotal = resumo.incomeTotal.add(transacao.getValor());
            } else if (transacao.getTipo() == TipoTransacao.DESPESA) {
                resumo.expenseTotal = resumo.expenseTotal.add(transacao.getValor());
            }
        }

        List<Map<String, Object>> categoriasOrdenadas = new ArrayList<>(categorias.entrySet()).stream()
                .map(entry -> {
                    BigDecimal income = entry.getValue().incomeTotal.setScale(2, RoundingMode.HALF_UP);
                    BigDecimal expense = entry.getValue().expenseTotal.setScale(2, RoundingMode.HALF_UP);
                    return Map.<String, Object>of(
                            "name", entry.getKey(),
                            "incomeTotal", income,
                            "expenseTotal", expense,
                            "net", income.subtract(expense).setScale(2, RoundingMode.HALF_UP),
                            "transactionCount", entry.getValue().transactionCount);
                })
                .sorted(Comparator.comparing(
                                item -> ((BigDecimal) item.get("expenseTotal")).add((BigDecimal) item.get("incomeTotal")),
                                Comparator.reverseOrder()))
                .limit(12)
                .toList();

        Map<String, Object> resumo = new HashMap<>();
        resumo.put("reference", reference);
        resumo.put("incomeTotal", receitas);
        resumo.put("expenseTotal", despesas);
        resumo.put("net", net);
        resumo.put("transactionCount", transacoes.size());
        resumo.put("categories", categoriasOrdenadas);
        return resumo;
    }

    private BigDecimal somarPorTipo(List<Transacao> transacoes, TipoTransacao tipo) {
        return transacoes.stream()
                .filter(transacao -> transacao.getTipo() == tipo)
                .map(Transacao::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static final class CategoriaResumo {
        private BigDecimal incomeTotal = BigDecimal.ZERO;
        private BigDecimal expenseTotal = BigDecimal.ZERO;
        private int transactionCount;
    }
}
