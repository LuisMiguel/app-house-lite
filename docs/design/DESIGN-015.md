# DESIGN-015

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Un motor transversal de autorización (`authorization`) que resuelve permisos efectivos por módulo y operación en cada petición desde BBDD, con alcance por subárbol de grupos, precedencia 401 → 404 módulo → 404 alcance → 403 rol de escritura y filtro reutilizable de consultas; migra `users`, `groups`, `modules` y `access-logs` al motor y retira las comprobaciones provisionales. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Nuevo módulo `authorization` (dominio, puerto, servicio, configuración, especificación JPA de subárbol), filtro de sesión que exige usuario `APPROVED` en cada petición, y sustitución de `UserAccessResolver`, `GroupAccessResolver` y la comprobación de `ModuleCatalogService`. Cambian códigos HTTP de endpoints existentes según CA4–CA6: no aprobado → 401 (antes 403), sin rol/`NO_ACCESS`/módulo desactivado → 404 (en `modules` antes 403) y fuera de alcance → 404 antes que 403 de escritura. Sin endpoints nuevos, sin migraciones ni dependencias nuevas. |
| **Riesgos que aceptas** | RSK-109 (Media): cambio de códigos 401/404/403 en endpoints ya existentes. RSK-110 (Media): CA8/CA9, se conserva 409 `GROUP_MOVE_OUT_OF_SCOPE` como excepción explícita. RSK-111 (Media): sin caché, más consultas por petición. RSK-112 (Media): usuario `APPROVED` sin grupo sigue sin alcance (404) en módulos con subárbol. RSK-113/114/115/116 (Baja): filtro debe excluir rutas públicas, retirada de resolvers y tests, `access-logs` sin endpoints aún, limpieza de datos de prueba. |
| **Te señalo** | `ADR-017` (decisión del motor, precedencia y filtro reutilizable). Sin dependencias ni imágenes nuevas: no aplica consulta OSV de versiones. No se prevén excepciones a estándares. `subagent` está disponible: la orquestación dev → devops → verify → review será automática tras G1. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona que responde (responsable de G1) · 2026-12-25 · aprobado |

## Metadatos (L)

Origen: `docs/backlog/HIST-015.md` · Loop: Feature · Modo: Completo · Rama: `feature/HIST-015-authorization-engine` · PR: pendiente (se abrirá tras el primer commit de `dev`) · ADR: `ADR-017` · Fecha: 2026-12-25

## Alcance (L)

Incluido: servicio de permisos efectivos por módulo y operación; regla de seguridad por módulo/operación; resolución en cada petición desde BBDD (sin caché); revalidación de sesión/usuario `APPROVED` con 401; precedencia documentada y probada; filtro reutilizable de consultas por subárbol; validación de elementos y grupos referenciados en cuerpo; ocultación 404; invalidación inmediata por lectura en cada petición; migración de los módulos del sistema `users`, `groups`, `modules` y `access-logs` (este último sin endpoints aún, preparado para HIST-016); pruebas con un recurso de ejemplo solo en tests, árbol de ≥3 niveles, 2 módulos y 3 roles; actualización de OpenAPI/README/`docs/api/error-codes.md` si cambia la descripción; ADR-017.

Excluido: reglas concretas de módulos de negocio futuros, endpoints de `access-logs` (HIST-016), frontend, protección CSRF y cookies de sesión (HIST-017), cambios de esquema/migraciones Flyway, nuevas dependencias o versiones, cambios de Docker/compose/scripts/variables de entorno y cualquier ampliación de los criterios de aceptación.

## Situación actual · Análisis (L)

El backend hexagonal por dominios (`users`, `groups`, `modules`, `auth`, `shared`) ya tiene sesión HTTP que guarda solo el email (los servicios releen usuario, estado, grupo y roles en cada petición), errores uniformes vía `@RestControllerAdvice` con `ErrorCode` (`UNAUTHENTICATED` 401, `FORBIDDEN` 403, `RESOURCE_NOT_FOUND` 404), bloqueo optimista y PostgreSQL/Flyway. La autorización está repartida de forma provisional: `UserAccessResolver` y `GroupAccessResolver` validan `APPROVED`, rol sobre el módulo, subárbol con `GroupRepository.findSubtreeIncludingSelf` y visibilidad de elementos; `ModuleCatalogService` comprueba el rol sobre `modules` por su cuenta; `AuthMeService`/`UserVisibleModulesService` revalidan `APPROVED` con 403; `UserRepository.findVisible` filtra por `group_id IN` y usuarios sin grupo cuando el alcance incluye la raíz. Hoy un usuario no aprobado recibe 403, `NO_ACCESS`/sin fila en `modules` recibe 403 y la escritura de `READER` se comprueba antes del alcance (403 antes que 404). El módulo `access-logs` existe en catálogo (`DeclaredModule`, semilla `V2`) pero aún no tiene endpoints. No hay caché de permisos ni cambios de esquema pendientes.

