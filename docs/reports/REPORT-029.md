# REPORT-029

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-029 (pantalla de registros de accesos y auditoría) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Rechazado → vuelve a: — (pendiente humano: abrir PR y revisión técnica) · Evidencia, diseño, código, tests y gates 1–8 y 11 correctos; gate 13 incompleto porque no hay PR abierta ni revisor técnico distinto del autor; único hallazgo abierto VAL-025 (Media, no bloqueante). |
| **Verificado (ver Gates)** | 9 de 10 gates aplicables cumplidos (1–8 y 11 ✅; 9, 10 y 12 no aplican; 13 incompleto por ausencia de PR) · hallazgos abiertos: C/A/M/B = 0/0/1/0 (VAL-025) |
| **Debes mirar tú** | 1) Autorizar el push y la apertura de la PR y designar un revisor técnico distinto del autor (git.md; sin PR no hay gestión de PR ni revisor). 2) Decidir sobre VAL-025 (Media): 2 issues nuevos `typescript:S2871` (`audit-diff.ts:31,78`, `.sort()` sin comparador) con acción planificada o devolver a `dev`. 3) Visibilidad: el Quality Gate de SonarQube queda en ERROR por `new_violations=4` (2 `S2871` nuevos + 2 `S2699` preexistentes fuera del diff). 4) Confirmar la aceptación de los riesgos del DESIGN RSK-187…RSK-192 con sus mitigaciones (evidenciadas en verify); no hay excepciones `EXC-n` que aprobar. |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen `docs/backlog/HIST-029.md` · Loop Feature · DESIGN `docs/design/DESIGN-029.md` · PR: sin PR abierta (`gh pr view` → `no pull requests found for branch "feature/029-registros"`) / rama `feature/029-registros` · Commit verificado `1295868` · Iteraciones (dev 3 tandas, devops 1, verify 1, review 1)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `npm run verify` → `eslint .` + `ng build --configuration production`: 0 errores (warning de presupuesto inicial 500 kB / 561.37 kB preexistente, `VAL-024`). | 1295868 |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | `npm run verify` → `ng test --configuration ci` (Vitest): 62 ficheros, 468/468 tests, 0 fallidos. `npm run e2e`: 89 pasados, 1 omitido (`logs.spec.ts:866`, solo móvil en escritorio), 0 fallidos; `e2e/logs.spec.ts`: 17 pasados, 1 omitido. | 1295868 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | Vitest `app/features/logs`: 98.68 % stmts / 97.03 % branches / 98.87 % funcs / 98.53 % lines. SonarQube new code: 96.2 % coverage (líneas 97.5 %, ramas 94.0 %). Global Vitest (informativa): 98.01 % stmts / 98.05 % lines. | 1295868 |
| 4 | Duplicación | ✅ | SonarQube (análisis de `1295868`): `new_duplicated_lines_density` 0.10836 % (≤5 %); global 0.3 %. Quality Gate en ERROR por `new_violations=4` (2 nuevos en `audit-diff.ts` → `VAL-025`; 2 preexistentes fuera del diff); la duplicación cumple. | 1295868 |
| 5 | Criterios de aceptación | ✅ | CA1–CA12 con evidencia ejecutada/código: ver Detalle de verificación. | 1295868 |
| 6 | Secretos | ✅ | `secret-scan.py --base origin/master`: 0 `.env` versionados, 0 secretos confirmados, 0 a revisar, 0 lint en líneas añadidas; `grep` de patrones de credenciales en `features/logs` y `e2e/logs.spec.ts`: 0; Sonar security hotspots: 0 (nuevos 0). | 1295868 |
| 7 | Vulnerabilidades críticas | ✅ | OSV `scripts/osv-check.py /tmp/029/deps.txt`: control log4j-core:2.14.1 → 8 avisos; 179 coordenadas Maven → 0 vulnerabilidades. `npm audit`: 36 (24 moderate, 12 high), 0 critical; `npm audit --omit=dev`: 3 moderate, 0 high/critical. Manifiestos sin cambios. | 1295868 |
| 8 | Seguridad de código | ✅ | Validación URL/formulario (`logs-query.ts:59-133`, `logs-filters.component.ts:52-87`); errores centralizados (`logs-page.component.ts:714-725`, interceptor; 403→`/forbidden` y 404→`/not-found` en `e2e/logs.spec.ts:914,941`); solo `GET` sin CSRF (`logs-api.service.ts:32-64`); sin `innerHTML`/`console.`/`localStorage`/`HttpClient` ni `any` en código nuevo de producción; sin datos sensibles en logs/endpoints; pantallas de solo lectura. | 1295868 |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature. | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature. | — |
| 11 | Documentación | ✅ | `frontend/README.md` (+111 −14): sección «Pantalla de registros de accesos y auditoría» (`:285-358`) con ruta/menú/guarda, componentes, filtros y URL, fechas/zona, paginación, detalle, solo lectura, i18n y pruebas/e2e; sin cambios de API → `backend/README.md` y `docs/api` sin diff. | 1295868 |
| 12 | Operación | n.a. (sin cambios de despliegue) | No aplica gate 12: el cambio no toca config, Docker, CI, scripts, dependencias ni variables de entorno. Evidencia en **Operación**: diff vacío en `docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`, `.env.example`, `package.json`/`package-lock.json`, configs de frontend y `.github`; 30 ficheros cambiados solo en `frontend/` y `docs/design/DESIGN-029.md`; 0 secretos y 0 variables de entorno nuevas (`secret-scan.py --base origin/master`); `npm ci` + dos `npm run build:prod` (con `npx ng cache clean` entre ambos) reproducibles bit a bit (73 ficheros, hash agregado SHA-256 idéntico `6512c997059597d778a45141e1cb361e412e997d1581cacef08d6b780dd5ea3e`, 1 226 905 bytes); bundle inicial 561.37 kB y chunk lazy `logs-page-component` 86.69 kB (informativo; warning de presupuesto 500 kB preexistente, máximo de error 1 MB); sin `dind`, servicios ni imágenes nuevos | 1295868 |
| 13 | Trazabilidad | ❌ (incompleto: sin PR) | Cadena interna completa: `docs/backlog/HIST-029.md` (CA1–CA12) → `docs/design/DESIGN-029.md` (G1 aprobado 2026-12-27; sin ADR nuevo; reutiliza ADR-025/026) → 11 commits en la rama: 10 con `(HIST-029)` y `6e75aed` «docs: add DESIGN-029» (trazable a HIST-029 vía DESIGN) → `frontend/src/app/features/logs/*`, `app.routes.ts`, `menu-config.ts`, `public/i18n/{es,en}/logs.json`, `menu.json`, `feature-transloco-loader.ts`, `transloco-testing.ts`, `e2e/logs.spec.ts` y specs → `docs/reports/REPORT-029.md`. **Falta el último eslabón: no hay PR abierta** (`gh pr view` → `no pull requests found for branch "feature/029-registros"`; `git status -sb` sin upstream), por lo que no hay autor/revisores de PR ni revisor técnico distinto del autor designado. | 1295868 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Sin hallazgos `DEP-` en `devops` (sin artefactos de despliegue, dependencias ni variables de entorno nuevos; gate 12 no aplica). Informativo para `verify` (gate 7): `npm ci` informa `36 vulnerabilities (24 moderate, 12 high)` en dependencias transitivas/build, 0 críticas; `package-lock.json` no cambia. Informativo: warning de presupuesto de `build:prod` (`Initial total 561.37 kB` > 500 kB, máximo de error 1 MB), preexistente y ya registrado en `VAL-024`. | — |
| VAL-025 | Media | SonarQube: 2 issues nuevos `typescript:S2871` (regla BUG/CRITICAL, impact RELIABILITY HIGH) en `frontend/src/app/features/logs/audit-diff.ts:31` y `:78`: `Array.prototype.sort()` sin función de comparación. El Quality Gate de Sonar queda en ERROR por `new_violations` (estos 2 + 2 `typescript:S2699` preexistentes fuera del diff en `pending-users.service.spec.ts:185` y `csrf.interceptor.spec.ts:69`). Impacto real limitado: ordena claves `string` de forma determinista en canonicalización y presentación; funcionalidad y tests no afectados. | Añadir comparador explícito en `audit-diff.ts:31` y `:78` (p. ej. `(a, b) => a.localeCompare(b)` o comparación por unidades de código) en la próxima iteración de `dev`; no bloquea el gate 4 (duplicación ≤5 %). |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-187 | Catálogo de acciones/entidades y traducciones del frontend desincronizado con nuevas acciones de backend | Media | Mitigada: `translation-catalog.spec.ts` lee `docs/api/audit-actions.md` y exige los 26 códigos en `AUDIT_ACTIONS` y traducidos en `es`/`en` (`:51,177-195`); códigos desconocidos se muestran tal cual con estilo neutro; README documenta el alta. Evidencia verify: catálogo y traducciones OK. | G1 2026-12-27 |
| RSK-188 | Semántica de `datetime-local`↔ISO y límites de minuto/zona horaria | Media | Mitigada: semántica documentada (`from` inicio de minuto `:00.000`, `to` final `:59.999`, zona del navegador; URL en ISO UTC); funciones puras `logs-query.ts:207-258` con pruebas de ida y vuelta (`logs-query.spec.ts`); visualización con `LocalizedDatePipe`. | G1 2026-12-27 |
| RSK-189 | Respuestas antiguas pisando la actual con cambios rápidos de filtro/pestaña/página | Media | Mitigada: URL como única fuente de verdad y contador de generación (`logs-page.component.ts:585,653,705,715`); pruebas con respuestas fuera de orden (`logs-page.component.spec.ts`). | G1 2026-12-27 |
| RSK-190 | Desbordes o ilegibilidad de IP, user agent o JSON largos a 360 px | Media | Mitigada: tarjetas en móvil, `overflow-wrap: anywhere`, `<pre>` con scroll propio y contenido enfocable (`audit-detail-dialog.component.ts:25`); e2e de 360 px y axe sin violaciones graves/críticas (`e2e/logs.spec.ts`). | G1 2026-12-27 |
| RSK-191 | Playwright/Chromium no disponible en el contenedor | Media | Resuelta: `npm run e2e` ejecutado en verify (89 pasados, 1 omitido, 0 fallidos; `e2e/logs.spec.ts` 17/1). | G1 2026-12-27 |
| RSK-192 | Cambio de ruta del menú y retirada del placeholder `/access-logs` | Baja | Mitigada: `MENU_CONFIG`, `app.routes.ts:105-110`, `menu.service.spec.ts`, `app.routes.spec.ts`, `transloco-testing.ts`, `menu.json` y README actualizados; wildcard `**` → `/not-found` (`app.routes.ts:128`). | G1 2026-12-27 |

