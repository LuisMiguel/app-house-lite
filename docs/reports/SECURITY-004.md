# SECURITY-004

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | SECURITY-004 |
| Loop | Feature |
| Elemento de origen | HIST-004 — Endurecimiento de contexto Docker y trazabilidad de evidencia E0-bis (`docs/backlog/HIST-004.md`) |
| Pull Request / rama | Rama `feature/hist-004-dockerignore-e0-bis` publicada en `origin` (`origin/feature/hist-004-dockerignore-e0-bis` en `5f755a7`); no consta número de PR verificable en el repositorio (DESIGN-004:11 y ADR-006 lo declaraban pendiente; VALIDATION-004:217 registró VAL-001) |
| Commit revisado | `5f755a7caebf8bf8ade4128d321f2d8e332c4c76` (`5f755a7 docs: update VALIDATION-004 iteration 1 (HIST-004)`). Artefactos evaluados idénticos a `6f85ba7c262f9ad312d182a45877e443410ce22a`, commit declarado en E0 |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-16 |

Entradas: DESIGN-004 (iteración 1, aprobada el 2026-12-15), ADR-006, VALIDATION-004
(iteración 1, Aprobado) y la evidencia aportada por la persona `docs/evidence/E0-HIST-004.md`.

Alcance evaluado: `backend/.dockerignore` (reglas `.env` y `*.env`), `docs/operations/despliegue.md`
(aún no actualizado; corresponde a Documentation), `docs/evidence/E0-HIST-004.md`, y la configuración
de despliegue ya versionada que permanece sin cambios (`backend/Dockerfile`, `docker-compose.yml`,
`.env.example`, `.gitattributes`, `.gitignore`). `git diff --name-status master..HEAD` devuelve:
`M backend/.dockerignore`, `A docs/adr/ADR-006.md`, `A docs/design/DESIGN-004.md`,
`A docs/evidence/E0-HIST-004.md`, `A docs/reports/VALIDATION-004.md`. No hay cambios en
`backend/src/**`, `backend/pom.xml`, `frontend/**` ni en los artefactos de despliegue excluidos
(`git diff --name-status master..HEAD -- backend/src backend/pom.xml frontend backend/Dockerfile
docker-compose.yml .env.example .gitattributes .gitignore` sin salida).

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Security |
|---|---|---|---|
| 1 | 2026-12-16 | Primera revisión de seguridad de HIST-004, tras VALIDATION-004 iteración 1 (Aprobado) | **Aprobado**: `.dockerignore` excluye `.env` y `*.env`; evidencia E0 válida para los artefactos del commit revisado y sin `FromAsCasing`; imagen runtime endurecida `No issues found` según E0 (aportado por la persona); 101 artefactos Maven sin avisos OSV (control positivo 8 avisos); sin secretos; hotspot `java:S3752` en `REVIEWED`/`SAFE` y Quality Gate `OK`; un hallazgo Bajo no bloqueante (SEC-001) |

## Comprobación de la evidencia aportada por la persona (E0-HIST-004)

No existe `docs/evidence/E1-HIST-004.md` y DESIGN-004 §2 define
`docs/evidence/E0-HIST-004.md` como la única evidencia de HIST-004. El fichero está versionado en
`f0d9595` y se cita como **aportado por la persona** (regla 12 de `AGENTS.md`): este entorno no tiene
Docker ni `osv-scanner` (`command -v docker` y `command -v osv-scanner` sin salida), por lo que sus
valores no se reproducen, no se completan y no se estiman.

