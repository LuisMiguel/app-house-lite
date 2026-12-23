# REPORT-012

<<<<<<< HEAD
<<<<<<< HEAD
<!-- Informe completo: operación (devops), verificación (verify) y revisión (review); G2 pendiente de la persona. -->
=======
<!-- Informe en curso: secciones de operación en devops; verify y review pendientes. -->
>>>>>>> 3bdd7e1 (docs: add operation report for HIST-012 (HIST-012))
=======
<!-- Informe en curso: secciones de operación (devops) y verificación (verify); review pendiente. -->
>>>>>>> bd2e0a2 (docs: record verify results for HIST-012 (HIST-012))

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-012 (Catálogo de módulos) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
<<<<<<< HEAD
| **Recomendación del agente** | **Aprobado con observaciones**: sin hallazgos Críticos ni Altos nuevos; quedan abiertos `VAL-001` (Media) y `SEC-001` (Baja) heredados fuera del diff, y `REV-001`/`REV-002` (Baja); cada uno con acción planificada. La PR aún no está abierta y requiere tu confirmación; sin ella y sin revisión técnica de una persona distinta del autor no se cumple "Done". |
| **Verificado (ver Gates)** | Gates 1–8 y 11 ✅ en verify sobre `3bdd7e1` (código en `73e1be0`): 263/263 pruebas, cobertura nuevo/modificado 99,4 %, duplicación 0,57 % nuevo, OSV 0 vulnerabilidades con control, 0 secretos, seguridad y documentación revisadas. Gate 12 (Operación) ✅ en devops sobre `73e1be0` (build, compose, arranque, healthcheck, recuperación y verificador medidos en `dind`). Gate 13 (Trazabilidad) ✅ en cadena origen → DESIGN → ADR → código → tests → REPORT, con el eslabón PR pendiente de apertura. Revisión en review: `git diff --stat 3bdd7e1..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (lo verificado sigue vigente; `bd2e0a2` solo añade este REPORT). |
| **Debes mirar tú** | 1) Confirmar la apertura de la PR (no existe) con vínculo a `HIST-012`/`DESIGN-012`/`REPORT-012` y asignar un revisor técnico distinto del autor: es requisito de Done y de merge. 2) Aceptar en G2 la interpretación de "módulo oculto" de RSK-001: inactivos visibles en `/api/v1/modules` (para reactivarlos) y ocultos en `/api/v1/me/modules`, ya aprobada en G1. 3) Revisar los hallazgos heredados fuera del diff `VAL-001` (Media) y `SEC-001` (Baja) y su planificación. 4) Registrar tu decisión G2 (`aprobado` / `aprobado con observaciones: …` / `rechazado: …`). |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | **Aprobado con observaciones** · Responsable: Persona responsable de G2 · 2026-12-24 · Se aceptan los riesgos RSK-001/RSK-002/RSK-003 y el conflicto optimista; observaciones abiertas con acción planificada: `VAL-001` (Media), `SEC-001` (Baja), `REV-001` (Baja, PR no abierta) y `REV-002` (Baja, numeración en DESIGN-012); sin excepciones `EXC-` |

## Metadatos

Origen: `docs/backlog/HIST-012.md` · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-012.md` (G1 aprobado 2026-12-23) · ADR: `docs/adr/ADR-014.md` · Rama: `feature/HIST-012-module-catalog` · Commit de código medido: `73e1be0` (HEAD verificado: `3bdd7e17f5b366cc5e755f37ec5c2fd54d6f3560`; revisión en HEAD `bd2e0a2`, solo REPORT) · PR: no abierta · Iteraciones: devops 1 · verify 1 · review 1
=======
| **Recomendación del agente** | Pendiente de verify y review |
| **Verificado (ver Gates)** | Pendiente de verify y review · Gate 12 (Operación) ✅ en devops |
| **Debes mirar tú** | Pendiente de verify y review |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(pendiente; la registra el agente tras tu respuesta)_ |

## Metadatos

