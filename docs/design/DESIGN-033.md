# DESIGN-033

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | La pantalla Angular `/mantenimiento/filtros/:id/ejecuciones` para consultar el resumen, las ejecuciones por correo y el histórico de runs de un filtro, lanzar una ejecución manual y reprocesar (global, por errores o un correo), consumiendo la API ya existente de HIST-023. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Solo frontend: nueva ruta hija con guarda `mail-filters`, nueva feature/componente `FilterExecutionsPageComponent` en `features/mail-filters`, utilidades puras de normalización, ampliación de `MailFiltersApiService`, textos i18n `mailFilters.executions.*`, pruebas unitarias/Playwright y README. Sin backend, sin migraciones, sin dependencias nuevas y sin cambios en Docker/configuración. |
| **Riesgos que aceptas** | RSK-218 (Media): temporizador de auto-refresco con fugas o peticiones solapadas. RSK-219 (Media): fallo parcial al cargar filtro o resumen. RSK-220 (Media): `409 FILTER_RUN_IN_PROGRESS` por carrera entre usuarios. RSK-221 (Media): errores largos o tablas a 360 px. RSK-222 (Media): 401/403/404 deben acabar en pantalla uniforme. RSK-223 (Baja): id de ruta inválido. RSK-224 (Media): desincronización resumen/lista tras una acción. RSK-225 (Baja): auto-refresco por defecto en pruebas. |
| **Te señalo** | Sin ADR: se reutilizan los patrones aprobados en DESIGN-032/ADR-027 y el contrato de API de DESIGN-023; no hay decisión arquitectónica nueva ni versiones de dependencias nuevas (OSV no aplica). Orden estándar de etapas sin desviaciones. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona usuaria de la sesión (responsable G1) · 2026-12-28 · aprobado |

## Metadatos (L)

Origen: `docs/backlog/HIST-033.md` · Loop: Feature · Modo: Completo · PR: por abrir tras el primer commit de `dev` · ADR: no aplica · Fecha: 2026-12-28

## Alcance (L)

Incluido: consulta de ejecuciones paginadas con filtro por estado, resumen superior, histórico de runs paginado, ejecución manual, reproceso de `ERROR`/`FAILED`, reproceso total (`all=true`), reproceso de un correo, refresco manual y automático opcional mientras hay ejecución en curso, roles `READER`/`ADMIN`, i18n, pruebas unitarias y Playwright en escritorio y móvil, documentación en `frontend/README.md`.

Excluido: configuración/criterios de filtros (HIST-032), backend y contrato API (ya existentes en HIST-023), resultados de negocio de los procesadores, nuevas dependencias o migraciones.

## Situación actual · Análisis (L)

- `HIST-023` ya expone y prueba en backend `GET /api/v1/mail-filters/{id}/summary`, `GET /{id}/executions?status&page&size`, `GET /{id}/runs?page&size`, `POST /{id}/run`, `POST /{id}/reprocess?all` y `POST /{id}/executions/{messageId}/reprocess` (roles `READER`/`ADMIN`/`ADMIN`, CSRF en POST, `409 FILTER_RUN_IN_PROGRESS`, 404 uniforme).
- El cliente OpenAPI generado (`core/api/generated`) ya incluye `summary`, `listExecutions`, `listRuns`, `run`, `reprocess` y `reprocessMessage` con sus DTOs (`MailFilterSummaryResponse`, `MailFilterExecutionResponse`, `MailFilterRunResponse` y páginas). No hay que regenerarlo.
- `HIST-032` creó `features/mail-filters` (`MailFiltersApiService`, `mail-filter.ts` con normalización/periodicidad/errores, listado, formulario y vista previa), la ruta `mantenimiento/filtros` con `pathMatch: 'full'` y el enlace «Ejecuciones» a `/mantenimiento/filtros/<id>/ejecuciones` (RSK-216). El menú ya enlaza al listado y `moduleAccessGuard('mail-filters')` protege el módulo.
- `errorInterceptor` ya lleva 401/403/404 a `/login`, `/forbidden` y `/not-found`, y muestra `errors.<CODE>` para 409 (incluido `FILTER_RUN_IN_PROGRESS`, ya traducido en `errors.json` es/en). Existen `ConfirmDialogService`, `NotificationService`, `LocalizedDatePipe`, `ViewportService`, estados compartidos de carga/error/vacío y patrón de tabla Material + tarjetas `<dl>` en móvil.
- El resumen del backend no incluye nombre ni periodicidad del filtro; se obtienen con `GET /api/v1/mail-filters/{id}` en paralelo.