| Comprobación | Comando / lectura | Resultado |
|---|---|---|
| Commit declarado en E0 | `git show HEAD:docs/evidence/E0-HIST-004.md` líneas 2-3 (`$ git rev-parse HEAD` → `6f85ba7c262f9ad312d182a45877e443410ce22a`) | Coincide con el commit de artefactos de despliegue: `git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/pom.xml backend/src frontend` **vacío** |
| Diferencia E0 → HEAD | `git diff --name-status 6f85ba7c262f9ad312d182a45877e443410ce22a..HEAD` | Solo `A docs/evidence/E0-HIST-004.md` y `A docs/reports/VALIDATION-004.md`; ningún artefacto evaluado cambia → **evidencia válida** para los artefactos revisados |
| Evidencia versionada | `git ls-files docs/evidence/`; `git log --oneline -- docs/evidence/E0-HIST-004.md` | `docs/evidence/E0-HIST-004.md` versionado en `f0d9595` |
| Advertencia de sintaxis | `git show HEAD:docs/evidence/E0-HIST-004.md \| grep -ic FromAsCasing` | `0`; `backend/Dockerfile` versionado declara `AS build` (línea 9) y `AS runtime` (línea 23) |
| Build de la imagen runtime endurecida | E0 `docs/evidence/E0-HIST-004.md` (HEAD) líneas 6684 y 6734 (`#10 ... BUILD SUCCESS`, `#14 ... BUILD SUCCESS`) | `BUILD SUCCESS`; el aviso de PowerShell `NativeCommandError` es la salida de progreso de Docker por stderr, no un fallo del build |
| Imagen runtime endurecida | E0 línea 6750/6761: `sha256:3faae24039069bb54b978d9a71aeed1891b10fb1e08c891c6cbb8fd2c56ab172 358923777` | Informado por la persona |
| Escaneo OSV de la imagen | E0 líneas 6765 y 6787: `osv-scanner version: 2.7.1`; `osv-scanner scan image app-house-backend:runtime-hardened` → `No issues found` | Cumple el criterio duro de ADR-004 (0 críticas y 0 altas) para CA3; lo valora también DevOps Fase B |
| Estado del árbol en la captura | E0 línea 6-7: `?? docs/evidence/E0-HIST-004.md` | El único elemento era el propio fichero de evidencia (VAL-003 de VALIDATION-004) |

Observación de estado del repositorio: en esta sesión `git status --porcelain` devuelve
` M docs/evidence/E0-HIST-004.md` (modificación no versionada que añade un encabezado al fichero de
evidencia). No forma parte del commit revisado ni de este informe; los valores citados proceden del
fichero versionado en `HEAD` (`f0d9595`) y los artefactos evaluados no difieren del commit declarado
en E0.

## Resumen

Revisión de seguridad de HIST-004 sobre `5f755a7`. El cambio es mínimo: añade las reglas explícitas
`.env` y `*.env` a `backend/.dockerignore`, incorpora DESIGN-004/ADR-006 y versiona la evidencia E0 de
la persona. No modifica código de aplicación, `backend/pom.xml`, `backend/Dockerfile`,
`docker-compose.yml` ni `frontend/`.

**Resultado: Aprobado.** No hay vulnerabilidades críticas ni altas, ni secretos hardcodeados, ni
credenciales expuestas, ni datos sensibles en logs. Los 101 artefactos Maven del árbol resuelto no
tienen avisos en OSV (control positivo con 8 avisos); la imagen runtime endurecida da
`No issues found` según E0 (aportado por la persona) y la evidencia es válida para el commit revisado.
`.dockerignore` incorpora la defensa en profundidad de CA1 y cierra el hallazgo heredado SEC-003 de
SECURITY-002; la evidencia E0 con commit declarado y sin `FromAsCasing` cierra SEC-002 de
SECURITY-002. Queda un hallazgo Bajo no bloqueante (SEC-001, dependencias gestionadas por el BOM con
parches posteriores sin vulnerabilidad conocida, fuera del alcance de HIST-004).

### Estado de hallazgos heredados que esta historia se propone cerrar

