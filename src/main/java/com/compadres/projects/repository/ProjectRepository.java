package com.compadres.projects.repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.compadres.projects.dto.ContractPayload;
import com.compadres.projects.dto.CreateProjectRequest;
import com.compadres.projects.dto.DetailsClientResponse;
import com.compadres.projects.dto.GalleryImagePayload;
import com.compadres.projects.dto.PaymentPayload;
import com.compadres.projects.dto.ProjectImageResponse;
import com.compadres.projects.dto.ProjectPayload;
import com.compadres.projects.dto.ProjectPortfolioVisibilityResponse;
import com.compadres.projects.dto.PublicProjectResponse;
import com.compadres.projects.dto.UserPayload;
import com.compadres.projects.model.ProjectOwner;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Slf4j
@Repository
public class ProjectRepository {

    /**
     * Datos públicos de un proyecto: sin contrato, sin pagos y sin datos de los usuarios.
     */
    private static final String PUBLIC_PROJECT_SELECT = """
            SELECT p.project_id, p.title, p.style, p.size, ca.name as category, p.status,
                (select STRING_AGG(name, ', ' ORDER BY name)
                    from chapes c inner join project_chapes pc on pc.chape_id = c.chape_id
                    where pc.project_id = p.project_id) as chapes,
                (select STRING_AGG(name, ', ' ORDER BY name)
                    from colors c inner join project_colors pc on pc.color_id = c.color_id
                    where pc.project_id = p.project_id) as colors,
                (select STRING_AGG(name, ', ' ORDER BY name)
                    from materials m inner join project_materials pm on pm.material_id = m.material_id
                    where pm.project_id = p.project_id) as materials,
                p.additionals, p.start_date, p.estimated_completion_date as end_date, p.actual_completion_date as real_end_date,
                COALESCE((
                    SELECT JSON_AGG(
                        JSON_BUILD_OBJECT(
                            'id', i.image_id,
                            'filename', i.filename,
                            'size', i.size,
                            'mimeType', i.mimetype,
                            'ext', i.ext,
                            'type', pi.type,
                            'visibility', pi.visibility,
                            'displayOrder', pi.display_order
                        )
                        ORDER BY
                            CASE WHEN pi.type = 'PORTAFOLIO'::image_type THEN 0 ELSE 1 END ASC,
                            pi.display_order ASC NULLS LAST,
                            i.created_at ASC,
                            i.image_id ASC
                    )
                    FROM project_images AS pi
                    INNER JOIN images AS i ON i.image_id = pi.image_id
                    WHERE pi.project_id = p.project_id
                    AND pi.visibility = :typeImage::image_visibility
                ), '[]'::json)::text AS gallery
            FROM projects p
            INNER JOIN categories ca ON ca.category_id = p.category_id
            WHERE 
            """;

    private final JdbcClient jdbcClient;
    private final ObjectMapper objectMapper;

    public ProjectRepository(JdbcClient jdbcClient, ObjectMapper objectMapper) {
        this.jdbcClient = jdbcClient;
        this.objectMapper = objectMapper;
    }

    public UUID createProject(CreateProjectRequest rq, String status, BigDecimal budget) {
        String sql = """
                INSERT INTO projects (
                    title, size, style, status, additionals, start_date, estimated_completion_date, actual_completion_date,
                    budget, category_id, user_client, user_employee
                )
                VALUES (
                    :title, :size, :style, :status::project_status, :additionalInfo, :startDate, :estimatedCompletionDate, :actualCompletionDate,
                    :budget, :categoryId, :client, :employee
                )
                RETURNING project_id
                """;

        return jdbcClient.sql(sql)
                .param("title", rq.title())
                .param("size", rq.size())
                .param("style", rq.style())
                .param("status", status)
                .param("additionalInfo", rq.additionalInfo())
                .param("startDate", rq.startDate() != null ? Date.valueOf(rq.startDate()) : null)
                .param("estimatedCompletionDate", rq.estimatedCompletionDate() != null ? Date.valueOf(rq.estimatedCompletionDate()) : null)
                .param("actualCompletionDate", rq.actualCompletionDate() != null ? Date.valueOf(rq.actualCompletionDate()) : null)
                .param("budget", budget)
                .param("categoryId", rq.category())
                .param("client", rq.client())
                .param("employee", rq.employee())
                .query(UUID.class)
                .single();
    }

