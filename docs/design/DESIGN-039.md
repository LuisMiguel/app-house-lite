# DESIGN-039

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Corregir la detección de adjuntos en la sincronización de Gmail (`format=full` y parte raíz) y reconciliar automáticamente los correos ya guardados una vez por cuenta. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | `GmailMailboxGateway`, `MailSyncService`, `MailSyncState` y su persistencia, nueva migración `V14` (columna nullable `attachments_reconciled_at` en `mail_sync_state`) y métodos de reconciliación en `MailMessageRepository`; pruebas y `backend/README.md`. Sin cambios de API, OpenAPI ni frontend. |
| **Riesgos que aceptas** | RSK-243 (Media): `format=full` triplica la cuota de Gmail por mensaje. RSK-244 (Media): la reconciliación se reintenta en cada sync si hay fallos parciales. RSK-245 (Baja): partId sintético `root` para adjuntos en la parte raíz. |
| **Te señalo** | Se cumple una condición de escalado (cambio de modelo de datos: nueva columna), por lo que el Bugfix pasa a **Modo Completo**. Sin ADR, sin dependencias nuevas, sin cambios de configuración ni despliegue (`devops` no aplica). |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Aprobado · Responsable: persona usuaria (aprobación G1) · 2026-12-30 · resultado: aprobado |

## Metadatos (L)

Origen: `docs/backlog/HIST-039.md` · Loop: Bugfix (escalado a Completo) · Modo: Completo · PR: pendiente (se abre tras el primer commit de `dev`) · ADR: ninguno · Fecha: 2026-12-30

## Alcance (L)

Incluido: consulta de Gmail con `format=full` en la sincronización; detección de adjuntos anidados y en la parte raíz; `has_attachments` coherente con las filas de adjunto; migración Flyway con `attachments_reconciled_at` nullable en `mail_sync_state`; reconciliación automática una vez por cuenta de correos existentes con `has_attachments=false` y sin adjuntos; conservación de adjuntos y estados existentes; pruebas unitarias, de persistencia y de integración; actualizar `backend/README.md`. · Excluido: cambios en frontend, contratos API/OpenAPI, filtros, descarga, retención o sincronización incremental; nuevos endpoints; modificar correos en Gmail; guardar cuerpos; cambiar cualquier otra tabla o restricción.

## Situación actual · Causa raíz (L)

`GmailMailboxGateway.listMessages` consulta cada mensaje con `format=metadata` + `metadataHeaders` (`metadataUri`). Con ese formato Gmail devuelve cabeceras pero no el árbol `payload.parts`, por lo que `hasAttachments(payload)` es `false` y `mapParts(payload)` devuelve vacío. `MailSyncService` guarda entonces `has_attachments=false` y no crea filas en `mail_attachment`; el detalle muestra «Sin adjuntos». Las pruebas no lo detectaron porque `GmailMailboxGatewayTest.metadataJson()` incluía `parts` en una respuesta `metadata` que Gmail no devuelve. Además, `mapParts` solo mapea `payload.parts` y nunca la propia parte raíz, de modo que un adjunto en la raíz del payload tampoco se detectaría aunque se pidiera el formato completo.

Reproducción: conectar una cuenta Gmail con correos con adjuntos; lanzar sincronización manual o esperar la programada; abrir el detalle: siempre «Sin adjuntos» y `mail_message.has_attachments=false` sin filas en `mail_attachment`. Evidencia: `GmailMailboxGateway.listMessages()` (líneas 43-71), `metadataUri()` (149-161), `mapParts()` (206-213), `hasAttachments()` (228-244) y `MailSyncService.extractAttachments()`/`toRecord()` (365-428).

## Solución (Completo)

### 1. Migración `V14__add_mail_sync_state_attachments_reconciled_at.sql`

```sql
ALTER TABLE mail_sync_state
    ADD COLUMN attachments_reconciled_at TIMESTAMPTZ;
```

- Columna nullable, sin valor por defecto ni índice; no se modifica ninguna otra tabla ni restricción. `ddl-auto=validate` sigue pasando.
- Actualizar `FlywayMigrationsIntegrationTest` con el caso V14 (columna `timestamp with time zone`, nullable, única modificación).

### 2. Dominio y persistencia del estado de sincronización

- `MailSyncState` añade `Instant attachmentsReconciledAt` (nullable). Se conserva el constructor de 5 argumentos delegando con `attachmentsReconciledAt=null` para no romper llamadas existentes. Métodos explícitos: `withOutcome(watermark, lastSyncAt, result, newMessagesCount)` que **preserva** `attachmentsReconciledAt`, y `withAttachmentsReconciledAt(Instant)`; `toString` no añade datos sensibles.
- `MailSyncStateJpaEntity`, `MailSyncStateMapper` y `MailSyncStatePersistenceAdapter` mapean la nueva columna. Cualquier guardado posterior (éxito o `FAILED`) debe conservar la marca previa; `saveFailedState` la recibe de `previousState`.

