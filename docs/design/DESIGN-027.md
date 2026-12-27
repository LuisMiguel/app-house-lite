# DESIGN-027

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | La pantalla `/mantenimiento/grupos` en `frontend/` con árbol Material accesible, detalle y usuarios paginados, alta/edición/movimiento/borrado solo para `ADMIN`, vista móvil árbol→detalle separada, i18n y pruebas unitarias y Playwright. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Solo `frontend/`: nueva feature `features/groups`, ruta guardada y menú a `/mantenimiento/grupos`, i18n `groups.json` (es/en), pruebas unitarias y `e2e/groups.spec.ts`, README. Consume la API `/api/v1/groups` ya implementada en HIST-013; sin cambios de backend, OpenAPI, datos, dependencias ni despliegue. |
| **Riesgos que aceptas** | RSK-173 (Media): colisión de nombre `GroupResponse` en OpenAPI (auth/grupos); el detalle se toma del árbol `GroupTreeNodeResponse` y no de campos ausentes en `GroupResponse`. RSK-174 (Media): no hay endpoint de hijos por nodo; se carga el árbol completo. RSK-175 (Media): accesibilidad/teclado del árbol dependen de la API Material 21 (`childrenAccessor`/`levelAccessor`, expansión controlada). RSK-176 (Media): conservar selección/expansión al refrescar y en móvil. RSK-177 (Media): Playwright/Chromium puede no estar disponible en el contenedor. RSK-178 y RSK-179 (Baja): padre del raíz visible fuera del árbol y raíz visible no global. |
| **Te señalo** | Sin ADR: no hay decisión arquitectónica nueva; se reutilizan ADR-015, ADR-025 y ADR-026. No se fijan ni cambian dependencias, versiones ni imágenes (no aplica consulta OSV); se revisó la API de `mat-tree` 21 con Context7. Sin excepciones a estándares previstas. Orden estándar de etapas sin desviaciones. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | La persona que aprueba · 2026-12-27 · Aprobado |

## Metadatos (L)

Origen: `docs/backlog/HIST-027.md` · Loop: Feature · Modo: Completo · PR: pendiente (se abre tras el primer commit de `dev`) · ADR: ninguno · Fecha: 2026-12-27

## Alcance (L)

Incluido: pantalla `/mantenimiento/grupos` con árbol jerárquico (`mat-tree`, accesible y con teclado), detalle del grupo seleccionado, listado paginado de usuarios del grupo, alta de hijo, edición con `version`, movimiento con diálogo de destinos y validación backend, borrado con confirmación, reglas de `READER`/`ADMIN`, vista móvil con árbol y detalle en vistas separadas, estados de carga/error/vacío, traducción completa, pruebas unitarias y Playwright (escritorio y móvil), README.
Excluido: gestión de usuarios (HIST-028), arrastrar y soltar, cambios en el backend/OpenAPI/error-codes, en el modelo de datos, dependencias o ficheros de despliegue.

## Situación actual · Análisis (L)

