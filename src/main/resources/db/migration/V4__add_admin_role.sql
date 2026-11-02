-- ============================================================================
-- V4__add_admin_role.sql
-- Agrega el rol ADMIN al enum role_type para separar permisos administrativos
-- absolutos (como gestión de catálogos) del rol operativo EMPLOYEE.
-- ============================================================================

ALTER TYPE role_type ADD VALUE IF NOT EXISTS 'ADMIN';
