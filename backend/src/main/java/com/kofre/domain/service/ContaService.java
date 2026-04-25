package com.kofre.domain.service;

import com.kofre.application.dto.ContaDtos.ContaRequest;
import com.kofre.domain.model.Conta;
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

    public List<Conta> listar(UUID usuarioId) {
        return contaRepository.findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(usuarioId);
    }

    @Transactional
    public Conta criar(UUID usuarioId, ContaRequest request) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));

        Conta conta = new Conta();
        conta.setNome(request.nome());
        conta.setTipo(request.tipo());
        conta.setInstituicao(request.instituicao());
        conta.setSaldoAtual(request.saldoAtual());
        conta.setUsuario(usuario);
        return contaRepository.save(conta);
    }

    @Transactional
    public void excluir(UUID usuarioId, UUID contaId) {
        Conta conta = contaRepository.findByIdAndUsuarioIdAndExcluidoFalse(contaId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada"));
        conta.setExcluido(true);
        contaRepository.save(conta);
    }
}
