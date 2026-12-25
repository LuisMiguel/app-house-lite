# REPORT-015

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-015 (Motor transversal de autorización) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | _(pendiente: la completan `verify`, `review` y la ficha G2)._ En Operación, gate 12 ✅ en `664ecc5`, sin hallazgos `DEP-` ni cambios de despliegue. |
| **Verificado (ver Gates)** | Parcial: gate 12 ✅ medido por `devops` en `664ecc5`; gates 1–11 y 13 pendientes de `verify` y `review` · hallazgos abiertos: pendiente de `verify`/`review` (sin `DEP-` en Operación) |
| **Debes mirar tú** | _(pendiente)_ Riesgos de diseño `RSK-109`–`RSK-116` (`DESIGN-015:108-117`), sin excepciones `EXC-`; no hay cambios de despliegue ni nuevos artefactos. Completar `verify`/`review` antes de G2. |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(pendiente de persona en G2)_ |

## Metadatos

Origen `docs/backlog/HIST-015.md` · Loop Feature · DESIGN `docs/design/DESIGN-015.md` / ADR `docs/adr/ADR-017.md` · PR #7 `feat: Authorization engine (HIST-015)` OPEN (`https://github.com/LuisMiguel/app-house-lite/pull/7`) / rama `feature/HIST-015-authorization-engine` · Commit medido en `verify` `e90426a` (HEAD; único cambio desde `664ecc5` son `REPORT-015.md`; commits de `dev`: `f5c8146`, `ccd20c9`, `021ecf7`, `e0f750c`, `74793fe`, `664ecc5`) · Iteraciones: dev OK (6 commits locales), devops 1 (gate 12 ✅ en `664ecc5`), verify 1 (gates 1–8 y 11; gate 13 pendiente de `review`); review pendiente

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-015/mvn-verify-verify.log verify` → `BUILD SUCCESS` (07:10 min, exit 0). Ver Detalle de verificación | `e90426a` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | Mismo `mvn verify`: `tests: 443 ejecutados, 0 fallos, 0 errores, 0 omitidos`; `jacoco: All coverage checks have been met.` | `e90426a` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py --csv backend/target/site/jacoco/jacoco.csv --base 427fb61` → nuevo/modificado (nivel clase) **97.9 % (843/861 líneas)**, umbral 80 % CUMPLE; global informativo 98.3 % (1832/1864); Sonar `new_coverage` 96.3 %. CSV generado por `verify` | `e90426a` |
| 4 | Duplicación | ✅ | SonarQube `api/measures/component?component=app-house-backend`: `duplicated_lines_density=0.0`, `duplicated_lines=0`, `new_duplicated_lines_density=0.0`, `duplicated_blocks=0`, `duplicated_files=0` (≤5 %). Quality Gate `ERROR` solo por `new_violations=1` (issue preexistente `java:S3330`); hotspots `TO_REVIEW` 0. Ver Detalle | `e90426a` |
| 5 | Criterios de aceptación | ✅ | CA1–CA13 con evidencia (test, ejecución o `fichero:línea`) en "Criterios de aceptación CA1–CA13" del Detalle; sin hallazgos abiertos | `e90426a` |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base 427fb61` → alcance 427fb61 + árbol, 0 ficheros de entorno versionados, **0 secretos confirmados, 0 a revisar, 0 lint**; `grep` sin secretos en `authorization`/`ApprovedUserFilter` (solo `AnonymousAuthenticationToken:12,78`); Sonar hotspots `TO_REVIEW` **0**; devops: 0 secretos en imagen. Ver Detalle | `e90426a` |
| 7 | Vulnerabilidades críticas | ✅ | `python3 scripts/osv-check.py /tmp/HIST-015/deps-all.txt` → 175 coordenadas, `CONTROL log4j-core:2.14.1 -> 8 avisos` (fiable), **0 vulnerabilidades**. `md5sum backend/pom.xml` = `c1a71e97b5685da5abb6e85183809395`, sin cambios desde `664ecc5` (`git diff --stat` vacío); se reutiliza el árbol de dependencias medido por devops en `664ecc5`. Ver Detalle | `e90426a` (deps `664ecc5`) |
| 8 | Seguridad de código | ✅ | Lectura `fichero:línea` sin hallazgos: filtro `ApprovedUserFilter:40-93` + `SecurityConfiguration:28-36,82-86,104-116`; validación DTOs `@Valid/@Validated` (`UserAdministrationController:57,238,299,359,418`; `GroupController:62,124,291,397`; `ModuleController:171`); errores centralizados `GlobalExceptionHandler:32,93-121` y traducción en controladores (`UserAdministrationController:613-635`; `GroupController:456-486`; `ModuleController:188-203`; `AuthController:67-77`; `UserModulesController:62-68`); sin datos sensibles en logs/endpoints. Ver Detalle | `e90426a` |
| 9 | Regresión (Bugfix) | n.a. | Feature | |
| 10 | Tests intactos (Refactor) | n.a. | Feature | |
| 11 | Documentación | ✅ | `git diff --stat 427fb61..HEAD -- backend/README.md` → +108/-35; `backend/README.md:262-292` (motor, precedencia, política, filtro, cambios de códigos), `backend/README.md:671` (historial); `docs/api/error-codes.md:28-30` (401/403/404); anotaciones OpenAPI actualizadas en controladores y verificadas por tests de contrato (`UsersAdministrationApiIntegrationTest:851`, `GroupsApiIntegrationTest:630`, `ModulesApiIntegrationTest:393`, `AuthApiIntegrationTest:344`, `MeModulesApiIntegrationTest:168`). Ver Detalle | `e90426a` |
| 12 | Operación | ✅ | `dind` (`DOCKER_HOST=tcp://dind:2375`): sin cambios en `pom.xml`/`Dockerfile`/`docker-compose.yml`/scripts/migraciones/entorno; build y build `--no-cache` (mismo tamaño `289498648` bytes, capas base iguales); compose `up -d --wait --build` healthy; `GET /actuator/health` y `/actuator/health/readiness` 200 `UP`; recuperación tras `docker restart`; usuario `10001:10001`. Ver sección Operación. Verificado que los ficheros de despliegue no cambian entre `664ecc5` y `e90426a` | `664ecc5` |
| 13 | Trazabilidad | Pendiente `review` | — | — |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Sin hallazgos `VAL-`, `SEC-` ni `DEP-` nuevos en `verify` (gates 1–8 y 11 ✅). Los 2 issues de SonarQube son preexistentes y no introducidos por HIST-015 (detalle en "Calidad" del Detalle de verificación). | — |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-109 a RSK-116 | Riesgos de diseño (`DESIGN-015:108-117`): cambio de códigos 401/404/403, excepción 409 `GROUP_MOVE_OUT_OF_SCOPE`, resolución sin caché, usuarios sin grupo sin alcance, filtro de rutas públicas, retirada de resolvers, `access-logs` sin endpoints y limpieza de datos de prueba | Media/Baja | Corresponden al diseño aprobado en G1; sin riesgo nuevo de operación. `RSK-111` (más consultas por petición sin caché) es informativo de rendimiento y no afecta al artefacto desplegable. Sin excepciones `EXC-`. | G1 (`DESIGN-015`) |

