-- =====================================================================
--  Arena & Tabletop Hub - Script de inicialización (DDL + DML)
--  Se ejecuta automáticamente al crear el volumen de MySQL
--  (montado en /docker-entrypoint-initdb.d/)
-- =====================================================================

-- ---------------------------------------------------------------------
--  DDL
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS salas (
    id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre  VARCHAR(100) NOT NULL UNIQUE,
    aforo   INT NOT NULL,
    CONSTRAINT ck_salas_aforo CHECK (aforo > 0)
);

CREATE TABLE IF NOT EXISTS jugadores (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    nick        VARCHAR(30)  NOT NULL UNIQUE,
    email       VARCHAR(120) NOT NULL UNIQUE,
    fecha_alta  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS materiales (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre      VARCHAR(100) NOT NULL UNIQUE,
    stock_total INT NOT NULL,
    CONSTRAINT ck_materiales_stock CHECK (stock_total >= 0)
);

-- Relación 1:N  (una sala acoge muchos torneos)
CREATE TABLE IF NOT EXISTS torneos (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre            VARCHAR(120) NOT NULL,
    juego             VARCHAR(100) NOT NULL,
    fecha             DATETIME NOT NULL,
    duracion_min      INT NOT NULL DEFAULT 120,
    max_participantes INT NOT NULL,
    sala_id           BIGINT NOT NULL,
    estado            VARCHAR(20) NOT NULL DEFAULT 'PROGRAMADO',
    CONSTRAINT fk_torneos_sala FOREIGN KEY (sala_id) REFERENCES salas (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT ck_torneos_max CHECK (max_participantes >= 2),
    CONSTRAINT ck_torneos_duracion CHECK (duracion_min BETWEEN 15 AND 1440),
    CONSTRAINT ck_torneos_estado CHECK (estado IN ('PROGRAMADO','EN_CURSO','FINALIZADO','CANCELADO'))
);

-- Relación N:M  (jugadores <-> torneos)
CREATE TABLE IF NOT EXISTS inscripciones (
    torneo_id         BIGINT NOT NULL,
    jugador_id        BIGINT NOT NULL,
    fecha_inscripcion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (torneo_id, jugador_id),
    CONSTRAINT fk_insc_torneo  FOREIGN KEY (torneo_id)  REFERENCES torneos (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_insc_jugador FOREIGN KEY (jugador_id) REFERENCES jugadores (id)
        ON DELETE CASCADE ON UPDATE CASCADE
);

-- Relación N:M con atributo  (material reservado para un torneo)
CREATE TABLE IF NOT EXISTS asignaciones_material (
    torneo_id   BIGINT NOT NULL,
    material_id BIGINT NOT NULL,
    cantidad    INT NOT NULL,
    PRIMARY KEY (torneo_id, material_id),
    CONSTRAINT fk_asig_torneo   FOREIGN KEY (torneo_id)   REFERENCES torneos (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_asig_material FOREIGN KEY (material_id) REFERENCES materiales (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT ck_asig_cantidad CHECK (cantidad > 0)
);

-- ---------------------------------------------------------------------
--  DML (datos de prueba)
-- ---------------------------------------------------------------------
