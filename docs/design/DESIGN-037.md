# DESIGN-037

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Añadir `description` opcional a `mail_account`, hacer `email` obligatorio, validado, normalizado e inmutable desde el alta, y usar ese correo como `login_hint` y como email esperado en el callback de Google (`prompt=select_account consent`, mismatch sin tocar la cuenta). |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta se construye y verifica hasta G2 sin más paradas. |
| **Qué cambia** | Backend `mailbox` (migración `V13` solo con `description`, dominio, persistencia, servicios, OAuth/Google, DTOs, `ErrorCode`, OpenAPI), frontend `mailbox` (alta/edición con email y descripción, detalle, i18n), `docs/api/openapi.json` + cliente generado, `docs/api/error-codes.md`, READMEs y pruebas. Sin cambios de secretos, configuración de despliegue ni dependencias. |
| **Riesgos que aceptas** | RSK-240 (Media): cuentas legadas con `email` nulo no se migran y no encajan en la nueva invariante · RSK-241 (Media): el alta ahora exige `email` (cambio de contrato para clientes antiguos) · RSK-242 (Baja): `login_hint` lleva el correo en la URL hacia Google. |
| **Te señalo** | Sin ADR nuevo (se mantiene ADR-021 y el flujo OAuth2 propio). No hay versiones nuevas de dependencias ni imágenes: no aplica consulta OSV. Sin ficheros de despliegue nuevos; `devops` se ejecuta por ser Feature y mide migración/arranque/salud/versiones/secretos en `dind`. Orden estándar sin desviaciones: `dev` (tandas 1-3) → `devops` → `verify` → `review` → G2. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | **Aprobado** · Responsable: la persona que responde a G1 · 2026-12-30 |

## Metadatos (L)

Origen: `docs/backlog/HIST-037.md` · Loop: Feature · Modo: Completo · Rama: `feature/HIST-037-mail-account-email-description` · PR: se abrirá tras el primer commit de `dev` · ADR: ninguno (se mantiene `ADR-021`) · Fecha: 2026-12-30

## Alcance (L)

Incluido: campo `description` (`VARCHAR(500)`, opcional) en `mail_account`, dominio, persistencia, API, DTO y respuesta; `email` obligatorio, validado, normalizado a minúsculas e inmutable desde el alta (sin crear ni migrar la columna `email`); `login_hint=<email>` y `prompt=select_account consent` en la URL de autorización; validación del email de Gmail en el callback con `MAIL_ACCOUNT_EMAIL_MISMATCH`; migración Flyway solo para `description`; `409 MAIL_ACCOUNT_EMAIL_DUPLICATED` en alta y en catálogo/OpenAPI; formulario de alta/edición (nombre, correo, descripción), detalle con descripción, i18n, OpenAPI, cliente generado, README y pruebas.

Excluido: crear o migrar el campo `email`; migrar datos existentes (incluidas cuentas legadas con `email` nulo); modificar sincronización, filtros o adjuntos; nuevos proveedores distintos de Gmail; editar el correo tras el alta; contraseñas o tokens visibles; cambios de auditoría (se mantienen las acciones y payloads actuales).

## Situación actual · Causa raíz (Bugfix) · Línea base (Refactor) (L)

Definition of Ready comprobada: origen `docs/backlog/HIST-037.md`, alcance claro, 13 criterios de aceptación, prioridad Alta y dependencias `HIST-019` y `HIST-030` ya completadas (`DESIGN/REPORT-019` y `DESIGN/REPORT-030`). Árbol de trabajo: solo `utils/` sin seguimiento, ajeno a esta historia; no se incluirá.

Estado actual relevante (solo lectura):

