# DESIGN-018

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Dar de alta los módulos de negocio `mailbox` y `mail-filters` (Flyway + declaración en código), conceder `ADMIN` al administrador inicial existente y al que se cree, y estrenar el bloqueo distribuido con ShedLock sobre PostgreSQL para tareas programadas (la retención de HIST-016 lo adopta). |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Migraciones Flyway V5-V7 (módulos, roles y tabla `shedlock`); `DeclaredModule`; configuración compartida de ShedLock y `LogRetentionScheduler`; pruebas de integración y documentación. Sin endpoints nuevos ni cambios de contrato OpenAPI. |
| **Riesgos que aceptas** | RSK-129 (Media): duraciones de bloqueo mal configuradas pueden solapar o saltar ejecuciones; mitigado con defaults amplios, propiedades por tarea y pruebas. RSK-130 (Baja): nueva dependencia ShedLock; mitigado fijando 7.12.0 compatible con Spring Boot 4 y verificada en OSV sin vulnerabilidades. |
| **Te señalo** | ADR-020 (bloqueo distribuido con ShedLock JDBC sobre PostgreSQL, sin Redis). ShedLock 7.12.0 consultado en Context7 y verificado con OSV (`shedlock-spring`, `shedlock-provider-jdbc-template`, `shedlock-core` sin avisos; control `log4j-core:2.14.1` devolvió 8 avisos). Sin excepciones previstas. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona responsable de G1 (respuesta directa en la aprobación) · 2026-12-25 · **Aprobado** |

## Metadatos (L)

Origen: HIST-018 · Loop: Feature · Modo: Completo · PR: #10 (https://github.com/LuisMiguel/app-house-lite/pull/10) · ADR: ADR-020 · Fecha: 2026-12-25

## Alcance (L)

Incluido: migraciones Flyway de módulos `mailbox` y `mail-filters` y de concesión de roles `ADMIN` sobre bases existentes; declaración de ambos módulos en código; verificación de su alta, idempotencia y visibilidad en `GET /api/v1/me/modules`; migración de la tabla de bloqueos ShedLock; configuración compartida de ShedLock sobre PostgreSQL; adopción del bloqueo por la retención de HIST-016; pruebas y documentación. Excluido: endpoints de negocio de mailbox y filtros, frontend, sincronización/ejecución de filtros, Redis o infraestructura adicional.

## Situación actual · Análisis (L)

- `DeclaredModule` declara solo los cuatro módulos del sistema (`users`, `groups`, `modules`, `access-logs`); `ModuleCatalogVerifier` comprueba al arrancar que todos los declarados existen en `app_module` y `ModuleCatalogService` impide desactivar solo los de sistema.
- Flyway está en V4 (`V1` modelo, `V2` semilla con los cuatro módulos del sistema, `V3` versión optimista, `V4` logs de acceso/auditoría). No existen `mailbox` ni `mail-filters` en `app_module`.
- `InitialAdminService` devuelve sin cambios si ya hay un `ADMIN` sobre `users`; si crea el administrador, le asigna `ADMIN` sobre todos los módulos presentes en `moduleRepository.findAll()`. No hay migración que conceda roles a administradores preexistentes sobre módulos nuevos.
- `UserVisibleModulesService` ya devuelve solo módulos activos con rol `READER` o `ADMIN`; se reutiliza sin cambios de producción para los nuevos módulos.
- `LogRetentionScheduler` usa `@Scheduled` sin bloqueo distribuido y `AuditConfiguration` es quien habilita `@EnableScheduling`. El proyecto no depende de ShedLock ni tiene tabla de bloqueos; dos instancias ejecutarían la purga a la vez.
- `backend/pom.xml`: Spring Boot 4.2.1 y Java 21, Flyway, PostgreSQL, JaCoCo con CSV/HTML/XML y umbral 0.80. `HexagonalArchitectureTest` restringe las dependencias permitidas por capa.

## Solución (Completo)

### 1. Módulos de negocio en Flyway y en código (CA2, CA3)

- Nueva migración `V5__add_mailbox_and_mail_filters_modules.sql`:
```sql
INSERT INTO app_module (code, name, description, active)
VALUES
    ('mailbox', 'Mailbox', 'Módulo de gestión de la cuenta de correo', TRUE),
    ('mail-filters', 'Mail filters', 'Módulo de filtros de correo', TRUE)
ON CONFLICT (code) DO NOTHING;
```
- En `modules.domain.model.DeclaredModule` añadir `MAILBOX("mailbox", false)` y `MAIL_FILTERS("mail-filters", false)` después de `ACCESS_LOGS`. `ModuleCatalogVerifier` los comprueba automáticamente y `DeclaredModule.isSystemCode`/`ModuleCatalogService` permiten desactivarlos por ser de negocio (sin cambios en esos servicios).
- No se añaden endpoints ni cambia el contrato OpenAPI de `/api/v1/modules`.

