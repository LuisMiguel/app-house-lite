# REPORT-014

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-014 (Administración y aprobación de usuarios con roles por módulo) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Aprobado / Aprobado con observaciones / Rechazado → vuelve a: … · Motivo en una línea |
| **Verificado (ver Gates)** | N de N gates cumplidos · hallazgos abiertos: C/A/M/B = 0/0/n/n |
| **Debes mirar tú** | <máx. 5: excepciones a aprobar, riesgos que aceptas, revisor técnico de la PR, lo no medible> |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen `docs/backlog/HIST-014.md` · Loop Feature · DESIGN `docs/design/DESIGN-014.md` / `docs/adr/ADR-016.md` · PR / rama `feature/HIST-014-user-administration` · Commit verificado `60b25d3` (operación) · Iteraciones (devops 1)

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
| 12 | Operación | ✅ | `docker build`/`--no-cache`, `docker compose config/up -d --wait/ps/down`, health HTTP y reinicio en `dind`; OSV con control (8 avisos) → 0 vulnerabilidades | 60b25d3 |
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

Gate 12: **✅** en `dind` (`DOCKER_HOST=tcp://dind:2375`), medido sobre el commit `60b25d3`. Sin hallazgos nuevos de operación.

**Versiones y digests de imágenes (sin cambios)
- `git diff --stat feature/HIST-013-group-management..HEAD -- backend/Dockerfile backend/.dockerignore` → sin salida (sin cambios en Dockerfile ni `.dockerignore`).
- `backend/Dockerfile:9` build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` y `backend/Dockerfile:23` runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`; ambas resueltas con `docker manifest inspect <ref> --verbose` (exit 0).
- `docker-compose.yml:59` `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`; `docker image inspect` → Id `sha256:d741b376874687de90374fd34f55c6b2760e8f7bd7e4ae5cd47f50757fc08cf8`.
- Ninguna referencia `latest`; todas las imágenes usan etiqueta exacta + digest.

**Build y tamaño**
- `time docker build --progress=quiet -t app-house-backend:hist014 ./backend` → `real 0m40.440s`, Id `sha256:db5ff329747821e146ede225408c7e78a990e31ef5b9d9754aaae79dc12d66c2`.
- `docker image inspect --format '{{.Id}} {{.Size}}' app-house-backend:hist014` → `sha256:db5ff329747821e146ede225408c7e78a990e31ef5b9d9754aaae79dc12d66c2 289488798` bytes (289,5 MB / 276,1 MiB).
- Reproducibilidad: `time docker build --progress=quiet --no-cache -t app-house-backend:hist014-repro ./backend` → `real 2m3.791s`, Id `sha256:0415abee4df95e83413a2dbddc8a42d24d756915ecb427cbc966623f157deb0b`, tamaño `289488798` bytes (idéntico). Capas base idénticas (`RootFS.Layers` primeras 5 coinciden); el único cambio de capa es el jar `COPY --from=build /build/target/app-house-backend-*.jar /app/app.jar`, cuyo `sha256` difiere (`90c4d46a…` vs `1ba9bbc8…`) por marcas de tiempo de empaquetado de Maven (preexistente: `pom.xml` sin `outputTimestamp`; criterio de reproducibilidad del proyecto por imágenes fijadas por tag+digest y digest registrado, ADR-004/RSK-017). Se registra el Id de cada build.

**Compose, arranque, salud y recuperación**
- `docker compose --env-file /tmp/HIST-014/compose-vars.txt config --quiet` → exit 0 (configuración válida; variables obligatorias aportadas por fichero de prueba con valores ficticios).
- `time docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt up -d --wait` → `real 0m22.316s`; ambos servicios `Healthy`.
- `docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt ps` → `hist014-backend-1` `Up (healthy) 0.0.0.0:18082->8080/tcp` (bind de prueba; el defecto de compose es `127.0.0.1:8082`), `hist014-postgres-1` `Up (healthy)` sin puertos publicados.
- `curl ... http://dind:18082/actuator/health/readiness` → `200`; `curl ... http://dind:18082/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`; `curl ... http://dind:18082/api/v1/ping` → `200`.
- `docker compose logs --tail 15 backend` → `Started Application in 11.069 seconds`, `ModuleCatalogVerifier: Module catalog verified: all declared modules exist in database`, `InitialAdminRunner: Initial admin bootstrap completed`.
- Recuperación: `docker restart hist014-backend-1` seguido de `time docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt up -d --wait` → `real 0m3.228s` y vuelve a `Healthy`; readiness `200`. Recreación forzada del backend (`up -d --wait --force-recreate backend`) → `real 0m16.824s` hasta `Healthy`.
- Nota: el primer `up` sobre el proyecto `app-house` falló con `password authentication failed` contra el volumen `app-house_postgres-data` preexistente de otra ejecución; se repitió aislado con proyecto `hist014` (volumen nuevo) y arrancó correctamente. No es defecto de los artefactos.

