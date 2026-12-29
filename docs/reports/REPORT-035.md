# REPORT-035

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-035 (<título>) puede cerrarse y mergearse |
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
| 12 | Operación | ✅ Cumplido (medido en devops) | Ver sección Operación: build `--no-cache` OK con `node:22.24.0-alpine` y `npm ci` sobre el lockfile actualizado, `USER 101:101`, `/healthz` 200 y recuperación tras reinicio, 0 secretos, sin cambios en Dockerfile/compose/.env/CI | `554fa02` |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna / lista (si alguna cambia una decisión aprobada → reabre G1).

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: número, autor, revisor técnico, ¿distinto del autor?

## Operación (solo si aplica)

Aplica por ser Feature, si bien el alcance excluye cambios de despliegue. Entorno: daemon `dind` (`DOCKER_HOST=tcp://dind:2375`, Docker Server 27.5.1), imagen aislada `app-house-frontend:hist035`, sin secretos reales. Fecha: 2026-12-29. Commit medido: `554fa02` (HEAD de la rama; los commits de `dev` no se reescriben y el commit de este REPORT no cambia código, lockfile ni despliegue).

### Alcance de despliegue y cambios estáticos

- `git diff --stat origin/master -- frontend/Dockerfile frontend/.dockerignore docker-compose.yml .env.example` → sin salida (0 ficheros cambiados). `git diff --name-only origin/master -- .github .gitlab-ci.yml Jenkinsfile .circleci` → sin salida (CI sin cambios). No se publican puertos nuevos ni se añaden/cambian variables de entorno.
- `frontend/Dockerfile` sin cambios: `node:22.24.0-alpine@sha256:b68355f5…` (`:7`), `npm ci` (`:13`), `npm run build:prod` (`:16`), runtime `nginx/nginx-unprivileged:1.30.9-alpine@sha256:eacb615e…` (`:18`), `USER 101:101` (`:33`), `EXPOSE 8080` (`:35`).
- `frontend/.dockerignore:1-3` excluye `.env`, `*.env`, `.env.*`; `docker-compose.yml:92-126` sin cambios (único puerto publicado por `nginx` en `:100-101`, healthcheck `wget /healthz` en `:102-107`, `restart: unless-stopped` en `:108`).
- `frontend/.nvmrc` = `22.24.0`; `frontend/package.json:6-10` declara `packageManager: npm@10.9.9` y `engines` `node: 22.24.0`, `npm: 10.9.9`, coherente con el `Dockerfile`.

### Versiones fijadas (digests)

- `docker manifest inspect node:22.24.0-alpine` → índice OCI con manifiesto linux/amd64 `sha256:b68355f52e69a1401b0dfa53f8655f4fe906cf92729e6a5a4b25966de109c975` (coincide con `frontend/Dockerfile:7`).
- `docker manifest inspect nginx/nginx-unprivileged:1.30.9-alpine` → índice OCI con manifiesto linux/amd64 `sha256:eacb615ec4fa54e6b5d0781606f43b015fcee40016a309be63f22b41464d0ec8` (coincide con `frontend/Dockerfile:18`).
- Ninguna imagen usa la etiqueta `latest`.

### Build limpio y tamaño

- `time docker build --no-cache --progress=quiet -t app-house-frontend:hist035 frontend` → éxito; **48.013s** (real); imagen `sha256:a98feee41fa16796e2a8862a40e92c9bd759ad69ccb8fecdaac8945bd2612be8`. `npm ci` y `npm run build:prod` completan con `frontend/package.json`/`frontend/package-lock.json` actuales (Node 22.24.0, npm 10.9.9).
- Tamaño (`docker image inspect --format '{{.Size}}' app-house-frontend:hist035`): **63103037 B** (~60,2 MiB), informativo (HIST-034 midió 63102967 B con el mismo `Dockerfile`).
- Build `--no-cache` ejecutado una sola vez; no se repite la doble medida de reproducibilidad bit a bit de HIST-034 (DEP-014 Baja ya registrada por la capa `apk upgrade`, `frontend/Dockerfile:22-24`, fuera del alcance de HIST-035). No se abre hallazgo `DEP-` nuevo.

### Usuario, SPA y salud del contenedor

- `docker image inspect --format '{{.Config.User}}' app-house-frontend:hist035` → `101:101`; `docker run --rm --entrypoint id app-house-frontend:hist035` → `uid=101(nginx) gid=101(nginx) groups=101(nginx)`.
- `docker image inspect --format '{{json .Config.ExposedPorts}}' app-house-frontend:hist035` → `{"8080/tcp":{}}`.
- SPA en imagen (`docker run --rm --entrypoint ls app-house-frontend:hist035 -la /usr/share/nginx/html`): `index.html` (24706 B), `main-CA7BV6GO.js`, chunks, `styles-QZASSW55.css`, `i18n/`, `favicon.ico`; sin `.env`, `.nvmrc` ni `.ts` (`find / -name .env -o -name '*.env' -o -name .nvmrc -o -name '*.ts'` solo devuelve permisos denegados de `/root` y `/proc/tty/driver`).
- Contenedor aislado `docker run -d --name hist035-frontend --add-host backend:127.0.0.1 -p 18035:8080 app-house-frontend:hist035` (sin backend ni compose; `backend` resuelto a 127.0.0.1 para que Nginx arranque): `GET http://dind:18035/healthz` → **200**; `GET http://dind:18035/` → HTML de la SPA (`App House Lite`); healthcheck de compose `docker exec hist035-frontend wget -q -O /dev/null http://127.0.0.1:8080/healthz` → exit 0. Recuperación: `docker restart hist035-frontend` + `GET /healthz` → **200**. Contenedor eliminado con `docker rm -f hist035-frontend`.

### Secretos y configuración

- `python3 scripts/secret-scan.py --base origin/master --include-docs`: **0 secretos confirmados**, 0 ficheros `.env` versionados, 0 lint; 2 "a revisar" son falsos positivos de documentación (`docs/design/DESIGN-035.md:65` y `frontend/README.md:1062`, referencia `-Dsonar.token="$SONAR_TOKEN"` sin valor real).
- `docker image inspect --format '{{json .Config.Env}}' app-house-frontend:hist035` → solo `PATH`, `NGINX_VERSION`, `PKG_RELEASE`, `DYNPKG_RELEASE`, `NJS_VERSION`, `NJS_RELEASE`; sin secretos.
- Revisión estática: `frontend/.dockerignore:1-3` excluye `.env`/`.env.*`; `docker-compose.yml` sin secretos nuevos ni cambios. `python3 scripts/secret-scan.py` completo (informativo, fuera del diff): 1 confirmado preexistente en test de backend ajeno a esta rama (`backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84`), no modificado en HIST-035.

**Conclusión gate 12:** ✅ Cumplido. Versiones fijadas por etiqueta exacta y digest, build `--no-cache` correcto con el lockfile actualizado, imagen final no root `101:101`, SPA y `/healthz` 200 con recuperación tras reinicio, ausencia de secretos y sin cambios en `frontend/Dockerfile`, `docker-compose.yml`, `.env.example`, `.dockerignore`, CI, puertos ni variables de entorno.

## Detalle de verificación (solo valores medidos)

Cobertura, duplicación, dependencias (vulnerables / desactualizadas), comandos ejecutados.

## Historial

- it.1 (fecha): resultado y motivo en una línea.
