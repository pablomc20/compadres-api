package com.compadres.contracts.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ContractRequest(
        @NotNull(message = "El ID del proyecto es obligatorio")
        UUID projectId,
        @NotNull(message = "El monto final es obligatorio")
        @Positive(message = "El monto final debe ser mayor a 0")
        BigDecimal finalAmount,
        @NotNull(message = "El número de pagos es obligatorio")
        @Positive(message = "El número de pagos debe ser al menos 1")
        Integer numberPayments,
        String description,
        String status,
        String fileUrl
) {
}
