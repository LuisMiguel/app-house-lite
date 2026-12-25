# DESIGN-017

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Ajustar el login con Google para navegador: redirecciones fijas al frontend (`APP_FRONTEND_URL`) con códigos de error, cookie de sesión y plazos configurables, CSRF por cookie/cabecera en `/api/v1/**`, sin CORS (mismo origen), y completar nombre y apellidos del administrador inicial al primer login correcto. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Configuración (`application.yml`/`application-local.yml`), `auth` (configuración, manejadores OAuth2 y CSRF), `shared.api.error` (código `CSRF_TOKEN_INVALID` y OpenAPI), dominio `users`/bootstrap (nombres vacíos completables), `audit` (evento de email no verificado ya mapeado) y documentación/despliegue (README, catálogo de errores, compose y `.env.example`). |
| **Riesgos que aceptas** | RSK-124 (Alta): manipulación de redirección; se mitiga con URL validada y sin parámetros de petición. RSK-125 (Media): cambio de contrato de HIST-010 (403/`/`/`FORBIDDEN` CSRF) hacia 302 y `CSRF_TOKEN_INVALID`; se actualizan pruebas y documentación. RSK-126 (Media): contextos de test no locales necesitan `APP_FRONTEND_URL`. RSK-127 (Media): permitir nombres vacíos solo en el par completo y completarlos desde Google en el primer login correcto. RSK-128 (Baja): `Secure=false` accidental en producción; valor por defecto `true` fuera de `local`. |
| **Te señalo** | Se redacta **ADR-019** por las decisiones de seguridad/arquitectura (redirecciones fijas, cookie/CSRF same-origin, sin CORS). No se añaden ni cambian versiones de dependencias ni imágenes: no aplica nueva consulta OSV. Sin excepciones a estándares. Orquestación estándar: `dev` → `devops` → `verify` → `review` (herramienta `subagent` disponible). |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | _(lo rellena el agente tras tu respuesta)_ Persona responsable (G1) · 2026-12-25 · **Aprobado** |

## Metadatos (L)

Origen: HIST-017 · Loop: Feature · Modo: Completo · PR: pendiente (la abre `dev` tras su primer commit) · ADR: ADR-019 · Fecha: 2026-12-25

## Alcance (L)

Incluido: redirecciones tras login correcto y denegado, variable `APP_FRONTEND_URL`, atributos y plazos de la cookie de sesión, protección CSRF por cookie y cabecera, completar nombre y apellidos del administrador inicial, pruebas, OpenAPI, catálogo de errores y documentación/despliegue. Excluido: pantallas de frontend (HIST-025), aprobación de usuarios (HIST-014), CORS y cambios de imágenes/dependencias.

## Situación actual · Análisis (L)

- `auth` ya usa sesión HTTP en servidor (ADR-012), `oauth2Login` con Google, `GoogleAuthenticationService` (alta `PENDING`, solo `APPROVED` entra, eventos por `AccessEventPublisher`), `AccessLogTypeMapper` (mapea `EMAIL_NOT_VERIFIED` a `LOGIN_DENIED_EMAIL_NOT_VERIFIED`), `ApprovedUserFilter` y errores uniformes 401/403 para `/api/v1/**`.
- Brechas frente a HIST-017:
  1. El login correcto redirige a `app.auth.success-redirect-uri` (`APP_AUTH_SUCCESS_REDIRECT_URI`, por defecto `/`) y los rechazos responden 403 JSON (`OAuth2LoginSuccessHandler`/`OAuth2LoginFailureHandler` delegan en el advice), no redirigen al frontend.
  2. `application.yml` fija `secure: ${APP_SESSION_COOKIE_SECURE:false}` en todos los perfiles y no expone plazo de inactividad; no existe `APP_FRONTEND_URL`.
  3. CSRF ya está activo con `CookieCsrfTokenRepository` y cabecera `X-XSRF-TOKEN` plana, pero un fallo devuelve `403 FORBIDDEN` (no `CSRF_TOKEN_INVALID`) y no está acotado explícitamente a `/api/v1/**`.
  4. `User` exige nombres no vacíos y `InitialAdminService` crea el administrador con `"Administrador"`/`"Inicial"`, por lo que no puede existir el administrador inicial con nombres vacíos que se complete desde Google; no hay lógica de completado en login.
  5. OpenAPI describe 401/403 del callback y no exige `X-XSRF-TOKEN`; el catálogo no tiene `CSRF_TOKEN_INVALID`; README/env/compose usan la variable antigua.
