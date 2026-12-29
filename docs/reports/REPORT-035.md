# REPORT-035

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-035 (Calidad y seguridad de dependencias del frontend) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones** → sin retorno · Motivo: los 11 gates aplicables están cumplidos (1–8 y 11–13; 9–10 n.a.), CA1–CA7 verificados y la PR #29 en `a61d788` contiene implementación, tests, documentación y REPORT con la descripción actualizada (REV-034 cerrado; sin cambios de código/configuración/dependencias/despliegue desde `67bf62d`/`554fa02`). Quedan REV-035 (Media: falta revisión técnica por persona distinta del autor) y REV-037 (Baja: rango de commits desactualizado en el cuerpo de la PR); la persona ha indicado que **REV-035 se asume como excepción por equipo unipersonal** (pendiente de ratificar en esta decisión G2) y REV-037 tiene acción planificada al actualizar la PR |
| **Verificado (ver Gates)** | 11 de 11 gates aplicables cumplidos (1–8 y 11–13; 9–10 n.a.) · hallazgos abiertos: C/A/M/B = 0/0/1/1 (REV-035 Media asumida como excepción por equipo unipersonal pendiente de G2; REV-037 Baja con acción planificada; REV-034 y REV-036 cerrados) |
| **Debes mirar tú** | 1. **Ratificar la excepción REV-035 (Media):** el requisito de revisión técnica por persona distinta del autor (`FRAMEWORK.md` §2 y `git.md`) no puede cumplirse en un equipo unipersonal; se asume el riesgo con la evidencia de `verify` (11/11 gates, CA1–CA7, 818 tests, 200 e2e, Sonar QG OK, OSV/audit 0). · 2. **REV-037 (Baja):** actualizar el rango de commits del cuerpo de la PR a `3e75e5b..a61d788` (15) al tocar la PR, o aceptarlo como observación con esa acción planificada. · 3. Confirmar la desviación sin cambio funcional de `554fa02` (`audit-diff.ts`, 6 specs, `check-openapi-client.mjs`) y que `56117f4` (README: Vitest 4.1.12) cierra REV-036. · 4. No hay otras excepciones; RSK-231…RSK-236 se aceptaron en G1 y constan mitigados/verificados. |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | Luis Miguel — Product Owner · 2026-12-29 · distinto de quien generó el cambio: Sí (el cambio lo generan los agentes del Loop) · **Aprobado con observaciones** (se ratifica REV-035 Media como excepción por equipo unipersonal y REV-037 Baja con acción planificada de actualizar el rango de commits de la PR) |

## Metadatos

