package com.compadres.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record CatalogItemRequest(
        @NotBlank(message = "El nombre es requerido")
        @Size(max = 50, message = "El nombre no puede exceder 50 caracteres")
        String name,

        @Size(max = 50, message = "El slug no puede exceder 50 caracteres")
        String slug
) {
}
