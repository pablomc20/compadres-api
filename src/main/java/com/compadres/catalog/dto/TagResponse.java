package com.compadres.catalog.dto;

import lombok.Builder;

@Builder
public record TagResponse(
        String idTag,
        String name,
        String slug
) {
}
