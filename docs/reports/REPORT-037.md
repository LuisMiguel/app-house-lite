# REPORT-037

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-037 (cuentas de correo: email obligatorio/inmutable y descripción) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Pendiente de verify/review |
| **Verificado (ver Gates)** | Pendiente de verify/review |
| **Debes mirar tú** | Pendiente de verify/review |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen `docs/backlog/HIST-037.md` · Loop Feature · DESIGN `docs/design/DESIGN-037.md` · PR #31 / rama `feature/HIST-037-mail-account-email-description` · Commit verificado `9697614` (operación medida en `c53b209`; ficheros de despliegue sin cambios) · Iteraciones (dev 3, verify 1, devops 1)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | Backend: `./mvnw -B -ntp -l /tmp/HIST-037/mvn-verify.log verify` → BUILD SUCCESS (03:31). Frontend: `npm run verify` → lint OK, `api:check` OK (137 ficheros), `build:prod` OK (warning informativo de presupuesto inicial 562,79 kB > 500 kB) | 9697614 |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | Backend: 1094 ejecutadas, 0 fallos, 0 errores, 0 omitidas. Frontend Vitest: 81 ficheros, 821 tests, 0 fallos. Playwright `npx playwright test e2e/mailbox.spec.ts`: 28 pasadas (14 `desktop-chromium` + 14 `mobile-chromium`), 0 fallos (1,1 min) | 9697614 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py --base 21a8dc2`: 98,5 % (667/677 líneas, nivel clase), umbral 80 % CUMPLE; global 97,2 % (7224/7431, informativa). Sonar backend `new_coverage` 95,0 % (línea 97,1 %, ramas 89,8 %). Frontend Vitest (líneas de ficheros tocados): `mail-account-form-dialog.component.ts` 93,67 % (163/174), `mail-account-detail-dialog.component.ts` 100 % (111/111), `mail-account.ts` 100 % (54/54), `mailbox-api.service.ts` 100 % (56/56); Sonar frontend `new_coverage` 96,1 % (línea 97,5 %, ramas 93,8 %) | 9697614 |
| 4 | Duplicación | ✅ | SonarQube (MCP `sonarqube`; escaneo con `-Dsonar.working.directory=/tmp/HIST-037/scannerwork-backend` y `.../scannerwork-frontend`): backend `duplicated_lines_density` 1,2 % (`new_duplicated_lines_density` 0,5142 %), frontend 1,1 % (`new_duplicated_lines_density` 0,42407 %); ambos ≤ 5 %. QG backend `ERROR` solo por `new_violations`=7, todos preexistentes (creados 22-26 dic) y fuera del diff (`MailAttachmentDownloadService.java:574`, `MailAttachment.java:6`, `MailboxSettings.java:19`, `HttpSessionOAuthStateStore.java:62,86`, `SecurityConfiguration.java:120,121`); `new_coverage` y `new_duplicated_lines_density` en `OK`. QG frontend `OK` (`new_violations` 0; 1 issue preexistente `typescript:S6268` en `app-icons.service.ts:40`, fuera del diff). 0 issues nuevos en código de la historia | 9697614 |
| 5 | Criterios de aceptación | ✅ | CA1–CA13 con evidencia de tests, ejecución y código (tabla en **Detalle de verificación**) | 9697614 |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base origin/master` (merge-base 21a8dc2): 0 secretos confirmados, 0 `.env` versionados, 0 «a revisar», 0 lint en líneas añadidas. Sonar security hotspots: 0 backend y 0 frontend. Ficheros de despliegue sin cambios (`git diff --stat 21a8dc2..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore frontend/Dockerfile frontend/.dockerignore .env.example .github` vacío). Configuración solo por entorno (`application.yml:32-33,79-82`: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` por `${...}`) | 9697614 |
| 7 | Vulnerabilidades críticas | ✅ | Sin cambios de dependencias (`git diff --stat 21a8dc2..HEAD -- backend/pom.xml frontend/package.json frontend/package-lock.json` vacío). OSV `python3 scripts/osv-check.py /tmp/HIST-037/deps.txt`: 179 coordenadas Maven únicas, control `log4j-core:2.14.1` con 8 avisos (consulta fiable), 0 vulnerabilidades. `npm audit --audit-level=critical --json`: 0 vulnerabilidades (0 info/low/moderate/high/critical; 808 dependencias). Informativo: complejidad backend 2815 / cognitiva 1723; frontend 2423 / cognitiva 1168 | 9697614 |
| 8 | Seguridad de código | ✅ | Validación de entrada: `@Valid @RequestBody` en `MailAccountController.java:124,269`, `@Validated` en `:58`, DTOs con `@NotBlank/@Size/@Min` y `@ValidEmail` (`ValidEmailValidator.java:10-13` delega en `MailAccount.isValidEmail`); errores centralizados: `GlobalExceptionHandler.java:158` mapea `ValidEmail` a `PATTERN` y `MailAccountController.translate` (`:383-400`) traduce `MailAccountEmailDuplicatedException` a `409 MAIL_ACCOUNT_EMAIL_DUPLICATED`; sin datos sensibles: `MailAccountResponse.java:9-20` no declara token ni contraseña, `MailAccountOAuthService.java:210-211` solo registra `accountId` y `reason` (sin email ni token), `GoogleOAuthClient` no registra la URL de autorización; auditoría sin email ni token (tests abajo) | 9697614 |
| 9 | Regresión (Bugfix) | n.a. (Feature) | — | — |
| 10 | Tests intactos (Refactor) | n.a. (Feature) | — | — |
| 11 | Documentación | ✅ | `backend/README.md:353,367,652,676-703,718-721,1496-1501,1524,1560-1563` (`email` obligatorio/único/inmutable, `description`, `V13`, `prompt=select_account consent`, `login_hint`, `MAIL_ACCOUNT_EMAIL_MISMATCH`, `409 MAIL_ACCOUNT_EMAIL_DUPLICATED`, RSK-240/242); `frontend/README.md:378-469,1005-1011` (formulario, `emailReadonly`, detalle con descripción, 409); `docs/api/error-codes.md:47,69,98-104` (`MAIL_ACCOUNT_EMAIL_DUPLICATED` 409, `ValidEmail`→`PATTERN`, motivos de callback); `docs/api/openapi.json` (email obligatorio, `description`, `409` de alta, descripciones de `PUT`/`authorize`/callback); cliente generado regenerado y `npm run api:check` OK (137 ficheros); `translation-catalog.spec.ts` actualizado | 9697614 |
| 12 | Operación | ✅ | `dind`: build backend + frontend OK; build reproducible bit a bit con builder `docker-container` y `rewrite-timestamp=true` (dos `--no-cache` → mismo `image ID` `sha256:2097027c…b004eb`, tamaño `290865507` B, `Created=2026-12-29T00:00:00Z`, `sha256` del jar `b0b2ca6d…c88ebd`); `docker compose up -d --wait` 22.525 s con `backend`/`nginx`/`postgres` healthy; `GET /actuator/health/readiness` 200 `{"status":"UP"}`; reinicio de `backend` y vuelta a healthy en 4.139 s con readiness 200; migración Flyway `V13` aplicada (`description character varying(500)` nullable, `email` sin cambios e índice `ux_mail_account_email` intacto); versiones/digests de bases sin cambios; 0 secretos; sin cambios en ficheros de despliegue (`git diff --quiet 21a8dc2 -- docker-compose.yml backend/Dockerfile frontend/Dockerfile` exit 0) | c53b209 |
| 13 | Trazabilidad | ✅ | `docs/backlog/HIST-037.md` → `docs/design/DESIGN-037.md` → commits `e0b3891..9697614` → pruebas (dominio/persistencia/MockMvc/Vitest/Playwright) → `docs/reports/REPORT-037.md` → PR #31 | 9697614 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Ninguno nuevo en operación (`DEP-`) ni en verificación (`VAL-`/`SEC-`). | — |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| — | — | — | — | — |

