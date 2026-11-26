package com.compadres.shared.exception;

import java.net.URI;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidFormatException;

@Slf4j
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GlobalExceptionHandler {

    @ExceptionHandler(BaseCustomException.class)
    public ProblemDetail handleBaseCustomException(BaseCustomException ex, HttpServletRequest request) {
        String method = request != null ? request.getMethod() : "?";
        String uri = request != null ? request.getRequestURI() : "?";
        log.warn("Excepción de negocio [{}] en {} {}: {}", ex.getError(), method, uri, ex.getDescription());
        ProblemDetail problem = buildProblemDetail(ex.getStatus(), ex.getError(), ex.getDescription());
        if (ex instanceof RateLimitExceededException rateLimitEx && rateLimitEx.getRetryAfterSeconds() > 0) {
            problem.setProperty("retryAfterSeconds", rateLimitEx.getRetryAfterSeconds());
        }
        return problem;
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

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableRequestBody(HttpMessageNotReadableException ex) {
        InvalidFormatException invalidFormat = findInvalidFormatCause(ex);
        if (invalidFormat != null && UUID.class.equals(invalidFormat.getTargetType())) {
            String field = invalidFormat.getPath().stream()
                    .map(JacksonException.Reference::getPropertyName)
                    .filter(Objects::nonNull)
                    .reduce((first, last) -> last)
                    .orElse("UUID");
            return buildProblemDetail(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_UUID",
                    "El campo '" + field + "' debe contener un UUID válido.");
        }

        return buildProblemDetail(
                HttpStatus.BAD_REQUEST,
                "INVALID_REQUEST_BODY",
                "El cuerpo de la solicitud no es válido. Revisa que el JSON y sus valores tengan el formato esperado.");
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

    private InvalidFormatException findInvalidFormatCause(Throwable throwable) {
        Throwable cause = throwable;
        while (cause != null) {
            if (cause instanceof InvalidFormatException invalidFormat) {
                return invalidFormat;
            }
            Throwable next = cause.getCause();
            if (next == cause) {
                break;
            }
            cause = next;
        }
        return null;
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
