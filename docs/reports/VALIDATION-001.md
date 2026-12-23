# VALIDATION-001

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | VALIDATION-001 |
| Loop | Feature |
| Elemento de origen | HIST-001 — Esqueleto del backend (`docs/backlog/HIST-001.md`) |
| DESIGN | DESIGN-001 (iteración 3, aprobada el 2026-12-09) + ADR-001 |
| Pull Request / rama | No existe PR (rama local sin publicar; push bloqueado por falta de credenciales). Rama `feature/HIST-001-backend-skeleton` |
| Commit validado | `35bd07d8760d91ee0028826e93518719cf5b1882` (`35bd07d docs: align DESIGN-001 with Spring Boot 4.2 platform (HIST-001)`) |
| Iteración | 3 |
| Fecha | 2026-12-09 |

Alcance validado: solo backend (HIST-001 excluye frontend). El árbol está limpio en `backend/`,
`docs/design/` y `docs/adr/` (`git status --porcelain -- backend docs/design docs/adr` no devuelve
nada); en `docs/reports/` solo aparece este informe sin commitear. El repositorio completo **no** está
limpio: hay cambios de entorno/agentes fuera de alcance (ver VAL-011).

### Historial de iteraciones

| Iteración | Fecha | Disparador | Resultado de Validation |
|---|---|---|---|
| 1 | 2026-12-07 / 2026-12-08 | Implementación inicial | **Rechazada** por VAL-001 (Alta: errores de framework 404/405/415 devueltos como 500; causa raíz de diseño) |
| 2 | 2026-12-08 / 2026-12-09 | Retorno a Architecture por VAL-001 | **Aprobada**: 22/22 pruebas, 95,74 % de cobertura sin bootstrap, duplicación 0,0 %; VAL-001/002/004–007 cerrados; VAL-003 (PR) abierto por bloqueo externo |
| 3 | 2026-12-09 | Retorno por SECURITY-001 (SEC-001/SEC-002: 9 avisos críticos) | **Aprobada** (este informe): 27/27 pruebas, 91,89 % de cobertura sin bootstrap, duplicación 0,0 %; plataforma actualizada verificada |

## Resumen

Validación de la iteración 3 sobre el commit `35bd07d`, que incorpora la actualización de plataforma
aprobada en DESIGN-001 iteración 3 (Spring Boot 4.2.x, Spring Framework 7.x, Tomcat parcheado),
deshabilita `/v3/api-docs` por defecto (SEC-007) y mapea `/error` a `ErrorResponse` mediante
`ApiErrorController` (SEC-008).

Resultado: **Aprobado**. Compilación correcta, 27/27 pruebas en verde, cobertura del código nuevo del
85,19 % de línea (23/27 líneas de `ApiErrorController`; 83,6 % de `new_coverage` de SonarQube),
89,61 % global de línea (91,89 % sin el bootstrap), duplicación 0,0 %, sin secretos, los 6 criterios de
aceptación verificados y la plataforma real coincidente con el diseño. Persisten **VAL-003** (Media,
bloqueo externo de credenciales/PR, no defecto de código) y tres hallazgos nuevos no bloqueantes:
VAL-009 (Media, un security hotspot de SonarQube pendiente de revisión que deja el Quality Gate de
Sonar en ERROR), VAL-010 (Baja, referencias documentales contradictorias en DESIGN-001/README),
VAL-011 (Baja, árbol de trabajo con cambios de entorno fuera de alcance) y VAL-012 (Baja, sin pruebas
de las ramas 400/415 del nuevo `ApiErrorController`).

## Resultados de pruebas

Comando único de referencia, ejecutado en `backend/` sobre el commit validado:

```bash
mvn -B clean verify
```

Salida real: `BUILD SUCCESS`, `Total time: 01:37 min`, exit code 0,
`Tests run: 27, Failures: 0, Errors: 0, Skipped: 0`, `All coverage checks have been met.`
Evidencia: `backend/target/surefire-reports/TEST-*.xml`. Sin `@Disabled`/`@Ignore`.

