# REPORT-016

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si <ID> (<título>) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Aprobado / Aprobado con observaciones / Rechazado → vuelve a: … · Motivo en una línea |
| **Verificado (ver Gates)** | N de N gates cumplidos · hallazgos abiertos: C/A/M/B = 0/0/n/n |
| **Debes mirar tú** | <máx. 5: excepciones a aprobar, riesgos que aceptas, revisor técnico de la PR, lo no medible> |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen · Loop · DESIGN · PR / rama · Commit verificado · Iteraciones (dev n, verify n, devops n)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅/❌/n.a. | comando | sha |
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
| 12 | Operación | ✅ | Ver sección **Operación**: build y rebuild sin caché OK, `docker compose config` OK, `up -d --wait` healthy, `V4` aplicada y `ddl-auto=validate`, recuperación tras reinicio, variables de retención con defecto, 0 secretos, usuario no root | ac8cc57 + edición de `docker-compose.yml` de esta etapa |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

_Sin hallazgos abiertos de Operación._

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna / lista (si alguna cambia una decisión aprobada → reabre G1).

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: número, autor, revisor técnico, ¿distinto del autor?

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

Cobertura, duplicación, dependencias (vulnerables / desactualizadas), comandos ejecutados.

## Historial

- it.1 (fecha): resultado y motivo en una línea.
