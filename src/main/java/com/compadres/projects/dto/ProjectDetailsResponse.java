package com.compadres.projects.dto;

import java.util.List;

public record ProjectDetailsResponse(
        ProjectPayload project,
        ContractPayload contract,
        List<PaymentPayload> payments,
        List<StatusPayload> statusHistory,
        List<UserPayload> users
) {
}
