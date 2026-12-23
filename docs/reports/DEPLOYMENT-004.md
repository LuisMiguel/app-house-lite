# DEPLOYMENT-004

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | DEPLOYMENT-004 |
| Loop | Feature |
| Fase | **Fase B — verificación y cierre** (DESIGN-004 §4 y ADR-006 parten DevOps en dos fases; la Fase A ya versionó `backend/.dockerignore` y abrió la PR) |
| Elemento de origen | HIST-004 — Endurecimiento de contexto Docker y trazabilidad de evidencia E0-bis (`docs/backlog/HIST-004.md`) |
| DESIGN | DESIGN-004 (iteración 1, aprobada el 2026-12-15) + ADR-006 |
| Pull Request / rama | PR #8 — https://github.com/LuisMiguel/app-house/pull/8 (`feature/hist-004-dockerignore-e0-bis` → `master`; `DESIGN-004.md:11`, `ADR-006.md:13`). Rama actual `feature/hist-004-dockerignore-e0-bis`, upstream `origin/feature/hist-004-dockerignore-e0-bis` (`git branch -vv`) |
| Commit revisado | `0bfdb8f` (`docs: Evidences HIST-004 normalizado`), HEAD de la rama y de su upstream |
| Commit declarado en E0 | `6f85ba7c262f9ad312d182a45877e443410ce22a` (`6f85ba7 feat: add deployment artifacts (HIST-004)`), `docs/evidence/E0-HIST-004.md:4-5` |
| Evidencia E1 | **No existe** `docs/evidence/E1-HIST-004.md` (`ls docs/evidence/` → `E0-HIST-002.md`, `E0-HIST-003.md`, `E0-HIST-004.md`, `E1-HIST-002.md`) |
| Iteración | 2 (de un máximo de 3) |
| Fecha | 2026-12-16 |

Entradas: DESIGN-004 (iteración 1, aprobada), ADR-006, VALIDATION-004 (iteración 1, **Aprobado**,
`VALIDATION-004.md:234`), SECURITY-004 (iteración 1, **Aprobado**, `SECURITY-004.md:247`) y la evidencia
aportada por la persona `docs/evidence/E0-HIST-004.md`. Entry Criteria de Fase B cumplido.

Alcance de esta ejecución: HIST-004 solo modifica `backend/.dockerignore` (añade `.env` y `*.env`) y
documentación/evidencia. `git diff --name-status master..HEAD` →
`M backend/.dockerignore`, `A docs/adr/ADR-006.md`, `A docs/design/DESIGN-004.md`,
`A docs/evidence/E0-HIST-004.md`, `M docs/operations/despliegue.md`, `A docs/reports/DEPLOYMENT-004.md`,
`A docs/reports/SECURITY-004.md`, `A docs/reports/VALIDATION-004.md`. `git diff --stat master..HEAD --
backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore
backend/pom.xml backend/src frontend` no muestra cambios en `Dockerfile`, Compose, `.env.example`,
`.gitattributes`, `.gitignore`, `pom.xml`, `src` ni `frontend` (`git diff --stat master..HEAD --
docker-compose.yml backend/Dockerfile .env.example` vacío). Este Harness **no crea ni modifica artefactos
de despliegue**: solo verifica y emite este informe.

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de DevOps |
|---|---|---|---|
| 1 | 2026-12-16 | Primera ejecución de DevOps Fase B para HIST-004: Fase A completada, PR #8 abierta, VALIDATION-004 y SECURITY-004 Aprobadas y `E0-HIST-004.md` versionada | **Aprobado**; DEP-001 a DEP-006 (3 Medias y 3 Bajas, no bloqueantes) |
| 2 | 2026-12-16 | Documentation sincronizó `docs/operations/despliegue.md` con HIST-004 (`5566738`, convalidado en `1128442`) y la persona normalizó y commiteó `E0-HIST-004.md` (`0bfdb8f`); ADR-006 pide valorar una segunda iteración de Fase B que cite la guía ya sincronizada. Re-verificación completa: la guía ya está sincronizada, el árbol está limpio y **no existe `docs/evidence/E1-HIST-004.md`** | **Rechazado**; DEP-001 a DEP-003 (Media, **excepción propuesta**: métricas sin E1), DEP-006 y DEP-007 (Baja); DEP-004 y DEP-005 cerrados |

