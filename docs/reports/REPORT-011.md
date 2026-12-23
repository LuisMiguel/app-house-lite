# REPORT-011

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-011 (Códigos de error estables y bloqueo optimista) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones** · Motivo: sin hallazgos Críticos/Altos ni gates fallidos (1-8 y 11 ✅ en `f74e711`; 12 ✅; 9-10 n.a.); trazabilidad completa y coherente por lectura; abiertos solo Bajas con acción planificada (`VAL-001`, `REV-001`, `REV-002`) y falta la revisión técnica humana de la PR #3. Condiciones para el merge: (1) revisión técnica de una persona distinta del autor en la PR #3; (2) corregir la referencia ADR-007→ADR-013 en `backend/README.md:423` y en el cuerpo de la PR #3, y commitear la sincronización documental pendiente del entorno (`DESIGN-011` y `ADR-013`); (3) G2 por persona distinta de quien generó el cambio |
| **Verificado (Ver Gates)** | **Reverificación `review`:** `git diff --stat f74e711..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío y `git diff --stat f74e711..HEAD` vacío (HEAD = `f74e711`): lo verificado sigue vigente. Gates 1-8 y 11 ✅ (verify), 12 ✅ (devops), 9-10 n.a. (Feature), 13 ✅ con observaciones. Abiertos: 0 Críticos, 0 Altos, 0 Medios, 3 Bajas (`VAL-001`, `REV-001`, `REV-002`) |
| **Debes mirar tú** | 1. **Revisión técnica de la PR #3:** abierta por `LuisMiguel`, `headRefOid` `f74e711`, `MERGEABLE`/`CLEAN`, sin `reviewRequests` ni `reviews`: **no hay revisor técnico distinto del autor**. Antes del merge exige/coordina la revisión técnica de una persona distinta del autor. 2. **Referencias documentales al ADR (Baja, `VAL-001`/`REV-001`):** `backend/README.md:423` y el cuerpo de la PR #3 citan `docs/adr/ADR-007.md` en lugar de `docs/adr/ADR-013.md`; el `DESIGN-011` adaptado a ADR-013 está modificado sin commitear y `docs/adr/ADR-013.md` está untracked (reubicación de ADRs del entorno, no tocada por los agentes). No afecta al código; commitear la sincronización y actualizar README/PR. 3. **Riesgos del DESIGN (G1):** RSK-001/RSK-002/RSK-003 (Media) y RSK-004 (Baja) están mitigados por código, tests y documentación; confirma que aceptas su estado mitigado. `REV-002` (Baja): la ficha G1 numera `RSK-003` (Baja) para exponer `version` en `/me`, mientras la tabla del DESIGN lo asigna a `RSK-004` y `RSK-003` es `saveAndFlush` (Media); sin impacto funcional. 4. **Alcance del cambio:** los commits `37c447f`, `3d09272`, `47d02bc` y `f74e711` contienen solo HIST-011 (backend, tests, README, `docs/api/error-codes.md`; 46 ficheros, +1023/−218), sin cambios en `frontend/`, dependencias ni despliegue; `b7376b7` aporta `DESIGN-011` y el ADR. En el árbol hay ficheros ajenos sin commitear (`docs/` del entorno, `sesion*.json`, `backend/.sonar/`) que no deben entrar en la PR. 5. **Excepciones:** no hay excepciones a estándares pendientes de aprobar en G2 |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | La persona que responde · 2026-12-23 · distinto de quien generó el cambio: Sí · Aprobado con observaciones (`VAL-001`, `REV-001`, `REV-002`; revisión técnica humana de la PR #3 pendiente para el merge) |

## Metadatos

Origen: `docs/backlog/HIST-011.md` · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-011.md` (ADR-013) · Rama: `feature/HIST-011-error-codes-optimistic-lock` · Commit de código medido: `f74e711` · PR: pendiente · Iteraciones: devops 1 · verify 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-011/mvn-verify.log verify` en `backend/` con `DOCKER_HOST=tcp://dind:2375`: `BUILD SUCCESS`, exit 0 (log:572-590) | `f74e711` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 200 ejecutadas / 0 fallidas / 0 errores / 0 omitidas (`Tests run: 200, Failures: 0, Errors: 0, Skipped: 0`, `mvn verify`, `/tmp/HIST-011/mvn-verify.log:572`); incluye manejo de errores, catálogo, persistencia optimista, OpenAPI, ping y auth | `f74e711` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py --base master` sobre `backend/target/site/jacoco/jacoco.csv`: **99,4 %** (335/337 líneas) de clases `src/main` nuevas/modificadas, umbral 80 % → CUMPLE; mínima por clase 96,8 % (`AuthMeService`); global informativa 98,2 % (744/758). Sonar: `new_coverage` 94,5 %, `new_line_coverage` 97,1 %, `new_branch_coverage` 84,3 % | `f74e711` |
| 4 | Duplicación | ✅ | SonarQube (MCP/API `app-house-backend`, revisión `f74e711`): `duplicated_lines_density` 0,0 %, `duplicated_lines` 0, `duplicated_blocks` 0, `duplicated_files` 0; `new_duplicated_lines_density` 0,0 %. **Quality gate Sonar: ERROR** solo por `new_violations`=1, correspondiente a `java:S3330` MINOR (`SecurityConfiguration.java:101`, `SEC-001` Baja heredado de REPORT-010, no introducido por HIST-011); sin condiciones Blocker/Critical/High y `security_hotspots` 0 | `f74e711` |
| 5 | Criterios de aceptación | ✅ | CA1–CA12 contrastados con ejecución, tests y código (ver Detalle de verificación); catálogo, migración V3, `@Version`, `409 OPTIMISTIC_LOCK_CONFLICT` y OpenAPI verificados | `f74e711` |
| 6 | Secretos | ✅ | `grep` de patrones de secreto en `backend/src`, `backend/pom.xml`, `backend/README.md`, `docs/api`, `.env.example`, `docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`: solo referencias a variables (`application.yml:7,22`, `docker-compose.yml:19,22,56`), `.env.example:36,49` vacías y valores ficticios de test (`application.properties:3-4`); 0 secretos. Sonar `security_hotspots` 0; devops verificó imagen/historial/compose sin secretos (Operación) | `f74e711` |
| 7 | Vulnerabilidades críticas | ✅ | OSV `POST https://api.osv.dev/v1/querybatch` (`/tmp/HIST-010/osv_querybatch.py`, solo ids): 170 coordenadas Maven únicas (`./mvnw -o dependency:list`) → **0 avisos**; primera consulta de control `org.apache.logging.log4j:log4j-core:2.14.1` → **8 avisos** (consulta válida). Imagen/APK sin cambios de base respecto a devops/REPORT-009 (0 avisos). Informativo no medido: plugin de dependencias desactualizadas | `f74e711` |
| 8 | Seguridad de código | ✅ | Validación de entrada con `@Valid` y `fieldErrors` (`GlobalExceptionHandler.java:36-60,115-141`); errores centralizados con `@RestControllerAdvice` (`GlobalExceptionHandler.java:31-109`, `:98-103` conflicto optimista sin detalles, `:105-109` 500 sin detalles) y `/error` (`ApiErrorController.java:30-54`); sin datos sensibles en respuestas/logs (`GlobalExceptionHandler.java:101` solo URI, `:107` traza solo en log; `ErrorResponse.java:18-21` listas no nulas); credenciales solo por entorno (`application.yml:7,22`). Sonar: sin hallazgos nuevos en código HIST-011; heredados `java:S3330` (`SEC-001` Baja, REPORT-010) y `java:S8786` (`VAL-001` Media, REPORT-010) | `f74e711` |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | ✅ (obs. Baja `VAL-001`) | `backend/README.md` documenta errores, `version` y convención (`:234-273`), APIs (`:357-386`) y pruebas (`:345-355`); `docs/api/error-codes.md` con tablas de `ErrorCode`/`FieldErrorCode` y convención de `version` (`:22-62`); OpenAPI en código y test de contrato (`AuthApiIntegrationTest.java:344-378`). Observación: `backend/README.md:423` cita `docs/adr/ADR-007.md` en lugar de `docs/adr/ADR-013.md` (`VAL-001`, Baja) | `f74e711` |
| 12 | Operación | ✅ | `docker manifest inspect`, `docker compose config/build/up`, `psql`, `curl`, OSV querybatch; detalle en Operación | `f74e711` |
| 13 | Trazabilidad | ✅ con observaciones | **Revisión `review` en `f74e711` (lectura):** cadena `docs/backlog/HIST-011.md` (CA1–CA12) → `docs/design/DESIGN-011.md` (G1 Aprobado con cambios 2026-12-22, `b7376b7`) → `docs/adr/ADR-013.md` (Aprobado 2026-12-22; en el árbol de trabajo untracked por reubicación de ADRs del entorno) → código y tests (`37c447f`, `3d09272`, `47d02bc`, `f74e711`) → `docs/reports/REPORT-011.md` → PR #3 abierta. Referencias residuales a ADR-007 en `backend/README.md:423` (`VAL-001`) y en el cuerpo de la PR #3 (`REV-001`); sin revisor técnico asignado. Sin eslabones ausentes | `f74e711` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| VAL-001 | Baja | **Referencia incorrecta al ADR en `backend/README.md:423`.** El README cita `docs/adr/ADR-007.md` como trazabilidad de HIST-011, cuando el ADR de HIST-011 es `docs/adr/ADR-013.md` (ADR-007 corresponde a HIST-006 y su contenido no trata de errores ni bloqueo optimista; DESIGN-011 y este REPORT referencian ADR-013). No afecta al comportamiento ni al contrato. Confirmado por `review` en `f74e711`. | Acción planificada: corregir la referencia a `docs/adr/ADR-013.md` en `backend/README.md:423` en el siguiente cambio/commit que toque documentación; no bloquea ni requiere retorno a `dev` (Baja). |
| REV-001 | Baja | **Cuerpo de la PR #3 y metadatos desactualizados:** `gh pr view 3` muestra como cuerpo `ADR: docs/adr/ADR-007.md` (debe ser `docs/adr/ADR-013.md`, mismo desajuste que `VAL-001`) y los metadatos de este REPORT aún dicen `PR: pendiente`, cuando la PR #3 está `OPEN` con `headRefOid` `f74e711` (autor `LuisMiguel`, `MERGEABLE`/`CLEAN`, `reviewRequests: []`, `reviews: []`). Además el commit verificado no incluye `docs/adr/ADR-013.md` (untracked) ni la adaptación de `DESIGN-011` a ADR-013 (modificada sin commitear en el árbol por la reubicación de ADRs del entorno). No afecta a código, contrato ni gates técnicos. | Acción planificada: actualizar el cuerpo de la PR #3 (ADR-013 y estado de verificación/REPORT) y commitear la sincronización documental pendiente (`DESIGN-011` y `ADR-013`) con confirmación humana; no requiere retorno a `dev` (Baja). |
| REV-002 | Baja | **Numeración de riesgos en `DESIGN-011`:** la ficha G1 cita `RSK-003` (Baja) para "exponer `version` en `/api/v1/auth/me`", pero la tabla de riesgos del DESIGN asigna ese riesgo a `RSK-004` (Baja) y `RSK-003` (Media) es el `save` sin flush. Ambos riesgos están mitigados; es una incoherencia documental sin efecto funcional ni sobre decisiones aprobadas. | Acción planificada: alinear la numeración en la próxima sincronización documental de `DESIGN-011`; no bloquea ni requiere reabrir G1 (Baja). |

