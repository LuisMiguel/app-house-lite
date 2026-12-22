# HIST-027: Pantalla de grupos jerárquicos

Prioridad: Alta. Dependencias: HIST-013, HIST-024, HIST-025.

## Descripción
Pantalla de mantenimiento para ver y gestionar el árbol de grupos visible: crear, editar, mover y eliminar grupos, y consultar los usuarios de cada uno.

## Alcance
Incluido: árbol, detalle, alta, edición, movimiento, borrado, usuarios de un grupo, pruebas.
Excluido: gestión de usuarios (HIST-028), arrastrar y soltar.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. `/mantenimiento/grupos` aparece en el menú para quienes tienen rol en `groups`, con guarda.
3. El árbol se carga de `GET /api/v1/groups/tree` y se muestra con `mat-tree`, expandible, con teclado y lector de pantalla. En móvil el árbol ocupa la pantalla y el detalle se abre en una vista aparte con botón para volver. Si el árbol es grande, los nodos hijos se cargan al expandir cuando el backend lo permita; en otro caso se muestra completo.
4. Al seleccionar un grupo se muestra su detalle (nombre, descripción, fecha de creación, padre) y la lista paginada de sus usuarios (`GET /api/v1/groups/{id}/users`).
5. `ADMIN` crea un hijo del seleccionado, lo edita (con `version`), lo mueve (`PUT /{id}/parent`) y lo elimina; `READER` solo consulta.
6. Mover abre un diálogo con el árbol de destinos; el propio grupo y sus descendientes aparecen deshabilitados; el backend es la validación definitiva (`GROUP_CYCLE`, `GROUP_MOVE_OUT_OF_SCOPE`).
7. El nombre es obligatorio. Los 400 se muestran en el campo y `GROUP_NAME_DUPLICATED` con un mensaje claro.
8. Eliminar pide confirmación; `GROUP_HAS_CHILDREN`, `GROUP_HAS_USERS` y `GROUP_ROOT_PROTECTED` se explican con su causa. El grupo raíz no ofrece eliminar ni mover.
9. Tras cada operación el árbol se actualiza sin recargar, manteniendo selección y nodos expandidos. `OPTIMISTIC_LOCK_CONFLICT` ofrece recargar.
10. Un grupo fuera de alcance (404) lleva a la pantalla uniforme.
11. Pruebas unitarias; pruebas de Playwright en escritorio y móvil con la API simulada y un árbol de tres niveles: alta, edición, mover, ciclo rechazado, borrado rechazado, conflicto de versión y roles, con accesibilidad.
12. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
