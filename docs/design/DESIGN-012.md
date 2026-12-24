# DESIGN-012

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Gestionar el catálogo de módulos ya sembrado por Flyway: `GET/PUT /api/v1/modules` (listar, consultar y editar nombre, descripción y `active` con `version`; código inmutable), `GET /api/v1/me/modules` (módulos activos con rol `READER`/`ADMIN`), protección de los cuatro módulos del sistema (`409 SYSTEM_MODULE_PROTECTED`), verificación al arrancar de que todo módulo declarado en código existe en BBDD y pruebas. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta se ejecuta hasta G2 sin más paradas. |
| **Qué cambia** | Dominio/aplicación/API de `modules` y consulta de módulos visibles en `users`; `GlobalExceptionHandler` mediante `ApiException` compartida; nuevo `ErrorCode.SYSTEM_MODULE_PROTECTED` y su fila en `docs/api/error-codes.md`; runner de verificación al arranque; `docs/adr/ADR-014.md`; README y pruebas. Sin migraciones nuevas, sin cambios de dependencias ni de imágenes. |
| **Riesgos que aceptas** | RSK-001 (Media): interpretación de "módulo oculto": los endpoints de gestión `/api/v1/modules` siguen mostrando inactivos a quien tiene rol en `modules` para poder reactivarlos; el ocultamiento se aplica en `/api/v1/me/modules` y en el futuro acceso por módulo. RSK-002 (Media): el conjunto de módulos declarados en código es el enum `DeclaredModule`; futuros módulos referenciados en código deberán añadirse a él y a una migración. RSK-003 (Media): la comprobación de rol sobre `modules` es provisional y se sustituye en HIST-015. RSK-005 (Media): conflicto optimista resuelto con `version` enviada y `saveAndFlush`/`@Version` de JPA. |
| **Te señalo** | **ADR-014** (catálogo de módulos: declaración en código, protección de sistema, visibilidad de inactivos y comprobación provisional de rol). Sin cambios de versiones de dependencias ni de imágenes, por lo que no aplica nueva consulta OSV. Orden estándar sin desviaciones: `dev → devops → verify → review → G2`. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Aprobado · Responsable: persona responsable de G1 · 2026-12-23 |

## Metadatos

Origen: `docs/backlog/HIST-012.md` · Loop: Feature (`/feature HIST-012`) · Modo: Completo · Rama: `feature/HIST-012-module-catalog` · PR: se abrirá tras el primer commit de `dev` · ADR: `docs/adr/ADR-014.md` · Fecha: 2026-12-23

DoR: cumple. Origen registrado con descripción, alcance incluido/excluido, 12 criterios de aceptación verificables, prioridad Alta y dependencias `HIST-009`, `HIST-010` y `HIST-011` implementadas en `master`. No falta información ni hay decisión pendiente de la persona.

## Alcance

Incluido: consulta y edición del catálogo de módulos existente (`/api/v1/modules`), edición limitada a `name`, `description` y `active` con `version` y código inmutable; protección de los módulos del sistema (`users`, `groups`, `modules`, `access-logs`); verificación al arrancar de los módulos declarados en código; endpoint `GET /api/v1/me/modules`; comprobación provisional de rol sobre el módulo `modules`; catálogo de códigos actualizado; pruebas unitarias, de integración y de contrato; documentación.

Excluido: crear o borrar módulos desde la API (solo Flyway); asignación de roles a usuarios (HIST-014); motor de autorización completo y su sustitución de la comprobación provisional (HIST-015); frontend; nuevas migraciones o datos semilla distintos de los ya existentes en `V2`; cambios de dependencias, Docker, compose o variables de entorno.

## Situación actual · Análisis

Base: `master` (HIST-009/010/011 implementadas). No existe `DESIGN-012.md` previo; se crea desde plantilla en la rama `feature/HIST-012-module-catalog`.

Estado relevante verificado en solo lectura:

