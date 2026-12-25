# REPORT-016

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-016 (Registro de accesos y auditoría de cambios administrativos) puede cerrarse y mergearse (PR #8) |
| **Por qué lo decides tú** | Decide una persona distinta de quien generó el cambio (commits de `lld16f`, PR de `LuisMiguel`); el agente solo recomienda |
| **Recomendación del agente** | **Aprobado** · 11/11 gates aplicables en ✅, 0 hallazgos abiertos, riesgos mitigados y trazabilidad completa |
| **Verificado (ver Gates)** | 11 de 11 gates aplicables cumplidos (9 y 10 n.a. · Feature) · hallazgos abiertos: C/A/M/B = 0/0/0/0 |
| **Debes mirar tú** | 1) Revisor técnico de la PR: #8 está OPEN, autor `LuisMiguel`, `reviewRequests: []` y `reviews: []` → antes del merge debe revisarla técnicamente una persona distinta del autor. 2) Riesgos residuales aceptados en G1 (RSK-117…RSK-123): confirma que sus mitigaciones te valen. 3) Observaciones informativas no bloqueantes: quality gate de Sonar en ERROR solo por 1 violación `java:S3330` preexistente fuera del diff (`SecurityConfiguration.java:115`, patrón CSRF de SPA) y `springdoc 3.3.0→3.3.1` con actualización disponible sin vulnerabilidad. 4) Sin excepciones a estándares ni desviaciones respecto al DESIGN. |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Resultado (decisión final)** | LuisMiguel · 2026-12-25 · **Aprobado** (merge de PR #8 tras revisión técnica por persona distinta del autor) |

## Metadatos

Origen: `docs/backlog/HIST-016.md` · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-016.md` (+ `ADR-018`) · PR: #8 / rama `feature/hist-016-audit-logs` · Commit verificado: `2279dc8` · Iteraciones: dev 1 (4 commits), verify 1, devops 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-016/mvn-verify.log verify` → BUILD SUCCESS | 2279dc8 |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | Misma ejecución: 520 ejecutados, 0 fallos, 0 errores, 0 omitidos | 2279dc8 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py` → 98.4 % (1134/1152 líneas, nivel clase); global 98.5 % (informativo); Sonar `new_coverage` 96.8 % (2076 líneas nuevas) | 2279dc8 |
| 4 | Duplicación | ✅ | SonarQube (MCP `sonarqube`, proyecto `app-house-backend`, análisis por `sonar-maven-plugin:4.0.0.4121`): `duplicated_lines_density` 0.8 % (74 líneas), `new_duplicated_lines_density` 0.355 % (≤ 5 %). Observación: quality gate Sonar en ERROR solo por 1 violación preexistente S3330 fuera del diff (ver Detalle) | 2279dc8 |
| 5 | Criterios de aceptación | ✅ | 13/13 con evidencia (ver Detalle, CA1–CA13) | 2279dc8 |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base origin/master` → 0 ficheros de entorno versionados, 0 secretos confirmados, 0 a revisar, 0 lint; Sonar hotspots 0 | 2279dc8 |
| 7 | Vulnerabilidades críticas | ✅ | `mvn dependency:list` + `python3 scripts/osv-check.py /tmp/HIST-016/deps.txt` → 175 coordenadas, control log4j-core:2.14.1 con 8 avisos (consulta fiable), 0 vulnerabilidades; `pom.xml` sin cambios frente a la base | 2279dc8 |
| 8 | Seguridad de código | ✅ | Lectura con fichero:línea (validación, errores centralizados, autorización, sin datos sensibles en logs/endpoints; ver Detalle). Sin hallazgos Crítico/Alto/Medio nuevos | 2279dc8 |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | ✅ | `backend/README.md` (+121/-13) documenta arquitectura, tablas, eventos, catálogo, endpoints/filtros, alcance, retención y variables; `docs/api/audit-actions.md`; `.env.example` con `APP_LOGS_RETENTION_MONTHS`/`APP_LOGS_RETENTION_CRON`; OpenAPI generado desde anotaciones y verificado en perfil `local` | 2279dc8 |
| 12 | Operación | ✅ | Ver sección **Operación**: build y rebuild sin caché OK, `docker compose config` OK, `up -d --wait` healthy, `V4` aplicada y `ddl-auto=validate`, recuperación tras reinicio, variables de retención con defecto, 0 secretos, usuario no root. Ficheros de despliegue sin cambios desde `2279dc8` (`git diff --stat 2279dc8..HEAD` vacío) | 2279dc8 |
| 13 | Trazabilidad | ✅ | `docs/backlog/HIST-016.md` → `DESIGN-016` + `ADR-018` → commits `bea84ca`..`2279dc8` → tests → `docs/reports/REPORT-016.md` → PR #8 | 2279dc8 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

