# REPORT-034

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-034 (despliegue conjunto de frontend, backend y PostgreSQL) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Pendiente de verify y review |
| **Verificado (ver Gates)** | Pendiente de verify y review · hallazgos abiertos: B = 1 (DEP-014) |
| **Debes mirar tú** | Pendiente de verify y review |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(pendiente: la registra el agente tras tu respuesta)_ |

## Metadatos

Origen: HIST-034 · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-034.md` · PR / rama: sin PR; rama `feature/HIST-034-deployment` · Commit verificado: `e1f7ed2` (código y artefactos de despliegue sin cambios desde `9656433`; el único cambio posterior es este REPORT) · Iteraciones: devops 2 (segunda invocación de cierre); verify 1; review pendiente.

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-034/mvn-verify.log verify` → `BUILD SUCCESS` (3:06 min); build Docker de ambas imágenes medido en Operación | `e1f7ed2` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 1078 ejecutadas, 0 fallos, 0 errores, 0 omitidas; nueva `ForwardedHeadersOAuthRedirectIntegrationTest` 4/4 | `e1f7ed2` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | Sin clases main modificadas (solo `application.yml` y un test): `python3 scripts/jacoco-coverage.py --base 18fb914` sin clases medibles; JaCoCo check ≥ 80 % OK; global 97.2 % (7152/7358); Sonar `new_coverage` 95.0 %, `new_line_coverage` 97.1 % | `e1f7ed2` |
| 4 | Duplicación | ✅ | SonarQube MCP `app-house-backend` (`sonar-maven-plugin:4.0.0.4121`, SCM `e1f7ed2`): global 1.1 % (274 líneas, 13 ficheros preexistentes), `new_duplicated_lines_density` 0.46 % (≤ 5 %); QG `ERROR` solo por `new_violations=7` de issues preexistentes fuera del diff | `e1f7ed2` |
| 5 | Criterios de aceptación | ✅ | CA1–CA11 con evidencia (código, tests, smoke y Operación); detalle en Detalle de verificación | `e1f7ed2` / `9656433` |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base origin/master`: 0 confirmados, 0 `.env` versionados, 0 a revisar, 0 lint; imágenes sin secretos y `.dockerignore` excluye `.env`/`*.env` (Operación); Sonar `security_hotspots` 0 | `e1f7ed2` / `9656433` |
| 7 | Vulnerabilidades críticas | ✅ | Manifiestos (`pom.xml`, `package.json`, `package-lock.json`) sin cambios; `dependency:list` (179 coords) + `python3 scripts/osv-check.py /tmp/HIST-034/deps.txt`: control log4j 8 avisos, 0 vulnerabilidades; OSV imágenes finales `No issues found` (Operación) | `e1f7ed2` / `9656433` |
| 8 | Seguridad de código | ✅ | Lectura fichero:línea: CSP/cabeceras (`frontend/nginx/security-headers.conf:4-8`), HSTS condicional (`default.conf:14-17`), proxy same-origin y solo Nginx publica (`docker-compose.yml:12-14,99-101`), no root/endurecimiento (`compose:74-82,109-118`), errores centralizados (`GlobalExceptionHandler.java:33`), smoke sin imprimir cookies/tokens (`smoke-compose.py:20-21`); sin hallazgos nuevos | `e1f7ed2` |
| 9 | Regresión (Bugfix) | n.a. | Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Feature | — |
| 11 | Documentación | ✅ | `backend/README.md` y `frontend/README.md` actualizados (despliegue, Nginx, smoke, enlace a `docs/operations/despliegue.md`); guía completa `docs/operations/despliegue.md`; sin cambios de API/OpenAPI | `e1f7ed2` |
| 12 | Operación | ✅ Cumplido (medido en devops) | Ver sección Operación; `git diff --stat 9656433..HEAD -- <ficheros de despliegue>` vacío | `9656433` |
| 13 | Trazabilidad | ✅ | HIST-034 → DESIGN-034 → commits `7fab1e1..e1f7ed2` (código `e4615fb`, despliegue `9656433`) → `ForwardedHeadersOAuthRedirectIntegrationTest` + `scripts/smoke-compose.py` → REPORT-034; PR pendiente (sin número, no se inventa) | `e1f7ed2` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-014 | Baja | Imagen frontend no reproducible bit a bit: dos builds `--no-cache` dan tamaño idéntico pero distinto ID/capas por la capa `apk upgrade`. Coherente con ADR-004/RSK-017. | Deuda técnica: fijar estado de paquetes o `SOURCE_DATE_EPOCH`; no bloquea. |

Verify no abre hallazgos nuevos de calidad ni seguridad (`VAL-`/`SEC-`). Los 8 issues abiertos de SonarQube (incluidas 2 vulnerabilidades `java:S4502` y `java:S3330` en `SecurityConfiguration.java:120-121`) son preexistentes, fechados 2026-12-20 a 2026-12-26 y fuera del diff de HIST-034; ninguno en los ficheros modificados.

## Riesgos abiertos y excepciones

Verify no propone excepciones. Riesgos del DESIGN-034 (RSK-226 a RSK-230) y ADR-004/RSK-017: mitigaciones verificadas en gates 4–8 y 12 (CSP sin `unsafe-eval`/scripts inline y smoke; cabeceras conservadas por Nginx; límites 26m/35s coherentes con 25 MiB/30 s; tag+digest y OSV sin hallazgos; solo Nginx publica puerto). Pendiente de review.

## Desviaciones respecto al DESIGN

Ninguna. La capa `USER root` + `RUN apk upgrade --no-cache && rm -rf /var/cache/apk/*` en `frontend/Dockerfile:22-23` responde a ADR-004/RSK-229 para corregir las vulnerabilidades de la base.

## Trazabilidad y PR

HIST-034 → DESIGN-034 (aprobado G1) → commits `7fab1e1` (diseño), `e4615fb` (backend + test), `b159060` (`.env.example`), `106866e` (docs/READMEs), `9656433` (artefactos de despliegue + smoke), `e1f7ed2` (REPORT) → tests `ForwardedHeadersOAuthRedirectIntegrationTest` y `scripts/smoke-compose.py` → REPORT-034. PR: pendiente (sin número, autor, revisor ni revisión; no se inventa).

## Operación (solo si aplica)

Aplica: Feature con nuevos `docker-compose.yml`, `frontend/Dockerfile`, Nginx, `.dockerignore`, `scripts/smoke-compose.py` y variables de entorno. Entorno de medida: `dind` con `DOCKER_HOST=tcp://dind:2375`, proyecto aislado `hist034ops`, variables de prueba en `/tmp/HIST-034/compose-vars.txt` sin secretos reales. Fecha: 2026-12-28. Commit medido: `9656433`.

### Versiones fijadas y digests

- `node:22.24.0-alpine@sha256:b68355f52e69a1401b0dfa53f8655f4fe906cf92729e6a5a4b25966de109c975` (`frontend/Dockerfile:7`).
- `nginx/nginx-unprivileged:1.30.9-alpine@sha256:eacb615ec4fa54e6b5d0781606f43b015fcee40016a309be63f22b41464d0ec8` (`frontend/Dockerfile:18`).
- `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` (`docker-compose.yml:131`).
- Ninguna imagen usa `latest`; tags de aplicación por defecto `0.1.0` (`docker-compose.yml:5,92`).

### Build, reproducibilidad y tamaños

- Build limpio final `--no-cache`: **2m45.389s**. Segundo build `--no-cache`: **3m1.593s**.
- Tamaños (`docker image inspect --format '{{.Size}}'`), idénticos en ambos builds:
  - backend `app-house-backend:hist034`: **290150318 B** (~276,7 MiB), IDs `sha256:33db0faf…` y `sha256:eb094123…`.
  - frontend `app-house-frontend:hist034`: **63102967 B** (~60,2 MiB), IDs `sha256:d665d50a…` y `sha256:4a6c09ce…`.
- No reproducible bit a bit (IDs/capas distintas con tamaño idéntico), coherente con ADR-004/RSK-017; el frontend incluye capa `apk upgrade` (`frontend/Dockerfile:22-23`). Registrado como DEP-014.

### Arranque, salud y prueba de humo

- `docker compose --env-file /tmp/HIST-034/compose-vars.txt -p hist034ops up -d --wait`: primer arranque **22.369s**; recreación con imágenes finales **23.842s**.
- Orden observado: postgres `Healthy` → backend `Healthy` → nginx `Healthy`. `docker compose ps` final: los tres servicios `healthy`.
- `GET /healthz` por Nginx: **200**.
- `python3 scripts/smoke-compose.py --base-url http://dind:18082`: todas las comprobaciones pasaron (assets, CSP/cabeceras, HSTS ausente en HTTP, caché, `/api/v1/ping`, redirección OAuth, exigencia CSRF).
- HSTS condicional: `curl -H 'X-Forwarded-Proto: https'` → `Strict-Transport-Security: max-age=31536000; includeSubDomains`.

### Arranque fallido, recuperación y usuario no root

- Arranque con `APP_MAILBOX_TOKEN_ENCRYPTION_KEY=` vacío (`docker compose … run --rm --no-deps …`): **exit 1** con `app.mailbox.token-encryption-key (APP_MAILBOX_TOKEN_ENCRYPTION_KEY) is required`, sin mostrar el valor.
- Recuperación: `docker compose … restart` + `up -d --wait`: **3.592s**, los tres servicios `healthy`; prueba de humo posterior OK.
- No root: backend `uid=10001(app) gid=10001`; nginx `uid=101(nginx) gid=101`. `docker image inspect --format '{{.Config.User}}'`: `10001:10001` (backend) y `101:101` (frontend).

### Vulnerabilidades (OSV)

- Herramienta: `ghcr.io/google/osv-scanner:v2.2.4 scan image --archive …` sobre las imágenes exportadas.
- Primera medición del frontend: 1 Crítica, 2 Altas, 3 Medias, 1 Baja (busybox 1.37.0-r31 y zlib 1.3.2-r1 de la base).
- Corregido en la rama con `USER root` + `RUN apk upgrade --no-cache && rm -rf /var/cache/apk/*` (`frontend/Dockerfile:22-23`, ADR-004).
- Resultado final: `No issues found` en `app-house-backend:hist034` y `app-house-frontend:hist034` (**exit 0**).

### Secretos y comprobaciones estáticas

- `python3 scripts/secret-scan.py --base origin/master`: **0 secretos confirmados, 0 `.env`, 0 a revisar, 0 lint**.
- `docker image inspect --format '{{json .Config.Env}}'`: en ambas imágenes solo variables base; sin secretos.
- `frontend/.dockerignore` excluye `.env`/`*.env`; `.dockerignore` del backend revisado.
- Escaneo global: falso positivo preexistente DEP-010 (`MailboxSettingsTest.java:84`, fixture de test), fuera del diff.
- Estático: solo `nginx` publica puerto (`docker-compose.yml:100`), `backend` usa `expose` (`docker-compose.yml:13`); `depends_on` con `condition: service_healthy` (`docker-compose.yml:9-11,96-98`); `restart: unless-stopped` en los tres servicios (`docker-compose.yml:73,108,144`); `read_only: true`, `cap_drop`, `no-new-privileges` y límites (`docker-compose.yml:74-82,109-118,146`); red `app-net` (`docker-compose.yml:88,124,152,159`); cero secretos en Compose/Dockerfile/Nginx/script.

### Limpieza

- `docker compose --env-file /tmp/HIST-034/compose-vars.txt -p hist034ops down` (sin `-v`).
- Contenedores temporales `hist034-osv-copy` y `hist034-osv-helper` eliminados.
- Proyecto obsoleto de la invocación anterior `hist034devops` bajado con `docker compose --env-file /tmp/HIST-034/compose-vars.txt -p hist034devops down` (sin `-v`).

### Estado del gate 12

✅ **Cumplido**: sin secretos, servicios en `healthy` con health checks y recuperación verificada, build reproducible en tamaño (variación de ID registrada en DEP-014, coherente con ADR-004/RSK-017) y OSV sin Críticas/Altas.

## Detalle de verificación (solo valores medidos)

Verify it.1 sobre HEAD `e1f7ed2` (código y artefactos de despliegue idénticos a `9656433`; el diff posterior es solo este REPORT). Fecha: 2026-12-28. Diff vs base `18fb914`: 14 ficheros, +1350/−40; un único fichero Java (test), `application.yml` +4 líneas, sin cambios en `pom.xml`/`package*.json`/frontend TS (`git diff --stat` vacío). Las medidas de `dind` (build, `up --wait`, salud, smoke, OSV de imágenes) son las de la sección Operación, commit `9656433`, y se reutilizan porque los ficheros de despliegue no cambiaron: `git diff --stat 9656433..HEAD -- docker-compose.yml frontend/Dockerfile frontend/.dockerignore frontend/nginx .env.example scripts/smoke-compose.py backend/Dockerfile backend/.dockerignore` → vacío.

### Calidad

- **Compila (gate 1):** `./mvnw -B -ntp -l /tmp/HIST-034/mvn-verify.log verify` (en `backend/`) → `BUILD SUCCESS` en 3:06 min. Build de frontend/backend dentro de Docker: medido en Operación (`9656433`).
- **Pruebas (gate 2):** 1078 ejecutadas, 0 fallos, 0 errores, 0 omitidas. `ForwardedHeadersOAuthRedirectIntegrationTest`: 4/4 (`Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`), incluye estrategia `web-server`, redirección con `X-Forwarded-Proto/Host/Port`, puerto no estándar 8443 y fallback sin cabeceras.
- **Cobertura (gate 3):** `python3 scripts/jacoco-coverage.py --base 18fb914` → sin clases main modificadas (solo test y `application.yml`); JaCoCo `check` del `verify`: `All coverage checks have been met` (umbral 80 % bundle); global informativo 97.2 % (7152/7358 líneas). Sonar `new_coverage` 95.0 %, `new_line_coverage` 97.1 %, `new_branch_coverage` 89.8 %.
- **SonarQube (gate 4):** `./mvnw -B -ntp -l /tmp/HIST-034/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.token="$SONAR_TOKEN" -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.exclusions=target/**,.sonar/** -Dsonar.working.directory=/tmp/HIST-034/scannerwork -Dsonar.scm.revision=e1f7ed2` → `ANALYSIS SUCCESSFUL`. Leído vía MCP `sonarqube` (`app-house-backend`): `duplicated_lines_density` 1.1 % (274 líneas, 13 ficheros, preexistente), `new_duplicated_lines_density` 0.46 % (umbral ≤ 5 %); `security_hotspots` 0 / `new_security_hotspots` 0; 8 issues abiertos, todos preexistentes y fuera del diff (3 `java:S6218`, 2 `java:S2441`, 1 `java:S4502` CRITICAL en `SecurityConfiguration.java:120`, 1 `java:S3330` MINOR en `SecurityConfiguration.java:121`, 1 `java:S8786`; creados 2026-12-20..26); 0 en `ForwardedHeadersOAuthRedirectIntegrationTest.java`. Quality Gate `ERROR` solo por `new_violations=7` de la ventana de new code (issues preexistentes), no por el diff; `new_coverage` 95.0 ≥ 80 y `new_duplicated_lines_density` 0.46 ≤ 3 OK. Complejidad 2771 / cognitiva 1688 (informativo). No quedó `.scannerwork` en el repo (`git status` vía `repo-state.py`: solo `utils/` sin seguimiento, ajeno).

### Criterios de aceptación (gate 5)

| CA | Evidencia | ¿Cumple? |
|---|---|---|
| 1 | `docker-compose.yml`: health checks en los tres servicios (`67-72`, `102-107`, `138-143`) y `depends_on` `service_healthy` (`9-11`, `96-98`); Operación (`9656433`): `up -d --wait` 22.369 s / 23.842 s, orden postgres→backend→nginx y los tres `healthy` | ✅ |
| 2 | SPA con fallback y caché (`frontend/nginx/default.conf:84-97,120-124`); proxy `/api/`, `/oauth2/`, `/login/oauth2/`, `/logout` con `Host`/`X-Forwarded-*` (`99-118`, `62-71`); `server.request.header.forwarded.strategy: web-server` (`application.yml:38-41`); solo Nginx publica puerto (`docker-compose.yml:99-101`), backend `expose` (`12-14`) y postgres sin `ports`; test `ForwardedHeadersOAuthRedirectIntegrationTest` 4/4 y smoke OK (Operación) | ✅ |
| 3 | `docs/operations/despliegue.md` §3–§4 (`83-151`) con origen público, proxy TLS externo, URIs de Google y `APP_SESSION_COOKIE_SECURE`; `.env.example:60-73,81-88`; smoke verifica `redirect_uri` igual al origen público (Operación) | ✅ |
| 4 | `frontend/nginx/security-headers.conf:4-8` (CSP, `nosniff`, `Referrer-Policy`, `X-Frame-Options`, HSTS condicional); `default.conf:14-17` HSTS solo https; caché larga para assets con hash e `index.html` `no-store` (`84-97`); `client_max_body_size 26m` y timeouts 5s/35s (`56-74`) coherentes con 25 MiB/30 s; smoke y HSTS condicional OK (Operación) | ✅ |
| 5 | `docker-compose.yml:131` imagen Postgres fijada por digest, volumen `postgres-data` (`136-137`), credenciales por entorno (`133-135`); volumen `attachments-data:/data/attachments` en backend (`65-66`) | ✅ |
| 6 | `.env.example` documenta BD, admin inicial, Google, cifrado de tokens, `APP_FRONTEND_URL`, SMTP, adjuntos, periodicidades y retenciones con secretos vacíos (`37-41`, `50-109`, `168-215`); obligatorias con `${VAR:?}` en Compose (`19-29`, `134-135`); arranque fallido con mensaje claro medido en Operación (`87`) | ✅ |
| 7 | Tags+digest en `frontend/Dockerfile:7,18`, `docker-compose.yml:131`, backend `Dockerfile:9,23`; sin `latest`; usuario no root `101:101` en `frontend/Dockerfile:33` y `10001` en backend (Operación `89`); `frontend/.dockerignore:1-3` y `backend/.dockerignore:12-14` excluyen `.env`/`*.env`; sin secretos en imágenes ni Compose (Operación `100-104`) | ✅ |
| 8 | `docs/operations/despliegue.md` §7–§8 (`217-317`): reinicio, recuperación, reversión, `pg_dump`/`pg_restore` y copia/restauración del volumen de adjuntos, indicando que los adjuntos se regeneran desde Gmail; `restart: unless-stopped` (`docker-compose.yml:73,108,144`); recuperación medida en Operación (`88`) | ✅ |
| 9 | `scripts/smoke-compose.py` comprueba `/login`, assets, `/api/v1/ping`, redirección a Google, `JSESSIONID` `HttpOnly`/`SameSite=Lax` y `403 CSRF_TOKEN_INVALID` en `POST` (`129-313`); ejecución en `dind` con todas las comprobaciones OK (Operación `82`) | ✅ |
| 10 | Operación (`9656433`): build limpio 2m45.389s / segundo 3m1.593s, `up --wait` 22.369 s / 23.842 s, backend 290150318 B y frontend 63102967 B; `osv-scanner` final `No issues found` en ambas imágenes (`93-96`) | ✅ |
| 11 | `secret-scan.py`: 0 confirmados; `.env.example`/Compose/Dockerfile/Nginx/script sin valores secretos; `docker image inspect` de entorno sin secretos (Operación `98-104`); `frontend/.dockerignore` y `backend/.dockerignore` excluyen `.env`/`*.env` | ✅ |

### Seguridad (gates 6–8)

- **Secretos (gate 6):** `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados: 0`, `secretos confirmados: 0`, `a revisar: 0`, `lint: 0`; grep de `docker-compose.yml`, `.env.example`, Nginx, Dockerfiles y `scripts/smoke-compose.py` solo devuelve referencias a variables vacías o `${VAR:?}`; Sonar `security_hotspots` 0; imágenes finales sin secretos en entorno (Operación `100-102`).
- **Vulnerabilidades (gate 7):** manifiestos sin cambios (`git diff --stat 18fb914..HEAD -- backend/pom.xml frontend/package.json frontend/package-lock.json` vacío); `./mvnw -B -ntp -l /tmp/HIST-034/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-034/deps.txt` → 179 coordenadas; `python3 scripts/osv-check.py /tmp/HIST-034/deps.txt` → control `log4j-core:2.14.1` 8 avisos, `VULNERABILIDADES (ids): 0`; OSV de imágenes finales `No issues found` (Operación `93-96`, `9656433`).
- **Seguridad de código (gate 8):**
  - Entrada y cabeceras: `frontend/nginx/security-headers.conf:4-8` (CSP sin `unsafe-eval` ni scripts inline; `style-src 'unsafe-inline'` solo estilos; `nosniff`; `Referrer-Policy`; `X-Frame-Options DENY` + `frame-ancestors 'none'`); HSTS condicional `default.conf:14-17`; `server_tokens off` (`51`); límites `client_max_body_size 26m` y timeouts (`56-74`).
  - Exposición de superficie: solo `nginx` publica puerto (`docker-compose.yml:99-101`); `backend` con `expose` sin `ports` (`12-14`) y en `app-net`; confianza en `X-Forwarded-*` acotada a la red interna (mitiga RSK-230) y documentada (`docs/operations/despliegue.md:23-27`).
  - Endurecimiento: `read_only`, `cap_drop: ALL`, `no-new-privileges`, `tmpfs` y límites en backend y Nginx (`docker-compose.yml:74-82,109-118`); runtime no root `101:101` (`frontend/Dockerfile:33`).
  - Errores y datos sensibles: errores centralizados existentes `GlobalExceptionHandler` (`@RestControllerAdvice`, `GlobalExceptionHandler.java:33`); sin endpoints nuevos; `smoke-compose.py:20-21` no imprime cookies ni tokens; `docs/operations/despliegue.md:253-255,274-275` evita pegar contraseñas en comandos; sin logs nuevos con datos sensibles en el diff.
  - Hallazgos: 0 nuevos. Los 2 issues de Sonar con impacto de seguridad en `SecurityConfiguration.java:120-121` son preexistentes (2026-12-25/22, fichero sin cambios vs base `18fb914`).

### Documentación y trazabilidad (gates 11 y 13)

- `git diff --stat 18fb914..HEAD -- backend/README.md frontend/README.md` → `backend/README.md` +35/−31 y `frontend/README.md` +40; `grep` de los nombres nuevos en ambos README confirma `docs/operations/despliegue.md`, `frontend/Dockerfile`, Nginx, `APP_FRONTEND_IMAGE_TAG`, `smoke-compose.py` y cabeceras. `docs/operations/despliegue.md` cubre topología, `.env`, origen público/proxy TLS, URIs de Google, Nginx, Compose, recuperación, copia/restauración y smoke. Sin cambios de API ni OpenAPI en el diff.
- Trazabilidad: `HIST-034.md` → `DESIGN-034.md` (G1 aprobado) → commits de la rama → tests `ForwardedHeadersOAuthRedirectIntegrationTest` y `scripts/smoke-compose.py` → `REPORT-034.md`. PR pendiente (sin número ni revisor; no se inventa).

## Historial

- it.1 (2026-12-28): devops completa medidas en `dind`, gate 12 cumplido, creación de REPORT-034; queda DEP-014 (Baja) y pendiente verify/review/G2.
- it.2 (2026-12-28): verify completa gates 1–8, 11 y 13 sobre `e1f7ed2` (código y despliegue sin cambios desde `9656433`): `mvn verify` 1078/0, JaCoCo global 97.2 % y check OK, Sonar duplicación 1.1 % global / 0.46 % new con 0 hotspots, OSV deps 0 y OSV imágenes `No issues found`, `secret-scan` 0, CA1–CA11 verificados, documentación al día; sin hallazgos nuevos; gate 12 vigente en `9656433`. Queda review y G2.