## Solución (Completo)

### 1. Ruta y navegación

- En `app.routes.ts`, dentro de `mantenimiento`, añadir hija lazy `{ path: 'filtros/:id/ejecuciones', canActivate: [moduleAccessGuard('mail-filters')], loadComponent: loadFilterExecutionsPage }` (después de `filtros`, que conserva `pathMatch: 'full'`). El enlace «Ejecuciones» del listado existente ya apunta a esa URL.
- `FilterExecutionsPageComponent` recibe `id` por `input` (el proyecto usa `withComponentInputBinding`) y lo valida como entero positivo; si no es válido navega a `/not-found`. Cabecera con `PageHeaderComponent`, enlace «Volver a filtros» a `/mantenimiento/filtros` y acciones de refresco.

### 2. Acceso a API (`MailFiltersApiService`)

Añadir métodos tipados que encapsulan el cliente generado, propagan `HttpContext` y, en POST, envían `X-XSRF-TOKEN` con el mismo `withCsrf`/`CsrfTokenService` existente:

- `executions(id, {page, size, status?}, context?)` → `MailFilterExecutionPageResponse` (solo envía `status` si no es nulo).
- `runs(id, {page, size}, context?)` → `MailFilterRunPageResponse`.
- `run(id, context?)` → `MailFilterRunResponse` (`POST /{id}/run` con CSRF).
- `reprocess(id, all: boolean, context?)` → `MailFilterRunResponse` (`POST /{id}/reprocess?all=…` con CSRF).
- `reprocessMessage(id, messageId, context?)` → `MailFilterRunResponse` (`POST /{id}/executions/{messageId}/reprocess` con CSRF).

Mantener `summary(id)` y `get(id)` existentes. Los errores se propagan sin silenciarlos para que actúe el interceptor central (`FILTER_RUN_IN_PROGRESS`, 422/400, 404, etc.).

### 3. Utilidades puras (`mail-filter-executions.ts`)

Funciones puras tipadas, sin `any`, con pruebas:

- Constantes `MAIL_FILTER_EXECUTION_STATUSES = ['PENDING','PROCESSED','ERROR','FAILED']`, `MAIL_FILTER_RUN_TRIGGERS = ['SCHEDULED','MANUAL']`, `MAIL_FILTER_RUN_RESULTS = ['SUCCESS','PARTIAL','FAILED']`, `MAIL_FILTER_EXECUTIONS_AUTO_REFRESH_MS = 5000` y tamaños de página reutilizando `MAIL_FILTER_PAGE_SIZE_OPTIONS`/`DEFAULT_MAIL_FILTER_PAGE_SIZE`.
- Normalización de `MailFilterExecutionResponse`: descarta filas sin `messageId` entero positivo o con `status` fuera del conjunto (para no mostrar estados inventados); `attempts` entero ≥0; `subject`/`sender`/`lastError` recortados o `null`; fechas ISO válidas o `null`; `filterId` entero positivo o `null`. Lista `normalizeMailFilterExecutions`.
- Normalización de `MailFilterRunResponse`: descarta filas sin `id` entero positivo; `trigger`/`result` solo valores del conjunto o `null`; `processedCount`/`errorCount` enteros ≥0; fechas ISO válidas o `null`; `actorId` entero positivo o `null`. Lista `normalizeMailFilterRuns`.
- `normalizeMailFilterSummary` (ya existente) se reutiliza; se añade `normalizeExecutionPage`/`normalizeRunPage` o helper `resolveTotal` para `totalElements` no negativo.
- Etiquetas i18n y tonos accesibles (texto + color, nunca solo color): estado de ejecución (`PENDING` neutro/aviso, `PROCESSED` éxito, `ERROR` error, `FAILED` error), disparador (`SCHEDULED`/`MANUAL`) y resultado (`SUCCESS`/`PARTIAL`/`FAILED`); `mailFilterExecutionStatusKey`, `mailFilterExecutionStatusTone`, `mailFilterRunTriggerKey`, `mailFilterRunResultKey`.
- Helpers: `isReprocessableError(status)` (true en `ERROR`/`FAILED`), `parseFilterRouteId(raw)` (entero positivo o `null`), `hasActiveExecution(summary)` (`running === true`) y formato de contadores/estado vacío reutilizando `mailFilters.values.empty`.

### 4. Pantalla (`FilterExecutionsPageComponent`)

