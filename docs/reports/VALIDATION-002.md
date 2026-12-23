# VALIDATION-002

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | VALIDATION-002 |
| Loop | Feature |
| Elemento de origen | HIST-002 — Despliegue del backend (`docs/backlog/HIST-002.md`) |
| DESIGN | DESIGN-002 (iteración 8, aprobada el 2026-12-13) + ADR-002 y ADR-004 |
| Pull Request / rama | No existe PR. Rama `feature/HIST-002-deployment` sin upstream (`git branch -vv`; `git ls-remote --heads origin` devuelve solo `master` y `feature/HIST-001-backend-skeleton`) |
| Commit validado | `28bfeee3e16154e790095d34beacafc3b47f7b14` (`28bfeee docs: update DESIGN-002 iteration 8 (HIST-002)`) |
| Iteración | 3 (de un máximo de 3) |
| Fecha | 2026-12-13 |

Alcance validado: solo artefactos de despliegue (`backend/Dockerfile`, `backend/.dockerignore`,
`docker-compose.yml`, `.env.example`, `.gitattributes`, `.gitignore`) y la evidencia E0/E1 aportada por
la persona. No hay cambios de código de aplicación: `git diff --stat master..HEAD -- backend/src
backend/pom.xml frontend` devuelve vacío. El árbol de trabajo **no** está limpio: `git status
--porcelain` devuelve `M docs/evidence/E1-HIST-002.md` (una línea añadida sin commit; ver VAL-011).

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Validation |
|---|---|---|---|
| 1 | 2026-12-11 | Primera validación de HIST-002 (DevOps Fase A terminada y E1 aportado) | **Rechazada** por VAL-001 (Alta: métricas de tiempo de E1 no verificables; CA5 no cumplido) y VAL-002 (Alta: recuperación no demostrada y contenedor caído tras `docker kill`) |
| 2 | 2026-12-13 | Re-ejecución tras DESIGN-002 iteración 6 (CA4 pasa a documental) y E1 repetida (build 110,18 s, paso 7 ejecutado, recuperación documental) | **Rechazada**: VAL-001 sigue abierto (Alta: tiempo de despliegue de E1 no verificable; CA5 no cumplido). VAL-002 se cierra. Nuevos VAL-009 (Media) y VAL-010 (Media) |
| 3 | 2026-12-13 | DESIGN-002 iteración 8 (`28bfeee`, aprobada): se retira la cota de 10 s de la iteración 7 y el criterio de validez del tiempo de despliegue pasa a **coherencia interna** con `Created`/`StartedAt`, el log de sondas y el paso 4 de E1. E1 reejecutada completa (pasos 0-9) sobre `dca4bdd` con `up -d --force-recreate` y sondeo hasta `healthy` | **Aprobada**: VAL-001 se **cierra** (la medición de 7,8616381 s es coherente con `Created`/`StartedAt` y con el paso 4; CA5 cumple). VAL-002 sigue cerrado. Nuevo VAL-011 (Media, integridad del volcado del log de sondas) y VAL-012 (Baja, documentación de diseño). Permanecen abiertos los hallazgos Medios/Bajos de proceso y trazabilidad |

### Comprobación de la evidencia aportada por la persona

`docs/evidence/E0-HIST-002.md` y `docs/evidence/E1-HIST-002.md` están versionados en la rama
(`git ls-files docs/evidence`). Se citan como **aportados por la persona** (regla 12 de `AGENTS.md`):
este entorno no tiene Docker, Compose ni `osv-scanner` (`command -v docker`, `command -v
docker-compose`, `command -v osv-scanner` sin salida en esta iteración), por lo que sus valores no se
reproducen, no se completan y no se estiman aquí.

E1 contiene **tres ejecuciones** declaradas. Comprobación del commit que declara cada bloque frente al
commit validado, limitada a los artefactos evaluados:

| Bloque de E1 | `git rev-parse HEAD` declarado | `git diff --stat <commit>..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` |
|---|---|---|
| Pasos 0–9 (repetición completa) | `dca4bdd543b4a0f7fd3028966342e35a117f9b45` | **vacío** |
| Repetición de recuperación | `4e3dc963177caff74bc5948e3cf43463fe0f827d` | **vacío** |
| Pasos 0–9 (primera ejecución) | `4de421c0e7f037f2fe88425bbf71ec2168f42674` | **vacío** |

`git diff --name-status dca4bdd..HEAD` → `M docs/design/DESIGN-002.md`, `M docs/evidence/E1-HIST-002.md`;
no cambia ningún artefacto del cambio. Conclusión: **la evidencia es válida para los artefactos
evaluados**, porque entre los commits que declara y `HEAD` solo cambian el diseño y el propio fichero de
evidencia.

