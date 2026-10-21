package com.compadres.projects.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateProjectRequest(
        @NotBlank(message = "El título es obligatorio")
        String title,
        String size,
        String style,
        String additionalInfo,
        LocalDate startDate,
        LocalDate estimatedCompletionDate,
        LocalDate actualCompletionDate,
        @NotNull(message = "La categoría es obligatoria")
        UUID category,
        @NotNull(message = "El cliente es obligatorio")
        UUID client,
        @NotNull(message = "El empleado asignado es obligatorio")
        UUID employee,
        ContractPayload contract,
        List<PaymentPayload> payments,
        List<UUID> colors,
        List<UUID> materials,
        List<UUID> images,
        List<UUID> chapes
) {
}
