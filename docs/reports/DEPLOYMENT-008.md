# DEPLOYMENT-008

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | DEPLOYMENT-008 |
| Loop | Feature |
| Fase | Fase única (DESIGN-008 no define DevOps en dos fases; ADR-009 no las establece para HIST-008) |
| Elemento de origen | HIST-008 — Actualización del BOM padre de Spring Boot (`docs/backlog/HIST-008.md`). Origen: SEC-002 (Baja) de `SECURITY-006`/`SECURITY-007` y `REVIEW-006` |
| DESIGN | DESIGN-008 (iteración 1, aprobada el 2026-12-17) + ADR-009 |
| Pull Request / rama | PR **#12** (`feature/hist-008-spring-boot-bom-update` → `master`, abierta el 2026-12-18); rama actual `feature/hist-008-spring-boot-bom-update` |
| Commit revisado | `12ecd8a5ecf673b0585ea39b44f4ca2649687a05` (`12ecd8a docs: sync deployment guide, DESIGN-008 and ADR-009 with HIST-008 implementation (HIST-008)`), HEAD de la rama |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-18 |

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de DevOps |
|---|---|---|---|
| 1 | 2026-12-18 | Primera ejecución de DevOps para HIST-008 (Feature, fase única): `VALIDATION-008` iteración 1 Aprobado y `SECURITY-008` iteración 1 Aprobado; DESIGN-008 aprobado el 2026-12-17; `docs/evidence/E0-HIST-008.md` aportada por la persona; HEAD `12ecd8a` | **Aprobado**: revisión estática de artefactos de despliegue sin cambios en HIST-008; entorno reproducible, health checks y recuperación vigentes; sin secretos; SonarQube `UP`; métricas de build y despliegue **no medidas** (hallazgos Media DEP-001/DEP-002 en «excepción propuesta» según DESIGN-008 §7); tamaño de imagen citado de E0; SEC-003 de Security parcialmente atendido (cabecera corregida) |

Entradas: DESIGN-008 (iteración 1, aprobada el 2026-12-17) y ADR-009; `VALIDATION-008`
(iteración 1, **Aprobado**, `docs/reports/VALIDATION-008.md:195`) y `SECURITY-008` (iteración 1,
**Aprobado**, `docs/reports/SECURITY-008.md:140`), ambos sin bloqueos. Entry Criteria cumplido.

Alcance revisado: `git diff --stat master..HEAD` devuelve 8 ficheros del Loop:
`backend/README.md` (+1), `backend/pom.xml` (1 línea cambiada, `spring-boot-starter-parent`
`4.2.0` → `4.2.1`), `docs/adr/ADR-009.md`, `docs/design/DESIGN-008.md`,
`docs/evidence/E0-HIST-008.md`, `docs/operations/despliegue.md` (68 líneas, sincronización
documental de Documentation), `docs/reports/SECURITY-008.md` y `docs/reports/VALIDATION-008.md`.
`git diff --stat master..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml
.env.example backend/src backend/src/test backend/pom.xml docs/api frontend` solo muestra
`backend/pom.xml` (2 líneas: 1/1); en particular, `backend/Dockerfile`, `backend/.dockerignore`,
`docker-compose.yml` y `.env.example` **no cambian**. Árbol de trabajo con un único untracked ajeno a
la rama, no incluido en este informe ni en el commit: `scripts/generate-e0-hist-008-evidence.ps1`
(`git status --porcelain` → `?? scripts/`; `git ls-files scripts` sin salida).

### Evidencia aportada por la persona