- **Datos y dominio:** `V8__create_mail_account.sql:1-20` crea `mail_account` con `email VARCHAR(320)` nullable y el índice único parcial `ux_mail_account_email` sobre `lower(email) WHERE email IS NOT NULL`; no existe `description`. `MailAccount` (`mailbox/domain/model/MailAccount.java:14-64`) tiene `email` opcional, lo normaliza y no valida formato; `withDetails(name,status,expectedVersion)` nunca cambia el email; `markConnected(newEmail,...)` solo exige coincidencia si el email ya existía. `CreateMailAccountCommand(name,groupId)` y `UpdateMailAccountCommand(name,status,version)` no incluyen email ni descripción. `MailAccountService.createAccount` crea con `email=null` (`:68-79`).
- **API y errores:** `CreateMailAccountRequest` solo acepta `name, groupId`; `UpdateMailAccountRequest` `name, status, version`; `MailAccountResponse` incluye `email` y no `description`. La violación del índice único se traduce en persistencia a `MailAccountEmailDuplicatedException`, pero el controlador no la traduce (hoy solo se captura en el callback OAuth) y `ErrorCode` no tiene `MAIL_ACCOUNT_EMAIL_DUPLICATED` como error HTTP. `GlobalExceptionHandler` ya mapea `Email` a `PATTERN`.
- **OAuth2:** `GoogleOAuthClient.authorizationUrl(state)` (`:50-65`) envía `prompt=consent` y no envía `login_hint`; `MailAccountOAuthService.authorize` solo pasa el `state`. El callback (`:157-165`) comprueba primero email duplicado en otra cuenta y después `account.email() != null && !equalsIgnoreCase`; con `email` obligatorio e inmutable la comparación con el correo registrado es la regla principal y el duplicado en otra cuenta pasa a ser residual (índice único).
- **Frontend:** `mail-account.ts` normaliza `MailAccount` sin `description` y `hasPreviousConnection` usa `email || connectedAt` para decidir si una cuenta `DISABLED` puede pasar a `CONNECTED`; al ser `email` obligatorio desde el alta ese indicador debe pasar a depender solo de `connectedAt` (hay token si hubo conexión previa). El formulario solo tiene nombre/grupo/estado; el detalle no muestra descripción; `errors.json` ya traduce `MAIL_ACCOUNT_EMAIL_DUPLICATED` con texto pensado para el callback.
- **Contrato y pruebas:** `docs/api/openapi.json` es el snapshot canónico y `npm run api:check` compara el cliente generado con él; `docs/api/error-codes.md` documenta `MAIL_ACCOUNT_EMAIL_DUPLICATED` solo como motivo de `lastErrorMessage`. Existen `MailAccountTest`, `MailAccountPersistenceIntegrationTest`, `MailAccountServiceTest`, `MailAccountOAuthServiceTest`, `MailboxApiIntegrationTest`, specs de `features/mailbox` y `frontend/e2e/mailbox.spec.ts`.

## Modo y escalado (condiciones evaluadas)

Loop Feature ⇒ Modo Completo.
- **API pública: Sí** (cambian `POST /api/v1/mailbox/accounts`, `PUT /api/v1/mailbox/accounts/{id}`, `MailAccountResponse` y se añade `409 MAIL_ACCOUNT_EMAIL_DUPLICATED`; cambia la URL devuelta por `POST /{id}/authorize`).
- **Modelo de datos: Sí** (nueva columna `description` en `mail_account`; `email` mantiene su definición SQL pero pasa a ser obligatorio en el dominio y en el alta).
- **Seguridad: Sí** (la conexión OAuth exige que la cuenta de Google coincida con el correo registrado; `login_hint` solo preselecciona y la URL no se registra; no hay secretos nuevos ni tokens expuestos).
- **Más de un módulo: Sí** (backend `mailbox` + `shared/api/error`; frontend `features/mailbox` + `core/i18n` y catálogo de errores; documentación/OpenAPI).
- **Merece ADR: No** (se mantiene el flujo OAuth2 propio de `ADR-021` y las convenciones de persistencia/versionado; no hay decisión arquitectónica nueva).

## Solución (Completo)

### 1. Datos y migración (`V13__add_mail_account_description.sql`)

```sql
ALTER TABLE mail_account ADD COLUMN description VARCHAR(500);
```

- Añade solo `description` nullable. No se toca la definición de `email`, no se crean columnas, no se migran datos ni se cambia el índice único parcial `ux_mail_account_email` sobre `lower(email)`. Las cuentas legadas con `email` nulo no se modifican (ver RSK-240).

### 2. Dominio `mailbox` (Java puro)

