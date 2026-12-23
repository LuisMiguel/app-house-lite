# DEPLOYMENT-006

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | DEPLOYMENT-006 |
| Loop | Feature |
| Fase | Fase única documental (DESIGN-006 no define DevOps en dos fases; ADR-007 formaliza el orden no estándar con DevOps en alcance documental) |
| Elemento de origen | HIST-006 — Sincronización de metadatos de PR y normalización de estándar de commits (`docs/backlog/HIST-006.md`) |
| DESIGN | DESIGN-006 (iteración 1, aprobada el 2026-12-17) + ADR-007 |
| Pull Request / rama | PR **#10** — https://github.com/LuisMiguel/app-house/pull/10 (`feature/hist-006-pr-metadata` → `master`) |
| Commit revisado | `2f76dc92670688f5a5c40d5a550bbc93b98af4e3` (`2f76dc9 docs: sync HIST-006 traceability and VAL-002 (HIST-006)`) |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-17 |

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de DevOps |
|---|---|---|---|
| 1 | 2026-12-17 | Primera ejecución de DevOps para HIST-006 (Feature, alcance documental): `VALIDATION-006` iteración 3 Aprobado y `SECURITY-006` iteración 2 Aprobado; HEAD `2f76dc9` | **Aprobado**: sin cambios en `Dockerfile`, `.dockerignore`, `docker-compose.yml`, `.env.example`, scripts, dependencias ni variables de entorno; entorno reproducible, health checks y estrategia de recuperación vigentes sin cambios; sin secretos; Quality Gate de DevOps cumplido; sin hallazgos nuevos de DevOps |

Entradas: DESIGN-006 (iteración 1, aprobada el 2026-12-17) y ADR-007; `VALIDATION-006`
(iteración 3, **Aprobado**, `VALIDATION-006.md:221`) y `SECURITY-006` (iteración 2, **Aprobado**,
`SECURITY-006.md:184`), ambos sin bloqueos. Entry Criteria cumplido.

Alcance revisado en esta iteración: `git diff --name-status origin/master..HEAD` (base `origin/master`
= `c9a28eb`, tip de HIST-005 mergeado) devuelve exclusivamente documentación:
`M docs/adr/ADR-002.md`, `M docs/adr/ADR-003.md`, `M docs/adr/ADR-004.md`, `A docs/adr/ADR-007.md`,
`A docs/design/DESIGN-006.md`, `M docs/operations/despliegue.md`, `A docs/reports/SECURITY-006.md`,
`A docs/reports/VALIDATION-006.md`. El último commit (`2f76dc9`) solo modifica
`docs/design/DESIGN-006.md` y `docs/operations/despliegue.md` (metadatos y trazabilidad de HIST-006;
sin cambios técnicos ni de decisiones). `git diff --stat origin/master..HEAD -- backend/Dockerfile
backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/src
backend/pom.xml frontend docs/api` está **vacío** (0 bytes). Árbol de trabajo limpio
(`git status --porcelain` sin salida) antes de crear este informe.

### Evidencia aportada por la persona

No existe `docs/evidence/E0-HIST-006.md` ni `docs/evidence/E1-HIST-006.md` (`ls docs/evidence/` →
`E0-HIST-002.md`, `E0-HIST-003.md`, `E0-HIST-004.md`, `E1-HIST-002.md`). Es coherente con
`DESIGN-006.md:266-269` y `:425` (HIST-006 no construye imágenes, no usa Compose, no arranca contenedores
y no modifica artefactos de despliegue; no hay guion Windows ni evidencia `E0/E1` aplicable). No hay
commit E1 de HIST-006 que contrastar y no se estima ningún valor.

Como contexto operativo heredado, `docs/evidence/E1-HIST-002.md` (aportada por la persona, ejecución
limpia de HIST-005; commit declarado `d2502de7eccd97323868f08bf473f2832a42b7a2`, `E1-HIST-002.md:5`)
sigue siendo válida para los artefactos de despliegue actuales porque
`git diff --stat d2502de..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml
.env.example .gitattributes .gitignore backend/src backend/pom.xml frontend` está **vacío** (`rc=0`).
Sus cifras se citan en `DEPLOYMENT-005.md`; este informe no las reproduce como mediciones nuevas de
HIST-006 ni las estima.

