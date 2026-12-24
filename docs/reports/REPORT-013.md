# REPORT-013

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-013 (Módulo de gestión de grupos jerárquicos) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones**. Sin hallazgos Críticos/Altos ni gates fallidos: gates 1-8 y 11 ✅ en `aa40cfc`, 12 ✅ en `dind`, 9-10 n.a. (Feature), 13 ✅ con observaciones. Abiertos solo Bajas con acción planificada: `DEP-009` (empaquetado no bit-reproducible, preexistente), `VAL-013` (mover al mismo padre conserva `version`), `REV-006` (PR #5 sin revisor técnico distinto del autor, título `HIST-13` y cuerpo sin enlazar DESIGN/ADR/REPORT). |
| **Verificado (ver Gates)** | **Reverificación `review`:** `git diff --stat a1eda45..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (HEAD `a1eda45`; código verificado en `aa40cfc`). Gates 1-8 y 11 ✅ (verify en `aa40cfc`), 12 ✅ (devops en `dind`), 9-10 n.a. (Feature), 13 ✅ con observaciones (`REV-006`). Abiertos: 0 Críticos, 0 Altos, 0 Medios, 3 Bajas (`DEP-009`, `VAL-013`, `REV-006`). |
| **Debes mirar tú** | 1. **Revisión técnica de la PR #5:** `OPEN`, `MERGEABLE`, base `master`, autor `LuisMiguel`, `reviewRequests: []` y `reviews: []`: no hay revisor técnico distinto del autor; coordina/realiza esa revisión humana y deja constancia en GitHub antes del merge (Done / git.md). 2. **`REV-006` (Baja):** actualizar título/cuerpo de la PR (`HIST-013` en lugar de `HIST-13`, enlaces a `DESIGN-013`/`ADR-015`/`REPORT-013` y estado de etapas) y no incluir en la PR los untracked ajenos (`backend/.sonar/`, `utils/`); los agentes no hacen push ni comentan la PR. 3. **`VAL-013` y `DEP-009` (Bajas):** decidir aceptar sus acciones planificadas (documentar la idempotencia al mover al mismo padre o forzar incremento de versión; fijar `project.build.outputTimestamp`/`SOURCE_DATE_EPOCH` en deuda técnica) o pedir cambio; no bloquean HIST-013. 4. **Riesgos de `DESIGN-013` (RSK-094 a RSK-099):** confirmar que aceptas su estado mitigado por diseño/código/tests (versión obligatoria al mover, autorización provisional aislada, unicidad concurrente, limpieza de pruebas, medición en `dind` y alcance vacío 404). 5. **G2:** firmar la decisión final como persona distinta de quien generó el cambio. |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | **Aprobado con observaciones** · Responsable: persona responsable de G2 (respuesta explícita en esta sesión) · 2026-12-24 · distinto de quien generó el cambio: Sí · Se aceptan las observaciones Bajas con acción planificada `DEP-009`, `VAL-013` y `REV-006`, y los riesgos mitigados `RSK-094` a `RSK-099`; sin excepciones `EXC-`. Condiciones para el merge: revisión técnica de la PR #5 por persona distinta del autor y completar metadatos/cuerpo de la PR. |

## Metadatos

Origen: `docs/backlog/HIST-013.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-013.md` · ADR: `docs/adr/ADR-015.md` · PR: #5 `https://github.com/LuisMiguel/app-house-lite/pull/5` / rama `feature/HIST-013-group-management` · Commit verificado: `a1eda45` (código en `aa40cfc`) · Iteraciones (dev 1, devops 1, verify 1, review 1)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp verify` en `backend/` → BUILD SUCCESS | `aa40cfc` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 342 ejecutadas / 0 fallidas / 0 errores / 0 omitidas (`Tests run: 342, Failures: 0, Errors: 0, Skipped: 0`) | `aa40cfc` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py --base f5065a7` → 99.5 % (369/371 líneas, nivel clase); Sonar `new_coverage` 96.9 %; global informativa 98.7 % (1252/1269). CSV generado por JaCoCo en `mvn verify` | `aa40cfc` |
| 4 | Duplicación | ✅ | SonarQube `app-house-backend`: global 0.6 %, new code 0.36 % (umbral ≤ 5 %); medidas vía MCP `sonarqube` (`get_component_measures`) | `aa40cfc` |
| 5 | Criterios de aceptación | ✅ | 12/12 con evidencia (ver tabla CA en Detalle de verificación) | `aa40cfc` |
| 6 | Secretos | ✅ | `grep` de patrones de credenciales/claves en `backend/src` y `backend/src/main/resources` → 0 coincidencias literales; solo variables de entorno (`backend/src/main/resources/application.yml:7,22`); Sonar security hotspots: 0 | `aa40cfc` |
| 7 | Vulnerabilidades críticas | ✅ | OSV `python3 scripts/osv-check.py /tmp/HIST-013/deps.txt`: 170 coordenadas, 0 vulnerabilidades; control `log4j-core:2.14.1` → 8 avisos (consulta fiable). `versions:display-dependency-updates`: 0 dependencias directas desactualizadas (actualizaciones solo en `Dependency Management` de Spring Boot, informativo). Sonar: 1 vulnerabilidad preexistente `java:S3330` en `SecurityConfiguration.java:101` (fuera del diff, MINOR/LOW) | `aa40cfc` |
| 8 | Seguridad de código | ✅ | Validación de entrada: `@Validated` (`GroupController.java:59`) + `@Valid` (`:121,306,412`) + `@Min/@Max` (`:465-466`) + DTOs `CreateGroupRequest.java:11-13`, `UpdateGroupRequest.java:12-14`, `MoveGroupRequest.java:10-11`; errores centralizados en `GlobalExceptionHandler.java:31,48,98,105,111`; autorización y ocultación 404 en `GroupAccessResolver.java:53-73,75-96`; CSRF estándar; sin logs ni datos sensibles en el código nuevo/DTOs | `aa40cfc` |
| 9 | Regresión (Bugfix) | n.a. | Feature | |
| 10 | Tests intactos (Refactor) | n.a. | Feature | |
| 11 | Documentación | ✅ | `backend/README.md:318-323,438-484,544` (endpoints, errores, pruebas, OpenAPI, historial); `docs/api/error-codes.md:34-39` (6 códigos 409 nuevos); OpenAPI generado desde anotaciones y verificado en `GroupsApiIntegrationTest.java:630-735`; `docs/adr/ADR-015.md` presente | `aa40cfc` |
| 12 | Operación | ✅ | Ver sección Operación: build y `--no-cache` OK, compose `up -d --wait` healthy, salud 200, recuperación tras reinicio, usuario no root y 0 secretos en `dind` | `aa40cfc` |
| 13 | Trazabilidad | ✅ con observaciones | **Revisión `review` en `a1eda45` (lectura):** `docs/backlog/HIST-013.md` (CA1-CA12) → `docs/design/DESIGN-013.md` (G1 Aprobado 2026-12-24, `f5065a7`) → `docs/adr/ADR-015.md` (Aprobado 2026-12-24) → código/tests (`28aa24a`, `9f7d747`, `1654acd`, `aa40cfc`) → `docs/reports/REPORT-013.md` (`b7909fc`, `a1eda45` y sección Review) → PR #5 `OPEN`/`MERGEABLE` (`feature/HIST-013-group-management` → `master`). Observación `REV-006` (Baja): sin revisor técnico asignado y cuerpo de PR sin enlaces a DESIGN/ADR/REPORT | `a1eda45` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-009 | Baja | El empaquetado Maven/Spring Boot no es bit-reproducible: dos builds `--no-cache` del mismo commit producen el mismo tamaño (288 490 835 bytes) pero distinto sha256 de `/app/app.jar` y distinto ID de imagen por marcas de tiempo del archivo (`backend/pom.xml:116`, `backend/Dockerfile:20`). Preexistente y sin cambios en HIST-013. | Planificar en deuda técnica: fijar `project.build.outputTimestamp` o `SOURCE_DATE_EPOCH` en el empaquetado. No bloquea HIST-013. |
| VAL-013 | Baja | Mover un grupo a su mismo padre responde 200 conservando la misma `version` (Hibernate no emite UPDATE al no cambiar `parent_id`): `GroupManagementService.java:114-134`, prueba `GroupManagementServiceTest.java:360-375` y `GroupsApiIntegrationTest.java:444-451`; DESIGN-013:51 lo describe como "actualización válida de versión". No incumple CA1-12 (solo cambia el contrato en un no-op). | Planificar mejora: documentar la idempotencia en README/OpenAPI o forzar incremento de versión si se desea semántica de actualización. No bloquea HIST-013. |
| REV-006 | Baja | **Trazabilidad de PR y revisión humana pendientes.** La PR #5 está `OPEN` y `MERGEABLE` (base `master`, autor `LuisMiguel`), pero `reviewRequests: []` y `reviews: []`: no hay revisor técnico distinto del autor. El título usa `HIST-13` y el cuerpo solo enumera los commits, sin enlazar `DESIGN-013`/`ADR-015`/`REPORT-013` ni el estado de etapas; además el commit de diseño `f5065a7` (`docs: add DESIGN-013`) no cita `(HIST-013)` en el mensaje. No afecta a código, contrato ni gates técnicos. | Acción planificada: actualizar título/cuerpo de la PR y completar la revisión técnica humana antes del merge; futuros commits con cita `(HIST-013)` sin reescribir historial. No bloquea por sí solo; condición de Done. |

## Riesgos abiertos y excepciones

Ninguna excepción a estándares (`EXC-`) pendiente de aprobar en G2. Los riesgos aceptados en G1 (`DESIGN-013` RSK-094 a RSK-099) están mitigados por código, pruebas y documentación: RSK-094 (Media, `version` obligatoria en `MoveGroupRequest` y documentada), RSK-095 (Media, autorización provisional aislada en `GroupAccessResolver`), RSK-096 (Media, traducción de unicidad en `GroupPersistenceAdapter.save`), RSK-097 (Baja, limpieza en `@AfterEach` de `GroupsApiIntegrationTest:113`), RSK-098 (Baja, verificación ejecutada en `dind`) y RSK-099 (Baja, usuario sin grupo tratado como alcance vacío 404). Sin riesgos sin mitigar.

## Desviaciones respecto al DESIGN

Ninguna que cambie decisiones aprobadas. Nota de implementación (declarada por `dev`): mover un grupo a su mismo padre devuelve 200 y conserva la `version` (sin UPDATE de Hibernate) (`GroupManagementService.java:114-134`, `GroupPersistenceAdapter.java:59-68`, `GroupsApiIntegrationTest.java:444-451`); permitido por DESIGN-013:51 y sin efecto en CA1-12; registrado como VAL-013 (Baja). `review` confirma que no hay otras desviaciones funcionales.

## Trazabilidad y PR

Cadena verificada por lectura: `docs/backlog/HIST-013.md` (CA1-CA12) → `docs/design/DESIGN-013.md` (G1 Aprobado 2026-12-24, commit `f5065a7`) → `docs/adr/ADR-015.md` (Aprobado 2026-12-24) → código y pruebas (`28aa24a`, `9f7d747`, `1654acd`, `aa40cfc`; 47 ficheros, +3370/−12) → `docs/reports/REPORT-013.md` (`b7909fc`, `a1eda45` y esta sección) → PR #5.

PR #5: `https://github.com/LuisMiguel/app-house-lite/pull/5`, estado `OPEN`, `mergeable: MERGEABLE`, base `master`, rama `feature/HIST-013-group-management`, autor `LuisMiguel`, sin revisiones (`reviews: []`, `reviewRequests: []`); sin revisor técnico distinto del autor (REV-006). Cuerpo: lista de commits de la rama; sin enlaces a `DESIGN-013`/`ADR-015`/`REPORT-013`. Los untracked `backend/.sonar/` y `utils/` del árbol de trabajo son ajenos y no están en la rama.

## Operación (solo si aplica)

Ámbito: Feature HIST-013. El diff de `dev` no modifica artefactos de despliegue ni dependencias: `git diff --name-only f5065a7..HEAD -- backend/pom.xml docker-compose.yml backend/Dockerfile backend/.dockerignore scripts .env.example` → 0 ficheros. Se verifica en el daemon aislado `dind` que los artefactos existentes construyen, arrancan y siguen sanos.

**Versiones y digests (fijados, nunca `latest`)**
- `docker manifest inspect maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` (`backend/Dockerfile:9`) → índice OCI válido.
- `docker manifest inspect eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` (`backend/Dockerfile:23`) → índice OCI válido.
- `docker manifest inspect postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` (`docker-compose.yml:52`) → índice OCI válido.
- App: `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5`), etiqueta exacta `0.1.0`.
- OSV: no aplica nueva consulta según DESIGN-013 (sin cambios de versiones de dependencias ni imágenes).

