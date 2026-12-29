# DESIGN-035

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Incorporar al frontend los controles de calidad y seguridad equivalentes al backend: Node fijado y build reproducible con `npm ci`, SonarQube con cobertura de Vitest, auditoría de dependencias (`npm audit` y OSV sobre el lockfile), contrato OpenAPI canónico con comprobación del cliente generado y comprobación de accesibilidad con Playwright+axe. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño; tras tu respuesta se ejecuta `dev → devops → verify → review` hasta G2 sin parar. |
| **Qué cambia** | `frontend/`: `.nvmrc`, `package.json`/`package-lock.json` (engines y resolución de dependencias vulnerables), `angular.json` (informe `lcov`), `sonar-project.properties`, `ng-openapi-gen.json`, script de comprobación del cliente, nueva spec Playwright de accesibilidad y README. Raíz: `scripts/osv-check-npm.py`, `docs/api/openapi.json` (nuevo snapshot canónico), `docs/adr/ADR-028.md`. Sin cambios funcionales, de API, de backend, de datos ni de despliegue. |
| **Riesgos que aceptas** | RSK-231 (actualizar dependencias rompa compatibilidad o build; se valida con `verify`/`e2e`/OSV), RSK-232 (deriva del snapshot OpenAPI o `servers` dependiente de host; normalización y `api:check`), RSK-233 (QG de Sonar por ruta de cobertura o issues nuevos; configuración versionada y medidas en verify), RSK-234 (fijar Node 22.24.0 incompatibilidad de entorno; alineado con Dockerfile y documentado), RSK-235 (axe en pantallas no cubiertas; spec determinista y corrección solo de accesibilidad), RSK-236 (falso negativo/positivo en el parser del lockfile OSV; control positivo y casos de prueba). |
| **Te señalo** | `ADR-028` (snapshot OpenAPI canónico y pipeline de calidad/seguridad del frontend). No se fijan versiones nuevas de paquetes npm en este diseño: `dev` actualiza las dependencias vulnerables y verifica con OSV (`querybatch` con control `log4j-core:2.14.1`) y `npm audit` antes de commitear. Node se fija a `22.24.0`, ya usado por `frontend/Dockerfile` (`node:22.24.0-alpine`); npm `10.9.9` ya está en `packageManager`. Sin excepciones previstas ni ampliación del alcance de los CA. Herramienta `subagent` disponible: no necesitas lanzar etapas manualmente. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Luis Miguel — Product Owner · 2026-12-28 · **Aprobado** |

## Metadatos

Origen: `docs/backlog/HIST-035.md` (Prioridad Media; dependencia HIST-024) · Loop: Feature · Modo: Completo · PR: pendiente (se abrirá tras el primer commit de `dev`, rama `feature/HIST-035-frontend-quality-security`) · ADR: `ADR-028` · Fecha: 2026-12-28

## Alcance

**Incluido:** configuración versionada de SonarQube para `frontend/` con informe de cobertura Vitest; escaneo de dependencias con `npm audit` y OSV sobre `frontend/package-lock.json` (script con control positivo); versiones fijadas de Node y reproducibilidad con `npm ci`/`package-lock.json`; comprobación de que el cliente generado coincide con `docs/api/openapi.json`; comprobación documentada de accesibilidad con Playwright+axe en las pantallas existentes; actualización de `frontend/README.md` y de los scripts/ficheros de configuración necesarios; resolución de las vulnerabilidades altas/críticas actuales del frontend.
**Excluido:** cambios funcionales de la aplicación, cambios de API/OpenAPI del backend, cambios de modelo de datos o migraciones, CI/CD, secretos, cambios de `docker-compose.yml`, `frontend/Dockerfile`, `backend/` o despliegue de nuevas imágenes/versiones.

## Situación actual · Línea base

