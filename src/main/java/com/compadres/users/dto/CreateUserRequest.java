package com.compadres.users.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record CreateUserRequest(
        @Email(message = "El formato del correo electrónico es inválido")
        @Size(max = 100, message = "El correo no puede exceder 100 caracteres")
        String email,

        @Size(min = 10, max = 20, message = "El teléfono debe tener entre 10 y 20 caracteres")
        String phone,

        @NotBlank(message = "El nombre del cliente o representante legal es requerido")
        @Size(max = 100, message = "El nombre del representante legal no puede exceder 100 caracteres")
        String legalRepresentative,

        @Size(max = 20, message = "El RFC (taxId) no puede exceder 20 caracteres")
        String taxId,

        String personType,

        @Size(max = 200, message = "La razón social no puede exceder 200 caracteres")
        String legalName
) {
}