Origen: `docs/backlog/HIST-035.md` (Prioridad Media; dependencia HIST-024) · Loop: Feature (Modo Completo) · DESIGN: `docs/design/DESIGN-035.md` + `docs/adr/ADR-028.md` · PR: #29 `feat: Frontend Quality Security (HIST-035)` (OPEN; autor LuisMiguel; head `a61d788`; sin revisores asignados, revisiones ni comentarios; cuerpo actualizado con enlaces a `DESIGN-035.md`, `ADR-028.md` y `REPORT-035.md`, sin "Pendiente tanda 2") · Rama: `feature/HIST-035-frontend-quality-security` · Commit verificado: `67bf62d` (medidas reutilizadas: `git diff --stat 67bf62d..HEAD` solo `docs/reports/REPORT-035.md` y `frontend/README.md`) · Commit medido devops: `554fa02` · Iteraciones (dev 2, verify 1, devops 1, review 3) · Fecha: 2026-12-29

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `npm run verify` → `npm run build:prod`: OK, bundle inicial 562.79 kB (bajo el error de 1 MB; aviso informativo sobre presupuesto de 500 kB) | `67bf62d` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ 818/818 · 0 fallidas | `npm run verify` → `ng test --configuration ci`: 81 ficheros, 818/818 OK; `npm run e2e`: 200 passed, 2 skipped; `npm run e2e:a11y`: 28/28 | `67bf62d` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ 96.2 % nuevo (global informativa: 97.87 % stmts / 93.86 % branches / 97.67 % funcs / 97.81 % lines; Sonar 96.2 % global) | SonarQube API/MCP: `new_coverage=96.2` (6 474 líneas a cubrir, 161 sin cubrir); `coverage=96.2`, `line_coverage=97.5`, `branch_coverage=93.9`; umbral Vitest 80 % superado en las 4 métricas | `67bf62d` |
| 4 | Duplicación | ✅ 0.9 % (nuevo 0.34534 %) | SonarQube API/MCP: `duplicated_lines_density=0.9`, `new_duplicated_lines_density=0.34534` (umbral nuevo ≤3 %, global ≤5 %) | `67bf62d` |
| 5 | Criterios de aceptación | ✅ CA1–CA7 | Evidencia detallada por criterio en "Detalle de verificación" | `67bf62d` |
| 6 | Secretos | ✅ 0 | `python3 scripts/secret-scan.py --base origin/master --include-docs`: 0 confirmados, 0 `.env` versionados, 0 lint; 3 "a revisar" son falsos positivos documentales con la referencia `$SONAR_TOKEN` (`docs/design/DESIGN-035.md:65`, `docs/reports/REPORT-035.md:99`, `frontend/README.md:1062`); Sonar `security_hotspots=0`; grep sin secretos en `frontend/sonar-project.properties`, `frontend/scripts/*`, `scripts/osv-check-npm.py` | `67bf62d` |
| 7 | Vulnerabilidades críticas | ✅ 0 | `npm audit --audit-level=high`: `found 0 vulnerabilities`; `npm ci` auditó 690 paquetes: 0; `python3 scripts/osv-check-npm.py frontend/package-lock.json`: 764 paquetes únicos, control `log4j-core:2.14.1` con 8 avisos, `AVISOS EN PAQUETES: 0`; Sonar `vulnerabilities=1` es un issue preexistente fuera del diff (ver Detalle) y `new_violations=0` | `67bf62d` |
| 8 | Seguridad de código | ✅ | Lectura del código nuevo sin secretos ni entradas no validadas ni `shell` (`frontend/src/app/features/logs/audit-diff.ts:10-12,36,83`; `frontend/scripts/check-openapi-client.mjs:67-70,127-131`; `scripts/osv-check-npm.py:28-35,111-119`); sin nuevos endpoints/logs ni cambios en el manejo centralizado de errores; Sonar `new_violations=0`, `security_hotspots=0` | `67bf62d` |
| 9 | Regresión (Bugfix) | n.a. | Feature (`docs/backlog/HIST-035.md`), no bugfix | — |
| 10 | Tests intactos (Refactor) | n.a. | Feature, no refactor | — |
| 11 | Documentación | ✅ | `git diff --stat origin/master..HEAD -- frontend/README.md`: 141 líneas (+120/-21) documentan Node 22.24.0/npm 10.9.9 y `.nvmrc`, `npm ci`, scripts (`verify`, `api:check`, `e2e:a11y`), SonarQube/lcov/token por entorno, `npm audit`/OSV, actualización de `docs/api/openapi.json` y secretos (`frontend/README.md:11-25,711-725,770-798,865-936,1045-1102,1144-1159`); `docs/api/openapi.json` y `docs/adr/ADR-028.md` versionados; `56117f4` actualiza `frontend/README.md:867,1093` a Vitest 4.1.12, coherente con `frontend/package.json:62,72` (cierra REV-036) | `67bf62d` (README final revisado en `56117f4`) |
| 12 | Operación | ✅ Cumplido (medido en devops) | Ver sección Operación: build `--no-cache` OK con `node:22.24.0-alpine` y `npm ci` sobre el lockfile actualizado, `USER 101:101`, `/healthz` 200 y recuperación tras reinicio, 0 secretos, sin cambios en Dockerfile/compose/.env/CI. Coherencia verificada: `git diff --stat 554fa02..HEAD` = solo `docs/reports/REPORT-035.md` y `frontend/README.md` (sin cambios de código, dependencias ni despliegue desde la medición) | `554fa02` |
| 13 | Trazabilidad | ✅ (review) | Origen `docs/backlog/HIST-035.md` → DESIGN-035 + ADR-028 → commits `3e75e5b..a61d788` (15, todos `tipo: descripción`) → código/tests/docs → REPORT-035 → PR #29. Head remoto de la PR = `a61d788` (coincide con HEAD local y `origin`); el cuerpo enlaza `docs/backlog/HIST-035.md`, `docs/design/DESIGN-035.md`, `docs/adr/ADR-028.md` y `docs/reports/REPORT-035.md`, y retira "Pendiente tanda 2" (REV-034 cerrado). La revisión técnica por persona distinta del autor es condición de Done/`git.md` (REV-035, no de este gate). Baja REV-037: el cuerpo cita `3e75e5b..c7505b3` (12) en lugar de `3e75e5b..a61d788` (15). Ver "Trazabilidad y PR" | `a61d788` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| REV-035 | Media | PR #29 sin revisor técnico distinto del autor: `reviewRequests=[]`, `reviews=[]` y `comments=[]` (autor `LuisMiguel`); requisito de Done (`FRAMEWORK.md` §2) y `git.md` ("1 revisión técnica por persona distinta de quien ha generado el cambio"). | **Excepción ratificada en G2 (2026-12-29):** equipo unipersonal, no hay persona distinta del autor disponible; se asume con la evidencia de 11/11 gates, verify y devops. Acción planificada: revisión técnica independiente cuando exista equipo. |
| REV-037 | Baja | Cuerpo de la PR #29 cita "commits 3e75e5b..c7505b3 (12...)" y omite los 3 commits posteriores (`56117f4`, `5daf4ef`, `a61d788`) hasta el head actual `a61d788` (15 en total); `5daf4ef` y `a61d788` son `docs: update REPORT-035` (sin `HIST-035` en el asunto, trazables por `REPORT-035`). Inexactitud documental menor, no rompe la cadena. | **Aceptado con observaciones en G2 (2026-12-29):** acción planificada actualizar la descripción de la PR a `3e75e5b..a61d788` (15) al tocar la PR; no bloquea merge. |

