# DESIGN-011

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Añadir un código estable, `status` y detalle por campo a todas las respuestas de error, publicar su catálogo, versionar `app_user`/`app_group`/`app_module` con `@Version` y mapear conflictos de versión a `409 OPTIMISTIC_LOCK_CONFLICT`, documentando la convención de `version` para los endpoints de modificación. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | `shared/api/error` y el contrato OpenAPI; migración Flyway `V3`; dominios, entidades JPA, mappers y adaptadores de `users`, `groups` y `modules`; DTOs de `/api/v1/auth/me`; `docs/api/error-codes.md` y README. La resolución de los conflictos de `backend/pom.xml` y `backend/README.md` ya fue aportada en G1. |
| **Riesgos que aceptas** | RSK-001 (Media): los códigos existentes `NOT_FOUND` y `ACCESS_DENIED` pasan a `RESOURCE_NOT_FOUND` y `FORBIDDEN`; cambio exigido por el criterio 4 y cubierto con tests y catálogo. RSK-002 (Media): añadir `version` a los modelos de dominio cambia sus constructores; se mantienen constructores sobrecargados sin `version` (valor 0) para no romper usos existentes. RSK-003 (Baja): exponer `version` en `/api/v1/auth/me` añade campos aditivos al JSON. |
| **Te señalo** | ADR-013 (contrato de errores y bloqueo optimista). Sin cambios de versiones de dependencias ni de imágenes. Los marcadores de conflicto de `pom.xml`/`README.md` ya están resueltos en el árbol de trabajo. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | La persona que responde · 2026-12-22 · Aprobado con cambios: se corrige `backend/pom.xml` y `backend/README.md` ya no tiene marcadores de conflicto. |

## Metadatos

Origen: `docs/backlog/HIST-011.md` · Loop: Feature · Modo: Completo · PR: pendiente (se abrirá tras el primer commit de dev) · ADR: ADR-013 · Fecha: 2026-12-22

DoR: cumple. Hay origen registrado, alcance incluido/excluido, criterios de aceptación verificables y dependencias HIST-001/HIST-009 ya implementadas en `master`. No hay decisión pendiente de la persona.

## Alcance

Incluido: campo `code` estable, `status` y `fieldErrors` en todas las respuestas de error del `@RestControllerAdvice` y de `ApiErrorController`; catálogo documentado de códigos; columna `version` en `app_user`, `app_group` y `app_module` mediante migración Flyway `V3`; `@Version` en JPA y `version` como valor simple en dominio; mapeo de conflictos de versión a `409 OPTIMISTIC_LOCK_CONFLICT`; esquema OpenAPI con el error y el campo `version`; convención documentada para endpoints de modificación; pruebas. Los conflictos preexistentes de `backend/pom.xml` y `backend/README.md` fueron resueltos en G1.

Excluido: frontend; endpoints CRUD de usuarios/grupos/módulos (pertenecen a HIST-012 y siguientes); códigos específicos de otras historias; cambios de dependencias, Docker, compose o variables de entorno.

## Situación actual · Causa raíz (Bugfix) · Línea base (Refactor)

- `ErrorResponse` expone `code`, `message`, `details`, `timestamp` y `path`, pero no `status` ni `fieldErrors`; los códigos no están centralizados ni catalogados y dos de ellos (`NOT_FOUND`, `ACCESS_DENIED`) no siguen los nombres mínimos de HIST-011.
- Los errores de validación solo exponen `field`, `message` en `details`, sin código por campo.
- Ninguna de las tablas `app_user`, `app_group`, `app_module` tiene columna `version`; el dominio no maneja versión y JPA no aplica bloqueo optimista. No hay handler para conflictos de versión.
- La API actual solo expone `ping` y `auth`; todavía no existen endpoints que modifiquen entidades con cuerpo. HIST-011 deja fijada la convención, y el campo `version` se hace visible ya en los DTOs existentes de usuario y grupo (`/api/v1/auth/me`) y en la documentación.
- Los marcadores de conflicto que `master` (commit `321e9b9`) dejó en `backend/pom.xml` y `backend/README.md` se corrigieron durante G1 como cambio solicitado por la persona responsable; `dev` debe conservarlos en su commit.

