package com.compadres.shared.exception;

import java.net.URI;
import java.time.Instant;
import java.util.stream.Collectors;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BaseCustomException.class)
    public ProblemDetail handleBaseCustomException(BaseCustomException ex) {
        log.warn("Excepción de negocio [{}]: {}", ex.getError(), ex.getDescription());
        return buildProblemDetail(ex.getStatus(), ex.getError(), ex.getDescription());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationExceptions(MethodArgumentNotValidException ex) {
        String description = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));

        return buildProblemDetail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", description);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleSpringAuthenticationException(AuthenticationException ex) {
        return buildProblemDetail(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_ERROR", "Credenciales inválidas");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedExceptions(Exception ex) {
        log.error("Error inesperado en el servidor", ex);
        return buildProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_SERVER_ERROR",
                "Ocurrió un error inesperado en el servidor");
    }

    private ProblemDetail buildProblemDetail(HttpStatus status, String errorCode, String description) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, description);
        problem.setTitle(errorCode);
        problem.setType(URI.create("urn:problem-type:" + errorCode.toLowerCase()));
        // Propiedades compatibles con el contrato anterior (error, description, timestamp)
        problem.setProperty("error", errorCode);
        problem.setProperty("description", description);
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }
}