Standalone, `OnPush`, signals, imports Material/companion (`MatTabsModule`, `MatTableModule`, `MatPaginatorModule`, `MatSelectModule`, `MatButtonModule`, `MatSlideToggleModule`, …), `PageHeaderComponent`, estados compartidos, `LocalizedDatePipe` y `TranslocoPipe`. Todo el texto visible (incluidos `aria-label`, avisos y confirmaciones) por i18n.

- **Carga inicial**: en paralelo `GET /api/v1/mail-filters/{id}`, `GET /{id}/summary` y primera página de `GET /{id}/executions` (pestaña «Correos» por defecto). El histórico (`GET /{id}/runs`) se carga de forma perezosa la primera vez que se selecciona la pestaña «Histórico» y se refresca al cambiar de página o pulsar refrescar. Estados de carga, error con reintento y vacío por pestaña; si `filter`/`summary` fallan se muestra error con reintento en la cabecera. 401/403/404 los maneja el interceptor (navegación a pantalla uniforme) y la pantalla no deja estados inconsistentes; los diálogos de confirmación no quedan abiertos.
- **Resumen superior** (`CA3`): nombre del filtro (fallback traducido `Filtro #<id>`), periodicidad legible con `periodicityLabel`/`periodicityText`, fecha de última ejecución (`LocalizedDatePipe` o «Nunca» si `lastRunAt` es nulo), indicador textual y accesible de «En curso» / «Sin ejecución en curso» (`role="status"`), y contadores por estado `PENDING`, `PROCESSED`, `ERROR`, `FAILED` en `<dl>`/tarjetas con etiqueta y valor. `READER` ve un aviso `role="status"` de solo lectura y no ve acciones de escritura.
- **Acciones de cabecera** (`CA6`): solo `ADMIN` ve «Ejecutar ahora», «Reprocesar errores», «Reprocesar todos» y el refresco manual; el selector de auto-refresco y el botón de refresco manual son accesibles para ambos roles (el refresco no muta datos). Cada acción de escritura se deshabilita mientras hay una petición en vuelo o mientras `summary.running === true` (además de una nota traducida de ejecución en curso) y pide confirmación con `ConfirmDialogService` (tono `warn`) cuyo texto explica el alcance:
  - Ejecutar: «Se pondrá en marcha una ejecución manual del filtro, aunque esté inactivo».
  - Reprocesar errores: «Se reprocesarán los correos en estado ERROR o FAILED del filtro».
  - Reprocesar todos: «Se reprocesarán todos los correos del filtro, incluidos los ya procesados y pendientes».
  - Tras confirmar: `POST` con CSRF; si va bien, `NotificationService.showSuccessKey` («Ejecución manual puesta en marcha», «Reproceso puesto en marcha»/«Reproceso total puesto en marcha»/«Reproceso del correo puesto en marcha») y recarga del resumen y la pestaña activa manteniendo página y filtro. Si falla, el interceptor muestra el mensaje traducido (`errors.FILTER_RUN_IN_PROGRESS`, etc.) y, ante 409, se recarga el resumen para reflejar la ejecución en curso sin mostrar éxito ni duplicar aviso.
- **Pestaña «Correos»** (`CA4`): selector de estado local («Todos», `PENDING`, `PROCESSED`, `ERROR`, `FAILED`) que resetea a página 0 y consulta con `status` (o sin él para «Todos»); paginador de servidor (20 por defecto; 10/20/50) con `page`/`size`. En escritorio tabla Material (`ViewportService.isDesktop()`) y en móvil tarjetas `<dl>`: asunto, remitente, fecha del correo (`receivedAt` localizada), estado con texto y tono, intentos, último error **completo** (sin truncar, `overflow-wrap: anywhere`) y próximo intento (fecha localizada o «—»). Estado vacío distinto con/sin filtro de estado. En cada fila/tarjeta cuyo estado sea `ERROR` o `FAILED`, `ADMIN` ve «Reprocesar correo»: confirmación que identifica el correo y explica que solo se reprocesa ese mensaje; `POST .../executions/{messageId}/reprocess`; aviso y refresco; `READER` no ve la acción. Errores y vacío con reintento.
- **Pestaña «Histórico»** (`CA5`): tabla Material en escritorio y tarjetas `<dl>` en móvil con inicio, fin (vacío/`—` si en curso), disparador traducido, procesados, errores y resultado traducido o `—` si aún no ha terminado; paginación de servidor y estados de carga/error con reintento/vacío. Al volver a «Correos» se conserva su estado (filtro, página).
- **Refresco** (`CA8`): botón manual accesible que recarga `GET /{id}/summary` y la pestaña activa (en «Histórico», solo si ya se cargó) sin perder filtros ni páginas. Interruptor `mat-slide-toggle` accesible «Actualizar automáticamente» (activado por defecto) que, solo mientras `summary.running === true` y el interruptor esté activo, programa un temporizador de 5 s que recarga resumen y pestaña activa; se cancela al desactivar el interruptor, cuando `running` pasa a `false`, al pulsar refresco manual se reprograma y en `DestroyRef`/salida de la pantalla. Evita peticiones solapadas (indicador de refresco en curso) y no deja temporizadores vivos tras destruir el componente.
- **Errores y trazabilidad** (`CA9`): `409 FILTER_RUN_IN_PROGRESS` y demás códigos se muestran con el mensaje traducido de `errors.json` vía interceptor; 401/403/404 navegan a `/login`, `/forbidden` y `/not-found`; un id inválido o inexistente acaba en `/not-found`. Sin datos sensibles en logs/UI: no se muestran cuerpos de correo, tokens ni credenciales.

