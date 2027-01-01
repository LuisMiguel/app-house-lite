# REPORT-044

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-044 (deuda técnica de calidad y dependencias: VAL-031, VAL-029, VAL-032, SEC-018) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Pendiente de verify y review · devops: gate 12 ✅ con observación DEP-015 (Media, fuera del alcance de este cambio) |
| **Verificado (ver Gates)** | Gate 12 ✅; resto pendiente de verify/review · hallazgos abiertos: C/A/M/B = 0/0/1/0 (DEP-015) |
| **Debes mirar tú** | Aceptación de riesgos RSK-264 a RSK-267 (G1) · acción planificada de DEP-015 · revisor técnico de la PR #39 distinto del autor · evidencia de cierres documentales que aporte verify |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-044.md` (HIST-044) · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-044.md` · PR #39 / rama `feature/hist-044-calidad-dependencias` · Commit verificado: `2cce36f` · Iteraciones: dev 1, verify 1, devops 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | Backend `./mvnw -B -ntp verify` → `BUILD SUCCESS` (5:40); frontend `npm run build:prod` exit 0 (`Application bundle generation complete. [22.810 s]`, warning de presupuesto 563.73 kB > 500 kB informativo) y `ng test` compila specs | 2cce36f |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | Backend `mvn verify`: 1287 ejecutados / 0 fallos / 0 errores / 0 omitidos, `All coverage checks have been met`; frontend `npm run lint` exit 0, `npm run api:check` OK (145 ficheros), `NODE_OPTIONS=--max-old-space-size=1024 npm run test:ci` → 85 ficheros / 871 tests / 0 fallidos (ver nota de contención de memoria en §Detalle) | 2cce36f |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | Backend `scripts/jacoco-coverage.py --base fa6c289`: 92.7 % (783/845) nuevo/modificado, global 96.3 % (9794/10174); Sonar `new_coverage` 93.1 %, `new_line_coverage` 96.2 %. Frontend sin cambios en `src/`: cobertura v8 global Statements 98.05 %, Branches 94.08 %, Functions 97.79 %, Lines 97.94 % (umbrales 80 %); Sonar `new_coverage` 96.4 % | 2cce36f |
| 4 | Duplicación | ✅ | Sonar `app-house-backend` (revisión `2cce36f`): `duplicated_lines_density` 1.0 %, `new_duplicated_lines_density` 0.40425 %; `app-house-lite-frontend`: 1.1 % / 0.4115 % (umbral ≤ 5 %) | 2cce36f |
| 5 | Criterios de aceptación | ❌ | Criterios 1-5 y 7-10 con evidencia; **criterio 6 incumplido**: issue nuevo `java:S5998` en `AqualiaBillParser.java:47` (VAL-033, Alta) y Quality Gate backend `ERROR` por `new_violations=2` (uno de este cambio; el otro `java:S3330` preexistente en `SecurityConfiguration.java:121`). Los 8 avisos de VAL-031 y el `java:S5863` de VAL-029 están `CLOSED`; VAL-028/VAL-030/REV-042 documentados; `npm audit` y OSV 0 avisos; e2e `mobile-chromium` › `mail filters` falla de forma determinista y preexistente (VAL-034, Media). Detalle en §Detalle de verificación | 2cce36f |
| 6 | Secretos | ✅ | `scripts/secret-scan.py --base fa6c289`: ficheros `.env` versionados 0, secretos confirmados 0, a revisar 0, lint en líneas añadidas 0; Sonar `security_hotspots` 0 / `new_security_hotspots` 0 (backend) y 0 (frontend); consolidada la evidencia de devops en §Operación | 2cce36f |
| 7 | Vulnerabilidades críticas | ✅ | `npm audit --json` (frontend): 0 vulnerabilidades (info/low/moderate/high/critical = 0/0/0/0/0; 801 dependencias); `scripts/osv-check-npm.py`: 759 paquetes, control `log4j-core:2.14.1 -> 8 avisos`, 0 avisos; backend `scripts/osv-check.py /tmp/HIST-044/deps.txt`: 185 coordenadas, control 8 avisos, 0 vulnerabilidades (`backend/pom.xml` sin cambios) | 2cce36f |
| 8 | Seguridad de código | ✅ | Cambio limitado a flags/patrones regex, `parseIssuer` sin regex y una aserción de test: sin endpoints, DTOs, validación de entrada, logs ni datos sensibles nuevos (`AqualiaBillParser.java:38-53,903-928`, `InvoicePdfTextSupport.java:31-41`; `grep` sin `Logger`/`System.out`/`printStackTrace` en ficheros tocados); errores centralizados sin cambios | 2cce36f |
| 9 | Regresión (Bugfix) | n.a. | Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Feature (no Refactor); el diff de tests solo añade casos y sustituye la aserción tautológica de `ProcessorPasswordTest.java:63` por una comprobación significativa | 2cce36f |
| 11 | Documentación | ✅ | `git diff --stat fa6c289..HEAD -- docs/api backend/README.md frontend/README.md` vacío; `api:check` OK (145 ficheros); sin cambios de API/OpenAPI/modelo/migraciones; READMEs no afectados (sin referencias a `glob`/`minimatch` ni al comportamiento modificado) | 2cce36f |
| 12 | Operación | ✅ | Versiones fijadas, no root, `docker compose up -d --wait` healthy (backend/nginx/postgres), `/actuator/health/readiness` 200 `{"status":"UP"}`, smoke HTTP completo OK, recuperación tras reinicio 4.609 s, backend reproducible bit a bit (`rewrite-timestamp`, dos builds → mismo `image ID`), 0 secretos; detalle en §Operación | 2cce36f |
| 13 | Trazabilidad | — | pendiente de review | — |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-015 | Media | Reproducibilidad de la imagen frontend: dos `docker buildx build --no-cache --build-arg SOURCE_DATE_EPOCH=1798502400 --output type=docker,rewrite-timestamp=true` con el builder `hist044-builder` producen distinto `image ID` (`d51205d0…` vs `cdc1d0d5…`) por la capa `RUN apk upgrade --no-cache` (`frontend/Dockerfile:23-24`); las capas de configuración Nginx y del `dist` de Angular son idénticas (mismos digests), igual que `/etc/apk/world`, `/lib/apk/db/installed`, `scripts.tar.gz` y `triggers`. Limitación preexistente, no causada por HIST-044: `DESIGN-044` excluye cambios en `frontend/Dockerfile`/`docker-compose.yml`/CI. | Acción planificada: documentar la limitación en ADR-029/`docs/operations/despliegue.md` §6.1 o normalizar la capa `apk upgrade` del Dockerfile frontend en una historia técnica futura. No requiere volver a `dev`: el cambio de dependencias no introduce la diferencia y el contenido del build Angular es idéntico entre builds. |
| VAL-033 | Alta | El análisis Sonar del commit `2cce36f` detecta un issue nuevo `java:S5998` (MAJOR, BUG: "Refactor this repetition that can lead to a stack overflow for large inputs") en `AqualiaBillParser.java:47`, patrón `USERS_SUFFIX_PATTERN` con la repetición anidada `(?:\s++\S++)*`; fecha de creación 2027-01-01T12:09:49, coincidente con el commit `71791ba`. Incumple el criterio 6 (sin issues nuevos en líneas modificadas) y deja el Quality Gate de `app-house-backend` en `ERROR` por `new_violations=2` (este issue más el preexistente `java:S3330` en `SecurityConfiguration.java:121`). Los 8 avisos de VAL-031 y el `java:S5863` de VAL-029 sí figuran `CLOSED`. | Volver a `dev`: eliminar la repetición anidada de `USERS_SUFFIX_PATTERN` (cuantificador posesivo o estructura equivalente sin repetición interna, conservando grupos de captura, anclas y comportamiento), añadir/ajustar test de entrada larga, reejecutar `mvn verify` y el análisis Sonar, y actualizar el REPORT. |
| VAL-034 | Media | Fallo determinista preexistente en `e2e/a11y.spec.ts:477` (`mail filters`, proyecto `mobile-chromium`): `getByText('Facturas').first()` resuelve a un `<span matlistitemtitle>` oculto del menú móvil y `toBeVisible()` falla (`Received: hidden`); reproducido por verify en `2cce36f` (1 test, 1 fallido). No causado por HIST-044: `git diff --stat fa6c289..HEAD -- frontend/src frontend/e2e frontend/playwright.config.ts` vacío y solo cambiaron overrides de toolchain (`glob`/`minimatch`). | Acción planificada: corregir el selector del test (acotarlo al contenido principal o al heading de la pantalla) en una historia técnica posterior; fuera del alcance de DESIGN-044 (excluye cambios funcionales de frontend). No bloquea. |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-264 | Override mayor `glob` 14→15 rompa consumidor de toolchain | Media | Validado por dev con `npm run verify`/Playwright según DESIGN; esta etapa confirma build y arranque en `dind` | Persona G1 2027-01-01 |
| RSK-265 | Simplificación de regex altere extracción en casos límite | Media | Suites existentes + casos nuevos en dev; verificación pendiente | Persona G1 2027-01-01 |
| RSK-266 | `npm audit` muestre avisos moderados adicionales | Baja | `osv-check-npm.py` en commit `2cce36f`: 0 avisos en 759 paquetes | Persona G1 2027-01-01 |
| RSK-267 | Commit accidental de PDFs de `docs/evidence` o datos personales | Baja | `git status` mantiene los PDFs sin seguimiento fuera de los commits del cambio; no se commitea REPORT ni evidencias PDF en esta etapa | Persona G1 2027-01-01 |

