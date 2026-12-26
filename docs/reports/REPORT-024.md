# REPORT-024

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-024 (Base del frontend: estructura, layout responsive, menú dinámico, i18n y cliente de API) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Aprobado con observaciones → sin retorno de etapa · Motivo: 10 de 13 gates aplicables cumplidos (9, 10 y 12 n.a.), sin Crítico/Alto; quedan 2 Media y 2 Baja con acción planificada, y la PR #16 pendiente de push, actualización y revisor técnico distinto del autor |
| **Verificado (ver Gates)** | 10 de 13 gates (9, 10 y 12 no aplican) · hallazgos abiertos: C/A/M/B = 0/0/2/2 |
| **Debes mirar tú** | 1) Revisor técnico de la PR #16: no hay ninguno asignado ni reviews; debe ser persona distinta del autor antes del merge. 2) Confirmar `git push` de los 20 commits locales pendientes (remoto/PR en `9bb8ac7`, solo DESIGN-024 y ADR-025; HEAD local `949be14`) y actualizar la descripción de la PR enlazando REPORT-024. 3) Aceptar riesgos RSK-158…RSK-163 con sus mitigaciones y mantener SEC-011/SEC-012/SEC-013/REV-024 abiertos con acción planificada (no hay excepciones EXC formales). 4) Aviso informativo de presupuesto de `build:prod`: 509.98 kB > 500 kB (límite de error 1 MB), no bloquea. 5) No commitear artefactos sin seguimiento (`frontend/.scannerwork/`, `backend/.sonar/`). |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | Persona distinta de quien generó el cambio (G2) · 2026-12-26 · distinto de quien generó el cambio: Sí · **Aprobado** (observaciones SEC-011, SEC-012, SEC-013 y REV-024 con acción planificada; riesgos RSK-158–RSK-163 aceptados en G2) |

## Metadatos