| Tipo | Comando | Ejecutadas | Correctas | Fallidas |
|---------|---------|---------|---------|---------|
| Unit (JUnit 5 puro) | `mvn -B clean verify` | 4 | 4 | 0 |
| Web slice (`@WebMvcTest`) | `mvn -B clean verify` | 1 | 1 | 0 |
| Manejo de errores (MockMvc standalone) | `mvn -B clean verify` | 10 | 10 | 0 |
| Integration (`@SpringBootTest` + MockMvc) | `mvn -B clean verify` | 7 | 7 | 0 |
| Arquitectura (ArchUnit) | `mvn -B clean verify` | 5 | 5 | 0 |
| Frontend (componentes) | N/A — HIST-001 excluye frontend | — | — | — |
| E2E | No hay suite E2E en el alcance | — | — | — |
| **Total** | `mvn -B clean verify` | **27** | **27** | **0** |

Desglose por clase (Surefire XML): `PingServiceTest` 2, `PingResponseMapperTest` 2,
`PingControllerTest` 1, `ApiErrorControllerTest` 3, `GlobalExceptionHandlerTest` 7,
`PingApiIntegrationTest` 6, `ApiDocsDisabledByDefaultTest` 1, `HexagonalArchitectureTest` 5. Todas con
`failures=0` y `errors=0`.

## Cobertura

Fuente: `backend/target/site/jacoco/jacoco.csv` generado por `jacoco-maven-plugin 0.8.16` en la
ejecución de `mvn -B clean verify` (1.185 bytes, 2026-12-09 10:14). Suma de columnas
`LINE_COVERED`/`LINE_MISSED`; no se estima ningún valor. Contraste con SonarQube 9.9.8:
`line_coverage = 89.6`, `coverage = 86.0` (incluye ramas), `uncovered_lines = 8`, `lines_to_cover = 77`,
`new_coverage = 83.6`, `new_line_coverage = 89.7`.

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Código nuevo/modificado (iteración 3) | 85,19 % de línea (23/27) en el nuevo `ApiErrorController`; Sonar `new_coverage` 83,6 %, `new_line_coverage` 89,7 % | 80% | Sí |
| Conjunto del backend, sin `com.apphouse.Application` | 91,89 % de línea (68/74) | 80% | Sí |
| Global (informativa) | 89,61 % de línea (69/77); 93,37 % de instrucción (310/332) | n/a | n/a |

Notas: el `check` de JaCoCo (`BUNDLE`, `LINE ≥ 0.80`) se ejecuta en `verify` e informa
`All coverage checks have been met.` Única exclusión: `com.apphouse.Application` (bootstrap sin
lógica). Las 8 líneas no cubiertas son 2 de `Application`, 2 del mapeo de `ConstraintViolationException`
en `GlobalExceptionHandler` (preexistentes) y 4 de `ApiErrorController` (ramas de 400 y 415 en
`resolveCode`/`resolveMessage`; ver VAL-012). Cobertura de ramas del nuevo controlador: 11/16.

## Calidad

Herramienta de métricas: SonarQube 9.9.8 (servicio `sonarqube:9000`), análisis ejecutado con
`sonar-maven-plugin 4.0.0.4121` sobre `app-house-backend`; `ANALYSIS SUCCESSFUL`; issues abiertos: 0;
0 bugs, 0 vulnerabilidades, 0 code smells.

| Métrica | Valor | Umbral | Cumple |
|----------|----------|----------|----------|
| Complejidad | Ciclomática total 35 (SonarQube); cognitiva 4 | informativa | n/a |
| Duplicación | 0,0 % (`duplicated_lines_density = 0.0`, `duplicated_blocks = 0`, `duplicated_lines = 0`); duplicación en código nuevo 0,0 % | 5% | Sí |
| Warnings | 0 issues; 0 líneas `[WARNING]` en Maven; `ncloc = 268`, 13 ficheros | informativa | n/a |

