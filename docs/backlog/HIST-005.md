# HIST-005: Completitud y observabilidad de evidencias de despliegue (E1) y consumo de recursos

Prioridad: Media. Dependencias: HIST-002 aprobado.
Elemento de origen: HIST-002 — Hallazgos DEP-001, DEP-003, DEP-004, DEP-007, DEP-008 (`DEPLOYMENT-002.md`) y VAL-007, VAL-009, VAL-011 (`VALIDATION-002.md`), registrados en `REVIEW-002.md`.

## Descripción
Completar las mediciones operativas de `E1-HIST-002.md` registrando las versiones exactas del motor Docker y Docker Compose, el `RepoDigest`/`Id` de la imagen final, el consumo real de CPU/memoria (`docker stats --no-stream` y `.State.OOMKilled`), la delimitación limpia por commit de cada ejecución y el volcado inmediato del log de sondas `.State.Health` tras alcanzar el estado `healthy`.

## Alcance
Incluido: actualización del guion de captura `E1` en `docs/design/DESIGN-002.md` / `docs/operations/despliegue.md` y registro de una ejecución limpia en `docs/evidence/E1-HIST-002.md`.
Excluido: cambios en el código Java del backend, cambio de límites actuales (`mem_limit: 512m`, `pids_limit: 256`) salvo que la medición demuestre insuficiencia.

## Criterios de aceptación
1. El bloque de evidencia E1 declara `docker version`, `docker compose version` y un único `git rev-parse HEAD` sin restos de ejecuciones anteriores.
2. Se registran `Id` y `RepoDigests` de la imagen final desplegada junto con su tamaño exacto en bytes.
3. El volcado de `docker inspect --format "{{json .State.Health}}"` se captura inmediatamente tras el sondeo `healthy` dentro de un bloque de código con encabezado, acreditando la transición de sondas.
4. Se registra `docker stats --no-stream` y `.State.OOMKilled` confirmando que `mem_limit: 512m` y `pids_limit: 256` son suficientes en arranque y bajo petición.