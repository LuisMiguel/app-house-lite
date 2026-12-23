# DEPLOYMENT-003

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | DEPLOYMENT-003 |
| Loop | Feature |
| Fase | **Fase única** (DESIGN-003 y ADR-005 no parten DevOps en dos fases; la evidencia E0 la aporta la persona antes de invocar DevOps) |
| Elemento de origen | HIST-003 — Actualización de springdoc y resolución de hotspot heredado en `ApiErrorController` (`docs/backlog/HIST-003.md`) |
| DESIGN | DESIGN-003 (iteración 2, aprobada el 2026-12-15) + ADR-005 |
| Pull Request / rama | PR #7 — https://github.com/LuisMiguel/app-house/pull/7 (`feature/HIST-003-springdoc-hotspot` → `master`); rama actual `feature/HIST-003-springdoc-hotspot`, upstream `origin/feature/HIST-003-springdoc-hotspot` |
| Commit revisado | `9041bf54ae3f43b0ac0292b2da1f4b9bc67974fc` (`9041bf5 docs: convalidate Documentation sync in DESIGN-003 and ADR-005 (HIST-003)`), HEAD de la rama |
| Commit declarado en E0 | `8d39fddc511e7b0bb3e86315e8d03c756a9c0471` (`8d39fdd test: cover /error 400 and 415 branches (HIST-003)`) |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-15 |

Entradas: DESIGN-003 (iteración 2, aprobada), ADR-005, VALIDATION-003 (iteración 1, **Aprobada**),
SECURITY-003 (iteración 1, **Aprobado**) y la evidencia aportada por la persona
`docs/evidence/E0-HIST-003.md` (versionada en `d788a0c`). No existe `docs/evidence/E1-HIST-003.md` y
no es necesario: DESIGN-003 §7 lo declara condicional a que Validation/Security no puedan consultar
SonarQube, y en esta iteración SonarQube ha respondido (`GET /api/system/status` → 200 `status: UP`).

Alcance de esta ejecución: HIST-003 modifica `backend/pom.xml` (una propiedad),
`ApiErrorController` (mapeo explícito de verbos + Javadoc) y `ApiErrorControllerTest` (+2 pruebas).
**No** modifica `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`,
`.gitattributes` ni `.gitignore` (DESIGN-003 «Alcance > Excluido»). Este Harness no crea ni modifica
artefactos de despliegue; solo verifica y emite este informe.

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de DevOps |
|---|---|---|---|
| 1 | 2026-12-15 | Primera ejecución de DevOps para HIST-003: VALIDATION-003 y SECURITY-003 Aprobadas, `E0-HIST-003.md` versionada y PR #7 abierta | **Aprobado**; DEP-001 a DEP-005 (2 Medias y 3 Bajas, no bloqueantes) |

## Comprobación de la evidencia aportada por la persona (E0-HIST-003)

`docs/evidence/E0-HIST-003.md` es **aportada por la persona** (regla 12 de `AGENTS.md`) y está
versionada (`git ls-files docs/evidence` → `docs/evidence/E0-HIST-003.md`). Este contenedor no tiene
Docker (`command -v docker` sin salida); sus valores se citan literalmente, sin estimarlos ni
completarlos.