**Quality Gate de SonarQube: `ERROR`.** La única condición en rojo es
`new_security_hotspots_reviewed = 0.0` (umbral 100) porque hay **1 security hotspot HIGH en estado
`TO_REVIEW`** en `ApiErrorController.java:27` («Make sure allowing safe and unsafe HTTP methods is safe
here», por el `@RequestMapping("/error")` sin método restringido). No es una vulnerabilidad (0
vulnerabilidades) sino una revisión pendiente; ver VAL-009. El resto de condiciones está en verde
(`new_coverage 83.6 ≥ 80`, `new_duplicated_lines_density 0.0 ≤ 3`, ratings 1.0). Governance no fija el
Quality Gate de SonarQube como umbral; los umbrales de Governance (cobertura ≥ 80 % y duplicación
≤ 5 %) se cumplen.

## Rendimiento e integraciones

Sin umbral definido en Governance: valores informativos. Medición sobre el jar
`target/app-house-backend-0.1.0-SNAPSHOT.jar`:

- Arranque (perfil por defecto, puerto 18083): `Started Application in 10.394 seconds (process running
  for 12.917)`.
- `GET /api/v1/ping`: `200` `{"status":"ok"}` (29,8 ms en la primera petición del perfil por defecto;
  11,0 ms en la primera del perfil `local`).
- `GET /actuator/health`: `200` `{"status":"UP","groups":["liveness","readiness"]}` (~8 ms).
- `GET /v3/api-docs` (perfil `local`): `200`, 0,66 s.
- Integraciones: sin base de datos, Redis ni servicios externos en el alcance. No aparecen errores de
  autoconfiguración en el arranque; actuator `UP`; contrato OpenAPI generado en ejecución.
- Tiempo de build (`mvn -B clean verify`): 01:37 min.

## Secretos

Búsqueda real ejecutada en `backend/` excluyendo `target/`:

```bash
grep -rInE '(password|passwd|pwd|secret|token|api[_-]?key|apikey|credential|access[_-]?key|private[_-]?key)[[:space:]]*[:=][[:space:]]*[^[:space:]]+' --exclude-dir=target .
grep -rInE 'AKIA[0-9A-Z]{16}|BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|xox[baprs]-|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9]{20,}' --exclude-dir=target .
grep -rIniE 'password|secret|token|api.?key|credential' --exclude-dir=target .
```

Sin coincidencias de credenciales ni patrones de alta confianza. Las únicas coincidencias de la
búsqueda genérica son inocuas: `README.md:38` («No hay credenciales ni secretos…») y dos literales
`"secret-resource"` en `GlobalExceptionHandlerTest` usados como valor ficticio para verificar que no
se filtra. SonarQube: 0 vulnerabilidades. `application.yml` y `application-local.yml` no contienen
credenciales (único valor externo `${SERVER_PORT:8080}`).

| Ámbito | Resultado |
|----------|----------|
| Código | Sin hallazgos (los literales de test no son secretos) |
| Configuración | Sin hallazgos |

## Cumplimiento de estándares

| Estándar | Cumple | Observaciones |
|----------|--------|---------------|
| Spring | Sí (con excepción documentada) | Java 21 (runtime OpenJDK 21.0.13), Spring Boot 4.2.0, hexagonal por dominios, constructor injection (`PingController`, `PingResponseMapper` `@Component`), DTOs `record`, `@RestControllerAdvice` + `ErrorController` propio, OpenAPI en código (bean `OpenAPI`), SLF4J sin datos sensibles, sin field injection ni lógica de negocio en controller. `spring.md` exige Spring Boot 3.x: la excepción a Boot 4.2.x está documentada en DESIGN-001 (SEC-001/SEC-002, SECURITY-001) y amparada por la jerarquía normativa, pero **requiere aprobación formal en Review** (Gestión de Excepciones y RSK-011). |
| Angular | N/A | HIST-001 excluye el frontend; sin cambios en `frontend/`. |
| Git | No | Rama `feature/HIST-001-backend-skeleton` conforme; 17 commits desde `master`, todos con formato `tipo: descripción` y cita `(HIST-001)` (0 incumplen, verificado con `git log --format='%s' master..HEAD`); sin commits en `master` (`master` sigue en `61f3945`). Incumple por VAL-003 (rama no publicada, sin upstream ni PR; `git ls-remote --heads origin` falla con `could not read Username for 'https://github.com'`) y por VAL-011 (árbol de trabajo con cambios fuera de alcance). Ambos son bloqueos/incidencias de proceso, no defectos de código. |