Excepciones (`EXC-n`) pendientes de aprobar en G2: ninguna (no se registra ninguna excepción a estándar).

## Desviaciones respecto al DESIGN

Ninguna: la implementación y las pruebas cubren CA1–CA12 y las tareas 1–9 del plan; sin cambios de API, backend, dependencias ni despliegue.

## Trazabilidad y PR

- **Origen:** `docs/backlog/HIST-029.md` (CA1–CA12); Definition of Ready comprobada en `DESIGN-029` §Análisis.
- **Diseño:** `docs/design/DESIGN-029.md` (G1 aprobado 2026-12-27); sin ADR nuevo (reutiliza ADR-025 y ADR-026); sin desviaciones registradas.
- **Código:** commits `09db672` (`logs-query`/`audit-catalog`/`audit-diff`), `288eaba` (`logs-api.service`), `d895856` (i18n `logs.json` + loader + pruebas de catálogo), `47e31cb` (diálogo de detalle), `0212c8c` (filtros), `e3574e0` (página), `2c72eaf` (ruta/menú), `2c6b0cb` (accesibilidad del diálogo), `4b89093` (e2e), `1295868` (README). Todo bajo `frontend/src/app/features/logs/`, `app.routes.ts`, `menu-config.ts`, `public/i18n/{es,en}/logs.json`, `menu.json`, `feature-transloco-loader.ts`, `transloco-testing.ts` y `frontend/README.md`; `git diff --name-only 7d9526b..HEAD` confirma que no se tocan backend, OpenAPI, dependencias ni despliegue.
- **Tests:** `logs-query.spec.ts`, `audit-catalog.spec.ts`, `audit-diff.spec.ts`, `logs-api.service.spec.ts`, `logs-filters.component.spec.ts`, `logs-page.component.spec.ts`, `audit-detail-dialog.component.spec.ts`, `app.routes.spec.ts`, `menu.service.spec.ts`, `translation-catalog.spec.ts` y `e2e/logs.spec.ts`; evidencia de ejecución en Gates §2/§3 (468/468 unitarias, 89/1 e2e; cobertura `features/logs` 98.53 % líneas y Sonar new code 96.2 %).
- **REPORT:** `docs/reports/REPORT-029.md` (en árbol de trabajo, sin commitear; historial it.1 devops, it.2 verify, it.3 review).
- **PR:** **no existe PR abierta**. `gh pr view` responde `no pull requests found for branch "feature/029-registros"` (`gh` sí responde en este entorno; no es un fallo de herramienta) y `git status -sb` no muestra upstream para `feature/029-registros`; no se consultó el remoto (`git remote -v` y `git ls-remote` fueron denegados por permisos de la shell). Por tanto no hay número, autor ni revisores de PR, y **no consta revisor técnico distinto del autor** (requisito de `git.md` y FRAMEWORK §6). La apertura de PR/push requiere confirmación de la persona (AGENTS.md).
- **Formato de commits:** 11/11 cumplen `tipo: descripción` en inglés; 10 citan `(HIST-029)` y `6e75aed` cita `DESIGN-029` (documentado en el asunto; sin impacto en trazabilidad porque el DESIGN enlaza con HIST-029).
- **Conclusión de trazabilidad:** cadena interna origen → DESIGN → código → tests → REPORT completa y verificada por lectura; el eslabón PR está ausente, por lo que el gate 13 queda incompleto.

