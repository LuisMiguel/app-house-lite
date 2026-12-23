# SECURITY-003

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | SECURITY-003 |
| Loop | Feature |
| Elemento de origen | HIST-003 — Actualización de springdoc y resolución de hotspot heredado en `ApiErrorController` (`docs/backlog/HIST-003.md`) |
| Pull Request / rama | PR #7 — https://github.com/LuisMiguel/app-house/pull/7 (`feature/HIST-003-springdoc-hotspot` → `master`); rama actual `feature/HIST-003-springdoc-hotspot` |
| Commit revisado | `d788a0cd3662fd6cbd759c3df420f5b4c028afa8` (`d788a0c Evidencia aportada E0-HIST-003.md (HIST-003)`); artefactos de código, configuración y dependencias idénticos a `8d39fddc511e7b0bb3e86315e8d03c756a9c0471` (commit declarado en E0) |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-15 |

Entradas: DESIGN-003 (iteración 2, aprobada el 2026-12-15), ADR-005 (Aprobado), VALIDATION-003
(iteración 1, Aprobada) y la evidencia aportada por la persona `docs/evidence/E0-HIST-003.md`.
Alcance evaluado: `backend/pom.xml` (`springdoc.version`), `ApiErrorController` (mapeo explícito de
los siete verbos + Javadoc) y `ApiErrorControllerTest` (+2 pruebas), más el contrato de referencia
`docs/api/openapi.json` y la imagen reconstruida que acredita E0. `frontend/` solo contiene `.gitkeep`.

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Security |
|---|---|---|---|
| 1 | 2026-12-15 | Primera revisión de seguridad de HIST-003, tras VALIDATION-003 iteración 1 (Aprobada) | **Aprobado**: 101 artefactos del árbol resuelto sin avisos en OSV (control positivo con 8 avisos); imagen final sin issues según E0 (aportado por la persona); sin secretos; hotspot `java:S3752` en `REVIEWED`/`SAFE` y Quality Gate `OK`; un hallazgo Bajo no bloqueante (SEC-001) |

## Comprobación de la evidencia aportada por la persona (E0-HIST-003)

No existe `docs/evidence/E1-HIST-003.md` y no es necesario: DESIGN-003 §7 lo declara condicional a
que Security no pueda consultar SonarQube, y en esta revisión la API de `sonarqube:9000` respondió
`200` con `SONAR_TOKEN` del entorno. `docs/evidence/E0-HIST-003.md` es **aportado por la persona**
(regla 12 de `AGENTS.md`) y está versionado en `d788a0c`.

| Comprobación | Comando / lectura | Resultado |
|---|---|---|
| Commit declarado en E0 | E0 `git rev-parse HEAD` (`docs/evidence/E0-HIST-003.md:41-42`) | `8d39fddc511e7b0bb3e86315e8d03c756a9c0471` |
| Commit actual revisado | `git rev-parse HEAD` | `d788a0cd3662fd6cbd759c3df420f5b4c028afa8` |
| Artefactos evaluados sin cambios desde E0 | `git diff --stat 8d39fdd..HEAD -- backend/pom.xml backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java docs/api/openapi.json` | **vacío** (la evidencia es válida para los artefactos evaluados) |
| Diferencia total E0 → HEAD | `git diff --name-status 8d39fdd..HEAD` | Solo `M docs/adr/ADR-005.md`, `M docs/design/DESIGN-003.md`, `A docs/evidence/E0-HIST-003.md`, `A docs/reports/VALIDATION-003.md` (ningún artefacto de código, configuración o dependencias) |
| Evidencia versionada | `git ls-files docs/evidence` | Incluye `docs/evidence/E0-HIST-003.md`; árbol de trabajo solo con `M docs/backlog/HIST-007.md` (ajeno, ya registrado como VAL-004/RSK-034) |
| Imagen final en OSV | E0 `osv-scanner scan image app-house-backend:0.1.0` (`docs/evidence/E0-HIST-003.md:4908-4925`) | `No issues found` (aportado por la persona) |
| Dependencia empaquetada | E0 `unzip -l /app/app.jar \| grep -i springdoc` (`docs/evidence/E0-HIST-003.md:4893-4896`) | `springdoc-openapi-starter-webmvc-ui-3.3.0.jar`, `-api-3.3.0.jar` y `-common-3.3.0.jar` (aportado por la persona) |
| Contrato de error en ejecución real | E0 `GET /api/v1/inexistente` → `404` con `{"code":"NOT_FOUND",...}`; `POST /api/v1/ping` → `405` con `{"code":"METHOD_NOT_ALLOWED",...}` (`docs/evidence/E0-HIST-003.md:4881-4887`) | Sin traza ni datos internos en el cuerpo (aportado por la persona) |
| Estado de la imagen | E0 `docker compose ps` → `Up 11 seconds (healthy)` (`docs/evidence/E0-HIST-003.md:4853`) | Correcto (aportado por la persona). El cuerpo de readiness se volcó como códigos de byte (`docs/evidence/E0-HIST-003.md:4864-4878`), igual que en VAL-002; no afecta a criterios de seguridad |