### Plataforma verificada frente a DESIGN-001 iteración 3

Árbol real (`mvn -B dependency:tree`), contraste con el diseño aprobado:

| Componente | Diseño (iteración 3) | Real medido | Cumple |
|---|---|---|---|
| Spring Boot | 4.2.x (`4.2.0` o superior) | `4.2.0` | Sí |
| Spring Framework | ≥ 7.0.9 | `7.1.0` (`spring-webmvc`, `spring-web`, `spring-core`) | Sí |
| Tomcat | Parcheado (SEC-001: ≥ 10.1.58 / gestionado por Boot 4.2) | `tomcat-embed-core 11.0.27` | Sí |
| springdoc | 3.2.x | `3.2.1` | Sí |
| ArchUnit | 1.5.x | `1.5.1` | Sí |
| JaCoCo | 0.8.16 | plugin `0.8.16` (log de build y `pom.xml`) | Sí |
| AssertJ (SEC-006) | ≥ 3.27.7 | `3.27.7` | Sí |
| Jackson | No fijado en el diseño | `tools.jackson.core` 3.1.8 (+ `jackson-annotations 2.21`) | Informativo; Security debe confirmar avisos |
| Java | 21 | OpenJDK 21.0.13.1 | Sí |

No quedan versiones críticas previas en el árbol: no aparecen Tomcat 10.1.40, Spring 6.2.6,
springdoc 2.7.0, ArchUnit 1.3.0 ni JaCoCo 0.8.12 (`grep` sobre el árbol de dependencias). La
verificación de avisos OSV/Dependency-Check de las nuevas versiones corresponde a Security
(SECURITY-002), no a este Harness.

### Contradicciones documentales detectadas (VAL-010)

- RSK-002 sigue diciendo «springdoc compatible con la **3.4.x** elegida» (DESIGN-001, sección Riesgos).
- La tabla de dependencias del diseño lista `spring-boot-starter-web`; el `pom.xml` usa
  `spring-boot-starter-webmvc`, renombrado en Spring Boot 4.
- El árbol de estructura del diseño y el del README no incluyen `shared/api/docs/OpenApiConfiguration`
  ni `shared/api/error/ApiErrorController`.
- La tabla «Testing y cobertura» del diseño no lista `ApiErrorControllerTest` ni
  `ApiDocsDisabledByDefaultTest` (el plan de iteración 3, tarea 28, sí exige prueba del `/error`).
- (Contexto histórico) «Situación actual» sigue describiendo el repositorio sin `backend/`; es el
  estado previo al cambio y no se considera contradicción operativa.

### Desviaciones declaradas por Development

1. **ArchUnit con API programática**: aceptable; 5 reglas ejecutadas, motivo documentado en el test.
2. **Metadatos OpenAPI mediante bean `OpenAPI`** (springdoc no expone `info.*`): aceptable; mismos
   valores y verificados en el test de integración y en ejecución real.
3. **`spring-boot-starter-webmvc`/`spring-boot-webmvc-test`** (renombrado de starters en Boot 4):
   aceptable; es el starter correcto en 4.2.0. Debe reflejarse en DESIGN-001 (VAL-010).