- **Ready:** origen, alcance, prioridad, dependencia HIST-024 y siete criterios de aceptación están en `docs/backlog/HIST-035.md`. Sin bloqueos de Ready ni preguntas abiertas. HIST-024 ya dejó el frontend Angular 21 con Vitest, Playwright+axe y `npm run verify`.
- **Node/build:** `frontend/Dockerfile` usa `node:22.24.0-alpine` (tag + digest) y ejecuta `npm ci` y `npm run build:prod`; `package.json` fija `packageManager: npm@10.9.9` y `package-lock.json` (lockfileVersion 3) está versionado. Faltan `.nvmrc` y `engines` en `package.json`; por tanto la versión de Node no está fijada para desarrollo/local fuera de la imagen.
- **Dependencias:** el estado reportado en `docs/reports/REPORT-028.md` y `REPORT-029.md` (mediciones reproducidas de la base actual, manifiestos sin cambios desde entonces) es `npm audit`: 36 vulnerabilidades (24 moderadas, 12 altas, 0 críticas); `npm audit --omit=dev`: 3 moderadas (vía `@jsverse/transloco` → `glob`/`minimatch`), 0 altas/críticas. El CA2 exige 0 avisos de nivel alto o superior y 0 avisos OSV sobre el lockfile. No existe todavía script de OSV para `package-lock.json`: `scripts/osv-check.py` solo consume listados Maven.
- **SonarQube:** no hay configuración versionada de SonarQube en el repositorio. Los análisis de `REPORT-027.md`/`REPORT-029.md` usaron el proyecto `app-house-lite-frontend` con `sonar-scanner` y parámetros pasados por línea de comandos, no reproducibles desde el repo. `frontend/angular.json` genera informes `text`, `html` y `json-summary`, pero no configura `lcov` como reporter; la ruta `coverage/app-house-lite-frontend/lcov.info` no está garantizada por configuración versionada. En `REPORT-027.md` el Quality Gate quedó `OK` con `new_coverage` 96,9 %, pero existía un issue preexistente `typescript:S6268` en `core/icons/app-icons.service.ts:40` fuera del código nuevo.
- **Contrato OpenAPI / cliente:** `docs/api/openapi.json` **no existe** en el repositorio. `frontend/ng-openapi-gen.json` apunta a `http://localhost:8080/v3/api-docs` (backend local arrancado), por lo que la generación no es reproducible sin backend. El cliente generado está versionado en `frontend/src/app/core/api/generated/**` (no se edita a mano) pero no hay comprobación automática contra un contrato canónico.
- **Accesibilidad:** `@axe-core/playwright` y `axe-core` están versionados y varios `e2e/*.spec.ts` (humo, módulos, grupos, usuarios, registros, cuentas y mensajes de correo, filtros y ejecuciones) ya ejecutan `AxeBuilder` y exigen 0 violaciones `serious`/`critical`. No hay comprobación axe en la pantalla de login ni en las páginas 403/404, no existe un comando dedicado de accesibilidad y el README no documenta la comprobación como gate de accesibilidad.
- **Documentación:** `frontend/README.md` describe arranque, scripts, `npm run verify`, `api:generate`, e2e y seguridad, pero no documenta Node fijado, SonarQube (lcov/token por entorno), escaneo de dependencias (`npm audit`/OSV) ni `api:check`. El texto de prerrequisitos admite cualquier Node compatible con Angular 21 (`^20.19.0 || ^22.12.0 || >=24.0.0`) en lugar de la versión fijada.

## Solución (Completo)

### 1. Reproducibilidad del build y versiones fijadas (CA3)

- Crear `frontend/.nvmrc` con `22.24.0` y declarar en `frontend/package.json` `engines` con `node: "22.24.0"` y `npm: "10.9.9"` (alineado con `packageManager` y `frontend/Dockerfile` `node:22.24.0-alpine`). No se cambia la imagen ni el `Dockerfile`.
- Mantener `frontend/package-lock.json` versionado (lockfileVersion 3) y `npm ci` como método de instalación reproducible en desarrollo, README, `Dockerfile` y verificación; no se introduce `npm install` ni instalación sin lockfile. `npm ci` debe seguir funcionando con Node 22.24.0 y el lockfile resultante de la actualización de dependencias de la sección 2.
- Actualizar los prerrequisitos del README para indicar Node `22.24.0` y npm `10.9.9` (nvm/`.nvmrc` o instalación equivalente), sin fijar una política de `engine-strict` que impida trabajar en otros entornos autorizados.

### 2. Seguridad de dependencias (CA2)

