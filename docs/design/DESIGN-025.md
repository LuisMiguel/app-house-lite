# DESIGN-025

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Login con Google en frontend sobre la sesión de servidor de HIST-017/HIST-024: servicio de sesión en signals con carga inicial por `GET /api/v1/auth/me`, guarda de rutas con retorno interno, pantalla `/login` con códigos de error, menú de usuario con cierre de sesión e idioma, aviso de sesión caducada en 401 y pruebas unitarias y Playwright. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Solo `frontend/`: `core/auth-session` (nuevo `SessionService` y `authGuard`; se sustituye `SessionExpiryService`), `errorInterceptor` (401 → sesión), rutas (login y páginas de error públicas; layout protegido), `features/login`, `core/layout`, `features/home`, i18n (`auth.json` + claves), `README.md` y `e2e`. Sin cambios de backend, OpenAPI, datos ni dependencias. |
| **Riesgos que aceptas** | RSK-164 (Media): los navegadores de Playwright pueden no estar disponibles en el contenedor y CA12 quedaría sin evidencia ejecutada. RSK-165 (Media): doble navegación/parpadeo al consumir el retorno pendiente. RSK-166 (Baja): las páginas de error pasan a mostrarse sin layout. RSK-167 (Media): `sessionStorage` solo guarda la ruta interna pendiente, no sesión ni tokens. |
| **Te señalo** | ADR-026 (sesión en memoria + cookie HttpOnly y `returnUrl` interno en `sessionStorage`). Sin dependencias ni versiones nuevas; no aplica consulta OSV/Context7. `devops` se ejecuta por ser Feature, sin ficheros de despliegue nuevos. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | La persona que aprueba · 2026-12-26 · Aprobado |

## Metadatos (L)

Origen: `docs/backlog/HIST-025.md` · Loop: Feature · Modo: Completo · PR: pendiente (se abre tras el primer commit de `dev`) · ADR: ADR-026 · Fecha: 2026-12-26

## Alcance (L)

Incluido: página de login, servicio de sesión, guardas de ruta, cierre de sesión, pantallas de acceso denegado y de error, aviso de sesión caducada, menú de usuario y home con módulos accesibles, pruebas unitarias y Playwright, textos i18n y README de frontend. Excluido: aprobación de usuarios (HIST-028), registro de accesos y módulos de negocio; cambios de backend/OpenAPI, del modelo de datos y de artefactos de despliegue.

## Situación actual · Análisis (L)

- HIST-017 y HIST-024 están implantadas: el backend redirige el éxito a `APP_FRONTEND_URL`, las denegaciones a `/login?error=<código>` cerrado (`PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED`, `ERROR`), la sesión es la cookie `HttpOnly` `JSESSIONID` y el cliente generado ya expone `AuthService.me()` (`GET /api/v1/auth/me`), `logout()` (`POST /api/v1/auth/logout`, cabecera `X-XSRF-TOKEN`) y el flujo OAuth.
- En frontend no hay pantalla `/login`, ni servicio de sesión, ni guarda: todas las rutas cuelgan de `MainLayoutComponent` y `/forbidden`/`/not-found` también. `errorInterceptor` emite todo 401 a `SessionExpiryService` sin limpiar estado ni navegar (así lo dejó previsto DESIGN-024). `MainLayoutComponent` muestra título y selector de idioma, sin usuario ni cierre de sesión. `HomeComponent` es estático.
- `proxy.conf.json` ya reenvía `/api`, `/oauth2` y `/login/oauth2` al backend; el cliente generado usa URLs relativas al mismo origen. `FeatureTranslocoLoader` carga `errors/menu/layout/shared`; `translation-catalog.spec.ts` exige paridad `es`/`en`.
- Definition of Ready: origen, alcance, 13 criterios de aceptación, prioridad Alta y dependencias HIST-017/HIST-024 implantadas. Cumple.

## Solución (Completo)

### 1. Sesión (`core/auth-session/session.service.ts`, `auth.guard.ts`, `return-url.ts`)

