package com.kofre.domain.service;

import com.kofre.application.dto.TransacaoDtos.TransacaoRequest;
import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.TransacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TransacaoService {

    private final TransacaoRepository transacaoRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final UsuarioRepository usuarioRepository;
    private final TelegramFinancialSnapshotService telegramFinancialSnapshotService;

    public List<Transacao> listar(UUID usuarioId) {
        return transacaoRepository.findByUsuarioIdAndExcluidoFalseOrderByDataLancamentoDesc(usuarioId);
    }

    @Transactional
    public Transacao criar(UUID usuarioId, TransacaoRequest request) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));
        Conta conta = contaRepository.findByIdAndUsuarioIdAndExcluidoFalse(UUID.fromString(request.contaId()), usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada"));
        Categoria categoria = categoriaRepository.findByIdAndUsuarioIdAndExcluidoFalse(UUID.fromString(request.categoriaId()), usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria não encontrada"));

        Transacao transacao = new Transacao();
        transacao.setDescricao(request.descricao());
        transacao.setTipo(request.tipo());
        transacao.setValor(request.valor());
        transacao.setDataLancamento(request.dataLancamento());
        transacao.setObservacao(request.observacao());
        transacao.setConta(conta);
        transacao.setCategoria(categoria);
        transacao.setUsuario(usuario);

        atualizarSaldoConta(conta, request.valor(), request.tipo().name());
        contaRepository.save(conta);

        Transacao salva = transacaoRepository.save(transacao);
        telegramFinancialSnapshotService.sincronizarUsuario(usuarioId);
        return salva;
    }

    @Transactional
    public Transacao atualizar(UUID usuarioId, UUID transacaoId, TransacaoRequest request) {
        Transacao transacao = transacaoRepository.findByIdAndUsuarioIdAndExcluidoFalse(transacaoId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Transação não encontrada"));

        Conta contaAnterior = transacao.getConta();
        Categoria categoria = categoriaRepository.findByIdAndUsuarioIdAndExcluidoFalse(UUID.fromString(request.categoriaId()), usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria não encontrada"));
        Conta contaAtualizada = contaRepository.findByIdAndUsuarioIdAndExcluidoFalse(UUID.fromString(request.contaId()), usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada"));

        reverterSaldoConta(contaAnterior, transacao.getValor(), transacao.getTipo().name());

        transacao.setDescricao(request.descricao());
        transacao.setTipo(request.tipo());
        transacao.setValor(request.valor());
        transacao.setDataLancamento(request.dataLancamento());
        transacao.setObservacao(request.observacao());
        transacao.setConta(contaAtualizada);
        transacao.setCategoria(categoria);

        atualizarSaldoConta(contaAtualizada, request.valor(), request.tipo().name());

        contaRepository.save(contaAnterior);
        if (!contaAnterior.getId().equals(contaAtualizada.getId())) {
            contaRepository.save(contaAtualizada);
        }

        Transacao salva = transacaoRepository.save(transacao);
        telegramFinancialSnapshotService.sincronizarUsuario(usuarioId);
        return salva;
    }

    @Transactional
    public void excluir(UUID usuarioId, UUID transacaoId) {
        Transacao transacao = transacaoRepository.findByIdAndUsuarioIdAndExcluidoFalse(transacaoId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Transação não encontrada"));

        Conta conta = transacao.getConta();
        reverterSaldoConta(conta, transacao.getValor(), transacao.getTipo().name());
        contaRepository.save(conta);

        transacao.setExcluido(true);
        transacaoRepository.save(transacao);
        telegramFinancialSnapshotService.sincronizarUsuario(usuarioId);
    }

    private void atualizarSaldoConta(Conta conta, BigDecimal valor, String tipo) {
        if ("RECEITA".equals(tipo)) {
            conta.setSaldoAtual(conta.getSaldoAtual().add(valor));
            return;
        }

        conta.setSaldoAtual(conta.getSaldoAtual().subtract(valor));
    }

    private void reverterSaldoConta(Conta conta, BigDecimal valor, String tipo) {
        if ("RECEITA".equals(tipo)) {
            conta.setSaldoAtual(conta.getSaldoAtual().subtract(valor));
            return;
        }

        conta.setSaldoAtual(conta.getSaldoAtual().add(valor));
    }
}
