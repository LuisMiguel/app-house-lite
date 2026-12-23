# SECURITY-002

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | SECURITY-002 |
| Loop | Feature |
| Elemento de origen | HIST-002 — Despliegue del backend (`docs/backlog/HIST-002.md`) |
| Pull Request / rama | No existe PR. Rama `feature/HIST-002-deployment` (sin upstream) |
| Commit revisado | `c69b66762c1aa99942ee1a1e71a19ee82b2eb950` (`c69b667 docs: add health log to E1 (HIST-002)`). Los artefactos evaluados son idénticos a `dca4bdd543b4a0f7fd3028966342e35a117f9b45`, commit sobre el que se ejecutó la evidencia E1 |
| Iteración | 1 |
| Fecha | 2026-12-13 |

Entradas: DESIGN-002 (iteración 8, aprobada el 2026-12-13), ADR-002 y ADR-004, VALIDATION-002
(iteración 3, Aprobada) y la evidencia aportada por la persona `docs/evidence/E0-HIST-002.md` y
`docs/evidence/E1-HIST-002.md`. El cambio es exclusivamente de operación: no modifica
`backend/src/**`, `backend/pom.xml` ni `frontend/` (`git diff --stat master..HEAD -- backend/src
backend/pom.xml frontend` vacío).

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado |
|---|---|---|---|
| 1 | 2026-12-13 | Primera revisión de seguridad de HIST-002, tras VALIDATION-002 iteración 3 (Aprobada) | **Aprobada**: sin vulnerabilidades críticas en el artefacto desplegado, sin secretos y sin datos sensibles en logs; SEC-001 a SEC-004 (Media/Baja, no bloqueantes) |

## Resumen

Revisión de seguridad de los artefactos de despliegue de HIST-002 (`backend/Dockerfile`,
`backend/.dockerignore`, `docker-compose.yml`, `.env.example`, `.gitattributes`, `.gitignore`) y de la
imagen final que se despliega. **Resultado: Aprobado.** No hay secretos hardcodeados, no hay
credenciales expuestas, no hay datos sensibles en logs y la imagen final
(`app-house-backend:0.1.0`) no presenta vulnerabilidades conocidas según OSV
(`No issues found`, aportado por la persona en E1). Las dependencias Maven del árbol real
(101 artefactos, incluidas transitivas y de test) no tienen avisos en OSV (consulta ejecutada en esta
revisión, con consulta de control positiva). La imagen de **build** (`maven:3.9.16-eclipse-temurin-21`)
sí arrastra 2 críticas y 30 altas en E0, pero **no forma parte de la imagen desplegada** y el diseño
aprobado (ADR-004) la clasifica como informativa; se registra como riesgo aceptado.

La autenticación y autorización de usuarios están fuera del alcance por diseño (HIST-001, heredado por
HIST-002, que no toca código), y el contenedor aplica endurecimiento (usuario no root, raíz de solo
lectura, `cap_drop: ALL`, `no-new-privileges`, publicación en `127.0.0.1`).

Quedan cuatro hallazgos no bloqueantes: una dependencia directa desactualizada sin CVE conocido
(SEC-001, Media), la falta de commit declarado en E0-bis (SEC-002, Baja), `.dockerignore` sin exclusión
de `.env` (SEC-003, Baja, defensa en profundidad) y un security hotspot heredado de HIST-001 en
`ApiErrorController` (SEC-004, Baja). Ninguno cumple las condiciones de bloqueo del Quality Gate de
`security.md`.

## Revisión realizada

### Autenticación

**No aplica por diseño; riesgo aceptado.** HIST-002 no modifica código de aplicación y hereda el
alcance de HIST-001, cuyo diseño excluye explícitamente la seguridad de usuarios: «Seguridad de
usuarios (autenticación/autorización); el endpoint es público por diseño»
(`docs/design/DESIGN-001.md:63`) y «Autenticación | Ninguna (seguridad de usuarios excluida del
alcance)» (`docs/design/DESIGN-001.md:168`). Se verificó por lectura que no existe capa de
autenticación: no hay dependencia `spring-security` en `backend/pom.xml` ni configuración de
seguridad en `backend/src/**`. El único recurso funcional es `GET /api/v1/ping`
(`backend/src/main/java/com/apphouse/ping/api/PingController.java:37-39`), que es público por diseño.

Riesgo aceptado citado del diseño; se reabre si en el futuro se añaden endpoints con datos.

### Autorización

