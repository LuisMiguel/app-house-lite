INSERT INTO app_module (code, name, description, active)
VALUES
    ('mailbox', 'Mailbox', 'Módulo de gestión de la cuenta de correo', TRUE),
    ('mail-filters', 'Mail filters', 'Módulo de filtros de correo', TRUE)
ON CONFLICT (code) DO NOTHING;
