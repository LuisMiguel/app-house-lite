# DEPLOYMENT-007

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | DEPLOYMENT-007 |
| Loop | Feature |
| Fase | Fase única (DESIGN-007 no define DevOps en dos fases; no hay ADR que las establezca para HIST-007) |
| Elemento de origen | HIST-007 — Reproducibilidad del build (Maven Wrapper) (`docs/backlog/HIST-007.md`). Origen: HALLAZGO DEP-004 de `docs/reports/DEPLOYMENT-001.md:127` |
| DESIGN | DESIGN-007 (iteración 1, aprobada el 2026-12-17) + ADR-008 |
| Pull Request / rama | PR **#11** — https://github.com/LuisMiguel/app-house/pull/11 (`feature/hist-007-maven-wrapper` → `master`) |
| Commit revisado | `8c28c75c0ee6bc18fbc5ebae8c94beaac0378641` (`8c28c75 docs: sync deployment guide and DESIGN-007 with HIST-007 (HIST-007)`), HEAD de la rama |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-17 |

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de DevOps |
|---|---|---|---|
| 1 | 2026-12-17 | Primera ejecución de DevOps para HIST-007 (Feature): `VALIDATION-007` iteración 1 Aprobado y `SECURITY-007` iteración 1 Aprobado; DESIGN-007 y ADR-008 aprobados el 2026-12-17; HEAD `8c28c75` | **Aprobado**: revisión estática de artefactos de despliegue sin cambios (`Dockerfile`, `.dockerignore`, `docker-compose.yml`, `.env.example`, `backend/src`, `backend/pom.xml`, `frontend`); build local fijado con Maven Wrapper a Maven 3.9.16 (verificado con `./mvnw -v`); entorno reproducible, health checks y estrategia de recuperación vigentes; sin secretos; SonarQube `UP`; Quality Gate de DevOps cumplido; sin hallazgos nuevos de DevOps |

Entradas: DESIGN-007 (iteración 1, aprobada el 2026-12-17) y ADR-008; `VALIDATION-007`
(iteración 1, **Aprobado**, `docs/reports/VALIDATION-007.md:164`) y `SECURITY-007` (iteración 1,
**Aprobado**, `docs/reports/SECURITY-007.md:189`), ambos sin bloqueos. Entry Criteria cumplido.

Alcance revisado: `git diff --stat master..HEAD` devuelve 11 ficheros del Loop: `backend/mvnw`,
`backend/mvnw.cmd`, `backend/.mvn/wrapper/maven-wrapper.properties`, `backend/.gitignore`,
`backend/README.md`, `.gitattributes`, `docs/design/DESIGN-007.md`, `docs/adr/ADR-008.md`,
`docs/operations/despliegue.md`, `docs/reports/VALIDATION-007.md` y `docs/reports/SECURITY-007.md`.
`git diff --stat master..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml
.env.example backend/src backend/pom.xml frontend` está **vacío** (0 bytes). El único fichero de
despliegue tocado en la rama es `docs/operations/despliegue.md` (sincronización documental de
Documentation: 33 inserciones/24 borrados; sin cambios de procedimiento, configuración ni decisiones;
ver diff en `docs/operations/despliegue.md:8-27,59-62,664,714-716,747`). Árbol de trabajo con un
único untracked ajeno, no incluido en este informe ni en el commit: `docs/backlog/HIST-008.md`
(`git status --porcelain`).

### Evidencia aportada por la persona

No existe `docs/evidence/E0-HIST-007.md` ni `docs/evidence/E1-HIST-007.md` (`ls docs/evidence/` →
`E0-HIST-002.md`, `E0-HIST-003.md`, `E0-HIST-004.md`, `E1-HIST-002.md`). Es coherente con
`DESIGN-007.md:271-298` y `:369` (ningún paso de HIST-007 requiere Docker ni evidencia E0/E1
obligatoria; `Dockerfile` y `docker-compose.yml` están excluidos y no se reconstruye ninguna imagen).
No hay commit E1 de HIST-007 que contrastar ni evidencia que citar o estimar.