E0 declara `Commit: 7dbc2199f0be7928b9bb5b6a5da2f4ed4d2b5f76`, que **no contiene ningún artefacto de
despliegue** (`git ls-tree -r --name-only 7dbc219 | grep -E 'Dockerfile|docker-compose'` sin
resultados); ver VAL-006.

**Advertencia de versión:** la línea del volcado del log de sondas (`docker inspect ... .State.Health`)
que exige DESIGN-002 iteración 8 **no está commiteada**: vive solo en la modificación
`M docs/evidence/E1-HIST-002.md` del árbol de trabajo. Ver VAL-011.

## Resumen

Re-validación de HIST-002 sobre `28bfeee` (DESIGN-002 iteración 8, aprobada: el criterio de validez del
tiempo de despliegue es **coherencia interna** con `Created`/`StartedAt`, el log de sondas y el paso 4 de
E1; se retira la cota teórica de 10 s de la iteración 7). El backend no cambia: `mvn -B clean verify`
compila y 27/27 pruebas pasan, cobertura global 89,61 % de línea, duplicación 0,0 %, sin secretos y las
versiones de imagen fijadas por tag exacto + digest.

Resultado: **Aprobado**. El único hallazgo bloqueante de las iteraciones anteriores (**VAL-001**) se
**cierra**: la medición de despliegue de E1 (`7,8616381 s` hasta `healthy`) es ahora coherente con las
tres referencias que fija el criterio aprobado:

- **`Created` 19:57:13.639641148Z / `StartedAt` 19:57:13.906085527Z**: 0,266 s entre creación y arranque,
  ambos dentro de la ventana medida; la cifra cuadra con que el arranque ocurre dentro de los 7,86 s
  medidos y no antes.
- **Paso 4** (`CREATED 8 seconds ago`, `Up 7 seconds (healthy)`): consistente con el paso 3 dentro de la
  tolerancia de ±1 s del criterio (|7,86 − 7| = 0,86 s; `Up` se cuenta desde `StartedAt` y truncar da 7).
- **Log de sondas** (`Start`/`End`/`ExitCode` de cada sonda): cadencia de 10,03 s entre sondas
  (coherente con `interval: 10s`), todas con `ExitCode 0`, `Status healthy` y `FailingStreak 0`; no
  contradice la medición.

No quedan hallazgos Críticos ni Altos abiertos. Permanecen seis hallazgos Medios y cuatro Bajos de
proceso, trazabilidad y calidad de evidencia (rama sin publicar, formato de commits, Quality Gate de
Sonar en ERROR por un hotspot heredado de HIST-001, integridad/trazabilidad de la evidencia, guía de
operación pendiente y cambio de framework en la rama de la historia). Ninguno bloquea el Quality Gate de
Validation; la valoración global y la decisión final corresponden a Review. Esta es la iteración 3 de 3.

## Resultados de pruebas

Comando ejecutado en `backend/` sobre el commit validado (2026-12-13):

```bash
mvn -B clean verify
```

Salida real de esta iteración:

```text
[INFO] Tests run: 27, Failures: 0, Errors: 0, Skipped: 0
[INFO] All coverage checks have been met.
[INFO] BUILD SUCCESS
[INFO] Total time:  01:10 min
```

La traza de `GlobalExceptionHandler` que aparece en el log es la excepción esperada del caso de error
capturada en `GlobalExceptionHandlerTest`; no es un fallo (`errors="0"` en los 8 XML de Surefire). Sin
`@Disabled`/`@Ignore` en `src/test` (`grep -rn "@Disabled\|@Ignore" src/test` sin coincidencias).

| Tipo | Comando | Ejecutadas | Correctas | Fallidas |
|---------|---------|---------|---------|---------|
| Unit (JUnit 5 puro) | `mvn -B clean verify` | 4 | 4 | 0 |
| Web slice (`@WebMvcTest`) | `mvn -B clean verify` | 1 | 1 | 0 |
| Manejo de errores (MockMvc standalone) | `mvn -B clean verify` | 10 | 10 | 0 |
| Integration (`@SpringBootTest` + MockMvc) | `mvn -B clean verify` | 7 | 7 | 0 |
| Arquitectura (ArchUnit) | `mvn -B clean verify` | 5 | 5 | 0 |
| Frontend (componentes) | N/A — sin cambios en `frontend/` | — | — | — |
| E2E | N/A — sin suite E2E en el alcance | — | — | — |
| **Total** | `mvn -B clean verify` | **27** | **27** | **0** |

Desglose por clase (Surefire XML): `HexagonalArchitectureTest` 5, `ApiDocsDisabledByDefaultTest` 1,
`PingApiIntegrationTest` 6, `PingControllerTest` 1, `PingResponseMapperTest` 2, `PingServiceTest` 2,
`ApiErrorControllerTest` 3, `GlobalExceptionHandlerTest` 7. Todas con `failures=0` y `errors=0`.
`mvn -B clean test-compile` no emite warnings del compilador.

