# HIST-022: Descarga de adjuntos, descarga bajo demanda y retención

Prioridad: Alta. Dependencias: HIST-020, HIST-021.

## Descripción
Descargar a disco los adjuntos de los correos que coinciden con algún filtro activo, servirlos a los usuarios (recuperándolos de Gmail si no están en local) y purgar los ficheros pasado un plazo. Si un filtro nuevo coincide con correos antiguos cuyo adjunto no se descargó o ya se purgó, se vuelve a descargar de Gmail cuando haga falta.

## Alcance
Incluido: descarga programada, descarga bajo demanda, almacenamiento en disco, retención, pruebas.
Excluido: ejecución de procesadores (HIST-023), frontend.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Una tarea programada (con bloqueo por cuenta, HIST-018) descarga los adjuntos `NOT_DOWNLOADED` de los correos que coinciden con algún filtro activo de la cuenta, según `MailMatcher` (HIST-021). Al crear o activar un filtro, sus coincidencias pendientes se descargan en la siguiente ejecución, sin tocar el resto.
3. Los ficheros se guardan bajo un directorio base configurable (volumen persistente), con nombre saneado, una ruta derivada de ids internos y comprobación contra path traversal. Se calcula el SHA-256 y se guarda tamaño real; un adjunto que supera un tamaño máximo configurable queda en `ERROR` con motivo.
4. La descarga usa el `partId` guardado (no el `attachmentId` de Gmail, que no es estable) y es idempotente; un fallo en un adjunto no detiene los demás y lo deja en `ERROR`, con reintento en la siguiente ejecución.
5. `POST /api/v1/mailbox/attachments/{id}/download` devuelve el fichero. Si está `NOT_DOWNLOADED`, `PURGED` o su fichero falta en disco, se descarga de Gmail en la propia petición, con un tiempo máximo configurable (por defecto 30 s); al excederlo, 504 `ATTACHMENT_DOWNLOAD_TIMEOUT` y puede reintentarse. Si la cuenta no está `CONNECTED`, 409 `MAIL_ACCOUNT_NOT_AVAILABLE`.
6. Una descarga bajo demanda concurrente del mismo adjunto no lo descarga dos veces ni deja ficheros a medias (escritura a temporal y renombrado).
7. La descarga bajo demanda requiere `READER` o superior en `mailbox` y alcance sobre la cuenta; se envía con `Content-Disposition` seguro y el tipo MIME guardado.
8. Retención: se purga el fichero de un adjunto `DOWNLOADED` cuando han pasado N días desde su descarga (configurable, por defecto 30), con independencia de si se ha procesado. La tarea (con bloqueo) borra el fichero, deja el registro en `PURGED` y conserva sus metadatos.
9. Si más tarde un filtro necesita un adjunto `PURGED` o no descargado, se descarga de nuevo en ese momento (HIST-023) o en la siguiente ejecución de descarga.
10. Las descargas y purgas se registran en el log de la aplicación sin contenido; las descargas por usuario se registran en `audit_log` como `MAIL_ATTACHMENT_DOWNLOADED`.
11. Las pruebas simulan Gmail y disco, y cubren descarga solo de coincidentes, descarga tras crear un filtro, re-descarga tras purga, timeout, concurrencia, path traversal, límite de tamaño, retención y alcance y roles.
12. El contrato OpenAPI se genera desde el código; los códigos nuevos se añaden a `docs/api/error-codes.md`.
13. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
14. Ningún secreto en código ni en configuración; los logs no incluyen contenido de correos ni de adjuntos.
