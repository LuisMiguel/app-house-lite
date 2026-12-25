# REPORT-018

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-018 (Módulos `mailbox` y `mail-filters` en el catálogo y bloqueo de tareas programadas) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones** · Motivo: PR #10 `OPEN` y sincronizada (head `7021150` = HEAD local; incluye `REPORT-018`, DESIGN-018 y ADR-020 con referencia a PR #10), gate 13 ✅; reverificación vacía (sin cambios en código verificado desde `3e02915`); 11/11 gates aplicables ✅ (1-8, 11, 12, 13; 9-10 n.a.); solo hallazgos Media/Baja abiertos con acción planificada (REV-012, REV-014, REV-013); riesgos RSK-129/130 mitigados y aceptados en G1; sin excepciones. Pendiente para el merge: la revisión técnica por persona distinta de quien generó el cambio no está registrada en la PR (REV-014; declarada en conversación; solo hay una persona en el equipo) |
| **Verificado (ver Gates)** | 11 de 11 gates aplicables cumplidos (1-8, 11, 12, 13 ✅; 9-10 n.a.) · hallazgos abiertos: C/A/M/B = 0/0/2/1 |
| **Debes mirar tú** | 1) Registrar en la PR #10 tu revisión técnica (GitHub `reviewRequests=[]`, `reviews=[]`, sin comentarios); con un solo miembro humano se acepta como distinta de los agentes que generaron el cambio, pero es requisito de Done/merge. 2) Riesgos RSK-129 (Media) y RSK-130 (Baja): aceptados en G1 y mitigados; confirmar su aceptación en G2. 3) Sin excepciones a estándar pendientes. 4) Aceptar como observaciones con acción planificada REV-012 (formato de commits, Media), REV-014 (revisión técnica no registrada en la PR, Media) y REV-013 (`.sonar/` sin ignorar, Baja). |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | Persona responsable de G2 (persona que responde) · 2026-12-25 · distinta de quien generó el cambio: **Sí** (agentes dev/architect) · **Aprobado con observaciones** (acepta riesgos RSK-129/RSK-130 y observaciones REV-012, REV-014 y REV-013 con acción planificada; la revisión técnica debe constar en la PR #10 antes del merge) |

## Metadatos

