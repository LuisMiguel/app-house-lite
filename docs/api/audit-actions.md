# Catálogo de acciones de auditoría

Catálogo de los códigos estables que se registran en `audit_log` y se exponen en
`GET /api/v1/audit-logs` (filtro `action`). El puerto de dominio `AuditLogRecorder`
(`audit.domain.port.out`) acepta cualquier código que cumpla `^[A-Z][A-Z0-9_]{0,63}$`, de modo
que las historias posteriores añaden acciones nuevas sin cambiar el esquema ni migrar la base
de datos.

## Códigos iniciales (HIST-016)

| Código (`action`) | Entidad (`entity_type`) | Operación administrativa | `previous_value` | `new_value` |
|---|---|---|---|---|
| `USER_APPROVED` | `USER` | Aprobar usuario | `{status: "PENDING"}` | `{status: "APPROVED", groupId, roles}` |
| `USER_REJECTED` | `USER` | Rechazar usuario | `{status: "PENDING"}` | `{status: "REJECTED"}` |
| `USER_REOPENED` | `USER` | Reabrir usuario | `{status: "REJECTED"}` | `{status: "PENDING"}` |
| `USER_DISABLED` | `USER` | Deshabilitar usuario | `{status: "APPROVED"}` | `{status: "DISABLED"}` |
| `USER_ENABLED` | `USER` | Rehabilitar usuario | `{status: "DISABLED"}` | `{status: "APPROVED"}` |
| `USER_UPDATED` | `USER` | Editar datos del usuario | `{firstName, lastName}` | `{firstName, lastName}` |
| `USER_GROUP_CHANGED` | `USER` | Cambiar grupo del usuario | `{groupId}` | `{groupId}` |
| `USER_ROLE_CHANGED` | `USER` | Cambiar rol en un módulo | `{moduleCode, role}` | `{moduleCode, role}` |
| `GROUP_CREATED` | `GROUP` | Crear grupo | `null` | `{name, description, parentId}` |
| `GROUP_UPDATED` | `GROUP` | Modificar grupo | `{name, description}` | `{name, description}` |
| `GROUP_MOVED` | `GROUP` | Mover grupo | `{parentId}` | `{parentId}` |
| `GROUP_DELETED` | `GROUP` | Eliminar grupo | `{name, description, parentId}` | `null` |
| `MODULE_UPDATED` | `MODULE` | Editar módulo | `{name, description, active}` | `{name, description, active}` |
| `MAIL_ACCOUNT_CREATED` | `MAIL_ACCOUNT` | Crear cuenta de correo | `null` | `{name, groupId, status}` |
| `MAIL_ACCOUNT_UPDATED` | `MAIL_ACCOUNT` | Modificar nombre/estado de la cuenta | `{name, status}` | `{name, status}` |
| `MAIL_ACCOUNT_CONNECTED` | `MAIL_ACCOUNT` | Conectar o reconectar la cuenta por OAuth2 | `{status}` | `{status}` |
| `MAIL_ACCOUNT_ERROR` | `MAIL_ACCOUNT` | Error o denegación en el flujo OAuth2 | `{status}` (si existe la cuenta) | `{status, reason}` (sin `status` si la cuenta no existe) |
| `MAIL_ACCOUNT_DELETED` | `MAIL_ACCOUNT` | Eliminar cuenta de correo | `{name, groupId, status}` | `null` |
| `MAIL_FILTER_CREATED` | `MAIL_FILTER` | Crear filtro de correo | `null` | `{name, accountId, processorCode, hasProcessorPassword, periodicityMinutes, active, criteria}` |
| `MAIL_FILTER_UPDATED` | `MAIL_FILTER` | Modificar filtro de correo | `{name, accountId, processorCode, hasProcessorPassword, periodicityMinutes, active, criteria}` | `{name, accountId, processorCode, hasProcessorPassword, periodicityMinutes, active, criteria}` |
| `MAIL_FILTER_ACTIVATED` | `MAIL_FILTER` | Activar filtro de correo | `{name, accountId, processorCode, hasProcessorPassword, periodicityMinutes, active, criteria}` | `{name, accountId, processorCode, hasProcessorPassword, periodicityMinutes, active, criteria}` |
| `MAIL_FILTER_DEACTIVATED` | `MAIL_FILTER` | Desactivar filtro de correo | `{name, accountId, processorCode, hasProcessorPassword, periodicityMinutes, active, criteria}` | `{name, accountId, processorCode, hasProcessorPassword, periodicityMinutes, active, criteria}` |
| `MAIL_FILTER_DELETED` | `MAIL_FILTER` | Eliminar filtro de correo | `{name, accountId, processorCode, hasProcessorPassword, periodicityMinutes, active, criteria}` | `null` (borrado físico) o `{deleted: true, active: false}` (borrado lógico con histórico) |
| `MAIL_FILTER_RUN_MANUAL` | `MAIL_FILTER` | Lanzar una ejecución manual de un filtro de correo | `null` | `{runId, trigger: "MANUAL", startedAt}` |
| `MAIL_FILTER_REPROCESSED` | `MAIL_FILTER` | Reprocesar ejecuciones de un filtro de correo | `null` | `{scope, affected, runId}` (`scope` = `FAILED`, `ALL` o `SINGLE`; con `SINGLE` incluye `messageId`) |
| `MAIL_ATTACHMENT_DOWNLOADED` | `MAIL_ATTACHMENT` | Descargar bajo demanda un adjunto de correo | `null` | `{status: "DOWNLOADED", sizeBytes}` (sin contenido ni nombre) |

