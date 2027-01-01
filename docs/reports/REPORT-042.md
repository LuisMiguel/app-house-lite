# REPORT-042

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-042 (Parseo de facturas Iberdrola por filas de texto y campos obligatorios) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado** · Resto técnico correcto: 11/11 gates aplicables cumplidos, 0 hallazgos abiertos, RSK-258/259 mitigados y aceptados en G1 y trazabilidad completa hasta el REPORT; antes del merge queda pendiente que una persona haga push, abra la PR y asigne revisor técnico distinto del autor. |
| **Verificado (ver Gates)** | 11 de 11 gates aplicables cumplidos (10 y 12 n.a.) · hallazgos abiertos: C/A/M/B = 0/0/0/0 · reverificación en `3a3da35` sin cambios (`git diff --stat 3a3da35..HEAD` vacío) · sin PR abierta (`gh pr view`: no pull requests found for branch) |
| **Debes mirar tú** | 1. Hacer push de `bugfix/hist-042-iberdrola-parser` y abrir la PR vinculada a `HIST-042`/`DESIGN-042`, sin añadir los PDFs no versionados de `docs/evidence`/`docs/backlog` ni `utils/`. 2. Asignar un revisor técnico distinto del autor (la PR no existe aún). 3. Confirmar que aceptas RSK-258 y RSK-259 (Media, con mitigación) al dar G2. |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | Persona responsable (G2, no indicó nombre) · 2026-12-31 · distinto de quien generó el cambio: Sí · **Aprobado** (pendientes: push/PR y revisor técnico distinto del autor antes del merge) |

## Metadatos