## Operación (solo si aplica)

No aplica gate 12 por no cambiar config, Docker, scripts, dependencias ni variables de entorno (DESIGN-029, tarea 10). Aun así se ejecuta `devops` por ser Feature y se miden ausencia de cambios de despliegue, secretos/variables nuevas y reproducibilidad del build frontend. Sin uso de `dind` (`DOCKER_HOST` sin cambios); no se lanzó ningún contenedor, imagen ni servicio nuevo.

### Entorno y alcance

- Rama `feature/029-registros`, HEAD `1295868`, base `origin/master` (merge-base `7d9526b`); `python3 scripts/repo-state.py` → 11 commits por delante, 30 ficheros cambiados, 0 modificados y 1 sin seguimiento (`utils/`, preexistente y ajeno a esta etapa; no se tocó).
- `git diff --stat 7d9526b..HEAD` → 30 ficheros (+5831 −32), todos bajo `frontend/` (29) y `docs/design/DESIGN-029.md` (1).
- `git diff --name-only 7d9526b..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore .env.example frontend/package.json frontend/package-lock.json frontend/angular.json frontend/tsconfig.json frontend/tsconfig.app.json frontend/tsconfig.spec.json frontend/proxy.conf.json frontend/playwright.config.ts .github` → salida vacía, código `0`: sin cambios en ficheros de despliegue, CI, dependencias ni configuración.
- No existen `frontend/Dockerfile` ni CI en `.github` (solo runtime ignorado `.github/modernize/.runtime/`, sin ficheros versionados); `docker-compose.yml` y `backend/Dockerfile` son los únicos artefactos de despliegue y no cambian.
- Node `v22.24.0`; npm `10.9.9`.

