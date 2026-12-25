# REPORT-019

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-019 (Conexión de una cuenta de Gmail mediante OAuth2) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Aprobado con observaciones · Motivo: sin hallazgos Crítico/Alto ni gates fallidos (4 Media y 1 Baja con acción planificada); antes del merge hay que publicar el commit `9dec998` en la PR y corregir sus metadatos (REV-015/REV-016), y obtener la revisión técnica de una persona distinta del autor |
| **Verificado (ver Gates)** | 10 de 10 gates aplicables cumplidos (7, 9 y 10 n.a.) · hallazgos abiertos: C/A/M/B = 0/0/4/1 |
| **Debes mirar tú** | 1) Confirmar el push de `9dec998` (la rama local está `ahead 1`; la PR #11 apunta a `206c569`) y corregir título/cuerpo de la PR (HIST-019, enlace a REPORT-019): REV-015/REV-016. 2) Revisor técnico distinto del autor: la PR no tiene revisores ni `reviewRequests`; es requisito de Done/git.md para el merge. 3) Riesgos RSK-131…RSK-136 (ya aceptados en G1) y confirmar que no hay excepciones que aprobar. 4) Planificar VAL-016, VAL-017 y DEP-010 en cambios posteriores (no bloquean). 5) Gate 7 n.a.: no se ejecutó OSV porque no cambian manifiestos ni imágenes (justificado en DESIGN G1). |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | Persona responsable · 2026-12-25 · distinto de quien generó el cambio: Sí · **Aprobado con observaciones** (VAL-016, VAL-017, DEP-010, REV-015 y REV-016 con acción planificada; antes del merge: push de `9dec998`, corregir metadatos de la PR #11 y revisión técnica de una persona distinta del autor) |

## Metadatos

Origen: HIST-019 · Loop: Feature (Modo Completo) · DESIGN: DESIGN-019 (G1 aprobado 2026-12-25) · ADR: ADR-021 · PR: #11 (OPEN) / rama `feature/HIST-019-gmail-oauth-account` · Commit de código: `206c569` · Commit verificado: `9dec998` · Artefacto de despliegue: `9dec998` · Este REPORT: pendiente de commit (lo integra el orquestador antes de G2) · Iteraciones: dev 1, devops 1, verify 1, review 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-019/mvn-verify.log verify` en `backend/`: BUILD SUCCESS (01:51 min) | 9dec998 |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 704 ejecutados, 0 fallidos, 0 errores, 0 omitidos (`python3 scripts/mvn-summary.py /tmp/HIST-019/mvn-verify.log --wait 540`; unitarias, adaptadores REST, configuración/arranque, persistencia PostgreSQL efímera e integración MockMvc) | 9dec998 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py`: 98.5 % (1071/1087 líneas, nivel clase; umbral 80 % CUMPLE); global informativa 98.5 % (3520/3574). SonarQube `new_coverage` 96.5 % (3229 líneas a cubrir) | 9dec998 |
| 4 | Duplicación | ✅ | SonarQube `app-house-backend`: `duplicated_lines_density` 0.6 % (74/10576 ncloc) y nueva 0.24 % ≤ 5 %. Quality gate en ERROR solo por `new_violations=6` (triage en Detalle: 4 issues nuevos de fiabilidad → VAL-016/VAL-017; 2 preexistentes) | 9dec998 |
| 5 | Criterios de aceptación | ✅ | 18/18 CA con evidencia en tests/código/ejecución; tabla CA↔evidencia en **Detalle de verificación** | 9dec998 |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base origin/master`: 0 `.env` versionados; 1 «confirmado» es fixture de test `MailboxSettingsTest.java:84` (falso positivo, DEP-010 triageado); 16 «a revisar» son literales de test o nombres/campos no sensibles; 0 secretos en `application*.yml`, `.env.example` (valores vacíos) y `docker-compose.yml` (referencias `${...}`); Sonar security hotspots 0 | 9dec998 |
| 7 | Vulnerabilidades críticas | n.a. | Sin cambios en manifiestos ni imágenes: `git diff --name-only origin/master...HEAD -- backend/pom.xml frontend/package.json package.json` vacío y `backend/Dockerfile` sin cambios; DESIGN-019 (G1) declara OSV no aplicable | 9dec998 |
| 8 | Seguridad de código | ✅ | Lectura con fichero:línea: validación de entrada, autorización/alcance/roles, `state` de un solo uso, AES-256-GCM, token fuera de respuestas/logs/auditoría, redirección fija 302; errores OAuth siempre traducidos a redirección y errores REST centralizados. Detalle con referencias en **Detalle de verificación** | 9dec998 |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature (no Bugfix) | 9dec998 |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature (no Refactor) | 9dec998 |
| 11 | Documentación | ✅ | `backend/README.md` (+240/-20): endpoints `:975-981`, variables `:264-266`, estados/transiciones `:614-630`, flujo `:632-665`, Google Cloud y aviso 7 días `:657-665`, puertos/adaptadores `:575-612`, auditoría `:672-677`, pruebas `:799-803`, migración V8 `:307,322`; `docs/api/error-codes.md` (+19) con códigos nuevos `:46-47,83-91`; `docs/api/audit-actions.md` (+12) con acciones `:26-36,71`; OpenAPI verificado por `MailboxApiIntegrationTest.java:812-843` | 9dec998 |
| 12 | Operación | ✅ | Ver sección **Operación**: `docker-compose.yml:27-29` añade las variables de mailbox (obligatorias redirect/key, TTL opcional); tags/digests fijados verificados; build y rebuild `--no-cache` con tamaño idéntico; arranque healthy con Flyway hasta V8 (`mail_account`), fallo claro de arranque/configuración con clave/redirect inválidos o ausentes, recuperación tras reinicio, 0 secretos en imagen/config y usuario no root. | 206c569 (código) + 9dec998 (artefacto) |
| 13 | Trazabilidad | ✅ | Cadena completa: `docs/backlog/HIST-019.md` → `DESIGN-019` / `ADR-021` → módulo `mailbox` + `SecurityConfiguration` + catálogos → 15 ficheros de test de `mailbox` + `HexagonalArchitectureTest`/`AuditDomainCatalogTest` → `REPORT-019.md` → PR #11 (rama `feature/HIST-019-gmail-oauth-account`). Observaciones de PR en REV-015 (commit `9dec998` sin publicar en la PR) y REV-016 (título cita HIST-015; cuerpo sin enlace a REPORT) | 9dec998 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-010 | Media | `python3 scripts/secret-scan.py --base origin/master` termina con código 5 por 1 «secreto confirmado» de tipo `credenciales-en-url` en `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84` (`http://user:pass@example.com/cb`): es un fixture de prueba de URL inválida para verificar que se rechazan credenciales embebidas, no un secreto real ni está en la imagen o la configuración. El escáner también reporta 16 «a revisar» (literales de pruebas y nombres de variables/campos) y 1 lint `@SuppressWarnings` en `HttpSessionOAuthStateStore.java:100`, fuera del alcance de operación. | Acción planificada: `verify` debe triagear el resultado como falso positivo (gate 6); si se quiere evitar el código de salida 5, `dev` puede construir en el test el dato inválido sin literal completo (`user:pass@`) en un cambio posterior. No se tocó código de pruebas en esta etapa. **Triage verify (`9dec998`): falso positivo confirmado** (fixture de prueba, `MailboxSettingsTest.java:78-94`); no es secreto real ni está en imagen/config; acción opcional (dividir el literal del fixture) en cambio posterior; no bloquea gate 6. |
| VAL-016 | Media | SonarQube `java:S2441` (x2) en `backend/src/main/java/com/apphouse/mailbox/infrastructure/oauth/HttpSessionOAuthStateStore.java:62` y `:86`: se guarda en `HttpSession` un `Map<String, StoredState>` cuyo `StoredState` (record) no implementa `Serializable`; si el contenedor persiste sesiones (no configurado; despliegue de una instancia y RSK-133 ya acepta `state` en memoria) la serialización fallaría. | `dev` en cambio posterior: hacer `StoredState` y el mapa serializables (o guardar estructura serializable) o documentar y aceptar la excepción; no bloquea (Media). |
| VAL-017 | Baja | SonarQube `java:S6218` (x2) en `MailboxSettings.java:15` y `MailAttachment.java:6`: records con campo `byte[]` que no sobrescriben `equals`/`hashCode` para comparar contenido (`MailboxSettings` ya redacta `toString`; sin impacto funcional actual). | `dev` en cambio posterior: implementar `equals`/`hashCode` con `Arrays.*` o encapsular el array; no bloquea (Baja). |
| REV-015 | Media | La PR #11 tiene su head en `206c569` y la rama local está `ahead 1` (`9dec998`, `feat: add deployment artifacts (HIST-019)`, `docker-compose.yml:27-29`): el commit verificado por devops/verify (artefacto de despliegue) no está publicado en la PR. Mergear la PR tal cual dejaría `docker-compose.yml` sin `APP_MAILBOX_OAUTH_REDIRECT_URI`/`APP_MAILBOX_TOKEN_ENCRYPTION_KEY`/`APP_MAILBOX_OAUTH_STATE_TTL`, y el backend no arrancaría por configuración obligatoria (`MailboxSettings`). Evidencia: `git status -sb`, `gh pr view 11 --json headRefOid`, `git show 9dec998 --stat`. | Antes del merge, la persona confirma el push del commit `9dec998` a la rama de la PR y verifica que `gh pr view 11 --json headRefOid` devuelve `9dec998`. |
| REV-016 | Media | Metadatos de la PR #11: el título es `feat: Gmail Oauth Account (HIST-015)` (origen incorrecto: debe ser HIST-019); el cuerpo solo enumera los 5 commits publicados, sin enlazar `docs/reports/REPORT-019.md` ni el estado de las etapas como exige `git.md`; el commit `a0f7d60` (`docs: add DESIGN-019`) no cita el ID de origen. Evidencia: `gh pr view 11 --json title,body,commits`, `git log --format=%s ea3a39d..HEAD`. | Corregir título y cuerpo de la PR #11 (HIST-019, DESIGN-019, ADR-021, REPORT-019 y etapas) antes del merge; no requiere reescribir historia publicada. |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-131 | `MailAccountUsagePort` devuelve `false` hasta HIST-020/021; el borrado con datos no se bloqueará hasta entonces. | Media | `MailAccountUsageAdapter` devuelve `false` y las pruebas usan doble `true/false`; documentado en `backend/README.md:580-582`; HIST-020/021 implementarán la comprobación real. | G1 2026-12-25; pendiente ratificar en G2 |
| RSK-132 | App de Google en modo «Testing» caduca los refresh tokens a los 7 días (`invalid_grant`). | Media | Paso a `ERROR` con motivo/fecha y log (`MailAccountOAuthService.java:126-128`), reconexión; aviso y modo «En producción» en `backend/README.md:657-665`. | G1 2026-12-25; pendiente ratificar en G2 |
| RSK-133 | `state` en sesión HTTP en memoria: no se comparte entre instancias y se pierde al reiniciar. | Baja | TTL corto configurable, un solo uso, poda y máximo 5 (`HttpSessionOAuthStateStore.java:47-98`); despliegue de una instancia y reintento manual documentados (`backend/README.md:588-593`). | G1 2026-12-25; pendiente ratificar en G2 |
| RSK-134 | Clave AES-GCM única sin rotación; rotarla invalida tokens existentes. | Media | Validación al arranque (Base64 32 bytes) y clave solo por entorno (`MailboxSettings.java:74-96`); rotación/re-cifrado fuera de alcance y documentado (`backend/README.md:265`, `.env.example:79-84`). | G1 2026-12-25; pendiente ratificar en G2 |
| RSK-135 | Listado Gmail con un `messages.get` por mensaje (N+1) y límites de cuota. | Baja | Adaptador aislado tras `MailboxGateway` (`GmailMailboxGateway.java:43-71`); HIST-020 podrá limitar/paginar; documentado (`backend/README.md:606-612`). | G1 2026-12-25; pendiente ratificar en G2 |
| RSK-136 | CA8 dice «no se modifica nada» en mismatch; para exponer el código por API (CA7/CA8) se actualizan solo `last_error_at/message`. | Baja | Interpretación explícita en DESIGN-019 y aplicada en `MailAccount.recordError` / `MailAccountOAuthService.errorKeepingConnection` (conserva estado, email, token y `connected_at`); documentado en `docs/api/error-codes.md:88-89`. | G1 2026-12-25 (señalado); pendiente ratificar en G2 |

Excepciones a estándares: **ninguna** (no hay `EXC-*`; DEP-010 es falso positivo triageado, no una excepción).

## Desviaciones respecto al DESIGN

Ninguna en operación: `docker-compose.yml:27-29` y `.env.example:70-88` coinciden con DESIGN-019 §5 y §10 (`APP_MAILBOX_OAUTH_REDIRECT_URI` y `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` obligatorias, `APP_MAILBOX_OAUTH_STATE_TTL` opcional con `10m`); `application.yml:73-80` y `application-local.yml:10-12` ya estaban alineados desde `dev`. Sin cambios en `backend/Dockerfile`, `backend/.dockerignore`, `backend/pom.xml` ni imágenes.

Revisión de coherencia diseño ↔ código ↔ documentación (lectura, sin mediciones):

- Se añadió el puerto de dominio `OAuthRedirectPort` (`mailbox/domain/port/out/OAuthRedirectPort.java`) para desacoplar la redirección fija de `MailboxFrontendRedirects`; DESIGN-019 §2 no lo nombraba pero §4 ya asignaba esa responsabilidad a `MailboxFrontendRedirects`. No cambia decisiones ni comportamiento.
- Estados/transiciones (`MailAccount.java:71-183`), endpoints y códigos (`MailAccountController.java:112-363`, `ErrorCode.java:29-30`), flujo OAuth2 y `state` (`MailAccountOAuthService.java:79-196`, `HttpSessionOAuthStateStore.java:47-98`), cifrado (`AesGcmTokenCipher.java:20-82`), cliente Google/Gmail (`GoogleOAuthClient.java`, `GmailMailboxGateway.java:116-147`), migración `V8`, catálogos de auditoría/errores y README coinciden con DESIGN-019.
- Única imprecisión documental: `docs/adr/ADR-021.md:13` mantiene el marcador «(se abrirá tras el primer commit de dev)» en el campo Pull Request; no afecta a la decisión ni al estado Aprobado del ADR (observación sin ID, a corregir documentalmente cuando se actualice el ADR).

## Trazabilidad y PR

Cadena comprobada (gate 13):

- **Origen:** `docs/backlog/HIST-019.md` (Feature, prioridad Alta, 18 CA).
- **Diseño:** `docs/design/DESIGN-019.md` (G1 aprobado 2026-12-25); `docs/adr/ADR-021.md` (Aprobado 2026-12-25; metadato Pull Request con placeholder).
- **Código:** commits `4c56b75` (dominio/persistencia/OAuth) y `89c1468` (API REST y callback); módulo `backend/src/main/java/com/apphouse/mailbox/**`, `SecurityConfiguration.java:35` (`/api/v1/mailbox/oauth/callback` en `PUBLIC_PATHS`), `AuditActions.java:25-29`, `AuditEntityTypes.java:11`, `ErrorCode.java:29-30`, migración `V8__create_mail_account.sql`, `application.yml:73-80`, `application-local.yml:10-12`, `.env.example:70-88`; artefacto `docker-compose.yml:27-29` en `9dec998` (no publicado en la PR, REV-015).
- **Tests:** commit `280670c`; 15 ficheros en `backend/src/test/java/com/apphouse/mailbox/**` (dominio, servicios, adaptadores, configuración, persistencia PostgreSQL, integración MockMvc/OpenAPI) + `HexagonalArchitectureTest` y `AuditDomainCatalogTest`; evidencia por CA en gate 5 y 704 pruebas en verde según verify.
- **Documentación:** commit `206c569`; `backend/README.md` (+220/-20), `docs/api/error-codes.md` (+19), `docs/api/audit-actions.md` (+12).
- **REPORT:** `docs/reports/REPORT-019.md` (en árbol de trabajo, sin commit; lo integra el orquestador antes de G2).
- **PR:** #11, rama `feature/HIST-019-gmail-oauth-account` → `master`.

PR (`gh pr view 11`):

- **Título:** `feat: Gmail Oauth Account (HIST-015)` — origen incorrecto (REV-016).
- **Autor:** `LuisMiguel`; los 6 commits firma `lld16f <luis-miguel.lopez@getronics.com>` (un único autor en la rama).
- **Estado:** OPEN, base `master`, `mergeable: MERGEABLE`, `headRefOid: 206c5690e2165998e8f942e8afbd36f30e49310c`; rama local `HEAD 9dec998` (ahead 1) → REV-015.
- **Revisores:** `reviewRequests: []`, `reviews: []`, `reviewDecision: ""`; **no hay todavía revisor técnico distinto del autor** → pendiente de persona antes del merge.
- **Commits:** 6 desde `ea3a39d`; todos cumplen `tipo: descripción`; 5 citan `(HIST-019)`; `a0f7d60` (`docs: add DESIGN-019`) no cita origen (REV-016); ninguno ajeno al origen.
- **Reverificación (review):** `git diff --stat 9dec998..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío → lo verificado en `9dec998` sigue vigente.
- **Omisiones:** ninguna. `devops` aplica (Feature con variables/migración) y se ejecutó en it.1 (sección Operación, gate 12); gate 7 (OSV) n.a. por DESIGN (sin cambios de manifiestos/imágenes); gates 9 y 10 n.a. por Loop Feature.
- **Commits de código tras verify:** ninguno (`HEAD` = `9dec998`); solo `REPORT-019.md` sin seguimiento.

## Operación (solo si aplica)

Aplica: Feature con nuevas variables de entorno/secretos (`APP_MAILBOX_*`), migración Flyway `V8` en la imagen y artefacto de despliegue (`docker-compose.yml`). Todo lo medido se ejecutó contra el daemon aislado `dind` (`DOCKER_HOST=tcp://dind:2375`; Docker Server `27.5.1 linux/amd64`), sin usar el Docker del host. Contexto: `docs/design/DESIGN-019.md` §10 y `docs/adr/ADR-021.md`; código de aplicación en `206c569` y artefacto de despliegue en `9dec998`.

### Versiones, digests y vulnerabilidades

- `backend/Dockerfile:9` — `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`.
- `backend/Dockerfile:23` — `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`.
- `docker-compose.yml:67` — `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`.
- `docker buildx imagetools inspect <imagen> --format '{{json .Manifest.Digest}}'` para las tres referencias fijadas devolvió exactamente los mismos digests (`sha256:99e61…8320`, `sha256:ac05c…af474`, `sha256:ef257…ee94`); `docker manifest inspect` mostró los índices multi-plataforma de esas referencias. Ninguna usa `latest` (solo comentarios que lo prohíben en `backend/Dockerfile:3` y `docker-compose.yml:64`).
- Vulnerabilidades OSV: **no aplica** según DESIGN-019 (G1 y §10: «No se fijan/cambian versiones de dependencias ni imágenes (no aplica OSV)»); `git diff --stat origin/master...HEAD -- backend/pom.xml backend/Dockerfile docker-compose.yml .env.example` muestra solo ` .env.example | 20 ++++++++++++++++++++` y `1 file changed, 20 insertions(+)`, sin cambios en `pom.xml` ni en las referencias de imagen.

### Cambio de artefacto de despliegue

- `docker-compose.yml:27-29` — añadidas al entorno del backend `APP_MAILBOX_OAUTH_REDIRECT_URI` (`${...:?…}` obligatoria, mensaje claro), `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` (`${...:?…}` obligatoria, mensaje claro) y `APP_MAILBOX_OAUTH_STATE_TTL` (`${...:-10m}`), alineadas con `application.yml:73-80`, `application-local.yml:10-12` y `.env.example:70-88`. Sin cambios en `backend/Dockerfile`, `backend/.dockerignore`, imágenes base ni volúmenes.
- `docker compose -p hist019devops --env-file /tmp/HIST-019/compose-vars.txt config --quiet` → exit 0 (variables de prueba no secretas en `/tmp/HIST-019/compose-vars.txt`).
- `docker compose -p hist019devops --env-file /tmp/HIST-019/compose-vars-no-key.txt config --quiet` (sin la clave) → exit 1 con `APP_MAILBOX_TOKEN_ENCRYPTION_KEY` obligatoria.
- `docker compose -p hist019devops --env-file /tmp/HIST-019/compose-vars-no-redirect.txt config --quiet` (sin redirect) → exit 1 con `APP_MAILBOX_OAUTH_REDIRECT_URI` obligatoria.
- `timeout 60 docker compose -p hist019devops --env-file /tmp/HIST-019/compose-vars.txt run --rm --no-deps -e APP_MAILBOX_TOKEN_ENCRYPTION_KEY=invalida backend` → exit 1 antes de levantar Tomcat; `IllegalStateException: app.mailbox.token-encryption-key (APP_MAILBOX_TOKEN_ENCRYPTION_KEY) must be a Base64-encoded 32-byte key` (`MailboxSettings.java:92-96`), sin imprimir el valor.
- `timeout 60 docker compose -p hist019devops --env-file /tmp/HIST-019/compose-vars.txt run --rm --no-deps -e APP_MAILBOX_OAUTH_REDIRECT_URI=ftp://dind/callback backend` → exit 1 antes de levantar Tomcat; `IllegalStateException: app.mailbox.google.redirect-uri (APP_MAILBOX_OAUTH_REDIRECT_URI) must be an absolute http/https URL with host, without credentials, query or fragment` (`MailboxSettings.java:162-166`).

### Build, tamaño, usuario y reproducibilidad

- `time docker build --progress=quiet -t app-house-backend:0.1.0 ./backend` → OK, imagen `sha256:bfe78949cf70fc9637b145a4467ac86fd871b47e7f68e7a1452bcbacb2d5cde2`; `real 0m20.990s`.
- `time docker build --progress=quiet --no-cache -t app-house-backend:hist019-repro ./backend` → OK, reconstrucción completa sin caché; imagen `sha256:028297a8c1085738ee54c59bb736ebaa82a06ad72bedf780b78aa2877797226f`; `real 1m50.216s`.
- `docker image inspect --format '{{.Size}} {{.Id}} {{.RepoTags}}' app-house-backend:0.1.0 app-house-backend:hist019-repro` → `289814074` bytes en ambas (mismo tamaño; build reproducible en tamaño).
- `docker image inspect --format '{{json .Config.User}}' app-house-backend:0.1.0` → `"10001:10001"` (`backend/Dockerfile:37`, usuario no root).

### Arranque, salud, Flyway V8 y datos

- `time docker compose -p hist019devops --env-file /tmp/HIST-019/compose-vars.txt up -d --wait` → OK; `real 0m16.646s`. `docker compose ... ps` → `hist019devops-backend-1` `Up ... (healthy)` con `0.0.0.0:18019->8080/tcp` y `hist019devops-postgres-1` `Up ... (healthy)` en `5432/tcp` (sin puerto publicado al host).
- `docker compose ... logs --tail 40 backend`: `FlywayExecutor` → `Database: jdbc:postgresql://postgres:5432/appdb (PostgreSQL 17.6)`; `Successfully validated 8 migrations`; migraciones V1-V8 aplicadas, incluida `8 - create mail account`; `Successfully applied 8 migrations to schema "public", now at version v8`; `Started Application in 7.938 seconds`; `ModuleCatalogVerifier` → `Module catalog verified: all declared modules exist in database`; `InitialAdminRunner` → `Initial admin bootstrap completed`.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18019/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}` `HTTP 200`; `http://dind:18019/actuator/health/readiness` → `{"status":"UP"}` `HTTP 200`.
- `docker compose ... exec -T postgres psql -U hist019_test_user -d appdb -c "SELECT installed_rank, version, description, success FROM flyway_schema_history ORDER BY installed_rank"` → 8 filas (`1`..`8`, `success = t`), incluida `8 | 8 | create mail account | t`.
- `... -c "SELECT column_name, data_type, is_nullable FROM information_schema.columns WHERE table_name='mail_account' ORDER BY ordinal_position"` → 11 columnas (`id`, `name`, `email`, `group_id`, `status`, `refresh_token_encrypted`, `connected_at`, `last_error_at`, `last_error_message`, `created_at`, `version`).
- `... -c "SELECT indexname, indexdef FROM pg_indexes WHERE tablename='mail_account' ORDER BY indexname"` → `ix_mail_account_group_id`, `mail_account_pkey` y `ux_mail_account_email` (único parcial sobre `lower((email)::text) WHERE (email IS NOT NULL)`).
- `... -c "SELECT conname, pg_get_constraintdef(oid) AS def FROM pg_constraint WHERE conrelid='mail_account'::regclass ORDER BY conname"` → `ck_mail_account_status` (`PENDING_AUTH`, `CONNECTED`, `ERROR`, `DISABLED`), `fk_mail_account_group` (`FOREIGN KEY (group_id) REFERENCES app_group(id) ON DELETE RESTRICT`) y `mail_account_pkey`.

