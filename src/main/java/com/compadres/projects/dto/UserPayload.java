package com.compadres.projects.dto;

public record UserPayload(
        String userId,
        String email,
        String phone,
        String legalRepresentative
) {
}
