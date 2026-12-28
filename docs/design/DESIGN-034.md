# DESIGN-034

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | El despliegue conjunto de PostgreSQL, backend y frontend Angular tras Nginx sin privilegios en `docker-compose.yml`, con la API y el frontend en el mismo origen, cabeceras de seguridad, volúmenes persistentes, documentación de operación/recuperación y prueba de humo automatizada. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño; tras tu respuesta se ejecutan `dev → devops → verify → review` hasta G2 sin parar. |
| **Qué cambia** | Se añade `frontend/Dockerfile`, `.dockerignore` y configuración Nginx; `docker-compose.yml` añade `nginx`, deja de publicar el backend y ordena arranques por health check; `application.yml` confía en `X-Forwarded-*`; se actualizan `.env.example`, READMEs, `docs/operations/despliegue.md` y `scripts/smoke-compose.py`. Sin cambios de API ni modelo de datos. |
| **Riesgos que aceptas** | RSK-226 (CSP incompatible con Angular/Material; mitigado con `style-src 'unsafe-inline'` solo para estilos y comprobación de assets/headers), RSK-227 (proxy TLS externo mal configurado; documentación y Nginx preservando `Host`/`X-Forwarded-*`), RSK-228 (límites Nginx y configuración de adjuntos; 26m/35s coherentes con 25 MiB/30s documentados), RSK-229 (tag/digest o hallazgos OSV en imágenes nuevas; verificación en `dind` y vuelta a architect si hay Crítico/Alto), RSK-230 (confianza en cabeceras reenviadas; solo Nginx publica y backend en red interna). |
| **Te señalo** | Sin ADR nuevo: se aplican ADR-019 (mismo origen/Nginx), ADR-004 (imágenes fijadas y endurecidas) y ADR-023 (volumen de adjuntos). Nuevas imágenes base fijadas por tag exacto + digest que resuelve `devops` en `dind`: `node:22.24.0-alpine` (solo build) y `nginx/nginx-unprivileged:1.30.9-alpine` (runtime no root, puerto 8080). OSV: consulta `querybatch` ejecutada con control `log4j-core:2.14.1` (8 avisos); no cambian dependencias Maven/npm; `osv-scanner` sobre ambas imágenes finales se exige en devops (CA10). No hay excepciones previstas ni ampliación del alcance de los CA. Herramienta `subagent` disponible: no necesitas lanzar etapas manualmente. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Luis Miguel — Product Owner · 2026-12-28 · Aprobado |

## Metadatos (L)

Origen: `docs/backlog/HIST-034.md` (Prioridad Alta; dependencias HIST-002, HIST-017, HIST-022, HIST-024) · Loop: Feature · Modo: Completo · PR: pendiente (se abrirá tras el primer commit de `dev`, rama `feature/HIST-034-deployment`) · ADR: no se crea (aplican ADR-019, ADR-004, ADR-023) · Fecha: 2026-12-28

## Alcance (L)

Incluido: Dockerfile multi-stage del frontend y Nginx sin privilegios; configuración Nginx (SPA, proxy same-origin, cabeceras de seguridad, caché, límites y tiempos de espera); servicios `postgres`, `backend` y `nginx` en `docker-compose.yml` con health checks, dependencias ordenadas, red interna y volúmenes; confianza del backend en cabeceras reenviadas; variables en `.env.example` sin secretos y mensajes de arranque; documentación de origen público, Google OAuth, TLS externo, recuperación y copias de seguridad; prueba de humo automatizada contra el Compose; medidas de build, despliegue, tamaños y OSV de imágenes. Excluido: CI/CD, terminación TLS dentro del Compose (se documenta el proxy externo), alta disponibilidad.

## Situación actual · Análisis (L)