Sin excepciones `EXC-`.

## Desviaciones respecto al DESIGN

Ninguna. No fue necesario cambiar `docker-compose.yml`, `backend/Dockerfile`, `frontend/Dockerfile`, CI ni `.env.example`: `docker-compose.yml` y CI no cambian; `frontend/Dockerfile` no cambia (la diferencia de reproducibilidad de la capa `apk` del frontend queda registrada como DEP-015, preexistente y fuera del alcance aprobado).

## Trazabilidad y PR

`HIST-044` → `DESIGN-044` → commits `(HIST-044)` de dev (`71791ba`, `40e4731`, `0b5abd6`, `2cce36f`) → `REPORT-044` (verify, devops, review) → PR #39 (OPEN, rama `feature/hist-044-calidad-dependencias`). Revisor técnico pendiente de review; el merge solo tras G2.

## Operación (solo si aplica)

Validación operativa en el daemon `dind` sobre el commit `2cce36f` (HEAD de `feature/hist-044-calidad-dependencias`), sin tocar ficheros de despliegue.

### Versiones, estática y secretos

- Imágenes fijadas por etiqueta exacta + digest (sin `latest`; `grep` sin coincidencias `:latest` en `docker-compose.yml`, `backend/Dockerfile`, `frontend/Dockerfile`):
  - `backend/Dockerfile:9` `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`
  - `backend/Dockerfile:28` `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`
  - `frontend/Dockerfile:7` `node:22.24.0-alpine@sha256:b68355f52e69a1401b0dfa53f8655f4fe906cf92729e6a5a4b25966de109c975`
  - `frontend/Dockerfile:18` `nginx/nginx-unprivileged:1.30.9-alpine@sha256:eacb615ec4fa54e6b5d0781606f43b015fcee40016a309be63f22b41464d0ec8`
  - `docker-compose.yml:5,94` tags de aplicación por defecto `0.1.0` (en la medición se usaron tags locales fijos `hist044-repro-a`); `docker-compose.yml:133` `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`.
