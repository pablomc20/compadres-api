package com.compadres.projects.model;

import java.util.Arrays;

public enum ImageVisibility {
    PRIVATE,
    CLIENT,
    PUBLIC;

    public static ImageVisibility fromValue(String value) {
        if (value == null) {
            return PRIVATE;
        }
        return Arrays.stream(values())
                .filter(v -> v.name().equalsIgnoreCase(value))
                .findFirst()
                .orElse(PRIVATE);
    }
}
