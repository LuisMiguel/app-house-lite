# SECURITY-001

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | SECURITY-001 |
| Loop | Feature |
| Elemento de origen | HIST-001 — Esqueleto del backend (`docs/backlog/HIST-001.md`) |
| Pull Request / rama | No existe PR (bloqueo de proceso VAL-003: falta de credenciales para publicar la rama). Rama `feature/HIST-001-backend-skeleton` |
| Commit revisado | `35bd07d8760d91ee0028826e93518719cf5b1882` (`35bd07d docs: align DESIGN-001 with Spring Boot 4.2 platform (HIST-001)`) |
| Iteración | 2 |
| Fecha | 2026-12-09 |

Entradas: DESIGN-001 (iteración 3, aprobada el 2026-12-09), ADR-001 y VALIDATION-001 (iteración 3,
aprobada). El código revisado es el validado en `35bd07d`; el único fichero sin commitear es
`docs/reports/VALIDATION-001.md` (este informe de iteración 3 y el actual).

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado |
|---|---|---|---|
| 1 | 2026-12-09 | Revisión inicial sobre `f0d7830` | **Rechazada**: 9 avisos críticos en Tomcat 10.1.40 (SEC-001) y Spring MVC 6.2.6 (SEC-002); retorno a Development |
| 2 | 2026-12-09 | Actualización de plataforma aprobada (Boot 4.2.x) | **Aprobada** (este informe): OSV sin avisos en el árbol nuevo; SEC-007/SEC-008 corregidos |

## Resumen

Revisión de seguridad del backend de HIST-001 sobre el commit `35bd07d`, tras la actualización de
plataforma de la iteración 3. Alcance: solo backend (HIST-001 excluye frontend).

**Resultado: Aprobado.** No quedan vulnerabilidades críticas ni altas en el árbol de dependencias
verificado con OSV.dev (17 artefactos de runtime y test, 0 avisos), no hay secretos hardcodeados ni
exposición de credenciales, no se registran datos sensibles en logs, el manejo de errores está
centralizado (`@RestControllerAdvice` + `ApiErrorController` para `/error`), `/v3/api-docs` está
deshabilitado por defecto y Actuator queda limitado a `health,info`.

La evidencia de vulnerabilidades es OSV.dev (consulta por paquete/versión exactos, ejecutada en esta
revisión). Limitaciones declaradas, sin estimación: la API de medidas de SonarQube 9.9.8 devuelve
**401** sin credenciales (el servidor responde `UP` en `/api/system/status`), y OWASP
Dependency-Check no se ejecutó en esta sesión (en la iteración 1 tampoco completó la descarga de
NVD). Debe confirmarse en CI con credenciales o API key.

Queda abierto **SEC-009 (Baja)**: security hotspot de SonarQube en estado `TO_REVIEW` en
`ApiErrorController` (VALIDATION-001, VAL-009). No bloquea el Quality Gate de Security (no es una
vulnerabilidad: SonarQube reporta 0 vulnerabilidades) y debe resolverse antes de Review.

## Revisión realizada

### Autenticación

No hay Spring Security ni código de autenticación (fuera del alcance de HIST-001; verificado por
lectura: `grep -rInE 'Security|authorize|permitAll|@PreAuthorize|@Secured|login|Authentication|Principal'`
en `backend/src/main` → sin coincidencias; `pom.xml` sin `spring-boot-starter-security`). El único
endpoint funcional es `GET /api/v1/ping`, público por diseño, que no identifica usuarios ni devuelve
datos de usuario (`{"status":"ok"}`). El riesgo está **aceptado y documentado** en DESIGN-001. No se
crea hallazgo, siempre que no se añadan endpoints con datos antes de incorporar autenticación.

### Autorización

No existe capa de autorización porque no hay recursos protegidos ni identidades en el alcance. Los
únicos recursos expuestos son el ping público, `/actuator/health`, `/actuator/info`, el índice
`/actuator` y el `/error` centralizado; `/actuator/env` y `/actuator/beans` devuelven 404 (verificado
en ejecución real por VALIDATION-001). La exposición de actuator está limitada por configuración a
`health,info`. No se crea hallazgo de autorización. `/v3/api-docs` ya no se expone por defecto
(SEC-007 cerrado).

### Gestión de secretos

Búsqueda por lectura sobre `backend/` (excluyendo `target/`), sin leer `.env` ni variables de
entorno:

```bash
grep -rInE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' backend --exclude-dir=target
```

