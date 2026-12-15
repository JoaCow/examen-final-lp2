-- =====================================================================================
-- Roles y usuarios de prueba. Se ejecuta DESPUÉS de bd.sql, y también sirve para actualizar
-- una base creada antes de que existieran los roles. No borra nada y se puede repetir.
--   psql -d control_gastos -v ON_ERROR_STOP=1 -f bd/roles.sql
-- =====================================================================================

ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS rol VARCHAR(10) NOT NULL DEFAULT 'USUARIO'
    CONSTRAINT ck_usuarios_rol CHECK (rol IN ('ADMIN', 'USUARIO'));

-- Cuentas solo para probar en local (la contraseña se guarda cifrada con PBKDF2):
--   admin.prueba    / Admin-Prueba-10    → ADMIN   (puede eliminar asignaciones)
--   usuario.prueba  / Usuario-Prueba-10  → USUARIO (al eliminar recibe 403)
INSERT INTO usuarios (usuario, nombre, contrasena_hash, rol, creado_en) VALUES
    ('admin.prueba',   'Administrador de prueba', 'pbkdf2-sha256$600000$d4F2wc5V0FiAYNc22BD+9A==$0+CiZVLyDIMPjgAs/Zofh8Bsz4gpUAUhhanYyVpiV9Q=', 'ADMIN',   now()),
    ('usuario.prueba', 'Usuario de prueba',       'pbkdf2-sha256$600000$GNJYbRNOGjYhyyA2U4OM4Q==$hznN04v8foxU9NP+pjXpi9kjVVJ6WOAypHHXbWez828=', 'USUARIO', now())
ON CONFLICT (usuario) DO NOTHING;
