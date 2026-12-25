# REPORT-020

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-020 (sincronización diaria de metadatos de correo) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones** · Gates 1-8, 11, 12 y 13 ✅ (13 con observaciones); sin hallazgos Crítico/Alto ni `VAL-`/`SEC-` nuevos; abiertos `REV-017` y `REV-018` (Media: commits locales sin publicar en PR #12 y cuerpo sin enlaces a DESIGN/REPORT) y `REV-019` (Baja: ampliación de allowlist `org.hibernate..` no listada en DESIGN), todos con acción de persona/no bloqueantes; deuda preexistente `DEP-009` (Baja) en seguimiento |
| **Verificado (ver Gates)** | 11 de 11 gates aplicables cumplidos · 1-8 y 11 ✅ en `b63c8cc` (`verify`), 12 ✅ en `b63c8cc` (`devops`), 13 ✅ con observaciones en `2ede958` (`review`); 9-10 n.a. (Feature). Reverificación `git diff --stat b63c8cc..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacía. Hallazgos abiertos C/A/M/B = 0/0/2/1 (`REV-017`, `REV-018` Media; `REV-019` Baja) |
| **Debes mirar tú** | 1) **Publicar y completar la PR #12 (`REV-017`/`REV-018`):** la PR está en `e0cbc8f` (solo `DESIGN-020`), la rama local está 5 commits por delante (`6fd1c68`, `979e9e0`, `232f986`, `b63c8cc`, `2ede958`); antes del merge, push y cuerpo con enlaces a `HIST-020`/`DESIGN-020`/`REPORT-020`. 2) **Revisor técnico:** `gh pr view 12` no registra revisores (`reviews=[]`, `reviewRequests=[]`, `assignees=[]`); exige revisión técnica de una persona distinta del autor (`LuisMiguel`) o pronúnciate sobre la independencia en G2. 3) **Riesgos y excepciones:** confirma en G2 `RSK-137`–`RSK-140` (Media/Baja, mitigados en G1); no hay excepciones `EXC-` que aprobar en este informe. 4) **Deuda preexistente:** `DEP-009` (Baja, empaquetado no bit-reproducible) es ajena a HIST-020 y sigue en seguimiento. 5) **`REV-019` (Baja):** `HexagonalArchitectureTest` permite `org.hibernate..` en `mailbox.infrastructure` además de `net.javacrumbs..`; decide documentarlo en próxima revisión (no bloquea ni cambia dominio, aplicación ni contrato) |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | **Aprobado con observaciones** · Responsable: la persona que responde · 2026-12-25 · Distinto de quien generó el cambio: Sí · Observaciones: `REV-017` y `REV-018` (publicar commits y completar cuerpo/revisor de PR #12 antes del merge) y `REV-019` (Baja, documentar allowlist `org.hibernate..`); se ratifican los riesgos `RSK-137`–`RSK-140` |

## Metadatos

Origen: `docs/backlog/HIST-020.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-020.md` · PR: #12 / rama `feature/HIST-020-daily-mail-sync` · Commit verificado: b63c8cc (sin cambios de código hasta HEAD 2ede958) · Iteraciones: dev 1, devops 1, verify 1, review 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-020/mvn-verify.log verify` en `backend/`: BUILD SUCCESS (01:59 min) | b63c8cc |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 757 ejecutados, 0 fallos, 0 errores, 0 omitidos (misma ejecución `mvn verify`) | b63c8cc |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | JaCoCo CSV (`jacoco-coverage.py --base e0cbc8f`, nivel clase): 96.7 % (1053/1089 líneas) ≥ 80 %; global 98.1 % (informativo); Sonar *new coverage* 95.8 % | b63c8cc |
| 4 | Duplicación | ✅ | SonarQube MCP `app-house-backend`: 0.5 % global (74 líneas) ≤ 5 %; 0.21 % en código nuevo; 0 hotspots | b63c8cc |
| 5 | Criterios de aceptación | ✅ | 16/16 con evidencia (tests, código, OpenAPI y catálogo de errores); detalle abajo | b63c8cc |
| 6 | Secretos | ✅ | `python3 scripts/secret-scan.py --base e0cbc8f` → 0 secretos confirmados, 0 `.env` versionados no-ejemplo; Sonar hotspots 0; 0 en imagen y configuración de despliegue (devops) | b63c8cc |
| 7 | Vulnerabilidades críticas | ✅ | OSV (`osv-check.py /tmp/HIST-020/deps.txt`): 179 coordenadas, 0 vulnerabilidades; control log4j-core 2.14.1 → 8 avisos | b63c8cc |
| 8 | Seguridad de código | ✅ | Validación de entrada, errores centralizados, auth/alcance/roles, logs sin contenido y DTOs sin ids internos; detalle abajo | b63c8cc |
| 9 | Regresión (Bugfix) | n.a. (Feature) | | |
| 10 | Tests intactos (Refactor) | n.a. (Feature) | | |
| 11 | Documentación | ✅ | README (V9, endpoints, variables, sincronización y pruebas), `docs/api/error-codes.md:47-48` con `SYNC_IN_PROGRESS`, OpenAPI por anotaciones verificado en test | b63c8cc |
| 12 | Operación | ✅ | build y tamaño medidos en `dind`, `compose config` válido, arranque healthy con Flyway V9, fallo claro con fecha inválida, recuperación tras reinicio, no root y 0 secretos en imagen/config | 232f986 + `docker-compose.yml` de esta etapa |
| 13 | Trazabilidad | ✅ con observaciones | Cadena completa `docs/backlog/HIST-020.md` → `DESIGN-020` (G1 aprobado 2026-12-25; sin ADR propio) → commit `6fd1c68` (código) + `b63c8cc` (`docker-compose.yml`) → `979e9e0` (9 ficheros de test) + `232f986` (README) → `REPORT-020.md` → PR #12. Observaciones `REV-017` (5 commits locales sin publicar; PR en `e0cbc8f`) y `REV-018` (cuerpo sin enlaces a DESIGN/REPORT y sin revisor técnico distinto del autor). Ver "Trazabilidad y PR" | 2ede958 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| REV-017 | Media | **PR #12 no contiene los commits implementados:** `gh pr view 12 --json headRefOid,commits` devuelve `headRefOid=e0cbc8f` (solo `docs: add DESIGN-020`); la rama local está 5 commits por delante (`6fd1c68` código, `979e9e0` tests, `232f986` README, `b63c8cc` compose+REPORT, `2ede958` verify). Mergear la PR tal cual cerraría HIST-020 sin código, pruebas, despliegue ni REPORT verificado. No afecta a lo medido en `b63c8cc` (`git diff --stat b63c8cc..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío; solo cambian docs y `docker-compose.yml` ya medido) | **Persona antes del merge:** push de la rama con confirmación humana y verificar que `gh pr view 12 --json headRefOid` devuelve `2ede958` (o el commit de cierre de review). No requiere volver a `dev`/`devops`/`verify` |
| REV-018 | Media | **PR #12 sin cuerpo enlazado ni revisión técnica:** el cuerpo solo enumera los commits publicados (hasta `e0cbc8f`), sin enlaces a `HIST-020`/`DESIGN-020`/`REPORT-020` ni estado de etapas (`git.md`); `reviews: []`, `reviewRequests: []`, `assignees: []`, `latestReviews: []`, `reviewDecision: ""`, autor `LuisMiguel`; no hay revisor técnico distinto del autor (requisito de Done/gate 13). `statusCheckRollup: []` | **Persona antes del merge:** actualizar título/cuerpo de la PR #12 con enlaces a HIST-020, DESIGN-020 y REPORT-020 y obtener la revisión técnica de una persona distinta del autor; si no existe, pronunciarse expresamente en G2 sobre la independencia. No requiere cambio de código |
| REV-019 | Baja | **Ampliación de allowlist no prevista en DESIGN:** `HexagonalArchitectureTest.java:209-211` autoriza `org.hibernate..` en `mailbox.infrastructure` además de `net.javacrumbs..` descrito en DESIGN-020 §4; justificado por `@JdbcTypeCode(SqlTypes.CHAR)` en `MailAttachmentJpaEntity.java:13-14,45-47` (`sha256 CHAR(64)`). Dominio y aplicación conservan sus reglas; sin impacto en API, seguridad ni comportamiento. Documentado en Desviaciones y en el historial de verify | **Acción planificada (no bloquea):** reflejar la ampliación en la próxima revisión documental del estándar/allowlist o sustituir la anotación Hibernate si se prefiere; no requiere volver a `dev` |

Sin hallazgos `DEP-` nuevos. Observación preexistente, no introducida por HIST-020: empaquetado no bit-reproducible (`DEP-009`, Baja, en seguimiento como deuda técnica; dos builds `--no-cache` dan el mismo tamaño pero distinto `sha256` del jar/ID por marcas de tiempo).

Sin hallazgos `VAL-` ni `SEC-` en la verificación de HIST-020.

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-137 | `after:` de Gmail con precisión de segundos puede repetir mensajes en el mismo segundo que la marca de agua | Media | Filtro local `receivedAt > watermark` y deduplicación por `(account_id, gmail_message_id)` (`MailSyncService.java:236-280`, único en `V9__create_mail_sync_tables.sql:15`); test de idempotencia | Aceptado en G1 2026-12-25; ratificar en G2 |
| RSK-138 | Primera carga sin fecha de inicio acumula resúmenes en memoria | Media | `APP_MAILBOX_SYNC_START_DATE` configurable (`MailboxSettings.java:168-185`), páginas de 500 (`MailSyncService.java:55,370-391`) y recomendación en README | Aceptado en G1 2026-12-25; ratificar en G2 |
| RSK-139 | La sincronización manual responde 202 y puede fallar después | Media | Resultado/fecha persistidos en `mail_sync_state`, log sin contenido y liberación del bloqueo en `finally` (`MailSyncService.java:113-129,278-286`); `GET /sync-state` expone estado e `inProgress` | Aceptado en G1 2026-12-25; ratificar en G2 |
| RSK-140 | `inProgress` derivado de `shedlock.lock_until` puede seguir activo hasta expirar tras un fallo brusco | Baja | `lock-at-most-for` acotado y configurable (30m por defecto) y consulta con hora de BD (`MailSyncLockAdapter.java:22-23,65-71`); documentado en README | Aceptado en G1 2026-12-25; ratificar en G2 |
| DEP-009 | Empaquetado no bit-reproducible (preexistente, ajeno a HIST-020) | Baja | Mismo tamaño de imagen en dos builds `--no-cache`, distinto `sha256` de jar/ID; en seguimiento como deuda técnica, fuera de alcance | Preexistente; no bloquea |

Sin excepciones `EXC-` propuestas por HIST-020. Si no existe revisor técnico distinto del autor, la persona debe pronunciarse expresamente en G2 (ver `REV-018`).

## Desviaciones respecto al DESIGN

Sin desviaciones funcionales ni de contrato. Detalle de implementación no listado en el DESIGN: `HexagonalArchitectureTest` autoriza también `org.hibernate..` en `mailbox.infrastructure` para `@JdbcTypeCode(SqlTypes.CHAR)` en `mail_attachment.sha256` (`MailAttachmentJpaEntity.java:13-14,45-47`); el dominio sigue puro y no cambia comportamiento ni API (registrado como `REV-019`, Baja).

- `docker-compose.yml`: no es desviación; DESIGN §6/§8 lo incluye. `dev` no lo tocó y `devops` añadió las cuatro variables nuevas con sus defaults (`b63c8cc`, +4 líneas), validadas en `dind` (gate 12).
- Nota documental menor (sin hallazgo, sin cambio de contrato): `DESIGN-020:9` dice «tres endpoints REST nuevos» y enumera cuatro operaciones (`POST .../sync`, `GET .../sync-state`, `GET .../messages` y `GET .../messages/{id}`), que son las que implementan código, README y OpenAPI (§5).

## Trazabilidad y PR

| Eslabón | Referencia |
|---|---|
| Origen | `docs/backlog/HIST-020.md` (16 criterios de aceptación) |
| Diseño / G1 | `docs/design/DESIGN-020.md` (G1 Aprobado, 2026-12-25, línea 13); sin ADR propio (reutiliza hexagonal y ShedLock de HIST-018; `ADR-021` es de HIST-019 y no se modifica) |
| Código | `6fd1c68` (`feat: add mail sync domain, persistence, scheduling and API (HIST-020)`, 63 ficheros: migración `V9__create_mail_sync_tables.sql`, dominio/puertos, `MailSyncService`, `MailMessageService`, persistencia, `MailSyncLockAdapter`, `MailSyncScheduler`, `MailSyncAsyncExecutorAdapter`, `MailSyncController`, `MailMessageController`, DTOs, mapper, `MailboxConfiguration`/`MailboxSettings`, `MailAccountUsageAdapter`, `ErrorCode.SYNC_IN_PROGRESS`, `.env.example`, `application.yml`, `error-codes.md`, `HexagonalArchitectureTest`); `b63c8cc` (`docker-compose.yml`) |
| Tests | `979e9e0` (`test: add mail sync domain, service, persistence, lock and API tests (HIST-020)`, 9 ficheros): `MailSyncServiceTest`, `MailMessageServiceTest`, `MailSyncDomainModelTest`, `MailMessagePersistenceIntegrationTest`, `MailSyncStatePersistenceIntegrationTest`, `MailSyncLockAdapterIntegrationTest`, `MailSyncSchedulerTest`, `MailSyncAsyncExecutorAdapterTest`, `MailSyncApiIntegrationTest`; total suite 757 tests, 0 fallos (`b63c8cc`) |
| Documentación | `232f986` (`backend/README.md`); `b63c8cc` (compose + REPORT); `2ede958` (REPORT verify) |
| REPORT | `docs/reports/REPORT-020.md` (verificado en `b63c8cc`, revisión en `2ede958`) |
| Pull Request | #12 `feat: Daily Mail Sync (HIST-020)` — `OPEN`, base `master` (`baseRefOid=52c0f19`, remoto posterior a `origin/master` local `ea3a39d`; GitHub `MERGEABLE`/`CLEAN`), rama `feature/HIST-020-daily-mail-sync`, `headRefOid=e0cbc8f` (5 commits locales sin publicar, `REV-017`), autor `LuisMiguel`; sin revisores (`reviews=[]`, `reviewRequests=[]`, `assignees=[]`, `reviewDecision=""`, `latestReviews=[]`) y sin checks; cuerpo sin enlaces a DESIGN-020/REPORT-020 (`REV-018`). No hay revisor técnico distinto del autor |

Commits de la rama desde `e0cbc8f`: 5 (`6fd1c68`, `979e9e0`, `232f986`, `b63c8cc`, `2ede958`), todos `tipo: descripción` en inglés y citando `HIST-020`; ninguno ajeno al origen.

## Operación (solo si aplica)

Sí aplica: Feature y cambio de configuración/variables de entorno.

### Versiones, usuario y endurecimiento

- Imágenes fijadas por etiqueta exacta + digest en `backend/Dockerfile:9` (`maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…`) y `backend/Dockerfile:23` (`eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…`); PostgreSQL en `docker-compose.yml:69` (`postgres:17.6-alpine@sha256:ef257d85…`). Sin cambios en esta historia y sin `latest` (`grep` sin coincidencias en `Dockerfile` y `docker-compose.yml`).
- Imagen runtime como usuario no root: `docker image inspect --format 'user={{.Config.User}} …' app-house-backend:0.1.0` → `user=10001:10001`.
- `docker-compose.yml`: `read_only: true`, `cap_drop: [ALL]`, `security_opt: no-new-privileges:true`, `mem_limit: 512m`, `pids_limit: 256`, `restart: unless-stopped`, healthcheck de readiness y `depends_on` con `condition: service_healthy`; servicio `postgres` con volumen `postgres-data`.

### Build, tamaño y reproducibilidad

- `time docker build --progress=quiet -t app-house-backend:0.1.0 ./backend` → `real 0m34.111s`, `sha256:cb683cdb6de51b0d24703ffe8e14407c6f7a6c644a14e71565646eee703a5b91`.
- `docker image inspect --format '{{.Size}} {{.Id}}' app-house-backend:0.1.0` → `289889651` bytes, `sha256:cb683cdb…`.
- `docker run --rm --entrypoint sha256sum app-house-backend:0.1.0 /app/app.jar` → `640c2dd1…  /app/app.jar`.
- Segundo build sin caché: `time docker build --no-cache --progress=quiet -t app-house-backend:hist020-repro ./backend` → `real 2m4.112s`, `sha256:a4a974d1…`; `docker image inspect --format '{{.Size}} {{.Id}}' app-house-backend:hist020-repro` → mismo tamaño `289889651` bytes; `sha256` del jar `c001e37e…` (distinto: empaquetado no bit-reproducible preexistente `DEP-009`, Baja).

### Configuración de Compose

- `docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops config --quiet` → salida vacía, código `0`.
- Valores por defecto resueltos para las cuatro variables nuevas (no se definieron en el env de prueba): `APP_MAILBOX_SYNC_CRON: "0 0 4 * * *"`, `APP_MAILBOX_SYNC_START_DATE: ""`, `APP_SCHEDULING_MAIL_SYNC_LOCK_AT_MOST_FOR: "30m"`, `APP_SCHEDULING_MAIL_SYNC_LOCK_AT_LEAST_FOR: "0s"`.
- El env de prueba `/tmp/HIST-020/compose-vars.txt` (no versionado) solo contiene valores ficticios para las variables obligatorias existentes (BD, Google OAuth, `APP_FRONTEND_URL`, redirect URI, clave AES de prueba y `APP_INITIAL_ADMIN_EMAIL`). `APP_INITIAL_ADMIN_EMAIL` es obligatoria en el arranque actual (el backend falla de forma clara si falta), por lo que se usó un email de prueba.

### Arranque, salud y migración Flyway

- `time docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops up -d --wait` → `real 0m21.595s`, ambos servicios `healthy`.
- `docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops ps` → `hist020devops-backend-1` `Up (healthy)` y `hist020devops-postgres-1` `Up (healthy)`.
- `curl -sS -o /tmp/HIST-020/readiness.json -w '%{http_code}' http://dind:18082/actuator/health/readiness` → `200`; cuerpo `{"status":"UP"}`.
- Migración aplicada: logs de arranque `Successfully validated 9 migrations`; `docker compose … exec -T postgres psql -U appuser -d appdb -tAc "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1"` → `9|t`.
- Tablas nuevas presentes: `docker compose … exec -T postgres psql -U appuser -d appdb -tAc "SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND table_name IN ('mail_message','mail_attachment','mail_sync_state','shedlock') ORDER BY table_name"` → `mail_attachment`, `mail_message`, `mail_sync_state`, `shedlock`.

### Fallo claro con fecha de inicio inválida

- Contenedor de prueba con `APP_MAILBOX_SYNC_START_DATE=no-es-una-fecha` (`/tmp/HIST-020/compose-vars-invalid.txt`, no versionado): `docker compose … run -d --no-deps --name hist020-invalid-start-date backend`; `docker wait hist020-invalid-start-date` → código de salida `1`.
- `docker logs --tail 40 hist020-invalid-start-date` → `IllegalStateException: app.mailbox.sync.start-date (APP_MAILBOX_SYNC_START_DATE) must be a date yyyy-MM-dd or an ISO-8601 instant`; el mensaje nombra la variable y no muestra su valor.

### Recuperación tras reinicio

- `time docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops restart backend` → `real 0m0.826s`.
- `docker inspect --format 'started={{.State.StartedAt}} … log={{json .State.Health.Log}}' hist020devops-backend-1`: arranque `22:44:18.185Z`, sondas fallidas `22:44:23Z` y `22:44:28Z` (conexión rechazada durante el arranque) y sonda correcta `22:44:33.530Z` → vuelve a `healthy` en ~15,3 s; `curl … /actuator/health/readiness` → `200`.

### Secretos en imagen y configuración versionada

- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:0.1.0` → solo variables de la imagen base Java (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`); ninguna credencial ni variable de aplicación.
- `docker history app-house-backend:0.1.0` (sin `--no-trunc`) → capas sin secretos; no se copia `.env` (`backend/.dockerignore:12-14` excluye `.env` y `*.env`).
- `.env.example` declara las cuatro variables nuevas con valores por defecto no sensibles y credenciales vacías; `application.yml:81-93` y `application-local.yml` sin secretos. `grep` de los valores ficticios usados en `/tmp` no aparece en el repositorio versionado.

