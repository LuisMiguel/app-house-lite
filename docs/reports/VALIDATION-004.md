# VALIDATION-004

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | VALIDATION-004 |
| Loop | Feature |
| Elemento de origen | HIST-004 — Endurecimiento de contexto Docker y trazabilidad de evidencia E0-bis (`docs/backlog/HIST-004.md`) |
| DESIGN | DESIGN-004 (iteración 1, aprobada el 2026-12-15) + ADR-006 |
| Pull Request / rama | No existe PR (`DESIGN-004.md:11` y `ADR-006.md` la declaran «Pendiente»). Rama `feature/hist-004-dockerignore-e0-bis` sin upstream (`git branch -vv`; `git ls-remote --heads origin` no la incluye) |
| Commit validado | `f0d95952130ad218ed2ca27870496951260de69a` (`f0d9595 docs: Evidence E0-HIST-004 in DESIGN-004`) |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-15 |

Alcance validado: `backend/.dockerignore` (reglas `.env` y `*.env`), `docs/design/DESIGN-004.md`,
`docs/adr/ADR-006.md` y `docs/evidence/E0-HIST-004.md`. `git diff --name-status master..HEAD` →
`M backend/.dockerignore`, `A docs/adr/ADR-006.md`, `A docs/design/DESIGN-004.md`,
`A docs/evidence/E0-HIST-004.md`. No hay cambios en `backend/src/**`, `backend/pom.xml`,
`backend/Dockerfile`, `docker-compose.yml`, `.env.example`, `.gitattributes`, `.gitignore` ni
`frontend/**` (solo `.gitkeep`). El árbol de trabajo está limpio (`git status --porcelain` sin salida).
`docs/operations/despliegue.md` aún no se actualiza: corresponde a Documentation, posterior a
Validation según DESIGN-004/ADR-006.

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Validation |
|---|---|---|---|
| 1 | 2026-12-15 | Primera validación de HIST-004 (DESIGN-004/ADR-006 aprobados, DevOps Fase A versionó `.dockerignore` y la persona aportó `E0-HIST-004.md`) | **Aprobado**: 29/29 pruebas en verde, `BUILD SUCCESS`, cobertura global 94,81 % de línea (N/A en código modificado porque no hay código de aplicación), duplicación 0,0 %, Quality Gate de SonarQube `OK`, CA1-CA3 cumplidos. Hallazgos no bloqueantes VAL-001 (Medio) a VAL-003 (Bajo) |

### Comprobación de la evidencia aportada por la persona

`docs/evidence/E0-HIST-004.md` está versionado en la rama (`f0d9595`). Se cita como **aportado por la
persona** (regla 12 de `AGENTS.md`): este contenedor no tiene Docker ni `osv-scanner`
(`command -v docker` y `command -v osv-scanner` sin salida), por lo que sus valores no se reproducen,
no se completan y no se estiman aquí.

| Comprobación | Resultado |
|---|---|
| Commit declarado en E0 (`git rev-parse HEAD`) | `6f85ba7c262f9ad312d182a45877e443410ce22a` (`docs/evidence/E0-HIST-004.md:2-3`) |
| Commit validado (HEAD) | `f0d95952130ad218ed2ca27870496951260de69a` |
| `git diff --stat 6f85ba7c262f9ad312d182a45877e443410ce22a..HEAD -- backend/Dockerfile backend/.dockerignore` | **vacío** (la evidencia es válida para los artefactos evaluados) |
| `git diff --name-status 6f85ba7c262f9ad312d182a45877e443410ce22a..HEAD` | `A docs/evidence/E0-HIST-004.md` (solo el fichero de evidencia) |
| `git status --porcelain` registrado en la captura | `?? docs/evidence/E0-HIST-004.md` (el único elemento es el propio fichero de evidencia; ver VAL-003) |
| Advertencia `FromAsCasing` en la evidencia | 0 coincidencias (`grep -ic 'FromAsCasing'` = 0); `backend/Dockerfile` versionado usa `AS build` (línea 9) y `AS runtime` (línea 23) |
| Resultado del build en la evidencia | `#14 ... BUILD SUCCESS`; `#16 naming to docker.io/library/app-house-backend:runtime-hardened done` |
| Metadatos de imagen en la evidencia | `sha256:3faae24039069bb54b978d9a71aeed1891b10fb1e08c891c6cbb8fd2c56ab172 358923777` |
| `osv-scanner scan image app-house-backend:runtime-hardened` | `osv-scanner version: 2.7.1`; salida final `No issues found` (`docs/evidence/E0-HIST-004.md:6770-6787`) |

