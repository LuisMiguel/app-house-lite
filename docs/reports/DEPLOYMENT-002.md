# DEPLOYMENT-002

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | DEPLOYMENT-002 |
| Loop | Feature |
| Fase | **B — verificación y cierre** (DESIGN-002 y ADR-002 parten DevOps en dos fases; la Fase A ya creó los artefactos) |
| Elemento de origen | HIST-002 — Despliegue del backend (`docs/backlog/HIST-002.md`) |
| DESIGN | DESIGN-002 (iteración 8, aprobada el 2026-12-13) + ADR-002 y ADR-004 |
| Pull Request / rama | **No existe PR.** Rama `feature/HIST-002-deployment` sin upstream (`git branch -vv`); `git ls-remote --heads origin` solo devuelve `master` y `feature/HIST-001-backend-skeleton` (DEP-002) |
| Commit revisado | `6d1828e345ca9b7e4caa5e502b0801e4685ccf1e` (`6d1828e docs: record addendum convalidation in DESIGN-002 (HIST-002)`), HEAD de la rama |
| Commit medido por E1 | `dca4bdd543b4a0f7fd3028966342e35a117f9b45` (ejecución completa de los pasos 0-9) |
| Iteración | 1 |
| Fecha | 2026-12-14 |

Entradas: DESIGN-002 (iteración 8, aprobada), ADR-002 y ADR-004, VALIDATION-002 (iteración 3,
**Aprobada**), SECURITY-002 (iteración 1, **Aprobada**) y la evidencia aportada por la persona
`docs/evidence/E0-HIST-002.md` y `docs/evidence/E1-HIST-002.md`. El cambio es exclusivamente de
operación: `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend` devuelve vacío.
No se modifica ningún artefacto de despliegue en esta iteración; solo se emite este informe.

## Entorno revisado

| Servicio | Versión / imagen | Aplica |
|----------|------------------|--------|
| Docker | **No medido.** E1 no incluye `docker version` (VAL-007) y este contenedor de agentes no tiene Docker (`command -v docker` sin salida). Comando para medirlo: `docker version` | Sí |
| Docker Compose | **No medido.** E1 no incluye `docker compose version` (VAL-007). Comando: `docker compose version` | Sí |
| PostgreSQL | No aplica: excluido en DESIGN-002 «Excluido» (`docs/design/DESIGN-002.md:146`) | No |
| Redis (solo si el diseño lo incluye) | No aplica: excluido en DESIGN-002 «Excluido» (`docs/design/DESIGN-002.md:147`) | No |
| SonarQube | `9.9.8.100196`; `GET http://sonarqube:9000/api/system/status` → HTTP 200 `{"status":"UP",…}` (medido en esta iteración) | Sí (herramienta de métricas) |
| Imagen de aplicación desplegada | `app-house-backend:0.1.0`; Id `fb6f6ac10603d656fb46de7f5d0e1c0a9e23fc078b54767f4da4902bf9877d29` (`docs/evidence/E1-HIST-002.md:50`); 358 751 801 B / 359 MB (E1:257-259) | Sí |
| Imagen runtime endurecida (E0-bis) | `app-house-backend:runtime-hardened`; Id `sha256:fa6ea92c15c84b3052b96dfc6716c73b5aeb7a56588284dc8aeca9bf5595e977`; 358 751 685 B (E0-HIST-002, sección E0-bis) | Sí (verificación) |

## Reproducibilidad

**Sí, el entorno se reconstruye desde los ficheros versionados**, con dos matices registrados abajo.

Artefactos versionados (todos presentes en `HEAD`; `git ls-files`):

