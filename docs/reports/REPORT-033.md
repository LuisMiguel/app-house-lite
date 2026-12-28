# REPORT-033

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-033 (Pantalla de ejecuciones de filtros, estados y reprocesos) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | _(pendiente de review)_ |
| **Verificado (ver Gates)** | _(pendiente de verify y review)_ |
| **Debes mirar tú** | _(pendiente de review)_ |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-033.md` · Loop: Feature (modo Completo) · DESIGN: `docs/design/DESIGN-033.md` · Rama: `feature/hist-033-filter-executions` · PR: #27 · Commit medido: `68cfa26` · Iteraciones: dev 2, devops 1, verify 1, review 0

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `npm run verify` en `frontend/` (exit 0): `eslint .` sin errores + `ng build --configuration production` «Application bundle generation complete. [22.167 seconds]» (aviso informativo de presupuesto 562.76 kB > 500 kB; límite de error 1 MB no superado); `ng test --configuration ci` compila 81 ficheros | `68cfa26` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | `npm run verify`: `Test Files 81 passed (81)`, `Tests 818 passed (818)`, 0 fallidas; `npm run e2e -- e2e/mail-filters-executions.spec.ts`: `18 passed (55.3s)` (9 casos × escritorio/móvil), 0 fallidas | `68cfa26` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | Vitest v8 en `npm run test:ci`: `filter-executions-page.component.ts` líneas 96.01 % (554/577), ramas 90.38 %, funciones 97.89 %, sentencias 96.58 %; `mail-filter-executions.ts` 100 %; `mail-filters-api.service.ts` 100 %; `confirm-dialog.component.ts` 100 %; global informativa: líneas 97.79 % (6117/6255), sentencias 97.86 %, ramas 93.83 %, funciones 97.67 %. Sonar `new_coverage` 0.0 (lcov no emparejado por Sonar; no es la fuente de este gate) | `68cfa26` |
| 4 | Duplicación | ✅ | MCP SonarQube `app-house-lite-frontend` (scanner 6.2.1, SCM rev `68cfa26`, working dir `/tmp/HIST-033/scannerwork`): `duplicated_lines_density` 0.8 % (147 líneas, 13 bloques, 9 ficheros), `new_duplicated_lines_density` 0.3831 %, ambos ≤ 5 % | `68cfa26` |
| 5 | Criterios de aceptación | ✅ | CA1–CA11 con evidencia en Detalle de verificación (código, unitarias, e2e 18/18) | `68cfa26` |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base origin/master`: 0 secretos confirmados, 0 ficheros `.env` versionados, 6 literales de fixtures de test, 0 lint; `python3 scripts/secret-scan.py` (1207 ficheros): 1 coincidencia en fixture preexistente no tocado `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84` (`http://user:pass@example.com/cb`, URL inválida de prueba); Sonar security hotspots 0 (nuevos 0); Operación sin secretos en imagen (`11dd5c2`) | `68cfa26` |
| 7 | Vulnerabilidades críticas | ✅ | `npm audit` en `frontend/`: 0 critical (12 high y 24 moderate totales; `--omit=dev`: 0 high/critical y 3 moderate); manifiestos sin cambios vs base (`git diff --stat origin/master..HEAD -- frontend/package.json frontend/package-lock.json backend/pom.xml` vacío), sin OSV aplicable; vulnerabilidades preexistentes no introducidas por el diff | `68cfa26` |
| 8 | Seguridad de código | ✅ | Lectura con fichero:línea: guarda de rol, validación/normalización de entrada, CSRF en POST, errores centralizados, sin datos sensibles en logs/UI; 0 issues Sonar en ficheros del diff; solo lectura `READER` verificada por unitarias y e2e (detalle en Seguridad) | `68cfa26` |
| 9 | Regresión (Bugfix) | n.a. | Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Feature | — |
| 11 | Documentación | ✅ | `frontend/README.md` actualizado (+90/-8) con ruta/roles, pantalla, i18n y pruebas; grep confirma `filtros/:id/ejecuciones`, `filter-executions-page.component.ts` y `mail-filters-executions.spec.ts`; `backend/README.md` sin cambios (`git diff --stat` vacío), coherente con DESIGN; `errors.json` sin cambios | `68cfa26` |
| 12 | Operación | ✅ | `docker build`, `docker compose`, `curl /actuator/health` y comprobaciones estáticas en `dind` (detalle en Operación) | `11dd5c2` |
| 13 | Trazabilidad | _(pendiente de review)_ | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna.

