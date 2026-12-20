# DESIGN-009

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Completar y corregir en `backend/` el modelo de datos de acceso de HIST-009: PostgreSQL con Flyway (hoy mal cableado en Boot 4), dominios `users`, `groups` y `modules` con puertos en dominio y adaptadores JPA, semilla, administrador inicial idempotente y pruebas con PostgreSQL efímero; además, poner el README al día. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta se ejecuta hasta G2 sin más paradas. |
| **Qué cambia** | `backend/pom.xml` (starter de Flyway), `backend/README.md`; se verifica y corrige lo ya presente en migraciones V1/V2, `application.yml`, dominios y persistencia `groups`/`modules`/`users`, bootstrap del administrador y pruebas. `docker-compose.yml` y `.env.example` ya cubren la Historia y se verifican sin ampliar alcance. Sin endpoints nuevos. |
| **Riesgos que aceptas** | RSK-001: Testcontainers/Docker en `dind` puede requerir `TESTCONTAINERS_HOST_OVERRIDE=dind` (Media). RSK-002: la imagen Postgres fijada por digest debe estar disponible o descargable en `dind` (Media). RSK-003: el README cita artefactos de Loops anteriores ausentes en este repositorio (Baja). RSK-004: interpretación de idempotencia por rol `ADMIN` en `users` aunque el usuario esté deshabilitado (Baja). |
| **Te señalo** | Sin ADR: no hay decisión arquitectónica nueva (se respeta la arquitectura hexagonal existente y las herramientas que fija el backlog). Versiones ya presentes en el repo; consulta de control OSV con avisos y consultas OSV sin avisos para Boot 4.2.1, springdoc 3.3.0, ArchUnit 1.5.1, JaCoCo 0.8.16 y módulos Flyway/Testcontainers; Context7 confirma `spring-boot-starter-flyway` en Boot 4 y el módulo `testcontainers-postgresql` 2.x. No se fijan versiones ni imágenes nuevas. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | **Aprobado** · Responsable: la persona que responde a G1 (rol: persona responsable de la aprobación) · 2026-12-20 |

## Metadatos

Origen: `docs/backlog/HIST-009.md` · Loop: Feature (`/feature HIST-009`) · Modo: Completo · Rama: `feature/HIST-009-access-data-model` · PR: se abrirá tras el primer commit de `dev` · ADR: ninguno · Fecha: 2026-12-20

## Alcance

Incluido: configuración de la conexión a PostgreSQL, migraciones Flyway, entidades y puertos de persistencia en la arquitectura hexagonal (dominios `users`, `groups` y `modules`), datos semilla (grupo raíz y módulos del sistema), creación del administrador inicial, pruebas de persistencia, y documentación (`README` del backend) para dejar el comportamiento al día. Se completa y corrige lo que ya existe en el repositorio, sin ampliar los criterios de aceptación.

Excluido: autenticación, endpoints de negocio, tablas de log y auditoría (HIST-008), Redis, frontend. No se recrean artefactos (DESIGN/ADR/REPORT) de Loops anteriores que no están en este repositorio.

## Situación actual · Brechas detectadas

Base: el repo está en un único commit de código (`a44418a Init version`) y ya contiene una implementación parcial de HIST-009 (pom, `application.yml`, migraciones V1/V2, dominios, puertos, adaptadores, bootstrap, pruebas, `docker-compose.yml`, `.env.example`). No hay documentación previa en `docs/design`, `docs/adr` ni `docs/reports`; este DESIGN se crea desde plantilla (sin adenda). La rama del Loop se creó antes de escribir.

Análisis de solo lectura sobre el estado actual:

