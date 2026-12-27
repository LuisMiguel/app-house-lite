# DESIGN-029

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Pantalla frontend `/mantenimiento/registros` con pestañas «Accesos» y «Auditoría» para consultar de solo lectura `GET /api/v1/access-logs` y `GET /api/v1/audit-logs`, con filtros reflejados en la URL, paginación de servidor, detalle de auditoría con valores anterior/nuevo resaltando cambios, i18n completo, tarjetas y filtros plegables en móvil y pruebas unitarias/Playwright. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Solo frontend: nueva feature `features/logs`, ruta protegida `/mantenimiento/registros` en `app.routes.ts`, `MENU_CONFIG['access-logs']` a esa ruta, textos `logs.json` (es/en), pruebas unitarias y `e2e/logs.spec.ts`, README. Sin cambios de backend, OpenAPI, cliente generado, datos, dependencias ni despliegue. |
| **Riesgos que aceptas** | RSK-187 (Media): el catálogo de acciones/entidades del frontend puede desincronizarse del backend. RSK-188 (Media): semántica de zona horaria y límites de minuto en `from`/`to`. RSK-189 (Media): respuestas obsoletas con cambios rápidos de filtro/pestaña/página. RSK-190 (Media): desbordes o ilegibilidad de user agent/JSON en 360 px. RSK-191 (Media): disponibilidad de Playwright/Chromium en el contenedor. RSK-192 (Baja): cambio de ruta del menú y retirada del placeholder `/access-logs`. |
| **Te señalo** | Sin ADR nuevo: se reutilizan ADR-025 (stack frontend) y ADR-026 (sesión/guarda). No se fijan ni cambian versiones de dependencias ni imágenes (no aplica OSV). Sin excepciones a estándares previstas. `subagent` está disponible: orquestación automática. `devops` se ejecuta por ser Feature, sin artefactos de despliegue nuevos. Orden estándar de etapas sin desviaciones. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | La persona que aprueba · 2026-12-27 · Aprobado (respuesta explícita a G1: «Aprobar») |

## Metadatos (L)

Origen: `docs/backlog/HIST-029.md` · Loop: Feature · Modo: Completo · PR: pendiente (se abre tras el primer commit de `dev`) · ADR: ninguno · Fecha: 2026-12-27

## Alcance (L)

Incluido: consulta paginada y filtrada de `access_log` y `audit_log` desde el frontend; ruta `/mantenimiento/registros` en el menú para quien tiene rol en `access-logs`, con guarda y pestañas «Accesos» y «Auditoría»; filtros `userId`, `type`/`action`, `from`/`to` reflejados en la URL; paginación de servidor con tamaño configurable; detalle de auditoría con valores anterior/nuevo legibles y resaltado de campos cambiados; etiquetas traducidas (incluidas las acciones de correo) y código desconocido mostrado tal cual con estilo neutro; fechas en formato y zona horaria del idioma activo; tarjetas y filtros plegables en móvil; estados de carga, vacío y error compartidos; 404 a pantalla uniforme; i18n completo; pruebas unitarias y Playwright en escritorio y móvil con accesibilidad; cobertura ≥ 80 % del código nuevo; README de frontend.

Excluido: exportación, alertas y gráficos; cambios en backend, contrato OpenAPI o cliente generado; migraciones o nuevos datos; nuevas dependencias o versiones; ficheros de despliegue (Docker, compose, CI) o variables de entorno; edición o escritura sobre los registros; pantallas de correo (`mailbox`/`mail-filters` siguen como placeholder).

## Situación actual · Análisis (L)

