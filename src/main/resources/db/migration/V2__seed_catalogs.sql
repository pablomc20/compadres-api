-- ============================================================================
-- V2__seed_catalogs.sql
-- Reconciliación de restricciones UNIQUE (si la BD proviene de un baseline V1)
-- y datos semilla de catálogos base (Categorías, Materiales, Herrajes/Chapes, Tags)
-- ============================================================================

DO $$
BEGIN
    -- 1. Limpiar posibles duplicados previos no referenciados antes de crear UNIQUE
    DELETE FROM categories a USING categories b
    WHERE a.ctid > b.ctid AND a.slug = b.slug
      AND NOT EXISTS (SELECT 1 FROM projects p WHERE p.category_id = a.category_id);

    DELETE FROM materials a USING materials b
    WHERE a.ctid > b.ctid AND a.slug = b.slug
      AND NOT EXISTS (SELECT 1 FROM project_materials pm WHERE pm.material_id = a.material_id);

    DELETE FROM chapes a USING chapes b
    WHERE a.ctid > b.ctid AND a.slug = b.slug
      AND NOT EXISTS (SELECT 1 FROM project_chapes pc WHERE pc.chape_id = a.chape_id);

    DELETE FROM tags a USING tags b
    WHERE a.ctid > b.ctid AND a.slug = b.slug
      AND NOT EXISTS (SELECT 1 FROM project_tags pt WHERE pt.tag_id = a.tag_id);

    DELETE FROM colors a USING colors b
    WHERE a.ctid > b.ctid AND a.name = b.name
      AND NOT EXISTS (SELECT 1 FROM project_colors pc WHERE pc.color_id = a.color_id);

    -- 2. Garantizar restricciones UNIQUE en catálogos si la BD viene de gestor-bd
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'colors'::regclass AND contype = 'u') THEN
        ALTER TABLE colors ADD CONSTRAINT colors_name_key UNIQUE (name);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'categories'::regclass AND contype = 'u') THEN
        ALTER TABLE categories ADD CONSTRAINT categories_slug_key UNIQUE (slug);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'materials'::regclass AND contype = 'u') THEN
        ALTER TABLE materials ADD CONSTRAINT materials_slug_key UNIQUE (slug);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'chapes'::regclass AND contype = 'u') THEN
        ALTER TABLE chapes ADD CONSTRAINT chapes_slug_key UNIQUE (slug);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'tags'::regclass AND contype = 'u') THEN
        ALTER TABLE tags ADD CONSTRAINT tags_slug_key UNIQUE (slug);
    END IF;
END $$;

INSERT INTO categories (name, slug) VALUES
    ('Mesas', 'mesas'),
    ('Sillas', 'sillas'),
    ('Escritorios', 'escritorios'),
    ('Closets', 'closets'),
    ('Camas', 'camas'),
    ('Burós', 'buros'),
    ('Cómodas', 'comodas'),
    ('Libreros', 'libreros'),
    ('Repisas', 'repisas'),
    ('Muebles de TV', 'muebles-tv'),
    ('Alacenas', 'alacenas'),
    ('Barras', 'barras'),
    ('Recepciones', 'recepciones'),
    ('Mostradores', 'mostradores'),
    ('Puertas', 'puertas'),
    ('Cocinas Integrales', 'cocinas-integrales')
ON CONFLICT (slug) DO NOTHING;

INSERT INTO materials (name, slug) VALUES
    ('MDF', 'mdf'),
    ('Melamina', 'melamina'),
    ('Triplay', 'triplay'),
    ('Madera de Pino', 'madera-pino'),
    ('Madera de Encino', 'madera-encino'),
    ('Madera de Nogal', 'madera-nogal'),
    ('Madera de Parota', 'madera-parota'),
    ('Madera de Cedro', 'madera-cedro'),
    ('Madera de Caoba', 'madera-caoba'),
    ('OSB', 'osb'),
    ('Aglomerado', 'aglomerado'),
    ('Acero', 'acero'),
    ('Aluminio', 'aluminio'),
    ('Vidrio', 'vidrio'),
    ('Ratán', 'ratan'),
    ('Bambú', 'bambu')
ON CONFLICT (slug) DO NOTHING;

INSERT INTO chapes (name, slug) VALUES
    ('Bisagras', 'bisagras'),
    ('Correderas', 'correderas'),
    ('Jaladeras', 'jaladeras'),
    ('Patas Metálicas', 'patas-metalicas'),
    ('Ruedas', 'ruedas'),
    ('Pistones Hidráulicos', 'pistones-hidraulicos'),
    ('Cerraduras', 'cerraduras'),
    ('Chapas Magnéticas', 'chapas-magneticas'),
    ('Soportes', 'soportes'),
    ('Escuadras', 'escuadras'),
    ('Niveladores', 'niveladores'),
    ('Rieles', 'rieles'),
    ('Percheros', 'percheros'),
    ('Portavasos', 'portavasos'),
    ('Bisagras de Cierre Suave', 'bisagras-cierre-suave'),
    ('Correderas Telescópicas', 'correderas-telescopicas'),
    ('Sistema Push Open', 'push-open'),
    ('Sistema Soft Close', 'soft-close'),
    ('Iluminación LED', 'iluminacion-led'),
    ('Organizadores Internos', 'organizadores-internos')
ON CONFLICT (slug) DO NOTHING;

INSERT INTO tags (name, slug) VALUES
    ('Moderno', 'moderno'),
    ('Minimalista', 'minimalista'),
    ('Rústico', 'rustico'),
    ('Industrial', 'industrial'),
    ('Clásico', 'clasico'),
    ('Nórdico', 'nordico'),
    ('Vintage', 'vintage'),
    ('Exterior', 'exterior'),
    ('Interior', 'interior'),
    ('Oficina', 'oficina'),
    ('Hogar', 'hogar'),
    ('Comercial', 'comercial'),
    ('Modular', 'modular'),
    ('Empotrado', 'empotrado'),
    ('Flotante', 'flotante'),
    ('Plegable', 'plegable'),
    ('Personalizado', 'personalizado'),
    ('Artesanal', 'artesanal'),
    ('Premium', 'premium'),
    ('Mate', 'mate'),
    ('Brillante', 'brillante'),
    ('Natural', 'natural')
ON CONFLICT (slug) DO NOTHING;
