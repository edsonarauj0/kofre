package com.kofre.interfaces.rest;

import com.kofre.domain.model.Usuario;
import java.util.UUID;
import org.springframework.security.core.Authentication;

public abstract class BaseController {

    protected UUID obterUsuarioId(Authentication authentication) {
        Usuario usuario = (Usuario) authentication.getPrincipal();
        return usuario.getId();
    }
}
