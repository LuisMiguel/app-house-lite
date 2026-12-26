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
peticiones a la API fallan (el test de humo de Playwright simula `GET /api/v1/me/modules`).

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
| `npm run e2e` | Playwright (humo desktop/móvil + axe). |

## Arquitectura

- `src/app/core/`: servicios e infraestructura transversal (`api/generated`, `csrf`,
  `errors`, `i18n`, `layout`, `menu`, `version`, `auth-session`).
- `src/app/shared/`: componentes reutilizables (`ui/` y `forms/`) sin lógica de negocio.
- `src/app/features/`: páginas y envoltorios por funcionalidad; rutas con `loadComponent`
  (`features/home`, `features/placeholders`, `features/errors`).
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

Transloco usa `es` por defecto y `en` preparado, con ficheros por feature en
`public/i18n/{es,en}/{errors,menu,layout,shared}.json`. El `FeatureTranslocoLoader` combina
los cuatro ficheros del idioma activo en un único namespace (`errors.<CODE>`, `menu.*`,
`layout.*`, `shared.*`). `LanguageService` valida el idioma guardado, aplica `lang` al
documento, cambia el idioma sin recargar y persiste únicamente la preferencia en
`localStorage` (`app-house-lite.language`). `LocalizedDatePipe` y `LocalizedNumberPipe` usan
`Intl.DateTimeFormat`/`Intl.NumberFormat` con el locale del idioma activo.

Para añadir un idioma:

1. Crea `public/i18n/<codigo>/` con `errors.json`, `menu.json`, `layout.json` y
   `shared.json` con la misma estructura de claves que `es`/`en` y todos los códigos de
   `docs/api/error-codes.md` en `errors.<CODE>`.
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
  `ErrorResponse` por `code` (nunca usa `body.message`): `401` avisa a `SessionExpiryService`;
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

`verify` no incluye Playwright. Para el test de humo y accesibilidad:

```bash
cd frontend
npx playwright install chromium   # una vez por máquina; ver nota de ruta de navegadores
npm run e2e
```

Si el directorio por defecto de navegadores de Playwright no es escribible, indica una ruta
escribible con `PLAYWRIGHT_BROWSERS_PATH` al instalar y al ejecutar las pruebas.

`playwright.config.ts` define dos proyectos: `desktop-chromium` (1280×800) y
`mobile-chromium` (360×800, móvil y táctil), con `webServer` que arranca `npm start` en
`http://localhost:4200` (reutiliza uno existente fuera de CI). `e2e/smoke.spec.ts` intercepta
`GET /api/v1/me/modules` con `page.route` simulando los seis módulos activos con rol,
comprueba el arranque, el menú permanente en escritorio, el panel deslizante en móvil (cierre
al elegir una entrada), la ausencia de scroll horizontal a 360 px y que axe no reporta
violaciones graves ni críticas. Los artefactos de test/cobertura/Playwright están ignorados
por git.

## Seguridad y secretos

- Sin secretos, credenciales ni tokens en el repositorio, en `environment*.ts` ni en
  `proxy.conf.json`. La configuración sensible vive en variables de entorno del backend.
- No se guardan sesión, tokens ni datos de usuario en `localStorage`/`sessionStorage`; solo se
  persiste la preferencia de idioma.
- La sesión usa las cookies del backend en el mismo origen; no hay CORS ni proxy abierto a
  terceros más allá de `localhost:8080` en desarrollo.
- El registro de errores evita datos sensibles y las plantillas no usan `body.message`.
