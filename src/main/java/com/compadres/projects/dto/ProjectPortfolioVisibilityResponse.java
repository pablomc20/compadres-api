package com.compadres.projects.dto;

import java.util.UUID;

public record ProjectPortfolioVisibilityResponse(
        UUID projectId,
        String status,
        boolean visibleInPortfolio
) {
}
