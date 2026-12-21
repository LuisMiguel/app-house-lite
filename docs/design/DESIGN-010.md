# DESIGN-010

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Añadir en `backend/` la autenticación con Google mediante OAuth2/OIDC y sesión HTTP de Spring Security: alta automática en `PENDING`, restricción por email verificado y dominios configurables, bloqueo 403 uniforme para no aprobados, `GET /api/v1/auth/me`, `POST /api/v1/auth/logout`, puerto de dominio para eventos de acceso y pruebas que simulan Google sin llamadas reales. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta se ejecuta hasta G2 sin más paradas. |
| **Qué cambia** | `backend/pom.xml` (starters de seguridad OAuth2 de Boot 4), nuevo módulo hexagonal `auth` (dominio, aplicación, API y seguridad), `GlobalExceptionHandler` (401/403 uniformes), `OpenApiConfiguration` (esquema y endpoints de autenticación), `application.yml`, `.env.example`, `backend/README.md` y `docker-compose.yml` (variables de Google, lo ajusta `devops`). Sin migraciones ni cambios en tablas: se reutiliza `app_user`. |
| **Riesgos que aceptas** | RSK-001 sesiones en memoria no compartidas entre réplicas (Media) · RSK-002 CSRF en logout/cliente futuro (Media) · RSK-003 claims de Google incompletos o cambiantes deniegan el acceso (Media) · RSK-004 fuga de sesión en login denegado si no se invalida (Media) · RSK-005 tests existentes afectados por seguridad/credenciales de prueba (Media) · RSK-006 alta `PENDING` revertida si la transacción hace rollback (Alta, mitigado en diseño) · RSK-007 dependencias transitivas con vulnerabilidad (Media) · RSK-008 `client-id`/`client-secret` obligatorios rompen arranque sin entorno (Media) · RSK-009 grupo nulo en `/me` si un `APPROVED` no tiene grupo (Baja) · RSK-010 redirección de éxito sin frontend (Baja) · RSK-011 Testcontainers/`dind` en pruebas de integración (Baja). |
| **Te señalo** | **ADR-006** (sesión HTTP en servidor frente a JWT; se adopta sesión). Starters de Boot 4 verificados con Context7: `spring-boot-starter-security`, `spring-boot-starter-security-oauth2-client` (el antiguo `spring-boot-starter-oauth2-client` está deprecado) y `spring-boot-starter-security-test`; versiones gestionadas por el BOM de Boot 4.2.1, sin versiones nuevas fijadas. OSV: consulta de control `log4j-core` 2.14.1 devuelve avisos; `spring-boot-starter-parent` 4.2.1 sin avisos. `devops` aplica (Feature siempre). Sin desviación del orden estándar: `dev → devops → verify → review → G2`. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | **Aprobado** · Responsable: la persona que responde a G1 (rol: persona responsable de la aprobación) · 2026-12-21 |

## Metadatos

Origen: `docs/backlog/HIST-010.md` · Loop: Feature (`/feature HIST-010`) · Modo: Completo · Rama: `feature/HIST-010-google-oauth-login` · PR: se abrirá tras el primer commit de `dev` · ADR: `docs/adr/ADR-006.md` · Fecha: 2026-12-21

## Alcance

Incluido: integración OAuth2/OIDC con Google, restricción de dominios configurable, validación de email verificado, alta automática de usuario `PENDING`, bloqueo 403 uniforme de no aprobados, `GET /api/v1/auth/me`, cierre de sesión, emisión de eventos de acceso por puerto de dominio y pruebas.

Excluido: aprobación, grupo y roles (HIST-006), autorización por módulo (HIST-007), persistencia de log de accesos (HIST-008; aquí solo el puerto y un adaptador no-op), frontend, cambios en el modelo de datos (`app_user` ya soporta el alta pendiente y el grupo), Redis y otras dependencias de sesión compartida.

## Situación actual · Análisis

Base: `feature/HIST-010-google-oauth-login`, creada desde `feature/HIST-009-access-data-model` (que aporta el modelo de datos de `app_user`). No existe `docs/design/DESIGN-010.md` previo; se crea desde plantilla. Definition of Ready comprobada: origen `HIST-010`, alcance, criterios de aceptación, prioridad Alta y dependencia `HIST-002` (modelo de usuarios ya presente en el repositorio; no bloquea).