- Definition of Ready: origen, alcance, 15 criterios de aceptación y dependencias (HIST-010, HIST-011, HIST-016) implantadas; prioridad Alta. Los contextos `@SpringBootTest` que arrancan sin perfil `local` deberán aportar `app.auth.frontend-url` al no existir valor por defecto fuera de `local`.

## Solución (Completo)

### 1. Configuración y validación de `APP_FRONTEND_URL` (CA2, CA3, CA4, CA5, CA8)

- `application.yml`: `app.auth.frontend-url: ${APP_FRONTEND_URL:}` (vacío por defecto, sin secreto); se elimina `app.auth.success-redirect-uri`. `server.servlet.session.cookie.http-only: true`, `same-site: lax`, `secure: ${APP_SESSION_COOKIE_SECURE:true}` y `server.servlet.session.timeout: ${APP_SESSION_TIMEOUT:30m}`.
- `application-local.yml`: `app.auth.frontend-url: ${APP_FRONTEND_URL:http://localhost:4200}` y `server.servlet.session.cookie.secure: ${APP_SESSION_COOKIE_SECURE:false}`. Así `local` tiene valor por defecto y cualquier otro perfil falla al arrancar si `APP_FRONTEND_URL` falta o está vacía.
- `AuthSettings.from(allowedEmailDomains, frontendUrl)` valida y normaliza la URL base del frontend: obligatoria, `http` o `https`, con host, sin usuario/contraseña, sin query ni fragmento; recorta espacios y `/` finales. Si falta o es inválida lanza `IllegalStateException` con mensaje que cita `APP_FRONTEND_URL`/`app.auth.frontend-url`. Expone `frontendUrl()` (sustituye a `successRedirectUri()`).
- `AuthConfiguration` inyecta `app.auth.frontend-url` y construye `AuthSettings`; `AuthSettingsTest`/`AuthConfigurationTest` se actualizan y amplían (ausente, vacía, esquema no permitido, query/fragmento, barra final, valor por defecto en `local`, fallo de arranque fuera de `local`).

### 2. Redirecciones del flujo de login (CA3, CA4, CA5, CA6)

- Nuevo `FrontendRedirects` en `auth.infrastructure.security`, construido solo con la URL base normalizada de `AuthSettings`:
  - `successUrl()` devuelve `APP_FRONTEND_URL`.
  - `deniedUrl(AccessDenialReason)` devuelve `${APP_FRONTEND_URL}/login?error=<código>` con el mapeo cerrado: `USER_PENDING→PENDING`, `USER_REJECTED→REJECTED`, `USER_DISABLED→DISABLED`, `DOMAIN_NOT_ALLOWED→DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED→EMAIL_NOT_VERIFIED`, `PROFILE_INCOMPLETE→ERROR` y cualquier otro/nulo `→ERROR`.
  - `errorUrl()` devuelve `${APP_FRONTEND_URL}/login?error=ERROR`.
  - No lee ningún parámetro, cabecera ni `Referer` de la petición; solo concatena la base configurada y un código de una enumeración cerrada. Ningún parámetro (`redirect`, `returnUrl`, `error`, etc.) puede cambiar el destino.