No existe `docs/evidence/E1-HIST-004.md`. No es necesario para este alcance: DESIGN-004 define
`docs/evidence/E0-HIST-004.md` como la única evidencia de HIST-004 y excluye nuevas mediciones E1; las
comprobaciones no ejecutables por el agente (build, `docker image inspect` y escaneo OSV de la imagen)
están todas en E0.

## Resumen

Validación de HIST-004 sobre `f0d9595`. El cambio no modifica código de aplicación: añade las reglas
`.env` y `*.env` a `backend/.dockerignore`, estandariza la evidencia E0-bis en DESIGN-004/ADR-006 y
versiona la salida cruda de la persona en `docs/evidence/E0-HIST-004.md`.

Resultado: **Aprobado**. `mvn -B clean verify` compila y pasa **29/29** pruebas con el `check` de
JaCoCo superado; la cobertura global es **94,81 % de línea** (73/77), no hay código nuevo/modificado
de aplicación que medir; la duplicación de SonarQube es **0,0 %** y el Quality Gate está **`OK`**; no
hay secretos ni hallazgos Críticos ni Altos; CA1-CA3 se cumplen con evidencia de herramienta y de la
evidencia aportada por la persona. Quedan tres hallazgos no bloqueantes (uno Medio de proceso/PR y dos
Bajos de calidad de evidencia). La valoración global y la decisión final corresponden a Review.

## Resultados de pruebas

Comando ejecutado en `backend/` sobre el commit validado (2026-12-15):

```bash
mvn -B clean verify
```

Salida real de esta iteración:

```text
[INFO] Tests run: 29, Failures: 0, Errors: 0, Skipped: 0
[INFO] All coverage checks have been met.
[INFO] BUILD SUCCESS
[INFO] Total time:  01:22 min
```

La traza de `GlobalExceptionHandler` que aparece en el log es la excepción esperada del caso de error
capturada en `GlobalExceptionHandlerTest`; no es un fallo (`failures="0"` y `errors="0"` en los 8 XML
de Surefire). Sin `@Disabled`/`@Ignore` en `src/test` (`grep -rn "@Disabled\|@Ignore" backend/src/test`
sin coincidencias).

| Tipo | Comando | Ejecutadas | Correctas | Fallidas |
|---------|---------|---------|---------|---------|
| Unit (JUnit 5 puro) | `mvn -B clean verify` | 4 | 4 | 0 |
| Web slice (`@WebMvcTest`) | `mvn -B clean verify` | 1 | 1 | 0 |
| Manejo de errores (MockMvc standalone) | `mvn -B clean verify` | 12 | 12 | 0 |
| Integration (`@SpringBootTest` + MockMvc) | `mvn -B clean verify` | 7 | 7 | 0 |
| Arquitectura (ArchUnit) | `mvn -B clean verify` | 5 | 5 | 0 |
| Frontend (componentes) | N/A — `frontend/` solo contiene `.gitkeep` | — | — | — |
| E2E | N/A — sin suite E2E en el alcance | — | — | — |
| **Total** | `mvn -B clean verify` | **29** | **29** | **0** |

Desglose por clase (Surefire XML): `HexagonalArchitectureTest` 5, `ApiDocsDisabledByDefaultTest` 1,
`PingApiIntegrationTest` 6, `PingControllerTest` 1, `PingResponseMapperTest` 2, `PingServiceTest` 2,
`ApiErrorControllerTest` 5, `GlobalExceptionHandlerTest` 7. Todas con `failures="0"` y `errors="0"`.

## Cobertura

Fuente: `backend/target/site/jacoco/jacoco.csv` generado por `jacoco-maven-plugin 0.8.16` en la
ejecución de `mvn -B clean verify` de esta iteración (suma de `LINE_COVERED`/`LINE_MISSED`). Contraste
con SonarQube 9.9.8 (`/api/measures/component?component=app-house-backend`): `line_coverage = 94.8`,
`coverage = 94.6`, `branch_coverage = 93.8`, `uncovered_lines = 4`, `lines_to_cover = 77`.
`git diff --stat master..HEAD -- backend/src backend/pom.xml frontend` vacío: no hay código de
aplicación nuevo ni modificado.

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Código nuevo/modificado | **N/A**: no se modifica código de aplicación (solo `backend/.dockerignore` y documentación/evidencia) | 80% | N/A (no hay código que medir; no puede quedar por debajo) |
| Conjunto del backend, sin `com.apphouse.Application` | 97,30 % de línea (72/74) | 80% | Sí |
| Global (informativa) | 94,81 % de línea (73/77); ramas 15/16 (93,75 %); instrucción 318/332 (95,78 %) | n/a | n/a |

