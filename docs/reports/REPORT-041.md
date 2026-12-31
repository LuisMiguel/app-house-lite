# REPORT-041

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-041 (Procesador de facturas Aqualia en el módulo de facturas) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Pendiente de `verify` y `review` · Gate 12 (Operación) cumplido por `devops` en `df6f900`; resto de gates pendiente de verificación |
| **Verificado (ver Gates)** | Gate 12 ✅; gates 1–11 y 13 pendientes de `verify`/`review` · hallazgos `DEP-` abiertos: 0 |
| **Debes mirar tú** | 1) Riesgos RSK-252 a RSK-257 del `DESIGN-041`: ratificar su aceptación en G2. 2) Revisor técnico de PR #35 (`OPEN`, autor `LuisMiguel`) pendiente antes del merge. 3) `git push`, actualización de la PR y merge son acciones humanas. 4) Resultados de `verify` y `review` cuando completen sus secciones |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(pendiente; la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-041.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-041.md` (ADR-032) · PR #35 / rama `feature/hist-041-aqualia-invoices` · Commit medido: `df6f900` · Iteraciones: dev 4 tandas, devops 1, verify pendiente, review pendiente

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | pendiente | `verify` | — |
| 2 | Pruebas (ejecutadas / fallidas) | pendiente | `verify` | — |
| 3 | Cobertura nuevo-modificado (global: informativa) | pendiente | `verify` | — |
| 4 | Duplicación | pendiente | `verify` | — |
| 5 | Criterios de aceptación | pendiente | `verify` | — |
| 6 | Secretos | pendiente (medido en Operación: 0 secretos) | `verify` + `devops` (sección Operación) | `df6f900` |
| 7 | Vulnerabilidades críticas | pendiente (medido en Operación: 0 en OSV) | `verify` + `devops` (sección Operación) | `df6f900` |
| 8 | Seguridad de código | pendiente | `verify` | — |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | pendiente | `verify` | — |
| 12 | Operación | ✅ | `devops` en `dind`; ver sección Operación | `df6f900` |
| 13 | Trazabilidad | pendiente | `review` | — |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Sin hallazgos `DEP-` abiertos en Operación | — |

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

Ninguna en Operación. Sin cambios de despliegue: `docker-compose.yml`, `backend/Dockerfile`, `frontend/Dockerfile`, CI, dependencias (`backend/pom.xml`, `frontend/package.json`, `frontend/package-lock.json`) y configuración (`application.yml`) no cambian frente a `52ec406`; la migración `V18` viaja en el jar.

## Trazabilidad y PR

Cadena: `docs/backlog/HIST-041.md` → `docs/design/DESIGN-041.md` (G1 aprobado 2026-12-31) + `docs/adr/ADR-032.md` → 10 commits de la rama (`15a6ace`..`df6f900`) → `docs/reports/REPORT-041.md` → PR #35 (`OPEN`, rama `feature/hist-041-aqualia-invoices` → `master`). Autor de PR: `LuisMiguel`; revisor técnico distinto del autor pendiente en `review`/G2.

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

Pendiente de `verify` y `review`.

## Historial

- it.1 (2026-12-31): devops 1: gate 12 cumplido en `dind` con `df6f900` (sin cambios de despliegue, dependencias ni variables; versiones fijadas, backend reproducible bit a bit, `V18` fresca y sobre esquema `V17`, `ddl-auto=validate`, healthy, recuperación y ausencia de secretos); sin hallazgos `DEP-`.
