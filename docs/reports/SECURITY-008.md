# SECURITY-008

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | SECURITY-008 |
| Loop | Feature |
| Elemento de origen | HIST-008 — Actualización del BOM padre de Spring Boot (`docs/backlog/HIST-008.md`) |
| DESIGN | DESIGN-008 |
| Pull Request / rama | PR #12 (`feature/hist-008-spring-boot-bom-update` → `master`) |
| Commit revisado | `4ec825d7584af4c908bac12ed634253b5cf9b2b8` (`4ec825d docs: evidences E0-HIST-008.md added`) |
| Iteración | 1 |
| Fecha | 2026-12-18 |

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Security |
|---|---|---|---|
| 1 | 2026-12-18 | Primera ejecución de Security para HIST-008 tras `VALIDATION-008` (iteración 1, Aprobado). Revisión del HEAD `4ec825d` (implementación `3e4ab1e`, sincronizaciones documentales y evidencia E0 aportada por la persona) | **Aprobado**: sin vulnerabilidades críticas, secretos hardcodeados, credenciales expuestas ni datos sensibles en logs; 101 artefactos Maven sin avisos OSV (control positivo con 8 avisos); padre `4.2.1` última 4.2.x y sin dependencias directas desactualizadas; **SEC-002 cerrado** (CA7); nuevo hallazgo Baja SEC-001 (delta residual de «Dependency Management») y SEC-003 (Baja, cabecera de E0) no bloqueantes |

## Entradas y alcance

- `docs/design/DESIGN-008.md` (iteración 1, aprobada 2026-12-17 por la persona responsable; incluye la sincronización «Versión determinada» 2026-12-18, línea 321-341, y la adenda no sustantiva `VAL-001`, línea 460-480), `docs/adr/ADR-009.md`.
- `docs/reports/VALIDATION-008.md` (iteración 1, **Aprobado**, medida sobre `c0a3565`): Entry Criteria de Security satisfechos (`docs/framework/harness/security.md:23-29`). Entre `c0a3565` y HEAD solo cambian documentos (`docs/design/DESIGN-008.md` adenda de 22 líneas, `docs/reports/VALIDATION-008.md` y `docs/evidence/E0-HIST-008.md`); `git diff --stat c0a3565..HEAD -- backend/src backend/pom.xml frontend docs/api backend/Dockerfile backend/.dockerignore docker-compose.yml` está vacío, no hay cambio de código/configuración y no procede Re-validación por código.
- Alcance evaluado: `git diff --stat master..HEAD` devuelve 6 ficheros (`backend/pom.xml` 1 línea, `backend/README.md` 1 línea, `docs/adr/ADR-009.md`, `docs/design/DESIGN-008.md`, `docs/reports/VALIDATION-008.md`, `docs/evidence/E0-HIST-008.md`). `git diff --stat master..HEAD -- backend/src backend/src/test frontend docs/api` vacío. Único untracked ajeno al commit: `scripts/generate-e0-hist-008-evidence.ps1` (`git status --porcelain` → `?? scripts/`), no incluido en la rama ni en este informe.

### Evidencia aportada por la persona