- `MailAccount` añade el componente `description` (orden canónico: `id, name, email, description, groupId, status, refreshTokenEncrypted, connectedAt, lastErrorAt, lastErrorMessage, createdAt, version`) y `MAX_DESCRIPTION_LENGTH = 500`.
  - `email`: obligatorio (no nulo ni blanco), se recorta y normaliza a minúsculas con `Locale.ROOT`, máximo 320 y formato válido con un método lineal `isValidEmail(String)` sin regex con backtracking (mismo conjunto aceptado que la validación lineal de `User`: exactamente una `@`, sin espacios, parte local y dominio no vacíos y dominio con al menos un punto que no sea el primero ni el último carácter). El constructor rechaza email ausente o inválido.
  - `description`: opcional; se recorta; vacía o en blanco se guarda como `null`; si supera 500 caracteres se rechaza.
  - `withDetails(String newName, String newDescription, MailAccountStatus newStatus, int expectedVersion)` conserva siempre el `email` actual y actualiza nombre, descripción y estado con las mismas reglas de transición y versión existentes; el email no es parámetro.
  - `markConnected(newEmail, encryptedToken, now)` exige que `newEmail` (normalizado) coincida sin distinguir mayúsculas con el email registrado; si no, lanza `MailAccountEmailMismatchException`; nunca cambia el email de la cuenta. `markError` y `recordError` conservan `description` y `email`.
- Comandos: `CreateMailAccountCommand(name, email, description, groupId)` y `UpdateMailAccountCommand(name, description, status, version)`. `UpdateMailAccountCommand` no tiene email.
- Se mantienen excepciones y puertos; `MailAccountRepository.findByEmailIgnoreCase` sigue disponible para consultas y defensa.

### 3. Servicios y flujo OAuth2

- `MailAccountService.createAccount`: crea la cuenta `PENDING_AUTH` con el email normalizado y la descripción del comando; el email único lo garantiza el índice (carrera incluida) y el adaptador traduce la violación a `MailAccountEmailDuplicatedException`. La auditoría `MAIL_ACCOUNT_CREATED` conserva su payload actual (`name`, `groupId`, `status`), sin email ni descripción.
- `MailAccountService.updateAccount`: aplica `withDetails(name, description, status, version)`; el email no cambia. Auditoría `MAIL_ACCOUNT_UPDATED` sin cambios (`name`, `status`). Semántica de `description` en `PUT`: opcional; si se omite, es nula o está en blanco se guarda `null` (borra la descripción); si trae texto se recorta y se guarda.
- `GoogleOAuthPort.authorizationUrl(String state, String loginHint)`: nueva firma con el correo de la cuenta. `GoogleOAuthClient` construye la URL con `response_type=code`, `client_id`, `redirect_uri`, `scope=https://www.googleapis.com/auth/gmail.readonly` (único scope), `access_type=offline`, `prompt=select_account consent`, `login_hint=<email>` y `state`, con `UriComponentsBuilder...encode()` para que el correo y el espacio de `prompt` queden correctamente URL-encoded (`%20`, `+` → `%2B`, etc.); rechaza `state` o `loginHint` vacíos. La URL no se registra en logs.
- `MailAccountOAuthService.authorize`: sin cambios de autorización/estado `DISABLED` (`409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION`); llama a `authorizationUrl(state, account.email())`.
- `MailAccountOAuthService.handleCallback`:
  1. Sin cambios en `state`, `error=access_denied`, errores de Google, intercambio de código, scope/refresh token, perfil y cifrado.
  2. Obtiene el email real con `fetchProfileEmail`, lo normaliza y lo compara sin distinguir mayúsculas con `account.email()`: si no coincide → `MAIL_ACCOUNT_EMAIL_MISMATCH`, `result=ERROR&account=<id>`, auditoría `MAIL_ACCOUNT_ERROR`, conserva estado, email, token y `connectedAt` (solo actualiza último error/fecha si procede, RSK-136), sin guardar token.
  3. La comprobación de email duplicado en otra cuenta antes de conectar deja de ser necesaria (el email es único y coincide con el de la propia cuenta); se mantiene la captura de `MailAccountEmailDuplicatedException` al guardar como defensa ante carreras con el índice único, registrando `MAIL_ACCOUNT_EMAIL_DUPLICATED` sin tocar la conexión previa.
  4. Si coincide, `markConnected` cifra/sustituye token, deja `CONNECTED`, audita `MAIL_ACCOUNT_CONNECTED` y redirige `result=CONNECTED&account=<id>` como hasta ahora.

### 4. API REST, DTOs, errores y OpenAPI