## Desviaciones respecto al DESIGN

Ninguna.

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: #31, autor `lld16f`, revisor técnico pendiente.

## Operación (solo si aplica)

Gate 12 medido en `dind` sobre `c53b209` el 2026-12-30. El cambio no toca `docker-compose.yml`, `Dockerfile`, CI ni variables de entorno (verificado con `git diff --quiet 21a8dc2 -- docker-compose.yml backend/Dockerfile frontend/Dockerfile`, exit 0) y no añade dependencias ni secretos; por eso no se ejecutó OSV (DESIGN-037 §9/`Te señalo`).

### Comandos y cifras medidas

- **Build backend (cacheado)**: `time docker build --progress=quiet -t app-house-backend:hist037 --build-arg SOURCE_DATE_EPOCH=1798502400 backend` → `sha256:9efc9a4803e0feb2418d0ff315bbae819ff7c07ba296cd7b8e1fefb51d64b881`, `real 0m34.276s`.
- **Build frontend**: `time docker build --progress=quiet -t app-house-frontend:hist037 frontend` → `sha256:46dfe0309bdf9d0f280a325c28794e8fbd4445b014ff1eef9415de5db075a223`, `real 0m22.479s`.
- **Reproducibilidad backend** (`docs/operations/despliegue.md` §6.1, builder `docker-container`): `docker buildx create --name hist037-builder --driver docker-container`; dos veces `time docker buildx build --builder hist037-builder --no-cache --progress=quiet --build-arg SOURCE_DATE_EPOCH=1798502400 --output type=docker,rewrite-timestamp=true -t app-house-backend:hist037-buildx-{a,b} backend`:
  - ambas ejecuciones (`2m48.434s` y `2m15.789s`) devolvieron el mismo `image ID` `sha256:2097027ce049760e0764aacfb5a662234c941cbe6dd7c887cd9953b2dbf004eb`;
  - `docker image inspect --format '{{.Id}} size={{.Size}} created={{.Created}}' app-house-backend:hist037-buildx-a app-house-backend:hist037-buildx-b` → mismo `size=290865507` y `created=2026-12-29T00:00:00Z`;
  - `docker run --rm --entrypoint sha256sum app-house-backend:hist037-buildx-a /app/app.jar` → `b0b2ca6d8022441a917e24c937b0b68cb58ae5b960371abee678000b68c88ebd  /app/app.jar`.
  - Límite conocido ya documentado (ADR-029/RSK-237): con el driver `docker` por defecto dos `--no-cache` no normalizan timestamps de capa y un build cacheado antiguo difiere si cambia `apk upgrade` del repositorio Alpine; la reproducibilidad bit a bit exige el builder `docker-container` + `rewrite-timestamp=true`.
