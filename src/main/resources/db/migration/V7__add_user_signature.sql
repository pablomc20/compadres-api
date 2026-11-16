-- ============================================================================
-- V7__add_user_signature.sql
-- Agrega el valor SIGNED al enum image_type y la columna signature_image_id
-- en la tabla users para vincular la firma digital predeterminada del usuario.
-- ============================================================================

ALTER TYPE image_type ADD VALUE IF NOT EXISTS 'SIGNED';

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS signature_image_id UUID REFERENCES images(image_id) ON DELETE SET NULL;
