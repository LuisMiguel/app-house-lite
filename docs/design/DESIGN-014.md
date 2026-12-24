# DESIGN-014

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Construir la API REST de administración de usuarios bajo `/api/v1/users` (listado paginado con filtros, detalle con módulos, contador de pendientes, modificación, cambio de grupo, rol por módulo, aprobar, rechazar, reabrir, deshabilitar y rehabilitar), con autorización provisional por subárbol y rol `users`, tope de roles, protecciones de auto-deshabilitación/rol propio/último administrador y notificaciones por correo mediante puerto de dominio y SMTP configurado por variables de entorno. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | `users` (dominio, casos de uso, `UserAccessResolver`, persistencia, adaptador SMTP y API con 11 operaciones); `auth` (aviso de nuevo `PENDING` al registrarse); `shared/api/error` y `docs/api/error-codes.md` con cinco códigos nuevos; `pom.xml` (nueva dependencia gestionada `spring-boot-starter-mail`), `application.yml`, `docker-compose.yml` y `.env.example` (variables de correo); `backend/README.md`; `ADR-016`. Sin cambios de esquema/Flyway ni de endpoints previos (salvo el aviso de alta). |
| **Riesgos que aceptas** | RSK-100 (Media): autorización provisional de usuarios hasta HIST-015, aislada en `UserAccessResolver`. RSK-101 (Media): usuarios sin grupo (`PENDING`/`REJECTED`) visibles solo por actores con alcance sobre el grupo raíz. RSK-102 (Media): nueva dependencia `spring-boot-starter-mail` (versión gestionada por Spring Boot 4.2.1); la consulta OSV de control no se pudo ejecutar en esta sesión por restricción de shell, la ejecutan `devops`/`verify`. RSK-103 (Media): guardado de usuario y roles sin transacción común; validaciones previas e idempotencia. RSK-104 (Baja): envío de correo síncrono con timeouts de 5 s y fallo solo registrado en log. RSK-105 (Baja): servidor SMTP simulado propio en pruebas sin dependencia nueva. RSK-106 (Baja): limpieza de datos de prueba compartidos. RSK-107 (Baja): Testcontainers/`dind` no disponible. RSK-108 (Baja): sin administradores en el grupo raíz no se envía aviso de pendiente. |
| **Te señalo** | ADR-016 (autorización provisional, tope de roles y notificaciones por puerto de dominio). Nueva dependencia `spring-boot-starter-mail` sin versión explícita (la gestiona el padre Spring Boot 4.2.1): no se fijan versiones nuevas de librerías ni imágenes. La consulta OSV de control (`log4j-core 2.14.1` + nueva dependencia) no se pudo ejecutar en esta sesión (`Permission denied: shell` para `curl`/`python3`, precedente RSK-037/RSK-059); `devops` y `verify` deben ejecutarla (gate 7) y cualquier aviso crítico/alto bloquea. Las pruebas usarán un servidor SMTP simulado en código de test (sin GreenMail ni versión adicional). Orden estándar de etapas sin desviaciones. Sin excepciones previstas. La rama `feature/HIST-014-user-administration` parte de `feature/HIST-013-group-management` porque HIST-014 depende de HIST-013, aún no integrada en `master`. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | **Aprobado** · Responsable: persona responsable de G1 (respuesta explícita en esta sesión) · 2026-12-24 · Sin cambios |

## Metadatos

Origen: `docs/backlog/HIST-014.md` · Loop: Feature · Modo: Completo · Rama: `feature/HIST-014-user-administration` (desde `feature/HIST-013-group-management`) · PR: pendiente (se abrirá tras el primer commit de `dev`) · ADR: `docs/adr/ADR-016.md` · Fecha: 2026-12-24

## Alcance

Incluido: API REST de administración de usuarios bajo `/api/v1/users` (listado paginado con filtros por estado y grupo, detalle, contador de pendientes, `PATCH` de nombre/apellidos con `version`, cambio de grupo con `version`, cambio de rol por módulo, aprobar, rechazar, reabrir, deshabilitar y rehabilitar), transiciones de estado, asignación de grupo y roles por módulo, reglas de alcance por subárbol, tope de roles, protecciones propias y del último administrador, correo de bienvenida y aviso de nuevos pendientes mediante puerto de dominio, pruebas con servidor SMTP simulado, OpenAPI generado desde código, catálogo de errores, JaCoCo y configuración SMTP por variables de entorno.

Excluido: frontend, plantillas de correo avanzadas (se usan mensajes de texto plano), auditoría (HIST-016), motor de autorización transversal (HIST-015), cambios de esquema/BBDD o migraciones Flyway, cambios en endpoints existentes más allá del aviso de alta `PENDING` en el login, y cualquier ampliación de criterios de aceptación.

