# REPORT-032

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-032 (Pantalla de filtros de correo y procesadores) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Aprobado / Aprobado con observaciones / Rechazado → vuelve a: … · Motivo en una línea |
| **Verificado (ver Gates)** | N de N gates cumplidos · hallazgos abiertos: C/A/M/B = 0/0/n/n |
| **Debes mirar tú** | <máx. 5: excepciones a aprobar, riesgos que aceptas, revisor técnico de la PR, lo no medible> |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-032.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-032.md` + `docs/adr/ADR-027.md` · PR #26 / rama `feature/032-pantalla-filtros` · Commit verificado: `e3b72f4` · Iteraciones: dev 3 (tandas 1–3), devops 1, verify 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | Backend: `./mvnw -B -ntp -l /tmp/032/mvn-verify.log verify` → BUILD SUCCESS (03:56). Frontend: `npm run verify` → lint OK y `build:prod` OK (warning informativo de presupuesto inicial 562,45 kB > 500 kB) | e3b72f4 |
| 2 | Pruebas | ✅ | Backend: 1074 ejecutadas, 0 fallos, 0 errores, 0 omitidas. Frontend Vitest: 79 ficheros, 758 tests, 0 fallos. Playwright `npm run e2e`: 154 pasadas, 2 omitidas preexistentes, 0 fallos; `mail-filters.spec.ts` 24/24 (12 pruebas × escritorio/móvil) | e3b72f4 |
| 3 | Cobertura nuevo-modificado | ✅ | `python3 scripts/jacoco-coverage.py`: 98,8 % (563/570 líneas, nivel clase), umbral 80 % CUMPLE; global 97,2 % (informativa). Sonar backend `new_coverage` 94,9 %. Frontend Vitest: `features/mail-filters` 98,18 % líneas (global 97,94 %, informativa); Sonar frontend `new_coverage` 0,0 porque el proyecto no configura lcov (se usa la medida de Vitest) | e3b72f4 |
| 4 | Duplicación | ✅ | SonarQube (MCP `sonarqube`; escaneo local con `-Dsonar.working.directory=/tmp/032/scannerwork-backend` y `.../scannerwork-frontend`): backend 1,1 % global (274 líneas; new 0,47 %), frontend 0,8 % global (147 líneas; new 0,38 %); ambos ≤ 5 %. Quality gate en ERROR solo por `new_violations` (7+7) y `new_coverage` de frontend en Sonar sin lcov; no afecta al gate 4 (detalle abajo) | e3b72f4 |
| 5 | Criterios de aceptación | ✅ | CA1–CA14 con evidencia (tabla en Detalle de verificación) | e3b72f4 |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base origin/master`: 0 secretos confirmados, 0 `.env` versionados, 0 lint en líneas añadidas; 7 coincidencias «a revisar» son valores CSRF/token simulados en tests (`*.spec.ts`, `e2e`). Sonar security hotspots: 0 backend y 0 frontend. Ficheros de despliegue sin cambios (`git diff --stat 9f06af4..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore .env.example` vacío) | e3b72f4 |
| 7 | Vulnerabilidades críticas | ✅ | OSV (`python3 scripts/osv-check.py /tmp/032/deps.txt`): 179 coordenadas, 0 vulnerabilidades; control `log4j-core:2.14.1` → 8 avisos (control operativo). `npm audit --audit-level=critical` en `frontend/`: 0 críticas; 12 altas y 24 moderadas transitivas/preexistentes → SEC-018 (Media). `pom.xml` y `package*.json` sin cambios en el diff | e3b72f4 |
| 8 | Seguridad de código | ✅ | Autorización de módulo y alcance con proyección sin email/token/estado (`MailFilterService.java:302-330`, `MailFilterAccountOptionResponse.java:7-11`, `MailFilterController.java:506-549`); CSRF en mutaciones (`mail-filters-api.service.ts:47-79,106-116`); validación de entrada y regex en cliente antes de compilar (`mail-filter.ts:262-291`); errores centralizados (`GlobalExceptionHandler.java:33`, `app.config.ts:26-27`); sin secretos ni datos sensibles en logs/endpoints. Sin desviaciones de spring/angular/testing | e3b72f4 |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | ✅ | `backend/README.md:896-897` documenta `GET /accounts` y `/settings`; `frontend/README.md:535-638` documenta ruta, roles, listado, formulario, vista previa, borrado, i18n de 11 ficheros y Playwright; cliente OpenAPI regenerado (8 ficheros con endpoints y modelos nuevos); `translation-catalog.spec.ts` cubre los 11 ficheros; `docs/api/error-codes.md` sin altas | e3b72f4 |
| 12 | Operación (si aplica) | ✅ | `docker build` + `--no-cache`, `docker compose up -d --wait`/`ps` healthy, readiness 200, reinicio + healthy, `secret-scan.py --base origin/master` 0 secretos, digests fijados verificados (detalle en Operación) | 9f06af4 |
| 13 | Trazabilidad | Pendiente (`review`) | HIST-032 → DESIGN-032/ADR-027 → código → tests → REPORT → PR #26 | — |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| SEC-018 | Media | `npm audit` en `frontend/`: 0 vulnerabilidades críticas, pero 12 altas y 24 moderadas en dependencias transitivas de herramientas/desarrollo (`@angular/cli`, `@angular/build`, `vitest`, `jsdom`, `postcss`, `tar`, `undici`, etc.); preexistentes, `package.json`/`package-lock.json` sin cambios en el diff de HIST-032 | No bloquea el gate 7 (0 críticas); planificar actualización de toolchain en deuda técnica |

