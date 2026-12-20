# app-house-backend

## Descripción

Backend de app-house para HIST-001 (esqueleto) y HIST-009 (modelo de datos de acceso). Expone
`GET /api/v1/ping`, centraliza el manejo de errores, publica su contrato OpenAPI y persiste en
PostgreSQL con Flyway el modelo de usuarios, grupos jerárquicos, módulos y roles por módulo, además
del administrador inicial. Proyecto Maven con Java 21 y Spring Boot 4.2.x, organizado en arquitectura
hexagonal por dominios.

## Arquitectura

```text
src/main/java/com/apphouse/
├── Application.java                        bootstrap Spring Boot
├── ping/
│   ├── domain/                             modelo y puertos (Java puro)
│   │   ├── model/PingStatus.java
│   │   └── port/in/PingUseCase.java
│   ├── application/service/PingService.java caso de uso (Java puro)
│   ├── api/
│   │   ├── PingController.java             adaptador de entrada REST
│   │   ├── dto/PingResponse.java
│   │   └── mapper/PingResponseMapper.java
│   └── infrastructure/config/PingConfiguration.java  wiring de beans
├── groups/
│   ├── domain/
│   │   ├── model/                          Group, GroupNotFoundException,
│   │   │                                   InvalidGroupHierarchyException
│   │   └── port/
│   │       ├── in/GroupHierarchyUseCase.java
│   │       └── out/GroupRepository.java    puerto de persistencia
│   ├── application/service/GroupHierarchyService.java  moveGroup / findSubtree
│   └── infrastructure/
│       ├── config/GroupConfiguration.java
│       └── persistence/                    entidad JPA, mapper, adaptador y Spring Data
│                                           (consulta recursiva WITH RECURSIVE)
├── modules/
│   ├── domain/model/Module.java
│   ├── domain/port/out/ModuleRepository.java
│   └── infrastructure/                     configuración y adaptador JPA
├── users/
│   ├── domain/
│   │   ├── model/                          User, UserStatus, ModuleRole, UserModuleRole,
│   │   │                                   InitialAdminException, InvalidEmailException
│   │   └── port/
│   │       ├── in/InitialAdminUseCase.java
│   │       └── out/                        UserRepository, UserModuleRoleRepository
│   ├── application/service/InitialAdminService.java
│   └── infrastructure/
│       ├── bootstrap/                      InitialAdminRunner y su configuración
│       ├── config/UserConfiguration.java
│       └── persistence/                    entidades JPA, mappers y adaptadores
└── shared/api/
    ├── docs/OpenApiConfiguration.java      metadatos OpenAPI (título y versión)
    └── error/
        ├── ErrorResponse.java
        ├── ErrorDetail.java
        ├── GlobalExceptionHandler.java     @RestControllerAdvice
        └── ApiErrorController.java         /error fuera del advice
```

`domain` y `application` son Java puro (sin Spring ni JPA) y los puertos de persistencia viven en
`domain/port/out`; las implementaciones JPA y los mappers viven en `infrastructure/persistence`.
Los límites hexagonales se verifican con ArchUnit (`HexagonalArchitectureTest`).

## Requisitos

- JDK 21
- Maven 3.9.16 se descarga y utiliza mediante Maven Wrapper (`./mvnw` / `.\mvnw.cmd`); no depende
  de la instalación local de Maven
- PostgreSQL accesible para arrancar la aplicación (el esquema lo gestiona Flyway)
- Docker para las pruebas de integración con Testcontainers (en este entorno, daemon aislado
  `dind`: `DOCKER_HOST=tcp://dind:2375`)

En Linux/macOS se ejecuta `./mvnw`; en Windows PowerShell, `.\mvnw.cmd`, con los mismos argumentos.

## Configuración y variables de entorno