- `CreateMailAccountRequest`: `name` (`@NotBlank @Size(max=120)`), `email` (`@NotBlank @Size(max=320)` y validación de formato con la misma regla lineal del dominio; ver abajo), `description` (`@Size(max=500)`, opcional), `groupId` (`@NotNull`).
  - Para que API y dominio acepten exactamente el mismo formato sin regex con backtracking (evitar `S8786`) se añade una constraint jakarta `@ValidEmail` en `mailbox.api.validation` que delega en `MailAccount.isValidEmail`; `GlobalExceptionHandler.translateConstraintCode` mapea `ValidEmail` a `FieldErrorCode.PATTERN`. `@Valid` sigue siendo la validación de entrada.
- `UpdateMailAccountRequest`: `name` (`@NotBlank @Size(max=120)`), `description` (`@Size(max=500)`, opcional), `status` (opcional, conserva el actual) y `version` (`@NotNull @Min(0)`). No declara `email`: si el cliente lo envía se ignora y nunca se modifica.
- `MailAccountResponse`: añade `description` (orden `id, name, email, description, groupId, status, connectedAt, lastErrorAt, lastErrorMessage, createdAt, version`); el mapper lo copia. Nunca incluye tokens ni contraseñas.
- `ErrorCode`: nuevo `MAIL_ACCOUNT_EMAIL_DUPLICATED(409, "Ya existe una cuenta de correo con ese correo electrónico")`. En `MailAccountController.translate`, `MailAccountEmailDuplicatedException` → `ApiException(MAIL_ACCOUNT_EMAIL_DUPLICATED)` (cubre alta y cualquier guardado). Respuesta `409` documentada en `POST /api/v1/mailbox/accounts`.
- Anotaciones OpenAPI actualizadas: `POST` describe el alta con `name/email/description/groupId` y el `409` de email duplicado; `PUT` describe edición de nombre/descripción/estado con email inmutable; `POST /{id}/authorize` menciona `prompt=select_account consent` y `login_hint`; `MailOAuthCallbackController` menciona la validación de coincidencia del email.
- `docs/api/error-codes.md`: añadir `MAIL_ACCOUNT_EMAIL_DUPLICATED | 409` a la tabla de `ErrorCode` y precisar en la tabla de motivos de `lastErrorMessage` que también aplica como motivo residual de carrera en el callback. `docs/api/openapi.json` se actualiza con el contrato real.

### 5. Persistencia

- `MailAccountJpaEntity`: campo `description` (`@Column(name="description", length=500)`), constructor y getter. `MailAccountMapper` mapea `description` en ambos sentidos. `MailAccountPersistenceAdapter` conserva la traducción de `ux_mail_account_email` a `MailAccountEmailDuplicatedException`.

### 6. Frontend (`features/mailbox` + i18n)

- `mail-account.ts`: `MailAccount` añade `description: string | null` (normalizada con `normalizeString`); `hasPreviousConnection` pasa a depender solo de `connectedAt !== null` (hay token previo si hubo conexión) para mantener las opciones de estado de `DISABLED` (`CONNECTED` solo si hubo conexión; si no, `PENDING_AUTH`).
- `MailAccountFormDialogComponent`:
  - Alta: campos nombre (obligatorio, máx. 120, no blanco), correo (obligatorio, formato email, máx. 320), descripción (opcional, máx. 500) y grupo (obligatorio). Envía `{name, email, description?, groupId}` (descripción recortada solo si no está vacía).
  - Edición: precarga nombre, correo (input `readonly`/no editable, sin control de envío) y descripción; permite editar nombre, descripción y estado según `editStatusOptions`; envía `{name, description?, status, version}` con `version` de `EditVersionService` y `OPTIMISTIC_LOCK_RELOAD` como ahora. `description` vacía se omite (el backend la borra).
  - Validación en cliente con `Validators` (nombre, email, descripción, grupo), errores por campo con `FieldErrorComponent`, `FIELD_ERRORS_CONTROL` para `400 VALIDATION_ERROR` (`name`, `email`, `description`, `groupId`, `status`) y `OPTIMISTIC_LOCK_CONFLICT` sin cambios. Un `409 MAIL_ACCOUNT_EMAIL_DUPLICATED` lo muestra el interceptor central con el texto traducido y el diálogo permanece abierto conservando los valores.