Origen `docs/backlog/HIST-024.md` · Loop Feature · DESIGN `docs/design/DESIGN-024.md` + `docs/adr/ADR-025.md` · PR #16 OPEN (`feature/HIST-024-frontend-base`) · Commit verificado `949be14` (`949be1403c302ff765b42c941225d6f0e6a34047`) · Iteraciones: dev 1 (tandas 1–4) · verify 1 · devops 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `npm run verify` en `frontend/`: `eslint .` 0 errores y `build:prod` exit 0 (`Initial total 509.98 kB`; warning de presupuesto 500 kB, máximo error 1 MB en `frontend/angular.json:63-68`; informativo) | `949be14` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | Vitest 4.1.11 (`ng test --configuration ci`): 31 ficheros, **129/129** pruebas, 0 fallidas · Playwright (`npm run e2e`, `PLAYWRIGHT_BROWSERS_PATH=/tmp/HIST-024/pw-browsers`): **4/4**, 0 fallidas (desktop-chromium + mobile-chromium) | `949be14` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | Vitest V8 sobre `src/app/**` nuevo (excluye `core/api/generated/**`, configuración y specs, `frontend/angular.json:104-123`): **98.77 % statements (728/737) · 97.85 % branches (501/512) · 97.74 % functions (130/133) · 99.26 % lines (538/542)**; todas ≥ 80 % | `949be14` |
| 4 | Duplicación | ✅ | SonarQube `app-house-lite-frontend` (scanner 6.2.1.4610, `ANALYSIS SUCCESSFUL`, SCM `949be14`): `duplicated_lines_density` **0.0 %** (0 líneas / 0 bloques / 0 ficheros; 1 874 ncloc, 47 ficheros); QG `OK`; MCP `sonarqube` | `949be14` |
| 5 | Criterios de aceptación | ✅ | CA1–CA18 con evidencia (tests, ejecución y código); tabla en Detalle de verificación | `949be14` |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base origin/master` → 0 `.env` versionados, 0 secretos confirmados, 0 a revisar, 0 lint en líneas añadidas; `grep` en `frontend/src` y `frontend/e2e` → 0 coincidencias; `package-lock.json` solo URLs npm; Sonar 0 hotspots y sin issues de secretos | `949be14` |
| 7 | Vulnerabilidades críticas | ✅ | `npm audit` en `frontend/` → 38 avisos, **0 críticas** (24 moderadas, 14 altas; `overrides.vite` 7.3.8 instalado, `npm ls vite` → 7.3.8); `npm audit --omit=dev` → 3 moderadas; no aplica OSV Maven (sin backend modificado). No críticas en SEC-011/SEC-012 | `949be14` |
| 8 | Seguridad de código | ✅ | Errores centralizados `errorInterceptor` + `GlobalErrorHandler` (`app.config.ts:26-27`), sin `body.message` (`error.interceptor.ts:70-121`, `notification.service.ts:14-29`); validación en `access.service.ts:23-37`, `server-field-errors.service.ts:18-29`, `csrf.interceptor.ts:20-36`; logs seguros `global-error-handler.ts:22-24`; `localStorage` solo idioma (`language.service.ts:40-47`); login/sesión excluidos por `DESIGN-024:22`; nota Sonar S6268 en SEC-013 | `949be14` |
| 9 | Regresión (Bugfix) | n.a. | No aplica: Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | No aplica: Loop Feature | — |
| 11 | Documentación | ✅ | `git diff --stat b62e229..HEAD -- frontend/README.md` → 187 líneas añadidas; README documenta arranque, `verify`/`test`/`e2e`, `api:generate`, añadir idioma, proxy, i18n, errores/CSRF y seguridad (`frontend/README.md:7-28,78-120,144-187`); rutas/nombres nuevos presentes (`errors.<CODE>`, `X-XSRF-TOKEN`, `mailbox`/`mail-filters`, `api:generate`); sin cambios de API/backend | `949be14` |
| 12 | Operación | n.a. | Gate 12 no aplica: HIST-024 no añade artefactos de despliegue (`DESIGN-024` excluye Dockerfile/compose/CI/variables de entorno de imagen). Evidencia en **Operación**: diff fuera de `frontend/` y docs de diseño/ADR vacío; sin Dockerfile/compose/CI/`.env*` en `frontend/`; versiones fijadas exactas en `frontend/package.json`; `npm ci` + tres `npm run build:prod` con los 25 ficheros de salida y sus SHA-256 idénticos (802 174 bytes; warning de presupuesto 509,98 kB > 500 kB sin error); 0 secretos (`secret-scan.py --base origin/master`). Sin uso de `dind`. | `949be14` |
| 13 | Trazabilidad | ✅ | `docs/backlog/HIST-024.md` → `DESIGN-024` + `ADR-025` (`9bb8ac7`) → implementación/tests en 21 commits con `(HIST-024)` hasta `949be14` → `REPORT-024` → PR #16 OPEN «feat: Frontend Base (HIST-024)»; sin cambios en `backend/` | `949be14` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Sin hallazgos `DEP-` en devops (sin artefactos de despliegue; gate 12 no aplica). Informativo para `verify` (gate 7): `npm ci`/`npm audit` reporta 38 vulnerabilidades (24 moderadas, 14 altas, 0 críticas) en dependencias transitivas/build; salida en **Operación**. | — |
| SEC-011 | Media | Vulnerabilidades no críticas en dependencias (`npm audit`: 38 = 24 moderadas y 14 altas, 0 críticas; `npm audit --omit=dev`: 3 moderadas por `@jsverse/transloco` 7.0.0 → `glob`/`minimatch`); las altas están en dependencias de desarrollo/build (`@angular/cli` → `@modelcontextprotocol/sdk`/`pacote`/`semver`/`zod`, `@angular/build` → `beasties`/`css-what`/`domutils`/`htmlparser2`/`semver`/`undici`, `jsdom` → `parse5`, `playwright` <1.55.1, `postcss` ≤8.5.22, `tar`, `@vitest/mocker`). Las correcciones con `npm audit fix --force` exigen saltos mayores fuera de ADR-025 (Angular 22.3.2, Transloco 8.4.1, Playwright 1.66.1, jsdom 31.3.0, postcss 8.5.35, `@vitest/coverage-v8` 4.1.12). | No bloquea (gate 7: 0 críticas; 14 altas solo en dev/build). Acción planificada: mantener versiones fijadas, actualizar parches compatibles y evaluar saltos mayores con nuevo ADR; reejecutar `npm audit`/OSV en próximas iteraciones. |
| SEC-012 | Baja | Dependencias desactualizadas sin vulnerabilidad crítica: `npm outdated` lista 29 paquetes con versión mayor posterior (Angular 21.2.25 → 22.3.4, Material/CDK 21.0.0 → 22.3.5, `@jsverse/transloco` 7.0.0 → 8.4.1, Playwright 1.50.0 → 1.66.1, ESLint 9.0.0 → 10.17.0, TypeScript 5.9.3 → 7.1.2, Vitest 4.1.11 → 5.1.2, etc.); versiones fijadas por ADR-025. | Acción planificada: mantener versiones fijas de ADR-025 y planificar actualizaciones mayores en historia de deuda técnica. |
| SEC-013 | Baja | SonarQube `typescript:S6268` (BLOCKER) en `frontend/src/app/core/icons/app-icons.service.ts:39`: `sanitizer.bypassSecurityTrustHtml(buildSvg(pathData))` (1 issue abierto; `vulnerabilities=1`). El valor procede de `ICON_PATHS` constante interna (`app-icons.service.ts:7-24`) sin entrada de usuario, por lo que no hay vector XSS actual; es defensa en profundidad. | Acción planificada: revisar/aceptar en G2 o sustituir por SVG estáticos con `addSvgIcon`/assets para eliminar el bypass; no bloquea. |
| REV-024 | Media | PR #16 desactualizada respecto a la rama: `gh pr view 16` (`headRefOid`), `git branch -vv` y `git rev-parse origin/feature/HIST-024-frontend-base` dan head `9bb8ac7` (solo `docs/design/DESIGN-024.md` y `docs/adr/ADR-025.md`); `feature/HIST-024-frontend-base` local está 20 commits por delante (`949be14`) y la descripción de la PR está vacía (no enlaza DESIGN ni REPORT; el título sí referencia HIST-024). | Acción planificada: antes de G2/merge, con confirmación de la persona, hacer push de los 20 commits, actualizar la descripción de la PR enlazando `DESIGN-024`/`REPORT-024` y solicitar revisión técnica de una persona distinta del autor. No bloquea la recomendación técnica del árbol local. |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-158 | Fijar Angular 21/Tailwind 4 puede arrastrar incompatibilidades o avisos OSV posteriores. | Media | Versiones fijadas y verificadas con OSV (control y 0 avisos); `package-lock.json`; revisión de avisos en dev/verify y actualización dentro de la línea 21.2.x si aparece un parche. | Pendiente de G2 |
| RSK-159 | `npm run api:generate` depende de que el backend `local` exponga `/v3/api-docs`. | Media | Código generado versionado para compilar sin backend; README con el orden de arranque del backend y regeneración; fallo explícito si la URL no responde. | Pendiente de G2 |
| RSK-160 | El catálogo `docs/api/error-codes.md` crece y las traducciones quedan desincronizadas. | Media | Prueba Vitest que extrae todos los códigos del documento y exige `errors.<CODE>` en `es` y `en`; fallback `UNKNOWN_CODE`. | Pendiente de G2 |
| RSK-161 | Desbordamiento horizontal o menú inutilizable a 360 px. | Media | Layout con `min-w-0`/flex y tabla que pasa a tarjetas; Playwright móvil 360 px comprueba `scrollWidth <= innerWidth`; axe en ambos proyectos. | Pendiente de G2 |
| RSK-162 | Refresco de CSRF en bucle o avisos/errores duplicados. | Media | `CsrfTokenService` single-flight, petición de refresco con contexto excluido, sin reintento automático de la mutación y `errorInterceptor` ignora `CSRF_TOKEN_INVALID`; pruebas con `HttpTestingController`. | Pendiente de G2 |
| RSK-163 | Uso indebido de `localStorage` con datos de sesión. | Baja | Solo se persiste la clave de idioma; ninguna prueba/implementación guarda tokens o datos de usuario; revisión en verificación/seguridad. | Pendiente de G2 |

Excepciones a estándares: ninguna solicitada (`EXC-` no hay). Los hallazgos SEC-011, SEC-012, SEC-013 y REV-024 se mantienen abiertos con severidad real y acción planificada, sin rebajarla.

## Desviaciones respecto al DESIGN

Ninguna cambia decisiones aprobadas en G1 (`DESIGN-024`/`ADR-025` sin cambios tras `9bb8ac7`: `git diff --stat 9bb8ac7..HEAD -- docs/design docs/adr` vacío); no reabre G1.

- **Regla ESLint real**: `frontend/eslint.config.js:22-23` usa `@angular-eslint/prefer-on-push-component-change-detection` (error), no el nombre `prefer-on-push-component-metadata` citado en `DESIGN-024` §1; cumple CA2/ADR-025 («OnPush obligatorio por regla ESLint»).
- **TypeScript 5.9.3** (`frontend/package.json:58`, `package-lock.json`) frente a 5.9.0 del DESIGN §1; permanece en la línea 5.9 estricta de ADR-025.
- **`@types/node` 22.20.8** en `devDependencies` (`frontend/package.json:49`) para specs que leen ficheros con `node:fs` (catálogo de errores); solo pruebas.
- **Overrides de dependencias** (`frontend/package.json:32-38`): `tailwindcss`/`@tailwindcss/node`/`@tailwindcss/oxide` 4.0.0, `lightningcss` 1.29.1 y `vite` 7.3.8 para fijar transitivas y eliminar la vulnerabilidad de `vite` (gate 7; `npm ls vite` → 7.3.8).
- **`proxy.conf.json` y `environment*.ts` en el scaffold**: ya previstos en `DESIGN-024` §1 y §7; solo contienen `http://localhost:8080` y `production: false/true`, sin secretos.
- **Plantillas propias `frontend/ng-openapi-gen-templates/`** (`ng-openapi-gen.json:5`) para ng-openapi-gen 0.50.0 (`module: false`); regeneración verificada idéntica al cliente versionado; no existe `scripts/api-generate.*`: el script es `npm run api:generate` en `package.json`, como prevén DESIGN §2/§7 (la tabla de Componentes citaba ese fichero como posible).
- **Iconos SVG locales con `AppIconsService`** (`frontend/src/app/core/icons/app-icons.service.ts`) registrados en `MatIconRegistry` (Material) en lugar de fuente externa; contraste corregido para axe (`16abf44`). El `bypassSecurityTrustHtml` sobre la constante interna es el origen de SEC-013.
- **Ajustes de workers para contenedores**: `frontend/vitest.config.ts:5` `maxWorkers: 2` y `frontend/playwright.config.ts:6` `workers: 1`; no cambian pruebas, cobertura ni umbrales.
- **Helper de pruebas y clave i18n**: `frontend/src/testing/transloco-testing.ts` (solo tests) y clave `shared.dialog.conflictTitle` en `es`/`en` (`public/i18n/*/shared.json`) para el diálogo de `OPTIMISTIC_LOCK_CONFLICT`; sin cambio funcional.
- **Helper de menú**: `MENU_CONFIG`/`MENU_CONFIG_TOKEN`, `MenuService` y `MenuComponent` (`frontend/src/app/core/menu/`) materializan la tabla código→ruta/icono/grupo y el `computed()` del grupo de DESIGN §4; seis módulos en `maintenance` y grupo oculto si vacío.
- **Presupuesto de `build:prod`**: warning `Initial total 509.98 kB` > 500 kB; el máximo de error es 1 MB (`frontend/angular.json:63-68`), por lo que el build termina exit 0 e informativo según FRAMEWORK §4.
- **Artefactos sin seguimiento**: `frontend/.scannerwork/` (y `backend/.sonar/`) son salida de Sonar; no están versionados ni deben entrar en commits (`git status`/`repo-state.py`: 4 sin seguimiento, incluido `docs/reports/REPORT-024.md`).

