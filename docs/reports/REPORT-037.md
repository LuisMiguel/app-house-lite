# REPORT-037

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-037 (cuentas de correo: email obligatorio/inmutable y descripción) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Pendiente de verify/review |
| **Verificado (ver Gates)** | Pendiente de verify/review |
| **Debes mirar tú** | Pendiente de verify/review |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen `docs/backlog/HIST-037.md` · Loop Feature · DESIGN `docs/design/DESIGN-037.md` · PR #31 / rama `feature/HIST-037-mail-account-email-description` · Commit verificado de operación `c53b209` · Iteraciones (dev 3, verify pendiente, devops 1)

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
| 12 | Operación | ✅ | `dind`: build backend + frontend OK; build reproducible bit a bit con builder `docker-container` y `rewrite-timestamp=true` (dos `--no-cache` → mismo `image ID` `sha256:2097027c…b004eb`, tamaño `290865507` B, `Created=2026-12-29T00:00:00Z`, `sha256` del jar `b0b2ca6d…c88ebd`); `docker compose up -d --wait` 22.525 s con `backend`/`nginx`/`postgres` healthy; `GET /actuator/health/readiness` 200 `{"status":"UP"}`; reinicio de `backend` y vuelta a healthy en 4.139 s con readiness 200; migración Flyway `V13` aplicada (`description character varying(500)` nullable, `email` sin cambios e índice `ux_mail_account_email` intacto); versiones/digests de bases sin cambios; 0 secretos; sin cambios en ficheros de despliegue (`git diff --quiet 21a8dc2 -- docker-compose.yml backend/Dockerfile frontend/Dockerfile` exit 0) | c53b209 |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Ninguno nuevo en operación (`DEP-`). | — |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| — | — | — | — | — |

## Desviaciones respecto al DESIGN

Ninguna.

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: #31, autor `lld16f`, revisor técnico pendiente.

## Operación (solo si aplica)

Gate 12 medido en `dind` sobre `c53b209` el 2026-12-30. El cambio no toca `docker-compose.yml`, `Dockerfile`, CI ni variables de entorno (verificado con `git diff --quiet 21a8dc2 -- docker-compose.yml backend/Dockerfile frontend/Dockerfile`, exit 0) y no añade dependencias ni secretos; por eso no se ejecutó OSV (DESIGN-037 §9/`Te señalo`).

### Comandos y cifras medidas

- **Build backend (cacheado)**: `time docker build --progress=quiet -t app-house-backend:hist037 --build-arg SOURCE_DATE_EPOCH=1798502400 backend` → `sha256:9efc9a4803e0feb2418d0ff315bbae819ff7c07ba296cd7b8e1fefb51d64b881`, `real 0m34.276s`.
- **Build frontend**: `time docker build --progress=quiet -t app-house-frontend:hist037 frontend` → `sha256:46dfe0309bdf9d0f280a325c28794e8fbd4445b014ff1eef9415de5db075a223`, `real 0m22.479s`.
- **Reproducibilidad backend** (`docs/operations/despliegue.md` §6.1, builder `docker-container`): `docker buildx create --name hist037-builder --driver docker-container`; dos veces `time docker buildx build --builder hist037-builder --no-cache --progress=quiet --build-arg SOURCE_DATE_EPOCH=1798502400 --output type=docker,rewrite-timestamp=true -t app-house-backend:hist037-buildx-{a,b} backend`:
  - ambas ejecuciones (`2m48.434s` y `2m15.789s`) devolvieron el mismo `image ID` `sha256:2097027ce049760e0764aacfb5a662234c941cbe6dd7c887cd9953b2dbf004eb`;
  - `docker image inspect --format '{{.Id}} size={{.Size}} created={{.Created}}' app-house-backend:hist037-buildx-a app-house-backend:hist037-buildx-b` → mismo `size=290865507` y `created=2026-12-29T00:00:00Z`;
  - `docker run --rm --entrypoint sha256sum app-house-backend:hist037-buildx-a /app/app.jar` → `b0b2ca6d8022441a917e24c937b0b68cb58ae5b960371abee678000b68c88ebd  /app/app.jar`.
  - Límite conocido ya documentado (ADR-029/RSK-237): con el driver `docker` por defecto dos `--no-cache` no normalizan timestamps de capa y un build cacheado antiguo difiere si cambia `apk upgrade` del repositorio Alpine; la reproducibilidad bit a bit exige el builder `docker-container` + `rewrite-timestamp=true`.
