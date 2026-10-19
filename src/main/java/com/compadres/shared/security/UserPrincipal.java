package com.compadres.shared.security;

import java.util.Collection;
import java.util.List;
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
        String urlImage
) implements UserDetails {

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        String normalizedRole = (role != null && !role.isBlank()) ? role.toUpperCase() : "PUBLIC";
        // Se agrega tanto el rol específico (ROLE_EMPLOYEE / ROLE_CLIENT) como ROLE_ADMIN para retrocompatibilidad
        if ("EMPLOYEE".equals(normalizedRole) || "CLIENT".equals(normalizedRole)) {
            return List.of(
                    new SimpleGrantedAuthority("ROLE_" + normalizedRole),
                    new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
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
}
