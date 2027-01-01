# app-house-backend

## Descripción


Backend de app-house para HIST-001 (esqueleto), HIST-009 (modelo de datos de acceso), HIST-010
(login con Google OAuth2/OIDC y sesión HTTP), HIST-011 (códigos de error estables y bloqueo
optimista), HIST-012 (catálogo de módulos y módulos visibles del usuario), HIST-013 (grupos),
HIST-014 (administración de usuarios), HIST-015 (motor de autorización), HIST-016 (registro de
accesos y auditoría de cambios administrativos), HIST-017 (redirecciones fijas del login al
frontend, sesión/cookie y CSRF same-origin), HIST-018 (módulos de negocio `mailbox` y
`mail-filters` y bloqueo distribuido de tareas programadas con ShedLock sobre PostgreSQL) y
HIST-019 (módulo `mailbox`: CRUD de cuentas de correo por grupo y flujo OAuth2 con Google con
cifrado AES-GCM del refresh token, `state` de un solo uso en sesión y redirección fija al
frontend).
Expone
`GET /api/v1/ping`, centraliza el manejo de errores con códigos estables, publica su contrato
OpenAPI, persiste en PostgreSQL con Flyway el modelo de usuarios, grupos jerárquicos, módulos,
roles por módulo y cuentas de correo, gestiona el administrador inicial, autentica con Google
restringiendo el acceso a usuarios aprobados y redirigiendo al frontend, permite consultar y
editar el catálogo de módulos (con protección de los módulos del sistema y verificación de los
módulos declarados en código al arrancar), conecta cuentas de Gmail por OAuth2 y registra en
`access_log` y `audit_log` los accesos y las acciones administrativas para su consulta con alcance
por subárbol y retención configurable y bloqueada entre instancias. Proyecto Maven con Java 21 y
Spring Boot 4.2.x, organizado en arquitectura hexagonal por dominios.


## Arquitectura

```text
src/main/java/com/apphouse/
├── Application.java                        bootstrap Spring Boot
├── ping/
│   ├── domain/                             modelo y puertos (Java puro)
│   │   ├── model/PingStatus.java
│   │   └── port/in/PingUseCase.java
│   ├── application/service/PingService.java caso de uso (Java puro)
│   ├── api/
│   │   ├── PingController.java             adaptador de entrada REST
│   │   ├── dto/PingResponse.java
│   │   └── mapper/PingResponseMapper.java
│   └── infrastructure/config/PingConfiguration.java  wiring de beans
├── groups/
│   ├── domain/
│   │   ├── model/                          Group, comandos CreateGroupCommand,
│   │   │                                   UpdateGroupCommand, MoveGroupCommand,
│   │   │                                   GroupUserSummary, GroupUserPage y excepciones
│   │   │                                   de dominio (nombre duplicado, ciclo, raíz
│   │   │                                   protegida, hijos, usuarios y alcance)
│   │   └── port/
│   │       ├── in/                         GroupHierarchyUseCase, GroupManagementUseCase
│   │       └── out/GroupRepository.java    puerto de persistencia
│   ├── application/service/                GroupHierarchyService (moveGroup / findSubtree)
│   │                                       y GroupManagementService (autorización con
│   │                                       AuthorizationUseCase)
│   ├── api/
│   │   ├── GroupController.java            CRUD, árbol, mover y usuarios de /api/v1/groups
│   │   ├── dto/                            CreateGroupRequest, UpdateGroupRequest,
│   │   │                                   MoveGroupRequest y respuestas de grupo/usuario
│   │   └── mapper/GroupResponseMapper.java lista, árbol anidado y página de usuarios
│   └── infrastructure/
│       ├── config/GroupConfiguration.java
│       └── persistence/                    entidad JPA, mapper, adaptador y Spring Data
│                                           (consulta recursiva WITH RECURSIVE)
├── modules/
│   ├── domain/
│   │   ├── model/                          Module, DeclaredModule, ModuleUpdateCommand,
│   │   │                                   ModuleNotFoundException,
│   │   │                                   SystemModuleProtectedException
│   │   └── port/
│   │       ├── in/ModuleCatalogUseCase.java   catálogo (listar, consultar, modificar)
│   │       └── out/ModuleRepository.java      puerto de persistencia
│   ├── application/service/ModuleCatalogService.java  catálogo con AuthorizationUseCase,
│   │                                                   sistema y versión
│   ├── api/
│   │   ├── ModuleController.java           GET/PUT /api/v1/modules y GET /api/v1/modules/{code}
│   │   ├── dto/                            ModuleResponse, UpdateModuleRequest
│   │   └── mapper/ModuleResponseMapper.java
│   └── infrastructure/
│       ├── bootstrap/ModuleCatalogVerifier.java  verificación de módulos al arrancar
│       ├── config/ModuleConfiguration.java
│       └── persistence/                    configuración y adaptador JPA
├── auth/
│   ├── domain/
│   │   ├── model/                          GoogleIdentity, AccessEvent, AccessEventOutcome,
│   │   │                                   AccessDenialReason, AuthAccessDeniedException,
│   │   │                                   CurrentUser, ClientRequestInfo
│   │   └── port/
│   │       ├── in/                         GoogleAuthenticationUseCase, AuthMeUseCase,
│   │       │                               LogoutUseCase
│   │       └── out/AccessEventPublisher.java
│   ├── application/service/                GoogleAuthenticationService, AuthMeService,
│   │                                       LogoutService
│   ├── api/
│   │   ├── AuthController.java             GET /api/v1/auth/me, POST /api/v1/auth/logout
│   │   ├── dto/                            MeResponse, GroupResponse
│   │   └── mapper/AuthResponseMapper.java
│   └── infrastructure/
│       ├── config/                         AuthConfiguration y AuthSettings
│       └── security/                       SecurityConfiguration, ApprovedUserFilter,
│                                           OAuth2LoginSuccessHandler,
│                                           OAuth2LoginFailureHandler, FrontendRedirects,
│                                           SessionCookie, GoogleIdentityMapper,
│                                           AuthEntryPoint, AuthAccessDeniedHandler
├── authorization/
│   ├── domain/
│   │   ├── model/                          ModuleOperation, ScopeType, AccessScope,
│   │   │                                   AuthorizationContext, ModulePolicy, ScopeFilter y
│   │   │                                   excepciones (AuthenticationRequiredException,
│   │   │                                   ModuleInaccessibleException,
│   │   │                                   ScopeViolationException,
│   │   │                                   WriteOperationForbiddenException)
│   │   └── port/in/AuthorizationUseCase.java  permisos efectivos, alcance y escritura
│   ├── application/service/                AuthorizationService (motor sin caché)
│   └── infrastructure/
│       ├── config/AuthorizationConfiguration.java
│       └── persistence/GroupScopeSpecification.java  filtro JPA reutilizable por subárbol
├── audit/
│   ├── domain/
│   │   ├── model/                          AccessLogType, AccessLogEntry, AccessLogQuery,
│   │   │                                   AccessLogPage, AuditEvent, AuditLogEntry,
│   │   │                                   AuditLogQuery, AuditLogPage, PurgeResult,
│   │   │                                   AuditActions y AuditEntityTypes
│   │   └── port/
│   │       ├── in/                         AccessLogQueryUseCase, AuditLogQueryUseCase,
│   │       │                               LogRetentionUseCase
│   │       └── out/                        AuditLogRecorder (puerto reutilizable),
│   │                                       AuditLogRepository, AccessLogRepository,
│   │                                       LogRetentionRepository
│   ├── application/service/                AccessLogService, AuditLogService,
│   │                                       AccessLogQueryService, AuditLogQueryService,
│   │                                       LogRetentionService
│   ├── api/
│   │   ├── AccessLogController.java        GET /api/v1/access-logs
│   │   ├── AuditLogController.java         GET /api/v1/audit-logs
│   │   ├── dto/                            AccessLogResponse, AccessLogPageResponse,
│   │   │                                   AuditLogResponse, AuditLogPageResponse
│   │   └── mapper/                         AccessLogResponseMapper, AuditLogResponseMapper
│   └── infrastructure/
│       ├── config/AuditConfiguration.java  wiring y Clock
│       ├── events/                         AccessEventPublisherAdapter,
│       │                                   AuditLogRecorderAdapter y AccessLogTypeMapper
│       ├── persistence/                    entidades JPA, repositorios Spring Data, mappers,
│       │                                   adaptadores y LogRetentionPersistenceAdapter
│       └── scheduler/LogRetentionScheduler.java  purga programada con @SchedulerLock
├── mailbox/
│   ├── domain/
│   │   ├── model/                          MailAccount, MailAccountStatus,
│   │   │                                   MailAccountQuery, MailAccountPage,
│   │   │                                   CreateMailAccountCommand,
│   │   │                                   UpdateMailAccountCommand, AuthorizeResult,
│   │   │                                   OAuthState, OAuthTokens, OAuthCallbackResult,
│   │   │                                   OAuthResult, MailMessageQuery, MailMessagePage,
│   │   │                                   MailMessageSummary, MailMessage, MailMessagePart,
│   │   │                                   MailAttachment, MailAccountErrorReasons y
│   │   │                                   excepciones de dominio
│   │   └── port/
│   │       ├── in/                         MailAccountUseCase, MailAccountOAuthUseCase
│   │       └── out/                        MailAccountRepository, MailAccountUsagePort,
│   │                                       TokenCipher, OAuthStateSession,
│   │                                       OAuthRedirectPort, GoogleOAuthPort,
│   │                                       MailboxGateway
│   ├── application/service/                MailAccountService (CRUD/estado con
│   │                                       AuthorizationUseCase y auditoría) y
│   │                                       MailAccountOAuthService (flujo OAuth2 y callback)
│   ├── api/
│   │   ├── MailAccountController.java      /api/v1/mailbox/accounts
│   │   ├── MailOAuthCallbackController.java  callback público de OAuth2
│   │   ├── dto/                            CreateMailAccountRequest, UpdateMailAccountRequest,
│   │   │                                   MailAccountResponse, MailAccountPageResponse,
│   │   │                                   AuthorizationUrlResponse
│   │   └── mapper/MailAccountResponseMapper.java
│   └── infrastructure/
│       ├── config/                          MailboxConfiguration y MailboxSettings
│       ├── crypto/AesGcmTokenCipher.java   cifrado AES-256-GCM de tokens
│       ├── google/                          GoogleOAuthClient y GmailMailboxGateway (REST)
│       ├── oauth/                           HttpSessionOAuthStateStore y
│       │                                   MailboxFrontendRedirects
│       └── persistence/                    entidad JPA, mapper, adaptador y
│                                           MailAccountUsageAdapter
├── users/
│   ├── domain/
│   │   ├── model/                          User (transiciones de estado, withDetails,
│   │   │                                   changeGroup, withLastAccess, withNamesIfMissing),
│   │   │                                   UserStatus, ModuleRole,
│   │   │                                   UserModuleRole, UserVisibleModule, UserQuery,
│   │   │                                   UserPage, UserDetail, UserModuleEntry,
│   │   │                                   UpdateUserCommand y excepciones de dominio
│   │   └── port/
│   │       ├── in/                         InitialAdminUseCase, UserModulesUseCase,
│   │       │                               UserAdministrationUseCase
│   │       └── out/                        UserRepository, UserModuleRoleRepository,
│   │                                       UserNotificationPort
│   ├── application/service/                InitialAdminService, UserVisibleModulesService y
│   │                                       UserAdministrationService (autorización con
│   │                                       AuthorizationUseCase)
│   ├── api/
│   │   ├── UserModulesController.java      GET /api/v1/me/modules
│   │   ├── UserAdministrationController.java  administración de usuarios (/api/v1/users)
│   │   ├── dto/                            MeModuleResponse y DTOs de usuarios
│   │   └── mapper/                         MeModuleResponseMapper y
│   │                                       UserAdministrationResponseMapper
│   └── infrastructure/
│       ├── bootstrap/                      InitialAdminRunner y su configuración
│       ├── config/UserConfiguration.java
│       ├── notification/                   SmtpUserNotificationAdapter (correo SMTP)
│       └── persistence/                    entidades JPA, mappers y adaptadores
└── shared/
    ├── api/
    │   ├── docs/OpenApiConfiguration.java  metadatos, esquema de sesión y endpoints OAuth2
    │   └── error/
    │       ├── ApiException.java           error de API que porta un ErrorCode
    │       ├── ErrorResponse.java
    │       ├── ErrorDetail.java
    │       ├── ErrorCode.java              códigos estables con estado HTTP y mensaje
    │       ├── FieldErrorCode.java         códigos estables de error por campo
    │       ├── FieldErrorDetail.java       detalle de validación por campo con código
    │       ├── GlobalExceptionHandler.java @RestControllerAdvice (incluye 401/403/409)
    │       └── ApiErrorController.java     /error fuera del advice
    └── scheduling/SchedulingConfiguration.java  @EnableScheduling, @EnableSchedulerLock y
                                                 LockProvider JDBC (ShedLock) sobre PostgreSQL
```

`domain` y `application` son Java puro (sin Spring ni JPA) y los puertos de persistencia viven en
`domain/port/out`; las implementaciones JPA y los mappers viven en `infrastructure/persistence`.
Los límites hexagonales se verifican con ArchUnit (`HexagonalArchitectureTest`).

## Requisitos

- JDK 21
- Maven 3.9.16 se descarga y utiliza mediante Maven Wrapper (`./mvnw` / `.\mvnw.cmd`); no depende
  de la instalación local de Maven
- PostgreSQL accesible para arrancar la aplicación (el esquema lo gestiona Flyway)
- Docker para las pruebas de integración con Testcontainers (en este entorno, daemon aislado
  `dind`: `DOCKER_HOST=tcp://dind:2375`)

En Linux/macOS se ejecuta `./mvnw`; en Windows PowerShell, `.\mvnw.cmd`, con los mismos argumentos.

## Configuración y variables de entorno

| Variable / propiedad | Valor | Notas |
|---|---|---|
| `APP_DB_URL` → `spring.datasource.url` | sin valor por defecto | obligatoria; p. ej. `jdbc:postgresql://postgres:5432/appdb` |
| `APP_DB_USERNAME` → `spring.datasource.username` | sin valor por defecto | obligatoria; solo por entorno |
| `APP_DB_PASSWORD` → `spring.datasource.password` | sin valor por defecto | obligatoria; solo por entorno |
| `APP_INITIAL_ADMIN_EMAIL` → `app.initial-admin-email` | vacío por defecto | obligatoria solo si no existe ya un administrador (ver más abajo) |
| `SERVER_PORT` → `server.port` | `8080` | puerto HTTP |
| `spring.application.name` | `app-house-backend` | |
| `spring.jpa.hibernate.ddl-auto` | `validate` | nunca `update`; el esquema lo crea Flyway |
| `spring.jpa.open-in-view` | `false` | |
| `spring.flyway.enabled` | `true` | `locations=classpath:db/migration` |
| `management.endpoints.web.exposure.include` | `health,info` | |
| `management.endpoint.health.probes.enabled` | `true` | grupos `liveness` y `readiness` |
| `springdoc.api-docs.path` | `/v3/api-docs` | |
| `springdoc.api-docs.enabled` / `springdoc.swagger-ui.enabled` | `false` (perfil por defecto) / `true` (perfil `local`) | |
| `GOOGLE_CLIENT_ID` → `spring.security.oauth2.client.registration.google.client-id` | sin valor por defecto | obligatoria; si falta, el arranque falla |
| `GOOGLE_CLIENT_SECRET` → `spring.security.oauth2.client.registration.google.client-secret` | sin valor por defecto | obligatoria; solo por entorno |
| `spring.security.oauth2.client.registration.google.scope` | `openid,email,profile` | |
| `APP_AUTH_ALLOWED_EMAIL_DOMAINS` → `app.auth.allowed-email-domains` | `gmail.com,googlemail.com` | dominios permitidos separados por comas; se normalizan a minúsculas y si queda vacío el arranque falla |
| `APP_FRONTEND_URL` → `app.auth.frontend-url` | obligatoria fuera de `local`; en `local` `http://localhost:4200` | URL base del frontend para las redirecciones de login; debe ser absoluta `http`/`https`, con host, sin usuario/contraseña, query ni fragmento; se recortan espacios y barras finales; si falta o es inválida fuera de `local` el arranque falla |
| `APP_SESSION_COOKIE_SECURE` → `server.servlet.session.cookie.secure` | `true`; `false` por defecto solo en el perfil `local` | `Secure` de la cookie `JSESSIONID`; una variable explícita prevalece sobre el valor del perfil |
| `APP_SESSION_TIMEOUT` → `server.servlet.session.timeout` | `30m` | plazo de inactividad de la sesión, documentado y configurable; la cookie de sesión no lleva `Max-Age` persistente |
| `APP_MAILBOX_OAUTH_REDIRECT_URI` → `app.mailbox.google.redirect-uri` | obligatoria fuera de `local`; en `local` `http://localhost:8080/api/v1/mailbox/oauth/callback` | URL de callback OAuth2 de `mailbox`; debe ser absoluta `http`/`https`, con host y sin credenciales, query ni fragmento; debe coincidir con la registrada en Google Cloud; si falta o es inválida el arranque falla |
| `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` → `app.mailbox.token-encryption-key` | sin valor por defecto | clave AES-256 en Base64 (exactamente 32 bytes) para cifrar el refresh token y, desde HIST-040, la contraseña de procesador de cada filtro (`mail_filter.processor_password_encrypted`) con AES-GCM; solo por entorno; si falta o es inválida el arranque falla sin mostrar su valor; rotarla invalida los tokens y contraseñas existentes (estas quedan como `PROCESSOR_PASSWORD_UNAVAILABLE` hasta reconfigurarlas) y obliga a reconectar |
| `APP_MAILBOX_OAUTH_STATE_TTL` → `app.mailbox.oauth.state-ttl` | `10m` | caducidad del `state` OAuth2 guardado en la sesión; duración positiva (`ms`/`s`/`m`/`h`/`d` o ISO-8601); máximo 5 entradas por sesión con poda de caducadas |
| `server.servlet.session.cookie.http-only` / `same-site` | `true` / `lax` | cookie de sesión `JSESSIONID` (`HttpOnly`, `SameSite=Lax`) |
| `APP_MAIL_HOST` → `spring.mail.host` | `localhost` | host SMTP para los correos de usuarios |
| `APP_MAIL_PORT` → `spring.mail.port` | `25` | puerto SMTP |
| `APP_MAIL_USERNAME` / `APP_MAIL_PASSWORD` | vacíos | credenciales SMTP opcionales; solo por entorno |
| `APP_MAIL_SMTP_AUTH` → `spring.mail.properties.mail.smtp.auth` | `false` | autenticación SMTP |
| `APP_MAIL_STARTTLS` → `spring.mail.properties.mail.smtp.starttls.enable` | `false` | STARTTLS SMTP |
| `APP_MAIL_FROM` → `app.mail.from` | `no-reply@apphouse.local` | remitente de los correos de la aplicación |
| timeouts SMTP (`connectiontimeout`/`timeout`/`writetimeout`) | `5000` ms | fijos en `application.yml` |
| `APP_LOGS_RETENTION_MONTHS` → `app.logs.retention-months` | `12` | meses de retención de `access_log` y `audit_log`; debe ser `> 0` o el arranque falla |
| `APP_LOGS_RETENTION_CRON` → `app.logs.retention-cron` | `0 0 3 * * *` | cron de Spring de la purga programada (diaria a las 03:00 UTC por defecto) |
| `APP_SCHEDULING_LOG_RETENTION_LOCK_AT_MOST_FOR` → `app.scheduling.log-retention.lock-at-most-for` | `10m` | duración máxima del bloqueo ShedLock de la retención; opcional, debe superar la duración esperada de la tarea |
| `APP_SCHEDULING_LOG_RETENTION_LOCK_AT_LEAST_FOR` → `app.scheduling.log-retention.lock-at-least-for` | `1m` | duración mínima del bloqueo ShedLock de la retención; opcional, evita disparos repetidos entre instancias |
| `APP_MAILBOX_SYNC_CRON` → `app.mailbox.sync.cron` | `0 0 4 * * *` | cron de Spring (UTC) de la sincronización programada de correos; opcional |
| `APP_MAILBOX_SYNC_START_DATE` → `app.mailbox.sync.start-date` | vacío | fecha de inicio de la primera carga de cada cuenta; vacío = sin límite; admite `yyyy-MM-dd` (inicio del día UTC) o instante ISO-8601; si es inválida el arranque falla sin mostrar el valor |
| `APP_SCHEDULING_MAIL_SYNC_LOCK_AT_MOST_FOR` → `app.scheduling.mail-sync.lock-at-most-for` | `30m` | duración máxima del bloqueo ShedLock por cuenta (`mail-sync-<accountId>`) durante la sincronización; opcional; debe ser positiva |
| `APP_SCHEDULING_MAIL_SYNC_LOCK_AT_LEAST_FOR` → `app.scheduling.mail-sync.lock-at-least-for` | `0s` | duración mínima del bloqueo por cuenta; opcional; no negativa |
| `APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES` → `app.mail-filters.min-periodicity-minutes` | `5` | periodicidad mínima en minutos que debe tener un filtro (`>= 1`); si es inválida el arranque falla sin mostrar el valor |
| `APP_MAIL_FILTERS_REGEX_MAX_LENGTH` → `app.mail-filters.regex.max-length` | `200` | longitud máxima del patrón de expresión regular del asunto (`>= 1`); si es inválida el arranque falla sin mostrar el valor |
| `APP_MAIL_FILTERS_REGEX_TIMEOUT` → `app.mail-filters.regex.timeout` | `100ms` | tiempo máximo de evaluación de una expresión regular (duración positiva `ms`/`s`/`m`/`h`/`d` o ISO-8601); si es inválida el arranque falla sin mostrar el valor |
| `APP_MAIL_FILTERS_EXECUTION_POLL_CRON` → `app.mail-filters.execution.poll-cron` | `0 * * * * *` | cron de Spring (UTC) del sondeo de filtros activos vencidos; `-` desactiva la tarea programada; opcional |
| `APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS` → `app.mail-filters.execution.max-attempts` | `5` | máximo de intentos por pareja filtro-correo antes de pasar a `FAILED` (`>= 1`); si es inválido el arranque falla sin mostrar el valor |
| `APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY` → `app.mail-filters.execution.retry-base-delay` | `5m` | espera base del primer fallo (positiva); si es inválida el arranque falla sin mostrar el valor |
| `APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY` → `app.mail-filters.execution.retry-max-delay` | `24h` | tope de la espera exponencial (`>= retry-base-delay`); si es inválida el arranque falla sin mostrar el valor |
| `APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_MOST_FOR` / `..._AT_LEAST_FOR` → `app.scheduling.mail-filter-run.lock-at-most-for` / `lock-at-least-for` | `30m` / `0s` | duraciones ShedLock por filtro (`mail-filter-run-<filterId>`) durante la ejecución de filtros; opcionales, la máxima positiva y la mínima no negativa |
| `APP_MAILBOX_ATTACHMENTS_BASE_DIR` → `app.mailbox.attachments.base-dir` | `/data/attachments` | ruta base del volumen persistente de adjuntos; relativa al contenedor, nunca se expone por la API; si está vacía el arranque falla |
| `APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES` → `app.mailbox.attachments.max-size-bytes` | `26214400` (25 MiB) | tamaño máximo de adjunto (`> 0`); si se supera queda `ERROR` con `SIZE_LIMIT_EXCEEDED`; si es inválido el arranque falla sin mostrar el valor |
| `APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT` → `app.mailbox.attachments.download-timeout` | `30s` | tiempo máximo de descarga bajo demanda y de espera del lock (duración positiva); al agotarse responde `504 ATTACHMENT_DOWNLOAD_TIMEOUT`; si es inválido el arranque falla sin mostrar el valor |
| `APP_MAILBOX_ATTACHMENTS_RETENTION_DAYS` → `app.mailbox.attachments.retention-days` | `30` | días de retención de adjuntos descargados antes de purgar el fichero (`> 0`); si es inválido el arranque falla sin mostrar el valor |
| `APP_MAILBOX_ATTACHMENTS_DOWNLOAD_CRON` → `app.mailbox.attachments.download-cron` | `0 0 5 * * *` | cron de Spring (UTC) de la descarga programada de adjuntos de correos que coinciden con filtros activos; opcional |
| `APP_MAILBOX_ATTACHMENTS_RETENTION_CRON` → `app.mailbox.attachments.retention-cron` | `0 30 3 * * *` | cron de Spring (UTC) de la purga programada de adjuntos vencidos; opcional |
| `APP_SCHEDULING_MAIL_ATTACHMENT_DOWNLOAD_LOCK_AT_MOST_FOR` / `..._AT_LEAST_FOR` → `app.scheduling.mail-attachment-download.lock-at-most-for` / `lock-at-least-for` | `30m` / `0s` | duraciones ShedLock por cuenta (`mail-attachment-account-<accountId>`) durante la descarga programada; opcionales |
| `APP_SCHEDULING_MAIL_ATTACHMENT_RETENTION_LOCK_AT_MOST_FOR` / `..._AT_LEAST_FOR` → `app.scheduling.mail-attachment-retention.lock-at-most-for` / `lock-at-least-for` | `10m` / `1m` | duraciones ShedLock de la tarea `mail-attachment-retention`; opcionales |

Las credenciales de la base de datos, las de Google, las credenciales SMTP y el email del
administrador inicial se leen **solo** de variables de entorno: no hay secretos en el código ni en
la configuración versionada. `.env` está ignorado por Git; `.env.example` documenta los nombres de
las variables sin valores reales. Las pruebas usan credenciales ficticias de client Google en
`src/test/resources/application.properties`, no contactan con Google y apuntan el SMTP a un puerto
no alcanzable salvo en las pruebas de correo, que usan un servidor SMTP simulado local.

`docker-compose.yml` exige `APP_DB_USERNAME` y `APP_DB_PASSWORD` (falla si faltan) y construye
`APP_DB_URL` contra el servicio `postgres`.

## Persistencia y migraciones Flyway

El proyecto declara `spring-boot-starter-flyway` (autoconfiguración de Flyway en Spring Boot 4) y
`flyway-database-postgresql`. Al arrancar, Flyway aplica las migraciones versionadas de
`src/main/resources/db/migration` antes de que Hibernate valide el esquema (`ddl-auto: validate`):

- `V1__create_access_model.sql`: crea tablas, claves, restricciones e índices.
- `V2__seed_access_reference_data.sql`: datos semilla idempotentes (`ON CONFLICT DO NOTHING`).
- `V3__add_optimistic_lock_version.sql`: añade `version INTEGER NOT NULL DEFAULT 0` a `app_user`,
  `app_group` y `app_module` para el bloqueo optimista (`@Version` en JPA).
- `V4__create_access_and_audit_logs.sql`: crea `access_log` y `audit_log` (append-only, sin claves
  foráneas) con sus índices; `audit_log.previous_value`/`new_value` son `JSONB`.
- `V5__add_mailbox_and_mail_filters_modules.sql`: da de alta de forma idempotente los módulos de
  negocio `mailbox` y `mail-filters`, activos, con nombre y descripción.
- `V6__grant_admin_roles_for_new_modules.sql`: concede `ADMIN` en `mailbox` y `mail-filters` a
  los usuarios `APPROVED` que ya eran `ADMIN` de `users`, sin pisar roles preexistentes.
- `V7__create_shedlock_table.sql`: crea la tabla `shedlock` del bloqueo distribuido ShedLock.
- `V8__create_mail_account.sql`: crea `mail_account` con FK `group_id` a `app_group`
  (`ON DELETE RESTRICT`), check de `status` (`PENDING_AUTH`, `CONNECTED`, `ERROR`, `DISABLED`),
  índice por `group_id` e índice único parcial `lower(email)` para emails no nulos.
- `V9__create_mail_sync_tables.sql`: crea `mail_message`, `mail_attachment` y `mail_sync_state`
  con sus FK (`mail_message.account_id` → `mail_account.id` `ON DELETE RESTRICT`;
  `mail_attachment.message_id` → `mail_message.id` `ON DELETE CASCADE`;
  `mail_sync_state.account_id` → `mail_account.id` `ON DELETE CASCADE`), checks de estado, tamaño
  y contador de nuevos, únicos `(account_id, gmail_message_id)` y `(message_id, part_id)` e
  índices de listado (`account_id, received_at DESC, id DESC`) y de adjuntos (`message_id`).
- `V10__create_mail_filter.sql`: crea `mail_filter` con FK `account_id` → `mail_account.id`
  (`ON DELETE RESTRICT`), checks de periodicidad (`>= 1`) y formato de `processor_code`
  (`^[A-Z][A-Z0-9_]{0,63}$`), índice único parcial `(account_id, lower(name))` para filtros no
  eliminados e índices `account_id` y `(account_id, active)` parcial.
- `V11__add_mail_attachment_download_fields.sql`: añade `error_reason VARCHAR(500)` a
  `mail_attachment` (nulo salvo en estado `ERROR`, con código breve sin contenido) y el índice
  `ix_mail_attachment_status_downloaded_at (status, downloaded_at)` para la retención.
- `V12__create_mail_filter_execution.sql`: crea `mail_filter_run` (id identity, `filter_id` FK
  `RESTRICT`, `started_at`/`finished_at` `TIMESTAMPTZ`, `trigger_type` con CHECK
  `SCHEDULED|MANUAL`, `actor_id` coherente con el trigger, `processed_count`/`error_count` con
  CHECK `>= 0` y `error_count <= processed_count`, `result` con CHECK `SUCCESS|PARTIAL|FAILED`
  coherente con `finished_at`, índices por filtro/fecha y único parcial
  `ux_mail_filter_run_filter_running` de un run en curso por filtro) y `mail_filter_execution`
  (PK compuesta `(filter_id, message_id)`, FKs `RESTRICT` a `mail_filter` y `mail_message`,
  `status` con CHECK `PENDING|PROCESSED|ERROR|FAILED`, `attempts >= 0`, `last_error` ≤500,
  `last_attempt_at`/`next_attempt_at`/`processed_at`, CHECK de `processed_at` solo en `PROCESSED`
  e índices por filtro/estado, vencimiento y mensaje).