| Variable / propiedad | Valor | Notas |
|---|---|---|
| `APP_DB_URL` → `spring.datasource.url` | sin valor por defecto | obligatoria; p. ej. `jdbc:postgresql://postgres:5432/appdb` |
| `APP_DB_USERNAME` → `spring.datasource.username` | sin valor por defecto | obligatoria; solo por entorno |
| `APP_DB_PASSWORD` → `spring.datasource.password` | sin valor por defecto | obligatoria; solo por entorno |
| `APP_INITIAL_ADMIN_EMAIL` → `app.initial-admin-email` | vacío por defecto | obligatoria solo si no existe ya un administrador (ver más abajo) |
| `SERVER_PORT` → `server.port` | `8080` | puerto HTTP |
| `spring.application.name` | `app-house-backend` | |
| `spring.jpa.hibernate.ddl-auto` | `validate` | nunca `update`; el esquema lo crea Flyway |
| `spring.jpa.open-in-view` | `false` | |
| `spring.flyway.enabled` | `true` | `locations=classpath:db/migration` |
| `management.endpoints.web.exposure.include` | `health,info` | |
| `management.endpoint.health.probes.enabled` | `true` | grupos `liveness` y `readiness` |
| `springdoc.api-docs.path` | `/v3/api-docs` | |
| `springdoc.api-docs.enabled` / `springdoc.swagger-ui.enabled` | `false` (perfil por defecto) / `true` (perfil `local`) | |

Las credenciales de la base de datos y el email del administrador inicial se leen **solo** de
variables de entorno: no hay secretos en el código ni en la configuración versionada. `.env` está
ignorado por Git; `.env.example` documenta los nombres de las variables sin valores reales.
`docker-compose.yml` exige `APP_DB_USERNAME` y `APP_DB_PASSWORD` (falla si faltan) y construye
`APP_DB_URL` contra el servicio `postgres`.

## Persistencia y migraciones Flyway

El proyecto declara `spring-boot-starter-flyway` (autoconfiguración de Flyway en Spring Boot 4) y
`flyway-database-postgresql`. Al arrancar, Flyway aplica las migraciones versionadas de
`src/main/resources/db/migration` antes de que Hibernate valide el esquema (`ddl-auto: validate`):

- `V1__create_access_model.sql`: crea tablas, claves, restricciones e índices.
- `V2__seed_access_reference_data.sql`: datos semilla idempotentes (`ON CONFLICT DO NOTHING`).

Tablas:

| Tabla | Claves y restricciones |
|---|---|
| `app_group` | `id`; `name` y `description`; `parent_id` FK a `app_group` (nulo solo en el grupo raíz); `created_at`. Nombre único entre hermanos (índices únicos parciales por `parent_id`) y un único grupo raíz; índice en `parent_id`. |
| `app_module` | `id`; `code` único y estable; `name`; `description`; `active`. |
| `app_user` | `id`; `email` único con índice único sobre `lower(email)`; `first_name`; `last_name`; `status` con CHECK `PENDING | APPROVED | REJECTED | DISABLED`; `group_id` FK a `app_group` (un usuario pertenece como máximo a un grupo; nulo hasta la aprobación); `created_at`; `approved_at`; `last_access_at`; índice en `group_id`. |
| `user_module_role` | PK `(user_id, module_id)`; FKs a `app_user` y `app_module`; `role` con CHECK `NO_ACCESS | READER | ADMIN`; índice en `module_id`. La ausencia de fila equivale a `NO_ACCESS`. |

Semilla (`V2`): grupo raíz `Root` y módulos del sistema `users`, `groups`, `modules` y
`access-logs`.

La consulta del subárbol de grupos es una CTE recursiva PostgreSQL (`WITH RECURSIVE`) que devuelve
el propio grupo y todos sus descendientes; la comprobación de ciclos se hace en el dominio
(`Group.changeParent`) y la orquesta `GroupHierarchyService` (caso de uso `GroupHierarchyUseCase`).

## Administrador inicial

`InitialAdminRunner` (`ApplicationRunner`) ejecuta `InitialAdminUseCase` dentro de una única
transacción (`TransactionTemplate`) al arrancar:

- Si ya existe una fila de rol `ADMIN` sobre el módulo `users`, no hace nada (idempotente, no
  duplica ni modifica datos). La comprobación es por rol, aunque el usuario esté deshabilitado
  (RSK-004 de DESIGN-009).
- En caso contrario exige `APP_INITIAL_ADMIN_EMAIL` no vacía y con formato válido; si falta o es
  inválida, el arranque falla con un mensaje claro que cita la variable.
