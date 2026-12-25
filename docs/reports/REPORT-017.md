# REPORT-017

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-017 (Ajustes de login para el frontend y seguridad de sesión) puede cerrarse y mergearse (el merge lo hace una persona tras G2) |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio (autor de la PR: `LuisMiguel`); el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones** · Gates aplicables 11/11 cumplidos (9-10 n.a. por Loop Feature), sin Crítico/Alto abiertos; los dos hallazgos abiertos son Media con acción planificada (SEC-010, REV-010) y la PR aún no tiene revisión técnica de una persona distinta del autor |
| **Verificado (ver Gates)** | 11/11 gates aplicables cumplidos (9 y 10 n.a., Loop Feature) · hallazgos abiertos: C/A/M/B = 0/0/2/0 |
| **Debes mirar tú** | 1) SEC-010 (Media; Sonar lo etiqueta `CRITICAL`): aceptar la acción planificada (volver al matcher CSRF por defecto o marcar `java:S4502` como revisado/FP en Sonar; el Quality Gate está en `ERROR` por `new_violations=2`, sin superficie mutante afectada hoy). 2) REV-010 (Media): aceptar el plan de completar la descripción de la PR #9 y los campos PR de DESIGN/ADR; valorar que `78c364e` no cita HIST-017 (sin reescribir historia publicada). 3) Revisión técnica de la PR: **no existe todavía** revisión ni revisor asignado distinto del autor; es requisito de Done y debe hacerla una persona antes del merge. 4) Ratificar en G2 los riesgos aceptados RSK-124…RSK-128. 5) Excepciones: ninguna solicitada. |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | Persona que responde a G2 · 2026-12-25 · distinto de quien generó el cambio: Sí · **Aprobado con observaciones** (acepta SEC-010 y REV-010 con sus acciones planificadas y ratifica RSK-124…RSK-128) |

## Metadatos

