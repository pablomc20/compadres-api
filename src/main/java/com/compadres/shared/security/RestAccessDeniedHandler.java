package com.compadres.shared.security;

import java.io.IOException;

import com.compadres.shared.exception.ForbiddenException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Maneja las respuestas 403 de Spring Security en formato ProblemDetail (RFC 9457),
 * cuando la identidad está autenticada pero su rol no permite la operación.
 */
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final HandlerExceptionResolver exceptionResolver;

    public RestAccessDeniedHandler(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        exceptionResolver.resolveException(
                request,
                response,
                null,
                new ForbiddenException("No cuenta con los permisos necesarios para acceder a este recurso."));
    }
}