## Trazabilidad y PR

Origen `HIST-033` → `DESIGN-033` → código/tests en `11dd5c2` → `REPORT-033` → PR #27. PR: #27, revisor técnico pendiente de review.

## Operación (solo si aplica)

Feature ⇒ `devops` aplica siempre. El cambio es solo frontend (pantalla de ejecuciones, ruta guarded, i18n y pruebas); no se modifican `Dockerfile`, `docker-compose.yml`, dependencias ni configuración. Mediciones realizadas el 2026-12-28 en el daemon `dind` (`DOCKER_HOST=tcp://dind:2375`) con Docker cliente 29.10.2 / servidor 27.5.1 y Docker Compose v5.8.1. Proyecto Compose aislado `hist033devops`, puerto de prueba `18033`, variables de prueba solo en `/tmp/HIST-033/compose-vars.txt` (fuera del repo).

### Versiones fijadas

- Backend: `docker-compose.yml:5` usa `image: app-house-backend:${APP_IMAGE_TAG:-0.1.0}` (etiqueta explícita, nunca `latest`); construido y probado como `app-house-backend:hist033` (`sha256:241e1aced0fb2c25c233dd3f15294deabd4d9625b075fea5fbed07a26c6df4e5`). Base de build y runtime fijadas por digest en `backend/Dockerfile:9` y `backend/Dockerfile:23`.
- PostgreSQL: `docker-compose.yml:92` fija `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`; `docker manifest inspect postgres:17.6-alpine@sha256:ef257d85…` devolvió exit 0 (índice multiarquitectura resuelto; manifiesto amd64 `sha256:747d5ed1…`). Imagen local `postgres:17.6-alpine` ID `d741b376874687de90374fd34f55c6b2760e8f7bd7e4ae5cd47f50757fc08cf8`, tamaño 278 212 934 B.
- OSV: consulta de control única a `POST https://api.osv.dev/v1/querybatch` con `org.apache.logging.log4j:log4j-core` 2.14.1 (Maven) devolvió 8 avisos (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`, `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, `GHSA-jfh8-c2jp-5v3q`, `GHSA-p6xc-xr62-6r2g`, `GHSA-vc5p-v9hr-52mj`), por lo que la consulta es fiable. Según `DESIGN-033` no hay dependencias nuevas ni cambios de Docker, por lo que OSV de dependencias no aplica en esta historia; la imagen de runtime es la misma (`241e1aced0fb…`, idéntica a `app-house-backend:hist032-nocache`).

### Build backend reproducible

- `time docker build --progress=quiet -t app-house-backend:hist033 backend` → `real 0m16.348s`, imagen `sha256:241e1aced0fb2c25c233dd3f15294deabd4d9625b075fea5fbed07a26c6df4e5`, tamaño `290150285` B, usuario `10001:10001`.
- `time docker build --progress=quiet --no-cache -t app-house-backend:hist033-repro backend` → `real 2m1.565s`, exit 0, imagen `sha256:0627ef6a8e17efaa5313551876d2e20f45b6e4c601c05e3afd993710b6131220`, tamaño idéntico `290150285` B y usuario `10001:10001`. El `sha256` del `/app/app.jar` difiere entre builds (`d951ee65…` frente a `a73b8073…`): el rebuild sin caché es reproducible en tamaño y comportamiento, pero no byte a byte (metadatos de empaquetado del JAR; backend sin cambios en esta historia).
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist033` → solo variables base de la imagen (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`); sin secretos.

### Build frontend (producción)

