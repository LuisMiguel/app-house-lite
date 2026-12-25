# DESIGN-016

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Registrar intentos de acceso (login/logout/denegaciones/fallos) y acciones administrativas en dos tablas nuevas, con un puerto de auditoría reutilizable, consulta paginada filtrada por el alcance del módulo `access-logs`, retención programada y escritura tolerante a fallos. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Nuevo módulo `audit` (dominio/aplicación/infraestructura/API); migración Flyway `V4` con `access_log` y `audit_log`; endpoints `GET /api/v1/access-logs` y `GET /api/v1/audit-logs`; instrumentación de `auth` (evento de acceso con IP/UA, `LOGIN_FAILED`, `LOGOUT`, actualización de `last_access_at`) y de los servicios de usuarios, grupos y módulos; propiedad de retención. Sin dependencias nuevas. |
| **Riesgos que aceptas** | RSK-117 (`PROFILE_INCOMPLETE` → `LOGIN_FAILED`, sin tipo propio en el modelo del backlog) · RSK-118 (visibilidad de `access_log` ligada al grupo actual del usuario) · RSK-119 (`email` nulo en `LOGIN_FAILED` sin identidad del proveedor) · RSK-120 (fallo de escritura del log se silencia con traza) · RSK-121 (retención duplicada en varias instancias) · RSK-122 (mapeo JSONB + `ddl-auto=validate`) · RSK-123 (IP de proxy con `getRemoteAddr`) |
| **Te señalo** | ADR-018 (módulo y tablas append-only sin FK, JSONB, puerto extensible y retención). No hay cambios de dependencias ni de imágenes, por lo que no se ejecuta consulta OSV. La herramienta `subagent` está disponible: el flujo estándar `dev → devops → verify → review → G2` aplica sin desviaciones. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona responsable (G1) · 2026-12-25 · Aprobado (con los cinco puntos de la consulta aceptados) |

## Metadatos (L)

Origen: `docs/backlog/HIST-016.md` · Loop: Feature · Modo: Completo · PR: pendiente · ADR: `ADR-018` · Fecha: 2026-12-25

## Alcance (L)

Incluido: tablas `access_log` y `audit_log` (migración `V4`), persistencia de los eventos de login/logout/denegaciones/fallos con email, fecha, IP y user agent, actualización de `last_access_at` al login correcto, puerto de auditoría reutilizable y catálogo de acciones, registro de las acciones administrativas de HIST-012/013/014 con actor y valores anterior/nuevo, consulta paginada con filtros y alcance del módulo `access-logs`, retención configurable (12 meses por defecto) programada e idempotente, OpenAPI y pruebas.

Excluido: auditoría de módulos de negocio futuros (cada historia añadirá sus códigos con el puerto), exportación, alertas, frontend y cualquier cambio en las reglas funcionales de HIST-010/012/013/014/015.

## Situación actual · Análisis (L)

- `auth` emite ya `AccessEvent(email, outcome, reason, occurredAt)` mediante el puerto `AccessEventPublisher`, pero su única implementación es `NoOpAccessEventPublisher`; el evento no lleva IP ni user agent, no existe `LOGIN_FAILED` ni `LOGOUT`, y `GoogleAuthenticationService` no actualiza `last_access_at`.
- `UserAdministrationService`, `GroupManagementService` y `ModuleCatalogService` ejecutan las operaciones administrativas con `AuthorizationContext` (actor y alcance disponibles), pero no emiten ningún rastro de auditoría.
- El motor de autorización (HIST-015) ya declara el módulo `access-logs` con política `GROUP_SUBTREE` (`ModulePolicy`), `requireScopeAvailable()`, `requireElementInScope()` y la especificación reutilizable `GroupScopeSpecification.withinScope(...)`; `DeclaredModule.ACCESS_LOGS` y la semilla `V2` existen. No hay endpoints de `access-logs`.
- La base de datos tiene `app_user` (`id`, `email`, `group_id`, `last_access_at`, `version`), `app_group` y `app_module`; Flyway está en `V3`. `pom.xml` no tiene dependencias nuevas necesarias (Spring Scheduling y JSONB de Hibernate ya están en el stack).
- Definition of Ready: origen, alcance y 13 criterios claros; dependencias HIST-010, HIST-012, HIST-013, HIST-014 y HIST-015 implantadas; prioridad Alta. Listo.