### Versiones y secretos

- `frontend/package.json:19-60` mantiene versiones exactas (sin `latest` ni rangos) y `packageManager: npm@10.9.9` (`:6`); `frontend/package-lock.json` sin cambios en el diff. OSV no aplica según DESIGN-029 (sin cambios de versiones de dependencias ni de imágenes).
- `python3 scripts/secret-scan.py --base origin/master` → alcance líneas añadidas vs `origin/master` (merge-base `7d9526b`) y árbol de trabajo; `ficheros .env versionados (que no son ejemplo): 0`; `secretos confirmados (patron de token): 0`; `a revisar (clave con valor literal): 0`; `lint en lineas anadidas: 0`.
- `grep` de `(?i)(password|secret|token|api[_-]?key|private[_-]?key)\s*[:=]\s*['"][^'"]{4,}` en `frontend/src/app/features/logs` y `frontend/e2e/logs.spec.ts` → 0 coincidencias; `grep` de patrones equivalentes en `frontend/public/i18n/**/*.json` → 0 coincidencias.
- `grep` de `process\.env|import\.meta\.env|environment\.` en `frontend/src/app/features/logs` y `frontend/e2e/logs.spec.ts` → 0 coincidencias: 0 variables de entorno nuevas.

### Build, tamaño y reproducibilidad (informativo)