| Artefacto | Contenido comprobado | Evidencia |
|---|---|---|
| `backend/Dockerfile` | Multi-stage. Build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…78320` (línea 9); runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…4af474` (línea 23); `apk upgrade --no-cache` y usuario `10001` (líneas 27-30); `USER 10001:10001` (línea 37); `EXPOSE 8080` (línea 39); `ENTRYPOINT` exec (línea 42). Sin `latest` ni etiquetas de familia; digests idénticos a E0 | `backend/Dockerfile:9,23,27-30,37,39,42` |
| `backend/.dockerignore` | Contexto mínimo (`target/`, `.mvn/`, logs, IDE) | `backend/.dockerignore:1-10` |
| `docker-compose.yml` | Servicio único `backend`, contexto `./backend` (líneas 6-8), publicación `127.0.0.1:8082:8080` (línea 10), health check de readiness (líneas 14-19), `restart: unless-stopped` (20), límites (21-22), endurecimiento (23-29), rotación de logs (30-34) | `docker-compose.yml:1-34` |
| `.env.example` | Solo variables no sensibles con valores por defecto (`APP_BIND_ADDR=127.0.0.1`, `APP_HOST_PORT=8082`, `APP_IMAGE_TAG=0.1.0`, `JAVA_TOOL_OPTIONS=`) | `.env.example:9,13,16,20` |
| `.gitattributes` | EOL `LF` para `Dockerfile`, `*.dockerignore`, `*.yml`, `*.yaml`, `.env.example` | `.gitattributes:2-6` |
| `.gitignore` | `.env` excluido (además de `backend/target`) | `.gitignore:1,4` |

Comprobaciones ejecutadas en esta iteración:

| Comprobación | Comando | Resultado |
|---|---|---|
| EOL efectivo | `git check-attr text eol -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example` | `text: set`, `eol: lf` en los cuatro |
| Bytes reales en índice y árbol | `git ls-files --eol …` | `i/lf w/lf` en todos (0 CRLF) |
| Arranque sin `.env` | E1 paso 2 (persona): `Test-Path .env` | `False` (E1:260); todas las variables tienen `${VAR:-valor}` (`docker-compose.yml:5,10,13`) |
| Ningún artefacto fuera de alcance | `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend` | vacío |
| Build y arranque reales | E1 pasos 1-4 (persona) | build `113,3934683 s`; `up -d --force-recreate` → `healthy` en `7,8616381 s` (E1:253,277) |

**Matiz 1 — reproducibilidad «por digest registrado», no bit a bit.** `RUN apk upgrade --no-cache`
(`backend/Dockerfile:27`) hace que la imagen dependa del estado del repositorio de Alpine en el momento
del build: dos builds del mismo commit pueden diferir. Es una decisión aprobada (ADR-004, riesgo RSK-017)
y está documentada en `docs/operations/despliegue.md` §8. Se mitiga registrando en cada despliegue
`git rev-parse HEAD` + Id y tamaño de la imagen; E1 registra el Id `fb6f6ac…` y el tamaño. Ver DEP-007.

**Matiz 2 — versión del motor.** El `Dockerfile` exige BuildKit por los cache mounts de Maven
(`backend/Dockerfile:2,15,19`) y Compose usa `name:` (v2). E1 no declara `docker version` ni
`docker compose version`, así que las versiones del motor con las que se acreditó la reproducibilidad
no están fijadas por evidencia. Ver DEP-001.

### Evidencia aportada por la persona y aplicabilidad al commit revisado

E0 y E1 están versionados (`git ls-files docs/evidence`). No se reproducen aquí ni se completan: este
entorno no tiene Docker, Compose ni `osv-scanner` (`command -v docker`, `command -v docker-compose`,
`command -v osv-scanner` sin salida en esta iteración).

| Bloque de E1 | HEAD declarado | `git diff --stat <commit>..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` |
|---|---|---|
| Pasos 0-9 (ejecución completa, la que sostiene las métricas) | `dca4bdd543b4a0f7fd3028966342e35a117f9b45` | **vacío** |
| Repetición de recuperación | `4e3dc963177caff74bc5948e3cf43463fe0f827d` | **vacío** |
| Primera ejecución | `4de421c0e7f037f2fe88425bbf71ec2168f42674` | **vacío** |