## Situación actual · Análisis

El backend ya dispone de arquitectura hexagonal por dominios (`users`, `groups`, `modules`, `auth`, `shared`), seguridad por sesión con CSRF, errores uniformes (`ErrorCode`, `ApiException`), bloqueo optimista con `@Version` y `saveAndFlush`, y pruebas sobre PostgreSQL efímero (`PostgresTestSupport`). En `users` existen `User` (estado, grupo, `version`), `UserStatus`, `ModuleRole`, `UserModuleRole`, `UserRepository`, `UserModuleRoleRepository`, `UserVisibleModulesService` y `UserModulesController`; en `groups` existe `GroupAccessResolver` como referencia de autorización provisional por subárbol (ADR-015) y `GroupRepository.findSubtreeIncludingSelf`; en `modules` existe `DeclaredModule.USERS` y `ModuleRepository.findAll`. Todo usuario estándar inicia en `PENDING` sin grupo; al aprobarse recibe grupo y roles; la sesión HTTP solo guarda el email, por lo que los servicios releen estado, grupo y roles en cada petición. No existe aún API de administración de usuarios, ni puerto/adaptador de correo, ni dependencia de mail; `V1`/`V2`/`V3` ya cubren `app_user` (con `version`), `user_module_role`, el grupo raíz y los módulos semilla `users`, `groups`, `modules` y `access-logs`.

## Solución (Completo)

### 1. Dominio `users` (Java puro)

- `User`: operaciones de dominio que validan la transición y fijan la versión esperada cuando aplica:
  - `withDetails(firstName, lastName, int version)` para `PATCH` (conserva email, estado, grupo, fechas; valida nombre/apellidos no vacíos mediante el constructor).
  - `changeGroup(Long groupId, int version)` (grupo obligatorio; solo permitido en `APPROVED`/`DISABLED`; si no, `InvalidStateTransitionException`).
  - `approve(Long groupId, Instant approvedAt)` (`PENDING` → `APPROVED`, exige grupo y fija `approvedAt`; otra transición → `InvalidStateTransitionException`).
  - `reject()` (`PENDING` → `REJECTED`; deja grupo y `approvedAt` nulos).
  - `reopen()` (`REJECTED` → `PENDING`; deja grupo y `approvedAt` nulos).
  - `disable()` (`APPROVED` → `DISABLED`; conserva grupo, roles y `approvedAt`).
  - `enable()` (`DISABLED` → `APPROVED`; conserva grupo, roles y `approvedAt`).
- Modelos de apoyo en `users.domain.model`: `UserPage` (contenido, página, tamaño, totales), `UserQuery` (estado opcional, grupos visibles, incluir usuarios sin grupo, filtro exacto de grupo opcional), `UserDetail(User user, List<UserModuleEntry> modules)` y `UserModuleEntry(code, name, role)`.
- Excepciones de dominio en `users.domain.model`: `UserAccessDeniedException` (403), `UserAccessUnavailableException` (404), `UserNotFoundException` (404), `InvalidStateTransitionException` (409), `RoleExceedsOwnException` (403), `SelfDisableForbiddenException` (409), `SelfRoleReductionForbiddenException` (409) y `LastAdminProtectedException` (409).
- Puerto de entrada `users.domain.port.in.UserAdministrationUseCase` con: `listUsers`, `getUser`, `updateUser`, `changeGroup`, `changeModuleRole`, `approveUser`, `rejectUser`, `reopenUser`, `disableUser`, `enableUser` y `pendingCount`. Comando `UpdateUserCommand(firstName, lastName, version)`.
- Puerto de salida `users.domain.port.out.UserNotificationPort`: `sendApprovalNotice(User user)` y `sendPendingUserNotice(User pendingUser, List<User> adminRecipients)`. Contrato: no propaga fallos; el adaptador registra el error.

### 2. Persistencia y puertos

- `UserRepository`: añadir `findVisible(UserQuery query, int page, int size)`, `countVisible(UserQuery query)` y `findApprovedAdminsForModuleInGroup(String moduleCode, Long groupId)` (usuarios `APPROVED` con rol `ADMIN` en `moduleCode` y `group_id = groupId`, ordenados por `id`). El listado y el conteo filtran en BBDD por estado opcional y grupo exacto opcional, con condición de visibilidad `(group_id IN (:visibleGroupIds) OR (:includeWithoutGroup = true AND group_id IS NULL))` y orden determinista por `id`; `page`/`size` validados en el servicio (`page >= 0`, `1 <= size <= 100`, por defecto `0`/`20`).
- `UserModuleRoleRepository`: añadir `upsert(UserModuleRole)` (insert/update del rol de `(user_id, module_id)`, en JPA con `INSERT ... ON CONFLICT (user_id, module_id) DO UPDATE`, porque la entidad compuesta se inserta como nueva), `deleteByUserIdAndModuleId(Long userId, Long moduleId)` y `deleteByUserId(Long userId)`, y `existsApprovedAdminForModuleExcluding(String moduleCode, Long excludedUserId)` (existe otro usuario `APPROVED` con rol `ADMIN` en ese módulo, excluyendo al indicado). Mantener `findByUserId`, `existsAdminForModule` y `save` existentes.
- Adaptadores `UserSpringDataRepository`/`UserPersistenceAdapter` y `UserModuleRoleSpringDataRepository`/`UserModuleRolePersistenceAdapter` implementan lo anterior. Sin cambios en entidades JPA ni en migraciones Flyway.