- Usuario no root: `backend/Dockerfile:60` `USER 10001:10001`; `frontend/Dockerfile:33` `USER 101:101` (`:22` `USER root` solo durante la etapa de construcción antes de volver a `101:101`). Contextos sin entorno local: `backend/.dockerignore:12-14`, `frontend/.dockerignore:1-3`.
- Puertos y redes: solo `nginx` publica puerto (`docker-compose.yml:102-103`, `${APP_BIND_ADDR}:${APP_HOST_PORT} → 8080`; en la medición `0.0.0.0:8082`); `backend` solo `expose: 8080` (`:15-16`); `postgres` sin puertos; red `app-net` (`:90-91,126-127,154-155`); volúmenes `attachments-data` (`:67-68`) y `postgres-data` (`:138-139`).
- Políticas de reinicio: `restart: unless-stopped` en `docker-compose.yml:75` (backend), `:110` (nginx), `:146` (postgres). Health checks en `:69-74`, `:104-109`, `:140-145`; `depends_on` con `condition: service_healthy` en `:11-13` (backend→postgres) y `:98-100` (nginx→backend); endurecimiento `read_only`, `cap_drop: ALL`, `no-new-privileges` en `:76-84` y `:111-120`, `:147-148`.
- Secretos: `python3 scripts/secret-scan.py --base fa6c289` → `ficheros .env versionados: 0`, `secretos confirmados: 0`, `a revisar: 0`, `lint en lineas anadidas: 0`. `grep` de patrones de credenciales en `docker-compose.yml`/Dockerfiles: 0 coincidencias. `.env.example` sin valores reales (solo placeholders/vacíos). `docker image inspect --format '{{json .Config.Env}}'` en backend y frontend: solo variables base de imagen (JAVA_HOME/LANG/PATH/JAVA_VERSION en backend; PATH/NGINX_VERSION/PKG_RELEASE/DYNPKG_RELEASE/NJS_VERSION/NJS_RELEASE en frontend), sin secretos. No se ha leído el `.env` local.
- Sin cambios en ficheros de despliegue: `python3 scripts/repo-state.py` en `2cce36f` lista 8 ficheros cambiados vs `fa6c289`, ninguno es `docker-compose.yml`, Dockerfile, CI, `pom.xml` ni `.env.example`; no existe configuración CI en el repositorio.
- Dependencias fijadas: `frontend/package.json:42,44` overrides exactos `glob@>=8.0.0 <16.0.0: 15.0.21` y `minimatch@>=7.0.0 <11.0.8: 11.0.33`; `frontend/package-lock.json` lockfileVersion 3 con versiones exactas. `python3 scripts/osv-check-npm.py` → `paquetes unicos: 759`, `CONTROL log4j-core:2.14.1 -> 8 avisos`, `AVISOS EN PAQUETES: 0`.

