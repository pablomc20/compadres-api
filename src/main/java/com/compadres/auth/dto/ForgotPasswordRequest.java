package com.compadres.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record ForgotPasswordRequest(
        @NotBlank(message = "El correo o teléfono es requerido")
        @Size(max = 100, message = "El correo o teléfono no puede exceder 100 caracteres")
        String username
) {
}
