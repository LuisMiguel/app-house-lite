# REPORT-031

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
| 9 | Regresión (Bugfix) | n.a. | Feature (HIST-031) | — |
| 10 | Tests intactos (Refactor) | n.a. | Feature (HIST-031) | — |
| 11 | Documentación | | | |
| 12 | Operación | ✅ | Ver sección **Operación**: artefactos de despliegue sin cambios; versiones fijadas por tag+digest (sin `latest`); imagen backend 290 141 041 bytes; `compose config` válido y arranque healthy en 11,527 s; `/actuator/health` y readiness 200; recuperación tras reinicio; fallback SPA de `/mantenimiento/correo/mensajes` → 200 en contenedor temporal; build frontend reproducible bit a bit (`hash_agregado` idéntico en dos builds); 0 secretos nuevos, 0 en imagen; deuda preexistente DEP-009 (bit-reproducibilidad del backend) | df5e1a0 |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-009 | Baja | Empaquetado Maven/Spring Boot no bit-reproducible (preexistente y ajeno a HIST-031): dos builds dan el mismo tamaño de imagen (`290141041` bytes) pero distinto ID y distinta capa de jar; la capa `apk upgrade` depende del repositorio Alpine. Sin hallazgos `DEP-` nuevos en esta etapa. | Deuda técnica preexistente (ADR-004/RSK-017), fuera del diff de HIST-031; no bloquea |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna / lista (si alguna cambia una decisión aprobada → reabre G1).

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: número, autor, revisor técnico, ¿distinto del autor?

## Operación (solo si aplica)

**Alcance y estática (commit `df5e1a0`).** `git diff --name-only 6bc562f..HEAD` devuelve 26 ficheros, todos en `frontend/` y `docs/`; sin cambios en `docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`, `.env.example`, `frontend/package.json`, `frontend/package-lock.json`, scripts ni CI (Feature: `devops` aplica, gate 12 se mide sobre los artefactos existentes).

