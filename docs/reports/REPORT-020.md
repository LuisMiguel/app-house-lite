# REPORT-020

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-020 (sincronización diaria de metadatos de correo) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | _(pendiente de verify y review)_ |
| **Verificado (ver Gates)** | _(pendiente de verify y review)_ · Operación (gate 12) ✅ |
| **Debes mirar tú** | _(pendiente de verify y review)_ |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-020.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-020.md` · PR: #12 / rama `feature/HIST-020-daily-mail-sync` · Commit verificado: pendiente · Iteraciones: dev 1, verify 0, devops 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | pendiente (verify) | | |
| 2 | Pruebas (ejecutadas / fallidas) | pendiente (verify) | | |
| 3 | Cobertura nuevo-modificado (global: informativa) | pendiente (verify) | | |
| 4 | Duplicación | pendiente (verify) | | |
| 5 | Criterios de aceptación | pendiente (verify) | | |
| 6 | Secretos | pendiente (verify) · 0 en imagen y configuración de despliegue (devops) | ver Operación | 232f986 + `docker-compose.yml` de esta etapa |
| 7 | Vulnerabilidades críticas | pendiente (verify) | | |
| 8 | Seguridad de código | pendiente (verify) | | |
| 9 | Regresión (Bugfix) | n.a. (Feature) | | |
| 10 | Tests intactos (Refactor) | n.a. (Feature) | | |
| 11 | Documentación | pendiente (verify) | | |
| 12 | Operación | ✅ | build y tamaño medidos en `dind`, `compose config` válido, arranque healthy con Flyway V9, fallo claro con fecha inválida, recuperación tras reinicio, no root y 0 secretos en imagen/config | 232f986 + `docker-compose.yml` de esta etapa |
| 13 | Trazabilidad | pendiente (review) | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

Sin hallazgos `DEP-` nuevos. Observación preexistente, no introducida por HIST-020: empaquetado no bit-reproducible (`DEP-009`, Baja, en seguimiento como deuda técnica; dos builds `--no-cache` dan el mismo tamaño pero distinto `sha256` del jar/ID por marcas de tiempo).

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

_(pendiente de verify y review)_

## Desviaciones respecto al DESIGN

_(pendiente de verify y review)_

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: #12, autor/revisor técnico pendientes de review.

## Operación (solo si aplica)

Sí aplica: Feature y cambio de configuración/variables de entorno.

### Versiones, usuario y endurecimiento

- Imágenes fijadas por etiqueta exacta + digest en `backend/Dockerfile:9` (`maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…`) y `backend/Dockerfile:23` (`eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…`); PostgreSQL en `docker-compose.yml:69` (`postgres:17.6-alpine@sha256:ef257d85…`). Sin cambios en esta historia y sin `latest` (`grep` sin coincidencias en `Dockerfile` y `docker-compose.yml`).
- Imagen runtime como usuario no root: `docker image inspect --format 'user={{.Config.User}} …' app-house-backend:0.1.0` → `user=10001:10001`.
- `docker-compose.yml`: `read_only: true`, `cap_drop: [ALL]`, `security_opt: no-new-privileges:true`, `mem_limit: 512m`, `pids_limit: 256`, `restart: unless-stopped`, healthcheck de readiness y `depends_on` con `condition: service_healthy`; servicio `postgres` con volumen `postgres-data`.

### Build, tamaño y reproducibilidad

- `time docker build --progress=quiet -t app-house-backend:0.1.0 ./backend` → `real 0m34.111s`, `sha256:cb683cdb6de51b0d24703ffe8e14407c6f7a6c644a14e71565646eee703a5b91`.
- `docker image inspect --format '{{.Size}} {{.Id}}' app-house-backend:0.1.0` → `289889651` bytes, `sha256:cb683cdb…`.
- `docker run --rm --entrypoint sha256sum app-house-backend:0.1.0 /app/app.jar` → `640c2dd1…  /app/app.jar`.
- Segundo build sin caché: `time docker build --no-cache --progress=quiet -t app-house-backend:hist020-repro ./backend` → `real 2m4.112s`, `sha256:a4a974d1…`; `docker image inspect --format '{{.Size}} {{.Id}}' app-house-backend:hist020-repro` → mismo tamaño `289889651` bytes; `sha256` del jar `c001e37e…` (distinto: empaquetado no bit-reproducible preexistente `DEP-009`, Baja).

### Configuración de Compose

- `docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops config --quiet` → salida vacía, código `0`.
- Valores por defecto resueltos para las cuatro variables nuevas (no se definieron en el env de prueba): `APP_MAILBOX_SYNC_CRON: "0 0 4 * * *"`, `APP_MAILBOX_SYNC_START_DATE: ""`, `APP_SCHEDULING_MAIL_SYNC_LOCK_AT_MOST_FOR: "30m"`, `APP_SCHEDULING_MAIL_SYNC_LOCK_AT_LEAST_FOR: "0s"`.
- El env de prueba `/tmp/HIST-020/compose-vars.txt` (no versionado) solo contiene valores ficticios para las variables obligatorias existentes (BD, Google OAuth, `APP_FRONTEND_URL`, redirect URI, clave AES de prueba y `APP_INITIAL_ADMIN_EMAIL`). `APP_INITIAL_ADMIN_EMAIL` es obligatoria en el arranque actual (el backend falla de forma clara si falta), por lo que se usó un email de prueba.

### Arranque, salud y migración Flyway

- `time docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops up -d --wait` → `real 0m21.595s`, ambos servicios `healthy`.
- `docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops ps` → `hist020devops-backend-1` `Up (healthy)` y `hist020devops-postgres-1` `Up (healthy)`.
- `curl -sS -o /tmp/HIST-020/readiness.json -w '%{http_code}' http://dind:18082/actuator/health/readiness` → `200`; cuerpo `{"status":"UP"}`.
- Migración aplicada: logs de arranque `Successfully validated 9 migrations`; `docker compose … exec -T postgres psql -U appuser -d appdb -tAc "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1"` → `9|t`.
- Tablas nuevas presentes: `docker compose … exec -T postgres psql -U appuser -d appdb -tAc "SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND table_name IN ('mail_message','mail_attachment','mail_sync_state','shedlock') ORDER BY table_name"` → `mail_attachment`, `mail_message`, `mail_sync_state`, `shedlock`.

