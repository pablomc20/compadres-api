package com.compadres.projects.dto;

import java.util.UUID;

public record ProjectImageResponse(
        UUID imageId,
        String filename,
        String ext,
        String mimeType,
        String visibility,
        Integer displayOrder
) {
    public ProjectImageResponse(
            UUID imageId,
            String filename,
            String ext,
            String mimeType,
            String visibility) {
        this(imageId, filename, ext, mimeType, visibility, null);
    }
}
