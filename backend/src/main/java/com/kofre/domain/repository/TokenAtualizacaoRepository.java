package com.kofre.domain.repository;

import com.kofre.domain.model.TokenAtualizacao;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TokenAtualizacaoRepository extends JpaRepository<TokenAtualizacao, UUID> {
    Optional<TokenAtualizacao> findByTokenAndRevogadoFalse(String token);
}