Sin hallazgos `DEP-` abiertos en la etapa devops. Sin hallazgos Críticos/Altos en verify. Hallazgos Sonar heredados de REPORT-010 no introducidos por HIST-011: `SEC-001` Baja (`java:S3330`, `SecurityConfiguration.java:101`, única causa del QG ERROR) y `VAL-001` Media (`java:S8786`, `User.java:26`, código de HIST-009).

## Riesgos abiertos y excepciones

Riesgos de `DESIGN-011` (ninguno queda sin mitigar; evidencia por lectura de código/tests y gates de verify):

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-001 | Cambio de códigos existentes `NOT_FOUND` → `RESOURCE_NOT_FOUND` y `ACCESS_DENIED` → `FORBIDDEN`, con posible impacto en consumidores y tests previos. | Media | Mitigado: exigido por CA4; `ErrorCode.java:12-13`, `GlobalExceptionHandler.java:86-96`, `ApiErrorController.java:67-77`, tests `GlobalExceptionHandlerTest`/`ApiErrorControllerTest`, README y `docs/api/error-codes.md` actualizados; 200/200 pruebas. | Aceptado en G1 (2026-12-22); mitigado |
| RSK-002 | Añadir `version` a records de dominio y entidades JPA puede romper llamadas existentes o el mapeo. | Media | Mitigado: constructores sobrecargados con `version = 0` en `User`, `Group`, `Module`, entidades JPA y `CurrentUser`; mappers copian `version`; `Group.changeParent` conserva versión; suite HIST-001..010 en verde (200/200). | Aceptado en G1 (2026-12-22); mitigado |
| RSK-003 | `save` sin flush podría devolver la versión anterior dentro de transacciones futuras. | Media | Mitigado: `saveAndFlush` en `UserPersistenceAdapter`/`GroupPersistenceAdapter`/`ModulePersistenceAdapter`; pruebas de integración comprueban versión devuelta `1` y conflicto con versión obsoleta en las tres entidades. | Aceptado en G1 (2026-12-22); mitigado |
| RSK-004 | Exponer `version` en `/api/v1/auth/me` añade campos al JSON existente. | Baja | Mitigado: cambio aditivo en `MeResponse`/`GroupResponse`/`CurrentUser`/`AuthResponseMapper`, documentado en README/`docs/api/error-codes.md` y cubierto por `AuthMeServiceTest`/`AuthResponseMapperTest`/`AuthApiIntegrationTest` (esquema OpenAPI). | Aceptado en G1 (2026-12-22); mitigado |