### 5. i18n

Ampliar `frontend/public/i18n/{es,en}/mail-filters.json` (namespace `mailFilters`, manteniendo la misma estructura de claves en ambos idiomas) con el bloque `executions`: título/subtítulo, volver, aviso solo lectura, resumen (filtro, periodicidad, última ejecución, nunca, en curso/sin ejecución, contadores), pestañas y etiquetas de columnas, filtro de estado, estados de ejecución/disparador/resultado, valores vacíos/fallbacks, botones y `aria-label`, notas de ejecución en curso, confirmaciones de ejecutar/reprocesar/reprocesar todo/reprocesar correo, notificaciones, textos de refresco manual/automático, errores de carga/lista/histórico. Actualizar `translation-catalog.spec.ts` (claves esperadas y traducción de los nuevos valores de estado/disparador/resultado en `es`/`en`). No hay altas en `errors.json` (`FILTER_RUN_IN_PROGRESS` ya existe).

### 6. Pruebas, cobertura y documentación

- **Unitarias (Vitest)**:
  - `mail-filters-api.service.spec.ts`: `executions` con/sin `status`, `runs`, `run`, `reprocess` (`all` true/false) y `reprocessMessage`, CSRF con cookie y refresco `ping`, `HttpContext` y propagación de errores.
  - `mail-filter-executions.spec.ts`: normalización de ejecuciones/runs (ids inválidos descartados, estados/trigger/result desconocidos, fechas, contadores), etiquetas/tonos, `isReprocessableError`, `parseFilterRouteId`, `hasActiveExecution`, totales de página.
  - `filter-executions-page.component.spec.ts`: carga inicial y fallo con reintento, resumen y contadores, filtro por estado y paginación, tabla/tarjetas, error completo y próximo intento, pestaña Histórico perezosa y paginada, roles `ADMIN`/`READER`, confirmaciones (cancelar no envía; confirmar envía con CSRF), ejecutar/reprocesar/reprocesar todo/reprocesar correo, `409 FILTER_RUN_IN_PROGRESS` con refresco, `404` delegado al interceptor, refresco manual, auto-refresco con temporizadores falsos (arranca con `running`, no con `running=false`, se detiene al desactivar/cambiar a `false`/destruir), id de ruta inválido.
  - `app.routes.spec.ts`: ruta `mantenimiento/filtros/:id/ejecuciones` lazy con `moduleAccessGuard('mail-filters')`, render con `id` enlazado, redirección a `/forbidden` sin rol y `404` a `/not-found`.
  - `translation-catalog.spec.ts`: nuevas claves y valores en ambos idiomas.