4. **`/v3/api-docs` deshabilitado por defecto y habilitado solo en `local`** (SEC-007): aceptable;
   verificado en ejecución (404 en `default`, 200 con metadatos en `local`).
5. **`ApiErrorController` para `/error`** (SEC-008): aceptable; devuelve `ErrorResponse` sin Whitelabel
   ni traza, cubierto por 3 pruebas. Introduce el hotspot de SonarQube (VAL-009) y una cobertura
   parcial de 400/415 (VAL-012).

## Test de regresión (solo Bugfix)

N/A — Loop Feature.

## Integridad de pruebas existentes (solo Refactor)

N/A — Loop Feature. El delta de la iteración 3 añade `ApiErrorControllerTest` (3 tests) y
`ApiDocsDisabledByDefaultTest` (1 test), amplía `PingApiIntegrationTest` (6 tests) y ajusta imports de
Spring Boot 4; no se elimina ni desactiva ningún test (`git diff debca2e..HEAD`, sin `@Disabled`).

## Criterios de aceptación

| Criterio | Evidencia | Resultado |
|----------|-----------|----------|
| CA1. `mvn verify` en `backend/` compila y pasa todas las pruebas | `mvn -B clean verify` → `BUILD SUCCESS`, `Tests run: 27, Failures: 0, Errors: 0, Skipped: 0`, 01:37 min | Cumple |
| CA2. `GET /api/v1/ping` responde 200 con `{"status":"ok"}` | `PingApiIntegrationTest.pingReturns200WithExactJson` y `PingControllerTest`; ejecución real del jar (perfiles `default` y `local`): `200` `{"status":"ok"}` | Cumple |
| CA3. Existe `@RestControllerAdvice` con un test de un error de validación | `GlobalExceptionHandler` + `GlobalExceptionHandlerTest.methodArgumentNotValidReturns400WithFieldDetail` (400, `VALIDATION_ERROR`, `details[0].field=name`); 7 tests de error (validación, `ConstraintViolation`, 400 malformed, 404, 405, 415, 500 sin fuga) | Cumple |
| CA4. El contrato OpenAPI se genera desde el código | Perfil por defecto: `GET /v3/api-docs` → **404** `NOT_FOUND` (SEC-007). Perfil `local`: `GET /v3/api-docs` → **200**, `openapi 3.1.0`, `info.title = "app-house API"`, `info.version = "v1"`, `paths` incluye `/api/v1/ping`; test `apiDocsContainsPingRouteAndMetadata` y `ApiDocsDisabledByDefaultTest` | Cumple |
| CA5. JaCoCo configurado en el pom y genera CSV en `mvn verify`; cobertura ≥ 80 % del código nuevo | `jacoco-maven-plugin 0.8.16` (`prepare-agent`, `report` CSV/HTML/XML, `check` `LINE ≥ 0.80`); CSV presente; `All coverage checks have been met.`; 85,19 % del nuevo controlador y 91,89 % del conjunto sin bootstrap | Cumple |
| CA6. Ningún secreto en código ni en configuración | `grep` de patrones y de alta confianza sin coincidencias reales; `application.yml`/`application-local.yml` sin credenciales; SonarQube 0 vulnerabilidades | Cumple |

Verificaciones HTTP ejecutadas contra el jar empaquetado (perfil por defecto, puerto 18083):

| Petición | Resultado real |
|---|---|
| `GET /api/v1/ping` | `200` `{"status":"ok"}` |
| `GET /v3/api-docs` | `404` `{"code":"NOT_FOUND","message":"Recurso no encontrado",...}` |
| `GET /error` | `500` `{"code":"INTERNAL_ERROR","message":"Error interno","details":[],...}` (sin traza) |
| `GET /error` con `Accept: text/html` | `406` sin Whitelabel HTML |
| `GET /api/v1/inexistente` | `404` `{"code":"NOT_FOUND",...}` |
| `POST /api/v1/ping` (y con JSON) | `405` `{"code":"METHOD_NOT_ALLOWED","message":"Metodo no permitido",...}` |
| `GET /actuator/health` | `200` `{"status":"UP","groups":["liveness","readiness"]}` |
| `GET /actuator/env` | `404` `NOT_FOUND` |
| `GET /swagger-ui.html` | `404` `NOT_FOUND` |

