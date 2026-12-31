# REPORT-040

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-040 (Procesador de facturas Iberdrola y módulo de facturas) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Aprobado / Aprobado con observaciones / Rechazado → vuelve a: … · Motivo en una línea |
| **Verificado (ver Gates)** | N de N gates cumplidos · hallazgos abiertos: C/A/M/B = 0/0/n/n |
| **Debes mirar tú** | <máx. 5: excepciones a aprobar, riesgos que aceptas, revisor técnico de la PR, lo no medible> |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-040.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-040.md` (ADR-031) · PR #34 / rama `feature/hist-040-invoices` · Commit medido: `46f803f` · Iteraciones: devops 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅/❌/n.a. | comando | sha |
| 2 | Pruebas (ejecutadas / fallidas) | | | |
| 3 | Cobertura nuevo-modificado (global: informativa) | | | |
| 4 | Duplicación | | | |
| 5 | Criterios de aceptación | | | |
| 6 | Secretos | | | |
| 7 | Vulnerabilidades críticas | | | |
| 8 | Seguridad de código | | | |
| 9 | Regresión (Bugfix) | | | |
| 10 | Tests intactos (Refactor) | | | |
| 11 | Documentación | | | |
| 12 | Operación | ✅ | `dind`; ver sección Operación | 46f803f |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Sin hallazgos `DEP-` abiertos en Operación | — |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna en despliegue: no se modifican `docker-compose.yml`, Dockerfiles, CI ni variables de entorno; se reutiliza `APP_MAILBOX_TOKEN_ENCRYPTION_KEY`.

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: número, autor, revisor técnico, ¿distinto del autor?

## Operación (solo si aplica)

Gate 12 ✅ cumplido en el daemon `dind` (Docker 27.5.1, CLI contra `DOCKER_HOST` del entorno) con commit `46f803f`.

### Cambios de despliegue

No se necesitan cambios de despliegue: `docker-compose.yml`, `backend/Dockerfile`, `frontend/Dockerfile`, CI y `.env.example` no cambian. La única variable de cifrado sigue siendo `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` (ya declarada en `docker-compose.yml:31` y consumida en `application.yml:87`), sin variables nuevas. Las migraciones V15–V17 viajan en el jar (`backend/src/main/resources/db/migration/`).

### Versiones fijadas

- `backend/Dockerfile:9` y `:28`: `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` y `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`; `docker buildx imagetools inspect` devuelve exactamente esos digests.
- `frontend/Dockerfile:7` y `:18`: `node:22.24.0-alpine@sha256:b68355f52e69a1401b0dfa53f8655f4fe906cf92729e6a5a4b25966de109c975` y `nginx/nginx-unprivileged:1.30.9-alpine@sha256:eacb615ec4fa54e6b5d0781606f43b015fcee40016a309be63f22b41464d0ec8`; ambos digests fijados resuelven (los tags actuales devuelven otros digests, pero el digest fijado es inmutable y no se usa `latest`).
- `docker-compose.yml:133`: `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`; el digest coincide con el del tag actual.
- Imágenes de aplicación por etiqueta fija (`app-house-backend:${APP_IMAGE_TAG:-0.1.0}`, `app-house-frontend:${APP_FRONTEND_IMAGE_TAG:-0.1.0}`), sin `latest`; medidas como `app-house-backend:hist040` / `hist040-r1` y `app-house-frontend:hist040`.
- `backend/pom.xml:28-29,92-104`: PDFBox `3.0.8` y BouncyCastle `bcprov-jdk18on`/`bcpkix-jdk18on` `1.86`. En el jar empaquetado (`unzip -l backend/target/app-house-backend-0.1.0-SNAPSHOT.jar`): `pdfbox-3.0.8.jar`, `fontbox-3.0.8.jar`, `pdfbox-io-3.0.8.jar`, `bcprov-jdk18on-1.86.jar`, `bcpkix-jdk18on-1.86.jar`.
- OSV (`python3 scripts/osv-check.py /tmp/HIST-040/deps.txt`): 185 coordenadas Maven únicas; control `org.apache.logging.log4j:log4j-core:2.14.1` → 8 avisos; vulnerabilidades en dependencias: 0.

### Build y tamaño

- `time docker build --progress=quiet --build-arg SOURCE_DATE_EPOCH=1798502400 -t app-house-backend:hist040 .` (driver `docker`, caché): `46.904s`, imagen `sha256:90330795402ee56b7b2cc19a783ea2daae1befe1659a541e5e2937284c889037`, tamaño `304100970` bytes, `USER 10001:10001`.
- Build reproducible de ADR-029 (`docker buildx create --name hist040-builder --driver docker-container`; `docker buildx build --builder hist040-builder --no-cache --build-arg SOURCE_DATE_EPOCH=1798502400 --output type=docker,rewrite-timestamp=true -t app-house-backend:hist040-r1 ./backend`): ejecución 1 `2m28.239s` y ejecución 2 `2m23.525s` → mismo `image ID` `sha256:cca0ed86d25cf0fb816b693b0cc08caa48e21049f21d66560e6fcaf382d99591`, mismo tamaño `304101120` bytes, `Created=2026-12-29T00:00:00Z`, `USER 10001:10001` y mismo `sha256` del jar `/app/app.jar` (`2be6698fff5bc6a202377d63f6a7ff4d606f56a2f254a56de5bbd7e2c7e202c6`). El driver `docker` por defecto no normaliza timestamps de capa (build `--no-cache` con él: `sha256:bdaa7159...`, `304100970` bytes), por lo que la medición reproducible es la del builder `docker-container` documentado en `docs/operations/despliegue.md` §6.1.
- Frontend: `time docker build --progress=quiet -t app-house-frontend:hist040 ./frontend` → `28.027s`, `sha256:1179a160002ad54727f8aab9ef8b70cf4abf01ab599e561f1ba894ee767280e2`, tamaño `63189971` bytes, `USER 101:101`.
- Contenedores en ejecución (`docker ps -s --filter name=hist040devops`): backend `0B (virtual 304MB)`, nginx `0B (virtual 63.2MB)`, postgres `63B (virtual 278MB)`. `docker image inspect --format '{{.Config.User}}'`: backend `10001:10001`, frontend `101:101`.

### Arranque, migraciones y salud

- `time docker compose -p hist040devops --env-file /tmp/HIST-040/compose-vars.txt up -d --wait` (volúmenes nuevos del proyecto de prueba; valores de prueba en `/tmp/HIST-040/compose-vars.txt`, sin secretos reales): `27.931s`; `docker compose … ps`: `backend` healthy, `nginx` healthy, `postgres` healthy.
- Logs de arranque (`docker compose … logs --tail 40 backend`): Flyway migró de la V1 a la V17 aplicando `15 - add mail filter processor password`, `16 - create invoice tables` y `17 - add invoices module`; Hibernate con `ddl-auto: validate` arrancó sin errores; `ModuleCatalogVerifier: Module catalog verified: all declared modules exist in database`; `Started Application in 11.126 seconds`.
- PostgreSQL (`docker compose … exec -T postgres psql -U apptest -d appdb -c …`): `flyway_schema_history` versiones `15`, `16`, `17` con `success=t`; tablas `invoice` e `invoice_line` presentes; `app_module` `invoices` con `active=t`.
- Procesador: bean `iberdrolaElectricityBillProcessor` (código `IBERDROLA_ELECTRICITY_BILL`, `IberdrolaElectricityBillProcessor.java:34`) creado en `InvoicesConfiguration.java:62-73` y recogido en `MailProcessorCatalog(List<MailProcessor>)` (`MailFiltersConfiguration.java:92-93`), que valida códigos nulos/vacíos/duplicados al construir; el contexto arrancó correctamente con él.
- Readiness/salud: `docker compose … exec -T backend wget -qO- http://127.0.0.1:8080/actuator/health/readiness` → `{"status":"UP"}`; `…/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`. Vía puerto publicado en `dind`: `GET http://dind:18040/healthz` → `200`; `GET http://dind:18040/api/v1/ping` → `{"status":"ok"}`.
- Recuperación: `time docker compose … restart backend` → `0.824s`; `time docker compose … up -d --wait` → `1.111s`; `ps` muestra `backend` healthy; logs del reinicio: `Started Application in 12.938 seconds`; readiness `{"status":"UP"}` de nuevo.
- Arranque fallido esperado (clave inválida, una llamada): `APP_MAILBOX_TOKEN_ENCRYPTION_KEY=invalid` → salida 1 con `app.mailbox.token-encryption-key (APP_MAILBOX_TOKEN_ENCRYPTION_KEY) must be a Base64-encoded 32-byte key`.

