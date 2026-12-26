# DESIGN-022

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Descarga programada y bajo demanda de adjuntos de correo a disco, con almacenamiento seguro bajo volumen persistente, límite de tamaño, timeout, concurrencia, retención y endpoint `POST /api/v1/mailbox/attachments/{id}/download`, reutilizando `MailMatcher` de HIST-021 y los mecanismos de bloqueo/autenticación existentes. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño; el contrato de datos, almacenamiento, API y operación condiciona a `dev`, `devops`, `verify` y `review` hasta G2. |
| **Qué cambia** | Migración `V11` (`mail_attachment.error_reason` e índice de retención); dominio/puertos/servicios/adaptadores en `mailbox`; descarga programada por filtros activos en `mailfilters`; endpoint REST de descarga; dos códigos de error nuevos (`MAIL_ACCOUNT_NOT_AVAILABLE`, `ATTACHMENT_DOWNLOAD_TIMEOUT`); acción de auditoría `MAIL_ATTACHMENT_DOWNLOADED`; configuración de directorio base, tamaño máximo, timeout, retención, crons y bloqueos; volumen persistente en despliegue. Sin frontend, sin procesadores (`HIST-023`) y sin modificar correos en Gmail. |
| **Riesgos que aceptas** | RSK-148 (Media): un adjunto purgado que sigue coincidiendo con un filtro activo se vuelve a descargar en la siguiente ejecución de descarga, por lo que la retención no impide refrescos periódicos; mitigado limitando la re-descarga a coincidencias de filtros activos y bajo bloqueo. RSK-149 (Media): una descarga que agota el timeout puede dejar trabajo residual en segundo plano; mitigado con token de cancelación, temporal sin renombrar, limpieza y lock por adjunto. RSK-150 (Media): volumen persistente mal montado o sin permisos para uid `10001`; mitigado con verificación de escritura/arranque en `dind` y fallo controlado a `ERROR`. RSK-151 (Media): los adjuntos se manejan en memoria hasta el límite configurable; mitigado con límite máximo configurable (25 MiB por defecto) y rechazo controlado. |
| **Te señalo** | ADR-023 (almacenamiento local de adjuntos en volumen persistente con metadatos en PostgreSQL y escritura atómica). No se añaden dependencias ni se cambian versiones de librerías o imágenes (no aplica verificación OSV nueva). La creación de un filtro lo deja inactivo por HIST-021; la descarga de sus coincidencias empieza en la primera ejecución tras activarlo (se prueba crear → activar → siguiente ejecución). `subagent` está disponible: tras G1 se orquesta `dev → devops → verify → review`. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Aprobado · Responsable: la persona que responde · 2026-12-26 |

## Metadatos (L)

Origen: `docs/backlog/HIST-022.md` · Loop: Feature · Modo: Completo · PR: (se abre en `dev`) · ADR: ADR-023 · Fecha: 2026-12-26

## Alcance (L)

Incluido: descarga programada de adjuntos de correos que coinciden con filtros activos (reutilizando `MailMatcher`), con bloqueo por cuenta; descarga bajo demanda desde Gmail si el fichero no está en local; almacenamiento en disco bajo directorio base configurable con volumen persistente, nombre saneado, ruta por ids internos, comprobación contra path traversal y escritura atómica; SHA-256 y tamaño real; límite de tamaño configurable con estado `ERROR` y motivo; uso de `partId` estable e idempotencia; aislamiento de fallos por adjunto con reintento; endpoint `POST /api/v1/mailbox/attachments/{id}/download` con roles/alcance, `Content-Disposition` seguro, MIME guardado, timeout y errores `504`/`409`; concurrencia sin doble descarga ni ficheros parciales; retención configurable con purga de ficheros; re-descarga de adjuntos `PURGED`/no descargados cuando se necesiten; logs sin contenido y auditoría de descargas por usuario; pruebas, OpenAPI, catálogos de error/auditoría, README y configuración.

Excluido: ejecución de procesadores de filtros (`HIST-023`), frontend y cualquier operación que modifique, mueva, etiquete o marque correos en Gmail.

## Situación actual · Análisis (L)

