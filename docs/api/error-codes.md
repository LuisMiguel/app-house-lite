# Catálogo de códigos de error de la API

Todas las respuestas de error de la API usan el mismo modelo `ErrorResponse`:

```json
{
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Error de validación",
  "details": [{ "field": "name", "message": "must not be blank" }],
  "fieldErrors": [{ "field": "name", "code": "REQUIRED", "message": "must not be blank" }],
  "timestamp": "2026-12-22T10:00:00Z",
  "path": "/api/v1/example"
}
```

- `code` es un código estable en mayúsculas con guion bajo; el frontend debe traducir por `code`, nunca por `message`.
- `message` es informativo y está en español; su texto puede cambiar sin aviso.
- `details` y `fieldErrors` son siempre listas (vacías si no aplican).
- Los errores 5xx usan siempre `INTERNAL_ERROR` y no exponen detalles internos ni trazas.

## Códigos de error (`ErrorCode`)

| Código | HTTP | Significado |
|---|---|---|
| `VALIDATION_ERROR` | 400 | La petición no supera la validación de entrada; `fieldErrors` detalla cada campo. |
| `MALFORMED_REQUEST` | 400 | La petición está mal formada (JSON ilegible o error de contenedor no de validación). |
| `UNAUTHENTICATED` | 401 | Falta sesión autenticada, el usuario no existe o no está `APPROVED` (la sesión se revalida en cada petición), o el proveedor de identidad no autenticó la petición. |
| `FORBIDDEN` | 403 | El usuario tiene un rol distinto de `ADMIN` en una operación de escritura dentro de su alcance. |
| `CSRF_TOKEN_INVALID` | 403 | Falta el token CSRF o no coincide con la cookie `XSRF-TOKEN` en una operación `POST`/`PUT`/`PATCH`/`DELETE` de `/api/v1/**`; la sesión no se invalida. |
| `RESOURCE_NOT_FOUND` | 404 | La ruta o el recurso no existen, el módulo es inaccesible (inexistente, inactivo, sin fila de rol o `NO_ACCESS`) o el elemento/grupo queda fuera del alcance visible. |
| `METHOD_NOT_ALLOWED` | 405 | El verbo HTTP no está permitido en la ruta solicitada. |
| `OPTIMISTIC_LOCK_CONFLICT` | 409 | La entidad fue modificada por otra operación desde la versión enviada; hay que recargar y reintentar. |
| `SYSTEM_MODULE_PROTECTED` | 409 | No se puede desactivar un módulo del sistema (`users`, `groups`, `modules`, `access-logs`). |
| `GROUP_NAME_DUPLICATED` | 409 | Ya existe un grupo con ese nombre entre sus hermanos (mismo padre). |
| `GROUP_CYCLE` | 409 | El movimiento crearía un ciclo: el destino es el propio grupo o uno de sus descendientes. |
| `GROUP_MOVE_OUT_OF_SCOPE` | 409 | El destino del movimiento existe pero queda fuera del subárbol visible del actor. |
| `GROUP_HAS_CHILDREN` | 409 | El grupo tiene grupos hijos y no se puede eliminar. |
| `GROUP_HAS_USERS` | 409 | El grupo tiene usuarios asignados y no se puede eliminar. |
| `GROUP_ROOT_PROTECTED` | 409 | El grupo raíz no se puede mover ni eliminar. |
| `INVALID_STATE_TRANSITION` | 409 | La transición de estado del usuario no está permitida en su estado actual (`PENDING`, `APPROVED`, `REJECTED`, `DISABLED`). |
| `ROLE_EXCEEDS_OWN` | 403 | El rol solicitado o el rol actual del usuario supera el rol que el actor tiene en ese módulo. |
| `SELF_DISABLE_FORBIDDEN` | 409 | Un administrador no puede deshabilitarse a sí mismo. |
| `SELF_ROLE_REDUCTION_FORBIDDEN` | 409 | Un administrador no puede reducir su propio rol en el módulo `users`. |
| `LAST_ADMIN_PROTECTED` | 409 | La operación dejaría el módulo `users` sin ningún administrador aprobado. |
| `MAIL_ACCOUNT_HAS_DATA` | 409 | La cuenta de correo tiene correos sincronizados o filtros y no se puede eliminar; hay que deshabilitarla. |
| `MAIL_ACCOUNT_EMAIL_DUPLICATED` | 409 | Ya existe otra cuenta de correo con ese email (sin distinguir mayúsculas); se devuelve en el alta y en cualquier guardado que choque con el índice único. |
| `MAIL_ACCOUNT_INVALID_STATE_TRANSITION` | 409 | La transición manual de estado de la cuenta de correo no está permitida en su estado actual (por ejemplo, `DISABLED` a `CONNECTED` sin token, o autorizar una cuenta `DISABLED`), o se intenta sincronizar una cuenta que no está `CONNECTED`. |
| `SYNC_IN_PROGRESS` | 409 | Ya hay una sincronización en curso para la cuenta de correo solicitada; el cliente debe esperar a que termine y consultar `GET /api/v1/mailbox/accounts/{id}/sync-state`. |
| `FILTER_RUN_IN_PROGRESS` | 409 | Ya hay una ejecución en curso para el filtro de correo solicitado; el cliente debe esperar a que termine o consultar `GET /api/v1/mail-filters/{id}/summary`. |
| `INVALID_REGEX` | 400 | El patrón `REGEX` del asunto de un filtro de correo no compila o supera la longitud máxima configurada (`app.mail-filters.regex.max-length`). |
| `MAIL_FILTER_NAME_DUPLICATED` | 409 | Ya existe un filtro no eliminado con ese nombre en la misma cuenta (sin distinguir mayúsculas); eliminar un filtro libera su nombre. |
| `PROCESSOR_NOT_FOUND` | 400 | El código de procesador del filtro no existe en el catálogo de procesadores registrados. |
| `INVALID_PERIODICITY` | 400 | La periodicidad del filtro es inferior al mínimo configurado (`app.mail-filters.min-periodicity-minutes`). |
| `MAIL_FILTER_ACCOUNT_DISABLED` | 409 | No se puede activar un filtro cuya cuenta de correo está `DISABLED`; hay que rehabilitar la cuenta antes. |
| `MAIL_ACCOUNT_NOT_AVAILABLE` | 409 | El adjunto solicitado no está disponible en local y hay que recuperarlo de Gmail, pero la cuenta propietaria no está `CONNECTED` (`PENDING_AUTH`, `ERROR` o `DISABLED`). |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | El `Content-Type` de la petición no está soportado. |
| `INTERNAL_ERROR` | 500 | Error interno no esperado; no se exponen detalles internos. |
| `ATTACHMENT_DOWNLOAD_TIMEOUT` | 504 | La descarga bajo demanda del adjunto superó el tiempo máximo configurable (`app.mailbox.attachments.download-timeout`, 30s por defecto); el adjunto queda `ERROR` con motivo `DOWNLOAD_TIMEOUT` y es reintentable. |

