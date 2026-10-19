package com.compadres.auth.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

import com.compadres.shared.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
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
                null);
    }

    public UserPrincipal activateExistingUser(
            UUID userId,
            String email,
            String encodedPassword,
            String legalRepresentative,
            String phone) {

        String updateUserSql = """
                UPDATE users
                SET email = COALESCE(:email, email),
                    password = COALESCE(:password, password),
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
                rs.getString("url_image"));
    }
}
