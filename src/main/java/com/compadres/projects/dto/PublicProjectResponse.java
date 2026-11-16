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
        List<GalleryImagePayload> gallery,
        List<StatusPayload> statusHistory
) {
    public PublicProjectResponse {
        if (gallery == null) {
            gallery = List.of();
        }
        if (statusHistory == null) {
            statusHistory = List.of();
        }
    }

    public PublicProjectResponse(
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
            List<GalleryImagePayload> gallery) {
        this(projectId, title, style, size, category, status, chapes, colors, materials, additionals,
                startDate, endDate, realEndDate, gallery, List.of());
    }

    public PublicProjectResponse withStatusHistory(List<StatusPayload> statusHistory) {
        return new PublicProjectResponse(
                projectId,
                title,
                style,
                size,
                category,
                status,
                chapes,
                colors,
                materials,
                additionals,
                startDate,
                endDate,
                realEndDate,
                gallery,
                statusHistory
        );
    }
}