## Trazabilidad y PR

- **Origen**: `docs/backlog/HIST-024.md` (CA1–CA18; prioridad Alta; dependencias HIST-011/012/017).
- **DESIGN**: `docs/design/DESIGN-024.md` (G1 aprobado; commit `9bb8ac7`; sin modificaciones posteriores).
- **ADR**: `docs/adr/ADR-025.md` (mismo commit `9bb8ac7`; stack, versiones, generador, i18n y pruebas).
- **Código y tests**: rama `feature/HIST-024-frontend-base`, base `b62e229` (`origin/master`), 21 commits hasta `949be14`, todos con formato `tipo: descripción (HIST-024)` (feat/fix/test/chore/docs) y sin cambios en `backend/`; 241 ficheros en `frontend/` (+24539), 31 specs Vitest y `frontend/e2e/smoke.spec.ts` (Playwright+axe). Diff verificado `949be14..HEAD` en `backend/src`, `backend/pom.xml`, `frontend/src`, `frontend/package.json`: vacío.
- **REPORT**: `docs/reports/REPORT-024.md` (en árbol de trabajo, sin commit; lo commiteará `architect` al registrar G2). Gates 1–8, 11 y 13 ✅; 9, 10 y 12 no aplican; hallazgos abiertos 0/0/2/2.
- **PR #16**: https://github.com/LuisMiguel/app-house-lite/pull/16 — estado `OPEN`, autor `LuisMiguel`, título `feat: Frontend Base (HIST-024)` (referencia al origen), base `master`, `mergeStateStatus` `CLEAN`, sin checks reportados (`gh pr checks`: no checks reported), **sin revisores asignados (`reviewRequests: []`) ni reviews (`reviews: []`)**; no hay revisor técnico distinto del autor. Head remoto `9bb8ac7` frente a HEAD local `949be14`: la rama remota está 20 commits por detrás y la PR solo muestra `DESIGN-024` y `ADR-025`; descripción vacía (REV-024). Antes del merge hace falta push + actualización de la PR con enlace a `REPORT-024` + revisión técnica de persona distinta del autor (`git.md`).
- **Gate 13**: cadena local origen → DESIGN/ADR → commits/tests → REPORT → PR #16 completa; el eslabón PR↔código queda pendiente de push (REV-024 Media).