<<<<<<< HEAD
Origen: `docs/backlog/HIST-012.md` · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-012.md` (G1 aprobado 2026-12-23) · ADR: `docs/adr/ADR-014.md` · Rama: `feature/HIST-012-module-catalog` · Commit de código medido: `73e1be025974472195e7754076f0b248aadc42c0` · PR: pendiente · Iteraciones: devops 1
>>>>>>> 3bdd7e1 (docs: add operation report for HIST-012 (HIST-012))
=======
Origen: `docs/backlog/HIST-012.md` · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-012.md` (G1 aprobado 2026-12-23) · ADR: `docs/adr/ADR-014.md` · Rama: `feature/HIST-012-module-catalog` · Commit de código medido: `73e1be0` (HEAD verificado: `3bdd7e17f5b366cc5e755f37ec5c2fd54d6f3560`) · PR: pendiente · Iteraciones: devops 1 · verify 1
>>>>>>> bd2e0a2 (docs: record verify results for HIST-012 (HIST-012))

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
<<<<<<< HEAD
<<<<<<< HEAD
=======
>>>>>>> bd2e0a2 (docs: record verify results for HIST-012 (HIST-012))
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-012/mvn-verify.log verify` en `backend/` (`DOCKER_HOST=tcp://dind:2375`): `BUILD SUCCESS`, exit 0 (`mvn-verify.log:785`); JaCoCo `check` OK (`:783`) | `3bdd7e1` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 263 ejecutadas / 0 fallidas / 0 errores / 0 omitidas (`Tests run: 263, Failures: 0, Errors: 0, Skipped: 0`, `mvn-verify.log:767`), incluidas integraciones Testcontainers `ModulesApiIntegrationTest` (19), `MeModulesApiIntegrationTest` (8), arranque, arquitectura y resto de la suite | `3bdd7e1` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py --base fb94f48` sobre CSV generado por verify (`backend/target/site/jacoco/jacoco.csv`, 2026-12-23 11:10:50): **99,4 %** (310/312 líneas, nivel clase), umbral 80 % → CUMPLE; global informativa 98,4 % (937/952); dos interfaces sin datos JaCoCo. Sonar: `new_coverage` 96,0 %, `new_line_coverage` 97,8 %, `new_branch_coverage` 88,4 % | `3bdd7e1` |
| 4 | Duplicación | ✅ | SonarQube `app-house-backend` (MCP + `sonar-maven-plugin 4.0.0.4121`, revisión SCM `3bdd7e1`, `ANALYSIS SUCCESSFUL`): `duplicated_lines_density` 0,8 %, `new_duplicated_lines_density` 0,57 % (32 líneas, 2 bloques) ≤ 5 %. QG Sonar ERROR solo por `new_violations`=1, preexistente fuera del diff (`java:S3330`, `SecurityConfiguration.java:101`, `SEC-001` Baja heredado de REPORT-010/011); `security_hotspots` 0, `new_bugs` 0, `new_code_smells` 0 | `3bdd7e1` |
| 5 | Criterios de aceptación | ✅ | CA1–CA12 con evidencia (ver Detalle de verificación): 263/263 pruebas, CSV JaCoCo, OpenAPI de las cuatro operaciones y catálogo `SYSTEM_MODULE_PROTECTED` | `3bdd7e1` |
| 6 | Secretos | ✅ | `grep` de patrones de secreto (claves/contraseñas/tokens/API keys) en el diff (`backend/src`, `backend/README.md`, `docs/api`, configuración y despliegue): 0 secretos reales; solo referencias a variables y fixture ficticio preexistente `backend/src/test/resources/application.properties:4` (sin cambios desde HIST-010). Sonar `security_hotspots` 0; devops verificó imagen/historial/compose sin secretos (Operación) | `3bdd7e1` |
| 7 | Vulnerabilidades críticas | ✅ | `./mvnw dependency:list -DoutputFile=/tmp/HIST-012/deps.txt` y `python3 scripts/osv-check.py /tmp/HIST-012/deps.txt`: 170 coordenadas Maven únicas → **0 vulnerabilidades**; control `log4j-core:2.14.1` → 8 avisos (consulta válida). `backend/pom.xml` sin cambios (`fb94f48..HEAD` vacío). Desactualizadas sin vulnerabilidad: informativo no medido (sin cambios de dependencias) | `3bdd7e1` |
| 8 | Seguridad de código | ✅ | Validación `@Valid` y restricciones en `UpdateModuleRequest.java:11-16` (400 con `fieldErrors`); errores centralizados con `@RestControllerAdvice` (`GlobalExceptionHandler.java:31-115`, handler `ApiException:105-109`, traducción en `ModuleController.java:81-83,121-125,187-193`); autorización por sesión (principal `Authentication`), usuario `APPROVED` y rol en `modules` (`ModuleCatalogService.java:71-113`) y solo activos en `/me/modules` (`UserVisibleModulesService.java:41-67`); 401/403/409 uniformes sin filtrar estado ni datos; sin datos sensibles en logs/endpoints; 0 issues nuevos de Sonar en el diff | `3bdd7e1` |
<<<<<<< HEAD
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | ✅ | `backend/README.md` actualizado (arquitectura, catálogo y visibilidad `:186-223`, error `:307`, pruebas `:408-421`, APIs `:436-439`, OpenAPI `:449-451`, historial `:509`); `docs/api/error-codes.md:33` con `SYSTEM_MODULE_PROTECTED`; `docs/adr/ADR-014.md` y `DESIGN-012` coherentes; contrato OpenAPI en código y probado | `3bdd7e1` |
| 12 | Operación | ✅ | `docker manifest inspect`, `docker build` (con caché y `--no-cache`), `docker compose config/up -d --wait/restart/run/down`, `psql`, `curl`, OSV `querybatch`; detalle en Operación | `73e1be0` |
| 13 | Trazabilidad | ⚠️ Cadena completa salvo PR | Origen `docs/backlog/HIST-012.md` → `docs/design/DESIGN-012.md` (G1 aprobado) + `docs/adr/ADR-014.md` → commits `d006aac` (feat), `6b46043` (test), `73e1be0` (docs) → `docs/reports/REPORT-012.md` (Operación `3bdd7e1`, verify `bd2e0a2`). PR no abierta (`gh pr list --head feature/HIST-012-module-catalog --state all` sin resultados); eslabón PR y revisor técnico distinto del autor pendientes de la persona | `bd2e0a2` |
=======
| 1 | Compila | Pendiente (verify) | | |
| 2 | Pruebas (ejecutadas / fallidas) | Pendiente (verify) | | |
| 3 | Cobertura nuevo-modificado (global: informativa) | Pendiente (verify) | | |
| 4 | Duplicación | Pendiente (verify) | | |
| 5 | Criterios de aceptación | Pendiente (verify) | | |
| 6 | Secretos | Pendiente (verify) | En operación: 0 secretos en imagen, historial, Compose y `.env.example` (ver Operación) | `73e1be0` |
| 7 | Vulnerabilidades críticas | Pendiente (verify) | En operación: OSV runtime 0 avisos con control válido (ver Operación) | `73e1be0` |
| 8 | Seguridad de código | Pendiente (verify) | | |
=======
>>>>>>> bd2e0a2 (docs: record verify results for HIST-012 (HIST-012))
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | ✅ | `backend/README.md` actualizado (arquitectura, catálogo y visibilidad `:186-223`, error `:307`, pruebas `:408-421`, APIs `:436-439`, OpenAPI `:449-451`, historial `:509`); `docs/api/error-codes.md:33` con `SYSTEM_MODULE_PROTECTED`; `docs/adr/ADR-014.md` y `DESIGN-012` coherentes; contrato OpenAPI en código y probado | `3bdd7e1` |
| 12 | Operación | ✅ | `docker manifest inspect`, `docker build` (con caché y `--no-cache`), `docker compose config/up -d --wait/restart/run/down`, `psql`, `curl`, OSV `querybatch`; detalle en Operación | `73e1be0` |
| 13 | Trazabilidad | Pendiente (review) | | |
>>>>>>> 3bdd7e1 (docs: add operation report for HIST-012 (HIST-012))

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
<<<<<<< HEAD
| SEC-001 | Baja | Heredado fuera del diff de HIST-012 (abierto desde REPORT-010/011): `java:S3330`, `SecurityConfiguration.java:101`, cookie CSRF sin `HttpOnly` de forma intencionada para clientes; única causa del QG Sonar ERROR. | Aceptado/registrado; no bloquea (Baja). Acción planificada: reevaluar `HttpOnly` en la cookie CSRF en deuda técnica posterior. |
| VAL-001 | Media | Heredado fuera del diff de HIST-012 (código de HIST-009): `java:S8786`, `User.java:26`. | Registrado; no bloquea (Media). Acción planificada: corregir en la próxima iteración que toque `User`/deuda técnica. |
| REV-001 | Baja | Pull Request no abierta: `gh pr list --head feature/HIST-012-module-catalog --state all` sin resultados; no hay revisor técnico distinto del autor asignado. | Abrir la PR (requiere confirmación de la persona) vinculando `HIST-012`, `DESIGN-012` y `REPORT-012`, y obtener revisión técnica de una persona distinta del autor antes del merge (gate 13 / Done / git.md). No es defecto de código. |
| REV-002 | Baja | Inconsistencia documental en `DESIGN-012`: la ficha G1 cita el riesgo de conflicto optimista como `RSK-004`, mientras la tabla de Riesgos lo numera `RSK-005` y no lista `RSK-006`–`RSK-008` en la ficha. | Corregir numeración en iteración documental futura; no cambia ninguna decisión de diseño ni invalida G1. |