Estado actual relevante (solo lectura):
- `backend/pom.xml` (Spring Boot 4.2.1, Java 21) no incluye Spring Security ni OAuth2 Client. Ya genera CSV/HTML/XML de JaCoCo y comprueba cobertura global ≥ 0,80.
- Dominio `users`: `User` (record con `id`, `email` normalizado, `firstName`, `lastName`, `status`, `groupId`, `createdAt`, `approvedAt`, `lastAccessAt`), `UserStatus` (`PENDING`, `APPROVED`, `REJECTED`, `DISABLED`) y puerto `UserRepository.findByEmail/existsByEmail/save`. El email es único sin distinguir mayúsculas (`ux_app_user_email` sobre `lower(email)`).
- Dominio `groups`: `Group` y `GroupRepository.findById` para resolver el grupo de `/me`.
- `shared/api/error/GlobalExceptionHandler` (`@RestControllerAdvice`) centraliza errores con `ErrorResponse`; no conoce autenticación.
- No hay endpoints de negocio ni seguridad; `/api/v1/ping`, `/actuator/health/**`, `/error` y el contrato OpenAPI (perfil `local`) funcionan sin filtros.
- `docker-compose.yml` publica el backend con healthcheck `/actuator/health/readiness`; `.env.example` documenta variables sin secretos.

Orden estándar válido sin desviaciones: `dev → devops (Feature y cambios de dependencias/configuración/despliegue/variables de entorno) → verify → review → G2`. Decisión arquitectónica relevante del mecanismo de sesión en **ADR-006**.

## Solución (Completo)

1. **Dependencias (`backend/pom.xml`, versiones del BOM de Boot 4.2.1).**
   - `org.springframework.boot:spring-boot-starter-security`.
   - `org.springframework.boot:spring-boot-starter-security-oauth2-client` (starter modular de Boot 4; no usar el antiguo `spring-boot-starter-oauth2-client`, deprecado).
   - Test: `org.springframework.boot:spring-boot-starter-security-test`.
   - Sin versiones explícitas nuevas; no se cambian versiones existentes ni imágenes.

2. **Módulo hexagonal `auth` (`com.apphouse.auth`).**
   - `domain/model`: `GoogleIdentity` (email, firstName, lastName, emailVerified, subject), `AccessEvent` (email, resultado, motivo, fecha), `AccessEventOutcome` (`SUCCESS`, `DENIED`), `AccessDenialReason` (`EMAIL_NOT_VERIFIED`, `DOMAIN_NOT_ALLOWED`, `PROFILE_INCOMPLETE`, `USER_PENDING`, `USER_REJECTED`, `USER_DISABLED`), `AuthAccessDeniedException` (excepción de dominio con motivo interno no expuesto) y `CurrentUser` (email, firstName, lastName, groupId, groupName).
   - `domain/port/in`: `GoogleAuthenticationUseCase.login(GoogleIdentity) → User` y `AuthMeUseCase.currentUser(String email) → CurrentUser`.
   - `domain/port/out`: `AccessEventPublisher.publish(AccessEvent)`.
   - `application/service`: `GoogleAuthenticationService` y `AuthMeService` (Java puro, `Clock` inyectado).
     - Valida primero `emailVerified == true` y dominio del email en la lista permitida (coincidencia exacta de dominio, sin distinguir mayúsculas); si falla, publica evento `DENIED` y lanza `AuthAccessDeniedException`.
     - Exige `given_name` y `family_name` no vacíos (`PROFILE_INCOMPLETE`); si faltan, deniega.
     - Busca el usuario por email normalizado en `UserRepository`; si no existe lo crea `PENDING` con email, nombre y apellidos, `createdAt = now`, `groupId = null`, `approvedAt = null` y lo guarda. **El alta debe quedar persistida aunque el login se rechace:** el servicio no envuelve el login en una transacción que haga rollback al lanzar la excepción; el `save` del adaptador confirma por sí mismo antes de denegar.
     - Solo `APPROVED` completa el login y publica evento `SUCCESS`; `PENDING`, `REJECTED` y `DISABLED` publican evento `DENIED` con su motivo y lanzan `AuthAccessDeniedException`.
     - Todos los rechazos producen el mismo 403 y mensaje uniforme; el motivo queda solo en el evento/dominio, nunca en la respuesta ni en logs con email.
   - `AuthMeService`: busca el usuario por email; si no existe o no está `APPROVED`, lanza `AuthAccessDeniedException` (revalidación de estado en cada `/me`); si está aprobado, resuelve el grupo con `GroupRepository.findById` (si `groupId` es nulo o el grupo no existe, `group` es `null`) y devuelve `CurrentUser`.
   - `infrastructure/config/AuthConfiguration`: wiring por constructor de casos de uso, `AccessEventPublisher` no-op (`NoOpAccessEventPublisher`, sin acoplar el login a logs) y propiedades `app.auth.allowed-email-domains` / `app.auth.success-redirect-uri`. Dominios por defecto `gmail.com,googlemail.com`; se normalizan a minúsculas, se ignoran vacíos y si la lista resultante queda vacía el arranque falla con mensaje claro.