| Hallazgo previo | Origen | Estado tras esta revisión |
|---|---|---|
| SEC-002 (Baja): E0-bis no declara commit y se ejecutó sobre una revisión intermedia del `Dockerfile` (`FromAsCasing`) | SECURITY-002 | **Cerrado**: `docs/evidence/E0-HIST-004.md` (HEAD) declara `git rev-parse HEAD` = `6f85ba7…` (líneas 2-3); `git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore` vacío; `FromAsCasing` = 0; build `BUILD SUCCESS`; `osv-scanner scan image` → `No issues found`; `backend/Dockerfile` usa `AS build` (línea 9) y `AS runtime` (línea 23) |
| SEC-003 (Baja): `backend/.dockerignore` sin exclusión de `.env`/`*.env` | SECURITY-002 | **Cerrado**: `backend/.dockerignore:12-14` añade comentario y reglas `.env` y `*.env`, conservando las 10 reglas previas (líneas 1-10); en `backend/` no existe hoy ningún `.env`/`*.env` (`find backend -maxdepth 2 \( -name '.env' -o -name '*.env' \)` sin salida) |
| SEC-001 (Media): `springdoc` `3.2.1 -> 3.3.0` | SECURITY-002 (cerrado en SECURITY-003) | **Cerrado previamente** en SECURITY-003: `backend/pom.xml:23,44` fija `3.3.0`; `mvn -B dependency:tree` resuelve `3.3.0` y OSV devuelve 0 avisos |
| SEC-004 (Baja): hotspot `java:S3752` en `ApiErrorController` | SECURITY-002 (cerrado en SECURITY-003) | **Cerrado previamente** en SECURITY-003; en esta revisión SonarQube muestra el hotspot `AaJ5ViK1nsZ_u5pO2il3` en `ApiErrorController.java:38` con `status: REVIEWED`, `resolution: SAFE` |

## Revisión realizada

### Autenticación