### 3. Adaptador de Gmail (`GmailMailboxGateway`)

- `listMessages`: por cada id, petición `GET /users/me/messages/{id}?format=full` (reutiliza `fullMessageUri`, sin `metadataHeaders`); de la respuesta se extraen `payload.headers` (Subject/From/To), `internalDate`, `snippet`, `hasAttachments` y el árbol de partes. No se descarga ningún binario de adjunto y solo se usan `GET`.
- `mapParts`/`toMessage`: si la propia raíz (`payload`) es un adjunto (tiene `filename` o `body.attachmentId`), se incluye como parte; si su `partId` está vacío se usa el valor reservado `"root"`. Si la raíz no es adjunto se mantiene el mapeo actual de `payload.parts`. Los hijos anidados se siguen mapeando recursivamente.
- `hasAttachments` sigue siendo recursivo e incluye la raíz.
- `findPart`: resuelve el partId reservado `"root"` al `payload` raíz, para que `downloadAttachment` pueda descargar adjuntos de la parte raíz sin modificar `MailAttachmentDownloadService` ni el endpoint de descarga.

### 4. Sincronización y reconciliación (`MailSyncService`)

- **Correos nuevos**: se extraen los adjuntos del árbol de partes (incluida la raíz); `hasAttachments` se deriva de que la lista extraída no esté vacía, de modo que `has_attachments=true` siempre tiene filas `NOT_DOWNLOADED` y `false` no tiene filas.
- **Reconciliación automática**: si el estado previo no tiene `attachments_reconciled_at` (o la cuenta aún no tiene estado), tras obtener el token y listar correctamente, y con independencia de fallos parciales de correos nuevos:
  1. Se consultan los mensajes de la cuenta con `has_attachments=false` y sin filas en `mail_attachment`, ordenados por `id` con paginación por keyset (lotes de 100).
  2. Para cada uno se invoca `mailboxGateway.getMessage(accessToken, gmailMessageId)` (`format=full`) y se extraen sus adjuntos.
  3. Si hay adjuntos, se actualiza `has_attachments=true` e insertan solo los adjuntos que falten por `(message_id, part_id)`. Si no hay, no se crean filas y el correo cuenta como revisado. Los adjuntos existentes no se tocan: conservan estado, `sha256`, `local_path`, `downloaded_at` y `error_reason`.
  4. Un fallo por mensaje se registra con `accountId`, `gmailMessageId` y clase de excepción (sin asunto, remitente, snippet, cuerpo ni adjunto) y no detiene el resto.
  5. La marca `attachments_reconciled_at=now` solo se guarda si se revisaron todos los mensajes candidatos sin fallos (incluido el caso de cero candidatos); con cualquier fallo queda nula para reintentar en el siguiente sync. La marca de agua no se altera por la reconciliación; `result` se sigue calculando por los fallos de correos nuevos. Si falla token o listado, la marca previa se conserva tal cual.
- La reconciliación es idempotente: una vez marcada no se repite; si se ejecutara de nuevo, la inserción por `(message_id, part_id)` omite lo existente.

### 5. Repositorio de mensajes

- `MailMessageRepository` añade:
  - `List<MailMessageRecord> findReconciliationCandidates(Long accountId, Long afterId, int limit)`: mensajes con `has_attachments=false` y `NOT EXISTS` adjunto, orden `id ASC`.
  - `boolean reconcileMessageAttachments(Long messageId, boolean hasAttachments, List<MailAttachmentRecord> attachments)`: transaccional; actualiza `has_attachments` y persiste solo los `part_id` ausentes, nunca modifica filas existentes.
- Implementación en `MailMessagePersistenceAdapter` con consulta/derivación JPA y `MailAttachmentSpringDataRepository`; sin entidades JPA fuera de infraestructura.

### 6. Contratos, frontend y documentación

- Sin cambios en controladores, DTOs, OpenAPI, roles, alcance, configuración, Docker ni variables de entorno. El detalle ya devuelve los adjuntos persistidos, por lo que el frontend no cambia.
- `backend/README.md`: documentar detección con `format=full` (incluida la parte raíz), la reconciliación automática y la marca `attachments_reconciled_at`, la tabla `mail_sync_state`, pruebas y notas de cuota/logs sin contenido.

### 7. Pruebas