- **Dependencias implantadas:** HIST-016 expone `GET /api/v1/access-logs` (`userId`, `type`, `from`, `to`, `page`, `size`) y `GET /api/v1/audit-logs` (`userId`, `action`, `from`, `to`, `page`, `size`), orden descendente por `occurred_at, id`, alcance por subárbol y rol `READER`/`ADMIN` en `access-logs`; el catálogo de códigos está en `docs/api/audit-actions.md` (26 acciones, incluidas `MAIL_ACCOUNT_*`, `MAIL_FILTER_*` y `MAIL_ATTACHMENT_DOWNLOADED`) y los 8 tipos de evento en `DESIGN-016`. HIST-024/025 dejaron el frontend Angular 21 standalone/zoneless con `AccessService`, `moduleAccessGuard`, interceptores de errores/CSRF, `LocalizedDatePipe`, `LanguageService`, `ViewportService`, estados compartidos, i18n Transloco, `transloco-testing.ts`, `translation-catalog.spec.ts` y Playwright con axe.
- **Cliente generado:** ya existen `AuditService.list5` (audit logs) y `list6` (access logs), `AccessLogResponse/PageResponse` y `AuditLogResponse/PageResponse` (con `previousValue`/`newValue` como mapas y campos anulables). No hay que regenerar el cliente ni tocar backend.
- **Rutas y menú actuales:** `MENU_CONFIG['access-logs'].route` apunta a `/access-logs` y `app.routes.ts` tiene ahí un placeholder sin guarda; no existe `features/logs`. `menu.service.spec.ts`, `app.routes.spec.ts` y `transloco-testing.ts` fijan ese estado y se actualizarán. `/mailbox` y `/mail-filters` permanecen como placeholders.
- **Reutilizable:** `PageHeaderComponent`, `LoadingStateComponent`, `ErrorStateComponent`, `EmptyStateComponent`, `LocalizedDatePipe` (con opciones `dateStyle`/`timeStyle` y locale activo), `ViewportService` (`md = 768px`), `moduleAccessGuard`, `errorInterceptor` (404 → `/not-found`, 403 → `/forbidden`), `TranslocoPipe`, patrón de tabla Material + tarjetas + `mat-paginator` de servidor de `features/users` y patrón de diálogo de `ConfirmDialogComponent`. No se usa `DataTableComponent` porque pagina en cliente y no admite celdas personalizadas ni paginación de servidor.
- **Definition of Ready:** origen, alcance, 12 criterios de aceptación, prioridad Media y dependencias HIST-016/024/025 implantadas. Cumple.

## Solución (Completo)

### 1. Ruta, menú y guarda

- `MENU_CONFIG['access-logs'].route` pasa a `/mantenimiento/registros` (se conserva `labelKey: 'menu.accessLogs'`, con texto «Registros» / «Logs» en `menu.json`). El módulo `access-logs` sigue siendo el que decide la visibilidad en el menú (`canRead`).
- En `app.routes.ts`, bajo `mantenimiento`, nueva hija lazy `registros` (`pathMatch: 'full'`, `canActivate: [moduleAccessGuard('access-logs')]`, `LogsPageComponent`). Se retira el placeholder `path: 'access-logs'` (el wildcard `**` sigue llevando a `/not-found`). Sin rol en `access-logs`, la guarda redirige a `/forbidden`; la autorización definitiva (rol/subárbol) sigue en backend.
- Ambas pestañas son de solo lectura: solo se emiten peticiones `GET`; no hay formularios de edición ni botones de mutación. No se requiere token CSRF.

### 2. Estado en URL y filtros (`logs-query.ts`, `logs-filters.component.ts`)

