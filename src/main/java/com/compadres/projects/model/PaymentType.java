package com.compadres.projects.model;

import java.util.Arrays;

public enum PaymentType {
    FIRST(1),
    SECOND(2),
    FINAL(3);

    private final int order;

    PaymentType(int order) {
        this.order = order;
    }

    public int getOrder() {
        return order;
    }

    public static PaymentType fromValue(String value) {
        if (value == null) {
            return FIRST;
        }
        return Arrays.stream(values())
                .filter(t -> t.name().equalsIgnoreCase(value))
                .findFirst()
                .orElse(FIRST);
    }
}
