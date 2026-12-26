# DESIGN-024

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Crear la base del frontend Angular en `frontend/`: Angular 21 standalone/signals/zoneless, Material + Tailwind sin preflight, layout responsive, menú dinámico desde `GET /api/v1/me/modules`, `AccessService`, interceptores CSRF/error, i18n Transloco, cliente OpenAPI generado y pruebas Vitest/Playwright+axe. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño; todo el desarrollo y las historias posteriores de frontend se construyen sobre esta base. Tras tu respuesta se orquesta el Loop hasta G2. |
| **Qué cambia** | Nuevo proyecto en `frontend/` (sin tocar `backend/` ni el contrato OpenAPI). Consume `/api/v1/me/modules`, `/api/v1/ping` y el formato `ErrorResponse`/`CSRF_TOKEN_INVALID` existentes; no añade migraciones ni datos. Fija versiones verificadas con OSV y crea `ADR-025`. |
| **Riesgos que aceptas** | RSK-158 (versiones Angular/Tailwind recientes), RSK-159 (regeneración del cliente depende del backend local), RSK-160 (deriva entre catálogo de errores y traducciones), RSK-161 (desbordamiento horizontal en 360 px), RSK-162 (bucle/efectos duplicados al refrescar CSRF), RSK-163 (uso de `localStorage` solo para idioma). |
| **Te señalo** | ADR-025 (stack y versiones: Angular 21.2.25, Material/CDK 21.0.0, Tailwind 4.0.0, Transloco 7.0.0, ng-openapi-gen 0.50.0, Vitest 4.1.11, Playwright 1.50.0; OSV: control log4j-core 2.14.1 con 8 avisos y 0 vulnerabilidades en los paquetes fijados). Sin excepciones a estándares. Chart.js queda fuera (gráficos excluidos). Sin artefactos de despliegue nuevos. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona responsable (G1) · 2026-12-26 · **Aprobado** |

## Metadatos

Origen: `docs/backlog/HIST-024.md` · Loop: Feature · Modo: Completo · PR: pendiente (se abre tras el primer commit de `dev`) · ADR: `ADR-025` · Fecha: 2026-12-26

## Alcance

**Incluido:** proyecto Angular en `frontend/`, Angular Material, Tailwind sin `preflight`, layout responsive, menú dinámico, `AccessService`, interceptores (errores y CSRF), pantallas 403/404, i18n con Transloco, cliente OpenAPI generado, componentes compartidos, configuración de pruebas Vitest/Playwright+axe, `proxy.conf.json` y `frontend/README.md`.
**Excluido:** login y sesión (HIST-025), pantallas de cada módulo, gráficos (Chart.js/ng2-charts), cambios en backend/OpenAPI, Dockerfile/compose/CI y secretos.

## Situación actual · Análisis

- `frontend/` solo tiene `.gitkeep`; no existe proyecto Angular ni `FRONTEND-STACK.md` en el repo (el documento fue aportado en la comprobación de Ready).
- Dependencias ya implementadas y verificadas por sus DESIGN: HIST-011 (`ErrorResponse` con `status`, `code`, `message`, `details`, `fieldErrors`, `timestamp`, `path`; catálogo `docs/api/error-codes.md`; bloqueo optimista y `version`), HIST-012 (`GET /api/v1/me/modules` devuelve solo módulos activos con rol `READER`/`ADMIN`, con `role` y `version`; `GET /api/v1/modules` para administración) y HIST-017 (cookie de sesión `JSESSIONID` `HttpOnly` y cookie `XSRF-TOKEN` legible por JS + cabecera `X-XSRF-TOKEN` en `POST/PUT/PATCH/DELETE` de `/api/v1/**`; `403 CSRF_TOKEN_INVALID`; sin CORS, mismo origen; `GET /api/v1/ping` emite/refresca la cookie).
- El contrato OpenAPI es 3.1.0 y se publica en `/v3/api-docs` con el perfil `local` del backend. `docs/api/error-codes.md` contiene los códigos de error HTTP, los de campo (`FieldErrorCode`) y los motivos `lastErrorMessage`/`lastError`.
- Ready: origen, alcance, criterios y dependencias conocidos; sin `DESIGN-024` previo. No se amplía el alcance de los CA.

