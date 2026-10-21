package com.compadres.projects.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record PaymentPayload(
        UUID paymentId,
        BigDecimal amount,
        String type,
        LocalDate paymentDate,
        boolean isPaid
) {
}
