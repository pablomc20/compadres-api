package com.compadres.projects.model;

import java.util.Arrays;

public enum ProjectStatus {
    NOT_APPLIED("NOT_APPLIED", "DESIGNED", "Se ha iniciado el proceso de diseño del proyecto", ""),
    DESIGNED("DESIGNED", "ACQUIRED", "Estamos en proceso de adquisición de materiales para el proyecto", ""),
    ACQUIRED("ACQUIRED", "CUT", "Se están realizando todos los cortes de madera", ""),
    CUT("CUT", "ASSEMBLED", "El proyecto está en proceso de ensamblaje", ""),
    ASSEMBLED("ASSEMBLED", "FINISHED", "El proyecto ha sido ensamblado", "PROGRESS"),
    FINISHED("FINISHED", "DELIVERED", "El mueble está listo para ser entregado / instalado", "FINAL"),
    DELIVERED("DELIVERED", "", "Tu mueble ha sido entregado / instalado", ""),
    REPAIRED("REPAIRED", "", "El mueble ha sido reparado", "");

    private final String value;
    private final String nextStatus;
    private final String statusMessage;
    private final String requiredImageType;

    ProjectStatus(String value, String nextStatus, String statusMessage, String requiredImageType) {
        this.value = value;
        this.nextStatus = nextStatus;
        this.statusMessage = statusMessage;
        this.requiredImageType = requiredImageType;
    }

    public String getValue() {
        return value;
    }

    public String getNextStatus() {
        return nextStatus;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public String getRequiredImageType() {
        return requiredImageType;
    }

    public static ProjectStatus fromValue(String value) {
        if (value == null) {
            throw new IllegalArgumentException("El estatus no puede ser nulo");
        }
        return Arrays.stream(values())
                .filter(s -> s.value.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Estatus de proyecto inválido: " + value));
    }
}