Motivo del cambio de resultado respecto a la iteración 1 (registro honesto del criterio): la iteración 1
aceptó E0 como evidencia de métricas porque DESIGN-004 excluye las mediciones E1 y designa
`E0-HIST-004.md` para la trazabilidad (`DESIGN-004.md:215`). En esta iteración se aplica la regla de
Fase B de forma estricta —las métricas de operación solo pueden proceder de `E1-<ID>` y, si falta, se
registran «no medido» con hallazgo Media y el resultado es Rechazado— y la exclusión aprobada del
DESIGN se registra como **excepción propuesta**, no concedida por este informe.

## Comprobación de la evidencia aportada por la persona (E0-HIST-004)

`docs/evidence/E0-HIST-004.md` es **aportada por la persona** (regla 12 de `AGENTS.md`) y está
versionada (`git ls-files docs/evidence/E0-HIST-004.md`); la versión de `HEAD` incluye el encabezado
añadido en `0bfdb8f`. Este contenedor no tiene Docker ni `osv-scanner` (`command -v docker` y
`command -v osv-scanner` sin salida); los valores se citan literalmente de la versión de `HEAD`, sin
estimarlos ni completarlos.

| Comprobación | Comando / lectura | Resultado |
|---|---|---|
| Commit declarado en E0 | E0 (`HEAD`) líneas 4-5 (`$ git rev-parse HEAD`) | `6f85ba7c262f9ad312d182a45877e443410ce22a` |
| Commit revisado | `git rev-parse HEAD` | `0bfdb8f7976c4a97bddffaddc89f5791d6d270e3` |
| E0 es ancestro de HEAD | `git log --oneline master..HEAD` incluye `6f85ba7` antes de `f0d9595`, `5f755a7`, `cd6a781`, `34d5403`, `9a97fed`, `5566738`, `1128442` y `0bfdb8f` | Sí |
| Artefactos de despliegue sin cambios desde E0 | `git diff --stat 6f85ba7c262f9ad312d182a45877e443410ce22a..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/pom.xml backend/src frontend` | **vacío** (`git diff --quiet` exit 0) → evidencia válida para los artefactos evaluados |
| Diferencia total E0 → HEAD | `git diff --name-status 6f85ba7..HEAD` | Solo documentación/evidencia: `M docs/adr/ADR-006.md`, `M docs/design/DESIGN-004.md`, `A docs/evidence/E0-HIST-004.md`, `M docs/operations/despliegue.md`, `A docs/reports/DEPLOYMENT-004.md`, `A docs/reports/SECURITY-004.md`, `A docs/reports/VALIDATION-004.md` |
| Árbol de trabajo en la captura E0 | E0 (`HEAD`) líneas 7-8 (`$ git status --porcelain`) | `?? docs/evidence/E0-HIST-004.md` (solo el propio fichero de evidencia) |
| Build de la imagen runtime endurecida | E0 (`HEAD`) línea 11 `docker build --no-cache --target runtime -t app-house-backend:runtime-hardened ./backend`; líneas 6686 y 6736 `BUILD SUCCESS` | Build completado con el `Dockerfile` versionado (`AS build` en `backend/Dockerfile:9`, `AS runtime` en `backend/Dockerfile:23`) |
| Advertencia `FromAsCasing` | `grep -ic FromAsCasing docs/evidence/E0-HIST-004.md` | `0` |
| Metadatos de imagen runtime endurecida | E0 (`HEAD`) líneas 6762-6763 (`docker image inspect … --format "{{.Id}} {{.Size}}"`) | `sha256:3faae24039069bb54b978d9a71aeed1891b10fb1e08c891c6cbb8fd2c56ab172 358923777` |
| Escaneo OSV de la imagen runtime endurecida | E0 (`HEAD`) líneas 6766-6767 (`osv-scanner version: 2.7.1`), 6772 (`osv-scanner scan image app-house-backend:runtime-hardened`) y 6789 (`No issues found`) | Cumple el criterio duro de ADR-004 (0 críticas y 0 altas) |
| Evidencia E1 | `ls docs/evidence/` y `git ls-files docs/evidence/` | **No existe `E1-HIST-004.md`** → no hay commit medido por E1 que comparar y no hay métricas de operación medidas |

Conclusión: la evidencia E0 **es válida para los artefactos evaluados**; los artefactos de despliegue no
han cambiado desde el commit medido `6f85ba7`. La evidencia no contiene cronometraje de build ni de
despliegue, ni `docker stats`, ni versiones del motor Docker, y no existe E1 para HIST-004 (DEP-001 a
DEP-003).

Estado del repositorio: `git status --porcelain` sin salida; el cambio no versionado que registró
DEP-005 en la iteración 1 quedó commiteado en `0bfdb8f` (DEP-005 **cerrado**).

## Entorno revisado

