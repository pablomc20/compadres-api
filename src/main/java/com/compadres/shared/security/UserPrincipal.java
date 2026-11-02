package com.compadres.shared.security;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public record UserPrincipal(
        UUID userId,
        String email,
        String password,
        boolean enabled,
        String role,
        UUID userDetailId,
        String legalRepresentative,
        String phone,
        String urlImage,
        boolean emailVerified,
        boolean phoneVerified
) implements UserDetails {

    /**
     * Autoridades derivadas del rol del usuario.
     * <p>
     * {@code ADMIN} posee tanto {@code ROLE_ADMIN} como {@code ROLE_EMPLOYEE} (permisos absolutos);
     * el personal operativo ({@code EMPLOYEE}) posee {@code ROLE_EMPLOYEE}; y los clientes se quedan
     * únicamente con {@code ROLE_CLIENT}.
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        String normalizedRole = (role != null && !role.isBlank()) ? role.toUpperCase(Locale.ROOT) : "PUBLIC";
        return switch (normalizedRole) {
            case "ADMIN" -> List.of(
                    new SimpleGrantedAuthority("ROLE_ADMIN"),
                    new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
            case "EMPLOYEE" -> List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
            case "CLIENT" -> List.of(new SimpleGrantedAuthority("ROLE_CLIENT"));
            default -> List.of(new SimpleGrantedAuthority("ROLE_USER"));
        };
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        if (phone != null && !phone.isBlank()) {
            return phone;
        }
        return email != null ? email : userId.toString();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * La cuenta está activa cuando puede iniciar sesión (usuario habilitado).
     */
    public boolean isActive() {
        return enabled;
    }

    /**
     * Personal de la empresa ({@code EMPLOYEE} o {@code ADMIN}), con permisos operativos sobre
     * clientes y proyectos.
     */
    public boolean isEmployee() {
        return "EMPLOYEE".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role);
    }

    /**
     * Administrador general del sistema con permisos absolutos (ej. gestión de catálogos).
     */
    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
}
