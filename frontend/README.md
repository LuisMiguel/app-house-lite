# app-house-lite-frontend

Frontend Angular de App House Lite: base standalone y zoneless con Angular 21, Angular
Material 3, Tailwind 4 sin `preflight`, Transloco, cliente OpenAPI generado, interceptores
centralizados de CSRF/errores y pruebas Vitest/Playwright.

## Arranque

Prerrequisitos:

- Node.js compatible con Angular 21: `^20.19.0 || ^22.12.0 || >=24.0.0`.
- npm `10.9.9` (fijado en `package.json` con `packageManager`).
- Backend con PostgreSQL y las variables de entorno indicadas en `backend/README.md` si se
  quiere consumir la API real. El perfil `local` publica el OpenAPI y escucha en
  `http://localhost:8080`.

Instala las dependencias con el lockfile y arranca el servidor de desarrollo:

```bash
cd frontend
npm ci
npm start
```

La aplicación queda en `http://localhost:4200`. `npm start` ejecuta
`ng serve --host 0.0.0.0 --proxy-config proxy.conf.json`. Los datos del menú y las llamadas
de la aplicación salen contra el mismo origen; sin backend el arranque funciona, pero las
peticiones a la API fallan (las pruebas de Playwright simulan `GET /api/v1/auth/me`,
`GET /api/v1/me/modules` y el flujo de Google).

Para el backend local en otra terminal:

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

## Proxy same-origin y configuración

`proxy.conf.json` reenvía en desarrollo `/api`, `/oauth2`, `/login/oauth2` y `/v3/api-docs`
a `http://localhost:8080` sin cambiar el origen ni añadir CORS. La sesión es la cookie
`HttpOnly` del backend y la protección CSRF usa la cookie legible `XSRF-TOKEN` y la cabecera
`X-XSRF-TOKEN`. El cliente generado usa `ApiConfiguration.rootUrl = ''` para construir URLs
relativas al mismo origen.

`src/environments/environment.ts` y `environment.production.ts` solo contienen el indicador
`production`; no guardan URLs de API, credenciales ni secretos.

## Sesión y acceso

- **Estado y arranque**: `SessionService` (`core/auth-session/session.service.ts`) mantiene
  en signals `status` (`initializing` | `authenticated` | `anonymous`), `user` (`email`,
  `firstName`, `lastName`, `group`), `expiredNotice` y `displayName` (nombre completo o
  `email`). `App` lanza `ensureLoaded()` al arrancar, single-flight con `GET /api/v1/auth/me`:
  `200` fija usuario y estado autenticado; `401` deja `anonymous` sin aviso; cualquier otro
  error deja `anonymous` y lo avisa el interceptor central. Mientras `initializing` se muestra
  el estado de carga.
- **Guarda y retorno interno**: `authGuard` protege la ruta del layout (todas las páginas
  internas) y espera a `ensureLoaded()`. Sin sesión guarda la ruta pedida y redirige a
  `/login`; con sesión, si el destino es `/` o `/login` y hay retorno pendiente, navega a él
  y lo consume. El retorno se guarda en `sessionStorage` bajo
  `app-house-lite.return-url` como ruta relativa interna (máx. 512), rechazando URLs
  absolutas, `//`, barras invertidas, caracteres de control y las páginas públicas
  (`/login`, `/forbidden`, `/not-found`). Solo se guarda esa ruta, nunca tokens ni datos de
  usuario. `/login`, `/forbidden` y `/not-found` son públicas y se muestran sin layout.
- **`/login`**: componente lazy con el enlace `<a href="/oauth2/authorization/google">` que
  inicia sesión con Google mediante navegación completa. El parámetro `?error=<CÓDIGO>` se
  pinta como alerta traducida con `auth.login.errors.<CÓDIGO>` para `PENDING`, `REJECTED`,
  `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED` y `ERROR`; un código desconocido usa
  `GENERIC` y sin parámetro no hay alerta. El parámetro solo muestra texto: no concede sesión
  ni navega. Si hay sesión autenticada, redirige al retorno pendiente o a `/`.
- **Menú y cierre de sesión**: la barra superior muestra el botón de usuario (`displayName`
  truncado) con un menú que contiene el selector de idioma y «Cerrar sesión». `logout()` lee
  la cookie `XSRF-TOKEN` (si falta, refresca con `GET /api/v1/ping`), llama a
  `POST /api/v1/auth/logout` con la cabecera `X-XSRF-TOKEN`, limpia la sesión en memoria y el
  retorno pendiente y navega a `/login` tanto en éxito como en error.
- **Sesión caducada**: ante un `401` posterior (por ejemplo `GET /api/v1/me/modules`),
  `errorInterceptor` invoca `SessionService.handleUnauthorized()`, que si había sesión la
  limpia, marca `expiredNotice` y navega a `/login`, donde se muestra el aviso
  `auth.login.sessionExpired`. El `401` inicial de `/api/v1/auth/me` no muestra aviso.
- **Home**: saludo `auth.user.greeting` con el nombre del usuario y lista «Tus módulos» con
  enlaces solo a los módulos accesibles (`canRead`), o mensaje `layout.home.noModules`.