`400 MALFORMED_REQUEST`, `415 UNSUPPORTED_MEDIA_TYPE` y el 500 del catch-all sin fuga se verifican con
la suite (`GlobalExceptionHandlerTest`), no con peticiones reales, porque ningún endpoint de producción
consume cuerpo ni fuerza una excepción no controlada. El 500 de `/error` sí se verificó en ejecución
real (sin traza ni mensaje interno).

## Hallazgos

### Estado de los hallazgos de la iteración 2

| ID | Severidad | Descripción | Estado en iteración 3 | Evidencia |
|----|----|----|----|----|
| VAL-001 | Alta (it. 1) | Errores de framework 404/405/415 devueltos como 500 | **Cerrado** | Handlers específicos; 404/405 reales verificados; 415/400 cubiertos por test |
| VAL-002 | Media (it. 1) | DESIGN-001/ADR-001/VALIDATION-001 sin versionar | **Cerrado** | `git ls-files` devuelve los tres (y `SECURITY-001`); historial en commits `08e2de5`, `f0d7830`, `45ebf8f`, `2ee7b23`, `35bd07d` |
| VAL-003 | Media | Sin PR y rama sin publicar | **Abierto** (bloqueo externo) | `git branch -vv` sin upstream; `git ls-remote --heads origin` → `fatal: could not read Username for 'https://github.com'`; `gh` no instalado |
| VAL-004 | Media (it. 1) | OpenAPI con metadatos por defecto | **Cerrado** | Perfil `local`: `info.title = "app-house API"`, `info.version = "v1"`, ruta presente |
| VAL-005 | Baja (it. 1) | `.gitignore`/wrapper | **Cerrado** | `.gitignore` correcto; README sin wrapper; `git ls-files backend/target` → 0 |
| VAL-006 | Baja (it. 1) | Mapper instanciado con `new` | **Cerrado** | `PingResponseMapper` `@Component`, inyectado por constructor |
| VAL-007 | Baja (it. 1) | Faltaban tests de 404/405/415/400 | **Cerrado** | `GlobalExceptionHandlerTest` (7) + integración (404/405) en verde |
| VAL-008 | Baja (it. 2) | DESIGN-001 sincronizado sin commitear | **Cerrado** | Diseño commiteado y alineado (`2ee7b23`, `35bd07d`); `git status` no muestra cambios en `docs/design` |