`dca4bdd` es ancestro de `HEAD` (`git merge-base --is-ancestor`). `git diff --stat dca4bdd..HEAD` solo
toca `docs/` (DESIGN-002, ADR-004, E1, SECURITY-002, VALIDATION-002, `docs/operations/despliegue.md`).
Conclusión: **la evidencia es válida para los artefactos evaluados**.

E0 aporta tags exactos, digests y OSV de las bases (E0:3-13) y E0-bis aporta `No issues found` sobre la
imagen runtime endurecida (`docs/evidence/E0-HIST-002.md`, sección E0-bis). E0-bis no declara el commit
del repositorio construido (DEP-006).

## Observabilidad

| Control | Resultado |
|----------|----------|
| Logs | **Sí.** Salida por stdout con `json-file` y rotación `max-size: 10m` × `max-file: 3` (`docker-compose.yml:30-34`); sin ficheros de log dentro del contenedor (raíz `read_only`). E1 muestra logs de arranque de Spring Boot por consola (E1:211-227) |
| Métricas | **No hay endpoint de métricas de runtime.** Actuator expone solo `health,info` (`backend/src/main/resources/application.yml:9-12`) y springdoc está deshabilitado por defecto (`application.yml:18-23`). Es una decisión aprobada del diseño. Ver recomendación |
| Health Checks (por servicio) | **Sí.** Un único servicio (`backend`) con health check de readiness: `wget` de busybox contra `http://127.0.0.1:8080/actuator/health/readiness`, `interval 10s`, `timeout 3s`, `retries 5`, `start_period 60s` (`docker-compose.yml:14-19`). Una sola definición: el `Dockerfile` no declara `HEALTHCHECK` (`backend/Dockerfile:41`). E1: estado `healthy`, sondas con `ExitCode 0`, `FailingStreak 0` (E1:283,372) |
| Endpoint de salud | Actuator con sondas `readiness`/`liveness` (`application.yml:13-16`); E1 paso 5: `/actuator/health/readiness` → `{"status":"UP"}` (E1:288) |

## Seguridad operativa

| Control | Resultado |
|----------|----------|
| Secrets (imágenes, Compose, scripts) | **Ninguno.** Búsqueda `grep -rniE "password|passwd|pwd|secret|token|api[_-]?key|credential|BEGIN … PRIVATE KEY"` en `Dockerfile`, `*.yml`, `*.yaml`, `.env.example`, `.dockerignore`, `.gitattributes` (excluyendo `docs/`, `.git`, `target`, `node_modules`): única coincidencia, un comentario de `.env.example:3` («no contiene secretos»). `sync-framework.ps1` (script de sincronización del framework, no de despliegue): sin coincidencias. `docker history` de E1 (E1:141-159) no muestra `ARG`/`ENV` con credenciales ni `COPY .env` |
| `.env` fuera de Git | `.gitignore:4` excluye `.env`; `.env.example` no contiene valores reales; `.env` no está versionado (`git ls-files` solo devuelve `.env.example`) |
| Variables | Por entorno, con valores por defecto: `SERVER_PORT=8080`, `JAVA_TOOL_OPTIONS` (`docker-compose.yml:11-13`); `${APP_BIND_ADDR:-127.0.0.1}`, `${APP_HOST_PORT:-8082}`, `${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5,10`). `docker compose config` (E1:306-351) confirma la configuración efectiva |
| Exposición de red | Un único puerto publicado, atado a `127.0.0.1` por defecto (`docker-compose.yml:10`); E1: `127.0.0.1:8082` (E1:286) y `docker port` `8080/tcp -> 127.0.0.1:8082` (E1:58). Red `default` del propio proyecto (E1:349-351) |
| Usuario y capacidades | Usuario `10001` sin shell (`backend/Dockerfile:29-30,37`); E1: `uid=10001(app) gid=10001(app) groups=10001(app)` (E1:294). `cap_drop: ALL`, `no-new-privileges:true` (`docker-compose.yml:26-29`) |
| Sistema de ficheros | `read_only: true` con `tmpfs /tmp` (`noexec,nosuid,size=64m`) (`docker-compose.yml:23-25`); E1: `tmp-ok` y `touch: cannot touch '/app/probe': Read-only file system` (E1:295-296) |
| Recursos | `mem_limit: 512m`, `pids_limit: 256` (`docker-compose.yml:21-22`); efectivos en E1: `536870912 256` (E1:303-304) |
| Versiones fijadas | Tag exacto + digest en ambas bases (`backend/Dockerfile:9,23`), idénticos a E0; etiqueta de aplicación `0.1.0`, nunca `latest` (`docker-compose.yml:5`) |
| `.dockerignore` | No excluye `.env`/`*.env` del contexto de build. Sin exposición real (el `Dockerfile` solo copia `pom.xml`, `src/` y el jar, y `.env` está fuera de Git); defensa en profundidad pendiente (DEP-005) |

