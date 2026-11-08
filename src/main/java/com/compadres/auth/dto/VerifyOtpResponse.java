package com.compadres.auth.dto;

public record VerifyOtpResponse(
        String message,
        boolean emailVerified
) {
}