## Solución (Completo)

### 1. Módulo `audit` (dominio Java puro)

`com.apphouse.audit.domain` (solo JDK):
- `model.AccessLogType`: `LOGIN_OK`, `LOGIN_DENIED_PENDING`, `LOGIN_DENIED_REJECTED`, `LOGIN_DENIED_DISABLED`, `LOGIN_DENIED_DOMAIN`, `LOGIN_DENIED_EMAIL_NOT_VERIFIED`, `LOGIN_FAILED`, `LOGOUT`.
- `model.AccessLogEntry(Long id, Long userId, String email, AccessLogType type, Instant occurredAt, String ip, String userAgent)`, `AccessLogQuery(Long userId, AccessLogType type, Instant from, Instant to)`, `AccessLogPage`.
- `model.AuditEvent(Long actorId, String action, String entityType, Long entityId, Long groupId, Map<String,Object> previousValue, Map<String,Object> newValue, Instant occurredAt)`, `AuditLogEntry` (con `id`), `AuditLogQuery(Long actorId, String action, Instant from, Instant to)`, `AuditLogPage`.
- `model.AuditActions`: constantes de los códigos estables iniciales (`USER_APPROVED`, `USER_REJECTED`, `USER_REOPENED`, `USER_DISABLED`, `USER_ENABLED`, `USER_UPDATED`, `USER_GROUP_CHANGED`, `USER_ROLE_CHANGED`, `GROUP_CREATED`, `GROUP_UPDATED`, `GROUP_MOVED`, `GROUP_DELETED`, `MODULE_UPDATED`) y `AuditEntityTypes` (`USER`, `GROUP`, `MODULE`). El puerto acepta `String` para que historias futuras añadan códigos sin tocar el esquema.
- Puertos de salida: `AuditLogRecorder` (`void record(AuditEvent)`; **puerto reutilizable**), `AuditLogRepository`, `AccessLogRepository`, `LogRetentionRepository` (`PurgeResult purgeBefore(Instant cutoff)`).
- Puertos de entrada: `AccessLogQueryUseCase`, `AuditLogQueryUseCase`, `LogRetentionUseCase`.

`com.apphouse.audit.application` (Java puro):
- `AccessLogService`: guarda eventos de acceso (resuelve `user_id` por email normalizado con `UserRepository`; email inválido/ausente → `user_id` nulo; trunca IP a 45 y user agent a 512 caracteres).
- `AuditLogService`: implementa `AuditLogRecorder` delegando en `AuditLogRepository` (tiempo tomado del `Clock` si el evento no lo trae).
- `AccessLogQueryService` y `AuditLogQueryService`: `authorizeModule(actorEmail, DeclaredModule.ACCESS_LOGS.code())` → `requireScopeAvailable(context)` → validación (`from <= to`, `page >= 0`, `1 <= size <= 100`) → consulta con el alcance (`visibleGroupIds`, `includesRoot`). Rol `READER` o `ADMIN` en `access-logs`.
- `LogRetentionService`: calcula el corte con `Clock` y `ZonedDateTime.ofInstant(now, UTC).minusMonths(months)` y llama a `LogRetentionRepository.purgeBefore(cutoff)`; valida `months > 0`.
- Traducción de eventos de auth a `AccessLogType` (en `audit.application` o adaptador de infraestructura): `SUCCESS → LOGIN_OK`; `DENIED` + `USER_PENDING/REJECTED/DISABLED/DOMAIN_NOT_ALLOWED/EMAIL_NOT_VERIFIED → LOGIN_DENIED_*`; `DENIED` + `PROFILE_INCOMPLETE → LOGIN_FAILED`; `FAILED → LOGIN_FAILED`; `LOGOUT → LOGOUT`.

