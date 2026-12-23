# VALIDATION-003

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | VALIDATION-003 |
| Loop | Feature |
| Elemento de origen | HIST-003 — Actualización de springdoc y resolución de hotspot heredado en `ApiErrorController` (`docs/backlog/HIST-003.md`) |
| DESIGN | DESIGN-003 (iteración 2, aprobada el 2026-12-15) + ADR-005 |
| Pull Request / rama | No consta PR (`DESIGN-003.md:11` y `ADR-005.md` la declaran «Pendiente»). Rama `feature/HIST-003-springdoc-hotspot`, publicada (`git branch -vv` → upstream `origin/feature/HIST-003-springdoc-hotspot`) |
| Commit validado | `8d39fddc511e7b0bb3e86315e8d03c756a9c0471` (`8d39fdd test: cover /error 400 and 415 branches (HIST-003)`) |
| Iteración | 1 (de un máximo de 3) |
| Fecha | 2026-12-15 |

Alcance validado: `backend/pom.xml` (`springdoc.version`), `ApiErrorController` (mapeo explícito de los
siete verbos + Javadoc) y `ApiErrorControllerTest` (+2 pruebas), más `docs/api/openapi.json` como
contrato de referencia. `git diff --name-status master..HEAD` → `M backend/pom.xml`,
`M backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java`,
`M backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java`,
`A docs/adr/ADR-005.md`, `A docs/design/DESIGN-003.md`; no hay ficheros fuera de alcance ni cambios en
`frontend/` (solo `.gitkeep`). El árbol de trabajo **no** está limpio: `M docs/backlog/HIST-007.md`,
`?? docs/evidence/E0-HIST-003.md` y `?? evidence.ps1` (ver VAL-001 y VAL-004).

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Validation |
|---|---|---|---|
| 1 | 2026-12-15 | Primera validación de HIST-003 sobre `8d39fdd` (DESIGN-003 iteración 2 aprobada, ADR-005 aprobado, Development Backend terminado) | **Aprobada**: 29/29 pruebas, cobertura de `ApiErrorController` 27/27 líneas y 15/16 ramas, duplicación 0,0 %, Quality Gate de SonarQube `OK` con hotspot `java:S3752` `REVIEWED/SAFE`, contrato OpenAPI idéntico, CA1-CA5 cumplidos. Hallazgos no bloqueantes VAL-001 a VAL-004 |

## Comprobación de la evidencia aportada por la persona

`docs/evidence/E0-HIST-003.md` existe en el árbol de trabajo pero **no está versionado**
(`git status --porcelain` → `?? docs/evidence/E0-HIST-003.md`; ver VAL-001). Se cita como **aportado por
la persona** (regla 12 de `AGENTS.md`): este contenedor no tiene Docker (`command -v docker` sin salida),
por lo que sus valores no se reproducen, no se completan y no se estiman aquí.

| Comprobación | Resultado |
|---|---|
| Commit declarado en E0 (`git rev-parse HEAD`) | `8d39fddc511e7b0bb3e86315e8d03c756a9c0471` = **HEAD** validado |
| `git diff --stat 8d39fdd..HEAD -- backend/pom.xml backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java docs/api/openapi.json` | **vacío** (la evidencia es válida para los artefactos evaluados) |
| `git diff --name-status 8d39fdd..HEAD` | vacío (no hay ningún cambio entre el commit de E0 y HEAD) |
| `git diff --stat 8d39fdd..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` | vacío (los seis artefactos de HIST-002 no cambian) |

No existe `docs/evidence/E1-HIST-003.md`, y no es necesario: este Harness **sí** ha podido consultar
SonarQube desde el entorno (ver «Calidad»), que es la única condición que lo activaba en DESIGN-003.

## Resumen

Validación de HIST-003 sobre `8d39fdd`. El cambio es mínimo y acotado al backend: `springdoc` `3.2.1` →
`3.3.0`, enumeración explícita de los siete verbos ya atendidos en `/error` (sin tocar el cuerpo ni los
métodos `resolve*`) y dos pruebas nuevas para las ramas 400 `MALFORMED_REQUEST` (por `GET`) y 415
`UNSUPPORTED_MEDIA_TYPE` (por `POST`).