## Códigos de error de campo (`FieldErrorCode`)

Se usan en `fieldErrors[].code` dentro de las respuestas `400 VALIDATION_ERROR`.

| Código | HTTP | Significado |
|---|---|---|
| `REQUIRED` | 400 | El campo es obligatorio y falta o está vacío (`NotNull`, `NotBlank`, `NotEmpty`). |
| `SIZE` | 400 | El tamaño o valor del campo está fuera de los límites permitidos (`Size`, `Min`, `Max`, `Length`). |
| `PATTERN` | 400 | El formato del campo no cumple el patrón esperado (`Pattern`, `Email`, `ValidEmail`). |
| `INVALID_VALUE` | 400 | Otro valor inválido para el campo (tipo incorrecto, `typeMismatch` u otras restricciones). |

## Convención de `version` y bloqueo optimista

Las entidades administrables (`app_user`, `app_group` y `app_module`) tienen una columna `version`
entera obligatoria que empieza en `0`. La infraestructura JPA la gestiona con `@Version` y el dominio
la maneja como un valor simple, sin dependencias hacia JPA.

- **Endpoints que modifican datos de una entidad:** exigen `version` en el cuerpo de la petición con
  el valor leído previamente. Si falta, responden `400 VALIDATION_ERROR` con `fieldErrors` y
  `code = REQUIRED` para el campo `version`. Devuelven la entidad con la nueva versión.
- **Conflicto de versión:** si la versión enviada no coincide con la actual (dos modificaciones
  concurrentes sobre la misma versión), la API responde `409 OPTIMISTIC_LOCK_CONFLICT`.