- `SessionService` (root, signals) sustituye a `SessionExpiryService` (se elimina y se migran sus pruebas):
  - `status: 'initializing' | 'authenticated' | 'anonymous'` (inicial `initializing`), `user: SessionUser | null` con `{ email, firstName, lastName, group }` normalizados desde `MeResponse` (`group` = `group?.name ?? null`, textos ausentes → `''`) y `expiredNotice: boolean` (aviso de sesión finalizada). `computed`: `initializing`, `authenticated`, `displayName` (`firstName + lastName` recortados; si vacío, `email`).
  - `ensureLoaded(): Observable<void>` single-flight (`shareReplay`) con `AuthService.me()`: 200 fija `user` y `authenticated`, limpia `expiredNotice`; 401 deja `anonymous` y `user = null` sin aviso; cualquier otro error deja `anonymous` (el `errorInterceptor` muestra su aviso central). `status` nunca queda en `initializing`.
  - `logout(): void`: lee el token con `CsrfTokenService.getToken()` (si falta, un único `refresh()`), llama a `AuthService.logout({ 'X-XSRF-TOKEN': token })`, y al terminar (éxito o error) limpia `user`, pasa a `anonymous`, limpia `expiredNotice` y el retorno pendiente, y navega a `/login`. Los errores siguen pasando por `errorInterceptor` (mensaje traducido); el estado local se limpia igualmente (CA6).
  - `handleUnauthorized(): void`: si `status === 'authenticated'` limpia la sesión, marca `expiredNotice = true` y navega a `/login` (CA7); si está `initializing` o `anonymous` no hace nada (el 401 del arranque en `GET /api/v1/auth/me` no muestra aviso, CA3).
  - `buildLoginUrl()` no se necesita: botón es un `<a href="/oauth2/authorization/google">` (redirección completa).
- Retorno interno (`return-url.ts`): clave `app-house-lite.return-url` en `sessionStorage` con **solo** la ruta relativa interna (path + query), nunca tokens ni datos de usuario. `sanitizeReturnUrl`: debe empezar por `/` único, rechaza `//`, backslash, esquemas/URLs absolutas, caracteres de control, `/login` y `/forbidden`/`/not-found`, y se valida resolviendo contra el origen actual; longitud máxima 512. `saveReturnUrl` solo se invoca desde la guarda cuando no hay sesión; `consumeReturnUrl` devuelve y borra la ruta una vez usada.
- `authGuard` (functional `CanActivateFn` sobre la ruta del layout, protege todas las hijas): espera a `ensureLoaded()`. Autenticado: si hay retorno pendiente y el destino es `/` o `/login`, devuelve `UrlTree` al retorno y lo consume; si no, `true`. Anónimo: guarda la ruta solicitada (si es interna y no es pantalla pública) y devuelve `UrlTree` a `/login` (CA4). Sin sesión no se activa ningún componente protegido.

### 2. Arranque, rutas y pantallas públicas

- `App` (`app.component.ts`): inyecta `SessionService`, lanza `ensureLoaded()` incondicionalmente al arrancar (CA3) y muestra `LoadingStateComponent` mientras `initializing()`, manteniendo `<router-outlet />` en el DOM; la guarda retiene la navegación hasta resolver, así no hay parpadeo de pantallas protegidas.
- Rutas top-level en `app.routes.ts`: `login` (lazy `LoginComponent`), `forbidden` y `not-found` (públicas, fuera del layout), `''` con `MainLayoutComponent` y `canActivate: [authGuard]` con hijas `''` (home) y las seis de módulo, y `**` → `/not-found` al final. Las pantallas de error quedan accesibles sin sesión (CA4; cambia su aspecto al perder barra y menú, RSK-166). El wildcard no requiere sesión.
- `LoginComponent` (`features/login/`, standalone, OnPush, lazy): título y texto i18n, enlace/botón `<a mat-flat-button href="/oauth2/authorization/google">` con texto traducido «Entrar con Google» (navegación de página completa, usable con teclado y táctil a 360 px), y alertas `role="alert"`:
  - `?error=<código>` (lectura reactiva de `queryParamMap`): código conocido del conjunto `PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED`, `ERROR` → `auth.login.errors.<CÓDIGO>`; código desconocido → `auth.login.errors.GENERIC`; sin parámetro no hay alerta. El parámetro solo pinta texto: no concede sesión ni navega (CA5).
  - `session.expiredNotice()` → `auth.login.sessionExpired` (CA7).
  - Si tras `ensureLoaded()` ya hay sesión autenticada, redirige al retorno pendiente o a `/` (no muestra el botón) (CA4).
