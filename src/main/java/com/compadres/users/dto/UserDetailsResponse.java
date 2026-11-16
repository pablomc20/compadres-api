package com.compadres.users.dto;

import lombok.Builder;

@Builder
public record UserDetailsResponse(
        String email,
        String phone,
        String legalRepresentative,
        String taxId,
        String personType,
        String legalName,
        String urlImage,
        String signatureUrl
) {
}