| Comprobación | Comando / lectura | Resultado |
|---|---|---|
| Commit declarado en E0 | E0 `git rev-parse HEAD` (`docs/evidence/E0-HIST-003.md:41-42`) | `8d39fddc511e7b0bb3e86315e8d03c756a9c0471` |
| Commit actual revisado | `git rev-parse HEAD` | `9041bf54ae3f43b0ac0292b2da1f4b9bc67974fc` |
| E0 es ancestro de HEAD | `git merge-base --is-ancestor 8d39fdd HEAD` | exit 0 |
| Artefactos de despliegue sin cambios desde E0 | `git diff --stat 8d39fdd..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` | **vacío** |
| Artefactos evaluados del cambio sin cambios desde E0 | `git diff --stat 8d39fdd..HEAD -- backend/pom.xml backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java docs/api/openapi.json` | **vacío** |
| Diferencia total E0 → HEAD | `git diff --name-status 8d39fdd..HEAD` | Solo `docs/` (`README.md`, `ADR-005`, `DESIGN-003`, `E0-HIST-003.md`, `despliegue.md`, `SECURITY-003.md`, `VALIDATION-003.md`) y `docs/backlog/HIST-007.md` en el árbol de trabajo (ajeno, M; ver DEP-005) |
| E0 incluye tags y digests exactos | E0 `#3`/`#4` y `#6`/`#8` (`docs/evidence/E0-HIST-003.md:69-88`) | build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`; runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` |
| E0 incluye OSV de la imagen de runtime final | E0 `osv-scanner scan image app-house-backend:0.1.0` (`docs/evidence/E0-HIST-003.md:4908-4925`) | `No issues found` (`osv-scanner 2.7.1`) |

Conclusión: la evidencia **es válida para los artefactos evaluados**; los artefactos de código y de
despliegue no han cambiado desde el commit medido `8d39fdd`.

## Entorno revisado

| Servicio | Versión / imagen | Aplica |
|----------|------------------|--------|
| Docker | `29.8.1` (cliente Windows/amd64, servidor Docker Desktop 4.93.0, engine linux/amd64). Fuente: E0, aportado por la persona (`docs/evidence/E0-HIST-003.md:9-36`). En este contenedor: `command -v docker` sin salida | Sí |
| Docker Compose | `v5.5.1`. Fuente: E0, aportado por la persona (`docs/evidence/E0-HIST-003.md:38-39`). En este contenedor no disponible | Sí |
| PostgreSQL | No aplica: excluido en DESIGN-003 «Alcance > Excluido» (`docs/design/DESIGN-003.md:97`) | No |
| Redis (solo si el diseño lo incluye) | No aplica: excluido en DESIGN-003 «Alcance > Excluido» (`docs/design/DESIGN-003.md:97`) | No |
| SonarQube | `9.9.8.100196`; `GET http://sonarqube:9000/api/system/status` → HTTP 200 `{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}` (medido en esta iteración); Quality Gate del proyecto `app-house-backend`: `status: OK` | Sí (herramienta de métricas) |
| Imagen de aplicación desplegada | `app-house-backend:0.1.0`; Id/digest `sha256:73b371b9a1d572c8d62ed0d6bd68489ebcb3ac022ce3084ef494d498bd8e3f95`; tamaño `358923893` bytes (E0, aportado por la persona, `docs/evidence/E0-HIST-003.md:4931-4932`) | Sí |
| Dependencia empaquetada | `BOOT-INF/lib/springdoc-openapi-starter-webmvc-ui-3.3.0.jar` (+ `-api-3.3.0.jar` y `-common-3.3.0.jar`) en `/app/app.jar` (E0, aportado por la persona, `docs/evidence/E0-HIST-003.md:4893-4896`) | Sí |

## Reproducibilidad

**Sí, el entorno se reconstruye desde los ficheros versionados**, con los matices registrados abajo.

Artefactos versionados (todos en `HEAD`; no modificados por HIST-003):