- Actualizar `frontend/package.json` y `frontend/package-lock.json` (versiones directas y, si hace falta, `overrides` para transitivas) hasta que:
  - `npm audit --audit-level=high` devuelva 0 vulnerabilidades de nivel alto o crítico;
  - OSV sobre todas las entradas de `frontend/package-lock.json` devuelva 0 avisos.
- Las actualizaciones se limitan a parches/versiones compatibles con Angular 21.2.x, Material/CDK 21.0.0, Tailwind 4.0.0, Vitest 4.1.11 y Playwright 1.66.1 ya fijados; no se cambia de línea de Angular ni se introducen dependencias nuevas. Si una vulnerabilidad no tiene versión corregida compatible, se documenta como excepción justificada (paquete, versión, ID OSV/CVE, motivo, impacto, mitigación y acción planificada) en el README y en el REPORT, sin ampliar el alcance funcional; el resto debe quedar a 0.
- Antes de fijar cada versión actualizada, `dev` consulta versiones disponibles y verifica las versiones resultantes con OSV en una llamada `POST https://api.osv.dev/v1/querybatch` que incluya como primera consulta el control `org.apache.logging.log4j:log4j-core` `2.14.1` (Maven), que debe devolver avisos; si el control sale vacío, la consulta no es fiable y no se acepta el resultado. Tras actualizar, ejecutar `npm ci`, `npm run verify`, `npm run e2e` y `npm audit --audit-level=high`.
- Crear `scripts/osv-check-npm.py` (Python 3, solo biblioteca estándar, sin secretos):
  - entrada por defecto `frontend/package-lock.json` (o ruta por argumento);
  - parsea `packages` de lockfile v3, deriva el nombre del paquete desde la ruta `node_modules/...` (incluidos paquetes con ámbito y anidados) y su `version`, ignora entradas sin versión (enlaces/workspaces locales), deduplica `(nombre, versión)` y ordena de forma determinista;
  - envía las consultas a `POST https://api.osv.dev/v1/querybatch` con la **primera** consulta de control `{"package":{"ecosystem":"Maven","name":"org.apache.logging.log4j:log4j-core"},"version":"2.14.1"}`; si hay más de 999 consultas, trocea en lotes respetando el máximo de 1000 por lote del API y mantiene el control en el primer lote;
  - imprime número de paquetes únicos, resultado del control y avisos por paquete/ID (nunca valores de entorno ni secretos); devuelve código 2 si el control no devuelve avisos (consulta no fiable), 3 si hay avisos distintos del control y 0 solo si el control es positivo y hay 0 avisos;
  - documenta en el README y en el REPORT la evidencia de ejecución (control con avisos, recuento de paquetes, 0 avisos). El script se prueba con el lockfile real y, en la evidencia de dev/verify, con un caso que detecte un aviso conocido o con el control; no se versiona ningún lockfile con vulnerabilidades conocido como fixture si contiene secretos.

### 3. SonarQube para `frontend/` (CA1)

- Versionar `frontend/sonar-project.properties` con la configuración del proyecto ya usado en el repositorio (`sonar.projectKey=app-house-lite-frontend`, `sonar.projectName=app-house-lite-frontend`):
  - `sonar.sources=src`
  - `sonar.tests=src,e2e`
  - `sonar.test.inclusions=src/**/*.spec.ts,e2e/**/*.spec.ts`
  - `sonar.exclusions=**/node_modules/**,dist/**,coverage/**,src/app/core/api/generated/**,ng-openapi-gen-templates/**,public/**`
  - `sonar.javascript.lcov.reportPaths=coverage/app-house-lite-frontend/lcov.info`
  - `sonar.sourceEncoding=UTF-8`
  - Sin `sonar.token` ni credenciales en el fichero; el token se pasa por entorno (`-Dsonar.token="$SONAR_TOKEN"` o `SONAR_TOKEN`) y nunca se imprime.
- Añadir `lcov` a `coverageReporters` en `frontend/angular.json` para que `npm run test:ci` produzca siempre `coverage/app-house-lite-frontend/lcov.info` que consume Sonar. Mantener los umbrales globales actuales (80 % statements/branches/functions/lines) y las exclusiones de código generado.
- Documentar en `frontend/README.md` el comando de análisis desde `frontend/` (`sonar-scanner` con el host `http://sonarqube:9000`, token por variable de entorno y `sonar.working.directory` fuera del repo o `.scannerwork` ignorado) y que el Quality Gate debe pasar con `new_coverage >= 80 %` y sin violaciones nuevas. El análisis se ejecuta en `verify` con el MCP `sonarqube`/API y su evidencia se registra en el REPORT. Si la comprobación detecta issues nuevos en el código nuevo, se corrigen en `dev`; no se usa `sonar.exclusions` para ocultar código de aplicación.