- `logs-query.ts` (funciones puras tipadas, sin `any`): tipo `LogsQuery` con `tab: 'access' | 'audit'` (defecto `access`), `userId: number | null`, `type: AccessLogType | null`, `action: string | null`, `from: string | null`, `to: string | null` (instantes ISO-8601), `page` (≥ 0, defecto 0), `size` (1..100, defecto 20); constantes `ACCESS_LOG_TYPES` (los 8 de DESIGN-016), `AUDIT_ACTIONS` (los 26 de `docs/api/audit-actions.md`), `AUDIT_ENTITY_TYPES` (`USER`, `GROUP`, `MODULE`, `MAIL_ACCOUNT`, `MAIL_FILTER`, `MAIL_ATTACHMENT`), `PAGE_SIZE_OPTIONS = [10, 20, 50, 100]`, `DEFAULT_PAGE_SIZE = 20`, `MAX_PAGE_SIZE = 100`.
  - `parseLogsQuery(params)` normaliza la URL: valida `tab`; `userId` entero ≥ 1; `type` dentro de los 8 códigos; `action` con `^[A-Z][A-Z0-9_]{0,63}$`; `from`/`to` ISO-8601 válidos (`!Number.isNaN(Date.parse(...))`); `page` entero ≥ 0; `size` entero 1..100. Cualquier valor inválido se ignora (queda nulo y se aplican los defectos). Si `from` y `to` son válidos pero `from > to`, se ignoran ambos para no enviar un rango inválido. Solo se conserva el filtro específico de la pestaña activa (`type` en `access`, `action` en `audit`).
  - `serializeLogsQuery(query)` devuelve `Params` canónicos: omite `tab` si es `access`, omite filtros nulos, `page` si es 0 y `size` si es 20; solo incluye `type` en `access` y `action` en `audit`. Así la URL es recargable y compartible sin ruido.
  - `from`/`to` se guardan en la URL como instantes ISO (`toISOString()`). La conversión desde el input `datetime-local` (precisión de minuto, zona horaria del navegador) se hace con funciones puras: `from` = inicio del minuto seleccionado (`:00.000`), `to` = final del minuto seleccionado (`:59.999`), ambos en zona local del navegador; a la inversa, un instante ISO se muestra en el input como fecha/hora local `YYYY-MM-DDTHH:mm`. La lista y el detalle muestran los instantes con `LocalizedDatePipe` (`{ dateStyle: 'medium', timeStyle: 'medium' }`), que usa `Intl.DateTimeFormat` con el locale del idioma activo (`es-ES`/`en-US`) y la zona horaria del navegador.
  - `applyFilters(query, filters)` y `clearFilters(query)` reajustan `page` a 0, conservan `tab` y `size`; `switchTab(query, tab)` conserva filtros comunes (`userId`, `from`, `to`, `size`), descarta el filtro específico de la pestaña anterior, pone `page` a 0 y cambia `tab`.
- `LogsPageComponent` es la única fuente de verdad del estado: se suscribe a `ActivatedRoute.queryParamMap`, parsea con `parseLogsQuery`, carga datos y, ante cambios de filtros/pestaña/paginación, navega con `Router.navigate([], { relativeTo: route, queryParams: serializeLogsQuery(next) })`. Volver atrás/adelante, recargar o abrir un enlace compartido restaura pestaña, filtros y paginación. Las peticiones se cancelan/descartan si llega una consulta más reciente (`switchMap` o contador de generación): una respuesta antigua nunca pisa la actual.
- `LogsFiltersComponent` (presentacional, Typed Reactive Forms, standalone, OnPush, sin lógica de negocio): controles `userId` (número entero ≥ 1), `type` o `action` según pestaña, `from` y `to` (`input type="datetime-local" step="60"`), botones «Aplicar» y «Limpiar» con textos i18n. Recibe el estado actual de la URL y emite los filtros válidos; muestra errores inline traducidos (`userId` inválido, acción con formato inválido, rango invertido) y no emite si hay error. `action` es un `mat-select` con «Todas» más las acciones conocidas traducidas; si la URL trae un código válido desconocido, se añade como opción con el código tal cual para conservar la selección. `type` es un `mat-select` con «Todos» más los 8 tipos traducidos.
  - **Móvil:** por debajo de `md` (`ViewportService`), los filtros se pliegan tras un botón i18n con `aria-expanded` y `aria-controls`, cerrados por defecto; en escritorio se muestran siempre. El botón y el formulario son operables con teclado y sin desbordar a 360 px.

### 3. API y estados (`logs-api.service.ts`, `LogsPageComponent`)

