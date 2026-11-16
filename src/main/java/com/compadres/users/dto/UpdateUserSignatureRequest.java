package com.compadres.users.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record UpdateUserSignatureRequest(
        @NotNull(message = "El ID de la imagen es obligatorio")
        UUID imageId,

        @NotBlank(message = "El tipo de imagen es obligatorio")
        String type
) {
}
