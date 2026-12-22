# HIST-026: Pantallas de registro de accesos y auditoría

Prioridad: Media. Dependencias: HIST-021, HIST-022, HIST-015.

## Descripción
Pantalla de mantenimiento para consultar el registro de accesos y el registro de auditoría de cambios administrativos, con filtros y paginación.

## Alcance
Incluido: consulta paginada y filtrada de `access_log` y `audit_log`, detalle de cambios, pruebas.
Excluido: exportación, alertas y gráficos.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. La ruta `/mantenimiento/registros` aparece en el menú para quienes tienen rol en `access-logs`, protegida por guarda, con dos pestañas: "Accesos" y "Auditoría".
3. "Accesos" usa `GET /api/v1/access-logs` y muestra fecha y hora, email, tipo de evento, IP y user agent, ordenado por fecha descendente. Cada tipo de evento se muestra con una etiqueta traducida.
4. "Auditoría" usa `GET /api/v1/audit-logs` y muestra fecha y hora, actor, acción, entidad afectada y su id.
5. Un detalle de cada entrada de auditoría presenta los valores anterior y nuevo (JSON) de forma legible, resaltando los campos que cambian; no se muestra nada que no devuelva el backend.
6. Filtros por usuario (según el parámetro del contrato OpenAPI), tipo de evento o de acción y rango de fechas. Los filtros se reflejan en la URL, de modo que la vista se puede recargar o compartir.
7. Paginación en servidor, con tamaño de página configurable. En móvil las filas se presentan como tarjetas y los filtros se pliegan en un panel.
8. Las fechas se muestran en la zona horaria y el formato del idioma activo.
9. Ambas pestañas son de solo lectura; no hay acciones de modificar ni borrar.
10. Los estados de carga, vacío y error usan los componentes compartidos; un 404 lleva a la pantalla uniforme.
11. Pruebas unitarias de componentes y servicio; pruebas de Playwright en escritorio y móvil con la API simulada: filtros, paginación, detalle de auditoría y acceso sin rol, con comprobación de accesibilidad.
12. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