No se estima ni completa ningún dato de E0: los valores de esta tabla se citan literalmente.

## Resumen

Revisión de seguridad de HIST-003 sobre el commit actual `d788a0c`, cuyos artefactos de código,
configuración y dependencias son idénticos a los del commit `8d39fdd` sobre el que se ejecutó E0.
**Resultado: Aprobado.** No hay vulnerabilidades críticas ni altas, ni secretos hardcodeados, ni
credenciales expuestas, ni datos sensibles en logs.

- Se re-ejecutó OSV sobre el **árbol resuelto completo** (`mvn -B dependency:tree`, 101 artefactos
  únicos, incluidas transitivas y de test): **0 avisos**. La consulta de control
  `org.apache.logging.log4j:log4j-core 2.14.1` devolvió **8 avisos**, y la consulta directa de
  `org.springdoc:springdoc-openapi-starter-webmvc-ui 3.3.0` devolvió `{}`. La imagen final
  reconstruida no presenta issues según E0 (`No issues found`, aportado por la persona).
- La dependencia directa está actualizada (`springdoc` `3.3.0`; `versions:display-dependency-updates`
  no propone versiones nuevas en «Dependencies»). Quedan parches sugeridos para artefactos gestionados
  por el BOM del padre Spring Boot 4.2.0, sin vulnerabilidad conocida y fuera del alcance de
  HIST-003: se registran como **SEC-001 (Baja)**.
- El security hotspot `java:S3752` está en `ApiErrorController.java:38` en estado `REVIEWED` /
  resolución `SAFE` con justificación versionada (ADR-005, DESIGN-003 §2 y Javadoc), el Quality Gate
  de SonarQube está `OK` (`new_security_hotspots_reviewed = 100.0`) y no hay issues ni
  vulnerabilidades reportadas.
- La autenticación y autorización de usuarios están **excluidas por diseño** (DESIGN-003 «Alcance >
  Excluido», línea 97; `docs/backlog/HIST-003.md:11`) y se registran como riesgo aceptado citando el
  DESIGN, no como hallazgo.

### Estado de hallazgos heredados que esta historia resuelve

| Hallazgo previo | Origen | Estado tras esta revisión |
|---|---|---|
| SEC-001 (Media): `springdoc-openapi-starter-webmvc-ui` `3.2.1 -> 3.3.0` | SECURITY-002 | **Cerrado**: `backend/pom.xml:23` declara `3.3.0`; `mvn -B dependency:tree` resuelve `springdoc-openapi-starter-webmvc-ui/api/common:3.3.0`; OSV del árbol completo 0 avisos y consulta directa `3.3.0` → `{}` (control positivo 8 avisos); E0 acredita el jar 3.3.0 empaquetado y `No issues found` en la imagen |
| SEC-004 (Baja, heredado): hotspot `java:S3752` en `ApiErrorController` | SECURITY-002 (y SEC-009 de SECURITY-001) | **Cerrado**: `/api/hotspots/search` devuelve el hotspot `AaJ5ViK1nsZ_u5pO2il3` en `ApiErrorController.java:38` con `status: REVIEWED`, `resolution: SAFE`; Quality Gate `OK` y `new_security_hotspots_reviewed = 100.0`; justificación en `ApiErrorController.java:28-34`, ADR-005 y DESIGN-003 |
| SEC-003 (Baja): `backend/.dockerignore` no excluye `.env` | SECURITY-002 | No es objeto de HIST-003 (`backend/.dockerignore` no cambia en `master..HEAD`) y sigue abierto en SECURITY-002; no se renumera aquí |

## Revisión realizada

### Autenticación