### Fallo claro con fecha de inicio inválida

- Contenedor de prueba con `APP_MAILBOX_SYNC_START_DATE=no-es-una-fecha` (`/tmp/HIST-020/compose-vars-invalid.txt`, no versionado): `docker compose … run -d --no-deps --name hist020-invalid-start-date backend`; `docker wait hist020-invalid-start-date` → código de salida `1`.
- `docker logs --tail 40 hist020-invalid-start-date` → `IllegalStateException: app.mailbox.sync.start-date (APP_MAILBOX_SYNC_START_DATE) must be a date yyyy-MM-dd or an ISO-8601 instant`; el mensaje nombra la variable y no muestra su valor.

### Recuperación tras reinicio

- `time docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops restart backend` → `real 0m0.826s`.
- `docker inspect --format 'started={{.State.StartedAt}} … log={{json .State.Health.Log}}' hist020devops-backend-1`: arranque `22:44:18.185Z`, sondas fallidas `22:44:23Z` y `22:44:28Z` (conexión rechazada durante el arranque) y sonda correcta `22:44:33.530Z` → vuelve a `healthy` en ~15,3 s; `curl … /actuator/health/readiness` → `200`.

### Secretos en imagen y configuración versionada

- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:0.1.0` → solo variables de la imagen base Java (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`); ninguna credencial ni variable de aplicación.
- `docker history app-house-backend:0.1.0` (sin `--no-trunc`) → capas sin secretos; no se copia `.env` (`backend/.dockerignore:12-14` excluye `.env` y `*.env`).
- `.env.example` declara las cuatro variables nuevas con valores por defecto no sensibles y credenciales vacías; `application.yml:81-93` y `application-local.yml` sin secretos. `grep` de los valores ficticios usados en `/tmp` no aparece en el repositorio versionado.

### Limpieza

- `docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops down` (sin `-v`); contenedor `hist020-invalid-start-date` eliminado con `docker rm`. Sin `prune`; no se tocaron contenedores ni volúmenes de otras historias.

## Detalle de verificación (solo valores medidos)

_(pendiente de verify)_

## Historial

- it.1 (2026-12-25): devops OK; gate 12 cumplido en `dind` (build 34.111 s, tamaño 289 889 651 bytes, `--no-cache` 2m04.112 s con mismo tamaño, arranque healthy 21.595 s, Flyway V9 aplicada, fecha inválida falla con código 1 y mensaje claro, recuperación ~15,3 s, no root, 0 secretos); `docker-compose.yml` completado con las cuatro variables de HIST-020; sin hallazgos `DEP-` nuevos.