- `features/logs/logs-api.service.ts` (root) encapsula el `AuditService` generado (ninguna componente usa `HttpClient`): `access({ userId?, type?, from?, to?, page, size })` → `list6` (`GET /api/v1/access-logs`) y `audit({ userId?, action?, from?, to?, page, size })` → `list5` (`GET /api/v1/audit-logs`), omitiendo parámetros nulos y propagando `HttpContext`. Solo `GET`; sin CSRF.
- Al cambiar `tab` o la consulta, la página carga la pestaña activa con `loading` (`LoadingStateComponent`), `rows` (normaliza `content ?? []` filtrando nulos; `totalElements` con fallback al tamaño de `content`), `errorKey` (`ErrorStateComponent` con reintento que repite la consulta actual) y vacío (`EmptyStateComponent` con clave por pestaña). Los errores HTTP pasan por `errorInterceptor`: un `404` navega a `/not-found` (pantalla uniforme), un `403` a `/forbidden`; el resto muestra el estado de error traducido de la pestaña. La lista no reordena: respeta el orden descendente devuelto por backend.
- Paginación de servidor con `mat-paginator`: `length = totalElements`, `pageIndex = query.page`, `pageSize = query.size`, opciones `[10, 20, 50, 100]`; al cambiar de página se actualiza `page` en la URL; al cambiar `size` se actualiza `size` y se vuelve a `page = 0`; siempre se envía `page` y `size` a la API. `aria-label` del paginador traducido.

### 4. Listados «Accesos» y «Auditoría»

- Pestañas con `mat-tab-group` (`selectedIndex` derivado de la URL, evento `selectedIndexChange` → `switchTab`), etiquetas i18n «Accesos»/«Auditoría» y `aria-label` del grupo traducido; contenido de pestaña lazy (`matTabContent`) para no cargar la inactiva. Encabezado con `PageHeaderComponent`.
- **Accesos** (`tab=access`): columnas fecha y hora (`occurredAt`), email, tipo de evento (etiqueta traducida `logs.accessTypes.<TIPO>`), IP y user agent. `email`, `ip` o `userAgent` nulos se muestran como «—» traducido (`logs.values.empty`); nunca se inventan datos. Email, IP y user agent admiten valores largos con `overflow-wrap: anywhere`.
- **Auditoría** (`tab=audit`): columnas fecha y hora, actor (`actorId`, sin inventar nombre/email), acción, entidad afectada (etiqueta traducida `logs.entityTypes.<TIPO>` si es conocida; si no, el código tal cual), id de la entidad (`entityId`) y acción «Ver detalle». La acción se muestra como etiqueta traducida `logs.actions.<CODE>` si el código es conocido (incluidas todas las de correo: cuentas, filtros, ejecuciones y descargas); un código desconocido se muestra tal cual con un badge de estilo neutro (clase propia, sin color semántico ni depender solo del color) y texto legible. `actorId`/`entityId`/`entityType` ausentes se muestran como «—» o cadena vacía según corresponda.
- **Escritorio** (`viewport.isDesktop()`): tabla Material con `aria-label` traducido, cabeceras `scope="col"` y contenedor con `overflow-x: auto`. **Móvil** (`< md`): tarjetas `<ul>`/`<li>` con `<dl>` de los mismos campos y el botón «Ver detalle» en auditoría, con etiqueta accesible que incluye el contexto de la entrada. No hay textos visibles fijos: todo sale de i18n.
- La acción «Ver detalle» de auditoría abre `AuditDetailDialogComponent` (también disponible desde tarjetas móviles).

### 5. Detalle de auditoría (`audit-diff.ts`, `AuditDetailDialogComponent`)

