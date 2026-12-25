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

Origen `docs/backlog/HIST-015.md` · Loop Feature · DESIGN `docs/design/DESIGN-015.md` / ADR `docs/adr/ADR-017.md` · PR #7 `feat: Authorization engine (HIST-015)` OPEN (`https://github.com/LuisMiguel/app-house-lite/pull/7`) / rama `feature/HIST-015-authorization-engine` · Commit medido `664ecc5` (HEAD en la etapa `devops`; commits de `dev`: `f5c8146`, `ccd20c9`, `021ecf7`, `e0f750c`, `74793fe`, `664ecc5`) · Iteraciones: dev OK (6 commits locales), devops 1; verify y review pendientes

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | Pendiente `verify` | — | — |
| 2 | Pruebas (ejecutadas / fallidas) | Pendiente `verify` | — | — |
| 3 | Cobertura nuevo-modificado (global: informativa) | Pendiente `verify` | — | — |
| 4 | Duplicación | Pendiente `verify` | — | — |
| 5 | Criterios de aceptación | Pendiente `verify` | — | — |
| 6 | Secretos | Pendiente `verify` (devops: 0 secretos en módulo `authorization` y artefactos de despliegue) | `grep` sin coincidencias en `backend/src/main/java/com/apphouse/authorization`; `docker image inspect` sin credenciales; ver Operación | `664ecc5` |
| 7 | Vulnerabilidades críticas | Pendiente `verify` (devops: OSV con control, 0 vulnerabilidades; `pom.xml` sin cambios) | `python3 scripts/osv-check.py /tmp/HIST-015/deps-all.txt` → 175 coordenadas, control `log4j-core:2.14.1` 8 avisos, 0 vulnerabilidades; ver Operación | `664ecc5` |
| 8 | Seguridad de código | Pendiente `verify` | — | — |
| 9 | Regresión (Bugfix) | n.a. | Feature | |
| 10 | Tests intactos (Refactor) | n.a. | Feature | |
| 11 | Documentación | Pendiente `verify` | — | — |
| 12 | Operación | ✅ | `dind` (`DOCKER_HOST=tcp://dind:2375`): sin cambios en `pom.xml`/`Dockerfile`/`docker-compose.yml`/scripts/migraciones/entorno; build y build `--no-cache` (mismo tamaño `289498648` bytes, capas base iguales); compose `up -d --wait --build` healthy; `GET /actuator/health` y `/actuator/health/readiness` 200 `UP`; recuperación tras `docker restart`; usuario `10001:10001`. Ver sección Operación | `664ecc5` |
| 13 | Trazabilidad | Pendiente `review` | — | — |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Sin hallazgos `DEP-` nuevos en la etapa Operación. `verify`/`review` añadirán los suyos si procede. | — |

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

Pendiente de la etapa `verify` (gates 1–8 y 11). Esta sección la completa `verify` con los comandos y valores medidos; `devops` no rellena métricas de compilación, pruebas, cobertura, duplicación ni seguridad de código.

## Historial

- it.1 (2026-12-25): etapa `devops` — gate 12 ✅ en `664ecc5` en `dind`; sin cambios de despliegue ni hallazgos `DEP-`; secciones de `verify`/`review` pendientes.
