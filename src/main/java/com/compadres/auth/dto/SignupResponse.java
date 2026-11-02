package com.compadres.auth.dto;

/**
 * Respuesta del auto-registro público ({@code POST /auth/signup}).
 * <p>
 * La cuenta queda activa ({@code active = true}) para permitir iniciar sesión de inmediato en {@code /login}.
 * No incluye token JWT directo en esta respuesta para que el usuario complete su primer inicio de sesión formal.
 */
public record SignupResponse(
        String id,
        String name,
        String role,
        String email,
        String phone,
        boolean active,
        boolean emailVerified,
        String message
) {
}