## Operación (solo si aplica)

**No aplica gate 12** por no existir artefactos de despliegue nuevos en HIST-024 (`DESIGN-024` excluye Dockerfile, compose, CI y variables de entorno de imagen). Medido el 2026-12-26 sobre `feature/HIST-024-frontend-base`, HEAD `949be14` (`949be1403c302ff765b42c941225d6f0e6a34047`), en el entorno de agente con Node `v22.24.0` y npm `10.9.9`; sin usar `dind` (`DOCKER_HOST` sin cambios).

### Evidencia de no aplicabilidad (estática)

- `git diff --name-only b62e229..HEAD -- . ':!frontend' ':!docs/design/DESIGN-024.md' ':!docs/adr/ADR-025.md'` → sin salida (0 ficheros); no cambian `docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`, `.env.example`, CI ni `backend/`.
- `glob` de `frontend/{Dockerfile,docker-compose*,.dockerignore,*.ya?ml,.github/**}` → 0 ficheros; `git ls-files frontend` no lista Dockerfile, compose, workflows ni `.env*`.
- `frontend/package.json:19-60` fija versiones exactas (sin `latest` ni rangos) y `packageManager` npm `10.9.9`; `frontend/proxy.conf.json:3,8,13,18` y `frontend/ng-openapi-gen.json:2` solo referencian `http://localhost:8080`.
- `frontend/src/environments/environment.ts:1-3` y `frontend/src/environments/environment.production.ts:1-3` solo contienen `production: false`/`production: true`; sin URLs, credenciales ni secretos.