## Entorno revisado

| Servicio | Versión / imagen | Aplica |
|----------|------------------|--------|
| Docker | No ejecutado en esta sesión (contenedor sin Docker). Última versión registrada en evidencia de persona: Docker 29.8.1 (cliente y servidor; Docker Desktop 4.93.0), citada en `DEPLOYMENT-005.md:66` desde `docs/evidence/E1-HIST-002.md:8-34` | Sí (revisión estática; sin cambios en HIST-006) |
| Docker Compose | No ejecutado en esta sesión. Última versión registrada en evidencia de persona: Compose v5.5.1 (`DEPLOYMENT-005.md:67`; `E1-HIST-002.md:35`) | Sí (revisión estática; sin cambios en HIST-006) |
| PostgreSQL | No aplica: sin base de datos ni persistencia en el alcance (`DESIGN-006.md:84-106`; `docker-compose.yml:1-34`) | No |
| Redis (solo si el diseño lo incluye) | No aplica: el diseño de HIST-006 no lo incluye (`DESIGN-006.md:84-106`) | No |
| SonarQube | `9.9.8.100196`; medido en esta iteración: `curl -s http://sonarqube:9000/api/system/status` → `{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}` | Sí (herramienta de métricas) |
| Imagen final de la aplicación | No se reconstruye ni se mide en HIST-006 (sin cambios en artefactos de despliegue). Vigente la registrada en `DEPLOYMENT-005.md` desde `docs/evidence/E1-HIST-002.md` | No aplica nueva medición |

## Reproducibilidad

**Sí, el entorno se reconstruye desde los ficheros versionados y no cambia en HIST-006.** Los artefactos
de despliegue son idénticos a los revisados en `DEPLOYMENT-005` y a `master` (`git diff --stat`
vacío en ambos rangos):

