# HIST-033: Pantalla de ejecuciones de filtros, estados y reprocesos

Prioridad: Media. Dependencias: HIST-023, HIST-032.

## Descripción
Pantalla para seguir el procesado de cada filtro: estado por correo, histórico de ejecuciones, errores y reintentos, con acciones para lanzar una ejecución o reprocesar correos.

## Alcance
Incluido: consulta de ejecuciones, resumen e histórico, ejecución manual, reproceso global y por correo, pruebas.
Excluido: configuración de filtros (HIST-032) y resultados de negocio de los procesadores.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. `/mantenimiento/filtros/:id/ejecuciones` es accesible desde el listado de filtros, con guarda de rol en `mail-filters`.
3. Un resumen superior (`GET /api/v1/mail-filters/{id}/summary`) muestra el filtro, su periodicidad, la fecha de la última ejecución, si hay una en curso y los contadores por estado (`PENDING`, `PROCESSED`, `ERROR`, `FAILED`).
4. La pestaña "Correos" usa `GET /{id}/executions`, paginada, con filtro `status`, y muestra asunto, remitente y fecha del correo, estado (color y texto), intentos, último error y próximo intento. Tarjetas en móvil.
5. La pestaña "Histórico" usa `GET /{id}/runs` y muestra inicio, fin (vacío si en curso), disparador, procesados, errores y resultado.
6. `ADMIN` lanza una ejecución (`POST .../run`) con confirmación y aviso de que se ha puesto en marcha, y reprocesa (`POST .../reprocess`) los correos en `ERROR` o `FAILED`, o todos con `all=true`, con confirmación que explica el alcance. `READER` no ve estas acciones.
7. Un correo con error muestra el motivo completo y permite reprocesarlo solo a él (`POST .../executions/{messageId}/reprocess`).
8. Refresco manual y, opcional, automático cada pocos segundos mientras el resumen indique una ejecución en curso; se detiene al salir.
9. `FILTER_RUN_IN_PROGRESS` y demás errores se comunican con mensaje claro; un filtro fuera de alcance (404) lleva a la pantalla uniforme.
10. Pruebas unitarias; pruebas de Playwright en escritorio y móvil con la API simulada: listado por estado, histórico, ejecución manual y en curso, reproceso total y por correo, errores y roles, con accesibilidad.
11. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
