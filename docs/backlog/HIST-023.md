# HIST-023: Ejecución periódica de filtros, estado de procesado y reintentos

Prioridad: Alta. Dependencias: HIST-018, HIST-021, HIST-022.

## Descripción
Ejecutar periódicamente cada filtro activo sobre los correos ya sincronizados, llamar a su procesador y registrar el resultado por pareja (correo, filtro). Los procesados con éxito quedan marcados; los que fallan quedan pendientes y se reintentan. La ejecución es independiente de los permisos de usuario. Incluye los datos de resumen y de seguimiento que necesita la pantalla de ejecuciones.

## Alcance
Incluido: tablas `mail_filter_execution` y `mail_filter_run`, planificador con periodicidad por filtro, reintentos con espera creciente, ejecución y reproceso manual (global y por correo), resumen, consulta de estado, pruebas.
Excluido: procesadores reales de facturas, frontend (HIST-033).

## Modelo de datos
- `mail_filter_execution`: filter_id, message_id (clave compuesta), estado (`PENDING`, `PROCESSED`, `ERROR`, `FAILED`), intentos, último error, último intento, próximo intento, fecha de procesado.
- `mail_filter_run`: id, filter_id, inicio, fin (**nulo mientras está en curso**), disparador (`SCHEDULED` o `MANUAL`), actor (nulo si automática), correos procesados, errores, resultado.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Un planificador ejecuta cada filtro activo no eliminado según su periodicidad, sin depender de ningún usuario; cambiar la periodicidad o activar o desactivar surte efecto sin reiniciar. El bloqueo de HIST-018 impide que el mismo filtro corra dos veces a la vez. Se omiten los filtros cuya cuenta no esté `CONNECTED`.
3. En cada ejecución se seleccionan, con `MailMatcher` (HIST-021), los correos que coinciden y que no están `PROCESSED` para ese filtro y cuyo próximo intento ya ha llegado, y se llama al procesador con el correo, sus adjuntos y el contexto de propiedad.
4. Si el procesador tiene éxito, la pareja pasa a `PROCESSED` y no se repite. Si falla o lanza una excepción, pasa a `ERROR`, incrementa intentos, guarda el motivo (sin contenido del correo) y calcula el próximo intento con espera creciente.
5. Los correos en `ERROR` se reintentan hasta un máximo configurable; superado, pasan a `FAILED` y solo se reintentan manualmente.
6. Si el correo tiene adjuntos `NOT_DOWNLOADED`, `PURGED` o con fichero ausente, se descargan antes de procesar (HIST-022); si no se puede, la pareja queda en `ERROR` y se reintenta.
7. Un fallo en un correo no impide procesar los demás. Un correo puede procesarse por varios filtros de forma independiente.
8. Contrato documentado y verificado con un procesador de ejemplo: los procesadores son idempotentes.
9. `POST /api/v1/mail-filters/{id}/run` (202) lanza una ejecución manual; si ya hay una en curso, 409 `FILTER_RUN_IN_PROGRESS`. `POST /{id}/reprocess` reintenta los correos en `ERROR` o `FAILED`, o todos con `all=true`, y `POST /{id}/executions/{messageId}/reprocess` reintenta un único correo. Requieren `ADMIN` y alcance.
10. `GET /{id}/executions` lista, paginado, el estado por correo con filtro `status` e incluye asunto, remitente y fecha del correo; `GET /{id}/runs` el histórico paginado.
11. `GET /{id}/summary` devuelve la fecha de la última ejecución, si hay una en curso y los contadores por estado. Requieren `READER` o superior.
12. Ejecuciones manuales y reprocesos se registran en `audit_log` (`MAIL_FILTER_RUN_MANUAL`, `MAIL_FILTER_REPROCESSED`) con el actor; las automáticas en `mail_filter_run`.
13. Los logs no incluyen contenido de correos ni de adjuntos.
14. Las pruebas cubren éxito, fallo con reintento, `FAILED`, idempotencia, varios filtros sobre el mismo correo, periodicidades distintas, cuenta no conectada, descarga previa, ejecución en curso, reproceso global y por correo, resumen y alcance y roles.
15. El contrato OpenAPI se genera desde el código; los códigos nuevos se añaden a `docs/api/error-codes.md`.
16. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
17. Ningún secreto en código ni en configuración.
