package com.compadres.users.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record AddressRequest(
        @NotBlank(message = "La calle es requerida")
        @Size(max = 100, message = "La calle no puede exceder 100 caracteres")
        String street,

        @NotBlank(message = "El número exterior es requerido")
        @Size(max = 20, message = "El número exterior no puede exceder 20 caracteres")
        String number,

        @Size(max = 20, message = "El número interior no puede exceder 20 caracteres")
        String interiorNumber,

        @NotBlank(message = "La colonia es requerida")
        @Size(max = 100, message = "La colonia no puede exceder 100 caracteres")
        String neighborhood,

        @NotBlank(message = "La ciudad o municipio es requerido")
        @Size(max = 100, message = "La ciudad no puede exceder 100 caracteres")
        String city,

        @NotBlank(message = "El estado es requerido")
        @Size(max = 100, message = "El estado no puede exceder 100 caracteres")
        String state,

        @Size(max = 50, message = "El país no puede exceder 50 caracteres")
        String country,

        @NotBlank(message = "El código postal es requerido")
        @Size(min = 5, max = 5, message = "El código postal debe tener exactamente 5 dígitos")
        String zipCode
) {
}