`com.apphouse.audit.infrastructure`:
- Persistencia JPA (entidades JPA propias, nunca expuestas): `AccessLogJpaEntity`, `AuditLogJpaEntity`; `AccessLogSpringDataRepository`, `AuditLogSpringDataRepository` (extienden `JpaRepository` y `JpaSpecificationExecutor`); adaptadores `AccessLogPersistenceAdapter` y `AuditLogPersistenceAdapter` que implementan los repositorios de dominio y aplican los filtros:
  - `access_log`: visibilidad por `user_id` unido al `app_user` actual → `user.group_id IN visibleGroupIds`; si `userId` es nulo o el usuario no tiene grupo, visible solo cuando `includesRoot = true`; filtros `userId`, `type`, `occurred_at >= from`, `occurred_at <= to`; orden `occurred_at DESC, id DESC`.
  - `audit_log`: `GroupScopeSpecification.withinScope("groupId", visibleGroupIds, includesRoot)`; filtros `actor_id`, `action`, rango; mismo orden.
  - `AuditLogJpaEntity` mapea `previous_value`/`new_value` con `@JdbcTypeCode(SqlTypes.JSON)` sobre `Map<String,Object>` (PostgreSQL `jsonb`).
- `AccessEventPublisherAdapter` implementa el puerto `auth.domain.port.out.AccessEventPublisher` y delega en `AccessLogService`; **captura cualquier `RuntimeException`**, registra `log.error` sin email, IP, user agent ni valores del evento (solo tipo de evento y clase/mensaje de la causa) y no relanza (CA6).
- `AuditLogRecorderAdapter` (o el propio `AuditLogService` envuelto) implementa `AuditLogRecorder` con la misma tolerancia a fallos: captura `RuntimeException`, registra `log.error` con `action`/`entityType` y no relanza (CA6). Los servicios administrativos llaman al puerto `AuditLogRecorder`, de modo que un fallo de auditoría nunca revierte ni altera la respuesta.
- `LogRetentionPersistenceAdapter`: `@Transactional` con dos `DELETE` condicionales (`occurred_at < :cutoff`) en orden fijo (`access_log` y después `audit_log`), devolviendo filas borradas. La operación es idempotente y segura en concurrencia (borrado condicional y bloqueo de filas de PostgreSQL; en la segunda ejecución no hay filas que borrar).
- `LogRetentionScheduler`: bean de infraestructura con `@Scheduled(cron = "${app.logs.retention-cron:0 0 3 * * *}")` que invoca `LogRetentionUseCase.purge()`. `@EnableScheduling` en una configuración de infraestructura del módulo `audit`.
- `AuditConfiguration` registra beans por constructor injection, `Clock.systemUTC()` y propiedades `app.logs.retention-months` (defecto 12, falla al arrancar si no es > 0) y `app.logs.retention-cron`.

### 2. Integración con `auth` (CA2, CA5, CA6, CA7)

- `AccessEvent` se amplía con `ip` y `userAgent`; `AccessEventOutcome` añade `FAILED` y `LOGOUT` (se conserva `AccessDenialReason`; `PROFILE_INCOMPLETE` se mapea a `LOGIN_FAILED`, RSK-117).
- `GoogleAuthenticationUseCase.login` recibe `GoogleIdentity` y `ClientRequestInfo(ip, userAgent)`; `OAuth2LoginSuccessHandler` los extrae de `HttpServletRequest` (`getRemoteAddr()` y cabecera `User-Agent`, sin confiar en `X-Forwarded-For`, RSK-123).
- `OAuth2LoginFailureHandler` publica `AccessEvent(email=null, FAILED, ...)` con IP y user agent de la petición; si el email no se conoce, queda nulo (RSK-119).
- En login `APPROVED`: `GoogleAuthenticationService` actualiza `lastAccessAt = now` (nuevo método de dominio `User.withLastAccess(Instant)`, conservando la versión) y guarda el usuario antes de publicar `SUCCESS` (CA7).
- `AuthController.logout`: captura el email autenticado (si existe), IP y user agent y llama a un nuevo caso de uso `LogoutUseCase` (`LogoutService` en `auth.application`, que publica `LOGOUT` vía `AccessEventPublisher`); después invalida la sesión como hasta ahora. Un fallo al publicar el evento no impide el logout.
- `AuthConfiguration` sustituye `NoOpAccessEventPublisher` por el bean de `audit.infrastructure` (`AccessEventPublisherAdapter`). Se elimina `NoOpAccessEventPublisher` y su test. `GoogleAuthenticationService` no depende de `audit`, solo de su puerto existente.

