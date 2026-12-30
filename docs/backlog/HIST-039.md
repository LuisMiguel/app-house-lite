# HIST-039: Adjuntos de correo no detectados durante la sincronización

Prioridad: Alta. Dependencias: HIST-020, HIST-022, HIST-031.

## Descripción
Los correos sincronizados aparecen siempre sin adjuntos aunque los tengan. Al consultar cada mensaje de Gmail con `format=metadata`, la respuesta incluye las cabeceras pero no el árbol de partes MIME (`payload.parts`), por lo que la sincronización guarda `hasAttachments=false`, no crea filas en `mail_attachment` y el detalle del correo muestra «Sin adjuntos». Las pruebas no lo detectaron porque el mock de `metadata` incluía `parts`, algo que Gmail no devuelve con ese formato.

### Pasos para reproducir
1. Conectar una cuenta de Gmail con correos que tengan adjuntos.
2. Lanzar una sincronización manual o esperar a la programada.
3. Abrir el detalle de un correo que tenga adjunto.

### Comportamiento actual
El listado y el detalle indican «Sin adjuntos» para todos los correos y no se muestra ningún adjunto que descargar.

### Comportamiento esperado
- Un correo con adjuntos se guarda con `hasAttachments=true` y sus adjuntos en `NOT_DOWNLOADED`, con `partId`, nombre, tipo MIME y tamaño.
- Un correo sin adjuntos se guarda con `hasAttachments=false` y sin filas en `mail_attachment`.
- El detalle muestra los adjuntos existentes y permite descargarlos.
- Los correos ya sincronizados antes del arreglo se reparan automáticamente sin borrar ni volver a crear la cuenta.

## Alcance
Incluido: corregir la consulta de Gmail de la sincronización para obtener la estructura de partes y detectar adjuntos; contemplar adjuntos en la parte raíz; migración con una marca por cuenta para ejecutar una sola vez la reconciliación; reconciliación automática de los correos ya sincronizados; conservar los adjuntos existentes y sus estados; pruebas unitarias, de persistencia e integración; actualizar `backend/README.md`.

Excluido: cambios en el frontend; cambios en contratos API u OpenAPI; cambios en filtros, descarga, retención o sincronización incremental; nuevos endpoints; modificar correos en Gmail; guardar el cuerpo de los correos.

## Modelo de datos
- `mail_sync_state` añade la columna nullable `attachments_reconciled_at TIMESTAMPTZ`, que marca cuándo se completó la reconciliación de adjuntos de la cuenta.
- No hay migración de datos existentes: la reconciliación se ejecuta automáticamente en la siguiente sincronización de cada cuenta sin marca.
- No se modifica ninguna otra tabla ni restricción.

## Reparación automática
- Al sincronizar una cuenta sin `attachments_reconciled_at`, se buscan sus mensajes existentes con `has_attachments=false` y sin adjuntos registrados.
- Para cada uno se consulta Gmail con el formato completo, se actualiza `has_attachments` y se insertan los adjuntos que falten por `(message_id, part_id)`.
- Los adjuntos ya existentes conservan estado, SHA-256, ruta local y fecha de descarga.
- La marca solo se guarda si todos los mensajes se revisaron correctamente; si hay fallos parciales, la cuenta queda sin marca y se reintenta en la siguiente sincronización sin bloquear el resto.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas; cobertura >= 80% del código nuevo/modificado (JaCoCo).
2. La sincronización consulta cada mensaje con `format=full` y extrae las partes MIME con `partId`, nombre, tipo MIME, tamaño y `attachmentId`, sin descargar el binario del adjunto.
3. Un correo con adjunto se guarda con `has_attachments=true` y una fila `NOT_DOWNLOADED` por adjunto; un correo sin adjunto se guarda con `has_attachments=false` y sin filas.
4. Un adjunto situado en la parte raíz del payload también se detecta y guarda.
5. La migración Flyway solo añade `attachments_reconciled_at` a `mail_sync_state`; `ddl-auto=validate` sigue pasando.
6. La reconciliación automática actualiza los correos existentes afectados, es idempotente y no duplica adjuntos; conserva los adjuntos ya presentes y sus estados; si falla algún mensaje, no marca la cuenta como reconciliada y lo reintenta en el siguiente sync.
7. No cambian el contrato OpenAPI, los endpoints, los roles, el alcance, la marca de agua ni el resto de reglas de sincronización.
8. El frontend sigue mostrando «Sin adjuntos» solo cuando el correo realmente no tiene adjuntos; no requiere cambios de código.
9. Pruebas: regresión del gateway con una respuesta `metadata` sin `parts` y nueva petición `format=full`; adjunto anidado y raíz; sincronización con adjuntos; reconciliación de correos existentes, idempotencia, conservación de adjuntos y fallo parcial; integración de sincronización manual y detalle con adjunto. El test de regresión falla sin el arreglo y pasa con él.
10. `backend/README.md` documenta la detección de adjuntos y la reconciliación automática. Ningún secreto ni contenido de correos o adjuntos aparece en logs.