| Artefacto | Contenido comprobado | Evidencia |
|---|---|---|
| `backend/Dockerfile` | Multi-stage. Build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…78320` (línea 9); runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…4af474` (línea 23); `apk upgrade --no-cache` y usuario `app` UID/GID `10001` (líneas 27-30); `USER 10001:10001` (línea 37); `EXPOSE 8080` (línea 39); `ENTRYPOINT` exec `java -XX:MaxRAMPercentage=75.0 -jar /app/app.jar` (línea 42). Sin `latest` ni etiquetas de familia | `backend/Dockerfile:9,23,27-30,37,39,42` |
| `backend/.dockerignore` | Contexto mínimo (`target/`, `.mvn/`, logs, IDE) | `backend/.dockerignore:1-10` |
| `docker-compose.yml` | Servicio único `backend`, imagen con etiqueta fija `${APP_IMAGE_TAG:-0.1.0}`, contexto `./backend` (líneas 5-8), publicación `127.0.0.1:8082:8080` (línea 10), variables por entorno (líneas 11-13), health check de readiness (líneas 14-19), `restart: unless-stopped` (20), límites y endurecimiento (21-29), rotación de logs (30-34) | `docker-compose.yml:1-34` |
| `.env.example` | Solo variables no sensibles con valores por defecto (`APP_BIND_ADDR=127.0.0.1`, `APP_HOST_PORT=8082`, `APP_IMAGE_TAG=0.1.0`, `JAVA_TOOL_OPTIONS=`) | `.env.example:9,13,16,20` |
| `.gitattributes` | EOL `LF` para `Dockerfile`, `*.dockerignore`, `*.yml`, `*.yaml`, `.env.example` | `.gitattributes:2-6` |
| `.gitignore` | `.env` excluido (además de `backend/target`) | `.gitignore:1,4` |

Comprobaciones ejecutadas en esta iteración:

| Comprobación | Comando | Resultado |
|---|---|---|
| EOL efectivo en índice y árbol | `git ls-files --eol backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example` | `i/lf w/lf` y `attr/text eol=lf` en los cuatro |
| Artefactos de despliegue sin cambios desde E0 | `git diff --stat 8d39fdd..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` | vacío |
| Build de la imagen reconstruida | E0 `docker compose build --no-cache` (persona) | `Image app-house-backend:0.1.0 Built`; descarga y resuelve `springdoc-openapi-starter-webmvc-ui/api/common 3.3.0` (`docs/evidence/E0-HIST-003.md:4239-4496,4813`) |
| Arranque limpio | E0 `docker compose down --remove-orphans` + `docker compose up -d --wait` + `docker compose ps` (persona) | `Container app-house-backend-1 Healthy`; `Up 11 seconds (healthy)`; `127.0.0.1:8082->8080/tcp` (`docs/evidence/E0-HIST-003.md:4819-4853`) |
| Configuración efectiva | E0 `docker compose config` (persona) | `read_only: true`, `cap_drop: [ALL]`, `no-new-privileges:true`, `tmpfs /tmp`, `restart: unless-stopped`, `mem_limit: 536870912`, `pids_limit: 256`, `healthcheck` readiness, `ports` atados a `127.0.0.1:8082` (`docs/evidence/E0-HIST-003.md:4934-4979`) |
| Ejecución real de la dependencia nueva | E0 `GET /api/v1/ping` → `{"status":"ok"}`; `GET /api/v1/inexistente` → `404` con `ErrorResponse`; `POST /api/v1/ping` → `405` con `ErrorResponse` (`docs/evidence/E0-HIST-003.md:4861-4887`) | Correcto |

**Matiz 1 — reproducibilidad «por digest registrado», no bit a bit.** `RUN apk upgrade --no-cache`
(`backend/Dockerfile:27`) hace que la imagen dependa del estado del repositorio Alpine en el momento
del build: dos builds del mismo commit pueden diferir. Es una decisión aprobada (ADR-004, RSK-017) ya
documentada en `docs/operations/despliegue.md` §8, y se mitiga registrando commit + Id + tamaño de cada
imagen. E0 registra el commit `8d39fdd`, el Id/digest `sha256:73b371b9…8e3f95` y el tamaño
`358923893` bytes.

**Matiz 2 — la evidencia es E0, no E1.** DESIGN-003 §6/§7 no parte DevOps en fases y sitúa E0 antes
de DevOps; la evidencia cubre build, arranque `healthy`, contrato de error, dependencia empaquetada,
OSV de la imagen, `compose config` y `docker history`. No incluye cronometraje de build ni de
despliegue (DEP-001, DEP-002).

## Observabilidad

