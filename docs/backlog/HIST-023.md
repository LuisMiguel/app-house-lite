# HIST-023: Pantalla de módulos

Prioridad: Media. Dependencias: HIST-021, HIST-022, HIST-011.

## Descripción
Pantalla de mantenimiento para consultar el catálogo de módulos y editar su nombre, descripción y estado activo. El código es inmutable y los módulos no se crean ni se borran desde la aplicación.

## Alcance
Incluido: listado, detalle y edición de módulos, pruebas.
Excluido: alta y baja de módulos, asignación de roles (HIST-025).

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. La ruta `/mantenimiento/modulos` aparece en el menú "Mantenimiento" para quienes tienen rol en el módulo `modules`, y la guarda de ruta impide entrar sin él.
3. El listado se carga de `GET /api/v1/modules` y muestra código, nombre, descripción y estado. En pantallas estrechas se presenta como tarjetas.
4. Un usuario `READER` ve el detalle en solo lectura; un `ADMIN` ve el formulario de edición.
5. El formulario edita nombre, descripción y estado activo; el código se muestra bloqueado. Validaciones del formulario coherentes con las del backend y errores de campo del 400 mostrados junto al campo.
6. Antes de desactivar un módulo se pide confirmación, indicando que quedará oculto para todos los usuarios.
7. Tras guardar, el listado y el menú se actualizan sin recargar la página (el módulo desactivado desaparece del menú).
8. No existen botones de crear ni borrar módulos.
9. Los estados de carga, vacío y error usan los componentes compartidos; un 404 del backend lleva a la pantalla uniforme.
10. Pruebas unitarias de los componentes y el servicio de la feature; pruebas de Playwright en escritorio y móvil con la API simulada para `READER` y `ADMIN`, con comprobación de accesibilidad.
11. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