## Solución (Completo)

1. **Nuevo módulo `authorization` (hexagonal, Java puro en dominio/aplicación)**
   - `authorization.domain.model`:
     - `ModuleOperation { READ, WRITE }`.
     - `ScopeType { GROUP_SUBTREE, GLOBAL }`.
     - `AccessScope(Set<Long> visibleGroupIds, boolean includesRoot)`: inmutable, con `containsGroup(Long)`, `includesRoot()`; si el actor no tiene grupo o el subárbol está vacío, alcance vacío (`visibleGroupIds` vacío, `includesRoot=false`).
     - `AuthorizationContext(User actor, ModuleRole role, ScopeType scopeType, AccessScope scope)`: actor, rol efectivo sobre el módulo del endpoint, tipo de alcance y alcance resuelto. Usa `User`/`ModuleRole` de `users.domain` (como `auth.domain`).
     - Excepciones de dominio: `AuthenticationRequiredException` (sesión no válida o usuario no `APPROVED` → 401), `ModuleInaccessibleException` (módulo inexistente/inactivo, rol `NO_ACCESS` o sin fila → 404), `ScopeViolationException` (elemento o grupo fuera del alcance → 404) y `WriteOperationForbiddenException` (`READER` en escritura → 403).
     - `ScopeFilter`: filtro reutilizable en memoria `byGroup(Function<T, Long> ownerGroupId, AccessScope scope)`: visible si `ownerGroupId` está en `visibleGroupIds`, y los elementos sin grupo (`null`) solo si `includesRoot()`; misma semántica que la especificación JPA.
     - `ModulePolicy` (regla de seguridad por módulo y operación): `ScopeType` por código de módulo; `modules` es `GLOBAL` (catálogo sin elementos de grupo); `users`, `groups`, `access-logs` y cualquier módulo futuro son `GROUP_SUBTREE` por defecto. Lectura permitida a `READER`/`ADMIN`; escritura solo a `ADMIN`.
   - `authorization.domain.port.in.AuthorizationUseCase`:
     - `AuthorizationContext authenticate(String actorEmail)`: normaliza email, exige usuario existente y `APPROVED`; si no → `AuthenticationRequiredException`. Devuelve actor y alcance vacío (para `/auth/me` y `/me/modules`, que no cuelgan de un módulo).
     - `AuthorizationContext authorizeModule(String actorEmail, String moduleCode)`: primero sesión (401); después busca el módulo en catálogo y exige que exista, esté `active=true` y el rol del actor sea `READER`/`ADMIN` (ausencia de fila o `NO_ACCESS` → 404); por último calcula el alcance según `ModulePolicy` (subárbol de `actor.groupId()` con `findSubtreeIncludingSelf`; incluye raíz si el id del grupo raíz está en el subárbol; `GLOBAL` no exige grupo). No hay caché: lee usuario, módulo, roles y subárbol en cada llamada.
     - `void requireScopeAvailable(AuthorizationContext ctx)`: para consultas de colecciones en módulos `GROUP_SUBTREE`, exige que el actor tenga grupo y subárbol no vacío; si no → 404. No hace nada en `GLOBAL`.
     - `void requireGroupInScope(AuthorizationContext ctx, Long groupId)`: grupo nulo, inexistente o fuera de `visibleGroupIds` → 404 (en `GLOBAL` no aplica: no se llama).
     - `void requireElementInScope(AuthorizationContext ctx, Long ownerGroupId)`: si `ownerGroupId != null`, debe estar en `visibleGroupIds`; si es `null`, solo visible si `includesRoot()` (misma regla que ADR-016 para usuarios sin grupo y futuros elementos sin grupo); si no → 404.
     - `void requireWrite(AuthorizationContext ctx)`: rol efectivo distinto de `ADMIN` → 403.
     - `ModuleRole roleOn(Long userId, String moduleCode)`: rol efectivo del usuario en otro módulo (ausencia de fila = `NO_ACCESS`) para reglas de tope de roles de HIST-014.
   - `authorization.application.service.AuthorizationService`: implementación Java pura con dependencias `UserRepository`, `ModuleRepository`, `UserModuleRoleRepository`, `GroupRepository` por constructor. Aplica la precedencia: **sesión (401) → acceso al módulo (404) → alcance del elemento/grupo (404) → rol de escritura (403)**; las reglas de negocio propias (validación de DTOs, existencia del elemento, estado, versión, códigos específicos 409) van después. No usa caché ni Redis.
   - `authorization.infrastructure.config.AuthorizationConfiguration`: registra `AuthorizationUseCase` con las dependencias anteriores. Sin anotaciones en dominio/aplicación.
   - Filtro reutilizable de consultas JPA: `authorization.infrastructure.persistence.GroupScopeSpecification.withinScope(String groupAttribute, Set<Long> visibleGroupIds, boolean includeUngrouped)` devuelve una `Specification<T>` con `groupId IN visibleGroupIds OR (includeUngrouped AND groupId IS NULL)` (disyunción falsa si no hay ids y no incluye no agrupados). Se refactoriza `UserSpringDataRepository` para extender `JpaSpecificationExecutor<UserJpaEntity>` y `UserPersistenceAdapter.findVisible/countVisible` para componer `GroupScopeSpecification` con los filtros de estado/grupo; se elimina la consulta duplicada `@Query findVisible/countVisible`. Cualquier repositorio futuro de elementos con `group_id` reutiliza la misma especificación.

