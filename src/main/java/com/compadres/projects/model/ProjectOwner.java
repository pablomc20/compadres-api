package com.compadres.projects.model;

import java.util.UUID;

/**
 * Titulares de un proyecto: el cliente que lo contrató y el empleado asignado.
 *
 * @param clientId   usuario cliente del proyecto
 * @param employeeId usuario del personal asignado al proyecto
 */
public record ProjectOwner(UUID clientId, UUID employeeId) {
}
