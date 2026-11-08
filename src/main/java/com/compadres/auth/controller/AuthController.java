package com.compadres.auth.controller;

import com.compadres.auth.dto.AuthResponse;
import com.compadres.auth.dto.ForgotPasswordRequest;
import com.compadres.auth.dto.ForgotPasswordResponse;
import com.compadres.auth.dto.LoginRequest;
import com.compadres.auth.dto.RegisterRequest;
import com.compadres.auth.dto.ResetPasswordRequest;
import com.compadres.auth.dto.ResetPasswordResponse;
import com.compadres.auth.dto.SendOtpRequest;
import com.compadres.auth.dto.SendOtpResponse;
import com.compadres.auth.dto.SignupResponse;
import com.compadres.auth.dto.VerifyOtpRequest;
import com.compadres.auth.dto.VerifyOtpResponse;
import com.compadres.auth.service.AccountActivationService;
import com.compadres.auth.service.AuthService;
import com.compadres.shared.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AccountActivationService accountActivationService;

    @PostMapping(
            value = "/login",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest loginRequest) {
        return ResponseEntity.ok(authService.login(loginRequest));
    }

    /**
     * Auto-registro público de clientes. La cuenta queda pendiente de activación y no se emite
     * token: la activación la realiza el personal con {@code POST /auth/register}.
     */
    @PostMapping(
            value = "/signup",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SignupResponse> signup(@Valid @RequestBody RegisterRequest registerRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signup(registerRequest));
    }

    /**
     * Alta de clientes reservada al personal de la empresa (requiere token JWT con rol EMPLOYEE).
     * No devuelve token para el usuario registrado.
     */
    @PostMapping(
            value = "/register",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest registerRequest) {
        return ResponseEntity.ok(authService.register(registerRequest));
    }

    /**
     * Solicitud pública de código OTP temporal (15 min) para recuperar contraseña.
     * Aplica rate limiting por IP y cooldown de 60s por usuario.
     */
    @PostMapping(
            value = "/forgot-password",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest) {
        String clientIp = resolveClientIp(httpRequest);
        return ResponseEntity.ok(authService.forgotPassword(request, clientIp));
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr != null && !remoteAddr.isBlank()) ? remoteAddr : "unknown";
    }

    /**
     * Restablecimiento público de contraseña validando el código OTP de 6 dígitos.
     */
    @PostMapping(
            value = "/reset-password",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResetPasswordResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        return ResponseEntity.ok(authService.resetPassword(request));
    }

    /**
     * Solicitud de código OTP temporal de 6 dígitos para activación de cuenta y verificación de correo.
     * Puede invocarse tanto de forma pública (indicando email) como autenticada (extrayendo email del JWT).
     */
    @PostMapping(
            value = "/otp/send",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SendOtpResponse> sendOtp(
            @Valid @RequestBody(required = false) SendOtpRequest request,
            @AuthenticationPrincipal UserPrincipal currentUser,
            HttpServletRequest httpRequest) {
        String clientIp = resolveClientIp(httpRequest);
        return ResponseEntity.ok(accountActivationService.sendOtp(request, clientIp, currentUser));
    }

    /**
     * Verificación del código OTP para confirmar el correo electrónico y habilitar la cuenta.
     */
    @PostMapping(
            value = "/otp/verify",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<VerifyOtpResponse> verifyOtp(
            @Valid @RequestBody VerifyOtpRequest request,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(accountActivationService.verifyOtp(request, currentUser));
    }
}