- `V13__add_mail_account_description.sql`: añade `description VARCHAR(500)` nullable a
  `mail_account`; no modifica la definición de `email` ni migra datos (RSK-240).
- `V14__add_mail_sync_state_attachments_reconciled_at.sql`: añade
  `attachments_reconciled_at TIMESTAMPTZ` nullable a `mail_sync_state` como marca de la
  reconciliación única de adjuntos por cuenta; no modifica otras tablas ni restricciones.
- `V15__add_mail_filter_processor_password.sql`: añade `processor_password_encrypted TEXT`
  nullable a `mail_filter` (AES-256-GCM con `APP_MAILBOX_TOKEN_ENCRYPTION_KEY`); sin migración de
  datos existentes (los filtros previos quedan sin contraseña).
- `V16__create_invoice_tables.sql`: crea `invoice` e `invoice_line` con FK `RESTRICT` a grupos,
  correos, adjuntos y filtros, checks de proveedor/tipo/moneda/días/periodo y de tipo de línea,
  restricción única `(owner_group_id, supplier_code, invoice_number)`, índice
  `(owner_group_id, issue_date DESC)` y `(invoice_id, sort_order, id)`.
- `V17__add_invoices_module.sql`: da de alta el módulo de negocio `invoices` activo de forma
  idempotente y concede `ADMIN` sobre `invoices` a los usuarios `APPROVED` que ya eran `ADMIN` de
  `users` (mismo patrón que `V6`), sin pisar roles preexistentes.
- `V18__add_aqualia_invoice_model.sql`: añade columnas nullables `issuer_name`, `issuer_tax_id`,
  `document_number` y `payment_total_amount` a `invoice`; amplía los `CHECK` de proveedor
  (`IBERDROLA`, `AQUALIA`), tipo de factura (`ELECTRICITY`, `WATER`, `WASTE`) y tipo de línea (15 de
  Iberdrola más `WATER_CONSUMPTION`, `METER_CANON`, `SUPPLY_CONNECTION`, `WATER_SUBTOTAL`,
  `WATER_VAT`, `WATER_TOTAL`, `WASTE_COLLECTION`, `WASTE_TOTAL` y `TOTAL_TO_PAY`); añade
  `limit_quantity`, `tax_base_amount`, `vat_rate` (CHECK 0..100 si no es nulo), `vat_amount` y
  `total_amount` a `invoice_line`; crea `water_invoice_detail` uno a uno con la factura del agua.
  No migra datos existentes.

Tablas:

| Tabla | Claves y restricciones |
|---|---|
| `app_group` | `id`; `name` y `description`; `parent_id` FK a `app_group` (nulo solo en el grupo raíz); `created_at`; `version` entero obligatorio (inicial `0`, bloqueo optimista). Nombre único entre hermanos (índices únicos parciales por `parent_id`) y un único grupo raíz; índice en `parent_id`. |
| `app_module` | `id`; `code` único y estable; `name`; `description`; `active`; `version` entero obligatorio (inicial `0`, bloqueo optimista). |
| `app_user` | `id`; `email` único con índice único sobre `lower(email)`; `first_name`; `last_name`; `status` con CHECK `PENDING | APPROVED | REJECTED | DISABLED`; `group_id` FK a `app_group` (un usuario pertenece como máximo a un grupo; nulo hasta la aprobación); `created_at`; `approved_at`; `last_access_at`; `version` entero obligatorio (inicial `0`, bloqueo optimista); índice en `group_id`. |
| `user_module_role` | PK `(user_id, module_id)`; FKs a `app_user` y `app_module`; `role` con CHECK `NO_ACCESS | READER | ADMIN`; índice en `module_id`. La ausencia de fila equivale a `NO_ACCESS`. |
| `access_log` | `id` identity PK; `user_id` (nulo si el email no está registrado), `email`, `event_type` (`LOGIN_OK`, `LOGIN_DENIED_*`, `LOGIN_FAILED`, `LOGOUT`), `occurred_at` `TIMESTAMPTZ`, `ip`, `user_agent`; índices `(occurred_at DESC, id DESC)`, `user_id` y `event_type`. Append-only y sin FK. |
| `audit_log` | `id` identity PK; `actor_id`, `action`, `entity_type`, `entity_id`, `group_id`, `previous_value` y `new_value` `JSONB`, `occurred_at` `TIMESTAMPTZ`; índices `(occurred_at DESC, id DESC)`, `actor_id`, `action`, `group_id` y `(entity_type, entity_id)`. Append-only y sin FK. |
| `shedlock` | `name` `VARCHAR(64)` PK; `lock_until`, `locked_at` `TIMESTAMP` y `locked_by` `VARCHAR(255)`, todos obligatorios. Almacena los bloqueos distribuidos de las tareas programadas. |
| `mail_account` | `id` identity PK; `name` (`VARCHAR(120)`); `email` (`VARCHAR(320)`, obligatorio en dominio y API desde HIST-037, columna nullable por compatibilidad con cuentas legadas; normalizado a minúsculas) con índice único parcial sobre `lower(email)` para emails no nulos; `description` (`VARCHAR(500)` nullable, añadida en `V13`, opcional); `group_id` FK a `app_group` (`ON DELETE RESTRICT`); `status` con CHECK `PENDING_AUTH | CONNECTED | ERROR | DISABLED`; `refresh_token_encrypted` `TEXT` (AES-256-GCM, nunca texto plano); `connected_at`, `last_error_at` `TIMESTAMPTZ`; `last_error_message` `VARCHAR(500)` con un código estable de motivo; `created_at`; `version` entero obligatorio (inicial `0`, bloqueo optimista); índice en `group_id`. |
| `mail_message` | `id` identity PK; `account_id` FK a `mail_account` (`ON DELETE RESTRICT`); `gmail_message_id` `VARCHAR(255)`; `thread_id`; `sender` (`VARCHAR(1000)`); `recipients` `TEXT` con la lista unida por `, `; `subject` (`VARCHAR(1000)`); `received_at` y `read_at` `TIMESTAMPTZ` obligatorios; `has_attachments` booleano (falso por defecto); `snippet` (`VARCHAR(1000)`); nunca guarda el cuerpo; único `(account_id, gmail_message_id)` e índice `(account_id, received_at DESC, id DESC)`. |
| `mail_attachment` | `id` identity PK; `message_id` FK a `mail_message` (`ON DELETE CASCADE`); `part_id` `VARCHAR(255)` obligatorio y estable; `gmail_attachment_id` `VARCHAR(500)` solo informativo y opcional; `filename`, `mime_type`, `size_bytes` con CHECK `>= 0`, `sha256` `CHAR(64)` nulo hasta descargar, `local_path` (relativo al directorio base desde V11) y `downloaded_at` nulos hasta descargar; `error_reason` `VARCHAR(500)` añadido en V11 (nulo salvo en `ERROR`); `status` con CHECK `NOT_DOWNLOADED | DOWNLOADED | PURGED | ERROR`; único `(message_id, part_id)`, índice en `message_id` e índice `(status, downloaded_at)` para retención. |
| `mail_sync_state` | `account_id` PK y FK a `mail_account` (`ON DELETE CASCADE`); `watermark` `TIMESTAMPTZ` opcional; `last_sync_at` `TIMESTAMPTZ` obligatorio; `result` con CHECK `SUCCESS | PARTIAL | FAILED`; `new_messages_count` entero con CHECK `>= 0`; `attachments_reconciled_at` `TIMESTAMPTZ` nullable añadido en V14 (marca de reconciliación única de adjuntos por cuenta; se conserva en sincronizaciones posteriores y fallidas). Una fila por cuenta, creada/actualizada al sincronizar. |
| `mail_filter` | `id` identity PK; `account_id` FK a `mail_account` (`ON DELETE RESTRICT`); `name` (`VARCHAR(120)`); `description` (`VARCHAR(500)` nulable); `criteria` `JSONB` con al menos un criterio; `processor_code` (`VARCHAR(64)` con CHECK `^[A-Z][A-Z0-9_]{0,63}$`); `periodicity_minutes` con CHECK `>= 1`; `active` (falso al crear); `deleted` (borrado lógico); `created_at` `TIMESTAMPTZ`; `version` entero obligatorio (inicial `0`, bloqueo optimista); índice único parcial `(account_id, lower(name))` donde `deleted = FALSE`, índices `account_id` e `(account_id, active)` parcial. El grupo propietario es siempre el de la cuenta y no se almacena. |
| `mail_filter_run` | `id` identity PK; `filter_id` FK a `mail_filter` (`ON DELETE RESTRICT`); `started_at` `TIMESTAMPTZ`; `finished_at` y `result` nulos mientras el run está en curso y ambos fijados al terminar; `trigger_type` con CHECK `SCHEDULED | MANUAL`; `actor_id` nulo en `SCHEDULED` y obligatorio en `MANUAL` (sin FK para conservar histórico); `processed_count` y `error_count` con CHECK `>= 0` y `error_count <= processed_count`; `result` con CHECK `SUCCESS | PARTIAL | FAILED`; índices `ix_mail_filter_run_filter_started (filter_id, started_at DESC, id DESC)` y único parcial `ux_mail_filter_run_filter_running (filter_id) WHERE finished_at IS NULL`. |
| `mail_filter_execution` | PK compuesta `(filter_id, message_id)`; FKs `RESTRICT` a `mail_filter` y `mail_message`; `status` con CHECK `PENDING | PROCESSED | ERROR | FAILED`; `attempts` con CHECK `>= 0`; `last_error` (`VARCHAR(500)` nulo o no vacío, sin contenido del correo); `last_attempt_at`, `next_attempt_at` y `processed_at` `TIMESTAMPTZ` con CHECK de `processed_at` obligatorio solo en `PROCESSED` y nulo en el resto; índices `(filter_id, status)`, `(filter_id, next_attempt_at)` parcial para `PENDING`/`ERROR` e índice por `message_id`. |
| `invoice` | `id` identity PK; `owner_group_id` FK `RESTRICT` a `app_group`; `supplier_code` (`VARCHAR(32)`, CHECK `IBERDROLA`/`AQUALIA`); `invoice_type` (`VARCHAR(32)`, CHECK `ELECTRICITY`/`WATER`/`WASTE`); `invoice_number` (`VARCHAR(64)`); `document_number` (`VARCHAR(64)`, nullable, común a las facturas de agua y basura de un mismo PDF); `holder_name`, `supply_address`, `issuer_name` (`VARCHAR(255)`), `issuer_tax_id` (`VARCHAR(32)`), `contracted_plan`, `contract_number`; `peak_power_kw`/`valley_power_kw` `NUMERIC(10,3)`; `billing_period_start`/`billing_period_end` con CHECK `inicio <= fin` si ambos existen; `billed_days` con CHECK `>= 0`; `issue_date` obligatoria; `expected_payment_date`; importes `NUMERIC(12,2)` (`energy_amount`, `energy_discount_amount`, `regulated_charges_amount`, `services_other_amount`, `vat_amount`, `payment_total_amount` y `total_amount` obligatorio); `currency` (`VARCHAR(3)`, CHECK `^[A-Z]{3}$`); `source_message_id`/`source_attachment_id`/`source_filter_id` FK `RESTRICT` a `mail_message`/`mail_attachment`/`mail_filter`; `created_at` `TIMESTAMPTZ`; única `ux_invoice_owner_supplier_number (owner_group_id, supplier_code, invoice_number)` e índice `ix_invoice_owner_issue_date (owner_group_id, issue_date DESC)`. |
| `invoice_line` | `id` identity PK; `invoice_id` FK a `invoice` (`ON DELETE CASCADE`); `line_type` (`VARCHAR(32)`, CHECK con los 15 códigos de Iberdrola y los 9 nuevos: `WATER_CONSUMPTION`, `METER_CANON`, `SUPPLY_CONNECTION`, `WATER_SUBTOTAL`, `WATER_VAT`, `WATER_TOTAL`, `WASTE_COLLECTION`, `WASTE_TOTAL`, `TOTAL_TO_PAY`); `concept` (`VARCHAR(255)`); `quantity` `NUMERIC(12,3)`; `unit`; `unit_price` `NUMERIC(12,6)`; `discount_percent` `NUMERIC(6,3)` con CHECK entre 0 y 100 si no es nulo; `limit_quantity` `NUMERIC(12,3)`; `tax_base_amount`/`vat_amount`/`total_amount` `NUMERIC(12,2)`; `vat_rate` `NUMERIC(6,3)` con CHECK entre 0 y 100 si no es nulo (0 = exento); `amount` `NUMERIC(12,2)` obligatorio; `period_end_date`; `sort_order` con CHECK `>= 0`; índice `ix_invoice_line_invoice_order (invoice_id, sort_order, id)`. |
| `water_invoice_detail` | `invoice_id` PK y FK a `invoice` (`ON DELETE CASCADE`); detalle 1:1 de la factura del agua: `billing_period_label`, `meter_number`, `caliber`, `max_flow_m3h`, `meter_type`, `previous_reading` y `previous_reading_date`, `current_reading` y `current_reading_date`, `consumption_m3`, `reading_type`, `billed_days` (CHECK `>= 0`), `tariff`, `category`, `main_activity`, `users` (CHECK `>= 0`), `average_daily_consumption_m3` y `average_daily_amount`. |

Semilla (`V2`): grupo raíz `Root` y módulos del sistema `users`, `groups`, `modules` y
`access-logs`. `V5` añade los módulos de negocio `mailbox` y `mail-filters`; `V17` añade
`invoices`.

La consulta del subárbol de grupos es una CTE recursiva PostgreSQL (`WITH RECURSIVE`) que devuelve
el propio grupo y todos sus descendientes; la comprobación de ciclos se hace en el dominio
(`Group.changeParent`) y la orquesta `GroupHierarchyService` (caso de uso `GroupHierarchyUseCase`).

## Catálogo de módulos y módulos visibles

Los módulos se dan de alta **exclusivamente por migraciones Flyway** (los cuatro del sistema en
`V2` y los de negocio `mailbox` y `mail-filters` en `V5`); la API no crea ni borra módulos
(`POST` y `DELETE` responden `405 METHOD_NOT_ALLOWED`). El
`code` es inmutable y solo se editan `name` (`@NotBlank`, máximo 120), `description` (máximo 500,
opcional) y `active` mediante `PUT` con la `version` leída previamente.

- **Declaración en código**: `DeclaredModule` (`modules.domain.model`) es la única fuente de los
  módulos conocidos y de su carácter de sistema: `users`, `groups`, `modules` y `access-logs` son
  de sistema; `mailbox`, `mail-filters` e `invoices` son de negocio (pueden desactivarse).
  `InitialAdminService` y la comprobación de rol usan el enum en lugar de literales.
- **Verificación al arranque**: `ModuleCatalogVerifier` (`ApplicationRunner` con orden preferente
  sobre `InitialAdminRunner`) comprueba que todos los valores de `DeclaredModule` existen en
  `app_module`; si falta alguno el arranque falla con un mensaje que enumera los códigos ausentes
  (`Missing modules declared in code: [...]`). No modifica datos y es idempotente. Todo módulo
  futuro referenciado en código debe añadirse a `DeclaredModule` y a una migración.