Revisión: no hay excepciones `EXC-` que la persona deba aprobar en G2. No se identifican riesgos nuevos de operación: el cambio no modifica dependencias, imágenes, puertos, volúmenes, secretos ni configuración de despliegue.

## Desviaciones respecto al DESIGN

Ninguna. El cambio no toca `backend/pom.xml`, `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, scripts, migraciones Flyway ni ficheros de entorno/configuración (`git diff --stat` vacío, ver Operación). No se crean artefactos de despliegue nuevos. El build no es reproducible bit a bit (difieren las capas de `apk upgrade` y del JAR por estado del repositorio Alpine y marcas de tiempo de empaquetado), comportamiento preexistente y aceptado en ADR-004 / `RSK-017`, sin cambios en el Dockerfile.

## Trazabilidad y PR

Origen `docs/backlog/HIST-015.md` → `docs/design/DESIGN-015.md` (G1 aprobado 2026-12-25) → `docs/adr/ADR-017.md` → código y tests de `dev` (`f5c8146`, `ccd20c9`, `021ecf7`, `e0f750c`, `74793fe`, `664ecc5`) → `docs/reports/REPORT-015.md` → PR #7 `feat: Authorization engine (HIST-015)` (`OPEN`, rama `feature/HIST-015-authorization-engine`). **Revisión `review`:** pendiente (secciones de `verify` y `review` las completan sus etapas; `dev`/`devops` no las alteran).

## Operación (solo si aplica)

Gate 12: **✅** medido en `dind` (`DOCKER_HOST=tcp://dind:2375`, daemon aislado; nunca Docker del host) sobre el commit `664ecc5`. Sin hallazgos `DEP-` nuevos.

