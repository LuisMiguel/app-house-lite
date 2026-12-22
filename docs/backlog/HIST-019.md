# HIST-019: Conexión de una cuenta de Gmail mediante OAuth2

Prioridad: Alta. Dependencias: HIST-011, HIST-015, HIST-016, HIST-017, HIST-018.

## Descripción
Permitir que un administrador del módulo `mailbox` registre una cuenta de Gmail para un grupo y la conecte mediante OAuth2 con el scope de solo lectura (`gmail.readonly`), sin manejar contraseñas. La cuenta pertenece a un único grupo y solo ese grupo la usa (cuentas, filtros y datos derivados son del grupo propietario; qué ve cada subgrupo se define en futuras historias de reparto). El token de refresco se guarda cifrado. La aplicación de Google se usa en producción para uso personal, sin verificar.

## Alcance
Incluido: tabla `mail_account`, flujo OAuth2 con Google, cifrado del token, CRUD y estado de la cuenta, redirección de retorno al frontend, puerto de dominio de acceso a Gmail, pruebas.
Excluido: lectura de correos (HIST-020), filtros (HIST-021), frontend (HIST-030).

## Modelo de datos
- `mail_account`: id, nombre, email (único, **nulo hasta conectar**), group_id (FK a `app_group`), estado (`PENDING_AUTH`, `CONNECTED`, `ERROR`, `DISABLED`), refresh token cifrado, fecha de conexión, fecha y mensaje del último error, fecha de creación, `version`.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Endpoints bajo `/api/v1/mailbox/accounts`: crear (nombre y grupo), listar (paginado), consultar, modificar nombre y estado (con `version`) y eliminar.
3. `POST /{id}/authorize` devuelve la URL de consentimiento de Google, solicitando acceso sin conexión (`access_type=offline`) y `prompt=consent` para obtener siempre el refresh token. Guarda un `state` ligado a la sesión y a la cuenta.
4. El endpoint de retorno valida el `state` contra la sesión, intercambia el código, guarda el token cifrado, obtiene el email con `users.getProfile` y pasa la cuenta a `CONNECTED`. Responde siempre con una redirección a `${APP_FRONTEND_URL}/mantenimiento/correo?result=<código>&account=<id>`, con `CONNECTED`, `DENIED` (el usuario no concede el permiso) o `ERROR`. Un `state` inválido o ajeno termina en `ERROR` sin modificar ninguna cuenta.
5. Solo se solicita el scope `gmail.readonly`; la aplicación no puede modificar ni eliminar correos del servidor.
6. El refresh token se cifra con AES-GCM antes de persistirse; la clave se define solo por variable de entorno. El token nunca se devuelve por la API ni aparece en logs, errores ni `audit_log`.
7. El email es único entre cuentas. Conectar con una cuenta de Gmail ya registrada en otra cuenta devuelve (por redirección `result=ERROR`, y por API en las consultas) el código `MAIL_ACCOUNT_EMAIL_DUPLICATED`; la cuenta afectada no cambia.
8. Reconectar una cuenta ya conectada o en `ERROR` es válido y sustituye el token, pero el email obtenido debe coincidir con el ya registrado; en otro caso `MAIL_ACCOUNT_EMAIL_MISMATCH` y no se modifica nada.
9. Estados: una cuenta `PENDING_AUTH` o `DISABLED` no sincroniza ni se usa; `ERROR` conserva su token y puede reconectarse; `DISABLED` solo se alcanza por modificación manual y de ella se vuelve a `CONNECTED` o `PENDING_AUTH` según tenga token.
10. Eliminar una cuenta solo es posible si no tiene correos sincronizados ni filtros (409 `MAIL_ACCOUNT_HAS_DATA`); en ese caso hay que deshabilitarla. Al eliminar una cuenta vacía se revoca el token en Google si lo tiene, sin que un fallo de la revocación impida el borrado.
11. Alcance y roles según el motor de HIST-015: la cuenta pertenece a un grupo del subárbol del administrador; `READER` consulta y `ADMIN` modifica; fuera de alcance o sin rol, 404.
12. Existe un puerto de dominio `MailboxGateway` (listar mensajes con metadatos y partes, obtener mensaje, descargar un adjunto por identificador de parte) con implementación Gmail en infraestructura, sin dependencias del dominio hacia el SDK de Google.
13. Si Google revoca el token (`invalid_grant`) o rechaza la autenticación, la cuenta pasa a `ERROR` con motivo y fecha, y queda en el log de la aplicación. Se documenta que una aplicación de Google en modo «Testing» hace caducar los tokens a los 7 días y que se espera el modo «En producción» sin verificar.
14. Altas, cambios, conexiones, reconexiones, errores y borrados se registran en `audit_log` con códigos propios (`MAIL_ACCOUNT_CREATED`, `MAIL_ACCOUNT_UPDATED`, `MAIL_ACCOUNT_CONNECTED`, `MAIL_ACCOUNT_ERROR`, `MAIL_ACCOUNT_DELETED`) añadidos al catálogo, sin datos sensibles.
15. Las pruebas simulan Google y cubren flujo correcto, denegación, `state` inválido, cuenta duplicada, email distinto al reconectar, token revocado, cifrado, borrado con y sin datos, alcance y roles.
16. El contrato OpenAPI se genera desde el código e incluye estos endpoints; los códigos nuevos se añaden a `docs/api/error-codes.md`.
17. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
18. `client-id`, `client-secret` y la clave de cifrado solo por variables de entorno; ningún secreto en código ni en configuración.
