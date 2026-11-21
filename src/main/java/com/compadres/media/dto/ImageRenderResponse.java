package com.compadres.media.dto;

import org.springframework.http.MediaType;

public record ImageRenderResponse(
        byte[] data,
        MediaType mediaType,
        boolean publicCacheable
) {

    public ImageRenderResponse(byte[] data, MediaType mediaType) {
        this(data, mediaType, false);
    }
}
