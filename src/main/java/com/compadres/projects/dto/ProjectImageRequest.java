package com.compadres.projects.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record ProjectImageRequest(
        @NotNull(message = "El ID del proyecto es obligatorio")
        UUID projectId,
        @NotNull(message = "El ID de la imagen es obligatorio")
        UUID imageId,
        String type,
        String visibility
) {
}