- **E0 (`docs/evidence/E0-HIST-008.md`)** existe, versionada en la rama (commit `4ec825d`, cabecera
  corregida en `4e7dda1`), **aportada por la persona** (regla 12 de `AGENTS.md`). Declara fecha
  `2026-12-18T10:18:44+01:00`, autor `lld16f`, **commit `690d5a2c404a9e0fdbf5aac14976730c9cbb33ca`**
  (`:4`) y **versión del padre aplicada `4.2.1`** (`:6`, corregida desde `1.0.0` en `4e7dda1`).
  Vigencia para los artefactos evaluados:
  `git diff --stat 690d5a2c404a9e0fdbf5aac14976730c9cbb33ca..HEAD -- backend/Dockerfile
  backend/.dockerignore docker-compose.yml .env.example backend/pom.xml backend/src backend/src/test
  backend/README.md frontend docs/api` está **vacío** (`rc=0`): entre `690d5a2` y HEAD solo cambian
  documentos (`docs/adr/ADR-009.md`, `docs/design/DESIGN-008.md`, `docs/evidence/E0-HIST-008.md`,
  `docs/operations/despliegue.md`, `docs/reports/SECURITY-008.md`). Por tanto la evidencia es válida
  para los artefactos evaluados.
  Salida cruda citada literalmente (sin estimar):
  - `docker build -t app-house-backend:hist008 .` → **exit 0**; las capas `[build 5/6]`, `[build 6/6]`
    (`mvn -B -DskipTests package`), `COPY` y runtime aparecen en `CACHED` (`:53-76`), por lo que no
    acredita una descarga/recompilación limpia del nuevo BOM (`:56-57,72-73`).
  - `docker compose up -d --build` → **exit 0**, contenedor `app-house-backend-1` creado e iniciado
    (`:94-186`). `docker compose ps` → `Up 1 second (health: starting)`,
    `127.0.0.1:8082->8080/tcp` (`:188-193`).
  - `curl.exe -s http://127.0.0.1:8082/actuator/health` → cuerpo vacío, **exit 52** (`:197-203`);
    E0 **no acredita** el health check. `docker compose logs --tail 50 backend` → arranque con
    `Spring Boot :: (v4.2.1)` y `Java 21.0.13` (`:205-223`).
  - `docker image ls app-house-backend` → `app-house-backend:hist008` id `3b928f70fa04`,
    `359MB` DISK USAGE / `106MB` CONTENT SIZE; `app-house-backend:0.1.0` id `42d5f02852f9`,
    `359MB`/`106MB` (`:225-232`).
  - `docker compose down` → **exit 0** (`:236-251`).
  - E0 no incluye `docker version`, `docker compose version` ni cronometraje de build o despliegue.
- **E1 (`docs/evidence/E1-HIST-008.md`)** **no existe** (`ls docs/evidence/` → `E0-HIST-002.md`,
  `E0-HIST-003.md`, `E0-HIST-004.md`, `E0-HIST-008.md`, `E1-HIST-002.md`). Es evidencia **opcional**
  según `DESIGN-008.md:85-86,343-345`; no hay commit E1 que contrastar ni salida de build/versión que
  citar de E1. Se registra como limitación sin estimar valores.

### Hallazgos abiertos de iteraciones anteriores

No existe iteración anterior de `DEPLOYMENT-008`. Hallazgos de otros Harness que conciernen a
HIST-008 y se comprueban en esta iteración:

| Hallazgo | Origen | Estado tras esta verificación |
|---|---|---|
| **SEC-003 (Baja)**: inconsistencias de la evidencia opcional E0 (cabecera «Versión del padre aplicada: 1.0.0», health check sin respuesta, build en `CACHED`) | `SECURITY-008.md:117` | **Parcialmente atendido**: la cabecera se corrigió a `4.2.1` en `4e7dda1` (`docs/evidence/E0-HIST-008.md:6`); permanecen el health check sin acreditar (`exit 52`, `health: starting`) y el build en `CACHED`. Se mantiene **Abierto (Baja)** para valoración de Review; no bloquea el Quality Gate (health check y recuperación existen en Compose). No se duplica como hallazgo DEP |
| **SEC-001 (Baja)**: delta residual de dependencias gestionadas por el BOM `4.2.1` con versión posterior sin vulnerabilidad conocida | `SECURITY-008.md:115` | **Abierto (Baja)**, fuera de DevOps; no afecta a los artefactos de despliegue. Evaluación en Review |
| **SEC-002 (Baja)**: dependencias del BOM `4.2.0` desactualizadas (origen de HIST-008) | `SECURITY-006` / `SECURITY-007` | **Cerrado** en `SECURITY-008` (CA7); en esta historia el padre queda en `4.2.1` (`backend/pom.xml:10`) |

