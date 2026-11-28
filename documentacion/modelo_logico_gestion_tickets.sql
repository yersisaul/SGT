-- =====================================================================
-- SGT · Script básico del modelo lógico (PostgreSQL)
-- Alcance: tablas principales del Sistema de Gestión de Tickets:
--          flujo Solicitud → Requerimiento → Aprobación → Orden de
--          Trabajo, con sus catálogos (especialidad, estado, activo)
--          y la seguridad (usuario, rol).
-- Fuente: entidades JPA de cfbd.co.sgt.model (2026-11-16). En el
--         proyecto real las tablas las crea Hibernate (ddl-auto=update),
--         los UUID los genera la aplicación y src/main/resources/db/
--         init.sql agrega secuencias e índices.
-- Fuera de alcance: permiso y rol_permiso (ver
--         modelo_logico_productos_servicios.sql), historial_solicitud,
--         historial_requerimiento, derivacion, nota_orden,
--         activo_especialidad y las tablas de SLA y notificaciones.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Seguridad
-- ---------------------------------------------------------------------
CREATE TABLE rol (
    id_rol       UUID          NOT NULL,
    nombre       VARCHAR(255),
    descripcion  VARCHAR(255),
    CONSTRAINT pk_rol PRIMARY KEY (id_rol)
);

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
-- Catálogos
-- ---------------------------------------------------------------------
-- Desarrollo, Implementación, DevOps, Soporte…
CREATE TABLE especialidad (
    id_especialidad  UUID          NOT NULL,
    nombre           VARCHAR(255),
    descripcion      VARCHAR(255),
    CONSTRAINT pk_especialidad PRIMARY KEY (id_especialidad)
);

-- Estados compartidos por solicitudes, requerimientos y órdenes.
CREATE TABLE estado (
    id_estado  UUID          NOT NULL,
    nombre     VARCHAR(255),
    CONSTRAINT pk_estado PRIMARY KEY (id_estado)
);

-- Relación N:M usuario–especialidad; es_responsable marca al líder.
CREATE TABLE usuario_especialidad (
    id_usuario_especialidad  UUID     NOT NULL,
    id_usuario               UUID     NOT NULL,
    id_especialidad          UUID     NOT NULL,
    es_responsable           BOOLEAN  NOT NULL,   -- la aplicación usa FALSE por defecto
    CONSTRAINT pk_usuario_especialidad PRIMARY KEY (id_usuario_especialidad),
    CONSTRAINT uk_usuario_especialidad UNIQUE (id_usuario, id_especialidad),
    CONSTRAINT fk_ue_usuario      FOREIGN KEY (id_usuario)      REFERENCES usuario (id_usuario),
    CONSTRAINT fk_ue_especialidad FOREIGN KEY (id_especialidad) REFERENCES especialidad (id_especialidad)
);

CREATE TABLE activo (
    id_activo        UUID          NOT NULL,
    id_especialidad  UUID          NOT NULL,
    codigo           VARCHAR(255),
    nombre           VARCHAR(255),
    descripcion      VARCHAR(255),
    ubicacion        VARCHAR(255),
    url_img          VARCHAR(255),
    CONSTRAINT pk_activo PRIMARY KEY (id_activo),
    CONSTRAINT fk_activo_especialidad FOREIGN KEY (id_especialidad) REFERENCES especialidad (id_especialidad)
);

-- ---------------------------------------------------------------------
-- Gestión de casos
-- Las tablas con eliminado_en usan borrado lógico; id_usuario_eliminado
-- registra quién eliminó.
-- ---------------------------------------------------------------------
-- [1] El cliente registra la solicitud de atención.
CREATE TABLE solicitud (
    id_solicitud          UUID          NOT NULL,
    id_usuario            UUID          NOT NULL,   -- cliente que la registra
    id_activo             UUID          NOT NULL,
    id_estado             UUID          NOT NULL,
    id_especialidad       UUID          NOT NULL,
    numero_solicitud      VARCHAR(255),             -- consecutivo (seq_solicitud)
    prioridad             VARCHAR(255),
    fecha_registro        TIMESTAMPTZ,
    descripcion           TEXT,
    url_adjunto           VARCHAR(255),
    eliminado_en          TIMESTAMPTZ,
    id_usuario_eliminado  UUID,
    CONSTRAINT pk_solicitud PRIMARY KEY (id_solicitud),
    CONSTRAINT fk_solicitud_usuario      FOREIGN KEY (id_usuario)           REFERENCES usuario (id_usuario),
    CONSTRAINT fk_solicitud_activo       FOREIGN KEY (id_activo)            REFERENCES activo (id_activo),
    CONSTRAINT fk_solicitud_estado       FOREIGN KEY (id_estado)            REFERENCES estado (id_estado),
    CONSTRAINT fk_solicitud_especialidad FOREIGN KEY (id_especialidad)      REFERENCES especialidad (id_especialidad),
    CONSTRAINT fk_solicitud_eliminado    FOREIGN KEY (id_usuario_eliminado) REFERENCES usuario (id_usuario)
);