Resultado: **Aprobado**. `mvn -B clean verify` compila y pasa **29/29** pruebas con el `check` de JaCoCo
superado; `ApiErrorController` queda con **27/27 líneas (100 %)** y **15/16 ramas (93,75 %)**; duplicación
**0,0 %**; Quality Gate de SonarQube **`OK`** con `new_security_hotspots_reviewed = 100.0` y el hotspot
`java:S3752` en estado `REVIEWED`/`SAFE` con justificación versionada; el contrato OpenAPI regenerado es
idéntico al publicado salvo `servers` (diferencia tolerada por el diseño); sin secretos. CA1-CA5
cumplidos. Quedan cuatro hallazgos **no bloqueantes** (uno Medio de trazabilidad de evidencia, uno Medio
de proceso/PR y dos Bajos). La valoración global y la decisión final corresponden a Review.

## Resultados de pruebas

Comando ejecutado en `backend/` sobre el commit validado (2026-12-15):

```bash
mvn -B clean verify
```

Salida real de esta iteración:

```text
[INFO] Tests run: 29, Failures: 0, Errors: 0, Skipped: 0
[INFO] All coverage checks have been met.
[INFO] BUILD SUCCESS
[INFO] Total time:  01:20 min
```

La traza de `GlobalExceptionHandler` que aparece en el log es la excepción esperada del caso de error
capturada en `GlobalExceptionHandlerTest`; no es un fallo (`errors="0"` en los 8 XML de Surefire). Sin
`@Disabled`/`@Ignore` en `src/test` (`grep -rn "@Disabled\|@Ignore" src/test` sin coincidencias).

| Tipo | Comando | Ejecutadas | Correctas | Fallidas |
|---------|---------|---------|---------|---------|
| Unit (JUnit 5 puro) | `mvn -B clean verify` | 4 | 4 | 0 |
| Web slice (`@WebMvcTest`) | `mvn -B clean verify` | 1 | 1 | 0 |
| Manejo de errores (MockMvc standalone) | `mvn -B clean verify` | 12 | 12 | 0 |
| Integration (`@SpringBootTest` + MockMvc) | `mvn -B clean verify` | 7 | 7 | 0 |
| Arquitectura (ArchUnit) | `mvn -B clean verify` | 5 | 5 | 0 |
| Frontend (componentes) | N/A — sin cambios en `frontend/` | — | — | — |
| E2E | N/A — sin suite E2E en el alcance | — | — | — |
| **Total** | `mvn -B clean verify` | **29** | **29** | **0** |

Desglose por clase (Surefire XML): `HexagonalArchitectureTest` 5, `ApiDocsDisabledByDefaultTest` 1,
`PingApiIntegrationTest` 6, `PingControllerTest` 1, `PingResponseMapperTest` 2, `PingServiceTest` 2,
`ApiErrorControllerTest` **5**, `GlobalExceptionHandlerTest` 7. Todas con `failures=0` y `errors=0`.
`ApiErrorControllerTest` pasa de 3 a 5 pruebas; las dos nuevas (`container400MapsToMalformedRequest` por
`GET` y `container415MapsToUnsupportedMediaType` por `POST`) son las que exige el CA5.

## Cobertura

Fuente: `backend/target/site/jacoco/jacoco.csv` generado por `jacoco-maven-plugin 0.8.16` en la
ejecución de `mvn -B clean verify` de esta iteración (suma de `LINE_COVERED`/`LINE_MISSED`). Contraste
con SonarQube 9.9.8 (`/api/measures/component?component=app-house-backend`): `line_coverage = 94.8`,
`coverage = 94.6`, `branch_coverage = 93.8`, `uncovered_lines = 4`, `lines_to_cover = 77`.

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Código nuevo/modificado (`ApiErrorController`, único fichero de producción tocado) | **100 % de línea (27/27)**; ramas 15/16 (93,75 %) | 80% | Sí |
| Conjunto del backend, sin `com.apphouse.Application` | 97,30 % de línea (72/74) | 80% | Sí |
| Global (informativa) | 94,81 % de línea (73/77); ramas 15/16 (93,75 %); instrucción 318/332 (95,78 %) | n/a | n/a |

