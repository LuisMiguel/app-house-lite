# DESIGN-026

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Pantalla de mantenimiento de módulos en `frontend/`: listado en `/mantenimiento/modulos`, detalle en `/mantenimiento/modulos/:code` con solo lectura para `READER` y edición para `ADMIN` (nombre, descripción y activo con `version`), guarda de ruta por rol, menú actualizado sin recargar, confirmación al desactivar y recarga tras conflicto optimista, con i18n, pruebas unitarias y Playwright. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Solo `frontend/`: `core/access.service.ts` (carga cacheada single-flight, `reload`, `reset`), nueva guarda `moduleAccessGuard`, rutas y menú (`modules` pasa a `/mantenimiento/modulos`, se retira su placeholder), extensión opcional de `DataTableComponent` y `FieldErrorComponent`, feature `features/modules` (servicio API, listado y detalle/edición), i18n (`modules.json` es/en), `e2e/modules.spec.ts` y `README.md`. Sin cambios de backend, OpenAPI, datos, dependencias ni despliegue. |
| **Riesgos que aceptas** | RSK-168 (Media): códigos de sistema duplicados en frontend al no exponer la API la marca `system`; el 409 del backend sigue siendo la autoridad. RSK-169 (Media): caché de acceso obsoleta tras cambio de sesión/permisos. RSK-170 (Media): la extensión de componentes compartidos afecte a usos existentes. RSK-171 (Media): la recarga por conflicto deje versión/línea base incoherentes. RSK-172 (Media): navegadores de Playwright no disponibles en el contenedor. |
| **Te señalo** | Sin ADR nuevo: se apoya en ADR-014 (catálogo/sistema), ADR-025 (stack frontend) y ADR-026 (sesión/guarda). Sin dependencias ni versiones nuevas: no aplica OSV ni Context7. `subagent` está disponible: orquestación automática. `devops` se ejecuta por ser Feature sin artefactos de despliegue nuevos. Orden estándar sin desviaciones. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona responsable (nombre no indicado en la respuesta) · 2026-12-27 · Aprobado |

## Metadatos (L)

Origen: `docs/backlog/HIST-026.md` · Loop: Feature · Modo: Completo · PR: pendiente (se abre tras el primer commit de `dev`) · ADR: no nuevo (ADR-014, ADR-025, ADR-026) · Fecha: 2026-12-27

## Alcance (L)

Incluido: listado, detalle y edición de módulos del catálogo, guarda de ruta por rol `modules`, entrada de menú `/mantenimiento/modulos`, confirmación al desactivar módulos de negocio, protección de módulos del sistema, gestión de errores de campo y conflicto de versión, recarga de listado/menú sin recargar página, componentes compartidos de estado, i18n es/en, pruebas unitarias y Playwright (escritorio y móvil, con accesibilidad) y actualización de `frontend/README.md`. Excluido: alta y baja de módulos, asignación de roles (HIST-028), cambios de backend/OpenAPI, esquema de datos, dependencias y artefactos de despliegue.

## Situación actual · Análisis (L)