| Control | Resultado |
|---|---|
| Logs | **Sí.** Salida por stdout con `json-file` y rotación `max-size: 10m` × `max-file: 3` (`docker-compose.yml:30-34`); raíz `read_only: true` (`docker-compose.yml:23`), sin ficheros de log dentro del contenedor |
| Métricas | **No hay endpoint de métricas de runtime.** Actuator expone solo `health,info` (decisión de DESIGN-002/HIST-002; no cambia en HIST-003). No es un requisito de HIST-003 |
| Health Checks (por servicio) | **Sí.** Un único servicio (`backend`) con health check de readiness: `wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness \|\| exit 1`, `interval 10s`, `timeout 3s`, `retries 5`, `start_period 60s` (`docker-compose.yml:14-19`). El `Dockerfile` no declara `HEALTHCHECK` para evitar definiciones divergentes (`backend/Dockerfile:41`) |
| Estado observado | E0, aportado por la persona: `Up 11 seconds (healthy)` en `docker compose ps` (`docs/evidence/E0-HIST-003.md:4853`) y `Container app-house-backend-1 Healthy` (`:4849`). El cuerpo de `/actuator/health/readiness` se volcó como códigos de byte (`:4864-4878`), igual que VAL-002 (DEP-004) |

## Seguridad operativa

| Control | Resultado |
|---|---|
| Secrets (imágenes, Compose, scripts) | **Ninguno.** `grep -rInE` de patrones de alta confianza y de asignaciones `password|passwd|pwd|secret|token|api[_-]?key|credential|access[_-]?key|private[_-]?key` en la raíz (excluyendo `.git`, `target`, `node_modules`, `docs`, `*.md`) sin coincidencias; `git ls-files` no devuelve ningún `.env`, fichero `secret` ni `credential`. `docker history` de E0 (aportado por la persona, `docs/evidence/E0-HIST-003.md:4981-4999`) no muestra `ARG`/`ENV` con credenciales. `docker compose config` (E0) solo muestra `SERVER_PORT` y `JAVA_TOOL_OPTIONS` vacío |
| `.env` fuera de Git | `.gitignore:4` excluye `.env`; `.env.example` no contiene valores reales (`APP_BIND_ADDR`, `APP_HOST_PORT`, `APP_IMAGE_TAG`, `JAVA_TOOL_OPTIONS`); `.env` no versionado |
| Variables | Por entorno con valores por defecto: `${APP_BIND_ADDR:-127.0.0.1}`, `${APP_HOST_PORT:-8082}`, `${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5,10`), `SERVER_PORT: "8080"` y `JAVA_TOOL_OPTIONS: "${JAVA_TOOL_OPTIONS:-}"` (`docker-compose.yml:12-13`) |
| Exposición de red | Un único puerto publicado, atado a `127.0.0.1` por defecto (`docker-compose.yml:10`); E0 confirma `127.0.0.1:8082->8080/tcp` (`docs/evidence/E0-HIST-003.md:4853`) |
| Usuario y capacidades | Usuario `10001` sin shell (`backend/Dockerfile:29-30,37`); E0 `docker history` muestra `USER 10001:10001` (`docs/evidence/E0-HIST-003.md:4985`). `cap_drop: ALL`, `no-new-privileges:true` (`docker-compose.yml:26-29`) |
| Sistema de ficheros y recursos | `read_only: true`, `tmpfs /tmp:rw,noexec,nosuid,size=64m`, `mem_limit: 512m`, `pids_limit: 256` (`docker-compose.yml:21-25`); confirmado en `docker compose config` de E0 (`:4961,4964,4971,4975-4976`) |
| Versiones fijadas | Tag exacto + digest en ambas bases (`backend/Dockerfile:9,23`), idénticos a los de E0; etiqueta de aplicación `0.1.0`, nunca `latest` (`docker-compose.yml:5`) |
| `.dockerignore` | No excluye `.env`/`*.env` del contexto de build (`backend/.dockerignore:1-10`); sin exposición real porque `.env` vive en la raíz, fuera del contexto `./backend`, y no está versionado. Hallazgo heredado SEC-003 (SECURITY-002), fuera del alcance de HIST-003 (DEP-005) |