## Solución (Completo)

### 1. Proyecto, versiones y estructura

- Scaffold Angular 21 standalone en `frontend/` con `provideZonelessChangeDetection()`, TypeScript estricto (`strict`, `noImplicitAny`, `strictNullChecks`, `noUncheckedIndexedAccess`, sin `any` injustificado) y todas las componentes `standalone` + `ChangeDetectionStrategy.OnPush`; regla ESLint `@angular-eslint/prefer-on-push-component-metadata` (error) y `@angular-eslint/prefer-standalone` (error), más `@typescript-eslint/no-explicit-any` (error).
- Estructura acordada con `FRONTEND-STACK.md`:

```text
frontend/
  angular.json, package.json, package-lock.json, tsconfig*.json, eslint.config.js
  ng-openapi-gen.json, proxy.conf.json, .postcssrc.json, playwright.config.ts
  public/i18n/{es,en}/{errors,menu,layout,shared}.json
  src/environments/environment.ts, environment.production.ts
  src/styles.scss
  src/app/
    app.config.ts, app.routes.ts, app.component.ts
    core/
      api/generated/            (generado por ng-openapi-gen; no se edita)
      api/                      (fachada tipada si hace falta)
      auth-session/             (SessionExpiryService para HIST-025)
      csrf/                     (lectura cookie, CsrfTokenService, csrfInterceptor)
      errors/                   (modelo ErrorResponse, errorInterceptor, GlobalErrorHandler, FieldErrorsService)
      i18n/                     (loader, LanguageService, LocalizedDate/Number pipes)
      layout/                   (ViewportService/breakpoint md)
      menu/                     (configuración y MenuService)
      version/                  (EditVersionService)
    shared/ui/                  (page-header, confirm-dialog, data-table, estados y selector de idioma)
    shared/forms/               (FieldErrorComponent y helpers de Typed Reactive Forms)
    features/home/              (página inicial mínima)
    features/placeholders/      (envoltorio de rutas de módulos aún sin pantalla)
    features/errors/            (páginas 403 y 404)
  e2e/                          (smoke Playwright + axe)
```

- Versiones fijadas en `package.json`/`package-lock.json` (ver ADR-025): Angular framework/CLI/build/compiler-cli `21.2.25`, `@angular/material`/`@angular/cdk` `21.0.0`, TypeScript `5.9.0`, Tailwind `4.0.0` + `@tailwindcss/postcss` `4.0.0`, Transloco `7.0.0`, `ng-openapi-gen` `0.50.0`, Vitest `4.1.11` + `@vitest/coverage-v8` `4.1.11` + `jsdom` `26.0.0`, `@playwright/test` `1.50.0`, `axe-core` `4.10.0` + `@axe-core/playwright` `4.10.0`, ESLint `9.0.0` + `angular-eslint` `21.0.0`. Sin `zone.js` (zoneless). No se instala Chart.js/ng2-charts.
- Scripts: `start` (`ng serve --host 0.0.0.0 --proxy-config proxy.conf.json`), `build`, `build:prod`, `lint`, `test`, `test:ci` (una pasada con cobertura), `verify` (`lint` + `test:ci` + `build:prod`), `api:generate`, `e2e`.
- Estilos: Tailwind 4 por PostCSS importando solo `theme.css` y `utilities.css` con `@source` a `src/` (nunca `preflight`, ni `@import "tailwindcss"` completo), y tema Material 3 único en `styles.scss` (`mat.theme`); estilos base mínimos para `html/body`, foco visible y `overflow-wrap`, sin ocultar desbordamientos reales.

### 2. Cliente de API generado