| Artefacto | Contenido comprobado (lectura estática) | Evidencia |
|---|---|---|
| `backend/Dockerfile` | Multi-stage; build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…8278320` (`:9`); runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…5baf474` (`:23`); `apk upgrade --no-cache`, usuario `app` UID/GID `10001` (`:27-30`); `USER 10001:10001` (`:37`); `EXPOSE 8080` (`:39`); `ENTRYPOINT` con `-XX:MaxRAMPercentage=75.0` (`:42`). Sin `latest`, sin `ARG`/`ENV` (`grep -nE '^(ARG\|ENV)' backend/Dockerfile` sin salida, `rc=1`) | `backend/Dockerfile:1-42`; sin cambios en HIST-006 |
| `backend/.dockerignore` | Contexto mínimo (`:1-10`) y exclusión de `.env` y `*.env` (`:12-14`) | `backend/.dockerignore:1-14`; sin cambios en HIST-006 |
| `docker-compose.yml` | Servicio único `backend`; imagen con etiqueta fija `${APP_IMAGE_TAG:-0.1.0}` (`:5`); contexto `./backend` (`:6-8`); publicación `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (`:10`); variables por entorno (`:11-13`); health check de readiness (`:14-19`); `restart: unless-stopped` (`:20`); límites y endurecimiento (`:21-29`); rotación de logs (`:30-34`) | `docker-compose.yml:1-34`; sin cambios en HIST-006 |
| `.env.example` | Solo variables no sensibles con valores por defecto (`APP_BIND_ADDR=127.0.0.1`, `APP_HOST_PORT=8082`, `APP_IMAGE_TAG=0.1.0`, `JAVA_TOOL_OPTIONS=`) | `.env.example:9,13,16,20`; sin cambios en HIST-006 |
| `.gitattributes` / `.gitignore` | EOL `LF` para `Dockerfile`, `*.dockerignore`, `*.yml`, `*.yaml`, `.env.example`; `.env` y `backend/target` excluidos | `.gitattributes:2-6`; `.gitignore:1,4`; `git ls-files --eol` → `i/lf w/lf` en los seis artefactos |
| Guía operativa | `docs/operations/despliegue.md` actualizada solo en metadatos, trazabilidad e historial (iteración 6) para referenciar la PR #10 y los informes de HIST-006; sin cambios en procedimientos ni configuración | `docs/operations/despliegue.md:8-27,714-738`; `git show 2f76dc9 -- docs/operations/despliegue.md` |

Comprobaciones ejecutadas en esta iteración:

| Comprobación | Comando | Resultado |
|---|---|---|
| Artefactos sin cambios frente a la base de la PR | `git diff --stat origin/master..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/src backend/pom.xml frontend docs/api` | vacío (`rc=0`) |
| Artefactos sin cambios frente a la evidencia heredada | `git diff --stat d2502de..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/src backend/pom.xml frontend` | vacío (`rc=0`) |
| EOL efectivo | `git ls-files --eol backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` | `i/lf w/lf` en los seis; `attr/text eol=lf` en `Dockerfile`, `.dockerignore`, `.yml` y `.env.example` |
| Sin `ARG`/`ENV` en Dockerfile | `grep -nE '^(ARG\|ENV)' backend/Dockerfile` | sin salida (`rc=1`) |
| Sin cambios de código | `git diff --stat origin/master..HEAD -- backend/src backend/pom.xml frontend` | vacío (`rc=0`) |

## Observabilidad

| Control | Resultado |
|---|---|
| Logs | **Sí.** `logging` `json-file` con rotación `max-size: 10m` × `max-file: 3` (`docker-compose.yml:30-34`); raíz `read_only: true` (`docker-compose.yml:23`); sin cambios en HIST-006 |
| Métricas | **No hay endpoint de métricas de runtime.** Actuator expone solo `health,info` (`backend/src/main/resources/application.yml:8-12`); sin cambios en HIST-006 y no es requisito de la historia |
| Health Checks (por servicio) | **Sí.** Único servicio `backend` con health check de readiness: `wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness \|\| exit 1`, `interval 10s`, `timeout 3s`, `retries 5`, `start_period 60s` (`docker-compose.yml:14-19`); el `Dockerfile` no declara `HEALTHCHECK` para evitar definiciones divergentes (`backend/Dockerfile:41-42`). Sin cambios en HIST-006 |
| Sondas de readiness | Actuator con probes habilitados (`backend/src/main/resources/application.yml:13-16`); sin cambios en HIST-006 |

## Seguridad operativa

| Control | Resultado |
|---|---|
| Secrets (imágenes, Compose, scripts) | **Ninguno.** Búsqueda de alta confianza en el repositorio (excluyendo `.git`, `target`, `node_modules`): `grep -rInE 'AKIA[0-9A-Z]{16}\|BEGIN (RSA \|EC \|OPENSSH )?PRIVATE KEY\|xox[baprs]-\|ghp_[A-Za-z0-9]{20,}\|github_pat_[A-Za-z0-9_]{20,}'` → sin coincidencias (`rc=1`). `git grep -n -i -E '(password\|passwd\|pwd\|secret\|token\|api[_-]?key\|apikey\|credential\|access[_-]?key\|private[_-]?key\|-----BEGIN\|ghp_\|github_pat_\|AKIA\|client_secret)' HEAD -- <ficheros tocados de HIST-006>` → solo texto explicativo («sin secretos», «secretos de aplicación», «política de secretos»), nombres de variable citados en documentación (`SONAR_TOKEN`) sin valores y las URLs públicas de las PR #2 y #10; ninguna credencial |
| `.env` fuera de Git | `git ls-files \| grep -E '(^\|/)\.env'` → solo `.env.example`; `.env` ignorado (`.gitignore:4`) y excluido del contexto de build (`backend/.dockerignore:12-14`) |
| Variables | Por entorno con valores por defecto: `SERVER_PORT: "8080"` y `JAVA_TOOL_OPTIONS` (`docker-compose.yml:11-13`); `${APP_BIND_ADDR:-127.0.0.1}`, `${APP_HOST_PORT:-8082}`, `${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5,10`). `.env.example` sin valores reales. Sin variables nuevas en HIST-006 |
| Configuración | Sin cambios en `Dockerfile`, `docker-compose.yml`, `.dockerignore`, `.env.example`, `.gitignore`, `.gitattributes` ni scripts (`git diff --stat origin/master..HEAD -- ...` vacío). Publicación del puerto atada a `127.0.0.1` por defecto (`docker-compose.yml:10`); `read_only: true`, `cap_drop: ALL`, `no-new-privileges:true`, `tmpfs` (`docker-compose.yml:23-29`); usuario `10001:10001` sin shell (`backend/Dockerfile:29-30,37`) |
| Versiones fijadas | Tag exacto + digest en ambas bases (`backend/Dockerfile:9,23`); etiqueta de aplicación `0.1.0`, nunca `latest` (`docker-compose.yml:5`) |

## Recuperación ante fallos

| Aspecto | Implementación | Evidencia |
|---|---|---|
| Reinicio del proceso | `restart: unless-stopped` | `docker-compose.yml:20` |
| Dependencias | Un único servicio (`backend`); no hay `depends_on` que declarar (sin base de datos ni Redis por alcance) | `docker-compose.yml:1-34` |
| Fallo de salud | Contenedor `unhealthy` visible en `docker compose ps`/`inspect`; Compose no lo reinicia por salud | `docker-compose.yml:14-19`; `docs/operations/despliegue.md` §7 |
| Persistencia | Ninguna: backend sin estado; no se declaran volúmenes | `docker-compose.yml:1-34` |
| Recuperación tras caída del host | `docker compose up -d --wait` reconstruye desde la imagen; sin datos que restaurar | `docs/operations/despliegue.md` §7 |
| Reversión | Fijar `APP_IMAGE_TAG` anterior y `docker compose up -d --wait`; sin migraciones | `docker-compose.yml:5`; `docs/operations/despliegue.md` §7 |
| Límites de recursos y OOM | `mem_limit: 512m` y `pids_limit: 256`; consumo medido en la evidencia heredada de persona (`docs/evidence/E1-HIST-002.md`, citada en `DEPLOYMENT-005.md:135`) | `docker-compose.yml:21-22` |

La estrategia no cambia en HIST-006 (`git diff --stat origin/master..HEAD -- docker-compose.yml backend/Dockerfile` vacío) y está documentada en `docs/operations/despliegue.md` §7. No se ejecuta Docker en esta iteración y no se inventa evidencia de una nueva prueba de reinicio.

## Herramienta de métricas

**SonarQube operativa y accesible para Validation.** Medido en esta iteración:

```text
$ curl -s http://sonarqube:9000/api/system/status
{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}
```

`VALIDATION-006` y `SECURITY-006` registran además Quality Gate `app-house-backend` = `OK` sobre el
análisis del commit `c7e675e` (`VALIDATION-006.md:136-162`), sin cambios de código posteriores
(`git diff --stat origin/master..HEAD -- backend/src backend/pom.xml` vacío).

## Rendimiento

Observaciones **estáticas** (HIST-006 no modifica artefactos de despliegue; no se ejecuta Docker ni se
estima ningún tiempo o tamaño nuevo):

- **Multi-stage**: la imagen final solo contiene JRE, jar y resultado del `apk upgrade` (`backend/Dockerfile:23-35`); no incluye Maven, JDK completo, código fuente ni caché. Sin cambios en HIST-006.
- **Caché de build**: `RUN --mount=type=cache,target=/root/.m2` (`backend/Dockerfile:15-20`); sin cambios.
- **Contexto de build**: `backend/.dockerignore:1-14` excluye `target/`, `.mvn/`, logs, IDE, `.env` y `*.env`; sin cambios.
- **Memoria de la JVM**: `-XX:MaxRAMPercentage=75.0` (`backend/Dockerfile:42`) sobre `mem_limit: 512m` (`docker-compose.yml:21`); sin cambios.
- **Rotación de logs**: `10m × 3` (`docker-compose.yml:30-34`) acota el crecimiento en disco; sin cambios.

## Métricas

HIST-006 es un cambio exclusivamente documental sin modificación de artefactos de despliegue:
`DESIGN-006.md:362` indica «Emite DEPLOYMENT-006 sin métricas de build/despliegue (no aplican; no se
estiman)». No se ejecuta Docker ni build en esta iteración.

| Métrica | Valor |
|---------|-------|
| Tiempo de build | **No aplica en HIST-006** (sin cambio de artefactos de despliegue ni build ejecutado; no se estima). La última medición vigente para estos artefactos idénticos está en `docs/evidence/E1-HIST-002.md` (aportada por la persona) y citada en `DEPLOYMENT-005.md:181` |
| Tiempo de despliegue | **No aplica en HIST-006** (sin cambio de despliegue ni ejecución; no se estima). Última medición vigente en `DEPLOYMENT-005.md:182`, desde `docs/evidence/E1-HIST-002.md` |
| Tamaño de imagen | **No aplica en HIST-006** (sin build ni imagen nueva; no se estima). Última medición vigente en `DEPLOYMENT-005.md:183`, desde `docs/evidence/E1-HIST-002.md` |
| Servicios monitorizados | **1** (`backend`), con health check de readiness (`docker-compose.yml:3-34`, `:14-19`); sin endpoint de métricas de aplicación |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| — | — | Sin hallazgos nuevos de DevOps en esta iteración | — |

No hay hallazgos Críticos, Altos, Medios ni Bajos nuevos de DevOps. Se cumplen los cuatro criterios de
bloqueo del Quality Gate de DevOps: sin secretos en imágenes, Compose ni scripts; health checks por
servicio; estrategia de recuperación; y entorno reproducible según la revisión estática. No existe
iteración anterior de `DEPLOYMENT-006` con hallazgos abiertos que comprobar.

Observaciones de otros Harness (no duplicadas como DEP): **VAL-001** queda Cerrado según
`VALIDATION-006.md:216`; **VAL-002** (Baja, referencias de la PR #10 como «Pendiente») fue atendido en
documentación en `857aa68` y `2f76dc9`; su cierre formal corresponde a Validation/Review; **SEC-002**
(Baja, dependencias del BOM desactualizadas sin vulnerabilidad conocida, heredado) sigue abierto y no
bloquea (`SECURITY-006.md:171`). Los hallazgos DEP-001 a DEP-008 de HIST-002/HIST-004 permanecen con el
estado registrado en `DEPLOYMENT-005.md:206-219`; los artefactos de despliegue no cambian, por lo que no
se reabren ni se duplican.

## Recomendaciones

- **Review:** continuar el Loop según ADR-007 (Review tras DevOps); la PR #10 está abierta y la rama
  publicada (`feature/hist-006-pr-metadata` → `origin/feature/hist-006-pr-metadata`, `2f76dc9`). Los
  agentes no hacen `git push`.
- **Persona/Documentation:** actualizar la PR #10 con `DEPLOYMENT-006` y la trazabilidad del Loop si
  procede; no requiere cambios en artefactos de despliegue.
- **Operación:** mantener sin cambios `backend/Dockerfile`, `backend/.dockerignore`,
  `docker-compose.yml`, `.env.example`, `.gitattributes` y `.gitignore`; no editar
  `docs/evidence/E1-HIST-002.md` (regla 12 de `AGENTS.md`).

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: los Quality Gates de DevOps se cumplen en el commit `2f76dc9`. El cambio de HIST-006 es
exclusivamente documental (`git diff --stat origin/master..HEAD -- backend/Dockerfile
backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/src
backend/pom.xml frontend docs/api` vacío): no se modifican imágenes, Compose, scripts, dependencias ni
variables de entorno. El entorno es reproducible (bases fijadas por tag exacto + digest en
`backend/Dockerfile:9,23`; etiqueta fija `0.1.0` en `docker-compose.yml:5`), existen health checks por
servicio (`docker-compose.yml:14-19`) y estrategia de recuperación (`restart: unless-stopped`,
`docker-compose.yml:20`; `docs/operations/despliegue.md` §7), y no hay secretos en imágenes, Compose ni
scripts. `VALIDATION-006` y `SECURITY-006` están Aprobados sin bloqueos; SonarQube responde `UP`; las
métricas de build/despliegue/tamaño no aplican a HIST-006 y no se estiman. Sin hallazgos nuevos de
DevOps. Esta es la iteración 1 de 3.