## Scripts

| Comando | Uso |
|---|---|
| `npm start` | Servidor de desarrollo en `0.0.0.0:4200` con proxy al backend local. |
| `npm run build` | Build de desarrollo. |
| `npm run build:prod` | Build de producción con presupuestos. |
| `npm run lint` | ESLint (TypeScript y plantillas Angular, standalone/OnPush, sin `any`). |
| `npm test` | Vitest en modo desarrollo. |
| `npm run test:ci` | Vitest en una pasada con cobertura y umbrales. |
| `npm run verify` | `lint` + `test:ci` + `build:prod`. |
| `npm run api:generate` | Regenera el cliente tipado desde `/v3/api-docs`. |
| `npm run e2e` | Playwright (humo, flujos de sesión en escritorio/móvil y axe). |

## Arquitectura

- `src/app/core/`: servicios e infraestructura transversal (`api/generated`, `csrf`,
  `errors`, `i18n`, `layout`, `menu`, `version`, `auth-session`).
- `src/app/shared/`: componentes reutilizables (`ui/` y `forms/`) sin lógica de negocio.
- `src/app/features/`: páginas y envoltorios por funcionalidad; rutas con `loadComponent`
  (`features/login`, `features/home`, `features/placeholders`, `features/errors`).
- Componentes standalone con `ChangeDetectionStrategy.OnPush`, estado con signals y
  `computed()`, y `provideZonelessChangeDetection()` (sin `zone.js`).
- Las rutas `/mailbox` y `/mail-filters` son rutas padre preparadas para colgar pantallas
  hijas de historias posteriores.
- Los estilos combinan un tema único Material 3 en `src/styles.scss` con Tailwind 4 vía
  `@tailwindcss/postcss`, importando solo `theme.css` y `utilities.css` (sin `preflight`) y
  con `@source` limitado a `src`. El layout usa `min-w-0` y contenedores fluidos para no
  desbordar a 360 px.

## Cliente OpenAPI

El cliente tipado se genera con `ng-openapi-gen` a partir del contrato OpenAPI 3.1 real del
backend (`/v3/api-docs`, disponible con el perfil `local`) y se versiona en
`src/app/core/api/generated/`. No se edita a mano.

1. Arranca el backend con el perfil `local` en `http://localhost:8080` (ver arriba y
   `backend/README.md`).

2. Con el backend escuchando, regenera el cliente:

   ```bash
   cd frontend
   npm run api:generate
   ```

`ng-openapi-gen.json` fija la entrada y la salida. `ng-openapi-gen-templates/` corrige tres
limitaciones de la versión 0.50.0 con TypeScript estricto: escribe la ruta de cada operación
en las funciones generadas, evita el identificador reservado `delete` como nombre de función
y exporta los modelos con `export type` (compatible con `isolatedModules`). El código generado
queda excluido de ESLint y de la cobertura, y las llamadas se encapsulan en servicios de
`core/` o `features/` (las componentes no usan `HttpClient` directamente).

## i18n y localización

Transloco usa `es` por defecto y `en` preparado, con cinco ficheros por feature en
`public/i18n/{es,en}/{errors,menu,layout,shared,auth}.json`. El `FeatureTranslocoLoader`
combina los cinco ficheros del idioma activo en un único namespace (`errors.<CODE>`,
`menu.*`, `layout.*`, `shared.*`, `auth.*`). `LanguageService` valida el idioma guardado,
aplica `lang` al documento, cambia el idioma sin recargar y persiste únicamente la
preferencia en `localStorage` (`app-house-lite.language`). `LocalizedDatePipe` y
`LocalizedNumberPipe` usan `Intl.DateTimeFormat`/`Intl.NumberFormat` con el locale del idioma
activo.

Para añadir un idioma:

1. Crea `public/i18n/<codigo>/` con `errors.json`, `menu.json`, `layout.json`,
   `shared.json` y `auth.json` con la misma estructura de claves que `es`/`en` y todos los
   códigos de `docs/api/error-codes.md` en `errors.<CODE>`.
2. Añade el código a `AVAILABLE_LANGUAGES` y su locale `Intl` a `LOCALES` en
   `src/app/core/i18n/language.service.ts`.
3. Añade `layout.languages.<codigo>` en los ficheros `layout.json` de los idiomas existentes.
4. Incorpora el idioma a la lista de `src/app/core/i18n/translation-catalog.spec.ts` si
   quieres que la prueba de paridad de claves/códigos lo cubra también.

## CSRF y errores centralizados

- **CSRF**: `csrfInterceptor` lee la cookie `XSRF-TOKEN` con `DOCUMENT` y añade
  `X-XSRF-TOKEN` en peticiones mutantes (`POST`, `PUT`, `PATCH`, `DELETE`) a `/api/v1/**` del
  mismo origen si no venía ya. Ante un `403` con `code = CSRF_TOKEN_INVALID`,
  `CsrfTokenService.refresh()` hace una única `GET /api/v1/ping` (single-flight, con contexto
  que excluye el propio interceptor y el de errores), avisa con `errors.CSRF_TOKEN_INVALID` y
  no reintenta automáticamente la mutación para evitar efectos duplicados.