No aplica y queda registrado como **riesgo aceptado** citando el diseño: DESIGN-003 «Alcance >
Excluido» excluye «Seguridad de usuarios, base de datos, Redis, CI/CD y despliegue a entornos
reales» (`docs/design/DESIGN-003.md:97`), y HIST-003 excluye «introducción de seguridad de usuarios o
base de datos» (`docs/backlog/HIST-003.md:11`). `backend/pom.xml` no incorpora
`spring-boot-starter-security` (dependencias en `backend/pom.xml:28-63`). El cambio revisado no
añade ni modifica autenticación: solo actualiza `springdoc` y explicita los verbos del mapeo de
`/error`.

### Autorización

No existe control de autorización de usuarios por la misma exclusión de diseño
(`docs/design/DESIGN-003.md:97`, `docs/backlog/HIST-003.md:11`): es un esqueleto sin endpoints de
negocio con autorización. Respecto al mapeo de `/error`, la admisión de verbos no seguros está
justificada en `ApiErrorController.java:28-34` y en ADR-005 (el despacho de error conserva el método
original y el contrato publicado exige las siete operaciones); el hotspot `java:S3752` queda
`REVIEWED`/`SAFE` (evidencia de SonarQube más abajo). No hay hallazgo.

### Gestión de secretos

Búsquedas ejecutadas en la raíz (excluyendo `.git`, `target`, `node_modules`):

```bash
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9]{20,}' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (exit 1)
grep -rInE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules --exclude-dir=docs --exclude='*.md' .
# -> sin coincidencias (exit 1)
git ls-files | grep -E '(^|/)\.env$|secret|credential'
# -> sin salida (exit 1; ningún .env ni fichero de credenciales versionado)
grep -InE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  backend/pom.xml backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java \
  backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java docs/api/openapi.json
# -> sin coincidencias (exit 1)
```

El cambio no introduce credenciales: `backend/pom.xml` solo cambia la propiedad `springdoc.version`
(`backend/pom.xml:23`) y el controlador añade la anotación y el Javadoc. `.env.example` solo contiene
configuración no secreta (`APP_BIND_ADDR`, `APP_HOST_PORT`, `APP_IMAGE_TAG`, `JAVA_TOOL_OPTIONS`);
`docker-compose.yml` no define secretos (solo `SERVER_PORT` y `JAVA_TOOL_OPTIONS`). E0 (aportado por
la persona) no muestra secretos en la configuración efectiva.

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos |
| Configuración y despliegue | Sin hallazgos |

### Dependencias

| Tipo | Herramienta y comando | Resultado |
|------|-----------------------|-----------|
| Vulnerables | `mvn -B dependency:tree` + OSV.dev `POST /v1/querybatch` sobre los **101 artefactos únicos** del árbol resuelto (incluye transitivas y de test; `backend/target`/jar no se usan como fuente de la lista) | **0 artefactos con avisos**. Control positivo `org.apache.logging.log4j:log4j-core:2.14.1` → **8 avisos** (`GHSA-jfh8-c2jp-5v3q`/CVE-2021-44228 entre ellos); consulta directa `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.3.0` → `{}` (0 avisos) |
| Vulnerables (imagen final) | `osv-scanner scan image app-house-backend:0.1.0`, **aportado por la persona** en `docs/evidence/E0-HIST-003.md:4908-4925` | `No issues found` (imagen `sha256:73b371b9…8e3f95`, construida sobre el commit `8d39fdd`, artefactos evaluados idénticos a `HEAD`) |
| Desactualizadas (sin vulnerabilidad conocida: severidad Media o Baja) | `mvn -B versions:display-dependency-updates` (en `backend/`, 2026-12-15) | «No dependencies in Dependencies have newer versions.» En «Dependency Management» (BOM del padre Spring Boot 4.2.0) sí hay parches posteriores no vulnerables, p. ej. `ch.qos.logback:logback-classic 1.6.6 -> 1.6.8`, `logback-core 1.6.6 -> 1.6.8`, `jackson-core/databind 2.21.8 -> 2.23.1` → **SEC-001 (Baja)** |

Detalle de la comprobación:

- `mvn -B dependency:tree` en `backend/` terminó con `BUILD SUCCESS` y árbol de 102 líneas; de ahí
  salen **101 artefactos únicos** (`groupId:artifactId:version`, incluidas transitivas y de test).
  `springdoc-openapi-starter-webmvc-ui`, `-webmvc-api` y `-common` resuelven exactamente en
  **`3.3.0`**.
- La consulta de control se ejecutó antes de interpretar los resultados; un `{}` sin control no se
  habría dado por bueno. OSV confirmó 8 avisos para `log4j-core 2.14.1` y 0 para los 101
  artefactos del árbol.
