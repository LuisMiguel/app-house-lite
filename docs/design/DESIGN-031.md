# DESIGN-031

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Pantalla `/mantenimiento/correo/mensajes` para consultar los correos sincronizados de una cuenta (selector, filtros en URL, paginación, adjuntos y descarga con recuperación de Gmail) y lanzar la sincronización manual (`ADMIN`), solo frontend. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Nueva ruta hija `mantenimiento/correo/mensajes` (guarda `mailbox`) y nueva feature `features/mailbox` (página de mensajes, diálogo de detalle con adjuntos, utilidades puras, servicio de descarga); se amplía `MailboxApiService`, i18n `mailbox.json`, y el interceptor central de errores para leer cuerpos de error en peticiones `blob` y silenciar códigos 5xx concretos. Sin cambios de backend, OpenAPI, datos ni dependencias. |
| **Riesgos que aceptas** | RSK-200 (Media): errores de descarga llegan como `Blob` y el interceptor central no leería el código; RSK-201 (Media): guardar ficheros en el navegador puede ser frágil en pruebas; RSK-202 (Media): selector de cuentas visibles paginado; RSK-203 (Media): estado de filtros/paginación en URL; RSK-204 (Media): no mostrar cuerpo ni `snippet`; RSK-205 (Baja): nombres de adjunto; RSK-206 (Media): estado de sincronización obsoleto; RSK-207 (Media): móvil y accesibilidad. |
| **Te señalo** | Sin ADR nuevo ni cambios de versiones de dependencias/imágenes (no requiere OSV). Cambio relevante: el interceptor central decodifica cuerpos `Blob` y amplía `SILENCED_ERROR_CODES` a 5xx para que la pantalla muestre los mensajes de `ATTACHMENT_DOWNLOAD_TIMEOUT` (504) y `MAIL_ACCOUNT_NOT_AVAILABLE` (409) con reintento. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona usuaria de la sesión · 2026-12-28 · Aprobado |

## Metadatos (L)

Origen: `docs/backlog/HIST-031.md` · Loop: Feature · Modo: Completo · PR: la abre `dev` tras el primer commit · ADR: ninguno · Fecha: 2026-12-28

## Alcance (L)

Incluido: pantalla de correos sincronizados accesible desde cuentas, guarda de rol en `mailbox`, selector de cuenta visible, listado paginado con filtros `sender`/`subject`/`from`/`to` reflejados en la URL, tarjetas y filtros plegables en móvil, estado de la última sincronización y sincronización en curso, detalle con adjuntos (nombre, tipo, tamaño y estado traducido), descarga de adjuntos con recuperación de Gmail (progreso, timeout y cuenta no disponible con reintento), sincronización manual para `ADMIN`, i18n, pruebas unitarias y Playwright en escritorio y móvil. Excluido: configuración de cuentas (HIST-030), filtros y procesadores (HIST-032), ejecuciones/reprocesos (HIST-033), vista del cuerpo del correo o del `snippet`, cualquier cambio de backend/OpenAPI/datos/dependencias/Docker.

## Situación actual · Análisis (L)