Las 4 líneas no cubiertas son 1 de `Application` y 3 preexistentes de `GlobalExceptionHandler`; ninguna
pertenece a este cambio. `ApiErrorController` cubre las 4 líneas de `resolveCode`/`resolveMessage`
señaladas en VAL-012 (líneas 50/53/60/63 del fichero anterior) y supera la línea base del CA5 (85,19 %
de línea y 11/16 ramas): 100 % de línea y 15/16 ramas. El `check` de JaCoCo (`BUNDLE`, `LINE ≥ 0.80`)
informa `All coverage checks have been met.`

## Calidad

Herramienta: SonarQube `9.9.8.100196` (servicio `sonarqube:9000`, `GET /api/system/status` → `200`,
`status: UP`). Análisis ejecutado en esta iteración con `sonar-maven-plugin 4.0.0.4121` y `SONAR_TOKEN`
del entorno: `ANALYSIS SUCCESSFUL`; tarea de procesamiento `AaJ7XPqs9t26ygShr6ZI` en estado `SUCCESS`
(`executionTimeMs: 7862`).

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Complejidad | Ciclomática 35; cognitiva 4 (sin cambios respecto a HIST-001) | informativa | n/a |
| Duplicación | 0,0 % (`duplicated_lines_density = 0.0`, `duplicated_lines = 0`, `duplicated_blocks = 0`) | 5% | Sí |
| Warnings | 0 issues, 0 bugs, 0 code smells, 0 vulnerabilidades; `ncloc = 397` | informativa | n/a |

**Quality Gate de SonarQube: `OK`.** Las seis condiciones están en verde: `new_reliability_rating = 1`,
`new_security_rating = 1`, `new_maintainability_rating = 1`, `new_coverage = 98.2` (≥ 80),
`new_duplicated_lines_density = 0.0` (≤ 3) y **`new_security_hotspots_reviewed = 100.0`** (umbral 100).

**Hotspot `java:S3752` (CA4):** `/api/hotspots/search` devuelve **1** hotspot, `key`
`AaJ5ViK1nsZ_u5pO2il3`, `ApiErrorController.java:38` (la anotación `@RequestMapping` con los verbos
explícitos), estado **`REVIEWED`**, resolución **`SAFE`** (`updateDate 2026-12-15T10:55:36+0000`) y dos
comentarios de justificación que remiten a ADR-005, DESIGN-003 §2 y al Javadoc del método. El hotspot
anterior en la línea 27 (`AaJaT8oax7INqztRch2c`) ya no existe. El cierre por «Safe» con justificación
documentada es una de las dos vías que admite el CA4 y la que prevé el plan de dos pasos de ADR-005.

## Rendimiento e integraciones

Sin umbral definido en Governance: valores informativos. Este contenedor no puede ejecutar Docker
(`command -v docker` sin salida), por lo que **todo lo de esta sección procede de E0-HIST-003 aportado
por la persona** y se cita sin estimar:

| Medición (E0, persona) | Valor registrado | Observación de Validation |
|---|---|---|
| Commit de la ejecución | `8d39fddc511e7b0bb3e86315e8d03c756a9c0471` | Coincide con HEAD; artefactos evaluados idénticos |
| Build de imagen (`docker compose build --no-cache`) | `Image app-house-backend:0.1.0 Built`; descarga y resuelve `springdoc-openapi-starter-webmvc-ui/api/common 3.3.0` | Coherente con `pom.xml` 3.3.0 y con `dependency:tree` de esta iteración |
| Arranque y health check | `Up 11 seconds (healthy)`, `127.0.0.1:8082->8080/tcp` | Correcto |
| `GET /api/v1/ping` | `{"status":"ok"}` | Correcto |
| `GET /actuator/health/readiness` | Volcado como códigos de byte (`123, 34, 115, …`) en lugar de `{"status":"UP"}` | El estado `healthy` lo acredita el health check; el cuerpo no es legible (VAL-002) |
| `GET /api/v1/inexistente` | `404` con `{"code":"NOT_FOUND","message":"Recurso no encontrado",…}` | `/error` atiende `GET`; no regresión del contrato |
| `POST /api/v1/ping` | `405` con `{"code":"METHOD_NOT_ALLOWED","message":"Metodo no permitido",…}` | `/error` atiende `POST` (verbo no seguro); el mapeo restringido no rompe el contrato |
| Jar empaquetado | `BOOT-INF/lib/springdoc-openapi-starter-webmvc-ui-3.3.0.jar` (+ `-api` y `-common` 3.3.0) | Acredita la existencia real de 3.3.0 (RSK-038) |
| OSV de la imagen final (`osv-scanner 2.7.1`) | `No issues found` (259 dirs, 2301 inodes) | Criterio duro de ADR-004; lo valora Security |
| Imagen | `sha256:73b371b9…8e3f95`, 358 923 893 B | Informativo |
| `docker compose config` | `read_only: true`, `cap_drop: [ALL]`, `no-new-privileges`, `tmpfs /tmp`, `restart: unless-stopped`, `interval: 10s`, `start_period: 1m0s` | Sin cambios respecto a HIST-002 |

Integraciones: el alcance no incluye base de datos, Redis ni servicios externos. Los puntos de
integración verificados son el health check de Actuator (E0, `healthy`) y la generación del contrato
OpenAPI, que se ha regenerado en esta iteración con el jar en perfil `local` (ver «Criterios de
aceptación», CA3). Tiempo de referencia del build Maven: 01:20 min.

## Secretos

Búsquedas reales ejecutadas en la raíz (excluyendo `.git`, `target`, `node_modules`):

```bash
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9]{20,}' \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules .
# -> sin coincidencias (exit 1)
grep -InE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' \
  backend/pom.xml backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java \
  backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java docs/api/openapi.json
# -> sin coincidencias en los artefactos del cambio (exit 1)
git ls-files | grep -E '(^|/)\.env$'    # -> sin salida (ningún .env versionado)
grep -nE '(password|passwd|secret|token|api[_-]?key)[[:space:]]*[:=]' evidence.ps1
# -> sin coincidencias (script de la persona, no versionado)
```

El cambio no introduce credenciales: `pom.xml` solo cambia una propiedad de versión y el Javadoc del
controlador no contiene datos sensibles. E0 (`docker compose config` y `docker history`, aportados por
la persona) no muestra secretos.

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos |
| Configuración | Sin hallazgos |

## Cumplimiento de estándares

| Estándar | Cumple | Observaciones |
|----------|--------|---------------|
| Spring | Sí | Java 21 / Spring Boot 4.2.0 sin cambios; `@RestControllerAdvice` (`GlobalExceptionHandler`) presente; DTO `ErrorResponse` (no entidades); sin *field injection*; sin lógica de negocio nueva en el controlador (solo se declara el mapeo); OpenAPI definido en el código; ADR-005 presente para la decisión de mapeo. `diff --check` limpio y sin CRLF en los tres ficheros Java/XML |
| Angular | N/A | Sin cambios en `frontend/` (solo `.gitkeep`); Development Frontend omitido según DESIGN-003 |
| Git | Sí (con observación) | Rama `feature/*` publicada y con upstream; 4 commits en `master..HEAD` todos con formato `tipo: descripción` y citando `(HIST-003)`; sin commits en `master`; el diff se limita a los 5 ficheros del alcance. **Observación:** no consta PR (VAL-003), que el Git Standard exige al terminar el primer Development |

## Test de regresión (solo Bugfix)

N/A — Loop Feature. No obstante, las dos pruebas nuevas de 400/415 son pruebas de cobertura de ramas
(CA5) y la prueba de 415 se ejecuta por `POST`, de modo que fallaría con 405 si alguien recortara el
mapeo a verbos seguros.

## Integridad de pruebas existentes (solo Refactor)

N/A — Loop Feature. El diff de `ApiErrorControllerTest` solo añade un `import` y dos pruebas al final; no
borra, desactiva ni modifica aserciones de las tres pruebas existentes.

## Criterios de aceptación