- **Dependencias implantadas:** HIST-013 ya expone los ocho endpoints `/api/v1/groups` (árbol, alta, consulta, edición, movimiento, borrado y usuarios paginados), con autorización provisional por rol `READER`/`ADMIN` y subárbol visible, `version` obligatoria en edición y movimiento, y códigos `GROUP_*` 409 documentados y traducidos en `public/i18n/{es,en}/errors.json` (DESIGN-013, ADR-015). HIST-024 dejó el scaffold Angular 21 standalone/zoneless, el cliente OpenAPI generado, el interceptor de errores centralizado (400 `fieldErrors` por control, 409 con aviso, `OPTIMISTIC_LOCK_CONFLICT` con recarga), CSRF, `AccessService`, `EditVersionService`, diálogo de confirmación, estados y `DataTableComponent` (DESIGN-024, ADR-025). HIST-025 añadió sesión, `authGuard` y `moduleAccessGuard` (DESIGN-025, ADR-026).
- **Rutas y menú actuales:** `MENU_CONFIG.groups` apunta a `/groups`, que es un placeholder; `app.routes.ts` no tiene ruta de grupos con guarda. `app.routes.spec.ts` y `menu.service.spec.ts` fijan ese estado y se actualizarán.
- **Contrato OpenAPI y cliente:** `GroupsService` generado contiene `tree`, `create2`, `get3`, `update3`, `move`, `delete2`, `list2` y `users`. `GroupTreeNodeResponse` incluye `id`, `name`, `description`, `parentId`, `createdAt`, `version` y `children`. Existe una colisión de nombres en OpenAPI entre `auth.api.dto.GroupResponse` (id, name, version) y `groups.api.dto.GroupResponse` (con description, parentId y createdAt); el modelo generado `GroupResponse` solo expone id/name/version. Por eso el detalle se deriva del nodo del árbol y `GroupResponse` solo se usa para `version`/`id`.
- **Backend:** `GET /api/v1/groups/tree` devuelve el subárbol visible completo como árbol anidado; no existe endpoint de hijos por nodo. `GET /api/v1/groups/{id}/users` pagina en servidor por `id` (parámetros `page >= 0`, `1 <= size <= 100`, defecto `page=0`, `size=20`). La raíz protegida por backend es la de `parentId == null`; en el árbol visible la raíz es el nodo de nivel 0 (normalmente el grupo del actor) y puede tener un `parentId` fuera del subárbol visible.
- **UI reutilizable:** `DataTableComponent` pagina en cliente, no en servidor; para usuarios de grupo hace falta un listado paginado contra API. `ConfirmDialogService`, `NotificationService`, interceptores y `LocalizedDatePipe` se reutilizan sin cambios. Los iconos SVG propios se registran en `AppIconsService`.
- **Definition of Ready:** origen, alcance, 12 criterios de aceptación, prioridad Alta y dependencias HIST-013/024/025 implantadas. Cumple.

## Solución (Completo)

### 1. Rutas, menú, guarda e i18n

- `app.routes.ts`: dentro de `mantenimiento`, añadir hija `grupos` (`pathMatch: 'full'`, `canActivate: [moduleAccessGuard('groups')]`, `loadComponent` lazy a `GroupsPageComponent`). Retirar el placeholder `/groups`; `MENU_CONFIG.groups.route` pasa a `/mantenimiento/grupos`. El menú ya filtra por `AccessService.canRead('groups')` y la guarda redirige a `/forbidden` sin rol; backend sigue siendo la validación definitiva.
- i18n: crear `public/i18n/{es,en}/groups.json` con todos los textos visibles y `aria-label` (títulos, acciones, árbol, detalle, usuarios, paginación, formularios, diálogos, confirmaciones, estados, estados de usuario y etiquetas de padre), con la misma estructura en ambos idiomas; registrar `groups` en `FeatureTranslocoLoader.FEATURE_TRANSLATION_FILES` y ampliar `translation-catalog.spec.ts` (`FEATURES` y claves esperadas). Los códigos `GROUP_*` ya están en `errors.json`; no se cambian.
- Añadir a `AppIconsService` los iconos SVG que use la feature (p. ej. chevron para desplegar); sin fuentes externas ni assets nuevos.

### 2. Acceso a API y utilidades de árbol (`features/groups`)

- `GroupsApiService` (root, encapsula `GroupsService` generado, sin `HttpClient` en componentes): `tree()`, `create(body)`, `update(id, body)`, `move(id, body)`, `remove(id)`, `users(id, page, size)` y `getVersion(id)` (usa `GET /api/v1/groups/{id}` solo para leer `version`). En `POST`/`PUT`/`DELETE` resuelve el token CSRF con `CsrfTokenService` (`getToken()` o un único `refresh()` por `GET /api/v1/ping`), envía `X-XSRF-TOKEN` y propaga `HttpContext` para errores/recarga.
- `group-tree.ts` (funciones puras tipadas, sin `any`): normaliza `GroupTreeNodeResponse[]` a un modelo con campos obligatorios (`id`, `name`, `description`, `parentId`, `createdAt`, `version`, `children`), tolera nulos/ausentes y descarta nodos sin id; calcula `collectIds`, `findNode`, `findParent`, `descendantIds` (incluido el propio nodo), `isRoot` (nivel 0 del árbol visible), `ancestorIds` y `reconcile` (conserva ids expandidos/seleccionados válidos tras un refresco).
- El detalle y el árbol se alimentan de `GroupTreeNodeResponse` (contrato completo y sin colisión); tras cada mutación se recarga `GET /api/v1/groups/tree` y se reconcilian selección y nodos expandidos. No se usa `GET /groups` (lista plana) ni se leen campos ausentes de `GroupResponse`.

