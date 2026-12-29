# Despliegue de app-house (HIST-034)

Guía de operación de la pila completa: frontend Angular servido por Nginx,
backend Spring Boot y PostgreSQL, más el volumen de adjuntos. El despliegue se
hace con `docker-compose.yml` y las variables documentadas en `.env.example`.
TLS no se termina dentro de Compose: se documenta el proxy externo.

## 1. Topología y puertos

`docker-compose.yml` define tres servicios sobre la red de Compose `app-net`
(bridge; el backend necesita salida a Google/Gmail/SMTP, así que la red no se
marca como interna, pero ningún puerto de `backend` ni de `postgres` se publica
al host):

| Servicio | Imagen | Puerto en el host | Función | Volumen |
|---|---|---|---|---|
| `postgres` | `postgres:17.6-alpine` fijada por digest | ninguno | Base de datos | `postgres-data:/var/lib/postgresql/data` |
| `backend` | `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` | ninguno (`expose: 8080` solo documental) | API REST, OAuth y tareas programadas | `attachments-data:/data/attachments` |
| `nginx` | `app-house-frontend:${APP_FRONTEND_IMAGE_TAG:-0.1.0}` | `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082} → 8080` | Sirve el build de Angular y reenvía la API al backend | ninguno |

Detalles relevantes:

- **Único puerto publicado**: el de `nginx` (por defecto `127.0.0.1:8082`).
  Backend y base de datos solo son alcanzables por nombre dentro de `app-net`
  (`backend:8080`, `postgres:5432`). No se debe publicar el backend: la
  confianza del backend en cabeceras reenviadas depende de que solo Nginx sea
  accesible desde el exterior.
- **Orden de arranque**: `postgres` healthy (`pg_isready`) → `backend` healthy
  (`/actuator/health/readiness`) → `nginx` (`depends_on` con
  `condition: service_healthy`). `docker compose up -d --wait` termina con los
  tres servicios `healthy`.
- **Política de reinicio**: los tres servicios usan `restart: unless-stopped`.
- **Endurecimiento**: backend y Nginx con `read_only: true`, `cap_drop: ALL`,
  `no-new-privileges`, `tmpfs` para rutas temporales; backend como usuario
  `10001:10001` y Nginx como `101:101` (no root). Límites de memoria y de
  procesos en Nginx y logs `json-file` acotados (10 MB × 3).
- **Imágenes**: etiquetas fijas, nunca `latest`. `APP_IMAGE_TAG` y
  `APP_FRONTEND_IMAGE_TAG` permiten fijar la versión desplegada.
- **Volúmenes**: `postgres-data` guarda todos los datos de aplicación y
  `attachments-data` guarda los ficheros de adjuntos descargados (propietario
  `10001:10001`, ruta base `APP_MAILBOX_ATTACHMENTS_BASE_DIR=/data/attachments`).

## 2. Preparación de `.env`

1. Copia la plantilla y rellena los valores solo en `.env` (ignorado por Git):

   ```bash
   cp .env.example .env
   ```