- `OAuth2LoginSuccessHandler`: en éxito guarda el `SecurityContext` en sesión (sin cambios) y redirige `302` a `successUrl()`. Ante `AuthAccessDeniedException` limpia el contexto, invalida la sesión existente, borra la cookie `JSESSIONID` (`Max-Age=0`, `HttpOnly`, `Path` del contexto) y redirige `302` a `deniedUrl(reason)`; no delega el rechazo en el `@RestControllerAdvice`. No queda sesión válida ni cookie de sesión.
- `OAuth2LoginFailureHandler` (error del proveedor/estado OAuth2): limpia contexto, invalida sesión y borra `JSESSIONID`, publica el evento `FAILED` por `AccessEventPublisher` (IP y user agent, tolerante a fallos como hoy) y redirige `302` a `errorUrl()`. Ya no responde 401 JSON en el callback. Las respuestas 401/403 uniformes en JSON se mantienen intactas para `/api/v1/**` (CA6).
- Eventos de acceso: se mantiene la emisión por el puerto de dominio y su persistencia en `audit` (HIST-016). `EMAIL_NOT_VERIFIED` sigue publicando `DENIED` con motivo `EMAIL_NOT_VERIFIED` y persiste `LOGIN_DENIED_EMAIL_NOT_VERIFIED`; no se altera el orden evento/denegación ni se registra el email en logs.

### 3. Cookie de sesión y CSRF (CA8, CA9, CA10)

- Cookie `JSESSIONID` (sin cambio de nombre): `HttpOnly=true`, `SameSite=Lax`, `Secure` configurable (`APP_SESSION_COOKIE_SECURE`, `true` por defecto en cualquier perfil salvo `local`, que por defecto es `false`; una variable explícita prevalece). Plazo de inactividad configurable con `APP_SESSION_TIMEOUT` (por defecto `30m`) mapeado a `server.servlet.session.timeout`; la cookie de sesión no lleva `Max-Age` persistente y caduca al cerrar el navegador o por inactividad en servidor. Se documentan ambos valores y su significado.
- CSRF: se mantiene `CookieCsrfTokenRepository.withHttpOnlyFalse()` (cookie `XSRF-TOKEN` legible por JavaScript y cabecera `X-XSRF-TOKEN` con el valor plano) y `CsrfTokenRequestAttributeHandler` con `setCsrfRequestAttributeName(null)` para emitir la cookie en cada petición, incluidas las `GET` (p. ej. `/api/v1/ping` o `/api/v1/auth/me`).
- Matcher de protección CSRF acotado a los métodos `POST`, `PUT`, `PATCH` y `DELETE` de rutas `/api/v1/**` (incluido `POST /api/v1/auth/logout`). Las `GET` (y `HEAD`/`OPTIONS`/`TRACE`) quedan exentas.
- Token ausente o inválido: `CsrfException` de Spring Security se resuelve por el `@RestControllerAdvice` como `403` uniforme con código `CSRF_TOKEN_INVALID` (mensaje `"Token CSRF inválido"`), sin invalidar la sesión ni exponer detalles. `AuthAccessDeniedHandler` deja pasar `CsrfException` sin envolverla; `GlobalExceptionHandler` añade el handler específico. El resto de denegaciones sigue siendo `403 FORBIDDEN`.
- `ErrorCode.CSRF_TOKEN_INVALID(403, "Token CSRF inválido")`; se añade al catálogo `docs/api/error-codes.md`, se quita la mención a CSRF de la fila de `FORBIDDEN` y `ErrorCodesCatalogTest` lo verifica.
- Sin CORS: no se añade `CorsConfigurationSource` ni `.cors(...)`; las respuestas no llevan cabeceras `Access-Control-Allow-*`. Frontend y API comparten origen (proxy de desarrollo y Nginx en despliegue), documentado en README y ADR-019.

### 4. Completar nombre y apellidos del administrador inicial (CA11)