- `app_module` existe desde `V1` con `code` único, `name`, `description`, `active`; `V2` siembra los cuatro módulos del sistema (`users`, `groups`, `modules`, `access-logs`); `V3` añade `version` con `@Version` en JPA y `version` en el record `Module`. `ModuleRepository` solo expone `findByCode`, `findAll` y `save`.
- No hay endpoints de módulos ni casos de uso de catálogo; `InitialAdminService` usa una constante `"users"` propia. `Module` no tiene operación de actualización y no existe la noción de módulo del sistema.
- `user_module_role` y `UserModuleRoleRepository.findByUserId` ya existen; `ModuleRole` (`NO_ACCESS`, `READER`, `ADMIN`) está en `users.domain.model` y la ausencia de fila equivale a `NO_ACCESS`.
- La sesión HTTP de Spring Security deja el email normalizado como principal; `UserRepository.findByEmail` resuelve el usuario y `AuthMeService` revalida `APPROVED`. No hay todavía una comprobación de acceso por módulo.
- `GlobalExceptionHandler` centraliza los errores con `ErrorCode`/`ErrorResponse`, mapea `OptimisticLockingFailureException`/`OptimisticLockException` a `409 OPTIMISTIC_LOCK_CONFLICT` y `AccessDeniedException` a `403 FORBIDDEN`; `docs/api/error-codes.md` se mantiene sincronizado por `ErrorCodesCatalogTest`. No existe `SYSTEM_MODULE_PROTECTED` ni un mecanismo para que los controladores devuelvan un `ErrorCode` de dominio sin acoplar `shared` a los dominios.
- `Spring Boot 4.2.1`/Java 21, hexagonal verificado por `HexagonalArchitectureTest`; no hay cambios de dependencias ni de imágenes en esta historia.

Decisiones de diseño relevantes en **ADR-014**: lista canónica de módulos declarados en código, protección de sistema, semántica de visibilidad de inactivos y ubicación de la comprobación provisional de rol.

## Solución (Completo)

### 1. Declaración en código y arranque coherente (CA7)

- Crear en `modules.domain.model` el enum `DeclaredModule` con los módulos declarados en código y su carácter de sistema: `USERS("users", true)`, `GROUPS("groups", true)`, `MODULES("modules", true)`, `ACCESS_LOGS("access-logs", true)`. Métodos `code()`, `system()` y `isSystemCode(String)` (o equivalente).
- Usar `DeclaredModule.USERS.code()` en `InitialAdminService` y `DeclaredModule.MODULES.code()` en la comprobación de acceso, eliminando literales duplicados.
- Crear un runner de arranque en `modules.infrastructure.bootstrap` (p. ej. `ModuleCatalogVerifier` como `ApplicationRunner`, con orden preferente sobre `InitialAdminRunner`) que lea los módulos de `ModuleRepository.findAll()` y, si falta alguno de `DeclaredModule.values()`, lance una excepción con mensaje claro que enumere los códigos ausentes (p. ej. `Missing modules declared in code: [modules, access-logs]`). Al fallar un `ApplicationRunner`, el arranque de Spring falla indicando cuál falta. No modifica datos; es idempotente.
- Los módulos se siguen creando exclusivamente por migraciones Flyway (`V2` ya cubre los cuatro del sistema; futuros módulos de negocio se añadirán con nuevas migraciones). No se añade migración nueva.

### 2. Dominio y casos de uso de módulos

- `Module`: añadir una operación de dominio para editar solo los campos mutables (`withDetails(name, description, active, version)` o equivalente) conservando `id` y `code` y validando `name` no vacío con las reglas ya existentes. El `code` nunca se modifica.
- Excepciones de dominio en `modules.domain.model`: `ModuleNotFoundException`, `SystemModuleProtectedException` y `ModuleAccessDeniedException`.
- Puertos de entrada en `modules.domain.port.in`: `ModuleCatalogUseCase` con `listModules(actorEmail)`, `getModule(actorEmail, code)` y `updateModule(actorEmail, code, ...)` (comando inmutable con `name`, `description`, `active`, `version`).
- Implementación en `modules.application.service.ModuleCatalogService` (Java puro, constructor injection). Resuelve el usuario autenticado por email (`UserRepository.findByEmail`), exige `APPROVED` (si no existe o no está aprobado: `ModuleAccessDeniedException` → 403 uniforme) y el rol sobre el módulo `modules` mediante `UserModuleRoleRepository.findByUserId`:
  - lectura (`list`, `get`): requiere `READER` o `ADMIN`; `NO_ACCESS`, ausencia de fila o no aprobado → `ModuleAccessDeniedException`.
  - modificación (`PUT`): requiere `ADMIN`; en otro caso `ModuleAccessDeniedException`.
  - La comprobación queda aislada en este servicio para que HIST-015 la sustituya sin tocar API ni persistencia.
