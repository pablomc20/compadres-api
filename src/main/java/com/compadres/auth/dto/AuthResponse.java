package com.compadres.auth.dto;

import lombok.Builder;

@Builder
public record AuthResponse(
        String id,
        String name,
        String uriImage,
        String role,
        String email,
        String phone,
        String token
) {
}
