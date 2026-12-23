# SECURITY-005

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | SECURITY-005 |
| Loop | Feature |
| Elemento de origen | HIST-005 — Completitud y observabilidad de evidencias de despliegue (E1) y consumo de recursos (`docs/backlog/HIST-005.md`) |
| Pull Request / rama | PR **#9** (`docs: add DESIGN-005 and clean E1 evidence (HIST-005)`, estado `open`, `head.ref = feature/hist-005-e1-observability`, según VALIDATION-005) sobre `feature/hist-005-e1-observability`; `origin/feature/hist-005-e1-observability` = `d96d798` (el commit local `80ad06e` con VALIDATION-005 aún no está publicado; los agentes no hacen `git push`) |
| Commit revisado | `80ad06e09a095668509f822b3dcf5ddec1a0683a` (`80ad06e docs: add VALIDATION-005 (HIST-005)`). Artefactos evaluados (despliegue, código, `pom.xml`, `frontend`) idénticos a `d2502de7eccd97323868f08bf473f2832a42b7a2`, commit declarado en E1 |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-16 |

Entradas: DESIGN-005 (iteración 1, aprobada el 2026-12-16), DESIGN-001, VALIDATION-005
(iteración 1, Aprobado) y la evidencia aportada por la persona `docs/evidence/E1-HIST-002.md`.

Alcance evaluado: `git diff --name-status master..HEAD` devuelve
`A docs/design/DESIGN-005.md`, `M docs/evidence/E1-HIST-002.md` y
`A docs/reports/VALIDATION-005.md`. No hay cambios en código de aplicación, configuración ni
artefactos de despliegue:
`git diff --stat master..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/src backend/pom.xml frontend` **vacío**. Árbol de
trabajo limpio (`git status --porcelain` sin salida). `docs/operations/despliegue.md` aún no se
actualiza: corresponde a Documentation, posterior a Security según DESIGN-005 §4.

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Security |
|---|---|---|---|
| 1 | 2026-12-16 | Primera revisión de seguridad de HIST-005, tras VALIDATION-005 iteración 1 (Aprobado) | **Aprobado**: evidencia E1 válida para los artefactos del commit revisado (commit declarado `d2502de`, `git diff` vacío en artefactos evaluados, una sola ejecución sin restos); sin cambios en código, `pom.xml`, `Dockerfile`, Compose ni `frontend`; 101 artefactos Maven sin avisos OSV (control positivo 8 avisos); `osv-scanner scan image` → `No issues found` según evidencia aportada por la persona; sin secretos; SonarQube `OK`, 0 vulnerabilidades y hotspot `java:S3752` `REVIEWED`/`SAFE`; un hallazgo Bajo heredado no bloqueante (SEC-001, dependencias del BOM desactualizadas sin vulnerabilidad conocida) |

## Comprobación de la evidencia aportada por la persona (E1-HIST-002)

DESIGN-005 §1–2 y RSK-060 deciden que la evidencia de HIST-005 **sustituye**
`docs/evidence/E1-HIST-002.md` (histórico en Git); no existe `docs/evidence/E1-HIST-005.md`. El
fichero está versionado en `d96d798` y se cita como **aportado por la persona** (regla 12 de
`AGENTS.md`): este entorno no tiene Docker ni `osv-scanner` (`command -v docker` y
`command -v osv-scanner` sin salida), por lo que sus valores no se reproducen, no se completan y
no se estiman. Sí se dispone de `mvn` y `curl`, usados para las comprobaciones propias de
Security.