- `updateModule`: busca el módulo por `code` (si no existe `ModuleNotFoundException` → 404 `RESOURCE_NOT_FOUND`); si se intenta desactivar (`active == false`) un módulo cuyo código es de sistema según `DeclaredModule.isSystemCode` lanza `SystemModuleProtectedException` → 409 `SYSTEM_MODULE_PROTECTED`; en otro caso construye el módulo actualizado con `version` igual a la recibida (no a la de BBDD) y lo guarda: si la versión está obsoleta, `@Version` + `saveAndFlush` producen conflicto optimista → 409 `OPTIMISTIC_LOCK_CONFLICT`. Los módulos de negocio pueden desactivarse y reactivarse.
- `listModules` devuelve todos los módulos including inactivos (orden determinista por código) para que quien administra pueda ver el estado y reactivar; `getModule` devuelve cualquier módulo existente por código. Detalle en ADR-014.

### 3. Módulos visibles del usuario (CA8)

- En `users` (dueño de `user_module_role`): `users.domain.port.in.UserModulesUseCase` y `users.domain.model.UserVisibleModule` (datos del módulo y su `ModuleRole`), implementado por `users.application.service.UserVisibleModulesService` (Java puro; depende de `UserRepository`, `UserModuleRoleRepository` y `ModuleRepository`).
- Resuelve el usuario por email y exige `APPROVED` (si no, `ModuleAccessDeniedException` → 403 uniforme). Lee `findByUserId`, obtiene todos los módulos y devuelve solo los módulos con `active == true` cuyo rol sea `READER` o `ADMIN`, con su rol. Filas `NO_ACCESS` y ausencia de fila se excluyen; un módulo inactivo se excluye aunque tenga rol `ADMIN` o `READER`. Orden determinista por código.

### 4. API REST y DTOs (CA3, CA4, CA5, CA6, CA8, CA9, CA10)

- `modules.api.ModuleController` bajo `/api/v1/modules` (DTOs y mapper propios; nunca entidades de dominio/JPA, sin lógica de negocio):
  - `GET /api/v1/modules` → 200 lista `ModuleResponse`; rol `READER` o `ADMIN` en `modules`.
  - `GET /api/v1/modules/{code}` → 200 `ModuleResponse`; mismo requisito; 404 si no existe.
  - `PUT /api/v1/modules/{code}` → 200 `ModuleResponse` con nueva `version`; rol `ADMIN` en `modules`; cuerpo `UpdateModuleRequest` con `name` (`@NotBlank`, `@Size(max=120)`), `description` (`@Size(max=500)`, opcional), `active` (`@NotNull`) y `version` (`@NotNull`, `@Min(0)`); el `code` no forma parte del cuerpo y no puede cambiarse; requiere sesión y token CSRF (comportamiento estándar de Spring Security para `PUT`); 400 `VALIDATION_ERROR` con `fieldErrors` si falta o es inválido algún campo (incluido `version` ausente → `REQUIRED`); 404 `RESOURCE_NOT_FOUND`; 409 `SYSTEM_MODULE_PROTECTED`; 409 `OPTIMISTIC_LOCK_CONFLICT`.
  - No se exponen `POST` ni `DELETE` (Spring responde 405 `METHOD_NOT_ALLOWED`); la API no crea ni borra módulos.