3. **Seguridad (`auth/infrastructure/security`).**
   - `SecurityConfiguration` (`SecurityFilterChain`):
     - `oauth2Login` con servicio OIDC de Google, `successHandler` y `failureHandler` propios; endpoints estándar `GET /oauth2/authorization/google` y `GET /login/oauth2/code/google`.
     - Públicos: `/oauth2/authorization/**`, `/login/oauth2/code/**`, `/api/v1/ping`, `/actuator/health/**`, `/error`, `/v3/api-docs/**`, `/swagger-ui/**` (estos dos siguen deshabilitados por defecto). Resto autenticado, incluidos `/api/v1/auth/me` y `/api/v1/auth/logout`.
     - CSRF activado con `CookieCsrfTokenRepository` (`XSRF-TOKEN` / `X-XSRF-TOKEN`) para el cliente futuro y el logout `POST`.
     - Logout por defecto de Spring Security deshabilitado: el cierre de sesión se expone en `AuthController` para documentarlo en OpenAPI.
     - `AuthenticationEntryPoint` y `AccessDeniedHandler` delegan en el `HandlerExceptionResolver` respaldado por `@RestControllerAdvice` para producir el `ErrorResponse` uniforme (401 `UNAUTHENTICATED` si no hay sesión; 403 `ACCESS_DENIED` si hay denegación).
   - `GoogleIdentityMapper`: extrae de los claims OIDC `email`, `email_verified` (booleano o texto `"true"`), `given_name`, `family_name`, `sub`; no confía en otros atributos.
   - `OAuth2LoginSuccessHandler`: construye `GoogleIdentity`, invoca `GoogleAuthenticationUseCase`; si aprueba guarda el `SecurityContext` en la sesión (principal con email como nombre) y redirige 302 a `app.auth.success-redirect-uri` (por defecto `/`); si rechaza limpia el `SecurityContext`, invalida cualquier sesión creada y resuelve `AccessDeniedException` mediante el `HandlerExceptionResolver` para que responda el `@RestControllerAdvice` con 403 uniforme. No deja sesión válida tras un rechazo.
   - `OAuth2LoginFailureHandler` (errores del proveedor/estado OAuth2) resuelve `AuthenticationException` por el mismo camino (401 uniforme). Ninguna respuesta de error expone trazas, email ni motivo interno.
   - Cookie de sesión: `server.servlet.session.cookie.http-only=true`, `same-site=lax`, `secure` por propiedad `APP_SESSION_COOKIE_SECURE` (por defecto `false` solo para HTTP local; documentado para producción). Sesión en memoria del contenedor (ADR-006).

4. **API y errores (`auth/api` y `shared/api/error`).**
   - `AuthController`:
     - `GET /api/v1/auth/me` → 200 `{"email","firstName","lastName","group":{"id","name"}|null}` (DTO `MeResponse`/`GroupResponse`, nunca entidades de dominio/JPA). 401 uniforme sin sesión; 403 uniforme si el usuario ya no está `APPROVED`.
     - `POST /api/v1/auth/logout` → invalida la sesión (`SecurityContextLogoutHandler`/equivalente: invalida `HttpSession`, limpia `SecurityContextHolder`, borra cookie `JSESSIONID`) y responde 204. Requiere sesión autenticada y token CSRF válido.
     - Anotaciones OpenAPI (`@Operation`, `@ApiResponse`) con 200/204, 401 y 403 y el esquema `ErrorResponse`.
   - `GlobalExceptionHandler`: añade handlers para `org.springframework.security.access.AccessDeniedException` → 403 `ACCESS_DENIED` / `"Acceso denegado"` y `org.springframework.security.core.AuthenticationException` → 401 `UNAUTHENTICATED` / `"No autenticado"`, ambos con `ErrorResponse` y `details` vacío. Los rechazos del login y los del controlador se traducen a estas excepciones de Spring Security y pasan siempre por este advice; no se añade dependencia de `shared.api.error` hacia dominios de negocio.
   - `OpenApiConfiguration`: esquema de seguridad de cookie de sesión y customizer que documenta `GET /oauth2/authorization/google` (302 a Google/403) y `GET /login/oauth2/code/google` (302/401/403) además de `/api/v1/auth/me` y `/api/v1/auth/logout`.