### 4. Contrato OpenAPI canónico y cliente generado (CA5)

- Publicar `docs/api/openapi.json` como snapshot canónico del contrato OpenAPI 3.1 del backend: se obtiene de `/v3/api-docs` con el perfil `local` en `http://localhost:8080`, con `servers` normalizado a `http://localhost:8080` para que el resultado no dependa del host/puerto de ejecución, y formateado de forma determinista (UTF-8, JSON indentado, orden de claves estable). Este fichero es el contrato de referencia para el frontend; no se edita a mano.
- Cambiar `frontend/ng-openapi-gen.json` para que `input` sea `../docs/api/openapi.json` (fichero local, sin depender del backend arrancado) manteniendo `output: "src/app/core/api/generated"`, `module: false` y `templates: "ng-openapi-gen-templates"`. Regenerar con `npm run api:generate` y commitear el diff solo si el cliente versionado cambia; no se edita a mano `src/app/core/api/generated/**`.
- Añadir `frontend/scripts/check-openapi-client.mjs` (Node, sin dependencias nuevas) y el script npm `api:check`: regenera el cliente desde `docs/api/openapi.json` en un directorio temporal usando la misma configuración/plantillas (`module: false`, `ng-openapi-gen-templates`), normaliza finales de línea y compara de forma recursiva fichero a fichero con `src/app/core/api/generated/`; falla con código distinto de 0 si falta o sobra cualquier fichero o hay cualquier diferencia de contenido, e informa del diff sin modificar el árbol de trabajo. Limpia el directorio temporal siempre.
- Incluir `api:check` en `npm run verify` (ver sección 6) para que una diferencia entre el snapshot y el cliente versionado haga fallar la verificación. Documentar en el README cómo actualizar el contrato (`docs/api/openapi.json`) y regenerar el cliente cuando cambie el backend.

### 5. Accesibilidad con Playwright+axe (CA6)

- Añadir `frontend/e2e/a11y.spec.ts` como comprobación documentada y dedicada de accesibilidad sobre las pantallas existentes: login, home, 403, 404, listado y detalle de módulos, grupos, listado y detalle de usuarios, registros (accesos y auditoría), cuentas de correo, mensajes de correo, filtros de correo y ejecuciones de filtros, con API simulada con `page.route` (sin red externa) y datos mínimos; en cada pantalla ejecutar `AxeBuilder` y exigir 0 violaciones con impacto `serious` o `critical`, en `desktop-chromium` y `mobile-chromium`.
- Añadir el script npm `e2e:a11y` (`playwright test e2e/a11y.spec.ts`) y documentarlo en el README; `npm run e2e` sigue ejecutando toda la suite (incluida la nueva spec y las aserciones axe ya existentes en los demás specs). Si aparecen violaciones graves/críticas, se corrigen en `dev` sin cambios funcionales (semántica/roles/labels/foco/contraste) y se añaden/ajustan pruebas; no se rebaja el umbral ni se excluyen reglas de axe sin justificación registrada.

### 6. `verify`, documentación y secretos (CA4, CA7)

