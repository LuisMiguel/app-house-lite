# SECURITY-007

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | SECURITY-007 |
| Loop | Feature |
| Elemento de origen | HIST-007 — Reproducibilidad del build (Maven Wrapper) (`docs/backlog/HIST-007.md`) |
| DESIGN | DESIGN-007 |
| Pull Request / rama | PR #11 (`feature/hist-007-maven-wrapper` → `master`) |
| Commit revisado | `8f38c7652caa92a33e25f4fa900327e12057b906` (`8f38c76 docs: sync PR 11 metadata in DESIGN-007 and ADR-008 (HIST-007)`) |
| Iteración | 1 |
| Fecha | 2026-12-17 |

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Security |
|---|---|---|---|
| 1 | 2026-12-17 | Primera ejecución de Security para HIST-007 tras `VALIDATION-007` iteración 1 (Aprobado). Revisión del commit `8f38c76` (incluye la implementación `183d92f` y la sincronización no sustantiva de metadatos de PR en `DESIGN-007`/`ADR-008`) | **Aprobado**: sin vulnerabilidades críticas, secretos hardcodeados, credenciales expuestas ni datos sensibles en logs; 101 artefactos Maven sin avisos OSV (control positivo con 8 avisos); consultas OSV de Maven 3.9.16 y wrapper 3.3.2 sin avisos; sin cambios en `pom.xml`, código de aplicación, configuración ni despliegue; dos hallazgos abiertos de severidad Baja (SEC-001, SEC-002), no bloqueantes |

Entradas: `DESIGN-007` (iteración 1, aprobada 2026-12-17), `ADR-008`, `VALIDATION-007` (iteración 1,
Aprobado, medida sobre `183d92f`) y ausencia de evidencia de persona para HIST-007.

Alcance evaluado: `git diff --stat master..HEAD` devuelve 9 ficheros (`backend/.mvn/wrapper/maven-wrapper.properties`,
`backend/.gitignore`, `backend/README.md`, `backend/mvnw`, `backend/mvnw.cmd`, `.gitattributes`,
`docs/design/DESIGN-007.md`, `docs/adr/ADR-008.md`, `docs/reports/VALIDATION-007.md`).
`git diff --stat master..HEAD -- backend/pom.xml backend/Dockerfile docker-compose.yml backend/src frontend docs/api`
está vacío (0 bytes), por lo que no hay cambios en dependencias declaradas, código de aplicación,
configuración de la aplicación, pruebas, API ni despliegue. El único cambio posterior a la validación
es `8f38c76`, declarado no sustantivo en `DESIGN-007.md:411-417` (metadatos de PR #11 en
`DESIGN-007`/`ADR-008`). Árbol de trabajo con un único untracked ajeno y no versionado:
`docs/backlog/HIST-008.md` (`git status --porcelain`).

### Evidencia aportada por la persona

No existe `docs/evidence/E0-HIST-007.md` ni `docs/evidence/E1-HIST-007.md` (`ls docs/evidence/` →
`E0-HIST-002.md`, `E0-HIST-003.md`, `E0-HIST-004.md`, `E1-HIST-002.md`). Es coherente con
`DESIGN-007.md:273-277` (ningún paso del Loop requiere Docker; no hay evidencia obligatoria que
aportar). No hay commit E1 que contrastar ni evidencia que citar o estimar.

### Hallazgos abiertos de iteraciones anteriores

No hay iteraciones anteriores de `SECURITY` para HIST-007.

## Resumen