Sin hallazgos abiertos de verificación (VAL-/SEC-), Operación (DEP-) ni revisión (REV-). Crítico/Alto/Medio/Bajo = 0/0/0/0.

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-117 | `PROFILE_INCOMPLETE` se registra como `LOGIN_FAILED` (sin tipo propio en el modelo del backlog) | Media | Documentado en DESIGN-016 y `docs/api/audit-actions.md`; `AccessLogTypeMapper` y pruebas unitarias/de integración; ampliación futura si se exige tipo propio | G1 (2026-12-25) |
| RSK-118 | `access_log` no guarda `group_id`: la visibilidad usa el grupo actual del usuario | Media | Documentado en DESIGN-016/README/catálogo; pruebas de subárbol, sin grupo, sin registro y `group_id` nulo | G1 (2026-12-25) |
| RSK-119 | `email` nulo en `LOGIN_FAILED` sin identidad del proveedor | Media | Columna y DTO anulables, documentado y probado; `user_id` nulo en ese caso | G1 (2026-12-25) |
| RSK-120 | Silenciar fallos de escritura del log puede ocultar una caída de persistencia | Media | `log.error` con tipo/acción/entidad y causa sin datos sensibles, sin relanzar (exigido por CA6); pruebas de fallo de ambos adaptadores | G1 (2026-12-25) |
| RSK-121 | Retención programada concurrente en despliegue multi-instancia | Baja | `DELETE` condicional idempotente en transacción y orden fijo; prueba de dos ejecuciones concurrentes sin error | G1 (2026-12-25) |
| RSK-122 | Mapeo `@JdbcTypeCode(SqlTypes.JSON)` sobre `jsonb` con `ddl-auto=validate` | Media | Prueba de integración con PostgreSQL real (Flyway `V4` + validate + roundtrip JSONB); `V4` aplicada y validada en `dind` | G1 (2026-12-25) |
| RSK-123 | `getRemoteAddr()` detrás de proxy devuelve la IP del proxy | Baja | Se usa la IP de la conexión sin confiar en `X-Forwarded-For`; documentado para el despliegue | G1 (2026-12-25) |
| — | Excepciones a estándares | — | Ninguna (`EXC-` no aplica) | — |

## Desviaciones respecto al DESIGN

Ninguna. El `docker-compose.yml` con las dos variables de retención ya estaba previsto en DESIGN-016 (fila «Dependencias / Docker» y tarea 9). El commit verificado (`2279dc8`) y el árbol posterior a él no contienen cambios de código.

## Trazabilidad y PR

`docs/backlog/HIST-016.md` (CA1–CA13) → `docs/design/DESIGN-016.md` (+ `docs/adr/ADR-018.md`) → commits `5626547` (diseño), `bea84ca`, `75b5313`, `1822fe6`, `ac8cc57`, `2279dc8` → pruebas unitarias, de integración PostgreSQL, API MockMvc, OpenAPI y ArchUnit → `docs/reports/REPORT-016.md` (verify `df7dd3e` y esta sección de review, pendiente de commit en el árbol de trabajo) → PR #8 (`feature/hist-016-audit-logs`, OPEN, autor `LuisMiguel`, https://github.com/LuisMiguel/app-house-lite/pull/8).