5. **Configuración y secretos.**
   - `application.yml`: `spring.security.oauth2.client.registration.google.client-id: ${GOOGLE_CLIENT_ID}` y `client-secret: ${GOOGLE_CLIENT_SECRET}` sin valores por defecto (si faltan, el arranque falla); `scope: openid,email,profile`; `app.auth.allowed-email-domains: ${APP_AUTH_ALLOWED_EMAIL_DOMAINS:gmail.com,googlemail.com}`; `app.auth.success-redirect-uri: ${APP_AUTH_SUCCESS_REDIRECT_URI:/}`; cookie de sesión `http-only`, `same-site=lax`, `secure: ${APP_SESSION_COOKIE_SECURE:false}`.
   - `.env.example` y README documentan las variables nuevas sin valores reales. `docker-compose.yml` pasa `GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET` (obligatorias por entorno) y `APP_AUTH_ALLOWED_EMAIL_DOMAINS`/`APP_AUTH_SUCCESS_REDIRECT_URI`; lo edita `devops`.
   - Ningún `client-id`, `client-secret` ni token en código, configuración versionada, tests con valores reales, imagen ni logs. Los tests usan valores ficticios de prueba.

6. **Pruebas (CA1, CA8, CA9, CA10).**
   - Unitarias: `GoogleIdentityMapper` (email verificado booleano/texto/falso/ausente, nombres), `GoogleAuthenticationService` con mocks de `UserRepository`, `AccessEventPublisher` y `Clock` (usuario nuevo → guarda `PENDING` y 403; `PENDING`, `REJECTED`, `DISABLED` → 403; `APPROVED` → éxito; email no verificado → 403; dominio no permitido → 403; dominios configurables y comparación sin mayúsculas; nombre/apellido ausentes; publicación de eventos en éxito y rechazo; el alta pendiente se guarda antes del rechazo), `AuthMeService` (aprobado con grupo, aprobado sin grupo, no aprobado/inexistente) y `OAuth2LoginSuccessHandler` (guarda contexto y redirige en éxito; invalida sesión/limpia contexto y delega el 403 en rechazo).
   - Web/integración: MockMvc de `/api/v1/auth/me` (200 con grupo, 401 uniforme sin sesión, 403 uniforme si el usuario deja de estar aprobado), logout (204 e invalidación efectiva: `/me` posterior devuelve 401; 403 sin CSRF), 403 del login denegado producido por el `@RestControllerAdvice`, y OpenAPI en perfil `local` con los endpoints de autenticación y sus errores. `HexagonalArchitectureTest` ampliado al módulo `auth` (dominio/aplicación Java puro, API sin infraestructura, infraestructura con paquetes permitidos, error compartido transversal).
   - **Simulación de Google sin llamadas reales:** las pruebas no contactan con `accounts.google.com` ni `oauth2.googleapis.com`. Se simulan los claims del proveedor con un `OidcUser`/atributos controlados inyectados en el mapper/servicio y en el handler, y las peticiones autenticadas con el soporte de test de Spring Security; los siete casos de CA8 (nuevo, pendiente, rechazado, aprobado, deshabilitado, email no verificado y dominio no permitido) quedan cubiertos con aserciones de estado, persistencia, evento y respuesta 403/200.
   - Las pruebas de integración existentes deben seguir pasando: se añaden al contexto de test credenciales ficticias de cliente Google y se mantienen públicos los endpoints existentes; cualquier ajuste queda limitado a pruebas/configuración de test, sin debilitar la seguridad de producción.
   - Cobertura del código nuevo/modificado ≥ 80 % medida con JaCoCo (`verify`); el CSV de JaCoCo se sigue generando en `mvn verify`.

