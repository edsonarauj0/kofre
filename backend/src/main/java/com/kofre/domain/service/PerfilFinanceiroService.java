package com.kofre.domain.service;

import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.PerfilFinanceiroRepository;
import com.kofre.domain.repository.TransacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RecursoNaoEncontradoException;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PerfilFinanceiroService {

    private final PerfilFinanceiroRepository perfilFinanceiroRepository;
    private final UsuarioRepository usuarioRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final TransacaoRepository transacaoRepository;

    @Transactional
    public PerfilFinanceiro inicializarPerfilPadrao(Usuario usuario) {
        PerfilFinanceiro perfilPadrao = obterOuCriarPerfilPadrao(usuario);
        sincronizarDadosLegados(usuario.getId(), perfilPadrao);
        return perfilPadrao;
    }

    @Transactional
    public List<PerfilFinanceiro> listar(UUID usuarioId) {
        Usuario usuario = buscarUsuario(usuarioId);
        PerfilFinanceiro perfilPadrao = obterOuCriarPerfilPadrao(usuario);
        sincronizarDadosLegados(usuarioId, perfilPadrao);
        return perfilFinanceiroRepository.findByUsuarioIdAndExcluidoFalseOrderByCriadoEmAsc(usuarioId);
    }

    @Transactional
    public PerfilFinanceiro criar(UUID usuarioId, String nome) {
        Usuario usuario = buscarUsuario(usuarioId);
        PerfilFinanceiro perfilPadrao = obterOuCriarPerfilPadrao(usuario);
        sincronizarDadosLegados(usuarioId, perfilPadrao);

        String nomeNormalizado = normalizarNome(nome);
        if (perfilFinanceiroRepository.existsByUsuarioIdAndNomeIgnoreCaseAndExcluidoFalse(usuarioId, nomeNormalizado)) {
            throw new RegraDeNegocioException("Já existe um perfil com este nome");
        }

        PerfilFinanceiro perfil = new PerfilFinanceiro();
        perfil.setNome(nomeNormalizado);
        perfil.setPadrao(false);
        perfil.setUsuario(usuario);
        return perfilFinanceiroRepository.save(perfil);
    }

    @Transactional
    public void excluir(UUID usuarioId, UUID perfilId) {
        Usuario usuario = buscarUsuario(usuarioId);
        PerfilFinanceiro perfilPadrao = obterOuCriarPerfilPadrao(usuario);
        sincronizarDadosLegados(usuarioId, perfilPadrao);

        PerfilFinanceiro perfil = perfilFinanceiroRepository.findByIdAndUsuarioIdAndExcluidoFalse(perfilId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Perfil financeiro não encontrado"));

        if (Boolean.TRUE.equals(perfil.getPadrao())) {
            throw new RegraDeNegocioException("Não é possível excluir o perfil principal");
        }

        List<Transacao> transacoes = transacaoRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                usuarioId,
                perfilId);
        if (!transacoes.isEmpty()) {
            transacoes.forEach(transacao -> transacao.setExcluido(true));
            transacaoRepository.saveAll(transacoes);
        }

        List<Categoria> categorias = categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                usuarioId,
                perfilId);
        if (!categorias.isEmpty()) {
            categorias.forEach(categoria -> categoria.setExcluido(true));
            categoriaRepository.saveAll(categorias);
        }

        List<Conta> contas = contaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                usuarioId,
                perfilId);
        if (!contas.isEmpty()) {
            contas.forEach(conta -> conta.setExcluido(true));
            contaRepository.saveAll(contas);
        }

        perfil.setExcluido(true);
        perfil.setPadrao(false);
        perfilFinanceiroRepository.save(perfil);
    }

    @Transactional
    public PerfilFinanceiro resolver(UUID usuarioId, String perfilId) {
        Usuario usuario = buscarUsuario(usuarioId);
        PerfilFinanceiro perfilPadrao = obterOuCriarPerfilPadrao(usuario);
        sincronizarDadosLegados(usuarioId, perfilPadrao);

        if (perfilId == null || perfilId.isBlank()) {
            return perfilPadrao;
        }

        try {
            return perfilFinanceiroRepository.findByIdAndUsuarioIdAndExcluidoFalse(UUID.fromString(perfilId), usuarioId)
                    .orElse(perfilPadrao);
        } catch (IllegalArgumentException ex) {
            return perfilPadrao;
        }
    }

    @Transactional(readOnly = true)
    public PerfilFinanceiro buscarPorId(UUID usuarioId, UUID perfilId) {
        return perfilFinanceiroRepository.findByIdAndUsuarioIdAndExcluidoFalse(perfilId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Perfil financeiro não encontrado"));
    }

    private Usuario buscarUsuario(UUID usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));
    }

    private PerfilFinanceiro obterOuCriarPerfilPadrao(Usuario usuario) {
        List<PerfilFinanceiro> perfisPadrao = perfilFinanceiroRepository
                .findByUsuarioIdAndPadraoTrueAndExcluidoFalseOrderByCriadoEmAsc(usuario.getId());

        if (perfisPadrao.isEmpty()) {
            PerfilFinanceiro perfil = new PerfilFinanceiro();
            perfil.setNome(extrairNomePadrao(usuario.getNome()));
            perfil.setPadrao(true);
            perfil.setUsuario(usuario);
            return perfilFinanceiroRepository.save(perfil);
        }

        PerfilFinanceiro perfilPrincipal = perfisPadrao.get(0);

        if (perfisPadrao.size() > 1) {
            for (int indice = 1; indice < perfisPadrao.size(); indice++) {
                perfisPadrao.get(indice).setPadrao(false);
            }
            perfilFinanceiroRepository.saveAll(perfisPadrao);
        }

        return perfilPrincipal;
    }

    private void sincronizarDadosLegados(UUID usuarioId, PerfilFinanceiro perfilPadrao) {
        List<Conta> contasSemPerfil = contaRepository.findByUsuarioIdAndPerfilFinanceiroIsNullAndExcluidoFalseOrderByNomeAsc(usuarioId);
        if (!contasSemPerfil.isEmpty()) {
            contasSemPerfil.forEach(conta -> conta.setPerfilFinanceiro(perfilPadrao));
            contaRepository.saveAll(contasSemPerfil);
        }

        List<Categoria> categoriasSemPerfil = categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIsNullAndExcluidoFalseOrderByNomeAsc(usuarioId);
        if (!categoriasSemPerfil.isEmpty()) {
            categoriasSemPerfil.forEach(categoria -> categoria.setPerfilFinanceiro(perfilPadrao));
            categoriaRepository.saveAll(categoriasSemPerfil);
        }

        List<Transacao> transacoesSemPerfil = transacaoRepository.findByUsuarioIdAndPerfilFinanceiroIsNullAndExcluidoFalseOrderByDataLancamentoDesc(usuarioId);
        if (!transacoesSemPerfil.isEmpty()) {
            transacoesSemPerfil.forEach(transacao -> transacao.setPerfilFinanceiro(perfilPadrao));
            transacaoRepository.saveAll(transacoesSemPerfil);
        }
    }

    private String extrairNomePadrao(String nomeUsuario) {
        String nomeNormalizado = normalizarNome(nomeUsuario);
        String[] partes = nomeNormalizado.split("\\s+");
        return partes.length > 0 ? partes[0] : "Perfil principal";
    }

    private String normalizarNome(String nome) {
        String valor = Optional.ofNullable(nome).map(String::trim).orElse("");
        if (valor.isBlank()) {
            throw new RegraDeNegocioException("Informe o nome do perfil");
        }
        return valor.substring(0, 1).toUpperCase(Locale.ROOT) + valor.substring(1);
    }
}
