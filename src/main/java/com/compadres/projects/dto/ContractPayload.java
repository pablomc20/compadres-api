package com.compadres.projects.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record ContractPayload(
        UUID contractId,
        BigDecimal budget,
        Integer numberPayment,
        Integer numberPaymentPaid,
        String description,
        String status,
        String fileUrl
) {
    public ContractPayload withBudget(BigDecimal newBudget) {
        return new ContractPayload(
                this.contractId,
                newBudget,
                this.numberPayment,
                this.numberPaymentPaid,
                this.description,
                this.status,
                this.fileUrl
        );
    }
}