## Recuperación ante fallos

| Aspecto | Implementación | Evidencia |
|---|---|---|
| Reinicio del proceso | `restart: unless-stopped`: Docker reinicia si el proceso falla y al arrancar el demonio/host; no resucita paradas manuales | `docker-compose.yml:20`; confirmado en `docker compose config` de E0 (`docs/evidence/E0-HIST-003.md:4972`) |
| Dependencias | Un único servicio (`backend`); no hay `depends_on` que declarar (sin base de datos ni Redis por alcance) | `docker-compose.yml:1-34` |
| Fallo de salud | Contenedor `unhealthy` visible en `docker compose ps`/`inspect`; Compose no lo reinicia por salud | `docker-compose.yml:14-19` |
| Persistencia | Ninguna: backend sin estado; no se declaran volúmenes (`docker-compose.yml:1-34`) | `docker-compose.yml:1-34` |
| Recuperación tras caída del host | `docker compose up -d --wait` reconstruye desde la imagen; sin datos que restaurar | Arranque limpio de E0 (`docs/evidence/E0-HIST-003.md:4819-4849`) |
| Reversión | Fijar `APP_IMAGE_TAG` anterior y `docker compose up -d --wait`; sin migraciones | `docker-compose.yml:5`; `docs/operations/despliegue.md` §7 |
| Pérdida de logs | Acotada por rotación `10m × 3`; logs locales no persistentes | `docker-compose.yml:30-34` |

La estrategia está documentada (`docs/operations/despliegue.md` §7) y su política efectiva está
acreditada por los ficheros y por `docker compose config` de E0. La demostración en ejecución del
reinicio automático es **documental** por decisión aprobada de HIST-002 (RSK-022), no re-medida en
esta historia; no se inventa evidencia de reinicio.

## Herramienta de métricas

**SonarQube operativa y accesible para Validation.** Medido en esta iteración:

```text
GET http://sonarqube:9000/api/system/status
HTTP 200
{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}

GET http://sonarqube:9000/api/qualitygates/project_status?projectKey=app-house-backend
(autenticación básica con SONAR_TOKEN del entorno)
status: OK
condiciones: new_reliability_rating=1, new_security_rating=1, new_maintainability_rating=1,
new_coverage=98.2 (≥80), new_duplicated_lines_density=0.0 (≤3),
new_security_hotspots_reviewed=100.0 (≥100)
```

No existe `docs/evidence/E1-HIST-003.md` y no es necesario porque la API de SonarQube responde desde
este entorno, que era la única condición que lo activaba en DESIGN-003 §7.

## Rendimiento

Observaciones **estáticas** (no se estiman tiempos ni tamaños; las cifras que aparecen son de E0):

- **Multi-stage**: la imagen final solo contiene el JRE, el jar (`COPY … 27.9MB`, E0 `docker history`,
  aportado por la persona, `docs/evidence/E0-HIST-003.md:4986`) y el resultado del `apk upgrade`
  (`13.4MB`, `:4988`); no incluye Maven, JDK completo, código fuente ni caché de Maven
  (`backend/Dockerfile:34-35`). Tamaño final medido en E0: **358 923 893 bytes** (`:4932`).
- **Caché de build**: `RUN --mount=type=cache,target=/root/.m2` para `dependency:go-offline` y
  `package` (`backend/Dockerfile:15-20`), que acelera builds incrementales; E0 usa `--no-cache`.
- **Memoria de la JVM**: `-XX:MaxRAMPercentage=75.0` (`backend/Dockerfile:42`) sobre `mem_limit: 512m`
  (`docker-compose.yml:21`). El contenedor alcanza `healthy` (E0 `:4853`). **Consumo real de CPU/memoria
  no medido**; comando: `docker stats --no-stream app-house-backend-1`.