Excepciones a estándares pendientes de aprobación en G2: **ninguna**. (No aplica `EXC-` a HIST-011; `SEC-001`/`VAL-001` heredados de Sonar no son excepciones de este cambio.)

## Desviaciones respecto al DESIGN

Ninguna desviación funcional ni cambio de decisiones aprobadas; G1 no se reabre. Comprobación por lectura (`review`) de `DESIGN-011`/`ADR-013` frente a código y tests:

- `ErrorCode`, `FieldErrorCode`, `FieldErrorDetail`, `ErrorResponse` (`status`, `code`, `message`, `details`, `fieldErrors`, `timestamp`, `path` con listas no nulas) y `GlobalExceptionHandler`/`ApiErrorController` implementan el contrato y los códigos mínimos, incluido el mapeo de `OptimisticLockingFailureException`/`OptimisticLockException` a `409 OPTIMISTIC_LOCK_CONFLICT` sin detalles internos.
- Migración `V3__add_optimistic_lock_version.sql` añade `version INTEGER NOT NULL DEFAULT 0` solo a `app_user`, `app_group` y `app_module` (V1/V2 intactas); `@Version private int version` en las tres entidades JPA, `int version` en dominio sin imports JPA, mappers con `version` y `saveAndFlush` en los adaptadores; `version` propagada a `CurrentUser`, `MeResponse`, `GroupResponse` y `AuthResponseMapper`.
- `docs/api/error-codes.md` y `backend/README.md` documentan catálogo y convención de `version`; `ErrorCodesCatalogTest` mantiene la sincronización; `AuthApiIntegrationTest` cubre el esquema OpenAPI de error y `version`.
- Ajustes permitidos por el DESIGN: campo JPA como `int` (la solución admitía `Integer` o `int`). Diferencia documental detectada: numeración de riesgos de la ficha G1 frente a la tabla (`REV-002`, Baja).
- Omisiones: Loop Feature; `devops` ejecutado (gate 12 ✅). No aplica la nota de omisión de Bugfix/Refactor. No hay desviaciones en la documentación del contrato.

