package com.compadres.shared.exception;

import org.springframework.http.HttpStatus;

public class AuthenticationException extends BaseCustomException {

    public AuthenticationException(String error, String description, HttpStatus status) {
        super(error, description, status);
    }

    /**
     * Se usa como punto de entrada de Spring Security cuando la petición no trae
     * un token JWT válido (o ninguno) para un recurso protegido.
     */
    public static AuthenticationException unauthorized() {
        return new AuthenticationException(
                "UNAUTHORIZED",
                "Se requiere un token JWT válido para acceder a este recurso.",
                HttpStatus.UNAUTHORIZED);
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