- **Tamaño de imagen backend**: `docker image inspect --format '{{.Size}}' app-house-backend:hist037` → `290139624` B (build de `docker build`; el reproducible de buildx mide `290865507` B). Frontend `hist037`: `63105707` B.
- **Arranque y salud**: `time docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt up -d --wait` → `real 0m22.525s`; `docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt ps` → `backend`, `nginx` y `postgres` en estado `healthy`; log del backend: `Started Application in 9.593 seconds (process running for 10.194)`.
- **Readiness**: `docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt exec -T backend wget -q -S -O - http://127.0.0.1:8080/actuator/health/readiness` → `HTTP/1.1 200` y `{"status":"UP"}`; `curl -s -o /dev/null -w '%{http_code}' http://dind:8082/` → `200`.
- **Recuperación**: `time docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt restart backend` → `real 0m0.869s`; `time docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt up -d --wait backend` → `real 0m4.139s`, `backend` healthy de nuevo; readiness repetido → `HTTP/1.1 200` y `{"status":"UP"}`.
- **Migración Flyway `V13`**: `docker compose ... exec -T postgres psql -U appuser -d appdb -c "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;"` → fila `13 | add mail account description | t` (las 12 anteriores también `t`).
  - `SELECT column_name, data_type, character_maximum_length, is_nullable FROM information_schema.columns WHERE table_name='mail_account' AND column_name IN ('email','description') ORDER BY column_name;` → `description | character varying | 500 | YES`; `email | character varying | 320 | YES` (sin cambios).
  - `SELECT indexname, indexdef FROM pg_indexes WHERE tablename='mail_account' ORDER BY indexname;` → `ux_mail_account_email: CREATE UNIQUE INDEX ux_mail_account_email ON public.mail_account USING btree (lower((email)::text)) WHERE (email IS NOT NULL)` (intacto).
