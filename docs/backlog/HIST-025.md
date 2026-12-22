# HIST-025: Pantalla de usuarios: aprobación y roles por módulo

Prioridad: Alta. Dependencias: HIST-021, HIST-022, HIST-024, HIST-013.

## Descripción
Pantalla de mantenimiento para administrar usuarios: ver los pendientes, aprobarlos asignando grupo y rol por módulo, rechazarlos, modificarlos, cambiar su grupo y sus roles, y deshabilitarlos o rehabilitarlos (fase 2 del alta).

## Alcance
Incluido: listado con filtros, detalle y edición, aprobación, rechazo, deshabilitar y rehabilitar, matriz de roles por módulo, indicador de pendientes, ajuste de backend del detalle de usuario, pruebas.
Excluido: avisos por correo (ya cubiertos en HIST-013), registro de accesos y auditoría (HIST-026).

## Cambio requerido en backend (ajuste de HIST-013)
La matriz de roles necesita conocer todos los módulos activos con el rol actual del usuario, y quien administra `users` no tiene por qué tener rol en `modules`, por lo que no puede leer el catálogo. Por eso `GET /api/v1/users/{id}` devuelve, además de los datos del usuario, la lista de módulos activos con su rol (`NO_ACCESS` cuando no hay fila). Para aprobar un usuario `PENDING`, el mismo endpoint ofrece esa lista con todos los roles en `NO_ACCESS`. Se amplían las pruebas y el contrato OpenAPI.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores; `mvn verify` en `backend/` sigue pasando con el ajuste.
2. La ruta `/mantenimiento/usuarios` aparece en el menú para quienes tienen rol en `users`, protegida por guarda.
3. El listado usa `GET /api/v1/users`, paginado, con filtros por estado y por grupo (selector con el árbol visible) y muestra email, nombre, grupo, estado y fecha de último acceso. En móvil se presenta como tarjetas. Por defecto se muestran primero los pendientes.
4. Si hay usuarios `PENDING` visibles para el administrador, el menú muestra un indicador con su número, que se actualiza al aprobar o rechazar.
5. El detalle permite editar nombre y apellidos y cambiar el grupo; el selector de grupo ofrece solo el subárbol del administrador.
6. Una matriz módulo × rol (`NO_ACCESS`, `READER`, `ADMIN`) edita el rol del usuario en cada módulo. Las opciones superiores al rol del propio administrador en ese módulo aparecen deshabilitadas, según `GET /api/v1/me/modules`.
7. "Aprobar" abre un diálogo que exige grupo y permite asignar roles; sin grupo el botón queda deshabilitado y el 400 del backend se muestra si llegara a producirse. Los módulos sin asignar quedan en `NO_ACCESS`.
8. "Rechazar", "Deshabilitar" y "Rehabilitar" piden confirmación y solo aparecen para los estados válidos (`PENDING`, `APPROVED` y `DISABLED` respectivamente); un 409 por transición no permitida se explica al usuario.
9. Un administrador no ve la acción de deshabilitarse ni puede reducirse el rol en `users`; los errores 409 de protección del último administrador se muestran con su causa.
10. Tras cada operación el listado, el indicador de pendientes y los datos del detalle se actualizan sin recargar. Un cambio sobre el propio usuario refresca su sesión y menú.
11. Un `READER` solo consulta; sin rol, la ruta no es accesible. Un usuario fuera del alcance (404) lleva a la pantalla uniforme.
12. Pruebas unitarias de componentes y servicio; pruebas de Playwright en escritorio y móvil con la API simulada: aprobación con y sin grupo, rechazo, transiciones inválidas, tope de roles, protección propia y último administrador, con comprobación de accesibilidad.
13. Cobertura >= 80% del código nuevo, frontend y backend. Todos los textos por i18n. Ningún secreto en código ni en configuración.