| Servicio | Versión / imagen | Aplica |
|----------|------------------|--------|
| Docker | **No medido.** E0 no incluye `docker version` y este contenedor no tiene Docker (`command -v docker` sin salida). Comando: `docker version` (DEP-003) | Sí |
| Docker Compose | **No medido.** E0 no incluye `docker compose version`. Comando: `docker compose version` (DEP-003) | Sí |
| PostgreSQL | No aplica: excluido en DESIGN-004 «Alcance > Excluido» (`DESIGN-004.md:94`) | No |
| Redis (solo si el diseño lo incluye) | No aplica: excluido en DESIGN-004 «Alcance > Excluido» (`DESIGN-004.md:94`) | No |
| SonarQube | `9.9.8.100196`; `GET http://sonarqube:9000/api/system/status` → HTTP 200 `{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}`; Quality Gate del proyecto `app-house-backend` → `status: OK` (`GET /api/qualitygates/project_status?projectKey=app-house-backend`), medido en esta iteración | Sí (herramienta de métricas) |
| Imagen runtime endurecida (E0) | `app-house-backend:runtime-hardened`; Id `sha256:3faae24039069bb54b978d9a71aeed1891b10fb1e08c891c6cbb8fd2c56ab172`; tamaño `358923777` bytes (E0, aportado por la persona, `docs/evidence/E0-HIST-004.md:6762-6763`) | Sí (verificación) |

## Reproducibilidad

**Sí, el entorno se reconstruye desde los ficheros versionados**, con el matiz ya aprobado de la
reproducibilidad «por digest registrado».

Artefactos versionados (todos en `HEAD`; `git ls-files --eol` → `i/lf w/lf` en los seis):