- `audit-diff.ts` (funciones puras sin `any`): normaliza `previousValue`/`newValue` (`unknown`) a mapas de campos; construye filas para la unión de claves ordenada de forma determinista con `field`, `previous`, `next`, `change: 'added' | 'removed' | 'modified' | 'unchanged'`. Compara valores con serialización canónica (objetos con claves ordenadas, arrays en orden, primitivos y `null`); distingue clave ausente de valor `null`. Formatea cada valor con `JSON.stringify(valor, null, 2)` legible (o el texto indicado si está vacío). Si ambos valores son nulos/vacíos devuelve lista vacía; nunca inventa campos que no vengan en la respuesta.
- `AuditDetailDialogComponent` (standalone, OnPush, `MAT_DIALOG_DATA` con la entrada `AuditLogResponse`, abierto con `MatDialog` ancho `min(48rem, 95vw)`, `autoFocus: 'dialog'`, `restoreFocus: true`): título i18n, metadatos devueltos por backend (fecha y hora localizada con `LocalizedDatePipe`, actor `actorId`, acción traducida o código tal cual, entidad traducida/código y su id) y sección de valores anterior/nuevo. En escritorio, tabla «Campo | Anterior | Nuevo»; en móvil, bloques apilados por campo. Las filas con `change` distinto de `unchanged` se resaltan con clase propia y un texto traducido (`Modificado`/`Añadido`/`Eliminado`) para no depender solo del color; `unchanged` no se resalta. Si no hay filas, muestra el mensaje i18n «sin valores». Los bloques JSON usan `<pre>` con `overflow-x: auto` y ancho máximo para no romper el diálogo en 360 px. Cierre con botón i18n (`mat-dialog-close`).
- No se muestra información no devuelta por el backend (por ejemplo, nombre o email del actor o nombre de la entidad): solo los campos del `AuditLogResponse` y etiquetas derivadas de sus códigos.

### 6. i18n y catálogos

- Nuevo `public/i18n/{es,en}/logs.json` con el namespace `logs`: título/subtítulo, pestañas, filtros (etiquetas, opciones «todos/todas», botones, errores de validación, plegado móvil), columnas y tarjetas, estados vacío/error, paginación, detalle (metadatos, anterior/nuevo, cambios, sin valores), `values.empty`, `accessTypes.{8 códigos}`, `actions.{26 códigos del catálogo}` y `entityTypes.{6 tipos}`. Estructura idéntica en `es` y `en`; ningún texto visible ni `aria-label` escrito en plantillas o código.
- `FeatureTranslocoLoader.FEATURE_TRANSLATION_FILES` y `translation-catalog.spec.ts` incorporan `logs` (lista `FEATURES` y claves esperadas). Prueba que lee `docs/api/audit-actions.md` y comprueba que **todos** los códigos documentados existen en `AUDIT_ACTIONS` y tienen traducción no vacía en `es` y `en`; también los 8 tipos de acceso y los 6 tipos de entidad. `transloco-testing.ts` añade las traducciones de `logs` para las pruebas unitarias.
- `menu.json` actualiza `menu.accessLogs` a «Registros» / «Logs»; `transloco-testing.ts` y las pruebas que fijan la etiqueta se actualizan.

### 7. Pruebas y documentación

- **Unitarias (Vitest, cobertura ≥ 80 % del código nuevo/modificado):**
  - `logs-query.spec.ts`: parseo/serialización canónica, defectos, valores inválidos ignorados, rango invertido ignorado, filtro específico por pestaña, cambio de pestaña, `page`/`size` (límites 1..100), conversiones ida y vuelta `datetime-local`↔ISO con límites de minuto.
  - `audit-catalog.spec.ts` / traducciones: códigos conocidos y desconocidos, claves de traducción, catálogo contra `docs/api/audit-actions.md`, paridad `es`/`en`.
  - `audit-diff.spec.ts`: añadido/eliminado/modificado/sin cambios, `null` frente a clave ausente, objetos anidados/arrays, claves ordenadas, valores vacíos y formato JSON.
  - `logs-api.service.spec.ts`: parámetros correctos y omisión de nulos para `GET /api/v1/access-logs` y `GET /api/v1/audit-logs` (método `GET`, sin CSRF).
  - `logs-filters.component.spec.ts`: formulario reactivo, validaciones y errores inline, emisión de filtros válidos, limpieza, select de tipo/acción (incluida opción desconocida desde URL), plegado móvil con `aria-expanded`/`aria-controls`.
  - `logs-page.component.spec.ts`: carga de la pestaña activa, estados carga/vacío/error y reintento, orden devuelto por backend, tabla/tarjetas según viewport, paginación de servidor (página y tamaño, vuelta a 0 al filtrar/cambiar tamaño), sincronización URL (filtros, pestaña, página, tamaño, recarga/back), descarte de respuestas obsoletas, apertura del detalle, etiquetas traducidas y código desconocido neutro, solo lectura (sin peticiones de escritura).
  - `audit-detail-dialog.component.spec.ts`: metadatos, tabla/bloques, resaltado de campos cambiados con texto accesible, sin valores, cierre, ancho/scroll móvil.
  - Actualizar `app.routes.spec.ts` (nueva ruta `/mantenimiento/registros` con `moduleAccessGuard('access-logs')`, sin rol → `/forbidden`, retirada de `/access-logs`, URL de retorno con ruta existente) y `menu.service.spec.ts` (ruta y etiqueta de `access-logs`), y `translation-catalog.spec.ts`.