**Alcance estático (sin cambios de despliegue)**
- `git diff --stat 427fb61..HEAD -- backend/pom.xml Dockerfile docker-compose.yml compose.yml scripts` → sin salida (exit 0).
- `git diff --stat 0d1bb45..HEAD -- backend/pom.xml backend/Dockerfile backend/.dockerignore docker-compose.yml backend/src/main/resources/application.yml docs/framework/standards` → sin salida (exit 0).
- `git diff --name-only 0d1bb45..HEAD -- backend/pom.xml backend/Dockerfile docker-compose.yml Dockerfile compose.yml scripts backend/src/main/resources/db/migration` → sin salida (exit 0).
- Migraciones Flyway sin cambios: `backend/src/main/resources/db/migration/{V1,V2,V3}__*.sql`; en el arranque se aplican 3 migraciones (v1–v3) sobre esquema vacío.
- `python3 scripts/repo-state.py` → rama `feature/HIST-015-authorization-engine`, HEAD `664ecc5`, base `origin/master` `427fb61`, 7 commits desde base (1 de diseño + 6 de `dev`), PR #7 `OPEN`; árbol sin modificados; sin seguimiento `backend/.sonar/` y `utils/`.

**Versiones y digests de imágenes (sin cambios)**
- `backend/Dockerfile:9` build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`; `docker manifest inspect <ref>` → exit 0 (índice OCI con manifiestos amd64/arm64/ppc64le/riscv64/s390x).
- `backend/Dockerfile:23` runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`; `docker manifest inspect <ref>` → exit 0 (índice OCI con amd64/arm64).
- `docker-compose.yml:59` `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`; `docker manifest inspect <ref>` → exit 0.
- Sin `latest` en uso: `grep latest` solo encuentra los comentarios `backend/Dockerfile:3` y `docker-compose.yml:56`; todas las imágenes usan etiqueta exacta + digest.