### 3. Pantalla, árbol accesible y detalle responsive

- `GroupsPageComponent` (smart, OnPush, signals): carga el árbol al iniciar; expande inicialmente la raíz (nivel 0) y no selecciona ningún grupo; muestra estados compartidos de carga/error con reintento. Mantiene `tree`, `selectedId`, `expandedIds`, `mobileView: 'tree' | 'detail'` y la versión de cada nodo en `EditVersionService` con clave `group:<id>`.
- `GroupTreeComponent` (presentacional reutilizado por pantalla y diálogo de mover): `mat-tree` con `mat-nested-tree-node`, `childrenAccessor` y `levelAccessor` de Material 21; expansión controlada con `[isExpanded]`/`(expandedChange)` y estado del padre; `matTreeNodeToggle` en botón con `aria-label` traducido; selección con `(click)` y `(activation)` (teclado) y `aria-selected`; `typeaheadLabel` con el nombre; soporta `disabledIds` (`[isDisabled]`, no seleccionable) para el diálogo de mover; sin drag&drop. Nodos con `min-w-0`, texto truncable/envolvible y sangría accesible.
- `GroupDetailComponent` (presentacional): muestra nombre, descripción, fecha de creación con `LocalizedDatePipe`, padre (nombre del nodo padre si está en el árbol; «sin grupo padre» si no hay `parentId`; «fuera de tu ámbito» si no está en el árbol visible) y acciones `Nuevo subgrupo`, `Editar`, `Mover`, `Eliminar` solo si `AccessService.canWrite('groups')`. `Eliminar` y `Mover` se ocultan en la raíz visible (nivel 0); `Editar` y `Nuevo subgrupo` se mantienen. `READER` no ve acciones de escritura.
- `GroupUsersComponent` (presentacional con carga propia): al cambiar el grupo seleccionado vuelve a página 0 y solicita `GET /api/v1/groups/{id}/users?page=&size=`; tabla Material con paginador de servidor (`length=totalElements`, `pageIndex`, `pageSize`, defecto 20 y opciones 10/20/50) y tarjetas por debajo de `md`; columnas Email, Nombre (firstName + lastName) y Estado traducido (`PENDING`, `APPROVED`, `REJECTED`, `DISABLED`, desconocido); estados de carga, vacío, error y reintento. Un 404 lo lleva el interceptor a `/not-found` (CA10).
- Responsive: en escritorio (`ViewportService.isDesktop()`) dos paneles (árbol lateral y detalle); sin selección muestra indicación traducible. En móvil el árbol ocupa la pantalla y al seleccionar se muestra solo la vista de detalle con botón «Volver al árbol»; al volver se conservan selección y nodos expandidos porque el estado vive en la página. Sin scroll horizontal a 360 px.
- Tras crear/editar/mover/eliminar se recarga el árbol sin recargar la página: se mantiene la selección (en borrado se selecciona el padre si sigue existiendo; si no, se limpia), se conservan los nodos expandidos y se expanden los ancestros necesarios para que el nodo afectado siga visible. En móvil tras borrar el grupo seleccionado se vuelve al árbol.

### 4. Operaciones `ADMIN` y manejo de conflictos