- `MailAccountDetailDialogComponent`: añade la descripción (con `mailbox.values.empty` si es nula) y mantiene nombre, correo, grupo, estado, fechas y último error.
- `MailAccountsPageComponent` y listado: sin cambios de columnas (nombre, correo, grupo, estado y columnas existentes); el correo ya se muestra desde el alta. Se conservan etiquetas, accesibilidad y acciones.
- i18n: `public/i18n/{es,en}/mailbox.json` añade `mailbox.form.email`, `mailbox.form.description`, `mailbox.form.emailReadonly` (si se muestra ayuda de solo lectura) y `mailbox.detail.description`; actualizar `errors.MAIL_ACCOUNT_EMAIL_DUPLICATED` en `{es,en}/errors.json` a un texto válido para alta y callback. `translation-catalog.spec.ts` actualiza la lista de claves esperadas.
- OpenAPI/cliente: actualizar `docs/api/openapi.json` y ejecutar `npm run api:generate` (el generador lee el snapshot versionado); `npm run api:check` debe quedar en verde. `CreateMailAccountRequest`/`UpdateMailAccountRequest`/`MailAccountResponse` generados reflejan los nuevos campos.

### 7. Documentación

- `backend/README.md` (sección de cuentas de correo): alta con `email` obligatorio/normalizado/único y `description` opcional; email inmutable en `PUT`; URL de autorización con `prompt=select_account consent` y `login_hint`; callback con coincidencia obligatoria del email y `MAIL_ACCOUNT_EMAIL_MISMATCH`; nueva migración `V13`; nuevo `409 MAIL_ACCOUNT_EMAIL_DUPLICATED`; auditoría sin cambios; nota de cuentas legadas con email nulo (RSK-240).
- `frontend/README.md` (sección de cuentas de correo): formulario con correo y descripción, correo solo lectura en edición, descripción en detalle, error de duplicado y cambio de `hasPreviousConnection` a `connectedAt`.
- `docs/api/error-codes.md`: nuevo `ErrorCode` y matiz del motivo de callback.

### 8. Pruebas

- **Backend dominio/persistencia:** `MailAccountTest` actualizada y ampliada (email obligatorio, formato, normalización a minúsculas, descripción opcional/trim/límite 500, `withDetails` no cambia email, `markConnected` exige coincidencia y conserva email); `MailAccountPersistenceIntegrationTest` (columna `description` persistida y leída, email único case-insensitive, migración `V13` aplicada en PostgreSQL); adaptar el resto de fixtures de tests que construyen `MailAccount` con el nuevo orden/campos (sin cambiar sus aserciones funcionales).
- **Backend unitarias:** `MailAccountServiceTest` (alta con email/descripción, edición de descripción/estado sin cambiar email, auditoría sin cambios); `MailAccountOAuthServiceTest` (URL con `login_hint` y `prompt`, `DISABLED`→409, callback coincidente y mismatch preservando conexión, carrera de duplicado); tests del validator `@ValidEmail`, `GoogleOAuthClient` (URL codificada) y mapeo de `ErrorCode`.
- **Backend integración MockMvc/API:** `MailboxApiIntegrationTest` con alta `{name, email, description?, groupId}` (respuesta con email y descripción), email obligatorio/inválido/largo → `400 VALIDATION_ERROR` con `fieldErrors.email`, email duplicado sin distinguir mayúsculas → `409 MAIL_ACCOUNT_EMAIL_DUPLICATED`, `PUT` con `email` distinto no lo modifica y actualiza descripción/estado/versión, `GET` listado/detalle incluyen `email` y `description` sin tokens, URL de `authorize` con `prompt=select_account consent` y `login_hint` igual al correo URL-encoded, callback coincidente y mismatch (`MAIL_ACCOUNT_EMAIL_MISMATCH` + `MAIL_ACCOUNT_ERROR` + `result=ERROR`, sin guardar token ni cambiar correo), contrato OpenAPI con los nuevos campos/409. `mvn verify` en `backend/` en verde.
- **Frontend unitarias (Vitest):** `mail-account.spec.ts` (descripción normalizada, `hasPreviousConnection` por `connectedAt`, opciones de estado), `mail-account-form-dialog.component.spec.ts` (alta con email/descripción, validaciones cliente, email obligatorio/formato, límites, modo edición con email solo lectura y payload sin email, 400 por campo, 409 duplicado), `mail-account-detail-dialog.component.spec.ts` (descripción), `mailbox-api.service.spec.ts` (cuerpos con email/description), `translation-catalog.spec.ts`; `npm run verify` en `frontend/` en verde.
- **Playwright** `e2e/mailbox.spec.ts` en `desktop-chromium` y `mobile-chromium` con la API simulada: alta pidiendo nombre, correo y descripción, validación en cliente, error 400 por campo, 409 de correo duplicado, edición con correo no editable y cambio de descripción/estado, detalle con descripción, y los flujos existentes de conexión/callback/borrado sin regresiones; sin overflow a 360 px y accesibilidad existente.
- Cobertura ≥ 80 % del código nuevo/modificado (JaCoCo en backend, cobertura de pruebas en frontend).

