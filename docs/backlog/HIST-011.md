# HIST-011: Códigos de error estables y bloqueo optimista

Prioridad: Alta. Dependencias: HIST-001, HIST-009.

## Descripción
Ajustar lo ya implementado para que las historias siguientes puedan apoyarse en dos convenciones transversales: (1) cada error de la API lleva un código estable que el frontend traduce a cualquier idioma, y (2) las entidades administrables llevan un número de versión para detectar ediciones concurrentes. Se parte del formato de error de HIST-001 (que ya expone un código en algunos casos de `ApiErrorController`), sin romper su contrato.

## Alcance
Incluido: campo `code` en todas las respuestas de error del `@RestControllerAdvice` y de `ApiErrorController`, detalle por campo en errores de validación, catálogo documentado de códigos, columna `version` en `app_user`, `app_group` y `app_module` mediante migración Flyway, mapeo de conflictos de versión a 409, pruebas.
Excluido: frontend; los códigos específicos de cada historia (cada una define los suyos y los añade al catálogo).

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Toda respuesta de error (400, 401, 403, 404, 405, 409, 415 y 5xx) incluye `status`, `code` (estable, en mayúsculas con guion bajo) y `message` (en español, informativo; el frontend no lo traduce). Los campos que ya existían en HIST-001 se mantienen.
3. Los 400 de validación incluyen `fieldErrors`, lista de objetos con `field`, `code` (`REQUIRED`, `SIZE`, `PATTERN`, `INVALID_VALUE`, entre otros) y `message`.
4. Códigos genéricos mínimos: `VALIDATION_ERROR`, `MALFORMED_REQUEST`, `UNSUPPORTED_MEDIA_TYPE`, `UNAUTHENTICATED`, `FORBIDDEN`, `RESOURCE_NOT_FOUND`, `OPTIMISTIC_LOCK_CONFLICT` e `INTERNAL_ERROR`. Los 5xx no exponen detalles internos.
5. `docs/api/error-codes.md` lista todos los códigos con su estado HTTP y significado. Una prueba automática verifica que cada código declarado en el código fuente aparece en ese documento.
6. Una migración Flyway añade `version` (entero, obligatorio, valor inicial 0) a `app_user`, `app_group` y `app_module`; la infraestructura JPA la gestiona con `@Version` y el dominio la maneja como un valor simple, sin dependencias hacia JPA.
7. Convención documentada: los endpoints que modifican datos de una entidad exigen `version` en el cuerpo (400 con `REQUIRED` si falta) y devuelven la entidad con la nueva versión. Las acciones de cambio de estado (aprobar, rechazar, etc.) no la exigen, porque se validan por estado.
8. Una modificación con una versión distinta de la actual devuelve 409 con código `OPTIMISTIC_LOCK_CONFLICT`, verificado con dos modificaciones concurrentes.
9. Las pruebas de HIST-001 a HIST-010 siguen pasando; el comportamiento de `/api/v1/ping` y de `/error` no cambia salvo por el campo `code`.
10. El contrato OpenAPI se genera desde el código e incluye el esquema de error y el campo `version`.
11. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
12. Ningún secreto en código ni en configuración.