Cerrado: **REV-034** (Media) resuelto en la descripción de la PR #29: enlaza `docs/backlog/HIST-035.md`, `docs/design/DESIGN-035.md`, `docs/adr/ADR-028.md` y `docs/reports/REPORT-035.md`, y retira "Pendiente tanda 2". **REV-036** (Baja) resuelto en `56117f4`: `frontend/README.md:867,1093` cita Vitest 4.1.12, coherente con `frontend/package.json:62,72` (`vitest` y `@vitest/coverage-v8` 4.1.12).

Deuda preexistente fuera del diff (issue Sonar `typescript:S6268` en `src/app/core/icons/app-icons.service.ts:40`, no abierto como hallazgo): ver "Detalle de verificación".

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-231 | Actualización de dependencias rompa compatibilidad o build | Media | Mitigado y verificado: `npm ci`, `npm run verify`, `npm run e2e`, `npm run e2e:a11y`, `npm audit` 0 y OSV 0; sin excepciones | Aceptado en G1 (Product Owner, 2026-12-28) |
| RSK-232 | Deriva del snapshot OpenAPI o `servers` dependiente de host | Media | Mitigado y verificado: `docs/api/openapi.json` 3.1.0 con `servers=http://localhost:8080`; `api:check` 137 ficheros OK y caso negativo con `SOBRA...` exit 1 | Aceptado en G1 (Product Owner, 2026-12-28) |
| RSK-233 | QG de Sonar por ruta de cobertura o issues nuevos | Media | Mitigado y verificado: `lcov` configurado en `angular.json`; análisis SonarQube real sobre `67bf62d` con QG OK (`new_coverage=96.2`, `new_violations=0`, `new_duplicated=0.34534`) | Aceptado en G1 (Product Owner, 2026-12-28) |
| RSK-234 | Fijar Node 22.24.0 incompatible con entorno/build | Media | Mitigado y verificado: Node v22.24.0 y npm 10.9.9 en entorno, `npm ci` OK, `Dockerfile:7,13` alineado y build de imagen medido por devops | Aceptado en G1 (Product Owner, 2026-12-28) |
| RSK-235 | axe en pantallas no cubiertas o violaciones fuera de alcance | Media | Mitigado y verificado: `e2e:a11y` 28/28 y `e2e` 200 passed sin violaciones `serious`/`critical`; pestaña Auditoría cubierta con axe en `e2e/logs.spec.ts` en ambos proyectos | Aceptado en G1 (Product Owner, 2026-12-28) |
| RSK-236 | Falso negativo/positivo del parser del lockfile OSV | Media | Mitigado y verificado: 764 paquetes únicos, control `log4j-core:2.14.1` con 8 avisos y 0 avisos en paquetes; códigos de salida 2/3/0 revisados en `scripts/osv-check-npm.py:101-119` | Aceptado en G1 (Product Owner, 2026-12-28) |

| REV-035 | Excepción al requisito de revisión técnica independiente (`FRAMEWORK.md` §2 / `git.md`) | Media | Justificación: equipo unipersonal, no existe una persona distinta del autor disponible; se compensa con 11/11 gates aplicables, `verify` completo (CA1–CA7, 818 tests, 200 e2e, 28 a11y, Sonar QG OK, audit/OSV 0) y `devops` en `dind`. Acción planificada: revisión técnica independiente cuando exista equipo. | Aprobada en G2 por Luis Miguel — Product Owner · 2026-12-29 |

Sin otras excepciones abiertas.

## Desviaciones respecto al DESIGN

Sin cambios en decisiones aprobadas.

