package com.compadres.catalog.dto;

import lombok.Builder;

@Builder
public record ColorResponse(
        String idColor,
        String name
) {
}