- `V9__create_mail_sync_tables.sql` ya define `mail_attachment` con `part_id`, `gmail_attachment_id` (informativo), `filename`, `mime_type`, `size_bytes`, `sha256`, `local_path`, `status` (`NOT_DOWNLOADED`, `DOWNLOADED`, `PURGED`, `ERROR`) y `downloaded_at`. Todos los adjuntos sincronizados nacen `NOT_DOWNLOADED` con `part_id` obligatorio (HIST-020).
- `MailboxGateway.downloadAttachment(accessToken, messageId, partId)` y `GmailMailboxGateway` ya descargan el binario desde Gmail usando `partId` y solo hacen `GET`; `MailAttachment` contiene `filename`, `mimeType` y `content`. `MailSyncService` ya descifra refresh tokens y refresca access tokens con `TokenCipher`/`GoogleOAuthPort`.
- `mailfilters.domain.service.MailMatcher` es el único componente de coincidencia (`matches` y `findMatches` paginado), reutilizable por HIST-022. `MailFilterRepository` aún no expone consulta de filtros activos por cuenta; `mail_filter.active` y `deleted` ya existen y `mail_filter.created_at` está disponible.
- `shared.scheduling.SchedulingConfiguration` aporta `LockProvider` ShedLock JDBC sobre PostgreSQL; `MailSyncLockAdapter` es el patrón de bloqueo por cuenta y `LogRetentionScheduler` el patrón de `@SchedulerLock` para tareas globales. `MailboxConfiguration` y `MailFiltersConfiguration` hacen el wiring manual; ArchUnit acota dependencias (`mailfilters.application` ya admite `mailbox.domain`).
- La autorización (`authorizeModule`, `requireScopeAvailable`, `requireElementInScope`, `requireWrite`) usa orden sesión 401 → módulo/alcance 404 → escritura 403; `READER`/`ADMIN` permiten lectura. Los controladores traducen excepciones a `ErrorCode` y `GlobalExceptionHandler` centraliza errores.
- No existe aún: columna de motivo de error, almacenamiento de ficheros, locks por adjunto, descarga programada por filtros, endpoint de descarga, retención de adjuntos ni acción de auditoría `MAIL_ATTACHMENT_DOWNLOADED`. Los tests de integración usan PostgreSQL efímero (`PostgresTestSupport`, daemon `dind`).

## Solución (Completo)

### 1. Datos y migración (`V11__add_mail_attachment_download_fields.sql`)

```sql
ALTER TABLE mail_attachment
    ADD COLUMN error_reason VARCHAR(500);

CREATE INDEX ix_mail_attachment_status_downloaded_at
    ON mail_attachment (status, downloaded_at);
```

- `error_reason` queda nula al crear/descargar correctamente y contiene un código/motivo breve sin contenido del adjunto cuando `status = ERROR` (por ejemplo `GMAIL_DOWNLOAD_FAILED`, `GMAIL_AUTH_REJECTED`, `TOKEN_UNAVAILABLE`, `SIZE_LIMIT_EXCEEDED`, `STORAGE_FAILED`, `DOWNLOAD_TIMEOUT`, `DOWNLOAD_CANCELLED`).
- No se crean tablas nuevas. `local_path` guarda la **ruta relativa** al directorio base, derivada de ids internos (`<accountId>/<messageId>/<attachmentId>/<nombre-saneado>`), nunca una ruta absoluta. `downloaded_at` se actualiza al completar una descarga y se conserva en la purga; `sha256`, `size_bytes`, `filename`, `mime_type` y `downloaded_at` se conservan al pasar a `PURGED` (se anula `local_path`). `size_bytes` pasa a ser el tamaño real del fichero descargado.
- Actualizar `FlywayMigrationsIntegrationTest` para V11 (columna `error_reason`, índice y check de estados existente).

### 2. Dominio y puertos (`mailbox.domain` y `mailfilters.domain`)

- `mailbox.domain.model` (Java puro):
  - Ampliar `MailAttachmentRecord` con `String errorReason` (nulo o ≤500) y métodos/factorías de transición (`withDownloaded(localPath, sha256, sizeBytes, downloadedAt)`, `withError(reason)`, `withPurged()`), manteniendo invariantes de `partId`, tamaño y estado. `toString` sigue sin incluir contenido, nombre ni ruta.
  - `MailAttachmentSettings(long maxSizeBytes, Duration downloadTimeout, int retentionDays)` validado al construir (`maxSizeBytes > 0`, `downloadTimeout > 0`, `retentionDays > 0`), con `from(...)` y fallo de arranque nombrando la propiedad sin mostrar valores.
  - `MailAttachmentContent(Long attachmentId, String filename, String mimeType, byte[] content, long sizeBytes)` como resultado de descarga/lectura para la API (sin `localPath` ni ids de Gmail), con copia defensiva o contrato inmutable del contenido.
  - Excepciones: `MailAttachmentNotFoundException` (404), `MailAccountNotAvailableException` (409), `MailAttachmentDownloadTimeoutException` (504) y `MailAttachmentDownloadException` (fallo interno de descarga/almacenamiento).