Origen: `docs/backlog/HIST-042.md` · Loop: Bugfix · DESIGN: `docs/design/DESIGN-042.md` · PR / rama: sin PR (gh no disponible) / `bugfix/hist-042-iberdrola-parser` · Commit verificado: `3a3da35` · Iteraciones: dev 1, verify 1, devops 0.

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-042/mvn-verify.log verify` → `BUILD SUCCESS` (4:43 min) | 3a3da35 |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 1279 ejecutados, 0 fallos, 0 errores, 0 omitidos (mismo `mvn verify`, JaCoCo check OK) | 3a3da35 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py`: 85.3 % (390/457 líneas) nivel clase ≥ 80 %; global 96.2 % (9694/10081); Sonar `new_coverage` 93.5 % | 3a3da35 |
| 4 | Duplicación | ✅ | SonarQube MCP (`app-house-backend`, análisis `ANALYSIS SUCCESSFUL`): `duplicated_lines_density` 1.0 % (310 líneas, 15 bloques; ninguno en el diff), `new_duplicated_lines_density` 0.41 % ≤ 5 % | 3a3da35 |
| 5 | Criterios de aceptación | ✅ | 10/10 con evidencia (test/ejecución/código); detalle abajo | 3a3da35 |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base 6114e0e`: 0 secretos, 0 claves literales, 0 lint, 0 ficheros de entorno versionados; Sonar `security_hotspots` 0 | 3a3da35 |
| 7 | Vulnerabilidades críticas | ✅ | `python3 scripts/osv-check.py /tmp/HIST-042/deps.txt`: 185 coordenadas Maven, control log4j 8 avisos, 0 vulnerabilidades; manifiestos sin cambios | 3a3da35 |
| 8 | Seguridad de código | ✅ | Lectura: validación de entrada y errores controlados en `IberdrolaBillParser.java:104-110,147-161,206-232`; sin logs en el parser; solo persiste si `isSuccess` (`IberdrolaElectricityBillProcessor.java:61-72`); errores centralizados por `GlobalExceptionHandler` | 3a3da35 |
| 9 | Regresión (Bugfix) | ✅ | Worktree en `6114e0e` con solo `IberdrolaBillParserTest.java` copiado: `regressionParsesJoinedLabelsHardSpaceAndVatVariant` falla (1 ejecutado, 1 fallo, `AssertionFailedError` línea 305); en HEAD pasa dentro de 1279/0; worktree retirado | 3a3da35 |
| 10 | Tests intactos (Refactor) | n.a. | Loop Bugfix | — |
| 11 | Documentación | ✅ | `backend/README.md` (+19/-7) y `docs/api/error-codes.md` (+2/-2): reglas por filas/patrones, variantes de IVA y suma, campos obligatorios, `ENERGÍA CONSUMIDA`=0, motivos estables; sin cambios de API/OpenAPI | 3a3da35 |
| 12 | Operación | n.a. | Sin cambios en config, Docker, scripts, dependencias ni variables de entorno (`git diff --name-status 6114e0e..HEAD` vacío para `backend/pom.xml`, `frontend/package*.json`, Docker/scripts); devops no aplica | — |
| 13 | Trazabilidad | ✅ | `docs/backlog/HIST-042.md` → `docs/design/DESIGN-042.md` → commits `b6c1f50`, `fe45467`, `3a3da35` → tests → `docs/reports/REPORT-042.md` | 3a3da35 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Ninguno | — |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-258 | El refactor de extracción por filas/patrones puede alterar facturas ya válidas. | Media | Pruebas actuales mantenidas y 1279/0 en `mvn verify`; fixture anonimizado sin cambios; comprobados cabecera, resumen, 15 tipos de línea y totales. | G1 (diseño) |
| RSK-259 | Nuevas variantes reales no descritas seguirán devolviendo `NOT_IBERDROLA_INVOICE`. | Media | Patrones tolerantes; limitación documentada en `backend/README.md`; sin PDFs reales commiteados. | G1 (diseño) |

Excepciones a estándares: ninguna.

## Desviaciones respecto al DESIGN

Ninguna que afecte a decisiones del DESIGN. Diff limitado a los 7 ficheros previstos (parser, tests, README/error-codes y DESIGN); sin cambios en API, OpenAPI, frontend, modelo de datos, migraciones, dependencias ni variables de entorno. Ajustes tolerantes dentro del margen del DESIGN, sin cambio de decisión ni necesidad de reabrir G1: el fin de la sección de detalle también se reconoce por `DETALLE DE CONSUMO` (además de `INFORMACIÓN ADICIONAL`) y se admite `IVA REDUCIDO` sin `(*)`.

## Trazabilidad y PR

`docs/backlog/HIST-042.md` → `docs/design/DESIGN-042.md` (commit `b6d32f4`, sin ADR) → commits de la rama `bugfix/hist-042-iberdrola-parser`: `b6c1f50`/`fe45467`/`3a3da35` (todos `tipo: descripción` y con referencia a HIST-042) → `backend/src/main/java/com/apphouse/invoices/domain/service/IberdrolaBillParser.java` y tests (`IberdrolaBillParserTest`, `PdfBoxDocumentReaderTest`, `InvoiceProcessingIntegrationTest`) → `docs/reports/REPORT-042.md`. Último eslabón (PR): **pendiente de persona**; `gh pr view` devuelve "no pull requests found for branch \"bugfix/hist-042-iberdrola-parser\"" y la rama no está publicada; falta abrir la PR y la revisión técnica por una persona distinta del autor antes del merge. No se han commiteado PDFs reales ni datos personales (7 ficheros versionados, solo `.java`/`.md`).

## Operación (solo si aplica)

No aplica: el cambio no toca config, Docker, scripts, dependencias ni variables de entorno (verificado con `git diff --name-status 6114e0e..HEAD`).

## Detalle de verificación (solo valores medidos)

- **Compilación y pruebas** (`3a3da35`): `./mvnw -B -ntp -l /tmp/HIST-042/mvn-verify.log verify` → `BUILD SUCCESS (04:43 min)`, `tests: 1279 ejecutados, 0 fallos, 0 errores, 0 omitidos`, `jacoco: All coverage checks have been met.` (logs en `/tmp/HIST-042/`).
- **Cobertura** (`3a3da35`): `python3 scripts/jacoco-coverage.py` → `IberdrolaBillParser.java` 85.3 % (390/457 líneas), `NUEVO/MODIFICADO (nivel clase): 85.3% umbral 80% -> CUMPLE`; `GLOBAL (informativo): 96.2% (9694/10081)`. Sonar: `new_coverage` 93.5 %, `new_line_coverage` 96.5 %.
- **Duplicación / SonarQube** (`3a3da35`): `./mvnw -B -ntp -l /tmp/HIST-042/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend -Dsonar.working.directory=/tmp/HIST-042/scannerwork -Dsonar.coverage.jacoco.xmlReportPaths=.../jacoco.xml -Dsonar.scm.revision=3a3da35` → `ANALYSIS SUCCESSFUL`, `SCM revision ID '3a3da35'`. MCP `sonarqube`: `duplicated_lines_density` 1.0 % (310 líneas, 15 bloques; `search_duplicated_files` no incluye `IberdrolaBillParser.java`), `new_duplicated_lines_density` 0.41 %, `security_hotspots` 0, `complexity` 3781 / `cognitive_complexity` 2470 (informativo). Observación: el Quality Gate figura `ERROR` solo por `new_violations`=10 (4 bugs y 1 vulnerabilidad `java:S3330` en `SecurityConfiguration.java:121`), todos en ficheros fuera del diff de HIST-042 (`AqualiaBillParser.java` x7, `InvoicePdfTextSupport.java` x1, `ProcessorPasswordTest.java` x1, `SecurityConfiguration.java` x1; `new_coverage` y `new_duplicated_lines_density` en OK). En `IberdrolaBillParser.java` los 5 issues previos están `CLOSED` y no hay issues abiertos.
- **Dependencias** (`3a3da35`): `dependency:list` → `/tmp/HIST-042/deps.txt`; `python3 scripts/osv-check.py /tmp/HIST-042/deps.txt` → `CONTROL log4j-core:2.14.1 -> 8 avisos`, `VULNERABILIDADES (ids): 0` (185 coordenadas). Sin cambios en `pom.xml`/`package*.json`.
- **Secretos** (`3a3da35`): `python3 scripts/secret-scan.py --base 6114e0e` → alcance líneas añadidas vs `6114e0e` y árbol; `.env` versionados 0, secretos confirmados 0, a revisar 0, lint 0.
- **Regresión** (`6114e0e` vs `3a3da35`): worktree `.validation-wt` en `6114e0e`, copiado solo `backend/src/test/java/com/apphouse/invoices/domain/service/IberdrolaBillParserTest.java`; `bash ./mvnw -B -ntp -l /tmp/HIST-042/mvn-regression-base.log test -Dtest=IberdrolaBillParserTest#regressionParsesJoinedLabelsHardSpaceAndVatVariant` → `BUILD FAILURE`, `tests: 1 ejecutados, 1 fallos` (`AssertionFailedError: Expecting value to be true but was false` en línea 305). En `3a3da35` pasa (incluido en 1279/0). `git worktree list` solo muestra el repo principal.
- **Criterios de aceptación (HIST-042)**:
  1. `mvn verify` compila y pasa; cobertura ≥ 80 % → `BUILD SUCCESS`, 1279/0, 85.3 % clase (Sonar new 93.5 %).
  2. Etiquetas unidas, espacio duro y detalle sin posiciones fijas → `IberdrolaBillParserTest:287,314,328`, `PdfBoxDocumentReaderTest:75` e `InvoiceProcessingIntegrationTest:292` (variante generada por código); `IberdrolaBillParser.java:113,326-367,489-600`.
  3. `IVA`, `IVA (*)`, `IVA REDUCIDO (*)` y suma de dos líneas → tests `348,363,383,399`; `IberdrolaBillParser.java:96-97,162-170,669-670`.
  4. Periodos partidos con líneas repetidas y ausencia de opcionales → tests `411,455`; `IberdrolaBillParser.java:161-171,489-582`.
  5. Campos obligatorios y `NOT_IBERDROLA_INVOICE` sin datos parciales → tests `262,275,484,497,509,522,535`; `IberdrolaBillParser.java:147-161`; `IberdrolaElectricityBillProcessor.java:61-72` no ingiere si falla.
  6. `ENERGÍA CONSUMIDA` ausente = 0 → test `439`; `IberdrolaBillParser.java:684-708`.
  7. Validación de totales y `INVOICE_TOTALS_MISMATCH` → tests `236,249,399`; `IberdrolaBillParser.java:166-170`.
  8. Motivos, contraseña por filtro, idempotencia, fallo aislado y sin datos sensibles → suite existente 1279/0 y procesador sin cambios (`IberdrolaElectricityBillProcessor.java:58-74`); parser sin logs.
  9. Pruebas de todos los casos y regresión que falla sin arreglo → tests listados y ejecución en worktree base (1/1 fallo) vs HEAD (pasa); fixtures generados por código con `TITULAR ANONIMO DE PRUEBA`, sin PDFs reales commiteados (`git diff --name-status 6114e0e..HEAD` solo `.java`/`.md`).
  10. Sin cambios de modelo/migraciones/frontend/OpenAPI/dependencias/entorno y README actualizado → `git diff --name-status 6114e0e..HEAD` (7 ficheros) y `backend/README.md` (+19/-7).
