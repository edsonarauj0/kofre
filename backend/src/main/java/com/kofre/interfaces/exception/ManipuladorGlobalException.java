package com.kofre.interfaces.exception;

import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import com.kofre.interfaces.exception.SessaoInvalidaException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Slf4j
public class ManipuladorGlobalException {

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail handleNotFound(RecursoNaoEncontradoException ex) {
        return criarProblemDetail(HttpStatus.NOT_FOUND, "Recurso não encontrado", ex.getMessage());
    }

    @ExceptionHandler(RegraDeNegocioException.class)
    public ProblemDetail handleBusiness(RegraDeNegocioException ex) {
        return criarProblemDetail(HttpStatus.BAD_REQUEST, "Regra de negócio violada", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problemDetail = criarProblemDetail(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Erro de validação",
                "Existem campos inválidos na requisição");

        Map<String, String> campos = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            campos.put(error.getField(), error.getDefaultMessage());
        }
        problemDetail.setProperty("campos", campos);
        return problemDetail;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraint(ConstraintViolationException ex) {
        return criarProblemDetail(HttpStatus.UNPROCESSABLE_ENTITY, "Violação de restrição", ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return criarProblemDetail(HttpStatus.FORBIDDEN, "Acesso negado", ex.getMessage());
    }

    @ExceptionHandler(SessaoInvalidaException.class)
    public ProblemDetail handleSessaoInvalida(SessaoInvalidaException ex) {
        return criarProblemDetail(HttpStatus.UNAUTHORIZED, "Não autenticado", ex.getMessage());
    }

    @ExceptionHandler({
            AuthenticationException.class,
            AuthenticationServiceException.class,
            UsernameNotFoundException.class
    })
    public ProblemDetail handleAuthentication(Exception ex) {
        return criarProblemDetail(HttpStatus.UNAUTHORIZED, "Falha de autenticação", "Credenciais inválidas");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneric(Exception ex) {
        log.error("Erro interno não tratado", ex);
        return criarProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Erro interno",
                "Ocorreu um erro inesperado ao processar a solicitação");
    }

    private ProblemDetail criarProblemDetail(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detalhe);
        problemDetail.setTitle(titulo);
        problemDetail.setType(URI.create("https://kofre.app/problems/" + status.value()));
        return problemDetail;
    }
}