### Limpieza

- `docker compose --env-file /tmp/HIST-020/compose-vars.txt -p hist020devops down` (sin `-v`); contenedor `hist020-invalid-start-date` eliminado con `docker rm`. Sin `prune`; no se tocaron contenedores ni volúmenes de otras historias.

## Detalle de verificación (solo valores medidos)

Ejecutado por `verify` sobre `feature/HIST-020-daily-mail-sync`, HEAD `b63c8cc`, base de la historia `e0cbc8f`. Árbol de trabajo sin cambios en `backend/` (solo `.opencode/*` modificados y `backend/.sonar/`, `utils/` sin seguimiento).

### Gates 1-3 · Compilación, pruebas y cobertura

- `./mvnw -B -ntp -l /tmp/HIST-020/mvn-verify.log verify` en `backend/` → exit 0; `python3 scripts/mvn-summary.py /tmp/HIST-020/mvn-verify.log --wait 540` → `BUILD SUCCESS (01:59 min)`, `tests: 757 ejecutados, 0 fallos, 0 errores, 0 omitidos`, `jacoco: All coverage checks have been met.`
- `python3 scripts/jacoco-coverage.py --base e0cbc8f` sobre `backend/target/site/jacoco/jacoco.csv` → **96.7 % (1053/1089 líneas, nivel clase) ≥ 80 % → CUMPLE**; global informativo 98.1 % (4224/4308). Cubre las clases nuevas/modificadas de `mailbox` y `ErrorCode`; interfaces, repositorios Spring Data y puertos sin datos JaCoCo se listan aparte (sin lógica ejecutable).