**No aplica por diseño; riesgo aceptado.** HIST-004 no modifica código de aplicación
(`DESIGN-004.md:34-38` excluye `backend/src/**`, `backend/pom.xml`, `frontend/**` y
`docker-compose.yml`). La aplicación hereda la exclusión de seguridad de usuarios de DESIGN-001:
«Seguridad de usuarios (autenticación/autorización); el endpoint es público por diseño»
(`docs/design/DESIGN-001.md:63`) y «Autenticación | Ninguna (seguridad de usuarios excluida del
alcance)» (`docs/design/DESIGN-001.md:168`). Se verificó por lectura que `backend/pom.xml` no declara
`spring-boot-starter-security` (dependencias en `backend/pom.xml:28-63) y que el único recurso
funcional es `GET /api/v1/ping` (`PingController.java:37-39`), público por diseño. Riesgo aceptado
citando el diseño; se reabre si en el futuro se añaden endpoints con datos o cambia el alcance.

### Autorización

**No aplica por diseño; riesgo aceptado** por la misma exclusión (`docs/design/DESIGN-001.md:63,168`;
`DESIGN-004.md:34-38`). No hay recursos protegidos ni identidades en el alcance. La superficie
expuesta se mantiene limitada:

- Actuator expone solo `health,info` (`backend/src/main/resources/application.yml:8-12`) y
  springdoc está deshabilitado por defecto (`application.yml:18-23`).
- `docker-compose.yml:10` publica el puerto en `${APP_BIND_ADDR:-127.0.0.1}` por defecto; el
  contenedor usa `read_only: true` (línea 23), `cap_drop: [ALL]` (líneas 26-27),
  `no-new-privileges:true` (líneas 28-29), `tmpfs` con `noexec,nosuid` (línea 25) y usuario
  `10001:10001` en el `Dockerfile` (línea 37). Estos artefactos no cambian en HIST-004.
- `backend/.dockerignore` es defensa en profundidad: el contexto de build es `./backend` y el `.env`
  del proyecto vive en la raíz; las reglas evitan que un `.env` o `*.env` situado en `backend/` entre
  en el contexto si se creara o distribuyera. No se modifica ningún permiso ni estrecha el acceso.

No se crea hallazgo. Se registra como **riesgo aceptado por diseño** la limitación de `*.env` a la
raíz del contexto (no cubre `.env` anidados), documentada en DESIGN-004 RSK-043 (`DESIGN-004.md:341`):
hoy no existe ningún `*.env` en `backend/` y ampliar el patrón a `**/*.env` queda fuera del alcance
aprobado; se reevaluará en una historia futura si aplica.

### Gestión de secretos

Búsquedas ejecutadas en esta revisión (2026-12-16):

```bash
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9]{20,}' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (exit 1)

grep -InE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  backend/.dockerignore backend/Dockerfile backend/pom.xml docker-compose.yml .env.example \
  .gitattributes .gitignore docs/operations/despliegue.md docs/design/DESIGN-004.md docs/adr/ADR-006.md
# -> sin coincidencias (exit 1)

git ls-files | grep -E '(^|/)\.env'
# -> .env.example (único fichero; .env no versionado)
find backend -maxdepth 2 \( -name '.env' -o -name '*.env' \) -print
# -> sin salida

grep -nE '^(ARG|ENV)' backend/Dockerfile
# -> sin salida (exit 1)

grep -nEi "password|passwd|secret|token|api[_-]?key|credential" docs/evidence/E0-HIST-004.md
# -> sin coincidencias (exit 1)
```

`.env.example` solo contiene variables no sensibles (`APP_BIND_ADDR`, `APP_HOST_PORT`,
`APP_IMAGE_TAG`, `JAVA_TOOL_OPTIONS`); `.gitignore:4` excluye `.env`;
`docker-compose.yml:11-13` solo declara `SERVER_PORT` y `JAVA_TOOL_OPTIONS`; `backend/Dockerfile` no
declara `ARG`/`ENV` y solo copia `pom.xml`, `src/` y el jar. La evidencia E0 no muestra datos
sensibles. El cambio de HIST-004 solo añade un comentario y dos patrones de exclusión.

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos |
| Configuración y despliegue | Sin hallazgos |
| Evidencia E0 | Sin hallazgos |

### Dependencias

| Tipo | Herramienta y comando | Resultado |
|------|-----------------------|-----------|
| Vulnerables (Maven) | `mvn -B dependency:tree` + OSV.dev `POST /v1/querybatch` (ecosistema `Maven`) sobre los **101 artefactos únicos** del árbol resuelto (incluidas transitivas y de test; la raíz `com.apphouse:app-house-backend` no se consulta) | **0 artefactos con avisos**. Consulta de control `org.apache.logging.log4j:log4j-core:2.14.1` → **8 avisos** (`GHSA-jfh8-c2jp-5v3q`/CVE-2021-44228 entre otros). `springdoc` `3.3.0`, `tomcat-embed-core` `11.0.27`, `spring-webmvc` `7.1.0` y `logback-core` `1.6.6` consultados: 0 avisos |
| Vulnerables (imagen runtime endurecida) | E0-HIST-004 (aportado por la persona): `osv-scanner scan image app-house-backend:runtime-hardened` → `No issues found` | Criterio duro de ADR-004 cumplido; evidencia válida para los artefactos del commit revisado |
| Desactualizadas (sin vulnerabilidad conocida: severidad Media o Baja) | `mvn -B versions:display-dependency-updates` y `mvn -B versions:display-parent-updates` (en `backend/`, 2026-12-16) | En «Dependencies»: «No dependencies in Dependencies have newer versions.» En «Dependency Management» (BOM del padre Spring Boot 4.2.0): 917 líneas con versión posterior, p. ej. `ch.qos.logback:logback-classic 1.6.6 -> 1.6.8`, `logback-core 1.6.6 -> 1.6.8`, `com.fasterxml.jackson.core:jackson-databind 2.21.8 -> 2.23.1`, `tools.jackson.core:jackson-databind 3.1.8 -> 3.3.1`. Padre `spring-boot-starter-parent 4.2.0`: «The parent project is the latest version» → **SEC-001 (Baja)** |

Detalle:

- `mvn -B dependency:tree` terminó con `BUILD SUCCESS`; 102 entradas `:jar:` incluida la raíz y
  **101 artefactos únicos** de terceros (67 `compile`, 33 `test`, 1 `runtime`).
- No se ejecutó OWASP Dependency-Check; OSV.dev sobre el árbol resuelto es la alternativa admitida por
  el procedimiento. La consulta de control se ejecutó antes de interpretar el resultado vacío.
- **Frontend:** `frontend/` solo contiene `.gitkeep`; no hay `package.json` ni dependencias npm.
- Un `*.env` anidado no queda excluido por `*.env` (RSK-043, ver «Autorización»); no es dependencia.

### Validaciones de entrada

**Sin hallazgo.** HIST-004 no añade ni modifica endpoints ni código de aplicación
(`DESIGN-004.md:34-38`). El único endpoint (`GET /api/v1/ping`, `PingController.java:30-40`) no
recibe cuerpo ni parámetros. La dependencia `spring-boot-starter-validation` está declarada
(`backend/pom.xml:33-36`) y `GlobalExceptionHandler` trata `MethodArgumentNotValidException`
(`GlobalExceptionHandler.java:45-52`) y `ConstraintViolationException`
(`GlobalExceptionHandler.java:54-63`). No hay puntos de entrada con entrada de usuario que exijan
`@Valid` en el alcance (`grep -rn "@Valid" backend/src/main/java` sin coincidencias).

### Exposición de datos y logs

**Sin hallazgo.**

- **Logs.** El único registro en código de producción es
  `GlobalExceptionHandler.java:92`: `log.error("Unhandled exception processing {}",
  request.getRequestURI(), ex)`. Registra la URI de la petición y la traza de la excepción en el log
  del servidor, no cabeceras, cuerpo, credenciales ni datos de usuario; la traza no se incluye en la
  respuesta (`GlobalExceptionHandler.java:90-94`). HIST-004 no añade logs.
- **Respuestas de error.** `ErrorResponse` expone `code`, `message`, `details`, `timestamp` y `path`, y
  `ErrorDetail` solo `field` y `message`; `ApiErrorController` devuelve mensajes fijos sin traza ni
  Whitelabel (`ApiErrorController.java:47-54,77-85`). La evidencia E0 no contiene respuestas de
  error con datos internos.
- **Superficie expuesta.** Actuator solo `health,info` (`application.yml:8-12`), springdoc
  deshabilitado por defecto (`application.yml:18-23`), puerto enlazado a `127.0.0.1` por defecto
  (`docker-compose.yml:10`) y contenedor endurecido (`docker-compose.yml:23-29`). La evidencia E0
  solo muestra logs de construcción Maven/Docker y del escaneo OSV, sin secretos ni datos personales.
- `backend/.dockerignore` reduce la superficie del contexto de build al excluir `.env` y `*.env`;
  el `Dockerfile` versionado no copia `.env` (solo `pom.xml`, `src/` y el jar) y no declara
  `ARG`/`ENV`.

### Gestión centralizada de errores

| Capa | Resultado |
|------|-----------|
| Backend (`@RestControllerAdvice`) | **Correcto**: `GlobalExceptionHandler` está anotado con `@RestControllerAdvice` (`GlobalExceptionHandler.java:26`) y cubre 400 (`MethodArgumentNotValidException`, `ConstraintViolationException`, `HttpMessageNotReadableException`, líneas 45-69), 404 (`NoResourceFoundException`, líneas 71-75), 405 (`HttpRequestMethodNotSupportedException`, líneas 77-81), 415 (`HttpMediaTypeNotSupportedException`, líneas 83-88) y 500 (`Exception`, líneas 90-94) con mensajes fijos y sin traza. `ApiErrorController` centraliza el despacho `/error` fuera del advice con los siete verbos explícitos (`ApiErrorController.java:36-54`) y el mismo `ErrorResponse`. Tests `GlobalExceptionHandlerTest` y `ApiErrorControllerTest` cubren 400/404/405/415/500; VALIDATION-004 registró 29/29 pruebas en verde |
| Frontend (HTTP Interceptor y ErrorHandler) | **No aplica**: `frontend/` solo contiene `.gitkeep` (sin código Angular); DESIGN-004 excluye `frontend/**` |

### Hotspot y Quality Gate de SonarQube

Consultado en esta iteración contra `http://sonarqube:9000` con `SONAR_TOKEN` del entorno (sin
imprimir su valor; autenticación básica):

| Comprobación | Endpoint | Resultado real |
|---|---|---|
| Estado del servidor | `GET /api/system/status` | `9.9.8.100196`, `status: UP` (HTTP 200) |
| Quality Gate | `GET /api/qualitygates/project_status?projectKey=app-house-backend` | `status: OK`; `new_security_rating = 1`, `new_security_hotspots_reviewed = 100.0`, `new_coverage = 98.2`, `new_duplicated_lines_density = 0.0` |
| Vulnerabilidades | `GET /api/issues/search?componentKeys=app-house-backend&types=VULNERABILITY` | `total: 0` |
| Issues (cualquier tipo) | `GET /api/issues/search?componentKeys=app-house-backend` | `total: 0` |
| Medidas | `GET /api/measures/component?component=app-house-backend&metricKeys=vulnerabilities,security_hotspots_reviewed,security_rating,coverage` | `vulnerabilities = 0`, `security_hotspots_reviewed = 100.0`, `security_rating = 1.0`, `coverage = 94.6` |
| Hotspot `java:S3752` | `GET /api/hotspots/search?projectKey=app-house-backend` | 1 hotspot en `ApiErrorController.java:38`, `status: REVIEWED`, `resolution: SAFE`, justificado en `ApiErrorController.java:28-34`, ADR-005 y DESIGN-003 |

## Vulnerabilidades

| ID | Severidad | Descripción | Acción | Estado |
|----|----|----|----|----|
| SEC-001 | Baja | Dependencias **desactualizadas sin vulnerabilidad conocida** gestionadas por el BOM del padre `spring-boot-starter-parent 4.2.0`: `mvn -B versions:display-dependency-updates` informa «No dependencies in Dependencies have newer versions», pero en «Dependency Management» propone 917 líneas con versiones posteriores (`logback-classic`/`logback-core 1.6.6 -> 1.6.8`, `jackson-databind 2.21.8 -> 2.23.1`, `tools.jackson.core:jackson-databind 3.1.8 -> 3.3.1`, etc.). OSV sobre los 101 artefactos del árbol resuelto: 0 avisos. El padre 4.2.0 es la última versión. HIST-004 no cambia `backend/pom.xml` (`DESIGN-004.md:34-38` excluye `pom.xml` y versiones) | Planificar la actualización del BOM/parches en una historia aparte; no es bloqueante ni pertenece a HIST-004 | Abierto |

No hay vulnerabilidades Críticas, Altas ni Medias abiertas. Los hallazgos heredados SEC-002 y
SEC-003 de SECURITY-002 quedan cerrados según la tabla anterior; SEC-001 (Media) y SEC-004 (Baja) de
SECURITY-002 ya se cerraron en SECURITY-003.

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
positivo de 8 avisos; `No issues found` en la imagen runtime endurecida según E0 aportado por la
persona y válido para los artefactos del commit revisado; SonarQube: 0 vulnerabilidades y Quality Gate
`OK`), no hay secretos hardcodeados ni credenciales expuestas, y no hay datos sensibles en logs ni en
respuestas de error. CA1 se acredita por lectura (`backend/.dockerignore:12-14`) y CA2/CA3 por la
evidencia E0 (`git rev-parse HEAD` coincidente en artefactos, sin `FromAsCasing`, `No issues found`).
El único hallazgo (SEC-001, Baja, dependencias del BOM desactualizadas sin vulnerabilidad conocida) se
registra y se evalúa en Review; no bloquea. La autenticación y autorización de usuarios están
excluidas por diseño (`DESIGN-001.md:63,168`; `DESIGN-004.md:34-38`), registrado como riesgo aceptado.
Esta es la iteración 1 de 3.

## Plan de remediación

- **SEC-001 (Baja):** planificar en un cambio aparte la actualización del padre Spring Boot/BOM o de
  los parches que gestiona cuando exista una historia que lo cubra; no pertenece al alcance de
  HIST-004 y no hay vulnerabilidad conocida que lo haga urgente.
- **Riesgo aceptado (diseño):** mantener la limitación de `*.env` a la raíz del contexto (RSK-043) y
  la exclusión de seguridad de usuarios mientras no cambie el alcance; reevaluar en una historia
  futura si se requiere `**/*.env` o endpoints con datos.
- **DevOps Fase B / Documentation:** citar `docs/evidence/E0-HIST-004.md` y esta revisión al emitir
  DEPLOYMENT-004 y actualizar `docs/operations/despliegue.md` según DESIGN-004 §3 y ADR-006.
- **Sin acciones bloqueantes para HIST-004.** Security no devuelve el Loop a ningún Harness.
