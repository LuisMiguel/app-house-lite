# DEPLOYMENT-005

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | DEPLOYMENT-005 |
| Loop | Feature |
| Fase | Fase única (DESIGN-005 §4: no hay artefacto Docker/Compose/script que crear; DevOps se ejecuta en su posición estándar tras Documentation) |
| Elemento de origen | HIST-005 — Completitud y observabilidad de evidencias de despliegue (E1) y consumo de recursos (`docs/backlog/HIST-005.md`) |
| DESIGN | DESIGN-005 (iteración 1, aprobada el 2026-12-16; sincronizada por Documentation el 2026-12-17 sin cambiar decisiones) |
| Pull Request / rama | PR **#9** según VALIDATION-005 y SECURITY-005 (`open` contra `master`); rama actual `feature/hist-005-e1-observability`, upstream `origin/feature/hist-005-e1-observability` (`git branch -vv`; `git rev-parse HEAD` = `602bdea32fc6320a41a1deb0548f18b43f957b3b`) |
| Commit revisado | `602bdea32fc6320a41a1deb0548f18b43f957b3b` (`602bdea docs: sync operations guide and designs for HIST-005`) |
| Commit declarado en E1 | `d2502de7eccd97323868f08bf473f2832a42b7a2` (`git rev-parse d2502de`), `docs/evidence/E1-HIST-002.md:5` (evidencia para HIST-005; DESIGN-005 §1–2 y RSK-060 deciden sustituir `E1-HIST-002.md`, no existe `E1-HIST-005.md`) |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-17 |

Entradas: DESIGN-005 (iteración 1, aprobada el 2026-12-16), DESIGN-001, VALIDATION-005
(iteración 1, **Aprobado**, `VALIDATION-005.md:252`) y SECURITY-005 (iteración 1, **Aprobado**,
`SECURITY-005.md:255`), ambos sin bloqueos. Entry Criteria cumplido.

Alcance de HIST-005: solo `docs/` (`git diff --name-status master..HEAD` → `M docs/design/DESIGN-002.md`,
`A docs/design/DESIGN-005.md`, `M docs/evidence/E1-HIST-002.md`, `M docs/operations/despliegue.md`,
`A docs/reports/SECURITY-005.md`, `A docs/reports/VALIDATION-005.md`). No cambian código ni artefactos
de despliegue: `git diff --stat master..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml
.env.example .gitattributes .gitignore backend/src backend/pom.xml frontend` **vacío**. Este Harness no
crea ni modifica artefactos de despliegue: solo verifica y emite este informe.

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de DevOps |
|---|---|---|---|
| 1 | 2026-12-17 | Primera ejecución de DevOps (fase única) para HIST-005: valida con `docs/evidence/E1-HIST-002.md` tras VALIDATION-005 y SECURITY-005 Aprobados y Documentation sincronizado (`602bdea`) | **Aprobado**: entorno reproducible (bases fijadas por tag + digest; E1 válida para los artefactos de HEAD), health checks y log de sondas contemporáneo, estrategia de recuperación, sin secretos; métricas de operación (build, despliegue, tamaño, consumo, versiones del motor) medidas en E1; sin hallazgos Críticos, Altos, Medios ni Bajos nuevos |

## Comprobación de la evidencia aportada por la persona (E1-HIST-002)

`docs/evidence/E1-HIST-002.md` está versionado en la rama y es **aportado por la persona** (regla 12 de
`AGENTS.md`; ejecución limpia en Windows con Docker Desktop). Este contenedor no tiene Docker ni
`osv-scanner` (`command -v docker` y `command -v osv-scanner` sin salida, `rc=1`), por lo que sus
valores se citan literalmente y no se reproducen, completan ni estiman.