## Cobertura

Fuente: `backend/target/site/jacoco/jacoco.csv` generado por `jacoco-maven-plugin 0.8.16` en la
ejecución de `mvn -B clean verify` de esta iteración (suma de `LINE_COVERED`/`LINE_MISSED`). Contraste
con SonarQube 9.9.8 (`/api/measures/component?component=app-house-backend`): `line_coverage = 89.6`,
`coverage = 86.0`, `uncovered_lines = 8`, `lines_to_cover = 77`, `branch_coverage = 68.8`.

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Código nuevo/modificado | **N/A**: HIST-002 no modifica código de aplicación (`git diff master..HEAD -- backend/src backend/pom.xml` vacío) | 80% | N/A (no hay código que medir; no puede quedar por debajo) |
| Conjunto del backend, sin `com.apphouse.Application` | 91,89 % de línea (68/74) | 80% | Sí |
| Global (informativa) | 89,61 % de línea (69/77); ramas 11/16 (68,75 %); instrucción 310/332 (93,37 %) | n/a | n/a |

Las 8 líneas no cubiertas son 2 de `Application` y 6 preexistentes de HIST-001 (`GlobalExceptionHandler`
2, `ApiErrorController` 4); ninguna pertenece a este cambio. El `check` de JaCoCo (`BUNDLE`,
`LINE ≥ 0.80`) informa `All coverage checks have been met.` Sonar mantiene el periodo de fuga
`PREVIOUS_VERSION` en 2026-12-08, por lo que las métricas «new» se refieren al código de HIST-001 y se
registran solo como informativas.

## Calidad

Herramienta: SonarQube `9.9.8.100196` (servicio `sonarqube:9000`, `GET /api/system/status` → `200`,
`status: UP`). Análisis ejecutado en esta iteración con `sonar-maven-plugin 4.0.0.4121` y `SONAR_TOKEN`
del entorno: `ANALYSIS SUCCESSFUL`; tarea de procesamiento `AaJxRF9Z9t26ygShr6YN` en estado `SUCCESS`
(`executionTimeMs: 1980`).

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Complejidad | Ciclomática 35; cognitiva 4 (sin cambios respecto a HIST-001) | informativa | n/a |
| Duplicación | 0,0 % (`duplicated_lines_density = 0.0`, `duplicated_lines = 0`, `duplicated_blocks = 0`) | 5% | Sí |
| Warnings | 0 issues, 0 bugs, 0 code smells, 0 vulnerabilidades; `ncloc = 386`, 14 ficheros | informativa | n/a |

**Quality Gate de SonarQube: `ERROR`.** Única condición en rojo:
`new_security_hotspots_reviewed = 0.0` (umbral 100) por **1 security hotspot HIGH en estado
`TO_REVIEW`** en `ApiErrorController.java:27` (`ruleKey: java:S3752`, `key: AaJaT8oax7INqztRch2c`,
creado el 2026-12-09), heredado de HIST-001 (VAL-005). El resto en verde (`new_coverage 83.6 ≥ 80`,
`new_duplicated_lines_density 0.0 ≤ 3`, ratings 1.0). Governance no fija el Quality Gate de SonarQube
como umbral; los umbrales de Governance (cobertura ≥ 80 % y duplicación ≤ 5 %) se cumplen y no hay
código Java nuevo en HIST-002.

## Rendimiento e integraciones

Sin umbral definido en Governance: valores informativos. Este contenedor no puede ejecutar Docker
(`command -v docker` sin salida), por lo que **todo lo de esta sección procede de E1 aportado por la
persona** y se cita sin estimar:

