package com.compadres.shared.exception;

import org.springframework.http.HttpStatus;

public class AuthenticationException extends BaseCustomException {

    public AuthenticationException(String error, String description, HttpStatus status) {
        super(error, description, status);
    }

    public static AuthenticationException invalidToken() {
        return new AuthenticationException(
                "INVALID_TOKEN",
                "El token JWT proporcionado es inválido o ha expirado.",
                HttpStatus.UNAUTHORIZED);
    }

    public static AuthenticationException userNotFound(String identifier) {
        return new AuthenticationException(
                "USER_NOT_FOUND",
                "No se encontró un usuario registrado con: " + identifier,
                HttpStatus.UNAUTHORIZED);
    }

    public static AuthenticationException invalidCredentials() {
        return new AuthenticationException(
                "INVALID_CREDENTIALS",
                "Las credenciales proporcionadas son inválidas.",
                HttpStatus.UNAUTHORIZED);
    }
}
