package com.compadres.media.dto;

import java.util.UUID;

public record ImageResponse(
        UUID id,
        String filename,
        String ext,
        long size,
        String mimeType,
        String filePath,
        String medPath,
        String thumbPath,
        String createdAt
) {
}
