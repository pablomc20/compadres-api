package com.compadres.projects.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record ProjectUserResponse(
        UUID projectId,
        String title,
        LocalDate startDate,
        LocalDate estimatedCompletionDate,
        LocalDate actualCompletionDate,
        LocalDateTime lastStatusDate,
        Integer daysRemaining,
        String clientName,
        String phone,
        String status,
        UUID userId
) {
}
