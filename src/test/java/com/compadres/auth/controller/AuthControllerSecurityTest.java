package com.compadres.auth.controller;

import java.util.UUID;

import com.compadres.auth.dto.AuthResponse;
import com.compadres.auth.dto.ForgotPasswordRequest;
import com.compadres.auth.dto.ForgotPasswordResponse;
import com.compadres.auth.dto.LoginRequest;
import com.compadres.auth.dto.RegisterRequest;
import com.compadres.auth.dto.ResetPasswordRequest;
import com.compadres.auth.dto.ResetPasswordResponse;
import com.compadres.auth.dto.SignupResponse;
import com.compadres.auth.service.AuthService;
import com.compadres.shared.exception.AuthenticationException;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class AuthControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private AuthenticationManager authenticationManager;

    @MockitoBean
    private org.springframework.cache.CacheManager cacheManager;

    @MockitoBean
    private com.compadres.auth.service.AccountActivationService accountActivationService;

    @Test
    @DisplayName("POST /auth/login debe ser público y no requerir token")
    void shouldAllowLoginWithoutToken() throws Exception {
        LoginRequest loginRequest = new LoginRequest("test@example.com", "password123");
        AuthResponse authResponse = AuthResponse.builder()
                .id(UUID.randomUUID().toString())
                .email("test@example.com")
                .name("Test User")
                .role("CLIENT")
                .token("generated.jwt.token")
                .active(true)
                .build();

        when(authService.login(any(LoginRequest.class))).thenReturn(authResponse);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("generated.jwt.token"))
                .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @Test
    @DisplayName("POST /auth/register sin token debe retornar 401 Unauthorized (RFC 9457)")
    void shouldRejectRegisterWithoutToken() throws Exception {
        RegisterRequest registerRequest = RegisterRequest.builder()
                .name("Nuevo Cliente")
                .email("cliente@example.com")
                .password("password123")
                .phone("5512345678")
                .build();

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.description").value("Se requiere un token JWT válido para acceder a este recurso."));
    }

    @Test
    @DisplayName("POST /auth/register con token inválido debe retornar 401 Unauthorized")
    void shouldRejectRegisterWithInvalidToken() throws Exception {
        RegisterRequest registerRequest = RegisterRequest.builder()
                .name("Nuevo Cliente")
                .email("cliente@example.com")
                .password("password123")
                .phone("5512345678")
                .build();

        when(jwtService.extractUsername("invalid.token")).thenThrow(AuthenticationException.invalidToken());

        mockMvc.perform(post("/auth/register")
                        .header("Authorization", "Bearer invalid.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("INVALID_TOKEN"))
                .andExpect(jsonPath("$.description").value("El token JWT proporcionado es inválido o ha expirado."));
    }

    @Test
    @DisplayName("POST /auth/register con token válido debe procesar el registro y retornar 200 OK")
    void shouldAllowRegisterWithValidToken() throws Exception {
        RegisterRequest registerRequest = RegisterRequest.builder()
                .name("Nuevo Cliente")
                .email("cliente@example.com")
                .password("password123")
                .phone("5512345678")
                .build();

        UUID newClientId = UUID.randomUUID();
        AuthResponse authResponse = AuthResponse.builder()
                .id(newClientId.toString())
                .email("cliente@example.com")
                .name("Nuevo Cliente")
                .role("CLIENT")
                .phone("5512345678")
                .active(true)
                .build();

        UserPrincipal callerPrincipal = employeePrincipal();

        when(jwtService.extractUsername("valid.admin.token")).thenReturn("admin@compadres.com");
        when(userDetailsService.loadUserByUsername("admin@compadres.com")).thenReturn(callerPrincipal);
        when(jwtService.validateToken("valid.admin.token", callerPrincipal)).thenReturn(true);
        when(authService.register(any(RegisterRequest.class))).thenReturn(authResponse);

        mockMvc.perform(post("/auth/register")
                        .header("Authorization", "Bearer valid.admin.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(newClientId.toString()))
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    @DisplayName("POST /auth/register con token de un CLIENTE debe retornar 403 Forbidden")
    void shouldRejectRegisterWithClientToken() throws Exception {
        RegisterRequest registerRequest = RegisterRequest.builder()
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
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("POST /auth/signup es público, crea la cuenta pendiente y NO devuelve token")
    void shouldAllowSignupWithoutToken() throws Exception {
        RegisterRequest signupRequest = RegisterRequest.builder()
                .name("Cliente Nuevo")
                .email("nuevo@example.com")
                .password("password123")
                .phone("5512345678")
                .projectId(UUID.randomUUID())
                .build();

        SignupResponse signupResponse = new SignupResponse(
                UUID.randomUUID().toString(),
                "Cliente Nuevo",
                "CLIENT",
                "nuevo@example.com",
                "5512345678",
                true,
                false,
                "Tu registro se realizó correctamente. Tu cuenta está activa y ya puedes iniciar sesión.");

        when(authService.signup(any(RegisterRequest.class))).thenReturn(signupResponse);

        mockMvc.perform(post("/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(signupRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.message").value("Tu registro se realizó correctamente. Tu cuenta está activa y ya puedes iniciar sesión."));
    }

    @Test
    @DisplayName("POST /auth/signup explica cuando projectId no tiene formato UUID")
    void shouldReturnHelpfulErrorForInvalidSignupProjectId() throws Exception {
        mockMvc.perform(post("/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phone": "7751050069",
                                  "email": "cliente.signup@gmail.com",
                                  "name": "Cliente Auto Registrado",
                                  "password": "Password123",
                                  "projectId": "1234abcd"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_UUID"))
                .andExpect(jsonPath("$.description")
                        .value("El campo 'projectId' debe contener un UUID válido."));
    }

    @Test
    @DisplayName("POST /auth/forgot-password y /auth/reset-password son públicos y no requieren token")
    void shouldAllowPasswordRecoveryEndpointsWithoutToken() throws Exception {
        ForgotPasswordRequest forgotRequest = new ForgotPasswordRequest("cliente@example.com");
        when(authService.forgotPassword(any(ForgotPasswordRequest.class), any()))
                .thenReturn(new ForgotPasswordResponse("Código enviado", 15));

        mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresInMinutes").value(15));

        ResetPasswordRequest resetRequest = new ResetPasswordRequest("cliente@example.com", "123456", "newPassword123");
        when(authService.resetPassword(any(ResetPasswordRequest.class)))
                .thenReturn(new ResetPasswordResponse("Contraseña actualizada"));

        mockMvc.perform(post("/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Contraseña actualizada"));
    }

    @Test
    @DisplayName("POST /auth/forgot-password retorna 429 Too Many Requests cuando se viola el rate limit o cooldown")
    void shouldReturn429WhenRateLimitExceeded() throws Exception {
        ForgotPasswordRequest forgotRequest = new ForgotPasswordRequest("cliente@example.com");
        when(authService.forgotPassword(any(ForgotPasswordRequest.class), any()))
                .thenThrow(new com.compadres.shared.exception.RateLimitExceededException(
                        "Has solicitado un código recientemente. Por favor espera 45 segundos antes de solicitar otro código.", 45));

        mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotRequest)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("RATE_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.description").value(
                        "Has solicitado un código recientemente. Por favor espera 45 segundos antes de solicitar otro código."))
                .andExpect(jsonPath("$.retryAfterSeconds").value(45));
    }

    @Test
    @DisplayName("POST /auth/otp/send debe ser público y no requerir token")
    void shouldAllowSendOtpWithoutToken() throws Exception {
        com.compadres.auth.dto.SendOtpRequest request = new com.compadres.auth.dto.SendOtpRequest("cliente@correo.com");
        when(accountActivationService.sendOtp(any(), any(), any()))
                .thenReturn(new com.compadres.auth.dto.SendOtpResponse("Código enviado", 15));

        mockMvc.perform(post("/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Código enviado"))
                .andExpect(jsonPath("$.expiresInMinutes").value(15));
    }

    @Test
    @DisplayName("POST /auth/otp/verify debe ser público y validar OTP sin token")
    void shouldAllowVerifyOtpWithoutToken() throws Exception {
        com.compadres.auth.dto.VerifyOtpRequest request = new com.compadres.auth.dto.VerifyOtpRequest("cliente@correo.com", "123456");
        when(accountActivationService.verifyOtp(any(), any()))
                .thenReturn(new com.compadres.auth.dto.VerifyOtpResponse("Correo verificado", true));

        mockMvc.perform(post("/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Correo verificado"))
                .andExpect(jsonPath("$.emailVerified").value(true));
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
