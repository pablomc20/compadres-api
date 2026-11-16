package com.compadres.users.dto;

import lombok.Builder;

@Builder
public record UserClientResponse(
        String id,
        String name,
        String signatureUrl,
        String email,
        String phone
) {
}