| Criterio | Evidencia | Resultado |
|----------|-----------|----------|
| CA1. `backend/pom.xml` declara springdoc `3.3.0` sin avisos en OSV | `backend/pom.xml:23` → `<springdoc.version>3.3.0</springdoc.version>`; `mvn -B dependency:tree -Dincludes=org.springdoc` → `springdoc-openapi-starter-webmvc-ui:jar:3.3.0` (+ `-api` y `-common` 3.3.0), lo que acredita la existencia real; OSV (2026-12-15): `3.3.0` → `{}` con control positivo `log4j-core 2.14.1` → 8 avisos (`GHSA-jfh8-c2jp-5v3q`, CVE-2021-44228 entre ellos); E0 (persona): el jar empaquetado contiene `springdoc-openapi-starter-webmvc-ui-3.3.0.jar` y `osv-scanner scan image` → `No issues found` | Cumple |
| CA2. `mvn verify` compila y pasa todas las pruebas con JaCoCo ≥ 80 % | `mvn -B clean verify` → `BUILD SUCCESS`, `Tests run: 29, Failures: 0, Errors: 0, Skipped: 0`, `All coverage checks have been met.` | Cumple |
| CA3. El contrato OpenAPI mantiene `info.title`, `info.version` y las operaciones existentes | Jar en perfil `local` (`SERVER_PORT=18080`), `GET /v3/api-docs` → `200`; comparación con `docs/api/openapi.json`: `info.title = "app-house API"`, `info.version = "v1"`, rutas `/api/v1/ping` y `/error`, operaciones de `/error` = `get, put, post, delete, options, head, patch` y esquemas `PingResponse`, `ErrorDetail`, `ErrorResponse` **idénticos**; única diferencia `servers.url` (diferencia tolerada por DESIGN-003 §5) | Cumple |
| CA4. Hotspot `java:S3752` resuelto y Quality Gate sin errores pendientes | `/api/hotspots/search` → 1 hotspot `AaJ5ViK1nsZ_u5pO2il3` en `ApiErrorController.java:38` `REVIEWED`/`SAFE` con justificación (ADR-005, DESIGN-003 §2, Javadoc); `/api/qualitygates/project_status` → `status: OK`, `new_security_hotspots_reviewed = 100.0`; 0 issues | Cumple |
| CA5. Pruebas de 400 y 415 y cobertura de `ApiErrorController` no inferior a 85,19 % de línea / 11/16 ramas | `ApiErrorControllerTest` 5 pruebas, incluidas `container400MapsToMalformedRequest` (`GET`, 400 `MALFORMED_REQUEST`) y `container415MapsToUnsupportedMediaType` (`POST`, 415 `UNSUPPORTED_MEDIA_TYPE`); JaCoCo: `ApiErrorController` **27/27 líneas (100 %)** y **15/16 ramas (93,75 %)**; las 4 líneas de `resolveCode`/`resolveMessage` de VAL-012 quedan cubiertas | Cumple |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| VAL-001 | Media (trazabilidad de evidencia) | `docs/evidence/E0-HIST-003.md` **no está versionado** (`git status --porcelain` → `?? docs/evidence/E0-HIST-003.md`) y el script que la generó (`?? evidence.ps1`) tampoco. La evidencia es **válida para los artefactos evaluados** (declara `HEAD = 8d39fdd` y `git diff 8d39fdd..HEAD` sobre los ficheros del cambio está vacío), pero al no estar commiteada no puede citarse como evidencia versionada ni sobrevive a un clon limpio. Remedio mínimo: commitear `docs/evidence/E0-HIST-003.md` (y decidir si `evidence.ps1` se versiona o se descarta) antes de Review | Abierto |
| VAL-002 | Baja (calidad de evidencia) | En E0, el cuerpo de `GET /actuator/health/readiness` se volcó como códigos de byte (`123, 34, 115, …`) en lugar de `{"status":"UP"}`. El estado `healthy` y el resto de comprobaciones (ping, 404/405 con `ErrorResponse`) sí son legibles, por lo que no afecta a ningún CA; solo impide leer literalmente ese cuerpo | Abierto |
| VAL-003 | Media (proceso/trazabilidad) | **No consta Pull Request** para HIST-003: DESIGN-003 (`:11`) y ADR-005 la declaran «Pendiente». El Git Standard exige crear la PR al finalizar el primer Development del Loop. La rama sí está publicada (`git branch -vv` → upstream `origin/feature/HIST-003-springdoc-hotspot`; `git ls-remote --heads origin` la incluye en `8d39fdd`). No es defecto de código | Abierto |
| VAL-004 | Baja (proceso) | El árbol de trabajo contiene `M docs/backlog/HIST-007.md`, una modificación **previa y ajena** a HIST-003 (ya advertida como RSK-034), que no forma parte del commit validado (`git diff master..HEAD` no la incluye). No afecta al diff evaluado, pero ensucia el estado de entrega | Abierto |