- **E0 (`docs/evidence/E0-HIST-008.md`)** existe, aportada por la persona (commit `4ec825d`). Declara fecha `2026-12-18T10:18:44+01:00`, autor `lld16f` y **commit `690d5a2c404a9e0fdbf5aac14976730c9cbb33ca`** (línea 4). Comprobación de vigencia sobre los artefactos evaluados: `git diff --stat 690d5a2..HEAD -- backend/pom.xml backend/README.md docs/design/DESIGN-008.md docs/adr/ADR-009.md` está **vacío** (el único cambio entre `690d5a2` y HEAD es la incorporación de la propia evidencia en `4ec825d`); por tanto la evidencia es válida para esos artefactos. Salida cruda citada sin estimar: `docker build` exit 0 con la etapa `mvn -B -DskipTests package` en `CACHED`; `docker compose up -d --build` exit 0; `docker compose ps` con el contenedor `Up ... (health: starting)`; `curl.exe .../actuator/health` exit 52 con cuerpo vacío; `docker compose logs --tail 50 backend` muestra `Spring Boot :: (v4.2.1)` (línea 217); `docker image ls` lista `app-house-backend:hist008`; `docker compose down` exit 0. Se registran dos inconsistencias de la cabecera/evidencia en SEC-003 (Baja): la línea 6 dice «Versión del padre aplicada: 1.0.0», contradicha por la salida cruda del log (`Spring Boot v4.2.1`), y la comprobación de health no obtuvo respuesta (exit 52, contenedor en `health: starting`), por lo que E0 no acredita el health check. No se estima ningún dato de imagen distinto de lo mostrado.
- **E1 (`docs/evidence/E1-HIST-008.md`)** no existe (`ls docs/evidence/` → `E0-HIST-002.md`, `E0-HIST-003.md`, `E0-HIST-004.md`, `E0-HIST-008.md`, `E1-HIST-002.md`). Es evidencia opcional según `DESIGN-008.md:85-86,343-345`; no hay commit E1 que contrastar ni salida de build/versión que citar de E1.

### Hallazgos abiertos de iteraciones anteriores

No hay iteraciones anteriores de `SECURITY-008`. El hallazgo heredado que corresponde a HIST-008 es **SEC-002 de `SECURITY-007`** (Baja, dependencias gestionadas por el BOM con versiones posteriores sin vulnerabilidad conocida; asignado a esta historia en `DESIGN-008.md:10,81-82,215-227` y `SECURITY-007.md:176`): se comprueba y **cierra** en esta iteración (ver tabla de cierre y CA7). El otro hallazgo abierto de `SECURITY-007`, SEC-001 (Baja, `distributionSha256Sum` del wrapper), no pertenece a HIST-008 (`backend/.mvn/wrapper/maven-wrapper.properties` no cambia en la rama: no aparece en `git diff --name-only master..HEAD`); sigue abierto en `SECURITY-007`, no se renumera aquí.

## Resumen

