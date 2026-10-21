package com.compadres.projects.dto;

import java.time.LocalDate;
import java.util.UUID;

public record DetailsClientResponse(
        UUID projectId,
        String title,
        LocalDate started,
        LocalDate estimated,
        Integer daysDifference,
        String name,
        String status,
        UUID userId,
        String typeDesc
) {
}
