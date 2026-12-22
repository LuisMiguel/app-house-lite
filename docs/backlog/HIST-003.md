# HIST-003: Actualización de springdoc y resolución de hotspot heredado en ApiErrorController

Prioridad: Media. Dependencias: HIST-001 aprobado, HIST-002 aprobado.
Elemento de origen: HIST-002 — Hallazgos SEC-001, SEC-004 (`SECURITY-002.md`) y VAL-005 (`VALIDATION-002.md`), registrados en `REVIEW-002.md`. Heredado de HIST-001 — Hallazgo VAL-012 (`VALIDATION-001.md`), cuya asignación explícita exige la decisión final de `REVIEW-001.md` (EXC-005, 2026-12-14).

## Descripción
Actualizar la dependencia directa `org.springdoc:springdoc-openapi-starter-webmvc-ui` de la versión `3.2.1` a `3.3.0` en `backend/pom.xml` y resolver el security hotspot heredado `java:S3752` en `ApiErrorController.java:27` (`@RequestMapping("/error")` sin método HTTP restringido) para desbloquear el Quality Gate de SonarQube sin alterar el contrato de error. Se incluye además el cierre de VAL-012: cubrir con pruebas las ramas 400 `MALFORMED_REQUEST` y 415 `UNSUPPORTED_MEDIA_TYPE` de `ApiErrorController` (hoy las 4 líneas de `resolveCode`/`resolveMessage` para esos estados quedan sin cubrir), de modo que la restricción del mapeo quede verificada también en esos dos caminos de error.

## Alcance
Incluido: actualización de versión de `springdoc-openapi-starter-webmvc-ui` en `backend/pom.xml`, revisión o restricción del mapeo de `/error` en `ApiErrorController`, nuevas pruebas de las ramas 400 `MALFORMED_REQUEST` y 415 `UNSUPPORTED_MEDIA_TYPE` de `ApiErrorController` en `ApiErrorControllerTest`, verificación del contrato OpenAPI generado y ejecución de `mvn verify` + análisis de SonarQube.
Excluido: cambios funcionales en endpoints de negocio, cambios en la imagen Docker o Compose de HIST-002, introducción de seguridad de usuarios o base de datos, modificación de la lógica de `resolveCode`/`resolveMessage` (solo se prueban, no se rediseñan) y fijación del build con Maven Wrapper (DEP-004, asignado a HIST-007).

## Criterios de aceptación
1. `backend/pom.xml` declara `org.springdoc:springdoc-openapi-starter-webmvc-ui` en versión `3.3.0` sin avisos en OSV.
2. `mvn verify` en `backend/` compila y pasa todas las pruebas manteniendo la cobertura JaCoCo >= 80%.
3. El contrato OpenAPI (`/v3/api-docs` en perfil `local`) mantiene intactos `info.title`, `info.version` y las operaciones existentes.
4. El hotspot `java:S3752` en `ApiErrorController` queda resuelto (restringido o marcado como *Safe* con justificación documentada) y el Quality Gate de SonarQube pasa sin errores pendientes.
5. `ApiErrorControllerTest` incluye pruebas de las ramas 400 `MALFORMED_REQUEST` y 415 `UNSUPPORTED_MEDIA_TYPE` de `/error`, cubriendo las 4 líneas señaladas en VAL-012, y la cobertura de `ApiErrorController` no es inferior a la de partida (VALIDATION-001: 85,19 % de línea, ramas 11/16).