- **Versiones y digests sin cambios** (coinciden con `backend/Dockerfile:9,28` y `docker-compose.yml:133`):
  - `docker buildx imagetools inspect maven:3.9.16-eclipse-temurin-21 --format '{{.Manifest.Digest}}'` → `sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`;
  - `docker buildx imagetools inspect eclipse-temurin:21.0.13_9-jre-alpine --format '{{.Manifest.Digest}}'` → `sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`;
  - `docker buildx imagetools inspect postgres:17.6-alpine --format '{{.Manifest.Digest}}'` → `sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`. Ninguna referencia usa `latest`.
- **Secretos**: `docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist037` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; `backend/.dockerignore:12-14` excluye `.env` y `*.env`; `grep` de patrones de clave/token/contraseña en `backend/src/main/resources` sin resultados y en `frontend/src` solo el fixture preexistente `csrf-token` de `frontend/src/app/features/users/user-detail-page.component.spec.ts:29` (no es un secreto). 0 secretos.
- **Estático**: `backend/Dockerfile:60` `USER 10001:10001`; `docker-compose.yml:69-74,104-109,140-145` health checks; `:75,110,146` `restart: unless-stopped`; `:78,113` `read_only: true`; `:81-84,117-120` `cap_drop: ALL` y `no-new-privileges`; solo `nginx` publica puerto (`:102-103`), `backend` y `postgres` solo en `app-net` (`:161-166`); `depends_on` con `condition: service_healthy` (`:11-13,98-100`).
- **Limpieza**: `docker compose -p hist037devops --env-file /tmp/HIST-037/compose-vars.txt down` (sin `-v`) y `docker buildx rm hist037-builder`.
- **Nota de entorno**: el intento inicial contra el proyecto por defecto `app-house` reutilizó el volumen preexistente `app-house_postgres-data` con otras credenciales (error `password authentication failed for user "appuser"` en el arranque); no se tocó ni borró ese volumen (`down` sin `-v`) y la medición se hizo en el proyecto aislado `hist037devops` con volúmenes nuevos.

### Hallazgos `DEP-` de esta etapa

Ninguno.

### Pendiente para otras etapas

No hay secrets nuevos, dependencias nuevas ni cambios en ficheros de despliegue; no aplica OSV en operación.

## Detalle de verificación (solo valores medidos)

Verificación sobre `9697614` (2026-12-30). Sin hallazgos nuevos; gates 9 y 10 no aplican (Feature).

### Comandos y cifras medidas