Notas de los valores de `mailbox`:

- Nunca se incluyen email, token (ni cifrado) ni contenido de correos.
- `reason` es uno de `MAIL_ACCOUNT_EMAIL_DUPLICATED`, `MAIL_ACCOUNT_EMAIL_MISMATCH`,
  `MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED`, `MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR` o `USER_DENIED`.
- `MAIL_ATTACHMENT_DOWNLOADED` se emite solo en descargas bajo demanda de usuario; las descargas
  programadas y las purgas de retención únicamente van al log de aplicación. El `new_value` no
  incluye contenido, nombre de fichero, ruta local ni ids de Gmail; `entity_id` es el id interno del
  adjunto. Las descargas locales desde disco también se auditan.

Notas de los valores de `mailfilters`:

- `criteria` es el objeto JSON de criterios con la misma forma que expone la API
  (`sender`, `subject`, `hasAttachment`, `attachment`, `receivedFrom`); nunca incluye contenido de
  correos, asunto, remitente ni adjuntos concretos.
- `hasProcessorPassword` es un booleano (HIST-040) que indica si el filtro tiene contraseña de
  procesador configurada. Los snapshots nunca incluyen la contraseña en claro ni su valor cifrado
  (`processor_password_encrypted`); sustituirla o eliminarla solo se refleja en el booleano.
- Activar o desactivar un filtro ya en ese estado no genera entrada de auditoría.
- En `MAIL_FILTER_DELETED` con histórico de procesado (borrado lógico) `new_value` se reduce a
  `{deleted: true, active: false}`.
- `MAIL_FILTER_RUN_MANUAL` se emite al encolar un run manual con el actor y `startedAt` en
  ISO-8601; `MAIL_FILTER_REPROCESSED` se emite al encolar un reproceso global (`scope`: `FAILED`
  por defecto o `ALL` con `all=true`) o individual (`scope: "SINGLE"` con `messageId`), indicando
  cuántas parejas se reiniciaron (`affected`) y el `runId`. Ninguno incluye asunto, remitente ni
  contenido de correos o adjuntos; las ejecuciones programadas no generan `audit_log`, solo
  `mail_filter_run`.

Notas de los valores:

- `USER_APPROVED.roles` es un mapa `moduleCode → role` con los módulos asignados en la
  aprobación (solo roles distintos de `NO_ACCESS`).
- `USER_ROLE_CHANGED`: si no había fila de rol, `previous_value.role` es `NO_ACCESS`.
- `parentId` es el grupo padre del grupo afectado; `null` solo en el grupo raíz.