- **Revisor técnico distinto del autor**: no consta todavía. `gh pr view 8` → `reviewRequests: []`, `reviews: []`. Requisito obligatorio antes del merge (`git.md`, gate de Done); el autor del cambio es `LuisMiguel`/`lld16f`, por lo que la revisión técnica y G2 deben hacerlas persona(s) distinta(s).
- **Commits**: 7 commits desde `6ced9e0` con formato `tipo: descripción` en inglés y origen `HIST-016` en `bea84ca`…`df7dd3e`; `5626547` (`docs: add DESIGN-016`) omite el ID pero sigue la convención de los commits de diseño previos del repo y apunta al diseño de HIST-016.
- **Reverificación**: `git diff --stat 2279dc8..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío; el único cambio posterior al commit verificado es `docs/reports/REPORT-016.md`. Los ficheros ajenos presentes en el árbol de trabajo (`.opencode/`, `scripts/mvn-summary.py`, `backend/.sonar/`, `utils/`) no pertenecen a la historia y no se incluyen en ningún commit.
- **PR**: cuerpo aún indica REPORT «pendiente de las etapas devops, verify y review»; conviene actualizarlo al cerrar G2. No afecta al código ni a la trazabilidad.

## Operación (solo si aplica)

Aplica: Feature, con nuevas variables de entorno, migración Flyway `V4` y artefactos de despliegue. Todo lo siguiente se midió contra el daemon aislado `dind` (`DOCKER_HOST=tcp://dind:2375`; Docker Server `27.5.1 linux/amd64`), sin usar el Docker del host.

### Versiones y digests fijados

- `backend/Dockerfile:9` — `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` (sin `latest`).
- `backend/Dockerfile:23` — `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` (sin `latest`).
- `docker-compose.yml:61` — `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` (sin `latest`).
- Comprobación con `docker manifest inspect maven:3.9.16-eclipse-temurin-21`, `docker manifest inspect eclipse-temurin:21.0.13_9-jre-alpine` y `docker manifest inspect postgres:17.6-alpine` (índices multi-arquitectura resueltos) y `docker buildx imagetools inspect <imagen> --format '{{json .Manifest.Digest}}'`: los digests actuales coinciden exactamente con los fijados (`sha256:99e6…`, `sha256:ac05…`, `sha256:ef25…`). Sin cambios de imágenes ni de `backend/Dockerfile` en esta etapa; `docker-compose.yml` solo añade el paso de las dos variables de retención (ver abajo).

### Cambio de artefacto en esta etapa

- `docker-compose.yml:33-34`: faltaba pasar `APP_LOGS_RETENTION_MONTHS` y `APP_LOGS_RETENTION_CRON` al contenedor `backend` (solo estaban documentadas en `.env.example`). Se añadieron con defectos `12` y `0 0 3 * * *`:
  `APP_LOGS_RETENTION_MONTHS: "${APP_LOGS_RETENTION_MONTHS:-12}"` y `APP_LOGS_RETENTION_CRON: "${APP_LOGS_RETENTION_CRON:-0 0 3 * * *}"`.
- `docker compose --env-file /tmp/HIST-016/compose-vars.txt config --quiet` → exit 0. `config` muestra en `services.backend.environment` ambos valores por defecto (`APP_LOGS_RETENTION_MONTHS: "12"`, `APP_LOGS_RETENTION_CRON: 0 0 3 * * *`).
- Dentro del contenedor: `docker exec hist016devops-backend-1 printenv APP_LOGS_RETENTION_MONTHS` → `12`; `printenv APP_LOGS_RETENTION_CRON` → `0 0 3 * * *`.
- `backend/src/main/resources/application.yml:72-74`: `app.logs.retention-months: ${APP_LOGS_RETENTION_MONTHS:12}` y `app.logs.retention-cron: "${APP_LOGS_RETENTION_CRON:0 0 3 * * *}"`.
- `.env.example:79-86`: documenta ambas variables opcionales con sus defectos y sin valores reales.
- `backend/README.md:223-224`: documenta ambas variables y sus defectos.

### Build y tamaño

- `time docker build --progress=quiet -t app-house-backend:0.1.0 ./backend` → OK; `real 0m51.115s`; imagen `sha256:1f6daa37e7e79339ba64843789c89bdd90d1ea94381c3df384ba58a823b7403d`.
- `time docker build --progress=quiet --no-cache -t app-house-backend:hist016-repro ./backend` → OK (reconstrucción sin caché); `real 2m12.662s`; imagen `sha256:1a4794513ba8cd4537d78e4f647b193a77992cadc4fb5ab56b9c946af9767254`.
- `docker image inspect --format '{{.Size}}' app-house-backend:0.1.0` → `289571984` bytes (idéntico en `app-house-backend:hist016-repro`: `289571984` bytes). Diferencia de ID esperable por capas dependientes de sello de tiempo (el tamaño es el mismo); el rebuild completo sin caché funciona.
- `docker image inspect --format '{{.Config.User}}' app-house-backend:0.1.0` → `10001:10001`; `docker exec hist016devops-backend-1 id` → `uid=10001(app) gid=10001(app) groups=10001(app)`. `backend/Dockerfile:37` (`USER 10001:10001`), `backend/Dockerfile:35` (solo el jar ejecutable), `backend/Dockerfile:27-30` (usuario no root y endurecimiento aplicado en build).