| Comprobación | Comando / lectura | Resultado |
|---|---|---|
| Commit declarado en E1 | `grep -nE '\b[0-9a-f]{40}\b' docs/evidence/E1-HIST-002.md` → `:3` `d2502de7eccd97323868f08bf473f2832a42b7a2` (los otros dos hashes de 40 hex son `GitCommit` de `containerd` en `:26` y `commit` de `osv-scanner` en `:202`, no commits del repositorio) | Un único `git rev-parse HEAD`; coincide con `git rev-parse d2502de` (`docs: add DESIGN-005 (HIST-005)`) |
| Diferencia E1 → HEAD en artefactos evaluados | `git diff --stat d2502de..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/src backend/pom.xml frontend` | **vacío** → evidencia **válida** para los artefactos revisados |
| Diferencia E1 → HEAD (todos) | `git diff --name-only d2502de..HEAD` | `docs/evidence/E1-HIST-002.md`, `docs/reports/VALIDATION-005.md` (solo `docs/`, criterio de validez 2 de DESIGN-005 §2) |
| Una sola ejecución / sin restos | `grep -nE '4de421c\|4e3dc96\|dca4bdd' docs/evidence/E1-HIST-002.md` → sin coincidencias (`rc=1`); fichero de 219 líneas | 0 restos de ejecuciones anteriores |
| Versiones del motor (CA1) | E1 `:6-32` `docker version` (cliente y servidor 29.8.1, Docker Desktop 4.93.0); `:33` `Docker Compose version v5.5.1` | Presentes |
| Estado del árbol en la captura | E1 `:4` `?? run-E1.ps1`; `:5` `Test-Path .env` → `False` | Guion auxiliar no versionado («local, no versionado», DESIGN-005 §1); sin `.env` en el árbol medido (VAL-004 de VALIDATION-005) |
| Metadatos de la imagen (CA2) | E1 `:76` `sha256:96526e50…b142`; `:77` `["app-house-backend@sha256:96526e50…b142"]` (JSON literal); `:78` `358923914` B; `:79` `app-house-backend:0.1.0 359MB` | `Id` coincide con el `manifest list` exportado en `:67` y con `docker history` `:182`; valores registrados tal cual (RSK-054) |
| Log de sondas (CA3) | E1 `:88` `.State.Health` con `Status: healthy`, `FailingStreak: 0`, transición `ExitCode 1` → `ExitCode 0`, última sonda `End` `12:53:08.301` frente a `StartedAt` `12:52:57.760` (`:90`, 10,54 s) | Volcado contemporáneo (no cientos de segundos después), tras el encabezado textual `=== [3.1] … ===` |
| Recursos y OOM (CA4) | E1 `:92-93` stats en arranque (139,6 MiB/512 MiB, 18 PIDs); `:97-99` `unless-stopped 0 false running healthy`, `536870912 256`, `false`; `:120-121` stats bajo petición (167,4 MiB/512 MiB, 29 PIDs); `:127-128` `false 0 running healthy` / `false` | Límites efectivos 512 MiB y 256 PIDs; consumo ≤ 33 % de memoria y 29/256 PIDs; sin OOM ni reinicios |
| Endurecimiento efectivo | E1 `:130-132` `uid=10001(app)`, `/tmp` escribible, `/app` `Read-only file system`; `:136-180` `docker compose config` (sin secretos); `:182-198` `docker history` | Coherente con `backend/Dockerfile` y `docker-compose.yml` versionados; sin secretos en la evidencia |
| Escaneo OSV de la imagen final | E1 `:200` `osv-scanner version: 2.7.1`; `:206-220` `Scanning image "app-house-backend:0.1.0"` → `No issues found` | Resultado registrado por la persona; criterio duro de Security (`0` vulnerabilidades críticas/altas en la imagen) |
| Formato de la evidencia | `grep -c '^```' docs/evidence/E1-HIST-002.md` → `0`; `grep -n '^#'` → solo `:1`; título `## E1-HIST-002 REpeticion para HIST-005 (2026-12-16)` | **No conforme** a DESIGN-005 §2 (sin bloques de código ni encabezados por paso). Ya registrado como **VAL-002 (Media)** en VALIDATION-005; no afecta a los datos y no se duplica como hallazgo SEC |

## Resumen

Revisión de seguridad de HIST-005 sobre `80ad06e`. La historia no modifica código de aplicación,
`backend/pom.xml`, `frontend/`, `backend/Dockerfile`, `backend/.dockerignore`,
`docker-compose.yml`, `.env.example`, `.gitattributes` ni `.gitignore`: define el guion E1 limpio
en DESIGN-005 y versiona la ejecución limpia de la persona en `docs/evidence/E1-HIST-002.md`.
No cambian imágenes base, versiones, límites ni endurecimiento (`DESIGN-005.md:83-96`, `:413-419`).