## Trazabilidad y PR

| Eslabón | Referencia | Estado |
|---|---|---|
| Origen | `docs/backlog/HIST-011.md` (CA1–CA12; Feature, Modo Completo) | ✅ Contrastado con gates y tests |
| Diseño (G1) | `docs/design/DESIGN-011.md` (G1 **Aprobado con cambios** 2026-12-22, `b7376b7`) | ✅ Implementación coherente por lectura. En el árbol de trabajo está modificado sin commitear para citar ADR-013 (reubicación de ADRs del entorno); no cambia decisiones |
| ADR | `docs/adr/ADR-013.md` (Aprobado 2026-12-22, HIST-011) | ✅ Decisión coherente con el código; **untracked** en el árbol de trabajo (la reubicación de ADRs del entorno lo separó de `ADR-007`; el commit `b7376b7` contiene el contenido de HIST-011 bajo `ADR-007`). Pendiente commitear (`REV-001`) |
| Código | `37c447f` (`fix`: resolución de marcadores de conflicto en `backend/pom.xml`), `3d09272` (`feat`: bloqueo optimista en users/groups/modules), `47d02bc` (`feat`: códigos de error estables y `fieldErrors`), `f74e711` (`docs`: README) | ✅ 46 ficheros, +1023/−218; commits con formato `tipo: descripción`, en inglés, citando `(HIST-011)`; sin commits ajenos en `master..HEAD` (además del commit de diseño `b7376b7`). `f74e711` = HEAD verificado |
| Tests | `GlobalExceptionHandlerTest` (17), `ApiErrorControllerTest` (9), `ErrorCodesCatalogTest` (4), `User/Group/ModulePersistenceIntegrationTest`, `AuthMeServiceTest`, `AuthResponseMapperTest`, `AuthApiIntegrationTest` (OpenAPI), `Group/Module/User` tests de dominio/mapper/adaptador | ✅ 200 pruebas / 0 fallidas en `f74e711` (verify); cubren CA1–CA12 según REPORT |
| REPORT | `docs/reports/REPORT-011.md` (secciones Operación, verify y esta ficha de `review`) | ✅ Coherente; sin commitear por `review`; debe commitearse sin arrastrar ficheros ajenos |
| PR | **#3** `https://github.com/LuisMiguel/app-house-lite/pull/3` (`feature/HIST-011-error-codes-optimistic-lock` → `master`), `OPEN`, autor `LuisMiguel`, `headRefOid` `f74e711`, `MERGEABLE`/`CLEAN`; cuerpo con `Origen`/`DESIGN`/`REPORT` y `ADR: docs/adr/ADR-007.md` (incorrecto, `REV-001`). `reviewRequests: []`, `reviews: []`: **sin revisor técnico** | ⚠️ Abierta y sin conflictos; falta revisión técnica de persona distinta del autor y corregir la referencia al ADR en el cuerpo |

