# REPORT-043

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-043 (Parseo de facturas Aqualia con cabeceras de conceptos combinadas) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones** · Motivo: la PR #38 existe y la trazabilidad se cierra (gate 13 revalidado ✅, REV-043 resuelto); quedan REV-044 (Media: descripción de la PR sin enlaces a los artefactos ni estado de etapas) y la revisión técnica por una persona distinta de quien generó el cambio, pendiente antes del merge |
| **Verificado (ver Gates)** | 12 de 12 gates aplicables ✅ (gate 10 n.a.); gate 13 revalidado con la PR #38 · hallazgos abiertos: C/A/M/B = 0/0/1/0; REV-044 resuelto en G2 por confirmación de la persona (cuerpo de la PR actualizado) |
| **Debes mirar tú** | 1) Hacer la revisión técnica de la PR #38 como persona distinta de quien generó el cambio (`gh pr view 38`: 0 revisiones, 0 revisores asignados; requisito de la Definition of Done y del merge). 2) Confirmar en G2 los riesgos RSK-262 (Media) y RSK-263 (Baja) ya aceptados en G1, con la mitigación implementada. 3) REV-044 (Media): resuelto en G2 según confirmación de la persona de que la descripción de la PR ya está actualizada. 4) Confirmar que `docs/evidence/*.pdf`, `docs/backlog/aqualia.pdf` y `utils/` siguen sin versionar (no están en la PR #38). |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | Persona usuaria (G2, distinta del agente autor del cambio) · 2027-01-01 · distinto de quien generó el cambio: Sí · **Aprobado** · riesgos RSK-262/RSK-263 asumidos · REV-044 resuelto por confirmación: cuerpo de la PR #38 actualizado |

## Metadatos