### 3. Integración con administración (CA3)

Los servicios `UserAdministrationService`, `GroupManagementService` y `ModuleCatalogService` reciben `AuditLogRecorder` (dominio `audit`) y `Clock` (donde falte) y registran un `AuditEvent` **después** de persistir correctamente cada operación, con `actorId = context.actor().id()`, `occurredAt = clock.instant()` y los valores indicados en el catálogo. No se auditan intentos fallidos ni lecturas. Campos de valores (sin tokens, contraseñas, códigos de autorización ni email):
- Usuarios: `USER_APPROVED` (prev `{status:PENDING}`, new `{status:APPROVED, groupId, roles}`), `USER_REJECTED` (prev `{status:PENDING}`, new `{status:REJECTED}`), `USER_REOPENED` (prev `{status:REJECTED}`, new `{status:PENDING}`), `USER_DISABLED` (prev `{status:APPROVED}`, new `{status:DISABLED}`), `USER_ENABLED` (prev `{status:DISABLED}`, new `{status:APPROVED}`), `USER_UPDATED` (prev/new `{firstName,lastName}`), `USER_GROUP_CHANGED` (prev/new `{groupId}`), `USER_ROLE_CHANGED` (prev/new `{moduleCode, role}`). `group_id` = grupo del usuario tras la operación (aprobación/cambio de grupo usan el nuevo grupo; rechazo/reabrir quedan nulos).
- Grupos: `GROUP_CREATED` (prev `null`, new `{name,description,parentId}`), `GROUP_UPDATED` (prev/new `{name,description}`), `GROUP_MOVED` (prev/new `{parentId}`), `GROUP_DELETED` (prev `{name,description,parentId}`, new `null`). `group_id` = grupo padre tras la operación (o el padre que tenía al eliminar); el grupo raíz queda sin grupo (visible solo con alcance sobre la raíz).
- Módulos: `MODULE_UPDATED` (prev/new `{name,description,active}`); `group_id = null` (visible solo con alcance sobre la raíz, CA9).
- Catálogo documentado en `docs/api/audit-actions.md` (código, entidad, campos, significado de `group_id` y cómo añadir códigos nuevos sin migrar).

### 4. API, DTOs y OpenAPI (CA8, CA11)

- `GET /api/v1/access-logs` con parámetros opcionales `userId` (Long), `type` (uno de los 8 valores), `from` y `to` (ISO-8601, inclusivos), `page` (0 por defecto), `size` (20 por defecto, máx. 100). Respuesta `200` con `AccessLogPageResponse` (`content`, `page`, `size`, `totalElements`, `totalPages`) y DTO `AccessLogResponse` (`id`, `userId`, `email`, `type`, `occurredAt`, `ip`, `userAgent`).
- `GET /api/v1/audit-logs` con `userId` (filtra `actor_id`), `action` (código exacto, `^[A-Z][A-Z0-9_]{0,63}$`), `from`, `to`, `page`, `size`; respuesta `AuditLogPageResponse` con `AuditLogResponse` (`id`, `actorId`, `action`, `entityType`, `entityId`, `groupId`, `previousValue`, `newValue`, `occurredAt`).
- Controladores `AccessLogController` y `AuditLogController` finos (sin lógica de negocio): delegan en los casos de uso, traducen `AuthenticationRequiredException → 401`, `ModuleInaccessibleException`/`ScopeViolationException → 404` (patrón de HIST-015) y validan parámetros con `@Validated`, `@Min`, `@Max`, `@Pattern`, `@DateTimeFormat`. Orden descendente por fecha y `id` como desempate. Errores con códigos existentes: `400 VALIDATION_ERROR` (type/action/from>to/page/size), `400 MALFORMED_REQUEST` (fecha no ISO-8601), `401 UNAUTHENTICATED`, `404 RESOURCE_NOT_FOUND` (sin rol, módulo inactivo, alcance vacío). No se añaden códigos a `ErrorCode`.
- Anotaciones OpenAPI en ambos controladores (`@Operation`, `@Parameter`, `@ApiResponse` 200/400/401/404 con `ErrorResponse`, `@SecurityRequirement(sessionCookie)`); el contrato se genera desde el código.
- `HexagonalArchitectureTest` amplía reglas: `audit.domain` solo JDK; `audit.application` con `audit.domain`, `users.domain`, `modules.domain`, `authorization.domain`; `audit.infrastructure` con Spring/Jakarta/SLF4J y dominios `audit`, `auth`, `users`, `modules`; `audit.api` sin infraestructura; se añade `audit.domain` a los paquetes permitidos de `groups.application`, `auth.application`, `auth.infrastructure` y `shared.api.error` no depende de `audit`.