No hay hallazgos Críticos ni Altos. Los hallazgos Medios y Bajos se registran y no bloquean el Quality
Gate de Validation por sí solos; la valoración global y la decisión final corresponden a Review.

### Hallazgos heredados que esta historia se propone cerrar (estado a efectos de Validation)

| Hallazgo heredado | Origen | Estado tras esta validación |
|---|---|---|
| SEC-001 (springdoc `3.2.1` → `3.3.0`) | SECURITY-002 | **Resuelto a efectos de Validation**: `pom.xml` en `3.3.0`, resolución real confirmada (`dependency:tree`) y OSV `3.3.0` → `{}` con control positivo. Security debe re-verificarlo sobre el árbol resuelto completo (RSK-029) |
| VAL-005 / VAL-009 (hotspot `java:S3752`) | VALIDATION-002 / VALIDATION-001 | **Resuelto a efectos de Validation**: hotspot `REVIEWED`/`SAFE` con justificación versionada y Quality Gate `OK` (`new_security_hotspots_reviewed = 100.0`) |
| VAL-012 (ramas 400/415 sin cubrir) | VALIDATION-001 | **Resuelto**: dos pruebas nuevas, `ApiErrorController` 27/27 líneas y 15/16 ramas |
| SEC-004 / SEC-009 (security hotspot y dependencia) | SECURITY-002 / SECURITY-001 | Pendiente de la re-ejecución del Security Harness; Validation solo acredita lo anterior |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): —

Justificación: se cumplen todas las condiciones del Quality Gate de `validation.md`: compilación correcta
(`BUILD SUCCESS`), 29/29 pruebas en verde, cobertura del código modificado 100 % (umbral 80 %),
duplicación 0,0 % (≤ 5 %), sin secretos, CA1-CA5 verificados con evidencia de herramienta y sin
hallazgos Críticos ni Altos abiertos. Los hallazgos VAL-001 a VAL-004 (dos Medios y dos Bajos, de
trazabilidad, proceso y calidad de evidencia) se registran y no bloquean por sí solos. Esta es la
iteración 1 de 3.

## Recomendaciones

- **Development / persona:** commitear `docs/evidence/E0-HIST-003.md` (VAL-001) antes de Review y
  decidir el destino de `evidence.ps1`; no reescribir historial sin confirmación humana.
- **Development:** abrir la Pull Request `feature/HIST-003-springdoc-hotspot` → `master` vinculada a
  HIST-003 con DESIGN-003, ADR-005 y este informe (VAL-003).
- **Persona que repita E0 (VAL-002):** volcar `GET /actuator/health/readiness` en texto legible
  (`Invoke-WebRequest ... .Content`) para dejar acreditado el `{"status":"UP"}` del criterio 2 del diseño.
- **Equipo:** sacar del árbol de trabajo la modificación ajena `docs/backlog/HIST-007.md` (VAL-004).
- **Security:** re-ejecutar OSV sobre el árbol resuelto (`dependency:tree` + `querybatch`) y confirmar el
  cierre de SEC-001/SEC-004; el hotspot ya está `REVIEWED/SAFE` y el Quality Gate `OK`.
- **Review:** valorar si la PR y el versionado de E0 deben quedar resueltos antes del merge; Validation no
  los considera bloqueantes, pero la decisión global es de Review.

## Anexo: evidencia de ejecución