- `ng-openapi-gen.json` con `input: "http://localhost:8080/v3/api-docs"` (perfil `local` del backend), `output: "src/app/core/api/generated"`; `npm run api:generate` ejecuta `ng-openapi-gen --config ng-openapi-gen.json`. El README explica arrancar el backend en `local` antes de regenerar y que el resultado se versiona.
- El código generado usa `HttpClient` con URL base relativa (mismo origen), modela peticiones/respuestas tipadas (incluidos `ErrorResponse`/`FieldErrorDetail` y `MeModuleResponse`) y vive aislado en `src/app/core/api/generated/`; queda excluido de ESLint y de la cobertura (código generado), no se edita a mano y se consume desde servicios de `core/`/`features/` (ninguna componente llama a `HttpClient` directamente).

### 3. CSRF y errores centralizados

- **CSRF (`csrfInterceptor`)**: lee la cookie `XSRF-TOKEN` a través de `DOCUMENT` y, para toda petición a `/api/v1/**` con método `POST`/`PUT`/`PATCH`/`DELETE` (misma origin), añade `X-XSRF-TOKEN` con su valor si no venía ya. Ante `403` con `code = CSRF_TOKEN_INVALID`, `CsrfTokenService.refresh()` hace una sola `GET /api/v1/ping` (single-flight, con contexto que salta el propio interceptor y el de errores) para que el backend reemita la cookie, avisa al usuario con el mensaje traducido `errors.CSRF_TOKEN_INVALID` y no reintenta automáticamente la mutación (evita efectos duplicados). El `errorInterceptor` ignora expresamente ese código para no duplicar aviso.
- **Errores (`errorInterceptor`)** sobre el modelo `ErrorResponse` de HIST-011, sin usar jamás `body.message`:
  - `401 UNAUTHENTICATED`: emite evento en `SessionExpiryService` (que HIST-025 conectará con limpieza de estado y redirección a `/login`); no muestra mensaje genérico adicional.
  - `403` (salvo `CSRF_TOKEN_INVALID`) y `404`: navegan a `/forbidden` y `/not-found` respectivamente (pantallas uniformes, con el código traducido); la ruta comodín `**` también cae en `/not-found`.
  - `400 VALIDATION_ERROR`: `ServerFieldErrorsService.apply(form, fieldErrors)` mapea cada `fieldErrors[]` por `field` y `code` al control correspondiente (incluidos nombres anidados), guardando `control.setErrors({ server: { code } })`; un `FieldErrorComponent` compartido muestra `errors.<CODE>` traducido. Un 400 sin `fieldErrors` o `MALFORMED_REQUEST` muestra aviso traducido.
  - `409` y demás códigos con `code`: mensaje traducido por `errors.<CODE>` en el idioma activo mediante `NotificationService` (MatSnackBar). `OPTIMISTIC_LOCK_CONFLICT` abre `ConfirmDialogComponent` con la acción «Recargar»; si se acepta, ejecuta la recarga registrada en el contexto de la petición o recarga la vista.
  - Código desconocido: `errors.UNKNOWN_CODE` (nunca el `message` del backend). `5xx` y errores de red (`status = 0`): aviso genérico `errors.NETWORK_ERROR`/`errors.SERVER_ERROR`.
- **`GlobalErrorHandler`**: implementación de `ErrorHandler` registrada en `app.config.ts`; registra solo contexto seguro (sin tokens, cookies, cuerpos ni datos personales) y muestra aviso genérico traducido.
- Orden de interceptores: `errorInterceptor` antes que `csrfInterceptor` en la cadena de petición para que, en la respuesta, CSRF trate primero el `CSRF_TOKEN_INVALID`; pruebas con `HttpTestingController` cubren cabecera, refresco único, aviso, 401, 403/404, 400 por campo, 409 con recarga, 5xx/red y código desconocido.

### 4. `AccessService`, menú y rutas

