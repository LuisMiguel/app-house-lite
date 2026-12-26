# REPORT-025

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-025 (Login con Google, sesión y guardas) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Independencia: decide una persona distinta de quien generó el cambio; el agente solo recomienda. Aprobarlo cierra HIST-025 y autoriza el merge tras la revisión técnica de la PR |
| **Recomendación del agente** | **Aprobado con observaciones**. Gates 1–8 y 11–13 en ✅ (9/10 n.a. Feature; 12 ✅ devops), CA1–CA13 con evidencia, sin VAL/SEC ni Crítico/Alto abiertos. Quedan solo DEP-011 (Baja, warning de presupuesto del bundle, informativo) y RSK-164 (Media, desajuste `@playwright/test` 1.50.0 vs navegador instalado; e2e 20/20 con shim temporal fuera del repo), ambos con acción planificada. Sin gates fallidos ni requisito técnico bloqueante; faltan pasos de persona: revisión técnica de la PR #17, push de los 6 commits locales y merge tras G2 |
| **Verificado (ver Gates)** | Commit verificado `34b54c1` (HEAD `0df0edf`; `git diff --stat 34b54c1..HEAD` solo modifica REPORT-025). Gates: 1 compila ✅; 2 pruebas ✅ (180 unitarias y e2e 20/20 con `PLAYWRIGHT_BROWSERS_PATH` temporal); 3 cobertura nuevo/modificado ≥ 97.36 % líneas ✅; 4 duplicación 0 % ✅; 5 CA1–CA13 ✅; 6 secretos 0 ✅; 7 vulnerabilidades críticas 0 ✅; 8 seguridad de código ✅ (lectura con fichero:línea); 9/10 n.a. Feature; 11 documentación ✅ (`frontend/README.md`); 12 operación ✅ (sin cambios de despliegue/dependencias; medido en `93b5646`); 13 trazabilidad ✅ (origen → DESIGN → ADR → commits → tests → REPORT; PR #17 abierta). Verify no abrió VAL/SEC. Detalle en «Gates» y «Detalle de verificación» |
| **Debes mirar tú** | 1) Aceptar las observaciones abiertas y su acción planificada: DEP-011 (Baja: bundle inicial 531.17 kB supera el aviso de 500 kB, no el error de 1 MB) y RSK-164 (Media: alinear `@playwright/test` con el navegador del entorno/CI o instalar la revisión 1155; CA12 se ejecutó 20/20 con shim temporal fuera del repo). 2) Revisión técnica de la PR #17 por una persona distinta del autor (GitHub no muestra reviews ni revisores solicitados; DoD y git.md la exigen antes del merge). 3) Push de los 6 commits locales (`b6afa60..0df0edf`) y actualización de la PR #17 con el estado de etapas y el enlace a REPORT-025 (la PR solo muestra `2b3d0ce..5cde7ea` y no enlaza el REPORT); el merge, tras G2, lo hace una persona. 4) Confirmar la desviación menor de apoyo de tests (`frontend/e2e/fixtures.ts` nuevo y claves `auth` en `frontend/src/testing/transloco-testing.ts`) y los riesgos mitigados RSK-165/166/167 (RSK-166 y RSK-167 aceptados en G1: páginas de error sin layout y `sessionStorage` solo con ruta interna) |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | La persona que decide · 2026-12-26 · distinto de quien generó el cambio: Sí · **Aprobado con observaciones** (acepta DEP-011 y RSK-164 con su acción planificada) |

## Metadatos