-- [6] Fuera de contrato: el despachador crea un requerimiento.
CREATE TABLE requerimiento (
    id_requerimiento      UUID          NOT NULL,
    id_usuario            UUID          NOT NULL,   -- despachador que lo crea
    id_estado             UUID          NOT NULL,
    id_especialidad       UUID          NOT NULL,
    id_solicitud          UUID,                     -- solicitud de origen (opcional)
    numero_requerimiento  VARCHAR(255),             -- consecutivo (seq_requerimiento)
    fecha_registro        TIMESTAMPTZ,
    descripcion           TEXT,
    url_adjunto           VARCHAR(255),
    fecha_aviso_sla       TIMESTAMPTZ,
    eliminado_en          TIMESTAMPTZ,
    id_usuario_eliminado  UUID,
    CONSTRAINT pk_requerimiento PRIMARY KEY (id_requerimiento),
    CONSTRAINT fk_requerimiento_usuario      FOREIGN KEY (id_usuario)           REFERENCES usuario (id_usuario),
    CONSTRAINT fk_requerimiento_estado       FOREIGN KEY (id_estado)            REFERENCES estado (id_estado),
    CONSTRAINT fk_requerimiento_especialidad FOREIGN KEY (id_especialidad)      REFERENCES especialidad (id_especialidad),
    CONSTRAINT fk_requerimiento_solicitud    FOREIGN KEY (id_solicitud)         REFERENCES solicitud (id_solicitud),
    CONSTRAINT fk_requerimiento_eliminado    FOREIGN KEY (id_usuario_eliminado) REFERENCES usuario (id_usuario)
);

-- [7-8] El administrador aprueba o rechaza el requerimiento.
CREATE TABLE aprobacion (
    id_aprobacion     UUID          NOT NULL,
    id_requerimiento  UUID          NOT NULL,
    id_usuario        UUID          NOT NULL,       -- administrador que decide
    aprobado          BOOLEAN,
    comentario        TEXT,
    fecha_aprobacion  TIMESTAMPTZ,
    url_adjunto       VARCHAR(255),
    CONSTRAINT pk_aprobacion PRIMARY KEY (id_aprobacion),
    CONSTRAINT fk_aprobacion_requerimiento FOREIGN KEY (id_requerimiento) REFERENCES requerimiento (id_requerimiento),
    CONSTRAINT fk_aprobacion_usuario       FOREIGN KEY (id_usuario)       REFERENCES usuario (id_usuario)
);

-- [5][9] Orden de trabajo, originada en una solicitud bajo contrato o en
-- un requerimiento aprobado. id_usuario NULL = OT en la cola de su
-- especialidad, pendiente de que un integrante la tome.
CREATE TABLE orden (
    id_orden              UUID          NOT NULL,
    id_usuario            UUID,                     -- responsable de ejecutarla
    id_estado             UUID          NOT NULL,
    id_especialidad       UUID          NOT NULL,
    id_solicitud          UUID,
    id_requerimiento      UUID,
    numero_orden          VARCHAR(255),             -- consecutivo (seq_orden)
    fecha_registro        TIMESTAMPTZ,
    fecha_cierre          TIMESTAMPTZ,
    url_adjunto           VARCHAR(255),
    eliminado_en          TIMESTAMPTZ,
    id_usuario_eliminado  UUID,
    CONSTRAINT pk_orden PRIMARY KEY (id_orden),
    CONSTRAINT fk_orden_usuario       FOREIGN KEY (id_usuario)           REFERENCES usuario (id_usuario),
    CONSTRAINT fk_orden_estado        FOREIGN KEY (id_estado)            REFERENCES estado (id_estado),
    CONSTRAINT fk_orden_especialidad  FOREIGN KEY (id_especialidad)      REFERENCES especialidad (id_especialidad),
    CONSTRAINT fk_orden_solicitud     FOREIGN KEY (id_solicitud)         REFERENCES solicitud (id_solicitud),
    CONSTRAINT fk_orden_requerimiento FOREIGN KEY (id_requerimiento)     REFERENCES requerimiento (id_requerimiento),
    CONSTRAINT fk_orden_eliminado     FOREIGN KEY (id_usuario_eliminado) REFERENCES usuario (id_usuario)
);

