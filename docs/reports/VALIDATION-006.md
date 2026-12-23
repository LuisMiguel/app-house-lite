# VALIDATION-006

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | VALIDATION-006 |
| Loop | Feature |
| Elemento de origen | HIST-006 — Sincronización de metadatos de PR y normalización de estándar de commits (`docs/backlog/HIST-006.md`) |
| DESIGN | DESIGN-006 (iteración 1, aprobada 2026-12-17) + ADR-007 |
| Pull Request / rama | PR **#10** abierta (`docs: sync PR #2 metadata and commit format rule (HIST-006)`, estado `OPEN`, `mergeable: MERGEABLE`, `mergeStateStatus: CLEAN`, `headRefOid` `c7e675e761b4a7122dbfe5abee3c85a6d5abe0dd`, `baseRefOid` `c9a28eba7346072f98d68b0e576e90ffb26e6297`) sobre `feature/hist-006-pr-metadata` → `master` |
| Commit validado | `c7e675e761b4a7122dbfe5abee3c85a6d5abe0dd` (`c7e675e docs: update VALIDATION-006 iteration 2 (HIST-006)`) |
| Iteración | 3 (de un máximo de 3) |
| Fecha | 2026-12-17 |

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Validation |
|---|---|---|---|
| 1 | 2026-12-17 | Primera validación de HIST-006 (DESIGN-006/ADR-007 aprobados, Documentation sincronizó CA1 y emitió los commits `1e5c61c` y `9af6d4c`; `SECURITY-006` devolvió el Loop a Validation por ausencia de `VALIDATION-006`, SEC-001) | **Aprobado** sobre `7467674`: 29/29 pruebas en verde y `BUILD SUCCESS`; cobertura del código nuevo/modificado N/A; cobertura global 94,81 % de línea; duplicación 0,0 %; Quality Gate de SonarQube `OK`; CA1–CA3 cumplidos; sin secretos; hallazgos no bloqueantes VAL-001 (Medio) y VAL-002 (Bajo) |
| 2 | 2026-12-17 | Re-ejecución solicitada sobre el HEAD `f041a24` (posterior a la iteración 1, que añadió `VALIDATION-006` y atendió la acción de entrada de `SEC-001` de `SECURITY-006`) | **Aprobado** sobre `f041a24`: 29/29 pruebas en verde y `BUILD SUCCESS`; cobertura global 94,81 % de línea; duplicación 0,0 %; Quality Gate de SonarQube `OK`; CA1–CA3 cumplidos; sin secretos; VAL-001 (Medio) y VAL-002 (Bajo) abiertos y no bloqueantes |
| 3 | 2026-12-17 | Re-ejecución sobre el HEAD actual `c7e675e` tras la realineación de la rama con `origin/master` (`c9a28eb`) y la publicación de los commits (PR #10 pasa a `MERGEABLE`/`CLEAN`); se comprueban los hallazgos VAL-001 y VAL-002 de iteraciones anteriores y se repiten pruebas, cobertura, SonarQube, CA1–CA3, secretos y estándares | **Aprobado** sobre `c7e675e`: 29/29 pruebas en verde y `BUILD SUCCESS`; cobertura del código nuevo/modificado N/A; cobertura global 94,81 % de línea; duplicación 0,0 %; Quality Gate de SonarQube `OK`; CA1–CA3 cumplidos; sin secretos; sin hallazgos Críticos ni Altos de Validation. **VAL-001 (Medio) queda Cerrado** (base alineada con `origin/master`, PR #10 `MERGEABLE`/`CLEAN`, diff de 8 ficheros solo de HIST-006). **VAL-002 (Bajo) sigue Abierto** de forma parcial (commits publicados y PR #10 abierta, pero `DESIGN-006.md:11`, `:388` y `ADR-007.md:15` aún dicen «Pendiente») |

Alcance validado: `git diff --name-status c9a28eb..HEAD` (base `origin/master` = `c9a28eb`, tip de HIST-005 mergeado) →
`M docs/adr/ADR-002.md`, `M docs/adr/ADR-003.md`, `M docs/adr/ADR-004.md`, `A docs/adr/ADR-007.md`,
`A docs/design/DESIGN-006.md`, `M docs/operations/despliegue.md`, `A docs/reports/SECURITY-006.md`,
`A docs/reports/VALIDATION-006.md`.
No hay cambios en `backend/src`, `backend/pom.xml`, `frontend`, `backend/Dockerfile`,
`backend/.dockerignore`, `docker-compose.yml`, `.env.example`, `.gitattributes`, `.gitignore` ni
`docs/api` (`git diff --stat c9a28eb..HEAD -- backend frontend docker-compose.yml .env.example .gitignore .gitattributes docs/api` vacío; 0 bytes). Árbol de trabajo limpio
(`git status --porcelain` sin salida) antes de este informe.

### Evidencia aportada por la persona

No existe `docs/evidence/E0-HIST-006.md` ni `docs/evidence/E1-HIST-006.md` (`ls -la docs/evidence/` →
`E0-HIST-002.md`, `E0-HIST-003.md`, `E0-HIST-004.md`, `E1-HIST-002.md`; `git log --all --oneline -- docs/evidence/E0-HIST-006.md docs/evidence/E1-HIST-006.md` sin salida). Es coherente con
`DESIGN-006.md:267-269` y `:425` (sin Docker, build ni capturas que aportar). No hay commit E1 que
contrastar; no se estima ningún valor de evidencia.

### Hallazgos abiertos de iteraciones anteriores

- **VAL-001** (Media, de la iteración 1 de este informe): **Cerrado** en esta iteración. Comprobado
  ahora: `git merge-base origin/master HEAD` = `c9a28eb` = `origin/master`; `git log --oneline --graph`
  muestra `8a22ebd` (primer commit de HIST-006) directamente sobre `c9a28eb`; `gh pr view 10` →
  `state: OPEN`, `mergeable: MERGEABLE`, `mergeStateStatus: CLEAN`, `baseRefOid` `c9a28eb`,
  `headRefOid` `c7e675e`; `gh pr diff 10 --name-only` lista exactamente 8 ficheros, todos de HIST-006
  (sin artefactos de HIST-005); `git merge-tree --write-tree origin/master HEAD` termina sin conflictos.
  La base desviada y los conflictos de la iteración 2 ya no se reproducen.
- **VAL-002** (Baja, de la iteración 1 de este informe): **sigue Abierto** (parcialmente atendido).
  En esta iteración `git rev-parse origin/feature/hist-006-pr-metadata` = `c7e675e` = `HEAD` (rama
  publicada, `git branch -vv` sin `ahead`/`behind`), la PR #10 está abierta y su cuerpo referencia
  `HIST-006`. Persiste: `DESIGN-006.md:11`, `DESIGN-006.md:388` y `ADR-007.md:15` siguen indicando
  «Pendiente» y `docs/operations/despliegue.md` no registra la PR de HIST-006 (solo la PR #2 de CA1).
  Es trazabilidad de proceso; no rompe CA1 ni el contenido.
- **SEC-001** (Alta, de `SECURITY-006`, Harness Security): su acción solicitada («ejecutar Validation y
  emitir `VALIDATION-006` con resultado Aprobado») está satisfecha desde la iteración 1; su cierre
  corresponde a Security al re-ejecutarse. No es un hallazgo de Validation.

## Resumen

Validación de HIST-006 sobre `c7e675e` (rama `feature/hist-006-pr-metadata`, PR #10). El cambio es
exclusivamente documental: añade la referencia de la PR #2 y el nombre exacto de rama
`feature/HIST-002-deployment` en `ADR-002`, `ADR-003`, `ADR-004` y `docs/operations/despliegue.md`
(CA1), fija la regla de formato de commits (CA2) y no altera decisiones aprobadas de `DESIGN-002`
ni de los ADR vigentes (CA3).

Resultado: **Aprobado**. `mvn -B clean verify` compila y pasa **29/29** pruebas con el `check` de
JaCoCo superado; no hay código de aplicación nuevo o modificado que medir (cobertura global
**94,81 %** de línea, 73/77); duplicación **0,0 %** y Quality Gate de SonarQube **`OK`** sobre la
revisión `c7e675e761b4a7122dbfe5abee3c85a6d5abe0dd` (análisis `AaKDylqKnsZ_u5pO2mVr`); sin secretos;
CA1–CA3 cumplidos. VAL-001 queda cerrado; queda un único hallazgo no bloqueante: VAL-002 (Bajo,
referencias de la PR #10 como «Pendiente» en DESIGN-006/ADR-007). La valoración global y la
decisión final corresponden a Review.

## Resultados de pruebas

Comando ejecutado en `backend/` sobre el commit validado (2026-12-17, iteración 3):

```bash
mvn -B clean verify
```

Salida real de esta iteración:

```text
[INFO] Tests run: 29, Failures: 0, Errors: 0, Skipped: 0
[INFO] All coverage checks have been met.
[INFO] BUILD SUCCESS
[INFO] Total time:  01:20 min
[INFO] Finished at: 2026-12-17T11:35:45Z
```

La traza de `GlobalExceptionHandler` del log es la excepción esperada del caso de error capturada
en `GlobalExceptionHandlerTest`; no es un fallo (`failures="0"` y `errors="0"` en los 8 XML de
Surefire). Sin `@Disabled`/`@Ignore` en `src/test` (`grep -rn -E "@Disabled|@Ignore" backend/src/test`
→ `no disabled`).

| Tipo | Comando | Ejecutadas | Correctas | Fallidas |
|---------|---------|---------|---------|---------|
| Unit (JUnit 5 puro) | `mvn -B clean verify` | 4 | 4 | 0 |
| Web slice (`@WebMvcTest`) | `mvn -B clean verify` | 1 | 1 | 0 |
| Manejo de errores (MockMvc standalone) | `mvn -B clean verify` | 12 | 12 | 0 |
| Integration (`@SpringBootTest` + MockMvc) | `mvn -B clean verify` | 7 | 7 | 0 |
| Arquitectura (ArchUnit) | `mvn -B clean verify` | 5 | 5 | 0 |
| Frontend (componentes) | N/A — `frontend/` solo contiene `.gitkeep` (`find frontend -type f`) | — | — | — |
| E2E | N/A — sin suite E2E en el alcance | — | — | — |
| **Total** | `mvn -B clean verify` | **29** | **29** | **0** |

Desglose por clase (Surefire XML de esta ejecución, `tests/failures/errors/skipped`):
`HexagonalArchitectureTest` 5/0/0/0, `ApiDocsDisabledByDefaultTest` 1/0/0/0,
`PingApiIntegrationTest` 6/0/0/0, `PingControllerTest` 1/0/0/0, `PingResponseMapperTest` 2/0/0/0,
`PingServiceTest` 2/0/0/0, `ApiErrorControllerTest` 5/0/0/0, `GlobalExceptionHandlerTest` 7/0/0/0.
Total 29.

## Cobertura

Fuente: `backend/target/site/jacoco/jacoco.csv` generado por `jacoco-maven-plugin 0.8.16` en la
ejecución de `mvn -B clean verify` de esta iteración (suma de `LINE_COVERED`/`LINE_MISSED`). Contraste
con SonarQube 9.9.8 (`/api/measures/component?component=app-house-backend`): `line_coverage = 94.8`,
`coverage = 94.6`, `branch_coverage = 93.8`, `uncovered_lines = 4`, `uncovered_conditions = 1`,
`ncloc = 397`. `git diff --stat c9a28eb..HEAD -- backend/src backend/pom.xml frontend` vacío: no hay
código de aplicación nuevo ni modificado.

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Código nuevo/modificado | **N/A**: no se modifica código de aplicación (solo documentación en `docs/`) | 80% | N/A (no hay código que medir; no puede quedar por debajo) |
| Conjunto del backend, sin `com.apphouse.Application` | 97,30 % de línea (72/74) | 80% | Sí |
| Global (informativa) | 94,81 % de línea (73/77); ramas 15/16 (93,75 %); instrucción 318/332 (95,78 %) | n/a | n/a |

Las 4 líneas no cubiertas son 2 de `Application` y 2 preexistentes de `GlobalExceptionHandler`; ninguna
pertenece a este cambio. El `check` de JaCoCo (`BUNDLE`, `LINE ≥ 0.80`) informa `All coverage checks have
been met.`

## Calidad

Herramienta: SonarQube `9.9.8.100196` (servicio `sonarqube:9000`, `GET /api/system/status` →
`{"status":"UP"}`). Análisis ejecutado en esta iteración con `sonar-maven-plugin 4.0.0.4121` y
`SONAR_TOKEN` del entorno:

```bash
cd backend
mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar \
  -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend \
  -Dsonar.login="$SONAR_TOKEN" -Dsonar.scm.revision=$(git rev-parse HEAD)
```

Salida: `ANALYSIS SUCCESSFUL` y `BUILD SUCCESS` (total 51.532 s). Revisión analizada
`c7e675e761b4a7122dbfe5abee3c85a6d5abe0dd` (análisis `AaKDylqKnsZ_u5pO2mVr`, 2026-12-17T11:35:58Z);
tarea de procesamiento `AaKDyk059t26ygShr6ZN` en estado `SUCCESS` (`executionTimeMs: 9587`,
`warningCount: 0`).

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Complejidad | Ciclomática 35; cognitiva 4 | informativa | n/a |
| Duplicación | 0,0 % (`duplicated_lines_density = 0.0`, `duplicated_lines = 0`, `duplicated_blocks = 0`) | 5% | Sí |
| Warnings | 0 issues, 0 bugs, 0 code smells, 0 vulnerabilidades (`violations = 0`, `bugs = 0`, `code_smells = 0`, `vulnerabilities = 0`, `ncloc = 397`; `/api/issues/search?resolved=false` → `total: 0`) | informativa | n/a |

**Quality Gate de SonarQube: `OK`.** Condiciones: `new_reliability_rating = 1`,
`new_security_rating = 1`, `new_maintainability_rating = 1`, `new_coverage = 98.2` (≥ 80),
`new_duplicated_lines_density = 0.0` (≤ 3) y `new_security_hotspots_reviewed = 100.0`. El único
hotspot es `java:S3752` en `ApiErrorController.java:38`, estado `REVIEWED`/`SAFE` (preexistente de
HIST-003); no pertenece a este cambio y no hay hotspots pendientes (`/api/hotspots/search` → `total: 1`).

## Rendimiento e integraciones

Sin umbral definido en Governance: valores informativos. El cambio no modifica código, API, modelo de
datos, configuración, Docker ni integraciones: `docs/api/openapi.json` no cambia
(`git diff --stat c9a28eb..HEAD -- docs/api` vacío). La única verificación ejecutable del backend es
`mvn -B clean verify`, que finaliza en `BUILD SUCCESS` (01:20 min, 29/29 pruebas). No hay métricas de
despliegue ni de rendimiento que medir en este alcance; no se ejecuta Docker (no aplica) y no existe
evidencia E0/E1 de HIST-006.

## Secretos

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos — no hay cambios de código en el alcance (`git diff --stat c9a28eb..HEAD -- backend frontend` vacío) |
| Configuración | Sin hallazgos — no se modifica configuración, `Dockerfile`, `docker-compose.yml`, `.env.example`, `.gitignore` ni `.gitattributes` |

Búsqueda ejecutada sobre los ficheros tocados y nuevos (excluido el propio informe):
`git grep -n -i -E "(password\s*=|passwd\s*=|secret\s*=|api[_-]?key\s*=|token\s*=|-----BEGIN .*PRIVATE KEY-----)" -- docs/adr/ADR-002.md docs/adr/ADR-003.md docs/adr/ADR-004.md docs/adr/ADR-007.md docs/design/DESIGN-006.md docs/operations/despliegue.md docs/reports/SECURITY-006.md`
→ sin coincidencias (código de salida 1). En `docs/reports/VALIDATION-006.md` la única coincidencia
es la propia línea de este comando en la sección «Secretos» (sin credenciales). Búsqueda amplia de
`password|passwd|api[_-]?key|secret|token` en los ficheros nuevos/modificados: solo texto explicativo
(«sin secretos», «sin credenciales», «política de secretos»), sin valores. La única URL añadida es la
PR pública ya existente (`https://github.com/LuisMiguel/app-house/pull/2`).

## Cumplimiento de estándares

| Estándar | Cumple | Observaciones |
|----------|--------|---------------|
| Spring | N/A | Sin cambios en `backend/src` ni `backend/pom.xml`; `mvn -B clean verify` en verde (29/29). |
| Angular | N/A | Sin cambios en `frontend/` (solo `.gitkeep`). |
| Git | Sí | Rama `feature/*` conforme (`feature/hist-006-pr-metadata`), sin commits en `master`. Commits de HIST-006 (`c9a28eb..HEAD`: `8a22ebd`, `c8d8789`, `dc3fe6b`, `449bf8b`, `c7e675e`) cumplen `^(feat\|fix\|refactor\|docs\|test\|chore): [^(]` y citan `HIST-006` (CA2; 5/5). PR #10 `OPEN`, `MERGEABLE`/`CLEAN`, base `origin/master` (`c9a28eb`), `headRefOid` = `c7e675e`, cuerpo con HIST-006; `gh pr diff 10 --name-only` lista solo los 8 ficheros de HIST-006; HEAD publicado (`origin/feature/hist-006-pr-metadata` = `c7e675e`). Queda la observación no bloqueante VAL-002 (referencias «Pendiente» de la PR #10 en `DESIGN-006.md:11`, `:388` y `ADR-007.md:15`). |

## Test de regresión (solo Bugfix)

N/A — Loop Feature (`DESIGN-006.md:8`, `:140`). No se crea worktree `.validation-wt`.

## Integridad de pruebas existentes (solo Refactor)

N/A — Loop Feature (`DESIGN-006.md:8`, `:144`).

## Criterios de aceptación

| Criterio | Evidencia | Resultado |
|----------|-----------|----------|
| CA1 — `DESIGN-002.md`, `ADR-002.md`, `ADR-003.md`, `ADR-004.md` y `docs/operations/despliegue.md` referencian explícitamente la PR `#2` y la rama exacta `feature/HIST-002-deployment` | `grep` de esta iteración: `DESIGN-002.md:11` (`pull/2` 1, `feature/HIST-002-deployment` 4; la minúscula de `:765` es el registro histórico), `ADR-002.md:13`, `ADR-003.md:13`, `ADR-004.md:13` (una referencia exacta cada uno), `despliegue.md:13` y `:717` (`pull/2` 2, rama exacta 3). Todos incluyen `#2` y `https://github.com/LuisMiguel/app-house/pull/2` | Cumple |
| CA2 — Todos los commits nuevos generados en esta historia cumplen `tipo: descripción` sin scope | `git log --format='%H %s' c9a28eb..HEAD` (base `origin/master`): `8a22ebd docs: add DESIGN-006 and ADR-007 (HIST-006)`, `c8d8789 docs: sync PR 2 metadata in HIST-002 artifacts (HIST-006)`, `dc3fe6b docs: update SECURITY-006 iteration 1 (HIST-006)`, `449bf8b docs: update VALIDATION-006 iteration 1 (HIST-006)`, `c7e675e docs: update VALIDATION-006 iteration 2 (HIST-006)`. Los cinco casan con `^(feat\|fix\|refactor\|docs\|test\|chore): [^(]` y citan `HIST-006`; ningún scope (5/5). Nota: `master` local está en `0e59b2f` (una revisión por detrás de `origin/master` `c9a28eb`); la verificación contra `origin/master` (base real de la PR #10) da exactamente los 5 commits de HIST-006 | Cumple |
| CA3 — No se altera ninguna decisión técnica aprobada en `DESIGN-002` ni en los ADR vigentes | `git diff c9a28eb..HEAD -- docs/adr/ADR-002.md docs/adr/ADR-003.md docs/adr/ADR-004.md` = 1 línea sustituida por ADR (solo fila «Pull Request» de metadatos); `DESIGN-002.md` sin cambios (`git diff c9a28eb..HEAD -- docs/design/DESIGN-002.md` sin salida); `despliegue.md` solo añade fila «Pull Request», fila en §11 Trazabilidad y entrada en Historial (iteración 5) y cambia la fila «Fecha» a iteración 5; sin cambios en `backend/`, `frontend/`, Docker, Compose, OpenAPI ni configuración (diff vacío). Ninguna decisión, criterio, plan o riesgo se modifica en DESIGN-002 ni en los ADR | Cumple |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| VAL-001 | Media | **Base de rama desviada y PR #10 en conflicto con `master`** (registrado en la iteración 1 y aún abierto en la 2). En la iteración 3 se comprueba que queda resuelto: `git merge-base origin/master HEAD` = `c9a28eb` = `origin/master`; el primer commit de HIST-006 (`8a22ebd`) desciende de `c9a28eb`; `gh pr view 10` → `state: OPEN`, `mergeable: MERGEABLE`, `mergeStateStatus: CLEAN`, `headRefOid` `c7e675e`, `baseRefOid` `c9a28eb`; `gh pr diff 10 --name-only` lista exactamente los 8 ficheros de HIST-006 (sin artefactos de HIST-005); `git merge-tree --write-tree origin/master HEAD` sin conflictos. No se reproduce ni la base desviada ni los conflictos de la iteración anterior | Cerrado |
| VAL-002 | Baja | **Trazabilidad de PR/rama pendiente en artefactos.** En esta iteración los commits están publicados (`git rev-parse origin/feature/hist-006-pr-metadata` = `c7e675e` = `HEAD`, `git branch -vv` sin `ahead`/`behind`) y la PR #10 está abierta (`gh pr view 10` → `OPEN`, cuerpo referencia HIST-006). Persiste: `DESIGN-006.md:11`, `DESIGN-006.md:388` y `ADR-007.md:15` siguen indicando «Pendiente» y `docs/operations/despliegue.md` no registra la PR de HIST-006. No rompe CA1 (que se refiere a la PR #2) ni el contenido; es trazabilidad de proceso a actualizar por la persona/Documentation | Abierto |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: los Quality Gates de Validation se cumplen en el commit `c7e675e`: compilación y
29/29 pruebas en verde (`BUILD SUCCESS`), cobertura del código nuevo/modificado N/A y `check` de
JaCoCo superado, duplicación 0,0 % (≤ 5 %), Quality Gate de SonarQube `OK`, CA1–CA3 verificados,
sin secretos y sin hallazgos Críticos ni Altos de Validation. VAL-001 queda Cerrado y VAL-002 (Bajo)
se registra como no bloqueante por sí solo; la valoración global y la decisión final corresponden a
Review. La acción de `SEC-001` de `SECURITY-006` (emitir `VALIDATION-006` aprobado) permanece
satisfecha; su cierre corresponde a Security en su re-ejecución.

## Recomendaciones

- **Persona/Documentation (VAL-002):** actualizar `DESIGN-006.md:11` y `:388` y `ADR-007.md:15` con la
  referencia de la PR #10 (`#10 — https://github.com/LuisMiguel/app-house/pull/10`), sin alterar
  decisiones aprobadas.
- **Security:** re-ejecutar el Harness Security sobre la rama tras este `VALIDATION-006` aprobado
  (iteración 2 de `SECURITY-006`) para cerrar SEC-001.
- **Documentation/DevOps/Review:** continuar el Loop según ADR-007 (Security → DevOps → Review); la
  PR #10 está `MERGEABLE`/`CLEAN` sobre `origin/master`.