- `GroupFormDialogComponent` (diálogo Material, Reactive Forms, reutilizado para alta y edición): nombre obligatorio no blanco (máx. 120) y descripción opcional (máx. 500), validación cliente con `FieldErrorComponent`; alta bajo el grupo seleccionado (`parentId`) y edición del grupo con su `version` vía `EditVersionService`. Envía `FIELD_ERRORS_CONTROL` para que un `400 VALIDATION_ERROR` se marque en el campo; `GROUP_NAME_DUPLICATED` se muestra con el mensaje traducido claro de `errors.GROUP_NAME_DUPLICATED` mediante el interceptor central sin exponer `message` del backend. En éxito devuelve el grupo guardado y la página recarga el árbol.
- Edición: ante `409 OPTIMISTIC_LOCK_CONFLICT` el interceptor abre la confirmación de recarga; el callback de `OPTIMISTIC_LOCK_RELOAD` consulta `GET /api/v1/groups/{id}` para actualizar solo la `version` y `EditVersionService`, conserva los valores escritos y permite reintentar. No se llama a `window.location.reload`.
- `MoveGroupDialogComponent`: recibe el árbol visible y el grupo objetivo; muestra el árbol de destinos con `GroupTreeComponent`, con el propio grupo y todos sus descendientes en `disabledIds` (deshabilitados, no seleccionables) y resto de nodos expandidos para elegir. No preselecciona destino; confirma deshabilitado hasta elegir uno válido y envía `PUT /api/v1/groups/{id}/parent` con `parentId` y `version`. El backend es la validación definitiva: `GROUP_CYCLE`, `GROUP_MOVE_OUT_OF_SCOPE` y `GROUP_NAME_DUPLICATED` se muestran traducidos por el interceptor; ante `OPTIMISTIC_LOCK_CONFLICT` la recarga vuelve a pedir el árbol y la versión del grupo, recalcula deshabilitados y permite reintentar sin cerrar el diálogo.
- Eliminar: solo para `ADMIN` y grupos no raíz; `ConfirmDialogService` pide confirmación (tono `warn`, textos traducidos) y envía `DELETE /api/v1/groups/{id}`. `GROUP_HAS_CHILDREN`, `GROUP_HAS_USERS` y `GROUP_ROOT_PROTECTED` se explican con sus mensajes traducidos existentes; no se ocultan ni se sustituyen por validaciones locales.
- Los diálogos de formulario y movimiento se cierran sin resultado cuando el error provoca navegación global (401, 403 distinto de `CSRF_TOKEN_INVALID` o 404) para que se vea la pantalla uniforme de login/403/404; en el resto de errores permanecen abiertos con el aviso central y permiten reintentar. Un 404 en carga de árbol/usuarios o en cualquier mutación lleva a `/not-found` (CA10).

### 5. Pruebas

- **Unitarias (Vitest)**: `GroupsApiService` (métodos, cabecera CSRF con cookie y con refresco `ping`, propagación de `HttpContext`, propagación de errores); `group-tree` (normalización, descendientes, raíz, padre, reconciliación); `GroupTreeComponent` (render anidado, expandir/colapsar controlado, selección por clic y `activation` de teclado, `aria-selected`/expandido, `disabledIds` ignorados, `aria-label`); `GroupsPageComponent` (carga, expansión inicial, selección, estados, vista móvil árbol/detalle y volver conservando estado, `READER` sin acciones, `ADMIN`, raíz sin mover/eliminar, refresco tras mutaciones conservando selección/expansión, borrado con selección del padre, 404 y conflictos); diálogos de alta/edición/mover (validaciones, campos obligatorios y máximos, 400 por campo, `GROUP_NAME_DUPLICATED`, `version` enviada y actualizada, `disabledIds` propios y descendientes, confirmación deshabilitada sin destino, cancelación, conflicto con recarga, cierre en errores que navegan); `GroupUsersComponent` (paginación de servidor, cambio de grupo reinicia página, estados vacío/error/carga, traducción de estados, móvil/escritorio); `GroupDetailComponent`.
- Actualizar `app.routes.spec.ts` (ruta `mantenimiento/grupos` lazy y guardada, redirección a `/forbidden` sin rol, render autorizado, retirar el placeholder `/groups`), `menu.service.spec.ts` (ruta `/mantenimiento/grupos`) y `translation-catalog.spec.ts`.
- Cobertura ≥ 80 % del código nuevo/modificado; `npm run verify` (lint + tests con cobertura + build de producción) debe pasar (CA1, CA12).
- **Playwright `e2e/groups.spec.ts`** en `desktop-chromium` y `mobile-chromium` con API simulada (`/auth/me`, `/me/modules` con `ADMIN` y `READER`/`NO_ACCESS`, `/api/v1/groups/tree` de tres niveles, `/api/v1/groups/{id}/users` paginado, mutaciones con estado y CSRF cookie `XSRF-TOKEN`): navegación desde el menú, árbol expandible y selección con detalle y usuarios paginados; alta de hijo, edición con `version`, movimiento con destinos propios/descendientes deshabilitados; `GROUP_CYCLE` rechazado; `GROUP_HAS_CHILDREN`/`GROUP_HAS_USERS` en borrado rechazado; `OPTIMISTIC_LOCK_CONFLICT` con recarga y reintento; `READER` solo consulta y sin botones de escritura; raíz sin mover/eliminar; 404 fuera de alcance a `/not-found`; actualización del árbol sin recargar página conservando selección y nodos expandidos; vista móvil árbol→detalle con botón volver; sin desbordamiento horizontal a 360 px; axe sin violaciones graves/críticas y navegación/activación por teclado en el árbol.