### 3. Autorización provisional (`users.application`)

- `UserAccessResolver` (`users.application.service`, mismo patrón que `GroupAccessResolver` y punto único de sustitución para HIST-015):
  - Resuelve el actor por email normalizado; email inválido/inexistente o usuario no `APPROVED` → `UserAccessDeniedException` (403 `FORBIDDEN`).
  - Rol del actor sobre el módulo `users` (`DeclaredModule.USERS.code()`): ausencia de fila o `NO_ACCESS` → `UserAccessUnavailableException` (404 `RESOURCE_NOT_FOUND`); `READER` solo lectura; cualquier mutación exige `ADMIN` (si `READER`, `UserAccessDeniedException` → 403).
  - Alcance del actor: subárbol de su grupo (`findSubtreeIncludingSelf`); si no tiene grupo o el subárbol está vacío → 404. Un grupo objetivo debe existir y estar en el subárbol; si no → 404.
  - Visibilidad de usuarios: objetivo con grupo → su grupo debe estar en el subárbol; objetivo sin grupo (`PENDING`/`REJECTED`) → el subárbol debe contener el grupo raíz (`findRoot`), es decir, el actor debe tener alcance sobre la raíz. Si no es visible → 404 `RESOURCE_NOT_FOUND`.
  - `READER` puede `GET` listado, detalle y contador; no puede aprobar, rechazar, reabrir, deshabilitar, rehabilitar, modificar, cambiar grupo ni rol.

### 4. Caso de uso `UserAdministrationService`

Servicio Java puro con dependencias `UserRepository`, `UserModuleRoleRepository`, `GroupRepository`, `ModuleRepository`, `UserNotificationPort`, `Clock` y `UserAccessResolver`. Reglas y errores por operación (tras autorización y visibilidad):

- **Listado** (`status`, `groupId`, `page`, `size`): valida paginación (400 `VALIDATION_ERROR` si no); si `groupId` viene y no está en el subárbol → 404; devuelve página de usuarios visibles ordenada por `id`. Filtro de estado exacto; filtro de grupo exacto (excluye usuarios sin grupo).
- **Detalle** `GET /{id}`: datos del usuario, `version` y `modules`: todos los módulos con `active = true` ordenados por `code`, con `code`, `name` y rol del usuario (`NO_ACCESS` si no hay fila; para `PENDING` y `REJECTED` todos `NO_ACCESS`). No exige rol alguno en el módulo `modules`.
- **Contador** `GET /pending-count`: cuenta los usuarios `PENDING` visibles para el actor (misma condición de visibilidad) y devuelve `{"count": n}`.
- **Modificar** `PATCH /{id}`: `firstName`/`lastName` opcionales (al menos uno; si viene, no vacío y con máximos 120/200), `version` obligatoria; aplica `withDetails` con la versión recibida y guarda; versión obsoleta → 409 `OPTIMISTIC_LOCK_CONFLICT`.
- **Cambiar grupo** `PUT /{id}/group`: exige `groupId` y `version`; el usuario debe estar `APPROVED` o `DISABLED` (si no → 409 `INVALID_STATE_TRANSITION`); grupo destino visible (si no → 404); aplica `changeGroup(groupId, version)` y guarda; versión obsoleta → 409.
- **Cambiar rol** `PUT /{id}/modules/{moduleCode}/role`: exige `role` no nulo; el módulo debe existir y estar activo (si no → 404); el usuario debe estar `APPROVED` o `DISABLED` (si no → 409); reglas de tope y protecciones:
  - Rol del actor en ese módulo (`NO_ACCESS` si no hay fila) y rol actual del objetivo (`NO_ACCESS` si no hay fila). Si el rol actual del objetivo es superior al del actor → 403 `ROLE_EXCEEDS_OWN`. Si el rol nuevo es superior al del actor → 403 `ROLE_EXCEEDS_OWN`.
  - Si el objetivo es el propio actor, el módulo es `users` y el rol nuevo no es `ADMIN` → 409 `SELF_ROLE_REDUCTION_FORBIDDEN`.
  - Si el módulo es `users`, el objetivo tiene rol `ADMIN`, su estado es `APPROVED`, el rol nuevo no es `ADMIN` y no existe otro `ADMIN` aprobado del módulo `users` → 409 `LAST_ADMIN_PROTECTED`.
  - Aplica el rol: `NO_ACCESS` elimina la fila; `READER`/`ADMIN` hace `upsert`.
