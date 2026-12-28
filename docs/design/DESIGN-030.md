# DESIGN-030

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Pantalla Angular `/mantenimiento/correo` para listar, consultar el detalle y gestionar cuentas de correo (alta, edición, borrado, conexión/reconexión con Google y estado) contra la API ya existente de `mailbox`; solo frontend, con guarda por rol en `mailbox`, i18n completo y pruebas unitarias y Playwright. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Nueva feature `frontend/src/app/features/mailbox/**`; ruta hija `mantenimiento/correo` (se retira el placeholder `/mailbox`), `MENU_CONFIG.mailbox` a `/mantenimiento/correo`, i18n `mailbox.json`, pequeño soporte en `core/` (token para silenciar un código de error ya gestionado y navegador externo inyectable), pruebas unitarias y `e2e/mailbox.spec.ts`; sin cambios de backend, OpenAPI, datos ni dependencias. |
| **Riesgos que aceptas** | RSK-193 (Media): causa del error depende de `GET /accounts/{id}` y de la página actual. RSK-194 (Media): doble aviso de `MAIL_ACCOUNT_HAS_DATA` si el interceptor no lo silencia. RSK-195 (Media): redirección a Google simulada en Playwright y validada como URL `https`. RSK-196 (Baja): acoplamiento al reutilizar `UserGroupSelectComponent` y `group-tree`. RSK-197 (Media): contraste de etiquetas de estado. RSK-198 (Media): recarga de versión tras conflicto optimista. RSK-199 (Media): dependencia de red externa si el e2e navega a Google real. |
| **Te señalo** | Sin ADR nuevo (se reutilizan ADR-015, ADR-025 y ADR-026). Sin dependencias ni versiones nuevas (no hace falta OSV). Se amplía `error-context.ts`/`error.interceptor.ts` con `SILENCED_ERROR_CODES` y se añade `ExternalNavigator` en `core/`; se reutilizan `UserGroupSelectComponent`, `group-tree`, `EditVersionService`, `ConfirmDialogService`, `LocalizedDatePipe` y estados compartidos sin modificarlos. `devops` no cambia artefactos de despliegue: mide versiones de imagen, salud, tamaños y arranque de lo existente en `dind` y 0 secretos. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | La persona que aprueba (sesión G1) · 2026-12-27 · Aprobado (respuesta explícita: «aprobado») |

## Metadatos (L)

Origen: `docs/backlog/HIST-030.md` · Loop: Feature · Modo: Completo · PR: la abre `dev` tras el primer commit · ADR: ninguno · Fecha: 2026-12-27

## Alcance (L)

Incluido: listado y detalle de cuentas de correo, alta, edición (nombre y estado con `version`), borrado con confirmación y manejo de `MAIL_ACCOUNT_HAS_DATA`, flujo de conexión/reconexión OAuth2 con Google (redirección y retorno), estado con motivo y fecha, aviso permanente de caducidad a 7 días, ruta y menú con guarda, i18n, pruebas unitarias y Playwright en escritorio y móvil. Excluido: correos sincronizados y adjuntos (HIST-031), filtros (HIST-032), cualquier cambio de backend/OpenAPI, contraseñas o tokens en la interfaz.

## Situación actual · Análisis (L)

