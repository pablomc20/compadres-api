package com.compadres.projects.controller;

import java.util.List;
import java.util.UUID;

import com.compadres.projects.dto.ProjectImageRequest;
import com.compadres.projects.dto.ProjectImageResponse;
import com.compadres.projects.dto.ReorderPortfolioImagesRequest;
import com.compadres.projects.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects/images")
@RequiredArgsConstructor
public class ProjectImageController {

    private final ProjectService projectService;

    @GetMapping("/{projectId}")
    public ResponseEntity<List<ProjectImageResponse>> getProjectImages(
            @PathVariable UUID projectId,
            @RequestParam(value = "type", required = false) String type) {
        return ResponseEntity.ok(projectService.getProjectImages(projectId, type));
    }

    @PostMapping
    public ResponseEntity<List<ProjectImageResponse>> getProjectImagesPost(
            @RequestBody ProjectImageRequest request) {
        return ResponseEntity.ok(projectService.getProjectImages(request.projectId(), request.type()));
    }

    @PostMapping("/create")
    public ResponseEntity<Void> createProjectImage(@Valid @RequestBody ProjectImageRequest request) {
        projectService.attachProjectImage(request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{projectId}/portfolio/order")
    public ResponseEntity<List<ProjectImageResponse>> reorderPortfolioImages(
            @PathVariable UUID projectId,
            @Valid @RequestBody ReorderPortfolioImagesRequest request) {
        return ResponseEntity.ok(projectService.reorderPortfolioImages(projectId, request));
    }
}
