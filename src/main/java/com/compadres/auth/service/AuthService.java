package com.compadres.auth.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.OffsetDateTime;

import com.compadres.auth.dto.AuthResponse;
import com.compadres.auth.dto.ForgotPasswordRequest;
import com.compadres.auth.dto.ForgotPasswordResponse;
import com.compadres.auth.dto.LoginRequest;
import com.compadres.auth.dto.RegisterRequest;
import com.compadres.auth.dto.ResetPasswordRequest;
import com.compadres.auth.dto.ResetPasswordResponse;
import com.compadres.auth.dto.SignupResponse;
import com.compadres.auth.repository.AuthUserRepository;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.RateLimitExceededException;
import com.compadres.shared.mail.MailService;
import com.compadres.shared.ratelimit.RateLimiterService;
import com.compadres.shared.security.JwtService;
import com.compadres.shared.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    /**
     * Rol único que se puede registrar por el momento: los clientes.
     */
    private static final String CLIENT_ROLE = "CLIENT";
    private static final int OTP_EXPIRATION_MINUTES = 15;
    private static final int MAX_OTP_ATTEMPTS = 3;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthenticationManager authenticationManager;
    private final AuthUserRepository authUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MailService mailService;
    private final RateLimiterService rateLimiterService;

    @Value("${app.security.rate-limit.forgot-password.cooldown-seconds:60}")
    private long cooldownSeconds = 60;

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest loginRequest) {
        String identifier = loginRequest.username() != null ? loginRequest.username().trim() : "";

        if (identifier.isEmpty()) {
            throw new DataValidationException("Se requiere un email o teléfono para iniciar sesión.");
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(identifier, loginRequest.password()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();

        String token = jwtService.generateToken(principal);
        return toAuthResponse(principal, token);
    }

    /**
     * Alta de un cliente realizada por el personal de la empresa (rol EMPLOYEE).
     * <p>
     * No emite token JWT. Si el cliente ya estaba pre-registrado (por ejemplo, al darle de alta un
     * proyecto) se reactiva la misma cuenta, conservando su {@code user_id} y, por lo tanto, la
     * asociación con sus proyectos.
     */
    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeNullable(request.email());
        String phone = normalizeNullable(request.phone());

        requireIdentifier(email, phone);

        UserPrincipal existingUser = findAccountForRegistration(email, phone);
        // Solo se reutiliza un cliente pre-registrado aún inactivo: nunca cuentas del personal
        // ni cuentas ya activas (evita la toma de cuentas sobrescribiendo su correo).
        if (existingUser != null
                && (!CLIENT_ROLE.equalsIgnoreCase(existingUser.role()) || existingUser.isEnabled())) {
            throw new DataValidationException("El correo o teléfono ya está en uso por otro usuario.");
        }
        String encodedPassword = passwordEncoder.encode(request.password());
        String legalRepresentative = request.name().trim();

        try {
            UserPrincipal savedUser;
            if (existingUser != null) {
                // Reactiva la cuenta pre-registrada sin perder sus proyectos
                savedUser = authUserRepository.activateExistingUser(
                        existingUser.userId(),
                        email,
                        encodedPassword,
                        legalRepresentative,
                        phone);
            } else {
                savedUser = authUserRepository.createUserWithDetails(
                        email,
                        encodedPassword,
                        CLIENT_ROLE,
                        true,
                        legalRepresentative,
                        phone);
            }

            return toAuthResponse(savedUser, null);
        } catch (DuplicateKeyException ex) {
            throw new DataValidationException("El correo o teléfono ya está en uso por otro usuario.");
        }
    }

    /**
     * Auto-registro público de clientes.
     * <p>
     * Exige que el cliente haya sido pre-registrado previamente por el personal y que proporcione
     * el {@code projectId} de alguno de sus proyectos asociados. La cuenta queda
     * <strong>activa</strong> ({@code enabled = true}) y lista para iniciar sesión en {@code /login}.
     * No emite token JWT directo en la respuesta de auto-registro.
     */
    @Transactional
    public SignupResponse signup(RegisterRequest request) {
        if (request.projectId() == null) {
            throw new DataValidationException("El ID del proyecto es requerido para completar el registro.");
        }

        String email = normalizeNullable(request.email());
        String phone = normalizeNullable(request.phone());

        requireIdentifier(email, phone);

        UserPrincipal existingUser = findReusableAccount(email, phone);
        if (existingUser == null) {
            throw new DataValidationException(
                    "No existe un usuario registrado con ese correo o teléfono. Comunícate con el administrador para actualizar tu teléfono o correo actual.");
        }

        if (!authUserRepository.existsProjectForClient(request.projectId(), existingUser.userId())) {
            throw new DataValidationException("El proyecto indicado no existe o no está asociado a tu cuenta.");
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        String legalRepresentative = request.name().trim();

        try {
            UserPrincipal savedUser = authUserRepository.completePendingRegistration(
                    existingUser.userId(),
                    email,
                    encodedPassword,
                    legalRepresentative,
                    phone);

            return toSignupResponse(savedUser);
        } catch (DuplicateKeyException ex) {
            throw new DataValidationException("El correo o teléfono ya está en uso por otro usuario.");
        }
    }

    /**
     * Solicitud de recuperación de contraseña: genera un código OTP de 6 dígitos con vigencia de
     * 15 minutos si la cuenta existe y está activa. Devuelve siempre una respuesta uniforme para
     * evitar la enumeración de cuentas.
     */
    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        return forgotPassword(request, null);
    }

    /**
     * Solicitud de recuperación de contraseña con control de IP: genera un código OTP de 6 dígitos con vigencia de
     * 15 minutos si la cuenta existe y está activa. Aplica rate limiting por IP, cooldown de 60s y límite
     * horario por identificador (tanto para cuentas existentes como inexistentes para evitar enumeración).
     */
    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request, String clientIp) {
        String identifier = request.username() != null ? request.username().trim() : "";
        if (identifier.isEmpty()) {
            throw new DataValidationException("El correo o teléfono es requerido.");
        }

        // 1. Rate Limiting por IP (si se proporciona)
        if (clientIp != null && !clientIp.isBlank()) {
            rateLimiterService.checkIpRateLimit(clientIp);
        }

        // 2. Cooldown y límite horario por identificador (anti-enumeración: se aplica siempre)
        String normalizedIdentifier = identifier.toLowerCase();
        rateLimiterService.checkIdentifierRateLimit(normalizedIdentifier);

        // 3. Proceso para cuentas activas
        authUserRepository.findByEmailOrPhone(identifier)
                .filter(UserPrincipal::isEnabled)
                .ifPresent(user -> {
                    // Defensa en profundidad: validar en BD que no tenga un token activo creado hace menos de cooldownSeconds
                    authUserRepository.findActivePasswordResetToken(user.userId()).ifPresent(activeToken -> {
                        if (activeToken.createdAt() != null) {
                            long elapsedSeconds = Duration.between(activeToken.createdAt(), OffsetDateTime.now()).toSeconds();
                            if (elapsedSeconds < cooldownSeconds) {
                                long remainingSeconds = Math.max(1, cooldownSeconds - elapsedSeconds);
                                log.warn("Cooldown en BD violado para usuario {}: faltan {}s", user.userId(), remainingSeconds);
                                throw new RateLimitExceededException(
                                        "Has solicitado un código recientemente. Por favor espera " + remainingSeconds
                                                + " segundos antes de solicitar otro código.",
                                        remainingSeconds);
                            }
                        }
                    });

                    authUserRepository.invalidateActivePasswordResetTokens(user.userId());
                    String otpCode = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
                    String codeHash = passwordEncoder.encode(otpCode);
                    OffsetDateTime expiresAt = OffsetDateTime.now().plusMinutes(OTP_EXPIRATION_MINUTES);
                    authUserRepository.createPasswordResetToken(user.userId(), codeHash, expiresAt);
                    log.info("Código OTP de recuperación generado para el usuario {} (expira en {} min)",
                            user.userId(), OTP_EXPIRATION_MINUTES);

                    if (user.email() != null && !user.email().isBlank()) {
                        mailService.sendPasswordResetOtp(
                                user.email(),
                                user.legalRepresentative(),
                                otpCode,
                                OTP_EXPIRATION_MINUTES
                        );
                    }
                });

        return new ForgotPasswordResponse(
                "Si los datos coinciden con una cuenta activa, recibirás un código temporal de 6 dígitos que expira en 15 minutos.",
                OTP_EXPIRATION_MINUTES);
    }

    /**
     * Restablecimiento de contraseña mediante código OTP de 6 dígitos.
     * <p>
     * Se usa {@code noRollbackFor = DataValidationException.class} para conservar en BD el conteo
     * de intentos fallidos ({@code attempts}) cuando el usuario introduce un código incorrecto.
     */
    @Transactional(noRollbackFor = DataValidationException.class)
    public ResetPasswordResponse resetPassword(ResetPasswordRequest request) {
        String identifier = request.username() != null ? request.username().trim() : "";
        String code = request.code() != null ? request.code().trim() : "";

        if (identifier.isEmpty() || code.isEmpty()) {
            throw new DataValidationException("El correo/teléfono y el código de verificación son requeridos.");
        }

        UserPrincipal user = authUserRepository.findByEmailOrPhone(identifier)
                .filter(UserPrincipal::isEnabled)
                .orElseThrow(() -> new DataValidationException("El código de recuperación es inválido o ha expirado."));

        AuthUserRepository.PasswordResetTokenRecord tokenRecord = authUserRepository
                .findActivePasswordResetToken(user.userId())
                .orElseThrow(() -> new DataValidationException("El código de recuperación es inválido o ha expirado."));

        if (tokenRecord.attempts() >= MAX_OTP_ATTEMPTS) {
            authUserRepository.markResetTokenAsUsed(tokenRecord.tokenId());
            throw new DataValidationException("El código de recuperación ha superado el límite de intentos permitidos.");
        }

        if (!passwordEncoder.matches(code, tokenRecord.codeHash())) {
            boolean exhausted = (tokenRecord.attempts() + 1) >= MAX_OTP_ATTEMPTS;
            authUserRepository.incrementResetTokenAttempts(tokenRecord.tokenId(), exhausted);
            throw new DataValidationException("El código de recuperación es inválido o ha expirado.");
        }

        String encodedNewPassword = passwordEncoder.encode(request.newPassword());
        authUserRepository.updatePassword(user.userId(), encodedNewPassword);
        authUserRepository.markResetTokenAsUsed(tokenRecord.tokenId());

        log.info("Contraseña restablecida exitosamente para el usuario {}", user.userId());
        return new ResetPasswordResponse("Tu contraseña ha sido actualizada correctamente. Ya puedes iniciar sesión.");
    }

    /**
     * Busca una cuenta existente por teléfono o correo para la gestión de clientes del personal (POST /auth/register),
     * permitiendo reactivar o actualizar cuentas pre-registradas o existentes.
     */
    private UserPrincipal findAccountForRegistration(String email, String phone) {
        UserPrincipal existingUser = null;

        if (phone != null) {
            existingUser = authUserRepository.findByPhone(phone).orElse(null);
        }

        if (existingUser == null && email != null) {
            existingUser = authUserRepository.findByEmail(email).orElse(null);
        }

        return existingUser;
    }

    /**
     * Busca una cuenta existente que pueda reutilizarse en el auto-registro público (POST /auth/signup).
     * Si la cuenta ya está activa, el identificador está tomado y se rechaza el registro para evitar sobreescritura pública.
     */
    private UserPrincipal findReusableAccount(String email, String phone) {
        UserPrincipal existingUser = null;

        if (phone != null) {
            existingUser = authUserRepository.findByPhone(phone).orElse(null);
            if (existingUser != null && existingUser.isEnabled()) {
                throw new DataValidationException("El teléfono ya está en uso por otro usuario.");
            }
        }

        if (existingUser == null && email != null) {
            existingUser = authUserRepository.findByEmail(email).orElse(null);
            if (existingUser != null && existingUser.isEnabled()) {
                throw new DataValidationException("El correo ya está en uso por otro usuario.");
            }
        }

        return existingUser;
    }

    private void requireIdentifier(String email, String phone) {
        if (email == null && phone == null) {
            throw new DataValidationException("Se requiere un email o teléfono para el registro.");
        }
    }

    private AuthResponse toAuthResponse(UserPrincipal user, String token) {
        return AuthResponse.builder()
                .id(user.userId().toString())
                .name(user.legalRepresentative())
                .email(user.email())
                .phone(user.phone())
                .role(user.role())
                .uriImage(user.urlImage())
                .token(token)
                .active(user.isActive())
                .emailVerified(user.emailVerified())
                .build();
    }

    private SignupResponse toSignupResponse(UserPrincipal user) {
        return new SignupResponse(
                user.userId().toString(),
                user.legalRepresentative(),
                user.role(),
                user.email(),
                user.phone(),
                user.isActive(),
                user.emailVerified(),
                "Tu registro se realizó correctamente. Tu cuenta está activa y ya puedes iniciar sesión.");
    }

    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
