package com.compadres.users.dto;

import lombok.Builder;

@Builder
public record UserIdResponse(
        String id
) {
}