- Backend `mailbox` ya implementado y en OpenAPI/cliente generado (`MailboxService`): `GET /api/v1/mailbox/accounts?page=&size=` (`MailAccountPageResponse` con `content`, `page`, `size`, `totalElements`, `totalPages`), `GET /accounts/{id}`, `POST /accounts` (`{name, groupId}`), `PUT /accounts/{id}` (`{name, status?, version}`), `DELETE /accounts/{id}`, `POST /accounts/{id}/authorize` (`AuthorizationUrlResponse.authorizationUrl`). El callback OAuth2 redirige a `${APP_FRONTEND_URL}/mantenimiento/correo?result=<CONNECTED|DENIED|ERROR>&account=<id o vacío>` (DESIGN-019).
- `MailAccountResponse`: `id`, `name`, `email?`, `groupId`, `status` (`PENDING_AUTH`, `CONNECTED`, `ERROR`, `DISABLED`), `connectedAt?`, `lastErrorAt?`, `lastErrorMessage?`, `createdAt?`, `version?`. Nunca incluye token ni contraseña. `lastErrorMessage` es un motivo estable (`MAIL_ACCOUNT_EMAIL_DUPLICATED`, `MAIL_ACCOUNT_EMAIL_MISMATCH`, `MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED`, `MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR`; `docs/api/error-codes.md`).
- Frontend: `/mailbox` es un placeholder sin guarda y `MENU_CONFIG.mailbox.route` apunta a `/mailbox`; no existe feature `mailbox` ni fichero i18n propio. Ya existen: `AccessService`/`moduleAccessGuard('mailbox')`, `UserGroupSelectComponent`, `group-tree` (`normalizeGroupTree`, `findNode`), `GroupsService.tree` (`GET /api/v1/groups/tree`), `EditVersionService`, `ConfirmDialogService`, `ServerFieldErrorsService`/`FieldErrorComponent`, `LocalizedDatePipe`, `ViewportService`, `LoadingStateComponent`/`ErrorStateComponent`/`EmptyStateComponent`/`PageHeaderComponent`, `NotificationService`, `errorInterceptor` (401/403/404 centralizados, 400 por campo, 409 con `OPTIMISTIC_LOCK_CONFLICT` y recarga, resto de códigos traducidos) y `errors.json` con los códigos `MAIL_ACCOUNT_*`. `@Playwright/test` 1.66.1 y el Chromium del contenedor están disponibles (DESIGN-027).

## Solución (Completo)

### 1. Rutas, menú, guarda e i18n

- `app.routes.ts`: dentro de `mantenimiento`, añadir hija `correo` con `pathMatch: 'full'`, `canActivate: [moduleAccessGuard('mailbox')]` y `loadComponent` lazy a `MailAccountsPageComponent`. `pathMatch: 'full'` hace que `/mantenimiento/correo/mensajes` (HIST-031) sea una ruta distinta y no la capture (CA2). Retirar el placeholder `/mailbox`; `MENU_CONFIG.mailbox.route` pasa a `/mantenimiento/correo` (el menú ya filtra por `AccessService.canRead('mailbox')`). No se toca `/mail-filters` (HIST-032).
- i18n: crear `public/i18n/{es,en}/mailbox.json` con todos los textos visibles, `aria-label`, estados, motivos de último error, avisos y diálogos, con la misma estructura; registrar `mailbox` en `FeatureTranslocoLoader.FEATURE_TRANSLATION_FILES` y ampliar `translation-catalog.spec.ts` (`FEATURES` y claves esperadas). Los códigos HTTP `MAIL_ACCOUNT_*` ya están en `errors.json`; los motivos de `lastErrorMessage` y sus explicaciones viven en `mailbox.json` (`mail.lastError.<CODE>` y explicación adicional para duplicado/desajuste). Todos los textos visibles pasan por `transloco` (CA11).
- No se añaden iconos nuevos si no hacen falta; si se usa alguno, se registra en `AppIconsService` sin fuentes ni assets externos.

### 2. Acceso a API y utilidades puras (`features/mailbox`)

