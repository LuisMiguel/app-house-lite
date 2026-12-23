# VALIDATION-005

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | VALIDATION-005 |
| Loop | Feature |
| Elemento de origen | HIST-005 — Completitud y observabilidad de evidencias de despliegue (E1) y consumo de recursos (`docs/backlog/HIST-005.md`) |
| DESIGN | DESIGN-005 (iteración 1, aprobada el 2026-12-16) |
| Pull Request / rama | PR **#9** abierta (`docs: add DESIGN-005 and clean E1 evidence (HIST-005)`, estado `open`, `head.ref = feature/hist-005-e1-observability`, `base.ref = master`) sobre la rama `feature/hist-005-e1-observability` (publicada: `origin/feature/hist-005-e1-observability` = `d96d798`) |
| Commit validado | `d96d79868e98882905f7e24a95bc56867a3bd178` (`d96d798 docs: Evidencias E1-HIST-002 para HIST-005`) |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-16 |

Alcance validado: `git diff --name-status master..HEAD` → `A docs/design/DESIGN-005.md`,
`M docs/evidence/E1-HIST-002.md`. No hay cambios en `backend/src`, `backend/pom.xml`, `frontend`,
`backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`, `.gitattributes`
ni `.gitignore` (`git diff --stat master..HEAD -- <esos paths>` vacío). Árbol de trabajo limpio
(`git status --porcelain` sin salida). `docs/operations/despliegue.md` aún no se actualiza: corresponde
a Documentation, posterior a Validation según DESIGN-005 §4.