### Secretos en `frontend/`

- `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados (que no son ejemplo): 0`, `secretos confirmados (patron de token): 0`, `a revisar (clave con valor literal): 0`, `lint en lineas anadidas: 0`.
- `grep` en `frontend/src` de tokens (`AKIA…`, `ghp_…`, `AIza…`, `-----BEGIN … PRIVATE KEY-----`, etc.) y de asignaciones `password=`/`secret=`/`apiKey=`/`clientSecret=` → 0 coincidencias.
- `frontend/package-lock.json` solo contiene URLs del registro npm; sin credenciales.

### Build de producción reproducible

- `time npm ci` en `frontend/` → exit 0; `added 769 packages, and audited 770 packages in 24s`; `real 0m24.345s`, `user 0m19.540s`, `sys 0m23.554s`. Árbol de trabajo sin ficheros modificados después (`git ls-files`/`repo-state.py`: 0 modificados).
- `time npm run build:prod` (build 1, tras `npm ci`) → exit 0; `Application bundle generation complete. [14.442 seconds]`; `real 0m16.383s`, `user 0m13.759s`, `sys 0m2.597s`; `Initial total 509.98 kB`; warning `bundle initial exceeded maximum budget. Budget 500.00 kB was not met by 9.98 kB with a total of 509.98 kB` (sin error; el presupuesto de error es 1 MB, `frontend/angular.json:67`).
- `time npm run build:prod` (build 2) → exit 0; `[14.537 seconds]`; `real 0m16.635s`, `user 0m14.325s`, `sys 0m2.579s`; mismos ficheros y aviso de 509,98 kB.
- `time env CI=true npm run build:prod` (build 3) → exit 0; `[17.929 seconds]`; `real 0m19.795s`, `user 0m39.453s`, `sys 0m5.080s`; mismos ficheros y aviso de 509,98 kB.
- `find dist -type f -exec sha256sum {} +` en los tres builds → 25 ficheros idénticos; p. ej. `main-ES2KOV6I.js` `1ffa9dc43dfef370cb02d8c629b72b2acd71e6d45e82e5463e78e2e71eb086d7`, `styles-UGWW5NF4.css` `d77a7cdf7c87ff1e51f2f1a40027c330ac9b40deed7b0c9bd4bff688885db951`, `index.html` `d62cf84102eb23c9c3e1e017b41a41c03b881f6f2878e9258f454942f5dcd5cd`. `du -sb dist/app-house-lite-frontend` → `802174` bytes.
- Informativo fuera de gate 12 (gate 7 corresponde a verify): `npm ci` y `npm audit` (exit 1) reportan `38 vulnerabilities (24 moderate, 14 high)` y 0 críticas en dependencias transitivas/build (`postcss`, `playwright`, `undici`, `@modelcontextprotocol/sdk`, `tar`, `@jsverse/transloco`→`glob`, entre otras); `npm audit --omit=dev` informa 3 moderadas (`@jsverse/transloco`→`glob`/`minimatch`).

## Detalle de verificación (solo valores medidos)

### Entorno y comandos ejecutados (commit `949be14`, rama `feature/HIST-024-frontend-base`)