Sin hallazgos nuevos `VAL-`/`SEC-`/`DEP-` en verify ni en devops; sin Críticos ni Altos nuevos. La revisión (review) sobre el código de `d006aac`/`6b46043` y la documentación de `73e1be0` no detecta desviaciones ni defectos funcionales; la coherencia diseño ↔ código ↔ tests ↔ REPORT es correcta.

## Riesgos abiertos y excepciones

Riesgos del DESIGN y su mitigación, comprobados en review contra código y pruebas:

| ID | Severidad | Riesgo | Mitigación en DESIGN | Estado en review |
|---|---|---|---|---|
| RSK-001 | Media | Interpretación de módulo inactivo "oculto para todos": si `/api/v1/modules` lo ocultara no se podría reactivar. | Decisión en ADR-014; gestión muestra inactivos a roles de `modules`; `/api/v1/me/modules` y acceso futuro los ocultan; pruebas de ambos casos. | Mitigado. Implementado y probado (`ModulesApiIntegrationTest.listModulesWithAdminShowsAllModulesIncludingInactiveBusinessSortedByCode`, `MeModulesApiIntegrationTest.inactiveModuleWithAdminRoleIsHidden`). Aceptado en G1; se confirma en G2. |
| RSK-002 | Media | El enum de módulos declarados debe mantenerse alineado con BBDD. | Fuente única `DeclaredModule` para protección y verificación al arranque; fallo de arranque con códigos ausentes; documentado. | Mitigado. `DeclaredModule`, `ModuleCatalogVerifier`, `ModuleCatalogStartupFailureTest` y medición en `dind` (Operación). Aceptado en G1. |
| RSK-003 | Media | Comprobación de acceso sobre `modules` puntual y sustituible en HIST-015. | Aislada en `ModuleCatalogService`/puerto de entrada; pruebas de todos los roles; documentada como provisional. | Mitigado. `ModuleCatalogService.requireModulesRole`, pruebas unitarias/integración y README. Aceptado en G1. |
| RSK-005 (citado como RSK-004 en la ficha G1) | Media | Conflicto optimista si se guarda con la versión de BBDD en vez de la recibida. | Se conserva la `version` enviada; `@Version` + `saveAndFlush`; prueba de concurrencia con 409. | Mitigado. `Module.withDetails` con la versión recibida, `ModulePersistenceAdapter.save` ya usaba `saveAndFlush` (sin cambios), `ModulesApiIntegrationTest.updateWithStaleVersionReturns409OptimisticLockConflict`. |
| RSK-006 | Baja | `PUT` requiere CSRF y puede fallar en clientes que no lo envían. | Coherente con `logout`; documentado en README y cubierto en pruebas con y sin CSRF. | Mitigado. Prueba `updateModuleWithoutCsrfReturns403AndKeepsModule`; README. |
| RSK-007 | Baja | Datos de prueba en PostgreSQL compartido podrían contaminar la suite. | Limpieza en `@AfterEach` por código y sin modificar los cuatro módulos semilla. | Mitigado. `deleteTestData()` en `ModulesApiIntegrationTest` y `MeModulesApiIntegrationTest`. |
| RSK-008 | Baja | Testcontainers/`dind` no disponible. | Uso de `PostgresTestSupport` con `DOCKER_HOST=tcp://dind:2375`; si no es medible, hallazgo. | Mitigado. Integraciones ejecutadas en verify (`263/263`) y operación medida en `dind`. |

**Excepciones (`EXC-`) a estándares:** ninguna propuesta ni necesaria; no hay excepciones pendientes de aprobar. Las únicas decisiones que la persona confirma en G2 son los riesgos aceptados en G1 (RSK-001, RSK-002, RSK-003, conflicto optimista de versión) ya reflejados en la ficha de G1 y en ADR-014.

## Desviaciones respecto al DESIGN

Ninguna en implementación ni en operación. Comprobado en review:

- Coherencia diseño ↔ código: todos los componentes del DESIGN/ADR-014 existen con el contrato previsto (`DeclaredModule`, `Module.withDetails`, excepciones de dominio, `ModuleCatalogUseCase`/`ModuleCatalogService`, `ModuleController` con `GET/PUT /api/v1/modules` y `GET /api/v1/modules/{code}`, `UserModulesUseCase`/`UserVisibleModulesService`/`UserModulesController` con `GET /api/v1/me/modules`, `ModuleCatalogVerifier` como `ApplicationRunner` de orden preferente, `ApiException` + `ErrorCode.SYSTEM_MODULE_PROTECTED` + handler en `GlobalExceptionHandler`, `InitialAdminService` usando `DeclaredModule.USERS.code()`, `docs/api/error-codes.md`, `backend/README.md`). Sin `POST`/`DELETE`; sin migraciones nuevas; sin cambios de dependencias.
- Verificación aún vigente: `git diff --stat 3bdd7e1..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío en review (HEAD `bd2e0a2`; `git diff --stat 3bdd7e1..HEAD` solo muestra `docs/reports/REPORT-012.md`).
- Operación: no se modificaron `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example` ni `backend/pom.xml`:
  - `git diff --stat fb94f48..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example backend/pom.xml` → sin salida (exit 0), sobre el commit medido `73e1be0`.
  - No fueron necesarios cambios en artefactos de despliegue para medir el arranque, el verificador de módulos ni la API nueva.
- Única discrepancia documental (no funcional): numeración de riesgos `RSK-004`/`RSK-005` en `DESIGN-012` (registrada como `REV-002`, Baja).

## Trazabilidad y PR

Cadena completa con referencias:

- **Origen:** `docs/backlog/HIST-012.md` (Feature, Modo Completo; DoR cumple; 12 criterios de aceptación).
- **Diseño:** `docs/design/DESIGN-012.md` (G1 aprobado 2026-12-23).
- **ADR:** `docs/adr/ADR-014.md` (Estado: Aprobado; opción A).
- **Código:** commits `d006aac` (`feat: add module catalog domain, services and APIs (HIST-012)`, 26 ficheros en `backend/src/main/java` y `docs/api/error-codes.md`) y `73e1be0` (`docs: document module catalog and visibility rules (HIST-012)`, `backend/README.md`). Trazabilidad por código: `DeclaredModule.java`, `ModuleCatalogService.java`, `ModuleController.java`, `UserVisibleModulesService.java`, `UserModulesController.java`, `ModuleCatalogVerifier.java`, `ApiException.java`, `ErrorCode.java`, `GlobalExceptionHandler.java`, `InitialAdminService.java`.
- **Tests:** commit `6b46043` (`test: cover module catalog, me modules and system protection (HIST-012)`): `ModulesApiIntegrationTest` (19), `MeModulesApiIntegrationTest` (8), `ModuleCatalogServiceTest`, `UserVisibleModulesServiceTest`, `ModuleCatalogVerifierTest`, `ModuleCatalogStartupFailureTest`, `DeclaredModuleTest`, `ModuleTest`, `GlobalExceptionHandlerTest`, mappers, configuraciones y `HexagonalArchitectureTest`. 263 pruebas en verde según verify.
- **REPORT:** Operación en `3bdd7e1`, verificación en `bd2e0a2`; revisión en este commit. Evidencia de verify correspondiente a `3bdd7e1` y código sin cambios desde entonces.
- **PR:** **no abierta**. `gh pr list --head feature/HIST-012-module-catalog --state all` no devuelve resultados (`git.md`: la abre `dev` tras el primer commit con confirmación de la persona). No hay autor/revisores registrados en PR; los commits son autoría de `lld16f` (`luis-miguel.lopez@getronics.com`) y el estándar exige una revisión técnica de una persona distinta del autor antes del merge. Commits con formato `tipo: descripción` en inglés citando `(HIST-012)`, todos en la rama `feature/HIST-012-module-catalog`, sin commits en `master` ni push/merge.

Trazabilidad (gate 13): completa en origen, diseño, ADR, código, tests y REPORT; **eslabón PR pendiente de la persona**.
=======

Sin hallazgos nuevos `VAL-`/`SEC-`/`DEP-` en verify ni en devops; sin Críticos ni Altos.

Heredados fuera del diff de HIST-012 (no introducidos por este cambio; abiertos desde REPORT-010/011): `SEC-001` Baja (`java:S3330`, `SecurityConfiguration.java:101`, cookie CSRF sin `HttpOnly` de forma intencionada para clientes, única causa del QG Sonar ERROR) y `VAL-001` Media (`java:S8786`, `User.java:26`, código de HIST-009). `REV-` pendiente de review.

## Riesgos abiertos y excepciones

Pendiente de verify y review. Sin excepciones propuestas por devops: los artefactos de despliegue se mantienen sin cambios y cumplen el gate 12.

## Desviaciones respecto al DESIGN

Ninguna en operación. No se modificaron `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example` ni `backend/pom.xml`:

- `git diff --stat fb94f48..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example backend/pom.xml` → sin salida (exit 0), sobre el commit medido `73e1be0`.
- No fueron necesarios cambios en artefactos de despliegue para medir el arranque, el verificador de módulos ni la API nueva.

## Trazabilidad y PR

Origen `docs/backlog/HIST-012.md` → `docs/design/DESIGN-012.md` + `docs/adr/ADR-014.md` → commits de dev `d006aac`, `6b46043`, `73e1be0` → `docs/reports/REPORT-012.md` (sección Operación). PR: pendiente. La trazabilidad completa y la revisión corresponden a verify y review.
>>>>>>> 3bdd7e1 (docs: add operation report for HIST-012 (HIST-012))

## Operación (solo si aplica)

Aplica: Feature (Modo Completo) con arranque, PostgreSQL y Flyway. Medido en el daemon `dind` (`DOCKER_HOST=tcp://dind:2375`) sobre el commit `73e1be0`, con el proyecto Compose aislado `hist012devops` y un fichero de entorno de prueba fuera del repo (`/tmp/HIST-012/compose.env.txt`, creado a partir del usado en HIST-011 con valores de prueba). Sin cambios en versiones, digests, `Dockerfile`, `docker-compose.yml`, `.dockerignore` ni `.env.example`.

