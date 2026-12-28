# REPORT-034

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-034 (despliegue conjunto de frontend, backend y PostgreSQL) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Pendiente de verify y review |
| **Verificado (ver Gates)** | Pendiente de verify y review · hallazgos abiertos: B = 1 (DEP-014) |
| **Debes mirar tú** | Pendiente de verify y review |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(pendiente: la registra el agente tras tu respuesta)_ |

## Metadatos

Origen: HIST-034 · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-034.md` · PR / rama: sin PR; rama `feature/HIST-034-deployment` · Commit verificado: `9656433` · Iteraciones: devops 2 (segunda invocación de cierre); verify y review pendientes.

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | Pendiente (verify) | — | — |
| 2 | Pruebas (ejecutadas / fallidas) | Pendiente (verify) | — | — |
| 3 | Cobertura nuevo-modificado (global: informativa) | Pendiente (verify) | — | — |
| 4 | Duplicación | Pendiente (verify) | — | — |
| 5 | Criterios de aceptación | Pendiente (verify) | — | — |
| 6 | Secretos | Pendiente (verify); evidencia devops: 0 secretos | `python3 scripts/secret-scan.py --base origin/master`; ver Operación | `9656433` |
| 7 | Vulnerabilidades críticas | Pendiente (verify); evidencia devops: OSV sin hallazgos en imágenes finales | `osv-scanner`; ver Operación | `9656433` |
| 8 | Seguridad de código | Pendiente (review) | — | — |
| 9 | Regresión (Bugfix) | n.a. | Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Feature | — |
| 11 | Documentación | Pendiente (verify/review) | — | — |
| 12 | Operación | ✅ Cumplido (medido en devops) | Ver sección Operación | `9656433` |
| 13 | Trazabilidad | Pendiente (verify/review) | — | — |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-014 | Baja | Imagen frontend no reproducible bit a bit: dos builds `--no-cache` dan tamaño idéntico pero distinto ID/capas por la capa `apk upgrade`. Coherente con ADR-004/RSK-017. | Deuda técnica: fijar estado de paquetes o `SOURCE_DATE_EPOCH`; no bloquea. |

## Riesgos abiertos y excepciones

Pendiente de verify y review; devops no propone excepciones. Se aplican los riesgos del DESIGN-034 (RSK-226 a RSK-230) y ADR-004/RSK-017.

## Desviaciones respecto al DESIGN

Ninguna. La capa `USER root` + `RUN apk upgrade --no-cache && rm -rf /var/cache/apk/*` en `frontend/Dockerfile:22-23` responde a ADR-004/RSK-229 para corregir las vulnerabilidades de la base.

## Trazabilidad y PR

HIST-034 → DESIGN-034 → código/tests → REPORT-034. PR: pendiente (sin número, autor, revisor ni revisión).

## Operación (solo si aplica)

Aplica: Feature con nuevos `docker-compose.yml`, `frontend/Dockerfile`, Nginx, `.dockerignore`, `scripts/smoke-compose.py` y variables de entorno. Entorno de medida: `dind` con `DOCKER_HOST=tcp://dind:2375`, proyecto aislado `hist034ops`, variables de prueba en `/tmp/HIST-034/compose-vars.txt` sin secretos reales. Fecha: 2026-12-28. Commit medido: `9656433`.

### Versiones fijadas y digests

- `node:22.24.0-alpine@sha256:b68355f52e69a1401b0dfa53f8655f4fe906cf92729e6a5a4b25966de109c975` (`frontend/Dockerfile:7`).
- `nginx/nginx-unprivileged:1.30.9-alpine@sha256:eacb615ec4fa54e6b5d0781606f43b015fcee40016a309be63f22b41464d0ec8` (`frontend/Dockerfile:18`).
- `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` (`docker-compose.yml:131`).
- Ninguna imagen usa `latest`; tags de aplicación por defecto `0.1.0` (`docker-compose.yml:5,92`).

### Build, reproducibilidad y tamaños

- Build limpio final `--no-cache`: **2m45.389s**. Segundo build `--no-cache`: **3m1.593s**.
- Tamaños (`docker image inspect --format '{{.Size}}'`), idénticos en ambos builds:
  - backend `app-house-backend:hist034`: **290150318 B** (~276,7 MiB), IDs `sha256:33db0faf…` y `sha256:eb094123…`.
  - frontend `app-house-frontend:hist034`: **63102967 B** (~60,2 MiB), IDs `sha256:d665d50a…` y `sha256:4a6c09ce…`.
- No reproducible bit a bit (IDs/capas distintas con tamaño idéntico), coherente con ADR-004/RSK-017; el frontend incluye capa `apk upgrade` (`frontend/Dockerfile:22-23`). Registrado como DEP-014.

### Arranque, salud y prueba de humo

- `docker compose --env-file /tmp/HIST-034/compose-vars.txt -p hist034ops up -d --wait`: primer arranque **22.369s**; recreación con imágenes finales **23.842s**.
- Orden observado: postgres `Healthy` → backend `Healthy` → nginx `Healthy`. `docker compose ps` final: los tres servicios `healthy`.
- `GET /healthz` por Nginx: **200**.
- `python3 scripts/smoke-compose.py --base-url http://dind:18082`: todas las comprobaciones pasaron (assets, CSP/cabeceras, HSTS ausente en HTTP, caché, `/api/v1/ping`, redirección OAuth, exigencia CSRF).
- HSTS condicional: `curl -H 'X-Forwarded-Proto: https'` → `Strict-Transport-Security: max-age=31536000; includeSubDomains`.

### Arranque fallido, recuperación y usuario no root

- Arranque con `APP_MAILBOX_TOKEN_ENCRYPTION_KEY=` vacío (`docker compose … run --rm --no-deps …`): **exit 1** con `app.mailbox.token-encryption-key (APP_MAILBOX_TOKEN_ENCRYPTION_KEY) is required`, sin mostrar el valor.
- Recuperación: `docker compose … restart` + `up -d --wait`: **3.592s**, los tres servicios `healthy`; prueba de humo posterior OK.
- No root: backend `uid=10001(app) gid=10001`; nginx `uid=101(nginx) gid=101`. `docker image inspect --format '{{.Config.User}}'`: `10001:10001` (backend) y `101:101` (frontend).

### Vulnerabilidades (OSV)

- Herramienta: `ghcr.io/google/osv-scanner:v2.2.4 scan image --archive …` sobre las imágenes exportadas.
- Primera medición del frontend: 1 Crítica, 2 Altas, 3 Medias, 1 Baja (busybox 1.37.0-r31 y zlib 1.3.2-r1 de la base).
- Corregido en la rama con `USER root` + `RUN apk upgrade --no-cache && rm -rf /var/cache/apk/*` (`frontend/Dockerfile:22-23`, ADR-004).
- Resultado final: `No issues found` en `app-house-backend:hist034` y `app-house-frontend:hist034` (**exit 0**).

### Secretos y comprobaciones estáticas

- `python3 scripts/secret-scan.py --base origin/master`: **0 secretos confirmados, 0 `.env`, 0 a revisar, 0 lint**.
- `docker image inspect --format '{{json .Config.Env}}'`: en ambas imágenes solo variables base; sin secretos.
- `frontend/.dockerignore` excluye `.env`/`*.env`; `.dockerignore` del backend revisado.
- Escaneo global: falso positivo preexistente DEP-010 (`MailboxSettingsTest.java:84`, fixture de test), fuera del diff.
- Estático: solo `nginx` publica puerto (`docker-compose.yml:100`), `backend` usa `expose` (`docker-compose.yml:13`); `depends_on` con `condition: service_healthy` (`docker-compose.yml:9-11,96-98`); `restart: unless-stopped` en los tres servicios (`docker-compose.yml:73,108,144`); `read_only: true`, `cap_drop`, `no-new-privileges` y límites (`docker-compose.yml:74-82,109-118,146`); red `app-net` (`docker-compose.yml:88,124,152,159`); cero secretos en Compose/Dockerfile/Nginx/script.

### Limpieza

- `docker compose --env-file /tmp/HIST-034/compose-vars.txt -p hist034ops down` (sin `-v`).
- Contenedores temporales `hist034-osv-copy` y `hist034-osv-helper` eliminados.
- Proyecto obsoleto de la invocación anterior `hist034devops` bajado con `docker compose --env-file /tmp/HIST-034/compose-vars.txt -p hist034devops down` (sin `-v`).

### Estado del gate 12

✅ **Cumplido**: sin secretos, servicios en `healthy` con health checks y recuperación verificada, build reproducible en tamaño (variación de ID registrada en DEP-014, coherente con ADR-004/RSK-017) y OSV sin Críticas/Altas.

## Detalle de verificación (solo valores medidos)

No aplica en esta sección (la rellena verify).

## Historial

- it.1 (2026-12-28): devops completa medidas en `dind`, gate 12 cumplido, creación de REPORT-034; queda DEP-014 (Baja) y pendiente verify/review/G2.