**No aplica por diseño; riesgo aceptado.** No hay recursos protegidos ni identidades en el alcance
(heredado de HIST-001, `docs/design/DESIGN-001.md:168`). La superficie expuesta por el despliegue se
limita a: `GET /api/v1/ping`, `GET /actuator/health` y `/actuator/health/readiness`
(`backend/src/main/resources/application.yml:8-16`), y el `/error` centralizado. Actuator expone solo
`health,info` (`application.yml:12`) y springdoc está deshabilitado por defecto
(`application.yml:21,23`). El único puerto publicado por defecto es
`${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (`docker-compose.yml:9-10`), atado a
`127.0.0.1` por defecto. No se crea hallazgo de autorización.

### Gestión de secretos

Búsqueda real ejecutada en esta revisión, en la raíz del repositorio, excluyendo `.git`, `target` y
`node_modules`:

```bash
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9]{20,}' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (exit 1)

grep -InE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore
# -> sin coincidencias (exit 1)

git ls-files | grep -E '(^|/)\.env$'   # -> sin salida: ningún .env versionado
git check-ignore -v .env               # -> .gitignore:4:.env  (excluido)
```

`backend/Dockerfile` no contiene instrucciones `ARG` ni `ENV` (`grep -nE '^(ARG|ENV)'` sin salida); no
copia `.env` (solo `pom.xml`, `src/` y el jar: líneas 14, 18, 35). `docker-compose.yml` solo declara
`SERVER_PORT` y `JAVA_TOOL_OPTIONS: ""` (líneas 12-13) y `.env.example` únicamente variables no
sensibles (`APP_BIND_ADDR`, `APP_HOST_PORT`, `APP_IMAGE_TAG`, `JAVA_TOOL_OPTIONS`). `.env` está ignorado
por Git (`.gitignore:4`).

Salida de E1 aportada por la persona: `docker compose config` no muestra secretos (solo las dos
variables anteriores) y `docker history --no-trunc` no revela credenciales ni `ARG`/`ENV` sensibles
(E1-HIST-002, pasos 8). Conclusión: **sin secretos hardcodeados ni credenciales expuestas**.

### Dependencias

| Tipo | Herramienta y comando | Resultado |
|------|-----------------------|-----------|
| Vulnerables (Maven) | `mvn -B dependency:tree` (102 entradas, incluida la raíz; 101 artefactos de terceros, con transitivas y test) + `POST https://api.osv.dev/v1/querybatch` (ecosistema `Maven`), ejecutado en esta revisión el 2026-12-13 | **0 paquetes con avisos** (101 consultas, 101 resultados). Consulta de control `org.apache.logging.log4j:log4j-core` 2.14.1 → HTTP 200 con avisos (`GHSA-3pxv-7cmr-fjr4`, entre otros), por lo que el resultado vacío no es un fallo de la API |
| Vulnerables (imágenes de contenedor) | Aportado por la persona: `osv-scanner 2.7.1` (osv-scalibr 0.5.3) en `docs/evidence/E0-HIST-002.md` (bases) y `docs/evidence/E1-HIST-002.md` (imagen final) | Imagen final `app-house-backend:0.1.0`: **`No issues found`** (criterio duro ADR-004). Runtime endurecida `app-house-backend:runtime-hardened`: **`No issues found`** (E0-bis). Base runtime sin endurecer: 31 avisos (1 crítica, 14 altas), corregidos por `apk upgrade` (Dockerfile:27). Imagen de **build**: 115 avisos (2 críticas, 30 altas), **informativa** porque no se despliega (ADR-004; ver «Riesgo aceptado») |
| Desactualizadas (sin vulnerabilidad conocida) | `mvn -B versions:display-dependency-updates` (ejecutado en esta revisión) y `mvn -B versions:display-parent-updates` | En «Dependencies»: **1** actualización disponible, `org.springdoc:springdoc-openapi-starter-webmvc-ui 3.2.1 -> 3.3.0`. En «Dependency Management» (versiones gestionadas por el BOM de Spring Boot, en su mayoría no presentes en el árbol resuelto): 916 líneas con `->` (p. ej. `logback-core 1.6.6 -> 1.6.8`). Padre `spring-boot-starter-parent`: **4.2.0, ya es la última versión** |

No se pudo ejecutar `org.owasp:dependency-check-maven:check` (requiere base de datos NVD y clave); se
sustituye por la API de OSV, alternativa admitida por el procedimiento del Harness. El análisis de
dependencias cubre el árbol completo de Maven, incluidas transitivas y alcance `test`.

### Validaciones de entrada

**Sin hallazgo.** HIST-002 no añade ni modifica endpoints. El único endpoint (`GET /api/v1/ping`, sin
cuerpo ni parámetros) no requiere validación de entrada. La infraestructura de validación está
presente: dependencia `spring-boot-starter-validation` (`backend/pom.xml:33-36`) y
`GlobalExceptionHandler` maneja `MethodArgumentNotValidException` y `ConstraintViolationException` con
`400 VALIDATION_ERROR` (`backend/src/main/java/com/apphouse/shared/api/error/GlobalExceptionHandler.java:45-63`).
La validación con `@Valid` está ejercitada en pruebas
(`backend/src/test/java/com/apphouse/shared/api/error/GlobalExceptionHandlerTest.java:114,145`).