### Build y reproducibilidad

Comandos medidos (contexto `backend/` o `frontend/`):

- `time docker build --progress=quiet --build-arg SOURCE_DATE_EPOCH=1798502400 -t app-house-backend:hist044-r1 backend` → `real 0m55.886s`.
- `time docker build --progress=quiet -t app-house-frontend:hist044-r1 frontend` → `real 1m7.610s`.
- Reconstrucción `--no-cache` con driver por defecto (`docker build`): backend `real 3m2.427s`, imagen distinta de `r1` (`7575dc9d…` vs `41e1a838…`) por metadatos de capa sin normalizar, como ya documenta ADR-029/`docs/operations/despliegue.md` §6.1.
- Reproducibilidad backend (ADR-029, builder `hist044-builder` `--driver docker-container`, BuildKit `v0.35.2`):
  - `time docker buildx build --builder hist044-builder --no-cache --progress=quiet --build-arg SOURCE_DATE_EPOCH=1798502400 --output type=docker,rewrite-timestamp=true,name=app-house-backend:hist044-repro-a backend` → `real 3m1.489s`, `sha256:8fff58801466b5d266db178e5a0a0cd8a05b8f24ea6cdf4d57b1a3bd1ee983ac`.
  - Segunda ejecución (`hist044-repro-b`) → `real 2m44.237s`, mismo `image ID` `sha256:8fff58801466b5d266db178e5a0a0cd8a05b8f24ea6cdf4d57b1a3bd1ee983ac`; `Size=304172353` bytes; `Created=2026-12-29T00:00:00Z`; `User=10001:10001`; `sha256` de `/app/app.jar` `727daccfe86865ce9f5954e6d9f3820f214f76b3d0fe63d90417784230c40962`.
