package com.compadres.projects.model;

import java.util.Arrays;

public enum ProjectUserFilterType {
    IN_COURSE,
    NEW,
    FINISHED;

    public static ProjectUserFilterType fromValue(String value) {
        if (value == null) {
            throw new IllegalArgumentException("El tipo de filtro no puede ser nulo");
        }
        return Arrays.stream(values())
                .filter(t -> t.name().equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Tipo de filtro de proyecto no válido: " + value));
    }
}
