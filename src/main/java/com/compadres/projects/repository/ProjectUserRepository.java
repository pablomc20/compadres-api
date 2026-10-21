package com.compadres.projects.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.compadres.projects.dto.ProjectUserResponse;
import com.compadres.projects.model.ProjectUserFilterType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ProjectUserRepository {

    private final JdbcClient jdbcClient;

    public ProjectUserRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<ProjectUserResponse> findProjectsByEmployee(UUID employeeId, ProjectUserFilterType filterType) {
        String filterCondition = switch (filterType) {
            case IN_COURSE -> "AND p.status != 'NOT_APPLIED' AND p.actual_completion_date IS NULL";
            case NEW -> "AND p.status = 'NOT_APPLIED'";
            case FINISHED -> "AND p.status = 'DELIVERED' AND p.actual_completion_date IS NOT NULL";
        };

        String sql = """
                SELECT p.project_id,
                       p.title,
                       p.start_date,
                       p.estimated_completion_date,
                       (p.estimated_completion_date - CURRENT_DATE) AS dias_restantes,
                       p.actual_completion_date,
                       COALESCE(ud.legal_name, ud.legal_representative) AS client_name,
                       p.status,
                       ud.user_id,
                       ud.phone,
                       (SELECT psl.created_at
                        FROM project_status_log psl
                        WHERE project_id = p.project_id
                        ORDER BY created_at DESC
                        LIMIT 1) AS last_status_date
                FROM projects p
                JOIN users u ON u.user_id = p.user_client
                JOIN user_details ud ON ud.user_id = u.user_id
                WHERE p.user_employee = :userId
                """ + " " + filterCondition + " ORDER BY p.created_at DESC";

        return queryProjects(sql, employeeId);
    }

    public List<ProjectUserResponse> findProjectsByClient(UUID clientId, ProjectUserFilterType filterType) {
        String filterCondition = switch (filterType) {
            case IN_COURSE -> "AND p.status != 'NOT_APPLIED' AND p.actual_completion_date IS NULL";
            case NEW -> "AND p.status = 'NOT_APPLIED'";
            case FINISHED -> "AND p.status = 'DELIVERED' AND p.actual_completion_date IS NOT NULL";
        };

        String sql = """
                SELECT p.project_id,
                       p.title,
                       p.start_date,
                       p.estimated_completion_date,
                       (p.estimated_completion_date - CURRENT_DATE) AS dias_restantes,
                       p.actual_completion_date,
                       COALESCE(ud.legal_name, ud.legal_representative) AS client_name,
                       p.status,
                       ud.user_id,
                       ud.phone,
                       (SELECT psl.created_at
                        FROM project_status_log psl
                        WHERE project_id = p.project_id
                        ORDER BY created_at DESC
                        LIMIT 1) AS last_status_date
                FROM projects p
                JOIN users u ON u.user_id = p.user_client
                JOIN user_details ud ON ud.user_id = u.user_id
                WHERE p.user_client = :userId
                """ + " " + filterCondition + " ORDER BY p.created_at DESC";

        return queryProjects(sql, clientId);
    }

    private List<ProjectUserResponse> queryProjects(String sql, UUID userId) {
        return jdbcClient.sql(sql)
                .param("userId", userId)
                .query((rs, rowNum) -> new ProjectUserResponse(
                        rs.getObject("project_id", UUID.class),
                        rs.getString("title"),
                        rs.getDate("start_date") != null ? rs.getDate("start_date").toLocalDate() : null,
                        rs.getDate("estimated_completion_date") != null ? rs.getDate("estimated_completion_date").toLocalDate() : null,
                        rs.getDate("actual_completion_date") != null ? rs.getDate("actual_completion_date").toLocalDate() : null,
                        rs.getTimestamp("last_status_date") != null ? rs.getTimestamp("last_status_date").toLocalDateTime() : null,
                        rs.getInt("dias_restantes"),
                        rs.getString("client_name"),
                        rs.getString("phone"),
                        rs.getString("status"),
                        rs.getObject("user_id", UUID.class)
                ))
                .list();
    }
}
