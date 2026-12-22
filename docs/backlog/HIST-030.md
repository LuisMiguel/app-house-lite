# HIST-030: Pantalla de ejecuciones de filtros, estados y reprocesos

Prioridad: Media. Dependencias: HIST-029, HIST-020.

## Descripción
Pantalla para seguir el procesado de cada filtro: estado por correo, histórico de ejecuciones, errores y reintentos, con acciones para lanzar una ejecución o reprocesar correos con error.

## Alcance
Incluido: consulta de ejecuciones y del histórico, ejecución manual, reproceso, pruebas.
Excluido: configuración de filtros (HIST-029) y resultados de negocio de los procesadores.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. La ruta `/mantenimiento/filtros/:id/ejecuciones` es accesible desde el listado de filtros para quienes tienen rol en `mail-filters`, protegida por guarda.
3. Un resumen superior muestra el filtro, su periodicidad, la fecha de la última ejecución y los contadores por estado (`PENDING`, `PROCESSED`, `ERROR`, `FAILED`).
4. La pestaña "Correos" usa `GET /api/v1/mail-filters/{id}/executions`, paginada, con filtro por estado, y muestra el correo (asunto, remitente, fecha), estado con etiqueta de color y texto, número de intentos, último error y fecha del próximo intento. En móvil, tarjetas.
5. La pestaña "Histórico" usa `GET /api/v1/mail-filters/{id}/runs` y muestra inicio, fin, correos procesados, errores y resultado de cada ejecución.
6. Un `ADMIN` puede lanzar una ejecución (`POST .../run`) con confirmación y aviso de que se ha puesto en marcha, y reprocesar (`POST .../reprocess`) los correos en `ERROR` o `FAILED`, o todos, con confirmación que explica el alcance. Un `READER` no ve estas acciones.
7. Un correo concreto con error permite ver el motivo completo y, si procede, reprocesarlo solo a él.
8. La pantalla se puede refrescar manualmente y, de forma opcional, con actualización automática cada pocos segundos mientras hay una ejecución en curso; se detiene al salir de la pantalla.
9. Un 409 o error del backend en una acción se comunica con un mensaje claro; un filtro fuera de alcance (404) lleva a la pantalla uniforme.
10. Pruebas unitarias de componentes y servicio; pruebas de Playwright en escritorio y móvil con la API simulada: listado por estado, histórico, ejecución manual, reproceso total y parcial, errores y roles, con comprobación de accesibilidad.
11. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