Las 4 líneas no cubiertas son 2 de `Application` y 2 preexistentes de `GlobalExceptionHandler`; ninguna
pertenece a este cambio. El `check` de JaCoCo (`BUNDLE`, `LINE ≥ 0.80`) informa `All coverage checks
have been met.`

## Calidad

Herramienta: SonarQube `9.9.8.100196` (servicio `sonarqube:9000`, `GET /api/system/status` → `200`,
`status: UP`). Análisis ejecutado en esta iteración con `sonar-maven-plugin 4.0.0.4121` y `SONAR_TOKEN`
del entorno: `ANALYSIS SUCCESSFUL`; revisión del proyecto
`f0d95952130ad218ed2ca27870496951260de69a`; tarea de procesamiento `AaJ8Ap6O9t26ygShr6ZJ` en estado
`SUCCESS` (`executionTimeMs: 6442`, `warningCount: 0`).

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Complejidad | Ciclomática 35; cognitiva 4 | informativa | n/a |
| Duplicación | 0,0 % (`duplicated_lines_density = 0.0`, `duplicated_lines = 0`, `duplicated_blocks = 0`) | 5% | Sí |
| Warnings | 0 issues, 0 bugs, 0 code smells, 0 vulnerabilidades (`ncloc = 279` en el análisis de `src/main/java`) | informativa | n/a |

**Quality Gate de SonarQube: `OK`.** Condiciones: `new_reliability_rating = 1`,
`new_security_rating = 1`, `new_maintainability_rating = 1`, `new_coverage = 98.2` (≥ 80),
`new_duplicated_lines_density = 0.0` (≤ 3) y `new_security_hotspots_reviewed = 100.0`. El único
hotspot es `java:S3752` en `ApiErrorController.java:38`, estado `REVIEWED`/`SAFE` con justificación de
HIST-003; no pertenece a este cambio y no hay hotspots pendientes.

## Rendimiento e integraciones

Sin umbral definido en Governance: valores informativos. Este contenedor no puede ejecutar Docker
(`command -v docker` sin salida), por lo que los valores de operación proceden únicamente de
`docs/evidence/E0-HIST-004.md`, aportada por la persona, y se citan sin estimar:

| Medición (E0, persona) | Valor registrado | Observación de Validation |
|---|---|---|
| Commit de la ejecución | `6f85ba7c262f9ad312d182a45877e443410ce22a` | Diferencia con HEAD solo en `docs/evidence/E0-HIST-004.md`; `backend/Dockerfile` y `backend/.dockerignore` idénticos |
| Build runtime endurecida | `docker build --no-cache --target runtime` desde `./backend`; `BUILD SUCCESS` de Maven; imagen exportada como `app-house-backend:runtime-hardened` | Usa el `Dockerfile` versionado con `AS build`/`AS runtime`; sin `FromAsCasing` |
| Imagen runtime endurecida | `sha256:3faae24039069bb54b978d9a71aeed1891b10fb1e08c891c6cbb8fd2c56ab172`, tamaño `358923777` B | Informativo |
| OSV de la imagen runtime | `osv-scanner 2.7.1` → `No issues found`; 259 dirs / 2301 inodes en el recorrido principal | Criterio duro de ADR-004 (0 críticas y 0 altas) para CA3; lo valora Security |
| Regresión sin Docker | `mvn -B clean verify` → 29/29 pruebas | Sin cambios en `backend/src` ni `pom.xml` |

Integraciones: el alcance no incluye base de datos, Redis ni servicios externos; la única integración
verificada localmente es la batería de aplicación (`@SpringBootTest`/MockMvc) y el `check` de JaCoCo.
Tiempo de referencia del build Maven: 01:22 min.

## Secretos

Búsquedas reales ejecutadas en la raíz (excluyendo `.git`, `target`, `node_modules`):

