# DESIGN-013

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Crear la API REST del módulo de grupos con jerarquía en árbol, alcance por subárbol del usuario, roles `READER`/`ADMIN` sobre el módulo `groups`, bloqueo optimista y errores de dominio específicos, sin cambios de esquema ni dependencias. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | `groups`: dominio, puerto de entrada y servicio de gestión, persistencia (consultas nuevas); `groups.api`: controlador, DTOs, mapper y anotaciones OpenAPI; `ErrorCode` y `docs/api/error-codes.md` con seis códigos 409 nuevos; `users`/`modules` solo consultan puertos existentes/nuevos de lectura; `backend/README.md`; `ADR-015`. Sin endpoints previos modificados. |
| **Riesgos que aceptas** | RSK-094 (Media): `PUT /{id}/parent` exigirá `version` por la convención de HIST-011. RSK-095 (Media): comprobaciones de rol/subárbol provisionales hasta HIST-015, aisladas para su sustitución; `READER` en escritura → 403 y sin rol/`NO_ACCESS`/fuera de subárbol → 404. RSK-096 (Media): concurrencia en nombres duplicados resuelta también en el adaptador ante la restricción única de BBDD. RSK-097 (Baja): limpieza de datos de prueba en PostgreSQL compartido. RSK-098 (Baja): Testcontainers/`dind` no disponible. RSK-099 (Baja): usuario `APPROVED` sin grupo se trata como alcance vacío (404). |
| **Te señalo** | ADR-015 (alcance por subárbol y ocultación 404 en grupos). No se fijan ni cambian versiones de dependencias ni imágenes, por lo que no aplica nueva consulta OSV. Orden estándar de etapas sin desviaciones. Sin excepciones previstas. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | **Aprobado** · Responsable: persona responsable de G1 (respuesta explícita en esta sesión) · 2026-12-24 · Sin cambios |

## Metadatos

Origen: `docs/backlog/HIST-013.md` · Loop: Feature · Modo: Completo · Rama: `feature/HIST-013-group-management` · PR: pendiente (se abrirá tras el primer commit de `dev`) · ADR: `docs/adr/ADR-015.md` · Fecha: 2026-12-24

## Alcance

Incluido: API REST CRUD de grupos bajo `/api/v1/groups`, mover un grupo en el árbol, consulta del subárbol visible en forma de árbol, listado paginado de usuarios de un grupo, validaciones de dominio y de entrada, autorización provisional por rol y subárbol, códigos de error nuevos y catálogo, pruebas unitarias/integración y documentación.

Excluido: motor de autorización transversal (HIST-015), frontend, asignación de usuarios a grupos (fuera de esta historia), cambios de esquema/Flyway, nuevas dependencias, variables de entorno o cambios de despliegue. No se modifica el comportamiento de endpoints existentes.

## Situación actual · Análisis

El backend ya dispone de arquitectura hexagonal por dominios (`groups`, `users`, `modules`, `auth`), seguridad por sesión con CSRF, errores uniformes con `ErrorCode`, bloqueo optimista con `@Version` y `saveAndFlush`, y pruebas sobre PostgreSQL efímero (`PostgresTestSupport`). En `groups` existen el modelo `Group` (con `version` y `changeParent`), el puerto `GroupRepository` (`findById`, `findRoot`, `findSubtreeIncludingSelf`, `existsByParentIdAndName`, `save`), el adaptador JPA con CTE recursiva y `GroupHierarchyService`; no existe API REST ni caso de uso de gestión de grupos. La tabla `app_group` ya tiene `parent_id`, `version`, índices de unicidad de nombre entre hermanos y FK a `app_group`; `app_user.group_id` referencia al grupo. `users` expone `UserRepository` y `UserModuleRoleRepository`; `modules` expone `ModuleRepository` y `DeclaredModule.GROUPS`. El rol sobre el módulo `groups` se resuelve como en `ModuleCatalogService` hasta que HIST-015 unifique la autorización. No se requiere migración Flyway ni cambio de versiones.

## Solución (Completo)

