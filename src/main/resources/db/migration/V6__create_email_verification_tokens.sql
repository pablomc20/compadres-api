-- ============================================================================
-- V6__create_email_verification_tokens.sql
-- Tabla de códigos temporales (OTP de 6 dígitos) para activación de cuentas
-- y verificación de correo electrónico.
-- ============================================================================

CREATE TABLE email_verification_tokens (
    token_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    code_hash VARCHAR(100) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used BOOLEAN NOT NULL DEFAULT false,
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_email_verification_user_active
    ON email_verification_tokens(user_id, used, expires_at DESC);
