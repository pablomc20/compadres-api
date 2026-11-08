package com.compadres.auth.service;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import com.compadres.auth.dto.SendOtpRequest;
import com.compadres.auth.dto.SendOtpResponse;
import com.compadres.auth.dto.VerifyOtpRequest;
import com.compadres.auth.dto.VerifyOtpResponse;
import com.compadres.auth.repository.AuthUserRepository;
import com.compadres.auth.repository.AuthUserRepository.EmailVerificationTokenRecord;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.RateLimitExceededException;
import com.compadres.shared.mail.MailService;
import com.compadres.shared.ratelimit.RateLimiterService;
import com.compadres.shared.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountActivationServiceTest {

    @Mock
    private AuthUserRepository authUserRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private MailService mailService;

    @Mock
    private RateLimiterService rateLimiterService;

    @InjectMocks
    private AccountActivationService accountActivationService;

    private UUID userId;
    private UserPrincipal unverifiedUser;
    private UserPrincipal verifiedUser;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        ReflectionTestUtils.setField(accountActivationService, "cooldownSeconds", 60L);

        unverifiedUser = new UserPrincipal(
                userId,
                "cliente@correo.com",
                "encodedPass",
                true,
                "CLIENT",
                UUID.randomUUID(),
                "Cliente Juan",
                "5512345678",
                null,
                false, // emailVerified = false
                false
        );

        verifiedUser = new UserPrincipal(
                userId,
                "cliente@correo.com",
                "encodedPass",
                true,
                "CLIENT",
                UUID.randomUUID(),
                "Cliente Juan",
                "5512345678",
                null,
                true, // emailVerified = true
                false
        );
    }

    @Test
    @DisplayName("sendOtp: genera código OTP, guarda hash y envía correo si el usuario existe y no está verificado")
    void sendOtp_whenUnverifiedUser_success() {
        when(authUserRepository.findByEmail("cliente@correo.com")).thenReturn(Optional.of(unverifiedUser));
        when(authUserRepository.findActiveEmailVerificationToken(userId)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("hashedOtp");

        SendOtpResponse response = accountActivationService.sendOtp(
                new SendOtpRequest("cliente@correo.com"),
                "127.0.0.1",
                null
        );

        assertThat(response.expiresInMinutes()).isEqualTo(15);
        verify(authUserRepository).invalidateActiveEmailVerificationTokens(userId);
        verify(authUserRepository).createEmailVerificationToken(eq(userId), eq("hashedOtp"), any());
        verify(mailService).sendAccountActivationOtp(eq("cliente@correo.com"), eq("Cliente Juan"), anyString(), eq(15));
    }

    @Test
    @DisplayName("sendOtp: informa si el usuario ya se encuentra verificado")
    void sendOtp_whenAlreadyVerified_informsUser() {
        when(authUserRepository.findByEmail("cliente@correo.com")).thenReturn(Optional.of(verifiedUser));

        SendOtpResponse response = accountActivationService.sendOtp(
                new SendOtpRequest("cliente@correo.com"),
                "127.0.0.1",
                null
        );

        assertThat(response.expiresInMinutes()).isZero();
        assertThat(response.message()).contains("ya ha sido verificado");
        verify(mailService, never()).sendAccountActivationOtp(any(), any(), any(), anyInt());
    }

    @Test
    @DisplayName("sendOtp: lanza RateLimitExceededException si solicita código dentro del cooldown")
    void sendOtp_whenCooldownActive_throwsException() {
        EmailVerificationTokenRecord recentToken = new EmailVerificationTokenRecord(
                UUID.randomUUID(),
                userId,
                "someHash",
                OffsetDateTime.now().plusMinutes(14),
                false,
                0,
                OffsetDateTime.now().minusSeconds(10) // solicitado hace 10s (faltan 50s)
        );

        when(authUserRepository.findByEmail("cliente@correo.com")).thenReturn(Optional.of(unverifiedUser));
        when(authUserRepository.findActiveEmailVerificationToken(userId)).thenReturn(Optional.of(recentToken));

        assertThatThrownBy(() -> accountActivationService.sendOtp(
                new SendOtpRequest("cliente@correo.com"),
                "127.0.0.1",
                null
        )).isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Has solicitado un código recientemente");

        verify(mailService, never()).sendAccountActivationOtp(any(), any(), any(), anyInt());
    }

    @Test
    @DisplayName("sendOtp: respuesta uniforme anti-enumeración si el usuario no existe")
    void sendOtp_whenUserNotFound_returnsUniformResponse() {
        when(authUserRepository.findByEmail("noexiste@correo.com")).thenReturn(Optional.empty());

        SendOtpResponse response = accountActivationService.sendOtp(
                new SendOtpRequest("noexiste@correo.com"),
                "127.0.0.1",
                null
        );

        assertThat(response.expiresInMinutes()).isEqualTo(15);
        verify(mailService, never()).sendAccountActivationOtp(any(), any(), any(), anyInt());
    }

    @Test
    @DisplayName("verifyOtp: valida código correcto, marca token usado y confirma email")
    void verifyOtp_whenCodeValid_verifiesEmail() {
        UUID tokenId = UUID.randomUUID();
        EmailVerificationTokenRecord token = new EmailVerificationTokenRecord(
                tokenId,
                userId,
                "hashed123456",
                OffsetDateTime.now().plusMinutes(10),
                false,
                0,
                OffsetDateTime.now().minusMinutes(1)
        );

        when(authUserRepository.findByEmail("cliente@correo.com")).thenReturn(Optional.of(unverifiedUser));
        when(authUserRepository.findActiveEmailVerificationToken(userId)).thenReturn(Optional.of(token));
        when(passwordEncoder.matches("123456", "hashed123456")).thenReturn(true);

        VerifyOtpResponse response = accountActivationService.verifyOtp(
                new VerifyOtpRequest("cliente@correo.com", "123456"),
                null
        );

        assertThat(response.emailVerified()).isTrue();
        assertThat(response.message()).contains("verificado exitosamente");
        verify(authUserRepository).markEmailVerificationTokenAsUsed(tokenId);
        verify(authUserRepository).markEmailAsVerified(userId);
    }

    @Test
    @DisplayName("verifyOtp: si el usuario ya está verificado, retorna éxito")
    void verifyOtp_whenAlreadyVerified_returnsSuccess() {
        when(authUserRepository.findByEmail("cliente@correo.com")).thenReturn(Optional.of(verifiedUser));

        VerifyOtpResponse response = accountActivationService.verifyOtp(
                new VerifyOtpRequest("cliente@correo.com", "123456"),
                null
        );

        assertThat(response.emailVerified()).isTrue();
        assertThat(response.message()).contains("ya se encuentra verificado");
        verify(authUserRepository, never()).markEmailAsVerified(any());
    }

    @Test
    @DisplayName("verifyOtp: si el código es incorrecto, incrementa intentos y lanza DataValidationException")
    void verifyOtp_whenCodeIncorrect_incrementsAttemptsAndThrows() {
        UUID tokenId = UUID.randomUUID();
        EmailVerificationTokenRecord token = new EmailVerificationTokenRecord(
                tokenId,
                userId,
                "hashed123456",
                OffsetDateTime.now().plusMinutes(10),
                false,
                1,
                OffsetDateTime.now().minusMinutes(1)
        );

        when(authUserRepository.findByEmail("cliente@correo.com")).thenReturn(Optional.of(unverifiedUser));
        when(authUserRepository.findActiveEmailVerificationToken(userId)).thenReturn(Optional.of(token));
        when(passwordEncoder.matches("999999", "hashed123456")).thenReturn(false);

        assertThatThrownBy(() -> accountActivationService.verifyOtp(
                new VerifyOtpRequest("cliente@correo.com", "999999"),
                null
        )).isInstanceOf(DataValidationException.class)
                .hasMessageContaining("El código de verificación es inválido o ha expirado");

        verify(authUserRepository).incrementEmailVerificationTokenAttempts(tokenId, false);
        verify(authUserRepository, never()).markEmailAsVerified(any());
    }

    @Test
    @DisplayName("verifyOtp: si se agotan los 3 intentos, marca token usado y lanza DataValidationException")
    void verifyOtp_whenMaxAttemptsReached_marksTokenUsedAndThrows() {
        UUID tokenId = UUID.randomUUID();
        EmailVerificationTokenRecord token = new EmailVerificationTokenRecord(
                tokenId,
                userId,
                "hashed123456",
                OffsetDateTime.now().plusMinutes(10),
                false,
                3, // Ya agotó los 3 intentos
                OffsetDateTime.now().minusMinutes(1)
        );

        when(authUserRepository.findByEmail("cliente@correo.com")).thenReturn(Optional.of(unverifiedUser));
        when(authUserRepository.findActiveEmailVerificationToken(userId)).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> accountActivationService.verifyOtp(
                new VerifyOtpRequest("cliente@correo.com", "123456"),
                null
        )).isInstanceOf(DataValidationException.class)
                .hasMessageContaining("ha superado el límite de intentos permitidos");

        verify(authUserRepository).markEmailVerificationTokenAsUsed(tokenId);
        verify(authUserRepository, never()).markEmailAsVerified(any());
    }
}