## Recuperación ante fallos

La estrategia está documentada y su política efectiva está acreditada por E1; la demostración en
ejecución es **documental** por decisión aprobada (DESIGN-002 iteración 6, RSK-022 aceptado el
2026-12-13), y así se registra.

| Aspecto | Implementación | Evidencia |
|---|---|---|
| Reinicio del proceso | `restart: unless-stopped`: reinicia ante fallo del proceso y al arrancar el demonio/host, sin resucitar paradas manuales | `docker-compose.yml:20`; política efectiva `unless-stopped` en E1:50,283,344 |
| Fallo de salud | Contenedor `unhealthy` visible en `docker compose ps`/`inspect`; Compose no lo reinicia por salud | `docker-compose.yml:14-19`; E1:283 |
| Persistencia | Ninguna: el backend no tiene estado y no se declaran volúmenes | `docker-compose.yml:1-34` (sin `volumes`); DESIGN-002:318 |
| Recuperación tras caída del host | `docker compose up -d --wait` reconstruye desde la imagen | `docs/operations/despliegue.md` §7 |
| Reversión | Fijar `APP_IMAGE_TAG` anterior y `docker compose up -d --wait`; sin migraciones | `docker-compose.yml:5`; guía §7 |
| Pérdida de logs | Acotada por rotación `10m × 3`; logs locales no persistentes (fuera de alcance la agregación) | `docker-compose.yml:30-34` |

No se exige demostrar el reinicio: matar el PID 1 desde dentro no es viable (PID 1 protegido en su
namespace, contenedor no root y `cap_drop: ALL`) y `docker kill`/`stop` son paradas manuales que con
`unless-stopped` no reinician. El intento de E1 (`kill -9 1`) es inconcluso por eso y no se usa como
prueba (E1:228-231,291). El riesgo de que el reinicio automático no funcione queda en RSK-022 (Media,
aceptado). Comprobación opcional no bloqueante: reiniciar el motor de Docker y confirmar
`running`/`healthy` sin intervención, registrándolo en la evidencia.

## Herramienta de métricas

**SonarQube operativa y accesible para Validation.** `GET http://sonarqube:9000/api/system/status` →
HTTP 200 `{"status":"UP"}` (`9.9.8.100196`). Con el token del entorno (autenticación básica) la API
responde: `GET /api/measures/component?component=app-house-backend` → HTTP 200 con `coverage 86.0`,
`duplicated_lines_density 0.0`, `complexity 35`. El Quality Gate del proyecto figura en `ERROR` por
`new_security_hotspots_reviewed` (hotspot heredado `java:S3752` de `ApiErrorController`), ya registrado
como VAL-005 de VALIDATION-002 y SEC-004 de SECURITY-002; no lo introduce HIST-002 (sin cambios Java),
Validation ya lo conoce y no forma parte del Quality Gate de DevOps. Nota: con `Authorization: Bearer`
la medida devuelve HTTP 401 en esta iteración; con autenticación básica devuelve 200, así que la
herramienta es accesible, pero conviene documentar el método de autenticación en la guía de Validation.

