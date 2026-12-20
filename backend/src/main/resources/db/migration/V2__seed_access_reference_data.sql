INSERT INTO app_group (name, description, parent_id)
VALUES ('Root', 'Grupo raíz del sistema', NULL)
ON CONFLICT DO NOTHING;

INSERT INTO app_module (code, name, description, active)
VALUES
    ('users', 'Users', 'Módulo de gestión de usuarios', TRUE),
    ('groups', 'Groups', 'Módulo de gestión de grupos', TRUE),
    ('modules', 'Modules', 'Módulo de gestión de módulos', TRUE),
    ('access-logs', 'Access logs', 'Módulo de registros de acceso', TRUE)
ON CONFLICT (code) DO NOTHING;