Origen: `docs/backlog/HIST-025.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-025.md` · ADR: `docs/adr/ADR-026.md` · Rama: `feature/hist-025-login-sesion-guardas` · PR: #17 · Commit medido devops: 93b5646 · Commit verificado: 34b54c1 · Iteraciones: dev 3, devops 1, verify 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `npm run verify` en `frontend/`: `eslint .` OK; `ng test --configuration ci` OK; `ng build --configuration production` exit 0 (`Application bundle generation complete`, warning de presupuesto 531.17 kB → DEP-011) | 34b54c1 |
| 2 | Pruebas | ✅ | Vitest `ng test --configuration ci`: 35 ficheros / 180 tests pasados, 0 fallidos. Playwright `PLAYWRIGHT_BROWSERS_PATH=/tmp/HIST-025/pw-browsers npm run e2e`: 20/20 pasados (escritorio + móvil; `npm run e2e` directo falla por revisión de navegador ausente, RSK-164) | 34b54c1 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | Vitest v8 `frontend/coverage/app-house-lite-frontend/coverage-summary.json`: global 98.91 % statements, 98.02 % branches, 98.21 % functions, 99.28 % lines. Nuevos/modificados: `session.service.ts` 100 % (líneas/stmts/branches/funcs), `auth.guard.ts` 100 %, `return-url.ts` 97.36 % líneas / 100 % branches, `login.component.ts` 100 % líneas / 96.29 % branches, `main-layout.component.ts` 100 % líneas / 94.11 % branches, `home.component.ts` 100 %, `app.component.ts` 100 %, `error.interceptor.ts` 98.24 % líneas / 97.91 % branches (`app.routes.ts` queda excluido por `frontend/angular.json:110`) | 34b54c1 |
| 4 | Duplicación | ✅ | SonarQube Community (escaneo con `sonar-maven-plugin` y `-Dsonar.working.directory=/tmp/HIST-025/scannerwork`; leído con MCP `sonarqube`, proyecto `app-house-lite-frontend`): `duplicated_lines_density=0.0 %`, `duplicated_lines=0`, `new_duplicated_lines_density=0.0 %` (umbral ≤ 5 %). Nota: Sonar marca `new_coverage=0.0` porque no se subió informe lcov; la cobertura del gate 3 se mide con Vitest | 34b54c1 |
| 5 | Criterios de aceptación | ✅ | CA1–CA13 revisados uno a uno (evidencia en "Detalle de verificación"); CA12 medido 20/20 con `PLAYWRIGHT_BROWSERS_PATH` temporal fuera del repo (RSK-164) | 34b54c1 |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base origin/master`: 0 secretos confirmados, 0 ficheros `.env` versionados, 0 hallazgos de lint; 2 literales solo de prueba revisados (`frontend/e2e/auth.spec.ts:121` `csrfToken='e2e-xsrf-token'`, `frontend/src/app/core/auth-session/session.service.spec.ts:15` valor mock de `getToken`). Sonar `security_hotspots=0` | 34b54c1 |
| 7 | Vulnerabilidades críticas | ✅ | `npm audit --json` en `frontend/`: 0 críticas (14 high / 24 moderate, todas en toolchain dev); `npm audit --omit=dev --json`: 0 críticas, 0 high, 3 moderate (`@jsverse/transloco`/`glob`/`minimatch`). `git diff --stat 6ab888d..HEAD -- frontend/package.json frontend/package-lock.json backend/pom.xml` vacío (sin cambios de dependencias) | 34b54c1 |
| 8 | Seguridad de código | ✅ | Lectura con fichero:línea: `session.service.ts:54-113` (usuario solo en signals, logout con `X-XSRF-TOKEN`, 401 solo con sesión activa), `return-url.ts:45-98` (ruta interna validada, max 512, sin `//`, `\\`, esquemas ni páginas públicas), `auth.guard.ts:13-34`, `error.interceptor.ts:75-76`, `login.component.ts:88-97` (solo mapea códigos conocidos a clave i18n); ver detalle | 34b54c1 |
| 9 | Regresión (Bugfix) | n.a. | Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Feature | — |
| 11 | Documentación | ✅ | `git diff --stat 6ab888d..HEAD -- frontend/README.md backend/README.md`: `frontend/README.md` +73 -22 con sesión, `/login`, códigos, retorno interno, logout CSRF, 401, i18n (`auth.json`), seguridad y e2e; `backend/README.md` sin cambios (sin cambios de API/backend) | 34b54c1 |
| 12 | Operación | ✅ | Sin cambios en despliegue/dependencias/variables; `git diff --stat 93b5646..HEAD -- docker-compose.yml backend/Dockerfile .env.example frontend/package.json frontend/package-lock.json frontend/angular.json backend/pom.xml .github` vacío; `npm run build:prod` OK; 0 secretos en el diff (medido devops; vigente en HEAD) | 93b5646 |
| 13 | Trazabilidad | ✅ | Origen `docs/backlog/HIST-025.md` → `DESIGN-025` (G1 aprobado 2026-12-26) → `ADR-026` → commits `2b3d0ce..34b54c1` → tests/specs → REPORT-025; PR #17 | 34b54c1 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-011 | Baja | `npm run build:prod` emite warning de presupuesto: bundle inicial `531.17 kB` supera el `maximumWarning` de `500 kB` en `frontend/angular.json:66` (exceso `31.17 kB`). El build termina con éxito (exit 0) y no supera `maximumError` de `1 MB`. Informativo. | Planificar revisión del presupuesto o reducción del bundle inicial en una tarea posterior; no bloquea G2. |