- `npm run verify` en `frontend/` queda: `lint` → `api:check` → `test:ci` (Vitest con cobertura y `lcov`) → `build:prod`. `verify` no ejecuta Playwright, SonarQube, `npm audit` ni OSV (requieren navegador/red/token y no son deterministas); esos comandos se documentan y se ejecutan en `verify`/`dev` según etapa.
- Actualizar `frontend/README.md` con: requisitos Node `22.24.0`/npm `10.9.9` y `.nvmrc`; `npm ci` como instalación; scripts y qué ejecuta cada uno; SonarQube (`sonar-project.properties`, `lcov`, token por entorno, Quality Gate y cobertura nueva); escaneo de dependencias (`npm audit --audit-level=high`, `python3 scripts/osv-check-npm.py frontend/package-lock.json`, control positivo y excepciones justificadas si las hay); `api:generate`/`api:check` y actualización de `docs/api/openapi.json`; accesibilidad (`npm run e2e:a11y` y `npm run e2e`); actualización segura de dependencias.
- Revisar que no se añaden secretos en ficheros de configuración, scripts, README ni `docs/api/openapi.json`; las únicas credenciales de calidad son variables de entorno (`SONAR_TOKEN`) y el README usa referencias a variables, nunca valores. El escaneo de secretos (`scripts/secret-scan.py --include-docs`) y los hotspots de Sonar forman parte de la evidencia de `verify`.

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `frontend/.nvmrc` (nuevo) | Fija Node `22.24.0`, alineado con `frontend/Dockerfile`. |
| `frontend/package.json`, `frontend/package-lock.json` | Añade `engines` (`node` 22.24.0, `npm` 10.9.9), actualiza versiones/overrides para eliminar vulnerabilidades altas/críticas y actualiza scripts (`api:check`, `e2e:a11y`; `verify` incluye `api:check`). |
| `frontend/angular.json` | Añade `lcov` a `coverageReporters` para SonarQube; mantiene umbrales de cobertura. |
| `frontend/sonar-project.properties` (nuevo) | Configuración versionada de SonarQube del proyecto `app-house-lite-frontend` con fuentes, tests, exclusiones y lcov de Vitest; sin token. |
| `frontend/ng-openapi-gen.json` | Entrada pasa a `../docs/api/openapi.json`; mismas opciones de generación. |
| `frontend/scripts/check-openapi-client.mjs` (nuevo) | Regenera el cliente en temporal y falla si no coincide fichero a fichero con `src/app/core/api/generated/**`. |
| `frontend/e2e/a11y.spec.ts` (nuevo) | Comprobación axe dedicada de todas las pantallas existentes en escritorio y móvil. |
| `frontend/README.md` | Documenta Node/build reproducible, scripts, SonarQube, `npm audit`/OSV, contrato OpenAPI/`api:check` y accesibilidad. |
| `docs/api/openapi.json` (nuevo) | Snapshot canónico del contrato OpenAPI del backend (`local`, `servers` normalizado). |
| `scripts/osv-check-npm.py` (nuevo) | Consulta OSV `querybatch` sobre `package-lock.json` con control positivo y salida distinta de 0 ante avisos/control fallido. |
| `docs/adr/ADR-028.md` (nuevo) | Decisión sobre snapshot OpenAPI canónico, generación reproducible y tooling de calidad/seguridad. |
| APIs / backend / datos / despliegue | Sin cambios: no se modifica contrato OpenAPI del backend, `backend/**`, `docker-compose.yml`, `frontend/Dockerfile`, migraciones ni datos. |

## Escalado (cinco condiciones evaluadas)

- API pública: **No** — no se cambian endpoints, DTOs ni el contrato OpenAPI del backend; se publica un snapshot documental del contrato existente.
- Modelo de datos: **No** — sin entidades, tablas ni migraciones.
- Seguridad: **Sí** — se añaden controles de cadena de suministro (OSV, `npm audit`, versiones fijadas, lockfile, `npm ci`), configuración de SonarQube y verificación de ausencia de secretos; no se añaden credenciales al repo.
- Más de un módulo: **Sí** — afecta a `frontend/` (configuración, scripts, pruebas, documentación), `docs/api/`, `docs/` y `scripts/` de la raíz; no cambia código de backend ni de otras features.
- Merece ADR: **Sí** → `ADR-028` (snapshot canónico `docs/api/openapi.json`, generación del cliente desde fichero local y política de tooling de calidad/seguridad del frontend).