### Secretos

- `python3 scripts/secret-scan.py --base origin/master`: 0 ficheros `.env` versionados (que no sean de ejemplo), 0 secretos confirmados por patrón de token, 0 avisos de lint en líneas añadidas. Las 51 entradas «a revisar» son nombres de campos/identificadores (`hasProcessorPassword`, `processorPassword`, `PDF_PASSWORD_*`) y literales de pruebas, no secretos.
- `docker image inspect --format '{{json .Config.Env}}'` de backend y frontend: solo variables base de runtime (`PATH`, `JAVA_HOME`, `LANG`, `JAVA_VERSION`, `NGINX_VERSION`, etc.), sin secretos; `docker history` de ambas imágenes sin secretos.
- `.dockerignore` de backend (`backend/.dockerignore:13-14`) y frontend (`frontend/.dockerignore:1-3`) excluyen `.env`; `docker-compose.yml` referencia todas las credenciales por `${VARIABLE}` (líneas 21-31), sin valores literales.

Limpieza: `docker compose -p hist040devops --env-file /tmp/HIST-040/compose-vars.txt down` (sin `-v`) y `docker buildx rm hist040-builder`.

## Detalle de verificación (solo valores medidos)

Cobertura, duplicación, dependencias (vulnerables / desactualizadas), comandos ejecutados.

## Historial

- it.1 (2026-12-31): devops 1: gate 12 cumplido en `dind` (sin cambios de despliegue; versiones fijadas, build reproducible, migraciones V15–V17 con `ddl-auto=validate`, health y recuperación, ausencia de secretos); sin hallazgos `DEP-`.
