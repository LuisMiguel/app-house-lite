# HIST-029: Pantalla de filtros de correo y procesadores

Prioridad: Alta. Dependencias: HIST-027, HIST-019.

## Descripción
Pantalla de mantenimiento para crear y gestionar filtros de correo: nombre, criterios de selección, cuenta, procesador asignado y periodicidad, con vista previa de los correos que coinciden antes de activarlos.

## Alcance
Incluido: listado, alta, edición, activación y desactivación, borrado, selección de procesador, vista previa de coincidencias, pruebas.
Excluido: estado de ejecuciones y reprocesos (HIST-030).

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. La ruta `/mantenimiento/filtros` aparece en el menú para quienes tienen rol en `mail-filters`, protegida por guarda.
3. El listado usa `GET /api/v1/mail-filters` y muestra nombre, cuenta, grupo, procesador, periodicidad y estado activo, con un interruptor para activar o desactivar (`ADMIN`). En móvil se presenta como tarjetas.
4. El formulario de alta y edición incluye nombre, descripción, cuenta (selector con las cuentas visibles; el grupo del filtro es el de su cuenta y se muestra de forma informativa), criterios, procesador y periodicidad.
5. Los criterios admiten remitente (igual o contiene), asunto (igual, contiene o expresión regular), con adjunto, nombre o tipo de adjunto y fecha desde. Se exige al menos uno. Una expresión regular inválida se detecta antes de enviar y también se admite el 400 del backend.
6. El selector de procesador se carga de `GET /api/v1/mail-filters/processors`; si el procesador de un filtro existente ya no está en el catálogo, se muestra una advertencia.
7. La periodicidad se elige con un control comprensible (cada N minutos, horas o días) dentro del mínimo permitido por el backend.
8. "Vista previa" llama a `GET /api/v1/mail-filters/{id}/matches` y muestra, paginados, los correos que coinciden con los criterios actuales, antes de activar el filtro. Para un filtro aún no guardado, el formulario guía a guardar primero.
9. Un 409 por nombre duplicado o por incoherencia de cuenta y grupo se muestra con un mensaje claro. Dos filtros con criterios idénticos y distinto nombre son válidos y no generan aviso de error.
10. Eliminar pide confirmación y explica, según el caso, si el filtro se desactiva y conserva su histórico.
11. `READER` consulta; `ADMIN` modifica; un filtro fuera de alcance (404) lleva a la pantalla uniforme.
12. Pruebas unitarias de componentes y servicio; pruebas de Playwright en escritorio y móvil con la API simulada: alta, validaciones, expresión regular inválida, vista previa, activar y desactivar, duplicado y roles, con comprobación de accesibilidad.
13. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
