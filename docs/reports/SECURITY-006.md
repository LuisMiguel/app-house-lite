# SECURITY-006

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | SECURITY-006 |
| Loop | Feature |
| Elemento de origen | HIST-006 — Sincronización de metadatos de PR y normalización de estándar de commits (`docs/backlog/HIST-006.md`) |
| Pull Request / rama | PR **#10** (`https://github.com/LuisMiguel/app-house/pull/10`) según `VALIDATION-006.md:11`; rama `feature/hist-006-pr-metadata`; `origin/feature/hist-006-pr-metadata` = `857aa68` = HEAD |
| Commit revisado | `857aa68ad4758e6ca8939011a1c1ad84e39a45c7` (`857aa68 docs: sync PR 10 metadata in DESIGN-006 and ADR-007 (HIST-006)`) |
| Iteración | 2 (de un máximo de 3) |
| Fecha | 2026-12-17 |

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Security |
|---|---|---|---|
| 1 | 2026-12-17 | Primera ejecución de Security para HIST-006: Entry Criteria no cumplidos (no existía `docs/reports/VALIDATION-006.md`) | **Rechazado**: devolución del Loop a Validation sin ejecutar la revisión; SEC-001 (Alta, bloqueante de entrada) abierto |
| 2 | 2026-12-17 | Re-ejecución tras `VALIDATION-006` iteración 3 (Aprobado) sobre `c7e675e` y tras el commit `857aa68` (sincronización de metadatos de PR #10 en DESIGN-006/ADR-007); se comprueba SEC-001 y se ejecuta la revisión de seguridad de alcance documental | **Aprobado**: SEC-001 **Cerrado**; sin secretos, sin credenciales ni datos sensibles en logs; 101 artefactos Maven sin avisos OSV; sin cambios en código, configuración, Docker, Compose, `pom.xml` ni `frontend`; único hallazgo abierto SEC-002 (Baja, heredado y no bloqueante) |

Entradas: DESIGN-006 (iteración 1, aprobada 2026-12-17), ADR-007, `VALIDATION-006`
(iteración 3, Aprobado; medida sobre `c7e675e`) y ausencia de evidencia de persona para HIST-006.

Alcance evaluado: `git diff --name-status origin/master..HEAD` (base `origin/master` = `c9a28eb`)
devuelve `M docs/adr/ADR-002.md`, `M docs/adr/ADR-003.md`, `M docs/adr/ADR-004.md`,
`A docs/adr/ADR-007.md`, `A docs/design/DESIGN-006.md`, `M docs/operations/despliegue.md`,
`A docs/reports/SECURITY-006.md`, `A docs/reports/VALIDATION-006.md`. El único cambio añadido tras
la validación sobre `c7e675e` es `857aa68` (`docs/design/DESIGN-006.md` y `docs/adr/ADR-007.md`:
metadatos de PR #10, cambio declarado no sustantivo en `DESIGN-006.md:430-441`, sin alterar
decisiones, criterios, riesgos ni aprobación) más el propio `VALIDATION-006` en `7027057`. No hay
cambios en código, configuración ni artefactos de despliegue:
`git diff --stat origin/master..HEAD -- backend frontend docker-compose.yml .env.example .gitignore .gitattributes docs/api` **vacío** (0 bytes). `backend/pom.xml` tampoco cambia. Árbol de trabajo
limpio (`git status --porcelain` sin salida).

### Evidencia aportada por la persona

No existe `docs/evidence/E0-HIST-006.md` ni `docs/evidence/E1-HIST-006.md` (`ls docs/evidence/` →
`E0-HIST-002.md`, `E0-HIST-003.md`, `E0-HIST-004.md`, `E1-HIST-002.md`). Es coherente con
`DESIGN-006.md:267-269` y `:425` (sin Docker, build ni capturas que aportar). No hay commit E1
que contrastar ni evidencia que citar o estimar.

### Hallazgos abiertos de iteraciones anteriores

- **SEC-001** (Alta, de la iteración 1 de este informe): **Cerrado** en esta iteración. La acción
  solicitada («ejecutar el Harness Validation sobre la rama y emitir `VALIDATION-006` con resultado
  Aprobado») está satisfecha: existe `docs/reports/VALIDATION-006.md`, iteración 3, **Aprobado**
  sobre `c7e675e` (`VALIDATION-006.md:13`, `:221`). Por tanto el Entry Criteria de Security
  (`docs/framework/harness/security.md:23-29`) se cumple y esta iteración ejecuta la revisión.

## Resumen

Revisión de seguridad de HIST-006 sobre `857aa68` (rama `feature/hist-006-pr-metadata`, PR #10).
El cambio es **exclusivamente documental** (`docs/`): sincroniza la referencia de la PR #2 y de la
rama `feature/HIST-002-deployment` en ADR-002/003/004 y `despliegue.md`, añade DESIGN-006 y ADR-007,
y no modifica código, `pom.xml`, configuración, Docker, Compose ni `frontend/`.

**Resultado: Aprobado.** No hay secretos hardcodeados, credenciales expuestas ni datos sensibles en
logs; la superficie expuesta y la gestión centralizada de errores no cambian respecto a la revisión
de HIST-002 (`SECURITY-002`) y se verifican en el repositorio actual. Los 101 artefactos Maven del
árbol resuelto (incluidas transitivas y de test) no tienen avisos en OSV (consulta de control
positiva con 8 avisos para `log4j-core` 2.14.1). No hay dependencias directas desactualizadas
(«No dependencies in Dependencies have newer versions.»); persiste como hallazgo heredado no
bloqueante SEC-002 (Baja) por versiones posteriores gestionadas por el BOM del padre
`spring-boot-starter-parent 4.2.0` (que ya es la última versión). SEC-001 (Alta) queda Cerrado.
No se cumple ninguna condición de bloqueo del Quality Gate de `security.md`.

## Revisión realizada

### Autenticación

**No aplica por diseño; sin cambios en HIST-006.** HIST-006 no modifica código ni configuración
(`DESIGN-006.md:89-90` excluye «Cualquier cambio de código, tests, configuración, `pom.xml`,
Docker, Compose, `.env.example`, scripts o variables de entorno»; `git diff --stat
origin/master..HEAD -- backend frontend` vacío). La seguridad de usuarios está excluida del
alcance del proyecto (`docs/design/DESIGN-001.md:63`: «Seguridad de usuarios
(autenticación/autorización); el endpoint es público por diseño»; `DESIGN-001.md:168`:
«Autenticación | Ninguna (seguridad de usuarios excluida del alcance)»), riesgo aceptado heredado
de HIST-001/HIST-002. No hay dependencia `spring-security` en `backend/pom.xml` (revisado: no
aparece) ni configuración de seguridad. El único recurso funcional es `GET /api/v1/ping`
(`backend/src/main/java/com/apphouse/ping/api/PingController.java:37-39`), público por diseño.
No se crea hallazgo.

### Autorización

**No aplica por diseño; sin cambios en HIST-006.** No se añaden endpoints, rutas ni identidades
(diff vacío en `backend/` y `frontend/`). La superficie expuesta vigente se limita a
`GET /api/v1/ping`, `/actuator/health` y `/actuator/health/readiness`
(`backend/src/main/resources/application.yml:8-16`), y el `/error` centralizado. Actuator expone
solo `health,info` (`application.yml:12`) y springdoc está deshabilitado por defecto
(`application.yml:18-23`); el perfil `local` lo habilita (`application-local.yml:1-5`), sin cambios
en este alcance. SonarQube no reporta vulnerabilidades (`/api/issues/search?resolved=false` →
`total: 0`) y su único hotspot (`java:S3752`, `ApiErrorController.java:38`) está
`REVIEWED`/`SAFE`. No se crea hallazgo.

### Gestión de secretos

Búsquedas ejecutadas en esta revisión:

```bash
# Ficheros tocados y nuevos de HIST-006 (HEAD), excluido el propio informe
git grep -n -i -E '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key|-----BEGIN|ghp_|github_pat_|sk-|AKIA|client_secret)' HEAD -- docs/adr/ADR-002.md docs/adr/ADR-003.md docs/adr/ADR-004.md docs/adr/ADR-007.md docs/design/DESIGN-006.md docs/operations/despliegue.md docs/reports/VALIDATION-006.md
# -> solo texto explicativo («ausencia de secretos», «sin secretos», «sin secretos/credenciales»)
#    y falsos positivos de RSK-* por el patrón «sk-»; ninguna credencial ni valor

# Líneas añadidas de todo el diff (origin/master..HEAD) con términos sensibles
git diff origin/master..HEAD | grep -nE '^\+' | grep -iE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key|ghp_|github_pat_|AKIA|BEGIN .*PRIVATE KEY)'
# -> solo texto explicativo y nombres de variable citados en documentación (SONAR_TOKEN),
#    sin valores; únicas URL añadidas: https://github.com/LuisMiguel/app-house/pull/2 y /pull/10

# Búsqueda de secretos de alta confianza en todo el repositorio
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}' --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (exit 1)

git ls-files | grep -E '(^|/)\.env$'   # -> sin salida (ningún .env versionado; exit 1)
```

`.env` está ignorado por Git (`.gitignore:4`). `.env.example` solo declara variables no sensibles
(`APP_BIND_ADDR`, `APP_HOST_PORT`, `APP_IMAGE_TAG`, `JAVA_TOOL_OPTIONS`), y
`backend/.dockerignore:12-14` excluye `.env` y `*.env`. `docker-compose.yml:11-13` solo declara
`SERVER_PORT` y `JAVA_TOOL_OPTIONS`. `backend/Dockerfile` no contiene `ARG`/`ENV` (revisado) ni
credenciales. Los documentos modificados no contienen tokens, contraseñas ni claves; las únicas
URL son las PR públicas del repositorio. Conclusión: **sin secretos hardcodeados ni credenciales
expuestas**.

### Dependencias

| Tipo | Herramienta y comando | Resultado |
|------|-----------------------|-----------|
| Vulnerables (Maven) | `mvn -B -o dependency:tree` en `backend/` (102 líneas: raíz + 101 artefactos de terceros, incluidas transitivas y alcance `test`) + `POST https://api.osv.dev/v1/querybatch` (ecosistema `Maven`) sobre los 101 artefactos | **0 paquetes con avisos** (101 consultas, 101 resultados). Consulta de control `org.apache.logging.log4j:log4j-core` 2.14.1 → HTTP 200 con **8 avisos** (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`, `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, …), por lo que el resultado vacío no es un fallo de la API. No se ejecutó `org.owasp:dependency-check-maven:check`; se usa OSV, alternativa admitida por el procedimiento del Harness |
| Desactualizadas (sin vulnerabilidad conocida: severidad Media o Baja) | `mvn -B versions:display-dependency-updates` y `mvn -B versions:display-parent-updates` en `backend/` (2026-12-17) | **«No dependencies in Dependencies have newer versions.»** (`target/versions.txt:8`); en «Dependency Management» (BOM del padre Spring Boot 4.2.0, en su mayoría no presentes en el árbol resuelto) 918 líneas con `->` (p. ej. `logback-classic`/`logback-core 1.6.6 -> 1.6.8`, `jackson-databind 2.21.8 -> 2.23.1`); padre `spring-boot-starter-parent 4.2.0`: «The parent project is the latest version» → **SEC-002 (Baja, heredado)** |

`backend/pom.xml` no cambia en HIST-006 (`git diff --stat origin/master..HEAD -- backend/pom.xml`
vacío), por lo que el estado de dependencias es el mismo que validó HIST-003 y registraron
SECURITY-004/SECURITY-005. No hay vulnerabilidades conocidas ni dependencias directas
desactualizadas.

### Validaciones de entrada

**Sin hallazgo.** HIST-006 no añade ni modifica endpoints (`git diff --stat
origin/master..HEAD -- backend` vacío). El único endpoint (`GET /api/v1/ping`, sin cuerpo ni
parámetros) no requiere validación de entrada. La infraestructura de validación está presente:
dependencia `spring-boot-starter-validation` (`backend/pom.xml:33-36`) y
`GlobalExceptionHandler` maneja `MethodArgumentNotValidException` y `ConstraintViolationException`
con `400 VALIDATION_ERROR` (`backend/src/main/java/com/apphouse/shared/api/error/GlobalExceptionHandler.java:45-63`).

### Exposición de datos y logs

**Sin hallazgo.** Sin cambios en configuración ni código. Actuator expone solo `health,info`
(`application.yml:8-12`) y springdoc está deshabilitado por defecto (`application.yml:18-23`), por
lo que no se publica OpenAPI/Swagger en el perfil por defecto. `GlobalExceptionHandler` registra
solo la URI y la traza en el log del servidor (`GlobalExceptionHandler.java:92`) y devuelve
mensajes fijos sin traza ni mensajes internos (`GlobalExceptionHandler.java:93`, `:106`).
`ApiErrorController` no registra nada y devuelve `ErrorResponse` con mensajes fijos
(`ApiErrorController.java:47-54`). SonarQube: `0` issues y `0` vulnerabilidades
(`/api/issues/search?resolved=false` → `total: 0`). Conclusión: **sin datos sensibles en logs ni en
respuestas de error**.

### Gestión centralizada de errores

| Capa | Resultado |
|------|-----------|
| Backend (`@RestControllerAdvice`) | **OK.** `GlobalExceptionHandler` está anotado con `@RestControllerAdvice` (`GlobalExceptionHandler.java:26`) y cubre 400 (validación y petición mal formada, `:45-69`), 404 (`:71-75`), 405 (`:77-81`), 415 (`:83-88`) y 500 (`:90-94`) con mensajes fijos. El `/error` fuera del advice se centraliza en `ApiErrorController` con el mismo contrato `ErrorResponse` (`ApiErrorController.java:36-54`). Sin cambios en HIST-006 |
| Frontend (HTTP Interceptor y ErrorHandler) | **N/A.** `frontend/` solo contiene `frontend/.gitkeep` (`find frontend -type f`); no hay código Angular que revisar |

## Vulnerabilidades

| ID | Severidad | Descripción | Acción | Estado |
|----|----|----|----|----|
| SEC-001 | Alta | **Entry Criteria de Security no cumplidos en la iteración 1**: no existía `docs/reports/VALIDATION-006.md` para HIST-006 (`docs/framework/harness/security.md:23-29`). En la iteración 2 se comprueba que existe `VALIDATION-006` iteración 3, **Aprobado** sobre `c7e675e` (`VALIDATION-006.md:13`, `:221`) | Ejecutar Validation y emitir `VALIDATION-006` Aprobado (satisfecho); re-ejecutar Security (esta iteración) | Cerrado |
| SEC-002 | Baja | Dependencias **desactualizadas sin vulnerabilidad conocida** gestionadas por el BOM del padre `spring-boot-starter-parent 4.2.0` (heredado de SECURITY-004/SECURITY-005): `mvn -B versions:display-dependency-updates` informa «No dependencies in Dependencies have newer versions.», pero en «Dependency Management» propone 918 líneas con versiones posteriores (`logback-classic`/`logback-core 1.6.6 -> 1.6.8`, `jackson-databind 2.21.8 -> 2.23.1`, etc.); `versions:display-parent-updates`: el padre 4.2.0 es la última versión; OSV sobre los 101 artefactos del árbol resuelto: 0 avisos. HIST-006 no cambia `backend/pom.xml` (`DESIGN-006.md:89-90` excluye cambios de configuración/`pom.xml`) | Planificar la actualización del BOM/parches en una historia aparte; no es bloqueante ni pertenece a HIST-006 | Abierto |

## Hallazgos

| Severidad | Cantidad |
|------------|------------|
| Críticos | 0 |
| Altos | 0 (SEC-001 cerrado en esta iteración) |
| Medios | 0 |
| Bajos | 1 (SEC-002, heredado, no bloqueante) |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen las condiciones del Quality Gate de `security.md` — sin vulnerabilidades
críticas ni altas abiertas, sin secretos hardcodeados, sin exposición de credenciales y sin datos
sensibles en logs. Los 101 artefactos Maven del árbol resuelto no presentan avisos OSV (control
positivo con 8 avisos), no hay dependencias directas desactualizadas y la gestión centralizada de
errores, actuadores y springdoc permanecen como en la revisión vigente de HIST-002, sin cambios en
código ni configuración. SEC-001 queda Cerrado al existir `VALIDATION-006` Aprobado. El único
hallazgo abierto es SEC-002 (Baja, dependencias del BOM desactualizadas sin vulnerabilidad conocida,
heredado), que se registra y se evalúa en Review sin bloquear este Harness. La valoración global y
la decisión final corresponden a Review.

## Plan de remediación

- **SEC-001 (Alta):** sin acción pendiente; cerrado al emitirse `VALIDATION-006` (iteración 3,
  Aprobado) y re-ejecutarse Security en esta iteración.
- **SEC-002 (Baja):** planificar en un cambio aparte la actualización del padre Spring Boot/BOM o
  los parches gestionados; no pertenece a HIST-006 ni bloquea.
- **Sin acciones de seguridad adicionales para HIST-006:** continuar el Loop según ADR-007
  (DevOps → Review).