    public void addProjectMaterials(UUID projectId, List<UUID> materialIds) {
        if (materialIds == null || materialIds.isEmpty()) return;
        String sql = "INSERT INTO project_materials (project_id, material_id) VALUES (:projectId, :materialId) ON CONFLICT DO NOTHING";
        for (UUID materialId : materialIds) {
            jdbcClient.sql(sql)
                    .param("projectId", projectId)
                    .param("materialId", materialId)
                    .update();
        }
    }

    public void addProjectColors(UUID projectId, List<UUID> colorIds) {
        if (colorIds == null || colorIds.isEmpty()) return;
        String sql = "INSERT INTO project_colors (project_id, color_id) VALUES (:projectId, :colorId) ON CONFLICT DO NOTHING";
        for (UUID colorId : colorIds) {
            jdbcClient.sql(sql)
                    .param("projectId", projectId)
                    .param("colorId", colorId)
                    .update();
        }
    }

    public void addProjectChapes(UUID projectId, List<UUID> chapeIds) {
        if (chapeIds == null || chapeIds.isEmpty()) return;
        String sql = "INSERT INTO project_chapes (project_id, chape_id) VALUES (:projectId, :chapeId) ON CONFLICT DO NOTHING";
        for (UUID chapeId : chapeIds) {
            jdbcClient.sql(sql)
                    .param("projectId", projectId)
                    .param("chapeId", chapeId)
                    .update();
        }
    }

    public void addProjectImages(UUID projectId, List<UUID> imageIds, String type, String visibility) {
        if (imageIds == null || imageIds.isEmpty()) return;
        for (UUID imageId : imageIds) {
            attachProjectImage(projectId, imageId, type, visibility);
        }
    }

    public UUID createContract(UUID projectId, ContractPayload contract, BigDecimal finalAmount) {
        String sql = """
                INSERT INTO contracts (final_amount, number_payments, description, project_id, status)
                VALUES (:finalAmount, :numberPayments, :description, :projectId, 'DRAFT'::contract_status)
                RETURNING contract_id
                """;

        int numPayments = contract.numberPayment() != null ? contract.numberPayment() : 1;
        return jdbcClient.sql(sql)
                .param("finalAmount", finalAmount)
                .param("numberPayments", numPayments)
                .param("description", contract.description())
                .param("projectId", projectId)
                .query(UUID.class)
                .single();
    }

    public UUID createPayment(UUID projectId, PaymentPayload payment) {
        String sql = """
                INSERT INTO payments (amount, payment_date, type, paid, project_id)
                VALUES (:amount, :paymentDate, :type::payment_type, :paid, :projectId)
                RETURNING payment_id
                """;

        String pType = payment.type() != null ? payment.type() : "FIRST";
        return jdbcClient.sql(sql)
                .param("amount", payment.amount())
                .param("paymentDate", payment.paymentDate() != null ? Date.valueOf(payment.paymentDate()) : null)
                .param("type", pType)
                .param("paid", payment.isPaid())
                .param("projectId", projectId)
                .query(UUID.class)
                .single();
    }