### Exposición de datos y logs

**Sin hallazgo.** La configuración de Actuator limita la exposición a `health,info`
(`backend/src/main/resources/application.yml:8-12`) y springdoc está deshabilitado por defecto
(`application.yml:21,23`), por lo que no se publica OpenAPI/Swagger. El endpoint de ping devuelve solo
`{"status":"ok"}` y readiness `{"status":"UP"}` (E1, paso 5, aportado por la persona).

Errores: `GlobalExceptionHandler` registra únicamente la URI y la traza en el log del servidor
(`GlobalExceptionHandler.java:92`) y devuelve mensajes fijos sin traza ni mensajes internos
(`GlobalExceptionHandler.java:94`). `ApiErrorController` no registra nada y devuelve `ErrorResponse`
sin Whitelabel ni traza (`ApiErrorController.java:27-38`). Los logs del contenedor volcados en E1
(paso 6) solo contienen el arranque de Spring Boot y las trazas de inicialización, sin credenciales ni
PII. Conclusión: **sin datos sensibles en logs ni en respuestas de error**.

### Gestión centralizada de errores

| Capa | Resultado |
|------|-----------|
| Backend (`@RestControllerAdvice`) | **OK.** `GlobalExceptionHandler` está anotado con `@RestControllerAdvice` (`GlobalExceptionHandler.java:26`) y cubre 400 (validación y petición mal formada), 404, 405, 415 y 500 con mensajes fijos (`GlobalExceptionHandler.java:45-95`). El `/error` fuera del advice se centraliza en `ApiErrorController` con el mismo contrato `ErrorResponse` (`ApiErrorController.java:27-38`). Sin cambios en HIST-002 |
| Frontend (HTTP Interceptor y ErrorHandler) | **N/A.** HIST-002 excluye `frontend/` y el directorio solo contiene `frontend/.gitkeep` (`find frontend -type f` → 1 fichero); no hay código Angular que revisar |

## Vulnerabilidades

| ID | Severidad | Descripción | Acción | Estado |
|----|----|----|----|----|
| SEC-001 | Media | Dependencia directa desactualizada sin vulnerabilidad conocida: `org.springdoc:springdoc-openapi-starter-webmvc-ui 3.2.1 -> 3.3.0` (`mvn versions:display-dependency-updates`). OSV no reporta avisos para 3.2.1. El bloque «Dependency Management» muestra además parches posteriores de artefactos gestionados por el BOM (p. ej. `logback-core 1.6.6 -> 1.6.8`); el padre Spring Boot 4.2.0 ya es la última versión | Actualizar springdoc a 3.3.0 en un cambio aparte de HIST-002 (no modifica el despliegue); los parches gestionados por el BOM se resuelven al actualizar Spring Boot | Abierto |
| SEC-002 | Baja | La evidencia E0-bis **no declara el commit del repositorio** construido y se generó sobre una revisión intermedia del `Dockerfile`: su log muestra `FromAsCasing: 'as' and 'FROM' ... (line 23)` (E0-HIST-002, línea 385), mientras el `Dockerfile` actual usa `AS runtime` en la línea 23. La diferencia es solo de nomenclatura de etapa y no altera el resultado (`No issues found`), y el criterio duro queda acreditado por la imagen final de E1 sobre `dca4bdd` (artefactos idénticos a `HEAD`) | En la próxima ejecución de E0-bis, declarar `git rev-parse HEAD` y construirlo sobre los artefactos versionados | Abierto |
| SEC-003 | Baja | `backend/.dockerignore` no excluye `.env` ni `*.env` del contexto de build (líneas 1-10). No hay exposición real: el `Dockerfile` no copia `.env` (solo `pom.xml`, `src/` y el jar) y `.env` está ignorado por Git (`.gitignore:4`); es una recomendación de defensa en profundidad | Añadir `.env` y `*.env` a `backend/.dockerignore` | Abierto |
| SEC-004 | Baja (heredado) | Security hotspot de SonarQube `java:S3752` en `ApiErrorController.java:27`: `@RequestMapping("/error")` sin método HTTP restringe cualquier verbo y mantiene el Quality Gate de SonarQube en `ERROR` (`new_security_hotspots_reviewed = 0`). **No lo introduce HIST-002** (sin cambios Java); ya estaba abierto como SEC-009 en SECURITY-001 y VAL-005 en VALIDATION-002. En esta revisión la API de SonarQube devolvió `401` con el token del entorno (`curl /api/hotspots/search` → HTTP 401), por lo que se cita el estado registrado por Validation. SonarQube no reporta vulnerabilidades (0 issues) | Marcar el hotspot como «Safe» con justificación o restringir el mapeo sin romper el despacho de error; coordinar con VAL-005 | Abierto |