- `AccessService` (`core/`): state signal privado y `computed()` de roles a partir de `GET /api/v1/me/modules` (filtra defensivamente `active === true` y rol `READER`/`ADMIN`; backend ya filtra). Expone `role(code)` (`READER`, `ADMIN` o `NO_ACCESS` si el módulo no está), `canRead(code)` (rol `READER` o `ADMIN`), `canWrite(code)` (rol `ADMIN`), estado de carga/error y `reload()` para refrescar tras cambios sobre el propio usuario. Ocultar acciones con `canRead`/`canWrite` es solo comodidad; la seguridad sigue en el backend.
- Configuración de menú (`MENU_CONFIG`) como tabla código → `{ route, icon, group }`; los seis códigos `users`, `groups`, `modules`, `access-logs`, `mailbox`, `mail-filters` se asocian a rutas `/users`, `/groups`, `/modules`, `/access-logs`, `/mailbox`, `/mail-filters`, iconos Material y grupo `maintenance` («Mantenimiento»). Un código sin ruta configurada no se muestra; un módulo `NO_ACCESS`/ausente tampoco. El grupo «Mantenimiento» se calcula con `computed()` y se oculta si queda vacío.
- Rutas lazy: `/` (home mínima), las seis rutas de módulo con `loadComponent` a un envoltorio provisional (sin implementar pantallas de módulo), `/mailbox` y `/mail-filters` como rutas padre para que HIST-031 e HIST-033 cuelguen sus pantallas hijas y se alcancen desde la pantalla padre, `/forbidden`, `/not-found` y `**`.
- Layout (`MainLayoutComponent`): barra superior con nombre de aplicación y selector de idioma (`LanguageSelectorComponent`), contenedor `mat-sidenav` con menú lateral. Breakpoint `md` = `(min-width: 768px)` (coincide con Tailwind `md`) mediante `ViewportService`/`BreakpointObserver`: `mode="side"` y permanente desde `md`; por debajo, `mode="over"` con panel deslizante cerrado por defecto y botón de menú accesible. Las páginas usan contenedor fluido y `min-w-0` para ser usables a 360 px sin scroll horizontal de página.

### 5. Componentes compartidos y versión

- `PageHeaderComponent` (título/subtítulo por clave i18n y proyección de acciones), `ConfirmDialogComponent` + servicio (título/mensaje/acciones por claves i18n, devuelve confirmación), `DataTableComponent` (tabla Material paginada con `mat-paginator`; por debajo de `md` cambia a tarjetas con los mismos datos; estados de carga/vacío/error integrables; entradas con `input()` y salidas con `output()`), `LoadingStateComponent`, `EmptyStateComponent`, `ErrorStateComponent` (spinner, mensaje vacío y error con acción reintentar, todo traducible) y `FieldErrorComponent`. Todos standalone, OnPush, sin textos fijos.
- `EditVersionService` compartido: guarda la `version` recibida por clave de entidad, la inyecta en el payload de guardado (`withVersion`) y sustituye el valor por la `version` devuelta por la API (`applySaved`), con `clear`; los formularios de edición futuros conservan y envían la versión recibida y actualizan con la devuelta.

### 6. i18n y localización

- Transloco con `es` por defecto y `en` preparado con la misma estructura de claves; ficheros por feature en `public/i18n/{es,en}/{errors,menu,layout,shared}.json`, cargados por un `TranslocoLoader` propio que combina los ficheros del idioma en un namespace común (`errors.<CODE>`, `menu.*`, `layout.*`, `shared.*`).
- `LanguageService` inicializa el idioma guardado (validado contra disponibles; `es` por defecto), cambia con `setActiveLang` sin recargar y persiste en `localStorage` únicamente la preferencia de idioma; `LanguageSelectorComponent` en la barra superior. Nada de sesión/tokens en `localStorage`/`sessionStorage`.
- `LocalizedDatePipe` y `LocalizedNumberPipe` con `Intl.DateTimeFormat`/`Intl.NumberFormat` según locale `es-ES`/`en-US` y idioma activo (reactivos al cambio de idioma).
- Prueba Vitest que lee `docs/api/error-codes.md` y verifica que todos los códigos de sus tablas (`ErrorCode`, `FieldErrorCode`, `lastErrorMessage` y `lastError`) tienen clave `errors.<CODE>` en `es` y `en`; además claves de fallback `UNKNOWN_CODE`, `NETWORK_ERROR` y `SERVER_ERROR`. Ningún texto visible en plantillas o código.

