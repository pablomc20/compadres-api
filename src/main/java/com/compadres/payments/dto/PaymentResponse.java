package com.compadres.payments.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PaymentResponse(
        UUID paymentId,
        UUID projectId,
        BigDecimal amount,
        LocalDate paymentDate,
        String type,
        boolean paid,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