1. **Modelo de dominio (`groups.domain`)**
   - `Group`: añadir `withDetails(String name, String description, int version)` que conserva `id`, `parentId`, `createdAt`, valida nombre no vacío y fija la `version` recibida (para que `@Version` detecte ediciones obsoletas). Mantener `changeParent(newParentId, subtreeIds)` y añadir sobrecarga `changeParent(newParentId, subtreeIds, version)`; la de dos argumentos delega con la versión actual para no romper tests existentes. Un cambio de padre sigue rechazando padre nulo, el propio grupo y cualquier descendiente.
   - Excepciones de dominio nuevas en `groups.domain.model`: `GroupNameDuplicatedException`, `GroupHasChildrenException`, `GroupHasUsersException`, `GroupRootProtectedException`, `GroupMoveOutOfScopeException`, `GroupAccessDeniedException` (denegación explícita, p. ej. `READER` intenta escribir) y `GroupAccessUnavailableException` (grupo inexistente o fuera del subárbol, sin rol/`NO_ACCESS`, usuario sin grupo; se traduce a 404). Para ciclos se reutiliza `InvalidGroupHierarchyException` o una `GroupCycleException` que lo extienda, manteniendo compatibilidad con `GroupTest`/`GroupHierarchyServiceTest`.
   - Comandos de aplicación en `groups.domain.model`: `CreateGroupCommand(name, description, parentId)`, `UpdateGroupCommand(name, description, version)`, `MoveGroupCommand(parentId, version)`.
   - Resúmenes de usuarios para el listado paginado dentro de `groups.domain.model` (para no hacer depender `groups.domain` de `users.domain`): `GroupUserSummary(id, email, firstName, lastName, status)` y `GroupUserPage(content, page, size, totalElements, totalPages)`.

2. **Puertos de persistencia y adaptadores**
   - `GroupRepository`: añadir `boolean existsByParentId(Long parentId)`, `boolean existsByParentIdAndNameAndIdNot(Long parentId, String name, Long excludedId)` y `void deleteById(Long id)`. Mantener `existsByParentIdAndName` y el resto.
   - `UserRepository`: añadir `boolean existsByGroupId(Long groupId)`, `List<User> findByGroupId(Long groupId, int page, int size)` y `long countByGroupId(Long groupId)`.
   - Infraestructura: añadir las consultas derivadas/`Pageable` en `GroupSpringDataRepository` y `UserSpringDataRepository` (solo infraestructura usa Spring Data), implementar en `GroupPersistenceAdapter` y `UserPersistenceAdapter` con orden determinista por `id`. En `GroupPersistenceAdapter.save`, capturar `DataIntegrityViolationException` y traducirla a `GroupNameDuplicatedException` cuando proceda de los índices únicos de nombre de hermanos/raíz (`ux_app_group_sibling_name`, `ux_app_group_root_name`), propagando el resto. `deleteById` realizará la eliminación con flush para que las FK actúen como salvaguarda.
   - Sin cambios en entidades JPA ni en migraciones Flyway: el esquema y `@Version` ya existen.