**Build y tamaño**
- `time docker build --progress=quiet -t app-house-backend:0.1.0 backend` → real 36.626 s; imagen `sha256:1d008cca496e6a6096cfd8af2d3c5995f2a51e0ac52f886adbd7f7da70552c4b`.
- Tamaño: `docker image inspect app-house-backend:0.1.0 --format '{{.Size}}'` → 288 490 835 bytes (imagen `0.1.0` previa al rebuild: 288 449 495 bytes; +41 340 bytes por el código nuevo).
- Reproducibilidad: `time docker build --no-cache --progress=quiet -t app-house-backend:hist013-repro backend` → real 2m19.374 s, OK; tamaño idéntico 288 490 835 bytes. ID de imagen y `sha256sum /app/app.jar` difieren por marcas de tiempo del empaquetado (`7fdbe46b...` vs `c8b05062...`): hallazgo DEP-009 (Baja, preexistente).

**Imagen y usuario**
- `docker image inspect app-house-backend:0.1.0 --format '{{.Id}} size={{.Size}} user={{.Config.User}}'` → `user=10001:10001`.
- `docker history app-house-backend:0.1.0` sin argumentos ni secretos en capas; `docker image inspect ... --format '{{json .Config.Env}}'` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`.
- `docker run --rm --entrypoint ls app-house-backend:0.1.0 -la /app` → solo `app.jar` (67 299 990 bytes).
- `backend/Dockerfile:37` `USER 10001:10001`; `backend/.dockerignore:13-14` excluye `.env` y `*.env`.

**Arranque, salud y recuperación**
- `docker compose -p hist013devops -f docker-compose.yml --env-file /tmp/HIST-013/compose-vars.txt up -d --wait` (variables de prueba para el proyecto `hist013devops`, puerto 18082) → real 17.494 s.
- `docker compose -p hist013devops -f docker-compose.yml --env-file /tmp/HIST-013/compose-vars.txt ps` → `backend Up (healthy) 0.0.0.0:18082->8080/tcp`; `postgres Up (healthy) 5432/tcp`.
- Logs (`docker compose logs --tail 40 backend`): `Started Application in 8.578 seconds (process running for 9.108)`; Flyway 3 migraciones validadas, esquema al día; `Initial admin bootstrap completed`.
- `curl http://dind:18082/actuator/health` → HTTP 200 `{"groups":["liveness","readiness"],"status":"UP"}`.
- `GET http://dind:18082/api/v1/ping` → HTTP 200 `{"status":"ok"}`.
- Recuperación: `docker compose ... restart backend` → real 1.044 s; `docker compose ... up -d --wait` → backend `Healthy` en 4.670 s reales; `curl /actuator/health` y `/api/v1/ping` → HTTP 200 de nuevo.
- `docker inspect hist013devops-backend-1` → `health=healthy user=10001:10001 restart=unless-stopped readOnly=true mem=536870912 pids=256`.