- **Playwright (`frontend/e2e/mail-filters-executions.spec.ts`)** en `desktop-chromium` y `mobile-chromium`, con API simulada (`/auth/me`, `/me/modules` con `ADMIN`/`READER`/`NO_ACCESS`, `GET /api/v1/mail-filters/{id}`, `/summary`, `/executions` con filtro `status` y paginación, `/runs`, `POST run`, `POST reprocess` con `all`, `POST executions/{messageId}/reprocess`, cookie `XSRF-TOKEN`): navegación desde el listado de filtros (enlace «Ejecuciones»), resumen con contadores, filtro por estado, tarjetas en móvil sin desbordamiento a 360 px, error completo visible, histórico con fin vacío en curso, ejecución manual con confirmación y aviso, estado «en curso», reproceso de errores/todos y por correo con confirmación, `409 FILTER_RUN_IN_PROGRESS` explicado, `READER` sin acciones ni botones de escritura, sin rol → `/forbidden`, `404` → `/not-found`, axe sin violaciones graves/críticas y foco visible con teclado.
- **Gate de cobertura** (`CA11`): ≥80 % del código nuevo/modificado; `npm run verify` en `frontend/` pasa (lint + test:ci con umbrales + build:prod) y `npm run e2e` se ejecuta para `CA10`. Sin secretos ni tokens en código/configuración.
- **Documentación**: actualizar `frontend/README.md` (sección de la pantalla de ejecuciones de filtros: ruta/roles, resumen, pestañas, acciones y confirmaciones, refresco manual/automático, errores, i18n y pruebas) y la sección de pruebas con el nuevo spec; `backend/README.md` no cambia (sin cambios backend).

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `frontend/src/app/app.routes.ts` | Nueva ruta lazy `mantenimiento/filtros/:id/ejecuciones` con `moduleAccessGuard('mail-filters')`. |
| `frontend/src/app/features/mail-filters/mail-filters-api.service.ts` | Métodos `executions`, `runs`, `run`, `reprocess`, `reprocessMessage` con CSRF y `HttpContext`. |
| `frontend/src/app/features/mail-filters/mail-filter-executions.ts` | Nuevo módulo de constantes, normalización, etiquetas/tonos y helpers puros. |
| `frontend/src/app/features/mail-filters/filter-executions-page.component.ts` | Nueva pantalla standalone (resumen, pestañas Correos/Histórico, acciones, refresco, accesibilidad). |
| `frontend/public/i18n/{es,en}/mail-filters.json` | Nuevo bloque `mailFilters.executions.*` con todos los textos. |
| `frontend/src/app/**/*.spec.ts`, `frontend/e2e/mail-filters-executions.spec.ts` | Pruebas unitarias nuevas/actualizadas y e2e escritorio/móvil. |
| `frontend/README.md` | Documentación de la pantalla y de las pruebas. |
| APIs | Consume las existentes de HIST-023 (`GET /{id}`, `GET /{id}/summary`, `GET /{id}/executions`, `GET /{id}/runs`, `POST /{id}/run`, `POST /{id}/reprocess`, `POST /{id}/executions/{messageId}/reprocess`). No crea ni modifica contrato. |
| Datos, migraciones, dependencias, Docker | Sin cambios (sin versiones nuevas; OSV no aplica). |

## Modo y escalado (cinco condiciones evaluadas)

Loop Feature ⇒ Modo **Completo**.

- API pública: **No** (no añade ni cambia endpoints; consume el contrato existente de HIST-023; el cliente OpenAPI ya está generado).
- Modelo de datos: **No** (sin migraciones ni entidades).
- Seguridad: **No** en backend (la autorización/alcance ya existe); en frontend se ocultan acciones de escritura a `READER` y se usa la guarda `moduleAccessGuard('mail-filters')`, CSRF en POST y errores centralizados; sin secretos ni datos sensibles.
- Más de un módulo o sus límites: **No** (todo dentro de `features/mail-filters`, más rutas/i18n compartidos ya previstos por DESIGN-032).
- Merece ADR: **No** (reutiliza ADR-027 y los patrones de DESIGN-032; no hay decisión arquitectónica nueva).