2. **Sesión y precedencia global (401)**
   - `ApprovedUserFilter` (`auth.infrastructure.security`, `OncePerRequestFilter`) añadido a la cadena de seguridad tras `AnonymousAuthenticationFilter` (después de restaurar el contexto y autenticar): si la petición tiene un usuario autenticado no anónimo y no es ruta pública (`/api/v1/ping`, flujo OAuth2/login, `/actuator/health/**`, `/error`, `/v3/api-docs/**`, `/swagger-ui/**`), relee el usuario de BBDD y, si no existe o su estado no es `APPROVED`, resuelve `InsufficientAuthenticationException` vía `HandlerExceptionResolver` para que el `@RestControllerAdvice` devuelva 401 `UNAUTHENTICATED` uniforme. No limpia sesión ni `SecurityContext`: si el usuario vuelve a `APPROVED` recupera el acceso en la siguiente petición sin nuevo login (CA2). Las rutas públicas y las peticiones sin sesión mantienen su comportamiento actual (401 lo produce la configuración de seguridad en endpoints protegidos; login rechazado sigue devolviendo 403 uniforme como flujo público).
   - Los servicios y controladores usan `AuthorizationUseCase`; el filtro garantiza el 401 también en endpoints que no pasan por un módulo (`/auth/me`, `/auth/logout`, `/me/modules`).