1. **Flyway no arranca en Spring Boot 4 (defecto bloqueante).** `backend/pom.xml` declara `org.flywaydb:flyway-core` y `org.flywaydb:flyway-database-postgresql`, pero en Boot 4 la autoconfiguración vive en el módulo `spring-boot-flyway`, que aporta el starter `spring-boot-starter-flyway`. Sin él, `FlywayAutoConfiguration` no se carga: V1/V2 no se ejecutan y, con `spring.jpa.hibernate.ddl-auto: validate`, el arranque falla por tablas inexistentes. Fuente: documentación de Spring Boot 4 (Context7).
2. **README desactualizado (gate 11).** `backend/README.md` no documenta `APP_DB_URL`, `APP_DB_USERNAME`, `APP_DB_PASSWORD`, `APP_INITIAL_ADMIN_EMAIL`, migraciones, bootstrap del administrador, migración a PostgreSQL ni Testcontainers; mantiene una sección de despliegue que afirma que no hay Docker (existen `Dockerfile` y `docker-compose.yml`); cita `docs/api/openapi.json`, que no existe; y su historial no recoge HIST-009.
3. **Cobertura.** El check de JaCoCo del pom es global (BUNDLE 0.80) y genera CSV/HTML/XML en `verify`. La Historia pide ≥ 80 % del código nuevo; `verify` debe medir además la cobertura del código nuevo/modificado y no dar por válido solo el global.
4. **Dependencias e imágenes.** Spring Boot 4.2.1 (coincide con `spring.md`), springdoc 3.3.0, ArchUnit 1.5.1, JaCoCo 0.8.16; Testcontainers 2.x con `testcontainers-junit-jupiter` y `testcontainers-postgresql` y paquete `org.testcontainers.postgresql.PostgreSQLContainer` (correcto para Testcontainers 2); driver PostgreSQL, Flyway y stacking gestionados por el BOM. Imagen de pruebas y de compose fijada por etiqueta + digest (`postgres:17.6-alpine@sha256:…`).
5. **Observaciones de configuración (no son defectos).** El correo del administrador tiene default vacío y el arranque falla en el runner si no hay administrador (CA5); las credenciales de BBDD no tienen valores por defecto, de modo que el arranque falla si faltan (CA10). Los correos se normalizan en dominio (trim + minúsculas) y la unicidad en BBDD es sobre `lower(email)`; los puertos de persistencia consultan con el email ya normalizado.

## Solución (Completo)

1. **Plataforma y persistencia.** Spring Boot 4.2.1 (Java 21). Añadir `org.springframework.boot:spring-boot-starter-flyway` y conservar `org.flywaydb:flyway-database-postgresql` (y `flyway-core` si no lo aporta el starter), de modo que Flyway ejecute `V1__create_access_model.sql` y `V2__seed_access_reference_data.sql` antes de validar el esquema JPA (`ddl-auto: validate`). Datasource por variables de entorno: `APP_DB_URL`, `APP_DB_USERNAME`, `APP_DB_PASSWORD`.
2. **Modelo de datos.** `app_group` (id, name, description, parent_id FK a `app_group`, created_at; nombre único por padre con índices únicos parciales para hijos y para el grupo raíz único, índice en `parent_id`), `app_module` (id, code único, name, description, active), `app_user` (id, email con índice único sobre `lower(email)`, first_name, last_name, status con CHECK `PENDING|APPROVED|REJECTED|DISABLED`, group_id FK, created_at, approved_at, last_access_at, índice en `group_id`), `user_module_role` (PK `(user_id, module_id)`, FKs, CHECK de rol `NO_ACCESS|READER|ADMIN`, índice en `module_id`; ausencia de fila = `NO_ACCESS`). Semilla: grupo raíz y módulos `users`, `groups`, `modules`, `access-logs`.
3. **Dominios y puertos (hexagonal).** `groups`: modelo `Group` con validación de nombre, fecha y prohibición de crear raíz nueva; `GroupRepository` con `findById`, `findRoot`, `findSubtreeIncludingSelf`, `existsByParentIdAndName`, `save`; caso de uso `GroupHierarchyUseCase`/`GroupHierarchyService` (`moveGroup`, `findSubtree`). `modules`: `Module`, `ModuleRepository`. `users`: `User` (normalización y validación de email, nombres obligatorios, estado obligatorio), `UserStatus`, `ModuleRole`, `UserModuleRole`, `UserRepository`, `UserModuleRoleRepository`, caso de uso `InitialAdminUseCase`/`InitialAdminService`. Implementaciones JPA y mappers en `infrastructure`; dominio y aplicación en Java puro sin Spring/JPA. ArchUnit comprueba los límites (CA7).
4. **Jerarquía de grupos (CA3, CA4).** La comprobación de ciclo es de dominio (`Group.changeParent` rechaza padre nulo, el propio grupo y cualquier descendiente) y la orquesta el servicio con el subárbol obtenido por el puerto. La consulta del subárbol es una CTE recursiva PostgreSQL (`WITH RECURSIVE`) que incluye el propio grupo; probada con un árbol de tres niveles o más.
5. **Administrador inicial (CA5, CA6).** `InitialAdminRunner` (`ApplicationRunner`) ejecuta el caso de uso dentro de una transacción (`TransactionTemplate`) para que usuario y roles se creen o reviertan juntos. Si existe una fila de rol `ADMIN` sobre el módulo `users`, no hace nada (idempotente, sin modificar datos). En caso contrario: exige `APP_INITIAL_ADMIN_EMAIL` no vacía y con formato válido (si no, falla el arranque con mensaje claro), falla si ya existe un usuario con ese email sin ser admin, y falla si faltan el grupo raíz o módulos; crea un usuario `APPROVED` con el email normalizado en el grupo raíz, fechas de alta y aprobación, y le asigna rol `ADMIN` sobre todos los módulos presentes en el arranque (con la semilla: los cuatro módulos del sistema).
6. **Configuración y seguridad (CA10).** Credenciales y email del administrador solo por variables de entorno; sin secretos en código, configuración, compose ni imagen. `docker-compose.yml` exige `APP_DB_USERNAME`/`APP_DB_PASSWORD`, construye `APP_DB_URL` contra el servicio `postgres` con healthcheck, y `backend/.dockerignore` excluye `.env`. `.env` está ignorado por Git.
7. **Pruebas (CA1, CA8, CA9).** Unitarias (dominio, servicios, mappers, adaptadores, configuración, runner) y de integración `@SpringBootTest` sobre un PostgreSQL efímero de Testcontainers compartido por la suite y fijado por digest. Cubren alta y consulta normalizada por email, restricciones (email duplicado ignorando mayúsculas, FK de grupo, PK compuesta y FKs de roles, unicidad de hermanos), árbol de grupos recursivo, semilla y arranque del administrador (creación, idempotencia, errores y conflicto). JaCoCo genera CSV/HTML/XML y comprueba el umbral global; `verify` mide aparte la cobertura del código nuevo/modificado (≥ 80 %, gate 3).
8. **Documentación (gate 11).** Actualizar `backend/README.md` con configuración y variables de entorno, migraciones/semilla, comportamiento del administrador inicial, pruebas (Docker/Testcontainers y `dind`), arquitectura de los nuevos dominios, sección de despliegue acorde a `Dockerfile`/`docker-compose.yml` y entrada en el historial; corregir la referencia inexistente a `docs/api/openapi.json`. No hay cambios de API (OpenAPI sin cambios de contrato).
9. **Etapas y orden.** Orden estándar: `dev` → `devops` (aplica: Feature y hay configuración, despliegue, dependencias y variables de entorno) → `verify` → `review` → G2. Sin desviaciones ni ADR.