**Endurecimiento y estático (fichero:línea)**
- `backend/Dockerfile:29-30` crea usuario/grupo `app` uid/gid 10001 (shell nologin); `backend/Dockerfile:37` `USER 10001:10001`. `docker image inspect --format '{{.Config.User}}' app-house-backend:hist014` → `10001:10001`; `docker inspect` del contenedor confirma `10001:10001`.
- `docker-compose.yml:13` publica `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (por defecto solo loopback); `postgres` (`docker-compose.yml:55-79`) no publica puertos.
- `docker-compose.yml:33-38` healthcheck del backend contra `/actuator/health/readiness`; `docker-compose.yml:9-11` `depends_on` con `postgres.condition: service_healthy`; `docker-compose.yml:66-71` healthcheck de postgres (`pg_isready`).
- `docker-compose.yml:39` y `:72` `restart: unless-stopped`; `docker-compose.yml:40-48` `mem_limit: 512m`, `pids_limit: 256`, `read_only: true`, `tmpfs /tmp:rw,noexec,nosuid,size=64m`, `cap_drop: ALL`, `security_opt: no-new-privileges:true`; `docker-compose.yml:49-53` y `:75-79` logging `json-file` con rotación `10m`/3 ficheros; `docker-compose.yml:64-65` y `:81-82` volumen `postgres-data`.
- `backend/.dockerignore:1-14` excluye `target/`, `.mvn/`, logs, IDE y `:13-14` `.env` y `*.env`.

**Variables SMTP (solo entorno, sin secretos)**
- `docker-compose.yml:26-32` pasa `APP_MAIL_HOST`, `APP_MAIL_PORT`, `APP_MAIL_USERNAME`, `APP_MAIL_PASSWORD`, `APP_MAIL_SMTP_AUTH`, `APP_MAIL_STARTTLS` y `APP_MAIL_FROM` con defaults (`localhost`, `25`, vacíos, `false`, `false`, `no-reply@apphouse.local`).
- `backend/src/main/resources/application.yml:16-26` mapea `spring.mail.*` por entorno con timeouts SMTP fijos de 5000 ms; `:67-68` `app.mail.from`; `:45-48` `management.health.mail.enabled: false` (readiness no depende de un SMTP alcanzable).
- `.env.example:62-77` declara las 7 variables; credenciales SMTP vacías y sin valores reales.
- `docker inspect --format '{{json .Config.Env}}' hist014-backend-1` → las 7 variables `APP_MAIL_*` presentes por entorno con valores de prueba no reales (`APP_MAIL_USERNAME`/`APP_MAIL_PASSWORD` vacías).

**Secretos (gate 6)**
- `grep -i` de `password|secret|token|client-id|api_key` en `docker-compose.yml` (líneas 19, 21, 22, 29, 63: solo referencias `${VAR}` con valores por entorno), `.env.example` (líneas 36, 48, 49, 70: vacías, y comentarios en 3, 25, 45, 76) y `backend/src/main/resources/application.yml` (líneas 7, 20, 32, 33: solo referencias `${VAR}`). `SmtpUserNotificationAdapter.java`: 0 coincidencias de `password|secret|token|credential`; en `backend/src` no hay literales `password/secret/api_key` asignados.
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist014` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; `docker history app-house-backend:hist014` no muestra secretos ni comandos fuera del Dockerfile; `backend/.dockerignore:13-14` excluye ficheros de entorno del contexto de build. **0 secretos en código, config e imagen.**

**OSV (gate 7)**
- `mvn -o -B dependency:list -DincludeScope=runtime -DoutputFile=/tmp/HIST-014/deps-runtime.txt` y `mvn -o -B dependency:list -DoutputFile=/tmp/HIST-014/deps-all.txt`.
- `python3 scripts/osv-check.py /tmp/HIST-014/deps-runtime.txt /tmp/HIST-014/deps-all.txt` → 175 coordenadas Maven únicas; `CONTROL log4j-core:2.14.1 -> 8 avisos` (control positivo fiable); `VULNERABILIDADES (ids): 0`. Incluye las nuevas dependencias `spring-boot-starter-mail:4.2.1`, `spring-boot-mail:4.2.1`, `jakarta.mail-api:2.1.5` y `angus-mail:2.0.5`. Sin avisos críticos ni altos.

**Limpieza**
- `docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt down` (sin `-v`); no se ejecutó `prune` ni se borraron volúmenes ajenos.

## Detalle de verificación (solo valores medidos)

Cobertura, duplicación, dependencias (vulnerables / desactualizadas), comandos ejecutados.

## Historial

- it.1 (2026-12-24): operación medida en `dind` sin hallazgos; gate 12 ✅; build/compose arrancan healthy, recuperación verificada, OSV con control 8 avisos y 0 vulnerabilidades, 0 secretos, usuario no root 10001.
