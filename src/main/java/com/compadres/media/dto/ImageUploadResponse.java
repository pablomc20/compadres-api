package com.compadres.media.dto;

import java.util.List;
import java.util.UUID;

public record ImageUploadResponse(
        List<UUID> idImages
) {
}