### Versiones y digests

- `docker manifest inspect` (exit 0 en las tres) confirma que los tags/digests fijados en los artefactos resuelven sin cambios:
  - `backend/Dockerfile:9` → `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`
  - `backend/Dockerfile:23` → `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`
  - `docker-compose.yml:52` → `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`
- Ninguna imagen usa `latest`: `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5`) y bases por tag exacto + digest.
- OSV: una sola llamada `curl -sS -X POST -H 'Content-Type: application/json' --data-binary @/tmp/HIST-011/osv-request.json https://api.osv.dev/v1/querybatch` → HTTP 200, 74 consultas (índice 0 control + 73 paquetes Alpine de la imagen runtime con el mismo digest fijado). Control `org.apache.logging.log4j:log4j-core` `2.14.1`: **8 avisos** (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`, `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, `GHSA-jfh8-c2jp-5v3q`, `GHSA-p6xc-xr62-6r2g`, `GHSA-vc5p-v9hr-52mj`); 73 paquetes Alpine de runtime → **0 avisos**. Sin críticas/altas en runtime.

### Build y tamaño

- `docker compose -p hist012devops --env-file /tmp/HIST-012/compose.env.txt -f docker-compose.yml config --quiet` → exit 0.
- `time docker compose -p hist012devops --env-file /tmp/HIST-012/compose.env.txt -f docker-compose.yml build --progress=plain backend` → exit 0, `real 0m50.756s`; imagen `app-house-backend:0.1.0`, `Id=sha256:bff735692d7f7e6d541c4a365043d3031ceeb9f36e269ebf096c5f42c503895c`, `Size=288449495` bytes, `User=10001:10001`, `Exposed=8080/tcp`.
- Build limpio sin caché: `time docker build --no-cache --progress=plain -t app-house-backend:hist012-repro -f backend/Dockerfile backend` → exit 0, `real 2m27.169s`; imagen `Id=sha256:3fbefa5a3590088fcfd6575aabbcafd07e0a7ed8f402f14a474adb9c95c04d8f`, `Size=288449495` bytes. Mismo tamaño en ambos builds; los `Id` difieren porque el build no es reproducible bit a bit (`apk upgrade` y `mvn package`); ADR-004 establece la reproducibilidad «por digest registrado» y el build limpio se completa desde cero sin errores.
- Inspección de imagen: `docker run --rm --entrypoint sh app-house-backend:0.1.0 -c 'id; ls -la /app; find / -maxdepth 3 -name "*.env*" 2>/dev/null'` → `uid=10001(app) gid=10001(app) groups=10001(app)`; `/app` solo contiene `app.jar` (67 258 650 bytes); sin ficheros de entorno.

### Arranque, migraciones, salud y recuperación

- `time docker compose -p hist012devops --env-file /tmp/HIST-012/compose.env.txt -f docker-compose.yml up -d --wait` → exit 0, `real 0m27.973s`; `docker compose ps -a` → `hist012devops-backend-1` `Up ... (healthy)` en `0.0.0.0:18082->8080/tcp` y `hist012devops-postgres-1` `Up ... (healthy)`.
- Logs de arranque: Spring Boot `v4.2.1`, Java `21.0.13`; Flyway aplicó 3 migraciones (`1 - create access model`, `2 - seed access reference data`, `3 - add optimistic lock version`); `ModuleCatalogVerifier`: `Module catalog verified: all declared modules exist in database`; `InitialAdminRunner`: `Initial admin bootstrap completed`.
- `psql` en `postgres`: `flyway_schema_history` → `(1, '1', 'create access model', t)`, `(2, '2', 'seed access reference data', t)`, `(3, '3', 'add optimistic lock version', t)`; `app_module` → 4 filas `access-logs`, `groups`, `modules`, `users` con `active=t` y `version=0`.
- `curl http://dind:18082/actuator/health/readiness` → HTTP 200, `{"status":"UP"}`, `TIME=0.016635`.
- `curl http://dind:18082/api/v1/ping` → HTTP 200, `{"status":"ok"}`, `TIME=0.038775`.
- Recuperación: `time docker compose ... restart backend` → exit 0, `real 0m1.045s`; `time docker compose ... up -d --wait` → exit 0, `real 0m10.258s` con `backend` `Healthy`; tras el reinicio `GET /actuator/health/readiness` → HTTP 200 `{"status":"UP"}` (`TIME=0.013440`) y `GET /api/v1/ping` → HTTP 200 `{"status":"ok"}` (`TIME=0.017922`).
- Endpoints nuevos sin sesión:
  - `GET http://dind:18082/api/v1/modules` → HTTP 401, `{"status":401,"code":"UNAUTHENTICATED","message":"No autenticado","details":[],"fieldErrors":[],"timestamp":"...","path":"/api/v1/modules"}`, `TIME=0.055920`.
  - `GET http://dind:18082/api/v1/me/modules` → HTTP 401, `{"status":401,"code":"UNAUTHENTICATED","message":"No autenticado","details":[],"fieldErrors":[],"timestamp":"...","path":"/api/v1/me/modules"}`, `TIME=0.055877`.
  - Ambos devuelven el `ErrorResponse` uniforme con `status`, `code`, `message`, `details`, `fieldErrors`, `timestamp` y `path`.
- `GET http://dind:18082/v3/api-docs` → HTTP 404, `{"status":404,"code":"RESOURCE_NOT_FOUND","message":"Recurso no encontrado",...}`, `TIME=0.055536`: deshabilitado por defecto.
- Verificador de arranque con módulo ausente (medido en `dind`): eliminadas temporalmente las filas dependientes de `access-logs` en el volumen aislado (`delete from user_module_role where module_id=4`; `delete from app_module where id=4`) y ejecutado `docker compose ... run --rm --no-deps backend` → exit code 1 con `java.lang.IllegalStateException: Missing modules declared in code: [access-logs]` en `ModuleCatalogVerifier.java:47` (2026-12-23T11:00:01Z). Las filas se restauraron tras la prueba.
- Limpieza: `docker compose -p hist012devops --env-file /tmp/HIST-012/compose.env.txt -f docker-compose.yml down` → exit 0, sin `-v` y sin borrar volúmenes ajenos.