- Backend `mailbox` ya implementado y en OpenAPI/cliente generado (`MailboxService`): `GET /api/v1/mailbox/accounts?page=&size=` (máx. 100; usado para el selector de cuentas visibles), `GET /api/v1/mailbox/accounts/{id}/messages?page=&size=&sender=&subject=&from=&to=` (`MailMessagePageResponse` con `MailMessageResponse {id, accountId, threadId, sender, recipients, subject, receivedAt, readAt, hasAttachments, snippet}`), `GET /api/v1/mailbox/messages/{id}` (`MailMessageDetailResponse` + `attachments: [{id, partId, filename, mimeType, sizeBytes, sha256, status, downloadedAt}]`, estados `NOT_DOWNLOADED`, `DOWNLOADED`, `PURGED`, `ERROR`), `GET /api/v1/mailbox/accounts/{id}/sync-state` (`MailSyncStateResponse {accountId, watermark, lastSyncAt, result SUCCESS|PARTIAL|FAILED, newMessagesCount, inProgress}`), `POST /api/v1/mailbox/accounts/{id}/sync` (202, `ADMIN`, CSRF; 409 `SYNC_IN_PROGRESS` o `MAIL_ACCOUNT_INVALID_STATE_TRANSITION`) y `POST /api/v1/mailbox/attachments/{id}/download` (binario, `READER`/`ADMIN`, CSRF; 409 `MAIL_ACCOUNT_NOT_AVAILABLE`, 504 `ATTACHMENT_DOWNLOAD_TIMEOUT`, 404/401/403 por precedencia). Los códigos están en `docs/api/error-codes.md` y `errors.json` (DESIGN-020, DESIGN-022).
- Frontend (DESIGN-030): la pantalla de cuentas ya enlaza a `/mantenimiento/correo/mensajes?account=<id>`, pero la ruta no existe y cae en 404 (el test `app.routes.spec.ts` lo comprueba). `features/mailbox` tiene `MailboxApiService` (encapsula cuentas, CSRF e `HttpContext`), `mail-account.ts` (normalización de cuentas y estados) y la pantalla de cuentas. `SILENCED_ERROR_CODES` existe en `error-context.ts` y el interceptor central navega 401/403/404, marca errores por campo, gestiona `OPTIMISTIC_LOCK_CONFLICT` y traduce códigos; pero `5xx` siempre muestra `errors.SERVER_ERROR` y no lee códigos de un cuerpo `Blob` (respuestas de peticiones `responseType: 'blob'`).
- Patrones existentes reutilizables: `ViewportService`, `LocalizedDatePipe`, `AccessService`, `moduleAccessGuard`, `LoadingStateComponent`/`EmptyStateComponent`/`ErrorStateComponent`, `PageHeaderComponent`, `NotificationService`, `CsrfTokenService`, `errorInterceptor`, `shouldCloseDialogOnError`, filtros plegables en móvil y consulta canónica de URL de `features/logs` (`logs-query.ts`, incluidos `isoToLocalMinute`, `localMinuteStartToIso`, `localMinuteEndToIso`), y la infraestructura Playwright/axe con `dind` (DESIGN-027, DESIGN-030).

## Solución (Completo)

### 1. Ruta, guarda y navegación

- `app.routes.ts`: añadir hija `mensajes` dentro de `mantenimiento` con `pathMatch: 'full'`, `canActivate: [moduleAccessGuard('mailbox')]` y `loadComponent` lazy a `MailMessagesPageComponent`. La ruta `correo` ya tiene `pathMatch: 'full'`, por lo que `/mantenimiento/correo` (cuentas) y `/mantenimiento/correo/mensajes` conviven sin solaparse (CA2). El enlace de cuentas ya existente (`/mantenimiento/correo/mensajes?account=<id>`) funciona sin cambios en la pantalla de cuentas. `NO_ACCESS` → `/forbidden`; 404 de API → `/not-found` por el interceptor (CA9).
- No se tocan menú, backend, OpenAPI ni dependencias.

### 2. Acceso a API y utilidades puras (`features/mailbox`)

- `MailboxApiService` (root) amplía su superficie sin `HttpClient` en componentes:
  - `listAllAccounts(context?)`: recorre `GET /accounts?page=N&size=100` secuencialmente hasta reunir `totalElements` (tope de seguridad 20 páginas / 2000 cuentas) y devuelve los `MailAccountResponse` visibles; propaga error si falla una página.
  - `listMessages(accountId, query, context?)`: `GET /accounts/{id}/messages` con `page`, `size`, `sender`, `subject`, `from`, `to` (solo los presentes).
  - `getMessage(id, context?)`, `getSyncState(accountId, context?)`.
  - `triggerSync(accountId, context?)` y `downloadAttachment(id, context?)`: `POST` con token CSRF vía el mismo `withCsrf` existente (cabecera `X-XSRF-TOKEN`, refresco con `getToken()`/`refresh()`), propagando `HttpContext`; `downloadAttachment` usa `downloadAttachment$Response` y devuelve el `Blob` del cuerpo.