- Node `v22.24.0`; npm `10.9.9`; sin backend modificado; sin `dind`.
- `npm run verify` en `frontend/` → exit 0: `eslint .` 0 errores; `ng test --configuration ci` (Vitest 4.1.11): 31 ficheros, 129/129 tests, 0 fallidas, cobertura V8; `ng build --configuration production`: exit 0, `Application bundle generation complete [16.369 seconds]`, `Initial total 509.98 kB` y warning `bundle initial exceeded maximum budget. Budget 500.00 kB was not met by 9.98 kB with a total of 509.98 kB` (warning; máximo de error 1 MB en `frontend/angular.json:63-68`; informativo según FRAMEWORK §4 y `angular.md`).
- `PLAYWRIGHT_BROWSERS_PATH=/tmp/HIST-024/pw-browsers npm run e2e` en `frontend/` → 4/4 pruebas pasadas (proyectos `desktop-chromium` y `mobile-chromium`, 2 tests por proyecto; 26.1 s).
- `npx ng-openapi-gen -i /tmp/HIST-024/openapi.json -o /tmp/HIST-024/generated-check --templates ng-openapi-gen-templates --module false` → exit 0 («Generation ... finished with 53 models and 10 services»); `diff -r /tmp/HIST-024/generated-check frontend/src/app/core/api/generated` → sin salida (cliente generado reproducible e idéntico al versionado).
- `npm ls --depth=0` → versiones instaladas coinciden con `package.json`: Angular 21.2.25, Material/CDK 21.0.0, Tailwind 4.0.0, Transloco 7.0.0, Vitest 4.1.11, Playwright 1.50.0, ng-openapi-gen 0.50.0, TypeScript 5.9.3.

### Cobertura (gate 3)

Vitest V8 (`frontend/angular.json:104-123`, `coverageInclude: src/app/**/*.ts`, excluye `src/app/core/api/generated/**`, `app.config.ts`, `app.routes.ts` y `*.spec.ts`): **Statements 98.77 % (728/737) · Branches 97.85 % (501/512) · Functions 97.74 % (130/133) · Lines 99.26 % (538/542)**. Todo el código incluido es nuevo/modificado (no había código frontend en la base), por lo que esta es la cobertura de código nuevo; umbral ≥ 80 % cumplido en las cuatro métricas. La global del frontend coincide con esta medida; no hay backend modificado.

### Duplicación y calidad (gate 4)

- Escaneo: `/tmp/HIST-024/scanner/sonar-scanner-6.2.1.4610-linux-x64/bin/sonar-scanner -Dsonar.projectKey=app-house-lite-frontend -Dsonar.projectName=app-house-lite-frontend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.token="$SONAR_TOKEN" -Dsonar.sources=src -Dsonar.tests=e2e '-Dsonar.test.inclusions=src/**/*.spec.ts,e2e/**/*.spec.ts' '-Dsonar.exclusions=**/node_modules/**,dist/**,coverage/**,src/app/core/api/generated/**,ng-openapi-gen-templates/**,public/**'` → `ANALYSIS SUCCESSFUL`, SCM revision `949be1403c302ff765b42c941225d6f0e6a34047`; 47 ficheros indexados, 1 874 ncloc.
- MCP `sonarqube` (`app-house-lite-frontend`): Quality Gate `OK`; `duplicated_lines_density` **0.0 %** (0 líneas, 0 bloques, 0 ficheros); `bugs` 0; `code_smells` 0; `vulnerabilities` 1; `security_hotspots` 0; complejidad 241 y cognitiva 122 (informativas); `coverage` 0.0 % en Sonar (no se envió lcov; la cobertura del gate 3 es la de Vitest).
- Issues: 1 abierto, `typescript:S6268` BLOCKER en `frontend/src/app/core/icons/app-icons.service.ts:39` (`bypassSecurityTrustHtml` sobre SVG estático; ver SEC-013).

### Dependencias (gate 7)

- **Vulnerables:** `npm audit` → `38 vulnerabilities (24 moderate, 14 high)`, 0 críticas; `npm audit --omit=dev` → `3 moderate` (`glob` 9–13.0.7 y `minimatch` 7–11.0.7 vía `@jsverse/transloco` 7.0.0). Con `overrides.vite` 7.3.8 (`frontend/package.json:32-38`) no hay aviso de `vite`; `npm ls vite` → `vite@7.3.8 overridden` en `@angular/build` y `vitest`. Las correcciones automáticas requieren `--force` con saltos mayores (Angular CLI/build 22.3.2, Transloco 8.4.1, Playwright 1.66.1, jsdom 31.3.0, postcss 8.5.35, `@vitest/coverage-v8` 4.1.12). Registrado en SEC-011; gate 7 cumplido (0 críticas).
- **Desactualizadas (sin vulnerabilidad crítica):** `npm outdated` lista 29 paquetes con versión mayor disponible (Angular 21.2.25 → 22.3.4, Material/CDK 21.0.0 → 22.3.5, Transloco 7.0.0 → 8.4.1, Playwright 1.50.0 → 1.66.1, ESLint 9.0.0 → 10.17.0, TypeScript 5.9.3 → 7.1.2, Vitest 4.1.11 → 5.1.2, etc.); fijadas exactas por ADR-025. Registrado en SEC-012.