**Endurecimiento y configuración estática (fichero:línea)**
- `backend/Dockerfile:29-30` crea grupo/usuario `app` uid/gid 10001 (`/sbin/nologin`); `backend/Dockerfile:37` `USER 10001:10001`; `backend/Dockerfile:32` `WORKDIR /app`; `backend/Dockerfile:35` copia solo el JAR con `--chown=10001:10001`; `backend/Dockerfile:42` entrypoint `java -XX:MaxRAMPercentage=75.0 -jar /app/app.jar`.
- `backend/.dockerignore:1-14` excluye `target/`, `.mvn/`, logs, IDE y `:12-14` `.env`/`*.env` del contexto de build.
- `docker-compose.yml:13` publica `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (loopback por defecto); `docker-compose.yml:55-82` `postgres` no publica puertos al host (solo `5432/tcp` interno).
- `docker-compose.yml:33-38` healthcheck del backend contra `/actuator/health/readiness`; `docker-compose.yml:9-11` `depends_on` con `postgres.condition: service_healthy`; `docker-compose.yml:66-71` healthcheck de postgres (`pg_isready`); `docker-compose.yml:39` y `:72` `restart: unless-stopped`; `docker-compose.yml:40-48` `mem_limit: 512m`, `pids_limit: 256`, `read_only: true`, `tmpfs /tmp:rw,noexec,nosuid,size=64m`, `cap_drop: ALL`, `security_opt: no-new-privileges:true`; `docker-compose.yml:49-53` y `:75-79` logging `json-file` rotado `10m`/3 ficheros; `docker-compose.yml:64-65` y `:81-82` volumen `postgres-data`.
- Variables por entorno: `docker-compose.yml:14-32` y `:60-63` usan `${VAR}`/`${VAR:?}`; `backend/src/main/resources/application.yml:5-7,16-26,27-34,43` referencian `${APP_*}`/`${GOOGLE_*}`; `.env.example:32,36,41,48,49,69,70` dejan vacías las credenciales y no contienen valores reales.

**Build, tamaño y reproducibilidad**
- `time docker build --progress=quiet -t app-house-backend:hist015 ./backend` → `sha256:097eaa2d33901237e00aff220afe83351bcd02a4882ab2716e6eedcd6e7a0625`, `real 0m40.520s`.
- `docker image inspect --format '{{.Id}} {{.Size}} {{.Config.User}}' app-house-backend:hist015` → `sha256:097eaa2d33901237e00aff220afe83351bcd02a4882ab2716e6eedcd6e7a0625 289498648 10001:10001` (289,5 MB).
- `time docker build --progress=quiet --no-cache -t app-house-backend:hist015-repro ./backend` → `sha256:0aec34f8b6f657f2cc0ac04766b23a6fd0feeb6e96469de76a9dd77c2254ed30`, `real 2m11.987s`.
- `docker image inspect --format '{{.Id}} {{.Size}} {{.Config.User}}' app-house-backend:hist015-repro` → `sha256:0aec34f8b6f657f2cc0ac04766b23a6fd0feeb6e96469de76a9dd77c2254ed30 289498648 10001:10001`.
- `docker image inspect --format '{{json .RootFS.Layers}}'` en ambas imágenes → las 5 primeras capas coinciden; difieren la capa 6 (`RUN apk upgrade --no-cache ...`, `backend/Dockerfile:27-30`) y la capa 8 (copia del JAR, `backend/Dockerfile:35`) por estado del repositorio Alpine y marcas de tiempo de empaquetado (`pom.xml` sin `outputTimestamp`). Mismo tamaño final `289498648` bytes. Reproducibilidad «por digest registrado», no bit a bit (ADR-004 §Decisión 4 / `RSK-017`); no se modifica el Dockerfile.
- `docker compose ... up -d --wait --build` construyó `app-house-backend:0.1.0` (`sha256:3dbe709b43a21d60051be89302e1b30de8381920ceefcdcc954161fbb8b8b006`, `289498648` bytes, `10001:10001`).

**Compose, arranque, salud y recuperación**
- `docker compose -p hist015 --env-file /tmp/HIST-015/compose-vars.txt config --quiet` → exit 0 (variables de prueba ficticias en `/tmp/HIST-015/compose-vars.txt`, sin credenciales reales).
- `time docker compose -p hist015 --env-file /tmp/HIST-015/compose-vars.txt up -d --wait --build` → `real 0m32.281s`; `hist015-postgres-1` y `hist015-backend-1` `Healthy`.
- `docker compose -p hist015 --env-file /tmp/HIST-015/compose-vars.txt ps` → `hist015-backend-1` `Up (healthy)` `0.0.0.0:18083->8080/tcp` (puerto de prueba; `APP_BIND_ADDR=0.0.0.0` solo en el fichero de prueba, el defecto de compose es `127.0.0.1`); `hist015-postgres-1` `Up (healthy)` sin puertos publicados al host.
- HTTP contra `http://dind:18083` (puertos publicados en `dind`): `curl -sS http://dind:18083/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`; `... -w 'health=%{http_code}\n'` → `health=200`; `/actuator/health/readiness` → `readiness=200`; `/api/v1/ping` → `ping=200`.
- `docker compose -p hist015 --env-file /tmp/HIST-015/compose-vars.txt logs --tail 40 backend` → `Started Application in 10.293 seconds (process running for 11.348)`; Flyway aplica 3 migraciones (v1–v3); `ModuleCatalogVerifier: Module catalog verified: all declared modules exist in database`; `InitialAdminRunner: Initial admin bootstrap completed`; sin stack traces ni credenciales en el log.
- `docker inspect --format '{{.Config.User}}' hist015-backend-1` → `10001:10001`; `docker exec hist015-backend-1 id` → `uid=10001(app) gid=10001(app) groups=10001(app)`.
- Recuperación: `docker restart hist015-backend-1` → `hist015-backend-1`; después `time docker compose -p hist015 --env-file /tmp/HIST-015/compose-vars.txt up -d --wait` → `real 0m8.156s`, ambos servicios `Healthy`; `curl -sS http://dind:18083/actuator/health` → `status: UP` y `/actuator/health/readiness` → `readiness_after_restart=200`; logs tras reinicio → `Started Application in 11.891 seconds (process running for 12.531)`.

**Secretos (gate 6)**
- `grep` de `(?i)password|secret|token|credential|api[_-]?key` en `backend/src/main/java/com/apphouse/authorization` → 0 coincidencias; en `ApprovedUserFilter.java` solo aparece el uso legítimo de `AnonymousAuthenticationToken` (`:12`, `:78`).
- `grep` de `(?i)password|secret|token|client[_-]?id|api[_-]?key` en `docker-compose.yml` (`:19,21,22,29,63`), `application.yml` (`:7,20,32,33`) y `.env.example` (`:3,25,36,45,48,49,70,76`) → solo referencias `${VAR}`, comentarios o valores vacíos (placeholders); sin secretos literales.
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:0.1.0` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; `docker history app-house-backend:hist015` no muestra secretos ni comandos ajenos al Dockerfile; `backend/.dockerignore:12-14` excluye ficheros de entorno del contexto. **0 secretos en código, config e imagen.**

**OSV (dependencias sin cambios)**
- `md5sum backend/pom.xml` → `c1a71e97b5685da5abb6e85183809395` (idéntico al medido en `REPORT-014` y sin cambios en el diff: dependencias/versiones iguales).
- `./mvnw -B -ntp -o dependency:list -DoutputFile=/tmp/HIST-015/deps-all.txt -l /tmp/HIST-015/mvn-deps.log` → exit 0.
- `python3 scripts/osv-check.py /tmp/HIST-015/deps-all.txt` → `coordenadas Maven unicas: 175`; `CONTROL log4j-core:2.14.1 -> 8 avisos` (primera consulta `POST https://api.osv.dev/v1/querybatch`; control positivo fiable); `VULNERABILIDADES (ids): 0`. No aplica consulta OSV de imágenes/dependencias nuevas (`DESIGN-015:11,95`): no hay cambios en `pom.xml` ni en los digests de las imágenes.