2. Variables obligatorias (el arranque del backend falla con mensaje claro si
   faltan y son vacías o inválidas):

   - Base de datos: `APP_DB_USERNAME`, `APP_DB_PASSWORD` (`APP_DB_NAME` por
     defecto `appdb`).
   - Administrador inicial: `APP_INITIAL_ADMIN_EMAIL` (obligatoria solo si aún
     no existe ningún administrador; si falta, el arranque falla indicándolo).
   - Google OAuth2/OIDC: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`.
   - `APP_FRONTEND_URL` (URL base pública del frontend).
   - `APP_MAILBOX_OAUTH_REDIRECT_URI` (callback OAuth2 de `mailbox`).
   - `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` (clave AES-256 en Base64 de 32 bytes;
     sin valor por defecto; rotarla invalida los tokens guardados y obliga a
     reconectar las cuentas de correo).

3. Variables de operación destacadas:

   - `APP_FRONTEND_IMAGE_TAG` y `APP_IMAGE_TAG` (por defecto `0.1.0`).
   - `APP_BIND_ADDR` (`127.0.0.1` por defecto) y `APP_HOST_PORT` (`8082` por
     defecto): publican **solo Nginx**. Mantén `127.0.0.1` si hay un proxy TLS
     externo en el mismo host.
   - `APP_SESSION_COOKIE_SECURE=true` (valor por defecto): obligatorio tras
     TLS. Usa `false` **solo** en pruebas HTTP locales sin TLS.
   - Límites de adjuntos (`APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES=26214400` y
     `APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT=30s`) coherentes con los límites
     estáticos de Nginx (ver sección 5).

Los secretos (contraseña de base de datos, secreto de cliente de Google,
credenciales SMTP, clave de cifrado) se escriben únicamente en `.env`; nunca se
versionan ni se pegan en comandos, logs o evidencias. `.env.example` no contiene
valores reales. `frontend/.dockerignore` y `backend/.dockerignore` excluyen
`.env` y `*.env` del contexto de build.

## 3. Origen público y proxy TLS externo

La aplicación debe publicarse en un único origen (esquema + host + puerto), por
ejemplo `https://app.example.com`. Frontend y API comparten origen porque la
sesión usa la cookie `JSESSIONID` (`HttpOnly`, `SameSite=Lax`, `Secure`) y la
protección CSRF usa la cookie `XSRF-TOKEN` con la cabecera `X-XSRF-TOKEN`; no
hay CORS.

1. **DNS**: el nombre público del sitio resuelve al host o balanceador que
   ejecuta el proxy TLS.
2. **Proxy TLS externo**: termina TLS y reenvía al puerto de Nginx en el host
   (`http://127.0.0.1:8082` por defecto) conservando:
   - `Host` original (`app.example.com`, con puerto si no es el estándar);
   - `X-Forwarded-Proto: https`;
   - `X-Forwarded-For` (y `X-Real-IP` si el proxy lo envía);
   - `X-Forwarded-Host` / `X-Forwarded-Port` si el proxy los añade.

   Ejemplo (nginx del host / proxy inverso):

   ```nginx
   server {
     listen 443 ssl;
     server_name app.example.com;
     # certificados TLS aquí
     location / {
       proxy_pass http://127.0.0.1:8082;
       proxy_http_version 1.1;
       proxy_set_header Host $host;
       proxy_set_header X-Forwarded-Proto https;
       proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
       proxy_set_header X-Forwarded-Host $host;
       proxy_set_header X-Forwarded-Port 443;
     }
   }
   ```

   Nginx de la aplicación conserva las cabeceras `X-Forwarded-Proto/Host/Port`
   si existen y, si no, usa las del propio salto, evitando reenviar al backend
   el `8080` interno como puerto público. El backend confía en esas cabeceras
   (`server.request.header.forwarded.strategy: web-server`) para construir URLs
   y `redirect_uri` con el origen público.
3. **HSTS**: la cabecera `Strict-Transport-Security: max-age=31536000;
   includeSubDomains` solo se emite cuando el protocolo efectivo es `https`
   (según `X-Forwarded-Proto` o `$scheme`). Detrás del proxy TLS externo debe
   enviarse `X-Forwarded-Proto: https`; en HTTP plano no se emite HSTS.
4. **Valores a alinear con el origen público**:
   - `APP_FRONTEND_URL=https://app.example.com`
   - `APP_MAILBOX_OAUTH_REDIRECT_URI=https://app.example.com/api/v1/mailbox/oauth/callback`
   - `APP_SESSION_COOKIE_SECURE=true`

   Si el proxy externo no conserva `Host` o `X-Forwarded-Proto`, la
   `redirect_uri` de Google puede salir con `http://` o con el host interno, y
   la cookie `Secure` deja de compartirse. Mantén el proxy bien configurado y
   no publiques el puerto del backend.

## 4. Google Cloud: URIs de redirección

En Credenciales de Google Cloud (cliente OAuth 2.0 de tipo aplicación web)
registra estos URI de redirección autorizados, exactamente iguales a los
valores del origen público:

| Flujo | URI en Google Cloud | Variable del backend |
|---|---|---|
| Login de usuarios | `https://<host>/login/oauth2/code/google` | Deriva de `APP_FRONTEND_URL` (`https://<host>`) |
| Conexión de cuentas Gmail (`mailbox`) | `https://<host>/api/v1/mailbox/oauth/callback` | `APP_MAILBOX_OAUTH_REDIRECT_URI` |

