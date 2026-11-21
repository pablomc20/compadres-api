package com.compadres.shared.ratelimit;

import com.compadres.shared.exception.RateLimitExceededException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Servicio de control de frecuencia (Rate Limiting y Cooldown) para la recuperación de contraseñas.
 * <p>
 * Implementa una ventana deslizante concurrente en memoria basada en hilos ligeros y operaciones
 * atómicas, aplicando límites independientes por identificador (correo/teléfono) y por dirección IP.
 */
@Slf4j
@Service
public class RateLimiterService {

    private final long cooldownSeconds;
    private final int maxAttemptsPerHour;
    private final int ipRequestsPerMinute;
    private Clock clock;

    private final Map<String, IdentifierTracker> identifierTrackers = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> ipTrackers = new ConcurrentHashMap<>();

    private static final long ONE_HOUR_MILLIS = 3_600_000L;
    private static final long ONE_MINUTE_MILLIS = 60_000L;

    public RateLimiterService() {
        this(60, 5, 10, Clock.systemUTC());
    }

    @Autowired
    public RateLimiterService(
            @Value("${app.security.rate-limit.forgot-password.cooldown-seconds:60}") long cooldownSeconds,
            @Value("${app.security.rate-limit.forgot-password.max-attempts-per-hour:5}") int maxAttemptsPerHour,
            @Value("${app.security.rate-limit.forgot-password.ip-requests-per-minute:10}") int ipRequestsPerMinute) {
        this(cooldownSeconds, maxAttemptsPerHour, ipRequestsPerMinute, Clock.systemUTC());
    }

    RateLimiterService(long cooldownSeconds, int maxAttemptsPerHour, int ipRequestsPerMinute, Clock clock) {
        this.cooldownSeconds = cooldownSeconds;
        this.maxAttemptsPerHour = maxAttemptsPerHour;
        this.ipRequestsPerMinute = ipRequestsPerMinute;
        this.clock = clock;
    }

    void setClock(Clock clock) {
        this.clock = clock;
    }

    /**
     * Valida el límite de peticiones por dirección IP del cliente (máx. {@code ipRequestsPerMinute} por minuto).
     *
     * @param clientIp Dirección IP del cliente solicitante.
     * @throws RateLimitExceededException si la IP excede el límite permitido por minuto.
     */
    public void checkIpRateLimit(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return;
        }

        String key = clientIp.trim();
        long now = clock.millis();

        ipTrackers.compute(key, (k, deque) -> {
            if (deque == null) {
                deque = new ArrayDeque<>();
            }

            // Remover marcas de tiempo anteriores a 1 minuto
            long windowStart = now - ONE_MINUTE_MILLIS;
            while (!deque.isEmpty() && deque.peekFirst() < windowStart) {
                deque.pollFirst();
            }

            if (deque.size() >= ipRequestsPerMinute) {
                long oldest = deque.peekFirst() != null ? deque.peekFirst() : now;
                long retryAfter = Math.max(1, (oldest + ONE_MINUTE_MILLIS - now + 999) / 1000);
                log.warn("Rate limit por IP superado para [{}]: {} peticiones en el último minuto", key, deque.size());
                throw new RateLimitExceededException(
                        "Demasiadas solicitudes de recuperación de contraseña desde esta dirección IP. Intente más tarde.",
                        retryAfter);
            }

            deque.addLast(now);
            return deque;
        });
    }

    /**
     * Valida el tiempo de enfriamiento (cooldown) y el límite horario para el identificador (correo o teléfono).
     * <p>
     * Se aplica de forma estricta ANTES de consultar si el usuario existe en la base de datos, garantizando
     * protección total contra la enumeración de cuentas.
     *
     * @param identifier Correo o teléfono ingresado por el usuario.
     * @throws RateLimitExceededException si está dentro del cooldown o superó el límite por hora.
     */
    public void checkIdentifierRateLimit(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return;
        }

        String key = identifier.trim().toLowerCase();
        long now = clock.millis();
        long cooldownMillis = cooldownSeconds * 1000L;

        identifierTrackers.compute(key, (k, tracker) -> {
            if (tracker == null) {
                tracker = new IdentifierTracker();
            }

            // 1. Validar Cooldown (tiempo mínimo entre solicitudes)
            long elapsedSinceLast = now - tracker.lastRequestTimestamp;
            if (tracker.lastRequestTimestamp > 0 && elapsedSinceLast < cooldownMillis) {
                long remainingSeconds = Math.max(1, (cooldownMillis - elapsedSinceLast + 999) / 1000);
                log.warn("Cooldown violado para identificador [{}]: faltan {} segundos", key, remainingSeconds);
                throw new RateLimitExceededException(
                        "Has solicitado un código recientemente. Por favor espera " + remainingSeconds
                                + " segundos antes de solicitar otro código.",
                        remainingSeconds);
            }

            // 2. Validar límite máximo de intentos en la última hora
            long windowStart = now - ONE_HOUR_MILLIS;
            while (!tracker.attemptTimestamps.isEmpty() && tracker.attemptTimestamps.peekFirst() < windowStart) {
                tracker.attemptTimestamps.pollFirst();
            }

            if (tracker.attemptTimestamps.size() >= maxAttemptsPerHour) {
                long oldest = tracker.attemptTimestamps.peekFirst() != null ? tracker.attemptTimestamps.peekFirst() : now;
                long retryAfter = Math.max(1, (oldest + ONE_HOUR_MILLIS - now + 999) / 1000);
                log.warn("Límite horario de recuperación superado para [{}]: {} intentos en la última hora", key, tracker.attemptTimestamps.size());
                throw new RateLimitExceededException(
                        "Has superado el límite de intentos de recuperación permitidos por hora. Por favor intenta más tarde.",
                        retryAfter);
            }

            tracker.lastRequestTimestamp = now;
            tracker.attemptTimestamps.addLast(now);
            return tracker;
        });
    }

    /**
     * Limpieza periódica cada 5 minutos para descartar identificadores e IPs inactivas y liberar memoria.
     */
    @Scheduled(fixedRate = 300_000)
    public void cleanupExpiredEntries() {
        long now = clock.millis();
        long hourCutoff = now - ONE_HOUR_MILLIS;
        long minuteCutoff = now - ONE_MINUTE_MILLIS;

        for (String key : identifierTrackers.keySet()) {
            identifierTrackers.computeIfPresent(key, (k, tracker) -> {
                while (!tracker.attemptTimestamps.isEmpty() && tracker.attemptTimestamps.peekFirst() < hourCutoff) {
                    tracker.attemptTimestamps.pollFirst();
                }
                return ((now - tracker.lastRequestTimestamp > ONE_HOUR_MILLIS) && tracker.attemptTimestamps.isEmpty())
                        ? null
                        : tracker;
            });
        }

        for (String key : ipTrackers.keySet()) {
            ipTrackers.computeIfPresent(key, (k, deque) -> {
                while (!deque.isEmpty() && deque.peekFirst() < minuteCutoff) {
                    deque.pollFirst();
                }
                return deque.isEmpty() ? null : deque;
            });
        }
    }

    int trackedIdentifiersCount() {
        return identifierTrackers.size();
    }

    int trackedIpsCount() {
        return ipTrackers.size();
    }

    public void clear() {
        identifierTrackers.clear();
        ipTrackers.clear();
    }

    private static final class IdentifierTracker {
        private long lastRequestTimestamp = 0;
        private final Deque<Long> attemptTimestamps = new ArrayDeque<>();
    }
}
