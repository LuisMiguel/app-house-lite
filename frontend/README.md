# app-house-lite-frontend

Frontend Angular de App House Lite: base standalone y zoneless con Angular 21, Angular
Material 3, Tailwind 4 sin `preflight`, Transloco, cliente OpenAPI generado, interceptores
centralizados de CSRF/errores y pruebas Vitest/Playwright.

## Arranque

Prerrequisitos:

- Node.js `22.24.0` y npm `10.9.9`, fijados en `.nvmrc`, `package.json#engines` y
  `packageManager`, alineados con `frontend/Dockerfile` (`node:22.24.0-alpine`). Con nvm basta
  `nvm use` en `frontend/`; en otros entornos instala esas versiones. No se activa
  `engine-strict`, de modo que no bloquea entornos autorizados.
- `package-lock.json` versionado (lockfileVersion 3). La instalación reproducible es `npm ci`
  (no `npm install` ni instalaciones sin lockfile); no se edita el lockfile a mano.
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
  `/mantenimiento/modulos` para `modules`, `/mantenimiento/grupos` para `groups`,
  `/mantenimiento/usuarios` para `users` y `/mantenimiento/registros` para `access-logs`; el menú
  se actualiza sin recargar cuando cambian los roles (`reload`).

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

## Pantalla de usuarios

- **Rutas y menú**: dentro de `mantenimiento` se declaran las hijas lazy `usuarios`
  (`UsersPageComponent`, `pathMatch: 'full'`) y `usuarios/:id` (`UserDetailPageComponent`),
  ambas con `canActivate: [moduleAccessGuard('users')]`, en `/mantenimiento/usuarios` y
  `/mantenimiento/usuarios/:id`. Se retiró el placeholder `/users`; `MENU_CONFIG.users` apunta
  a `/mantenimiento/usuarios` y el menú filtra por `canRead('users')`. Sin rol la guarda
  redirige a `/forbidden`; con `READER` se accede en modo consulta. El backend sigue siendo la
  validación definitiva.
- **Arquitectura (`features/users`)**: `users-api.service.ts` encapsula `UsersService` y
  `GroupsService` generados (las componentes no usan `HttpClient`), resuelve el token CSRF con
  `CsrfTokenService` (cookie o un único refresco `GET /api/v1/ping`), envía `X-XSRF-TOKEN` en
  mutaciones y propaga el `HttpContext`. `user-access.ts` concentra funciones puras tipadas de
  rangos (`NO_ACCESS < READER < ADMIN`), opciones de rol según el rol propio, acciones
  permitidas por estado y normalización de estados/roles. `user-group-select.component.ts` es
  el selector presentacional de grupos (árbol visible, indentación por profundidad y opción
  vacía opcional) y `user-group-select` se reutiliza en filtros, cambio de grupo y diálogo de
  aprobación. `UsersPageComponent` (OnPush y signals) pinta tabla Material en escritorio y
  tarjetas en móvil, filtros por estado y grupo con el árbol de `GET /api/v1/groups/tree`,
  paginador de servidor (`page=0`, `size=20`, opciones 10/20/50) que vuelve a página 0 al
  filtrar, estados de carga/vacío/error con reintento, grupo y último acceso (`LocalizedDatePipe`
  o «Nunca» si es nulo) y enlace «Ver detalle».
- **Detalle y edición**: `UserDetailPageComponent` carga en paralelo el detalle de
  `GET /api/v1/users/{id}` y el árbol visible, guarda la versión en `EditVersionService` con
  la clave `user:<id>` y muestra email, estado, grupo, fechas, acciones del estado actual y la
  matriz módulo × rol de solo lectura para `READER`. En edición, el formulario Reactive Forms de
  nombre/apellidos valida no blancos y longitudes (120/200), envía `PATCH` con `version` y
  muestra el `400 VALIDATION_ERROR` junto al campo con `FIELD_ERRORS_CONTROL`; el cambio de
  grupo (solo en `APPROVED`/`DISABLED`) usa el selector con el subárbol visible y `PUT` con
  `version`. Ante `409 OPTIMISTIC_LOCK_CONFLICT`, la confirmación existente invoca
  `OPTIMISTIC_LOCK_RELOAD` para recargar detalle, versión y formularios sin recargar la página
  y poder reintentar. Un `404` fuera de alcance lo lleva el interceptor a `/not-found`.
- **Matriz de roles**: se construye con `detail.modules`; las opciones superiores al rol propio
  de `me/modules` se deshabilitan y un módulo ausente se trata como `NO_ACCESS` (solo se
  habilita `NO_ACCESS`). En el módulo `users` y sobre el propio usuario se deshabilitan las
  opciones distintas de `ADMIN`. Cada cambio envía `PUT .../modules/{code}/role` con `{ role }`,
  actualiza detalle y versión, y los errores `ROLE_EXCEEDS_OWN`, `SELF_ROLE_REDUCTION_FORBIDDEN`
  y `LAST_ADMIN_PROTECTED` se muestran traducidos por el interceptor central aunque se
  deshabiliten localmente.
- **Aprobar, rechazar, reabrir, deshabilitar y rehabilitar**: «Aprobar» (`PENDING`, `ADMIN`)
  abre `ApproveUserDialogComponent`, exige grupo (sin grupo el botón está deshabilitado y un
  `400` se muestra en el campo) y permite asignar roles opcionales; el payload omite los módulos
  en `NO_ACCESS`. Rechazar (`PENDING`), Reabrir (`REJECTED`, el aviso explica que vuelve a
  pendiente sin grupo ni roles), Deshabilitar (`APPROVED` y nunca sobre uno mismo) y Rehabilitar
  (`DISABLED`) piden confirmación con `ConfirmDialogService` (tono `warn`). Cada mutación exitosa
  actualiza el detalle con la respuesta, la versión en `EditVersionService` y refresca el
  contador; si el usuario objetivo es el actor (email normalizado frente a `SessionService`), se
  ejecuta `AccessService.reload()` y se refresca el menú/contador sin recargar la página.
- **Indicador de pendientes**: `core/users-pending/pending-users.service.ts` (root, signals)
  consulta `GET /api/v1/users/pending-count` solo con sesión autenticada y `canRead('users')`,
  mantiene *single-flight*, conserva el último valor ante error y la petición omite el aviso de
  errores central para no interrumpir la navegación. Se refresca al arrancar el layout, en cada
  `NavigationEnd`, con un temporizador de 60 s que no consulta con la pestaña oculta y al volver
  a ser visible, y tras cada mutación. `MainLayoutComponent` lo arranca tras
  `AccessService.ensureLoaded()` y lo detiene al destruirse. `MenuComponent` muestra el número
  junto a `users` solo si es mayor que 0, con etiqueta accesible `menu.pendingUsers` y número
  con `aria-hidden`.
- **i18n y pruebas**: la feature añade `public/i18n/{es,en}/users.json` (títulos, filtros,
  estados, roles, tabla/tarjetas, detalle, acciones, confirmaciones, diálogo de aprobación,
  matriz y avisos) y la clave `menu.pendingUsers` en `menu.json`; `FeatureTranslocoLoader` y
  `translation-catalog.spec.ts` incluyen `users.json`. Las unitarias cubren API (CSRF y
  contexto), reglas de acceso, selector de grupos, servicio de pendientes, listado, detalle,
  diálogo de aprobación, menú y layout. `e2e/users.spec.ts` simula la API de usuarios, grupos y
  sesión y recorre guarda/menú, badge y su actualización, listado paginado con filtros, último
  acceso, tarjetas, detalle, edición con `version`, cambio de grupo, matriz y tope de roles,
  aprobación con/sin grupo, rechazo/reapertura/deshabilitación/rehabilitación, transiciones
  inválidas, protecciones propias y del último administrador, conflicto con recarga, `READER`,
  `404`, refresco sin recargar, 360 px y axe/teclado en ambos proyectos.

## Pantalla de registros de accesos y auditoría

- **Ruta, menú y guarda**: dentro de `mantenimiento`, la hija lazy `registros`
  (`LogsPageComponent`, `pathMatch: 'full'`, `canActivate: [moduleAccessGuard('access-logs')]`)
  se sirve en `/mantenimiento/registros`; se retiró el placeholder `/access-logs`.
  `MENU_CONFIG['access-logs']` apunta a `/mantenimiento/registros` con etiqueta `menu.accessLogs`
  («Registros»/«Logs») y el menú la muestra solo si `canRead('access-logs')`. Sin rol la guarda
  redirige a `/forbidden`; un `404` de las APIs lo lleva el interceptor central a `/not-found`.
- **Componentes (`features/logs`)**: `logs-query.ts` (funciones puras tipadas para parsear y
  serializar la URL, validar filtros, convertir `datetime-local`↔ISO y cambiar de pestaña),
  `audit-catalog.ts` (8 tipos de acceso, 26 acciones y 6 tipos de entidad), `audit-diff.ts`
  (diff anterior/nuevo y formato JSON legible), `logs-api.service.ts` (fachada de solo lectura
  sobre `AuditService.list5`/`list6`; solo emite `GET`, sin CSRF), `logs-filters.component.ts`
  (Typed Reactive Forms, validación y plegado móvil), `logs-page.component.ts` (estado en URL,
  carga, tabla/tarjetas, paginación y detalle) y `audit-detail-dialog.component.ts`.
- **Pestañas y listados**: `LogsPageComponent` es la única fuente de verdad; deriva la pestaña
  `tab=access|audit` de la URL con `mat-tab-group` lazy (`matTabContent`). «Accesos» muestra
  fecha y hora localizada, email, tipo de evento traducido (`logs.accessTypes.*`), IP y user
  agent; «Auditoría» muestra fecha y hora, actor (`actorId`, sin inventar nombre/email), acción
  traducida (`logs.actions.*`, incluidas las de correo), entidad traducida
  (`logs.entityTypes.*` o el código tal cual), id de entidad y «Ver detalle». Los códigos de
  acción desconocidos se muestran tal cual en un badge neutro (`app-logs-page__unknown-action`)
  con etiqueta accesible; los valores nulos se muestran como «—» (`logs.values.empty`) y los
  textos largos usan `overflow-wrap: anywhere`. En escritorio se pinta tabla Material y en móvil
  (`< md`) tarjetas `<ul>`/`<li>` con `<dl>`, sin scroll horizontal a 360 px.
- **Filtros y URL**: parámetros canónicos `tab`, `userId`, `type` (solo en `access`), `action`
  (solo en `audit`), `from`, `to`, `page` y `size`; se omiten los valores por defecto
  (`tab=access`, `page=0`, `size=20`) y los filtros nulos. `parseLogsQuery` ignora valores
  inválidos, exige `userId` entero ≥ 1, `type` del catálogo, `action` con
  `^[A-Z][A-Z0-9_]{0,63}$`, instantes ISO-8601 válidos y `size` 1..100; un rango invertido
  descarta `from` y `to`. Aplicar o limpiar filtros vuelve a `page=0` y conserva `size`; cambiar
  de pestaña conserva `userId`, `from`, `to` y `size`, descarta el filtro específico anterior y
  vuelve a `page=0`. El formulario valida `userId`, formato de acción y rango, muestra errores
  inline traducidos y no emite si hay error; en móvil los filtros se pliegan tras un botón con
  `aria-expanded`/`aria-controls` y en escritorio se muestran siempre. El select de acción
  incluye las acciones conocidas traducidas y, si la URL trae un código válido desconocido, lo
  añade como opción para conservar la selección. Recargar, atrás/adelante o abrir un enlace
  compartido restaura pestaña, filtros y paginación; un contador de generación descarta
  respuestas obsoletas.