- `MailboxApiService` (root, encapsula `MailboxService` generado, sin `HttpClient` en componentes): `list(page, size, context?)`, `get(id, context?)`, `create(body, context?)`, `update(id, body, context?)`, `remove(id, context?)` y `authorize(id, context?)`. En `POST`/`PUT`/`DELETE` resuelve el token CSRF con `CsrfTokenService` (`getToken()` o un único `refresh()` por `GET /api/v1/ping`), envía `X-XSRF-TOKEN` y propaga `HttpContext` para errores/recarga.
- `mail-account.ts` (funciones puras tipadas, sin `any`): normaliza `MailAccountResponse` (campos opcionales/nulos, `id`/`groupId`/`version` válidos, descarta o degrada lo inválido), estados conocidos y etiqueta/traducción (`mail.status.<STATUS>`), clase de color accesible por estado (`PENDING_AUTH` neutro, `CONNECTED` éxito, `ERROR` error, `DISABLED` apagado con texto siempre visible), motivo de último error conocido → clave `mail.lastError.<CODE>` y explicación (desconocido → mensaje genérico traducido, nunca el código crudo), opciones de estado permitidas en edición según estado actual y si hay conexión previa (`email`/`connectedAt`), y parseo estricto de `result`/`account` de la URL (`CONNECTED|DENIED|ERROR`, id entero positivo).
- `ExternalNavigator` (`core/navigation/external-navigator.service.ts`, root): encapsula la navegación externa (`window.location.assign`) detrás de un servicio inyectable para poder simularla en pruebas sin tocar `window`. Solo se navega si la URL devuelta por `authorize` es absoluta `https:`; en caso contrario se avisa con `NotificationService` y no se redirige.
- `SILENCED_ERROR_CODES` en `core/errors/error-context.ts` (`HttpContextToken<readonly string[]>`, por defecto `[]`): en `errorInterceptor`, para códigos listados en el contexto en las ramas genéricas de `400` sin `fieldErrors`, `409` distinto de `OPTIMISTIC_LOCK_CONFLICT` y otros `4xx`, se omite el aviso genérico y se relanza el error para que la pantalla lo gestione; 401/403/404, validación por campo y conflictos optimistas conservan su comportamiento central. Se usa solo para `MAIL_ACCOUNT_HAS_DATA` en el borrado. Pruebas del token en `error.interceptor.spec.ts`.

### 3. Pantalla de cuentas (`MailAccountsPageComponent`)

- Smart component standalone, OnPush, signals; al iniciar carga en paralelo `GET /api/v1/groups/tree` (nombres de grupo y selector de alta; fallo no bloquea el listado y se muestra «grupo no disponible») y `GET /api/v1/mailbox/accounts?page=&size=` con paginador de servidor (defecto 20, opciones 10/20/50; al cambiar página/tamaño se vuelve a pedir). Estados de carga, vacío, error con reintento con los componentes compartidos.
- Aviso permanente (siempre visible, ambos roles) `role="note"`/texto traducido: si la aplicación de Google está en modo de pruebas, la conexión caduca a los 7 días (CA6).
- Listado (CA3): en escritorio (`ViewportService.isDesktop()`) tabla Material con columnas nombre, email (vacío si aún no conectada), grupo, estado (etiqueta de color con texto), fecha de conexión (`LocalizedDatePipe`, «—» si no hay) y último error (descripción traducida; en `ERROR` incluye fecha `lastErrorAt`), más acciones; en móvil tarjetas `<dl>` con los mismos datos y sin desbordamiento a 360 px. Paginación compartida.
- Acciones por fila/tarjeta (solo visibles si `AccessService.canWrite('mailbox')`, es decir `ADMIN`; `READER` no ve crear/editar/eliminar/conectar): «Detalle», «Conectar» (`PENDING_AUTH`), «Reconectar» (`CONNECTED`/`ERROR`), «Editar», «Eliminar». Enlace a sus correos para ambos roles: `/mantenimiento/correo/mensajes?account=<id>` (HIST-031; su ruta la crea esa historia). `READER` ve un aviso traducido de solo lectura (`role="status"`).
- Conexión (CA5/CA6): «Conectar»/«Reconectar» llama a `POST /api/v1/mailbox/accounts/{id}/authorize`; deshabilita el botón mientras espera; con `authorizationUrl` válida (`https`) navega con `ExternalNavigator`; un error (p. ej. `MAIL_ACCOUNT_INVALID_STATE_TRANSITION`, red, permiso) lo muestra el interceptor central y no navega. `DISABLED` no muestra botón.
- Retorno del callback (CA5): al iniciar la pantalla se leen una sola vez los query params `result` y `account` con parseo estricto: `CONNECTED` muestra aviso de éxito (`role="status"`); `DENIED` aviso de permiso denegado (`role="alert"`); `ERROR` aviso de error con la causa traducida si procede (`role="alert"`). Para la causa, si `account` es un id válido se consulta `GET /api/v1/mailbox/accounts/{id}` (sirve aunque la cuenta esté fuera de la página actual) y se usa su `lastErrorMessage`; si no hay id válido o no hay motivo, mensaje genérico. Siempre se refresca el listado; después se limpian `result` y `account` con `router.navigate([], { relativeTo, queryParams: {}, replaceUrl: true })` sin recargar la página ni perder el aviso. Parámetros desconocidos se ignoran; nunca se muestran valores crudos de la URL.
- Detalle (alcance «listado y detalle»): diálogo `MailAccountDetailDialogComponent` que carga `GET /api/v1/mailbox/accounts/{id}` y muestra nombre, email, grupo, estado, fecha de creación, fecha de conexión, último error (motivo y fecha) y enlace a correos; estados de carga/error con reintento; se cierra al navegar por 401/403/404 (pantalla uniforme). Un 404 en cualquier carga o acción lleva a `/not-found` por el interceptor (CA9).
- Seguridad (CA8): no hay campos ni controles de contraseña ni token; no se leen, muestran ni almacenan tokens, contraseñas ni credenciales en componentes, estado, `localStorage`/`sessionStorage`, URL o logs; las pruebas lo verifican.

