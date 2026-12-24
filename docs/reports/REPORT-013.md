# REPORT-013

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-013 (Módulo de gestión de grupos jerárquicos) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | _Pendiente de verify y review_ |
| **Verificado (ver Gates)** | _Pendiente de verify y review_ |
| **Debes mirar tú** | _Pendiente de verify y review_ |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-013.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-013.md` · PR: pendiente / rama `feature/HIST-013-group-management` · Commit verificado: `aa40cfc` · Iteraciones (dev 1, verify —, devops 1)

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
| 9 | Regresión (Bugfix) | n.a. | Feature | |
| 10 | Tests intactos (Refactor) | n.a. | Feature | |
| 11 | Documentación | | | |
| 12 | Operación | ✅ | Ver sección Operación: build y `--no-cache` OK, compose `up -d --wait` healthy, salud 200, recuperación tras reinicio, usuario no root y 0 secretos en `dind` | `aa40cfc` |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-009 | Baja | El empaquetado Maven/Spring Boot no es bit-reproducible: dos builds `--no-cache` del mismo commit producen el mismo tamaño (288 490 835 bytes) pero distinto sha256 de `/app/app.jar` y distinto ID de imagen por marcas de tiempo del archivo (`backend/pom.xml:116`, `backend/Dockerfile:20`). Preexistente y sin cambios en HIST-013. | Planificar en deuda técnica: fijar `project.build.outputTimestamp` o `SOURCE_DATE_EPOCH` en el empaquetado. No bloquea HIST-013. |

## Riesgos abiertos y excepciones

Ninguna excepción de operación. Riesgos aceptados en G1/DESIGN-013 (RSK-094 a RSK-099).

## Desviaciones respecto al DESIGN

Ninguna.

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: pendiente (ver review).

## Operación (solo si aplica)

Ámbito: Feature HIST-013. El diff de `dev` no modifica artefactos de despliegue ni dependencias: `git diff --name-only f5065a7..HEAD -- backend/pom.xml docker-compose.yml backend/Dockerfile backend/.dockerignore scripts .env.example` → 0 ficheros. Se verifica en el daemon aislado `dind` que los artefactos existentes construyen, arrancan y siguen sanos.

**Versiones y digests (fijados, nunca `latest`)**
- `docker manifest inspect maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` (`backend/Dockerfile:9`) → índice OCI válido.
- `docker manifest inspect eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` (`backend/Dockerfile:23`) → índice OCI válido.
- `docker manifest inspect postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` (`docker-compose.yml:52`) → índice OCI válido.
- App: `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5`), etiqueta exacta `0.1.0`.
- OSV: no aplica nueva consulta según DESIGN-013 (sin cambios de versiones de dependencias ni imágenes).

**Build y tamaño**
- `time docker build --progress=quiet -t app-house-backend:0.1.0 backend` → real 36.626 s; imagen `sha256:1d008cca496e6a6096cfd8af2d3c5995f2a51e0ac52f886adbd7f7da70552c4b`.
- Tamaño: `docker image inspect app-house-backend:0.1.0 --format '{{.Size}}'` → 288 490 835 bytes (imagen `0.1.0` previa al rebuild: 288 449 495 bytes; +41 340 bytes por el código nuevo).
- Reproducibilidad: `time docker build --no-cache --progress=quiet -t app-house-backend:hist013-repro backend` → real 2m19.374 s, OK; tamaño idéntico 288 490 835 bytes. ID de imagen y `sha256sum /app/app.jar` difieren por marcas de tiempo del empaquetado (`7fdbe46b...` vs `c8b05062...`): hallazgo DEP-009 (Baja, preexistente).

**Imagen y usuario**
- `docker image inspect app-house-backend:0.1.0 --format '{{.Id}} size={{.Size}} user={{.Config.User}}'` → `user=10001:10001`.
- `docker history app-house-backend:0.1.0` sin argumentos ni secretos en capas; `docker image inspect ... --format '{{json .Config.Env}}'` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`.
- `docker run --rm --entrypoint ls app-house-backend:0.1.0 -la /app` → solo `app.jar` (67 299 990 bytes).
- `backend/Dockerfile:37` `USER 10001:10001`; `backend/.dockerignore:13-14` excluye `.env` y `*.env`.

