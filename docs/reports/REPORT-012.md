# REPORT-012

<!-- Informe en curso: secciones de operación en devops; verify y review pendientes. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-012 (Catálogo de módulos) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Pendiente de verify y review |
| **Verificado (ver Gates)** | Pendiente de verify y review · Gate 12 (Operación) ✅ en devops |
| **Debes mirar tú** | Pendiente de verify y review |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(pendiente; la registra el agente tras tu respuesta)_ |

## Metadatos

Origen: `docs/backlog/HIST-012.md` · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-012.md` (G1 aprobado 2026-12-23) · ADR: `docs/adr/ADR-014.md` · Rama: `feature/HIST-012-module-catalog` · Commit de código medido: `73e1be025974472195e7754076f0b248aadc42c0` · PR: pendiente · Iteraciones: devops 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | Pendiente (verify) | | |
| 2 | Pruebas (ejecutadas / fallidas) | Pendiente (verify) | | |
| 3 | Cobertura nuevo-modificado (global: informativa) | Pendiente (verify) | | |
| 4 | Duplicación | Pendiente (verify) | | |
| 5 | Criterios de aceptación | Pendiente (verify) | | |
| 6 | Secretos | Pendiente (verify) | En operación: 0 secretos en imagen, historial, Compose y `.env.example` (ver Operación) | `73e1be0` |
| 7 | Vulnerabilidades críticas | Pendiente (verify) | En operación: OSV runtime 0 avisos con control válido (ver Operación) | `73e1be0` |
| 8 | Seguridad de código | Pendiente (verify) | | |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | Pendiente (verify) | | |
| 12 | Operación | ✅ | `docker manifest inspect`, `docker build` (con caché y `--no-cache`), `docker compose config/up -d --wait/restart/run/down`, `psql`, `curl`, OSV `querybatch`; detalle en Operación | `73e1be0` |
| 13 | Trazabilidad | Pendiente (review) | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

Sin hallazgos `DEP-` abiertos en la etapa devops. Sin Críticos ni Altos detectados en operación. Hallazgos `VAL-`/`SEC-`/`REV-` pendientes de verify y review.

## Riesgos abiertos y excepciones

Pendiente de verify y review. Sin excepciones propuestas por devops: los artefactos de despliegue se mantienen sin cambios y cumplen el gate 12.

## Desviaciones respecto al DESIGN

Ninguna en operación. No se modificaron `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example` ni `backend/pom.xml`:

- `git diff --stat fb94f48..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example backend/pom.xml` → sin salida (exit 0), sobre el commit medido `73e1be0`.
- No fueron necesarios cambios en artefactos de despliegue para medir el arranque, el verificador de módulos ni la API nueva.

## Trazabilidad y PR

Origen `docs/backlog/HIST-012.md` → `docs/design/DESIGN-012.md` + `docs/adr/ADR-014.md` → commits de dev `d006aac`, `6b46043`, `73e1be0` → `docs/reports/REPORT-012.md` (sección Operación). PR: pendiente. La trazabilidad completa y la revisión corresponden a verify y review.

## Operación (solo si aplica)

Aplica: Feature (Modo Completo) con arranque, PostgreSQL y Flyway. Medido en el daemon `dind` (`DOCKER_HOST=tcp://dind:2375`) sobre el commit `73e1be0`, con el proyecto Compose aislado `hist012devops` y un fichero de entorno de prueba fuera del repo (`/tmp/HIST-012/compose.env.txt`, creado a partir del usado en HIST-011 con valores de prueba). Sin cambios en versiones, digests, `Dockerfile`, `docker-compose.yml`, `.dockerignore` ni `.env.example`.

### Versiones y digests

- `docker manifest inspect` (exit 0 en las tres) confirma que los tags/digests fijados en los artefactos resuelven sin cambios:
  - `backend/Dockerfile:9` → `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`
  - `backend/Dockerfile:23` → `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`
  - `docker-compose.yml:52` → `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`
