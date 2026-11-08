package com.compadres.auth.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.OffsetDateTime;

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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountActivationService {

    private static final int OTP_EXPIRATION_MINUTES = 15;
    private static final int MAX_OTP_ATTEMPTS = 3;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthUserRepository authUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final RateLimiterService rateLimiterService;

    @Value("${app.security.rate-limit.activation-otp.cooldown-seconds:60}")
    private long cooldownSeconds = 60;

    /**
     * Envía un código OTP de 6 dígitos al correo electrónico proporcionado o al del usuario autenticado.
     * Aplica rate limiting por IP, cooldown de 60s y límite horario anti-spam.
     */
    @Transactional
    public SendOtpResponse sendOtp(SendOtpRequest request, String clientIp, UserPrincipal currentUser) {
        String targetEmail = resolveEmail(request != null ? request.email() : null, currentUser);

        if (clientIp != null && !clientIp.isBlank()) {
            rateLimiterService.checkIpRateLimit(clientIp);
        }

        String normalizedEmail = targetEmail.toLowerCase();
        rateLimiterService.checkIdentifierRateLimit(normalizedEmail);

        var userOpt = authUserRepository.findByEmail(targetEmail);
        if (userOpt.isPresent()) {
            UserPrincipal user = userOpt.get();

            if (user.emailVerified()) {
                return new SendOtpResponse("El correo electrónico ya ha sido verificado previamente.", 0);
            }

            // Validar cooldown en BD contra tokens recientes
            authUserRepository.findActiveEmailVerificationToken(user.userId()).ifPresent(activeToken -> {
                if (activeToken.createdAt() != null) {
                    long elapsedSeconds = Duration.between(activeToken.createdAt(), OffsetDateTime.now()).toSeconds();
                    if (elapsedSeconds < cooldownSeconds) {
                        long remainingSeconds = Math.max(1, cooldownSeconds - elapsedSeconds);
                        log.warn("Cooldown de OTP violado para usuario {}: faltan {}s", user.userId(), remainingSeconds);
                        throw new RateLimitExceededException(
                                "Has solicitado un código recientemente. Por favor espera " + remainingSeconds
                                        + " segundos antes de solicitar otro código.",
                                remainingSeconds);
                    }
                }
            });

            authUserRepository.invalidateActiveEmailVerificationTokens(user.userId());
            String otpCode = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
            String codeHash = passwordEncoder.encode(otpCode);
            OffsetDateTime expiresAt = OffsetDateTime.now().plusMinutes(OTP_EXPIRATION_MINUTES);
            authUserRepository.createEmailVerificationToken(user.userId(), codeHash, expiresAt);

            log.info("Código OTP de activación generado para el usuario {} (expira en {} min)",
                    user.userId(), OTP_EXPIRATION_MINUTES);

            mailService.sendAccountActivationOtp(
                    user.email(),
                    user.legalRepresentative(),
                    otpCode,
                    OTP_EXPIRATION_MINUTES
            );
        }

        return new SendOtpResponse(
                "Si los datos coinciden con una cuenta registrada, recibirás un código temporal de 6 dígitos que expira en 15 minutos.",
                OTP_EXPIRATION_MINUTES);
    }

    /**
     * Valida el código OTP de 6 dígitos para verificar el correo electrónico y activar la cuenta.
     */
    @Transactional(noRollbackFor = DataValidationException.class)
    public VerifyOtpResponse verifyOtp(VerifyOtpRequest request, UserPrincipal currentUser) {
        String targetEmail = resolveEmail(request != null ? request.email() : null, currentUser);
        String code = (request != null && request.code() != null) ? request.code().trim() : "";

        if (code.isEmpty()) {
            throw new DataValidationException("El código de verificación es requerido.");
        }

        UserPrincipal user = authUserRepository.findByEmail(targetEmail)
                .orElseThrow(() -> new DataValidationException("El código de verificación es inválido o ha expirado."));

        if (user.emailVerified()) {
            return new VerifyOtpResponse("El correo electrónico ya se encuentra verificado.", true);
        }

        EmailVerificationTokenRecord tokenRecord = authUserRepository
                .findActiveEmailVerificationToken(user.userId())
                .orElseThrow(() -> new DataValidationException("El código de verificación es inválido o ha expirado."));

        if (tokenRecord.attempts() >= MAX_OTP_ATTEMPTS) {
            authUserRepository.markEmailVerificationTokenAsUsed(tokenRecord.tokenId());
            throw new DataValidationException("El código de verificación ha superado el límite de intentos permitidos.");
        }

        if (!passwordEncoder.matches(code, tokenRecord.codeHash())) {
            boolean exhausted = (tokenRecord.attempts() + 1) >= MAX_OTP_ATTEMPTS;
            authUserRepository.incrementEmailVerificationTokenAttempts(tokenRecord.tokenId(), exhausted);
            throw new DataValidationException("El código de verificación es inválido o ha expirado.");
        }

        authUserRepository.markEmailVerificationTokenAsUsed(tokenRecord.tokenId());
        authUserRepository.markEmailAsVerified(user.userId());

        log.info("Correo electrónico verificado exitosamente para el usuario {}", user.userId());
        return new VerifyOtpResponse("Correo electrónico verificado exitosamente. Tu cuenta está activa.", true);
    }

    private String resolveEmail(String requestEmail, UserPrincipal currentUser) {
        if (requestEmail != null && !requestEmail.isBlank()) {
            return requestEmail.trim();
        }
        if (currentUser != null && currentUser.email() != null && !currentUser.email().isBlank()) {
            return currentUser.email().trim();
        }
        throw new DataValidationException("Se requiere un correo electrónico para esta operación.");
    }
}
