package com.compadres.catalog.dto;

import lombok.Builder;

@Builder
public record CategoryResponse(
        String idCategory,
        String name,
        String slug
) {
}