| Comprobación | Comando | Resultado real |
|---|---|---|
| Rama y commit | `git branch --show-current`; `git rev-parse HEAD` | `feature/HIST-003-springdoc-hotspot`; `8d39fddc511e7b0bb3e86315e8d03c756a9c0471` |
| Fecha | `date +%F` | `2026-12-15` |
| Estado del árbol | `git status --porcelain` | `M docs/backlog/HIST-007.md`, `?? docs/evidence/E0-HIST-003.md`, `?? evidence.ps1` (VAL-001, VAL-004) |
| Ficheros del cambio | `git diff --name-status master..HEAD` | `M backend/pom.xml`, `M .../ApiErrorController.java`, `M .../ApiErrorControllerTest.java`, `A docs/adr/ADR-005.md`, `A docs/design/DESIGN-003.md` |
| Evidencia E0 vs HEAD | `git diff --stat 8d39fdd..HEAD -- <artefactos del cambio>`; `git diff --name-status 8d39fdd..HEAD` | vacío en ambos |
| Build y pruebas | `mvn -B clean verify` (en `backend/`) | `BUILD SUCCESS`, 29/29, `All coverage checks have been met.`, 01:20 min |
| Cobertura | `awk` sobre `backend/target/site/jacoco/jacoco.csv` | `ApiErrorController` 27/27 líneas, 15/16 ramas; total 73/77 (94,81 %), instrucción 318/332 (95,78 %) |
| Dependencia resuelta | `mvn -B dependency:tree -Dincludes=org.springdoc` | `springdoc-openapi-starter-webmvc-ui/api/common:3.3.0` |
| OSV | `curl -X POST https://api.osv.dev/v1/query` (control `log4j-core 2.14.1`; `springdoc ... 3.3.0`; `3.2.1`) | control 8 avisos; `3.3.0` → `{}`; `3.2.1` → `{}` |
| Contrato OpenAPI | `java -jar target/app-house-backend-*.jar --spring.profiles.active=local` + `GET /v3/api-docs`; `jq -S` + `diff` contra `docs/api/openapi.json` | idéntico salvo `servers.url` (`http://127.0.0.1:18080` vs `http://localhost:8080`) |
| Calidad | `mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar ...` | `ANALYSIS SUCCESSFUL`; CE `AaJ7XPqs9t26ygShr6ZI` `SUCCESS` (7862 ms); duplicación 0,0 %; complejidad 35; cognitiva 4; 0 issues; 1 hotspot `REVIEWED/SAFE`; QG `OK` |
| API de SonarQube | `/api/system/status`, `/api/ce/task`, `/api/qualitygates/project_status`, `/api/measures/component`, `/api/issues/search`, `/api/hotspots/search`, `/api/hotspots/show` | `9.9.8.100196` `UP`; QG `OK` (`new_security_hotspots_reviewed = 100.0`); hotspot `java:S3752` `REVIEWED`/`SAFE` con justificación |
| Secretos | `grep` de patrones genéricos y de alta confianza; `git ls-files`; `grep` sobre `evidence.ps1` | sin coincidencias; ningún `.env` versionado |
| EOL y whitespace | `git diff --check master..HEAD`; `grep -c $'\r'` | exit 0; 0 líneas CRLF en los tres ficheros del cambio |
| `@Disabled`/`@Ignore` | `grep -rn "@Disabled\|@Ignore" src/test` | sin coincidencias |
| Publicación de rama | `git branch -vv`; `git ls-remote --heads origin` | upstream `origin/feature/HIST-003-springdoc-hotspot`; remoto en `8d39fdd` |
| Formato de commits | `git log --format='%h %s' master..HEAD` | 4 commits, todos `tipo: descripción (HIST-003)` |
| Entorno sin Docker | `command -v docker` | sin salida: las métricas de operación solo se citan desde E0 |
| Frontend | `ls -la frontend/` | solo `.gitkeep` |
| Evidencia E0 | lectura de `docs/evidence/E0-HIST-003.md` | commit `8d39fdd` = HEAD; build OK; `healthy`; ping/404/405; jar con springdoc 3.3.0; OSV `No issues found`; readiness ilegible (VAL-002) |