- No se ejecutó OWASP Dependency-Check: OSV.dev sobre el árbol resuelto es la alternativa aceptada
  y la misma herramienta usada en SECURITY-002 (101 artefactos); la evidencia de la imagen final en
  OSV la aporta la persona en E0.
- Frontend: `frontend/` solo contiene `.gitkeep`; no hay `package.json` ni dependencias npm que
  auditar.
- Actualizar el BOM del padre o los parches que gestiona queda excluido por DESIGN-003 («Alcance >
  Excluido», línea 94-95, actualización del BOM fuera de esta historia) y se registra como SEC-001.

### Validaciones de entrada

El cambio no añade endpoints que consuman entrada de usuario: `ApiErrorController.handleError`
solo lee atributos del contenedor (`RequestDispatcher.ERROR_STATUS_CODE` y
`ERROR_REQUEST_URI`, `ApiErrorController.java:47-54,56-90`) y `PingController` no recibe parámetros
(`PingController.java:31-35`). `backend/pom.xml:33-36` declara
`spring-boot-starter-validation` y `GlobalExceptionHandler` trata
`MethodArgumentNotValidException` (`GlobalExceptionHandler.java:45-52`) y
`ConstraintViolationException` (`GlobalExceptionHandler.java:54-63`). No hay puntos de entrada con
cuerpo o parámetros que exijan `@Valid` en el alcance de esta historia (`grep -rn` de `@Valid`/
`@Validated` en `backend/src/main/java` sin coincidencias). Sin hallazgos.

### Exposición de datos y logs

- **Logs.** El único registro en código de producción es
  `GlobalExceptionHandler.java:92`: `log.error("Unhandled exception processing {}",
  request.getRequestURI(), ex)`. Registra la URI de la petición y la traza de la excepción en el log,
  no cabeceras, cuerpo, credenciales ni datos de usuario; la traza no se incluye en la respuesta
  (`GlobalExceptionHandler.java:90-94`). El cambio de HIST-003 no añade logs.
- **Respuestas de error.** `ErrorResponse` expone solo `code`, `message`, `details`, `timestamp` y
  `path` (`ErrorResponse.java:9-14`); `ErrorDetail` solo `field` y `message`
  (`ErrorDetail.java:6`). Hay prueba que verifica que un detalle sensible en `ERROR_MESSAGE` no se
  filtra (`ApiErrorControllerTest.java:29-39`). E0 acredita que 404 y 405 devuelven `ErrorResponse`
  sin traza (`docs/evidence/E0-HIST-003.md:4881-4887`, aportado por la persona).
- **Superficie expuesta.** Actuator expone solo `health,info` (`application.yml:8-16`); la
  documentación OpenAPI (`/v3/api-docs`) y Swagger UI están deshabilitados por defecto
  (`application.yml:18-23`) y solo se habilitan en el perfil `local` (`application-local.yml:1-5`),
  que no se activa en `docker-compose.yml`. Sin datos sensibles ni exposición añadida por este
  cambio.

### Gestión centralizada de errores

| Capa | Resultado |
|------|-----------|
| Backend (`@RestControllerAdvice`) | **Correcto**: `GlobalExceptionHandler` está anotado con `@RestControllerAdvice` (`GlobalExceptionHandler.java:26-27`) y cubre 400 (`MethodArgumentNotValidException`, `ConstraintViolationException`, `HttpMessageNotReadableException`, líneas 45-69), 404 (`NoResourceFoundException`, líneas 71-75), 405 (`HttpRequestMethodNotSupportedException`, líneas 77-81), 415 (`HttpMediaTypeNotSupportedException`, líneas 83-88) y 500 (`Exception`, líneas 90-94). `ApiErrorController` atiende el despacho de error del contenedor (`/error`, `ApiErrorController.java:20,36-54`) con los siete verbos explícitos y `ErrorResponse`, sin Whitelabel ni traza. `ApiErrorControllerTest` cubre 500, 404, 405, 400 y 415 (5 pruebas, `ApiErrorControllerTest.java:28-83`) |
| Frontend (HTTP Interceptor y ErrorHandler) | **No aplica**: `frontend/` solo contiene `.gitkeep` (sin código Angular); DESIGN-003 excluye frontend. No hay interceptor ni manejador que revisar |

### Hotspot y Quality Gate de SonarQube

Consultado en esta iteración contra `http://sonarqube:9000` con `SONAR_TOKEN` del entorno (sin
imprimir su valor):

