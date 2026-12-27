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
`GET /api/v1/me/modules`, las APIs de módulos y grupos y el flujo de Google).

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
- **Acceso por módulo**: `AccessService` carga `GET /api/v1/me/modules` con `ensureLoaded()`
  (single-flight y cacheada; un error deja la carga reintentable), `reload()` (fuerza una
  nueva petición conservando los roles previos si falla) y `reset()` (limpia estado y marca
  para no arrastrar roles entre sesiones; `MainLayoutComponent` lo registra en `DestroyRef`).
  Expone `role`, `canRead`, `canWrite` y las señales de carga/error. `moduleAccessGuard(code)`
  espera a `ensureLoaded()`, permite si `canRead(code)` y redirige a `/forbidden` con
  `state.code = 'FORBIDDEN'` si no; ante error de carga devuelve `false` y el interceptor
  central gestiona la respuesta. Los módulos de `MENU_CONFIG` usan la ruta
  `/mantenimiento/modulos` para `modules` y `/mantenimiento/grupos` para `groups`; el menú se
  actualiza sin recargar cuando cambian los roles (`reload`).

## Pantalla de módulos

- **Rutas y guarda**: dentro del layout protegido, la ruta padre sin componente
  `mantenimiento` declara las hijas lazy `modulos` (`ModulesListPageComponent`) y
  `modulos/:code` (`ModuleDetailPageComponent`), ambas con
  `canActivate: [moduleAccessGuard('modules')]`. Se retiró el placeholder `/modules`; el menú
  apunta a `/mantenimiento/modulos`.
- **Listado (`/mantenimiento/modulos`)**: `ModulesListPageComponent` carga
  `GET /api/v1/modules` en `ModulesApiService` (que encapsula `ModulesService` generado, sin
  `HttpClient` en componentes) y muestra los estados compartidos de `DataTableComponent`
  (carga, vacío `modules.list.empty` y error `modules.errors.load` con reintento). Columnas
  código, nombre, descripción y estado traducido (`modules.status.*`) reactivo al idioma
  activo; `DataTableComponent` muestra tarjetas por debajo de `md`. La acción por fila/tarjeta
  (`modules.list.open`, entradas opcionales `actionLabelKey` y salida `rowAction`) navega al
  detalle; no hay botones de crear ni borrar.
- **Detalle (`/mantenimiento/modulos/:code`)**: carga `GET /api/v1/modules/{code}` con
  carga/error y reintento; un `404` lo lleva el interceptor a `/not-found`. Cabecera con
  enlace «Volver al listado». `READER` (`!canWrite('modules')`) ve el detalle en solo lectura
  con aviso `modules.detail.readOnly`. `ADMIN` ve un formulario Reactive Forms con el código
  bloqueado y de solo lectura (fuera del cuerpo de la petición), `name` obligatorio no blanco
  (máx. 120), `description` opcional (máx. 500) y `active` (`mat-slide-toggle`).
  `FieldErrorComponent` muestra las validaciones de cliente (`required`→`errors.REQUIRED`,
  `maxlength`/`minlength`→`errors.SIZE`, `pattern`→`errors.PATTERN`) con prioridad del error
  de servidor; un `400 VALIDATION_ERROR` con `fieldErrors` se aplica al formulario mediante
  `FIELD_ERRORS_CONTROL` y se limpian los errores de servidor previos antes de guardar.
- **Módulos de sistema**: `SYSTEM_MODULE_CODES` (`users`, `groups`, `modules`,
  `access-logs`) es el espejo en frontend de `DeclaredModule` del backend (la API no expone
  marca `system`; el backend sigue siendo la autoridad). En esos módulos, nombre y descripción
  son editables pero el interruptor `active` aparece deshabilitado con la explicación
  `modules.form.systemProtected` asociada por `aria-describedby`; un
  `409 SYSTEM_MODULE_PROTECTED` se traduce con `errors.SYSTEM_MODULE_PROTECTED` mediante el
  `NotificationService` central.
- **Versión, confirmación y conflicto**: `EditVersionService` usa la clave `module:<code>`
  (se registra al cargar/recargar y se actualiza con la respuesta). Al guardar se envía
  `PUT /api/v1/modules/{code}` con `name` y `description` recortados, `active` y `version`;
  `ModulesApiService` resuelve el token CSRF de la cookie `XSRF-TOKEN` (o lo refresca con
  `GET /api/v1/ping`) y añade `X-XSRF-TOKEN`, propagando `HttpContext`. Desactivar un módulo
  de negocio activo pide confirmación (`ConfirmDialogService`, tono `warn`, título
  `modules.confirm.deactivateTitle` y mensaje `modules.confirm.deactivateMessage`); cancelar
  revierte el interruptor a activo y no envía petición. Ante `409 OPTIMISTIC_LOCK_CONFLICT`
  el interceptor ofrece recargar y el callback con `OPTIMISTIC_LOCK_RELOAD` vuelve a pedir el
  detalle para actualizar versión y línea base sin tocar los valores ni el estado sucio del
  formulario; el siguiente guardado usa la versión nueva. En éxito se actualiza el detalle y
  se llama a `AccessService.reload()` para actualizar el menú sin recargar la página (un
  módulo desactivado desaparece); al volver al listado se repite `GET /api/v1/modules`.