### Gate 4 · Duplicación y calidad (SonarQube)

- Escaneo: `./mvnw -B -ntp -l /tmp/HIST-020/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.token=$SONAR_TOKEN -Dsonar.projectKey=app-house-backend -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.junit.reportPaths=target/surefire-reports` → exit 0 (`ANALYSIS SUCCESSFUL`). Lectura por MCP `sonarqube`; instancia Community, proyecto principal `app-house-backend` (sin análisis por rama).
- Medidas: `duplicated_lines_density=0.5` (74 líneas, 5 bloques), `new_duplicated_lines_density=0.2069`, `coverage=96.1`, `new_coverage=95.8`, `line_coverage=98.1`, `branch_coverage=90.4`, `security_hotspots=0`, `new_code_smells=0`, `complexity=1594` (informativo).
- Calidad (informativo): *quality gate* `ERROR` por `new_violations=6` (umbral 0). Los 7 issues abiertos son preexistentes o de código no tocado por HIST-020: `java:S4502` (`SecurityConfiguration.java:120`), `java:S3330` (`SecurityConfiguration.java:121`), `java:S2441` (`HttpSessionOAuthStateStore.java:62,86`), `java:S6218` (`MailAttachment.java:6`; `MailboxSettings.java:19`, componente `byte[]` ya existente en `e0cbc8f`), `java:S8786` (`User.java:26`). El código nuevo de HIST-020 no introduce issues (`new_code_smells=0`).

