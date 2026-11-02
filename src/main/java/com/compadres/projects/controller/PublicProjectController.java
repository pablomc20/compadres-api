package com.compadres.projects.controller;

import java.util.UUID;

import com.compadres.projects.dto.PublicProjectPageResponse;
import com.compadres.projects.dto.PublicProjectResponse;
import com.compadres.projects.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/public")
@RequiredArgsConstructor
public class PublicProjectController {

    private final ProjectService projectService;

    @GetMapping("/projectlist")
    public ResponseEntity<PublicProjectPageResponse> getPublicProjects(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        return ResponseEntity.ok(projectService.getPublicProjects(page, size));
    }

    /**
     * Detalle público del proyecto: solo datos de catálogo (sin contrato, pagos ni personas).
     */
    @GetMapping("/project/{id}")
    public ResponseEntity<PublicProjectResponse> getPublicProjectDetails(@PathVariable UUID id) {
        return ResponseEntity.ok(projectService.getPublicProjectDetails(id));
    }
}
