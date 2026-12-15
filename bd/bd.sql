-- =====================================================================================
-- Control de Gastos · Script de la base de datos (PostgreSQL 18)
--
-- Corre desde cero sobre una base VACÍA y sin errores:
--   createdb control_gastos
--   psql -d control_gastos -v ON_ERROR_STOP=1 -f bd/bd.sql
--
-- No borra nada (no tiene DROP): si las tablas ya existen, se detiene en la primera sentencia.
-- Hibernate no crea tablas (ddl-auto=validate): solo comprueba que las entidades coincidan con esto.
-- =====================================================================================

-- Personas que usan el sistema. La contraseña se guarda cifrada (PBKDF2), nunca en texto plano.
CREATE TABLE usuarios (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario         VARCHAR(30)  NOT NULL CONSTRAINT uk_usuarios_usuario UNIQUE,
    nombre          VARCHAR(60)  NOT NULL,
    cedula          VARCHAR(10)  CONSTRAINT uk_usuarios_cedula UNIQUE
                    CONSTRAINT ck_usuarios_cedula CHECK (cedula ~ '^[0-9]{10}$'),
    contrasena_hash VARCHAR(255) NOT NULL,
    rol             VARCHAR(10)  NOT NULL DEFAULT 'USUARIO'
                    CONSTRAINT ck_usuarios_rol CHECK (rol IN ('ADMIN', 'USUARIO')),
    creado_en       TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

-- Sesiones abiertas. Se guarda el hash SHA-256 del token, no el token.
CREATE TABLE sesiones (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuarios (id),
    token_hash VARCHAR(64) NOT NULL CONSTRAINT uk_sesiones_token_hash UNIQUE,
    creada_en  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expira_en  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_sesiones_fechas CHECK (expira_en > creada_en)
);

-- Categorías de cada usuario (Comida, Sueldo...). Se usan en el select del formulario de movimientos.
CREATE TABLE categorias (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  BIGINT       NOT NULL REFERENCES usuarios (id),
    nombre      VARCHAR(50)  NOT NULL,
    tipo        VARCHAR(10)  NOT NULL CONSTRAINT ck_categorias_tipo CHECK (tipo IN ('INGRESO', 'GASTO')),
    descripcion VARCHAR(255),
    CONSTRAINT uk_categorias_usuario_nombre UNIQUE (usuario_id, nombre)
);

-- Entidad principal: cada ingreso o gasto. El tipo sale de la categoría.
-- origen: WEB (frontend) o SOAP (lo registró el sistema externo, el banco simulado).
CREATE TABLE movimientos (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id   BIGINT         NOT NULL REFERENCES usuarios (id),
    categoria_id BIGINT         NOT NULL REFERENCES categorias (id),
    monto        NUMERIC(12, 2) NOT NULL CONSTRAINT ck_movimientos_monto CHECK (monto > 0),
    fecha        DATE           NOT NULL,
    descripcion  VARCHAR(255),
    origen       VARCHAR(10)    NOT NULL DEFAULT 'WEB' CONSTRAINT ck_movimientos_origen CHECK (origen IN ('WEB', 'SOAP'))
);

-- Índice para la búsqueda: cada consulta filtra por usuario y ordena por fecha.
-- En la prueba de estrés, sin él PostgreSQL recorría la tabla entera (Seq Scan).
CREATE INDEX ix_movimientos_usuario_fecha ON movimientos (usuario_id, fecha);

-- Pagos que se repiten (arriendo, internet...). Este módulo usa JDBC puro.
CREATE TABLE gastos_fijos (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id   BIGINT         NOT NULL REFERENCES usuarios (id),
    nombre       VARCHAR(60)    NOT NULL,
    monto        NUMERIC(10, 2) NOT NULL CONSTRAINT ck_gastos_fijos_monto CHECK (monto > 0),
    frecuencia   VARCHAR(15)    NOT NULL
                 CONSTRAINT ck_gastos_fijos_frecuencia CHECK (frecuencia IN ('SEMANAL', 'MENSUAL', 'TRIMESTRAL', 'ANUAL')),
    medio_pago   VARCHAR(20)    NOT NULL
                 CONSTRAINT ck_gastos_fijos_medio_pago
                 CHECK (medio_pago IN ('EFECTIVO', 'TARJETA_DEBITO', 'TARJETA_CREDITO', 'TRANSFERENCIA')),
    proximo_pago DATE           NOT NULL
);

-- Un usuario no puede tener dos gastos fijos con el mismo nombre (sin distinguir mayúsculas).
CREATE UNIQUE INDEX uk_gastos_fijos_usuario_nombre ON gastos_fijos (usuario_id, LOWER(nombre));

-- =====================================================================================
-- Semilla (5 registros o más por tabla). Datos ficticios.
-- Las contraseñas de estas cuentas son aleatorias y no se guardaron en ningún lado, así que
-- nadie puede entrar con ellas: para probar la app, crea tu propia cuenta en el frontend.
-- Las cédulas son ficticias (provincia 30 = emitidas en el exterior) y tienen el dígito verificador correcto.
-- =====================================================================================

INSERT INTO usuarios (usuario, nombre, cedula, contrasena_hash, creado_en) VALUES
    ('ana.ruiz', 'Ana Ruiz', '3000000012', 'pbkdf2-sha256$600000$oTltWTnFuHX1ilvBq6bu8A==$V8Qc5NPQqTUXvjqdlilNfT2nKHVjjuB6MfiU8MPnXrw=', now()),
    ('carlos.mena', 'Carlos Mena', '3000000020', 'pbkdf2-sha256$600000$ug6EWvj72p/AYuI3xVrRpg==$XrodYU1KgY8vrXYeiS7WFQCtcTxYlFNiQk2USeU7fLk=', now()),
    ('lucia.paz', 'Lucía Paz', '3000000038', 'pbkdf2-sha256$600000$oTZhcZ0ouiyOAtGNjShSzQ==$fd8CjJvjh7seM2oC/Vh8l1Oih4ZoTYdns+lgI8lcmzM=', now()),
    ('diego.vera', 'Diego Vera', '3000000046', 'pbkdf2-sha256$600000$Dq8myCa+nR4WFA+njGmSRQ==$y5OWAdKa49TRhHnGk2tBVyiksRu6FUf0nG+UhdVCcWY=', now()),
    ('sofia.leon', 'Sofía León', '3000000053', 'pbkdf2-sha256$600000$dYSUzEsdAdTj8XE0UEbV8Q==$iW4toIcLFAW0t8wT3MLhlMOAX3FlMeNjUNlZB2IhYA0=', now());

-- Sesiones ya vencidas (solo para que la tabla tenga datos de ejemplo).
INSERT INTO sesiones (usuario_id, token_hash, creada_en, expira_en) VALUES
    (1, 'fdc85af08568c9448c70f7aa40dcbfc77e586c8caeac50307a1ddd99e67c6044', now() - interval '8 days', now() - interval '1 day'),
    (2, '60a22116c690aeb22b52636e82aa0f9a8f74c4143746e423cffa1998cf5992b1', now() - interval '8 days', now() - interval '1 day'),
    (3, '1bf084b492b16462af3248b4477e525e2c0446770828f5f62ed9d34d27e99f81', now() - interval '8 days', now() - interval '1 day'),
    (4, '318bd957dca159f95bfb3872c02253d82046c994c68d472455d2dddfe4e4ecf5', now() - interval '8 days', now() - interval '1 day'),
    (5, '220e6ee695591de3331f48ffbecb17231d923210fabc3e4ed2853a928e7d8453', now() - interval '8 days', now() - interval '1 day');

INSERT INTO categorias (usuario_id, nombre, tipo, descripcion) VALUES
    (1, 'Sueldo',      'INGRESO', 'Pago mensual'),
    (1, 'Comida',      'GASTO',   'Almuerzos y supermercado'),
    (1, 'Transporte',  'GASTO',   'Bus y taxi'),
    (2, 'Ventas',      'INGRESO', NULL),
    (2, 'Servicios',   'GASTO',   'Luz, agua e internet'),
    (3, 'Educación',   'GASTO',   'Matrícula y libros');

INSERT INTO movimientos (usuario_id, categoria_id, monto, fecha, descripcion, origen) VALUES
    (1, 1, 850.00, CURRENT_DATE - 10, 'Sueldo de noviembre',        'WEB'),
    (1, 2,   3.50, CURRENT_DATE - 2,  'Almuerzo',                   'WEB'),
    (1, 2,  42.80, CURRENT_DATE - 5,  'Supermercado',               'SOAP'),
    (1, 3,   0.35, CURRENT_DATE - 1,  'Pasaje de bus',              'WEB'),
    (2, 4, 120.00, CURRENT_DATE - 3,  'Venta de artesanías',        'WEB'),
    (2, 5,  28.50, CURRENT_DATE - 7,  'Internet del hogar',         'SOAP'),
    (3, 6,  65.00, CURRENT_DATE - 15, 'Libros del semestre',        'WEB');

INSERT INTO gastos_fijos (usuario_id, nombre, monto, frecuencia, medio_pago, proximo_pago) VALUES
    (1, 'Arriendo',               250.00, 'MENSUAL',    'TRANSFERENCIA',   CURRENT_DATE + 3),
    (1, 'Internet del hogar',      28.50, 'MENSUAL',    'TARJETA_DEBITO',  CURRENT_DATE + 12),
    (1, 'Transporte (bus)',         5.00, 'SEMANAL',    'EFECTIVO',        CURRENT_DATE + 1),
    (2, 'Gimnasio',                90.00, 'TRIMESTRAL', 'TARJETA_CREDITO', CURRENT_DATE + 40),
    (3, 'Dominio del portafolio',  12.00, 'ANUAL',      'TARJETA_CREDITO', CURRENT_DATE + 150);