- `time npm run build:prod` en `frontend/` → exit 0, `real 0m18.056s` (compilación Angular 15.394 s), salida en `frontend/dist/app-house-lite-frontend`. Chunk lazy de la nueva pantalla `filter-executions-page-component` = 38.69 kB raw / 7.63 kB estimados. Bundle inicial 562.76 kB raw (146.02 kB estimados); aviso no bloqueante de presupuesto Angular: supera 500 kB en 62.76 kB. Sin error de compilación.

### Arranque, salud y tamaños

- `time docker compose -p hist033devops --env-file /tmp/HIST-033/compose-vars.txt up -d --wait --no-build` → `real 0m16.885s`; `postgres` y `backend` en `healthy`.
- `docker compose -p hist033devops --env-file /tmp/HIST-033/compose-vars.txt ps` → `hist033devops-backend-1` (`app-house-backend:hist033`, `Up ... (healthy)`, `0.0.0.0:18033->8080/tcp`) y `hist033devops-postgres-1` (`postgres:17.6-alpine@sha256:ef257d85…`, `Up ... (healthy)`, `5432/tcp` sin puerto publicado).
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18033/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`, `HTTP 200`. `curl … http://dind:18033/actuator/health/readiness` → `{"status":"UP"}`, `HTTP 200`.
- Tamaños: imagen backend `290150285` B; contenedor backend `sizeRw=0`, `sizeRootFs=290150285`; contenedor postgres `sizeRw=63`, `sizeRootFs=278212997`.
- Recuperación: `docker compose … restart backend` → `real 0m2.280s`; el contenedor reinició (`started=2026-12-28T17:25:05.221849537Z`), el health check pasó de fallo (`Connection refused`) a `healthy` con primer éxito a las `17:25:20.835Z` (~15.6 s); `curl /actuator/health` volvió a responder `HTTP 200` y `status=UP`, `restarts=0`.
- Arranque fallido con configuración inválida (una sola llamada): `timeout 60 docker compose -p hist033devops --env-file /tmp/HIST-033/compose-vars.txt run --rm --no-deps -e LOGGING_LEVEL_ROOT=ERROR -e SPRING_MAIN_BANNER_MODE=off -e APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS=0 backend` → exit 1 con el mensaje esperado `app.mail-filters.execution.max-attempts (APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS) must be at least 1`.
- Limpieza: `docker compose -p hist033devops --env-file /tmp/HIST-033/compose-vars.txt down` eliminó contenedores y red del proyecto de prueba; volúmenes no borrados (`down` sin `-v`) y sin `prune`.

### Comprobaciones estáticas y secretos

- Fix de versiones: `docker-compose.yml:5` (tag backend explícito), `docker-compose.yml:92` (postgres con digest), `backend/Dockerfile:9` y `backend/Dockerfile:23` (imágenes base con digest).
- Endurecimiento: `backend/Dockerfile:41` (`USER 10001:10001`, no root); `docker-compose.yml:75` (`read_only: true`), `:76-77` (`tmpfs`), `:78-79` (`cap_drop: ALL`), `:80-81` (`no-new-privileges`).
- Red y puertos: `docker-compose.yml:13` publica backend en `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080`; `docker-compose.yml:88-96` no publica puertos de postgres; red interna del proyecto; volúmenes nombrados `:64-65` y `:97-98`, declarados en `:114-116`.
- Salud y reinicio: `docker-compose.yml:9-11` (`depends_on` con `condition: service_healthy`), `:66-71` (healthcheck backend `/actuator/health/readiness`), `:99-104` (healthcheck postgres `pg_isready`), `:72` y `:105` (`restart: unless-stopped`), `:82-86` y `:108-112` (logging acotado).
- Secretos en repo/config estática: `grep` sobre `backend/src`, `frontend/src`, `frontend/public`, `docker-compose.yml` y `backend/Dockerfile` → sin secretos reales; en `backend/src/test` solo aparecen constantes de prueba (p. ej. `backend/src/test/java/com/apphouse/mailbox/application/service/MailAttachmentSchedulerIntegrationTest.java:111-112`, `backend/src/test/java/com/apphouse/mailbox/api/MailAttachmentDownloadApiIntegrationTest.java:110-111`, `backend/src/test/java/com/apphouse/mailbox/api/MailSyncApiIntegrationTest.java:81-82`, `backend/src/test/java/com/apphouse/mailfilters/api/MailFilterExecutionApiIntegrationTest.java:108-109` y `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:103`, valores ficticios de fixtures); búsqueda de claves privadas/tokens Google/GitHub/Slack en el árbol → 0 coincidencias. `docker-compose.yml:18-28` y `:94-96` solo interpolan variables por entorno; `.env.example` deja vacías las credenciales (`:32-49`); `.gitignore:3-4` ignora `.env`; `backend/.dockerignore:12-14` excluye `.env` y `*.env` del contexto de build.
- Secretos en imagen: `docker image inspect --format '{{json .Config.Env}}'` sin secretos (ver arriba); `docker history app-house-backend:hist033` sin `ARG`/`ENV` ni capas con credenciales; capa de aplicación solo `COPY` del JAR.