- **Errores**: `errorInterceptor` se registra antes que `csrfInterceptor` y traduce el
  `ErrorResponse` por `code` (nunca usa `body.message`): `401` llama a
  `SessionService.handleUnauthorized()` (limpia la sesión en memoria, muestra el aviso de
  caducidad en `/login` y navega; el `401` inicial de `/api/v1/auth/me` no muestra aviso);
  `403`/`404` navegan a `/forbidden`/`/not-found`; `400 VALIDATION_ERROR` aplica
  `fieldErrors[]` a los controles del formulario mediante `ServerFieldErrorsService` y
  `FieldErrorComponent`; `409` y demás `code` muestran el mensaje `errors.<CODE>`;
  `OPTIMISTIC_LOCK_CONFLICT` ofrece recargar en `ConfirmDialogComponent`; `5xx` y errores de
  red muestran `errors.SERVER_ERROR`/`errors.NETWORK_ERROR`; un código desconocido cae en
  `errors.UNKNOWN_CODE`.
- **`GlobalErrorHandler`**: registra solo contexto seguro (sin tokens, cookies, cuerpos ni
  datos personales) y muestra un aviso genérico traducido.
- Los textos visibles salen de las traducciones; la prueba
  `translation-catalog.spec.ts` verifica que todos los códigos de `docs/api/error-codes.md`
  existen en `es` y `en`.

## Pruebas y cobertura

Las unitarias usan el builder `@angular/build:unit-test` con Vitest 4.1.11 y `jsdom`;
`angular.json` fija los umbrales de cobertura V8 en 80 % para statements, branches,
functions y lines sobre `src/app/**`, excluyendo `core/api/generated/**`, configuración y
specs. `vitest.config.ts` limita `maxWorkers` a 2 para evitar agotar memoria en contenedores;
puede ajustarse según la máquina.

```bash
cd frontend
npm run lint
npm run test:ci        # una pasada con cobertura y umbrales
npm run verify         # lint + test:ci + build:prod
```

`verify` no incluye Playwright. Para las pruebas end-to-end:

```bash
cd frontend
npx playwright install chromium   # una vez por máquina; ver nota de ruta de navegadores
npm run e2e
```

Si el directorio por defecto de navegadores de Playwright no es escribible, indica una ruta
escribible con `PLAYWRIGHT_BROWSERS_PATH` al instalar y al ejecutar las pruebas.

`playwright.config.ts` define dos proyectos: `desktop-chromium` (1280×800) y
`mobile-chromium` (360×800, móvil y táctil), con `webServer` que arranca `npm start` en
`http://localhost:4200` (reutiliza uno existente fuera de CI). `e2e/fixtures.ts` comparte el
usuario y los módulos simulados y las comprobaciones de almacenamiento web y desbordamiento.
`e2e/smoke.spec.ts` intercepta `GET /api/v1/auth/me` y `GET /api/v1/me/modules` con
`page.route` simulando sesión y los seis módulos activos con rol; comprueba el arranque, el
menú permanente en escritorio, el panel deslizante en móvil (cierre al elegir una entrada), la
ausencia de scroll horizontal a 360 px y que axe no reporta violaciones graves ni críticas.
`e2e/auth.spec.ts` simula Google y el backend en ambos proyectos: aprobado (`302` a `/` con
`/api/v1/auth/me` `200` y saludo con el nombre), denegaciones (`PENDING`, `REJECTED`,
`DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED`) con `302` a `/login?error=<CÓDIGO>`,
mensaje traducido y botón «Entrar con Google» sin acceso, sesión caducada (`/auth/me` `200` y
un `401` posterior en `/api/v1/me/modules` que lleva a `/login` con aviso), cierre de sesión
(cookie `XSRF-TOKEN`, `POST /api/v1/auth/logout` con cabecera `X-XSRF-TOKEN` y `204` → `/login`
sin sesión), ausencia de datos de sesión en `localStorage`/`sessionStorage` y de desbordamiento
horizontal a 360 px en login y menú. Los artefactos de test/cobertura/Playwright están
ignorados por git.

## Seguridad y secretos

- Sin secretos, credenciales ni tokens en el repositorio, en `environment*.ts` ni en
  `proxy.conf.json`. La configuración sensible vive en variables de entorno del backend.
- No se guardan sesión, tokens ni datos de usuario en `localStorage`/`sessionStorage`; solo se
  persisten la preferencia de idioma (`app-house-lite.language` en `localStorage`) y la ruta
  interna pendiente de retorno (`app-house-lite.return-url` en `sessionStorage`, validada y de
  un solo uso). La sesión vive en memoria (signals) y en la cookie `HttpOnly` del backend; la
  única cookie legible es `XSRF-TOKEN` para la cabecera `X-XSRF-TOKEN`.
- La sesión usa las cookies del backend en el mismo origen; no hay CORS ni proxy abierto a
  terceros más allá de `localhost:8080` en desarrollo.
- El registro de errores evita datos sensibles y las plantillas no usan `body.message`.