### 6. Documentación

- `frontend/README.md`: nueva ruta y entrada de menú, arquitectura de `features/groups`, árbol Material accesible con carga completa (sin endpoint de hijos), detalle derivado del árbol, reglas `READER`/`ADMIN` y raíz, paginación de usuarios, `version`/conflicto y recarga, manejo de 404, i18n con séptimo fichero `groups.json` y pruebas unitarias/e2e.
- Sin cambios en `backend/README.md`, OpenAPI ni `docs/api/error-codes.md` (no hay cambios de API).

### 7. Orden de etapas

El orden estándar encaja: `dev` (tandas 1 y 2) → `devops` (Feature siempre; no cambia config/Docker/dependencias, verifica artefactos existentes en `dind` y mide versiones de imagen, salud, tamaños, arranque y 0 secretos) → `verify` → `review` → G2. Sin desviaciones ni ADR nuevo.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `frontend/src/app/features/groups/**` | Nueva feature: `groups-api.service.ts`, `group-tree.ts`, `groups-page.component.ts`, `group-tree.component.ts`, `group-detail.component.ts`, `group-users.component.ts`, diálogos de formulario y movimiento, y sus `*.spec.ts`. |
| `frontend/src/app/app.routes.ts` | Ruta hija `mantenimiento/grupos` lazy con `moduleAccessGuard('groups')`; se retira el placeholder `/groups`. |
| `frontend/src/app/core/menu/menu-config.ts` | `groups.route` pasa a `/mantenimiento/grupos`. |
| `frontend/src/app/core/i18n/feature-transloco-loader.ts`, `frontend/public/i18n/{es,en}/groups.json` | Registro del nuevo fichero de traducciones y textos de la feature. |
| `frontend/src/app/core/icons/app-icons.service.ts` | Iconos SVG necesarios para el árbol (p. ej. chevron). |
| `frontend/README.md` | Documentación de la pantalla, reglas, pruebas e i18n. |
| Pruebas existentes y nuevas | `app.routes.spec.ts`, `menu.service.spec.ts`, `translation-catalog.spec.ts`, specs de la feature y `frontend/e2e/groups.spec.ts`. |
| Backend, OpenAPI, datos, dependencias, despliegue | Sin cambios. |

