package com.compadres.contracts.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ContractResponse(
        UUID contractId,
        UUID projectId,
        String status,
        String fileUrl,
        OffsetDateTime signedAt,
        BigDecimal finalAmount,
        int numberPayments,
        int numberPaymentsPaid,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