    public Optional<ProjectPayload> getProjectDetails(UUID projectId) {
        String sql = """
                SELECT p.project_id, p.title, p.size, p.style, p.additionals, ca.name as category, p.status,
                    p.start_date, p.estimated_completion_date as end_date, p.actual_completion_date as real_end_date,
                    (select STRING_AGG(name, ', ' ORDER BY name)
                        from materials m inner join project_materials pm on pm.material_id = m.material_id
                        where pm.project_id = p.project_id) as materials,
                    (select STRING_AGG(name, ', ' ORDER BY name)
                        from colors c inner join project_colors pc on pc.color_id = c.color_id
                        where pc.project_id = p.project_id) as colors,
                    (select STRING_AGG(name, ', ' ORDER BY name)
                        from chapes c inner join project_chapes pc on pc.chape_id = c.chape_id
                        where pc.project_id = p.project_id) as chapes
                FROM projects p
                INNER JOIN categories ca ON ca.category_id = p.category_id
                WHERE p.project_id = :projectId
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new ProjectPayload(
                        rs.getString("project_id"),
                        rs.getString("title"),
                        rs.getString("style"),
                        rs.getString("size"),
                        rs.getString("category"),
                        rs.getString("status"),
                        rs.getString("chapes"),
                        rs.getString("colors"),
                        rs.getString("materials"),
                        rs.getString("additionals"),
                        rs.getDate("real_end_date") != null ? rs.getDate("real_end_date").toLocalDate() : null,
                        rs.getDate("start_date") != null ? rs.getDate("start_date").toLocalDate() : null,
                        rs.getDate("end_date") != null ? rs.getDate("end_date").toLocalDate() : null
                ))
                .optional();
    }

    public Optional<ContractPayload> getContractByProjectId(UUID projectId) {
        String sql = """
                SELECT c.contract_id, c.final_amount as budget, c.number_payments, c.description, c.status, c.file_url,
                    (SELECT COUNT(*) FROM payments WHERE project_id = :projectId AND paid = true) as number_payment_paid
                FROM contracts c
                WHERE c.project_id = :projectId
                LIMIT 1
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new ContractPayload(
                        rs.getObject("contract_id", UUID.class),
                        rs.getBigDecimal("budget"),
                        rs.getInt("number_payments"),
                        rs.getInt("number_payment_paid"),
                        rs.getString("description"),
                        rs.getString("status"),
                        rs.getString("file_url")
                ))
                .optional();
    }

    public List<PaymentPayload> getPaymentsByProjectId(UUID projectId) {
        String sql = """
                SELECT payment_id, amount, type, payment_date, paid
                FROM payments
                WHERE project_id = :projectId
                ORDER BY created_at ASC
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new PaymentPayload(
                        rs.getObject("payment_id", UUID.class),
                        rs.getBigDecimal("amount"),
                        rs.getString("type"),
                        rs.getDate("payment_date") != null ? rs.getDate("payment_date").toLocalDate() : null,
                        rs.getBoolean("paid")
                ))
                .list();
    }

    public List<UserPayload> getUsersByProjectId(UUID projectId) {
        String sql = """
                SELECT u.user_id, u.email, ud.phone, ud.legal_representative
                FROM users u
                LEFT JOIN user_details ud ON ud.user_id = u.user_id
                WHERE u.user_id IN (
                    SELECT user_client FROM projects WHERE project_id = :projectId
                    UNION
                    SELECT user_employee FROM projects WHERE project_id = :projectId
                )
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new UserPayload(
                        rs.getString("user_id"),
                        rs.getString("email"),
                        rs.getString("phone"),
                        rs.getString("legal_representative")
                ))
                .list();
    }

    public List<DetailsClientResponse> getDetailsClient(UUID employeeId) {
        String sql = """
                SELECT p.project_id,
                       p.title,
                       p.start_date AS started,
                       p.estimated_completion_date AS estimated,
                       (p.estimated_completion_date - CURRENT_DATE) AS days_difference,
                       COALESCE(ud.legal_name, ud.legal_representative) AS name,
                       p.status,
                       p.user_client AS user_id,
                       COALESCE(
                           CASE r.type
                               WHEN 'NEW' THEN 'Nuevo'
                               WHEN 'GARANTY' THEN 'Garantía'
                               WHEN 'REPAIR' THEN 'Reparación'
                               ELSE 'Desconocido'
                           END, 'Nuevo'
                       ) AS type_desc
                FROM projects p
                JOIN users u ON u.user_id = p.user_client
                JOIN user_details ud ON ud.user_id = u.user_id
                LEFT JOIN requests r ON r.project_id = p.project_id
                WHERE p.user_employee = :employeeId
                AND p.status != 'DELIVERED'
                ORDER BY p.estimated_completion_date ASC
                """;

        return jdbcClient.sql(sql)
                .param("employeeId", employeeId)
                .query((rs, rowNum) -> new DetailsClientResponse(
                        rs.getObject("project_id", UUID.class),
                        rs.getString("title"),
                        rs.getDate("started") != null ? rs.getDate("started").toLocalDate() : null,
                        rs.getDate("estimated") != null ? rs.getDate("estimated").toLocalDate() : null,
                        rs.getInt("days_difference"),
                        rs.getString("name"),
                        rs.getString("status"),
                        rs.getObject("user_id", UUID.class),
                        rs.getString("type_desc")
                ))
                .list();
    }

    public List<PublicProjectResponse> getPublicProjects(int limit, long offset) {
        String typeImage = "PUBLIC";
        String sql = PUBLIC_PROJECT_SELECT 
            + " p.status = 'DELIVERED'::project_status AND p.visible_in_portfolio = TRUE ORDER BY p.created_at DESC LIMIT :limit OFFSET :offset";

        return jdbcClient.sql(sql)
                .param("limit", limit)
                .param("offset", offset)
                .param("typeImage", typeImage)
                .query((rs, rowNum) -> mapPublicProject(rs))
                .list();
    }

    /**
     * Detalle público de un proyecto (enlace compartible por UUID para consultar estatus y avance
     * sin obligar al cliente a registrarse): sin contrato, sin pagos y sin datos de los usuarios.
     */
    public Optional<PublicProjectResponse> findPublicProject(UUID projectId) {
        String typeImage = "CLIENT";
        String sql = PUBLIC_PROJECT_SELECT + " p.project_id = :projectId";

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .param("typeImage", typeImage)
                .query((rs, rowNum) -> mapPublicProject(rs))
                .optional();
    }

    /**
     * Titulares del proyecto (cliente y empleado asignado), para verificar el acceso del solicitante.
     */
    public Optional<ProjectOwner> findProjectOwner(UUID projectId) {
        String sql = "SELECT user_client, user_employee FROM projects WHERE project_id = :projectId";

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query((rs, rowNum) -> new ProjectOwner(
                        rs.getObject("user_client", UUID.class),
                        rs.getObject("user_employee", UUID.class)))
                .optional();
    }

    private PublicProjectResponse mapPublicProject(ResultSet rs) throws SQLException {
        UUID id = rs.getObject("project_id", UUID.class);
        String galleryJson = rs.getString("gallery");
        List<GalleryImagePayload> gallery = parseGalleryJson(galleryJson);

        return new PublicProjectResponse(
                id,
                rs.getString("title"),
                rs.getString("style"),
                rs.getString("size"),
                rs.getString("category"),
                rs.getString("status"),
                rs.getString("chapes"),
                rs.getString("colors"),
                rs.getString("materials"),
                rs.getString("additionals"),
                rs.getDate("start_date") != null ? rs.getDate("start_date").toLocalDate() : null,
                rs.getDate("end_date") != null ? rs.getDate("end_date").toLocalDate() : null,
                rs.getDate("real_end_date") != null ? rs.getDate("real_end_date").toLocalDate() : null,
                gallery
        );
    }

    public long countPublicProjects() {
        String sql = """
                SELECT COUNT(*)
                FROM projects p
                INNER JOIN categories ca ON ca.category_id = p.category_id
                WHERE p.status = 'DELIVERED'::project_status
                    AND p.visible_in_portfolio = TRUE
                """;
        return Optional.ofNullable(jdbcClient.sql(sql).query(Long.class).single()).orElse(0L);
    }

    public Optional<ProjectPortfolioVisibilityResponse> updatePortfolioVisibility(
            UUID projectId,
            boolean visibleInPortfolio) {
        String sql = """
                UPDATE projects
                SET visible_in_portfolio = :visibleInPortfolio,
                    updated_at = NOW()
                WHERE project_id = :projectId
                RETURNING project_id, status, visible_in_portfolio
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .param("visibleInPortfolio", visibleInPortfolio)
                .query((rs, rowNum) -> new ProjectPortfolioVisibilityResponse(
                        rs.getObject("project_id", UUID.class),
                        rs.getString("status"),
                        rs.getBoolean("visible_in_portfolio")))
                .optional();
    }

    public UUID attachProjectImage(UUID projectId, UUID imageId, String type, String visibility) {
        boolean isPortfolio = "PORTAFOLIO".equalsIgnoreCase(type);
        Integer nextOrder = isPortfolio ? getNextPortfolioDisplayOrder(projectId) : null;

        String sql = """
                INSERT INTO project_images (project_id, image_id, type, visibility, display_order)
                VALUES (:projectId, :imageId, :type::image_type, :visibility::image_visibility, :displayOrder)
                ON CONFLICT (project_id, image_id) DO UPDATE SET
                    type = EXCLUDED.type,
                    visibility = EXCLUDED.visibility,
                    display_order = CASE
                        WHEN EXCLUDED.type = 'PORTAFOLIO'::image_type THEN
                            COALESCE(project_images.display_order, EXCLUDED.display_order)
                        ELSE NULL
                    END
                RETURNING project_image_id
                """;

        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .param("imageId", imageId)
                .param("type", type)
                .param("visibility", visibility)
                .param("displayOrder", nextOrder)
                .query(UUID.class)
                .single();
    }

    public int getNextPortfolioDisplayOrder(UUID projectId) {
        String sql = """
                SELECT COALESCE(MAX(display_order), 0) + 1
                FROM project_images
                WHERE project_id = :projectId
                  AND type = 'PORTAFOLIO'::image_type
                """;
        return Optional.ofNullable(
                jdbcClient.sql(sql)
                        .param("projectId", projectId)
                        .query(Integer.class)
                        .single()
        ).orElse(1);
    }

    public List<UUID> findPortfolioImageIds(UUID projectId) {
        String sql = """
                SELECT image_id
                FROM project_images
                WHERE project_id = :projectId
                  AND type = 'PORTAFOLIO'::image_type
                ORDER BY display_order ASC NULLS LAST, project_image_id ASC
                """;
        return jdbcClient.sql(sql)
                .param("projectId", projectId)
                .query(UUID.class)
                .list();
    }

    public void updatePortfolioImagesOrder(UUID projectId, List<UUID> orderedImageIds) {
        String sql = """
                UPDATE project_images
                SET display_order = :displayOrder
                WHERE project_id = :projectId
                  AND image_id = :imageId
                  AND type = 'PORTAFOLIO'::image_type
                """;
        for (int i = 0; i < orderedImageIds.size(); i++) {
            jdbcClient.sql(sql)
                    .param("displayOrder", i + 1)
                    .param("projectId", projectId)
                    .param("imageId", orderedImageIds.get(i))
                    .update();
        }
    }

    /**
     * Imágenes de un proyecto.
     *
     * @param includePrivate cuando es {@code false} se excluyen las imágenes {@code PRIVATE},
     *                        que son exclusivas del personal (el cliente solo ve {@code CLIENT} y {@code PUBLIC}).
     */
    public List<ProjectImageResponse> getProjectImages(UUID projectId, String type, boolean includePrivate) {
        String sql = """
                SELECT i.image_id, i.filename, i.ext, i.mimetype, pi.visibility, pi.display_order
                FROM images i
                INNER JOIN project_images pi ON pi.image_id = i.image_id
                WHERE pi.project_id = :projectId
                """ + (type != null ? " AND pi.type = :type::image_type" : "")
                + (includePrivate ? "" : " AND pi.visibility <> 'PRIVATE'")
                + """
                 ORDER BY
                    CASE WHEN pi.type = 'PORTAFOLIO'::image_type THEN 0 ELSE 1 END ASC,
                    pi.display_order ASC NULLS LAST,
                    i.created_at ASC,
                    i.image_id ASC
                """;

        var query = jdbcClient.sql(sql).param("projectId", projectId);
        if (type != null) {
            query = query.param("type", type);
        }

        return query.query((rs, rowNum) -> new ProjectImageResponse(
                rs.getObject("image_id", UUID.class),
                rs.getString("filename"),
                rs.getString("ext"),
                rs.getString("mimetype"),
                rs.getString("visibility"),
                (Integer) rs.getObject("display_order")
        )).list();
    }

    private List<GalleryImagePayload> parseGalleryJson(String json) {
        if (json == null || json.isBlank() || "[]".equals(json)) {
            return Collections.emptyList();
        }

        try {
            List<Map<String, Object>> list = objectMapper.readValue(json, new TypeReference<>() {});
            List<GalleryImagePayload> result = new ArrayList<>();
            for (Map<String, Object> map : list) {
                UUID id = UUID.fromString(map.get("id").toString());
                String filename = (String) map.get("filename");
                String ext = (String) map.get("ext");
                String mimeType = (String) map.get("mimeType");
                String type = (String) map.get("type");
                String visibility = (String) map.get("visibility");
                long size = map.get("size") instanceof Number num ? num.longValue() : 0L;
                Integer displayOrder = map.get("displayOrder") instanceof Number num ? num.intValue() : null;

                result.add(new GalleryImagePayload(
                        id,
                        "/images/file/" + filename + "_orig" + ext,
                        "/images/file/" + filename + "_med" + ext,
                        "/images/file/" + filename + "_thumb" + ext,
                        size,
                        mimeType,
                        type,
                        visibility,
                        displayOrder
                ));
            }
            return result;
        } catch (Exception e) {
            log.warn("Error al deserializar galería JSON: {}", e.getMessage());
            return Collections.emptyList();
        }
    }
}