- **Aprobar** `POST /{id}/approve`: cuerpo con `groupId` obligatorio y `modules` opcional (`Map<String, ModuleRole>`); `groupId` ausente/nulo → 400 `VALIDATION_ERROR` con `fieldErrors` (`groupId`, `REQUIRED`). Estado debe ser `PENDING` (si no → 409 `INVALID_STATE_TRANSITION`). Grupo destino visible (si no → 404). Para cada entrada del mapa: código de módulo existente y activo (si no → 404); rol no nulo; si el rol es mayor que el del actor en ese módulo → 403 `ROLE_EXCEEDS_OWN`; las entradas `NO_ACCESS` se ignoran. Guarda el usuario con `approve(groupId, clock.instant())`; sustituye sus roles (`deleteByUserId` y `upsert` solo de roles distintos de `NO_ACCESS`; los módulos no indicados quedan en `NO_ACCESS`); después envía el correo de bienvenida (fallo capturado y registrado, sin revertir).
- **Rechazar** `POST /{id}/reject`: `PENDING` → `REJECTED` (otra → 409); deja grupo y `approvedAt` nulos y elimina roles; sin correo.
- **Reabrir** `POST /{id}/reopen`: `REJECTED` → `PENDING` (otra → 409); deja sin grupo, `approvedAt` nulo y elimina todos los roles; después envía el aviso de usuario pendiente a los administradores del módulo `users` con alcance sobre el grupo raíz (fallo capturado y registrado, sin revertir).
- **Deshabilitar** `POST /{id}/disable`: `APPROVED` → `DISABLED` (otra → 409); si el objetivo es el propio actor → 409 `SELF_DISABLE_FORBIDDEN`; si el objetivo es `ADMIN` aprobado de `users` y no existe otro `ADMIN` aprobado de `users` → 409 `LAST_ADMIN_PROTECTED`; guarda el nuevo estado (conserva grupo y roles).
- **Rehabilitar** `POST /{id}/enable`: `DISABLED` → `APPROVED` (otra → 409); conserva grupo, roles y `approvedAt`.
- Las acciones de estado no exigen `version` (convención de `docs/api/error-codes.md`); los conflictos concurrentes de guardado se traducen igualmente a 409 `OPTIMISTIC_LOCK_CONFLICT`. Los cambios de grupo, rol y deshabilitación se aplican en la siguiente petición del usuario afectado porque no hay caché de autorización en sesión.

### 5. Notificaciones por correo

- Adaptador `SmtpUserNotificationAdapter` en `users.infrastructure.notification` sobre `JavaMailSender` (auto-configuración de `spring-boot-starter-mail`): mensajes de texto plano en español; aprobación al email del usuario (indica que ya forma parte de la plataforma); aviso de nuevo `PENDING`/reapertura a los administradores indicados (un mensaje con todos los destinatarios; si la lista está vacía no se envía). Remitente `app.mail.from`.
- El adaptador captura cualquier excepción de envío, la registra en el log con SLF4J (tipo de aviso y, como máximo, id del usuario; nunca direcciones de correo, cuerpos ni credenciales) y no la propaga. El servicio y `GoogleAuthenticationService` envuelven además la resolución de destinatarios y la llamada al puerto en `try/catch (RuntimeException)` para garantizar que un fallo de correo no revierte ni altera la respuesta.
- Disparadores: alta de usuario `PENDING` en `GoogleAuthenticationService` (tras guardar el usuario, busca destinatarios con `findApprovedAdminsForModuleInGroup("users", rootGroup.id())` y llama a `sendPendingUserNotice`) y reapertura en `UserAdministrationService`. Aprobación en `UserAdministrationService`. Si falta el grupo raíz o no hay administradores, no se envía aviso y no se falla la operación.
- Configuración SMTP solo por variables de entorno en `application.yml`: `APP_MAIL_HOST` (`spring.mail.host`, defecto `localhost`), `APP_MAIL_PORT` (`spring.mail.port`, defecto `25`), `APP_MAIL_USERNAME`/`APP_MAIL_PASSWORD` (vacíos), `APP_MAIL_SMTP_AUTH` (defecto `false`), `APP_MAIL_STARTTLS` (defecto `false`), `APP_MAIL_FROM` (`app.mail.from`, defecto `no-reply@apphouse.local`) y timeouts SMTP fijos de 5 s. `docker-compose.yml` y `.env.example` documentan y pasan esas variables sin valores secretos.

