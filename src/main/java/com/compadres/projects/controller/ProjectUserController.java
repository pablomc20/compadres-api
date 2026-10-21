package com.compadres.projects.controller;

import java.util.List;
import java.util.UUID;

import com.compadres.projects.dto.ProjectUserResponse;
import com.compadres.projects.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projectusers")
@RequiredArgsConstructor
public class ProjectUserController {

    private final ProjectService projectService;

    @GetMapping("/employee")
    public ResponseEntity<List<ProjectUserResponse>> getProjectsForEmployee(
            @RequestParam("employeeId") UUID employeeId,
            @RequestParam("type") String type) {
        return ResponseEntity.ok(projectService.getProjectsForEmployee(employeeId, type));
    }

    @GetMapping("/client")
    public ResponseEntity<List<ProjectUserResponse>> getProjectsForClient(
            @RequestParam("clientId") UUID clientId,
            @RequestParam("type") String type) {
        return ResponseEntity.ok(projectService.getProjectsForClient(clientId, type));
    }
}
