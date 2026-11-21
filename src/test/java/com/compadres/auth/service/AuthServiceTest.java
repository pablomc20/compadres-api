package com.compadres.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import com.compadres.auth.dto.ForgotPasswordRequest;
import com.compadres.auth.dto.RegisterRequest;
import com.compadres.auth.dto.ResetPasswordRequest;
import com.compadres.auth.dto.SignupResponse;
import com.compadres.auth.repository.AuthUserRepository;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.RateLimitExceededException;
import com.compadres.shared.mail.MailService;
import com.compadres.shared.security.JwtService;
import com.compadres.shared.security.UserPrincipal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthUserRepository authUserRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private MailService mailService;

    @Mock
    private com.compadres.shared.ratelimit.RateLimiterService rateLimiterService;

    @InjectMocks
    private AuthService authService;

    private static final RegisterRequest REQUEST = RegisterRequest.builder()
            .name("Cliente Nuevo")
            .email("cliente@example.com")
            .password("password123")
            .phone("5512345678")
            .build();

    @Test
    @DisplayName("register: crea un cliente sin emitir token JWT")
    void registerCreatesClientWithoutToken() {
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(authUserRepository.findByPhone("5512345678")).thenReturn(Optional.empty());
        when(authUserRepository.findByEmail("cliente@example.com")).thenReturn(Optional.empty());
        when(authUserRepository.createUserWithDetails(
                eq("cliente@example.com"), eq("hashed"), eq("CLIENT"), eq(true), eq("Cliente Nuevo"), eq("5512345678")))
                .thenReturn(principal(true));

        var response = authService.register(REQUEST);

        assertThat(response.token()).isNull();
        assertThat(response.role()).isEqualTo("CLIENT");
        assertThat(response.active()).isTrue();
        verify(jwtService, never()).generateToken(any(UserPrincipal.class));
    }

    @Test
    @DisplayName("register: reactiva la cuenta pre-registrada conservando su user_id (proyectos)")
    void registerActivatesPreRegisteredAccount() {
        UUID existingId = UUID.randomUUID();
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(authUserRepository.findByPhone("5512345678")).thenReturn(Optional.of(principal(existingId, false)));
        when(authUserRepository.activateExistingUser(
                eq(existingId), eq("cliente@example.com"), eq("hashed"), eq("Cliente Nuevo"), eq("5512345678")))
                .thenReturn(principal(existingId, true));

        var response = authService.register(REQUEST);

        assertThat(response.token()).isNull();
        assertThat(response.active()).isTrue();
        verify(authUserRepository).activateExistingUser(
                eq(existingId), anyString(), anyString(), anyString(), anyString());
        verify(authUserRepository, never()).createUserWithDetails(
                anyString(), anyString(), anyString(), anyBoolean(), anyString(), anyString());
        verify(jwtService, never()).generateToken(any(UserPrincipal.class));
    }

    @Test
    @DisplayName("register: rechaza cuando el correo o teléfono causa conflicto en base de datos")
    void registerRejectsDuplicateIdentifierOnDbConflict() {
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(authUserRepository.findByPhone("5512345678")).thenReturn(Optional.empty());
        when(authUserRepository.findByEmail("cliente@example.com")).thenReturn(Optional.empty());
        when(authUserRepository.createUserWithDetails(
                anyString(), anyString(), anyString(), anyBoolean(), anyString(), anyString()))
                .thenThrow(new DuplicateKeyException("llave duplicada"));

        assertThatThrownBy(() -> authService.register(REQUEST))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("El correo o teléfono ya está en uso por otro usuario.");
    }

    @Test
    @DisplayName("register: rechaza reutilizar la cuenta de un ADMIN (toma de cuenta por teléfono)")
    void registerRejectsAdminAccountTakeover() {
        when(authUserRepository.findByPhone("5512345678"))
                .thenReturn(Optional.of(principalWithRole(UUID.randomUUID(), true, "ADMIN")));

        assertThatThrownBy(() -> authService.register(REQUEST))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("El correo o teléfono ya está en uso por otro usuario.");

        verify(authUserRepository, never()).activateExistingUser(any(), any(), any(), any(), any());
        verify(authUserRepository, never()).createUserWithDetails(any(), any(), any(), anyBoolean(), any(), any());
    }

    @Test
    @DisplayName("register: rechaza reutilizar la cuenta de un EMPLOYEE")
    void registerRejectsEmployeeAccount() {
        when(authUserRepository.findByPhone("5512345678"))
                .thenReturn(Optional.of(principalWithRole(UUID.randomUUID(), false, "EMPLOYEE")));

        assertThatThrownBy(() -> authService.register(REQUEST))
                .isInstanceOf(DataValidationException.class);

        verify(authUserRepository, never()).activateExistingUser(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("register: rechaza re-registrar un CLIENTE que ya está activo")
    void registerRejectsAlreadyEnabledClient() {
        when(authUserRepository.findByPhone("5512345678"))
                .thenReturn(Optional.of(principal(UUID.randomUUID(), true)));

        assertThatThrownBy(() -> authService.register(REQUEST))
                .isInstanceOf(DataValidationException.class);

        verify(authUserRepository, never()).activateExistingUser(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("register: si la guardia SQL bloquea la activación (carrera), responde 400 genérico")
    void registerRejectsWhenSqlGuardBlocksActivation() {
        UUID existingId = UUID.randomUUID();
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(authUserRepository.findByPhone("5512345678")).thenReturn(Optional.of(principal(existingId, false)));
        when(authUserRepository.activateExistingUser(any(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("La cuenta ya no es reutilizable para registro"));

        assertThatThrownBy(() -> authService.register(REQUEST))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("El correo o teléfono ya está en uso por otro usuario.");
    }

    @Test
    @DisplayName("signup: reutiliza la cuenta pre-registrada con projectId válido y la activa sin emitir token directo")
    void signupReusesPreRegisteredAccountAndEnablesIt() {
        UUID existingId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        RegisterRequest signupRequest = RegisterRequest.builder()
                .name("Cliente Nuevo")
                .email("cliente@example.com")
                .password("password123")
                .phone("5512345678")
                .projectId(projectId)
                .build();

        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(authUserRepository.findByPhone("5512345678")).thenReturn(Optional.of(principal(existingId, false)));
        when(authUserRepository.existsProjectForClient(projectId, existingId)).thenReturn(true);
        when(authUserRepository.completePendingRegistration(
                eq(existingId), eq("cliente@example.com"), eq("hashed"), eq("Cliente Nuevo"), eq("5512345678")))
                .thenReturn(principal(existingId, true));

        SignupResponse response = authService.signup(signupRequest);

        assertThat(response.active()).isTrue();
        assertThat(response.emailVerified()).isFalse();
        assertThat(response.role()).isEqualTo("CLIENT");
        assertThat(response.message()).contains("Tu cuenta está activa y ya puedes iniciar sesión");
        verify(authUserRepository).completePendingRegistration(
                eq(existingId), anyString(), anyString(), anyString(), anyString());
        verify(authUserRepository, never()).activateExistingUser(
                any(), anyString(), anyString(), anyString(), anyString());
        verify(jwtService, never()).generateToken(any(UserPrincipal.class));
    }

    @Test
    @DisplayName("signup: rechaza si no se envía el projectId")
    void signupRejectsMissingProjectId() {
        assertThatThrownBy(() -> authService.signup(REQUEST))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("El ID del proyecto es requerido");
    }

    @Test
    @DisplayName("signup: rechaza si no existe un usuario pre-registrado con ese correo o teléfono")
    void signupRejectsWhenNoPreRegisteredAccountExists() {
        RegisterRequest signupRequest = RegisterRequest.builder()
                .name("Cliente Nuevo")
                .email("cliente@example.com")
                .password("password123")
                .phone("5512345678")
                .projectId(UUID.randomUUID())
                .build();

        when(authUserRepository.findByPhone("5512345678")).thenReturn(Optional.empty());
        when(authUserRepository.findByEmail("cliente@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.signup(signupRequest))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("No existe un usuario registrado con ese correo o teléfono");
    }

    @Test
    @DisplayName("signup: rechaza si el projectId no pertenece al cliente pre-registrado")
    void signupRejectsWhenProjectDoesNotBelongToClient() {
        UUID existingId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        RegisterRequest signupRequest = RegisterRequest.builder()
                .name("Cliente Nuevo")
                .email("cliente@example.com")
                .password("password123")
                .phone("5512345678")
                .projectId(projectId)
                .build();

        when(authUserRepository.findByPhone("5512345678")).thenReturn(Optional.of(principal(existingId, false)));
        when(authUserRepository.existsProjectForClient(projectId, existingId)).thenReturn(false);

        assertThatThrownBy(() -> authService.signup(signupRequest))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("El proyecto indicado no existe o no está asociado a tu cuenta");
    }

    @Test
    @DisplayName("signup: rechaza identificadores ya activos")
    void signupRejectsAlreadyActiveIdentifier() {
        RegisterRequest signupRequest = RegisterRequest.builder()
                .name("Cliente Nuevo")
                .email("cliente@example.com")
                .password("password123")
                .phone("5512345678")
                .projectId(UUID.randomUUID())
                .build();

        when(authUserRepository.findByPhone("5512345678")).thenReturn(Optional.of(principal(true)));

        assertThatThrownBy(() -> authService.signup(signupRequest))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("El teléfono ya está en uso por otro usuario.");
    }

    @Test
    @DisplayName("forgotPassword: si la cuenta está activa invalida tokens previos y crea uno nuevo con vigencia de 15 min")
    void forgotPasswordCreatesResetTokenForActiveAccount() {
        UUID userId = UUID.randomUUID();
        when(authUserRepository.findByEmailOrPhone("cliente@example.com")).thenReturn(Optional.of(principal(userId, true)));
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-otp");

        var response = authService.forgotPassword(new ForgotPasswordRequest("cliente@example.com"));

        assertThat(response.expiresInMinutes()).isEqualTo(15);
        verify(rateLimiterService).checkIdentifierRateLimit("cliente@example.com");
        verify(authUserRepository).invalidateActivePasswordResetTokens(userId);
        verify(authUserRepository).createPasswordResetToken(eq(userId), eq("hashed-otp"), any(OffsetDateTime.class));
        verify(mailService).sendPasswordResetOtp(eq("cliente@example.com"), eq("Cliente Nuevo"), anyString(), eq(15));
    }

    @Test
    @DisplayName("forgotPassword: si el identificador viola el cooldown en memoria, no consulta BD ni envía correo")
    void forgotPasswordThrowsWhenRateLimiterRejectsIdentifier() {
        doThrow(new RateLimitExceededException("Has solicitado un código recientemente.", 45))
                .when(rateLimiterService).checkIdentifierRateLimit("cliente@example.com");

        assertThatThrownBy(() -> authService.forgotPassword(new ForgotPasswordRequest("cliente@example.com")))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Has solicitado un código recientemente");

        verify(authUserRepository, never()).findByEmailOrPhone(anyString());
        verify(authUserRepository, never()).createPasswordResetToken(any(), any(), any());
        verify(mailService, never()).sendPasswordResetOtp(any(), any(), any(), anyInt());
    }

    @Test
    @DisplayName("forgotPassword: si la IP excede el rate limit, rechaza antes de validar identificador o BD")
    void forgotPasswordThrowsWhenIpRateLimitExceeded() {
        doThrow(new RateLimitExceededException("Demasiadas solicitudes desde esta IP.", 60))
                .when(rateLimiterService).checkIpRateLimit("192.168.1.50");

        assertThatThrownBy(() -> authService.forgotPassword(new ForgotPasswordRequest("cliente@example.com"), "192.168.1.50"))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Demasiadas solicitudes desde esta IP");

        verify(rateLimiterService, never()).checkIdentifierRateLimit(anyString());
        verify(authUserRepository, never()).findByEmailOrPhone(anyString());
        verify(mailService, never()).sendPasswordResetOtp(any(), any(), any(), anyInt());
    }

    @Test
    @DisplayName("forgotPassword: si la BD tiene un token activo creado recientemente (< 60s), rechaza por defensa en profundidad")
    void forgotPasswordThrowsWhenDbCooldownViolated() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        // Token activo creado hace solo 10 segundos
        var recentToken = new AuthUserRepository.PasswordResetTokenRecord(
                tokenId, userId, "hash", OffsetDateTime.now().plusMinutes(14), false, 0, OffsetDateTime.now().minusSeconds(10));

        when(authUserRepository.findByEmailOrPhone("cliente@example.com")).thenReturn(Optional.of(principal(userId, true)));
        when(authUserRepository.findActivePasswordResetToken(userId)).thenReturn(Optional.of(recentToken));

        assertThatThrownBy(() -> authService.forgotPassword(new ForgotPasswordRequest("cliente@example.com")))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Has solicitado un código recientemente");

        verify(authUserRepository, never()).createPasswordResetToken(any(), any(), any());
        verify(mailService, never()).sendPasswordResetOtp(any(), any(), any(), anyInt());
    }

    @Test
    @DisplayName("resetPassword: con código OTP válido actualiza la contraseña y marca el token como usado")
    void resetPasswordUpdatesPasswordAndMarksTokenAsUsed() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        var tokenRecord = new AuthUserRepository.PasswordResetTokenRecord(
                tokenId, userId, "hashed-otp", OffsetDateTime.now().plusMinutes(10), false, 0);

        when(authUserRepository.findByEmailOrPhone("cliente@example.com")).thenReturn(Optional.of(principal(userId, true)));
        when(authUserRepository.findActivePasswordResetToken(userId)).thenReturn(Optional.of(tokenRecord));
        when(passwordEncoder.matches("123456", "hashed-otp")).thenReturn(true);
        when(passwordEncoder.encode("newPass123")).thenReturn("new-hashed-pass");

        var response = authService.resetPassword(new ResetPasswordRequest("cliente@example.com", "123456", "newPass123"));

        assertThat(response.message()).contains("actualizada correctamente");
        verify(authUserRepository).updatePassword(userId, "new-hashed-pass");
        verify(authUserRepository).markResetTokenAsUsed(tokenId);
    }

    @Test
    @DisplayName("resetPassword: con código incorrecto incrementa intentos y rechaza con DataValidationException")
    void resetPasswordIncrementsAttemptsOnInvalidCode() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        var tokenRecord = new AuthUserRepository.PasswordResetTokenRecord(
                tokenId, userId, "hashed-otp", OffsetDateTime.now().plusMinutes(10), false, 2);

        when(authUserRepository.findByEmailOrPhone("cliente@example.com")).thenReturn(Optional.of(principal(userId, true)));
        when(authUserRepository.findActivePasswordResetToken(userId)).thenReturn(Optional.of(tokenRecord));
        when(passwordEncoder.matches("000000", "hashed-otp")).thenReturn(false);

        assertThatThrownBy(() -> authService.resetPassword(new ResetPasswordRequest("cliente@example.com", "000000", "newPass123")))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("inválido o ha expirado");

        verify(authUserRepository).incrementResetTokenAttempts(tokenId, true);
        verify(authUserRepository, never()).updatePassword(any(), anyString());
    }

    private UserPrincipal principal(boolean enabled) {
        return principal(UUID.randomUUID(), enabled);
    }

    private UserPrincipal principal(UUID userId, boolean enabled) {
        return principalWithRole(userId, enabled, "CLIENT");
    }

    private UserPrincipal principalWithRole(UUID userId, boolean enabled, String role) {
        return new UserPrincipal(
                userId,
                "cliente@example.com",
                "hashed",
                enabled,
                role,
                UUID.randomUUID(),
                "Cliente Nuevo",
                "5512345678",
                null,
                false,
                false);
    }
}
