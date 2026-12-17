package com.compadres.projects.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.compadres.projects.dto.ChangeStatusProjectRequest;
import com.compadres.projects.dto.ContractPayload;
import com.compadres.projects.dto.CreateProjectRequest;
import com.compadres.projects.dto.CreateProjectResponse;
import com.compadres.projects.dto.ProjectClientNotificationInfo;
import com.compadres.projects.dto.ProjectImageRequest;
import com.compadres.projects.dto.ProjectImageResponse;
import com.compadres.projects.dto.ProjectStatusInfo;
import com.compadres.projects.dto.PublicProjectResponse;
import com.compadres.projects.dto.ReorderPortfolioImagesRequest;
import com.compadres.projects.dto.StatusPayload;
import com.compadres.projects.model.ProjectOwner;
import com.compadres.projects.repository.ProjectRepository;
import com.compadres.projects.repository.ProjectStatusRepository;
import com.compadres.projects.repository.ProjectUserRepository;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.ResourceNotFoundException;
import com.compadres.shared.mail.MailService;
import com.compadres.shared.security.UserAccessGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectStatusRepository projectStatusRepository;

    @Mock
    private ProjectUserRepository projectUserRepository;

    @Mock
    private UserAccessGuard userAccessGuard;

    @Mock
    private MailService mailService;

    @InjectMocks
    private ProjectService projectService;

    private UUID projectId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID();
        userId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Debe lanzar DataValidationException al intentar cambiar de estatus si el proyecto ya está en DELIVERED y tiene actual_completion_date")
    void changeStatus_whenDeliveredAndHasActualCompletionDate_throwsDataValidationException() {
        when(projectStatusRepository.getStatusInfoById(projectId))
                .thenReturn(Optional.of(new ProjectStatusInfo("DELIVERED", LocalDate.of(2026, 5, 1))));

        ChangeStatusProjectRequest request = new ChangeStatusProjectRequest(projectId, userId, List.of());

        assertThatThrownBy(() -> projectService.changeStatus(request))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("No se puede cambiar el estatus de un proyecto ya entregado");

        verify(projectStatusRepository, never()).updateStatus(any(), any(), any(Boolean.class));
        verify(projectStatusRepository, never()).createStatusLog(any(), any(), any());
    }

    @Test
    @DisplayName("Permite cambiar/mantener estatus si está en DELIVERED pero actual_completion_date es nula")
    void changeStatus_whenDeliveredAndActualCompletionDateIsNull_allowsUpdate() {
        when(projectStatusRepository.getStatusInfoById(projectId))
                .thenReturn(Optional.of(new ProjectStatusInfo("DELIVERED", null)));
        when(projectStatusRepository.getClientByProjectId(projectId))
                .thenReturn(Optional.of(userId));

        ChangeStatusProjectRequest request = new ChangeStatusProjectRequest(projectId, userId, List.of());

        assertThatCode(() -> projectService.changeStatus(request))
                .doesNotThrowAnyException();

        verify(projectStatusRepository).updateStatus(projectId, "DELIVERED", true);
        verify(projectStatusRepository).createStatusLog(projectId, "DELIVERED", userId);
    }

    @Test
    @DisplayName("Avanza de FINISHED a DELIVERED exitosamente cuando se proveen las imágenes requeridas")
    void changeStatus_whenFinished_transitionsToDelivered() {
        UUID imageId = UUID.randomUUID();
        when(projectStatusRepository.getStatusInfoById(projectId))
                .thenReturn(Optional.of(new ProjectStatusInfo("FINISHED", LocalDate.of(2026, 6, 1))));
        when(projectStatusRepository.getClientByProjectId(projectId))
                .thenReturn(Optional.of(userId));
        when(projectStatusRepository.getClientNotificationDetails(projectId))
                .thenReturn(Optional.of(new ProjectClientNotificationInfo(userId, "Juan Pérez", "juan@correo.com", true, "Mesa Comedor")));

        ChangeStatusProjectRequest request = new ChangeStatusProjectRequest(projectId, userId, List.of(imageId));

        assertThatCode(() -> projectService.changeStatus(request))
                .doesNotThrowAnyException();

        verify(projectRepository).addProjectImages(projectId, List.of(imageId), "FINAL", "CLIENT");
        verify(projectStatusRepository).updateStatus(projectId, "DELIVERED", true);
        verify(projectStatusRepository).createStatusLog(projectId, "DELIVERED", userId);
        verify(mailService).sendProjectStatusNotification(eq("juan@correo.com"), eq("Juan Pérez"), eq("Mesa Comedor"), eq("Entregado"), anyString());
    }

    @Test
    @DisplayName("No envía correo en DELIVERED si el cliente no tiene el correo verificado")
    void changeStatus_whenFinishedToDelivered_andClientNotVerified_doesNotSendEmail() {
        UUID imageId = UUID.randomUUID();
        when(projectStatusRepository.getStatusInfoById(projectId))
                .thenReturn(Optional.of(new ProjectStatusInfo("FINISHED", LocalDate.of(2026, 6, 1))));
        when(projectStatusRepository.getClientByProjectId(projectId))
                .thenReturn(Optional.of(userId));
        when(projectStatusRepository.getClientNotificationDetails(projectId))
                .thenReturn(Optional.of(new ProjectClientNotificationInfo(userId, "Juan Pérez", "juan@correo.com", false, "Mesa Comedor")));

        ChangeStatusProjectRequest request = new ChangeStatusProjectRequest(projectId, userId, List.of(imageId));

        assertThatCode(() -> projectService.changeStatus(request))
                .doesNotThrowAnyException();

        verify(projectStatusRepository).updateStatus(projectId, "DELIVERED", true);
        verify(mailService, never()).sendProjectStatusNotification(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Avanza de ASSEMBLED a FINISHED con fotos y cliente verificado envía correo")
    void changeStatus_whenAssembledToFinished_withPhotosAndVerifiedClient_sendsEmail() {
        UUID imageId = UUID.randomUUID();
        when(projectStatusRepository.getStatusInfoById(projectId))
                .thenReturn(Optional.of(new ProjectStatusInfo("ASSEMBLED", null)));
        when(projectStatusRepository.getClientByProjectId(projectId))
                .thenReturn(Optional.of(userId));
        when(projectStatusRepository.getClientNotificationDetails(projectId))
                .thenReturn(Optional.of(new ProjectClientNotificationInfo(userId, "Carlos López", "carlos@correo.com", true, "Cocina Integral")));

        ChangeStatusProjectRequest request = new ChangeStatusProjectRequest(projectId, userId, List.of(imageId));

        assertThatCode(() -> projectService.changeStatus(request))
                .doesNotThrowAnyException();

        verify(projectRepository).addProjectImages(projectId, List.of(imageId), "PROGRESS", "CLIENT");
        verify(projectStatusRepository).updateStatus(projectId, "FINISHED", false);
        verify(mailService).sendProjectStatusNotification(eq("carlos@correo.com"), eq("Carlos López"), eq("Cocina Integral"), eq("Listo para entrega"), anyString());
    }

    @Test
    @DisplayName("Lanza DataValidationException si el estatus exige imágenes y no se proporcionan")
    void changeStatus_whenRequiredImageMissing_throwsDataValidationException() {
        when(projectStatusRepository.getStatusInfoById(projectId))
                .thenReturn(Optional.of(new ProjectStatusInfo("FINISHED", LocalDate.of(2026, 6, 1))));

        ChangeStatusProjectRequest request = new ChangeStatusProjectRequest(projectId, userId, List.of());

        assertThatThrownBy(() -> projectService.changeStatus(request))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("Se requieren identificadores de imagen (FINAL)");

        verify(projectStatusRepository, never()).updateStatus(any(), any(), any(Boolean.class));
    }

    @Test
    @DisplayName("Crea proyecto sin contrato ni fecha real de entrega asignando estatus NOT_APPLIED sin persistir contrato")
    void createProject_withoutContractAndWithoutActualCompletionDate_persistsNotAppliedStatusAndNoContract() {
        UUID categoryId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        UUID employeeId = UUID.randomUUID();
        CreateProjectRequest request = new CreateProjectRequest(
                "Comedor Rústico en Parota",
                "200x100x75",
                "Rústico",
                null,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                null,
                categoryId,
                clientId,
                employeeId,
                null,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of()
        );

        when(projectRepository.createProject(eq(request), eq("NOT_APPLIED"), any()))
                .thenReturn(projectId);

        CreateProjectResponse response = projectService.createProject(request);

        assertThatCode(() -> {}).doesNotThrowAnyException();
        verify(projectRepository).createProject(eq(request), eq("NOT_APPLIED"), any());
        verify(projectRepository, never()).createContract(any(), any(), any());
        verify(projectStatusRepository).createStatusLog(projectId, "NOT_APPLIED", employeeId);
    }

    @Test
    @DisplayName("Crea proyecto histórico con fecha real de entrega asignando estatus DELIVERED y log del cliente")
    void createProject_withActualCompletionDate_persistsDeliveredStatusAndNoContract() {
        UUID categoryId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        UUID employeeId = UUID.randomUUID();
        CreateProjectRequest request = new CreateProjectRequest(
                "Comedor Rústico en Parota",
                "200x100x75",
                "Rústico",
                null,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 11, 28),
                categoryId,
                clientId,
                employeeId,
                null,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of()
        );

        when(projectRepository.createProject(eq(request), eq("DELIVERED"), any()))
                .thenReturn(projectId);

        CreateProjectResponse response = projectService.createProject(request);

        assertThatCode(() -> {}).doesNotThrowAnyException();
        verify(projectRepository).createProject(eq(request), eq("DELIVERED"), any());
        verify(projectRepository, never()).createContract(any(), any(), any());
        verify(projectStatusRepository).createStatusLog(projectId, "DELIVERED", clientId);
    }

    @Test
    @DisplayName("Crea proyecto con contrato exitosamente persistiendo contrato y estatus NOT_APPLIED")
    void createProject_withContract_persistsContractAndNotAppliedStatus() {
        UUID categoryId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        UUID employeeId = UUID.randomUUID();
        ContractPayload contractPayload = new ContractPayload(
                null,
                java.math.BigDecimal.valueOf(15000),
                2,
                0,
                "Contrato comedor",
                "NOT_APPLIED",
                null
        );
        CreateProjectRequest request = new CreateProjectRequest(
                "Comedor Rústico en Parota",
                "200x100x75",
                "Rústico",
                null,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                null,
                categoryId,
                clientId,
                employeeId,
                contractPayload,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of()
        );

        when(projectRepository.createProject(eq(request), eq("NOT_APPLIED"), any()))
                .thenReturn(projectId);

        CreateProjectResponse response = projectService.createProject(request);

        assertThatCode(() -> {}).doesNotThrowAnyException();
        verify(projectRepository).createProject(eq(request), eq("NOT_APPLIED"), any());
        verify(projectRepository).createContract(eq(projectId), any(), any());
        verify(projectStatusRepository).createStatusLog(projectId, "NOT_APPLIED", employeeId);
    }

    @Test
    @DisplayName("getPublicProjectDetails retorna el detalle público incluyendo su historial de estatus")
    void getPublicProjectDetails_whenProjectExists_returnsProjectWithStatusHistory() {
        PublicProjectResponse baseProject = new PublicProjectResponse(
                projectId,
                "Mesa Parota",
                "Industrial",
                "200x100 cm",
                "Mesas",
                "DELIVERED",
                "Patas acero",
                "Natural",
                "Parota",
                "Acabado mate",
                LocalDate.of(2026, 1, 10),
                LocalDate.of(2026, 2, 10),
                LocalDate.of(2026, 2, 8),
                List.of()
        );
        List<StatusPayload> statusHistory = List.of(
                new StatusPayload("DELIVERED", LocalDateTime.of(2026, 2, 8, 14, 0, 0)),
                new StatusPayload("FINISHED", LocalDateTime.of(2026, 2, 5, 11, 30, 0)),
                new StatusPayload("NOT_APPLIED", LocalDateTime.of(2026, 1, 10, 9, 0, 0))
        );

        when(projectRepository.findPublicProject(projectId)).thenReturn(Optional.of(baseProject));
        when(projectStatusRepository.getStatusHistory(projectId)).thenReturn(statusHistory);

        PublicProjectResponse result = projectService.getPublicProjectDetails(projectId);

        assertThat(result).isNotNull();
        assertThat(result.projectId()).isEqualTo(projectId);
        assertThat(result.title()).isEqualTo("Mesa Parota");
        assertThat(result.statusHistory()).hasSize(3);
        assertThat(result.statusHistory().get(0).currentStatus()).isEqualTo("DELIVERED");
        assertThat(result.statusHistory().get(1).currentStatus()).isEqualTo("FINISHED");
        assertThat(result.statusHistory().get(2).currentStatus()).isEqualTo("NOT_APPLIED");

        verify(projectRepository).findPublicProject(projectId);
        verify(projectStatusRepository).getStatusHistory(projectId);
    }

    @Test
    @DisplayName("getPublicProjectDetails lanza ResourceNotFoundException si el proyecto no existe")
    void getPublicProjectDetails_whenProjectNotFound_throwsResourceNotFoundException() {
        when(projectRepository.findPublicProject(projectId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.getPublicProjectDetails(projectId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("No se encontró el proyecto con ID: " + projectId);

        verify(projectRepository).findPublicProject(projectId);
        verify(projectStatusRepository, never()).getStatusHistory(any());
    }

    @Test
    @DisplayName("attachProjectImage delega al repositorio con tipo PORTAFOLIO y visibilidad normalizada")
    void attachProjectImage_whenPortfolioType_callsRepositoryWithNormalizedValues() {
        UUID imageId = UUID.randomUUID();
        ProjectImageRequest request = new ProjectImageRequest(projectId, imageId, "portafolio", "public");

        projectService.attachProjectImage(request);

        verify(projectRepository).attachProjectImage(projectId, imageId, "PORTAFOLIO", "PUBLIC");
    }

    @Test
    @DisplayName("reorderPortfolioImages actualiza el orden cuando la lista coincide con todas las imágenes PORTAFOLIO del proyecto")
    void reorderPortfolioImages_whenValidOrderedList_updatesOrderAndReturnsSortedImages() {
        UUID img1 = UUID.randomUUID();
        UUID img2 = UUID.randomUUID();
        UUID img3 = UUID.randomUUID();

        when(projectRepository.findProjectOwner(projectId))
                .thenReturn(Optional.of(new ProjectOwner(UUID.randomUUID(), UUID.randomUUID())));
        when(projectRepository.findPortfolioImageIds(projectId))
                .thenReturn(List.of(img1, img2, img3));

        List<ProjectImageResponse> expectedOrdered = List.of(
                new ProjectImageResponse(img3, "portada.jpg", ".jpg", "image/jpeg", "PUBLIC", 1),
                new ProjectImageResponse(img1, "lateral.jpg", ".jpg", "image/jpeg", "PUBLIC", 2),
                new ProjectImageResponse(img2, "detalle.jpg", ".jpg", "image/jpeg", "PUBLIC", 3)
        );
        when(projectRepository.getProjectImages(projectId, "PORTAFOLIO", true))
                .thenReturn(expectedOrdered);

        ReorderPortfolioImagesRequest request = new ReorderPortfolioImagesRequest(List.of(img3, img1, img2));

        List<ProjectImageResponse> result = projectService.reorderPortfolioImages(projectId, request);

        assertThat(result).hasSize(3);
        assertThat(result.get(0).imageId()).isEqualTo(img3);
        assertThat(result.get(0).displayOrder()).isEqualTo(1);
        assertThat(result.get(1).imageId()).isEqualTo(img1);
        assertThat(result.get(1).displayOrder()).isEqualTo(2);
        assertThat(result.get(2).imageId()).isEqualTo(img2);
        assertThat(result.get(2).displayOrder()).isEqualTo(3);

        verify(projectRepository).updatePortfolioImagesOrder(projectId, List.of(img3, img1, img2));
        verify(projectRepository).getProjectImages(projectId, "PORTAFOLIO", true);
    }

    @Test
    @DisplayName("reorderPortfolioImages lanza DataValidationException si hay IDs duplicados en la solicitud")
    void reorderPortfolioImages_whenDuplicateIds_throwsDataValidationException() {
        UUID img1 = UUID.randomUUID();
        when(projectRepository.findProjectOwner(projectId))
                .thenReturn(Optional.of(new ProjectOwner(UUID.randomUUID(), UUID.randomUUID())));

        ReorderPortfolioImagesRequest request = new ReorderPortfolioImagesRequest(List.of(img1, img1));

        assertThatThrownBy(() -> projectService.reorderPortfolioImages(projectId, request))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("duplicados");

        verify(projectRepository, never()).updatePortfolioImagesOrder(any(), any());
    }

    @Test
    @DisplayName("reorderPortfolioImages lanza DataValidationException si faltan o sobran imágenes PORTAFOLIO del proyecto")
    void reorderPortfolioImages_whenImageListDoesNotMatchExistingPortfolioImages_throwsDataValidationException() {
        UUID img1 = UUID.randomUUID();
        UUID img2 = UUID.randomUUID();
        UUID foreignImg = UUID.randomUUID();

        when(projectRepository.findProjectOwner(projectId))
                .thenReturn(Optional.of(new ProjectOwner(UUID.randomUUID(), UUID.randomUUID())));
        when(projectRepository.findPortfolioImageIds(projectId))
                .thenReturn(List.of(img1, img2));

        ReorderPortfolioImagesRequest request = new ReorderPortfolioImagesRequest(List.of(img1, foreignImg));

        assertThatThrownBy(() -> projectService.reorderPortfolioImages(projectId, request))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("exactamente todas las imágenes de tipo PORTAFOLIO");

        verify(projectRepository, never()).updatePortfolioImagesOrder(any(), any());
    }

    @Test
    @DisplayName("reorderPortfolioImages lanza ResourceNotFoundException si el proyecto no existe")
    void reorderPortfolioImages_whenProjectNotFound_throwsResourceNotFoundException() {
        when(projectRepository.findProjectOwner(projectId)).thenReturn(Optional.empty());

        ReorderPortfolioImagesRequest request = new ReorderPortfolioImagesRequest(List.of(UUID.randomUUID()));

        assertThatThrownBy(() -> projectService.reorderPortfolioImages(projectId, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("No se encontró el proyecto con ID: " + projectId);

        verify(projectRepository, never()).updatePortfolioImagesOrder(any(), any());
    }
}
