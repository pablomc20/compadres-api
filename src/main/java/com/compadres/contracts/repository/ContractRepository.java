package com.compadres.contracts.repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.compadres.contracts.dto.ContractResponse;
import com.compadres.contracts.dto.PatchContractRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ContractRepository {

    private final JdbcClient jdbcClient;

    public ContractRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public UUID save(UUID projectId, BigDecimal finalAmount, int numberPayments, String description, String status, String fileUrl) {
        String sql = """
                INSERT INTO contracts (project_id, final_amount, number_payments, description, status, file_url)
                VALUES (:projectId, :finalAmount, :numberPayments, :description, :status::contract_status, :fileUrl)
                RETURNING contract_id
                """;

        String contractStatus = status != null ? status.toUpperCase() : "DRAFT";
        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .param("finalAmount", finalAmount)
                .param("numberPayments", numberPayments)
                .param("description", description)
                .param("status", contractStatus)
                .param("fileUrl", fileUrl)
                .query(UUID.class)
                .single();
    }

    public Optional<ContractResponse> findById(UUID contractId) {
        String sql = """
                SELECT c.contract_id, c.project_id, c.status, c.file_url, c.signed_at, c.final_amount,
                       c.number_payments, c.description, c.created_at, c.updated_at,
                       (SELECT COUNT(*) FROM payments p WHERE p.project_id = c.project_id AND p.paid = true) AS number_payments_paid
                FROM contracts c
                WHERE c.contract_id = :contractId
                """;

        return jdbcClient.sql(sql)
                .param("contractId", contractId)
                .query((rs, rowNum) -> new ContractResponse(
                        rs.getObject("contract_id", UUID.class),
                        rs.getObject("project_id", UUID.class),
                        rs.getString("status"),
                        rs.getString("file_url"),
                        rs.getObject("signed_at", OffsetDateTime.class),
                        rs.getBigDecimal("final_amount"),
                        rs.getInt("number_payments"),
                        rs.getInt("number_payments_paid"),
                        rs.getString("description"),
                        rs.getObject("created_at", OffsetDateTime.class),
                        rs.getObject("updated_at", OffsetDateTime.class)
                ))
                .optional();
    }

    public Optional<ContractResponse> findByProjectId(UUID projectId) {
        String sql = """
                SELECT c.contract_id, c.project_id, c.status, c.file_url, c.signed_at, c.final_amount,
                       c.number_payments, c.description, c.created_at, c.updated_at,
                       (SELECT COUNT(*) FROM payments p WHERE p.project_id = c.project_id AND p.paid = true) AS number_payments_paid
                FROM contracts c
                WHERE c.project_id = :projectId
                LIMIT 1
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new ContractResponse(
                        rs.getObject("contract_id", UUID.class),
                        rs.getObject("project_id", UUID.class),
                        rs.getString("status"),
                        rs.getString("file_url"),
                        rs.getObject("signed_at", OffsetDateTime.class),
                        rs.getBigDecimal("final_amount"),
                        rs.getInt("number_payments"),
                        rs.getInt("number_payments_paid"),
                        rs.getString("description"),
                        rs.getObject("created_at", OffsetDateTime.class),
                        rs.getObject("updated_at", OffsetDateTime.class)
                ))
                .optional();
    }

    public List<UUID> findProjectParticipantIds(UUID projectId) {
        String sql = """
                SELECT user_client, user_employee
                FROM projects
                WHERE project_id = :projectId
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> List.of(
                        rs.getObject("user_client", UUID.class),
                        rs.getObject("user_employee", UUID.class)))
                .list()
                .stream()
                .flatMap(List::stream)
                .toList();
    }

    public int update(UUID contractId, PatchContractRequest patch) {
        StringBuilder sql = new StringBuilder("UPDATE contracts SET updated_at = NOW()");

        if (patch.status() != null && !patch.status().isBlank()) {
            sql.append(", status = CAST(:status AS contract_status)");
        }
        if (patch.fileUrl() != null) {
            sql.append(", file_url = :fileUrl");
        }
        if (patch.finalAmount() != null) {
            sql.append(", final_amount = :finalAmount");
        }
        if (patch.numberPayments() != null) {
            sql.append(", number_payments = :numberPayments");
        }
        if (patch.description() != null) {
            sql.append(", description = :description");
        }
        if (Boolean.TRUE.equals(patch.signed())) {
            sql.append(", signed_at = NOW()");
        }

        sql.append(" WHERE contract_id = :contractId");

        var query = jdbcClient.sql(sql.toString()).param("contractId", contractId);
        if (patch.status() != null && !patch.status().isBlank()) {
            query = query.param("status", patch.status().trim().toUpperCase(java.util.Locale.ROOT));
        }
        if (patch.fileUrl() != null) query = query.param("fileUrl", patch.fileUrl());
        if (patch.finalAmount() != null) query = query.param("finalAmount", patch.finalAmount());
        if (patch.numberPayments() != null) query = query.param("numberPayments", patch.numberPayments());
        if (patch.description() != null) query = query.param("description", patch.description());

        return query.update();
    }

    public int deleteById(UUID contractId) {
        String sql = "DELETE FROM contracts WHERE contract_id = :contractId";
        return jdbcClient.sql(sql)
                .param("contractId", contractId)
                .update();
    }

    public boolean existsByProjectId(UUID projectId) {
        String sql = "SELECT EXISTS (SELECT 1 FROM contracts WHERE project_id = :projectId)";
        return Boolean.TRUE.equals(jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query(Boolean.class)
                .single());
    }
}