- Dominio `User`: se permite el par de nombres y apellidos vacíos (ambos `null`/blancos) para representar usuarios heredados/administrador inicial; sigue rechazándose que solo uno esté vacío (se conservan los tests existentes) y se mantiene la obligatoriedad del email/estado. Nuevo método `withNamesIfMissing(String firstName, String lastName)` que, si ambos nombres actuales están vacíos, devuelve una copia con los recibidos (no vacíos, recortados); si ya están informados devuelve los actuales sin sobrescribir. Se compone con `withLastAccess`.
- `InitialAdminService` crea el administrador inicial `APPROVED` en el grupo raíz con `firstName` y `lastName` vacíos (`""`), manteniendo idempotencia, validaciones, transacción y roles. Se actualizan `InitialAdminServiceTest`/`InitialAdminIntegrationTest`.
- `GoogleAuthenticationService`: para un usuario existente `APPROVED`, antes de guardar aplica `withNamesIfMissing(identity.firstName(), identity.lastName())` y `withLastAccess(now)`, y en un único `save` persiste ambos cambios; después publica `SUCCESS`. Los usuarios con nombres ya informados no se sobrescriben aunque Google envíe otros; los usuarios `PENDING`/`REJECTED`/`DISABLED` no se modifican ni completan. El alta nueva `PENDING` sigue guardando los nombres de Google como hasta ahora.

### 5. OpenAPI e interfaz (CA13)

- `OpenApiConfiguration`: actualiza el esquema `sessionCookie` (HttpOnly, SameSite=Lax, Secure configurable con `true` por defecto salvo `local`, inactividad configurable) y las descripciones de `/oauth2/authorization/google` y `/login/oauth2/code/google`: éxito `302` a `APP_FRONTEND_URL`; denegación `302` a `${APP_FRONTEND_URL}/login?error=<código>` con `PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED` o `ERROR`; error del proveedor `error=ERROR`; sin 401/403 JSON del callback.
- Un `OpenApiCustomizer` añade a toda operación `POST`, `PUT`, `PATCH` y `DELETE` de rutas `/api/v1/**` el parámetro de cabecera obligatorio `X-XSRF-TOKEN` (valor plano de la cookie `XSRF-TOKEN`), y no lo añade a las `GET`. `POST /api/v1/auth/logout` documenta `204`, `401 UNAUTHENTICATED` y `403` (incluido `CSRF_TOKEN_INVALID`).

### 6. Documentación y despliegue (gate 11)

- `backend/README.md`: variables (`APP_FRONTEND_URL` obligatoria fuera de `local`, valor local `http://localhost:4200`; se retira `APP_AUTH_SUCCESS_REDIRECT_URI`; `APP_SESSION_COOKIE_SECURE` con `true` por defecto salvo `local=false`; `APP_SESSION_TIMEOUT` por defecto `30m`), flujo de redirecciones y códigos, cookie/CSRF y cómo usarlo, ausencia deliberada de CORS (mismo origen con proxy/Nginx), completado de nombres del administrador inicial, `CSRF_TOKEN_INVALID`, OpenAPI y pruebas.
- `docker-compose.yml` y `.env.example` (etapa `devops`): pasan `APP_FRONTEND_URL` obligatoria (`${APP_FRONTEND_URL:?…}`), retiran `APP_AUTH_SUCCESS_REDIRECT_URI`, cambian el valor por defecto de `APP_SESSION_COOKIE_SECURE` a `true` y añaden `APP_SESSION_TIMEOUT` (`30m`), sin secretos reales. `Dockerfile` e imágenes no cambian.

### 7. Pruebas (CA1, CA12, CA14)