- Páginas `/forbidden` y `/not-found` se mantienen con `ErrorPageComponent` y sus claves actuales.

### 3. Barra superior, cierre de sesión y home

- `MainLayoutComponent`: la barra superior mantiene título truncable (`min-w-0 truncate`) y añade un menú de usuario (`MatMenuModule`) con botón accesible (`aria-haspopup="menu"`, `aria-label` i18n) que muestra `session.displayName()` truncado (`max-w` acotado por viewport) y, en el panel, `LanguageSelectorComponent` reutilizado y un `button mat-menu-item` «Cerrar sesión» que invoca `session.logout()` y cierra el menú (CA6, CA8). Se retira el selector de idioma suelto de la barra para no desbordar en móvil; no hay scroll horizontal a 360 px.
- `HomeComponent`: mantiene cabecera y descripción, añade saludo con `auth.user.greeting` parametrizado con `session.displayName()` (si hay usuario) y la lista «Tus módulos» con enlaces (`routerLink`, icono y etiqueta `menu.*`) a los módulos accesibles calculados con `MenuService.items()` (solo `canRead`), o mensaje `layout.home.noModules` si no hay ninguno (CA9). No duplica configuración de rutas/iconos.
- `errorInterceptor`: en 401 llama a `SessionService.handleUnauthorized()` en lugar de `SessionExpiryService.notifyExpired()`; sin mensaje genérico adicional; el resto de códigos no cambia. `SessionExpiryService` y su spec se eliminan/migran para no dejar código muerto.

### 4. i18n y textos

- Nuevo `public/i18n/{es,en}/auth.json` con `auth.login` (título, subtítulo, `googleButton`, `sessionExpired`, `errors.PENDING|REJECTED|DISABLED|DOMAIN_NOT_ALLOWED|EMAIL_NOT_VERIFIED|ERROR|GENERIC`), `auth.menu` (`userMenu`, `logout`) y `auth.user.greeting`. Claves de home nuevas en `layout.json` (`layout.home.greeting`, `layout.home.modulesTitle`, `layout.home.noModules`).
- `FeatureTranslocoLoader.FEATURE_TRANSLATION_FILES` añade `auth`; `translation-catalog.spec.ts` incorpora `auth` a `FEATURES` y comprueba las claves nuevas y la paridad `es`/`en`. Todos los textos visibles y `aria-label` salen de i18n; sin secretos (CA13).

### 5. Pruebas (CA1, CA11, CA12, CA13)

- Vitest (umbral global 80 % de statements/branches/functions/lines ya configurado; CA13):
  - `SessionService`: 200 mapea usuario y grupo, 401 anónimo sin aviso, otro error anónimo, single-flight, `handleUnauthorized` con sesión activa vs `initializing`/`anonymous`, `logout` con cabecera `X-XSRF-TOKEN` (y refresco si falta token), limpieza y navegación en éxito y error; `return-url` (ruta interna válida, absoluta/`//`/backslash/`/login`/páginas de error rechazadas, consumo único).
  - `authGuard`: autenticado pasa, anónimo guarda retorno y va a `/login`, consumo del retorno en `/` y `/login`, rutas públicas sin guarda.
  - `LoginComponent`: enlace `href="/oauth2/authorization/google"` y texto traducido; cada código conocido, desconocido → genérico, sin parámetro sin alerta; aviso de sesión caducada; autenticado redirige; el código de error no crea sesión.
  - `errorInterceptor`: 401 delega en `SessionService.handleUnauthorized` sin aviso adicional (resto de casos actuales intactos).
  - `MainLayoutComponent`: nombre de usuario, menú con cierre de sesión y selector de idioma, clic en cerrar sesión, responsive sin cambios de comportamiento; `HomeComponent`: saludo y enlaces solo a módulos accesibles / mensaje sin módulos; `App`: carga inicial y estado de carga; `app.routes.spec.ts`: guarda, `/login` y errores públicos actualizados (sin pedir sesión en páginas de error); `translation-catalog.spec.ts` con `auth`.