**Resultado: Aprobado.** No hay vulnerabilidades críticas, ni secretos hardcodeados, ni
credenciales expuestas, ni datos sensibles en logs. La evidencia E1 es válida para los artefactos
del commit revisado (commit declarado `d2502de`, `git diff` vacío en los artefactos evaluados,
una sola ejecución sin restos). Los 101 artefactos Maven del árbol resuelto no tienen avisos en
OSV (consulta de control con 8 avisos) y `osv-scanner scan image` informa `No issues found`
según la evidencia aportada por la persona. SonarQube: `OK`, 0 vulnerabilidades, hotspot
`java:S3752` en `REVIEWED`/`SAFE`. Queda un hallazgo Bajo heredado y no bloqueante (SEC-001,
dependencias del BOM desactualizadas sin vulnerabilidad conocida, fuera del alcance de HIST-005).
La valoración global y la decisión final corresponden a Review.

### Estado de hallazgos heredados que conciernen a esta revisión

| Hallazgo previo | Origen | Estado tras esta revisión |
|---|---|---|
| SEC-001 (Baja): dependencias gestionadas por el BOM del padre `spring-boot-starter-parent 4.2.0` con versiones posteriores sin vulnerabilidad conocida | SECURITY-004 | **Abierto** (no pertenece a HIST-005): `backend/pom.xml` no cambia (`git diff --stat master..HEAD -- backend/pom.xml` vacío); `mvn -B versions:display-dependency-updates` sigue informando «No dependencies in Dependencies have newer versions.» y 917 líneas con versión posterior en «Dependency Management»; `versions:display-parent-updates`: «The parent project is the latest version»; OSV sobre 101 artefactos: 0 avisos |
| SEC-002 y SEC-003 (Bajas) | SECURITY-002 | **Cerrados** en SECURITY-004 (evidencia E0 con commit y `.dockerignore` con `.env`/`*.env`); siguen vigentes: `backend/.dockerignore:12-14` mantiene `.env` y `*.env`; `docs/evidence/E1-HIST-002.md` declara un único commit |

## Revisión realizada

### Autenticación

**No aplica por diseño; riesgo aceptado.** HIST-005 no modifica código de aplicación
(`DESIGN-005.md:83-96` excluye `backend/src/**`, `backend/pom.xml`, `application*.yml` y
`frontend/**`). La aplicación hereda la exclusión de seguridad de usuarios de DESIGN-001:
«Seguridad de usuarios (autenticación/autorización); el endpoint es público por diseño»
(`DESIGN-001.md:63`) y «Autenticación | Ninguna (seguridad de usuarios excluida del alcance)»
(`DESIGN-001.md:168`). Se verificó por lectura que `backend/pom.xml` no declara
`spring-boot-starter-security` (dependencias en `backend/pom.xml`) y que el único recurso
funcional es `GET /api/v1/ping`, público por diseño. Riesgo aceptado citando el diseño; se reabre
si en el futuro se añaden endpoints con datos o cambia el alcance.

### Autorización

**No aplica por diseño; riesgo aceptado** por la misma exclusión (`DESIGN-001.md:63,168`;
`DESIGN-005.md:83-96`). No hay recursos protegidos ni identidades en el alcance. La superficie
expuesta no cambia respecto a SECURITY-004:

- Actuator expone solo `health,info` (`backend/src/main/resources/application.yml:8-12`) y
  springdoc está deshabilitado por defecto (`application.yml:18-23`).
- `docker-compose.yml:10` publica el puerto en `${APP_BIND_ADDR:-127.0.0.1}`; el contenedor usa
  `read_only: true` (`docker-compose.yml:23`), `cap_drop: [ALL]` (`:26-27`),
  `no-new-privileges:true` (`:28-29`), `tmpfs` con `noexec,nosuid` (`:24-25`) y usuario
  `10001:10001` (`backend/Dockerfile`, `USER 10001:10001`).
- `backend/.dockerignore:12-14` excluye `.env` y `*.env` del contexto de build. La evidencia E1
  confirma el endurecimiento efectivo (`uid=10001(app)`, `/app/probe` → `Read-only file system`,
  `:130-132`) y limites `536870912` B / `256` PIDs (`:98`).

No se crea hallazgo. Se mantiene como **riesgo aceptado por diseño** la limitación de `*.env` a
la raíz del contexto (RSK-043 de DESIGN-004): no hay ningún `*.env` en `backend/`
(`find backend -maxdepth 2 \( -name '.env' -o -name '*.env' \)` sin salida).

### Gestión de secretos

Búsquedas ejecutadas en esta revisión (2026-12-16):

