package com.compadres.auth.dto;

/**
 * Respuesta del auto-registro público ({@code POST /auth/signup}).
 * <p>
 * No incluye token a propósito: la cuenta queda pendiente de activación, así que el usuario
 * todavía no puede autenticarse. La activación la realiza el personal o, en el futuro, la
 * verificación del correo por OTP.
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