Los hallazgos **DEP-001 a DEP-008** de HIST-002/HIST-004 permanecen con el estado registrado en
`DEPLOYMENT-005.md:206-219`; los artefactos de despliegue no cambian en HIST-008, por lo que no se
reabren ni se duplican.

## Entorno revisado

| Servicio | Versión / imagen | Aplica |
|----------|------------------|--------|
| Docker | **No medido / no ejecutado en esta sesión** (este contenedor no dispone de Docker). Evidencia E0 aportada por la persona: `docker build` y `docker compose` sobre Windows, exit 0; E0 no incluye `docker version` | Sí (revisión estática; sin cambios en artefactos de despliegue) |
| Docker Compose | **No medido / no ejecutado en esta sesión**. Evidencia E0: `docker compose up -d --build`, `ps`, `logs`, `down` con exit 0; E0 no incluye `docker compose version` | Sí (revisión estática; sin cambios en HIST-008) |
| PostgreSQL | No aplica: sin base de datos ni persistencia en el alcance (`docker-compose.yml:1-34`; `DESIGN-008.md:367` «Modelo de datos: Ninguno») | No |
| Redis (solo si el diseño lo incluye) | No aplica: el diseño de HIST-008 no lo incluye (`docker-compose.yml:1-34`) | No |
| SonarQube | `9.9.8.100196`; medido en esta iteración: `curl -s http://sonarqube:9000/api/system/status` → `{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}` | Sí (herramienta de métricas) |
| Imagen final de la aplicación | `app-house-backend:hist008` id `3b928f70fa04`, `359MB` DISK USAGE / `106MB` CONTENT SIZE (E0, aportada por la persona, `docs/evidence/E0-HIST-008.md:225-232`, commit declarado `690d5a2`; build en `CACHED`). No se reconstruye ni se mide en esta iteración | Sí (cita de evidencia; sin medición nueva) |
| Build local (Maven Wrapper) | Sin cambios en HIST-008 (`backend/mvnw`, `backend/mvnw.cmd`, `backend/.mvn/wrapper/maven-wrapper.properties` no aparecen en `git diff --name-only master..HEAD`); Maven 3.9.16 fijado en el wrapper de HIST-007 | Sí (sin cambios) |

## Reproducibilidad

**Sí, el entorno se reconstruye desde los ficheros versionados y los artefactos de despliegue no
cambian en HIST-008.** El único cambio de build es `backend/pom.xml:10`
(`spring-boot-starter-parent` `4.2.0` → `4.2.1`, commit `3e4ab1e`), que la etapa `build` de la
imagen descarga desde Maven Central; `Dockerfile`, `.dockerignore`, Compose y `.env.example` son
idénticos a `master`. Comprobaciones de esta iteración:

| Artefacto / comprobación | Contenido comprobado (lectura estática) | Evidencia |
|---|---|---|
| `backend/Dockerfile` | Sin cambios en HIST-008. Multi-stage; build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…8278320` (`:9`); runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…5baf474` (`:23`); `apk upgrade --no-cache`, usuario `app` UID/GID `10001` (`:27-30`); `USER 10001:10001` (`:37`); `EXPOSE 8080` (`:39`); `ENTRYPOINT` con `-XX:MaxRAMPercentage=75.0` (`:42`). Sin `latest` | `backend/Dockerfile:1-42`; `git diff --stat master..HEAD -- backend/Dockerfile` vacío |
| `backend/.dockerignore` | Sin cambios en HIST-008. Contexto mínimo (`target/`, `.mvn/`, logs, IDE, `:1-11`) y exclusión de `.env`/`*.env` (`:12-14`) | `backend/.dockerignore:1-14`; diff frente a `master` vacío |
| `docker-compose.yml` | Sin cambios en HIST-008. Servicio único `backend`; imagen con etiqueta fija `${APP_IMAGE_TAG:-0.1.0}` (`:5`); contexto `./backend` (`:6-8`); publicación `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (`:10`); variables por entorno (`:11-13`); health check de readiness (`:14-19`); `restart: unless-stopped` (`:20`); límites y endurecimiento (`:21-29`); rotación de logs (`:30-34`) | `docker-compose.yml:1-34`; diff frente a `master` vacío |
| `.env.example` | Sin cambios en HIST-008. Solo variables no sensibles con valores por defecto (`APP_BIND_ADDR=127.0.0.1`, `APP_HOST_PORT=8082`, `APP_IMAGE_TAG=0.1.0`, `JAVA_TOOL_OPTIONS=`) | `.env.example:9,13,16,20`; diff frente a `master` vacío |
| `backend/pom.xml` | Cambio único de HIST-008: `:10` `<version>4.2.0</version>` → `<version>4.2.1</version>` (misma línea 4.2.x, ADR-009); resto del `pom.xml` sin cambios (`git diff --stat master..HEAD -- backend/pom.xml` → 1 inserción, 1 eliminación) | `backend/pom.xml:7-12`; `VALIDATION-008.md:167` |
| EOL de artefactos | `git ls-files --eol backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example` → `i/lf w/lf` en los cuatro, `attr/text eol=lf` | comando citado |
| Guía operativa | `docs/operations/despliegue.md` sincronizada por Documentation (metadatos, §1, §3, §10, §11 e Historial; 47 inserciones/21 borrados): registra el padre `4.2.1` y que la etapa `build` descarga el padre/BOM `4.2.1` de Central sin cambios de `Dockerfile`/Compose/`.dockerignore` (RSK-090); no altera el procedimiento de HIST-002 | `git diff master..HEAD -- docs/operations/despliegue.md`; `docs/operations/despliegue.md:8-27,64-66,115-121,725-741,747-757,773` |
| Código y contrato | `git diff --stat master..HEAD -- backend/src backend/src/test frontend docs/api` vacío: sin cambios de aplicación, pruebas, frontend ni API | comando citado, exit 0, sin salida |
| Evidencia E0 válida para los artefactos | `git diff --stat 690d5a2..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example backend/pom.xml backend/src backend/src/test backend/README.md frontend docs/api` vacío (`rc=0`) | comando citado |
| Imagen reconstruida | E0 (aportada por la persona) `docker build -t app-house-backend:hist008 .` exit 0 y `docker compose up -d --build` exit 0; log de arranque con `Spring Boot :: (v4.2.1)` (`E0-HIST-008.md:217`). Capas del build en `CACHED` (`:53-76`) y health check sin respuesta (`:197-203`), registrado en SEC-003 | `docs/evidence/E0-HIST-008.md:8-251` |

No se ejecuta `docker build` ni `docker compose` en esta iteración (contenedor sin Docker); la
verificación es estática más la evidencia E0 aportada por la persona. No se estima ningún tiempo ni
tamaño nuevo.

## Observabilidad

| Control | Resultado |
|---|---|
| Logs | **Sí.** `logging` `json-file` con rotación `max-size: 10m` × `max-file: 3` (`docker-compose.yml:30-34`); raíz `read_only: true` (`docker-compose.yml:23`); sin cambios en HIST-008. E0 muestra log de arranque con `Spring Boot :: (v4.2.1)` y `Java 21.0.13` (`docs/evidence/E0-HIST-008.md:208-221`) |
| Métricas | **No hay endpoint de métricas de runtime.** Actuator expone solo `health,info` (`backend/src/main/resources/application.yml:8-12`); sin cambios en HIST-008 y no es requisito de la historia |
| Health Checks (por servicio) | **Sí, configurado.** Único servicio `backend` con health check de readiness: `wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness \|\| exit 1`, `interval 10s`, `timeout 3s`, `retries 5`, `start_period 60s` (`docker-compose.yml:14-19`); el `Dockerfile` no declara `HEALTHCHECK` para evitar definiciones divergentes (`backend/Dockerfile:41-42`). Sin cambios en HIST-008. **La evidencia opcional E0 no acredita el health check**: `curl.exe .../actuator/health` devolvió cuerpo vacío y `exit 52` con el contenedor en `Up 1 second (health: starting)` (`docs/evidence/E0-HIST-008.md:188-203`), cubierto por SEC-003 (Baja) |
| Sondas de readiness | Actuator con probes habilitados (`backend/src/main/resources/application.yml:13-16`); sin cambios en HIST-008 |

## Seguridad operativa

| Control | Resultado |
|---|---|
| Secrets (imágenes, Compose, scripts) | **Ninguno.** Búsqueda de alta confianza en el repositorio (excluyendo `.git`, `target`, `node_modules`): `grep -rInE 'AKIA[0-9A-Z]{16}\|BEGIN (RSA \|EC \|OPENSSH )?PRIVATE KEY\|xox[baprs]-\|ghp_[A-Za-z0-9]{20,}\|github_pat_[A-Za-z0-9_]{20,}'` → sin coincidencias. `grep -rniE '(password\|passwd\|secret\|token\|api[_-]?key\|credential)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example scripts` → sin coincidencias. El script no versionado `scripts/generate-e0-hist-008-evidence.ps1` (fuera de la rama) solo contiene nombres de variables a sanear, sin valores |
| `.env` fuera de Git | `git ls-files \| grep -E '\.env'` → solo `.env.example`; `.env` ignorado (`.gitignore:4`) y excluido del contexto de build (`backend/.dockerignore:12-14`) |
| Variables | Por entorno con valores por defecto: `SERVER_PORT: "8080"` y `JAVA_TOOL_OPTIONS` (`docker-compose.yml:11-13`); `${APP_BIND_ADDR:-127.0.0.1}`, `${APP_HOST_PORT:-8082}`, `${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5,10`). `.env.example` sin valores reales. Sin variables nuevas en HIST-008 |
| Configuración | Sin cambios en `Dockerfile`, `docker-compose.yml`, `.dockerignore`, `.env.example` ni scripts versionados (`git diff --stat master..HEAD -- ...` vacío). Publicación del puerto atada a `127.0.0.1` por defecto (`docker-compose.yml:10`); `read_only: true`, `cap_drop: ALL`, `no-new-privileges:true`, `tmpfs` (`docker-compose.yml:23-29`); usuario `10001:10001` sin shell (`backend/Dockerfile:29-30,37`) |
| Versiones fijadas | Tag exacto + digest en ambas bases (`backend/Dockerfile:9,23`); etiqueta de aplicación `0.1.0`, nunca `latest` (`docker-compose.yml:5`); padre `spring-boot-starter-parent` fijado a `4.2.1` en `backend/pom.xml:10` (ADR-009); Maven 3.9.16 en `backend/.mvn/wrapper/maven-wrapper.properties` (sin cambios) |
| Cambio de dependencias | `backend/pom.xml` solo cambia la versión del padre (`4.2.0` → `4.2.1`); sin dependencias declaradas nuevas. `SECURITY-008` acredita 101 artefactos del árbol resuelto con 0 avisos OSV y control positivo de 8 avisos |