Feature ⇒ Modo Completo. El orden estándar encaja: `dev` (tandas 1–2) → `devops` → `verify` → `review` → G2; no hay desviación de orden que requiera ADR adicional. No hay tarea de ficheros de despliegue porque el alcance excluye cambiarlos; `devops` valida el build de la imagen existente con el lockfile actualizado.

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-231 | La actualización de dependencias para cerrar `npm audit`/OSV rompa compatibilidad con Angular 21/Material/Tailwind/Vitest/Playwright o introduzca regresiones. | Media | Cambios acotados a versiones parche/compatibles y `overrides`; `npm ci`, `npm run verify` y `npm run e2e` en verde; OSV con control y `npm audit --audit-level=high`; si no hay corrección compatible, excepción justificada registrada y evaluada en G2. |
| RSK-232 | `docs/api/openapi.json` no sea reproducible o diverja del contrato real (incluido `servers` dependiente de host/puerto), causando un cliente desactualizado o falsos fallos de `api:check`. | Media | Snapshot obtenido de `/v3/api-docs` con perfil `local` en `http://localhost:8080`, `servers` normalizado y formato determinista; `api:check` regenera en temporal y compara byte a byte; `dev` verifica que la regeneración del cliente actual es idéntica; el README documenta el procedimiento de actualización. |
| RSK-233 | La ruta del informe lcov no coincida con la que genera Vitest/Angular o aparezcan issues nuevos que hagan fallar el Quality Gate de SonarQube. | Media | `lcov` añadido explícitamente a `coverageReporters`; `sonar.javascript.lcov.reportPaths=coverage/app-house-lite-frontend/lcov.info` en `sonar-project.properties`; análisis real con `sonar-scanner` en `verify` y comprobación de `new_coverage >= 80` y QG; issue nuevo se corrige en `dev` sin excluir código de aplicación. |
| RSK-234 | Fijar Node `22.24.0` en `.nvmrc`/`engines` no coincida con el entorno de quien desarrolla o con el de la imagen y bloquee `npm ci`. | Media | Alinear con `frontend/Dockerfile` (`node:22.24.0-alpine`) y `packageManager` npm `10.9.9`; README indica cómo usar la versión fijada; no se activa una política que impida instalar en entornos autorizados; `npm ci` verificado en dev/verify y en build de imagen por `devops`. |
| RSK-235 | La nueva spec de axe no cubra realmente todas las pantallas o revele violaciones preexistentes que requieran cambios fuera de alcance. | Media | Spec dedicada con mocks deterministas y rutas de todas las pantallas en ambos proyectos; umbral `serious`/`critical` del CA6; si aparece una violación, se corrige solo el defecto de accesibilidad (sin cambio funcional) y se documenta. |
| RSK-236 | El script OSV para `package-lock.json` parsee mal paquetes anidados/ámbito o dé 0 avisos con una consulta no fiable. | Media | Parseo desde `packages` de lockfile v3 con deduplicación `(nombre, versión)`; control obligatorio `log4j-core:2.14.1` como primera consulta con salida 2 si no devuelve avisos; lotes ≤999 consultas; evidencia de control positivo y avisos detectados en el lockfile real. |

## Plan y etapas

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | Fijar Node `22.24.0` en `frontend/.nvmrc` y `engines` en `frontend/package.json` (`node` 22.24.0, `npm` 10.9.9), alineado con `packageManager` y `Dockerfile`; confirmar que `package-lock.json` sigue versionado y `npm ci` funciona. | Frontend | 1 |
| 2 | Actualizar `frontend/package.json`/`package-lock.json` (directas y `overrides`) para dejar `npm audit --audit-level=high` en 0 (altas/críticas) y OSV del lockfile en 0 avisos, manteniendo compatibilidad Angular 21/Material/Tailwind/Vitest/Playwright; verificar con `npm ci`, `npm run verify` y `npm run e2e`; registrar excepciones justificadas si son inevitables. | Frontend | 1 |
| 3 | Crear `scripts/osv-check-npm.py` con control `log4j-core:2.14.1`, parseo de `package-lock.json` v3, lotes ≤999, salida sin secretos y códigos de salida por control/avisos; documentar su uso. | Transversal | 1 |
| 4 | Publicar `docs/api/openapi.json` desde `/v3/api-docs` del backend `local` con `servers` normalizado y formato determinista; cambiar `frontend/ng-openapi-gen.json` a `../docs/api/openapi.json` y regenerar/verificar que el cliente versionado no cambia (o commitear solo el diff generado). | Frontend/Documentación | 1 |
| 5 | Crear `frontend/scripts/check-openapi-client.mjs` y `npm run api:check` (regenera en temporal y falla ante cualquier diferencia/falta/sobra de ficheros); incluirlo en `npm run verify`; comprobar caso correcto y caso con diferencia. | Frontend | 1 |
| 6 | Añadir `lcov` a `frontend/angular.json` (`coverageReporters`), crear `frontend/sonar-project.properties` (fuentes, tests, exclusiones, lcov, sin token) y verificar que `npm run test:ci` genera el informe y que SonarQube analiza `frontend/` con Quality Gate OK y cobertura nueva ≥80 %. | Frontend | 2 |
| 7 | Añadir `frontend/e2e/a11y.spec.ts` con mocks deterministas para todas las pantallas existentes en escritorio/móvil y 0 violaciones `serious`/`critical`; script `e2e:a11y`; corregir solo defectos de accesibilidad si aparecen y ejecutar `npm run e2e`. | Frontend | 2 |
| 8 | Actualizar `frontend/README.md`: Node/npm fijados y `.nvmrc`, `npm ci`, scripts (`verify`, `api:check`, `e2e:a11y`), SonarQube/lcov/token por entorno, `npm audit`/OSV y excepciones, actualización de `docs/api/openapi.json` y cliente, accesibilidad y actualización de dependencias; revisar ausencia de secretos. | Frontend/Documentación | 2 |
| 9 | Cierre de `dev`: `npm ci`, `npm run verify` (incluye `api:check`), `npm run e2e`, `npm run e2e:a11y`, `npm audit --audit-level=high`, `python3 scripts/osv-check-npm.py frontend/package-lock.json`, análisis SonarQube y `secret-scan.py --include-docs`; recoger evidencias para `REPORT-035`. | Transversal | 2 |

