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

## Historial

- it.1 (2026-12-31): verificación completa; 11/11 gates aplicables ✅ (10 y 12 n.a.), sin hallazgos abiertos; RESULTADO OK.
- it.1 review (2026-12-31): revisión completa; reverificación OK en `3a3da35`, sin hallazgos abiertos, trazabilidad correcta hasta REPORT; PR pendiente de persona; recomendación **Aprobado**.
