package com.baboux.perso.habittracker.security;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Réponses d'erreur au format ProblemDetail (RFC 9457). Hérite de ResponseEntityExceptionHandler pour que
 * les erreurs de validation (@Valid) et de JSON illisible donnent aussi un 400 propre, sans stack trace.
 */
@RestControllerAdvice(assignableTypes = AuthController.class)
class AuthExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(AuthException.class)
    ResponseEntity<ProblemDetail> handle(AuthException e) {
        return ResponseEntity.status(e.getStatus()).body(ProblemDetail.forStatusAndDetail(e.getStatus(), e.getMessage()));
    }
}