### Pendiente / no medido

- `verify` debe cerrar los gates 1-5, 7, 8 y 11 (y el cierre de 6 con Sonar); `review` la ficha G2 y trazabilidad.
- El aviso de presupuesto de bundle inicial de Angular (562.76 kB > 500 kB) es informativo y no bloquea el build.

## Detalle de verificación (solo valores medidos)

### Calidad (verify · commit `68cfa262ae4d16281b8bd9c37c091b82132b8458`)

- **Gate 1 · Compila:** `npm run verify` en `frontend/` → exit 0; `eslint .` sin salida; `ng test --configuration ci` compila 81 ficheros; `ng build --configuration production` → `Application bundle generation complete. [22.167 seconds]`, salida en `dist/app-house-lite-frontend`. Aviso informativo de presupuesto Angular: bundle inicial 562.76 kB > 500 kB (límite de error 1 MB no superado); chunk lazy `filter-executions-page-component` 38.69 kB. Sin errores de compilación.
- **Gate 2 · Pruebas:** `npm run verify` → `Test Files 81 passed (81)`, `Tests 818 passed (818)`, `Duration 52.55s`, 0 fallidas. `npm run e2e -- e2e/mail-filters-executions.spec.ts` → `18 passed (55.3s)` (9 casos en `desktop-chromium` y 9 en `mobile-chromium`), 0 fallidas. No se reejecutó la suite e2e completa; el spec nuevo y relevante se ejecutó completo. Rerun `npx ng test --configuration ci --coverage-reporters lcov` → `81 passed`, `818 passed` y `lcov.info` generado.
- **Gate 3 · Cobertura nuevo/modificado:** salida de cobertura Vitest v8 (`npm run test:ci`) y `coverage-summary.json`: `filter-executions-page.component.ts` 96.01 % líneas (554/577), 90.38 % ramas (235/260), 97.89 % funciones (93/95), 96.58 % sentencias (678/702); `mail-filter-executions.ts` 100 % (78/78 líneas, 76/76 ramas, 27/27 funciones, 81/81 sentencias); `mail-filters-api.service.ts` 100 % (41/41 líneas, 21/21 ramas, 29/29 funciones, 46/46 sentencias); `confirm-dialog.component.ts` (modificado) 100 %. Global informativa: líneas 97.79 % (6117/6255), sentencias 97.86 % (7376/7537), ramas 93.83 % (3502/3732), funciones 97.67 % (1219/1248). Gate ≥ 80 % cumplido con la fuente de cobertura de Vitest (`--code-coverage`/`coverage-summary.json`). Nota de fuente: SonarQube informa `coverage`/`new_coverage` 0.0 pese a analizar `lcov.info`; no se usa como medida de gate 3.
- **Gate 4 · Duplicación:** `/tmp/HIST-024/scanner/sonar-scanner-6.2.1.4610-linux-x64/bin/sonar-scanner` en `frontend/` con `-Dsonar.projectKey=app-house-lite-frontend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.sources=src -Dsonar.tests=src,e2e -Dsonar.exclusions='**/*.spec.ts,src/app/core/api/generated/**' -Dsonar.test.inclusions='**/*.spec.ts' -Dsonar.javascript.lcov.reportPaths=coverage/app-house-lite-frontend/lcov.info -Dsonar.working.directory=/tmp/HIST-033/scannerwork` → `ANALYSIS SUCCESSFUL`, `SCM revision ID '68cfa262ae4d16281b8bd9c37c091b82132b8458'`. Medidas MCP `sonarqube` (`app-house-lite-frontend`): `duplicated_lines_density` 0.8 % (147 líneas, 13 bloques, 9 ficheros), `new_duplicated_lines_density` 0.3831 %, `ncloc` 16434; `search_duplicated_files` agrupa `mail-filters-api.service.ts` con 14 líneas duplicadas (11.9 %) en el bloque `withCsrf`/`resolveCsrfToken` (líneas ~170-184) compartido con `groups-api.service.ts`, `mailbox-api.service.ts` y `users-api.service.ts` (patrón preexistente). Complejidad 2138, cognitiva 1004 (informativo). Quality Gate Sonar `ERROR` solo por `new_coverage` 0.0 (ver nota arriba) y `new_violations` 7; los 8 issues abiertos están en ficheros fuera del diff (`mail-filters-page.component.spec.ts:639`, `mail-filter-preview-dialog.component.spec.ts:313`, `mail-messages-page.component.spec.ts:732`, `audit-diff.ts:31,78`, `pending-users.service.spec.ts:185`, `csrf.interceptor.spec.ts:69`, `app-icons.service.ts:40`); consulta de issues filtrada por los ficheros nuevos/modificados → 0 issues; security hotspots 0 (nuevos 0). `new_duplicated_lines_density` en `OK`.
- **Gate 5 · Criterios de aceptación (HIST-033 CA1–CA11):**
  - **CA1:** `npm run verify` exit 0 (gate 1/2).
  - **CA2:** ruta hija lazy `filtros/:id/ejecuciones` con `canActivate: [moduleAccessGuard('mail-filters')]` en `frontend/src/app/app.routes.ts:148-150`; enlace «Ejecuciones» del listado en `frontend/src/app/features/mail-filters/mail-filters-page.component.ts:250,351,781-782` vía `mail-filter.ts:661`; unitarias `app.routes.spec.ts` (id enlazado, `/forbidden` sin rol, `/not-found` 404) y e2e (navegación desde listado y `NO_ACCESS` → `/forbidden`).
  - **CA3:** resumen superior en `filter-executions-page.component.ts:227-272` (filtro, periodicidad, última ejecución o «Nunca», estado en curso `role="status"`, contadores `PENDING`/`PROCESSED`/`ERROR`/`FAILED`); unitarias `filter-executions-page.component.spec.ts:264,322` y e2e de resumen/contadores.
  - **CA4:** pestaña «Correos» (`filter-executions-page.component.ts:281-511`), `executions()` con `status`/`page`/`size`, filtro que resetea página (`:999-1003`), tabla escritorio y tarjetas `<dl>` móvil, estado texto+tono, error completo y próximo intento; unitarias `:428,453,478` y e2e (filtro `status=ERROR`, sin desbordamiento 360 px).
  - **CA5:** pestaña «Histórico» (`:514-650`), carga perezosa al seleccionar (`:1017-1022`), paginación de servidor, fin vacío en curso y conservación de estado de «Correos»; unitarias `:495,569` y e2e de histórico.
  - **CA6:** acciones `ADMIN` con confirmación (`:178-206`, `:1038-1111`) y avisos; `READER` sin acciones de escritura y aviso de solo lectura (`:210-214`, `canWrite` `:886`); unitarias `:598,639,684,713` y e2e de roles/confirmaciones/CSRF.
  - **CA7:** error completo mostrado (`:382-388`, `:471-473`) y reproceso individual con confirmación que identifica el correo (`:486-496`, `:1113-1146`); e2e `LONG_ERROR` y reproceso del correo 102.
  - **CA8:** refresco manual (`:154-176`, `:1033-1036`, `:1327-1372`) y auto-refresco cada 5 s solo con `summary.running` y toggle activo, cancelado al desactivar/cambiar a `false`/destruir (`:896-901`, `:1435-1459`); unitarias con temporizadores falsos y destrucción `:867,943,976,987,1016`.
  - **CA9:** `409 FILTER_RUN_IN_PROGRESS` y demás códigos por interceptor (`error.interceptor.ts:71-123`, `notification.service.ts:14-16`), 401/403/404 a pantalla uniforme; 409 recarga resumen sin éxito falso (`:108-114`, `:1427-1431`); id inválido → `/not-found` (`:903-907`); unitarias `:256,398,809` y e2e de 409 y 404.
  - **CA10:** unitarias nuevas/actualizadas en `mail-filters-api.service.spec.ts`, `mail-filter-executions.spec.ts`, `filter-executions-page.component.spec.ts`, `app.routes.spec.ts`, `translation-catalog.spec.ts`, `confirm-dialog.component.spec.ts`; Playwright `e2e/mail-filters-executions.spec.ts` con API simulada, escritorio y móvil, axe (`serious`/`critical`), 360 px y foco visible: 18/18 pasadas en esta verificación.
  - **CA11:** cobertura de código nuevo/modificado ≥ 96 % en líneas (gate 3); todos los textos por i18n con estructura es/en comprobada en `translation-catalog.spec.ts` y claves nuevas en `public/i18n/{es,en}/mail-filters.json`; 0 secretos confirmados en líneas añadidas (gate 6).