Coherencia diseño ↔ código ↔ documentación verificada por lectura de `ErrorCode`, `FieldErrorCode`, `FieldErrorDetail`, `ErrorResponse`, `GlobalExceptionHandler`, `ApiErrorController`, `V3__add_optimistic_lock_version.sql`, dominio/JPA/mappers/adaptadores de users/groups/modules, `CurrentUser`/`AuthMeService`/DTOs, `docs/api/error-codes.md`, `backend/README.md` y tests; sin contradicciones funcionales. `git diff --stat f74e711..HEAD` vacío; `git diff --stat f74e711 -- docker-compose.yml backend/Dockerfile backend/.dockerignore .env.example` vacío. Rama `feature/HIST-011-error-codes-optimistic-lock` sincronizada con `origin` (`f74e711`); sin commits en `main`, sin push, merge ni reescritura durante `review`. Ficheros ajenos en el árbol (`docs/` reubicados/modificados o untracked, `sesion*.json`, `backend/.sonar/`) no tocados ni incluidos.

## Operación (solo si aplica)

Aplica: Feature (Modo Completo) con arranque e integración con PostgreSQL; se reutilizan `backend/Dockerfile` y `docker-compose.yml` existentes sin cambiar versiones de imagen ni ficheros de despliegue. Medido con `DOCKER_HOST=tcp://dind:2375` y un fichero de entorno de prueba fuera del repo (`/tmp/HIST-011/compose.env.txt`).

### Versiones, digest y OSV

- `docker manifest inspect` (exit 0) sobre las tres imágenes fijadas por etiqueta exacta + digest:
  - `backend/Dockerfile:9` → `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`
  - `backend/Dockerfile:23` → `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`
  - `docker-compose.yml:52` → `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`
- OSV: una sola llamada `curl -sS -X POST -H 'Content-Type: application/json' --data-binary @/tmp/HIST-011/osv-request.json https://api.osv.dev/v1/querybatch` → HTTP 200, 74 consultas (1 control + 73 paquetes Alpine 3.24.4 obtenidos de la imagen runtime con `apk info -v`). Control `org.apache.logging.log4j:log4j-core` `2.14.1` (Maven): 8 avisos (consulta fiable). Paquetes de la imagen runtime: 0 avisos en las 73 consultas (`results` con avisos = 1, solo el índice 0 de control).

### Build y configuración

- `time docker compose --env-file /tmp/HIST-011/compose.env.txt -f docker-compose.yml build --progress=plain backend` → exit 0, `BUILD_SECONDS=10.816` (capas en caché), imagen `app-house-backend:0.1.0`.
- `docker image inspect app-house-backend:0.1.0 --format ...` → `Id=sha256:9acd724aba62dc2943dd57f9387e078becaddecaeb4431838a5e5382c64eeff2`, `Size=288418409` bytes (`docker image ls` informa 288MB), `User=10001:10001`, `Exposed=8080/tcp`.
- `docker run --rm --entrypoint sh app-house-backend:0.1.0 -c 'id; ls -la /app; ...'` → `uid=10001(app) gid=10001(app) groups=10001(app)`; `/app` solo contiene `app.jar` (67000000+ bytes); sin ficheros `.env*`.
- `docker compose --env-file /tmp/HIST-011/compose.env.txt -f docker-compose.yml config` → exit 0 (90 líneas); servicios `postgres` y `backend`; imágenes `app-house-backend:0.1.0` y `postgres:17.6-alpine@sha256:ef257d...`.
- Build limpio sin caché: `time docker build --no-cache --progress=plain -t app-house-backend:hist011-repro -f backend/Dockerfile backend` → exit 0, `BUILD_NOCACHE_SECONDS=131.790`, tamaño `288418409` bytes e ID `sha256:c2f2e9ab25673968ae0fa12599003d564a112116246feb73131c371e3aa5f34b`. El ID difiere entre builds porque `mvn package` y `apk upgrade` no son reproducibles bit a bit; ADR-004 establece la reproducibilidad por digest registrado (apk upgrade) y el build limpio se completa desde cero sin errores.