## Solución

### 1. Contrato de error uniforme

- Crear `ErrorCode` (enum en `shared/api/error`) con código, estado HTTP y mensaje en español. Valores mínimos: `VALIDATION_ERROR` (400), `MALFORMED_REQUEST` (400), `UNAUTHENTICATED` (401), `FORBIDDEN` (403), `RESOURCE_NOT_FOUND` (404), `METHOD_NOT_ALLOWED` (405), `OPTIMISTIC_LOCK_CONFLICT` (409), `UNSUPPORTED_MEDIA_TYPE` (415), `INTERNAL_ERROR` (500). Los 5xx usan `INTERNAL_ERROR` sin exponer detalles internos.
- `ErrorResponse` pasa a incluir `status` (entero HTTP), `code`, `message`, `details`, `fieldErrors`, `timestamp` y `path`. Se conservan los campos de HIST-001. `details` y `fieldErrors` son siempre listas no nulas (vacías si no aplican).
- Crear `FieldErrorDetail` con `field`, `code`, `message`. Crear `FieldErrorCode` con `REQUIRED`, `SIZE`, `PATTERN`, `INVALID_VALUE`.
- `GlobalExceptionHandler` y `ApiErrorController` obtienen código, estado y mensaje desde `ErrorCode`, de modo que toda respuesta (400, 401, 403, 404, 405, 409, 415 y 5xx) incluye `status`, `code` y `message`. En `/error` se preservan rutas, verbos, estados y mensajes actuales; solo cambian los campos exigidos por HIST-011 (`status`, `fieldErrors` y los códigos mínimos `RESOURCE_NOT_FOUND`/`FORBIDDEN` cuando correspondan).
- Mensaje de validación en español (p. ej. `Error de validación`); el resto de mensajes de `/error` mantiene el texto actual.

### 2. Detalle de validación por campo

- En `MethodArgumentNotValidException`, además de `details`, construir `fieldErrors` desde los `FieldError` de Spring: `field`, `code` traducido (`NotNull`/`NotBlank`/`NotEmpty` → `REQUIRED`; `Size`/`Min`/`Max`/`Length` → `SIZE`; `Pattern`/`Email` → `PATTERN`; resto incluyendo `typeMismatch` → `INVALID_VALUE`) y `message`.
- En `ConstraintViolationException`, hacer lo equivalente a partir del path de la violación y del tipo de anotación de la restricción.
- Los 400 de validación devuelven `VALIDATION_ERROR` y `fieldErrors`; los 400 no de validación (`MALFORMED_REQUEST`) devuelven `fieldErrors` vacío.

### 3. Catálogo de códigos y prueba automática

- Crear `docs/api/error-codes.md` con una tabla de códigos de error (todos los de `ErrorCode` con su estado HTTP y significado) y otra de códigos de campo (`FieldErrorCode`, HTTP 400) más la convención de `version`.
- Prueba automática en `shared/api/error` que lee el documento desde la raíz del repositorio (resolviendo `../docs/api/error-codes.md` desde `backend/` o ascendiendo hasta encontrarlo) y comprueba que todo valor declarado en `ErrorCode` y `FieldErrorCode` aparece en el documento. Si falta alguno, la prueba falla indicando el código.
- Actualizar los tests existentes de `GlobalExceptionHandler` y `ApiErrorController` a los nuevos códigos/campos y añadir casos de 400/401/403/404/405/409/415/500 y de mapeo de códigos de validación.

### 4. Bloqueo optimista y versión