- **Ready**: origen, alcance, criterios de aceptación, prioridad y dependencias están en `docs/backlog/HIST-034.md`; existen DESIGN-002, DESIGN-017, DESIGN-022 y DESIGN-024. Sin bloqueos de Ready ni preguntas abiertas.
- **Estado real**: `docker-compose.yml` ya levanta `postgres` (imagen `postgres:17.6-alpine@sha256:ef257d…`, volumen `postgres-data`, health check `pg_isready`) y `backend` (imagen `app-house-backend:${APP_IMAGE_TAG:-0.1.0}`, volumen `attachments-data:/data/attachments`, health check `/actuator/health/readiness`, `depends_on postgres: service_healthy`, endurecimiento `read_only`/`cap_drop`/`no-new-privileges`), pero publica el puerto del backend (`${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080`) y no existe frontend desplegable ni Nginx.
- **Backend**: `application.yml` no define estrategia de cabeceras reenviadas (`server.forward-headers-strategy`); en Spring Boot 4.2.1 la propiedad vigente es `server.request.header.forwarded.strategy` (la anterior está deprecada). Sin ella, detrás de Nginx el backend construiría la `redirect_uri` de Google con el esquema/host internos (`http://backend:8080`) en lugar del origen público. Existen `GET /api/v1/ping` público, `/oauth2/authorization/google`, `/login/oauth2/code/google`, `/api/v1/**`, cookie `JSESSIONID` `HttpOnly`/`SameSite=Lax`/`Secure` configurable (HIST-017) y CSRF por `XSRF-TOKEN`/`X-XSRF-TOKEN` en métodos mutantes de `/api/v1/**` (`403 CSRF_TOKEN_INVALID`).
- **Frontend**: Angular 21 con `build:prod` (salida por defecto `frontend/dist/app-house-lite-frontend/browser`, `outputHashing: all`), cliente con `rootUrl=''` (mismo origen), proxy de desarrollo a `/api`, `/oauth2`, `/login/oauth2` y `/v3/api-docs`; sin Dockerfile ni configuración Nginx. No hay recursos externos ni scripts inline en `index.html`; Angular Material usa estilos dinámicos.
- **Variables**: `.env.example` ya documenta base de datos, `APP_INITIAL_ADMIN_EMAIL`, Google, `APP_FRONTEND_URL`, SMTP, adjuntos, periodicidades y retenciones, sin valores secretos; falta la etiqueta de imagen del frontend y aclarar que `APP_BIND_ADDR`/`APP_HOST_PORT` pasan a publicar solo Nginx.
- **Documentación**: no existe `docs/operations/despliegue.md` en el repositorio aunque varios documentos históricos lo citan; la sección de despliegue de `backend/README.md` describe solo backend+postgres.

## Solución (Completo)

### 1. Topología y `docker-compose.yml` (CA1, CA2, CA5, CA7)

