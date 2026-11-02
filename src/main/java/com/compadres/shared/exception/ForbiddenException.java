package com.compadres.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Se lanza cuando la identidad está autenticada pero no tiene permisos suficientes
 * para la operación solicitada (por ejemplo, registrar clientes sin ser EMPLOYEE).
 */
public class ForbiddenException extends BaseCustomException {

    public ForbiddenException(String description) {
        super("FORBIDDEN", description, HttpStatus.FORBIDDEN);
    }
}