### 5. Datos y migración (CA1, CA12)

`V4__create_access_and_audit_logs.sql`:
- `access_log`: `id` identity PK, `user_id BIGINT`, `email VARCHAR(320)`, `event_type VARCHAR(64) NOT NULL`, `occurred_at TIMESTAMPTZ NOT NULL`, `ip VARCHAR(45)`, `user_agent VARCHAR(512)`; índices `(occurred_at DESC, id DESC)`, `(user_id)`, `(event_type)`.
- `audit_log`: `id` identity PK, `actor_id BIGINT NOT NULL`, `action VARCHAR(64) NOT NULL`, `entity_type VARCHAR(64) NOT NULL`, `entity_id BIGINT`, `group_id BIGINT`, `previous_value JSONB`, `new_value JSONB`, `occurred_at TIMESTAMPTZ NOT NULL`; índices `(occurred_at DESC, id DESC)`, `(actor_id)`, `(action)`, `(group_id)`, `(entity_type, entity_id)`.
- Sin claves foráneas: tablas append-only y de histórico; deben sobrevivir a cambios de grupo/entidad y la retención solo borra por fecha (ADR-018). `hibernate.ddl-auto=validate` debe validar el mapeo (prueba de integración).

### 6. Configuración y retención (CA10, CA13)

- `application.yml`: `app.logs.retention-months: ${APP_LOGS_RETENTION_MONTHS:12}` y `app.logs.retention-cron: ${APP_LOGS_RETENTION_CRON:0 0 3 * * *}`. Sin secretos. `.env.example` documenta ambas variables opcionales.
- Tarea programada diaria (cron configurable) que borra `access_log` y `audit_log` con `occurred_at < now - retention-months` (UTC); ejecución doble concurrente no falla y es idempotente.
- `backend/README.md` documenta arquitectura, tablas, tipos de evento, catálogo de acciones, endpoints/filtros, reglas de alcance, retención, tolerancia a fallos y variables.

### 7. Pruebas (CA1–CA13)