Ambos comparten el mismo origen público y las rutas que Nginx reenvía al
backend (`/login/oauth2/` y `/api/`). Si cambias de dominio, actualiza a la vez
Google Cloud y `.env` y reinicia el stack (`docker compose up -d`).

## 5. Nginx: cabeceras, caché y límites

- **Rutas**: Nginx sirve el build de producción de Angular con fallback SPA a
  `index.html` y reenvía a `http://backend:8080` las rutas del backend:
  `/api/`, `/oauth2/`, `/login/oauth2/` y `/logout`, con `proxy_http_version
  1.1`, `Host $http_host`, `X-Real-IP`, `X-Forwarded-For` y
  `X-Forwarded-Proto/Host/Port` (ver sección 3), y `proxy_redirect off`.
  `GET /healthz` devuelve `200` sin acceder a logs (health check del contenedor).
- **Cabeceras de seguridad** en todas las respuestas:
  - `Content-Security-Policy: default-src 'self'; script-src 'self'; style-src
    'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src
    'self'; object-src 'none'; base-uri 'self'; form-action 'self';
    frame-ancestors 'none'` (`style-src 'unsafe-inline'` es necesario para los
    estilos dinámicos de Angular Material; sin scripts inline ni `unsafe-eval`).
  - `X-Content-Type-Options: nosniff`.
  - `Referrer-Policy: strict-origin-when-cross-origin`.
  - `X-Frame-Options: DENY` (además de `frame-ancestors 'none'`).
  - `Strict-Transport-Security` solo con protocolo efectivo `https` (sección 3).
- **Caché**:
  - `index.html` con `Cache-Control: no-store` (nunca se cachea).
  - Ficheros con hash en el nombre (`*-<hash>.js`, `*-<hash>.css`, …) con
    `Cache-Control: public, max-age=31536000, immutable`.
- **Límites y tiempos** (coherentes con HIST-022):
  - `client_max_body_size 26m`: cubre el máximo de 25 MiB
    (`APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES=26214400`) con margen. Si subes el
    tamaño máximo de adjunto, sube también este valor o Nginx rechazará con
    `413`.
  - `proxy_connect_timeout 5s`, `proxy_send_timeout 35s` y
    `proxy_read_timeout 35s`: superan los `30s` de
    `APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT`. Si subes el timeout de
    descarga por encima de 35s, sube también `proxy_send_timeout` y
    `proxy_read_timeout`, o Nginx cortará la petición con `504` antes de que el
    backend termine.

## 6. Comandos de Compose

En este entorno el daemon de Docker es `dind`
(`DOCKER_HOST=tcp://dind:2375`); en un host normal no se necesita esa variable.
Ejecuta desde la raíz del repositorio, con `.env` preparado:

```bash
# Construir las imágenes (backend y frontend) con las etiquetas fijadas
docker compose build

# Levantar y esperar a que postgres, backend y nginx estén healthy
docker compose up -d --wait

# Estado y salud de los servicios
docker compose ps

# Logs (sin seguir)
docker compose logs --tail=100 backend nginx postgres

# Parar y eliminar contenedores y red (los volúmenes se conservan)
docker compose down
```

No uses `docker compose down -v` salvo que quieras **borrar** los datos:
elimina también `postgres-data` y `attachments-data`.

Para aplicar cambios de configuración o de etiqueta de imagen: edita `.env` y
ejecuta `docker compose up -d --wait` (recrea solo lo que cambió y espera a
`healthy`).
### 6.1 Construcción reproducible del backend (HIST-036)

El backend fija `project.build.outputTimestamp=2026-12-29T00:00:00Z` en
`backend/pom.xml` y el epoch `SOURCE_DATE_EPOCH=1798502400`
(`2026-12-29T00:00:00Z`). `docker-compose.yml` pasa ese mismo epoch como
`build.args.SOURCE_DATE_EPOCH` (default `1798502400`) para `docker compose build`.

