# HIST-006: Sincronización de metadatos de PR y normalización de estándar de commits

Prioridad: Baja. Dependencias: HIST-002 aprobado.
Elemento de origen: HIST-002 — Hallazgos VAL-004 (`VALIDATION-002.md`), REV-001 y REV-002 (`REVIEW-002.md`).

## Descripción
Sincronizar las referencias de Pull Request en los artefactos de diseño, ADR y documentación operativa de `HIST-002` (sustituyendo estados «Pendiente» / «No existe PR» y normalizando el nombre de rama en minúsculas), y asegurar el cumplimiento estricto del formato `tipo: descripción` (sin scope) en futuros commits del repositorio.

## Alcance
Incluido: actualización de metadatos de PR en `docs/design/DESIGN-002.md`, `docs/adr/ADR-002.md`, `docs/adr/ADR-003.md`, `docs/adr/ADR-004.md` y `docs/operations/despliegue.md`.
Excluido: reescritura de historial Git ya publicado en `master` (`VAL-004` se aplica de forma prospectiva sin `rebase` ni `force-push`), cambios funcionales o de despliegue.

## Criterios de aceptación
1. `DESIGN-002.md`, `ADR-002.md`, `ADR-003.md`, `ADR-004.md` y `docs/operations/despliegue.md` referencian explícitamente la PR `#2` y el nombre exacto de rama `feature/HIST-002-deployment`.
2. Todos los commits nuevos generados en esta historia cumplen el formato `tipo: descripción` sin scope ni excepciones.
3. No se altera ninguna decisión técnica aprobada en `DESIGN-002` ni en los ADR vigentes.