Revisión (review, HEAD `0df0edf`): único hallazgo abierto `DEP-011` (Baja, informativo). Verify no abrió VAL/SEC y review no abre REV ni Crítico/Alto. `RSK-164` se registra en Riesgos y excepciones como riesgo abierto Medio con acción planificada.

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-164 | `npm run e2e` directo falla en este contenedor: `@playwright/test` 1.50.0 espera `chromium_headless_shell-1155` y `/opt/pw-browsers` trae revisión 1260 (`chromium-1260` y `chromium_headless_shell-1260`). | Media | Verificado de forma independiente 20/20 creando fuera del repo (`/tmp/HIST-025/pw-browsers/chromium_headless_shell-1155/chrome-linux/headless_shell` → binario 1260) y ejecutando `PLAYWRIGHT_BROWSERS_PATH=/tmp/HIST-025/pw-browsers npm run e2e`; no se tocaron `package.json`/dependencias ni se descargó nada. Acción planificada: alinear `@playwright/test` con los navegadores del entorno/CI o instalar la revisión esperada. | G1 (riesgo aceptado); observación abierta en G2 |
| RSK-165 | Doble navegación/parpadeo al consumir retorno o esperar la guarda. | Media | `ensureLoaded` single-flight con `shareReplay`, estado `initializing` y guarda que espera; cubierto por `session.service.spec.ts`, `auth.guard.spec.ts`, `login.component.spec.ts` y e2e. | G1 (2026-12-26) |
| RSK-166 | Páginas de error sin layout. | Baja | Aceptado por CA4 (públicas sin sesión); tests de rutas y README actualizados. | G1 (2026-12-26) |
| RSK-167 | Uso de `sessionStorage` para la ruta de retorno. | Media | Solo clave `app-house-lite.return-url` con ruta interna validada (máx. 512, un solo uso), nunca tokens ni usuario; `return-url.spec.ts`, e2e `fixtures.ts:45-64` (`expectNoSessionInWebStorage`) y ADR-026/README. | G1 (2026-12-26) |

Evaluación review: `RSK-164` sigue abierto (Media) con mitigación verificada (e2e 20/20 con shim temporal fuera del repo) y acción planificada (alinear `@playwright/test` o instalar la revisión esperada); se propone aceptar como observación en G2. `RSK-165`, `RSK-166` y `RSK-167` están mitigados/aceptados en G1 sin cambios. No hay excepciones (`EXC-`) pendientes de aprobación.

## Desviaciones respecto al DESIGN

Sin desviaciones de alcance, decisiones, API, datos o seguridad. Apoyos de test no enumerados en la tabla de Componentes: `frontend/e2e/fixtures.ts` (nuevo, usuario/módulos simulados y utilidades compartidas por `auth.spec.ts` y `smoke.spec.ts`, documentado en `frontend/README.md`) y ampliación de `frontend/src/testing/transloco-testing.ts` con claves `auth`. Detalle de implementación sin cambio de decisión: `handleUnauthorized()` además limpia el retorno pendiente.

## Trazabilidad y PR