- Falla si ya existe un usuario con ese email sin ser administrador, o si faltan el grupo raíz o los
  módulos semilla.
- Crea un usuario `APPROVED` con el email normalizado (trim + minúsculas), en el grupo raíz, con
  fecha de alta y de aprobación, y le asigna rol `ADMIN` sobre todos los módulos presentes en el
  arranque (con la semilla, los cuatro módulos del sistema).

## Arranque local

Con PostgreSQL disponible y las variables `APP_DB_URL`, `APP_DB_USERNAME`, `APP_DB_PASSWORD` (y
`APP_INITIAL_ADMIN_EMAIL` si la base está vacía) exportadas en el entorno:

```bash
# Perfil local: habilita /v3/api-docs y Swagger UI
./mvnw spring-boot:run -Dspring-boot.run.profiles=local

# Perfil por defecto (sin Swagger UI ni /v3/api-docs)
./mvnw spring-boot:run
```

La aplicación escucha en `${SERVER_PORT:8080}`. Sin las variables de base de datos el arranque
falla (no hay credenciales por defecto).

## Ejecución

```bash
# Compilar, ejecutar pruebas y verificar cobertura (JaCoCo)
./mvnw verify

# Empaquetar
./mvnw clean package

# Ejecutar el jar (con las variables de entorno de BBDD ya definidas)
java -jar target/app-house-backend-0.1.0-SNAPSHOT.jar
```

## Testing

```bash
./mvnw verify
```

En Windows PowerShell: `.\mvnw.cmd verify`.

| Prueba | Tipo |
|---|---|
| Dominio, servicios de aplicación, mappers, adaptadores unitarios, configuración y runner (`groups`, `modules`, `users`, `ping`, `shared`) | Unitarias (JUnit 5 + Mockito) |
| `PingControllerTest` | `@WebMvcTest` |
| `GlobalExceptionHandlerTest`, `ApiErrorControllerTest` (500, 404, 405, 400 y 415) | MockMvc standalone (manejo de errores) |
| `GroupPersistenceIntegrationTest`, `UserPersistenceIntegrationTest`, `InitialAdminIntegrationTest`, `PingApiIntegrationTest`, `ApiDocsDisabledByDefaultTest` | `@SpringBootTest` + PostgreSQL efímero (Testcontainers) y/o MockMvc |
| `HexagonalArchitectureTest` | ArchUnit (límites hexagonal y dominio sin Spring/JPA) |

Las pruebas de integración usan un PostgreSQL efímero de Testcontainers compartido por la suite
(`PostgresTestSupport`), con la imagen fijada por etiqueta y digest
(`postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`,
sobrescribible con `APP_TEST_POSTGRES_IMAGE`). Requieren un daemon Docker accesible: en este entorno
`DOCKER_HOST=tcp://dind:2375`; si Testcontainers no alcanza el puerto publicado del contenedor,
puede probarse `TESTCONTAINERS_HOST_OVERRIDE=dind`. Las pruebas cubren alta, consulta normalizada
por email, restricciones (email duplicado ignorando mayúsculas, FK de grupo, PK compuesta y FKs de
roles, unicidad de hermanos), árbol de grupos recursivo de tres niveles y arranque del
administrador (creación, idempotencia, errores y conflicto).

JaCoCo genera CSV, HTML y XML en `target/site/jacoco/jacoco.*` y comprueba una cobertura de línea
global `>= 0.80` en `verify`. La única exclusión del check es `com.apphouse.Application` (bootstrap
sin lógica). Además, el código nuevo/modificado de HIST-009 se mide por separado y debe mantener
una cobertura `>= 80 %` (gate 3 del framework).

## APIs