Revisión de seguridad de HIST-007 sobre `8f38c76` (rama `feature/hist-007-maven-wrapper`, PR #11).
El cambio versiona el Maven Wrapper 3.3.2 `only-script` con Maven 3.9.16 en `backend/` (`mvnw`,
`mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`), ajusta `backend/.gitignore` y `.gitattributes`
y actualiza `backend/README.md`. No modifica `backend/pom.xml`, `Dockerfile`, `docker-compose.yml`,
código de aplicación, pruebas, configuración ni `frontend/`.

**Resultado: Aprobado.** No hay secretos hardcodeados, credenciales expuestas ni datos sensibles en
logs; la `distributionUrl` del wrapper es HTTPS hacia `repo.maven.apache.org` con la versión exacta
3.9.16. Los 101 artefactos Maven del árbol resuelto (incluidas transitivas) no tienen avisos en OSV,
y las consultas objetivo de Maven 3.9.16 y wrapper 3.3.2 devuelven `{}` (consulta de control positiva
con 8 avisos para `log4j-core` 2.14.1). No hay dependencias directas desactualizadas; se registran dos
hallazgos abiertos de severidad Baja (SEC-001: ausencia de `distributionSha256Sum`; SEC-002: versiones
gestionadas por el BOM del padre con actualizaciones disponibles, heredado de SECURITY-006). No se
cumple ninguna condición de bloqueo del Quality Gate de `security.md`.

## Revisión realizada

### Autenticación

**No aplica por diseño; sin cambios en HIST-007.** HIST-007 no modifica código, configuración de
aplicación ni dependencias (`git diff --stat master..HEAD -- backend/src frontend` vacío). La
seguridad de usuarios está excluida del alcance del proyecto (`docs/design/DESIGN-001.md:63`:
«Seguridad de usuarios (autenticación/autorización); el endpoint es público por diseño»;
`DESIGN-001.md:168`: «Autenticación | Ninguna (seguridad de usuarios excluida del alcance)»), riesgo
aceptado heredado de HIST-001/HIST-002. No hay dependencia `spring-security` en `backend/pom.xml`
(`grep -n "spring-security" backend/pom.xml` sin coincidencias). El único recurso funcional sigue
siendo `GET /api/v1/ping` (`backend/src/main/java/com/apphouse/ping/api/PingController.java:18-20`),
público por diseño. No se crea hallazgo.

El cambio introduce una superficie de build (descarga de la distribución Maven desde
`repo.maven.apache.org`) sin credenciales, autenticación ni datos; se revisa en los apartados de
secretos y dependencias.

### Autorización

**No aplica por diseño; sin cambios en HIST-007.** No se añaden endpoints, rutas ni identidades
(diff vacío en `backend/` y `frontend/`). La superficie expuesta vigente se limita a
`GET /api/v1/ping`, `/actuator/health` y `/actuator/health/readiness`
(`backend/src/main/resources/application.yml:8-16`), y el `/error` centralizado. Actuator expone solo
`health,info` (`application.yml:12`) y springdoc está deshabilitado por defecto
(`application.yml:18-23`). SonarQube (`/api/issues/search?componentKeys=app-house-backend&resolved=false`)
devuelve `total: 0`; su único hotspot (`java:S3752`, `ApiErrorController.java:38`) está
`REVIEWED`/`SAFE` (1 hotspot total, 0 pendientes). No se crea hallazgo.

### Gestión de secretos

Búsquedas ejecutadas en esta revisión:

```bash
# Ficheros tocados y nuevos de HIST-007 (HEAD), excluido el propio informe
git grep -n -i -E '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key|-----BEGIN|ghp_|github_pat_|sk-|AKIA|client_secret)' HEAD -- \
  .gitattributes backend/.gitignore backend/.mvn/wrapper/maven-wrapper.properties \
  backend/README.md backend/mvnw backend/mvnw.cmd docs/design/DESIGN-007.md \
  docs/adr/ADR-008.md docs/reports/VALIDATION-007.md
# -> referencias a variables de entorno del script oficial del wrapper (MVNW_USERNAME/MVNW_PASSWORD,
#    backend/mvnw:28,146,186-188,204-206 y backend/mvnw.cmd:26,42,117-118), texto explicativo
#    ("No hay credenciales ni secretos en la configuración", backend/README.md:72), nombres de
#    variable citados en documentación (SONAR_TOKEN, VALIDATION-007.md:82) y falsos positivos de
#    RSK-* por el patrón «sk-»; ninguna credencial ni valor hardcodeado

# Líneas añadidas del diff de README con términos sensibles
git diff master..HEAD -- backend/README.md | grep -iE '^\+.*(password|secret|token|key|credential)'
# -> sin coincidencias

# Búsqueda de secretos de alta confianza en todo el repositorio
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (exit 1)

git ls-files | grep -E '(^|/)\.env$'
# -> sin salida (ningún .env versionado; exit 1)
```

`backend/.mvn/wrapper/maven-wrapper.properties:17-19` contiene únicamente `wrapperVersion=3.3.2`,
`distributionType=only-script` y
`distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.16/apache-maven-3.9.16-bin.zip`;
sin usuario, contraseña, token ni checksum (`distributionSha256Sum` ausente, SEC-001). Las únicas URL
en los scripts son la licencia Apache (`http://www.apache.org/licenses/LICENSE-2.0`, en comentario) y
la URL de descarga anterior. Los scripts `backend/mvnw` y `backend/mvnw.cmd` son los scripts oficiales
del wrapper 3.3.2 y solo leen credenciales opcionales de variables de entorno
(`MVNW_USERNAME`/`MVNW_PASSWORD`), sin valores por defecto. Conclusión: **sin secretos hardcodeados ni
credenciales expuestas**.

### Dependencias

| Tipo | Herramienta y comando | Resultado |
|------|-----------------------|-----------|
| Vulnerables (Maven) | `./mvnw -B -o dependency:tree -DoutputFile=target/tree-hist007.txt` en `backend/` (102 líneas: raíz + **101 artefactos** de terceros, incluidas transitivas y alcance `test`) + `POST https://api.osv.dev/v1/querybatch` (ecosistema `Maven`) sobre los 101 artefactos | **0 paquetes con avisos** (101 consultas, 101 resultados). Consulta de control `org.apache.logging.log4j:log4j-core` 2.14.1 → HTTP 200 con **8 avisos** (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`, `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, `GHSA-jfh8-c2jp-5v3q`, `GHSA-p6xc-xr62-6r2g`, `GHSA-vc5p-v9hr-52mj`), por lo que el resultado vacío no es un fallo de la API. Consultas objetivo: `org.apache.maven:maven-core` `3.9.16`, `org.apache.maven:apache-maven` `3.9.16`, `org.apache.maven.plugins:maven-wrapper-plugin` `3.3.2` y `org.apache.maven.wrapper:maven-wrapper` `3.3.2` → todas `{}` HTTP 200. No se ejecutó `org.owasp:dependency-check-maven:check`; se usa OSV, alternativa admitida por el procedimiento del Harness |
| Desactualizadas (sin vulnerabilidad conocida: severidad Media o Baja) | `./mvnw -B -o versions:display-dependency-updates` y `./mvnw -B -o versions:display-parent-updates` en `backend/` (2026-12-17) | **«No dependencies in Dependencies have newer versions.»** (`target/ver-hist007.txt:9`); en «Dependency Management» (BOM del padre Spring Boot 4.2.0, en su mayoría no presentes en el árbol resuelto) **918 líneas** con `->` (p. ej. `logback-classic`/`logback-core 1.6.6 -> 1.6.8`, `jackson-databind 2.21.8 -> 2.23.1`); padre `spring-boot-starter-parent 4.2.0`: «The parent project is the latest version» → **SEC-002 (Baja, heredado)** |

`backend/pom.xml` no cambia en HIST-007 (`git diff --stat master..HEAD -- backend/pom.xml` vacío), por
lo que el árbol de dependencias es el mismo que validó HIST-006 (`SECURITY-006`). Nota OSV: `{}` no
acredita la existencia del artefacto; la descarga y resolución real de Maven 3.9.16 está acreditada en
`VALIDATION-007` con `./mvnw -v` (`Apache Maven 3.9.16`) y `./mvnw -B clean verify` (`BUILD SUCCESS`),
y en esta revisión `./mvnw -B -o dependency:tree` termina en `BUILD SUCCESS` con Maven 3.9.16.

### Validaciones de entrada

**Sin hallazgo.** HIST-007 no añade ni modifica endpoints (`git diff --stat master..HEAD -- backend/src`
vacío). El único endpoint (`GET /api/v1/ping`, sin cuerpo ni parámetros) no requiere validación de
entrada. La infraestructura de validación está presente: dependencia
`spring-boot-starter-validation` (`backend/pom.xml:33-36`) y `GlobalExceptionHandler` maneja
`MethodArgumentNotValidException` y `ConstraintViolationException` con `400 VALIDATION_ERROR`
(`backend/src/main/java/com/apphouse/shared/api/error/GlobalExceptionHandler.java:45-69`).

### Exposición de datos y logs

**Sin hallazgo.** Sin cambios en configuración ni código. Actuator expone solo `health,info`
(`application.yml:8-12`) y springdoc está deshabilitado por defecto (`application.yml:18-23`), por lo
que no se publica OpenAPI/Swagger en el perfil por defecto. `GlobalExceptionHandler` registra solo la
URI y la excepción en el log del servidor (`GlobalExceptionHandler.java:92`) y devuelve mensajes fijos
sin traza ni mensajes internos (`GlobalExceptionHandler.java:93`, `:106`). `ApiErrorController` no
registra nada y devuelve `ErrorResponse` con mensajes fijos (`ApiErrorController.java:47-54`, `:77-83`).
SonarQube: `0` issues y `0` vulnerabilidades. El `README` actualizado no contiene datos sensibles ni
comandos con credenciales. Conclusión: **sin datos sensibles en logs ni en respuestas de error**.

### Gestión centralizada de errores

| Capa | Resultado |
|------|-----------|
| Backend (`@RestControllerAdvice`) | **OK.** `GlobalExceptionHandler` está anotado con `@RestControllerAdvice` (`GlobalExceptionHandler.java:26`) y cubre 400 (validación y petición mal formada, `:45-69`), 404 (`:71-75`), 405 (`:77-81`), 415 (`:83-88`) y 500 (`:90-94`) con mensajes fijos. El `/error` fuera del advice se centraliza en `ApiErrorController` con el mismo contrato `ErrorResponse` (`ApiErrorController.java:35-54`). Sin cambios en HIST-007 |
| Frontend (HTTP Interceptor y ErrorHandler) | **N/A.** `frontend/` solo contiene `frontend/.gitkeep` (`find frontend -type f`); no hay código Angular que revisar |

## Vulnerabilidades

| ID | Severidad | Descripción | Acción | Estado |
|----|----|----|----|----|
| SEC-001 | Baja | **Distribución Maven sin checksum fijado.** `backend/.mvn/wrapper/maven-wrapper.properties:19` fija `distributionUrl` HTTPS a `repo.maven.apache.org/.../apache-maven-3.9.16-bin.zip`, pero no declara `distributionSha256Sum` (el script `backend/mvnw:222-244` lo soportaría). Ello impide validar la integridad del zip descargado en la primera ejecución. Riesgo RSK-081 (Baja) de `DESIGN-007.md:351` | Si se dispone del SHA-256 oficial de `apache-maven-3.9.16-bin.zip`, añadirlo como `distributionSha256Sum` en el properties sin cambiar el diseño; si no, mantener como recomendación | Abierto |
| SEC-002 | Baja | Dependencias **desactualizadas sin vulnerabilidad conocida** gestionadas por el BOM del padre `spring-boot-starter-parent 4.2.0` (heredado de SECURITY-006): `./mvnw -B -o versions:display-dependency-updates` informa «No dependencies in Dependencies have newer versions.», pero en «Dependency Management» propone 918 líneas con versiones posteriores (`logback-classic`/`logback-core 1.6.6 -> 1.6.8`, `jackson-databind 2.21.8 -> 2.23.1`, etc.); `versions:display-parent-updates`: el padre 4.2.0 es la última versión; OSV sobre los 101 artefactos del árbol resuelto: 0 avisos. HIST-007 no cambia `backend/pom.xml` (`DESIGN-007.md:86-87` excluye cambios en `pom.xml`) | Planificar la actualización del BOM/parches en una historia aparte; no es bloqueante ni pertenece a HIST-007 | Abierto |

## Hallazgos

| Severidad | Cantidad |
|------------|------------|
| Críticos | 0 |
| Altos | 0 |
| Medios | 0 |
| Bajos | 2 (SEC-001, SEC-002; ambos no bloqueantes) |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen las condiciones del Quality Gate de `security.md` — sin vulnerabilidades
críticas ni altas, sin secretos hardcodeados, sin exposición de credenciales y sin datos sensibles en
logs. Los 101 artefactos Maven del árbol resuelto no presentan avisos OSV (control positivo con 8
avisos) y las versiones fijadas del wrapper/Maven tampoco; no hay dependencias directas
desactualizadas. La `distributionUrl` usa HTTPS y la versión exacta 3.9.16; la gestión centralizada de
errores, actuadores y springdoc no cambian respecto a la revisión vigente de HIST-002/HIST-006. Los
dos hallazgos abiertos son de severidad Baja (SEC-001, SEC-002), se registran y se evalúan en Review
sin bloquear este Harness. La valoración global y la decisión final corresponden a Review.

## Plan de remediación

- **SEC-001 (Baja):** valorar añadir `distributionSha256Sum` con el checksum SHA-256 oficial de
  `apache-maven-3.9.16-bin.zip` en `backend/.mvn/wrapper/maven-wrapper.properties` (no forma parte de
  los CA1–CA3 y no bloquea).
- **SEC-002 (Baja):** planificar en un cambio aparte la actualización del padre Spring Boot/BOM o los
  parches gestionados; no pertenece a HIST-007 ni bloquea.
- **Sin acciones de seguridad bloqueantes para HIST-007:** continuar el Loop según `DESIGN-007`
  (Documentation → DevOps → Review).