| Comprobación | Comando / endpoint | Resultado real |
|---|---|---|
| Estado del servidor | `GET /api/system/status` | HTTP `200` |
| Quality Gate | `GET /api/qualitygates/project_status?projectKey=app-house-backend` | `status: OK`; `new_security_rating = 1`; `new_security_hotspots_reviewed = 100.0` (umbral 100); `new_coverage = 98.2`; `new_duplicated_lines_density = 0.0` |
| Vulnerabilidades | `GET /api/issues/search?componentKeys=app-house-backend&types=VULNERABILITY` | `total: 0` |
| Issues (cualquier tipo) | `GET /api/issues/search?componentKeys=app-house-backend` | `total: 0` |
| Hotspot `java:S3752` | `GET /api/hotspots/search?projectKey=app-house-backend` y `/api/hotspots/show?hotspot=AaJ5ViK1nsZ_u5pO2il3` | 1 hotspot, `ApiErrorController.java:38`, `vulnerabilityProbability: HIGH`, `status: REVIEWED`, `resolution: SAFE`, categoría `csrf`; ya no existe el hotspot anterior de la línea 27 |
| Medidas | `GET /api/measures/component?component=app-house-backend&metricKeys=security_hotspots_reviewed,vulnerabilities,...` | `security_hotspots_reviewed = 100.0`, `vulnerabilities = 0` |

El cierre «Safe» del hotspot está justificado por escrito en `ApiErrorController.java:28-34`, ADR-005
y DESIGN-003 §2, conforme a la vía que admite el CA4 de HIST-003. No es una vulnerabilidad reportada
por SonarQube (0 issues).

## Vulnerabilidades

| ID | Severidad | Descripción | Acción | Estado |
|----|----|----|----|----|
| SEC-001 | Baja | Dependencias **desactualizadas sin vulnerabilidad conocida** gestionadas por el BOM del padre `spring-boot-starter-parent 4.2.0`: `mvn -B versions:display-dependency-updates` informa «No dependencies in Dependencies have newer versions», pero en «Dependency Management» propone parches posteriores (`ch.qos.logback:logback-classic 1.6.6 -> 1.6.8`, `logback-core 1.6.6 -> 1.6.8`, `jackson-core`/`jackson-databind 2.21.8 -> 2.23.1`, entre otros). OSV sobre los 101 artefactos del árbol resuelto: 0 avisos. La dependencia directa del cambio (`springdoc-openapi-starter-webmvc-ui`) ya está en `3.3.0` y sin actualizaciones propuestas. El diseño excluye actualizar el BOM en esta historia (`DESIGN-003.md:94-95`) | Actualizar Spring Boot/BOM en un cambio aparte, cuando corresponda | Abierto |

No hay vulnerabilidades Críticas, Altas ni Medias abiertas en el alcance revisado. Los hallazgos
previos SEC-001 y SEC-004 de SECURITY-002 (heredados y asignados a HIST-003) quedan cerrados según la
tabla de hallazgos heredados.

## Hallazgos

| Severidad | Cantidad |
|------------|------------|
| Críticos | 0 |
| Altos | 0 |
| Medios | 0 |
| Bajos | 1 (SEC-001) |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen los Quality Gates de `security.md` y `governance.md`. No hay
vulnerabilidades críticas (OSV: 0 avisos en los 101 artefactos del árbol resuelto, con control
positivo de 8 avisos; `No issues found` en la imagen final según E0 aportado por la persona;
SonarQube: 0 vulnerabilidades y Quality Gate `OK`), no hay secretos hardcodeados ni credenciales
expuestas, y no hay datos sensibles en logs. El único hallazgo (SEC-001, Baja, dependencias del BOM
desactualizadas sin vulnerabilidad conocida) se registra y se evalúa en Review; no bloquea. La
autenticación y autorización de usuarios están excluidas por diseño (DESIGN-003 línea 97), registrado
como riesgo aceptado.

## Plan de remediación

- **SEC-001 (Baja):** planificar en un cambio aparte la actualización del padre Spring Boot/BOM (o de
  los parches que gestiona) cuando exista una historia que lo cubra; no pertenece al alcance de
  HIST-003 y no hay vulnerabilidad conocida que lo haga urgente.
- **Hallazgo heredado SEC-003 de SECURITY-002 (`backend/.dockerignore` sin `.env`):** sigue abierto
  en SECURITY-002 y no afecta a este cambio (`backend/.dockerignore` no cambia); se recomienda
  abordarlo en su propio elemento de origen.
- **Sin acciones bloqueantes para HIST-003.** Security no devuelve el Loop a ningún Harness.