### 6. API REST, DTOs, OpenAPI y errores

- `UserAdministrationController` bajo `/api/v1/users` (inyección por constructor, sin lógica de negocio, `Authentication.getName()` como actor, CSRF estándar para métodos de escritura, traducción de excepciones de dominio a `AccessDeniedException` o `ApiException`). Operaciones:
  | Método y ruta | Rol mínimo | Respuesta / errores |
  |---|---|---|
  | `GET /api/v1/users?status=&groupId=&page=&size=` | READER | 200 `UserPageResponse`; 400, 401, 403, 404 |
  | `GET /api/v1/users/pending-count` | READER | 200 `PendingCountResponse` `{"count": n}`; 401, 403, 404 |
  | `GET /api/v1/users/{id}` | READER | 200 `UserDetailResponse`; 401, 403, 404 |
  | `PATCH /api/v1/users/{id}` | ADMIN | 200 `UserDetailResponse`; 400, 401, 403, 404, 409 |
  | `PUT /api/v1/users/{id}/group` | ADMIN | 200 `UserDetailResponse`; 400, 401, 403, 404, 409 |
  | `PUT /api/v1/users/{id}/modules/{moduleCode}/role` | ADMIN | 200 `UserDetailResponse`; 400, 401, 403, 404, 409 |
  | `POST /api/v1/users/{id}/approve` | ADMIN | 200 `UserDetailResponse`; 400, 401, 403, 404, 409 |
  | `POST /api/v1/users/{id}/reject` | ADMIN | 200 `UserDetailResponse`; 401, 403, 404, 409 |
  | `POST /api/v1/users/{id}/reopen` | ADMIN | 200 `UserDetailResponse`; 401, 403, 404, 409 |
  | `POST /api/v1/users/{id}/disable` | ADMIN | 200 `UserDetailResponse`; 401, 403, 404, 409 |
  | `POST /api/v1/users/{id}/enable` | ADMIN | 200 `UserDetailResponse`; 401, 403, 404, 409 |
- DTOs con `jakarta.validation`: `UserResponse(id, email, firstName, lastName, status, groupId, createdAt, approvedAt, version)`; `UserDetailResponse` (mismos campos + `modules: List<UserModuleResponse(code, name, role)>`); `UserPageResponse(content, page, size, totalElements, totalPages)`; `PendingCountResponse(long count)`; `UpdateUserRequest(firstName opcional con `@Size(max=120)` y `@Pattern` no vacío, lastName opcional `@Size(max=200)` y `@Pattern` no vacío, `version @NotNull @Min(0)` y regla de al menos un nombre presente)`, `UpdateUserGroupRequest(groupId @NotNull, version @NotNull @Min(0))`, `UpdateUserModuleRoleRequest(role @NotNull)`, `ApproveUserRequest(groupId @NotNull, Map<String, @NotNull ModuleRole> modules opcional)`. Parámetros de paginación validados con `@Min(0)`/`@Min(1) @Max(100)`; `status` opcional validado con `@Pattern` y parseado a `UserStatus`; se añade a `GlobalExceptionHandler` el mapeo de `MethodArgumentTypeMismatchException` a 400 `MALFORMED_REQUEST` para no devolver 500 ante parámetros con tipo inválido.
- `ErrorCode` añade: `INVALID_STATE_TRANSITION` (409), `ROLE_EXCEEDS_OWN` (403), `SELF_DISABLE_FORBIDDEN` (409), `SELF_ROLE_REDUCTION_FORBIDDEN` (409) y `LAST_ADMIN_PROTECTED` (409); `docs/api/error-codes.md` documenta los cinco. Los 404 usan `RESOURCE_NOT_FOUND`; el 403 sin tope de rol usa `FORBIDDEN`; la validación usa `VALIDATION_ERROR` con `fieldErrors`.
- Anotaciones OpenAPI (`@Operation`, `@ApiResponse`, `@SecurityRequirement(name = "sessionCookie")`, esquema `ErrorResponse`) en las 11 operaciones; el contrato sigue generándose desde el código y una prueba de `/v3/api-docs` comprueba rutas y esquemas.

### 7. Configuración, dependencias y despliegue