### Secretos y estáticos

- `grep` de patrones de secreto (`(password|passwd|secret|token|api[_-]?key|credential)\s*[:=]\s*[^\s$]`) en `backend/Dockerfile` y `.env.example` → 0 coincidencias; en `docker-compose.yml` → solo 3 referencias a variables (`:19`, `:22`, `:56`), sin valores.
- `docker history --no-trunc app-house-backend:0.1.0` → solo capas de build/runtime, `COPY` del jar y `ENTRYPOINT`; sin secretos. `docker image inspect ... --format '{{json .Config.Env}}'` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION=jdk-21.0.13+9`.
- `backend/Dockerfile:9` y `:23` fijan tag exacto + digest; `:27-30` `apk upgrade --no-cache`, grupo/usuario `10001`; `:37` `USER 10001:10001`; `:39` `EXPOSE 8080`; `:42` `ENTRYPOINT`.
- `backend/.dockerignore:1` excluye `target/`; `:12-14` excluye `.env` y `*.env` del contexto.
- `docker-compose.yml:10-11` `depends_on: condition: service_healthy`; `:18-22` secretos solo por variables de entorno obligatorias; `:26-31` healthcheck de `/actuator/health/readiness`; `:32` `restart: unless-stopped`; `:35` `read_only: true`; `:36-37` `tmpfs /tmp`; `:38-41` `cap_drop: ALL` y `no-new-privileges:true`; `:52` `postgres:17.6-alpine@sha256:ef257d...`; `:57-58` volumen `postgres-data`; `:59-64` healthcheck `pg_isready`; `:65-67` reinicio y `no-new-privileges`. Red: default de Compose; `docker inspect hist012devops-backend-1` → `User=10001:10001 ReadonlyRootfs=true CapDrop=[ALL] SecurityOpt=[no-new-privileges:true] RestartPolicy=unless-stopped`.

## Detalle de verificación (solo valores medidos)

### Alcance y commit

- Commit medido: `3bdd7e17f5b366cc5e755f37ec5c2fd54d6f3560` (HEAD de `feature/HIST-012-module-catalog`). Código de la historia en `d006aac` (feat), `6b46043` (tests), `73e1be0` (docs/README); `3bdd7e1` solo añade `docs/reports/REPORT-012.md`. `git diff --stat 3bdd7e1..HEAD` vacío al medir.
- Sin cambios de dependencias ni despliegue: `git diff --stat fb94f48..HEAD -- backend/pom.xml backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example` vacío; `git diff --stat 73e1be0..HEAD -- <mismos ficheros>` vacío, por lo que la sección Operación de devops (medida en `73e1be0`) corresponde a los ficheros actuales y no se modificó.
- Sin migraciones nuevas: `git diff --name-only fb94f48..HEAD -- backend/src/main/resources` vacío.
- `./mvnw verify` en `backend/` con `DOCKER_HOST=tcp://dind:2375` (heredado del entorno), log `/tmp/HIST-012/mvn-verify.log`: `BUILD SUCCESS`, `Total time: 05:13 min`, `Finished at: 2026-12-23T11:10:58Z`.
- Árbol de trabajo: solo ficheros ajenos preexistentes sin tocar (`backend/.sonar/`, `sesion*.json`, `sesiones*.tar.gz`, `utils/`). No se modificó código ni tests; solo este REPORT.

### Gates 1–4

- Gate 1: `BUILD SUCCESS`, exit 0 (`mvn-verify.log:785`); `jacoco:check` OK (`All coverage checks have been met`, `:783`).
- Gate 2: `Tests run: 263, Failures: 0, Errors: 0, Skipped: 0` (`mvn-verify.log:767`); incluye `ModulesApiIntegrationTest` (19), `MeModulesApiIntegrationTest` (8), `ModuleCatalogServiceTest` (18), `UserVisibleModulesServiceTest` (5), `ModuleCatalogVerifierTest` (2), `ModuleCatalogStartupFailureTest` (2), `GlobalExceptionHandlerTest` (18), `HexagonalArchitectureTest` (6) y el resto de la suite.
- Gate 3: CSV generado por JaCoCo en `verify` (`backend/target/site/jacoco/jacoco.csv`, 2026-12-23 11:10:50); `python3 scripts/jacoco-coverage.py --base fb94f48` → `NUEVO/MODIFICADO (nivel clase): 99.4% (310/312 líneas) umbral 80% -> CUMPLE`; `GLOBAL (informativo): 98.4% (937/952 líneas)`; `ModuleCatalogUseCase` y `UserModulesUseCase` interfaces sin datos. Sonar: `new_coverage` 96,0 %, `new_line_coverage` 97,8 %, `new_branch_coverage` 88,4 %.
- Gate 4: `./mvnw -B -ntp org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend -Dsonar.scm.revision=3bdd7e17f5b366cc5e755f37ec5c2fd54d6f3560` → `ANALYSIS SUCCESSFUL` (log `/tmp/HIST-012/mvn-sonar.log:128`). Medidas MCP SonarQube: `duplicated_lines_density` 0,8 %, `new_duplicated_lines_density` 0,571 %, `duplicated_lines` 32 / `new_duplicated_lines` 32, `duplicated_blocks` 2; `security_hotspots` 0; `new_bugs` 0; `new_code_smells` 0; complejidad total 364, cognitiva 117 (informativo). QG del proyecto: `ERROR` únicamente por `new_violations`=1 (`java:S3330` en `SecurityConfiguration.java:101`, `creationDate` 2026-12-22, procedente de HIST-010 y ausente del diff de HIST-012; heredado `SEC-001` Baja); `new_coverage` y `new_duplicated_lines_density` en `OK`.