- `npm ci` en `frontend/` → código `0`; `added 769 packages, and audited 770 packages in 15s`; informa `36 vulnerabilities (24 moderate, 12 high)` (0 críticas; gate 7 corresponde a `verify`).
- `time npm run build:prod` (build 1, tras `npm ci`) → código `0`; `Application bundle generation complete. [16.087 seconds]`; `real 0m18.396s`; `Initial total 561.37 kB` (145.42 kB transfer estimated); chunk lazy `logs-page-component` `86.69 kB` (17.96 kB transfer estimated); warning `bundle initial exceeded maximum budget. Budget 500.00 kB was not met by 61.37 kB with a total of 561.37 kB` (warning, no error; máximo de error 1 MB en `frontend/angular.json:67`; preexistente en `VAL-024`).
- `npx ng cache clean` en `frontend/` → código `0`, sin salida.
- `time npm run build:prod` (build 2, tras limpiar caché) → código `0`; `Application bundle generation complete. [20.428 seconds]`; `real 0m23.190s`; `Initial total 561.37 kB`, mismos chunks y mismo warning que el build 1.
- `python3 /tmp/029/hash-dist.py frontend/dist/app-house-lite-frontend` (script temporal fuera del repo que recorre el directorio, ordena rutas y combina SHA-256 de contenido y ruta) tras build 1 y tras build 2 → `ficheros=73 bytes=1226905` y `hash_agregado=6512c997059597d778a45141e1cb361e412e997d1581cacef08d6b780dd5ea3e` en ambos: build reproducible bit a bit.
- **No medido:** `docker build`/`docker compose`/health/recuperación/arranque fallido no se ejecutan porque no hay artefactos de despliegue nuevos ni modificados y DESIGN-029 indica que no se requiere `dind`; no se estima ninguna cifra. No se lanza OSV (sin cambios de dependencias/imágenes).

### Limpieza y árbol

- No se crean commits ni se modifican ficheros de código/configuración; solo se escribe este REPORT (no se hizo `git add`/commit).
- `python3 scripts/repo-state.py` tras los builds → `0 modificados, 1 sin seguimiento` (`utils/`, preexistente); `frontend/node_modules` y `frontend/dist` ignorados; sin contenedores ni volúmenes tocados.

## Detalle de verificación (solo valores medidos)

Comandos ejecutados en `frontend/` salvo indicación (commit `1295868`, Node v22.24.0, npm 10.9.9):

