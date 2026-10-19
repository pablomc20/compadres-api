package com.compadres.auth.service;

import com.compadres.auth.dto.AuthResponse;
import com.compadres.auth.dto.LoginRequest;
import com.compadres.auth.dto.RegisterRequest;
import com.compadres.auth.repository.AuthUserRepository;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.security.JwtService;
import com.compadres.shared.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final AuthUserRepository authUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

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

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeNullable(request.email());
        String phone = normalizeNullable(request.phone());

        if (email == null && phone == null) {
            throw new DataValidationException("Se requiere un email o teléfono para el registro.");
        }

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

        String encodedPassword = passwordEncoder.encode(request.password());

        try {
            UserPrincipal savedUser;
            if (existingUser != null) {
                // Activa cuenta pre-registrada por un empleado al darle de alta un proyecto
                savedUser = authUserRepository.activateExistingUser(
                        existingUser.userId(),
                        email,
                        encodedPassword,
                        request.name().trim(),
                        phone);
            } else {
                savedUser = authUserRepository.createUserWithDetails(
                        email,
                        encodedPassword,
                        "CLIENT",
                        true,
                        request.name().trim(),
                        phone);
            }

            String token = jwtService.generateToken(savedUser);
            return toAuthResponse(savedUser, token);
        } catch (DuplicateKeyException ex) {
            throw new DataValidationException("El correo o teléfono ya está en uso por otro usuario.");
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
                .build();
    }

    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
