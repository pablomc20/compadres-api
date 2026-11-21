package com.compadres.contracts.dto;

import java.math.BigDecimal;
import jakarta.validation.constraints.Pattern;

public record PatchContractRequest(
        @Pattern(regexp = "(?i)^\\s*(DRAFT|SENT|SIGNED|CANCELLED)\\s*$",
                message = "status debe ser DRAFT, SENT, SIGNED o CANCELLED")
        String status,
        String fileUrl,
        BigDecimal finalAmount,
        Integer numberPayments,
        String description,
        Boolean signed
) {
}