- **Compilación, unitarias y cobertura:** `npm run verify` → exit 0. `eslint .` sin errores; `ng test --configuration ci` (Vitest 4.1.11): `Test Files 62 passed (62)`, `Tests 468 passed (468)`, 0 fallidos. Cobertura Vitest global (informativa): 98.01 % stmts / 93.99 % branches / 97.4 % funcs / 98.05 % lines; `app/features/logs`: 98.68 % stmts / 97.03 % branches / 98.87 % funcs / 98.53 % lines (`logs-page.component.ts` 97.0 % cov, `logs-filters.component.ts` 97.3 %, `audit-detail-dialog.component.ts` 98.6 %, `audit-diff.ts` 98.8 %, `logs-query.ts` 99.5 %, `audit-catalog.ts` 100 %, `logs-api.service.ts` 100 %). `ng build --configuration production` OK: `Initial total 561.37 kB`, lazy `logs-page-component` 86.69 kB; warning de presupuesto 500 kB preexistente (`VAL-024`), no error.
- **E2E / accesibilidad:** `npm run e2e` → `89 passed`, `1 skipped`, 0 fallidos (2.3 min). El omitido es `e2e/logs.spec.ts:863` en `desktop-chromium` por `test.skip(!isMobile(testInfo), 'mobile layout only')` (`:866`); `e2e/logs.spec.ts` da 17 pasados / 1 omitido en ambos proyectos. `expectReadOnly` (`logs.spec.ts:296-306`) se comprueba en todas las pruebas de listas/detalle; `expectNoBlockingAxe` (`:308-319`) se ejecuta en `:490`, `:550` y `:854` (0 violaciones serious/critical).
- **SonarQube:** `sonar-scanner` 6.2.1.4610 con `-Dsonar.working.directory=/tmp/029/scannerwork2` (sin `.scannerwork` en el repo), `sonar.sources=src`, `sonar.tests=src,e2e`, lcov de Vitest; análisis de `1295868` enviado 18:58:07 UTC, CE `SUCCESS` (12.4 s); leído con MCP `sonarqube`. `new_coverage` 96.2 % (líneas 97.5 %, ramas 94.0 %); `new_duplicated_lines_density` 0.10836 %, `duplicated_lines_density` 0.3 %; hotspots 0 (nuevos 0); complejidad 925 ciclomática / 404 cognitiva (informativo). Issues abiertos: 5 — 2 nuevos `typescript:S2871` en `audit-diff.ts:31,78` (`VAL-025`), 2 preexistentes `typescript:S2699` (`pending-users.service.spec.ts:185`, `csrf.interceptor.spec.ts:69`) y 1 preexistente `typescript:S6268` (`app-icons.service.ts:40`); Quality Gate `ERROR` por `new_violations=4` (umbral 0, ver `VAL-025`).
- **Secretos:** `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados (que no son ejemplo): 0`, `secretos confirmados (patron de token): 0`, `a revisar (clave con valor literal): 0`, `lint en lineas anadidas: 0`; `grep` del patrón `(password|secret|token|api[_-]?key|private[_-]?key)\s*[:=]\s*['"][^'"]{4,}` en `frontend/src/app/features/logs` y `frontend/e2e/logs.spec.ts` → 0 coincidencias; hotspots Sonar 0.
- **Dependencias (gate 7):** `./mvnw -B -ntp -l /tmp/029/mvn-deps.log dependency:list -DoutputFile=/tmp/029/deps.txt` (backend sin cambios) y `python3 scripts/osv-check.py /tmp/029/deps.txt` → `CONTROL log4j-core:2.14.1 -> 8 avisos`; 179 coordenadas Maven únicas, `VULNERABILIDADES (ids): 0`. `npm audit`: 36 vulnerabilidades (24 moderate, 12 high), 0 critical; `npm audit --omit=dev`: 3 moderate (vía `@jsverse/transloco`→`glob`/`minimatch`), 0 high, 0 critical. Manifiestos (`pom.xml`, `package.json`, `package-lock.json`) sin cambios vs `origin/master`.
- **Seguridad (gate 8):** validación de URL y formulario (`logs-query.ts:59-133`, `logs-filters.component.ts:52-87`); errores centralizados (`logs-page.component.ts:714-725`; interceptor para 403/404, `e2e/logs.spec.ts:914,941`); solo `GET` (`logs-api.service.ts:32-64`, `audit.service.ts:51,83`; `logs-api.service.spec.ts:84,118`); grep sin `POST/PUT/PATCH/DELETE`, `innerHTML`, `bypassSecurityTrust`, `console.`, `localStorage`/`sessionStorage` ni `HttpClient` directo en código nuevo de producción (`localStorage.clear()` solo en specs); sin `any` en producción (grep `\bany\b` solo en un título de test); datos mostrados limitados a la respuesta del backend, sin logs de datos sensibles.
- **Operación:** HEAD `1295868` = commit medido por `devops`; `git diff --stat 1295868..HEAD` vacío; ficheros de despliegue/manifiestos sin diff vs `origin/master` (gate 12 n.a.).
- **Criterios de aceptación (gate 5):**
  - CA1 ✅ `npm run verify` exit 0.
  - CA2 ✅ ruta `mantenimiento/registros` con `moduleAccessGuard('access-logs')` (`app.routes.ts:105-110`), `MENU_CONFIG['access-logs']` (`menu-config.ts:42-43`), etiquetas `menu.accessLogs` «Registros»/«Logs» (`menu.json:8`), pestañas (`logs-page.component.ts:98-104,266`); `app.routes.spec.ts:403-475`, e2e `logs.spec.ts:411,914`.
  - CA3 ✅ `GET /api/v1/access-logs` (`logs-api.service.ts:32-46`); columnas fecha/hora localizada, email, tipo traducido, IP y user agent (`logs-page.component.ts:121-182`), orden del backend respetado; e2e `logs.spec.ts:411`.
  - CA4 ✅ `GET /api/v1/audit-logs` (`logs-api.service.ts:48-64`); 26 acciones incluidas de correo (`audit-catalog.ts:14-41`); acción traducida o código tal cual en badge neutro (`logs-page.component.ts:311-326,501-510`), entidad e id (`:328-353`); e2e `logs.spec.ts:493`.
  - CA5 ✅ diff anterior/nuevo legible y resaltado sin inventar campos (`audit-diff.ts:71-92`, `audit-detail-dialog.component.ts:91-195`); `audit-diff.spec.ts`, `audit-detail-dialog.component.spec.ts`, e2e `logs.spec.ts:793`.
  - CA6 ✅ filtros `userId`, `type`/`action`, `from`/`to` en URL canónica (`logs-query.ts:117-205`, `logs-filters.component.ts:298-342`); e2e `logs.spec.ts:553,656`.
  - CA7 ✅ paginación de servidor y tamaño configurable (`logs-page.component.ts:253-261,462-470,613-622`); móvil con tarjetas y filtros plegables (`:187-250,376-459`, `logs-filters.component.ts:101-115`); e2e `logs.spec.ts:732,863`.
  - CA8 ✅ fechas con `LocalizedDatePipe` (`logs-page.component.ts:55-58,127,199,289,388`, `audit-detail-dialog.component.ts:15-18,31`) y pruebas `logs-page.component.spec.ts:85`, `audit-detail-dialog.component.spec.ts:84`.
  - CA9 ✅ solo lectura: solo `GET` (`logs-api.service.ts:32-64`, `logs-api.service.spec.ts:84,118`), sin botones de mutación; `logs-page.component.spec.ts:605`, `e2e/logs.spec.ts:296-306`.
  - CA10 ✅ estados compartidos carga/vacío/error y reintento (`logs-page.component.ts:106-112,268-274,624-626`), 404→`/not-found` (`logs.spec.ts:941`), sin rol→`/forbidden` (`:914`); `logs-page.component.spec.ts:557`.
  - CA11 ✅ unitarias 468/468; Playwright `e2e/logs.spec.ts` en `desktop-chromium` y `mobile-chromium` con API simulada (listas, filtros/URL, paginación, detalle, 360 px, roles, 404, axe): 17 pasados/1 omitido; suite completa 89/1.
  - CA12 ✅ cobertura nuevo/modificado ≥80 % (Vitest `features/logs` 98.53 % líneas; Sonar new code 96.2 %); i18n con paridad y catálogo comprobados (`translation-catalog.spec.ts:16-25,51,177-195,402+`); sin secretos (gate 6).

