# HIST-031: Pantalla de correos sincronizados y adjuntos

Prioridad: Media. Dependencias: HIST-020, HIST-022, HIST-030.

## Descripción
Pantalla para consultar los correos sincronizados de una cuenta, ver el estado de sus adjuntos, descargarlos (incluida la recuperación desde Gmail si no están en local) y lanzar una sincronización manual.

## Alcance
Incluido: listado con filtros, detalle con adjuntos, descarga, sincronización manual, pruebas.
Excluido: configuración de cuentas (HIST-030), filtros (HIST-032), vista del cuerpo del correo.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. `/mantenimiento/correo/mensajes` es accesible desde la pantalla de cuentas, con guarda de rol en `mailbox`.
3. Un selector de cuenta (entre las visibles) alimenta `GET /api/v1/mailbox/accounts/{id}/messages`, paginado, con remitente, asunto, fecha e indicador de adjuntos. Filtros `sender`, `subject`, `from`, `to`, reflejados en la URL. Tarjetas y filtros plegables en móvil.
4. Se muestra la fecha y el resultado de la última sincronización (`GET .../sync-state`) y si hay una en curso.
5. El detalle (`GET /api/v1/mailbox/messages/{id}`) lista los adjuntos con nombre, tipo, tamaño y estado traducido (`NOT_DOWNLOADED`, `DOWNLOADED`, `PURGED`, `ERROR`).
6. Descargar un adjunto llama a `POST /api/v1/mailbox/attachments/{id}/download` y entrega el fichero. Para `NOT_DOWNLOADED` o `PURGED` se muestra progreso, porque el backend lo recupera de Gmail con un tiempo máximo. `ATTACHMENT_DOWNLOAD_TIMEOUT` y `MAIL_ACCOUNT_NOT_AVAILABLE` se comunican con mensaje claro y reintento.
7. `ADMIN` ve "Sincronizar ahora" (`POST .../sync`, 202), con aviso de que se ha lanzado y refresco del estado; `SYNC_IN_PROGRESS` se explica. `READER` no lo ve.
8. No se muestra el cuerpo del correo; solo metadatos y adjuntos.
9. Estados de carga, vacío y error con los componentes compartidos; un 404 lleva a la pantalla uniforme.
10. Pruebas unitarias; pruebas de Playwright en escritorio y móvil con la API simulada: filtros, paginación, descarga presente y purgada, timeout, sincronización manual, con accesibilidad.
11. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