**Estático (fichero:línea)**
- Puertos: `docker-compose.yml:12-13` publica `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (por defecto solo loopback); `backend/Dockerfile:39` `EXPOSE 8080`. Red: `docker-compose.yml:1-75` no declara redes; Compose crea la red por defecto `hist013devops_default` (observada al crear y eliminada con `down`).
- Dependencias de salud: `docker-compose.yml:9-11` `depends_on.postgres.condition: service_healthy`.
- Health checks: `docker-compose.yml:26-31` (backend, readiness con `wget`) y `:59-64` (postgres, `pg_isready`).
- Reinicio: `docker-compose.yml:32` y `:65` `restart: unless-stopped`.
- Endurecimiento: `docker-compose.yml:33-34` `mem_limit: 512m`, `pids_limit: 256`; `:35` `read_only: true`; `:36-37` `tmpfs /tmp`; `:38-39` `cap_drop: ALL`; `:40-41` y `:66-67` `no-new-privileges:true`; `:42-46` y `:68-72` logging `json-file` con rotación 10m × 3.
- Volúmenes: `docker-compose.yml:57-58` y `:74-75` `postgres-data:/var/lib/postgresql/data`.
- Secretos: `git grep` de patrones de credenciales/claves en ficheros versionados → 0 coincidencias; `.env.example:32,36,48,49` con valores vacíos; `docker-compose.yml:18-22,55-56` exige variables de entorno (`:?`); imagen con 0 secretos (ver arriba). 0 secretos en código, config e imagen.

**Limpieza**
- `docker compose -p hist013devops -f docker-compose.yml --env-file /tmp/HIST-013/compose-vars.txt down` → contenedores y red `hist013devops_default` eliminados; sin `prune` ni borrado de volúmenes (el volumen de prueba `hist013devops_postgres-data` permanece).

## Detalle de verificación (solo valores medidos)

**Comandos y resultados (commit `aa40cfc`, HEAD de código; REPORT en `b7909fc`)**

- Compilación y pruebas: `./mvnw -B -ntp -l /tmp/HIST-013/mvn-verify.log verify` en `backend/` → BUILD SUCCESS; 342 tests, 0 fallos, 0 errores, 0 omitidos (incluye `HexagonalArchitectureTest` 6/6, `GroupsApiIntegrationTest` 20/20, `GroupManagementServiceTest` 34/34, `GroupPersistenceIntegrationTest` 7/7, `ErrorCodesCatalogTest` 4/4).
- Cobertura JaCoCo: CSV/HTML/XML en `backend/target/site/jacoco/` (`backend/pom.xml:119-142`). `python3 scripts/jacoco-coverage.py --base f5065a7` → nuevo/modificado 99.5 % (369/371 líneas, nivel clase; `GroupController.java` 96.7 % 59/61, resto 100 %); global informativa 98.7 % (1252/1269). 5 interfaces/puertos sin datos JaCoCo. SonarQube `new_coverage` 96.9 %.
- SonarQube (MCP `sonarqube`): análisis con `./mvnw -B -ntp -o -l /tmp/HIST-013/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.exclusions=target/**,.sonar/**` (Community Build sin soporte multirrama; análisis sobre `app-house-backend`) → medidas: coverage 97.6 %, new_coverage 96.9 %, duplicated_lines_density 0.6 %, new_duplicated_lines_density 0.3631 %, bugs 0, new_bugs 0, code_smells 1, vulnerabilities 1, complexity 477 y cognitive_complexity 178 (informativos). Quality Gate `ERROR` únicamente por `new_violations=1`, que corresponde al issue preexistente `java:S3330` en `SecurityConfiguration.java:101` (creado 2026-12-22, fuera del diff `f5065a7..HEAD`; MINOR/LOW). Issues abiertos totales 2, ambos preexistentes y fuera del diff; 0 issues en ficheros de HIST-013. Security hotspots: 0.
- Dependencias: `./mvnw -B -ntp -o -l /tmp/HIST-013/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-013/deps.txt`; `python3 scripts/osv-check.py /tmp/HIST-013/deps.txt` → 170 coordenadas Maven, control `log4j-core:2.14.1` → 8 avisos (consulta fiable), `VULNERABILIDADES (ids): 0`. `./mvnw -B -ntp -o -l /tmp/HIST-013/mvn-outdated.log org.codehaus.mojo:versions-maven-plugin:display-dependency-updates` → "No dependencies in Dependencies have newer versions"; actualizaciones listadas solo en `Dependency Management` gestionado por Spring Boot 4.2.1 (informativo).
- Secretos: `grep` de credenciales literales en `backend/src` y `backend/src/main/resources` → 0 coincidencias; `application.yml:7` `${APP_DB_PASSWORD}` y `:22` `${GOOGLE_CLIENT_SECRET}`; Sonar text/secrets analizó 183 ficheros y security hotspots = 0. Sin cambios en `backend/pom.xml`, `docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`, `scripts` (`git diff --name-only f5065a7..HEAD` vacío para esas rutas).
- ArchUnit: `HexagonalArchitectureTest.java:67-76` permite `groups.application` → `users.domain`/`modules.domain`; `:102-106`, `:156-168` API sin infraestructura; `:170-175` `shared.api.error` transversal; 6/6 pruebas OK.
- Seguridad de código (lectura con fichero:línea): validación en DTOs (`CreateGroupRequest.java:11-13`, `UpdateGroupRequest.java:12-14`, `MoveGroupRequest.java:10-11`) y parámetros (`GroupController.java:465-466` `@Min(0)`/`@Min(1)@Max(100)`); errores centralizados en `GlobalExceptionHandler.java:31` (`@RestControllerAdvice`), `:36-60` validación 400, `:92-103` 403/409 versión, `:105-114` `ApiException`/500 sin detalles internos; autorización provisional y subárbol en `GroupAccessResolver.java:53-73` (404/409 fuera de alcance) y `:75-96` (`READER` escritura → 403, sin rol/`NO_ACCESS` → 404); `GroupController.java:477-503` traduce a `ErrorCode` sin exponer mensajes internos; CSRF y sesión por la configuración existente (`GroupsApiIntegrationTest.java:207-220` verifica 403 sin CSRF y no persistencia). DTOs de salida sin secretos (`GroupResponse`, `GroupUserResponse.java:6-11` con id/email/nombre/estado; el listado de usuarios es endpoint autorizado de lectura).

**Criterios de aceptación HIST-013**

| CA | Resultado | Evidencia |
|---|---|---|
| 1 | ✅ | `./mvnw verify` → BUILD SUCCESS, 342 tests / 0 fallidas (log `/tmp/HIST-013/mvn-verify.log`) |
| 2 | ✅ | `GroupController.java:118-475` expone los 8 endpoints bajo `/api/v1/groups`; integración `GroupsApiIntegrationTest.java:131-628` (create/list/get/update/delete/move/tree/users paginado) |
| 3 | ✅ | DTOs validados (`CreateGroupRequest.java:11-13`, `UpdateGroupRequest.java:12-14`) y `GroupController.java:121,306,412`; 400 `VALIDATION_ERROR` por `GlobalExceptionHandler.java:36-60` (`GroupsApiIntegrationTest.java:186-196,356-367`); duplicado 409 `GROUP_NAME_DUPLICATED` (`GroupsApiIntegrationTest.java:152-183,324-335`) |
| 4 | ✅ | `GroupManagementService.java:114-134` (destino, ciclo y alcance) y `GroupsApiIntegrationTest.java:430-510` (cambio de padre, `GROUP_CYCLE` propio/descendiente, `GROUP_MOVE_OUT_OF_SCOPE`) |
| 5 | ✅ | `GroupManagementService.java:96-111` y `GroupsApiIntegrationTest.java:386-428` (`GROUP_ROOT_PROTECTED`, `GROUP_HAS_CHILDREN`, `GROUP_HAS_USERS`, raíz no movible en `:455-463`) |
| 6 | ✅ | `GroupAccessResolver.java:75-97`; pruebas `GroupsApiIntegrationTest.java:198-205,240-258,357-384,512-542,612-627` (`ADMIN` en subárbol, `READER` solo lectura, `READER` escritura 403, sin rol/`NO_ACCESS`/sin grupo 404, no aprobado 403, sin sesión 401 en `:118-129`) |
| 7 | ✅ | `GroupAccessResolver.java:53-59` y `GroupsApiIntegrationTest.java:273-296,417-421,612-618` (grupo fuera de subárbol → 404, no 403) |
| 8 | ✅ | `GroupsApiIntegrationTest.java:337-353` (update versión obsoleta) y `:512-528` (move versión obsoleta) → 409 `OPTIMISTIC_LOCK_CONFLICT`; `GlobalExceptionHandler.java:98-103` |
| 9 | ✅ | Árbol de 4 niveles raíz→scope→child→grandChild en `GroupsApiIntegrationTest.java:83-91`; pruebas de alcance, ciclos y borrados (`:240-298,386-510`) y servicio `GroupManagementServiceTest.java` |
| 10 | ✅ | Contrato `/v3/api-docs` con las 8 rutas y esquemas verificado en `GroupsApiIntegrationTest.java:629-735`; 6 códigos nuevos en `docs/api/error-codes.md:34-39`; `ErrorCodesCatalogTest` 4/4 |
| 11 | ✅ | CSV JaCoCo generado en `mvn verify` (`backend/pom.xml:129-142`); cobertura nuevo/modificado 99.5 % (script) / `new_coverage` 96.9 % (Sonar) ≥ 80 % |
| 12 | ✅ | 0 secretos en código/config (`grep` y Sonar hotspots 0); `application.yml:7,22` solo referencias a variables de entorno |

**Desviación declarada por dev (mover al mismo padre)**

`GroupsApiIntegrationTest.java:444-451` y `GroupManagementServiceTest.java:360-375` confirman que mover un grupo a su mismo padre responde 200 y conserva la `version` (Hibernate no emite UPDATE). No altera los CA: el cambio real de padre sí incrementa la versión (`:441-442`) y los conflictos de versión en cambios reales devuelven 409 (`:337-353,512-528`). Queda registrado como VAL-013 (Baja) en Hallazgos abiertos.

## Review (auditoría)

- **Reverificación:** `git branch --show-current` → `feature/HIST-013-group-management`; `git log --oneline f5065a7..HEAD` → 6 commits (`28aa24a`, `9f7d747`, `1654acd`, `aa40cfc`, `b7909fc`, `a1eda45`), sin commits posteriores a verify; `git diff --stat a1eda45..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío y `git diff --stat a1eda45..HEAD` vacío. Lo verificado en `aa40cfc` sigue vigente.
- **Coherencia diseño ↔ código ↔ documentación ↔ pruebas (lectura):** `GroupController.java:118-475` expone las ocho operaciones con `@Valid`/`@Validated` (`:465-466`), `@SecurityRequirement(sessionCookie)` y traducción de errores (`:477-503`); `GroupManagementService.java:53-159` implementa alta, listado/árbol, consulta, modificación, borrado, movimiento y usuarios paginados con las reglas de `DESIGN-013:45-54`; `GroupAccessResolver.java:45-129` concentra la autorización provisional (rol `groups`, `READER` solo lectura, `NO_ACCESS`/sin rol 404, ocultación de grupos fuera de subárbol 404, destino de movimiento fuera de alcance 409) conforme a `ADR-015`; `Group.java:45-79` conserva `withDetails`/`changeParent` con versión y `GroupCycleException` compatible; `GroupPersistenceAdapter.java:58-74` traduce unicidad y hace flush en borrado; DTOs, `GroupConfiguration.java`, `ErrorCode.java:17-22`, `backend/README.md` y `docs/api/error-codes.md` coinciden con la implementación y el contrato OpenAPI probado en `GroupsApiIntegrationTest.java:629-735`. Única discrepancia textual ya registrada: `DESIGN-013:51` describe el movimiento al mismo padre como "actualización válida de versión" y en la práctica es un no-op 200 con la misma `version` (`VAL-013`, Baja, sin efecto en CA).
- **Trazabilidad (gate 13):** cadena completa `HIST-013` → `DESIGN-013`/`ADR-015` → commits de código/tests/docs → `REPORT-013` → PR #5; commits de dev/devops/verify en formato `tipo: descripción` y con cita `(HIST-013)` (`f5065a7` es `docs: add DESIGN-013`, sin cita; `REV-006`, Baja). Sin commits ajenos al origen en la rama.
- **PR:** `gh pr view 5` → `OPEN`, `MERGEABLE`, autor `LuisMiguel`, base `master`, rama `feature/HIST-013-group-management`, `reviews: []`, `reviewRequests: []`; todos los commits de la rama cumplen `tipo: descripción` y pertenecen a HIST-013 (`f5065a7` sin cita expresa en el mensaje); no hay revisor técnico distinto del autor (`REV-006`).
- **Gates y hallazgos:** gates 1-8, 11 y 12 cumplidos en `aa40cfc`/`dind`; 9-10 n.a. (Feature). La Quality Gate de SonarQube en `ERROR` corresponde únicamente al issue preexistente `java:S3330` en `SecurityConfiguration.java:101`, fuera del diff, sin vulnerabilidades críticas; no es hallazgo de HIST-013. Sin Críticos ni Altos; abiertos `DEP-009`, `VAL-013` y `REV-006` (Bajas con acción planificada). Sin excepciones a aprobar. No se modificó código ni se repitieron mediciones; el script `scripts/next-finding-id.py` no pudo ejecutarse por permiso denegado en la shell y `REV-006` se asignó por búsqueda del máximo `REV-` en `docs/reports` (`REV-005`).

## Historial

- it.1 (2026-12-24): devops OK; gate 12 cumplido en `dind` (build 36.626 s, `--no-cache` 2m19.374 s, arranque healthy 17.494 s, recuperación 4.670 s, 0 secretos); DEP-009 Baja abierto (empaquetado no bit-reproducible, preexistente).
- it.2 (2026-12-24): verify OK; gates 1-8 y 11 cumplidos en `aa40cfc` (342 tests, cobertura nuevo 99.5 %, duplicación 0.6 %, 0 secretos, OSV 0 vulnerabilidades, 12/12 CA); VAL-013 Baja registrado por desviación de no-op al mover al mismo padre.
- it.3 (2026-12-24): review OK con observaciones; reverificación vacía (`a1eda45..HEAD`, código `aa40cfc` vigente), coherencia diseño-código-documentación-pruebas y trazabilidad verificadas por lectura; gate 13 ✅ con observaciones; REV-006 Baja (PR #5 abierta sin revisor técnico, título/cuerpo y cita del commit de diseño); recomendación G2 Aprobado con observaciones; ficha G2 completada, Decisión final pendiente de la persona.
- G2 (2026-12-24): **Aprobado con observaciones** · Responsable: persona responsable de G2 (respuesta explícita en esta sesión), distinta de quien generó el cambio · Se aceptan `DEP-009`, `VAL-013` y `REV-006` con acción planificada y los riesgos `RSK-094` a `RSK-099` mitigados; sin excepciones. Condiciones para el merge: revisión técnica de la PR #5 distinta del autor y completar título/cuerpo de la PR. Sin push ni merge realizados por el agente.
