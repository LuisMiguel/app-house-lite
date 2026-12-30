# REPORT-038

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-038 (Deuda técnica de seguridad y calidad: SEC-010, VAL-016, VAL-017, VAL-019) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | _(pendiente de verify/review)_ |
| **Verificado (ver Gates)** | _(pendiente de verify/review)_ |
| **Debes mirar tú** | _(pendiente de verify/review)_ |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-038.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-038.md` / `docs/adr/ADR-030.md` · Rama: `feature/HIST-038-security-quality-debt` · Commit verificado: `b6b1f0c` · Iteraciones: dev 1, devops 1, verify 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-038/mvn-verify.log verify` → `BUILD SUCCESS` (3:17 min) | b6b1f0c |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 1099 ejecutados, 0 fallos, 0 errores, 0 omitidos (mismo log) | b6b1f0c |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `scripts/jacoco-coverage.py` → 88.9 % (432/486 líneas, nivel clase) ≥ 80 %; JaCoCo check global OK; Sonar `new_coverage` 95.0 % (`new_line_coverage` 97.1 %, `new_branch_coverage` 89.9 %); global 95.2 % (informativa) | b6b1f0c |
| 4 | Duplicación | ✅ | Sonar `duplicated_lines_density` 1.2 % (310 líneas, 15 bloques); `new_duplicated_lines_density` 0.51268 % ≤ 5 % | b6b1f0c |
| 5 | Criterios de aceptación | ✅ | CA1-CA8 con evidencia; ver «Detalle de verificación» | b6b1f0c |
| 6 | Secretos | ✅ | `scripts/secret-scan.py --base origin/master` → 0 secretos/0 a revisar; Sonar `security_hotspots` 0 / `new_security_hotspots` 0; sin secretos en ficheros modificados ni despliegue | b6b1f0c |
| 7 | Vulnerabilidades críticas | ✅ | Sin cambios en manifiestos (`backend/pom.xml`, `frontend/package*.json`) ni imágenes: no aplica nueva consulta OSV (FRAMEWORK §7); 0 vulnerabilidades críticas nuevas; Sonar `vulnerabilities` 1 preexistente (`java:S3330`) | b6b1f0c |
| 8 | Seguridad de código | ✅ | Validación de entrada, errores centralizados sin cambios, sin datos sensibles en logs/`toString`; ver detalle con fichero:línea | b6b1f0c |
| 9 | Regresión (Bugfix) | n.a. | Feature | |
| 10 | Tests intactos (Refactor) | n.a. | Feature | |
| 11 | Documentación | ✅ | `backend/README.md` actualizado (CSRF por defecto, `StoredState` serializable, pruebas, historial); `git diff --stat origin/master..HEAD -- backend/README.md` = `+18 -14`; sin OpenAPI/BD/config/frontend modificados | b6b1f0c |
| 12 | Operación | ✅ | Estático (sin cambios de despliegue); ver sección Operación; `git diff --stat ceb7a34..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore backend/pom.xml backend/src/main/resources/application*.yml .env.example frontend` vacío | ceb7a34 / b6b1f0c |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

Sin hallazgos nuevos. Cierre verificado en Sonar (no quedan abiertos `java:S4502`, `java:S2441` x2 ni `java:S6218` x3): SEC-010, VAL-016, VAL-017 y VAL-019 resueltos. Único issue abierto del proyecto: `java:S3330` MINOR en `SecurityConfiguration.java:121` (creado 2026-12-22, preexistente y fuera del alcance aprobado: cookie `XSRF-TOKEN` legible exigida por HIST-017).

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna / lista (si alguna cambia una decisión aprobada → reabre G1).

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: número, autor, revisor técnico, ¿distinto del autor?

## Operación (solo si aplica)

Gate 12 cumplido **estáticamente**: el cambio no toca artefactos de despliegue, configuración, dependencias ni variables de entorno, por lo que no hay mediciones nuevas de build, salud, arranque ni recuperación (DESIGN-038, plan fila 5 y "Sin despliegue").

### Comprobaciones estáticas ejecutadas (commit `ceb7a34`)