- Servicios: `postgres`, `backend` y `nginx`, sobre una red explícita de Compose `app-net` (bridge; no se marca `internal: true` porque el backend necesita salida a Google/Gmail/SMTP; «red interna» significa que ningún puerto de `backend` ni `postgres` se publica al host, solo se resuelven por nombre dentro de la red).
- `postgres`: se mantiene la imagen fijada `postgres:17.6-alpine@sha256:ef257d85…`, volumen `postgres-data:/var/lib/postgresql/data`, credenciales por `POSTGRES_DB`/`POSTGRES_USER`/`POSTGRES_PASSWORD` desde `.env` (`APP_DB_*`), health check `pg_isready`, `restart: unless-stopped`, sin `ports`.
- `backend`: se elimina la publicación de puertos y se declara `expose: ["8080"]` (solo documental, sin publicar al host); conserva `depends_on postgres: service_healthy`, health check `/actuator/health/readiness`, variables (`APP_DB_*`, Google, `APP_FRONTEND_URL`, `APP_MAILBOX_OAUTH_REDIRECT_URI`, `APP_MAILBOX_TOKEN_ENCRYPTION_KEY`, SMTP, adjuntos, schedulers), volumen `attachments-data:/data/attachments`, `restart: unless-stopped` y endurecimiento actual.
- `nginx`: imagen `app-house-frontend:${APP_FRONTEND_IMAGE_TAG:-0.1.0}`, build `./frontend` (`frontend/Dockerfile`), `depends_on backend: condition: service_healthy`, único servicio con `ports: "${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080"`, health check `wget -q -O /dev/null http://127.0.0.1:8080/healthz || exit 1`, `restart: unless-stopped`, `read_only: true`, `tmpfs` `/tmp` y `/var/cache/nginx`, `cap_drop: ALL`, `no-new-privileges`, `mem_limit: 128m`, `pids_limit: 64`, `logging` json-file 10m×3.
- Orden de arranque garantizado: `postgres` healthy → `backend` healthy → `nginx`; `docker compose up -d --wait` deja los tres `healthy`.
- Variables nuevas en Compose: `APP_FRONTEND_IMAGE_TAG` (por defecto `0.1.0`); `APP_BIND_ADDR` y `APP_HOST_PORT` mantienen nombre y valores por defecto (`127.0.0.1`, `8082`) pero ahora publican Nginx. Los tags de backend y frontend son fijos (nunca `latest`).

### 2. Imagen del frontend, Nginx y cabeceras (CA2, CA3, CA4, CA7)

- `frontend/Dockerfile` multi-stage:
  - build: `FROM node:22.24.0-alpine@sha256:<digest fijado en devops> AS build`, `WORKDIR /build`, `COPY package.json package-lock.json ./`, `RUN npm ci`, `COPY . .`, `RUN npm run build:prod`; la salida se toma de `/build/dist/app-house-lite-frontend/browser`.
  - runtime: `FROM nginx/nginx-unprivileged:1.30.9-alpine@sha256:<digest fijado en devops>`; usuario no root `101` de la imagen, escucha `8080`; copia `frontend/nginx/default.conf` a `/etc/nginx/conf.d/default.conf`, `frontend/nginx/security-headers.conf` a `/etc/nginx/snippets/security-headers.conf` y el build a `/usr/share/nginx/html` con propietario `101:101`.
- `frontend/.dockerignore` excluye `.env`, `*.env`, `.env.*`, `node_modules`, `dist`, `.angular`, `coverage`, `playwright-report`, `test-results`, `.scannerwork`; se revisa que `backend/.dockerignore` siga excluyendo `.env`/`*.env`.
- `frontend/nginx/default.conf` (HTTP 8080):
  - `server_tokens off`, `root /usr/share/nginx/html`, `index index.html`; `location = /healthz` devuelve `200` texto plano sin acceso a log.
  - SPA: `location / { try_files $uri $uri/ /index.html; }`; `location = /index.html` con `Cache-Control: no-store` y cabeceras de seguridad; los ficheros con hash (`*-<hash>.(js|css|… )`) con `Cache-Control: public, max-age=31536000, immutable` y cabeceras de seguridad; `index.html` nunca se cachea.
  - Proxy al backend (`http://backend:8080`) para `/api/`, `/oauth2/`, `/login/oauth2/` y `/logout` (los que usa el backend), con `proxy_http_version 1.1` y cabeceras: `Host $http_host`; `X-Real-IP $remote_addr`; `X-Forwarded-For $proxy_add_x_forwarded_for`; mapas para conservar `X-Forwarded-Proto`, `X-Forwarded-Host` y `X-Forwarded-Port` si vienen de un proxy TLS externo y, si no, usar `$scheme`, `$http_host` y el puerto del host/proto efectivo (evita reenviar el 8080 interno como puerto público); `proxy_redirect off`.
  - Límites coherentes con HIST-022: `client_max_body_size 26m` (25 MiB de `APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES` + margen), `proxy_connect_timeout 5s`, `proxy_send_timeout 35s`, `proxy_read_timeout 35s` (por encima de los `30s` de `APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT`); si se elevan esos valores en `.env`, se documenta que hay que ajustar Nginx.
  - Cabeceras de seguridad (con `always`) en todas las respuestas: `Content-Security-Policy` `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'` (solo estilos inline, necesarios para Angular Material; sin `unsafe-eval` ni scripts inline), `X-Content-Type-Options nosniff`, `Referrer-Policy strict-origin-when-cross-origin`, `X-Frame-Options DENY`; `Strict-Transport-Security max-age=31536000; includeSubDomains` solo cuando el protocolo efectivo es `https` (mapa sobre `X-Forwarded-Proto`/`$scheme`, vacío en HTTP).

