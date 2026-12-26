# DESIGN-023

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Diseño de HIST-023: tablas `mail_filter_execution` y `mail_filter_run`; planificador de filtros activos con periodicidad por filtro y bloqueo ShedLock por filtro; ejecución asíncrona acotada con `MailMatcher`, descarga previa de adjuntos y `MailProcessor`; reintentos con espera exponencial y paso a `FAILED`; ejecución manual, reproceso global/por correo, consultas de ejecuciones/histórico/resumen y auditoría. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Nueva migración V12 (dos tablas con FKs, checks e índices); dominio, persistencia, servicios, scheduler, adaptador real de histórico y API bajo `/api/v1/mail-filters` (6 operaciones nuevas); constantes de error/auditoría y catálogos; configuración y README; variables opcionales en `docker-compose.yml` (devops). |
| **Riesgos que aceptas** | RSK-152 (Media): la selección con `MailMatcher` recorre candidatos de la cuenta por lotes y puede consumir tiempo/memoria en cuentas grandes; RSK-153 (Media): semántica at-least-once si el proceso cae tras procesar y antes de marcar `PROCESSED`, mitigada por contrato idempotente de `MailProcessor`; RSK-154 (Media): un procesador colgado retiene el run hasta el vencimiento configurable del lock; RSK-155 (Baja): el sondeo añade latencia de hasta el intervalo de sondeo a la periodicidad y a los reintentos; RSK-156 (Baja): cambios de filtro o desaparición de un procesador durante un ciclo se resuelven con la instantánea del run y fallo controlado; RSK-157 (Baja): histórico y ejecuciones crecen sin retención en esta historia. |
| **Te señalo** | ADR-024 (planificador por sondeo + bloqueo por filtro + ejecución asíncrona acotada + reintentos exponenciales). Sin dependencias Maven ni versiones de imagen nuevas fijadas (no aplica OSV de versiones). HIST-022 ya está integrada en `master` (commit 8ec497c, PR #14): la rama `feature/hist-023-filter-execution` parte de ahí. Código de error nuevo `FILTER_RUN_IN_PROGRESS` (409); acciones `MAIL_FILTER_RUN_MANUAL` y `MAIL_FILTER_REPROCESSED`. Sin excepciones a estándares previstas. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona responsable (G1) · 2026-12-26 · **Aprobado** |

## Metadatos (L)

Origen: `docs/backlog/HIST-023.md` · Loop: Feature · Modo: Completo · PR: _(pendiente; se abre tras el primer commit de dev)_ · Rama: `feature/hist-023-filter-execution` · ADR: ADR-024 · Fecha: 2026-12-26

## Alcance (L)

Incluido: tablas `mail_filter_execution` y `mail_filter_run`; planificador con periodicidad por filtro y bloqueo ShedLock por filtro; reintentos con espera creciente y paso a `FAILED`; ejecución manual y reproceso manual (global, todos con `all=true`, y por correo); resumen, estado por correo e histórico de ejecuciones; descarga previa de adjuntos con HIST-022; auditoría; pruebas y documentación.

Excluido: procesadores reales de facturas, frontend (HIST-033), nuevas políticas de retención de ejecuciones, cambios en el contrato de `MailProcessor`, variaciones de criterios de coincidencia.

## Situación actual · Análisis (L)

### Adenda 2026-12-26

Se revisa este diseño contra `master` 8ec497c (que ya incluye HIST-022): desaparece el prerrequisito bloqueante de merge y se ajusta el plan a una rama creada desde ese `master`. Se concretan además el rechazo del ejecutor acotado, la validación del parámetro `status`, el reproceso de una pareja y los puertos de run (`findById`; sin `isLocked`, porque el resumen se apoya en runs sin finalizar).

- `docs/backlog/HIST-023.md` cumple Definition of Ready: origen, alcance, 17 criterios de aceptación y dependencias/prioridad conocidas (Alta; HIST-018, HIST-021, HIST-022).
- HIST-018 y HIST-021 están integradas en `master`: existen `shedlock`, `mail_filter` y el módulo `mailfilters` con dominio Java puro, `MailMatcher` (único componente de coincidencia), `MailProcessor`/`MailProcessorCatalog`, `MailFilterService`, API `/api/v1/mail-filters`, auditoría y alcance de HIST-015.
- HIST-022 está integrada en `master` (commit 8ec497c, PR #14): aporta descarga y retención de adjuntos (`mail_attachment.error_reason`, migración V11), `MailAttachmentDownloadUseCase.downloadIfNeeded`, `MailAttachmentStoragePort`, `MailAttachmentRepository.findAttachmentById`, `MailAttachmentErrorReasons` y la descarga programada de coincidencias. La base de diseño es `master` 8ec497c; la rama de HIST-023 es `feature/hist-023-filter-execution`.
- `MailFilterHistoryPort` sigue con el adaptador inicial que devuelve `false` (`MailFilterHistoryAdapter`, RSK-143); HIST-023 debe sustituirlo por la consulta real a las tablas nuevas. El borrado con histórico pasará a conservar ejecuciones y runs.
- `MailMatcher.findMatches` pagina candidatos por lotes de 100 usando el prefiltro SQL seguro y carga adjuntos por lote; vista previa y descarga programada ya lo reutilizan. Los adjuntos descargados se sirven desde disco mediante `MailAttachmentStoragePort`; `MailProcessor` recibe `MailProcessingContext(message, attachments, ownerGroupId, filter)` con `List<MailAttachment>` (nombre, MIME, bytes) y es idempotente por contrato (ADR-022).
- Existe infraestructura ShedLock sobre PostgreSQL (HIST-018) y patrón de bloqueo por recurso (`MailSyncLockAdapter`/`MailAttachmentLockAdapter`) y de ejecutor acotado (`ThreadPoolTaskExecutor`). No existen tablas de ejecución ni scheduler de filtros.
- `HexagonalArchitectureTest` permite a `mailfilters.application` depender de `mailbox.domain`, `authorization.domain`, `audit.domain`, `modules.domain`, `users.domain` y SLF4J; el adaptador de lock con ShedLock requerirá ampliar los paquetes permitidos de `mailfilters.infrastructure` con `net.javacrumbs.shedlock..`.
- `GlobalExceptionHandler` traduce `MethodArgumentTypeMismatchException` a `400 MALFORMED_REQUEST`; para que un `status` inválido responda `400 VALIDATION_ERROR` como el resto de validaciones, el controlador sigue el precedente de `UserAdministrationController`: `@Pattern` sobre `String status` y parseo explícito a `MailFilterExecutionStatus`.
- Sin cambios de API existentes ni dependencias Maven nuevas. Fecha base: 2026-12-26 (`master` 8ec497c).

## Solución (Completo)

### 1. Datos y migración (`V12__create_mail_filter_execution.sql`)

```sql
CREATE TABLE mail_filter_run (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    filter_id BIGINT NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    trigger_type VARCHAR(16) NOT NULL,
    actor_id BIGINT,
    processed_count INTEGER NOT NULL DEFAULT 0,
    error_count INTEGER NOT NULL DEFAULT 0,
    result VARCHAR(16),
    CONSTRAINT fk_mail_filter_run_filter FOREIGN KEY (filter_id)
        REFERENCES mail_filter (id) ON DELETE RESTRICT,
    CONSTRAINT ck_mail_filter_run_trigger
        CHECK (trigger_type IN ('SCHEDULED', 'MANUAL')),
    CONSTRAINT ck_mail_filter_run_actor CHECK (
        (trigger_type = 'SCHEDULED' AND actor_id IS NULL)
        OR (trigger_type = 'MANUAL' AND actor_id IS NOT NULL)),
    CONSTRAINT ck_mail_filter_run_counts CHECK (
        processed_count >= 0 AND error_count >= 0 AND error_count <= processed_count),
    CONSTRAINT ck_mail_filter_run_result CHECK (
        result IS NULL OR result IN ('SUCCESS', 'PARTIAL', 'FAILED')),
    CONSTRAINT ck_mail_filter_run_finished CHECK (
        (finished_at IS NULL AND result IS NULL)
        OR (finished_at IS NOT NULL AND result IS NOT NULL))
);
CREATE INDEX ix_mail_filter_run_filter_started
    ON mail_filter_run (filter_id, started_at DESC, id DESC);
CREATE UNIQUE INDEX ux_mail_filter_run_filter_running
    ON mail_filter_run (filter_id) WHERE finished_at IS NULL;

CREATE TABLE mail_filter_execution (
    filter_id BIGINT NOT NULL,
    message_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(500),
    last_attempt_at TIMESTAMPTZ,
    next_attempt_at TIMESTAMPTZ,
    processed_at TIMESTAMPTZ,
    CONSTRAINT pk_mail_filter_execution PRIMARY KEY (filter_id, message_id),
    CONSTRAINT fk_mail_filter_execution_filter FOREIGN KEY (filter_id)
        REFERENCES mail_filter (id) ON DELETE RESTRICT,
    CONSTRAINT fk_mail_filter_execution_message FOREIGN KEY (message_id)
        REFERENCES mail_message (id) ON DELETE RESTRICT,
    CONSTRAINT ck_mail_filter_execution_status
        CHECK (status IN ('PENDING', 'PROCESSED', 'ERROR', 'FAILED')),
    CONSTRAINT ck_mail_filter_execution_attempts CHECK (attempts >= 0),
    CONSTRAINT ck_mail_filter_execution_processed CHECK (
        (status = 'PROCESSED' AND processed_at IS NOT NULL)
        OR (status <> 'PROCESSED' AND processed_at IS NULL))
);
CREATE INDEX ix_mail_filter_execution_filter_status
    ON mail_filter_execution (filter_id, status);
CREATE INDEX ix_mail_filter_execution_filter_due
    ON mail_filter_execution (filter_id, next_attempt_at)
    WHERE status IN ('PENDING', 'ERROR');
CREATE INDEX ix_mail_filter_execution_message
    ON mail_filter_execution (message_id);
```

- `trigger_type` se evita llamar `trigger` para no depender de palabra clave de PostgreSQL; la API expone `trigger`.
- `actor_id` no lleva FK a `app_user` para conservar el histórico si el usuario desaparece (misma convención que `audit_log.actor_id`).
- `ux_mail_filter_run_filter_running` es la garantía de base de datos de un solo run en curso por filtro, complementaria al bloqueo ShedLock.
- `mail_filter_execution` tiene clave compuesta `(filter_id, message_id)`; ambas FKs son `RESTRICT` para conservar histórico (el borrado lógico del filtro impide borrar filas; el borrado físico solo ocurre sin histórico).
- Reglas de estado (validadas en dominio y en checks): `PENDING` = creada o reiniciada para reintento; `PROCESSED` = éxito con `processed_at`; `ERROR` = fallo reintentable con `next_attempt_at` futuro; `FAILED` = agotados los intentos, sin `next_attempt_at` y solo se reintenta manualmente.
- `mail_filter_run`: `finished_at` y `result` nulos mientras el run está en curso; al terminar se fijan ambos. `processed_count` cuenta parejas intentadas (éxitos + fallos) y `error_count` los fallidos (`error_count <= processed_count`). `result`: `SUCCESS` si `error_count = 0`; `PARTIAL` si hay éxitos y errores; `FAILED` si todas las intentadas fallaron o el run se abortó por error fatal.
- Actualizar `FlywayMigrationsIntegrationTest` para V12: creación de tablas, PK compuesta, FKs, checks, índices (incluido único parcial de run en curso) y rechazo de duplicados de pareja.

### 2. Dominio (`com.apphouse.mailfilters.domain`)

Java puro (sin Spring/JPA; `org.slf4j` solo donde ya se permite):

- `domain.model`:
  - `MailFilterExecutionStatus { PENDING, PROCESSED, ERROR, FAILED }`; `MailFilterRunTrigger { SCHEDULED, MANUAL }`; `MailFilterRunResult { SUCCESS, PARTIAL, FAILED }`.
  - `MailFilterExecution(filterId, messageId, status, attempts, lastError, lastAttemptAt, nextAttemptAt, processedAt)` con validaciones (ids y estado no nulos, `attempts >= 0`, `lastError` ≤500 y no vacío, `processed_at` coherente con `PROCESSED`). Factoría `pending(filterId, messageId, Instant now)` (`attempts=0`, `nextAttemptAt=now`) y transiciones:
    - `pendingForRetry(Instant now)`: `PENDING`, `attempts=0`, `lastError=null`, `lastAttemptAt=null`, `nextAttemptAt=now`, `processedAt=null`.
    - `processed(Instant now, int newAttempts)`: `PROCESSED`, `attempts=newAttempts`, `lastAttemptAt=now`, `lastError=null`, `nextAttemptAt=null`, `processedAt=now`.
    - `failed(Instant now, int newAttempts, String reason, Instant nextAttemptAtOrNull)`: `ERROR` o `FAILED` según si hay próximo intento; conserva `lastAttemptAt=now`, guarda `reason` (≤500, sin contenido del correo) y `processedAt=null`.
  - `MailFilterExecutionSettings(int maxAttempts, Duration retryBaseDelay, Duration retryMaxDelay)` validado al construir (`maxAttempts >= 1`, ambos delays positivos y `retryMaxDelay >= retryBaseDelay`), valores por defecto `5`, `5m` y `24h`; `from(...)` falla al arrancar nombrando propiedad y variable de entorno sin mostrar valores. Método `Duration delayForAttempt(int attempts)` = `min(retryBaseDelay * 2^(attempts-1), retryMaxDelay)` con protección de desbordamiento (`attempts` acotado); primer fallo espera `retryBaseDelay`.
  - `MailFilterRun(id, filterId, startedAt, finishedAt, trigger, actorId, processedCount, errorCount, result)`: validaciones (trigger SCHEDULED ⇒ `actorId` nulo; MANUAL ⇒ `actorId` no nulo; counts; `finishedAt`/`result` coherentes). Factoría `start(filterId, trigger, actorId, now)` (sin id, `finishedAt=null`, counts 0, `result=null`), `finish(now, processedCount, errorCount)` calcula `result` (`SUCCESS`/`PARTIAL`/`FAILED`) y fija `finishedAt`; `finishAborted(now)` fija `finishedAt` y `result = FAILED` conservando counts.
  - `MailFilterExecutionView(messageId, status, attempts, lastError, lastAttemptAt, nextAttemptAt, processedAt, subject, sender, receivedAt)` (sin contenido ni adjuntos); `MailFilterExecutionPage(content, page, size, totalElements, totalPages)`; `MailFilterRunPage(content, page, size, totalElements, totalPages)`; `MailFilterSummary(lastRunAt, running, pending, processed, error, failed)` (contadores por estado; `running` = existe run sin `finished_at`).
  - Excepciones: `MailFilterRunInProgressException` (409), `MailFilterExecutionNotFoundException` (404). Reutiliza `MailFilterNotFoundException`, `MailAccountNotFoundException`, `InvalidPeriodicityException`, `ProcessorNotFoundException` existentes donde aplique.
- `domain.port.in`:
  - `MailFilterExecutionUseCase`: `startManualRun(actorEmail, filterId)`, `reprocess(actorEmail, filterId, boolean all)`, `reprocessMessage(actorEmail, filterId, messageId)`, `listExecutions(actorEmail, filterId, status, page, size)`, `listRuns(actorEmail, filterId, page, size)`, `summary(actorEmail, filterId)`.
  - `MailFilterScheduledExecutionUseCase`: `int runDueFilters()`.
- `domain.port.out`:
  - `MailFilterRunRepository`: `MailFilterRun startRun(MailFilterRun run)`, `MailFilterRun finishRun(MailFilterRun run)`, `Optional<MailFilterRun> findById(Long id)`, `List<MailFilterRun> findUnfinishedByFilterId(Long filterId)`, `Optional<Instant> findLatestStartedAt(Long filterId)`, `MailFilterRunPage findRuns(Long filterId, int page, int size)`, `boolean existsUnfinishedByFilterId(Long filterId)`, `boolean existsByFilterId(Long filterId)`.
  - `MailFilterExecutionRepository`: `Optional<MailFilterExecution> find(Long filterId, Long messageId)`, `MailFilterExecution save(MailFilterExecution execution)`, `int resetForReprocess(Long filterId, boolean all, Instant now)` (si `all`: todas las filas del filtro; si no: solo `ERROR`/`FAILED`; reinicia con `pendingForRetry`), `MailFilterExecutionPage findPage(Long filterId, MailFilterExecutionStatus status, int page, int size)` (vista con asunto, remitente y fecha del mensaje, orden `received_at DESC, message_id DESC`), `Map<MailFilterExecutionStatus, Long> countByStatus(Long filterId)`, `Optional<MailFilterExecutionStatus> findStatus(Long filterId, Long messageId)`, `boolean existsByFilterId(Long filterId)`.
  - `MailFilterRunLockPort`: `Optional<MailFilterRunLock> tryLock(Long filterId)` (no bloqueante; vacío si el lock está ocupado); `MailFilterRunLock` con `close()` idempotente. Nombre de lock ShedLock `mail-filter-run-<filterId>`.
  - `MailFilterRunAsyncExecutor`: `void execute(Runnable task)`; rechazo por cola llena se traduce en fallo controlado del arranque del run.
  - Extender `MailFilterRepository` con `List<MailFilter> findAllActive()` (activos y no eliminados, orden por id ascendente) para el planificador.
  - `MailFilterHistoryPort` mantiene su firma; el adaptador de infraestructura pasa a consultar `mail_filter_run`/`mail_filter_execution` (true si existe cualquier fila para el filtro).
- `domain.service`: `MailFilterRetryPolicy` no es necesario como bean; la política de espera vive en `MailFilterExecutionSettings` para ser reutilizada por el procesador de runs y testeable en dominio.

### 3. Aplicación, ejecución y reproceso

Todo en `com.apphouse.mailfilters.application.service` (Java puro, constructor injection; sin autorización en tareas automáticas):

- **Selección y planificador** (`MailFilterScheduledExecutionService implements MailFilterScheduledExecutionUseCase`):
  - Depende de `MailFilterRepository`, `MailAccountRepository`, `MailFilterRunRepository`, `MailFilterRunLauncher` y `Clock` (el lock, el cierre de runs huérfanos y el envío al ejecutor viven en el lanzador compartido).
  - `runDueFilters()`: recorre `findAllActive()`; por cada filtro comprueba cuenta (`MailAccountRepository.findById`) y omite (log `filterId`, motivo `not-connected`) si no está `CONNECTED` o no existe; calcula vencimiento con `latestStartedAt = findLatestStartedAt(filterId)` y `now >= latestStartedAt + periodicityMinutes` (si no hay run previo, vence inmediatamente). Los filtros inactivos/eliminados no están en la consulta, por lo que activar/desactivar y cambiar periodicidad surten efecto sin reiniciar. Pide al lanzador lanzar el run programado: este intenta `tryLock(filterId)` no bloqueante y, si está ocupado, omite con log; si lo obtiene revalida filtro/cuenta/vencimiento, cierra runs huérfanos, crea un run `SCHEDULED` con `actorId=null` y lo envía al ejecutor acotado. Errores por filtro se registran y no detienen los demás; devuelve cuántos runs lanzó.
  - `MailFilterExecutionScheduler` (`mailfilters.infrastructure.scheduler`): `@Scheduled(cron = "${app.mail-filters.execution.poll-cron:0 * * * * *}", zone = "UTC")`; invoca `runDueFilters()` y registra el número lanzado o el fallo sin propagar. La exclusión entre instancias la garantizan el lock ShedLock por filtro y el índice único parcial de run en curso; no se necesita lock global que serialice el sondeo.
- **Lanzador compartido** (`MailFilterRunLauncher`): encapsula adquirir lock por filtro, cerrar runs huérfanos (`finishedAt=null` → `finishAborted(now)`), ejecutar una acción opcional bajo lock (p. ej. reset de reproceso), persistir el run creado (`startRun`) y enviar la tarea al ejecutor. La tarea ejecuta `MailFilterRunProcessor.process(runId, onlyMessageIdOrNull)` con el lock retenido y lo libera en `finally`. Si el ejecutor rechaza la tarea: cierra el run recién creado como `FAILED` (`finishAborted(now)`), libera el lock y propaga la excepción (manual → `500 INTERNAL_ERROR`; programado → se registra y ese filtro no cuenta como lanzado).
- **Motor de un run** (`MailFilterRunProcessor`): Java puro; depende de `MailFilterRepository`, `MailAccountRepository`, `MailMessageRepository`, `MailAttachmentRepository`, `MailAttachmentStoragePort`, `MailAttachmentDownloadUseCase`, `MailMatcher`, `MailProcessorCatalog`, `MailFilterExecutionRepository`, `MailFilterRunRepository`, `MailFilterExecutionSettings`, `Clock`.
  - Carga el run por id (`findById`), el filtro (`findActiveById`, incluye inactivos pero no eliminados) y la cuenta. Si el filtro desaparece o es `SCHEDULED` y ya no está activo, termina el run como `FAILED`/abortado. Si la cuenta no está `CONNECTED` (carrera con cambio de estado o run manual), termina el run `FAILED` sin tocar ejecuciones (el planificador ya omite no conectadas; el run manual puede fallar por esta causa).
  - Busca el procesador en `MailProcessorCatalog.findByCode`; si no existe, registra log con `filterId`/código y termina el run `FAILED` con 0/0 sin modificar ejecuciones (decisión para RSK-147: si el procesador vuelve al catálogo, el siguiente run retoma sin consumir intentos).
  - **Selección de correos**: si `onlyMessageId` no es nulo (reproceso individual), procesa solo esa pareja si existe el mensaje, pertenece a la cuenta del filtro y su ejecución existe; no reevalúa criterios (reproceso explícito de una pareja ya registrada). Si no, recorre páginas de 100 con `mailMatcher.findMatches(filter, page, 100)` reutilizando el componente único (sin duplicar reglas) hasta `totalPages`; por cada mensaje carga sus adjuntos con `mailMessageRepository.findAttachmentsByMessageId`.
  - **Elegibilidad**: para cada mensaje coincidente, consulta la pareja `(filterId, messageId)`. Si no existe, crea `PENDING` (`attempts=0`, `nextAttemptAt=now`) y la guarda. Si existe: omite `PROCESSED` y `FAILED`; omite `ERROR`/`PENDING` cuyo `nextAttemptAt` sea posterior a `now`; en otro caso la procesa. Un mensaje puede tener parejas independientes en varios filtros.
  - **Adjuntos antes de procesar** (CA6): para cada adjunto del mensaje, si su estado no es `DOWNLOADED` o el fichero no existe en disco (`MailAttachmentStoragePort.exists`), invoca `MailAttachmentDownloadUseCase.downloadIfNeeded(attachmentId)`; después relee el registro y, si no está `DOWNLOADED` o no puede leerse el fichero (`storage.read`), trata la pareja como fallo `ATTACHMENT_DOWNLOAD_FAILED` (ERROR/reintento o FAILED según intentos) sin invocar al procesador y sin incluir contenido en logs/errores. Si todos los adjuntos están disponibles, construye `List<MailAttachment>` (nombre, MIME, bytes) desde disco. Un correo sin adjuntos usa lista vacía.
  - **Procesado** (CA3–CA7): construye `MailProcessingContext(message, attachments, account.groupId(), filter)` y llama al procesador del catálogo. Captura cualquier `RuntimeException` del procesador y la convierte en fallo con motivo estable `PROCESSOR_EXCEPTION` (clase simple en log, nunca `getMessage()` ni contenido). `ProcessingResult` nulo se trata como fallo `PROCESSOR_INVALID_RESULT`. Éxito → transición `PROCESSED` (`attempts = attempts + 1`, `processedAt=now`, sin error/next) e incremento de `processed_count`. Fallo → `attempts = attempts + 1`; si `attempts >= maxAttempts`, transición `FAILED` (`nextAttemptAt=null`); si no, `ERROR` con `nextAttemptAt = now + delayForAttempt(attempts)` y `lastError = reason` (≤500). Incrementa `processed_count` y `error_count`. Cada pareja se aísla: un fallo/descarga fallida no detiene las demás; el estado y contadores del run se completan al finalizar (`finish`), y cualquier fallo fatal no controlado termina el run `FAILED` conservando lo procesado. Logs por run/filtro/pareja con ids, estados, intentos y contadores; nunca asunto, remitente, cuerpo, nombre de adjunto, ruta ni bytes (CA13).
- **Servicio de ejecución manual y consultas** (`MailFilterExecutionService implements MailFilterExecutionUseCase`): Java puro; depende de `MailFilterRepository`, `MailAccountRepository`, `MailFilterExecutionRepository`, `MailFilterRunRepository`, `MailFilterRunLauncher`, `AuthorizationUseCase`, `AuditLogRecorder`, `Clock`.
  - Precedencia de autorización de HIST-015: sesión (401) → módulo `mail-filters` (404) → alcance del filtro/cuenta (404) → rol de escritura (403) → reglas de negocio. Filtro no eliminado y cuenta existente; grupo propietario = grupo de la cuenta.
  - `startManualRun`: `authorizeModule`, `requireFilter`, cuenta, `requireElementInScope`, `requireWrite`; pide al lanzador crear y lanzar un run `MANUAL` con `actorId = context.actor().id()` (si el lock está ocupado → `MailFilterRunInProgressException` 409 `FILTER_RUN_IN_PROGRESS`); audita `MAIL_FILTER_RUN_MANUAL` (entidad `MAIL_FILTER`, `entity_id` filtro, `group_id` cuenta, `new_value = {runId, trigger: "MANUAL", startedAt}`; tolerante a fallo de auditoría). Permitido también en filtros inactivos; no bloquea por periodicidad. Si el ejecutor rechaza la tarea, la excepción llega al controlador (500 `INTERNAL_ERROR`) y el run queda `FAILED` en el histórico.
  - `reprocess(actor, filterId, all)`: misma autorización; solicita al lanzador bajo lock (si ocupado → 409) ejecutar `resetForReprocess(filterId, all, now)` (por defecto `ERROR`/`FAILED`; con `all=true` todas las parejas, incluidas `PROCESSED`/`PENDING`), crear un run `MANUAL` y lanzarlo; audita `MAIL_FILTER_REPROCESSED` (`new_value = {scope: all ? "ALL" : "FAILED", affected, runId}`). El run procesa las parejas reiniciadas y las que ya estuvieran vencidas. Si no hay filas afectadas, el run se lanza igualmente y termina con 0/0.
  - `reprocessMessage(actor, filterId, messageId)`: misma autorización; bajo lock comprueba que existe la pareja de ese filtro (`find`; si no → `MailFilterExecutionNotFoundException` 404), la reinicia con `pendingForRetry(now)` sea cual sea su estado previo (incluido `PROCESSED`), crea run `MANUAL` con `onlyMessageId = messageId`, audita `MAIL_FILTER_REPROCESSED` (`new_value = {scope: "SINGLE", messageId, affected: 1, runId}`) y lanza la tarea que solo procesa esa pareja. No reevalúa criterios de coincidencia. Si el mensaje no pertenece a la cuenta del filtro o no existe se trata como 404.
  - `listExecutions` / `listRuns` / `summary`: autorizan módulo y alcance (READER o ADMIN); `listExecutions` usa `status` opcional; `summary` devuelve `lastRunAt = findLatestStartedAt`, `running = existsUnfinishedByFilterId`, y contadores `pending/processed/error/failed` de `mail_filter_execution` con ceros para los ausentes.
  - Auditoría solo de acciones manuales/reproceso con el actor; las automáticas no generan `audit_log`, solo `mail_filter_run` (CA12). Logs sin contenido (CA13).
- **Histórico de filtro**: `MailFilterHistoryAdapter` pasa a recibir `MailFilterRunRepository` y `MailFilterExecutionRepository` y devuelve true si existen filas en cualquiera de las dos para el filtro. Así eliminar un filtro con ejecuciones o runs hace borrado lógico (`deleted=true`, `active=false`, conserva filas y libera nombre) y sin ellos borrado físico; actualizar criterios/cuenta no borra ejecuciones (CA11 de HIST-021).
- **Concurrencia**: un solo run por filtro se garantiza con `MailFilterRunLockPort.tryLock(filterId)` (ShedLock no bloqueante, `lock-at-most-for` configurable por defecto 30m, `lock-at-least-for` 0s) y el índice único parcial de run en curso. Si un run queda huérfano (caída), el siguiente que obtenga el lock lo cierra como `FAILED` y continúa. No se bloquea a otros filtros ni a la API de filtros.

### 4. Infraestructura, configuración y wiring

- `mailfilters.infrastructure.persistence`:
  - `MailFilterRunJpaEntity` con `@Id @GeneratedValue(IDENTITY)`, columnas `filter_id`, `started_at`, `finished_at`, `trigger_type`, `actor_id`, `processed_count`, `error_count`, `result`; `MailFilterRunMapper` explícito; `MailFilterRunSpringDataRepository` (`findUnfinishedByFilterId`, `findMaxStartedAt` con `@Query`, page por filtro orden `started_at DESC, id DESC`, `existsByFilterId`); `MailFilterRunPersistenceAdapter`.
  - `MailFilterExecutionJpaEntity` con clave compuesta (`@IdClass` con `filterId`+`messageId` o `@EmbeddedId`), columnas de estado/intentos/errores/fechas (enums como `STRING`); `MailFilterExecutionMapper`; `MailFilterExecutionSpringDataRepository`; `MailFilterExecutionPersistenceAdapter` que implementa `resetForReprocess` de forma atómica (update de estados y campos con `now`) y `findPage` con consulta de proyección que cruza `mail_message` para obtener `subject`, `sender`, `received_at` sin N+1 (lista y total ordenados `received_at DESC, message_id DESC`, filtro opcional por estado); `countByStatus` agrupado.
  - `MailFilterHistoryAdapter` actualizado (constructor con ambos repositorios) y wiring en `MailFiltersConfiguration`.
- `mailfilters.infrastructure.scheduling`:
  - `MailFilterRunLockAdapter implements MailFilterRunLockPort` con ShedLock (`LockProvider`), nombre `mail-filter-run-<filterId>`, `lockAtMostFor`/`lockAtLeastFor` configurables (`app.scheduling.mail-filter-run.lock-at-most-for:30m`, `lock-at-least-for:0s`, validados al arrancar); `tryLock` usa `LockProvider.lock` no bloqueante (vacío si está ocupado) y `close()` es idempotente (patrón `MailSyncLockAdapter`).
  - Ampliar `HexagonalArchitectureTest` para permitir `net.javacrumbs.shedlock..` en `mailfilters.infrastructure` (y comprobar que dominio/aplicación no ganan dependencias prohibidas).
- `mailfilters.infrastructure.config.MailFiltersConfiguration`:
  - `MailFilterExecutionSettings` desde `app.mail-filters.execution.max-attempts` (`5`), `retry-base-delay` (`5m`) y `retry-max-delay` (`24h`) con validación de arranque; el error nombra propiedad y variable de entorno sin mostrar valores.
  - Ejecutor acotado bean `mailFilterExecutionThreadPoolTaskExecutor` (`ThreadPoolTaskExecutor`, core/max 2, cola 50, prefijo `mail-filter-execution-`) y adaptador `MailFilterRunAsyncExecutor`.
  - Beans de repositorios/mappers/adaptador de lock, `MailFilterRunLauncher`, `MailFilterRunProcessor`, `MailFilterExecutionService` y `MailFilterScheduledExecutionService`, más `MailFilterExecutionScheduler`; `MailFilterService` y `MailAttachmentAutoDownloadService` sin cambios funcionales.
- `application.yml`:
  - `app.mail-filters.execution.poll-cron: "${APP_MAIL_FILTERS_EXECUTION_POLL_CRON:0 * * * * *}"`, `max-attempts: ${APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS:5}`, `retry-base-delay: ${APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY:5m}`, `retry-max-delay: ${APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY:24h}`.
  - `app.scheduling.mail-filter-run.lock-at-most-for: ${APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_MOST_FOR:30m}` y `lock-at-least-for: ${APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_LEAST_FOR:0s}`.
- `.env.example`: documentar las seis variables nuevas con valores por defecto y sin secretos; `docker-compose.yml` las recibe en la tarea de `devops` (no en `dev`).

### 5. API REST, DTOs, errores y OpenAPI

Base `/api/v1/mail-filters` (controlador fino; CSRF en POST; `@RestControllerAdvice` existente; tag `mail-filters`; OpenAPI generado desde anotaciones y DTOs, sin contrato estático):

| Método y ruta | Rol | Parámetros / cuerpo | Respuesta |
|---|---|---|---|
| `POST /{id}/run` | ADMIN | — | 202 `MailFilterRunResponse` (run MANUAL en curso; `finishedAt`/`result` nulos) |
| `POST /{id}/reprocess` | ADMIN | `all` como query param (boolean, por defecto `false`) | 202 `MailFilterRunResponse` |
| `POST /{id}/executions/{messageId}/reprocess` | ADMIN | — | 202 `MailFilterRunResponse` |
| `GET /{id}/executions` | READER/ADMIN | `status?`, `page=0`, `size=20` (1..100) | 200 `MailFilterExecutionPageResponse` |
| `GET /{id}/runs` | READER/ADMIN | `page=0`, `size=20` (1..100) | 200 `MailFilterRunPageResponse` |
| `GET /{id}/summary` | READER/ADMIN | — | 200 `MailFilterSummaryResponse` |

- `MailFilterRunResponse`: `id, filterId, startedAt, finishedAt, trigger, actorId, processedCount, errorCount, result`. `MailFilterRunPageResponse`: `content`, `page`, `size`, `totalElements`, `totalPages`.
- `MailFilterExecutionResponse`: `filterId, messageId, status, attempts, lastError, lastAttemptAt, nextAttemptAt, processedAt, subject, sender, receivedAt` (asunto/remitente/fecha del correo; sin contenido de cuerpo ni adjuntos). `MailFilterExecutionPageResponse` con la misma paginación.
- `MailFilterSummaryResponse`: `lastRunAt, running, pending, processed, error, failed`.
- Validación DTO: `page >= 0`, `1 <= size <= 100`; `status` se recibe como `@Pattern(regexp = "PENDING|PROCESSED|ERROR|FAILED") String status` (precedente de `UserAdministrationController`) y se parsea a `MailFilterExecutionStatus` (si no cumple, 400 `VALIDATION_ERROR`); `messageId`/`id` numéricos; los tres POST responden 202 con `@ResponseStatus(HttpStatus.ACCEPTED)`. Traducción en controlador: `AuthenticationRequiredException` → 401; `ModuleInaccessibleException`/`ScopeViolationException`/`MailFilterNotFoundException`/`MailAccountNotFoundException`/`MailFilterExecutionNotFoundException` → 404 `RESOURCE_NOT_FOUND`; `WriteOperationForbiddenException` → 403; `MailFilterRunInProgressException` → 409 `FILTER_RUN_IN_PROGRESS`; cualquier otra excepción (p. ej. rechazo del ejecutor) la captura el `GlobalExceptionHandler` existente (500 `INTERNAL_ERROR`).
- `ErrorCode`: añadir `FILTER_RUN_IN_PROGRESS(409, "Ya hay una ejecución en curso para el filtro de correo")`. Documentar en `docs/api/error-codes.md`.
- `AuditActions`: añadir `MAIL_FILTER_RUN_MANUAL` y `MAIL_FILTER_REPROCESSED`; entidad `MAIL_FILTER`; documentar en `docs/api/audit-actions.md` con `group_id` del grupo de la cuenta y `new_value` descrito arriba (sin asuntos, remitentes ni contenido). `AuditEntityTypes` no necesita nuevos valores.

### 6. Documentación

- `backend/README.md`: sección HIST-023 con modelo de las dos tablas, reglas de estado y reintentos (fórmula de espera y máximo), planificador/periódicidad dinámica y omisión de cuentas no `CONNECTED`, bloqueo por filtro y ejecución asíncrona, contrato idempotente de `MailProcessor` y ejemplo de pruebas, endpoints/roles/errores, reproceso global/por correo, resumen, auditoría, propiedades nuevas y nota de que el histórico de procesado ya existe (RSK-143 resuelto).
- `docs/api/error-codes.md` y `docs/api/audit-actions.md` actualizados; OpenAPI generado desde código en `/v3/api-docs` con los seis endpoints nuevos; `.env.example` y `application.yml` documentados. Sin secretos.

### 7. Pruebas (CA1–CA17)

- Dominio: transiciones de `MailFilterExecution` y `MailFilterRun`, cálculo de `result`, validaciones de `MailFilterExecutionSettings` y `delayForAttempt` (crecimiento, tope, desbordamiento), validación de triggers/actor y contadores.
- Aplicación (unitarias con dobles): precedencia de autorización/roles/alcance; `runDueFilters` con filtros activos/inactivos/eliminados, periodicidades distintas, activación/desactivación/cambio de periodicidad entre sondeos, cuenta no `CONNECTED`, lock ocupado, run huérfano; procesador inexistente; selección con `MailMatcher` (reutilización, varias páginas), pareja nueva → `PENDING` → `PROCESSED`, fallo con `attempts` y `nextAttemptAt` creciente, máximo → `FAILED` y no reintento automático, excepción del procesador → `PROCESSOR_EXCEPTION` sin contenido, adjuntos `NOT_DOWNLOADED`/`PURGED`/fichero ausente → descarga previa, descarga fallida → `ERROR` reintentable, aislamiento entre correos y entre filtros sobre el mismo correo; run manual (incluye filtro inactivo), conflicto 409, reproceso global (`ERROR`/`FAILED`), `all=true` (incluye `PROCESSED`), reproceso por correo, auditoría de las dos acciones, resumen y listados.
- Persistencia/migración: V12 aplicada en Testcontainers (`dind`), PK compuesta (duplicado rechazado), FKs `RESTRICT`, checks de estado/trigger/result/counts, índice único parcial de run en curso, páginas con filtro de estado y join de mensaje, `resetForReprocess`, contadores, `MailFilterHistoryAdapter` real con/sin filas; borrado lógico con histórico y físico sin él siguen funcionando.
- Integración API/scheduler: `MailFilterExecutionApiIntegrationTest`/scheduler con procesador de ejemplo idempotente en `src/test` (contador por `(filterId, messageId)`, resultados configurables éxito/fallo): CA14 completa —éxito, fallo con reintento, `FAILED`, idempotencia (no repetir `PROCESSED` y reproceso `all` sin efectos duplicados), varios filtros sobre el mismo correo, periodicidades distintas, cuenta no conectada, descarga previa (adjunto pendiente/purgado), ejecución en curso (procesador bloqueado + segunda petición 409), reproceso global y por correo, resumen y alcance/roles 401/403/404; `status` inválido 400 `VALIDATION_ERROR`; rechazo del ejecutor si se simula (500 y run `FAILED`); auditoría y ausencia de contenido de correo/adjuntos en logs (ListAppender); OpenAPI con los endpoints nuevos. En las pruebas que no miden el scheduler usar `app.mail-filters.execution.poll-cron=-`; en la de scheduler invocar el caso de uso con reloj controlado o cron de prueba. Probar lock ShedLock real entre dos adquisiciones concurrentes en PostgreSQL.
- `mvn verify` en `backend/` compila y pasa todas las pruebas; JaCoCo genera CSV y cobertura del código nuevo/modificado ≥80 % (nivel clase); actualizar pruebas existentes (`HexagonalArchitectureTest`, `FlywayMigrationsIntegrationTest`, `MailFiltersConfigurationTest`/`MailFiltersAttachmentConfigurationTest`, `MailAccountUsage*` si impacta) sin borrar ni desactivar tests.

### 8. Despliegue (medidas para `devops`)

- `devops` añade a `docker-compose.yml` las variables opcionales de la sección 4 (`APP_MAIL_FILTERS_EXECUTION_POLL_CRON`, `APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS`, `APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY`, `APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY`, `APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_MOST_FOR`, `APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_LEAST_FOR`) con sus valores por defecto y sin secretos.
- Medidas en `dind`: versiones de imágenes fijadas (sin cambios en `Dockerfile`/bases; `postgres` con digest y `backend` con etiqueta explícita), `docker build` reproducible, arranque con las variables nuevas por defecto y sin ellas, `GET /actuator/health` healthy, migración Flyway V12 aplicada (tablas y constraints presentes), `docker-compose.yml`/imagen sin secretos, tamaño de imagen/contenedor y logs de arranque sin valores sensibles. Registrar en la sección Operación de `REPORT-023.md`.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `backend/src/main/resources/db/migration/V12__create_mail_filter_execution.sql` | Nuevas tablas `mail_filter_run` y `mail_filter_execution`, FKs `RESTRICT`, checks, índices y único parcial de run en curso. |
| `com.apphouse.mailfilters.domain.model` | Estados/triggers/resultados, `MailFilterExecution`, `MailFilterRun`, vistas/páginas/resumen, `MailFilterExecutionSettings` y excepciones. |
| `com.apphouse.mailfilters.domain.port.*` | Puertos de ejecución manual/consulta y programada; puertos de salida de runs, ejecuciones, lock y ejecutor; extensión de `MailFilterRepository`. |
| `com.apphouse.mailfilters.application.service` | `MailFilterRunLauncher`, `MailFilterRunProcessor`, `MailFilterExecutionService`, `MailFilterScheduledExecutionService`. |
| `com.apphouse.mailfilters.infrastructure.persistence` | Entidades/mappers/repositorios/adaptadores JPA de runs y ejecuciones; `MailFilterHistoryAdapter` real. |
| `com.apphouse.mailfilters.infrastructure.scheduling` y `scheduler` | `MailFilterRunLockAdapter` (ShedLock) y `MailFilterExecutionScheduler`. |
| `com.apphouse.mailfilters.infrastructure.config` | Settings de ejecución, ejecutor acotado y wiring de beans nuevos. |
| `com.apphouse.mailfilters.api` | Controlador, DTOs y mapper de ejecuciones/runs/resumen; anotaciones OpenAPI. |
| `com.apphouse.shared.api.error.ErrorCode`, `audit.domain.model.AuditActions` | `FILTER_RUN_IN_PROGRESS`, `MAIL_FILTER_RUN_MANUAL`, `MAIL_FILTER_REPROCESSED`. |
| `backend/src/main/resources/application.yml`, `.env.example` | Propiedades `app.mail-filters.execution.*` y `app.scheduling.mail-filter-run.*`. |
| `backend/README.md`, `docs/api/error-codes.md`, `docs/api/audit-actions.md` | Documentación del módulo, códigos y acciones. |
| `backend/src/test/java/**` | Pruebas nuevas de dominio/aplicación/persistencia/API/scheduler y actualización de arquitectura/migraciones; procesador de ejemplo idempotente. |
| `docker-compose.yml` (tarea `devops`) | Variables opcionales de ejecución y bloqueo; mediciones de operación. |

APIs nuevas: `POST /api/v1/mail-filters/{id}/run`, `POST /api/v1/mail-filters/{id}/reprocess`, `POST /api/v1/mail-filters/{id}/executions/{messageId}/reprocess`, `GET /api/v1/mail-filters/{id}/executions`, `GET /api/v1/mail-filters/{id}/runs`, `GET /api/v1/mail-filters/{id}/summary`. Datos nuevos: `mail_filter_run` y `mail_filter_execution`. Sin cambios en el contrato de APIs existentes; se sustituye la implementación de `MailFilterHistoryPort` (sin cambio de firma).

## Modo y escalado (cinco condiciones evaluadas)

Feature → Modo **Completo**. Condiciones: API pública **Sí** (6 operaciones nuevas) · Modelo de datos **Sí** (`mail_filter_run`, `mail_filter_execution`) · Seguridad **Sí** (roles/alcance, reprocesos auditados con actor, sin secretos, logs sin contenido de correos/adjuntos) · Más de un módulo o límites **Sí** (`mailfilters` nuevo dominio/aplicación/infra/API con integración en `mailbox` para adjuntos, `audit`, `authorization`, `shared`) · Merece ADR **Sí** (ADR-024: planificador por sondeo, bloqueo por filtro, ejecución asíncrona y reintentos). Orden estándar de etapas: `dev → devops → verify → review`; sin desviaciones de etapa. Base: `master` 8ec497c incluye HIST-022; la rama `feature/hist-023-filter-execution` parte de ahí.

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-152 | La selección con `MailMatcher.findMatches` recorre candidatos de la cuenta en memoria por lotes; en cuentas grandes las ejecuciones periódicas pueden consumir tiempo/memoria. | Media | Reutilizar el prefiltro SQL seguro y lotes de 100 de `MailMatcher` (RSK-141), paginar de 100 en 100, ejecutor acotado (2 hilos/cola 50), ejecución por filtro aislada por lock; documentado. |
| RSK-153 | Semántica at-least-once: si el proceso cae después de que el procesador tenga éxito y antes de persistir `PROCESSED`, la pareja se reintenta. | Media | Contrato de `MailProcessor` idempotente (ADR-022), persistencia inmediata del estado tras cada pareja para reducir ventana, prueba con procesador de ejemplo idempotente; documentado en README. |
| RSK-154 | Un procesador o descarga que se cuelga retiene el run y el lock; si supera `lock-at-most-for` podría solaparse otro run. | Media | Lock por filtro con duración máxima configurable (30m por defecto), ejecutor acotado, `close()` en `finally`, cierre de runs huérfanos al siguiente lock, timeout de descarga de adjuntos de HIST-022; documentado. |
| RSK-155 | El sondeo (por defecto cada minuto) y su jitter hacen que la ejecución y los reintentos arranquen algo después de lo configurado. | Baja | Intervalo de sondeo configurable (`poll-cron`), cálculo de vencimiento por `latestStartedAt + periodicityMinutes`, pruebas con reloj controlado; aceptado. |
| RSK-156 | Cambios de filtro, baja o desaparición de un procesador del catálogo durante un ciclo: el run usa la instantánea leída y puede fallar sin procesar. | Baja | Revalidación de filtro/cuenta tras obtener el lock; procesador ausente deja run `FAILED` sin consumir intentos de las parejas y se reintenta en el siguiente ciclo (RSK-147 resuelto); histórico conservado; documentado. |
| RSK-157 | `mail_filter_run` y `mail_filter_execution` crecen sin política de retención en esta historia. | Baja | Índices por filtro/estado/fecha y paginación acotada (máx. 100); retención futura fuera de alcance; documentado. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | Migración `V12__create_mail_filter_execution.sql` (tablas, FKs, checks, índices, único parcial) y actualización de `FlywayMigrationsIntegrationTest`. | Backend | 1 |
| 2 | Dominio `mailfilters`: modelos/estados/resumen, `MailFilterExecutionSettings` y política de espera, excepciones, puertos (`MailFilterExecutionUseCase`, `MailFilterScheduledExecutionUseCase`, `MailFilterRunRepository` con `findById`, `MailFilterExecutionRepository`, `MailFilterRunLockPort`, `MailFilterRunAsyncExecutor`), extensión de `MailFilterRepository` (`findAllActive`) y adaptador real de `MailFilterHistoryPort`; pruebas unitarias de dominio. | Backend | 1 |
| 3 | Persistencia `mailfilters`: entidades JPA de `mail_filter_run`/`mail_filter_execution`, mappers, Spring Data repos, adaptadores (páginas con join a `mail_message`, contadores, reset de reproceso, `exists`), wiring de repositorios y pruebas de persistencia. | Backend | 1 |
| 4 | Aplicación: `MailFilterRunLauncher`, `MailFilterRunProcessor` (selección con `MailMatcher`, descarga previa de adjuntos, procesado, estados, reintentos, aislamiento, logs sin contenido), `MailFilterExecutionService` (autorización/alcance/roles, run manual, reproceso global y por correo, listados, resumen, auditoría), `MailFilterScheduledExecutionService` (vencimiento, omisión no conectadas, lock, runs huérfanos); adaptador de lock ShedLock, ejecutor acotado, scheduler y wiring/`MailFilterExecutionSettings`; pruebas unitarias de servicios. | Backend | 2 |
| 5 | API `mailfilters`: endpoints de `/run`, `/reprocess`, `/executions/{messageId}/reprocess`, `/executions`, `/runs`, `/summary`; DTOs/mapper; anotaciones OpenAPI; `ErrorCode.FILTER_RUN_IN_PROGRESS`, `MailFilterRunInProgressException`, `MailFilterExecutionNotFoundException` y traducción; `AuditActions` (`MAIL_FILTER_RUN_MANUAL`, `MAIL_FILTER_REPROCESSED`); `docs/api/error-codes.md` y `docs/api/audit-actions.md`. | Backend | 2 |
| 6 | Configuración y documentación: `application.yml` (`app.mail-filters.execution.*`, `app.scheduling.mail-filter-run.*`), `.env.example`, sección HIST-023 de `backend/README.md` (modelo, estados, reintentos, planificador, contrato idempotente, endpoints, auditoría) y ampliación de `HexagonalArchitectureTest` (ShedLock en infraestructura de `mailfilters`). | Backend | 2 |
| 7 | Pruebas de integración (API, scheduler, persistencia/migración, auditoría, OpenAPI) con procesador de ejemplo idempotente y CA1–CA17: éxito, fallo con reintento, `FAILED`, idempotencia, varios filtros sobre un correo, periodicidades distintas, cuenta no conectada, descarga previa, ejecución en curso, reproceso global/por correo, resumen, alcance/roles, lock concurrente y ausencia de contenido en logs; ajuste de pruebas existentes y cobertura JaCoCo ≥80 % del código nuevo. | Backend | 3 |
| 8 | Revisión final de alineación OpenAPI/README/catálogos con el implementado y cierre de documentación de configuración/operación para `verify` y `review`. | Backend | 3 |
| 9 | `docker-compose.yml`: variables opcionales `APP_MAIL_FILTERS_EXECUTION_*` y `APP_SCHEDULING_MAIL_FILTER_RUN_*`; mediciones en `dind` (versiones de imagen, build reproducible, arranque con/sin variables, health, migración V12 y tablas, tamaño, secretos) y sección Operación de `REPORT-023.md`. | DevOps | devops |

Prerrequisito de ejecución: ninguno pendiente; `master` 8ec497c ya incluye HIST-022 y la rama `feature/hist-023-filter-execution` parte de ahí (sin commits de HIST-022 en su PR).

Etapas: dev ✔ · devops: Sí (Feature; variables de entorno en `docker-compose.yml` y mediciones de despliegue) · verify ✔ · review ✔. devops mide: versiones de imagen fijadas, `docker build` reproducible, arranque con las variables nuevas y sin ellas, `/actuator/health` healthy, migración V12 aplicada, tamaño de imagen/contenedor y ausencia de secretos.

## Trazabilidad

Origen `docs/backlog/HIST-023.md` → este DESIGN-023 / ADR-024 → implementación en `mailfilters` (datos, dominio, aplicación, infraestructura, API) integrada con `mailbox` (adjuntos) → pruebas de la sección 7 → `REPORT-023.md` → PR desde `feature/hist-023-filter-execution`, rama basada en `master` 8ec497c (HIST-022 ya integrada).