Origen: HIST-018 · Loop: Feature · DESIGN: DESIGN-018 (G1 aprobado 2026-12-25) · ADR: ADR-020 · PR: #10 (OPEN, https://github.com/LuisMiguel/app-house-lite/pull/10) / rama `feature/HIST-018-mailbox-modules-scheduling-lock` (head PR `7021150` = HEAD local; rama sincronizada con `origin`) · Commit verificado: `3e02915f2c3dfbb8aad18f6a4104ec5259b3e80a` (código de aplicación en `e0e320d`; artefacto de despliegue en `3e02915`) · Iteraciones: dev 1, verify 1, devops 1, review 3 (reejecución sobre PR sincronizada)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-018/mvn-verify.log verify` → `BUILD SUCCESS` (9:59 min) | 3e02915 |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ 568 / 0 (0 errores, 0 omitidas) | `mvn verify`; `mvn-summary.py` → 568 ejecutados, 0 fallos, 0 errores, 0 omitidos | 3e02915 |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ 100.0 % (54/54, nivel clase) · global 98.5 % (2501/2539) · Sonar `new_coverage` 96.5 % | `python3 scripts/jacoco-coverage.py --base origin/master` (base `f0a4d45`); MCP `sonarqube` `get_component_measures` | 3e02915 |
| 4 | Duplicación | ✅ 0.7 % global (74 líneas) · new code 0.3251 % ≤ 5 % | SonarQube `app-house-backend` (`sonar-maven-plugin 4.0.0.4121`, `ANALYSIS SUCCESSFUL`, SCM `3e02915`; MCP `sonarqube`); QG `ERROR` solo por `new_violations=2` heredados y fuera del diff (ver Detalle) | 3e02915 |
| 5 | Criterios de aceptación | ✅ 10/10 con evidencia | Ver tabla CA en Detalle de verificación | 3e02915 |
| 6 | Secretos | ✅ 0 | `python3 scripts/secret-scan.py --base origin/master` → `.env` versionados 0, secretos confirmados 0, a revisar 0, lint 0; hotspots Sonar 0; `grep` de credenciales en `backend/src/main` sin coincidencias; `docker-compose.yml:36-37` solo variables no sensibles | 3e02915 |
| 7 | Vulnerabilidades críticas | ✅ 0 | `./mvnw -B -ntp -l /tmp/HIST-018/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-018/deps.txt` + `python3 scripts/osv-check.py /tmp/HIST-018/deps.txt` → 179 coordenadas, control `log4j-core:2.14.1 -> 8 avisos`, `VULNERABILIDADES (ids): 0`. Desactualizadas informativas: ShedLock `7.12.0 -> 7.13.0` (`shedlock-spring`, `shedlock-provider-jdbc-template`), springdoc `3.3.0 -> 3.3.1` y versiones gestionadas por Spring Boot | 3e02915 |
| 8 | Seguridad de código | ✅ | Lectura fichero:línea: `DeclaredModule.java:8-13,34-44`, `SchedulingConfiguration.java:21-33`, `LogRetentionScheduler.java:26-43`, `AuditConfiguration.java:34-38`, `V5__add_mailbox_and_mail_filters_modules.sql:1-5`, `V6__grant_admin_roles_for_new_modules.sql:1-11`, `V7__create_shedlock_table.sql:1-7`, `application.yml:76-79`, `pom.xml:26,78-87`, `docker-compose.yml:36-37`; sin endpoints nuevos, validación y errores centralizados sin cambios, logs sin datos sensibles, visibilidad por rol/estado (CA5), sin Redis (`grep` solo `backend/README.md:406`) | 3e02915 |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | ✅ | `backend/README.md` actualizado (V5-V7, módulos de negocio, `ADMIN` inicial y bases existentes, ShedLock: tabla, `usingDbTime`, convención por tarea y retención, variables, pruebas); `.env.example:96-103` documenta las dos variables opcionales; sin cambios de contrato OpenAPI ni códigos (según DESIGN); `grep` confirma `V5`..`V7`, `mailbox`, `mail-filters`, `ShedLock` y las variables en README | 3e02915 |
| 12 | Operación | ✅ | Ver sección **Operación**: versiones/digests fijados verificados, build y rebuild sin caché con tamaño idéntico, arranque healthy por `/actuator/health` y readiness, Flyway hasta V7 (módulos y `shedlock`), verificador de catálogo y administrador inicial sin errores, retención ejecutada con ShedLock sin Redis, recuperación tras reinicio, 0 secretos y usuario no root. Artefacto de despliegue en `3e02915`; código de aplicación en `e0e320d`. | 3e02915 / e0e320d |
| 13 | Trazabilidad | ✅ | `review`: PR #10 OPEN con head `7021150` = HEAD local y rama sincronizada con `origin` (`git branch -vv`: sin ahead/behind); contiene `docs/reports/REPORT-018.md`, DESIGN-018 y ADR-020 con referencia a PR #10 (commits `f7cc179`, `9503786`); descripción de la PR cita `docs/backlog/HIST-018.md`, DESIGN-018, ADR-020 y REPORT-018; commits de código (`b253fc6`, `1e0d025`, `3e02915`) citan HIST-018; cadena origen → DESIGN → ADR → código → tests → REPORT → PR completa. La revisión técnica no registrada en GitHub se registra como REV-014 (no es eslabón de trazabilidad) | 7021150 |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| — | — | Sin hallazgos `DEP-` en esta etapa (ver sección Operación). | — |
| — | — | Sin hallazgos nuevos de `verify`. Sonar mantiene dos issues preexistentes fuera del diff (`java:S4502` CRITICAL y `java:S3330` MINOR en `SecurityConfiguration.java:119-120`, heredados SEC-010); no afectan a código de HIST-018 y no bloquean los gates (ver Detalle). | — |
| REV-011 | Resuelto | Cerrado: la PR #10 está sincronizada con la rama local (head `7021150`), incluye `REPORT-018`, DESIGN-018 y ADR-020 con referencia a PR #10, y la descripción enlaza origen/DESIGN/ADR/REPORT; gate 13 ✅. La parte de revisión técnica no registrada se mantiene como REV-014. | — |
| REV-012 | Media | Dos commits usan scope en lugar del formato literal `tipo: descripción` de git.md: `b253fc6 feat(modules): register mailbox and mail-filters modules (HIST-018)` y `1e0d025 feat(audit): adopt ShedLock for distributed scheduling (HIST-018)`. Ambos citan el origen y el tipo es permitido. Además, `7b60204`, `f7cc179` y `7021150` citan el ID solo en el nombre del artefacto (`DESIGN-018`/`REPORT-018`) y no `HIST-018` literal. | Acción planificada: usar `tipo: descripción` y citar `HIST-018` en commits futuros; no se reescribe historia sin confirmación. |
| REV-013 | Baja | `backend/.sonar/spring-context-model.json` queda sin seguimiento en el árbol de trabajo y `.gitignore` no ignora `.sonar/`; es salida del análisis Sonar y no debe entrar en la PR. | Acción planificada: no commitear; añadir `.sonar/` a `.gitignore` en un cambio posterior. |
| REV-014 | Media | Revisión técnica por persona distinta de quien generó el cambio no registrada en la PR #10: `gh pr view 10` → `reviewRequests=[]`, `reviews=[]`, sin comentarios. La persona declaró en la conversación que asume la revisión técnica (distinta de los agentes que generaron el cambio); con un solo miembro humano en el equipo no hay segunda persona. FRAMEWORK §2 (Done) y git.md la exigen antes del merge. | Acción planificada: la persona registra su revisión técnica en la PR #10 (review o comentario) antes del merge; no requiere volver a dev. |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-129 | Duraciones de bloqueo mal configuradas: un `lockAtMostFor` corto permitiría solapar ejecuciones y uno excesivo retrasaría la siguiente; un `lockAtLeastFor` alto saltaría disparos. | Media | Mitigada e implantada: defaults 10m/1m en `application.yml:76-79`, override por variables en `.env.example:96-103` y `docker-compose.yml:36-37`, propiedad por tarea y pruebas (`SchedulingConfigurationTest`, `SchedulingConfigurationOverrideIntegrationTest`, `SchedulingLockIntegrationTest`) y evidencia de operación con override 12m/90s. Aceptada en G1; pendiente confirmar en G2. | Persona G1 (2026-12-25) |
| RSK-130 | Nueva dependencia ShedLock: incompatibilidad con Spring Boot 4 o vulnerabilidad conocida. | Baja | Mitigada: versión fija `7.12.0` en `backend/pom.xml` (propiedad `shedlock.version`), OSV sobre 179 coordenadas con control positivo → 0 vulnerabilidades; desactualización a 7.13.0 solo informativa. Aceptada en G1; pendiente confirmar en G2. | Persona G1 (2026-12-25) |
| — | Excepciones a estándares (EXC-*) | — | Ninguna: no se solicitan excepciones. | — |

