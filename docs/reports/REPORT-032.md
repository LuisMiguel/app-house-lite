# REPORT-032

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-032 (Pantalla de filtros de correo y procesadores) puede cerrarse y mergearse |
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
| 12 | Operación (si aplica) | ✅ | `docker build` + `--no-cache`, `docker compose up -d --wait`/`ps` healthy, readiness 200, reinicio + healthy, `secret-scan.py --base origin/master` 0 secretos, digests fijados verificados (detalle en Operación) | 9f06af4 |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

Sin hallazgos `DEP-` nuevos en la etapa de Operación.

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna / lista (si alguna cambia una decisión aprobada → reabre G1).

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: número, autor, revisor técnico, ¿distinto del autor?

## Operación (solo si aplica)

Aplica: Feature (`HIST-032`) con dos endpoints nuevos de solo lectura en backend y cambios de frontend; el DESIGN no añade ni modifica ficheros de despliegue (`docker-compose.yml`, `backend/Dockerfile`, `.env.example` sin cambios en el diff).

**Entorno y fuente.** Daemon Docker aislado `dind` (`DOCKER_HOST=tcp://dind:2375`, Docker 27.5.1, Docker Compose v5.8.1), commit `9f06af4`. Build/arranque con `docker compose` proyecto `hist032devops` y variables de prueba en `/tmp/032/compose-vars.txt` (ninguna credencial real). Frontend sin Dockerfile ni servicio compose en el repositorio: build medido con Node 22.24.0 / npm 10.9.9.

**Versiones fijadas.**
- `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` (`backend/Dockerfile:9`) — digest contrastado con `docker buildx imagetools inspect`: coincide con el fijado.
- `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` (`backend/Dockerfile:23`) — digest contrastado: coincide con el fijado.
- `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` (`docker-compose.yml:92`) — digest contrastado: coincide con el fijado.
- Imagen de aplicación `app-house-backend:${APP_IMAGE_TAG}` (`docker-compose.yml:5`), sin `latest`; prueba con `APP_IMAGE_TAG=hist032`; `.env.example:17` fija `APP_IMAGE_TAG=0.1.0`.
- Runtime no root: `USER 10001:10001` (`backend/Dockerfile:41`); `docker image inspect --format '{{.Config.User}}' app-house-backend:hist032` → `10001:10001`.

**Build backend (`dind`).**
- Cacheado: `time docker build --progress=quiet -t app-house-backend:hist032 backend` → 37.960 s; `docker image inspect --format '{{.Size}}' app-house-backend:hist032` → 290150285 B.
- Sin caché (reproducibilidad): `time docker build --no-cache --progress=quiet -t app-house-backend:hist032-nocache backend` → 141.016 s; `docker image inspect --format '{{.Size}}' app-house-backend:hist032-nocache` → 290150285 B (idéntico al build con caché). Capas base idénticas entre ambos builds.
- Entorno de imagen (`docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist032`): solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; sin secretos. `docker history` (sin `--no-trunc`) sin secretos en capas.

**Arranque, salud y recuperación backend.**
- `time docker compose -p hist032devops --env-file /tmp/032/compose-vars.txt up -d --wait` → 21.755 s; `docker compose ... ps` → backend y postgres `healthy`.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18032/actuator/health/readiness` → `{"status":"UP"}`, HTTP 200.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18032/api/v1/ping` → `{"status":"ok"}`, HTTP 200.
- Endpoints nuevos sin sesión: `GET http://dind:18032/api/v1/mail-filters/accounts` → HTTP 401 `UNAUTHENTICATED`; `GET http://dind:18032/api/v1/mail-filters/settings` → HTTP 401 `UNAUTHENTICATED` (rutas registradas; 401 esperado sin autenticación, precedencia del motor de autorización).
- `docker compose ... logs --tail 40 backend` → `Started Application in 13.641 seconds (process running for 14.305)`, catálogo de módulos verificado, sin errores.
- Recuperación: `docker compose ... restart backend` y `docker compose ... up -d --wait` → backend `healthy`; readiness HTTP 200 `{"status":"UP"}`.
- Arranque fallido con configuración inválida: `timeout 60 docker compose -p hist032devops --env-file /tmp/032/compose-vars.txt run --rm --no-deps -e LOGGING_LEVEL_ROOT=ERROR -e SPRING_MAIN_BANNER_MODE=off -e APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES=0 backend` → exit 1 con `app.mail-filters.min-periodicity-minutes (APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES) must be at least 1` (mensaje esperado, sin mostrar el valor).

**Build frontend.** `time npm run build:prod` en `frontend/` → 21.951 s; salida `frontend/dist/app-house-lite-frontend` (1422398 B); chunk lazy `mail-filters-page-component` 71.14 kB. Emite warning de presupuesto del bundle inicial (562.45 kB > 500 kB). No existe Dockerfile ni servicio compose de frontend y el DESIGN no añade ficheros de despliegue; arranque HTTP en `dind` no aplica.

**Secretos y revisión estática.**
- `python3 scripts/secret-scan.py --base origin/master` → `secretos confirmados (patron de token): 0`, `ficheros .env versionados: 0`, 0 lint en líneas añadidas; 7 "a revisar" son valores CSRF de pruebas en `*.spec.ts`/`e2e`, no credenciales reales.
- `python3 scripts/secret-scan.py` (repo completo) → `ficheros .env versionados: 0`; 1 coincidencia preexistente en `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84` (URL inválida de ejemplo `http://user:pass@example.com/cb` en un test), ajena al diff de HIST-032.
- `backend/.dockerignore:13-14` excluye `.env` y `*.env`; `docker-compose.yml:18-28,45-46,95-96` solo referencia variables `${VAR...}` sin valores; `.env.example` sin valores reales ni secretos.
- Puertos/redes: `docker-compose.yml:13` publica backend en `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (loopback por defecto); postgres no publica puertos (`docker-compose.yml:88-112`); red por defecto de Compose.
- Políticas: `restart: unless-stopped` en backend (`docker-compose.yml:72`) y postgres (`docker-compose.yml:105`); healthcheck backend con `wget` a readiness (`docker-compose.yml:66-71`) y postgres con `pg_isready` (`docker-compose.yml:99-104`); `depends_on` con `condition: service_healthy` (`docker-compose.yml:9-11`).
- Endurecimiento: `read_only: true`, `tmpfs`, `cap_drop: [ALL]`, `no-new-privileges` (`docker-compose.yml:75-81`); `apk upgrade` y usuario `10001:10001` (`backend/Dockerfile:29-41`).
- Variables nuevas: ninguna; `APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES` y `APP_MAIL_FILTERS_REGEX_MAX_LENGTH` ya existían (`docker-compose.yml:45-46`, `.env.example:146-151`).
- OSV (informativo; el DESIGN indica que no hay cambios de dependencias ni imágenes): `python3 scripts/osv-check.py /tmp/032/deps.txt` con control `org.apache.logging.log4j:log4j-core:2.14.1` → 8 avisos; 179 coordenadas Maven → 0 vulnerabilidades.
- CI: no hay workflows versionados en `.github/` (solo scripts de `modernize`); no se añade nada fuera del alcance del DESIGN.

**Conclusión gate 12:** cumple (versiones fijadas por digest verificadas, runtime no root, servicios healthy, recuperación comprobada, build `--no-cache` con tamaño idéntico, 0 secretos en el diff y en la imagen).

## Detalle de verificación (solo valores medidos)

Cobertura, duplicación, dependencias (vulnerables / desactualizadas), comandos ejecutados.

## Historial

- it.1 (fecha): resultado y motivo en una línea.
