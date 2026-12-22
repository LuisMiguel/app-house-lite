# HIST-027: Pantalla de cuenta de correo y conexión con Google

Prioridad: Alta. Dependencias: HIST-021, HIST-022, HIST-024, HIST-017.

## Descripción
Pantalla de mantenimiento para dar de alta cuentas de correo asignadas a un grupo, conectarlas a Gmail mediante el consentimiento de Google y ver su estado. El administrador no escribe contraseñas ni ve nunca el token.

## Alcance
Incluido: listado y detalle de cuentas, alta, edición, borrado, flujo de conexión con Google, estado de la cuenta, ajuste de backend para volver al frontend, pruebas.
Excluido: correos sincronizados (HIST-028), filtros (HIST-029).

## Cambio requerido en backend (ajuste de HIST-017)
El endpoint de retorno del consentimiento de Google redirige al frontend en lugar de responder con JSON: `${APP_FRONTEND_URL}/mantenimiento/correo?result=<código>&account=<id>`, con códigos `CONNECTED`, `DENIED` o `ERROR`. Se amplían las pruebas de HIST-017 para cubrir esas redirecciones.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores; `mvn verify` en `backend/` sigue pasando con el ajuste.
2. La ruta `/mantenimiento/correo` aparece en el menú para quienes tienen rol en `mailbox`, protegida por guarda.
3. El listado usa `GET /api/v1/mailbox/accounts` y muestra nombre, email, grupo, estado (`PENDING_AUTH`, `CONNECTED`, `ERROR`, `DISABLED`) con etiqueta de color y texto, fecha de conexión y último error. En móvil se presenta como tarjetas.
4. Un `ADMIN` crea una cuenta indicando nombre y grupo (selector con el subárbol visible); queda en `PENDING_AUTH` hasta conectarla.
5. El botón "Conectar" llama a `POST /api/v1/mailbox/accounts/{id}/authorize` y redirige a la URL de consentimiento de Google. Al volver, la pantalla muestra el resultado (conectada, permiso denegado o error) y refresca el estado.
6. Una cuenta en `ERROR` muestra el motivo y la fecha, con acción "Reconectar". Reconectar con una cuenta de Gmail ya registrada (409) se explica al usuario.
7. Se pueden editar nombre y estado, y eliminar la cuenta con confirmación que advierte de las consecuencias.
8. La interfaz no muestra, solicita ni almacena en ningún momento contraseñas ni tokens; solo muestra el email conectado y el estado.
9. `READER` consulta; `ADMIN` modifica; una cuenta fuera de alcance (404) lleva a la pantalla uniforme.
10. Pruebas unitarias de componentes y servicio; pruebas de Playwright en escritorio y móvil con la API y Google simulados: alta, conexión correcta, conexión denegada, cuenta en error, duplicada y roles.
11. Cobertura >= 80% del código nuevo, frontend y backend. Todos los textos por i18n. Ningún secreto en código ni en configuración.
