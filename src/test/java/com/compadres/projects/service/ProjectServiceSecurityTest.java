package com.compadres.projects.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.compadres.projects.dto.ChangeStatusProjectRequest;
import com.compadres.projects.dto.CreateProjectRequest;
import com.compadres.projects.dto.ProjectImageRequest;
import com.compadres.projects.dto.ProjectPayload;
import com.compadres.projects.dto.ReorderPortfolioImagesRequest;
import com.compadres.projects.model.ProjectOwner;
import com.compadres.projects.repository.ProjectRepository;
import com.compadres.projects.repository.ProjectStatusRepository;
import com.compadres.projects.repository.ProjectUserRepository;
import com.compadres.shared.exception.ForbiddenException;
import com.compadres.shared.security.UserAccessGuard;
import com.compadres.shared.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Reglas de acceso a los proyectos:
 * el personal ve cualquier proyecto; el resto solo los proyectos en los que participa.
 */
@ExtendWith(MockitoExtension.class)
class ProjectServiceSecurityTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectStatusRepository projectStatusRepository;

    @Mock
    private ProjectUserRepository projectUserRepository;

    @Spy
    private UserAccessGuard userAccessGuard = new UserAccessGuard();

    @InjectMocks
    private ProjectService projectService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Un CLIENTE no puede consultar el detalle de un proyecto ajeno")
    void clientCannotReadForeignProject() {
        UUID projectId = UUID.randomUUID();
        authenticateAs(clientPrincipal());
        when(projectRepository.findProjectOwner(projectId))
                .thenReturn(Optional.of(new ProjectOwner(UUID.randomUUID(), UUID.randomUUID())));

        assertThatThrownBy(() -> projectService.getProjectDetails(projectId))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("No cuenta con los permisos necesarios");
    }

    @Test
    @DisplayName("Un CLIENTE sí puede consultar el detalle del proyecto que contrató")
    void clientCanReadOwnProject() {
        UUID projectId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        authenticateAs(clientPrincipal(clientId));
        when(projectRepository.findProjectOwner(projectId))
                .thenReturn(Optional.of(new ProjectOwner(clientId, UUID.randomUUID())));
        stubProjectDetails(projectId);

        var response = projectService.getProjectDetails(projectId);

        assertThat(response.project().title()).isEqualTo("Cocina de madera");
    }

    @Test
    @DisplayName("Un CLIENTE puede consultar las imágenes de su propio proyecto")
    void clientCanReadOwnProjectImages() {
        UUID projectId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        authenticateAs(clientPrincipal(clientId));
        when(projectRepository.findProjectOwner(projectId))
                .thenReturn(Optional.of(new ProjectOwner(clientId, UUID.randomUUID())));
        when(projectRepository.getProjectImages(projectId, null, false)).thenReturn(List.of());

        projectService.getProjectImages(projectId, null);

        verify(projectRepository).getProjectImages(projectId, null, false);
    }

    @Test
    @DisplayName("El EMPLOYEE puede consultar el detalle de cualquier proyecto")
    void employeeCanReadAnyProject() {
        UUID projectId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        stubProjectDetails(projectId);

        var response = projectService.getProjectDetails(projectId);

        assertThat(response.project().title()).isEqualTo("Cocina de madera");
        verify(projectRepository, never()).findProjectOwner(projectId);
    }

    @Test
    @DisplayName("Un CLIENTE no puede pedir los proyectos de otro cliente")
    void clientCannotListForeignClientProjects() {
        authenticateAs(clientPrincipal());

        assertThatThrownBy(() -> projectService.getProjectsForClient(UUID.randomUUID(), "NEW"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("No cuenta con los permisos necesarios");
    }

    @Test
    @DisplayName("Un CLIENTE sí puede pedir sus propios proyectos")
    void clientCanListOwnProjects() {
        UUID clientId = UUID.randomUUID();
        authenticateAs(clientPrincipal(clientId));

        projectService.getProjectsForClient(clientId, "NEW");

        verify(projectUserRepository).findProjectsByClient(eq(clientId), any());
    }

    @Test
    @DisplayName("Un CLIENTE no puede pedir los proyectos de otro empleado")
    void clientCannotListForeignEmployeeProjects() {
        authenticateAs(clientPrincipal());

        assertThatThrownBy(() -> projectService.getProjectsForEmployee(UUID.randomUUID(), "NEW"))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("La gestión de proyectos exige el rol EMPLOYEE (anotación @PreAuthorize)")
    void managementOperationsRequireEmployeeRole() throws Exception {
        assertProtected("createProject", CreateProjectRequest.class);
        assertProtected("changeStatus", ChangeStatusProjectRequest.class);
        assertProtected("getDetailsClient", UUID.class);
        assertProtected("attachProjectImage", ProjectImageRequest.class);
        assertProtected("reorderPortfolioImages", UUID.class, ReorderPortfolioImagesRequest.class);
    }

    private void assertProtected(String methodName, Class<?>... parameterTypes) throws Exception {
        Method method = ProjectService.class.getMethod(methodName, parameterTypes);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertThat(preAuthorize)
                .as("ProjectService.%s debe estar protegido con @PreAuthorize", methodName)
                .isNotNull();
        assertThat(preAuthorize.value()).isEqualTo("hasRole('EMPLOYEE')");
    }

    private void stubProjectDetails(UUID projectId) {
        when(projectRepository.getProjectDetails(projectId)).thenReturn(Optional.of(new ProjectPayload(
                projectId.toString(),
                "Cocina de madera",
                "Minimalista",
                "3x2 m",
                "Cocinas",
                "DESIGNED",
                "Roble",
                "Natural",
                "MDF",
                "Isla central",
                null,
                null,
                null)));
        when(projectRepository.getContractByProjectId(projectId)).thenReturn(Optional.empty());
        when(projectRepository.getPaymentsByProjectId(projectId)).thenReturn(List.of());
        when(projectRepository.getUsersByProjectId(projectId)).thenReturn(List.of());
        when(projectStatusRepository.getStatusHistory(projectId)).thenReturn(List.of());
    }

    private void authenticateAs(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private UserPrincipal clientPrincipal() {
        return clientPrincipal(UUID.randomUUID());
    }

    private UserPrincipal clientPrincipal(UUID userId) {
        return new UserPrincipal(
                userId,
                "cliente@compadres.com",
                "secret",
                true,
                "CLIENT",
                UUID.randomUUID(),
                "Cliente Externo",
                "5511111111",
                null,
                false,
                false);
    }

    private UserPrincipal employeePrincipal() {
        return new UserPrincipal(
                UUID.randomUUID(),
                "admin@compadres.com",
                "secret",
                true,
                "EMPLOYEE",
                UUID.randomUUID(),
                "Admin Staff",
                "5599887766",
                null,
                true,
                true);
    }
}