| Medición (E1) | Valor registrado | Observación de Validation |
|---|---|---|
| Commit de la ejecución completa | `dca4bdd543b4a0f7fd3028966342e35a117f9b45` | Diferencia con `HEAD` solo en `DESIGN-002.md` y `E1-HIST-002.md`; artefactos idénticos |
| Tiempo de build (`--no-cache`, `Measure-Command`) | **113,3934683 s** (ejecución completa); 110,1771984 s (ejecución anterior) | Magnitud coherente con E0-bis (125,3 s de build de la etapa runtime endurecida) y con las dos ejecuciones previas |
| Tamaño de imagen | `app-house-backend:0.1.0` 359 MB (`358751801` bytes); `runtime-hardened` 359 MB (`358751685` bytes) | Coherente con E0-bis; la diferencia de 16 B entre ejecuciones corresponde a builds distintos |
| `Test-Path .env` | `False` | Entorno limpio: el arranque no depende de `.env` |
| Tiempo de despliegue (`up -d --force-recreate` + sondeo cada 500 ms hasta `healthy`) | **7,8616381 s** | **Coherente** con `Created 2026-12-13T19:57:13.639641148Z` / `StartedAt 2026-12-13T19:57:13.906085527Z` (0,266 s entre ambos) y con el paso 4. Ver criterio y aritmética en el Resumen; CA5 cumple |
| Estado y health check (paso 4) | `CREATED 8 seconds ago`, `Up 7 seconds (healthy)`, `127.0.0.1:8082->8080/tcp` | Coherente con la medición dentro de ±1 s (|7,86 − 7| = 0,86 s); correcto (CA1) |
| `GET /api/v1/ping` y readiness (paso 5) | `{"status":"ok"}`; `{"status":"UP"}`; publicación `127.0.0.1:8082` | Salida legible en esta ejecución (corrige parcialmente VAL-007); correcto (CA1) |
| Log de sondas del health check | 5 sondas entre 20:10:42.401682635Z y 20:11:22.587195274Z, cadencia 10,03 s, `ExitCode 0`, `Status healthy`, `FailingStreak 0` | Consistente con `interval: 10s` y con el estado `healthy`, pero **capturado 808,5 s después de `StartedAt`**: no contiene la sonda de transición y la comprobación literal `End ≈ StartedAt + despliegue` no es aplicable (VAL-011) |
| Política de reinicio efectiva (paso 4/6) | `unless-stopped 0 healthy running`; `docker compose config` con `restart: unless-stopped` | Correcto y suficiente para CA4 documental (iteración 6) |
| Paso 6 (recuperación) | `Tras 40s: unless-stopped 0 healthy running` tras `kill -9 1` al PID 1 | Intento inconcluso (PID 1 protegido, no root, `cap_drop: ALL`); CA4 es documental desde la iteración 6 (RSK-022) |
| Límites efectivos | `HostConfig.Memory = 536870912`, `PidsLimit = 256`; `memory.max = 536870912` | Coherente con `mem_limit: 512m` y `pids_limit: 256` |
| Usuario no root, raíz de solo lectura, `/tmp` | `uid=10001(app) gid=10001(app)`; `tmp-ok`; `touch /app/probe` → `Read-only file system` | Correcto; coincide con el diseño (complementa a Security) |
| `docker compose config` | `read_only: true`, `cap_drop: [ALL]`, `no-new-privileges`, `tmpfs /tmp`, `restart: unless-stopped`, publicación `127.0.0.1:8082`, `interval: 10s`, `start_period: 1m0s` | Correcto y coherente con DESIGN-002 |
| OSV imagen final (`osv-scanner 2.7.1`) | `No issues found` para `app-house-backend:0.1.0` (358 dirs/2301 inodes recorridos) | Criterio duro de ADR-004 cumplido (lo verifica Security) |
| OSV runtime endurecida (E0-bis) | `No issues found`; imagen `sha256:fa6ea92c…` | Criterio duro de ADR-004 cumplido (lo verifica Security) |
| `docker version` / `docker compose version` | No volcado en el paso 0 de esta ejecución | Entorno de medición no declarado (VAL-007) |

Integraciones: el alcance no incluye base de datos, Redis ni servicios externos (excluidos en HIST-002);
el único punto de integración es el health check del orquestador contra Actuator readiness, verificado
`healthy` en E1. Tiempo de build de referencia del proyecto (`mvn -B clean verify`): 01:10 min.

## Secretos

Búsquedas reales ejecutadas en la raíz (excluyendo `.git`, `target`, `node_modules`):

```bash
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9]{20,}' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (exit 1)
grep -InE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore
# -> sin coincidencias en los artefactos del cambio (exit 1)
git ls-files | grep -E '(^|/)\.env$'    # -> sin salida (ningún .env versionado)
git check-ignore -v .env                # -> .gitignore:4:.env  (excluido)
```

El `Dockerfile` no tiene `ARG`/`ENV` con credenciales ni `COPY .env`; `docker-compose.yml` solo declara
`SERVER_PORT` y `JAVA_TOOL_OPTIONS`; `.env.example` únicamente variables no sensibles (`APP_BIND_ADDR`,
`APP_HOST_PORT`, `APP_IMAGE_TAG`, `JAVA_TOOL_OPTIONS`). E1 (`docker compose config` y `docker history`,
aportados por la persona) no muestra secretos.

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos (sin cambios de código) |
| Configuración | Sin hallazgos |

## Cumplimiento de estándares

