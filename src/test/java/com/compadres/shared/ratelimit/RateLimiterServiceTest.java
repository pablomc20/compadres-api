package com.compadres.shared.ratelimit;

import com.compadres.shared.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimiterServiceTest {

    private RateLimiterService rateLimiterService;
    private MutableClock clock;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-11-02T10:00:00Z"), ZoneId.of("UTC"));
        // Cooldown: 60s, Max por hora: 5, Max por IP: 10/min
        rateLimiterService = new RateLimiterService(60, 5, 10, clock);
    }

    @Test
    @DisplayName("checkIdentifierRateLimit: primera petición es permitida y registra timestamp")
    void firstIdentifierRequestIsAllowed() {
        assertThatCode(() -> rateLimiterService.checkIdentifierRateLimit("cliente@example.com"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("checkIdentifierRateLimit: segunda petición antes de 60s arroja RateLimitExceededException")
    void secondIdentifierRequestWithinCooldownThrowsException() {
        rateLimiterService.checkIdentifierRateLimit("cliente@example.com");

        // Avanzar el reloj 15 segundos (cooldown de 60s no cumplido)
        clock.advanceSeconds(15);

        assertThatThrownBy(() -> rateLimiterService.checkIdentifierRateLimit("cliente@example.com"))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Has solicitado un código recientemente")
                .hasMessageContaining("45 segundos")
                .extracting(ex -> ((RateLimitExceededException) ex).getRetryAfterSeconds())
                .isEqualTo(45L);
    }

    @Test
    @DisplayName("checkIdentifierRateLimit: petición tras cumplirse el cooldown es permitida")
    void identifierRequestAfterCooldownIsAllowed() {
        rateLimiterService.checkIdentifierRateLimit("cliente@example.com");

        // Avanzar el reloj 61 segundos (cooldown superado)
        clock.advanceSeconds(61);

        assertThatCode(() -> rateLimiterService.checkIdentifierRateLimit("cliente@example.com"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("checkIdentifierRateLimit: normaliza mayúsculas y espacios en el identificador")
    void normalizesIdentifierForCooldown() {
        rateLimiterService.checkIdentifierRateLimit(" Cliente@Example.COM ");

        clock.advanceSeconds(20);

        assertThatThrownBy(() -> rateLimiterService.checkIdentifierRateLimit("cliente@example.com"))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Has solicitado un código recientemente");
    }

    @Test
    @DisplayName("checkIdentifierRateLimit: bloquea al superar el límite máximo de 5 peticiones por hora")
    void blocksWhenExceedingHourlyLimit() {
        String email = "heavy.user@example.com";

        // Realizar 5 peticiones espaciadas respetando el cooldown de 60s
        for (int i = 0; i < 5; i++) {
            rateLimiterService.checkIdentifierRateLimit(email);
            clock.advanceSeconds(65);
        }

        // Intento 6 dentro de la misma hora: debe fallar por límite horario
        assertThatThrownBy(() -> rateLimiterService.checkIdentifierRateLimit(email))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Has superado el límite de intentos de recuperación permitidos por hora");
    }

    @Test
    @DisplayName("checkIpRateLimit: permite hasta 10 peticiones por minuto y rechaza la 11ª")
    void ipRateLimitEnforcesTenRequestsPerMinute() {
        String clientIp = "192.168.1.100";

        for (int i = 0; i < 10; i++) {
            assertThatCode(() -> rateLimiterService.checkIpRateLimit(clientIp))
                    .doesNotThrowAnyException();
        }

        // La 11ª petición dentro del mismo minuto debe ser rechazada
        assertThatThrownBy(() -> rateLimiterService.checkIpRateLimit(clientIp))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Demasiadas solicitudes de recuperación de contraseña desde esta dirección IP")
                .extracting(ex -> ((RateLimitExceededException) ex).getStatusCode())
                .isEqualTo(429);
    }

    @Test
    @DisplayName("cleanupExpiredEntries: descarta registros con más de 1 hora de inactividad y libera los mapas en memoria")
    void cleanupRemovesOldEntries() {
        rateLimiterService.checkIdentifierRateLimit("test@example.com");
        rateLimiterService.checkIpRateLimit("10.0.0.1");

        assertThat(rateLimiterService.trackedIdentifiersCount()).isEqualTo(1);
        assertThat(rateLimiterService.trackedIpsCount()).isEqualTo(1);

        // Avanzar el reloj 2 horas
        clock.advanceSeconds(7200);

        rateLimiterService.cleanupExpiredEntries();

        assertThat(rateLimiterService.trackedIdentifiersCount()).isZero();
        assertThat(rateLimiterService.trackedIpsCount()).isZero();

        // Tras la limpieza, la siguiente petición debe permitirse como nueva
        assertThatCode(() -> rateLimiterService.checkIdentifierRateLimit("test@example.com"))
                .doesNotThrowAnyException();
    }

    /**
     * Reloj mutable simple para tests deterministas de tiempo.
     */
    private static final class MutableClock extends Clock {
        private Instant currentInstant;
        private final ZoneId zone;

        MutableClock(Instant initial, ZoneId zone) {
            this.currentInstant = initial;
            this.zone = zone;
        }

        void advanceSeconds(long seconds) {
            this.currentInstant = this.currentInstant.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(currentInstant, zone);
        }

        @Override
        public Instant instant() {
            return currentInstant;
        }
    }
}