- Unitarias: `AuthSettings`/`AuthConfiguration` (URL obligatoria/validación/default local), `FrontendRedirects` (éxito, cada código de denegación, `ERROR`, destino fijo ignorando parámetros de la petición), `OAuth2LoginSuccessHandler` (302 éxito/denegación, limpieza de contexto, invalidación y borrado de cookie), `OAuth2LoginFailureHandler` (302 `error=ERROR`, evento `FAILED`, sesión limpiada), `User` (par vacío permitido, uno vacío rechazado, `withNamesIfMissing` no sobrescribe), `InitialAdminService` (nombres vacíos), `GoogleAuthenticationService` (completa nombres vacíos en primer login `APPROVED`, no sobrescribe informados, no completa en no aprobados, mantiene eventos y `lastAccessAt`).
- Integración/MockMvc: éxito redirige a `http://localhost:4200` en `local`; denegaciones redirigen a `${APP_FRONTEND_URL}/login?error=<código>` con cada motivo y sin sesión válida; parámetros de petición no alteran el destino; evento de email no verificado persiste `LOGIN_DENIED_EMAIL_NOT_VERIFIED`; atributos de cookie (`HttpOnly`, `SameSite=Lax`, `Secure` con `true` por defecto y `local` false/override); `XSRF-TOKEN` legible (`HttpOnly=false`) y `GET` exenta; `POST`/`PUT`/`PATCH`/`DELETE` de `/api/v1/**` con cabecera válida funcionan y sin cabecera o valor incorrecto devuelven `403 CSRF_TOKEN_INVALID` uniforme conservando la sesión; `GET /api/v1/auth/me` sigue devolviendo 401/200 uniformes; OpenAPI en `local` documenta `X-XSRF-TOKEN` en operaciones mutantes (p. ej. logout) y no en `GET`, redirecciones y esquema de sesión; catálogo de errores y prueba ArchUnit actualizados. Los contextos que arranquen sin perfil `local` aportan `app.auth.frontend-url`; una prueba específica verifica el fallo de arranque sin esa propiedad fuera de `local`.
- Las pruebas de HIST-010 se adaptan al nuevo contrato (302 y códigos de redirección, `CSRF_TOKEN_INVALID`) sin eliminar cobertura. JaCoCo sigue generando CSV/HTML/XML en `mvn verify`; cobertura ≥ 80 % del código nuevo/modificado (gate 3).

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `backend/src/main/resources/application.yml`, `application-local.yml` | `app.auth.frontend-url` (vacío global, default local), retirada de `success-redirect-uri`; `secure` por defecto `true` salvo `local`; `server.servlet.session.timeout` vía `APP_SESSION_TIMEOUT`. |
| `auth/infrastructure/config/AuthSettings.java`, `AuthConfiguration.java` | Validación/normalización de `APP_FRONTEND_URL`; cableado del nuevo valor a manejadores. |
| `auth/infrastructure/security/OAuth2LoginSuccessHandler.java`, `OAuth2LoginFailureHandler.java`, nuevo `FrontendRedirects.java` | Redirecciones fijas al frontend, mapeo de códigos, limpieza de sesión/cookie; fin de la delegación a 401/403 en login. |
| `auth/infrastructure/security/SecurityConfiguration.java`, `AuthAccessDeniedHandler.java`, nuevo matcher CSRF | CSRF en `POST`/`PUT`/`PATCH`/`DELETE` de `/api/v1/**`, `GET` exenta; `CsrfException` a `CSRF_TOKEN_INVALID`. |
| `shared/api/error/ErrorCode.java`, `GlobalExceptionHandler.java`, `OpenApiConfiguration.java` | Código `CSRF_TOKEN_INVALID`, handler de `CsrfException`, documentación OpenAPI de redirecciones y cabecera `X-XSRF-TOKEN` en operaciones mutantes. |
| `users/domain/model/User.java`, `InitialAdminService.java`, `auth/application/service/GoogleAuthenticationService.java` | Nombres vacíos en el administrador inicial y completado desde Google en el primer login correcto sin sobrescribir. |
| `audit` | Sin cambios de código: se verifica que el evento `EMAIL_NOT_VERIFIED` persiste como `LOGIN_DENIED_EMAIL_NOT_VERIFIED`. |
| `docs/api/error-codes.md`, `backend/README.md`, `.env.example`, `docker-compose.yml` | Catálogo, variables, flujos, CSRF, sin CORS y despliegue. |
| `docs/adr/ADR-019.md` | Decisión de redirecciones fijas, cookie/CSRF same-origin y no CORS. |
| APIs / modelo de datos | Sin endpoints ni tablas nuevas; cambian respuestas del callback OAuth2 (302), código de error CSRF y semántica de nombres vacíos del administrador inicial (sin migración). |