- **Nota de alcance**: los PDFs de `docs/backlog/*.pdf` y `docs/evidence/*.pdf` aparecen como no versionados (`??`) y no forman parte de los commits de la rama; no se ha leído ningún `.env` ni se han impreso tokens.

## Revisión

- **Reverificación:** `git diff --stat 3a3da35..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (HEAD = `3a3da35`), por lo que lo verificado sigue vigente.
- **Equipo y alcance:** revisión de `docs/backlog/HIST-042.md`, `docs/design/DESIGN-042.md`, `docs/reports/REPORT-042.md`, `IberdrolaBillParser.java`, `InvoicePdfTextSupport.java` (sin cambios), `IberdrolaBillParserTest.java`, `PdfBoxDocumentReaderTest.java`, `InvoiceProcessingIntegrationTest.java` y diffs de `backend/README.md` y `docs/api/error-codes.md` (lectura, sin ejecutar mediciones).
- **Coherencia diseño ↔ código ↔ documentación:** el parser normaliza espacios duros y texto (`normalizeLines`), construye filas (`toRows`) y busca etiquetas por filas/patrones admitiendo etiquetas unidas (`extractPeriodDates`, `extractInvoiceNumber`); exige periodo con inicio y fin válidos, número no vacío, `SUBTOTAL`, línea `INVOICE_TOTAL` con importe y total de cabecera coincidente (`IberdrolaBillParser.java:147-170`); suma todas las líneas `VAT` (`162-170`); reconoce `IVA`, `IVA (*)` e `IVA REDUCIDO (*)` (`96-97,669-670`); mantiene líneas repetidas y omite opcionales ausentes (`489-582`); añade `ENERGY_CONSUMPTION` con importe 0 si falta (`171,684-708`). Sin cambios en `InvoicePdfTextSupport` ni en `AqualiaBillParser`. README y `error-codes.md` describen reglas, variantes, suma de IVA, campos obligatorios y motivos sin cambiar códigos estables.
- **Trazabilidad (gate 13):** `HIST-042` → `DESIGN-042` (`b6d32f4`) → commits `b6c1f50`, `fe45467`, `3a3da35` → código/tests → `REPORT-042`. Cadena completa hasta el REPORT; el eslabón PR queda pendiente de apertura por la persona. Commits: 4 en la rama, formato `tipo: descripción`, sin commits ajenos al origen ni a `main`.
- **Seguridad y datos personales:** commits limitados a 7 ficheros `.java`/`.md` (`git diff --name-status 6114e0e..HEAD`); fixtures generados por código con `TITULAR ANONIMO DE PRUEBA`; los PDFs reales de `docs/evidence`/`docs/backlog` y `utils/` están sin seguimiento y no forman parte de la rama.
- **Hallazgos y riesgos:** 0 hallazgos abiertos (C/A/M/B = 0/0/0/0); sin desviaciones que invaliden G1; RSK-258 y RSK-259 con mitigación y aceptados en G1; sin excepciones a estándares. No se requieren IDs nuevos.
- **PR:** inexistente (`gh pr view` sin PR para la rama). Recomendación técnica: **Aprobado**; el merge queda condicionado a push, apertura de PR con revisor técnico distinto del autor y G2.

---

## Iteración 2 · Bugfix etiquetas de procesador (adenda 2026-12-31)

### Ficha de decisión (G2 · iteración 2)

| | |
|---|---|
| **Qué decides** | Si la iteración 2 de HIST-042 (etiquetas traducidas de procesadores en la pantalla de Filtros de correo) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda. Esta iteración amplió el alcance excluido de HIST-042 (frontend), aprobado en la adenda de `DESIGN-042` (G1) |
| **Recomendación del agente** | **Aprobado** · Resto técnico correcto: 13/13 gates aplicables cumplidos (10 y 12 n.a.), 0 hallazgos abiertos, RSK-260/261 mitigados y aceptados en G1, trazabilidad completa hasta el REPORT; antes del merge queda pendiente que una persona haga push, abra la PR y asigne revisor técnico distinto del autor |
| **Verificado (ver Gates)** | 13 de 13 gates aplicables cumplidos (10 y 12 n.a.) · hallazgos abiertos C/A/M/B = 0/0/0/0 · reverificación en `ee6ce94`: `git diff --stat ee6ce94..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío · sin PR abierta (`gh pr view`: no pull requests found for branch) |
| **Debes mirar tú** | 1. Hacer push de `bugfix/hist-042-processor-labels` y abrir la PR vinculada a `HIST-042`/`DESIGN-042`, sin añadir los PDFs no versionados de `docs/backlog`/`docs/evidence` ni `utils/`. 2. Asignar un revisor técnico distinto del autor (la PR no existe aún). 3. Confirmar que aceptas RSK-260 y RSK-261 (Baja, con mitigación) al dar G2. 4. Tener en cuenta las observaciones no bloqueantes de verify: 2 vulnerabilidades moderadas preexistentes en `glob@14.0.6` vía `@jsverse/transloco` (0 críticas/altas, sin cambios de manifiestos) y Quality Gate de Sonar en `ERROR` solo por una violación preexistente fuera del diff (`typescript:S2068` en `transloco-testing.ts:877`). 5. La ampliación de alcance a frontend está en la adenda de `DESIGN-042`, no en `HIST-042.md` (el origen se mantiene). |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | Persona responsable (G2 iteración 2, no indicó nombre) · 2027-01-01 · distinto de quien generó el cambio: Sí · **Aprobado** (pendientes: push/PR y revisor técnico distinto del autor antes del merge; RSK-260 y RSK-261 confirmados) |