```bash
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9]{20,}' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (rc=1)

grep -InE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  backend/.dockerignore backend/Dockerfile backend/pom.xml docker-compose.yml .env.example \
  docs/operations/despliegue.md docs/design/DESIGN-005.md docs/evidence/E1-HIST-002.md \
  .gitattributes .gitignore
# -> sin coincidencias (rc=1)

git ls-files | grep -E '(^|/)\.env'
# -> .env.example (único fichero; no hay .env versionado)
find backend -maxdepth 2 \( -name '.env' -o -name '*.env' \) -print
# -> sin salida

grep -nE '^(ARG|ENV)' backend/Dockerfile
# -> sin salida (rc=1)

grep -nEi "password|passwd|secret|token|api[_-]?key|credential" docs/evidence/E1-HIST-002.md
# -> solo :129 "=== [7] Endurecimiento, configuracion efectiva y secretos ===" (encabezado del paso)
```

`.env.example` solo contiene variables no sensibles (`APP_BIND_ADDR`, `APP_HOST_PORT`,
`APP_IMAGE_TAG`, `JAVA_TOOL_OPTIONS`); `.gitignore` excluye `.env`; `docker-compose.yml:11-13`
solo declara `SERVER_PORT` y `JAVA_TOOL_OPTIONS`; `backend/Dockerfile` no declara `ARG`/`ENV`.
La evidencia E1 (`docker compose config`, `:136-180`) muestra solo `JAVA_TOOL_OPTIONS: ""`,
`SERVER_PORT: "8080"`, red y límites, y `docker history` (`:182-198`) no expone variables
sensibles. El directorio local del operador aparece en `docker compose config` (`:140`,
`C:\Trabajo\workspace-docker\app-house\backend`): es una ruta de build, no una credencial. No hay
secretos hardcodeados.

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos |
| Configuración y despliegue | Sin hallazgos |
| Documentación y evidencia E1 | Sin hallazgos |

### Dependencias

| Tipo | Herramienta y comando | Resultado |
|------|-----------------------|-----------|
| Vulnerables (Maven) | `mvn -B -o dependency:tree` en `backend/` (102 entradas, 101 artefactos únicos de terceros, incluidas transitivas y de test; la raíz `com.apphouse:app-house-backend` no se consulta) + OSV.dev `POST https://api.osv.dev/v1/querybatch` (ecosistema `Maven`) | **0 artefactos con avisos**. Consulta de control `org.apache.logging.log4j:log4j-core:2.14.1` → **8 avisos** (p. ej. `GHSA-jfh8-c2jp-5v3q`, `GHSA-6hg6-v5c8-fphq`), por lo que el resultado vacío es válido |
| Vulnerables (imagen final) | E1-HIST-002 (aportado por la persona): `osv-scanner 2.7.1` `scan image app-house-backend:0.1.0` → `No issues found` (`:220`) | Criterio duro cumplido; evidencia válida para los artefactos del commit revisado |
| Desactualizadas (sin vulnerabilidad conocida: severidad Media o Baja) | `mvn -B versions:display-dependency-updates` y `mvn -B versions:display-parent-updates` en `backend/` (2026-12-16) | «No dependencies in Dependencies have newer versions.»; en «Dependency Management» (BOM del padre Spring Boot 4.2.0) 917 líneas con versión posterior, p. ej. `logback-classic`/`logback-core 1.6.6 -> 1.6.8`, `jackson-databind 2.21.8 -> 2.23.1`; padre 4.2.0: «The parent project is the latest version» → **SEC-001 (Baja, heredado)** |

Detalle:

- `mvn -B -o dependency:tree` terminó con `BUILD SUCCESS` (7,6 s). OSV devolvió 101 resultados
  (uno por artefacto) sin avisos.
- No se ejecutó OWASP Dependency-Check; OSV.dev sobre el árbol resuelto es la alternativa
  admitida por el procedimiento, con consulta de control positiva.
- No hay cambio de versiones ni de imágenes en HIST-005: `backend/pom.xml` y
  `backend/Dockerfile` no cambian (`git diff` vacío frente a `master`); los digests fijados en
  `backend/Dockerfile` (`maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…8278320`,
  `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…4af474`) son los que muestra la
  evidencia E1 (`:48-53`).
- **Frontend:** `frontend/` solo contiene `.gitkeep`; no hay `package.json` ni dependencias npm.

### Validaciones de entrada