## Recuperación ante fallos

| Aspecto | Implementación | Evidencia |
|---|---|---|
| Reinicio del proceso | `restart: unless-stopped` | `docker-compose.yml:20` |
| Dependencias | Un único servicio (`backend`); no hay `depends_on` que declarar (sin base de datos ni Redis por alcance) | `docker-compose.yml:1-34` |
| Fallo de salud | Contenedor `unhealthy` visible en `docker compose ps`/`inspect`; Compose no lo reinicia por salud | `docker-compose.yml:14-19`; `docs/operations/despliegue.md` §7 |
| Persistencia | Ninguna: backend sin estado; no se declaran volúmenes | `docker-compose.yml:1-34`; `DESIGN-008.md:367` |
| Recuperación tras caída del host | `docker compose up -d --wait` reconstruye desde la imagen; sin datos que restaurar | `docs/operations/despliegue.md` §7 |
| Reversión | Fijar `APP_IMAGE_TAG` anterior y `docker compose up -d --wait`; sin migraciones | `docker-compose.yml:5`; `docs/operations/despliegue.md` §7 |
| Límites de recursos y OOM | `mem_limit: 512m` y `pids_limit: 256`; sin cambios en HIST-008 (la última medición de consumo es de HIST-005 en `docs/evidence/E1-HIST-002.md`, citada en `DEPLOYMENT-005.md`; no es medición de HIST-008) | `docker-compose.yml:21-22` |