- **Backend (`mvn verify`):** `./mvnw -B -ntp -l /tmp/HIST-037/mvn-verify.log verify` → `BUILD SUCCESS` (03:31), 1094 tests ejecutados, 0 fallos, 0 errores, 0 omitidos; `jacoco: All coverage checks have been met`.
- **Cobertura backend:** `python3 scripts/jacoco-coverage.py --base 21a8dc2` → **98,5 %** (667/677 líneas, nivel clase) umbral 80 % CUMPLE; global 97,2 % (7224/7431, informativa). Por clase: `MailAccountController` 98,1 %, `MailOAuthCallbackController` 100 %, DTOs/mapper 100 %, `ValidEmailValidator` 100 %, `MailAccountOAuthService` 97,5 %, `MailAccountService` 100 %, `MailAccount` 99,0 %, `GoogleOAuthClient` 96,5 %, entidades/mappers de persistencia 100 %, `ErrorCode` 100 %, `GlobalExceptionHandler` 98,2 %. Sin datos JaCoCo (interfaces/anotaciones): `ValidEmail.java`, `GoogleOAuthPort.java`.
- **Frontend (`npm run verify`):** `eslint .` OK; `api:check` → `OK: cliente OpenAPI sincronizado con docs/api/openapi.json (137 ficheros)`; Vitest 81 ficheros / 821 tests, 0 fallos; cobertura global 97,82 % statements / 97,74 % líneas (informativa); `build:prod` OK (warning informativo: presupuesto inicial 562,79 kB > 500 kB).
- **Cobertura frontend (ficheros tocados):** `mail-account-form-dialog.component.ts` 93,67 % líneas (163/174; 94,6 % statements, 87,5 %/91,2 % ramas), `mail-account-detail-dialog.component.ts` 100 % (111/111), `mail-account.ts` 100 % (54/54), `mailbox-api.service.ts` 100 % (56/56). Sonar frontend `new_coverage` 96,1 %.
- **Playwright:** `npx playwright test e2e/mailbox.spec.ts` → **28 pasadas** (14 `desktop-chromium` + 14 `mobile-chromium`), 0 fallos (1,1 min).
- **SonarQube backend:** `./mvnw -B -ntp -l /tmp/HIST-037/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.token="$SONAR_TOKEN" -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.junit.reportPaths=target/surefire-reports -Dsonar.exclusions=target/**,.sonar/** -Dsonar.working.directory=/tmp/HIST-037/scannerwork-backend -Dsonar.scm.revision=9697614` → `ANALYSIS SUCCESSFUL`. Leído con MCP `sonarqube` (`app-house-backend`): `ncloc` 20567, `coverage` 95,1 %, `new_coverage` 95,0 %, `line_coverage` 97,2 %, `new_line_coverage` 97,1 %, `branch_coverage` 90,1 %, `new_branch_coverage` 89,8 %, `duplicated_lines_density` 1,2 % (`duplicated_lines` 310, 15 bloques), `new_duplicated_lines_density` 0,5142 %, `violations` 7 (`new_violations` 7), `bugs` 5, `vulnerabilities` 2, `code_smells` 0, `security_hotspots` 0 (`new_security_hotspots` 0), complejidad 2815 / cognitiva 1723 (informativo). QG `ERROR` solo por `new_violations`=7; los 7 issues abiertos son preexistentes (creados 2026-12-22..26) y fuera del diff: 3 `java:S6218` (`MailAttachmentDownloadService.java:574`, `MailAttachment.java:6`, `MailboxSettings.java:19`), 2 `java:S2441` (`HttpSessionOAuthStateStore.java:62,86`), 1 `java:S4502` (`SecurityConfiguration.java:120`), 1 `java:S3330` (`SecurityConfiguration.java:121`). `new_coverage` y `new_duplicated_lines_density` en `OK`.
- **SonarQube frontend:** `sonar-scanner` 6.2.1.4610 (proyecto `app-house-lite-frontend`, `sonar-project.properties`, `coverage/app-house-lite-frontend/lcov.info`) con `-Dsonar.working.directory=/tmp/HIST-037/scannerwork-frontend` → `ANALYSIS SUCCESSFUL`, SCM `9697614…`. MCP `sonarqube`: `ncloc` 18437, `coverage` 96,1 %, `new_coverage` 96,1 %, `line_coverage` 97,5 %, `new_line_coverage` 97,5 %, `branch_coverage` 93,8 %, `new_branch_coverage` 93,8 %, `duplicated_lines_density` 1,1 % (`duplicated_lines` 218, 20 bloques), `new_duplicated_lines_density` 0,42407 %, `violations` 1 (`new_violations` 0), `security_hotspots` 0 (`new_security_hotspots` 0), complejidad 2423 / cognitiva 1168 (informativo). QG `OK`. Único issue abierto preexistente: `typescript:S6268` en `app-icons.service.ts:40` (creado 2026-12-26, fuera del diff).
- **Secretos:** `python3 scripts/secret-scan.py --base origin/master` → 0 secretos confirmados, 0 `.env` versionados, 0 «a revisar», 0 lint en líneas añadidas. Sin `.scannerwork` nuevo en el repo.
- **Dependencias:** `git diff --stat 21a8dc2..HEAD -- backend/pom.xml frontend/package.json frontend/package-lock.json` vacío. OSV `python3 scripts/osv-check.py /tmp/HIST-037/deps.txt` → 179 coordenadas Maven únicas, `CONTROL log4j-core:2.14.1 -> 8 avisos`, 0 vulnerabilidades. `npm audit --audit-level=critical --json` → 0 vulnerabilidades (0 info/low/moderate/high/critical; 808 dependencias).
- **Despliegue:** `git diff --stat 21a8dc2..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore frontend/Dockerfile frontend/.dockerignore .env.example .github` vacío y `git diff --stat c53b209..HEAD -- docker-compose.yml backend/Dockerfile frontend/Dockerfile` vacío (la sección de Operación de `devops` sigue vigente).

### Criterios de aceptación (CA1–CA13)