- **Roles (motor de autorización, HIST-015)**:
  `GET /api/v1/modules` y `GET /api/v1/modules/{code}` requieren usuario `APPROVED` y rol `READER`
  o `ADMIN` sobre el módulo `modules`; `PUT /api/v1/modules/{code}` exige `ADMIN`. Usuario no
  aprobado o inexistente responde `401 UNAUTHENTICATED`; ausencia de fila, `NO_ACCESS` o módulo
  inactivo responde `404 RESOURCE_NOT_FOUND`. La comprobación delega en `AuthorizationUseCase`
  (ver [Autorización](#autorización)).
- **Módulos del sistema**: intentar desactivar (`active: false`) cualquiera de `users`, `groups`,
  `modules` o `access-logs` responde `409 SYSTEM_MODULE_PROTECTED`. Los módulos de negocio pueden
  desactivarse y reactivarse.
- **Visibilidad de inactivos**: `GET /api/v1/modules` y `GET /api/v1/modules/{code}` muestran todos
  los módulos, incluidos los inactivos, a quien tiene rol en `modules` (para poder reactivarlos);
  `GET /api/v1/me/modules` devuelve solo los módulos activos con rol `READER`/`ADMIN` del usuario
  autenticado `APPROVED`, junto con su `role`, ocultando los inactivos aunque tenga rol
  `READER`/`ADMIN` (ADR-014, RSK-001 de DESIGN-012). Ambos listados se ordenan por `code`.
- **Bloqueo optimista**: `PUT` exige `version` en el cuerpo (si falta, `400 VALIDATION_ERROR` con
  `fieldErrors[].code = REQUIRED`), guarda con la versión recibida y devuelve la nueva versión;
  si está obsoleta responde `409 OPTIMISTIC_LOCK_CONFLICT`. El `PUT` requiere sesión y CSRF
  (`XSRF-TOKEN` + `X-XSRF-TOKEN`), como el resto de operaciones de escritura.

## Autorización

El módulo `authorization` (HIST-015, ADR-017) centraliza los permisos efectivos. `AuthorizationService`
es Java puro y resuelve en **cada petición** desde los repositorios (usuario, módulo, roles y
subárbol), sin caché: un cambio de rol, grupo o estado se aplica en la siguiente petición sin nuevo
login. La precedencia es:

1. **Sesión y usuario (401)**: sesión autenticada y usuario existente en estado `APPROVED`; si no,
   `401 UNAUTHENTICATED` uniforme. `ApprovedUserFilter` revalida el usuario en cada petición no
   pública (excluye `/api/v1/ping`, flujo OAuth2/login, `/actuator/health/**`, `/error`,
   `/v3/api-docs/**` y `/swagger-ui/**`) y delega en el `@RestControllerAdvice`; no limpia la sesión,
   de modo que un usuario rehabilitado recupera el acceso sin nuevo login.
2. **Acceso al módulo (404)**: en operaciones por módulo, módulo inexistente o inactivo, sin fila de
   rol o con `NO_ACCESS` → `404 RESOURCE_NOT_FOUND`.
3. **Alcance del elemento o grupo (404)**: el grupo propietario debe estar en el subárbol visible del
   actor; los elementos sin grupo solo son visibles si el alcance incluye la raíz (usuario sin
   grupo o grupo inexistente → sin alcance). Se comprueba antes que el rol de escritura.
4. **Rol de escritura (403)**: leer permite `READER`/`ADMIN`; escribir exige `ADMIN`. Un `READER`
   escribiendo dentro de su alcance recibe `403 FORBIDDEN`.
5. **Reglas de negocio propias**: validación, estado, versión y códigos `409` específicos (incluido
   `GROUP_MOVE_OUT_OF_SCOPE` al mover un grupo a un destino existente fuera del subárbol).

Regla por módulo y operación (`ModulePolicy`): `modules` tiene alcance `GLOBAL` (catálogo sin grupos);
`users`, `groups`, `access-logs` y los módulos futuros tienen alcance `GROUP_SUBTREE`. Como única
excepción de lectura, `GET /api/v1/groups/tree` (HIST-028) autoriza `groups` y, si el actor no tiene
acceso a ese módulo, intenta `users` con la misma política `GROUP_SUBTREE`; el árbol resultante es
siempre el subárbol visible del actor y no habilita escritura de grupos ni el listado plano. El filtro de
subárbol es reutilizable: `GroupScopeSpecification.withinScope(...)` para consultas JPA (usado por
`UserSpringDataRepository`/`UserPersistenceAdapter`) y `ScopeFilter.byGroup(...)` en memoria; ambos
aplican la misma condición (grupo visible, o sin grupo si el alcance incluye la raíz). Los
controladores traducen las excepciones de autorización a las respuestas uniformes `401`/`404`/`403`.
En `users`, `groups` y `modules` los códigos HTTP cambian respecto a versiones anteriores: no
aprobado → `401` (antes `403`), sin rol/`NO_ACCESS`/módulo inactivo o fuera de alcance → `404`
(antes `403` en lecturas), y `403` queda para escritura sin `ADMIN` en alcance (`FORBIDDEN`) o
token CSRF ausente/inválido (`CSRF_TOKEN_INVALID`). El login rechazado ya no responde `403` JSON:
redirige `302` al frontend (HIST-017).

## Registro de accesos y auditoría (HIST-016)

El módulo `audit` (dominio y aplicación Java puro, ADR-018) registra dos históricos append-only
sin claves foráneas y los expone bajo el módulo `access-logs`:

- **`access_log`**: cada intento de acceso con `email`, `occurred_at`, `ip` y `user_agent`.
  Tipos estables: `LOGIN_OK`, `LOGIN_DENIED_PENDING`, `LOGIN_DENIED_REJECTED`,
  `LOGIN_DENIED_DISABLED`, `LOGIN_DENIED_DOMAIN`, `LOGIN_DENIED_EMAIL_NOT_VERIFIED`,
  `LOGIN_FAILED` y `LOGOUT`. Los denegados llevan el motivo correspondiente; `PROFILE_INCOMPLETE`
  y los fallos del proveedor OAuth2 se registran como `LOGIN_FAILED` (RSK-117); en un fallo del
  proveedor sin identidad el `email` es nulo (RSK-119). El login correcto actualiza
  `app_user.last_access_at`. La IP es la de la conexión (`getRemoteAddr()`, sin confiar en
  `X-Forwarded-For`, RSK-123) y el user agent se trunca a 512 caracteres; la IP a 45.
- **`audit_log`**: cada acción administrativa de usuarios, grupos y módulos con `actor_id`,
  `action`, `entity_type`, `entity_id`, `group_id` (grupo que gobierna la visibilidad),
  `previous_value` y `new_value` en JSONB y `occurred_at`. El catálogo de códigos, campos y
  significado de `group_id` está en [`docs/api/audit-actions.md`](../docs/api/audit-actions.md).
- **Puerto reutilizable**: `AuditLogRecorder` (`audit.domain.port.out`) acepta `AuditEvent` y
  cualquier código `^[A-Z][A-Z0-9_]{0,63}$`; las historias futuras registran sus acciones con este
  puerto y documentan sus códigos sin cambiar el esquema. Ningún registro incluye tokens,
  contraseñas, códigos de autorización ni email en los valores de auditoría.
- **Tolerancia a fallos (CA6)**: los adaptadores `AccessEventPublisherAdapter` y
  `AuditLogRecorderAdapter` capturan cualquier `RuntimeException`, dejan `log.error` con el
  tipo/acción y la causa (sin datos sensibles) y no relanzan; los servicios administrativos
  registran la auditoría después de persistir la operación, de modo que un fallo del registro
  nunca impide el login, el logout ni la operación administrativa.
- **Consulta y alcance**: `GET /api/v1/access-logs` y `GET /api/v1/audit-logs` requieren rol
  `READER` o `ADMIN` sobre `access-logs` y alcance disponible (`AuthorizationUseCase`). En
  `access_log` la visibilidad se calcula con el grupo actual del usuario (`app_user.group_id` en
  el subárbol del actor, RSK-118); los eventos sin usuario o de usuarios sin grupo, y las
  auditorías con `group_id` nulo (`MODULE_UPDATED` o usuarios sin grupo), solo los ve quien tiene
  alcance sobre la raíz. `audit_log` filtra con `GroupScopeSpecification.withinScope`. Filtros
  opcionales `userId`, `type`/`action`, `from` y `to` (inclusivos, ISO-8601), paginación `page`
  (`>= 0`, defecto `0`) y `size` (`1..100`, defecto `20`); orden `occurred_at DESC, id DESC`.
  Sin sesión o usuario no aprobado → `401 UNAUTHENTICATED`; sin rol, `NO_ACCESS`, módulo
  inactivo o sin alcance → `404 RESOURCE_NOT_FOUND`; parámetros inválidos o `from > to` →
  `400 VALIDATION_ERROR`; fecha no ISO-8601 → `400 MALFORMED_REQUEST`.
- **Retención**: `LogRetentionScheduler` se ejecuta según `app.logs.retention-cron` (por defecto
  diario a las 03:00), está protegido por el bloqueo distribuido ShedLock `log-retention`
  (HIST-018) y llama a `LogRetentionUseCase.purge()`, que calcula en UTC
  `now - app.logs.retention-months` (por defecto 12) y borra en una transacción
  `occurred_at < corte` en `access_log` y después en `audit_log`. Los borrados son condicionales,
  idempotentes y seguros ante dos ejecuciones concurrentes (RSK-121). Un valor de meses `<= 0`
  falla al arrancar.

## Tareas programadas y bloqueo distribuido (HIST-018)

La planificación y el bloqueo distribuido se habilitan en un único punto compartido,
`shared.scheduling.SchedulingConfiguration` (`@EnableScheduling` y
`@EnableSchedulerLock(defaultLockAtMostFor = "10m")`); `AuditConfiguration` ya no habilita la
planificación. El `LockProvider` es `JdbcTemplateLockProvider` de ShedLock 7.12.0 sobre la tabla
`shedlock` (`V7`) con `usingDbTime()`, es decir, hora UTC de PostgreSQL; no se usa Redis ni otra
infraestructura. Dos instancias que disparan la misma tarea solo ejecutan una: la otra omite ese
disparo mientras el bloqueo siga vigente.

Convención para cada tarea (reutilizable por futuras tareas de sincronización, retención o
filtros):

- Propiedades en `application.yml` con override opcional por variable de entorno:
  `app.scheduling.<tarea>.lock-at-most-for` y `app.scheduling.<tarea>.lock-at-least-for`.
- Método anotado con `@SchedulerLock(name = "<nombre único>", lockAtMostFor =
  "${app.scheduling.<tarea>.lock-at-most-for}", lockAtLeastFor =
  "${app.scheduling.<tarea>.lock-at-least-for}")`; el `lockAtMostFor` debe superar la duración
  máxima esperada de la tarea y el `lockAtLeastFor` evita disparos repetidos entre instancias
  (RSK-129).
- La retención usa `name = "log-retention"`, `lock-at-most-for` `10m` (variable
  `APP_SCHEDULING_LOG_RETENTION_LOCK_AT_MOST_FOR`) y `lock-at-least-for` `1m` (variable
  `APP_SCHEDULING_LOG_RETENTION_LOCK_AT_LEAST_FOR`).

## Administrador inicial

`InitialAdminRunner` (`ApplicationRunner`) ejecuta `InitialAdminUseCase` dentro de una única
transacción (`TransactionTemplate`) al arrancar:

- Si ya existe una fila de rol `ADMIN` sobre el módulo `users`, no hace nada (idempotente, no
  duplica ni modifica datos). La comprobación es por rol, aunque el usuario esté deshabilitado
  (RSK-004 de DESIGN-009).
- En caso contrario exige `APP_INITIAL_ADMIN_EMAIL` no vacía y con formato válido; si falta o es
  inválida, el arranque falla con un mensaje claro que cita la variable.
- Falla si ya existe un usuario con ese email sin ser administrador, o si faltan el grupo raíz o los
  módulos semilla.
- Crea un usuario `APPROVED` con el email normalizado (trim + minúsculas), nombre y apellidos
  vacíos, en el grupo raíz, con fecha de alta y de aprobación, y le asigna rol `ADMIN` sobre todos
  los módulos presentes en el arranque (los cuatro del sistema y `mailbox` y `mail-filters`). En su
  primer login correcto con Google, nombre y apellidos se completan desde la identidad del
  proveedor; si ya están informados no se sobrescriben.
- Sobre bases de datos existentes, `V6` concede `ADMIN` en `mailbox` y `mail-filters` a los
  usuarios `APPROVED` que ya eran `ADMIN` de `users`; ambos caminos son idempotentes y no pisan
  roles preexistentes.


## Autenticación con Google OAuth2/OIDC y sesión

Mecanismo: **sesión HTTP en servidor** (`JSESSIONID`), según `docs/adr/ADR-006.md` (no JWT). El
dominio `auth` es hexagonal: los casos de uso y puertos son Java puro y la seguridad OAuth2,
sesión, CSRF y API viven en infraestructura/API.

Flujo de login:

1. `GET /oauth2/authorization/google` (público) inicia OIDC contra Google con `openid,email,profile`.
2. `GET /login/oauth2/code/google` (público) recoge el callback. `GoogleIdentityMapper` extrae de
   los claims OIDC `email`, `email_verified` (booleano o texto `"true"`), `given_name`,
   `family_name` y `sub`; no confía en otros atributos.
3. `GoogleAuthenticationService` valida, en este orden: email verificado, dominio permitido
   (comparación exacta sin distinguir mayúsculas), nombres y apellidos no vacíos, y busca el
   usuario por email normalizado. Si no existe lo crea en `PENDING` (email, nombre, apellidos,
   `createdAt`, sin grupo ni aprobación) y lo guarda **sin transacción que pueda revertirlo** antes
   de denegar; después publica el evento `DENIED` y lanza `AuthAccessDeniedException`.
4. Solo un usuario `APPROVED` completa el login: si sus nombres y apellidos estaban vacíos (como el
   administrador inicial), los completa con los de Google sin sobrescribir los ya informados y
   actualiza `lastAccessAt` en un único guardado; guarda el `SecurityContext` en la sesión
   (principal con el email normalizado) y redirige `302` a `APP_FRONTEND_URL`
   (`app.auth.frontend-url`; obligatoria fuera de `local` y `http://localhost:4200` por defecto en
   `local`; debe ser `http`/`https` absoluta, con host, sin credenciales, query ni fragmento).
5. Cualquier rechazo (email no verificado, dominio no permitido, perfil incompleto, usuario
   `PENDING`, `REJECTED` o `DISABLED`) limpia el contexto, invalida la sesión existente, caduca la
   cookie `JSESSIONID` y redirige `302` a `${APP_FRONTEND_URL}/login?error=<código>`, con
   `PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED` o `ERROR`. Nunca
   se expone el motivo interno ni el email; el motivo viaja al evento de dominio y al código de
   error de la redirección. Los parámetros de la petición (`redirect`, `returnUrl`, etc.) no
   alteran el destino: la redirección solo concatena la URL base configurada y un código de una
   enumeración cerrada. Los fallos del proveedor/estado OAuth2 publican `FAILED`, limpian la sesión
   y redirigen `302` a `${APP_FRONTEND_URL}/login?error=ERROR`.

Sesión, cookies y CSRF:

- La sesión se guarda en memoria del contenedor (se pierde al reiniciar y no se comparte entre
  réplicas; despliegue de una instancia, RSK-001 de DESIGN-010).
- Cookie `JSESSIONID` con `HttpOnly=true`, `SameSite=Lax` y `Secure` configurable
  (`APP_SESSION_COOKIE_SECURE`; `true` por defecto en cualquier perfil salvo `local`, que por
  defecto es `false`; una variable explícita prevalece). No lleva `Max-Age` persistente: caduca al
  cerrar el navegador o por inactividad en servidor, con plazo configurable
  (`APP_SESSION_TIMEOUT`, `30m` por defecto) mapeado a `server.servlet.session.timeout`.
- CSRF activo con `CookieCsrfTokenRepository.withHttpOnlyFalse()` (`XSRF-TOKEN` en cookie legible
  por JavaScript y `X-XSRF-TOKEN` en cabecera) y `CsrfTokenRequestAttributeHandler` con atributo de
  petición desactivado, de modo que la cookie se emite en cada petición, incluidas las `GET`. Se
  usa el matcher por defecto de Spring Security: protege todos los métodos no seguros (`POST`,
  `PUT`, `PATCH`, `DELETE`, etc.) en todas las rutas, incluidas las que no están bajo
  `/api/v1/**`; `GET`, `HEAD`, `OPTIONS` y `TRACE` quedan exentos. Un token ausente o inválido
  devuelve `403` uniforme `CSRF_TOKEN_INVALID` sin invalidar la sesión. El logout por defecto de
  Spring Security está deshabilitado; el cierre se expone en `AuthController`.
- Uso del CSRF por el cliente: obtiene la cookie `XSRF-TOKEN` de una petición previa (por ejemplo
  `GET /api/v1/ping`) y envía la cabecera `X-XSRF-TOKEN` con el **valor plano** de esa cookie (sin
  ofuscación XOR) en las peticiones que lo requieran; la cookie sola no basta.
- **Sin CORS**: no se habilita `CorsConfigurationSource` ni se añade `.cors(...)`; frontend y API
  comparten origen (proxy de desarrollo y Nginx en despliegue) y las respuestas no llevan cabeceras
  `Access-Control-Allow-*`.
- Endpoints públicos: `/oauth2/authorization/**`, `/login/oauth2/code/**`, `/api/v1/ping`,
  `/api/v1/mailbox/oauth/callback`, `/actuator/health/**`, `/error`, `/v3/api-docs/**` y
  `/swagger-ui/**`. El resto, incluidos `/api/v1/auth/me`, `/api/v1/auth/logout`, el resto de
  `/api/v1/mailbox/**` y las APIs de negocio, requiere sesión autenticada.
- `GET /api/v1/auth/me` responde `200` con
  `{"email","firstName","lastName","group":{"id","name","version"}|null,"version"}`;
  revalida en cada llamada que el usuario exista y siga `APPROVED` (vía `AuthorizationUseCase` y
  `ApprovedUserFilter`) y resuelve su grupo si existe (`group: null` si no tiene grupo o el grupo ya
  no existe). Sin sesión, usuario inexistente o usuario no aprobado devuelve `401 UNAUTHENTICATED`
  uniforme.
- `POST /api/v1/auth/logout`: con sesión autenticada y CSRF válido (cookie `XSRF-TOKEN` +
  cabecera `X-XSRF-TOKEN` con el valor plano de la cookie) invalida la sesión, limpia el
  `SecurityContext`, borra la cookie `JSESSIONID` y responde `204`. Sin sesión responde `401`
  `UNAUTHENTICATED`; sin CSRF o con CSRF inválido responde `403` `CSRF_TOKEN_INVALID` y conserva la
  sesión.
- Eventos de acceso: puerto `AccessEventPublisher` (`SUCCESS`/`DENIED`/`FAILED`/`LOGOUT`, motivo
  interno, fecha, IP y user agent). Desde HIST-016 el adaptador es
  `AccessEventPublisherAdapter`, que persiste en `access_log` y es tolerante a fallos (ver
  [Registro de accesos y auditoría](#registro-de-accesos-y-auditoría-hist-016)).

## Módulo de cuentas de correo y conexión con Gmail (HIST-019)

El módulo `mailbox` (ADR-021) expone el CRUD y el estado de las cuentas de correo por grupo del
subárbol visible y el flujo OAuth2 propio con Google para conectar y reconectar cada cuenta con el
único scope `https://www.googleapis.com/auth/gmail.readonly`. Dominio y aplicación son Java puro;
infraestructura y API contienen JPA, REST, cifrado y sesión. No se usa el SDK de Google ni hay
dependencias nuevas: los adaptadores usan `RestClient` de Spring sobre las APIs REST.

Puertos y adaptadores:

- `MailAccountRepository` → `MailAccountPersistenceAdapter` (JPA, `saveAndFlush`, bloqueo
  optimista con `@Version` y traducción del índice único de email a
  `MailAccountEmailDuplicatedException`).
- `MailAccountUsagePort` → `MailAccountUsageAdapter`, que comprueba `mail_message`
  (`existsByAccountId`) y `mail_filter` (a través de `MailFilterUsagePort` desde HIST-021, contando
  cualquier fila aunque esté eliminada lógicamente por la FK `RESTRICT`): devuelve `true` si la
  cuenta tiene correos sincronizados o filtros, y al borrar responde `409 MAIL_ACCOUNT_HAS_DATA`
  (RSK-131, RSK-144).
- `TokenCipher` → `AesGcmTokenCipher`: AES-256-GCM con IV aleatorio de 12 bytes por cifrado y tag
  de 128 bits, almacenado como `Base64(iv || ciphertext+tag)`. La clave se lee solo de
  `APP_MAILBOX_TOKEN_ENCRYPTION_KEY`; si falta o no es Base64 de 32 bytes el arranque falla sin
  mostrar su valor. Un fallo de descifrado se traduce en error de dominio sin incluir contenido ni
  token; el refresh token nunca se registra ni se expone en respuestas, errores o auditoría.
- `OAuthStateSession` → `HttpSessionOAuthStateStore`: guarda en la sesión HTTP actual hasta 5
  `state` aleatorios (32 bytes de `SecureRandom`, Base64 URL-safe) con `accountId`, `actorId` y
  caducidad (`APP_MAILBOX_OAUTH_STATE_TTL`, `10m` por defecto); poda los caducados y el `state` es
  de un solo uso (se elimina siempre al consumirse, incluso si está caducado o es ajeno). El mapa
  de estados guardado en sesión (`LinkedHashMap`) y `StoredState` son serializables
  (`serialVersionUID = 1L`). Al ser sesión en memoria de una instancia, no se comparte entre
  réplicas y se pierde al reiniciar (RSK-133; despliegue de una instancia y reintento manual).
- `GoogleOAuthPort` → `GoogleOAuthClient`: URL de autorización de Google con
  `response_type=code`, `client_id`, `redirect_uri`, `scope=gmail.readonly`,
  `access_type=offline`, `prompt=select_account consent`, `login_hint=<email>` URL-encoded
  (solo preselección de cuenta; la URL no se registra, RSK-242) y `state`; intercambio de código y
  refresh en
  `https://oauth2.googleapis.com/token` (formulario); perfil en
  `https://gmail.googleapis.com/gmail/v1/users/me/profile` con Bearer; revocación en
  `https://oauth2.googleapis.com/revoke` con el token en el formulario. Respuesta `invalid_grant` o
  401/403 → `GoogleAuthRejectedException`; resto de fallos HTTP/red/JSON →
  `GoogleOAuthException`; los mensajes no incluyen tokens, códigos ni `client_secret` y
  `OAuthTokens.toString()` redacta los tokens.
- `OAuthRedirectPort` → `MailboxFrontendRedirects`: redirección fija
  `${APP_FRONTEND_URL}/mantenimiento/correo?result=<CONNECTED|DENIED|ERROR>&account=<id o vacío>`
  con URL-encoding, sin que ningún parámetro de la petición altere el destino.
- `MailboxGateway` → `GmailMailboxGateway` (CA12, solo lecturas `GET`; nunca `send`, `modify`,
  `delete` ni `trash`): lista `GET /users/me/messages` con `maxResults`, `pageToken` y `q`, y
  obtiene cada mensaje en `format=metadata` con cabeceras `Subject`/`From`/`To`/`Date` (N+1
  asumido, RSK-135); detalle en `format=full` con cuerpo y árbol de partes; adjunto localizando la
  parte por `partId` y descargando `.../attachments/{attachmentId}` en Base64 URL-safe. 401/403 →
  `GoogleAuthRejectedException`; resto → `MailboxGatewayException`; no registra contenido, tokens
  ni adjuntos. Es la base de HIST-020/021.

Estados y transiciones de `mail_account`:

| Origen | Destino | Cómo |
|---|---|---|
| (alta) | `PENDING_AUTH` | `POST /api/v1/mailbox/accounts`; con `email` obligatorio (normalizado a minúsculas, formato validado y único sin distinguir mayúsculas), `description` opcional y sin token |
| `PENDING_AUTH` | `CONNECTED` | Callback OAuth2 correcto: el email de Gmail coincide sin distinguir mayúsculas con el registrado, token cifrado, `connected_at`, limpia último error; el email no cambia |
| `CONNECTED` / `ERROR` | `CONNECTED` | Reconexión OAuth2 correcta: el email de Gmail debe coincidir con el registrado; sustituye token y `connected_at`, limpia último error |
| Cualquiera no `DISABLED` | `ERROR` | Rechazo de Google (`invalid_grant`/401/403), otro fallo OAuth2 o de perfil, falta de `refresh_token` o del scope; conserva email y token previos |
| Cualquiera | `DISABLED` | `PUT /api/v1/mailbox/accounts/{id}` con `status=DISABLED` |
| `DISABLED` | `CONNECTED` o `PENDING_AUTH` | Solo `PUT` manual: a `CONNECTED` si tiene token y a `PENDING_AUTH` si no lo tiene; el resto de transiciones manuales responde `409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION` |
| Cualquiera | `ERROR` (solo último error) | Email de Gmail distinto al registrado (`MAIL_ACCOUNT_EMAIL_MISMATCH`) o email duplicado residual por carrera al guardar (`MAIL_ACCOUNT_EMAIL_DUPLICATED`): conserva estado, email, token y `connected_at`, y solo registra `last_error_at`/`last_error_message` (RSK-136) |

`name` y `description` son editables siempre con `version`; `description` es opcional (máximo 500
caracteres): se recorta y, si se omite o queda vacía o en blanco, se guarda como nula, por lo que
`PUT` sin descripción o en blanco la borra. El `email` es inmutable tras el alta: `PUT` no lo declara
y, si el cliente lo envía, se ignora. `PENDING_AUTH` y `DISABLED` no se usarán para sincronizar;
`DISABLED` solo lo aplica una modificación manual. `lastErrorMessage` es un código estable de
motivo (`MAIL_ACCOUNT_EMAIL_DUPLICATED`, `MAIL_ACCOUNT_EMAIL_MISMATCH`,
`MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED`, `MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR`) o nulo; el catálogo está en
[`docs/api/error-codes.md`](../docs/api/error-codes.md).

Las cuentas legadas con `email` nulo (creadas antes de HIST-037) no se migran (RSK-240): la
migración `V13` solo añade `description` y el dominio exige `email`, por lo que deben revisarse o
recrearse antes de habilitar esta versión sobre datos previos sin email.

Flujo OAuth2 y `state`:

1. `POST /api/v1/mailbox/accounts/{id}/authorize` (ADMIN, sesión, CSRF, alcance) rechaza cuentas
   `DISABLED` (`409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION`), genera el `state` en la sesión y
   devuelve `{"authorizationUrl":"https://accounts.google.com/o/oauth2/v2/auth?..."}` con
   `access_type=offline`, `prompt=select_account consent`, `login_hint=<email de la cuenta>`
   URL-encoded y el único scope `gmail.readonly`. `login_hint` solo preselecciona la cuenta de
   Google (RSK-242); la URL no se registra en logs ni auditoría y no sustituye la validación del
   callback.
2. Google redirige a `GET /api/v1/mailbox/oauth/callback?state=...&code=...&error=...` (ruta
   pública sin CSRF por ser `GET`). El `state` se consume siempre; si falta, está caducado o es de
   otra sesión se redirige `result=ERROR&account=` sin modificar ninguna cuenta.
3. `error=access_denied` → `result=DENIED`, la cuenta no cambia y se audita
   `MAIL_ACCOUNT_ERROR` con motivo `USER_DENIED` (no se guarda `lastErrorMessage`). Otro `error`,
   código ausente, cuenta inexistente o `DISABLED` → `result=ERROR` (la cuenta no `DISABLED` pasa a
   `ERROR` con `MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR` si existe).
4. Intercambio de `code`, validación de `refresh_token` no vacío y del scope concedido, obtención
   del email con `users.getProfile` y normalización a minúsculas. `invalid_grant`/401 →
   `MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED`; otros fallos → `MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR`. La
   cuenta pasa a `ERROR` conservando email y token previos.
5. El email de Gmail se compara sin distinguir mayúsculas con el `email` registrado en la cuenta:
   si no coincide → `MAIL_ACCOUNT_EMAIL_MISMATCH`, `result=ERROR&account=<id>` y auditoría
   `MAIL_ACCOUNT_ERROR`, conservando estado, email, token y `connected_at` (solo actualiza último
   error/fecha, RSK-136), sin guardar token ni cambiar el email. Si al guardar se produce una
   violación residual del índice único (carrera con otra cuenta) → `MAIL_ACCOUNT_EMAIL_DUPLICATED`
   con el mismo tratamiento.
6. Éxito → cifra el refresh token, lo sustituye, conserva el email registrado, fija
   `status=CONNECTED`, `connected_at` y limpia el último error; audita `MAIL_ACCOUNT_CONNECTED` y
   redirige `result=CONNECTED`.
7. El callback siempre responde `302` a la URL fija del frontend; nunca devuelve JSON ni incluye
   parámetros de la petición en el destino.

Configuración en Google Cloud: en el mismo proyecto/cliente OAuth2 del login (`GOOGLE_CLIENT_ID` y
`GOOGLE_CLIENT_SECRET`), habilita **Gmail API**, añade el scope
`https://www.googleapis.com/auth/gmail.readonly` en la pantalla de consentimiento y registra la URL
de callback `APP_MAILBOX_OAUTH_REDIRECT_URI` (en local
`http://localhost:8080/api/v1/mailbox/oauth/callback`; fuera de `local` es obligatoria y debe
coincidir exactamente con la configurada en Google). La aplicación debe publicarse en estado **«En
producción»** (con verificación de Google si se distribuye a usuarios externos): mientras esté en
modo **«Testing»**, Google caduca los refresh tokens a los 7 días y la cuenta pasa a `ERROR` con
`MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED` hasta reconectar (RSK-132).

Eliminación de cuentas: `DELETE` comprueba `MailAccountUsagePort.hasData` (correos sincronizados
en `mail_message` desde HIST-020); si devuelve `true` responde `409 MAIL_ACCOUNT_HAS_DATA` sin
tocar cuenta ni token. Si está vacía y tiene token, descifra el refresh token y llama a
`revokeToken` en modo best-effort (cualquier fallo se registra en log sin token y no impide
borrar); después borra y audita `MAIL_ACCOUNT_DELETED`.

Auditoría (`docs/api/audit-actions.md`): entidad `MAIL_ACCOUNT` con acciones
`MAIL_ACCOUNT_CREATED` (`{name, groupId, status}`), `MAIL_ACCOUNT_UPDATED` (`{name, status}`)
—payloads sin cambios tras HIST-037—, `MAIL_ACCOUNT_CONNECTED` (`{status}`),
`MAIL_ACCOUNT_ERROR` (`{status, reason}`) y `MAIL_ACCOUNT_DELETED` (`{name, groupId, status}`);
`group_id` es el grupo propietario de la cuenta. Nunca incluyen email, token ni contenido; un
fallo de auditoría no revierte la operación (se registra en log sin datos sensibles).

La API OpenAPI (`/v3/api-docs`, perfil `local`) incluye los endpoints y DTOs de `mailbox` con el
esquema `sessionCookie`, la cabecera CSRF en operaciones mutantes y `ErrorResponse`; los errores
de `mailbox` son `409 MAIL_ACCOUNT_HAS_DATA`, `409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION`,
`409 MAIL_ACCOUNT_EMAIL_DUPLICATED` (alta y cualquier guardado, HIST-037) y `409 SYNC_IN_PROGRESS`
en HIST-020.

### Sincronización diaria y manual de correo (HIST-020)

Sincroniza **metadatos y lista de adjuntos** (nunca cuerpos ni binarios) de las cuentas Gmail
`CONNECTED` hacia las tablas `mail_message`, `mail_attachment` y `mail_sync_state` (`V9`). La
aplicación solo hace lecturas en Gmail (`GET`): no elimina, mueve, etiqueta ni marca como leído
ningún correo. Dominio y aplicación siguen siendo Java puro; la infraestructura aporta JPA,
ShedLock y el ejecutor acotado.

- **Programación**: `MailSyncScheduler` ejecuta `syncConnectedAccounts()` con
  `@Scheduled(cron = "${app.mailbox.sync.cron:0 0 4 * * *}", zone = "UTC")`; el cron se
  configura con `APP_MAILBOX_SYNC_CRON` (por defecto diaria a las 04:00 UTC). Itera solo cuentas
  `CONNECTED` (`PENDING_AUTH`, `ERROR` y `DISABLED` se omiten) y aísla los fallos por cuenta: se
  registran en log y las demás siguen. Un fallo del método programado también se registra sin
  propagarse.
- **Bloqueo por cuenta**: `MailSyncLockAdapter` usa `LockProvider` (ShedLock JDBC con
  `usingDbTime()`) y un nombre `mail-sync-<accountId>` (≤64 caracteres). `tryLock` adquiere de
  forma inmediata y no bloqueante; `isLocked` consulta `shedlock` con
  `lock_until > CURRENT_TIMESTAMP`. Duraciones configurables
  `app.scheduling.mail-sync.lock-at-most-for` (`APP_SCHEDULING_MAIL_SYNC_LOCK_AT_MOST_FOR`, `30m`)
  y `app.scheduling.mail-sync.lock-at-least-for` (`APP_SCHEDULING_MAIL_SYNC_LOCK_AT_LEAST_FOR`,
  `0s`). El bloqueo se libera siempre en `finally`; `close()` es idempotente.
- **Sincronización manual**: `POST /api/v1/mailbox/accounts/{id}/sync` (rol `ADMIN`, sesión y
  CSRF) comprueba `authorizeModule` (401/404) → cuenta existente (404) → alcance (404) → rol de
  escritura (403) → estado `CONNECTED` (si no, `409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION`) →
  bloqueo (si ocupado, `409 SYNC_IN_PROGRESS`). Adquiere el bloqueo en la petición, encola la
  tarea en el `ThreadPoolTaskExecutor` acotado (`mail-sync-`, 2 hilos, cola 50) y responde `202`
  sin esperar el resultado; la tarea libera el bloqueo en `finally` y `getSyncState`/log exponen
  el resultado. Si el despacho falla, libera el bloqueo y propaga el error.
- **Algoritmo y marca de agua**: si existe marca de agua previa consulta a Gmail con
  `after:<epochSeconds de la marca>`, de forma incremental; en la primera carga usa
  `APP_MAILBOX_SYNC_START_DATE` (`yyyy-MM-dd` = inicio del día UTC o instante ISO-8601; vacío =
  sin límite) si está definida. Pagina con `maxResults=500` hasta token nulo/vacío o repetido.
  Filtra localmente (`receivedAt > marca` en incremental; `receivedAt >= fecha de inicio` en la
  primera carga) y ordena por `receivedAt` ascendente y `gmailMessageId` como desempate. Por
  cada correo comprueba `existsByAccountIdAndGmailMessageId` (idempotente: no duplica ni vuelve
  a guardar) y guarda mensaje y adjuntos de forma atómica. Cada mensaje se consulta con
  `format=full` (`payload.headers`, `internalDate`, `snippet` y árbol `payload.parts`), por lo que
  se detectan adjuntos anidados y también el adjunto en la propia parte raíz, que se mapea con el
  `partId` reservado `root` y se resuelve al descargarlo (`findPart`). Extrae como adjunto toda
  parte del árbol con nombre o `attachmentId` y `partId` obligatorio (si falta `partId` se omite
  con aviso); `has_attachments` se deriva de que la lista extraída no esté vacía y nunca del flag
  del payload, de modo que `true` siempre tiene filas y `false` no tiene ninguna. Todos los
  adjuntos nuevos nacen `NOT_DOWNLOADED`, con `sha256`, `localPath` y `downloadedAt` nulos.
- **Reconciliación automática de adjuntos (HIST-039)**: si el estado previo no tiene
  `attachments_reconciled_at` (o la cuenta aún no tiene estado), tras obtener el token y listar
  correctamente —con independencia de fallos parciales de correos nuevos— se recorren los correos
  de la cuenta con `has_attachments=false` y sin filas en `mail_attachment`, ordenados por `id`
  con paginación keyset en lotes de 100. Por cada candidato se consulta Gmail con
  `getMessage` (`format=full`), se extraen sus adjuntos y se actualiza `has_attachments=true`
  insertando solo los `part_id` que falten; los adjuntos existentes no se tocan y conservan
  estado, `sha256`, `local_path`, `downloaded_at` y `error_reason`. Un fallo por mensaje se
  registra con `accountId`, `gmailMessageId` y clase de excepción (sin asunto, remitente, snippet,
  cuerpo ni adjunto) y no detiene los demás. La marca `attachments_reconciled_at=now` solo se guarda
  si todos los candidatos se revisaron sin fallos (incluido el caso de cero candidatos) y es
  idempotente: una vez marcada no se repite, y si se ejecutara de nuevo la inserción por
  `(message_id, part_id)` omite lo existente. La reconciliación no altera la marca de agua ni
  `result` (que depende solo de los fallos de correos nuevos); si falla token o listado no se
  reconcilia y la marca previa se conserva. La marca previa también se conserva en cualquier
  guardado de estado posterior (`SUCCESS`, `PARTIAL` o `FAILED`).
- **Cuota y riesgos**: `format=full` consume 60 unidades de cuota de Gmail por mensaje frente a 20
  de `metadata` (el triple por sincronización, RSK-243). La reconciliación se ejecuta una única vez
  por cuenta gracias a la marca; si falla parcialmente se reintenta en la siguiente sincronización
  con el coste adicional correspondiente (RSK-244, mitigado con lotes keyset y fallo aislado por
  mensaje).
- **Fallos parciales y estado**: un fallo al guardar un correo se registra con `accountId`,
  `gmailMessageId` y clase de excepción (nunca asunto, remitente, snippet ni adjunto) y no
  detiene los demás; el resultado queda `PARTIAL`. La marca de agua solo avanza, en orden y sin
  huecos, hasta el último correo guardado con éxito antes del primer fallo de la ejecución; los
  posteriores se guardan pero no avanzan la marca (se deduplicarán en la siguiente). Fallo de
  token ausente/descifrado, `refreshAccessToken` o listado deja `result=FAILED` sin cambiar la
  cuenta; `GoogleAuthRejectedException` (`invalid_grant`/401/403) al refrescar o listar pasa la
  cuenta a `ERROR` con `last_error_message=MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED` y estado `FAILED`.
  Sin fallos el resultado es `SUCCESS`. `GET .../sync-state` devuelve la última marca de agua,
  fecha, resultado y correos nuevos, o campos nulos y `newMessagesCount=0` si nunca se sincronizó,
  con `inProgress` derivado del bloqueo; el bloqueo puede permanecer activo hasta expirar tras un
  cierre brusco (RSK-140).
- **Consultas**: `GET /api/v1/mailbox/accounts/{id}/messages` (rol `READER`/`ADMIN`, alcance de
  la cuenta) aplica filtros `sender`/`subject` (contienen, sin distinguir mayúsculas, con
  `%`, `_` y `\\` escapados), `from`/`to` ISO-8601 inclusivos sobre `received_at` y paginación
  `page` (`>= 0`, defecto `0`), `size` (`1..100`, defecto `20`), orden `received_at DESC, id DESC`.
  `GET /api/v1/mailbox/messages/{id}` devuelve el correo y sus adjuntos (`partId`, `filename`,
  `mimeType`, `sizeBytes`, `sha256`, `status`, `downloadedAt`) si la cuenta propietaria está en
  alcance; si no existe o está fuera de alcance, `404 RESOURCE_NOT_FOUND`. Las respuestas nunca
  exponen `gmailMessageId`, `gmailAttachmentId` ni `localPath`. `from > to` responde
  `400 VALIDATION_ERROR`.
- **Seguridad y logs**: los logs de sincronización y reconciliación no incluyen cuerpos, asuntos,
  remitentes, destinatarios, snippets, nombres de adjunto ni contenido; solo `accountId`,
  `gmailMessageId`, contadores, resultados y clase de excepción. La sincronización no genera
  acciones de auditoría nuevas.
- **Errores**: `409 SYNC_IN_PROGRESS` (ya hay una sincronización en curso),
  `409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION` (cuenta no `CONNECTED`) y `404 RESOURCE_NOT_FOUND`;
  catálogo en `docs/api/error-codes.md`.

## Filtros de correo y catálogo de procesadores (HIST-021)

Permite a un administrador del módulo `mail-filters` definir filtros con nombre por cuenta
(`mail_filter`, `V10`) que seleccionan correos y los asocian a un procesador del catálogo. Un
único componente de dominio de coincidencia (`MailMatcher`) se reutiliza en la vista previa de esta
historia y en la descarga (HIST-022) y ejecución (HIST-023). La ejecución periódica, los reintentos
y los procesadores reales de facturas quedan fuera de HIST-021.

- **Arquitectura hexagonal** (`com.apphouse.mailfilters`): `domain` es Java puro (salvo SLF4J en
  `MailMatcher`) con `MailFilter`, criterios, excepciones, `MailFilterSettings`, `MailMatcher`,
  SPI `MailProcessor`/contexto/resultado y `MailProcessorCatalog`; `application` contiene
  `MailFilterService` (caso de uso `MailFilterUseCase`, precedencia sesión → módulo → alcance →
  rol → reglas) y audita con `AuditLogRecorder`; `infrastructure.persistence` mapea `criteria` a
  `JSONB` con `@JdbcTypeCode(SqlTypes.JSON)` y `@Version`; `infrastructure.config` construye
  settings, catálogo, matcher, repositorios, adaptador inicial de histórico y servicio; `api`
  expone el controlador, DTOs con `jakarta.validation` y mappers sin lógica de negocio. ArchUnit
  acota las dependencias entre paquetes. El módulo `mailbox` añade `MailAccountUsagePort` con
  `MailFilterUsagePort`: una cuenta con cualquier fila de `mail_filter` (aunque esté eliminada
  lógicamente) no se borra y responde `409 MAIL_ACCOUNT_HAS_DATA`; la FK `RESTRICT` evita el 500.
- **Criterios** (`criteria` en API y JSONB): combinación con AND; todos opcionales pero se exige al
  menos uno; `sender` y `subject` admiten `EQUALS`/`CONTAINS` y solo `subject` además `REGEX`;
  `hasAttachment` booleano; `attachment.filename`/`attachment.mimeType` admiten `EQUALS`/`CONTAINS`
  (al menos uno); `receivedFrom` instante ISO-8601 inclusivo.
  ```json
  {
    "sender": {"mode": "CONTAINS", "value": "@iberdrola.es"},
    "subject": {"mode": "REGEX", "value": "^Factura"},
    "hasAttachment": true,
    "attachment": {
      "filename": {"mode": "CONTAINS", "value": "factura"},
      "mimeType": {"mode": "EQUALS", "value": "application/pdf"}
    },
    "receivedFrom": "2026-01-01T00:00:00Z"
  }
  ```
  Los valores no pueden estar vacíos; límites: remitente y asunto ≤ 1000, nombre de adjunto ≤
  500, MIME ≤ 255; `hasAttachment=false` con criterios de adjunto es inválido (`400`). Criterios
  inválidos se traducen a `400 VALIDATION_ERROR`. Los criterios se revalidan en el dominio y en el
  mapper JSONB (claves desconocidas o tipos erróneos se rechazan: RSK-146).
- **Coincidencia (`MailMatcher`)**: un filtro de otra cuenta nunca coincide; `EQUALS`/`CONTAINS`
  comparan sin distinguir mayúsculas y fracasan si el dato del correo falta; `REGEX` sobre el
  asunto usa `Matcher.find()` con las mayúsculas tal cual las define el patrón; `hasAttachment`
  compara exactamente con `mail_message.has_attachments`; `receivedFrom` es inclusivo; los
  criterios de adjunto exigen que exista al menos un adjunto que cumpla todos los presentes, y los
  correos sin adjuntos no los cumplen. Nombres de emisor/asunto/adjunto nunca se registran en
  logs. La evaluación de regex se acota: el patrón se compila una vez por invocación, un patrón
  mayor que `app.mail-filters.regex.max-length` o que no compila se rechaza al guardar
  (`400 INVALID_REGEX`) y, si llega a datos persistidos, se trata como no coincidente; durante la
  evaluación se aplica un `CharSequence` con plazo `app.mail-filters.regex.timeout` que lanza al
  superar el tiempo y también se captura `StackOverflowError` por backtracking; ambos casos se
  tratan como no coincidentes con `log.warn` que incluye solo el id del filtro y el campo, nunca
  asunto, remitente ni contenido (CA3, RSK-142). `findMatches` pagina candidatos en lotes de 100
  (`account_id`, `received_from`, `has_attachment` como prefiltro SQL seguro), carga adjuntos por
  lote solo si hacen falta y devuelve la página exacta (`page`, `size`, total, totalPages); sirve
  también para filtros inactivos (RSK-141).
- **Contrato de `MailProcessor`** (SPI en `mailfilters.domain.processor`): `getCode()` devuelve un
  código estable compatible con `^[A-Z][A-Z0-9_]{0,63}$`; `process(MailProcessingContext)` recibe
  el `MailMessageRecord`, los adjuntos ya descargados (`MailAttachment`), el `ownerGroupId` de la
  cuenta, el `MailFilter` y la contraseña del procesador redactada (`ProcessorPassword`, HIST-040),
  y devuelve `ProcessingResult.success()` o `ProcessingResult.failure(reason)` (motivo no vacío
  ≤ 500, sin contenido del correo). Las implementaciones son **idempotentes**, no lanzan
  excepciones para fallos esperados y no incluyen contenido del correo ni contraseñas en el
  motivo. Se registran como beans; `MailProcessorCatalog` falla al arrancar con
  `IllegalStateException` si hay código nulo, vacío o duplicado. `GET
  /api/v1/mail-filters/processors` expone los códigos ordenados. En pruebas siguen existiendo
  procesadores de ejemplo (`EXAMPLE_LIGHT_INVOICE`, etc.); los procesadores reales son
  `IBERDROLA_ELECTRICITY_BILL` (HIST-040) y `AQUALIA_WATER_BILL` (HIST-041), cada uno en su
  sección.
- **Contraseña de procesador por filtro (HIST-040)**: `mail_filter.processor_password_encrypted`
  guarda la contraseña cifrada con AES-256-GCM reutilizando `TokenCipher`/`AesGcmTokenCipher` y la
  clave existente `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` (no hay variable de entorno nueva). La API
  acepta `processorPassword` opcional de solo escritura (máximo 500) al crear y al modificar: en
  alta, omitirlo o enviarlo vacío deja `hasProcessorPassword=false`; en actualización, omitirlo o
  enviarlo vacío conserva la contraseña actual, un valor no vacío la sustituye y
  `clearProcessorPassword=true` la elimina. Enviar a la vez `clearProcessorPassword=true` y una
  contraseña no vacía responde `400 VALIDATION_ERROR` sin tocar el filtro. `MailFilterResponse`
  expone únicamente `hasProcessorPassword`; nunca devuelve la contraseña ni el cifrado, y los
  DTOs de entrada redactan la contraseña en `toString()`. La auditoría añade
  `hasProcessorPassword` al snapshot sin secreto. En ejecución, `MailFilterRunProcessor` descifra
  el valor una vez por run y lo entrega a `MailProcessingContext` mediante un `ProcessorPassword`
  redactado con estados `ABSENT` (sin cifrado), `PRESENT` (descifrado correcto; texto plano solo en
  el contexto de esa ejecución y `reveal()` explícito) y `UNAVAILABLE` (fallo de descifrado, se
  registra solo `filterId` y la clase de excepción). La contraseña nunca aparece en respuestas,
  auditoría, logs ni `toString()`.
- **Endpoints** (bajo `/api/v1/mail-filters`, sesión y CSRF en métodos mutantes; `ADMIN` escribe,
  `READER` consulta; respuestas `MailFilterResponse` con `id`, `name`, `description`, `accountId`,
  `groupId` de la cuenta, `criteria`, `processorCode`, `hasProcessorPassword`,
  `periodicityMinutes`, `active`, `createdAt`, `version`):
  - `POST /` crea el filtro siempre inactivo (`201`); valida cuenta en alcance, nombre único por
    cuenta entre no eliminados (sin distinguir mayúsculas), al menos un criterio, regex acotada,
    procesador del catálogo, periodicidad ≥ mínimo configurado y contraseña opcional ≤ 500.
  - `GET /` página visible ordenada por `id` ascendente (`page` ≥ 0, `1 ≤ size ≤ 100`, por defecto
    0/20; filtros opcionales `accountId` y `active`); nunca lista eliminados.
  - `GET /{id}` consulta un filtro visible no eliminado; `PUT /{id}` modifica datos editables con
    `version` y bloqueo optimista (`409 OPTIMISTIC_LOCK_CONFLICT`), valida alcance de la cuenta
    actual y de la nueva si cambia `accountId`, conserva/sustituye/elimina la contraseña del
    procesador según `processorPassword`/`clearProcessorPassword` y no altera
    `active`/`deleted` ni el histórico de procesado ya registrado (CA11).
  - `POST /{id}/activate` activa si la cuenta existe y no está `DISABLED` (si lo está, `409
    MAIL_FILTER_ACCOUNT_DISABLED`); si ya estaba activo no cambia ni audita.
  - `POST /{id}/deactivate` desactiva sin comprobar el estado de la cuenta; si ya estaba inactivo
    no cambia ni audita.
  - `DELETE /{id}` responde `204`: borrado físico si no hay histórico; si
    `MailFilterHistoryPort.hasProcessingHistory` es `true` se aplica borrado lógico (`deleted =
    true`, `active = false`), conserva el histórico, libera el nombre y deja de listarse. Desde
    HIST-023 el adaptador (`MailFilterHistoryAdapter`) consulta `mail_filter_run` y
    `mail_filter_execution` (RSK-143 resuelto).
  - `GET /{id}/matches` devuelve la página exacta de correos ya registrados que coinciden con los
    criterios actuales, también para filtros inactivos (CA10), con `page`/`size`.
  - `GET /processors` lista los códigos del catálogo ordenados (catálogo global, sin alcance de
    grupo).
  - `GET /accounts` (HIST-032, ADR-027) devuelve `MailFilterAccountOptionResponse[]` con
    `{id, name, groupId, groupName}` de las cuentas cuyo grupo pertenece al subárbol visible del
    actor, ordenadas por `id`; `groupName` es nulo si el grupo no se resuelve y nunca se exponen
    email, token ni estado. `READER` y `ADMIN`; exige alcance disponible (`401`/`404`).
  - `GET /settings` (HIST-032, ADR-027) devuelve `MailFilterLimitsResponse`
    `{minPeriodicityMinutes, regexMaxLength}` desde `MailFilterSettings`, sin exponer timeout ni
    secretos. `READER` y `ADMIN`; exige alcance disponible (`401`/`404`).
- **Errores** (catálogo en `docs/api/error-codes.md`): `400 INVALID_REGEX`,
  `400 PROCESSOR_NOT_FOUND`, `400 INVALID_PERIODICITY`, `409 MAIL_FILTER_NAME_DUPLICATED`,
  `409 MAIL_FILTER_ACCOUNT_DISABLED`, `400 VALIDATION_ERROR` (criterios/DTO),
  `400 MALFORMED_REQUEST`, `401 UNAUTHENTICATED`, `403 FORBIDDEN`, `404 RESOURCE_NOT_FOUND` (módulo
  inaccesible, filtro/cuenta inexistente, fuera del subárbol visible o sin rol) y `409
  OPTIMISTIC_LOCK_CONFLICT`. Un filtro `NO_ACCESS` o sin rol responde `404`; `READER` escribiendo
  `403`. El contrato OpenAPI se genera desde las anotaciones del controlador y DTOs (sin contrato
  estático).
- **Auditoría**: `AuditEntityTypes.MAIL_FILTER` y acciones `MAIL_FILTER_CREATED`,
  `MAIL_FILTER_UPDATED`, `MAIL_FILTER_ACTIVATED`, `MAIL_FILTER_DEACTIVATED` y
  `MAIL_FILTER_DELETED` (detalle en `docs/api/audit-actions.md`); valores `{name, accountId,
  processorCode, periodicityMinutes, active, criteria}` sin contenido de correos; `groupId` es el
  de la cuenta del filtro (en un cambio de cuenta, el de la cuenta nueva); un fallo de auditoría no
  revierte la operación. El borrado físico registra `new_value = null` y el lógico
  `{deleted: true, active: false}`.
- **Propiedades**: `app.mail-filters.min-periodicity-minutes`
  (`APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES`, 5), `app.mail-filters.regex.max-length`
  (`APP_MAIL_FILTERS_REGEX_MAX_LENGTH`, 200) y `app.mail-filters.regex.timeout`
  (`APP_MAIL_FILTERS_REGEX_TIMEOUT`, `100ms`), documentadas en `.env.example`; valores inválidos
  hacen fallar el arranque nombrando la propiedad/variable sin mostrar el valor. Sin secretos
  nuevos ni datos de correo en logs.
- **Pruebas**: dominio (`MailFilter`, `MailFilterCriteria`, `MailFilterSettings`, `MailMatcher`,
  `MailProcessorCatalog`), persistencia/migración `V10`, configuración, `MailFilterService` con
  dobles de autorización/alcance/roles y auditoría, e integración API (`MailFiltersApiIntegrationTest`)
  con procesadores de ejemplo en pruebas (`EXAMPLE_LIGHT_INVOICE`, `EXAMPLE_WATER_INVOICE`),
  cubriendo CA15 y el contrato OpenAPI; `DuplicateProcessorStartupTest` comprueba que dos
  procesadores con el mismo código impiden el arranque de Spring.

## Descarga y retención de adjuntos de correo (HIST-022)

Permite descargar bajo demanda (`POST /api/v1/mailbox/attachments/{id}/download`) y de forma
programada los adjuntos de correos sincronizados que coinciden con filtros activos, almacenarlos
en un volumen persistente con escritura atómica, limitar tamaño y timeout, coordinar descargas y
purgarlos por retención. Reutiliza `MailMatcher` (HIST-021), el cifrado de tokens y el bloqueo
distribuido ShedLock; no ejecuta procesadores (`HIST-023`) ni modifica correos en Gmail.

- **Arquitectura hexagonal** (`com.apphouse.mailbox`):
  - Dominio Java puro: `MailAttachmentRecord` con `errorReason` y transiciones `withDownloaded`,
    `withError` y `withPurged`; `MailAttachmentSettings` validado al construir; `MailAttachmentContent`
    inmutable con copia defensiva; `MailAttachment` con copia defensiva de su `content`, igualdad
    por contenido y `toString` sin bytes; excepciones `MailAttachmentNotFoundException`,
    `MailAccountNotAvailableException`, `MailAttachmentDownloadTimeoutException` y
    `MailAttachmentDownloadException`; puertos `MailAttachmentRepository`, `MailAttachmentStoragePort`,
    `MailAttachmentLockPort`/`MailAttachmentLock`, casos de uso de descarga y retención y códigos
    `MailAttachmentErrorReasons`.
  - Aplicación Java pura: `MailboxAccessTokenProvider` compartido (descifra el refresh token y
    refresca con `GoogleOAuthPort`, devolviendo `TOKEN_UNAVAILABLE`, `AUTH_REJECTED` o
    `REFRESH_FAILED`; lo reutiliza `MailSyncService` conservando su comportamiento), y
    `MailAttachmentDownloadService` y `MailAttachmentRetentionService`.
  - Infraestructura: `FileSystemMailAttachmentStorage`, `MailAttachmentLockAdapter`, ejecutor
    acotado `attachment-download-` (hilos y cola limitados), `MailAttachmentRetentionScheduler`,
    persistencia JPA de `error_reason` y wiring en `MailboxConfiguration` y
    `MailFiltersConfiguration`; `mailfilters.application` contiene `MailAttachmentAutoDownloadService`
    y su scheduler.
- **Descarga bajo demanda**: valida sesión, módulo `mailbox` y alcance de la cuenta propietaria
  (cualquier rol `READER` o `ADMIN` puede leer; no exige `requireWrite`). Si el adjunto está
  `DOWNLOADED` y el fichero existe de forma segura en disco se sirve sin consultar Gmail ni exigir
  la cuenta `CONNECTED`. Si falta el fichero o el estado es `NOT_DOWNLOADED`, `PURGED` o `ERROR`,
  exige cuenta `CONNECTED` (`409 MAIL_ACCOUNT_NOT_AVAILABLE` si no lo está), espera al lock por
  adjunto hasta el timeout configurable y descarga con `MailboxGateway.downloadAttachment` usando
  el `partId` guardado (nunca `gmailAttachmentId`). Comprueba `maxSizeBytes` antes de escribir,
  calcula SHA-256, guarda el fichero y persiste `DOWNLOADED` con `localPath` relativo,
  `sha256`, `sizeBytes` real, `downloadedAt` y `errorReason = null`. Un fallo de Gmail, token,
  almacenamiento o tamaño deja el adjunto `ERROR` con un código de motivo
  (`GMAIL_DOWNLOAD_FAILED`, `GMAIL_AUTH_REJECTED`, `TOKEN_UNAVAILABLE`, `SIZE_LIMIT_EXCEEDED`,
  `STORAGE_FAILED`, `DOWNLOAD_TIMEOUT`, `DOWNLOAD_CANCELLED`) sin contenido ni rutas; la API
  responde `500 INTERNAL_ERROR` sin detalles.
- **Timeout y concurrencia**: la descarga remota se ejecuta en el ejecutor acotado y se espera con
  `Future.get(downloadTimeout)`; al agotarse se marca el adjunto `ERROR` con `DOWNLOAD_TIMEOUT`, se
  cancela la tarea con token de cancelación e interrupción, se borran temporales si no llegó a
  renombrarse y se responde `504 ATTACHMENT_DOWNLOAD_TIMEOUT` (reintentable). La tarea comprueba la
  cancelación antes de almacenar y antes de guardar en BBDD. Un lock por adjunto evita descargas
  simultáneas; si otro proceso completa el fichero durante la espera se sirve desde local sin
  descargar dos veces. Las descargas programadas usan además un lock por cuenta
  (`mail-attachment-account-<accountId>`).
- **Almacenamiento seguro**: `FileSystemMailAttachmentStorage` usa `app.mailbox.attachments.base-dir`
  y rutas relativas derivadas de ids internos (`<accountId>/<messageId>/<attachmentId>/<nombre-saneado>`).
  Sanea el nombre original (sin separadores ni caracteres de control, caracteres inseguros a `_`,
  sin `..`, longitud recortada y fallback `attachment-<attachmentId>` si queda vacío o reservado),
  rechaza rutas absolutas, `..`, segmentos `.` y symlinks que escapen del directorio base, y escribe
  en un temporal único del mismo directorio con cierre forzado y `ATOMIC_MOVE` con
  `REPLACE_EXISTING`; ante error o cancelación borra el temporal y nunca deja fichero parcial.
  `read`/`delete` validan igualmente la ruta antes de tocar disco.
- **Descarga programada**: `MailAttachmentAutoDownloadService` recorre cuentas `CONNECTED` con lock
  por cuenta, consulta los filtros activos (`MailFilterRepository.findActiveByAccountId`), pagina
  las coincidencias con `MailMatcher.findMatches` y, para cada adjunto en estado `NOT_DOWNLOADED`,
  `ERROR` o `PURGED` deduplicado por cuenta entre filtros, invoca
  `MailAttachmentDownloadUseCase.downloadIfNeeded`. No procesa adjuntos `DOWNLOADED` ni correos que
  no coincidan con ningún filtro activo; los fallos de un filtro o adjunto se registran y no
  detienen los demás. Un filtro nuevo nace inactivo (HIST-021) y sus coincidencias empiezan a
  descargarse en la primera ejecución tras activarlo. `MailAttachmentDownloadScheduler` usa
  `app.mailbox.attachments.download-cron` (05:00 UTC por defecto).
- **Retención**: `MailAttachmentRetentionService` calcula `cutoff = ahora - retentionDays`, recorre
  en lotes de 100 los `DOWNLOADED` vencidos, toma el lock por adjunto (si está ocupado lo deja para
  la siguiente ejecución), borra el fichero de forma segura (si ya no existe continúa) y persiste
  `PURGED` con `localPath = null` conservando `filename`, `mimeType`, `sizeBytes`, `sha256` y
  `downloadedAt`. Un fallo de borrado o guardado se registra y no detiene los demás; si el borrado
  falla el adjunto permanece `DOWNLOADED`. `MailAttachmentRetentionScheduler` usa
  `app.mailbox.attachments.retention-cron` (03:30 UTC por defecto) y `@SchedulerLock` con nombre
  `mail-attachment-retention`.
- **API REST**: `POST /api/v1/mailbox/attachments/{id}/download` (CSRF por ser `POST`, `READER` o
  `ADMIN`) responde `200` con el contenido binario, `Content-Type` = MIME guardado (o
  `application/octet-stream` si falta o no es parseable), `Content-Length` real,
  `X-Content-Type-Options: nosniff` y `Content-Disposition: attachment; filename="<ascii seguro>";
  filename*=UTF-8''<percent-encoded>` sin CR/LF ni comillas; nunca expone `localPath`,
  `gmailMessageId`, `gmailAttachmentId` ni motivo interno. Errores: `401 UNAUTHENTICATED`,
  `403 CSRF_TOKEN_INVALID`, `404 RESOURCE_NOT_FOUND` (módulo inaccesible, adjunto/mensaje/cuenta
  inexistente o fuera del alcance), `409 MAIL_ACCOUNT_NOT_AVAILABLE`,
  `504 ATTACHMENT_DOWNLOAD_TIMEOUT` y `500 INTERNAL_ERROR` sin detalles. OpenAPI se genera desde
  las anotaciones (`@Operation` y respuestas 200 binario, 401, 403, 404, 409 y 504).
- **Auditoría y logs**: las descargas bajo demanda de usuario registran
  `MAIL_ATTACHMENT_DOWNLOADED` (entidad `MAIL_ATTACHMENT`, `entity_id` = id interno del adjunto,
  `group_id` = grupo de la cuenta y `new_value = {status, sizeBytes}` sin contenido ni nombre); un
  fallo de auditoría no revierte la descarga. Las descargas programadas y las purgas solo van al
  log de aplicación. Los logs incluyen ids, estado, origen, tamaño y motivo, nunca bytes, asunto,
  remitente, nombre de fichero, ruta local ni tokens.
- **Configuración**: propiedades `app.mailbox.attachments.*` (`base-dir`, `max-size-bytes`,
  `download-timeout`, `retention-days`, `download-cron`, `retention-cron`) y
  `app.scheduling.mail-attachment-download.*` / `app.scheduling.mail-attachment-retention.*`,
  documentadas en `.env.example`; los valores inválidos hacen fallar el arranque nombrando la
  propiedad/variable sin mostrar el valor. La duración del lock por adjunto se deriva del timeout
  de descarga con al menos 1 minuto de margen. El despliegue necesita un volumen persistente en
  `/data/attachments` escribible por uid `10001` (tarea `devops`, tarea 12 del plan).
- **Pruebas**: `FileSystemMailAttachmentStorageTest` (saneado, traversal, symlinks, escritura
  atómica, reemplazo y borrado), `MailAttachmentLockAdapterTest` (nombres/duraciones ShedLock y
  `close` idempotente), `MailboxAccessTokenProviderTest`, `MailAttachmentDownloadServiceTest`
  (local, remota, tamaño, timeout/cancelación, locks, idempotencia, errores, auditoría y modo
  sistema), `MailAttachmentRetentionServiceTest` (purga, metadatos, locks, fallos y lotes),
  `MailAttachmentAutoDownloadServiceTest` (filtros activos, deduplicación, paginación, aislamiento
  y locks por cuenta), schedulers, `MailAttachmentResponseMapperTest`,
  `MailAttachmentControllerTest` y las configuraciones de `mailbox`/`mailfilters`; pruebas de
  integración con PostgreSQL efímero, doble de Gmail y disco temporal:
  `MailAttachmentPersistenceIntegrationTest` (transiciones y consultas de retención),
  `MailFilterPersistenceIntegrationTest` (`findActiveByAccountId`) y
  `MailAttachmentDownloadApiIntegrationTest` (401/403/404 por sesión, rol, alcance y CSRF, cabeceras
  `Content-Disposition`/MIME/`nosniff`, uso de `partId`, descarga local sin cuenta `CONNECTED`,
  recuperación de fichero ausente o `PURGED`, `409 MAIL_ACCOUNT_NOT_AVAILABLE`, `504
  ATTACHMENT_DOWNLOAD_TIMEOUT` con `ERROR`/`DOWNLOAD_TIMEOUT` y reintento, límite de tamaño con
  `SIZE_LIMIT_EXCEEDED`, path traversal en `local_path` y nombre, concurrencia sin doble descarga ni
  temporales, auditoría `MAIL_ATTACHMENT_DOWNLOADED`, logs sin contenido y contrato OpenAPI) y
  `MailAttachmentSchedulerIntegrationTest` (filtros creados/activados por API, descarga solo de
  coincidentes con deduplicación, aislamiento de fallos y reintento de `ERROR`, lock por cuenta,
  cuentas no `CONNECTED`, retención con `PURGED` y metadatos conservados, lock distribuido de
  retención y re-descarga tras la purga en la siguiente ejecución).


## Ejecución periódica de filtros, estado de procesado y reintentos (HIST-023)

Ejecuta periódicamente los filtros activos sobre los correos ya sincronizados, invoca su
procesador, registra el estado por pareja `(filter_id, message_id)` con reintentos crecientes y
ofrece ejecución manual, reproceso global o por correo, histórico, resumen y auditoría. No
incluye procesadores reales de facturas ni la pantalla (HIST-033).

- **Modelo de datos y estados** (`V12__create_mail_filter_execution.sql`): `mail_filter_run`
  registra cada ejecución (filtro, inicio, fin nulo en curso, disparador `SCHEDULED`/`MANUAL`,
  actor nulo si automática, contadores, resultado `SUCCESS`/`PARTIAL`/`FAILED` e índice único
  parcial de un run en curso por filtro) y `mail_filter_execution` el estado por pareja
  filtro-correo (`PENDING`, `PROCESSED`, `ERROR`, `FAILED`; intentos, último error ≤500 sin
  contenido, último intento, próximo intento y procesado). Reglas de estado en dominio y checks:
  `PENDING` = creada o reiniciada para reintento (`next_attempt_at = now`); `PROCESSED` = éxito
  con `processed_at` y sin error ni próximo intento; `ERROR` = fallo reintentable con
  `next_attempt_at` futuro; `FAILED` = agotado el máximo de intentos, sin próximo intento y solo
  se reintenta manualmente. `processed_count` del run cuenta parejas intentadas (éxitos + fallos)
  y `error_count` los fallidos; `result` es `SUCCESS` sin errores, `PARTIAL` con éxitos y errores
  o `FAILED` si todas las intentadas fallaron o el run se abortó. Un filtro con histórico de runs
  o ejecuciones se elimina lógicamente (`deleted=true`, `active=false`); sin histórico se borra
  físicamente (RSK-143 resuelto).
- **Aplicación** (`com.apphouse.mailfilters.application.service`, Java puro):
  `MailFilterRunLauncher` coordina bloqueo, cierre de runs huérfanos, acción bajo bloqueo,
  creación del run y envío al ejecutor; `MailFilterRunProcessor` ejecuta un run;
  `MailFilterExecutionService` implementa la ejecución manual y las consultas; y
  `MailFilterScheduledExecutionService` implementa el sondeo de filtros activos.
- **Selección y procesado**: `MailFilterRunProcessor` reutiliza `MailMatcher.findMatches` en
  páginas de 100 (sin duplicar criterios), crea la pareja `PENDING` si no existe y omite
  `PROCESSED`/`FAILED` y las parejas `ERROR`/`PENDING` aún no vencidas. Antes de procesar,
  prepara los adjuntos de cada correo: si no están `DOWNLOADED` o el fichero no existe en disco
  invoca `MailAttachmentDownloadUseCase.downloadIfNeeded` y relee el registro; si sigue sin estar
  disponible o no puede leerse el fichero, falla la pareja con `ATTACHMENT_DOWNLOAD_FAILED` sin
  invocar al procesador. Con los adjuntos disponibles construye `List<MailAttachment>` (nombre,
  MIME y bytes) y llama al procesador del catálogo con `MailProcessingContext(message,
  attachments, account.groupId(), filter)`. Una excepción del procesador se traduce en
  `PROCESSOR_EXCEPTION` (sin `getMessage()` ni contenido) y un resultado nulo en
  `PROCESSOR_INVALID_RESULT`; un fallo o descarga fallida no detiene las demás parejas y un
  correo puede tener parejas independientes en varios filtros. El procesador ausente del catálogo
  aborta el run como `FAILED` sin consumir intentos (se retomará en el siguiente ciclo).
- **Reintentos y contrato idempotente**: cada fallo incrementa `attempts`; si
  `attempts >= maxAttempts` la pareja pasa a `FAILED` sin próximo intento, y si no pasa a
  `ERROR` con espera `min(retryBaseDelay * 2^(attempts-1), retryMaxDelay)` (el primer fallo espera
  `retryBaseDelay`). Por defecto máximo 5 intentos, espera base 5 minutos y tope 24 horas
  (`MailFilterExecutionSettings`, validado al arrancar). La ejecución es *at-least-once* (RSK-153):
  si el proceso cae tras procesar y antes de persistir `PROCESSED`, la pareja se reintenta, por
  lo que `MailProcessor` debe ser **idempotente** (ADR-022); el ejemplo de pruebas contabiliza por
  `(filterId, messageId)` y no repite efectos al reprocesar. La selección puede consumir tiempo y
  memoria en cuentas grandes (RSK-152) y el ejecutor acotado (2 hilos, cola 50) limita la
  concurrencia (RSK-154).
- **Planificador y concurrencia**: `MailFilterExecutionScheduler` sondea con
  `app.mail-filters.execution.poll-cron` (cada minuto UTC por defecto; `-` desactiva) e invoca
  `MailFilterScheduledExecutionService.runDueFilters`, que recorre
  `MailFilterRepository.findAllActive()` (activos y no eliminados), omite filtros de cuentas que
  no están `CONNECTED` y calcula vencimiento como `ahora >= última ejecución + periodicityMinutes`
  (sin run previo vence inmediatamente). Activar/desactivar o cambiar la periodicidad surte efecto
  sin reiniciar. Por cada filtro vencido `MailFilterRunLauncher` adquiere un bloqueo ShedLock no
  bloqueante por filtro (`mail-filter-run-<filterId>`, `lock-at-most-for` 30m y
  `lock-at-least-for` 0s configurables), revalida filtro/cuenta/vencimiento bajo el bloqueo,
  cierra runs huérfanos (`finishedAt = null` → `FAILED`), crea el run `SCHEDULED` y envía la tarea
  al ejecutor acotado `mailFilterExecutionThreadPoolTaskExecutor` (adapter
  `MailFilterRunAsyncExecutorAdapter`); la tarea libera el bloqueo en `finally`. El índice único
  parcial `ux_mail_filter_run_filter_running` respalda la exclusión en base de datos. Si el
  ejecutor rechaza la tarea, el run se cierra como `FAILED` y el error se propaga (manual → 500
  `INTERNAL_ERROR`; programado → se registra y ese filtro no cuenta como lanzado). Un run manual
  no se bloquea por periodicidad y puede lanzarse sobre filtros inactivos; si el bloqueo está
  ocupado responde `409 FILTER_RUN_IN_PROGRESS`. (RSK-154/155/156/157 documentados en el diseño.)
- **Endpoints** (`/api/v1/mail-filters`, sesión y CSRF en métodos mutantes; `ADMIN` escribe,
  `READER` o `ADMIN` consulta; respuestas descritas en la tabla de APIs):
  - `POST /{id}/run` (`ADMIN`, `202`) lanza un run `MANUAL` con el actor; `409
    FILTER_RUN_IN_PROGRESS` si ya hay uno en curso.
  - `POST /{id}/reprocess?all=false|true` (`ADMIN`, `202`) reinicia las parejas `ERROR`/`FAILED`,
    o todas con `all=true`, y lanza un run manual; si no hay filas afectadas lanza igualmente un
    run que termina con 0/0.
  - `POST /{id}/executions/{messageId}/reprocess` (`ADMIN`, `202`) reinicia una única pareja sea
    cual sea su estado y lanza un run que procesa solo ese correo sin reevaluar criterios;
    `404` si la pareja no existe o queda fuera de alcance.
  - `GET /{id}/executions?status=&page=&size=` (`READER`/`ADMIN`) lista las parejas paginadas por
    `received_at DESC, message_id DESC` (1 ≤ size ≤ 100, por defecto 20), con asunto, remitente y
    fecha del correo y filtro opcional `status` (`PENDING|PROCESSED|ERROR|FAILED`; un valor
    inválido responde `400 VALIDATION_ERROR`). Nunca incluye cuerpo ni adjuntos.
  - `GET /{id}/runs?page=&size=` (`READER`/`ADMIN`) devuelve el histórico paginado por inicio
    descendente.
  - `GET /{id}/summary` (`READER`/`ADMIN`) devuelve `lastRunAt`, `running` (existe run sin
    finalizar) y contadores `pending`, `processed`, `error`, `failed` (cero para los ausentes).
  Los seis endpoints se documentan con anotaciones OpenAPI y la traducción de errores en el
  controlador: `401 UNAUTHENTICATED`, `403 FORBIDDEN`/`CSRF_TOKEN_INVALID`, `404
  RESOURCE_NOT_FOUND` (módulo, filtro, cuenta o ejecución inexistente o fuera de alcance), `400
  VALIDATION_ERROR` (paginación o `status` inválido), `409 FILTER_RUN_IN_PROGRESS` y `500
  INTERNAL_ERROR` (incluido rechazo del ejecutor).
- **Auditoría y logs**: los runs manuales auditan `MAIL_FILTER_RUN_MANUAL` y los reprocesos
  `MAIL_FILTER_REPROCESSED` (entidad `MAIL_FILTER`, `entity_id` filtro, `group_id` de la cuenta y
  `new_value` con `runId`, `trigger`/`startedAt` o `scope`/`affected`/`messageId`); las
  ejecuciones programadas no generan `audit_log`, solo `mail_filter_run`. La auditoría es
  tolerante a fallos y nunca incluye asunto, remitente ni contenido. Los logs de ejecución
  registran solo ids, estados, intentos, contadores y clase de excepción; nunca asunto,
  remitente, cuerpo, nombre ni ruta de adjunto, bytes ni tokens.
- **Configuración**: `app.mail-filters.execution.*` (`poll-cron`, `max-attempts`,
  `retry-base-delay`, `retry-max-delay`) y `app.scheduling.mail-filter-run.*`
  (`lock-at-most-for`, `lock-at-least-for`), documentadas en `.env.example`; valores inválidos
  hacen fallar el arranque nombrando la propiedad y su variable de entorno sin mostrar el valor.
  Sin dependencias Maven nuevas; `docker-compose.yml` recibe las variables en la tarea de
  `devops`.
- **Pruebas**: unitarias de dominio, persistencia, configuración, lock y ejecutor acotados,
  `MailFilterRunProcessor`, `MailFilterRunLauncher`, `MailFilterExecutionService`,
  `MailFilterScheduledExecutionService`, scheduler y controlador/mapeo; integración con PostgreSQL
  efímero: `MailFilterExecutionApiIntegrationTest` (éxito, reintento con espera, `FAILED`,
  idempotencia, varios filtros, adjuntos previos, conflicto `409`, reproceso global y por correo,
  resumen, roles/alcance/CSRF, `status` inválido, auditoría, logs sin contenido y OpenAPI),
  `MailFilterExecutionRejectionIntegrationTest` (rechazo del ejecutor: `500` y run `FAILED`),
  `MailFilterSchedulerIntegrationTest` (periodicidades distintas, omisión de cuentas no
  `CONNECTED`, cambios sin reinicio, lock retenido y run huérfano) y
  `MailFilterRunLockAdapterIntegrationTest` (ShedLock real concurrente en PostgreSQL), con el
  procesador de ejemplo idempotente `IdempotentExampleProcessor` (contador y efecto por
  `(filterId, messageId)`, resultados, excepciones y bloqueos programables). En las pruebas que no
  miden el planificador se usa `app.mail-filters.execution.poll-cron=-`.

## Procesador de facturas Iberdrola y módulo de facturas (HIST-040)

Extrae los datos de facturas eléctricas de Iberdrola adjuntas en los correos, las guarda de forma
idempotente en `invoice`/`invoice_line` y las expone en el módulo de solo lectura `invoices`.

- **Dominio y parser** (`com.apphouse.invoices.domain`, Java puro salvo SLF4J si hace falta):
  modelos `Invoice`, `InvoiceLine`, enums de proveedor/tipo/línea, `InvoiceQuery`, `InvoicePage`,
  `InvoiceDetail`, excepciones, `IberdrolaInvoiceFailureReasons` y los puertos
  `PdfDocumentReader`, `InvoiceRepository` e `InvoiceQueryUseCase`.
  `IberdrolaBillParser` normaliza las líneas de entrada (espacios duros y repetidos) y genera
  filas con texto canónico sin acentos; localiza secciones y campos por patrones sobre las filas
  (sin depender de que la etiqueta empiece en un fragmento ni de posiciones fijas de columnas,
  admitiendo etiquetas unidas como `PERIODO DE FACTURACIÓN` y `Nº FACTURA` en el mismo fragmento)
  y conserva coordenadas solo para bloques ambiguos de cabecera. Interpreta importes y fechas
  españolas (`1.234,56`, `-12,34`, `€`, `%`, `kWh`, `kW`, `dd/mm/yyyy`, con espacio duro antes de
  `€`), extrae cabecera, resumen y detalle de los 15 tipos de línea y normaliza la moneda a `EUR`
  (HIST-042). Reconoce `IVA`, `IVA (*)` e `IVA REDUCIDO (*)` como líneas `VAT` y suma todas las
  líneas `VAT` del detalle; mantiene las líneas repetidas (periodos partidos: dos bloques de
  potencia, dos financiaciones de bono social, etc.) y admite la ausencia de líneas opcionales de
  energía, impuestos o servicios. Exige siempre periodo de facturación (inicio y fin válidos),
  número de factura no vacío, línea de detalle `TOTAL IMPORTE FACTURA` con importe y total de
  cabecera presente y coincidente; si falta alguno devuelve `NOT_IBERDROLA_INVOICE` sin datos
  parciales. Si `ENERGÍA CONSUMIDA` no aparece, emite una línea `ENERGY_CONSUMPTION` con importe 0.
  Si `SUBTOTAL + suma(IVA)` no coincide con `TOTAL IMPORTE FACTURA` o el total de cabecera difiere,
  devuelve `INVOICE_TOTALS_MISMATCH`; si no hay texto, `PDF_TEXT_UNAVAILABLE`.
- **PDFBox aislado** (`infrastructure/pdf.PdfBoxDocumentReader`, ADR-031): PDFBox 3.0.8 y
  BouncyCastle `bcprov-jdk18on`/`bcpkix-jdk18on` 1.86 fijados en `pom.xml`; lee texto por líneas y
  posición con `PDFTextStripper.setSortByPosition(true)` y `canExtractContent()`. Sin OCR. Devuelve
  resultados tipados de contraseña (`PASSWORD_REQUIRED`, `PASSWORD_INVALID`) y `TEXT_UNAVAILABLE`.
  `application.yml` fija `logging.level.org.apache.pdfbox` y `org.apache.fontbox` a `ERROR`; los
  errores no incluyen bytes, texto ni contraseña.
- **Procesador `IBERDROLA_ELECTRICITY_BILL`** (`invoices.application.service`,
  `IberdrolaElectricityBillProcessor`): bean descubierto por `MailProcessorCatalog`. Solo considera
  adjuntos PDF (`application/pdf` o extensión `.pdf`); si no hay, `NO_PDF_ATTACHMENT`. Procesa cada
  PDF de forma independiente: intenta abrirlo sin contraseña; si está cifrado aplica el estado del
  contexto (`ABSENT` → `PDF_PASSWORD_REQUIRED`, `UNAVAILABLE` →
  `PROCESSOR_PASSWORD_UNAVAILABLE`, `PRESENT` → reintenta con la contraseña y si PDFBox la rechaza
  `PDF_PASSWORD_INVALID`). Parsea, valida la coherencia y persiste con `InvoiceIngestionService`
  de forma idempotente: si existe la clave única `(owner_group_id, supplier_code,
  invoice_number)` devuelve éxito sin insertar, y una carrera contra el índice único se trata como
  existente (sin duplicar ni 500). Los PDFs válidos se guardan aunque otro adjunto falle (sin
  transacción común); el resultado es éxito solo si todos los PDFs considerados son válidos; si
  alguno falla devuelve `failure(primer motivo)` conservando los válidos ya guardados, y los
  reintentos posteriores son idempotentes (RSK-250, RSK-251). Nunca registra importes, nombres,
  direcciones, contraseñas ni contenido de adjuntos.
- **Persistencia `invoices`**: `InvoiceJpaEntity`/`InvoiceLineJpaEntity`, mappers explícitos,
  `InvoiceSpringDataRepository` (`JpaSpecificationExecutor`), `InvoiceLineSpringDataRepository` e
  `InvoicePersistenceAdapter` (alta de cabecera y líneas, detección de clave única, página con
  alcance de grupo, orden `issue_date DESC, id DESC`, filtros por proveedor y número parcial
  insensible a mayúsculas con comodines escapados y rango inclusivo de `issue_date`, detalle con
  líneas ordenadas). `InvoicesConfiguration` decide el wiring.
- **Módulo y permisos**: `DeclaredModule.INVOICES("invoices", false)`; `V17` inserta la fila
  activa y concede `ADMIN` a los administradores actuales; `ModuleCatalogVerifier` sigue
  arrancando. La política de `invoices` es de solo lectura con alcance `GROUP_SUBTREE`. No hay
  endpoints de escritura.
- **API REST** (`InvoiceController`, tag `invoices`, solo `GET`):
  - `GET /api/v1/invoices` (rol `READER` o `ADMIN` en `invoices`): página `InvoicePageResponse`
    con `content` de `InvoiceSummaryResponse` (`id`, `supplierCode`, `invoiceType`,
    `invoiceNumber`, `issueDate`, `billingPeriodStart`, `billingPeriodEnd`, `totalAmount`,
    `currency`), orden `issue_date DESC, id DESC`; parámetros `page` (≥ 0, defecto 0), `size`
    (1..100, defecto 20), `supplier?`, `invoiceNumber?`, `from?`, `to?` (`yyyy-MM-dd`); fechas
    inválidas o `from > to` → `400 VALIDATION_ERROR`.
  - `GET /api/v1/invoices/{id}`: `InvoiceDetailResponse` con todos los campos de cabecera (sin
    `source_*`) y `lines` (`InvoiceLineResponse` con todos los campos de `invoice_line`);
    inexistente o fuera del alcance de grupo → `404 RESOURCE_NOT_FOUND`; sin sesión → `401
    UNAUTHENTICATED`.
  - `InvoiceQueryService` aplica `AuthorizationUseCase.authorizeModule(..., "invoices")`,
    `requireScopeAvailable` y `requireElementInScope`. Sin códigos de error nuevos; los motivos
    estables del procesador se documentan en `docs/api/error-codes.md`.
- **Auditoría y logs**: la auditoría de filtros añade `hasProcessorPassword` sin contraseña ni
  cifrado (`docs/api/audit-actions.md`); no hay acciones de auditoría propias de facturas. Los logs
  solo contienen ids, estados y motivos, nunca datos personales, importes ni contenido.
- **Configuración**: sin variables de entorno nuevas; la contraseña del filtro reutiliza
  `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` (rotarla invalida las contraseñas guardadas, que quedan como
  `PROCESSOR_PASSWORD_UNAVAILABLE` hasta reconfigurarlas). `docker-compose.yml`, Dockerfile y CI
  no requieren cambios por esta historia.
- **Limitaciones**: solo Iberdrola electricidad (`IBERDROLA`, `ELECTRICITY`); sin OCR (PDFs
  escaneados fallan con `PDF_TEXT_UNAVAILABLE`); sin edición ni borrado manual de facturas; sin
  importación manual de PDFs; sin retención propia de facturas en esta historia (RSK-249); el
  número de factura es único por grupo y proveedor (RSK-250); las variantes de etiquetas o
  formatos no descritos devuelven `NOT_IBERDROLA_INVOICE` y no se versionan PDFs reales con datos
  personales (solo fixtures anonimizados o generados por código, RSK-259).
- **Pruebas**: dominio y parser (`InvoiceDomainModelTest`, `IberdrolaBillParserTest`), PDFBox
  (`PdfBoxDocumentReaderTest` con PDF normal, cifrado correcto/incorrecto/ausente y sin texto),
  procesador (`IberdrolaElectricityBillProcessorTest` con todos los motivos, varios PDFs y
  fallo aislado), alta (`InvoiceIngestionServiceTest` con idempotencia y carrera), persistencia
  PostgreSQL (`InvoicePersistenceIntegrationTest`), consulta y API
  (`InvoiceQueryServiceTest`, `InvoiceControllerTest`, `InvoiceApiIntegrationTest` con roles,
  alcance, filtros, paginación, validaciones, 401/404 y OpenAPI), procesado de extremo a extremo
  (`InvoiceProcessingIntegrationTest` con PDF válido, reproceso sin duplicar, varios PDFs, PDF
  cifrado y ausencia de secretos/datos personales en logs, respuestas y auditoría),
  `FlywayMigrationsIntegrationTest` (V15–V17 con `ddl-auto=validate`) y
  `HexagonalArchitectureTest` ampliado para `invoices`.

## Procesador de facturas Aqualia y documento de agua y basura (HIST-041)

Extrae de un PDF de Aqualia las facturas de agua y de basura asociadas a un mismo documento
(`document_number`), guarda dos filas `invoice` (`AQUALIA`/`WATER` y `AQUALIA`/`WASTE`), el detalle
de agua y el total a pagar, y los expone por la API de solo lectura existente.

- **Dominio y parser** (`invoices.domain`, Java puro): enums `InvoiceSupplier.AQUALIA`,
  `InvoiceType.WATER`/`WASTE` y 9 tipos de línea nuevos (`WATER_CONSUMPTION`, `METER_CANON`,
  `SUPPLY_CONNECTION`, `WATER_SUBTOTAL`, `WATER_VAT`, `WATER_TOTAL`, `WASTE_COLLECTION`,
  `WASTE_TOTAL`, `TOTAL_TO_PAY`); modelos `WaterInvoiceDetail` (18 campos),
  `InvoiceDraft`/`InvoiceDocument` (documento con dos facturas), `AqualiaInvoiceParseResult` y
  `AqualiaInvoiceFailureReasons`; `Invoice` añade `issuer_name`, `issuer_tax_id`,
  `document_number` y `payment_total_amount`; `InvoiceLine` añade `limit_quantity`,
  `tax_base_amount`, `vat_rate`, `vat_amount` y `total_amount`; `InvoiceDetail` incorpora
  `waterDetail` nullable. `AqualiaBillParser` reutiliza `InvoicePdfTextSupport` (normalización
  tolerante de acentos, mayúsculas, espacios, `Nº`/puntos de relleno, números y fechas españoles)
  compartido con `IberdrolaBillParser` sin cambiar su comportamiento. Reconoce `Aqualia`/`FCC
  Aqualia` y la estructura de dos facturas; tolera cabeceras de conceptos con rótulos combinados
  en un mismo fragmento (`Base Imponible Importe I.V.A. Importe Total`) detectando los rótulos
  por texto normalizado y reconstruyendo las columnas faltantes de cada sección a partir de los
  valores numéricos de sus filas de datos; extrae contrato, suministro (dirección y población
  concatenadas en `supply_address`), contador/lecturas/consumo, bloques de consumo, conceptos con
  base e IVA (`vat_rate` 0 para exento), factura de agua y recibo de basura, y total a pagar del
  documento. Las líneas de agua son una `WATER_CONSUMPTION` por bloque, `METER_CANON`,
  `SUPPLY_CONNECTION`, `WATER_SUBTOTAL`, `WATER_VAT` y `WATER_TOTAL`; las de basura
  `WASTE_COLLECTION` y `WASTE_TOTAL`; `TOTAL_TO_PAY` se guarda una sola vez en la factura del agua
  (ADR-032) y `payment_total_amount` se repite en ambas cabeceras. Valida a céntimos
  `WATER_SUBTOTAL + WATER_VAT = WATER_TOTAL = total del agua` y `total agua + total basura =
  TOTAL_TO_PAY`, además de base + IVA de cada concepto y total de basura. Motivos estables:
  `NOT_AQUALIA_INVOICE` (documento no reconocido, campo obligatorio ausente o números de factura de
  agua y basura ausentes o coincidentes), `PDF_TEXT_UNAVAILABLE`, `INVOICE_TOTALS_MISMATCH`; nunca
  guarda ni expone NIF del titular, email, teléfono, historial, gráficas, cuenta bancaria ni
  códigos QR.
- **Procesador `AQUALIA_WATER_BILL`** (`invoices.application.service`,
  `AqualiaWaterBillProcessor`): bean `MailProcessor` descubierto por `MailProcessorCatalog` que
  comparte `PdfInvoiceProcessingSupport` con Iberdrola (selección de adjuntos PDF, lectura con
  contraseña redactada `ABSENT`/`UNAVAILABLE`/`PRESENT` y motivos `NO_PDF_ATTACHMENT`,
  `PDF_PASSWORD_REQUIRED`, `PROCESSOR_PASSWORD_UNAVAILABLE`, `PDF_PASSWORD_INVALID` y
  `PDF_TEXT_UNAVAILABLE`). Procesa cada PDF de forma independiente: los válidos se conservan aunque
  otro falle y el resultado es éxito solo si todos los considerados son válidos (si alguno falla
  devuelve el primer motivo). Persiste con `InvoiceIngestionService.ingestDocument` y
  `InvoiceRepository.saveDocument` en una transacción para las dos facturas, sus líneas y el
  detalle de agua, de forma idempotente por `(owner_group_id, supplier_code, invoice_number)`: si
  el documento ya existe devuelve éxito sin insertar, si faltase una de las dos filas inserta solo
  la que falta y una carrera contra `ux_invoice_owner_supplier_number` se resuelve como existente.
  Los logs solo incluyen ids, estados y motivos; nunca importes, nombres, direcciones, consumos,
  contraseñas ni contenido.
- **Persistencia**: `V18` añade las columnas y `water_invoice_detail`; entidades JPA y mappers
  ampliados, `WaterInvoiceDetailJpaEntity` con `@Id invoiceId` y su repositorio Spring Data;
  `InvoicePersistenceAdapter.saveDocument` guarda en transacción única y `findById` carga el
  detalle de agua; `InvoiceSpecifications` filtra por `document_number` parcial sin distinguir
  mayúsculas con comodines escapados.
- **API REST** (sin endpoints nuevos): `GET /api/v1/invoices` acepta `documentNumber?` (máximo 64,
  parcial sin distinguir mayúsculas, mismo criterio que `invoiceNumber`), admite `supplier=AQUALIA`
  y añade `documentNumber` y `paymentTotalAmount` a `InvoiceSummaryResponse`;
  `GET /api/v1/invoices/{id}` añade `issuerName`, `issuerTaxId`, `documentNumber`,
  `paymentTotalAmount`, `waterDetail` (`WaterInvoiceDetailResponse` nullable con los 18 campos) y
  los campos fiscales de línea (`limitQuantity`, `taxBaseAmount`, `vatRate`, `vatAmount`,
  `totalAmount`). Se mantienen orden, paginación, alcance, permisos (`READER`/`ADMIN` en
  `invoices`), códigos de error y `400`/`401`/`404`.
- **Motivos, logs y auditoría**: los motivos del procesador se documentan en
  `docs/api/error-codes.md`; no hay acciones de auditoría nuevas (`docs/api/audit-actions.md` sin
  cambios) y no se registran importes, nombres, direcciones, consumos, contraseñas ni contenido.
- **Limitaciones**: solo el formato de factura de Aqualia con dos facturas (agua y basura);
  variaciones del PDF pueden devolver `NOT_AQUALIA_INVOICE` o importes incompletos (RSK-252); sin
  OCR; sin edición, borrado ni retención propia de facturas (RSK-253); los números de factura de
  agua y basura son obligatorios y distintos porque comparten clave única (RSK-254); `TOTAL_TO_PAY`
  se guarda una vez en la factura del agua y `payment_total_amount` se repite en ambas cabeceras
  (RSK-255); los `CHECK` ampliados de `V18` exigen persistir los nuevos valores (RSK-256).
- **Pruebas**: `AqualiaBillParserTest` (fixtures anonimizados
  `invoices/aqualia-sample-anonymized.pdf` e
  `invoices/aqualia-sample-combined-header-anonymized.pdf`, cabeceras de conceptos combinadas y
  separadas, reconstrucción de columnas e inferencia imposible, casos límite, formatos españoles,
  bloques, conceptos, IVA exento, totales incoherentes, documento no Aqualia, texto vacío y
  números ausentes o coincidentes), `PdfBoxDocumentReaderTest` (lectura del fixture anonimizado
  con cabecera combinada), `AqualiaWaterBillProcessorTest` (motivos de contraseña/texto, varios PDFs con
  fallo aislado, idempotencia y logs sin datos sensibles), `InvoicePdfTextSupportTest`,
  `InvoiceDomainModelTest`, `InvoiceIngestionServiceTest`, `InvoicePersistenceIntegrationTest`
  (dos filas por documento, detalle de agua, checks y unicidad), `InvoiceProcessingIntegrationTest`
  y `InvoiceApiIntegrationTest` (procesado completo normal y cifrado, reproceso sin duplicar, API
  con `supplier=AQUALIA`/`documentNumber`, detalle con `waterDetail` y campos fiscales,
  roles/alcance/401/404) y `FlywayMigrationsIntegrationTest` (`V18` con `ddl-auto=validate`).

## Errores, códigos estables y bloqueo optimista

Todas las respuestas de error usan `ErrorResponse` con `status`, `code`, `message`, `details`,
`fieldErrors`, `timestamp` y `path`. `code` es estable (mayúsculas con guion bajo) y el frontend
debe traducir por `code`; `message` es informativo en español. `details` y `fieldErrors` son
siempre listas (vacías si no aplican). El catálogo completo de códigos de error y de campo está en
[`docs/api/error-codes.md`](../docs/api/error-codes.md), y una prueba automática
(`ErrorCodesCatalogTest`) verifica que todos los valores de `ErrorCode` y `FieldErrorCode` aparecen
en ese documento.

| Situación | HTTP | `code` |
|---|---|---|
| Validación de entrada (incluye `fieldErrors` con `field`, `code` y `message`) | `400` | `VALIDATION_ERROR` |
| Petición mal formada o error de contenedor no de validación | `400` | `MALFORMED_REQUEST` |
| Sin sesión, usuario inexistente o usuario no `APPROVED` (revalidado en cada petición) | `401` | `UNAUTHENTICATED` |
| Escritura con rol distinto de `ADMIN` dentro del alcance | `403` | `FORBIDDEN` |
| Token CSRF ausente o inválido en métodos no seguros (`POST`/`PUT`/`PATCH`/`DELETE`, etc.) de cualquier ruta | `403` | `CSRF_TOKEN_INVALID` |
| Ruta/recurso inexistente, módulo inaccesible (inactivo, sin fila o `NO_ACCESS`) o elemento/grupo fuera del alcance visible | `404` | `RESOURCE_NOT_FOUND` |
| Verbo HTTP no permitido | `405` | `METHOD_NOT_ALLOWED` |
| Conflicto de versión (bloqueo optimista) | `409` | `OPTIMISTIC_LOCK_CONFLICT` |
| Intento de desactivar un módulo del sistema (`users`, `groups`, `modules`, `access-logs`) | `409` | `SYSTEM_MODULE_PROTECTED` |
| Nombre de grupo duplicado entre hermanos | `409` | `GROUP_NAME_DUPLICATED` |
| Movimiento de grupo que crearía un ciclo | `409` | `GROUP_CYCLE` |
| Destino de movimiento fuera del subárbol visible | `409` | `GROUP_MOVE_OUT_OF_SCOPE` |
| Eliminar un grupo con grupos hijos | `409` | `GROUP_HAS_CHILDREN` |
| Eliminar un grupo con usuarios asignados | `409` | `GROUP_HAS_USERS` |
| Mover o eliminar el grupo raíz | `409` | `GROUP_ROOT_PROTECTED` |
| Transición de estado de usuario no permitida | `409` | `INVALID_STATE_TRANSITION` |
| Rol solicitado o actual del usuario superior al rol propio en el módulo | `403` | `ROLE_EXCEEDS_OWN` |
| Auto-deshabilitación de un administrador | `409` | `SELF_DISABLE_FORBIDDEN` |
| Reducción del propio rol en el módulo `users` | `409` | `SELF_ROLE_REDUCTION_FORBIDDEN` |
| Operación que dejaría `users` sin administradores aprobados | `409` | `LAST_ADMIN_PROTECTED` |
| Eliminar una cuenta de correo con datos sincronizados o filtros | `409` | `MAIL_ACCOUNT_HAS_DATA` |
| Ya existe una cuenta de correo con ese email (sin distinguir mayúsculas) | `409` | `MAIL_ACCOUNT_EMAIL_DUPLICATED` |
| Transición de estado de cuenta de correo no permitida (manual, autorizar `DISABLED` o sincronizar una cuenta no `CONNECTED`) | `409` | `MAIL_ACCOUNT_INVALID_STATE_TRANSITION` |
| Ya hay una sincronización de correo en curso para la cuenta | `409` | `SYNC_IN_PROGRESS` |
| Ya hay una ejecución en curso para el filtro de correo | `409` | `FILTER_RUN_IN_PROGRESS` |
| `Content-Type` no soportado | `415` | `UNSUPPORTED_MEDIA_TYPE` |
| Error interno (sin detalles internos) | `500` | `INTERNAL_ERROR` |

Los códigos de campo (`fieldErrors[].code`) son `REQUIRED` (`NotNull`/`NotBlank`/`NotEmpty`),
`SIZE` (`Size`/`Min`/`Max`/`Length`), `PATTERN` (`Pattern`/`Email`/`ValidEmail`) e `INVALID_VALUE`
(resto, incluido `typeMismatch`).

Bloqueo optimista y convención de `version`:

- Las entidades administrables (`app_user`, `app_group` y `app_module`) llevan `version` entera
  gestionada por JPA con `@Version`; el dominio la maneja como un valor simple `int` sin
  dependencias hacia JPA. Los adaptadores usan `saveAndFlush` para devolver la versión actualizada
  y detectar el conflicto al guardar.
- Los endpoints que modifican datos de una entidad exigen `version` en el cuerpo (si falta, `400`
  `VALIDATION_ERROR` con `fieldErrors` y `code = REQUIRED`) y devuelven la entidad con la nueva
  versión.
- Si la versión enviada no coincide con la actual (dos modificaciones concurrentes sobre la misma
  versión), la API responde `409 OPTIMISTIC_LOCK_CONFLICT` sin detalles internos.
- Las acciones de cambio de estado (aprobar, rechazar, deshabilitar, etc.) no exigen `version`
  porque se validan por el estado actual.
- `GET /api/v1/auth/me` expone ya `version` del usuario y `group.version` del grupo.

## Arranque local

Con PostgreSQL disponible y las variables `APP_DB_URL`, `APP_DB_USERNAME`, `APP_DB_PASSWORD`,
`GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` y `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` (y
`APP_INITIAL_ADMIN_EMAIL` si la base está vacía) exportadas en el entorno:

```bash
# Perfil local: habilita /v3/api-docs y Swagger UI
./mvnw spring-boot:run -Dspring-boot.run.profiles=local

# Perfil por defecto (sin Swagger UI ni /v3/api-docs)
./mvnw spring-boot:run
```

La aplicación escucha en `${SERVER_PORT:8080}`. Sin las variables de base de datos, sin las
credenciales del cliente OAuth2 de Google o sin `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` el arranque
falla (no hay credenciales ni clave por defecto). Los dominios permitidos y la URL base del
frontend se ajustan con `APP_AUTH_ALLOWED_EMAIL_DOMAINS` y `APP_FRONTEND_URL` (en `local` tiene por
defecto `http://localhost:4200`; fuera de `local` es obligatoria), y la sesión con
`APP_SESSION_COOKIE_SECURE` y `APP_SESSION_TIMEOUT`. En `local`, la URL de callback de `mailbox`
tiene por defecto `http://localhost:8080/api/v1/mailbox/oauth/callback`; fuera de `local` es
obligatoria (`APP_MAILBOX_OAUTH_REDIRECT_URI`). El TTL del `state` OAuth2 se ajusta con
`APP_MAILBOX_OAUTH_STATE_TTL` (`10m` por defecto).

## Ejecución

```bash
# Compilar, ejecutar pruebas y verificar cobertura (JaCoCo)
./mvnw verify

# Empaquetar
./mvnw clean package

# Ejecutar el jar (con las variables de entorno de BBDD ya definidas)
java -jar target/app-house-backend-0.1.0-SNAPSHOT.jar
```

## Testing

```bash
./mvnw verify
```

En Windows PowerShell: `.\mvnw.cmd verify`.

| Prueba | Tipo |
|---|---|
| Dominio, servicios de aplicación, mappers, adaptadores unitarios, configuración y runner (`groups`, `modules`, `users`, `ping`, `shared`, `auth`, `audit`) | Unitarias (JUnit 5 + Mockito) |
| `PingControllerTest` | `@WebMvcTest` |
| `DeclaredModuleTest`, `ModuleTest`, `ModuleCatalogServiceTest`, `UserVisibleModulesServiceTest`, `ModuleResponseMapperTest`, `MeModuleResponseMapperTest`, `ModuleCatalogVerifierTest`, `ModuleConfigurationTest`, `UserConfigurationTest` | Unitarias (JUnit 5 + Mockito) de dominio, servicios, mappers, configuración y verificador de arranque |
| `GlobalExceptionHandlerTest`, `ApiErrorControllerTest` (500, 404, 405, 400, 415, 401, 403 y 409, incluido `ApiException`) | MockMvc standalone (manejo de errores) |
| `ErrorCodesCatalogTest` | Catálogo `docs/api/error-codes.md` sincronizado con `ErrorCode`/`FieldErrorCode` (incluye `SYSTEM_MODULE_PROTECTED`) |
| `GroupPersistenceIntegrationTest`, `UserPersistenceIntegrationTest`, `UserModuleRolePersistenceIntegrationTest`, `ModulePersistenceIntegrationTest`, `InitialAdminIntegrationTest`, `PingApiIntegrationTest`, `ApiDocsDisabledByDefaultTest`, `AuthApiIntegrationTest`, `ModulesApiIntegrationTest`, `MeModulesApiIntegrationTest`, `GroupsApiIntegrationTest`, `UsersAdministrationApiIntegrationTest`, `AuditPersistenceIntegrationTest`, `AuditApiIntegrationTest` | `@SpringBootTest` + PostgreSQL efímero (Testcontainers) y/o MockMvc |
| `UserNotificationIntegrationTest`, `UserNotificationFailureIntegrationTest` | Integración con servidor SMTP simulado `FakeSmtpServer` (éxito y fallo de envío) |
| `AuthorizationServiceTest`, `ScopeFilterTest`, `ExampleResourceAuthorizationTest`, `ApprovedUserFilterTest` | Unitarias (JUnit 5 + Mockito) del motor de autorización, política por módulo/operación, árbol de tres niveles, alcance, precedencia 401/404/403, filtro de consultas en memoria, recurso de ejemplo en `src/test` y filtro de sesión `ApprovedUserFilter` |
| `UserAdministrationServiceTest`, `UserAdministrationControllerTest`, `UserAdministrationDomainModelsTest`, `UserAdministrationResponseMapperTest`, `SmtpUserNotificationAdapterTest` | Unitarias (JUnit 5 + Mockito) de caso de uso, controlador, dominio, mapper y adaptador SMTP |
| `ModuleCatalogStartupFailureTest` | Arranque fallido cuando falta un módulo declarado en código |
| `FlywayMigrationsIntegrationTest` | Integración PostgreSQL con Flyway programático sobre esquemas dedicados: V5 (módulos idempotentes), V6 (concesión `ADMIN` idempotente sin pisar roles), V7 (tabla `shedlock`), V14 (`attachments_reconciled_at` nullable en `mail_sync_state`) y V15–V17 (`processor_password_encrypted`, `invoice`/`invoice_line`, módulo `invoices` y `ADMIN` inicial) |
| `SchedulingConfigurationTest`, `SchedulingLockIntegrationTest`, `SchedulingConfigurationOverrideIntegrationTest` | Configuración ShedLock (anotaciones y `LockProvider` JDBC), exclusión mutua entre dos proveedores sobre PostgreSQL y override de duraciones por tarea |
| `MailAccountTest`, `MailboxDomainModelTest` | Unitarias de dominio: validaciones, transiciones permitidas/prohibidas, `markConnected`/`markError`/`recordError`, versión y modelos de mensajes |
| `MailAccountServiceTest`, `MailAccountOAuthServiceTest` | Unitarias (JUnit 5 + Mockito) del CRUD/estado con autorización/auditoría y del flujo OAuth2 (flujo correcto, reconexión, denegación, `state` inválido/caducado, duplicado, mismatch, `invalid_grant`, fallos de perfil/scope, `DISABLED`/inexistente y redirección) |
| `AesGcmTokenCipherTest`, `HttpSessionOAuthStateStoreTest`, `MailboxFrontendRedirectsTest`, `MailboxSettingsTest`, `MailboxStartupFailureTest`, `MailboxConfigurationTest` | Unitarias de infraestructura: cifrado AES-GCM (IV aleatorio, manipulación, clave inválida, sin token en errores), `state` en sesión (un solo uso, otra sesión, caducidad, poda y serialización/deserialización del mapa conservando cuenta, actor, caducidad y consumo único), redirección fija, validación de configuración, igualdad por contenido de la clave y arranque fallido |
| `GoogleOAuthClientTest`, `GmailMailboxGatewayTest` | Adaptadores REST con `MockRestServiceServer`: autorización/token/perfil/revocación, listado y paginación con mensajes `format=full`, partes anidadas y adjunto en la parte raíz `root` (y su resolución al descargar), mensaje, adjunto Base64 URL-safe, errores y solo `GET` |
| `MailAccountPersistenceAdapterTest`, `MailAccountPersistenceIntegrationTest`, `MailboxApiIntegrationTest` | Adaptador JPA, persistencia PostgreSQL (tabla V8, FK, email único case-insensitive, emails nulos múltiples, versión optimista, alcance y paginación) e integración MockMvc del flujo completo crear → authorize → callback → `CONNECTED`, denegación, `state` inválido, duplicado, mismatch, revocación, roles/alcance, CSRF, borrado con/sin datos, OpenAPI y ausencia del token en respuestas/auditoría |
| `MailSyncDomainModelTest`, `MailMessageServiceTest`, `MailSyncServiceTest`, `MailSyncSchedulerTest`, `MailSyncLockAdapterIntegrationTest` | Dominio de mensajes/adjuntos/sincronización (incluida `attachmentsReconciledAt` y sus transiciones); caso de uso de consultas (filtros, paginación, alcance, detalle, 404); sincronización (primera carga con/sin fecha de inicio, incremental por marca de agua, idempotencia, paginación, `hasAttachments` derivado de los adjuntos extraídos, reconciliación keyset en lotes de 100, marca `attachments_reconciled_at`, idempotencia y conservación de la marca, fallo parcial aislado con reintento, independencia de fallos de correos nuevos, conservación de adjuntos, fallos parciales, marca de agua sin huecos, descifrado/listado fallidos, `invalid_grant` → cuenta `ERROR`, bloqueo, sincronización manual y `getSyncState`, logs redactados sin contenido); scheduler (cron configurable y tolerancia a fallos); bloqueo ShedLock por cuenta (exclusión mutua, `isLocked`, liberación idempotente, expiración, validaciones) |
| `MailMessagePersistenceIntegrationTest`, `MailSyncStatePersistenceIntegrationTest`, `MailSyncApiIntegrationTest` | Persistencia PostgreSQL (`V9`/`V14`, `ddl-auto=validate`, únicos, checks, FK/cascada/restricción, filtros con comodines escapados, rango inclusivo, orden y paginación, adjuntos por `partId`, candidatos de reconciliación, inserción idempotente de faltantes preservando adjuntos existentes, `attachments_reconciled_at`, `MailAccountUsageAdapter` real, estados de sincronización); integración MockMvc de `POST sync` (202/409/403/401/404/CSRF), `GET sync-state`, `GET messages` con filtros y paginación, `GET messages/{id}` con adjuntos (incluida parte raíz `root`) y estados, reconciliación de correo antiguo sin adjuntos en la siguiente sincronización conservando los existentes, fallo de reconciliación que no marca y reintenta, cuenta `ERROR` por `invalid_grant`, OpenAPI y catálogo de errores, con Gmail simulado y ejecutor síncrono de pruebas |
| `HexagonalArchitectureTest` | ArchUnit (límites hexagonal y dominio sin Spring/JPA, incluido `auth`, `groups.application`, `groups.api`, `modules.application`, `modules.api`, `users.api` y `mailbox`) |

Las pruebas de integración usan un PostgreSQL efímero de Testcontainers compartido por la suite
(`PostgresTestSupport`), con la imagen fijada por etiqueta y digest
(`postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`,
sobrescribible con `APP_TEST_POSTGRES_IMAGE`). Requieren un daemon Docker accesible: en este entorno
`DOCKER_HOST=tcp://dind:2375`; si Testcontainers no alcanza el puerto publicado del contenedor,
puede probarse `TESTCONTAINERS_HOST_OVERRIDE=dind`. Las pruebas cubren alta, consulta normalizada
por email, restricciones (email duplicado ignorando mayúsculas, FK de grupo, PK compuesta y FKs de
roles, unicidad de hermanos), árbol de grupos recursivo de tres niveles y arranque del
administrador (creación, idempotencia, errores y conflicto).


HIST-010 añade pruebas unitarias y de integración que **simulan Google sin llamadas reales** (no se
contacta con `accounts.google.com` ni `oauth2.googleapis.com`): claims OIDC controlados con
`DefaultOidcUser`/`OidcIdToken` y atributos, invocación del handler de éxito, sesiones `MockMvc` y
configuración de test con `client-id`/`client-secret` ficticios. Cubren los siete casos de login
(usuario nuevo, `PENDING`, `REJECTED`, `DISABLED`, `APPROVED`, email no verificado y dominio no
permitido), persistencia `PENDING` tras el rechazo, `/me` 200/401, callback OAuth2 de error,
arranque del flujo de autorización `302` hacia Google y el contrato OpenAPI en perfil `local`.
HIST-017 adapta esas pruebas al nuevo contrato: el callback redirige `302` al frontend (con
`error=<código>` en las denegaciones) y el logout con sesión y CSRF válido sigue en `204`/`401`,
mientras que sin CSRF o con CSRF inválido devuelve `403 CSRF_TOKEN_INVALID`.

HIST-011 añade pruebas de todos los errores (400/401/403/404/405/409/415/500) con `status`,
`code` y `fieldErrors`, mapeo de códigos de campo (`REQUIRED`, `SIZE`, `PATTERN`,
`INVALID_VALUE`), conflicto optimista con dos modificaciones sobre la misma versión en usuarios,
grupos y módulos, catálogo sincronizado con el código y contrato OpenAPI con el esquema de error
(`ErrorResponse`, `FieldErrorDetail`) y el campo `version` en usuario y grupo.

HIST-012 añade pruebas unitarias de `DeclaredModule`, `Module` (actualización conserva `id` y
`code` y valida el nombre), `ModuleCatalogService` (roles `READER`/`ADMIN`, `NO_ACCESS`, ausencia
de rol, usuario inexistente o no `APPROVED`, `PUT` solo con `ADMIN`, 404, bloqueo de desactivación
de módulos de sistema, desactivación/reactivación de negocio, versión enviada y código intacto) y
`UserVisibleModulesService` (solo activos con `READER`/`ADMIN`, excluye `NO_ACCESS`, ausencia e
inactivos con rol, usuario no aprobado o inexistente). `ModulesApiIntegrationTest` y
`MeModulesApiIntegrationTest` (MockMvc con sesión y CSRF) cubren `GET/PUT /api/v1/modules`,
`GET /api/v1/modules/{code}`, `POST`/`DELETE` `405`, `code` inmutable, conflicto optimista
`409 OPTIMISTIC_LOCK_CONFLICT` con dos modificaciones sobre la misma versión, sistema
`409 SYSTEM_MODULE_PROTECTED`, módulo de negocio inactivo oculto en `/api/v1/me/modules` y visible
en `/api/v1/modules` y las cuatro operaciones en `/v3/api-docs`. `ModuleCatalogVerifierTest` y
`ModuleCatalogStartupFailureTest` cubren la verificación al arrancar. Los datos de prueba se
limpian tras cada test y no se modifican los cuatro módulos semilla.

HIST-013 añade pruebas unitarias de dominio (`withDetails`, `changeParent` con versión y
`GroupCycleException`), servicio/con autorización provisional (árbol de tres niveles, alta,
lectura, modificación, borrado, movimiento, ciclos, alcance, roles `ADMIN`/`READER`/`NO_ACCESS`,
usuario no aprobado, sin grupo y paginación), adaptadores JPA (`saveAndFlush`, traducción de
unicidad y paginación ordenada por id), mapper de respuestas y configuración. `GroupsApiIntegrationTest`
cubre los ocho endpoints `/api/v1/groups` con MockMvc, sesión y CSRF: 201/200/204, validaciones
400, 401/403/404/409, ocultación 404 de grupos ajenos, árbol anidado, paginación, conflicto de
versión, limpieza de datos de prueba y contrato OpenAPI.

HIST-014 añade pruebas unitarias de dominio (`User` con todas las transiciones, `withDetails`,
`changeGroup` y versión), `UserAccessResolver` (rol `users`, subárbol, usuarios sin grupo visibles
solo con alcance sobre la raíz; sustituido por el motor en HIST-015), `UserAdministrationService` (listado/filtros, detalle con módulos,
contador, modificación, grupo, rol, aprobar/rechazar/reabrir/deshabilitar/rehabilitar, tope de
roles, protecciones propia y del último administrador y fallo de correo no revertido), adaptador
SMTP, mapper y controlador. `UsersAdministrationApiIntegrationTest` cubre con MockMvc, sesión y CSRF
los 11 endpoints de `/api/v1/users`, validaciones 400, códigos 401/403/404/409, filtros y
paginación, alcance de grupo, tope de roles, protecciones, conflicto de versión, efecto en la
siguiente petición del usuario afectado y contrato `/v3/api-docs`. `UserNotificationIntegrationTest`
y `UserNotificationFailureIntegrationTest` usan `FakeSmtpServer` (puerto dinámico) para verificar
correo de bienvenida, aviso a administradores del grupo raíz al registrarse o reabrir y que un fallo
SMTP no revierte la operación y queda en el log sin datos sensibles. Los datos de prueba se limpian
tras cada test preservando raíz, módulos semilla y administrador inicial.

HIST-028 (tanda 1 de backend) añade `lastAccessAt` a `UserResponse`/`UserDetailResponse` con pruebas
de mapper e integración (nulo y no nulo), ordena el listado paginado de usuarios con `PENDING` primero
e `id` ascendente en la propia consulta (el conteo mantiene el mismo predicado sin orden) con pruebas
de paginación y filtros, y permite leer `/api/v1/groups/tree` con rol `READER`/`ADMIN` de `users` sin
rol en `groups` (mismo subárbol, solo lectura; sin cambios en listado plano ni mutaciones), con pruebas
de alcance, ocultación y no regresión en `GroupManagementServiceTest` y `GroupsApiIntegrationTest`.

HIST-016 añade el módulo `audit` y sus pruebas: dominio, servicios de consulta con autorización y
alcance, validaciones de paginación/rango, retención de meses y límite exacto, `AuditLogService`,
mappers y DTOs; adaptadores tolerantes a fallos (registran `log.error` sin relanzar),
`GoogleAuthenticationService` (publica con IP/UA, actualiza `lastAccessAt`, un fallo del
publicador no rompe el login), handlers OAuth2 (extracción de IP/UA y `LOGIN_FAILED`),
`LogoutService`, servicios administrativos (un `AuditEvent` por acción con actor y valores
anterior/nuevo; fallo del recorder no altera la operación); integración con PostgreSQL
(`AuditPersistenceIntegrationTest`: Flyway `V4` y `ddl-auto=validate`, roundtrip JSONB, límites de
alcance de tres niveles, usuarios sin grupo/emails no registrados, filtros y orden, paginación,
retención con borrado de antiguos/conservación de recientes, doble ejecución concurrente sin error,
login real actualizando `last_access_at` y `access_log`); `AuditApiIntegrationTest` (MockMvc:
`GET /api/v1/access-logs` y `GET /api/v1/audit-logs`, 200/400/401/404, roles `READER`/`ADMIN`,
`NO_ACCESS`/módulo inactivo, fuera de alcance, filtros, paginación, contrato OpenAPI en perfil
`local` y logout registrando `LOGOUT`); `HexagonalArchitectureTest` ampliado y catálogo
`docs/api/audit-actions.md`.

HIST-015 añade el motor de autorización (`AuthorizationServiceTest` con 401 por email inválido,
inexistente o no aprobado; 404 por módulo inexistente, inactivo, `NO_ACCESS` o sin fila; `READER`
lectura y 403 en escritura; `ADMIN` lectura/escritura; `GLOBAL` para `modules` y `GROUP_SUBTREE`
para `access-logs` y resto; árbol de tres niveles; usuario sin grupo; precedencia con 404 de alcance
antes de 403; y dos lecturas seguidas sin caché), `ScopeFilterTest` (límites: alcance vacío,
elementos sin grupo y raíz), el recurso de ejemplo solo en `src/test/java/com/apphouse/authorization/example`
(dos módulos, tres roles, tres niveles, listado filtrado, acceso/creación fuera de alcance 404,
`READER` escribiendo en alcance 403 y módulo inactivo/sin rol 404) y `ApprovedUserFilterTest`
(rutas públicas, anónimo, aprobado, no aprobado/desconocido/email inválido → `InsufficientAuthenticationException`).
`UserPersistenceIntegrationTest` verifica `GroupScopeSpecification` frente a `ScopeFilter` sobre un
árbol de tres niveles y usuarios sin grupo. Las pruebas de integración existentes se actualizan a
los nuevos códigos: no aprobado → `401 UNAUTHENTICATED`; `NO_ACCESS`, sin rol, módulo desactivado o
fuera de alcance → `404 RESOURCE_NOT_FOUND` antes que `403`; `READER` escribiendo en alcance →
`403 FORBIDDEN`; sin sesión → `401`; `/api/v1/ping` y login siguen públicos; `/api/v1/auth/me` no
aprobado → `401`; se conservan `409` específicos (`GROUP_MOVE_OUT_OF_SCOPE`, etc.). El contrato
`/v3/api-docs` y las descripciones OpenAPI alinean las respuestas: las lecturas ya no declaran
`403`, mientras las escrituras conservan `403` para rol distinto de `ADMIN` en alcance o token CSRF
inválido (`CSRF_TOKEN_INVALID` desde HIST-017).

HIST-017 añade pruebas unitarias e integración de `AuthSettings`/`AuthConfiguration` (URL
obligatoria fuera de `local`, defecto local, esquemas y componentes inválidos, arranque fallido),
`FrontendRedirects` (éxito, cada código de denegación, `ERROR` y destino fijo ignorando parámetros
de la petición), `OAuth2LoginSuccessHandler`/`OAuth2LoginFailureHandler` (redirección 302,
limpieza de contexto, invalidación de sesión y borrado de `JSESSIONID`, evento `FAILED`),
`SessionCookie*IntegrationTest` (`HttpOnly`, `SameSite=Lax`, `Secure` por defecto, en `local` y
con override), `AuthFrontendUrlStartupFailureTest` y `AuthApiIntegrationTest` (cookie `XSRF-TOKEN`
legible, cabecera `X-XSRF-TOKEN`, `403 CSRF_TOKEN_INVALID` en métodos no seguros de `/api/v1/**` y
fuera de `/api/v1/**` con el matcher por defecto, exención de `GET`/`HEAD`/`OPTIONS`/`TRACE`,
OpenAPI con la cabecera en operaciones mutantes y sin CORS),
`UserTest`/`InitialAdminServiceTest`/`GoogleAuthenticationServiceTest`
(par de nombres vacío permitido, uno vacío rechazado y completado desde Google solo en login
`APPROVED` sin sobrescribir).

HIST-019 añade el módulo `mailbox` con migración `V8` y sus pruebas (ver tabla anterior): dominio,
servicios con Mockito, adaptadores REST con `MockRestServiceServer`, cifrado AES-GCM, `state` en
sesión, configuración/arranque, persistencia PostgreSQL e integración MockMvc del flujo OAuth2.
Las pruebas **no contactan con Google**: simulan el proveedor con dobles de `GoogleOAuthPort` y
`MailAccountUsagePort` y `MockRestServiceServer`; no usan secretos reales (las credenciales y la
clave de cifrado de `src/test/resources/application.properties` son ficticias). La suite de
integración usa el daemon `dind` de Testcontainers.

HIST-020 añade pruebas de dominio, `MailMessageService`, `MailSyncService`, `MailSyncScheduler`,
persistencia PostgreSQL (`mail_message`, `mail_attachment`, `mail_sync_state`, `V9`,
`ddl-auto=validate`, filtros escapados, orden/paginación, cascadas y checks, `MailAccountUsageAdapter`
real), bloqueo ShedLock por cuenta (`MailSyncLockAdapterIntegrationTest`) e integración MockMvc de
sincronización manual, estado, listado, detalle, cuenta `ERROR` por `invalid_grant` y OpenAPI. Las
pruebas no contactan con Google ni con Gmail: usan dobles de `GoogleOAuthPort` y `MailboxGateway`
y un ejecutor síncrono de pruebas (`MailSyncAsyncExecutor`); la suite usa PostgreSQL efímero en
`dind`.

HIST-018 añade pruebas de dominio y arranque para `mailbox`/`mail-filters` (`DeclaredModuleTest`,
`ModuleCatalogVerifierTest`, `ModuleCatalogStartupFailureTest`), `FlywayMigrationsIntegrationTest`
(V5-V7 sobre esquemas dedicados con Flyway programático), `InitialAdminIntegrationTest` y
`MeModulesApiIntegrationTest`/`UserVisibleModulesServiceTest` actualizados (roles `ADMIN` iniciales,
rol preexistente no pisado, visibilidad por rol/estado y desactivación de módulo de negocio),
`SchedulingConfigurationTest`, `SchedulingLockIntegrationTest` (dos proveedores independientes y
la misma tarea: solo una ejecuta; la siguiente adquiere tras liberar) y
`SchedulingConfigurationOverrideIntegrationTest` (override de duraciones por tarea);
`HexagonalArchitectureTest` amplía `net.javacrumbs..` en `audit.infrastructure` y añade la regla
de `shared.scheduling`.

HIST-040 añade pruebas de dominio y parser Iberdrola, `PdfBoxDocumentReader` (PDF normal,
cifrado y sin texto), `IberdrolaElectricityBillProcessor`, `InvoiceIngestionService`,
`InvoiceQueryService`, persistencia PostgreSQL e integración MockMvc (`InvoiceApiIntegrationTest`,
`InvoiceProcessingIntegrationTest`), contraseña de filtro cifrada en alta/edición/omisión/borrado
y conflicto, entrega redactada al procesador (`ProcessorPassword`), migraciones V15–V17,
`invoices` en `HexagonalArchitectureTest` y comprobaciones con valor centinela de que la
contraseña no aparece en respuestas, auditoría, logs ni `toString`, ni datos personales en logs.

JaCoCo genera CSV, HTML y XML en `target/site/jacoco/jacoco.*` y comprueba una cobertura de línea
global `>= 0.80` en `verify`. La única exclusión del check es `com.apphouse.Application` (bootstrap
sin lógica). Además, el código nuevo/modificado de HIST-009 se mide por separado y debe mantener
una cobertura `>= 80 %` (gate 3 del framework).

## APIs

| Método y ruta | Respuesta |
|---|---|

| `GET /api/v1/ping` | `200` con `{"status":"ok"}`; público |
| `GET /api/v1/auth/me` | `200` con el usuario autenticado y su grupo (`group` puede ser `null`), ambos con `version`; `401 UNAUTHENTICATED` uniforme si no hay sesión, el usuario no existe o no está `APPROVED` |
| `POST /api/v1/auth/logout` | `204` sin cuerpo; requiere sesión y CSRF válido (cookie `XSRF-TOKEN` + cabecera `X-XSRF-TOKEN` con el valor plano); `401 UNAUTHENTICATED` sin sesión y `403 CSRF_TOKEN_INVALID` sin CSRF o con CSRF inválido, conservando la sesión |
| `GET /api/v1/modules` | `200` con la lista de módulos (incluidos inactivos), ordenada por `code`; requiere rol `READER` o `ADMIN` sobre `modules`; `401`/`404` (sin rol, `NO_ACCESS` o inactivo) |
| `GET /api/v1/modules/{code}` | `200` con el módulo (`id`, `code`, `name`, `description`, `active`, `version`); mismo rol que el listado; `401`/`404 RESOURCE_NOT_FOUND` si no existe, está inactivo o no hay rol/`NO_ACCESS` |
| `PUT /api/v1/modules/{code}` | `200` con el módulo actualizado y la nueva `version`; cuerpo con `name`, `description`, `active` y `version`; `code` inmutable; requiere rol `ADMIN` sobre `modules`, sesión y CSRF; `400`/`401`/`403`/`404`/`409 SYSTEM_MODULE_PROTECTED`/`409 OPTIMISTIC_LOCK_CONFLICT`. No hay `POST` ni `DELETE` (`405 METHOD_NOT_ALLOWED`) |
| `GET /api/v1/me/modules` | `200` con los módulos activos del usuario autenticado `APPROVED` con rol `READER`/`ADMIN`, incluido su `role` y ordenados por `code`; los inactivos quedan ocultos; `401` uniforme |
| `GET /api/v1/access-logs` | `200` con la página de eventos de acceso (`content` de `id`, `userId`, `email`, `type`, `occurredAt`, `ip`, `userAgent`; `page`, `size`, `totalElements`, `totalPages`), orden descendente por fecha e `id`; parámetros opcionales `userId`, `type` (uno de los 8 tipos), `from`/`to` ISO-8601 inclusivos, `page` (`>= 0`, defecto `0`) y `size` (`1..100`, defecto `20`); requiere rol `READER` o `ADMIN` sobre `access-logs` y alcance disponible; `400`/`401`/`404` |
| `GET /api/v1/audit-logs` | `200` con la página de auditoría (`content` de `id`, `actorId`, `action`, `entityType`, `entityId`, `groupId`, `previousValue`, `newValue`, `occurredAt`), mismo orden y paginación; filtros opcionales `userId` (actor), `action` (`^[A-Z][A-Z0-9_]{0,63}$`), `from`/`to`; mismos roles, alcance y errores `400`/`401`/`404` |
| `POST /api/v1/groups` | `201` con el grupo creado (`id`, `name`, `description`, `parentId`, `createdAt`, `version`); cuerpo con `name` (obligatorio, máximo 120), `description` (máximo 500) y `parentId`; requiere rol `ADMIN` sobre `groups`, sesión y CSRF; `400`/`401`/`403`/`404` (padre inexistente o fuera del subárbol)/`409 GROUP_NAME_DUPLICATED` |
| `GET /api/v1/groups` | `200` con la lista plana del subárbol visible ordenada por `id`; requiere rol `READER` o `ADMIN` sobre `groups`; `401`/`404` (sin rol, `NO_ACCESS`, sin grupo o alcance vacío) |
| `GET /api/v1/groups/tree` | `200` con el subárbol visible como árbol anidado (`children`); requiere rol `READER` o `ADMIN` sobre `groups` o, si no lo tiene, sobre `users` (mismo alcance `GROUP_SUBTREE` y solo lectura; la escritura de grupos sigue exigiendo `ADMIN` en `groups`); `401`/`404` |
| `GET /api/v1/groups/{id}` | `200` con el grupo visible; `404 RESOURCE_NOT_FOUND` si no existe o queda fuera del subárbol; mismo rol que el listado; `401`/`404` |
| `PUT /api/v1/groups/{id}` | `200` con el grupo modificado y nueva `version`; cuerpo con `name`, `description` y `version`; requiere rol `ADMIN`, sesión y CSRF; `400`/`401`/`403`/`404`/`409 GROUP_NAME_DUPLICATED`/`409 OPTIMISTIC_LOCK_CONFLICT` |
| `DELETE /api/v1/groups/{id}` | `204` sin cuerpo; elimina un grupo vacío del subárbol visible; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404`/`409 GROUP_ROOT_PROTECTED`/`409 GROUP_HAS_CHILDREN`/`409 GROUP_HAS_USERS` |
| `PUT /api/v1/groups/{id}/parent` | `200` con el grupo movido y nueva `version`; cuerpo con `parentId` y `version`; requiere rol `ADMIN`, sesión y CSRF; `400`/`401`/`403`/`404` (grupo o destino inexistente)/`409 GROUP_ROOT_PROTECTED`/`409 GROUP_CYCLE`/`409 GROUP_MOVE_OUT_OF_SCOPE`/`409 GROUP_NAME_DUPLICATED`/`409 OPTIMISTIC_LOCK_CONFLICT` |
| `GET /api/v1/groups/{id}/users` | `200` con la página de usuarios (`content`, `page`, `size`, `totalElements`, `totalPages`), orden ascendente por `id` y parámetros `page` (`>= 0`, defecto `0`) y `size` (`1..100`, defecto `20`); requiere rol `READER` o `ADMIN`; `400`/`401`/`404` |
| `GET /api/v1/users` | `200` con la página de usuarios visibles del subárbol (`UserPageResponse`) con `lastAccessAt` (null si nunca ha accedido), ordenada con los `PENDING` primero y por `id` ascendente en el resto; filtros opcionales `status`, `groupId`, `page` y `size`; requiere rol `READER` o `ADMIN` sobre `users`; usuarios sin grupo (`PENDING`/`REJECTED`) visibles solo con alcance sobre la raíz; `400`/`401`/`404` |
| `GET /api/v1/users/pending-count` | `200` con `{"count": n}` de usuarios `PENDING` visibles; requiere rol `READER` o `ADMIN` sobre `users`; `401`/`404` |
| `GET /api/v1/users/{id}` | `200` con `UserDetailResponse`: datos, `lastAccessAt` (null si nunca ha accedido), `version` y todos los módulos activos con `code`, `name` y rol (`NO_ACCESS` si no hay fila o el usuario está `PENDING`/`REJECTED`); requiere rol `READER` o `ADMIN`; `401`/`404` (también si el usuario queda fuera del alcance) |
| `PATCH /api/v1/users/{id}` | `200` con `UserDetailResponse`; cuerpo con `firstName`/`lastName` (al menos uno, no vacíos, máximos 120/200) y `version`; requiere rol `ADMIN`, sesión y CSRF; `400`/`401`/`403`/`404`/`409 OPTIMISTIC_LOCK_CONFLICT` |
| `PUT /api/v1/users/{id}/group` | `200` con `UserDetailResponse`; cuerpo con `groupId` y `version`; solo `APPROVED`/`DISABLED` y grupo del subárbol visible; requiere rol `ADMIN`, sesión y CSRF; `400`/`401`/`403`/`404`/`409 INVALID_STATE_TRANSITION`/`409 OPTIMISTIC_LOCK_CONFLICT` |
| `PUT /api/v1/users/{id}/modules/{moduleCode}/role` | `200` con `UserDetailResponse`; cuerpo con `role` (`NO_ACCESS`/`READER`/`ADMIN`); módulo activo y usuario `APPROVED`/`DISABLED`; aplica tope de roles y protecciones de rol propio y último administrador; requiere rol `ADMIN`, sesión y CSRF; `400`/`401`/`403 ROLE_EXCEEDS_OWN`/`404`/`409` |
| `POST /api/v1/users/{id}/approve` | `200` con `UserDetailResponse`; cuerpo con `groupId` obligatorio y `modules` opcional (mapa `moduleCode` → rol; los no indicados quedan `NO_ACCESS`); `PENDING` → `APPROVED`, registra `approvedAt` y envía correo de bienvenida; requiere rol `ADMIN`, sesión y CSRF; `400`/`401`/`403`/`404`/`409 INVALID_STATE_TRANSITION` |
| `POST /api/v1/users/{id}/reject` | `200` con `UserDetailResponse`; `PENDING` → `REJECTED`, limpia grupo, `approvedAt` y roles; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404`/`409 INVALID_STATE_TRANSITION` |
| `POST /api/v1/users/{id}/reopen` | `200` con `UserDetailResponse`; `REJECTED` → `PENDING`, limpia grupo, `approvedAt` y roles y avisa a los administradores del grupo raíz; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404`/`409 INVALID_STATE_TRANSITION` |
| `POST /api/v1/users/{id}/disable` | `200` con `UserDetailResponse`; `APPROVED` → `DISABLED` conservando grupo, roles y `approvedAt`; protege la auto-deshabilitación y el último administrador; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404`/`409 SELF_DISABLE_FORBIDDEN`/`409 LAST_ADMIN_PROTECTED` |
| `POST /api/v1/users/{id}/enable` | `200` con `UserDetailResponse`; `DISABLED` → `APPROVED` conservando grupo, roles y `approvedAt`; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404`/`409 INVALID_STATE_TRANSITION` |
| `POST /api/v1/mailbox/accounts` | `201` con la cuenta creada (`MailAccountResponse`); cuerpo `{name, email, description?, groupId}` (nombre obligatorio ≤120; `email` obligatorio ≤320, con la misma validación lineal de formato que el dominio, normalizado a minúsculas y único sin distinguir mayúsculas; `description` opcional ≤500; grupo obligatorio); estado inicial `PENDING_AUTH`, sin token; requiere rol `ADMIN` sobre `mailbox`, sesión y CSRF; `400 VALIDATION_ERROR`/`401`/`403`/`404` (grupo inexistente o fuera del subárbol)/`409 MAIL_ACCOUNT_EMAIL_DUPLICATED` |
| `GET /api/v1/mailbox/accounts` | `200` con la página (`content`, `page`, `size`, `totalElements`, `totalPages`) ordenada por `id` ascendente y parámetros `page` (`>= 0`, defecto `0`) y `size` (`1..100`, defecto `20`); cada elemento es `MailAccountResponse`; solo cuentas de grupos del subárbol visible; requiere rol `READER` o `ADMIN` sobre `mailbox`; `400`/`401`/`404` |
| `GET /api/v1/mailbox/accounts/{id}` | `200` con `MailAccountResponse` (`id`, `name`, `email`, `description`, `groupId`, `status`, `connectedAt`, `lastErrorAt`, `lastErrorMessage`, `createdAt`, `version`; nunca incluye token); `401`/`404` si no existe o queda fuera del alcance; rol `READER`/`ADMIN` |
| `PUT /api/v1/mailbox/accounts/{id}` | `200` con la cuenta y nueva `version`; cuerpo `{name, description?, status?, version}` (`description` opcional ≤500: si se omite, es nula o está en blanco borra la descripción; el `email` es inmutable y, si se envía, se ignora); aplica las transiciones de estado de la tabla de `mailbox`; requiere rol `ADMIN`, sesión y CSRF; `400`/`401`/`403`/`404`/`409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION`/`409 OPTIMISTIC_LOCK_CONFLICT` |
| `DELETE /api/v1/mailbox/accounts/{id}` | `204` sin cuerpo; si la cuenta tiene datos devuelve `409 MAIL_ACCOUNT_HAS_DATA`; si está vacía revoca el token en Google best-effort y borra; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404`/`409` |
| `POST /api/v1/mailbox/accounts/{id}/authorize` | `200` con `{"authorizationUrl":"https://accounts.google.com/o/oauth2/v2/auth?..."}` (scope único `gmail.readonly`, `access_type=offline`, `prompt=select_account consent`, `login_hint` con el email registrado URL-encoded, `state` en sesión); cuenta `DISABLED` → `409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION`; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404`/`409` |
| `POST /api/v1/mailbox/accounts/{id}/sync` | `202` sin cuerpo; encola sincronización asíncrona de metadatos y adjuntos de una cuenta `CONNECTED`; si ya hay una en curso `409 SYNC_IN_PROGRESS`, si la cuenta no está `CONNECTED` `409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION`; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404`/`409` |
| `GET /api/v1/mailbox/accounts/{id}/sync-state` | `200` con `MailSyncStateResponse` (`accountId`, `watermark`, `lastSyncAt`, `result`, `newMessagesCount`, `inProgress`); campos nulos y `newMessagesCount=0` si nunca se sincronizó; requiere rol `READER`/`ADMIN` y alcance; `401`/`404` |
| `GET /api/v1/mailbox/accounts/{id}/messages` | `200` con `MailMessagePageResponse` (`content`, `page`, `size`, `totalElements`, `totalPages`) ordenado por `receivedAt DESC, id DESC`; filtros opcionales `sender`, `subject`, `from`, `to` y paginación `page`/`size`; requiere rol `READER`/`ADMIN` y alcance; `400`/`401`/`404` |
| `GET /api/v1/mailbox/messages/{id}` | `200` con `MailMessageDetailResponse` y sus adjuntos (`partId`, `filename`, `mimeType`, `sizeBytes`, `sha256`, `status`, `downloadedAt`); sin `gmailMessageId`, `gmailAttachmentId` ni `localPath`; `404` si no existe o la cuenta propietaria está fuera de alcance; requiere rol `READER`/`ADMIN`; `401`/`404` |
| `POST /api/v1/mailbox/attachments/{id}/download` | `200` con el contenido binario del adjunto, `Content-Type` guardado (o `application/octet-stream`), `Content-Length`, `X-Content-Type-Options: nosniff` y `Content-Disposition` seguro con fallback ASCII y `filename*`; sirve de local si ya está descargado o lo recupera de Gmail si la cuenta está `CONNECTED`; requiere rol `READER`/`ADMIN` sobre `mailbox`, sesión y CSRF; `401`/`403 CSRF_TOKEN_INVALID`/`404 RESOURCE_NOT_FOUND`/`409 MAIL_ACCOUNT_NOT_AVAILABLE`/`504 ATTACHMENT_DOWNLOAD_TIMEOUT` |
| `POST /api/v1/mail-filters` | `201` con `MailFilterResponse` siempre inactivo; cuerpo `{name, description?, accountId, criteria, processorCode, periodicityMinutes, processorPassword?}` (`processorPassword` opcional de solo escritura ≤500, se cifra y nunca se devuelve); nombre único por cuenta, criterios válidos, regex acotada, procesador del catálogo y periodicidad ≥ mínima; requiere rol `ADMIN` sobre `mail-filters`, sesión y CSRF; `400 INVALID_REGEX`/`PROCESSOR_NOT_FOUND`/`INVALID_PERIODICITY`/`VALIDATION_ERROR`/`401`/`403`/`404`/`409 MAIL_FILTER_NAME_DUPLICATED` |
| `GET /api/v1/mail-filters` | `200` con `MailFilterPageResponse` de filtros no eliminados visibles ordenados por `id` ascendente; filtros opcionales `accountId`, `active` y paginación `page`/`size` (`1..100`, defecto 20); requiere rol `READER`/`ADMIN` sobre `mail-filters`; `400`/`401`/`404` |
| `GET /api/v1/mail-filters/{id}` | `200` con `MailFilterResponse` (`groupId` de la cuenta); `401`/`404` si no existe, está eliminado o queda fuera del subárbol visible; requiere rol `READER`/`ADMIN` |
| `PUT /api/v1/mail-filters/{id}` | `200` con `MailFilterResponse` y nueva `version`; cuerpo igual al alta más `version` y `clearProcessorPassword?`: omitir o enviar vacío conserva la contraseña, un valor no vacío la sustituye y `clearProcessorPassword=true` la elimina (ambos a la vez → `400 VALIDATION_ERROR`); no altera `active`/`deleted` ni histórico; valida alcance en cuenta actual y nueva; requiere rol `ADMIN`, sesión y CSRF; `400`/`401`/`403`/`404`/`409 MAIL_FILTER_NAME_DUPLICATED`/`OPTIMISTIC_LOCK_CONFLICT` |
| `POST /api/v1/mail-filters/{id}/activate` | `200` con `MailFilterResponse`; si la cuenta está `DISABLED` responde `409 MAIL_FILTER_ACCOUNT_DISABLED`; si ya estaba activo no cambia; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404`/`409` |
| `POST /api/v1/mail-filters/{id}/deactivate` | `200` con `MailFilterResponse`; si ya estaba inactivo no cambia; no comprueba el estado de la cuenta; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404` |
| `DELETE /api/v1/mail-filters/{id}` | `204` sin cuerpo; borrado físico sin histórico o lógico (`deleted=true`, `active=false`) conservando histórico y liberando el nombre; audita `MAIL_FILTER_DELETED`; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404` |
| `GET /api/v1/mail-filters/{id}/matches` | `200` con `MailFilterMatchPageResponse` de correos ya registrados que coinciden con los criterios actuales (también filtro inactivo), paginados de forma exacta (`page`/`size`); requiere rol `READER`/`ADMIN`; `400`/`401`/`404` |
| `GET /api/v1/mail-filters/processors` | `200` con el array de `ProcessorResponse` (`{code}`) ordenado; catálogo global sin alcance de grupo; requiere rol `READER`/`ADMIN` sobre `mail-filters`; `401`/`404` |
| `GET /api/v1/mail-filters/accounts` | `200` con el array de `MailFilterAccountOptionResponse` (`{id, name, groupId, groupName}`) de cuentas del subárbol visible ordenadas por `id` ascendente; proyección de solo lectura sin email, token ni estado (`groupName` nulo si no se resuelve); requiere rol `READER`/`ADMIN` sobre `mail-filters`; `401`/`404` |
| `GET /api/v1/mail-filters/settings` | `200` con `MailFilterLimitsResponse` (`{minPeriodicityMinutes, regexMaxLength}`) desde `MailFilterSettings` sin exponer timeout ni secretos; requiere rol `READER`/`ADMIN` sobre `mail-filters`; `401`/`404` |
| `POST /api/v1/mail-filters/{id}/run` | `202` con `MailFilterRunResponse` del run `MANUAL` en curso (`finishedAt` y `result` nulos); requiere rol `ADMIN` sobre `mail-filters`, sesión y CSRF; `401`/`403`/`404`/`409 FILTER_RUN_IN_PROGRESS`/`500` (rechazo del ejecutor) |
| `POST /api/v1/mail-filters/{id}/reprocess` | `202` con `MailFilterRunResponse`; parámetro de consulta `all` (`false` por defecto: `ERROR`/`FAILED`; `true`: todas las parejas); requiere rol `ADMIN`, sesión y CSRF; `400`/`401`/`403`/`404`/`409 FILTER_RUN_IN_PROGRESS`/`500` |
| `POST /api/v1/mail-filters/{id}/executions/{messageId}/reprocess` | `202` con `MailFilterRunResponse`; reinicia y procesa solo esa pareja sin reevaluar criterios; requiere rol `ADMIN`, sesión y CSRF; `401`/`403`/`404` (sin pareja)/`409 FILTER_RUN_IN_PROGRESS`/`500` |
| `GET /api/v1/mail-filters/{id}/executions` | `200` con `MailFilterExecutionPageResponse` (`filterId`, `messageId`, `status`, `attempts`, `lastError`, fechas, `subject`, `sender`, `receivedAt`) ordenada por fecha del correo descendente; filtro opcional `status` (`PENDING`/`PROCESSED`/`ERROR`/`FAILED`), `page` (`>= 0`) y `size` (`1..100`, defecto 20); requiere rol `READER`/`ADMIN`; `400`/`401`/`404` |
| `GET /api/v1/mail-filters/{id}/runs` | `200` con `MailFilterRunPageResponse` del histórico de runs ordenado por inicio descendente; `page`/`size` (`1..100`, defecto 20); requiere rol `READER`/`ADMIN`; `400`/`401`/`404` |
| `GET /api/v1/mail-filters/{id}/summary` | `200` con `MailFilterSummaryResponse` (`lastRunAt`, `running`, `pending`, `processed`, `error`, `failed`); requiere rol `READER`/`ADMIN`; `401`/`404` |
| `GET /api/v1/invoices` | `200` con `InvoicePageResponse` (`content` de `InvoiceSummaryResponse` con `id`, `supplierCode`, `invoiceType`, `invoiceNumber`, `documentNumber`, `issueDate`, `billingPeriodStart`, `billingPeriodEnd`, `totalAmount`, `paymentTotalAmount`, `currency`, ordenada por `issueDate DESC, id DESC`, `page`, `size`, `totalElements`, `totalPages`); parámetros `page` (≥ 0, defecto 0), `size` (`1..100`, defecto 20), `supplier?`, `invoiceNumber?` (parcial sin distinguir mayúsculas), `documentNumber?` (máximo 64, parcial sin distinguir mayúsculas) y `from?`/`to?` (`yyyy-MM-dd` inclusivos); requiere rol `READER`/`ADMIN` sobre `invoices` y alcance de subárbol; `400 VALIDATION_ERROR` (fecha inválida, `from > to`, `documentNumber` mayor de 64 o paginación), `401`/`404` |
| `GET /api/v1/invoices/{id}` | `200` con `InvoiceDetailResponse` (cabecera completa sin `source_*` con `issuerName`, `issuerTaxId`, `documentNumber` y `paymentTotalAmount`, `waterDetail` nullable con los 18 campos y `lines` con `limitQuantity`, `taxBaseAmount`, `vatRate`, `vatAmount`, `totalAmount`, ordenadas por `sortOrder`/`id`); requiere rol `READER`/`ADMIN` sobre `invoices`; `404 RESOURCE_NOT_FOUND` si no existe, el módulo es inaccesible o queda fuera del alcance de grupo; `401`/`400` (id no numérico) |
| `GET /api/v1/mailbox/oauth/callback` | Público (`GET`, sin CSRF); consume el `state` de un solo uso y responde siempre `302` a `${APP_FRONTEND_URL}/mantenimiento/correo?result=<CONNECTED|DENIED|ERROR>&account=<id o vacío>`, sin JSON ni parámetros de la petición en el destino; exige que el email de Gmail coincida sin distinguir mayúsculas con el registrado (si no, `MAIL_ACCOUNT_EMAIL_MISMATCH` con `result=ERROR` y sin tocar la cuenta) |
| `GET /oauth2/authorization/google` | `302` hacia la autorización de Google; público |
| `GET /login/oauth2/code/google` | Callback OIDC; `302` a `APP_FRONTEND_URL` si el usuario queda `APPROVED`, o `302` a `${APP_FRONTEND_URL}/login?error=<código>` (`PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED`, `ERROR`) en denegaciones, sin dejar sesión válida; público |
| `GET /actuator/health` | Health check (`UP`), con grupos `liveness` y `readiness`; público |
| `GET /v3/api-docs` | Contrato OpenAPI (`app-house API`, versión `v1`); solo perfil `local` |
| `/error` (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`) | Error centralizado (`ErrorResponse`), sin Whitelabel ni traza. Los siete verbos se declaran explícitamente en `ApiErrorController` |

HIST-010 actualiza el contrato OpenAPI: esquema de seguridad `sessionCookie` (cookie `JSESSIONID`),
documentación de `GET /oauth2/authorization/google` (302/403), `GET /login/oauth2/code/google`
(redirecciones al frontend) y las operaciones de auth; HIST-017 documenta en `sessionCookie` los
atributos (`HttpOnly`, `SameSite=Lax`, `Secure` configurable e inactividad configurable), el
callback `302` a `APP_FRONTEND_URL` o `${APP_FRONTEND_URL}/login?error=<código>`, sin 401/403 JSON
en el callback, y un customizer añade el parámetro de cabecera obligatorio `X-XSRF-TOKEN` a toda
operación `POST`, `PUT`, `PATCH` y `DELETE` de `/api/v1/**` (no a las `GET`). HIST-012 añade al contrato las operaciones `GET /api/v1/modules`,
`GET /api/v1/modules/{code}`, `PUT /api/v1/modules/{code}` y `GET /api/v1/me/modules` con
`@SecurityRequirement(name = "sessionCookie")` y respuestas `ErrorResponse` (200/400/401/403/404/409).
HIST-013 añade al contrato las ocho operaciones de `/api/v1/groups` con
`@SecurityRequirement(name = "sessionCookie")` y respuestas de error uniformes; `PUT /{id}/parent`
exige `version` igual que el resto de modificaciones. HIST-014 añade al contrato las once
operaciones de `/api/v1/users` con `sessionCookie`, esquemas `UserResponse`, `UserDetailResponse`,
`UserPageResponse`, `UserModuleResponse`, `PendingCountResponse`, `UpdateUserRequest`,
`UpdateUserGroupRequest`, `UpdateUserModuleRoleRequest`, `ApproveUserRequest` y `ErrorResponse`.
Las anotaciones conviven con un customizer en `OpenApiConfiguration`. HIST-015 alinea las
descripciones de 401/403/404 con la precedencia del motor: las operaciones de lectura de
`/api/v1/modules`, `/api/v1/groups`, `/api/v1/users`, `/api/v1/auth/me` y `/api/v1/me/modules`
dejan de declarar `403` (solo `401` y, si procede, `404`), y las de escritura conservan `403` para
rol distinto de `ADMIN` en alcance o token CSRF inválido. HIST-016 añade al contrato
`GET /api/v1/access-logs` y `GET /api/v1/audit-logs` con `sessionCookie`, sus parámetros de filtro
y paginación y las respuestas `200`/`400`/`401`/`404` con `ErrorResponse`, junto a los esquemas
`AccessLogResponse`, `AccessLogPageResponse`, `AuditLogResponse` y `AuditLogPageResponse`.
HIST-019 añade las operaciones de `/api/v1/mailbox/accounts` (`POST`, `GET`, `GET /{id}`, `PUT`,
`DELETE`, `POST /{id}/authorize`) y el callback público `GET /api/v1/mailbox/oauth/callback` con
`sessionCookie`, `ErrorResponse` en los errores, el customizer de CSRF en las operaciones mutantes
(no en el callback `GET`) y los esquemas `MailAccountResponse`, `MailAccountPageResponse`,
`CreateMailAccountRequest`, `UpdateMailAccountRequest` y `AuthorizationUrlResponse`; el callback
documenta la respuesta `302` al frontend. HIST-037 actualiza el contrato de `mailbox`:
`POST /api/v1/mailbox/accounts` exige `email` y acepta `description` opcional con respuesta
`409 MAIL_ACCOUNT_EMAIL_DUPLICATED`, `PUT` acepta `description` y no declara `email`,
`MailAccountResponse` incluye `description`, y las anotaciones de `authorize` y del callback
documentan `prompt=select_account consent`, `login_hint` y la coincidencia obligatoria del email.
HIST-020 añade al contrato `POST /api/v1/mailbox/accounts/{id}/sync`,
`GET /api/v1/mailbox/accounts/{id}/sync-state`,
`GET /api/v1/mailbox/accounts/{id}/messages` y `GET /api/v1/mailbox/messages/{id}` con
`sessionCookie`, respuestas `ErrorResponse` (400/401/403/404/409 según la operación) y los
esquemas `MailSyncStateResponse`, `MailMessagePageResponse`, `MailMessageResponse`,
`MailMessageDetailResponse` y `MailMessageAttachmentResponse`, sin `gmailMessageId`,
`gmailAttachmentId` ni `localPath`; la operación de sincronización manual es mutante (`POST`) y
lleva la cabecera CSRF. HIST-021 añade al contrato generado desde anotaciones las nueve
operaciones de `/api/v1/mail-filters` (`POST`, `GET`, `GET /{id}`, `PUT /{id}`, `POST
/{id}/activate`, `POST /{id}/deactivate`, `DELETE /{id}`, `GET /{id}/matches` y `GET
/processors`) con `sessionCookie`, respuestas `ErrorResponse` (400/401/403/404/409 según la
operación) y los esquemas `CreateMailFilterRequest`, `UpdateMailFilterRequest`,
`MailFilterResponse`, `MailFilterCriteriaDto`, `TextCriterionDto`, `AttachmentCriteriaDto`,
`MailFilterPageResponse`, `MailFilterMatchPageResponse`, `MailFilterMatchMessageResponse` y
`ProcessorResponse`; los DTOs de criterios admiten `mode` y `value` y revalidan límites en
dominio. HIST-022 añade al contrato `POST /api/v1/mailbox/attachments/{id}/download` con
`sessionCookie`, respuesta `200` binaria (`string`/`binary`), cabecera CSRF por ser `POST` y
respuestas de error `ErrorResponse` (401/403/404/409/504) para
`MAIL_ACCOUNT_NOT_AVAILABLE` y `ATTACHMENT_DOWNLOAD_TIMEOUT`. HIST-023 añade al contrato
`POST /api/v1/mail-filters/{id}/run`, `POST /api/v1/mail-filters/{id}/reprocess`,
`POST /api/v1/mail-filters/{id}/executions/{messageId}/reprocess`,
`GET /api/v1/mail-filters/{id}/executions`, `GET /api/v1/mail-filters/{id}/runs` y
`GET /api/v1/mail-filters/{id}/summary` con `sessionCookie`, respuestas `202`/`200` y esquemas
`MailFilterRunResponse`, `MailFilterRunPageResponse`, `MailFilterExecutionResponse`,
`MailFilterExecutionPageResponse`, `MailFilterSummaryResponse` y `ErrorResponse` en los errores
(400/401/403/404/409/500 según la operación). HIST-032 añade al contrato
`GET /api/v1/mail-filters/accounts` y `GET /api/v1/mail-filters/settings` con `sessionCookie`,
respuestas `200`/`401`/`404` y los esquemas `MailFilterAccountOptionResponse` y
`MailFilterLimitsResponse`, sin códigos de error nuevos. HIST-040 añade al contrato las operaciones
de solo lectura `GET /api/v1/invoices` y `GET /api/v1/invoices/{id}` con `sessionCookie` y los
esquemas `InvoicePageResponse`, `InvoiceSummaryResponse`, `InvoiceDetailResponse` y
`InvoiceLineResponse`; amplía `CreateMailFilterRequest`/`UpdateMailFilterRequest` con
`processorPassword` (solo escritura) y `clearProcessorPassword`, y `MailFilterResponse` con
`hasProcessorPassword`. HIST-041 amplía el contrato de facturas con el parámetro `documentNumber`
en `GET /api/v1/invoices`, los campos `documentNumber`/`paymentTotalAmount` en
`InvoiceSummaryResponse`, `issuerName`/`issuerTaxId`/`documentNumber`/`paymentTotalAmount` y el
esquema `WaterInvoiceDetailResponse` en `InvoiceDetailResponse`, y `limitQuantity`/`taxBaseAmount`/
`vatRate`/`vatAmount`/`totalAmount` en `InvoiceLineResponse`. El snapshot `docs/api/openapi.json`
y el cliente generado del frontend se actualizan desde `/v3/api-docs`.
Para consultarlo, arranca en perfil
`local`:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
curl -s http://localhost:8080/v3/api-docs | python3 -m json.tool
```

El contrato incluye también `/error`, expuesto por `ApiErrorController` con los siete verbos que el
despacho de error atiende, declarados explícitamente (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`,
`DELETE` y `OPTIONS`; sin `TRACE`). Sus respuestas aparecen con código `200` por generación
automática de springdoc; el comportamiento real (400/404/405/415/500) está cubierto por las
pruebas de manejo de errores.

## Despliegue

El artefacto es un jar ejecutable y el repositorio incluye `backend/Dockerfile`, el del frontend
con Nginx (`frontend/Dockerfile`, `frontend/nginx/`) y `docker-compose.yml`. La guía de operación
completa (origen público, proxy TLS externo, URIs de Google, copias y recuperación) está en
[`docs/operations/despliegue.md`](../docs/operations/despliegue.md).

- `Dockerfile` multi-stage: compila con Maven + JDK 21 y ejecuta en una imagen JRE Alpine con
  usuario no root `10001:10001`; solo copia el jar a `/app/app.jar`.
- `docker-compose.yml` levanta `postgres`, `backend` y `nginx` sobre la red `app-net` (HIST-034):
  - `postgres` usa la imagen `postgres:17.6-alpine` fijada por digest, con healthcheck
    (`pg_isready`), volumen `postgres-data` y sin puertos publicados.
  - `backend` depende de `postgres` en estado `healthy`, **no publica puertos** (`expose: 8080`
    solo documental) y solo es alcanzable desde Nginx por nombre en la red interna. Se ejecuta con
    `read_only: true`, `tmpfs` en `/tmp`, `cap_drop: ALL`, `no-new-privileges`, healthcheck sobre
    `/actuator/health/readiness`, `restart: unless-stopped` y el volumen persistente
    `attachments-data` montado en `/data/attachments` (escribible por el uid `10001`).
  - `nginx` usa `app-house-frontend:${APP_FRONTEND_IMAGE_TAG:-0.1.0}`, depende de `backend` en
    estado `healthy` y es el **único servicio con puerto publicado**
    (`${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080`). Sirve el build de Angular y
    reenvía `/api/`, `/oauth2/`, `/login/oauth2/` y `/logout` al backend conservando `Host` y
    `X-Forwarded-*` (ver `frontend/README.md`).
  - **Cabeceras reenviadas**: `application.yml` fija
    `server.request.header.forwarded.strategy: web-server` para confiar en `X-Forwarded-*` de
    Nginx, de modo que la `redirect_uri` de Google y las URLs generadas usan el origen público
    (`https://<host>/login/oauth2/code/google`) y no el host interno `backend:8080`.
  - **Variables**: además de las documentadas en la sección anterior, `APP_IMAGE_TAG` y
    `APP_FRONTEND_IMAGE_TAG` fijan las etiquetas de imagen (por defecto `0.1.0`, nunca `latest`) y
    `APP_BIND_ADDR`/`APP_HOST_PORT` publican solo Nginx. `.env.example` documenta todas las
    variables sin secretos; los valores reales solo van en `.env` (no versionado). El arranque del
    backend falla con mensaje claro si falta una obligatoria (`APP_DB_USERNAME`, `APP_DB_PASSWORD`,
    `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `APP_FRONTEND_URL`,
    `APP_MAILBOX_OAUTH_REDIRECT_URI`, `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` y
    `APP_INITIAL_ADMIN_EMAIL` si no existe administrador).
  - **Adjuntos y Nginx**: `APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES` (25 MiB) y
    `APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT` (30 s) son coherentes con los límites de Nginx
    (`client_max_body_size 26m`, tiempos de proxy 35 s); si se elevan, hay que ajustar Nginx.
    `APP_SESSION_COOKIE_SECURE=true` tras TLS; `false` solo en pruebas HTTP locales.
- `backend/.dockerignore` excluye `.env`, `*.env`, `target/` y ficheros de IDE, de modo que ningún
  secreto entra en el contexto de build.

Copia `.env.example` a `.env` (no versionado) y rellena las credenciales en tu entorno antes de
levantar el stack. En este entorno el daemon Docker es `dind` (`DOCKER_HOST=tcp://dind:2375`).
Arranque y comprobación: `docker compose build`, `docker compose up -d --wait`,
`docker compose ps` y `python3 scripts/smoke-compose.py --base-url http://127.0.0.1:8082`.

### Build reproducible de la imagen backend (HIST-036)

El jar de Maven y la imagen backend son reproducibles bit a bit en builds consecutivos:

- `backend/pom.xml` fija `project.build.outputTimestamp` a `2026-12-29T00:00:00Z`, de modo que
  las entradas y metadatos del jar son deterministas y su `sha256` es idéntico entre builds
  consecutivos.
- El build de la imagen usa el epoch fijo `SOURCE_DATE_EPOCH=1798502400`
  (`2026-12-29T00:00:00Z`, coherente con el timestamp de Maven); `backend/Dockerfile` normaliza
  con él los `mtime` del jar y de la capa de runtime.
- `docker-compose.yml` pasa el mismo epoch al build del backend mediante
  `build.args.SOURCE_DATE_EPOCH: "${SOURCE_DATE_EPOCH:-1798502400}"`.

Para construir la imagen backend de forma reproducible bit a bit con BuildKit en `dind`, usa un
builder con driver `docker-container` y el exportador local con `rewrite-timestamp=true`:

```bash
docker buildx create --name hist036-builder --driver docker-container

docker buildx build --builder hist036-builder --no-cache \
  --build-arg SOURCE_DATE_EPOCH=1798502400 \
  --output type=docker,rewrite-timestamp=true \
  -t app-house-backend:0.1.0 ./backend

docker buildx rm hist036-builder
```

El `docker build` con el driver `docker` por defecto acepta `rewrite-timestamp=true` pero no
normaliza los timestamps de capa, por lo que no produce el mismo `image ID`; por eso se usa el
builder `docker-container`. Dos ejecuciones consecutivas deben producir el mismo `image ID`
(`docker image inspect --format '{{.Id}} {{.Size}} {{.Created}}' app-house-backend:0.1.0`), el
mismo tamaño y el mismo `sha256` de imagen; el `sha256` del jar (`docker run --rm --entrypoint
sha256sum app-house-backend:0.1.0 /app/app.jar`) también coincide. La medición registrada y el
comando exacto están en [`docs/operations/despliegue.md`](../docs/operations/despliegue.md) §6.1.

Límite conocido: `apk upgrade --no-cache` toma los paquetes del repositorio Alpine vigente, por
lo que la reproducibilidad bit a bit aplica a builds consecutivos con el mismo estado del
repositorio Alpine; si el repositorio cambia entre builds separados en el tiempo, los paquetes
pueden variar. El digest de imagen registrado sigue siendo la referencia de despliegue.

## Observabilidad

- `GET /actuator/health` con grupos `liveness` y `readiness`.
- `GET /actuator/info` expuesto; el resto de endpoints de Actuator no se publica.
- Logs con SLF4J; no se registran cuerpos de petición ni datos sensibles.

## Contactos


Equipo de desarrollo de app-house. Trazabilidad del cambio en `docs/backlog/HIST-012.md`,
`docs/design/DESIGN-012.md`, `docs/adr/ADR-014.md` y `docs/api/error-codes.md` (HIST-011 en
`docs/backlog/HIST-011.md`, `docs/design/DESIGN-011.md` y `docs/adr/ADR-013.md`). Los artefactos
de Loops anteriores que no están en este repositorio no se enlazan desde aquí.

## Historial

| Fecha | Cambio |
|---|---|
| 2027-01-01 | Development Backend (HIST-043): `AqualiaBillParser` detecta rótulos de cabecera combinados por texto normalizado y reconstruye las columnas faltantes de `base`, `iva` y `total` a partir de los valores numéricos de cada sección (agua y basura), manteniendo el formato separado y el fallo `NOT_AQUALIA_INVOICE` si no hay columnas determinables; pruebas de regresión, caso negativo y fixture anonimizado con cabecera combinada; README actualizado sin cambios de API, modelo, migraciones ni dependencias |
| 2026-12-31 | Development Backend (HIST-041, tanda 3): procesador `AQUALIA_WATER_BILL` con `AqualiaBillParser` y `InvoicePdfTextSupport` compartido con Iberdrola, modelos `WaterInvoiceDetail`/`InvoiceDocument`/`InvoiceDraft`/`AqualiaInvoiceParseResult`/`AqualiaInvoiceFailureReasons`, migración `V18` (columnas y `water_invoice_detail`, checks ampliados), persistencia transaccional e idempotente de dos facturas por documento, total a pagar en la factura del agua, detalle de agua y campos fiscales en la API, filtro `documentNumber`, OpenAPI/cliente y README actualizados; sin dependencias ni variables de entorno nuevas |
| 2026-12-31 | Development Backend (HIST-040): contraseña de procesador cifrada por filtro (`V15`, AES-256-GCM con la clave existente), entrega redactada en `MailProcessingContext`, procesador real `IBERDROLA_ELECTRICITY_BILL` con PDFBox 3.0.8/BouncyCastle 1.86 y parser Iberdrola, tablas `invoice`/`invoice_line` (`V16`), módulo `invoices` y `ADMIN` inicial (`V17`), API de consulta `GET /api/v1/invoices*`, OpenAPI/cliente, catálogos de error/auditoría, pruebas de dominio/aplicación/integración y README; sin variables de entorno nuevas |
| 2026-12-30 | Development Backend (HIST-039, tanda 2): `MailSyncService` deriva `hasAttachments` de los adjuntos extraídos en correos nuevos y reconcilia los correos existentes sin adjuntos una vez por cuenta con `attachments_reconciled_at` (lotes keyset de 100, `getMessage` con `format=full`, actualización y alta de faltantes preservando adjuntos existentes, fallo aislado por mensaje con logs sin contenido, marca solo si se revisan todos sin fallos, reintento si falla parcialmente, conservación de la marca previa en `SUCCESS`/`PARTIAL`/`FAILED`, marca de agua y `result` sin alterar por reconciliación); pruebas unitarias, de integración API (adjunto raíz `root` en detalle, reconciliación conservando adjuntos existentes, fallo que no marca y reintenta) y README actualizado con `format=full`, cuota, reconciliación, tabla `mail_sync_state`, tests y notas de logs; sin cambios de API, OpenAPI, frontend ni configuración |
| 2026-12-30 | Development Backend (HIST-038): CSRF con el matcher por defecto de Spring Security (protege los métodos no seguros en todas las rutas y exime `GET`/`HEAD`/`OPTIONS`/`TRACE`; se elimina `ApiCsrfProtectionMatcher` y su test) con pruebas de integración de `403 CSRF_TOKEN_INVALID` fuera de `/api/v1/**` y de métodos seguros; `HttpSessionOAuthStateStore.StoredState` serializable (`serialVersionUID = 1L`) con prueba de serialización/deserialización del mapa de sesión y consumo único; `MailboxSettings` y `MailAttachment` con igualdad/`hashCode` por contenido y copias defensivas (`toString` redactado) y `TaskResult` de `MailAttachmentDownloadService` como clase privada estática sin exponer el contenido; README actualizado sin cambios de API, OpenAPI, base de datos, configuración ni dependencias |
| 2026-12-30 | Development Backend (HIST-037, tanda 3): README actualizado con `email` obligatorio, normalizado a minúsculas, único sin distinguir mayúsculas y con formato validado, `description` opcional (`V13` solo añade `description`), `email` inmutable en `PUT`, URL de autorización con `prompt=select_account consent` y `login_hint` URL-encoded, callback con coincidencia obligatoria del email de Gmail (`MAIL_ACCOUNT_EMAIL_MISMATCH` + `MAIL_ACCOUNT_ERROR` + `result=ERROR` sin token ni cambio de email), `409 MAIL_ACCOUNT_EMAIL_DUPLICATED`, auditoría sin cambios y notas de cuentas legadas con `email` nulo (RSK-240) y de `login_hint` (RSK-242) |
| 2026-12-29 | Development Backend (HIST-036, tandas 1 y 2): validación lineal de email en `User` sin regex con backtracking superlineal (mismos mensajes de error) y casos límite en `UserTest`; `project.build.outputTimestamp=2026-12-29T00:00:00Z` en `backend/pom.xml`; sección de build reproducible de la imagen backend con el epoch fijo `SOURCE_DATE_EPOCH=1798502400` (`2026-12-29T00:00:00Z`), el comando `docker build --no-cache --build-arg SOURCE_DATE_EPOCH=1798502400` con export reproducible `rewrite-timestamp=true`, el `build.args.SOURCE_DATE_EPOCH` de `docker-compose.yml` (default `1798502400`) y el límite de `apk upgrade --no-cache`; `backend/Dockerfile`, `docker-compose.yml` y `docs/operations/despliegue.md` son de `devops` |
| 2026-12-28 | Development Backend (HIST-034, tandas 1 y 2): confianza en cabeceras reenviadas con `server.request.header.forwarded.strategy: web-server` en `application.yml` y prueba `ForwardedHeadersOAuthRedirectIntegrationTest` (redirección OAuth2 con `X-Forwarded-Proto/Host/Port` y configuración de arranque); `.env.example` con `APP_FRONTEND_IMAGE_TAG=0.1.0`, comentarios de que `APP_BIND_ADDR`/`APP_HOST_PORT` publican solo Nginx, relación de tamaño/timeout de adjuntos con Nginx (26m/35s) y todas las variables sin secretos; guía `docs/operations/despliegue.md` (topología, origen público, proxy TLS/HSTS, URIs de Google, cabeceras/caché/límites, compose, recuperación, copias PostgreSQL/volumen y prueba de humo) y README actualizado; los artefactos de despliegue (`docker-compose.yml`, Dockerfile, Nginx y `scripts/smoke-compose.py`) son de `devops` |
| 2026-12-28 | Development Backend (HIST-032, tanda 1, ADR-027): endpoints de solo lectura `GET /api/v1/mail-filters/accounts` (`MailFilterAccountOptionResponse {id, name, groupId, groupName?}`) y `GET /api/v1/mail-filters/settings` (`MailFilterLimitsResponse {minPeriodicityMinutes, regexMaxLength}`) bajo autorización `READER`/`ADMIN` de `mail-filters` y alcance visible; dominio `MailFilterAccountOption`/`MailFilterLimits`, puerto `GroupNameLookup` con adaptador sobre `GroupRepository`, `MailAccountRepository.findVisibleByGroupIds` con adaptador JPA ordenado por `id`, ampliación de `MailFilterUseCase`/`MailFilterService` (`listAccountOptions`/`getLimits` sin auditar), DTOs/mapper/OpenAPI, wiring en `MailFiltersConfiguration` y `groups.domain` permitido en `mailfilters.infrastructure` (ArchUnit); pruebas unitarias de dominio, servicio, adaptadores, configuración e integración API (roles, alcance, proyección sin datos sensibles, límites y OpenAPI); README actualizado sin migraciones ni dependencias |
| 2026-12-27 | Development Backend (HIST-028, tanda 1): `lastAccessAt` en `UserResponse`, `UserDetailResponse`, mapper y anotaciones OpenAPI; orden `PENDING` primero e `id` ascendente en la consulta paginada de `UserPersistenceAdapter.findVisible` (conteo con el mismo predicado sin orden); lectura de `GET /api/v1/groups/tree` con `READER`/`ADMIN` de `users` además de `groups` mediante fallback en `GroupManagementService.getVisibleSubtree` (misma política `GROUP_SUBTREE`, solo lectura, mutaciones y listado plano sin cambios); pruebas de mapper, persistencia, API, servicio y grupos; README actualizado |
| 2026-12-26 | Development Backend (HIST-023, tandas 1, 2 y 3): migración `V12__create_mail_filter_execution.sql` (`mail_filter_run` y `mail_filter_execution` con PK compuesta, FKs `RESTRICT`, checks, índices y único parcial de run en curso); dominio `mailfilters` (estados/trigger/resultado, `MailFilterExecution`, `MailFilterRun`, vistas/páginas/resumen, `MailFilterExecutionSettings` y excepciones), puertos de ejecución/reproceso/planificador, repositorios de runs/ejecuciones, lock y ejecutor; persistencia JPA con páginas que cruzan `mail_message` y `MailFilterHistoryAdapter` real (RSK-143 resuelto); aplicación `MailFilterRunProcessor` (selección con `MailMatcher`, descarga previa de adjuntos, procesador idempotente, reintentos exponenciales, `FAILED`, aislamiento y logs sin contenido), `MailFilterRunLauncher`, `MailFilterExecutionService` (autorización/alcance/roles, run manual, reproceso global/por correo, listados, resumen y auditoría) y `MailFilterScheduledExecutionService`; `MailFilterRunLockAdapter` ShedLock por filtro, ejecutor acotado `mailFilterExecutionThreadPoolTaskExecutor` y `MailFilterExecutionScheduler`; API con seis operaciones nuevas, DTOs/mapper, OpenAPI, `FILTER_RUN_IN_PROGRESS`, `MAIL_FILTER_RUN_MANUAL`/`MAIL_FILTER_REPROCESSED` y catálogos `docs/api/*`; propiedades `app.mail-filters.execution.*` y `app.scheduling.mail-filter-run.*`, `.env.example`, README y ArchUnit con ShedLock permitido en infraestructura; pruebas unitarias de dominio, persistencia, configuración, lock, ejecutor, scheduler, servicios, procesador, launcher y controlador; en la tanda 3, procesador de ejemplo idempotente `IdempotentExampleProcessor` y pruebas de integración con PostgreSQL efímero (`MailFilterExecutionApiIntegrationTest`, `MailFilterExecutionRejectionIntegrationTest`, `MailFilterSchedulerIntegrationTest`, `MailFilterRunLockAdapterIntegrationTest`), `poll-cron=-` en pruebas existentes, `mvn verify` con 1055 pruebas en verde, cobertura JaCoCo del código nuevo/modificado 98,4 % (1159/1178 líneas) y revisión final de README y catálogos de error/auditoría |
| 2026-12-26 | Development Backend (HIST-022, tandas 1, 2 y 3): migración `V11__add_mail_attachment_download_fields.sql` (`error_reason` e índice `(status, downloaded_at)`); dominio `mailbox` ampliado (`MailAttachmentRecord.errorReason` y transiciones `withDownloaded`/`withError`/`withPurged`, `MailAttachmentSettings`, `MailAttachmentContent`, excepciones, puertos de repositorio/almacenamiento/lock/descarga/retención y motivos de error) y persistencia JPA de adjuntos con `findPurgeable`; `MailFilterRepository.findActiveByAccountId`; `MailboxAccessTokenProvider` compartido con `MailSyncService`; `MailAttachmentDownloadService` (bajo demanda y sistema, lock por adjunto con espera, ejecutor acotado, timeout y cancelación, límite de tamaño, SHA-256, auditoría `MAIL_ATTACHMENT_DOWNLOADED` y logs sin contenido) y `MailAttachmentRetentionService`; `FileSystemMailAttachmentStorage` seguro y atómico, `MailAttachmentLockAdapter`, ejecutor `attachment-download-` y schedulers de descarga y retención; `MailAttachmentAutoDownloadService` sobre filtros activos con `MailMatcher` y deduplicación; `POST /api/v1/mailbox/attachments/{id}/download` con cabeceras seguras y OpenAPI; `ErrorCode.MAIL_ACCOUNT_NOT_AVAILABLE` y `ErrorCode.ATTACHMENT_DOWNLOAD_TIMEOUT`; `AuditEntityTypes.MAIL_ATTACHMENT`; configuración `app.mailbox.attachments.*`/`app.scheduling.mail-attachment-*`, `.env.example`, `docs/api/error-codes.md`, `docs/api/audit-actions.md` y README; pruebas unitarias de almacenamiento, lock, token, servicios de descarga/retención, auto-descarga, schedulers, mapper/controlador y configuración; en la tanda 3, pruebas de integración API/scheduler con PostgreSQL efímero, Gmail simulado y disco temporal (`MailAttachmentDownloadApiIntegrationTest` y `MailAttachmentSchedulerIntegrationTest`) que cubren roles/alcance, cabeceras seguras, `partId`, `409`/`504`, límite de tamaño, path traversal, concurrencia, auditoría, logs sin contenido, OpenAPI, filtros activos con deduplicación, reintentos, locks, retención, re-descarga tras purga y cobertura JaCoCo ≥ 80 % del código nuevo |
| 2026-12-26 | Development Backend (HIST-021): módulo `mailfilters` (dominio Java puro `MailFilter`, criterios combinados con AND en `JSONB`, `MailFilterSettings`, `MailMatcher` único con regex acotada por longitud y plazo, SPI `MailProcessor`/contexto/resultado y catálogo con fallo de arranque por código duplicado), migración `V10__create_mail_filter.sql`, persistencia JPA con índice único parcial de nombre por cuenta, integración con `mailbox` (`MailFilterUsagePort` en `MailAccountUsageAdapter`), caso de uso `MailFilterService` con autorización/alcance/roles, auditoría y borrado con/sin histórico, API REST `/api/v1/mail-filters` con vista previa `matches` y catálogo `processors`, códigos de error nuevos en `docs/api/error-codes.md` y acciones nuevas en `docs/api/audit-actions.md`, propiedades `app.mail-filters.*` en `application.yml`/`.env.example` y README; pruebas unitarias de dominio, persistencia, configuración y servicio e integración API con procesadores de ejemplo (`MailFiltersApiIntegrationTest`, CA15) y fallo de arranque por código de procesador duplicado |
| 2026-12-25 | Development Backend (HIST-020): sincronización diaria y manual de metadatos y lista de adjuntos de cuentas Gmail `CONNECTED`; migración `V9__create_mail_sync_tables.sql` (`mail_message`, `mail_attachment`, `mail_sync_state` con FK `RESTRICT`/`CASCADE`, checks, únicos `(account_id, gmail_message_id)` y `(message_id, part_id)` e índices); dominio/puertos/servicios `MailSyncService` (marca de agua incremental con `after:<epoch>`, fecha de inicio configurable `APP_MAILBOX_SYNC_START_DATE`, paginación 500, idempotencia por id de Gmail, adjuntos `NOT_DOWNLOADED` con `partId`, fallos parciales `PARTIAL`, marca de agua sin huecos, `FAILED` y paso a `ERROR` con `MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED` por `invalid_grant`) y `MailMessageService` (listado filtrado `sender`/`subject` con comodines escapados, rango `from`/`to` inclusivo, orden y paginación, detalle con adjuntos y alcance); `MailSyncLockAdapter` ShedLock por cuenta `mail-sync-<accountId>` (`APP_SCHEDULING_MAIL_SYNC_LOCK_AT_MOST_FOR`/`AT_LEAST_FOR`), `MailSyncScheduler` con cron configurable `APP_MAILBOX_SYNC_CRON`, ejecutor acotado `mail-sync-`; API REST `POST .../sync` (202/409 `SYNC_IN_PROGRESS`/409 no `CONNECTED`), `GET .../sync-state`, `GET .../messages`, `GET .../messages/{id}` sin `gmailMessageId`/`gmailAttachmentId`/`localPath`; `MailAccountUsageAdapter` real sobre `mail_message`; `ErrorCode.SYNC_IN_PROGRESS`, `docs/api/error-codes.md`, `.env.example`, `docker-compose.yml` y README; pruebas unitarias, persistencia PostgreSQL (`V9`, `ddl-auto=validate`), bloqueo, scheduler, API/OpenAPI sin contacto con Google y cobertura JaCoCo |
| 2026-12-25 | Development Backend (HIST-019): módulo `mailbox` (dominio/aplicación Java puro, persistencia JPA, API REST y adaptadores REST con `RestClient`); migración `V8__create_mail_account.sql` (`mail_account` con FK a `app_group`, check de estado, índice de grupo e índice único parcial `lower(email)`); CRUD y estados con autorización HIST-015, bloqueo optimista y auditoría (`MAIL_ACCOUNT_*`, entidad `MAIL_ACCOUNT`); flujo OAuth2 propio con Google (`gmail.readonly`, `access_type=offline`, `prompt=consent`), `state` de un solo uso en sesión (`HttpSessionOAuthStateStore`, TTL configurable, máximo 5 entradas), cifrado AES-256-GCM del refresh token (`AesGcmTokenCipher`, clave por entorno), `GoogleOAuthClient`, `GmailMailboxGateway` (solo lecturas), `MailboxFrontendRedirects` y callback público `/api/v1/mailbox/oauth/callback`; `MailAccountUsagePort` devuelve `false` hasta HIST-020/021; códigos `MAIL_ACCOUNT_HAS_DATA` y `MAIL_ACCOUNT_INVALID_STATE_TRANSITION` y códigos de motivo de último error; OpenAPI, `docs/api/error-codes.md`, `docs/api/audit-actions.md`, `.env.example`, `docker-compose.yml` y README actualizados; pruebas unitarias, de adaptadores (`MockRestServiceServer`), de dominio, configuración/arranque, persistencia PostgreSQL e integración MockMvc sin contacto con Google; ArchUnit ampliado |
| 2026-12-25 | Development Backend (HIST-018): migraciones Flyway `V5__add_mailbox_and_mail_filters_modules.sql` (alta idempotente de los módulos de negocio `mailbox` y `mail-filters`, activos), `V6__grant_admin_roles_for_new_modules.sql` (`ADMIN` en ambos módulos para usuarios `APPROVED` que ya eran `ADMIN` de `users`, sin pisar roles) y `V7__create_shedlock_table.sql` (tabla `shedlock`); `DeclaredModule` ampliado con `MAILBOX` y `MAIL_FILTERS` no sistema; ShedLock 7.12.0 (`shedlock-spring`, `shedlock-provider-jdbc-template`), `shared.scheduling.SchedulingConfiguration` (`@EnableScheduling`, `@EnableSchedulerLock` y `LockProvider` JDBC con `usingDbTime()`), retirada de `@EnableScheduling` de `AuditConfiguration` y `@SchedulerLock` en `LogRetentionScheduler` con duraciones por tarea (`app.scheduling.log-retention.lock-at-most-for`/`lock-at-least-for`, variables opcionales); pruebas unitarias, integración PostgreSQL (migraciones, visibilidad, administrador inicial, exclusión mutua y override) y ArchUnit; `.env.example` y README actualizados |
| 2026-12-25 | Development Backend (HIST-017): redirecciones fijas del login con Google al frontend (`APP_FRONTEND_URL` → `app.auth.frontend-url`, obligatoria fuera de `local` y `http://localhost:4200` por defecto en `local`, validada como URL http/https absoluta sin credenciales/query/fragmento; `FrontendRedirects` con códigos `PENDING`/`REJECTED`/`DISABLED`/`DOMAIN_NOT_ALLOWED`/`EMAIL_NOT_VERIFIED`/`ERROR` e ignorando parámetros de la petición); `OAuth2LoginSuccessHandler`/`OAuth2LoginFailureHandler` redirigen `302`, limpian contexto/sesión y caducan `JSESSIONID`; cookie de sesión `HttpOnly`, `SameSite=Lax`, `Secure` configurable (`APP_SESSION_COOKIE_SECURE`, `true` por defecto salvo `local`) y plazo `APP_SESSION_TIMEOUT` (`30m`); CSRF por cookie `XSRF-TOKEN` legible y cabecera `X-XSRF-TOKEN` plana solo en `POST`/`PUT`/`PATCH`/`DELETE` de `/api/v1/**` (`GET` exenta) con `ErrorCode.CSRF_TOKEN_INVALID` y handler en `GlobalExceptionHandler`; sin CORS (mismo origen); nombres vacíos admitidos en el par completo de `User`, administrador inicial con nombres vacíos y `withNamesIfMissing` aplicado en el primer login `APPROVED` desde Google; OpenAPI con cabecera CSRF en operaciones mutantes, cookie de sesión, redirecciones del callback y sin 401/403 en el callback; pruebas unitarias, MockMvc/integración, arranque y cobertura; `docs/api/error-codes.md` y README actualizados |
| 2026-12-25 | Development Backend (HIST-016): módulo `audit` (dominio/aplicación/infraestructura/API Java puro en dominio y aplicación); migración `V4__create_access_and_audit_logs.sql` con `access_log` y `audit_log` append-only sin FK, `occurred_at` `TIMESTAMPTZ` y `previous_value`/`new_value` `JSONB`; puerto reutilizable `AuditLogRecorder` y catálogo `AuditActions`/`AuditEntityTypes`; registro de `LOGIN_OK`, `LOGIN_DENIED_*`, `LOGIN_FAILED` y `LOGOUT` con email, IP y user agent; `AccessEvent` ampliado con IP/UA y resultados `FAILED`/`LOGOUT`, `PROFILE_INCOMPLETE` → `LOGIN_FAILED`, actualización de `last_access_at` en login correcto y `LogoutUseCase`/`LogoutService`; retirada de `NoOpAccessEventPublisher`; instrumentación de `UserAdministrationService`, `GroupManagementService` y `ModuleCatalogService` con valores anterior/nuevo; adaptadores tolerantes a fallos con `log.error` sin datos sensibles; consultas paginadas `GET /api/v1/access-logs` y `GET /api/v1/audit-logs` con alcance por subárbol/raíz y filtros; retención programada configurable (`app.logs.retention-months`/`app.logs.retention-cron`, purga condicional idempotente); pruebas unitarias, integración PostgreSQL (Flyway/validate, JSONB, alcance de 3 niveles, retención y concurrencia, login/logout), API MockMvc, OpenAPI y ArchUnit; `docs/api/audit-actions.md`, `.env.example` y README actualizados |
| 2026-12-25 | Development Backend (HIST-015): motor de autorización transversal (`authorization.domain` con `ModuleOperation`, `ScopeType`, `AccessScope`, `AuthorizationContext`, `ModulePolicy`, `ScopeFilter` y excepciones; puerto `AuthorizationUseCase`; `AuthorizationService` Java puro sin caché que lee estado en cada petición; `AuthorizationConfiguration`); `ApprovedUserFilter` en la cadena de seguridad revalida que el usuario autenticado exista y siga `APPROVED` en toda petición no pública y devuelve `401 UNAUTHENTICATED` uniforme sin limpiar la sesión; precedencia sesión (401) → acceso al módulo (404) → alcance de elemento/grupo (404) → rol de escritura (403) → reglas de negocio; política `GLOBAL` para `modules` y `GROUP_SUBTREE` para `users`, `groups`, `access-logs` y futuros; `GroupScopeSpecification` JPA reutilizable y `UserSpringDataRepository`/`UserPersistenceAdapter` con `JpaSpecificationExecutor`; migrados `UserAdministrationService`, `GroupManagementService`, `ModuleCatalogService`, `AuthMeService`, `UserVisibleModulesService` y controladores (traducción uniforme 401/404/403), eliminados `UserAccessResolver`, `GroupAccessResolver` y excepciones provisionales; códigos actualizados (no aprobado 401; `NO_ACCESS`/sin rol/módulo inactivo/fuera de alcance 404; `READER` escribiendo en alcance 403; se conserva `409 GROUP_MOVE_OUT_OF_SCOPE`); anotaciones OpenAPI de lecturas sin 403 y descripciones de 401/403/404 alineadas; pruebas `AuthorizationServiceTest`, `ScopeFilterTest`, recurso de ejemplo en `src/test/java/com/apphouse/authorization/example` (dos módulos, tres roles, tres niveles, 404 fuera de alcance, 403 `READER` escribiendo, 404 sin rol/inactivo), `ApprovedUserFilterTest`, `UserPersistenceIntegrationTest` con `GroupScopeSpecification` y actualización de `AuthApiIntegrationTest`, `GroupsApiIntegrationTest`, `ModulesApiIntegrationTest`, `MeModulesApiIntegrationTest`, `UsersAdministrationApiIntegrationTest` y `PingApiIntegrationTest`; `docs/api/error-codes.md` y README actualizados |
| 2026-12-24 | Development Backend (HIST-014): API REST de administración de usuarios bajo `/api/v1/users` (`GET` paginado con filtros, `GET /pending-count`, `GET /{id}`, `PATCH /{id}`, `PUT /{id}/group`, `PUT /{id}/modules/{moduleCode}/role`, `POST /{id}/approve`, `/reject`, `/reopen`, `/disable`, `/enable`); dominio `users` con transiciones de estado, `withDetails`/`changeGroup` con versión y modelos de listado/detalle; `UserAccessResolver` provisional por rol `users` y subárbol (ADR-016); `UserAdministrationService` con tope de roles, protecciones propias y del último administrador; puertos/adaptadores JPA nuevos; correo de bienvenida y aviso de nuevos pendientes por `UserNotificationPort` y `SmtpUserNotificationAdapter` configurado por variables de entorno; códigos `INVALID_STATE_TRANSITION`, `ROLE_EXCEEDS_OWN`, `SELF_DISABLE_FORBIDDEN`, `SELF_ROLE_REDUCTION_FORBIDDEN` y `LAST_ADMIN_PROTECTED`; DTOs/mappers/OpenAPI; `FakeSmtpServer` y pruebas unitarias, de integración y de fallo de correo; README, `.env.example` y `docker-compose.yml` actualizados |
| 2026-12-24 | Development Backend (HIST-013): API REST de gestión de grupos bajo `/api/v1/groups` (`POST`, `GET`, `GET /tree`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}`, `PUT /{id}/parent` y `GET /{id}/users` paginado); dominio ampliado (`withDetails`, `changeParent` con versión, comandos, resumen/página de usuarios y excepciones); `GroupManagementUseCase`/`GroupManagementService` y `GroupAccessResolver` (autorización provisional por rol `READER`/`ADMIN` y subárbol visible, 404 para grupos ajenos o sin rol, 403 para escritura de `READER` o usuario no aprobado); puertos/adaptadores JPA con unicidad de nombre entre hermanos, borrado con verificación y paginación de usuarios; errores nuevos (`GROUP_NAME_DUPLICATED`, `GROUP_CYCLE`, `GROUP_MOVE_OUT_OF_SCOPE`, `GROUP_HAS_CHILDREN`, `GROUP_HAS_USERS`, `GROUP_ROOT_PROTECTED`); DTOs/mappers/OpenAPI; `docs/api/error-codes.md`; pruebas unitarias, de integración, OpenAPI y ArchUnit; README actualizado |
| 2026-12-23 | Development Backend (HIST-012): catálogo de módulos `GET/PUT /api/v1/modules`, `GET /api/v1/modules/{code}` y `GET /api/v1/me/modules`; `DeclaredModule` como fuente única en código (`users`, `groups`, `modules`, `access-logs`), `ModuleCatalogUseCase`/`ModuleCatalogService` y `UserModulesUseCase`/`UserVisibleModulesService`; `ModuleController`, `UserModulesController`, DTOs/mappers y OpenAPI; comprobación provisional de rol sobre `modules` (`READER`/`ADMIN` lectura, `ADMIN` edición); `code` inmutable, bloqueo optimista con `version`, `409 SYSTEM_MODULE_PROTECTED` y `ApiException` en `shared/api/error`; `ModuleCatalogVerifier` de arranque; inactivos visibles en `/api/v1/modules` y ocultos en `/api/v1/me/modules`; sin `POST`/`DELETE` (`405`); `docs/api/error-codes.md`, `docs/design/DESIGN-012.md` y `docs/adr/ADR-014.md`; pruebas unitarias, de integración, arranque y OpenAPI; README actualizado |
| 2026-12-22 | Development Backend (HIST-011): códigos de error estables con `status`, `code`, `message`, `details` y `fieldErrors` en `GlobalExceptionHandler` y `ApiErrorController` (`ErrorCode`, `FieldErrorCode`, `FieldErrorDetail`); catálogo `docs/api/error-codes.md` verificado por test; migración `V3__add_optimistic_lock_version.sql` con `version INTEGER NOT NULL DEFAULT 0` en `app_user`, `app_group` y `app_module`; `@Version` en JPA, `version` simple en dominio, mapeo en mappers y `saveAndFlush` en adaptadores; conflicto de versión a `409 OPTIMISTIC_LOCK_CONFLICT`; `version` en `/api/v1/auth/me`; OpenAPI con esquema de error y `version`; pruebas unitarias, de integración y de contrato; README actualizado |
| 2026-12-22 | Fix (HIST-010, DEP-001): `POST /api/v1/auth/logout` acepta el token CSRF plano en la cabecera `X-XSRF-TOKEN` (`CsrfTokenRequestAttributeHandler` con atributo de petición desactivado sobre `CookieCsrfTokenRepository`), de modo que cookie `XSRF-TOKEN` + cabecera con su valor devuelven `204` con sesión y `401 UNAUTHENTICATED` sin ella, en lugar de `403`; sin CSRF o con CSRF inválido sigue respondiendo `403 ACCESS_DENIED`; pruebas de integración con cookie y cabecera reales; README actualizado |
| 2026-12-21 | Development Backend (HIST-010): login con Google OAuth2/OIDC y sesión HTTP en servidor (ADR-006) con `spring-boot-starter-security`, `spring-boot-starter-security-oauth2-client` y `spring-boot-starter-security-test`; módulo hexagonal `auth` (alta automática `PENDING`, validación de email verificado/dominio/perfil, solo `APPROVED` accede, eventos por puerto con adaptador no-op); `GET /api/v1/auth/me`, `POST /api/v1/auth/logout` con CSRF; errores 401 `UNAUTHENTICATED` y 403 `ACCESS_DENIED` uniformes; esquema OpenAPI `sessionCookie` y endpoints OAuth2 documentados; variables `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `APP_AUTH_ALLOWED_EMAIL_DOMAINS`, `APP_AUTH_SUCCESS_REDIRECT_URI` y `APP_SESSION_COOKIE_SECURE`; pruebas unitarias, MockMvc, integración, OpenAPI, ArchUnit sin llamadas a Google; README y `.env.example` actualizados |
| 2026-12-20 | Development Backend (HIST-009): `spring-boot-starter-flyway` para autoconfigurar Flyway en Spring Boot 4; modelo de datos de acceso (`app_group`, `app_module`, `app_user`, `user_module_role`) con migraciones V1/V2 y semilla; dominios `groups`, `modules` y `users` con puertos en dominio y adaptadores JPA; administrador inicial idempotente por `APP_INITIAL_ADMIN_EMAIL`; pruebas unitarias, de integración con PostgreSQL efímero (Testcontainers) y ArchUnit; README actualizado |
| 2026-12-17 | Development Backend (HIST-007): Maven Wrapper 3.3.2 `only-script` con Maven 3.9.16 (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`); comandos con `./mvnw` y `.\mvnw.cmd` en Windows |
| 2026-12-15 | Documentation (HIST-003): `/error` con los siete verbos explícitos y pruebas de 400/415 |
| 2026-12-10 | Documentation: contrato OpenAPI publicado y README sincronizado con la implementación |
| 2026-12-09 | Iteración 3: Spring Boot 4.2.x, `/error` centralizado y `/v3/api-docs` solo en `local` |
| 2026-12-08 | Iteración 2: handlers de error específicos y metadatos OpenAPI |
| 2026-12-07 | Iteración 1: esqueleto inicial del backend |