| Artefacto | Contenido comprobado | Evidencia |
|---|---|---|
| `backend/Dockerfile` | Multi-stage. Build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…78320` (línea 9); runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…4af474` (línea 23); `AS build`/`AS runtime` en mayúsculas; `apk upgrade --no-cache`, grupo y usuario `app` UID/GID `10001` (líneas 27-30); `USER 10001:10001` (línea 37); `EXPOSE 8080` (línea 39); `ENTRYPOINT` exec (`java -XX:MaxRAMPercentage=75.0 -jar /app/app.jar`, línea 42). Sin `latest` ni etiquetas de familia | `backend/Dockerfile:9,23,27-30,37,39,42`; sin cambios en HIST-004 |
| `backend/.dockerignore` | Contexto mínimo (líneas 1-10: `target/`, `.mvn/`, logs, IDE) y, añadido por HIST-004, comentario + reglas `.env` y `*.env` (líneas 12-14) | `backend/.dockerignore:1-14`; LF (`i/lf w/lf`, `attr/text eol=lf`) |
| `docker-compose.yml` | Servicio único `backend`, imagen con etiqueta fija `${APP_IMAGE_TAG:-0.1.0}` (línea 5), contexto `./backend` (líneas 6-8), publicación `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (línea 10), variables por entorno (líneas 11-13), health check de readiness (líneas 14-19), `restart: unless-stopped` (línea 20), límites y endurecimiento (líneas 21-29), rotación de logs (líneas 30-34) | `docker-compose.yml:1-34`; sin cambios en HIST-004 |
| `.env.example` | Solo variables no sensibles con valores por defecto (`APP_BIND_ADDR=127.0.0.1`, `APP_HOST_PORT=8082`, `APP_IMAGE_TAG=0.1.0`, `JAVA_TOOL_OPTIONS=`) | `.env.example:9,13,16,20`; sin cambios en HIST-004 |
| `.gitattributes` | EOL `LF` para `Dockerfile`, `*.dockerignore`, `*.yml`, `*.yaml`, `.env.example` | `.gitattributes:2-6` |
| `.gitignore` | `.env` excluido (además de `backend/target`) | `.gitignore:1,4` |

Comprobaciones ejecutadas en esta iteración:

| Comprobación | Comando | Resultado |
|---|---|---|
| EOL efectivo | `git ls-files --eol backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` | `i/lf w/lf` en los seis; `attr/text eol=lf` en `Dockerfile`, `.dockerignore`, `.yml` y `.env.example` |
| Artefactos de despliegue sin cambios desde E0 | `git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` | vacío (`git diff --quiet` exit 0) |
| Artefactos del cambio sin cambios desde E0 | `git diff --stat 6f85ba7..HEAD -- backend/pom.xml backend/src frontend` | vacío |
| Artefactos de despliegue sin cambios respecto a `master` | `git diff --stat master..HEAD -- docker-compose.yml backend/Dockerfile .env.example` | vacío |
| Reconstrucción de la imagen runtime endurecida | E0 (`HEAD`), aportado por la persona: `docker build --no-cache --target runtime -t app-house-backend:runtime-hardened ./backend` | `BUILD SUCCESS` en Maven (líneas 6686 y 6736); imagen exportada `app-house-backend:runtime-hardened`; sin `FromAsCasing` |
| Sin cambios en la aplicación | `git diff --name-status master..HEAD -- backend/src backend/pom.xml frontend` | vacío |

**Matiz 1 — reproducibilidad «por digest registrado», no bit a bit.** `RUN apk upgrade --no-cache`
(`backend/Dockerfile:27`) hace que la imagen dependa del estado del repositorio Alpine en el momento del
build; es una decisión aprobada (ADR-004, RSK-017) documentada en `docs/operations/despliegue.md` §8.
E0 registra el commit `6f85ba7`, el Id `sha256:3faae240…c56ab172` y el tamaño `358923777` bytes.

**Matiz 2 — evidencia E0, no E1.** DESIGN-004 excluye «Nuevas mediciones E1 de build, despliegue,
tamaño final, consumo de recursos o versiones del motor Docker (HIST-005)» (`DESIGN-004.md:92-93`) y
designa `E0-HIST-004.md` para la trazabilidad de DevOps Fase B (`DESIGN-004.md:215`). E0 acredita build
de la imagen runtime endurecida, Id/tamaño y OSV; **no** incluye despliegue (`docker compose up`),
cronometraje, `docker stats` ni versiones del motor (DEP-001 a DEP-003), y no existe `E1-HIST-004.md`.

**Matiz 3 — guía operativa ya sincronizada (DEP-004 cerrado).** `docs/operations/despliegue.md` §8.1
(líneas 306-345) transcribe **literalmente** el guion de DESIGN-004 §2 y sus cuatro criterios de
validez; §8 cita el Id `sha256:3faae240…` y el tamaño `358923777` bytes de E0-HIST-004 (líneas 292-295)
y la tabla de §8 los reproduce (línea 372); §10 documenta la exclusión de `.env`/`*.env` (línea 397) y el
estado de SEC-003, VAL-006/SEC-002 y DEP-001 a DEP-006 (líneas 405-425); §11 añade DESIGN-004, ADR-006,
E0-HIST-004 y los informes (líneas 435-438); el historial registra la actualización del 2026-12-16
(línea 451).

## Observabilidad

| Control | Resultado |
|---|---|
| Logs | **Sí.** Salida por stdout con driver `json-file` y rotación `max-size: 10m` × `max-file: 3` (`docker-compose.yml:30-34`); raíz `read_only: true` (`docker-compose.yml:23`), sin ficheros de log dentro del contenedor |
| Métricas | **No hay endpoint de métricas de runtime.** Actuator expone solo `health,info` (`backend/src/main/resources/application.yml:8-12`); no cambia en HIST-004. No es requisito de HIST-004 |
| Health Checks (por servicio) | **Sí.** Un único servicio (`backend`) con health check de readiness: `wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness \|\| exit 1`, `interval 10s`, `timeout 3s`, `retries 5`, `start_period 60s` (`docker-compose.yml:14-19`). El `Dockerfile` no declara `HEALTHCHECK` para evitar definiciones divergentes (`backend/Dockerfile:41`) |
| Estado observado en E0 | E0 no arranca el contenedor (solo construye la imagen runtime endurecida y la escanea con OSV); el estado `healthy` no se re-mide en esta historia. La política y el health check no cambian respecto a HIST-002/HIST-003, donde E1 acreditó `Up … (healthy)` |

## Seguridad operativa

| Control | Resultado |
|---|---|
| Secrets (imágenes, Compose, scripts) | **Ninguno.** `grep -InE 'password\|passwd\|secret\|token\|api[_-]?key\|credential\|private[_-]?key'` sobre `backend/.dockerignore`, `backend/Dockerfile`, `docker-compose.yml`, `.env.example`, `.gitignore` y `.gitattributes`: única coincidencia, el comentario de `.env.example:3` («no contiene secretos»), sin valores. `grep -nE '^(ARG\|ENV)' backend/Dockerfile` sin salida; `grep -nEi 'password\|passwd\|secret\|api[_-]?key\|credential' docs/evidence/E0-HIST-004.md` sin coincidencias |
| `.env` fuera de Git | `.gitignore:4` excluye `.env`; `git ls-files \| grep -E '(^\|/)\.env'` → solo `.env.example`; `find backend -maxdepth 2 \( -name '.env' -o -name '*.env' \)` sin salida; `.env.example` no contiene valores reales |
| Variables | Por entorno con valores por defecto: `SERVER_PORT: "8080"` y `JAVA_TOOL_OPTIONS` (`docker-compose.yml:11-13`); `${APP_BIND_ADDR:-127.0.0.1}`, `${APP_HOST_PORT:-8082}`, `${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5,10`). Sin variables nuevas en HIST-004 |
| Exposición de red | Un único puerto publicado, atado a `127.0.0.1` por defecto (`docker-compose.yml:10`); sin cambios en HIST-004 |
| Usuario y capacidades | Usuario `10001` sin shell (`backend/Dockerfile:29-30,37`); `cap_drop: ALL`, `no-new-privileges:true` (`docker-compose.yml:26-29`); sin cambios en HIST-004 |
| Sistema de ficheros y recursos | `read_only: true`, `tmpfs /tmp:rw,noexec,nosuid,size=64m`, `mem_limit: 512m`, `pids_limit: 256` (`docker-compose.yml:21-25`); sin cambios en HIST-004 |
| Versiones fijadas | Tag exacto + digest en ambas bases (`backend/Dockerfile:9,23`), idénticos a los citados por E0 durante el build; etiqueta de aplicación `0.1.0`, nunca `latest` (`docker-compose.yml:5`) |
| `.dockerignore` | **Endurecido por HIST-004**: `backend/.dockerignore:12-14` excluye `.env` y `*.env` del contexto de build (defensa en profundidad, CA1). Conserva las 10 reglas previas (líneas 1-10) y LF. No altera el contenido de la imagen ni el comportamiento en ejecución |

## Recuperación ante fallos

| Aspecto | Implementación | Evidencia |
|---|---|---|
| Reinicio del proceso | `restart: unless-stopped`: Docker reinicia ante fallo del proceso y al arrancar el demonio/host; no resucita paradas manuales | `docker-compose.yml:20` |
| Dependencias | Un único servicio (`backend`); no hay `depends_on` que declarar (sin base de datos ni Redis por alcance) | `docker-compose.yml:1-34` |
| Fallo de salud | Contenedor `unhealthy` visible en `docker compose ps`/`inspect`; Compose no lo reinicia por salud | `docker-compose.yml:14-19` |
| Persistencia | Ninguna: el backend no tiene estado; no se declaran volúmenes | `docker-compose.yml:1-34` |
| Recuperación tras caída del host | `docker compose up -d --wait` reconstruye desde la imagen; sin datos que restaurar | `docs/operations/despliegue.md` §7 |
| Reversión | Fijar `APP_IMAGE_TAG` anterior y `docker compose up -d --wait`; sin migraciones | `docker-compose.yml:5`; `docs/operations/despliegue.md` §7 |
| Pérdida de logs | Acotada por rotación `10m × 3`; logs locales no persistentes | `docker-compose.yml:30-34` |

La estrategia está documentada (`docs/operations/despliegue.md` §7 y §10) y su política efectiva no
cambia en HIST-004 (`docker-compose.yml` idéntico al de HIST-003). La demostración en ejecución del
reinicio automático no se ha re-medido en esta historia y no se inventa evidencia; E0 no cubre arranque
ni reinicio.

## Herramienta de métricas

**SonarQube operativa y accesible para Validation.** Medido en esta iteración:

```text
GET http://sonarqube:9000/api/system/status
HTTP 200
{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}

GET http://sonarqube:9000/api/qualitygates/project_status?projectKey=app-house-backend
status: OK
```

## Rendimiento

Observaciones **estáticas** (no se estiman tiempos ni tamaños; las cifras que aparecen son de E0):

- **Multi-stage**: la imagen final solo contiene el JRE, el jar (`COPY --from=build …`,
  `backend/Dockerfile:35`) y el resultado del `apk upgrade` (`backend/Dockerfile:27-30`); no incluye
  Maven, JDK completo, código fuente ni caché de Maven. Tamaño de la imagen runtime endurecida medido en
  E0: **358 923 777 bytes** (`docs/evidence/E0-HIST-004.md:6762-6763`).
- **Caché de build**: `RUN --mount=type=cache,target=/root/.m2` para `dependency:go-offline` y `package`
  (`backend/Dockerfile:15-20`); E0 usa `--no-cache` (build limpio) y muestra reutilización de metadatos
  (`CACHED`) en el log.
- **Contexto de build**: `backend/.dockerignore` excluye `target/`, `.mvn/`, logs, IDE y ahora `.env` y
  `*.env` (`backend/.dockerignore:1-14`), reduciendo el riesgo de incluir ficheros locales en la imagen.
- **Memoria de la JVM**: `-XX:MaxRAMPercentage=75.0` (`backend/Dockerfile:42`) sobre `mem_limit: 512m`
  (`docker-compose.yml:21`). **Consumo real de CPU/memoria no medido**; comando:
  `docker stats --no-stream app-house-backend-1` (DEP-003).
- **Rotación de logs**: acota el crecimiento en disco (`10m × 3`, `docker-compose.yml:30-34`).

## Métricas

Ningún valor es una estimación. **No existe `docs/evidence/E1-HIST-004.md`**, por lo que ninguna métrica
de operación procede de E1; los datos de imagen y OSV proceden de `docs/evidence/E0-HIST-004.md`,
**aportada por la persona** (Docker Desktop en Windows, commit `6f85ba7`, artefactos evaluados idénticos
a `HEAD`).

| Métrica | Valor |
|---------|-------|
| Tiempo de build (`docker build --no-cache --target runtime … ./backend`) | **No medido** (DEP-001). E0 captura la salida cruda del build (`docs/evidence/E0-HIST-004.md:11-6757`) sin cronometraje total. Comando: `Measure-Command { docker build --no-cache --target runtime -t app-house-backend:runtime-hardened ./backend }` (PowerShell) o `time docker build --no-cache --target runtime -t app-house-backend:runtime-hardened ./backend` |
| Tiempo de despliegue | **No medido** (DEP-002). E0 no incluye arranque de contenedor ni espera a `healthy`. Comando: `docker compose down --remove-orphans; Measure-Command { docker compose up -d --wait }` (PowerShell) o `time docker compose up -d --wait` tras el `down` |
| Tamaño de imagen | **358 923 777 bytes** (imagen runtime endurecida `app-house-backend:runtime-hardened`, Id `sha256:3faae24039069bb54b978d9a71aeed1891b10fb1e08c891c6cbb8fd2c56ab172`) — E0, aportado por la persona, `docs/evidence/E0-HIST-004.md:6762-6763` |
| Servicios monitorizados | **1** (`backend`), con health check de readiness (`docker-compose.yml:14-19`); sin endpoint de métricas de aplicación |
| OSV de la imagen runtime endurecida | `No issues found` (`osv-scanner 2.7.1`; E0, aportado por la persona, `docs/evidence/E0-HIST-004.md:6766-6767,6772,6789`) |
| Consumo de CPU/memoria en ejecución | **No medido** (DEP-003). Comando: `docker stats --no-stream app-house-backend-1` |
| Versiones de Docker / Compose | **No medido** (DEP-003). Comandos: `docker version`, `docker compose version` |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| DEP-001 | Media | **Tiempo de build no medido.** No existe `E1-HIST-004.md` y E0 (`docs/evidence/E0-HIST-004.md:11-6757`) incluye la salida cruda del build sin cronometraje total. No afecta al Quality Gate (la imagen se construye y se verifica), pero la métrica de operación queda sin valor. Comando: `Measure-Command { docker build --no-cache --target runtime -t app-house-backend:runtime-hardened ./backend }` (PowerShell) o `time docker build --no-cache --target runtime -t app-house-backend:runtime-hardened ./backend` | **Excepción propuesta** (motivo: DESIGN-004 excluye las mediciones E1 de este alcance, `DESIGN-004.md:92-93`, y las difiere a HIST-005; la excepción no la concede este informe, la aprueba la persona responsable en Review) |
| DEP-002 | Media | **Tiempo de despliegue no medido.** No existe E1 y E0 no arranca el contenedor ni cronometra `docker compose down --remove-orphans` + `docker compose up -d --wait` hasta `healthy`. Comando: `docker compose down --remove-orphans; Measure-Command { docker compose up -d --wait }` (PowerShell) o `time docker compose up -d --wait` tras el `down` | **Excepción propuesta** (mismo motivo: mediciones E1 excluidas por DESIGN-004, `DESIGN-004.md:92-93`, HIST-005) |
| DEP-003 | Media | **Versiones del motor y consumo de recursos no medidos.** No existe E1 ni E0 incluye `docker version`, `docker compose version` ni `docker stats`; no se acredita que `mem_limit: 512m` y `pids_limit: 256` sean suficientes bajo carga. Comandos: `docker version`; `docker compose version`; `docker stats --no-stream app-house-backend-1` | **Excepción propuesta** (mismo motivo: mediciones E1 excluidas por DESIGN-004, `DESIGN-004.md:92-93`, HIST-005) |
| DEP-004 | Media | **Guía operativa sin sincronizar con HIST-004.** `docs/operations/despliegue.md` citaba la E0-bis anterior (`sha256:fa6ea92c…`, `358751685` bytes), no recogía el guion E0-bis estandarizado ni las reglas `.env`/`*.env` y mantenía abiertas SEC-003 y VAL-006/SEC-002 | **Cerrado** en esta iteración: §8.1 (líneas 306-345) transcribe literalmente el guion de DESIGN-004 §2 con los cuatro criterios de validez; §8 registra el Id `sha256:3faae240…` y `358923777` bytes (líneas 292-295, 372); §10 documenta `.env`/`*.env` y el estado de SEC-003, VAL-006/SEC-002 y DEP-001 a DEP-006 (líneas 397, 405-425); §11 e historial actualizados (líneas 435-438, 451) |
| DEP-005 | Baja | **Cambio no versionado en el árbol de trabajo.** La iteración 1 detectó ` M docs/evidence/E0-HIST-004.md` | **Cerrado**: el cambio quedó commiteado en `0bfdb8f` (`docs: Evidences HIST-004 normalizado`, 1 fichero, 2 líneas añadidas) y `git status --porcelain` está vacío |
| DEP-006 | Baja | **Calidad de forma de la evidencia E0.** E0 (`HEAD`) no incluye encabezado de fecha explícito (coincide con VAL-002), arrastra el registro `NativeCommandError` de PowerShell en la cabecera del build (el build termina en `BUILD SUCCESS`, líneas 6686 y 6736), registra el propio fichero como `?? docs/evidence/E0-HIST-004.md` (línea 8) y conserva CRLF/espacios finales (`git ls-files --eol` → `w/crlf`; `git diff --check master..HEAD` reporta `trailing whitespace` solo en este fichero; VAL-003). No altera ningún resultado ni CA; remedio: añadir fecha y evitar ruido de formato en futuras capturas | **Abierto** (Baja) |
| DEP-007 | Baja | **Desincronización menor de la guía con el estado de la evidencia.** `docs/operations/despliegue.md:415-419` registra DEP-005/DEP-006 como «Abiertos» y pide «commitear o descartar el cambio» de `E0-HIST-004.md`, pero ese cambio ya está commiteado en `0bfdb8f` y el árbol está limpio (DEP-005 cerrado). Solo afecta a la descripción documental; corresponde a Documentation | **Abierto** (Baja, fuera de DevOps; Documentation) |

No hay hallazgos Críticos ni Altos. Los cuatro criterios de bloqueo del Quality Gate de DevOps se
cumplen (sin secretos, health checks, estrategia de recuperación y entorno reproducible); el resultado
es Rechazado por la ausencia de evidencia E1 para las métricas de operación (DEP-001 a DEP-003, Media),
cuya excepción queda **propuesta** y pendiente de aprobación humana.

### Hallazgos heredados (estado en esta iteración)

| Hallazgo heredado | Origen | Estado tras esta verificación |
|---|---|---|
| DEP-005 (Baja): `backend/.dockerignore` no excluye `.env`/`*.env` | DEPLOYMENT-002 | **Cerrado**: `backend/.dockerignore:12-14` incluye comentario y reglas `.env` y `*.env`; `find backend -maxdepth 2 \( -name '.env' -o -name '*.env' \)` sin salida; `git ls-files \| grep -E '(^\|/)\.env'` solo `.env.example` |
| DEP-006 (Baja): E0-bis sin commit del repositorio y con `FromAsCasing` sobre revisión intermedia | DEPLOYMENT-002 | **Cerrado**: `docs/evidence/E0-HIST-004.md:4-5` declara `git rev-parse HEAD` = `6f85ba7…`; `git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` vacío; `grep -ic FromAsCasing` = 0; el `Dockerfile` versionado usa `AS build` (línea 9) y `AS runtime` (línea 23); build `BUILD SUCCESS` y `No issues found` |
| DEP-002 (Media): rama sin publicar y sin PR | DEPLOYMENT-002 | **No aplica a esta rama / resuelto para HIST-004**: la rama tiene upstream (`git branch -vv`) y DESIGN-004/ADR-006 citan la PR #8 (`DESIGN-004.md:11`, `ADR-006.md:13`) |
| DEP-001, DEP-003, DEP-004, DEP-007, DEP-008 de DEPLOYMENT-002 | DEPLOYMENT-002 | **Abiertos en DEPLOYMENT-002, fuera del alcance de HIST-004** (versiones del motor, consumo de recursos, `RepoDigest`, reproducibilidad no bit a bit ya aprobada y log de sondas; HIST-005 y decisiones aprobadas). HIST-004 no los cierra ni los reabre |
| VAL-001 (Media): no existe PR y la rama no está publicada | VALIDATION-004 | **Resuelto a efectos de operación**: la rama está publicada con upstream y la PR #8 figura en DESIGN-004/ADR-006 (sincronización `34d5403`); no es un hallazgo de DevOps |
| VAL-002 y VAL-003 (Baja): encabezado de fecha ausente y ruido de formato de E0 | VALIDATION-004 | **Siguen abiertos** como observaciones de calidad de evidencia; se corresponden con DEP-006 y no afectan a CA1-CA3 ni al Quality Gate |
| SEC-001 (Baja): dependencias del BOM con parches posteriores sin vulnerabilidad conocida | SECURITY-004 | **Abierto fuera del alcance de HIST-004**; no cambia versiones ni artefactos de despliegue |

## Recomendaciones

- **Persona responsable / Architecture (DEP-001 a DEP-003, Media, excepción propuesta):** resolver la
  falta de evidencia E1 de HIST-004. Opciones: (a) aprobar en Review la excepción propuesta y mantener
  las mediciones en HIST-005, o (b) devolver el alcance a Architecture para incorporar
  `docs/evidence/E1-HIST-004.md` (build, despliegue, `docker stats`, `docker version`) antes de cerrar.
  No requiere cambios en los artefactos de despliegue.
- **Persona con Docker:** si se opta por (b), ejecutar y pegar la salida cruda de:
  `Measure-Command { docker build --no-cache --target runtime -t app-house-backend:runtime-hardened ./backend }`,
  `docker compose down --remove-orphans; Measure-Command { docker compose up -d --wait }`,
  `docker version`, `docker compose version` y `docker stats --no-stream app-house-backend-1`.
- **Documentation (DEP-007):** actualizar `docs/operations/despliegue.md:415-419` para reflejar que el
  cambio de `E0-HIST-004.md` ya está commiteado (`0bfdb8f`) y que DEP-005 está cerrado.
- **Persona (DEP-006):** en futuras evidencias añadir encabezado con fecha y evitar espacios finales o
  CRLF; no es bloqueante.
- **Review:** valorar la excepción propuesta de DEP-001 a DEP-003 y los hallazgos Bajos restantes; los
  cuatro criterios del Quality Gate de DevOps están cubiertos por la revisión estática y por E0.

## Resultado

**Resultado: Rechazado**

Motivo: el Quality Gate material de DevOps se cumple —sin secretos en imágenes, Compose, Dockerfile,
`.dockerignore` ni scripts; health check de readiness del único servicio (`docker-compose.yml:14-19`);
estrategia de recuperación (`restart: unless-stopped`, sin estado ni volúmenes, reversión por etiqueta,
documentada en `docs/operations/despliegue.md` §7) y entorno reproducible (bases fijadas por tag exacto +
digest, `backend/Dockerfile:9,23`; E0 reconstruye la imagen sobre artefactos idénticos a `HEAD`)—, pero
**no existe `docs/evidence/E1-HIST-004.md`**, de modo que las métricas de operación exigidas al Harness
(tiempo de build, tiempo de despliegue, versiones del motor y consumo de recursos) no están medidas y se
registran «no medido» como hallazgos Media (DEP-001 a DEP-003). DESIGN-004 excluye expresamente las
mediciones E1 de este alcance y las difiere a HIST-005 (`DESIGN-004.md:92-93`), por lo que esos tres
hallazgos quedan en estado **excepción propuesta**: este informe no concede la excepción; la aprueba una
persona responsable en Review.

Se cierran DEP-004 (guía operativa ya sincronizada: §8.1 con el guion literal de DESIGN-004 §2, §8, §10,
§11 e historial del 2026-12-16) y DEP-005 (evidencia commiteada en `0bfdb8f`, árbol limpio). Permanecen
abiertos DEP-006 (Baja, forma de la evidencia) y DEP-007 (Baja, desincronización menor de la guía;
Documentation). No hay hallazgos Críticos ni Altos. Entry Criteria de Fase B cumplido: VALIDATION-004 y
SECURITY-004 (ambos Aprobados, iteración 1). Esta es la iteración 2 de 3.

Harness de retorno: **Architecture** (alcance de la evidencia E1 de HIST-004: incorporarla o mantener la
exclusión aprobada para que la persona responsable convalide la excepción en Review).