Como contexto operativo heredado, `docs/evidence/E1-HIST-002.md` (aportada por la persona, ejecución
limpia de HIST-005; commit declarado `d2502de7eccd97323868f08bf473f2832a42b7a2`, `E1-HIST-002.md:5`)
sigue siendo aplicable a los artefactos de despliegue de HIST-007:
`git diff --stat d2502de7eccd97323868f08bf473f2832a42b7a2..HEAD -- backend/Dockerfile
backend/.dockerignore docker-compose.yml .env.example backend/src backend/pom.xml frontend` está
**vacío**; ampliando a `.gitattributes` y `backend/.gitignore`, el diff solo añade 2 líneas en
`.gitattributes` (`backend/mvnw text eol=lf` y `backend/mvnw.cmd text eol=crlf`, `.gitattributes:7-8`),
sin efecto en el build de la imagen ni en Compose. Las cifras de E1-HIST-002 se citan en
`DEPLOYMENT-005.md` como contexto heredado; este informe no las reproduce como mediciones nuevas de
HIST-007 ni las estima.

## Entorno revisado

| Servicio | Versión / imagen | Aplica |
|----------|------------------|--------|
| Docker | **No medido / no ejecutado.** Este contenedor no dispone de Docker y HIST-007 no lo requiere (`DESIGN-007.md:271-277`). Última versión registrada en evidencia de persona (heredada, `E1-HIST-002.md`): Docker 29.8.1 (cliente y servidor; Docker Desktop 4.93.0), citada en `DEPLOYMENT-005.md:181` | Sí (revisión estática; sin cambios en artefactos de despliegue) |
| Docker Compose | **No medido / no ejecutado.** Última versión registrada en evidencia heredada: Compose v5.5.1 (`DEPLOYMENT-005.md:181`; `E1-HIST-002.md`) | Sí (revisión estática; sin cambios en HIST-007) |
| PostgreSQL | No aplica: sin base de datos ni persistencia en el alcance (`DESIGN-007.md:320-322`; `docker-compose.yml:1-34`) | No |
| Redis (solo si el diseño lo incluye) | No aplica: el diseño de HIST-007 no lo incluye (`DESIGN-007.md:320-322`) | No |
| SonarQube | `9.9.8.100196`; medido en esta iteración: `curl -s http://sonarqube:9000/api/system/status` → `{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}` | Sí (herramienta de métricas) |
| Build local (Maven Wrapper) | Medido en esta iteración desde `backend/`: `./mvnw -v` → `Apache Maven 3.9.16 (2bdd9fddda4b155ebf8000e807eb73fd829a51d5)` y Java `21.0.13.1` | Sí (reproducibilidad del build local) |
| Imagen final de la aplicación | No se reconstruye ni se mide en HIST-007 (`DESIGN-007.md:369`: métricas de imagen no aplican y no se estiman). Vigente como contexto la registrada en `DEPLOYMENT-005.md` desde `E1-HIST-002.md` | No aplica nueva medición |

## Reproducibilidad

**Sí, el entorno se reconstruye desde los ficheros versionados y los artefactos de despliegue no
cambian en HIST-007.** El build local de `backend/` queda ahora fijado a Maven **3.9.16** mediante
Maven Wrapper 3.3.2 `only-script` (misma versión que la etapa de build de la imagen, sin modificar
`Dockerfile`). Comprobaciones ejecutadas en esta iteración:

| Artefacto / comprobación | Contenido comprobado (lectura estática) | Evidencia |
|---|---|---|
| `backend/Dockerfile` | Sin cambios en HIST-007 (`git diff --stat master..HEAD -- backend/Dockerfile` vacío). Multi-stage; build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…8278320` (`:9`); runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…5baf474` (`:23`); `apk upgrade --no-cache`, usuario `app` UID/GID `10001` (`:27-30`); `USER 10001:10001` (`:37`); `EXPOSE 8080` (`:39`); `ENTRYPOINT` con `-XX:MaxRAMPercentage=75.0` (`:42`). El build de la imagen sigue usando `mvn` dentro de la imagen fijada y no copia el wrapper (`:15-20`) | `backend/Dockerfile:1-42`; diff frente a `master` vacío |
| `backend/.dockerignore` | Sin cambios en HIST-007. Contexto mínimo (`target/`, `.mvn/`, logs, IDE, `:1-11`) y exclusión de `.env`/`*.env` (`:12-14`). `.mvn/` queda fuera del contexto de build, por lo que el wrapper no entra en la construcción de la imagen | `backend/.dockerignore:1-14`; diff frente a `master` vacío |
| `docker-compose.yml` | Sin cambios en HIST-007. Servicio único `backend`; imagen con etiqueta fija `${APP_IMAGE_TAG:-0.1.0}` (`:5`); contexto `./backend` (`:6-8`); publicación `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (`:10`); variables por entorno (`:11-13`); health check de readiness (`:14-19`); `restart: unless-stopped` (`:20`); límites y endurecimiento (`:21-29`); rotación de logs (`:30-34`) | `docker-compose.yml:1-34`; diff frente a `master` vacío |
| `.env.example` | Sin cambios en HIST-007. Solo variables no sensibles con valores por defecto (`APP_BIND_ADDR=127.0.0.1`, `APP_HOST_PORT=8082`, `APP_IMAGE_TAG=0.1.0`, `JAVA_TOOL_OPTIONS=`) | `.env.example:9,13,16,20`; diff frente a `master` vacío |
| Build local con wrapper | `backend/mvnw` (`100755`), `backend/mvnw.cmd` (`100644`) y `.mvn/wrapper/maven-wrapper.properties` versionados; `git check-ignore -v` sobre el properties → exit 1 (no ignorado). Properties: `wrapperVersion=3.3.2`, `distributionType=only-script`, `distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.16/apache-maven-3.9.16-bin.zip` (`:17-19`). EOL fijado en `.gitattributes:7-8` (`mvnw` LF, `mvnw.cmd` CRLF). `./mvnw -v` desde `backend/` → Apache Maven 3.9.16 sobre Java 21.0.13.1 | `backend/.mvn/wrapper/maven-wrapper.properties:17-19`; `.gitattributes:7-8`; `git ls-files -s`; salida de `./mvnw -v` |
| `.gitattributes` / `.gitignore` | `.gitattributes:2-6` mantiene EOL LF para `Dockerfile`, `*.dockerignore`, `*.yml`, `*.yaml`, `.env.example`; añade `:7-8` para `mvnw`/`mvnw.cmd`. `backend/.gitignore:1-4` permite versionar `.mvn/wrapper/` (`target/`, `.mvn/*`, `!.mvn/wrapper/`, `*.log`); `.env` sigue ignorado en `.gitignore:4` | `.gitattributes:1-8`; `backend/.gitignore:1-4`; `git ls-files --eol` (LF efectivo en los artefactos de despliegue) |
| Guía operativa | `docs/operations/despliegue.md` sincronizada por Documentation: §1 (`:57-63`) y §10 (`:662-666`) reflejan el wrapper de HIST-007 y que el build de la imagen sigue sin usarlo; metadatos, §11 e Historial añaden HIST-007/PR #11 sin cambiar procedimiento ni decisiones de HIST-002 | `git diff master..HEAD -- docs/operations/despliegue.md` |
| Código y dependencias | `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend docs/api` vacío: sin cambios de aplicación, dependencias, pruebas ni API | comando citado, exit 0, sin salida |
| Evidencia heredada | `git diff --stat d2502de..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example backend/src backend/pom.xml frontend` vacío (solo `.gitattributes` +2 líneas del wrapper si se incluye); E1-HIST-002 sigue siendo aplicable a los artefactos de despliegue | comando citado |

No se ejecuta `docker build` ni `docker compose` en esta iteración (contenedor sin Docker); la
verificación es estática y no se estima ningún tiempo ni tamaño nuevo.

## Observabilidad

| Control | Resultado |
|---|---|
| Logs | **Sí.** `logging` `json-file` con rotación `max-size: 10m` × `max-file: 3` (`docker-compose.yml:30-34`); raíz `read_only: true` (`docker-compose.yml:23`); sin cambios en HIST-007 |
| Métricas | **No hay endpoint de métricas de runtime.** Actuator expone solo `health,info` (`backend/src/main/resources/application.yml:8-12`); sin cambios en HIST-007 y no es requisito de la historia |
| Health Checks (por servicio) | **Sí.** Único servicio `backend` con health check de readiness: `wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness \|\| exit 1`, `interval 10s`, `timeout 3s`, `retries 5`, `start_period 60s` (`docker-compose.yml:14-19`); el `Dockerfile` no declara `HEALTHCHECK` para evitar definiciones divergentes (`backend/Dockerfile:41`). Sin cambios en HIST-007 |
| Sondas de readiness | Actuator con probes habilitados (`backend/src/main/resources/application.yml:13-16`); sin cambios en HIST-007 |

## Seguridad operativa

| Control | Resultado |
|---|---|
| Secrets (imágenes, Compose, scripts) | **Ninguno.** Búsqueda de alta confianza en el repositorio (excluyendo `.git`, `target`, `node_modules`): `grep -rInE 'AKIA[0-9A-Z]{16}\|BEGIN (RSA \|EC \|OPENSSH )?PRIVATE KEY\|xox[baprs]-\|ghp_[A-Za-z0-9]{20,}\|github_pat_[A-Za-z0-9_]{20,}'` → sin coincidencias (exit 1). `git grep -n -i -E '(password\|passwd\|secret\|token\|api[_-]?key\|credential)' HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example backend/.mvn/wrapper/maven-wrapper.properties backend/mvnw backend/mvnw.cmd docs/operations/despliegue.md` → solo comentarios y referencias a variables de entorno opcionales del script oficial del wrapper (`MVNW_USERNAME`/`MVNW_PASSWORD`, `backend/mvnw:28,146,186-188,204-206`, `backend/mvnw.cmd:26,42,117-118`), texto explicativo y nombres de variables de documentación; ninguna credencial ni valor hardcodeado. Las reglas añadidas a `.gitattributes` no introducen secretos |
| `.env` fuera de Git | `git ls-files \| grep -E '\.env'` → solo `.env.example`; `.env` ignorado (`.gitignore:4`) y excluido del contexto de build (`backend/.dockerignore:12-14`) |
| Variables | Por entorno con valores por defecto: `SERVER_PORT: "8080"` y `JAVA_TOOL_OPTIONS` (`docker-compose.yml:11-13`); `${APP_BIND_ADDR:-127.0.0.1}`, `${APP_HOST_PORT:-8082}`, `${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5,10`). `.env.example` sin valores reales. Sin variables nuevas en HIST-007 |
| Configuración | Sin cambios en `Dockerfile`, `docker-compose.yml`, `.dockerignore`, `.env.example`, `backend/src` ni `backend/pom.xml` (`git diff --stat master..HEAD -- ...` vacío). Publicación del puerto atada a `127.0.0.1` por defecto (`docker-compose.yml:10`); `read_only: true`, `cap_drop: ALL`, `no-new-privileges:true`, `tmpfs` (`docker-compose.yml:23-29`); usuario `10001:10001` sin shell (`backend/Dockerfile:29-30,37`) |
| Versiones fijadas | Tag exacto + digest en ambas bases (`backend/Dockerfile:9,23`); etiqueta de aplicación `0.1.0`, nunca `latest` (`docker-compose.yml:5`); Maven local fijado a 3.9.16 en `backend/.mvn/wrapper/maven-wrapper.properties:19` (coherente con la imagen `maven:3.9.16-eclipse-temurin-21`, `backend/Dockerfile:9`) |
| Wrapper en la imagen | `backend/.dockerignore:2` excluye `.mvn/` del contexto y `backend/Dockerfile:14-20` solo copia `pom.xml` y `src/` para ejecutar `mvn` en la imagen fijada; `backend/mvnw` y `backend/mvnw.cmd` no se copian a la imagen final |

## Recuperación ante fallos

| Aspecto | Implementación | Evidencia |
|---|---|---|
| Reinicio del proceso | `restart: unless-stopped` | `docker-compose.yml:20` |
| Dependencias | Un único servicio (`backend`); no hay `depends_on` que declarar (sin base de datos ni Redis por alcance) | `docker-compose.yml:1-34` |
| Fallo de salud | Contenedor `unhealthy` visible en `docker compose ps`/`inspect`; Compose no lo reinicia por salud | `docker-compose.yml:14-19`; `docs/operations/despliegue.md` §7 |
| Persistencia | Ninguna: backend sin estado; no se declaran volúmenes | `docker-compose.yml:1-34` |
| Recuperación tras caída del host | `docker compose up -d --wait` reconstruye desde la imagen; sin datos que restaurar | `docs/operations/despliegue.md` §7 |
| Reversión | Fijar `APP_IMAGE_TAG` anterior y `docker compose up -d --wait`; sin migraciones | `docker-compose.yml:5`; `docs/operations/despliegue.md` §7 |
| Límites de recursos y OOM | `mem_limit: 512m` y `pids_limit: 256`; consumo medido en la evidencia heredada `docs/evidence/E1-HIST-002.md` (citado en `DEPLOYMENT-005.md`), no en HIST-007 | `docker-compose.yml:21-22` |

La estrategia no cambia en HIST-007 (`git diff --stat master..HEAD -- docker-compose.yml
backend/Dockerfile` vacío) y está documentada en `docs/operations/despliegue.md` §7. No se ejecuta
Docker en esta iteración y no se inventa evidencia de una nueva prueba de reinicio.

## Herramienta de métricas

**SonarQube operativa y accesible para Validation.** Medido en esta iteración:

```text
$ curl -s http://sonarqube:9000/api/system/status
{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}
```

`VALIDATION-007` registra además Quality Gate de SonarQube `OK` sobre el análisis del commit
`183d92f` (`VALIDATION-007.md:75-99`), y `SECURITY-007` confirma la API accesible y sin issues ni
hotspots pendientes (`SECURITY-007.md:88-90,156-162`). No hay cambios de código posteriores a
`183d92f` (`git diff --stat master..HEAD -- backend/src backend/pom.xml` vacío).

## Rendimiento

Observaciones **estáticas** (HIST-007 no modifica artefactos de despliegue; no se ejecuta Docker ni se
estima ningún tiempo o tamaño nuevo):

- **Build local reproducible**: `backend/.mvn/wrapper/maven-wrapper.properties:19` fija Maven 3.9.16;
  `./mvnw -v` en esta iteración reporta `Apache Maven 3.9.16`. La primera ejecución descarga la
  distribución desde `repo.maven.apache.org` (HTTPS) y requiere red (RSK-077, `DESIGN-007.md:347`);
  no se mide su tiempo.
- **Coherencia con la imagen**: la etapa de build usa `maven:3.9.16-eclipse-temurin-21` por tag y
  digest (`backend/Dockerfile:9`), sin cambios; el wrapper vive solo en el build local (RSK-078).
- **Multi-stage**: la imagen final solo contiene JRE, jar y resultado del `apk upgrade`
  (`backend/Dockerfile:23-35`); sin cambios.
- **Caché de build**: `RUN --mount=type=cache,target=/root/.m2` (`backend/Dockerfile:15-20`); sin
  cambios.
- **Contexto de build**: `backend/.dockerignore:1-14` excluye `target/`, `.mvn/`, logs, IDE, `.env` y
  `*.env`; sin cambios. Los scripts `mvnw`/`mvnw.cmd` quedan en el contexto pero no se copian al
  `Dockerfile` (`backend/Dockerfile:14-20,35`).
- **Memoria de la JVM**: `-XX:MaxRAMPercentage=75.0` (`backend/Dockerfile:42`) sobre `mem_limit: 512m`
  (`docker-compose.yml:21`); sin cambios.
- **Rotación de logs**: `10m × 3` (`docker-compose.yml:30-34`) acota el crecimiento en disco; sin
  cambios.

## Métricas

HIST-007 es un cambio de herramienta de build local (Maven Wrapper) que no modifica artefactos de
despliegue ni reconstruye imágenes: `DESIGN-007.md:369` indica «no requiere Docker; métricas de imagen
no aplican y no se estiman». No existe `docs/evidence/E1-HIST-007.md`. No se ejecuta Docker ni build
de imagen en esta iteración.

| Métrica | Valor |
|---------|-------|
| Tiempo de build | **No aplica / no medido en HIST-007** (sin cambio de artefactos de despliegue ni build de imagen ejecutado; no se estima). Última medición vigente para los artefactos idénticos está en `docs/evidence/E1-HIST-002.md` (aportada por la persona), citada en `DEPLOYMENT-005.md`; no es una medición de HIST-007 |
| Tiempo de despliegue | **No aplica / no medido en HIST-007** (sin cambio de despliegue ni ejecución; no se estima). Última medición vigente en `DEPLOYMENT-005.md`, desde `docs/evidence/E1-HIST-002.md` |
| Tamaño de imagen | **No aplica / no medido en HIST-007** (sin build ni imagen nueva; no se estima). Última medición vigente en `DEPLOYMENT-005.md`, desde `docs/evidence/E1-HIST-002.md` |
| Servicios monitorizados | **1** (`backend`), con health check de readiness (`docker-compose.yml:3-34`, `:14-19`); sin endpoint de métricas de aplicación |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| — | — | Sin hallazgos nuevos de DevOps en esta iteración | — |

No hay hallazgos Críticos, Altos, Medios ni Bajos nuevos de DevOps. Se cumplen los cuatro criterios de
bloqueo del Quality Gate de DevOps: sin secretos en imágenes, Compose ni scripts; health checks por
servicio; estrategia de recuperación; y entorno reproducible según la revisión estática (build local
fijado a Maven 3.9.16 con wrapper y verificado con `./mvnw -v`; imágenes fijadas por tag y digest).
No existe iteración anterior de `DEPLOYMENT-007` con hallazgos abiertos que comprobar.

### Hallazgos heredados y de otros Harness

| Hallazgo | Origen | Estado tras esta verificación |
|---|---|---|
| **DEP-004 (Baja)**: build local no fijado, sin Maven Wrapper ni toolchain; el README exigía Maven 3.6.3+ | `DEPLOYMENT-001.md:127` (origen de HIST-007) | **Atendido por HIST-007**: `backend/mvnw`, `backend/mvnw.cmd` y `backend/.mvn/wrapper/maven-wrapper.properties` versionados con Maven 3.9.16 fijado (`distributionUrl`, `:19`); `./mvnw -v` reporta Apache Maven 3.9.16; `backend/README.md` actualizado (CA3). Su cierre formal corresponde a Review |
| **SEC-001 (Baja)**: `distributionSha256Sum` ausente en `maven-wrapper.properties` | `SECURITY-007.md:175` | Abierto; recomendación de Security, no bloquea DevOps ni el Quality Gate (`DESIGN-007.md:351`, RSK-081) |
| **SEC-002 (Baja)**: dependencias gestionadas por el BOM del padre con versiones posteriores, sin vulnerabilidad conocida | `SECURITY-007.md:176` | Abierto; fuera del alcance de HIST-007 (`backend/pom.xml` sin cambios) y no bloquea |
| **VAL-001 (Baja)**: referencias de PR #11 pendientes en DESIGN-007/ADR-008 | `VALIDATION-007.md:158` | Atendido en `8f38c76` según `DESIGN-007.md:411-417` (metadatos de PR #11 actualizados); cierre formal en Validation/Review |
| **VAL-002 (Baja)**: referencias obsoletas «No se usa Maven Wrapper» en `docs/operations/despliegue.md` | `VALIDATION-007.md:159` | Atendido por Documentation en `8c28c75` (`docs/operations/despliegue.md:59-62,664,714-716`); sin cambios de procedimiento; cierre formal en Validation/Review |
| **VAL-003 (Baja)**: `docs/backlog/HIST-008.md` sin versionar en el árbol de trabajo, ajeno a la rama | `VALIDATION-007.md:160` | Sigue presente como untracked (`git status --porcelain`); ajeno a HIST-007, no se incluye en el commit de este informe |

## Recomendaciones

- **Review:** continuar el Loop según `DESIGN-007` (Review tras DevOps); la PR #11 está abierta y la
  rama publicada (`feature/hist-007-maven-wrapper`). Los agentes no hacen `git push`.
- **Persona (SEC-001, Baja):** valorar añadir `distributionSha256Sum` con el SHA-256 oficial de
  `apache-maven-3.9.16-bin.zip` en `backend/.mvn/wrapper/maven-wrapper.properties`; no es bloqueante ni
  forma parte de CA1–CA3.
- **Operación:** mantener sin cambios `backend/Dockerfile`, `backend/.dockerignore`,
  `docker-compose.yml` y `.env.example`; el build de la imagen sigue usando `mvn` en
  `maven:3.9.16-eclipse-temurin-21` sin el wrapper (excluido por HIST-007, RSK-078). No es necesario
  reconstruir ni redesplegar la imagen por HIST-007.
- **Persona (VAL-003, Baja):** versionar o retirar `docs/backlog/HIST-008.md` en su rama
  correspondiente, fuera de este Loop.
- **Opcional (OPERACIÓN):** si se desea medir tiempos de build/despliegue o tamaño de imagen, una
  persona con Docker puede ejecutarlos y registrar la salida cruda; no aplican a HIST-007 y no se
  estiman.

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: los Quality Gates de DevOps se cumplen en el commit `8c28c75`. El cambio de HIST-007 es
un Maven Wrapper para el build local: `git diff --stat master..HEAD -- backend/Dockerfile
backend/.dockerignore docker-compose.yml .env.example backend/src backend/pom.xml frontend` está vacío,
por lo que no se modifican imágenes, Compose, scripts de despliegue, dependencias ni variables de
entorno (solo `docs/operations/despliegue.md` se sincroniza documentalmente sin alterar
procedimientos). El entorno es reproducible: bases fijas por tag exacto + digest en
`backend/Dockerfile:9,23`, etiqueta fija `0.1.0` en `docker-compose.yml:5`, y build local fijado a
Maven 3.9.16 con el wrapper (`backend/.mvn/wrapper/maven-wrapper.properties:17-19`, verificado con
`./mvnw -v`). Existen health checks por servicio (`docker-compose.yml:14-19`) y estrategia de
recuperación (`restart: unless-stopped`, `docker-compose.yml:20`; `docs/operations/despliegue.md` §7).
No hay secretos en imágenes, Compose, scripts ni configuración nueva. `VALIDATION-007` y
`SECURITY-007` están Aprobados sin bloqueos; SonarQube responde `UP`. Las métricas de imagen no
aplican a HIST-007 y no se estiman; no existe `E1-HIST-007`. Sin hallazgos nuevos de DevOps; el
hallazgo origen DEP-004 queda atendido por HIST-007. Esta es la iteración 1 de 3.
