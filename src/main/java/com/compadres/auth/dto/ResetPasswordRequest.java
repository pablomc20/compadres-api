package com.compadres.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record ResetPasswordRequest(
        @NotBlank(message = "El correo o teléfono es requerido")
        String username,

        @NotBlank(message = "El código de verificación es requerido")
        @Pattern(regexp = "^\\d{6}$", message = "El código de verificación debe tener exactamente 6 dígitos")
        String code,

        @NotBlank(message = "La nueva contraseña es requerida")
        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
        String newPassword
) {
}