- Unitarias de dominio/aplicación: mapeo de `AccessEvent` a `AccessLogType` (incluido `PROFILE_INCOMPLETE → LOGIN_FAILED`), servicios de consulta (autorización, alcance, validaciones, paginación), `LogRetentionService` (corte por meses, límite exacto), `AuditLogService`, mappers y DTOs.
- Unitarias de integración: `GoogleAuthenticationService` (publica evento con IP/UA; login correcto actualiza `lastAccessAt`; evento fallido no rompe login), `OAuth2LoginSuccessHandler`/`OAuth2LoginFailureHandler` (extracción de IP/UA y publicación), `LogoutUseCase`, `UserAdministrationService`/`GroupManagementService`/`ModuleCatalogService` (un `AuditEvent` por acción con actor y old/new; fallo del recorder no altera la operación), adaptadores tolerantes a fallos (registran `log.error` y no relanzan).
- Integración con PostgreSQL (`PostgresTestSupport`): Flyway `V4` y `ddl-auto=validate`, roundtrip JSONB, visibilidad de `access_log`/`audit_log` por subárbol de 3 niveles, emails no registrados/usuarios sin grupo/auditorías sin grupo visibles solo con alcance raíz, filtros y orden descendente, paginación, retención (borra antiguos, conserva recientes, doble ejecución concurrente sin error), y login real actualizando `last_access_at` y `access_log`.
- API MockMvc: ambos endpoints (200, 400, 401, 404), roles `READER`/`ADMIN`, `NO_ACCESS`/módulo inactivo, fuera de alcance, sin CSRF no aplica (GET), contrato OpenAPI en perfil `local` con endpoints, parámetros y esquemas; integración de logout registrando `LOGOUT`.
- `HexagonalArchitectureTest` actualizado. Cobertura ≥ 80 % del código nuevo/modificado medida con JaCoCo CSV en `mvn verify` (CA12).
- Sin secretos en código, configuración ni tests (valores ficticios).

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `audit/domain/**` | Nuevo: modelos de acceso/auditoría, `AuditActions`/`AuditEntityTypes`, puertos de entrada y salida (incluido `AuditLogRecorder`). |
| `audit/application/**` | Nuevo: servicios de registro, consulta con alcance y retención. |
| `audit/infrastructure/**` | Nuevo: JPA (entidades, repositorios Spring Data, adaptadores con especificaciones), `AuditConfiguration`, `LogRetentionScheduler`, adaptadores tolerantes a fallos (`AccessEventPublisherAdapter`, `AuditLogRecorderAdapter`). |
| `audit/api/**` | Nuevo: `AccessLogController`, `AuditLogController`, DTOs y mappers con OpenAPI. |
| `backend/src/main/resources/db/migration/V4__create_access_and_audit_logs.sql` | Nuevo esquema `access_log` y `audit_log` con índices, sin FK. |
| `auth/domain/model/AccessEvent.java`, `AccessEventOutcome.java`, `auth/domain/port/in/GoogleAuthenticationUseCase.java` | IP/UA y nuevos resultados `FAILED`/`LOGOUT`; nuevo caso de uso de logout. |
| `auth/application/service/GoogleAuthenticationService.java`, `auth/infrastructure/security/OAuth2LoginSuccessHandler.java`, `OAuth2LoginFailureHandler.java`, `auth/api/AuthController.java`, `AuthConfiguration.java` | Publicación con IP/UA, actualización de `lastAccessAt`, evento de logout, wiring del adaptador real y nuevo `LogoutUseCase`/`LogoutService`; se retira `NoOpAccessEventPublisher`. |
| `users/domain/model/User.java`, `users/application/service/UserAdministrationService.java`, `users/infrastructure/config/UserConfiguration.java` | `withLastAccess` y auditoría de las 8 acciones de usuario. |
| `groups/application/service/GroupManagementService.java`, `groups/infrastructure/config/GroupConfiguration.java` | Auditoría de crear/modificar/mover/eliminar grupo. |
| `modules/application/service/ModuleCatalogService.java`, `modules/infrastructure/config/ModuleConfiguration.java` | Auditoría de editar módulo. |
| `backend/src/main/resources/application.yml`, `.env.example`, `backend/README.md`, `docs/api/audit-actions.md` | Retención configurable, variables, documentación y catálogo de acciones. |
| `backend/src/test/java/**` | Pruebas unitarias, integración, API, OpenAPI, retención concurrente y `HexagonalArchitectureTest`. |
| `docs/adr/ADR-018.md` | Decisión de módulo/tablas append-only, JSONB, puerto extensible y retención. |
| APIs / OpenAPI | Nuevos `GET /api/v1/access-logs` y `GET /api/v1/audit-logs` con filtros y DTOs; sin nuevos códigos de error. |
| Modelo de datos | Dos tablas nuevas e índices; `app_user.last_access_at` ya existe y pasa a actualizarse. |
| Dependencias / Docker | Sin dependencias Maven nuevas ni imágenes nuevas. `docker-compose.yml` puede pasar las variables opcionales de retención (lo verifica `devops`). |

## Modo y escalado (L)