### 4. Operaciones `ADMIN` y conflictos

- `MailAccountFormDialogComponent` (diálogo Material, Reactive Forms, un componente con modo `create`/`edit`): nombre obligatorio no blanco (máx. 120) validado en cliente con `FieldErrorComponent`. En alta, selector de grupo obligatorio del subárbol visible reutilizando `UserGroupSelectComponent` con `GET /groups/tree`; envía `POST /accounts` y el resultado queda `PENDING_AUTH` (CA4). En edición, selector de estado con las opciones válidas (`DISABLED` desde cualquier estado; desde `DISABLED`, `PENDING_AUTH` o `CONNECTED` según haya conexión previa) y `version` de `EditVersionService` con clave `mail-account:<id>`; envía `PUT /accounts/{id}` y el backend sigue siendo la validación definitiva (`MAIL_ACCOUNT_INVALID_STATE_TRANSITION` se muestra traducido). Ambos envían `FIELD_ERRORS_CONTROL` para marcar `400 VALIDATION_ERROR` por campo.
- `OPTIMISTIC_LOCK_CONFLICT` en edición: el interceptor abre la confirmación de recarga; el callback de `OPTIMISTIC_LOCK_RELOAD` consulta `GET /accounts/{id}` para actualizar `version` en `EditVersionService` y en el formulario, conserva los valores escritos y permite reintentar sin cerrar el diálogo. No se llama a `window.location.reload`.
- Eliminar (CA7): solo `ADMIN`; `ConfirmDialogService` pide confirmación (tono `warn`, textos traducidos) y envía `DELETE /accounts/{id}` con `SILENCED_ERROR_CODES` en el contexto (`MAIL_ACCOUNT_HAS_DATA`). En éxito se refresca el listado (si la página queda vacía se retrocede una página). Si responde 409 `MAIL_ACCOUNT_HAS_DATA`: si la cuenta no está `DISABLED`, segundo `ConfirmDialogService` explica que solo puede deshabilitarse y ofrece «Deshabilitar» como confirmación (tono `warn`), que envía `PUT /accounts/{id}` con `status: 'DISABLED'` y la `version` actual y refresca; si ya está `DISABLED`, aviso traducido de que tiene datos y ya está deshabilitada. Los diálogos se cierran sin resultado cuando el error provoca navegación global (401, 403 distinto de CSRF, 404).
- Tras alta/edición/borrado/deshabilitación se refresca el listado y los grupos sin recargar la página; se conservan página y tamaño salvo página vacía tras borrado.

### 5. Pruebas

