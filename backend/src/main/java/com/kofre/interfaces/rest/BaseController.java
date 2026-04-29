package com.kofre.interfaces.rest;

import com.kofre.domain.model.Usuario;
import java.util.UUID;
import org.springframework.security.core.Authentication;

public abstract class BaseController {

    protected UUID obterUsuarioId(Authentication authentication) {
        return obterUsuario(authentication).getId();
    }

    protected Usuario obterUsuario(Authentication authentication) {
        return (Usuario) authentication.getPrincipal();
    }
}