## Rendimiento

Observaciones **estáticas** (no se estiman tiempos ni tamaños; las cifras que aparecen son de E1):

- **Multi-stage**: la imagen final solo contiene el JRE, el jar (`COPY … 27.8MB`, E1:145) y el resultado
  del `apk upgrade` (`13.4MB`, E1:147); no incluye Maven, JDK ni código fuente (`backend/Dockerfile:34-35`).
  Tamaño final medido: **358 751 801 B / 359 MB** (E1:257-259).
- **Caché de build**: `RUN --mount=type=cache,target=/root/.m2` para `dependency:go-offline` y `package`
  (`backend/Dockerfile:15-20`), lo que acelera builds incrementales; el build medido es limpio
  (`--no-cache`), 113,3934683 s (E1:253).
- **Memoria de la JVM**: `-XX:MaxRAMPercentage=75.0` (`backend/Dockerfile:42`) sobre `mem_limit: 512m`;
  el heap queda acotado por esa fracción y el estado `healthy` se alcanza en la ventana medida
  (`Up 7 seconds (healthy)`, E1:282). **Consumo real de CPU/memoria no medido** (no hay `docker stats` en
  E1): comando `docker stats --no-stream app-house-backend-1`. Ver DEP-003.
- **Arranque**: E1 registra `Started Application in 2.489 seconds` en la ejecución de recuperación
  (E1:223); `start_period: 60s` deja margen amplio. No se usa como métrica de CA5 (la de CA5 es el
  despliegue completo, 7,8616381 s).
- **Rotación de logs**: acota el crecimiento en disco (`10m × 3`).

## Métricas

Todas las cifras proceden de `docs/evidence/E1-HIST-002.md`, **aportada por la persona** (Docker Desktop
en Windows), ejecución completa de los pasos 0-9 sobre `dca4bdd`. No se estima ningún valor.

| Métrica | Valor |
|---------|-------|
| Tiempo de build (`docker compose build --no-cache`, cronometrado una vez) | **113,3934683 s** (E1:253) |
| Tiempo de despliegue (`up -d --force-recreate` → primer `healthy` por sondeo cada 500 ms) | **7,8616381 s** (E1:277), coherente con `Created 2026-12-13T19:57:13.639641148Z` / `StartedAt 19:57:13.906085527Z` (E1:278) y con `Up 7 seconds (healthy)` (E1:282) |
| Tamaño de imagen | **358 751 801 B** (359 MB) (E1:257-259); runtime endurecida 358 751 685 B (E0-bis) |
| Servicios monitorizados | **1** (`backend`), con health check de readiness (`docker-compose.yml:14-19`); sin endpoint de métricas de aplicación |
| Consumo de CPU/memoria en ejecución | **No medido.** Comando: `docker stats --no-stream app-house-backend-1` (DEP-003) |
| Versiones de Docker / Compose | **No medido.** Comandos: `docker version`, `docker compose version` (DEP-001) |
| OSV imagen final | `No issues found` (E1:370), `osv-scanner 2.7.1` |
| OSV imagen runtime endurecida (E0-bis) | `No issues found` (E0-HIST-002, sección E0-bis) |
| OSV imagen de build | Informativa: 115 avisos (2 críticas, 30 altas) (E0:313-314); no es la imagen desplegada (ADR-004) |