Loop Feature ⇒ Modo Completo (cinco condiciones evaluadas):
- API pública: Sí (dos endpoints GET nuevos y sus DTOs/filtros).
- Modelo de datos: Sí (migración `V4` con `access_log` y `audit_log`).
- Seguridad: Sí (consulta restringida por módulo/rol/subárbol, datos sin tokens ni secretos, escritura tolerante a fallos).
- Más de un módulo: Sí (`audit`, `auth`, `users`, `groups`, `modules`, `docs`).
- Merece ADR: Sí → `ADR-018`.

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-117 | `PROFILE_INCOMPLETE` no tiene tipo propio en el modelo de `access_log` del backlog; se registra como `LOGIN_FAILED`. | Media | Decisión documentada en DESIGN, catálogo y OpenAPI; prueba unitaria; si se exige tipo propio será una ampliación posterior. |
| RSK-118 | `access_log` no tiene `group_id`; la visibilidad se calcula con el grupo actual del usuario, por lo que mover un usuario cambia qué administradores ven sus eventos pasados. | Media | Documentado y probado; alternativa futura requeriría cambiar el modelo aprobado. |
| RSK-119 | Un fallo del proveedor OAuth2 no aporta email; `access_log.email` será nulo en `LOGIN_FAILED` sin identidad. | Media | Columna anulable, DTO con `email` nulo documentado y probado; `user_id` siempre nulo en ese caso. |
| RSK-120 | Silenciar fallos de escritura del log puede ocultar una caída de persistencia. | Media | Se registra `log.error` con tipo/acción y causa (sin datos sensibles); comportamiento exigido por CA6; pruebas de fallo. |
| RSK-121 | En despliegue multi-instancia la retención programada puede ejecutarse a la vez en varias instancias. | Baja | `DELETE` condicional idempotente en transacción y en orden fijo; prueba de dos ejecuciones concurrentes sin error. |
| RSK-122 | El mapeo `@JdbcTypeCode(SqlTypes.JSON)` sobre `jsonb` puede fallar con `ddl-auto=validate`. | Media | Prueba de integración con PostgreSQL real (Flyway + validate + roundtrip JSONB); si falla se ajusta solo el mapeo del adaptador. |
| RSK-123 | `getRemoteAddr()` detrás de proxy devuelve la IP del proxy; confiar en `X-Forwarded-For` permitiría suplantación. | Baja | Se usa la IP de la conexión y se documenta el comportamiento para el despliegue. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Migración `V4` y dominio `audit` (modelos, enums, catálogo, puertos) con pruebas unitarias. | Backend |
| 2 | Persistencia JPA de `audit` (entidades, repositorios, especificaciones de alcance, JSONB, retención) y configuración. | Backend |
| 3 | Servicios de `audit` (registro, consultas con alcance, retención) y adaptadores tolerantes a fallos; wiring. | Backend |
| 4 | Ampliar eventos de `auth`, capturar IP/UA, `LOGIN_FAILED`, `LOGOUT`, actualizar `last_access_at` y sustituir el publicador no-op. | Backend |
| 5 | Instrumentar usuarios, grupos y módulos con `AuditLogRecorder` y valores anterior/nuevo. | Backend |
| 6 | Controladores, DTOs, mappers y anotaciones OpenAPI de `/api/v1/access-logs` y `/api/v1/audit-logs`. | Backend |
| 7 | Pruebas unitarias, integración (Testcontainers), API, OpenAPI, concurrencia de retención y ArchUnit; cobertura ≥ 80 % nuevo. | Backend |
| 8 | Documentación: `backend/README.md`, `docs/api/audit-actions.md`, `application.yml`, `.env.example`. | Backend |
| 9 | `devops`: build y arranque en `dind` con migración `V4` aplicada y salud OK; versiones/digests de imagen sin cambios, tamaño, tiempo de arranque, variables de retención con defecto y 0 secretos; sección Operación del REPORT. | Operación |

Etapas: dev ✔ · devops: Sí (Feature siempre; nuevas variables de entorno y migración Flyway) · verify ✔ · review ✔. El orden estándar `dev → devops → verify → review → G2` es aplicable sin desviaciones.
Si hay despliegue, qué debe medir `devops`: versiones/digests de imagen, build reproducible, salud del contenedor, tamaño, tiempo de arranque, aplicación de `V4` con `ddl-auto=validate`, presencia y defecto de `APP_LOGS_RETENTION_MONTHS`/`APP_LOGS_RETENTION_CRON`, y 0 secretos en código/config/imagen.

## Trazabilidad

Origen `docs/backlog/HIST-016.md` (CA1–CA13) → este DESIGN → implementación en `audit`, `auth`, `users`, `groups`, `modules` y migración `V4` → pruebas unitarias/integración/API/ArchUnit → `docs/reports/REPORT-016.md` → PR.