### Arranque, salud y migración

- `time docker compose -p hist016devops --env-file /tmp/HIST-016/compose-vars.txt up -d --wait` → OK; `real 0m23.009s` (incluye primer arranque de PostgreSQL y espera de health checks).
- Log de arranque (`docker compose -p hist016devops logs --tail 40 backend`):
  - `Flyway`: `Successfully validated 4 migrations`, `Migrating schema "public" to version "4 - create access and audit logs"`, `Successfully applied 4 migrations to schema "public", now at version v4 (execution time 00:00.135s)`.
  - `Spring Boot`: `Started Application in 12.062 seconds (process running for 13.227)`; `Module catalog verified: all declared modules exist in database`; `Initial admin bootstrap completed`.
  - `ddl-auto=validate` en `backend/src/main/resources/application.yml:9-11`; el arranque con el mapeo JPA de `access_log` y `audit_log` (JSONB) completa sin errores de validación de esquema.
- `docker exec hist016devops-postgres-1 psql -U test_user_016 -d appdb -c "select version, description, success from flyway_schema_history order by installed_rank"` → versiones `1, 2, 3, 4`, todas con `success = t`; la `4` es `create access and audit logs`.
- `docker compose -p hist016devops ps`: `backend running healthy 0.0.0.0:18082->8080/tcp`, `postgres running healthy 5432/tcp`.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18082/actuator/health/readiness` → `{"status":"UP"}` y `HTTP 200`.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18082/api/v1/access-logs` → `HTTP 401` con `{"status":401,"code":"UNAUTHENTICATED",...}` (endpoint de HIST-016 expuesto y protegido).

### Recuperación

- `time docker restart -t 10 hist016devops-backend-1` → `real 0m0.937s`.
- Tras el reinicio, `docker compose -p hist016devops logs --tail 40 backend` → `DbMigrate: Current version of schema "public": 4`, `Schema "public" is up to date. No migration necessary.`, `Started Application in 9.319 seconds`.
- `docker compose -p hist016devops ps` → `backend ... running healthy`; `curl ... http://dind:18082/actuator/health/readiness` → `{"status":"UP"}` `HTTP 200`; `docker exec hist016devops-postgres-1 psql ...` mantiene la versión 4 de Flyway.

### Estático y secretos (gate 6)

