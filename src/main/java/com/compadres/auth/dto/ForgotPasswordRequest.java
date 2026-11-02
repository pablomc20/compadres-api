package com.compadres.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record ForgotPasswordRequest(
        @NotBlank(message = "El correo o teléfono es requerido")
        String username
) {
}