- **Versiones fijadas (sin `latest`).** `backend/Dockerfile:9` `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`; `backend/Dockerfile:23` `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`; `docker-compose.yml:92` `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`; `docker-compose.yml:5` `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` (`.env.example:17` `APP_IMAGE_TAG=0.1.0`). `docker manifest inspect maven:3.9.16-eclipse-temurin-21`, `docker manifest inspect eclipse-temurin:21.0.13_9-jre-alpine` y `docker manifest inspect postgres:17.6-alpine` → exit 0 (índices OCI multi-arquitectura resueltos). Sin `latest` en los artefactos.
- **Build backend y tamaño.** `time docker build --progress=quiet -t app-house-backend:hist031 ./backend` → `real 0m16.331s`, `sha256:a61365520a0a93a4cab8004ad1837510d9b9398058400e60486519f26f899a1b`; `docker image inspect --format '{{.Id}} {{.Size}}' app-house-backend:hist031` → `290141041` bytes. Segundo build sin caché: `time docker build --no-cache --progress=quiet -t app-house-backend:hist031-nocache ./backend` → `real 2m6.345s`, `sha256:9e6a2a1aa5dd42c3f8ce0e2025960b652e0ea77456f57ac0c3b58c6b81a782f5`, tamaño `290141041` bytes (idéntico). Capas base 0-4 idénticas; difieren la capa `apk upgrade` (estado del repositorio Alpine) y la del jar (timestamps de empaquetado): deuda preexistente **DEP-009**/ADR-004 (reproducibilidad por digest registrado); no introducida por HIST-031.
- **Usuario y secretos en imagen.** `docker image inspect --format '{{.Config.User}}' app-house-backend:hist031` → `10001:10001` (`backend/Dockerfile:41`). `docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist031` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`: sin credenciales ni variables de aplicación horneadas. `backend/.dockerignore:12-14` excluye `.env` y `*.env` del contexto de build.
- **Frontend reproducible.** `npx ng cache clean` + `time npm run build:prod` (2 veces) → `real 0m22.069s` y `real 0m28.125s`, exit 0 en ambos. `python3 /tmp/HIST-031/hash-dist.py frontend/dist/app-house-lite-frontend` tras cada build → `ficheros=82 bytes=1335515 hash_agregado=f19d847c17ee1f82a8131f5c4100803a92e9df1cf9705c21a05d50fd9627e22e` idéntico: reproducible bit a bit. Bundle inicial `562.61 kB` (warning de presupuesto de 500 kB preexistente; límite de error 1 MB no superado); chunk lazy `mail-messages-page-component` `43.73 kB`. El bundle generado contiene la ruta `/mantenimiento/correo/mensajes` (`frontend/dist/app-house-lite-frontend/browser/chunk-TIZBDAWP.js`).
- **Compose y arranque.** `docker compose -p hist031 --env-file /tmp/HIST-031/compose-vars.txt config -q` → exit 0 (variables de prueba en `/tmp`, nunca versionadas). Primer `time docker compose … up -d --wait` → exit 1, `container hist031-backend-1 is unhealthy` en `0m38.378s`; `logs --tail 40 backend` → `InitialAdminException: APP_INITIAL_ADMIN_EMAIL is required to create the initial ADMIN user for module 'users'` (fallo claro por variable obligatoria ausente en los valores de prueba). Con `APP_INITIAL_ADMIN_EMAIL` de prueba: `time docker compose … up -d --wait` → exit 0, `real 0m11.527s`; `docker compose … ps` → `hist031-backend-1` `Up (healthy)` y `hist031-postgres-1` `Up (healthy)` (health checks: `docker-compose.yml:66-71` backend readiness y `:99-104` postgres; `depends_on` con `condition: service_healthy` en `:9-11`; `restart: unless-stopped` en `:72` y `:105`).
- **Salud.** `curl -sS http://dind:18091/actuator/health` → HTTP 200 `{"groups":["liveness","readiness"],"status":"UP"}`; `/actuator/health/readiness` → HTTP 200 `{"status":"UP"}`; `/api/v1/ping` → HTTP 200 `{"status":"ok"}`.
- **Recuperación.** `docker compose … restart backend` → `real 0m0.772s`; `docker inspect --format '{{.State.Status}} {{.State.Health.Status}}' hist031-backend-1` inmediato → `running starting`; tras `docker compose … up -d --wait` y de nuevo `curl …/actuator/health/readiness` → `healthy` y HTTP 200 `{"status":"UP"}`. Vuelve a estar healthy tras el reinicio.
- **Fallback SPA de la ruta nueva (contenedor).** Los artefactos versionados no incluyen contenedor de frontend (solo `backend` y `postgres`; Nginx/frontend corresponde a HIST-034, fuera de alcance). Comprobado con un contenedor temporal `nginx:1.27.5-alpine` en `dind` (puerto `18092`, `try_files $uri $uri/ /index.html;`, dist copiado con `docker cp`): `curl -o /dev/null -w '%{http_code} %{size_download} %{content_type}' http://dind:18092/mantenimiento/correo/mensajes` → `200 24706 text/html`; con `?account=1` → `200 24706 text/html`. Contenedor e imagen temporales eliminados (`docker rm -f hist031-spa`, `docker rmi nginx:1.27.5-alpine`).
- **Secretos y configuración versionada.** `python3 scripts/secret-scan.py --base origin/master` → `0` secretos confirmados, `0` ficheros `.env` versionados, `7` valores literales solo en tests (`CSRF_TOKEN`/`XSRF-TOKEN` simulados) y `0` lint en líneas añadidas. `python3 scripts/secret-scan.py` completo → `1` coincidencia preexistente fuera del diff (`backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84`, `credenciales-en-url` en URL de test; conocido, ajeno a HIST-031) y `69` valores a revisar preexistentes. En `docker-compose.yml`/`.env.example` solo hay nombres de variables y referencias `${...}`; `.env.example` sin valores reales (p. ej. `:32`, `:36`, `:48-49`, `:84` vacías). Políticas: puerto `${APP_BIND_ADDR:-127.0.0.1}` (`docker-compose.yml:13`), `read_only: true` (`:75`), `cap_drop: ALL` (`:78-79`), `no-new-privileges:true` (`:80-81`), límites `mem_limit`/`pids_limit` (`:73-74`), rotación de logs (`:82-86`). Sin variables de entorno nuevas (compose y `.env.example` sin cambios en el diff).
- **Limpieza.** `docker compose -p hist031 --env-file /tmp/HIST-031/compose-vars.txt down` (sin `-v`) → contenedores `hist031-backend-1`/`hist031-postgres-1` y red `hist031_default` eliminados; sin `prune` ni borrado de volúmenes; pila ajena `hist014devops` intacta.

## Detalle de verificación (solo valores medidos)

Cobertura, duplicación, dependencias (vulnerables / desactualizadas), comandos ejecutados.

## Historial

- it.1 (fecha): resultado y motivo en una línea.