- Puertos de salida nuevos en `mailbox.domain.port.out`:
  - `MailAttachmentRepository`: `Optional<MailAttachmentRecord> findAttachmentById(Long id)`, `MailAttachmentRecord saveAttachment(MailAttachmentRecord attachment)` y `List<MailAttachmentRecord> findPurgeable(Instant cutoff, int limit)` (orden estable por id; `status = DOWNLOADED` y `downloadedAt <= cutoff`).
  - `MailAttachmentStoragePort`: `String store(Long accountId, Long messageId, Long attachmentId, String filename, byte[] content)` (devuelve ruta relativa), `boolean exists(String relativePath)`, `byte[] read(String relativePath)`, `void delete(String relativePath)`. El adaptador de infraestructura resuelve el directorio base y aplica las comprobaciones de seguridad.
  - `MailAttachmentLockPort`: `Optional<MailAttachmentLock> tryLockAccount(Long accountId)`, `Optional<MailAttachmentLock> tryLockAttachment(Long attachmentId)`; `MailAttachmentLock` con `close()` idempotente (mismo patrón que `MailSyncLock`).
  - `MailAttachmentDownloadOutcome` (enum o record existente): `DOWNLOADED`, `SKIPPED`/`IN_PROGRESS`, `ERROR` para el uso programado.
- Puertos de entrada:
  - `MailAttachmentDownloadUseCase`: `MailAttachmentContent downloadForUser(String actorEmail, Long attachmentId)` y `MailAttachmentDownloadOutcome downloadIfNeeded(Long attachmentId)`.
  - `MailAttachmentRetentionUseCase`: `int purgeExpired()`.
  - `MailMessageRepository` mantiene `findById` y `findAttachmentsByMessageId` (ya existentes); `MailFilterRepository` (mailfilters) añade `List<MailFilter> findActiveByAccountId(Long accountId)` (activos y no eliminados).
  - `mailfilters.domain.port.in.MailAttachmentAutoDownloadUseCase { int downloadPendingMatches(); }`.
- `MailAttachmentRecord`, `MailFilterRepository` y añadidos de dominio son Java puro; no se introducen anotaciones Spring/JPA en dominio.

### 3. Servicios de aplicación

