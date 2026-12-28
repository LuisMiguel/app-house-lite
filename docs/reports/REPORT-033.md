# REPORT-033

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-033 (Pantalla de ejecuciones de filtros, estados y reprocesos) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | _(pendiente de review)_ |
| **Verificado (ver Gates)** | _(pendiente de verify y review)_ |
| **Debes mirar tú** | _(pendiente de review)_ |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-033.md` · Loop: Feature (modo Completo) · DESIGN: `docs/design/DESIGN-033.md` · Rama: `feature/hist-033-filter-executions` · PR: #27 · Commit medido: `11dd5c2` · Iteraciones: dev 2, devops 1, verify 0, review 0

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | _(pendiente de verify)_ | | |
| 2 | Pruebas (ejecutadas / fallidas) | _(pendiente de verify)_ | | |
| 3 | Cobertura nuevo-modificado (global: informativa) | _(pendiente de verify)_ | | |
| 4 | Duplicación | _(pendiente de verify)_ | | |
| 5 | Criterios de aceptación | _(pendiente de verify)_ | | |
| 6 | Secretos | _(ver detalle en Operación; pendiente de cierre en verify)_ | `grep` estático + `docker image inspect` + `docker history` | `11dd5c2` |
| 7 | Vulnerabilidades críticas | _(pendiente de verify; sin dependencias nuevas según DESIGN-033)_ | | |
| 8 | Seguridad de código | _(pendiente de verify)_ | | |
| 9 | Regresión (Bugfix) | n.a. | Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Feature | — |
| 11 | Documentación | _(pendiente de verify)_ | | |
| 12 | Operación | ✅ | `docker build`, `docker compose`, `curl /actuator/health` y comprobaciones estáticas en `dind` (detalle en Operación) | `11dd5c2` |
| 13 | Trazabilidad | _(pendiente de review)_ | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna.

## Trazabilidad y PR

Origen `HIST-033` → `DESIGN-033` → código/tests en `11dd5c2` → `REPORT-033` → PR #27. PR: #27, revisor técnico pendiente de review.

## Operación (solo si aplica)

Feature ⇒ `devops` aplica siempre. El cambio es solo frontend (pantalla de ejecuciones, ruta guarded, i18n y pruebas); no se modifican `Dockerfile`, `docker-compose.yml`, dependencias ni configuración. Mediciones realizadas el 2026-12-28 en el daemon `dind` (`DOCKER_HOST=tcp://dind:2375`) con Docker cliente 29.10.2 / servidor 27.5.1 y Docker Compose v5.8.1. Proyecto Compose aislado `hist033devops`, puerto de prueba `18033`, variables de prueba solo en `/tmp/HIST-033/compose-vars.txt` (fuera del repo).

### Versiones fijadas

- Backend: `docker-compose.yml:5` usa `image: app-house-backend:${APP_IMAGE_TAG:-0.1.0}` (etiqueta explícita, nunca `latest`); construido y probado como `app-house-backend:hist033` (`sha256:241e1aced0fb2c25c233dd3f15294deabd4d9625b075fea5fbed07a26c6df4e5`). Base de build y runtime fijadas por digest en `backend/Dockerfile:9` y `backend/Dockerfile:23`.
- PostgreSQL: `docker-compose.yml:92` fija `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`; `docker manifest inspect postgres:17.6-alpine@sha256:ef257d85…` devolvió exit 0 (índice multiarquitectura resuelto; manifiesto amd64 `sha256:747d5ed1…`). Imagen local `postgres:17.6-alpine` ID `d741b376874687de90374fd34f55c6b2760e8f7bd7e4ae5cd47f50757fc08cf8`, tamaño 278 212 934 B.
- OSV: consulta de control única a `POST https://api.osv.dev/v1/querybatch` con `org.apache.logging.log4j:log4j-core` 2.14.1 (Maven) devolvió 8 avisos (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`, `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, `GHSA-jfh8-c2jp-5v3q`, `GHSA-p6xc-xr62-6r2g`, `GHSA-vc5p-v9hr-52mj`), por lo que la consulta es fiable. Según `DESIGN-033` no hay dependencias nuevas ni cambios de Docker, por lo que OSV de dependencias no aplica en esta historia; la imagen de runtime es la misma (`241e1aced0fb…`, idéntica a `app-house-backend:hist032-nocache`).

### Build backend reproducible

- `time docker build --progress=quiet -t app-house-backend:hist033 backend` → `real 0m16.348s`, imagen `sha256:241e1aced0fb2c25c233dd3f15294deabd4d9625b075fea5fbed07a26c6df4e5`, tamaño `290150285` B, usuario `10001:10001`.
- `time docker build --progress=quiet --no-cache -t app-house-backend:hist033-repro backend` → `real 2m1.565s`, exit 0, imagen `sha256:0627ef6a8e17efaa5313551876d2e20f45b6e4c601c05e3afd993710b6131220`, tamaño idéntico `290150285` B y usuario `10001:10001`. El `sha256` del `/app/app.jar` difiere entre builds (`d951ee65…` frente a `a73b8073…`): el rebuild sin caché es reproducible en tamaño y comportamiento, pero no byte a byte (metadatos de empaquetado del JAR; backend sin cambios en esta historia).
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist033` → solo variables base de la imagen (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`); sin secretos.

### Build frontend (producción)