**Arranque, salud y recuperación**
- `docker compose -p hist013devops -f docker-compose.yml --env-file /tmp/HIST-013/compose-vars.txt up -d --wait` (variables de prueba para el proyecto `hist013devops`, puerto 18082) → real 17.494 s.
- `docker compose -p hist013devops -f docker-compose.yml --env-file /tmp/HIST-013/compose-vars.txt ps` → `backend Up (healthy) 0.0.0.0:18082->8080/tcp`; `postgres Up (healthy) 5432/tcp`.
- Logs (`docker compose logs --tail 40 backend`): `Started Application in 8.578 seconds (process running for 9.108)`; Flyway 3 migraciones validadas, esquema al día; `Initial admin bootstrap completed`.
- `curl http://dind:18082/actuator/health` → HTTP 200 `{"groups":["liveness","readiness"],"status":"UP"}`.
- `GET http://dind:18082/api/v1/ping` → HTTP 200 `{"status":"ok"}`.
- Recuperación: `docker compose ... restart backend` → real 1.044 s; `docker compose ... up -d --wait` → backend `Healthy` en 4.670 s reales; `curl /actuator/health` y `/api/v1/ping` → HTTP 200 de nuevo.
- `docker inspect hist013devops-backend-1` → `health=healthy user=10001:10001 restart=unless-stopped readOnly=true mem=536870912 pids=256`.

**Estático (fichero:línea)**
- Puertos: `docker-compose.yml:12-13` publica `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (por defecto solo loopback); `backend/Dockerfile:39` `EXPOSE 8080`. Red: `docker-compose.yml:1-75` no declara redes; Compose crea la red por defecto `hist013devops_default` (observada al crear y eliminada con `down`).
- Dependencias de salud: `docker-compose.yml:9-11` `depends_on.postgres.condition: service_healthy`.
- Health checks: `docker-compose.yml:26-31` (backend, readiness con `wget`) y `:59-64` (postgres, `pg_isready`).
- Reinicio: `docker-compose.yml:32` y `:65` `restart: unless-stopped`.
- Endurecimiento: `docker-compose.yml:33-34` `mem_limit: 512m`, `pids_limit: 256`; `:35` `read_only: true`; `:36-37` `tmpfs /tmp`; `:38-39` `cap_drop: ALL`; `:40-41` y `:66-67` `no-new-privileges:true`; `:42-46` y `:68-72` logging `json-file` con rotación 10m × 3.
- Volúmenes: `docker-compose.yml:57-58` y `:74-75` `postgres-data:/var/lib/postgresql/data`.
- Secretos: `git grep` de patrones de credenciales/claves en ficheros versionados → 0 coincidencias; `.env.example:32,36,48,49` con valores vacíos; `docker-compose.yml:18-22,55-56` exige variables de entorno (`:?`); imagen con 0 secretos (ver arriba). 0 secretos en código, config e imagen.

**Limpieza**
- `docker compose -p hist013devops -f docker-compose.yml --env-file /tmp/HIST-013/compose-vars.txt down` → contenedores y red `hist013devops_default` eliminados; sin `prune` ni borrado de volúmenes (el volumen de prueba `hist013devops_postgres-data` permanece).

## Detalle de verificación (solo valores medidos)

Pendiente de verify.

## Historial

- it.1 (2026-12-24): devops OK; gate 12 cumplido en `dind` (build 36.626 s, `--no-cache` 2m19.374 s, arranque healthy 17.494 s, recuperación 4.670 s, 0 secretos); DEP-009 Baja abierto (empaquetado no bit-reproducible, preexistente).