### Riesgo aceptado: vulnerabilidades de la imagen de build

La imagen de la etapa **build** (`maven:3.9.16-eclipse-temurin-21`) presenta 115 avisos (2 críticas,
30 altas) en E0 (`docs/evidence/E0-HIST-002.md:312-314`). No forma parte de la imagen final
(multi-stage: la etapa runtime solo copia el jar, `Dockerfile:35`), no se publica y no se ejecuta en
producción. DESIGN-002 (iteración 3) y **ADR-004**, aprobados, fijan el criterio duro sobre la imagen
final y la runtime endurecida y clasifican la imagen de build como **informativa**
(`docs/design/DESIGN-002.md:357-364`). La imagen final y la runtime endurecida dan
`No issues found`. Se registra como riesgo aceptado por diseño; si el criterio se aplicara a la imagen
de build, sería bloqueante, por lo que se deja constancia explícita para Review.

## Hallazgos

| Severidad | Cantidad |
|------------|------------|
| Críticos | 0 |
| Altos | 0 |
| Medios | 1 (SEC-001) |
| Bajos | 3 (SEC-002, SEC-003, SEC-004) |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen las condiciones del Quality Gate de `security.md` — sin vulnerabilidades
críticas en el artefacto desplegado (OSV: 0 avisos en 101 artefactos Maven; imagen final y runtime
endurecida `No issues found`), sin secretos hardcodeados (búsquedas sin coincidencias, `Dockerfile`
sin `ARG`/`ENV`, `.env` ignorado por Git, `docker compose config` y `docker history` sin secretos),
sin exposición de credenciales y sin datos sensibles en logs. Los cuatro hallazgos abiertos son Media
o Baja y no bloquean este Harness; su valoración global corresponde a Review.

## Plan de remediación

- **SEC-001 (Media):** actualizar `springdoc-openapi-starter-webmvc-ui` a 3.3.0 en un cambio de
  dependencias independiente de HIST-002; no requiere cambios en el despliegue.
- **SEC-002 (Baja):** incluir `git rev-parse HEAD` en la próxima evidencia E0-bis y construir la imagen
  endurecida sobre los artefactos versionados.
- **SEC-003 (Baja):** añadir `.env` y `*.env` a `backend/.dockerignore`.
- **SEC-004 (Baja, heredado):** revisar y marcar como «Safe» el hotspot `java:S3752` de
  `ApiErrorController` en SonarQube, o restringir el método del mapeo; coordinar con VAL-005.
- **Riesgo aceptado:** mantener la clasificación de la imagen de build como informativa según ADR-004 y
  reevaluarla si en el futuro se publica o se ejecuta en algún entorno.

## Anexo: comprobación de la evidencia aportada por la persona

Este entorno no dispone de Docker, Docker Compose ni `osv-scanner` (`command -v docker`,
`command -v docker-compose`, `command -v osv-scanner` sin salida), por lo que los resultados de
imágenes se citan de E0/E1 como **aportados por la persona** (regla 12 de `AGENTS.md`): no se
reproducen, completan ni estiman aquí.

E1 declara tres ejecuciones. Comprobación del commit declarado frente a `HEAD`, limitada a los
artefactos evaluados (`backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`,
`.env.example`, `.gitattributes`, `.gitignore`):

| Bloque de E1 | `git rev-parse HEAD` declarado | `git diff --stat <commit>..HEAD -- <artefactos>` |
|---|---|---|
| Pasos 0–9 (ejecución completa, iteración 8) | `dca4bdd543b4a0f7fd3028966342e35a117f9b45` | **vacío** |
| Repetición de recuperación | `4e3dc963177caff74bc5948e3cf43463fe0f827d` | **vacío** |
| Pasos 0–9 (primera ejecución) | `4de421c0e7f037f2fe88425bbf71ec2168f42674` | **vacío** |

`git diff --name-status dca4bdd..HEAD` solo muestra `docs/design/DESIGN-002.md`,
`docs/evidence/E1-HIST-002.md` y `docs/reports/VALIDATION-002.md`; ningún artefacto del cambio. Por
tanto, **la evidencia E1 es válida para los artefactos evaluados**. E0 declara
`Commit: 7dbc2199f0be7928b9bb5b6a5da2f4ed4d2b5f76`, que no contiene artefactos de despliegue; sus
resultados OSV se refieren a imágenes identificadas por digest (ver SEC-002 y VAL-006 de
VALIDATION-002).