- Migración `V3__add_optimistic_lock_version.sql` (sin tocar V1/V2): `ALTER TABLE ... ADD COLUMN version INTEGER NOT NULL DEFAULT 0` en `app_user`, `app_group` y `app_module`. Las filas existentes quedan en `0`; los nuevos registros también parten de `0`.
- Añadir `version` como último componente de los records de dominio `User`, `Group` y `Module` con tipo simple `int`, sin anotaciones ni imports de JPA. Mantener constructores sobrecargados con la firma anterior que delegan con `version = 0` para compatibilidad. `Group.changeParent` conserva la versión recibida.
- En las entidades JPA `UserJpaEntity`, `GroupJpaEntity` y `ModuleJpaEntity`: campo `@Version @Column(name = "version", nullable = false) private Integer version` (o `int`), getter y constructores actualizados más sobrecarga compatible. No se toca `user_module_role`.
- Los mappers de ida y vuelta copian `version`. Los adaptadores usan `saveAndFlush` para que la nueva versión se refleje en el valor devuelto y el conflicto se detecte en el guardado.
- `GlobalExceptionHandler` captura `OptimisticLockingFailureException` (Spring, incluida `ObjectOptimisticLockingFailureException`) y `OptimisticLockException` (Jakarta) y responde `409` con `code = OPTIMISTIC_LOCK_CONFLICT` y mensaje en español, sin detalles internos.
- Documentar en `docs/api/error-codes.md` y en `backend/README.md` la convención: los endpoints que modifican datos de una entidad exigen `version` en el cuerpo (si falta, 400 con `fieldErrors` `code = REQUIRED`) y devuelven la entidad con la nueva versión; las acciones de cambio de estado (aprobar, rechazar, etc.) no la exigen porque se validan por estado.

### 5. OpenAPI

- El contrato sigue generándose desde anotaciones/springdoc e incluye `ErrorResponse` (con `status`, `code`, `message`, `details`, `fieldErrors`, `timestamp`, `path`) y `FieldErrorDetail`.
- Para que el contrato generado incluya el campo `version` ya en esta historia, añadir `version` a los DTOs existentes `MeResponse` y `GroupResponse`, propagando la versión desde `User` y `Group` a través de `CurrentUser` (`AuthMeService`, `AuthResponseMapper`). Es un cambio aditivo del JSON de `/api/v1/auth/me`.
- Prueba de integración sobre `/v3/api-docs` que comprueba el esquema de error y la presencia de `version` en los esquemas de usuario/grupo.

### 6. Saneamiento previo ya aportado en G1

- `backend/pom.xml` y `backend/README.md` ya no contienen marcadores de conflicto en el árbol de trabajo (cambio de G1); se conservan las dependencias de OAuth2 cliente, JPA y Flyway sin cambiar versiones. `dev` parte de ese estado y lo incluye en su commit, sin revertirlo.

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `shared/api/error/ErrorCode.java`, `FieldErrorCode.java`, `FieldErrorDetail.java` | Nuevos: enumeración central de códigos, códigos de campo y detalle por campo. |
| `shared/api/error/ErrorResponse.java` | Añade `status` y `fieldErrors`; conserva los campos de HIST-001. |
| `shared/api/error/GlobalExceptionHandler.java` | Usa `ErrorCode`/`FieldErrorCode`; añade handler de conflicto optimista (409) y `fieldErrors` en validación. |
| `shared/api/error/ApiErrorController.java` | Usa `ErrorCode`; incluye `status` y `fieldErrors`; mapea 401/403/404/405/409/415/400/5xx. |
| `resources/db/migration/V3__add_optimistic_lock_version.sql` | Añade `version INTEGER NOT NULL DEFAULT 0` a `app_user`, `app_group` y `app_module`. |
| `users/domain/model/User.java`, `groups/domain/model/Group.java`, `modules/domain/model/Module.java` | Nuevo valor simple `int version` y constructores compatibles; `changeParent` conserva versión. |
| Entidades JPA, mappers y adaptadores de `users`, `groups`, `modules` | `@Version`, mapeo de `version` y `saveAndFlush` en `save`. |
| `auth/domain/model/CurrentUser.java`, `AuthMeService`, `MeResponse`, `GroupResponse`, `AuthResponseMapper` | Propagan y exponen `version` de usuario y grupo en `/api/v1/auth/me`. |
| `docs/api/error-codes.md` | Nuevo catálogo de códigos de error y de campo, y convención de `version`. |
| `backend/README.md` | Documentar errores, versiones y convención (los marcadores de conflicto se resolvieron en G1). |
| `backend/pom.xml` | Sin cambio funcional; marcadores de conflicto resueltos en G1. |
| Tests (`shared/api/error`, persistencia de users/groups/modules, auth, OpenAPI, ArchUnit) | Actualizar expectativas y añadir pruebas de catálogo, validación, conflicto optimista, versiones y OpenAPI. |

