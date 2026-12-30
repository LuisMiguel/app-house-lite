# HIST-037: Cuentas de correo con nombre, correo, descripción y selección de cuenta Google

Prioridad: Alta. Dependencias: HIST-019, HIST-030.

## Descripción
El alta de una cuenta de correo debe pedir nombre, correo y descripción. El campo `email` ya existe en `mail_account`; no se crea ni se migra, pero pasa a ser obligatorio desde el alta y no podrá modificarse después de crear la cuenta. La descripción es un campo nuevo opcional.

El correo registrado se usa como `login_hint` en la autorización de Google y como email esperado al validar el callback. La URL de autorización solicitará `prompt=select_account consent` para mostrar siempre el selector de cuentas y no reutilizar la sesión de Gmail abierta en otra pestaña, y `login_hint=<correo de la cuenta>` para preseleccionar el buzón correcto.

El resto del módulo de cuentas de correo se mantiene igual: CRUD, estados, bloqueo optimista, cifrado del refresh token, callback, auditoría y redirección al frontend.

## Alcance
Incluido: campo `description` en `mail_account`, dominio, API, DTO y respuesta; correo obligatorio e inmutable desde el alta; formulario de alta y edición con nombre, correo y descripción; `login_hint` y `prompt=select_account consent` en la URL de autorización; validación del correo de Google en el callback; migración Flyway solo para `description`; OpenAPI, códigos de error, README, cliente generado y pruebas.

Excluido: crear o migrar el campo `email`; migrar datos existentes; modificar la sincronización, filtros o adjuntos; nuevos proveedores distintos de Gmail; edición del correo tras el alta; contraseñas o tokens visibles.

## Modelo de datos
- `mail_account` añade únicamente `description VARCHAR(500)` opcional. El campo `email` ya existe y no se modifica su definición.
- No hay migración de datos existentes.
- La API y el dominio exigen `email` válido, normalizado a minúsculas y único sin distinguir mayúsculas al crear la cuenta (se mantiene el índice único sobre `lower(email)`).

## Propuesta de login_hint
- `POST /api/v1/mailbox/accounts/{id}/authorize` devuelve la URL de Google con `scope=https://www.googleapis.com/auth/gmail.readonly`, `access_type=offline`, `prompt=select_account consent`, `login_hint=<email de la cuenta>` (URL-encoded) y el `state` de un solo uso en sesión.
- `login_hint` solo preselecciona la cuenta en Google; no sustituye la validación del callback. El callback sigue obteniendo el email real con `gmail.googleapis.com/gmail/v1/users/me/profile` y lo compara con el correo registrado al crear la cuenta.
- Si el usuario elige otra cuenta de Google, el callback responde con redirección `result=ERROR&account=<id>`, registra `MAIL_ACCOUNT_EMAIL_MISMATCH` en el último error y audita `MAIL_ACCOUNT_ERROR`, sin guardar el token ni modificar el correo. Si la cuenta ya estaba conectada, conserva su conexión y token actuales.

## Criterios de aceptación
1. `mvn verify` en `backend/` y `npm run verify` en `frontend/` pasan sin errores.
2. La migración Flyway añade solo la columna `description` a `mail_account`; no crea ni migra `email` ni datos existentes.
3. `POST /api/v1/mailbox/accounts` acepta `{name, email, description?, groupId}`; valida nombre obligatorio (máx. 120), email obligatorio con formato válido (máx. 320) y descripción opcional (máx. 500); normaliza el email y devuelve la cuenta con `email` y `description`.
4. Un email duplicado sin distinguir mayúsculas en el alta devuelve `409 MAIL_ACCOUNT_EMAIL_DUPLICATED`; el código se añade al catálogo de errores HTTP y a OpenAPI.
5. El email es inmutable desde la creación: `PUT /api/v1/mailbox/accounts/{id}` acepta `{name, description?, status?, version}` y no permite modificar `email`; la interfaz de edición lo muestra como campo no editable. El resto de reglas de edición, estados y bloqueo optimista se mantienen.
6. `GET /api/v1/mailbox/accounts` y `GET /api/v1/mailbox/accounts/{id}` incluyen `email` y `description`; el listado muestra el correo desde el alta, aunque la cuenta aún no esté conectada. Nunca se incluyen tokens ni contraseñas.
7. `POST /{id}/authorize` devuelve una URL de Google con `prompt=select_account consent`, `login_hint` igual al correo de la cuenta correctamente URL-encoded, scope único `gmail.readonly`, `access_type=offline` y `state` en sesión. Una cuenta `DISABLED` sigue respondiendo `409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION`.
8. El callback valida el `state`, intercambia el código, obtiene el email del perfil de Gmail y exige que coincida sin distinguir mayúsculas con el correo de la cuenta. Si coincide, cifra el refresh token, pasa la cuenta a `CONNECTED`, audita `MAIL_ACCOUNT_CONNECTED` y redirige a `${APP_FRONTEND_URL}/mantenimiento/correo?result=CONNECTED&account=<id>`. Si no coincide, registra `MAIL_ACCOUNT_EMAIL_MISMATCH`, audita `MAIL_ACCOUNT_ERROR`, redirige con `result=ERROR` y no guarda token ni modifica el correo.
9. La pantalla de alta pide nombre, correo y descripción; valida los campos en cliente y muestra los errores de servidor por campo. La pantalla de edición precarga nombre, correo (solo lectura) y descripción; permite editar nombre, descripción y estado según las reglas existentes. Todos los textos visibles están traducidos por i18n.
10. El detalle de la cuenta muestra nombre, correo, descripción, grupo y estado; el listado mantiene nombre, correo, grupo y estado con las etiquetas y accesibilidad existentes.
11. OpenAPI, `docs/api/error-codes.md`, README, cliente generado del frontend y pruebas existentes se actualizan con los nuevos campos y códigos. No se rompen los flujos de sincronización, filtros ni adjuntos.
12. Pruebas backend unitarias, de dominio, de persistencia PostgreSQL y de integración MockMvc (alta con email/descripción, email obligatorio, duplicado, inmutabilidad en edición, URL con `prompt` y `login_hint`, coincidencia y mismatch en callback) y pruebas frontend unitarias y Playwright en escritorio y móvil. Cobertura >= 80% del código nuevo/modificado (JaCoCo).
13. Ningún secreto en código ni configuración; `client-id`, `client-secret`, clave de cifrado y tokens solo por entorno y nunca aparecen en respuestas, logs ni auditoría.