### 3. Confianza del backend en cabeceras reenviadas (CA2, CA3)

- `backend/src/main/resources/application.yml` añade `server.request.header.forwarded.strategy: web-server` (Spring Boot 4.2; equivale funcionalmente a la antigua `forward-headers-strategy=NATIVE` y usa el soporte de Tomcat para `X-Forwarded-*`). El backend solo es alcanzable desde la red de Compose y confía en `X-Forwarded-Proto/Host/Port/For` del proxy interno; así la `redirect_uri` de Google y las URLs generadas usan el origen público (`https://<host>/login/oauth2/code/google`).
- No cambia ningún endpoint, DTO ni esquema OpenAPI; se añade prueba que verifica la construcción de la redirección a Google con `X-Forwarded-*` mediante servidor embebido (puerto aleatorio) y la configuración efectiva del arranque.
- `APP_FRONTEND_URL`, `APP_MAILBOX_OAUTH_REDIRECT_URI` y `APP_SESSION_COOKIE_SECURE` no cambian de código; su valor correcto para el origen público se documenta en `docs/operations/despliegue.md` y `.env.example`.

### 4. Variables, arranque y documentación (CA3, CA6, CA8)

- `.env.example`: añade `APP_FRONTEND_IMAGE_TAG=0.1.0`; actualiza comentarios de `APP_BIND_ADDR`/`APP_HOST_PORT` (publican solo Nginx) y referencias a los límites de Nginx frente a `APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES`/`DOWNLOAD_TIMEOUT`; mantiene todas las variables de BD, `APP_INITIAL_ADMIN_EMAIL`, Google, clave de cifrado, `APP_FRONTEND_URL`, SMTP, adjuntos, periodicidades y retenciones, con secretos vacíos y sin valores reales. El backend ya hace fallar el arranque con mensaje claro para las obligatorias (`APP_DB_USERNAME`, `APP_DB_PASSWORD`, Google, `APP_FRONTEND_URL`, `APP_MAILBOX_OAUTH_REDIRECT_URI`, `APP_MAILBOX_TOKEN_ENCRYPTION_KEY`, email inicial si no existe administrador); se comprueba en devops.
- `docs/operations/despliegue.md` (nuevo): topología y puertos; preparación de `.env`; origen público; URIs de Google Cloud (`https://<host>/login/oauth2/code/google` y `https://<host>/api/v1/mailbox/oauth/callback`) coincidentes con `APP_FRONTEND_URL`/`APP_MAILBOX_OAUTH_REDIRECT_URI`; `APP_SESSION_COOKIE_SECURE=true` tras TLS (false solo en pruebas HTTP locales); proxy TLS externo (termina TLS, reenvía a `127.0.0.1:8082` con `Host` y `X-Forwarded-Proto: https`; HSTS se emite en Nginx al ver protocolo efectivo https); cabeceras/caché/límites; `docker compose build/up -d --wait/ps/logs/down`; recuperación (reinicio `unless-stopped`, health checks, `up -d --wait`, reversión de etiquetas); copia y restauración de PostgreSQL (`pg_dump`/`pg_restore` con variables de entorno, sin pegar contraseñas) y del volumen `attachments-data` (propietario uid 10001), indicando que los adjuntos pueden regenerarse desde Gmail mientras la cuenta siga conectada y que el resto de datos solo vive en PostgreSQL; la prueba de humo y su uso.
- `backend/README.md`: actualiza «Despliegue» (tres servicios, solo Nginx publica, red interna, cabeceras reenviadas, volumen de adjuntos, variables y arranque fallido) e historial; `frontend/README.md`: sección «Despliegue» (Dockerfile, Nginx, mismo origen, cabeceras, caché, build de producción) y enlace a `docs/operations/despliegue.md`.

