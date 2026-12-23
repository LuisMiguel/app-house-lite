# VALIDATION-007

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | VALIDATION-007 |
| Loop | Feature |
| Elemento de origen | HIST-007 — Reproducibilidad del build (Maven Wrapper) (`docs/backlog/HIST-007.md`) |
| DESIGN | DESIGN-007 |
| Pull Request / rama | PR #11 — rama `feature/hist-007-maven-wrapper` |
| Commit validado | `183d92fbbba5364544e9083282008241e93b76f4` |
| Iteración | 1 |
| Fecha | 2026-12-17 |

## Resumen

Validación de HIST-007 sobre el commit `183d92f` (rama `feature/hist-007-maven-wrapper`, base `master`
`1a45541`, PR #11 abierta). La implementación versiona `backend/mvnw`, `backend/mvnw.cmd` y
`backend/.mvn/wrapper/maven-wrapper.properties` (Maven Wrapper 3.3.2 `only-script`, Maven 3.9.16),
ajusta `backend/.gitignore` y `.gitattributes`, y actualiza `backend/README.md`. No se modifican
`backend/pom.xml`, `Dockerfile`, `docker-compose.yml`, código de aplicación, pruebas ni API
(`git diff --stat master..HEAD -- backend/src backend/pom.xml frontend docs/api` vacío).

Resultado: **Aprobado**. `./mvnw -v` reporta Apache Maven 3.9.16; `./mvnw -B clean verify` finaliza con
`BUILD SUCCESS`, 29/29 pruebas en verde y `All coverage checks have been met.` (cobertura de código
nuevo/modificado N/A; cobertura global 94,81 % de línea); SonarQube 9.9.8 reporta duplicación 0,0 % y
Quality Gate `OK`; CA1–CA3 cumplidos; sin secretos; sin hallazgos Críticos ni Altos. Se registran tres
hallazgos no bloqueantes de severidad Baja (VAL-001, VAL-002, VAL-003). No existe evidencia
`E0-HIST-007`/`E1-HIST-007` en `docs/evidence/` (los pasos del Loop no requieren Docker según
DESIGN-007); no hay evidencia que verificar contra el commit actual.

## Resultados de pruebas

Comando ejecutado desde `backend/`: `./mvnw -B clean verify`
(salida `BUILD SUCCESS`, tiempo total `01:13 min`; `Tests run: 29, Failures: 0, Errors: 0, Skipped: 0`).

| Tipo | Comando | Ejecutadas | Correctas | Fallidas |
|---------|---------|---------|---------|---------|
| Unit (JUnit 5 puro) | `./mvnw -B clean verify` | 4 | 4 | 0 |
| Web slice (`@WebMvcTest`) | `./mvnw -B clean verify` | 1 | 1 | 0 |
| Manejo de errores (MockMvc standalone) | `./mvnw -B clean verify` | 12 | 12 | 0 |
| Integration (`@SpringBootTest` + MockMvc) | `./mvnw -B clean verify` | 7 | 7 | 0 |
| Arquitectura (ArchUnit) | `./mvnw -B clean verify` | 5 | 5 | 0 |
| Frontend (componentes) | N/A — `frontend/` sin cambios | — | — | — |
| E2E | N/A — sin suite E2E en el alcance | — | — | — |
| **Total** | `./mvnw -B clean verify` | **29** | **29** | **0** |

Desglose por clase (Surefire XML de esta ejecución, `tests/failures/errors/skipped`):
`HexagonalArchitectureTest` 5/0/0/0, `ApiDocsDisabledByDefaultTest` 1/0/0/0,
`PingApiIntegrationTest` 6/0/0/0, `PingControllerTest` 1/0/0/0, `PingResponseMapperTest` 2/0/0/0,
`PingServiceTest` 2/0/0/0, `ApiErrorControllerTest` 5/0/0/0, `GlobalExceptionHandlerTest` 7/0/0/0.
Total 29/29, 0 fallidas, 0 errores, 0 omitidas.

## Cobertura

Fuente: `backend/target/site/jacoco/jacoco.csv` generado por `jacoco-maven-plugin 0.8.16` en la
ejecución de `./mvnw -B clean verify` de esta iteración (suma de `LINE_COVERED`/`LINE_MISSED`), y
SonarQube 9.9.8 (`/api/measures/component?component=app-house-backend`): `line_coverage = 94.8`,
`coverage = 94.6`, `branch_coverage = 93.8`, `uncovered_lines = 4`, `uncovered_conditions = 1`,
`ncloc = 397`. `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend docs/api` vacío:
no hay código de aplicación nuevo ni modificado.

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Código nuevo/modificado | **N/A**: no se modifica código de aplicación (solo wrapper, build y documentación) | 80% | N/A (no hay código que medir; no puede quedar por debajo) |
| Global (informativa) | 94,81 % de línea (73/77); ramas 15/16 (93,75 %); instrucciones 318/332 (95,78 %) | n/a | n/a |

El `check` de JaCoCo (`BUNDLE`, `LINE ≥ 0.80`) informa `All coverage checks have been met.` Las 4
líneas no cubiertas son 2 de `Application` y 2 preexistentes de `GlobalExceptionHandler`; ninguna
pertenece a este cambio.

## Calidad

Herramienta de métricas: SonarQube `9.9.8.100196` (`GET http://sonarqube:9000/api/system/status` →
`{"status":"UP"}`). Análisis ejecutado en esta iteración con `sonar-maven-plugin 4.0.0.4121`:

```bash
cd backend
./mvnw -B org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar \
  -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend \
  -Dsonar.login="$SONAR_TOKEN" -Dsonar.scm.revision=$(git rev-parse HEAD)
```

Salida: `ANALYSIS SUCCESSFUL` y `BUILD SUCCESS` (total 39.803 s). Revisión analizada
`183d92fbbba5364544e9083282008241e93b76f4` (análisis `AaKGGl5jnsZ_u5pO2m39`, 2026-12-17T22:22:47Z);
tarea de procesamiento `AaKGGleb9t26ygShr6ZO` en estado `SUCCESS` (`warningCount: 0`).

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Complejidad | Ciclomática 35; cognitiva 4 (`complexity = 35`, `cognitive_complexity = 4`) | informativa | n/a |
| Duplicación | 0,0 % (`duplicated_lines_density = 0.0`, `duplicated_lines = 0`, `duplicated_blocks = 0`; `new_duplicated_lines_density = 0.0`) | 5% | Sí |
| Warnings | 0 issues, 0 bugs, 0 code smells, 0 vulnerabilidades (`violations = 0`, `bugs = 0`, `code_smells = 0`, `vulnerabilities = 0`; `/api/issues/search?resolved=false` → `total: 0`) | informativa | n/a |

**Quality Gate de SonarQube: `OK`.** Condiciones: `new_reliability_rating = 1`,
`new_security_rating = 1`, `new_maintainability_rating = 1`, `new_coverage = 98.2` (≥ 80),
`new_duplicated_lines_density = 0.0` (≤ 3) y `new_security_hotspots_reviewed = 100.0`. El único
hotspot es `java:S3752` en `ApiErrorController.java:38`, estado `REVIEWED` (preexistente de HIST-003);
no pertenece a este cambio y no hay hotspots pendientes (`/api/hotspots/search` → `total: 1`).

## Rendimiento e integraciones

Sin umbral definido en Governance: valores informativos. El cambio no modifica código, API, modelo de
datos ni integraciones de aplicación; `git diff --stat master..HEAD -- backend/src backend/pom.xml
frontend docs/api` vacío. La verificación ejecutable es `./mvnw -B clean verify` desde `backend/`, que
finaliza en `BUILD SUCCESS` (01:13 min, 29/29 pruebas, incluidas 7 de integración/contexto Spring). La
primera ejecución de `./mvnw` descargó Maven 3.9.16 desde la URL HTTPS fijada y `./mvnw -v` reporta
`Apache Maven 3.9.16` sobre Java 21. No se ejecuta Docker (excluido por DESIGN-007) y no existe
evidencia `E0-HIST-007`/`E1-HIST-007`.

## Secretos

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos — no hay cambios en `backend/src` ni `frontend`; `backend/mvnw` y `backend/mvnw.cmd` son scripts oficiales del wrapper (sin credenciales) |
| Configuración | Sin hallazgos — `backend/.mvn/wrapper/maven-wrapper.properties` solo fija `wrapperVersion=3.3.2`, `distributionType=only-script` y la URL HTTPS pública `repo.maven.apache.org/.../apache-maven-3.9.16-bin.zip`; sin usuario, contraseña ni token |

Búsqueda ejecutada sobre los ficheros tocados y nuevos (excluido el propio informe):

```bash
grep -rniE "(password|passwd|secret|api[_-]?key|token|private[_-]?key|bearer|credential)\s*[:=]\s*['\"]?[A-Za-z0-9_./+=-]{8,}" \
  .gitattributes backend/.gitignore backend/.mvn/wrapper/maven-wrapper.properties \
  backend/README.md backend/mvnw backend/mvnw.cmd docs/design/DESIGN-007.md docs/adr/ADR-008.md
```

Única coincidencia: `backend/mvnw:186: case "${MVNW_PASSWORD:+has-password}" in`, referencia a
variable de entorno en la lógica de autenticación opcional del script oficial de Apache Maven Wrapper;
no es un secreto ni un valor hardcodeado.

## Cumplimiento de estándares

| Estándar | Cumple | Observaciones |
|----------|--------|---------------|
| Spring | N/A | Sin cambios en `backend/src` ni `backend/pom.xml` (`git diff --stat master..HEAD` vacío en esas rutas); `./mvnw -B clean verify` en verde (29/29). |
| Angular | N/A | Sin cambios en `frontend/` (solo `.gitkeep`). |
| Git | Sí | Rama `feature/hist-007-maven-wrapper` conforme, sin commits en `master`; base `master` = `1a45541`; commits `50ca62e docs: add DESIGN-007 and ADR-008 (HIST-007)` y `183d92f chore: pin backend build with Maven Wrapper 3.9.16 (HIST-007)` cumplen `tipo: descripción` y citan HIST-007. `HEAD` publicado (`origin/feature/hist-007-maven-wrapper` = `183d92f`). PR #11 `OPEN`, `MERGEABLE`/`CLEAN`, base `master` (`1a45541`), cuerpo con HIST-007. Diff de la rama: 6 ficheros de implementación (`backend/.mvn/wrapper/maven-wrapper.properties`, `backend/.gitignore`, `backend/README.md`, `backend/mvnw`, `backend/mvnw.cmd`, `.gitattributes`) y 2 de diseño (`DESIGN-007`, `ADR-008`); sin `pom.xml`, Docker, Compose, código, pruebas ni API. Observación no bloqueante: `docs/backlog/HIST-008.md` aparece sin versionar en el árbol de trabajo, ajeno a esta rama (VAL-003). |

## Test de regresión (solo Bugfix)

N/A — Loop Feature (`DESIGN-007.md:8`).

## Integridad de pruebas existentes (solo Refactor)

N/A — Loop Feature (`DESIGN-007.md:8`).

## Criterios de aceptación

| Criterio | Evidencia | Resultado |
|----------|-----------|----------|
| CA1 — `backend/mvnw` y `backend/mvnw.cmd` versionados y `./mvnw -v` reporta la versión fijada en `maven-wrapper.properties` | `git ls-files backend/mvnw backend/mvnw.cmd backend/.mvn/wrapper/maven-wrapper.properties` lista los tres ficheros; `git ls-files -s` → `100755` para `backend/mvnw` y `100644` para `backend/mvnw.cmd`; `git check-ignore -v` sobre el properties termina con código 1 (no ignorado); `git check-attr` → `eol=lf` para `mvnw` y `eol=crlf` para `mvnw.cmd` (contenido verificado: `mvnw` 259 LF/0 CRLF, `mvnw.cmd` 149 CRLF); `./mvnw -v` desde `backend/` → `Apache Maven 3.9.16 (2bdd9fddda4b155ebf8000e807eb73fd829a51d5)` y Java `21.0.13.1`; `maven-wrapper.properties` → `wrapperVersion=3.3.2`, `distributionType=only-script`, `distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.16/apache-maven-3.9.16-bin.zip` | Cumple |
| CA2 — `./mvnw verify` en `backend/` produce el mismo resultado que `mvn verify` antes del cambio (27 pruebas en verde y JaCoCo ≥ 80 %) | `./mvnw -B clean verify` → `BUILD SUCCESS`, `Tests run: 29, Failures: 0, Errors: 0, Skipped: 0`, `All coverage checks have been met.` y cobertura global 94,81 % de línea (73/77). El árbol actual tiene 29 pruebas (≥ 27 exigidas; discrepancia de CA2 documentada en RSK-073 de DESIGN-007) y `git diff --stat master..HEAD -- backend/src/test` está vacío: no se elimina ni modifica ninguna prueba | Cumple |
| CA3 — `backend/README.md` documenta `./mvnw` como comando de build y ya no depende de la versión de Maven instalada | Diff de `backend/README.md` (`git diff master..HEAD`): requisitos con JDK 21 y Maven 3.9.16 vía wrapper (`./mvnw` / `.\mvnw.cmd`), sin la frase «No se usa Maven Wrapper», y los comandos de arranque, ejecución, testing y generación de OpenAPI cambiados a `./mvnw` (más indicación de `.\mvnw.cmd` en Windows). `grep` de comando `mvn` desnudo en `backend/README.md` sin coincidencias; la única aparición de `mvn` aislado es la ruta `.mvn/wrapper` en el historial | Cumple |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| VAL-001 | Baja | **Referencias de PR pendientes en artefactos de diseño.** La PR #11 está abierta (`gh pr view 11` → `OPEN`, `MERGEABLE`/`CLEAN`, rama `feature/hist-007-maven-wrapper`), pero `DESIGN-007.md:11`, `DESIGN-007.md:394` y `ADR-008.md:13` siguen indicando «Pendiente». No altera el contenido ni los criterios; es trazabilidad de proceso a actualizar | Abierto |
| VAL-002 | Baja | **Referencia obsoleta en guía de operación.** `docs/operations/despliegue.md` mantiene las dos menciones «No se usa Maven Wrapper» / «Maven Wrapper fuera de alcance (DEP-004)» (líneas 57-59 y 660); su sincronización está planificada para Documentation en DESIGN-007 y no forma parte de la implementación de Development Backend ni de los CA1–CA3 | Abierto |
| VAL-003 | Baja | **Fichero sin versionar ajeno al alcance en el árbol de trabajo.** `docs/backlog/HIST-008.md` aparece como untracked en `git status`; no pertenece a la rama `feature/hist-007-maven-wrapper` ni a la PR #11 y no está incluido en el commit validado | Abierto |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: los Quality Gates de Validation se cumplen en el commit `183d92f`: compilación y 29/29
pruebas en verde (`BUILD SUCCESS`), cobertura del código nuevo/modificado N/A y `check` de JaCoCo
superado (`All coverage checks have been met.`), duplicación 0,0 % (≤ 5 %), Quality Gate de SonarQube
`OK`, CA1–CA3 cumplidos, sin secretos y sin hallazgos Críticos ni Altos. Los tres hallazgos abiertos
son de severidad Baja y no bloquean por sí solos; la valoración global y la decisión final
corresponden a Review.

## Recomendaciones

- **Documentation/Persona (VAL-001):** actualizar `DESIGN-007.md:11`, `DESIGN-007.md:394` y
  `ADR-008.md:13` con la referencia de la PR #11 (`#11 —
  https://github.com/LuisMiguel/app-house/pull/11`), sin alterar decisiones aprobadas.
- **Documentation (VAL-002):** sincronizar las dos referencias obsoletas de
  `docs/operations/despliegue.md` (líneas 57-59 y 660) con el estado de Maven Wrapper, según
  DESIGN-007.
- **Persona (VAL-003):** versionar o retirar del árbol de trabajo `docs/backlog/HIST-008.md` en su
  rama correspondiente, fuera de este Loop.
- **Security:** re-ejecutar OSV con control positivo y revisar `maven-wrapper.properties` y la
  ausencia de cambios en `pom.xml`/dependencias (siguiente Harness del Loop Feature).