- **Acciones de cambio de estado** (aprobar, rechazar, deshabilitar, etc.): no exigen `version`
  porque se validan por el estado actual de la entidad.

La versión actual se expone ya en `GET /api/v1/auth/me` en los campos `version` del usuario y
`group.version` del grupo asignado.

## Códigos de motivo del último error de una cuenta de correo (`lastErrorMessage`)

`MailAccountResponse.lastErrorMessage` no es un `ErrorCode` de la respuesta HTTP: es un código
estable almacenado en `mail_account.last_error_message` que explica el último fallo de conexión o
reconexión de la cuenta. La API lo expone en las consultas (`GET /api/v1/mailbox/accounts*`) sin
incluir nunca el token ni el email en los motivos.

| Código (`lastErrorMessage`) | Significado |
|---|---|
| `MAIL_ACCOUNT_EMAIL_DUPLICATED` | Motivo residual de una carrera al guardar la conexión contra el índice único de email; el callback termina con `result=ERROR`, audita `MAIL_ACCOUNT_ERROR` y la cuenta objetivo conserva su estado, email, token y fecha de conexión, registrando solo el último error. |
| `MAIL_ACCOUNT_EMAIL_MISMATCH` | El email obtenido de Gmail no coincide (sin distinguir mayúsculas) con el email registrado en la cuenta (obligatorio desde el alta y en reconexión); el callback termina con `result=ERROR`, audita `MAIL_ACCOUNT_ERROR` y se conservan estado, email, token y fecha de conexión, registrando solo el último error (RSK-136), sin guardar token ni cambiar el email. |
| `MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED` | Google rechazó la autenticación o el consentimiento (`invalid_grant` o 401/403); la cuenta pasa a `ERROR` conservando email y token. |
| `MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR` | Otro fallo del flujo OAuth2/Google (red, HTTP, respuesta sin `refresh_token` o sin el scope `gmail.readonly`, etc.); la cuenta pasa a `ERROR` conservando email y token. |

En el callback OAuth2, un desajuste de email (`MAIL_ACCOUNT_EMAIL_MISMATCH`) o una carrera residual
de email duplicado (`MAIL_ACCOUNT_EMAIL_DUPLICATED`) redirigen con `result=ERROR&account=<id>`,
auditan `MAIL_ACCOUNT_ERROR` con ese motivo y no guardan token ni cambian el email de la cuenta.
El callback también audita el motivo `USER_DENIED` cuando el usuario deniega el consentimiento
(`error=access_denied`), sin guardarlo en `last_error_message` ni modificar la cuenta.

## Códigos de motivo del último error de una ejecución de filtro (`lastError`)

`MailFilterExecutionResponse.lastError` no es un `ErrorCode` de la respuesta HTTP: es el motivo
estable almacenado en `mail_filter_execution.last_error` (hasta 500 caracteres, sin contenido del
correo ni de los adjuntos) cuando la pareja filtro-correo queda en `ERROR` o `FAILED`. Los códigos
propios del motor de ejecución son:

| Código (`lastError`) | Significado |
|---|---|
| `ATTACHMENT_DOWNLOAD_FAILED` | Algún adjunto del correo no está `DOWNLOADED` o su fichero no existe en disco y no se pudo descargar o leer antes de procesar; la pareja no invoca al procesador y se reintenta. |
| `PROCESSOR_EXCEPTION` | El `MailProcessor` lanzó una excepción; solo se registra la clase simple en el log (nunca el mensaje). |
| `PROCESSOR_INVALID_RESULT` | El `MailProcessor` devolvió un `ProcessingResult` nulo. |

En los fallos informados por el procesador mediante `ProcessingResult.failure(reason)`, `lastError`
es el motivo no vacío devuelto por el propio procesador (hasta 500 caracteres).

### Motivos del procesador `IBERDROLA_ELECTRICITY_BILL` (HIST-040)

El procesador devuelve mediante `ProcessingResult.failure(reason)` los siguientes motivos estables
para `lastError`. Nunca incluyen contenido del correo ni del PDF, importes, nombres, direcciones,
contraseñas ni rutas. Si un correo contiene varios PDFs y alguno falla, los válidos se guardan y la
pareja queda en error con el motivo del primer fallo (los reintentos son idempotentes).