## Adenda 2026-12-20 · Reverificación del análisis (reanudación)

Revisión de solo lectura del estado actual antes de confirmar G1; no cambia alcance, solución, riesgos ni decisiones (sin ADR):

- `backend/pom.xml` sigue sin `spring-boot-starter-flyway` (declara `flyway-core` y `flyway-database-postgresql`). Context7 (Spring Boot 4) confirma que `FlywayAutoConfiguration` está en el módulo `spring-boot-flyway` y que el starter `spring-boot-starter-flyway` + `org.flywaydb:flyway-database-postgresql` es lo que ejecuta las migraciones en PostgreSQL.
- Se confirman las brechas 1–4: migraciones V1/V2, dominios, puertos, adaptadores JPA, bootstrap del administrador y pruebas ya existen; `application.yml` usa datasource por variables de entorno con `ddl-auto: validate`; `backend/README.md` está desactualizado (incluida la referencia a `docs/api/openapi.json`, inexistente); `docker-compose.yml`, `.env.example`, `backend/Dockerfile` y `backend/.dockerignore` están presentes.
- La rama `feature/HIST-009-access-data-model` existe y contiene el commit `9d30fe8` con este DESIGN; no hay `docs/adr/` ni `docs/reports/` con artefactos previos.
- No se fijan ni cambian versiones de dependencias ni imágenes, por lo que no aplica nueva consulta OSV.

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `backend/pom.xml` | Añadir `spring-boot-starter-flyway` (autoconfiguración Flyway en Boot 4); mantener Flyway PostgreSQL y Testcontainers; sin cambiar versiones salvo que el BOM lo exija. |
| `backend/src/main/resources/application.yml` | Sin cambios funcionales: datasource por entorno, `ddl-auto: validate`, Flyway habilitado, `app.initial-admin-email`. |
| `backend/src/main/resources/db/migration/V1…`, `V2…` | Se verifican (se corrigen solo si `verify` demuestra fallo). |
| `backend/src/main/java/com/apphouse/{groups,modules,users}/…` | Dominios, puertos, servicios y adaptadores; se corrigen fallos detectados en `mvn verify` sin ampliar alcance. |
| `backend/src/test/java/…` | Suite unitaria, integración Testcontainers y ArchUnit; refuerzo solo si `verify` encuentra un criterio sin evidencia. |
| `backend/README.md` | Puesta al día (entorno, migraciones, administrador inicial, pruebas, arquitectura, despliegue, historial, OpenAPI). |
| `docker-compose.yml`, `.env.example`, `backend/Dockerfile`, `.dockerignore` | Ya cubren la Historia; `devops` verifica (no se cambian imágenes ni digests). |
| APIs REST / OpenAPI | Sin cambios (no hay endpoints nuevos). |

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo.
- API pública: No (sin endpoints nuevos).
- Modelo de datos: Sí (tablas, restricciones e índices nuevos).
- Seguridad: No en cuanto a nuevo mecanismo (solo credenciales por variables de entorno, exigido por CA10).
- Más de un módulo: Sí (`users`, `groups`, `modules`).
- Merece ADR: No (decisiones ya fijadas por el backlog y la arquitectura existente).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-001 | Testcontainers no alcanza el puerto publicado del contenedor desde el contenedor de trabajo en `dind`. | Media | `dev`/`verify` ejecutan con `DOCKER_HOST=tcp://dind:2375` y, si es necesario, `TESTCONTAINERS_HOST_OVERRIDE=dind`; si no, se registra hallazgo y no se da el gate por cumplido. |
| RSK-002 | La imagen `postgres:17.6-alpine@sha256:…` no está disponible o no se puede descargar en `dind`. | Media | `devops`/`verify` comprueban disponibilidad en `dind`; no se cambia el digest sin justificación; si falta, se reporta como bloqueo. |
| RSK-003 | `README` cita artefactos de Loops anteriores ausentes (`DESIGN-00x`, `ADR-00x`, `docs/api/openapi.json`) y confunde la verificación documental. | Baja | `dev` corrige las referencias en el README dentro de este Loop; no se recrean artefactos ajenos. |
| RSK-004 | La idempotencia del administrador se basa en que exista rol `ADMIN` sobre `users`, aunque el usuario esté deshabilitado; no crea otro administrador. | Baja | Interpretación documentada en DESIGN y README; coherente con CA5/CA6. |

