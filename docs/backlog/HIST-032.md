# HIST-032: Pantalla de filtros de correo y procesadores

Prioridad: Alta. Dependencias: HIST-021, HIST-030.

## Descripción
Pantalla de mantenimiento para crear y gestionar filtros: nombre, criterios, cuenta, procesador y periodicidad, con vista previa de los correos que coinciden antes de activarlos.

## Alcance
Incluido: listado, alta, edición, activación y desactivación, borrado, selección de procesador, vista previa, pruebas.
Excluido: ejecuciones y reprocesos (HIST-033).

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. `/mantenimiento/filtros` aparece en el menú para quienes tienen rol en `mail-filters`, con guarda.
3. El listado usa `GET /api/v1/mail-filters` (paginado, con filtros por cuenta y estado) y muestra nombre, cuenta, grupo, procesador, periodicidad y estado, con interruptor activar o desactivar (`ADMIN`). Tarjetas en móvil.
4. El formulario incluye nombre, descripción, cuenta (selector de las visibles; el grupo es el de la cuenta y se muestra solo como información), criterios, procesador y periodicidad, y envía `version` al editar. Un filtro nuevo se crea inactivo y así se indica.
5. Criterios: remitente (igual o contiene), asunto (igual, contiene o expresión regular), con adjunto, nombre o tipo de adjunto y fecha desde; al menos uno. Una regex inválida o demasiado larga se detecta antes de enviar; `INVALID_REGEX` del backend se muestra en el campo.
6. El selector de procesador se carga de `GET /processors`; si el de un filtro existente ya no está en el catálogo, se advierte (`PROCESSOR_NOT_FOUND`).
7. La periodicidad se elige con un control comprensible (cada N minutos, horas o días) dentro del mínimo permitido; `INVALID_PERIODICITY` se muestra.
8. "Vista previa" llama a `GET /{id}/matches` y muestra, paginados, los correos coincidentes; está disponible para filtros guardados, activos o no. Para uno sin guardar, el formulario guía a guardar primero (queda inactivo).
9. `MAIL_FILTER_NAME_DUPLICATED` se muestra con mensaje claro (el nombre es único por cuenta). Dos filtros con criterios idénticos y distinto nombre son válidos y no generan error.
10. Eliminar pide confirmación y explica: sin histórico se borra; con histórico se desactiva y se conserva el histórico, dejando libre el nombre. El texto se adapta a lo que indique el resumen del filtro.
11. `READER` consulta; `ADMIN` modifica; filtro fuera de alcance (404) lleva a la pantalla uniforme. Desde cada filtro hay enlace a sus ejecuciones (HIST-033).
12. `OPTIMISTIC_LOCK_CONFLICT` ofrece recargar el filtro.
13. Pruebas unitarias; pruebas de Playwright en escritorio y móvil con la API simulada: alta, validaciones, regex inválida, vista previa, activar y desactivar, duplicado, borrado con y sin histórico y roles, con accesibilidad.
14. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