### Gate 5 · Criterios de aceptación 1–12

| CA | Evidencia |
|---|---|
| 1 | `./mvnw verify` en `backend/`: `BUILD SUCCESS`, 263 pruebas / 0 fallidas (`mvn-verify.log:767,785`). |
| 2 | Módulos solo por Flyway: sin migraciones nuevas (`backend/src/main/resources` sin diff) y `V1`–`V3` existentes intactas; la API no crea ni borra (`ModuleCatalogUseCase.java:11-16` solo list/get/update; `ModuleController.java:76,116,171` solo GET/PUT); `POST`/`DELETE` → 405 probado en `ModulesApiIntegrationTest.createAndDeleteModuleEndpointsAreNotExposed:372-390`. |
| 3 | `GET /api/v1/modules` (`ModuleController.java:76-84`), `GET /api/v1/modules/{code}` (`:116-126`) y `PUT /api/v1/modules/{code}` (`:171-194`) editan `name`, `description`, `active` con `version` (`UpdateModuleRequest.java:11-16`); `code` inmutable: `Module.withDetails` conserva `id`/`code` (`Module.java:35-38`) y `updateModuleWithAdminUpdatesFieldsKeepsCodeAndIncrementsVersion:215-235` envía `code` distinto en el cuerpo y responde el original; desactivar/reactivar negocio en `:238-262`. |
| 4 | `ModuleCatalogService.requireModulesRole:71-81`: lectura `READER`/`ADMIN`, escritura solo `ADMIN`; pruebas `listModulesWithReaderSucceeds`, `listModulesWithAdminIsAllowed`, `listModulesWithNoAccessRoleReturns403Uniform` (`:122-134`), `listModulesWithoutRoleRowReturns403Uniform` (`:136-143`), `updateModuleWithReaderReturns403Uniform` (`:194-212`, no modifica datos); unitarias `ModuleCatalogServiceTest` (18). |
| 5 | Módulo inactivo oculto para todos en `/api/v1/me/modules` aunque tenga `ADMIN`: `MeModulesApiIntegrationTest.inactiveModuleWithAdminRoleIsHidden:113-122` y `returnsOnlyActiveModulesWithReaderOrAdminRoleAndRoleField:82-110` (excluye `catalog-it-beta` inactivo y `NO_ACCESS`); visible para gestión en `/api/v1/modules` (`ModulesApiIntegrationTest.listModulesWithAdminShowsAllModulesIncludingInactiveBusinessSortedByCode:90-109`). |
| 6 | `DeclaredModule` marca los cuatro del sistema (`users`, `groups`, `modules`, `access-logs`) (`DeclaredModule.java:8-11,32-42`); `ModuleCatalogService.updateModule:63-65` rechaza `active=false` de sistema; `updateSystemModuleDeactivationReturns409SystemModuleProtected:265-287` exige 409 `SYSTEM_MODULE_PROTECTED` y que siga activo; módulos de negocio sí se desactivan/reactivan (`:238-262`). |
| 7 | `ModuleCatalogVerifier.java:38-49` comprueba todo `DeclaredModule.values()` al arrancar y lanza `IllegalStateException` con los códigos ausentes; `ModuleCatalogVerifierTest:21-41` y `ModuleCatalogStartupFailureTest.startupFailsNamingMissingModulesDeclaredInCode:24-35` verifican `Missing modules declared in code: [modules, access-logs]` y el arranque correcto con todos (`:38-48`); medido también en `dind` por devops (Operación). |
| 8 | `UserVisibleModulesService.java:41-67`: solo `active` y rol `READER`/`ADMIN`; ausencia de fila/`NO_ACCESS` excluidos (`rolesByModule.get` nulo → `hasVisibleRole` falso); pruebas `UserVisibleModulesServiceTest:49-108` y `MeModulesApiIntegrationTest:82-141` (respuesta con `role` y sin inactivos). |
| 9 | `updateWithStaleVersionReturns409OptimisticLockConflict:290-320`: segunda modificación con `version` 0 devuelve 409 `OPTIMISTIC_LOCK_CONFLICT` y conserva el primer cambio; `withDetails` usa la versión recibida (`ModuleCatalogService.java:66-68`), `saveAndFlush` (`ModulePersistenceAdapter.java:34-36`) y handler `GlobalExceptionHandler.java:98-103`. |
| 10 | Contrato generado desde código y probado: `ModulesApiIntegrationTest.openApiContractDocumentsModuleCatalogOperations:393-429` y `MeModulesApiIntegrationTest.openApiContractDocumentsMeModulesEndpoint:168-178` verifican en `/v3/api-docs` las cuatro operaciones, respuestas y `sessionCookie`; `ErrorCode` añade `SYSTEM_MODULE_PROTECTED` (`ErrorCode.java:16`), fila en `docs/api/error-codes.md:33` y `ErrorCodesCatalogTest` (4 pruebas) en verde. |
| 11 | `verify` genera `backend/target/site/jacoco/jacoco.csv` (presente, 2026-12-23 11:10:50) y el `check` global pasa; cobertura nuevo/modificado 99,4 % (gate 3). |
| 12 | Sin secretos reales (gate 6): grep en `backend/src`, README, `docs/api`, configuración y despliegue sin coincidencias; único match ficticio preexistente `backend/src/test/resources/application.properties:4`; devops verificó imagen/historial/compose sin secretos (Operación). |

### Gate 7 · Dependencias

- `./mvnw -B -ntp -l /tmp/HIST-012/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-012/deps.txt` en `backend/`; `python3 scripts/osv-check.py /tmp/HIST-012/deps.txt` → 170 coordenadas Maven únicas; control `org.apache.logging.log4j:log4j-core:2.14.1` → 8 avisos; `VULNERABILIDADES (ids): 0`.
- Dependencias desactualizadas sin vulnerabilidad: no medida (informativa, no bloquea); `backend/pom.xml` sin cambios y sin dependencias nuevas.