| Estándar | Cumple | Observaciones |
|----------|--------|---------------|
| Spring | N/A | HIST-002 no modifica `backend/src/**` ni `backend/pom.xml`; el backend sigue como se validó en VALIDATION-001 |
| Angular | N/A | Sin cambios en `frontend/` |
| Git | No | Rama `feature/HIST-002-deployment` conforme al patrón `feature/*`, sin commits en `master` y con EOL `LF` correcto (`git check-attr -a` sobre `Dockerfile`, `docker-compose.yml`, `.env.example` y `.dockerignore` → `text: set`, `eol: lf`; 0 ficheros con CRLF). Incumple por VAL-003 (rama no publicada, sin PR) y VAL-004 (6 de los 22 commits del rango `master..HEAD` no siguen `tipo: descripción`; 5 no citan HIST-002; hay un merge) |

Observación sin impacto: el diff de `.gitignore` aparece como binario porque `master` lo tenía en
UTF-16LE; la versión de la rama es UTF-8, sin CRLF y operativa (`git check-ignore` resuelve `.env`).

Además, el diff `master..HEAD` incluye `AGENTS.md` modificado (1 línea; cambio de framework) dentro de la
rama de la historia, contra la regla 11 de `AGENTS.md`; ver VAL-010.

## Test de regresión (solo Bugfix)

N/A — Loop Feature.

## Integridad de pruebas existentes (solo Refactor)

N/A — Loop Feature. No hay cambios en pruebas (`git diff master..HEAD -- backend/src` vacío).

## Criterios de aceptación

| Criterio | Evidencia | Resultado |
|----------|-----------|----------|
| CA1. `docker compose build` y `docker compose up` dejan el backend `healthy` | E1 (persona): build `--no-cache` con `ExitCode 0` y `up -d --force-recreate` hasta `healthy`; `Up 7 seconds (healthy)`, `127.0.0.1:8082->8080/tcp`; `GET /api/v1/ping` → `{"status":"ok"}`; readiness `{"status":"UP"}`; E0-bis acredita un build del `Dockerfile` | Cumple |
| CA2. Ningún secreto en imágenes, Compose ni scripts | `grep` de patrones genéricos y de alta confianza sin coincidencias; ningún `.env` versionado; `Dockerfile` sin `ARG`/`ENV` sensibles; E1 `docker compose config` y `docker history` sin secretos | Cumple |
| CA3. Versiones de imagen fijadas (sin `latest`) | `Dockerfile`: `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…78320` (línea 9) y `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…4af474` (línea 23), idénticos a E0; `APP_IMAGE_TAG` por defecto `0.1.0`; sin `latest` en Compose ni en el `Dockerfile` | Cumple |
| CA4. Estrategia de recuperación documentada | DESIGN-002 §«Estrategia de recuperación» (reinicio `unless-stopped`, sin volúmenes por ausencia de estado, reversión por etiqueta, pérdida de logs acotada); E1 registra la política efectiva (`unless-stopped 0 healthy running`) y `docker compose config` con `restart: unless-stopped`. La demostración en ejecución se retiró del criterio (RSK-022, riesgo aceptado) | Cumple (documental, según la iteración 6) |
| CA5. Tiempo de build, tiempo de despliegue y tamaño de imagen medidos y registrados | Build **113,3934683 s** y tamaño **358 751 801 B** (359 MB) registrados en E1; despliegue **7,8616381 s** coherente con `Created` 19:57:13.639641148Z / `StartedAt` 19:57:13.906085527Z y con el paso 4 (`CREATED 8 seconds ago`, `Up 7 seconds (healthy)`, ±1 s), con log de sondas interno consistente (10,03 s de cadencia, `ExitCode 0`, `healthy`) | Cumple (VAL-001 cerrado; ver VAL-011 para la limitación del volcado del log) |