### Recuperación

- `time docker restart -t 10 hist019devops-backend-1` → `real 0m0.753s`.
- `time docker compose -p hist019devops --env-file /tmp/HIST-019/compose-vars.txt up -d --wait` → `real 0m0.632s`; `docker compose ... ps` → `backend` de nuevo `Up ... (healthy)`; `curl http://dind:18019/actuator/health/readiness` → `{"status":"UP"}` `HTTP 200`; logs: `Successfully validated 8 migrations`, `Current version of schema "public": 8`, `Schema "public" is up to date. No migration necessary`, `Started Application in 7.765 seconds`, `Module catalog verified`, `Initial admin bootstrap completed`.

### Estático, secretos e imagen (gate 6 / gate 12)

- `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados (que no son ejemplo): 0`; `secretos confirmados (patron de token): 1` en `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84` (`credenciales-en-url`: fixture de URL inválida `http://user:pass@example.com/cb`, falso positivo; **DEP-010**); `a revisar (clave con valor literal): 16` (literales de pruebas y nombres de campos/variables, sin valores reales); `lint en lineas anadidas: 1` (`@SuppressWarnings` en `HttpSessionOAuthStateStore.java:100`). Exit 5 por el falso positivo de test; 0 secretos reales en código/configuración/imagen.
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:0.1.0` → solo variables base de la JRE (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`), sin la clave ni credenciales. `docker history app-house-backend:0.1.0` → sin `COPY` de ficheros de entorno (solo el jar ejecutable); `backend/.dockerignore:12-14` excluye `.env` y `*.env`.
- `docker-compose.yml:27-29` solo referencia variables (`${...}`); el valor de la clave nunca se versiona y `.env.example:79-84` la deja vacía. `backend/src/main/resources/application.yml:73-80` y `application-local.yml:10-12` tampoco contienen secretos.
- Estático de composición y Dockerfile: `docker-compose.yml:9-11` (`depends_on` con `condition: service_healthy`), `:41-46` y `:74-79` (health checks), `:47` y `:80` (`restart: unless-stopped`), `:50-56` y `:81-82` (`read_only`, `tmpfs`, `cap_drop: ALL`, `no-new-privileges`), `:12-13` (puerto configurable), `:72-73` (volumen `postgres-data`); `postgres` no publica puertos al host. `backend/Dockerfile:1-42`: multi-etapa, sin `latest`, usuario no root, solo el jar ejecutable.

