package com.compadres.catalog.dto;

import lombok.Builder;

@Builder
public record ChapeResponse(
        String idChape,
        String name,
        String slug
) {
}