Etapas: dev ✔ · devops: Sí (Feature; sin cambios en ficheros de despliegue: valida que `frontend/Dockerfile` con `node:22.24.0-alpine` y `npm ci` construye con el lockfile actualizado, sin secretos y como usuario no root; sin `dind` nuevo obligatorio salvo verificación del build) · verify ✔ · review ✔.

Orden estándar: `dev` (tandas 1→2) → `devops` → `verify` → `review` → G2. Si hay despliegue, qué mide devops: no hay despliegue nuevo ni cambios de imagen/Compose/entorno; mide que la imagen `frontend` existente construye con Node `22.24.0` y `npm ci` sobre el lockfile actualizado, usuario no root, ausencia de secretos y tamaño/tiempo de build (informativos), y confirma que no se tocaron `frontend/Dockerfile` ni `docker-compose.yml`.

## Trazabilidad

- **CA1** (SonarQube cubre `frontend/`, lcov de Vitest, QG pasa, cobertura nueva ≥80 %) → tareas 6, 9; sección 3; `frontend/sonar-project.properties`, `angular.json` (`lcov`), evidencia en `REPORT-035` (verify con MCP/API Sonar).
- **CA2** (`npm audit` alto+ 0 y OSV sobre `package-lock.json` 0 avisos con control positivo; excepciones justificadas) → tareas 2, 3, 9; sección 2; `scripts/osv-check-npm.py`, `package.json`/`package-lock.json`, README y REPORT.
- **CA3** (Node fijado `.nvmrc` y `engines`, `package-lock.json` versionado, build con `npm ci`) → tarea 1; sección 1; `.nvmrc`, `package.json`, `Dockerfile` existente, README.
- **CA4** (`npm run verify` con lint, pruebas con cobertura y build de producción; README documenta escaneos) → tareas 4–6, 8, 9; secciones 3–6; `package.json`, README.
- **CA5** (`api:generate` coincide con `docs/api/openapi.json`; diferencia falla) → tareas 4, 5, 9; sección 4; `docs/api/openapi.json`, `ng-openapi-gen.json`, `check-openapi-client.mjs`.
- **CA6** (Playwright+axe documentado, sin violaciones críticas ni graves en pantallas existentes) → tareas 7, 8, 9; sección 5; `e2e/a11y.spec.ts`, README, REPORT.
- **CA7** (ningún secreto en código ni configuración) → tareas 3, 5, 6, 8, 9; secciones 3–6; `secret-scan.py --include-docs`, revisión de `sonar-project.properties`/scripts/README y hotspots Sonar.

Origen `docs/backlog/HIST-035.md` (CA1–CA7) → `DESIGN-035` + `ADR-028` → tareas 1–9 (tandas 1–2) → pruebas/escaneos/documentación → `REPORT-035`.