- `users.api.UserModulesController` en `GET /api/v1/me/modules` → 200 lista `MeModuleResponse` (id, code, name, description, active, version y `role`); requiere sesión aprobada, sin rol previo; 401/403 uniformes.
- `ModuleResponse`: `id`, `code`, `name`, `description`, `active`, `version`. `MeModuleResponse`: los mismos campos más `role`. Anotaciones OpenAPI (`@Operation`, `@ApiResponse`) con 200/400/401/403/404/409 y esquema `ErrorResponse`, `@SecurityRequirement(name = "sessionCookie")`; el contrato se genera desde código con springdoc y debe listar las cuatro operaciones.
- Traducción de errores en los controladores: capturan las excepciones de dominio y las convierten en `AccessDeniedException` de Spring Security (403 `FORBIDDEN` uniforme) o en una nueva `ApiException` de `shared.api.error` que porta un `ErrorCode` (`RESOURCE_NOT_FOUND`, `SYSTEM_MODULE_PROTECTED`). `GlobalExceptionHandler` añade un handler para `ApiException` que construye el `ErrorResponse` estándar; `shared` sigue sin depender de dominios. `ErrorCode` añade `SYSTEM_MODULE_PROTECTED(409, "Los módulos del sistema no se pueden desactivar")` y `docs/api/error-codes.md` su fila de 409.
- El principal de sesión (email) llega al caso de uso desde `Authentication`; no se acepta ningún email/rol de la petición.

### 5. Pruebas (CA1, CA2–CA9, CA11)

- Dominio: `DeclaredModule` (códigos, protección de sistema), `Module` (actualización conserva id/código y valida nombre).
- Servicios unitarios con mocks: `ModuleCatalogService` (list/get con `READER`/`ADMIN`, denegación con `NO_ACCESS`, ausencia de rol, usuario inexistente o no `APPROVED`; update con `ADMIN`; `READER` no modifica; 404; desactivación de módulo de sistema bloqueada y de negocio permitida; reactivación; versión enviada al guardar; código intacto) y `UserVisibleModulesService` (solo activos con `READER`/`ADMIN`, excluye `NO_ACCESS`, ausencia e inactivos con rol; usuario no aprobado/inexistente).
- Integración `@SpringBootTest` + `PostgresTestSupport` + MockMvc con sesión simulada y CSRF: `ModulesApiIntegrationTest` y `MeModulesApiIntegrationTest` cubriendo los códigos y estados anteriores, incluidas dos modificaciones concurrentes con la misma `version` (la segunda 409 `OPTIMISTIC_LOCK_CONFLICT`), `POST`/`DELETE` 405, `code` inmutable, módulo de negocio desactivado oculto en `/api/v1/me/modules` y visible en `/api/v1/modules`, sistema con 409 `SYSTEM_MODULE_PROTECTED` y las cuatro rutas del contrato OpenAPI `/v3/api-docs`.
- Arranque: prueba unitaria del verificador (falta un módulo → falla nombrando el código; están todos → no lanza) y prueba de contexto que reproduzca el fallo de arranque cuando falta un módulo declarado (por ejemplo `ApplicationContextRunner` o `SpringApplicationBuilder` con repositorio/esquema aislado), comprobando el mensaje con el código ausente.
- `GlobalExceptionHandlerTest` para `ApiException`; `ErrorCodesCatalogTest` valida automáticamente `SYSTEM_MODULE_PROTECTED` en el catálogo; `HexagonalArchitectureTest` ampliado a `modules.application`/`modules.api`/`users.api` según los límites usados.
- `./mvnw verify` en `backend/` debe generar el CSV de JaCoCo y mantener cobertura ≥ 80 % del código nuevo (y la global ya exigida). Los datos de negocio de prueba se limpian tras cada test para no afectar a la suite compartida.

### 6. Documentación (gate 11)