3. **Caso de uso y autorización provisional (`groups.application`)**
   - `GroupManagementUseCase` (puerto de entrada en `groups.domain.port.in`) con: `createGroup(actorEmail, command)`, `listGroups(actorEmail)`, `getGroup(actorEmail, groupId)`, `updateGroup(actorEmail, groupId, command)`, `deleteGroup(actorEmail, groupId)`, `moveGroup(actorEmail, groupId, command)`, `getVisibleSubtree(actorEmail)` y `listGroupUsers(actorEmail, groupId, page, size)`.
   - `GroupManagementService` (Java puro, dependencias por constructor: `GroupRepository`, `UserRepository`, `UserModuleRoleRepository`, `ModuleRepository`, `Clock`). Resuelve el actor por email normalizado; exige `APPROVED` (si no, `GroupAccessDeniedException` → 403). Resuelve su rol sobre el módulo `groups` (`DeclaredModule.GROUPS.code()`): ausencia de fila o `NO_ACCESS` → `GroupAccessUnavailableException` → 404; `READER` solo lectura, y cualquier operación de escritura con `READER` → `GroupAccessDeniedException` → 403; `ADMIN` lectura y escritura. Obtiene el grupo del actor (`groupId`); si es nulo o no existe, alcance vacío → 404. Calcula el subárbol visible con `findSubtreeIncludingSelf(actorGroupId)` y comprueba pertenencia de todo grupo objetivo. Toda esta comprobación queda aislada en un único punto (método/colaborador `GroupAccessResolver` en `groups.application.service`) para que HIST-015 la sustituya sin tocar API ni persistencia (ADR-015).
   - Operaciones:
     - **Crear** (ADMIN): `parentId` debe existir y pertenecer al subárbol visible; si no, 404. Nombre duplicado entre hermanos (`existsByParentIdAndName`) → 409 `GROUP_NAME_DUPLICATED`. Crea con `createdAt = clock.instant()`, `version = 0`, guarda y devuelve.
     - **Listar** (READER/ADMIN): devuelve el subárbol visible aplanado, ordenado por `id`.
     - **Consultar** (READER/ADMIN): grupo del subárbol visible; si no existe o está fuera, 404.
     - **Modificar** (ADMIN): grupo objetivo en subárbol visible (si no, 404); si el nuevo nombre duplica a un hermano distinto de sí mismo (`existsByParentIdAndNameAndIdNot`) → 409 `GROUP_NAME_DUPLICATED`. Construye `withDetails(name, description, version recibida)` y guarda; versión obsoleta → 409 `OPTIMISTIC_LOCK_CONFLICT`. El grupo raíz sí puede renombrarse si el actor lo ve.
     - **Mover** (ADMIN): grupo objetivo en subárbol visible (si no, 404). Si el objetivo es el grupo raíz (`parentId == null`) → 409 `GROUP_ROOT_PROTECTED`. El destino debe existir (si no, 404). Si el destino existe pero no está en el subárbol visible → 409 `GROUP_MOVE_OUT_OF_SCOPE`. Si el destino es el propio grupo o un descendiente (subárbol del objetivo) → 409 `GROUP_CYCLE`. Si el nombre del grupo duplica a un hermano en el nuevo destino (excluyéndose a sí mismo) → 409 `GROUP_NAME_DUPLICATED`. Aplica `changeParent(destino, subárbolObjetivo, version recibida)` y guarda; versión obsoleta → 409 `OPTIMISTIC_LOCK_CONFLICT`. Mover al mismo padre se permite como actualización válida de versión (sin duplicado consigo mismo).
     - **Eliminar** (ADMIN): grupo objetivo en subárbol visible (si no, 404). Si es raíz → 409 `GROUP_ROOT_PROTECTED`; si tiene hijos (`existsByParentId`) → 409 `GROUP_HAS_CHILDREN`; si tiene usuarios asignados (`existsByGroupId`) → 409 `GROUP_HAS_USERS`; en otro caso elimina.
     - **Subárbol visible** (READER/ADMIN): devuelve los grupos del subárbol del actor (raíz = su grupo); el mapper de API construye el árbol anidado con `children`.
     - **Usuarios del grupo** (READER/ADMIN): grupo objetivo en subárbol visible (si no, 404); valida `page >= 0` y `1 <= size <= 100` (por defecto 0 y 20; si no, 400 `VALIDATION_ERROR` con `fieldErrors`); devuelve usuarios del grupo exacto paginados y `totalElements`/`totalPages`.