### Gate 5 · Criterios de aceptación (HIST-020)

1. `mvn verify` compila y pasa todas las pruebas: ver gates 1-2 (757/0 fallos).
2. Tarea programada diaria configurable y por cuenta `CONNECTED` con bloqueo: `MailSyncScheduler.java:23` (`${app.mailbox.sync.cron:0 0 4 * * *}`, `zone="UTC"`), `MailSyncService.java:150-177` (`findByStatus(CONNECTED)` + `tryLock` por cuenta + `finally`); `application.yml:81-83`; tests `MailSyncSchedulerTest` (anotación/cron configurable y tolerancia a fallos) y `MailSyncServiceTest` (`scheduledSyncSkipsLockedAccountsAndIsolatesAccountFailures`, `scheduledSyncSkipsWhenLockCannotBeAcquired`).
3. Incremental por marca de agua, idempotencia y avance sin huecos: `MailSyncService.java:211-212,236-280,360-368` (`after:<epoch>`, filtro local por `receivedAt`, `existsByAccountIdAndGmailMessageId`, `safeWatermark`); `MailSyncServiceTest` (`incrementalSyncUsesWatermarkAndIgnoresMessagesNotNewer`, `idempotentRerunSkipsExistingMessagesAndKeepsWatermarkWhenNoNewOnes`, `partialFailureDoesNotStopOthersAndFreezesWatermarkUntilGap`); unicidad `(account_id, gmail_message_id)` en `V9__create_mail_sync_tables.sql:15` y `MailMessagePersistenceIntegrationTest.rejectsDuplicateGmailMessagePerAccountButAllowsSameIdInOtherAccount`.
4. Fecha de inicio configurable en primera carga: `MailboxSettings.java:168-185` (`yyyy-MM-dd`/ISO-8601, fallo sin mostrar valor), `application.yml:82`, `MailSyncService.java:360-368`; tests `MailSyncServiceTest.firstSyncWithStartDateFiltersEarlierMessagesAndRequestsAfterEpochSeconds`, `MailboxConfigurationTest.mailboxSettingsBeanFailsFastOnInvalidConfiguration`, `MailboxStartupFailureTest.startupFailsWhenSyncStartDateIsInvalidWithoutShowingValue`.
5. Gmail sin modificar correos: `GmailMailboxGateway.java:116-147` usa únicamente `restClient.get()`; no hay POST/PUT/DELETE/actualización de etiquetas; tests `GmailMailboxGatewayTest` (MockRestServiceServer) y API con gateway simulado.
6. Metadatos y adjuntos en `NOT_DOWNLOADED` con `partId`: `MailSyncService.java:408-469` (`MailMessageRecord` sin cuerpo, adjuntos `NOT_DOWNLOADED`, `partId` obligatorio, omisión con aviso si falta); `MailMessagePersistenceIntegrationTest.persistsMessageAndAttachmentsAtomicallyWithDefaults`; API `manualSyncReturns202...` verifica `attachments[0].partId` y `status=NOT_DOWNLOADED`.
7. Fallo parcial, log y `ERROR` por autenticación rechazada: `MailSyncService.java:252-280` (fallos aislados, `PARTIAL`, log sin contenido), `:313-321,216-218,349-357` (`markError` + `FAILED`); tests `partialFailureDoesNotStopOthersAndFreezesWatermarkUntilGap`, `invalidMessageSummaryCountsAsPartialFailureWithLogRedaction`, `tokenRefreshRejectionsMarkAccountErrorAndOtherErrorsKeepAccount`, `listingAuthRejectionMarksErrorAndOtherListingErrorsKeepAccount`; API `rejectedRefreshMovesAccountToErrorAndRecordsFailedSyncState`.
8. `POST /api/v1/mailbox/accounts/{id}/sync` ADMIN, 202 y 409 `SYNC_IN_PROGRESS`: `MailSyncController.java:104-112`, `MailSyncService.java:101-130` (auth, cuenta, alcance, `requireWrite`, estado, `tryLock`), `ErrorCode.java:31`; API `manualSyncReturns202PersistsMessagesAndExposesStateListAndDetail`, `manualSyncReturns409WhenLockHeldOrAccountNotConnected`, `endpointsEnforceSessionRoleScopeAndCsrfPrecedence`.
9. `GET /api/v1/mailbox/accounts/{id}/sync-state`: `MailSyncController.java:139-148`, `MailSyncService.java:132-147` (estado o nunca sincronizado + `inProgress`); API `syncStateReportsNeverSyncedAndInProgressFromLockTable`.
10. Listado paginado/filtrado y detalle con adjuntos: `MailSyncController.java:182-207` (`sender`, `subject`, `from`, `to`, `page`, `size`), `MailMessageController.java:72-80`, `MailMessageSpecifications.java:23-62` (comodines escapados, rango inclusivo, orden `receivedAt DESC, id DESC`); API `manualSyncReturns202...` (paginación, filtros, rango, detalle y `NOT_DOWNLOADED`) y `MailMessagePersistenceIntegrationTest.findPageFiltersWildcardsEscapedAppliesInclusiveDateRangeAndOrderPagination`.
11. Alcance y roles HIST-015: `MailSyncService.java:101-108,133-136`, `MailMessageService.java:41-46,50-62`, `MailSyncController.java:210-232`, `MailMessageController.java:83-93`; tests `endpointsEnforceSessionRoleScopeAndCsrfPrecedence` (401/403/404/CSRF) y `MailMessageServiceTest` (alcance, precedencia, 404).
12. Logs sin contenido de correos/adjuntos: `MailSyncService.java:118-121,159-160,184-201,219-233,270-274,296-300` solo ids, resultado, motivo y clase de excepción; `MailSyncServiceTest.invalidMessageSummaryCountsAsPartialFailureWithLogRedaction` y `decryptFailureAndMissingTokenRecordFailedStateWithoutTouchingAccount` comprueban que no aparecen asunto, remitente, destinatarios, snippet, token ni refresh token.
13. Pruebas simulan Gmail y cubren escenarios: `MailSyncServiceTest`, `MailSyncApiIntegrationTest`, `GmailMailboxGatewayTest`, `MailMessagePersistenceIntegrationTest`, `MailSyncStatePersistenceIntegrationTest`, `MailSyncLockAdapterIntegrationTest`, `MailSyncSchedulerTest`, `MailMessageServiceTest`, `MailSyncDomainModelTest` (dobles/MockRestServiceServer/PostgreSQL efímero en `dind`; sin llamadas a Google real).
14. OpenAPI generado desde el código y catálogo de errores: `MailSyncApiIntegrationTest.openApiContractDocumentsSyncAndMessageOperationsWithoutInternalIds` valida `/v3/api-docs` (4 operaciones, respuestas 202/401/403/404/409, parámetros de listado, esquemas y ausencia de `gmailMessageId`/`gmailAttachmentId`/`localPath`); `docs/api/error-codes.md:47-48` incluye `SYNC_IN_PROGRESS` y `ErrorCodesCatalogTest` pasa en `mvn verify`.
15. JaCoCo CSV en `mvn verify` y cobertura ≥80 % nuevo: ver gate 3 (96.7 % nuevo/modificado; CSV y XML generados en `backend/target/site/jacoco/`).
16. Sin secretos en código ni configuración: ver gate 6.