- **Ficheros cambiados vs base (`902b5c5`):** `python3 scripts/repo-state.py` → 14 ficheros, todos `backend/src/main/java/**` (6), `backend/src/test/java/**` (4, incluidos 2 borrados), `backend/README.md`, `docs/design/DESIGN-038.md`, `docs/adr/ADR-030.md`. `git diff 902b5c5..HEAD -- backend/src backend/README.md` confirma que el diff no incluye `docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`, `backend/src/main/resources/application*.yml`, `.env.example`, `pom.xml`, frontend ni scripts.
- **Artefactos de despliegue intactos (lectura estática del estado actual, sin cambios en el diff):**
  - Versiones fijadas: `docker-compose.yml:5` (`app-house-backend:${APP_IMAGE_TAG:-0.1.0}`), `docker-compose.yml:94` (`app-house-frontend:${APP_FRONTEND_IMAGE_TAG:-0.1.0}`), `docker-compose.yml:133` (`postgres:17.6-alpine@sha256:…`); `backend/Dockerfile:9` y `backend/Dockerfile:28` (imágenes base con tag exacto + digest; sin `latest`).
  - No root: `backend/Dockerfile:60` (`USER 10001:10001`); `docker-compose.yml:78-84` (`read_only`, `cap_drop: ALL`, `no-new-privileges`).
  - Salud, dependencias y recuperación: `docker-compose.yml:69-75` (healthcheck backend + `restart: unless-stopped`), `docker-compose.yml:11-13` y `98-100` (`depends_on` con `condition: service_healthy`), `docker-compose.yml:104-110` (healthcheck nginx + `restart: unless-stopped`), `docker-compose.yml:140-148` (healthcheck postgres).
  - Build reproducible: `backend/Dockerfile:13,31` (`ARG SOURCE_DATE_EPOCH=1798502400`) y `docker-compose.yml:10` (`SOURCE_DATE_EPOCH` por defecto `1798502400`).
  - Variables por entorno: `backend/src/main/resources/application.yml:5-7,19-20,32-33,79-82` usan placeholders `${...}`; `.env.example` mantiene solo nombres y valores vacíos/no sensibles para credenciales (`APP_DB_PASSWORD=`, `GOOGLE_CLIENT_SECRET=`, `APP_MAILBOX_TOKEN_ENCRYPTION_KEY=`, etc.) y tags fijos `0.1.0` (`:21-22`).
- **Secretos en ficheros modificados:** búsqueda con `grep` de patrones de credenciales (`password=`, `secret=`, `api_key=`, `BEGIN … PRIVATE KEY`, `ghp_…`, `AKIA…`) sobre `backend/src` y `backend/README.md`: sin coincidencias de credenciales reales introducidas por el diff. Los literales de prueba de los ficheros modificados son ficticios y sintéticos: `MailboxSettingsTest.java:14-15` (`0123456789abcdef0123456789abcdef`), `MailboxSettingsTest.java:64-70` (`"secret"`), `MailAttachmentDomainModelTest.java` (bytes `{1,2,3}` / `"secret-name.pdf"`), `HttpSessionOAuthStateStoreTest.java` (ids `10L`/`20L`). Sin secretos en el código ni en el README.

### No medido

- No se ejecutaron `time docker build`, `docker compose up -d --wait`, `docker compose ps`, prueba de recuperación ni segundo build sin caché: el DESIGN-038 (fila 5 y "Sin despliegue") no requiere nuevas medidas al no cambiar ningún artefacto de despliegue, dependencia ni variable de entorno. No se estiman cifras.

## Detalle de verificación (solo valores medidos)

**Comandos ejecutados (commit `b6b1f0c`).**