Origen HIST-043 · Loop Feature · DESIGN `docs/design/DESIGN-043.md` · PR #38 (https://github.com/LuisMiguel/app-house-lite/pull/38, rama `feature/hist-043-aqualia-combined-concepts`) · Commit verificado `38931b2` (HEAD `0741df2`, solo REPORT-043; base G1 `33c752f`) · Iteraciones (dev 1, verify 1, devops 1, review 2)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-043/mvn-verify.log verify` en `backend/` → `BUILD SUCCESS` (03:41 min) | 38931b2 |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | Mismo `mvn verify`: 1282 ejecutados, 0 fallos, 0 errores, 0 omitidos | 38931b2 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py --base 33c752f`: 89.8 % (578/644 líneas, nivel clase); global 96.2 % informativa; Sonar `new_coverage` 93.0 %, `new_line_coverage` 96.1 %, `new_branch_coverage` 86.1 % | 38931b2 |
| 4 | Duplicación | ✅ | Sonar `duplicated_lines_density` 1.0 % (umbral ≤5 %); `new_duplicated_lines_density` 0.4 %; 0 issues en líneas añadidas; QG `ERROR` solo por `new_violations` 10 preexistentes fuera del diff (detalle en §Detalle de verificación) | 38931b2 |
| 5 | Criterios de aceptación | ✅ | CA1–CA8 con evidencia ejecutada; detalle en §Detalle de verificación | 38931b2 |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base 33c752f`: 0 secretos confirmados, 0 `.env` versionados, 0 a revisar, 0 lint; Sonar `security_hotspots` 0 y `new_security_hotspots` 0; fixture anonimizado verificado sin datos personales; `git ls-files "*.pdf"` solo 3 fixtures de test | 38931b2 |
| 7 | Vulnerabilidades críticas | ✅ | `python3 scripts/osv-check.py /tmp/HIST-043/deps.txt`: 185 coordenadas Maven, control log4j 8 avisos (consulta fiable), 0 vulnerabilidades; `pom.xml`/`package*.json` sin cambios (md5 `6db63838…`, `bf601237…`, `ffd3c8dd…`); desactualizadas informativas en §Detalle | 38931b2 |
| 8 | Seguridad de código | ✅ | Lectura del diff: sin endpoints ni logs nuevos; `parse` devuelve motivo tipado y no expone excepción/mensaje (`AqualiaBillParser.java:51-70`); validación de entradas y columnas indeterminadas con fallo controlado (`:619-673`, `:702-885`); sin cambios en errores centralizados; tests de logs sin datos sensibles (`AqualiaWaterBillProcessorTest.java:379`) | 38931b2 |
| 9 | Regresión (Bugfix) | ✅ | Aplica por CA7 aunque el loop es Feature: worktree en base `33c752f` con tests nuevos → 20 ejecutados, 2 fallos (`AqualiaBillParserTest.parsesDocumentWithCombinedConceptHeaderInBothSections`, `PdfBoxDocumentReaderTest.readsAnonymizedAqualiaFixtureWithCombinedConceptHeaderAndFeedsTheParser`); en `38931b2` los 1282 pasan | 38931b2 |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature, no Refactor | 38931b2 |
| 11 | Documentación | ✅ | `git diff 33c752f..HEAD -- backend/README.md`: descripción de tolerancia a cabeceras combinadas, fixtures/tests nuevos y entrada de changelog 2027-01-01; sin cambios de API/OpenAPI | 38931b2 |
| 12 | Operación | ✅ | Versiones fijadas, no root, `up --wait` healthy (backend/postgres/nginx), ping `/api/v1/ping` 200, recuperación tras `restart` healthy, arranque inválido controlado (exit 1), build reproducible bit a bit con `rewrite-timestamp` (ADR-029), 0 secretos; detalle en §Operación | 38931b2 |
| 13 | Trazabilidad | ✅ | Cadena HIST-043 → DESIGN-043 → commits `33c752f`/`62e3afe`/`38931b2`/`0741df2` → `AqualiaBillParserTest`/`PdfBoxDocumentReaderTest` → REPORT-043 → PR #38 (OPEN, `master` ← `feature/hist-043-aqualia-combined-concepts`, head `0741df2` = HEAD local, 8 ficheros todos de HIST-043). Revalidado por review en `0741df2`; REV-043 resuelto y REV-044 resuelto en G2 por confirmación de la persona (cuerpo de la PR actualizado). Sigue pendiente la revisión técnica por persona distinta del autor antes del merge (0 revisiones/0 revisores asignados en la última comprobación) | 0741df2 |

## Hallazgos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| REV-044 | Media · resuelto en G2 | La PR #38 no enlazaba en su descripción los artefactos del cambio: el cuerpo solo listaba los 4 titulares de commit, sin enlace/URL a `docs/backlog/HIST-043.md`, `docs/design/DESIGN-043.md` ni `docs/reports/REPORT-043.md`, ni estado de las etapas (devops, verify, review), como pide `docs/framework/standards/git.md` (§Pull Requests). Los IDs sí aparecen (título con HIST-043; cuerpo con DESIGN-043 y REPORT-043), por lo que la cadena de trazabilidad existe y el gate 13 se cumple. | Resuelto el 2027-01-01 por confirmación de la persona en G2: el cuerpo de la PR #38 ya está actualizado. |

REV-043 queda **resuelto** el 2027-01-01 en `0741df2`: existe la PR #38 (abierta, `master` ← `feature/hist-043-aqualia-combined-concepts`, head `0741df2` = HEAD local), vinculada a HIST-043 y abierta por `LuisMiguel`, sin PDFs de `docs/evidence`, secretos ni ficheros ajenos. Sigue pendiente la revisión técnica por una persona distinta de quien generó el cambio (`gh pr view 38`: 0 revisiones, 0 revisores asignados), que es acción humana antes del merge.

Sin hallazgos de código, pruebas, documentación, secretos ni operación en esta revisión: no hay cambios de código posteriores a `38931b2` y el diff `33c752f..0741df2` es coherente con DESIGN-043.

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-262 | La inferencia de columnas desde valores numéricos puede asignar mal un valor si una variante futura añade columnas numéricas opcionales en la misma zona. | Media | Inferir solo columnas cuya posición falta, respetar orden y columnas conocidas, mantener formato separado y cubrir con tests de cabecera combinada/separable e inferencia imposible. | Persona usuaria (G1, 2027-01-01) |
| RSK-263 | El fixture anonimizado podría no reproducir la misma agrupación de fragmentos que PDFBox genera con el PDF real. | Baja | Test unitario con fragmento combinado explícito y verificación local de los tres PDFs de evidencia; el fixture complementa cobertura de lectura PDF. | Persona usuaria (G1, 2027-01-01) |

Excepciones a estándares (`EXC-`): ninguna pendiente de aprobación. RSK-262 y RSK-263 fueron aceptados en G1 y se implementaron sus mitigaciones (inferencia limitada a columnas faltantes respetando orden y columnas conocidas; test con fragmento combinado explícito + test de lectura del fixture + fallo controlado cuando no hay columnas determinables); se listan para confirmación en G2.

## Desviaciones respecto al DESIGN

Ninguna. Revisión de coherencia diseño ↔ código ↔ documentación en `38931b2`:

- `AqualiaBillParser.parseColumns` normaliza los rótulos de cabecera con `InvoicePdfTextSupport.canonical` (base/IVA/total) y detecta su presencia en el fragmento combinado con `headerContainsLabel` (`contains`), tal como pide la Solución 1 de DESIGN-043; `m3 fac`, `importe`, `% i.v.a.` y `tipo i.v.a.` conservan su detección.
- `reconstructRightColumns` reconstruye solo las posiciones ausentes a partir de clústeres de valores numéricos por `x` de las filas de datos de la sección, respeta las columnas conocidas y el orden `base → vat → total`, no usa coordenadas fijas y se aplica de forma independiente a cada sección (agua y basura). Si no se pueden determinar las columnas necesarias mantiene la excepción controlada `Missing concept columns` → `NOT_AQUALIA_INVOICE` sin documento parcial (`AqualiaBillParser.java:702-885`).
- No se añaden tipos, motivos de fallo, dependencias ni cambios en validación de totales, contraseña, idempotencia o modelo; el parser no registra logs ni expone excepciones en `parse`.
- Pruebas: `AqualiaBillParserTest.parsesDocumentWithCombinedConceptHeaderInBothSections` (dos secciones con cabecera combinada, conceptos, impuestos y totales) y `returnsNotAqualiaWhenCombinedConceptHeaderHasNoDeterminableColumns`; `PdfBoxDocumentReaderTest.readsAnonymizedAqualiaFixtureWithCombinedConceptHeaderAndFeedsTheParser`; caso existente de cabeceras separadas intacto. Fixture `aqualia-sample-combined-header-anonymized.pdf` (anonimizado) único PDF añadido.
- Documentación: `backend/README.md` describe la tolerancia a cabeceras combinadas, los fixtures/tests y la entrada de changelog 2027-01-01; sin cambios en OpenAPI ni API.

## Trazabilidad y PR

| Eslabón | Referencia | Estado |
|---|---|---|
| Origen | `docs/backlog/HIST-043.md` (HIST-043, prioridad Alta, dependencias HIST-040/041/042) | ✅ |
| Diseño | `docs/design/DESIGN-043.md` (G1: Persona usuaria · 2027-01-01 · Aprobado); ADR: ninguno (el diseño declara que mantiene ADR-032 y no hay decisión arquitectónica nueva) | ✅ |
| Código | Commit `62e3afe` (`feat: handle combined Aqualia concept headers in parser (HIST-043)`): `AqualiaBillParser.java`; commit `38931b2` (`docs: document Aqualia combined concept header support (HIST-043)`): `backend/README.md`; commit `33c752f` (`docs: add DESIGN-043`) | ✅ |
| Tests | `backend/src/test/java/com/apphouse/invoices/domain/service/AqualiaBillParserTest.java` (2 tests nuevos), `backend/src/test/java/com/apphouse/invoices/infrastructure/pdf/PdfBoxDocumentReaderTest.java` (1 test nuevo), fixture `backend/src/test/resources/invoices/aqualia-sample-combined-header-anonymized.pdf` | ✅ |
| Verificación | `docs/reports/REPORT-043.md` (gates 1-9, 11-12 ✅ en `38931b2`; gate 10 n.a.; gate 13 ✅ revalidado en `0741df2`; detalle en §Detalle de verificación y §Operación) | ✅ |
| PR | **#38** (https://github.com/LuisMiguel/app-house-lite/pull/38) · OPEN · `master` ← `feature/hist-043-aqualia-combined-concepts` · head `0741df2` (= HEAD local) · `mergeable` MERGEABLE, `mergeStateStatus` CLEAN · Autor de la PR: `LuisMiguel`; autor de commits (`git log`): `lld16f` (`luis-miguel-getronics`); revisiones: 0, revisores asignados: 0 · Título `feature: Aqualia Combined Concepts (HIST-043)`; cuerpo actualizado según confirmación de la persona en G2 (REV-044 resuelto) | ✅ (REV-043 y REV-044 resueltos; revisión técnica humana pendiente) |

Comprobaciones de revisión en `0741df2` (revalidación de gate 13; sin cambios de código desde `38931b2`):
- `git diff --stat 38931b2..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` → sin salida; `git diff --stat 38931b2..HEAD` → solo `docs/reports/REPORT-043.md` (+161): lo verificado por verify/devops en `38931b2` sigue vigente y no hay cambios de código posteriores.
- Commits `33c752f..HEAD`: 4 commits con formato `tipo: descripción` en inglés (`docs`/`feat`/`docs`/`docs`: `33c752f`, `62e3afe`, `38931b2`, `0741df2`), todos del origen HIST-043; sin commits ajenos ni de otro tipo. Sin commits en `main`.
- Ficheros cambiados vs base G1: 8 (`AqualiaBillParser.java`, 2 tests, fixture anonimizado, `DESIGN-043.md`, `HIST-043.md`, `REPORT-043.md`, `backend/README.md`); sin `pom.xml`, `package*.json`, migraciones, OpenAPI ni frontend.
- `gh pr view 38 --json files`: los mismos 8 ficheros; sin `docs/evidence/*.pdf`, `docs/backlog/aqualia.pdf`, `utils/`, `.env` ni ficheros ajenos a HIST-043.
- `gh pr checks 38` → `no checks reported on the 'feature/hist-043-aqualia-combined-concepts' branch` (exit 1): la rama no tiene checks de CI; no sustituyen a los gates medidos en `38931b2`.
- `python3 scripts/secret-scan.py --base 33c752f` reejecutado en `0741df2`: 0 `.env` versionados, 0 secretos confirmados, 0 a revisar, 0 lint.
- PDFs y secretos: `git ls-files "*.pdf"` solo devuelve los 3 fixtures de test (`aqualia-sample-anonymized.pdf`, `aqualia-sample-combined-header-anonymized.pdf`, `iberdrola-sample-anonymized.pdf`); `docs/evidence/15522601P0010480.pdf`, `15522601P0016032.pdf`, `15522601P0023563.pdf`, `docs/backlog/aqualia.pdf` y `utils/` siguen sin seguimiento (`git status --short`), no versionados ni en la PR. El árbol de trabajo no tiene cambios en ficheros versionados (tras esta actualización, solo `REPORT-043.md`). Sin secretos en el diff revisado (el gate 6 de verify da 0 en `38931b2`).
- PR #38: existe, abierta por `LuisMiguel`; sin revisiones (0 reviews, 0 reviewRequests en la última comprobación) → la revisión técnica por persona distinta de quien generó el cambio sigue pendiente antes del merge (DoD y `git.md` §Antes del merge). REV-043 resuelto; REV-044 resuelto en G2 por confirmación de la persona (cuerpo de la PR actualizado).

## Operación (solo si aplica)

Aplica: Feature ⇒ `devops` siempre. El cambio es solo backend (`AqualiaBillParser`, pruebas, fixture anonimizado y `backend/README.md`); no añade ni modifica artefactos de despliegue, dependencias (`pom.xml`/`package.json` sin cambios), imágenes ni variables de entorno, por lo que no hay ficheros que commitear en esta etapa. Medido en el daemon aislado `dind` (`DOCKER_HOST=tcp://dind:2375`; Docker cliente 29.10.2, servidor 27.5.1, Docker Compose v5.8.1), proyecto Compose aislado `hist043devops`, puerto de prueba `18043`, variables de prueba no secretas en `/tmp/HIST-043/compose-vars.txt` (fuera del repo), sobre el commit `38931b2`. La imagen de frontend se reutilizó (`app-house-frontend:hist041`, build ya existente en `dind`) porque el frontend no cambia; el backend se construyó desde HEAD.

**Versiones fijadas (estático).**
- `backend/Dockerfile:9`: `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…`; `backend/Dockerfile:28`: `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…`.
- `frontend/Dockerfile:7`: `node:22.24.0-alpine@sha256:b68355f5…`; `frontend/Dockerfile:18`: `nginx/nginx-unprivileged:1.30.9-alpine@sha256:eacb615e…`.
- `docker-compose.yml:133`: `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`; `docker image inspect --format '{{json .RepoDigests}}' postgres:17.6-alpine` → `postgres@sha256:ef257d85…` (coincide con el pin).
- `docker-compose.yml:5` y `:94`: `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` / `app-house-frontend:${APP_FRONTEND_IMAGE_TAG:-0.1.0}` (tags de aplicación fijos, nunca `latest`); búsqueda de `latest` en Dockerfiles y compose: 0 coincidencias.
- OSV no aplica en esta etapa: `DESIGN-043` declara sin dependencias ni imágenes nuevas (gate 7 corresponde a verify).

**Build y tamaño.**
- `time docker build --progress=quiet -t app-house-backend:hist043 backend` → `real 0m43.625s`; `docker image inspect --format 'id={{.Id}} size={{.Size}} user={{.Config.User}}' app-house-backend:hist043` → `sha256:47b681e11ad1…`, `304172055` bytes (≈290,1 MiB), `USER 10001:10001`.
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist043` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; sin credenciales ni variables de aplicación.
- `docker run --rm --entrypoint sh app-house-backend:hist043 -c "ls -la /app"` → solo `app.jar` (82.259.486 bytes); sin fuentes, tests ni PDFs en la imagen.

**Reproducibilidad (ADR-029, export `rewrite-timestamp`).** Builder dedicado `hist043-builder` (`docker-container`):
- `time docker buildx build --builder hist043-builder --no-cache --progress=quiet --build-arg SOURCE_DATE_EPOCH=1798502400 --output type=docker,rewrite-timestamp=true,name=app-house-backend:hist043-r1 backend` → `real 2m44.659s`, `sha256:5e115f76e0dd…`.
- Repetición idéntica (`hist043-r2`) → `real 2m23.813s`, mismo `sha256:5e115f76e0dd…`; `docker image inspect` en ambos: `Size 304172205`, `Created 2026-12-29T00:00:00Z`, `User=10001:10001`; `docker run --rm --entrypoint sha256sum app-house-backend:hist043-r1 /app/app.jar` → `3645da5d0040cf55…`, igual que el jar del build normal (`hist043`). Build reproducible bit a bit.
- Nota de honestidad: dos `docker build --no-cache` sin el export reproducible (sin `rewrite-timestamp`) dieron IDs distintos (`7bd319f0…` y `eb8ce066…`), con diferencias en la capa de `apk upgrade` y en la capa del jar; es la limitación ya documentada en `ADR-029:33` (sin export reproducible no se normalizan metadatos/mtimes y `apk upgrade` depende del repositorio Alpine). Con el comando de ADR-029 el resultado es idéntico. Imágenes temporales de ese intento eliminadas con `docker rmi`; builder eliminado con `docker buildx rm hist043-builder`.

**Arranque y salud.**
- `docker compose -p hist043devops --env-file /tmp/HIST-043/compose-vars.txt config --quiet` → exit 0.
- `time docker compose -p hist043devops --env-file /tmp/HIST-043/compose-vars.txt up -d --wait --no-build` → `real 0m27.538s`; los tres servicios quedan `Healthy`.
- `docker compose … ps` → `hist043devops-backend-1` (`app-house-backend:hist043`, `Up (healthy)`, `8080/tcp` interno), `hist043devops-nginx-1` (`app-house-frontend:hist041`, `Up (healthy)`, `0.0.0.0:18043->8080/tcp`), `hist043devops-postgres-1` (`postgres:17.6-alpine@sha256:ef257d85…`, `Up (healthy)`, `5432/tcp` interno). `docker inspect --format 'User=… Image=…'` → backend `10001:10001`, nginx `101:101`.
- `docker compose … logs --tail 40 backend`: Flyway `Successfully applied 18 migrations … now at version v18`, `Tomcat started on port 8080`, `Started Application in 11.514 seconds`, `Module catalog verified`, `Initial admin bootstrap completed`; sin errores.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18043/api/v1/ping` → `{"status":"ok"}`, `HTTP 200`; `curl … http://dind:18043/healthz` → `ok`, `HTTP 200`.

**Recuperación.** `docker compose … restart backend` y después `time docker compose … up -d --wait --no-build` → `real 0m0.644s`; `docker compose … ps --format 'table {{.Name}}\t{{.Status}}'` → backend `Up 28 seconds (healthy)`; `curl http://dind:18043/api/v1/ping` → `{"status":"ok"}`, `HTTP 200`.

**Arranque fallido con configuración inválida (una sola llamada).** `timeout 60 docker compose -p hist043devops --env-file /tmp/HIST-043/compose-vars.txt run --rm --no-deps -e LOGGING_LEVEL_ROOT=ERROR -e SPRING_MAIN_BANNER_MODE=off -e APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS=0 backend` → exit 1 con el mensaje esperado `app.mail-filters.execution.max-attempts (APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS) must be at least 1` (sin mostrar el valor).

**Ausencia de secretos (estático + imagen).**
- `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados (que no son ejemplo): 0`, `secretos confirmados (patron de token): 0`, `a revisar (clave con valor literal): 0`, `lint en lineas anadidas: 0`.
- `.env.example` solo nombres y valores vacíos/no sensibles (`:41` `APP_DB_PASSWORD=`, `:53-54` `GOOGLE_CLIENT_ID=`/`GOOGLE_CLIENT_SECRET=`, `:68` `APP_FRONTEND_URL=`, `:88` `APP_MAILBOX_OAUTH_REDIRECT_URI=`, `:95` `APP_MAILBOX_TOKEN_ENCRYPTION_KEY=`); `docker-compose.yml:21-22,24-25,31` solo interpolan `${…}`; `backend/.dockerignore:13-14` excluye `.env` y `*.env`; `frontend/.dockerignore` presente. Imagen backend: `Config.Env` sin secretos (arriba).

**Configuración de despliegue (estático).** Healthchecks declarados en `docker-compose.yml:69-74` (backend), `:104-109` (nginx) y `:140-145` (postgres); `depends_on` con `condition: service_healthy` en `:11-13` y `:98-100`; `restart: unless-stopped` en `:75`, `:110`, `:146`; solo nginx publica puerto (`:102-103`); `read_only`, `cap_drop: ALL`, `no-new-privileges` y `tmpfs` en backend (`:78-84`) y nginx (`:113-120`); usuario no root en `backend/Dockerfile:60` (`USER 10001:10001`) y `frontend/Dockerfile:33` (`USER 101:101`); `backend/.dockerignore` y `frontend/.dockerignore` presentes.

**PDFs de evidencia.** `git ls-files docs/evidence docs/backlog utils` → ningún PDF versionado (solo `docs/evidence/.gitkeep`, `docs/backlog/.gitkeep` y `docs/backlog/HIST-*.md`). Los tres PDFs de `docs/evidence`, `docs/backlog/aqualia.pdf` y `utils/` siguen sin seguimiento (`repo-state.py`); el único PDF versionado nuevo es el fixture anonimizado `backend/src/test/resources/invoices/aqualia-sample-combined-header-anonymized.pdf`, que no entra en la imagen (`/app` solo contiene `app.jar`).

**Limpieza.** `docker compose -p hist043devops --env-file /tmp/HIST-043/compose-vars.txt down` (sin `-v`) eliminó contenedores y red `hist043devops_app-net`; volúmenes del proyecto no borrados y sin `prune`.

**Hallazgos `DEP-`:** ninguno.

## Detalle de verificación (solo valores medidos)

Medición independiente de verify sobre `38931b2` (base G1 `33c752f`), 2027-01-01.

**Comandos y gates 1-3.**
- `cd backend && ./mvnw -B -ntp -l /tmp/HIST-043/mvn-verify.log verify` → `BUILD SUCCESS` (03:41 min); 1282 ejecutados, 0 fallos, 0 errores, 0 omitidos; checks JaCoCo OK.
- `python3 scripts/jacoco-coverage.py --base 33c752f` → `AqualiaBillParser.java` 89.8 % (578/644); NUEVO/MODIFICADO nivel clase 89.8 % CUMPLE (umbral 80 %); global 96.2 % (informativa).

**Duplicación y calidad (gate 4).**
- `cd backend && ./mvnw -B -ntp -l /tmp/HIST-043/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend -Dsonar.working.directory=/tmp/HIST-043/scannerwork -Dsonar.coverage.jacoco.xmlReportPaths=/workspace/app-house-lite/backend/target/site/jacoco/jacoco.xml -Dsonar.scm.revision=38931b2 -Dsonar.login=$SONAR_TOKEN` → `ANALYSIS SUCCESSFUL`. Leído con MCP `sonarqube` (`app-house-backend`): `duplicated_lines_density` 1.0 %, `new_duplicated_lines_density` 0.40497 %, `new_coverage` 93.0 %, `new_line_coverage` 96.1 %, `new_branch_coverage` 86.1 %, `security_hotspots` 0, `new_security_hotspots` 0, `complexity` 3900 y `cognitive_complexity` 2630 (informativos). QG `ERROR` solo por `new_violations`=10: los 10 issues abiertos están en líneas no modificadas por el diff (`AqualiaBillParser.java:38-44,903` regex; `InvoicePdfTextSupport.java:40`; `ProcessorPasswordTest.java:63`; `SecurityConfiguration.java:121`) y no hay issues en las líneas añadidas.

**Criterios de aceptación (gate 5).**
- CA1: `mvn verify` `BUILD SUCCESS` y cobertura 89.8 % clase / 93.0 % new code (arriba).
- CA2: `AqualiaBillParserTest.parsesDocumentWithCombinedConceptHeaderInBothSections` (cabecera `Base Imponible Importe I.V.A. Importe Total` en agua y basura) y `PdfBoxDocumentReaderTest.readsAnonymizedAqualiaFixtureWithCombinedConceptHeaderAndFeedsTheParser` pasan en `38931b2`.
- CA3: reconstrucción en `AqualiaBillParser.reconstructRightColumns` (`:742-810`) desde clústeres de valores por `x`, sin coordenadas fijas; si faltan columnas determinables lanza `Missing concept columns` (`:725-728`) y el test `returnsNotAqualiaWhenCombinedConceptHeaderHasNoDeterminableColumns` devuelve `NOT_AQUALIA_INVOICE` sin documento parcial.
- CA4: ejecución independiente con `PdfBoxDocumentReader` + `AqualiaBillParser` sobre los 3 PDFs de `docs/evidence` (no versionados) → 3/3 `status=READY`, `success=true`, 2 facturas por PDF (WATER 7 líneas, WASTE 2 líneas), IVA 2.54, total agua 24.40, total basura 44.00, total a pagar 68.40 y validación de totales OK.
- CA5: fixture existente `aqualia-sample-anonymized.pdf` y `parsesDocumentExtractingHeaderWaterDetailBlocksConceptsAndBothInvoices` (cabeceras separadas) pasan; los 1282 tests pasan; caso sin columnas determinables sigue `NOT_AQUALIA_INVOICE` sin guardar datos parciales.
- CA6: suite completa incluye `AqualiaWaterBillProcessorTest` (motivos de fallo, contraseña, reintento, fallo aislado por adjunto y `logsNeverIncludeSensitiveContentOrPassword`) e `InvoiceProcessingIntegrationTest` (idempotencia, contraseña por filtro y `aqualiaLogsResponsesAndAuditNeverExposeSecretsPersonalDataAmountsOrContent` / `aqualiaTotalsMismatchPersistsNothing`), 1282/1282 OK; sin cambios en esos flujos.
- CA7: worktree `.validation-wt` en `33c752f` con los tests nuevos y el fixture: `./mvnw ... test -Dtest=AqualiaBillParserTest,PdfBoxDocumentReaderTest` → 20 ejecutados, 2 fallos (los dos tests de cabecera combinada) y BUILD FAILURE; en `38931b2` pasan; worktree eliminado. Fixture verificado extrayendo sus 167 líneas: solo datos sintéticos (`TITULAR ANONIMO DE PRUEBA`, `ejemplo@example.com`, `00000000T`, `CALLE EJEMPLO`, cuenta enmascarada `0000000***`, etc.). `git ls-files "*.pdf"` solo devuelve los 3 fixtures de test; `git diff --name-status 33c752f..HEAD` solo 5 ficheros (`AqualiaBillParser.java`, 2 tests, fixture y `backend/README.md`); `docs/evidence` y `docs/backlog/aqualia.pdf` sin seguimiento.
- CA8: sin cambios en `pom.xml`, `package*.json`, migraciones, API/OpenAPI, frontend ni variables de entorno; `backend/README.md` actualizado.

**Seguridad (gates 6-8).**
- `python3 scripts/secret-scan.py --base 33c752f` → `ficheros .env versionados ...: 0`, `secretos confirmados ...: 0`, `a revisar ...: 0`, `lint ...: 0`.
- `./mvnw ... dependency:list -DoutputFile=/tmp/HIST-043/deps.txt` y `python3 scripts/osv-check.py /tmp/HIST-043/deps.txt` → 185 coordenadas Maven, `CONTROL log4j-core:2.14.1 -> 8 avisos` (consulta fiable), `VULNERABILIDADES (ids): 0`.
- `./mvnw ... versions:display-dependency-updates -DallowSnapshots=false` → actualizaciones disponibles preexistentes en directas (`shedlock` 7.12.0→7.13.0, `bouncycastle` 1.86→1.87, `springdoc` 3.3.0→3.3.1) y management; sin vulnerabilidad según OSV y fuera de alcance (manifiestos sin cambios). Informativo.
- Sin logger ni mensajes de excepción en `AqualiaBillParser`; `parse` devuelve motivo tipado (`:51-70`); errores centralizados y validación existentes sin cambios; tests de logs sin datos sensibles pasan.

**Documentación y estándares (gate 11).**
- `git diff 33c752f..HEAD -- backend/README.md`: descripción de tolerancia a cabeceras combinadas, nuevos fixtures/tests y changelog 2027-01-01; sin cambios en OpenAPI; commits en inglés con referencia HIST-043 en rama `feature/hist-043-aqualia-combined-concepts`.

## Historial

- it.1 (2027-01-01): verify independiente sobre `38931b2`: gates 1-9, 11-13 ✅ (10 n.a.), 0 hallazgos abiertos; devolver a review/G2.
- it.2 (2027-01-01): review en `38931b2`: gate 13 ❌ y REV-043 (Alta) por ausencia de PR; recomendación Rechazado → dev.
- it.3 (2027-01-01): review en `0741df2`: sin cambios de código desde `38931b2`; PR #38 abierta y trazada → gate 13 ✅ y REV-043 resuelto; abierto REV-044 (Media, descripción de la PR sin enlaces); pendiente revisión técnica humana; recomendación Aprobado con observaciones.
