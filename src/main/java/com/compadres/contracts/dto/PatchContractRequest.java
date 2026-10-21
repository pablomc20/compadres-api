package com.compadres.contracts.dto;

import java.math.BigDecimal;

public record PatchContractRequest(
        String status,
        String fileUrl,
        BigDecimal finalAmount,
        Integer numberPayments,
        String description,
        Boolean signed
) {
}