| Código (`lastError`) | Significado |
|---|---|
| `NO_PDF_ATTACHMENT` | El correo no tiene adjuntos PDF (`application/pdf` o extensión `.pdf`); no se procesa nada. |
| `NOT_IBERDROLA_INVOICE` | El texto extraído no corresponde a una factura de Iberdrola reconocible o faltan campos obligatorios: periodo de facturación con inicio y fin válidos, número de factura no vacío o línea de detalle `TOTAL IMPORTE FACTURA` con importe y total de cabecera coincidente; no se guardan datos parciales. |
| `PDF_TEXT_UNAVAILABLE` | El PDF no tiene texto extraíble (por ejemplo, escaneado) o no se pudo extraer. No hay OCR. |
| `PDF_PASSWORD_REQUIRED` | El PDF está cifrado y el filtro no tiene contraseña configurada. |
| `PROCESSOR_PASSWORD_UNAVAILABLE` | El PDF está cifrado y la contraseña cifrada del filtro no se pudo descifrar (clave ausente o inválida/cambio de clave). |
| `PDF_PASSWORD_INVALID` | El PDF está cifrado y PDFBox rechazó la contraseña descifrada del filtro. |
| `INVOICE_TOTALS_MISMATCH` | Los importes de la factura no cuadran: `SUBTOTAL + suma de todas las líneas IVA` (`IVA`, `IVA (*)`, `IVA REDUCIDO (*)`) no coincide con `TOTAL IMPORTE FACTURA` o el total de cabecera difiere del total de factura. |

### Motivos del procesador `AQUALIA_WATER_BILL` (HIST-041)

El procesador reutiliza la contraseña por filtro y el mismo comportamiento de `lastError` que
`IBERDROLA_ELECTRICITY_BILL`: nunca incluye contenido del correo ni del PDF, importes, nombres,
direcciones, consumos ni contraseñas. Procesa cada PDF de forma independiente; si un correo tiene
varios PDFs y alguno falla, los documentos válidos se persisten y la pareja queda en error con el
motivo del primer fallo (los reintentos son idempotentes por documento). Un documento Aqualia
produce dos filas `invoice` (`WATER` y `WASTE` con el mismo `documentNumber`) más su detalle de
agua y líneas; un documento incompleto o con incertidumbre en los números de factura no guarda
nada.

| Código (`lastError`) | Significado |
|---|---|
| `NO_PDF_ATTACHMENT` | El correo no tiene adjuntos PDF (`application/pdf` o extensión `.pdf`); no se procesa nada. |
| `NOT_AQUALIA_INVOICE` | El texto extraído no corresponde a una factura de Aqualia reconocible o falta algún campo obligatorio, número de factura de agua o basura válido y distinto, o estructura de dos facturas. |
| `PDF_TEXT_UNAVAILABLE` | El PDF no tiene texto extraíble (por ejemplo, escaneado) o no se pudo extraer. No hay OCR. |
| `PDF_PASSWORD_REQUIRED` | El PDF está cifrado y el filtro no tiene contraseña configurada. |
| `PROCESSOR_PASSWORD_UNAVAILABLE` | El PDF está cifrado y la contraseña cifrada del filtro no se pudo descifrar (clave ausente o inválida/cambio de clave). |
| `PDF_PASSWORD_INVALID` | El PDF está cifrado y PDFBox rechazó la contraseña descifrada del filtro. |
| `INVOICE_TOTALS_MISMATCH` | Los importes no cuadran a céntimos: `WATER_SUBTOTAL + WATER_VAT = WATER_TOTAL = total de la factura del agua`, `total agua + total basura = TOTAL_TO_PAY`, o la base + IVA de un concepto o el total de basura no coincide con su total. No se persiste nada parcial. |

Limitaciones: sin OCR; solo se reconoce el formato de factura de Aqualia con dos facturas (agua y
basura) y variaciones del PDF pueden devolver `NOT_AQUALIA_INVOICE` o importes incompletos; no se
almacenan ni devuelven NIF del titular, email, teléfono, historial de consumos, gráficas, cuenta
bancaria ni códigos QR; la población se guarda concatenada en `supplyAddress`; el detalle de agua
es 1:1 con la factura del agua y `TOTAL_TO_PAY` se guarda una sola vez como línea de esa factura.
No hay endpoints de escritura ni cambios en permisos o alcance de `invoices`.