**Limpieza**
- `docker compose -p hist015 --env-file /tmp/HIST-015/compose-vars.txt down` (sin `-v`): contenedores y red `hist015_default` retirados; el volumen `hist015_postgres-data` permanece por `down` sin `-v`. `docker ps -a --filter label=com.docker.compose.project=hist015 --format '{{.Names}} {{.Status}}'` → sin salida (0 contenedores). No se ejecutó `prune` ni se borraron volúmenes ajenos.

## Detalle de verificación (solo valores medidos)

Ejecutado por `verify` sobre `e90426a` (`git diff --stat 664ecc5..HEAD` solo modifica `docs/reports/REPORT-015.md`; código idéntico a `664ecc5`). Sin cambios de código ni tests por `verify`.

### Calidad (gates 1–4 y 11)

- **Compilación y pruebas (gates 1–2):** en `backend/`, `./mvnw -B -ntp -l /tmp/HIST-015/mvn-verify-verify.log verify` → exit 0, `BUILD SUCCESS (07:10 min)`; `tests: 443 ejecutados, 0 fallos, 0 errores, 0 omitidos`; `jacoco: All coverage checks have been met.`
- **Cobertura (gate 3):** `python3 scripts/jacoco-coverage.py --csv backend/target/site/jacoco/jacoco.csv --base 427fb61` → `NUEVO/MODIFICADO (nivel clase): 97.9% (843/861 líneas) umbral 80% -> CUMPLE`; `GLOBAL (informativo): 98.3% (1832/1864 líneas)`. Clases por debajo del 80 % individual: solo `UserModulesController` 75.0 % (6/8); el resto ≥ 87.5 %; interfaces sin datos JaCoCo: `AuthorizationUseCase`, `UserSpringDataRepository`. CSV generado por el `verify` (formato CSV+HTML+XML en `backend/pom.xml`). Sonar `new_coverage=96.3` (periodo PREVIOUS_VERSION, informativo) confirma ≥ 80 %.
- **Duplicación y calidad (gate 4):** escaneo `./mvnw -B -ntp -l /tmp/HIST-015/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar ...` → `BUILD SUCCESS` (6:12 min; informe subido, CE `SUCCESS`). Lectura mediante API REST de `http://sonarqube:9000/api/` con `curl` (el MCP `sonarqube` respondió 404 en `measures`; `search_my_sonarqube_projects` sí respondió): `api/measures/component?component=app-house-backend&metricKeys=...` → `duplicated_lines_density=0.0`, `duplicated_lines=0`, `new_duplicated_lines_density=0.0`, `duplicated_blocks=0`, `duplicated_files=0`; `ncloc=5804`, `complexity=702` (informativo). **Cumple ≤ 5 %.** `api/hotspots/search?project=app-house-backend` → 0 hotspots (`TO_REVIEW` 0). `api/issues/search?componentKeys=app-house-backend&resolved=false` → 2 issues, ambos preexistentes y fuera del diff de HIST-015: `java:S3330` (MINOR, `SecurityConfiguration.java:111`, creado 2026-12-22; cookie `XSRF-TOKEN` con `HttpOnly=false` requerida por el diseño CSRF de HIST-010, línea no modificada por HIST-015) y `java:S8786` (MAJOR, `User.java:26`, creado 2026-12-20; fichero no tocado por HIST-015). `api/qualitygates/project_status` → `ERROR` únicamente por `new_violations=1` (el `S3330` preexistente cuenta en el periodo `PREVIOUS_VERSION` 2026-12-20); `new_coverage` OK (96.3) y `new_duplicated_lines_density` OK (0.0). No hay issues ni hotspots nuevos introducidos por esta historia.
- **Documentación (gate 11):** `git diff --stat 427fb61..HEAD -- backend/README.md` → `+108 -35`; `grep` confirma en `backend/README.md:262-292` la sección de autorización (motor, precedencia 401→404 módulo→404 alcance→403 rol, política `GLOBAL`/`GROUP_SUBTREE`, `GroupScopeSpecification`/`ScopeFilter`, cambios de códigos y migración) y en `backend/README.md:671` el historial; `docs/api/error-codes.md:28-30` actualiza 401/403/404 sin códigos nuevos; anotaciones OpenAPI de controladores afectados actualizadas y contratos comprobados en `UsersAdministrationApiIntegrationTest:851`, `GroupsApiIntegrationTest:630`, `ModulesApiIntegrationTest:393`, `AuthApiIntegrationTest:344`, `MeModulesApiIntegrationTest:168`.

