package com.compadres.shared.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    @Test
    @DisplayName("validateSecretConfiguration rechaza secretos menores a 32 bytes")
    void shouldRejectShortSecret() {
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", "clave-demasiado-corta");
        ReflectionTestUtils.setField(jwtService, "environment", new MockEnvironment().withProperty("spring.profiles.active", "dev"));

        assertThatThrownBy(jwtService::validateSecretConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("al menos 32 bytes");
    }

    @Test
    @DisplayName("validateSecretConfiguration rechaza el secreto de desarrollo por defecto cuando el perfil 'prod' está activo")
    void shouldRejectDevFallbackSecretInProdProfile() {
        JwtService jwtService = new JwtService();
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        ReflectionTestUtils.setField(jwtService, "secret", JwtService.DEV_FALLBACK_SECRET);
        ReflectionTestUtils.setField(jwtService, "environment", env);

        assertThatThrownBy(jwtService::validateSecretConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("perfil 'prod'");
    }

    @Test
    @DisplayName("validateSecretConfiguration permite un secreto fuerte de 32+ bytes en perfil 'prod'")
    void shouldAllowStrongSecretInProdProfile() {
        JwtService jwtService = new JwtService();
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        ReflectionTestUtils.setField(jwtService, "secret", "prod-strong-random-jwt-secret-key-2026-compadres!");
        ReflectionTestUtils.setField(jwtService, "environment", env);

        assertThatCode(jwtService::validateSecretConfiguration)
                .doesNotThrowAnyException();
    }
}