### Limpieza

- `docker compose -p hist019devops --env-file /tmp/HIST-019/compose-vars.txt down` (sin `-v`) → contenedores y red `hist019devops_default` eliminados; `docker compose ... ps -a` vacío. No se ejecutó `prune` ni se borraron volúmenes ajenos.

### No medido

- OSV de dependencias/imágenes: no aplica por DESIGN-019 (sin cambios en `backend/pom.xml`, `backend/Dockerfile` ni referencias de imagen; verificado con `git diff --stat origin/master...HEAD -- backend/pom.xml backend/Dockerfile docker-compose.yml .env.example`). Resto de puntos del §10 medidos.

## Detalle de verificación (solo valores medidos)

Ejecutado por `verify` sobre el commit `9dec998` (código de negocio = HEAD; solo `docs/reports/REPORT-019.md`, `backend/.sonar/` y `utils/` sin seguimiento). Tiempo total de la pasada en entorno de verificación.

### Gates 1-3 (compilación, pruebas, cobertura)

- `cd backend && ./mvnw -B -ntp -l /tmp/HIST-019/mvn-verify.log verify` → exit 0; `python3 scripts/mvn-summary.py /tmp/HIST-019/mvn-verify.log --wait 540` → `BUILD SUCCESS (01:51 min)`, `tests: 704 ejecutados, 0 fallos, 0 errores, 0 omitidos`, `jacoco: All coverage checks have been met.`
- `python3 scripts/jacoco-coverage.py` (base `ea3a39d943f1`, CSV `backend/target/site/jacoco/jacoco.csv`) → `NUEVO/MODIFICADO (nivel clase): 98.5% (1071/1087 líneas) umbral 80% -> CUMPLE`; `GLOBAL (informativo): 98.5% (3520/3574 líneas)`. Clases por debajo del 100 %: `AesGcmTokenCipher` 94.4 % (34/36), `GmailMailboxGateway` 96.9 % (188/194), `GoogleOAuthClient` 96.3 % (104/108), `MailAccountOAuthService` 97.6 % (122/125), `MailAccountController` 97.8 % (45/46); el resto 100 %. Los 13 ficheros «sin datos JaCoCo» son interfaces, records de dominio/constantes o repositorios Spring Data.
- SonarQube `new_coverage` = 96.5 % (3229 `new_lines_to_cover`); `line_coverage` global 98.5 %; `branch_coverage` 91.8 %.