### Seguridad (gates 6–8)

- **Secretos (gate 6):** `python3 scripts/secret-scan.py --base 427fb61` → `ficheros .env versionados: 0`, `secretos confirmados (patron de token): 0`, `a revisar: 0`, `lint en lineas anadidas: 0`. `grep` de `password|secret|token` en `backend/src/main/java/com/apphouse/authorization` y `ApprovedUserFilter.java` solo encuentra `AnonymousAuthenticationToken` (`ApprovedUserFilter.java:12,78`). Sonar `hotspots` `TO_REVIEW` 0. Se conserva la medición de devops de 0 secretos en la imagen (`664ecc5`, sección Operación).
- **Vulnerabilidades (gate 7):** `python3 scripts/osv-check.py /tmp/HIST-015/deps-all.txt` → `coordenadas Maven unicas: 175`; `CONTROL log4j-core:2.14.1 -> 8 avisos` (consulta de control positiva y fiable); `VULNERABILIDADES (ids): 0`. `md5sum backend/pom.xml` = `c1a71e97b5685da5abb6e85183809395` (idéntico a `664ecc5`); `git diff --stat 427fb61..HEAD -- backend/pom.xml` vacío; sin dependencias ni versiones nuevas, por lo que se reutiliza el árbol de dependencias de devops (`664ecc5`) y se reverifica OSV en esta pasada.
- **Seguridad de código (gate 8):**
  - Autenticación y estado: `ApprovedUserFilter:40-93` revalida `APPROVED` en cada petición no pública; `SecurityConfiguration:28-36` lista única de rutas públicas, `:82-86` bean con `UserRepository`, `:104-116` `PUBLIC_PATHS`/`permitAll` y filtro tras `AnonymousAuthenticationFilter`. No limpia sesión (recuperación sin login, probada en `ApprovedUserFilterTest:81-130` y `UsersAdministrationApiIntegrationTest:771-818`).
  - Autorización y precedencia: `AuthorizationService:64-199`, `ModulePolicy:15-29`, `ScopeFilter:14-26`, `GroupScopeSpecification:18-31`; orden 401→404 módulo→404 alcance→403 en los servicios (`GroupManagementService:55-200`, `UserAdministrationService:74-299`, `ModuleCatalogService:30-58`).
  - Validación de entrada: DTOs existentes con `@Valid`/`@Validated` y anotaciones (`@NotNull`, `@NotBlank`, `@Size`, `@Pattern`, `@Min`) en `UserAdministrationController:57,238,299,359,418`, `GroupController:62,124,291,397`, `ModuleController:171`; validaciones de paginación/versión en servicios (`UserAdministrationService:371-409`, `GroupManagementService:178-183`). Sin DTOs nuevos ni rutas nuevas.
  - Errores centralizados y sin datos sensibles: `GlobalExceptionHandler:32,93-121` devuelve `ErrorCode` con mensajes fijos (`ErrorResponse`), y los controladores traducen las excepciones de autorización a `InsufficientAuthenticationException`/`ApiException(RESOURCE_NOT_FOUND)`/`AccessDeniedException` (`UserAdministrationController:613-635`, `GroupController:456-486`, `ModuleController:188-203`, `AuthController:67-77`, `UserModulesController:62-68`); el mensaje interno de la excepción nunca se serializa y los logs solo registran URI y tipo (`GlobalExceptionHandler:108,120`). `grep` de `log.|System.out|printStackTrace` en `authorization` y `ApprovedUserFilter` sin coincidencias. Pruebas de no fuga: `ModulesApiIntegrationTest:146`, `MeModulesApiIntegrationTest:144`, `AuthApiIntegrationTest:177-198` (`DISABLED` no aparece en la respuesta).