- HIST-012, HIST-024 y HIST-025 están implantadas: el backend expone `GET /api/v1/modules`, `GET /api/v1/modules/{code}` y `PUT /api/v1/modules/{code}` (cabecera `X-XSRF-TOKEN`; cuerpo `name`, `description`, `active`, `version`; `code` inmutable; `409 SYSTEM_MODULE_PROTECTED` y `409 OPTIMISTIC_LOCK_CONFLICT`), y el cliente generado (`ModulesService`) ya los incluye. Los cuatro módulos de sistema (`users`, `groups`, `modules`, `access-logs`) se declaran en backend en `DeclaredModule`; la API no expone marca `system`.
- El frontend tiene rutas lazy para los seis módulos con `ModulePlaceholderComponent` y la de `modules` apunta a `/modules`. El menú se construye desde `AccessService` (`canRead`/`canWrite`), que hoy solo expone `load()` sin caché; no hay guarda por rol de módulo. `MainLayoutComponent` llama a `load()` al crearse.
- Existen `DataTableComponent` (tabla paginada que pasa a tarjetas por debajo de `md`, con estados de carga/vacío/error compartidos), `PageHeaderComponent`, `ConfirmDialogService`, `EditVersionService`, `ServerFieldErrorsService`, interceptores CSRF/errores (`400 VALIDATION_ERROR` por campo, `404` a `/not-found`, `409` traducido, `OPTIMISTIC_LOCK_CONFLICT` con recarga vía `OPTIMISTIC_LOCK_RELOAD`) y `FieldErrorComponent` (hoy solo muestra errores de servidor). `DataTableComponent` no admite acción por fila/tarjeta.
- `AccessService` no espera a la carga antes de resolver un guard ni permite invalidar la caché al cambiar de sesión; `MainLayoutComponent` crea un nuevo `load()` cada vez que se monta.
- Definition of Ready: origen, alcance, 12 criterios de aceptación, prioridad Media y dependencias HIST-012/HIST-024/HIST-025 implantadas. Cumple.

## Solución (Completo)

### 1. Acceso, guarda de ruta y menú

- `AccessService`: sustituir el uso directo de `load()` por `ensureLoaded()` (single-flight con `shareReplay`; devuelve la carga en curso o `of(undefined)` si ya está cargada; un error deja la carga reintentable), `reload()` (fuerza nueva petición a `GET /api/v1/me/modules`, conserva los roles previos si falla y actualiza al recibir la respuesta) y `reset()` (limpia estado y marca de cargada para cambiar de sesión). Mantener `role`, `canRead`, `canWrite` y las señales de carga/error.
- `MainLayoutComponent`: usar `ensureLoaded()` y registrar `reset()` al destruirse (`DestroyRef`) para no arrastrar roles entre sesiones. Actualizar `access.service.spec.ts`, `menu.service.spec.ts` y `home.component.spec.ts`.
- Nueva guarda funcional `moduleAccessGuard(code: string): CanActivateFn` (en `core/`): espera a `access.ensureLoaded()`, devuelve `true` si `canRead(code)` y `UrlTree` a `/forbidden` (con `state.code = 'FORBIDDEN'`) si no; ante error de carga devuelve `false` (el interceptor central ya navega en 401/403/404 o avisa en 5xx).
- Menú: `MENU_CONFIG.modules.route` pasa a `/mantenimiento/modulos`; la home lo hereda por `MenuService`. Se elimina la ruta placeholder `/modules`.
- Rutas (`app.routes.ts`): dentro del layout protegido, ruta padre sin componente `mantenimiento` con hijas lazy `modulos` (`ModulesListPageComponent`) y `modulos/:code` (`ModuleDetailPageComponent`), ambas con `canActivate: [moduleAccessGuard('modules')]`; el wildcard sigue llevando a `/not-found`. Actualizar `app.routes.spec.ts` (los casos con guarda deben responder a `/api/v1/me/modules` antes de esperar la navegación) y `menu.service.spec.ts`.

### 2. Cliente API de la feature y CSRF

- `features/modules/modules-api.service.ts` encapsula el `ModulesService` generado (ninguna componente usa `HttpClient` directamente):
  - `list()` → `GET /api/v1/modules`; `get(code)` → `GET /api/v1/modules/{code}`.
  - `update(code, body, context)` → `PUT /api/v1/modules/{code}` con `UpdateModuleRequest` (`name`, `description`, `active`, `version`, sin `code`). Resuelve el token CSRF con `CsrfTokenService.getToken()` y, si falta, refresca con `refresh()` (patrón de `logout`) antes de enviar la cabecera `X-XSRF-TOKEN` que exige el contrato generado; propaga el `HttpContext` recibido (errores de campo y recarga de conflicto). Un `CSRF_TOKEN_INVALID` sigue gestionándose en `csrfInterceptor`.