### 5. Prueba de humo automatizada y medidas (CA9, CA10, CA11)

- `scripts/smoke-compose.py` (Python 3, solo biblioteca estándar, sin secretos): recibe `--base-url` o `SMOKE_BASE_URL` y comprueba, sin seguir redirecciones:
  1. `GET /login` devuelve `200 text/html` con `<app-root>` y los assets referenciados (`main-*.js`/`styles-*.css`) responden `200` (fallback SPA y página de login servida); cabeceras de seguridad presentes y `index.html` sin caché; un asset con hash con caché larga.
  2. `GET /api/v1/ping` por Nginx devuelve `200` con `status=ok`.
  3. `GET /oauth2/authorization/google` devuelve `302` a `https://accounts.google.com/...` con `redirect_uri` igual a `${base}/login/oauth2/code/google` (prueba la confianza en `X-Forwarded-*`) y `Set-Cookie: JSESSIONID=...; HttpOnly; SameSite=Lax`.
  4. `POST /api/v1/auth/logout` con la sesión/cookies obtenidas pero sin `X-XSRF-TOKEN` devuelve `403` con código `CSRF_TOKEN_INVALID`; con la cabecera correcta ya no es `403` de CSRF (p. ej. `401` sin autenticar).
  - Código de salida 0 solo si todo pasa; mensajes sin valores de cookies/tokens; timeout por petición; documentado en `docs/operations/despliegue.md`.
- `devops` ejecuta en `dind` (`DOCKER_HOST=tcp://dind:2375`) con proyecto aislado y variables de prueba fuera del repo (sin secretos reales): build limpio (`docker compose build --no-cache`), tiempos de build y de `up -d --wait`, tamaños de ambas imágenes, versiones/digests fijados, `ps` con `postgres`/`backend`/`nginx` healthy, prueba de humo contra `http://dind:<puerto>`, arranque fallido con una obligatoria ausente, reinicio y recuperación, comprobación de usuario no root (backend `10001`, nginx `101`), `secret-scan.py` (0 secretos) y `osv-scanner` sobre las dos imágenes finales sin vulnerabilidades críticas ni altas; todo se registra en la sección Operación del REPORT.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `docker-compose.yml` | Nuevo servicio `nginx` (único con `ports`), `backend` con `expose` sin `ports`, red `app-net`, `depends_on`/health checks encadenados, volúmenes y variables; `postgres` se mantiene fijado y persistente. |
| `frontend/Dockerfile`, `frontend/.dockerignore` | Nueva imagen multi-stage Node 22.24.0 → Nginx no root 1.30.9 (tag+digest), `.env` fuera del contexto. |
| `frontend/nginx/default.conf`, `frontend/nginx/security-headers.conf` | SPA, proxy same-origin de `/api/`, `/oauth2/`, `/login/oauth2/` y `/logout`, cabeceras de seguridad/CSP/HSTS condicional, caché, `client_max_body_size`, timeouts, `/healthz`. |
| `backend/src/main/resources/application.yml` | `server.request.header.forwarded.strategy: web-server`. |
| Pruebas backend | Prueba de integración de redirección OAuth2 con `X-Forwarded-Proto/Host/Port` y de configuración de arranque. |
| `.env.example` | `APP_FRONTEND_IMAGE_TAG` y comentarios de variables/publicación; sin secretos. |
| `docs/operations/despliegue.md`, `backend/README.md`, `frontend/README.md` | Operación, TLS externo, Google, cookies, recuperación y copias de seguridad; guía de la pila. |
| `scripts/smoke-compose.py` | Prueba de humo HTTP automatizada contra el Compose. |
| APIs / modelo de datos | Sin cambios de API ni migraciones; se exponen por Nginx las rutas existentes (`/api/v1/ping`, OAuth2/OIDC, `/api/v1/**`). |
| Volúmenes | `postgres-data` (datos PostgreSQL) y `attachments-data` (adjuntos en `/data/attachments`, uid 10001). |