### Gate 4 (duplicación y calidad, SonarQube)

- Escaneo: `cd backend && ./mvnw -B -ntp -l /tmp/HIST-019/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.token=$SONAR_TOKEN -Dsonar.projectKey=app-house-backend -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.junit.reportPaths=target/surefire-reports` → exit 0. Lectura por MCP `sonarqube` (proyecto `app-house-backend`). Nota de fuente: la instancia es Community Build y rechaza `sonar.branch.name` («Developer Edition or above is required»), de modo que la medida corresponde al árbol actual `9dec998` analizado como proyecto principal.
- Duplicación: `duplicated_lines_density` 0.6 % (74 líneas, 5 bloques de 10576 `ncloc`); nueva 0.24 % → ≤ 5 % CUMPLE. Complejidad (informativa): `complexity` 1331, `cognitive_complexity` 690.
- Quality gate: `ERROR` solo por `new_violations=6` (umbral 0); `new_coverage` 96.5 OK, `new_duplicated_lines_density` 0.24 OK. Triage de los 6 issues abiertos:
  - 4 nuevos de este cambio en `mailbox`: `java:S2441` (x2) `HttpSessionOAuthStateStore.java:62,86` → **VAL-016** (Media); `java:S6218` (x2) `MailboxSettings.java:15` y `MailAttachment.java:6` → **VAL-017** (Baja). Ninguno es vulnerabilidad explotable ni rompe funcionalidad con la configuración actual.
  - 2 preexistentes fuera del diff: `java:S4502` en `SecurityConfiguration.java:120` y `java:S3330` en `SecurityConfiguration.java:121` (fechas 15:40 y 22-dic). `git diff ea3a39d..HEAD -- .../SecurityConfiguration.java` solo añade `/api/v1/mailbox/oauth/callback` a `PUBLIC_PATHS` (líneas 32-36); la línea 120 es `requireCsrfProtectionMatcher` con `ApiCsrfProtectionMatcher.java:15-27`, que exige CSRF en POST/PUT/PATCH/DELETE de `/api/v1/**` y está cubierto por `MailboxApiIntegrationTest.rolesScopeAndCsrfAreEnforcedOnAllEndpoints`; la línea 121 es la cookie `XSRF-TOKEN` legible por JS del patrón existente (ADR-019). `security_hotspots` = 0. `vulnerabilities` = 2 (las 2 preexistentes; el periodo «new code» del proyecto las incluye por falta de línea base, no las introduce este cambio).