4. **API REST, DTOs y errores (`groups.api`, `shared.api.error`)**
   - `GroupController` bajo `/api/v1/groups`, inyección por constructor, sin lógica de negocio ni acceso a repositorios; traduce excepciones de dominio a `ApiException(ErrorCode)` (404/409) o `AccessDeniedException` de Spring Security (403 `FORBIDDEN`); 401 sin sesión lo produce la configuración de seguridad existente. Los `POST`/`PUT`/`DELETE` mantienen CSRF estándar.
   - Endpoints:
     | Método y ruta | Rol | Respuesta / errores |
     |---|---|---|
     | `POST /api/v1/groups` | ADMIN | 201 `GroupResponse`; 400, 401, 403, 404, 409 |
     | `GET /api/v1/groups` | READER/ADMIN | 200 lista plana `GroupResponse`; 401, 403, 404 |
     | `GET /api/v1/groups/tree` | READER/ADMIN | 200 árbol `GroupTreeNodeResponse`; 401, 403, 404 |
     | `GET /api/v1/groups/{id}` | READER/ADMIN | 200 `GroupResponse`; 401, 404 (también fuera de subárbol) |
     | `PUT /api/v1/groups/{id}` | ADMIN | 200 `GroupResponse` con nueva versión; 400, 401, 403, 404, 409 |
     | `DELETE /api/v1/groups/{id}` | ADMIN | 204; 401, 403, 404, 409 |
     | `PUT /api/v1/groups/{id}/parent` | ADMIN | 200 `GroupResponse` con nueva versión; 400, 401, 403, 404, 409 |
     | `GET /api/v1/groups/{id}/users?page=&size=` | READER/ADMIN | 200 `GroupUserPageResponse`; 400, 401, 404 |
   - DTOs con validación jakarta.validation: `CreateGroupRequest` (`name @NotBlank @Size(max=120)`, `description @Size(max=500)`, `parentId @NotNull`), `UpdateGroupRequest` (`name`, `description`, `version @NotNull @Min(0)`), `MoveGroupRequest` (`parentId @NotNull`, `version @NotNull @Min(0)`), `GroupResponse(id, name, description, parentId, createdAt, version)`, `GroupTreeNodeResponse(..., List<GroupTreeNodeResponse> children)`, `GroupUserResponse(id, email, firstName, lastName, status)`, `GroupUserPageResponse(content, page, size, totalElements, totalPages)`. `GET /{id}/users` valida paginación con `@Validated` + `@Min`/`@Max` para que los errores pasen por `@RestControllerAdvice`.
   - `ErrorCode` añade: `GROUP_NAME_DUPLICATED` (409), `GROUP_CYCLE` (409), `GROUP_MOVE_OUT_OF_SCOPE` (409), `GROUP_HAS_CHILDREN` (409), `GROUP_HAS_USERS` (409) y `GROUP_ROOT_PROTECTED` (409). Los 404 usan `RESOURCE_NOT_FOUND`; los 403 usan `FORBIDDEN`; la validación usa `VALIDATION_ERROR` con `fieldErrors`. Actualizar `docs/api/error-codes.md` con las seis filas.
   - Anotaciones OpenAPI (`@Operation`, `@ApiResponse`, `@SecurityRequirement(name = "sessionCookie")`, esquema `ErrorResponse`) en las ocho operaciones; el contrato sigue generándose desde el código.

5. **Configuración y wiring**
   - `GroupConfiguration` registra `GroupManagementUseCase` con sus dependencias y `Clock.systemUTC()`, y el mapper de respuestas del API siguiendo el patrón existente. Sin cambios en `application.yml`, `docker-compose.yml`, `Dockerfile` ni variables de entorno.

