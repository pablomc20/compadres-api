package com.compadres.projects.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.compadres.projects.dto.PublicProjectPageResponse;
import com.compadres.projects.dto.PublicProjectResponse;
import com.compadres.projects.dto.StatusPayload;
import com.compadres.projects.service.ProjectService;
import com.compadres.shared.exception.GlobalExceptionHandler;
import com.compadres.shared.security.JwtAuthenticationFilter;
import com.compadres.shared.security.JwtService;
import com.compadres.shared.security.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * El catálogo público sigue siendo accesible sin token, pero el detalle público
 * NO debe exponer contrato, pagos ni datos de los usuarios: para eso está
 * el endpoint autenticado {@code GET /projects/{projectId}/details}.
 */
@WebMvcTest(controllers = PublicProjectController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class PublicProjectControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectService projectService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private AuthenticationManager authenticationManager;

    @MockitoBean
    private org.springframework.cache.CacheManager cacheManager;

    @Test
    @DisplayName("GET /public/projectlist sin token debe retornar 200 OK")
    void shouldAllowPublicProjectListWithoutToken() throws Exception {
        when(projectService.getPublicProjects(any(int.class), any(int.class)))
                .thenReturn(new PublicProjectPageResponse(List.of(), 0, 10, 0L, 0));

        mockMvc.perform(get("/public/projectlist"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /public/project/{id} sin token retorna el detalle público saneado con statusHistory")
    void shouldExposeOnlyPublicDataWithoutToken() throws Exception {
        UUID projectId = UUID.randomUUID();
        when(projectService.getPublicProjectDetails(projectId)).thenReturn(new PublicProjectResponse(
                projectId,
                "Cocina de madera",
                "Minimalista",
                "3x2 m",
                "Cocinas",
                "DELIVERED",
                "Roble",
                "Natural",
                "MDF",
                "Isla central",
                LocalDate.now(),
                LocalDate.now().plusDays(30),
                LocalDate.now().plusDays(60),
                List.of(),
                List.of(new StatusPayload("DELIVERED", LocalDateTime.of(2026, 11, 10, 15, 30, 0)))));

        mockMvc.perform(get("/public/project/{id}", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Cocina de madera"))
                .andExpect(jsonPath("$.statusHistory").isArray())
                .andExpect(jsonPath("$.statusHistory[0].currentStatus").value("DELIVERED"))
                .andExpect(jsonPath("$.statusHistory[0].dateChanged").value("2026-11-10T15:30:00"))
                .andExpect(jsonPath("$.contract").doesNotExist())
                .andExpect(jsonPath("$.payments").doesNotExist())
                .andExpect(jsonPath("$.users").doesNotExist());

        verify(projectService, never()).getProjectDetails(any());
    }
}