Campos comunes de cada entrada de `audit_log` (todos expuestos por `AuditLogResponse`):

| Campo | Descripción |
|---|---|
| `id` | Identificador de la entrada (orden descendente junto con `occurred_at`). |
| `actor_id` | Identificador del usuario que realizó la acción (`AuthorizationContext.actor().id()`). |
| `action` | Código estable del catálogo (o de historias posteriores). |
| `entity_type` | `USER`, `GROUP`, `MODULE` u otro tipo añadido en el futuro. |
| `entity_id` | Identificador de la entidad afectada. |
| `group_id` | Grupo que determina la visibilidad de la entrada para el alcance por subárbol. |
| `previous_value` / `new_value` | Objetos JSONB con los valores anterior y nuevo (nulos si no aplica). |
| `occurred_at` | Fecha y hora UTC de la acción (`Instant`). |

## Significado de `group_id`

`group_id` es el grupo propietario del elemento **en el momento de la acción** y gobierna la
visibilidad de la auditoría: un actor ve las entradas cuyo `group_id` pertenece a su subárbol
(`GroupScopeSpecification.withinScope`). Las entradas con `group_id` nulo solo las ve un actor
con alcance sobre el grupo raíz.

| Acción | `group_id` |
|---|---|
| Acciones sobre usuarios (`USER_*`) | Grupo del usuario tras la operación. En aprobar y cambiar grupo es el grupo nuevo; en rechazar y reabrir queda nulo (el usuario pierde grupo). |
| `GROUP_CREATED`, `GROUP_UPDATED`, `GROUP_MOVED` | Grupo padre del grupo afectado tras la operación. |
| `GROUP_DELETED` | Grupo padre que tenía el grupo eliminado. |
| `MODULE_UPDATED` | Nulo (el catálogo de módulos es global y solo lo ve el alcance raíz). |
| `MAIL_ACCOUNT_CREATED`, `MAIL_ACCOUNT_UPDATED`, `MAIL_ACCOUNT_CONNECTED`, `MAIL_ACCOUNT_ERROR`, `MAIL_ACCOUNT_DELETED` | `group_id` es el grupo propietario de la cuenta de correo (`mail_account.group_id`); las cuentas de correo siempre pertenecen a un grupo. |
| `MAIL_FILTER_CREATED`, `MAIL_FILTER_UPDATED`, `MAIL_FILTER_ACTIVATED`, `MAIL_FILTER_DEACTIVATED`, `MAIL_FILTER_DELETED`, `MAIL_FILTER_RUN_MANUAL`, `MAIL_FILTER_REPROCESSED` | `group_id` es el grupo propietario de la cuenta de correo del filtro (`mail_account.group_id`); si una modificación cambia `account_id`, se registra el grupo de la cuenta nueva. |
| `MAIL_ATTACHMENT_DOWNLOADED` | `group_id` es el grupo propietario de la cuenta de correo del adjunto (`mail_account.group_id`). |

Como la tabla no tiene claves foráneas (ADR-018), las entradas sobreviven a cambios o borrados
de grupos y entidades.

## Cómo añadir acciones nuevas sin migrar

1. Añadir la constante del código al catálogo de dominio (`AuditActions` o el catálogo del módulo
   que la emita) respetando `^[A-Z][A-Z0-9_]{0,63}$`.
2. Inyectar el puerto `AuditLogRecorder` (`audit.domain.port.out`) en el servicio de aplicación
   del módulo y llamar a `record(new AuditEvent(...))` **después** de persistir correctamente la
   operación. El servicio de aplicación ya debe tolerar el fallo del puerto (o confiar en
   `AuditLogRecorderAdapter`, que captura y registra la causa sin relanzar).
3. Documentar el nuevo código, entidad, campos y significado de `group_id` en este catálogo.
4. No se requiere migración Flyway: `action` y `entity_type` son `VARCHAR(64)` y los valores
   anterior/nuevo son JSONB. Las entradas nuevas usan el mismo modelo de visibilidad.