Sin hallazgos `DEP-` nuevos en la etapa de Operación.

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna / lista (si alguna cambia una decisión aprobada → reabre G1).

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: número, autor, revisor técnico, ¿distinto del autor?

## Operación (solo si aplica)

Aplica: Feature (`HIST-032`) con dos endpoints nuevos de solo lectura en backend y cambios de frontend; el DESIGN no añade ni modifica ficheros de despliegue (`docker-compose.yml`, `backend/Dockerfile`, `.env.example` sin cambios en el diff).

**Entorno y fuente.** Daemon Docker aislado `dind` (`DOCKER_HOST=tcp://dind:2375`, Docker 27.5.1, Docker Compose v5.8.1), commit `9f06af4`. Build/arranque con `docker compose` proyecto `hist032devops` y variables de prueba en `/tmp/032/compose-vars.txt` (ninguna credencial real). Frontend sin Dockerfile ni servicio compose en el repositorio: build medido con Node 22.24.0 / npm 10.9.9.

**Versiones fijadas.**
- `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` (`backend/Dockerfile:9`) — digest contrastado con `docker buildx imagetools inspect`: coincide con el fijado.
- `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` (`backend/Dockerfile:23`) — digest contrastado: coincide con el fijado.
- `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` (`docker-compose.yml:92`) — digest contrastado: coincide con el fijado.
- Imagen de aplicación `app-house-backend:${APP_IMAGE_TAG}` (`docker-compose.yml:5`), sin `latest`; prueba con `APP_IMAGE_TAG=hist032`; `.env.example:17` fija `APP_IMAGE_TAG=0.1.0`.
- Runtime no root: `USER 10001:10001` (`backend/Dockerfile:41`); `docker image inspect --format '{{.Config.User}}' app-house-backend:hist032` → `10001:10001`.

**Build backend (`dind`).**
- Cacheado: `time docker build --progress=quiet -t app-house-backend:hist032 backend` → 37.960 s; `docker image inspect --format '{{.Size}}' app-house-backend:hist032` → 290150285 B.
- Sin caché (reproducibilidad): `time docker build --no-cache --progress=quiet -t app-house-backend:hist032-nocache backend` → 141.016 s; `docker image inspect --format '{{.Size}}' app-house-backend:hist032-nocache` → 290150285 B (idéntico al build con caché). Capas base idénticas entre ambos builds.
- Entorno de imagen (`docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist032`): solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; sin secretos. `docker history` (sin `--no-trunc`) sin secretos en capas.

