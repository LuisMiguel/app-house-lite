# HIST-024: Pantalla de grupos jerárquicos

Prioridad: Alta. Dependencias: HIST-021, HIST-022, HIST-012.

## Descripción
Pantalla de mantenimiento para ver y gestionar el árbol de grupos visible para el usuario: crear, editar, mover y eliminar grupos, y consultar los usuarios de cada uno.

## Alcance
Incluido: árbol de grupos, detalle, alta, edición, movimiento, borrado, listado de usuarios de un grupo, pruebas.
Excluido: gestión de usuarios (HIST-025), arrastrar y soltar.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. La ruta `/mantenimiento/grupos` aparece en el menú para quienes tienen rol en `groups`, protegida por guarda.
3. El árbol se carga de `GET /api/v1/groups/tree` y se muestra con `mat-tree`, expandible y contraíble, con teclado y lector de pantalla. En móvil, el árbol ocupa la pantalla y el detalle se abre en una vista aparte con botón para volver.
4. Al seleccionar un grupo se muestra su detalle (nombre, descripción, fecha de creación, grupo padre) y la lista paginada de sus usuarios (`GET /api/v1/groups/{id}/users`).
5. Un `ADMIN` puede crear un grupo hijo del seleccionado, editarlo, moverlo y eliminarlo; un `READER` solo consulta y no ve esas acciones.
6. Mover un grupo abre un diálogo con el árbol de destinos posibles; el propio grupo y sus descendientes aparecen deshabilitados, y el backend sigue siendo la validación definitiva.
7. El nombre es obligatorio. Los 400 se muestran en el campo y un 409 por nombre duplicado entre hermanos se muestra con un mensaje claro.
8. Eliminar pide confirmación. Los 409 por tener hijos o usuarios se explican al usuario con su causa. El grupo raíz no ofrece la acción de eliminar ni la de mover.
9. Tras cada operación el árbol se actualiza sin recargar y mantiene la selección y los nodos expandidos.
10. Un grupo fuera del alcance (404) lleva a la pantalla uniforme.
11. Pruebas unitarias de componentes y servicio; pruebas de Playwright en escritorio y móvil con la API simulada y un árbol de tres niveles: alta, edición, mover, ciclo rechazado, borrado rechazado y roles `READER` y `ADMIN`, con comprobación de accesibilidad.
12. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