### Criterios de aceptación CA1–CA13

| CA | Resultado | Evidencia concreta |
|---|---|---|
| 1 | ✅ | `mvn verify` `BUILD SUCCESS`; 443 tests, 0 fallos, 0 errores, 0 omitidos (`/tmp/HIST-015/mvn-verify-verify.log`). |
| 2 | ✅ | Sin caché: `AuthorizationService:72-86,146-199` relee usuario, módulo, roles y subárbol en cada llamada; `AuthorizationServiceTest:334` (`readsStateOnEveryCallWithoutCache`); cambio de grupo/rol/estado aplicado en la siguiente petición sin re-login: `UsersAdministrationApiIntegrationTest:771` (`changesTakeEffectOnNextRequestOfAffectedUser`); `ApprovedUserFilterTest:81,94`. |
| 3 | ✅ | `ModulePolicy:21-29` (`READ` READER/ADMIN, `WRITE` solo ADMIN) + `AuthorizationService:127-132`; `AuthorizationServiceTest:259`; en alcance `READER` → 403: `GroupsApiIntegrationTest:357-372,418-425,528-538`; `UsersAdministrationApiIntegrationTest:413-422,519-525,604-609,680-688,760-765`; `ModulesApiIntegrationTest:195-213`; `ExampleResourceAuthorizationTest:160-172,218-221`. |
| 4 | ✅ | `AuthorizationService:72-86` rechaza módulo inexistente/inactivo, `NO_ACCESS` y ausencia de fila con `ModuleInaccessibleException` → 404; `AuthorizationServiceTest:168` (los cuatro casos); `ModulesApiIntegrationTest:122-153,185-193`; `GroupsApiIntegrationTest:240-255`; `UsersAdministrationApiIntegrationTest:309-341`; `ExampleResourceAuthorizationTest:224-232`. |
| 5 | ✅ | Sin sesión/usuario no `APPROVED` → 401 en `AuthController:67-77`, `UserModulesController:62-68`, `ApprovedUserFilter:40-93`; rutas públicas `SecurityConfiguration:28-36,104`; pruebas: `AuthApiIntegrationTest:100,177-198`, `GroupsApiIntegrationTest:119-130,199-203`, `ModulesApiIntegrationTest:77,146`, `UsersAdministrationApiIntegrationTest:190-200`, `MeModulesApiIntegrationTest:69,144`, `PingApiIntegrationTest:48` (ping 200 público), `AuthApiIntegrationTest:114,138,165` (login público 302/403). |
| 6 | ✅ | Precedencia fija documentada (`backend/README.md:267-292`, `ADR-017:61-67`) e implementada (`AuthorizationService:72-132`, servicios): 401→404 módulo→404 alcance→403; unitaria `AuthorizationServiceTest:129,168,271`; ejemplo `ExampleResourceAuthorizationTest:207-222` (lector fuera de alcance → `ScopeViolationException` antes de `WriteOperationForbidden`); integración: `GroupsApiIntegrationTest:199-203,357-384,455-511`; `UsersAdministrationApiIntegrationTest:309-341,413-435,519-525`; `ModulesApiIntegrationTest:122-153,195-213`. |
| 7 | ✅ | `GroupScopeSpecification:18-31` (`group IN visibles OR (includeUngrouped AND group IS NULL)`) y `ScopeFilter:14-26`; `UserSpringDataRepository:15-16` extiende `JpaSpecificationExecutor`, `UserPersistenceAdapter:60-96`; pruebas de árbol de 3 niveles: `AuthorizationServiceTest:41-45,232`; `ScopeFilterTest:15,34,47,58,74`; `UserPersistenceIntegrationTest:245`; `ExampleResourceAuthorizationTest:37-45,144-158`; integración `GroupsApiIntegrationTest:240-272`. |
| 8 | ✅ | Acceso directo fuera de alcance/inexistente y grupos referenciados fuera de subárbol → 404: `AuthorizationService:103-124`; `ExampleResourceAuthorizationTest:182-222`; `GroupsApiIntegrationTest:153-183,274-296,455-511` (destino inexistente 404; excepción declarada 409 `GROUP_MOVE_OUT_OF_SCOPE` para destino existente fuera, CA9); `UsersAdministrationApiIntegrationTest:309-341,425-435,585-599`. |
| 9 | ✅ | `users`, `groups`, `modules` migrados al motor; `access-logs` soportado con política `GROUP_SUBTREE` y catálogo (`DeclaredModule.java:11`, `V2__seed_access_reference_data.sql:10`, `AuthorizationServiceTest:185,222`); `grep` sin referencias a `UserAccessResolver`/`GroupAccessResolver`/`GroupAccessDeniedException`/`ModuleAccessDeniedException` y ficheros eliminados (`git diff --stat`); códigos específicos conservados: `GroupsApiIntegrationTest:455-511` (`GROUP_MOVE_OUT_OF_SCOPE`, `GROUP_CYCLE`), `UsersAdministrationApiIntegrationTest:694-768` (protecciones y 409), `ModulesApiIntegrationTest:265-288` (`SYSTEM_MODULE_PROTECTED`). |
| 10 | ✅ | Recurso de ejemplo solo en tests (`backend/src/test/java/com/apphouse/authorization/example/`, sin referencias en `src/main`); dos módulos (`GROUPS_MODULE`, `LOGS_MODULE`), tres roles, tres niveles y 5 grupos: `ExampleResourceAuthorizationTest:37-45,78-140`; pruebas de listado/roles/404/403/inactivo: `:144-232`; documentado en `backend/README.md:284-288` y `ADR-017:63-66`. |
| 11 | ✅ | `@RestControllerAdvice` existente `GlobalExceptionHandler:32,93-121`; traducción uniforme en controladores (`UserAdministrationController:613-635`, `GroupController:456-486`, `ModuleController:188-203`, `AuthController:67-77`, `UserModulesController:62-68`); pruebas de formato/código: `GroupsApiIntegrationTest:119-130`, `AuthApiIntegrationTest:189-198`, `ModulesApiIntegrationTest:122-153`. |
| 12 | ✅ | JaCoCo CSV generado en `verify` (`formats` CSV/HTML/XML en `backend/pom.xml`, ejecución del report en fase `verify`); `jacoco-coverage.py` → 97.9 % (843/861) del nuevo/modificado, umbral 80 % CUMPLE; Sonar `new_coverage` 96.3 %. |
| 13 | ✅ | 0 secretos: `secret-scan.py --base 427fb61` (0 confirmados/0 a revisar), Sonar hotspots 0, `grep` sin secretos, imagen sin secretos (`664ecc5`); sin cambios en `pom.xml`, dependencias, Docker, compose, scripts, migraciones ni entorno; OSV 0 vulnerabilidades con control log4j. |