## Plan y etapas

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Corregir Flyway en `pom.xml` (starter de Boot 4) y confirmar que V1/V2 se aplican al arrancar. | Backend |
| 2 | Ejecutar `./mvnw verify` con Docker/Testcontainers y corregir cualquier fallo de compilación, pruebas, esquema o restricciones dentro del alcance. | Backend |
| 3 | Confirmar evidencia de todos los CA (1-10), incluida cobertura ≥ 80 % del código nuevo y CSV de JaCoCo; añadir solo las pruebas que falten para no dejar CA sin evidencia. | Backend |
| 4 | Actualizar `backend/README.md` (entorno, migraciones, administrador inicial, pruebas, arquitectura, despliegue, OpenAPI, historial). | Documentación |
| 5 | `devops`: verificar `Dockerfile`, `docker-compose.yml`, `.env.example` y `.dockerignore` en `dind` (Imagen: versiones/digests, build reproducible, tamaño; arranque: healthy en readiness con Postgres, bootstrap del administrador, idempotencia tras reinicio, usuario no root 10001, `read_only`, sin secretos; CI sin secretos). | Backend / operación |
| 6 | `verify`: gates 1-11 con evidencia ejecutada; cobertura de código nuevo y global; duplicación; seguridad; documentación; escribir secciones del REPORT. | Backend |
| 7 | `review`: revisión de trazabilidad y ficha de G2. | Backend |

Etapas: `dev` ✔ · `devops`: Sí (Feature, cambios de dependencias/config/despliegue/variables de entorno) · `verify` ✔ · `review` ✔.

Qué debe medir `devops` (daemon `dind`): versiones y digests de las imágenes usadas (backend y `postgres:17.6-alpine@sha256:…`), build reproducible de la imagen backend y tamaño resultante, arranque `healthy` según `healthcheck` de readiness, creación del administrador inicial con `APP_INITIAL_ADMIN_EMAIL`, idempotencia tras reinicio (sin duplicar ni modificar datos), ejecución como usuario no root (10001), sistema de ficheros de solo lectura, ausencia de secretos en imagen/historial/configuración, y que las variables de BBDD/admin son obligatorias por entorno.
