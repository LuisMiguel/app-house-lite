# REPORT-041

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-041 (Procesador de facturas Aqualia en el módulo de facturas) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones** · 13/13 gates cumplidos; sin hallazgos Crítico/Alto; abiertos VAL-031 (Media) y VAL-032 (Baja) con acción planificada; antes del merge: actualizar la PR #35 (push) y revisión técnica por persona distinta del autor |
| **Verificado (ver Gates)** | 13 de 13 gates cumplidos: 1–12 medidos en `8647e72` (código en `df6f900`, Operación en `df6f900`) y sin cambios de código desde `8647e72` (`git diff --stat 8647e72..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío); 13 comprobado por `review` en `8e842e2` · hallazgos abiertos C/A/M/B = 0/0/1/1 · sin excepciones |
| **Debes mirar tú** | 1) Ratificar en G2 los riesgos RSK-252 a RSK-257 del `DESIGN-041` (no hay excepciones `EXC-*`). 2) PR #35 solo refleja `15a6ace` (DESIGN/ADR; remoto sin código, tests ni REPORT): la rama local está 11 commits por delante; antes del merge hay que autorizar `git push`, actualizar la PR enlazando `REPORT-041.md` y verificarla. 3) Revisor técnico distinto del autor: PR #35 (autor `LuisMiguel`) no tiene revisiones ni revisores asignados; requisito de Done/git.md antes del merge. 4) VAL-031 (Media, 8 avisos Sonar de regex/Unicode) y VAL-032 (Baja, 16 `npm audit` moderate preexistentes) siguen abiertos con acción planificada. 5) `git push`, revisión técnica y merge son acciones humanas |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | Persona responsable G2 (distinta del autor, no indicó nombre) · 2026-12-31 · distinto de quien generó el cambio: Sí · **Aprobado con observaciones** (ratificados RSK-252 a RSK-257; aceptados VAL-031 y VAL-032 con su acción planificada; pendientes antes del merge: push, actualizar PR #35 y revisor técnico distinto del autor) |

## Metadatos

Origen: `docs/backlog/HIST-041.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-041.md` (ADR-032) · PR #35 / rama `feature/hist-041-aqualia-invoices` · Commit medido: `8647e72` (código en `df6f900`; review sin cambios de código en `8e842e2`) · Iteraciones: dev 4 tandas, devops 1, verify 1, review 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | Backend `./mvnw verify` BUILD SUCCESS; frontend `npm run build:prod` exit 0, `npm run lint` exit 0 y `npm run api:check` OK (145 ficheros) | `8647e72` (`df6f900`) |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | Backend `mvn verify` 1262 ejecutadas, 0 fallidas/errores/omitidas; frontend `npm run test:ci` 866/866 en 85 ficheros; Playwright `e2e/invoices.spec.ts` 20/20 (10 × desktop/mobile) | `8647e72` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | Backend Sonar new coverage 93.5 % (líneas 96.5 %); `scripts/jacoco-coverage.py --base 52ec406` nivel clase 93.8 % (1811/1931); global 96.6 %. Frontend Sonar new coverage 96.4 % (líneas 97.7 %); v8 global líneas 97.94 % (`features/invoices` 99.37 %) | `8647e72` |
| 4 | Duplicación | ✅ | Sonar API: backend new 0.41 % / global 1.0 %; frontend new 0.41 % / global 1.1 % (umbral ≤5 %). Quality gate ERROR solo por `new_violations` (ver VAL-031) | `8647e72` |
| 5 | Criterios de aceptación | ✅ | 13/13 con evidencia (detalle abajo) | `8647e72` |
| 6 | Secretos | ✅ | `scripts/secret-scan.py --base 52ec406`: 0 `.env` versionados, 0 secretos confirmados por token, 0 lint, 4 «a revisar» que son constantes de motivo y un centinela de test; Sonar security hotspots 0 en ambos proyectos; configuración solo con `${VARIABLE}` | `8647e72` |
| 7 | Vulnerabilidades críticas | ✅ | OSV (`scripts/osv-check.py /tmp/041/deps.txt`): 185 coordenadas, control log4j-core 2.14.1 → 8 avisos, 0 vulnerabilidades; `npm audit`: 0 critical, 0 high, 16 moderate (preexistente; manifiestos sin cambios) | `8647e72` |
| 8 | Seguridad de código | ✅ | Validación en `InvoiceQuery.java:24-55`/`InvoiceController.java:93-99`, escape LIKE `InvoiceSpecifications.java:33-45,59-64`, errores centralizados (`GlobalExceptionHandler` + interceptor Angular), logs solo ids/estado/motivo (`PdfInvoiceProcessingSupport.java:58-98`), `toString` saneado, DTOs sin `source_*`, pruebas de logs/respuestas/auditoría (`InvoiceProcessingIntegrationTest.java:571,881`) | `8647e72` |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | ✅ | `git diff --stat 52ec406..HEAD`: `backend/README.md` +100/-8, `frontend/README.md` +72/-39, `docs/api/openapi.json` +117/-2, `docs/api/error-codes.md` +28; `grep` confirma AQUALIA_WATER_BILL, V18, `water_invoice_detail`, `documentNumber`, `waterDetail`, `paymentTotalAmount`; `npm run api:check` OK | `8647e72` |
| 12 | Operación | ✅ | `devops` en `dind` medido en `df6f900`; `git diff --stat df6f900..HEAD` de ficheros de despliegue/dependencias/config/CI vacío | `df6f900` / `8647e72` |
| 13 | Trazabilidad | ✅ | Cadena completa: `HIST-041` → `DESIGN-041` + `ADR-032` → 12 commits `15a6ace`..`8e842e2` (11 con `(HIST-041)`; `15a6ace` referencia `DESIGN-041`) → tests citados en el detalle → `REPORT-041.md` → PR #35 (abierta, autor `LuisMiguel`); PR remota aún en `15a6ace` y sin revisor técnico: pendiente humano antes del merge | `8e842e2` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Sin hallazgos `DEP-` abiertos en Operación | — |
| — | — | Sin hallazgos `REV-` nuevos: diseño ↔ código ↔ documentación coherentes y trazabilidad completa en la rama | — |
| VAL-031 | Media | 8 avisos Sonar nuevos en código HIST-041 (quality gate en ERROR por `new_violations`): `AqualiaBillParser.java:38,40,42,44,765` (S8786, regex con backtracking superlineal) y `:39,41` (S5866, falta flag Unicode); `InvoicePdfTextSupport.java:40` (S5866). Sin impacto funcional observado: entrada de una línea de PDF ya normalizada sin acentos | Planificada (deuda técnica): simplificar las regex y usar `Pattern.UNICODE_CASE`/`UNICODE_CHARACTER_CLASS`; no bloquea |
| VAL-032 | Baja | `npm audit`: 16 avisos moderate (p. ej. `glob`), 0 high/critical; `package.json`/`package-lock.json` sin cambios frente a `52ec406`, preexistente | Planificada: actualizar dependencias transitivas en un `chore` aparte |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-252 | Variaciones del PDF de Aqualia rompen el parseo | Media | Parser tolerante, fixture anonimizado y pruebas de casos límite | G1 (`DESIGN-041`, 2026-12-31); ratificación G2 pendiente |
| RSK-253 | Datos personales de suministro sin edición, borrado ni retención | Media | Acceso por rol/alcance, sin escritura, sin datos personales en logs; limitación documentada | G1 (`DESIGN-041`, 2026-12-31); ratificación G2 pendiente |
| RSK-254 | Números de factura ausentes o coincidentes chocan con la clave única | Media | Parser exige ambos números no vacíos y distintos; idempotencia por factura | G1 (`DESIGN-041`, 2026-12-31); ratificación G2 pendiente |
| RSK-255 | `TOTAL_TO_PAY` duplicado o huérfano | Baja | Decisión ADR-032: una sola línea en la factura del agua; pruebas de persistencia | G1 (`DESIGN-041`, 2026-12-31); ratificación G2 pendiente |
| RSK-256 | `CHECK` existentes rechazan valores nuevos | Baja | Migración `V18` amplía los `CHECK`; arranque con `ddl-auto=validate` medido en Operación | G1 (`DESIGN-041`, 2026-12-31); ratificación G2 pendiente |
| RSK-257 | Refactor de helpers altera el procesador Iberdrola | Baja | Refactor sin cambio funcional; pruebas de Iberdrola mantenidas | G1 (`DESIGN-041`, 2026-12-31); ratificación G2 pendiente |

Sin excepciones `EXC-*` conocidas.

## Desviaciones respecto al DESIGN

Ninguna. Código, migración `V18`, API, frontend y documentación implementan las decisiones aprobadas en `DESIGN-041` y `ADR-032` (dos filas `invoice` por documento, `water_invoice_detail` 1:1, `TOTAL_TO_PAY` una sola vez en la factura del agua, población concatenada en `supply_address`, `vat_rate=0` para exento, números de factura obligatorios y distintos → `NOT_AQUALIA_INVOICE`, `CHECK` ampliados sin migración de datos). G1 vigente: ninguna decisión de diseño cambia tras su aprobación. En Operación tampoco hay cambios de despliegue: `docker-compose.yml`, `backend/Dockerfile`, `frontend/Dockerfile`, CI, dependencias (`backend/pom.xml`, `frontend/package.json`, `frontend/package-lock.json`) y configuración (`application.yml`) no cambian frente a `52ec406`; la migración `V18` viaja en el jar.

## Trazabilidad y PR

Cadena: `docs/backlog/HIST-041.md` → `docs/design/DESIGN-041.md` (G1 aprobado 2026-12-31) + `docs/adr/ADR-032.md` (G1 aprobado 2026-12-31) → 12 commits de la rama (`15a6ace`..`8e842e2`; 11 con sufijo `(HIST-041)`, `15a6ace` referencia `DESIGN-041`) → implementación y pruebas citadas en el detalle de verificación → `docs/reports/REPORT-041.md` → PR #35 (`OPEN`, `feature/hist-041-aqualia-invoices` → `master`, autor `LuisMiguel`, sin revisiones ni revisores asignados). `gh pr view 35 --json headRefOid,files`: remoto en `15a6ace` con solo `docs/adr/ADR-032.md` y `docs/design/DESIGN-041.md` (+319/-0); la rama local está 11 commits por delante sin push. Gate 13 ✅ en la rama; pendientes humanos antes del merge: autorizar `git push`, actualizar la PR enlazando `REPORT-041.md` y revisión técnica por persona distinta del autor.

## Operación (solo si aplica)

Gate 12 ✅ cumplido en el daemon `dind` (Docker 27.5.1, CLI contra `DOCKER_HOST` del entorno) con commit `df6f900`.

### Cambios de despliegue y alcance

- `git diff --name-only 52ec406 -- docker-compose.yml backend/Dockerfile frontend/Dockerfile backend/.dockerignore frontend/.dockerignore backend/pom.xml frontend/package.json frontend/package-lock.json backend/src/main/resources/application.yml .github .env.example` → sin salida (ningún cambio de despliegue, dependencias ni variables). El diff de la rama solo incluye código/pruebas/docs de `invoices` y frontend.
- Sin variables de entorno nuevas: `grep` de `APP_`/`@Value`/`System.getenv` en `backend/src/main/java/com/apphouse/invoices` → sin coincidencias. Se reutiliza `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` (`docker-compose.yml:31`, `backend/src/main/resources/application.yml:87`).
- La única migración nueva viaja en el jar: `BOOT-INF/classes/db/migration/V18__add_aqualia_invoice_model.sql` (`unzip -l /tmp/041/app.jar`); archivo `backend/src/main/resources/db/migration/V18__add_aqualia_invoice_model.sql:1-63`.

### Versiones fijadas

- `backend/Dockerfile:9` y `:28`: `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` y `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`; `docker buildx imagetools inspect <ref> --format '{{json .Manifest.Digest}}'` devuelve exactamente ambos digests.
- `frontend/Dockerfile:7` y `:18`: `node:22.24.0-alpine@sha256:b68355f52e69a1401b0dfa53f8655f4fe906cf92729e6a5a4b25966de109c975` y `nginx/nginx-unprivileged:1.30.9-alpine@sha256:eacb615ec4fa54e6b5d0781606f43b015fcee40016a309be63f22b41464d0ec8`; ambos digests resuelven exactamente con `imagetools inspect`.
- `docker-compose.yml:133`: `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`; el digest coincide con el del tag actual (`imagetools inspect postgres:17.6-alpine`).
- Imágenes de aplicación por etiqueta fija (`docker-compose.yml:5,94`, `${APP_IMAGE_TAG:-0.1.0}` / `${APP_FRONTEND_IMAGE_TAG:-0.1.0}`), nunca `latest`; medidas como `app-house-backend:hist041` / `hist041-r1` / `hist041-r2` y `app-house-frontend:hist041`.
- `backend/pom.xml:28-29,92-104`: PDFBox `3.0.8` y BouncyCastle `bcprov-jdk18on`/`bcpkix-jdk18on` `1.86`. En el jar empaquetado (`unzip -l /tmp/041/app.jar`): `pdfbox-3.0.8.jar`, `pdfbox-io-3.0.8.jar`, `fontbox-3.0.8.jar`, `bcprov-jdk18on-1.86.jar`, `bcpkix-jdk18on-1.86.jar`, `bcutil-jdk18on-1.86.jar`.
- OSV (`./mvnw -B -ntp -DskipTests dependency:list -DoutputFile=/tmp/041/deps.txt` y `python3 scripts/osv-check.py /tmp/041/deps.txt`): 185 coordenadas Maven únicas, control `org.apache.logging.log4j:log4j-core:2.14.1` → 8 avisos, **VULNERABILIDADES (ids): 0**.

### Build y tamaño

- Backend (driver `docker`, con caché): `time docker build --progress=quiet --build-arg SOURCE_DATE_EPOCH=1798502400 -t app-house-backend:hist041 ./backend` → `1m9.083s`; `docker image inspect` → `sha256:cc4459253f3126acf19345ac158dccf45a59da3bc988001df6096062240aec62`, tamaño `304162986` bytes, `Created=2026-12-29T00:00:00Z`, `USER 10001:10001`.
- Backend reproducible (ADR-029; builder `hist041-builder`, `--no-cache`, `--output type=docker,rewrite-timestamp=true`, `SOURCE_DATE_EPOCH=1798502400`): dos builds consecutivos (`hist041-r1` y `hist041-r2`) → mismo `image ID` `sha256:1855c20d8de74c50fed906ffa0062aa118caf60fcdd0a3e3ef888a18caf2268e`, mismo tamaño `304163136` bytes, mismo `Created=2026-12-29T00:00:00Z`, `USER 10001:10001` y mismo `sha256` del jar `/app/app.jar` (`9fd692ad9585e4be914ea9a6fcb40652c983613123bc554c4f18981c354d846e`); segunda ejecución `4m16.557s`. El jar es idéntico al del build regular (`9fd692ad…`).
- Frontend (driver `docker`): `time docker build --progress=quiet -t app-house-frontend:hist041 ./frontend` → `43.553s`; `sha256:51a5d4e3586acfdd732e8f102687afc8cdc48b617b44e427a5763b1ab86997a1`, tamaño `63207901` bytes, `USER 101:101` (reproducibilidad bit a bit no cubierta por ADR-029, que aplica al backend).
- Contenedores en ejecución (`docker ps -s --filter name=hist041fresh`): backend `0B (virtual 304MB)`, nginx `0B (virtual 63.2MB)`, postgres `63B (virtual 278MB)`. `docker image inspect --format '{{.Config.User}}'`: backend `10001:10001`, frontend `101:101`.

### Arranque, migraciones, salud y recuperación

- Arranque limpio con migración `V18` y `ddl-auto=validate` (`backend/src/main/resources/application.yml:11`): `time docker compose -p hist041fresh --env-file /tmp/041/compose-vars.txt up -d --wait` → `33.345s`; `docker compose … ps`: `backend` healthy, `nginx` healthy, `postgres` healthy. Valores de prueba en `/tmp/041/compose-vars.txt` (sin secretos reales; incluye `APP_INITIAL_ADMIN_EMAIL` de prueba).
- Logs de arranque (`docker compose … logs --tail 40 backend`): Flyway `Successfully applied 18 migrations to schema "public", now at version v18 (execution time 00:00.416s)`, incluida `18 - add aqualia invoice model`; Hibernate con `ddl-auto: validate` inicializó sin errores; `ModuleCatalogVerifier: Module catalog verified: all declared modules exist in database`; `Started Application in 16.377 seconds`.
- PostgreSQL (`docker compose … exec -T postgres psql -U apptest -d appdb -c 'select version, description, success from flyway_schema_history order by installed_rank'`): versiones `1`..`18` con `success=t`; la `18` es `add aqualia invoice model`.
- Salud: `docker compose … exec -T backend wget -qO- http://127.0.0.1:8080/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`; `…/actuator/health/readiness` → `{"status":"UP"}`; vía puerto publicado en `dind`: `GET http://dind:18041/healthz` → `200`; `GET http://dind:18041/api/v1/ping` → `{"status":"ok"}`.
- Recuperación: `time docker compose … restart backend` → `0.835s`; `time docker compose … up -d --wait` → `5.196s`; `ps` muestra `backend` healthy y readiness `{"status":"UP"}`; logs del reinicio: `Schema "public" is up to date. No migration necessary`, `Started Application in 20.63 seconds`.
- Migración `V18` sobre esquema existente `V17` (proyecto `hist041upgrade`: arranque previo con imagen `app-house-backend:hist040` sobre volumen nuevo → `flyway_schema_history` última versión `17`; después `time docker compose -p hist041upgrade --env-file /tmp/041/compose-vars.txt up -d --wait postgres backend` con imagen `hist041`) → `17.032s`; logs: `Current version of schema "public": 17`, `Migrating schema "public" to version "18 - add aqualia invoice model"`, `Successfully applied 1 migration to schema "public", now at version v18 (execution time 00:00.045s)`, `Started Application in 13.619s`; `backend` healthy, `/actuator/health` `{"groups":["liveness","readiness"],"status":"UP"}`; `flyway_schema_history` versiones `17` y `18` con `success=t`; `water_invoice_detail` existe (1 tabla) y las 4 columnas nuevas de `invoice` (`issuer_name`, `issuer_tax_id`, `document_number`, `payment_total_amount`) existen (4).
- Arranque fallido esperado (clave de cifrado inválida, una llamada): `timeout 60 docker compose -p hist041fresh --env-file /tmp/041/compose-vars.txt run --rm --no-deps -e LOGGING_LEVEL_ROOT=ERROR -e SPRING_MAIN_BANNER_MODE=off -e APP_MAILBOX_TOKEN_ENCRYPTION_KEY=invalid backend` → salida `1` con `app.mailbox.token-encryption-key (APP_MAILBOX_TOKEN_ENCRYPTION_KEY) must be a Base64-encoded 32-byte key`.

### Secretos y estático

- `python3 scripts/secret-scan.py --base 52ec406`: 0 ficheros `.env` versionados (que no sean de ejemplo), 0 secretos confirmados por patrón de token, 0 avisos de lint en líneas añadidas; 4 entradas «a revisar» que son literales de motivos de fallo (`AqualiaInvoiceFailureReasons.java:14-16`, `PDF_PASSWORD_*`/`PROCESSOR_PASSWORD_UNAVAILABLE`) y un literal de prueba (`AqualiaWaterBillProcessorTest.java:61`), no secretos.
- `docker image inspect --format '{{json .Config.Env}}'` de backend y frontend: backend solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; frontend solo `PATH`, `NGINX_VERSION`, `PKG_RELEASE`, `DYNPKG_RELEASE`, `NJS_VERSION`, `NJS_RELEASE`; sin secretos. `docker history` de ambas imágenes sin secretos.
- Contexto de build: `backend/.dockerignore:13-14` y `frontend/.dockerignore:1-3` excluyen `.env`/`*.env`; `docker-compose.yml:21-31` referencia todas las credenciales por `${VARIABLE}` sin valores literales.
- Puertos y redes: `docker-compose.yml:14-16` backend solo `expose` 8080 (no publicado); `:101-103` solo nginx publica `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080`; `:161-166` red `app-net` bridge sin puertos de postgres/backend publicados.
- Políticas de reinicio y dependencias: `docker-compose.yml:75,110,146` `restart: unless-stopped` en backend, nginx y postgres; `:11-13` y `:98-100` `depends_on` con `condition: service_healthy`; health checks en `:69-74` (backend readiness), `:104-109` (nginx `/healthz`) y `:140-145` (postgres `pg_isready`).
- Usuario no root: `backend/Dockerfile:45-46` crea `app` uid/gid 10001 y `:60` `USER 10001:10001`; `frontend/Dockerfile:33` `USER 101:101` (el `USER root` de `:22` es solo para `apk upgrade` en build y se revierte).
- Lectura estática de `V18`: solo columnas nullables, ampliación de `CHECK` y tabla `water_invoice_detail`; sin secretos.

Limpieza: `docker compose -p hist041fresh --env-file /tmp/041/compose-vars.txt down`, `docker compose -p hist041upgrade … down` y `docker compose -p hist041devops … down` (sin `-v`); `docker buildx rm hist041-builder`; contenedor temporal `hist041-extract` eliminado. No se tocaron volúmenes ni contenedores ajenos (`hist014devops` sigue intacto).

## Detalle de verificación (solo valores medidos)

Medido en `8647e72` (código idéntico a `df6f900`; el commit `8647e72` solo añade la sección Operación al REPORT).

### Compilación, pruebas y cobertura
- Backend: `./mvnw -B -ntp -l /tmp/041/mvn-verify2.log verify` → BUILD SUCCESS (03:38), 1262 tests, 0 fallos/errores/omitidos, JaCoCo `All coverage checks have been met`. `python3 scripts/jacoco-coverage.py --base 52ec406` → nuevo/modificado (nivel clase) 93.8 % (1811/1931), global 96.6 % (9503/9838); AqualiaBillParser 88.0 %, InvoicePersistenceAdapter 78.9 % (clase), PdfInvoiceProcessingSupport 94.7 %.
- Frontend: `npm run lint` exit 0; `npm run api:check` → «OK: cliente OpenAPI sincronizado… (145 ficheros)»; `npm run test:ci` → 85 ficheros, 866/866 tests, 51.15 s; `npm run build:prod` exit 0. Cobertura v8: líneas 97.94 % global, `features/invoices` 99.37 % líneas / 99.5 % sentencias / 95.47 % ramas. Nota honesta: `npm run verify` completo se intentó 5 veces; con carga del host 30–79 (otros procesos del entorno) abortó por `ENOMEM` y timeouts de 5 s en tests ajenos a `invoices`; los cuatro pasos que lo componen pasaron por separado en el mismo commit (logs `/tmp/041/frontend-*.log`).
- Playwright: `npx playwright test e2e/invoices.spec.ts` → 20/20 (10 tests × `desktop-chromium` y `mobile-chromium` a 360 px), 1.9 min.
- SonarQube (`mvn org.sonarsource.scanner.maven:sonar-maven-plugin:sonar` para `app-house-backend` y `sonar-scanner` para `app-house-lite-frontend`, con `-Dsonar.working.directory=/tmp/041/...`; leído por MCP `sonarqube`): backend `new_coverage` 93.5 %, `new_line_coverage` 96.5 %, `new_duplicated_lines_density` 0.41 %, global 1.0 %, hotspots 0; frontend `new_coverage` 96.4 %, `new_line_coverage` 97.7 %, `new_duplicated_lines_density` 0.41 %, global 1.1 %, hotspots 0. Complejidad informativa: backend 3781, frontend 2590.

### Criterios de aceptación (HIST-041)
1. `mvn verify` y pasos de `npm run verify` verdes; cobertura nuevo/modificado ≥80 % en backend (93.5 % Sonar / 93.8 % JaCoCo clase) y frontend (96.4 % Sonar; `features/invoices` 99.37 %).
2. `AQUALIA_WATER_BILL` registrado y con motivos estables: `InvoicesConfigurationTest.java:33`, `AqualiaWaterBillProcessorTest.java:84-401`, `InvoiceProcessingIntegrationTest.java:211,330,427,503,536,571`.
3. Extracción completa del fixture anonimizado: `AqualiaBillParserTest.java:28-146` (titular, dirección+población, contrato, documento, periodo, fecha, contador, calibre, caudal, tipo, lecturas/fechas, consumo, días, tarifa, categoría, actividad, usuarios, medias, emisores/CIF, números, importes). Fixture `backend/src/test/resources/invoices/aqualia-sample-anonymized.pdf` leído en `PdfBoxDocumentReaderTest.java:76`.
4. Bloques y conceptos con impuestos, IVA exento: `AqualiaBillParserTest.java:92-145` (`limitQuantity`, `quantity`, `unitPrice`, `taxBaseAmount`, `vatRate`, `vatAmount`, `totalAmount`; basura con `vatRate=0`, `vatAmount=0`).
5. Totalidades incoherentes: `AqualiaBillParserTest.java:213,224,236` y `InvoiceProcessingIntegrationTest.java:536` (no persiste nada parcial).
6. Dos filas `invoice`, detalle de agua, líneas, idempotencia y fallo aislado: `InvoiceProcessingIntegrationTest.java:330-424,503`, `InvoicePersistenceIntegrationTest.java:344,466,511,563`.
7. Migración `V18` y `ddl-auto=validate`: `FlywayMigrationsIntegrationTest.java:736-891` (columnas nullables, checks ampliados, `water_invoice_detail`, datos Iberdrola preservados); suite de integración con PostgreSQL y `validate`.
8. API `GET /api/v1/invoices?supplier=AQUALIA&documentNumber=…` y detalle con `waterDetail`/importes fiscales: `InvoiceApiIntegrationTest.java:492-587`, `InvoiceControllerTest.java:45,81`, `InvoiceApiMapperTest.java:32,59,137`; OpenAPI y cliente sincronizados (`api:check` OK).
9. Pantalla e i18n: `invoices-page.component.spec.ts:208`, `invoice-detail-page.component.spec.ts:268`, `invoice.spec.ts:145-576`, catálogos `public/i18n/{es,en}/invoices.json` + `errors.json`; estados/roles/404/a11y en Playwright.
10. Pruebas backend de cifrado (correcto/incorrecto/ausente/sin contraseña de filtro), ids, roles, alcance y ausencia de datos sensibles: `AqualiaWaterBillProcessorTest.java:161-386`, `InvoiceProcessingIntegrationTest.java:427,571`, `InvoiceApiIntegrationTest.java:190,207`.
11. Frontend unitario + Playwright escritorio/móvil con API simulada, lista/detalle Aqualia, filtros, documento, dos facturas, bloques/conceptos, roles, 404, axe y 360 px sin desbordamiento: `frontend/e2e/invoices.spec.ts:921-1100` (20/20 ejecutados); specs unitarios `invoice*.spec.ts` e `invoices-page.component.spec.ts`.
12. READMEs y OpenAPI al día (ver gate 11); secretos 0 (ver gate 6).
13. Operación validada por `devops` en `dind` (`df6f900`) y ficheros de despliegue sin cambios hasta `8647e72`: `git diff --stat df6f900..HEAD -- docker-compose.yml backend/Dockerfile frontend/Dockerfile backend/.dockerignore frontend/.dockerignore backend/pom.xml frontend/package.json frontend/package-lock.json backend/src/main/resources/application.yml .github` vacío.

### Seguridad y estándares
- Secretos: `python3 scripts/secret-scan.py --base 52ec406` → 0 ficheros `.env` versionados, 0 secretos confirmados, 0 lint, 4 «a revisar» que son literales de motivos (`AqualiaInvoiceFailureReasons.java:14-16`) y el centinela `AqualiaWaterBillProcessorTest.java:61`. `docker-compose.yml:22,25,31,40,137` y `backend/src/main/resources/application.yml:7,20,33,85,87` solo interpolan variables de entorno. Sonar hotspots 0.
- Dependencias: `./mvnw -B -ntp dependency:list -DoutputFile=/tmp/041/deps.txt` + `python3 scripts/osv-check.py /tmp/041/deps.txt` → 185 coordenadas, control `log4j-core:2.14.1` con 8 avisos, 0 vulnerabilidades. `npm audit`: 0 critical, 0 high, 16 moderate (VAL-032); manifiestos sin cambios frente a `52ec406`.
- Código: validación de longitud/página/fechas en `InvoiceQuery.java:24-55` y `InvoiceController.java:93-99`; LIKE escapado en `InvoiceSpecifications.java:33-45,59-64`; errores centralizados (`GlobalExceptionHandler` existente + `SKIP_ERROR_INTERCEPTOR`/interceptor Angular); logs de procesador solo con `filterId/messageId/attachmentId/status/reason` (`PdfInvoiceProcessingSupport.java:58-98`); `toString` sin datos personales/importes (`Invoice.java:129`, `InvoiceLine.java:86`, `WaterInvoiceDetail.java:60`, `AqualiaInvoiceParseResult.java:47`); `InvoiceDetailResponse` sin `source_*`; pruebas de no exposición en logs/respuestas/auditoría.
- Estándares Spring/Angular/Git: DTOs, constructor injection, `@RestControllerAdvice` global, standalone + signals + Reactive Forms, errores centralizados, rama `feature/hist-041-*` y commits `tipo: … (HIST-041)`; sin `any`/`console.log`/`TODO` en el diff de `invoices`.
- Sonar (informativo): 8 avisos nuevos en código HIST-041 → VAL-031 (Media); los otros 2 «new» que cuentan para `new_violations` y `new_vulnerabilities` son preexistentes y fuera del diff (`SecurityConfiguration.java:121` S3330, creado 2026-12-22; `ProcessorPasswordTest.java:63` S5863, 2026-12-30; frontend `transloco-testing.ts:873` S2068, línea no modificada).

## Historial

- it.1 (2026-12-31): devops 1: gate 12 cumplido en `dind` con `df6f900` (sin cambios de despliegue, dependencias ni variables; versiones fijadas, backend reproducible bit a bit, `V18` fresca y sobre esquema `V17`, `ddl-auto=validate`, healthy, recuperación y ausencia de secretos); sin hallazgos `DEP-`.
- it.2 (2026-12-31): verify 1 sobre `8647e72`: gates 1–8 y 11 cumplidos (backend 1262 tests y frontend 866 tests verdes, Playwright 20/20, cobertura nuevo/modificado 93.5 % backend / 96.4 % frontend en Sonar, duplicación ≤0.41 % nuevo, secretos 0, OSV 0 vulnerabilidades y `npm audit` 0 críticas/altas, documentación al día); gate 12 válido (`devops` sin diff en ficheros de despliegue); 2 hallazgos Media/Baja (VAL-031, VAL-032); sin Críticos/Altos.
- it.3 (2026-12-31): review 1 sobre `8e842e2` (sin cambios de código desde `8647e72`): gate 13 cumplido (origen → DESIGN/ADR → 12 commits → tests → REPORT → PR #35); coherencia diseño/código/documentación sin desviaciones ni hallazgos `REV-` nuevos; recomendación **Aprobado con observaciones** (VAL-031 y VAL-032 con acción planificada; ratificar RSK-252..257 en G2; `git push`/actualización de PR #35 y revisor técnico distinto del autor pendientes antes del merge).
