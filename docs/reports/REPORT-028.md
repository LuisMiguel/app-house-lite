# REPORT-028

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-028 (pantalla de usuarios: aprobación y roles por módulo) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | _Pendiente de verify y review_ |
| **Verificado (ver Gates)** | _Pendiente de verify y review_ |
| **Debes mirar tú** | _Pendiente de verify y review_ |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen `docs/backlog/HIST-028.md` · Loop Feature · Modo Completo · DESIGN `docs/design/DESIGN-028.md` · Rama `feature/hist-028-gestion-usuarios` · PR pendiente · Commit verificado (Operación) `d2058f6` · Iteraciones: dev — (ver etapas previas), verify pendiente, devops 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | | | |
| 2 | Pruebas (ejecutadas / fallidas) | | | |
| 3 | Cobertura nuevo-modificado (global: informativa) | | | |
| 4 | Duplicación | | | |
| 5 | Criterios de aceptación | | | |
| 6 | Secretos | | | |
| 7 | Vulnerabilidades críticas | | | |
| 8 | Seguridad de código | | | |
| 9 | Regresión (Bugfix) | | | |
| 10 | Tests intactos (Refactor) | | | |
| 11 | Documentación | | | |
| 12 | Operación | ✅ | Ver sección **Operación**: artefactos sin cambios (`docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`); compose válido; build `33.109 s` y tamaño `290 141 041` bytes; segundo `--no-cache` mismo tamaño (`DEP-009` preexistente de bit-reproducibilidad); arranque healthy `16.825 s`; `/actuator/health` y `/actuator/health/readiness` 200; reinicio vuelve a healthy; fallo claro con `APP_LOGS_RETENTION_MONTHS=0`; usuario `10001:10001`, `read_only`, `cap_drop: ALL`; versiones fijadas por tag+digest; 0 secretos en ficheros de despliegue e imagen | `d2058f6` |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-009 | Baja | Empaquetado Maven/Spring Boot no bit-reproducible (preexistente y ajeno a HIST-028): dos builds `--no-cache` dan el mismo tamaño de imagen (`290 141 041` bytes) pero distinto `image ID` y distinto `sha256` del jar. Sin hallazgos `DEP-` nuevos en la etapa de operación (siguiente ID libre `DEP-013`, no usado). | Seguimiento como deuda técnica; no bloquea (preexistente) |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| — | Sin excepciones propuestas en Operación | — | — | — |

## Desviaciones respecto al DESIGN

Ninguna en Operación: DESIGN-028 excluye cambios de Docker, CI, dependencias y variables de entorno; no se modifican ficheros de despliegue ni código de aplicación en esta etapa.

## Trazabilidad y PR

HIST-028 → DESIGN-028 → artefactos de despliegue existentes (`docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`) verificados sin cambios → REPORT-028 (sección Operación). PR: pendiente.

## Operación (solo si aplica)

Aplica por ser Feature (FRAMEWORK §3). DESIGN-028 no introduce cambios en `Dockerfile`, `docker-compose.yml`, scripts, dependencias ni variables de entorno; se verifican y miden los artefactos existentes en el daemon aislado `dind`.

### Entorno y alcance

- `docker version`: cliente `29.10.2`, servidor `27.5.1` (API mínima `1.24`), conexión contra `dind` sin cambiar `DOCKER_HOST`.
- `python3 scripts/repo-state.py`: rama `feature/hist-028-gestion-usuarios`, HEAD `d2058f6`, 12 commits por delante de `origin/master`, cambios de HIST-028 sin ficheros de despliegue.
- Proyecto Compose aislado `-p hist028devops` con variables de prueba en `/tmp/028/compose-vars.txt` (sin valores reales; el proyecto `hist014devops` ya existente no se tocó).
- `docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt config -q` → salida vacía, código `0` (compose válido).

### Versiones y digests

