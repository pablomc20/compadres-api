-- ============================================================================
-- V8__add_project_images_display_order.sql
-- Agrega la columna display_order a project_images para ordenar las imágenes
-- de tipo PORTAFOLIO (la posición 1 actúa como portada del proyecto) e incluye
-- un trigger que reindexa automáticamente (1..N) cuando una imagen PORTAFOLIO
-- se elimina o cambia de tipo.
-- ============================================================================

ALTER TABLE project_images
    ADD COLUMN IF NOT EXISTS display_order INTEGER DEFAULT NULL;

-- Backfill: numerar imágenes PORTAFOLIO existentes por proyecto (1..N)
WITH numbered AS (
    SELECT project_image_id,
           ROW_NUMBER() OVER (
               PARTITION BY project_id
               ORDER BY display_order ASC NULLS LAST, project_image_id ASC
           ) AS rn
    FROM project_images
    WHERE type = 'PORTAFOLIO'::image_type
)
UPDATE project_images pi
SET display_order = n.rn
FROM numbered n
WHERE pi.project_image_id = n.project_image_id;

CREATE INDEX IF NOT EXISTS idx_project_images_project_type_order
    ON project_images(project_id, type, display_order);

-- Trigger para mantener compacta la numeración 1..N cuando se elimina una
-- imagen PORTAFOLIO (incluso por ON DELETE CASCADE desde images) o cambia de tipo.
CREATE OR REPLACE FUNCTION fn_reindex_portfolio_images()
RETURNS TRIGGER AS $$
BEGIN
    IF (TG_OP = 'DELETE' AND OLD.type = 'PORTAFOLIO'::image_type)
       OR (TG_OP = 'UPDATE' AND OLD.type = 'PORTAFOLIO'::image_type AND NEW.type <> 'PORTAFOLIO'::image_type) THEN
        WITH ordered AS (
            SELECT project_image_id,
                   ROW_NUMBER() OVER (
                       ORDER BY display_order ASC NULLS LAST, project_image_id ASC
                   ) AS new_order
            FROM project_images
            WHERE project_id = OLD.project_id
              AND type = 'PORTAFOLIO'::image_type
        )
        UPDATE project_images pi
        SET display_order = o.new_order
        FROM ordered o
        WHERE pi.project_image_id = o.project_image_id
          AND pi.display_order IS DISTINCT FROM o.new_order;
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_reindex_portfolio_images ON project_images;

CREATE TRIGGER trg_reindex_portfolio_images
    AFTER DELETE OR UPDATE OF type ON project_images
    FOR EACH ROW
    EXECUTE FUNCTION fn_reindex_portfolio_images();
