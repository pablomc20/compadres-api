package com.compadres.projects.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.compadres.projects.dto.ChangeStatusProjectRequest;
import com.compadres.projects.dto.ContractPayload;
import com.compadres.projects.dto.CreateProjectRequest;
import com.compadres.projects.dto.CreateProjectResponse;
import com.compadres.projects.dto.DetailsClientResponse;
import com.compadres.projects.dto.PaymentPayload;
import com.compadres.projects.dto.ProjectDetailsResponse;
import com.compadres.projects.dto.ProjectImageRequest;
import com.compadres.projects.dto.ProjectImageResponse;
import com.compadres.projects.dto.ProjectPayload;
import com.compadres.projects.dto.ProjectPortfolioVisibilityRequest;
import com.compadres.projects.dto.ProjectPortfolioVisibilityResponse;
import com.compadres.projects.dto.ProjectStatusInfo;
import com.compadres.projects.dto.ProjectStatusResponse;
import com.compadres.projects.dto.ProjectUserResponse;
import com.compadres.projects.dto.PublicProjectPageResponse;
import com.compadres.projects.dto.PublicProjectResponse;
import com.compadres.projects.dto.ReorderPortfolioImagesRequest;
import com.compadres.projects.dto.StatusPayload;
import com.compadres.projects.dto.UserPayload;
import com.compadres.projects.model.ImageType;
import com.compadres.projects.model.ImageVisibility;
import com.compadres.projects.model.PaymentType;
import com.compadres.projects.model.ProjectOwner;
import com.compadres.projects.model.ProjectStatus;
import com.compadres.projects.model.ProjectUserFilterType;
import com.compadres.projects.repository.ProjectRepository;
import com.compadres.projects.repository.ProjectStatusRepository;
import com.compadres.projects.repository.ProjectUserRepository;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.ForbiddenException;
import com.compadres.shared.exception.ResourceNotFoundException;
import com.compadres.shared.mail.MailService;
import com.compadres.shared.security.UserAccessGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectStatusRepository projectStatusRepository;
    private final ProjectUserRepository projectUserRepository;
    private final UserAccessGuard userAccessGuard;
    private final MailService mailService;

    /**
     * Alta de proyectos: exclusiva del personal, que es quien asigna cliente y empleado.
     */
    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public CreateProjectResponse createProject(CreateProjectRequest request) {
        boolean hasContract = request.contract() != null;
        boolean isHistoricalDelivered = request.actualCompletionDate() != null;
        String status = isHistoricalDelivered ? "DELIVERED" : "NOT_APPLIED";

        BigDecimal budget = BigDecimal.ZERO;
        if (request.contract() != null && request.contract().budget() != null && request.contract().budget().compareTo(BigDecimal.ZERO) > 0) {
            budget = request.contract().budget();
        } else if (request.payments() != null && !request.payments().isEmpty()) {
            for (PaymentPayload payment : request.payments()) {
                if (payment.amount() != null) {
                    budget = budget.add(payment.amount());
                }
            }
        }

        UUID projectId = projectRepository.createProject(request, status, budget);

        projectRepository.addProjectMaterials(projectId, request.materials());
        projectRepository.addProjectColors(projectId, request.colors());
        projectRepository.addProjectChapes(projectId, request.chapes());
        projectRepository.addProjectImages(projectId, request.images(), "INITIAL", "PRIVATE");

        if (hasContract) {
            ContractPayload contractWithBudget = request.contract().withBudget(budget);
            projectRepository.createContract(projectId, contractWithBudget, budget);
        }

        if (isHistoricalDelivered) {
            projectStatusRepository.createStatusLog(projectId, "DELIVERED", request.client());
        } else {
            projectStatusRepository.createStatusLog(projectId, "NOT_APPLIED", request.employee());
        }

        if (request.payments() != null && !request.payments().isEmpty()) {
            for (PaymentPayload payment : request.payments()) {
                projectRepository.createPayment(projectId, payment);
            }
        }

        log.info("Proyecto creado exitosamente con ID: {}", projectId);
        return new CreateProjectResponse(projectId.toString());
    }

    /**
     * Detalle completo del proyecto (incluye contrato, pagos e historial): solo el personal
     * y los participantes del proyecto.
     */
    public ProjectDetailsResponse getProjectDetails(UUID projectId) {
        requireProjectAccess(projectId);

        ProjectPayload project = projectRepository.getProjectDetails(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proyecto con ID: " + projectId));

        ContractPayload contract = projectRepository.getContractByProjectId(projectId).orElse(null);

        List<PaymentPayload> payments = projectRepository.getPaymentsByProjectId(projectId).stream()
                .sorted(Comparator.comparingInt(p -> PaymentType.fromValue(p.type()).getOrder()))
                .toList();

        List<StatusPayload> statusHistory = projectStatusRepository.getStatusHistory(projectId);
        List<UserPayload> users = projectRepository.getUsersByProjectId(projectId);

        return new ProjectDetailsResponse(project, contract, payments, statusHistory, users);
    }

    /**
     * Detalle público del proyecto: incluye catálogo, galería e historial de estatus,
     * pero sin contrato, sin pagos y sin datos de los usuarios.
     * Es lo único que puede consultarse sin token.
     */
    public PublicProjectResponse getPublicProjectDetails(UUID projectId) {
        PublicProjectResponse project = projectRepository.findPublicProject(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proyecto con ID: " + projectId));
        List<StatusPayload> statusHistory = projectStatusRepository.getStatusHistory(projectId);
        return project.withStatusHistory(statusHistory);
    }

    public ProjectStatusResponse getStatus(UUID projectId) {
        requireProjectAccess(projectId);
        String status = projectStatusRepository.getStatusById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proyecto con ID: " + projectId));
        return new ProjectStatusResponse(status);
    }

    /**
     * Avance de la máquina de estados: exclusiva del personal.
     */
    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public void changeStatus(ChangeStatusProjectRequest request) {
        ProjectStatusInfo statusInfo = projectStatusRepository.getStatusInfoById(request.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proyecto con ID: " + request.projectId()));

        ProjectStatus currentStatus = ProjectStatus.fromValue(statusInfo.status());

        if (currentStatus == ProjectStatus.DELIVERED && statusInfo.actualCompletionDate() != null) {
            throw new DataValidationException(
                    "No se puede cambiar el estatus de un proyecto ya entregado"
            );
        }

        if (!currentStatus.getRequiredImageType().isEmpty()) {
            if (request.imagesIds() == null || request.imagesIds().isEmpty()) {
                throw new DataValidationException(
                        "Se requieren identificadores de imagen (" + currentStatus.getRequiredImageType() + ") para avanzar del estado " + currentStatus.getValue()
                );
            }
            // La evidencia de avance debe ser visible para el cliente participante,
            // pero no formar parte del portafolio público.
            projectRepository.addProjectImages(request.projectId(), request.imagesIds(), currentStatus.getRequiredImageType(), "CLIENT");
        }

        String nextStatus = currentStatus.getNextStatus();
        boolean isDelivered = false;
        if (nextStatus.isEmpty() && currentStatus == ProjectStatus.DELIVERED) {
            nextStatus = currentStatus.getValue();
            isDelivered = true;
        } else if ("DELIVERED".equalsIgnoreCase(nextStatus)) {
            isDelivered = true;
        }

        projectStatusRepository.updateStatus(request.projectId(), nextStatus, isDelivered);
        projectStatusRepository.createStatusLog(request.projectId(), nextStatus, request.userId());

        UUID clientUserId = projectStatusRepository.getClientByProjectId(request.projectId()).orElse(request.userId());
        projectStatusRepository.createNotification(
                request.projectId(),
                clientUserId,
                "NEW_STATUS",
                currentStatus.getStatusMessage()
        );

        final String effectiveNextStatus = nextStatus;
        boolean hasPhotos = request.imagesIds() != null && !request.imagesIds().isEmpty();
        boolean isTargetStatus = "FINISHED".equalsIgnoreCase(effectiveNextStatus) || "DELIVERED".equalsIgnoreCase(effectiveNextStatus);

        if (isTargetStatus && hasPhotos) {
            projectStatusRepository.getClientNotificationDetails(request.projectId())
                    .ifPresent(clientInfo -> {
                        if (clientInfo.emailVerified() && clientInfo.clientEmail() != null && !clientInfo.clientEmail().isBlank()) {
                            String displayStatus = "FINISHED".equalsIgnoreCase(effectiveNextStatus) ? "Listo para entrega" : "Entregado";
                            mailService.sendProjectStatusNotification(
                                    clientInfo.clientEmail(),
                                    clientInfo.clientName(),
                                    clientInfo.projectTitle(),
                                    displayStatus,
                                    currentStatus.getStatusMessage()
                            );
                            log.info("Notificación por correo de avance de proyecto enviada a {}", clientInfo.clientEmail());
                        } else {
                            log.info("Se omite el envío de correo para el cliente {} porque su correo no está verificado", clientInfo.clientId());
                        }
                    });
        }

        log.info("Estatus de proyecto {} actualizado de {} a {}", request.projectId(), currentStatus.getValue(), nextStatus);
    }

    /**
     * Proyectos a cargo de un empleado con su cliente: exclusivo del personal.
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<DetailsClientResponse> getDetailsClient(UUID employeeId) {
        return projectRepository.getDetailsClient(employeeId);
    }

    /**
     * Proyectos de un empleado: el propio empleado o cualquier miembro del personal.
     */
    public List<ProjectUserResponse> getProjectsForEmployee(UUID employeeId, String typeStr) {
        userAccessGuard.requireEmployeeOrOwner(
                employeeId,
                "No cuenta con los permisos necesarios para consultar los proyectos de otro empleado.");
        ProjectUserFilterType filterType = ProjectUserFilterType.fromValue(typeStr);
        return projectUserRepository.findProjectsByEmployee(employeeId, filterType);
    }

    /**
     * Proyectos de un cliente: el propio cliente o cualquier miembro del personal.
     */
    public List<ProjectUserResponse> getProjectsForClient(UUID clientId, String typeStr) {
        userAccessGuard.requireEmployeeOrOwner(
                clientId,
                "No cuenta con los permisos necesarios para consultar los proyectos de otro cliente.");
        ProjectUserFilterType filterType = ProjectUserFilterType.fromValue(typeStr);
        return projectUserRepository.findProjectsByClient(clientId, filterType);
    }

    private static final int MAX_PUBLIC_PAGE_SIZE = 50;

    public PublicProjectPageResponse getPublicProjects(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 10 : Math.min(size, MAX_PUBLIC_PAGE_SIZE);
        long total = projectRepository.countPublicProjects();
        long offset = (long) safePage * safeSize;
        List<PublicProjectResponse> content = projectRepository.getPublicProjects(safeSize, offset);
        int totalPages = (int) Math.ceil((double) total / safeSize);
        return new PublicProjectPageResponse(content, safePage, safeSize, total, totalPages);
    }

    /**
     * El personal decide si un proyecto puede aparecer en el portafolio público.
     * El filtro público también exige que el proyecto esté en estado DELIVERED.
     */
    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ProjectPortfolioVisibilityResponse updatePortfolioVisibility(
            UUID projectId,
            ProjectPortfolioVisibilityRequest request) {
        return projectRepository.updatePortfolioVisibility(projectId, request.visibleInPortfolio())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proyecto con ID: " + projectId));
    }

    /**
     * Adjuntar una imagen al proyecto: exclusivo del personal.
     * <p>
     * Sin visibilidad explícita la imagen queda {@code PRIVATE} (solo el personal la ve);
     * el catálogo público solo muestra las marcadas como {@code PUBLIC}.
     * Si la imagen es de tipo {@code PORTAFOLIO}, se le asigna automáticamente la siguiente
     * posición disponible (1, 2, 3...) según el orden de vinculación.
     */
    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public void attachProjectImage(ProjectImageRequest request) {
        String type = ImageType.fromValue(request.type()).name();
        String visibility = ImageVisibility.fromValue(request.visibility()).name();
        projectRepository.attachProjectImage(request.projectId(), request.imageId(), type, visibility);
    }

    /**
     * Reordena las imágenes de tipo {@code PORTAFOLIO} de un proyecto: exclusivo del personal.
     * La imagen que quede en la posición 1 se utiliza como portada del proyecto.
     */
    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<ProjectImageResponse> reorderPortfolioImages(
            UUID projectId,
            ReorderPortfolioImagesRequest request) {
        projectRepository.findProjectOwner(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proyecto con ID: " + projectId));

        List<UUID> requestedIds = request.imageIds();
        if (requestedIds == null || requestedIds.isEmpty()) {
            throw new DataValidationException("La lista de imágenes a ordenar no puede estar vacía");
        }

        Set<UUID> requestedSet = new HashSet<>(requestedIds);
        if (requestedSet.size() != requestedIds.size()) {
            throw new DataValidationException("La lista de imágenes contiene identificadores duplicados");
        }

        List<UUID> existingPortfolioIds = projectRepository.findPortfolioImageIds(projectId);
        Set<UUID> existingSet = new HashSet<>(existingPortfolioIds);

        if (existingPortfolioIds.size() != requestedIds.size() || !existingSet.equals(requestedSet)) {
            throw new DataValidationException(
                    "La lista de imágenes debe contener exactamente todas las imágenes de tipo PORTAFOLIO vinculadas al proyecto");
        }

        projectRepository.updatePortfolioImagesOrder(projectId, requestedIds);
        return projectRepository.getProjectImages(projectId, ImageType.PORTAFOLIO.name(), true);
    }

    /**
     * Imágenes del proyecto: el personal ve todas; el cliente ve las de visibilidad
     * {@code CLIENT} y {@code PUBLIC}, nunca las {@code PRIVATE}.
     */
    public List<ProjectImageResponse> getProjectImages(UUID projectId, String type) {
        requireProjectAccess(projectId);
        return projectRepository.getProjectImages(projectId, type, userAccessGuard.isEmployee());
    }

    /**
     * El personal puede ver cualquier proyecto; el resto solo si participa en él
     * (como cliente o como empleado asignado).
     */
    private void requireProjectAccess(UUID projectId) {
        if (userAccessGuard.isEmployee()) {
            return;
        }

        ProjectOwner owner = projectRepository.findProjectOwner(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proyecto con ID: " + projectId));

        if (userAccessGuard.isOwner(owner.clientId()) || userAccessGuard.isOwner(owner.employeeId())) {
            return;
        }

        throw new ForbiddenException(
                "No cuenta con los permisos necesarios para consultar este proyecto.");
    }
}
