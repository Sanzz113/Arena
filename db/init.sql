-- =====================================================================
--  Arena & Tabletop Hub - Script de inicialización (DDL + DML)
--  Se ejecuta automáticamente al crear el volumen de MySQL
--  (montado en /docker-entrypoint-initdb.d/)
-- =====================================================================
SET NAMES utf8mb4;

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
INSERT INTO salas (id, nombre, aforo) VALUES
    (1, 'Sala Tablero', 12),
    (2, 'Arena eSports', 20),
    (3, 'Sala Zen', 8);

INSERT INTO jugadores (id, nick, email) VALUES
    (1, 'ZeroCool',  'zerocool@arenahub.test'),
    (2, 'MagoLuna',  'magoluna@arenahub.test'),
    (3, 'DiceQueen', 'dicequeen@arenahub.test'),
    (4, 'PixelWolf', 'pixelwolf@arenahub.test'),
    (5, 'RookMaster','rookmaster@arenahub.test'),
    (6, 'ElfoVeloz', 'elfoveloz@arenahub.test'),
    (7, 'TurboMia',  'turbomia@arenahub.test'),
    (8, 'NovaKid',   'novakid@arenahub.test');

INSERT INTO materiales (id, nombre, stock_total) VALUES
    (1, 'Mando de consola', 12),
    (2, 'Monitor 27"', 8),
    (3, 'Juego Catan', 3),
    (4, 'Mazo Magic Draft', 6),
    (5, 'Tablero de ajedrez', 10),
    (6, 'Reloj de ajedrez', 10);

INSERT INTO torneos (id, nombre, juego, fecha, duracion_min, max_participantes, sala_id, estado) VALUES
    (1, 'Liga de Catan Invierno',      'Catan',                 '2026-12-05 17:00:00', 180, 6,  1, 'PROGRAMADO'),
    (2, 'Copa Smash Arena',            'Super Smash Bros',      '2026-12-12 16:00:00', 240, 16, 2, 'PROGRAMADO'),
    (3, 'Noche de Magic Draft',        'Magic: The Gathering',  '2026-12-19 19:00:00', 240, 8,  1, 'PROGRAMADO'),
    (4, 'Torneo de Ajedrez Relámpago', 'Ajedrez',               '2026-11-20 10:00:00', 120, 8,  3, 'FINALIZADO');

INSERT INTO inscripciones (torneo_id, jugador_id) VALUES
    (1, 1), (1, 2), (1, 3), (1, 4),
    (2, 1), (2, 5), (2, 6), (2, 7), (2, 8),
    (3, 2), (3, 3),
    (4, 5), (4, 6), (4, 7), (4, 8);

INSERT INTO asignaciones_material (torneo_id, material_id, cantidad) VALUES
    (1, 3, 2),
    (2, 1, 8),
    (2, 2, 4),
    (3, 4, 4),
    (4, 5, 4),
    (4, 6, 4);