3. **Migración de módulos del sistema al motor**
   - `users`: `UserAdministrationService` recibe `AuthorizationUseCase` en lugar de `UserAccessResolver` (se elimina `UserAccessResolver` y las excepciones provisionales sin uso). Orden por operación: `authorizeModule(actorEmail, DeclaredModule.USERS.code())`; para listas/count `requireScopeAvailable` y validación de `groupId` con `requireGroupInScope`; para detalle/elemento `requireElementInScope` (usuario sin grupo visible solo con alcance sobre la raíz); para mutaciones, comprobación de alcance del objetivo y del grupo referenciado antes de `requireWrite`, y después reglas de estado/versión/tope de roles/protecciones (se conservan `ROLE_EXCEEDS_OWN`, `SELF_DISABLE_FORBIDDEN`, `SELF_ROLE_REDUCTION_FORBIDDEN`, `LAST_ADMIN_PROTECTED`, `INVALID_STATE_TRANSITION`, `OPTIMISTIC_LOCK_CONFLICT`). `changeModuleRole` mantiene exigencia de módulo destino activo (404 si no) y usa `roleOn` para comparar roles del actor y del objetivo. `UserQuery` pasa a construirse con `context.scope().visibleGroupIds()` e `includesRoot()`.
   - `groups`: `GroupManagementService` recibe `AuthorizationUseCase` (se elimina `GroupAccessResolver`). `authorizeModule(actorEmail, DeclaredModule.GROUPS.code())`; lectura de listado/árbol con `requireScopeAvailable`; grupo objetivo con `requireGroupInScope` (inexistente o fuera del subárbol → 404) antes de cualquier comprobación de escritura; `requireWrite` para crear/modificar/mover/eliminar; creación/movimiento validan el grupo referenciado en el cuerpo con `requireGroupInScope` (404) salvo la excepción expresa de CA9 para mover a un destino existente fuera del subárbol, que conserva `409 GROUP_MOVE_OUT_OF_SCOPE` (ver RSK-110). Se conservan `GROUP_NAME_DUPLICATED`, `GROUP_CYCLE`, `GROUP_HAS_CHILDREN`, `GROUP_HAS_USERS`, `GROUP_ROOT_PROTECTED`, `GroupNotFoundException` → 404 y `OPTIMISTIC_LOCK_CONFLICT`.
   - `modules`: `ModuleCatalogService` recibe `AuthorizationUseCase` y elimina `requireModulesRole`/`requireApprovedActor`/`roleOnModulesModule`; `authorizeModule(actorEmail, DeclaredModule.MODULES.code())` para leer (alcance `GLOBAL`, sin exigir grupo) y `requireWrite` para modificar; `ModuleNotFoundException` sigue siendo 404 `RESOURCE_NOT_FOUND`; `ModuleAccessDeniedException` sin uso se retira. Con `NO_ACCESS`/sin fila/módulo inactivo responde 404 (CA4) y no aprobado 401 (CA5).
   - `access-logs`: no tiene endpoints aún; el motor ya soporta su código con política `GROUP_SUBTREE` y el catálogo lo mantiene; HIST-016 consumirá el motor sin cambios. Se cubre con prueba unitaria de política y con el ejemplo de pruebas.
   - `auth` y módulos visibles: `AuthMeService` y `UserVisibleModulesService` usan `authenticate(actorEmail)` (401 si no aprobado/inexistente/email inválido); `/api/v1/auth/me` y `/api/v1/me/modules` dejan de devolver 403 por estado no aprobado. `GoogleAuthenticationService`/login público y su rechazo 403 no cambian.
   - Traducción a respuestas uniformes (CA11): los controladores traducen `AuthenticationRequiredException` → `InsufficientAuthenticationException` (401 `UNAUTHENTICATED` vía advice), `ModuleInaccessibleException`/`ScopeViolationException` → `ApiException(ErrorCode.RESOURCE_NOT_FOUND)` (404), `WriteOperationForbiddenException` → `AccessDeniedException` (403 `FORBIDDEN`); el resto de códigos específicos permanece. `GlobalExceptionHandler` no incorpora dependencias de dominios (se mantiene transversal); no se añaden códigos nuevos a `ErrorCode`.
   - Wiring: `UserConfiguration`, `GroupConfiguration`, `ModuleConfiguration`, `AuthConfiguration` pasan `AuthorizationUseCase`; `SecurityConfiguration` registra `ApprovedUserFilter` con `UserRepository`; `HexagonalArchitectureTest` añade reglas para `authorization.domain` (solo `java`, `authorization.domain`, `users.domain`), `authorization.application` (dominio propio + `users/groups/modules.domain` + su application) y `authorization.infrastructure` (dominios/aplicación propios y de users/groups/modules + Spring/Jakarta/SLF4J), manteniendo aislados los demás dominios.