- Ninguna imagen usa `latest`: `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5`) y bases por tag exacto + digest.
- OSV: una sola llamada `curl -sS -X POST -H 'Content-Type: application/json' --data-binary @/tmp/HIST-011/osv-request.json https://api.osv.dev/v1/querybatch` → HTTP 200, 74 consultas (índice 0 control + 73 paquetes Alpine de la imagen runtime con el mismo digest fijado). Control `org.apache.logging.log4j:log4j-core` `2.14.1`: **8 avisos** (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`, `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, `GHSA-jfh8-c2jp-5v3q`, `GHSA-p6xc-xr62-6r2g`, `GHSA-vc5p-v9hr-52mj`); 73 paquetes Alpine de runtime → **0 avisos**. Sin críticas/altas en runtime.

### Build y tamaño

- `docker compose -p hist012devops --env-file /tmp/HIST-012/compose.env.txt -f docker-compose.yml config --quiet` → exit 0.
- `time docker compose -p hist012devops --env-file /tmp/HIST-012/compose.env.txt -f docker-compose.yml build --progress=plain backend` → exit 0, `real 0m50.756s`; imagen `app-house-backend:0.1.0`, `Id=sha256:bff735692d7f7e6d541c4a365043d3031ceeb9f36e269ebf096c5f42c503895c`, `Size=288449495` bytes, `User=10001:10001`, `Exposed=8080/tcp`.
- Build limpio sin caché: `time docker build --no-cache --progress=plain -t app-house-backend:hist012-repro -f backend/Dockerfile backend` → exit 0, `real 2m27.169s`; imagen `Id=sha256:3fbefa5a3590088fcfd6575aabbcafd07e0a7ed8f402f14a474adb9c95c04d8f`, `Size=288449495` bytes. Mismo tamaño en ambos builds; los `Id` difieren porque el build no es reproducible bit a bit (`apk upgrade` y `mvn package`); ADR-004 establece la reproducibilidad «por digest registrado» y el build limpio se completa desde cero sin errores.
- Inspección de imagen: `docker run --rm --entrypoint sh app-house-backend:0.1.0 -c 'id; ls -la /app; find / -maxdepth 3 -name "*.env*" 2>/dev/null'` → `uid=10001(app) gid=10001(app) groups=10001(app)`; `/app` solo contiene `app.jar` (67 258 650 bytes); sin ficheros de entorno.

### Arranque, migraciones, salud y recuperación

- `time docker compose -p hist012devops --env-file /tmp/HIST-012/compose.env.txt -f docker-compose.yml up -d --wait` → exit 0, `real 0m27.973s`; `docker compose ps -a` → `hist012devops-backend-1` `Up ... (healthy)` en `0.0.0.0:18082->8080/tcp` y `hist012devops-postgres-1` `Up ... (healthy)`.
- Logs de arranque: Spring Boot `v4.2.1`, Java `21.0.13`; Flyway aplicó 3 migraciones (`1 - create access model`, `2 - seed access reference data`, `3 - add optimistic lock version`); `ModuleCatalogVerifier`: `Module catalog verified: all declared modules exist in database`; `InitialAdminRunner`: `Initial admin bootstrap completed`.
- `psql` en `postgres`: `flyway_schema_history` → `(1, '1', 'create access model', t)`, `(2, '2', 'seed access reference data', t)`, `(3, '3', 'add optimistic lock version', t)`; `app_module` → 4 filas `access-logs`, `groups`, `modules`, `users` con `active=t` y `version=0`.
- `curl http://dind:18082/actuator/health/readiness` → HTTP 200, `{"status":"UP"}`, `TIME=0.016635`.
- `curl http://dind:18082/api/v1/ping` → HTTP 200, `{"status":"ok"}`, `TIME=0.038775`.
- Recuperación: `time docker compose ... restart backend` → exit 0, `real 0m1.045s`; `time docker compose ... up -d --wait` → exit 0, `real 0m10.258s` con `backend` `Healthy`; tras el reinicio `GET /actuator/health/readiness` → HTTP 200 `{"status":"UP"}` (`TIME=0.013440`) y `GET /api/v1/ping` → HTTP 200 `{"status":"ok"}` (`TIME=0.017922`).
- Endpoints nuevos sin sesión:
  - `GET http://dind:18082/api/v1/modules` → HTTP 401, `{"status":401,"code":"UNAUTHENTICATED","message":"No autenticado","details":[],"fieldErrors":[],"timestamp":"...","path":"/api/v1/modules"}`, `TIME=0.055920`.
  - `GET http://dind:18082/api/v1/me/modules` → HTTP 401, `{"status":401,"code":"UNAUTHENTICATED","message":"No autenticado","details":[],"fieldErrors":[],"timestamp":"...","path":"/api/v1/me/modules"}`, `TIME=0.055877`.
  - Ambos devuelven el `ErrorResponse` uniforme con `status`, `code`, `message`, `details`, `fieldErrors`, `timestamp` y `path`.