- `time npm run build:prod` en `frontend/` → exit 0, `real 0m18.056s` (compilación Angular 15.394 s), salida en `frontend/dist/app-house-lite-frontend`. Chunk lazy de la nueva pantalla `filter-executions-page-component` = 38.69 kB raw / 7.63 kB estimados. Bundle inicial 562.76 kB raw (146.02 kB estimados); aviso no bloqueante de presupuesto Angular: supera 500 kB en 62.76 kB. Sin error de compilación.

### Arranque, salud y tamaños

- `time docker compose -p hist033devops --env-file /tmp/HIST-033/compose-vars.txt up -d --wait --no-build` → `real 0m16.885s`; `postgres` y `backend` en `healthy`.
- `docker compose -p hist033devops --env-file /tmp/HIST-033/compose-vars.txt ps` → `hist033devops-backend-1` (`app-house-backend:hist033`, `Up ... (healthy)`, `0.0.0.0:18033->8080/tcp`) y `hist033devops-postgres-1` (`postgres:17.6-alpine@sha256:ef257d85…`, `Up ... (healthy)`, `5432/tcp` sin puerto publicado).
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18033/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`, `HTTP 200`. `curl … http://dind:18033/actuator/health/readiness` → `{"status":"UP"}`, `HTTP 200`.
- Tamaños: imagen backend `290150285` B; contenedor backend `sizeRw=0`, `sizeRootFs=290150285`; contenedor postgres `sizeRw=63`, `sizeRootFs=278212997`.
- Recuperación: `docker compose … restart backend` → `real 0m2.280s`; el contenedor reinició (`started=2026-12-28T17:25:05.221849537Z`), el health check pasó de fallo (`Connection refused`) a `healthy` con primer éxito a las `17:25:20.835Z` (~15.6 s); `curl /actuator/health` volvió a responder `HTTP 200` y `status=UP`, `restarts=0`.
- Arranque fallido con configuración inválida (una sola llamada): `timeout 60 docker compose -p hist033devops --env-file /tmp/HIST-033/compose-vars.txt run --rm --no-deps -e LOGGING_LEVEL_ROOT=ERROR -e SPRING_MAIN_BANNER_MODE=off -e APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS=0 backend` → exit 1 con el mensaje esperado `app.mail-filters.execution.max-attempts (APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS) must be at least 1`.
- Limpieza: `docker compose -p hist033devops --env-file /tmp/HIST-033/compose-vars.txt down` eliminó contenedores y red del proyecto de prueba; volúmenes no borrados (`down` sin `-v`) y sin `prune`.

### Comprobaciones estáticas y secretos

- Fix de versiones: `docker-compose.yml:5` (tag backend explícito), `docker-compose.yml:92` (postgres con digest), `backend/Dockerfile:9` y `backend/Dockerfile:23` (imágenes base con digest).
- Endurecimiento: `backend/Dockerfile:41` (`USER 10001:10001`, no root); `docker-compose.yml:75` (`read_only: true`), `:76-77` (`tmpfs`), `:78-79` (`cap_drop: ALL`), `:80-81` (`no-new-privileges`).
- Red y puertos: `docker-compose.yml:13` publica backend en `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080`; `docker-compose.yml:88-96` no publica puertos de postgres; red interna del proyecto; volúmenes nombrados `:64-65` y `:97-98`, declarados en `:114-116`.
- Salud y reinicio: `docker-compose.yml:9-11` (`depends_on` con `condition: service_healthy`), `:66-71` (healthcheck backend `/actuator/health/readiness`), `:99-104` (healthcheck postgres `pg_isready`), `:72` y `:105` (`restart: unless-stopped`), `:82-86` y `:108-112` (logging acotado).
- Secretos en repo/config estática: `grep` sobre `backend/src`, `frontend/src`, `frontend/public`, `docker-compose.yml` y `backend/Dockerfile` → sin secretos reales; en `backend/src/test` solo aparecen constantes de prueba (p. ej. `backend/src/test/java/com/apphouse/mailbox/application/service/MailAttachmentSchedulerIntegrationTest.java:111-112`, `backend/src/test/java/com/apphouse/mailbox/api/MailAttachmentDownloadApiIntegrationTest.java:110-111`, `backend/src/test/java/com/apphouse/mailbox/api/MailSyncApiIntegrationTest.java:81-82`, `backend/src/test/java/com/apphouse/mailfilters/api/MailFilterExecutionApiIntegrationTest.java:108-109` y `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:103`, valores ficticios de fixtures); búsqueda de claves privadas/tokens Google/GitHub/Slack en el árbol → 0 coincidencias. `docker-compose.yml:18-28` y `:94-96` solo interpolan variables por entorno; `.env.example` deja vacías las credenciales (`:32-49`); `.gitignore:3-4` ignora `.env`; `backend/.dockerignore:12-14` excluye `.env` y `*.env` del contexto de build.
- Secretos en imagen: `docker image inspect --format '{{json .Config.Env}}'` sin secretos (ver arriba); `docker history app-house-backend:hist033` sin `ARG`/`ENV` ni capas con credenciales; capa de aplicación solo `COPY` del JAR.

### Pendiente / no medido

- `verify` debe cerrar los gates 1-5, 7, 8 y 11 (y el cierre de 6 con Sonar); `review` la ficha G2 y trazabilidad.
- El aviso de presupuesto de bundle inicial de Angular (562.76 kB > 500 kB) es informativo y no bloquea el build.

## Detalle de verificación (solo valores medidos)

_(pendiente de verify)_

## Historial

- it.1 (2026-12-28): devops OK; build reproducible en tamaño (290 150 285 B), frontend prod OK con aviso de presupuesto, compose healthy, health 200, recuperación verificada y 0 secretos; REPORT creado con sección Operación.