- **Fechas, zona horaria y paginación**: `from` y `to` viven en la URL como instantes ISO UTC;
  los inputs `datetime-local` (`step=60`) trabajan en la zona horaria local del navegador:
  `from` toma el inicio del minuto (`:00.000`) y `to` el final (`:59.999`), y la lista y el
  detalle muestran los instantes con `LocalizedDatePipe` (`dateStyle`/`timeStyle` `medium`) en
  el locale del idioma activo (`es-ES`/`en-US`). `mat-paginator` usa paginación de servidor
  (`length=totalElements`, `pageIndex=page`, `pageSize=size`, opciones 10/20/50/100); cambiar de
  página actualiza `page`, cambiar de tamaño actualiza `size` y vuelve a `page=0`, y cada
  petición envía `page` y `size`.
- **Detalle de auditoría**: `AuditDetailDialogComponent` (`MatDialog`, ancho
  `min(48rem, 95vw)`, `autoFocus: 'dialog'`, `restoreFocus: true`) muestra solo los metadatos
  devueltos (fecha localizada, `actorId`, acción traducida o código, entidad e id) y la tabla
  «Campo | Anterior | Nuevo» en escritorio o bloques apilados en móvil con `<pre>` de scroll
  propio. `buildAuditDiff` compara valores con serialización canónica (claves ordenadas, arrays
  en orden, `null` distinto de clave ausente) y las filas cambiadas se resaltan con clase propia
  y texto traducido (`Modificado`/`Añadido`/`Eliminado`) además del color; las no cambiadas no
  se resaltan. Sin valores muestra `logs.detail.noValues`; el contenido desplazable es enfocable
  (`tabindex="0"`) para cumplir accesibilidad.
- **Solo lectura**: ambas pestañas y el detalle no ofrecen edición ni botones de mutación y
  `LogsApiService` solo emite `GET /api/v1/access-logs` y `GET /api/v1/audit-logs`; no se pide
  token CSRF. Los `403` y `404` los gestiona el interceptor central.
- **i18n y catálogo**: `public/i18n/{es,en}/logs.json` (namespace `logs`) contiene título,
  pestañas, filtros, columnas, estados, paginación, detalle, `values.empty`, los 8 tipos de
  acceso, las 26 acciones y los 6 tipos de entidad; `FeatureTranslocoLoader` lo incorpora y
  `translation-catalog.spec.ts` comprueba paridad `es`/`en` y que todos los códigos de
  `docs/api/audit-actions.md` existen en `AUDIT_ACTIONS` y tienen traducción no vacía. Al añadir
  una acción de auditoría en backend hay que incorporarla a `AUDIT_ACTIONS`, a `logs.json` de
  cada idioma y a `docs/api/audit-actions.md`; un código desconocido se muestra tal cual.
- **Pruebas**: unitarias de `logs-query`, `audit-catalog`, `audit-diff`,
  `logs-api.service`, `logs-filters`, `logs-page`, `audit-detail-dialog`, menú, rutas e i18n;
  `e2e/logs.spec.ts` simula la API con `page.route` en ambos proyectos y cubre menú/ruta,
  pestañas y textos traducidos, listados en orden descendente, acciones de correo y código
  desconocido neutro, filtros y validación con URL/recarga, paginación de servidor, detalle y
  resaltado de cambios, tarjetas y filtros plegables sin desbordamiento a 360 px, `NO_ACCESS`
  → `/forbidden`, `404` → `/not-found`, axe sin violaciones graves/críticas y ausencia de
  peticiones de escritura o secretos.

## Pantalla de cuentas de correo

- **Ruta, menú y guarda**: dentro de `mantenimiento`, la hija lazy `correo`
  (`MailAccountsPageComponent`, `pathMatch: 'full'`,
  `canActivate: [moduleAccessGuard('mailbox')]`) se sirve en `/mantenimiento/correo`; se retiró el
  placeholder `/mailbox` y `MENU_CONFIG.mailbox` apunta a `/mantenimiento/correo` (el menú la
  muestra solo si `canRead('mailbox')`). Sin rol en `mailbox` la guarda redirige a `/forbidden`;
  `READER` entra en modo consulta y ve un aviso `role="status"`. El backend sigue siendo la
  validación definitiva.
- **Arquitectura (`features/mailbox`)**: `mailbox-api.service.ts` encapsula `MailboxService`
  generado (sin `HttpClient` en componentes), resuelve el token CSRF con `CsrfTokenService`
  (cookie o refresco único `GET /api/v1/ping`), envía `X-XSRF-TOKEN` en `POST`/`PUT`/`DELETE` y
  propaga el `HttpContext`. `mail-account.ts` concentra funciones puras tipadas: normalización
  de `MailAccountResponse` (descarta cuentas sin id válido y degrada campos opcionales, incluida
  `description` normalizada), estados conocidos y tonos accesibles, clave traducida de estado
  (`mailbox.status.*`), último error conocido (`mailbox.lastError.*` y explicación para
  duplicado/desajuste; un motivo desconocido cae en mensaje genérico sin mostrar el código
  crudo), opciones de estado permitidas en edición (`DISABLED` desde cualquier estado; desde
  `DISABLED`, `CONNECTED` o `PENDING_AUTH` según `hasPreviousConnection`, que depende solo de
  `connectedAt`), claves `mailbox.status.*` de estados válidos para reconectar y clave de versión
  `mail-account:<id>`. `MailAccountsPageComponent` (OnPush y signals) carga en paralelo
  `GET /api/v1/groups/tree` (fallo no bloquea: muestra «Grupo no disponible» o «Sin grupo») y
  `GET /api/v1/mailbox/accounts` con paginador de servidor (20 por defecto, opciones 10/20/50),
  estados de carga/vacío/error con reintento, aviso permanente `role="note"` de caducidad a 7 días
  si Google está en modo de pruebas, tabla Material en escritorio y tarjetas `<dl>` en móvil con
  nombre, email (normalizado; vacío si faltara), grupo, estado con texto y color, fecha de
  conexión (`LocalizedDatePipe`), último error con fecha en `ERROR` y acciones. Los enlaces «Correos»
  apuntan a `/mantenimiento/correo/mensajes?account=<id>` (pantalla de HIST-031).
- **Roles y acciones**: `canWrite('mailbox')` (solo `ADMIN`) muestra «Nueva cuenta», «Conectar»
  (`PENDING_AUTH`), «Reconectar» (`CONNECTED`/`ERROR`), «Editar» y «Eliminar»; `DISABLED` no
  ofrece conexión y `READER` solo ve «Detalle» y «Correos». El diálogo
  `MailAccountDetailDialogComponent` (`MatDialog`, `autoFocus: 'dialog'`, `restoreFocus: true`)
  carga `GET /api/v1/mailbox/accounts/{id}` y muestra nombre, email, descripción (con
  `mailbox.values.empty` si es nula), grupo, estado, fechas, último error con fecha y enlace a
  correos, con estados de carga/error y reintento; se cierra sin resultado si el error provoca
  navegación global (401, 403 distinto de CSRF o 404).
- **Alta y edición**: `MailAccountFormDialogComponent` (Reactive Forms) valida en cliente nombre
  obligatorio no blanco (máx. 120), correo obligatorio (máx. 320 y formato con la misma regla
  lineal del backend), descripción opcional (máx. 500) y, en alta, grupo obligatorio con
  `UserGroupSelectComponent` y el árbol visible (`GET /api/v1/groups/tree`); crea con
  `POST /api/v1/mailbox/accounts` (`{ name, email, description?, groupId }`, resultado
  `PENDING_AUTH`; omite la descripción si está vacía). En edición precarga nombre, correo y
  descripción: el correo se muestra como `readonly` con la ayuda `mailbox.form.emailReadonly`, no
  tiene control de envío y nunca se manda; permite editar nombre, descripción y estado con las
  opciones válidas y envía `PUT /api/v1/mailbox/accounts/{id}` con `{ name, description?, status,
  version }` usando `version` de `EditVersionService` (clave `mail-account:<id>`); una descripción
  vacía se omite para que el backend la borre. Un `409 MAIL_ACCOUNT_EMAIL_DUPLICATED` lo muestra
  traducido el interceptor central y el diálogo permanece abierto conservando los valores; un
  `MAIL_ACCOUNT_INVALID_STATE_TRANSITION` se muestra traducido por el interceptor. Ambos envían
  `FIELD_ERRORS_CONTROL` para marcar los `400 VALIDATION_ERROR` por campo (`name`, `email`,
  `description`, `groupId`, `status`) con `FieldErrorComponent`. Ante `409
  OPTIMISTIC_LOCK_CONFLICT`, el callback `OPTIMISTIC_LOCK_RELOAD` consulta
  `GET /api/v1/mailbox/accounts/{id}`, actualiza la versión en `EditVersionService` y en el
  formulario, conserva los valores escritos y permite reintentar sin cerrar el diálogo ni recargar
  la página. Los textos visibles se traducen.
- **Borrado con datos y refresco**: «Eliminar» pide confirmación con `ConfirmDialogService`
  (tono `warn`) y envía `DELETE /api/v1/mailbox/accounts/{id}` con `SILENCED_ERROR_CODES`
  (`MAIL_ACCOUNT_HAS_DATA`) en el `HttpContext` para evitar el aviso duplicado del interceptor. Si
  responde `409 MAIL_ACCOUNT_HAS_DATA` y la cuenta no está `DISABLED`, un segundo diálogo explica
  que solo puede deshabilitarse y ofrece «Deshabilitar», que envía `PUT` con
  `status: 'DISABLED'` y la versión actual; si ya está `DISABLED`, un aviso traducido indica que
  tiene datos y ya está deshabilitada. Tras alta, edición, borrado o deshabilitación se refrescan
  listado y grupos sin recargar la página, conservando página y tamaño (si al borrar la página
  queda vacía se retrocede una página).
- **Flujo OAuth2 y retorno**: «Conectar»/«Reconectar» llama a
  `POST /api/v1/mailbox/accounts/{id}/authorize`, deshabilita el botón mientras espera y navega a
  `authorizationUrl` mediante `ExternalNavigator` (`core/navigation`), que solo redirige URLs
  absolutas `https:`; si la URL no es válida avisa con `NotificationService` y no navega. Un error
  de `authorize` lo muestra el interceptor central y no navega. Al volver a
  `${APP_FRONTEND_URL}/mantenimiento/correo?result=<CONNECTED|DENIED|ERROR>&account=<id>` la
  pantalla lee los parámetros una sola vez con parseo estricto: `CONNECTED` muestra un aviso de
  éxito (`role="status"`), `DENIED` un aviso de permiso denegado (`role="alert"`) y `ERROR` un
  aviso de error (`role="alert"`) con la causa de `lastErrorMessage` consultada en
  `GET /api/v1/mailbox/accounts/{id}` si el id es válido (o el mensaje genérico si no hay id,
  motivo o falla la consulta); después refresca el listado y limpia `result` y `account` con
  `router.navigate([], { relativeTo, queryParams: {}, replaceUrl: true })` sin recargar ni perder
  el aviso. Los parámetros desconocidos se ignoran y nunca se muestran valores crudos de la URL.