- Imagen de aplicación: `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5`), etiqueta fija, nunca `latest`; en la prueba se usó `APP_IMAGE_TAG=hist028` con la imagen construida localmente.
- PostgreSQL: `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` (`docker-compose.yml:92`). `docker image inspect --format '{{json .RepoDigests}}' postgres:17.6-alpine` → `["postgres@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94"]` (coincide con el fijado).
- Bases del backend: `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` (`backend/Dockerfile:9`) y `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` (`backend/Dockerfile:23`); tags y digests exactos, sin `latest`.
- **No medido:** re-resolución remota de digests con `docker manifest inspect postgres:17.6-alpine` → error de red/DNS contra el registro (`lookup production.cloudfront.docker.com ... i/o timeout`); el digest fijado se comprobó contra la imagen local (`RepoDigests`). Las bases se verifican por lectura estática de tag+digest en `backend/Dockerfile`.
- OSV no aplica según DESIGN-028: no se cambian versiones de dependencias ni de imágenes (sin cambios en `pom.xml`, `package.json` ni `Dockerfile`).

### Build, tamaño y reproducibilidad

- `time docker build --progress=quiet -t app-house-backend:hist028 backend` → `real 0m33.109s`; resultado `sha256:669505b859d47e490076e96f734654bd7804bd272f794b1940117f79faf7d37c`.
- `docker image inspect --format '{{.Id}} {{.Size}} {{.Config.User}}' app-house-backend:hist028` → `sha256:669505b859d47e490076e96f734654bd7804bd272f794b1940117f79faf7d37c 290141041 10001:10001` (tamaño `290 141 041` bytes; usuario no root `10001:10001`).
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist028` → solo variables base de Java (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`); ninguna credencial.
- `docker history app-house-backend:hist028` (sin `--no-trunc`) → capas base + `COPY` del jar (`69MB`) + `RUN apk upgrade` (`13.2MB`); sin `ARG`/`ENV` con secretos.
- Segundo build sin caché: `time docker build --progress=quiet --no-cache -t app-house-backend:hist028-repro backend` → `real 2m6.461s`; `sha256:6a8197af12c6ade7d8a0204ea8d41efbc5eb1498ea484779f56e581074bf2403`; `docker image inspect --format '{{.Id}} {{.Size}}' app-house-backend:hist028-repro` → mismo tamaño `290141041` bytes. `sha256sum` del jar: `ac15cf1d69a796196aee45f8d13b17ec11efac21a0ec5543750615d0dd84dd7e` (build 1) frente a `cbc12b935288debab3b147b2c7057fc6dd0e99d7ad054b2668fc2e602399f090` (build 2): reproducible en tamaño y contenido, no bit a bit por timestamps de empaquetado (deuda preexistente `DEP-009`, Baja; `ADR-004`).

### Arranque, salud, logs y recuperación

- `time docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt up -d --wait` → `real 0m16.825s`; ambos servicios `healthy`.
- `docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt ps` → `hist028devops-postgres-1` `postgres:17.6-alpine@sha256:ef257...` `Up (healthy)`; `hist028devops-backend-1` `app-house-backend:hist028` `Up (healthy)` `0.0.0.0:18028->8080/tcp`.
- `docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt logs --tail 40` → Flyway `Successfully applied 12 migrations to schema "public", now at version v12`; `Started Application in 8.591 seconds`; `Module catalog verified: all declared modules exist in database`; `Initial admin bootstrap completed`.
- `curl -sS -o /dev/null -w '%{http_code}' http://dind:18028/actuator/health` → `200`; `.../actuator/health/readiness` → `200`; `curl -sS http://dind:18028/api/v1/ping` → `{"status":"ok"}`.
- Recuperación: `time docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt restart backend` → `real 0m0.757s`; `time docker compose ... up -d --wait backend` → `real 0m0.634s`; `docker compose ... ps` → `Up (healthy)`; log de arranque tras reinicio `Started Application in 9.232 seconds` y healthcheck con salida `0` (`docker inspect --format '{{.State.Status}} {{.State.Health.Status}} {{range .State.Health.Log}}{{.Start}} {{.ExitCode}}{{end}}' hist028devops-backend-1`); `/actuator/health/readiness` → `200`. Vuelve a healthy tras el reinicio.
- Arranque fallido con configuración inválida (una sola llamada): `timeout 60 docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt run --rm --no-deps -e LOGGING_LEVEL_ROOT=ERROR -e SPRING_MAIN_BANNER_MODE=off -e APP_LOGS_RETENTION_MONTHS=0 backend` → código `1`; mensaje esperado `app.logs.retention-months must be greater than 0` (`LogRetentionService.java:28` / `AuditConfiguration.java:106`); contenedor `--rm` eliminado.

