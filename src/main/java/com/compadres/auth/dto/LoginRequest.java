package com.compadres.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record LoginRequest(
        @NotBlank(message = "El correo o teléfono es requerido") String username,
        @NotBlank(message = "La contraseña es requerida") String password
) {
}
