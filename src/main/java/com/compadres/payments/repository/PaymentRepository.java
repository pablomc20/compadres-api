package com.compadres.payments.repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.compadres.payments.dto.PaymentResponse;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository {

    private final JdbcClient jdbcClient;

    public PaymentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public UUID save(UUID projectId, String type, BigDecimal amount, LocalDate paymentDate, boolean isPaid) {
        String sql = """
                INSERT INTO payments (project_id, type, amount, payment_date, paid)
                VALUES (:projectId, :type::payment_type, :amount, :paymentDate, :paid)
                RETURNING payment_id
                """;

        String pType = type != null ? type.toUpperCase() : "FIRST";
        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .param("type", pType)
                .param("amount", amount)
                .param("paymentDate", paymentDate != null ? Date.valueOf(paymentDate) : null)
                .param("paid", isPaid)
                .query(UUID.class)
                .single();
    }

    public Optional<PaymentResponse> findById(UUID paymentId) {
        String sql = """
                SELECT payment_id, project_id, amount, payment_date, type, paid, created_at, updated_at
                FROM payments
                WHERE payment_id = :paymentId
                """;

        return jdbcClient.sql(sql)
                .param("paymentId", paymentId)
                .query((rs, rowNum) -> new PaymentResponse(
                        rs.getObject("payment_id", UUID.class),
                        rs.getObject("project_id", UUID.class),
                        rs.getBigDecimal("amount"),
                        rs.getDate("payment_date") != null ? rs.getDate("payment_date").toLocalDate() : null,
                        rs.getString("type"),
                        rs.getBoolean("paid"),
                        rs.getObject("created_at", OffsetDateTime.class),
                        rs.getObject("updated_at", OffsetDateTime.class)
                ))
                .optional();
    }

    public List<PaymentResponse> findByProjectId(UUID projectId) {
        String sql = """
                SELECT payment_id, project_id, amount, payment_date, type, paid, created_at, updated_at
                FROM payments
                WHERE project_id = :projectId
                ORDER BY created_at ASC
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new PaymentResponse(
                        rs.getObject("payment_id", UUID.class),
                        rs.getObject("project_id", UUID.class),
                        rs.getBigDecimal("amount"),
                        rs.getDate("payment_date") != null ? rs.getDate("payment_date").toLocalDate() : null,
                        rs.getString("type"),
                        rs.getBoolean("paid"),
                        rs.getObject("created_at", OffsetDateTime.class),
                        rs.getObject("updated_at", OffsetDateTime.class)
                ))
                .list();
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

    public List<PaymentResponse> findByContractId(UUID contractId) {
        String sql = """
                SELECT p.payment_id, p.project_id, p.amount, p.payment_date, p.type, p.paid, p.created_at, p.updated_at
                FROM payments p
                JOIN contracts c ON c.project_id = p.project_id
                WHERE c.contract_id = :contractId
                ORDER BY p.created_at ASC
                """;

        return jdbcClient.sql(sql)
                .param("contractId", contractId)
                .query((rs, rowNum) -> new PaymentResponse(
                        rs.getObject("payment_id", UUID.class),
                        rs.getObject("project_id", UUID.class),
                        rs.getBigDecimal("amount"),
                        rs.getDate("payment_date") != null ? rs.getDate("payment_date").toLocalDate() : null,
                        rs.getString("type"),
                        rs.getBoolean("paid"),
                        rs.getObject("created_at", OffsetDateTime.class),
                        rs.getObject("updated_at", OffsetDateTime.class)
                ))
                .list();
    }

    public Optional<UUID> findProjectIdByContractId(UUID contractId) {
        String sql = "SELECT project_id FROM contracts WHERE contract_id = :contractId LIMIT 1";
        return jdbcClient.sql(sql)
                .param("contractId", contractId)
                .query(UUID.class)
                .optional();
    }

    public boolean existsByTypeAndProject(String type, UUID projectId) {
        String sql = "SELECT EXISTS (SELECT 1 FROM payments WHERE type = :type::payment_type AND project_id = :projectId)";
        return Boolean.TRUE.equals(jdbcClient.sql(sql)
                .param("type", type.toUpperCase())
                .param("projectId", projectId)
                .query(Boolean.class)
                .single());
    }

    public int markAsPaid(UUID paymentId, boolean isPaid, LocalDate paymentDate) {
        String sql = """
                UPDATE payments
                SET paid = :isPaid,
                    payment_date = :paymentDate,
                    updated_at = NOW()
                WHERE payment_id = :paymentId
                """;

        return jdbcClient.sql(sql)
                .param("paymentId", paymentId)
                .param("isPaid", isPaid)
                .param("paymentDate", paymentDate != null ? Date.valueOf(paymentDate) : Date.valueOf(LocalDate.now()))
                .update();
    }

    public int deleteById(UUID paymentId) {
        String sql = "DELETE FROM payments WHERE payment_id = :paymentId";
        return jdbcClient.sql(sql)
                .param("paymentId", paymentId)
                .update();
    }
}
