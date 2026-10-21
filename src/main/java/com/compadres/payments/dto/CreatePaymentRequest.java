package com.compadres.payments.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreatePaymentRequest(
        UUID idProject,
        UUID idContract,
        @NotNull(message = "El tipo de pago es obligatorio")
        String type,
        @NotNull(message = "El monto es obligatorio")
        @Positive(message = "El monto debe ser mayor a 0")
        BigDecimal amount,
        LocalDate paymentDate,
        Boolean isPaid
) {
}