Para construir la imagen backend de forma reproducible bit a bit con BuildKit en
`dind`, usa un builder con driver `docker-container` y el exportador con
`rewrite-timestamp=true`:

```bash
docker buildx create --name hist036-builder --driver docker-container

docker buildx build --builder hist036-builder --no-cache \
  --build-arg SOURCE_DATE_EPOCH=1798502400 \
  --output type=docker,rewrite-timestamp=true \
  -t app-house-backend:0.1.0 ./backend

docker buildx rm hist036-builder
```

En la medición de HIST-036 (`dind`, BuildKit `v0.35.2`), dos builds consecutivos
`--no-cache` con el mismo estado del repositorio produjeron el mismo `image ID`
(`sha256:d13c0786e9389f628fd235781e25c289c9b9523cade2fe1e4870add7feef554e`),
el mismo tamaño (`290135382` bytes), el mismo `sha256` del jar (`/app/app.jar`) y
`Created=2026-12-29T00:00:00Z`. El `docker build` con el driver `docker` por
defecto acepta `rewrite-timestamp=true` pero no normaliza los timestamps de capa;
por eso se usa el builder `docker-container`. Comprobación:

```bash
docker image inspect --format '{{.Id}} {{.Size}} {{.Created}}' app-house-backend:0.1.0
docker run --rm --entrypoint sha256sum app-house-backend:0.1.0 /app/app.jar
```

Límite conocido: `apk upgrade --no-cache` toma el repositorio Alpine vigente; la
reproducibilidad bit a bit aplica a builds consecutivos con el mismo estado del
repositorio. Si el repositorio cambia, los paquetes pueden cambiar por seguridad;
el digest registrado de la imagen sigue siendo la referencia de despliegue
(ADR-004/ADR-029).

## 7. Recuperación, reinicio y reversión

- **Reinicio automático**: los servicios tienen `restart: unless-stopped`; si
  un contenedor cae, Docker lo reinicia. Tras un reinicio del host, arrancan de
  nuevo respetando `depends_on` y los health checks.
- **Comprobación tras una caída o cambio**:

  ```bash
  docker compose ps
  docker compose up -d --wait
  ```

  No debe quedar ningún servicio `unhealthy`. Si `backend` no pasa a `healthy`,
  revisa `docker compose logs backend`: el arranque falla con mensaje claro si
  falta una variable obligatoria, si la base de datos no responde o si una
  migración Flyway falla.
- **Reversión de versión**: las imágenes están etiquetadas de forma fija. Para
  volver a una versión anterior, fija `APP_IMAGE_TAG` y/o
  `APP_FRONTEND_IMAGE_TAG` al valor previo en `.env` y ejecuta
  `docker compose up -d --wait`. Las migraciones Flyway hacia adelante no se
  deshacen automáticamente: si la versión nueva aplicó una migración
  incompatible, restaura PostgreSQL desde la copia previa (sección 8) antes o
  después de volver a la etiqueta anterior, según el caso.
- **Rollback de configuración**: `.env` no se versiona; conserva una copia
  fuera del repositorio de los valores anteriores para restaurarla y aplicar
  `docker compose up -d --wait`.

## 8. Copia y restauración

### 8.1 PostgreSQL

Todos los datos de aplicación salvo los ficheros de adjuntos viven en
PostgreSQL: usuarios, grupos, módulos, roles, cuentas de correo, filtros,
metadatos de correos y adjuntos, registros de acceso y auditoría, estado de
sincronización y bloqueos ShedLock. Es la copia más importante.

Las órdenes se ejecutan dentro del contenedor `postgres`, que ya tiene
`POSTGRES_USER` y `POSTGRES_DB` en su entorno: no hace falta escribir la
contraseña en la línea de comandos ni en logs.

```bash
# Volcado en formato custom comprimido
docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > backup-postgres.dump

# Restauración (con la pila parada excepto postgres para evitar escrituras)
docker compose stop backend nginx
docker compose exec -T postgres sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists' < backup-postgres.dump
docker compose up -d --wait
```

Notas:

- Para un volcado consistente con el servicio en marcha, `pg_dump` ya toma una
  instantánea coherente; para restaurar, detén `backend` y `nginx` y hazlo con
  `postgres` levantado.
