-- ============================================================================
-- V3__seed_colors.sql
-- Datos semilla de colores base para proyectos de carpintería
-- ============================================================================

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