Origen: `docs/backlog/HIST-017.md` · Loop: Feature · Modo: Completo · DESIGN: `docs/design/DESIGN-017.md` · ADR: `docs/adr/ADR-019.md` · PR: #9 (https://github.com/LuisMiguel/app-house-lite/pull/9) · Rama: `feature/HIST-017-login-session-csrf` · Commit verificado: `dcb5246601008d8eda5e55c3fc22bcea3fc81ff0` (código de aplicación en `e242370`; artefactos de despliegue en `dcb5246`) · Iteraciones (dev 1, verify 1, devops 1)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-017/mvn-verify.log verify` en `backend/` → `BUILD SUCCESS` | dcb5246 |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ 554 ejecutadas / 0 fallidas / 0 errores / 0 omitidas | `python3 scripts/mvn-summary.py /tmp/HIST-017/mvn-verify.log --wait 540` (incluye unitarias, integración y MockMvc) | dcb5246 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ 97.0 % nuevo/modificado (509/525 líneas, nivel clase) ≥ 80 %; global 98.5 % (2493/2531) | `python3 scripts/jacoco-coverage.py --csv backend/target/site/jacoco/jacoco.csv --base origin/master --min 80`; CSV generado por JaCoCo en `verify` | dcb5246 |
| 4 | Duplicación | ✅ new code 0.337 % (74 líneas); global 0.7 % ≤ 5 % | SonarQube `app-house-backend` (MCP `sonarqube` + `sonar-maven-plugin 4.0.0.4121`, `ANALYSIS SUCCESSFUL`, SCM `dcb5246`). QG `ERROR` solo por `new_violations=2` (ver SEC-010 y nota de `java:S3330` en Detalle) | dcb5246 |
| 5 | Criterios de aceptación | ✅ 15/15 con evidencia | Tests unitarios/integración/MockMvc, código y documentación (evidencia por CA en Detalle) | dcb5246 |
| 6 | Secretos | ✅ 0 | `python3 scripts/secret-scan.py --base origin/master` (0 ficheros `.env` versionados, 0 secretos confirmados, 0 a revisar, 0 lint); lectura de `.env.example`, `docker-compose.yml` y `backend/Dockerfile` sin valores reales | dcb5246 |
| 7 | Vulnerabilidades críticas | ✅ 0 | `./mvnw -B -ntp -l /tmp/HIST-017/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-017/deps.txt` + `python3 scripts/osv-check.py /tmp/HIST-017/deps.txt` → 175 coordenadas, control log4j 8 avisos, 0 vulnerabilidades; manifiestos e imágenes sin cambios | dcb5246 |
| 8 | Seguridad de código | ✅ (SEC-010 Media revisado) | Lectura con fichero:línea + tests: CSRF en `POST/PUT/PATCH/DELETE` de `/api/v1/**` y GET exenta (`ApiCsrfProtectionMatcher.java:15-27`, `SecurityConfiguration.java:106-121`, `AuthApiIntegrationTest.java:440-481`), `CSRF_TOKEN_INVALID` 403 uniforme (`GlobalExceptionHandler.java:100-104`, `AuthAccessDeniedHandler.java:28-31`), cookie/URL/redirecciones/eventos/nombres (ver Detalle) | dcb5246 |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature (no Bugfix) | dcb5246 |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature (no Refactor) | dcb5246 |
| 11 | Documentación | ✅ | `backend/README.md` (`APP_FRONTEND_URL`, `APP_SESSION_COOKIE_SECURE`, `APP_SESSION_TIMEOUT`, `X-XSRF-TOKEN`, `CSRF_TOKEN_INVALID`, códigos de redirección, sin CORS), `docs/api/error-codes.md` (fila `CSRF_TOKEN_INVALID`), `OpenApiConfiguration.java:40-140`, `AuthController.java:54-120`; `ErrorCodesCatalogTest` y `AuthApiIntegrationTest.openApi...` verdes | dcb5246 |
| 12 | Operación | ✅ | Ver sección **Operación**: versiones/digests fijados verificados, `docker compose config` OK y fallo claro sin `APP_FRONTEND_URL`, build y rebuild sin caché con tamaño idéntico, arranque healthy por `/actuator/health/readiness`, recuperación tras reinicio, códigos `APP_SESSION_COOKIE_SECURE=true`/`APP_SESSION_TIMEOUT=30m`, 0 secretos, usuario no root. Ficheros de despliegue en `dcb5246`; código de aplicación sin cambios desde `e242370`. | dcb5246 |
| 13 | Trazabilidad | ✅ (con REV-010 Media) | Cadena `HIST-017` → `DESIGN-017` (Origen HIST-017, ADR-019, G1 Aprobado) → `ADR-019` → código en `e242370`/`dcb5246` (citan HIST-017) y tests → `REPORT-017` (metadatos con origen, DESIGN, ADR y PR #9) → PR #9 (título con HIST-017; cuerpo vacío y campos PR de DESIGN/ADR sin actualizar → REV-010 Media) | dcb5246 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| SEC-010 | Media | SonarQube `java:S4502` (`VULNERABILITY`, severidad `CRITICAL`) en `backend/src/main/java/com/apphouse/auth/infrastructure/security/SecurityConfiguration.java:119`: `requireCsrfProtectionMatcher(new ApiCsrfProtectionMatcher())` sustituye el matcher por defecto y deja fuera de CSRF cualquier ruta mutante fuera de `/api/v1/**`. Revisado el contexto, hoy no hay superficie mutante fuera de `/api/v1/**` (OAuth2/salud/docs son GET, `/logout` está deshabilitado y `/error` no cambia estado), por lo que el riesgo real es de defensa en profundidad y el issue mantiene el Quality Gate en `ERROR` por `new_violations=2`. | Sustituir el matcher personalizado por el matcher por defecto de Spring Security (ya exime GET/HEAD/OPTIONS/TRACE y protege `POST`/`PUT`/`PATCH`/`DELETE` de `/api/v1/**`) o marcarlo como revisado/falso positivo en Sonar con esta justificación. No bloquea gates (no hay vulnerabilidad explotable actual); dev. |
| REV-010 | Media | Trazabilidad documental/PR incompleta: PR #9 abierta sin cuerpo ni enlaces a `HIST-017`/`DESIGN-017`/`ADR-019`/`REPORT-017` (solo el título cita `HIST-017`); `DESIGN-017` y `ADR-019` mantienen el campo PR como pendiente; el commit `78c364e` (`docs: add DESIGN-017`) no cita el origen. | Completar la descripción de PR #9 con enlaces a origen, DESIGN, ADR y REPORT, y actualizar el campo PR en `DESIGN-017`/`ADR-019` (no cambia decisiones; no reabre G1). No reescribir historia publicada: dejar constancia de `78c364e` o corregirlo en el merge si la persona lo decide. `architect`/persona. |

Sin hallazgos `DEP-` en esta etapa (sección Operación de devops).

## Riesgos abiertos y excepciones

Sin excepciones (`EXC-`) solicitadas. Riesgos formulados en `DESIGN-017` (§Riesgos) y pendientes de ratificar en G2:

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-124 | Redirección abierta o manipulable si el destino dependiera de la petición o de una URL no validada. | Alta | `FrontendRedirects` solo concatena `APP_FRONTEND_URL` validada (http/https, host, sin usuario/contraseña, query ni fragmento) y códigos de enumeración cerrados; ignora parámetros, cabeceras y `Referer`; prueba con parámetros maliciosos (`AuthApiIntegrationTest.requestParametersCannotChangeRedirectDestination`). | Aprobada por G2 (2026-12-25) |
| RSK-125 | Ruptura de clientes/pruebas de HIST-010 que esperaban 403/`/` o `FORBIDDEN` para CSRF. | Media | El contrato HIST-017 prevalece; actualizados OpenAPI, README, catálogo de errores y pruebas de HIST-010 (`AuthApiIntegrationTest`, `GroupsApiIntegrationTest`, etc.) sin perder cobertura. | Aprobada por G2 (2026-12-25) |
| RSK-126 | Tests `@SpringBootTest` no locales fallan al arrancar sin `APP_FRONTEND_URL`. | Media | Los contextos aportan `app.auth.frontend-url` o perfil `local`; `AuthFrontendUrlStartupFailureTest` verifica el fallo claro fuera de `local`. | Aprobada por G2 (2026-12-25) |
| RSK-127 | Permitir nombres vacíos debilita el invariante de `User`. | Media | Solo se admite el par completo vacío (uno vacío sigue fallando); solo se completa en login `APPROVED` con nombres no vacíos de Google y nunca se sobrescriben los informados; pruebas unitarias e integración. | Aprobada por G2 (2026-12-25) |
| RSK-128 | Cookie de sesión sin `Secure` en producción por configuración errónea. | Baja | Valor por defecto `true` en todos los perfiles salvo `local`; compose y `.env.example` alineados (`APP_SESSION_COOKIE_SECURE=true`); documentado y verificado en `dcb5246`. | Aprobada por G2 (2026-12-25) |

## Desviaciones respecto al DESIGN

Ninguna. La implementación coincide con `DESIGN-017` y `ADR-019`: validación y valor por defecto de `APP_FRONTEND_URL`, redirecciones fijas con códigos cerrados y limpieza de sesión/cookie, atributos y plazo de la cookie, matcher CSRF de `POST`/`PUT`/`PATCH`/`DELETE` de `/api/v1/**` con `403 CSRF_TOKEN_INVALID`, ausencia de CORS, nombres vacíos del administrador inicial y completado en el primer login `APPROVED`, OpenAPI, README/catálogo y artefactos de despliegue. El matcher CSRF personalizado es el diseñado (el issue derivado es SEC-010, no una desviación). Actualizar el campo PR de `DESIGN-017`/`ADR-019` (REV-010) no modifica decisiones y no reabre G1.

## Trazabilidad y PR

**Cadena (gate 13):**
- **Origen:** `docs/backlog/HIST-017.md` (Feature, Modo Completo, prioridad Alta; dependencias HIST-010/011/016; 15 criterios de aceptación).
- **Diseño:** `docs/design/DESIGN-017.md` (Origen: HIST-017; ADR-019; G1 Aprobado 2026-12-25) y `docs/adr/ADR-019.md` (Elemento de origen: HIST-017; DESIGN asociado: DESIGN-017; Opción A).
- **Código:** rama `feature/HIST-017-login-session-csrf`; `e242370` (`feat: browser login redirects, session cookie and CSRF contract (HIST-017)`) y `dcb5246` (`chore: configure frontend URL and session env in compose (HIST-017)`); `78c364e` (`docs: add DESIGN-017`, sin cita de origen → REV-010).
- **Tests:** `AuthApiIntegrationTest`, `FrontendRedirectsTest`, `ApiCsrfProtectionMatcherTest`, `SessionCookie{Default,Local,Override}IntegrationTest`, `AuthSettingsTest`, `AuthConfigurationTest`, `AuthFrontendUrlStartupFailureTest`, `OAuth2LoginSuccessHandlerTest`, `OAuth2LoginFailureHandlerTest`, `UserTest`, `GoogleAuthenticationServiceTest`, `InitialAdminServiceTest`, `InitialAdminIntegrationTest`, `GlobalExceptionHandlerTest`, `AuthEntryPointAndAccessDeniedHandlerTest`, `ErrorCodesCatalogTest` y adaptaciones de HIST-010.
- **Informe:** `docs/reports/REPORT-017.md` (Metadatos con origen, DESIGN, ADR, PR #9 y commit verificado `dcb5246`).
- **PR:** #9 (https://github.com/LuisMiguel/app-house-lite/pull/9), estado `OPEN`, autor `LuisMiguel` (LuisMi), `reviewers: []`, `reviews: []`, `reviewRequests: []`, cuerpo vacío, sin checks reportados; el título referencia `(HIST-017)`.

**Revisión técnica:** no hay revisor asignado ni revisión registrada de una persona distinta del autor; es requisito de Done (`FRAMEWORK.md` §2, `git.md`) y debe cumplirse antes del merge. El agente no la sustituye.

**Reverificación y alcance:**
- `git diff --stat dcb5246..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` → vacío: lo verificado en `dcb5246` sigue vigente (HEAD = `dcb5246`).
- `origin/master..HEAD`: 3 commits, 52 ficheros (+1624/−247), todos dentro del alcance de `DESIGN-017` (`backend` `auth`/`users`/`shared`/configuración y tests, `backend/README.md`, `docs/api/error-codes.md`, `docs/design`, `docs/adr`, `docker-compose.yml`, `.env.example`); sin cambios en `backend/pom.xml`, `package*.json`, frontend, `backend/Dockerfile` ni imágenes.
- **Despliegue:** `docker-compose.yml` (`APP_FRONTEND_URL` obligatoria, `APP_SESSION_COOKIE_SECURE` por defecto `true`, `APP_SESSION_TIMEOUT=30m`, retirada de `APP_AUTH_SUCCESS_REDIRECT_URI`) y `.env.example` coinciden con `DESIGN-017` y con la sección Operación.
- **Árbol de trabajo:** `backend/.sonar/`, `utils/` y este `REPORT-017.md` están sin seguimiento y no forman parte de los commits de la PR; no incluir en el merge.

## Operación (solo si aplica)

Aplica: Feature con cambios de variables de entorno y artefactos de despliegue (`docker-compose.yml`, `.env.example`); sin cambios de imágenes ni de `backend/Dockerfile`. Todo lo medido se ejecutó contra el daemon aislado `dind` (`DOCKER_HOST=tcp://dind:2375`; Docker Server `27.5.1 linux/amd64`), sin usar el Docker del host. Contexto: diseño `docs/design/DESIGN-017.md` (+ ADR-019), G1 aprobado; código de aplicación verificado en `e242370` y artefactos de despliegue en `dcb5246`.

### Versiones y digests fijados

- `backend/Dockerfile:9` — `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`.
- `backend/Dockerfile:23` — `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`.
- `docker-compose.yml:62` — `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`.
- `docker buildx imagetools inspect <imagen> --format '{{json .Manifest.Digest}}'` para las tres imágenes devolvió exactamente los digests fijados; ninguna usa `latest`. Sin cambios de imágenes ni de `backend/Dockerfile`, y sin cambios de dependencias (según DESIGN-017 no aplica nueva consulta OSV).

### Cambio de artefactos en esta etapa

- `docker-compose.yml:24` — sustituye `APP_AUTH_SUCCESS_REDIRECT_URI` (eliminada) por `APP_FRONTEND_URL: "${APP_FRONTEND_URL:?...}"` obligatoria. `:25` — `APP_SESSION_COOKIE_SECURE` con defecto `true` (antes `false`). `:26` — añadida `APP_SESSION_TIMEOUT` con defecto `30m`.
- `.env.example:55-68` — documenta `APP_FRONTEND_URL` (sin valor real, con descripción http/https sin query ni fragmento), `APP_SESSION_COOKIE_SECURE=true` (producción/TLS; `false` solo local) y `APP_SESSION_TIMEOUT=30m`; retira `APP_AUTH_SUCCESS_REDIRECT_URI`. Sin secretos reales.
- `docker compose -p hist017devops --env-file /tmp/HIST-017/compose-vars.txt config --quiet` → exit 0 (variables de prueba no secretas).
- `docker compose -p hist017devops --env-file /tmp/HIST-017/compose-vars-missing.txt config --quiet` (sin `APP_FRONTEND_URL`) → exit 1 con `error while interpolating services.backend.environment.APP_FRONTEND_URL: required variable APP_FRONTEND_URL is missing a value: APP_FRONTEND_URL es obligatorio: URL base http/https del frontend, sin query ni fragmento`.

### Build, tamaño y reproducibilidad

- `time docker build --progress=quiet -t app-house-backend:0.1.0 ./backend` → OK, imagen `sha256:87a366b975e0e0073446242f731cf84cc0f3b01ff9e7214b3997c55b4d291def`; `real 0m37.510s`.
- `time docker build --progress=quiet --no-cache -t app-house-backend:hist017-repro ./backend` → OK, reconstrucción completa sin caché; imagen `sha256:b35055217136e35a9c97802e6cf38ab4c45e80d6ab8e1e395311a2ffb482eb76`; `real 2m4.359s`.
- `docker image inspect --format '{{.Size}}' app-house-backend:0.1.0` → `289579992` bytes; ídem para `app-house-backend:hist017-repro` → `289579992` bytes (build reproducible en tamaño).
- `docker image inspect --format '{{json .Config.User}}' app-house-backend:0.1.0` → `"10001:10001"`; `docker exec hist017devops-backend-1 id` → `uid=10001(app) gid=10001(app) groups=10001(app)` (`backend/Dockerfile:37`).

### Arranque, salud y variables efectivas

- `time docker compose -p hist017devops --env-file /tmp/HIST-017/compose-vars.txt up -d --wait` → OK; `real 0m20.510s`. (Un primer intento con variables de prueba sin `APP_INITIAL_ADMIN_EMAIL` falló como exige el bootstrap preexistente; se añadió un email de prueba no real y se repitió.)
- `docker compose -p hist017devops --env-file /tmp/HIST-017/compose-vars.txt logs --tail 40 backend`: perfil por defecto (sin `local`), `Flyway`: `Successfully validated 4 migrations`, `Schema "public" is up to date. No migration necessary`; `Started Application in 9.978 seconds (process running for 10.731)`; `Module catalog verified`; `Initial admin bootstrap completed`.
- `docker compose -p hist017devops --env-file /tmp/HIST-017/compose-vars.txt ps` → `backend` `Up ... (healthy)` con `0.0.0.0:18017->8080/tcp`; `postgres` `Up ... (healthy)`.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18017/actuator/health/readiness` → `{"status":"UP"}` y `HTTP 200`.
- `docker exec hist017devops-backend-1 printenv APP_SESSION_COOKIE_SECURE` → `true`; `printenv APP_SESSION_TIMEOUT` → `30m`; `printenv APP_FRONTEND_URL` → `http://dind:18017`.
- `docker run --rm --network hist017devops_default ... app-house-backend:0.1.0` sin `APP_FRONTEND_URL` y perfil por defecto (no `local`) → exit 1 con `IllegalStateException: app.auth.frontend-url (APP_FRONTEND_URL) is required` (`AuthSettings.java:41-42`, `AuthConfiguration.java:31`), mensaje claro de arranque.

### Recuperación

- `time docker restart -t 10 hist017devops-backend-1` → `real 0m0.751s`.
- `time docker compose -p hist017devops --env-file /tmp/HIST-017/compose-vars.txt up -d --wait` → `real 0m6.143s`, `backend` de nuevo `healthy`; `curl http://dind:18017/actuator/health/readiness` → `{"status":"UP"}` `HTTP 200`.

### Estático y secretos (gate 6)

- `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados (que no son ejemplo): 0`, `secretos confirmados (patron de token): 0`, `a revisar (clave con valor literal): 0`, `lint en lineas anadidas: 0`.
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:0.1.0` → solo variables base de la JRE (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`), sin tokens ni credenciales; `docker history app-house-backend:0.1.0` sin `COPY` de ficheros de entorno; `backend/.dockerignore:13-14` excluye `.env` y `*.env`.
- `docker-compose.yml:9-11` (`depends_on` con `condition: service_healthy`), `:36-41` y `:69-74` (health checks), `:42` y `:75` (`restart: unless-stopped`), `:45-51` (`read_only`, `tmpfs`, `cap_drop: ALL`, `no-new-privileges`), `:13` (puerto configurable) y `:67-68` (volumen `postgres-data`); sin puertos publicados para PostgreSQL (solo red interna de compose). `backend/Dockerfile:1-42`: multi-etapa, sin `latest`, usuario no root, solo el jar ejecutable.

### Limpieza

- `docker compose -p hist017devops --env-file /tmp/HIST-017/compose-vars.txt down` (sin `-v`) → contenedores y red `hist017devops_default` eliminados; no se ejecutó `prune` ni se borraron volúmenes ajenos.

### No medido

- Nada pendiente en esta etapa.

## Detalle de verificación (solo valores medidos)

### Comandos y resultados

- Backend: `./mvnw -B -ntp -l /tmp/HIST-017/mvn-verify.log verify` (desde `backend/`) → `BUILD SUCCESS`; `python3 scripts/mvn-summary.py /tmp/HIST-017/mvn-verify.log --wait 540` → `tests: 554 ejecutados, 0 fallos, 0 errores, 0 omitidos`; `jacoco: All coverage checks have been met.`; CSV `backend/target/site/jacoco/jacoco.csv` generado por JaCoCo en `verify`.
- Cobertura: `python3 scripts/jacoco-coverage.py --csv backend/target/site/jacoco/jacoco.csv --base origin/master --min 80` → `NUEVO/MODIFICADO (nivel clase): 97.0% (509/525 líneas) umbral 80% -> CUMPLE`; `GLOBAL (informativo): 98.5% (2493/2531 líneas)`. Por clase (menores): `AuthController.java` 90.0 % (18/20), `GoogleAuthenticationService.java` 87.8 % (65/74), `User.java`/`AuthSettings.java`/`OAuth2Login*`/`SecurityConfiguration.java`/`SessionCookie.java`/`InitialAdminService.java` 100 %; el resto 93.8–98.2 %.
- Duplicación (SonarQube `app-house-backend`, MCP `sonarqube`): `./mvnw -B -ntp -o -l /tmp/HIST-017/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.token="$SONAR_TOKEN" -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.exclusions=target/**,.sonar/** -Dsonar.scm.revision=dcb5246601008d8eda5e55c3fc22bcea3fc81ff0` → `ANALYSIS SUCCESSFUL` (log `:131`, SCM revision `:127`). Medidas: `duplicated_lines_density` 0.7 % (74 líneas), `new_duplicated_lines_density` 0.33719 % (74 líneas); `coverage` 96.8 %, `new_coverage` 96.4 %, `line_coverage` 98.5 %, `branch_coverage` 91.4 %; `bugs`/`new_bugs` 0; `code_smells` 1, `new_code_smells` 0; `vulnerabilities` 2, `new_vulnerabilities` 2; `new_violations` 2; `security_hotspots` 0; complejidad 926 / cognitiva 419 (informativos). Quality Gate `ERROR`: `new_coverage` OK (96.4 % ≥ 80), `new_duplicated_lines_density` OK (0.33719 % ≤ 3), `new_violations` ERROR (2, umbral 0).
- Issues Sonar (MCP): `java:S4502` (CRITICAL, OPEN, `SecurityConfiguration.java:119`, creado 2026-12-25 → SEC-010), `java:S3330` (MINOR, OPEN, `SecurityConfiguration.java:120`, `creationDate` 2026-12-22, preexistente y derivado de `XSRF-TOKEN` legible por JavaScript exigido en CA9), `java:S8786` (MAJOR, OPEN, `User.java:26`, preexistente) y 2 `java:S8786` `CLOSED` (`UpdateUserRequest.java:13-14`).
- Dependencias: `./mvnw -B -ntp -l /tmp/HIST-017/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-017/deps.txt` + `python3 scripts/osv-check.py /tmp/HIST-017/deps.txt` → 175 coordenadas Maven únicas, `CONTROL log4j-core:2.14.1 -> 8 avisos` (control operativo), `VULNERABILIDADES (ids): 0`. `backend/pom.xml`/`package*.json` sin cambios respecto a `origin/master`; imágenes y `backend/Dockerfile` sin cambios.
- Secretos: `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados (que no son ejemplo): 0`, `secretos confirmados (patron de token): 0`, `a revisar (clave con valor literal): 0`, `lint en lineas anadidas: 0`. `.env.example` (`APP_FRONTEND_URL=`, `APP_SESSION_COOKIE_SECURE=true`, `APP_SESSION_TIMEOUT=30m`) y `docker-compose.yml` (`${APP_FRONTEND_URL:?...}`) sin valores reales; `backend/Dockerfile` sin cambios.
- Despliegue: `git diff --stat dcb5246..HEAD -- .env.example docker-compose.yml backend/Dockerfile backend/.dockerignore backend/src/main/resources/application.yml backend/src/main/resources/application-local.yml backend/pom.xml` → vacío; la sección Operación de devops corresponde a los ficheros actuales de `dcb5246`. `git diff --stat e242370..HEAD -- backend/src/main` → vacío (código de aplicación sin cambios desde `e242370`).

### Criterios de aceptación (gate 5)

1. `mvn verify` en `backend/` compila y pasa todas las pruebas, incluidas las de HIST-010: `BUILD SUCCESS`, 554/0/0/0 (`AuthApiIntegrationTest.java`, adaptada a 302 y `CSRF_TOKEN_INVALID`).
2. `APP_FRONTEND_URL` define la URL base; default local y fallo fuera de `local` si falta: `AuthSettings.java:39-74`, `AuthSettingsTest.java`, `AuthFrontendUrlStartupFailureTest.java:32-55`, `AuthApiIntegrationTest.java:114-125`, `application.yml:71`, `application-local.yml:7-9`.
3. Login correcto redirige a `APP_FRONTEND_URL`: `OAuth2LoginSuccessHandler.java:60-67`, `FrontendRedirects.java:24-26`, `AuthApiIntegrationTest.java:141-164`, `OAuth2LoginSuccessHandlerTest.java:78-115`.
4. Login denegado redirige a `${APP_FRONTEND_URL}/login?error=<código>` con los seis códigos y sin sesión válida: `FrontendRedirects.java:28-47`, `AuthApiIntegrationTest.java:165-248`, `OAuth2LoginSuccessHandlerTest.java:161-214` (contexto limpio, sesión invalidada y cookie `JSESSIONID` caducada).
5. Redirecciones solo a `APP_FRONTEND_URL`; parámetros de la petición no alteran destino: `FrontendRedirects.java:11-49`, `AuthSettings.java:39-74` (sin query/fragmento/credenciales), `AuthApiIntegrationTest.java:224-249`, `OAuth2LoginSuccessHandlerTest.java:204-214`.
6. `/api/v1/**` mantiene 401/403 uniformes en JSON: `GlobalExceptionHandler.java:94-110`, `AuthEntryPointAndAccessDeniedHandlerTest.java`, `AuthApiIntegrationTest.java:127-139`, `:286-310`, `:331-437`.
7. Eventos por puerto de dominio y persistencia en `audit`; no verificado genera `LOGIN_DENIED_EMAIL_NOT_VERIFIED`: `GoogleAuthenticationService.java:72-73`, `:141-150`; `AccessLogTypeMapper.java:33`; `AuthApiIntegrationTest.java:186-196`; `AuditPersistenceIntegrationTest.java`.
8. Cookie `HttpOnly`, `SameSite=Lax`, `Secure` configurable (`true` por defecto salvo `local`), plazo de inactividad configurable y documentado: `application.yml:37-44`, `application-local.yml:7-13`, `SessionCookieDefaultIntegrationTest.java:28-51`, `SessionCookieLocalIntegrationTest.java:27-51`, `SessionCookieOverrideIntegrationTest.java:22-28`, `backend/README.md:440-444`.
9. CSRF `XSRF-TOKEN` legible y `X-XSRF-TOKEN` obligatoria en `POST`/`PUT`/`PATCH`/`DELETE` de `/api/v1/**` incluido logout, GET exenta, fallo `403 CSRF_TOKEN_INVALID`: `ApiCsrfProtectionMatcher.java:13-40`, `SecurityConfiguration.java:106-121`, `GlobalExceptionHandler.java:100-104`, `AuthAccessDeniedHandler.java:28-31`, `ErrorCode.java:13`, `AuthApiIntegrationTest.java:439-481` y pruebas de logout, `GlobalExceptionHandlerTest.java:220-230`, `docs/api/error-codes.md`.
10. Sin CORS y documentado: `grep` en `backend/src/main` de `CorsConfigurationSource|Access-Control-Allow|\.cors\(` → 0 coincidencias; `SecurityConfiguration.java:110-129`; `backend/README.md:455-456`; `docs/adr/ADR-019.md`.
11. Nombres del administrador vacíos completados en primer login correcto sin sobrescribir: `User.java:28-47`, `:223-243`, `InitialAdminService.java:32-33`, `:88-97`, `GoogleAuthenticationService.java:110-117`; `UserTest.java`, `GoogleAuthenticationServiceTest.java:115-170`, `AuthApiIntegrationTest.java:251-285`, `InitialAdminServiceTest.java`, `InitialAdminIntegrationTest.java`.
12. Pruebas de redirección/códigos/destino fijo/cookie/CSRF/completado: `AuthApiIntegrationTest.java`, `FrontendRedirectsTest.java`, `SessionCookie*IntegrationTest.java`, `ApiCsrfProtectionMatcherTest.java`, `UserTest.java`, `GoogleAuthenticationServiceTest.java`, `OAuth2LoginSuccessHandlerTest.java`, `OAuth2LoginFailureHandlerTest.java`, `AuthSettingsTest.java`, `AuthFrontendUrlStartupFailureTest.java`.
13. OpenAPI refleja autenticación y `X-XSRF-TOKEN`; `CSRF_TOKEN_INVALID` en catálogo: `OpenApiConfiguration.java:40-140`, `AuthController.java:54-120`, `AuthApiIntegrationTest.java:510-561`, `docs/api/error-codes.md`, `ErrorCodesCatalogTest.java`.
14. JaCoCo genera CSV en `mvn verify` y cobertura ≥ 80 % del código nuevo: CSV leído por el script; 97.0 % (509/525), `new_coverage` Sonar 96.4 %.
15. Ningún secreto en código ni configuración: `secret-scan.py --base origin/master` con 0/0/0/0; `.env.example`/`docker-compose.yml` sin valores reales; `backend/Dockerfile` sin secretos.

## Historial

- it.1 (2026-12-25): verify completo sobre `dcb5246`; gates 1-8 y 11 ✅, 9-10 n.a., 12 conservado de devops y coherente con `dcb5246`; cobertura nuevo/modificado 97.0 %, duplicación new 0.337 %, OSV 0 vulnerabilidades, secretos 0; único hallazgo abierto SEC-010 (Media, Sonar `java:S4502` en `SecurityConfiguration.java:119`, sin superficie mutante afectada hoy); resultado OK.