- **Unitarias (Vitest)**: `MailboxApiService` (list/get/create/update/remove/authorize, cabecera CSRF con cookie y refresco `ping`, `HttpContext`, propagación de errores); `mail-account.ts` (normalización, estados, motivos conocidos/desconocidos, opciones de edición, parseo de `result`/`account`); `ExternalNavigator`; `errorInterceptor` con `SILENCED_ERROR_CODES` (409 silenciado sin aviso, 404/403/401 siguen navegando, otros 409 avisan); `MailAccountsPageComponent` (carga, paginación, estados, tabla/cards, `READER` sin acciones, `ADMIN`, aviso permanente, resultado del callback con y sin causa, limpieza de URL con `replaceUrl`, refresco, conectar/reconectar y URL inválida, borrado con confirmación, `MAIL_ACCOUNT_HAS_DATA` ofreciendo deshabilitar y ya deshabilitada, 404, detalle); `MailAccountFormDialogComponent` (validaciones, límites, grupo obligatorio en alta, opciones de estado, 400 por campo, `version` enviada, conflicto con recarga conservando valores, cierre al navegar); `MailAccountDetailDialogComponent`. Actualizar `app.routes.spec.ts` (ruta `mantenimiento/correo` lazy y guardada, sin placeholder `/mailbox`, `/mantenimiento/correo/mensajes` no capturada), `menu.service.spec.ts` (ruta `/mantenimiento/correo`) y `translation-catalog.spec.ts`.
- Cobertura ≥ 80 % del código nuevo/modificado; `npm run verify` (lint + tests con cobertura + build de producción) debe pasar (CA1, CA11).
- **Playwright `e2e/mailbox.spec.ts`** en `desktop-chromium` y `mobile-chromium` con API simulada (`/auth/me`, `/me/modules` con `ADMIN`, `READER` y `NO_ACCESS`, `/api/v1/groups/tree`, `/api/v1/mailbox/accounts*`, CSRF cookie `XSRF-TOKEN`) y Google simulado interceptando `https://accounts.google.com/**` con `page.route` para devolver la redirección a `/mantenimiento/correo?result=…&account=…` sin red externa (RSK-199): navegación desde el menú, alta de cuenta, conexión correcta con resultado y parámetros limpiados, consentimiento denegado, error con causa, email duplicado y desajuste explicados, `ERROR` con motivo/fecha y «Reconectar», edición con `version` y conflicto optimista, borrado con confirmación, borrado con datos ofreciendo deshabilitar, `READER` sin acciones, sin rol en `mailbox` redirigido a `/forbidden` y menú oculto, 404 a `/not-found`, enlace a correos, aviso permanente, sin overflow a 360 px, sin campos de contraseña/token, axe sin violaciones graves/críticas y navegación por teclado/foco visible en diálogos.

### 6. Documentación

- `frontend/README.md`: nueva sección de la pantalla de cuentas de correo (ruta y menú, guarda y roles, listado/detalle, alta/edición con `version`, borrado y `MAIL_ACCOUNT_HAS_DATA`, flujo OAuth2 y retorno con `result`/`account`, aviso de 7 días, i18n con `mailbox.json`, `SILENCED_ERROR_CODES`/`ExternalNavigator` y pruebas). Sin cambios en `backend/README.md`, OpenAPI ni `docs/api/error-codes.md` (no hay cambios de API).

### 7. Orden de etapas

