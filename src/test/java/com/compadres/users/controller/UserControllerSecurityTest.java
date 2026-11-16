package com.compadres.users.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import com.compadres.shared.exception.GlobalExceptionHandler;
import com.compadres.shared.security.JwtAuthenticationFilter;
import com.compadres.shared.security.JwtService;
import com.compadres.shared.security.SecurityConfig;
import com.compadres.shared.security.UserPrincipal;
import com.compadres.users.dto.CreateUserRequest;
import com.compadres.users.dto.PatchUserRequest;
import com.compadres.users.dto.UpdateUserSignatureRequest;
import com.compadres.users.dto.UserClientResponse;
import com.compadres.users.dto.UserDetailsResponse;
import com.compadres.users.dto.UserIdResponse;
import com.compadres.users.service.UserService;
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
 * La gestión de clientes (alta, edición, baja y listado) es exclusiva del personal;
 * el resto de endpoints permiten consultar los datos de otro usuario solo al titular.
 */
@WebMvcTest(controllers = UserController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class UserControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private AuthenticationManager authenticationManager;

    @MockitoBean
    private org.springframework.cache.CacheManager cacheManager;

    @Test
    @DisplayName("POST /users sin token debe retornar 401 Unauthorized")
    void shouldRejectCreateWithoutToken() throws Exception {
        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("POST /users con token de CLIENTE debe retornar 403 Forbidden")
    void shouldRejectCreateWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(post("/users")
                        .header("Authorization", "Bearer valid.client.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("POST /users con token de EMPLOYEE debe retornar 201 Created")
    void shouldAllowCreateWithEmployeeToken() throws Exception {
        authenticateWith("valid.employee.token", "admin@compadres.com", employeePrincipal());
        when(userService.createUser(any(CreateUserRequest.class)))
                .thenReturn(new UserIdResponse(UUID.randomUUID().toString()));

        mockMvc.perform(post("/users")
                        .header("Authorization", "Bearer valid.employee.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists());
    }

    @Test
    @DisplayName("GET /users/clients con token de CLIENTE debe retornar 403 Forbidden")
    void shouldRejectClientListWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(get("/users/clients")
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("GET /users/clients con token de EMPLOYEE debe retornar 200 OK")
    void shouldAllowClientListWithEmployeeToken() throws Exception {
        authenticateWith("valid.employee.token", "admin@compadres.com", employeePrincipal());
        when(userService.getAllClients())
                .thenReturn(List.of(UserClientResponse.builder().id(UUID.randomUUID().toString()).name("Cliente").build()));

        mockMvc.perform(get("/users/clients")
                        .header("Authorization", "Bearer valid.employee.token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("PATCH /users/{id} con token de CLIENTE debe retornar 403 Forbidden")
    void shouldRejectPatchWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(patch("/users/{id}", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PatchUserRequest.builder().phone("5512345678").build())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("DELETE /users/{id} con token de CLIENTE debe retornar 403 Forbidden")
    void shouldRejectDeleteWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(delete("/users/{id}", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("GET /users/{id} con token de CLIENTE llega al servicio (la propiedad la valida el servicio)")
    void shouldAllowGetOwnUserWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(get("/users/{id}", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /users/{id}/addresses con token de CLIENTE llega al servicio")
    void shouldAllowGetOwnAddressesWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(get("/users/{id}/addresses", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /users/{id} expone signatureUrl en la respuesta")
    void shouldExposeSignatureUrlInUserDetails() throws Exception {
        UUID userId = UUID.randomUUID();
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());
        when(userService.getUserDetailsById(userId.toString()))
                .thenReturn(UserDetailsResponse.builder()
                        .email("cliente@compadres.com")
                        .signatureUrl("/images/file/image-1720000000000-a1b2c3d4_orig.png")
                        .build());

        mockMvc.perform(get("/users/{id}", userId)
                        .header("Authorization", "Bearer valid.client.token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.signatureUrl")
                        .value("/images/file/image-1720000000000-a1b2c3d4_orig.png"));
    }

    @Test
    @DisplayName("PATCH /users/{userId}/signature sin token debe retornar 401 Unauthorized")
    void shouldRejectUpdateSignatureWithoutToken() throws Exception {
        mockMvc.perform(patch("/users/{userId}/signature", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(signatureRequest())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("PATCH /users/{userId}/signature con token de CLIENTE llega al servicio y retorna 204")
    void shouldAllowUpdateSignatureWithClientToken() throws Exception {
        authenticateWith("valid.client.token", "cliente@compadres.com", clientPrincipal());

        mockMvc.perform(patch("/users/{userId}/signature", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.client.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(signatureRequest())))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("PATCH /users/{userId}/signature con token de EMPLOYEE llega al servicio y retorna 204")
    void shouldAllowUpdateSignatureWithEmployeeToken() throws Exception {
        authenticateWith("valid.employee.token", "admin@compadres.com", employeePrincipal());

        mockMvc.perform(patch("/users/{userId}/signature", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.employee.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(signatureRequest())))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("PATCH /users/{userId}/signature con token de ADMIN llega al servicio y retorna 204")
    void shouldAllowUpdateSignatureWithAdminToken() throws Exception {
        authenticateWith("valid.admin.token", "superadmin@compadres.com", adminPrincipal());

        mockMvc.perform(patch("/users/{userId}/signature", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.admin.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(signatureRequest())))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("PATCH /users/{userId}/signature sin imageId retorna 400 Bad Request")
    void shouldRejectInvalidUpdateSignatureRequest() throws Exception {
        authenticateWith("valid.employee.token", "admin@compadres.com", employeePrincipal());

        mockMvc.perform(patch("/users/{userId}/signature", UUID.randomUUID())
                        .header("Authorization", "Bearer valid.employee.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"SIGNED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    private UpdateUserSignatureRequest signatureRequest() {
        return UpdateUserSignatureRequest.builder()
                .imageId(UUID.randomUUID())
                .type("SIGNED")
                .build();
    }

    private void authenticateWith(String token, String username, UserPrincipal principal) {
        when(jwtService.extractUsername(token)).thenReturn(username);
        when(userDetailsService.loadUserByUsername(username)).thenReturn(principal);
        when(jwtService.validateToken(token, principal)).thenReturn(true);
    }

    private CreateUserRequest createRequest() {
        return CreateUserRequest.builder()
                .email("cliente@example.com")
                .phone("5512345678")
                .legalRepresentative("Cliente Nuevo")
                .build();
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

    private UserPrincipal adminPrincipal() {
        return new UserPrincipal(
                UUID.randomUUID(),
                "superadmin@compadres.com",
                "secret",
                true,
                "ADMIN",
                UUID.randomUUID(),
                "Super Admin",
                "5599887700",
                null,
                true,
                true);
    }
}