### 7. Pruebas, proxy y documentación

- Vitest mediante `@angular/build:unit-test` con cobertura V8 (`@vitest/coverage-v8`), umbral ≥ 80 % de líneas/branches/funciones/statements sobre `src/app/**` excluyendo `core/api/generated/**` y ficheros de configuración del scaffold; `npm run verify` = lint + test con cobertura + build de producción.
- Unitarias: `AccessService` (signals, `NO_ACCESS`, `canRead`/`canWrite`, `reload`), menú/configuración (filtrado, grupo vacío, sin ruta), interceptores CSRF y errores (todos los casos anteriores y `OPTIMISTIC_LOCK_CONFLICT`), `GlobalErrorHandler`, `EditVersionService`, componentes compartidos incluido cambio tabla→tarjetas y paginación, `LanguageService`/pipes y prueba de traducciones de todos los códigos.
- Playwright con dos proyectos (`desktop-chromium` y `mobile-chromium` a 360 px) y `@axe-core/playwright`; test de humo con `page.route` simulando `GET /api/v1/me/modules` (seis módulos) verifica arranque, menú permanente en escritorio, panel deslizante en móvil, ausencia de scroll horizontal a 360 px y sin violaciones axe graves/críticas. `npm run e2e` es independiente de `verify`; README documenta instalar navegadores.
- `proxy.conf.json` en desarrollo reenvía `/api`, `/oauth2`, `/login/oauth2` y `/v3/api-docs` a `http://localhost:8080` (mismo origen, sin CORS); `environment*.ts` solo contiene `production` y rutas relativas, sin secretos. `frontend/README.md` documenta arrancar (prerrequisitos Node/npm, `npm ci`, `npm start`, backend local), probar (`verify`, `test`, `e2e`), regenerar el cliente (`api:generate`) y añadir un idioma, además de arquitectura, proxy, i18n, errores/CSRF y seguridad.

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `frontend/package.json`, `package-lock.json`, `angular.json`, `tsconfig*.json`, `eslint.config.js` | Nuevo proyecto Angular 21 standalone/zoneless, TypeScript estricto, scripts y versiones fijadas; regla OnPush. |
| `frontend/.postcssrc.json`, `src/styles.scss`, tema Material, Tailwind sin preflight | Configuración de estilos y único tema Material 3. |
| `frontend/ng-openapi-gen.json`, `scripts/api-generate.*`, `src/app/core/api/generated/**`, `npm run api:generate` | Generación del cliente tipado sobre `HttpClient` desde `/v3/api-docs` (OpenAPI 3.1); carpeta generada no editada. |
| `frontend/src/app/core/csrf/**`, `core/errors/**`, `core/auth-session/**` | Interceptores CSRF y de errores, lectura de cookie, refresco `GET /api/v1/ping`, `GlobalErrorHandler`, `SessionExpiryService`, `ServerFieldErrorsService` y `NotificationService`. |
| `frontend/src/app/core/access.service.ts` (o `core/access/`), `core/menu/**`, `core/version/**` | `AccessService` con signals/computed y `reload()`; configuración/menuService; `EditVersionService`. |
| `frontend/src/app/core/i18n/**`, `public/i18n/{es,en}/*.json` | Transloco, ficheros por feature, cambio y persistencia de idioma, pipes de fecha/número y prueba de códigos de error. |
| `frontend/src/app/shared/**` | Cabecera de página, diálogo de confirmación, tabla paginada table→cards, estados de carga/vacío/error y `FieldErrorComponent`. |
| `frontend/src/app/features/**`, `app.routes.ts`, `core/layout/**` | Layout responsive, menú, rutas lazy de los seis módulos (placeholder), rutas padre `mailbox`/`mail-filters`, home y páginas 403/404. |
| `frontend/proxy.conf.json`, `environment*.ts`, `README.md` | Proxy de desarrollo same-origin, configuración sin secretos y documentación de arranque/pruebas/cliente/idioma. |
| `frontend/playwright.config.ts`, `e2e/**` | Dos proyectos escritorio/móvil, axe y humo con API simulada. |
| Backend / OpenAPI / datos | Sin cambios: se consumen endpoints y contratos existentes; sin migraciones. |

