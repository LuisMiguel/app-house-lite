# REPORT-028

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-028 (pantalla de usuarios: aprobación y roles por módulo) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Rechazado** — `REV-027` (Media): no existe PR abierta para la rama (requisito de entrada y último eslabón del gate 13) y, con ella, falta la revisión técnica por persona distinta del autor. Retorno a `dev`/persona para publicar y abrir/actualizar la PR con este REPORT y asignar revisor técnico. El resto está verificado y sin Crítico/Alto; una vez exista la PR con revisor, la recomendación sería **Aprobado con observaciones** (`REV-027` cerrado; SEC-016 Media y VAL-023, VAL-024, SEC-017, DEP-009 Bajas, con acción planificada). |
| **Verificado (ver Gates)** | Gates 1–8 y 11 ✅ y 12 ✅ en `de2ad4c` (código verificado `d2058f6`; Operación sin cambios de artefactos hasta `de2ad4c`); 9–10 n.a. (Feature); cobertura nuevo/modificado 99,2 % backend y 95,6 % frontend (`new code`); e2e 72/72. Reverificación de review: `git diff --stat de2ad4c..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (solo cambió este REPORT entre `de2ad4c` y `e0ddf57`). Gate 13 ❌ por ausencia de PR (`REV-027`). Hallazgos abiertos: REV-027 y SEC-016 (Media) y VAL-023, VAL-024, SEC-017, DEP-009 (Bajas); sin Crítico/Alto. |
| **Debes mirar tú** | 1) `REV-027` (Media): publicar la rama (con confirmación) y abrir la PR enlazando HIST-028, DESIGN-028 y REPORT-028, y después asignar un revisor técnico distinto del autor (sin PR no se cumple el gate 13 ni la Definition of Done). 2) Decidir si aceptas la desviación documentada: `GET /api/v1/groups/tree` sin `groups` ni `users` devuelve `404` (ADR-015) en lugar del `403` que citaba DESIGN-028, sin impacto en CA ni cambio de contrato/código de error. 3) Aprobar en G2 las acciones planificadas de SEC-016 (Media) y VAL-023, VAL-024, SEC-017, DEP-009 (Bajas), todas preexistentes o de deuda técnica y no bloqueantes. |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | La persona que aprueba · 2026-12-27 · distinto de quien generó el cambio: Sí · **Aprobado** (respuesta explícita: «Aprobado, ya esta creada la pr»; PR #20 creada por la persona tras la recomendación de review) |

## Metadatos

Origen `docs/backlog/HIST-028.md` · Loop Feature · Modo Completo · DESIGN `docs/design/DESIGN-028.md` · Rama `feature/hist-028-gestion-usuarios` · PR pendiente · Commit verificado `de2ad4c` (código `d2058f6`; Operación medida en `d2058f6`, artefactos de despliegue sin cambios hasta `de2ad4c`) · Iteraciones: dev — (ver etapas previas), verify 1, devops 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | Backend `./mvnw -B -ntp verify` → `BUILD SUCCESS`; frontend `npm run verify` OK (lint, `ng build --configuration production` OK; aviso informativo de presupuesto `559,70 kB > 500 kB`, `VAL-024`) | `de2ad4c` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | Backend 1062 pruebas, 0 fallos/errores/omitidos; frontend Vitest 406 pruebas; Playwright `npm run e2e` 72 passed (incluye 20 de `users.spec.ts`: 10 casos × escritorio/móvil) | `de2ad4c` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | Backend JaCoCo nuevo/modificado 99,2 % (372/375) ≥80 %, global 97,2 % (GroupController 98,4 %, GroupManagementService 100 %, UserAdministrationController 97,0 %, DTOs/mapper 100 %, UserPersistenceAdapter 100 %); frontend Sonar `new_coverage` 95,6 % (2395 líneas nuevas, 68 sin cubrir), global 97,81 % stmts / 97,91 % líneas, `features/users` 96,27 % stmts / 95,9 % líneas, `core/users-pending` 100 % líneas | `de2ad4c` |
| 4 | Duplicación | ✅ | Sonar: backend 1,1 % global (preexistente), clases tocadas sin duplicación relevante; frontend 0,4 % global, 0,15851 % `new code` (28 líneas: 14 `groups-api.service.ts` + 14 `users-api.service.ts`); ambos ≤5 %. QG frontend en ERROR solo por `new_violations=2` (`VAL-023`, test) | `de2ad4c` |
| 5 | Criterios de aceptación | ✅ | CA1–CA14 con evidencia en **Detalle de verificación** (tests backend/frontend/Playwright y lectura con fichero:línea) | `de2ad4c` |
| 6 | Secretos | ✅ | `secret-scan.py --base origin/master`: 0 confirmados, 0 `.env` versionados, 0 lint en líneas añadidas; 10 literales de test revisados; escaneo completo con 1 falso positivo preexistente `MailboxSettingsTest.java:84`; hotspots Sonar 0 | `de2ad4c` |
| 7 | Vulnerabilidades críticas | ✅ | Backend OSV 179 coordenadas, control log4j 2.14.1 → 8 avisos (fiable), 0 vulnerabilidades; frontend `npm audit` 0 críticas (24 moderadas, 12 altas, 36 total; `SEC-016` preexistente, manifiestos sin cambios vs base) | `de2ad4c` |
| 8 | Seguridad de código | ✅ | Validación de entrada, errores centralizados y sin datos sensibles en logs/endpoints (evidencia con fichero:línea en **Detalle de verificación**) | `de2ad4c` |
| 9 | Regresión (Bugfix) | n.a. | Feature (no Bugfix) | `de2ad4c` |
| 10 | Tests intactos (Refactor) | n.a. | Feature (no Refactor) | `de2ad4c` |
| 11 | Documentación | ✅ | `backend/README.md` (contrato `lastAccessAt`, orden `PENDING` primero, `groups/tree` con `users`, tabla de endpoints) y `frontend/README.md` (ruta/menú, refresco 60 s, i18n, `e2e/users.spec.ts`, pruebas); cliente OpenAPI regenerado con `lastAccessAt`; README sin cambios en `docs/api/error-codes.md` porque no hay códigos nuevos | `de2ad4c` |
| 12 | Operación | ✅ | Ver sección **Operación**: artefactos sin cambios (`docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`); compose válido; build `33.109 s` y tamaño `290 141 041` bytes; segundo `--no-cache` mismo tamaño (`DEP-009` preexistente de bit-reproducibilidad); arranque healthy `16.825 s`; `/actuator/health` y `/actuator/health/readiness` 200; reinicio vuelve a healthy; fallo claro con `APP_LOGS_RETENTION_MONTHS=0`; usuario `10001:10001`, `read_only`, `cap_drop: ALL`; versiones fijadas por tag+digest; 0 secretos en ficheros de despliegue e imagen. `git diff --stat d2058f6..de2ad4c -- docker-compose.yml backend/Dockerfile backend/.dockerignore` vacío: vigente en `de2ad4c` | `d2058f6` |
| 13 | Trazabilidad | ❌ (`REV-027` Media) | Origen → DESIGN → tareas 1–11 → código → tests → REPORT completos y referenciados; no existe PR abierta para la rama, por lo que falta el último eslabón (ver **Trazabilidad y PR**) | `e0ddf57` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| REV-027 | Media | **PR no abierta para la rama `feature/hist-028-gestion-usuarios`** (gate 13 incompleto): `gh pr view` → «no pull requests found for branch»; `gh pr list --state all` no muestra ninguna PR de HIST-028. No hay autor, revisores ni revisor técnico distinto del autor que verificar; el eslabón PR de la trazabilidad está ausente. | **Pendiente de persona/dev:** publicar la rama (con confirmación) y abrir la PR enlazando `HIST-028`, `DESIGN-028` y `REPORT-028`; después asignar un revisor técnico distinto del autor y completar su revisión antes del merge (`FRAMEWORK.md` §2 y §6, `git.md`). No puede cumplirlo un agente; retorno a `dev`/acción de persona. |
| DEP-009 | Baja | Empaquetado Maven/Spring Boot no bit-reproducible (preexistente y ajeno a HIST-028): dos builds `--no-cache` dan el mismo tamaño de imagen (`290 141 041` bytes) pero distinto `image ID` y distinto `sha256` del jar. Sin hallazgos `DEP-` nuevos en la etapa de operación (siguiente ID libre `DEP-013`, no usado). | Deuda técnica de operación (bit-reproducibilidad del empaquetado Maven, ADR-004); seguimiento en el backlog técnico. Preexistente y ajeno a HIST-028; no bloquea |
| VAL-023 | Baja | Sonar QG frontend en ERROR por `new_violations=2`: `typescript:S2699` nuevo en `pending-users.service.spec.ts:185` (`ignores duplicate start calls` sin `expect` explícito; sí usa `httpMock.expectOne`) y preexistente en `csrf.interceptor.spec.ts:69`. Solo afecta a código de test; sin impacto en producción ni en cobertura. | Añadir aserción `expect` explícita en `pending-users.service.spec.ts:185` en la próxima tarea de dev; el issue preexistente de `csrf.interceptor.spec.ts:69` sigue su curso. No bloquea |
| VAL-024 | Baja | Aviso de presupuesto de bundle Angular en `ng build --configuration production`: `559,70 kB > 500 kB` (informativo, no rompe el build). | Deuda técnica de rendimiento: revisar el presupuesto de bundle en una tarea posterior; no bloquea |
| SEC-016 | Media | `npm audit` frontend: 24 vulnerabilidades moderadas y 12 altas (0 críticas, 36 total) preexistentes en dependencias; `package.json`/`package-lock.json` sin cambios frente a la base (`md5sum` registrado en verificación). | Deuda técnica de dependencias: planificar actualización de paquetes npm en tarea dedicada; no introducidas por HIST-028 y 0 críticas, no bloquea (gate 7) |
| SEC-017 | Baja | Issues Sonar preexistentes ajenos al diff: frontend `typescript:S6268` en `app-icons.service.ts:40`; backend `S4502` en `SecurityConfiguration.java:120` y `S3330` en `SecurityConfiguration.java:121` (8 issues backend preexistentes). | Incluir en la tarea de limpieza de Sonar; preexistentes y fuera del diff; no bloquea |

Revisión: sin hallazgos nuevos Crítico/Alto en la auditoría; nuevo hallazgo `REV-027` (Media): PR no abierta para la rama (gate 13 incompleto y sin revisión técnica posible), que bloquea el cierre hasta que la persona/dev la abran y un revisor técnico distinto del autor la revise (ver **Trazabilidad y PR**). El resto de hallazgos abiertos son SEC-016 (Media) y VAL-023, VAL-024, SEC-017, DEP-009 (Bajas), preexistentes o de deuda técnica y con acción planificada.

## Riesgos abiertos y excepciones

Riesgos del DESIGN (aceptados en G1 el 2026-12-27) con su mitigación comprobada en la revisión; no quedan riesgos abiertos sin mitigar.

| ID | Qué | Severidad | Mitigación / evidencia | Estado |
|---|---|---|---|---|
| RSK-181 | Huecos del contrato (último acceso, orden pendientes primero y árbol de grupos con `users`) obligan a tocar backend fuera del frontend previsto; ampliación descuidada de `/groups/tree` podría exponer grupos fuera de alcance. | Media | Cambios mínimos y acotados: `lastAccessAt` ya persistido, orden solo en la consulta paginada (`UserPersistenceAdapter.java:87-99`) y lectura de árbol con la misma política `GROUP_SUBTREE` del actor y sin escritura (`GroupManagementService.java:247-259`); pruebas de alcance y no regresión en `GroupsApiIntegrationTest.java:269-347`; `backend/README.md:439-446`. | Mitigado (aceptado en G1) |
| RSK-182 | El indicador de pendientes puede generar sondeo agresivo, peticiones solapadas o errores si el usuario pierde el rol `users`. | Media | `pending-users.service.ts`: refresco solo con sesión y `AccessService.canRead('users')` (`canQuery:93-95`), *single-flight* (`inFlight$:41-62`), 60 s (`:12,73-77`), pausa con pestaña oculta (`:30-34,73-77`), refresco en navegación (`:69-71`) y tras mutaciones, conserva el último valor ante error (`catchError:53`); `pending-users.service.spec.ts` y e2e `users.spec.ts`. | Mitigado (aceptado en G1) |
| RSK-183 | Un cambio sobre el propio usuario (nombre, grupo o rol) deja `AccessService`/menú desactualizados si no se detecta correctamente al actor. | Media | Comparación de email normalizado con `SessionService.user()` (`user-detail-page.component.ts:856-890`); tras mutación propia se ejecuta `AccessService.reload()` y se refresca el contador/menú (`:866-884`); pruebas unitarias y e2e. | Mitigado (aceptado en G1) |
| RSK-184 | La matriz de roles deshabilita opciones localmente según `me/modules`, pero una carrera o un rol actual del objetivo superior al propio puede producir `403 ROLE_EXCEEDS_OWN` o `409 SELF_*`/`LAST_ADMIN_PROTECTED`. | Media | Módulo ausente tratado como `NO_ACCESS` y límites por rol propio/autoprotección en `user-access.ts:39-74`; validación definitiva en backend (`UsersAdministrationApiIntegrationTest.java:606`) y mensajes traducidos por el interceptor central (`error.interceptor.ts:89-105`); pruebas de ambos caminos. | Mitigado (aceptado en G1) |
| RSK-185 | Playwright/Chromium no disponible en el contenedor y CA13 sin evidencia ejecutada. | Media | `npm run e2e` ejecutado en verificación: 72 passed, incluidos los 20 de `e2e/users.spec.ts` en escritorio y móvil (gate 2). | Mitigado / cerrado (aceptado en G1) |
| RSK-186 | Usuarios que nunca han accedido tienen `lastAccessAt` nulo y la UI podría mostrar una fecha inválida o vacía sin explicación. | Baja | `users-page.component.ts:155-159,213-217` y `user-detail-page.component.ts:166-173` muestran `users.lastAccess.never` («Nunca» en `i18n/es/users.json:32`) cuando `lastAccessAt` es nulo; pruebas unitarias y e2e. | Mitigado (aceptado en G1) |

Excepciones a estándares: **ninguna** propuesta ni pendiente de aprobar en G2.

## Desviaciones respecto al DESIGN

Ninguna en Operación: DESIGN-028 excluye cambios de Docker, CI, dependencias y variables de entorno; no se modifican ficheros de despliegue ni código de aplicación en esta etapa.

En verificación: `GET /api/v1/groups/tree` sin rol `groups` ni `users` devuelve `404 RESOURCE_NOT_FOUND` (semántica uniforme del motor de autorización, ADR-015) en lugar del `403` que mencionaba DESIGN-028 §Solución 1 y §Pruebas; implementado y probado con `404` en `GroupsApiIntegrationTest.java:283-347`, documentado en `backend/README.md:439-446`. No afecta a ningún CA: los usuarios con rol `users` (`READER`/`ADMIN`) reciben `200` con su subárbol, sin rol la guarda de ruta impide el acceso y el interceptor del frontend lleva el 404 a `/not-found`.

En revisión: la desviación se considera coherente con ADR-015 y con la semántica uniforme del motor de autorización; está documentada en `backend/README.md:439-446,1452`, probada en `GroupsApiIntegrationTest.java:294-299` y no cambia CA, contrato ni códigos de error, por lo que no invalida G1.

## Trazabilidad y PR

- **Origen:** `docs/backlog/HIST-028.md` (CA1–CA14; Definition of Ready cumplida en DESIGN-028).
- **Diseño:** `docs/design/DESIGN-028.md` (G1 aprobado el 2026-12-27; tareas 1–13; riesgos RSK-181–RSK-186; sin ADR nuevo). Desviación 403→404 documentada en este REPORT y coherente con ADR-015.
- **ADR:** sin ADR nuevo; se reutilizan `docs/adr/ADR-013.md`, `ADR-015.md`, `ADR-016.md`, `ADR-017.md`, `ADR-025.md` y `ADR-026.md`, según DESIGN-028.
- **Código:** backend `UserResponse.java`, `UserDetailResponse.java`, `UserAdministrationResponseMapper.java`, `UserPersistenceAdapter.java:87-99`, `GroupManagementService.java:247-259`, `UserAdministrationController.java`; frontend `frontend/src/app/features/users/**`, `frontend/src/app/core/users-pending/pending-users.service.ts`, `frontend/src/app/app.routes.ts`, `frontend/src/app/core/menu/menu-config.ts`, `frontend/src/app/core/api/generated/models/user-response.ts` y `user-detail-response.ts`, `frontend/public/i18n/{es,en}/users.json` y `menu.json`.
- **Tests:** backend `UserAdministrationResponseMapperTest.java`, `UsersAdministrationApiIntegrationTest.java`, `GroupsApiIntegrationTest.java:269-347`; frontend specs de `users-api`, `user-access`, `pending-users`, `users-page`, `user-detail-page`, `approve-user-dialog`, `user-group-select`, `app.routes`, `menu` y `translation-catalog`; e2e `frontend/e2e/users.spec.ts`.
- **Operación (devops):** artefactos de despliegue existentes (`docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`) verificados sin cambios → este REPORT (sección Operación).
- **REPORT:** este documento; gates 1–8 y 11 ✅, 9–10 n.a. (Feature), 12 ✅; gate 13 ❌ por ausencia de PR (`REV-027`).
- **PR:** **no existe PR abierta** para la rama `feature/hist-028-gestion-usuarios` (`gh pr view` → «no pull requests found for branch»; `gh pr list --state all` no muestra ninguna PR de HIST-028). No hay autor, revisores ni revisor técnico distinto del autor que verificar; el eslabón PR del gate 13 queda ausente (`REV-027`, Media: publicar la rama y abrir la PR con confirmación, después asignar revisor técnico distinto del autor).
- **Reverificación de review:** `git diff --stat de2ad4c..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío; entre `de2ad4c` y `e0ddf57` solo cambió `docs/reports/REPORT-028.md`, por lo que lo verificado sigue vigente para el código. Revisión realizada sobre `e0ddf57`.
- **Commits:** 14 commits desde `origin/master`; todos con formato `tipo: descripción` en inglés y referidos a HIST-028 o DESIGN-028; sin commits ajenos al origen (el commit `docs: add DESIGN-028` referencia el diseño del origen).

## Operación (solo si aplica)

Aplica por ser Feature (FRAMEWORK §3). DESIGN-028 no introduce cambios en `Dockerfile`, `docker-compose.yml`, scripts, dependencias ni variables de entorno; se verifican y miden los artefactos existentes en el daemon aislado `dind`.

### Entorno y alcance

- `docker version`: cliente `29.10.2`, servidor `27.5.1` (API mínima `1.24`), conexión contra `dind` sin cambiar `DOCKER_HOST`.
- `python3 scripts/repo-state.py`: rama `feature/hist-028-gestion-usuarios`, HEAD `d2058f6`, 12 commits por delante de `origin/master`, cambios de HIST-028 sin ficheros de despliegue.
- Proyecto Compose aislado `-p hist028devops` con variables de prueba en `/tmp/028/compose-vars.txt` (sin valores reales; el proyecto `hist014devops` ya existente no se tocó).
- `docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt config -q` → salida vacía, código `0` (compose válido).

### Versiones y digests

- Imagen de aplicación: `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` (`docker-compose.yml:5`), etiqueta fija, nunca `latest`; en la prueba se usó `APP_IMAGE_TAG=hist028` con la imagen construida localmente.
- PostgreSQL: `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` (`docker-compose.yml:92`). `docker image inspect --format '{{json .RepoDigests}}' postgres:17.6-alpine` → `["postgres@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94"]` (coincide con el fijado).
- Bases del backend: `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` (`backend/Dockerfile:9`) y `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` (`backend/Dockerfile:23`); tags y digests exactos, sin `latest`.
- **No medido:** re-resolución remota de digests con `docker manifest inspect postgres:17.6-alpine` → error de red/DNS contra el registro (`lookup production.cloudfront.docker.com ... i/o timeout`); el digest fijado se comprobó contra la imagen local (`RepoDigests`). Las bases se verifican por lectura estática de tag+digest en `backend/Dockerfile`.
- OSV no aplica según DESIGN-028: no se cambian versiones de dependencias ni de imágenes (sin cambios en `pom.xml`, `package.json` ni `Dockerfile`).

### Build, tamaño y reproducibilidad

- `time docker build --progress=quiet -t app-house-backend:hist028 backend` → `real 0m33.109s`; resultado `sha256:669505b859d47e490076e96f734654bd7804bd272f794b1940117f79faf7d37c`.
- `docker image inspect --format '{{.Id}} {{.Size}} {{.Config.User}}' app-house-backend:hist028` → `sha256:669505b859d47e490076e96f734654bd7804bd272f794b1940117f79faf7d37c 290141041 10001:10001` (tamaño `290 141 041` bytes; usuario no root `10001:10001`).
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:hist028` → solo variables base de Java (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`); ninguna credencial.
- `docker history app-house-backend:hist028` (sin `--no-trunc`) → capas base + `COPY` del jar (`69MB`) + `RUN apk upgrade` (`13.2MB`); sin `ARG`/`ENV` con secretos.
- Segundo build sin caché: `time docker build --progress=quiet --no-cache -t app-house-backend:hist028-repro backend` → `real 2m6.461s`; `sha256:6a8197af12c6ade7d8a0204ea8d41efbc5eb1498ea484779f56e581074bf2403`; `docker image inspect --format '{{.Id}} {{.Size}}' app-house-backend:hist028-repro` → mismo tamaño `290141041` bytes. `sha256sum` del jar: `ac15cf1d69a796196aee45f8d13b17ec11efac21a0ec5543750615d0dd84dd7e` (build 1) frente a `cbc12b935288debab3b147b2c7057fc6dd0e99d7ad054b2668fc2e602399f090` (build 2): reproducible en tamaño y contenido, no bit a bit por timestamps de empaquetado (deuda preexistente `DEP-009`, Baja; `ADR-004`).

### Arranque, salud, logs y recuperación

- `time docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt up -d --wait` → `real 0m16.825s`; ambos servicios `healthy`.
- `docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt ps` → `hist028devops-postgres-1` `postgres:17.6-alpine@sha256:ef257...` `Up (healthy)`; `hist028devops-backend-1` `app-house-backend:hist028` `Up (healthy)` `0.0.0.0:18028->8080/tcp`.
- `docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt logs --tail 40` → Flyway `Successfully applied 12 migrations to schema "public", now at version v12`; `Started Application in 8.591 seconds`; `Module catalog verified: all declared modules exist in database`; `Initial admin bootstrap completed`.
- `curl -sS -o /dev/null -w '%{http_code}' http://dind:18028/actuator/health` → `200`; `.../actuator/health/readiness` → `200`; `curl -sS http://dind:18028/api/v1/ping` → `{"status":"ok"}`.
- Recuperación: `time docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt restart backend` → `real 0m0.757s`; `time docker compose ... up -d --wait backend` → `real 0m0.634s`; `docker compose ... ps` → `Up (healthy)`; log de arranque tras reinicio `Started Application in 9.232 seconds` y healthcheck con salida `0` (`docker inspect --format '{{.State.Status}} {{.State.Health.Status}} {{range .State.Health.Log}}{{.Start}} {{.ExitCode}}{{end}}' hist028devops-backend-1`); `/actuator/health/readiness` → `200`. Vuelve a healthy tras el reinicio.
- Arranque fallido con configuración inválida (una sola llamada): `timeout 60 docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt run --rm --no-deps -e LOGGING_LEVEL_ROOT=ERROR -e SPRING_MAIN_BANNER_MODE=off -e APP_LOGS_RETENTION_MONTHS=0 backend` → código `1`; mensaje esperado `app.logs.retention-months must be greater than 0` (`LogRetentionService.java:28` / `AuditConfiguration.java:106`); contenedor `--rm` eliminado.

### Lectura estática de artefactos

- **Versiones fijadas / nunca `latest`:** `backend/Dockerfile:9,23` (tag+digest); `docker-compose.yml:5` (tag de app por variable con default `0.1.0`) y `docker-compose.yml:92` (tag+digest).
- **Usuario no root y endurecimiento:** `backend/Dockerfile:31-34` crea `app` uid/gid `10001`; `backend/Dockerfile:39,41` copia el jar con propietario `10001:10001` y `USER 10001:10001`; `docker inspect --format '{{.Config.User}} {{.HostConfig.ReadonlyRootfs}} {{.HostConfig.PidsLimit}} {{.HostConfig.Memory}}' hist028devops-backend-1` → `10001:10001 true 256 536870912`. Compose además: `read_only: true` (`docker-compose.yml:75`), `tmpfs` (`:76-77`), `cap_drop: ALL` (`:78-80`), `no-new-privileges:true` (`:80-81`), `mem_limit: 512m` y `pids_limit: 256` (`:73-74`), logging acotado (`:82-86`, `:108-112`).
- **Puertos y redes:** `docker-compose.yml:12-13` publica solo el backend en `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (por defecto loopback; en la prueba `0.0.0.0` para alcanzar `dind:18028`); PostgreSQL no publica puertos; red `hist028devops_default` creada y eliminada por compose. Volúmenes nombrados `postgres-data` y `attachments-data` (`:64-65`, `:97-98`, `:114-116`).
- **Salud y dependencias:** healthcheck backend `wget ... /actuator/health/readiness` (`docker-compose.yml:66-71`); healthcheck PostgreSQL `pg_isready` (`:99-104`); `depends_on` con `condition: service_healthy` (`:9-11`); `restart: unless-stopped` en backend y PostgreSQL (`:72`, `:105`).
- **Contexto de build:** `backend/.dockerignore:1-14` excluye `target/`, `.mvn/`, logs, `.idea/`, `.env` y `*.env`.
- **Variables sin secretos en repo:** `docker-compose.yml:18-28,95-96` usa `${VAR:?mensaje}`/`${VAR:-}` (solo nombres de variables, sin valores literales); `.env.example` deja vacías las variables sensibles (`:32`, `:36`, `:48-49`, `:60`, `:77`, `:84`).

### Secretos

- `python3 scripts/secret-scan.py --base origin/master` → `secretos confirmados (patron de token): 0`; `ficheros .env versionados ...: 0`; `a revisar`: 10 valores literales de test (tokens CSRF/XSRF de pruebas frontend), `lint en lineas anadidas: 0`.
- `python3 scripts/secret-scan.py` (repo completo) → `1` confirmado preexistente en `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84` (URI inválida de ejemplo `http://user:pass@example.com/cb`, falso positivo de prueba fuera del diff de HIST-028); `56` a revisar preexistentes. No hay secretos en los ficheros de despliegue ni en la imagen: `Config.Env` sin credenciales y `docker history` sin secretos.
- `grep` sobre `docker-compose.yml` y `backend/Dockerfile` solo encuentra nombres de variables y referencias del compose; `backend/Dockerfile` sin coincidencias de credenciales.

### Limpieza

- `docker compose -p hist028devops --env-file /tmp/028/compose-vars.txt down` (sin `-v`) eliminó contenedores y red del proyecto de prueba; `docker compose ls` y `docker ps -a` confirman que solo sigue el proyecto ajeno `hist014devops` (`healthy`); no se ejecutó `prune` ni se tocaron volúmenes ajenos.

## Detalle de verificación (solo valores medidos)

Commit verificado `de2ad4c` (incluye dev `d2058f6` y el registro de Operación). Fuente de los resultados: ejecución de herramientas e inspección con `grep`/lectura.

### Pruebas y cobertura (gates 1–4)

- **Compila (gate 1):** backend `./mvnw -B -ntp verify` → `BUILD SUCCESS`; frontend `npm run verify` OK (`lint`, 406 tests y `ng build --configuration production`; aviso no bloqueante de presupuesto `559,70 kB > 500 kB`, `VAL-024`).
- **Pruebas (gate 2):** backend 1062 pruebas, 0 fallos/errores/omitidos; frontend 406 pruebas; Playwright `npm run e2e` 72 passed (incluye 20 de `users.spec.ts`: 10 casos en `desktop-chromium` y `mobile-chromium`).
- **Cobertura (gate 3):** backend JaCoCo código nuevo/modificado **99,2 %** (372/375) ≥80 %; global 97,2 % (GroupController 98,4 %, GroupManagementService 100 %, UserAdministrationController 97,0 %, DTOs/mapper 100 %, UserPersistenceAdapter 100 %). Frontend: Sonar `new_coverage` **95,6 %** (2395 líneas nuevas, 68 sin cubrir); Vitest global 97,81 % stmts / 97,91 % líneas; `features/users` 96,27 % stmts / 95,9 % líneas; `core/users-pending` 100 % líneas.
- **Duplicación (gate 4):** Sonar backend 1,1 % global (preexistente) y clases tocadas sin duplicación relevante; frontend 0,4 % global y 0,15851 % en `new code` (28 líneas: 14 `groups-api.service.ts` + 14 `users-api.service.ts`). Ambos ≤5 %.
- **Sonar (informativo):** QG frontend en ERROR solo por `new_violations=2` (`typescript:S2699` nuevo en `pending-users.service.spec.ts:185` y preexistente en `csrf.interceptor.spec.ts:69`, tratado en `VAL-023`); issues preexistentes `S6268` en `app-icons.service.ts:40` y `S4502`/`S3330` en `SecurityConfiguration.java:120-121` (`SEC-017`); hotspots 0. Backend: 8 issues preexistentes ajenos al diff. Complejidad no bloqueante.

### Criterios de aceptación (gate 5)

| CA | Evidencia |
|---|---|
| 1 | `npm run verify` frontend OK (lint, 406 tests, build producción) — ver gate 1. |
| 2 | Rutas guardadas `app.routes.ts:89-98` con `moduleAccessGuard('users')`; menú `menu-config.ts:24-27` → `/mantenimiento/usuarios`; pruebas `app.routes.spec.ts`, `menu.service.spec.ts`, `menu.component.spec.ts`; e2e `e2e/users.spec.ts:835` (sin rol no ve menú y `/forbidden`). |
| 3 | `UsersPageComponent` consume `UsersApiService.list` (`users-api.service.ts:23-39`, `users-page.component.ts:373-396`) con `status/groupId/page/size`; filtros y selector de árbol visible (`users-page.component.ts:76-106`), paginador servidor (`:233-241`), tabla/tarjetas (`:113-229`), `lastAccessAt` con `localizedDate` y «Nunca» (`:155-156,213-214`). Backend ordena `PENDING` primero por consulta (`UserPersistenceAdapter.java:91-95`); pruebas `UsersAdministrationApiIntegrationTest.java:207,277,320`; e2e `e2e/users.spec.ts:733` (tarjetas, filtros, paginación, último acceso). |
| 4 | `pending-users.service.ts:12,36-79`: 60 s, solo pestaña visible, navegación, *single-flight*, sin consulta sin acceso (`canQuery`, `:93-95`), conserva valor ante error; badge `menu.component.ts:36-44` con `aria-label` traducido y número `aria-hidden`; refresco tras mutaciones en `user-detail-page.component.ts:866-884` y `approve-user-dialog.component.ts:273-276`; arranque/parada en `main-layout.component.ts:147-157`; e2e `e2e/users.spec.ts:733,851,1043`. |
| 5 | Detalle y edición: `user-detail-page.component.ts:496-507` (validadores no blanco y longitudes), `:602-648` (`version` vía `EditVersionService`, `FIELD_ERRORS_CONTROL`, `OPTIMISTIC_LOCK_RELOAD`), `:521-561` (autoprotección/rol); backend `UsersAdministrationApiIntegrationTest.java:422,542`; e2e `e2e/users.spec.ts:916` (nombre/grupo con versión). |
| 6 | `user-access.ts:51-74` (`roleOptionsFor`, `roleOptionsForUser`; módulo ausente ⇒ `NO_ACCESS` por `normalizeModuleRole`), matriz en `user-detail-page.component.ts:561`; backend tope de roles en `UsersAdministrationApiIntegrationTest.java:606`; `ROLE_EXCEEDS_OWN` explicado por interceptor central (`error.interceptor.ts:89-105`); e2e `e2e/users.spec.ts:916`. |
| 7 | `approve-user-dialog.component.ts:130` botón deshabilitado sin grupo, `:202` grupo obligatorio, `:260-266` omite `NO_ACCESS`, `:267` `FIELD_ERRORS_CONTROL` para 400; backend `UsersAdministrationApiIntegrationTest.java:687`; e2e `e2e/users.spec.ts:851`. |
| 8 | `user-access.ts:76-84` acciones por estado; confirmaciones en detalle; texto de reapertura `i18n/es/users.json:103-105`; `INVALID_STATE_TRANSITION` por interceptor central; backend `UsersAdministrationApiIntegrationTest.java:769`; e2e `e2e/users.spec.ts:1043,1098`. |
| 9 | `user-access.ts:82` (`disable` nunca sobre sí mismo), `:67-73` (no reducir rol propio en `users`); backend `UsersAdministrationApiIntegrationTest.java:606,769`; mensajes traducidos por interceptor; e2e `e2e/users.spec.ts:1043,1118`. |
| 10 | Actualización de detalle/versión sin recargar (`user-detail-page.component.ts:850-889`), refresco del contador (`:866-884`) y `AccessService.reload()` si el objetivo es el actor (`:873-883`); backend efecto en siguiente petición `UsersAdministrationApiIntegrationTest.java:846`; e2e `e2e/users.spec.ts:851,999` (sin recargar, marca `__usersNoReload`). |
| 11 | `OPTIMISTIC_LOCK_CONFLICT` abre confirmación y recarga con `OPTIMISTIC_LOCK_RELOAD` (`error.interceptor.ts:107-126`, `user-detail-page.component.ts:608,638`); e2e `e2e/users.spec.ts:999`. |
| 12 | `READER` solo consulta (`user-access.ts`, matriz/acciones en detalle; e2e `e2e/users.spec.ts:815`), guarda sin rol `app.routes.ts:89-98` + e2e `:835`; 404 a `/not-found` (`error.interceptor.ts:93-94`; e2e `:1156`). |
| 13 | Vitest specs de `users-api`, `user-access`, `pending-users`, `users-page`, `user-detail-page`, `approve-user-dialog`, `user-group-select`, `menu`/`layout`; Playwright 10 casos × 2 proyectos con API simulada; axe (helper en `e2e/users.spec.ts:715-722`, sin violaciones graves/críticas), teclado (`page.keyboard.press` en `:778-782,795,869-870,930,981`), 360 px en `:729`. |
| 14 | Cobertura ≥80 % (gate 3: 99,2 % backend, 95,6 % frontend new code); textos en `i18n/{es,en}/users.json` y `menu.json` registrados en `feature-transloco-loader.ts:14` con `translation-catalog.spec.ts`; secretos 0 (gate 6). |

### Seguridad (gates 6–8)

- **Secretos (gate 6):** `python3 scripts/secret-scan.py --base origin/master` → 0 confirmados, 0 ficheros de entorno versionados, 0 lint en líneas añadidas; 10 literales de test (`XSRF-TOKEN`/CSRF de pruebas) revisados; escaneo completo con 1 falso positivo preexistente `MailboxSettingsTest.java:84`; hotspots Sonar 0. Sin credenciales en código ni configuración; el servicio CSRF solo lee la cookie `XSRF-TOKEN` (`csrf-token.service.ts:20`).
- **Dependencias (gate 7):** backend OSV con `scripts/osv-check.py` sobre 179 coordenadas; control log4j 2.14.1 → 8 avisos (consulta fiable), 0 vulnerabilidades. Frontend `npm audit`: 0 críticas, 24 moderadas, 12 altas, 36 total (`SEC-016`, preexistentes; `md5sum` de `backend/pom.xml`, `frontend/package.json` y `frontend/package-lock.json` sin cambios frente a base).
- **Código backend (gate 8):** validación de entrada con `@Validated` (`UserAdministrationController.java:57`), `@Valid` en cuerpos (`:240,301,361,420`), `@Min/@Max` en paginación (`:110-111`) y DTOs (`UpdateUserRequest.java:13-15` con `@Size`/`@Pattern`, `UpdateUserGroupRequest.java:11`); errores centralizados en `GlobalExceptionHandler.java:33-61,119-141`; sin logs de datos sensibles en los ficheros del diff (`UserAdministrationController`, `UserPersistenceAdapter`, `GroupManagementService` sin `log.*` de usuario; mapper sin logging). Autorización: `GroupManagementService.java:220-259` autoriza `groups` y, si no, `users` (mismo alcance `GROUP_SUBTREE`, solo lectura); mutaciones de grupos siguen exigiendo `groups` (`:67,101,108,116,143,176`), verificado en `GroupsApiIntegrationTest.java:283-347`.
- **Código frontend (gate 8):** sin `console.log`/`innerHTML`/`bypassSecurityTrust` en el código añadido (único `bypassSecurityTrustHtml` preexistente en `app-icons.service.ts:40`, iconos internos); ni componentes ni servicios de `features/users` inyectan `HttpClient` (solo `UsersApiService` encapsula los servicios generados, `users-api.service.ts:19-21,127-137` con CSRF por cookie o un único refresco); validación Reactive Forms con `nonBlankValidator`/`Validators.maxLength` (`user-detail-page.component.ts:77-79,496-507`) y `Validators.required` (`approve-user-dialog.component.ts:202`); errores centralizados en `error.interceptor.ts:75-133` (401 sesión, 403 `/forbidden`, 404 `/not-found`, 400 a `FIELD_ERRORS_CONTROL` o aviso, 409 conflicto con recarga) y avisos traducidos por `NotificationService` (`notification.service.ts:14-31`); IDs inválidos en ruta se rechazan (`user-detail-page.component.ts:513-514`); sin logs ni datos sensibles nuevos (`pending-users.service.ts` no registra nada y silencia errores con `catchError` + `SKIP_ERROR_INTERCEPTOR`, `:45,53`; e2e usa API simulada con tokens de prueba).

### Documentación (gate 11)

- `git diff --stat origin/master...HEAD -- backend/README.md frontend/README.md` → `backend/README.md` 19 líneas cambiadas y `frontend/README.md` 129 líneas cambiadas (+111/-18).
- `backend/README.md`: `lastAccessAt` y orden `PENDING` primero en `:1458,1460`; `groups/tree` con `groups` o `users` en `:439-446,1452`; tabla de endpoints de usuarios `:1458-1468`; registro de cambios `:1632,1648`.
- `frontend/README.md`: rutas y menú `/mantenimiento/usuarios` `:92,220-222`; refresco 60 s `:265-268`; i18n y pruebas `:273-283`; `e2e/users.spec.ts` `:278,479-489`; `users.json` en `:366,421`.
- Cliente OpenAPI regenerado: `user-response.ts:14` y `user-detail-response.ts:15` con `lastAccessAt`; descripciones de `GET /users` y detalle en `users.service.ts:277-354`; contrato cubierto por `UsersAdministrationApiIntegrationTest.java:926` y `GroupsApiIntegrationTest.java:706`. Sin cambios en `docs/api/error-codes.md` (no hay códigos nuevos).

## Historial

- it.1 (2026-12-27): Operación completada sobre `d2058f6`; gate 12 ✅; sin hallazgos `DEP-` nuevos (`DEP-009` preexistente, Baja); artefactos de despliegue sin cambios.
- it.2 (2026-12-27): Verificación sobre `de2ad4c`; gates 1–8 y 11 ✅, 9–10 n.a.; 12 mantenido (artefactos sin cambios entre `d2058f6` y `de2ad4c`); desviación 403→404 en `groups/tree` documentada sin impacto en CA; hallazgos abiertos no bloqueantes `VAL-023`, `VAL-024`, `SEC-016`, `SEC-017` (además de `DEP-009`); gate 13 pendiente de review.
- it.3 (2026-12-27): Review sobre `e0ddf57` recomienda Rechazado por `REV-027` (sin PR); la persona indica que la PR ya está creada (PR #20) y decide en G2 **Aprobado**.
