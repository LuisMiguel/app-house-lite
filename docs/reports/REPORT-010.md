# REPORT-010

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-010 (autenticación con cuenta de Google y alta pendiente) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones**. Sin hallazgos Críticos/Altos ni gates técnicos fallidos (1-12 ✅ en `508a850`; 9-10 n.a.). Abiertos solo Media/Baja con acción planificada: `VAL-001` Media (heredado), `REV-001` Media (`eeebad8` ajeno a la rama), `REV-002` Media (PR sin abrir y `508a850` sin push), `SEC-001` Baja (requiere aprobar `EXC-001`), `DEP-002` Baja, `REV-003` Baja (ficheros ajenos sin commitear). **Condiciones para el merge:** (1) aceptar `EXC-001` o corregir `SEC-001`; (2) hacer push de `508a850` y abrir la PR vinculada a `HIST-010`/`DESIGN-010`/`REPORT-010`, con revisión técnica de una persona distinta del autor; (3) decidir sobre `eeebad8` (no debe entrar en la PR de HIST-010); (4) G2 por persona distinta de quien generó el cambio |
| **Verificado (ver Gates)** | **Reverificación `review`:** `git diff --stat 508a850..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (HEAD = `508a850`): lo verificado sigue vigente. Gates 1-8 y 11 ✅ y 12 ✅ (devops en `508a850`); 9-10 n.a. (Feature); 13 parcial: cadena origen→DESIGN→ADR→código→tests→REPORT verificada por lectura; falta el eslabón PR (no abierta, acción humana). Abiertos: 0 Críticos, 0 Altos; `VAL-001` Media, `REV-001` Media, `REV-002` Media; `SEC-001` Baja, `DEP-002` Baja, `REV-003` Baja |
| **Debes mirar tú** | 1. **`SEC-001` (Baja) / `EXC-001`:** `XSRF-TOKEN` sin `HttpOnly` es intencional (double-submit, DESIGN-010 §3/ADR-006); es la única condición que deja el quality gate de Sonar en ERROR (`java:S3330`). Decide aceptarla como excepción o pedir cambio. 2. **`VAL-001` (Media heredado):** `java:S8786` en `User.java:25` (regex email), alcanzable vía claim `email`; confirma que sigue planificado fuera de HIST-010. 3. **`DEP-002` (Baja):** imagen no reproducible bit a bit por timestamps ZIP/OCI; confirma que queda fuera de alcance. 4. **PR y revisor técnico:** la PR de HIST-010 **no está abierta** y `508a850` **no está en `origin`** (la rama remota está en `eeebad8`); antes del merge hay que hacer push, abrir la PR (vinculada a `HIST-010`/`DESIGN-010`/`REPORT-010`) y obtener revisión técnica de una persona distinta del autor. 5. **`eeebad8` "actualiza framework" (`REV-001`, Media):** commit ajeno al origen y sin formato `tipo: descripción` que está en la rama y ya en `origin`; decide si se excluye de la PR (rebase/retirada con confirmación) o se tramita aparte. Además hay ficheros ajenos sin commitear en el árbol (`docs/backlog/*` modificados/untracked, `sesion*.json`, `backend/.sonar/`, `REPORT-010.md`): no deben entrar en la PR |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | **Aprobado con observaciones** · Responsable: la persona que responde a G2 · 2026-12-22 · distinto de quien generó el cambio: Sí · se aprueba `EXC-001` (`SEC-001` Baja) y quedan como condiciones del merge las observaciones de la ficha (push y PR con revisor técnico distinto del autor; decisión sobre `eeebad8`; `VAL-001`/`DEP-002` fuera de HIST-010) |

## Metadatos

Origen: `docs/backlog/HIST-010.md` · Loop: Feature (`/feature HIST-010`) · DESIGN: `docs/design/DESIGN-010.md` (G1 **Aprobado** 2026-12-21) · ADR: `docs/adr/ADR-006.md` · Rama: `feature/HIST-010-google-oauth-login` · PR: sin abrir (solo PR #1 de HIST-009) · Commit verificado: `508a8501ae301a18a580c2ea6fb8dedd135cd6ef` (HEAD; rama 1 commit por delante de `origin`) · Iteraciones (dev 2: implementación + corrección `DEP-001`, devops 2: it.1 ❌ / it.2 ✅, verify 1, review 1)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-010/mvn-verify.log verify` en `backend/`: `BUILD SUCCESS` rc=0 (14:39 min); 63 clases analizadas por JaCoCo; únicos warnings: carga dinámica del agente ByteBuddy de Mockito | `508a850` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 176 ejecutadas / 0 fallidas / 0 errores / 0 omitidas (`Tests run: 176, Failures: 0, Errors: 0, Skipped: 0`, surefire de `mvn verify`, `/tmp/HIST-010/mvn-verify.log:527`) | `508a850` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py --base 1de9411`: **95.9 %** (301/314 líneas) sobre clases `src/main` nuevas/modificadas (mínima por clase 83,3 % en `GoogleAuthenticationService`; puertos sin datos); global informativa 97.8 % (660/675). Sonar: `new_coverage` 93,2 %, `new_line_coverage` 96,2 %, `line_coverage` 97,8 %, `branch_coverage` 90,6 % | `508a850` |
| 4 | Duplicación | ✅ | SonarQube (MCP `app-house-backend`, revisión `508a850`): `duplicated_lines_density` 0,0 %, `duplicated_lines` 0, `duplicated_blocks` 0, `duplicated_files` 0; `new_duplicated_lines_density` 0,0 %. **Quality gate Sonar: ERROR** solo por `new_violations`=1 (`java:S3330` MINOR, intencional → `SEC-001`); sin condiciones Blocker/Critical/High; `security_hotspots` 0 | `508a850` |
| 5 | Criterios de aceptación | ✅ | CA1–CA11 contrastados con ejecución, tests y código (ver Detalle de verificación); simulación de Google sin llamadas reales | `508a850` |
| 6 | Secretos | ✅ | `git grep` de patrones de secreto (`GOCSPX-`, `AIza…`, `ya29.`, `PRIVATE KEY-----`) en ficheros versionados: 0 coincidencias; barrido de líneas añadidas en `git diff a3a82c2..508a850 -- backend docker-compose.yml .env.example`: solo referencias `${GOOGLE_CLIENT_ID}`/`${GOOGLE_CLIENT_SECRET}`, docs y valores ficticios de test (`backend/src/test/resources/application.properties:3-4`); `.env.example:48-49` vacíos; Sonar `security_hotspots` 0; `.env` en `.gitignore:4`; devops no halló secretos en imagen/historial/compose (Operación) | `508a850` |
| 7 | Vulnerabilidades críticas | ✅ | OSV `POST https://api.osv.dev/v1/querybatch` (`/tmp/HIST-010/osv_querybatch.py`; solo ids): 170 coordenadas Maven únicas (runtime+test, `dependency:list -o` en `508a850`: 123 runtime, 170 test) → **0 avisos**; 1.ª consulta de control `org.apache.logging.log4j:log4j-core:2.14.1` → 8 avisos (consulta válida). Informativo no medido: plugin de versiones desactualizadas. Imagen: paquetes APK sin cambios de base (medido por devops en REPORT-009) | `508a850` |
| 8 | Seguridad de código | ✅ | Validación en dominio (`GoogleAuthenticationService.java:55-100`: email verificado, `User.normalizeEmail`, dominio exacto normalizado `:47-51`/`:69-72`, nombres `:74-76`, alta `PENDING` `:78-92`, solo `APPROVED` `:95-99`; `GoogleIdentityMapper.java:12-35`); revalidación `APPROVED` en cada `/me` (`AuthMeService.java:31-58`, `AuthController.java:71-78`); errores uniformes sin motivo/email/traza (`GlobalExceptionHandler.java:96-108`, `AuthEntryPoint.java:23-29`, `AuthAccessDeniedHandler.java:22-28`, `OAuth2LoginSuccessHandler.java:69-77`, `OAuth2LoginFailureHandler.java:24-34`); CSRF cookie+cabecera (`SecurityConfiguration.java:88-102`); cookie de sesión `HttpOnly`/`SameSite=Lax`/`Secure` configurable (`application.yml:27-32`; borrado `AuthController.java:105-113`); sin logs con email/credenciales (ningún logger en `auth`; `NoOpAccessEventPublisher.java:12-15`; único `log.error` en `GlobalExceptionHandler.java:112` con URI y traza); credenciales solo por entorno (`application.yml:21-22`). Hallazgos no bloqueantes: `SEC-001` Baja (`java:S3330`, `SecurityConfiguration.java:101`) y `VAL-001` Media heredado (`User.java:25`) | `508a850` |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | ✅ | `backend/README.md` actualizado (+140/−26): arquitectura `auth`, variables de entorno, flujo de login, `/me`, logout, CSRF/cookies, 401/403 uniformes, eventos, pruebas sin Google y despliegue; `.env.example:43-60` con variables nuevas sin valores; OpenAPI en `OpenApiConfiguration.java:35-113` y `AuthController.java:47-101`; `DESIGN-010.md`, `ADR-006.md` y `REPORT-010.md` presentes | `508a850` |
| 12 | Operación | ✅ | `docker build`, `docker compose up -d --wait`, `curl`, `docker inspect` en `dind`: versiones/digests fijados, imagen no root (`10001:10001`)/`read_only`/`cap_drop: ALL`, `healthy`, recuperación tras reinicio, 0 secretos; `POST /api/v1/auth/logout` con cookie `XSRF-TOKEN` y cabecera `X-XSRF-TOKEN` con su valor plano: sin sesión `401 UNAUTHENTICATED`, sin CSRF o con cabecera incorrecta `403 ACCESS_DENIED` (DEP-001 resuelto); reproducibilidad en contenido medida en it.1 sobre el mismo `Dockerfile` (`DEP-002` Baja); 2.º build `--no-cache` no medido en it.2 por DNS transitorio de `dind` (`apk upgrade`, exit 99) | `508a850` |
| 13 | Trazabilidad | Parcial (review: falta PR) | **Revisión `review` en `508a850`:** cadena `docs/backlog/HIST-010.md` (CA1-CA11) → `docs/design/DESIGN-010.md` (G1 Aprobado 2026-12-21, commit `1de9411`) → `docs/adr/ADR-006.md` (Aprobado) → código/tests (`805f073`, `09690ba`, `9b18511`, `508a850`; compose en `2c25a8f`) → `docs/reports/REPORT-010.md` verificada por lectura. **Falta el eslabón PR:** `gh pr list --state all --head feature/HIST-010-google-oauth-login` vacío (solo PR #1 de HIST-009 `MERGED`); `origin/feature/HIST-010-google-oauth-login` está en `eeebad8` y `508a850` sin push (rama ahead 1). `eeebad8` "actualiza framework" ajeno al origen en la rama (`REV-001`). Completar la PR es acción humana con confirmación; ver condiciones para el merge | `508a850` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-001 | Alta · **Resuelto** | **`POST /api/v1/auth/logout` con CSRF válido devuelve 403 en HTTP real** (it.1, `2c25a8f`). **Corregido en `508a850`**: `SecurityConfiguration.java:88-91,101-102` configura `CsrfTokenRequestAttributeHandler` con `setCsrfRequestAttributeName(null)` sobre `CookieCsrfTokenRepository.withHttpOnlyFalse()`. Medición it.2 en `dind` con cookie `XSRF-TOKEN` real (36 caracteres) y cabecera `X-XSRF-TOKEN` con su valor plano: `POST /api/v1/auth/logout` sin sesión → `401 UNAUTHENTICATED` (`{"code":"UNAUTHENTICATED","message":"No autenticado","details":[],…,"path":"/api/v1/auth/logout"}`); sin CSRF → `403 ACCESS_DENIED`; cabecera incorrecta o ausente → `403 ACCESS_DENIED`. El caso con sesión autenticada (`204` e invalidación de sesión) no es reproducible por HTTP real sin flujo Google real; queda cubierto por `AuthApiIntegrationTest.java:249-271` (cookie y cabecera reales en MockMvc). | Cerrado; gate 12 reejecutado en `508a850`. |
| DEP-002 | Baja | La imagen backend no es reproducible bit a bit: dos builds `--no-cache` producen el mismo tamaño (`288 407 682 B`) y el jar tiene 394/394 entradas con contenido idéntico (0 diferencias), pero distinto `image ID` y distinto `sha256` del jar por timestamps de ZIP/OCI (mismo comportamiento que `DEP-001` de REPORT-009). | Mejora planificada fuera del alcance de HIST-010 (el DESIGN no cambia `Dockerfile` ni imágenes): fijar `project.build.outputTimestamp`/`SOURCE_DATE_EPOCH` en un cambio posterior. No afecta al contenido funcional medido. |
| VAL-001 | Media (heredado de REPORT-009) | SonarQube `java:S8786` (MAJOR, `backend/src/main/java/com/apphouse/users/domain/model/User.java:25`): expresión regular de email con rendimiento superlineal por backtracking. Sigue abierta en `508a850` y en HIST-010 es alcanzable desde el claim `email` de Google vía `User.normalizeEmail` (`GoogleAuthenticationService.java:64`, `AuthMeService.java:37`); el valor lo emite Google (entrada acotada). | Acción planificada (heredada, no bloquea): sustituir por validación lineal en un cambio posterior manteniendo los tests de `UserTest`; al ser Media no devuelve a `dev`. |
| SEC-001 | Baja | SonarQube `java:S3330` (MINOR, tipo Vulnerability, `backend/src/main/java/com/apphouse/auth/infrastructure/security/SecurityConfiguration.java:101`): la cookie `XSRF-TOKEN` se emite sin `HttpOnly` (`CookieCsrfTokenRepository.withHttpOnlyFalse()`). Es intencional y conforme a DESIGN-010 §3/ADR-006 (el patrón double-submit exige que el cliente lea la cookie para enviar `X-XSRF-TOKEN`); no expone la sesión (`JSESSIONID` es `HttpOnly`, `application.yml:30`). Es la única condición que deja el quality gate de Sonar en **ERROR** (`new_violations`=1). | `review`/G2 deciden aceptarla como excepción documentada (`EXC-001`) o marcarla `false positive`/`accepted` en Sonar con esa justificación; no requiere cambio de código ni retorno a `dev` (Baja, no bloquea). |
| REV-001 | Media | Commit `eeebad8` ("actualiza framework") en `feature/HIST-010-google-oauth-login` y ya en `origin`: no cumple `tipo: descripción` (git.md), es ajeno al origen `HIST-010` (toca `.opencode/`, `AGENTS.md`, `docs/framework/FRAMEWORK.md`) y los cambios de framework deben ir en rama `chore/*` (AGENTS.md regla 7). Contamina la PR de la Historia. | Antes del merge, excluir `eeebad8` de la PR de HIST-010 (rebase/retirada con confirmación de la persona, al reescribir historia) o tramitarlo en su propia rama `chore/*`; se refleja en gate 13. No afecta al código verificado en `508a850`. |
| REV-002 | Media | PR de HIST-010 no abierta (`gh pr list --state all --head feature/HIST-010-google-oauth-login` vacío; solo PR #1 de HIST-009) y `508a850` sin push (`origin/feature/HIST-010-google-oauth-login` en `eeebad8`, rama ahead 1): incumple el ciclo de vida de PR de git.md (se abre tras el primer commit de `dev` y se actualiza en cada etapa) y deja gate 13 parcial. | Hacer push de `508a850` y abrir la PR vinculada a `HIST-010`/`DESIGN-010`/`REPORT-010` (acción humana con confirmación; ni dev ni review pueden hacer push sin ella); añadir revisor técnico distinto del autor. Condición para el merge, no requiere retorno a `dev`/`architect` (código y cadena técnica completos). |
| REV-003 | Baja | Árbol de trabajo con ficheros ajenos a HIST-010 sin commitear: `docs/backlog/HIST-009..015.md` modificados (renumeración de dependencias/exclusiones; en `HIST-010.md` cambia `HIST-002`→`HIST-009` y exclusiones `HIST-006/007/008`→`HIST-013/014/015`) y `docs/backlog/HIST-001..008/016..030.md` untracked, más `sesion.json`, `sesion2.json`, `sesion3.json`, `sesiones.tar.gz` y `backend/.sonar/` (generado por Sonar). No están en `HEAD` ni en `origin`; no afectan a `508a850` ni invalidan la verificación, pero no deben incluirse en la PR ni en el commit del REPORT. `docs/reports/REPORT-010.md` está untracked por diseño (review no commitea). | No incluir en la PR/merge (stage explícito solo de los artefactos de HIST-010); valorar añadir `backend/.sonar/` y `sesion*.json` a `.gitignore` en un cambio aparte. |

## Riesgos abiertos y excepciones

Riesgos de `DESIGN-010` (ninguno sin mitigar ni abierto que bloquee; evidencia en gates y tests de este REPORT):

| ID | Riesgo | Severidad | Mitigación / estado |
|---|---|---|---|
| RSK-001 | Sesiones en memoria no compartidas entre réplicas; se pierden al reiniciar. | Media | Mitigado: una instancia (ADR-006), documentado en README; devops verificó pérdida de sesión tras reinicio; sustituir por almacén compartido si se escala (otra Historia). |
| RSK-002 | CSRF en `POST /api/v1/auth/logout` y futuro frontend. | Media | Mitigado: `CookieCsrfTokenRepository` + `CsrfTokenRequestAttributeHandler` plano (`SecurityConfiguration.java:88-102`), pruebas con/sin CSRF e `it.2` en `dind`; documentado en README/OpenAPI. Resto: `SEC-001`/`EXC-001` (cookie legible por diseño). |
| RSK-003 | Claims de Google incompletos o con formato distinto. | Media | Mitigado: `GoogleIdentityMapper` tolera booleano/texto; denegación 403 uniforme si faltan nombres o verificación; pruebas de casos límite. |
| RSK-004 | Login denegado conserva sesión válida. | Media | Mitigado: `OAuth2LoginSuccessHandler` limpia contexto e invalida sesión; `OAuth2LoginSuccessHandlerTest` y `AuthApiIntegrationTest` (403 sin sesión válida; `/me` 401). |
| RSK-005 | Tests existentes afectados por seguridad/credenciales de prueba. | Media | Mitigado: 176/176 pruebas en `508a850`; credenciales ficticias en `src/test/resources/application.properties`; ajustes solo en tests (`PingApiIntegrationTest`, `HexagonalArchitectureTest`). |
| RSK-006 | Alta `PENDING` revertida por rollback al lanzar el 403. | Alta | Mitigado: el servicio no abre transacción que abarque la excepción y el `save` confirma antes de denegar (`GoogleAuthenticationService.java:78-92`); `GoogleAuthenticationServiceTest.newUserIsSavedAsPendingBeforeDenial` (`InOrder`) y `AuthApiIntegrationTest.newGoogleUserIsPersistedPendingAndRejectedWith403Uniform` verifican la fila `PENDING` persistida. |
| RSK-007 | Dependencias transitivas con vulnerabilidad crítica/alta. | Media | Mitigado: OSV 170 coordenadas → 0 avisos con control válido; BOM Boot 4.2.1. |
| RSK-008 | `GOOGLE_CLIENT_ID`/`GOOGLE_CLIENT_SECRET` obligatorias rompen arranque sin entorno. | Media | Mitigado: sin valores por defecto (`application.yml:21-22`), `.env.example`, README y `docker-compose.yml:21-22` con `:?`; devops arrancó con valores ficticios y comprobó fallo sin variables. |
| RSK-009 | Usuario `APPROVED` sin grupo: `/me` devuelve `group: null`. | Baja | Mitigado: contrato y DTO nullables; `AuthMeServiceTest` cubre aprobado sin grupo; asignación de grupo en HIST-013. |
| RSK-010 | Redirección de éxito a `/` sin frontend. | Baja | Mitigado: `APP_AUTH_SUCCESS_REDIRECT_URI` configurable; tests exigen solo 302 a `/` por defecto. |
| RSK-011 | Testcontainers/`dind` no alcanzable en pruebas de integración. | Baja | Resuelto en ejecución: 176/176 pruebas y `docker compose`/`health` en `dind` (gate 12). |

Excepciones pendientes de aprobación en G2:

| ID | Hallazgo que acepta | Severidad del hallazgo | Justificación técnica | Aprobada por |
|---|---|---|---|---|
| EXC-001 | `SEC-001` (`java:S3330`: cookie `XSRF-TOKEN` sin `HttpOnly`) | Baja | Patrón double-submit aprobado en DESIGN-010 §3/ADR-006: el cliente debe leer la cookie para enviar `X-XSRF-TOKEN`; no expone la sesión (`JSESSIONID` es `HttpOnly`); no es una vulnerabilidad explotable en este diseño. Única causa del quality gate Sonar en ERROR (`new_violations`=1). | La persona que responde a G2 · 2026-12-22 |

## Desviaciones respecto al DESIGN

Ninguna desviación funcional ni cambio de decisiones aprobadas (DESIGN-010 y ADR-006 vigentes; G1 no se reabre). Ajustes de implementación/pruebas informados por `dev`, confirmados por lectura:

- `SecurityConfiguration.java:88-91,100-102`: `CsrfTokenRequestAttributeHandler` con `setCsrfRequestAttributeName(null)` sobre `CookieCsrfTokenRepository.withHttpOnlyFalse()` para aceptar el valor plano de la cookie `XSRF-TOKEN` en la cabecera `X-XSRF-TOKEN` (corrige `DEP-001`); coherente con el esquema CSRF por cookie del DESIGN §3 y documentado en README/OpenAPI (`AuthController.java:80-101`).
- `AuthApiIntegrationTest.java:81-85`: harness de test que restaura por petición el `CookieCsrfTokenRepository` real, porque `with(csrf())` de spring-security-test 7.2.1 sustituye el repositorio compartido en `WebTestUtils`; `PingApiIntegrationTest.java:54,69` añade `user(...)`/`csrf()` a pruebas existentes bajo seguridad. Solo pruebas, sin debilitar producción (DESIGN §6, RSK-005).
- El `XSRF-TOKEN` sin `HttpOnly` es la consecuencia esperada del patrón aprobado; se registra como `SEC-001` (Baja) y `EXC-001` para decisión en G2, sin reabrir G1.

**Revisión `review` (lectura de ficheros, sin mediciones):** `SecurityConfiguration.java:88-102`, `AuthController.java:71-114`, `GlobalExceptionHandler.java:96-108` y `application.yml:16-32` confirman lo descrito; no cambia ninguna decisión aprobada en DESIGN-010/ADR-006 (sesión HTTP, CSRF por cookie, 401/403 uniformes, logout propio). `git diff --stat 508a850..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío. **G1 no se reabre.**

## Trazabilidad y PR

| Eslabón | Referencia | Estado |
|---|---|---|
| Origen | `docs/backlog/HIST-010.md` (CA1-CA11); `1de9411` en la rama base | ✅ Verificado contra el REPORT (CA1-CA11). **Aviso:** en el árbol de trabajo hay una modificación sin commitear de `HIST-010.md` (dependencia `HIST-002`→`HIST-009`, exclusiones `HIST-006/007/008`→`HIST-013/014/015`); el DESIGN cita la versión committeada y los CA no cambian. No debe entrar en la PR (`REV-003`) |
| Diseño (G1) | `docs/design/DESIGN-010.md` G1 **Aprobado** 2026-12-21 (`1de9411`) | ✅ Implementación coherente; desviaciones solo de implementación/pruebas (CSRF plano, harness de test), no cambian decisiones aprobadas |
| ADR | `docs/adr/ADR-006.md` (Aprobado 2026-12-21; sesión HTTP en servidor frente a JWT) | ✅ Coherente con `SecurityConfiguration`/`application.yml`/`AuthController` |
| Código | `805f073` (módulo `auth`, `pom.xml`, `application.yml`, `GlobalExceptionHandler`, `OpenApiConfiguration`), `9b18511` (README, `.env.example`), `508a850` (fix CSRF plano + README/OpenAPI + tests); `2c25a8f` (`docker-compose.yml`, devops) | ✅ Todos con formato `tipo: descripción` y `(HIST-010)`; `508a850` = HEAD = commit verificado |
| Tests | `09690ba` (unitarias, MockMvc/integración, OpenAPI, ArchUnit) + ampliación CSRF real en `508a850` (`AuthApiIntegrationTest.java:233-315`) | ✅ 176 pruebas / 0 fallidas en `508a850` (verify); sin llamadas reales a Google |
| REPORT | `docs/reports/REPORT-010.md` (secciones devops y verify; esta sección de review) | ⚠️ Sin commit (review no commitea); debe commitearse sin arrastrar ficheros ajenos |
| PR | **No abierta**: `gh pr list --state all --head feature/HIST-010-google-oauth-login` vacío; única PR #1 de HIST-009 (`MERGED`). `origin/feature/HIST-010-google-oauth-login` = `eeebad8`; `508a850` sin push (ahead 1) | ❌ Pendiente de acción humana (push + abrir PR); autor/revisor **no verificables aún**; se exige revisor técnico distinto del autor antes del merge. `eeebad8` "actualiza framework" ajeno al origen en la rama (`REV-001`) |

Coherencia diseño ↔ código ↔ documentación: verificada por lectura de `DESIGN-010`, `ADR-006`, `SecurityConfiguration`, `AuthController`, `GlobalExceptionHandler` y `application.yml`, y contrastada con las secciones de `verify`/`devops` del REPORT; sin contradicciones. No hay secretos en commits (`git grep` de verify, 0 coincidencias); rama correcta `feature/HIST-010-google-oauth-login`; sin commits en `main`; sin merge ni push adicionales durante review. `git log 1de9411..HEAD` contiene `eeebad8` fuera de formato/ámbito (`REV-001`).

## Operación (solo si aplica)

Sección de `devops` medida en **it.2** sobre el commit `508a850` (rama `feature/HIST-010-google-oauth-login`), que corrige DEP-001 (`SecurityConfiguration`, `AuthController`, `AuthApiIntegrationTest`, README) sin cambios en `docker-compose.yml`, `Dockerfile`, `.dockerignore` ni versiones de imagen. Medición anterior (it.1, `2c25a8f`) conservada en el Historial.

### Entorno, versiones y digests de imágenes

- Daemon: `DOCKER_HOST=tcp://dind:2375` · Docker servidor `27.5.1` · Docker Compose `v5.8.1`.
- Comandos de comprobación (reejecutados en it.2; digests idénticos a it.1):

```bash
docker manifest inspect maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320
docker manifest inspect eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474
docker manifest inspect postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94
```

| Uso | Referencia fijada (tag + digest de índice) | Manifiesto linux/amd64 | Tamaño local |
|---|---|---|---|
| Build multi-etapa | `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` | `sha256:80034909d9a9f0b89d3d2c583f07f3b7650309bc4e6b886ad5b860b9e1bfa439` | etapa build, no persiste |
| Runtime | `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` | `sha256:b6ea71e690a72ba240b3d1b5c477410014862f9ea2cc73ab4041e41ff21b03ba1c` | etapa build, no persiste |
| Base de datos | `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` | `sha256:747d5ed1fdeeb124b880fbe3d7c6557d2c4064ae41d6b6297d417882effce4be` | 278 212 934 B (`docker image inspect --format '{{.Size}}'`) |
| Aplicación construida | `app-house-backend:0.1.0` | n/a (local) | 288 407 865 B, ID `sha256:446e743cbdf67851651ecde8deffd596664f7cc28e5f01c28deb16c89dc5bcf4` |

Sin `latest` en `backend/Dockerfile:9,23` ni en `docker-compose.yml:5,52` (`APP_IMAGE_TAG` por defecto `0.1.0`). No se cambiaron versiones ni digests de imágenes. La imagen runtime es la misma de REPORT-009 (`e08f26a`), donde se midieron 0 vulnerabilidades OSV en los 73 paquetes APK (consulta de control válida); no se repitió el escaneo al no cambiar `Dockerfile` ni la base (FRAMEWORK §7).

### Build y reproducibilidad

Comando ejecutado en `backend/` (it.2, commit `508a850`):

```bash
start=$(date +%s)
DOCKER_BUILDKIT=1 docker build --progress=plain -t app-house-backend:0.1.0 . > /tmp/HIST-010/build-it2.log 2>&1
end=$(date +%s)   # rc=0, 53 s
docker image inspect app-house-backend:0.1.0 --format '{{.Id}} {{.Size}}'
# sha256:446e743cbdf67851651ecde8deffd596664f7cc28e5f01c28deb16c89dc5bcf4 288407865
```

- Tamaño e ID nuevos respecto a it.1 (`288 407 682 B`, `2e5dd978…`) por el cambio de código en el jar; el resto de capas es el mismo (`Dockerfile` sin cambios).
- **Reproducibilidad:** en it.2 no se pudo completar el segundo build sin caché: dos intentos con `DOCKER_BUILDKIT=1 docker build --no-cache --progress=plain -t app-house-backend:0.1.0-it2-nocache .` fallaron (rc=1; 14 s y 11 s) en la capa `apk upgrade --no-cache` con `WARNING: fetching https://dl-cdn.alpinelinux.org/...: DNS: transient error` / `ERROR: Not continuing due to stale/unavailable repositories` (exit 99) por DNS transitorio de `dind`; no se estima ni se fuerza. Se reutiliza la medición de it.1 sobre el mismo `Dockerfile` y bases (`2c25a8f`): segundo build `--no-cache` OK, mismo tamaño `288 407 682 B`, 394/394 entradas del jar con contenido idéntico (0 diferencias) y distinto `image ID`/`sha256` del jar por timestamps ZIP/OCI → `DEP-002` (Baja, mismo comportamiento ya documentado en REPORT-009). No quedó imagen temporal de it.2.

### Arranque, salud y recuperación

Valores de prueba sintéticos pasados solo por entorno mediante `--env-file /tmp/HIST-010/env.test` (no se leyó ni imprimió `.env`; `GOOGLE_CLIENT_ID`/`GOOGLE_CLIENT_SECRET` ficticios, `APP_BIND_ADDR=0.0.0.0`, `APP_HOST_PORT=18082`), proyecto aislado `hist010`:

```bash
docker compose -p hist010 --env-file /tmp/HIST-010/env.test up -d --wait   # rc=0, 23 s
docker compose -p hist010 --env-file /tmp/HIST-010/env.test ps
# hist010-backend-1   app-house-backend:0.1.0  Up ... (healthy)  0.0.0.0:18082->8080/tcp
# hist010-postgres-1  postgres:17.6-alpine@sha256:ef25…ee94  Up ... (healthy)  5432/tcp (sin publicar)
```

Endpoints contra `http://dind:18082` (medidos en it.2):

| Comando | Salida medida |
|---|---|
| `curl -sS -w 'HTTP %{http_code}' http://dind:18082/api/v1/ping` | `HTTP 200` `{"status":"ok"}`; emite `Set-Cookie: XSRF-TOKEN=…; Path=/` |
| `curl -sS -w 'HTTP %{http_code}' http://dind:18082/actuator/health/readiness` | `HTTP 200` `{"status":"UP"}` |
| `curl -sS -w 'HTTP %{http_code}' http://dind:18082/actuator/health` | `HTTP 200` `{"groups":["liveness","readiness"],"status":"UP"}` |
| `curl -sS -i http://dind:18082/api/v1/auth/me` (sin sesión) | `HTTP/1.1 401` · `{"code":"UNAUTHENTICATED","message":"No autenticado","details":[],"timestamp":"2026-12-22T14:08:36.710347559Z","path":"/api/v1/auth/me"}`; emite `JSESSIONID=…; Path=/; HttpOnly; SameSite=Lax` |
| `curl -sS -i -c /tmp/HIST-010/it2-oauth.jar http://dind:18082/oauth2/authorization/google` | `HTTP/1.1 302` · `Location: https://accounts.google.com/o/oauth2/v2/auth?response_type=code&client_id=test-client-id.apps.googleusercontent.com&scope=openid%20email%20profile&state=…&redirect_uri=http://dind:18082/login/oauth2/code/google&nonce=…&code_challenge=…&code_challenge_method=S256`; sin llamadas salientes a Google en logs (`grep -i -E 'accounts\.google\|unknownhost\|connect.*google'` sin coincidencias) |
| `csrf=$(grep XSRF-TOKEN /tmp/HIST-010/it2-ping.jar \| cut -f7); curl -sS -i -b /tmp/HIST-010/it2-ping.jar -H "X-XSRF-TOKEN: $csrf" -X POST http://dind:18082/api/v1/auth/logout` (CSRF válido: cookie `XSRF-TOKEN` de 36 caracteres + cabecera `X-XSRF-TOKEN` con su valor plano, **sin sesión**) | `HTTP/1.1 401` · `{"code":"UNAUTHENTICATED","message":"No autenticado","details":[],"timestamp":"2026-12-22T14:08:50.148224945Z","path":"/api/v1/auth/logout"}` — **DEP-001 resuelto** (antes `403`) |
| `curl -sS -i -X POST http://dind:18082/api/v1/auth/logout` (sin CSRF) | `HTTP/1.1 403` · `{"code":"ACCESS_DENIED","message":"Acceso denegado","details":[],"timestamp":"2026-12-22T14:08:50.160079827Z","path":"/api/v1/auth/logout"}`; emite `Set-Cookie: XSRF-TOKEN=…; Path=/` |
| `curl -sS -i -b /tmp/HIST-010/it2-ping.jar -H "X-XSRF-TOKEN: token-incorrecto" -X POST http://dind:18082/api/v1/auth/logout` (cabecera incorrecta) | `HTTP/1.1 403` · `{"code":"ACCESS_DENIED","message":"Acceso denegado","details":[],…,"path":"/api/v1/auth/logout"}` |
| `curl -sS -i -b /tmp/HIST-010/it2-ping.jar -X POST http://dind:18082/api/v1/auth/logout` (cookie sin cabecera) | `HTTP/1.1 403` · `{"code":"ACCESS_DENIED","message":"Acceso denegado","details":[],…,"path":"/api/v1/auth/logout"}` |
| `curl -sS -i -b /tmp/HIST-010/it2-oauth.jar http://dind:18082/api/v1/auth/me` (sesión de autorización OAuth2 no autenticada) | `HTTP/1.1 401` · `{"code":"UNAUTHENTICATED","message":"No autenticado","details":[],…,"path":"/api/v1/auth/me"}` |

- Cookie de sesión observada en `Set-Cookie: JSESSIONID=…; Path=/; HttpOnly; SameSite=Lax` (sin `Secure` con `APP_SESSION_COOKIE_SECURE=false` en HTTP local); `XSRF-TOKEN` es legible por el cliente (`Path=/`, sin `HttpOnly`).
- Caso `204` con sesión autenticada y CSRF válido: no es reproducible por HTTP real sin completar el flujo con Google real (no se hace llamada saliente ni se simula una sesión autenticada en `dind`). Evidencia documentada en `AuthApiIntegrationTest.java:249-271` (`logoutWithRealCsrfCookieAndPlainHeaderInvalidatesApprovedSession`: `204`, `JSESSIONID` `Max-Age=0`, sesión invalidada y `/me` posterior `401`) y `:233-246` (sin sesión `401` con cookie y cabecera reales); `:273-310` cubren cabecera incorrecta/ausente `403` conservando la sesión. No se inventan mediciones.

Recuperación (reinicio del backend):

```bash
docker compose -p hist010 --env-file /tmp/HIST-010/env.test restart backend   # rc=0, healthy a los 18 s
curl -sS -w '\nHTTP %{http_code}' http://dind:18082/actuator/health/readiness
# {"status":"UP"} HTTP 200
```

- Antes del reinicio, `GET /oauth2/authorization/google` emitió un `JSESSIONID` (32 caracteres, `9262C694…`); tras el reinicio, la misma cookie en `GET /api/v1/auth/me` devolvió `401 UNAUTHENTICATED` y una nueva petición de autorización emitió un `JSESSIONID` distinto (`53505BA4…`, `equal_to_old=no`): las sesiones en memoria se pierden al reiniciar, coherente con ADR-006.

### Variables obligatorias por entorno

`docker-compose.yml:21-25` pasa las variables al backend: `GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET` obligatorias (`:?`), `APP_AUTH_ALLOWED_EMAIL_DOMAINS` con defecto `gmail.com,googlemail.com` (`:23`), `APP_AUTH_SUCCESS_REDIRECT_URI` con defecto `/` (`:24`) y `APP_SESSION_COOKIE_SECURE` con defecto `false` (`:25`). `docker-compose.yml` no cambió en `508a850`; se reutiliza la comprobación de it.1 citando `2c25a8f`:

```bash
env -u GOOGLE_CLIENT_ID -u APP_DB_USERNAME -u APP_DB_PASSWORD docker compose --env-file /dev/null config
# rc=1: required variable APP_DB_PASSWORD/APP_DB_USERNAME/GOOGLE_CLIENT_ID/GOOGLE_CLIENT_SECRET is missing a value
env -u GOOGLE_CLIENT_SECRET APP_DB_USERNAME=appuser APP_DB_PASSWORD=x GOOGLE_CLIENT_ID=y docker compose --env-file /dev/null config
# rc=1: required variable GOOGLE_CLIENT_SECRET is missing a value
```

### Usuario no root, solo lectura, redes y secretos

```bash
docker inspect hist010-backend-1 --format 'User={{.Config.User}} ReadonlyRootfs={{.HostConfig.ReadonlyRootfs}} CapDrop={{json .HostConfig.CapDrop}} SecurityOpt={{json .HostConfig.SecurityOpt}} RestartPolicy={{.HostConfig.RestartPolicy.Name}} Tmpfs={{json .HostConfig.Tmpfs}} Health={{.State.Health.Status}}'
# User=10001:10001 ReadonlyRootfs=true CapDrop=["ALL"] SecurityOpt=["no-new-privileges:true"] RestartPolicy=unless-stopped Tmpfs={"/tmp":"rw,noexec,nosuid,size=64m"} Health=healthy
docker exec hist010-backend-1 sh -c 'id; touch /app/probe; touch /tmp/probe && echo tmp_ok'
# uid=10001(app) gid=10001(app) groups=10001(app)
# touch: cannot touch '/app/probe': Read-only file system
# tmp_ok
```

- Secretos (it.2, `508a850`): búsqueda `grep -n -i -E '(password|passwd|secret|token|api[_-]?key|private[_-]?key)'` sobre `docker-compose.yml`, `.env.example`, `backend/Dockerfile`, `backend/.dockerignore` y `backend/src/main/resources` solo devuelve nombres/referencias (`${APP_DB_PASSWORD}`, `${GOOGLE_CLIENT_SECRET}`) y comentarios; `.env.example:36,48-49` deja `APP_DB_PASSWORD=`, `GOOGLE_CLIENT_ID=` y `GOOGLE_CLIENT_SECRET=` vacíos. `docker history --no-trunc app-house-backend:0.1.0 | grep -i -E 'client[_-]?secret|password|secret|token'` sin coincidencias; `docker image inspect --format '{{json .Config.Env}}'` solo contiene variables del JRE (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`). `.env` está en `.gitignore:4` y `backend/.dockerignore:13-14` (`*.env`). En ejecución las credenciales llegan solo por entorno.
- Estático: `docker-compose.yml:9-11` `depends_on` con `condition: service_healthy`; `:12-13` solo publica el backend en `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (Postgres sin `ports`); `:21-25` variables OAuth2/sesión; `:26-31` healthcheck backend sobre `/actuator/health/readiness`; `:32` `restart: unless-stopped`; `:35` `read_only: true`; `:36-37` `tmpfs` `/tmp`; `:38-39` `cap_drop: ALL`; `:40-41` `no-new-privileges:true`; `:52` imagen Postgres por tag + digest; `:57-58` volumen `postgres-data`; `:59-64` healthcheck `pg_isready`; `:65` `restart: unless-stopped`; `backend/Dockerfile:27-30` usuario/grupo `10001`; `:37` `USER 10001:10001`; `:35` solo copia el jar.

### Limpieza

```bash
docker compose -p hist010 --env-file /tmp/HIST-010/env.test down   # rc=0, sin -v; contenedores y red hist010_default eliminados
docker ps -a --format '{{.Names}} {{.Status}}'                     # sin contenedores hist010
docker images --format '{{.Repository}}:{{.Tag}} {{.Size}}'        # app-house-backend:0.1.0 (288 MB) y testcontainers/ryuk:0.14.0 preexistente
docker volume ls                                                   # conserva app-house_postgres-data y hist010_postgres-data
```

Sin `prune` ni borrado de volúmenes. En it.2 no se creó imagen temporal: los dos intentos de build `--no-cache` fallaron antes de exportar imagen y `docker image inspect app-house-backend:0.1.0-it2-nocache` devolvió `No such image`. La imagen temporal de it.1 (`app-house-backend:0.1.0-nocache2`) ya se eliminó en it.1.

## Detalle de verificación (solo valores medidos)

Commit medido `508a850` (HEAD de `feature/HIST-010-google-oauth-login`, `508a8501ae301a18a580c2ea6fb8dedd135cd6ef`); base del diff de código `1de9411` (anterior a la implementación). El árbol de trabajo solo tiene cambios ajenos no tocados (`docs/backlog/*`, `sesion*.json`, `docs/reports/REPORT-010.md` sin commit y `backend/.sonar/`); `git status --porcelain -- backend docker-compose.yml .env.example docs/design docs/adr` solo muestra `?? backend/.sonar/`. `git diff --stat 508a850..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore .env.example backend/pom.xml` está vacío: la Operación medida por `devops` en it.2 corresponde a los ficheros de despliegue actuales.

### Gates 1-3 · Compilación, pruebas y cobertura

- `cd backend && ./mvnw -B -ntp -l /tmp/HIST-010/mvn-verify.log verify` → `BUILD SUCCESS`, rc=0, 14:39 min; `Tests run: 176, Failures: 0, Errors: 0, Skipped: 0` (log línea 527); JaCoCo `Analyzed bundle 'app-house-backend' with 63 classes`; únicos warnings: carga dinámica del agente ByteBuddy de Mockito.
- `python3 scripts/jacoco-coverage.py --base 1de9411` → `NUEVO/MODIFICADO (nivel clase): 95.9% (301/314 líneas) umbral 80% -> CUMPLE`; `GLOBAL (informativo): 97.8% (660/675 líneas)`. Por clase: `AuthController` 100 % (16/16), `AuthMeService` 96.4 % (27/28), `GoogleAuthenticationService` 83.3 % (40/48), `SecurityConfiguration` 100 % (29/29), `OAuth2LoginSuccessHandler` 100 % (28/28), `OAuth2LoginFailureHandler` 100 % (9/9), `GoogleIdentityMapper` 100 % (15/15), `OpenApiConfiguration` 96.4 % (53/55), `GlobalExceptionHandler` 92.3 % (24/26); puertos sin datos.
- CSV/XML generados por `mvn verify`: `backend/target/site/jacoco/jacoco.csv` (6 113 B) y `jacoco.xml` (158 643 B); `jacoco:report` y `jacoco:check` configurados en `pom.xml:118-168`.

### Gate 4 · Duplicación y calidad (SonarQube)

- Análisis: `cd backend && ./mvnw -B -ntp -l /tmp/HIST-010/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml` → `ANALYSIS SUCCESSFUL` y `SCM revision ID '508a8501ae301a18a580c2ea6fb8dedd135cd6ef'` (log líneas 122 y 126). El plugin 4.0.0.4121 avisa de versión antigua (informativo). El análisis se subió a la rama por defecto del proyecto `app-house-backend` (revisión `508a850`), igual que en REPORT-009.
- MCP `sonarqube_get_component_measures` (`app-house-backend`): `duplicated_lines_density` 0.0 %, `duplicated_lines` 0, `duplicated_blocks` 0, `duplicated_files` 0; `new_duplicated_lines_density` 0.0; `new_lines` 2472; `ncloc` 2193.
- MCP `sonarqube_get_project_quality_gate_status`: **ERROR** — `new_coverage` 93.2 ≥ 80 OK, `new_duplicated_lines_density` 0.0 ≤ 3 OK, `new_violations` 1 > 0 **ERROR**. La única violación nueva es `java:S3330` MINOR (vulnerability) en `SecurityConfiguration.java:101` → `SEC-001` (intencional por el patrón CSRF aprobado). Sin condiciones Blocker/Critical/High.
- MCP `sonarqube_search_sonar_issues_in_projects`: 1 issue de seguridad abierto (`SEC-001`) y 1 MAJOR `java:S8786` en `User.java:25` (`VAL-001`, heredado). Medidas informativas: `bugs` 0, `vulnerabilities` 1 (S3330), `security_hotspots` 0, `code_smells` 1, `complexity` 277, `cognitive_complexity` 86, `sqale_index` 20 min; en código nuevo: `new_bugs` 0, `new_code_smells` 0, `new_vulnerabilities` 1.

### Gate 5 · Criterios de aceptación (`docs/backlog/HIST-010.md`)

| CA | Evidencia medida en `508a850` |
|---|---|
| 1 | `./mvnw verify` en `backend/`: `BUILD SUCCESS`, 176 pruebas / 0 fallidas / 0 errores / 0 omitidas (gate 2). |
| 2 | `GoogleAuthenticationService.java:78-92` guarda `PENDING` con email normalizado, nombre y apellidos, `groupId`/`approvedAt` nulos; `GoogleAuthenticationServiceTest.newUserIsSavedAsPendingBeforeDenial` (con `InOrder`: `save` antes del evento `DENIED` y la excepción); `OAuth2LoginSuccessHandlerTest.rejectedLoginClearsContextInvalidatesSessionAndDelegates403`; integración `AuthApiIntegrationTest.newGoogleUserIsPersistedPendingAndRejectedWith403Uniform` (`:134-157`) comprueba la fila `PENDING` persistida (`Grace`/`Hopper`) tras el 403. |
| 3 | `GoogleAuthenticationService.java:58-76` exige `emailVerified` y dominio permitido normalizado (`:47-51`, `:69-72`); `AuthSettings.java:21-38` normaliza y valida la lista (`application.yml:54`, defecto `gmail.com,googlemail.com`); tests `unverifiedEmailIsDeniedBeforeRepositoryAccess`, `disallowedDomainIsDenied`, `configuredDomainsAreNormalizedAndComparedCaseInsensitively`, `defaultGmailDomainRejectsOtherConfiguredDomains`, `malformedEmailIsDeniedAsDisallowedDomain`, `AuthSettingsTest` (4), `AuthConfigurationTest` (2); integración `unverifiedEmailIsRejectedWith403AndDoesNotCreateUser` (`:160-169`, 403 y sin alta). |
| 4 | `pendingUserIsDeniedWithoutSaving`, `rejectedUserIsDeniedWithoutSaving`, `disabledUserIsDeniedWithoutSaving` (excepción con motivo interno y evento `DENIED`); `GlobalExceptionHandlerTest.authenticationExceptionReturns401UniformWithoutLeakingMessage` y `accessDeniedExceptionReturns403UniformWithoutLeakingMessage`; integración `newGoogleUserIsPersistedPendingAndRejectedWith403Uniform` (`:134-157`: 403 `ACCESS_DENIED`/`Acceso denegado`, `details: []`, sin email ni `USER_PENDING`) y `meReturns403UniformWhenUserIsNoLongerApproved` (`:172-191`); `GlobalExceptionHandler.java:96-108`. |
| 5 | `OAuth2LoginSuccessHandler.java:61-68` guarda el `SecurityContext` con email como principal y redirige 302; `AuthMeService.java:47-57` resuelve el grupo; `AuthController.java:71-78` + `MeResponse.java:7`/`GroupResponse.java`; tests `approvedUserCompletesLoginAndPublishesSuccessEvent`, `approvedUserSavesEmailPrincipalInSessionAndRedirects`, `AuthMeServiceTest.approvedUserWithGroupReturnsCurrentUserWithGroup`; integración `approvedGoogleLoginCreatesSessionAndMeReturnsUserWithGroup` (`:112-131`: 302 a `/`, `/me` 200 con email, nombre, apellidos y grupo `Root`). |
| 6 | `AuthController.java:102-114` (`SecurityContextLogoutHandler`, invalida sesión y cookie `JSESSIONID` con `Max-Age=0`); integración `logoutWithCsrfReturns204InvalidatesSessionAndClearsCookie` (`:194-210`: 204, cookie expirada, sesión inválida, `/me` posterior 401), `logoutWithoutCsrfReturns403UniformAndKeepsSession` (`:213-230`), `logoutWithRealCsrfCookieAndPlainHeader...` (`:233-270`, `:273-315`); `devops` it.2 en `dind` midió `401`/`403` HTTP real según CSRF (el `204` autenticado no es reproducible por HTTP real sin flujo Google; cubierto por MockMvc, ver Operación). |
| 7 | Puerto de dominio `AccessEventPublisher.java` usado en `GoogleAuthenticationService.java:96-97,104-105`; adaptador no-op `NoOpAccessEventPublisher.java:10-16` cableado en `AuthConfiguration.java:30-33`; `GoogleAuthenticationServiceTest` verifica `publish` con `ArgumentCaptor`/`InOrder` en éxito (`:67-71`), alta pendiente (`:98-105`) y rechazos (`:168`, `:208-211`, `:226-229`), sin acoplar el login a logs. |
| 8 | Los 7 casos simulados sin llamadas reales: nuevo (`newGoogleUserIsPersistedPendingAndRejectedWith403Uniform`), pendiente (`pendingUserIsDeniedWithoutSaving`), rechazado (`rejectedUserIsDeniedWithoutSaving`), aprobado (`approvedUserCompletesLoginAndPublishesSuccessEvent` + integración), deshabilitado (`disabledUserIsDeniedWithoutSaving`), email no verificado (`unverifiedEmailIsDeniedBeforeRepositoryAccess` + integración), dominio no permitido (`disallowedDomainIsDenied`). Claims simulados con `OidcIdToken`/`DefaultOidcUser`/`OAuth2AuthenticationToken` (`AuthApiIntegrationTest.java:392-424`); `git grep` en `backend/src/test` de `accounts.google.com`/`oauth2.googleapis.com`/`RestTemplate`/`WebClient`/`HttpClient`: única coincidencia la aserción del `Location` (`AuthApiIntegrationTest.java:321`); `oauthAuthorizationEndpointRedirectsToGoogleWithoutOutboundCall` (`:317-325`) y `oauthCallbackFailureReturns401Uniform` (`:328-334`). |
| 9 | `OpenApiConfiguration.java:35-113` (esquema `sessionCookie` sobre cookie `JSESSIONID`, paths OAuth2 y seguridad de `/me`/logout) y anotaciones en `AuthController.java:47-101`; `AuthApiIntegrationTest.openApiInLocalProfileDocumentsAuthEndpointsSchemeAndErrors` (`:337-358`) verifica `sessionCookie`, 302/403 de `/oauth2/authorization/google`, 302/401/403 de `/login/oauth2/code/google`, 200/401/403 de `/me` y 204/401/403 de logout; docs deshabilitados por defecto (`application.yml:44-49`). |
| 10 | `pom.xml:118-168` genera CSV/HTML/XML y `check` global; `mvn verify` produjo `backend/target/site/jacoco/jacoco.csv`; cobertura nuevo/modificado **95.9 %** (301/314) ≥ 80 % y global 97.8 %; Sonar `new_line_coverage` 96.2 %. |
| 11 | `application.yml:21-22` `client-id: ${GOOGLE_CLIENT_ID}` y `client-secret: ${GOOGLE_CLIENT_SECRET}` sin valores por defecto; `docker-compose.yml:21-22` obligatorias (`:?`); `.env.example:48-49` vacías; `backend/src/test/resources/application.properties:3-4` valores ficticios; gate 6 sin secretos, gate 7 OSV 0; `devops` verificó imagen/historial/compose sin secretos (Operación). |

### Gates 6-8 · Seguridad

- **Secretos (gate 6):** `git grep -n -E 'GOCSPX-|AIza[0-9A-Za-z_-]{20,}|ya29\.|PRIVATE KEY-----' -- ':!docs/backlog' ':!docs/reports'` → rc=1 (0 coincidencias). Barrido de líneas añadidas `git diff a3a82c2..508a850 -- backend docker-compose.yml .env.example | grep '^+' | grep -i -E '(password|passwd|secret|token|api[_-]?key|private[_-]?key)'`: solo referencias a `${GOOGLE_CLIENT_ID}`/`${GOOGLE_CLIENT_SECRET}`, textos de README/docs, nombres de clases de Spring Security y valores ficticios (`test-google-client-id`/`test-google-client-secret`, `backend/src/test/resources/application.properties:3-4`). `.env` está en `.gitignore:4`; Sonar `security_hotspots` 0; la Operación de `devops` confirma 0 secretos en imagen, historial y compose.
- **Vulnerabilidades (gate 7):** `./mvnw -o dependency:list` (`/tmp/HIST-010/deps-runtime.txt`: 123 entradas; `/tmp/HIST-010/deps-test.txt`: 170 entradas; 170 coordenadas únicas) y `python3 /tmp/HIST-010/osv_querybatch.py …` contra `POST https://api.osv.dev/v1/querybatch` (solo ids, sin `/v1/query`): **0 avisos** en las 170 coordenadas. Primera consulta de control `org.apache.logging.log4j:log4j-core:2.14.1` → **8 avisos** (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`, `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, `GHSA-jfh8-c2jp-5v3q`, `GHSA-p6xc-xr62-6r2g`, `GHSA-vc5p-v9hr-52mj`): la consulta funciona. Informativo no medido: plugin de versiones desactualizadas. Imagen runtime: los paquetes APK ya se midieron (0 avisos OSV, REPORT-009) sobre la misma base, sin cambios en `Dockerfile` (Operación).
- **Código (gate 8):** validación de entrada en dominio: `GoogleAuthenticationService.java:55-100` (email verificado, `User.normalizeEmail`, dominio exacto normalizado `:47-51`/`:69-72`, nombres no vacíos `:74-76`, alta `PENDING` `:78-92`, solo `APPROVED` completa login `:95-99`) y `GoogleIdentityMapper.java:12-35` (solo claims `email`/`email_verified`/`given_name`/`family_name`/`sub`, booleano o texto `"true"`); revalidación de estado en cada `/me` (`AuthMeService.java:31-58`, `AuthController.java:71-78`); errores centralizados uniformes sin motivo, email ni traza (`GlobalExceptionHandler.java:96-108`, `AuthEntryPoint.java:23-29`, `AuthAccessDeniedHandler.java:22-28`, `OAuth2LoginSuccessHandler.java:69-77` que además limpia contexto e invalida sesión, `OAuth2LoginFailureHandler.java:24-34`); CSRF activo con cookie `XSRF-TOKEN` y cabecera `X-XSRF-TOKEN` (`SecurityConfiguration.java:88-102`); cookie de sesión `HttpOnly`, `SameSite=Lax`, `Secure` por `APP_SESSION_COOKIE_SECURE` (`application.yml:27-32`), borrado de `JSESSIONID` con `Max-Age=0` y `HttpOnly` (`AuthController.java:105-113`); respuestas `/me` solo con DTO (`MeResponse.java:7`, `GroupResponse.java`, `AuthResponseMapper.java:14-19`), el motivo del rechazo solo viaja en `AccessEvent`/`AccessDenialReason` y `AuthAccessDeniedException`; sin logs en `auth` (`NoOpAccessEventPublisher.java:12-15`; único `log.error` en `GlobalExceptionHandler.java:112` con URI y traza); credenciales de Google solo por entorno (`application.yml:21-22`). Hallazgos no bloqueantes: `SEC-001` (Baja) y `VAL-001` (Media heredado). No se ejecutó prueba dinámica de fijación de sesión (comportamiento por defecto de Spring Security; no exigido por el DESIGN).

### Gate 11 · Documentación

- `backend/README.md`: `git diff --shortstat 1de9411..508a850 -- backend/README.md` = 140 inserciones / 26 borrados; documenta arquitectura `auth`, variables de entorno y cookies, flujo de login OAuth2/OIDC, `/api/v1/auth/me`, `POST /api/v1/auth/logout`, CSRF (valor plano en `X-XSRF-TOKEN`), 401/403 uniformes, eventos de acceso, pruebas sin Google, OpenAPI y despliegue.
- `.env.example:43-60` documenta `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `APP_AUTH_ALLOWED_EMAIL_DOMAINS`, `APP_AUTH_SUCCESS_REDIRECT_URI` y `APP_SESSION_COOKIE_SECURE` sin valores sensibles.
- OpenAPI: `OpenApiConfiguration.java:35-113` y `AuthController.java:47-101`; verificado por test (CA9).
- Artefactos presentes y coherentes: `docs/backlog/HIST-010.md`, `docs/design/DESIGN-010.md` (G1 Aprobado), `docs/adr/ADR-006.md`, `docs/reports/REPORT-010.md`.

### Restricciones de entorno y notas

- `sonar-scanner` CLI no instalado; se usó el MCP `sonarqube` y el plugin Maven `sonar-maven-plugin:4.0.0.4121` con el token de entorno (sin imprimirlo). El análisis actualizó el proyecto `app-house-backend` (rama por defecto), revisión `508a850`.
- OSV no tiene CLI/`osv-scanner` en la máquina; se consultó por `querybatch` con la consulta de control como primera entrada y salida solo de ids.
- No se modificó código ni tests; los ficheros ajenos del árbol de trabajo (`docs/backlog/*`, `sesion*.json`, `backend/.sonar/`) no se tocaron ni se commitearon.
- La rama contiene `eeebad8` ("actualiza framework", `.opencode/`, `AGENTS.md`, `docs/framework/FRAMEWORK.md`) ajeno al origen; se refleja en gate 13 para `review`.

## Historial

- it.1 (2026-12-21): operación en `dind` sobre `2c25a8f` (incluye el commit de `docker-compose.yml`): gate 12 ❌ por `DEP-001` (Alta: logout con CSRF real devuelve 403); resto de comprobaciones operativas correctas y `DEP-002` (Baja, reproducibilidad bit a bit). Vuelve a `dev`.
- it.2 (2026-12-22): reejecución de operación en `dind` sobre `508a850` (arreglo de `DEP-001`): gate 12 ✅; `POST /api/v1/auth/logout` con cookie `XSRF-TOKEN` real y cabecera `X-XSRF-TOKEN` plana devuelve `401 UNAUTHENTICATED` sin sesión (antes `403`), `403 ACCESS_DENIED` sin CSRF o con cabecera incorrecta/ausente; `204` con sesión autenticada queda cubierto por `AuthApiIntegrationTest.java:249-271` (no reproducible por HTTP real sin flujo Google). Resto de comprobaciones confirmadas (build 53 s, imagen `288 407 865 B`, digests sin cambios, `healthy`, ping/readiness 200, `/me` 401 uniforme, `/oauth2/authorization/google` 302 sin salida, `10001:10001`/`read_only`/`cap_drop: ALL`, 0 secretos, recuperación tras reinicio con sesiones en memoria perdidas). El 2.º build `--no-cache` no se pudo medir en it.2 por DNS transitorio de `dind` (`apk upgrade`, exit 99); se reutiliza it.1. `DEP-002` (Baja) sigue abierto.
- verify it.1 (2026-12-22): verificación completa sobre `508a850` (HEAD): gates 1-11 ✅ — compila (`BUILD SUCCESS`), 176/176 pruebas, cobertura nuevo/modificado 95.9 % (301/314; global 97.8 %), duplicación 0.0 % (Sonar; quality gate ERROR solo por `java:S3330` MINOR → `SEC-001`), CA1-CA11 con evidencia, 0 secretos, OSV 170 coordenadas → 0 vulnerabilidades con control `log4j-core:2.14.1` → 8 avisos, seguridad de código revisada con `file:línea`, documentación al día; 9-10 n.a. (Feature); gate 12 corresponde a `devops` (✅ en `508a850`); gate 13 parcial (cadena completa salvo PR sin abrir y `508a850` sin push). Hallazgos: `SEC-001` (Baja, cookie CSRF sin HttpOnly intencional), `VAL-001` (Media heredada de REPORT-009), `DEP-002` (Baja); sin Críticos/Altos ni excepciones. Sin retorno a `dev`; pasa a `review`.
- review it.1 (2026-12-22): auditoría sobre `508a850` (HEAD). Reverificación `git diff --stat 508a850..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacía: lo verificado sigue vigente. Gates 1-12 ✅ (9-10 n.a.); gate 13 parcial por PR no abierta y `508a850` sin push (acción humana). Ficha G2 completada con recomendación **Aprobado con observaciones** y condiciones para el merge. Sin Críticos/Altos; abiertos `VAL-001` Media (heredado, planificado), `REV-001` Media (`eeebad8` "actualiza framework" ajeno al origen y fuera de formato en la rama), `REV-002` Media (PR no abierta/`508a850` sin push), `SEC-001` Baja (`EXC-001` pendiente de aprobar en G2), `DEP-002` Baja, `REV-003` Baja (ficheros ajenos sin commitear: `docs/backlog/*` modificados/untracked, `sesion*.json`, `backend/.sonar/`). Desviaciones de dev no cambian decisiones aprobadas (G1 no se reabre). Sin retorno a `dev`/`architect`; pasa a G2 con observaciones y condiciones.
- G2 (2026-12-22): decisión de la persona que responde a G2: **Aprobado con observaciones**; se aprueba `EXC-001` (`SEC-001` Baja). Responsable distinto de quien generó el cambio: Sí. Quedan pendientes de persona las condiciones para el merge (push de `508a850`/`60d2269`, abrir PR con revisor técnico distinto del autor, decidir sobre `eeebad8`, no incluir ficheros ajenos). Sin push ni merge realizados por el agente.