Verificaciones que Validation **no** puede ejecutar (sin Docker en el entorno): `docker compose
build/up`, `docker port`, `docker inspect`, `docker history`, `osv-scanner scan image`. Todas se citan
únicamente desde E0/E1 como aportadas por la persona.

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| VAL-001 | Alta | **Tiempo de despliegue de E1: cerrado tras el cambio de criterio de la iteración 8.** La cifra de la ejecución completa (`7,8616381 s` hasta `healthy`, `up -d --force-recreate`, sondeo cada 500 ms) es coherente con `Created`/`StartedAt` (0,266 s entre creación y arranque, dentro de la ventana medida), con el paso 4 (`CREATED 8 seconds ago`, `Up 7 seconds (healthy)`; |7,86 − 7| = 0,86 s ≤ 1 s) y no está contradicha por el log de sondas (cadencia 10,03 s ≈ `interval: 10s`, `ExitCode 0`, `healthy`, `FailingStreak 0`). Tres ejecuciones independientes dan la misma magnitud (7,098 / 7,319 / 7,862 s). La cota teórica de 10 s de la iteración 7 se retiró por errónea (RSK-024) y no se reaplica: no hay herramienta en este entorno que pueda ejecutar Docker para sostenerla. Ver la limitación residual del volcado en VAL-011 | **Cerrado** (iteración 3) |
| VAL-002 | Alta | **Recuperación no demostrada y contenedor terminando `exited` tras `docker kill`.** La iteración 6 del diseño (aprobada) convierte CA4 en documental: E1 registra la política efectiva (`unless-stopped`, `RestartCount 0`, `restart` en `docker compose config`) y la estrategia está en DESIGN-002 y en el guion E1. El comportamiento observado con `docker kill` (parada manual con `unless-stopped`) es el esperado. La demostración en ejecución y su riesgo quedan registrados en RSK-022 como aceptados | **Cerrado** (iteración 2) |
| VAL-003 | Media (proceso) | Rama `feature/HIST-002-deployment` sin publicar y sin PR: no tiene upstream (`git branch -vv`) y `git ls-remote --heads origin` solo devuelve `master` y `feature/HIST-001-backend-skeleton`. Incumple el Git Standard (PR obligatoria) e impide actualizar la PR con los informes. No es defecto de código | Abierto |
| VAL-004 | Media (trazabilidad) | 6 de los 22 commits de `master..HEAD` no siguen el formato obligatorio `tipo: descripción`: `2e13e17 E1 para his002`, `26e686f E01-HIST002`, `38cbc03 iteracion 3`, `6f3b258 mend`, `e8c74d1 documento de diseño y decisiones arquitectonicas` y el merge `70cd87c`; 5 no citan `HIST-002`. Los 16 restantes sí cumplen | Abierto |
| VAL-005 | Media (heredado) | Quality Gate de SonarQube en `ERROR` por `new_security_hotspots_reviewed = 0.0` (umbral 100) a causa de 1 hotspot HIGH `TO_REVIEW` en `ApiErrorController.java:27` (`java:S3752`), ya registrado como VAL-009 en VALIDATION-001 (HIST-001). Confirmado hoy contra la API (`/api/hotspots/search` → 1 hotspot, `TO_REVIEW`, `HIGH`, creado 2026-12-09; `/api/issues/search` → 0 issues). No lo introduce HIST-002 (sin cambios Java) ni incumple los umbrales de Governance | Abierto |
| VAL-006 | Baja (trazabilidad de evidencia) | E0 declara `Commit: 7dbc2199…`, que no contiene ningún artefacto de despliegue; E0-bis no declara commit del repositorio (solo el `commit` de `osv-scanner`) y su log muestra el aviso `FromAsCasing: 'as' and 'FROM' … (line 23)`, propio de una etapa declarada `as runtime` en minúsculas, mientras el `Dockerfile` actual usa `AS runtime` en la línea 23. La diferencia es de nomenclatura de etapa y no altera el resultado OSV (`No issues found`), pero E0-bis debería declarar el commit exacto construido | Abierto |
| VAL-007 | Baja (calidad de evidencia) | E1 ha mejorado: el paso 5 de la ejecución completa ya muestra `{"status":"UP"}` legible (antes, códigos de carácter). Sigue faltando la salida de `docker version`/`docker compose version` que el guion exige en el paso 0, por lo que el entorno medido no queda declarado | Abierto (parcialmente corregido) |
| VAL-008 | Baja (documentación) | `docs/operations/despliegue.md` no existe todavía (`ls docs/operations` → no such file or directory). Es el destino de la guía de operación según DESIGN-002 y corresponde al Harness Documentation, posterior a Validation; no bloquea este Harness, pero CA4 quedará documentada de forma definitiva solo cuando se cree | Abierto |
| VAL-009 | Media (integridad de evidencia) | E1 agrupa **tres** ejecuciones con commits distintos (`4de421c`, `4e3dc96`, `dca4bdd`) sin delimitar qué bloque pertenece a cada una; conserva restos de la ejecución anterior (`Tras 40s: … unhealthy exited` en el bloque «4 y 6» antiguo) justo antes de pasos que requieren el contenedor activo. En esta iteración los tiempos ya aparecen en formato crudo de PowerShell en español (`113,3934683`, `7,8616381`), no re-tecleados, lo que mejora el hallazgo. Los artefactos evaluados no cambian entre esos commits, por lo que la evidencia sigue siendo aplicable | Abierto (parcialmente corregido) |
| VAL-010 | Media (proceso) | El diff `master..HEAD` incluye `AGENTS.md` (1 línea; cambio de framework) dentro de la rama de la historia. La regla 11 de `AGENTS.md` exige que los cambios de framework se commiteen en una rama `chore/*`, nunca en la rama de una historia. DESIGN-002 lo reconoce como nota de gobernanza pendiente. No es defecto del cambio de despliegue, pero afecta a la limpieza del alcance que revisa Review | Abierto |
| VAL-011 | Media (integridad de evidencia) | El volcado del log de sondas (`docker inspect --format "{{json .State.Health}}"`) que exige DESIGN-002 iteración 8 **no es contemporáneo ni está versionado**: sus 5 sondas van de `20:10:42.402` a `20:11:22.587`, es decir 808,5 s después de `StartedAt` (`19:57:13.906`), por lo que no contiene la sonda que produjo la transición a `healthy` a los ~8 s y la comprobación literal `End ≈ StartedAt + despliegue` del guion no es aplicable; además está pegado al final del fichero, fuera de bloque de código y sin encabezado, y **solo existe como modificación no commiteada** del árbol de trabajo. No invalida la medición (coherente con `Created`/`StartedAt` y con el paso 4) ni contradice el estado `healthy`, pero deja esa comprobación sin acreditar. Remedio mínimo: volcar `.State.Health` inmediatamente después del sondeo del paso 3 y commitear la evidencia | Abierto |
| VAL-012 | Baja (documentación de diseño) | La tabla «Aprobación» de DESIGN-002 no tiene fila para la iteración 7 (sí para la 8), aunque la tabla «Control de iteraciones» la marca como aprobada el 2026-12-13. Inconsistencia documental sin efecto sobre el cambio ni sobre los criterios | Abierto |