La estrategia no cambia en HIST-008 (`git diff --stat master..HEAD -- docker-compose.yml
backend/Dockerfile` vacío) y está documentada en `docs/operations/despliegue.md` §7. E0 solo ejecuta
`docker compose down` al final (exit 0, `docs/evidence/E0-HIST-008.md:236-251`); no se ejecuta una
prueba de reinicio y no se inventa evidencia de ella.

## Herramienta de métricas

**SonarQube operativa y accesible para Validation.** Medido en esta iteración:

```text
$ curl -s http://sonarqube:9000/api/system/status
{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}
```

`VALIDATION-008` registra además Quality Gate de SonarQube `OK` sobre el análisis del commit
`c0a3565` (`VALIDATION-008.md:112-116`), y `SECURITY-008` confirma la API accesible
(`SECURITY-008.md:138-153`). No hay cambios de código posteriores a `c0a3565` ni en HIST-008
(`git diff --stat master..HEAD -- backend/src backend/pom.xml` solo muestra `backend/pom.xml` en la
versión del padre).

## Rendimiento

Observaciones **estáticas** (HIST-008 no modifica `Dockerfile`, Compose ni `.dockerignore`; no se
ejecuta Docker en esta sesión y no se estima ningún tiempo o tamaño nuevo):

- **Primer build tras HIST-008**: la etapa `build` ejecuta `mvn -B -DskipTests dependency:go-offline`
  y `mvn -B -DskipTests package` con `backend/pom.xml` que fija `spring-boot-starter-parent` `4.2.1`;
  el primer build descarga el padre y el BOM `4.2.1` de Maven Central sin caché previa de esa versión
  en `/root/.m2` (RSK-090, `DESIGN-008.md:394`; documentado en `docs/operations/despliegue.md:115-121`).
  La evidencia E0 muestra el build en `CACHED` (`docs/evidence/E0-HIST-008.md:53-76`), por lo que no
  mide esa descarga limpia; el log de arranque sí muestra `Spring Boot :: (v4.2.1)`.
- **Multi-stage**: la imagen final solo contiene JRE, jar y resultado del `apk upgrade`
  (`backend/Dockerfile:23-35`); sin cambios.
- **Caché de build**: `RUN --mount=type=cache,target=/root/.m2` (`backend/Dockerfile:15-20`); sin
  cambios.
- **Contexto de build**: `backend/.dockerignore:1-14` excluye `target/`, `.mvn/`, logs, IDE, `.env`
  y `*.env`; sin cambios.
- **Memoria de la JVM**: `-XX:MaxRAMPercentage=75.0` (`backend/Dockerfile:42`) sobre `mem_limit: 512m`
  (`docker-compose.yml:21`); sin cambios.
- **Rotación de logs**: `10m × 3` (`docker-compose.yml:30-34`) acota el crecimiento en disco; sin
  cambios.

## Métricas

