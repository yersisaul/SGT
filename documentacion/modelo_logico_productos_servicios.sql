-- =====================================================================
-- SGT · Script básico del modelo lógico (PostgreSQL)
-- Alcance: web_producto, web_servicio y su relación con
--          usuario, rol, permiso y rol_permiso.
-- Fuente: entidades JPA de cfbd.co.sgt.model, verificado contra la BD
--         local (2026-10-23); actualizado 2026-11-16. En el proyecto real las tablas las crea
--         Hibernate (ddl-auto=update) y los UUID los genera la aplicación.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Seguridad: roles, permisos y usuarios
-- ---------------------------------------------------------------------
CREATE TABLE rol (
    id_rol       UUID         NOT NULL,
    nombre       VARCHAR(255),
    descripcion  VARCHAR(255),
    CONSTRAINT pk_rol PRIMARY KEY (id_rol)
);

-- Permisos con nomenclatura <recurso>.<accion> (p. ej. web_catalogo.read).
CREATE TABLE permiso (
    id_permiso   UUID         NOT NULL,
    codigo       VARCHAR(255),
    descripcion  VARCHAR(255),
    CONSTRAINT pk_permiso PRIMARY KEY (id_permiso)
);

-- Tabla asociativa que resuelve la relación N:M entre rol y permiso.
CREATE TABLE rol_permiso (
    id_rol_permiso  UUID  NOT NULL,
    id_rol          UUID  NOT NULL,
    id_permiso      UUID  NOT NULL,
    CONSTRAINT pk_rol_permiso PRIMARY KEY (id_rol_permiso),
    CONSTRAINT fk_rol_permiso_rol     FOREIGN KEY (id_rol)     REFERENCES rol (id_rol),
    CONSTRAINT fk_rol_permiso_permiso FOREIGN KEY (id_permiso) REFERENCES permiso (id_permiso)
);

-- Cada usuario pertenece a exactamente un rol.
CREATE TABLE usuario (
    id_usuario     UUID          NOT NULL,
    id_rol         UUID          NOT NULL,
    email          VARCHAR(255),
    password_hash  VARCHAR(255),
    nombres        VARCHAR(255),
    apellidos      VARCHAR(255),
    url_img        VARCHAR(255),
    habilitado     BOOLEAN       NOT NULL DEFAULT TRUE,
    eliminado_en   TIMESTAMPTZ,              -- borrado lógico (cuenta anonimizada)
    CONSTRAINT pk_usuario PRIMARY KEY (id_usuario),
    CONSTRAINT fk_usuario_rol FOREIGN KEY (id_rol) REFERENCES rol (id_rol)
);

-- ---------------------------------------------------------------------
-- Sitio web público (CMS): productos y servicios
-- id_usuario_actualiza = último usuario del panel que creó o modificó
-- el registro (opcional).
--
-- Nota: precio y stock de web_producto se incluyen por requerimiento
-- académico del modelo de datos; NO existen en la entidad JPA
-- WebProducto ni en la base de datos desplegada.
-- ---------------------------------------------------------------------
CREATE TABLE web_producto (
    id_producto           UUID          NOT NULL,
    slug                  VARCHAR(120)  NOT NULL,
    nombre                VARCHAR(150)  NOT NULL,
    subtitulo             VARCHAR(200),
    descripcion_corta     VARCHAR(300),
    descripcion           TEXT,
    precio                NUMERIC(12,2) NOT NULL DEFAULT 0,  -- solo documental (ver nota)
    stock                 INTEGER       NOT NULL DEFAULT 0,  -- solo documental (ver nota)
    url_img               VARCHAR(255),
    url_video             VARCHAR(500),
    caracteristicas       JSONB,          -- lista de textos
    modulos               JSONB,          -- lista de {nombre, grupo, descripcion}
    destacado             BOOLEAN       NOT NULL,
    orden                 INTEGER       NOT NULL,
    publicado             BOOLEAN       NOT NULL,
    fecha_creacion        TIMESTAMPTZ   NOT NULL,
    fecha_actualizacion   TIMESTAMPTZ   NOT NULL,
    id_usuario_actualiza  UUID,
    CONSTRAINT pk_web_producto PRIMARY KEY (id_producto),
    CONSTRAINT uk_web_producto_slug UNIQUE (slug),
    CONSTRAINT ck_web_producto_precio CHECK (precio >= 0),
    CONSTRAINT ck_web_producto_stock  CHECK (stock >= 0),
    CONSTRAINT fk_web_producto_usuario FOREIGN KEY (id_usuario_actualiza) REFERENCES usuario (id_usuario)
);

CREATE TABLE web_servicio (
    id_servicio           UUID          NOT NULL,
    slug                  VARCHAR(120)  NOT NULL,
    nombre                VARCHAR(150)  NOT NULL,
    descripcion_corta     VARCHAR(300),
    descripcion           TEXT,
    icono                 VARCHAR(60),    -- ícono Font Awesome 6 sin prefijo "fa-"
    url_img               VARCHAR(255),
    caracteristicas       JSONB,          -- lista de textos
    orden                 INTEGER       NOT NULL,
    publicado             BOOLEAN       NOT NULL,
    fecha_creacion        TIMESTAMPTZ   NOT NULL,
    fecha_actualizacion   TIMESTAMPTZ   NOT NULL,
    id_usuario_actualiza  UUID,
    CONSTRAINT pk_web_servicio PRIMARY KEY (id_servicio),
    CONSTRAINT uk_web_servicio_slug UNIQUE (slug),
    CONSTRAINT fk_web_servicio_usuario FOREIGN KEY (id_usuario_actualiza) REFERENCES usuario (id_usuario)
);

-- ---------------------------------------------------------------------
-- Permisos que autorizan la gestión de productos y servicios
-- (relación por regla de autorización, no por FK).
-- ---------------------------------------------------------------------
-- INSERT INTO permiso (id_permiso, codigo, descripcion) VALUES
--     (gen_random_uuid(), 'web_catalogo.read',   'Consultar productos y servicios'),
--     (gen_random_uuid(), 'web_catalogo.create', 'Crear productos y servicios'),
--     (gen_random_uuid(), 'web_catalogo.update', 'Actualizar productos y servicios'),
--     (gen_random_uuid(), 'web_catalogo.delete', 'Eliminar productos y servicios');