**Arranque, salud y recuperación backend.**
- `time docker compose -p hist032devops --env-file /tmp/032/compose-vars.txt up -d --wait` → 21.755 s; `docker compose ... ps` → backend y postgres `healthy`.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18032/actuator/health/readiness` → `{"status":"UP"}`, HTTP 200.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18032/api/v1/ping` → `{"status":"ok"}`, HTTP 200.
- Endpoints nuevos sin sesión: `GET http://dind:18032/api/v1/mail-filters/accounts` → HTTP 401 `UNAUTHENTICATED`; `GET http://dind:18032/api/v1/mail-filters/settings` → HTTP 401 `UNAUTHENTICATED` (rutas registradas; 401 esperado sin autenticación, precedencia del motor de autorización).
- `docker compose ... logs --tail 40 backend` → `Started Application in 13.641 seconds (process running for 14.305)`, catálogo de módulos verificado, sin errores.
- Recuperación: `docker compose ... restart backend` y `docker compose ... up -d --wait` → backend `healthy`; readiness HTTP 200 `{"status":"UP"}`.
- Arranque fallido con configuración inválida: `timeout 60 docker compose -p hist032devops --env-file /tmp/032/compose-vars.txt run --rm --no-deps -e LOGGING_LEVEL_ROOT=ERROR -e SPRING_MAIN_BANNER_MODE=off -e APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES=0 backend` → exit 1 con `app.mail-filters.min-periodicity-minutes (APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES) must be at least 1` (mensaje esperado, sin mostrar el valor).

**Build frontend.** `time npm run build:prod` en `frontend/` → 21.951 s; salida `frontend/dist/app-house-lite-frontend` (1422398 B); chunk lazy `mail-filters-page-component` 71.14 kB. Emite warning de presupuesto del bundle inicial (562.45 kB > 500 kB). No existe Dockerfile ni servicio compose de frontend y el DESIGN no añade ficheros de despliegue; arranque HTTP en `dind` no aplica.