- **Seguridad, i18n y pruebas**: no hay campos ni controles de contraseña ni token y no se leen,
  muestran ni almacenan tokens, contraseñas ni credenciales en estado, almacenamiento web, URL o
  logs. Añade `public/i18n/{es,en}/mailbox.json` (títulos, avisos, estados, motivos de error,
  tabla/tarjetas, paginación, detalle, acciones, formulario —incluidas `mailbox.form.email`,
  `mailbox.form.emailReadonly` y `mailbox.form.description`—, confirmaciones y textos de callback)
  y `mailbox.detail.description`, registrados en `FeatureTranslocoLoader` y
  `translation-catalog.spec.ts`; los códigos HTTP `MAIL_ACCOUNT_*` siguen en `errors.json` y
  `errors.MAIL_ACCOUNT_EMAIL_DUPLICATED` tiene un texto válido para el alta y para el callback.
  Las unitarias cubren `MailboxApiService` (operaciones, CSRF, contexto y cuerpos con `email` y
  `description`), `mail-account.ts` (descripción normalizada y `hasPreviousConnection` por
  `connectedAt`), `ExternalNavigator`, `errorInterceptor` con `SILENCED_ERROR_CODES`,
  `MailAccountsPageComponent` (carga, paginación, tabla/tarjetas, roles, aviso permanente,
  callback con y sin causa, limpieza de URL, conectar/reconectar, URL inválida, borrado con
  confirmación, `MAIL_ACCOUNT_HAS_DATA` ofreciendo deshabilitar o ya deshabilitada, refresco sin
  recargar y página vacía), `MailAccountFormDialogComponent` (validaciones, límites, correo
  obligatorio y con formato, descripción opcional, grupo obligatorio, estados válidos, correo
  `readonly` y payload sin `email` en edición, `400` por campo, `409 MAIL_ACCOUNT_EMAIL_DUPLICATED`
  con diálogo abierto, `version`, conflicto con recarga que conserva valores y cierre al navegar)
  y `MailAccountDetailDialogComponent` (descripción). `e2e/mailbox.spec.ts` simula la API
  (`auth/me`, `me/modules`, `groups/tree`, `mailbox/accounts*`, cookie `XSRF-TOKEN`) y Google
  interceptando `https://accounts.google.com/**` con `page.route` para redirigir al callback local
  sin red externa: navegación desde el menú, listado en tabla y tarjetas, aviso de 7 días, alta
  pidiendo nombre, correo y descripción con validación y selector de grupo, `400` por campo
  (`email`/`description`), `409` de correo duplicado con el diálogo abierto, detalle con
  descripción, conexión correcta con resultado y URL limpia, consentimiento denegado, error con
  causa, email duplicado y desajuste explicados tras el callback, `ERROR` con motivo/fecha y
  «Reconectar», edición con correo no editable, `version` y conflicto optimista con recarga,
  borrado con confirmación y borrado con datos ofreciendo deshabilitar y ya deshabilitada, `READER`
  en solo lectura, sin rol en `mailbox` redirigido a `/forbidden` y menú oculto, `404` a
  `/not-found`, enlace a correos, sin desbordamiento horizontal a 360 px, sin campos de
  contraseña/token, axe sin violaciones graves/críticas y teclado/foco visible en diálogos en
  `desktop-chromium` y `mobile-chromium`.

## Pantalla de correos sincronizados

- **Ruta y guarda**: dentro de `mantenimiento`, la hija lazy `mensajes`
  (`MailMessagesPageComponent`, `pathMatch: 'full'`, `canActivate: [moduleAccessGuard('mailbox')]`)
  se sirve en `/mantenimiento/correo/mensajes` y convive con la ruta hermana `correo`. El enlace
  «Correos» de las cuentas ya apunta a `/mantenimiento/correo/mensajes?account=<id>`; sin rol en
  `mailbox` la guarda redirige a `/forbidden`, `NO_ACCESS` también, y un `404` de la API lleva a
  `/not-found` por el interceptor central.
- **API y utilidades puras (`features/mailbox`)**: `MailboxApiService` amplía su superficie sin
  `HttpClient` en componentes: `listAllAccounts` recorre `GET /api/v1/mailbox/accounts?page=&size=100`
  hasta reunir `totalElements` (tope de 20 páginas / 2000 cuentas), `listMessages` aplica
  `page`, `size`, `sender`, `subject`, `from` y `to` presentes, `getMessage`, `getSyncState`,
  `triggerSync` y `downloadAttachment` (POST con CSRF vía `CsrfTokenService` y `HttpContext`,
  devolviendo el `Blob` de `downloadAttachment$Response`). `mail-message.ts` concentra la
  normalización tipada de mensajes, detalle y estado de sincronización, estados y tonos de
  adjunto, claves `mailMessages.*`, formato de tamaño (`B`/`KB`/`MB`/`GB`), saneado de nombre de
  fichero y etiqueta de cuenta. `mail-messages-query.ts` define `MailMessagesQuery`, el parseo y
  serialización canónicos de `account`, `sender`, `subject`, `from`, `to`, `page` y `size`
  (descarta valores inválidos, límites 500/1000, rango `from <= to`, tamaño 1–100 por defecto 20),
  y helpers para aplicar/limpiar filtros, cambiar cuenta, página o tamaño; reutiliza las
  conversiones locales de `features/logs/logs-query.ts`. `FileSaverService` (`core/navigation`,
  inyectable) guarda un `Blob` con `URL.createObjectURL` y `<a download>` de nombre saneado,
  revocando la URL en `finally`.
- **Selector, sincronización y roles**: al iniciar carga todas las cuentas visibles y la consulta
  canónica de la URL; el `MatSelect` usa la etiqueta traducida y se normaliza la URL con
  `replaceUrl` si no había `account` válido (se elige la primera cuenta visible). Sin cuentas
  visibles se muestra el estado vacío con enlace a `/mantenimiento/correo`. Por cuenta se consulta
  `GET .../sync-state` en paralelo con los mensajes y se muestra fecha de última sincronización
  (`LocalizedDatePipe`), resultado traducido (`SUCCESS`/`PARTIAL`/`FAILED`/`UNKNOWN`), correos
  nuevos, aviso de ausencia de sincronizaciones, progreso `role="status"` si `inProgress` y error
  con reintento que no oculta el listado. Solo `ADMIN` (`AccessService.canWrite('mailbox')`) ve
  «Sincronizar ahora»: llama a `POST .../sync`, deshabilita el botón mientras está en vuelo,
  muestra aviso `role="status"` «Sincronización lanzada» y refresca estado y mensajes; un error
  (p. ej. `409 SYNC_IN_PROGRESS`) lo explica el interceptor y también refresca `sync-state`.
  `READER` ve un aviso de solo lectura y ninguna acción de sincronización. No hay polling.
- **Filtros, URL y listado**: Reactive Forms para `sender` (máx. 500), `subject` (máx. 1000) y
  `from`/`to` (`datetime-local` en hora local convertida a ISO, error de rango si `from > to`), con
  «Aplicar» (actualiza la URL canónica y resetea la página) y «Limpiar» (conserva la cuenta y
  vuelve a página 0). En escritorio están siempre visibles; en móvil se pliegan con botón
  accesible `aria-expanded`/`aria-controls`. La pantalla deriva una única consulta de
  `route.queryParamMap`, de modo que aplicar, limpiar, paginar, cambiar cuenta o usar
  atrás/adelante se reflejan en el estado y en una única petición. El listado usa paginación de
  servidor (opciones 10/20/50, defecto 20) y muestra remitente, asunto, fecha e indicador de
  adjuntos textual: tabla Material con acción «Detalle» en escritorio y tarjetas `<dl>` sin
  desbordamiento a 360 px en móvil. Estados de carga, vacío (con mensaje distinto si hay filtros)
  y error con reintento; nunca se muestra `snippet` ni el cuerpo del correo.
- **Detalle y adjuntos**: `MailMessageDetailDialogComponent` carga `GET /api/v1/mailbox/messages/{id}`
  con estados de carga/error y reintento, se cierra al navegar por 401/403/404
  (`shouldCloseDialogOnError`) y solo muestra metadatos (remitente, destinatarios, asunto, fechas
  de recepción y lectura, indicador de adjuntos), sin `snippet`, cuerpo, `partId` ni `sha256`.
  Lista los adjuntos con nombre, tipo MIME, tamaño formateado y estado traducido con etiqueta
  textual y tono accesible (`NOT_DOWNLOADED`, `DOWNLOADED`, `PURGED`, `ERROR` y desconocido), con
  fallbacks traducidos y mensaje si no hay adjuntos. Cada adjunto tiene «Descargar» (también para
  `READER`) con `aria-label` que incluye el nombre.
- **Descarga y errores**: «Descargar» llama a `POST /api/v1/mailbox/attachments/{id}/download` con
  CSRF y `HttpContext` con `SILENCED_ERROR_CODES` = `['ATTACHMENT_DOWNLOAD_TIMEOUT',
  'MAIL_ACCOUNT_NOT_AVAILABLE']`; mientras descarga se muestra progreso accesible por adjunto
  (`role="status"` + `aria-busy`, «Recuperando de Gmail, puede tardar» para `NOT_DOWNLOADED`/`PURGED`
  y «Descargando…» para el resto) y se deshabilita su botón. Al recibir el `Blob` se guarda con
  `FileSaverService` y se recarga el detalle sin cerrar el diálogo. Un `504
  ATTACHMENT_DOWNLOAD_TIMEOUT` o `409 MAIL_ACCOUNT_NOT_AVAILABLE` se muestra junto al adjunto
  (`role="alert"`) con botón «Reintentar»; el resto de errores siguen en el interceptor central.
  El interceptor lee ahora cuerpos de error `Blob` mediante `readErrorBody` (`core/errors`) además
  de `string`/objeto, y los `5xx` con código en `SILENCED_ERROR_CODES` se relanzan sin aviso
  genérico; el resto conserva `errors.SERVER_ERROR`.
- **i18n y pruebas**: `public/i18n/{es,en}/mailbox.json` añade las claves de mensajes, selector,
  sincronización, filtros, listado, detalle, adjuntos, estados, tamaños y errores de descarga
  manteniendo las de cuentas; `translation-catalog.spec.ts` cubre las nuevas claves y los estados
  de adjunto en ambos idiomas. Las unitarias cubren `MailboxApiService`, `mail-message`,
  `mail-messages-query`, `FileSaverService`, `error-body`, `error.interceptor` (cuerpos `Blob`,
  `5xx` silenciado/no silenciado), `MailMessagesPageComponent` y
  `MailMessageDetailDialogComponent`, además de `app.routes.spec.ts`. `e2e/mail-messages.spec.ts`
  simula la API de correo (`/auth/me`, `/me/modules` con `ADMIN`, `READER` y `NO_ACCESS`,
  `mailbox/accounts*`, `messages*`, `sync-state`, `sync`, `messages/{id}` y
  `attachments/{id}/download` con cookie `XSRF-TOKEN`) en escritorio y móvil: acceso desde el
  enlace de cuentas, selector, filtros y URL canónica con recarga, paginación y cambio de cuenta,
  detalle y estados de adjunto sin `snippet`/`partId`/`sha256`, descarga presente y
  `NOT_DOWNLOADED`/`PURGED` con progreso y fichero entregado, timeout `504` y
  `MAIL_ACCOUNT_NOT_AVAILABLE` `409` con reintento, sincronización manual `ADMIN` con
  `SYNC_IN_PROGRESS`, `READER` sin botón de sincronizar, `404` a `/not-found`, tarjetas y filtros
  plegables a 360 px, axe sin violaciones graves/críticas, foco visible y sin datos de sesión en
  web storage.