- `mail-message.ts` (funciones puras, tipado estricto, sin `any`): constantes `MAIL_ATTACHMENT_STATUSES` (`NOT_DOWNLOADED`, `DOWNLOADED`, `PURGED`, `ERROR`) y `MAIL_SYNC_RESULTS` (`SUCCESS`, `PARTIAL`, `FAILED`); normalización de `MailMessageResponse` (id entero positivo, textos opcionales, `hasAttachments` booleano, fechas ISO válidas o nulas; se descartan elementos inválidos), `MailMessageDetail` con adjuntos normalizados (id positivo, nombre/tipo opcionales con fallback traducido, `sizeBytes` entero ≥ 0, estado conocido o `UNKNOWN`), `MailSyncState` normalizado (`inProgress` booleano, `lastSyncAt`, `result` conocido/`UNKNOWN`/nulo, `newMessagesCount`), etiquetas y tonos accesibles de estado de adjunto (`mailMessages.attachmentStatus.<STATUS>`, texto siempre visible), clave de resultado de sincronización (`mailMessages.sync.result.<RESULT>`), formato de tamaño (`mailMessages.units.<B|KB|MB|GB>`, 1 decimal desde KB, `—` si no válido), saneado de nombre de fichero para descarga (sin caracteres de control, `/\`, comillas; longitud limitada; fallback traducido) y etiqueta de opción de cuenta (`name` + `email` si existe, `#id` si no hay nombre).
- `mail-messages-query.ts` (funciones puras): modelo `MailMessagesQuery` (`accountId`, `sender`, `subject`, `from`, `to`, `page`, `size`); `parseMailMessagesQuery(paramReader)` con descarte de valores inválidos (`account` entero positivo; `page` ≥0; `size` 1–100 por defecto 20; `sender`/`subject` recortados y con límite 500/1000 —si exceden se ignoran—; `from`/`to` instantes ISO canónicos, si `from > to` se descartan ambos), `serializeMailMessagesQuery` canónico que omite valores por defecto/nulos, y helpers para aplicar filtros (resetea `page` a 0), cambiar cuenta (conserva filtros y resetea `page`), cambiar página/tamaño y obtener la petición API. Reutiliza las conversiones de fecha local de `features/logs/logs-query.ts` sin modificarlo.
- `core/navigation/file-saver.service.ts` (root e inyectable, patrón `ExternalNavigator`): `save(blob, filename)` crea `URL.createObjectURL`, un `<a download>` con nombre saneado, pulsa y revoca el objeto URL en `finally`; no navega ni usa `window.open`. Se simula en pruebas unitarias y se ejercita de verdad en Playwright.

### 3. Errores centralizados para descargas (gate 8, CA6)

- Nuevo `core/errors/error-body.ts`: `readErrorBody(error)` asíncrono que devuelve el `ErrorResponse` parseado cuando `error.error` es `string`, objeto o `Blob` (leyendo `await blob.text()` y tolerando fallos/JSON inválido).
- `error.interceptor.ts`: usa `readErrorBody` (encadenando `from(...)`/`switchMap` dentro de `catchError`) para clasificar igual que hoy 401/403/404/400/409/5xx con el código real, también en peticiones `blob`. En la rama `status >= 500`, si el código está en `SILENCED_ERROR_CODES` se omite el aviso `errors.SERVER_ERROR` y se relanza el error (el resto de 5xx sigue avisando). 401/403/404, validación por campo y `OPTIMISTIC_LOCK_CONFLICT` mantienen su comportamiento; 409 no silenciado sigue traduciendo el código.
- La pantalla de detalle silencia solo `ATTACHMENT_DOWNLOAD_TIMEOUT` y `MAIL_ACCOUNT_NOT_AVAILABLE` en la petición de descarga y muestra mensaje claro con reintento. `SYNC_IN_PROGRESS` y `MAIL_ACCOUNT_INVALID_STATE_TRANSITION` los explica el interceptor con `errors.json` (sin cambios en backend).
- Pruebas nuevas en `error.interceptor.spec.ts` (y `error-body.spec.ts` si aplica): cuerpo `Blob` con 504/409, 5xx silenciado sin aviso, 5xx no silenciado con `SERVER_ERROR`, 404/401/403 y validación sin cambios.

### 4. Pantalla de correos (`MailMessagesPageComponent`)

- Smart component standalone, OnPush, signals, Reactive Forms; `PageHeaderComponent` con título/subtítulo traducidos. Al iniciar: carga todas las cuentas visibles (`listAllAccounts`) y la consulta canónica de la URL; estados de carga, vacío y error con `LoadingStateComponent`, `EmptyStateComponent` y `ErrorStateComponent` (reintento) (CA9).
- Selector de cuenta (CA3): `MatSelect` con etiqueta traducida y `aria-label`, opciones de todas las cuentas visibles (`mailAccountOptionLabel`). Si la URL trae `account` válido se usa; si no, se selecciona la primera cuenta visible y se normaliza la URL con `replaceUrl` (sin entrada extra de historial). Cambiar de cuenta actualiza `account` en la URL, resetea `page` y conserva filtros. Sin cuentas visibles: `EmptyStateComponent` con mensaje traducido y enlace a `/mantenimiento/correo` (CA2/CA9). Error al cargar cuentas: `ErrorStateComponent` con reintento que no bloquea el resto de estados ya resueltos.
- Panel de sincronización (CA4, CA7): al seleccionar cuenta se pide `GET .../sync-state` en paralelo con los mensajes. Muestra fecha de la última sincronización (`LocalizedDatePipe`; «—» si no hay), resultado traducido (`SUCCESS`/`PARTIAL`/`FAILED`/`UNKNOWN`), correos nuevos si procede, aviso «Sin sincronizaciones todavía» cuando no hay datos y badge textual `role="status"` «Sincronización en curso» si `inProgress`. Error del estado: bloque con `ErrorStateComponent` y reintento que no impide ver los mensajes. Solo `ADMIN` (`AccessService.canWrite('mailbox')`) ve el botón «Sincronizar ahora» (`READER` no lo ve; aviso de solo lectura opcional `role="status"`): deshabilitado solo mientras la petición está en vuelo; llama a `POST .../sync`, muestra aviso `role="status"` «Sincronización lanzada» y refresca `sync-state` y los mensajes. Un error del `POST` (p. ej. 409 `SYNC_IN_PROGRESS`) lo explica el interceptor y además se refresca `sync-state` para reflejar `inProgress` (RSK-206). No hay polling automático.
- Filtros (CA3): formulario Reactive Forms con `sender` (texto, máx. 500), `subject` (texto, máx. 1000), `from` y `to` (`datetime-local`, conversión local→ISO con los helpers existentes, error de rango si `from > to`). En escritorio siempre visibles; en móvil plegados tras botón accesible con `aria-expanded`/`aria-controls` (mismo patrón que `LogsFiltersComponent`). «Aplicar» valida, actualiza la URL de forma canónica (reset de página) y consulta; «Limpiar» deja solo la cuenta seleccionada y página 0. La pantalla escucha `route.queryParamMap`: toda navegación (aplicar, limpiar, cambiar página/tamaño/cuenta, atrás/adelante) se refleja en el estado y en una única petición de mensajes (RSK-203).
- Listado (CA3): consume `GET /accounts/{id}/messages` con página, tamaño (opciones 10/20/50, defecto 20), filtros y `HttpContext`; muestra remitente, asunto, fecha (`LocalizedDatePipe`) e indicador de adjuntos textual y accesible («Con adjuntos»/«Sin adjuntos»). En escritorio tabla Material con columnas remitente, asunto, fecha, adjuntos y acción «Detalle»; en móvil tarjetas `<dl>` con los mismos datos y sin desbordamiento a 360 px. Paginación Material de servidor (`totalElements`, volver a página anterior si queda vacía tras recorte). Estados: carga, vacío (mensaje distinto si hay filtros activos), error con reintento. No se muestra `snippet` ni cuerpo (CA8). Botón/acción «Detalle» abre el diálogo de detalle de la fila.
- Seguridad: no se manejan tokens/contraseñas; no se guardan datos en `localStorage`/`sessionStorage`; los textos de error no incluyen detalles internos; todos los textos visibles y `aria-label` por `transloco` (CA11).

### 5. Detalle y descarga de adjuntos (`MailMessageDetailDialogComponent`)

- Diálogo Material que carga `GET /api/v1/mailbox/messages/{id}` al abrir, con estados de carga/error y reintento; se cierra al navegar por 401/403/404 usando `shouldCloseDialogOnError` (CA9). Muestra solo metadatos: remitente, destinatarios (lista), asunto, fecha de recepción, fecha de lectura si existe e indicador de adjuntos; **nunca** `snippet` ni cuerpo, `partId` ni `sha256` (CA8).
- Adjuntos (CA5): lista/tarjetas responsivas con nombre (fallback traducido si vacío), tipo MIME (fallback traducido), tamaño formateado y estado traducido con etiqueta textual y color accesible (`NOT_DOWNLOADED`, `DOWNLOADED`, `PURGED`, `ERROR`, desconocido). Sin adjuntos: mensaje traducido. Cada adjunto tiene botón «Descargar» (visible para `READER` y `ADMIN`) con `aria-label` que incluye el nombre.
- Descarga (CA6): llama a `POST /api/v1/mailbox/attachments/{id}/download` con CSRF y `HttpContext` con `SILENCED_ERROR_CODES` = `['ATTACHMENT_DOWNLOAD_TIMEOUT', 'MAIL_ACCOUNT_NOT_AVAILABLE']`. Mientras descarga, el botón del adjunto se deshabilita y se muestra progreso accesible (`role="status"` + `aria-busy`): para `NOT_DOWNLOADED` o `PURGED` el texto indica «Recuperando de Gmail, puede tardar»; para el resto «Descargando…». Al recibir el `Blob`, lo guarda con `FileSaverService.save(blob, filename)` usando el nombre saneado del adjunto y recarga el detalle para actualizar estados (sin cerrar el diálogo).
- Errores (CA6): si el código es `ATTACHMENT_DOWNLOAD_TIMEOUT` (504) o `MAIL_ACCOUNT_NOT_AVAILABLE` (409), se muestra junto al adjunto un mensaje claro traducido (`role="alert"`) con botón «Reintentar» que repite la descarga y limpia el error al empezar. Otros errores (red, 401/403/404, 5xx no silenciados) quedan en el interceptor central; se limpia el estado de progreso y se conserva el diálogo salvo navegación global. Varias descargas simultáneas se gestionan por id de adjunto.

### 6. i18n

- Ampliar `public/i18n/es/mailbox.json` y `public/i18n/en/mailbox.json` con la misma estructura para: página de mensajes (título, subtítulo, solo lectura), selector de cuenta, panel de sincronización (fechas, resultados, en curso, sin sincronizaciones, aviso de lanzada, botón y `aria-label`), filtros (etiquetas, aplicar, limpiar, mostrar/ocultar, errores de longitud y rango, `aria-label`), listado (tabla/cards, columnas, indicador de adjuntos, sin asunto, estados vacío/error/carga, paginación, acción detalle y `aria-label`), detalle (metadatos, adjuntos, estados de adjunto, sin adjuntos, descargar/reintentar, progreso, errores de descarga, tamaño y unidades). Mantener las claves existentes de cuentas sin cambios.
- Actualizar `translation-catalog.spec.ts`: incluir las nuevas claves en `mailbox` y comprobar las traducciones de `MAIL_ATTACHMENT_STATUSES` en ambos idiomas.

### 7. Pruebas

- **Unitarias (Vitest)**: `mailbox-api.service.spec.ts` (nuevos métodos, paginación de `listAllAccounts`, parámetros de filtros, CSRF, `HttpContext`); `mail-message.spec.ts` (normalización, estados, resultados, tamaño, saneado de nombre, etiquetas); `mail-messages-query.spec.ts` (parseo/serialización canónica, filtros, cuenta, paginación, valores inválidos y rango); `file-saver.service.spec.ts` (blob URL, descarga y revocación); `error-body.spec.ts` y `error.interceptor.spec.ts` (cuerpos `Blob`, 5xx silenciado/no silenciado, códigos y navegaciones); `mail-messages-page.component.spec.ts` (cuentas, selector y URL, sync-state, botón solo `ADMIN`, lanzamiento y refresco, `SYNC_IN_PROGRESS`, filtros, plegado móvil, tabla/cards, paginación, estados, vacío con/sin filtros, sin snippet); `mail-message-detail-dialog.component.spec.ts` (carga, metadatos, adjuntos y estados, sin snippet, progreso por estado, guardado, recarga, 504/409 con reintento, otros errores, cierre al navegar); actualizar `app.routes.spec.ts` (ruta `mantenimiento/correo/mensajes` lazy y guardada, render con API simulada, `NO_ACCESS` → `/forbidden`) y `translation-catalog.spec.ts`.
- Cobertura ≥ 80 % del código nuevo/modificado; `npm run verify` (lint + tests con cobertura + build de producción) debe pasar (CA1, CA11).
- **Playwright `e2e/mail-messages.spec.ts`** en `desktop-chromium` y `mobile-chromium` con API simulada (`/auth/me`, `/me/modules` con `ADMIN`, `READER` y `NO_ACCESS`, `/api/v1/mailbox/accounts*`, `/accounts/{id}/messages*`, `/accounts/{id}/sync-state`, `/accounts/{id}/sync`, `/messages/{id}`, `/attachments/{id}/download`, cookie `XSRF-TOKEN`): acceso desde el enlace de cuentas, selector de cuenta, filtros y URL, paginación, tarjetas y filtros plegables en móvil, detalle con estados de adjunto y sin cuerpo/snippet, descarga `DOWNLOADED` y `NOT_DOWNLOADED`/`PURGED` con progreso y fichero entregado, timeout 504 con mensaje y reintento correcto, 409 `MAIL_ACCOUNT_NOT_AVAILABLE` con mensaje y reintento, sincronización manual `ADMIN` (202, aviso, refresco de estado, `SYNC_IN_PROGRESS` explicado), `READER` sin botón de sincronizar, 404 a `/not-found`, sin overflow a 360 px, sin datos sensibles en web storage ni secretos, axe sin violaciones graves/críticas y navegación por teclado/foco visible.

### 8. Documentación

- `frontend/README.md`: nueva sección de la pantalla de correos sincronizados (ruta y guarda, selector de cuenta, filtros y URL canónica, tarjetas/plegado móvil, estado de sincronización y sincronización manual por rol, detalle y adjuntos, descarga con progreso/timeout/cuenta no disponible y reintento, `FileSaverService`, cambio del interceptor para cuerpos `Blob`/`SILENCED_ERROR_CODES` 5xx, i18n y pruebas). Sin cambios en `backend/README.md`, OpenAPI ni `docs/api/*` (no hay cambios de API).

### 9. Orden de etapas

El orden estándar encaja: `dev` (tanda 1 y tanda 2) → `devops` (Feature siempre; no hay ficheros de despliegue ni versiones de dependencias nuevos: construye y arranca los artefactos existentes en `dind` y mide versiones de imagen fijadas, salud, tamaños, arranque y 0 secretos en imagen/configuración; la ruta nueva se sirve con fallback SPA) → `verify` → `review` → G2. Sin desviaciones ni ADR nuevo.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `frontend/src/app/app.routes.ts` | Ruta hija lazy `mantenimiento/correo/mensajes` con `moduleAccessGuard('mailbox')` y `pathMatch: 'full'`. |
| `frontend/src/app/features/mailbox/mail-messages-page.component.ts` | Nueva página: selector de cuenta, sincronización, filtros, listado paginado tabla/cards y estados. |
| `frontend/src/app/features/mailbox/mail-message-detail-dialog.component.ts` | Nuevo diálogo de detalle con adjuntos y descarga. |
| `frontend/src/app/features/mailbox/mail-message.ts`, `mail-messages-query.ts` | Utilidades puras de normalización, estados, tamaño, saneado y URL canónica. |
| `frontend/src/app/features/mailbox/mailbox-api.service.ts` | Métodos nuevos de cuentas visibles, mensajes, detalle, sync-state, sync y descarga con CSRF. |
| `frontend/src/app/core/navigation/file-saver.service.ts` | Guardado inyectable de `Blob` como descarga con nombre saneado. |
| `frontend/src/app/core/errors/error-body.ts`, `error.interceptor.ts` | Lectura de cuerpo de error `Blob`/JSON/texto y silenciado de 5xx en `SILENCED_ERROR_CODES`. |
| `frontend/public/i18n/{es,en}/mailbox.json` | Claves nuevas de mensajes, adjuntos, sincronización y errores de descarga. |
| `frontend/README.md` | Sección de la pantalla de correos sincronizados y pruebas. |
| Pruebas | `app.routes.spec.ts`, `translation-catalog.spec.ts`, `error.interceptor.spec.ts`, specs nuevas de `mailbox`/`file-saver`/`error-body` y `frontend/e2e/mail-messages.spec.ts`. |
| APIs consumidas (ya existentes) | `GET /api/v1/mailbox/accounts`, `GET /api/v1/mailbox/accounts/{id}/messages`, `GET /api/v1/mailbox/messages/{id}`, `GET /api/v1/mailbox/accounts/{id}/sync-state`, `POST /api/v1/mailbox/accounts/{id}/sync`, `POST /api/v1/mailbox/attachments/{id}/download`, `GET /api/v1/me/modules` y `GET /api/v1/ping` (CSRF). |
| Backend, OpenAPI, datos, dependencias, despliegue | Sin cambios. |

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo.
- API pública: No (solo consumo de endpoints existentes; sin cambios de backend/OpenAPI).
- Modelo de datos: No.
- Seguridad: No cambia el modelo de seguridad; se refuerza el manejo centralizado de errores (cuerpo `Blob`) y la pantalla aplica guarda de ruta, ocultación de acciones por rol, no maneja tokens/contraseñas ni datos sensibles en URL/storage/logs y no muestra cuerpo ni `snippet`.
- Más de un módulo: No (solo frontend; feature `mailbox`, routing y `core/errors`/`core/navigation` compartidos).
- Merece ADR: No (se reutilizan patrones de DESIGN-027 y DESIGN-030; el cambio de interceptor queda documentado en este DESIGN).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-200 | Las respuestas de error de una petición `responseType: 'blob'` llegan como `Blob`; el interceptor no leería el código (`ATTACHMENT_DOWNLOAD_TIMEOUT`/`MAIL_ACCOUNT_NOT_AVAILABLE`) y mostraría un mensaje genérico o incorrecto. | Media | `error-body.ts` lee texto/JSON de `Blob` de forma asíncrona; `SILENCED_ERROR_CODES` cubre 5xx; pruebas de interceptor con `Blob` y e2e de 504/409 con reintento. |
| RSK-201 | Guardar un `Blob` en el navegador puede ser frágil o no verificable en pruebas unitarias y e2e. | Media | `FileSaverService` inyectable (blob URL + `<a download>` + revocación) simulado en unitarias y ejercitado con evento `download` de Playwright; validación de nombre saneado. |
| RSK-202 | Las cuentas visibles están paginadas (máx. 100 por página) y el selector podría omitir cuentas. | Media | `listAllAccounts` recorre páginas hasta `totalElements` con tope de seguridad; pruebas de múltiples páginas, error y límite; estado de error con reintento. |
| RSK-203 | Filtros/página/cuenta en URL pueden desincronizarse, repetir peticiones o enviar fechas inválidas. | Media | Parseo/serialización canónicos puros, valores inválidos descartados, una única consulta derivada de `queryParamMap`, helpers de fecha reutilizados y pruebas unitarias/e2e de atrás/adelante. |
| RSK-204 | Mostrar `snippet` o cuerpo del correo vulneraría el alcance y la privacidad (CA8). | Media | La UI no renderiza `snippet` ni cuerpo; pruebas unitarias y e2e verifican que su texto no aparece. |
| RSK-205 | Nombres de adjunto con rutas, caracteres de control o muy largos al guardar el fichero. | Baja | Saneado en función pura con fallback traducido y límite de longitud; Angular escapa el texto; sin `innerHTML`. |
| RSK-206 | El estado de sincronización puede quedar obsoleto tras lanzar o fallar una sincronización manual. | Media | Refresco de `sync-state` (y mensajes) tras 202 y tras error del `POST`; botón deshabilitado solo en vuelo; pruebas de ambos casos. |
| RSK-207 | Desbordamiento en móvil o problemas de accesibilidad (etiquetas, color, foco, progreso). | Media | Tarjetas y filtros plegables, texto de estado siempre visible, `role="status"`/`alert`, `aria-label` traducidos, comprobaciones de 360 px, axe y teclado en Playwright. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | Ruta hija lazy `mantenimiento/correo/mensajes` con `moduleAccessGuard('mailbox')` y `pathMatch: 'full'`; actualizar `app.routes.spec.ts` (ruta renderizada y guarda). | Frontend | 1 |
| 2 | `MailboxApiService` (cuentas visibles paginadas, mensajes, detalle, sync-state, sync y descarga con CSRF/`HttpContext`), utilidades puras `mail-message.ts` y `mail-messages-query.ts`, `FileSaverService` y sus pruebas unitarias. | Frontend | 1 |
| 3 | `core/errors/error-body.ts` y ampliación de `error.interceptor.ts` (cuerpo `Blob` y 5xx en `SILENCED_ERROR_CODES`), con pruebas unitarias. | Frontend | 1 |
| 4 | i18n `public/i18n/{es,en}/mailbox.json` (mensajes, adjuntos, sincronización y errores) y `translation-catalog.spec.ts`. | Frontend | 1 |
| 5 | `MailMessagesPageComponent`: selector de cuenta visible, panel de sincronización y «Sincronizar ahora» solo `ADMIN`, filtros plegables en móvil y URL canónica, listado tabla/cards paginado, estados compartidos y pruebas unitarias. | Frontend | 2 |
| 6 | `MailMessageDetailDialogComponent`: metadatos sin cuerpo/`snippet`, lista de adjuntos con estados traducidos, descarga con progreso, timeout/cuenta no disponible con reintento y pruebas unitarias. | Frontend | 2 |
| 7 | `e2e/mail-messages.spec.ts` en escritorio y móvil con API simulada: acceso, selector, filtros/URL, paginación, detalle, descarga presente/purgada/timeout/409, sincronización manual y roles, 404, móvil 360 px, axe y teclado. | Frontend | 2 |
| 8 | Actualizar `frontend/README.md` (pantalla de correos sincronizados, descarga, errores, i18n y pruebas). | Frontend | 2 |
| 9 | `devops`: en `dind`, build/arranque de los artefactos existentes sin cambios de config/Docker/dependencias; medir versiones de imagen fijadas, salud, tamaños, arranque, fallback SPA de la ruta y 0 secretos; sección Operación del REPORT. | Operación | — |
| 10 | `verify` (gates 1–8 y 11; 9–10 no aplican a Feature), cobertura ≥ 80 % y `review` (trazabilidad y ficha G2). | Frontend/Calidad | — |

Etapas: dev ✔ (tanda 1: tareas 1–4; tanda 2: tareas 5–8) · devops: Sí (Feature siempre; sin ficheros de despliegue nuevos; mide versiones de imagen, salud, tamaños, arranque y secretos en `dind`) · verify ✔ · review ✔.

## Trazabilidad

Origen `docs/backlog/HIST-031.md` (CA1–CA11) → `DESIGN-031` → tareas 1–10 → pruebas unitarias y `e2e/mail-messages.spec.ts` → `REPORT-031`.

- CA1/CA11 → tareas 4, 7 y `npm run verify` (gate 1–3, 6, 11).
- CA2 → tareas 1, 5 y `app.routes.spec.ts`/e2e (acceso desde cuentas y guarda `mailbox`).
- CA3 → tareas 2, 4, 5 y pruebas de selector, filtros/URL, paginación y móvil.
- CA4 → tareas 2, 5 y pruebas de `sync-state` y e2e.
- CA5 → tareas 2, 4, 6 y pruebas de detalle/adjuntos.
- CA6 → tareas 2, 3, 6 y pruebas de descarga, timeout y cuenta no disponible; e2e de descarga presente/purgada/timeout/409.
- CA7 → tareas 2, 5 y pruebas de `ADMIN`/`READER`, 202 y `SYNC_IN_PROGRESS`.
- CA8 → tareas 5, 6 y pruebas de ausencia de cuerpo/`snippet`.
- CA9 → tareas 5, 6 y estados compartidos + e2e de 404 a `/not-found`.
- CA10 → tareas 5, 6, 7 (unitarias y Playwright escritorio/móvil con accesibilidad).

Dependencias: `DESIGN-020` (API de mensajes, sync-state y sync manual, roles y códigos), `DESIGN-022` (endpoint de descarga, timeout 504 y `MAIL_ACCOUNT_NOT_AVAILABLE`), `DESIGN-030` (pantalla de cuentas con enlace a mensajes, routing/guarda, i18n, `SILENCED_ERROR_CODES` y e2e). Sin ADR nuevo.
