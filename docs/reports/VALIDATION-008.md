# VALIDATION-008

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | VALIDATION-008 |
| Loop | Feature |
| Elemento de origen | HIST-008 — Actualización del BOM padre de Spring Boot (`docs/backlog/HIST-008.md`) |
| DESIGN | DESIGN-008 |
| Pull Request / rama | PR #12 — rama `feature/hist-008-spring-boot-bom-update` |
| Commit validado | `c0a3565211efba1706fc2daf25b8046bd8632557` |
| Iteración | 1 |
| Fecha | 2026-12-18 |

## Resumen

Validación de HIST-008 sobre el commit `c0a3565` (rama `feature/hist-008-spring-boot-bom-update`,
base `master` `6a517f2`, PR #12 abierta). Es la primera iteración de este informe: no existen
iteraciones anteriores de `VALIDATION-008` ni hallazgos previos de Validation para HIST-008.

El cambio de implementación es una línea de `backend/pom.xml` (`spring-boot-starter-parent`
`4.2.0` → `4.2.1`, misma línea 4.2.x) más una fila de Historial en `backend/README.md`; la rama
también incorpora `docs/design/DESIGN-008.md` y `docs/adr/ADR-009.md`. `git diff --stat master..HEAD`
devuelve 4 ficheros (642 inserciones, 1 eliminación) y `git diff --stat master..HEAD -- backend/src
backend/src/test frontend docs/api` está vacío: no hay cambios de código de aplicación, pruebas,
frontend ni contrato OpenAPI.

Resultado: **Aprobado**. `./mvnw -B clean verify` finaliza con `BUILD SUCCESS`, 29/29 pruebas en
verde y `All coverage checks have been met.`; cobertura del código nuevo/modificado N/A (sin código
de aplicación modificado), cobertura global 94,81 % de línea; SonarQube 9.9.8 reporta Quality Gate
`OK` y duplicación 0,0 % sobre la revisión `c0a3565`; CA1, CA2, CA3, CA5, CA6 y CA8 cumplidos
(CA4 y CA7 corresponden a `SECURITY-008`, posterior en el Loop); sin secretos. No hay hallazgos
Críticos ni Altos. Se registran dos hallazgos no bloqueantes (VAL-001 Baja, VAL-002 Media) y las
limitaciones de evidencia de la persona.

**Evidencia de la persona.** No existe `docs/evidence/E1-HIST-008.md` ni `E0-HIST-008.md` en
`docs/evidence/` en la fecha de esta validación, conforme a lo previsto en DESIGN-008 §7 (evidencia
opcional en Windows; el contenedor no tiene Docker). Se registra como limitación: no hay evidencia
aportada por la persona que citar ni contra cuyo commit comparar; no se estima ninguna métrica de
imagen.

## Resultados de pruebas

Comando ejecutado desde `backend/` en esta iteración: `./mvnw -B clean verify`
(salida `BUILD SUCCESS`, `Total time: 01:30 min`, `Finished at: 2026-12-18T08:39:19Z`;
`Tests run: 29, Failures: 0, Errors: 0, Skipped: 0`).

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

Desglose por clase (Surefire XML de esta ejecución,
`tests/errors/skipped/failures`): `HexagonalArchitectureTest` 5/0/0/0,
`ApiDocsDisabledByDefaultTest` 1/0/0/0, `PingApiIntegrationTest` 6/0/0/0,
`PingControllerTest` 1/0/0/0, `PingResponseMapperTest` 2/0/0/0, `PingServiceTest` 2/0/0/0,
`ApiErrorControllerTest` 5/0/0/0, `GlobalExceptionHandlerTest` 7/0/0/0. Total 29/29, 0 fallidas,
0 errores, 0 omitidas.

La versión del padre resuelta en la ejecución se confirma con
`./mvnw -B help:evaluate -Dexpression=project.parent.version -q -DforceStdout` → `4.2.1`
(y `spring-boot:4.2.1:repackage` en la salida de `clean verify`).

## Cobertura

Fuente: `backend/target/site/jacoco/jacoco.csv` generado por `jacoco-maven-plugin 0.8.16` en la
ejecución de `./mvnw -B clean verify` de esta iteración (suma de `LINE_COVERED`/`LINE_MISSED`), y
SonarQube 9.9.8 (`/api/measures/component?component=app-house-backend`): `line_coverage = 94.8`,
`coverage = 94.6`, `branch_coverage = 93.8`, `uncovered_lines = 4`, `uncovered_conditions = 1`,
`ncloc = 397`. `git diff --stat master..HEAD -- backend/src backend/src/test frontend docs/api`
vacío: no hay código de aplicación nuevo ni modificado.

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Código nuevo/modificado | **N/A**: solo cambia la versión del padre en `backend/pom.xml` y documentación; no hay código de aplicación nuevo o modificado | 80% | N/A (no hay código que medir; no puede quedar por debajo) |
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

Salida: `ANALYSIS SUCCESSFUL` y `BUILD SUCCESS` (total 46.965 s). Análisis
`AaKIT15WnsZ_u5pO2naP` sobre la revisión `c0a3565211efba1706fc2daf25b8046bd8632557`
(2026-12-18T08:39:47Z); tarea de procesamiento `AaKIT0_O9t26ygShr6ZP` en estado `SUCCESS`
(`warningCount: 0`).

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Complejidad | Ciclomática 35; cognitiva 4 (`complexity = 35`, `cognitive_complexity = 4`) | informativa | n/a |
| Duplicación | 0,0 % (`duplicated_lines_density = 0.0`, `duplicated_lines = 0`, `duplicated_blocks = 0`; `new_duplicated_lines_density = 0.0`) | 5% | Sí |
| Warnings | 0 issues, 0 bugs, 0 code smells, 0 vulnerabilidades (`violations = 0`, `bugs = 0`, `code_smells = 0`, `vulnerabilities = 0`; `/api/issues/search?resolved=false` → `total: 0`) | informativa | n/a |

**Quality Gate de SonarQube: `OK`.** Condiciones: `new_reliability_rating = 1`,
`new_security_rating = 1`, `new_maintainability_rating = 1`, `new_coverage = 98.2` (≥ 80),
`new_duplicated_lines_density = 0.0` (≤ 3) y `new_security_hotspots_reviewed = 100.0`. El único
hotspot es `java:S3752` en `ApiErrorController.java:38`, estado `REVIEWED` con resolución `SAFE`
(preexistente de HIST-003); no pertenece a este cambio y no hay hotspots pendientes.

## Rendimiento e integraciones

Sin umbral definido en Governance: valores informativos. El cambio no modifica código, API, modelo
de datos ni integraciones de aplicación; `git diff --stat master..HEAD -- backend/src frontend
docs/api` está vacío. La verificación ejecutable es `./mvnw -B clean verify` desde `backend/`, que
finaliza en `BUILD SUCCESS` en `01:30 min` con 29/29 pruebas (7 de integración/contexto Spring y 1
web slice). `./mvnw -B versions:display-parent-updates` (online) termina en `BUILD SUCCESS` en
1.772 s con «The parent project is the latest version: org.springframework.boot:spring-boot-starter-parent ......... 4.2.1».
No se ejecuta Docker (fuera del alcance del contenedor) y no existe evidencia `E0-HIST-008`/
`E1-HIST-008` aportada por la persona; no se registran métricas de imagen ni tiempos de despliegue.

## Secretos

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos — no hay cambios en `backend/src` ni `frontend`; el diff de la rama solo toca `backend/pom.xml`, `backend/README.md`, `docs/design/DESIGN-008.md` y `docs/adr/ADR-009.md` |
| Configuración | Sin hallazgos — `backend/pom.xml` solo cambia la versión del padre; sin credenciales ni valores sensibles en los ficheros modificados o añadidos |

Búsqueda ejecutada sobre los ficheros del diff (excluido el propio informe):

```bash
grep -rniE "(password|passwd|secret|api[_-]?key|token|private[_-]?key|bearer|credential)\s*[:=]\s*['\"]?[A-Za-z0-9_./+=-]{8,}" \
  backend/pom.xml backend/README.md docs/design/DESIGN-008.md docs/adr/ADR-009.md
```

Sin coincidencias. Comprobación adicional sobre el diff completo de la rama con patrones de alta
confianza (`ghp_`, `AKIA`, `BEGIN RSA|PRIVATE`, `client_secret`, `Bearer <token>`): sin
coincidencias.

## Cumplimiento de estándares

| Estándar | Cumple | Observaciones |
|----------|--------|---------------|
| Spring | Sí | Único cambio de plataforma: `spring-boot-starter-parent` `4.2.0` → `4.2.1` (misma línea 4.2.x) en `backend/pom.xml`, conforme a la excepción vigente EXC-002 (Spring Boot 4.2.x frente al 3.x de `spring.md`, aprobada 2026-12-10 y sin cambios). Java 21, sin cambios en dependencias, plugins ni código; `./mvnw -B clean verify` en verde (29/29) y contrato OpenAPI sin cambios. |
| Angular | N/A | Sin cambios en `frontend/` (`git diff --stat master..HEAD -- frontend` vacío). |
| Git | No (observación VAL-001) | Rama `feature/hist-008-spring-boot-bom-update` conforme, sin commits en `master`; base `master` = `6a517f2`; HEAD publicado (`origin/feature/hist-008-spring-boot-bom-update` = `c0a3565`); PR #12 `OPEN`, `MERGEABLE`/`CLEAN`, base `master`, `headRefOid` `c0a3565`, cuerpo con HIST-008. Los tres commits citan HIST-008 y siguen `tipo: descripción`, pero uno usa el tipo `build:` (no incluido en los tipos permitidos por Git Standard: `feat, fix, refactor, docs, test, chore`); ver VAL-001. Diff acotado a 4 ficheros (`backend/pom.xml`, `backend/README.md`, `docs/design/DESIGN-008.md`, `docs/adr/ADR-009.md`). |

## Test de regresión (solo Bugfix)

N/A — Loop Feature (`DESIGN-008.md:8`).

## Integridad de pruebas existentes (solo Refactor)

N/A — Loop Feature (`DESIGN-008.md:8`).

## Criterios de aceptación

| Criterio | Evidencia | Resultado |
|----------|-----------|----------|
| CA1 — `backend/pom.xml` usa la última versión de parche estable de 4.2.x como padre, sin cambio de línea | `git diff master..HEAD -- backend/pom.xml` muestra una única línea modificada: `<version>4.2.0</version>` → `<version>4.2.1</version>`; `./mvnw -B help:evaluate -Dexpression=project.parent.version -q -DforceStdout` → `4.2.1`; `./mvnw -B versions:display-parent-updates` (online) → «The parent project is the latest version: org.springframework.boot:spring-boot-starter-parent ......... 4.2.1», `BUILD SUCCESS` | Cumple |
| CA2 — `mvn -B clean verify` en `backend/` compila y pasa las 29 pruebas existentes (o las vigentes) | `./mvnw -B clean verify` → `BUILD SUCCESS`, `Tests run: 29, Failures: 0, Errors: 0, Skipped: 0`; Surefire XML de las 8 clases suma 29/29; `git diff --stat master..HEAD -- backend/src/test` vacío | Cumple |
| CA3 — La cobertura global se mantiene ≥ 80 % y `All coverage checks have been met.` (JaCoCo) | `jacoco.csv`: línea 73/77 = 94,81 %; ramas 15/16 = 93,75 %; `jacoco:check` informa `All coverage checks have been met.`; SonarQube `line_coverage = 94.8`; código nuevo/modificado N/A (sin cambios en `backend/src`) | Cumple |
| CA4 — OSV sobre los artefactos resueltos devuelve 0 avisos, con control positivo que detecta avisos conocidos | Corresponde a CA4 de `SECURITY-008` (Harness posterior en el orden del Loop, `DESIGN-008.md:265`); Validation no ejecuta OSV. No evaluable en este Harness; pendiente de verificación en Security | No evaluable en Validation (corresponde a SECURITY-008) |
| CA5 — SonarQube mantiene Quality Gate `OK` y duplicación dentro del umbral vigente | Análisis de esta iteración sobre `c0a3565` (`AaKIT15WnsZ_u5pO2naP`, tarea `AaKIT0_O9t26ygShr6ZP` `SUCCESS`): `/api/qualitygates/project_status` → `status: OK`; `duplicated_lines_density = 0.0` (≤ 5 %); `violations = 0` | Cumple |
| CA6 — `docs/api/openapi.json` no cambia (o el cambio se justifica en el diseño) | `git diff --stat master..HEAD -- docs/api backend/src` vacío; `md5sum docs/api/openapi.json` = `c3196aa02e11cd2d91beefed626a049e`, idéntico al valor de referencia de `DESIGN-008.md:117,363` | Cumple |
| CA7 — SEC-002 queda cerrado en el informe de Security del Loop; EXC-002 sigue vigente sin cambios | Corresponde a `SECURITY-008` (Harness posterior en el orden del Loop, `DESIGN-008.md:266`), que a la fecha de esta validación no existe (`docs/reports/SECURITY-008.md` ausente). Validation no modifica ni cierra SEC-002/EXC-002 | No evaluable en Validation (corresponde a SECURITY-008) |
| CA8 — Ningún secreto en código ni en configuración | `grep` sobre los 4 ficheros del diff sin coincidencias de credenciales/secretos; grep de patrones de alta confianza sobre el diff completo sin coincidencias; el diff solo cambia `backend/pom.xml` (una línea), `backend/README.md` y documentos de diseño/ADR | Cumple |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| VAL-001 | Baja | **Tipo de commit fuera de la lista permitida por Git Standard.** El commit `3e4ab1e` es `build: bump spring-boot-starter-parent to 4.2.1 (HIST-008)`; Git Standard (`docs/framework/standards/git.md:56-58`) y `AGENTS.md` solo admiten `feat, fix, refactor, docs, test, chore`. El formato `tipo: descripción` y la cita de HIST-008 son correctos, y el mensaje fue prescrito en el plan de `DESIGN-008.md:410` (aprobado el 2026-12-17). Es una desviación de proceso/trazabilidad, no un defecto del cambio | Abierto |
| VAL-002 | Media | **Desviación del gate G1 del diseño (confirmación humana posterior al commit).** `DESIGN-008.md:336-341` reconoce que la confirmación explícita del número `4.2.1` se produjo el 2026-12-18, un día después del commit `3e4ab1e` (`2026-12-17T23:38:22Z`, `git log --format='%h %ci %s'`), mientras el gate G1 aprobado exigía confirmarla antes de commitear. El diseño la documenta expresamente como punto para `REVIEW-008`; no altera el contenido técnico ni ningún criterio de aceptación y no bloquea el Quality Gate de Validation. Se registra para decisión de Review | Abierto |

No hay hallazgos Críticos ni Altos. Los hallazgos Medios y Bajos se registran y no justifican por sí
solos un Rechazado; la valoración global y la decisión final corresponden a Review.

### Hallazgos heredados de otros informes (estado a efectos de Validation)

| Hallazgo | Origen | Estado tras esta validación |
|---|---|---|
| SEC-002 (Baja, dependencias BOM gestionadas con versiones posteriores) | `SECURITY-006` / `SECURITY-007` | **Pendiente de cierre en `SECURITY-008`** (CA7). No corresponde a Validation |
| VAL-003 (Baja, `docs/backlog/HIST-008.md` sin versionar en el árbol de trabajo) | `VALIDATION-007` | **Cerrado**: `docs/backlog/HIST-008.md` está versionado en `master` (`6a517f2`) y el árbol de trabajo está limpio (`git status --porcelain` vacío) |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: los Quality Gates de Validation se cumplen sobre el commit `c0a3565`:
`./mvnw -B clean verify` compila en `BUILD SUCCESS` y pasa 29/29 pruebas; cobertura del código
nuevo/modificado N/A y `check` de JaCoCo superado (`All coverage checks have been met.`, cobertura
global 94,81 %); duplicación 0,0 % (≤ 5 %) y Quality Gate de SonarQube `OK` sobre la revisión
`c0a3565`; CA1, CA2, CA3, CA5, CA6 y CA8 cumplidos (CA4 y CA7 pertenecen a `SECURITY-008`, aún no
emitido); sin secretos hardcodeados; diff acotado a 4 ficheros. Los hallazgos abiertos son Bajo
(VAL-001) y Medio (VAL-002) y no bloquean por sí solos; la valoración global y la decisión final
corresponden a Review.

## Recomendaciones

- **Persona/Git (VAL-001):** para futuros commits, usar solo los tipos admitidos por Git Standard
  (`feat, fix, refactor, docs, test, chore`) o valorar en Review la aceptación de la desviación `build:`
  dado que el plan de `DESIGN-008` la prescribía.
- **Review (VAL-002):** evaluar la desviación del gate G1 (ratificación humana del 2026-12-18
  posterior al commit `3e4ab1e`) tal como indica `DESIGN-008.md:336-341`, sin reescribir historial.
- **Security (siguiente Harness del Loop):** ejecutar CA4 (OSV sobre el árbol resuelto con control
  positivo) y CA7 (cierre de SEC-002 en `SECURITY-008` con EXC-002 vigente), y citar la ausencia de
  `E1-HIST-008` como limitación.
- **Documentation (Harness posterior):** sincronizar `docs/operations/despliegue.md` (metadatos, §11
  y Historial) según el plan de `DESIGN-008`, sin cambios de procedimiento.
- **Persona (evidencia opcional):** si se aporta `docs/evidence/E1-HIST-008.md`/`E0-HIST-008.md`
  posteriormente, debe registrarse el commit `git rev-parse HEAD` y verificarse que no difiere de los
  artefactos evaluados; no se ha aportado evidencia en esta validación.