Resultado: **sin coincidencias**. Las únicas coincidencias de la búsqueda genérica son texto
explicativo en `backend/README.md` («No hay credenciales ni secretos…») y literales de fixture en
tests (`"secret-resource"`), que no son secretos. `application.yml` y `application-local.yml` no
contienen credenciales; el único valor externo es `${SERVER_PORT:8080}`. En la iteración 1 se
revisó además el historial (`git log -p --all -- backend/`) y no hay ficheros `.env`/`.pem`/`.jks`
ni patrones de alta confianza (AWS `AKIA…`, claves PEM, tokens GitHub/Slack, `sk-…`).

Conclusión: **sin secretos hardcodeados ni credenciales expuestas**. No se crea hallazgo.

### Dependencias

Árbol real confirmado en VALIDATION-001 (`mvn -B dependency:tree`): Spring Boot **4.2.0**, Spring
Framework **7.1.0**, Tomcat embed **11.0.27**, Jackson **3.1.8** (`tools.jackson.core`), springdoc
**3.2.1**, ArchUnit **1.5.1**, JaCoCo **0.8.16**, AssertJ **3.27.7**, Micrometer 1.18.0, Logback-core
1.6.6, Log4j-api 2.26.1, Commons Lang3 3.21.0.

| Tipo | Herramienta y comando | Resultado |
|------|-----------------------|-----------|
| Vulnerables | OSV.dev API (`POST https://api.osv.dev/v1/query`, paquete/versión del árbol real), ejecutado en esta revisión (2026-12-09) | **0 avisos** en los 17 artefactos consultados (runtime y test). HTTP 200 en las 17 consultas |
| Vulnerables (alternativa SonarQube) | `GET http://sonarqube:9000/api/measures/component?component=app-house-backend&metricKeys=vulnerabilities,security_hotspots,...` | Servidor SonarQube 9.9.8 `UP` (`/api/system/status` → 200), pero la API de medidas devuelve **401** sin credenciales. Limitación registrada, sin estimación. VALIDATION-001 sí pudo analizar con el scanner: 0 vulnerabilidades, 0 issues |
| Vulnerables (OWASP) | No ejecutado en esta sesión (sin shell disponible); en iteración 1 no completó NVD | Limitación registrada; sustituir por Dependency-Check con API key en CI |
| Desactualizadas | Contraste con DESIGN-001 iteración 3 y `pom.xml` | Boot 4.2.0, springdoc 3.2.1, ArchUnit 1.5.1, JaCoCo 0.8.16 y AssertJ 3.27.7 instalados; sin desactualizadas relevantes conocidas en el alcance. La excepción a `spring.md` (Boot 3.x) está documentada en DESIGN-001 y amparada por la jerarquía normativa (Security prevalece), pero **debe aprobarse formalmente en Review** (RSK-011) |

Comando de evidencia OSV (repetido por artefacto):

```bash
curl -s -X POST -H 'Content-Type: application/json' \
  -d '{"package":{"name":"org.apache.tomcat.embed:tomcat-embed-core","ecosystem":"Maven"},"version":"11.0.27"}' \
  https://api.osv.dev/v1/query
```

Detalle por artefacto (versiones del árbol real; avisos únicos OSV):

| Artefacto | Versión | Avisos OSV |
|---|---|---:|
| `org.apache.tomcat.embed:tomcat-embed-core` | 11.0.27 | 0 |
| `org.springframework:spring-webmvc` | 7.1.0 | 0 |
| `org.springframework:spring-core` / `spring-context` / `spring-beans` / `spring-web` / `spring-expression` | 7.1.0 | 0 |
| `org.springframework.boot:spring-boot` / `spring-boot-autoconfigure` | 4.2.0 | 0 |
| `org.springdoc:springdoc-openapi-starter-webmvc-ui` | 3.2.1 | 0 |
| `tools.jackson.core:jackson-databind` / `jackson-core` | 3.1.8 | 0 |
| `io.micrometer:micrometer-core` | 1.18.0 | 0 |
| `ch.qos.logback:logback-core` | 1.6.6 | 0 |
| `org.apache.logging.log4j:log4j-api` | 2.26.1 | 0 |
| `org.apache.commons:commons-lang3` | 3.21.0 | 0 |
| `org.assertj:assertj-core` (test) | 3.27.7 | 0 |
| **Total** | — | **0** |

