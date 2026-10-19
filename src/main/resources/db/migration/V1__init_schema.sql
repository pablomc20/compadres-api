-- ============================================================================
-- V1__init_schema.sql
-- Esquema base para Compadres API (Spring Boot 4.1 + Java 25)
-- ============================================================================

-- 1. Tipos ENUM
CREATE TYPE request_status AS ENUM ('PENDING', 'APPROVED', 'REJECTED');

CREATE TYPE project_status AS ENUM (
    'NOT_APPLIED', 'DESIGNED', 'ACQUIRED', 'CUT',
    'ASSEMBLED', 'FINISHED', 'DELIVERED', 'REPAIRED'
);

CREATE TYPE request_type AS ENUM ('NEW', 'GARANTY', 'REPAIR');
CREATE TYPE role_type AS ENUM ('PUBLIC', 'CLIENT', 'EMPLOYEE');
CREATE TYPE image_type AS ENUM ('INITIAL', 'PROGRESS', 'FINAL', 'PORTAFOLIO', 'GARANTY');
CREATE TYPE image_visibility AS ENUM ('PRIVATE', 'CLIENT', 'PUBLIC');
CREATE TYPE notification_type AS ENUM ('NEW_REQUEST', 'NEW_STATUS', 'NEW_COMMENT', 'NEW_PROJECT');
CREATE TYPE payment_type AS ENUM ('FIRST', 'SECOND', 'FINAL');
CREATE TYPE legal_person_type AS ENUM ('FISICA', 'MORAL');
CREATE TYPE contract_status AS ENUM ('DRAFT', 'SENT', 'SIGNED', 'CANCELLED');

-- 2. Analítica de App Móvil
CREATE TABLE mobile_app_clicks (
    id BIGSERIAL PRIMARY KEY,
    event_type VARCHAR(50) NOT NULL,
    event_date TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    session_id VARCHAR(255)
);

-- 3. Catálogos e Imágenes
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

-- 4. Usuarios, Detalles y Direcciones
CREATE TABLE users (
    user_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(100) UNIQUE,
    password VARCHAR(100),
    enabled BOOLEAN NOT NULL DEFAULT false,
    role role_type NOT NULL DEFAULT 'PUBLIC',
    email_verified BOOLEAN NOT NULL DEFAULT false,
    phone_verified BOOLEAN NOT NULL DEFAULT false,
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

-- 5. Proyectos y Tablas Intermedias (N:M)
CREATE TABLE projects (
    project_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title VARCHAR(255) NOT NULL,
    size VARCHAR(80),
    style VARCHAR(80),
    status project_status NOT NULL DEFAULT 'NOT_APPLIED',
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

-- 6. Solicitudes, Contratos, Pagos, Historial y Notificaciones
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

-- 7. Índices de Rendimiento
CREATE INDEX idx_clicks_date ON mobile_app_clicks(event_date);
CREATE INDEX idx_users_role ON users(role);
CREATE INDEX idx_addresses_user_detail ON addresses(user_detail_id);

CREATE INDEX idx_projects_client ON projects(user_client);
CREATE INDEX idx_projects_employee ON projects(user_employee);
CREATE INDEX idx_projects_status ON projects(status);
CREATE INDEX idx_projects_estimated_date ON projects(estimated_completion_date);
CREATE INDEX idx_projects_client_status ON projects(user_client, status);
CREATE INDEX idx_projects_employee_status ON projects(user_employee, status);

CREATE INDEX idx_project_images_type ON project_images(type);
CREATE INDEX idx_project_images_visibility ON project_images(visibility);

CREATE INDEX idx_requests_project ON requests(project_id);
CREATE INDEX idx_contracts_project ON contracts(project_id);
CREATE INDEX idx_payments_project ON payments(project_id);
CREATE INDEX idx_status_log_project_date ON project_status_log(project_id, created_at DESC);
CREATE INDEX idx_notifications_user_read ON notifications(user_id, is_read);