- **i18n**: la feature añade el sexto fichero `public/i18n/{es,en}/modules.json` y
  `shared.table.actions`; ningún texto visible ni `aria-label` queda fuera de i18n.
  `e2e/modules.spec.ts` comprueba la pantalla en escritorio y móvil, `READER` y `ADMIN`.

## Pantalla de grupos

- **Rutas y menú**: dentro de `mantenimiento` se declara la hija lazy `grupos`
  (`GroupsPageComponent`, `pathMatch: 'full'`, `canActivate: [moduleAccessGuard('groups')]`)
  en `/mantenimiento/grupos`. Se retiró el placeholder `/groups`; `MENU_CONFIG.groups` apunta
  a `/mantenimiento/grupos`, el menú filtra por `canRead('groups')` y la guarda redirige a
  `/forbidden` sin acceso. El backend sigue siendo la validación definitiva.
- **Arquitectura (`features/groups`)**: `groups-api.service.ts` encapsula el `GroupsService`
  generado (sin `HttpClient` en componentes), resuelve el token CSRF de `XSRF-TOKEN` (o lo
  refresca con `GET /api/v1/ping`), envía `X-XSRF-TOKEN` en `POST`/`PUT`/`DELETE` y propaga
  el `HttpContext`. `group-tree.ts` concentra utilidades puras tipadas de normalización,
  búsqueda, descendientes, raíz visible, ancestros y reconciliación de estado.
  `GroupsPageComponent` es el contenedor inteligente con signals y `OnPush` (árbol,
  selección, nodos expandidos y vista móvil) y registra la versión de cada nodo en
  `EditVersionService` con la clave `group:<id>`. `GroupTreeComponent` es presentacional y
  reutilizado por el diálogo de mover; `GroupDetailComponent` y `GroupUsersComponent`
  completan el detalle y el listado paginado.
- **Árbol y detalle**: `mat-tree` de Material 21 con `mat-nested-tree-node` y
  `childrenAccessor` (la versión usa solo `childrenAccessor`, sin `levelAccessor`), expansión
  controlada con `isExpanded`/`expandedChange`, `matTreeNodeToggle` con `aria-label`
  traducido, selección por clic y activación por teclado (`Enter`/espacio) con
  `aria-selected`, `typeaheadLabel`, `disabledIds` para destinos y sin arrastrar y soltar.
  Se carga el árbol visible completo con `GET /api/v1/groups/tree` (no hay endpoint de hijos
  por nodo; limitación documentada) y el detalle se deriva del nodo del árbol
  (`GroupTreeNodeResponse`), usando `GroupResponse` solo para `id`/`version` por la colisión
  de nombres de OpenAPI. El detalle muestra nombre, descripción, fecha localizada y padre
  (nombre si está en el árbol, `groups.detail.noParent` si no tiene y
  `groups.detail.parentOutOfScope` si está fuera del subárbol visible).
- **Roles y raíz**: solo `AccessService.canWrite('groups')` (`ADMIN`) ve las acciones «Nuevo
  subgrupo», «Editar», «Mover» y «Eliminar»; `READER` consulta árbol, detalle y usuarios sin
  botones de escritura. La raíz visible (nivel 0 del árbol) mantiene «Nuevo subgrupo» y
  «Editar» y oculta «Mover» y «Eliminar».
- **Usuarios paginados**: `GroupUsersComponent` solicita
  `GET /api/v1/groups/{id}/users?page=&size=` al cambiar de grupo (vuelve a página 0), con
  `mat-paginator` de servidor (`totalElements`, `pageIndex`, `pageSize` defecto 20 y opciones
  10/20/50), tabla Material en escritorio y tarjetas por debajo de `md`. Traduce estados
  `PENDING`, `APPROVED`, `REJECTED`, `DISABLED` y desconocidos, y muestra carga, vacío, error
  con reintento; un `404` lo lleva el interceptor central a `/not-found`.
- **Responsive**: en escritorio se muestran dos paneles (árbol lateral y detalle); en móvil
  el árbol ocupa la pantalla y al seleccionar aparece solo el detalle con «Volver al árbol».
  La selección y la expansión viven en `GroupsPageComponent`, por lo que se conservan al
  volver del detalle y al refrescar el árbol; sin scroll horizontal a 360 px.