- Verifica la restauración en un entorno de prueba o sobre una base de datos
  vacía antes de usarla en producción.
- Las credenciales no se pegan en comandos ni en evidencias; se usan las
  variables del contenedor o `.env`.

### 8.2 Volumen de adjuntos (`attachments-data`)

Los adjuntos descargados se guardan en el volumen `attachments-data` montado en
`/data/attachments` del backend (propietario `uid 10001`). El nombre real del
volumen depende del proyecto de Compose (`<proyecto>_attachments-data`):
compruébalo con `docker volume ls`.

```bash
# Copia del volumen (usa una imagen ya presente, p. ej. postgres:17.6-alpine)
docker run --rm \
  -v <proyecto>_attachments-data:/data:ro \
  -v "$PWD":/backup \
  postgres:17.6-alpine \
  tar czf /backup/attachments.tgz -C /data .

# Restauración (con backend y nginx parados)
docker compose stop backend nginx
docker run --rm --user 0:0 \
  -v <proyecto>_attachments-data:/data \
  -v "$PWD":/backup \
  postgres:17.6-alpine \
  sh -c 'find /data -mindepth 1 -delete && tar xzf /backup/attachments.tgz -C /data && chown -R 10001:10001 /data'
docker compose up -d --wait
```

Tras restaurar, comprueba que `/data/attachments` pertenece a `10001:10001`;
si no, el backend no podrá escribir y los adjuntos quedarán en `ERROR`.

### 8.3 Qué se puede regenerar

- **Adjuntos desde Gmail**: mientras la cuenta de correo siga `CONNECTED` en
  PostgreSQL (con su *refresh token* descifrable, es decir, sin haber rotado
  `APP_MAILBOX_TOKEN_ENCRYPTION_KEY`), los adjuntos en `ERROR`/`NOT_DOWNLOADED`
  pueden volver a descargarse desde Gmail con la descarga programada o bajo
  demanda. Perder el volumen `attachments-data` no pierde los metadatos ni las
  cuentas: es recuperable desde Gmail (salvo adjuntos ya purgados por
  retención, que se conservan solo como metadatos `PURGED`).
- **Resto de datos**: usuarios, grupos, módulos, cuentas, filtros, metadatos de
  correos, registros y auditoría **solo** viven en PostgreSQL; la copia de
  PostgreSQL es imprescindible. Perder `postgres-data` sin copia implica perder
  esos datos y tener que reconectar las cuentas de Google.

## 9. Prueba de humo

`scripts/smoke-compose.py` (Python 3, solo biblioteca estándar, sin secretos)
comprueba el despliegue en marcha contra la URL base indicada:

```bash
python3 scripts/smoke-compose.py --base-url http://127.0.0.1:8082
# o mediante variable de entorno:
SMOKE_BASE_URL=http://127.0.0.1:8082 python3 scripts/smoke-compose.py
```

Comprueba, sin seguir redirecciones:

1. `GET /login` devuelve `200 text/html` con `<app-root>` y los assets
   referenciados (`main-*.js` / `styles-*.css`) responden `200`; cabeceras de
   seguridad presentes, `index.html` sin caché y un asset con hash con caché
   larga.
2. `GET /api/v1/ping` a través de Nginx devuelve `200` con `status=ok`.
3. `GET /oauth2/authorization/google` devuelve `302` a
   `https://accounts.google.com/...` con `redirect_uri` igual a
   `<base>/login/oauth2/code/google` (prueba la confianza en `X-Forwarded-*`) y
   `Set-Cookie: JSESSIONID=...; HttpOnly; SameSite=Lax`.
4. `POST /api/v1/auth/logout` con la sesión y cookies obtenidas pero sin
   `X-XSRF-TOKEN` devuelve `403` con código `CSRF_TOKEN_INVALID`; con la
   cabecera correcta ya no es un `403` de CSRF.

Devuelve código de salida `0` solo si todo pasa y no imprime valores de cookies
ni tokens. Úsala como verificación tras cada despliegue o reinicio. Detrás de
un proxy TLS, ejecútala contra el origen público (`--base-url https://app.example.com`)
o contra `http://127.0.0.1:8082` en el propio host.