- **Origen:** `docs/backlog/HIST-025.md` (CA1–CA13).
- **Diseño y ADR:** `docs/design/DESIGN-025.md` (G1 aprobado 2026-12-26) → `docs/adr/ADR-026.md` (Aprobado 2026-12-26).
- **Commits:** `2b3d0ce..0df0edf` (9 commits, todos con formato `tipo: descripción` y vinculados a HIST-025/DESIGN-025; sin commits ajenos al origen).
- **Código y tests:** `frontend/src/app/core/auth-session/{session.service,auth.guard,return-url}.ts` y `features/{login,home}`; specs `session.service.spec.ts`, `auth.guard.spec.ts`, `return-url.spec.ts`, `login.component.spec.ts`, `home.component.spec.ts`, `app.routes.spec.ts`, `error.interceptor.spec.ts`; e2e `auth.spec.ts`, `smoke.spec.ts`, `fixtures.ts`; i18n `auth.json`/`layout.json` y `translation-catalog.spec.ts`.
- **REPORT:** `docs/reports/REPORT-025.md` (commit verificado `34b54c1`; verify en `0df0edf`).
- **PR:** #17 `OPEN`, autor `LuisMiguel`, base `master`, rama `feature/hist-025-login-sesion-guardas`; GitHub no muestra reviews ni revisores solicitados. En GitHub solo constan 3 commits (`2b3d0ce..5cde7ea`) y la PR no enlaza REPORT-025; la rama local está 6 commits por delante de `origin/feature/hist-025-login-sesion-guardas` (`b6afa60..0df0edf`). Faltan (pasos de persona, no ejecutados por review): push, actualización de la PR con estado de etapas/REPORT-025, revisión técnica por persona distinta del autor y merge tras G2.
- **Reverificación review:** `git diff --stat 34b54c1..HEAD -- frontend/src frontend/package.json backend/src backend/pom.xml` vacío; `git diff --stat 34b54c1..HEAD` solo muestra `docs/reports/REPORT-025.md`. Lo verificado en `34b54c1` sigue vigente en `0df0edf`.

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

### Comandos ejecutados (commit `34b54c1`)
- `npm run verify` en `frontend/`: exit 0. `eslint .` sin errores; `ng test --configuration ci`: `Test Files 35 passed (35)`, `Tests 180 passed (180)`; `ng build --configuration production`: bundle inicial `531.17 kB`, warning `bundle initial exceeded maximum budget. Budget 500.00 kB was not met by 31.17 kB` (DEP-011, informativo).
- Cobertura: `frontend/coverage/app-house-lite-frontend/coverage-summary.json` (global 698 líneas / 693 cubiertas = 99.28 %; statements 911/921 = 98.91 %; branches 595/607 = 98.02 %; functions 165/168 = 98.21 %). Por fichero nuevo/modificado (pct líneas / branches): `session.service.ts` 100/100, `auth.guard.ts` 100/100, `return-url.ts` 97.36/100, `login.component.ts` 100/96.29, `main-layout.component.ts` 100/94.11, `home.component.ts` 100/100, `app.component.ts` 100/100, `error.interceptor.ts` 98.24/97.91. `app.routes.ts` está excluido de cobertura (`angular.json:110`).
- Playwright (CA12): `npm run e2e` directo → 20 fallidos por `Executable doesn't exist at /opt/pw-browsers/chromium_headless_shell-1155/chrome-linux/headless_shell` (instalada revisión 1260; RSK-164). Con shim temporal fuera del repo: `PLAYWRIGHT_BROWSERS_PATH=/tmp/HIST-025/pw-browsers npm run e2e` → `20 passed (37.5s)` (10 `desktop-chromium` + 10 `mobile-chromium`; 8 de `e2e/auth.spec.ts` y 2 de `e2e/smoke.spec.ts` por proyecto). No se modificó `package.json`/`package-lock.json` ni se descargaron navegadores.
- Duplicación (gate 4): escaneo SonarQube Community sobre `frontend/src` (excluidos `**/*.spec.ts` y `**/api/generated/**`) con `sonar-maven-plugin:5.9.0.7382` y `-Dsonar.working.directory=/tmp/HIST-025/scannerwork` (sin `.scannerwork` en el repo); lectura MCP `sonarqube` proyecto `app-house-lite-frontend`: `duplicated_lines=0`, `duplicated_blocks=0`, `duplicated_lines_density=0.0 %`, `new_duplicated_lines_density=0.0 %`, `new_violations=0`, `security_hotspots=0`, `ncloc=2321`. Issue preexistente fuera del diff: `typescript:S6268` en `src/app/core/icons/app-icons.service.ts:39` (fichero no modificado). El quality gate del proyecto queda en `ERROR` solo por `new_coverage=0.0` (no se subió lcov en el escaneo; gate 3 se midió con Vitest).
- Dependencias (gate 7): `package.json`/`package-lock.json`/`backend/pom.xml` sin cambios vs base. `npm audit --json`: 0 critical, 14 high, 24 moderate (dev/toolchain); `npm audit --omit=dev --json`: 0 critical, 0 high, 3 moderate (`@jsverse/transloco` → `glob` → `minimatch`), 0 críticas ⇒ gate 7 ✅. Dependencias desactualizadas sin vulnerabilidad crítica: informativo.
- Secretos (gate 6): `python3 scripts/secret-scan.py --base origin/master`: `secretos confirmados: 0`, `ficheros .env versionados: 0`, `lint en lineas anadidas: 0`, `a revisar: 2` (solo literales de test: `frontend/e2e/auth.spec.ts:121` `csrfToken='e2e-xsrf-token'`; `frontend/src/app/core/auth-session/session.service.spec.ts:15` mock de `getToken`). Sin `.env` leídos.
- Devops vigente: `git diff --stat 93b5646..HEAD -- <ficheros de despliegue>` vacío; el único cambio posterior es `docs/reports/REPORT-025.md`.