7. **Documentación (gate 11).** Actualizar `backend/README.md` (arquitectura con `auth`, variables de entorno de Google y dominios, flujo de login, `/api/v1/auth/me`, logout, 401/403 uniformes, cookies/CSRF, eventos de acceso, pruebas sin Google, despliegue con nuevas variables e historial). El contrato OpenAPI se actualiza con los endpoints y errores de autenticación.

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `backend/pom.xml` | Añadir `spring-boot-starter-security`, `spring-boot-starter-security-oauth2-client` y, en test, `spring-boot-starter-security-test` (BOM, sin versión explícita). |
| `backend/src/main/java/com/apphouse/auth/…` | Nuevo módulo hexagonal: dominio (`GoogleIdentity`, eventos, puerto de eventos, casos de uso), aplicación (`GoogleAuthenticationService`, `AuthMeService`), API (`AuthController`, DTOs) e infraestructura (configuración, seguridad OAuth2, mapper de claims, handler de éxito/fallo, adaptador no-op de eventos). |
| `backend/src/main/java/com/apphouse/shared/api/error/GlobalExceptionHandler.java` | Handlers 401/403 uniformes para excepciones de Spring Security. |
| `backend/src/main/java/com/apphouse/shared/api/docs/OpenApiConfiguration.java` | Esquema de cookie de sesión y documentación de endpoints OAuth2 de login/callback. |
| `backend/src/main/resources/application.yml` | Registro OAuth2 de Google por variables de entorno, dominios permitidos, redirección de éxito y flags de cookie de sesión. |
| `backend/src/test/…` | Pruebas unitarias/web/integración/OpenAPI/ArchUnit y ajustes de configuración de test con credenciales ficticias. |
| `backend/README.md`, `.env.example` | Documentación y variables nuevas sin secretos. |
| `docker-compose.yml` | Paso de `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` y variables de dominios/redirección; lo edita `devops`. |
| APIs / OpenAPI | Nuevos `GET /api/v1/auth/me`, `POST /api/v1/auth/logout`, `GET /oauth2/authorization/google`, `GET /login/oauth2/code/google` y errores 401/403 documentados. |
| Modelo de datos / migraciones | Sin cambios: `app_user` existente cubre el alta `PENDING`, estado y grupo; sin migración. |

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo.
- API pública: Sí (endpoints de autenticación y errores).
- Modelo de datos: No (sin tablas, columnas ni migraciones nuevas).
- Seguridad: Sí (nuevo mecanismo de autenticación, sesión, CSRF, secretos por entorno).
- Más de un módulo: Sí (`auth`, `users`, `groups`, `shared`).
- Merece ADR: Sí → `ADR-006` (sesión HTTP en servidor frente a JWT).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-001 | Sesiones en memoria no se comparten entre réplicas y se pierden al reiniciar. | Media | Despliegue actual de una instancia (ADR-006); documentado en README; si se escala, sustituir por almacén compartido (Redis) en otra Historia. |
| RSK-002 | CSRF en `POST /api/v1/auth/logout` y en el futuro frontend. | Media | `CookieCsrfTokenRepository` (`XSRF-TOKEN`/`X-XSRF-TOKEN`), pruebas con y sin token CSRF, documentado para el cliente. |
| RSK-003 | Google devuelve claims incompletos o con formato distinto (`given_name`, `family_name`, `email_verified`). | Media | Mapper tolera booleano y texto `"true"`; si faltan nombres o verificación, deniega con 403 uniforme; pruebas de casos límite; motivo solo en el evento interno. |
| RSK-004 | Un login denegado conserva una sesión válida. | Media | El handler de éxito, ante rechazo, limpia `SecurityContext`, invalida la sesión y responde 403; prueba de que `/me` posterior da 401. |
| RSK-005 | Los tests existentes fallan al activar seguridad o faltar credenciales de Google. | Media | Credenciales ficticias en configuración de test, endpoints públicos ya existentes en `permitAll` y ajuste mínimo de pruebas; `mvn verify` completo como evidencia. |
| RSK-006 | El alta `PENDING` se revierte por rollback al lanzar el 403. | Alta | El servicio de login no abre transacción que abarque la excepción; el `save` confirma antes de denegar. Prueba de integración que verifica la fila `PENDING` persistida tras el rechazo. |
| RSK-007 | Dependencias transitivas de seguridad con vulnerabilidad crítica/alta. | Media | Versiones del BOM de Boot 4.2.1; OSV/OWASP DC en `verify`; si aparece crítica, `verify` devuelve a `dev`/`architect`. |
| RSK-008 | `GOOGLE_CLIENT_ID`/`GOOGLE_CLIENT_SECRET` obligatorias rompen el arranque en entornos sin configurar. | Media | Sin valores por defecto (CA11), fallo temprano; `.env.example`, README y `docker-compose.yml` las exigen explícitamente; `devops` arranca con valores ficticios. |
| RSK-009 | Usuario `APPROVED` sin grupo: `/me` devuelve `group: null`. | Baja | Contrato documentado (`group` nullable); la asignación de grupo pertenece a HIST-006. |
| RSK-010 | Redirección de éxito a `/` sin frontend en este Loop. | Baja | URI configurable `APP_AUTH_SUCCESS_REDIRECT_URI` con valor por defecto `/`; solo se exige el 302 en pruebas. |
| RSK-011 | Testcontainers/`dind` no alcanza el puerto o la imagen Postgres no está disponible. | Baja | Se reutiliza `PostgresTestSupport` y `DOCKER_HOST=tcp://dind:2375`; si no es medible, hallazgo y no se da el gate por cumplido. |

