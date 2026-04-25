package com.kofre.domain.service;

import com.kofre.application.dto.CategoriaDtos.CategoriaRequest;
import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RecursoNaoEncontradoException;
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

    public List<Categoria> listar(UUID usuarioId) {
        return categoriaRepository.findByUsuarioIdAndExcluidoFalseOrderByNomeAsc(usuarioId);
    }

    @Transactional
    public Categoria criar(UUID usuarioId, CategoriaRequest request) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));

        Categoria categoria = new Categoria();
        categoria.setNome(request.nome());
        categoria.setCor(request.cor());
        categoria.setIcone(request.icone());
        categoria.setUsuario(usuario);
        return categoriaRepository.save(categoria);
    }
}