- **Gate 1-2:** en `backend/`, `./mvnw -B -ntp -l /tmp/HIST-038/mvn-verify.log verify` → `BUILD SUCCESS` (03:17 min); `python3 scripts/mvn-summary.py /tmp/HIST-038/mvn-verify.log` → `tests: 1099 ejecutados, 0 fallos, 0 errores, 0 omitidos`; `jacoco: All coverage checks have been met.`
- **Gate 3:** `python3 scripts/jacoco-coverage.py` (base `9888b10`) → `SecurityConfiguration` 100 % (32/32), `MailAttachmentDownloadService` 81.8 % (234/286), `MailAttachment` 100 % (14/14), `MailboxSettings` 97.9 % (93/95), `HttpSessionOAuthStateStore` 100 % (59/59); **nuevo/modificado 88.9 % (432/486, nivel clase) → CUMPLE**; global 97.2 % (informativa). Sonar al mismo commit: `new_coverage` 95.0 % ≥ 80 % (`new_line_coverage` 97.1 %, `new_branch_coverage` 89.9 %); `coverage` 95.2 %.
- **Gate 4 y CA6 (SonarQube, MCP `sonarqube`, proyecto `app-house-backend`):** en `backend/`, `./mvnw -B -ntp -l /tmp/HIST-038/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.junit.reportPaths=target/surefire-reports -Dsonar.exclusions=target/**,.sonar/** -Dsonar.working.directory=/tmp/HIST-038/scannerwork -Dsonar.scm.revision=b6b1f0c` → `SCM revision ID 'b6b1f0c'`, `ANALYSIS SUCCESSFUL` (sin `.scannerwork` en el repo; `repo-state.py`: solo `utils/` sin seguimiento). Medidas: `ncloc` 20605, `coverage` 95.2 %, `new_coverage` 95.0 %, `line_coverage` 97.2 %, `new_line_coverage` 97.1 %, `branch_coverage` 90.1 %, `new_branch_coverage` 89.9 %, `duplicated_lines_density` 1.2 % (310 líneas, 15 bloques), `new_duplicated_lines_density` 0.51268 %, `violations` 1 (`new_violations` 1), `bugs` 0, `vulnerabilities` 1, `code_smells` 0, `security_hotspots` 0 / `new_security_hotspots` 0, complejidad 2829 / cognitiva 1725 (informativos). `search_sonar_issues_in_projects` (OPEN/CONFIRMED): **1 solo issue**, `java:S3330` MINOR en `SecurityConfiguration.java:121`, creado 2026-12-22 (preexistente, fuera del alcance; `java:S4502`, `java:S2441` x2 y `java:S6218` x3 ya no están abiertos). `search_security_hotspots`: 0. Quality Gate `ERROR` **solo** por `new_violations`=1 (ese issue preexistente en la ventana de new code); `new_coverage` 95.0 OK y `new_duplicated_lines_density` 0.51268 OK. `search_duplicated_files` no se invoca porque la duplicación global/nueva está muy por debajo del umbral.
- **Gate 6:** `python3 scripts/secret-scan.py --base origin/master` → alcance `9888b10`, `ficheros .env versionados: 0`, `secretos confirmados (patron de token): 0`, `a revisar (clave con valor literal): 0`, `lint en lineas anadidas: 0`. Sin cambios en ficheros de despliegue ni en `application*.yml`, `.env.example`, `pom.xml` o `frontend/package*.json` (`repo-state.py`: 15 ficheros cambiados, todos `backend/src/main/java` (6), `backend/src/test/java` (4 + 2 borrados), `backend/README.md` y `docs/{design,adr,reports}`).
- **Gate 7:** no se ejecuta OSV de nuevo: manifiestos (`backend/pom.xml`, `frontend/package.json`, `frontend/package-lock.json`) e imágenes sin cambios en el diff, por lo que el control previo sigue vigente (FRAMEWORK §7). Gate 7 = 0 vulnerabilidades críticas de dependencias; el `vulnerabilities`=1 de Sonar es el `java:S3330` preexistente (MINOR) ya descrito.
- **Gate 8 (lectura con fichero:línea, sin hallazgos):** `SecurityConfiguration.java:120-122` conserva `CookieCsrfTokenRepository.withHttpOnlyFalse()`, `CsrfTokenRequestAttributeHandler` con `setCsrfRequestAttributeName(null)` y el matcher CSRF por defecto; `AuthEntryPoint`/`AuthAccessDeniedHandler` y `GlobalExceptionHandler` (no modificados) mantienen errores centralizados y `403 CSRF_TOKEN_INVALID`. `MailboxSettings.java:33-51,97-99,125-129` valida entradas sin mostrar valores y redacta `clientId`/`clientSecret`/`tokenEncryptionKey`; `MailAttachment.java:13-20,41-46` copias defensivas y `toString` sin contenido binario; `MailAttachmentDownloadService.java:574-591` `TaskResult` es clase privada estática sin `toString` con contenido y un solo uso interno (`:362-379,473`), sin logs de `content` (logs de `:181-544` solo registran motivo/estado); `HttpSessionOAuthStateStore.java:131-135` `StoredState` serializable con `serialVersionUID`; sin loggers en las clases modificadas. Sin loggers ni `System.out` nuevos en el diff.
- **Gate 5 (CA con evidencia):**
  - CA1 ✅: `mvn verify` `BUILD SUCCESS`; 1099/1099 pruebas; cobertura nuevo/modificado 88.9 % (clase) ≥ 80 % y Sonar `new_coverage` 95.0 %.
  - CA2 ✅: `SecurityConfiguration.java:120-122` sin `requireCsrfProtectionMatcher` (matcher por defecto); `ApiCsrfProtectionMatcher.java` y `ApiCsrfProtectionMatcherTest.java` eliminados (`repo-state.py`); `AuthApiIntegrationTest.java:456-486` (POST/PUT/PATCH/DELETE `/api/v1/auth/logout` → `403 CSRF_TOKEN_INVALID`; `GET /api/v1/auth/me` 200; `GET /api/v1/ping` 200), `:488-507` (`POST /login/oauth2/code/google` fuera de `/api/v1/**` → `403 CSRF_TOKEN_INVALID` sin crear sesión ni evento), `:509-526` (`GET`/`HEAD`/`OPTIONS`/`TRACE` sin `403` ni `CSRF_TOKEN_INVALID`); `java:S4502` ausente de issues abiertos.
  - CA3 ✅: `HttpSessionOAuthStateStore.java:131-135` `StoredState implements Serializable` y `serialVersionUID = 1L`; pruebas `HttpSessionOAuthStateStoreTest.java:177-199` (round-trip del mapa de sesión, `Serializable`, consumo único conservando cuenta/actor/caducidad y borrado del atributo) y `:201-220` (estado deserializado caducado se rechaza y elimina); se conservan TTL/límite 5/poda (`:54-175`); `java:S2441` x2 ausentes de issues abiertos.
  - CA4 ✅: `MailboxSettings.java:101-121` `equals`/`hashCode` con `Arrays.equals`/`Arrays.hashCode` sobre `tokenEncryptionKey`, copias defensivas `:50,97-99`, `toString` `:124-129`; `MailAttachment.java:13-20` copias defensivas, `:22-39` igualdad/hash por contenido, `:41-46` `toString` con `content=***`; pruebas `MailboxSettingsTest.java:59-76` y `MailAttachmentDomainModelTest.java:224-268` (igualdad/desigualdad por contenido, nombre y MIME, hash coherente, mutación externa no altera, nulo sin fuga); `java:S6218` x2 ausentes de issues abiertos.
  - CA5 ✅: `MailAttachmentDownloadService.java:574-591` `TaskResult` clase privada estática (`record()`/`content()`, sin `equals`/`hashCode`/`toString` con contenido ni logs); `git diff` sin cambios en `MailAttachmentDownloadServiceTest` y pruebas de descarga/integración pasan en `mvn verify`; `java:S6218` del servicio ausente de issues abiertos.
  - CA6 ✅: Sonar `b6b1f0c`: 1 solo issue abierto (`java:S3330` preexistente, 2026-12-22); 0 hotspots; 0 nuevos bugs/vulnerabilidades/code smells en los ficheros modificados; QG `ERROR` solo por `new_violations`=1 de ese issue preexistente ajeno al alcance (DESIGN-038 línea 23).
  - CA7 ✅: `repo-state.py` (base `9888b10`) → sin cambios en `docs/api`, migraciones `backend/src/main/resources/db`, `application*.yml`, `.env.example`, `docker-compose.yml`, `Dockerfile` ni `frontend`; `backend/README.md` actualizado (`:587-594` matcher por defecto, `:644-650` `StoredState` serializable, `:100-104` árbol sin `ApiCsrfProtectionMatcher`, `:1305` pruebas, `:1425-1428` `AuthApiIntegrationTest`, `:1714` historial; `grep` de `ApiCsrfProtectionMatcher` solo aparece en el historial `:1714` como eliminado).
  - CA8 ✅: `secret-scan.py` 0 secretos; datos de prueba sintéticos (`MailboxSettingsTest.java:63-68`, `MailAttachmentDomainModelTest.java:226-246`); `toString` redactados (`MailboxSettings.java:125-129`, `MailAttachment.java:42-46`) y asserts de no fuga (`MailAttachmentDomainModelTest.java:234-237,267`); `TaskResult` sin `toString` con contenido y sin registrarse en logs.