- `features/modules/module-system-codes.ts`: constante única `SYSTEM_MODULE_CODES = ['users', 'groups', 'modules', 'access-logs']` y helper `isSystemModule(code)`; documentada como espejo de `DeclaredModule` y mitigada por prueba y por el 409 del backend.
- Tipado estricto con los modelos generados (`ModuleResponse`, `UpdateModuleRequest`), sin `any`.

### 3. Listado (`/mantenimiento/modulos`)

- `ModulesListPageComponent` (standalone, OnPush, lazy): `PageHeaderComponent` con título/subtítulo i18n (sin botones de crear ni borrar, CA9) y `DataTableComponent`.
- Carga `modulesApi.list()` al iniciar con señales `loading`, `rows`, `errorKey`; usa los estados compartidos de `DataTableComponent`: carga (`LoadingStateComponent`), vacío (`EmptyStateComponent` con `modules.list.empty`), error (`ErrorStateComponent` con `modules.errors.load` y reintento que repite la petición).
- Columnas: `code`, `name`, `description` y `active` formateada como texto traducido (`modules.status.active` / `modules.status.inactive`) reactivo al idioma activo; etiquetas de cabecera i18n. La tabla muestra tarjetas por debajo de `md` (comportamiento existente de `DataTableComponent`).
- `DataTableComponent` gana entradas opcionales retrocompatibles: `actionLabelKey` (por defecto `null`) y salida `rowAction`; si hay acción, añade columna «Acciones» (`shared.table.actions`) con botón accesible por fila en escritorio y botón por tarjeta en móvil. El listado emite la fila y navega a `/mantenimiento/modulos/:code` (solo si `code` es texto no vacío). Sin acción, el componente se comporta igual que antes.

### 4. Detalle y edición (`/mantenimiento/modulos/:code`)

- `ModuleDetailPageComponent` (standalone, OnPush, lazy) recibe `code` por input binding de ruta, carga `modulesApi.get(code)` y muestra `LoadingStateComponent` / `ErrorStateComponent` con reintento (`modules.errors.load`). Un 404 lo lleva el interceptor a la pantalla uniforme `/not-found`.
- Cabecera con título i18n y enlace «Volver al listado»; sin botones de crear ni borrar. El código se muestra como campo de solo lectura bloqueado (no editable y fuera del cuerpo de la petición).
- Rol: `READER` (`!canWrite('modules')`) ve el detalle en solo lectura (código, nombre, descripción y estado traducidos, con aviso `modules.detail.readOnly`); `ADMIN` ve el formulario de edición (Reactive Forms, tipado estricto):
  - Controles: `name` (obligatorio no blanco, máx. 120), `description` (opcional, máx. 500) y `active` (`mat-slide-toggle`). Validadores de cliente traducidos mediante la extensión de `FieldErrorComponent` (ver §6).
  - Módulos de sistema: el interruptor `active` aparece deshabilitado con la explicación `modules.form.systemProtected` asociada por `aria-describedby`; nombre y descripción siguen editables (el backend solo protege la desactivación). Un `409 SYSTEM_MODULE_PROTECTED` recibido igualmente se traduce con `errors.SYSTEM_MODULE_PROTECTED` mediante el `NotificationService` central (CA6).
  - `FieldErrorComponent` junto a `name` y `description`; los `400 VALIDATION_ERROR` con `fieldErrors` se aplican al formulario pasando `FIELD_ERRORS_CONTROL` en el `HttpContext` de la petición (limpiando errores de servidor previos antes de guardar).

### 5. Guardado, versión, confirmación y conflicto