### Gate 5 (criterios de aceptación, CA1-CA18)

- CA1: `mvn verify` = BUILD SUCCESS, 704/704 (ver gate 1-2).
- CA2: `MailAccountController.java:112-310` (POST/GET/GET id/PUT/DELETE) + `MailboxApiIntegrationTest.createGetListAndValidationWithoutSensitiveFields:180`, `updateAccountValidatesTransitionsOptimisticLockAndInput:490`, `deleteRequiresNoDataRevokesTokenBestEffortAndAudits:754`; `MailAccountServiceTest`.
- CA3: `GoogleOAuthClient.java:54-64` (`access_type=offline`, `prompt=consent`, scope único, `state`); `GoogleOAuthClientTest.authorizationUrlContainsOfflineConsentSingleReadonlyScopeAndState:57`; `MailAccountOAuthService.java:79-91`; `MailAccountOAuthServiceTest.authorizeCreatesStateAndReturnsGoogleAuthorizationUrl:100`; `HttpSessionOAuthStateStore.java:47-64` y `HttpSessionOAuthStateStoreTest`.
- CA4: `MailAccountOAuthService.java:94-196`, `MailOAuthCallbackController.java:45-53`; `MailboxApiIntegrationTest.fullOAuthFlowConnectsEncryptsTokenAndAuditsWithoutSensitiveData:227`, `callbackDeniedLeavesAccountUnchangedAndAuditsUserDenied:298`, `callbackInvalidStateIgnoresRequestParamsAndDoesNotTouchAccounts:331`; `MailboxFrontendRedirectsTest`.
- CA5: `GoogleOAuthClient.java:34-35,58` (solo `gmail.readonly`); `GmailMailboxGateway.java:116-147` (solo `GET`); `GoogleOAuthClientTest:57`; `GmailMailboxGatewayTest.adapterSourceUsesOnlyReadEndpoints:308`.
- CA6: `AesGcmTokenCipher.java:20-82` (AES-256-GCM, IV 12 bytes aleatorio, tag 128); clave por entorno (`application.yml:78`, `.env.example:84` vacío, `docker-compose.yml:28`); token fuera de DTO (`MailAccountResponse.java:9-19`, `MailAccountResponseMapper.java:15-27`), `OAuthTokens.java:8-11` redactado, logs solo id/motivo (`MailAccountService.java:186-189`, `MailAccountOAuthService.java:98,216-217`); `AesGcmTokenCipherTest`; `MailboxApiIntegrationTest.fullOAuthFlow...:227`; captura de log en `MailAccountOAuthServiceTest:356-392`.
- CA7: `V8__create_mail_account.sql:19-20` (índice único parcial `lower(email)`); `MailAccountOAuthService.java:157-160,192-195`; `MailboxApiIntegrationTest.callbackDuplicateEmailKeepsTargetAccountAndRecordsDuplicatedReason:352`; `MailAccountOAuthServiceTest.handleCallbackDuplicatedEmailKeepsConnectionDataAndRecordsReason:485`, `handleCallbackSaveDuplicateRaceRecordsDuplicatedReason:549`; `MailAccountPersistenceIntegrationTest`.
- CA8: `MailAccount.java:110-140` (mismatch lanza excepción); `MailAccountOAuthService.java:162-165,176-180` conserva estado/email/token/fecha (`recordError`); `MailAccountOAuthServiceTest.handleCallbackReconnectReplacesTokenForConnectedAndErrorAccounts:181`, `handleCallbackEmailMismatchKeepsConnectionDataAndRecordsReason:522`; `MailboxApiIntegrationTest.callbackEmailMismatchOnReconnectPreservesConnectionData:385`; interpretación RSK-136 documentada.
- CA9: `MailAccount.java:71-183`; `MailboxApiIntegrationTest.updateAccountValidatesTransitionsOptimisticLockAndInput:490`; `MailAccountTest` y `MailboxDomainModelTest`; `README.md:614-630`.
- CA10: `MailAccountService.java:143-167` (`hasData` → excepción; `revokeTokenBestEffort` captura fallo); `MailAccountUsageAdapter` devuelve `false` (RSK-131); `MailboxApiIntegrationTest.deleteRequiresNoDataRevokesTokenBestEffortAndAudits:754`; `MailAccountServiceTest`.
- CA11: `MailAccountService.java:64-67,100-104,109-113,119-123,144-148`; `MailAccountOAuthService.java:80-88`; `MailboxApiIntegrationTest.rolesScopeAndCsrfAreEnforcedOnAllEndpoints:619`; `MailAccountServiceTest`.
- CA12: `domain/port/out/MailboxGateway.java` y modelos de dominio en `mailbox.domain.model`; `GmailMailboxGateway.java` (sin SDK de Google; `RestClient`); `HexagonalArchitectureTest.java:62-75,194-374` (reglas `mailbox`); `GmailMailboxGatewayTest` (listado, partes, mensaje, adjunto, errores, solo GET).
- CA13: `GoogleOAuthClient.java:164-183` (`invalid_grant`/401/403 → `GoogleAuthRejectedException`); `MailAccountOAuthService.java:126-132,144-150` (cuenta a `ERROR` con motivo y fecha + `log.warn:216`); `MailAccountOAuthServiceTest.handleCallbackExchangeAuthRejectedMarksErrorAndLogsWithoutTokens:356`; `MailboxApiIntegrationTest.callbackRejectedTokenMovesToErrorAndAllowsReconnect:419`; documento de 7 días y «En producción» en `README.md:657-665`.
- CA14: `AuditActions.java:25-29`, `AuditEntityTypes.java:11`; valores sin datos sensibles (`MailAccountService.java:81-91,127-138,156-166`; `MailAccountOAuthService.java:245-266,292-296`); `docs/api/audit-actions.md:26-36,71`; ausencia de token/email en auditoría verificada en `MailboxApiIntegrationTest:227` y `MailAccountOAuthServiceTest`.
- CA15: pruebas listadas en README `:799-803`; los 15 ficheros de test de `mailbox` existe en `backend/src/test/java/com/apphouse/mailbox/**`; Google simulado con Mockito/MockRestServiceServer (sin red; `GoogleOAuthClientTest`, `GmailMailboxGatewayTest`); 704 tests en verde.
- CA16: `MailboxApiIntegrationTest.openApiContractDocumentsMailboxEndpointsAndSchemasWithoutToken:812-843` (paths, schemas y ausencia de `refreshToken`/`refreshTokenEncrypted`); `docs/api/error-codes.md:46-47,83-91`; `ErrorCodesCatalogTest` dentro de la suite.
- CA17: `mvn verify` genera `backend/target/site/jacoco/jacoco.csv`; cobertura nuevo/modificado 98.5 % ≥ 80 % (gate 3).
- CA18: `application.yml:73-80` solo placeholders `${...}`; `client-id`/`client-secret`/clave por variables de entorno; `.env.example:77-88` sin valores; `application.properties` de test con valores ficticios (`test-google-*`, clave Base64 de prueba `MDEy...`); `secret-scan` sin secretos reales (gate 6).

