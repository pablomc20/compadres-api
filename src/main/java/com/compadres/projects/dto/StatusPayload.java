package com.compadres.projects.dto;

import java.time.LocalDateTime;

public record StatusPayload(
        String currentStatus,
        LocalDateTime dateChanged
) {
}
