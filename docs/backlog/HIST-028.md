# HIST-028: Pantalla de usuarios: aprobación y roles por módulo

Prioridad: Alta. Dependencias: HIST-014, HIST-024, HIST-025, HIST-027.

## Descripción
Pantalla de mantenimiento para administrar usuarios: ver los pendientes, aprobarlos asignando grupo y rol por módulo, rechazarlos, reabrir los rechazados, modificarlos, cambiar su grupo y roles, y deshabilitarlos o rehabilitarlos.

## Alcance
Incluido: listado con filtros, detalle y edición, aprobar, rechazar, reabrir, deshabilitar y rehabilitar, matriz de roles, indicador de pendientes, pruebas.
Excluido: avisos por correo (HIST-014), registro de accesos y auditoría (HIST-029).

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. `/mantenimiento/usuarios` aparece en el menú para quienes tienen rol en `users`, con guarda.
3. El listado usa `GET /api/v1/users`, paginado, con filtros por estado y grupo (selector con el árbol visible) y muestra email, nombre, grupo, estado y último acceso. Tarjetas en móvil. Por defecto, primero los pendientes.
4. El menú muestra un indicador con el número de pendientes (`GET /api/v1/users/pending-count`), que se actualiza al aprobar, rechazar o reabrir; se refresca al navegar y de forma periódica moderada, sin sondeo agresivo.
5. El detalle (`GET /api/v1/users/{id}`) permite editar nombre y apellidos y cambiar el grupo (selector solo con el subárbol del administrador), enviando `version`.
6. Una matriz módulo × rol (`NO_ACCESS`, `READER`, `ADMIN`) edita el rol en cada módulo usando la lista `modules` del detalle. Las opciones superiores al rol del administrador en ese módulo aparecen deshabilitadas según `me/modules`, tratando un módulo ausente como `NO_ACCESS` (no puede conceder nada en él). `ROLE_EXCEEDS_OWN` se explica igualmente.
7. "Aprobar" abre un diálogo que exige grupo y permite asignar roles; sin grupo el botón queda deshabilitado y el 400 se muestra si llegara a producirse. Lo no asignado queda en `NO_ACCESS`.
8. "Rechazar", "Reabrir", "Deshabilitar" y "Rehabilitar" piden confirmación y solo aparecen para los estados válidos (`PENDING`; `REJECTED`; `APPROVED`; `DISABLED`). La confirmación de "Reabrir" explica que el usuario vuelve a pendiente, sin grupo ni roles. `INVALID_STATE_TRANSITION` se explica.
9. Un administrador no ve la acción de deshabilitarse ni puede reducirse el rol en `users`; `SELF_DISABLE_FORBIDDEN`, `SELF_ROLE_REDUCTION_FORBIDDEN` y `LAST_ADMIN_PROTECTED` se muestran con su causa.
10. Tras cada operación, listado, indicador y detalle se actualizan sin recargar. Un cambio sobre el propio usuario recarga `AccessService` y el menú.
11. `OPTIMISTIC_LOCK_CONFLICT` ofrece recargar el detalle.
12. `READER` solo consulta; sin rol, la ruta no es accesible; un usuario fuera de alcance (404) lleva a la pantalla uniforme.
13. Pruebas unitarias; pruebas de Playwright en escritorio y móvil con la API simulada: aprobación con y sin grupo, rechazo, reapertura, transiciones inválidas, tope de roles, protección propia y del último administrador, conflicto de versión, con accesibilidad.
14. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