## Pantalla de filtros de correo

- **Ruta, menú y roles**: dentro de `mantenimiento`, la hija lazy `filtros`
  (`MailFiltersPageComponent`, `pathMatch: 'full'`,
  `canActivate: [moduleAccessGuard('mail-filters')]`) se sirve en `/mantenimiento/filtros`; se
  retiró el placeholder `/mail-filters` y `MENU_CONFIG['mail-filters']` apunta a
  `/mantenimiento/filtros` (el menú la muestra solo si `canRead('mail-filters')`). Sin rol en
  `mail-filters` la guarda redirige a `/forbidden`; un `404` de la API o un filtro fuera de
  alcance lo lleva a `/not-found` por el interceptor central y los diálogos se cierran con
  `shouldCloseDialogOnError`. `READER` entra en modo consulta (`role="status"`), ve el estado sin
  interruptor y conserva «Vista previa» y «Ejecuciones»; `ADMIN` (`canWrite('mail-filters')`) ve
  «Nuevo filtro», «Editar», «Eliminar» y el interruptor de activar/desactivar. El backend sigue
  siendo la validación definitiva.
- **API y utilidades (`features/mail-filters`)**: `MailFiltersApiService` encapsula
  `MailFiltersService` generado (sin `HttpClient` en componentes), resuelve el token CSRF con
  `CsrfTokenService` (cookie `XSRF-TOKEN` o refresco único `GET /api/v1/ping`), envía
  `X-XSRF-TOKEN` en `POST`/`PUT`/`DELETE` y propaga `HttpContext`. `mail-filter.ts` concentra
  funciones puras tipadas: normalización de filtros, cuentas visibles, coincidencias y resumen,
  conversión bidireccional de criterios (`hasAttachment` tri-estado; `hasAttachment=false` no
  envía criterios de adjunto; fechas locales a ISO), validación de criterios (al menos uno,
  longitudes 1000/500/255, regex compilable y ≤ máximo recibido comprobando antes la longitud),
  periodicidad `{valor, MINUTES|HOURS|DAYS}` ↔ minutos con aritmética entera segura y mínimo,
  formato legible («cada N minutos/horas/días»), límites con fallback documentado (5 minutos y
  200 caracteres), clave de versión `mail-filter:<id>`, código de error HTTP, predicado de
  histórico y URL de ejecuciones. Desde HIST-040 normaliza también `hasProcessorPassword` y envía
  `processorPassword` o `clearProcessorPassword` solo cuando aplica, nunca el valor cifrado. El cliente OpenAPI regenerado incluye
  `GET /api/v1/mail-filters/accounts` y `GET /api/v1/mail-filters/settings`, y el `errorInterceptor`
  central mantiene `SILENCED_ERROR_CODES` y `OPTIMISTIC_LOCK_RELOAD` por petición.
- **Listado y filtros**: carga en paralelo `GET /api/v1/mail-filters` (página, tamaño,
  `accountId` y `active`) y `GET /api/v1/mail-filters/accounts`; si falla el catálogo de cuentas
  el listado sigue con los fallbacks traducidos `Cuenta #<id>`/`Grupo #<id>`. Paginador de
  servidor (20 por defecto; 10/20/50), estados de carga, vacío (distinto con filtros), error con
  reintento, tabla Material en escritorio y tarjetas `<dl>` en móvil con nombre, cuenta, grupo,
  procesador, periodicidad legible y estado con texto y tono accesible. La etiqueta del procesador
  se traduce con `mailFilters.processors.<CODE>` para códigos conocidos
  (`IBERDROLA_ELECTRICITY_BILL` y `AQUALIA_WATER_BILL` en `es`/`en`), cae al código crudo si es
  desconocido y muestra `mailFilters.values.empty` (`—`) si no hay código (HIST-042, iteración 2).
  Los selectores locales de
  cuenta («Todas las cuentas») y estado («Todos», «Activos», «Inactivos») resetean la página a 0 y
  vuelven a consultar. El interruptor accesible de activar/desactivar (solo `ADMIN`) no es
  optimista: se deshabilita mientras la petición está en vuelo, envía `POST /{id}/activate` o
  `/deactivate` con CSRF, refresca el listado y un error (p. ej.
  `409 MAIL_FILTER_ACCOUNT_DISABLED`) lo explica el interceptor sin cambiar el estado visible.
  «Ejecuciones» enlaza a `/mantenimiento/filtros/<id>/ejecuciones` (ver «Pantalla de ejecuciones
  de filtros»).
- **Formulario y criterios**: `MailFilterFormDialogComponent` (`MatDialog`, ancho
  `min(56rem, 95vw)`, contenido desplazable, `autoFocus: 'dialog'`, `restoreFocus: true`) sirve
  para alta y edición y carga en paralelo cuentas, procesadores y límites; si fallan las cuentas
  o los procesadores muestra error con reintento y bloquea el guardado, y si fallan los límites
  usa el fallback documentado. Campos: `name` obligatorio no blanco (máx. 120), `description`
  opcional (máx. 500), `accountId` obligatorio con el grupo de la cuenta en solo lectura
  (`groupName` o `Grupo #<id>`, nunca se envía), `processorCode` obligatorio del catálogo (la
  opción muestra la etiqueta traducida por `mailFilters.processors.<CODE>` o el código crudo si el
  procesador es desconocido, pero el valor del control, la validación y el payload conservan el
  código original; en edición, si el procesador actual ya no existe se advierte con
  `mailFilters.form.processorMissing` y `PROCESSOR_NOT_FOUND` y hay que elegir uno vigente),
  periodicidad numérica + unidad y criterios de remitente (`EQUALS`/`CONTAINS`), asunto
  (`EQUALS`/`CONTAINS`/`REGEX`), adjuntos (tri-estado indiferente/con/sin adjunto), nombre y tipo
  MIME del adjunto y fecha desde (`datetime-local` a ISO). Se valida al menos un criterio,
  coherencia `hasAttachment=false` sin criterios de adjunto, longitudes máximas, regex válida y
  ≤ máximo (errores `role="alert"` y `errors.INVALID_REGEX` en el campo de asunto). En alta se
  muestra el aviso traducido de que el filtro se crea inactivo y se envía `POST` sin `active`; en
  edición se envía `PUT` con la versión de `EditVersionService` (clave `mail-filter:<id>`). Un
  `400 VALIDATION_ERROR` se mapea por campo con `FIELD_ERRORS_CONTROL`; `INVALID_REGEX`,
  `INVALID_PERIODICITY`, `PROCESSOR_NOT_FOUND` y `MAIL_FILTER_NAME_DUPLICATED` se silencian en el
  interceptor y se muestran como `errors.<CODE>` en asunto, periodicidad, procesador y nombre.
  No hay unicidad de criterios: dos filtros con criterios idénticos y distinto nombre son válidos.
  **Contraseña de procesador (HIST-040)**: campo opcional de tipo `password` (máx. 500,
  `autocomplete="new-password"`). En alta se envía `processorPassword` solo si no está vacío; en
  edición se indica si el filtro tiene contraseña configurada (`hasProcessorPassword`) sin
  rellenar nunca la actual, se puede introducir una nueva (sustituye) o marcar «Eliminar
  contraseña» (`clearProcessorPassword=true`, solo visible si hay contraseña configurada); si se
  introducen ambas a la vez se bloquea el envío con `mailFilters.form.passwordConflict` y no se
  envía nada. Los textos viven en `mailFilters.form.password*` (`es`/`en`).
- **Periodicidad y versión**: el control numérico y el selector de unidad (minutos, horas, días)
  muestran el mínimo efectivo (`periodicityHelp`) y convierten a minutos con aritmética segura;
  una periodicidad por debajo del mínimo se bloquea con
  `mailFilters.validation.periodicityTooSmall`. En edición la unidad inicial es la mayor que
  divide exactamente (`DAYS` si múltiplo de 1440, `HOURS` si múltiplo de 60, si no `MINUTES`). Ante
  `409 OPTIMISTIC_LOCK_CONFLICT` el interceptor ofrece «Recargar»; `OPTIMISTIC_LOCK_RELOAD`
  consulta `GET /api/v1/mail-filters/{id}`, actualiza la versión y repuebla el formulario con los
  datos vigentes del servidor mientras el diálogo permanece abierto para revisar y guardar de
  nuevo con la versión nueva.
- **Vista previa y borrado adaptado**: `MailFilterPreviewDialogComponent` (`MatDialog`, ancho
  `min(56rem, 95vw)`) recibe `{filterId, filterName}`, carga
  `GET /api/v1/mail-filters/{id}/matches` con paginación de servidor (20 por defecto; 10/20/50),
  estados de carga, vacío y error con reintento, cierre al navegar por 401/403/404 y muestra
  remitente, asunto, fecha localizada e indicador textual de adjuntos en tabla (escritorio) o
  tarjetas `<dl>` (móvil), nunca `snippet` ni cuerpo. Se abre desde el listado y desde la edición
  (activo o no); en alta el botón está deshabilitado con la guía «Guarda el filtro para ver la
  vista previa; se crea inactivo». «Eliminar» consulta primero
  `GET /api/v1/mail-filters/{id}/summary` para elegir el mensaje de confirmación
  (`ConfirmDialogService`, tono `warn`): `hasHistory` (última ejecución, en curso o algún
  contador > 0) muestra `mailFilters.delete.confirmWithHistory` (se desactiva y conserva el
  histórico y el nombre queda libre); sin histórico usa `mailFilters.delete.confirmNoHistory`; si
  el resumen falla se usa el mensaje genérico que cubre ambos casos sin bloquear. Tras confirmar
  se envía `DELETE /{id}` con CSRF (ambos casos responden `204`), se avisa y se refresca el
  listado retrocediendo una página si queda vacía.
- **i18n, cliente OpenAPI y pruebas**: añade el undécimo fichero
  `public/i18n/{es,en}/mail-filters.json` (namespace `mailFilters`: títulos, avisos, estados,
  errores, acciones, tabla/tarjetas, criterios, validaciones, formulario, periodo, vista previa,
  borrado y notificaciones), registrado en `FeatureTranslocoLoader` y cubierto por
  `translation-catalog.spec.ts`; los códigos HTTP siguen en `errors.json`. El cliente OpenAPI
  generado incluye los endpoints de cuentas visibles y límites. Las unitarias cubren
  `MailFiltersApiService`, `mail-filter.ts`, `MailFiltersPageComponent`,
  `MailFilterFormDialogComponent`, `MailFilterPreviewDialogComponent`, `app.routes.spec.ts`,
  `menu.service.spec.ts`, `feature-transloco-loader.spec.ts` y `translation-catalog.spec.ts`.
  `e2e/mail-filters.spec.ts` simula `GET /api/v1/auth/me`, `GET /api/v1/me/modules` (`ADMIN`,
  `READER` y `NO_ACCESS`), `/api/v1/mail-filters*` (listado, detalle, alta, edición con versión,
  activar, desactivar, borrado, resumen, coincidencias, procesadores, cuentas y límites) con
  estado y cookie `XSRF-TOKEN` en `desktop-chromium` y `mobile-chromium`: navegación desde el
  menú, listado en tabla/tarjetas, filtros por cuenta y estado, alta inactiva con aviso y guía,
  validaciones (sin criterios, longitudes, regex inválida/larga, periodicidad mínima), procesador
  ausente en edición, contraseña de procesador (alta opcional sin exponer el secreto, edición con
  estado «Configurada»/«Sin configurar» sin rellenar la contraseña, conservar sin enviar campos,
  sustituir, conflicto entre contraseña nueva y eliminar y borrado con `clearProcessorPassword`,
  respuestas solo con `hasProcessorPassword`), vista previa paginada desde listado y edición sin `snippet`,
  activar/desactivar con CSRF, nombre duplicado y criterios idénticos con otro nombre, conflicto
  optimista con recarga y segundo guardado, borrado con y sin histórico, `READER` sin acciones,
  sin rol en `mail-filters` → `/forbidden` y menú oculto, `404` → `/not-found`, enlace a
  ejecuciones, sin desbordamiento horizontal a 360 px, axe sin violaciones graves/críticas y
  foco visible con teclado.