- `EditVersionService` con clave `module:<code>`: al cargar/recargar el detalle se registra la `version` recibida; el `PUT` se construye con `withVersion(key, { name, description, active })` (nombre y descripción recortados; descripción vacía como `''`) y, tras el 200, se actualiza con `applySaved(key, saved)` y se refresca la línea base del módulo.
- Antes de guardar, si el módulo es de negocio, estaba activo en la última línea base y el formulario envía `active = false`, se abre `ConfirmDialogService` con `confirmTone: 'warn'`, título `modules.confirm.deactivateTitle` y mensaje `modules.confirm.deactivateMessage` («quedará oculto para todos los usuarios»). Si se cancela, no se envía petición y el control `active` vuelve a `true`; reactivar no pide confirmación.
- Botón Guardar deshabilitado mientras se guarda; si el formulario es inválido se marcan los controles como tocados y no se envía. En éxito se actualiza el detalle con la respuesta y se llama a `AccessService.reload()` para refrescar el menú sin recargar la página (un módulo desactivado desaparece del menú); al volver al listado este se recarga con `GET /api/v1/modules` (datos al día sin recargar navegador).
- Contexto de la petición: `FIELD_ERRORS_CONTROL = form` y `OPTIMISTIC_LOCK_RELOAD = recalcular`. Ante `409 OPTIMISTIC_LOCK_CONFLICT` el interceptor abre el diálogo existente; si se acepta «Recargar», el callback hace `GET /api/v1/modules/{code}`, actualiza la línea base y la `version` en `EditVersionService` **sin tocar los valores ni el estado sucio del formulario** (no se pierde lo escrito); el siguiente guardado envía la versión nueva. Si el `GET` falla, lo gestiona el interceptor central.
- Tras guardar se mantiene el detalle abierto con los valores guardados; la navegación a lista/menú refleja los cambios.

### 6. i18n y componentes compartidos

- Nuevo `public/i18n/{es,en}/modules.json` con todas las claves de la feature (`modules.title`, `subtitle`, `status.*`, `list.*`, `detail.*`, `form.*`, `confirm.*`, `errors.load`); `shared.json` añade `shared.table.actions`. `FeatureTranslocoLoader.FEATURE_TRANSLATION_FILES` y `translation-catalog.spec.ts` incorporan `modules` y sus claves obligatorias, manteniendo paridad `es`/`en`. Ningún texto visible ni `aria-label` queda fuera de i18n. Los códigos de error (`REQUIRED`, `SIZE`, `SYSTEM_MODULE_PROTECTED`, `OPTIMISTIC_LOCK_CONFLICT`, `VALIDATION_ERROR`, etc.) ya existen en `errors.json`.
- `FieldErrorComponent` amplía su lectura para mostrar también validaciones de cliente con las claves traducidas existentes: `required` → `errors.REQUIRED`, `maxlength`/`minlength` → `errors.SIZE`, `pattern` → `errors.PATTERN`, dando prioridad al error de servidor (`server`) si existe. Retrocompatible con su uso actual.
- `DataTableComponent`: extensión opcional de acción descrita en §3, con pruebas de escritorio y tarjetas.

### 7. Pruebas y documentación (CA1, CA11, CA12)

- Vitest (umbral existente ≥ 80 % global y del código nuevo):
  - `AccessService`: `ensureLoaded` cachea y es single-flight, no duplica peticiones, error reintentable, `reload` fuerza y conserva datos si falla, `reset` limpia; `MainLayoutComponent` destruye y resetea.
  - Guarda `moduleAccessGuard`: `READER`/`ADMIN` pasan, `NO_ACCESS`/sin fila redirige a `/forbidden`, error de carga devuelve `false`, espera a la carga.
  - `ModulesApiService`: URLs/métodos, cabecera `X-XSRF-TOKEN` desde cookie o tras refresco `GET /api/v1/ping`, cuerpo y `HttpContext` propagados.
  - `ModulesListPageComponent`: carga, filas y estado traducido, vacío, error y reintento, acción navega al detalle, sin botones crear/borrar; `DataTableComponent` con y sin acción; `FieldErrorComponent` con validadores de cliente y prioridad del error de servidor.
  - `ModuleDetailPageComponent`: carga y reintento, `READER` solo lectura sin formulario ni guardar, `ADMIN` formulario, código bloqueado y ausente del cuerpo, interruptor deshabilitado con explicación para los cuatro módulos de sistema y habilitado para negocio, validación de cliente, envío de `version` desde `EditVersionService` y actualización con la devuelta, confirmación al desactivar (aceptar envía, cancelar revierte y no envía), reactivación sin confirmación, errores 400 por campo, 409 `SYSTEM_MODULE_PROTECTED` traducido, llamada a `AccessService.reload()` tras guardar y flujo de `OPTIMISTIC_LOCK_CONFLICT` con recarga que conserva lo escrito e invalida/actualiza versión.
  - `app.routes.spec.ts` y `menu.service.spec.ts`: rutas nuevas, guarda y menú `/mantenimiento/modulos`; `translation-catalog.spec.ts` con `modules`.
