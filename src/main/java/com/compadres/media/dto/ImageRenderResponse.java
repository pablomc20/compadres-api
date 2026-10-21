package com.compadres.media.dto;

import org.springframework.http.MediaType;

public record ImageRenderResponse(
        byte[] data,
        MediaType mediaType
) {
}