6. **Pruebas (CA1, CA3–CA9, CA11)**
   - Dominio: ampliar `GroupTest` con `withDetails`, conservación de campos, validación de nombre y `changeParent` con versión.
   - Servicio unitario (`GroupManagementServiceTest`) con mocks sobre árbol de tres niveles: alta en subárbol, duplicado, padre fuera de alcance/inexistente; lectura con `READER`/`ADMIN`; `READER` en escritura → 403; sin rol/`NO_ACCESS` → 404; alcance del subárbol; modificar con versión y duplicado excluyendo al propio grupo; mover con éxito, raíz protegida, ciclo (propio y descendiente), destino inexistente (404), destino fuera de subárbol (409), duplicado en destino y conflicto de versión propagado; eliminar con éxito, raíz, hijos y usuarios; árbol y listado; paginación de usuarios y validación de parámetros; usuario no aprobado/sin grupo.
   - Integración `GroupsApiIntegrationTest` (`@SpringBootTest`, `@AutoConfigureMockMvc`, perfil `local`, `PostgresTestSupport`) con sesión simulada y CSRF, creando un árbol de al menos tres niveles y usuarios con roles `ADMIN`, `READER`, `NO_ACCESS` y sin fila. Cubre los ocho endpoints, todos los estados/códigos, 401 sin sesión, 403 `READER` escribiendo, 404 fuera de subárbol/sin rol, 400 de validación, 409 de duplicado/ciclo/fuera de alcance/raíz/hijos/usuarios/versión, paginación de usuarios y forma anidada del árbol; verifica el contrato `/v3/api-docs` con las ocho rutas y el catálogo de errores.
   - Persistencia: ampliar `GroupPersistenceIntegrationTest` y `UserPersistenceIntegrationTest` para las consultas nuevas (hijos, unicidad excluyendo id, borrado, usuarios por grupo, conteo y paginación). Pruebas de mapper/controlador para DTOs y árbol. `ErrorCodesCatalogTest` cubre automáticamente los códigos nuevos; `HexagonalArchitectureTest` se amplía para permitir `groups.application` → `users.domain` y `modules.domain` (como ya ocurre en `auth.application`), manteniendo `groups.domain` aislado. Limpieza de datos de prueba en `@AfterEach` sin tocar el grupo raíz ni los módulos semilla.
   - Cobertura ≥ 80 % del código nuevo/modificado con JaCoCo (CSV generado en `mvn verify`).

7. **Documentación (gate 11)**
   - `backend/README.md`: arquitectura del módulo de grupos, los ocho endpoints, modelo de alcance/roles, ocultación 404, convención de `version` también en mover, paginación, errores nuevos, pruebas e historial.
   - `docs/api/error-codes.md`: filas de los seis códigos 409 nuevos. `docs/adr/ADR-015.md`: alcance por subárbol y ocultación 404. El contrato OpenAPI se regenera desde código.

