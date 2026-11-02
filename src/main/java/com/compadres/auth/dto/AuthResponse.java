package com.compadres.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

@Builder
public record AuthResponse(
        String id,
        String name,
        String uriImage,
        String role,
        String email,
        String phone,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        String token,
        /**
         * La cuenta está activa cuando ya puede iniciar sesión.
         */
        boolean active,
        /**
         * El correo fue confirmado (validación por OTP pendiente de implementar).
         */
        boolean emailVerified
) {
}
