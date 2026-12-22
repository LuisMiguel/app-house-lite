# HIST-034: Despliegue conjunto de frontend, backend y PostgreSQL

Prioridad: Alta. Dependencias: HIST-002, HIST-017, HIST-022, HIST-024.

## Descripción
Ampliar el despliegue Docker de HIST-002 para ejecutar la aplicación completa: Nginx sirve el frontend Angular y reenvía la API al backend, con PostgreSQL y el volumen de adjuntos. Frontend y API comparten origen, requisito de la cookie de sesión `HttpOnly` y de la protección CSRF (HIST-017).

## Alcance
Incluido: Dockerfile del frontend (multi-stage, Nginx sin privilegios), configuración de Nginx, servicios `postgres` y `nginx` en `docker-compose.yml`, volúmenes, variables de entorno, `.env.example`, documentación y recuperación.
Excluido: CI/CD, TLS gestionado fuera del Compose (se documenta el proxy externo), alta disponibilidad.

## Criterios de aceptación
1. `docker compose build` y `docker compose up` dejan `postgres`, `backend` y `nginx` en estado healthy, con dependencias de arranque ordenadas por health check.
2. Nginx sirve el build de producción de Angular con fallback a `index.html` para las rutas del cliente, y reenvía `/api/`, `/oauth2/`, `/login/oauth2/` y `/logout` (los que use el backend) al backend, conservando `Host` y `X-Forwarded-*`. El backend confía en esas cabeceras (`forward-headers-strategy`). Solo Nginx publica puerto; backend y base de datos quedan en red interna.
3. La URI de redirección de Google y `APP_FRONTEND_URL` coinciden con el origen público; se documenta cómo configurarlas, junto con `APP_SESSION_COOKIE_SECURE` (verdadero tras TLS).
4. Cabeceras de seguridad en Nginx (`Content-Security-Policy`, `X-Content-Type-Options`, `Referrer-Policy`, `X-Frame-Options` o `frame-ancestors`, y HSTS cuando hay TLS); caché larga para ficheros con hash e `index.html` sin caché. El tamaño máximo de petición y los tiempos de espera del proxy son coherentes con el tiempo máximo de descarga de adjuntos (HIST-022).
5. PostgreSQL con versión de imagen fijada, volumen persistente y credenciales por variables de entorno; el backend usa esas variables. Volumen persistente también para los adjuntos (directorio base de HIST-022).
6. Nuevas variables documentadas en `.env.example` sin valores secretos: base de datos, `APP_INITIAL_ADMIN_EMAIL`, credenciales de Google, clave de cifrado de tokens, `APP_FRONTEND_URL`, SMTP, directorio de adjuntos, periodicidades y retenciones. El arranque falla con mensaje claro si falta una obligatoria.
7. Imágenes con versión fijada (sin `latest`), usuario no root, `.dockerignore` que excluye `.env`, sin secretos en imágenes ni Compose.
8. Política de reinicio, recuperación y copia de seguridad documentadas: volcado y restauración de PostgreSQL y copia del volumen de adjuntos, indicando qué se puede regenerar (adjuntos desde Gmail).
9. Prueba de humo automatizada contra el Compose: página de login servida, `GET /api/v1/ping` por Nginx, redirección a Google, cookie `HttpOnly` con `SameSite=Lax` y exigencia de CSRF en un `POST`.
10. Tiempos de build, de despliegue y tamaños de imagen medidos y registrados; `osv-scanner` sobre ambas imágenes sin vulnerabilidades críticas ni altas.
11. Ningún secreto en imágenes, Compose ni scripts.