## Pantalla de ejecuciones de filtros

- **Ruta, roles y acceso**: hija lazy `filtros/:id/ejecuciones` dentro de `mantenimiento`
  (`FilterExecutionsPageComponent`, `canActivate: [moduleAccessGuard('mail-filters')]`) servida en
  `/mantenimiento/filtros/:id/ejecuciones`; el enlace «Ejecuciones» del listado ya apunta a ella.
  El `id` de ruta se enlaza con `withComponentInputBinding` y se valida con `parseFilterRouteId`:
  si no es un entero positivo navega a `/not-found`. `READER` entra en modo consulta
  (`role="status"`) y no ve acciones de escritura; `ADMIN` (`canWrite('mail-filters')`) ve
  «Ejecutar ahora», «Reprocesar errores» y «Reprocesar todos», además de «Reprocesar correo» en
  filas `ERROR`/`FAILED`. El refresco manual y el interruptor de auto-refresco están disponibles
  para ambos roles. Sin rol en `mail-filters` la guarda redirige a `/forbidden`; un `404` de la API
  lo lleva a `/not-found` por el interceptor central y los errores 401/403/404 no dejan estados
  locales inconsistentes.
- **Carga y resumen**: en paralelo `GET /api/v1/mail-filters/{id}`,
  `GET /{id}/summary` y la primera página de `GET /{id}/executions` (pestaña «Correos» por
  defecto). La cabecera muestra nombre del filtro (fallback `Filtro #<id>`), periodicidad legible
  (`periodicityLabel`), última ejecución localizada o «Nunca», indicador textual y accesible de
  «Ejecución en curso»/«Sin ejecución en curso» (`role="status"`) y contadores `PENDING`,
  `PROCESSED`, `ERROR` y `FAILED` en `<dl>`/tarjetas. Si fallan el filtro o el resumen se muestra
  error con reintento en la cabecera; el listado tiene su propio estado de carga, error con
  reintento y vacío distinto con o sin filtro de estado.
- **Pestaña «Correos»**: selector local de estado («Todos», `PENDING`, `PROCESSED`, `ERROR`,
  `FAILED`) que resetea a página 0 y consulta `status` (omitido en «Todos»), paginador de servidor
  (20 por defecto; 10/20/50) con `page`/`size`, tabla Material en escritorio
  (`ViewportService.isDesktop()`) y tarjetas `<dl>` en móvil. Muestra asunto, remitente, fecha del
  correo localizada, estado con texto y tono accesible, intentos, último error completo sin
  truncar (`overflow-wrap: anywhere`) y próximo intento localizado o «—». Los datos se normalizan
  con `normalizeExecutionPage`/`normalizeMailFilterExecutions` (se descartan filas inválidas y
  valores fuera de catálogo).
- **Pestaña «Histórico»**: carga perezosa la primera vez que se selecciona
  (`GET /{id}/runs`), con paginación de servidor, tabla en escritorio y tarjetas `<dl>` en móvil:
  inicio, fin (vacío/«—» si sigue en curso), disparador y resultado traducidos o «—» cuando aún no
  han terminado, procesados y errores. Al volver a «Correos» se conserva su filtro y su página.
- **Acciones `ADMIN`, confirmaciones y avisos**: cada escritura pide confirmación con
  `ConfirmDialogService` (tono `warn`) explicando el alcance (ejecución manual aunque el filtro
  esté inactivo, reproceso de `ERROR`/`FAILED`, reproceso total o solo un correo identificado por
  su asunto). Los botones de escritura quedan deshabilitados mientras hay una petición en vuelo,
  mientras `summary.running === true` o si no hay resumen, y se muestra una nota traducida de
  ejecución en curso. Tras confirmar se envía el `POST` con `X-XSRF-TOKEN` mediante
  `MailFiltersApiService` (`run`, `reprocess`, `reprocessMessage`); si va bien se avisa con
  `NotificationService.showSuccessKey` y se recargan el resumen y la pestaña activa conservando
  filtro y página. Ante `409 FILTER_RUN_IN_PROGRESS` el interceptor muestra
  `errors.FILTER_RUN_IN_PROGRESS` y la pantalla solo recarga el resumen para reflejar la ejecución
  en curso, sin aviso de éxito.
- **Refresco manual y automático**: el botón «Refrescar» recarga `GET /{id}/summary` y la pestaña
  activa (en «Histórico», solo si ya se cargó) sin perder filtros ni páginas, con indicador
  «Actualizando…» y guardia contra peticiones solapadas. El interruptor «Actualizar
  automáticamente» (activado por defecto) solo programa el temporizador de
  `MAIL_FILTER_EXECUTIONS_AUTO_REFRESH_MS` (5 s) mientras `summary.running === true` y está
  activo; se cancela al desactivarlo, cuando `running` pasa a `false`, al destruir el componente
  (`DestroyRef`) y se reprograma al pulsar el refresco manual.
- **i18n y pruebas**: todos los textos, `aria-label`, avisos y confirmaciones salen de
  `mailFilters.executions.*` en `public/i18n/{es,en}/mail-filters.json` (sin altas en
  `errors.json`). Las unitarias cubren `MailFiltersApiService`, `mail-filter-executions.ts` y
  `FilterExecutionsPageComponent` (carga, errores y reintento, 404 delegado, resumen y contadores,
  roles, filtro y paginación, tabla/tarjetas, histórico perezoso, confirmaciones, acciones con
  CSRF, `409`, refresco manual y auto-refresco con temporizadores falsos y destrucción);
  `app.routes.spec.ts` comprueba la ruta guarded/lazy, el enlace del `id`, `/forbidden` y
  `/not-found`, y `translation-catalog.spec.ts` las nuevas claves. `e2e/mail-filters-executions.spec.ts`
  simula la API y la cookie `XSRF-TOKEN` en `desktop-chromium` y `mobile-chromium`: navegación
  desde el listado, resumen, filtro por estado, tarjetas móviles, error completo, histórico con
  fin vacío, ejecución manual e «en curso», reproceso de errores/todos y por correo,
  `409 FILTER_RUN_IN_PROGRESS`, `READER` sin escritura, sin rol → `/forbidden`, `404` →
  `/not-found`, sin desbordamiento a 360 px, axe sin violaciones graves/críticas y foco visible con
  teclado.

## Pantalla de facturas (HIST-040 y HIST-041)

Consulta de solo lectura de las facturas extraídas por los filtros de correo (procesadores
`IBERDROLA_ELECTRICITY_BILL` de electricidad y `AQUALIA_WATER_BILL` de agua y basura). La API no
tiene operaciones de escritura: no hay alta, edición ni borrado de facturas.

- **Rutas, menú y guarda**: hijas lazy de `mantenimiento` en `app.routes.ts`:
  `/mantenimiento/facturas` (`InvoicesPageComponent`) y `/mantenimiento/facturas/:id`
  (`InvoiceDetailPageComponent`), ambas con `canActivate: [moduleAccessGuard('invoices')]` y
  `withComponentInputBinding` para el `id`. `MENU_CONFIG['invoices']` apunta a
  `/mantenimiento/facturas` con icono `receipt_long` y `menu.invoices`; el menú solo la muestra si
  `canRead('invoices')`. Sin rol en `invoices` la guarda redirige a `/forbidden`; un `404` de la
  API lo gestiona el interceptor central (`/not-found`) salvo en el detalle, que muestra su propio
  estado «Factura no encontrada».
- **API y modelo (`features/invoices`)**: `InvoicesApiService` encapsula `InvoicesService` del
  cliente generado (`list(params, context?)` y `get(id, context?)`, solo `GET`, sin CSRF ni
  `HttpClient` en componentes) y envía `documentNumber` en el listado. `invoice.ts` normaliza
  `InvoicePageResponse`, `InvoiceDetailResponse`, `waterDetail` (18 campos) y las líneas con los
  campos nuevos (`limitQuantity`, `taxBaseAmount`, `vatRate`, `vatAmount`, `totalAmount`), añade
  `AQUALIA`, `WATER`/`WASTE` y los 9 tipos de línea nuevos, agrupa las líneas en secciones
  (Potencia, Energía, Servicios, Agua, Conceptos de agua, Basura, Totales; tipos desconocidos en
  Otros), expone claves i18n de estados/tipos/líneas, helpers de URL de detalle y formatos con
  `LocalizedDatePipe`/`LocalizedNumberPipe`.
- **Listado `/mantenimiento/facturas`**: filtros por proveedor (`IBERDROLA`/`AQUALIA`/todos), número
  de factura, documento (`documentNumber`, máximo 64, validado antes de consultar) y rango de fechas
  (`from`/`to`, validando `from <= to` y formato antes de consultar), con botones aplicar/limpiar y
  reset de página. Paginación de servidor (20 por defecto; 10/20/50). Tabla Material en escritorio
  y tarjetas `<dl>` en móvil con proveedor, identificación por documento cuando existe (y por número
  si no), tipo legible (electricidad, agua, basura), fecha de emisión, periodo de facturación, total
  y total a pagar (`paymentTotalAmount`) cuando existe; estados de carga, vacío, vacío con filtros,
  error con reintento y enlace accesible al detalle. Los filtros se traducen por clave en
  `invoices.*`; un `400` de validación se muestra con el mensaje del catálogo de errores.
- **Detalle `/mantenimiento/facturas/:id`**: carga `GET /api/v1/invoices/{id}`; estados de carga,
  error con reintento y `404` (`HttpErrorResponse.status === 404`) con mensaje «Factura no
  encontrada» sin datos sensibles y enlace de vuelta al listado. Muestra todos los datos de
  cabecera (número, documento, proveedor, emisor, CIF del emisor, tipo, fechas, periodo y días,
  titular, dirección de suministro, plan, contrato, potencias, importes de energía/descuento/cargos/
  servicios/IVA/total, total a pagar, moneda, fecha de alta y grupo propietario), la sección de
  detalle de agua cuando `waterDetail` existe (periodo, contador, calibre, caudal máximo, tipo de
  contador, lecturas anterior/actual con fechas, consumo, tipo de lectura, días, tarifa, categoría,
  actividad principal, usuarios y medias diarias) y el desglose agrupado de líneas con concepto,
  tipo, cantidad, unidad, precio unitario, descuento, fin de periodo, límite, base imponible, % IVA,
  importe de IVA, importe y total.