### Criterios de aceptación (CA1–CA13)
- **CA1** ✅ `npm run verify` exit 0 (lint + 180 tests + build).
- **CA2** ✅ `/login` (`login.component.ts:23-39`) muestra título/subtítulo y enlace `<a mat-flat-button href="/oauth2/authorization/google">` con texto i18n `auth.login.googleButton`; e2e `auth.spec.ts:57-63` verifica el enlace «Entrar con Google» y la navegación 302 a `/`; `expectNoHorizontalOverflow` en escritorio/móvil (`auth.spec.ts:59,70`; móvil 360 px). Test unitario `login.component.spec.ts:76`.
- **CA3** ✅ `App` lanza `ensureLoaded()` al arrancar y muestra `LoadingStateComponent` mientras `initializing()` (`app.component.ts:12-24`); `SessionService.ensureLoaded()` llama a `AuthService.me()` (`session.service.ts:54-75`), mapea `email`, `firstName`, `lastName`, `group` a signal (`session.service.ts:19-26`) y deja `anonymous` con 401 u otro error; tests `session.service.spec.ts:54,72,86,94,114,127` y e2e `auth.spec.ts:44-72`.
- **CA4** ✅ Rutas públicas `login`, `forbidden`, `not-found`; resto bajo `canActivate: [authGuard]` (`app.routes.ts:11-75`); `authGuard` espera carga, guarda retorno interno y devuelve `/login` si anónimo, consume retorno si autenticado en `/` o `/login` (`auth.guard.ts:13-34`); `sanitizeReturnUrl` rechaza absolutas, `//`, backslash, controles, `>512`, `/login`, `/forbidden`, `/not-found` (`return-url.ts:45-81`); tests `auth.guard.spec.ts:49,71,80,97,104,114,124,132,142`, `return-url.spec.ts:22-115` y `login.component.spec.ts:158,174`.
- **CA5** ✅ `?error` mapea códigos conocidos a `auth.login.errors.<CÓDIGO>` y desconocido a `GENERIC` (`login.component.ts:10-17,88-97`); catálogo es/en con las claves (`public/i18n/es/auth.json:8-16`, `translation-catalog.spec.ts:162-176`); unitario `login.component.spec.ts:95`; e2e `auth.spec.ts:74-97` para `PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED` comprueba mensaje traducido, botón visible y ausencia de `Inicio`.
- **CA6** ✅ `logout()` obtiene/refresca CSRF y llama `auth.logout({ 'X-XSRF-TOKEN': token })` (cabecera aplicada en `generated/fn/auth/logout.ts:18-22`), limpia estado/retorno y navega `/login` en éxito o error (`session.service.ts:87-107`); menú `main-layout.component.ts:46-64,168-171`; unitarios `session.service.spec.ts:183,201,213,224,240`; e2e `auth.spec.ts:116-162` verifica `POST` con `X-XSRF-TOKEN`, 204 y `/login` sin sesión.
- **CA7** ✅ `error.interceptor.ts:75-76` delega 401 en `SessionService.handleUnauthorized()` sin aviso extra; `handleUnauthorized()` solo actúa si había sesión, limpia, marca `expiredNotice` y navega `/login` (`session.service.ts:77-85`); aviso en `login.component.ts:30-32`; unitarios `session.service.spec.ts:114,149,164,172`, `error.interceptor.spec.ts:144-149`, `login.component.spec.ts:133`; e2e `auth.spec.ts:99-114`.
- **CA8** ✅ `main-layout.component.ts:46-64` botón con `aria-label` i18n, `displayName()` truncado y menú con selector de idioma y «Cerrar sesión»; `max-width:45vw`/`max-width:100%` (`main-layout.component.ts:104-113`); unitario `main-layout.component.spec.ts:101`; e2e `auth.spec.ts:68,85,94,112,147,151` y `smoke.spec.ts:34-71` sin desbordamiento horizontal a 360 px.
- **CA9** ✅ `home.component.ts:20-44` saludo con `auth.user.greeting` + `displayName()` y lista de módulos desde `menu.items()` (solo `canRead`, `menu.service.ts:30-61`) o `layout.home.noModules`; unitarios `home.component.spec.ts:76,96,106`; e2e `auth.spec.ts:67,69`.
- **CA10** ✅ `grep` `localStorage|sessionStorage|JWT|Bearer |access_token|id_token` en `frontend/src`: solo `language.service.ts:41,46` (preferencia de idioma) y `return-url.ts:19-41` (ruta interna validada `app-house-lite.return-url`); sin tokens ni datos de usuario. e2e `fixtures.ts:45-64` (`expectNoSessionInWebStorage`) comprueba claves permitidas, valor de retorno interno y ausencia de email/nombre/`jsessionid`/`token` (`auth.spec.ts:71,95,113,157`). ADR-026 y README:231-235.
- **CA11** ✅ Pruebas unitarias de servicio de sesión (`session.service.spec.ts` 17 tests), guarda (`auth.guard.spec.ts` 10), retorno (`return-url.spec.ts` 14), 401/interceptor (`error.interceptor.spec.ts:144`), login (`login.component.spec.ts` 6), layout y home.
- **CA12** ✅ `e2e/auth.spec.ts`: aprobado (`:44`), 5 códigos denegados (`:75`: PENDING, REJECTED, DISABLED, DOMAIN_NOT_ALLOWED, EMAIL_NOT_VERIFIED), sesión caducada (`:99`), cierre de sesión (`:116`), en proyectos `desktop-chromium` y `mobile-chromium` (`playwright.config.ts:20-36`), backend y Google simulados con `page.route`; ejecución 20/20 con shim temporal de navegador (RSK-164).
- **CA13** ✅ Cobertura global 98.91 % y ficheros nuevos/modificados ≥ 97.36 % líneas (detalle arriba); todos los textos visibles/`aria-label` de login, layout y home salen de `transloco` (`auth.json`, `layout.json`); `secret-scan` 0 secretos.