El orden estándar encaja: `dev` (tandas 1 y 2) → `devops` (Feature siempre; no cambia config/Docker/dependencias, verifica artefactos existentes en `dind` y mide versiones de imagen, salud, tamaños, arranque y 0 secretos) → `verify` → `review` → G2. Sin desviaciones ni ADR nuevo.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `frontend/src/app/features/mailbox/**` | Nueva feature: `mailbox-api.service.ts`, `mail-account.ts`, `mail-accounts-page.component.ts`, `mail-account-form-dialog.component.ts`, `mail-account-detail-dialog.component.ts` y sus `*.spec.ts`. |
| `frontend/src/app/app.routes.ts` | Ruta hija `mantenimiento/correo` lazy con `moduleAccessGuard('mailbox')` y `pathMatch: 'full'`; se retira el placeholder `/mailbox`. |
| `frontend/src/app/core/menu/menu-config.ts` | `mailbox.route` pasa a `/mantenimiento/correo`. |
| `frontend/src/app/core/errors/error-context.ts`, `error.interceptor.ts` | Token `SILENCED_ERROR_CODES` para códigos gestionados por la pantalla; pruebas en `error.interceptor.spec.ts`. |
| `frontend/src/app/core/navigation/external-navigator.service.ts` | Navegación externa inyectable (con validación `https`) y su prueba. |
| `frontend/src/app/core/i18n/feature-transloco-loader.ts`, `frontend/public/i18n/{es,en}/mailbox.json` | Registro del nuevo fichero de traducciones y textos de la feature. |
| `frontend/README.md` | Documentación de la pantalla, roles, flujo OAuth2, i18n y pruebas. |
| Pruebas existentes y nuevas | `app.routes.spec.ts`, `menu.service.spec.ts`, `translation-catalog.spec.ts`, `error.interceptor.spec.ts`, specs de la feature y `frontend/e2e/mailbox.spec.ts`. |
| APIs consumidas (ya existentes) | `GET /api/v1/mailbox/accounts`, `GET/PUT/DELETE /api/v1/mailbox/accounts/{id}`, `POST /api/v1/mailbox/accounts`, `POST /api/v1/mailbox/accounts/{id}/authorize`, `GET /api/v1/groups/tree`, `GET /api/v1/me/modules` y `GET /api/v1/ping` (CSRF). |
| Backend, OpenAPI, datos, dependencias, despliegue | Sin cambios. |

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo.
- API pública: No (solo consumo de endpoints existentes; sin cambios de backend/OpenAPI).
- Modelo de datos: No.
- Seguridad: No en backend; la pantalla aplica guarda de ruta, ocultación de acciones por rol, no maneja contraseñas ni tokens, valida la URL de redirección como `https` y no guarda datos sensibles.
- Más de un módulo: No (solo frontend; ajustes en routing/menú/i18n/errors compartidos y nueva feature `mailbox`).
- Merece ADR: No (se reutilizan ADR-015, ADR-025 y ADR-026).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-193 | La causa de `result=ERROR` vive en `lastErrorMessage` del detalle y la cuenta puede no estar en la página actual del listado o no existir. | Media | Consultar `GET /accounts/{id}` con id numérico válido solo para mostrar la causa; si no hay id/motivo, mensaje genérico traducido; 404 sigue llevando a `/not-found` (CA9). |
| RSK-194 | El interceptor mostraría un aviso de `MAIL_ACCOUNT_HAS_DATA` además del diálogo con la acción de deshabilitar. | Media | Contexto `SILENCED_ERROR_CODES` solo para esa petición; pruebas de que el resto de errores y navegaciones no cambian. |
| RSK-195 | La URL devuelta por `authorize` podría no ser `https` o provocar una redirección no deseada; en pruebas no debe tocarse `window.location`. | Media | `ExternalNavigator` inyectable y validación de URL absoluta `https` antes de navegar; pruebas unitarias y simulación de Playwright interceptando `https://accounts.google.com/**`. |
| RSK-196 | Reutilizar `UserGroupSelectComponent` y `group-tree` de `features/users`/`features/groups` acopla features. | Baja | Reutilización sin modificar componentes existentes (mismo criterio que `group-tree` en usuarios); funciones puras tipadas y pruebas propias de la feature. |
| RSK-197 | Etiquetas de estado con color insuficiente o solo color sin texto (WCAG). | Media | Texto traducido siempre presente, tokens de color Material con contraste y comprobación axe en Playwright (escritorio y móvil). |
| RSK-198 | Tras `OPTIMISTIC_LOCK_CONFLICT` se reintenta con una versión obsoleta o se pierden los valores del formulario. | Media | `OPTIMISTIC_LOCK_RELOAD` recarga solo `GET /accounts/{id}`, actualiza `EditVersionService` y la versión del formulario, conserva valores y permite reintentar; pruebas unitarias y e2e. |
| RSK-199 | El e2e de conexión navega a Google real y falla sin red o de forma no determinista. | Media | Interceptar `https://accounts.google.com/**` con `page.route` y devolver la redirección local de callback; ninguna prueba sale a Internet. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | TANDA |
|---|---|---|---|
| 1 | Rutas y menú: hija lazy `mantenimiento/correo` con `moduleAccessGuard('mailbox')` y `pathMatch: 'full'`, retirar placeholder `/mailbox`, `MENU_CONFIG.mailbox` a `/mantenimiento/correo`; actualizar `app.routes.spec.ts` y `menu.service.spec.ts`. | Frontend | 1 |
| 2 | i18n: crear `public/i18n/{es,en}/mailbox.json` (textos, estados, motivos de error, avisos, diálogos y `aria-label`), registrarlo en `FeatureTranslocoLoader` y ampliar `translation-catalog.spec.ts`. | Frontend | 1 |
| 3 | `MailboxApiService` con CSRF y `HttpContext`, utilidades puras `mail-account.ts` (normalización, estados, motivos, transiciones y parseo de URL), `ExternalNavigator` y `SILENCED_ERROR_CODES` en `error-context`/`error.interceptor`, con pruebas unitarias. | Frontend | 1 |
| 4 | `MailAccountsPageComponent` con listado paginado (tabla escritorio, tarjetas móvil), estados, etiquetas de estado, nombres de grupo, aviso permanente de 7 días, enlace a correos, visibilidad por rol y `MailAccountDetailDialogComponent`, con pruebas unitarias. | Frontend | 1 |
| 5 | Flujo de conexión/reconexión (`POST /{id}/authorize` + `ExternalNavigator`) y retorno del callback (`result`/`account`, causa vía detalle, refresco, limpieza de URL) integrado en la pantalla, con pruebas unitarias. | Frontend | 2 |
| 6 | `MailAccountFormDialogComponent` de alta y edición (Reactive Forms, selector de grupo visible, estados válidos, `version`, 400 por campo, conflicto optimista con recarga) y pruebas unitarias. | Frontend | 2 |
| 7 | Borrado con confirmación y flujo `MAIL_ACCOUNT_HAS_DATA` (explicación y oferta de deshabilitar), refresco tras mutaciones y pruebas unitarias. | Frontend | 2 |
| 8 | `e2e/mailbox.spec.ts` en escritorio y móvil con API y Google simulados: alta, conexión correcta, denegada, error, email duplicado/desajuste, borrado con datos, roles/guarda, 404, enlace a correos, aviso de 7 días, 360 px, axe y teclado. | Frontend | 2 |
| 9 | Actualizar `frontend/README.md` (ruta, arquitectura, roles, flujo OAuth2, borrado con datos, i18n y pruebas). | Frontend | 2 |
| 10 | `devops`: en `dind`, build/arranque de artefactos existentes sin cambios de config/Docker; medir versiones de imagen, salud, tamaños, arranque y 0 secretos; sección Operación del REPORT. | Operación | — |
| 11 | `verify` (gates 1–8 y 11; 9–10 no aplican a Feature), cobertura ≥ 80 % y `review` (trazabilidad y ficha G2). | Frontend/Calidad | — |

Etapas: dev ✔ (tanda 1: tareas 1–4; tanda 2: tareas 5–9) · devops: Sí (Feature siempre; sin ficheros de despliegue nuevos; mide versiones de imagen, salud, tamaños, arranque y secretos en `dind`) · verify ✔ · review ✔.

## Trazabilidad

Origen `docs/backlog/HIST-030.md` (CA1–CA11) → `DESIGN-030` → tareas 1–11 → pruebas unitarias y `e2e/mailbox.spec.ts` → `REPORT-030`. Dependencias verificadas en `DESIGN-019` (API `mailbox`, retorno OAuth2 con `result`/`account` y códigos de motivo), `DESIGN-024` (frontend, errores centralizados, CSRF, `EditVersionService` y componentes compartidos), `DESIGN-025` (sesión, `authGuard`, `moduleAccessGuard`) y `DESIGN-027` (patrón de ruta hija lazy, tabla/tarjetas, conflicto optimista y pruebas Playwright con `dind`). Sin ADR nuevo.