- Playwright (`e2e/modules.spec.ts` en `desktop-chromium` y `mobile-chromium` a 360 px, API simulada con `page.route`, cookie `XSRF-TOKEN`): para `READER` (entrada de menú, listado con código/nombre/descripción/estado y tarjetas en móvil, detalle solo lectura, sin botones crear/borrar, sin desbordamiento horizontal, axe sin violaciones graves/críticas) y `ADMIN` (formulario, código bloqueado, interruptor de sistema deshabilitado con explicación, confirmación de desactivación con texto de ocultación para todos, `PUT` con `version` y cabecera CSRF, actualización de listado y menú sin recargar, 400 con error junto al campo, `409 SYSTEM_MODULE_PROTECTED` traducido, `409 OPTIMISTIC_LOCK_CONFLICT` con recarga que conserva lo escrito y nuevo intento con versión actualizada, 404 a `/not-found`, axe y sin desbordamiento). `npm run e2e` sigue fuera de `npm run verify`.
- `frontend/README.md`: sección de la pantalla de módulos (rutas, roles y guarda, protección de sistema, versión/conflicto, confirmación, recarga de menú), cambios de `AccessService`/`DataTableComponent`/`FieldErrorComponent`/`ModulesApiService`, sexto fichero i18n `modules.json`, pruebas unitarias y `e2e/modules.spec.ts`.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `frontend/src/app/core/access.service.ts` (+ spec) | `ensureLoaded` single-flight cacheado, `reload`, `reset`; se migran llamadas de `load`. |
| `frontend/src/app/core/layout/main-layout.component.ts` (+ spec) | Usa `ensureLoaded` y `reset` al destruir. |
| `frontend/src/app/core/module-access.guard.ts` (+ spec) | Nueva guarda `moduleAccessGuard(code)` basada en `AccessService`. |
| `frontend/src/app/core/menu/menu-config.ts`, `menu.service.spec.ts`, `home.component.spec.ts` | Ruta de `modules` a `/mantenimiento/modulos`; pruebas migradas. |
| `frontend/src/app/shared/ui/data-table/data-table.component.ts` (+ spec) | Columna/botón de acción opcional en tabla y tarjetas, salida `rowAction`. |
| `frontend/src/app/shared/forms/field-error/field-error.component.ts` (+ spec) | Muestra validadores de cliente (`REQUIRED`/`SIZE`/`PATTERN`) con prioridad del error de servidor. |
| `frontend/src/app/features/modules/**` | Nuevos `module-system-codes.ts`, `modules-api.service.ts`, `modules-list-page.component.ts`, `module-detail-page.component.ts` y specs. |
| `frontend/src/app/app.routes.ts` (+ spec) | Rutas lazy `/mantenimiento/modulos` y `/mantenimiento/modulos/:code` con guarda; se retira placeholder de `/modules`. |
| `frontend/public/i18n/{es,en}/modules.json`, `shared.json`, `core/i18n/feature-transloco-loader.ts`, `translation-catalog.spec.ts` | Textos de la feature, `shared.table.actions`, sexto fichero y comprobación de claves/paridad. |
| `frontend/e2e/modules.spec.ts`, `e2e/fixtures.ts` | Flujos Playwright de lectura y edición en escritorio/móvil, axe, mocks y CSRF. |
| `frontend/README.md` | Documentación de la pantalla, roles/guarda, i18n, componentes y pruebas. |
| Backend, OpenAPI, datos, dependencias, despliegue | Sin cambios. |