**Sin hallazgo.** HIST-005 no añade ni modifica endpoints ni código de aplicación
(`DESIGN-005.md:83-96`). El único endpoint (`GET /api/v1/ping`) no recibe cuerpo ni parámetros;
`spring-boot-starter-validation` está declarado (`backend/pom.xml:35-36`) y
`GlobalExceptionHandler` trata `MethodArgumentNotValidException`
(`GlobalExceptionHandler.java:45-52`) y `ConstraintViolationException` (`:54-63`). No hay puntos
de entrada con entrada de usuario que exijan `@Valid` en el alcance
(`grep -rn "@Valid" backend/src/main/java` sin coincidencias).

### Exposición de datos y logs

**Sin hallazgo.**

- **Logs.** El único registro en código de producción sigue siendo
  `GlobalExceptionHandler.java:92`: `log.error("Unhandled exception processing {}",
  request.getRequestURI(), ex)`. Registra la URI de la petición y la traza en el log del
  servidor, no cabeceras, cuerpo, credenciales ni datos de usuario; la traza no se incluye en la
  respuesta (`:93-94`). HIST-005 no añade logs.
- **Respuestas de error.** `ErrorResponse` expone `code`, `message`, `details`, `timestamp` y
  `path`; `ApiErrorController` devuelve mensajes fijos sin traza ni Whitelabel.
- **Superficie expuesta.** Actuator solo `health,info` (`application.yml:8-12`), springdoc
  deshabilitado por defecto (`application.yml:18-23`), puerto enlazado a `127.0.0.1` por defecto
  (`docker-compose.yml:10`) y contenedor endurecido (`docker-compose.yml:23-29`). La evidencia
  E1 no contiene logs de aplicación con datos, solo salidas de build, inspección y OSV.
- `backend/.dockerignore:12-14` excluye `.env` y `*.env`; el `Dockerfile` no copia `.env` y no
  declara `ARG`/`ENV`.

### Gestión centralizada de errores

| Capa | Resultado |
|------|-----------|
| Backend (`@RestControllerAdvice`) | **Correcto**: `GlobalExceptionHandler` está anotado con `@RestControllerAdvice` (`GlobalExceptionHandler.java:26`) y cubre 400 (`MethodArgumentNotValidException`, `ConstraintViolationException`, `HttpMessageNotReadableException`, líneas 45-69), 404 (`NoResourceFoundException`, líneas 71-75), 405 (`HttpRequestMethodNotSupportedException`, líneas 77-81), 415 (`HttpMediaTypeNotSupportedException`, líneas 83-88) y 500 (`Exception`, líneas 90-94) con mensajes fijos y sin traza. `ApiErrorController` (`ApiErrorController.java:20,36`) centraliza el despacho `/error` y devuelve el mismo `ErrorResponse`. Sin cambios en HIST-005; VALIDATION-005 registró 29/29 pruebas en verde |
| Frontend (HTTP Interceptor y ErrorHandler) | **No aplica**: `frontend/` solo contiene `.gitkeep` (sin código Angular); DESIGN-005 excluye `frontend/**` |

### Hotspot y Quality Gate de SonarQube

Consultado en esta iteración contra `http://sonarqube:9000` con `SONAR_TOKEN` del entorno (sin
imprimir su valor; autenticación básica):

| Comprobación | Endpoint | Resultado real |
|---|---|---|
| Estado del servidor | `GET /api/system/status` | `9.9.8.100196`, `status: UP` (HTTP 200) |
| Quality Gate | `GET /api/qualitygates/project_status?projectKey=app-house-backend` | `status: OK`; `new_security_rating = 1`, `new_security_hotspots_reviewed = 100.0`, `new_coverage = 98.2`, `new_duplicated_lines_density = 0.0` |
| Vulnerabilidades | `GET /api/issues/search?componentKeys=app-house-backend&types=VULNERABILITY` | `total: 0` |
| Issues (cualquier tipo) | `GET /api/issues/search?componentKeys=app-house-backend` | `total: 0` |
| Medidas | `GET /api/measures/component?component=app-house-backend&metricKeys=vulnerabilities,security_hotspots_reviewed,security_rating,coverage` | `vulnerabilities = 0`, `security_hotspots_reviewed = 100.0`, `security_rating = 1.0`, `coverage = 94.6` |
| Hotspot `java:S3752` | `GET /api/hotspots/search?projectKey=app-house-backend` | 1 hotspot en `ApiErrorController.java:38`, `status: REVIEWED`, `resolution: SAFE`, justificado en `ApiErrorController.java:28-34`, ADR-005 y DESIGN-003 |