### Gate 8 · Seguridad de código

- Validación de entrada: `UpdateModuleRequest.java:11-16` (`@NotBlank @Size(max=120) name`, `@Size(max=500) description`, `@NotNull active`, `@NotNull @Min(0) version`), `@Valid` en `ModuleController.java:175`; 400 `VALIDATION_ERROR` con `fieldErrors` probado en `updateModuleValidatesRequestFields:323-339`. `code` de ruta solo se usa para búsqueda parametrizada (sin SQL dinámico).
- Autenticación/autorización: peticiones no públicas exigen sesión (`SecurityConfiguration.java:92-95`); el email llega solo de `Authentication.getName()` (`ModuleController.java:80,120,179`, `UserModulesController.java:69`), nunca del cuerpo/ruta; `ModuleCatalogService.requireApprovedActor/roleOnModulesModule:71-113` y `UserVisibleModulesService.requireApprovedActor:69-85` exigen usuario `APPROVED` y rol; `PUT` exige `ADMIN` y CSRF (sin CSRF → 403 y sin cambios, `ModulesApiIntegrationTest:342-356`); fallos de usuario no aprobado/inexistente/sin rol → 403 `FORBIDDEN` uniforme sin estado ni datos internos (tests `:122-153,184-192`, `MeModulesApiIntegrationTest:144-165`).
- Errores centralizados: `@RestControllerAdvice` `GlobalExceptionHandler.java:31-163` con handler `ApiException:105-109`; los controllers traducen excepciones de dominio a `AccessDeniedException` o `ApiException` (`ModuleController.java:81-83,121-125,187-193`; `UserModulesController.java:70-72`); `shared` no depende de dominios (`ApiException.java:9-20`).
- Exposición de datos y logs: DTOs propios sin entidades JPA (`ModuleResponse.java:6-12`, `MeModuleResponse.java:6-13`); `/me/modules` oculta inactivos y solo expone módulos con rol visible; sin logs de datos de usuario en servicios/controllers nuevos; `ModuleCatalogVerifier.java:47,49` solo registra códigos ausentes/estado; `GlobalExceptionHandler.java:101` registra solo URI en conflicto y `:113` la traza solo en log.
- Sonar: 0 security hotspots, 0 issues nuevos en código de HIST-012; heredados fuera del diff `java:S3330` (`SEC-001` Baja) y `java:S8786` (`VAL-001` Media).

### Gate 11 · Documentación, estándares y límites

- Documentación: `backend/README.md` actualiza descripción/arquitectura (`:3-15`, `:54`), catálogo y reglas (`:186-223`), error `SYSTEM_MODULE_PROTECTED` (`:307`), pruebas (`:408-421`), APIs (`:436-439`), OpenAPI (`:449-451`), trazabilidad e historial (`:500-511`); `docs/api/error-codes.md:33`; `docs/adr/ADR-014.md` y `docs/design/DESIGN-012.md` coherentes con el código.
- Estándares Spring sobre el diff: DTOs en APIs, inyección por constructor en servicios/controllers/adaptadores, controllers sin lógica de negocio ni SQL, `@RestControllerAdvice` presente, sin entidades JPA expuestas, dominios sin Spring/JPA (`HexagonalArchitectureTest` 6 pruebas OK) y ADR-014 para la decisión arquitectónica.
- Git: commits `d006aac`, `6b46043`, `73e1be0`, `3bdd7e1` en inglés con `tipo: descripción` y cita `(HIST-012)`, en rama `feature/HIST-012-module-catalog` (sin commits a `master`, sin push/merge). Este commit añade solo `docs/reports/REPORT-012.md`.
- Límites de medición: no hay `osv-scanner` ni `dependency-check` instalados; se usó la API OSV vía `scripts/osv-check.py` y SonarQube vía `sonar-maven-plugin` + MCP; `sonar-scanner` CLI no instalado.

## Historial

- devops it.1 (2026-12-23): Operación medida en `dind` sobre `73e1be0`; gate 12 ✅; sin hallazgos `DEP-`; artefactos de despliegue sin cambios.
- verify it.1 (2026-12-23): verificación completa sobre `3bdd7e1` (código en `73e1be0`): gates 1-8 y 11 ✅ (9-10 n.a. Feature; 12 ✅ devops; 13 pendiente review); 263/263 pruebas; cobertura nuevo/modificado 99,4 % (Sonar `new_coverage` 96,0 %); duplicación 0,8 % global / 0,57 % nuevo; OSV 170 coordenadas → 0 vulnerabilidades con control de 8 avisos; 0 secretos; seguridad revisada; documentación al día. Sin hallazgos nuevos ni Críticos/Altos; sin retorno a `dev`. QG Sonar ERROR solo por `SEC-001` heredado fuera del diff.
- review it.1 (2026-12-23): auditoría final en HEAD `bd2e0a2` sobre código `d006aac`/`6b46043` y docs `73e1be0`; `git diff --stat 3bdd7e1..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (verificado vigente); coherencia origen → DESIGN-012 → ADR-014 → código → tests → REPORT correcta, sin desviaciones funcionales; PR no abierta (`gh pr list` sin resultados), eslabón PR y revisor técnico pendientes de la persona; hallazgos abiertos solo `SEC-001` (Baja) y `VAL-001` (Media) heredados fuera del diff, más `REV-001` (Baja, PR no abierta) y `REV-002` (Baja, numeración RSK-004/005 en DESIGN); sin excepciones `EXC-`; recomendación **Aprobado con observaciones**; G2 pendiente de la persona.
- G2 (2026-12-24): **Aprobado con observaciones** · Responsable: Persona responsable de G2 · Se aceptan los riesgos RSK-001/RSK-002/RSK-003 y el conflicto optimista; observaciones con acción planificada `VAL-001`, `SEC-001`, `REV-001` y `REV-002`. Commit `docs: update REPORT-012` en `a458deb`; la decisión final se registra en el commit siguiente. Sin push ni merge.
