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
}