- **Arranque**: `start_period: 60s` (`docker-compose.yml:19`) deja margen; E0 no cronometra el
  arranque ni el despliegue (DEP-002).
- **Rotación de logs**: acota el crecimiento en disco (`10m × 3`, `docker-compose.yml:30-34`).

## Métricas

Ningún valor es una estimación: los datos de Docker y de imagen proceden de
`docs/evidence/E0-HIST-003.md`, **aportada por la persona** (Docker Desktop en Windows, commit
`8d39fdd`, artefactos evaluados idénticos a `HEAD`).

| Métrica | Valor |
|---------|-------|
| Tiempo de build (`docker compose build --no-cache`) | **No medido.** E0 captura la salida cruda del build pero no un cronometraje total. Comando: `Measure-Command { docker compose build --no-cache }` (PowerShell) / `time docker compose build --no-cache` (DEP-001) |
| Tiempo de despliegue (`down` + `up -d --wait` hasta `healthy`) | **No medido.** E0 muestra `Up 11 seconds (healthy)` como estado, no un tiempo cronometrado. Comando: `docker compose down --remove-orphans; Measure-Command { docker compose up -d --wait }` (DEP-002) |
| Tamaño de imagen | **358 923 893 bytes** (E0, aportado por la persona, `docs/evidence/E0-HIST-003.md:4932`, `docker image inspect`) |
| Servicios monitorizados | **1** (`backend`), con health check de readiness (`docker-compose.yml:14-19`); sin endpoint de métricas de aplicación |
| Id/digest de la imagen final | `sha256:73b371b9a1d572c8d62ed0d6bd68489ebcb3ac022ce3084ef494d498bd8e3f95` (E0, aportado por la persona, `:4932`) |
| OSV de la imagen final | `No issues found` (`osv-scanner 2.7.1`; E0, aportado por la persona, `:4908-4925`) |
| Dependencia empaquetada | `springdoc-openapi-starter-webmvc-ui-3.3.0.jar` (+ `-api`, `-common` 3.3.0) (E0, aportado por la persona, `:4893-4896`) |
| Consumo de CPU/memoria en ejecución | **No medido.** Comando: `docker stats --no-stream app-house-backend-1` |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| DEP-001 | Media | **Tiempo de build no medido.** `docs/evidence/E0-HIST-003.md` incluye la salida del build (`Image app-house-backend:0.1.0 Built`) pero no un cronometraje total de `docker compose build --no-cache`. No afecta al Quality Gate (el entorno se reconstruye y la imagen se verifica), pero la métrica de operación queda sin valor. Comando: `Measure-Command { docker compose build --no-cache }` (PowerShell) o `time docker compose build --no-cache` | Abierto |
| DEP-002 | Media | **Tiempo de despliegue no medido.** E0 acredita el arranque limpio hasta `healthy` (`Up 11 seconds (healthy)`), pero no cronometra `down` + `up -d --wait`. Comando: `docker compose down --remove-orphans; Measure-Command { docker compose up -d --wait }` (o repetir el sondeo documentado en `docs/operations/despliegue.md`) | Abierto |
| DEP-003 | Baja | **Consumo de recursos no medido.** No hay `docker stats` en E0; no se acredita que `mem_limit: 512m` y `pids_limit: 256` sean suficientes bajo carga (el contenedor arranca `healthy`, E0 `:4853`). Comando: `docker stats --no-stream app-house-backend-1` | Abierto |
| DEP-004 | Baja | **Cuerpo de readiness ilegible en E0.** `GET /actuator/health/readiness` se volcó como códigos de byte (`docs/evidence/E0-HIST-003.md:4864-4878`) en lugar de `{"status":"UP"}`. El estado `healthy` y el health check lo acreditan; coincide con VAL-002. Remedio: relanzar `Invoke-WebRequest http://localhost:8082/actuator/health/readiness -UseBasicParsing \| Select-Object -ExpandProperty Content` | Abierto |
| DEP-005 | Baja | **`.dockerignore` no excluye `.env`/`*.env`** (`backend/.dockerignore:1-10`), defensa en profundidad. Heredado de SEC-003 (SECURITY-002); HIST-003 no modifica `.dockerignore` (DESIGN-003 «Alcance > Excluido», artefactos de HIST-002) y no hay exposición real porque `.env` está fuera del contexto `./backend` y no se versiona. Se registra para Review sin rebajar la severidad | Abierto (heredado, fuera del alcance de HIST-003) |

