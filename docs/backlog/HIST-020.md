# HIST-020: Ejecución periódica de filtros, estado de procesado y reintentos

Prioridad: Alta. Dependencias: HIST-018, HIST-019.

## Descripción
Ejecutar periódicamente cada filtro activo sobre los correos ya sincronizados, llamar a su procesador y registrar el resultado por pareja (correo, filtro). Los correos procesados con éxito quedan marcados para ese filtro; los que fallan quedan pendientes y se reintentan. La ejecución es independiente de los permisos de usuario.

## Alcance
Incluido: tabla `mail_filter_execution`, planificador con periodicidad por filtro, reintentos con espera creciente, ejecución y reproceso manual, consulta de estado, pruebas.
Excluido: procesadores reales de facturas, frontend.

## Modelo de datos
- `mail_filter_execution`: filter_id, message_id (clave primaria compuesta), estado (`PENDING`, `PROCESSED`, `ERROR`, `FAILED`), número de intentos, último error, fecha del último intento, fecha del próximo intento, fecha de procesado.
- `mail_filter_run`: id, filter_id, inicio, fin, correos procesados, errores, resultado.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Un planificador ejecuta cada filtro activo según su periodicidad, sin depender de ningún usuario; cambiar la periodicidad o activar o desactivar un filtro surte efecto sin reiniciar. Un bloqueo distribuido evita que el mismo filtro corra dos veces a la vez.
3. En cada ejecución se seleccionan los correos que coinciden con el filtro y que no están en estado `PROCESSED` para ese filtro, y se llama al procesador asignado con los datos del correo y sus adjuntos.
4. Si el procesador responde con éxito, la pareja pasa a `PROCESSED` y no se vuelve a procesar. Si falla o lanza una excepción, pasa a `ERROR`, incrementa los intentos, guarda el motivo y calcula el próximo intento con espera creciente.
5. Los correos en `ERROR` se reintentan en ejecuciones posteriores hasta un máximo configurable de intentos; superado, pasan a `FAILED` y solo se reintentan manualmente.
6. Si un correo coincide con el filtro pero sus adjuntos no están descargados, se solicita su descarga (HIST-018) antes de procesar; si no se puede, la pareja queda en `ERROR` y se reintenta.
7. Un fallo en un correo no impide procesar los demás. Un mismo correo puede ser procesado por varios filtros de forma independiente, aunque compartan procesador o criterios.
8. Se define como contrato que los procesadores sean idempotentes: reprocesar un correo no puede duplicar resultados. Se documenta y se verifica con un procesador de ejemplo en pruebas.
9. `POST /api/v1/mail-filters/{id}/run` lanza una ejecución manual y `POST /api/v1/mail-filters/{id}/reprocess` reintenta los correos en `ERROR` o `FAILED`, o todos si se indica. Ambos requieren rol `ADMIN` en `mail-filters` y alcance sobre el filtro.
10. `GET /api/v1/mail-filters/{id}/executions` lista, paginados, el estado por correo con filtro por estado, y `GET /api/v1/mail-filters/{id}/runs` el histórico de ejecuciones. Requieren `READER` o superior.
11. Las ejecuciones manuales y los reprocesos se registran en `audit_log` con el actor; las automáticas se registran en `mail_filter_run`.
12. Los logs no incluyen contenido de correos ni de adjuntos.
13. Las pruebas usan procesadores de ejemplo y cubren éxito, fallo con reintento, paso a `FAILED`, idempotencia, varios filtros sobre el mismo correo, periodicidad distinta por filtro, descarga previa de adjuntos y reproceso manual.
14. El contrato OpenAPI se genera desde el código e incluye estos endpoints.
15. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
16. Ningún secreto en código ni en configuración.