```bash
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9]{20,}' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (exit 1)
grep -InE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  backend/.dockerignore backend/Dockerfile docker-compose.yml .env.example docs/operations/despliegue.md \
  docs/design/DESIGN-004.md docs/adr/ADR-006.md
# -> sin coincidencias (exit 1)
git ls-files | grep -E '(^|/)\.env'
# -> .env.example (único fichero; no hay .env versionado)
find backend -maxdepth 2 \( -name '.env' -o -name '*.env' \) -print
# -> sin salida
```

`backend/.dockerignore` solo añade dos patrones de exclusión y un comentario; `.env.example` contiene
variables no sensibles (`APP_BIND_ADDR`, `APP_HOST_PORT`, `APP_IMAGE_TAG`, `JAVA_TOOL_OPTIONS`). No hay
secretos hardcodeados. E0 aportada por la persona no muestra datos sensibles.

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos |
| Configuración | Sin hallazgos |

## Cumplimiento de estándares

| Estándar | Cumple | Observaciones |
|----------|--------|---------------|
| Spring | N/A | Sin cambios en `backend/src` ni `backend/pom.xml`; Java 21 / Spring Boot 4.2.0 sin cambios y la batería de 29 pruebas pasa. `backend/.dockerignore` no es código Spring |
| Angular | N/A | `frontend/` solo contiene `.gitkeep`; Development Frontend omitido según DESIGN-004 |
| Git | No (parcial) | Rama `feature/*` conforme, sin commits en `master`; 3 commits en `master..HEAD` con formato `tipo: descripción` y cita `(HIST-004)`: `09e8aa2 docs: add DESIGN-004 (HIST-004)`, `6f85ba7 feat: add deployment artifacts (HIST-004)`, `f0d9595 docs: Evidence E0-HIST-004 in DESIGN-004`. El diff se limita a los 4 ficheros del alcance; `backend/.dockerignore` es LF (`0` CRLF, `text eol=lf`). **Incumple parcialmente:** la rama no está publicada y no existe PR (VAL-001, Medio, no bloqueante por sí solo) |

## Test de regresión (solo Bugfix)

N/A — Loop Feature.

## Integridad de pruebas existentes (solo Refactor)

N/A — Loop Feature. No se modifica ningún fichero de prueba.

## Criterios de aceptación

| Criterio | Evidencia | Resultado |
|----------|-----------|-----------|
| CA1. `backend/.dockerignore` incluye reglas explícitas para excluir `.env` y `*.env` | `backend/.dockerignore:12-14` contiene `# Entorno local: nunca en el contexto de build (SEC-003 / DEP-005; HIST-004).`, `.env` y `*.env`; conserva las 10 reglas previas (líneas 1-10) y LF (0 líneas CRLF; `git check-attr -a` → `text: set`, `eol: lf`); en `backend/` no existe hoy ningún fichero `.env`/`*.env` (`find` sin salida) | Cumple |
| CA2. La evidencia E0-bis declara `git rev-parse HEAD` coincidente con el commit revisado y se ejecuta sin advertencias de sintaxis (`FromAsCasing`) | `docs/evidence/E0-HIST-004.md:2-3` declara `6f85ba7c262f9ad312d182a45877e443410ce22a`; `git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore` vacío (solo difiere `docs/evidence/E0-HIST-004.md`); `grep -ic 'FromAsCasing'` = 0; el `backend/Dockerfile` versionado usa `AS build` (línea 9) y `AS runtime` (línea 23); build completado y imagen exportada | Cumple |
| CA3. El escaneo `osv-scanner scan image` sobre la imagen runtime endurecida mantiene 0 vulnerabilidades críticas y 0 altas (`No issues found`) | `docs/evidence/E0-HIST-004.md:6770-6787`: `osv-scanner 2.7.1`, `osv-scanner scan image app-house-backend:runtime-hardened` → `No issues found`; imagen inspeccionada `sha256:3faae240…` (`358923777` B) coherente con la exportada en el build. Aportado por la persona; el agente no puede ejecutar Docker/OSV | Cumple |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| VAL-001 | Media (proceso/trazabilidad) | **No existe Pull Request y la rama no está publicada** para HIST-004: DESIGN-004 (`:11`) y ADR-006 la declaran «Pendiente»; `git branch -vv` no muestra upstream y `git ls-remote --heads origin` no incluye `feature/hist-004-dockerignore-e0-bis`. Git Standard exige PR (ADR-006 la sitúa al cerrar DevOps Fase A). No es defecto de código y no bloquea el Quality Gate de Validation por sí solo | Abierto |
| VAL-002 | Baja (calidad de evidencia) | `docs/evidence/E0-HIST-004.md` no incluye un **encabezado de fecha** explícito, que DESIGN-004 §2 (criterio de validez 4) pide junto al encabezado de comando. La fecha es inferible de la salida cruda del build (`Finished at: 2026-12-15T23:13:28Z` y `2026-12-15T23:13:34Z`), y el resto de la evidencia está íntegro y versionado; no afecta a CA2/CA3 | Abierto |
| VAL-003 | Baja (calidad de evidencia) | La evidencia cruda arrastra ruido de formato: la cabecera del build muestra el registro de PowerShell `NativeCommandError` (Docker escribe progreso por stderr; el build sí termina en `BUILD SUCCESS` y exporta la imagen), `git status --porcelain` registra el propio fichero como `?? docs/evidence/E0-HIST-004.md` y el fichero tiene CRLF en sus 6787 líneas y espacios finales, por lo que `git diff --check master..HEAD` reporta `trailing whitespace` solo en `docs/evidence/E0-HIST-004.md` (el resto del diff está limpio). No altera ningún resultado ni CA | Abierto |