- **i18n**: fichero `public/i18n/{es,en}/invoices.json` (namespace `invoices`, registro en
  `FEATURE_TRANSLATION_FILES`), con los textos nuevos de Aqualia (proveedor, tipos, tipos de línea,
  grupos, filtro de documento, cabecera, detalle de agua y columnas), clave `menu.invoices` en
  `menu.json` y textos `mailFilters.form.password*` en `mail-filters.json`; `translation-catalog.spec.ts`
  cubre las claves nuevas en `es`/`en`.
- **Accesibilidad y responsive**: etiquetas `aria-label` en filtros, tabla, tarjetas, paginador y
  enlaces; tabla con cabecera de sección; sin desbordamiento horizontal a 360 px; los contenedores
  de líneas con scroll horizontal son enfocables por teclado (`tabindex="0"`).
  `e2e/invoices.spec.ts` simula `GET /api/v1/auth/me`, `GET /api/v1/me/modules` (`ADMIN`, `READER`,
  `NO_ACCESS` y anónimo) y `/api/v1/invoices*` en `desktop-chromium` y `mobile-chromium`: listado
  paginado (tabla/tarjetas), filtros por proveedor, número, documento y rango de fechas con
  validación y vacío filtrado, paginación de servidor, listado y detalle de Aqualia (dos facturas
  del mismo documento, bloques/conceptos, campos fiscales y total a pagar), detalle con cabecera y
  líneas agrupadas, vacío de líneas, `404` en listado y detalle (id inexistente o no numérico),
  estados de carga, vacío y error con reintento, roles (`READER`/`ADMIN`, sin módulo → `/forbidden`
  con menú oculto, anónimo → `/login`), axe sin violaciones graves/críticas, 360 px sin
  desbordamiento y sin sesión en web storage.
- **Limitaciones**: solo facturas de electricidad de Iberdrola (`IBERDROLA`/`ELECTRICITY`) y
  documentos de Aqualia con dos facturas (`AQUALIA`/`WATER` y `WASTE`); el total a pagar de Aqualia
  se muestra en ambas facturas del mismo documento; sin OCR (los PDF escaneados no generan factura);
  sin edición, borrado ni importación manual; sin retención propia en esta historia; la contraseña de
  PDF cifrado se configura en el filtro de correo y nunca se rellena en pantalla.

## Scripts

| Comando | Uso |
|---|---|
| `npm start` | Servidor de desarrollo en `0.0.0.0:4200` con proxy al backend local. |
| `npm run build` | Build de desarrollo. |
| `npm run build:prod` | Build de producción con presupuestos. |
| `npm run lint` | ESLint (TypeScript y plantillas Angular, standalone/OnPush, sin `any`). |
| `npm test` | Vitest en modo desarrollo. |
| `npm run test:ci` | Vitest en una pasada con cobertura y umbrales. |
| `npm run verify` | `lint` + `api:check` + `test:ci` + `build:prod`. No ejecuta Playwright, SonarQube, `npm audit` ni OSV (requieren navegador, red o token). |
| `npm run api:generate` | Regenera el cliente tipado desde `docs/api/openapi.json` (`docs/api/openapi.json` es el snapshot canónico; no necesita backend arrancado). |
| `npm run api:check` | Regenera el cliente en un directorio temporal y falla si no coincide fichero a fichero con `src/app/core/api/generated/`; no modifica el árbol. |
| `npm run e2e` | Playwright: humo, sesión, módulos, grupos, usuarios, registros, cuentas y mensajes de correo, filtros de correo, ejecuciones de filtros y accesibilidad dedicada (`e2e/a11y.spec.ts`) en escritorio/móvil con las aserciones axe existentes. |
| `npm run e2e:a11y` | Solo la spec dedicada de accesibilidad (`playwright test e2e/a11y.spec.ts`, axe en todas las pantallas existentes en `desktop-chromium` y `mobile-chromium`). |

## Arquitectura

- `src/app/core/`: servicios e infraestructura transversal (`api/generated`, `csrf`,
  `errors`, `i18n`, `layout`, `menu`, `navigation`, `version`, `auth-session`, `users-pending`).
- `src/app/shared/`: componentes reutilizables (`ui/` y `forms/`) sin lógica de negocio.
- `src/app/features/`: páginas y envoltorios por funcionalidad; rutas con `loadComponent`
  (`features/login`, `features/home`, `features/modules`, `features/groups`, `features/users`,
  `features/logs`, `features/mailbox`, `features/placeholders`, `features/errors`).
- Componentes standalone con `ChangeDetectionStrategy.OnPush`, estado con signals y
  `computed()`, y `provideZonelessChangeDetection()` (sin `zone.js`).
- `features/modules` agrupa `modules-api.service.ts`, `module-system-codes.ts`,
  `modules-list-page.component.ts` y `module-detail-page.component.ts`.
- `features/groups` agrupa `groups-api.service.ts`, `group-tree.ts`, `groups-page.component.ts`,
  `group-tree.component.ts`, `group-detail.component.ts`, `group-users.component.ts` y los
  diálogos de formulario y movimiento.
- `features/users` agrupa `users-api.service.ts`, `user-access.ts`,
  `user-group-select.component.ts`, `users-page.component.ts`, `user-detail-page.component.ts`
  y `approve-user-dialog.component.ts`; `core/users-pending` mantiene el indicador de
  pendientes y el refresco moderado.
- `features/logs` agrupa `logs-query.ts`, `audit-catalog.ts`, `audit-diff.ts`,
  `logs-api.service.ts`, `logs-filters.component.ts`, `logs-page.component.ts` y
  `audit-detail-dialog.component.ts`, con las pruebas unitarias de cada pieza.
- `features/mailbox` agrupa `mailbox-api.service.ts`, `mail-account.ts`, `mail-message.ts`,
  `mail-messages-query.ts`, `mail-accounts-page.component.ts`,
  `mail-account-detail-dialog.component.ts`, `mail-account-form-dialog.component.ts`,
  `mail-messages-page.component.ts`, `mail-message-detail-dialog.component.ts` y sus pruebas;
  `core/navigation` aporta `ExternalNavigator` (navegación externa inyectable con validación de
  URL `https`) y `FileSaverService` (descarga de `Blob` inyectable); `core/errors` añade
  `error-body.ts` para leer cuerpos de error `Blob`/JSON/texto.
- `features/mail-filters` agrupa `mail-filters-api.service.ts`, `mail-filter.ts`,
  `mail-filter-executions.ts`, `mail-filters-page.component.ts`,
  `filter-executions-page.component.ts`, `mail-filter-form-dialog.component.ts`,
  `mail-filter-preview-dialog.component.ts` y sus pruebas; el detalle de las pantallas está en su
  sección correspondiente.
- `/mantenimiento/modulos`, su detalle, `/mantenimiento/grupos`, `/mantenimiento/usuarios` (con
  su detalle), `/mantenimiento/registros`, `/mantenimiento/correo`,
  `/mantenimiento/correo/mensajes`, `/mantenimiento/filtros` y
  `/mantenimiento/filtros/:id/ejecuciones` ya están implementados.
- Los estilos combinan un tema único Material 3 en `src/styles.scss` con Tailwind 4 vía
  `@tailwindcss/postcss`, importando solo `theme.css` y `utilities.css` (sin `preflight`) y
  con `@source` limitado a `src`. El layout usa `min-w-0` y contenedores fluidos para no
  desbordar a 360 px.

## Cliente OpenAPI

El contrato de referencia del frontend es `docs/api/openapi.json`, snapshot canónico OpenAPI 3.1
del backend (obtenido de `/v3/api-docs` con el perfil `local`, `servers` normalizado a
`http://localhost:8080` y formato determinista: UTF-8, JSON indentado y orden de claves estable).
No se edita a mano. `ng-openapi-gen.json` usa ese fichero local como entrada, de modo que la
generación no depende de un backend arrancado, y el cliente tipado se versiona en
`src/app/core/api/generated/` (tampoco se edita a mano).

Regenerar y comprobar el cliente:

```bash
cd frontend
npm run api:generate
npm run api:check
```

`npm run api:check` (incluido en `verify`) regenera el cliente en un directorio temporal con la
misma configuración y plantillas, normaliza finales de línea y compara recursivamente fichero a
fichero con `src/app/core/api/generated/`: falla con código distinto de 0 si falta o sobra algún
fichero o hay cualquier diferencia, informa del diff sin modificar el árbol y limpia el
temporal siempre. Así una diferencia entre `docs/api/openapi.json` y el cliente versionado hace
fallar la verificación.

Cuando cambie el backend, actualiza el snapshot canónico y el cliente: arranca el backend con el
perfil `local` en `http://localhost:8080` (ver arriba y `backend/README.md`), obtén
`/v3/api-docs`, normaliza `servers` a `http://localhost:8080` y formatea en UTF-8 con JSON
indentado y claves ordenadas en `docs/api/openapi.json`; después ejecuta `npm run api:generate`,
revisa el diff de `src/app/core/api/generated/`, ejecuta `npm run verify` y commitea ambos.

`ng-openapi-gen.json` fija la entrada (`../docs/api/openapi.json`), la salida, `module: false` y
las plantillas. `ng-openapi-gen-templates/` corrige tres
limitaciones de la versión 0.50.0 con TypeScript estricto: escribe la ruta de cada operación
en las funciones generadas, evita el identificador reservado `delete` como nombre de función
y exporta los modelos con `export type` (compatible con `isolatedModules`). El código generado
queda excluido de ESLint y de la cobertura, y las llamadas se encapsulan en servicios de
`core/` o `features/` (las componentes no usan `HttpClient` directamente).

## i18n y localización

Transloco usa `es` por defecto y `en` preparado, con doce ficheros por feature en
`public/i18n/{es,en}/{errors,menu,layout,shared,auth,modules,groups,users,logs,mailbox,mail-filters,invoices}.json`.
El `FeatureTranslocoLoader` combina los doce ficheros del idioma activo en un único namespace
(`errors.<CODE>`, `menu.*`, `layout.*`, `shared.*`, `auth.*`, `modules.*`, `groups.*`,
`users.*`, `logs.*`, `mailbox.*`, `mailFilters.*`, `invoices.*`).
`LanguageService`
valida el idioma guardado,
aplica `lang` al documento, cambia el idioma sin recargar y persiste únicamente la
preferencia en `localStorage` (`app-house-lite.language`). `LocalizedDatePipe` y
`LocalizedNumberPipe` usan `Intl.DateTimeFormat`/`Intl.NumberFormat` con el locale del idioma
activo.

Para añadir un idioma:

1. Crea `public/i18n/<codigo>/` con `errors.json`, `menu.json`, `layout.json`,
   `shared.json`, `auth.json`, `modules.json`, `groups.json`, `users.json`, `logs.json`,
   `mailbox.json`, `mail-filters.json` e `invoices.json` con la misma estructura de claves que
   `es`/`en` y todos los códigos de `docs/api/error-codes.md` en `errors.<CODE>`.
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
  `ErrorResponse` por `code` (nunca usa `body.message`); `readErrorBody` (`core/errors/error-body.ts`)
  lee de forma asíncrona cuerpos `string`, objeto o `Blob` (peticiones `responseType: 'blob'`,
  como la descarga de adjuntos), tolerando fallos o JSON inválido: `401` llama a
  `SessionService.handleUnauthorized()` (limpia la sesión en memoria, muestra el aviso de
  caducidad en `/login` y navega; el `401` inicial de `/api/v1/auth/me` no muestra aviso);
  `403`/`404` navegan a `/forbidden`/`/not-found`; `400 VALIDATION_ERROR` aplica
  `fieldErrors[]` a los controles del formulario mediante `ServerFieldErrorsService` y
  `FieldErrorComponent`; `409` y demás `code` muestran el mensaje `errors.<CODE>` salvo los
  listados en `SILENCED_ERROR_CODES` del `HttpContext` (p. ej. `MAIL_ACCOUNT_HAS_DATA` en el
  borrado de cuentas de correo o `ATTACHMENT_DOWNLOAD_TIMEOUT`/`MAIL_ACCOUNT_NOT_AVAILABLE` en
  la descarga de adjuntos), que se relanzan sin aviso para que la pantalla los gestione;
  `OPTIMISTIC_LOCK_CONFLICT` ofrece recargar en `ConfirmDialogComponent` y, si la petición
  trae `OPTIMISTIC_LOCK_RELOAD`, ejecuta ese callback en lugar de recargar la página; en `5xx`,
  si el código decodificado está en `SILENCED_ERROR_CODES` se omite el aviso y se relanza el
  error, y el resto muestra `errors.SERVER_ERROR`; los errores de red muestran
  `errors.NETWORK_ERROR`; un código desconocido cae en `errors.UNKNOWN_CODE`.
- **`GlobalErrorHandler`**: registra solo contexto seguro (sin tokens, cookies, cuerpos ni
  datos personales) y muestra un aviso genérico traducido.
- Los textos visibles salen de las traducciones; la prueba
  `translation-catalog.spec.ts` verifica que todos los códigos de `docs/api/error-codes.md`
  existen en `es` y `en`.

## Pruebas y cobertura

Las unitarias usan el builder `@angular/build:unit-test` con Vitest 4.1.12 y `jsdom`;
`angular.json` fija los umbrales de cobertura V8 en 80 % para statements, branches,
functions y lines sobre `src/app/**`, excluyendo `core/api/generated/**`, configuración y
specs, y los reporters `text`, `html`, `json-summary` y `lcov`. `npm run test:ci` genera
`coverage/app-house-lite-frontend/lcov.info`, que consume SonarQube.
`vitest.config.ts` limita `maxWorkers` a 2 para evitar agotar memoria en contenedores;
puede ajustarse según la máquina.

Las pruebas unitarias de `features/modules` cubren el servicio API, la lista de códigos de
sistema, el listado (carga, estados, idioma y acción) y el detalle (solo lectura, formulario,
validación de cliente, `400` por campo, módulos de sistema, versión, confirmación de
desactivación, conflicto optimista y `AccessService.reload()`), además de la guarda, los
componentes compartidos, las rutas y el menú. Las de `features/groups` cubren
`GroupsApiService` (CSRF y `HttpContext`), `group-tree`, árbol accesible, detalle, usuarios
paginados de servidor, página (roles, raíz, refresco, borrado, conflicto y vista móvil) y
diálogos de alta/edición/movimiento. Las de `features/users` cubren `UsersApiService`
(operaciones, CSRF y `HttpContext`), `user-access`, el selector de grupos, `UsersPageComponent`,
`UserDetailPageComponent` (edición, grupo, matriz, errores, conflicto, autoprotección y
recarga de acceso) y `ApproveUserDialogComponent`; `PendingUsersService` cubre refresco,
temporizador, visibilidad, *single-flight* y errores; `MenuComponent` y `MainLayoutComponent`
cubren el badge y el arranque/parada. Las de `features/logs` cubren `logs-query` (URL,
validaciones, paginación y conversiones de fecha), `audit-catalog`, `audit-diff`,
`logs-api.service` (solo `GET`, sin CSRF), `logs-filters` (formulario, errores, opción
desconocida y plegado móvil), `logs-page` (estado en URL, carga y respuestas obsoletas, estados,
tabla/tarjetas, paginación de servidor, detalle y solo lectura) y `audit-detail-dialog`
(metadatos, diff resaltado, sin valores y cierre). Las de `features/mailbox` cubren
`MailboxApiService` (paginación de cuentas visibles, filtros, CSRF, `HttpContext` y cuerpos con
`email`/`description`), `mail-account.ts` (descripción normalizada y `hasPreviousConnection` por
`connectedAt`), `mail-message.ts`, `mail-messages-query.ts`, `ExternalNavigator`, `FileSaverService`,
`error-body.ts`, `MailAccountsPageComponent`, `MailAccountFormDialogComponent`,
`MailAccountDetailDialogComponent`, `MailMessagesPageComponent` y
`MailMessageDetailDialogComponent`, además del token `SILENCED_ERROR_CODES` y los cuerpos `Blob`
en `error.interceptor.spec.ts`. Las de `features/mail-filters` cubren `MailFiltersApiService`,
`mail-filter.ts` (normalización, criterios y validaciones, regex inválida/larga, periodicidad y
límites con fallback, histórico y URL de ejecuciones), `mail-filter-executions.ts`
(normalización de ejecuciones/runs, estados, disparadores, resultados, tonos y helpers),
`MailFiltersPageComponent`, `FilterExecutionsPageComponent` (resumen, pestañas, filtro y
paginación, tabla/tarjetas, roles, confirmaciones, acciones con CSRF, `409`, refresco manual y
auto-refresco con temporizadores falsos y destrucción), `MailFilterFormDialogComponent` y
`MailFilterPreviewDialogComponent` (incluida la contraseña de procesador: introducir, indicar
estado, sustituir, eliminar y conflicto), además de las rutas, el menú y los catálogos de i18n.
Las de `features/invoices` cubren `invoice.ts` (normalización, agrupación de líneas, claves i18n y
helpers), `InvoicesApiService` (`list`/`get` con contexto), `InvoicesPageComponent` (filtros,
validación de rango, paginación, estados, tabla/tarjetas y navegación) e
`InvoiceDetailPageComponent` (cabecera, líneas agrupadas, 404, error y reintento).
`translation-catalog.spec.ts` incluye los doce ficheros
(`groups.json`, `users.json`, `logs.json`, `mailbox.json`, `mail-filters.json` e
`invoices.json`), comprueba las nuevas claves de mensajes y los estados de adjunto en `es`/`en` y
verifica que todos los códigos de `docs/api/audit-actions.md` están en `AUDIT_ACTIONS` y
traducidos en `es` y `en`.

```bash
cd frontend
npm run lint
npm run test:ci        # una pasada con cobertura (incluye lcov) y umbrales
npm run api:check      # cliente generado coherente con docs/api/openapi.json
npm run verify         # lint + api:check + test:ci + build:prod
```

`verify` no incluye Playwright, SonarQube, `npm audit` ni OSV. Para las pruebas end-to-end:

```bash
cd frontend
npx playwright install chromium   # una vez por máquina; ver nota de ruta de navegadores
npm run e2e
npm run e2e:a11y
```

Si el directorio por defecto de navegadores de Playwright no es escribible, indica una ruta
escribible con `PLAYWRIGHT_BROWSERS_PATH` al instalar y al ejecutar las pruebas.

`playwright.config.ts` define dos proyectos: `desktop-chromium` (1280×800) y
`mobile-chromium` (360×800, móvil y táctil), con `webServer` que arranca `npm start` en
`http://localhost:4200` (reutiliza uno existente fuera de CI). `e2e/fixtures.ts` comparte el
usuario y los módulos simulados y las comprobaciones de almacenamiento web y desbordamiento.
`e2e/smoke.spec.ts` intercepta `GET /api/v1/auth/me`, `GET /api/v1/me/modules` y las lecturas
de usuarios/grupos con `page.route` simulando sesión y los seis módulos activos con rol;
comprueba el arranque, el menú permanente en escritorio, el panel deslizante en móvil (cierre
al elegir una entrada y navegación a `/mantenimiento/usuarios`), la ausencia de scroll
horizontal a 360 px y que axe no reporta violaciones graves ni críticas.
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
`e2e/users.spec.ts` simula `GET /api/v1/auth/me`, `GET /api/v1/me/modules`, `GET
/api/v1/ping`, `GET /api/v1/groups/tree`, las operaciones de `/api/v1/users` (listado paginado
y pendientes primero, `pending-count`, detalle, `PATCH`/`PUT` con `version`, roles y
transiciones) con estado y cookie `XSRF-TOKEN`: guarda y entrada de menú, badge accesible y su
actualización al aprobar/rechazar/reabrir, listado con filtros y paginación de servidor, último
acceso y «Nunca», tarjetas en móvil, `READER` en solo lectura, detalle con edición de nombre y
grupo, matriz con tope de `me/modules` y módulo ausente, `ROLE_EXCEEDS_OWN`,
`SELF_ROLE_REDUCTION_FORBIDDEN`, `LAST_ADMIN_PROTECTED`, aprobación con botón deshabilitado sin
grupo y roles opcionales, rechazo, reapertura con aviso, deshabilitación y rehabilitación,
transiciones inválidas, conflicto con recarga y reintento, actualización sin recargar página,
`404` a `/not-found`, sin desbordamiento horizontal a 360 px y axe/teclado en
`desktop-chromium` y `mobile-chromium`.
`e2e/mailbox.spec.ts` simula `GET /api/v1/auth/me`, `GET /api/v1/me/modules`,
`GET /api/v1/groups/tree` y las operaciones de `/api/v1/mailbox/accounts` (listado paginado,
detalle, `POST`, `PUT` con `version`, `DELETE` con `MAIL_ACCOUNT_HAS_DATA` y `authorize`) con
cookie `XSRF-TOKEN` e intercepta `https://accounts.google.com/**` con `page.route` para devolver
la redirección local al callback (`result`/`account`) sin red externa: menú y listado en tabla o
tarjetas, aviso permanente de 7 días, alta con validación, nombre, correo, descripción y selector
de grupo visible, `400` por campo (`email`/`description`) conservando valores, `409
MAIL_ACCOUNT_EMAIL_DUPLICATED` con el diálogo abierto, detalle con correo, descripción, grupo y
estado, conexión correcta con resultado y URL limpia, consentimiento denegado, error con causa,
email duplicado y desajuste explicados tras el callback, `ERROR` con motivo/fecha y «Reconectar»,
edición con correo no editable, `version` y conflicto optimista con recarga que conserva valores,
borrado con confirmación y borrado con datos ofreciendo deshabilitar más aviso si ya está
deshabilitada, `READER` en solo lectura con enlace a correos, sin rol en `mailbox` redirigido a
`/forbidden` y menú oculto, `404` a `/not-found`, sin desbordamiento horizontal a 360 px, sin
campos de contraseña/token y axe/teclado (foco visible en diálogos) en ambos proyectos.
`e2e/mail-messages.spec.ts` simula `GET /api/v1/auth/me`, `GET /api/v1/me/modules` (`ADMIN`,
`READER` y `NO_ACCESS`), `GET /api/v1/mailbox/accounts*`, `GET /api/v1/mailbox/accounts/{id}/messages`
con filtros y paginación, `sync-state`, `POST sync`, `GET /api/v1/mailbox/messages/{id}`,
`POST /api/v1/mailbox/attachments/{id}/download` con cookie `XSRF-TOKEN`: entrada desde el enlace
de cuentas, selector y panel de sincronización, filtros y URL canónica con recarga, paginación de
servidor y cambio de cuenta conservando filtros, detalle con estados de adjunto sin `snippet`,
`partId` ni `sha256`, descarga y entrega del fichero para estados presentes y
`NOT_DOWNLOADED`/`PURGED` con progreso y refresco, timeout `504` y
`MAIL_ACCOUNT_NOT_AVAILABLE` `409` con reintento, sincronización manual `ADMIN` con
`SYNC_IN_PROGRESS` explicado, `READER` sin botón de sincronizar, `404` a `/not-found`, tarjetas y
filtros plegables sin desbordamiento a 360 px, axe sin violaciones graves/críticas, foco visible
y ausencia de datos de sesión en web storage en ambos proyectos.
`e2e/logs.spec.ts` simula `GET /api/v1/auth/me`, `GET /api/v1/me/modules`,
`GET /api/v1/users/pending-count`, `GET /api/v1/access-logs` y `GET /api/v1/audit-logs` con
`page.route`: menú «Registros» y navegación a `/mantenimiento/registros`, pestañas y textos
traducidos, «Accesos» en orden descendente con fecha/hora localizada, email, tipo traducido, IP
y user agent, «Auditoría» con actor, acciones traducidas (incluidas las de correo), entidad e id
y código desconocido tal cual en estilo neutro, filtros `type`/`action`, `userId` y rango
`from`/`to` reflejados en la URL y en la petición y restaurados al recargar, validación de
entrada y rango, paginación de servidor (página y tamaño) con URL y petición, detalle de
auditoría con anterior/nuevo y resaltado de cambios, tarjetas y filtros plegables sin scroll
horizontal a 360 px, `access-logs` `NO_ACCESS` → `/forbidden`, respuestas `404` → `/not-found`,
axe sin violaciones graves/críticas en listas y detalle y comprobación de solo lectura (sin
peticiones de escritura) y sin secretos en ambos proyectos.
`e2e/mail-filters-executions.spec.ts` simula `GET /api/v1/auth/me`, `GET /api/v1/me/modules`
(`ADMIN`, `READER` y `NO_ACCESS`), `/api/v1/mail-filters*` (listado, detalle, resumen,
ejecuciones con filtro `status` y paginación, histórico, `POST run`, `POST reprocess` con `all` y
`POST executions/{messageId}/reprocess`) con estado y cookie `XSRF-TOKEN`: navegación desde el
listado, resumen y contadores, filtro por estado, tarjetas en móvil, error completo, histórico
perezoso con fin vacío en curso, ejecución manual con confirmación y estado «en curso»,
reproceso de errores/todos y por correo con confirmación y CSRF, `409 FILTER_RUN_IN_PROGRESS`
explicado y con refresco del resumen, `READER` sin acciones de escritura, sin rol → `/forbidden`,
`404` → `/not-found`, sin desbordamiento horizontal a 360 px, axe sin violaciones graves/críticas
y foco visible con teclado en `desktop-chromium` y `mobile-chromium`.
`e2e/a11y.spec.ts` es la comprobación dedicada y documentada de accesibilidad: con mocks
deterministas de la API vía `page.route` (sin red externa; las peticiones fuera de
`localhost:4200` se abortan) recorre login, home, 403, 404, listado y detalle de módulos,
grupos, listado y detalle de usuarios, registros (accesos y auditoría), cuentas de correo,
mensajes de correo, filtros de correo y ejecuciones de filtros. En cada pantalla ejecuta
`AxeBuilder` y exige 0 violaciones con impacto `serious` o `critical` en `desktop-chromium` y
`mobile-chromium`. `npm run e2e:a11y` ejecuta solo esa spec y `npm run e2e` sigue ejecutando
toda la suite, incluidas las aserciones axe ya existentes en los demás specs. No se rebaja el
umbral ni se excluyen reglas de axe sin justificación registrada; si aparece una violación se
corrige el defecto de accesibilidad (semántica, roles, etiquetas, foco o contraste) sin
cambios funcionales y se añaden o ajustan pruebas.
El contenedor actual dispone de los navegadores Playwright en `/opt/pw-browsers` (Chromium
revisión 1260), compatibles con la versión fijada `@playwright/test` 1.66.1: `npm run e2e`
ejecuta la suite versionada contra ellos sin instalar navegadores ni cambiar
`PLAYWRIGHT_BROWSERS_PATH`. En otra máquina, `npx playwright install chromium` instala el
navegador de la versión fijada.
Los artefactos de test/cobertura/Playwright están ignorados por git.