### Hallazgos abiertos y nuevos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| VAL-003 | Media (proceso/externa, no defecto de código) | Rama sin publicar y sin PR por falta de credenciales de `origin`; confirmado con `git ls-remote` y ausencia de `gh`. Impacto: no invalida el Quality Gate técnico, pero impide cumplir el Git Standard (PR obligatoria), actualizar la PR con los informes y cerrar Review/merge. Requiere acción humana o cambio de entorno. | Abierto |
| VAL-009 | Media | Security hotspot de SonarQube en estado `TO_REVIEW` (probabilidad HIGH) en `ApiErrorController.java:27`: `@RequestMapping("/error")` sin `method`, por lo que el endpoint admite cualquier verbo HTTP. Consecuencia: el Quality Gate de SonarQube queda en **ERROR** (`new_security_hotspots_reviewed = 0.0`, umbral 100). No es una vulnerabilidad (0 vulnerabilidades) y el comportamiento es intencionado (el despacho de error puede originarse en cualquier método), pero debe revisarse y marcarse como «Safe» con justificación, o restringirse el mapeo, antes de Review. | Abierto |
| VAL-010 | Baja (documentación) | DESIGN-001 iteración 3 y README contienen referencias desactualizadas/contradictorias con la implementación: RSK-002 menciona «la 3.4.x elegida»; la tabla de dependencias dice `spring-boot-starter-web` frente a `spring-boot-starter-webmvc` real; los árboles de estructura omiten `OpenApiConfiguration` y `ApiErrorController`; la tabla de pruebas del diseño no lista `ApiErrorControllerTest` ni `ApiDocsDisabledByDefaultTest`. No afecta a código ni métricas; Documentation debe sincronizar. | Abierto |
| VAL-011 | Baja (proceso) | El árbol de trabajo no está limpio en el repositorio completo, contra lo declarado: 37 entradas en `git status --porcelain`, de las que 36 están fuera de alcance. De los 32 ficheros modificados, **29 solo cambian el fin de línea** (CRLF→LF; `git diff -w` no muestra contenido distinto) y son `docs/framework/` (harness, loops, standards), `docs/templates/`, `AGENTS.md`, `README-fase2.md`, `sync-framework.ps1` y `.opencode/agents/validation.md`; 3 sí cambian contenido (`.opencode/agents/architecture.md`, `.opencode/agents/dev-backend.md` y este `VALIDATION-001.md`, este último intencionado). Hay además 5 agentes nuevos sin seguimiento (`dev-frontend`, `devops`, `documentation`, `review`, `security`). Ningún cambio afecta a `backend/`, `docs/design`, `docs/adr` ni `docs/reports` salvo este informe. Deben excluirse de la PR o tramitarse como cambio aparte para no exceder el alcance aprobado. | Abierto |
| VAL-012 | Baja | Cobertura parcial del nuevo `ApiErrorController` (85,19 % de línea; ramas 11/16): no hay pruebas de las ramas 400 `MALFORMED_REQUEST` y 415 `UNSUPPORTED_MEDIA_TYPE` del `/error` (las 4 líneas no cubiertas son las de `resolveCode`/`resolveMessage` para esos estados). No bloquea (cobertura ≥ 80 %), pero conviene cubrirlas alineando con SEC-008 y con las pruebas del advice. | Abierto |

## Resultado

Resultado: Aprobado

Harness de retorno (si Rechazado): N/A — no aplica. El Loop continúa en Security (SECURITY-002).

Justificación: se cumplen las condiciones del Quality Gate de `validation.md`: compilación correcta,
27/27 pruebas en verde, cobertura del código nuevo (85,19 % de línea; 83,6 % de `new_coverage`) y del
conjunto (91,89 % sin bootstrap) por encima del 80 %, duplicación 0,0 % ≤ 5 %, sin secretos, sin
vulnerabilidades y los 6 criterios de aceptación verificados con evidencia. Los hallazgos que
motivaron el rechazo de Security (SEC-001/SEC-002) están corregidos a nivel de plataforma: el árbol
real usa Spring Boot 4.2.0, Spring Framework 7.1.0 y Tomcat 11.0.27, y `/error` y `/v3/api-docs`
cumplen lo pedido en SEC-007/SEC-008. La confirmación de ausencia de avisos críticos con OSV es
responsabilidad de Security.

Alcance de lo que bloquea y lo que no:

- **Bloqueado:** publicación de la rama y creación/actualización de la PR (VAL-003, externo), cierre de
  Git Standard, decisión final de Review y merge; y, para el Quality Gate propio de SonarQube, la
  revisión del hotspot (VAL-009), que debe resolverse antes de Review si ese gate se usa en CI.
- **No bloqueado:** la validez técnica de la entrega, el avance a Security (que debe re-escanear las
  nuevas versiones y cerrar SEC-001..SEC-008), Documentation y DevOps. VAL-010, VAL-011 y VAL-012
  (Baja) no bloquean el gate y deben atenderse antes de Review o justificarse.

## Recomendaciones