- **Gate 11 · Documentación:** `frontend/README.md` (+90/-8) documenta ruta/roles, resumen, pestañas, acciones y confirmaciones, refresco, i18n y pruebas; `grep` confirma `filtros/:id/ejecuciones`, `filter-executions-page.component.ts` y `mail-filters-executions.spec.ts`; `backend/README.md` sin cambios (`git diff --stat origin/master..HEAD -- backend/README.md` vacío) y `errors.json` sin altas, conforme a DESIGN-033.
- **Operación vigente:** `git diff --stat 11dd5c2..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore backend/pom.xml .env.example frontend/package.json frontend/package-lock.json frontend/angular.json frontend/playwright.config.ts` vacío ⇒ la sección Operación de `devops` (medida en `11dd5c2`) corresponde al commit actual de los ficheros de despliegue. El árbol mantiene `utils/` sin seguimiento (no forma parte del diff ni del commit).
- **Observaciones informativas:** aviso de presupuesto del bundle inicial (preexistente); Sonar Quality Gate `ERROR` por condiciones ajenas al diff; `npm audit` reporta vulnerabilidades en dependencias de desarrollo/transitivas preexistentes sin cambios de manifiestos. Sin hallazgos nuevos ni Crítico/Alto/Medio/Bajo abiertos de verify.

