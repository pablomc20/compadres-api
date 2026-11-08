package com.compadres.auth.dto;

public record SendOtpResponse(
        String message,
        int expiresInMinutes
) {
}
