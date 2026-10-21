package com.compadres.projects.dto;

import java.time.LocalDate;

public record ProjectPayload(
        String projectId,
        String title,
        String style,
        String size,
        String category,
        String status,
        String chapes,
        String colors,
        String materials,
        String additionals,
        LocalDate realEndDate,
        LocalDate startDate,
        LocalDate endDate
) {
}