### Hallazgos de iteraciones anteriores que afectan a este cambio

Estado comprobado hoy: **VAL-001 se cierra** (criterio de coherencia de la iteración 8); **VAL-002 sigue
cerrado**; **VAL-003, VAL-004, VAL-005, VAL-006, VAL-007, VAL-008, VAL-009 y VAL-010 siguen abiertos**,
con las comprobaciones descritas. VAL-007 y VAL-009 quedan **parcialmente corregidos** en esta
iteración. El hallazgo heredado de HIST-001 que condiciona una métrica (**VAL-009 de VALIDATION-001**,
hotspot de SonarQube en `ApiErrorController.java:27`) permanece abierto y se registra aquí como VAL-005.
Nuevos en esta iteración: **VAL-011** (Media) y **VAL-012** (Baja).

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen todas las condiciones del Quality Gate de `validation.md`: compilación correcta
(`BUILD SUCCESS`), 27/27 pruebas en verde, cobertura global 89,61 % con el `check` de JaCoCo superado (no
hay código nuevo que medir), duplicación 0,0 % (≤ 5 %), sin secretos, CA1–CA5 verificados (CA5 tras el
cierre de VAL-001 por el criterio de coherencia de DESIGN-002 iteración 8) y sin hallazgos Críticos ni
Altos abiertos. Los hallazgos Medios y Bajos (VAL-003 a VAL-012) se registran y no bloquean por sí solos;
la valoración global y la decisión final corresponden a Review. Iteración 3 de 3: no hay margen para otra
iteración de Validation sin escalar a una persona.

## Recomendaciones

- **DevOps / persona con Docker (VAL-011):** ejecutar el volcado de `.State.Health` inmediatamente después
  del sondeo del paso 3 (y volcar `docker version` y `docker compose version` en el paso 0), pegar la
  salida cruda en un bloque con encabezado propio y **commitearla** antes de Review. No es bloqueante,
  pero es lo único que falta para que la comprobación `End ≈ StartedAt + despliegue` quede acreditada tal
  como la redacta el diseño.
- **DevOps:** publicar `feature/HIST-002-deployment` y abrir la PR vinculada a HIST-002 con
  VALIDATION-002 y los informes posteriores (VAL-003).
- **Equipo:** usar `tipo: descripción` citando `(HIST-002)` en los commits nuevos; no reescribir
  historial ya publicado sin confirmación humana (VAL-004). Trasladar el cambio de `AGENTS.md` a una rama
  `chore/*` (VAL-010).
- **Development (HIST-001):** revisar el hotspot `java:S3752` de `ApiErrorController` en SonarQube para
  dejar el Quality Gate en verde antes de Review (VAL-005).
- **Persona que aporte nueva evidencia:** que E0-bis declare el commit exacto construido (VAL-006).
- **Documentation:** crear `docs/operations/despliegue.md` con build, variables (`APP_BIND_ADDR`,
  `APP_HOST_PORT`), health check, recuperación, reproducibilidad por digest y límites conocidos
  (VAL-008); y añadir la fila de la iteración 7 en la tabla de aprobación de DESIGN-002 (VAL-012).
- **Review:** valorar si el log de sondas (VAL-011) debe quedar acreditado antes del merge; Validation no
  lo considera bloqueante pero la decisión global es de Review.

