package com.compadres.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyOtpRequest(
        @Email(message = "El formato del correo es inválido")
        String email,

        @NotBlank(message = "El código de verificación es requerido")
        @Pattern(regexp = "^\\d{6}$", message = "El código de verificación debe contener 6 dígitos numéricos")
        String code
) {
}