- **Alta, edición y conflictos**: `GroupFormDialogComponent` reutiliza un formulario Reactive
  Forms para alta (bajo `parentId` seleccionado) y edición, con nombre obligatorio no blanco
  (máx. 120), descripción opcional (máx. 500), `FieldErrorComponent` y errores `400` por
  campo mediante `FIELD_ERRORS_CONTROL`; `GROUP_NAME_DUPLICATED` se traduce con el aviso
  central. La edición envía `version` desde `EditVersionService`; ante `409
  OPTIMISTIC_LOCK_CONFLICT` el interceptor pide recargar, el callback
  `OPTIMISTIC_LOCK_RELOAD` consulta `GET /api/v1/groups/{id}` para actualizar solo la versión
  conservando lo escrito y permite reintentar sin llamar a `location.reload`.
- **Mover y eliminar**: `MoveGroupDialogComponent` muestra el árbol visible de destinos con
  `disabledIds` formado por el propio grupo y sus descendientes, sin preselección y con
  confirmación deshabilitada hasta elegir un destino válido; envía `PUT
  /api/v1/groups/{id}/parent` con `parentId` y `version`. Errores `GROUP_CYCLE`,
  `GROUP_MOVE_OUT_OF_SCOPE` y `GROUP_NAME_DUPLICATED` se traducen por el interceptor; ante
  conflicto recarga árbol y versión, recalcula deshabilitados y permite reintentar sin cerrar
  el diálogo. «Eliminar» pide confirmación con `ConfirmDialogService` (tono `warn`) y envía
  `DELETE /api/v1/groups/{id}`; `GROUP_HAS_CHILDREN`, `GROUP_HAS_USERS` y
  `GROUP_ROOT_PROTECTED` se muestran traducidos. Los diálogos se cierran sin resultado si el
  error provoca navegación global (`401`, `403` distinto de CSRF o `404`).
- **Refresco sin recargar**: tras crear, editar, mover o eliminar se recarga el árbol con
  `GET /api/v1/groups/tree` y se reconcilian selección y nodos expandidos; se expanden los
  ancestros necesarios para mantener visible el nodo afectado. Al eliminar se selecciona el
  padre si sigue existiendo o se limpia la selección; en móvil se vuelve al árbol.
- **i18n y pruebas**: la feature añade el séptimo fichero `public/i18n/{es,en}/groups.json`
  (títulos, acciones, árbol, detalle, usuarios, formularios, diálogos y estados); los códigos
  `GROUP_*` ya estaban en `errors.json` y no se modifican. Las pruebas unitarias cubren API,
  utilidades de árbol, componentes, diálogos y página; `e2e/groups.spec.ts` recorre árbol,
  paginación, alta, edición con conflicto, movimiento con `GROUP_CYCLE`, borrados rechazados,
  raíz, 404, roles, teclado, vista móvil, 360 px y axe en `desktop-chromium` y
  `mobile-chromium` con API simulada.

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
| `npm run e2e` | Playwright (humo, sesión, módulos y grupos en escritorio/móvil y axe). |

## Arquitectura

- `src/app/core/`: servicios e infraestructura transversal (`api/generated`, `csrf`,
  `errors`, `i18n`, `layout`, `menu`, `version`, `auth-session`).
- `src/app/shared/`: componentes reutilizables (`ui/` y `forms/`) sin lógica de negocio.
- `src/app/features/`: páginas y envoltorios por funcionalidad; rutas con `loadComponent`
  (`features/login`, `features/home`, `features/modules`, `features/groups`,
  `features/placeholders`, `features/errors`).
- Componentes standalone con `ChangeDetectionStrategy.OnPush`, estado con signals y
  `computed()`, y `provideZonelessChangeDetection()` (sin `zone.js`).
- `features/modules` agrupa `modules-api.service.ts`, `module-system-codes.ts`,
  `modules-list-page.component.ts` y `module-detail-page.component.ts`.
- `features/groups` agrupa `groups-api.service.ts`, `group-tree.ts`, `groups-page.component.ts`,
  `group-tree.component.ts`, `group-detail.component.ts`, `group-users.component.ts` y los
  diálogos de formulario y movimiento.
- Las rutas `/mailbox` y `/mail-filters` son rutas padre preparadas para colgar pantallas
  hijas de historias posteriores; `/mantenimiento/modulos`, su detalle y
  `/mantenimiento/grupos` ya están implementados.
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