- **Cobertura axe:** `e2e/a11y.spec.ts` cubre 14 pantallas en ambos proyectos (incluida `/mantenimiento/registros` en su pestaña por defecto) y la pestaña Auditoría de esa pantalla se verifica con axe en `e2e/logs.spec.ts:493-550`, ejecutado en `npm run e2e` en desktop y mobile; CA6 se cumple sin ampliar ni reducir el alcance.
- **Corrección de issues nuevos de SonarQube (`554fa02`):** fuera de la tabla de componentes del DESIGN se tocaron `frontend/src/app/features/logs/audit-diff.ts` (comparador `compareKeys` con orden UTF-16 equivalente al `.sort()` por defecto; sin cambio funcional), 6 specs (solo aserciones añadidas; ningún test eliminado o desactivado) y `frontend/scripts/check-openapi-client.mjs` (`process.stdout.write` en lugar de `console.log`). Previsto en DESIGN-035 §3/§5 ("issues nuevos se corrigen en `dev` sin cambio funcional"); no altera API, comportamiento ni alcance.
- **`.gitignore`:** añade `/.scannerwork` (directorio de trabajo de SonarQube), coherente con DESIGN-035 §3.
- **Documentación (`56117f4`):** `frontend/README.md:867,1093` actualiza la referencia a Vitest 4.1.11 → 4.1.12 para coincidir con `frontend/package.json:62,72`; solo documentación, cierra REV-036 y no cambia decisiones del DESIGN.

## Trazabilidad y PR

Origen `docs/backlog/HIST-035.md` (CA1–CA7) → `docs/design/DESIGN-035.md` + `docs/adr/ADR-028.md` → commits `3e75e5b..a61d788` (15, todos `tipo: descripción`; 12 citan HIST-035, `3e75e5b` cita DESIGN-035 y `5daf4ef`/`a61d788` actualizan REPORT-035) → código/config/scripts/tests/docs → pruebas (81 ficheros / 818 unitarios; 200 e2e; 28 a11y; Sonar QG OK; `npm audit`/OSV 0) → `docs/reports/REPORT-035.md` → PR #29 `feat: Frontend Quality Security (HIST-035)`.

**Estado de la PR #29 (revisión 2026-12-29, iteración 3):** OPEN, base `master`, rama `feature/HIST-035-frontend-quality-security`; autor `LuisMiguel`; head `a61d7888918f265e67579ee076a897affbe99216` (`headRefOid`) = HEAD local y `origin/feature/HIST-035-frontend-quality-security` (`a61d788`); la PR incluye implementación, tests, README, OpenAPI y `REPORT-035.md`. Cuerpo actualizado: enlaza `docs/backlog/HIST-035.md`, `docs/design/DESIGN-035.md`, `docs/adr/ADR-028.md` y `docs/reports/REPORT-035.md` y ya no contiene "Pendiente tanda 2" → REV-034 resuelto; no obstante cita "commits 3e75e5b..c7505b3 (12)" cuando la rama tiene 15 commits hasta `a61d788` (REV-037 Baja). `reviewRequests=[]`, `reviews=[]`, `comments=[]` → sin revisor ni revisión técnica distinta del autor (REV-035 sigue abierto; `gh pr checks`: "no checks reported").