### Seguridad (gates 6-8)

- **Secretos (gate 6):** `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados ...: 0`, `secretos confirmados ...: 0`, `a revisar ...: 0`, `lint en lineas anadidas: 0`; `grep` de patrones de token/credenciales en `frontend/src` y `frontend/e2e` → 0 coincidencias; `grep` en `package*.json` solo `@inquirer/password` (dependencia npm del registro); `frontend/package-lock.json` solo URLs `https://registry.npmjs.org`; Sonar 0 security hotspots y ningún issue de secretos.
- **Datos sensibles y logs:** `GlobalErrorHandler` registra solo `{ name: safeErrorName(error) }` y muestra `errors.UNKNOWN_CODE` (`global-error-handler.ts:22-24`); `main.ts:5-7` solo registra el fallo de bootstrap; `NotificationService` traduce por código y nunca usa `body.message` (`notification.service.ts:14-29`); `localStorage` solo `app-house-lite.language` (`language.service.ts:40-47`); `environment.ts:1-3` y `environment.production.ts:1-3` solo contienen `production`; `proxy.conf.json:1-22` solo `localhost:8080`; sin secretos en repo.
- **Errores centralizados:** `app.config.ts:26-27` (`withInterceptors([errorInterceptor, csrfInterceptor])` y `{ provide: ErrorHandler, useClass: GlobalErrorHandler }`); `error.interceptor.ts:63-123` cubre 400/401/403/404/409/5xx/red/código desconocido; `csrf.interceptor.ts:54-85`; `global-error-handler.ts:18-25`.
- **Validación y autenticación:** `AccessService` filtra `active === true` y roles `READER|ADMIN` (`access.service.ts:23-37`); `ServerFieldErrorsService` valida `field`/`code` y control (`server-field-errors.service.ts:18-29`); CSRF restringe a mutaciones same-origin `/api/v1/` (`csrf.interceptor.ts:20-36`); `LanguageService` valida idioma persistido (`language.service.ts:15-17,40-43`); login/sesión excluidos por `DESIGN-024` (línea 22); `AccessService` es solo comodidad UI y la seguridad queda en backend (`DESIGN-024`, línea 88); `401` emite `SessionExpiryService.notifyExpired()` (`error.interceptor.ts:75-76`).
- **Sonar `S6268`:** `bypassSecurityTrustHtml` sobre `ICON_PATHS` constante (`app-icons.service.ts:7-24,39`), sin entrada externa; registrado SEC-013.

### Criterios de aceptación CA1–CA18 (gate 5)