### Gate 6 · Secretos

- `python3 scripts/secret-scan.py --base e0cbc8f` → `ficheros .env versionados (que no son ejemplo): 0`, `secretos confirmados (patron de token): 0`, `lint en lineas anadidas: 0`; 6 candidatos "a revisar" son falsos positivos (constantes `REASON_*` en `MailSyncService.java:58-59` y literales de prueba en `MailSyncApiIntegrationTest.java:69,81-82` con clave/tokens ficticios).
- Sonar `search_security_hotspots` → 0 hotspots. `backend/.dockerignore:12-14` excluye `.env`/`*.env`; `docker-compose.yml`/`.env.example` solo tienen variables no secretas y placeholders vacíos.
- Ficheros de despliegue sin cambios tras la medición de devops: `git diff --stat b63c8cc..HEAD -- docker-compose.yml .env.example backend/Dockerfile backend/.dockerignore` vacío; `git show --stat b63c8cc` solo añade `docker-compose.yml` (+4 líneas medidas por devops) y el REPORT. Gate 12 se mantiene válido.

### Gate 7 · Vulnerabilidades

- `./mvnw -B -ntp -l /tmp/HIST-020/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-020/deps.txt` y `python3 scripts/osv-check.py /tmp/HIST-020/deps.txt` → `coordenadas Maven unicas: 179`, `CONTROL log4j-core:2.14.1 -> 8 avisos`, `VULNERABILIDADES (ids): 0`.
- `backend/pom.xml`, `backend/Dockerfile`, `backend/.dockerignore` sin cambios vs `e0cbc8f`. Sin dependencias desactualizadas con vulnerabilidad.