### Gate 6 (secretos)

- `python3 scripts/secret-scan.py --base origin/master` → exit 5; «ficheros `.env` versionados: 0»; 1 «confirmado» `credenciales-en-url` en `MailboxSettingsTest.java:84`: fixture `http://user:pass@example.com/cb` dentro de la lista de URIs inválidas (`MailboxSettingsTest.java:78-94`), **falso positivo confirmado** (DEP-010); 16 «a revisar» = literales de pruebas o asignaciones de campos no sensibles (`this.tokenCipher`, `TOKEN_ENDPOINT`, `this.refreshTokenEncrypted`, fixtures de test); 1 lint `@SuppressWarnings` en `HttpSessionOAuthStateStore.java:100` (no es secreto). Sin secretos reales en código, configuración (`application.yml:73-80`, `application-local.yml:10-12`), `.env.example:77-88` ni `docker-compose.yml:27-29` (solo referencias `${...}`). Sonar `security_hotspots` = 0.

### Gate 7 (vulnerabilidades críticas)

- No aplica por DESIGN-019 (G1) y ausencia de cambios en dependencias/imágenes: `git diff --name-only origin/master...HEAD -- backend/pom.xml frontend/package.json package.json` sin salida; `git diff --stat origin/master...HEAD -- backend/Dockerfile` sin salida; `git diff --stat 9dec998..HEAD -- backend/pom.xml backend/Dockerfile` sin salida. No se ejecutó OSV (no hay manifiestos nuevos ni versiones cambiadas que consultar).