Nota: Tomcat 10.1.58 (citada en la iteración 1 como corrección de SEC-001) seguía afectada por
CVE-2026-65637 según el análisis de Development; la versión instalada 11.0.27 está limpia en OSV.

### Validaciones de entrada

El único endpoint (`GET /api/v1/ping`) no recibe cuerpo, parámetros ni cabeceras de negocio. El DTO
de error (`ErrorResponse`/`ErrorDetail`) solo contiene `code`, `message`, `details`, `timestamp` y
`path`, sin trazas ni mensajes internos. `GlobalExceptionHandler` usa mensajes fijos para
`MALFORMED_REQUEST`, `NOT_FOUND`, `METHOD_NOT_ALLOWED`, `UNSUPPORTED_MEDIA_TYPE` e `INTERNAL_ERROR`;
los detalles de validación solo exponen campo y mensaje de la anotación.

Verificado en ejecución real por VALIDATION-001 (iteración 3): ping 200; `POST`/`PUT` → 405
`METHOD_NOT_ALLOWED`; ruta inexistente → 404 `NOT_FOUND`; `GET /v3/api-docs` por defecto → 404;
`GET /error` → 500 `INTERNAL_ERROR` con `ErrorResponse`, sin traza; `Accept: text/html` en `/error` →
406 sin Whitelabel. 400 malformed, 415 y el 500 sin fuga se verifican con la suite
(`GlobalExceptionHandlerTest`, 7 tests; total 27/27 en verde).

Conclusión: **sin hallazgo**.

### Exposición de datos y logs

`GET /api/v1/ping` devuelve exclusivamente `{"status":"ok"}`. `GlobalExceptionHandler` registra solo
`request.getRequestURI()` y la traza de la excepción no controlada; no registra cuerpos, cabeceras de
autenticación, credenciales ni PII. `ApiErrorController` no registra nada y no expone mensajes
internos (solo `code`, mensaje fijo, `details: []`, `timestamp` y `path`).

Exposición verificada (VALIDATION-001, ejecución real del jar en ambos perfiles):

| Ruta | Resultado |
|---|---|
| `GET /api/v1/ping` | 200 `{"status":"ok"}` |
| `GET /actuator/health` | 200 `UP` (liveness/readiness) |
| `GET /actuator/env` | 404 |
| `GET /actuator/beans` | 404 |
| `GET /swagger-ui.html` | 404 (por defecto); 200 solo en perfil `local` |
| `GET /v3/api-docs` | **404 por defecto** (`api-docs.enabled=false`); 200 solo en perfil `local` con metadatos `app-house API`/`v1` |
| `GET /error` | Centralizado en `ErrorResponse` (500 `INTERNAL_ERROR`), sin Whitelabel ni traza |

Cabeceras de seguridad/TLS: Governance no fija umbral y HIST-001 no incluye despliegue ni TLS;
informativo, a resolver en el ingress (DevOps). Sin exposición de datos sensibles ni credenciales.

### Gestión centralizada de errores

| Capa | Resultado |
|------|-----------|
| Backend (`@RestControllerAdvice`) | **OK.** `GlobalExceptionHandler` cubre validación (400), malformed (400), 404, 405, 415 y catch-all 500 con mensajes fijos y sin filtrar mensajes internos (verificado por tests y ejecución real). `ApiErrorController` devuelve `/error` en el mismo contrato `ErrorResponse`, sin Whitelabel ni traza (SEC-008 cerrado). Observación: el `@RequestMapping("/error")` sin restricción de método genera el hotspot de SonarQube SEC-009 (Baja, comportamiento intencionado porque el despacho de error puede originarse en cualquier verbo). |
| Frontend (HTTP Interceptor y ErrorHandler) | **N/A.** HIST-001 excluye el frontend. |

## Vulnerabilidades

### Estado de los hallazgos de la iteración 1

