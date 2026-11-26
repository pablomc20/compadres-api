package com.compadres.projects.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import com.compadres.projects.dto.ChangeStatusProjectRequest;
import com.compadres.projects.dto.CreateProjectRequest;
import com.compadres.projects.dto.CreateProjectResponse;
import com.compadres.projects.dto.DetailsClientResponse;
import com.compadres.projects.dto.ProjectImageRequest;
import com.compadres.projects.dto.ProjectImageResponse;
import com.compadres.projects.dto.ProjectStatusResponse;
import com.compadres.projects.dto.ReorderPortfolioImagesRequest;
import com.compadres.projects.service.ProjectService;
import com.compadres.shared.exception.GlobalExceptionHandler;
import com.compadres.shared.security.JwtAuthenticationFilter;
import com.compadres.shared.security.JwtService;
import com.compadres.shared.security.SecurityConfig;
import com.compadres.shared.security.UserPrincipal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * La gestión de proyectos (alta, avance de estados, imágenes y cartera de clientes)
 * es exclusiva del personal; el resto de consultas exige token y la propiedad
 * del proyecto se valida en {@code ProjectService}.
 */
@WebMvcTest(controllers = {ProjectController.class, ProjectUserController.class, ProjectImageController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class ProjectControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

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
    @DisplayName("POST /projects sin token debe retornar 401 Unauthorized")
    void shouldRejectCreateWithoutToken() throws Exception {
        mockMvc.perform(post("/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("POST /projects con token de CLIENTE debe retornar 403 Forbidden")
    void shouldRejectCreateWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(post("/projects")
                        .header("Authorization", "Bearer valid.client.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("POST /projects con token de EMPLOYEE debe retornar 201 Created")
    void shouldAllowCreateWithEmployeeToken() throws Exception {
        authenticateWith("valid.employee.token", "admin@compadres.com", employeePrincipal());
        when(projectService.createProject(any(CreateProjectRequest.class)))
                .thenReturn(new CreateProjectResponse(UUID.randomUUID().toString()));

        mockMvc.perform(post("/projects")
                        .header("Authorization", "Bearer valid.employee.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idProject").exists());
    }

    @Test
    @DisplayName("POST /projects/status con token de CLIENTE debe retornar 403 Forbidden")
    void shouldRejectChangeStatusWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(post("/projects/status")
                        .header("Authorization", "Bearer valid.client.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(changeStatusRequest())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("POST /projects/status con token de EMPLOYEE debe retornar 204 No Content")
    void shouldAllowChangeStatusWithEmployeeToken() throws Exception {
        authenticateWith("valid.employee.token", "admin@compadres.com", employeePrincipal());

        mockMvc.perform(post("/projects/status")
                        .header("Authorization", "Bearer valid.employee.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(changeStatusRequest())))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("POST /projects/images/create con token de CLIENTE debe retornar 403 Forbidden")
    void shouldRejectAttachImageWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(post("/projects/images/create")
                        .header("Authorization", "Bearer valid.client.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(imageRequest())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("POST /projects/images/create con token de EMPLOYEE debe retornar 204 No Content")
    void shouldAllowAttachImageWithEmployeeToken() throws Exception {
        authenticateWith("valid.employee.token", "admin@compadres.com", employeePrincipal());

        mockMvc.perform(post("/projects/images/create")
                        .header("Authorization", "Bearer valid.employee.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(imageRequest())))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("PUT /projects/images/{projectId}/portfolio/order con token de CLIENTE debe retornar 403 Forbidden")
    void shouldRejectReorderPortfolioImagesWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());
        ReorderPortfolioImagesRequest reorderRequest = new ReorderPortfolioImagesRequest(
                List.of(UUID.randomUUID(), UUID.randomUUID()));

        mockMvc.perform(put("/projects/images/{projectId}/portfolio/order", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reorderRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("PUT /projects/images/{projectId}/portfolio/order con token de EMPLOYEE debe retornar 200 OK con lista ordenada")
    void shouldAllowReorderPortfolioImagesWithEmployeeToken() throws Exception {
        authenticateWith("valid.employee.token", "admin@compadres.com", employeePrincipal());
        UUID img1 = UUID.randomUUID();
        UUID img2 = UUID.randomUUID();
        ReorderPortfolioImagesRequest reorderRequest = new ReorderPortfolioImagesRequest(List.of(img2, img1));
        when(projectService.reorderPortfolioImages(any(UUID.class), any(ReorderPortfolioImagesRequest.class)))
                .thenReturn(List.of(
                        new ProjectImageResponse(img2, "portada.jpg", ".jpg", "image/jpeg", "PUBLIC", 1),
                        new ProjectImageResponse(img1, "detalle.jpg", ".jpg", "image/jpeg", "PUBLIC", 2)
                ));

        mockMvc.perform(put("/projects/images/{projectId}/portfolio/order", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.employee.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reorderRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].displayOrder").value(1))
                .andExpect(jsonPath("$[1].displayOrder").value(2));
    }

    @Test
    @DisplayName("GET /projects/{employeeId}/details-client con token de CLIENTE debe retornar 403 Forbidden")
    void shouldRejectDetailsClientWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(get("/projects/{employeeId}/details-client", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("GET /projects/{employeeId}/details-client con token de EMPLOYEE debe retornar 200 OK")
    void shouldAllowDetailsClientWithEmployeeToken() throws Exception {
        authenticateWith("valid.employee.token", "admin@compadres.com", employeePrincipal());
        when(projectService.getDetailsClient(any(UUID.class))).thenReturn(List.of());

        mockMvc.perform(get("/projects/{employeeId}/details-client", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.employee.token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /projects/{projectId}/details sin token debe retornar 401 Unauthorized")
    void shouldRejectDetailsWithoutToken() throws Exception {
        mockMvc.perform(get("/projects/{projectId}/details", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("GET /projects/{projectId}/details con token llega al servicio (la propiedad la valida el servicio)")
    void shouldAllowDetailsWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(get("/projects/{projectId}/details", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /projects/status/{projectId} con token llega al servicio")
    void shouldAllowStatusWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());
        when(projectService.getStatus(any(UUID.class))).thenReturn(new ProjectStatusResponse("DESIGNED"));

        mockMvc.perform(get("/projects/status/{projectId}", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DESIGNED"));
    }

    @Test
    @DisplayName("GET /projectusers/client con token llega al servicio (la propiedad la valida el servicio)")
    void shouldAllowClientProjectsWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());
        when(projectService.getProjectsForClient(any(UUID.class), anyString())).thenReturn(List.of());

        mockMvc.perform(get("/projectusers/client")
                        .param("clientId", UUID.randomUUID().toString())
                        .param("type", "NEW")
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /projectusers/employee sin token debe retornar 401 Unauthorized")
    void shouldRejectEmployeeProjectsWithoutToken() throws Exception {
        mockMvc.perform(get("/projectusers/employee")
                        .param("employeeId", UUID.randomUUID().toString())
                        .param("type", "NEW"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /projects/images/{projectId} con token llega al servicio")
    void shouldAllowImagesWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());
        when(projectService.getProjectImages(any(UUID.class), any())).thenReturn(List.of());

        mockMvc.perform(get("/projects/images/{projectId}", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /projects/images (listado) con token llega al servicio")
    void shouldAllowImagesListWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());
        when(projectService.getProjectImages(any(UUID.class), any())).thenReturn(List.of(
                new ProjectImageResponse(UUID.randomUUID(), "foto.jpg", "jpg", "image/jpeg", "CLIENT")));

        mockMvc.perform(post("/projects/images")
                        .header("Authorization", "Bearer valid.client.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(imageRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    private void authenticateWith(String token, String username, UserPrincipal principal) {
        when(jwtService.extractUsername(token)).thenReturn(username);
        when(userDetailsService.loadUserByUsername(username)).thenReturn(principal);
        when(jwtService.validateToken(token, principal)).thenReturn(true);
    }

    private CreateProjectRequest createRequest() {
        return new CreateProjectRequest(
                "Cocina de madera",
                "3x2 m",
                "Minimalista",
                null,
                null,
                null,
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                null,
                List.of(),
                List.of(),
                List.of(),
                List.of());
    }

    private ChangeStatusProjectRequest changeStatusRequest() {
        return new ChangeStatusProjectRequest(UUID.randomUUID(), UUID.randomUUID(), List.of());
    }

    private ProjectImageRequest imageRequest() {
        return new ProjectImageRequest(UUID.randomUUID(), UUID.randomUUID(), "INITIAL", "PUBLIC");
    }

    private UserPrincipal clientPrincipal() {
        return new UserPrincipal(
                UUID.randomUUID(),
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
