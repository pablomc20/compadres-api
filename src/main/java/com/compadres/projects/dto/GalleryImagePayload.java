package com.compadres.projects.dto;

import java.util.UUID;

public record GalleryImagePayload(
        UUID id,
        String filePath,
        String medPath,
        String thumbPath,
        long size,
        String mimeType,
        String type,
        String visibility,
        Integer displayOrder
) {
    public GalleryImagePayload(
            UUID id,
            String filePath,
            String medPath,
            String thumbPath,
            long size,
            String mimeType,
            String type,
            String visibility) {
        this(id, filePath, medPath, thumbPath, size, mimeType, type, visibility, null);
    }
}