El análisis de SonarQube corresponde al commit `d96d798` (VALIDATION-005, `ANALYSIS SUCCESSFUL`,
CE `AaJ--rIX9t26ygShr6ZK`); entre `d96d798` y `HEAD` (`80ad06e`) solo se añade
`docs/reports/VALIDATION-005.md`, sin cambios de código.

## Vulnerabilidades

| ID | Severidad | Descripción | Acción | Estado |
|----|----|----|----|----|
| SEC-001 | Baja | Dependencias **desactualizadas sin vulnerabilidad conocida** gestionadas por el BOM del padre `spring-boot-starter-parent 4.2.0` (heredado de SECURITY-004): `mvn -B versions:display-dependency-updates` informa «No dependencies in Dependencies have newer versions.», pero en «Dependency Management» propone 917 líneas con versiones posteriores (`logback-classic`/`logback-core 1.6.6 -> 1.6.8`, `jackson-databind 2.21.8 -> 2.23.1`, etc.); `versions:display-parent-updates`: el padre 4.2.0 es la última versión; OSV sobre los 101 artefactos del árbol resuelto: 0 avisos. HIST-005 no cambia `backend/pom.xml` (`DESIGN-005.md:83-96` excluye versiones) | Planificar la actualización del BOM/parches en una historia aparte; no es bloqueante ni pertenece a HIST-005 | Abierto |

No hay vulnerabilidades Críticas, Altas ni Medias abiertas.

## Hallazgos

| Severidad | Cantidad |
|------------|------------|
| Críticos | 0 |
| Altos | 0 |
| Medios | 0 |
| Bajos | 1 (SEC-001) |

Observaciones no bloqueantes ya registradas por Validation y no duplicadas aquí: VAL-001 (Media,
PR #9 sin actualizar con el informe), VAL-002 (Media, formato de `docs/evidence/E1-HIST-002.md`
no conforme a DESIGN-005 §2), VAL-003, VAL-004 y VAL-005 (Bajas).

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen los Quality Gates de `security.md` y `governance.md`. No hay
vulnerabilidades críticas (OSV: 0 avisos en los 101 artefactos del árbol resuelto, con consulta de
control positiva de 8 avisos; `No issues found` en la imagen final `app-house-backend:0.1.0`
según `osv-scanner` 2.7.1 en la evidencia aportada por la persona, válida para los artefactos del
commit revisado: `git diff --stat d2502de..HEAD` vacío en artefactos evaluados; SonarQube: QG
`OK`, 0 vulnerabilidades), no hay secretos hardcodeados ni credenciales expuestas, y no hay datos
sensibles en logs ni en respuestas de error. HIST-005 no modifica código, configuración ni
artefactos de despliegue (solo `docs/`). El único hallazgo (SEC-001, Baja, dependencias del BOM
desactualizadas sin vulnerabilidad conocida) se registra y se evalúa en Review; no bloquea. La
autenticación y autorización de usuarios están excluidas por diseño (`DESIGN-001.md:63,168`;
`DESIGN-005.md:83-96`), registrado como riesgo aceptado. Esta es la iteración 1 de 3.

## Plan de remediación

- **SEC-001 (Baja):** planificar en un cambio aparte la actualización del padre Spring Boot/BOM o
  de los parches que gestiona cuando exista una historia que lo cubra; no pertenece al alcance de
  HIST-005 y no hay vulnerabilidad conocida que lo haga urgente.
- **Riesgo aceptado (diseño):** mantener la exclusión de seguridad de usuarios mientras no
  cambie el alcance (DESIGN-001) y la limitación de `*.env` a la raíz del contexto (RSK-043 de
  DESIGN-004).
- **Persona / Validation (VAL-002):** reencuadrar `docs/evidence/E1-HIST-002.md` según
  DESIGN-005 §2 (título canónico, encabezados y bloques de código) sin re-ejecutar ni alterar los
  datos; y actualizar la PR #9 con los informes (VAL-001). No es requisito de Security para
  aprobar, ya que la integridad de los datos está acreditada.
- **Documentation / DevOps:** citar `docs/evidence/E1-HIST-002.md` como aportada por la persona y
  esta revisión al publicar el guion/resultados en `docs/operations/despliegue.md` y emitir
  `DEPLOYMENT-005`; no alterar imágenes, versiones ni límites.
- **Sin acciones bloqueantes para HIST-005.** Security no devuelve el Loop a ningún Harness.