4. **Pruebas (CA1–CA13)**
   - Unitarias del motor (`AuthorizationServiceTest`): 401 por email inválido/inexistente/`PENDING`/`REJECTED`/`DISABLED`; 404 por módulo inexistente/inactivo/`NO_ACCESS`/sin fila; `READER` lectura y 403 en escritura; `ADMIN` lectura/escritura; política `GLOBAL` (`modules`) vs `GROUP_SUBTREE` (incluido `access-logs`); alcance de árbol de ≥3 niveles (padre ve hijos/nietos; hijo no ve padre ni hermanos); elemento sin grupo visible solo con alcance sobre raíz; precedencia: `READER` escribiendo fuera de alcance → 404 de alcance antes que 403; sin caché: dos llamadas seguidas reflejan cambio de rol/grupo/estado sin re-login.
   - Especificación/filtro reutilizable: `ScopeFilterTest` (incluidos límites: alcance vacío, elemento sin grupo, raíz) y persistencia `UserPersistenceIntegrationTest` con la `GroupScopeSpecification` sobre árbol de 3 niveles y usuarios sin grupo; equivalencia con `ScopeFilter`.
   - Recurso de ejemplo solo en tests (`src/test/java/com/apphouse/authorization/example`): `ExampleResource` con `groupId`, repositorio en memoria y servicio que usan `AuthorizationUseCase` + `ScopeFilter` (y un controlador de prueba opcional con MockMvc para respuestas uniformes); cubre dos módulos (con roles distintos en cada uno), los tres roles, tres niveles de grupos, listado filtrado, acceso directo por id fuera de alcance 404, creación/referencia a grupo fuera de subárbol 404, `READER` escribiendo en alcance 403, sin rol/módulo inactivo 404.
   - Integración existente actualizada (`UsersAdministrationApiIntegrationTest`, `GroupsApiIntegrationTest`, `ModulesApiIntegrationTest`, `MeModulesApiIntegrationTest`, `AuthApiIntegrationTest`, `AuthMeServiceTest`, servicios unitarios y `HexagonalArchitectureTest`): no aprobado → 401; `NO_ACCESS`/sin rol/módulo desactivado → 404; `READER` escribe en alcance → 403; fuera de alcance → 404 antes que 403; se conservan 409 específicos (`GROUP_MOVE_OUT_OF_SCOPE`, etc.); sin sesión → 401; `/api/v1/ping` y login siguen públicos; `/auth/me` no aprobado → 401; contrato `/v3/api-docs` y descripciones actualizadas. Cobertura ≥80 % del código nuevo/modificado con JaCoCo CSV en `mvn verify`.

5. **Documentación (gate 11)**
   - `backend/README.md`: arquitectura del nuevo módulo, regla por módulo/operación, precedencia, política de alcance (`modules` global, resto por subárbol), filtro reutilizable, cambios 401/404/403 en endpoints, pruebas e historial.
   - `docs/api/error-codes.md`: sin códigos nuevos; aclarar 401 (también usuario no aprobado) y 404 (sin rol/`NO_ACCESS`/módulo desactivado/fuera de alcance) si procede.
   - Anotaciones OpenAPI de los endpoints afectados: descripciones de 401/403/404 alineadas con la precedencia; sin cambios de rutas ni DTOs.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `authorization/domain/model/*`, `authorization/domain/port/in/AuthorizationUseCase.java` | Nuevos: `ModuleOperation`, `ScopeType`, `AccessScope`, `AuthorizationContext`, `ModulePolicy`, `ScopeFilter`, excepciones de autorización y puerto de permisos efectivos. |
| `authorization/application/service/AuthorizationService.java`, `authorization/infrastructure/config/AuthorizationConfiguration.java` | Nuevo servicio Java puro (sin caché) y wiring. |
| `authorization/infrastructure/persistence/GroupScopeSpecification.java` | Nueva especificación JPA reutilizable de filtrado por subárbol. |
| `users/infrastructure/persistence/UserSpringDataRepository.java`, `UserPersistenceAdapter.java` | Consultas visibles pasan a `JpaSpecificationExecutor` + `GroupScopeSpecification`; se eliminan `@Query findVisible/countVisible`. |
| `users/application/service/UserAdministrationService.java`, `UserVisibleModulesService.java`, `UserAccessResolver.java` | Migración al motor; se elimina `UserAccessResolver` y las excepciones provisionales sin uso; 401 para no aprobado, 404 para rol/alcance. |
| `groups/application/service/GroupManagementService.java`, `GroupAccessResolver.java` | Migración al motor y eliminación del resolver provisional; alcance antes que rol; se conserva 409 `GROUP_MOVE_OUT_OF_SCOPE`. |
| `modules/application/service/ModuleCatalogService.java` | Migración al motor; `NO_ACCESS`/inactivo 404, no aprobado 401. |
| `auth/application/service/AuthMeService.java`, `auth/application/service/GoogleAuthenticationService.java` | `/me` usa `authenticate` (401); el login público y su rechazo 403 no cambian. |
| `auth/infrastructure/security/ApprovedUserFilter.java`, `SecurityConfiguration.java`, `AuthConfiguration.java` | Filtro de revalidación `APPROVED` en cada petición protegida con 401 uniforme; wiring. |
| `users/api/*`, `groups/api/*`, `modules/api/*`, `auth/api/*`, `users/api/UserModulesController.java` | Traducción de nuevas excepciones a 401/403/404 uniformes; descripciones OpenAPI actualizadas; sin cambios de rutas/DTOs. |
| `shared/api/error/ErrorCode.java`, `GlobalExceptionHandler.java` | Sin códigos nuevos ni dependencias de dominios; se reutilizan `UNAUTHENTICATED`, `FORBIDDEN`, `RESOURCE_NOT_FOUND`. |
| `backend/src/test/java/**` | Nuevas pruebas de motor/especificación/recurso de ejemplo y actualización de pruebas e integración; `HexagonalArchitectureTest`. |
| `backend/README.md`, `docs/api/error-codes.md` | Documentación de la regla, precedencia, cambios de códigos y arquitectura. |
| `docs/adr/ADR-017.md` | Decisión arquitectónica del motor de autorización transversal. |