| Comprobación | Comando / lectura | Resultado |
|---|---|---|
| Commit declarado en E1 | `docs/evidence/E1-HIST-002.md:5` (único `git rev-parse HEAD`) | `d2502de7eccd97323868f08bf473f2832a42b7a2` = `git rev-parse d2502de` |
| Diferencia E1 → HEAD en artefactos evaluados | `git diff --stat d2502de..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/pom.xml backend/src frontend` | **vacío** (`rc=0`) → la evidencia **es válida** para los artefactos evaluados |
| Diferencia total E1 → HEAD | `git diff --name-status d2502de..HEAD` | Solo `docs/`: `M docs/design/DESIGN-002.md`, `M docs/design/DESIGN-005.md`, `M docs/evidence/E1-HIST-002.md`, `M docs/operations/despliegue.md`, `A docs/reports/SECURITY-005.md`, `A docs/reports/VALIDATION-005.md` (criterio de validez 2 de DESIGN-005 §2) |
| Árbol versionado | `git status --porcelain` | sin salida (limpio) |
| Arranque de la evidencia | `docs/evidence/E1-HIST-002.md:6-7` | `?? run-E1.ps1` (guion auxiliar declarado «local, no versionado» en DESIGN-005 §1; VAL-004) y `Test-Path .env` → `False` |
| Versiones del motor (CA1) | `docs/evidence/E1-HIST-002.md:8-35` | Docker 29.8.1 cliente y servidor (Docker Desktop 4.93.0); Docker Compose v5.5.1 |
| Metadatos de imagen (CA2) | `docs/evidence/E1-HIST-002.md:82-86` | `Id` `sha256:96526e50ae4e0d26a5cd47705515378d6c9e1066064dce4fbad2846cd4b6b142`; `RepoDigests` `["app-house-backend@sha256:96526e50…4b6b142"]`; `Size` `358923914` B; `docker images` → `359MB` |
| Despliegue y sondas (CA3) | `docs/evidence/E1-HIST-002.md:94,97,100` | `12,7169887 s`; `.State.Health` con `"Status":"healthy"`, `FailingStreak:0`, transición `ExitCode 1` (`End` 12:53:03.075) → `ExitCode 0` (`End` 12:53:08.301) frente a `StartedAt` 12:52:57.760 (10,54 s) |
| Recursos y OOM (CA4) | `docs/evidence/E1-HIST-002.md:104,109-111,134,135-141` | Arranque 139,6 MiB / 512 MiB, 18 PIDs; bajo petición 167,4 MiB / 512 MiB, 29 PIDs, `OK=1384/1485/1523/1560 ERR=0`; `unless-stopped 0 false running healthy`; `536870912 256`; `OOMKilled false` y `RestartCount 0` |
| Endurecimiento | `docs/evidence/E1-HIST-002.md:145-147` | `uid=10001(app)`; `/tmp` escribible (`tmp-ok`); `/app/probe` → `Read-only file system` |
| OSV de la imagen final | `docs/evidence/E1-HIST-002.md:215,221,235` | `osv-scanner 2.7.1` → `No issues found` |
| Forma de la evidencia | `grep -c '^```'` → `0`; `grep -n '^#'` → títulos `0`–`7` y `3.1`, `3.2` | No incluye bloques de código y los encabezados de los pasos 4–7 quedan desplazados respecto al contenido; ya registrado como **VAL-002 (Media)** de VALIDATION-005 y no se duplica como hallazgo DEP. Los datos de operación son legibles e íntegros |

La evidencia fue normalizada en `b1ff6cc` y `53ffc2d` después de SECURITY-005 (`f5c6298`), solo en
`docs/` y solo en título/encabezados; los valores numéricos no cambian y los artefactos evaluados son
idénticos a los del commit declarado (`git diff --stat d2502de..HEAD -- <artefactos evaluados>` vacío).
Documentation no editó la evidencia (regla 12 de `AGENTS.md`).

## Entorno revisado