## Plan y etapas

| # | Tarea | Backend/Frontend |
|---|---|---|
| 1 | Añadir starters de seguridad/OAuth2/test al `pom.xml` (BOM) y confirmar resolución de dependencias. | Backend |
| 2 | Implementar el módulo `auth` (dominio, aplicación, configuración y puerto de eventos con adaptador no-op) y sus pruebas unitarias. | Backend |
| 3 | Implementar seguridad OAuth2/OIDC (mapper de claims, success/failure handlers, filter chain, CSRF, cookie de sesión, handlers 401/403 hacia el advice). | Backend |
| 4 | Implementar `AuthController` (`/me`, logout), DTOs, OpenAPI de autenticación y handlers 401/403 en `GlobalExceptionHandler`. | Backend |
| 5 | Configurar `application.yml`, `.env.example` y `README.md`; añadir pruebas unitarias, MockMvc/integración, OpenAPI, ArchUnit y cobertura ≥ 80 % del código nuevo; ejecutar `./mvnw verify`. | Backend / documentación |
| 6 | `devops`: actualizar `docker-compose.yml` con variables de Google/dominios/redirección; medir build reproducible, tamaño, arranque `healthy`, `/api/v1/ping` 200, `/api/v1/auth/me` 401 uniforme, `/oauth2/authorization/google` 302, logout y ausencia de secretos/no root/`read_only` en `dind`. | Operación |
| 7 | `verify`: gates 1-11 con evidencia ejecutada, cobertura de código nuevo y global, duplicación, seguridad, documentación; escribir secciones del REPORT. | Backend |
| 8 | `review`: trazabilidad y ficha de G2. | Backend |

Etapas: `dev` ✔ · `devops`: Sí (Feature, dependencias/configuración/despliegue/variables de entorno) · `verify` ✔ · `review` ✔.

Qué debe medir `devops` (daemon `dind`): build reproducible de la imagen backend y tamaño resultante; versiones/digests de las imágenes usadas sin cambios (backend, Maven/JRE del Dockerfile y `postgres:17.6-alpine@sha256:…`); arranque `healthy` con `GOOGLE_CLIENT_ID`/`GOOGLE_CLIENT_SECRET` ficticios, `APP_DB_*` y `APP_AUTH_ALLOWED_EMAIL_DOMAINS`; respuestas observadas: `GET /api/v1/ping` 200, `GET /actuator/health/readiness` 200, `GET /api/v1/auth/me` sin sesión 401 con `ErrorResponse` uniforme, `GET /oauth2/authorization/google` 302 hacia Google sin llamada salida, `POST /api/v1/auth/logout` con/sin CSRF; cookie de sesión con `HttpOnly` y `SameSite=Lax` (sin `Secure` en HTTP local); ejecución como usuario no root (10001), `read_only`, `cap_drop`; ausencia de secretos en imagen/historial/compose/`.env.example`; recuperación tras reinicio del backend (vuelve a `healthy`; las sesiones en memoria se pierden, coherente con ADR-006).