### Gate 8 (seguridad de código)

- Validación de entrada: `CreateMailAccountRequest.java:11-12` (`@NotBlank`, `@Size(max=120)`, `@NotNull`), `UpdateMailAccountRequest.java:13-15` (`version @NotNull @Min(0)`), paginación `MailAccountController.java:159-160` (`@Min(0)`, `@Min(1) @Max(100)`), reglas de dominio `MailAccount.java:31-64`; `MailboxSettings.java:136-160` valida redirect URI (http/https, host, sin credenciales/query/fragmento) y `:25-44` resto de ajustes.
- Autenticación/autorización: todos los endpoints de `MailAccountController` delegan en casos de uso que llaman `authorization.authorizeModule(MAILBOX)`, `requireElementInScope`/`requireGroupInScope`, `requireWrite` (`MailAccountService.java:64-67,100-104,109-113,119-123,144-148`; `MailAccountOAuthService.java:80-88`); precedencia y 401/404/403 cubiertos por `MailboxApiIntegrationTest:619`. Callback público solo añadido a `PUBLIC_PATHS` (`SecurityConfiguration.java:35`); CSRF en mutantes (`ApiCsrfProtectionMatcher.java:15-27`).
- `state`: 32 bytes `SecureRandom` Base64 URL-safe, TTL, máximo 5 por sesión con poda, consumo único antes de validar caducidad (`HttpSessionOAuthStateStore.java:47-98`); `state` inválido/ajeno/caducado no modifica cuentas (`MailAccountOAuthService.java:96-100`; test `callbackInvalidStateIgnoresRequestParamsAndDoesNotTouchAccounts:331`). No se registra el `state` completo (`MailAccountOAuthService.java:98`).
- Cifrado y clave: `AesGcmTokenCipher.java:20-82` AES-256-GCM, IV aleatorio 12 bytes por cifrado, tag 128 bits, excepciones genéricas sin token; clave 32 bytes Base64 solo por entorno, clonada en `MailboxSettings.java:43,63-66` y `toString` redactado `:68-72`; `AesGcmTokenCipher.java:28-33` rechaza longitud distinta.
- Sin datos sensibles en API/logs/auditoría: `MailAccountResponse.java:9-19` sin token; `MailAccountResponseMapper.java:15-27`; `OAuthTokens.java:8-11` redactado; logs únicamente id/motivo/clase de excepción (`MailAccountService.java:186-189`; `MailAccountOAuthService.java:98,216-217`); valores de auditoría sin email/token (`MailAccountService.java:81-91,127-138,156-166`; `MailAccountOAuthService.java:245-266,292-296`).
- Redirección segura: `MailboxFrontendRedirects.java:16,28-37` concatena base validada + enumeración cerrada + id numérico con URL-encoding; `MailOAuthCallbackController.java:45-53` siempre `302` a esa URL; test `MailboxFrontendRedirectsTest` y `callbackInvalidStateIgnoresRequestParams...`.
- Errores centralizados: el controlador traduce excepciones de dominio a `ApiException`/Spring (`MailAccountController.java:365-383`) que atiende el `@RestControllerAdvice` existente; el callback traduce todos los resultados OAuth (denegación, error de Google, state inválido, duplicado, mismatch, fallo de cifrado/auditoría) a `OAuthCallbackResult` con redirección; no se añaden manejadores ad-hoc.
- Cliente HTTP externo: solo HTTPS a dominios fijos de Google (`GoogleOAuthClient.java:28-35`; `GmailMailboxGateway.java:32`), timeouts 5 s/10 s y sin seguir redirecciones (`MailboxConfiguration.java:57-65`); `GmailMailboxGateway` solo `GET` (`:116-147`); `GoogleOAuthClient` envía el token de revocación en formulario y no en URL (`:135-148`); mensajes de error sin tokens, código ni `client_secret` (`:108-114,144-146,167-182`).