## Revisión (review)

- **Reverificación:** `git diff --stat 1295868..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (código 0); HEAD = `1295868`, sin cambios posteriores al commit verificado. No se repitieron mediciones de verify ni devops.
- **Coherencia diseño ↔ código ↔ documentación (lectura):** ruta `mantenimiento/registros` con `moduleAccessGuard('access-logs')` y sin placeholder `/access-logs` (`app.routes.ts:105-110,128`); `MENU_CONFIG['access-logs']` a `/mantenimiento/registros` y etiquetas «Registros»/«Logs» (`menu-config.ts:42-47`, `menu.json:8`); `LogsApiService` solo `list5`/`list6` (`GET`) sin `HttpClient` directo (`logs-api.service.ts:28-65`); validación y catálogos (`logs-query.ts:59-258`, `audit-catalog.ts:1-88` con 8 tipos, 26 acciones y 6 entidades); página con `matTabContent`, paginador y contador de generación (`logs-page.component.ts:100-101,105,253,267,462,585,653,705,715`); diálogo con `<pre>` enfocable (`audit-detail-dialog.component.ts:25`); `logs` en `FeatureTranslocoLoader` y en `translation-catalog.spec.ts` (lectura de `docs/api/audit-actions.md`, `:51,177-195`); README con la sección `:285-358`; sin cambios en backend/manifiestos/despliegue. Coherente con `DESIGN-029` y con la evidencia de verify/devops.
- **Hallazgos:** único abierto `VAL-025` (Media), confirmado por lectura en `audit-diff.ts:31,78` (`.sort()` sin comparador); no bloquea (Media con acción planificada en próxima iteración de `dev`); sin Crítico/Alto. No se abren hallazgos nuevos.
- **Riesgos y excepciones:** RSK-187…RSK-192 del DESIGN con mitigación evidenciada (ver tabla); sin excepciones `EXC-n` pendientes.
- **Omisiones:** no aplica (Loop Feature, `devops` ejecutado; gate 12 no aplica por no haber cambios de despliegue).
- **Conclusión de review:** trabajo técnico y evidencia correctos; **gate 13 incompleto por ausencia de PR abierta y de revisor técnico**. Según FRAMEWORK §6 («evidencia o trazabilidad ausentes»), la recomendación a G2 es **Rechazado**; la corrección no exige retorno a `dev`/`devops`/`architect` (no hay defecto de diseño, código ni evidencia), sino la acción humana de confirmar push, abrir la PR y designar revisor técnico; después reevaluar `review`/G2. Si se aplicase literalmente la columna «si falla vuelve a» del gate 13 (§4), sería `architect`, pero no hay referencia interna que corregir.

## Historial

- it.1 (2026-12-27): Operación completada en `1295868`; gate 12 n.a. (sin cambios de despliegue); sin hallazgos `DEP-` nuevos; `npm ci` + `build:prod` reproducibles (hash agregado idéntico); bundle inicial 561.37 kB (informativo).
- it.2 (2026-12-27): `verify` en `1295868`; gates 1–8 y 11 cumplidos (9-10 n.a., 12 n.a., 13 pendiente review); 468/468 unitarias y 89/1 e2e; cobertura `features/logs` 98.53 % líneas / Sonar new code 96.2 %; duplicación 0.11 %; 0 secretos; 0 vulnerabilidades críticas; CA1–CA12 con evidencia. Hallazgo Media `VAL-025` (2 `typescript:S2871` nuevos en `audit-diff.ts:31,78`; Quality Gate Sonar en ERROR con 2 issues preexistentes fuera del diff); sin bloques.
- it.3 (2026-12-27): `review` en `1295868`; reverificación vacía; coherencia diseño↔código↔README confirmada por lectura; gates 1–8 y 11 cumplidos, 9/10/12 n.a., gate 13 incompleto (sin PR ni revisor técnico); VAL-025 Media vigente; sin excepciones; recomendación G2: Rechazado (volver a: —; abrir PR con confirmación y revisión técnica).
