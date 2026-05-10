package com.kofre.domain.service;

import com.kofre.application.dto.ContaDtos.ContaRequest;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RecursoNaoEncontradoException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContaService {

    private final ContaRepository contaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PerfilFinanceiroService perfilFinanceiroService;

    public List<Conta> listar(UUID usuarioId, String perfilId) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        return contaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(
                usuarioId,
                perfilFinanceiro.getId());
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
        conta.setUsuario(usuario);
        conta.setPerfilFinanceiro(perfilFinanceiro);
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
}
