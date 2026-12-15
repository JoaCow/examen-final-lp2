-- =====================================================================================
-- Tema 10 · Transporte escolar: asignación de estudiantes a rutas (PostgreSQL 18)
--
-- Crea desde cero las 2 tablas del tema, con sus restricciones y su semilla:
--   psql -d control_gastos -v ON_ERROR_STOP=1 -f transporte-escolar/bd.sql
--
-- Se puede repetir: BORRA las tablas asignacion y ruta, y las vuelve a crear con la semilla.
-- No toca ninguna otra tabla. Todo va en una transacción: si algo falla, no queda nada a medias.
-- =====================================================================================

BEGIN;

DROP TABLE IF EXISTS asignacion;
DROP TABLE IF EXISTS ruta;

-- Tabla relacionada: los recorridos y cuántos estudiantes caben en cada uno.
CREATE TABLE ruta (
    id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre    VARCHAR(60) NOT NULL CONSTRAINT uk_ruta_nombre UNIQUE,
    capacidad INTEGER     NOT NULL CONSTRAINT ck_ruta_capacidad CHECK (capacidad BETWEEN 5 AND 45)
);

-- Tabla principal: qué estudiante viaja en qué ruta.
CREATE TABLE asignacion (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo                 VARCHAR(8)     NOT NULL CONSTRAINT uk_asignacion_codigo UNIQUE
                           CONSTRAINT ck_asignacion_codigo CHECK (codigo ~ '^ASG-[0-9]{4}$'),
    estudiante_nombre      VARCHAR(100)   NOT NULL,
    representante_telefono VARCHAR(10)    NOT NULL
                           CONSTRAINT ck_asignacion_telefono CHECK (representante_telefono ~ '^[0-9]{10}$'),
    fecha_inicio           DATE           NOT NULL,
    pension                NUMERIC(10, 2) NOT NULL CONSTRAINT ck_asignacion_pension CHECK (pension > 0),
    estado                 VARCHAR(10)    NOT NULL
                           CONSTRAINT ck_asignacion_estado CHECK (estado IN ('ACTIVA', 'SUSPENDIDA')),
    ruta_id                BIGINT         NOT NULL CONSTRAINT fk_asignacion_ruta REFERENCES ruta (id)
);

-- La regla del cupo cuenta las asignaciones ACTIVAS de una ruta cada vez que se guarda.
CREATE INDEX ix_asignacion_ruta_estado ON asignacion (ruta_id, estado);

-- Semilla (5 registros por tabla). Datos ficticios.
INSERT INTO ruta (nombre, capacidad) VALUES
    ('Norte - Carcelén',      5),
    ('Sur - Quitumbe',       30),
    ('Valle - Cumbayá',      20),
    ('Centro - La Mariscal', 15),
    ('Valle - Sangolquí',    45);

-- Las 5 están ACTIVAS en 'Norte - Carcelén', que tiene capacidad 5: queda llena a propósito,
-- para ver el 409 de la regla de negocio con solo intentar agregar una más.
INSERT INTO asignacion (codigo, estudiante_nombre, representante_telefono, fecha_inicio, pension, estado, ruta_id)
SELECT datos.codigo, datos.estudiante, datos.telefono, datos.fecha, datos.pension, 'ACTIVA', ruta.id
FROM ruta
CROSS JOIN (VALUES
    ('ASG-0001', 'Mateo Andrade',   '0990000001', DATE '2026-09-07', 45.00),
    ('ASG-0002', 'Valentina Cueva', '0990000002', DATE '2026-09-07', 45.00),
    ('ASG-0003', 'Emilio Torres',   '0990000003', DATE '2026-09-14', 45.00),
    ('ASG-0004', 'Camila Rosero',   '0990000004', DATE '2026-10-01', 50.50),
    ('ASG-0005', 'Nicolás Viteri',  '0990000005', DATE '2026-11-03', 50.50)
) AS datos (codigo, estudiante, telefono, fecha, pension)
WHERE ruta.nombre = 'Norte - Carcelén'
ORDER BY datos.codigo;

COMMIT;