APIs: no se añaden endpoints ni se cambian rutas/DTOs; cambian los códigos HTTP de error de endpoints existentes según CA4–CA6 y su documentación OpenAPI. Datos: sin migraciones ni cambios de esquema (se reutilizan `app_user`, `app_group`, `app_module`, `user_module_role`). Dependencias: sin cambios en `pom.xml`, Docker, compose ni variables de entorno.

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo (condiciones de escalado evaluadas igualmente):
- API pública: Sí (cambia el contrato de errores 401/403/404 de endpoints existentes y su OpenAPI; sin rutas nuevas).
- Modelo de datos: No (sin tablas, columnas ni migraciones).
- Seguridad: Sí (motor de autorización, revalidación de estado en cada petición y filtro 401).
- Más de un módulo: Sí (`authorization`, `auth`, `users`, `groups`, `modules`, `shared`, docs).
- Merece ADR: Sí → `ADR-017`.

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-109 | Cambian códigos de error de endpoints existentes: no aprobado 403→401; `NO_ACCESS`/sin fila/módulo inactivo en `modules` 403→404; fuera de alcance 404 antes que 403 de `READER` (y en `groups`/`users` deja de ganar el 403). | Media | Es lo que exigen CA4–CA6; pruebas de precedencia en todos los módulos del sistema, OpenAPI y README actualizados; el frontend aún no existe. |
| RSK-110 | CA8 pide 404 para grupo referenciado fuera del subárbol, pero CA9 ordena mantener códigos específicos ya definidos; mover a un destino existente fuera del subárbol mantiene `409 GROUP_MOVE_OUT_OF_SCOPE`. | Media | Excepción explícita documentada y probada en `PUT /api/v1/groups/{id}/parent`; el resto de referencias fuera de subárbol responden 404; se conserva el contrato de ADR-015. |
| RSK-111 | Sin caché, cada petición lee usuario, módulo, roles y subárbol en BBDD; puede aumentar la latencia. | Media | CA2 admite resolución en cada petición; se usan índices existentes y consultas simples; el rendimiento es informativo; se podrá añadir caché corta configurable en el futuro sin cambiar el contrato. |
| RSK-112 | Usuario `APPROVED` sin grupo con rol en un módulo con subárbol sigue sin alcance (404), también en lecturas; solo `modules` (global) no exige grupo. | Media | Comportamiento previo de ADR-015/ADR-016 documentado, centralizado en el motor y probado; `modules` no requiere grupo. |
| RSK-113 | El filtro de seguridad podría interceptar rutas públicas (login OAuth2, ping, health, docs) o impedir la recuperación sin nuevo login. | Baja | Lista única de rutas públicas compartida; el filtro solo actúa sobre autenticados no anónimos y no limpia sesión/contexto; pruebas de ping/login/docs y de rehabilitación sin re-login. |
| RSK-114 | La retirada de `UserAccessResolver`/`GroupAccessResolver` y la actualización de expectativas 401/404 pueden romper pruebas o usos internos existentes. | Baja | Búsqueda de referencias antes de eliminar; actualización de tests unitarios/integración y `mvn verify` completo; los códigos específicos 409 se conservan. |
| RSK-115 | `access-logs` no tiene endpoints que migrar en esta historia. | Baja | El motor soporta su código con política `GROUP_SUBTREE` y se prueba unitariamente/ejemplo; las reglas de consulta y alcance se implementan en HIST-016 con la especificación reutilizable. |
| RSK-116 | Pruebas de integración sobre PostgreSQL compartido pueden contaminar datos de otros tests. | Baja | Limpieza en `@AfterEach`, datos con nombres/emails únicos, preservando grupo raíz, módulos semilla y administrador inicial. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Crear módulo `authorization` (dominio, puerto, `AuthorizationService`, configuración, `GroupScopeSpecification`, `ScopeFilter`) y reglas ArchUnit. | Backend |
| 2 | Añadir `ApprovedUserFilter` a la cadena de seguridad con 401 uniforme y rutas públicas compartidas. | Backend |
| 3 | Migrar `users`, `groups`, `modules`, `auth` y `/me/modules` al motor; retirar resolvers provisionales; actualizar controladores/OpenAPI. | Backend |
| 4 | Refactorizar consultas visibles de usuarios a `JpaSpecificationExecutor` + `GroupScopeSpecification`. | Backend |
| 5 | Pruebas unitarias/integración, recurso de ejemplo solo en tests, actualización de pruebas existentes y contrato OpenAPI. | Backend |
| 6 | Documentación (README, error-codes, OpenAPI) y verificación de cobertura ≥80 %. | Backend |

