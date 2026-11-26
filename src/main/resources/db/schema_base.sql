-- ============================================================================
-- schema_base.sql
-- Esquema DDL consolidado y datos semilla base para Compadres API
-- Integra migraciones: V1 (Init), V2 (Seeds Catálogos), V3 (Seeds Colores),
--                      V4 (Rol ADMIN), V5 (Password Reset Tokens),
--                      V6 (Email Verification Tokens), V7 (Firma de Usuarios),
--                      V8 (Orden de imágenes PORTAFOLIO en project_images)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 0. LIMPIEZA PREVIA (ÍNDICES, TABLAS Y TIPOS ENUM)
-- ----------------------------------------------------------------------------
DROP INDEX IF EXISTS idx_notifications_user_read;
DROP INDEX IF EXISTS idx_status_log_project_date;
DROP INDEX IF EXISTS idx_payments_project;
DROP INDEX IF EXISTS idx_contracts_project;
DROP INDEX IF EXISTS idx_requests_project;
DROP INDEX IF EXISTS idx_project_images_project_type_order;
DROP INDEX IF EXISTS idx_project_images_visibility;
DROP INDEX IF EXISTS idx_project_images_type;
DROP INDEX IF EXISTS idx_projects_employee_status;
DROP INDEX IF EXISTS idx_projects_client_status;
DROP INDEX IF EXISTS idx_projects_estimated_date;
DROP INDEX IF EXISTS idx_projects_status;
DROP INDEX IF EXISTS idx_projects_employee;
DROP INDEX IF EXISTS idx_projects_client;
DROP INDEX IF EXISTS idx_email_verification_user_active;
DROP INDEX IF EXISTS idx_password_reset_user_active;
DROP INDEX IF EXISTS idx_addresses_user_detail;
DROP INDEX IF EXISTS idx_users_role;
DROP INDEX IF EXISTS idx_clicks_date;

DROP TABLE IF EXISTS notifications CASCADE;
DROP TABLE IF EXISTS project_status_log CASCADE;
DROP TABLE IF EXISTS payments CASCADE;
DROP TABLE IF EXISTS contracts CASCADE;
DROP TABLE IF EXISTS requests CASCADE;
DROP TABLE IF EXISTS project_chapes CASCADE;
DROP TABLE IF EXISTS project_materials CASCADE;
DROP TABLE IF EXISTS project_images CASCADE;
DROP TABLE IF EXISTS project_tags CASCADE;
DROP TABLE IF EXISTS project_colors CASCADE;
DROP TABLE IF EXISTS projects CASCADE;
DROP TABLE IF EXISTS email_verification_tokens CASCADE;
DROP TABLE IF EXISTS password_reset_tokens CASCADE;
DROP TABLE IF EXISTS addresses CASCADE;
DROP TABLE IF EXISTS user_details CASCADE;
DROP TABLE IF EXISTS users CASCADE;
DROP TABLE IF EXISTS images CASCADE;
DROP TABLE IF EXISTS tags CASCADE;
DROP TABLE IF EXISTS chapes CASCADE;
DROP TABLE IF EXISTS materials CASCADE;
DROP TABLE IF EXISTS categories CASCADE;
DROP TABLE IF EXISTS colors CASCADE;
DROP TABLE IF EXISTS mobile_app_clicks CASCADE;

DROP TYPE IF EXISTS contract_status CASCADE;
DROP TYPE IF EXISTS legal_person_type CASCADE;
DROP TYPE IF EXISTS payment_type CASCADE;
DROP TYPE IF EXISTS notification_type CASCADE;
DROP TYPE IF EXISTS image_visibility CASCADE;
DROP TYPE IF EXISTS image_type CASCADE;
DROP TYPE IF EXISTS role_type CASCADE;
DROP TYPE IF EXISTS request_type CASCADE;
DROP TYPE IF EXISTS project_status CASCADE;
DROP TYPE IF EXISTS request_status CASCADE;

-- ----------------------------------------------------------------------------
-- 1. TIPOS ENUM
-- ----------------------------------------------------------------------------
CREATE TYPE request_status AS ENUM ('PENDING', 'APPROVED', 'REJECTED');

CREATE TYPE project_status AS ENUM (
    'NOT_APPLIED', 'DESIGNED', 'ACQUIRED', 'CUT',
    'ASSEMBLED', 'FINISHED', 'DELIVERED', 'REPAIRED'
);