- **Gateway (CA9)**: regresión que falla sin el arreglo (respuesta `metadata` sin `parts` y petición `format=full`), adjunto anidado y adjunto en la parte raíz con partId `root`, y resolución de `root` en descarga.
- **Servicio**: sincronización con adjuntos y sin adjuntos (`has_attachments` y filas), reconciliación de correos existentes, idempotencia (marca presente no repite; no duplica), conservación de adjuntos existentes y de sus estados, fallo parcial que deja la marca nula sin bloquear el resto, conservación de la marca en sincronizaciones posteriores y fallidas, logs redactados.
- **Persistencia/migración**: candidatos de reconciliación (excluye `has_attachments=true` y los que ya tienen adjuntos), inserción de faltantes preservando existentes, unicidad `(message_id, part_id)`, persistencia de `attachments_reconciled_at` y caso V14 en `FlywayMigrationsIntegrationTest`.
- **Integración**: sincronización manual guarda adjunto y el detalle lo expone; cuenta con correo antiguo sin adjuntos y estado sin marca se reconcilia en la siguiente sincronización; fallo de reconciliación no marca y reintenta.
- Actualizar las pruebas existentes afectadas (`GmailMailboxGatewayTest`, `MailSyncServiceTest`, `MailSyncDomainModelTest`, `MailSyncStatePersistenceIntegrationTest`, `MailSyncApiIntegrationTest`).

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `backend/src/main/resources/db/migration/V14__add_mail_sync_state_attachments_reconciled_at.sql` | Nueva columna nullable `attachments_reconciled_at` en `mail_sync_state`. |
| `backend/src/main/java/com/apphouse/mailbox/domain/model/MailSyncState.java` | Campo `attachmentsReconciledAt`, constructor compatible y métodos de transición. |
| `backend/src/main/java/com/apphouse/mailbox/infrastructure/persistence/MailSyncState*` | Entidad, mapper y adaptador actualizados. |
| `backend/src/main/java/com/apphouse/mailbox/infrastructure/google/GmailMailboxGateway.java` | `format=full` en listado, parte raíz con partId `root` y resolución en `findPart`. |
| `backend/src/main/java/com/apphouse/mailbox/domain/port/out/MailMessageRepository.java` y `MailMessagePersistenceAdapter.java` | Candidatos de reconciliación y escritura idempotente de adjuntos faltantes. |
| `backend/src/main/java/com/apphouse/mailbox/application/service/MailSyncService.java` | `hasAttachments` derivado y flujo de reconciliación con marca por cuenta. |
| `backend/src/test/java/com/apphouse/mailbox/**` y `migration/FlywayMigrationsIntegrationTest.java` | Pruebas nuevas y actualización de existentes. |
| `backend/README.md` | Documentación de detección de adjuntos y reconciliación. |

APIs: sin cambios · Frontend: sin cambios · Configuración/Docker: sin cambios.

## Escalado (L, Bugfix/Refactor)

API pública: **No** · Modelo de datos: **Sí** (columna nullable `attachments_reconciled_at` en `mail_sync_state`; por esta condición el Bugfix escala a **Modo Completo**) · Seguridad: **No** (sin endpoints nuevos; se mantienen logs sin contenido y solo `GET` a Gmail) · Más de un módulo: **No** (solo `mailbox`; no se tocan otros módulos de negocio) · Merece ADR: **No** (mecanismo acotado sobre el diseño existente de HIST-020/022).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-243 | `format=full` consume el triple de cuota de Gmail por mensaje (60 frente a 20 unidades) en cada sincronización. | Media | Requerido por CA2; paginación de 500, fecha de inicio configurable y reconciliación única por cuenta mediante marca; se documenta el impacto en README. |
| RSK-244 | Si la reconciliación falla parcialmente, cada sincronización posterior vuelve a consultar todos los correos sin adjuntos, con coste adicional. | Media | Fallo aislado por mensaje, lotes con keyset, marca solo al completar todo y registro de contadores; se resuelve en el siguiente sync correcto. |
| RSK-245 | El partId sintético `root` podría colisionar con partIds reales o impedir la descarga de la parte raíz. | Baja | Gmail usa partIds numéricos con puntos; se reserva `root` de forma explícita, `findPart` lo resuelve y hay pruebas de gateway y descarga. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | Migración `V14`; `MailSyncState` con `attachmentsReconciledAt`; entidad/mapper/adaptador; métodos y adaptador de reconciliación en `MailMessageRepository`; pruebas de migración y persistencia. | Backend | 1 |
| 2 | `GmailMailboxGateway`: `format=full` en `listMessages`, mapeo de adjunto en parte raíz con partId `root` y resolución en `findPart`; pruebas de gateway (regresión, anidado, raíz). | Backend | 1 |
| 3 | `MailSyncService`: `hasAttachments` derivado, reconciliación automática con marca por cuenta, conservación de marca/adjuntos y logs redactados; pruebas unitarias de servicio. | Backend | 2 |
| 4 | Pruebas de integración de sincronización manual, detalle y reconciliación; ajuste de pruebas existentes y actualización de `backend/README.md`. | Backend | 2 |

Etapas: dev ✔ · devops: No (sin cambios de configuración, Docker, scripts, dependencias ni variables de entorno; la migración Flyway es código) · verify ✔ · review ✔.
