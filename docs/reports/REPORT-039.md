# REPORT-039

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-039 (adjuntos de correo no detectados durante la sincronización) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado** — revisión OK: sin hallazgos abiertos; 10/10 gates aplicables de verify cumplidos y commit verificado = HEAD (`c8a32b0`); riesgos RSK-243/244/245 mitigados y aceptados en G1. Antes del merge queda, como pendiente de persona, abrir la PR y su revisión técnica por alguien distinto del autor |
| **Verificado (ver Gates)** | 10 de 10 gates aplicables cumplidos · hallazgos abiertos: C/A/M/B = 0/0/0/0 |
| **Debes mirar tú** | 1) Abrir la PR (falta `push`, requiere tu confirmación; `gh` no disponible) y su revisión técnica por una persona distinta del autor. 2) Decidir G2 y ratificar los riesgos RSK-243/244/245 (ya aceptados en G1; no hay excepciones a estándares). 3) Nota informativa: quality gate de Sonar en ERROR por 1 issue preexistente fuera del diff (`java:S3330`, `SecurityConfiguration.java:121`, ya presente en `master` y coherente con el CSRF `XSRF-TOKEN` legible por JS). 4) Hay ficheros sin seguimiento ajenos a la rama en el árbol de trabajo (`docs/backlog/iberdrola.pdf`, `utils/`): no commitearlos |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | **Aprobado** con la PR creada y actualizada (PR #33: https://github.com/LuisMiguel/app-house-lite/pull/33) · Responsable: persona usuaria (decisión G2) · 2026-12-30 · distinto de quien generó el cambio: Sí · riesgos RSK-243/244/245 ratificados |

## Metadatos

Origen: `docs/backlog/HIST-039.md` · Loop: Bugfix (escalado a Completo por cambio de modelo de datos) · DESIGN: `docs/design/DESIGN-039.md` (G1 aprobado) · Rama: `bugfix/HIST-039-deteccion-adjuntos-sync` · PR: #33 abierta y actualizada (https://github.com/LuisMiguel/app-house-lite/pull/33) · Commit verificado: `c8a32b0` (base `54eeb62`) · Iteraciones: dev 2 (tandas 1 y 2), verify 1, devops 0 (no aplica)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-039/mvn-verify.log verify` en `backend/` → BUILD SUCCESS | `c8a32b0` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ 1116 / 0 | `mvn verify` (surefire + failsafe): 1116 ejecutadas, 0 fallos, 0 errores, 0 omitidas | `c8a32b0` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ 95.9 % (global 97.2 %) | `python3 scripts/jacoco-coverage.py --csv backend/target/site/jacoco/jacoco.csv` (nivel clase): 631/658 líneas, umbral 80 % CUMPLE; Sonar `new_coverage` 94.9 % | `c8a32b0` |
| 4 | Duplicación | ✅ 0.50 % new / 1.2 % global | SonarQube `app-house-backend` (MCP): `new_duplicated_lines_density` 0.5047, `duplicated_lines_density` 1.2 (umbral ≤5 %). Nota: quality gate en ERROR por 1 vulnerabilidad preexistente fuera del diff (ver Detalle) | `c8a32b0` |
| 5 | Criterios de aceptación | ✅ CA1–CA10 | Evidencia test/código por criterio en Detalle de verificación | `c8a32b0` |
| 6 | Secretos | ✅ 0 | `python3 scripts/secret-scan.py --base origin/master`: 0 secretos confirmados, 0 `.env` versionados, 0 lint en líneas añadidas; Sonar 0 security hotspots | `c8a32b0` |
| 7 | Vulnerabilidades críticas | ✅ 0 | OSV: `python3 scripts/osv-check.py /tmp/HIST-039/deps.txt` → 179 coordenadas, control log4j 2.14.1 con 8 avisos (consulta fiable), 0 vulnerabilidades; sin cambios en `backend/pom.xml` ni `frontend/package*.json` | `c8a32b0` |
| 8 | Seguridad de código | ✅ | Solo `GET` a Gmail (`GmailMailboxGateway.java:117-148`); logs sin contenido de correo/adjunto (`MailSyncService.java:290-294`, `357-362`); sin cambios de autenticación, endpoints, validación ni manejo centralizado de errores | `c8a32b0` |
| 9 | Regresión (Bugfix) | ✅ | `GmailMailboxGatewayTest#listMessagesRequestsFullFormatSoAttachmentsAreDetectedAsRegression`: falla en worktree base `54eeb62` (`format=metadata` frente a `format=full`, AssertionError) y pasa en `c8a32b0` (`mvn verify`) | `c8a32b0` |
| 10 | Tests intactos (Refactor) | n.a. | Loop Bugfix | — |
| 11 | Documentación | ✅ | `git diff --stat 54eeb62..HEAD -- backend/README.md`: +42/-11; documenta `format=full`, parte raíz `root`, reconciliación y marca `attachments_reconciled_at`, V14, cuota y logs redactados. Sin cambios de OpenAPI/endpoints/frontend | `c8a32b0` |
| 12 | Operación | n.a. | No aplica: sin cambios de config, Docker, scripts, dependencias ni variables de entorno (DESIGN-039) | — |
| 13 | Trazabilidad | n.a. | Etapa review; origen→DESIGN→código→tests→REPORT enlazados; PR #33 abierta y actualizada, revisión técnica pendiente | — |

## Hallazgos abiertos

Ninguno abierto tras `review` (Crítico 0 · Alto 0 · Medio 0 · Bajo 0; sin IDs `REV-` nuevos).

Comprobado por lectura (sin repetir mediciones): coherencia diseño ↔ código ↔ documentación. Coinciden con `DESIGN-039`: migración `V14` (solo columna nullable `attachments_reconciled_at`), `MailSyncState` (`withOutcome` conserva la marca, constructor de 5 argumentos), entidad/mapper de `MailSyncState`, gateway con `format=full` en `listMessages` (sin `metadataHeaders`), mapeo de adjunto raíz con `partId` reservado `root` y resolución en `findPart`, `MailSyncService` con `hasAttachments` derivado de la lista extraída y reconciliación automática única por cuenta (candidatos `has_attachments=false` sin adjuntos, lotes keyset de 100, fallo aislado por mensaje, marca solo si `failedCount==0`, marca previa conservada en `FAILED`), adaptador con inserción idempotente de `part_id` faltantes sin tocar existentes, y `backend/README.md` con detección, reconciliación, cuota y logs redactados. Sin desviaciones.

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-243 | `format=full` consume el triple de cuota de Gmail por mensaje (60 frente a 20). | Media | Requerido por CA2; paginación de 500, fecha de inicio configurable y reconciliación única por cuenta; documentado en README. | Aceptado en G1 y ratificado en G2 (persona usuaria, 2026-12-30) |
| RSK-244 | Si la reconciliación falla parcialmente, los syncs posteriores vuelven a consultar todos los correos sin adjuntos. | Media | Fallo aislado por mensaje, lotes keyset, marca solo al completar todo y contadores en log; se resuelve en el siguiente sync correcto. | Aceptado en G1 y ratificado en G2 (persona usuaria, 2026-12-30) |
| RSK-245 | El `partId` sintético `root` podría colisionar con partIds reales o impedir la descarga de la parte raíz. | Baja | Se reserva `root` explícitamente, `findPart` lo resuelve y hay pruebas de gateway y descarga. | Aceptado en G1 y ratificado en G2 (persona usuaria, 2026-12-30) |

Excepciones a estándares (`EXC-`): ninguna. Los tres riesgos tienen mitigación implementada y verificada; se listan aquí para su ratificación junto con G2.

## Desviaciones respecto al DESIGN

Ninguna.

## Trazabilidad y PR

Gate 13 (trazabilidad) revisado en `review`:

- **Origen**: `docs/backlog/HIST-039.md` (pasos de reproducción, comportamiento esperado, modelo de datos, reparación automática, CA1–CA10).
- **Diseño**: `docs/design/DESIGN-039.md` con ficha G1 aprobada por persona usuaria el 2026-12-30. Escalado a Modo Completo por cambio de modelo de datos; ADR: no aplica. Sin desviaciones registradas.
- **Código**: commits `db74d2a` (persistencia y marca de reconciliación), `3411691` (gateway `format=full`, raíz `root`), `2c6bbe4` (servicio y reconciliación), `c8a32b0` (README) y `0e7000e` (`docs: add DESIGN-039`). Ficheros: `V14__add_mail_sync_state_attachments_reconciled_at.sql`, `MailSyncState`, `MailSyncStateJpaEntity`, `MailSyncStateMapper`, `GmailMailboxGateway`, `MailSyncService`, `MailMessageRepository`, `MailMessagePersistenceAdapter`, `MailMessageJpaEntity`, `MailMessageSpecifications`, `backend/README.md`.
- **Tests**: `GmailMailboxGatewayTest` (regresión `:101`, raíz/anidado), `MailSyncServiceTest` (sincronización, reconciliación, idempotencia, fallo parcial y redacción de logs `:738`), `MailMessagePersistenceIntegrationTest`, `MailSyncStatePersistenceIntegrationTest`, `MailSyncApiIntegrationTest`, `FlywayMigrationsIntegrationTest.v14AddsNullableAttachmentsReconciledAtToMailSyncState`, `MailSyncDomainModelTest`, `MailMatcherTest` (doble de `MailMessageRepository`).
- **Documentación**: `backend/README.md` (`:797-825`, `:847-849`).
- **REPORT**: `docs/reports/REPORT-039.md`.

PR y estado verificado:

- **PR**: #33 abierta y actualizada (https://github.com/LuisMiguel/app-house-lite/pull/33, estado OPEN). **Revisor técnico distinto del autor**: no consta ninguno todavía en las revisiones registradas; debe completarse antes del merge (git.md). La cadena origen → DESIGN → código → tests → REPORT está completa y la PR está creada y actualizada; el merge lo decide la persona tras la revisión técnica.
- **Estado verificado**: HEAD = `c8a32b0` = commit verificado; `git diff --stat c8a32b0..HEAD` vacío. Único cambio sin commit: este REPORT (secciones de `review`). Ficheros sin seguimiento ajenos a la rama (`docs/backlog/iberdrola.pdf`, `utils/`): no forman parte del diff ni deben commitearse.
- **Commits**: los 5 cumplen `tipo: descripción` (docs, feat, fix, fix, docs), en inglés; ninguno ajeno al origen (`0e7000e` referencia `DESIGN-039`). Sin hallazgos de severidad.

## Operación (solo si aplica)

No aplica: el cambio no toca config, Docker, scripts, dependencias ni variables de entorno.

## Detalle de verificación (solo valores medidos)

### Cobertura y duplicación
- JaCoCo (`scripts/jacoco-coverage.py`, clase): `MailSyncService` 92.8 % (245/264), `MailSyncState` 100 % (15/15), `GmailMailboxGateway` 96.0 % (192/200), `MailMessageJpaEntity` 100 % (28/28), `MailMessagePersistenceAdapter` 100 % (73/73), `MailMessageSpecifications` 100 % (47/47), `MailSyncStateJpaEntity` 100 % (16/16), `MailSyncStateMapper` 100 % (15/15), `MailMessageRepository` (interfaz) sin datos JaCoCo. Total nuevo/modificado: **95.9 % (631/658)**; global **97.2 % (7340/7552)**.
- SonarQube `app-house-backend` (escaneo ejecutado con `-Dsonar.working.directory=/tmp/HIST-039/scannerwork`, commit `c8a32b0`): `new_coverage` 94.9 %, `new_duplicated_lines_density` 0.5047 %, `duplicated_lines_density` 1.2 %, 0 bugs, 0 code smells, 0 security hotspots, 1 issue abierto en total.
- Quality gate Sonar: **ERROR** por `new_violations=1` → `java:S3330` (cookie sin `HttpOnly`) en `SecurityConfiguration.java:121`. Es código preexistente fuera del diff de HIST-039 (creado 2026-12-22), ya presente en el análisis de `master` previo, y responde al diseño CSRF documentado en `SecurityConfiguration.java:109-110` (`XSRF-TOKEN` legible por JavaScript). No afecta a los gates de este cambio (duplicación ✅, 0 hotspots, 0 vulnerabilidades críticas introducidas).

### Dependencias
- `./mvnw -B -ntp -l /tmp/HIST-039/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-039/deps.txt` → `scripts/osv-check.py`: 179 coordenadas Maven, control `log4j-core:2.14.1` con 8 avisos, **0 vulnerabilidades**.
- Sin cambios de manifiestos: `git diff --stat 54eeb62..HEAD -- backend/pom.xml frontend/package.json frontend/package-lock.json` vacío. Gate 12 no aplica.

### Criterios de aceptación (CA)
- **CA1** `mvn verify` en `backend/`: BUILD SUCCESS, 1116 tests sin fallos; cobertura 95.9 % nuevo/modificado (JaCoCo, umbral 80 %).
- **CA2** `GmailMailboxGateway.listMessages` consulta cada id con `GET .../messages/{id}?format=full` (`GmailMailboxGateway.java:66-68`, `150-157`) y extrae partes raíz/anidadas con `partId`, `filename`, `mimeType`, `size` y `attachmentId` (`197-238`), sin descargar binarios; pruebas `GmailMailboxGatewayTest` `listMessagesRequestsFullFormatForEachIdAndMapsSummaries` (`:53`), `listMessagesRequestsFullFormatSoAttachmentsAreDetectedAsRegression` (`:101`) y `adapterSourceUsesOnlyReadEndpoints` (`:382`).
- **CA3** `hasAttachments` derivado de la lista extraída y filas `NOT_DOWNLOADED` por adjunto; sin adjuntos → `false` y sin filas (`MailSyncService.java:278-282`, `451-465`); pruebas `MailSyncServiceTest` `firstSyncWithoutStartDateRequestsAllMessagesAndSavesAttachments` (`:146`), `newMessageHasAttachmentsIsDerivedFromExtractedPartsNotPayloadFlag` (`:651`) e integración `MailSyncApiIntegrationTest.manualSyncReturns202PersistsMessagesAndExposesStateListAndDetail` (`:249`, detalle `:384-402`).
- **CA4** Adjunto en la parte raíz detectado con `partId` `root` (o el `partId` real si existe) y resoluble en `findPart` (`GmailMailboxGateway.java:202-207`, `294-301`); pruebas `GmailMailboxGatewayTest` (`:101-152`, `:297`), `MailSyncServiceTest` (`:651`), `MailSyncApiIntegrationTest` (`:251-264`, `:384-386`).
- **CA5** Migración `V14__add_mail_sync_state_attachments_reconciled_at.sql` (`:1-2`) solo añade columna nullable; `FlywayMigrationsIntegrationTest.v14AddsNullableAttachmentsReconciledAtToMailSyncState` (`:489`); `ddl-auto: validate` en `application.yml:11` y pruebas de persistencia/integración en verde.
- **CA6** Reconciliación automática única por cuenta: candidatos `has_attachments=false` sin adjuntos (`MailMessageSpecifications.java:70-88`), actualización e inserción idempotente sin tocar existentes (`MailMessagePersistenceAdapter.java:123-166`), marca solo si no hay fallos y reintento si fallo parcial (`MailSyncService.java:251-253`, `319-377`). Pruebas `MailSyncServiceTest` (`:686`, `:720`, `:738`, `:796`, `:824`, `:857`), `MailMessagePersistenceIntegrationTest` (`:361`, `:393`), `MailSyncApiIntegrationTest` (`:581`, `:650`).
- **CA7** Sin cambios de contrato/endpoints/roles/alcance/marca de agua: `git diff` no incluye controladores, DTOs ni OpenAPI; `MailSyncApiIntegrationTest` `endpointsEnforceSessionRoleScopeAndCsrfPrecedence` (`:183`), `openApiContractDocumentsSyncAndMessageOperationsWithoutInternalIds` (`:530`) y pruebas de marca de agua/reconciliación (`MailSyncServiceTest:686-879`).
- **CA8** Sin cambios en frontend (no hay ficheros frontend en el diff); el detalle muestra adjuntos a partir de `hasAttachments || attachments.length > 0` (`frontend/src/app/features/mailbox/mail-message-detail-dialog.component.ts:454-455`), sin cambios de código.
- **CA9** Cobertura de pruebas: gateway regresión/raíz/anidado, servicio (sincronización, reconciliación, idempotencia, conservación, fallo parcial, logs), persistencia/migración e integración API; regresión verificada en worktree base `54eeb62` (falla) y en rama `c8a32b0` (pasa).
- **CA10** `backend/README.md` documenta detección con `format=full` y parte raíz (`:797-804`), reconciliación y marca (`:805-821`), cuota (`:821-823`) y logs sin contenido (`:847-848`); prueba de redacción de logs `MailSyncServiceTest.reconciliationFailureIsIsolatedLeavesMarkNullAndRetriesNextSync` (`:769-782`); scanner de secretos 0.

### Seguridad de código (gate 8)
- Sin endpoints nuevos ni cambios de autorización; el gateway solo emite `GET` (`GmailMailboxGateway.java:122`) y no registra tokens ni contenido.
- Reconciliación y sincronización registran únicamente `accountId`, `gmailMessageId` y clase de excepción (`MailSyncService.java:290-294`, `357-362`, `370-375`); la prueba de redacción confirma ausencia de asunto, remitente, snippet, nombre de adjunto y cuerpo (`MailSyncServiceTest.java:769-782`).
- Validación de entrada existente intacta; errores centralizados sin cambios; sin datos sensibles en respuestas (el test de detalle verifica ausencia de `gmailMessageId`, `gmailAttachmentId`, `localPath`, `sha256`/`downloadedAt` cuando no aplica: `MailSyncApiIntegrationTest.java:384-403`).

### Comandos ejecutados
- `./mvnw -B -ntp -l /tmp/HIST-039/mvn-verify.log verify` (backend) → BUILD SUCCESS, 1116 tests, 0 fallos, JaCoCo check OK.
- `python3 scripts/jacoco-coverage.py --csv backend/target/site/jacoco/jacoco.csv` → 95.9 % nuevo/modificado, 97.2 % global.
- `./mvnw -B -ntp -l /tmp/HIST-039/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend -Dsonar.working.directory=/tmp/HIST-039/scannerwork -Dsonar.coverage.jacoco.xmlReportPaths=/workspace/app-house-lite/backend/target/site/jacoco/jacoco.xml -Dsonar.junit.reportPaths=/workspace/app-house-lite/backend/target/surefire-reports` → análisis publicado; medidas leídas vía MCP `sonarqube`.
- `python3 scripts/secret-scan.py --base origin/master` → 0 secretos, 0 `.env`, 0 lint.
- `./mvnw -B -ntp -l /tmp/HIST-039/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-039/deps.txt` + `python3 scripts/osv-check.py /tmp/HIST-039/deps.txt` → control 8 avisos, 0 vulnerabilidades.
- Worktree base: `git worktree add .validation-wt 54eeb62`, copia de `GmailMailboxGatewayTest.java`, `./mvnw ... test -Dtest=GmailMailboxGatewayTest#listMessagesRequestsFullFormatSoAttachmentsAreDetectedAsRegression` → BUILD FAILURE (1 test, 1 fallo: `format=metadata`); worktree eliminado con `git worktree remove --force .validation-wt`.

## Historial

- it.1 (2026-12-30): verify OK — 10/10 gates aplicables cumplidos; 1116 tests sin fallos; cobertura 95.9 % nuevo/modificado; duplicación 0.50 % new; 0 secretos; 0 vulnerabilidades OSV; regresión verificada en worktree base; sin hallazgos.