Orden estándar de etapas encaja: `dev` (tandas 1–2) → `devops` (Feature siempre; sin cambios de Docker/config) → `verify` → `review` → G2. Sin desviaciones.

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-218 | El auto-refresco puede dejar temporizadores vivos, lanzar peticiones tras salir de la pantalla o solapar peticiones. | Media | Temporizador solo con `summary.running` y toggle activo; limpieza con `DestroyRef` y al cambiar a `running=false`/toggle off; guardia de refresco en curso; pruebas con temporizadores falsos y de destrucción. |
| RSK-219 | Cargar filtro y resumen en paralelo puede fallar parcialmente y dejar la cabecera incompleta. | Media | Carga conjunta con error con reintento; 401/403/404 delegados al interceptor; pruebas de fallo y reintento. |
| RSK-220 | `409 FILTER_RUN_IN_PROGRESS` por una ejecución iniciada por otro usuario o carrera de botones. | Media | Botones deshabilitados mientras hay acción en vuelo o `running`; el interceptor muestra `errors.FILTER_RUN_IN_PROGRESS`; ante 409 se recarga el resumen sin aviso de éxito; pruebas unitarias/e2e. |
| RSK-221 | Errores largos o columnas de tabla pueden desbordar en móvil (360 px) o romper accesibilidad. | Media | `overflow-wrap: anywhere`, tarjetas `<dl>` en móvil, estado con texto y color, cabeceras `scope="col"` y `aria-label`; e2e con axe, teclado y 360 px. |
| RSK-222 | Un 404/403/401 en cargas o acciones debe llevar a la pantalla uniforme sin dejar estados ni diálogos inconsistentes. | Media | Dejar navegar al interceptor central; no mostrar error local en esos casos; confirmaciones cerradas antes del POST; pruebas unitarias y e2e. |
| RSK-223 | Un id de ruta no numérico o inexistente puede provocar peticiones inválidas o pantalla en blanco. | Baja | Validar el `id` con `parseFilterRouteId` y navegar a `/not-found`; el 404 de API lo maneja el interceptor; pruebas. |
| RSK-224 | El resumen y la pestaña activa pueden quedar desincronizados tras una acción o un refresco. | Media | Tras éxito o 409 recargar resumen y pestaña activa conservando filtro y página; refresco manual idéntico; pruebas. |
| RSK-225 | El auto-refresco activado por defecto puede introducir esperas o peticiones inesperadas en pruebas. | Baja | Solo se programa con `running=true`; los mocks e2e devuelven `running=false` salvo el caso en curso; unitarias con temporizadores falsos; intervalo centralizado en constante. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | TANDA |
|---|---|---|---|
| 1 | Ampliar `MailFiltersApiService` (`executions`, `runs`, `run`, `reprocess`, `reprocessMessage` con CSRF y `HttpContext`) y sus pruebas unitarias. | Frontend | 1 |
| 2 | Crear `mail-filter-executions.ts` (constantes, normalización, etiquetas/tonos y helpers) y sus pruebas unitarias. | Frontend | 1 |
| 3 | Ampliar `public/i18n/{es,en}/mail-filters.json` con `mailFilters.executions.*` y actualizar `translation-catalog.spec.ts`. | Frontend | 1 |
| 4 | Implementar `FilterExecutionsPageComponent` (resumen, pestañas Correos/Histórico, filtro/paginación, tabla/tarjetas, acciones ADMIN con confirmación, avisos, refresco manual/automático, errores y accesibilidad). | Frontend | 2 |
| 5 | Registrar la ruta `mantenimiento/filtros/:id/ejecuciones` guarded y lazy; actualizar `app.routes.spec.ts`, `frontend/README.md` y sección de pruebas. | Frontend | 2 |
| 6 | Pruebas unitarias de `FilterExecutionsPageComponent` y `e2e/mail-filters-executions.spec.ts` en escritorio y móvil (roles, estados, acciones, errores, axe/360 px/teclado). | Frontend | 2 |
| 7 | `devops`: Feature siempre; sin ficheros de despliegue, dependencias ni secretos nuevos. En `dind`: `docker build` reproducible del backend y `npm run build:prod` del frontend, arranque con compose y verificación de `GET /actuator/health` healthy, versiones de imagen fijadas (backend etiqueta explícita y `postgres` por digest), tamaño de imagen/contenedor, arranque y 0 secretos; registrar en la sección Operación de `REPORT-033.md`. | Operación | — |
| 8 | `verify` (gates 1–8 y 11; 9–10 no aplican a Feature; cobertura ≥80 % del código nuevo/modificado; `npm run verify` y `npm run e2e` en frontend) y `review` (trazabilidad y ficha G2). | Calidad | — |

Etapas: `dev` ✔ (tanda 1: tareas 1–3; tanda 2: tareas 4–6) · `devops`: Sí (Feature siempre; no hay cambios de Docker/configuración) · `verify` ✔ · `review` ✔.

Si hay despliegue, qué mide `devops`: versiones de imagen fijadas, salud de `backend` (`/actuator/health`), tamaño de imagen/contenedor, arranque reproducible y ausencia de secretos; sin cambios en `docker-compose.yml`/`Dockerfile`.

## Trazabilidad

Origen `docs/backlog/HIST-033.md` (CA1–CA11) → `DESIGN-033` → tareas 1–8 → pruebas unitarias frontend, `e2e/mail-filters-executions.spec.ts` → `REPORT-033` → PR. Dependencias verificadas en `DESIGN-023` (API de ejecuciones/runs/resumen y errores/CSRF), `DESIGN-032` (pantalla de filtros, enlace a ejecuciones, i18n, errores centralizados y patrones de pruebas), `ADR-027` y `frontend/README.md`.