No hay hallazgos Críticos ni Altos. Los hallazgos Medios y Bajos se registran y no bloquean el Quality
Gate de Validation por sí solos; la valoración global y la decisión final corresponden a Review.

### Hallazgos heredados que esta historia se propone cerrar (estado a efectos de Validation)

| Hallazgo heredado | Origen | Estado tras esta validación |
|---|---|---|
| SEC-003 / DEP-005 (`.dockerignore` sin `.env`/`*.env`) | SECURITY-002 / DEPLOYMENT-002 | **Resuelto a efectos de Validation**: `backend/.dockerignore` incluye `.env` y `*.env` (CA1). Security y DevOps Fase B deben confirmarlo en sus Harness |
| VAL-006 / SEC-002 / DEP-006 (E0-bis sin commit del repositorio y con `FromAsCasing` sobre revisión intermedia) | VALIDATION-002 / SECURITY-002 / DEPLOYMENT-002 | **Resuelto a efectos de Validation**: E0-HIST-004 declara `git rev-parse HEAD` (`6f85ba7…`), los artefactos evaluados no difieren de HEAD y no aparece `FromAsCasing` (CA2). Security y DevOps Fase B deben confirmarlo |
| VAL-003 de VALIDATION-002 (rama sin publicar y sin PR) | VALIDATION-002 | **Sigue abierto** para la rama actual, registrado como VAL-001 de este informe |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen todas las condiciones del Quality Gate de `validation.md`: compilación
correcta (`BUILD SUCCESS`), 29/29 pruebas en verde, no hay código nuevo/modificado de aplicación que
medir (cobertura global 94,81 % de línea, `check` de JaCoCo superado), duplicación 0,0 % (≤ 5 %),
Quality Gate de SonarQube `OK`, sin secretos, CA1-CA3 verificados con evidencia de herramienta y
evidencia aportada por la persona, y sin hallazgos Críticos ni Altos abiertos. Los hallazgos VAL-001 a
VAL-003 (un Medio de proceso/trazabilidad y dos Bajos de calidad de evidencia) se registran y no
bloquean por sí solos. Esta es la iteración 1 de 3.

## Recomendaciones

- **DevOps Fase A / persona:** publicar la rama `feature/hist-004-dockerignore-e0-bis` y abrir la Pull
  Request vinculada a HIST-004 con DESIGN-004, ADR-006 y este informe (VAL-001), sin reescribir
  historial sin confirmación humana.
- **Persona que aporte o repita evidencia (VAL-002, VAL-003):** añadir un encabezado con la fecha de
  ejecución junto a los encabezados de comando; si se vuelve a pegar salida cruda, conservar el texto
  literal pero evitar arrastrar espacios finales/CRLF si el repositorio lo requiere (o declarar la
  conservación de la salida cruda). No es bloqueante.
- **Security y DevOps Fase B:** verificar en sus Harness el cierre de SEC-003/DEP-005 y de
  VAL-006/SEC-002/DEP-006 sobre `backend/.dockerignore` y la evidencia E0-HIST-004.