Revisión de seguridad de HIST-008 sobre `4ec825d` (rama `feature/hist-008-spring-boot-bom-update`, PR #12). El cambio funcional es una línea de `backend/pom.xml` (`spring-boot-starter-parent` `4.2.0` → `4.2.1`, misma línea 4.2.x) más una fila de Historial en `backend/README.md`, `DESIGN-008`, `ADR-009`, `VALIDATION-008` y la evidencia E0 de la persona. No cambia código de aplicación, pruebas, configuración de aplicación, `Dockerfile`, Compose ni `frontend/`.

**Resultado: Aprobado.** No hay secretos hardcodeados, credenciales expuestas ni datos sensibles en logs. Los **101 artefactos de terceros** del árbol Maven resuelto (incluidas transitivas y `test`) no presentan avisos OSV, con control positivo de 8 avisos para `log4j-core` `2.14.1`; las consultas objetivo del padre y del BOM `4.2.1` devuelven `{}`. `versions:display-parent-updates` confirma que `4.2.1` es la última versión del padre y `versions:display-dependency-updates` no informa dependencias directas desactualizadas; en «Dependency Management» persisten 687 líneas con versión posterior sin vulnerabilidad conocida, que se registran como **SEC-001 (Baja)** conforme al criterio de cierre de `DESIGN-008.md:218-227`. **SEC-002 de `SECURITY-007` queda Cerrado** (CA7) y EXC-002 sigue vigente sin cambios. **SEC-003 (Baja)** registra las inconsistencias de la cabecera/health de E0. Ningún hallazgo cumple condiciones de bloqueo del Quality Gate de `security.md`.

## Revisión realizada

### Autenticación

**No aplica por diseño; sin cambios en HIST-008.** La rama no modifica código, configuración de aplicación ni dependencias declaradas ajenas al padre (`git diff --stat master..HEAD -- backend/src frontend` vacío; el único cambio en `backend/pom.xml` es la línea 10 `<version>4.2.1</version>`). La seguridad de usuarios está excluida del alcance del proyecto (`DESIGN-001.md:63,168`, citado en `SECURITY-007.md:68-71`), riesgo aceptado heredado; no hay dependencia `spring-security` en `backend/pom.xml` (leído: dependencias `webmvc`, `validation`, `actuator`, `springdoc`, sin `spring-security`). El único recurso funcional sigue siendo `GET /api/v1/ping` (`PingController.java:19,37-39`), público por diseño. No se crea hallazgo.

### Autorización

**No aplica por diseño; sin cambios en HIST-008.** No se añaden endpoints, rutas ni identidades. La superficie expuesta vigente se limita a `GET /api/v1/ping` (`PingController.java:37`), `/actuator/health` y `/actuator/health/readiness` (`application.yml:8-16`) y `/error` (`ApiErrorController.java:36-47`). Actuator expone solo `health,info` (`application.yml:12`) y springdoc está deshabilitado por defecto (`application.yml:18-23`). SonarQube: `VALIDATION-008.md:112-116` registra Quality Gate `OK` sobre `c0a3565`, 0 vulnerabilidades y el único hotspot (`java:S3752` en `ApiErrorController.java:38`) en `REVIEWED`/`SAFE`; el código Java no cambia en la rama. No se crea hallazgo.

### Gestión de secretos

Búsquedas ejecutadas en esta revisión:

```bash
# Ficheros del cambio (excluido este informe)
grep -rniE '(password|passwd|secret|api[_-]?key|token|private[_-]?key|bearer|credential)' \
  backend/pom.xml backend/README.md docs/design/DESIGN-008.md docs/adr/ADR-009.md
# -> únicamente texto explicativo/documental: backend/README.md:72 («No hay credenciales ni
#    secretos en la configuración...»), DESIGN-008.md:213,216,266,313,411,412 (nombres de
#    variables como SONAR_TOKEN sin valor y menciones a «secretos»); ninguna credencial

# Líneas añadidas del diff de implementación
git diff master..HEAD -- backend/pom.xml backend/README.md | grep -iE '^\+.*(password|secret|token|key|credential)'
# -> sin coincidencias (exit 1)

# Alta confianza en el repositorio (excluyendo .git, target, node_modules)
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN .*PRIVATE KEY|ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}' .
# -> sin coincidencias en código/configuración; solo coincidencias en informes de docs/reports
#    que documentan los propios patrones de búsqueda

# Secretos en artefactos de despliegue
grep -rniE '(password|passwd|secret|token|api[_-]?key|credential)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example
# -> sin coincidencias

git ls-files | grep -E '\.env$'
# -> sin salida (ningún .env versionado; exit 1)
```

`backend/pom.xml` solo cambia `<version>4.2.0</version>` → `<version>4.2.1</version>` en el padre (`git diff master..HEAD -- backend/pom.xml`), sin credenciales. `docs/evidence/E0-HIST-008.md` contiene salida de Docker sin valores sensibles (el log muestra `Picked up JAVA_TOOL_OPTIONS:` vacío). Conclusión: **sin secretos hardcodeados ni credenciales expuestas**. SonarQube no reporta vulnerabilidades (`VALIDATION-008.md:110,112-116`).

### Dependencias

Árbol resuelto en esta revisión: `./mvnw -B -o dependency:tree -DoutputFile=target/tree-hist008.txt` desde `backend/` → `BUILD SUCCESS` (3.878 s), 102 líneas = raíz `com.apphouse:app-house-backend:jar:0.1.0-SNAPSHOT` + **101 artefactos de terceros** únicos, incluidas transitivas y alcance `test` (`grep`/normalización sobre el fichero). El árbol muestra el padre aplicado en las versiones resueltas (p. ej. `spring-boot-starter-webmvc:4.2.1`, `spring-boot-starter:4.2.1`, `logback-classic:1.6.8`, `log4j-to-slf4j:2.26.1`).

| Tipo | Herramienta y comando | Resultado |
|------|-----------------------|-----------|
| Vulnerables (Maven) | `./mvnw -B -o dependency:tree` + `POST https://api.osv.dev/v1/querybatch` (ecosistema `Maven`) sobre los **101 artefactos de terceros** del árbol resuelto (incluidas transitivas y `test`) | **0 paquetes con avisos** (101 consultas, 101 resultados). Consulta de control `org.apache.logging.log4j:log4j-core` `2.14.1` → HTTP 200 con **8 avisos** (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`, `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, `GHSA-jfh8-c2jp-5v3q`, `GHSA-p6xc-xr62-6r2g`, `GHSA-vc5p-v9hr-52mj`), por lo que el resultado vacío no es un fallo de la API. Consultas objetivo del cambio: `org.springframework.boot:spring-boot-starter-parent` `4.2.1` → `{}` y `org.springframework.boot:spring-boot-dependencies` `4.2.1` → `{}`. No se ejecutó `org.owasp:dependency-check-maven:check`; se usa OSV, alternativa admitida por el procedimiento |
| Desactualizadas (sin vulnerabilidad conocida: severidad Media o Baja) | `./mvnw -B versions:display-dependency-updates` y `./mvnw -B versions:display-parent-updates` en `backend/` (online, 2026-12-18) | `display-dependency-updates`: `BUILD SUCCESS` (21.969 s); **«No dependencies in Dependencies have newer versions.»** (`target/ver-hist008.txt:3789`); **«The following dependencies in Dependency Management have newer versions:»** con **687 líneas** `->` (`:3791-4648`), p. ej. `ch.qos.logback:logback-classic 1.6.8 -> 1.6.10`, `logback-core 1.6.8 -> 1.6.10`, `com.fasterxml.jackson.core:jackson-databind 2.21.9 -> 2.23.1`, `tools.jackson.core:jackson-databind 3.1.9 -> 3.3.1` (deltas de artefactos gestionados por el BOM, en su mayoría no resueltos en el árbol). `display-parent-updates`: `BUILD SUCCESS` (1.287 s), «The parent project is the latest version: org.springframework.boot:spring-boot-starter-parent ......... 4.2.1» → **SEC-001 (Baja)** residual y **cierre de SEC-002** |

Nota OSV: `{}` no acredita por sí solo que la versión exista; la resolución real de `4.2.1` está acreditada por `dependency:tree` (artefactos `4.2.1`), `display-parent-updates` y la salida de `VALIDATION-008.md:29-32,67-69` (`BUILD SUCCESS`, 29/29, `spring-boot:4.2.1:repackage`). El log de E0 también muestra `Spring Boot :: (v4.2.1)`.

### Validaciones de entrada

**Sin hallazgo.** La rama no añade ni modifica endpoints (`git diff --stat master..HEAD -- backend/src` vacío). El único endpoint (`GET /api/v1/ping`, `PingController.java:37-39`, sin cuerpo ni parámetros) no requiere validación de entrada. La infraestructura sigue presente: dependencia `spring-boot-starter-validation` (`backend/pom.xml:33-36`) y `GlobalExceptionHandler` maneja `MethodArgumentNotValidException` y `ConstraintViolationException` con `400 VALIDATION_ERROR` (`GlobalExceptionHandler.java:45-62`).

### Exposición de datos y logs

**Sin hallazgo.** Sin cambios en configuración ni código. Actuator expone solo `health,info` (`application.yml:8-12`) y springdoc está deshabilitado por defecto (`application.yml:18-23`). `GlobalExceptionHandler` registra en el log del servidor la URI y la excepción en el catch-all (`GlobalExceptionHandler.java:90-93`) y devuelve mensajes fijos sin traza ni mensajes internos (`:68,74,80,86-87,93`). `ApiErrorController` no registra nada y devuelve `ErrorResponse` con mensajes fijos (`ApiErrorController.java:47-53,77-85`). El README añadido solo registra la versión `4.2.1` y referencias a HIST-008/DESIGN-008 (`backend/README.md:152`). La evidencia E0 no incluye datos sensibles. Conclusión: **sin datos sensibles en logs ni en respuestas de error**.

### Gestión centralizada de errores

| Capa | Resultado |
|------|-----------|
| Backend (`@RestControllerAdvice`) | **OK.** `GlobalExceptionHandler` está anotado con `@RestControllerAdvice` (`GlobalExceptionHandler.java:26`) y cubre 400 por validación (`:45-62`), 400 mal formada (`:65-68`), 404 (`:71-74`), 405 (`:77-80`), 415 (`:83-87`) y 500 (`:90-93`) con mensajes fijos. El `/error` fuera del advice se centraliza en `ApiErrorController` con el mismo contrato `ErrorResponse` (`ApiErrorController.java:36-53`). Sin cambios en HIST-008 |
| Frontend (HTTP Interceptor y ErrorHandler) | **N/A.** `frontend/` solo contiene `frontend/.gitkeep` (`find frontend -type f`); no hay código Angular que revisar |

## Vulnerabilidades

| ID | Severidad | Descripción | Acción | Estado |
|----|----|----|----|----|
| SEC-001 | Baja | **Delta residual de dependencias gestionadas por el BOM con versiones posteriores sin vulnerabilidad conocida.** `./mvnw -B versions:display-dependency-updates` (online, 2026-12-18) informa «No dependencies in Dependencies have newer versions.» pero, tras actualizar el padre a `4.2.1`, en «Dependency Management» persisten **687 líneas** con versión posterior (frente a 917/918 con el padre `4.2.0`), p. ej. `ch.qos.logback:logback-classic 1.6.8 -> 1.6.10`, `ch.qos.logback:logback-core 1.6.8 -> 1.6.10`, `com.fasterxml.jackson.core:jackson-databind 2.21.9 -> 2.23.1`, `tools.jackson.core:jackson-databind 3.1.9 -> 3.3.1`. El árbol resuelto tiene 0 avisos OSV. Registrado como hallazgo nuevo Baja por el criterio de cierre de SEC-002 (`DESIGN-008.md:218-227`, RSK-088) | Evaluar en Review si el residual es aceptable como «Aprobado con observaciones»; planificar actualizaciones futuras del BOM/fijar transitivas en otra historia (fuera del alcance de HIST-008, `DESIGN-008.md:90-94`) | Abierto |
| SEC-002 | Baja | **Dependencias desactualizadas gestionadas por el BOM del padre `spring-boot-starter-parent 4.2.0`** (heredado de `SECURITY-006` y re-registrado en `SECURITY-007:176`; origen de HIST-008). **Criterio de cierre de `DESIGN-008.md:218-227` satisfecho:** (a) `backend/pom.xml:10` fija `4.2.1`, última 4.2.x, y `versions:display-parent-updates` informa «The parent project is the latest version: ... 4.2.1»; (b) `versions:display-dependency-updates` no informa dependencias directas desactualizadas; (c) OSV sobre los 101 artefactos del árbol resuelto: 0 avisos con control positivo de 8 avisos | Cerrado; el delta residual se registra como SEC-001 (Baja) conforme a `DESIGN-008.md:218-227` | Cerrado |
| SEC-003 | Baja | **Inconsistencias en la evidencia opcional E0 aportada por la persona.** `docs/evidence/E0-HIST-008.md:6` declara «Versión del padre aplicada: 1.0.0», contradicha por la salida cruda del propio fichero, que muestra `Spring Boot :: (v4.2.1)` (`:217`); además, la comprobación `curl.exe -s http://127.0.0.1:8082/actuator/health` devuelve cuerpo vacío y `exit 52` con el contenedor en `Up 1 second (health: starting)` (`:192,199-203`), por lo que E0 no acredita el health check. El build de la imagen (`:56-57,72-73`) aparece en `CACHED` y no acredita una descarga/recompilación limpia del nuevo padre, aunque el log de arranque sí muestra `v4.2.1`. Evidencia opcional según `DESIGN-008.md:85-86,343-345`; no bloquea el Quality Gate de Security | Corregir la cabecera de E0 (versión del padre `4.2.1`) y, si se repite la evidencia, esperar el estado `healthy` y adjuntar la respuesta del health check; corresponde valorarlo a DevOps/Review | Abierto |

No hay vulnerabilidades Críticas, Altas ni Medias. Los hallazgos SEC-001 y SEC-003 son de severidad Baja y no bloquean; SEC-002 queda cerrado.

### Hallazgos heredados y cierre (CA7)

| Hallazgo | Origen | Estado tras esta revisión |
|---|---|---|
| SEC-002 (Baja, dependencias gestionadas por el BOM con versiones posteriores) | `SECURITY-006` / `SECURITY-007:176`; asignado a HIST-008 en `DESIGN-008.md:10,81-82,215-227` | **Cerrado** en esta iteración con el criterio de `DESIGN-008.md:218-227` (ver tabla); residual en SEC-001 (Baja) |
| SEC-001 de `SECURITY-007` (Baja, `distributionSha256Sum` del wrapper) | `SECURITY-007:175` | **No pertenece a HIST-008** (wrapper sin cambios en la rama); permanece abierto en `SECURITY-007` |
| EXC-002 — Spring Boot 4.2.x frente al 3.x de `spring.md` | Aprobada 2026-12-10 (`DESIGN-008.md:123,436`) | **Vigente y sin cambios**: la rama no modifica `docs/framework/` ni `spring.md` (`git diff --name-only master..HEAD` solo lista implementación y documentación de HIST-008) |

## Hallazgos

| Severidad | Cantidad |
|------------|------------|
| Críticos | 0 |
| Altos | 0 |
| Medios | 0 |
| Bajos | 3 (SEC-001 abierto, SEC-002 cerrado, SEC-003 abierto) |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen las condiciones del Quality Gate de `security.md` — sin vulnerabilidades críticas,
sin secretos hardcodeados, sin exposición de credenciales y sin datos sensibles en logs. Los 101
artefactos de terceros del árbol Maven resuelto (incluidas transitivas y `test`) no presentan avisos OSV
(control positivo con 8 avisos para `log4j-core` `2.14.1`); las consultas del padre y del BOM `4.2.1`
devuelven `{}`; `versions:display-parent-updates` confirma `4.2.1` como última versión y no hay
dependencias directas desactualizadas. CA4 (OSV con control sobre el árbol resuelto) se cumple y CA7 se
cumple: SEC-002 queda **Cerrado** y EXC-002 sigue vigente sin cambios. Los dos hallazgos abiertos son de
severidad Baja (SEC-001 residual del BOM y SEC-003 inconsistencias de la evidencia opcional E0), se
registran y se evalúan en Review sin bloquear este Harness. La valoración global y la decisión final
corresponden a Review.

## Plan de remediación

- **SEC-001 (Baja):** evaluar en Review el delta residual de «Dependency Management» (687 líneas) según
  RSK-088; planificar en otra historia la actualización de los parches gestionados que el BOM `4.2.1` no
  incorpora, sin fijar transitivas en este Loop (`DESIGN-008.md:90-94`).
- **SEC-002 (Cerrado):** sin acción pendiente; cierre formal de la actualización del BOM ejecutada en
  HIST-008.
- **SEC-003 (Baja):** corregir en `docs/evidence/E0-HIST-008.md:6` la versión del padre aplicada (`4.2.1`)
  y, si se rehace la evidencia opcional, esperar `healthy` y pegar la respuesta del health check.
- **Sin acciones de seguridad bloqueantes para HIST-008:** continuar el Loop según `DESIGN-008.md`
  (Documentation → DevOps → Review).