- `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados (que no son ejemplo): 0`, `secretos confirmados (patron de token): 0`, `a revisar (clave con valor literal): 0`, `lint en lineas anadidas: 0`.
- `backend/.dockerignore:13-14` excluye `.env` y `*.env` del contexto de build; `backend/Dockerfile:35` solo copia el jar; `docker image inspect --format '{{json .Config.Env}}' app-house-backend:0.1.0` → solo variables base de la JRE (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`), sin credenciales ni secretos. `docker history app-house-backend:0.1.0` no muestra `COPY` de ficheros de entorno.
- `docker-compose.yml:9-11` (`depends_on` con `condition: service_healthy`), `:35-40` (health check del backend contra `/actuator/health/readiness`), `:68-73` (health check de PostgreSQL), `:41` y `:74` (`restart: unless-stopped`), `:44-50` (`read_only`, `tmpfs`, `cap_drop: ALL`, `no-new-privileges`), `:66-67` (volumen `postgres-data`), `:13` (puerto publicado configurable).
- `backend/Dockerfile:1-41`: multi-etapa (build Maven + runtime JRE Alpine), usuario `10001:10001`, sin `latest` (tags exactos con digest), sin secretos.

### Limpieza

- `docker compose -p hist016devops --env-file /tmp/HIST-016/compose-vars.txt down` (sin `-v`) → contenedores y red `hist016devops_default` eliminados; no se ejecutó `prune` ni se borraron volúmenes ajenos.

### No medido

- Nada pendiente en esta etapa. OSV no aplica en esta historia según DESIGN-016 (sin dependencias ni imágenes nuevas; G1 lo indica).

## Detalle de verificación (solo valores medidos)

**Comandos y resultados medidos (commit `2279dc8`; árbol de trabajo sin cambios de código salvo este REPORT):**

- `cd backend && ./mvnw -B -ntp -l /tmp/HIST-016/mvn-verify.log verify` → **BUILD SUCCESS** (09:19 min); **520 tests**, 0 fallos, 0 errores, 0 omitidos; genera `backend/target/site/jacoco/jacoco.csv` y `jacoco.xml`.
- `python3 scripts/jacoco-coverage.py` (base `6ced9e0e8f1d`) → **nuevo/modificado (nivel clase): 98.4 % (1134/1152 líneas), CUMPLE ≥ 80 %**; global informativo 98.5 % (2387/2423). Sonar `new_coverage`: **96.8 %** (2076 líneas a cubrir).
- `cd backend && ./mvnw -B -ntp -l /tmp/HIST-016/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend ...` → **ANALYSIS SUCCESSFUL** (SonarQube Community 26.12.0; la edición no admite `sonar.branch.name`, por lo que se analiza el proyecto por defecto `app-house-backend` con el árbol actual).
- Medidas Sonar leídas con MCP `sonarqube`: `ncloc` 7476, `coverage` 97.2 %, `duplicated_lines_density` **0.8 %** (74 líneas), `new_duplicated_lines_density` **0.355 %** (≤ 5 %), `new_coverage` 96.8 %, `vulnerabilities` 1, `security_hotspots` **0**, `bugs` 0, `code_smells` 1, `complexity` 865. **Quality gate `ERROR`** únicamente por `new_violations=1`: `java:S3330` (MINOR, VULNERABILITY, impacto LOW) en `backend/src/main/java/com/apphouse/auth/infrastructure/security/SecurityConfiguration.java:115` (`CookieCsrfTokenRepository.withHttpOnlyFalse()`), línea introducida en `508a850` (HIST-010), **no modificada por HIST-016** (el diff de este fichero solo añade imports y el bean `oauth2LoginFailureHandler`); el token CSRF `XSRF-TOKEN` debe ser legible por el cliente por diseño (patrón SPA). No afecta a la duplicación (gate 4) ni a ningún otro gate.
- `python3 scripts/secret-scan.py --base origin/master` → ficheros de entorno versionados (no ejemplo): 0; secretos confirmados (patrón de token): 0; a revisar (clave con valor literal): 0; lint en líneas añadidas: 0.
- `cd backend && ./mvnw -B -ntp -l /tmp/HIST-016/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-016/deps.txt` → 175 coordenadas Maven únicas. `python3 scripts/osv-check.py /tmp/HIST-016/deps.txt` → `CONTROL log4j-core:2.14.1 -> 8 avisos` (consulta fiable), **VULNERABILIDADES (ids): 0**. `backend/pom.xml` sin cambios frente a `origin/master` (`git diff --stat 6ced9e0..HEAD -- backend/pom.xml` vacío).
- `cd backend && ./mvnw -B -ntp -l /tmp/HIST-016/mvn-outdated.log org.codehaus.mojo:versions-maven-plugin:2.23.0:display-dependency-updates` → única dependencia directa con actualización: `org.springdoc:springdoc-openapi-starter-webmvc-ui 3.3.0 -> 3.3.1`; sin vulnerabilidad conocida en OSV, preexistente y fuera del alcance de HIST-016 (informativo/Baja, no bloquea).
- `git diff --stat 2279dc8..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore .env.example` → vacío (la sección Operación de devops corresponde a los ficheros actuales).

**Criterios de aceptación (CA1–CA13, evidencia concreta):**

- **CA1** `mvn verify` compila y pasa todas las pruebas: BUILD SUCCESS; 520 tests, 0 fallos (`target/surefire-reports`, log `/tmp/HIST-016/mvn-verify.log`).
- **CA2** Eventos de acceso por login correcto, cada denegación (según causa), fallo y logout, con email, fecha/hora, IP y user agent: `AccessLogType.java:6-15` (8 tipos); `AccessLogTypeMapper.java:16-40` (todos los `AccessEventOutcome`/`AccessDenialReason`, incluido `PROFILE_INCOMPLETE → LOGIN_FAILED`); `GoogleAuthenticationService.java:110-117,139-147` (publica `SUCCESS`/`DENIED` con `ip`/`userAgent`); `OAuth2LoginSuccessHandler.java:62-63` (`getRemoteAddr`/`User-Agent`); `OAuth2LoginFailureHandler.java:45-52` (`FAILED`); `AuthController.java:106-113` + `LogoutService.java:27-35` (`LOGOUT`); tests `GoogleAuthenticationServiceTest.java:87-176,178-260` (feliz y todas las causas), `OAuth2LoginSuccessHandlerTest.java:81-118`, `OAuth2LoginFailureHandlerTest.java:37-69`, `LogoutServiceTest.java:24-54`, `AccessLogTypeMapperTest.java:14-56`, `AuditPersistenceIntegrationTest.java:590-655` (login real, logout y pendiente con email/IP/UA) y `AuditApiIntegrationTest.java:493-515` (logout por API).
- **CA3** Las 13 acciones administrativas registradas con actor y valores anterior/nuevo: catálogo `AuditActions.java:12-24`; llamadas en `UserAdministrationService.java:136,162,220,278,302,324,355,375` (8 acciones), `GroupManagementService.java:82,127,158,207` (4), `ModuleCatalogService.java:72` (1); `AuditApiIntegrationTest.java:517-715` ejecuta las 13 operaciones y verifica 13 entradas, `actorId`, `entityType/entityId/groupId` y `previousValue/newValue` de cada una; pruebas unitarias `UserAdministrationServiceTest.java:639-675`, `GroupManagementServiceTest.java:622-670`, `ModuleCatalogServiceTest.java:254-299`.
- **CA4** Puerto reutilizable y catálogo extensible sin migrar: `AuditLogRecorder.java:9-12` (`record(AuditEvent)` con `action` como `String`), `AuditEvent.java`, `AuditActions.java:10` (`^[A-Z][A-Z0-9_]{0,63}$`), `V4__create_access_and_audit_logs.sql:17,19` (`VARCHAR(64)`), `AuditConfiguration.java:83-87` (bean inyectable), `docs/api/audit-actions.md:1-74` (catálogo y cómo añadir códigos sin migración); `AuditDomainCatalogTest.java:9-31` y `AuditLogQueryServiceTest.java:78-104` validan el patrón.
- **CA5** Sin tokens, códigos de autorización, contraseñas ni datos sensibles: los `AuditEvent` solo incluyen `status`, `groupId`, `roles`, `moduleCode`, `role`, `name`, `description`, `parentId`, `firstName`, `lastName`, `active` (`UserAdministrationService.java:142-143,168-169,226-227,284-288,308-309,330-331,361-362,381-382`; `GroupManagementService.java:89-92,133-134,164-168,213-214`; `ModuleCatalogService.java:78-85`); `AccessLogEntry` solo contiene email/IP/user-agent exigidos por el modelo (`AccessLogService.java:62-69`, `AccessLogResponse.java:8-15`); `grep` de `password|secret|token|authorization_code|private key` en `audit` y servicios tocados sin hallazgos salvo nombre de clase `UsernamePasswordAuthenticationToken` ya existente; los tests usan valores ficticios.
- **CA6** Fallo de escritura del log no rompe la operación y queda `log.error`: `AccessEventPublisherAdapter.java:26-42` y `AuditLogRecorderAdapter.java:24-36` capturan `RuntimeException` y registran solo tipo/acción/entidad y causa; `GoogleAuthenticationService.java:150-156`, `OAuth2LoginFailureHandler.java:53-55`, `LogoutService.java:30-35`, `UserAdministrationService.java:497-503`, `GroupManagementService.java:261-267`, `ModuleCatalogService.java:90-96` no propagan; pruebas `AccessEventPublisherAdapterTest.java:45-64` (comprueba `log.error` y ausencia de email/IP/UA), `AuditLogRecorderAdapterTest.java:39-58` (comprueba `log.error` y ausencia de valores sensibles), `GoogleAuthenticationServiceTest.java:114-127,289-300`, `OAuth2LoginFailureHandlerTest.java:91-110`, `LogoutServiceTest.java:56-66`, `UserAdministrationServiceTest.java:663-674`, `GroupManagementServiceTest.java:652-670`, `ModuleCatalogServiceTest.java:285-299`; `LogRetentionSchedulerTest.java:34-45`.
- **CA7** Login correcto actualiza `last_access_at`: `GoogleAuthenticationService.java:110-115` guarda `user.withLastAccess(now)` antes de publicar; `User.java:210-229` (`withLastAccess`); `GoogleAuthenticationServiceTest.java:87-112` (save con `lastAccessAt = now`, versión conservada y orden save→publish) y `AuditPersistenceIntegrationTest.java:590-622` (login real recarga `lastAccessAt` no nulo y coincide con el evento `LOGIN_OK`).
- **CA8** Endpoints paginados, orden descendente y filtros documentados en OpenAPI: `AccessLogController.java:38-119` (`GET /api/v1/access-logs`; `userId`, `type`, `from`, `to`, `page`, `size`) y `AuditLogController.java:38-115` (`GET /api/v1/audit-logs`; `userId`, `action`, `from`, `to`, `page`, `size`); orden `occurred_at DESC, id DESC` en `AccessLogSpringDataRepository.java:38` y `AuditLogPersistenceAdapter.java:61-63`; filtros en `AccessLogSpringDataRepository.java:29-37,43-51` y `AuditLogPersistenceAdapter.java:43-60`; pruebas `AuditPersistenceIntegrationTest.java:350-486` (filtros inclusivos, orden y paginación) y `AuditApiIntegrationTest.java:308-491` (filtros, orden, paginación y validaciones 400/401/404); OpenAPI en `AuditApiIntegrationTest.java:717-764`.
- **CA9** Alcance por subárbol y solo raíz para no registrados/sin grupo/sin `group_id`: `AccessLogSpringDataRepository.java:26-53` (join `app_user`, `u.group_id IN (:visibleGroupIds)`, no agrupados/sin usuario solo con `includesRoot`); `AuditLogPersistenceAdapter.java:43-44` + `GroupScopeSpecification.java:18-31` (`groupId` nulo solo con `includeUngrouped`); autorización de módulo/rol/alcance en `AccessLogQueryService.java:36-38` y `AuditLogQueryService.java:37-39`; pruebas `AuditPersistenceIntegrationTest.java:207-349` (subárbol de 3 niveles, fuera de alcance, sin grupo, no registrado, `group_id` nulo) y `AuditApiIntegrationTest.java:182-290` (READER/ADMIN, NO_ACCESS/sin rol/sin grupo → 404, pendiente → 401, 404 módulo inactivo en :292-307).
- **CA10** Retención configurable (12 meses por defecto), programada, idempotente y concurrente: `application.yml:72-74`; `AuditConfiguration.java:103-115` (falla al arrancar si `retention-months <= 0`); `LogRetentionService.java:34-40` (corte UTC con `minusMonths`); `LogRetentionScheduler.java:24-38` (`@Scheduled(cron = "${app.logs.retention-cron:0 0 3 * * *}")`, `@EnableScheduling` en `AuditConfiguration.java:39`); `LogRetentionPersistenceAdapter.java:25-31` (`@Transactional`, dos `DELETE` condicionales en orden fijo); `AccessLogSpringDataRepository.java:22-24`, `AuditLogSpringDataRepository.java:17-19`; pruebas `LogRetentionServiceTest.java:22-49`, `AuditConfigurationTest.java:67-76`, `LogRetentionPersistenceAdapterTest.java`, `AuditPersistenceIntegrationTest.java:488-588` (purga, conserva recientes, segunda ejecución 0 y dos hilos concurrentes sin error borrando cada fila una vez).
- **CA11** Contrato OpenAPI generado desde el código e incluye los endpoints: anotaciones `@Operation/@Parameter/@ApiResponse/@SecurityRequirement` en ambos controladores; `AuditApiIntegrationTest.java:717-764` (perfil `local`) valida `/v3/api-docs` con paths `/api/v1/access-logs` y `/api/v1/audit-logs`, respuestas 200/400/401/404, `security`, parámetros y esquemas `AccessLogResponse`, `AccessLogPageResponse`, `AuditLogResponse`, `AuditLogPageResponse`, `ErrorResponse`.
- **CA12** JaCoCo genera CSV en `mvn verify` y cobertura ≥ 80 % del código nuevo: `backend/target/site/jacoco/jacoco.csv` presente; `scripts/jacoco-coverage.py` 98.4 % (nivel clase); Sonar `new_coverage` 96.8 % (precisión de líneas nuevas).
- **CA13** Ningún secreto en código ni configuración: `secret-scan.py` 0/0/0/0; `application.yml:5-7,32-33,66` usa variables de entorno; `.env.example` solo documenta defectos no secretos; Sonar hotspots 0; configuración de compose/imagen revisada por devops en la sección Operación.

**Seguridad de código (gate 8, fichero:línea):**

- **Validación de entrada**: `AccessLogController.java:95-108` (`@Pattern` sobre los 8 tipos, `@DateTimeFormat` ISO-8601, `@Min(0)`, `@Min(1) @Max(100)`); `AuditLogController.java:92-105` (`@Pattern(AuditActions.ACTION_PATTERN)` y mismos límites); revalidación en `AccessLogQueryService.java:39-66` y `AuditLogQueryService.java:40-70` (`from <= to`, `page >= 0`, `1 <= size <= 100`, `action`); `AccessLogService.java:45-69` valida tipo y trunca email/IP/user-agent (320/45/512).
- **Autenticación/autorización**: ambos endpoints exigen sesión y rol `READER`/`ADMIN` sobre el módulo `access-logs` con alcance disponible (`AccessLogQueryService.java:36-38`, `AuditLogQueryService.java:37-39`); la visibilidad se aplica siempre en la consulta (`AccessLogSpringDataRepository.java:33-37`, `AuditLogPersistenceAdapter.java:43-44`); 401/404 uniformes en `AccessLogController.java:121-132`, `AuditLogController.java:117-128` y tests de API.
- **Errores centralizados**: `GlobalExceptionHandler.java:32-122` (400 validación/tipo, 401, 403, 404, 405, 409, 415, 500; traza solo en log); los controladores nuevos traducen a `ApiException`/`InsufficientAuthenticationException` y no devuelven trazas ni mensajes internos.
- **Sin datos sensibles en logs/endpoints**: `AccessEventPublisherAdapter.java:36-42` registra solo tipo y causa (sin email/IP/user-agent); `AuditLogRecorderAdapter.java:29-36` registra solo `action`, `entityType` y causa (sin `previous/newValue`); `LogRetentionScheduler.java:28-36` registra conteos/causa; no hay logs nuevos en `auth` con datos de usuario; los DTO `AccessLogResponse.java:8-15` y `AuditLogResponse.java:9-18` no exponen tokens/contraseñas y los valores de auditoría excluyen credenciales/email; `AccessLogController.java`/`AuditLogController.java` no registran nada.
- **Tolerancia a fallos sin datos sensibles**: `AccessEventPublisherAdapterTest.java:46-63` y `AuditLogRecorderAdapterTest.java:40-57` comprueban que el error queda en el log y no incluye email/IP/user-agent ni valores anterior/nuevo.
- **Observación no bloqueante**: Sonar reporta 1 vulnerabilidad LOW preexistente `java:S3330` en `SecurityConfiguration.java:115` (fuera del diff); es el patrón CSRF de cookie legible por SPA (`withHttpOnlyFalse()`), no relacionado con los datos de HIST-016.

## Historial

- it.1 (2026-12-25): verificación OK — gates 1-8, 11-13 cumplidos; 520 tests en verde; cobertura nueva 98.4 %; duplicación 0.8 %; 0 hallazgos abiertos.
- G2 (2026-12-25): decisión final Aprobado por LuisMiguel; merge de PR #8 pendiente de revisión técnica por persona distinta del autor.
- it.2 (2026-12-25): revisión OK — recomendación **Aprobado**; 11/11 gates aplicables ✅ (9 y 10 n.a.), 0 hallazgos abiertos, 7 riesgos mitigados, sin excepciones ni desviaciones; trazabilidad completa; pendiente revisor técnico en PR #8 (sin asignar) y decisión G2.
