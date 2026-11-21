package com.compadres.auth.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import com.compadres.shared.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AuthUserRepository {

    private final JdbcClient jdbcClient;

    private static final String BASE_SELECT_USER = """
            SELECT
                u.user_id,
                u.email,
                u.password,
                u.enabled,
                u.role::text AS role,
                u.email_verified,
                u.phone_verified,
                ud.user_detail_id,
                ud.legal_representative,
                ud.phone,
                ud.url_image
            FROM users u
            LEFT JOIN user_details ud ON ud.user_id = u.user_id
            WHERE u.deleted_at IS NULL
            """;

    public Optional<UserPrincipal> findByEmailOrPhone(String identifier) {
        String sql = BASE_SELECT_USER + " AND (LOWER(u.email) = LOWER(:identifier) OR ud.phone = :identifier)";
        return jdbcClient.sql(sql)
                .param("identifier", identifier)
                .query(this::mapUserPrincipal)
                .optional();
    }

    public Optional<UserPrincipal> findByEmail(String email) {
        String sql = BASE_SELECT_USER + " AND LOWER(u.email) = LOWER(:email)";
        return jdbcClient.sql(sql)
                .param("email", email)
                .query(this::mapUserPrincipal)
                .optional();
    }

    public Optional<UserPrincipal> findByPhone(String phone) {
        String sql = BASE_SELECT_USER + " AND ud.phone = :phone";
        return jdbcClient.sql(sql)
                .param("phone", phone)
                .query(this::mapUserPrincipal)
                .optional();
    }

    /**
     * Verifica que el proyecto exista y tenga asignado como cliente a {@code clientUserId}.
     */
    public boolean existsProjectForClient(UUID projectId, UUID clientUserId) {
        String sql = """
                SELECT EXISTS (
                    SELECT 1 FROM projects
                    WHERE project_id = :projectId
                      AND user_client = :clientUserId
                )
                """;
        return Boolean.TRUE.equals(jdbcClient.sql(sql)
                .param("projectId", projectId)
                .param("clientUserId", clientUserId)
                .query(Boolean.class)
                .single());
    }

    public UserPrincipal createUserWithDetails(
            String email,
            String encodedPassword,
            String role,
            boolean enabled,
            String legalRepresentative,
            String phone) {

        String insertUserSql = """
                INSERT INTO users (email, password, enabled, role)
                VALUES (:email, :password, :enabled, CAST(:role AS role_type))
                RETURNING user_id
                """;

        UUID userId = jdbcClient.sql(insertUserSql)
                .param("email", email)
                .param("password", encodedPassword)
                .param("enabled", enabled)
                .param("role", role)
                .query(UUID.class)
                .single();

        String insertDetailsSql = """
                INSERT INTO user_details (user_id, legal_representative, phone)
                VALUES (:userId, :legalRepresentative, :phone)
                RETURNING user_detail_id
                """;

        UUID userDetailId = jdbcClient.sql(insertDetailsSql)
                .param("userId", userId)
                .param("legalRepresentative", legalRepresentative)
                .param("phone", phone)
                .query(UUID.class)
                .single();

        return new UserPrincipal(
                userId,
                email,
                encodedPassword,
                enabled,
                role,
                userDetailId,
                legalRepresentative,
                phone,
                null,
                false,
                false);
    }

    /**
     * Activa una cuenta cliente pre-registrada que aún no está habilitada.
     * <p>
     * Conserva la contraseña si el usuario ya la había establecido (por ejemplo, cuando el
     * cliente se auto-registró por su cuenta) y solo la escribe si estaba vacía.
     * <p>
     * La guardia SQL ({@code role = 'CLIENT' AND enabled = FALSE}) impide sobrescribir cuentas
     * del personal o cuentas ya activas, incluso ante condiciones de carrera.
     *
     * @throws DuplicateKeyException si la cuenta ya no es reutilizable para registro
     */
    public UserPrincipal activateExistingUser(
            UUID userId,
            String email,
            String encodedPassword,
            String legalRepresentative,
            String phone) {

        String updateUserSql = """
                UPDATE users
                SET email = COALESCE(:email, email),
                    password = COALESCE(password, :password),
                    enabled = TRUE,
                    updated_at = NOW()
                WHERE user_id = :userId
                  AND role = 'CLIENT'
                  AND enabled = FALSE
                  AND deleted_at IS NULL
                """;

        int updated = jdbcClient.sql(updateUserSql)
                .param("email", email)
                .param("password", encodedPassword)
                .param("userId", userId)
                .update();

        if (updated == 0) {
            throw new DuplicateKeyException("La cuenta ya no es reutilizable para registro");
        }

        String updateDetailsSql = """
                UPDATE user_details
                SET phone = COALESCE(:phone, phone),
                    legal_representative = COALESCE(:legalRepresentative, legal_representative)
                WHERE user_id = :userId
                """;

        jdbcClient.sql(updateDetailsSql)
                .param("phone", phone)
                .param("legalRepresentative", legalRepresentative)
                .param("userId", userId)
                .update();

        String selectByIdSql = BASE_SELECT_USER + " AND u.user_id = :userId";
        return jdbcClient.sql(selectByIdSql)
                .param("userId", userId)
                .query(this::mapUserPrincipal)
                .single();
    }

    /**
     * Completa el auto-registro de una cuenta cliente pre-registrada: guarda la contraseña elegida por el
     * usuario, actualiza sus datos y <strong>activa la cuenta</strong> ({@code enabled = TRUE}) para que
     * pueda iniciar sesión de inmediato.
     */
    public UserPrincipal completePendingRegistration(
            UUID userId,
            String email,
            String encodedPassword,
            String legalRepresentative,
            String phone) {

        String updateUserSql = """
                UPDATE users
                SET email = COALESCE(:email, email),
                    password = :password,
                    enabled = TRUE,
                    updated_at = NOW()
                WHERE user_id = :userId
                """;

        jdbcClient.sql(updateUserSql)
                .param("email", email)
                .param("password", encodedPassword)
                .param("userId", userId)
                .update();

        String updateDetailsSql = """
                UPDATE user_details
                SET phone = COALESCE(:phone, phone),
                    legal_representative = COALESCE(:legalRepresentative, legal_representative)
                WHERE user_id = :userId
                """;

        jdbcClient.sql(updateDetailsSql)
                .param("phone", phone)
                .param("legalRepresentative", legalRepresentative)
                .param("userId", userId)
                .update();

        String selectByIdSql = BASE_SELECT_USER + " AND u.user_id = :userId";
        return jdbcClient.sql(selectByIdSql)
                .param("userId", userId)
                .query(this::mapUserPrincipal)
                .single();
    }

    // =========================================================================
    // RECUPERACIÓN DE CONTRASEÑA (PASSWORD RESET TOKENS)
    // =========================================================================
    public record PasswordResetTokenRecord(
            UUID tokenId,
            UUID userId,
            String codeHash,
            OffsetDateTime expiresAt,
            boolean used,
            int attempts,
            OffsetDateTime createdAt
    ) {
        public PasswordResetTokenRecord(
                UUID tokenId,
                UUID userId,
                String codeHash,
                OffsetDateTime expiresAt,
                boolean used,
                int attempts
        ) {
            this(tokenId, userId, codeHash, expiresAt, used, attempts, OffsetDateTime.now());
        }
    }

    public void invalidateActivePasswordResetTokens(UUID userId) {
        String sql = """
                UPDATE password_reset_tokens
                SET used = TRUE
                WHERE user_id = :userId
                  AND used = FALSE
                """;
        jdbcClient.sql(sql)
                .param("userId", userId)
                .update();
    }

    public UUID createPasswordResetToken(UUID userId, String codeHash, OffsetDateTime expiresAt) {
        String sql = """
                INSERT INTO password_reset_tokens (user_id, code_hash, expires_at)
                VALUES (:userId, :codeHash, :expiresAt)
                RETURNING token_id
                """;
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .param("codeHash", codeHash)
                .param("expiresAt", expiresAt)
                .query(UUID.class)
                .single();
    }

    public Optional<PasswordResetTokenRecord> findActivePasswordResetToken(UUID userId) {
        String sql = """
                SELECT token_id, user_id, code_hash, expires_at, used, attempts, created_at
                FROM password_reset_tokens
                WHERE user_id = :userId
                  AND used = FALSE
                  AND expires_at > NOW()
                ORDER BY created_at DESC
                LIMIT 1
                """;
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .query((rs, rowNum) -> new PasswordResetTokenRecord(
                        rs.getObject("token_id", UUID.class),
                        rs.getObject("user_id", UUID.class),
                        rs.getString("code_hash"),
                        rs.getObject("expires_at", OffsetDateTime.class),
                        rs.getBoolean("used"),
                        rs.getInt("attempts"),
                        rs.getObject("created_at", OffsetDateTime.class)))
                .optional();
    }

    public void incrementResetTokenAttempts(UUID tokenId, boolean markUsed) {
        String sql = """
                UPDATE password_reset_tokens
                SET attempts = attempts + 1,
                    used = CASE WHEN :markUsed THEN TRUE ELSE used END
                WHERE token_id = :tokenId
                """;
        jdbcClient.sql(sql)
                .param("tokenId", tokenId)
                .param("markUsed", markUsed)
                .update();
    }

    public void markResetTokenAsUsed(UUID tokenId) {
        String sql = """
                UPDATE password_reset_tokens
                SET used = TRUE
                WHERE token_id = :tokenId
                """;
        jdbcClient.sql(sql)
                .param("tokenId", tokenId)
                .update();
    }

    public void updatePassword(UUID userId, String encodedPassword) {
        String sql = """
                UPDATE users
                SET password = :password,
                    updated_at = NOW()
                WHERE user_id = :userId
                """;
        jdbcClient.sql(sql)
                .param("password", encodedPassword)
                .param("userId", userId)
                .update();
    }

    // =========================================================================
    // VERIFICACIÓN DE CORREO / ACTIVACIÓN DE CUENTA (EMAIL VERIFICATION TOKENS)
    // =========================================================================
    public record EmailVerificationTokenRecord(
            UUID tokenId,
            UUID userId,
            String codeHash,
            OffsetDateTime expiresAt,
            boolean used,
            int attempts,
            OffsetDateTime createdAt
    ) {
        public EmailVerificationTokenRecord(
                UUID tokenId,
                UUID userId,
                String codeHash,
                OffsetDateTime expiresAt,
                boolean used,
                int attempts
        ) {
            this(tokenId, userId, codeHash, expiresAt, used, attempts, OffsetDateTime.now());
        }
    }

    public void invalidateActiveEmailVerificationTokens(UUID userId) {
        String sql = """
                UPDATE email_verification_tokens
                SET used = TRUE
                WHERE user_id = :userId
                  AND used = FALSE
                """;
        jdbcClient.sql(sql)
                .param("userId", userId)
                .update();
    }

    public UUID createEmailVerificationToken(UUID userId, String codeHash, OffsetDateTime expiresAt) {
        String sql = """
                INSERT INTO email_verification_tokens (user_id, code_hash, expires_at)
                VALUES (:userId, :codeHash, :expiresAt)
                RETURNING token_id
                """;
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .param("codeHash", codeHash)
                .param("expiresAt", expiresAt)
                .query(UUID.class)
                .single();
    }

    public Optional<EmailVerificationTokenRecord> findActiveEmailVerificationToken(UUID userId) {
        String sql = """
                SELECT token_id, user_id, code_hash, expires_at, used, attempts, created_at
                FROM email_verification_tokens
                WHERE user_id = :userId
                  AND used = FALSE
                  AND expires_at > NOW()
                ORDER BY created_at DESC
                LIMIT 1
                """;
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .query((rs, rowNum) -> new EmailVerificationTokenRecord(
                        rs.getObject("token_id", UUID.class),
                        rs.getObject("user_id", UUID.class),
                        rs.getString("code_hash"),
                        rs.getObject("expires_at", OffsetDateTime.class),
                        rs.getBoolean("used"),
                        rs.getInt("attempts"),
                        rs.getObject("created_at", OffsetDateTime.class)))
                .optional();
    }

    public void incrementEmailVerificationTokenAttempts(UUID tokenId, boolean markUsed) {
        String sql = """
                UPDATE email_verification_tokens
                SET attempts = attempts + 1,
                    used = CASE WHEN :markUsed THEN TRUE ELSE used END
                WHERE token_id = :tokenId
                """;
        jdbcClient.sql(sql)
                .param("tokenId", tokenId)
                .param("markUsed", markUsed)
                .update();
    }

    public void markEmailVerificationTokenAsUsed(UUID tokenId) {
        String sql = """
                UPDATE email_verification_tokens
                SET used = TRUE
                WHERE token_id = :tokenId
                """;
        jdbcClient.sql(sql)
                .param("tokenId", tokenId)
                .update();
    }

    public void markEmailAsVerified(UUID userId) {
        String sql = """
                UPDATE users
                SET email_verified = TRUE,
                    enabled = TRUE,
                    updated_at = NOW()
                WHERE user_id = :userId
                """;
        jdbcClient.sql(sql)
                .param("userId", userId)
                .update();
    }

    private UserPrincipal mapUserPrincipal(ResultSet rs, int rowNum) throws SQLException {
        return new UserPrincipal(
                rs.getObject("user_id", UUID.class),
                rs.getString("email"),
                rs.getString("password"),
                rs.getBoolean("enabled"),
                rs.getString("role"),
                rs.getObject("user_detail_id", UUID.class),
                rs.getString("legal_representative"),
                rs.getString("phone"),
                rs.getString("url_image"),
                rs.getBoolean("email_verified"),
                rs.getBoolean("phone_verified"));
    }
}