## Anexo: evidencia de ejecución

| Comprobación | Comando | Resultado real |
|---|---|---|
| Rama y commit | `git branch --show-current`; `git rev-parse HEAD` | `feature/HIST-002-deployment`; `28bfeee3e16154e790095d34beacafc3b47f7b14` |
| Fecha | `date +%F` | `2026-12-13` |
| Estado del árbol | `git status --porcelain` | `M docs/evidence/E1-HIST-002.md` (ver VAL-011); el resto limpio |
| Sin cambios de código | `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend` | vacío (solo artefactos de despliegue, diseño, ADR y evidencias) |
| Ficheros del cambio | `git diff --name-status master..HEAD` | `A .env.example`, `A .gitattributes`, `M .gitignore`, `M AGENTS.md`, `A backend/.dockerignore`, `A backend/Dockerfile`, `A docker-compose.yml`, `A docs/adr/ADR-002.md`, `A docs/adr/ADR-003.md`, `A docs/adr/ADR-004.md`, `A docs/design/DESIGN-002.md`, `A docs/evidence/E0-HIST-002.md`, `A docs/evidence/E1-HIST-002.md`, `A docs/reports/VALIDATION-002.md` |
| Evidencia E1 vs HEAD | `git diff --stat 4de421c..HEAD`, `4e3dc96..HEAD`, `dca4bdd..HEAD` sobre los artefactos del cambio | vacío en los tres; `git diff --name-status dca4bdd..HEAD` solo `M docs/design/DESIGN-002.md` y `M docs/evidence/E1-HIST-002.md` |
| Build y pruebas | `mvn -B clean verify` (en `backend/`) | `BUILD SUCCESS`, 27/27, `All coverage checks have been met.`, 01:10 min |
| Warnings de compilación | `mvn -B clean test-compile` + `grep -i WARN` | sin salida |
| Cobertura | `awk` sobre `backend/target/site/jacoco/jacoco.csv` | 69/77 líneas (89,61 %); 68/74 (91,89 %) sin `Application`; ramas 11/16 (68,75 %); instrucción 310/332 (93,37 %) |
| Calidad | `mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend -Dsonar.token=$SONAR_TOKEN` | `ANALYSIS SUCCESSFUL`; CE `AaJxRF9Z9t26ygShr6YN` `SUCCESS`; duplicación 0,0 %; complejidad 35; cognitiva 4; 0 issues; 1 hotspot `TO_REVIEW`; QG `ERROR` solo por `new_security_hotspots_reviewed` |
| API de SonarQube | `/api/system/status`, `/api/ce/task`, `/api/qualitygates/project_status`, `/api/measures/component`, `/api/issues/search`, `/api/hotspots/search` | `9.9.8.100196` `UP`; medidas y estado registrados arriba; 0 issues; 1 hotspot `java:S3752` en `ApiErrorController.java:27` |
| Aritmética de coherencia de CA5 | cálculo sobre los timestamps de E1 (`Created`, `StartedAt`, `Start` de las 5 sondas) y el valor medido | `StartedAt − Created = 0,266 s`; primera sonda a `+808,5 s` de `StartedAt`; cadencia 10,032–10,041 s; `Up 7 s` vs `7,86 s` → diferencia 0,86 s |
| Secretos | `grep` de patrones genéricos y de alta confianza; `git ls-files`; `git check-ignore -v .env` | sin coincidencias; ningún `.env` versionado; `.env` ignorado en `.gitignore:4` |
| EOL y atributos | `git check-attr -a backend/Dockerfile docker-compose.yml .env.example backend/.dockerignore`; `grep -c $'\r'` | `text: set`, `eol: lf` en los cuatro; 0 líneas CRLF en los seis artefactos |
| `@Disabled`/`@Ignore` | `grep -rn "@Disabled\|@Ignore" src/test` | sin coincidencias |
| Publicación de rama | `git branch -vv`; `git ls-remote --heads origin` | sin upstream; remoto solo con `master` y `feature/HIST-001-backend-skeleton` |
| Formato de commits | `git log --format='%h %s' master..HEAD` | 22 commits; 6 sin `tipo: descripción` |
| Entorno sin Docker | `command -v docker`; `command -v docker-compose`; `command -v osv-scanner` | sin salida en los tres: las métricas de operación solo pueden citarse desde E0/E1 |
| Evidencia E0/E1 | lectura de `docs/evidence/E0-HIST-002.md` y `E1-HIST-002.md` | citada como aportada por la persona; build 113,3934683 s; size 358 751 801 B; `Test-Path .env` False; `healthy`; política `unless-stopped`; OSV final y E0-bis `No issues found`; despliegue 7,8616381 s (coherente); log de sondas no contemporáneo (VAL-011) |