- Playwright (`e2e/auth.spec.ts` para escritorio y móvil ya definidos en `playwright.config.ts`, backend y Google simulados con `page.route`; se actualiza `e2e/smoke.spec.ts` para simular sesión): aprobado (clic en Google → 302 a `/` → `/auth/me` 200 → home con nombre), `PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED` (302 a `/login?error=CÓDIGO`, mensaje traducido y botón visible), sesión caducada (`/auth/me` 200 y petición posterior 401 → `/login` con aviso), cierre de sesión (cookie `XSRF-TOKEN`, `POST /api/v1/auth/logout` con cabecera `X-XSRF-TOKEN`, 204 → `/login`, sin sesión y sin desbordamiento a 360 px). `npm run e2e` sigue fuera de `npm run verify` (CA1 = `npm run verify`).
- No se guarda token ni dato de sesión en `localStorage`/`sessionStorage` (solo preferencia de idioma y ruta interna de retorno); prueba/inspección en e2e (CA10).

### 6. Documentación

- `frontend/README.md`: nueva sección de sesión y acceso (carga `/api/v1/auth/me`, estados, guarda, `/login` y códigos, retorno interno, menú de usuario, cierre de sesión con CSRF, 401/aviso de caducidad), actualización de i18n (cinco ficheros incluido `auth.json`), seguridad (`sessionStorage` solo ruta interna; sesión en memoria + cookie HttpOnly) y pruebas (`e2e/auth.spec.ts`). Sin cambios en `backend/README.md` ni OpenAPI (no cambia API ni comportamiento de backend).

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `frontend/src/app/core/auth-session/session.service.ts`, `auth.guard.ts`, `return-url.ts` | Nuevos: estado de sesión en signals, carga inicial, logout, 401, guarda y validación del retorno interno. |
| `frontend/src/app/core/auth-session/session-expiry.service.ts` (+ spec) | Se elimina al sustituirse por `SessionService`. |
| `frontend/src/app/core/errors/error.interceptor.ts` (+ spec) | 401 → `SessionService.handleUnauthorized()`; sin aviso adicional. |
| `frontend/src/app/features/login/**` | Nueva página de login con Google, errores traducidos y aviso de sesión finalizada. |
| `frontend/src/app/app.routes.ts`, `app.routes.spec.ts`, `app.component.ts` (+ spec) | Rutas públicas (`/login`, `/forbidden`, `/not-found`), layout protegido por `authGuard`, wildcard a `/not-found`; estado de carga inicial. |
| `frontend/src/app/core/layout/main-layout.component.ts` (+ spec) | Menú de usuario con nombre, cierre de sesión y selector de idioma; sin desborde móvil. |
| `frontend/src/app/features/home/home.component.ts` (+ spec) | Saludo personalizado y enlaces a módulos accesibles. |
| `frontend/public/i18n/{es,en}/auth.json`, `layout.json`, `core/i18n/feature-transloco-loader.ts`, `translation-catalog.spec.ts` | Textos de login/sesión/usuario/hogar y carga/verificación de claves. |
| `frontend/e2e/auth.spec.ts`, `e2e/smoke.spec.ts` | Flujos de sesión en escritorio y móvil; humo con sesión simulada. |
| `frontend/README.md` | Documentación de sesión/login, i18n, seguridad y pruebas. |
| Backend, OpenAPI, datos, dependencias y despliegue | Sin cambios. |

APIs consumidas: `GET /api/v1/auth/me`, `POST /api/v1/auth/logout` (con `X-XSRF-TOKEN`), navegación completa a `/oauth2/authorization/google`, `GET /api/v1/me/modules` (existente) y `GET /api/v1/ping` (refresco CSRF existente). Sin APIs ni datos nuevos.

## Modo y escalado (condiciones evaluadas)