| Servicio | Versión / imagen | Aplica |
|----------|------------------|--------|
| Docker | 29.8.1 cliente y servidor; Docker Desktop 4.93.0 (E1, aportado por la persona, `docs/evidence/E1-HIST-002.md:8-34`) | Sí |
| Docker Compose | v5.5.1 (E1, aportado por la persona, `docs/evidence/E1-HIST-002.md:35`) | Sí |
| PostgreSQL | No aplica: excluido en DESIGN-005 «Alcance > Excluido» (`DESIGN-005.md:85-96`; sin base de datos ni persistencia) | No |
| Redis (solo si el diseño lo incluye) | No aplica: excluido en DESIGN-005 «Alcance > Excluido» (`DESIGN-005.md:85-96`) | No |
| SonarQube | `9.9.8.100196`; `curl -s http://sonarqube:9000/api/system/status` → `{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}`, medido en esta iteración | Sí (herramienta de métricas) |
| Imagen final (E1) | `app-house-backend:0.1.0`; `Id` `sha256:96526e50…4b6b142`; tamaño `358923914` B (E1, aportado por la persona, `docs/evidence/E1-HIST-002.md:82-85`) | Sí (verificación) |

## Reproducibilidad

**Sí, el entorno se reconstruye desde los ficheros versionados**, con el matiz aprobado de
reproducibilidad «por digest registrado» (RSK-017 / ADR-004, DEP-007 heredado).