APIs consumidas: `GET /api/v1/me/modules`, `GET /api/v1/ping` (refresco CSRF), y el contrato OpenAPI completo para el cliente generado (incluidos `GET /api/v1/modules`, `/api/v1/auth/me`, etc.). No se crean APIs ni datos nuevos.

## Modo y escalado (condiciones evaluadas)

Feature ⇒ Modo Completo.
- API pública: **No** (sin cambios en backend ni contrato; solo consumo).
- Modelo de datos: **No** (sin entidades, tablas ni migraciones).
- Seguridad: **Sí** (interceptores CSRF/errores, cookie por `DOCUMENT`, sin secretos, sin tokens en storage, hooks de sesión).
- Más de un módulo: **No** en backend; el frontend se organiza en `core`/`shared`/`features` y afecta a la base de todas las features futuras.
- Merece ADR: **Sí** → `ADR-025` (stack, versiones, generador OpenAPI, i18n y pruebas).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-158 | Fijar Angular 21/Tailwind 4 puede arrastrar incompatibilidades o avisos OSV posteriores. | Media | Versiones fijadas y verificadas con OSV (control y 0 avisos); `package-lock.json`; revisión de avisos en dev/verify y actualización dentro de la línea 21.2.x si aparece un parche. |
| RSK-159 | `npm run api:generate` depende de que el backend `local` exponga `/v3/api-docs`. | Media | Código generado versionado para compilar sin backend; README con el orden de arranque del backend y regeneración; fallo explícito si la URL no responde. |
| RSK-160 | El catálogo `docs/api/error-codes.md` crece y las traducciones quedan desincronizadas. | Media | Prueba Vitest que extrae todos los códigos del documento y exige `errors.<CODE>` en `es` y `en`; fallback `UNKNOWN_CODE`. |
| RSK-161 | Desbordamiento horizontal o menú inutilizable a 360 px. | Media | Layout con `min-w-0`/flex y tabla que pasa a tarjetas; Playwright móvil 360 px comprueba `scrollWidth <= innerWidth`; axe en ambos proyectos. |
| RSK-162 | Refresco de CSRF en bucle o avisos/errores duplicados. | Media | `CsrfTokenService` single-flight, petición de refresco con contexto excluido, sin reintento automático de la mutación y `errorInterceptor` ignora `CSRF_TOKEN_INVALID`; pruebas con `HttpTestingController`. |
| RSK-163 | Uso indebido de `localStorage` con datos de sesión. | Baja | Solo se persiste la clave de idioma; ninguna prueba/implementación guarda tokens o datos de usuario; revisión en verificación/seguridad. |