### Metadatos (iteración 2)

Origen: `docs/backlog/HIST-042.md` (alcance ampliado a frontend en la adenda de `docs/design/DESIGN-042.md`) · Loop: Bugfix · Modo: Ligero · PR / rama: sin PR (gh no disponible) / `bugfix/hist-042-processor-labels` · Base: `master` `756769b` (iteración 1 ya fusionada) · DESIGN adenda: `57189a3` · Commits de código/docs: `2c32b37`, `98e05de`, `ee6ce94` · Commit verificado: `ee6ce94` · Iteraciones: dev 1, verify 1 (global dev 2, verify 2), devops 0 (no aplica).

### Gates (iteración 2)

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | Frontend: `npm run verify` → `npm run lint`, `api:check` OK, `ng test --configuration ci` ✅ y `ng build --configuration production` ✅ (solo warning de presupuesto de bundle preexistente: 563.73 kB > 500 kB). Backend sin cambios: se conserva evidencia de it.1 (`3a3da35`, `mvn verify` BUILD SUCCESS) | ee6ce94 |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | Frontend `npm run verify` → `Test Files 85 passed (85)`, `Tests 871 passed (871)` (0 fallidas). Backend sin cambios: 1279/0 en it.1 | ee6ce94 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | Vitest/V8 (`lcov`): líneas ejecutables nuevas/modificadas 13/13 = 100 % (umbral ≥80 %); global líneas 97.94 % (7018/7165), statements 98.05 %, branches 94.08 %, functions 97.79 %. Sonar `new_coverage` 96.4 %, `new_line_coverage` 97.7 % | ee6ce94 |
| 4 | Duplicación | ✅ | SonarQube (`app-house-lite-frontend`, análisis `ANALYSIS SUCCESSFUL`): `duplicated_lines_density` 1.1 % (237 líneas, 23 bloques) y `new_duplicated_lines_density` 0.4115 %, ambos ≤5 %; `security_hotspots` 0. Quality Gate `ERROR` solo por `new_violations`=1 (`typescript:S2068` en `src/testing/transloco-testing.ts:877`, línea preexistente fuera del diff; el `S6268` de `app-icons.service.ts:42` es previo) | ee6ce94 |
| 5 | Criterios de aceptación | ✅ | Todos los de la adenda con evidencia de test/e2e/código; detalle abajo | ee6ce94 |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base 756769b`: 0 ficheros de entorno versionados, 0 secretos confirmados, 0 claves a revisar, 0 lint; Sonar `security_hotspots` 0; sin secretos en el diff | ee6ce94 |
| 7 | Vulnerabilidades críticas | ✅ | `python3 scripts/osv-check-npm.py`: 764 paquetes, control log4j-core 2.14.1 → 8 avisos; 4 avisos en `glob@14.0.6` (severidad moderada, vía `@jsverse/transloco`); `npm audit --omit=dev --audit-level=high`: 2 moderadas, 0 críticas/altas. Sin cambios en `package.json`/`package-lock.json` ni `pom.xml`; backend it.1: 185 coordenadas Maven, 0 vulnerabilidades | ee6ce94 |
| 8 | Seguridad de código | ✅ | Lectura del diff: `mailFilterProcessorKey` (`mail-filter.ts:628-637`) normaliza y valida contra lista cerrada; `processorLabel` en página (`mail-filters-page.component.ts:767-773`) y diálogo (`mail-filter-form-dialog.component.ts:1023-1027`) usan `TranslocoService` con fallback al código crudo y escapado de Angular; `[value]="processor"` conserva el código de API; sin logs ni datos sensibles añadidos; errores centralizados sin cambios | ee6ce94 |
| 9 | Regresión (Bugfix) | ✅ | Worktree en base `756769b` con solo `mail-filters-page.component.spec.ts` copiado: `npx ng test --configuration ci --include=...` → 2 fallos (`translates known processor labels in the table...` y `...in cards...`, `AssertionError` esperaba etiqueta traducida y recibía `IBERDROLA_ELECTRICITY_BILL`); en HEAD ambos pasan dentro de 871/871. Worktree retirado (`git worktree list` solo repo principal) | 756769b vs ee6ce94 |
| 10 | Tests intactos (Refactor) | n.a. | Loop Bugfix | — |
| 11 | Documentación | ✅ | `frontend/README.md` (+9/-3) documenta `mailFilters.processors.<CODE>`, códigos conocidos `es`/`en`, fallback al código crudo y a `mailFilters.values.empty`, y que el payload conserva el código; sin cambios de API/OpenAPI (`api:check` OK, `git diff --stat 756769b..HEAD -- backend docs/api` vacío) | ee6ce94 |
| 12 | Operación | n.a. | Sin cambios en config, Docker, scripts, dependencias ni variables de entorno (`git diff --stat 756769b..HEAD -- backend ... frontend/package*.json frontend/Dockerfile frontend/nginx docker-compose.yml scripts` vacío); devops no aplica | — |
| 13 | Trazabilidad | ✅ | `docs/backlog/HIST-042.md` → adenda `docs/design/DESIGN-042.md` (`57189a3`) → commits `2c32b37` (fix), `98e05de` (test), `ee6ce94` (docs), todos con `(HIST-042)` → tests (`mail-filter.spec.ts`, `mail-filters-page.component.spec.ts`, `mail-filter-form-dialog.component.spec.ts`, `translation-catalog.spec.ts`, `e2e/mail-filters.spec.ts`) → `docs/reports/REPORT-042.md` · PR pendiente de persona | ee6ce94 |

### Hallazgos abiertos (iteración 2)

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Ninguno | — |

### Riesgos abiertos y excepciones (iteración 2)

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-260 | Un procesador nuevo sin clave i18n se muestra con su código crudo. | Baja | Fallback explícito al código crudo, cubierto por `mail-filter.spec.ts:500-507` y documentado en README. | G1 adenda (2026-12-31) |
| RSK-261 | Códigos de prueba desconocidos siguen mostrándose como código. | Baja | Comportamiento esperado; pruebas nuevas usan códigos reales y verifican etiqueta traducida. | G1 adenda (2026-12-31) |

Excepciones a estándares (iteración 2): ninguna.

### Desviaciones respecto al DESIGN (iteración 2)

Ninguna. Diff limitado a 13 ficheros: `docs/design/DESIGN-042.md`, `frontend/README.md`, `frontend/e2e/mail-filters.spec.ts`, i18n `es`/`en`, `src/app/core/i18n/translation-catalog.spec.ts`, `src/testing/transloco-testing.ts` y `src/app/features/mail-filters/{mail-filter.ts, mail-filter.spec.ts, mail-filters-page.component.ts, mail-filters-page.component.spec.ts, mail-filter-form-dialog.component.ts, mail-filter-form-dialog.component.spec.ts}`. Sin backend/API/OpenAPI/modelo/migraciones/dependencias/entorno.

### Trazabilidad y PR (iteración 2)

`docs/backlog/HIST-042.md` → `docs/design/DESIGN-042.md` adenda 2026-12-31 (`57189a3`) → commits `2c32b37`, `98e05de`, `ee6ce94` (rama `bugfix/hist-042-processor-labels`, base `756769b`) → código/tests → `docs/reports/REPORT-042.md`. Último eslabón (PR): pendiente de persona; no hay PR abierta/visible (`gh` no disponible) y la rama no está publicada. No se han commiteado PDFs reales ni datos personales: los PDFs de `docs/backlog`/`docs/evidence` y `utils/` siguen sin seguimiento (`??`) y fuera del diff (`git diff --stat 756769b..HEAD -- docs/backlog docs/evidence utils` vacío). No se ha leído ningún fichero de entorno ni impreso tokens.

### Operación (iteración 2)

No aplica: sin cambios en config, Docker, scripts, dependencias ni variables de entorno (verificado con `git diff --stat 756769b..HEAD` sobre esas rutas: vacío).

### Detalle de verificación (iteración 2 · commit ee6ce94)

- **Compilación/pruebas/lint/OpenAPI:** `cd frontend && npm run verify` → `eslint` sin errores; `api:check`: `OK: cliente OpenAPI sincronizado con docs/api/openapi.json (145 ficheros)`; `ng test --configuration ci`: 85 ficheros / 871 tests pasados; `ng build --configuration production`: bundle generado, warning de presupuesto 563.73 kB > 500 kB (preexistente, no es error). Backend no cambia y conserva `mvn verify` de it.1 en `3a3da35`.
- **Cobertura nuevo/modificado (V8, `frontend/coverage/app-house-lite-frontend/lcov.info`):** `mail-filter.ts` líneas nuevas 40 (2), 629 (376), 630 (376), 634 (358), 636 (18) y función `mailFilterProcessorKey` FNDA 376, ramas 358/18; `mail-filters-page.component.ts` líneas 768 (69), 769 (3), 771 (66), 772 (66), ramas 768 3/66 y 772 62/4; `mail-filter-form-dialog.component.ts` plantilla 348 (302), campo 809 (21), método 1024/1025 (302) con FNDA 302. Todas las líneas ejecutables nuevas/modificadas (13/13 = 100 %) y sus ramas cubiertas. Global: 97.94 % líneas, 98.05 % statements, 94.08 % branches, 97.79 % functions.
- **Duplicación / SonarQube:** análisis frontal ejecutado con `sonar-maven-plugin:5.9.0.7382` (`-Dsonar.projectKey=app-house-lite-frontend`, `-Dsonar.working.directory=/tmp/HIST-042/scannerwork-fe`, `lcov.info` de Vitest; log `/tmp/HIST-042/mvn-sonar-fe.log`): `ANALYSIS SUCCESSFUL`, `duplicated_lines_density` 1.1 %, `new_duplicated_lines_density` 0.4115 %, `duplicated_lines` 237, `duplicated_blocks` 23, `security_hotspots` 0, `complexity` 2596 / `cognitive_complexity` 1245 (informativo). Quality Gate `ERROR` por `new_violations`=1: `typescript:S2068` en `src/testing/transloco-testing.ts:877` (línea preexistente no tocada; el diff solo añade 4 líneas en torno a 732) y `typescript:S6268` en `src/app/core/icons/app-icons.service.ts:42` (previo, fuera del diff).
- **Secretos:** `python3 scripts/secret-scan.py --base 756769b` → 0 ficheros de entorno versionados, 0 secretos confirmados, 0 a revisar, 0 lint en líneas añadidas; Sonar `security_hotspots` 0.
- **Dependencias:** `python3 scripts/osv-check-npm.py` → `CONTROL log4j-core:2.14.1 -> 8 avisos`, `glob@14.0.6 -> 4 avisos` (`GHSA-c2rc-mfgr-7g6v`, `GHSA-hp5p-9wvv-f553`, `GHSA-ph72-6qx5-m2gq`, `GHSA-w4g8-mp59-hhc3`); `npm audit --omit=dev --audit-level=high` → 2 vulnerabilidades moderadas (`glob` vía `@jsverse/transloco`), 0 críticas/altas. Manifiestos sin cambios (md5 de `frontend/package.json`, `frontend/package-lock.json` y `backend/pom.xml`; diff vacío).
- **Regresión:** worktree `/tmp/HIST-042/validation-wt` en `756769b` con la copia de `mail-filters-page.component.spec.ts`; `npx ng test --configuration ci --include=src/app/features/mail-filters/mail-filters-page.component.spec.ts` → `Test Files 1 failed (1)`, `Tests 2 failed | 24 passed (26)`: fallan `translates known processor labels in the table and falls back to raw code or empty` (línea 286) y `...in cards...` (línea 313) con `Received: "...IBERDROLA_ELECTRICITY_BILL..."`. En `ee6ce94` esos mismos tests pasan en 871/871. Worktree retirado (`git worktree list` solo `/workspace/app-house-lite`).
- **E2E de interfaz:** `npx playwright test e2e/mail-filters.spec.ts -g "shows translated processor labels" --project=desktop-chromium` → `1 passed (28.1s)`: lista/tarjetas y desplegable muestran `Facturas de electricidad de Iberdrola` sin el código crudo, y el `POST /api/v1/mail-filters` enviado conserva `processorCode: 'IBERDROLA_ELECTRICITY_BILL'`. Servidor de desarrollo detenido al terminar.
- **Criterios de aceptación de la adenda (iteración 2):**
  1. Etiquetas traducidas `es`/`en` para `IBERDROLA_ELECTRICITY_BILL` y `AQUALIA_WATER_BILL` en desplegable y tabla/tarjetas → claves en `frontend/public/i18n/{es,en}/mail-filters.json`, helper `mail-filter.ts:628-637`, `mail-filters-page.component.ts:767-773`, `mail-filter-form-dialog.component.ts:348,1023-1027`; tests `mail-filter.spec.ts:491-507`, `mail-filters-page.component.spec.ts:268-318`, `mail-filter-form-dialog.component.spec.ts:932-985`, `translation-catalog.spec.ts:887`, e2e `mail-filters.spec.ts:807`.
  2. El valor del formulario y el payload conservan el código `processorCode` → `mail-filter-form-dialog.component.spec.ts:974-982` (`processorCode: 'IBERDROLA_ELECTRICITY_BILL'`) y e2e `mail-filters.spec.ts:845-851` (`body.processorCode === 'IBERDROLA_ELECTRICITY_BILL'`).
  3. Fallback al código crudo si el procesador es desconocido y a `mailFilters.values.empty` (`—`) si no hay código → `mail-filter.spec.ts:500-507`, `mail-filters-page.component.spec.ts:281-290,309-318` (filas/tarjetas con `EXAMPLE_LIGHT_INVOICE` y vacío `—`).
  4. Catálogo de traducciones y mock de pruebas actualizados → `translation-catalog.spec.ts:887`, `frontend/src/testing/transloco-testing.ts` (+4).
  5. `npm run verify` en verde y cobertura ≥80 % del código nuevo/modificado → 871/871 tests, 13/13 líneas nuevas/modificadas (100 %).
  6. `frontend/README.md` actualizado y sin cambios de API/OpenAPI/backend/modelo/migraciones/dependencias/entorno → diff de README (+9/-3), `api:check` OK y diff acotado a 13 ficheros frontend/docs.
- **Alcance y datos personales:** verificado que `git diff --stat 756769b..HEAD` no toca `backend/`, `docs/api/`, `docs/adr/`, manifiestos ni despliegue; los PDFs no versionados de `docs/backlog`/`docs/evidence` y `utils/` permanecen como `??` sin entrar en commits; no se ha leído ningún `.env`.

### Revisión (iteración 2)

- **Reverificación:** `git diff --stat ee6ce94..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (HEAD = `ee6ce94`), por lo que lo verificado sigue vigente.
- **Alcance y omisiones:** diff de la rama vs `756769b` limitado a 13 ficheros (`docs/design/DESIGN-042.md`, `frontend/README.md`, 2 i18n, 2 componentes, `mail-filter.ts` y 6 spec/e2e/soporte de test); sin tocar `backend/`, `docs/api/`, `docs/adr/`, `docs/backlog/`, `docs/evidence/`, `utils/`, manifiestos ni despliegue (`git diff --stat 756769b..HEAD` sobre esas rutas vacío). `devops` se omitió correctamente: no cambian config, Docker, scripts, dependencias ni variables de entorno.
- **Coherencia diseño ↔ código ↔ documentación:** el helper `mailFilterProcessorKey` (`mail-filter.ts:628-637`) normaliza espacios y valida contra la lista cerrada `MAIL_FILTER_PROCESSOR_CODES` (`IBERDROLA_ELECTRICITY_BILL`, `AQUALIA_WATER_BILL`), devolviendo `null` para desconocidos/vacíos; la página (`mail-filters-page.component.ts:767-773`) traduce códigos conocidos, cae al código crudo si es desconocido y a `mailFilters.values.empty` (`—`) si está vacío; el diálogo (`mail-filter-form-dialog.component.ts:348,1023-1027`) pinta la etiqueta traducida en `mat-option` conservando `[value]="processor"` y el payload con el código de API. Claves `mailFilters.processors.*` en `es`/`en`, catálogo (`translation-catalog.spec.ts:887`) y mock (`transloco-testing.ts:735-738`) alineados; `frontend/README.md` (+9/-3) describe claves, fallback, valor vacío y que el payload conserva el código. Sin cambios en API/OpenAPI (`api:check` OK).
- **Trazabilidad (gate 13):** `HIST-042` → adenda `DESIGN-042` (`57189a3`, G1 aprobado) → commits `2c32b37` (fix), `98e05de` (test), `ee6ce94` (docs), todos `tipo: descripción` con `(HIST-042)` y ajenos a `main` → tests (`mail-filter.spec.ts`, `mail-filters-page.component.spec.ts`, `mail-filter-form-dialog.component.spec.ts`, `translation-catalog.spec.ts`, `e2e/mail-filters.spec.ts`) → `REPORT-042`. El eslabón PR queda pendiente de persona.
- **Seguridad y datos personales:** sin logs ni datos sensibles nuevos; sin secretos (`secret-scan` y hotspots 0); los PDFs reales de `docs/backlog`/`docs/evidence` y `utils/` siguen sin seguimiento (`??`) y fuera del diff; ningún PDF ni dato personal commiteado.
- **Hallazgos y riesgos:** 0 hallazgos abiertos (C/A/M/B = 0/0/0/0); sin desviaciones que invaliden G1; RSK-260/RSK-261 (Baja, con mitigación) a confirmar en G2; sin excepciones a estándares. No se requieren IDs nuevos.
- **PR:** inexistente (`gh pr view bugfix/hist-042-processor-labels`: "no pull requests found for branch"). La rama no está publicada; falta push, apertura de PR con revisor técnico distinto del autor y G2. La iteración 1 ya se fusionó, por lo que esta PR solo cubre la iteración 2.
- **Recomendación técnica:** **Aprobado** (sin observaciones bloqueantes; condiciones de merge: push/PR, revisión humana y G2).

## Historial

- it.1 (2026-12-31): verificación completa; 11/11 gates aplicables ✅ (10 y 12 n.a.), sin hallazgos abiertos; RESULTADO OK.
- it.1 review (2026-12-31): revisión completa; reverificación OK en `3a3da35`, sin hallazgos abiertos, trazabilidad correcta hasta REPORT; PR pendiente de persona; recomendación **Aprobado**.
- it.2 (2027-01-01): verificación completa de la iteración 2 (etiquetas de procesador, frontend); 13/13 gates aplicables ✅ (10 y 12 n.a.), 871/871 tests frontend, cobertura 100 % en líneas nuevas/modificadas, duplicación 1.1 % (nuevo 0.4115 %), regresión confirmada en `756769b`, sin hallazgos abiertos; RESULTADO OK.
- it.2 review (2027-01-01): revisión de la iteración 2; reverificación OK en `ee6ce94`, alcance acotado a frontend `mail-filters`/i18n/tests/README/DESIGN, sin Crítico/Alto abiertos, sin desviaciones no documentadas, trazabilidad correcta hasta REPORT y sin PDFs/datos personales commiteados; PR pendiente de persona; recomendación **Aprobado**.