### Lectura estática de artefactos

- **Versiones fijadas / nunca `latest`:** `backend/Dockerfile:9,23` (tag+digest); `docker-compose.yml:5` (tag de app por variable con default `0.1.0`) y `docker-compose.yml:92` (tag+digest).
- **Usuario no root y endurecimiento:** `backend/Dockerfile:31-34` crea `app` uid/gid `10001`; `backend/Dockerfile:39,41` copia el jar con propietario `10001:10001` y `USER 10001:10001`; `docker inspect --format '{{.Config.User}} {{.HostConfig.ReadonlyRootfs}} {{.HostConfig.PidsLimit}} {{.HostConfig.Memory}}' hist028devops-backend-1` → `10001:10001 true 256 536870912`. Compose además: `read_only: true` (`docker-compose.yml:75`), `tmpfs` (`:76-77`), `cap_drop: ALL` (`:78-80`), `no-new-privileges:true` (`:80-81`), `mem_limit: 512m` y `pids_limit: 256` (`:73-74`), logging acotado (`:82-86`, `:108-112`).
- **Puertos y redes:** `docker-compose.yml:12-13` publica solo el backend en `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (por defecto loopback; en la prueba `0.0.0.0` para alcanzar `dind:18028`); PostgreSQL no publica puertos; red `hist028devops_default` creada y eliminada por compose. Volúmenes nombrados `postgres-data` y `attachments-data` (`:64-65`, `:97-98`, `:114-116`).
- **Salud y dependencias:** healthcheck backend `wget ... /actuator/health/readiness` (`docker-compose.yml:66-71`); healthcheck PostgreSQL `pg_isready` (`:99-104`); `depends_on` con `condition: service_healthy` (`:9-11`); `restart: unless-stopped` en backend y PostgreSQL (`:72`, `:105`).
- **Contexto de build:** `backend/.dockerignore:1-14` excluye `target/`, `.mvn/`, logs, `.idea/`, `.env` y `*.env`.
- **Variables sin secretos en repo:** `docker-compose.yml:18-28,95-96` usa `${VAR:?mensaje}`/`${VAR:-}` (solo nombres de variables, sin valores literales); `.env.example` deja vacías las variables sensibles (`:32`, `:36`, `:48-49`, `:60`, `:77`, `:84`).

### Secretos

- `python3 scripts/secret-scan.py --base origin/master` → `secretos confirmados (patron de token): 0`; `ficheros .env versionados ...: 0`; `a revisar`: 10 valores literales de test (tokens CSRF/XSRF de pruebas frontend), `lint en lineas anadidas: 0`.
- `python3 scripts/secret-scan.py` (repo completo) → `1` confirmado preexistente en `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84` (URI inválida de ejemplo `http://user:pass@example.com/cb`, falso positivo de prueba fuera del diff de HIST-028); `56` a revisar preexistentes. No hay secretos en los ficheros de despliegue ni en la imagen: `Config.Env` sin credenciales y `docker history` sin secretos.
- `grep` sobre `docker-compose.yml` y `backend/Dockerfile` solo encuentra nombres de variables y referencias del compose; `backend/Dockerfile` sin coincidencias de credenciales.

### Limpieza

- `docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt down` (sin `-v`) eliminó contenedores y red del proyecto de prueba; `docker compose ls` y `docker ps -a` confirman que solo sigue el proyecto ajeno `hist014devops` (`healthy`); no se ejecutó `prune` ni se tocaron volúmenes ajenos.

## Detalle de verificación (solo valores medidos)

Pendiente de las etapas de verificación (gates 1-11 y 13).

## Historial

- it.1 (2026-12-27): Operación completada sobre `d2058f6`; gate 12 ✅; sin hallazgos `DEP-` nuevos (`DEP-009` preexistente, Baja); artefactos de despliegue sin cambios.
