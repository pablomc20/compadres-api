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
        String visibility
) {
}
