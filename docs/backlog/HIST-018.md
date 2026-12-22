# HIST-018: Sincronización diaria de correos y almacenamiento de adjuntos

Prioridad: Alta. Dependencias: HIST-017.

## Descripción
Leer una sola vez los correos de cada cuenta conectada y registrarlos en BBDD, sin eliminarlos ni modificarlos en el servidor. De todos los correos se guardan los metadatos; los adjuntos solo se descargan de los correos que coinciden con algún filtro activo (HIST-019). Si más adelante se crea un filtro que coincide con correos antiguos cuyos adjuntos no se descargaron, se pueden descargar entonces desde Gmail. La sincronización es independiente de los permisos de usuario.

## Alcance
Incluido: tablas `mail_message` y `mail_attachment`, tarea diaria de sincronización, descarga de adjuntos pendientes, descarga bajo demanda, política de retención, ejecución manual, pruebas.
Excluido: definición de filtros (HIST-019), procesado (HIST-020), frontend.

## Modelo de datos
- `mail_message`: id, account_id, id de mensaje de Gmail (único por cuenta), id de hilo, remitente, destinatarios, asunto, fecha del correo, fecha de lectura, indicador de adjuntos, snippet. No se guarda el cuerpo completo.
- `mail_attachment`: id, message_id, id de adjunto de Gmail, nombre, tipo MIME, tamaño, hash SHA-256, ruta local, estado (`NOT_DOWNLOADED`, `DOWNLOADED`, `PURGED`, `ERROR`), fecha de descarga.
- `mail_sync_state`: account_id, marca de agua (fecha o `historyId`), fecha de la última sincronización, resultado.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Una tarea programada, por defecto diaria y configurable por variable de entorno, sincroniza cada cuenta `CONNECTED`. Un bloqueo distribuido evita ejecuciones simultáneas de la misma cuenta.
3. Solo se solicitan a Gmail los correos posteriores a la marca de agua; un correo ya registrado (mismo id de Gmail) no se lee ni se duplica. Reejecutar la tarea es idempotente.
4. La primera sincronización de una cuenta admite una fecha de inicio configurable para limitar el histórico.
5. La aplicación no elimina, mueve, etiqueta ni marca como leído ningún correo en Gmail.
6. De todos los correos se guardan los metadatos y la lista de adjuntos (sin descargar).
7. Los adjuntos se descargan solo cuando el correo coincide con algún filtro activo de la cuenta; se almacenan en disco bajo un directorio base configurable, con nombre saneado y comprobación contra path traversal.
8. Al crear o activar un filtro, los adjuntos aún no descargados de los correos que ya coinciden con él pasan a descargarse en la siguiente ejecución, sin tocar el resto.
9. `POST /api/v1/mailbox/attachments/{id}/download` (o equivalente) devuelve el fichero; si ya no está en local (`PURGED`), se vuelve a descargar de Gmail usando los metadatos del correo. Solo con rol `READER` o superior en `mailbox` y dentro del alcance del grupo.
10. Retención configurable de adjuntos: conservarlos N días o hasta que todos los filtros que coinciden con el correo los hayan procesado. Una tarea programada purga los ficheros según la política y deja el registro con estado `PURGED`.
11. `POST /api/v1/mailbox/accounts/{id}/sync` lanza una sincronización manual (`ADMIN`), y `GET /api/v1/mailbox/accounts/{id}/messages` lista los correos paginados con filtros por remitente, asunto y rango de fechas.
12. Un fallo con un correo o adjunto no detiene la sincronización de los demás; queda en el log de la aplicación y el adjunto en estado `ERROR`. Si Gmail rechaza la autenticación, la cuenta pasa a `ERROR`.
13. Las pruebas simulan Gmail y cubren primera carga, sincronización incremental, idempotencia, descarga de adjuntos solo de correos coincidentes, descarga tras crear un filtro nuevo, re-descarga de un adjunto purgado, retención y fallos parciales.
14. El contrato OpenAPI se genera desde el código e incluye estos endpoints.
15. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
16. Ningún secreto en código ni en configuración; los logs no incluyen contenido de correos ni de adjuntos.
