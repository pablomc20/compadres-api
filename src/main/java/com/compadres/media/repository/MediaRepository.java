package com.compadres.media.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class MediaRepository {

    private final JdbcClient jdbcClient;

    public MediaRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public record ImageEntity(
            UUID id,
            String filename,
            String ext,
            long size,
            String mimeType,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    public UUID save(String filename, String ext, long size, String mimeType) {
        String sql = """
                INSERT INTO images (filename, ext, size, mimetype)
                VALUES (:filename, :ext, :size, :mimeType)
                RETURNING image_id
                """;

        return jdbcClient.sql(sql)
                .param("filename", filename)
                .param("ext", ext)
                .param("size", size)
                .param("mimeType", mimeType)
                .query(UUID.class)
                .single();
    }

    public Optional<ImageEntity> findById(UUID id) {
        String sql = """
                SELECT image_id, filename, ext, size, mimetype, created_at, updated_at
                FROM images
                WHERE image_id = :id
                """;

        return jdbcClient.sql(sql)
                .param("id", id)
                .query((rs, rowNum) -> new ImageEntity(
                        rs.getObject("image_id", UUID.class),
                        rs.getString("filename"),
                        rs.getString("ext"),
                        rs.getLong("size"),
                        rs.getString("mimetype"),
                        rs.getObject("created_at", OffsetDateTime.class),
                        rs.getObject("updated_at", OffsetDateTime.class)
                ))
                .optional();
    }

    public List<ImageEntity> findAll() {
        String sql = """
                SELECT image_id, filename, ext, size, mimetype, created_at, updated_at
                FROM images
                ORDER BY created_at DESC
                """;

        return jdbcClient.sql(sql)
                .query((rs, rowNum) -> new ImageEntity(
                        rs.getObject("image_id", UUID.class),
                        rs.getString("filename"),
                        rs.getString("ext"),
                        rs.getLong("size"),
                        rs.getString("mimetype"),
                        rs.getObject("created_at", OffsetDateTime.class),
                        rs.getObject("updated_at", OffsetDateTime.class)
                ))
                .list();
    }

    public int deleteById(UUID id) {
        String sql = """
                DELETE FROM images
                WHERE image_id = :id
                """;

        return jdbcClient.sql(sql)
                .param("id", id)
                .update();
    }

    public boolean existsById(UUID id) {
        String sql = """
                SELECT EXISTS (
                    SELECT 1 FROM images WHERE image_id = :id
                )
                """;

        return Boolean.TRUE.equals(jdbcClient.sql(sql)
                .param("id", id)
                .query(Boolean.class)
                .single());
    }

    public record ImageAccessRule(
            boolean exists,
            boolean publicPortfolio,
            boolean clientShareable,
            boolean accessibleByClient
    ) {
    }

    /**
     * Evalúa en una sola consulta:
     * <ul>
     *   <li>{@code publicPortfolio}: imagen {@code PUBLIC} en un proyecto {@code DELIVERED} y {@code visible_in_portfolio = TRUE} (cacheable públicamente).</li>
     *   <li>{@code clientShareable}: imagen con visibilidad {@code CLIENT} o {@code PUBLIC} vinculada a un proyecto (visible en el enlace compartible {@code GET /public/project/{id}} sin token, pero con caché privado).</li>
     *   <li>{@code accessibleByClient}: el cliente autenticado es titular de su firma digital ({@code SIGNED}) o cliente del proyecto.</li>
     * </ul>
     * Las imágenes {@code PRIVATE}, las firmas digitales {@code SIGNED} y las imágenes no vinculadas quedan protegidas.
     */
    public Optional<ImageAccessRule> findAccessRuleByFilename(String baseFilename, UUID callerUserId) {
        String sql = """
                SELECT
                    TRUE AS exists,
                    EXISTS (
                        SELECT 1
                        FROM project_images pi
                        INNER JOIN projects p ON p.project_id = pi.project_id
                        WHERE pi.image_id = i.image_id
                          AND pi.visibility = 'PUBLIC'::image_visibility
                          AND p.status = 'DELIVERED'::project_status
                          AND p.visible_in_portfolio = TRUE
                    ) AS public_portfolio,
                    EXISTS (
                        SELECT 1
                        FROM project_images pi
                        WHERE pi.image_id = i.image_id
                          AND pi.visibility IN ('CLIENT'::image_visibility, 'PUBLIC'::image_visibility)
                    ) AS client_shareable,
                    (
                        CAST(:callerUserId AS UUID) IS NOT NULL
                        AND (
                            EXISTS (
                                SELECT 1
                                FROM user_details ud
                                WHERE ud.signature_image_id = i.image_id
                                  AND ud.user_id = CAST(:callerUserId AS UUID)
                            )
                            OR EXISTS (
                                SELECT 1
                                FROM project_images pi
                                INNER JOIN projects p ON p.project_id = pi.project_id
                                WHERE pi.image_id = i.image_id
                                  AND p.user_client = CAST(:callerUserId AS UUID)
                                  AND pi.visibility IN ('CLIENT'::image_visibility, 'PUBLIC'::image_visibility)
                            )
                        )
                    ) AS accessible_by_client
                FROM images i
                WHERE i.filename = :baseFilename
                """;

        return jdbcClient.sql(sql)
                .param("baseFilename", baseFilename)
                .param("callerUserId", callerUserId)
                .query((rs, rowNum) -> new ImageAccessRule(
                        rs.getBoolean("exists"),
                        rs.getBoolean("public_portfolio"),
                        rs.getBoolean("client_shareable"),
                        rs.getBoolean("accessible_by_client")
                ))
                .optional();
    }
}