`DESIGN-008.md:276-319` declara la evidencia E0/E1 **opcional** (el contenedor no tiene Docker; la
verificación de imagen en Windows la aporta la persona) y el fallback sin Docker indica que el build
de la imagen queda sin verificar en este Loop y **no bloquea**, registrándose como limitación. Existe
`docs/evidence/E0-HIST-008.md` (aportada por la persona, commit declarado `690d5a2`, válida para los
artefactos evaluados); **no existe `E1-HIST-008.md`** y E0 no incluye cronometraje de build ni de
despliegue. Ningún valor es una estimación.

| Métrica | Valor |
|---------|-------|
| Tiempo de build | **No medido.** E0 no registra el tiempo total del build (`docs/evidence/E0-HIST-008.md:8-92`; capas en `CACHED`) y no existe E1. Comandos: `docker compose build --no-cache` o `Measure-Command { docker build --no-cache -t app-house-backend:hist008 ./backend }` (PowerShell) / `time docker build --no-cache -t app-house-backend:hist008 ./backend` (bash). Hallazgo DEP-001 (Media) |
| Tiempo de despliegue | **No medido.** E0 no cronometra el arranque (`docker compose ps` muestra `Up 1 second (health: starting)`, `:192`) y no existe E1. Comandos: `docker compose down --remove-orphans` y `Measure-Command { docker compose up -d --wait }` (PowerShell) / `time docker compose up -d --wait` (bash). Hallazgo DEP-002 (Media) |
| Tamaño de imagen | **`359MB` DISK USAGE / `106MB` CONTENT SIZE** para `app-house-backend:hist008` (id `3b928f70fa04`), y `359MB`/`106MB` para `app-house-backend:0.1.0` (id `42d5f02852f9`), citado literalmente de `docker image ls app-house-backend` en `docs/evidence/E0-HIST-008.md:225-232` (aportada por la persona; commit declarado `690d5a2`; build en `CACHED`). No es una medición nueva de esta iteración |
| Servicios monitorizados | **1** (`backend`), con health check de readiness (`docker-compose.yml:3-34`, `:14-19`); sin endpoint de métricas de aplicación |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| DEP-001 | Media | **Tiempo de build no medido.** E0 (aportada por la persona) no incluye cronometraje total del build y sus capas figuran en `CACHED` (`docs/evidence/E0-HIST-008.md:53-76`); no existe `E1-HIST-008.md`. No afecta al Quality Gate (la imagen se construye y el log muestra `Spring Boot :: (v4.2.1)`), pero la métrica de operación queda sin valor. Comandos: `docker compose build --no-cache` o `Measure-Command { docker build --no-cache -t app-house-backend:hist008 ./backend }` (PowerShell) / `time docker build --no-cache -t app-house-backend:hist008 ./backend` (bash) | Excepción propuesta (motivo: `DESIGN-008.md:276-319,343-345` declara E0/E1 opcionales y el fallback sin Docker no bloquea; la excepción no la concede este informe, la aprueba la persona responsable en Review) |
| DEP-002 | Media | **Tiempo de despliegue no medido.** E0 no cronometra `docker compose down` + `up -d --wait` hasta `healthy` y solo muestra `Up 1 second (health: starting)` con el health check sin respuesta (`exit 52`, `docs/evidence/E0-HIST-008.md:188-203`); no existe `E1-HIST-008.md`. Comandos: `docker compose down --remove-orphans` y `Measure-Command { docker compose up -d --wait }` (PowerShell) / `time docker compose up -d --wait` (bash) | Excepción propuesta (mismo motivo: `DESIGN-008.md:276-319,343-345`; la aprueba la persona responsable en Review) |

