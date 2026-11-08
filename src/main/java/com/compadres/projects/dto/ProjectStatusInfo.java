package com.compadres.projects.dto;

import java.time.LocalDate;

public record ProjectStatusInfo(
        String status,
        LocalDate actualCompletionDate
) {
}