- **Documentation:** actualizar `docs/operations/despliegue.md` con el guion E0-bis estandarizado y la
  trazabilidad de HIST-004, según DESIGN-004 §3 y el orden de ADR-006.
- **Review:** valorar la publicación de la rama/PR y la forma de la evidencia; la decisión final es de
  la persona responsable.

## Anexo: evidencia de ejecución

| Comprobación | Comando | Resultado real |
|---|---|---|
| Rama y commit | `git branch --show-current`; `git rev-parse HEAD` | `feature/hist-004-dockerignore-e0-bis`; `f0d95952130ad218ed2ca27870496951260de69a` |
| Fecha | `date +%F` | `2026-12-15` |
| Estado del árbol | `git status --porcelain` | sin salida (limpio) |
| Ficheros del cambio | `git diff --name-status master..HEAD` | `M backend/.dockerignore`, `A docs/adr/ADR-006.md`, `A docs/design/DESIGN-004.md`, `A docs/evidence/E0-HIST-004.md` |
| Alcance excluido sin cambios | `git diff --name-status master..HEAD -- backend/src backend/pom.xml frontend backend/Dockerfile docker-compose.yml .env.example .gitattributes .gitignore` | sin salida |
| Evidencia E0 vs HEAD | `git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore`; `git diff --name-status 6f85ba7..HEAD` | vacío; `A docs/evidence/E0-HIST-004.md` |
| Build y pruebas | `mvn -B clean verify` (en `backend/`) | `BUILD SUCCESS`, 29/29, `All coverage checks have been met.`, 01:22 min |
| Cobertura | `awk` sobre `backend/target/site/jacoco/jacoco.csv` | global 73/77 líneas (94,81 %), 318/332 instrucciones (95,78 %), 15/16 ramas (93,75 %); sin `Application` 72/74 líneas (97,30 %) |
| Calidad | `mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend -Dsonar.login=$SONAR_TOKEN ...` | `ANALYSIS SUCCESSFUL`; CE `AaJ8Ap6O9t26ygShr6ZJ` `SUCCESS` (6442 ms); revisión `f0d9595…`; duplicación 0,0 %; complejidad 35; cognitiva 4; 0 issues; 1 hotspot `REVIEWED`/`SAFE`; QG `OK` |
| API de SonarQube | `/api/system/status`, `/api/ce/task`, `/api/qualitygates/project_status`, `/api/measures/component`, `/api/issues/search`, `/api/hotspots/search` | `9.9.8.100196` `UP`; QG `OK` (`new_coverage 98.2`, `new_duplicated_lines_density 0.0`, `new_security_hotspots_reviewed 100.0`); hotspot `java:S3752` `REVIEWED`/`SAFE` en `ApiErrorController.java:38` |
| Secretos | `grep` de patrones genéricos y de alta confianza; `git ls-files`; `find` de `.env`/`*.env` | sin coincidencias; solo `.env.example` versionado y sin secretos |
| EOL y whitespace | `git check-attr -a backend/.dockerignore`; `grep -c $'\r'`; `git diff --check master..HEAD -- . ':(exclude)docs/evidence/E0-HIST-004.md'` | `text: set`, `eol: lf`; 0 CRLF en `backend/.dockerignore`; diff sin evidencia exit 0; la evidencia tiene CRLF/espacios finales (VAL-003) |
| `@Disabled`/`@Ignore` | `grep -rn "@Disabled\|@Ignore" backend/src/test` | sin coincidencias |
| Formato de commits | `git log --format='%h %s' master..HEAD` | `09e8aa2 docs: add DESIGN-004 (HIST-004)`, `6f85ba7 feat: add deployment artifacts (HIST-004)`, `f0d9595 docs: Evidence E0-HIST-004 in DESIGN-004` |
| Publicación de rama | `git branch -vv`; `git ls-remote --heads origin` | sin upstream; `origin` no incluye la rama (VAL-001) |
| Entorno sin Docker/OSV | `command -v docker`; `command -v osv-scanner` | sin salida: las métricas de operación solo se citan desde E0-HIST-004 |
| Evidencia E0 | lectura de `docs/evidence/E0-HIST-004.md` | commit `6f85ba7` = artefactos evaluados; build OK sin `FromAsCasing`; imagen `358923777` B; `No issues found`; sin encabezado de fecha y con ruido de formato (VAL-002, VAL-003) |