-- [10-12] Bitácora de autoasignación, toma y reasignación de la OT.
-- tipo: ENCOLADA, TOMADA, ASIGNADA, CONFIRMADA, DEVUELTA,
--       REASIGNADA_ESPECIALIDAD (enum TipoAsignacionOrden).
CREATE TABLE asignacion_orden (
    id_asignacion_orden      UUID          NOT NULL,
    id_orden                 UUID          NOT NULL,
    tipo                     VARCHAR(30)   NOT NULL,
    id_especialidad_origen   UUID,
    id_especialidad_destino  UUID          NOT NULL,
    id_usuario_origen        UUID,
    id_usuario_destino       UUID,
    id_usuario_actor         UUID          NOT NULL,
    motivo                   TEXT,
    fecha                    TIMESTAMPTZ   NOT NULL,
    CONSTRAINT pk_asignacion_orden PRIMARY KEY (id_asignacion_orden),
    CONSTRAINT fk_asignacion_orden          FOREIGN KEY (id_orden)                REFERENCES orden (id_orden),
    CONSTRAINT fk_asignacion_esp_origen     FOREIGN KEY (id_especialidad_origen)  REFERENCES especialidad (id_especialidad),
    CONSTRAINT fk_asignacion_esp_destino    FOREIGN KEY (id_especialidad_destino) REFERENCES especialidad (id_especialidad),
    CONSTRAINT fk_asignacion_usuario_origen FOREIGN KEY (id_usuario_origen)       REFERENCES usuario (id_usuario),
    CONSTRAINT fk_asignacion_usuario_dest   FOREIGN KEY (id_usuario_destino)      REFERENCES usuario (id_usuario),
    CONSTRAINT fk_asignacion_usuario_actor  FOREIGN KEY (id_usuario_actor)        REFERENCES usuario (id_usuario)
);

-- Cambios de estado de la OT (auditoría).
CREATE TABLE historial_orden (
    id_historial_orden  UUID          NOT NULL,
    id_orden            UUID          NOT NULL,
    id_usuario          UUID          NOT NULL,
    id_estado_anterior  UUID          NOT NULL,
    id_estado_nuevo     UUID          NOT NULL,
    fecha               TIMESTAMPTZ,
    comentario          TEXT,
    CONSTRAINT pk_historial_orden PRIMARY KEY (id_historial_orden),
    CONSTRAINT fk_historial_orden_orden    FOREIGN KEY (id_orden)           REFERENCES orden (id_orden),
    CONSTRAINT fk_historial_orden_usuario  FOREIGN KEY (id_usuario)         REFERENCES usuario (id_usuario),
    CONSTRAINT fk_historial_orden_anterior FOREIGN KEY (id_estado_anterior) REFERENCES estado (id_estado),
    CONSTRAINT fk_historial_orden_nuevo    FOREIGN KEY (id_estado_nuevo)    REFERENCES estado (id_estado)
);

-- Índices de apoyo (definidos en src/main/resources/db/init.sql).
CREATE INDEX idx_orden_cola ON orden (id_especialidad)
    WHERE id_usuario IS NULL AND fecha_cierre IS NULL;
CREATE INDEX idx_asignacion_orden_orden_fecha ON asignacion_orden (id_orden, fecha);
CREATE INDEX idx_asignacion_orden_tipo_fecha  ON asignacion_orden (tipo, fecha);