### 2. Migración de roles y arranque del administrador inicial (CA4)

- Nueva migración `V6__grant_admin_roles_for_new_modules.sql`, idempotente y sin sobrescribir roles existentes:
```sql
INSERT INTO user_module_role (user_id, module_id, role)
SELECT u.id, m.id, 'ADMIN'
FROM app_user u
JOIN user_module_role admin_users
  ON admin_users.user_id = u.id AND admin_users.role = 'ADMIN'
JOIN app_module users_module
  ON users_module.id = admin_users.module_id AND users_module.code = 'users'
CROSS JOIN app_module m
WHERE u.status = 'APPROVED'
  AND m.code IN ('mailbox', 'mail-filters')
ON CONFLICT (user_id, module_id) DO NOTHING;
```
  Concede `ADMIN` solo a usuarios `APPROVED` que ya eran `ADMIN` de `users`; no toca usuarios `PENDING`, `REJECTED` ni `DISABLED`, ni crea filas para quienes no son `ADMIN` de `users`. Si ya existiera una fila (p. ej. `READER`) para ese usuario y módulo, `ON CONFLICT DO NOTHING` la conserva.
- `InitialAdminService` mantiene su lógica: si ya existe `ADMIN` en `users` no modifica datos; si crea el usuario, recorre `moduleRepository.findAll()` (que ya incluye `mailbox` y `mail-filters` tras V5) y le asigna `ADMIN` en todos los módulos, incluidos ambos. No se cambia a `upsert` para no pisar roles preexistentes; la idempotencia se garantiza por el retorno temprano y porque el usuario nuevo no tiene filas previas.

### 3. Visibilidad en `GET /api/v1/me/modules` (CA5)

- `UserVisibleModulesService` ya filtra `active=true` y rol `READER`/`ADMIN`; no requiere cambios de producción. Se añade evidencia de que `mailbox` y `mail-filters` aparecen solo con rol `READER` o `ADMIN` y mientras están activos, y de que un módulo de negocio desactivado por `PUT /api/v1/modules/{code}` (permitido, no es de sistema) deja de aparecer. Un `NO_ACCESS`, fila ausente o módulo inactivo no aparece.

### 4. Bloqueo distribuido con ShedLock sobre PostgreSQL (CA6)

- Dependencias en `backend/pom.xml` con versión fija `7.12.0` (propiedad `shedlock.version`): `net.javacrumbs.shedlock:shedlock-spring` y `net.javacrumbs.shedlock:shedlock-provider-jdbc-template`. Sin Redis ni otra infraestructura.
- Migración `V7__create_shedlock_table.sql` según el esquema oficial PostgreSQL documentado por ShedLock:
```sql
CREATE TABLE shedlock (
    name VARCHAR(64) NOT NULL,
    lock_until TIMESTAMP NOT NULL,
    locked_at TIMESTAMP NOT NULL,
    locked_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (name)
);
```
- Nuevo componente transversal `com.apphouse.shared.scheduling.SchedulingConfiguration`:
  - `@Configuration`, `@EnableScheduling` y `@EnableSchedulerLock(defaultLockAtMostFor = "10m")`.
  - Bean `LockProvider` con `JdbcTemplateLockProvider` construido con `Configuration.builder().withJdbcTemplate(new JdbcTemplate(dataSource)).usingDbTime().build()` (tabla `shedlock`, hora UTC de PostgreSQL). Constructor injection; sin lógica de negocio.
  - Se retira `@EnableScheduling` de `AuditConfiguration` para dejar la habilitación de planificación y bloqueo en un único punto compartido; `AuditConfiguration` conserva sus beans y el scheduler.
- Configuración en `application.yml` por tarea (convención reutilizable por futuras tareas): `app.scheduling.<tarea>.lock-at-most-for` y `app.scheduling.<tarea>.lock-at-least-for`, con override opcional por variables de entorno. Para la retención:
  - `app.scheduling.log-retention.lock-at-most-for: ${APP_SCHEDULING_LOG_RETENTION_LOCK_AT_MOST_FOR:10m}`
  - `app.scheduling.log-retention.lock-at-least-for: ${APP_SCHEDULING_LOG_RETENTION_LOCK_AT_LEAST_FOR:1m}`
- Cada tarea futura declara `@SchedulerLock(name = "<nombre único>", lockAtMostFor = "${app.scheduling.<tarea>.lock-at-most-for}", lockAtLeastFor = "${app.scheduling.<tarea>.lock-at-least-for}")`; ambos valores son configurables y el `lockAtMostFor` debe superar la duración máxima esperada de la tarea.

### 5. Adopción por la retención de HIST-016 (CA7)

