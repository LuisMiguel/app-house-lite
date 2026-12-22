# HIST-026: Pantalla de módulos

Prioridad: Media. Dependencias: HIST-012, HIST-024, HIST-025.

## Descripción
Pantalla de mantenimiento para consultar el catálogo de módulos y editar su nombre, descripción y estado activo. El código es inmutable; los módulos no se crean ni se borran.

## Alcance
Incluido: listado, detalle y edición, pruebas.
Excluido: alta y baja de módulos, asignación de roles (HIST-028).

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. `/mantenimiento/modulos` aparece en el menú para quienes tienen rol en `modules`, con guarda de ruta.
3. El listado usa `GET /api/v1/modules` y muestra código, nombre, descripción y estado; tarjetas en pantallas estrechas.
4. `READER` ve el detalle en solo lectura; `ADMIN` ve el formulario de edición.
5. El formulario edita nombre, descripción y estado activo, enviando la `version`; el código se muestra bloqueado. Errores de campo del 400 junto al campo.
6. Los módulos del sistema (`users`, `groups`, `modules`, `access-logs`) muestran el interruptor de estado deshabilitado con su explicación; un 409 `SYSTEM_MODULE_PROTECTED` se traduce igualmente.
7. Antes de desactivar un módulo de negocio se pide confirmación indicando que quedará oculto para todos los usuarios.
8. Tras guardar, el listado y el menú se actualizan sin recargar (el desactivado desaparece del menú). Un `OPTIMISTIC_LOCK_CONFLICT` ofrece recargar los datos sin perder lo escrito.
9. No existen botones de crear ni borrar.
10. Estados de carga, vacío y error con los componentes compartidos; un 404 lleva a la pantalla uniforme.
11. Pruebas unitarias; pruebas de Playwright en escritorio y móvil con la API simulada para `READER` y `ADMIN`, con accesibilidad.
12. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
