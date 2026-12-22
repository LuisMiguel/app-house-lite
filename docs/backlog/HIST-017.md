# HIST-017: Conexión a una cuenta de Gmail mediante OAuth2

Prioridad: Alta. Dependencias: HIST-016, HIST-014, HIST-015.

## Descripción
Permitir que un administrador del módulo `mailbox` conecte una cuenta de Gmail a un grupo mediante OAuth2 con el scope de solo lectura (`gmail.readonly`), sin manejar contraseñas. La cuenta pertenece a un grupo y pueden usarla los filtros de ese grupo y de sus descendientes. El token de refresco se guarda cifrado.

## Alcance
Incluido: tabla `mail_account`, flujo de autorización OAuth2 con Google, cifrado del token, CRUD y consulta de estado de la cuenta, puerto de dominio de acceso a Gmail, pruebas.
Excluido: lectura de correos (HIST-018), filtros (HIST-019), frontend.

## Modelo de datos
- `mail_account`: id, nombre, email (único), group_id (FK a `app_group`), estado (`PENDING_AUTH`, `CONNECTED`, `ERROR`, `DISABLED`), refresh token cifrado, fecha de conexión, fecha del último error y su mensaje, fecha de creación.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Endpoints bajo `/api/v1/mailbox/accounts`: crear (indicando el grupo), listar, consultar, modificar nombre y estado, y eliminar.
3. `POST /api/v1/mailbox/accounts/{id}/authorize` devuelve la URL de consentimiento de Google y el endpoint de retorno completa el flujo, valida el parámetro `state` contra la sesión y guarda el token. La cuenta pasa a `CONNECTED`.
4. Solo se solicita el scope `gmail.readonly`; la aplicación no puede modificar ni eliminar correos del servidor.
5. El refresh token se cifra con AES-GCM antes de persistirse; la clave se define solo por variable de entorno. El token nunca se devuelve por la API, ni aparece en logs ni en `audit_log`.
6. El email de la cuenta conectada se toma de Google y es único; conectar una cuenta ya registrada devuelve 409.
7. Un grupo puede tener varias cuentas; la cuenta se asigna a un grupo del subárbol del usuario administrador, según el motor de HIST-014. Los recursos fuera de alcance devuelven 404.
8. `READER` consulta y `ADMIN` modifica; sin rol o con `NO_ACCESS`, 404; sin sesión, 401.
9. Existe un puerto de dominio `MailboxGateway` (listar mensajes, obtener mensaje, descargar adjunto) con implementación para Gmail API en infraestructura, sin dependencias del dominio hacia el SDK de Google.
10. Si Google revoca el token o falla la autenticación, la cuenta pasa a `ERROR` con el motivo y se registra en el log de la aplicación.
11. Las altas, cambios, conexiones y borrados de cuentas se registran en `audit_log` sin datos sensibles.
12. Las pruebas simulan Google (sin llamadas reales) y cubren flujo correcto, `state` inválido, cuenta duplicada, token revocado, cifrado, alcance de grupo y roles.
13. El contrato OpenAPI se genera desde el código e incluye estos endpoints.
14. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
15. `client-id`, `client-secret` y la clave de cifrado solo por variables de entorno; ningún secreto en código ni en configuración.
