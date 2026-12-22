# HIST-004: Endurecimiento de contexto Docker y trazabilidad de evidencia E0-bis

Prioridad: Baja. Dependencias: HIST-002 aprobado.
Elemento de origen: HIST-002 — Hallazgos SEC-002, SEC-003 (`SECURITY-002.md`), VAL-006 (`VALIDATION-002.md`) y DEP-005, DEP-006 (`DEPLOYMENT-002.md`), registrados en `REVIEW-002.md`.

## Descripción
Reforzar la defensa en profundidad del contexto de build de Docker excluyendo ficheros `.env` y `*.env` en `backend/.dockerignore`, y estandarizar la captura de la evidencia `E0-bis` sobre los artefactos versionados declarando explícitamente el commit (`git rev-parse HEAD`).

## Alcance
Incluido: exclusión de `.env` y `*.env` en `backend/.dockerignore`, actualización del guion de verificación `E0-bis` en la documentación operativa y registro de `git rev-parse HEAD` sobre el `Dockerfile` versionado.
Excluido: cambios en `backend/src/**`, `backend/pom.xml`, selección de imágenes base o puertos de `docker-compose.yml`.

## Criterios de aceptación
1. `backend/.dockerignore` incluye reglas explícitas para excluir `.env` y `*.env`.
2. La evidencia `E0-bis` declara `git rev-parse HEAD` coincidente con el commit revisado y se ejecuta sin advertencias de sintaxis (`FromAsCasing`).
3. El escaneo `osv-scanner scan image` sobre la imagen runtime endurecida mantiene 0 vulnerabilidades críticas y 0 altas (`No issues found`).