- `backend/pom.xml`: añadir `org.springframework.boot:spring-boot-starter-mail` sin versión explícita (gestionada por el padre `4.2.1`). Sin dependencia de test nueva: las pruebas incluyen un servidor SMTP simulado local con sockets (`FakeSmtpServer`), que captura remitente, destinatarios, asunto y cuerpo, con puerto dinámico y respuestas SMTP mínimas (`220`, `EHLO`, `MAIL FROM`, `RCPT TO`, `DATA`, `QUIT`).
- `application.yml`: bloque `spring.mail.*` y `app.mail.from` con variables de entorno y timeouts; `src/test/resources/application.properties` fija por defecto host/puerto SMTP no alcanzables para que la suite existente no contacte con un SMTP real; la prueba de correo los sobrescribe con el puerto del servidor simulado.
- `docker-compose.yml` y `.env.example`: nuevas variables `APP_MAIL_HOST`, `APP_MAIL_PORT`, `APP_MAIL_USERNAME`, `APP_MAIL_PASSWORD`, `APP_MAIL_SMTP_AUTH`, `APP_MAIL_STARTTLS`, `APP_MAIL_FROM`, sin valores secretos reales. Sin cambios en `Dockerfile` ni en la imagen base; sin cambios de esquema.
- `UserConfiguration` registra `UserAdministrationUseCase`, `UserNotificationPort` y el adaptador; `AuthConfiguration` actualiza el wiring de `GoogleAuthenticationService` con `GroupRepository` y `UserNotificationPort`.

### 8. Pruebas (CA1, CA2–CA15)

- Dominio: `User` para todas las transiciones válidas e inválidas, `withDetails`/`changeGroup` con versión y conservación de campos; excepciones.
- Servicio unitario con mocks y `Clock` fijo: listado/filtros/paginación, detalle con módulos (`NO_ACCESS` por defecto y para `PENDING`/`REJECTED`), contador de pendientes, `PATCH`, cambio de grupo, cambio de rol, aprobar (con y sin mapa, mapa con `NO_ACCESS`, grupo ausente, módulo inexistente/inactivo), rechazar, reabrir (limpia grupo/roles y avisa), deshabilitar, rehabilitar, transiciones inválidas, alcance por subárbol y visibilidad de usuarios sin grupo, tope de roles en ambos sentidos, auto-deshabilitación, reducción de rol propio, último administrador, conflicto de versión propagado y fallo del puerto de correo sin revertir.
- Integración `UsersAdministrationApiIntegrationTest` (`@SpringBootTest`, `@AutoConfigureMockMvc`, perfil `local`, `PostgresTestSupport`) con sesión simulada y CSRF sobre árbol de grupos de al menos tres niveles y usuarios `ADMIN`/`READER`/`NO_ACCESS`/sin fila, incluyendo usuario raíz y de subárbol: cubre los 11 endpoints, códigos 400/401/403/404/409, códigos de error nuevos, filtros y paginación, contador, visibilidad de `PENDING`/`REJECTED`, alcance de grupos (asignar grupo fuera → 404), tope de roles, protecciones, conflicto de versión (dos modificaciones con la misma versión), cambios aplicados en la siguiente petición del afectado (`/api/v1/auth/me`, `/api/v1/me/modules` o `/api/v1/groups`), contrato `/v3/api-docs` con las 11 rutas y catálogo de errores.
- Correo: prueba de integración con `FakeSmtpServer` (puerto dinámico vía `@DynamicPropertySource`) que verifica recepción del correo de bienvenida al aprobar y del aviso a administradores del grupo raíz al registrarse un `PENDING` (login) y al reabrir; destinatario/remitente/asunto/cuerpo; un caso con SMTP caído (puerto cerrado) comprueba que la operación persiste y responde 200/403 según corresponda y que el fallo queda en el log. Prueba unitaria del adaptador con `JavaMailSender` fallando.
- Persistencia: ampliar `UserPersistenceIntegrationTest`/`UserModuleRolePersistenceIntegrationTest` y adaptadores para `findVisible`, `countVisible`, `findApprovedAdminsForModuleInGroup`, `existsApprovedAdminForModuleExcluding`, `upsert`, borrados y limpieza. Pruebas de mapper/controlador de DTOs y de validación. `ErrorCodesCatalogTest` cubre automáticamente los códigos nuevos; `HexagonalArchitectureTest` verifica que `users.domain` sigue aislado y que `users.application`/`users.infrastructure`/`auth.application` cumplen sus límites. Limpieza en `@AfterEach` de usuarios/roles/grupos creados sin tocar raíz, módulos semilla ni administrador inicial.
- Cobertura ≥ 80 % del código nuevo/modificado: JaCoCo genera CSV en `mvn verify` (ya configurado) y se comprueba con `scripts/jacoco-coverage.py` o new code.

### 9. Documentación (gate 11)

