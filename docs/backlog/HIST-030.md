# HIST-030: Pantalla de cuentas de correo y conexión con Google

Prioridad: Alta. Dependencias: HIST-019, HIST-024, HIST-025, HIST-027.

## Descripción
Pantalla de mantenimiento para dar de alta cuentas de correo asignadas a un grupo, conectarlas a Gmail mediante el consentimiento de Google y ver su estado. El administrador no escribe contraseñas ni ve nunca el token. El backend ya redirige al frontend tras el consentimiento (HIST-019).

## Alcance
Incluido: listado y detalle, alta, edición, borrado, flujo de conexión, estado, pruebas.
Excluido: correos sincronizados (HIST-031), filtros (HIST-032).

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. `/mantenimiento/correo` aparece en el menú para quienes tienen rol en `mailbox`, con guarda. El router distingue esta ruta (con `?result=` y `account=`) de `/mantenimiento/correo/mensajes`.
3. El listado usa `GET /api/v1/mailbox/accounts` y muestra nombre, email (vacío si aún no conectada), grupo, estado (`PENDING_AUTH`, `CONNECTED`, `ERROR`, `DISABLED`) con etiqueta de color y texto, fecha de conexión y último error. Tarjetas en móvil.
4. `ADMIN` crea una cuenta con nombre y grupo (selector del subárbol visible); queda `PENDING_AUTH`.
5. "Conectar" llama a `POST /{id}/authorize` y redirige a Google. Al volver, la pantalla lee `result` y `account`, muestra el resultado (conectada, permiso denegado, error con su causa si procede) y refresca el estado; después limpia los parámetros de la URL.
6. Una cuenta en `ERROR` muestra motivo y fecha con "Reconectar". `MAIL_ACCOUNT_EMAIL_DUPLICATED` y `MAIL_ACCOUNT_EMAIL_MISMATCH` se explican. Se muestra un aviso permanente de que, si la aplicación de Google está en modo de pruebas, la conexión caduca a los 7 días.
7. Se pueden editar nombre y estado (con `version`) y eliminar la cuenta con confirmación. `MAIL_ACCOUNT_HAS_DATA` explica que solo puede deshabilitarse y ofrece esa acción.
8. La interfaz no muestra, solicita ni almacena contraseñas ni tokens.
9. `READER` consulta; `ADMIN` modifica; una cuenta fuera de alcance (404) lleva a la pantalla uniforme. Desde cada cuenta hay enlace a sus correos (HIST-031).
10. Pruebas unitarias; pruebas de Playwright en escritorio y móvil con API y Google simulados: alta, conexión correcta, denegada, en error, email duplicado, borrado con datos y roles, con accesibilidad.
11. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
