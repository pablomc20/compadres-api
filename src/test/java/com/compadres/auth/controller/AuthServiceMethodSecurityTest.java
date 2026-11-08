package com.compadres.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.compadres.auth.dto.RegisterRequest;
import com.compadres.auth.repository.AuthUserRepository;
import com.compadres.auth.service.AuthService;
import com.compadres.shared.exception.GlobalExceptionHandler;
import com.compadres.shared.mail.MailService;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Verifica la validación a nivel de servicio ({@code @PreAuthorize}) del registro de clientes,
 * que se ejecuta aunque la configuración de URL se modifique.
 */
@WebMvcTest(controllers = AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class, AuthService.class})
class AuthServiceMethodSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private AuthUserRepository authUserRepository;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private MailService mailService;

    @MockitoBean
    private com.compadres.shared.ratelimit.RateLimiterService rateLimiterService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private AuthenticationManager authenticationManager;

    @MockitoBean
    private org.springframework.cache.CacheManager cacheManager;

    @MockitoBean
    private com.compadres.auth.service.AccountActivationService accountActivationService;

    @Test
    @DisplayName("El servicio de registro rechaza a un CLIENTE aunque la URL esté abierta")
    void serviceRejectsClientRole() throws Exception {
        RegisterRequest request = RegisterRequest.builder()
                .name("Nuevo Cliente")
                .email("cliente@example.com")
                .password("password123")
                .phone("5512345678")
                .build();

        UserPrincipal clientPrincipal = new UserPrincipal(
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

        when(jwtService.extractUsername("valid.client.token")).thenReturn("cliente@compadres.com");
        when(userDetailsService.loadUserByUsername("cliente@compadres.com")).thenReturn(clientPrincipal);
        when(jwtService.validateToken("valid.client.token", clientPrincipal)).thenReturn(true);

        mockMvc.perform(post("/auth/register")
                        .header("Authorization", "Bearer valid.client.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("El servicio de registro permite a un EMPLOYEE dar de alta al cliente")
    void serviceAllowsEmployeeRole() throws Exception {
        RegisterRequest request = RegisterRequest.builder()
                .name("Nuevo Cliente")
                .email("cliente@example.com")
                .password("password123")
                .phone("5512345678")
                .build();

        UUID newClientId = UUID.randomUUID();
        UserPrincipal employeePrincipal = new UserPrincipal(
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

        UserPrincipal createdClient = new UserPrincipal(
                newClientId,
                "cliente@example.com",
                "hashed",
                true,
                "CLIENT",
                UUID.randomUUID(),
                "Nuevo Cliente",
                "5512345678",
                null,
                false,
                false);

        when(jwtService.extractUsername("valid.admin.token")).thenReturn("admin@compadres.com");
        when(userDetailsService.loadUserByUsername("admin@compadres.com")).thenReturn(employeePrincipal);
        when(jwtService.validateToken("valid.admin.token", employeePrincipal)).thenReturn(true);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(authUserRepository.createUserWithDetails(
                anyString(), anyString(), anyString(), anyBoolean(), anyString(), anyString()))
                .thenReturn(createdClient);

        mockMvc.perform(post("/auth/register")
                        .header("Authorization", "Bearer valid.admin.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(newClientId.toString()))
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.token").doesNotExist());
    }
}