8. **Orden de etapas**
   - El orden estándar encaja con el alcance: `dev` → `devops` (Feature siempre; no cambia config/Docker/dependencias, por lo que verifica artefactos existentes y mide en `dind` que la imagen, salud, arranque y ausencia de secretos no cambian) → `verify` → `review` → G2. Sin desviaciones de orden.

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `groups/domain/model/Group.java` | `withDetails`, `changeParent` con versión y compatibilidad. |
| `groups/domain/model/*Exception.java`, comandos y resúmenes | Nuevas excepciones de dominio, comandos de alta/modificación/movimiento y `GroupUserSummary`/`GroupUserPage`. |
| `groups/domain/port/in/GroupManagementUseCase.java` | Nuevo puerto de entrada. |
| `groups/domain/port/out/GroupRepository.java` | Consultas de hijos, unicidad excluyendo id y borrado. |
| `groups/application/service/GroupManagementService.java` (+ `GroupAccessResolver`) | Caso de uso y comprobación provisional de rol/subárbol. |
| `groups/infrastructure/persistence/*` | Consultas nuevas, borrado y traducción de violación de unicidad. |
| `users/domain/port/out/UserRepository.java`, `users/infrastructure/persistence/*` | Existencia de usuarios por grupo, conteo y listado paginado. |
| `groups/api/GroupController.java`, `dto/*`, `mapper/*` | Ocho endpoints, DTOs validados, mapper y anotaciones OpenAPI. |
| `groups/infrastructure/config/GroupConfiguration.java` | Wiring del nuevo caso de uso y mapper. |
| `shared/api/error/ErrorCode.java`, `docs/api/error-codes.md` | Seis códigos 409 nuevos y catálogo. |
| `docs/adr/ADR-015.md` | Decisión de alcance por subárbol y ocultación 404. |
| `backend/README.md` | Documentación de API, roles, alcance y pruebas. |
| `backend/src/test/java/...` | Nuevas pruebas unitarias, de integración, persistencia, mapper y ArchUnit. |
| Esquema BBDD / Flyway / dependencias / despliegue | Sin cambios. |

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo.
- API pública: Sí (ocho endpoints nuevos bajo `/api/v1/groups`).
- Modelo de datos: No (se reutiliza `app_group`, `app_user` y sus índices/FK; sin migración).
- Seguridad: Sí (autorización por rol del módulo `groups` y alcance por subárbol, con ocultación 404).
- Más de un módulo: Sí (`groups` como dueño; lectura de `users` y `modules`).
- Merece ADR: Sí (ADR-015: alcance por subárbol, ocultación 404 y aislación provisional para HIST-015).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-094 | `PUT /{id}/parent` exige `version` por la convención de HIST-011, aunque el criterio 2 solo lo mencione al modificar nombre/descripción; un cliente que omita `version` recibe 400. | Media | Se documenta en DESIGN, README y OpenAPI; DTO `MoveGroupRequest` exige `version` (`REQUIRED` si falta); cubierto con pruebas y coherente con el bloqueo optimista de `app_group`. |
| RSK-095 | La autorización por rol/subárbol es puntual hasta HIST-015; la distinción 403 (`READER` escribe, usuario no aprobado) frente a 404 (sin rol/`NO_ACCESS`/fuera de subárbol) puede cambiar al unificar. | Media | Reglas explícitas en DESIGN/ADR-015 y pruebas; toda la comprobación queda aislada en `GroupAccessResolver` para sustituirla sin tocar API ni persistencia. |
| RSK-096 | Dos altas/movimientos concurrentes con el mismo nombre entre hermanos superan la comprobación previa y chocan con el índice único de BBDD. | Media | El adaptador traduce `DataIntegrityViolationException` de los índices únicos de nombre a `GroupNameDuplicatedException` (409 `GROUP_NAME_DUPLICATED`); pruebas de persistencia. |
| RSK-097 | Las pruebas de integración comparten PostgreSQL y pueden dejar grupos/usuarios/roles que contaminen otros tests. | Baja | Limpieza en `@AfterEach` de los datos creados (primero roles/usuarios, después grupos en orden hijo-padre), preservando el grupo raíz y los módulos semilla; nombres únicos por prueba. |
| RSK-098 | Testcontainers/`dind` no disponible o imagen de PostgreSQL no descargable. | Baja | Uso de `PostgresTestSupport` y `DOCKER_HOST=tcp://dind:2375`; si no se puede medir, hallazgo y el gate no se da por cumplido. |
| RSK-099 | Usuario `APPROVED` sin grupo (o con grupo inexistente) y rol `ADMIN` sobre `groups`: no tiene subárbol. | Baja | Se trata como alcance vacío y devuelve 404 `RESOURCE_NOT_FOUND`; documentado y probado. El grupo raíz no se puede eliminar ni mover. |

## Plan y etapas

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Extender dominio `Group` y excepciones/comandos manteniendo compatibilidad con HIST-009/011. | Backend |
| 2 | Añadir puertos y adaptadores de persistencia (grupos y usuarios) y traducción de unicidad. | Backend |
| 3 | Implementar `GroupAccessResolver` y `GroupManagementService` con wiring en `GroupConfiguration`. | Backend |
| 4 | Crear controlador, DTOs y mapper de `/api/v1/groups`; añadir códigos a `ErrorCode` y al catálogo; anotaciones OpenAPI. | Backend |
| 5 | Añadir/ampliar pruebas unitarias, integración (árbol de tres niveles, alcance, ciclos, borrados, paginación, OpenAPI) y ArchUnit; medir cobertura nueva ≥ 80 %. | Backend |
| 6 | Actualizar `backend/README.md` y `docs/adr/ADR-015.md`; revisar `docs/api/error-codes.md`. | Backend |
| 7 | `devops`: verificar en `dind` build y arranque healthy de los artefactos existentes, versiones/digests sin cambios, salud, arranque y 0 secretos; sección Operación del REPORT. | Backend/Operación |
| 8 | `verify` (gates 1–8, 11; 9–10 no aplican a Feature) y `review` (trazabilidad y ficha G2). | Backend |

Etapas: dev ✔ · devops: Sí (Feature siempre; sin cambios de config/Docker/dependencias, verifica artefactos existentes y mide versiones de imagen sin cambios, salud, tamaños, arranque y secretos en `dind`) · verify ✔ · review ✔.
