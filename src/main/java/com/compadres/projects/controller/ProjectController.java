package com.compadres.projects.controller;

import java.util.List;
import java.util.UUID;

import com.compadres.projects.dto.ChangeStatusProjectRequest;
import com.compadres.projects.dto.CreateProjectRequest;
import com.compadres.projects.dto.CreateProjectResponse;
import com.compadres.projects.dto.DetailsClientResponse;
import com.compadres.projects.dto.ProjectDetailsResponse;
import com.compadres.projects.dto.ProjectPortfolioVisibilityRequest;
import com.compadres.projects.dto.ProjectPortfolioVisibilityResponse;
import com.compadres.projects.dto.ProjectStatusResponse;
import com.compadres.projects.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @PostMapping
    public ResponseEntity<CreateProjectResponse> createProject(@Valid @RequestBody CreateProjectRequest request) {
        CreateProjectResponse response = projectService.createProject(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{projectId}/details")
    public ResponseEntity<ProjectDetailsResponse> getProjectDetails(@PathVariable UUID projectId) {
        return ResponseEntity.ok(projectService.getProjectDetails(projectId));
    }

    @GetMapping("/status/{projectId}")
    public ResponseEntity<ProjectStatusResponse> getStatus(@PathVariable UUID projectId) {
        return ResponseEntity.ok(projectService.getStatus(projectId));
    }

    @PostMapping("/status")
    public ResponseEntity<Void> changeStatus(@Valid @RequestBody ChangeStatusProjectRequest request) {
        projectService.changeStatus(request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{projectId}/portfolio-visibility")
    public ResponseEntity<ProjectPortfolioVisibilityResponse> updatePortfolioVisibility(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectPortfolioVisibilityRequest request) {
        return ResponseEntity.ok(projectService.updatePortfolioVisibility(projectId, request));
    }

    @GetMapping("/{employeeId}/details-client")
    public ResponseEntity<List<DetailsClientResponse>> getDetailsProjectClient(@PathVariable UUID employeeId) {
        return ResponseEntity.ok(projectService.getDetailsClient(employeeId));
    }
}