- **Token de acceso reutilizable**: extraer de `MailSyncService` un componente Java puro de aplicación (`MailboxAccessTokenProvider` o equivalente) que, a partir de una `MailAccount`, descifra el refresh token y obtiene un access token con `GoogleOAuthPort`, exponiendo resultados/errores tipados (`TOKEN_UNAVAILABLE`, `AUTH_REJECTED`, `REFRESH_FAILED`). `MailSyncService` lo reutiliza conservando su comportamiento actual (fallo de token/refresh → `FAILED`; `GoogleAuthRejectedException` → cuenta `ERROR` con `MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED`) para no duplicar lógica.
- **`MailAttachmentDownloadService`** (implementa ambos puertos de entrada de descarga; Java puro):
  - `downloadForUser(actorEmail, attachmentId)`:
    1. `authorizeModule(actorEmail, "mailbox")` y `requireScopeAvailable` (401/404), carga adjunto → mensaje → cuenta y `requireElementInScope(context, account.groupId())` (404 si no existe o fuera de alcance). Cualquier rol distinto de `NO_ACCESS` (READER o ADMIN) puede leer; no se exige `requireWrite`.
    2. Si `status = DOWNLOADED` y el fichero existe en disco de forma segura, se lee localmente y se sirve sin consultar Gmail ni exigir cuenta `CONNECTED`.
    3. Si falta el fichero o el estado es `NOT_DOWNLOADED`, `PURGED` o `ERROR`, se requiere recuperar de Gmail. Solo entonces, si la cuenta no está `CONNECTED`, se lanza `MailAccountNotAvailableException` (409 `MAIL_ACCOUNT_NOT_AVAILABLE`).
    4. Adquiere el lock por adjunto (`tryLockAttachment`) esperando como máximo el timeout configurable (sondeo corto); si durante la espera otro proceso deja el fichero `DOWNLOADED` y disponible, se sirve sin descargar dos veces. Si vence el plazo sin conseguirlo, lanza `MailAttachmentDownloadTimeoutException` (504).
    5. Ejecuta la descarga remota en un ejecutor acotado (`attachment-download-`, pool pequeño y cola limitada) y espera con `Future.get(downloadTimeout)` (por defecto 30 s). Al agotarse, cancela la tarea con un token de cancelación propio, marca el adjunto `ERROR` con motivo `DOWNLOAD_TIMEOUT` si no llegó a completarse, limpia temporales y lanza `MailAttachmentDownloadTimeoutException`; el adjunto queda reintentable. La tarea comprueba la cancelación antes de renombrar el temporal y antes de guardar en BBDD.
    6. Descarga con `MailboxGateway.downloadAttachment(accessToken, gmailMessageId, record.partId())` usando siempre el `partId` guardado (nunca el `gmailAttachmentId`). Comprueba que el contenido no supera `maxSizeBytes`: si lo supera, no escribe fichero y persiste `ERROR` con `SIZE_LIMIT_EXCEEDED`. Si es correcto, calcula SHA-256, guarda el binario con `MailAttachmentStoragePort.store(...)`, y persiste `DOWNLOADED` con `localPath`, `sha256`, `sizeBytes = content.length`, `downloadedAt = clock.instant()`, `errorReason = null`. Un fallo de Gmail/almacenamiento deja `ERROR` con código de motivo (sin contenido) y no relanza contenido ni mensajes sensibles.
    7. Tras servir el contenido (local o remoto) registra auditoría `MAIL_ATTACHMENT_DOWNLOADED` (actor, entidad `MAIL_ATTACHMENT`, id del adjunto, `group_id` de la cuenta, `new_value` mínimo sin contenido/nombre; tolerante a fallo de auditoría) y logs con ids/estado/motivo/tamaño, nunca bytes, asunto, remitente, nombre ni ruta.
  - `downloadIfNeeded(attachmentId)` para sistema (tarea programada/HIST-023): sin autorización de usuario; carga adjunto/mensaje/cuenta; si cuenta no `CONNECTED` devuelve omitido con log; si ya está `DOWNLOADED` y el fichero existe devuelve omitido; intenta lock por adjunto sin espera (si ocupado, omite y registra); ejecuta el núcleo de descarga y devuelve resultado; cualquier fallo se registra y deja el adjunto en `ERROR`, sin detener el lote.
  - Idempotencia: un adjunto `DOWNLOADED` con fichero existente no se vuelve a descargar; las escrituras usan ruta derivada de ids internos, por lo que reintentar sobrescribe atómicamente el mismo destino.
- **`MailAttachmentRetentionService`** (implementa `MailAttachmentRetentionUseCase`): calcula `cutoff = clock.instant() - retentionDays`; recorre en lotes de hasta 100 los `DOWNLOADED` con `downloadedAt <= cutoff`; por cada uno intenta lock por adjunto (si ocupado lo deja para la siguiente ejecución), borra el fichero de forma segura (si ya no existe también continúa), persiste `PURGED` con `localPath = null` conservando `filename`, `mimeType`, `sizeBytes`, `sha256` y `downloadedAt`, y registra log de purga sin contenido. Un fallo de borrado/guardado se registra y no detiene los demás; si el borrado falla, el adjunto permanece `DOWNLOADED` para reintentar.
- **`MailAttachmentAutoDownloadService`** (en `mailfilters.application`, implementa `MailAttachmentAutoDownloadUseCase`):
  - Itera cuentas `CONNECTED` (`MailAccountRepository.findByStatus`), adquiere el lock por cuenta (`tryLockAccount`; si ocupado omite y registra) y consulta los filtros activos con `MailFilterRepository.findActiveByAccountId`.
  - Reutiliza `MailMatcher.findMatches(filter, page, batch)` paginando los correos coincidentes de cada filtro activo. Por cada correo coincidente, carga sus adjuntos (`MailMessageRepository.findAttachmentsByMessageId`) y, para los estados `NOT_DOWNLOADED`, `ERROR` y `PURGED` (deduplicando ids de adjunto entre filtros de la misma cuenta), invoca `MailAttachmentDownloadUseCase.downloadIfNeeded(attachmentId)`. No procesa adjuntos `DOWNLOADED` ni correos que no coincidan con ningún filtro activo ("sin tocar el resto").
  - Un fallo en un adjunto se registra y no detiene los demás; la siguiente ejecución reintenta `ERROR` y los `PURGED` que sigan coincidiendo. La creación de filtro lo deja inactivo (HIST-021), por lo que la descarga de sus coincidencias ocurre en la primera ejecución tras activarlo; no se modifica el estado de otros adjuntos al crear/activar.
  - Registra resumen por cuenta (procesados, fallidos, omitidos) sin contenido de correos ni adjuntos.