No hay hallazgos Críticos, Altos ni Medios bloqueantes adicionales. Se cumplen los cuatro criterios de
bloqueo del Quality Gate de DevOps: sin secretos en imágenes, Compose ni scripts; health checks por
servicio (`docker-compose.yml:14-19`); estrategia de recuperación (`restart: unless-stopped`,
`docker-compose.yml:20`; `docs/operations/despliegue.md` §7); y entorno reproducible según la revisión
estática (bases fijadas por tag exacto + digest en `backend/Dockerfile:9,23`; etiqueta fija `0.1.0` en
`docker-compose.yml:5`; padre `4.2.1` fijado en `backend/pom.xml:10`). No existe iteración anterior de
`DEPLOYMENT-008` con hallazgos abiertos. En la tabla de «Hallazgos abiertos de iteraciones anteriores»
se registra el estado de SEC-003 (Baja, parcialmente atendido; cabecera corregida en `4e7dda1`,
health check y `CACHED` permanecen abiertos para Review), SEC-001 (Baja, abierto) y SEC-002 (Baja,
cerrado en `SECURITY-008`).

## Recomendaciones

- **Review:** evaluar DEP-001 y DEP-002 (Media, excepción propuesta por evidencia opcional según
  `DESIGN-008.md:276-319,343-345`) y los hallazgos heredados SEC-001 (Baja) y SEC-003 (Baja,
  parcialmente atendido); la decisión final de Review corresponde a la persona responsable.
- **Persona (opcional, evidencia):** si se desea acreditar el build limpio con el BOM `4.2.1` y el
  health check, repetir en Windows `docker compose build --no-cache`, esperar el estado `healthy` y
  pegar en evidencia la salida cruda de `docker compose ps`, `curl http://127.0.0.1:8082/actuator/health`
  y el cronometraje de build/despliegue; nunca editar la evidencia existente con datos estimados.
- **Persona/Documentation:** incorporar `DEPLOYMENT-008` a la trazabilidad de la PR #12 si procede;
  no requiere cambios en artefactos de despliegue ni en `docs/operations/despliegue.md` (ya
  sincronizada con HIST-008).
- **Operación:** mantener sin cambios `backend/Dockerfile`, `backend/.dockerignore`,
  `docker-compose.yml` y `.env.example`; el primer build de la imagen tras HIST-008 descargará el
  padre/BOM `4.2.1` de Maven Central (RSK-090).
- **Árbol de trabajo:** `scripts/generate-e0-hist-008-evidence.ps1` sigue untracked y fuera de la
  rama; no se incluye en este commit. Valorar versionarlo o retirarlo en su rama correspondiente.

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: los Quality Gates de DevOps se cumplen en el commit `12ecd8a`. El cambio de HIST-008
es una línea de `backend/pom.xml` (`spring-boot-starter-parent` `4.2.0` → `4.2.1`) más documentación;
`git diff --stat master..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml
.env.example backend/src backend/src/test frontend docs/api` está vacío, por lo que no se modifican
imágenes, Compose, scripts de despliegue, código ni variables de entorno. El entorno es reproducible:
bases fijadas por tag exacto + digest en `backend/Dockerfile:9,23`, etiqueta fija `0.1.0` en
`docker-compose.yml:5` y padre fijado a `4.2.1` en `backend/pom.xml:10`; la evidencia E0 aportada por
la persona es válida para los artefactos evaluados (`git diff --stat 690d5a2..HEAD -- <artefactos>`
vacío) y su log de arranque muestra `Spring Boot :: (v4.2.1)`. Existen health checks por servicio
(`docker-compose.yml:14-19`) y estrategia de recuperación (`restart: unless-stopped`,
`docker-compose.yml:20`; `docs/operations/despliegue.md` §7). No hay secretos en imágenes, Compose,
scripts ni configuración. `VALIDATION-008` y `SECURITY-008` están Aprobados sin bloqueos; SonarQube
responde `UP`. Las métricas de tiempo de build y despliegue quedan «no medido» con hallazgos Media
DEP-001/DEP-002 en estado «excepción propuesta» según `DESIGN-008.md:276-319` (E1 opcional y fallback
sin Docker no bloqueante); el tamaño de imagen se cita literalmente de E0 (`359MB`/`106MB`, commit
`690d5a2`, build en `CACHED`). Ningún hallazgo bloquea el Quality Gate. Esta es la iteración 1 de 3.