**Revisión (coherencia y alcance):** `git diff --stat 67bf62d..HEAD` = `docs/reports/REPORT-035.md` y `frontend/README.md` (4 líneas); `git diff --stat 554fa02..HEAD` = los mismos dos ficheros; diff de código, configuración, dependencias y despliegue vacío (`backend/src`, `backend/pom.xml`, `frontend/src`, `frontend/package.json`, `frontend/package-lock.json`, `frontend/angular.json`, `frontend/scripts`, `frontend/sonar-project.properties`, `frontend/.nvmrc`, `frontend/.gitignore`, `frontend/Dockerfile`, `frontend/.dockerignore`, `docker-compose.yml`, `scripts`: sin cambios) → las medidas de `verify`/`devops` en `67bf62d`/`554fa02` siguen vigentes y no se repiten (`git diff --stat 67bf62d HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío). Sin cambios en CI (`.github`, `.gitlab-ci.yml`, Jenkinsfile, `.circleci`). Coherencia de la corrección de README verificada: `frontend/README.md:867,1093` (Vitest 4.1.12) ↔ `frontend/package.json:62,72` (4.1.12). CA1–CA7 tienen evidencia coherente entre HIST-035, DESIGN-035/ADR-028, código y REPORT; los 11 gates aplicables están cumplidos (9–10 n.a.); pendientes solo la revisión técnica humana distinta del autor (REV-035, requisito de Done/`git.md`) y la Baja REV-037 de exactitud de la descripción. Árbol de trabajo: solo `?? utils/` (ajeno); este REPORT queda modificado por `review` sin commit.

## Operación (solo si aplica)

Aplica por ser Feature, si bien el alcance excluye cambios de despliegue. Entorno: daemon `dind` (`DOCKER_HOST=tcp://dind:2375`, Docker Server 27.5.1), imagen aislada `app-house-frontend:hist035`, sin secretos reales. Fecha: 2026-12-29. Commit medido: `554fa02` (HEAD de la rama; los commits de `dev` no se reescriben y el commit de este REPORT no cambia código, lockfile ni despliegue).

### Alcance de despliegue y cambios estáticos

- `git diff --stat origin/master -- frontend/Dockerfile frontend/.dockerignore docker-compose.yml .env.example` → sin salida (0 ficheros cambiados). `git diff --name-only origin/master -- .github .gitlab-ci.yml Jenkinsfile .circleci` → sin salida (CI sin cambios). No se publican puertos nuevos ni se añaden/cambian variables de entorno.
- `frontend/Dockerfile` sin cambios: `node:22.24.0-alpine@sha256:b68355f5…` (`:7`), `npm ci` (`:13`), `npm run build:prod` (`:16`), runtime `nginx/nginx-unprivileged:1.30.9-alpine@sha256:eacb615e…` (`:18`), `USER 101:101` (`:33`), `EXPOSE 8080` (`:35`).
- `frontend/.dockerignore:1-3` excluye `.env`, `*.env`, `.env.*`; `docker-compose.yml:92-126` sin cambios (único puerto publicado por `nginx` en `:100-101`, healthcheck `wget /healthz` en `:102-107`, `restart: unless-stopped` en `:108`).
- `frontend/.nvmrc` = `22.24.0`; `frontend/package.json:6-10` declara `packageManager: npm@10.9.9` y `engines` `node: 22.24.0`, `npm: 10.9.9`, coherente con el `Dockerfile`.

### Versiones fijadas (digests)

- `docker manifest inspect node:22.24.0-alpine` → índice OCI con manifiesto linux/amd64 `sha256:b68355f52e69a1401b0dfa53f8655f4fe906cf92729e6a5a4b25966de109c975` (coincide con `frontend/Dockerfile:7`).
- `docker manifest inspect nginx/nginx-unprivileged:1.30.9-alpine` → índice OCI con manifiesto linux/amd64 `sha256:eacb615ec4fa54e6b5d0781606f43b015fcee40016a309be63f22b41464d0ec8` (coincide con `frontend/Dockerfile:18`).
- Ninguna imagen usa la etiqueta `latest`.

### Build limpio y tamaño

- `time docker build --no-cache --progress=quiet -t app-house-frontend:hist035 frontend` → éxito; **48.013s** (real); imagen `sha256:a98feee41fa16796e2a8862a40e92c9bd759ad69ccb8fecdaac8945bd2612be8`. `npm ci` y `npm run build:prod` completan con `frontend/package.json`/`frontend/package-lock.json` actuales (Node 22.24.0, npm 10.9.9).
- Tamaño (`docker image inspect --format '{{.Size}}' app-house-frontend:hist035`): **63103037 B** (~60,2 MiB), informativo (HIST-034 midió 63102967 B con el mismo `Dockerfile`).
- Build `--no-cache` ejecutado una sola vez; no se repite la doble medida de reproducibilidad bit a bit de HIST-034 (DEP-014 Baja ya registrada por la capa `apk upgrade`, `frontend/Dockerfile:22-24`, fuera del alcance de HIST-035). No se abre hallazgo `DEP-` nuevo.

### Usuario, SPA y salud del contenedor

- `docker image inspect --format '{{.Config.User}}' app-house-frontend:hist035` → `101:101`; `docker run --rm --entrypoint id app-house-frontend:hist035` → `uid=101(nginx) gid=101(nginx) groups=101(nginx)`.
- `docker image inspect --format '{{json .Config.ExposedPorts}}' app-house-frontend:hist035` → `{"8080/tcp":{}}`.
- SPA en imagen (`docker run --rm --entrypoint ls app-house-frontend:hist035 -la /usr/share/nginx/html`): `index.html` (24706 B), `main-CA7BV6GO.js`, chunks, `styles-QZASSW55.css`, `i18n/`, `favicon.ico`; sin `.env`, `.nvmrc` ni `.ts` (`find / -name .env -o -name '*.env' -o -name .nvmrc -o -name '*.ts'` solo devuelve permisos denegados de `/root` y `/proc/tty/driver`).
- Contenedor aislado `docker run -d --name hist035-frontend --add-host backend:127.0.0.1 -p 18035:8080 app-house-frontend:hist035` (sin backend ni compose; `backend` resuelto a 127.0.0.1 para que Nginx arranque): `GET http://dind:18035/healthz` → **200**; `GET http://dind:18035/` → HTML de la SPA (`App House Lite`); healthcheck de compose `docker exec hist035-frontend wget -q -O /dev/null http://127.0.0.1:8080/healthz` → exit 0. Recuperación: `docker restart hist035-frontend` + `GET /healthz` → **200**. Contenedor eliminado con `docker rm -f hist035-frontend`.

### Secretos y configuración

- `python3 scripts/secret-scan.py --base origin/master --include-docs`: **0 secretos confirmados**, 0 ficheros `.env` versionados, 0 lint; 2 "a revisar" son falsos positivos de documentación (`docs/design/DESIGN-035.md:65` y `frontend/README.md:1062`, referencia `-Dsonar.token="$SONAR_TOKEN"` sin valor real).
- `docker image inspect --format '{{json .Config.Env}}' app-house-frontend:hist035` → solo `PATH`, `NGINX_VERSION`, `PKG_RELEASE`, `DYNPKG_RELEASE`, `NJS_VERSION`, `NJS_RELEASE`; sin secretos.
- Revisión estática: `frontend/.dockerignore:1-3` excluye `.env`/`.env.*`; `docker-compose.yml` sin secretos nuevos ni cambios. `python3 scripts/secret-scan.py` completo (informativo, fuera del diff): 1 confirmado preexistente en test de backend ajeno a esta rama (`backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84`), no modificado en HIST-035.

**Conclusión gate 12:** ✅ Cumplido. Versiones fijadas por etiqueta exacta y digest, build `--no-cache` correcto con el lockfile actualizado, imagen final no root `101:101`, SPA y `/healthz` 200 con recuperación tras reinicio, ausencia de secretos y sin cambios en `frontend/Dockerfile`, `docker-compose.yml`, `.env.example`, `.dockerignore`, CI, puertos ni variables de entorno.

## Detalle de verificación (solo valores medidos)

### Entorno y comandos ejecutados

- Entorno: Node `v22.24.0`, npm `10.9.9`; análisis y tests sobre `67bf62d` (el scanner registró SCM revision `67bf62d82c2bde3a055522bb1aae4957b5963130`).
- `npm ci --prefix frontend`: correcto; 689 paquetes añadidos, 690 auditados, `found 0 vulnerabilities`.
- `npm run verify` en `frontend/`: correcto. Ejecutado con `NODE_OPTIONS=--max-old-space-size=512 NG_BUILD_MAX_WORKERS=1 VITEST_MAX_WORKERS=1` porque el contenedor compartido agotó memoria en ejecuciones previas de Vitest (`ENOMEM` en `write`/`readFileHandle` y timeouts variables; los mismos tests y un spec aislado pasan sin cambios de código). Resultado de la ejecución completa: `lint` OK; `api:check` OK (137 ficheros); `test:ci` 81 ficheros / 818 tests / 818 passed; cobertura Vitest 97.87 % statements (7 378/7 538), 93.86 % branches (3 505/3 734), 97.67 % functions (1 220/1 249), 97.81 % lines (6 119/6 256); `build:prod` OK, bundle inicial 562.79 kB (warning sobre presupuesto de 500 kB, por debajo del error de 1 MB).
- `npm run e2e:a11y` en `frontend/`: 28/28 passed (14 pantallas × `desktop-chromium`/`mobile-chromium`, 47.4 s), 0 violaciones `serious`/`critical`.
- `npm run e2e` en `frontend/`: 200 passed, 2 skipped (4.6 min). Los 2 skipped son pruebas condicionales por proyecto (vista móvil en `logs.spec.ts:863` y `mail-messages.spec.ts:1210` ejecutadas solo en `mobile-chromium`), no fallos.
- `npm run api:check` caso negativo: con un fichero extra temporal `api-check-probe.ts` en `src/app/core/api/generated/` devolvió `SOBRA en src/app/core/api/generated: api-check-probe.ts` y exit 1; fichero eliminado después (árbol limpio salvo `?? utils/` ajeno).
- SonarQube (desde `frontend/`, con el token en la variable de entorno `SONAR_TOKEN`): `/home/developer/.npm/_npx/.../sonar-scanner -Dsonar.host.url=http://sonarqube:9000 -Dsonar.working.directory=/tmp/HIST-035/scannerwork`; Scanner 3.1.0.1141, servidor 13.23.0.7057, `ANALYSIS SUCCESSFUL`, tarea `84b620e1-1c2b-4ecc-a7e2-18762d529c4b` SUCCESS.
- `npm audit --audit-level=high --prefix frontend`: `found 0 vulnerabilities`.
- `python3 scripts/osv-check-npm.py frontend/package-lock.json`: 764 paquetes únicos; `CONTROL log4j-core:2.14.1 -> 8 avisos` (GHSA-3pxv-7cmr-fjr4, GHSA-6hg6-v5c8-fphq, GHSA-7rjr-3q55-vv33, GHSA-8489-44mv-ggj8, GHSA-h383-gmxw-35v2, GHSA-jfh8-c2jp-5v3q, GHSA-p6xc-xr62-6r2g, GHSA-vc5p-v9hr-52mj); `AVISOS EN PAQUETES: 0`.
- `python3 scripts/secret-scan.py --base origin/master --include-docs`: 0 secretos confirmados, 0 `.env` versionados, 0 lint; 3 "a revisar" = referencia literal `$SONAR_TOKEN` en `docs/design/DESIGN-035.md:65`, `docs/reports/REPORT-035.md:99` y `frontend/README.md:1062` (sin valor real). Grep específico sin coincidencias en `frontend/sonar-project.properties`, `frontend/scripts/*` y `scripts/osv-check-npm.py`.
- Dependencias desactualizadas (`npm outdated`): 27 directas con versión mayor disponible (Angular 22, Angular CDK/Material 22, ESLint 10, Vitest 5, TypeScript 7, jsdom 31, ng-openapi-gen 1.1.1, etc.), todas con `Current=Wanted`; ninguna tiene aviso en `npm audit` ni OSV y las actualizaciones mayores quedan fuera del alcance de HIST-035 (informativo, sin vulnerabilidad).

### Medidas SonarQube y calidad

- Quality Gate: **OK** · `new_coverage` 96.2 % (umbral 80, OK) · `new_duplicated_lines_density` 0.34534 % (umbral 3, OK) · `new_violations` 0 (umbral 0, OK).
- Medidas globales: `coverage` 96.2 %, `line_coverage` 97.5 %, `branch_coverage` 93.9 %, `duplicated_lines_density` 0.9 %, `ncloc` 18 319, `complexity` 2 395 (informativa).
- Código nuevo: `new_lines_to_cover` 6 474, `new_uncovered_lines` 161, `new_lines` 50 964.
- Issues abiertos: 1 preexistente `typescript:S6268` (BLOCKER, creado 2026-12-26) en `src/app/core/icons/app-icons.service.ts:40`, fichero no tocado por HIST-035 y que ya figuraba en la línea base del DESIGN; `new_violations=0`. Security hotspots: 0. Vulnerabilidades globales: 1 (la preexistente anterior; 0 nuevas). No se abre hallazgo nuevo por esta deuda preexistente fuera de alcance.

### Criterios de aceptación (CA1–CA7)

- **CA1 ✅** `frontend/sonar-project.properties` (proyecto `app-house-lite-frontend`, fuentes/tests/exclusiones/lcov, sin token), `frontend/angular.json:113-118` incluye `lcov`, el análisis real sobre `67bf62d` procesó `coverage/app-house-lite-frontend/lcov.info`, QG OK con `new_coverage` 96.2 % ≥ 80 %, `new_violations=0` y `security_hotspots=0`.
- **CA2 ✅** `npm audit --audit-level=high` 0 vulnerabilidades; OSV sobre `frontend/package-lock.json` (764 paquetes, control positivo con 8 avisos, 0 avisos en paquetes); sin excepciones abiertas (README:1091-1095).
- **CA3 ✅** `frontend/.nvmrc` = `22.24.0`; `frontend/package.json:6-10` fija `packageManager: npm@10.9.9` y `engines` `node: 22.24.0` / `npm: 10.9.9`; `frontend/package-lock.json:4` `lockfileVersion: 3` versionado en git; `npm ci` correcto con Node 22.24.0/npm 10.9.9; `frontend/Dockerfile:7` `node:22.24.0-alpine@sha256:b68355f5…` y `:13` `npm ci`.
- **CA4 ✅** `frontend/package.json:19` `verify = lint && api:check && test:ci && build:prod`, ejecutado en verde con pruebas y cobertura; `frontend/README.md` documenta prerrequisitos (`:11-25`), scripts (`:711-725`), SonarQube (`:1045-1069`), `npm audit`/OSV (`:1071-1102`) y `e2e:a11y` (`:914,924,1033`).
- **CA5 ✅** `docs/api/openapi.json` versionado (OpenAPI 3.1.0, `servers: ["http://localhost:8080"]`, 6 312 líneas); `frontend/ng-openapi-gen.json` usa `../docs/api/openapi.json`; `npm run api:check` confirma 137 ficheros sincronizados; el caso con fichero sobrante falla con exit 1 sin modificar el árbol.
- **CA6 ✅** `npm run e2e:a11y` 28/28 passed sin violaciones `serious`/`critical`; `npm run e2e` 200 passed / 2 skipped; documentado en `frontend/README.md:924,1033`; pestaña Auditoría cubierta con axe en `e2e/logs.spec.ts:493-550` en ambos proyectos.
- **CA7 ✅** `secret-scan.py --base origin/master --include-docs` 0 secretos confirmados; Sonar hotspots 0; `frontend/sonar-project.properties` sin token; README solo referencia `$SONAR_TOKEN`; grep sin secretos en scripts/config nuevos.

### Revisión de seguridad del código nuevo

- `frontend/src/app/features/logs/audit-diff.ts:10-12,36,83`: comparador determinista `compareKeys` para orden estable; sin entrada externa ni exposición de datos.
- `frontend/scripts/check-openapi-client.mjs:67-70`: `spawnSync` con binario y argumentos fijos, sin `shell`; `:127-131` limpieza garantizada del temporal; no imprime entorno ni credenciales.
- `scripts/osv-check-npm.py:28-35,101-119`: endpoint HTTPS fijo, solo envía nombre/versión de paquetes, control obligatorio antes de aceptar resultado, salida sin valores de entorno ni secretos.
- `frontend/sonar-project.properties:1-8`: sin `sonar.token`; credencial solo por variable de entorno documentada (`frontend/README.md:1054-1064`).
- Sin cambios en validación de entrada, endpoints, manejo centralizado de errores, logs ni despliegue; `frontend/Dockerfile`, `docker-compose.yml`, `.dockerignore` y CI sin cambios.

### Coherencia con Operación (devops) y alcance

- `git diff --stat 554fa02..HEAD` = solo `docs/reports/REPORT-035.md`, por lo que no hay cambios de código, dependencias, config ni despliegue posteriores a la medición de devops en `554fa02`; gate 12 se conserva.
- `git status --short`: solo `?? utils/` (sin seguimiento, ajeno a HIST-035). No se modificaron código, tests, configuración, `package.json` ni lockfile durante verify.

## Historial

- it.1 (2026-12-29): verify OK; gates 1–8, 11–13 cumplidos (9–10 n.a.), CA1–CA7 verificados; sin hallazgos nuevos; 818/818 unit, 200 e2e (2 skipped), 28/28 a11y, Sonar QG OK (new_coverage 96.2 %), npm audit/OSV 0 avisos, 0 secretos.
- it.2 (2026-12-29, review): PR #29 publicada hasta `5daf4ef` (head = HEAD local = origin) con código, tests, documentación y REPORT; sin cambios de código/config/dependencias/despliegue desde `67bf62d`/`554fa02` (solo `docs/reports/REPORT-035.md` y `frontend/README.md`), medidas reutilizadas. REV-036 cerrado (`56117f4`: README cita Vitest 4.1.12). REV-034 reclasificado a Media: descripción de la PR desactualizada ("Pendiente tanda 2") y sin enlace a `REPORT-035.md` → gate 13 ❌ (eslabón REPORT→PR). REV-035 sigue abierto: `reviewRequests=[]`, `reviews=[]` (sin revisor técnico distinto del autor). Recomendación: Rechazado → `dev` (actualizar descripción de la PR con confirmación de la persona) + persona (revisión técnica); G2 pendiente.
- it.3 (2026-12-29, review tras acciones de la persona): rama publicada hasta `a61d788` (head PR = HEAD local = origin); `git diff --stat 67bf62d..HEAD` y `554fa02..HEAD` = solo `docs/reports/REPORT-035.md` y `frontend/README.md` (sin cambios de código/config/dependencias/despliegue; medidas de verify/devops reutilizadas). REV-034 cerrado: el cuerpo de la PR #29 enlaza `docs/backlog/HIST-035.md`, `docs/design/DESIGN-035.md`, `docs/adr/ADR-028.md` y `docs/reports/REPORT-035.md`, sin "Pendiente tanda 2" → gate 13 ✅ (11 de 11 gates aplicables; 9–10 n.a.). REV-035 sigue abierto: `reviewRequests=[]`, `reviews=[]`, `comments=[]` (sin revisión técnica de persona distinta de `LuisMiguel`; requisito de Done/`git.md`). Nuevo REV-037 (Baja): el cuerpo cita `3e75e5b..c7505b3` (12) en lugar de `3e75e5b..a61d788` (15). Recomendación: Rechazado (bloqueado por requisito de Done) → vuelve a persona (revisión técnica); tras ella, nueva pasada de `review`; G2 pendiente.
- it.4 (2026-12-29, G2): la persona indica que REV-035 se asume como excepción por equipo unipersonal y responde **Aprobado con observaciones** (responsable: Luis Miguel — Product Owner; distinto de quien generó el cambio: Sí). Se ratifica REV-035 (Media) con acción planificada de revisión técnica independiente cuando exista equipo y se acepta REV-037 (Baja) con acción planificada de actualizar el rango de commits de la PR. Loop cerrado sin retorno.
