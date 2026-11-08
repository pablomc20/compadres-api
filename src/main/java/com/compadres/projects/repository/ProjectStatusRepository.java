package com.compadres.projects.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.compadres.projects.dto.ProjectStatusInfo;
import com.compadres.projects.dto.StatusPayload;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ProjectStatusRepository {

    private final JdbcClient jdbcClient;

    public ProjectStatusRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Optional<String> getStatusById(UUID projectId) {
        String sql = "SELECT status FROM projects WHERE project_id = :projectId";
        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query(String.class)
                .optional();
    }

    public Optional<ProjectStatusInfo> getStatusInfoById(UUID projectId) {
        String sql = "SELECT status, actual_completion_date FROM projects WHERE project_id = :projectId";
        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new ProjectStatusInfo(
                        rs.getString("status"),
                        rs.getDate("actual_completion_date") != null ? rs.getDate("actual_completion_date").toLocalDate() : null
                ))
                .optional();
    }

    public boolean updateStatus(UUID projectId, String status, boolean isDelivered) {
        if (isDelivered) {
            String sql = """
                    UPDATE projects
                    SET status = 'DELIVERED'::project_status,
                        updated_at = NOW(),
                        actual_completion_date = CURRENT_DATE
                    WHERE project_id = :projectId
                    """;
            return jdbcClient.sql(sql)
                    .param("projectId", projectId)
                    .update() > 0;
        }

        String sql = """
                UPDATE projects
                SET status = :status::project_status,
                    updated_at = NOW()
                WHERE project_id = :projectId
                """;
        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .param("status", status)
                .update() > 0;
    }

    public UUID createStatusLog(UUID projectId, String newStatus, UUID changedByUserId) {
        String sql = """
                INSERT INTO project_status_log (project_id, new_status, changed_by_user_id, created_at)
                VALUES (:projectId, :newStatus::project_status, :changedByUserId, NOW())
                RETURNING status_log_id
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .param("newStatus", newStatus)
                .param("changedByUserId", changedByUserId)
                .query(UUID.class)
                .single();
    }

    public List<StatusPayload> getStatusHistory(UUID projectId) {
        String sql = """
                SELECT new_status, created_at
                FROM project_status_log
                WHERE project_id = :projectId
                ORDER BY created_at DESC
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new StatusPayload(
                        rs.getString("new_status"),
                        rs.getTimestamp("created_at") != null ? rs.getTimestamp("created_at").toLocalDateTime() : LocalDateTime.now()
                ))
                .list();
    }

    public Optional<UUID> getClientByProjectId(UUID projectId) {
        String sql = "SELECT user_client FROM projects WHERE project_id = :projectId";
        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query(UUID.class)
                .optional();
    }

    public void createNotification(UUID projectId, UUID userId, String type, String message) {
        String sql = """
                INSERT INTO notifications (type, message, project_id, user_id)
                VALUES (:type::notification_type, :message, :projectId, :userId)
                """;

        jdbcClient.sql(sql)
                .param("type", type)
                .param("message", message)
                .param("projectId", projectId)
                .param("userId", userId)
                .update();
    }

    public Optional<com.compadres.projects.dto.ProjectClientNotificationInfo> getClientNotificationDetails(UUID projectId) {
        String sql = """
                SELECT p.user_client AS client_id,
                       ud.legal_representative AS client_name,
                       u.email AS client_email,
                       u.email_verified AS email_verified,
                       p.title AS project_title
                FROM projects p
                JOIN users u ON p.user_client = u.user_id
                LEFT JOIN user_details ud ON u.user_id = ud.user_id
                WHERE p.project_id = :projectId
                """;
        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new com.compadres.projects.dto.ProjectClientNotificationInfo(
                        rs.getObject("client_id", UUID.class),
                        rs.getString("client_name"),
                        rs.getString("client_email"),
                        rs.getBoolean("email_verified"),
                        rs.getString("project_title")
                ))
                .optional();
    }
}