## Desviaciones respecto al DESIGN

Ninguna en código. El código, las migraciones y la documentación coinciden con DESIGN-018: V5-V7, `DeclaredModule` con `MAILBOX`/`MAIL_FILTERS` no sistema, `SchedulingConfiguration` con `@EnableSchedulerLock` y `JdbcTemplateLockProvider` con `usingDbTime()`, retirada de `@EnableScheduling` en `AuditConfiguration`, `@SchedulerLock` en `LogRetentionScheduler`, `app.scheduling.log-retention.*`, pruebas descritas en Solución §6 y documentación en README y `.env.example`. El único cambio de despliegue de devops (`docker-compose.yml:36-37`, dos variables opcionales) está alineado con `application.yml` y `.env.example`. Los commits posteriores a `3e02915` son solo documentación (`f7cc179` REPORT-018; `9503786` referencias PR #10 en DESIGN-018/ADR-020; `7021150` actualización de REPORT-018), sin cambios en el código verificado (`git diff --stat 3e02915..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío).

## Trazabilidad y PR

| Eslabón | Referencia |
|---|---|
| Origen | `docs/backlog/HIST-018.md` (CA1-CA10; citado en commits y descripción de la PR #10) |
| DESIGN | `docs/design/DESIGN-018.md` (G1 aprobado 2026-12-25; commit `7b60204`; referencia a PR #10 añadida en `9503786`, incluida en la PR #10) |
| ADR | `docs/adr/ADR-020.md` (Aprobado 2026-12-25; commit `7b60204`; referencia a PR #10 añadida en `9503786`, incluida en la PR #10) |
| Código | `b253fc6` (V5, V6, `DeclaredModule`, pruebas de módulos/migraciones), `1e0d025` (V7, ShedLock en `pom.xml`, `SchedulingConfiguration`, `AuditConfiguration`, `LogRetentionScheduler`, pruebas de bloqueo/visibilidad/admin/ArchUnit), `3e02915` (`docker-compose.yml`); los tres están en la PR #10 |
| Tests | `FlywayMigrationsIntegrationTest`, `SchedulingLockIntegrationTest`, `SchedulingConfigurationTest`, `SchedulingConfigurationOverrideIntegrationTest`, `MeModulesApiIntegrationTest`, `UserVisibleModulesServiceTest`, `InitialAdminIntegrationTest`, `InitialAdminServiceTest`, `DeclaredModuleTest`, `ModuleCatalogVerifierTest`, `ModuleCatalogStartupFailureTest`, `HexagonalArchitectureTest`; 568 pruebas / 0 fallidas en `3e02915` |
| Documentación | `e0e320d`: `backend/README.md`, `.env.example`; `f7cc179`: `docs/reports/REPORT-018.md` (incluido en la PR #10) |
| REPORT | `docs/reports/REPORT-018.md` (commit `7021150`, incluido en el head de la PR #10) |
| PR | **#10 OPEN** (https://github.com/LuisMiguel/app-house-lite/pull/10; no draft; `mergeable=MERGEABLE`; `reviewDecision` vacío). Autor: `LuisMiguel` · Revisores: ninguno (`reviewRequests=[]`) · `reviews=[]` · Revisor técnico distinto del autor: **No evidenciado en la PR** (la persona indica en la conversación que asume la revisión técnica como distinta de los agentes que generaron el cambio; no registrado en GitHub; REV-014) · Head PR: `7021150` · HEAD local: `7021150` (rama sincronizada con `origin`) · Gate 13: ✅ |
| Reverificación | `git diff --stat 3e02915..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (exit 0): lo verificado en `3e02915` sigue vigente; los commits posteriores (`f7cc179`, `9503786`, `7021150`) son solo documentación (`REPORT-018`, `DESIGN-018`, `ADR-020`) y están en la PR #10. |

## Operación (solo si aplica)

Aplica: Feature con cambios de dependencias (`ShedLock 7.12.0`), configuración (`application.yml`, `.env.example`) y artefacto de despliegue (`docker-compose.yml`); sin cambios de imágenes base ni de `backend/Dockerfile`. Todo lo medido se ejecutó contra el daemon aislado `dind` (`DOCKER_HOST=tcp://dind:2375`; Docker Server `27.5.1 linux/x86_64`), sin usar el Docker del host. Contexto: `docs/design/DESIGN-018.md` (+ `ADR-020`), G1 aprobado; código de aplicación y documentación en `e0e320d` (commits `b253fc6`, `1e0d025`, `e0e320d`) y artefacto de despliegue de esta etapa en `3e02915`.

### Versiones, digests y vulnerabilidades

- `backend/Dockerfile:9` — `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320`.
- `backend/Dockerfile:23` — `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`.
- `docker-compose.yml:64` — `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`.
- `docker buildx imagetools inspect <imagen> --format '{{json .Manifest.Digest}}'` para las tres imágenes devolvió exactamente los digests fijados; `docker manifest inspect --verbose <imagen>` mostró los manifiestos por plataforma de las referencias fijadas. Ninguna referencia usa `latest` (solo comentarios que lo prohíben en `backend/Dockerfile:3` y `docker-compose.yml:61`).
- `./mvnw -B -ntp dependency:list -DoutputFile=/tmp/HIST-018/deps.txt` + `python3 scripts/osv-check.py /tmp/HIST-018/deps.txt` → 179 coordenadas Maven únicas, `CONTROL log4j-core:2.14.1 -> 8 avisos`, `VULNERABILIDADES (ids): 0`. ShedLock aparece en `7.12.0`: `shedlock-spring`, `shedlock-core`, `shedlock-provider-jdbc-template` y `shedlock-sql-support`.

### Cambio de artefacto de despliegue en esta etapa

- `docker-compose.yml:36-37` — añadidas `APP_SCHEDULING_LOG_RETENTION_LOCK_AT_MOST_FOR` (defecto `10m`) y `APP_SCHEDULING_LOG_RETENTION_LOCK_AT_LEAST_FOR` (defecto `1m`) al entorno del backend, alineadas con `application.yml:76-79` y `.env.example:96-103`. Sin cambios en `backend/Dockerfile`, `backend/.dockerignore`, imágenes ni volumenes.
- `docker compose -p hist018devops --env-file /tmp/HIST-018/compose-vars.txt config --quiet` → exit 0 (variables de prueba no secretas).

### Build, tamaño, usuario y reproducibilidad

- `time docker build --progress=quiet -t app-house-backend:0.1.0 ./backend` → OK, imagen `sha256:552059c2ec21f63a1e54d67e5a7ce0245b7c8f7c44dbc57da2a3b10a45d4b017`; `real 0m50.691s`.
- `time docker build --progress=quiet --no-cache -t app-house-backend:hist018-repro ./backend` → OK, reconstrucción completa sin caché; imagen `sha256:86c142991d4a2277d7f9fa812c519c038019e39618f681052d189d37a491640b`; `real 2m15.972s`.
- `docker image inspect --format '{{.Size}} {{.Id}} {{.RepoTags}}' app-house-backend:0.1.0 app-house-backend:hist018-repro` → `289701489` bytes en ambas (mismo tamaño; build reproducible en tamaño).
- `docker image inspect --format '{{json .Config.User}}' app-house-backend:0.1.0` → `"10001:10001"`; `docker compose ... exec -T backend id` → `uid=10001(app) gid=10001(app) groups=10001(app)` (`backend/Dockerfile:37`).

### Arranque, salud, Flyway y datos

- `time docker compose -p hist018devops --env-file /tmp/HIST-018/compose-vars.txt up -d --wait` → OK; `real 0m22.772s`. `docker compose ... ps` → `backend` `Up ... (healthy)` con `0.0.0.0:18018->8080/tcp` y `postgres` `Up ... (healthy)`.
- `docker compose ... logs --tail 40 backend`: `FlywayExecutor` → `Database: jdbc:postgresql://postgres:5432/appdb (PostgreSQL 17.6)`; `Successfully validated 7 migrations`; migraciones V1-V7 aplicadas incluidas `5 - add mailbox and mail filters modules`, `6 - grant admin roles for new modules`, `7 - create shedlock table`; `Successfully applied 7 migrations to schema "public", now at version v7`; `Started Application in 13.073 seconds`; `ModuleCatalogVerifier` → `Module catalog verified: all declared modules exist in database`; `InitialAdminRunner` → `Initial admin bootstrap completed`.
- `curl -sS -w '\nHTTP %{http_code}\n' http://dind:18018/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}` `HTTP 200`; `http://dind:18018/actuator/health/readiness` → `{"status":"UP"}` `HTTP 200`.
- `docker compose ... exec -T postgres psql -U devops_test_user -d appdb -c "SELECT installed_rank, version, description, success FROM flyway_schema_history ORDER BY installed_rank"` → 7 filas (`1`..`7`, `success = t`).
- `... -c "SELECT code, name, active FROM app_module ORDER BY code"` → 6 filas: `access-logs`, `groups`, `mail-filters`, `mailbox`, `modules`, `users`, todas `active = t`.
- `... -c "SELECT column_name, data_type, is_nullable FROM information_schema.columns WHERE table_name='shedlock' ORDER BY ordinal_position"` → `name character varying NO`, `lock_until timestamp without time zone NO`, `locked_at timestamp without time zone NO`, `locked_by character varying NO`.
- `... -c "SELECT u.email, m.code, r.role FROM user_module_role r JOIN app_user u ON u.id=r.user_id JOIN app_module m ON m.id=r.module_id ORDER BY m.code"` → 6 filas del administrador inicial creado (`despliegue.prueba@example.com`, dato de prueba no real) con rol `ADMIN` en los seis módulos (`access-logs`, `groups`, `mail-filters`, `mailbox`, `modules`, `users`).

### Retención con ShedLock y sin Redis

- `docker compose ... exec -T backend printenv APP_SCHEDULING_LOG_RETENTION_LOCK_AT_MOST_FOR` → `12m`; `... APP_SCHEDULING_LOG_RETENTION_LOCK_AT_LEAST_FOR` → `90s` (override de prueba sobre los defaults `10m`/`1m`), pasados desde `docker-compose.yml:36-37`.
- `APP_LOGS_RETENTION_CRON=*/5 * * * * *` (dato de prueba) + `docker compose ... up -d --wait` → `real 0m17.187s`; `docker compose ... logs --tail 40 backend` muestra una sola ejecución `LogRetentionScheduler : Log retention purge completed: accessLogsDeleted=0 auditLogsDeleted=0` pese al disparo cada 5 s (el bloqueo mínimo de `90s` impide solapamientos).
- `docker compose ... exec -T postgres psql ... -c "SELECT name, locked_by, locked_at, lock_until FROM shedlock"` → fila `log-retention`, `locked_by = ec43134b70ce`, `locked_at = 2026-12-25 17:36:45.033305`, `lock_until = 2026-12-25 17:38:15.033305` (ventana de 90 s correspondiente al override). `SchedulingConfiguration.java:27-33` usa `JdbcTemplateLockProvider` con `usingDbTime()` y `V7` crea `shedlock`; `LogRetentionScheduler.java:26-30` lleva `@SchedulerLock(name = "log-retention")`; `grep -ri redis backend` solo coincide en `backend/README.md:406` (texto que confirma que no se usa Redis); `docker-compose.yml` no define servicio Redis.

### Recuperación

- `time docker restart -t 10 hist018devops-backend-1` → `real 0m1.105s`.
- `time docker compose -p hist018devops --env-file /tmp/HIST-018/compose-vars.txt up -d --wait` → `real 0m3.654s`; `docker compose ... ps` → `backend` de nuevo `healthy`; `curl http://dind:18018/actuator/health/readiness` → `{"status":"UP"}` `HTTP 200`; logs: `Successfully validated 7 migrations`, `Current version of schema "public": 7`, `Schema "public" is up to date. No migration necessary`, `Module catalog verified: all declared modules exist in database`, `Initial admin bootstrap completed`.

### Estático y secretos (gate 6)

- `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados (que no son ejemplo): 0`, `secretos confirmados (patron de token): 0`, `a revisar (clave con valor literal): 0`, `lint en lineas anadidas: 0`.
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:0.1.0` → solo variables base de la JRE (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`), sin tokens ni credenciales. `docker history app-house-backend:0.1.0` sin `COPY` de ficheros de entorno; `backend/.dockerignore:12-14` excluye `.env` y `*.env`.
- `docker-compose.yml:9-11` (`depends_on` con `condition: service_healthy`), `:38-43` y `:71-76` (health checks), `:44` y `:77` (`restart: unless-stopped`), `:47-53` y `:78-79` (`read_only`, `tmpfs`, `cap_drop: ALL`, `no-new-privileges`), `:13` (puerto configurable) y `:70` (volumen `postgres-data`); sin puertos publicados para PostgreSQL (solo red interna de compose). `backend/Dockerfile:1-42`: multi-etapa, sin `latest`, usuario no root, solo el jar ejecutable. `backend/src/main/resources/application.yml:7,20,33` solo referencian variables de entorno para credenciales; `.env.example:96-103` documenta las duraciones de bloqueo sin valores reales.

### Limpieza

- `docker compose -p hist018devops --env-file /tmp/HIST-018/compose-vars.txt down` (sin `-v`) → contenedores, red `hist018devops_default` eliminados; no se ejecutó `prune` ni se borraron volúmenes ajenos (el volumen `hist018devops_postgres-data` no se elimina con `down` sin `-v`).

### No medido

- Nada pendiente en esta etapa.

## Detalle de verificación (solo valores medidos)

**Comandos y métricas (commit `3e02915`, árbol sin cambios versionados)**
- Build y pruebas: `./mvnw -B -ntp -l /tmp/HIST-018/mvn-verify.log verify` → `BUILD SUCCESS`; `568` pruebas ejecutadas, `0` fallos, `0` errores, `0` omitidas; JaCoCo `All coverage checks have been met`.
- Cobertura nuevo/modificado: `python3 scripts/jacoco-coverage.py --base origin/master` → `100.0 % (54/54)` a nivel clase (`AuditConfiguration.java` 15/15, `LogRetentionScheduler.java` 14/14, `DeclaredModule.java` 19/19, `SchedulingConfiguration.java` 6/6); global informativa `98.5 % (2501/2539)`. SonarQube `new_coverage` `96.5 %`, `coverage` `96.8 %`, `line_coverage` `98.5 %`, `branch_coverage` `91.5 %`.
- Duplicación y calidad (MCP `sonarqube`): `./mvnw -B -ntp -o -l /tmp/HIST-018/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.token="$SONAR_TOKEN" -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.exclusions=target/**,.sonar/** -Dsonar.scm.revision=3e02915f2c3dfbb8aad18f6a4104ec5259b3e80a` → `ANALYSIS SUCCESSFUL` (log `:130`, SCM `:126`). Medidas: `duplicated_lines_density` 0.7 % (74 líneas), `new_duplicated_lines_density` 0.3251 %, `duplicated_blocks` 5, `duplicated_files` 5; `bugs`/`new_bugs` 0; `code_smells` 1 / `new_code_smells` 0; `security_hotspots` 0; complejidad 927 y cognitiva 419 (informativos); `ncloc` 7884. Quality Gate `ERROR`: `new_coverage` OK (96.5 ≥ 80), `new_duplicated_lines_density` OK (0.3251 ≤ 3), `new_violations` ERROR (2) por issues heredados ajenos al diff (ver abajo).
- Issues Sonar (MCP `sonarqube`): `java:S4502` CRITICAL en `SecurityConfiguration.java:119` (creado 2026-12-25T15:40:17), `java:S3330` MINOR en `SecurityConfiguration.java:120` (creado 2026-12-22), `java:S8786` MAJOR en `User.java:26`; dos `java:S8786` en `UpdateUserRequest.java:13-14` en estado `CLOSED`. Ninguno está en ficheros del diff de HIST-018 (`git diff --stat origin/master..HEAD -- backend/src/main/java/com/apphouse/auth/infrastructure/security/SecurityConfiguration.java` vacío; contenido idéntico a `origin/master`); `S4502` y `S3330` son los heredados SEC-010. `0` hotspots de seguridad.
- Dependencias: `./mvnw -B -ntp -l /tmp/HIST-018/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-018/deps.txt` + `python3 scripts/osv-check.py /tmp/HIST-018/deps.txt` → 179 coordenadas, control `log4j-core:2.14.1 -> 8 avisos`, `VULNERABILIDADES (ids): 0`; ShedLock `7.12.0` presente (`shedlock-spring`, `shedlock-core`, `shedlock-provider-jdbc-template`, `shedlock-sql-support`). Desactualizadas sin vulnerabilidad (informativo, no bloquea): `net.javacrumbs.shedlock:shedlock-spring` y `shedlock-provider-jdbc-template` `7.12.0 -> 7.13.0`; `org.springdoc:springdoc-openapi-starter-webmvc-ui` `3.3.0 -> 3.3.1`; versiones de `Dependency Management` con parches más nuevos gestionados por Spring Boot.
- Secretos (gate 6): `python3 scripts/secret-scan.py --base origin/master` → `ficheros .env versionados (que no son ejemplo): 0`, `secretos confirmados (patron de token): 0`, `a revisar (clave con valor literal): 0`, `lint en lineas anadidas: 0`; `grep` de `password|secret|token` con valor literal en `backend/src/main` sin coincidencias; Sonar hotspots 0; `docker-compose.yml:36-37` solo pasa variables no sensibles; `application.yml:76-79` y `.env.example:96-103` sin secretos.
- Operación (coherencia): `git diff --stat 3e02915..HEAD -- docker-compose.yml backend/Dockerfile backend/.dockerignore backend/pom.xml backend/src/main/resources/application.yml .env.example` vacío; `git diff --stat e0e320d..HEAD` solo `docker-compose.yml` (+2 líneas, variables `APP_SCHEDULING_LOG_RETENTION_LOCK_*` en `docker-compose.yml:36-37`), coherentes con `application.yml:76-79` y `.env.example:96-103`. La sección Operación se midió en `3e02915` sobre el código de `e0e320d`; no requiere repetición.

**Criterios de aceptación (HIST-018)**

| CA | Evidencia | Resultado |
|---|---|---|
| CA1 | `./mvnw verify` → `BUILD SUCCESS`, 568 pruebas / 0 fallidas (`mvn-verify.log`, `mvn-summary.py`) | ✅ |
| CA2 | `V5__add_mailbox_and_mail_filters_modules.sql:1-5` inserta `mailbox` y `mail-filters` activos con nombre y descripción, idempotente; `FlywayMigrationsIntegrationTest.v5RegistersMailboxAndMailFiltersAsActiveBusinessModulesIdempotently`; `DeclaredModuleTest` (no sistema); `ModulesApiIntegrationTest.updateModuleCanDeactivateAndReactivateBusinessModule` y `MeModulesApiIntegrationTest.deactivatedBusinessModuleReturns200AndIsHiddenFromMeModules` | ✅ |
| CA3 | `DeclaredModule.java:8-13` declara `MAILBOX` y `MAIL_FILTERS` (`system=false`); `ModuleCatalogVerifierTest.succeedsWhenAllDeclaredModulesExist`, `failsListingMissingBusinessModules`, `failsListingMissingSystemAndBusinessModules`; `ModuleCatalogStartupFailureTest` exige ambos y los nombra si faltan | ✅ |
| CA4 | `V6__grant_admin_roles_for_new_modules.sql:1-11` concede `ADMIN` en ambos módulos solo a `APPROVED` con `ADMIN` en `users` y `ON CONFLICT DO NOTHING`; `FlywayMigrationsIntegrationTest.v6GrantsAdminToApprovedUsersAdminOfUsersPreservesExistingRolesAndIsIdempotent` (excluye `PENDING`/`REJECTED`/`DISABLED` y lectores, conserva `READER`, reejecución idempotente); `InitialAdminServiceTest.createsApprovedAdminInRootGroupWithAdminRoleInAllModules`; `InitialAdminIntegrationTest.createsApprovedAdminInRootGroupWithAdminRoleInAllSystemModules` e `isIdempotentAndDoesNotModifyExistingData` (no pisa `READER`) | ✅ |
| CA5 | `MeModulesApiIntegrationTest.exposesMailboxAndMailFiltersAccordingToRoleAndActiveState` (solo `READER`/`ADMIN` activos), `deactivatedBusinessModuleReturns200AndIsHiddenFromMeModules`, `inactiveModuleWithAdminRoleIsHidden`; `UserVisibleModulesServiceTest.exposesMailboxAndMailFiltersOnlyWhileActiveAndWithReaderOrAdminRole` (oculta `NO_ACCESS`, sin fila e inactivo) | ✅ |
| CA6 | `V7__create_shedlock_table.sql:1-7`; `SchedulingConfiguration.java:21-33` (`@EnableScheduling`, `@EnableSchedulerLock`, `JdbcTemplateLockProvider` con `usingDbTime()`); `application.yml:76-79` define mínimo/máximo configurables; `FlywayMigrationsIntegrationTest.v7CreatesShedlockTableWithExpectedColumnsAndPrimaryKey`; `SchedulingLockIntegrationTest.configuresJdbcLockProviderAndResolvesTaskPropertiesWithDefaults` y `twoIndependentProvidersDoNotRunSameLockedTaskConcurrentlyAndNextAcquiresAfterRelease` (exclusión mutua y siguiente adquisición); `SchedulingConfigurationOverrideIntegrationTest.propertyOverridesChangeResolvedLockDurations`; sin Redis (`grep -ri redis backend` solo `backend/README.md:406`) | ✅ |
| CA7 | `LogRetentionScheduler.java:26-30` añade `@SchedulerLock(name = "log-retention", lockAtMostFor/lockAtLeastFor por propiedades)` manteniendo `@Scheduled`; `SchedulingConfigurationTest.logRetentionSchedulerDeclaresConfiguredLockProperties`; `LogRetentionSchedulerTest` existente pasa en la suite | ✅ |
| CA8 | Pruebas nuevas/actualizadas y verdes: `FlywayMigrationsIntegrationTest` (V5/V6/V7), `InitialAdminServiceTest`/`InitialAdminIntegrationTest`, `UserVisibleModulesServiceTest`/`MeModulesApiIntegrationTest`, `DeclaredModuleTest`, `ModuleCatalogVerifierTest`, `ModuleCatalogStartupFailureTest`, `SchedulingConfigurationTest`, `SchedulingLockIntegrationTest`, `SchedulingConfigurationOverrideIntegrationTest`, `HexagonalArchitectureTest` | ✅ |
| CA9 | `backend/pom.xml:144-157` genera CSV/HTML/XML en `verify`; `backend/target/site/jacoco/jacoco.csv` generado; cobertura nuevo/modificado `100.0 % (54/54)` y global `98.5 %`; Sonar `new_coverage` `96.5 %` (≥ 80 %) | ✅ |
| CA10 | `secret-scan.py --base origin/master` → 0 secretos y 0 `.env` versionados; hotspots Sonar 0; sin credenciales literales en código/config; nuevas propiedades y variables de bloqueo no sensibles (`application.yml:76-79`, `.env.example:96-103`, `docker-compose.yml:36-37`) | ✅ |

**Lectura de seguridad (gate 8, fichero:línea)**
- Sin endpoints nuevos ni cambios de contrato (`DESIGN-018`): validación de entrada y errores centralizados (`GlobalExceptionHandler`) permanecen sin cambios; no hay datos sensibles en logs nuevos (`LogRetentionScheduler.java:38-42` registra clase y mensaje de la excepción sin datos de usuario).
- Migraciones SQL estáticas y parametrizadas por constantes, idempotentes (`ON CONFLICT DO NOTHING` en V5/V6); V6 restringe la concesión a usuarios `APPROVED` que ya eran `ADMIN` de `users` (`V6...sql:1-11`), sin elevar a otros estados ni pisar roles existentes.
- `DeclaredModule.java:34-44` trata `null`/código desconocido como no sistema; `SchedulingConfiguration.java:26-33` construye el `LockProvider` con `JdbcTemplate` y `usingDbTime()`, sin entradas externas; `LogRetentionScheduler.java:31-43` conserva la tolerancia a fallos y el bloqueo; `application.yml:4-7,32-33` mantiene credenciales solo por variables de entorno y las nuevas propiedades de bloqueo tienen defaults no sensibles.
- Issues Sonar heredados y fuera del diff de HIST-018: `java:S4502` (CRITICAL, `SecurityConfiguration.java:119`, SEC-010) y `java:S3330` (MINOR, `SecurityConfiguration.java:120`), ambos en fichero no modificado por esta historia; `java:S8786` en `User.java:26` preexistente. No hay issues nuevos en ficheros tocados.

## Historial

- it.1 (2026-12-25): verify completo sobre 3e02915; gates 1-8 y 11 ✅, 9-10 n.a., 12 coherente con 3e02915; cobertura nuevo/modificado 100 % (54/54 nivel clase) y Sonar new_coverage 96.5 %, duplicación 0.7 % (new 0.3251 %), OSV 0 vulnerabilidades, secretos 0, hotspots 0; hallazgos nuevos 0; Sonar conserva S4502/S3330 preexistentes fuera del diff (SEC-010); resultado OK.
- reejecución review 2 (2026-12-25): PR #10 verificada (`OPEN`, head `3e02915`, autor `LuisMiguel`, `reviewRequests=[]`, `reviews=[]`); 2 commits locales docs sin push (`f7cc179` REPORT-018, `9503786` refs PR #10 en DESIGN/ADR); REV-011 Alta (PR sin REPORT/refs PR en el head y sin revisión técnica registrada; gate 13 ❌); REV-012 Media, REV-013 Baja y RSK-129/130 sin cambios; recomendación Rechazado → architect (gate 13) y persona (push/revisión).
- reejecución review 3 (2026-12-25): PR #10 sincronizada (head `7021150` = HEAD local, `origin` al día) con `REPORT-018`, DESIGN-018 y ADR-020 referenciando PR #10; gate 13 ✅ -> REV-011 cerrado; reverificación `3e02915..HEAD` vacía en código; nuevo REV-014 Media (revisión técnica no registrada en la PR; declarada en conversación; un solo miembro humano); REV-012 Media, REV-013 Baja y RSK-129/130 sin cambios; recomendación Aprobado con observaciones.
