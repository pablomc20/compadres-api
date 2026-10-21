package com.compadres.catalog.dto;

import lombok.Builder;

@Builder
public record MaterialResponse(
        String idMaterial,
        String name,
        String slug
) {
}
