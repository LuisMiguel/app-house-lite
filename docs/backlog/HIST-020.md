# HIST-020: Sincronización diaria de metadatos de correo

Prioridad: Alta. Dependencias: HIST-018, HIST-019.

## Descripción
Leer una sola vez los correos de cada cuenta conectada y registrar sus metadatos y la lista de adjuntos en BBDD, sin eliminarlos ni modificarlos en el servidor. Esta historia no descarga adjuntos ni depende de los filtros: eso es HIST-022. La sincronización es independiente de los permisos de usuario.

## Alcance
Incluido: tablas `mail_message`, `mail_attachment` y `mail_sync_state`, tarea programada, sincronización manual, listado de correos y adjuntos, pruebas.
Excluido: filtros (HIST-021), descarga de adjuntos y retención (HIST-022), ejecución de procesadores (HIST-023), frontend.

## Modelo de datos
- `mail_message`: id, account_id, id de mensaje de Gmail (único por cuenta), id de hilo, remitente, destinatarios, asunto, fecha del correo, fecha de lectura, indicador de adjuntos, snippet. No se guarda el cuerpo.
- `mail_attachment`: id, message_id, **identificador de parte (`partId`) de Gmail, estable para re-descargar**, id de adjunto de Gmail (solo informativo, no estable), nombre, tipo MIME, tamaño, hash SHA-256 (nulo hasta descargar), ruta local (nula), estado (`NOT_DOWNLOADED`, `DOWNLOADED`, `PURGED`, `ERROR`), fecha de descarga.
- `mail_sync_state`: account_id, marca de agua, fecha de la última sincronización, resultado y número de correos nuevos.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Una tarea programada, por defecto diaria y configurable por variable de entorno, sincroniza cada cuenta `CONNECTED`, con el bloqueo de HIST-018 por cuenta. Las cuentas `PENDING_AUTH`, `ERROR` y `DISABLED` se omiten.
3. Solo se solicitan a Gmail los correos posteriores a la marca de agua; un correo ya registrado (mismo id de Gmail) no se lee ni se duplica. Reejecutar es idempotente. La marca de agua solo avanza hasta el último correo guardado con éxito.
4. La primera sincronización admite una fecha de inicio configurable para limitar el histórico.
5. La aplicación no elimina, mueve, etiqueta ni marca como leído ningún correo en Gmail.
6. De todos los correos se guardan los metadatos y la lista de adjuntos, todos en `NOT_DOWNLOADED`, con su `partId`.
7. Un fallo con un correo no detiene la sincronización de los demás; queda en el log de la aplicación y en el resultado de `mail_sync_state`. Si Gmail rechaza la autenticación, la cuenta pasa a `ERROR` (HIST-019).
8. `POST /api/v1/mailbox/accounts/{id}/sync` (rol `ADMIN`) lanza una sincronización manual, respetando el bloqueo; si ya hay una en curso, 409 `SYNC_IN_PROGRESS`. Responde 202.
9. `GET /api/v1/mailbox/accounts/{id}/sync-state` devuelve la última sincronización (fecha, resultado, correos nuevos) y si hay una en curso.
10. `GET /api/v1/mailbox/accounts/{id}/messages` lista los correos paginados con filtros por remitente, asunto y rango de fechas (`sender`, `subject`, `from`, `to`) y con el indicador de adjuntos; `GET /api/v1/mailbox/messages/{id}` devuelve el correo con sus adjuntos y estados.
11. Alcance y roles según HIST-015: `READER` consulta, `ADMIN` sincroniza; sin rol o fuera de alcance, 404.
12. Los logs no incluyen contenido de correos ni de adjuntos.
13. Las pruebas simulan Gmail y cubren primera carga, incremental, idempotencia, fallos parciales, cuenta en `ERROR`, sincronización manual en curso, alcance y roles.
14. El contrato OpenAPI se genera desde el código; los códigos nuevos se añaden a `docs/api/error-codes.md`.
15. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
16. Ningún secreto en código ni en configuración.