### Arranque, migración, salud y recuperación

- `docker compose -p hist011devops --env-file /tmp/HIST-011/compose.env.txt -f docker-compose.yml up -d --wait` → exit 0, `UP_SECONDS=22.290`; `docker compose ps -a` → `backend` `Up ... (healthy)` y `postgres` `Up ... (healthy)`. Se usó el proyecto aislado `hist011devops` para no tocar volúmenes preexistentes del proyecto `app-house` (un intento previo con el volumen preexistente falló por contraseña distinta en PostgreSQL, ajeno a este cambio).
- Migración Flyway V3 aplicada (consulta `psql -U appuser -d appdb` dentro de `hist011devops-postgres-1`):
  - `information_schema.columns` → `app_group|version|integer|NO|0`, `app_module|version|integer|NO|0`, `app_user|version|integer|NO|0`.
  - `flyway_schema_history` → `1|1|create access model|t`, `2|2|seed access reference data|t`, `3|3|add optimistic lock version|t`.
- `curl http://dind:18082/actuator/health/readiness` → HTTP 200, `TIME=0.014825`, `{"status":"UP"}`.
- `curl http://dind:18082/api/v1/ping` → HTTP 200, `TIME=0.019024`, `{"status":"ok"}`.
- Recuperación: `docker compose ... restart backend` → exit 0, `RESTART_SECONDS=0.995`; tras reinicio `Health=starting`, `docker compose ... up -d --wait` → exit 0, `RECOVERY_WAIT_SECONDS=6.146`, `Health=healthy`; `curl /actuator/health/readiness` → HTTP 200 `{"status":"UP"}` y `curl /api/v1/ping` → HTTP 200 `{"status":"ok"}`.
- Limpieza: `docker compose -p hist011devops --env-file /tmp/HIST-011/compose.env.txt -f docker-compose.yml down` → exit 0 (sin `-v`).

### Secretos y estáticos

- `backend/Dockerfile:9` y `:23` fijan tag exacto + digest (sin `latest`); `backend/Dockerfile:37` `USER 10001:10001`; `:39` `EXPOSE 8080`.
- `docker-compose.yml:11` `depends_on: condition: service_healthy`; `:12-13` puertos por variables; `:26-31` healthcheck de `/actuator/health/readiness`; `:32` `restart: unless-stopped`; `:35` `read_only: true`; `:38-41` `cap_drop`/`security_opt`; `:57-58` volumen `postgres-data`; `:59-64` healthcheck de PostgreSQL (`pg_isready`); `:65` `restart: unless-stopped`; `:66` `security_opt`. Red: default de compose (sin redes externas).
- `backend/.dockerignore:12-14` excluye `.env` y `*.env` del contexto; `grep` de secretos en `docker-compose.yml`/`.env.example`/`backend/Dockerfile` solo encuentra referencias a variables (`docker-compose.yml:19`, `:22`, `:56`), sin valores; `Config.Env` de la imagen solo contiene `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; `docker history --no-trunc` sin coincidencias de secretos; sin `.env*` en `/app` ni en la imagen.

## Detalle de verificación (solo valores medidos)

### Alcance y commit

- Commit medido: `f74e711c47e774da63c792e3ee5f895a227691f6` (HEAD de `feature/HIST-011-error-codes-optimistic-lock`). `git diff --stat f74e711..HEAD` vacío.
- Diff de código del Loop: `37c447f~1..f74e711` (46 ficheros, +1023/−218), con cambios en `backend/src/main`, `backend/src/test`, `backend/pom.xml` (solo retirada de marcadores de conflicto de G1), `backend/README.md` y `docs/api/error-codes.md`. Sin cambios en `frontend/`, `docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore` ni `.env.example`.
- `git diff --stat f74e711 -- docker-compose.yml backend/Dockerfile backend/.dockerignore .env.example` vacío: la sección Operación medida por devops en `f74e711` corresponde a los ficheros de despliegue actuales.
- Árbol de trabajo: solo cambios ajenos preexistentes sin tocar (`docs/design/DESIGN-011.md` y otros `docs/` modificados/untracked, `sesion*.json`, `backend/.sonar/`). `DESIGN-011.md` está modificado sin commitear (corrige la referencia ADR-007→ADR-013) y `docs/adr/ADR-013.md` está untracked; no se tocaron. No se modificó código ni tests; solo este REPORT.
- `mvn verify` con `DOCKER_HOST=tcp://dind:2375` (Testcontainers): `BUILD SUCCESS`, exit 0; log `/tmp/HIST-011/mvn-verify.log`.