- `GET http://dind:18082/v3/api-docs` → HTTP 404, `{"status":404,"code":"RESOURCE_NOT_FOUND","message":"Recurso no encontrado",...}`, `TIME=0.055536`: deshabilitado por defecto.
- Verificador de arranque con módulo ausente (medido en `dind`): eliminadas temporalmente las filas dependientes de `access-logs` en el volumen aislado (`delete from user_module_role where module_id=4`; `delete from app_module where id=4`) y ejecutado `docker compose ... run --rm --no-deps backend` → exit code 1 con `java.lang.IllegalStateException: Missing modules declared in code: [access-logs]` en `ModuleCatalogVerifier.java:47` (2026-12-23T11:00:01Z). Las filas se restauraron tras la prueba.
- Limpieza: `docker compose -p hist012devops --env-file /tmp/HIST-012/compose.env.txt -f docker-compose.yml down` → exit 0, sin `-v` y sin borrar volúmenes ajenos.

### Secretos y estáticos

- `grep` de patrones de secreto (`(password|passwd|secret|token|api[_-]?key|credential)\s*[:=]\s*[^\s$]`) en `backend/Dockerfile` y `.env.example` → 0 coincidencias; en `docker-compose.yml` → solo 3 referencias a variables (`:19`, `:22`, `:56`), sin valores.
- `docker history --no-trunc app-house-backend:0.1.0` → solo capas de build/runtime, `COPY` del jar y `ENTRYPOINT`; sin secretos. `docker image inspect ... --format '{{json .Config.Env}}'` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION=jdk-21.0.13+9`.
- `backend/Dockerfile:9` y `:23` fijan tag exacto + digest; `:27-30` `apk upgrade --no-cache`, grupo/usuario `10001`; `:37` `USER 10001:10001`; `:39` `EXPOSE 8080`; `:42` `ENTRYPOINT`.
- `backend/.dockerignore:1` excluye `target/`; `:12-14` excluye `.env` y `*.env` del contexto.
- `docker-compose.yml:10-11` `depends_on: condition: service_healthy`; `:18-22` secretos solo por variables de entorno obligatorias; `:26-31` healthcheck de `/actuator/health/readiness`; `:32` `restart: unless-stopped`; `:35` `read_only: true`; `:36-37` `tmpfs /tmp`; `:38-41` `cap_drop: ALL` y `no-new-privileges:true`; `:52` `postgres:17.6-alpine@sha256:ef257d...`; `:57-58` volumen `postgres-data`; `:59-64` healthcheck `pg_isready`; `:65-67` reinicio y `no-new-privileges`. Red: default de Compose; `docker inspect hist012devops-backend-1` → `User=10001:10001 ReadonlyRootfs=true CapDrop=[ALL] SecurityOpt=[no-new-privileges:true] RestartPolicy=unless-stopped`.

## Detalle de verificación (solo valores medidos)

Pendiente de verify y review.

## Historial

- devops it.1 (2026-12-23): Operación medida en `dind` sobre `73e1be0`; gate 12 ✅; sin hallazgos `DEP-`; artefactos de despliegue sin cambios.