- **Playwright** (`e2e/logs.spec.ts`, proyectos `desktop-chromium` y `mobile-chromium` ya definidos, API simulada con `page.route`): menú «Registros» y navegación a `/mantenimiento/registros`; pestañas y etiquetas traducidas; «Accesos» con fecha/hora, email, tipo traducido, IP y user agent en orden descendente; «Auditoría» con actor, acción traducida (incluidas acciones de correo), entidad e id y código desconocido mostrado tal cual con estilo neutro; filtros de `type`/`action`, `userId` y rango `from`/`to` que actualizan la URL, la petición enviada y se restauran al recargar/compartir; validación de rango/entrada; paginación de servidor (cambio de página y tamaño, URL y petición); filtros plegables y tarjetas en móvil sin scroll horizontal a 360 px; detalle de auditoría con anterior/nuevo y resaltado de campos cambiados; acceso sin rol (`access-logs` `NO_ACCESS`) → `/forbidden`; respuesta `404` → `/not-found`; comprobación axe sin violaciones graves/críticas en listas y detalle; sin peticiones de escritura ni secretos.
- **Documentación:** nueva sección «Pantalla de registros de accesos y auditoría» en `frontend/README.md` (ruta/menú/guarda, componentes, pestañas, filtros y parámetros de URL, semántica de fechas/zona horaria, paginación, i18n y catálogo de acciones, detalle/diff, solo lectura) y actualización de arquitectura/i18n/pruebas. Sin cambios en `backend/README.md` ni en OpenAPI.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `frontend/src/app/features/logs/logs-query.ts` | Nuevo: parseo/serialización de URL, validaciones, constantes de catálogo/paginación y conversión local↔ISO. |
| `frontend/src/app/features/logs/audit-catalog.ts` | Nuevo: códigos conocidos de acciones, tipos de acceso y tipos de entidad, y claves i18n / reconocimiento de códigos desconocidos. |
| `frontend/src/app/features/logs/audit-diff.ts` | Nuevo: diff de valores anterior/nuevo y formato JSON legible. |
| `frontend/src/app/features/logs/logs-api.service.ts` | Nuevo: fachada de solo lectura sobre `AuditService.list5`/`list6` (GET, sin CSRF). |
| `frontend/src/app/features/logs/logs-filters.component.ts` | Nuevo: filtros con Typed Reactive Forms, validación, plegado móvil. |
| `frontend/src/app/features/logs/logs-page.component.ts` | Nuevo: página de pestañas, estado en URL, carga, tabla/tarjetas, paginación, estados y apertura del detalle. |
| `frontend/src/app/features/logs/audit-detail-dialog.component.ts` | Nuevo: diálogo de detalle de auditoría con diff resaltado. |
| `frontend/src/app/app.routes.ts`, `frontend/src/app/core/menu/menu-config.ts` | Nueva ruta guarded `/mantenimiento/registros`; se retira el placeholder `/access-logs`; `MENU_CONFIG['access-logs'].route` actualizada. |
| `frontend/public/i18n/{es,en}/logs.json`, `menu.json`, `frontend/src/app/core/i18n/feature-transloco-loader.ts`, `translation-catalog.spec.ts`, `frontend/src/testing/transloco-testing.ts` | Textos de registros, catálogos traducidos, etiqueta de menú y pruebas de paridad/catálogo. |
| `frontend/src/app/features/logs/*.spec.ts`, `app.routes.spec.ts`, `menu.service.spec.ts` | Pruebas unitarias nuevas y actualización de las existentes. |
| `frontend/e2e/logs.spec.ts` (y ajustes en `fixtures.ts`/`smoke.spec.ts` si aplica) | Pruebas Playwright de escritorio/móvil, accesibilidad y 360 px. |
| `frontend/README.md` | Nueva sección de la pantalla, arquitectura, i18n y pruebas. |
| Backend, OpenAPI, cliente generado, datos, dependencias, Docker/CI | Sin cambios: se consumen los endpoints/modelos ya generados; sin migraciones ni variables nuevas. |