| Artefacto | Contenido comprobado | Evidencia |
|---|---|---|
| `backend/Dockerfile` | Multi-stage. Build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…8278320` (`:9`); runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…5baf474` (`:23`); `apk upgrade --no-cache`, usuario `app` UID/GID `10001` (`:27-30`); `USER 10001:10001` (`:37`); `EXPOSE 8080` (`:39`); `ENTRYPOINT` exec con `-XX:MaxRAMPercentage=75.0` (`:42`). Sin `latest` ni etiquetas de familia; sin `ARG`/`ENV` (`grep -nE '^(ARG\|ENV)' backend/Dockerfile` sin salida, `rc=1`) | `backend/Dockerfile:1-42`; sin cambios en HIST-005 |
| `backend/.dockerignore` | Contexto mínimo (`:1-10`) y exclusión de `.env` y `*.env` (`:12-14`) | `backend/.dockerignore:1-14`; sin cambios en HIST-005 |
| `docker-compose.yml` | Servicio único `backend`; imagen con etiqueta fija `${APP_IMAGE_TAG:-0.1.0}` (`:5`); contexto `./backend` (`:6-8`); publicación `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (`:10`); variables por entorno (`:11-13`); health check de readiness (`:14-19`); `restart: unless-stopped` (`:20`); `mem_limit: 512m`, `pids_limit: 256`, `read_only: true`, `tmpfs`, `cap_drop: ALL`, `no-new-privileges:true` (`:21-29`); rotación de logs (`:30-34`) | `docker-compose.yml:1-34`; sin cambios en HIST-005 |
| `.env.example` | Solo variables no sensibles con valores por defecto (`APP_BIND_ADDR=127.0.0.1`, `APP_HOST_PORT=8082`, `APP_IMAGE_TAG=0.1.0`, `JAVA_TOOL_OPTIONS=`) | `.env.example:9,13,16,20`; sin cambios en HIST-005 |
| `.gitattributes` | EOL `LF` para `Dockerfile`, `*.dockerignore`, `*.yml`, `*.yaml`, `.env.example` | `.gitattributes:2-6` |
| `.gitignore` | `.env` y `backend/target` excluidos | `.gitignore:1,4` |
| Guía operativa | Guion E1 de DESIGN-005 §1 transcrito en `docs/operations/despliegue.md` §8.2 (`:380-611`), con estructura de evidencia y criterios de validez; resultados y trazabilidad en §8, §9 (`:613`), §10 (`:644`) y §11 (`:711`); adenda de DESIGN-002 | `docs/operations/despliegue.md:380-611,613-724`; `602bdea` |

Comprobaciones ejecutadas en esta iteración:

| Comprobación | Comando | Resultado |
|---|---|---|
| EOL efectivo | `git ls-files --eol backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` | `i/lf w/lf` en los seis; `attr/text eol=lf` en `Dockerfile`, `.dockerignore`, `.yml` y `.env.example` |
| Evidencia E1 válida para los artefactos | `git diff --stat d2502de..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/pom.xml backend/src frontend` | vacío (`rc=0`) |
| Artefactos sin cambios respecto a `master` | `git diff --stat master..HEAD -- (mismos paths)` | vacío |
| Reconstrucción limpia | E1, aportado por la persona: `docker compose build --no-cache` | `Build ExitCode: 0`; `Build TotalSeconds: 115,5242395` (`docs/evidence/E1-HIST-002.md:43,77-78`); bases cargadas por los digests fijados (`:48-49,52-57`) |
| Imagen y trazabilidad | E1 `docs/evidence/E1-HIST-002.md:82-85` | `Id` `sha256:96526e50…4b6b142`, `RepoDigests` JSON literal, `Size` `358923914` B |

**Matiz — reproducibilidad «por digest registrado», no bit a bit.** `RUN apk upgrade --no-cache`
(`backend/Dockerfile:27`) hace que la imagen dependa del momento del build; es decisión aprobada
(ADR-004, RSK-017) y documentada en `docs/operations/despliegue.md` §8; se mitiga registrando commit +
`Id` + `RepoDigests` + tamaño exacto, que constan en E1 (`docs/evidence/E1-HIST-002.md:5,82-84`).

## Observabilidad

| Control | Resultado |
|---|---|
| Logs | **Sí.** `logging` `json-file` con rotación `max-size: 10m` × `max-file: 3` (`docker-compose.yml:30-34`); raíz `read_only: true` (`docker-compose.yml:23`); sin ficheros de log dentro del contenedor |
| Métricas | **No hay endpoint de métricas de runtime.** Actuator expone solo `health,info` (`backend/src/main/resources/application.yml:8-12`); sin cambios en HIST-005. No es requisito de la historia |
| Health Checks (por servicio) | **Sí.** Único servicio `backend` con health check de readiness: `wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness \|\| exit 1`, `interval 10s`, `timeout 3s`, `retries 5`, `start_period 60s` (`docker-compose.yml:14-19`); el `Dockerfile` no declara `HEALTHCHECK` para evitar definiciones divergentes (`backend/Dockerfile:41-42`) |
| Estado y log de sondas medidos | **Sí.** E1 (`docs/evidence/E1-HIST-002.md:94,97,100,108`): `Up 12 seconds (healthy)`; `.State.Health` con `"Status":"healthy"`, `FailingStreak:0` y transición de sondas `ExitCode 1` → `ExitCode 0`; última sonda `End` 12:53:08.301, 10,54 s después de `StartedAt` 12:52:57.760, dentro de la ventana de despliegue (`12,7169887 s`). Cierra DEP-008/VAL-011. La forma del volcado (sin bloque de código y encabezados de pasos 4–7 desplazados) es VAL-002 (Media), ya registrada en VALIDATION-005 |
| Verificación funcional | E1 (`:114-115`): puerto `8080/tcp -> 127.0.0.1:8082`, `GET /api/v1/ping` → `{"status":"ok"}`; readiness devuelta como códigos de byte (`:116-130`, VAL-003) |

## Seguridad operativa

| Control | Resultado |
|---|---|
| Secrets (imágenes, Compose, scripts) | **Ninguno.** Búsquedas ejecutadas en esta iteración: `grep -rInE 'AKIA[0-9A-Z]{16}\|BEGIN (RSA \|EC \|OPENSSH )?PRIVATE KEY\|xox[baprs]-\|ghp_[A-Za-z0-9]{20,}\|sk-[A-Za-z0-9]{20,}'` (excluyendo `.git`, `target`, `node_modules`) → sin coincidencias (`rc=1`); `grep -InE '(password\|passwd\|pwd\|secret\|token\|api[_-]?key\|apikey\|credential\|access[_-]?key\|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+'` sobre `backend/.dockerignore`, `backend/Dockerfile`, `docker-compose.yml`, `.env.example`, `.gitattributes`, `.gitignore`, `docs/operations/despliegue.md`, `docs/design/DESIGN-005.md` y `docs/evidence/E1-HIST-002.md` → sin coincidencias (`rc=1`). `grep -nE '^(ARG\|ENV)' backend/Dockerfile` sin salida (`rc=1`) |
| `.env` fuera de Git | `git ls-files \| grep -E '(^\|/)\.env'` → solo `.env.example`; `find backend -maxdepth 2 \( -name '.env' -o -name '*.env' \)` sin salida; `.env.example` sin valores reales; `Test-Path .env` → `False` en la captura E1 (`docs/evidence/E1-HIST-002.md:7`) |
| Variables | Por entorno con valores por defecto: `SERVER_PORT: "8080"` y `JAVA_TOOL_OPTIONS` (`docker-compose.yml:11-13`); `${APP_BIND_ADDR:-127.0.0.1}`, `${APP_HOST_PORT:-8082}`, `${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5,10`). Sin variables nuevas en HIST-005 |
| Configuración | `docker compose config` en E1 (`docs/evidence/E1-HIST-002.md:151-195`) muestra solo `JAVA_TOOL_OPTIONS: ""`, `SERVER_PORT: "8080"`, límites, red y `read_only`/`tmpfs`; sin secretos. Publicación atada a `127.0.0.1` por defecto (`docker-compose.yml:10`) |
| Usuario y capacidades | Usuario `10001:10001` sin shell (`backend/Dockerfile:29-30,37`), `cap_drop: ALL`, `no-new-privileges:true` (`docker-compose.yml:26-29`); E1 confirma `uid=10001(app)` y `/app/probe` → `Read-only file system` (`docs/evidence/E1-HIST-002.md:145-147`) |
| Versiones fijadas | Tag exacto + digest en ambas bases (`backend/Dockerfile:9,23`); etiqueta de aplicación `0.1.0`, nunca `latest` (`docker-compose.yml:5`) |

## Recuperación ante fallos

| Aspecto | Implementación | Evidencia |
|---|---|---|
| Reinicio del proceso | `restart: unless-stopped`: Docker reinicia ante fallo del proceso y al arrancar el demonio/host; no resucita paradas manuales | `docker-compose.yml:20`; política efectiva medida en E1: `unless-stopped 0 false running healthy` (`docs/evidence/E1-HIST-002.md:109`) |
| Dependencias | Un único servicio (`backend`); no hay `depends_on` que declarar (sin base de datos ni Redis por alcance) | `docker-compose.yml:1-34` |
| Fallo de salud | Contenedor `unhealthy` visible en `docker compose ps`/`inspect`; Compose no lo reinicia por salud | `docker-compose.yml:14-19`; `docs/operations/despliegue.md` §7 (`:257-284`) |
| Persistencia | Ninguna: backend sin estado; no se declaran volúmenes | `docker-compose.yml:1-34` |
| Recuperación tras caída del host | `docker compose up -d --wait` reconstruye desde la imagen; sin datos que restaurar | `docs/operations/despliegue.md` §7 (`:257-284`) |
| Reversión | Fijar `APP_IMAGE_TAG` anterior y `docker compose up -d --wait`; sin migraciones | `docker-compose.yml:5`; `docs/operations/despliegue.md` §7 |
| Pérdida de logs | Acotada por rotación `10m × 3`; logs locales no persistentes | `docker-compose.yml:30-34` |
| Límites de recursos y OOM | `mem_limit: 512m` y `pids_limit: 256` suficientes: consumo máximo observado 167,4 MiB / 512 MiB (32,70 %) y 29/256 PIDs; `.State.OOMKilled false` y `RestartCount 0` en arranque y bajo petición | `docker-compose.yml:21-22`; E1 `docs/evidence/E1-HIST-002.md:104,109-111,134,140-141`; cierra DEP-003 |

La estrategia está documentada en `docs/operations/despliegue.md` §7 y su política efectiva está
acreditada en E1 (`docs/evidence/E1-HIST-002.md:109-110`). La demostración en ejecución del reinicio
automático tras fallo no forma parte de E1 y no se inventa evidencia (comprobación documental aprobada,
RSK-022).

## Herramienta de métricas

**SonarQube operativa y accesible para Validation.** Medido en esta iteración:

```text
$ curl -s http://sonarqube:9000/api/system/status
{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}
```

VALIDATION-005 y SECURITY-005 registran además Quality Gate `app-house-backend` = `OK` sobre el
análisis del commit `d96d798` (`VALIDATION-005.md:128-144`; `SECURITY-005.md:216-230`), sin cambios de
código posteriores.

## Rendimiento

Observaciones **estáticas** (las cifras de operación proceden únicamente de E1, aportado por la
persona; no se estiman tiempos ni tamaños):

- **Multi-stage**: la imagen final solo contiene JRE, jar y resultado del `apk upgrade`
  (`backend/Dockerfile:23-35`); no incluye Maven, JDK completo, código fuente ni caché. Tamaño medido
  en E1: **358 923 914 bytes** (`docs/evidence/E1-HIST-002.md:84-85`).
- **Caché de build**: `RUN --mount=type=cache,target=/root/.m2` (`backend/Dockerfile:15-20`); el build
  limpio de E1 (`--no-cache`) tardó `115,5242395 s` con `ExitCode 0` (`docs/evidence/E1-HIST-002.md:43,77-78`).
- **Contexto de build**: `backend/.dockerignore:1-14` excluye `target/`, `.mvn/`, logs, IDE, `.env` y
  `*.env`.
- **Memoria de la JVM**: `-XX:MaxRAMPercentage=75.0` (`backend/Dockerfile:42`) sobre `mem_limit: 512m`
  (`docker-compose.yml:21`). Consumo real de E1: arranque 139,6 MiB (27,26 %) y 18 PIDs; bajo petición
  167,4 MiB (32,70 %) y 29 PIDs; sin OOM ni reinicios (`docs/evidence/E1-HIST-002.md:104,134,140-141`).
- **Carga**: 4 trabajos paralelos de 10 s contra `GET /api/v1/ping` → `OK=1384/1485/1523/1560 ERR=0`
  (`docs/evidence/E1-HIST-002.md:135-138`).
- **Rotación de logs**: `10m × 3` (`docker-compose.yml:30-34`) acota el crecimiento en disco.

## Métricas

Ningún valor es una estimación: todos proceden de `docs/evidence/E1-HIST-002.md`, **aportada por la
persona** (commit declarado `d2502de`, artefactos evaluados idénticos a `HEAD`).

| Métrica | Valor |
|---------|-------|
| Tiempo de build | **115,5242395 s** (`docker compose build --no-cache`, `Build ExitCode: 0`; `[+] Building 112.7s (18/18) FINISHED`) — `docs/evidence/E1-HIST-002.md:43,77-78` |
| Tiempo de despliegue | **12,7169887 s** (`docker compose up -d --force-recreate` hasta primer `healthy` por sondeo cada 500 ms; coherente con `Created`/`StartedAt` y `Up 12 seconds (healthy)`) — `docs/evidence/E1-HIST-002.md:94,100,108` |
| Tamaño de imagen | **358 923 914 B** (359 MB; `app-house-backend:0.1.0`, Id `sha256:96526e50…4b6b142`, `RepoDigests` `["app-house-backend@sha256:96526e50…4b6b142"]`) — `docs/evidence/E1-HIST-002.md:82-85` |
| Servicios monitorizados | **1** (`backend`), con health check de readiness (`docker-compose.yml:14-19`); sin endpoint de métricas de aplicación |
| Versiones del motor | Docker 29.8.1 (cliente y servidor; Docker Desktop 4.93.0); Docker Compose v5.5.1 — `docs/evidence/E1-HIST-002.md:8-35` |
| Consumo en arranque | CPU 242,98 %; 139,6 MiB / 512 MiB (27,26 %); 18 PIDs; `OOMKilled false`, `RestartCount 0` — `docs/evidence/E1-HIST-002.md:104,109-111` |
| Consumo bajo petición | CPU 161,87 %; 167,4 MiB / 512 MiB (32,70 %); 29 PIDs; `OK=1384/1485/1523/1560 ERR=0`; `OOMKilled false`, `RestartCount 0` — `docs/evidence/E1-HIST-002.md:134-141` |
| OSV de la imagen final | `osv-scanner 2.7.1` → `No issues found` — `docs/evidence/E1-HIST-002.md:215,221,235` |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| — | — | Sin hallazgos nuevos de DevOps en esta iteración | — |

No hay hallazgos Críticos, Altos, Medios ni Bajos nuevos. Se cumplen los cuatro criterios de bloqueo
del Quality Gate de DevOps: sin secretos en imágenes, Compose ni scripts; health checks por servicio;
estrategia de recuperación; y entorno reproducible según la revisión estática y la evidencia E1.

Observaciones ya registradas por otros Harness y no duplicadas como DEP: **VAL-002 (Media)** — forma de
`docs/evidence/E1-HIST-002.md` sin bloques de código y con encabezados de pasos 4–7 desplazados, sin
afectar a los datos; **VAL-001 (Media)** — PR #9 pendiente de actualizar con los informes; **VAL-003,
VAL-004, VAL-005 (Bajas)**; y **SEC-001 (Baja)** — dependencias del BOM desactualizadas sin
vulnerabilidad conocida, fuera del alcance de HIST-005 (`SECURITY-005.md:236`).

### Hallazgos heredados (estado en esta iteración)

| Hallazgo heredado | Origen | Estado tras esta verificación |
|---|---|---|
| DEP-001 (Media): versiones del motor no declaradas en E1 | DEPLOYMENT-002 | **Cerrado**: `docs/evidence/E1-HIST-002.md:8-35` registra `docker version` (29.8.1 cliente/servidor) y `docker compose version` (v5.5.1) (CA1) |
| DEP-002 (Media): rama sin publicar y sin PR | DEPLOYMENT-002 | **Resuelto para esta rama**: upstream `origin/feature/hist-005-e1-observability` = `602bdea` (`git branch -vv`) y PR #9 abierta contra `master` según `VALIDATION-005.md:11` y `SECURITY-005.md:10`; queda pendiente su actualización con los informes (VAL-001), fuera de DevOps |
| DEP-003 (Media): consumo de recursos no medido | DEPLOYMENT-002 | **Cerrado**: `docker stats --no-stream` y `.State.OOMKilled` en arranque y bajo petición con `RestartCount 0` y límites `536870912`/`256` suficientes (`docs/evidence/E1-HIST-002.md:104,109-111,134,140-141`) (CA4) |
| DEP-004 (Baja): `RepoDigest`/Id/tamaño no registrados | DEPLOYMENT-002 | **Cerrado**: `Id` `sha256:96526e50…`, `RepoDigests` JSON literal y `Size` `358923914` B (`docs/evidence/E1-HIST-002.md:82-84`) (CA2) |
| DEP-005 (Baja): `.dockerignore` no excluye `.env`/`*.env` | DEPLOYMENT-002 | **Cerrado** en HIST-004: `backend/.dockerignore:12-14` incluye `.env` y `*.env`; sin cambios en HIST-005 |
| DEP-006 (Baja): E0-bis sin commit del repositorio | DEPLOYMENT-002 | **Cerrado** en HIST-004/DEPLOYMENT-004; fuera de esta historia |
| DEP-007 (Baja, decisión aprobada ADR-004): reproducibilidad no bit a bit | DEPLOYMENT-002 | **Cubierto sin cambio de decisión**: la ejecución limpia aporta commit `d2502de`, `Id`, `RepoDigests` y tamaño exacto (`docs/evidence/E1-HIST-002.md:5,82-84`); no se altera la reproducibilidad aprobada en ADR-004 |
| DEP-008 (Baja) / VAL-011 (Media): log de sondas no contemporáneo | DEPLOYMENT-002 / VALIDATION-002 | **Cerrado**: volcado `.State.Health` con transición `ExitCode 1 → 0` y última sonda `End` a 10,54 s de `StartedAt` (`docs/evidence/E1-HIST-002.md:94,97,100`); persiste solo la forma del fichero (VAL-002 de VALIDATION-005) |
| DEP-001 a DEP-003 (Media, excepción propuesta) de DEPLOYMENT-004 | DEPLOYMENT-004 (HIST-004) | **Métricas aportadas ahora por HIST-005**: E1 de HIST-005 mide build, despliegue, versiones del motor y consumo de recursos sobre artefactos de despliegue idénticos (`git diff --stat d2502de..HEAD -- <artefactos evaluados>` vacío). Su cierre formal corresponde a Review/actualización de DEPLOYMENT-004; este informe no modifica aquel informe |
| DEP-006 y DEP-007 (Bajas) de DEPLOYMENT-004 | DEPLOYMENT-004 (HIST-004) | **Fuera del alcance de HIST-005**; no se reabren ni se cierran aquí |

## Recomendaciones

- **Persona (VAL-002, Media):** reencuadrar `docs/evidence/E1-HIST-002.md` con la estructura de
  DESIGN-005 §2 (título canónico, encabezados `0`–`7` y `3.1`, un bloque de código por paso)
  conservando la salida cruda ya capturada; no es necesario repetir la ejecución. No afecta a los datos
  ni a este resultado.
- **Persona (VAL-001, Media):** actualizar la PR #9 con los informes y la trazabilidad
  HIST-005 → DESIGN-005 → VALIDATION-005 / SECURITY-005 / DEPLOYMENT-005; los agentes no hacen
  `git push`.
- **Persona responsable / Review:** valorar VAL-002, VAL-003, VAL-004, VAL-005 y SEC-001 junto con
  este informe; la decisión final de REVIEW-005 corresponde a la persona responsable.
- **Operación:** mantener el registro de `commit + Id + RepoDigests + tamaño` en cada build desplegado
  (reproducibilidad «por digest registrado», ADR-004) y no editar `docs/evidence/E1-HIST-002.md`
  (regla 12 de `AGENTS.md`). No hay acciones bloqueantes ni cambios de artefactos de despliegue.

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen los criterios de salida y el Quality Gate del Harness DevOps. El entorno es
reproducible (bases fijadas por tag exacto + digest en `backend/Dockerfile:9,23`; `docker-compose.yml`
con etiqueta fija y configuración versionada; E1 válida para los artefactos de HEAD:
`git diff --stat d2502de..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml
.env.example .gitattributes .gitignore backend/pom.xml backend/src frontend` vacío). Existen health
checks por servicio (`docker-compose.yml:14-19`) con log de sondas contemporáneo acreditado en E1
(`docs/evidence/E1-HIST-002.md:94,97,100`), estrategia de recuperación (`restart: unless-stopped`,
`docker-compose.yml:20`; `docs/operations/despliegue.md` §7) y no hay secretos en imágenes, Compose ni
scripts. Las métricas de operación exigidas están medidas en `docs/evidence/E1-HIST-002.md` (aportada
por la persona): build 115,5242395 s, despliegue 12,7169887 s, tamaño 358 923 914 B, 1 servicio
monitorizado, Docker 29.8.1 / Compose v5.5.1, consumo por debajo de 512 MiB/256 PIDs sin OOM ni
reinicios, OSV `No issues found`. Entry Criteria cumplido: VALIDATION-005 y SECURITY-005 Aprobados sin
bloqueos. No hay hallazgos nuevos de DevOps; las observaciones pendientes son de otros Harness y no
bloquean. Esta es la iteración 1 de 3.