Las cuatro métricas de operación exigidas (build, despliegue, tamaño y servicios monitorizados) están
presentes en E1; las ausencias de este cuadro son observaciones adicionales, no el supuesto de rechazo
de la Fase B (ver Resultado).

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| DEP-001 | Media | **Versiones del motor no declaradas en la evidencia.** E1 no incluye la salida de `docker version` ni `docker compose version` (paso 0 del guion), de modo que las versiones con las que se acreditó build, despliegue y OSV no están fijadas. No afecta a la reproducibilidad por imágenes fijadas (tag + digest), pero impide acotar requisitos como BuildKit (cache mounts) y Compose v2 (`name:`). Referencia: VAL-007 (Baja). Remedio: añadir ambos comandos al bloque de E1 y repetir la captura | Abierto |
| DEP-002 | Media | **Rama sin publicar y sin Pull Request.** `git branch -vv` no muestra upstream y `git ls-remote --heads origin` solo devuelve `master` y `feature/HIST-001-backend-skeleton`; la tarea 8 del plan de DESIGN-002 (PR al cerrar DevOps) no está hecha. Incumple el Git Standard y la Política de Git de `governance.md`. Referencia: VAL-003. Requiere confirmación humana: `git push -u origin feature/HIST-002-deployment` y `gh pr create --base master --head feature/HIST-002-deployment …` (no ejecutados por este agente) | Abierto |
| DEP-003 | Media | **Consumo de recursos no medido.** No hay `docker stats` en E1, así que no se acredita que `mem_limit: 512m` y `pids_limit: 256` sean suficientes bajo carga (el contenedor arranca y queda `healthy`, E1:282-283). Referencia: RSK-016. Comando: `docker stats --no-stream app-house-backend-1` (y opcional `docker inspect --format "{{.State.OOMKilled}}" …`) | Abierto |
| DEP-004 | Baja | **Digest de la imagen final no registrado.** E1 registra el Id `fb6f6ac…` y el tamaño, pero no un `RepoDigest` de `app-house-backend:0.1.0`; RSK-017 pide registrar Id y digest de la imagen final. Al no publicarse en un registro, el `RepoDigest` puede no existir. Comando: `docker image inspect app-house-backend:0.1.0 --format "{{.Id}} {{json .RepoDigests}}"` | Abierto |
| DEP-005 | Baja | **`.dockerignore` no excluye `.env`/`*.env`** del contexto de build (defensa en profundidad). Sin exposición real: el `Dockerfile` no copia `.env` y está fuera de Git. Referencia: SEC-003. Remedio: añadir `.env` y `*.env` a `backend/.dockerignore:1-10` | Abierto |
| DEP-006 | Baja | **E0-bis no declara el commit del repositorio construido** (solo el `commit` de `osv-scanner`) y se generó sobre una revisión intermedia del `Dockerfile` (aviso `FromAsCasing` sobre `as runtime`, línea 23, frente a `AS runtime` actual). El resultado (`No issues found`) no cambia y el criterio duro queda acreditado por la imagen final de E1 sobre `dca4bdd`. Referencias: VAL-006 y SEC-002. Remedio: incluir `git rev-parse HEAD` en la próxima E0-bis | Abierto |
| DEP-007 | Baja | **Reproducibilidad no bit a bit.** `apk upgrade --no-cache` (`backend/Dockerfile:27`) hace que dos builds del mismo commit puedan diferir. Es una decisión aprobada (ADR-004, RSK-017) y está documentada en `docs/operations/despliegue.md` §8; se mitiga registrando commit + Id + tamaño de cada imagen desplegada. Se registra para que Review lo tenga presente, sin rebajar la decisión | Abierto (decisión aprobada y documentada) |
| DEP-008 | Baja | **Log de sondas del health check no contemporáneo al despliegue.** El volcado de `docker inspect --format "{{json .State.Health}}"` que E1 incorpora (E1:372) se capturó 808,5 s después de `StartedAt` y no contiene la sonda de transición a `healthy`; está versionado (commit `c69b667`) pero no acredita la comprobación literal `End ≈ StartedAt + despliegue`. No invalida la métrica de despliegue (coherente con `Created`/`StartedAt` y con el paso 4) ni el estado `healthy`. Referencia: VAL-011. Remedio: volcar `.State.Health` inmediatamente después del sondeo | Abierto |