- En `LogRetentionScheduler.purgeExpiredLogs()` añadir:
```java
@SchedulerLock(
        name = "log-retention",
        lockAtMostFor = "${app.scheduling.log-retention.lock-at-most-for}",
        lockAtLeastFor = "${app.scheduling.log-retention.lock-at-least-for}")
```
  manteniendo `@Scheduled(cron = "${app.logs.retention-cron:0 0 3 * * *}")` y la tolerancia actual a fallos (captura, log sin datos sensibles). Con dos instancias, solo una adquiere el bloqueo `log-retention`; la otra omite la ejecución en ese disparo.

### 6. Pruebas (CA1, CA8, CA9)

- Dominio: actualizar `DeclaredModuleTest` (seis módulos; los cuatro del sistema y `mailbox`/`mail-filters` no sistema; `isSystemCode` falso para ambos) y `ModuleCatalogVerifierTest`/`ModuleCatalogStartupFailureTest` (incluyen ambos módulos; el mensaje de ausencia los nombra).
- Migraciones sobre PostgreSQL efímero (`PostgresTestSupport`, esquema dedicado con Flyway programático): V5 inserta ambos módulos activos con nombre y descripción; V6 concede `ADMIN` a un administrador `APPROVED` de `users`, no a usuarios no aprobados ni sin `ADMIN` en `users`, conserva un rol `READER` preexistente y no duplica ni cambia roles al ejecutar el SQL de V6 de nuevo; V7 crea la tabla `shedlock` y `ddl-auto=validate` sigue pasando.
- Arranque: `InitialAdminIntegrationTest`/`InitialAdminServiceTest` comprueban que al crear el administrador inicial recibe `ADMIN` en `mailbox` y `mail-filters`, que la segunda ejecución no modifica roles y que un rol preexistente no se pisa.
- Visibilidad: `UserVisibleModulesServiceTest` y `MeModulesApiIntegrationTest` cubren `mailbox`/`mail-filters` con `READER`/`ADMIN` activos (visibles), `NO_ACCESS`/sin fila (ocultos), desactivación de un módulo de negocio (200 y oculto en `/api/v1/me/modules`) y protección de los de sistema intacta.
- Bloqueo: prueba de integración sobre PostgreSQL efímero con dos `JdbcTemplateLockProvider`/`LockingTaskExecutor` independientes y el mismo nombre de bloqueo (latch para concurrencia): solo una ejecución entra a la vez, la fila de `shedlock` se crea y tras liberar el primero el siguiente puede adquirir; prueba de configuración que verifica que `LogRetentionScheduler` lleva `@SchedulerLock(name = "log-retention")` con las propiedades configuradas por tarea y que un override de propiedades cambia las duraciones resueltas; `LogRetentionSchedulerTest` existente sigue pasando.
- Arquitectura y cobertura: `HexagonalArchitectureTest` permite `net.javacrumbs..` en `audit.infrastructure` y añade una regla para `shared.scheduling` (solo JDK/`javax`/Spring/ShedLock y su propio paquete, sin dominios de negocio). `mvn verify` en `backend/` genera el CSV de JaCoCo y mantiene la cobertura ≥ 80 % del código nuevo/modificado (gate 3).

### 7. Documentación (gate 11)

- `backend/README.md`: migraciones V5-V7, nuevos módulos y su condición de negocio, rol `ADMIN` en administrador inicial y bases existentes, infraestructura de bloqueo ShedLock (tabla, `usingDbTime`, convención de propiedades por tarea, cómo adoptarlo en futuras tareas), retención bloqueada, variables opcionales, pruebas e historial.
- `.env.example`: documentar `APP_SCHEDULING_LOG_RETENTION_LOCK_AT_MOST_FOR` y `APP_SCHEDULING_LOG_RETENTION_LOCK_AT_LEAST_FOR` como valores no sensibles y opcionales.
- Sin cambios de OpenAPI ni de `docs/api/error-codes.md` (no hay rutas, DTOs ni códigos nuevos). Sin secretos en código ni configuración (CA10).

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `backend/src/main/resources/db/migration/V5__add_mailbox_and_mail_filters_modules.sql` | Nuevo: alta idempotente de `mailbox` y `mail-filters` activos. |
| `backend/src/main/resources/db/migration/V6__grant_admin_roles_for_new_modules.sql` | Nuevo: `ADMIN` en ambos módulos para `APPROVED` con `ADMIN` en `users`, sin pisar roles. |
| `backend/src/main/resources/db/migration/V7__create_shedlock_table.sql` | Nuevo: tabla `shedlock` para el bloqueo distribuido. |
| `backend/src/main/java/com/apphouse/modules/domain/model/DeclaredModule.java` | Añade `MAILBOX` y `MAIL_FILTERS` como módulos de negocio (`system=false`). |
| `backend/src/main/java/com/apphouse/shared/scheduling/SchedulingConfiguration.java` | Nuevo: `@EnableScheduling`, `@EnableSchedulerLock` y `LockProvider` JDBC con `usingDbTime()`. |
| `backend/src/main/java/com/apphouse/audit/infrastructure/config/AuditConfiguration.java` | Retira `@EnableScheduling` (pasa a la configuración compartida). |
| `backend/src/main/java/com/apphouse/audit/infrastructure/scheduler/LogRetentionScheduler.java` | Añade `@SchedulerLock` con tiempos configurables por tarea. |
| `backend/pom.xml` | Dependencias ShedLock `7.12.0` (`shedlock-spring`, `shedlock-provider-jdbc-template`). |
| `backend/src/main/resources/application.yml` | Propiedades `app.scheduling.log-retention.lock-at-most-for` y `lock-at-least-for`. |
| `backend/src/test/java/...` | Pruebas nuevas/actualizadas de módulos, migraciones, administrador, visibilidad, bloqueo y ArchUnit. |
| `backend/README.md`, `.env.example` | Documentación de módulos, migraciones, bloqueo y variables opcionales. |
| APIs REST / OpenAPI | Sin cambios de rutas, DTOs ni códigos; `/api/v1/me/modules` expone los nuevos módulos según rol y estado. |

