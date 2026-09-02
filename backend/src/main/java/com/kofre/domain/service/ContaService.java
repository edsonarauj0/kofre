package com.kofre.domain.service;

import com.kofre.application.dto.ContaDtos.ContaRequest;
import com.kofre.application.dto.ContaDtos.ContaUpdateRequest;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.TipoConta;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.TransacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContaService {

    private final ContaRepository contaRepository;
    private final TransacaoRepository transacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilFinanceiroService perfilFinanceiroService;
    private final SaldoTransacaoCalculator saldoTransacaoCalculator;

    @Transactional
    public List<Conta> listar(UUID usuarioId, String perfilId) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        List<Conta> contas = contaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(
                usuarioId,
                perfilFinanceiro.getId());

        // Agrupa todas as transacoes por contaId numa unica query e recalcula
        Map<UUID, BigDecimal> saldosPorConta = transacaoRepository
                .findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(usuarioId, perfilFinanceiro.getId())
                .stream()
                .flatMap(transacao -> saldoTransacaoCalculator.calcularImpactosPorConta(transacao).entrySet().stream())
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey,
                        Collectors.reducing(BigDecimal.ZERO, Map.Entry::getValue, BigDecimal::add)));

        boolean algumSaldoAlterado = false;
        for (Conta conta : contas) {
            BigDecimal saldoCalculado = saldosPorConta.getOrDefault(conta.getId(), BigDecimal.ZERO);
            if (saldoCalculado.compareTo(conta.getSaldoAtual()) != 0) {
                conta.setSaldoAtual(saldoCalculado);
                algumSaldoAlterado = true;
            }
        }

        if (algumSaldoAlterado) {
            contaRepository.saveAll(contas);
        }

        return contas;
    }

    @Transactional
    public Conta criar(UUID usuarioId, String perfilId, ContaRequest request) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);

        Conta conta = new Conta();
        conta.setNome(request.nome());
        conta.setTipo(request.tipo());
        conta.setInstituicao(request.instituicao());
        conta.setSaldoAtual(request.saldoAtual());
        conta.setLimiteCredito(normalizarLimiteCredito(request.tipo(), request.limiteCredito()));
        conta.setDiaFechamento(request.diaFechamento());
        conta.setDiaVencimento(request.diaVencimento());
        conta.setUsuario(usuario);
        conta.setPerfilFinanceiro(perfilFinanceiro);
        return contaRepository.save(conta);
    }

    @Transactional
    public Conta atualizar(UUID usuarioId, String perfilId, UUID contaId, ContaUpdateRequest request) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Conta conta = contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        contaId,
                        usuarioId,
                        perfilFinanceiro.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada"));

        conta.setNome(request.nome());
        conta.setInstituicao(request.instituicao());
        conta.setSaldoAtual(request.saldoAtual());
        conta.setLimiteCredito(normalizarLimiteCredito(conta.getTipo(), request.limiteCredito()));
        conta.setDiaFechamento(request.diaFechamento());
        conta.setDiaVencimento(request.diaVencimento());
        return contaRepository.save(conta);
    }

    @Transactional
    public void excluir(UUID usuarioId, String perfilId, UUID contaId) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Conta conta = contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        contaId,
                        usuarioId,
                        perfilFinanceiro.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada"));
        conta.setExcluido(true);
        contaRepository.save(conta);
    }

    @Transactional
    public Conta recalcularSaldo(UUID usuarioId, String perfilId, UUID contaId) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Conta conta = contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        contaId,
                        usuarioId,
                        perfilFinanceiro.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada"));

        BigDecimal saldoRecalculado = transacaoRepository
                .findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(usuarioId, perfilFinanceiro.getId())
                .stream()
                .flatMap(transacao -> saldoTransacaoCalculator.calcularImpactosPorConta(transacao).entrySet().stream())
                .filter(entry -> entry.getKey().equals(contaId))
                .map(Map.Entry::getValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        conta.setSaldoAtual(saldoRecalculado);
        return contaRepository.save(conta);
    }

    private BigDecimal normalizarLimiteCredito(TipoConta tipoConta, BigDecimal limiteCredito) {
        if (tipoConta != TipoConta.CARTAO_CREDITO) {
            return null;
        }
        return limiteCredito;
    }
}