- **Humano/DevOps del repositorio:** habilitar credenciales de `origin`, publicar la rama y abrir la PR
  vinculada a HIST-001, adjuntando VALIDATION-001, SECURITY-001 y los informes posteriores.
- **Development:** revisar el hotspot de SonarQube de `ApiErrorController` (marcar «Safe» con
  justificación en SonarQube o restringir los métodos del mapeo) y añadir pruebas de `/error` para 400
  y 415 (VAL-009, VAL-012).
- **Documentation:** sincronizar DESIGN-001 (RSK-002, starter `webmvc`, árbol de estructura y tabla de
  pruebas) y el README, y publicar el contrato OpenAPI desde el perfil `local`, indicando que incluye
  también `/error` (VAL-010).
- **Development/equipo:** excluir de la PR los cambios de framework/agentes no relacionados con
  HIST-001 (VAL-011) o versionarlos en un cambio independiente.
- **Security:** re-ejecutar el análisis de dependencias sobre Spring Boot 4.2.0 / Spring 7.1.0 /
  Tomcat 11.0.27 / Jackson 3.1.8 y cerrar SEC-001..SEC-008 con evidencia.
- **Review:** resolver VAL-003 y VAL-009 antes de la decisión final; el resto de hallazgos son de
  severidad Baja o externos y no alteran la recomendación técnica favorable.

## Anexo: evidencia de ejecución

| Comprobación | Comando | Resultado real |
|---|---|---|
| Rama y commit | `git branch --show-current`; `git rev-parse HEAD` | `feature/HIST-001-backend-skeleton`; `35bd07d8760d91ee0028826e93518719cf5b1882` |
| Fecha | `date +%F` | `2026-12-09` |
| Estado del árbol (alcance) | `git status --porcelain -- backend docs/design docs/adr`; `git status --porcelain -- docs/reports` | vacío en `backend`, `docs/design`, `docs/adr`; en `docs/reports` solo ` M docs/reports/VALIDATION-001.md` (este informe, sin commitear); 36 entradas fuera de alcance (VAL-011) |
| Build y pruebas | `mvn -B clean verify` (en `backend/`) | `BUILD SUCCESS`, 27/27, `All coverage checks have been met.`, 01:37 min |
| Cobertura | lectura de `backend/target/site/jacoco/jacoco.csv` y `jacoco.xml` | 69/77 líneas (89,61 %); 68/74 (91,89 %) sin `Application`; nuevo controlador 23/27 (85,19 %) |
| Calidad | `mvn org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.projectKey=app-house-backend ...` | `ANALYSIS SUCCESSFUL`; duplicación 0,0 %; complejidad 35; cognitiva 4; 0 issues; 1 hotspot TO_REVIEW; QG Sonar `ERROR` solo por `new_security_hotspots_reviewed` |
| Plataforma | `mvn -B dependency:tree -DoutputFile=…` | Boot 4.2.0, Spring 7.1.0, Tomcat 11.0.27, springdoc 3.2.1, ArchUnit 1.5.1, AssertJ 3.27.7, JaCoCo 0.8.16 |
| Ejecución real (`default`) | jar en puerto 18083 + `curl` | ping 200; api-docs 404; `/error` 500 `ErrorResponse`; 404/405; actuator `UP`; env y swagger 404 |
| Ejecución real (`local`) | jar con `--spring.profiles.active=local` en puerto 18084 | ping 200; `/v3/api-docs` 200 (`app-house API`/`v1`, rutas `/api/v1/ping` y `/error`); Swagger UI 200 |
| Versionado de artefactos | `git ls-files`; `git log --oneline -- <ficheros>` | DESIGN-001, ADR-001, VALIDATION-001 y SECURITY-001 versionados |
| Publicación | `git ls-remote --heads origin`; `git branch -vv` | fallo de credenciales; sin upstream; sin PR (VAL-003) |
| Secretos | `grep` de patrones en `backend/` (sin `target/`) | sin credenciales; solo frase del README y literales de test |
