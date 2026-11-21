package com.compadres.shared.security;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import javax.crypto.SecretKey;

import com.compadres.shared.exception.AuthenticationException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    static final String DEV_FALLBACK_SECRET =
            "compadres-secret-key-must-be-at-least-32-bytes-long-for-hs256";
    private static final int MIN_SECRET_BYTES = 32;

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration:86400000}")
    private long jwtExpirationInMs;

    @Autowired(required = false)
    private Environment environment;

    @PostConstruct
    void validateSecretConfiguration() {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("La propiedad 'jwt.secret' (JWT_SECRET) no puede estar vacía.");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "La propiedad 'jwt.secret' (JWT_SECRET) debe tener al menos 32 bytes para HS256.");
        }
        if (isProdProfileActive() && DEV_FALLBACK_SECRET.equals(secret.trim())) {
            throw new IllegalStateException(
                    "No se permite iniciar en perfil 'prod' con el valor de desarrollo por defecto en JWT_SECRET.");
        }
    }

    private boolean isProdProfileActive() {
        if (environment == null) {
            return false;
        }
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> "prod".equalsIgnoreCase(profile) || "production".equalsIgnoreCase(profile));
    }

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            throw AuthenticationException.invalidToken();
        }
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public String generateToken(UserPrincipal userPrincipal) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userPrincipal.userId().toString());
        claims.put("role", userPrincipal.role());
        return createToken(claims, userPrincipal.getUsername());
    }

    public String createToken(Map<String, Object> extraClaims, String subject) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claims(extraClaims)
                .subject(subject)
                .issuedAt(new Date(now))
                .expiration(new Date(now + jwtExpirationInMs))
                .signWith(getSigningKey())
                .compact();
    }

    public boolean validateToken(String token, UserDetails userDetails) {
        final String subject = extractUsername(token);
        if (isTokenExpired(token)) {
            return false;
        }
        if (userDetails instanceof UserPrincipal principal) {
            return subject.equals(principal.getUsername())
                    || subject.equals(principal.email())
                    || subject.equals(principal.phone())
                    || subject.equals(principal.userId().toString());
        }
        return subject.equals(userDetails.getUsername());
    }
}