Etapas: dev ✔ · devops: Sí (Feature siempre; no cambia Docker/compose/scripts/variables/versiones, pero valida el artefacto con el daemon `dind`: build de imagen backend, arranque, `GET /actuator/health` healthy, tamaño y usuario no root) · verify ✔ · review ✔.
Si hay despliegue, qué mide devops: que `pom.xml`, `Dockerfile`, `docker-compose.yml`, scripts y variables de entorno no cambian; build reproducible de la imagen backend, versión/tamaño de imagen resultante, tiempo de arranque, salud (`/actuator/health` 200/UP) y ejecución sin root, dejando constancia en la sección Operación del REPORT.

## Trazabilidad

| CA | Cobertura en diseño |
|---|---|
| 1 | `mvn verify` ejecutado por `verify`; pruebas nuevas y actualizadas en `backend/src/test`. |
| 2 | `AuthorizationService` lee BBDD en cada llamada sin caché; filtro `ApprovedUserFilter` relee estado; pruebas de cambio de rol/grupo/estado entre dos peticiones sin re-login. |
| 3 | Política `READER`/`ADMIN` y `requireWrite`; 403 en escritura de `READER` dentro de alcance; pruebas unitarias/integración. |
| 4 | `authorizeModule`: módulo inexistente/inactivo, `NO_ACCESS` o sin fila → `ModuleInaccessibleException` → 404; pruebas de los cuatro casos. |
| 5 | `authenticate`/filtro → 401 para sin sesión/no aprobado; ping y login en rutas públicas; prueba de rehabilitación. |
| 6 | Orden fijo en el motor y en cada servicio: 401 sesión → 404 módulo → 404 alcance → 403 escritura; matriz de pruebas de precedencia. |
| 7 | `AccessScope` + `ScopeFilter` + `GroupScopeSpecification`; pruebas con árbol de 3 niveles y padre/hijo/hermanos. |
| 8 | `requireElementInScope`/`requireGroupInScope` en acceso directo, creación y referencias en cuerpo → 404; pruebas en usuarios, grupos y recurso de ejemplo. |
| 9 | Migración de `users`, `groups`, `modules` y soporte de `access-logs`; sin resolvers provisionales; se conservan los códigos específicos existentes. |
| 10 | Recurso de ejemplo solo en `src/test/java` y pruebas con ≥3 niveles, 2 módulos y 3 roles; regla documentada en README/ADR-017. |
| 11 | Respuestas 401/403/404 a través de `@RestControllerAdvice` existente con códigos estables; pruebas de formato uniforme. |
| 12 | `pom.xml` mantiene JaCoCo CSV en `verify`; cobertura ≥80 % del código nuevo/modificado. |
| 13 | Sin secretos: no se añaden credenciales ni configuración sensible; `verify` comprueba secretos y OSV (sin dependencias nuevas). |