## Recomendaciones

- **DEP-001 / DEP-003 (persona con Docker):** añadir al guion de E1 `docker version`,
  `docker compose version` y `docker stats --no-stream`, y repetir la captura antes del merge si Review
  lo considera necesario. No requieren cambios de artefactos.
- **DEP-002 (persona):** publicar la rama y abrir la PR de HIST-002 con confirmación humana
  (`git push -u origin feature/HIST-002-deployment`; `gh pr create --base master
  --head feature/HIST-002-deployment --title "HIST-002: despliegue del backend" --body …`).
- **DEP-004 / DEP-006 (persona):** registrar Id + `RepoDigests` de la imagen final y `git rev-parse HEAD`
  en E1/E0-bis. En E0-bis, usar el `Dockerfile` versionado (`AS runtime`) para eliminar el aviso
  `FromAsCasing`.
- **DEP-005 (DevOps, próxima iteración):** añadir `.env` y `*.env` a `backend/.dockerignore` como
  defensa en profundidad.
- **DEP-008 (persona / DevOps):** volcar el log de sondas justo después del paso 3 y commitear la
  evidencia completa en el mismo estado del árbol; así se cierra VAL-011.
- **Métricas de aplicación (futuro elemento de origen):** Actuator expone solo `health,info`
  (`application.yml:9-12`); si se quiere observabilidad de latencia/errores, añadir Micrometer/Prometheus
  en un cambio con su propio elemento de origen. Fuera del alcance aprobado de HIST-002.
- **Autenticación de SonarQube:** documentar en el flujo de Validation el uso de autenticación básica
  con el token (la API devuelve 401 con `Bearer` y 200 con `-u "$SONAR_TOKEN:"`), para que la lectura de
  métricas sea reproducible por cualquier agente.
- **Limpieza de proceso (no DevOps):** trasladar el cambio de `AGENTS.md` a una rama `chore/*` (VAL-010)
  y normalizar los mensajes de commit del rango (VAL-004); no son defectos del despliegue.

## Resultado

**Resultado: Aprobado**

Motivo: los cuatro criterios de bloqueo del Quality Gate de DevOps se cumplen según la revisión estática
y la evidencia aportada por la persona: no hay secretos en imágenes, Compose ni scripts (búsqueda
ejecutada; `.env` fuera de Git); existe health check por servicio (un servicio, readiness, una sola
definición en Compose); existe estrategia de recuperación documentada y su política efectiva está
acreditada (`unless-stopped`, sin volúmenes, reversión por etiqueta); y el entorno es reproducible desde
los ficheros del repositorio con versiones fijadas por tag exacto + digest, reconstruido en E1 sobre
artefactos idénticos a `HEAD`. Las cuatro métricas de operación están presentes en E1 (build
113,3934683 s; despliegue 7,8616381 s; imagen 358 751 801 B; 1 servicio monitorizado); las ausencias de
DEP-001, DEP-003 y DEP-004 son observaciones adicionales no bloqueantes. No hay hallazgos Críticos ni
Altos abiertos.

Harness de retorno (si Rechazado): — (no procede; si Review rechaza por DEP-002 o por los hallazgos
Medios, el Loop vuelve a DevOps para el cierre documental y a la persona para publicar la rama/PR).

## Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado |
|---|---|---|---|
| 1 | 2026-12-14 | Primera ejecución de DevOps Fase B: Fase A completada, VALIDATION-002 iteración 3 y SECURITY-002 iteración 1 Aprobadas, E1 reejecutada sobre `dca4bdd` | **Aprobado**; DEP-001 a DEP-008 (3 Medias y 5 Bajas, no bloqueantes) |
