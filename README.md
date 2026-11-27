# Arena & Tabletop Hub

Gestor de **torneos, reservas de salas y material** para un club de juegos de mesa / eSports.
Aplicación web Java (Servlets + JDBC) con frontend en HTML/CSS/JS y MySQL.
Proyecto de la *Entrega 1 con IA* del módulo **Acceso a Datos** (2.º DAM).

> Estado: aplicación completa, probada con tests y con orquestación Docker Compose.

## Funcionalidad

- CRUD de **salas**, **jugadores**, **material** y **torneos**.
- **Inscripciones** de jugadores en torneos con reglas de negocio:
  - no se puede superar el aforo (mínimo entre `max_participantes` del torneo y `aforo` de la sala);
  - un jugador no puede inscribirse dos veces en el mismo torneo;
  - solo se inscribe en torneos `PROGRAMADO`.
- **Reserva de material** con control de stock: no se puede reservar más de lo disponible
  (el stock lo reservan los torneos `PROGRAMADO` y `EN_CURSO`; al cancelar/finalizar se libera).
- **Reserva de salas**: dos torneos no pueden solaparse en la misma sala; el torneo debe caber en el aforo.
- **Ciclo de vida**: `PROGRAMADO → EN_CURSO → FINALIZADO` (o `CANCELADO`); iniciar exige ≥ 2 inscritos.
- Todas las operaciones compuestas son **transaccionales** (commit/rollback) y bloquean las filas
  implicadas con `SELECT … FOR UPDATE` para evitar condiciones de carrera.

## Arquitectura por capas

```
Navegador (HTML + CSS + JS, fetch/JSON)
        │  HTTP / JSON
        ▼
Controlador  (web/)      Servlets REST: parseo, códigos HTTP (200/201/204/400/404/409/500)
        ▼
Servicio     (service/)  Reglas de negocio, validación, transacciones      ← usa DTOs
        ▼
DAO          (dao/)      JDBC puro: PreparedStatement + try-with-resources + pool HikariCP
        ▼
MySQL
```

| Paquete | Responsabilidad |
|---|---|
| `config` | Lectura de variables de entorno, pool de conexiones, composición de dependencias |
| `web` | Controladores REST (sin lógica de negocio ni SQL) |
| `service` | Lógica de negocio y validación; transacciones |
| `dao` | Acceso a datos, `TransactionManager`, traducción de `SQLException` |
| `model` | Entidades (records) que reflejan las tablas |
| `dto` | Objetos que viajan por la API (las entidades nunca se exponen) |
| `exception` | `ValidationException` (400), `NotFoundException` (404), `ConflictException` (409), `DataAccessException` (500) |

## Modelo de datos

```mermaid
erDiagram
    SALAS ||--o{ TORNEOS : "acoge (1:N)"
    TORNEOS ||--o{ INSCRIPCIONES : tiene
    JUGADORES ||--o{ INSCRIPCIONES : realiza
    TORNEOS ||--o{ ASIGNACIONES_MATERIAL : reserva
    MATERIALES ||--o{ ASIGNACIONES_MATERIAL : "se asigna"

    SALAS { bigint id PK
            varchar nombre UK
            int aforo }
    JUGADORES { bigint id PK
                varchar nick UK
                varchar email UK }
    MATERIALES { bigint id PK
                 varchar nombre UK
                 int stock_total }
    TORNEOS { bigint id PK
              varchar nombre
              varchar juego
              datetime fecha
              int duracion_min
              int max_participantes
              bigint sala_id FK
              varchar estado }
    INSCRIPCIONES { bigint torneo_id PK,FK
                    bigint jugador_id PK,FK
                    timestamp fecha_inscripcion }
    ASIGNACIONES_MATERIAL { bigint torneo_id PK,FK
                            bigint material_id PK,FK
                            int cantidad }
```

- **1:N**: `salas → torneos` (`ON DELETE RESTRICT`: no se borra una sala con torneos).
- **N:M**: `jugadores ↔ torneos` (`inscripciones`) y `materiales ↔ torneos` (`asignaciones_material`, con atributo `cantidad`).
- Borrar un torneo o un jugador elimina sus inscripciones (`ON DELETE CASCADE`); un material asignado no se puede borrar (`RESTRICT`).
- Restricciones `CHECK` (aforo > 0, stock ≥ 0, estado válido…) y `UNIQUE` (nick, email, nombres).
- DDL + datos de prueba en [`db/init.sql`](db/init.sql).