### Gates 1–4

- Gate 1: compilación y ciclo `verify` OK (`BUILD SUCCESS`).
- Gate 2: 200/200 pruebas pasan (`Tests run: 200, Failures: 0, Errors: 0, Skipped: 0`); incluye `HexagonalArchitectureTest` (dominio sin JPA) y las integraciones con PostgreSQL efímero.
- Gate 3: `python3 scripts/jacoco-coverage.py --base master` → `NUEVO/MODIFICADO (nivel clase): 99.4% (335/337 líneas) umbral 80% -> CUMPLE`; global informativa 98.2 % (744/758). CSV generado por JaCoCo en `mvn verify` (`backend/target/site/jacoco/jacoco.csv`). Sonar: `new_coverage` 94,5 %, `new_line_coverage` 97,1 %.
- Gate 4: análisis Sonar `./mvnw ... org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml` → `ANALYSIS SUCCESSFUL`, `SCM revision ID 'f74e711c47e774da63c792e3ee5f895a227691f6'`. Medidas: duplicación 0,0 % (`new_duplicated_lines_density` 0,0), `duplicated_lines/blocks/files` 0. QG `ERROR` solo por `new_violations`=1 (S3330 heredado); `new_coverage` 94,5 ≥ 80 OK; sin hotspots.

### Gate 5 · Criterios de aceptación 1–12

| CA | Evidencia |
|---|---|
| 1 | `mvn verify` en `backend/`: `BUILD SUCCESS`, 200 pruebas / 0 fallidas (`/tmp/HIST-011/mvn-verify.log:572,590`). |
| 2 | `ErrorResponse` incluye `status`, `code`, `message`, `details`, `fieldErrors`, `timestamp`, `path` (`ErrorResponse.java:9-21`); handlers 400/401/403/404/405/409/415/500 en `GlobalExceptionHandler.java:36-109` y `ApiErrorController.java:30-78`; tests `GlobalExceptionHandlerTest` (17) y `ApiErrorControllerTest` (9) comprueban status/code/message, listas no nulas y path. |
| 3 | `fieldErrors` con `field`/`code`/`message` (`FieldErrorDetail.java:6`, `GlobalExceptionHandler.java:42-44,56-58,115-141`); tests para `REQUIRED`, `SIZE`, `PATTERN`, `INVALID_VALUE` en `GlobalExceptionHandlerTest:57-145` (incluido `version` ausente → `REQUIRED`, `:111-115`). |
| 4 | Códigos mínimos en `ErrorCode.java:9-17` (`VALIDATION_ERROR`, `MALFORMED_REQUEST`, `UNAUTHENTICATED`, `FORBIDDEN`, `RESOURCE_NOT_FOUND` —incluido `METHOD_NOT_ALLOWED`—, `OPTIMISTIC_LOCK_CONFLICT`, `UNSUPPORTED_MEDIA_TYPE`, `INTERNAL_ERROR`); 5xx sin detalles (`GlobalExceptionHandlerTest:243-252`; `GlobalExceptionHandler.java:105-109`). |
| 5 | `docs/api/error-codes.md:22-45` lista todos los códigos con HTTP y significado; `ErrorCodesCatalogTest:18-36` lee el documento desde la raíz y falla si falta algún valor de `ErrorCode`/`FieldErrorCode`; test incluido en la suite (4 tests, OK). |
| 6 | `V3__add_optimistic_lock_version.sql:1-3` añade `version INTEGER NOT NULL DEFAULT 0` a `app_user`, `app_group` y `app_module`; `@Version` en `UserJpaEntity.java:51-53`, `GroupJpaEntity.java:35-37`, `ModuleJpaEntity.java:34-36`; dominio `int version` sin imports JPA (`User.java:23`, `Group.java:19`, `Module.java:13`); aplicada en `dind` según Operación (`information_schema`: integer NO 0; Flyway historia `3 add optimistic lock version t`). `HexagonalArchitectureTest` OK. |
| 7 | Convención documentada en `docs/api/error-codes.md:47-62` y `backend/README.md:260-273`: exigir `version` en el cuerpo (400 `VALIDATION_ERROR`/`fieldErrors` `REQUIRED` si falta), devolver versión nueva; acciones de estado no la exigen. Test de `version` ausente en `GlobalExceptionHandlerTest:111-115`. |
| 8 | Conflictos con dos modificaciones sobre la misma versión: `UserPersistenceIntegrationTest:66-90`, `GroupPersistenceIntegrationTest` (`optimisticLockConflict...`) y `ModulePersistenceIntegrationTest:42-63` verifican `OptimisticLockingFailureException`; `GlobalExceptionHandlerTest:218-240` verifica `409` `OPTIMISTIC_LOCK_CONFLICT` sin detalles para `OptimisticLockingFailureException`/`ObjectOptimisticLockingFailureException` y `OptimisticLockException`; `GlobalExceptionHandler.java:98-103`. (Al no existir aún endpoints de modificación en HIST-011, el 409 se acredita en capa de persistencia + handler, según el diseño.) |
| 9 | Suite completa OK (200 pruebas), incluidos `PingApiIntegrationTest` (6), `PingControllerTest`, `ApiErrorControllerTest` y `GlobalExceptionHandlerTest`; comportamiento de `/api/v1/ping` y `/error` conservado salvo `status`/`fieldErrors`/códigos exigidos; `PingApiIntegrationTest` actualizado y verde. |
| 10 | `AuthApiIntegrationTest.openApiInLocalProfileDocumentsAuthEndpointsSchemeAndErrors:344-378` verde: `/v3/api-docs` incluye `ErrorResponse` (`status`, `code`, `message`, `details`, `fieldErrors`, `timestamp`, `path`), `FieldErrorDetail` (`field`, `code`, `message`) y `version` en `MeResponse`/`GroupResponse`. Esquema generado desde anotaciones/springdoc. |
| 11 | JaCoCo genera CSV en `verify` (`backend/target/site/jacoco/jacoco.csv` presente) y el `check` global ≥ 80 % pasa; cobertura nuevo/modificado 99,4 % (gate 3). |
| 12 | Sin secretos en código/configuración (gate 6): solo `${APP_DB_PASSWORD}`, `${GOOGLE_CLIENT_SECRET}` y valores ficticios de test; sin cambios en `.env.example` ni compose. |