APIs consumidas: `GET /api/v1/modules`, `GET /api/v1/modules/{code}`, `PUT /api/v1/modules/{code}` (con `X-XSRF-TOKEN`), `GET /api/v1/me/modules` (recarga de menú) y `GET /api/v1/ping` (refresco CSRF). Sin APIs, códigos de error ni datos nuevos.

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo.
- API pública: **No** (solo consumo de endpoints existentes; sin cambios en backend ni OpenAPI).
- Modelo de datos: **No** (sin tablas, migraciones ni cambios de esquema).
- Seguridad: **Sí** (guarda de ruta por rol, UI según `READER`/`ADMIN`, CSRF en `PUT`, protección de sistema en UI y servidor, sin secretos; se requiere revisión de seguridad).
- Más de un módulo: **No** en backend; un único frontend con áreas `core`/`shared`/`features`, rutas/menú e i18n.
- Merece ADR: **No**; aplica ADR-014 (catálogo y módulos de sistema), ADR-025 (arquitectura frontend, `AccessService`, `EditVersionService`, componentes compartidos) y ADR-026 (sesión y guardas).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-168 | La UI duplica los códigos de sistema (`users`, `groups`, `modules`, `access-logs`) porque la API no expone marca `system`; un cambio futuro en backend podría desincronizarla. | Media | Constante única `SYSTEM_MODULE_CODES` con prueba que fija la lista; el backend sigue siendo la autoridad (`409 SYSTEM_MODULE_PROTECTED` traducido); documentado en README. |
| RSK-169 | La caché de `AccessService` quede obsoleta tras cambiar de sesión o permisos y la guarda/menú permitan ver rutas no autorizadas. | Media | `reset()` al destruir el layout (logout/caducidad) y al cambiar de sesión, `ensureLoaded` esperado por la guarda y `reload` tras guardar; backend autoriza siempre; pruebas unitarias y e2e. |
| RSK-170 | La extensión de `DataTableComponent`/`FieldErrorComponent` regrese componentes existentes. | Media | Nuevas entradas/salidas opcionales compatibles, prioridad del error de servidor intacta, pruebas actuales y nuevas y `npm run verify` completo. |
| RSK-171 | Tras `OPTIMISTIC_LOCK_CONFLICT`, conservar lo escrito deje la versión o la línea base incoherentes y provoque bucles o confirmaciones incorrectas. | Media | El callback de recarga actualiza `EditVersionService` y la línea base desde el servidor sin tocar los controles; pruebas unitarias y e2e de un segundo guardado con la versión nueva. |
| RSK-172 | Los navegadores de Playwright no estén disponibles en el contenedor y CA11 quede sin evidencia ejecutada. | Media | Instalar Chromium en ruta escribible (`PLAYWRIGHT_BROWSERS_PATH`); si no es posible, `verify` lo registra como evidencia ausente y la persona decide en G2. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | `AccessService` con `ensureLoaded`/`reload`/`reset`, `MainLayoutComponent` con `ensureLoaded` y reset al destruir, y migración de specs (`access`, `menu`, `home`, `main-layout`). | Frontend | 1 |
| 2 | Nueva guarda `moduleAccessGuard(code)` con espera de carga, redirección a `/forbidden` y pruebas unitarias. | Frontend | 1 |
| 3 | Extensión opcional de `DataTableComponent` (acción por fila/tarjeta) y de `FieldErrorComponent` (validadores de cliente) con pruebas. | Frontend | 1 |
| 4 | `features/modules`: `module-system-codes.ts`, `modules-api.service.ts` (list/get/update con CSRF y `HttpContext`) y pruebas; `modules.json` es/en, `shared.table.actions`, loader y `translation-catalog.spec.ts`. | Frontend | 1 |
| 5 | `ModulesListPageComponent` con carga, estados compartidos, columnas traducidas, acción de detalle y ausencia de crear/borrar, con pruebas. | Frontend | 2 |
| 6 | `ModuleDetailPageComponent`: detalle `READER` solo lectura y `ADMIN` con formulario, código bloqueado, sistema deshabilitado con explicación, validación y 400 por campo, versión con `EditVersionService`, confirmación de desactivación, recarga por conflicto sin perder lo escrito y `AccessService.reload()` tras guardar, con pruebas. | Frontend | 2 |
| 7 | Rutas `/mantenimiento/modulos` y `/mantenimiento/modulos/:code` con guarda, retirada del placeholder `/modules`, `MENU_CONFIG.modules.route` y actualización de `app.routes.spec.ts`/`menu.service.spec.ts`. | Frontend | 2 |
| 8 | Playwright `e2e/modules.spec.ts` con API simulada para `READER` y `ADMIN` en escritorio y móvil, axe, sin desbordamiento y CSRF; ajustes en `e2e/fixtures.ts`. | Frontend | 2 |
| 9 | Actualización de `frontend/README.md` (pantalla, roles/guarda, componentes, i18n y pruebas). | Frontend | 2 |

