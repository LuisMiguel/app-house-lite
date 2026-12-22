# HIST-028: Pantalla de correos sincronizados y adjuntos

Prioridad: Media. Dependencias: HIST-027, HIST-018.

## Descripción
Pantalla para consultar los correos sincronizados de una cuenta, ver el estado de sus adjuntos, descargarlos (incluida la re-descarga desde Gmail si fueron purgados) y lanzar una sincronización manual.

## Alcance
Incluido: listado de correos con filtros, detalle con adjuntos, descarga, sincronización manual, pruebas.
Excluido: configuración de cuentas (HIST-027), filtros (HIST-029), vista del contenido del correo.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. La ruta `/mantenimiento/correo/mensajes` es accesible desde la pantalla de cuenta y el menú para quienes tienen rol en `mailbox`, protegida por guarda.
3. Un selector de cuenta (entre las visibles) alimenta el listado de `GET /api/v1/mailbox/accounts/{id}/messages`, paginado, con remitente, asunto, fecha e indicador de adjuntos. Filtros por remitente, asunto y rango de fechas, reflejados en la URL. En móvil, tarjetas y filtros plegables.
4. Se muestra la fecha y el resultado de la última sincronización de la cuenta.
5. El detalle de un correo lista sus adjuntos con nombre, tipo, tamaño y estado (`NOT_DOWNLOADED`, `DOWNLOADED`, `PURGED`, `ERROR`) con etiqueta traducida.
6. La acción de descarga de un adjunto llama al endpoint correspondiente y entrega el fichero al navegador. Para `NOT_DOWNLOADED` o `PURGED` se muestra un indicador de progreso porque el backend lo recupera de Gmail; un fallo se comunica con un mensaje claro y la opción de reintentar.
7. Un `ADMIN` ve el botón "Sincronizar ahora" (`POST /api/v1/mailbox/accounts/{id}/sync`), con confirmación de que se ha lanzado y un modo de refrescar el listado; un `READER` no lo ve.
8. No se muestra el contenido del cuerpo del correo; solo metadatos y adjuntos.
9. Estados de carga, vacío y error con los componentes compartidos; un 404 lleva a la pantalla uniforme.
10. Pruebas unitarias de componentes y servicio; pruebas de Playwright en escritorio y móvil con la API simulada: filtros, paginación, descarga de un adjunto presente y de uno purgado, error de descarga y sincronización manual, con comprobación de accesibilidad.
11. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