- Reproducibilidad frontend con el mismo builder y `SOURCE_DATE_EPOCH=1798502400`:
  - Ejecución A: `time docker buildx build --builder hist044-builder --no-cache --progress=quiet --build-arg SOURCE_DATE_EPOCH=1798502400 --output type=docker,rewrite-timestamp=true,name=app-house-frontend:hist044-repro-a frontend` → `real 1m4.821s`, `image ID` `sha256:d51205d0ba91bef16731907478cde6c8923a0302a0ee9ff8acbec78d6cb4d417`, `Size=63934433` bytes, `Created=2026-12-29T00:00:00Z`, `User=101:101`.
  - Ejecución B: `real 0m49.808s`, `image ID` `sha256:cdc1d0d57dce63ab4c103030e846464b04fc8d91b5f4bd6c978d3f70de9c3d60`, mismo tamaño `63934433` bytes; capa de `dist` Angular y capas de configuración Nginx idénticas (digests `212ee198…`, `13fc78d7…`, `bb4a2d12…`), pero difiere la capa `RUN apk upgrade --no-cache` (digest `e343d584…` vs `1f2204db…`); los ficheros comprobados del árbol de runtime (`/usr/share/nginx/html/*`, `/etc/apk/world`, `/lib/apk/db/installed`, `scripts.tar.gz`, `triggers`) coinciden en `sha256`. Registrado como DEP-015 (Media, preexistente, sin cambios en Dockerfile).

### Arranque, salud, recuperación y prueba HTTP

- `time docker compose -p hist044 --env-file /tmp/HIST-044/compose-vars.txt up -d --wait --no-build` (variables de prueba en `/tmp/HIST-044/compose-vars.txt`, sin secretos reales) → `real 0m28.316s`; `postgres`, `backend` y `nginx` en `healthy`.
- `docker compose -p hist044 --env-file /tmp/HIST-044/compose-vars.txt ps` → `hist044-postgres-1` `Up (healthy)` `postgres:17.6-alpine@sha256:ef257d…`, `hist044-backend-1` `Up (healthy)` `app-house-backend:hist044-repro-a`, `hist044-nginx-1` `Up (healthy)` `app-house-frontend:hist044-repro-a` con `0.0.0.0:8082->8080/tcp`.
- Salud: `curl -sS -o /dev/null -w '%{http_code} %{content_type}' http://dind:8082/healthz` → `200 text/plain`; `docker compose ... exec -T backend wget -q -O - http://127.0.0.1:8080/actuator/health/readiness` → `{"status":"UP"}`.
- Smoke HTTP: `python3 scripts/smoke-compose.py --base-url http://dind:8082` → todas las comprobaciones OK (`/login` 200 con `<app-root>`, CSP y cabeceras de seguridad, assets con hash 200 y cache inmutable, `/api/v1/ping` 200 `status=ok`, `/oauth2/authorization/google` 302 con `redirect_uri=http://dind:8082/login/oauth2/code/google` y cookie `JSESSIONID` HttpOnly/SameSite=Lax, logout sin CSRF 403 `CSRF_TOKEN_INVALID` y con token válido 401).
- Recuperación: `docker restart hist044-backend-1` y `time docker compose -p hist044 --env-file /tmp/HIST-044/compose-vars.txt up -d --wait --no-build` → `real 0m4.609s` hasta `backend`/`nginx`/`postgres` `Healthy`; `GET http://dind:8082/healthz` → `200`.
- Logs de arranque (`docker compose ... logs --tail 40 backend`): `Started Application in 14.593 seconds`, Flyway `Schema "public" is up to date. No migration necessary.`, `Module catalog verified`, `Initial admin bootstrap completed`, sin errores.
- Limpieza: `docker compose -p hist044 --env-file /tmp/HIST-044/compose-vars.txt down` (sin `-v`; volúmenes del proyecto conservados), `docker buildx rm hist044-builder` y retirada de las imágenes temporales de la medición; sin `prune` ni borrado de volúmenes ajenos.

## Detalle de verificación (solo valores medidos)

