package com.compadres.projects.dto;

import java.util.UUID;

public record ProjectClientNotificationInfo(
        UUID clientId,
        String clientName,
        String clientEmail,
        boolean emailVerified,
        String projectTitle
) {
}