## Modo y escalado (cinco condiciones evaluadas)

- API pública: **No** — no hay endpoints, DTOs ni contratos nuevos.
- Modelo de datos: **No** — sin migraciones ni entidades.
- Seguridad: **Sí** — nueva superficie pública con Nginx, CSP/cabeceras, confianza explícita en `X-Forwarded-*`, cookie `Secure`, secretos solo por entorno y endurecimiento de contenedores.
- Más de un módulo: **Sí** — frontend, backend, compose/PostgreSQL y scripts de operación.
- Merece ADR: **No** — se aplican decisiones ya aprobadas en ADR-019 (mismo origen con Nginx), ADR-004 (imágenes fijadas/endurecidas) y ADR-023 (volumen de adjuntos); el backlog fija la topología.

Feature ⇒ Modo Completo (todas las secciones). El orden estándar `dev → devops → verify → review` encaja: `devops` va antes de `verify` y sus tareas de ficheros de despliegue son propias, separadas de `.env.example`/README/`application.yml`.

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-226 | Una CSP demasiado estricta bloquee Angular/Material (estilos dinámicos) o demasiado laxa permita scripts. | Media | `style-src 'self' 'unsafe-inline'` solo para estilos; `script-src 'self'` sin `unsafe-inline`/`unsafe-eval`; prueba de humo comprueba cabeceras y assets; el build de producción no usa scripts inline. |
| RSK-227 | Un proxy TLS externo mal configurado (sin `Host` o `X-Forwarded-Proto`) desajusta la `redirect_uri` de Google o la cookie `Secure`. | Media | Nginx conserva `Host`/`X-Forwarded-*` con mapas; documentación del proxy externo y de las URIs de Google; valor por defecto `APP_BIND_ADDR=127.0.0.1`; prueba de humo y comprobación de cabeceras. |
| RSK-228 | Subir el tamaño máximo de adjunto o el timeout de descarga por encima de los límites estáticos de Nginx corte peticiones. | Media | `client_max_body_size 26m` y tiempo de espera `35s` coherentes con 25 MiB/30s; relación documentada en `.env.example` y `docs/operations/despliegue.md`; revisión en verify. |
| RSK-229 | La imagen `nginx/nginx-unprivileged:1.30.9-alpine` o `node:22.24.0-alpine` no esté disponible con digest o presente avisos Críticos/Altos en OSV. | Media | `devops` resuelve tag+digest en `dind` y ejecuta `osv-scanner` sobre ambas imágenes finales; si hay hallazgos con corrección se sube el parche dentro de la misma rama o se devuelve a architect; no se despliega hasta cumplir el criterio duro. |
| RSK-230 | Confiar en `X-Forwarded-*` permita falsear host/proto si el backend quedara expuesto o se alcanzara sin Nginx. | Media | Solo Nginx publica puerto; backend `expose` sin `ports` y en red interna; estrategia `web-server` de Tomcat con proxies internos; documentación prohíbe publicar backend; verificación estática en verify/devops. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | Configurar `server.request.header.forwarded.strategy: web-server` en `application.yml` y añadir pruebas de redirección OAuth2 con `X-Forwarded-*` y de arranque. | Backend | 1 |
| 2 | Actualizar `.env.example`: `APP_FRONTEND_IMAGE_TAG`, comentarios de `APP_BIND_ADDR`/`APP_HOST_PORT` y relación tamaño/timeout con Nginx; revisar que todas las variables estén sin secretos. | Backend/Frontend | 2 |
| 3 | Crear `docs/operations/despliegue.md` y actualizar `backend/README.md` y `frontend/README.md` (topología, TLS externo, URIs Google, `APP_FRONTEND_URL`/`APP_SESSION_COOKIE_SECURE`, cabeceras, recuperación, backup/restore y prueba de humo). | Backend/Frontend | 2 |
| 4 | Artefactos de despliegue (tarea propia): `frontend/Dockerfile`, `frontend/.dockerignore`, configuración Nginx (`frontend/nginx/`), `docker-compose.yml` (servicio `nginx`, solo Nginx publica, red interna, `expose` backend, health checks/dependencias, volúmenes, hardening y variables) y revisión de `.dockerignore`; fijar tag+digest de las nuevas imágenes base. | Backend/Frontend | devops |
| 5 | Verificación operativa y medidas en `dind`: crear/ejecutar `scripts/smoke-compose.py` (CA9), medir build/despliegue/tamaños (CA10), comprobar salud de los tres servicios, arranque fallido por obligatoria ausente, recuperación/reinicio, no root, secretos y `osv-scanner` sobre ambas imágenes; escribir la sección Operación del REPORT. | Transversal | devops |