- `backend/README.md`: nuevos endpoints, reglas de visibilidad/alcance/tope/protecciones, correos y variables SMTP, pruebas e historial; `docs/api/error-codes.md`: cinco filas nuevas y códigos 403/409; `docs/adr/ADR-016.md`; historial con HIST-014.

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `users/domain/model/User.java` | Transiciones de estado, `withDetails`, `changeGroup`; conserva constructores compatibles. |
| `users/domain/model/*Exception.java`, `UserPage`, `UserQuery`, `UserDetail`, `UserModuleEntry`, `UpdateUserCommand` | Nuevos modelos y excepciones de dominio. |
| `users/domain/port/in/UserAdministrationUseCase.java` | Nuevo puerto de entrada (11 operaciones). |
| `users/domain/port/out/UserRepository.java`, `UserModuleRoleRepository.java` | Consultas de visibilidad/conteo, administradores por grupo, `upsert`, borrados y protección de último admin. |
| `users/domain/port/out/UserNotificationPort.java` | Nuevo puerto de notificaciones por correo. |
| `users/application/service/UserAccessResolver.java`, `UserAdministrationService.java` | Autorización provisional y caso de uso. |
| `users/infrastructure/persistence/*` | Implementación de consultas nuevas y upsert/borrados. |
| `users/infrastructure/notification/SmtpUserNotificationAdapter.java` | Adaptador SMTP con captura y log de fallos. |
| `users/api/UserAdministrationController.java`, `dto/*`, `mapper/*` | 11 endpoints, DTOs validados, mapper y OpenAPI. |
| `users/infrastructure/config/UserConfiguration.java`, `auth/infrastructure/config/AuthConfiguration.java` | Wiring de caso de uso, notificador y nuevos parámetros de autenticación. |
| `auth/application/service/GoogleAuthenticationService.java` (+ test) | Aviso de nuevo `PENDING` a administradores del grupo raíz tras guardar el usuario. |
| `shared/api/error/ErrorCode.java`, `GlobalExceptionHandler.java`, `docs/api/error-codes.md` | Cinco códigos nuevos y mapeo 400 de tipo de parámetro inválido. |
| `backend/pom.xml`, `application.yml`, `src/test/resources/application.properties`, `docker-compose.yml`, `.env.example`, `backend/README.md` | Dependencia gestionada de mail, configuración SMTP por entorno, documentación. |
| `backend/src/test/java/...` | Pruebas unitarias, integración, servidor SMTP simulado, persistencia, OpenAPI y ArchUnit. |
| Esquema BBDD / Flyway / imágenes / Dockerfile | Sin cambios. |
| `docs/adr/ADR-016.md` | Decisión de autorización provisional y notificaciones por puerto. |

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo (las cinco condiciones se evalúan igualmente):
- API pública: Sí (11 operaciones nuevas bajo `/api/v1/users`).
- Modelo de datos: No (se reutilizan `app_user` y `user_module_role`; sin migración).
- Seguridad: Sí (autorización por rol `users`, alcance por subárbol, tope de roles, protecciones y credenciales SMTP por entorno).
- Más de un módulo: Sí (`users` como dueño; lectura/escritura coordinada con `groups`, `modules` y disparo en `auth`).
- Merece ADR: Sí (ADR-016).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-100 | La autorización por rol/subárbol de usuarios es provisional hasta HIST-015 y puede cambiar al unificar el motor. | Media | Aislada en `UserAccessResolver`; reglas 403/404 explícitas en DESIGN/ADR-016 y pruebas; sustituible sin tocar API ni persistencia. |
| RSK-101 | Interpretación de visibilidad de usuarios sin grupo (`PENDING`/`REJECTED`): solo visibles para actores con alcance sobre el grupo raíz; el resto se rige por su grupo. | Media | Documentado en DESIGN/ADR-016, criterio 4 y pruebas de ambos tipos de actor; permite aprobar/reabrir sin filtrar usuarios ajenos. |
| RSK-102 | Nueva dependencia `spring-boot-starter-mail` (versión gestionada por Spring Boot 4.2.1) y consulta OSV de control no ejecutable en la sesión de architect (`Permission denied: shell`). | Media | Sin versión explícita fijada; `devops`/`verify` ejecutan OSV con control positivo sobre el árbol resuelto (gate 7); un aviso crítico/alto bloquea y devuelve a architect. |
| RSK-103 | La actualización del usuario y la sustitución de roles no comparten transacción; un fallo intermedio puede dejar estado parcial. | Media | Todas las validaciones se completan antes de escribir; el orden guarda usuario y luego roles; aprobar reemplaza roles de forma idempotente y reabrir los elimina, de modo que reintentar converge; cubierto con pruebas de servicio. |
| RSK-104 | El envío SMTP es síncrono y podría demorar la respuesta o fallar. | Baja | Timeouts SMTP fijos de 5 s; se envía después de persistir; cualquier fallo se captura, se registra en log sin datos sensibles y no revierte ni cambia la respuesta. |
| RSK-105 | El servidor SMTP simulado propio podría no implementar extensiones que JavaMail espere. | Baja | Implementa el diálogo SMTP estándar usado por `JavaMailSender` (EHLO/HELO, MAIL, RCPT, DATA, QUIT) en localhost con puerto dinámico; pruebas de recepción y de fallo; si falla, se ajusta solo el test, sin cambiar producción. |
| RSK-106 | Pruebas de integración sobre PostgreSQL compartido pueden contaminar datos de otros tests. | Baja | Limpieza en `@AfterEach` de usuarios/roles/grupos creados (roles antes de usuarios; nombres/emails únicos por prueba), preservando grupo raíz, módulos semilla y administrador inicial. |
| RSK-107 | Testcontainers/`dind` no disponible o imagen PostgreSQL no descargable. | Baja | Uso de `PostgresTestSupport` y `DOCKER_HOST=tcp://dind:2375`; si no se puede medir, hallazgo y gate no cumplido en `verify`. |
| RSK-108 | Si no existe grupo raíz o no hay administradores `APPROVED` con `ADMIN` en `users` en la raíz, el aviso de nuevo pendiente queda sin destinatarios. | Baja | No se envía correo y no se falla la operación; la semilla garantiza raíz y el administrador inicial existe; documentado y probado. |

