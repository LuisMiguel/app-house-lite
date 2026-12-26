# REPORT-025

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-025 (Login con Google, sesión y guardas) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | _(pendiente de verify/review)_ |
| **Verificado (ver Gates)** | _(pendiente)_ |
| **Debes mirar tú** | _(pendiente)_ |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-025.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-025.md` · ADR: `docs/adr/ADR-026.md` · Rama: `feature/hist-025-login-sesion-guardas` · PR: #17 · Commit medido devops: 93b5646 · Iteraciones: dev 3, devops 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 12 | Operación | ✅ | Sin cambios en despliegue/dependencias/variables; `npm run build:prod` OK; 0 secretos en el diff | 93b5646 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-011 | Baja | `npm run build:prod` emite warning de presupuesto: bundle inicial `531.17 kB` supera el `maximumWarning` de `500 kB` en `frontend/angular.json:66` (exceso `31.17 kB`). El build termina con éxito (exit 0) y no supera `maximumError` de `1 MB`. Informativo. | Planificar revisión del presupuesto o reducción del bundle inicial en una tarea posterior; no bloquea G2. |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna.

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: #17, autor dev, revisor técnico pendiente.

## Operación (solo si aplica)

Aplica por ser Feature (FRAMEWORK §3), sin artefactos de despliegue nuevos según DESIGN-025. Etapa `devops` sobre la rama `feature/hist-025-login-sesion-guardas` frente a la base `origin/master` (merge-base `6ab888d`, HEAD `93b5646`).

### Comprobaciones ejecutadas

- **Ficheros de despliegue, dependencias y CI sin cambios:** `git diff 6ab888d..HEAD --stat -- docker-compose.yml backend/Dockerfile .env.example docker-compose*.yml '**/Dockerfile*' '**/.dockerignore' '.github' scripts backend/pom.xml backend/src/main/resources frontend/package.json frontend/package-lock.json` → sin salida (0 líneas, exit 0). `git diff 6ab888d..HEAD -- frontend/package.json frontend/angular.json` → sin salida (exit 0). El diff completo son 35 ficheros, todos bajo `frontend/` (código, tests, e2e, i18n, README) y `docs/` (DESIGN y ADR).
- **Sin variables de entorno nuevas:** `grep` de `process\.env|import\.meta\.env|environment\.` en `frontend/src` → 1 coincidencia preexistente (`frontend/src/app/app.config.ts:43`, `environment.production`); el diff no añade variables de entorno ni acceso a `process.env`.
- **Sin secretos en el diff:** `grep` de `(?i)(password|api[_-]?key|secret|bearer|private[_-]?key|client_secret|ghp_|sk-)` en `frontend/` → solo coincidencias en `frontend/README.md` (texto que declara ausencia de secretos, líneas 47, 227, 229) y en `frontend/package-lock.json` (paquete npm `@inquirer/password` y cadena `queue-microtask`). En el código fuente del diff no hay tokens ni credenciales; `frontend/e2e/auth.spec.ts:119` usa `const csrfToken = 'e2e-xsrf-token'` como valor de prueba simulado, no es un secreto. Sin `.env` leídos ni impresos.
- **Build de producción del frontend (informativo):** comando `time npm run build:prod` en `frontend/` (commit `93b5646`):
  - Resultado: exit 0, `Application bundle generation complete. [14.943 seconds] — 2026-12-26T23:27:03.465Z`
  - Tiempo real medido: `real 0m16.575s` (`user 0m12.871s`, `sys 0m2.050s`)
  - Bundle inicial: `Initial total 531.17 kB` (estimated transfer `133.33 kB`), formado por `chunk-LZE4RWSA.js 296.14 kB`, `main-GG5GA4DF.js 61.19 kB`, `chunk-BCZLAREE.js 56.61 kB`, `chunk-U736XXMM.js 44.14 kB`, `chunk-YEZXO7G6.js 36.23 kB`, `styles-GXJTSZNS.css 25.60 kB`, `chunk-DO7IZCPK.js 10.44 kB`, `chunk-J52D6L54.js 829 bytes`.
  - Chunks lazy destacados: `main-layout-component 150.70 kB`, `home-component 2.59 kB`, `login-component 2.50 kB`, `module-placeholder-component 1.20 kB`, `not-found-component 640 bytes`, `forbidden-component 633 bytes`.
  - Warning (informativo): `bundle initial exceeded maximum budget. Budget 500.00 kB was not met by 31.17 kB with a total of 531.17 kB.` → hallazgo DEP-011 (Baja).
  - Salida en `frontend/dist/app-house-lite-frontend`.
- **Arranque en `dind`/Docker:** no aplica. El diseño no crea ni modifica imágenes, Dockerfile, compose, health checks ni servicios; el repositorio no tiene imagen Docker de frontend, por lo que no hay `docker build`/`docker compose up --wait` que medir. No medido (n.a.) por ausencia de artefactos de despliegue según DESIGN-025.
- **Gate 6 (secretos, parte devops):** 0 secretos en el diff (evidencia anterior).
- **Gate 12:** ✅ versiones de imagen fijadas: no se añaden ni cambian imágenes/dependencias; no root/health checks/recuperación: no aplica (sin ficheros de despliegue); build de producción del frontend reproducible/compila correctamente (exit 0); sin secretos.

## Detalle de verificación (solo valores medidos)

_(pendiente de verify/review)_

## Historial

- it.1 (2026-12-26): devops añade sección Operación; gate 12 ✅; DEP-011 (Baja, warning de presupuesto de bundle).