### Gate 8 · Seguridad de código

- Validación de entrada: `MailSyncController.java:51` `@Validated`, `:185-196` `@Min(0)`, `@Min(1) @Max(100)`, `@Size(max=500/1000)`, `@DateTimeFormat`; `MailMessageFilter.java:14-18` rechaza `from > to` (`IllegalArgumentException` → `VALIDATION_ERROR` en `MailSyncController.java:229-231`); tipo inválido → 400 (`GlobalExceptionHandler.java:64-68`). Filtros LIKE con `CriteriaBuilder` parametrizado y escape de `\`, `%`, `_` (`MailMessageSpecifications.java:43-62`).
- Errores centralizados: `GlobalExceptionHandler.java:33` `@RestControllerAdvice` con handlers `ConstraintViolationException`, `MethodArgumentTypeMismatchException`, `AuthenticationException`, `CsrfException`, `AccessDeniedException`, `ApiException` y catch-all sin exponer traza (`:125-129`). Traducción uniforme en `MailSyncController.java:210-232` y `MailMessageController.java:83-93`.
- Autenticación/autorización: casos de uso aplican `authorizeModule`, `requireScopeAvailable`, alcance de la cuenta propietaria y `requireWrite` solo en sincronización manual (`MailSyncService.java:101-108,133-136`; `MailMessageService.java:41-46,51-62`); rutas cubiertas por `SecurityConfiguration` (CSRF/sesión) sin cambios.
- Datos sensibles: DTOs sin `gmailMessageId`, `gmailAttachmentId`, `localPath` (`MailMessageResponseMapper.java:32-81`; aserciones API `:289,294,374-376`); `MailboxSettings.toString` redacta credenciales (`:99-104`); `MailSyncService` descifra el refresh token solo en memoria (`:289-302`) y no lo registra; gateway solo `GET` con Bearer sin logs (`GmailMailboxGateway.java:116-147`).
- Logs sin contenido: ver CA12.

### Gate 11 · Documentación

- `git diff --stat e0cbc8f..HEAD -- backend/README.md docs/api/error-codes.md` → `backend/README.md` 124 líneas y `docs/api/error-codes.md` 3 líneas.
- `grep` en README confirma variables (`:279-280`), migración V9/tablas (`:314-335`), sincronización y bloqueo (`:696-760`), catálogo de errores (`:798`), pruebas (`:885-886`), endpoints (`:1074-1077`, `:1114-1116`) y entrada de historial (`:1189`). `docs/api/error-codes.md:48` documenta `SYNC_IN_PROGRESS` y `:47` amplía `MAIL_ACCOUNT_INVALID_STATE_TRANSITION`.

## Historial

- it.1 (2026-12-25): devops OK; gate 12 cumplido en `dind` (build 34.111 s, tamaño 289 889 651 bytes, `--no-cache` 2m04.112 s con mismo tamaño, arranque healthy 21.595 s, Flyway V9 aplicada, fecha inválida falla con código 1 y mensaje claro, recuperación ~15,3 s, no root, 0 secretos); `docker-compose.yml` completado con las cuatro variables de HIST-020; sin hallazgos `DEP-` nuevos.
- it.1 (2026-12-25): verify OK en `b63c8cc`; gates 1-8 y 11 cumplidos: `mvn verify` BUILD SUCCESS con 757 tests y 0 fallos, cobertura nuevo/modificado 96.7 % (global 98.1 %), duplicación 0.5 % global / 0.21 % nuevo y 0 hotspots (Sonar MCP), 16/16 criterios con evidencia, 0 secretos, 0 vulnerabilidades OSV (179 coordenadas; control 8 avisos), seguridad de código revisada y documentación al día; sin hallazgos `VAL-`/`SEC-`; desviación menor de allowlist `org.hibernate..` justificada.
- it.1 (2026-12-25): review — auditoría sobre `2ede958`; reverificación `git diff --stat b63c8cc..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacía; coherencia DESIGN ↔ código ↔ tests ↔ documentación sin desviaciones funcionales/de contrato; trazabilidad completa (gate 13 ✅ con observaciones); PR #12 `OPEN` en `e0cbc8f` (5 commits locales sin publicar; cuerpo sin enlaces a DESIGN/REPORT; sin revisor técnico distinto del autor) → `REV-017`, `REV-018` (Media) y `REV-019` (Baja, allowlist `org.hibernate..`); sin hallazgos `VAL-`/`SEC-`/`DEP-` nuevos; `DEP-009` preexistente en seguimiento; sin excepciones `EXC-`; recomendación **Aprobado con observaciones**; G2 pendiente de persona.
