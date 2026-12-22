# HIST-029: Pantallas de registro de accesos y auditoría

Prioridad: Media. Dependencias: HIST-016, HIST-024, HIST-025.

## Descripción
Pantalla de mantenimiento para consultar el registro de accesos y el de auditoría, con filtros y paginación.

## Alcance
Incluido: consulta paginada y filtrada de `access_log` y `audit_log`, detalle de cambios, pruebas.
Excluido: exportación, alertas y gráficos.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. `/mantenimiento/registros` aparece en el menú para quienes tienen rol en `access-logs`, con guarda, con pestañas "Accesos" y "Auditoría".
3. "Accesos" usa `GET /api/v1/access-logs` y muestra fecha y hora, email, tipo de evento (etiqueta traducida), IP y user agent, por fecha descendente.
4. "Auditoría" usa `GET /api/v1/audit-logs` y muestra fecha y hora, actor, acción (etiqueta traducida, incluidas las de correo: cuentas, filtros, ejecuciones, descargas), entidad afectada y su id. Un código de acción desconocido se muestra tal cual con un estilo neutro.
5. El detalle de cada entrada de auditoría presenta los valores anterior y nuevo (JSON) legibles, resaltando los campos que cambian; no se muestra nada que el backend no devuelva.
6. Filtros por `userId`, tipo o acción (`type`, `action`) y rango (`from`, `to`), reflejados en la URL para recargar o compartir.
7. Paginación en servidor con tamaño configurable. En móvil, tarjetas y filtros plegables.
8. Las fechas se muestran en la zona horaria y formato del idioma activo.
9. Ambas pestañas son de solo lectura.
10. Estados de carga, vacío y error con los componentes compartidos; un 404 lleva a la pantalla uniforme.
11. Pruebas unitarias; pruebas de Playwright en escritorio y móvil con la API simulada: filtros, paginación, detalle de auditoría y acceso sin rol, con accesibilidad.
12. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