- **Tamaño de imagen backend**: `docker image inspect --format '{{.Size}}' app-house-backend:hist037` → `290139624` B (build de `docker build`; el reproducible de buildx mide `290865507` B). Frontend `hist037`: `63105707` B.
- **Arranque y salud**: `time docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt up -d --wait` → `real 0m22.525s`; `docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt ps` → `backend`, `nginx` y `postgres` en estado `healthy`; log del backend: `Started Application in 9.593 seconds (process running for 10.194)`.
- **Readiness**: `docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt exec -T backend wget -q -S -O - http://127.0.0.1:8080/actuator/health/readiness` → `HTTP/1.1 200` y `{"status":"UP"}`; `curl -s -o /dev/null -w '%{http_code}' http://dind:8082/` → `200`.
- **Recuperación**: `time docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt restart backend` → `real 0m0.869s`; `time docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt up -d --wait backend` → `real 0m4.139s`, `backend` healthy de nuevo; readiness repetido → `HTTP/1.1 200` y `{"status":"UP"}`.
- **Migración Flyway `V13`**: `docker compose ... exec -T postgres psql -U appuser -d appdb -c "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;"` → fila `13 | add mail account description | t` (las 12 anteriores también `t`).
  - `SELECT column_name, data_type, character_maximum_length, is_nullable FROM information_schema.columns WHERE table_name='mail_account' AND column_name IN ('email','description') ORDER BY column_name;` → `description | character varying | 500 | YES`; `email | character varying | 320 | YES` (sin cambios).
  - `SELECT indexname, indexdef FROM pg_indexes WHERE tablename='mail_account' ORDER BY indexname;` → `ux_mail_account_email: CREATE UNIQUE INDEX ux_mail_account_email ON public.mail_account USING btree (lower((email)::text)) WHERE (email IS NOT NULL)` (intacto).
- **Versiones y digests sin cambios** (coinciden con `backend/Dockerfile:9,28` y `docker-compose.yml:133`):
  - `docker buildx imagetools inspect maven:3.9.16-eclipse-temurin-21 --format '{{.Manifest.Digest}}'` → `sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`;
  - `docker buildx imagetools inspect eclipse-temurin:21.0.13_9-jre-alpine --format '{{.Manifest.Digest}}'` → `sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`;
  - `docker buildx imagetools inspect postgres:17.6-alpine --format '{{.Manifest.Digest}}'` → `sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`. Ninguna referencia usa `latest`.
- **Secretos**: `docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist037` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; `backend/.dockerignore:12-14` excluye `.env` y `*.env`; `grep` de patrones de clave/token/contraseña en `backend/src/main/resources` sin resultados y en `frontend/src` solo el fixture preexistente `csrf-token` de `frontend/src/app/features/users/user-detail-page.component.spec.ts:29` (no es un secreto). 0 secretos.
- **Estático**: `backend/Dockerfile:60` `USER 10001:10001`; `docker-compose.yml:69-74,104-109,140-145` health checks; `:75,110,146` `restart: unless-stopped`; `:78,113` `read_only: true`; `:81-84,117-120` `cap_drop: ALL` y `no-new-privileges`; solo `nginx` publica puerto (`:102-103`), `backend` y `postgres` solo en `app-net` (`:161-166`); `depends_on` con `condition: service_healthy` (`:11-13,98-100`).
- **Limpieza**: `docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt down` (sin `-v`) y `docker buildx rm hist037-builder`.
- **Nota de entorno**: el intento inicial contra el proyecto por defecto `app-house` reutilizó el volumen preexistente `app-house_postgres-data` con otras credenciales (error `password authentication failed for user "appuser"` en el arranque); no se tocó ni borró ese volumen (`down` sin `-v`) y la medición se hizo en el proyecto aislado `hist037devops` con volúmenes nuevos.

### Hallazgos `DEP-` de esta etapa

Ninguno.

### Pendiente para otras etapas

No hay secrets nuevos, dependencias nuevas ni cambios en ficheros de despliegue; no aplica OSV en operación.

## Detalle de verificación (solo valores medidos)

Pendiente de `verify`.

## Historial

- it.1 (2026-12-30): operación sobre `c53b209` en `dind`: build OK, reproducibilidad bit a bit con buildx `docker-container` (dos builds mismo `image ID`), compose healthy, readiness 200, recuperación OK, Flyway `V13` aplicada y `email`/índice intactos, versiones/digests sin cambios, 0 secretos. Gate 12 ✅; sin hallazgos `DEP-`.