- **Gate 11:** `backend/README.md` coherente con la implementación; sin referencias obsoletas al matcher eliminado ni a CSRF acotado a `/api/v1/**` (solo mención histórica en el changelog); `docs/api/*` sin cambios.
- **Gate 12:** `git diff --stat ceb7a34..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore backend/pom.xml backend/src/main/resources/application*.yml .env.example frontend` → vacío; la sección Operación medida en `ceb7a34` sigue siendo coherente con `b6b1f0c` (solo añade `REPORT-038`).

## Historial

- it.1 (2026-12-30): `devops` — Gate 12 ✅ estático: 0 cambios en `docker-compose.yml`, `backend/Dockerfile`, `application*.yml`, `.env.example`, variables de entorno, dependencias ni imágenes; 0 secretos en los ficheros modificados; sin mediciones nuevas de build/salud/arranque (DESIGN-038, fila 5). Sin hallazgos `DEP-` nuevos.
- it.1 (2026-12-30): `verify` — Gates 1-8 y 11 ✅ en commit `b6b1f0c` (`mvn verify` 1099/1099; cobertura nuevo/modificado 88.9 % clase / Sonar `new_coverage` 95.0 %; duplicación nueva 0.51268 %; Sonar sin issues nuevos en el diff: SEC-010, VAL-016, VAL-017 y VAL-019 cerrados; QG `ERROR` solo por `java:S3330` preexistente fuera de alcance; 0 secretos; CA1-CA8 con evidencia; README al día; Operación de `devops` coherente). Sin hallazgos `VAL-`/`SEC-` nuevos.