## Plan y etapas

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | Scaffold Angular 21 standalone/zoneless en `frontend/`: `package.json` con versiones fijadas y scripts (`verify`, `lint`, `test:ci`, `build:prod`, `api:generate`, `e2e`), `angular.json`, TypeScript estricto, ESLint (standalone, OnPush, sin `any`), `app.config`/`app.routes`/`app.component`, `index.html`. | Frontend | 1 |
| 2 | Tema único Angular Material 3 + Tailwind 4 vía `@tailwindcss/postcss` sin `preflight`, estilos base y accesibilidad. | Frontend | 1 |
| 3 | Infraestructura de pruebas: builder `@angular/build:unit-test` con Vitest 4.1.11, cobertura V8 ≥80 % (excluyendo generado), configuración de `playwright.config.ts` con dos proyectos y axe. | Frontend | 1 |
| 4 | i18n base: Transloco, loader por ficheros de feature, `LanguageService` con persistencia del idioma, ficheros `es`/`en` (incluidas todas las claves `errors.<CODE>` del catálogo), pipes de fecha/número y prueba de paridad de códigos. | Frontend | 1 |
| 5 | Generar y commitear el cliente OpenAPI con `ng-openapi-gen` (`ng-openapi-gen.json`, `src/app/core/api/generated/**`), exclusiones de lint/cobertura y script `api:generate` documentado. | Frontend | 2 |
| 6 | Servicios base de retroalimentación: `NotificationService`, `SessionExpiryService`, `ConfirmDialogComponent` + servicio y `GlobalErrorHandler` (sin datos sensibles en logs). | Frontend | 2 |
| 7 | `csrfInterceptor` + lectura de cookie `XSRF-TOKEN` con `DOCUMENT` + `CsrfTokenService` (refresco `GET /api/v1/ping`, single-flight, aviso) y pruebas. | Frontend | 2 |
| 8 | `errorInterceptor` + `ServerFieldErrorsService` + `FieldErrorComponent` (matriz 400/401/403/404/409/5xx/red, `OPTIMISTIC_LOCK_CONFLICT` con recarga, nunca `message` del backend) y pruebas. | Frontend | 2 |
| 9 | `AccessService` (signals y computed, `role`, `canRead`, `canWrite`, `NO_ACCESS`, `reload`) y `EditVersionService` (conservar/enviar/sustituir `version`) con pruebas. | Frontend | 2 |
| 10 | Configuración de menú y `MenuService`: tabla de los seis códigos, grupo «Mantenimiento» oculto si vacío, módulos sin ruta o sin acceso excluidos, `MenuComponent` y pruebas. | Frontend | 3 |
| 11 | Layout responsive: barra superior, `mat-sidenav` permanente desde `md` (`(min-width: 768px)`) y panel deslizante por debajo, `ViewportService`, `LanguageSelectorComponent`, rutas lazy de home/módulos placeholder y rutas padre `mailbox`/`mail-filters`; pruebas de adaptación. | Frontend | 3 |
| 12 | Componentes compartidos de estado y cabecera: `PageHeaderComponent`, `LoadingStateComponent`, `EmptyStateComponent`, `ErrorStateComponent` con pruebas. | Frontend | 3 |
| 13 | `DataTableComponent` paginada con paso a tarjetas por debajo de `md` y `mat-paginator`, con pruebas. | Frontend | 3 |
| 14 | Pantallas 403/404, ruta comodín y página home mínima con i18n; pruebas de navegación y traducciones. | Frontend | 3 |
| 15 | Playwright: dos proyectos escritorio/móvil, axe y test de humo con `GET /api/v1/me/modules` simulado (arranque, menú adaptativo, sin scroll horizontal a 360 px); ejecutarlo en verde. | Frontend | 4 |
| 16 | `frontend/README.md`: arrancar, probar, regenerar cliente, añadir idioma, proxy, i18n, errores/CSRF, Playwright y ausencia de secretos. | Frontend | 4 |
| 17 | Cierre dev: `npm run verify` y `npm run e2e` en verde, cobertura ≥80 % del código nuevo, sin secretos y README al día; evidencia para REPORT-024. | Frontend | 4 |

Etapas: dev ✔ · devops: Sí (Feature; sin artefactos de despliegue nuevos: verifica que no se añaden Dockerfile/compose/CI/secretos y registra en Operación que gate 12 no aplica con evidencia de `npm ci`, `npm run build:prod` y ausencia de secretos en `frontend/`; no requiere `dind`) · verify ✔ · review ✔.

Orden estándar `dev` (tandas 1→4) → `devops` → `verify` → `review` → G2. No hay desviación del orden; no hay tarea de ficheros de despliegue porque el alcance no incluye despliegue.

## Trazabilidad

Origen `docs/backlog/HIST-024.md` (CA1–CA18) → `DESIGN-024` + `ADR-025` → tareas 1–17 (Tandas 1–4) → pruebas unitarias/Playwright y `frontend/README.md` → `REPORT-024`. Dependencias verificadas en `DESIGN-011` (errores/`version`), `DESIGN-012` (`/me/modules`) y `DESIGN-017` (CSRF/sesión/same-origin).
