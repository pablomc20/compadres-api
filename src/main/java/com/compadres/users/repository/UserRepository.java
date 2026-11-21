package com.compadres.users.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.compadres.users.dto.AddressRequest;
import com.compadres.users.dto.AddressResponse;
import com.compadres.users.dto.UserClientResponse;
import com.compadres.users.dto.UserDetailsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UserRepository {

    private final JdbcClient jdbcClient;

    public Optional<UserDetailsResponse> findUserDetailsById(UUID userId) {
        String sql = """
                SELECT
                    u.email,
                    ud.phone,
                    ud.legal_representative,
                    ud.tax_id,
                    ud.person_type::text AS person_type,
                    ud.legal_name,
                    ud.url_image,
                    CASE
                        WHEN img.image_id IS NOT NULL
                        THEN '/images/file/' || img.filename || '_orig' || COALESCE(img.ext, '')
                        ELSE NULL
                    END AS signature_url
                FROM users u
                INNER JOIN user_details ud ON ud.user_id = u.user_id
                LEFT JOIN images img ON img.image_id = u.signature_image_id
                WHERE u.user_id = :userId
                  AND u.deleted_at IS NULL
                """;
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .query(UserDetailsResponse.class)
                .optional();
    }

    public List<UserClientResponse> findAllClients() {
        String sql = """
                SELECT
                    u.user_id::text AS id,
                    ud.legal_representative AS name,
                    CASE
                        WHEN img.image_id IS NOT NULL
                        THEN '/images/file/' || img.filename || '_orig' || COALESCE(img.ext, '')
                        ELSE NULL
                    END AS signature_url,
                    u.email,
                    ud.phone
                FROM users u
                INNER JOIN user_details ud ON ud.user_id = u.user_id
                LEFT JOIN images img ON img.image_id = u.signature_image_id
                WHERE u.role = 'CLIENT'
                  AND u.deleted_at IS NULL
                ORDER BY ud.legal_representative
                """;
        return jdbcClient.sql(sql)
                .query(UserClientResponse.class)
                .list();
    }

    public boolean existsActiveUserById(UUID userId) {
        String sql = """
                SELECT EXISTS (
                    SELECT 1 FROM users
                    WHERE user_id = :userId
                      AND deleted_at IS NULL
                )
                """;
        return Boolean.TRUE.equals(jdbcClient.sql(sql)
                .param("userId", userId)
                .query(Boolean.class)
                .single());
    }

    public boolean existsImageById(UUID imageId) {
        String sql = """
                SELECT EXISTS (
                    SELECT 1 FROM images
                    WHERE image_id = :imageId
                )
                """;
        return Boolean.TRUE.equals(jdbcClient.sql(sql)
                .param("imageId", imageId)
                .query(Boolean.class)
                .single());
    }

    public int updateUserSignatureImage(UUID userId, UUID imageId) {
        String sql = """
                UPDATE users
                SET signature_image_id = :imageId,
                    updated_at = NOW()
                WHERE user_id = :userId
                  AND deleted_at IS NULL
                """;
        return jdbcClient.sql(sql)
                .param("imageId", imageId)
                .param("userId", userId)
                .update();
    }

    /**
     * Estado mínimo de una cuenta activa (no eliminada) necesario para decidir
     * si quien llama puede gestionarla.
     */
    public record AccountState(boolean enabled, String role) {
    }

    public Optional<AccountState> findAccountState(UUID userId) {
        String sql = "SELECT enabled, role::text AS role FROM users WHERE user_id = :userId AND deleted_at IS NULL";
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .query((rs, rowNum) -> new AccountState(rs.getBoolean("enabled"), rs.getString("role")))
                .optional();
    }

    public Optional<UUID> findUserDetailIdByUserId(UUID userId) {
        String sql = """
                SELECT ud.user_detail_id
                FROM user_details ud
                INNER JOIN users u ON u.user_id = ud.user_id
                WHERE u.user_id = :userId
                  AND u.deleted_at IS NULL
                """;
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .query(UUID.class)
                .optional();
    }

    public UUID createPreRegisteredClient(
            String email,
            String phone,
            String legalRepresentative,
            String taxId,
            String personType,
            String legalName) {

        String insertUserSql = """
                INSERT INTO users (email, password, enabled, role)
                VALUES (:email, NULL, FALSE, 'CLIENT')
                RETURNING user_id
                """;

        UUID userId = jdbcClient.sql(insertUserSql)
                .param("email", email)
                .query(UUID.class)
                .single();

        String insertDetailsSql = """
                INSERT INTO user_details (user_id, phone, legal_representative, tax_id, person_type, legal_name)
                VALUES (:userId, :phone, :legalRepresentative, :taxId, CAST(:personType AS legal_person_type), :legalName)
                """;

        jdbcClient.sql(insertDetailsSql)
                .param("userId", userId)
                .param("phone", phone)
                .param("legalRepresentative", legalRepresentative)
                .param("taxId", taxId)
                .param("personType", personType)
                .param("legalName", legalName)
                .update();

        return userId;
    }

    /**
     * Actualiza la cuenta y sus datos de detalle.
     * <p>
     * Si {@code allowStaffTarget} es {@code false}, solo se modifican cuentas con rol
     * {@code CLIENT} (guardia en SQL como defensa en profundidad frente a condiciones de carrera).
     *
     * @return número de filas de {@code users} actualizadas (0 si la cuenta no existe o no es gestionable)
     */
    public int patchUserAndDetails(
            UUID userId,
            String email,
            String encodedPassword,
            String phone,
            String legalRepresentative,
            String taxId,
            String personType,
            String legalName,
            boolean allowStaffTarget) {

        String updateUserSql = """
                UPDATE users
                SET email = COALESCE(:email, email),
                    password = COALESCE(:password, password),
                    updated_at = NOW()
                WHERE user_id = :userId
                  AND deleted_at IS NULL
                  AND (:allowStaff OR role = 'CLIENT')
                """;

        int updated = jdbcClient.sql(updateUserSql)
                .param("email", email)
                .param("password", encodedPassword)
                .param("userId", userId)
                .param("allowStaff", allowStaffTarget)
                .update();

        if (updated == 0) {
            return 0;
        }

        String updateDetailsSql = """
                UPDATE user_details
                SET phone = COALESCE(:phone, phone),
                    legal_representative = COALESCE(:legalRepresentative, legal_representative),
                    tax_id = COALESCE(:taxId, tax_id),
                    person_type = COALESCE(CAST(:personType AS legal_person_type), person_type),
                    legal_name = COALESCE(:legalName, legal_name)
                WHERE user_id = :userId
                  AND EXISTS (
                      SELECT 1 FROM users u
                      WHERE u.user_id = :userId
                        AND (:allowStaff OR u.role = 'CLIENT')
                  )
                """;

        jdbcClient.sql(updateDetailsSql)
                .param("phone", phone)
                .param("legalRepresentative", legalRepresentative)
                .param("taxId", taxId)
                .param("personType", personType)
                .param("legalName", legalName)
                .param("userId", userId)
                .param("allowStaff", allowStaffTarget)
                .update();

        return updated;
    }

    /**
     * Baja lógica de una cuenta. Si {@code allowStaffTarget} es {@code false},
     * solo se pueden dar de baja cuentas con rol {@code CLIENT}.
     */
    public int softDeleteUser(UUID userId, boolean allowStaffTarget) {
        String sql = """
                UPDATE users
                SET enabled = FALSE,
                    deleted_at = NOW(),
                    updated_at = NOW()
                WHERE user_id = :userId
                  AND deleted_at IS NULL
                  AND (:allowStaff OR role = 'CLIENT')
                """;
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .param("allowStaff", allowStaffTarget)
                .update();
    }

    // =========================================================================
    // DIRECCIONES (ADDRESSES + reemplazo de fn_get_address)
    // =========================================================================
    public List<AddressResponse> findAddressesByUserId(UUID userId) {
        String sql = """
                SELECT
                    a.address_id,
                    a.street,
                    a.number,
                    a.interior_number,
                    a.neighborhood,
                    a.city,
                    a.state,
                    a.country,
                    a.zip_code
                FROM addresses a
                INNER JOIN user_details ud ON ud.user_detail_id = a.user_detail_id
                INNER JOIN users u ON u.user_id = ud.user_id
                WHERE u.user_id = :userId
                  AND u.deleted_at IS NULL
                ORDER BY a.created_at DESC
                """;
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .query(this::mapAddressResponse)
                .list();
    }

    public Optional<AddressResponse> findAddressByIdAndUserId(UUID addressId, UUID userId) {
        String sql = """
                SELECT
                    a.address_id,
                    a.street,
                    a.number,
                    a.interior_number,
                    a.neighborhood,
                    a.city,
                    a.state,
                    a.country,
                    a.zip_code
                FROM addresses a
                INNER JOIN user_details ud ON ud.user_detail_id = a.user_detail_id
                INNER JOIN users u ON u.user_id = ud.user_id
                WHERE a.address_id = :addressId
                  AND u.user_id = :userId
                  AND u.deleted_at IS NULL
                """;
        return jdbcClient.sql(sql)
                .param("addressId", addressId)
                .param("userId", userId)
                .query(this::mapAddressResponse)
                .optional();
    }

    public AddressResponse createAddress(UUID userDetailId, AddressRequest request, String country) {
        String sql = """
                INSERT INTO addresses (
                    street, number, interior_number, neighborhood, city, state, country, zip_code, user_detail_id
                )
                VALUES (
                    :street, :number, :interiorNumber, :neighborhood, :city, :state, :country, :zipCode, :userDetailId
                )
                RETURNING address_id, street, number, interior_number, neighborhood, city, state, country, zip_code
                """;
        return jdbcClient.sql(sql)
                .param("street", request.street().trim())
                .param("number", request.number().trim())
                .param("interiorNumber", request.interiorNumber() != null ? request.interiorNumber().trim() : null)
                .param("neighborhood", request.neighborhood().trim())
                .param("city", request.city().trim())
                .param("state", request.state().trim())
                .param("country", country)
                .param("zipCode", request.zipCode().trim())
                .param("userDetailId", userDetailId)
                .query(this::mapAddressResponse)
                .single();
    }

    public Optional<AddressResponse> updateAddress(UUID addressId, UUID userDetailId, AddressRequest request, String country) {
        String sql = """
                UPDATE addresses
                SET street = :street,
                    number = :number,
                    interior_number = :interiorNumber,
                    neighborhood = :neighborhood,
                    city = :city,
                    state = :state,
                    country = :country,
                    zip_code = :zipCode,
                    updated_at = NOW()
                WHERE address_id = :addressId
                  AND user_detail_id = :userDetailId
                RETURNING address_id, street, number, interior_number, neighborhood, city, state, country, zip_code
                """;
        return jdbcClient.sql(sql)
                .param("street", request.street().trim())
                .param("number", request.number().trim())
                .param("interiorNumber", request.interiorNumber() != null ? request.interiorNumber().trim() : null)
                .param("neighborhood", request.neighborhood().trim())
                .param("city", request.city().trim())
                .param("state", request.state().trim())
                .param("country", country)
                .param("zipCode", request.zipCode().trim())
                .param("addressId", addressId)
                .param("userDetailId", userDetailId)
                .query(this::mapAddressResponse)
                .optional();
    }

    public int deleteAddress(UUID addressId, UUID userDetailId) {
        String sql = "DELETE FROM addresses WHERE address_id = :addressId AND user_detail_id = :userDetailId";
        return jdbcClient.sql(sql)
                .param("addressId", addressId)
                .param("userDetailId", userDetailId)
                .update();
    }

    private AddressResponse mapAddressResponse(ResultSet rs, int rowNum) throws SQLException {
        String addressId = rs.getString("address_id");
        String street = rs.getString("street");
        String number = rs.getString("number");
        String interiorNumber = rs.getString("interior_number");
        String neighborhood = rs.getString("neighborhood");
        String city = rs.getString("city");
        String state = rs.getString("state");
        String country = rs.getString("country");
        String zipCode = rs.getString("zip_code");

        String formattedAddress = AddressResponse.formatAddress(
                street, number, interiorNumber, neighborhood, city, state, country, zipCode);

        return AddressResponse.builder()
                .addressId(addressId)
                .street(street)
                .number(number)
                .interiorNumber(interiorNumber)
                .neighborhood(neighborhood)
                .city(city)
                .state(state)
                .country(country)
                .zipCode(zipCode)
                .formattedAddress(formattedAddress)
                .build();
    }
}