### Gate 7 · Dependencias

- `./mvnw -B -ntp -o dependency:list` sobre `f74e711`: 170 coordenadas Maven únicas.
- OSV `querybatch` (solo ids): control `org.apache.logging.log4j:log4j-core:2.14.1` → 8 avisos (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`, `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, `GHSA-jfh8-c2jp-5v3q`, `GHSA-p6xc-xr62-6r2g`, `GHSA-vc5p-v9hr-52mj`); 170 coordenadas → **0 vulnerabilidades**.
- Dependencias desactualizadas sin vulnerabilidad: no medida (informativa, no bloquea). `backend/pom.xml` solo elimina marcadores de conflicto; no cambia versiones.

### Gate 11 · Documentación y estándares

- `backend/README.md`: descripción, arquitectura, migración V3, errores/códigos, convención `version`, `/me` con versión, pruebas y APIs actualizados; `docs/api/error-codes.md` completo; OpenAPI generado y probado.
- Estándares Spring sobre el diff: `@RestControllerAdvice` presente, DTOs en API (sin entidades JPA), inyección por constructor en adaptadores/servicios, sin lógica de negocio ni SQL en controllers, sin dependencias circulares, ADR-013 presente. Única observación documental: `VAL-001` Baja (`README.md:423` cita ADR-007 en vez de ADR-013).
- Límites de medición: no hay `osv-scanner` ni `dependency-check` instalados; se usó OSV API y Sonar vía plugin Maven + MCP/API. `sonar-scanner` CLI no instalado.

## Historial

- verify it.1 (2026-12-23): verificación completa sobre `f74e711`: gates 1-8 y 11 ✅ (9-10 n.a. Feature), CA1-CA12 con evidencia, 200/200 pruebas, cobertura nuevo/modificado 99,4 %, duplicación 0,0 % (QG Sonar ERROR solo por S3330 heredado), OSV 170 coordenadas → 0 vulnerabilidades con control log4j-core → 8 avisos, 0 secretos, seguridad revisada, documentación al día con observación Baja `VAL-001` (referencia ADR en README). Sin Críticos/Altos; sin retorno a dev.