### 9. Orden de etapas y operación

El orden estándar encaja: `dev` (tanda 1 backend, tanda 2 frontend/cliente, tanda 3 documentación) → `devops` (Feature siempre) → `verify` → `review` → G2. No hay desviaciones ni ADR nuevo.

No se tocan ficheros de despliegue (`docker-compose.yml`, `Dockerfile`, CI, variables de entorno): no hay variables, secretos ni dependencias nuevas. `devops` ejecuta en `dind` la imagen backend actual y `docker compose up -d --wait` y mide: versiones/digests de imágenes sin cambios, migración `V13` aplicada en PostgreSQL (columna `description VARCHAR(500)` nullable y sin cambios en `email`), arranque y `healthy` de los servicios, `GET /actuator/health/readiness` 200, tamaño de imagen y ausencia de secretos en código/config/imagen.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `backend/src/main/resources/db/migration/V13__add_mail_account_description.sql` | Nueva migración: `ALTER TABLE mail_account ADD COLUMN description VARCHAR(500)`; sin tocar `email` ni datos. |
| `backend/src/main/java/com/apphouse/mailbox/domain/model/**` | `MailAccount` (description, email obligatorio/validado/normalizado/inmutable, `withDetails`), comandos `CreateMailAccountCommand`/`UpdateMailAccountCommand`, `MailAccount.isValidEmail`. |
| `backend/src/main/java/com/apphouse/mailbox/application/service/**` | `MailAccountService` (alta/edición con email y descripción; auditoría sin cambios), `MailAccountOAuthService` (`login_hint`, mismatch de email en callback). |
| `backend/src/main/java/com/apphouse/mailbox/domain/port/out/GoogleOAuthPort.java`, `infrastructure/google/GoogleOAuthClient.java` | `authorizationUrl(state, loginHint)` con `prompt=select_account consent` y `login_hint` URL-encoded. |
| `backend/src/main/java/com/apphouse/mailbox/api/**` | DTOs (`CreateMailAccountRequest`, `UpdateMailAccountRequest`, `MailAccountResponse`), constraint `@ValidEmail`, mapper, `MailAccountController` (traducción `MAIL_ACCOUNT_EMAIL_DUPLICATED`, anotaciones OpenAPI), callback. |
| `backend/src/main/java/com/apphouse/mailbox/infrastructure/persistence/**` | `MailAccountJpaEntity`, `MailAccountMapper` con `description`. |
| `backend/src/main/java/com/apphouse/shared/api/error/ErrorCode.java`, `GlobalExceptionHandler.java` | Nuevo `MAIL_ACCOUNT_EMAIL_DUPLICATED` (409) y mapeo de `ValidEmail` a `PATTERN`. |
| `frontend/src/app/features/mailbox/**` | `mail-account.ts`, formulario y detalle (email/descripción, solo lectura en edición), servicios/specs actualizados. |
| `frontend/public/i18n/{es,en}/{mailbox,errors}.json`, `frontend/src/app/core/i18n/translation-catalog.spec.ts` | Textos nuevos y mensaje de duplicado; catálogo de claves. |
| `frontend/src/app/core/api/generated/**`, `docs/api/openapi.json` | Snapshot OpenAPI y cliente regenerado con `npm run api:generate`; `npm run api:check`. |
| `docs/api/error-codes.md`, `backend/README.md`, `frontend/README.md` | Catálogo de errores y documentación del módulo/pantalla. |
| `backend/src/test/**`, `frontend/e2e/mailbox.spec.ts` | Pruebas unitarias, dominio, persistencia PostgreSQL, MockMvc/OpenAPI y Playwright actualizadas/nuevas. |
| Datos/APIs | `POST /api/v1/mailbox/accounts` (cuerpo con `email` obligatorio y `description` opcional; `409 MAIL_ACCOUNT_EMAIL_DUPLICATED`), `PUT /api/v1/mailbox/accounts/{id}` (sin `email`, con `description`), `GET` listado/detalle (`description`), `POST /{id}/authorize` (`login_hint`/`prompt`). Sin cambios en `DELETE`, sincronización, filtros ni adjuntos. |

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-240 | Cuentas legadas con `email` nulo (creadas antes de HIST-037) no se migran; el dominio ahora exige email y leerlas fallaría. | Media | El alcance excluye migrar datos; documentar en `backend/README.md` que deben revisarse/recrearse antes de habilitar esta versión sobre datos previos sin email; no hay semilla de `mail_account` en el repo; `verify` comprueba la migración solo añade `description`. |
| RSK-241 | Cambio de contrato en `POST /accounts`: clientes antiguos sin `email` reciben `400 VALIDATION_ERROR`; `PUT` ya no envía/recibe email. | Media | Despliegue coordinado backend/frontend de la misma versión, actualizar `docs/api/openapi.json` y regenerar cliente, documentar en README/OpenAPI y cubrir con pruebas de contrato. |
| RSK-242 | `login_hint` incluye el correo de la cuenta en la URL de autorización enviada al navegador/Google. | Baja | Parámetro estándar OAuth2 solo de preselección; la URL no se registra en logs ni auditoría y no sustituye la validación del callback; el correo no es un secreto. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | TANDA |
|---|---|---|---|
| 1 | `dev`: migración `V13` (solo `description`); dominio `MailAccount`/comandos (email obligatorio, validación lineal, normalización, inmutabilidad, `description`); persistencia JPA/mapper/adaptador; pruebas de dominio y persistencia PostgreSQL. | Backend | 1 |
| 2 | `dev`: `MailAccountService` y `MailAccountOAuthService`; `GoogleOAuthPort`/`GoogleOAuthClient` (`login_hint`, `prompt=select_account consent`); DTOs, `@ValidEmail`, `ErrorCode`, controlador/mapper y anotaciones OpenAPI; pruebas unitarias de servicios, OAuth, validador y URL. | Backend | 1 |
| 3 | `dev`: pruebas de integración MockMvc/OpenAPI (alta con email/descripción, validaciones, duplicado 409, inmutabilidad, URL de autorización, callback coincidente/mismatch) y `mvn verify` en `backend/`. | Backend | 1 |
| 4 | `dev`: actualizar `docs/api/openapi.json`, regenerar cliente (`npm run api:generate`), `mail-account.ts` (`description`, `hasPreviousConnection` por `connectedAt`), i18n `mailbox.json`/`errors.json` y `translation-catalog.spec.ts`. | Frontend/Contrato | 2 |
| 5 | `dev`: formulario de alta/edición (nombre, correo, descripción, grupo/estado; correo no editable en edición; errores por campo y duplicado) y detalle con descripción; pruebas unitarias de componentes/servicios y `npm run verify`. | Frontend | 2 |
| 6 | `dev`: actualizar/ampliar Playwright `e2e/mailbox.spec.ts` en escritorio y móvil y ejecutarlo. | Frontend | 2 |
| 7 | `dev`: actualizar `backend/README.md`, `frontend/README.md` y `docs/api/error-codes.md`. | Docs | 3 |
| 8 | `devops`: verificar en `dind` imagen backend actual + `docker compose up -d --wait`, migración `V13` en PostgreSQL, salud/readiness, versiones/digests, tamaños, arranque y 0 secretos (sin cambios de ficheros de despliegue). | Operación | — |
| 9 | `verify`: gates aplicables (1-8, 11-13; 9-10 no aplican) y CA1-CA13 con evidencia. | Verificación | — |
| 10 | `review`: auditar REPORT/trazabilidad y preparar ficha G2. | Revisión | — |

Etapas: dev ✔ · devops: Sí (Feature siempre; sin cambios de config/Docker/dependencias, verifica migración `V13` y operación en `dind`) · verify ✔ · review ✔.

Si hay despliegue, qué mide `devops` (daemon `dind`): versiones/digests de imágenes sin cambios, `docker compose up -d --wait` con servicios healthy, `GET /actuator/health/readiness` 200, migración Flyway `V13` aplicada en PostgreSQL (columna `description` `character varying(500)` nullable, `email` sin cambios), tamaño de imagen, tiempo de arranque y ausencia de secretos en código/config/imagen.

## Trazabilidad

Origen `docs/backlog/HIST-037.md` → este `DESIGN-037` → implementación `mailbox`/frontend/OpenAPI/catálogos → pruebas de la sección 8 → `REPORT-037.md` → PR.