No existe `docs/evidence/E1-HIST-005.md`: DESIGN-005 §1–2 y RSK-060 deciden que la evidencia de esta
historia **sustituye** `docs/evidence/E1-HIST-002.md` (histórico conservado en Git). Por tanto la
evidencia evaluada es `docs/evidence/E1-HIST-002.md` en `d96d798`.

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Validation |
|---|---|---|---|
| 1 | 2026-12-16 | Primera validación de HIST-005 (DESIGN-005 aprobado, la persona aportó la ejecución limpia E1 en `d96d798`, rama publicada y PR #9 abierta) | **Aprobado**: 29/29 pruebas en verde y `BUILD SUCCESS`, cobertura del código nuevo/modificado N/A (no hay código de aplicación modificado), global 94,81 % de línea, duplicación 0,0 %, Quality Gate de SonarQube `OK`, CA1–CA4 verificados con la evidencia aportada por la persona, sin hallazgos Críticos ni Altos. Hallazgos no bloqueantes VAL-001 (Medio) a VAL-005 (Bajo) |

### Comprobación de la evidencia aportada por la persona

`docs/evidence/E1-HIST-002.md` está versionado en la rama (`d96d798`). Se cita como **aportado por la
persona** (regla 12 de `AGENTS.md`): este contenedor no tiene Docker ni `osv-scanner`
(`command -v docker` y `command -v osv-scanner` sin salida, `rc=1`), por lo que sus valores no se
reproducen, no se completan y no se estiman aquí.

| Comprobación | Resultado |
|---|---|
| Commit declarado en E1 (`git rev-parse HEAD` único, `docs/evidence/E1-HIST-002.md:3`) | `d2502de7eccd97323868f08bf473f2832a42b7a2` (= `git rev-parse d2502de`, commit `docs: add DESIGN-005 (HIST-005)`) |
| Commit validado (HEAD) | `d96d79868e98882905f7e24a95bc56867a3bd178` |
| `git diff --stat d2502de..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/src backend/pom.xml frontend` | **vacío** (la evidencia es válida para los artefactos evaluados) |
| `git diff --name-only d2502de..HEAD` | `docs/evidence/E1-HIST-002.md` (solo `docs/`, criterio de validez 2 de DESIGN-005 §2) |
| Restos de ejecuciones anteriores | 0: `grep -nE '4de421c\|4e3dc96\|dca4bdd'` sin coincidencias; el fichero pasó de 372 a 219 líneas (`142 insertions, 294 deletions`) |
| Commits distintos declarados | 1 (una sola línea `git rev-parse HEAD`; las demás trazas `Git commit:`/`GitCommit:` pertenecen a `docker version` y a `osv-scanner --version`) |
| `docker version` / `docker compose version` | Presentes (`:6-32` cliente y servidor 29.8.1, Docker Desktop 4.93.0; `:33` `Docker Compose version v5.5.1`) |
| `git status --porcelain` registrado en la captura | `?? run-E1.ps1` (único elemento; fichero auxiliar que el propio guion declara «local, no versionado»; ver VAL-004) |
| `Test-Path .env` registrado | `False` (sin `.env` en el árbol medido) |
| Formato del fichero de evidencia | **No conforme** a DESIGN-005 §2: 0 bloques de código (recuento de líneas que empiezan por tres acentos graves = 0), sin encabezados Markdown por paso (solo la línea 1, con BOM UTF-8), título `## E1-HIST-002 REpeticion para HIST-005 (2026-12-16)` en lugar del canónico (ver VAL-002) |

## Resumen

Validación de HIST-005 sobre `d96d798`. La historia no modifica código de aplicación ni artefactos de
despliegue: define el guion E1 limpio en DESIGN-005 y versiona la ejecución limpia de la persona en
`docs/evidence/E1-HIST-002.md`.

Resultado: **Aprobado**. `mvn -B clean verify` compila y pasa **29/29** pruebas con el `check` de JaCoCo
superado (`All coverage checks have been met.`); no hay código nuevo ni modificado que medir (cobertura
global **94,81 % de línea**, 73/77); duplicación **0,0 %** y Quality Gate de SonarQube **`OK`**; sin
secretos; CA1–CA4 se cumplen con evidencia de herramienta y con la evidencia aportada por la persona,
incluida la observabilidad que VAL-011/DEP-008 dejaron abierta (volcado `.State.Health` contemporáneo:
última sonda `End` a **10,54 s** de `StartedAt`, frente a los 808,5 s del caso anterior). Quedan cinco
hallazgos no bloqueantes (uno Medio de formato de evidencia y cuatro Bajos). La valoración global y la
decisión final corresponden a Review.

## Resultados de pruebas

Comando ejecutado en `backend/` sobre el commit validado (2026-12-16):

```bash
mvn -B clean verify
```

Salida real de esta iteración:

```text
[INFO] Tests run: 29, Failures: 0, Errors: 0, Skipped: 0
[INFO] All coverage checks have been met.
[INFO] BUILD SUCCESS
[INFO] Total time:  01:32 min
[INFO] Finished at: 2026-12-16T13:10:04Z
```

La traza de `GlobalExceptionHandler` que aparece en el log es la excepción esperada del caso de error
capturada en `GlobalExceptionHandlerTest`; no es un fallo (`failures="0"` y `errors="0"` en los 8 XML de
Surefire). Sin `@Disabled`/`@Ignore` en `src/test` (`grep -rn "@Disabled\|@Ignore" backend/src/test` sin
coincidencias). Totales de `backend/target/surefire-reports/TEST-*.xml`: `tests=29 errors=0 skipped=0
failures=0`.

| Tipo | Comando | Ejecutadas | Correctas | Fallidas |
|---------|---------|---------|---------|---------|
| Unit (JUnit 5 puro) | `mvn -B clean verify` | 4 | 4 | 0 |
| Web slice (`@WebMvcTest`) | `mvn -B clean verify` | 1 | 1 | 0 |
| Manejo de errores (MockMvc standalone) | `mvn -B clean verify` | 12 | 12 | 0 |
| Integration (`@SpringBootTest` + MockMvc) | `mvn -B clean verify` | 7 | 7 | 0 |
| Arquitectura (ArchUnit) | `mvn -B clean verify` | 5 | 5 | 0 |
| Frontend (componentes) | N/A — `frontend/` solo contiene `.gitkeep` (`ls -a frontend`) | — | — | — |
| E2E | N/A — sin suite E2E en el alcance | — | — | — |
| **Total** | `mvn -B clean verify` | **29** | **29** | **0** |

Desglose por clase (Surefire XML): `HexagonalArchitectureTest` 5, `ApiDocsDisabledByDefaultTest` 1,
`PingApiIntegrationTest` 6, `PingControllerTest` 1, `PingResponseMapperTest` 2, `PingServiceTest` 2,
`ApiErrorControllerTest` 5, `GlobalExceptionHandlerTest` 7. Todas con `failures="0"` y `errors="0"`.

## Cobertura

Fuente: `backend/target/site/jacoco/jacoco.csv` generado por `jacoco-maven-plugin 0.8.16` en la
ejecución de `mvn -B clean verify` de esta iteración (suma de `LINE_COVERED`/`LINE_MISSED`). Contraste
con SonarQube 9.9.8 (`/api/measures/component?component=app-house-backend`): `line_coverage = 94.8`,
`coverage = 94.6`, `branch_coverage = 93.8`.
`git diff --stat master..HEAD -- backend/src backend/pom.xml frontend` vacío: no hay código de
aplicación nuevo ni modificado.

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Código nuevo/modificado | **N/A**: no se modifica código de aplicación (solo `docs/design/DESIGN-005.md` y `docs/evidence/E1-HIST-002.md`) | 80% | N/A (no hay código que medir; no puede quedar por debajo) |
| Conjunto del backend, sin `com.apphouse.Application` | 97,30 % de línea (72/74) | 80% | Sí |
| Global (informativa) | 94,81 % de línea (73/77); instrucción 318/332 (95,78 %); ramas 15/16 (93,75 %) | n/a | n/a |

Las 4 líneas no cubiertas son 2 de `Application` y 2 preexistentes de `GlobalExceptionHandler`; ninguna
pertenece a este cambio. El `check` de JaCoCo (`BUNDLE`, `LINE ≥ 0.80`) informa `All coverage checks have
been met.`

## Calidad

Herramienta: SonarQube `9.9.8.100196` (servicio `sonarqube:9000`, `GET /api/system/status` → `200`,
`status: UP`). Análisis ejecutado en esta iteración con `sonar-maven-plugin 4.0.0.4121` y `SONAR_TOKEN`
del entorno: `ANALYSIS SUCCESSFUL`; revisión del proyecto
`d96d79868e98882905f7e24a95bc56867a3bd178` (`/api/project_analyses/search`); tarea de procesamiento
`AaJ--rIX9t26ygShr6ZK` en estado `SUCCESS` (`executionTimeMs: 5589`, `warningCount: 0`).

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Complejidad | Ciclomática 35; cognitiva 4 | informativa | n/a |
| Duplicación | 0,0 % (`duplicated_lines_density = 0.0`, `duplicated_lines = 0`, `duplicated_blocks = 0`) | 5% | Sí |
| Warnings | 0 issues, 0 bugs, 0 code smells, 0 vulnerabilidades (`ncloc = 397` devuelto por la API) | informativa | n/a |

**Quality Gate de SonarQube: `OK`.** Condiciones: `new_reliability_rating = 1`,
`new_security_rating = 1`, `new_maintainability_rating = 1`, `new_coverage = 98.2` (≥ 80),
`new_duplicated_lines_density = 0.0` (≤ 3) y `new_security_hotspots_reviewed = 100.0`. El único
hotspot es `java:S3752` en `ApiErrorController.java:38`, estado `REVIEWED`/`SAFE` con justificación de
HIST-003; no pertenece a este cambio y no hay hotspots pendientes.

## Rendimiento e integraciones

Sin umbral definido en Governance: valores informativos. Este contenedor no puede ejecutar Docker
(`command -v docker` sin salida), por lo que los valores de operación proceden únicamente de
`docs/evidence/E1-HIST-002.md`, aportada por la persona, y se citan sin estimar:

| Medición (E1, persona) | Valor registrado | Observación de Validation |
|---|---|---|
| Commit de la ejecución | `d2502de7eccd97323868f08bf473f2832a42b7a2` | Diferencia con HEAD solo en `docs/evidence/E1-HIST-002.md`; los artefactos evaluados son idénticos |
| Build limpio | `docker compose build --no-cache`; `Build ExitCode: 0`, `Build TotalSeconds: 115,5242395`; `[+] Building 112.7s (18/18) FINISHED` | Coherente entre sí (112,7 s de BuildKit vs 115,5 s del cronómetro que incluye `down` previo) |
| Imagen final | `Id` `sha256:96526e50ae4e0d26a5cd47705515378d6c9e1066064dce4fbad2846cd4b6b142`, `Size` `358923914` B, `docker images` → `359MB` | El `Id` coincide con el `manifest list` exportado en el build (`:67`) y con la primera fila de `docker history` (`:182`); coherente |
| Despliegue hasta `healthy` | `12,7169887 s`; `[4]` → `Up 12 seconds (healthy)`, `Created` 13 s antes | Coherente con el sondeo cada 500 ms y con `StartedAt` |
| Consumo en arranque | `docker stats --no-stream`: CPU 242,98 %, 139,6 MiB / 512 MiB (27,26 %), 18 PIDs | Muestra lanzada en paralelo al `up`; por debajo de `mem_limit`/`pids_limit` |
| Límites efectivos | `536870912` B (512 MiB) y `256` PIDs; `unless-stopped 0 false running healthy` | Confirma `mem_limit: 512m` y `pids_limit: 256` de Compose |
| Consumo bajo petición | `docker stats --no-stream`: CPU 161,87 %, 167,4 MiB / 512 MiB (32,70 %), 29 PIDs; 4 trabajos de 10 s → `OK=1384/1485/1523/1560 ERR=0` | Sin agotar límites ni errores de petición |
| OOM / reinicios | `.State.OOMKilled` = `false` en arranque (`:99`) y tras la carga (`:128`); `RestartCount 0` en ambos | CA4 acreditado: los límites son suficientes en los dos escenarios |
| OSV de la imagen final | `osv-scanner 2.7.1` → `No issues found` | Informativo aquí; criterio duro de Security |

Integraciones: el alcance no incluye base de datos, Redis ni servicios externos; la única integración
verificada localmente es la batería de aplicación (`@SpringBootTest`/MockMvc) y el `check` de JaCoCo.
Tiempo de referencia del build Maven: 01:32 min.

## Secretos

Búsquedas reales ejecutadas en la raíz (excluyendo `.git`, `target`, `node_modules`):

```bash
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9]{20,}' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (rc=1)
grep -InE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  backend/.dockerignore backend/Dockerfile docker-compose.yml .env.example docs/operations/despliegue.md \
  docs/design/DESIGN-005.md .gitattributes .gitignore
# -> sin coincidencias (rc=1)
git ls-files | grep -E '(^|/)\.env'
# -> .env.example (único fichero; no hay .env versionado)
ls -a backend | grep -E '^\.?.*\.env$'
# -> sin salida
```

`docs/evidence/E1-HIST-002.md` no contiene credenciales: `docker compose config` (`:136-180`) muestra
solo `JAVA_TOOL_OPTIONS: ""`, `SERVER_PORT: "8080"`, límites y red, y `docker history` no expone
variables sensibles. No hay secretos hardcodeados.

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos |
| Configuración | Sin hallazgos |

## Cumplimiento de estándares

| Estándar | Cumple | Observaciones |
|----------|--------|---------------|
| Spring | N/A | Sin cambios en `backend/src` ni `backend/pom.xml` (`git diff` vacío); la batería de 29 pruebas pasa como regresión. El cambio es documental/evidencia |
| Angular | N/A | `frontend/` solo contiene `.gitkeep`; Development Frontend omitido según DESIGN-005 |
| Git | Sí (con observación) | Rama `feature/*` conforme y publicada (`origin/feature/hist-005-e1-observability` = `d96d798`); PR #9 abierta contra `master`; sin commits en `master`; 2 commits en `master..HEAD` con formato `tipo: descripción` y cita `(HIST-005)`: `d2502de docs: add DESIGN-005 (HIST-005)` y `d96d798 docs: Evidencias E1-HIST-002 para HIST-005`. **Observación:** el segundo mensaje está en español y `AGENTS.md` («Idioma») pide mensajes de commit en inglés (VAL-005, Bajo) |

## Test de regresión (solo Bugfix)

N/A — Loop Feature.

## Integridad de pruebas existentes (solo Refactor)

N/A — Loop Feature. No se modifica ningún fichero de prueba
(`git diff --name-status master..HEAD -- backend/src` sin salida).

## Criterios de aceptación

| Criterio | Evidencia | Resultado |
|----------|-----------|-----------|
| CA1. El bloque E1 declara `docker version`, `docker compose version` y un único `git rev-parse HEAD` sin restos de ejecuciones anteriores | `docs/evidence/E1-HIST-002.md:3` un solo commit (`d2502de7…`, verificado con `git rev-parse d2502de`); `:6-32` `docker version` (cliente/servidor 29.8.1, Docker Desktop 4.93.0) y `:33` `docker compose version v5.5.1`; sin restos: `grep -nE '4de421c\|4e3dc96\|dca4bdd'` sin coincidencias y fichero sustituido por completo (372 → 219 líneas, `142 insertions, 294 deletions`). Cierra VAL-007 y VAL-009 de VALIDATION-002 | Cumple |
| CA2. Se registran `Id` y `RepoDigests` de la imagen final desplegada junto con su tamaño exacto en bytes | `:76` `sha256:96526e50ae4e0d26a5cd47705515378d6c9e1066064dce4fbad2846cd4b6b142`; `:77` `["app-house-backend@sha256:96526e50…b142"]` (JSON literal; coincide con el `manifest list` exportado en `:67` y con `docker history` `:182`); `:78` `358923914` B, coherente con `359MB` de `docker images` (`:79`). Cierra DEP-004 | Cumple |
| CA3. El volcado de `docker inspect --format "{{json .State.Health}}"` se captura inmediatamente tras el sondeo `healthy`, dentro de un bloque de código con encabezado, acreditando la transición de sondas | `:88` volcado con `"Status":"healthy"`, `"FailingStreak":0` y transición de sondas `ExitCode 1` (`Start` 12:53:03.005, `End` 12:53:03.075) → `ExitCode 0` (`Start` 12:53:08.077, `End` 12:53:08.301); `StartedAt` 12:52:57.760 (`:90`), por lo que la última sonda queda a **10,54 s** de `StartedAt`, dentro de la ventana de despliegue (`12,7169887 s`) y muy lejos de los 808,5 s que invalidaron VAL-011; el volcado está delimitado por el encabezado textual `=== [3.1] .State.Health inmediatamente tras healthy ===` y versionado en la rama. **Observación:** no está dentro de un bloque de código Markdown ni bajo un encabezado `### 3.1`, como exige DESIGN-005 §2 (VAL-002) | Cumple (contenido y contemporaneidad acreditados; formato de la evidencia no conforme, VAL-002) |
| CA4. Se registra `docker stats --no-stream` y `.State.OOMKilled` confirmando que `mem_limit: 512m` y `pids_limit: 256` son suficientes en arranque y bajo petición | Arranque: `:92-93` `docker stats --no-stream` (242,98 %, 139,6 MiB / 512 MiB, 18 PIDs) y `:97-99` `unless-stopped 0 false running healthy`, `536870912 256`, `false`; bajo petición: `:120-121` (161,87 %, 167,4 MiB / 512 MiB, 29 PIDs), `:122-125` `OK=1384/1485/1523/1560 ERR=0` y `:127-128` `false 0 running healthy` / `false`. Consumo ≤ 33 % de memoria y 29/256 PIDs, sin OOM ni reinicios: los límites son suficientes. Cierra DEP-003 | Cumple |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| VAL-001 | Media (proceso/trazabilidad) | **La PR #9 no está actualizada con este informe** y su descripción se limita a los dos commits de la rama: `GET /repos/LuisMiguel/app-house/pulls` → `#9 open docs: add DESIGN-005 and clean E1 evidence (HIST-005)`, `head.ref = feature/hist-005-e1-observability`. La rama sí está publicada (`origin/…` = `d96d798`), por lo que se cumple la parte de publicación del Git Standard; queda pendiente que la persona actualice la PR con `VALIDATION-005` (los agentes no hacen `git push`). No es defecto del cambio y no bloquea por sí solo | Abierto |
| VAL-002 | Media (calidad de evidencia) | **`docs/evidence/E1-HIST-002.md` no sigue la estructura obligatoria de DESIGN-005 §2**: 0 bloques de código (recuento de líneas que empiezan por tres acentos graves = 0), ningún encabezado Markdown por paso (solo la línea 1, con BOM UTF-8), título no canónico (`## E1-HIST-002 REpeticion para HIST-005 (2026-12-16)` frente a `# E1-HIST-002 — Ejecución limpia HIST-005 (aportada por la persona)`) y marcadores `=== [n] ===` en texto plano en lugar de secciones. El criterio de validez 4 de DESIGN-005 §2 pide el volcado `.State.Health` «bajo el encabezado 3.1 y dentro de un bloque de código». **No afecta a los datos**: la ejecución es única, los 8 pasos están presentes, el volcado es contemporáneo y todo es verificable, por lo que los CA se acreditan (CA3 «Cumple» con esta observación). Remedio mínimo: reencuadrar la misma salida cruda con encabezados y bloques, sin re-ejecutar el guion | Abierto |
| VAL-003 | Baja (calidad de evidencia) | El paso `[5]` registra la respuesta de `GET /actuator/health/readiness` como **códigos de byte** (`123 34 58 34 85 80 34 125` = `{"status":"UP"}`) en lugar de texto, efecto de `.Content` sobre un `byte[]` en PowerShell. La comprobación funcional es recuperable y `GET /api/v1/ping` sí muestra `{"status":"ok"}`, pero la verificación de readiness no es legible directamente en la evidencia | Abierto |
| VAL-004 | Baja (calidad de evidencia) | El árbol declarado en la captura no está completamente limpio: `git status --porcelain` registra `?? run-E1.ps1`. Es el guion auxiliar que el propio DESIGN-005 §1 marca como «local, no versionado», por lo que el elemento es esperado y no invalida la medición, pero el criterio «árbol limpio» del guion no queda acreditado literalmente | Abierto |
| VAL-005 | Baja (Git) | El commit de evidencia `d96d798 docs: Evidencias E1-HIST-002 para HIST-005` usa descripción en español, mientras `AGENTS.md` («Idioma») pide los mensajes de commit en inglés. Formato `tipo: descripción` y cita del elemento de origen correctos | Abierto |

No hay hallazgos Críticos ni Altos. Los hallazgos Medios y Bajos se registran y no bloquean el Quality
Gate de Validation por sí solos; la valoración global y la decisión final corresponden a Review.

### Hallazgos heredados que esta historia se propone cerrar (estado a efectos de Validation)

| Hallazgo heredado | Origen | Estado tras esta validación |
|---|---|---|
| VAL-007 (faltaban `docker version` y `docker compose version` en E1) | VALIDATION-002 | **Cerrado**: `docs/evidence/E1-HIST-002.md:6-33` registra ambas salidas (CA1) |
| VAL-009 (E1 agrupaba tres ejecuciones con commits distintos y restos) | VALIDATION-002 | **Cerrado**: una sola ejecución, un único `git rev-parse HEAD` y 0 restos de `4de421c`/`4e3dc96`/`dca4bdd` (CA1) |
| VAL-011 / DEP-008 (volcado `.State.Health` no contemporáneo, sin encabezado, sin versionar) | VALIDATION-002 / DEPLOYMENT-002 | **Cerrado en sustancia**: volcado versionado, con transición `ExitCode 1 → 0` y última sonda a 10,54 s de `StartedAt` (frente a 808,5 s). Persiste la forma (sin bloque de código), registrada como VAL-002 de este informe |
| DEP-001 (versiones del motor no medidas) | DEPLOYMENT-002 | **Cerrado**: `docker version` 29.8.1 (cliente y servidor) y `docker compose version v5.5.1` (CA1) |
| DEP-003 (consumo de recursos y `OOMKilled` no medidos) | DEPLOYMENT-002 | **Cerrado**: `docker stats --no-stream` y `.State.OOMKilled`/`RestartCount` en arranque y bajo petición (CA4) |
| DEP-004 (`RepoDigest`/`Id`/tamaño no registrados) | DEPLOYMENT-002 | **Cerrado**: `Id`, `RepoDigests` y `Size` en bytes (CA2) |
| DEP-007 (reproducibilidad «por digest registrado») | DEPLOYMENT-002 / ADR-004 | **Cubierto sin cambio de decisión**: la ejecución limpia aporta commit único + `Id` + tamaño + `RepoDigests`; no se altera la reproducibilidad aprobada en ADR-004 |
| VAL-003 de VALIDATION-002 (rama sin publicar y sin PR) | VALIDATION-002 | **Cerrado para esta rama**: `origin/feature/hist-005-e1-observability` = `d96d798` y PR #9 abierta; queda su actualización con este informe (VAL-001) |

Los hallazgos VAL-001 a VAL-003 de VALIDATION-004 pertenecen a HIST-004 (rama y evidencia E0 de aquel
Loop) y no aplican a este elemento de origen.

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen las condiciones del Quality Gate de `validation.md`: compilación correcta
(`BUILD SUCCESS`), 29/29 pruebas en verde, no hay código nuevo ni modificado de aplicación que medir
(cobertura global 94,81 % de línea, `check` de JaCoCo superado), duplicación 0,0 % (≤ 5 %), Quality Gate
de SonarQube `OK`, sin secretos, CA1–CA4 verificados con evidencia de herramienta y con la ejecución
aportada por la persona (commit declarado sin diferencias en los artefactos evaluados), y sin hallazgos
Críticos ni Altos abiertos. Los hallazgos VAL-001 a VAL-005 (un Medio de proceso/PR, un Medio de formato
de evidencia y tres Bajos) se registran y no bloquean por sí solos. Esta es la iteración 1 de 3.

## Recomendaciones

- **Persona (VAL-002):** reencuadrar `docs/evidence/E1-HIST-002.md` con la estructura de DESIGN-005 §2
  (título canónico, encabezados `0`–`7` y `3.1`, un bloque de código por paso) conservando la salida
  cruda ya capturada; no es necesario repetir la ejecución porque los datos y los timestamps son
  válidos. Si se opta por una ejecución nueva, sustituir el fichero completo y no mezclar salidas.
- **Persona (VAL-003, VAL-004):** al pegar la salida, usar `(Invoke-WebRequest …).Content | Out-String`
  o `[Text.Encoding]::UTF8.GetString(...)` para que readiness se lea como texto, y registrar el árbol
  limpio (o excluir explícitamente `run-E1.ps1` con `git status --porcelain -- . ':(exclude)run-E1.ps1'`).
- **Persona (VAL-001):** actualizar la PR #9 con este informe y con la trazabilidad HIST-005 →
  DESIGN-005 → VALIDATION-005; los agentes no hacen `git push`.
- **Security:** comprobar la integridad de la evidencia (una sola ejecución, un único commit), la
  ausencia de secretos, que no cambian imágenes, versiones ni límites, y los resultados OSV de la
  imagen final (`No issues found`); emitir `SECURITY-005`.
- **Documentation:** publicar en `docs/operations/despliegue.md` el guion de DESIGN-005 §1 y los
  resultados de E1 citando `docs/evidence/E1-HIST-002.md` como aportada por la persona, y añadir la
  adenda fechada en `docs/design/DESIGN-002.md` sin alterar decisiones de HIST-002.
- **DevOps:** verificar reproducibilidad (commit + `Id` + tamaño/`RepoDigests`), observabilidad (log de
  sondas contemporáneo) y suficiencia de `mem_limit`/`pids_limit` con la evidencia y emitir
  `DEPLOYMENT-005`.
- **Review:** valorar el formato de la evidencia (VAL-002) y la actualización de la PR (VAL-001); la
  decisión final es de la persona responsable.

## Anexo: evidencia de ejecución

| Comprobación | Comando | Resultado real |
|---|---|---|
| Rama y commit | `git branch --show-current`; `git rev-parse HEAD` | `feature/hist-005-e1-observability`; `d96d79868e98882905f7e24a95bc56867a3bd178` |
| Fecha | `date +%F` | `2026-12-16` |
| Estado del árbol | `git status --porcelain` | sin salida (limpio) |
| Ficheros del cambio | `git diff --name-status master..HEAD` | `A docs/design/DESIGN-005.md`, `M docs/evidence/E1-HIST-002.md` |
| Alcance excluido sin cambios | `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` | sin salida |
| Evidencia E1 vs HEAD | `git diff --stat d2502de..HEAD -- <artefactos evaluados>`; `git diff --name-only d2502de..HEAD` | vacío; `docs/evidence/E1-HIST-002.md` |
| Formato de la evidencia | recuento de líneas que empiezan por tres acentos graves = 0; `grep -n '^#'`; `od -c` de la primera línea | `0`; sin coincidencias; BOM UTF-8 + `## E1-HIST-002 REpeticion para HIST-005 (2026-12-16)` (VAL-002) |
| Restos de ejecuciones previas | `grep -nE '4de421c\|4e3dc96\|dca4bdd' docs/evidence/E1-HIST-002.md` | sin coincidencias |
| Build y pruebas | `mvn -B clean verify` (en `backend/`) | `BUILD SUCCESS`, 29/29, `All coverage checks have been met.`, 01:32 min |
| Cobertura | `awk -F,` sobre `backend/target/site/jacoco/jacoco.csv` | global 73/77 líneas (94,81 %), 318/332 instrucciones (95,78 %), 15/16 ramas (93,75 %); sin `Application` 72/74 (97,30 %) |
| Calidad | `mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend -Dsonar.login=$SONAR_TOKEN -Dsonar.scm.revision=$(git rev-parse HEAD)` | `ANALYSIS SUCCESSFUL`; CE `AaJ--rIX9t26ygShr6ZK` `SUCCESS` (5589 ms); revisión `d96d798…`; duplicación 0,0 %; complejidad 35; cognitiva 4; 0 issues; 1 hotspot `REVIEWED`/`SAFE`; QG `OK` |
| API de SonarQube | `/api/system/status`, `/api/ce/task`, `/api/qualitygates/project_status`, `/api/measures/component`, `/api/issues/search`, `/api/hotspots/search`, `/api/project_analyses/search` | `9.9.8.100196` `UP`; QG `OK` (`new_coverage 98.2`, `new_duplicated_lines_density 0.0`, `new_security_hotspots_reviewed 100.0`); hotspot `java:S3752` `REVIEWED`/`SAFE` en `ApiErrorController.java:38` |
| Secretos | `grep -rInE` de patrones de alta confianza y de asignaciones; `git ls-files`; `ls -a backend` | sin coincidencias (rc=1); solo `.env.example` versionado y sin secretos; sin `.env` físico |
| EOL y whitespace | `git diff --check master..HEAD` | sin salida (rc=0) |
| `@Disabled`/`@Ignore` | `grep -rn "@Disabled\|@Ignore" backend/src/test` | sin coincidencias |
| Formato de commits | `git log --format='%h %ad %s' --date=short master..HEAD` | `d2502de 2026-12-16 docs: add DESIGN-005 (HIST-005)`, `d96d798 2026-12-16 docs: Evidencias E1-HIST-002 para HIST-005` (VAL-005) |
| Publicación de rama y PR | `git branch -vv`; `git ls-remote --heads origin`; `GET /repos/LuisMiguel/app-house/pulls` | upstream `origin/feature/hist-005-e1-observability` = `d96d798`; PR #9 `open` contra `master` (VAL-001) |
| Entorno sin Docker/OSV | `command -v docker`; `command -v osv-scanner` | sin salida (`rc=1`): las métricas de operación solo se citan desde `docs/evidence/E1-HIST-002.md` |
| Evidencia E1 | lectura de `docs/evidence/E1-HIST-002.md` | commit `d2502de` = artefactos evaluados; build 115,52 s `ExitCode 0`; `Id` `96526e50…`; `358923914` B; sondas `1 → 0` con última `End` a 10,54 s de `StartedAt`; 512 MiB/256 PIDs sin OOM; OSV `No issues found` |