Etapas: dev ✔ · devops: Sí (Feature siempre; no hay ficheros de despliegue, variables ni imágenes nuevas. Medirá: que `docker-compose.yml`/Dockerfiles/CI/`.env.example` no cambian, ausencia de secretos y variables de entorno nuevas en el diff, `npm ci` + `npm run build:prod` del frontend y tamaño de bundle resultante —informativo—; no requiere `dind`; deja sección Operación con la evidencia) · verify ✔ · review ✔.

Orden estándar sin desviaciones: G1 → dev (tanda 1 → tanda 2) → devops → verify → review → G2. `subagent` está disponible en el entorno, así que la orquestación será automática.

## Trazabilidad

| Criterio | Cubierto en |
|---|---|
| CA1 | Tareas 1-9; `npm run verify` en `frontend/` |
| CA2 | Tareas 2 y 7 (guarda `moduleAccessGuard('modules')`, ruta y menú `/mantenimiento/modulos`) |
| CA3 | Tareas 3, 4 y 5 (`GET /api/v1/modules`, columnas código/nombre/descripción/estado y tarjetas en `DataTableComponent`) |
| CA4 | Tareas 4 y 6 (`READER` solo lectura, `ADMIN` formulario) |
| CA5 | Tareas 3, 4 y 6 (formulario, código bloqueado, `version` con `EditVersionService`, 400 por campo con `FieldErrorComponent`) |
| CA6 | Tareas 4 y 6 (interruptor deshabilitado y explicación para módulos de sistema; `409 SYSTEM_MODULE_PROTECTED` traducido) |
| CA7 | Tareas 4 y 6 (textos y confirmación antes de desactivar un módulo de negocio) |
| CA8 | Tareas 1, 5 y 6 (`reload` de menú y listado sin recargar; recarga de conflicto conservando lo escrito) |
| CA9 | Tareas 5 y 6 (sin botones de crear ni borrar) |
| CA10 | Tareas 3, 5 y 6 (estados compartidos de carga/vacío/error; 404 a pantalla uniforme) |
| CA11 | Tareas 1-7 (unitarias) y 8 (Playwright escritorio/móvil, `READER`/`ADMIN`, axe) |
| CA12 | Tareas 1-9 (cobertura ≥ 80 % del código nuevo, todo por i18n en tarea 4, sin secretos) |