**Secretos y revisión estática.**
- `python3 scripts/secret-scan.py --base origin/master` → `secretos confirmados (patron de token): 0`, `ficheros .env versionados: 0`, 0 lint en líneas añadidas; 7 "a revisar" son valores CSRF de pruebas en `*.spec.ts`/`e2e`, no credenciales reales.
- `python3 scripts/secret-scan.py` (repo completo) → `ficheros .env versionados: 0`; 1 coincidencia preexistente en `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84` (URL inválida de ejemplo `http://user:pass@example.com/cb` en un test), ajena al diff de HIST-032.
- `backend/.dockerignore:13-14` excluye `.env` y `*.env`; `docker-compose.yml:18-28,45-46,95-96` solo referencia variables `${VAR...}` sin valores; `.env.example` sin valores reales ni secretos.
- Puertos/redes: `docker-compose.yml:13` publica backend en `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (loopback por defecto); postgres no publica puertos (`docker-compose.yml:88-112`); red por defecto de Compose.
- Políticas: `restart: unless-stopped` en backend (`docker-compose.yml:72`) y postgres (`docker-compose.yml:105`); healthcheck backend con `wget` a readiness (`docker-compose.yml:66-71`) y postgres con `pg_isready` (`docker-compose.yml:99-104`); `depends_on` con `condition: service_healthy` (`docker-compose.yml:9-11`).
- Endurecimiento: `read_only: true`, `tmpfs`, `cap_drop: [ALL]`, `no-new-privileges` (`docker-compose.yml:75-81`); `apk upgrade` y usuario `10001:10001` (`backend/Dockerfile:29-41`).
- Variables nuevas: ninguna; `APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES` y `APP_MAIL_FILTERS_REGEX_MAX_LENGTH` ya existían (`docker-compose.yml:45-46`, `.env.example:146-151`).
- OSV (informativo; el DESIGN indica que no hay cambios de dependencias ni imágenes): `python3 scripts/osv-check.py /tmp/032/deps.txt` con control `org.apache.logging.log4j:log4j-core:2.14.1` → 8 avisos; 179 coordenadas Maven → 0 vulnerabilidades.
- CI: no hay workflows versionados en `.github/` (solo scripts de `modernize`); no se añade nada fuera del alcance del DESIGN.

**Conclusión gate 12:** cumple (versiones fijadas por digest verificadas, runtime no root, servicios healthy, recuperación comprobada, build `--no-cache` con tamaño idéntico, 0 secretos en el diff y en la imagen).

## Detalle de verificación (solo valores medidos)

**Comandos y medidas (commit `e3b72f4`).**
- Backend: `./mvnw -B -ntp -l /tmp/032/mvn-verify.log verify` → BUILD SUCCESS (03:56 min), 1074 tests, 0 fallos, 0 errores, 0 omitidas; JaCoCo «All coverage checks have been met». `python3 scripts/jacoco-coverage.py`: nuevo/modificado 98,8 % (563/570 líneas, nivel clase); global 97,2 % (7152/7358).
- Frontend: `npm run verify` → `eslint .` OK; Vitest 79 ficheros / 758 tests OK; cobertura global líneas 97,94 % (5474/5589), `features/mail-filters` 98,18 % líneas; `build:prod` OK (initial 562,45 kB, warning de presupuesto informativo). `npm run e2e` → 154 pasadas, 2 omitidas, 0 fallidas; `e2e/mail-filters.spec.ts` 12/12 en `desktop-chromium` y 12/12 en `mobile-chromium`.
- SonarQube (análisis local, proyectos `app-house-backend` y `app-house-lite-frontend`, sin ramas porque Community Build no las soporta): duplicación backend 1,1 % (274 líneas; new 0,47 %), frontend 0,8 % (147 líneas; new 0,38 %); hotspots 0/0. Quality gate ERROR: `new_violations` 7 en backend (todos en ficheros ajenos al diff: `MailAttachmentDownloadService`, `MailAttachment`, `MailboxSettings`, `HttpSessionOAuthStateStore`, `SecurityConfiguration`) y 7 en frontend (5 ajenos al diff; `S2699` en `mail-filters-page.component.spec.ts:639` y `mail-filter-preview-dialog.component.spec.ts:313`, falsos positivos porque ambos tests afirman con `httpMock.expectNone`); `new_coverage` frontend 0,0 por falta de lcov en el proyecto (la cobertura se mide con Vitest). No es un gate de FRAMEWORK; no hay hallazgos de seguridad.
- Secretos: `python3 scripts/secret-scan.py --base origin/master` → 0 confirmados, 0 `.env` versionados, 0 lint; 7 literales de token CSRF en tests. Sin cambios en ficheros de despliegue/secretos.
- Dependencias: OSV con `/tmp/032/deps.txt` (manifiestos sin cambios vs base) → 179 coordenadas, 0 vulnerabilidades, control log4j con 8 avisos. `npm audit --audit-level=critical` → 0 críticas (36 totales: 12 altas, 24 moderadas; SEC-018).

**Criterios de aceptación (CA1–CA14).**
| CA | Evidencia |
|---|---|
| 1 | `npm run verify` en `frontend/` OK (lint, 758 tests, build:prod). |
| 2 | `frontend/src/app/app.routes.ts:135-140` hija lazy `filtros` en `mantenimiento` con `moduleAccessGuard('mail-filters')`; `core/menu/menu-config.ts:54-55` apunta a `/mantenimiento/filtros`; `app.routes.spec.ts`, `menu.service.spec.ts`; e2e «hides the menu entry…» y «lists mail filters from the menu…». |
| 3 | `mail-filters-page.component.ts:119-270` filtros por cuenta/estado y tabla/tarjetas con columnas nombre/cuenta/grupo/procesador/periodicidad/estado e interruptor solo `ADMIN`; specs «loads accounts and filters in parallel…», «renders cards instead of a table on mobile», «queries the server when filters and pagination change…», «activates and deactivates without optimistic updates…»; e2e de listado, filtros, paginación y activar/desactivar. |
| 4 | `mail-filter-form-dialog.component.ts` (nombre, descripción, cuenta con grupo informativo, procesador, periodicidad, criterios, aviso de alta inactiva, `version` al editar); specs «loads catalogs in parallel and creates an inactive filter without active field» y «initializes edit mode…»; e2e de alta y edición con `version`. |
| 5 | `mail-filter.ts:262-291` valida al menos un criterio, longitudes y regex (longitud antes de compilar); specs de criterios/regex; form spec «maps validation field errors and silenced codes to their fields» (`INVALID_REGEX`); e2e «validates criteria, lengths, regex pattern and periodicity minimum before creating». |
| 6 | `MailFiltersApiService.processors()` sobre `GET /processors`; form spec «initializes edit mode, warns about a missing processor…» y mapeo `PROCESSOR_NOT_FOUND`; e2e «edits a filter with a missing processor warning…». |
| 7 | `mail-filter.ts` conversión y validación de periodicidad por unidades con mínimo; specs «converts minutes, hours and days with safe integer arithmetic», «validates required, invalid and minimum periodicity», «formats legible periodicity labels»; form spec «validates required fields and periodicity minimum before sending» y mapeo `INVALID_PERIODICITY`; e2e de mínimo. |
| 8 | `MailFilterPreviewDialogComponent` sobre `GET /{id}/matches` paginado; preview spec «loads matches with default pagination…without snippet», «requests the next page…», «shows an error state and retries…»; form spec «initializes edit mode… opens preview»; e2e «shows page preview…» y guía de vista previa en alta. |
| 9 | Form spec de mapeo `MAIL_FILTER_NAME_DUPLICATED`; backend `MailFiltersApiIntegrationTest.duplicateNamesArePerAccountCaseInsensitiveAndIdenticalCriteriaAllowed`; e2e «creates an inactive filter with duplicate name feedback and accepts identical criteria with another name». |
| 10 | `mail-filters-page.component.ts` consulta `GET /{id}/summary` antes de borrar y adapta el mensaje; page specs de borrado con/sin histórico, resumen fallido y cancelación; e2e «deletes filters with and without history using the adapted confirmation». |
| 11 | Page specs «shows a read-only notice and hides write actions for READER users», «opens the edit/create/preview dialog…», «navigates to not found…»; e2e «READER sees a read-only view…», «hides the menu entry…», «navigates to not-found…» y enlace `href="/mantenimiento/filtros/1/ejecuciones"`. |
| 12 | Form spec «reloads the latest filter on OPTIMISTIC_LOCK_CONFLICT and keeps the dialog open»; `OPTIMISTIC_LOCK_RELOAD` en `mail-filter-form-dialog.component.ts:1049`; e2e «reloads the latest filter data on optimistic lock conflict…». |
| 13 | Playwright `e2e/mail-filters.spec.ts` en escritorio y móvil con API simulada, axe (`AxeBuilder`), foco/teclado y sin desbordamiento a 360 px; 24/24 pruebas pasan. |
| 14 | Cobertura ≥ 80 % (backend 98,8 %, frontend `mail-filters` 98,18 %); i18n en `public/i18n/{es,en}/mail-filters.json` con `translation-catalog.spec.ts` (11 ficheros) y claves esperadas; secret-scan 0 secretos. |

**Seguridad y estándares (lectura del diff).**
- Backend: endpoints nuevos autorizados por `DeclaredModule.MAIL_FILTERS` y alcance visible (`MailFilterService.java:302-330`), DTOs de solo lectura sin email/token/estado (`MailFilterAccountOptionResponse.java:7-11`, `MailFilterLimitsResponse.java:7-9`), consulta acotada por `GroupScopeSpecification` (`MailAccountPersistenceAdapter.java:78-86`), nombres de grupo por grupo distinto (`GroupNameLookupAdapter.java:24-38`); controller sin lógica de negocio ni SQL (`MailFilterController.java:506-549`); constructor injection; `@RestControllerAdvice` global (`GlobalExceptionHandler.java:33`); OpenAPI anotado y README actualizado; ADR-027 presente.
- Frontend: componentes standalone con OnPush y signals, Reactive Forms y Material; llamada HTTP encapsulada en `MailFiltersApiService`; CSRF en POST/PUT/DELETE (`mail-filters-api.service.ts:47-79,106-116`); errores centralizados por `errorInterceptor`/`GlobalErrorHandler` (`app.config.ts:26-27`) y `shouldCloseDialogOnError`; tipado estricto sin `any` en las fuentes nuevas; lazy loading en ruta; textos por i18n; sin secretos ni datos sensibles en logs. Sin desviaciones de `spring.md`, `angular.md` ni `testing.md`.

## Historial

- it.1 (2026-12-28): verify OK; gates 1–8 y 11 cumplidos (9–10 n.a. Feature, 12 reutilizado de devops en 9f06af4, 13 pendiente de review); hallazgo abierto SEC-018 (Media) por dependencias npm preexistentes; sin Críticos/Altos.