| CA | Resultado | Evidencia |
|---|---|---|
| 1 | ✅ | `npm run verify` exit 0: lint + 129 Vitest + cobertura ≥80 % + `build:prod`. |
| 2 | ✅ | Angular 21.2.25 y standalone/OnPush/signals: `package.json:20-30`, `eslint.config.js:21-23`, `access.service.ts:17-67`, `menu.service.ts:30-62`; carpetas `core/`, `shared/`, `features/`. |
| 3 | ✅ | Tema único Material (`styles.scss:13-23`), Tailwind sin preflight (`styles.scss:3-6`, `.postcssrc.json:1-5`); Reactive Forms tipados (`@angular/forms` en `server-field-errors.service.ts:2-3,13-43`, pruebas con `FormControl`/`FormGroup` `server-field-errors.service.spec.ts:2,15-17`, `error.interceptor.spec.ts:12,91-93`), sin formularios untyped. |
| 4 | ✅ | Layout responsive (`main-layout.component.ts:28-61,101-127`, `viewport.service.ts:5-21`); `main-layout.component.spec.ts:73-140`; e2e `smoke.spec.ts:48-75` verifica side/over y `scrollWidth <= innerWidth` a 360 px. |
| 5 | ✅ | Menú desde `GET /api/v1/me/modules` (`users.service.ts:400`, `access.service.ts:39-49`), configuración `menu-config.ts:23-45`, filtro ruta activa/rol `menu.service.ts:30-62`; pruebas `menu.service.spec.ts:41-144`, `access.service.spec.ts:36-74`. |
| 6 | ✅ | Seis módulos en grupo `maintenance` y grupo oculto vacío (`menu-config.ts:19-45`, `menu.service.ts:51-58`; `menu.service.spec.ts:100-110`); rutas padre `mailbox`/`mail-filters` (`app.routes.ts:40-51`; `app.routes.spec.ts:85-92`). |
| 7 | ✅ | `AccessService` signals/computed, `role`/`canRead`/`canWrite`, `NO_ACCESS`, `reload()` (`access.service.ts:17-67`; `access.service.spec.ts:28-105`). |
| 8 | ✅ | Generador `api:generate` (`package.json:16`, `ng-openapi-gen.json:1-6`), carpeta `core/api/generated/` versionada, excluida de lint/cobertura (`eslint.config.js:13`, `angular.json:108`); regeneración a `/tmp/HIST-024/generated-check` reproduce idéntico el cliente (`diff -r` vacío); README `78-99`. |
| 9 | ✅ | `csrf.interceptor.ts:16-18,30-36,67-73,76-84`, `csrf-token.service.ts:9-11,19-54`; pruebas `csrf.interceptor.spec.ts:69-165`, `csrf-token.service.spec.ts:34-94`. |
| 10 | ✅ | `error.interceptor.ts:24-123` (401→`SessionExpiryService`, 403/404→rutas, 400→`ServerFieldErrorsService`, 409/`code` traducido, 5xx/red genéricos, desconocido `UNKNOWN_CODE`, nunca `body.message`, `OPTIMISTIC_LOCK_CONFLICT` con recarga); pruebas `error.interceptor.spec.ts:90-298`; `notification.service.ts:14-29`; `global-error-handler.ts:18-25`. |
| 11 | ✅ | `EditVersionService` (`edit-version.service.ts:11-41`); pruebas `edit-version.service.spec.ts:13-55`. |
| 12 | ✅ | `page-header`, `confirm-dialog`, `data-table` paginada tabla→tarjetas (`data-table.component.ts:35-192`, pruebas `data-table.component.spec.ts:59-175`) y estados carga/vacío/error (`shared/ui/states/*`, specs). |
| 13 | ✅ | Transloco es/en con ficheros por feature (`feature-transloco-loader.ts:6-22`, `public/i18n/{es,en}/{errors,menu,layout,shared}.json`), `LanguageService` (`language.service.ts:4-53`), selector (`language-selector.component.ts`), pipes (`localized-date.pipe.ts:9-29`, `localized-number.pipe.ts:9-21`), prueba catálogo `translation-catalog.spec.ts:75-169`; plantillas sin texto fijo visible (solo códigos 403/404). |
| 14 | ✅ | `proxy.conf.json:1-22` same-origin a `localhost:8080`; `environment.ts:1-3` y `environment.production.ts:1-3` sin URLs ni secretos. |
| 15 | ✅ | `playwright.config.ts:20-37` dos proyectos; `e2e/smoke.spec.ts:27-99` mock `GET /api/v1/me/modules`, menú, overflow 360 y axe; ejecución 4/4 tests (desktop/mobile) y 0 violaciones graves/críticas. |
| 16 | ✅ | Vitest: 129 tests en 31 ficheros (AccessService, menú, interceptores, componentes compartidos); cobertura 98.77/97.85/97.74/99.26 ≥ 80 %. |
| 17 | ✅ | `frontend/README.md` (187 líneas nuevas): arranque, scripts/`verify`/`test`/`e2e`, `api:generate`, arquitectura, i18n/añadir idioma, proxy, errores/CSRF y seguridad (`README.md:7-28,78-120,144-187`). |
| 18 | ✅ | `secret-scan.py --base origin/master` 0; grep de secretos en `src`/`e2e` 0; `package*.json` sin credenciales; `environment*.ts` sin secretos. |

### Notas

- `DESIGN-024` §1 cita TypeScript 5.9.0; `package.json:58` y `package-lock.json` fijan `5.9.3` (línea 5.9, coherente con ADR-025 «TypeScript 5.9 estricto»); no cambia decisiones de diseño.
- `frontend/.scannerwork/` (`.sonar_lock`, `report-task.txt`) queda sin seguimiento como artefacto del escaneo Sonar; no debe commitearse.
- Operación (devops): sección medida en `949be14` = HEAD; `git diff --stat 949be14..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore .env.example frontend/Dockerfile` vacío; sin retorno a devops.

## Historial

- it.1 (2026-12-26): verify — gates 1–8, 11 y 13 ✅ (0 fallos); 129/129 Vitest, 4/4 Playwright, cobertura 98.77 % statements / 99.26 % lines, duplicación 0.0 %, 0 secretos, 0 vulnerabilidades críticas; hallazgos abiertos C/A/M/B = 0/0/1/2 (SEC-011 Media, SEC-012 Baja, SEC-013 Baja); RESULTADO: OK.
- it.2 (2026-12-26): G2 — **Aprobado** por persona distinta de quien generó el cambio; observaciones SEC-011/SEC-012/SEC-013/REV-024 aceptadas con acción planificada y riesgos RSK-158–RSK-163 aceptados. Sin push ni merge (acción de la persona).