| ID | Severidad | Descripción | Estado en iteración 2 | Evidencia |
|----|----|----|----|----|
| SEC-001 | Crítica | Tomcat 10.1.40 con 7 avisos críticos | **Cerrado** | `tomcat-embed-core:11.0.27`; OSV 0 avisos (consulta ejecutada en esta revisión) |
| SEC-002 | Crítica | Spring MVC 6.2.6 con 2 avisos críticos | **Cerrado** | `spring-webmvc:7.1.0`; OSV 0 avisos |
| SEC-003 | Alta | 29 avisos altos de runtime | **Cerrado** | Stack actualizado (Spring 7.1.0, Jackson 3.1.8, Micrometer 1.18.0, Tomcat 11.0.27); OSV 0 en los artefactos consultados |
| SEC-004 | Media | 31 medios + 12 bajos de runtime | **Cerrado** | Logback 1.6.6, Log4j-api 2.26.1, Commons Lang3 3.21.0; OSV 0 |
| SEC-005 | Media | Dependencias desactualizadas | **Cerrado** | Boot 4.2.0, springdoc 3.2.1, ArchUnit 1.5.1, JaCoCo 0.8.16 instalados. La excepción a `spring.md` (Boot 3.x) queda pendiente de aprobación formal en Review (RSK-011), no como hallazgo de seguridad abierto |
| SEC-006 | Baja | AssertJ 3.26.3 con CVE-2026-24400 | **Cerrado** | `assertj-core:3.27.7`; OSV 0 avisos |
| SEC-007 | Baja | `/v3/api-docs` accesible por defecto | **Cerrado** | `springdoc.api-docs.enabled=false` por defecto (`application.yml`), `true` solo en `local`; ejecución real: 404 por defecto, 200 en `local` |
| SEC-008 | Baja | `/error` fuera del formato centralizado | **Cerrado** | `ApiErrorController` devuelve `ErrorResponse` sin Whitelabel ni traza; verificado por código y ejecución real |

### Hallazgos abiertos

| ID | Severidad | Descripción | Acción | Estado |
|----|----|----|----|----|
| SEC-009 | Baja | Security hotspot de SonarQube en `TO_REVIEW` (probabilidad HIGH) en `ApiErrorController.java:27`: `@RequestMapping("/error")` sin restricción de método admite cualquier verbo y deja el Quality Gate de SonarQube en ERROR (`new_security_hotspots_reviewed = 0`). No es una vulnerabilidad (SonarQube: 0 vulnerabilidades; sin datos sensibles ni traza en la respuesta). El comportamiento es intencionado: el despacho de error del contenedor puede originarse en cualquier método. | Marcar el hotspot como «Safe» con justificación en SonarQube antes de Review, o restringir el mapeo si se puede sin romper el despacho de error. Coordinar con VAL-009. | Abierto |

## Hallazgos

| Severidad | Cantidad |
|------------|------------|
| Críticos | 0 |
| Altos | 0 |
| Medios | 0 |
| Bajos | 1 (SEC-009) |

## Resultado

Resultado: **Aprobado**

Harness de retorno (si Rechazado): N/A — no aplica. El Loop continúa en Documentation.

Motivo: se cumplen las condiciones del Quality Gate de `security.md` — sin vulnerabilidades
críticas (OSV: 0 avisos en el árbol real), sin secretos hardcodeados, sin exposición de credenciales
y sin datos sensibles en logs. Los bloqueos de la iteración 1 (SEC-001/SEC-002) están corregidos con
evidencia reproducible; SEC-007 y SEC-008 también están cerrados. Persisten dos incidencias **fuera
del Quality Gate de este Harness**: SEC-009 (hotspot pendiente de revisión en SonarQube, Baja) y
VAL-003 (rama sin publicar ni PR por falta de credenciales, bloqueo externo de proceso), además de la
excepción a `spring.md` (Boot 4.2.x frente a 3.x) que debe aprobarse formalmente en Review.

Limitaciones declaradas: SonarQube API 401 sin credenciales (servidor `UP`, 0 vulnerabilidades
según el análisis de VALIDATION-001) y OWASP Dependency-Check no ejecutado en esta sesión. La
evidencia OSV es real y reproducible, no una estimación; debe confirmarse en CI con API key de NVD o
SonarQube autenticado.

## Plan de remediación

- **SEC-009 (Development/SonarQube, antes de Review):** revisar el hotspot del `ApiErrorController`
  y marcarlo «Safe» con justificación, o restringir los métodos del mapeo si no rompe el despacho de
  error.
- **Review (humano):** aprobar formalmente la excepción a `spring.md` (Spring Boot 4.2.x) conforme a
  la Gestión de Excepciones de Governance y RSK-011; resolver VAL-003 (publicar rama y PR) antes de
  la decisión final.
- **DevOps/CI:** ejecutar OWASP Dependency-Check con API key de NVD (o SonarQube con credenciales)
  para sustituir/ampliar la evidencia OSV, y añadir cabeceras de seguridad/TLS en el ingress cuando
  exista despliegue (informativo, sin umbral en Governance).