- `backend/README.md`: arquitectura de los nuevos componentes (`DeclaredModule`, casos de uso, controllers, verificador), endpoints `/api/v1/modules` y `/api/v1/me/modules`, reglas de sistema/visibilidad/roles, error `SYSTEM_MODULE_PROTECTED`, verificación al arranque, pruebas e historial. `docs/api/error-codes.md`: nueva fila 409. `docs/adr/ADR-014.md`: decisión y consecuencias.
- Sin variables de entorno nuevas ni secretos.

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `modules/domain/model/DeclaredModule.java` | Nuevo enum con módulos declarados en código (`users`, `groups`, `modules`, `access-logs`) y marca de sistema. |
| `modules/domain/model/Module.java` | Operación de actualización de campos mutables conservando `id`/`code`. |
| `modules/domain/model/*Exception.java` | Nuevas `ModuleNotFoundException`, `SystemModuleProtectedException`, `ModuleAccessDeniedException`. |
| `modules/domain/port/in/ModuleCatalogUseCase.java` | Nuevo puerto de casos de uso (listar, consultar, modificar). |
| `modules/application/service/ModuleCatalogService.java` | Nuevo servicio con comprobación provisional de rol sobre `modules`, protección de sistema y versión. |
| `modules/api/ModuleController.java`, DTOs y mapper | Nuevos endpoints `GET/PUT /api/v1/modules` y `GET /api/v1/modules/{code}` con OpenAPI. |
| `modules/infrastructure/bootstrap/ModuleCatalogVerifier.java` y configuración | Nuevo runner de arranque que falla si falta un módulo declarado en código. |
| `users/domain/port/in/UserModulesUseCase.java`, `UserVisibleModule.java` | Nuevo caso de uso y modelo de módulos visibles con rol. |
| `users/application/service/UserVisibleModulesService.java` | Servicio de `GET /api/v1/me/modules` (activos + roles `READER`/`ADMIN`). |
| `users/api/UserModulesController.java`, DTO y mapper | Nuevo endpoint `GET /api/v1/me/modules` con OpenAPI. |
| `shared/api/error/ApiException.java`, `ErrorCode.java`, `GlobalExceptionHandler.java` | `ApiException` para mapear códigos desde API; nuevo `SYSTEM_MODULE_PROTECTED`; handler en el advice. |
| `users/application/service/InitialAdminService.java` | Usa `DeclaredModule.USERS.code()` en lugar del literal. |
| `docs/api/error-codes.md` | Fila `SYSTEM_MODULE_PROTECTED` (409). |
| `docs/adr/ADR-014.md` | Decisión de catálogo, sistema, visibilidad y rol provisional. |
| `backend/README.md` | Documentación de API, reglas, arranque, errores y pruebas. |
| `backend/src/test/java/**` | Nuevas pruebas unitarias, integración MockMvc/Testcontainers, contexto de arranque, OpenAPI, handler y ArchUnit. |

APIs nuevas: `GET /api/v1/modules`, `GET /api/v1/modules/{code}`, `PUT /api/v1/modules/{code}`, `GET /api/v1/me/modules`. Cambio de contrato: nuevo código de error `SYSTEM_MODULE_PROTECTED` (409). Datos: sin migración ni cambio de esquema; se usan `app_module`, `user_module_role` y la semilla `V2` existentes.

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo (condiciones de escalado evaluadas igualmente):
- API pública: Sí (cuatro operaciones nuevas y un código de error nuevo).
- Modelo de datos: No (sin tablas, columnas ni migraciones; el código es inmutable y los datos semilla ya existen).
- Seguridad: Sí (autorización provisional por rol sobre `modules` y revalidación de usuario `APPROVED`).
- Más de un módulo: Sí (`modules`, `users`, `shared`, `docs`).
- Merece ADR: Sí → `ADR-014`.

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-001 | Interpretación de módulo inactivo "oculto para todos": si `/api/v1/modules` lo ocultara, no se podría reactivar por API. | Media | Decisión explícita en ADR-014: gestión muestra inactivos a roles de `modules`; `/api/v1/me/modules` y acceso futuro los ocultan siempre; pruebas de ambos casos. |
| RSK-002 | El código declara módulos en un enum que debe mantenerse alineado con BBDD. | Media | Una sola fuente (`DeclaredModule`) para protección y verificación al arranque; fallo de arranque con códigos ausentes; documentado para futuras migraciones. |
| RSK-003 | La comprobación de acceso sobre `modules` es puntual y se sustituye en HIST-015. | Media | Aislada en `ModuleCatalogService`/puerto de entrada; pruebas de todos los roles; documentada como provisional. |
| RSK-005 | Conflicto optimista si se guarda con la versión de BBDD en vez de la recibida. | Media | Se conserva la `version` enviada en el módulo a guardar; `@Version` + `saveAndFlush`; prueba de dos modificaciones concurrentes con 409. |
| RSK-006 | El `PUT` requiere CSRF y puede fallar en clientes que no lo envían. | Baja | Comportamiento coherente con `logout`; documentado en README y cubierto en pruebas con y sin CSRF. |
| RSK-007 | Las pruebas de integración comparten PostgreSQL y los módulos de prueba podrían contaminar otros tests. | Baja | Limpieza de filas de prueba por código en `@AfterEach` y no modificar los cuatro módulos semilla. |
| RSK-008 | Testcontainers/`dind` no disponible para las pruebas de integración. | Baja | Uso de `PostgresTestSupport` existente con `DOCKER_HOST=tcp://dind:2375`; si no es medible, hallazgo y el gate no se da por cumplido. |