APIs consumidas (todas ya existentes): `GET /api/v1/groups/tree`, `POST /api/v1/groups`, `PUT /api/v1/groups/{id}`, `PUT /api/v1/groups/{id}/parent`, `DELETE /api/v1/groups/{id}`, `GET /api/v1/groups/{id}/users?page=&size=`, `GET /api/v1/groups/{id}` (solo `version` para recarga de conflicto), `GET /api/v1/me/modules` (acceso/menú) y `GET /api/v1/ping` (refresco CSRF).

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo.
- API pública: No (solo consumo de endpoints existentes; sin cambios de backend/OpenAPI).
- Modelo de datos: No.
- Seguridad: No en backend; la pantalla aplica guarda de ruta y ocultación de acciones por rol, sin introducir autorización nueva.
- Más de un módulo: No (solo frontend; ajustes en routing/menú/i18n compartidos).
- Merece ADR: No (se reutilizan ADR-015, ADR-025 y ADR-026).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-173 | Colisión de nombre `GroupResponse` en OpenAPI (auth y grupos): el modelo generado no tiene `description`, `parentId` ni `createdAt`; leerlos desde `GroupResponse` rompería el contrato y el tipado. | Media | El árbol y el detalle usan `GroupTreeNodeResponse` (completo y sin colisión); `GroupResponse` solo se usa para `id`/`version` y las mutaciones refrescan `GET /groups/tree`. No se renombra el DTO backend para no ampliar alcance; documentado y cubierto con pruebas. |
| RSK-174 | No existe endpoint de hijos por nodo; un árbol grande se carga completo. | Media | CA3 permite mostrar el árbol completo cuando el backend no ofrece carga diferida; una sola petición `GET /groups/tree`, expansión/selección local y documentación del límite. |
| RSK-175 | El árbol puede quedar sin teclado/roles accesibles si se usa la API obsoleta `treeControl` o nodos sin etiquetas accesibles. | Media | Usar `childrenAccessor`/`levelAccessor`, expansión controlada y eventos `activation` de Material 21; `matTreeNodeToggle` con `aria-label` traducido; pruebas de teclado y axe en Playwright. |
| RSK-176 | Perder selección o nodos expandidos al refrescar el árbol o cambiar entre árbol y detalle en móvil. | Media | Estado en `GroupsPageComponent` por ids, reconciliación tras cada refresco y vistas móviles sobre las mismas señales; pruebas unitarias y Playwright que comprueban la conservación sin recargar página. |
| RSK-177 | Playwright/Chromium no disponible en el contenedor y CA11 sin evidencia ejecutada. | Media | Ejecutar `npm run e2e` en la etapa de verificación; si no hay navegador disponible se reporta el bloqueo y no se da el gate por cumplido. |
| RSK-178 | La raíz visible puede tener `parentId` de un grupo fuera del subárbol visible y no hay nombre del padre en la API. | Baja | Mostrar nombre si el padre está en el árbol; si no, etiqueta traducida «fuera de tu ámbito» (`parentId` presente) o «sin grupo padre» (`parentId` ausente); pruebas. |
| RSK-179 | La raíz visible no global tiene `parentId` no nulo: backend podría permitir borrarla si está vacía o rechazar moverla por ciclo, mientras CA8 pide no ofrecer mover/eliminar en la raíz. | Baja | En UI se considera raíz el nodo de nivel 0 del árbol visible y se ocultan mover/eliminar; backend sigue validando con sus códigos; documentado y probado. |
| RSK-180 | Bump de `@playwright/test` de 1.50.0 a 1.66.1 fuera del alcance inicial para usar el Chromium del contenedor; puede cambiar comportamiento de la suite e2e. | Baja | Versiones fijadas en `package.json`/`package-lock.json`; OSV sin avisos para `@playwright/test`, `playwright` y `playwright-core` 1.66.1; `npm run verify` OK y `npm run e2e` 52/52 con el lock actualizado. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | TANDA |
|---|---|---|---|
| 1 | Rutas y menú: hija lazy `mantenimiento/grupos` con `moduleAccessGuard('groups')`, `MENU_CONFIG.groups` a `/mantenimiento/grupos`, retirar placeholder `/groups`; actualizar `app.routes.spec.ts` y `menu.service.spec.ts`. | Frontend | 1 |
| 2 | i18n: crear `public/i18n/{es,en}/groups.json`, registrarlo en `FeatureTranslocoLoader` y ampliar `translation-catalog.spec.ts`. | Frontend | 1 |
| 3 | `GroupsApiService` (árbol, CRUD, mover, usuarios, versión; CSRF y `HttpContext`) y utilidades puras `group-tree.ts` con pruebas unitarias. | Frontend | 1 |
| 4 | `GroupsPageComponent`, `GroupTreeComponent` accesible, `GroupDetailComponent` y `GroupUsersComponent` paginado de servidor con vista móvil árbol/detalle y pruebas unitarias (consulta `READER`/`ADMIN`, estados, responsive). | Frontend | 1 |
| 5 | Diálogo de alta/edición con Reactive Forms, `version`, 400 por campo, duplicado, conflicto con recarga y pruebas unitarias. | Frontend | 2 |
| 6 | Diálogo de mover con árbol de destinos, propios/descendientes deshabilitados, errores backend y conflicto con recarga; pruebas unitarias. | Frontend | 2 |
| 7 | Borrado con confirmación, reglas de raíz, refresco del árbol conservando selección/expansión, integración en la página y pruebas unitarias de todas las mutaciones. | Frontend | 2 |
| 8 | `e2e/groups.spec.ts` en escritorio y móvil con API simulada de tres niveles: alta, edición, mover, ciclo, borrado rechazado, conflicto de versión, roles, 404, sin recarga, 360 px y axe/teclado. | Frontend | 2 |
| 9 | Actualizar `frontend/README.md` (ruta, arquitectura, reglas, paginación, conflictos, i18n y pruebas). | Frontend | 2 |
| 10 | `devops`: en `dind`, build/arranque de artefactos existentes sin cambios de config/Docker; medir versiones de imagen, salud, tamaños, arranque y 0 secretos; sección Operación del REPORT. | Operación | — |
| 11 | `verify` (gates 1–8 y 11; 9–10 no aplican a Feature), cobertura ≥ 80 % y `review` (trazabilidad y ficha G2). | Frontend/Calidad | — |
| 12 | Adenda 2026-12-27: commitear `frontend/package.json`/`package-lock.json` con `@playwright/test` 1.66.1 y actualizar la nota del README sobre el navegador Playwright. | Frontend | 2 |