Transloco usa `es` por defecto y `en` preparado, con siete ficheros por feature en
`public/i18n/{es,en}/{errors,menu,layout,shared,auth,modules,groups}.json`. El
`FeatureTranslocoLoader` combina los siete ficheros del idioma activo en un único namespace
(`errors.<CODE>`, `menu.*`, `layout.*`, `shared.*`, `auth.*`, `modules.*`, `groups.*`).
`LanguageService`
valida el idioma guardado,
aplica `lang` al documento, cambia el idioma sin recargar y persiste únicamente la
preferencia en `localStorage` (`app-house-lite.language`). `LocalizedDatePipe` y
`LocalizedNumberPipe` usan `Intl.DateTimeFormat`/`Intl.NumberFormat` con el locale del idioma
activo.

Para añadir un idioma:

1. Crea `public/i18n/<codigo>/` con `errors.json`, `menu.json`, `layout.json`,
   `shared.json`, `auth.json`, `modules.json` y `groups.json` con la misma estructura de
   claves que `es`/`en` y todos los códigos de `docs/api/error-codes.md` en
   `errors.<CODE>`.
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
  `OPTIMISTIC_LOCK_CONFLICT` ofrece recargar en `ConfirmDialogComponent` y, si la petición
  trae `OPTIMISTIC_LOCK_RELOAD`, ejecuta ese callback en lugar de recargar la página; `5xx` y
  errores de red muestran `errors.SERVER_ERROR`/`errors.NETWORK_ERROR`; un código desconocido
  cae en `errors.UNKNOWN_CODE`.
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

Las pruebas unitarias de `features/modules` cubren el servicio API, la lista de códigos de
sistema, el listado (carga, estados, idioma y acción) y el detalle (solo lectura, formulario,
validación de cliente, `400` por campo, módulos de sistema, versión, confirmación de
desactivación, conflicto optimista y `AccessService.reload()`), además de la guarda, los
componentes compartidos, las rutas y el menú. Las de `features/groups` cubren
`GroupsApiService` (CSRF y `HttpContext`), `group-tree`, árbol accesible, detalle, usuarios
paginados de servidor, página (roles, raíz, refresco, borrado, conflicto y vista móvil) y
diálogos de alta/edición/movimiento; `translation-catalog.spec.ts` incluye el séptimo
fichero `groups.json`.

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
horizontal a 360 px en login y menú.
`e2e/modules.spec.ts` simula `GET /api/v1/auth/me`, `GET /api/v1/me/modules`,
`GET /api/v1/modules`, `GET /api/v1/modules/{code}` y `PUT /api/v1/modules/{code}` con
`page.route` y cookie `XSRF-TOKEN`: flujos `READER` (entrada de menú, listado con columnas y
tarjetas en móvil, detalle solo lectura, sin botones crear/borrar) y `ADMIN` (formulario,
código bloqueado, interruptor de sistema deshabilitado con explicación, confirmación de
desactivación con texto de ocultación para todos, `PUT` con `version` y `X-XSRF-TOKEN`,
listado y menú actualizados sin recargar, `400` junto al campo, `409 SYSTEM_MODULE_PROTECTED`
traducido, `409 OPTIMISTIC_LOCK_CONFLICT` con recarga que conserva lo escrito y segundo intento
con versión nueva, `404` a `/not-found`), sin desbordamiento horizontal y con axe sin
violaciones graves ni críticas en los dos proyectos.
`e2e/groups.spec.ts` simula `GET /api/v1/auth/me`, `GET /api/v1/me/modules`,
`GET /api/v1/groups/tree` de tres niveles, `GET /api/v1/groups/{id}/users` paginado,
`GET /api/v1/groups/{id}` y las mutaciones con estado y cookie `XSRF-TOKEN`: navegación desde
el menú, árbol expandible, detalle y usuarios paginados, alta, edición con `version`,
conflicto `OPTIMISTIC_LOCK_CONFLICT` con recarga y reintento, movimiento con propios y
descendientes deshabilitados, `GROUP_CYCLE` rechazado, borrado rechazado (`GROUP_HAS_CHILDREN`
y `GROUP_HAS_USERS`), raíz sin mover/eliminar, `READER` sin escritura, usuario sin acceso
redirigido a `/forbidden`, `404` fuera de alcance a `/not-found`, refresco del árbol sin
recargar conservando selección y expansión, vista móvil árbol→detalle con «Volver al árbol»,
teclado, sin desbordamiento horizontal a 360 px y axe sin violaciones graves ni críticas en
`desktop-chromium` y `mobile-chromium`.
El contenedor actual dispone de los navegadores Playwright en `/opt/pw-browsers` (Chromium
revisión 1260), compatibles con la versión fijada `@playwright/test` 1.66.1: `npm run e2e`
ejecuta la suite versionada contra ellos sin instalar navegadores ni cambiar
`PLAYWRIGHT_BROWSERS_PATH`. En otra máquina, `npx playwright install chromium` instala el
navegador de la versión fijada.
Los artefactos de test/cobertura/Playwright están ignorados por git.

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
