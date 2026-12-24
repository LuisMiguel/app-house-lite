# REPORT-014

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-014 (Administración y aprobación de usuarios con roles por módulo) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Rechazado → vuelve a: dev (acción de persona: publicar rama y abrir PR; requiere confirmación)** · Los gates técnicos 1-8, 11 y 12 están en verde en `f4bf155` (reverificación vacía) y la única observación de calidad es `VAL-014` (Media, con acción planificada), pero **no existe PR** para la rama: falta el último eslabón del gate 13 y no hay revisor técnico distinto del autor; sin PR no se cumple la condición de entrada de `review` ni "Done" (`git.md`). Abierta la PR y asignado revisor, el resto sostiene **Aprobado con observaciones** (`VAL-014`, Media). |
| **Verificado (ver Gates)** | 10 de 11 gates aplicables cumplidos (1-8, 11 y 12 ✅; 9-10 n.a. Feature; **13 ❌ PR ausente**, `REV-007`) · hallazgos abiertos: C/A/M/B = 0/0/2/0 (`VAL-014`, `REV-007`) · Reverificación `review`: `git diff --stat f4bf155..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío ⇒ lo verificado en `f4bf155` sigue vigente. |
| **Debes mirar tú** | 1) **Abrir la PR:** `feature/HIST-014-user-administration` no tiene upstream (`git branch -vv`), no está en `origin` (`git branch -r`) y `gh pr list --state all` no devuelve PR para HIST-014. El push y la apertura requieren tu confirmación (los agentes no hacen push); abre la PR enlazando `HIST-014`, `DESIGN-014`, `ADR-016` y `REPORT-014` con el estado de etapas y designa un revisor técnico distinto del autor antes del merge (`REV-007`). 2) **`VAL-014` (Media):** 2 issues nuevos `java:S8786` en `UpdateUserRequest.java:13-14` (`@Pattern(regexp = ".*\\S.*")`, backtracking no lineal acotado por `@Size(max=120/200)`); decidir aceptar la acción planificada (sustituir por un patrón sin backtracking en deuda técnica) o pedir el cambio ahora. 3) **Quality Gate de Sonar en `ERROR` por `new_violations=3`:** los 2 `java:S8786` nuevos + `java:S3330` preexistente fuera del diff (`SecurityConfiguration.java:101`, MINOR); sin vulnerabilidades críticas/altas y OSV con control positivo (8 avisos) y 0 vulnerabilidades. 4) **Riesgos `RSK-100` a `RSK-108`** (Media/Baja de `DESIGN-014`) mitigados y verificados; no hay excepciones `EXC-` que aprobar: confirma que los aceptas como mitigados. 5) Tras abrir la PR, repetir `review` para actualizar la ficha (no se re-miden gates 1-8/11/12: sin cambios de código desde `f4bf155`); sin cambios de código la recomendación pasará a Aprobado con observaciones y podrás firmar G2 como persona distinta de quien generó el cambio. |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen `docs/backlog/HIST-014.md` · Loop Feature · DESIGN `docs/design/DESIGN-014.md` / `docs/adr/ADR-016.md` · PR ausente (`REV-007`) / rama `feature/HIST-014-user-administration` · Commit verificado `f4bf155` (código en `8263d50`, `d56c506`, `b45b6bf`; operación en `60b25d3`) · Iteraciones (dev 1, devops 1, verify 1, review 1)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw -B -ntp -l /tmp/HIST-014/mvn-verify.log verify` en `backend/` → exit 0, `BUILD SUCCESS` (log:1062); sin cambios en frontend | `f4bf155` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 432 ejecutadas / 0 fallidas / 0 errores / 0 omitidas (`mvn-verify.log:1044`) | `f4bf155` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py --base 0115c29`: 98.2 % (698/711 líneas, nivel clase; umbral 80 % CUMPLE); global informativa 98.8 % (1782/1803); CSV generado por JaCoCo en `mvn verify` (`backend/pom.xml:122-173`); Sonar `new_coverage` 97.2 % | `f4bf155` |
| 4 | Duplicación | ✅ | SonarQube `app-house-backend` (MCP `sonarqube`): `duplicated_lines_density` 0.4 % global, `new_duplicated_lines_density` 0.22 % (umbral ≤ 5 %); análisis `sonar-maven-plugin:4.0.0.4121` (`mvn-sonar.log`) | `f4bf155` |
| 5 | Criterios de aceptación | ✅ | 17/17 con evidencia (tabla CA en Detalle) | `f4bf155` |
| 6 | Secretos | ✅ | `grep` de credenciales/secretos en `backend/src`, `docker-compose.yml`, `.env.example` y `application.yml` → 0 literales; SMTP solo por `${APP_MAIL_*}` (`application.yml:16-26`, `docker-compose.yml:26-32`, `.env.example:62-77` vacíos); Sonar security hotspots: 0; log de fallo de correo sin datos sensibles (`SmtpUserNotificationAdapter.java:73`) | `f4bf155` |
| 7 | Vulnerabilidades críticas | ✅ | `python3 scripts/osv-check.py /tmp/HIST-014/deps-all.txt` (175 coordenadas de `mvn dependency:list`): control `log4j-core:2.14.1` → 8 avisos; 0 vulnerabilidades (incluye `spring-boot-starter-mail:4.2.1`, `spring-boot-mail:4.2.1`, `jakarta.mail-api:2.1.5`, `angus-mail:2.0.5`). Sonar: 1 vulnerabilidad preexistente `java:S3330` en `SecurityConfiguration.java:101` (fuera del diff, MINOR/LOW) | `f4bf155` |
| 8 | Seguridad de código | ✅ | DTOs `jakarta.validation` + `@Validated`/`@Valid` (`UserAdministrationController.java:54,253,314,374,433`); errores centralizados `@RestControllerAdvice` (`GlobalExceptionHandler.java:32,63-67` mapea `MethodArgumentTypeMismatchException`→400 `MALFORMED_REQUEST`, 105-110 conflicto, 118-122 500 sin detalles); autenticación de sesión y CSRF (`SecurityConfiguration.java:93-102`); autorización provisional y ocultación 404 (`UserAccessResolver.java:57-114`); sin lógica en controlador; logs solo en `SmtpUserNotificationAdapter.java:73`. Hallazgo Media `VAL-014` por 2 `java:S8786` nuevos en regex de `UpdateUserRequest.java:13-14` | `f4bf155` |
| 9 | Regresión (Bugfix) | n.a. | Feature | |
| 10 | Tests intactos (Refactor) | n.a. | Feature | |
| 11 | Documentación | ✅ | `backend/README.md` actualizado (rutas `/api/v1/users`, reglas, variables SMTP, pruebas, historial HIST-014); `docs/api/error-codes.md:40-44` con los 5 códigos nuevos; OpenAPI generado desde anotaciones y verificado en `UsersAdministrationApiIntegrationTest.java:823-925`; `docs/adr/ADR-016.md` y `DESIGN-014` presentes | `f4bf155` |
| 12 | Operación | ✅ | Medido por `devops` en `60b25d3` (`dind`, sección Operación): build/`--no-cache`, compose `up -d --wait` healthy, salud HTTP, recuperación, usuario no root y 0 secretos; sin cambios posteriores en ficheros de despliegue (`git diff --stat 60b25d3..HEAD -- docker-compose.yml backend/pom.xml backend/Dockerfile backend/.dockerignore .env.example backend/src/main/resources/application.yml` → vacío) | `60b25d3` |
| 13 | Trazabilidad | ❌ | **Revisión `review` (lectura):** `docs/backlog/HIST-014.md` (CA1-CA17) → `docs/design/DESIGN-014.md` (G1 Aprobado 2026-12-24, `b1e530e`) → `docs/adr/ADR-016.md` → código/tests (`8263d50`, `d56c506`, `b45b6bf`; README `60b25d3`) → `docs/reports/REPORT-014.md` (`f4bf155`, `82338ca`) → **PR ausente** (`REV-007`): `git branch -vv` sin upstream, `git branch -r` sin `origin/feature/HIST-014-user-administration`, `gh pr list --state all` sin PR para la rama; sin revisor técnico distinto del autor. Resto de eslabones y referencias completo | `82338ca` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| VAL-014 | Media | SonarQube marca 2 issues nuevos `java:S8786` (MAJOR, RELIABILITY MEDIUM) en `UpdateUserRequest.java:13-14`: `@Pattern(regexp = ".*\\S.*")` tiene backtracking no lineal (patrón ReDoS, acotado aquí por `@Size(max = 120/200)`). La Quality Gate de Sonar queda en `ERROR` por `new_violations=3` (estos 2 + el preexistente `java:S3330` en `SecurityConfiguration.java:101`, fuera del diff); no hay vulnerabilidades críticas ni altas. | Planificar en deuda técnica: sustituir el patrón por `@Pattern(regexp = "\\S.*")`/constraint de no-blanco sin backtracking; no bloquea HIST-014 (impacto limitado por límite de longitud). Revisión `review`: confirma severidad Media y acción planificada con el código leído (`UpdateUserRequest.java:13-15`). |
| REV-007 | Media | **PR sin abrir y sin revisor técnico.** La rama `feature/HIST-014-user-administration` no tiene upstream (`git branch -vv`), no existe en `origin` (`git branch -r`) y `gh pr list --state all` no devuelve PR para HIST-014. Falta el último eslabón del gate 13 (origen → DESIGN → ADR → código → tests → REPORT → **PR**) y no hay revisor técnico distinto del autor (`FRAMEWORK.md` §2 y `git.md`). No afecta a código, configuración ni mediciones. | Acción de dev/persona (el push y la apertura de PR requieren confirmación humana): publicar la rama y abrir la PR enlazando `HIST-014`, `DESIGN-014`, `ADR-016` y `REPORT-014` con el estado de etapas; designar revisor técnico distinto del autor; después repetir `review`. No hay retorno por código. |

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|
| RSK-100 a RSK-108 | Riesgos aceptados en `DESIGN-014:161-171` (autorización provisional, visibilidad de usuarios sin grupo, dependencia de mail, consistencia sin transacción, SMTP síncrono, servidor simulado, limpieza de datos, falta de raíz/administradores) | Media/Baja | Mitigados y verificados: `UserAccessResolver` aislado y probado (`UserAccessResolverTest`), visibilidad por raíz probada (`UsersAdministrationApiIntegrationTest:273-306`), OSV con control 8 avisos y 0 vulnerabilidades, fallo SMTP capturado/logado sin revertir (`UserNotificationFailureIntegrationTest`), servidor `FakeSmtpServer` y limpieza en `@AfterEach`. `review` comprueba por lectura su correspondencia con `UserAccessResolver.java:57-114`, `UserAdministrationService.java:139-169,240-249,282-296` y `SmtpUserNotificationAdapter.java:69-76`. Sin excepciones a aprobar (`EXC-`). | G1 (DESIGN-014) |

Revisión: no hay excepciones `EXC-` que la persona deba aprobar en G2; los riesgos se aceptan como mitigados en el diseño aprobado.

## Desviaciones respecto al DESIGN

Ninguna respecto a decisiones aprobadas en G1: `DESIGN-014` y `ADR-016` no se modificaron tras su aprobación y la implementación corresponde a lo diseñado (`UserAccessResolver`, `UserAdministrationService`, 11 operaciones, códigos de error, configuración SMTP por entorno, pruebas). El único punto observado es la calidad de los dos regex de validación (`VAL-014`, Media, sin cambio funcional). Nota informativa: el commit de diseño `b1e530e` usa `docs: add DESIGN-014` sin cita `(HIST-014)` en el mensaje (misma convención que `f5065a7` de HIST-013); el resto de commits de la rama cumplen `tipo: descripción` y citan `(HIST-014)`.

## Trazabilidad y PR

**Revisión `review` (2026-12-24, HEAD `82338ca`):**

- **Reverificación:** `git diff --stat f4bf155..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` → vacío. El código medido en verify (`f4bf155`) es el de `HEAD` (`82338ca` solo añade la sección de verificación al REPORT). No se repiten mediciones.
- **Origen:** `docs/backlog/HIST-014.md` (CA1-CA17; dependencias HIST-010/011/012/013).
- **Diseño:** `docs/design/DESIGN-014.md` con G1 **Aprobado** (2026-12-24), commit `b1e530e`; sin cambios posteriores al G1.
- **ADR:** `docs/adr/ADR-016.md` (autorización provisional, tope de roles, notificaciones por puerto; Estado Aprobado, G1 2026-12-24).
- **Código:** `8263d50` (dominio, persistencia y notificaciones), `d56c506` (API REST y códigos de error), `b45b6bf` (config SMTP, entorno y pruebas), `60b25d3` (README); verificado en `f4bf155`.
- **Tests:** `UsersAdministrationApiIntegrationTest` (11 endpoints, CA, contrato OpenAPI), `UserAdministrationServiceTest`, `UserAccessResolverTest`, `UserAdministrationControllerTest`, `UserAdministrationDomainModelsTest`, `UserAdministrationResponseMapperTest`, `SmtpUserNotificationAdapterTest`, `UserNotificationIntegrationTest`, `UserNotificationFailureIntegrationTest`, `FakeSmtpServer`, ampliaciones de persistencia y `GoogleAuthenticationServiceTest` (432 pruebas en verde, cobertura nuevo/modificado 98,2 %).
- **Documentación:** `backend/README.md` (`60b25d3`), `docs/api/error-codes.md` (5 códigos nuevos), OpenAPI generado desde anotaciones y verificado en test de contrato; gate 11 ✅ (`f4bf155`).
- **REPORT:** `docs/reports/REPORT-014.md` (operación en `f4bf155`, verificación en `82338ca`, revisión en este commit).
- **Coherencia diseño ↔ código ↔ documentación (lectura):** sin contradicciones. 11 operaciones en `UserAdministrationController.java` (`@RequestMapping("/api/v1/users")`, `GET`, `GET /pending-count`, `GET /{id}`, `PATCH /{id}`, `PUT /{id}/group`, `PUT /{id}/modules/{moduleCode}/role`, `POST /{id}/approve|reject|reopen|disable|enable`); autorización `UserAccessResolver.java:57-114`; reglas de negocio y protecciones `UserAdministrationService.java:70-296`; puerto/adaptador SMTP `SmtpUserNotificationAdapter.java:32-76`; códigos nuevos `ErrorCode.java:23-27` y `docs/api/error-codes.md:40-44`; validación DTOs `jakarta.validation` y `GlobalExceptionHandler.java:63-67`; configuración `application.yml:16-26`, `docker-compose.yml:26-32`, `.env.example:62-77`; README al día. Única observación de calidad: `VAL-014`.
- **PR:** **ausente** (`REV-007`). No hay PR abierta para la rama: `git branch -vv` no muestra upstream para `feature/HIST-014-user-administration`, `git branch -r` no lista `origin/feature/HIST-014-user-administration` y `gh pr list --state all` solo devuelve las PR #1-#5 de HIST-009 a HIST-013 (todas `MERGED`). Sin PR no hay número, autor de PR ni revisor técnico; no existe revisor técnico distinto del autor. El gate 13 queda fallido por este eslabón. Los commits de la rama cumplen `tipo: descripción` y citan `(HIST-014)` salvo el de diseño `b1e530e` (`docs: add DESIGN-014`, informativo, convención previa).
- **Árbol de trabajo:** cambios sin commitear ajenos al origen (`.opencode/agents/*.md` modificados; `backend/.sonar/` y `utils/` sin versionar); no forman parte de la rama ni de esta revisión.

## Operación (solo si aplica)

Gate 12: **✅** en `dind` (`DOCKER_HOST=tcp://dind:2375`), medido sobre el commit `60b25d3`. Sin hallazgos `DEP-` nuevos.

**Versiones y digests de imágenes (sin cambios)**
- `git diff --stat feature/HIST-013-group-management..HEAD -- backend/Dockerfile backend/.dockerignore` → sin salida (sin cambios en Dockerfile ni `.dockerignore`).
- `backend/Dockerfile:9` build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` y `backend/Dockerfile:23` runtime `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`; resueltas con `docker manifest inspect <ref>` (`--verbose` para la de build) → exit 0 (índice y manifiesto amd64).
- `docker-compose.yml:59` `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`; `docker manifest inspect <ref>` → exit 0.
- Ninguna referencia `latest`; todas las imágenes usan etiqueta exacta + digest.

**Build y tamaño**
- `time docker build --progress=quiet -t app-house-backend:hist014 ./backend` → `real 0m9.627s`, Id `sha256:0415abee4df95e83413a2dbddc8a42d24d756915ecb427cbc966623f157deb0b`.
- `docker image inspect --format '{{.Id}} {{.Size}} {{.Config.User}} {{json .Config.Env}}' app-house-backend:hist014` → `sha256:0415abee4df95e83413a2dbddc8a42d24d756915ecb427cbc966623f157deb0b 289488798 10001:10001 ["PATH=/opt/java/openjdk/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin","JAVA_HOME=/opt/java/openjdk","LANG=en_US.UTF-8","LANGUAGE=en_US:en","LC_ALL=en_US.UTF-8","JAVA_VERSION=jdk-21.0.13+9"]`; tamaño `289488798` bytes (289,5 MB / 276,1 MiB).
- Reproducibilidad: `time docker build --progress=quiet --no-cache -t app-house-backend:hist014-repro ./backend` → `real 2m24.330s`, Id `sha256:5b2e46570e60e97e29ab4595e6a174e6bea0cf9a90b9bff6126e538192396f42`, tamaño `289488798` bytes (idéntico). `docker image inspect --format '{{json .RootFS.Layers}}' app-house-backend:hist014` y `...:hist014-repro` → las 5 primeras capas base coinciden; difieren la capa 6 (`RUN apk upgrade --no-cache`, `backend/Dockerfile:27-30`: `27a5617d…` vs `4bb80521…`) y la capa 8 (jar `COPY --from=build /build/target/app-house-backend-*.jar /app/app.jar`, `:35`: `00290b42…` vs `6ec42d47…`) por el estado del repositorio Alpine y las marcas de tiempo de empaquetado de Maven (`pom.xml` sin `outputTimestamp`). Preexistente y decidido en ADR-004 (§Decisión 4, RSK-017): reproducibilidad «por digest registrado», no bit a bit; se registran ambos Ids y no se modifica el Dockerfile.

**Compose, arranque, salud y recuperación**
- `docker compose --env-file /tmp/HIST-014/compose-vars.txt config --quiet` → exit 0 (variables obligatorias aportadas por fichero de prueba `/tmp/HIST-014/compose-vars.txt` con valores ficticios).
- `time docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt up -d --wait` → `real 0m27.544s`; ambos servicios `Healthy`.
- `time docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt up -d --wait --build` → `real 0m28.311s`; `app-house-backend:0.1.0` reconstruida (`sha256:05cb86cb63190bb94f886cc637e3d55077de21060efa5271679bd74323a8ca37`, `289488798` bytes) y ambos servicios `Healthy`.
- `docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt ps` → `hist014-backend-1` `Up (healthy) 0.0.0.0:18082->8080/tcp` (bind de prueba; el defecto de compose es `127.0.0.1:8082`, `docker-compose.yml:13`), `hist014-postgres-1` `Up (healthy)` sin puertos publicados.
- HTTP contra `http://dind:18082` (puertos publicados en `dind`): `curl -sS -o /dev/null -w 'readiness=%{http_code}\n' http://dind:18082/actuator/health/readiness` → `200`; `curl -sS http://dind:18082/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`; `curl -sS -o /dev/null -w 'ping=%{http_code}\n' http://dind:18082/api/v1/ping` → `200`.
- `docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt logs --tail 40 backend` → `Started Application in 12.994 seconds`, `ModuleCatalogVerifier: Module catalog verified: all declared modules exist in database`, `InitialAdminRunner: Initial admin bootstrap completed`; sin stack traces ni credenciales en el log.
- Recuperación: `docker restart hist014-backend-1` seguido de `time docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt up -d --wait` → `real 0m6.179s`, ambos servicios `Healthy`; `curl ... /actuator/health/readiness` → `200`.

**Endurecimiento y estático (fichero:línea)**
- `backend/Dockerfile:29-30` crea usuario/grupo `app` uid/gid 10001 (`/sbin/nologin`); `backend/Dockerfile:37` `USER 10001:10001`. `docker image inspect --format '{{.Config.User}}' app-house-backend:0.1.0` → `10001:10001`; `docker inspect --format '{{.Config.User}}' hist014-backend-1` → `10001:10001`.
- `docker-compose.yml:13` publica `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (solo loopback por defecto); `postgres` (`docker-compose.yml:55-82`) no publica puertos.
- `docker-compose.yml:33-38` healthcheck del backend contra `/actuator/health/readiness`; `docker-compose.yml:9-11` `depends_on` con `postgres.condition: service_healthy`; `docker-compose.yml:66-71` healthcheck de postgres (`pg_isready`); `docker-compose.yml:39` y `:72` `restart: unless-stopped`; `docker-compose.yml:40-48` `mem_limit: 512m`, `pids_limit: 256`, `read_only: true`, `tmpfs /tmp:rw,noexec,nosuid,size=64m`, `cap_drop: ALL`, `security_opt: no-new-privileges:true`; `docker-compose.yml:49-53` y `:75-79` logging `json-file` rotado `10m`/3 ficheros; `docker-compose.yml:64-65` y `:81-82` volumen `postgres-data`.
- `backend/.dockerignore:1-14` excluye `target/`, `.mvn/`, logs, IDE y `:13-14` `.env` y `*.env`.

**Variables SMTP (solo entorno, sin secretos)**
- `docker-compose.yml:26-32` pasa `APP_MAIL_HOST`, `APP_MAIL_PORT`, `APP_MAIL_USERNAME`, `APP_MAIL_PASSWORD`, `APP_MAIL_SMTP_AUTH`, `APP_MAIL_STARTTLS` y `APP_MAIL_FROM` con defaults (`localhost`, `25`, vacíos, `false`, `false`, `no-reply@apphouse.local`).
- `backend/src/main/resources/application.yml:16-26` mapea `spring.mail.*` por entorno con timeouts SMTP fijos de 5000 ms; `:47-48` `management.health.mail.enabled: false` (readiness no depende de un SMTP alcanzable); `:67-68` `app.mail.from`.
- `.env.example:62-77` declara las 7 variables; credenciales SMTP vacías y sin valores reales.
- `docker inspect --format '{{.Config.User}} {{json .Config.Env}}' hist014-backend-1` → `10001:10001` y las 7 variables `APP_MAIL_*` presentes por entorno con valores de prueba no reales (`APP_MAIL_USERNAME=` y `APP_MAIL_PASSWORD=` vacías).

**Secretos (gate 6)**
- `grep -i -E 'password|secret|token|client-id|api_key'` en `docker-compose.yml` (líneas 19, 22, 29, 63: solo `${VAR}`), `.env.example` (líneas 36, 49, 70 vacías; comentarios en 3, 25, 45, 76) y `backend/src/main/resources/application.yml` (líneas 7, 20, 32, 33: solo `${VAR}`). `grep -i -E 'password|secret|token|credential'` en `SmtpUserNotificationAdapter.java`: 0 coincidencias.
- `docker image inspect --format '{{json .Config.Env}}' app-house-backend:0.1.0` → solo `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; `docker history app-house-backend:hist014` no muestra secretos ni comandos fuera del Dockerfile; `backend/.dockerignore:13-14` excluye ficheros de entorno del contexto de build. **0 secretos en código, config e imagen.**

**OSV (gate 7, cierra RSK-102)**
- `mvn -o -B dependency:list -DincludeScope=runtime -DoutputFile=/tmp/HIST-014/deps-runtime.txt` y `mvn -o -B dependency:list -DoutputFile=/tmp/HIST-014/deps-all.txt` (árbol resuelto del commit `60b25d3`).
- `python3 scripts/osv-check.py /tmp/HIST-014/deps-runtime.txt /tmp/HIST-014/deps-all.txt` → `175 coordenadas Maven unicas`; `CONTROL log4j-core:2.14.1 -> 8 avisos` (primera consulta de `POST https://api.osv.dev/v1/querybatch`, control positivo fiable); `VULNERABILIDADES (ids): 0`. `grep` en `/tmp/HIST-014/deps-runtime.txt:65-69` confirma las nuevas coordenadas `org.springframework.boot:spring-boot-starter-mail:4.2.1`, `org.springframework.boot:spring-boot-mail:4.2.1`, `jakarta.mail:jakarta.mail-api:2.1.5` y `org.eclipse.angus:angus-mail:2.0.5`. Sin avisos críticos ni altos.

**Limpieza**
- `docker compose -p hist014 --env-file /tmp/HIST-014/compose-vars.txt down` (sin `-v`); no se ejecutó `prune` ni se borraron volúmenes ajenos.

## Detalle de verificación (solo valores medidos)

Medido en sesión de `verify` sobre la rama `feature/HIST-014-user-administration` en `f4bf155` (código de `8263d50`/`d56c506`/`b45b6bf`), sin modificar código ni tests.

**Compilación, pruebas y cobertura (gates 1-3)**
- `./mvnw -B -ntp -l /tmp/HIST-014/mvn-verify.log verify` en `backend/` → exit 0, `BUILD SUCCESS` (`mvn-verify.log:1062`), 432 pruebas / 0 fallidas / 0 errores / 0 omitidas (`mvn-verify.log:1044`).
- `python3 scripts/jacoco-coverage.py --base 0115c29` sobre `backend/target/site/jacoco/jacoco.csv` (generado en `mvn verify`, `backend/pom.xml:122-173`) → nuevo/modificado 98.2 % (698/711 líneas, nivel clase; umbral 80 % → CUMPLE); global informativa 98.8 % (1782/1803). 6 interfaces/puertos sin datos JaCoCo (`UserAdministrationUseCase`, `UserRepository`, `UserModuleRoleRepository`, `UserNotificationPort` y los 2 Spring Data). Por fichero: `UserAdministrationController` 96.9 % (63/65), `GlobalExceptionHandler` 98.2 % (54/55), `GoogleAuthenticationService` 85.7 % (54/63), `UserAdministrationService` 99.5 % (195/196), resto 100 %. Sonar `new_coverage` 97.2 %.

**Duplicación y calidad (gate 4)**
- `./mvnw -B -ntp -o -l /tmp/HIST-014/mvn-sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.projectKey=app-house-backend -Dsonar.host.url=http://sonarqube:9000 -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml -Dsonar.exclusions=target/**,.sonar/**` → exit 0.
- MCP `sonarqube` sobre `app-house-backend`: `duplicated_lines_density` 0.4 % (32 líneas), `new_duplicated_lines_density` 0.22 % (umbral ≤ 5 %); `coverage` 97.6 %, `new_coverage` 97.2 %; `bugs` 0; `vulnerabilities` 1 (preexistente `java:S3330`, `SecurityConfiguration.java:101`, out of diff, MINOR), `new_vulnerabilities` 1 (el mismo issue preexistente contado por la ventana de new code); `code_smells` 3; `new_violations` 3 (2 `java:S8786` nuevos en `UpdateUserRequest.java:13-14` + `java:S3330`); `security_hotspots` 0. Complejidad 685, cognitiva 309 (informativos).
- Quality Gate `ERROR` únicamente por `new_violations=3`; los 2 issues nuevos son el hallazgo Media `VAL-014` y el tercero es preexistente y ajeno al diff. Duplicación y cobertura nuevas cumplen.

**Secretos (gate 6)**
- `grep` de credenciales en `backend/src` → 0 coincidencias; `application.yml:16-26` solo `${APP_MAIL_*}` con defaults no secretos; `docker-compose.yml:26-32` pasa variables `${VAR:-}`; `.env.example:62-77` con `APP_MAIL_USERNAME=`/`APP_MAIL_PASSWORD=` vacíos; `src/test/resources/application.properties` con credenciales ficticias. Sonar security hotspots 0. `SmtpUserNotificationAdapter.java:73` registra solo tipo, `userId` y clase de excepción.

**Dependencias (gate 7)**
- `./mvnw -B -ntp -o -l /tmp/HIST-014/mvn-deps.log dependency:list -DoutputFile=/tmp/HIST-014/deps-all.txt` → `python3 scripts/osv-check.py /tmp/HIST-014/deps-all.txt`: 175 coordenadas únicas, control `log4j-core:2.14.1` → 8 avisos (consulta fiable), `VULNERABILIDADES (ids): 0`.
- `org.codehaus.mojo:versions-maven-plugin:display-dependency-updates` (`/tmp/HIST-014/mvn-versions.log`) → `No dependencies in Dependencies have newer versions`; actualizaciones solo en `Dependency Management` (BOM de Spring Boot), informativo.

**Seguridad de código (gate 8)**
- Validación de entrada: `UserAdministrationController.java:54` `@Validated`, `:109-113` `@Pattern`/`@Min`/`@Max`, `@Valid` en `:253,314,374,433`; DTOs con `jakarta.validation` (`ApproveUserRequest`, `UpdateUserRequest`, `UpdateUserGroupRequest`, `UpdateUserModuleRoleRequest`); `GlobalExceptionHandler.java:63-67` mapea tipo inválido a 400 `MALFORMED_REQUEST` sin 500.
- Errores centralizados: `GlobalExceptionHandler.java:32` `@RestControllerAdvice` (validación, 401/403, conflicto 105-110 → 409 `OPTIMISTIC_LOCK_CONFLICT`, 500 genérico sin fuga de detalles 118-122); controlador solo traduce excepciones de dominio (`UserAdministrationController.java:628-651`).
- Autorización y alcance: `SecurityConfiguration.java:93-102` toda petición autenticada y CSRF de cookie; `UserAccessResolver.java:57-114` resuelve rol `users`, subárbol y alcance sobre raíz para usuarios sin grupo; 404 para grupos/usuarios fuera de alcance; tope de roles y protecciones (`UserAdministrationService.java:139-169,236-249`).
- Sin lógica de negocio ni SQL en controlador; persistencia con consultas JPA/nativas parametrizadas (`UserSpringDataRepository.java:27-64`, `UserModuleRoleSpringDataRepository.java:18-65`); sin datos sensibles en respuestas (`UserResponse`/`UserDetailResponse` sin credenciales) ni en logs.

**Criterios de aceptación (gate 5)**

| CA | Resultado | Evidencia |
|---|---|---|
| 1 | ✅ | `mvn verify` exit 0, `BUILD SUCCESS`, 432 pruebas / 0 fallidas (`mvn-verify.log:1044,1062`) |
| 2 | ✅ | 11 operaciones bajo `/api/v1/users` (`UserAdministrationController.java:107,154,195,247-250,308-311,367-370,427-430,479,525,572,618`); pruebas `UsersAdministrationApiIntegrationTest.java:189-821` |
| 3 | ✅ | `UserAdministrationService.java:262-280` devuelve todos los módulos activos ordenados con rol o `NO_ACCESS` (todos `NO_ACCESS` para `PENDING`/`REJECTED`), sin exigir rol en `modules`; prueba `:309-345` y unitarias `UserAdministrationServiceTest.java:164,184` |
| 4 | ✅ | `UserAccessResolver.java:80-85,111-114` (`groupId == null` → requiere alcance sobre raíz); pruebas `UsersAdministrationApiIntegrationTest.java:227-238,273-306,432-437` |
| 5 | ✅ | `UserAdministrationService.java:94-99` + `UserAdministrationController.java:154-162`; pruebas `UsersAdministrationApiIntegrationTest.java:273-285` (`{"count": n}`) |
| 6 | ✅ | `ApproveUserRequest.java` (`groupId @NotNull`, mapa opcional), `UserAdministrationService.java:173-214`; pruebas `UsersAdministrationApiIntegrationTest.java:585-663` (con/sin mapa, `NO_ACCESS` ignorado, falta de grupo → 400 `fieldErrors groupId REQUIRED` en `:612-616`); unitarias `UserAdministrationServiceTest.java:408-505` |
| 7 | ✅ | Transiciones en `User.java:106-208`; `UserAdministrationService.java:216-260` (reject/reopen limpian grupo, `approvedAt` y roles); pruebas `UsersAdministrationApiIntegrationTest.java:666-741` (409 `INVALID_STATE_TRANSITION`, reapertura sin roles en `:688`) |
| 8 | ✅ | `UserAccessResolver.java:57-87`; pruebas `UsersAdministrationApiIntegrationTest.java:240-266,329-344,425-437,459-465,570-575,644-649` (grupo fuera de subárbol → 404) |
| 9 | ✅ | `UserAdministrationService.java:139-148` y `:193-197`; pruebas `UsersAdministrationApiIntegrationTest.java:524-546,618-625` y `UserAdministrationServiceTest.java:342-405` (403 `ROLE_EXCEEDS_OWN` en ambos sentidos) |
| 10 | ✅ | `UserAdministrationService.java:150-162,240-249`; unitarias `UserAdministrationServiceTest.java:381-405,616-653` y controlador `UserAdministrationControllerTest.java:99-100`; integración `UsersAdministrationApiIntegrationTest.java:540-546,726-730` (`SELF_DISABLE_FORBIDDEN`, `SELF_ROLE_REDUCTION_FORBIDDEN`, mapeo `LAST_ADMIN_PROTECTED`) |
| 11 | ✅ | Sin caché de autorización en sesión; prueba de siguiente petición del afectado `UsersAdministrationApiIntegrationTest.java:743-791` (`/api/v1/auth/me`, `/api/v1/me/modules`, cambio de grupo/rol y deshabilitación) |
| 12 | ✅ | `SmtpUserNotificationAdapter.java:32-76` + `UserNotificationPort`; disparadores `UserAdministrationService.java:208-212,231,282-296` y `GoogleAuthenticationService.java:102-133`; pruebas con `FakeSmtpServer` `UserNotificationIntegrationTest.java:108-170` (bienvenida, aviso por alta `PENDING` y reapertura) y fallo SMTP no revertido con log `UserNotificationFailureIntegrationTest.java:87-121` |
| 13 | ✅ | `GlobalExceptionHandler.java:105-110` (409 `OPTIMISTIC_LOCK_CONFLICT`); pruebas `UsersAdministrationApiIntegrationTest.java:369-375,451-457` y unitarias `UserAdministrationServiceTest.java:261-272` |
| 14 | ✅ | `FakeSmtpServer.java` (servidor SMTP simulado local, puerto dinámico) usado en `UserNotificationIntegrationTest` y `UserNotificationFailureIntegrationTest`; matriz de pruebas de aprobación, rechazo, reapertura, transiciones inválidas, alcance, tope, protecciones propias y último admin, contador, conflicto de versión y fallo de correo |
| 15 | ✅ | OpenAPI generado desde anotaciones (`UserAdministrationController.java` `@Operation`/`@ApiResponse`/`@SecurityRequirement`), contrato verificado en `UsersAdministrationApiIntegrationTest.java:823-925` (11 rutas, respuestas y esquemas); 5 códigos nuevos en `docs/api/error-codes.md:40-44`; `ErrorCodesCatalogTest` en verde |
| 16 | ✅ | CSV JaCoCo generado en `mvn verify` (`backend/pom.xml:122-173`); cobertura nuevo/modificado 98.2 % (698/711) / Sonar `new_coverage` 97.2 % ≥ 80 % |
| 17 | ✅ | SMTP solo por variables de entorno (`application.yml:16-26`, `docker-compose.yml:26-32`, `.env.example:62-77`); `grep` sin secretos; OSV 0 vulnerabilidades |

**Comandos ejecutados (resumen):** `mvnw verify` (log `mvn-verify.log`), `jacoco-coverage.py --base 0115c29`, `sonar:sonar` (`mvn-sonar.log`) + MCP `sonarqube` (`get_component_measures`, `get_project_quality_gate_status`, `search_sonar_issues_in_projects`, `search_security_hotspots`), `mvn dependency:list` + `osv-check.py`, `versions:display-dependency-updates`, greps de secretos/logs, lectura de código y tests, `next-finding-id.py`.

## Historial

- it.1 (2026-12-24): operación medida en `dind` sin hallazgos; gate 12 ✅; build/compose arrancan healthy, recuperación verificada, OSV con control 8 avisos y 0 vulnerabilidades, 0 secretos, usuario no root 10001.
- it.2 (2026-12-24): verify OK; gates 1-8 y 11 cumplidos en `f4bf155` (432 tests, cobertura nuevo 98.2 % / Sonar 97.2 %, duplicación 0.22 % nuevo / 0.4 % global, 0 secretos, OSV 0 vulnerabilidades con control 8 avisos, 17/17 CA); VAL-014 Media (2 `java:S8786` nuevos en regex de `UpdateUserRequest.java:13-14`; Quality Gate ERROR también por preexistente `java:S3330` fuera del diff). Sin bloqueantes.
- it.3 (2026-12-24): revisión (`review`) en HEAD `82338ca`: reverificación vacía (`f4bf155..HEAD` en `backend/src`, `backend/pom.xml`, `frontend/src`, `frontend/package.json`); coherencia origen → DESIGN-014 → ADR-016 → código → tests → REPORT/documentación verificada por lectura sin contradicciones; gates 1-8, 11 y 12 ✅; gate 13 ❌ por PR ausente (`REV-007`, Media: rama sin publicar y sin revisor técnico distinto del autor). Se conserva `VAL-014` (Media, acción planificada). Sin Crítico/Alto y sin excepciones `EXC-`. **Recomendación G2: Rechazado → vuelve a dev/acción de persona** (publicar rama y abrir PR con confirmación); abierta la PR y asignado revisor, el resto sostiene Aprobado con observaciones. Ficha G2 completada; Decisión final pendiente de la persona. El script `scripts/next-finding-id.py` no pudo ejecutarse (`Permission denied: shell`); `REV-007` se asignó por búsqueda del máximo `REV-` en `docs/reports` (`REV-006`).