| CA | Resultado | Evidencia |
|---|---|---|
| CA1 | ✅ | Backend `mvn verify` BUILD SUCCESS (1094 tests, 0 fallos); frontend `npm run verify` OK (lint + api:check + 821 Vitest + build:prod). |
| CA2 | ✅ | `backend/src/main/resources/db/migration/V13__add_mail_account_description.sql:1` solo `ALTER TABLE mail_account ADD COLUMN description VARCHAR(500)`; `MailAccountPersistenceIntegrationTest.java:150-174` verifica `V13` aplicada, `description` `character varying(500)` nullable y `email` `character varying(320)` nullable sin cambios; sin otra migración en el diff; PostgreSQL validado en Operación. |
| CA3 | ✅ | `CreateMailAccountRequest.java` (`name` `@NotBlank @Size(max=120)`, `email` `@NotBlank @Size(max=320) @ValidEmail`, `description` `@Size(max=500)`, `groupId` `@NotNull`); `MailAccount.java:42-43,71-104,241-269` (email obligatorio, formato lineal, minúsculas `Locale.ROOT`, descripción trim/500); `MailAccountService.java:68-74`; `MailboxApiIntegrationTest.java:181-250` (alta `"  Created@Example.com  "` → `created@example.com`, descripción recortada, `400` REQUIRED/PATTERN/SIZE por campo); `MailAccountTest.java:15-140`. |
| CA4 | ✅ | `MailboxApiIntegrationTest.java:252-267` (duplicado `DUP@EXAMPLE.COM` sobre `dup@example.com` → `409` `code=MAIL_ACCOUNT_EMAIL_DUPLICATED`); `ErrorCode.java:30`; `MailAccountController.java:115-120,398-400`; `docs/api/error-codes.md:47`; `docs/api/openapi.json` `409` en `POST /api/v1/mailbox/accounts`; `MailAccountPersistenceIntegrationTest.java:118-148` (índice único case-insensitive). |
| CA5 | ✅ | `UpdateMailAccountRequest.java` no declara `email`; `MailAccount.java:105-140` (`withDetails` conserva `email`); `MailboxApiIntegrationTest.java:538-619` (`PUT` con `email: hacked@example.com` responde `update@example.com`, actualiza descripción/estado/versión y borra descripción omitida); UI `mail-account-form-dialog.component.ts:164-168` (`[readonly]="!isCreate"` + hint `emailReadonly`) y payload de edición sin `email` (`:363-368`); `mail-account-form-dialog.component.spec.ts:349-414`; Playwright `e2e/mailbox.spec.ts:809` (email no editable y `PUT` sin `email`). |
| CA6 | ✅ | `MailAccountResponse.java:9-20` incluye `email` y `description` sin tokens; `MailboxApiIntegrationTest.java:203-204,226-227` (`refreshToken`/`refreshTokenEncrypted` ausentes en alta y listado) y `:209-227` (detalle y listado con `email` y `description`); listado frontend `mail-accounts-page.component.ts:177-181`; Playwright `e2e/mailbox.spec.ts:555` (correo visible en listado desde el alta). |
| CA7 | ✅ | `GoogleOAuthClient.java:51-76` (`prompt=select_account consent`, `login_hint`, scope único `gmail.readonly`, `access_type=offline`, `state`, URL-encoded); `GoogleOAuthClientTest.java:56-91` (`prompt=select_account%20consent`, `login_hint=user%2Btag%40example.com`, claves exactas); `MailboxApiIntegrationTest.java:688-706` (`prompt`/`login_hint` y `login_hint` URL-encoded con `+`); `MailAccountOAuthService.java:85-89`; `DISABLED` → `409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION` en `MailboxApiIntegrationTest.java:663-686` y `MailAccountOAuthServiceTest.java:117-139`. |
| CA8 | ✅ | `MailAccountOAuthService.java:141-189` (perfil de Gmail, coincidencia `equalsIgnoreCase`, mismatch `errorKeepingConnection` con `MAIL_ACCOUNT_EMAIL_MISMATCH`, match cifra token/`markConnected`/audita `MAIL_ACCOUNT_CONNECTED`, captura residual de duplicado); `MailboxApiIntegrationTest.java:269-329` (coincidencia, `CONNECTED`, auditoría sin secretos), `:395-426` (mismatch pendiente → `result=ERROR`, `MAIL_ACCOUNT_EMAIL_MISMATCH`, auditorías `MAIL_ACCOUNT_CREATED` + `MAIL_ACCOUNT_ERROR`, sin token), `:428-461` (mismatch en reconexión conserva conexión y email); `MailAccountOAuthServiceTest.java:141-190,482-567`. |
| CA9 | ✅ | `mail-account-form-dialog.component.ts:54-110,156-180,262-280,327-368` (campos nombre/email/descripción, validaciones cliente, errores por campo, email solo lectura en edición, envío de descripción opcional); i18n `frontend/public/i18n/{es,en}/mailbox.json` (`form.email`, `form.description`, `form.emailReadonly`, `detail.description`) y `errors.json` (`MAIL_ACCOUNT_EMAIL_DUPLICATED`); `mail-account-form-dialog.component.spec.ts:170-560`; `translation-catalog.spec.ts`; Playwright `e2e/mailbox.spec.ts:555,617,660`. |
| CA10 | ✅ | `mail-account-detail-dialog.component.ts:56-101` (nombre, email, descripción, grupo y estado); listado con columnas existentes `mail-accounts-page.component.ts:177-181,325-326`; `mail-account-detail-dialog.component.spec.ts:76-129`; Playwright `e2e/mailbox.spec.ts:787` (detalle con email, descripción, grupo y estado) y `:520` (listado). |
| CA11 | ✅ | `backend/README.md`, `frontend/README.md`, `docs/api/error-codes.md` y `docs/api/openapi.json` actualizados; cliente generado regenerado y `api:check` OK (137 ficheros); `mvn verify` (1094 tests) y `npm run verify` (821 tests) en verde, incluyendo pruebas de sincronización, filtros y adjuntos. |
| CA12 | ✅ | Backend dominio `MailAccountTest.java`, persistencia PostgreSQL `MailAccountPersistenceIntegrationTest.java`, integración MockMvc `MailboxApiIntegrationTest.java`, unitarias `MailAccountServiceTest.java`, `MailAccountOAuthServiceTest.java`, `GoogleOAuthClientTest.java`, `ValidEmailValidatorTest.java`, `MailAccountResponseMapperTest.java`; frontend unitarias `mail-account.spec.ts`, `mail-account-form-dialog.component.spec.ts`, `mail-account-detail-dialog.component.spec.ts`, `mailbox-api.service.spec.ts`, `translation-catalog.spec.ts`; Playwright escritorio y móvil 28/28; cobertura ≥ 80 % (backend 98,5 % clase / Sonar 95,0 % new; frontend ≥ 93,67 % ficheros tocados / Sonar 96,1 % new). |
| CA13 | ✅ | `secret-scan` 0 secretos; Sonar hotspots 0/0; `application.yml:32-33,79-82` solo referencias `${GOOGLE_CLIENT_ID}`, `${GOOGLE_CLIENT_SECRET}`, `${APP_MAILBOX_TOKEN_ENCRYPTION_KEY}`; `MailAccountResponse` sin tokens; logs de callback solo `accountId`/`reason` (`MailAccountOAuthService.java:210-211`); pruebas verifican auditoría sin token/código/email (`MailboxApiIntegrationTest.java:326-329`) y alta sin datos sensibles (`MailAccountServiceTest.java:143`); imagen backend sin secretos en Operación. |

## Historial

- it.1 (2026-12-30): operación sobre `c53b209` en `dind`: build OK, reproducibilidad bit a bit con buildx `docker-container` (dos builds mismo `image ID`), compose healthy, readiness 200, recuperación OK, Flyway `V13` aplicada y `email`/índice intactos, versiones/digests sin cambios, 0 secretos. Gate 12 ✅; sin hallazgos `DEP-`.
- it.2 (2026-12-30): verificación sobre `9697614`: `mvn verify` 1094/0, `npm run verify` 821/0, Playwright `e2e/mailbox.spec.ts` 28/28 (escritorio+móvil), cobertura nuevo/modificado backend 98,5 % clase (Sonar new 95,0 %), frontend ficheros tocados ≥ 93,67 % (Sonar new 96,1 %), duplicación Sonar backend 1,2 % / frontend 1,1 % (new 0,51 % / 0,42 %), 0 issues nuevos, 0 hotspots, `secret-scan` 0, OSV 0 vulnerabilidades (179 coords, control 8 avisos), `npm audit` 0, sin cambios de manifiestos ni ficheros de despliegue. Gates 1-8 y 11-13 ✅ (9-10 n.a.); CA1-CA13 ✅; sin hallazgos `VAL-`/`SEC-`.