## Modo y escalado (condiciones evaluadas)

Feature → **Completo**. API pública: No cambia el contrato (solo datos visibles en `/api/v1/me/modules`). Modelo de datos: Sí (módulos, roles y tabla `shedlock`). Seguridad: Sí (concesión de `ADMIN` y visibilidad por rol/estado). Más de un módulo: Sí (`modules`, `users`, `audit`, `shared`). Merece ADR: Sí (ADR-020). Orden estándar de etapas aplica (`dev` → `devops` → `verify` → `review`), sin desviaciones.

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-129 | Duraciones de bloqueo mal configuradas: un `lockAtMostFor` corto permitiría solapar ejecuciones y uno excesivo retrasaría la siguiente; un `lockAtLeastFor` alto saltaría disparos. | Media | Defaults conservadores (retención: 10m máximo, 1m mínimo), propiedades por tarea en `application.yml`, documentación de la convención y prueba de configuración/override. |
| RSK-130 | Nueva dependencia ShedLock: incompatibilidad con Spring Boot 4 o vulnerabilidad conocida. | Baja | Versión fija 7.12.0 compatible con Spring Boot 4 (Context7); OSV sin avisos para los tres artefactos y control positivo verificado; `verify` ejecutará OWASP DC/OSV. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Migraciones V5 (módulos) y V6 (roles) + `DeclaredModule` | Backend |
| 2 | Migración V7 (`shedlock`) + dependencias ShedLock + `SchedulingConfiguration` + `application.yml` | Backend |
| 3 | `LogRetentionScheduler` con `@SchedulerLock` y ajuste de `AuditConfiguration` | Backend |
| 4 | Pruebas unitarias, integración PostgreSQL, migraciones, visibilidad, bloqueo y ArchUnit | Backend |
| 5 | README y `.env.example` | Backend/docs |

Etapas: dev ✔ · devops: Sí (Feature; cambian dependencias, configuración y migraciones) · verify ✔ · review ✔.
Si hay despliegue, qué mide devops: versiones de imagen fijadas sin `latest` y digest sin cambios (solo cambia la app empaquetada con ShedLock 7.12.0), build reproducible en `dind`, salud de `/actuator/health`, tamaño de imagen/logs de arranque, aplicación de Flyway hasta V7 (existe `shedlock`, módulos `mailbox`/`mail-filters` presentes), verificador de catálogo y administrador inicial sin errores, tarea de retención configurada sin Redis y ausencia de secretos en archivos de despliegue.

## Trazabilidad

| CA | Solución / evidencia |
|---|---|
| CA1 | `mvn verify` en `backend/` (gate 1-4). |
| CA2 | V5 + prueba de migración de módulos. |
| CA3 | `DeclaredModule` + `ModuleCatalogVerifier` y pruebas de arranque. |
| CA4 | V6 + `InitialAdminService` y pruebas de migración/arranque idempotentes. |
| CA5 | `UserVisibleModulesService` + pruebas de visibilidad y desactivación. |
| CA6 | V7 + `SchedulingConfiguration` + `application.yml` + prueba de exclusión mutua PostgreSQL. |
| CA7 | `LogRetentionScheduler` con `@SchedulerLock`. |
| CA8 | Batería de pruebas descrita en Solución §6. |
| CA9 | CSV JaCoCo en `mvn verify` y gate 3 ≥ 80 % de código nuevo. |
| CA10 | Sin secretos; solo propiedades no sensibles y variables de entorno. |