### Seguridad (verify · commit `68cfa262ae4d16281b8bd9c37c091b82132b8458`)

- **Gate 6 · Secretos:** `python3 scripts/secret-scan.py --base origin/master` → alcance líneas añadidas vs merge-base `16a237a`: 0 ficheros `.env` versionados, 0 secretos confirmados, 6 literales de fixtures de test (`frontend/e2e/mail-filters-executions.spec.ts:18` `CSRF_TOKEN` y `frontend/src/app/features/mail-filters/mail-filters-api.service.spec.ts:451,467,489,512,524` cookies `XSRF-TOKEN` de prueba), 0 lint en líneas añadidas. `python3 scripts/secret-scan.py` sobre 1207 ficheros versionados: 1 coincidencia en fixture preexistente no incluido en el diff `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84` (`http://user:pass@example.com/cb`, una URL inválida de prueba en una lista de valores rechazados; falso positivo). SonarQube `security_hotspots` 0 / `new_security_hotspots` 0. Sin secretos en imagen/entorno en la medición de `devops` (`11dd5c2`).
- **Gate 7 · Vulnerabilidades críticas:** `npm audit` en `frontend/` → 0 `critical` (12 `high`, 24 `moderate` totales); `npm audit --omit=dev` → 0 `critical`/0 `high`, 3 `moderate` (cadena `@jsverse/transloco` → `glob`/`minimatch`). `git diff --stat origin/master..HEAD -- frontend/package.json frontend/package-lock.json backend/pom.xml` vacío ⇒ no se introducen dependencias ni vulnerabilidades en esta historia; según DESIGN-033 no aplica consulta OSV de dependencias. Gate 7 cumple (0 críticas); el resto queda como observación de dependencias preexistentes fuera del diff.
- **Gate 8 · Seguridad de código:**
  - **Autorización y roles:** ruta protegida con `moduleAccessGuard('mail-filters')` (`frontend/src/app/app.routes.ts:148-150`); acciones de escritura condicionadas a `canWrite()` (`filter-executions-page.component.ts:886,1038-1092,1113-1122` y plantilla `:178-206,486-496`); `READER` ve aviso de solo lectura (`:210-214`) y el e2e confirma solo peticiones `GET` (`frontend/e2e/mail-filters-executions.spec.ts:806`). El backend ya exige rol `READER`/`ADMIN` según contrato HIST-023.
  - **Validación de entrada y salida:** `parseFilterRouteId` valida entero positivo de ruta (`mail-filter-executions.ts:276-282`), usado en `filter-executions-page.component.ts:882,903-907`; normalización descarta filas/estados/ids inválidos (`mail-filter-executions.ts:122-246`); filtro de estado solo acepta valores del catálogo (`component.ts:104-106,999-1003`). No hay `innerHTML`, `bypassSecurityTrust`, `eval` ni logs en la feature (grep y lint de `secret-scan` 0); los datos se renderizan con interpolación Angular escapada.
  - **CSRF en mutaciones:** `MailFiltersApiService.run/reprocess/reprocessMessage` usan `withCsrf`/`resolveCsrfToken` y envían `X-XSRF-TOKEN` (`frontend/src/app/features/mail-filters/mail-filters-api.service.ts:148-183`); pruebas unitarias `mail-filters-api.service.spec.ts:450-535` y e2e verifican el header y el `ping` de refresco.
  - **Errores centralizados:** `error.interceptor.ts:71-123` gestiona 401/403/404 con navegación uniforme y el resto por `errors.<CODE>` (incluido 409 no optimista, línea `120-121`), `notification.service.ts:14-16`; el componente delega 401/403/404 con `shouldCloseDialogOnError` (`group-dialog-errors.ts:5-21`) y en 409 recarga resumen sin mostrar éxito (`filter-executions-page.component.ts:108-114,1427-1431`); las confirmaciones se cierran antes del POST.
  - **Datos sensibles:** no se muestran cuerpos de correo, tokens ni credenciales; solo asunto/remitente/fecha/estado/intentos/último error y próximo intento requeridos por CA4/CA7; sin `console.log`/`debugger` (grep y `secret-scan` 0); e2e comprueba ausencia de sesión en Web Storage (`expectNoSessionInWebStorage`). 0 issues Sonar en los ficheros del diff.

## Historial

- it.1 (2026-12-28): devops OK; build reproducible en tamaño (290 150 285 B), frontend prod OK con aviso de presupuesto, compose healthy, health 200, recuperación verificada y 0 secretos; REPORT creado con sección Operación.
- it.2 (2026-12-28): verify 1 OK; gates 1-8 y 11 cumplidos en `68cfa26` (`npm run verify` 818/818, e2e nuevo 18/18, cobertura nuevo ≥96 % líneas, duplicación 0.8 % global / 0.3831 % nuevo, 0 secretos añadidos, 0 vulnerabilidades críticas, 0 issues Sonar en el diff); sin hallazgos nuevos; Operación de `devops` vigente (`git diff --stat 11dd5c2..HEAD` de despliegue vacío).