APIs consumidas: `GET /api/v1/access-logs` y `GET /api/v1/audit-logs` (existentes), más `GET /api/v1/me/modules` (menú/guarda existente) y `GET /api/v1/auth/me` (sesión existente). No se crean ni modifican APIs, DTOs ni datos.

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo. Condiciones:
- API pública: No (solo se consumen endpoints existentes; sin cambios de contrato).
- Modelo de datos: No (solo lectura; sin migraciones).
- Seguridad: No (no cambia autenticación/autorización/CSRF; reutiliza `moduleAccessGuard('access-logs')` y la autorización de backend; sin secretos ni datos sensibles nuevos en logs).
- Más de un módulo: No (una sola aplicación frontend; feature `logs` más rutas/menú/i18n).
- Merece ADR: No (decisiones dentro del stack y patrones existentes, ADR-025/026; sin nuevas dependencias).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-187 | El catálogo de acciones/entidades y sus traducciones del frontend pueden quedar desincronizados con nuevas acciones de backend. | Media | Prueba que lee `docs/api/audit-actions.md` y exige todos los códigos en `AUDIT_ACTIONS` y traducidos en `es`/`en`; los códigos desconocidos se muestran tal cual con estilo neutro; README indica añadir traducción al añadir acción. |
| RSK-188 | La conversión `datetime-local`↔ISO y los límites de minuto/zona horaria pueden interpretarse de forma distinta a la esperada por el usuario. | Media | Semántica documentada (minuto inicial para `from`, minuto final para `to`, zona del navegador; URL en ISO UTC), funciones puras con pruebas de ida y vuelta, y visualización con `LocalizedDatePipe` según idioma/zona activos. |
| RSK-189 | Cambios rápidos de filtro, pestaña o página pueden dejar una respuesta antigua pisando la actual. | Media | URL como única fuente de verdad y cancelación/descarte con `switchMap` o contador de generación; pruebas con respuestas fuera de orden. |
| RSK-190 | User agents, IP o JSON largos (lista y diálogo) pueden desbordar o ser ilegibles a 360 px. | Media | Tarjetas en móvil, `overflow-wrap: anywhere`, `<pre>` con scroll horizontal propio y ancho máximo; prueba e2e de ausencia de scroll horizontal y axe. |
| RSK-191 | Playwright/Chromium puede no estar disponible en el contenedor y el CA11 no tendría evidencia ejecutada. | Media | Ejecutar `npm run e2e` en `verify`; si no hay navegador, se reporta como bloqueo y no se da el gate por cumplido. |
| RSK-192 | Cambiar la ruta del menú y retirar el placeholder `/access-logs` puede afectar enlaces o pruebas existentes. | Baja | Actualizar `MENU_CONFIG`, `app.routes.ts`, `menu.service.spec.ts`, `app.routes.spec.ts`, `transloco-testing.ts` y README; el placeholder no tenía pantalla real y el wildcard mantiene `/not-found`. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | TANDA |
|---|---|---|---|
| 1 | `features/logs/logs-query.ts`, `audit-catalog.ts` y `audit-diff.ts` (funciones puras tipadas: URL, catálogos, fechas y diff) con pruebas unitarias. | Frontend | 1 |
| 2 | `features/logs/logs-api.service.ts` (fachada GET de `AuditService.list5`/`list6`, sin CSRF) con pruebas unitarias. | Frontend | 1 |
| 3 | i18n: `public/i18n/{es,en}/logs.json` (textos, 26 acciones, 8 tipos de acceso, 6 tipos de entidad), registro en `FeatureTranslocoLoader`, ampliación de `translation-catalog.spec.ts` (incluida la comprobación contra `docs/api/audit-actions.md`) y `transloco-testing.ts`. | Frontend | 1 |
| 4 | `AuditDetailDialogComponent` (metadatos y diff anterior/nuevo resaltando cambios, móvil/escritorio, accesible) con pruebas unitarias. | Frontend | 2 |
| 5 | `LogsFiltersComponent` (Typed Reactive Forms, validaciones, selects traducidos y opción desconocida, plegado móvil) con pruebas unitarias. | Frontend | 2 |
| 6 | `LogsPageComponent` (pestañas Material lazy, estado en URL, carga/descarte de respuestas obsoletas, filtros, tabla/tarjetas, paginación de servidor, estados compartidos, solo lectura y apertura del detalle) con pruebas unitarias. | Frontend | 2 |
| 7 | Rutas y menú: ruta guarded `/mantenimiento/registros`, retirada del placeholder `/access-logs`, `MENU_CONFIG['access-logs']` y etiqueta `menu.accessLogs`; actualizar `app.routes.spec.ts`, `menu.service.spec.ts` y `transloco-testing.ts`. | Frontend | 2 |
| 8 | `e2e/logs.spec.ts` en escritorio y móvil con API simulada (menú/guarda, pestañas, listas y etiquetas, filtros y URL/recarga, paginación, detalle, sin rol, 404, 360 px, axe, sin escrituras/secretos) y ajustes necesarios en `fixtures.ts`/`smoke.spec.ts`. | Frontend | 3 |
| 9 | Actualizar `frontend/README.md` (sección de registros, arquitectura, i18n, pruebas y e2e). | Frontend | 3 |
| 10 | `devops`: Feature siempre; no hay ficheros de despliegue, dependencias ni variables nuevas. Medirá: que `docker-compose.yml`, Dockerfiles, CI y `.env.example` no cambian; 0 secretos/variables nuevas en el diff; `npm ci` + `npm run build:prod` reproducibles y tamaño del bundle resultante (informativo); no requiere `dind`; deja sección Operación con evidencia. | Operación | — |
| 11 | `verify` (gates 1–8 y 11; 9–10 no aplican a Feature; ejecuta `npm run verify` y `npm run e2e` como evidencia del CA11) y `review` (trazabilidad y ficha G2). | Calidad | — |

Etapas: dev ✔ (tanda 1: tareas 1–3; tanda 2: tareas 4–7; tanda 3: tareas 8–9) · devops: Sí (Feature siempre; sin artefactos de despliegue nuevos; mide ausencia de cambios de despliegue/secretos, build reproducible y tamaño de bundle informativo; sin `dind`) · verify ✔ · review ✔.

Orden estándar `dev` (tandas 1→3) → `devops` → `verify` → `review` → G2. Sin desviaciones del orden. No hay tarea de ficheros de despliegue porque el alcance no los modifica.

## Trazabilidad

Origen `docs/backlog/HIST-029.md` (CA1–CA12) → `DESIGN-029` → tareas 1–9 → pruebas unitarias y `frontend/e2e/logs.spec.ts` → `REPORT-029`. Dependencias verificadas en `DESIGN-016` (endpoints, DTOs, filtros, orden y catálogo `docs/api/audit-actions.md`), `DESIGN-024` (base frontend, i18n, errores, estados compartidos y Playwright) y `DESIGN-025` (sesión y guardas). Sin ADR nuevo.