## SonarQube

La configuración del proyecto `app-house-lite-frontend` está versionada en
`frontend/sonar-project.properties` (sin `sonar.token` ni credenciales): fuentes `src`, tests
`src,e2e`, inclusiones de test `src/**/*.spec.ts,e2e/**/*.spec.ts`, exclusiones
`**/node_modules/**,dist/**,coverage/**,src/app/core/api/generated/**,ng-openapi-gen-templates/**,public/**`,
cobertura `coverage/app-house-lite-frontend/lcov.info` y codificación UTF-8. No se usa
`sonar.exclusions` para ocultar código de aplicación.

El análisis se ejecuta desde `frontend/`, después de generar el informe lcov con el token en
la variable de entorno `SONAR_TOKEN` (nunca en ficheros ni en la salida de los comandos):

```bash
cd frontend
npm run test:ci
sonar-scanner \
  -Dsonar.host.url=http://sonarqube:9000 \
  -Dsonar.token="$SONAR_TOKEN" \
  -Dsonar.working.directory=/tmp/sonar-scanner-work
```

`-Dsonar.working.directory` apunta fuera del repositorio; si se omite, `.scannerwork/` está
ignorado por git. El Quality Gate debe pasar con `new_coverage >= 80 %` y sin violaciones
nuevas; la evidencia (medidas, QG e issues) se registra en el REPORT de la historia. Si el
análisis detecta issues en el código nuevo, se corrigen en `dev`.

## Escaneo de dependencias

Los escaneos de seguridad de dependencias no se incluyen en `npm run verify` porque requieren
red o consulta externa; se ejecutan en `dev`/`verify` y su salida se registra en el REPORT:

```bash
cd frontend
npm audit --audit-level=high
cd ..
python3 scripts/osv-check-npm.py frontend/package-lock.json
```

- `npm audit --audit-level=high` debe devolver 0 vulnerabilidades de nivel alto o superior.
- `scripts/osv-check-npm.py` (Python 3, solo biblioteca estándar) envía a
  `POST https://api.osv.dev/v1/querybatch` los paquetes únicos `(nombre, versión)` de
  `frontend/package-lock.json` (lockfileVersion 3, paquetes con ámbito y anidados) con una
  primera consulta de control positiva `org.apache.logging.log4j:log4j-core` `2.14.1`
  (Maven). Sale con 0 solo si el control devuelve avisos y hay 0 avisos en el lockfile; con 2
  si el control no devuelve avisos (consulta no fiable) y con 3 si hay avisos. Nunca imprime
  variables de entorno ni secretos.
- No hay excepciones justificadas abiertas: el lockfile actual no tiene vulnerabilidades
  altas/críticas en `npm audit` ni avisos en OSV. Si en el futuro una vulnerabilidad no tiene
  versión corregida compatible con Angular 21.2.x, Material/CDK 21, Tailwind 4, Vitest 4.1.12 y
  Playwright 1.66.1, se registra como excepción justificada (paquete, versión, ID OSV/CVE,
  motivo, impacto, mitigación y acción planificada) en este README y en el REPORT.

Para actualizar dependencias de forma segura se mantienen las líneas compatibles indicadas
(parches/compatibles y `overrides` para transitivas si hace falta, sin introducir dependencias
nuevas ni `npm install` sin lockfile): consulta versiones disponibles, actualiza
`package.json`/`package-lock.json` y ejecuta `npm ci`, `npm run verify`, `npm run e2e`,
`npm audit --audit-level=high` y `python3 scripts/osv-check-npm.py frontend/package-lock.json`
antes de commitear.

## Despliegue

El frontend se despliega como imagen de Nginx sin privilegios que sirve el build de producción de
Angular y reenvía la API al backend en el mismo origen (HIST-034). La guía completa de operación
(origen público, proxy TLS externo, URIs de Google Cloud, copias y recuperación) está en
[`docs/operations/despliegue.md`](../docs/operations/despliegue.md).

- **Dockerfile multi-stage** (`frontend/Dockerfile`): la etapa de build usa
  `node:22.24.0-alpine` (tag + digest) con `npm ci` y `npm run build:prod` (salida por defecto
  `dist/app-house-lite-frontend/browser`, `outputHashing: all`); la etapa de runtime usa
  `nginx/nginx-unprivileged:1.30.9-alpine` (tag + digest), ejecuta como usuario no root `101`,
  escucha en `8080` y copia la salida del build a `/usr/share/nginx/html`, la configuración
  `nginx/default.conf` y las cabeceras de seguridad `nginx/security-headers.conf` (snippet
  `/etc/nginx/snippets/`). `frontend/.dockerignore` excluye `.env`, `*.env`, `.env.*`,
  `node_modules`, `dist`, `.angular`, `coverage`, los artefactos de Playwright y `.scannerwork`,
  de modo que ningún secreto ni salida local entra en la imagen.
- **Compose**: la imagen es `app-house-frontend:${APP_FRONTEND_IMAGE_TAG:-0.1.0}`; es el único
  servicio con puerto publicado (`${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080`) y
  depende de `backend` en estado `healthy`. Backend y PostgreSQL no publican puertos y solo se
  resuelven por nombre en la red interna.
- **Mismo origen**: Nginx sirve el SPA con fallback `try_files $uri $uri/ /index.html`, de modo
  que las rutas del cliente (`/login`, `/modules`, …) devuelven `index.html`. Reenvía a
  `http://backend:8080` `/api/`, `/oauth2/`, `/login/oauth2/` y `/logout` conservando `Host`,
  `X-Real-IP`, `X-Forwarded-For` y `X-Forwarded-Proto/Host/Port` (respeta los de un proxy TLS
  externo y, si no vienen, usa los del propio salto), con `proxy_redirect off`. `GET /healthz`
  devuelve `200` para el health check del contenedor.
- **Cabeceras y caché**: todas las respuestas llevan `Content-Security-Policy` (sin scripts inline
  ni `unsafe-eval`; `style-src 'unsafe-inline'` solo para estilos dinámicos de Angular Material),
  `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`,
  `X-Frame-Options: DENY` y `frame-ancestors 'none'`; `Strict-Transport-Security` solo cuando el
  protocolo efectivo es `https`. `index.html` se sirve con `Cache-Control: no-store` y los
  ficheros con hash en el nombre con `Cache-Control: public, max-age=31536000, immutable`.
- **Límites**: `client_max_body_size 26m` y tiempos de proxy 5 s/35 s, coherentes con
  `APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES` y `APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT` del
  backend; si se elevan esos valores hay que ajustar Nginx.
- **Build y arranque**: desde la raíz del repositorio, `docker compose build`,
  `docker compose up -d --wait`, `docker compose ps` y
  `python3 scripts/smoke-compose.py --base-url http://127.0.0.1:8082`. Para desarrollo local sin
  Docker sigue valiendo `npm start` con `proxy.conf.json`.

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
- `sonar-project.properties`, los scripts, el README y `docs/api/openapi.json` no contienen
  secretos ni tokens. La única credencial de calidad es `SONAR_TOKEN`, que se pasa por variable
  de entorno y nunca se imprime ni se escribe en el repositorio. Para revisar el árbol y la
  documentación: `python3 scripts/secret-scan.py --include-docs` desde la raíz.
