package com.kofre.domain.service;

import com.kofre.application.dto.CategoriaDtos.CategoriaRequest;
import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.TipoCategoria;
import com.kofre.domain.model.TipoDespesaCategoria;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.TransacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RecursoNaoEncontradoException;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final UsuarioRepository usuarioRepository;
    private final TransacaoRepository transacaoRepository;
    private final PerfilFinanceiroService perfilFinanceiroService;

    public List<Categoria> listar(UUID usuarioId, String perfilId) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        return categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(
                usuarioId,
                perfilFinanceiro.getId());
    }

    @Transactional
    public Categoria criar(UUID usuarioId, String perfilId, CategoriaRequest request) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);

        Categoria categoria = new Categoria();
        aplicarDadosCategoria(categoria, request);
        categoria.setUsuario(usuario);
        categoria.setPerfilFinanceiro(perfilFinanceiro);
        return categoriaRepository.save(categoria);
    }

    @Transactional
    public Categoria atualizar(UUID usuarioId, String perfilId, UUID categoriaId, CategoriaRequest request) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Categoria categoria = obterCategoria(usuarioId, perfilFinanceiro.getId(), categoriaId);
        aplicarDadosCategoria(categoria, request);
        return categoriaRepository.save(categoria);
    }

    @Transactional
    public void excluir(UUID usuarioId, String perfilId, UUID categoriaId) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Categoria categoria = obterCategoria(usuarioId, perfilFinanceiro.getId(), categoriaId);

        if (transacaoRepository.countByCategoriaIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                categoriaId,
                usuarioId,
                perfilFinanceiro.getId()) > 0) {
            throw new RegraDeNegocioException("Não é possível excluir uma categoria já utilizada em transações");
        }

        categoria.setExcluido(true);
        categoriaRepository.save(categoria);
    }

    @Transactional
    public List<Categoria> atualizarGrupo(UUID usuarioId, String perfilId, String grupoAtual, String novoGrupo) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        String grupoNormalizado = normalizarGrupo(novoGrupo);
        List<Categoria> categorias = obterGrupo(usuarioId, perfilFinanceiro.getId(), grupoAtual);
        categorias.forEach(categoria -> categoria.setGrupo(grupoNormalizado));
        return categoriaRepository.saveAll(categorias);
    }

    @Transactional
    public List<Categoria> atualizarVisibilidadeGrupo(UUID usuarioId, String perfilId, String grupoAtual, boolean ocultarRelatorios) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        List<Categoria> categorias = obterGrupo(usuarioId, perfilFinanceiro.getId(), grupoAtual);
        categorias.forEach(categoria -> categoria.setOcultarRelatorios(ocultarRelatorios));
        return categoriaRepository.saveAll(categorias);
    }

    @Transactional
    public void excluirGrupo(UUID usuarioId, String perfilId, String grupoAtual) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        List<Categoria> categorias = obterGrupo(usuarioId, perfilFinanceiro.getId(), grupoAtual);
        List<UUID> ids = categorias.stream().map(Categoria::getId).toList();

        if (transacaoRepository.countByCategoriaIdInAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                ids,
                usuarioId,
                perfilFinanceiro.getId()) > 0) {
            throw new RegraDeNegocioException("Não é possível excluir um grupo com categorias já usadas em transações");
        }

        categorias.forEach(categoria -> categoria.setExcluido(true));
        categoriaRepository.saveAll(categorias);
    }

    private Categoria obterCategoria(UUID usuarioId, UUID perfilFinanceiroId, UUID categoriaId) {
        return categoriaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        categoriaId,
                        usuarioId,
                        perfilFinanceiroId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria não encontrada"));
    }

    private List<Categoria> obterGrupo(UUID usuarioId, UUID perfilFinanceiroId, String grupoAtual) {
        List<Categoria> categorias =
                categoriaRepository.findByUsuarioIdAndPerfilFinanceiroIdAndGrupoAndExcluidoFalseOrderByNomeAsc(
                        usuarioId,
                        perfilFinanceiroId,
                        grupoAtual);

        if (categorias.isEmpty()) {
            throw new RecursoNaoEncontradoException("Grupo de categorias não encontrado");
        }

        return categorias;
    }

    private void aplicarDadosCategoria(Categoria categoria, CategoriaRequest request) {
        TipoCategoria tipo = resolverTipo(request.tipo());
        categoria.setNome(request.nome().trim());
        categoria.setCor(request.cor().trim());
        categoria.setIcone(request.icone().trim());
        categoria.setTipo(tipo);
        categoria.setGrupo(normalizarGrupo(request.grupo()));
        categoria.setOcultarRelatorios(Boolean.TRUE.equals(request.ocultarRelatorios()));
        categoria.setTipoDespesa(resolverTipoDespesa(tipo, request.tipoDespesa()));
    }

    private TipoCategoria resolverTipo(String tipo) {
        if (tipo == null || tipo.isBlank()) {
            return TipoCategoria.DESPESA;
        }

        return TipoCategoria.valueOf(tipo.trim().toUpperCase());
    }

    private TipoDespesaCategoria resolverTipoDespesa(TipoCategoria tipo, String tipoDespesa) {
        if (tipo != TipoCategoria.DESPESA) {
            return null;
        }

        if (tipoDespesa == null || tipoDespesa.isBlank()) {
            return TipoDespesaCategoria.VARIAVEL;
        }

        return TipoDespesaCategoria.valueOf(tipoDespesa.trim().toUpperCase());
    }

    private String normalizarGrupo(String grupo) {
        if (grupo == null || grupo.isBlank()) {
            return "Outros grupos";
        }

        return grupo.trim();
    }
}