## Plan y etapas

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Extender dominio `users` (transiciones, modelos, excepciones, comando) y puertos de persistencia/notificación, manteniendo compatibilidad. | Backend |
| 2 | Implementar persistencia nueva (`findVisible`, `countVisible`, administradores por grupo, `upsert`, borrados, último admin excluyente) y adaptador SMTP con configuración por entorno. | Backend |
| 3 | Implementar `UserAccessResolver` y `UserAdministrationService` con wiring en `UserConfiguration`; integrar el aviso de nuevo `PENDING` en `GoogleAuthenticationService` y `AuthConfiguration`. | Backend |
| 4 | Crear controlador, DTOs, mapper y anotaciones OpenAPI de 11 endpoints; añadir códigos a `ErrorCode` y `docs/api/error-codes.md`; mapeo 400 de tipo de parámetro. | Backend |
| 5 | Añadir pruebas unitarias, integración API, persistencia, SMTP simulado (éxito y fallo), contrato OpenAPI y ArchUnit; medir cobertura nueva ≥ 80 % con JaCoCo CSV. | Backend |
| 6 | Actualizar `backend/README.md`, `docker-compose.yml`, `.env.example` y `application.yml`; documentar `ADR-016`. | Backend/Operación |
| 7 | `devops`: construir imagen en `dind`, validar compose y arranque healthy; medir variables de correo sin secretos, versiones/digests sin cambios, salud, tamaños, arranque y 0 secretos; sección Operación del REPORT. | Operación |
| 8 | `verify` (gates 1–8, 11; 9–10 no aplican a Feature) y `review` (trazabilidad y ficha G2). | Backend |

Etapas: dev ✔ · devops: Sí (Feature siempre; cambia `pom.xml`, `application.yml`, `docker-compose.yml` y `.env.example`; mide build reproducible en `dind`, compose válido, salud/readiness, arranque, tamaños/límites, versiones/digests sin cambios, variables SMTP solo por entorno y 0 secretos en código/config/imagen) · verify ✔ · review ✔. Si hay despliegue, qué mide devops: versiones de imagen, salud, tamaños, arranque, ausencia de root y de secretos.

## Trazabilidad

| Criterio | Dónde se cubre |
|---|---|
| CA1, CA16 | Compilación y `mvn verify` con JaCoCo CSV; pruebas y cobertura nueva ≥ 80 % (secciones 8 y 9). |
| CA2 | Controlador y DTOs de los 11 endpoints (sección 6). |
| CA3, CA4, CA5 | `UserAccessResolver`, listado/visibilidad de sin grupo, detalle y `pending-count` (secciones 3 y 4). |
| CA6, CA7 | Aprobar y acciones de estado con transiciones en dominio y cuerpo validado (secciones 1 y 4). |
| CA8, CA9 | Alcance por subárbol y tope de roles en ambos sentidos (secciones 3 y 4). |
| CA10 | Protecciones de auto-deshabilitación, rol propio y último administrador (sección 4). |
| CA11 | Sin caché de autorización en sesión; prueba de siguiente petición (sección 8). |
| CA12 | Puerto `UserNotificationPort`, adaptador SMTP, disparadores y fallo no revertido/log (sección 5). |
| CA13 | `withDetails`/`changeGroup` con versión recibida y `@Version`/`saveAndFlush` → 409 `OPTIMISTIC_LOCK_CONFLICT` (secciones 1, 2, 4 y 8). |
| CA14 | Pruebas con servidor SMTP simulado y matriz de casos (sección 8). |
| CA15 | Anotaciones OpenAPI, prueba `/v3/api-docs` y `docs/api/error-codes.md` (sección 6). |
| CA17 | Configuración SMTP solo por variables de entorno y `.env.example` sin secretos (sección 7). |
