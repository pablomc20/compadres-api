package com.compadres.projects.dto;

import jakarta.validation.constraints.NotNull;

public record ProjectPortfolioVisibilityRequest(
        @NotNull Boolean visibleInPortfolio
) {
}
