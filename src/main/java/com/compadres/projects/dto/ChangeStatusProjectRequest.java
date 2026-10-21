package com.compadres.projects.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record ChangeStatusProjectRequest(
        @NotNull(message = "El ID del proyecto es obligatorio")
        UUID projectId,
        @NotNull(message = "El ID del usuario es obligatorio")
        UUID userId,
        List<UUID> imagesIds
) {
}