CREATE TYPE request_type AS ENUM ('NEW', 'GARANTY', 'REPAIR');
CREATE TYPE role_type AS ENUM ('PUBLIC', 'CLIENT', 'EMPLOYEE', 'ADMIN');
CREATE TYPE image_type AS ENUM ('INITIAL', 'PROGRESS', 'FINAL', 'PORTAFOLIO', 'GARANTY', 'SIGNED');
CREATE TYPE image_visibility AS ENUM ('PRIVATE', 'CLIENT', 'PUBLIC');
CREATE TYPE notification_type AS ENUM ('NEW_REQUEST', 'NEW_STATUS', 'NEW_COMMENT', 'NEW_PROJECT');
CREATE TYPE payment_type AS ENUM ('FIRST', 'SECOND', 'FINAL');
CREATE TYPE legal_person_type AS ENUM ('FISICA', 'MORAL');
CREATE TYPE contract_status AS ENUM ('DRAFT', 'SENT', 'SIGNED', 'CANCELLED');

-- ----------------------------------------------------------------------------
-- 2. ANALÍTICA DE APP MÓVIL
-- ----------------------------------------------------------------------------
CREATE TABLE mobile_app_clicks (
    id BIGSERIAL PRIMARY KEY,
    event_type VARCHAR(50) NOT NULL,
    event_date TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    session_id VARCHAR(255)
);

