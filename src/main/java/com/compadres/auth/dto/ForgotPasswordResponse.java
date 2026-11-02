package com.compadres.auth.dto;

public record ForgotPasswordResponse(
        String message,
        int expiresInMinutes
) {
}