Etapas: dev ✔ (tanda 1: tareas 1–4; tanda 2: tareas 5–9) · devops: Sí (Feature siempre; sin ficheros de despliegue nuevos; mide versiones de imagen, salud, tamaños, arranque y secretos en `dind`) · verify ✔ · review ✔.

## Trazabilidad

Origen `docs/backlog/HIST-027.md` (CA1–CA12) → `DESIGN-027` → tareas 1–9 → pruebas unitarias y `e2e/groups.spec.ts` → `REPORT-027`. Dependencias verificadas en `DESIGN-013` (API de grupos, `version` y códigos `GROUP_*`), `DESIGN-024` (frontend, errores, CSRF, `EditVersionService`, componentes compartidos) y `DESIGN-025` (sesión, `authGuard`, `moduleAccessGuard`). Sin ADR nuevo.

## Adenda 2026-12-27 · Actualización de `@playwright/test` a 1.66.1 (VAL-021)

- **Motivo:** `verify` dejó VAL-021 (Alta, entorno) porque Playwright 1.50.0 esperaba `/opt/pw-browsers/chromium_headless_shell-1155/...` y el contenedor solo dispone de Chromium revisión 1260. La persona autorizó asumir el bump local ya existente para poder ejecutar CA11 con la suite versionada sin configuración temporal.
- **Decisión:** actualizar `@playwright/test` de 1.50.0 a 1.66.1 en `frontend/package.json` y `frontend/package-lock.json` (transitivos `playwright` y `playwright-core` 1.66.1). No cambia el código de la aplicación, la configuración de Playwright, ni backend/OpenAPI/datos/despliegue. Sustituye la afirmación inicial de esta ficha de «sin cambios de dependencias»; la versión fijada en `ADR-025` se actualiza de forma anotada.
- **Verificación previa:** `npm view @playwright/test version` → `1.66.1`; Context7 Playwright 1.66 (Chromium 160, sin APIs eliminadas que afecten a la suite); OSV `querybatch` 2026-12-27 con control `org.apache.logging.log4j:log4j-core:2.14.1` → 8 avisos (fiabilidad confirmada), y `@playwright/test`, `playwright`, `playwright-core` 1.66.1 → 0 avisos. `npm audit` con el lock actualizado → 0 críticas (12 high y 24 moderate preexistentes de toolchain). Con el cambio, `npm run e2e` versionado pasa 52/52 (incluido `groups` 18/18 en escritorio y móvil) y `npm run verify` sigue OK.
- **Plan:** se añade la tarea 12 (Tanda 2, Frontend) para que `dev` commitee `frontend/package.json`, `frontend/package-lock.json` y actualice la nota del README sobre el navegador Playwright; después `verify` reverifica gates 7 y lo afectado, y se sigue con `review` y G2. `devops` no cambia ficheros de despliegue.
- **Riesgo nuevo:** RSK-180 (Baja), con mitigación en la tabla de riesgos.
- **Aprobación G1 de la adenda:** La persona que aprueba · 2026-12-27 · Aprobado (respuesta explícita a la consulta de G1 sobre el bump de Playwright).
