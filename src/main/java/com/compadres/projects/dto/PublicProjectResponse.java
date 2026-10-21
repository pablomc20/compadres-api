package com.compadres.projects.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record PublicProjectResponse(
        UUID projectId,
        String title,
        String style,
        String size,
        String category,
        String status,
        String chapes,
        String colors,
        String materials,
        String additionals,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate realEndDate,
        List<GalleryImagePayload> gallery
) {
}