## Modo y escalado (condiciones evaluadas)

Feature ⇒ Modo Completo. API pública: Sí (callback OAuth2 y errores CSRF del contrato) · Modelo de datos: No (sin migración; solo semántica de nombres vacíos) · Seguridad: Sí (cookies, CSRF, redirecciones, sin CORS) · Más de un módulo: Sí (`auth`, `users`, `shared`, `audit` verificado, `docs`) · Merece ADR: Sí (ADR-019).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-124 | Redirección abierta o manipulable si el destino dependiera de la petición o de una URL no validada. | Alta | `FrontendRedirects` solo concatena `APP_FRONTEND_URL` validada (http/https, host, sin query/fragmento) y códigos de enumeración; se ignoran parámetros de la petición; pruebas con parámetros maliciosos. |
| RSK-125 | Ruptura de clientes/pruebas de HIST-010 que esperaban 403/`/` o `FORBIDDEN` para CSRF. | Media | Contrato HIST-017 prevalece; se actualizan OpenAPI, README, catálogo y pruebas; el frontend de HIST-024 ya espera `CSRF_TOKEN_INVALID`. |
| RSK-126 | Tests `@SpringBootTest` no locales fallan al arrancar sin `APP_FRONTEND_URL`. | Media | Aportar `app.auth.frontend-url` en esos contextos o activar `local`; prueba dedicada del fallo de arranque fuera de `local`. |
| RSK-127 | Permitir nombres vacíos debilita el invariante de `User`. | Media | Solo se admite el par completo vacío (uno vacío sigue fallando); solo se completa en login `APPROVED` con nombres de Google no vacíos y nunca se sobrescriben informados; pruebas. |
| RSK-128 | Cookie de sesión sin `Secure` en producción por configuración errónea. | Baja | Valor por defecto `true` en todos los perfiles salvo `local`; compose y `.env.example` alineados; documentado y verificado. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Configuración `APP_FRONTEND_URL`, cookie/plazo de sesión y validación en `AuthSettings` | Backend |
| 2 | Redirecciones fijas de login, códigos y limpieza de sesión/cookie en manejadores OAuth2 | Backend |
| 3 | Matcher CSRF de `/api/v1/**`, `CSRF_TOKEN_INVALID` en `ErrorCode`/advice y catálogo | Backend |
| 4 | Nombres vacíos del administrador inicial y completado desde Google en login correcto | Backend |
| 5 | OpenAPI (redirecciones y cabecera `X-XSRF-TOKEN`) y pruebas unitarias/integración/ArchUnit | Backend |
| 6 | README y documentación de variables/flujo/sin CORS; compose y `.env.example` | Backend/DevOps |
| 7 | Verificación de despliegue en `dind`: build, arranque y salud con compose | DevOps |

Etapas: dev ✔ · devops: Sí (Feature siempre; cambian configuración, compose, `.env.example` y documentación de despliegue) · verify ✔ · review ✔.

Si hay despliegue, qué mide `devops`: versiones/digests de imágenes (sin cambios: base del backend y `postgres:17.6-alpine@sha256:ef257d…`), salud del backend vía `/actuator/health/readiness` en `dind`, tamaño de imagen y tiempo de arranque, arranque correcto con `APP_FRONTEND_URL` y fallo claro sin ella en perfil no `local`, valor por defecto de `APP_SESSION_COOKIE_SECURE` (`true` en compose) y `APP_SESSION_TIMEOUT`, ausencia de secretos en imagen/configuración y reproducibilidad del build.