Loop Feature → Modo Completo. Condiciones: API pública: No (solo se consumen las existentes) · Modelo de datos: No · Seguridad: Sí (sesión, guarda, logout con CSRF, ausencia de tokens en almacenamiento web, validación de retorno interno) · Más de un módulo: No (un único frontend, varias áreas internas) · Merece ADR: Sí → ADR-026.

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-164 | Los navegadores de Playwright no estén disponibles en el contenedor y CA12 no se pueda ejecutar. | Media | Instalar Chromium en ruta escribible (`PLAYWRIGHT_BROWSERS_PATH`); si no es posible, `verify` lo registra como evidencia ausente y la persona decide en G2. |
| RSK-165 | El consumo del retorno pendiente o la espera de la guarda provoquen doble navegación o parpadeo de una pantalla protegida. | Media | `ensureLoaded` single-flight con `shareReplay`, estado `initializing` con `LoadingStateComponent`, guarda que retiene la navegación y pruebas unitarias/e2e de transiciones y ausencia de destello. |
| RSK-166 | Las páginas de error, al salir del layout, pierdan la barra superior y el menú. | Baja | Aceptado por CA4 (deben ser públicas sin sesión); pruebas de rutas actualizadas y documentado en README. |
| RSK-167 | El uso de `sessionStorage` para el retorno pueda interpretarse como almacenamiento de sesión. | Media | Solo guarda una ruta interna validada (máx. 512), nunca tokens ni usuario; ADR-026, README y e2e comprueban que no hay datos de sesión en almacenamiento web. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | `SessionService`, `return-url`, `authGuard`, integración 401 en `errorInterceptor`, eliminación de `SessionExpiryService` y pruebas unitarias | Frontend | 1 |
| 2 | `auth.json` es/en, claves nuevas de layout, loader y `translation-catalog.spec.ts` | Frontend | 1 |
| 3 | `LoginComponent`, reestructuración de `app.routes.ts` y estado de carga en `App`, con pruebas unitarias | Frontend | 2 |
| 4 | Menú de usuario y cierre de sesión en `MainLayoutComponent` y home con módulos accesibles, con pruebas unitarias | Frontend | 2 |
| 5 | Pruebas Playwright `e2e/auth.spec.ts` (escritorio y móvil) y actualización de `e2e/smoke.spec.ts` | Frontend | 3 |
| 6 | Actualización de `frontend/README.md` | Frontend | 3 |
| 7 | Verificación operativa sin cambios de despliegue (etapa `devops`) | — | — |

Etapas: dev ✔ · devops: Sí (Feature siempre; no hay ficheros de despliegue, variables ni imágenes nuevas. Medirá: que `docker-compose.yml`/`backend/Dockerfile`/`.env.example` no cambian, que no aparecen secretos ni variables de entorno nuevas en el diff, que `npm run build:prod` del frontend compila y el tamaño del bundle resultante —informativo—, y que no se requiere servicio nuevo; deja sección Operación con la evidencia) · verify ✔ · review ✔.

Orden estándar sin desviaciones: G1 → dev (tandas 1→3) → devops → verify → review → G2. `subagent` está disponible en el entorno, así que la orquestación será automática.

## Trazabilidad

| Criterio | Cubierto en |
|---|---|
| CA1 | Tareas 1-6; `npm run verify` en `frontend/` |
| CA2 | Tarea 3 (`LoginComponent`, enlace completo a `/oauth2/authorization/google`, responsive) |
| CA3 | Tareas 1 y 3 (`ensureLoaded`, señal de usuario, estado de carga, guarda) |
| CA4 | Tareas 1, 3 y 4 (`authGuard`, retorno interno saneado, rutas públicas) |
| CA5 | Tareas 2 y 3 (códigos en `auth.json` y mapeo con genérico) |
| CA6 | Tareas 1 y 4 (`logout` con CSRF, menú, limpieza y `/login`) |
| CA7 | Tareas 1, 3 y 4 (`handleUnauthorized`, aviso en login, 401 en e2e) |
| CA8 | Tarea 4 (nombre y menú en `MainLayoutComponent`, sin desborde) |
| CA9 | Tarea 4 (`HomeComponent` con saludo y módulos accesibles) |
| CA10 | Tareas 1, 4 y 5 (sin tokens/sesión en almacenamiento web; e2e) |
| CA11 | Tareas 1, 3 y 4 (unitarias de `SessionService`, guarda, 401, login, layout, home) |
| CA12 | Tarea 5 (`e2e/auth.spec.ts` en ambos proyectos) |
| CA13 | Tareas 2, 4 y 6 (cobertura ≥ 80 %, todo por i18n, sin secretos) |