### Coherencia con DESIGN-015 / ADR-017 y estándares

Se revisó el diff completo de código y tests: módulo `authorization` con dominio/aplicación Java puro, puerto `AuthorizationUseCase`, `AuthorizationService` sin caché, `ModulePolicy`, `AccessScope`, `ScopeFilter`, `GroupScopeSpecification`, `AuthorizationConfiguration`, `ApprovedUserFilter` en la cadena de seguridad; migración de `users`, `groups`, `modules`, `auth` y `/me/modules`; eliminación de `UserAccessResolver`, `GroupAccessResolver` y excepciones provisionales; sin cambios de rutas, DTOs, `ErrorCode`, migraciones ni dependencias; reglas ArchUnit añadidas en `HexagonalArchitectureTest`. No hay desviaciones no declaradas respecto al DESIGN-015. Verificado `git diff --stat 427fb61..HEAD -- backend/pom.xml backend/Dockerfile backend/.dockerignore docker-compose.yml scripts backend/src/main/resources docs/framework` vacío, y también vacío entre `664ecc5` y `e90426a`, por lo que la sección Operación de devops sigue correspondiendo al commit actual de los ficheros de despliegue. `git status --short` solo muestra `?? backend/.sonar/` y `?? utils/` (artefactos de entorno no versionados, ajenos al cambio). Sin hallazgos `VAL-`/`SEC-`/`DEP-` nuevos.

## Historial

- it.1 (2026-12-25): etapa `devops` — gate 12 ✅ en `664ecc5` en `dind`; sin cambios de despliegue ni hallazgos `DEP-`; secciones de `verify`/`review` pendientes.
- it.2 (2026-12-25): etapa `verify` — gates 1, 2, 3, 4, 5, 6, 7, 8 y 11 ✅ en `e90426a` (443 tests, 0 fallos; cobertura nuevo/modificado 97.9 %; duplicación 0.0 %; hotspots 0; OSV 0 con control); CA1–CA13 con evidencia; sin hallazgos nuevos; gate 13 pendiente de `review`. Quality Gate Sonar `ERROR` solo por `new_violations=1` de issue preexistente `java:S3330` (no introducido por HIST-015).