-- ----------------------------------------------------------------------------
-- 3. CATÁLOGOS E IMÁGENES
-- ----------------------------------------------------------------------------
CREATE TABLE colors (
    color_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE categories (
    category_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(50) NOT NULL,
    slug VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE materials (
    material_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(50) NOT NULL,
    slug VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE chapes (
    chape_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(50) NOT NULL,
    slug VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE tags (
    tag_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(50) NOT NULL,
    slug VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE images (
    image_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    filename VARCHAR(100) NOT NULL,
    ext VARCHAR(10) NOT NULL,
    mimetype VARCHAR(50) NOT NULL,
    size INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- 4. USUARIOS, DETALLES, DIRECCIONES Y RECUPERACIÓN DE CONTRASEÑA
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    user_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(100) UNIQUE,
    password VARCHAR(100),
    enabled BOOLEAN NOT NULL DEFAULT false,
    role role_type NOT NULL DEFAULT 'PUBLIC',
    email_verified BOOLEAN NOT NULL DEFAULT false,
    phone_verified BOOLEAN NOT NULL DEFAULT false,
    signature_image_id UUID REFERENCES images(image_id) ON DELETE SET NULL,
    deleted_at TIMESTAMPTZ DEFAULT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE user_details (
    user_detail_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    url_image VARCHAR(250),
    phone VARCHAR(20) UNIQUE,
    person_type legal_person_type NOT NULL DEFAULT 'FISICA',
    legal_name VARCHAR(200),
    tax_id VARCHAR(20),
    legal_representative VARCHAR(100) NOT NULL,
    user_id UUID UNIQUE NOT NULL REFERENCES users(user_id) ON DELETE CASCADE
);

CREATE TABLE addresses (
    address_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    street VARCHAR(100) NOT NULL,
    number VARCHAR(20) NOT NULL,
    interior_number VARCHAR(20),
    state VARCHAR(100) NOT NULL,
    country VARCHAR(50) NOT NULL DEFAULT 'México',
    neighborhood VARCHAR(100) NOT NULL,
    city VARCHAR(100) NOT NULL,
    zip_code VARCHAR(5) NOT NULL,
    user_detail_id UUID NOT NULL REFERENCES user_details(user_detail_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE password_reset_tokens (
    token_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    code_hash VARCHAR(100) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used BOOLEAN NOT NULL DEFAULT false,
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE email_verification_tokens (
    token_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    code_hash VARCHAR(100) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used BOOLEAN NOT NULL DEFAULT false,
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- 5. PROYECTOS Y TABLAS INTERMEDIAS (N:M)
-- ----------------------------------------------------------------------------
CREATE TABLE projects (
    project_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title VARCHAR(255) NOT NULL,
    size VARCHAR(80),
    style VARCHAR(80),
    status project_status NOT NULL DEFAULT 'NOT_APPLIED',
    visible_in_portfolio BOOLEAN NOT NULL DEFAULT FALSE,
    additionals VARCHAR(255),
    start_date DATE,
    estimated_completion_date DATE,
    actual_completion_date DATE,
    budget DECIMAL(12, 2),
    category_id UUID NOT NULL REFERENCES categories(category_id) ON DELETE RESTRICT,
    user_client UUID NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
    user_employee UUID NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE project_colors (
    project_color_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    color_id UUID NOT NULL REFERENCES colors(color_id) ON DELETE RESTRICT,
    CONSTRAINT uq_project_colors UNIQUE (project_id, color_id)
);

CREATE TABLE project_tags (
    project_tag_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    tag_id UUID NOT NULL REFERENCES tags(tag_id) ON DELETE RESTRICT,
    CONSTRAINT uq_project_tags UNIQUE (project_id, tag_id)
);

CREATE TABLE project_images (
    project_image_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type image_type NOT NULL DEFAULT 'INITIAL',
    visibility image_visibility NOT NULL DEFAULT 'PRIVATE',
    display_order INTEGER DEFAULT NULL,
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    image_id UUID NOT NULL REFERENCES images(image_id) ON DELETE CASCADE,
    CONSTRAINT uq_project_images UNIQUE (project_id, image_id)
);

CREATE TABLE project_materials (
    project_material_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    material_id UUID NOT NULL REFERENCES materials(material_id) ON DELETE RESTRICT,
    CONSTRAINT uq_project_materials UNIQUE (project_id, material_id)
);

CREATE TABLE project_chapes (
    project_chape_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    chape_id UUID NOT NULL REFERENCES chapes(chape_id) ON DELETE RESTRICT,
    CONSTRAINT uq_project_chapes UNIQUE (project_id, chape_id)
);

-- ----------------------------------------------------------------------------
-- 6. SOLICITUDES, CONTRATOS, PAGOS, HISTORIAL Y NOTIFICACIONES
-- ----------------------------------------------------------------------------
CREATE TABLE requests (
    request_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type request_type NOT NULL DEFAULT 'NEW',
    status request_status NOT NULL DEFAULT 'PENDING',
    message VARCHAR(255),
    quote_date DATE,
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    address_id UUID NOT NULL REFERENCES addresses(address_id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE contracts (
    contract_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    status contract_status NOT NULL DEFAULT 'DRAFT',
    file_url VARCHAR(255),
    signed_at TIMESTAMPTZ,
    final_amount DECIMAL(12, 2) NOT NULL,
    number_payments INT NOT NULL,
    description VARCHAR(255),
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE payments (
    payment_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    amount DECIMAL(12, 2) NOT NULL,
    payment_date TIMESTAMPTZ,
    type payment_type NOT NULL DEFAULT 'FIRST',
    paid BOOLEAN NOT NULL DEFAULT false,
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE project_status_log (
    status_log_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    new_status project_status NOT NULL,
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    changed_by_user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE notifications (
    notification_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message VARCHAR(255),
    type notification_type NOT NULL DEFAULT 'NEW_PROJECT',
    is_read BOOLEAN NOT NULL DEFAULT false,
    project_id UUID NOT NULL REFERENCES projects(project_id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- 7. ÍNDICES DE RENDIMIENTO
-- ----------------------------------------------------------------------------
CREATE INDEX idx_clicks_date ON mobile_app_clicks(event_date);
CREATE INDEX idx_users_role ON users(role);
CREATE INDEX idx_addresses_user_detail ON addresses(user_detail_id);
CREATE INDEX idx_password_reset_user_active ON password_reset_tokens(user_id, used, expires_at DESC);
CREATE INDEX idx_email_verification_user_active ON email_verification_tokens(user_id, used, expires_at DESC);

CREATE INDEX idx_projects_client ON projects(user_client);
CREATE INDEX idx_projects_employee ON projects(user_employee);
CREATE INDEX idx_projects_status ON projects(status);
CREATE INDEX idx_projects_estimated_date ON projects(estimated_completion_date);
CREATE INDEX idx_projects_client_status ON projects(user_client, status);
CREATE INDEX idx_projects_employee_status ON projects(user_employee, status);

CREATE INDEX idx_project_images_type ON project_images(type);
CREATE INDEX idx_project_images_visibility ON project_images(visibility);
CREATE INDEX idx_project_images_project_type_order ON project_images(project_id, type, display_order);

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

CREATE INDEX idx_requests_project ON requests(project_id);
CREATE INDEX idx_contracts_project ON contracts(project_id);
CREATE INDEX idx_payments_project ON payments(project_id);
CREATE INDEX idx_status_log_project_date ON project_status_log(project_id, created_at DESC);
CREATE INDEX idx_notifications_user_read ON notifications(user_id, is_read);

-- ----------------------------------------------------------------------------
-- 8. DATOS SEMILLA BASE (CATÁLOGOS Y COLORES)
-- ----------------------------------------------------------------------------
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

INSERT INTO colors (name) VALUES
    ('Blanco'),
    ('Negro'),
    ('Natural'),
    ('Nogal'),
    ('Roble'),
    ('Caoba'),
    ('Chocolate'),
    ('Gris'),
    ('Wengué'),
    ('Cedro'),
    ('Encino'),
    ('Parota')
ON CONFLICT (name) DO NOTHING;