| Método y ruta | Respuesta |
|---|---|
| `GET /api/v1/ping` | `200` con `{"status":"ok"}` |
| `GET /actuator/health` | Health check (`UP`), con grupos `liveness` y `readiness` |
| `GET /v3/api-docs` | Contrato OpenAPI (`app-house API`, versión `v1`); solo perfil `local` |
| `/error` (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`) | Error centralizado (`ErrorResponse`), sin Whitelabel ni traza. Los siete verbos se declaran explícitamente en `ApiErrorController` |

HIST-009 no añade endpoints ni cambia el contrato OpenAPI: el contrato se define en el código con
anotaciones y springdoc. Para consultarlo, arranca en perfil `local`:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
curl -s http://localhost:8080/v3/api-docs | python3 -m json.tool
```

El contrato incluye también `/error`, expuesto por `ApiErrorController` con los siete verbos que el
despacho de error atiende, declarados explícitamente (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`,
`DELETE` y `OPTIONS`; sin `TRACE`). Sus respuestas aparecen con código `200` por generación
automática de springdoc; el comportamiento real (400/404/405/415/500) está cubierto por las
pruebas de manejo de errores.

## Despliegue

El artefacto es un jar ejecutable y el repositorio incluye `backend/Dockerfile` y
`docker-compose.yml`:

- `Dockerfile` multi-stage: compila con Maven + JDK 21 y ejecuta en una imagen JRE Alpine con
  usuario no root `10001:10001`; solo copia el jar a `/app/app.jar`.
- `docker-compose.yml` levanta `backend` y `postgres`:
  - `postgres` usa la imagen `postgres:17.6-alpine` fijada por digest, con healthcheck
    (`pg_isready`) y volumen `postgres-data`.
  - `backend` depende de `postgres` en estado `healthy`, publica
    `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080`, se ejecuta con `read_only: true`,
    `tmpfs` en `/tmp`, `cap_drop: ALL`, `no-new-privileges` y healthcheck sobre
    `/actuator/health/readiness`.
  - Requiere `APP_DB_USERNAME` y `APP_DB_PASSWORD` por entorno (falla si faltan) y toma el email del
    administrador inicial de `APP_INITIAL_ADMIN_EMAIL`. `APP_DB_NAME` (por defecto `appdb`) se usa
    para construir `APP_DB_URL` hacia el servicio `postgres`.
- `backend/.dockerignore` excluye `.env`, `*.env`, `target/` y ficheros de IDE, de modo que ningún
  secreto entra en el contexto de build.

Copia `.env.example` a `.env` (no versionado) y rellena las credenciales en tu entorno antes de
levantar el stack. En este entorno el daemon Docker es `dind` (`DOCKER_HOST=tcp://dind:2375`).

## Observabilidad

- `GET /actuator/health` con grupos `liveness` y `readiness`.
- `GET /actuator/info` expuesto; el resto de endpoints de Actuator no se publica.
- Logs con SLF4J; no se registran cuerpos de petición ni datos sensibles.

## Contactos

Equipo de desarrollo de app-house. Trazabilidad del cambio en `docs/backlog/HIST-009.md` y
`docs/design/DESIGN-009.md`. Los artefactos de Loops anteriores que no están en este repositorio no
se enlazan desde aquí.

## Historial

| Fecha | Cambio |
|---|---|
| 2026-12-20 | Development Backend (HIST-009): `spring-boot-starter-flyway` para autoconfigurar Flyway en Spring Boot 4; modelo de datos de acceso (`app_group`, `app_module`, `app_user`, `user_module_role`) con migraciones V1/V2 y semilla; dominios `groups`, `modules` y `users` con puertos en dominio y adaptadores JPA; administrador inicial idempotente por `APP_INITIAL_ADMIN_EMAIL`; pruebas unitarias, de integración con PostgreSQL efímero (Testcontainers) y ArchUnit; README actualizado |
| 2026-12-17 | Development Backend (HIST-007): Maven Wrapper 3.3.2 `only-script` con Maven 3.9.16 (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`); comandos con `./mvnw` y `.\mvnw.cmd` en Windows |
| 2026-12-15 | Documentation (HIST-003): `/error` con los siete verbos explícitos y pruebas de 400/415 |
| 2026-12-10 | Documentation: contrato OpenAPI publicado y README sincronizado con la implementación |
| 2026-12-09 | Iteración 3: Spring Boot 4.2.x, `/error` centralizado y `/v3/api-docs` solo en `local` |
| 2026-12-08 | Iteración 2: handlers de error específicos y metadatos OpenAPI |
| 2026-12-07 | Iteración 1: esqueleto inicial del backend |