APIs nuevas: ninguna ruta nueva. Cambios de contrato: todas las respuestas de error añaden `status` y `fieldErrors` y usan los códigos mínimos; `/api/v1/auth/me` añade `version` en usuario y grupo. Datos: nueva columna `version` en tres tablas mediante Flyway.

## Escalado (L, Bugfix/Refactor)

No aplica: es Feature (Modo Completo).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-001 | Cambio de códigos existentes (`NOT_FOUND` → `RESOURCE_NOT_FOUND`, `ACCESS_DENIED` → `FORBIDDEN`) puede afectar consumidores y tests previos. | Media | Es requisito del criterio 4; actualizar tests/README y publicar el catálogo en `docs/api/error-codes.md`. |
| RSK-002 | Añadir `version` a records de dominio y entidades JPA puede romper llamadas existentes o el mapeo. | Media | Constructores sobrecargados compatibles con `version = 0`; tests de mappers/dominio y suite HIST-001..010. |
| RSK-003 | El `save` sin flush podría devolver la versión anterior dentro de transacciones futuras. | Media | Usar `saveAndFlush` en los adaptadores y cubrir la versión devuelta en la prueba de integración. |
| RSK-004 | Exponer `version` en `/api/v1/auth/me` añade campos al JSON existente. | Baja | Cambio aditivo, documentado en README y cubierto por tests; no altera rutas ni estados. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Implementar `ErrorCode`/`FieldErrorCode`/`FieldErrorDetail`, actualizar `ErrorResponse`, `GlobalExceptionHandler` y `ApiErrorController` (incluido 409 optimista y `fieldErrors`), y ajustar mensajes/códigos. | Backend |
| 2 | Añadir migración V3, `version` en dominio/JPA/mappers/adaptadores con `@Version` y `saveAndFlush`; propagar `version` a `CurrentUser`/DTOs de `/me`. | Backend |
| 3 | Crear `docs/api/error-codes.md`, actualizar README y documentar la convención de `version` en endpoints de modificación y acciones de estado. | Backend (docs) |
| 4 | Actualizar y añadir pruebas: errores por status/código/campos, validación con códigos de campo, catálogo automático, versiones y conflicto con dos modificaciones sobre la misma versión, OpenAPI con error y `version`, y suite existente HIST-001..010. | Backend |
| 5 | Ejecutar `./mvnw verify` y corregir hasta compilar, pasar pruebas y cobertura ≥80 % del código nuevo. | Backend |

Etapas: dev ✔ · devops: Sí (Feature siempre; además valida que la migración V3 y el arranque no rompen el despliegue) · verify ✔ · review ✔.

Si hay despliegue, qué mide devops: con el daemon `dind`, construir la imagen del backend con el Dockerfile/compose existentes sin cambiar versiones de imagen; comprobar digest/etiqueta fijados de las imágenes base, usuario no root, tamaño de la imagen, configuración válida de compose, arranque del contenedor con PostgreSQL, aplicación de la migración Flyway V3 (columna `version` presente), healthcheck `/actuator/health/readiness` en estado healthy, `GET /api/v1/ping` responde 200 y ausencia de secretos en build/imagen. Registrar las cifras medidas en la sección Operación del REPORT.

Orden estándar: dev → devops → verify → review. No hay desviación del orden.

## Trazabilidad

Origen `docs/backlog/HIST-011.md` → decisiones en `docs/adr/ADR-013.md` y este DESIGN → implementación y tests en `backend/` + `docs/api/error-codes.md` + README → REPORT-011.
