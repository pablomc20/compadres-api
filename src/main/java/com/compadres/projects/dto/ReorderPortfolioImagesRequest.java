package com.compadres.projects.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record ReorderPortfolioImagesRequest(
        @NotEmpty(message = "La lista de imágenes a ordenar no puede estar vacía")
        List<@NotNull(message = "El ID de imagen no puede ser nulo") UUID> imageIds
) {
}