### Gate 11 (documentación)

- `backend/README.md` (+240/-20): variables `:264-266`, migración V8 `:307,322`, flujo OAuth2 y `state` `:632-655`, Google Cloud y aviso de 7 días/«En producción» `:657-665`, puertos/adaptadores y decisiones `:575-612`, estados/transiciones `:614-630`, auditoría `:672-677`, OpenAPI y códigos `:679-681`, endpoints `:975-981`, pruebas `:799-803`, arranque local `:739-761`.
- `docs/api/error-codes.md` (+19): `MAIL_ACCOUNT_HAS_DATA`/`MAIL_ACCOUNT_INVALID_STATE_TRANSITION` `:46-47` y motivos del último error `:83-91`.
- `docs/api/audit-actions.md` (+12): acciones `MAIL_ACCOUNT_*` `:26-30`, valores `:32-36` y `group_id` `:71`.
- OpenAPI: verificado por `MailboxApiIntegrationTest:812-843` (paths, respuestas y schemas; sin campos de token). `backend/README.md:679-681` describe la inclusión.

### Operación (consistencia, gate 12 no re-ejecutado por verify)

- `git diff --stat 9dec998..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore .env.example backend/pom.xml` sin salida → la sección **Operación** de devops corresponde al HEAD actual. `git diff --stat 206c569..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore .env.example` = `docker-compose.yml | 3 +++` (solo variables de mailbox), como declara devops. No se repitieron mediciones en `dind` (corresponden a devops y no hay cambios posteriores en artefactos).

### No medido / no aplica en esta pasada

- Gate 12: no re-ejecutado por verify (medido por devops en `9dec998`; ficheros sin cambios). Consistencia comprobada por `git diff --stat`.
- Gate 7 (OSV): no aplica (sin cambios en manifiestos/imágenes; DESIGN-019 G1).
- Criterios de interfaz/Playwright: no aplica (DESIGN-019 excluye frontend, HIST-030; `git diff --name-only origin/master...HEAD -- frontend` sin salida).
- Gate 13 (trazabilidad): pendiente de la etapa `review`.

## Historial

- it.1 (2026-12-25): devops; `docker-compose.yml:27-29` con variables de `mailbox`; build reproducible (289814074 bytes), arranque healthy con Flyway V8 y `mail_account`, fallo claro con clave/redirect ausentes o inválidos, recuperación healthy, 0 secretos en imagen/config; hallazgo DEP-010 (Media) por falso positivo de `secret-scan` en fixture de test; resultado OK.
- it.2 (2026-12-25): verify (iteración 1, commit `9dec998`); gates 1-8 y 11 cumplidos (704 tests, 0 fallos; cobertura nuevo/modificado 98.5 %; duplicación 0.6 % global / 0.24 % nueva; 18/18 CA con evidencia; gate 6 OK tras triage de DEP-010 como falso positivo; gate 7 n.a. por DESIGN sin cambios de dependencias); Sonar QG ERROR por `new_violations=6` triageado (2 preexistentes; 4 nuevos → VAL-016 Media y VAL-017 Baja); sin Crítico/Alto abiertos; resultado OK (recomendación G2: aprobado con observaciones por VAL-016/VAL-017/DEP-010).
- it.3 (2026-12-25): review (iteración 1, commit revisado `9dec998`); reverificación `git diff --stat 9dec998..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacía; auditoría de coherencia DESIGN ↔ código ↔ documentación sin desviaciones funcionales; gate 13 comprobado con REV-015 y REV-016 (Media) sobre el estado de la PR #11 (head `206c569`, rama local ahead 1; título cita HIST-015 y cuerpo sin enlace a REPORT); sin Crítico/Alto abiertos; recomendación Aprobado con observaciones; pendiente de persona: G2 y revisor técnico distinto del autor.
- it.4 (2026-12-25): G2; responsable: Persona responsable; decisión **Aprobado con observaciones**; pendientes antes del merge: push de `9dec998`, corrección de metadatos de la PR #11 (REV-015/REV-016) y revisor técnico distinto del autor; acciones planificadas en cambios posteriores para VAL-016, VAL-017 y DEP-010.
