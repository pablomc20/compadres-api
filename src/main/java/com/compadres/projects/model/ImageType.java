package com.compadres.projects.model;

import java.util.Arrays;

public enum ImageType {
    INITIAL,
    PROGRESS,
    FINAL,
    PORTAFOLIO,
    GARANTY,
    SIGNED;

    public static ImageType fromValue(String value) {
        if (value == null) {
            return INITIAL;
        }
        return Arrays.stream(values())
                .filter(t -> t.name().equalsIgnoreCase(value))
                .findFirst()
                .orElse(INITIAL);
    }
}