- **Schedulers y wiring**:
  - `mailfilters.infrastructure.scheduler.MailAttachmentDownloadScheduler`: `@Scheduled(cron = "${app.mailbox.attachments.download-cron:0 0 5 * * *}", zone = "UTC")`; invoca `downloadPendingMatches()` y registra resultado/fallo sin propagar.
  - `mailbox.infrastructure.scheduler.MailAttachmentRetentionScheduler`: `@Scheduled(cron = "${app.mailbox.attachments.retention-cron:0 30 3 * * *}", zone = "UTC")` y `@SchedulerLock(name = "mail-attachment-retention", lockAtMostFor = "${app.scheduling.mail-attachment-retention.lock-at-most-for:10m}", lockAtLeastFor = "${app.scheduling.mail-attachment-retention.lock-at-least-for:1m}")`.
  - Beans en `MailboxConfiguration`/`MailFiltersConfiguration` (constructor injection): settings, adaptadores de almacenamiento/locks, ejecutor acotado, servicios y schedulers. ArchUnit sigue acotando dominios/aplicación/infraestructura; `mailfilters.application` ya puede depender de `mailbox.domain`.

### 4. Infraestructura y persistencia

- `MailAttachmentJpaEntity`, `MailAttachmentMapper` y `MailAttachmentSpringDataRepository`: mapear `error_reason`; queries `findById`, `saveAndFlush`, `findByStatusAndDownloadedAtLessThanEqualOrderByIdAsc(status, cutoff, Pageable)` (para lotes de retención). `MailAttachmentPersistenceAdapter` implementa `MailAttachmentRepository`.
- `FileSystemMailAttachmentStorage` (infraestructura de `mailbox`): recibe `Path baseDir` normalizado y absoluto (configurable). Sanea el nombre original (sin separadores `/` ni `\`, sin caracteres de control ni `.`/`..`; caracteres no seguros a `_`, recorte de longitud; si queda vacío o reservado usa `attachment-<attachmentId>`), construye ruta relativa con ids internos numéricos y comprueba siempre que la ruta resuelta normalizada queda dentro de `baseDir` (rechaza absolutas, `..`, symlinks que escapen o rutas inválidas → `STORAGE_FAILED`/rechazo seguro). Escribe en un temporal único en el mismo directorio, fuerza cierre y mueve con `ATOMIC_MOVE` + `REPLACE_EXISTING`; ante error o cancelación borra el temporal y nunca deja fichero parcial en el destino. `read`/`delete` validan igualmente la ruta antes de tocar disco. El directorio se crea bajo demanda.
- `MailAttachmentLockAdapter`: usa el `LockProvider` ShedLock existente con prefijos `mail-attachment-account-<accountId>` (per-account, duración `app.scheduling.mail-attachment-download.lock-at-most-for`, por defecto 30m, `lock-at-least-for` 0s) y `mail-attachment-<attachmentId>` (per-attachment, duración derivada del timeout de descarga con margen mínimo de 1m); `close()` idempotente.
- Ejecutor acotado `attachment-download-` (ThreadPoolTaskExecutor con hilos y cola limitados) para las descargas con timeout; se usa también como soporte del `Future` cancelable.
- `MailboxSettings`/nueva configuración de adjuntos: `MailAttachmentSettings` se construye desde propiedades y falla al arrancar si algún valor es inválido sin mostrar valores; el almacenamiento usa `app.mailbox.attachments.base-dir`.

### 5. API REST, errores y auditoría

- `POST /api/v1/mailbox/attachments/{id}/download` en `mailbox.api.MailAttachmentController` (controlador fino):
  - Sin sesión → 401; módulo `mailbox` inaccesible, adjunto/mensaje/cuenta inexistente o fuera de alcance → 404 `RESOURCE_NOT_FOUND`; rol `READER` o `ADMIN` permitido (sin `requireWrite`); CSRF aplica por ser `POST`.
  - Respuesta 200 con `Content-Type` = MIME guardado (si falta o no es parseable, `application/octet-stream`), `Content-Length` real, `X-Content-Type-Options: nosniff` y `Content-Disposition: attachment; filename="<ascii seguro>"; filename*=UTF-8''<percent-encoded>` (sin CR/LF, comillas ni caracteres de control; fallback si el nombre saneado queda vacío). Nunca expone `localPath`, `gmailMessageId`, `gmailAttachmentId` ni motivo interno.
  - Si hay que recuperar de Gmail y la cuenta no está `CONNECTED` → 409 `MAIL_ACCOUNT_NOT_AVAILABLE`; si se supera el timeout → 504 `ATTACHMENT_DOWNLOAD_TIMEOUT` (reintentable); otros fallos de Gmail/almacenamiento se registran y responden 500 `INTERNAL_ERROR` sin detalles.
  - Anotaciones OpenAPI en el código (`@Operation`, `@ApiResponse` 200 binario, 401, 403, 404, 409, 504; esquema `string`/`binary` para el fichero) y DTOs/mappers en `mailbox.api`.
- `ErrorCode`: añadir `MAIL_ACCOUNT_NOT_AVAILABLE(409, ...)` y `ATTACHMENT_DOWNLOAD_TIMEOUT(504, ...)`.
- `AuditActions.MAIL_ATTACHMENT_DOWNLOADED` y `AuditEntityTypes.MAIL_ATTACHMENT`; documentar en `docs/api/audit-actions.md` (entidad `MAIL_ATTACHMENT`, `group_id` = grupo de la cuenta, valores sin contenido ni nombre, operación de descarga por usuario). Las descargas programadas y las purgas solo van al log de aplicación.
- `docs/api/error-codes.md`: documentar los dos códigos nuevos y su significado.

### 6. Configuración y documentación (`dev`)

- `application.yml` (`app.mailbox.attachments.*` y `app.scheduling.*`) con variables de entorno no secretas:
  - `APP_MAILBOX_ATTACHMENTS_BASE_DIR` → `app.mailbox.attachments.base-dir` (por defecto `/data/attachments`; ruta base del volumen persistente).
  - `APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES` → `app.mailbox.attachments.max-size-bytes` (por defecto `26214400`, 25 MiB; `> 0`).
  - `APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT` → `app.mailbox.attachments.download-timeout` (por defecto `30s`; duración positiva).
  - `APP_MAILBOX_ATTACHMENTS_RETENTION_DAYS` → `app.mailbox.attachments.retention-days` (por defecto `30`; entero `> 0`).
  - `APP_MAILBOX_ATTACHMENTS_DOWNLOAD_CRON` → `app.mailbox.attachments.download-cron` (por defecto `0 0 5 * * *` UTC).
  - `APP_MAILBOX_ATTACHMENTS_RETENTION_CRON` → `app.mailbox.attachments.retention-cron` (por defecto `0 30 3 * * *` UTC).
  - `APP_SCHEDULING_MAIL_ATTACHMENT_DOWNLOAD_LOCK_AT_MOST_FOR` / `..._AT_LEAST_FOR` → `app.scheduling.mail-attachment-download.lock-at-most-for` (`30m`) / `lock-at-least-for` (`0s`).
  - `APP_SCHEDULING_MAIL_ATTACHMENT_RETENTION_LOCK_AT_MOST_FOR` / `..._AT_LEAST_FOR` → `app.scheduling.mail-attachment-retention.lock-at-most-for` (`10m`) / `lock-at-least-for` (`1m`).
- `.env.example`: documentar las variables nuevas (sin secretos).
- `backend/README.md`: nueva sección HIST-022 (arquitectura, flujo programado/bajo demanda, almacenamiento y rutas seguras, estados/motivos, timeout, concurrencia, retención, configuración, API, seguridad/logs/auditoría, pruebas), actualizar tablas de variables, APIs, despliegue (volumen persistente) e historial.
- `docs/api/error-codes.md` y `docs/api/audit-actions.md` al día; OpenAPI generado desde el código revisado.

### 7. Pruebas (CA11)

- Unitarias de dominio/settings/servicio/almacenamiento con dobles de Gmail (`MailboxGateway` fake) y disco temporal (`@TempDir`): estado/transiciones, validación de settings, saneado de nombres y rechazo de path traversal (filename y `local_path` manipulados), límite de tamaño → `ERROR` con motivo, SHA-256 y tamaño real, timeout y cancelación, idempotencia, fallo parcial sin detener el resto, reintento de `ERROR`, descarga solo de coincidentes con filtros activos, descarga tras crear+activar filtro sin tocar otros, re-descarga tras purga, concurrencia (dos peticiones mismo adjunto → una sola descarga y sin temporales/ficheros parciales), retención (borra fichero, deja `PURGED`, conserva metadatos, independiente de procesado), alcance/roles y auditoría.
- Persistencia/integración con `PostgresTestSupport` (`dind`): V11, consultas de adjuntos/retención, `findActiveByAccountId`, actualización de metadatos.
- Integración API: endpoint de descarga con autenticación/rol/alcance (401/403/404), 200 con `Content-Disposition` seguro y MIME guardado, 409 cuenta no `CONNECTED`, 504 timeout, auditoría `MAIL_ATTACHMENT_DOWNLOADED`, OpenAPI, y logs sin contenido (capturando logs).
- Ajustar pruebas existentes afectadas por el nuevo campo `errorReason` de `MailAttachmentRecord`; `mvn verify` en `backend/` compila y pasa; JaCoCo genera CSV y cobertura ≥80 % del código nuevo; sin secretos ni contenido sensible en logs/config.

### 8. Despliegue (medidas para `devops`)

- `docker-compose.yml` (y `Dockerfile`/`docker-compose` si hace falta para permisos): añadir volumen persistente `attachments-data:/data/attachments` al servicio `backend` (compatible con `read_only: true`, escribible por uid `10001`), y variables de entorno nuevos con los mismos nombres/valores por defecto que `application.yml`/`.env.example` (`APP_MAILBOX_ATTACHMENTS_*` y bloqueos); no hornear secretos.
- Medidas en `dind` (`DOCKER_HOST=tcp://dind:2375`): versiones/etiquetas de imagen fijadas (sin `latest`), `docker build`/`compose up` correctos, tiempo de arranque, healthcheck sano (`/actuator/health/readiness`), tamaño de imagen, migración V11 aplicada, volumen montado y escritura/lectura real bajo `/data/attachments` por uid `10001`; documentar en la sección Operación del REPORT.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `mail_attachment` (PostgreSQL/Flyway) | `V11`: `error_reason VARCHAR(500)` e índice `(status, downloaded_at)`; `local_path` relativo; estados existentes y transiciones. |
| `mailbox.domain` | `MailAttachmentRecord.errorReason` + transiciones; `MailAttachmentSettings`, `MailAttachmentContent`, excepciones; puertos nuevos de repositorio/almacenamiento/lock/descarga/retención. |
| `mailbox.application` | `MailboxAccessTokenProvider` compartido; `MailAttachmentDownloadService`; `MailAttachmentRetentionService`. |
| `mailbox.infrastructure` | JPA/mapper/adapter de `mail_attachment`; almacenamiento en disco seguro y atómico; lock ShedLock; ejecutor acotado; scheduler de retención; wiring y settings. |
| `mailfilters` | `MailFilterRepository.findActiveByAccountId`; `MailAttachmentAutoDownloadService` y scheduler de descarga programada; wiring. |
| API REST | `POST /api/v1/mailbox/attachments/{id}/download` con respuesta binaria, headers seguros, errores 401/403/404/409/504 y OpenAPI. |
| Errores/auditoría | `ErrorCode.MAIL_ACCOUNT_NOT_AVAILABLE`, `ErrorCode.ATTACHMENT_DOWNLOAD_TIMEOUT`; `AuditActions.MAIL_ATTACHMENT_DOWNLOADED`, `AuditEntityTypes.MAIL_ATTACHMENT`; catálogos `docs/api/*`. |
| Configuración/despliegue | Propiedades `app.mailbox.attachments.*` y `app.scheduling.*`; `.env.example`, README; `docker-compose.yml`/volumen persistente en tarea `devops`. |

## Modo y escalado (cinco condiciones evaluadas)

- API pública: **Sí** — nuevo endpoint `POST /api/v1/mailbox/attachments/{id}/download` y dos códigos de error nuevos.
- Modelo de datos: **Sí** — migración V11 sobre `mail_attachment` (motivo de error e índice de retención).
- Seguridad: **Sí** — rutas/saneado contra path traversal, `Content-Disposition` seguro, control de acceso/alcance, logs sin contenido.
- Más de un módulo: **Sí** — `mailbox`, `mailfilters`, `audit`, configuración compartida y `mailbox.api`.
- Merece ADR: **Sí** — ADR-023 (almacenamiento local en volumen persistente, escritura atómica y coordinación de descargas/retención).

Feature con Modo Completo (no se omite ninguna sección). El orden estándar `dev → devops → verify → review` encaja; `devops` va antes de `verify` para revisar también compose/Dockerfile y secretos.

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-148 | Un adjunto `PURGED` que sigue coincidiendo con un filtro activo se re-descarga en la siguiente ejecución programada, por lo que la retención no impide refrescos periódicos en correos aún filtrados. | Media | Solo se re-descarga si coincide con filtro activo, bajo lock y con límite de tamaño; se registra y se puede ajustar retención/configuración; aceptado por CA9. |
| RSK-149 | Un timeout en descarga bajo demanda puede dejar la llamada a Gmail en curso en segundo plano. | Media | Token de cancelación comprobado antes de renombrar/guardar, borrado de temporales, lock por adjunto con duración acotada y timeout configurable. |
| RSK-150 | El volumen persistente puede no estar montado o no ser escribible por uid `10001`. | Media | Verificación de escritura/lectura real y arranque/health en `dind` por `devops`; fallo de almacenamiento controlado a `ERROR` con log, sin tumbar la aplicación. |
| RSK-151 | Adjuntos grandes consumen memoria hasta el límite configurable. | Media | Límite máximo configurable (25 MiB por defecto), rechazo a `ERROR` `SIZE_LIMIT_EXCEEDED` y pruebas de límite; el rendimiento es informativo. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | Migración `V11` (`error_reason`, índice de retención) y actualización de `FlywayMigrationsIntegrationTest`. | Backend | 1 |
| 2 | Dominio `mailbox`: `MailAttachmentRecord.errorReason` y transiciones, `MailAttachmentSettings`, `MailAttachmentContent`, excepciones y puertos nuevos (repositorio, almacenamiento, lock, casos de uso); pruebas unitarias y ajuste de tests existentes. | Backend | 1 |
| 3 | Persistencia de adjuntos: entidad/mapper/repositorio Spring Data y `MailAttachmentPersistenceAdapter`; pruebas de persistencia y mapeo. | Backend | 1 |
| 4 | `MailFilterRepository.findActiveByAccountId` y su adaptador/consultas; reglas ArchUnit si aplican; pruebas de persistencia de filtros. | Backend | 1 |
| 5 | Infraestructura de descarga en `mailbox`: `FileSystemMailAttachmentStorage` seguro y atómico, `MailAttachmentLockAdapter`, ejecutor acotado, settings/configuración y wiring. | Backend | 2 |
| 6 | Aplicación: extraer `MailboxAccessTokenProvider` reutilizable, `MailAttachmentDownloadService` (bajo demanda/sistema, timeout, lock, tamaño, auditoría/logs) y `MailAttachmentRetentionService`; pruebas unitarias de servicios. | Backend | 2 |
| 7 | Descarga programada en `mailfilters`: `MailAttachmentAutoDownloadService` (filtros activos, `MailMatcher`, estados `NOT_DOWNLOADED`/`ERROR`/`PURGED`, lock por cuenta, aislamiento de fallos) y `MailAttachmentDownloadScheduler`/`MailAttachmentRetentionScheduler`. | Backend | 2 |
| 8 | API REST `POST /api/v1/mailbox/attachments/{id}/download` (controlador, mappers, headers seguros, OpenAPI), `ErrorCode` nuevos, `AuditActions`/`AuditEntityTypes`. | Backend | 2 |
| 9 | Configuración y documentación `dev`: `application.yml`, `.env.example`, README (HIST-022, variables, API, despliegue, historial), `docs/api/error-codes.md` y `docs/api/audit-actions.md`. | Backend | 2 |
| 10 | Pruebas de integración API/persistencia/scheduler (Gmail fake y disco temporal), concurrencia, timeout, path traversal, límite de tamaño, retención, roles/alcance y auditoría; cobertura JaCoCo ≥80 % del código nuevo. | Backend | 3 |
| 11 | Revisión final de OpenAPI generado y alineación de documentación (README, catálogos, arranque/consistencia) y ajuste de pruebas existentes. | Backend | 3 |
| 12 | `docker-compose.yml`/`Dockerfile` (si requiere permisos del volumen): volumen persistente `/data/attachments`, variables de entorno de la imagen y verificación de despliegue en `dind` (medidas de la sección 8); sección Operación del REPORT. | Backend | devops |

Etapas: dev ✔ · devops: Sí (Feature y cambios de compose/Dockerfile/volumen/variables) · verify ✔ · review ✔.

## Trazabilidad

Origen `docs/backlog/HIST-022.md` → este DESIGN-022 / ADR-023 → implementación `mailbox` + `mailfilters` + `mailbox.api` + migración `V11` → pruebas (sección 7) → `REPORT-022.md` → PR.
