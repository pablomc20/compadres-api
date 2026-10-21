package com.compadres.payments.dto;

import java.time.LocalDate;

public record MarkPaymentPaidRequest(
        Boolean isPaid,
        LocalDate paymentDate
) {
}