- **Backend (commit `2cce36f`):** `./mvnw -B -ntp -l /tmp/HIST-044/mvn-verify.log verify` → `BUILD SUCCESS` (5:40), 1287 pruebas / 0 fallos / 0 errores / 0 omitidos; JaCoCo `All coverage checks have been met`. `python3 scripts/jacoco-coverage.py --base fa6c289` → 92.7 % (783/845) nuevo-modificado; global 96.3 % (9794/10174); `AqualiaBillParser` 90.6 % (591/652), `InvoicePdfTextSupport` 99.5 % (192/193).
- **SonarQube backend (análisis actualizado sobre `2cce36f`):** `./mvnw -B -ntp org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.exclusions=target/**,.sonar/** -Dsonar.working.directory=/tmp/HIST-044/scannerwork` → `ANALYSIS SUCCESSFUL`, SCM revisión `2cce36f92a65f0d194d3f77c2b3a7f277055a8c5`. MCP `sonarqube`: `duplicated_lines_density` 1.0 %, `new_duplicated_lines_density` 0.40425 %, `new_coverage` 93.1 %, `new_line_coverage` 96.2 %, `violations` 2, `new_violations` 2, `bugs` 1, `code_smells` 0, `vulnerabilities` 1 (histórica), `security_hotspots` 0, complejidad 3905 / cognitiva 2634 (informativas); Quality Gate `ERROR` por `new_violations=2`. Issues abiertos: `java:S5998` en `AqualiaBillParser.java:47` (nuevo, VAL-033) y `java:S3330` en `SecurityConfiguration.java:121` (preexistente, creado 2026-12-22, fichero no tocado). Issues en estado `CLOSED`/resuelto: los 8 avisos de VAL-031 (5 `java:S8786` y 3 `java:S5866` en `AqualiaBillParser` e `InvoicePdfTextSupport`) y el `java:S5863` de `ProcessorPasswordTest.java:63` (VAL-029). `IberdrolaBillParser` sin issues abiertos (VAL-028).
- **Frontend (commit `2cce36f`; `frontend/src`, `frontend/e2e` y configuración sin cambios):** `npm run lint` exit 0 sin salida; `npm run api:check` → `OK: cliente OpenAPI sincronizado con docs/api/openapi.json (145 ficheros)`; `NODE_OPTIONS=--max-old-space-size=1024 npm run test:ci` → `Test Files 85 passed (85)`, `Tests 871 passed (871)`, cobertura v8 Statements 98.05 % (8499/8668), Branches 94.08 % (3945/4193), Functions 97.79 % (1285/1314), Lines 97.94 % (7018/7165); `npm run build:prod` exit 0 (`Application bundle generation complete. [22.810 s]`, warning informativo de presupuesto 563.73 kB > 500 kB). Nota: `npm run verify` completo se intentó en tres ocasiones y falló en la fase de tests por contención de memoria del host (`ENOMEM` y 3 timeouts de 5000 ms no reproducidos en `test:ci` aislado); cada paso se validó por separado con éxito (lint, api:check, test:ci 871/871, build:prod).
- **SonarQube frontend:** proyecto `app-house-lite-frontend` (último análisis 2027-01-01T00:00:05, anterior a los commits; `src`/`e2e` idénticos a la base `fa6c289`): Quality Gate `OK` (`new_coverage` 96.4, `new_duplicated_lines_density` 0.4115, `new_violations` 0), `duplicated_lines_density` 1.1 %, `violations` 1 (`typescript:S6268` preexistente en `app-icons.service.ts:42`), `security_hotspots` 0. `typescript:S2068` en `src/testing/transloco-testing.ts` (clave `abe5c345-…`, creación 2026-12-31T08:02:48) en estado `RESOLVED` ⇒ VAL-030 cerrado documentalmente.
- **Cierres documentales (criterio 8) y REV-042:** VAL-028 sin issues abiertos de `IberdrolaBillParser` en el análisis actual; VAL-030 `RESOLVED` (arriba); REV-042 histórico: `gh pr view 34` → `{"number":34,"state":"MERGED","mergedAt":"2026-12-31T08:02:49Z","title":"feat: Processor Iberdrola Invoice (HIST-040)"}`. Sin modificar reportes históricos.
- **Dependencias (criterio 4):** `npm audit --json` (frontend) → `vulnerabilities: {}`, `metadata.vulnerabilities` info/low/moderate/high/critical = 0/0/0/0/0 (801 dependencias: 88 prod, 714 dev, 148 opcional, 3 peer); `python3 scripts/osv-check-npm.py` → `paquetes unicos: 759`, control `log4j-core:2.14.1 -> 8 avisos`, `AVISOS EN PAQUETES: 0` (VAL-032 y SEC-018 cerrados por medición). Backend: `mvnw dependency:list` + `python3 scripts/osv-check.py /tmp/HIST-044/deps.txt` → `coordenadas Maven unicas: 185`, control 8 avisos, `VULNERABILIDADES (ids): 0`. `frontend/package-lock.json`: `glob@15.0.21`, `minimatch@11.0.33`, `path-scurry@4.1.8` con `resolved`/`integrity` fijos; sin `glob`/`minimatch` anidados en el rango del override (los `minimatch` anidados son de eslint 3.x, fuera de `>=7.0.0 <11.0.8`).
- **Pruebas E2E aplicables (criterios 4-5):** `npx playwright test e2e/a11y.spec.ts --project=mobile-chromium -g "mail filters"` → `1 failed` en `e2e/a11y.spec.ts:477`: `getByText('Facturas').first()` resuelve a `<span matlistitemtitle>` oculto del menú móvil (`Received: hidden`). Dev reportó en la suite completa 233 pasan, 2 omitidos y 1 fallo (este). Preexistente y determinista: diff vacío en `frontend/src`, `e2e` y `playwright.config.ts` respecto a `fa6c289`; registrado como VAL-034 (Media).
- **Pruebas backend de VAL-031/VAL-029:** `AqualiaBillParserTest` +94 líneas (casos `Factura N.º:`, `Factura N°:`, `CONTRATO n.º:`, actividad con `Ñ` y acentos, `USUARIOS 12`/`USUARIOS 5`, emisor `Aqualia, S.A.,` / `Ayuntamiento de X;` / `Aqualia:`, 4000 espacios y actividad larga) e `InvoicePdfTextSupportTest` +18 líneas (`DÍAS`/`días`/`Día`/`dias`, `kWh`/`kW`, `DÍAX` negativo, `€`/`EUR`/`eur`); `ProcessorPasswordTest` sustituye `isSameAs` por `isInstanceOf(ProcessorPasswordChange.Keep.class)` y valida `CreateMailFilterCommand` con `KEEP` sin lanzar; suite completa 1287/1287.
- **Git y PDFs (criterio 10):** `python3 scripts/repo-state.py` → 8 ficheros cambiados vs `fa6c289` (ningún PDF); `git ls-files docs/evidence` solo `.gitkeep`; `docs/evidence/*.pdf`, `docs/backlog/aqualia.pdf`, `utils/` y `REPORT-044.md` quedan sin seguimiento y fuera de los commits de dev.
- **Gate 12:** reutilizado de devops en `2cce36f` (HEAD no tiene cambios posteriores; `git diff --stat 2cce36f..HEAD` vacío; sin cambios en ficheros de despliegue).
- **Comandos ejecutados (resumen):** `mvnw verify`, `jacoco-coverage.py --base fa6c289`, `sonar:sonar` + MCP `sonarqube`, `npm run lint`, `npm run api:check`, `npm run test:ci`, `npm run build:prod`, `npx playwright test e2e/a11y.spec.ts --project=mobile-chromium -g "mail filters"`, `npm audit --json`, `osv-check-npm.py`, `mvnw dependency:list` + `osv-check.py`, `secret-scan.py --base fa6c289`, `gh pr view 34`, `repo-state.py`, `next-finding-id.py`.

## Historial

- it.1 (2027-01-01): devops · validación en `dind` sobre `2cce36f`: build backend/frontend OK, backend reproducible bit a bit, `up --wait` healthy en 28.316 s, recuperación 4.609 s, smoke HTTP OK, 0 secretos, 0 avisos OSV npm; gate 12 ✅, DEP-015 (Media) por reproducibilidad bit a bit de la capa `apk` de la imagen frontend (preexistente).
- it.1 (2027-01-01): verify · gates 1-4, 6-8 y 11 ✅ (1287 tests backend / 871 frontend, cobertura nuevo/modificado 92.7 % backend y 96.4 % Sonar frontend, duplicación ≤ 1.1 %, `npm audit` y OSV 0 avisos, 0 secretos); gate 5 ❌ por criterio 6: issue nuevo `java:S5998` en `AqualiaBillParser.java:47` (VAL-033, Alta) y QG backend `ERROR` (`new_violations=2`); los 8 avisos de VAL-031 y el `java:S5863` de VAL-029 `CLOSED`; VAL-028/VAL-030/REV-042 documentados; e2e `mail filters` falla preexistente (VAL-034, Media); gate 12 reutilizado de devops en `2cce36f`. Resultado: BLOQUEADO → dev.