## Plan y etapas

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Crear `DeclaredModule`, operaciones/validaciones de `Module`, excepciones de dominio y centralizar `InitialAdminService` en el enum. | Backend |
| 2 | Implementar `ModuleCatalogUseCase`/`ModuleCatalogService` (roles provisionales, protección de sistema, versión) y `UserModulesUseCase`/`UserVisibleModulesService`. | Backend |
| 3 | Implementar `ModuleController` (`GET/PUT /api/v1/modules`), `UserModulesController` (`GET /api/v1/me/modules`), DTOs/mappers y OpenAPI; `ApiException`, `SYSTEM_MODULE_PROTECTED` y handler; actualizar `docs/api/error-codes.md`. | Backend |
| 4 | Implementar y cablear `ModuleCatalogVerifier` de arranque; actualizar `HexagonalArchitectureTest`. | Backend |
| 5 | Añadir pruebas unitarias, integración con PostgreSQL/MockMvc/CSRF, conflicto optimista, visibilidad, arranque, OpenAPI y catálogo; actualizar README y ADR. | Backend / documentación |
| 6 | Ejecutar `./mvnw verify` y corregir hasta compilar, pasar todas las pruebas, generar CSV JaCoCo y alcanzar ≥ 80 % de cobertura del código nuevo. | Backend |
| 7 | `devops`: medir en `dind` el despliegue con los artefactos existentes y registrar en la sección Operación del REPORT. | Operación |
| 8 | `verify`: ejecutar gates 1–11 con evidencia y escribir sus secciones del REPORT. | Backend |
| 9 | `review`: revisar trazabilidad, coherencia y preparar ficha G2. | Backend |

Etapas: `dev` ✔ · `devops`: Sí (Feature siempre; verifica que el arranque, el verificador de módulos y la API nueva funcionan sobre la imagen y compose existentes) · `verify` ✔ · `review` ✔.

Qué debe medir `devops` (daemon `dind`, sin cambiar Dockerfile, compose, versiones ni imágenes): build reproducible de la imagen del backend y tamaño resultante; etiquetas/digests de imágenes base y de `postgres:17.6-alpine@sha256:…` sin cambios; configuración válida de `docker-compose.yml`; arranque del contenedor con PostgreSQL y Flyway aplicando `V1`–`V3`; usuario no root (`10001`), `read_only` y ausencia de secretos en imagen/historial/compose/`.env.example`; healthcheck `/actuator/health/readiness` en `healthy` tras el arranque (el nuevo verificador no rompe el arranque con la semilla); recuperación tras reinicio; respuestas observadas sin sesión de `GET /api/v1/modules` y `GET /api/v1/me/modules` (`401 UNAUTHENTICATED` con `ErrorResponse` uniforme); `GET /api/v1/ping` 200; que `/v3/api-docs` sigue deshabilitado por defecto y que el arranque falla con mensaje que nombra el módulo si se elimina de la BBDD una fila de módulo declarado (si es viable en `dind`; si no, se registra como no medido).

Orden estándar: `dev → devops → verify → review → G2`. No hay desviación que requiera cambiar el orden.

## Trazabilidad

Origen `docs/backlog/HIST-012.md` → decisiones en `docs/adr/ADR-014.md` y este DESIGN → implementación y pruebas en `backend/` + `docs/api/error-codes.md` + `backend/README.md` → REPORT-012.