### Seguridad de código (gate 8)
- Usuario de sesión solo en signals en memoria (`session.service.ts:34-41`); sin `localStorage`/`sessionStorage` para tokens; `sessionStorage` solo ruta interna saneada (`return-url.ts:17-43,45-81`).
- Logout con CSRF (`session.service.ts:87-99`, `generated/fn/auth/logout.ts:15-22`); 401 centralizado en interceptor (`error.interceptor.ts:63-76`) sin mensajes adicionales; errores de logout pasan por el interceptor y limpian estado local igualmente (`session.service.ts:94-107`).
- Sin logs ni `console.log` añadidos (secret-scan lint 0); sin secretos en código/config (`secret-scan` 0 confirmados); `/login` solo pinta texto traducido a partir de lista cerrada de códigos (`login.component.ts:10-17,88-97`), no concede sesión.
- Autorización de enlaces de home/menú dependiente de `AccessService.canRead` (`menu.service.ts:60-61`); backend/OpenAPI no modificados.

## Historial

- it.1 (2026-12-26): devops añade sección Operación; gate 12 ✅; DEP-011 (Baja, warning de presupuesto de bundle).
- it.1 (2026-12-26): verify añade gates 1–8 y 11–13 (todos ✅), CA1–CA13 con evidencia, RSK-164 documentado (20/20 e2e con shim temporal fuera del repo); sin Crítico/Alto abiertos.
- it.1 (2026-12-26): review recomienda Aprobado con observaciones (DEP-011 Baja, RSK-164 Media con acción planificada); G2 de persona distinta del autor: Aprobado con observaciones; pendientes de persona: revisión técnica de la PR #17, push y merge.
