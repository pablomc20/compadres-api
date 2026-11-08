package com.compadres.auth.dto;

import jakarta.validation.constraints.Email;

public record SendOtpRequest(
        @Email(message = "El formato del correo es inválido")
        String email
) {
}