## API REST

| Método | Ruta | Descripción |
|---|---|---|
| GET/POST | `/api/salas`, `/api/jugadores`, `/api/material`, `/api/torneos` | Listar / crear |
| GET/PUT/DELETE | `/api/{recurso}/{id}` | Obtener / actualizar / eliminar |
| GET | `/api/torneos/{id}/detalle` | Torneo + jugadores inscritos + material reservado |
| POST | `/api/torneos/{id}/inscripciones` `{"jugadorId":1}` | Inscribir jugador |
| DELETE | `/api/torneos/{id}/inscripciones/{jugadorId}` | Cancelar inscripción |
| PUT | `/api/torneos/{id}/material` `{"materialId":1,"cantidad":3}` | Fijar cantidad reservada (0 = quitar) |
| DELETE | `/api/torneos/{id}/material/{materialId}` | Quitar material |
| PUT | `/api/torneos/{id}/estado` `{"estado":"EN_CURSO"}` | Cambiar estado |

Errores: `{"status":409,"error":"Conflicto","mensaje":"Aforo completo: …"}`.

## Variables de entorno

La aplicación **no contiene credenciales**. Se leen de variables de entorno (ver [`.env.example`](.env.example)):

| Variable | Descripción |
|---|---|
| `DB_URL` | URL JDBC, p. ej. `jdbc:mysql://db:3306/arenahub?...` |
| `DB_USER` / `DB_PASSWORD` | Credenciales de la BD |
| `DB_POOL_SIZE` | Tamaño del pool (opcional, 10 por defecto) |
| `MYSQL_*` | Variables del contenedor MySQL (se usarán con Docker Compose) |

Si falta alguna obligatoria la aplicación falla al arrancar con un mensaje claro.

## Tests

```bash
mvn test
```

- **DAO** (JUnit 5 + H2 en memoria, mismo DDL que `init.sql`): CRUD completo, claves duplicadas, claves foráneas,
  `CHECK`, cascadas, intento de inyección SQL, rollback del `TransactionManager`.
- **Servicio** (JUnit 5 + Mockito): aforo, inscripción duplicada, stock, solapes de sala, transiciones de estado,
  validaciones y traducción de errores.
- **Integración** (servicios y DAO reales sobre H2): reglas de negocio de extremo a extremo y atomicidad.

## Ejecución local (sin Docker)

Requisitos: JDK 17+, Maven 3.9+, MySQL 8 y Tomcat 10.1.

```bash
mysql -u root -p < db/init.sql            # crea tablas y datos (crea antes la BD: CREATE DATABASE arenahub;)
mvn clean package                          # genera target/ROOT.war
export DB_URL='jdbc:mysql://localhost:3306/arenahub?useUnicode=true&characterEncoding=UTF-8'
export DB_USER=arena DB_PASSWORD=...       # exportadas en el entorno de Tomcat
cp target/ROOT.war $CATALINA_HOME/webapps/ # arrancar Tomcat y abrir http://localhost:8080/
```

## Despliegue con Docker Compose

```bash
cp .env.example .env            # (ya incluido con claves de desarrollo; cámbialas)
docker compose up -d --build    # MySQL + app + Adminer
```

| Servicio | URL | Notas |
|---|---|---|
| App | http://localhost:8080/ | Tomcat 10.1, WAR compilado en el `Dockerfile` multi-stage |
| Adminer | http://localhost:8081/ | servidor `db`, usuario/clave del `.env` |
| MySQL | `localhost:3306` | volumen persistente `dbdata`; `db/init.sql` se ejecuta al crearlo |

- La app espera a que MySQL esté `healthy` (`depends_on` + healthcheck).
- Reiniciar la BD desde cero: `docker compose down -v && docker compose up -d --build`.
- Solo la BD (app desde VS Code/Tomcat local): `docker compose up -d db adminer` y usar
  `DB_URL=jdbc:mysql://localhost:3306/arenahub?useUnicode=true&characterEncoding=UTF-8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false`.

## Estructura

```
├── db/init.sql
├── Dockerfile, docker-compose.yml, .dockerignore
├── pom.xml
├── .env.example
├── src/main/java/com/arenahub/{config,web,service,dao,model,dto,exception}
├── src/main/webapp/{index.html,css,js,WEB-INF}
├── src/test/java/com/arenahub/{dao,service,config}
├── README.md
└── AI_WORKFLOW.md
```
