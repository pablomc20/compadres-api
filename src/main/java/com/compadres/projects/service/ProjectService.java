package com.compadres.projects.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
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
import com.compadres.projects.dto.ProjectStatusResponse;
import com.compadres.projects.dto.ProjectUserResponse;
import com.compadres.projects.dto.PublicProjectPageResponse;
import com.compadres.projects.dto.PublicProjectResponse;
import com.compadres.projects.dto.StatusPayload;
import com.compadres.projects.dto.UserPayload;
import com.compadres.projects.model.PaymentType;
import com.compadres.projects.model.ProjectStatus;
import com.compadres.projects.model.ProjectUserFilterType;
import com.compadres.projects.repository.ProjectRepository;
import com.compadres.projects.repository.ProjectStatusRepository;
import com.compadres.projects.repository.ProjectUserRepository;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectStatusRepository projectStatusRepository;
    private final ProjectUserRepository projectUserRepository;

    @Transactional
    public CreateProjectResponse createProject(CreateProjectRequest request) {
        boolean hasContract = request.contract() != null;
        String status = "NOT_APPLIED";
        if (request.actualCompletionDate() != null || !hasContract) {
            status = "DELIVERED";
        }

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
            projectStatusRepository.createStatusLog(projectId, "NOT_APPLIED", request.employee());
        } else {
            projectStatusRepository.createStatusLog(projectId, "DELIVERED", request.client());
        }

        if (request.payments() != null && !request.payments().isEmpty()) {
            for (PaymentPayload payment : request.payments()) {
                projectRepository.createPayment(projectId, payment);
            }
        }

        log.info("Proyecto creado exitosamente con ID: {}", projectId);
        return new CreateProjectResponse(projectId.toString());
    }

    public ProjectDetailsResponse getProjectDetails(UUID projectId) {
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

    public ProjectStatusResponse getStatus(UUID projectId) {
        String status = projectStatusRepository.getStatusById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proyecto con ID: " + projectId));
        return new ProjectStatusResponse(status);
    }

    @Transactional
    public void changeStatus(ChangeStatusProjectRequest request) {
        String currentStatusStr = projectStatusRepository.getStatusById(request.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proyecto con ID: " + request.projectId()));

        ProjectStatus currentStatus = ProjectStatus.fromValue(currentStatusStr);

        if (!currentStatus.getRequiredImageType().isEmpty()) {
            if (request.imagesIds() == null || request.imagesIds().isEmpty()) {
                throw new DataValidationException(
                        "Se requieren identificadores de imagen (" + currentStatus.getRequiredImageType() + ") para avanzar del estado " + currentStatus.getValue()
                );
            }
            projectRepository.addProjectImages(request.projectId(), request.imagesIds(), currentStatus.getRequiredImageType(), "PRIVATE");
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

        log.info("Estatus de proyecto {} actualizado de {} a {}", request.projectId(), currentStatus.getValue(), nextStatus);
    }

    public List<DetailsClientResponse> getDetailsClient(UUID employeeId) {
        return projectRepository.getDetailsClient(employeeId);
    }

    public List<ProjectUserResponse> getProjectsForEmployee(UUID employeeId, String typeStr) {
        ProjectUserFilterType filterType = ProjectUserFilterType.fromValue(typeStr);
        return projectUserRepository.findProjectsByEmployee(employeeId, filterType);
    }

    public List<ProjectUserResponse> getProjectsForClient(UUID clientId, String typeStr) {
        ProjectUserFilterType filterType = ProjectUserFilterType.fromValue(typeStr);
        return projectUserRepository.findProjectsByClient(clientId, filterType);
    }

    public PublicProjectPageResponse getPublicProjects(int page, int size) {
        long total = projectRepository.countPublicProjects();
        long offset = (long) page * size;
        List<PublicProjectResponse> content = projectRepository.getPublicProjects(size, offset);
        int totalPages = size > 0 ? (int) Math.ceil((double) total / size) : 0;
        return new PublicProjectPageResponse(content, page, size, total, totalPages);
    }

    public void attachProjectImage(ProjectImageRequest request) {
        String type = request.type() != null ? request.type() : "INITIAL";
        String visibility = request.visibility() != null ? request.visibility() : "PUBLIC";
        projectRepository.attachProjectImage(request.projectId(), request.imageId(), type, visibility);
    }

    public List<ProjectImageResponse> getProjectImages(UUID projectId, String type) {
        return projectRepository.getProjectImages(projectId, type);
    }
}
