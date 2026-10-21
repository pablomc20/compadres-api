package com.compadres.projects.dto;

import java.util.List;

public record PublicProjectPageResponse(
        List<PublicProjectResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