No hay hallazgos Críticos ni Altos. Los Medios (DEP-001, DEP-002) son métricas no medidas y no
bloquean el Quality Gate de DevOps; se registran con el comando exacto para obtenerlas. El árbol de
trabajo conserva `M docs/backlog/HIST-007.md` (ajeno a HIST-003, ya registrado como VAL-004 de
VALIDATION-003); esta iteración no lo toca y solo commitea este informe.

## Recomendaciones

- **Persona con Docker (DEP-001, DEP-002, DEP-003):** añadir al guion de E0 en la próxima ejecución
  `Measure-Command { docker compose build --no-cache }`, `Measure-Command { docker compose up -d --wait }`
  tras `down --remove-orphans` y `docker stats --no-stream app-house-backend-1`, con su salida cruda.
- **Persona con Docker (DEP-004):** volcar el contenido de `/actuator/health/readiness` en texto
  legible para dejar acreditado `{"status":"UP"}`.
- **Equipo / próxima historia (DEP-005):** añadir `.env` y `*.env` a `backend/.dockerignore` como
  defensa en profundidad; no pertenece al alcance aprobado de HIST-003 (SEC-003 de SECURITY-002).
- **Equipo:** sacar del árbol de trabajo la modificación ajena `docs/backlog/HIST-007.md` antes de
  Review (VAL-004 de VALIDATION-003).
- **Review:** registrar DEP-005 como observación heredada y valorar los hallazgos Medios de métricas
  no medidas; ninguno bloquea la operación ni el Quality Gate de DevOps.

## Resultado

**Resultado: Aprobado**

Motivo: se cumplen los cuatro criterios del Quality Gate de DevOps según la revisión estática y la
evidencia aportada por la persona:

- **Sin secretos** en imágenes, Compose, Dockerfile ni scripts (búsquedas `grep` ejecutadas; `.env`
  fuera de Git; `docker history` y `docker compose config` de E0 sin credenciales).
- **Existen health checks** por servicio: un único servicio `backend` con health check de readiness en
  `docker-compose.yml:14-19`, verificado `healthy` en E0.
- **Existe estrategia de recuperación**: `restart: unless-stopped`, sin volúmenes (backend sin
  estado), recuperación desde la imagen y reversión por etiqueta, documentada en
  `docs/operations/despliegue.md` §7 y confirmada la política en `docker compose config` de E0.
- **El entorno es reproducible**: `Dockerfile`, `.dockerignore`, `docker-compose.yml`, `.env.example`,
  `.gitattributes` y `.gitignore` versionados, con bases fijadas por tag exacto + digest (idénticos a
  E0), sin versiones flotantes y sin dependencias no declaradas; E0 reconstruye la imagen sobre
  artefactos idénticos a `HEAD` (`git diff 8d39fdd..HEAD` vacío para ellos) y verifica OSV
  (`No issues found`) y la dependencia empaquetada `springdoc 3.3.0`.

SonarQube está operativo y accesible (HTTP 200 `status: UP`; Quality Gate `OK`). Las métricas de
tiempo de build y de despliegue no se han medido (DEP-001 y DEP-002, Media) y se registran como
«no medido» con sus comandos exactos; el tamaño de imagen (`358 923 893` bytes) y los servicios
monitorizados (1) sí constan en E0. No hay hallazgos Críticos ni Altos abiertos.

Harness de retorno (si Rechazado): — (no procede). Entry Criteria cumplido: VALIDATION-003 (Aprobada)
y SECURITY-003 (Aprobado) sin bloqueos.