Etapas: dev ✔ · devops: Sí (Feature; nuevos `Dockerfile`, `docker-compose.yml`, Nginx y script de humo) · verify ✔ · review ✔.
Si hay despliegue, qué mide devops: versiones/digests de imagen (sin `latest`), salud `healthy` de `postgres`, `backend` y `nginx` con orden de arranque, tamaño de ambas imágenes, tiempos de build limpio y de `up --wait`, arranque fallido por variable obligatoria, recuperación/reinicio, no root (`10001`/`101`), secretos 0, `osv-scanner` sin Crítico/Alto y ejecución de la prueba de humo.

## Trazabilidad

- CA1 → Compose con health checks y `depends_on`; devops comprueba `ps` y `up --wait`.
- CA2 → `frontend/nginx/default.conf` (fallback SPA, proxy `/api/`, `/oauth2/`, `/login/oauth2/`, `/logout`, `Host`/`X-Forwarded-*`, solo Nginx publica, backend/DB sin puerto) y `application.yml` (`server.request.header.forwarded.strategy: web-server`); pruebas backend y smoke.
- CA3 → `docs/operations/despliegue.md`, `.env.example`, READMEs y smoke de `redirect_uri`.
- CA4 → `frontend/nginx/default.conf` y `security-headers.conf` (CSP, `nosniff`, `Referrer-Policy`, `X-Frame-Options`/`frame-ancestors`, HSTS condicional, caché de assets/index, `client_max_body_size` y timeouts); smoke y revisión estática.
- CA5 → `docker-compose.yml` (`postgres` fijado, `postgres-data`, variables de BD, `attachments-data:/data/attachments`).
- CA6 → `.env.example` completo sin secretos; validaciones de arranque existentes comprobadas en devops.
- CA7 → `frontend/Dockerfile`, `frontend/.dockerignore`, `backend/.dockerignore`, `docker-compose.yml` con tags fijados, usuario no root y sin secretos.
- CA8 → `docs/operations/despliegue.md` (recuperación, reinicio, volcado/restauración de PostgreSQL, copia del volumen de adjuntos y regeneración desde Gmail) y compose (`restart: unless-stopped`).
- CA9 → `scripts/smoke-compose.py` y su ejecución en devops.
- CA10 → sección Operación del REPORT con tiempos, tamaños, versiones y `osv-scanner` de ambas imágenes.
- CA11 → `secret-scan.py` y revisión de imágenes/Compose/scripts en devops y verify.
