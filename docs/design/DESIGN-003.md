# DESIGN-003

## Metadatos

| Campo | Valor |
|---------|---------|
| Diseño | DESIGN-003 |
| Tipo de Loop | Feature |
| Modo | Completo |
| Elemento de origen | HIST-003 — Actualización de springdoc y resolución de hotspot heredado en `ApiErrorController` (`docs/backlog/HIST-003.md`) |
| Pull Request | #7 — https://github.com/LuisMiguel/app-house/pull/7 (`feature/HIST-003-springdoc-hotspot` → `master`, abierta el 2026-12-15) |
| ADR relacionados | ADR-005 (nuevo: mapeo explícito de verbos en `/error` y cierre de `java:S3752`) |
| Autor | Architecture Harness (agente `architecture`) |
| Fecha | 2026-12-15 |
| Iteración | 2 — adenda de re-ejecución (ver «8. Re-ejecución de Architecture») |

## Resumen

HIST-003 cierra tres hallazgos heredados mediante un cambio **mínimo y acotado al backend**:

1. **SEC-001 (Media)**: `org.springdoc:springdoc-openapi-starter-webmvc-ui` pasa de `3.2.1` a `3.3.0`
   en `backend/pom.xml` (una sola línea de propiedades).
2. **VAL-009 / SEC-009 / VAL-005 / SEC-004 (Media/Baja)**: el security hotspot `java:S3752` de
   `ApiErrorController.java:27` deja el Quality Gate de SonarQube en `ERROR`
   (`new_security_hotspots_reviewed = 0`). Se resuelve **fijando explícitamente en el código los siete
   verbos** que `/error` ya atiende (`openapi.json` los publica) y, si el analizador sigue marcando el
   hotspot —porque el mapeo admite verbos no seguros, que es inevitable en un despacho de error—,
   marcándolo **«Safe» con justificación documentada**. Ambas rutas son las que admite el CA4.
3. **VAL-012 (Baja)**: se añaden dos pruebas a `ApiErrorControllerTest` para las ramas 400
   `MALFORMED_REQUEST` y 415 `UNSUPPORTED_MEDIA_TYPE`, que cubren las 4 líneas hoy sin cubrir de
   `resolveCode`/`resolveMessage`, y que además verifican el mapeo restringido en un verbo **no seguro**
   (`POST`).

No se rediseña `resolveCode`/`resolveMessage`, no se toca la imagen Docker ni Compose, no hay frontend y
no se amplía el alcance.

**La decisión de fondo (ADR-005)**: el contrato de `/error` exige atender **cualquier verbo** porque el
despacho de error conserva el método original de la petición; restringirlo a verbos seguros rompería el
contrato aprobado en DESIGN-001 (`/error` «expuesto … para todos los verbos»). Por eso la restricción
explícita se hace **enumerando los siete verbos que ya atiende** (contrato idéntico, byte a byte, al de
`docs/api/openapi.json`) y no recortando el conjunto.

### Definition of Ready

| Criterio | Evidencia en HIST-003 | Estado |
|---|---|---|
| Contexto: elemento de origen | `docs/backlog/HIST-003.md`. Cadena de origen registrada: SEC-001 y SEC-004 (`SECURITY-002.md`), VAL-005 (`VALIDATION-002.md`), heredados de VAL-009/SEC-009 (`VALIDATION-001.md`/`SECURITY-001.md`), y VAL-012 (`VALIDATION-001.md`) | Cumple |
| Alcance: descripción clara | Secciones «Descripción» y «Alcance» con incluido y excluido explícitos | Cumple |
| Aceptación: criterios | 5 criterios de aceptación numerados y verificables | Cumple |
| Dependencias | «Dependencias: HIST-001 aprobado, HIST-002 aprobado». Ambas tienen decisión final emitida el 2026-12-14: REVIEW-001 («Aprobado con observaciones», EXC-005) y REVIEW-002 («Aprobado con observaciones», EXC-004). Su código está integrado en `master`: `master` (commit `2ce757e`) contiene `backend/` con el esqueleto de HIST-001 y los seis artefactos de despliegue de HIST-002 | Cumple |
| Prioridad | «Prioridad: Media» | Cumple |

**Observación de trazabilidad (no bloqueante, se ratifica al aprobar este diseño).** La decisión final de
REVIEW-001 dice que VAL-012 «requiere asignación explícita» y no nombra a HIST-003. HIST-003 declara esa
asignación en su cabecera («Heredado de HIST-001 — Hallazgo VAL-012 …, cuya asignación explícita exige la
decisión final de REVIEW-001 (EXC-005, 2026-12-14)»). La aprobación de este DESIGN por la persona
responsable es el acto que ratifica esa asignación; hasta entonces queda registrada como RSK-033.

### Modo

Loop Feature ⇒ modo **Completo** conforme a `docs/framework/harness/architecture.md`. Se registra
igualmente la evaluación de las cinco condiciones de escalado (más abajo), que confirmarían el modo
Completo si el Loop fuera Bugfix o Refactor.

## Alcance

### Incluido

- `backend/pom.xml`: `springdoc.version` `3.2.1` → `3.3.0`.
- `backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java`: métodos HTTP explícitos
  en el mapeo de `/error` (`GET, HEAD, POST, PUT, PATCH, DELETE, OPTIONS`) y Javadoc de justificación.
  **Sin cambios** en `resolveStatus`, `resolveCode`, `resolveMessage` ni `resolvePath`.
- `backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java`: dos pruebas nuevas
  (400 `MALFORMED_REQUEST` por `GET`; 415 `UNSUPPORTED_MEDIA_TYPE` por `POST`).
- Verificación del contrato OpenAPI generado (`/v3/api-docs` con perfil `local`) contra
  `docs/api/openapi.json`; republicación del JSON solo si el diff es inocuo (ver «Contrato OpenAPI»).
- `mvn -B clean verify` en `backend/` y análisis de SonarQube con comprobación del hotspot y del Quality
  Gate (CA2, CA4, CA5).
- Evidencia con Docker aportada por una persona en Windows (`docs/evidence/E0-HIST-003.md`), guion incluido
  en esta sección, para la verificación de la imagen reconstruida en DevOps.
- Registro de la resolución del hotspot en SonarQube (marcado «Safe») si el análisis demuestra que el
  mapeo explícito no basta.
- `docs/design/DESIGN-003.md` y `docs/adr/ADR-005.md`.

### Excluido

- Cualquier cambio funcional en endpoints de negocio (`PingController`, `PingService`,
  `PingResponseMapper`) ni en `application*.yml`.
- Rediseño de `resolveCode`/`resolveMessage`/`resolveStatus`/`resolvePath`: solo se prueban, no se
  modifican.
- Cambios en `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`,
  `.gitattributes` o `.gitignore` (artefactos de HIST-002; reconstruir la imagen **no** es modificarla).
- Maven Wrapper y fijación de la versión de Maven (DEP-004, asignado a HIST-007).
- Actualizaciones del «Dependency Management» del BOM de Spring Boot (p. ej. `logback-core 1.6.6 →
  1.6.8`, registrado por SECURITY-002): se resuelven al actualizar Spring Boot, fuera de esta historia.
- Frontend: `frontend/` solo contiene `.gitkeep`; no aplica Development Frontend.
- Seguridad de usuarios, base de datos, Redis, CI/CD y despliegue a entornos reales.

## Situación actual

- **Dependencia.** `backend/pom.xml:23` declara `<springdoc.version>3.2.1</springdoc.version>`; la
  dependencia directa se declara en `backend/pom.xml:41-45`
  (`org.springdoc:springdoc-openapi-starter-webmvc-ui`). La propiedad es la única fuente de versión del
  proyecto. SECURITY-002 (Media, SEC-001) y REVIEW-002 registraron que
  `mvn -B versions:display-dependency-updates` ofrece `3.2.1 -> 3.3.0`; el padre
  `spring-boot-starter-parent 4.2.0` ya es la última versión disponible, así que **no hay** otra
  actualización pendiente en «Dependencies».
- **Hotspot.** `backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java:27` declara
  `@RequestMapping("/error")` sin atributo `method`. SonarQube 9.9.8 lo marca con `java:S3752`
  (probabilidad HIGH, estado `TO_REVIEW`, clave `AaJaT8oax7INqztRch2c`, creado el 2026-12-09), lo que
  deja el Quality Gate del proyecto en `ERROR` por `new_security_hotspots_reviewed = 0.0` (umbral 100).
  SonarQube no reporta vulnerabilidades (`/api/issues/search` → 0 issues): es una **revisión pendiente**,
  no un defecto.
- **Contrato de error.** `docs/api/openapi.json:35-162` publica `/error` con **siete operaciones**:
  `get`, `put`, `post`, `delete`, `options`, `head`, `patch` (ninguna `trace`). DESIGN-001 (aprobado)
  documenta que `/error` se expone «para todos los verbos (el despacho de error del contenedor puede
  originarse en cualquier método)» (`docs/design/DESIGN-001.md:224-229`) y `backend/README.md:110,123`
  lo repite («cualquier verbo»). El comportamiento real por estado (400/404/405/415/500) está cubierto
  por pruebas, no por el contrato.
- **Pruebas y cobertura de partida** (VALIDATION-001, iteración 3, sobre `35bd07d`). El código de
  aplicación no ha cambiado desde entonces: REVIEW-001 lo declara («El código de `backend/src` no cambió
  desde el commit validado `35bd07d` hasta el merge») y REVIEW-002 lo confirma con
  `git diff --stat 28bfeee..HEAD -- backend/src backend/pom.xml frontend` vacío:
  - `ApiErrorControllerTest` tiene **3 pruebas** (`500`, `404`, `405`); **no** hay de `400` ni `415`.
  - `ApiErrorController`: **23/27 líneas** cubiertas (**85,19 %**), **ramas 11/16**. Las 4 líneas sin
    cubrir son las de `resolveCode` para `BAD_REQUEST` (línea 50) y `UNSUPPORTED_MEDIA_TYPE` (línea 53)
    y las de `resolveMessage` para esos dos códigos (líneas 60 y 63).
  - Conjunto del backend sin `com.apphouse.Application`: 68/74 líneas (91,89 %); global 69/77 (89,61 %).
    Duplicación 0,0 %, complejidad ciclomática 35 y cognitiva 4 (SonarQube 9.9.8).
- **Entorno.** Este agente **no dispone de Docker ni de Docker Compose** (DEPLOYMENT-001, VALIDATION-002 y
  SECURITY-002 lo acreditaron con `command -v docker` sin salida), por lo que no puede reconstruir ni
  escanear la imagen. Tampoco puede ejecutar `mvn` (su shell rechaza la orden), a diferencia de los
  agentes de Validation y Security, que sí lo ejecutaron en VALIDATION-001/002 y SECURITY-002 desde este
  mismo contenedor; la ejecución de `mvn verify` y del análisis de SonarQube corresponde a esos Harness.
  La API de OSV **sí** es accesible en el entorno del Harness y se consultó en la iteración 1 (ver
  «Verificación OSV»); en la iteración 2 el shell del agente solo admite `date`, por lo que la consulta no
  se ha podido repetir (ver §8 «Límites de esta sesión» y RSK-037).
- **Árbol de trabajo.** La rama `feature/HIST-003-springdoc-hotspot` se ha creado desde `master`.
  `git status --short` muestra `M docs/backlog/HIST-007.md`, una modificación **previa y ajena a esta
  historia** que no forma parte de este diseño y que no se incluirá en el commit (solo se versionan
  `docs/design/` y `docs/adr/`). Ver RSK-034.

## Causa raíz (solo Bugfix)

N/A (Loop Feature).

## Línea base y motivación (solo Refactor)

N/A (Loop Feature). La línea base de cobertura que exige el CA5 se toma igualmente de VALIDATION-001 y
figura en «Situación actual».

## Solución propuesta

### 1. Actualización de springdoc (`SEC-001`)

```xml
<properties>
    <java.version>21</java.version>
    <springdoc.version>3.3.0</springdoc.version>   <!-- 3.2.1 -> 3.3.0 (SEC-001) -->
    ...
</properties>
```

Un único cambio de valor: la dependencia, su `groupId`/`artifactId` y el resto del `pom.xml` no se tocan.
No se añaden dependencias, plugins ni propiedades nuevas.

- **Justificación**: es una actualización de parche/menor dentro de la misma línea 3.x de springdoc, que
  es la compatible con Spring Boot 4.2.x (la elegida en DESIGN-001 iteración 3). SECURITY-002 la registró
  como actualización disponible y REVIEW-002 la asignó a un «cambio de dependencias aparte».
- **Verificación de que existe**: `mvn -B versions:display-dependency-updates` (SECURITY-002, 2026-12-13)
  la propone desde el repositorio Maven, por lo que `3.3.0` está publicada en Maven Central. Este agente
  no puede confirmarlo por HTTP (solo tiene acceso de red a la API de OSV).
- **Avisos OSV**: consultados en este Harness (`3.3.0` → `{}`, cero avisos). Ver «Verificación OSV».

### 2. Mapeo explícito de verbos en `/error` (`VAL-009` / `SEC-009` / `VAL-005` / `SEC-004`)

```java
@RequestMapping(
        value = "/error",
        method = {
            RequestMethod.GET, RequestMethod.HEAD, RequestMethod.POST, RequestMethod.PUT,
            RequestMethod.PATCH, RequestMethod.DELETE, RequestMethod.OPTIONS
        })
public ResponseEntity<ErrorResponse> handleError(HttpServletRequest request) {
```

más el `import org.springframework.web.bind.annotation.RequestMethod;` y un Javadoc que documente **por
qué** se admiten verbos no seguros (el despacho de error conserva el método original y el contrato
aprobado en DESIGN-001 lo exige). El cuerpo del método y los cuatro métodos `resolve*` **no cambian**.

#### Por qué no basta «restringir a verbos seguros»

El despacho de error (`DispatcherType.ERROR`) traslada el método HTTP original. Si `/error` solo
aceptara `GET/HEAD/OPTIONS`:

- `POST /api/v1/inexistente` (hoy 404 `NOT_FOUND`, verificado en ejecución real en VALIDATION-001),
- `POST /api/v1/ping` (hoy 405 `METHOD_NOT_ALLOWED`),
- cualquier 415/400/500 originado en `PUT`, `PATCH` o `DELETE`,

dejarían de devolver `ErrorResponse` y caerían en la página de error por defecto del contenedor. Eso
incumple el CA de la historia («sin alterar el contrato de error») y el CA3 (las siete operaciones
publicadas en `docs/api/openapi.json` desaparecerían del contrato). **Por eso la restricción es
enumerativa, no selectiva**: los siete verbos que ya se atienden, ni uno más ni uno menos.

`TRACE` no se incluye: el contrato publicado no lo documenta (`docs/api/openapi.json:35-162`), Spring MVC
no lo despacha a controladores (`dispatchTraceRequest` deshabilitado por defecto en `FrameworkServlet`,
que delega en el contenedor) y añadirlo **sí** alteraría el contrato publicado.

#### Dos pasos para cerrar el hotspot: criterio de resolución

`java:S3752` es un **security hotspot** (revisión pendiente), no una vulnerabilidad, y su evaluación
depende de si el endpoint requiere protección CSRF. Un despacho de error admite verbos no seguros **por
diseño**, así que no se puede descartar que el analizador siga marcándolo aunque el mapeo sea explícito.
El CA4 admite las dos vías («restringido o marcado como *Safe* con justificación documentada»), y este
diseño las usa **en este orden**:

| Paso | Acción | Responsable | Criterio de cierre |
|---|---|---|---|
| 1 | Mapeo explícito de los 7 verbos y nuevo análisis de SonarQube | Development Backend | `new_security_hotspots_reviewed = 100` y `project_status` del Quality Gate sin esa condición en `ERROR` |
| 2 | Si el hotspot persiste (`TO_REVIEW`): marcarlo **«Safe»** con la justificación del ADR-005 y del Javadoc, y re-consultar el Quality Gate | Development Backend (con `SONAR_TOKEN`; si el agente no puede, la persona lo hace en la UI y aporta la captura en `E1-HIST-003`) | Ídem: `new_security_hotspots_reviewed = 100` |

En ambos casos, **CA4 se considera cumplido con el Quality Gate sin esa condición en rojo**. Si el
hotspot desaparece con el paso 1, el paso 2 no se ejecuta (no se marca «Safe» algo que ya no existe).

### 3. Pruebas de las ramas 400 y 415 (`VAL-012`, CA5)

Dos pruebas nuevas en `ApiErrorControllerTest`, con el mismo estilo que las existentes (MockMvc
standalone sobre `new ApiErrorController()`), sin mocks adicionales ni cambios en `setUp`:

| Prueba | Verbo | Atributos | Aserciones |
|---|---|---|---|
| `container400MapsToMalformedRequest` | `GET` | `ERROR_STATUS_CODE=400`, `ERROR_REQUEST_URI=/api/v1/ping` | `400`, `$.code = MALFORMED_REQUEST`, `$.message = Peticion mal formada`, `$.path = /api/v1/ping` |
| `container415MapsToUnsupportedMediaType` | `POST` | `ERROR_STATUS_CODE=415`, `ERROR_REQUEST_URI=/api/v1/ping` | `415`, `$.code = UNSUPPORTED_MEDIA_TYPE`, `$.message = Tipo de contenido no soportado`, `$.path = /api/v1/ping` |

Por qué así:

- Cubren exactamente las **4 líneas** señaladas por VAL-012 (`resolveCode`: casos `BAD_REQUEST` y
  `UNSUPPORTED_MEDIA_TYPE`; `resolveMessage`: los mismos dos códigos) y elevan las ramas de 11/16 a 13/16
  y las líneas de 23/27 a 27/27 (100 %).
- La prueba de 415 se hace con **`POST`**, que es el caso real (un 415 surge al enviar un `Content-Type`
  no soportado en una petición con cuerpo) y, sobre todo, **verifica el mapeo restringido en un verbo no
  seguro**: si alguien recortara el mapeo a verbos seguros, esta prueba fallaría con 405 en vez de 415.
  Es exactamente la comprobación que pide el CA5 («de modo que la restricción del mapeo quede verificada
  también en esos dos caminos de error»).
- No se añaden pruebas «de relleno» (prohibido por el Testing Standard): cada aserción verifica
  comportamiento observable del contrato.

### 4. Verificación OSV (ejecutada el 2026-12-15, iteración 1)

Ejecutada el **2026-12-15** contra `https://api.osv.dev/v1/query` con el ecosistema `Maven`, con la
consulta de control previa:

```
curl -s -X POST https://api.osv.dev/v1/query -H "Content-Type: application/json" \
  -d '{"package":{"name":"<groupId>:<artifactId>","ecosystem":"Maven"},"version":"<versión>"}'
```

| Rol | Artefacto | Versión | Respuesta de OSV | Lectura |
|---|---|---|---|---|
| **Control** | `org.apache.logging.log4j:log4j-core` | `2.14.1` | JSON con avisos: `GHSA-jfh8-c2jp-5v3q` (CVE-2021-44228, **Crítica**), `GHSA-7rjr-3q55-vv33` (CVE-2021-45046), `GHSA-p6xc-xr62-6r2g`, `GHSA-8489-44mv-ggj8`, `GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-h383-gmxw-35v2`, `GHSA-vc5p-v9hr-52mj` | **La API responde y la consulta está bien formada**; un `{}` no puede confundirse con un fallo de la API |
| **Objetivo (nuevo)** | `org.springdoc:springdoc-openapi-starter-webmvc-ui` | **`3.3.0`** | `{}` — **0 avisos** | **CA1: cumple** (sin vulnerabilidades conocidas) |
| Base (actual) | `org.springdoc:springdoc-openapi-starter-webmvc-ui` | `3.2.1` | `{}` — 0 avisos | Coherente con SECURITY-002 («OSV no reporta avisos para 3.2.1»); sirve de contraste de coordenada |

**Límite explícito de esta verificación:** la consulta es **por artefacto directo**. El salto de versión
puede arrastrar transitivas nuevas (swagger-core, etc.); su comprobación sobre el **árbol resuelto**
corresponde a Security con `mvn -B dependency:tree` + `querybatch` (como en SECURITY-002, 101 artefactos),
y se exige en el plan. No se estima: si esa consulta devuelve avisos críticos o altos, bloquea (CA1 y
Política de Seguridad de `governance.md`) y el Loop vuelve a Architecture.

No se fijan ni cambian **imágenes** ni versiones de plataforma (Java 21, Spring Boot 4.2.0, ArchUnit
1.5.1 y JaCoCo 0.8.16 quedan intactos), por lo que no hay verificación OSV de imágenes en este Harness;
la que corresponde a la imagen reconstruida la ejecuta la persona (ver «Evidencia con Docker») y la
valora DevOps/Security según el criterio duro de ADR-004.

### 5. Contrato OpenAPI (CA3)

- El contrato publicado **no debe cambiar**: al enumerar los siete verbos ya atendidos, springdoc genera
  las mismas siete operaciones de `/error`, el mismo `info.title = "app-house API"` e `info.version =
  "v1"` y los mismos esquemas (`PingResponse`, `ErrorDetail`, `ErrorResponse`).
- `docs/api/openapi.json` está generado con el perfil `local` sobre el puerto `8080`
  (`backend/README.md:112-121`). Validation lo regenera con el jar (`java -jar target/app-house-backend-*.jar
  --spring.profiles.active=local`) —**sin Docker**— y lo compara con el fichero versionado.
- **Criterio de aceptación de la comparación**: `info.title`, `info.version`, el conjunto de rutas y el
  conjunto de operaciones de cada ruta deben ser **idénticos**. Se toleran diferencias de orden de claves
  y de `servers` (que springdoc genera según el entorno, ya documentado en DESIGN-002). Cualquier
  operación añadida o eliminada, o cualquier cambio de esquema, es un **cambio de contrato** y detiene el
  Loop para volver a Architecture (Re-validación de `governance.md`).
- Si el JSON cambia solo en orden de claves o de `operationId` (`handleError`, `handleError_1`…), lo
  republica Documentation como sincronización **no sustantiva**, dejando constancia en el PR.

### 6. Orden de los Harness

**El orden estándar del Loop Feature encaja y NO se desvía**; por tanto **no se crea ADR por este motivo**
(ADR-005 existe por la decisión sobre el mapeo de `/error`, no por el orden). Orden aplicado:

```text
Architecture (Completo) → Aprobación de diseño (persona responsable)
→ Development Backend  (pom.xml + ApiErrorController + ApiErrorControllerTest; PR del Loop)
→ Development Frontend OMITIDO (sin código Angular: frontend/ solo contiene .gitkeep)
→ [E1-HIST-003 — solo si el agente no puede consultar SonarQube: persona aporta la evidencia]
→ Validation           (mvn verify, JaCoCo, SonarQube + Quality Gate, contrato OpenAPI, CA1-CA5)
→ Security             (OSV sobre el árbol resuelto, secretos, hotspot, cumplimiento)
→ Documentation        (república openapi.json si procede, README, sincroniza DESIGN/ADR)
→ [E0-HIST-003 — persona con Docker: reconstruye la imagen y la escanea]   ← evidencia, no Harness
→ DevOps               (verifica la imagen reconstruida y que SonarQube sigue operativo; DEPLOYMENT-003)
→ Review               (recomendación del agente + decisión final de la persona responsable)
```

Por qué encaja, punto por punto:

- **Development Backend** es el único Desarrollo: todo el cambio es Java + `pom.xml`.
- **Validation** no necesita Docker: `mvn verify` (compilación, 29 pruebas, JaCoCo), análisis de SonarQube
  (servicio `sonarqube:9000` del entorno, ya usado en VALIDATION-001/002) y regeneración del contrato con
  el jar en perfil `local`.
- **Security** tampoco: OSV por API + `dependency:tree` + búsqueda de secretos.
- **DevOps** es **obligatorio en Feature** (`governance.md`, Definition of Done) porque el cambio
  modifica **dependencias**; sus actividades 1-7 se ejecutan sobre artefactos que no cambian, y su única
  medición que requiere Docker (reconstruir la imagen con la dependencia nueva y escanearla) se resuelve
  con la evidencia que aporta la persona **antes** de invocar el Harness, que es exactamente el patrón
  E0 de la regla 12 de `AGENTS.md`. No se adelanta ni se parte en fases (a diferencia de HIST-002/ADR-002):
  su Entry Criteria (Validation y Security sin bloqueos) se cumple con el orden literal.
- **Review** cierra con la Pull Request abierta (Entry Criteria del Harness).

Nota para Review: HIST-003 necesitará su **propia** excepción de independencia de firma (equipo
unipersonal), porque EXC-004 (HIST-002) y EXC-005 (HIST-001) se declaran **no extensibles** a otras
historias. Se registra como RSK-035 y como tarea del plan; **no** se crea aquí.

### 7. Evidencia con Docker que aporta una persona (Windows)

Este contenedor **no tiene Docker**, y el cambio modifica la dependencia que viaja dentro del jar, de modo
que la imagen de `app-house-backend` cambia aunque `Dockerfile` y Compose no. DevOps necesita esa
comprobación. La evidencia la aporta la persona **antes de DevOps Fase única** y se registra en
`docs/evidence/E0-HIST-003.md` (reglas 11-12 de `AGENTS.md`): los agentes la **citan**, no la completan,
no la estiman y no la corrigen.

```powershell
# 0. Entorno, commit y árbol de trabajo
docker version
docker compose version
git rev-parse HEAD
git status --porcelain

# 1. Reconstruir la imagen forzando la resolución de springdoc 3.3.0
docker compose build --no-cache

# 2. Arranque limpio hasta healthy
docker compose down --remove-orphans
docker compose up -d --wait
docker compose ps

# 3. Contrato de error: no regresión en ejecución real
(Invoke-WebRequest http://localhost:8082/api/v1/ping -UseBasicParsing).Content
(Invoke-WebRequest http://localhost:8082/actuator/health/readiness -UseBasicParsing).Content
try { Invoke-WebRequest http://localhost:8082/api/v1/inexistente -UseBasicParsing } catch { $_.Exception.Response.StatusCode.value__ }
#   -> 404, cuerpo {"code":"NOT_FOUND","message":"Recurso no encontrado",...}
try { Invoke-WebRequest -Method POST http://localhost:8082/api/v1/ping -UseBasicParsing } catch { $_.Exception.Response.StatusCode.value__ }
#   -> 405, cuerpo {"code":"METHOD_NOT_ALLOWED","message":"Metodo no permitido",...}
# Nota: 400 MALFORMED_REQUEST y 415 UNSUPPORTED_MEDIA_TYPE no son provocables en ejecución real
# (ningún endpoint consume cuerpo); se acreditan con la suite, igual que en VALIDATION-001.

# 4. Dependencia realmente empaquetada
docker compose exec backend sh -c "unzip -l /app/app.jar | grep -i springdoc"
#   -> debe aparecer springdoc-openapi-starter-webmvc-ui-3.3.0.jar (y no la 3.2.1)

# 5. OSV de la imagen final (criterio duro de ADR-004)
osv-scanner --version
osv-scanner scan image app-house-backend:0.1.0

# 6. Metadatos y configuración efectiva
docker image inspect app-house-backend:0.1.0 --format "{{.Id}} {{.RepoDigests}} {{.Size}}"
docker compose config
docker history --no-trunc app-house-backend:0.1.0
```

Criterios de validez de la evidencia:

1. `docker compose ps` y `docker inspect --format "{{.State.Health.Status}}"` → `healthy`.
2. `/api/v1/ping` → `{"status":"ok"}`; readiness → `{"status":"UP"}`; 404 y 405 con el cuerpo
   `ErrorResponse` (es decir, `/error` sigue atendiendo `GET` y `POST`).
3. En el jar aparece `springdoc-openapi-starter-webmvc-ui-3.3.0.jar`.
4. `osv-scanner scan image` → `No issues found` (cero críticas y cero altas; criterio duro de ADR-004). Si
   aparecen, **no se relaja el criterio**: se registra y el Loop vuelve antes de Review.
5. `git rev-parse HEAD` coincide con el commit de la rama que se está revisando, y los seis artefactos de
   despliegue de HIST-002 no han cambiado (`git diff --stat <commit>..HEAD -- backend/Dockerfile
   backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` vacío).

Registro de la evidencia:

| Comprobación | Destino | Quién |
|---|---|---|
| `docker version`, `docker compose version`, `git rev-parse HEAD` | `docs/evidence/E0-HIST-003.md` y sección de entorno de DEPLOYMENT-003 | Persona; DevOps la cita |
| Build de la imagen, estado `healthy`, `ps`, `compose config` | `docs/evidence/E0-HIST-003.md` y DEPLOYMENT-003 | Persona; DevOps la cita |
| `/api/v1/ping`, readiness, 404 y 405 con `ErrorResponse` | `docs/evidence/E0-HIST-003.md` y CA2/CA3 de VALIDATION-003 | Persona; Validation la cita |
| `springdoc-openapi-starter-webmvc-ui-3.3.0.jar` dentro del jar | `docs/evidence/E0-HIST-003.md` y SECURITY-003 | Persona; Security la cita |
| `osv-scanner scan image` de la imagen final | `docs/evidence/E0-HIST-003.md` y SECURITY-003/DEPLOYMENT-003 | Persona; Security y DevOps la citan |
| Salida cruda completa (bloques de código con encabezado y commit) | `docs/evidence/E0-HIST-003.md` | Persona |

Si la evidencia no se aporta, DevOps registra el bloqueo y **no se emite DEPLOYMENT-003**: no se sustituye
por estimaciones (regla 7 de `AGENTS.md`).

**`E1-HIST-003` (condicional).** Solo se usa si Validation o Security no pueden ejecutar el análisis de
SonarQube desde este entorno (hoy sí pueden: lo hicieron en VALIDATION-001/002 y SECURITY-002). En ese
caso la persona aporta, **antes de Validation**, la salida de:

```powershell
# Evidencia a pegar en docs/evidence/E1-HIST-003.md
curl -s -u $env:SONAR_TOKEN: "http://sonarqube:9000/api/qualitygates/project_status?projectKey=app-house-backend"
curl -s -u $env:SONAR_TOKEN: "http://sonarqube:9000/api/hotspots/search?projectKey=app-house-backend&statuses=TO_REVIEW"
curl -s -u $env:SONAR_TOKEN: "http://sonarqube:9000/api/measures/component?component=app-house-backend&metricKeys=line_coverage,coverage,branch_coverage,duplicated_lines_density"
```

### 8. Re-ejecución de Architecture (iteración 2 — 2026-12-15): condiciones de la petición

Esta sección **no cambia ninguna decisión** de las secciones 1-7: es la adenda de la nueva ejecución del
Harness Architecture sobre el mismo elemento de origen. No se crea `DESIGN-004` porque ya existe diseño
para HIST-003 (Architecture, procedimiento: un solo DESIGN por elemento de origen; las re-ejecuciones se
registran como adenda fechada y suben la iteración). Como la iteración 1 **nunca fue aprobada** (tabla
«Aprobación» vacía), no hay aprobación previa que invalidar (Re-validación de `governance.md`).

| Condición pedida | Dónde se cumple | Estado en esta iteración |
|---|---|---|
| 1. Harness que intervienen y en qué orden; si el orden estándar no encaja, decirlo y proponer solución (+ ADR si es desviación) | Sección 6 «Orden de los Harness» y tabla «Harness aplicables» | **El orden estándar del Loop Feature encaja y no se desvía**: no procede ADR de orden (ADR-005 responde a la decisión del mapeo de `/error`, no al orden). La única dependencia extra es **evidencia**, no un Harness adelantado: `E0-HIST-003` (persona, Windows; no es un Harness) se aporta **antes** de invocar DevOps |
| 2. Si un paso requiere Docker (no disponible en este contenedor): comandos de la persona en Windows y registro de la evidencia | Sección 7 «Evidencia con Docker que aporta una persona (Windows)» | Se mantiene el guion PowerShell con criterios de validez y destino `docs/evidence/E0-HIST-003.md` (reglas 11-12 de `AGENTS.md`): la evidencia se **cita**, nunca se estima ni se completa. Hoy **no existe** (`docs/evidence/` solo contiene `E0-HIST-002.md` y `E1-HIST-002.md`), así que la tarea 11 sigue pendiente |
| 3. Verificar con OSV las versiones que fija el diseño, con consulta de control, antes de la aprobación | Sección 4 «Verificación OSV» — ejecutada el 2026-12-15: control `log4j-core 2.14.1` con avisos; `springdoc 3.3.0` → `{}` | **No re-ejecutable en esta sesión**: el shell del agente solo admite `date +%F` (rechaza `curl`, `git`, `mvn` y `docker`). Se mantiene el resultado registrado en la iteración 1 y se exige re-ejecución en Development y Security (**RSK-037**). Además, un `{}` **no** demuestra que la versión exista (OSV no valida publicación): la existencia se acredita con la resolución real del build (**RSK-038**) |
| 4. Cumplir los CA de la historia sin ampliar alcance | Tabla «Trazabilidad de criterios de aceptación» y sección «Alcance» | CA1-CA5 siguen cubiertos uno a uno; el cambio se limita a `backend/pom.xml` (una propiedad), `ApiErrorController` (anotación + Javadoc) y `ApiErrorControllerTest` (+2 pruebas). No entra nada nuevo en el diseño |
| 5. Pedir la aprobación antes de commitear | Tabla «Aprobación» | Sin rellenar: se solicita en esta iteración. Architecture no registra aprobación ni commitea sin respuesta explícita de la persona responsable |

#### Comprobaciones por lectura realizadas en esta iteración (2026-12-15)

| Afirmación del diseño | Verificación (solo lectura) | Resultado |
|---|---|---|
| `springdoc.version` vale `3.2.1` | `backend/pom.xml:23` | Confirmado |
| `/error` se mapea sin `method` en la línea 27 | `ApiErrorController.java:27` (`@RequestMapping("/error")`) | Confirmado |
| `ApiErrorControllerTest` tiene 3 pruebas y ninguna de 400/415 | `ApiErrorControllerTest.java:25-56` (500, 404, 405) | Confirmado |
| `/error` está publicado con 7 operaciones | `docs/api/openapi.json:35-162`: `get`, `put`, `post`, `delete`, `options`, `head`, `patch` (sin `trace`) | Confirmado |
| `info.title` e `info.version` publicados | `docs/api/openapi.json:4-5` (`app-house API`, `v1`) y `OpenApiConfiguration.java:17-19` | Confirmado |
| CA3 tiene red automatizada además de la comparación manual | `PingApiIntegrationTest.apiDocsContainsPingRouteAndMetadata` (perfil `local`) | Confirmado |
| El contrato de error atiende verbos no seguros | `PingApiIntegrationTest.unsupportedMethodReturns405MethodNotAllowed` (`POST` → 405 `METHOD_NOT_ALLOWED`) | Confirmado: si se recortara el mapeo a verbos seguros, esa prueba fallaría |
| ADR-005 existe y está en estado «Propuesto» | `docs/adr/ADR-005.md:9` | Confirmado |
| Dependencias de HIST-003 aprobadas | `REVIEW-001` (decisión final 2026-12-14, EXC-005) y `REVIEW-002` (decisión final 2026-12-14, EXC-004); VAL-012 figura como «sin dueño asignado» | Confirmado; la asignación de VAL-012 sigue requiriendo ratificación (**RSK-033**) |
| No hay evidencia `E0` de esta historia | `docs/evidence/` solo contiene los ficheros de HIST-002 | Confirmado: tarea 11 pendiente |

#### Límites de esta sesión

- El shell del agente rechaza `git`, `curl`, `mvn` y `docker` (solo responde `date +%F`): **no** se ha podido
  verificar la rama ni el árbol de trabajo, **no** se ha re-ejecutado OSV y **no** se ha creado ningún
  commit. Lo declarado en «Situación actual» sobre la rama `feature/HIST-003-springdoc-hotspot` y el fichero
  ajeno `M docs/backlog/HIST-007.md` se **hereda** de la iteración 1 y debe confirmarse antes del primer
  commit de Development (**RSK-034**).
- Solo se han modificado `docs/design/DESIGN-003.md` (esta adenda, la fila de iteración y dos riesgos) y
  `docs/adr/ADR-005.md` (actualización de la referencia «DESIGN-003 (iteración 1)» → «(iteración 2)»; su
  decisión no cambia).

## Componentes afectados

| Componente | Impacto |
|------------|----------|
| `backend/pom.xml` | `springdoc.version` `3.2.1` → `3.3.0` (una propiedad) |
| `backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java` | `@RequestMapping` con los 7 verbos explícitos + Javadoc de justificación; sin cambios en el cuerpo ni en `resolve*` |
| `backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java` | +2 pruebas (400 por `GET`, 415 por `POST`); total del backend 27 → 29 |
| `docs/api/openapi.json` | Verificación contra el `/v3/api-docs` regenerado; republicación solo si el diff es de orden |
| `backend/README.md` | Solo si la comparación del contrato o el texto de «cualquier verbo» exige precisión; el mapeo explícito de los 7 verbos mantiene la afirmación cierta |
| `docs/operations/despliegue.md` | Sin cambios previstos (no cambian puertos, health check, imagen ni variables); se revisa por si cita springdoc |
| `docs/design/DESIGN-003.md`, `docs/adr/ADR-005.md` | Artefactos de este Harness |
| `docs/evidence/E0-HIST-003.md` (y `E1-HIST-003.md` si aplica) | Evidencia **aportada por la persona** |
| `docs/reports/VALIDATION-003.md`, `SECURITY-003.md`, `DEPLOYMENT-003.md`, `REVIEW-003.md` | Informes de los Harness siguientes |
| `frontend/**` | Sin cambios (sin código Angular) |
| `backend/Dockerfile`, `docker-compose.yml`, `.env.example` | **Sin cambios**; solo se reconstruye y verifica la imagen |

## APIs afectadas

| API | Cambio |
|------|---------|
| `/error` (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`) | Los verbos se declaran **explícitamente** (antes, implícitos). Mismos verbos efectivos, mismo `ErrorResponse`, mismos códigos. Sin `TRACE`, que nunca se documentó ni se despacha a controladores |
| `GET /v3/api-docs` (perfil `local`) | Regeneración con springdoc 3.3.0; `info.title`, `info.version`, rutas y operaciones deben permanecer idénticos (CA3) |
| `GET /api/v1/ping`, `/actuator/health`, `/actuator/health/readiness` | Sin cambios; se usan como verificación de no regresión en Validation y en E0 |

## Modelo de datos

Sin cambios. No hay persistencia, entidades ni migraciones en el alcance.

## Condiciones de escalado (Bugfix y Refactor)

| Condición | ¿Se cumple? |
|-----------|-------------|
| Modifica contratos de API públicos | **No** — el contrato publicado (`docs/api/openapi.json`) mantiene las mismas siete operaciones de `/error`, `info.title` e `info.version`; la verificación es el CA3 |
| Cambia el modelo de datos | No — sin persistencia |
| Afecta a seguridad | **Sí** — resuelve un security hotspot (`java:S3752`) y actualiza una dependencia (Política de Seguridad de `governance.md`) |
| Afecta a más de un módulo o altera sus límites | No — `shared/api/error` (mapeo y pruebas) y la versión de una dependencia; sin cambios de límites entre módulos |
| Requiere una decisión que merezca un ADR | **Sí** — ADR-005 (mapeo explícito de verbos y cierre del hotspot) |

Conclusión: modo **Completo** (ya exigido por el Loop Feature; las condiciones lo confirmarían si el Loop
fuera Bugfix o Refactor).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|----|----------|----------|----------|
| RSK-027 | El mapeo explícito puede **no** silenciar `java:S3752` si el analizador considera inseguro cualquier mapeo que admita verbos no seguros (lo que es inevitable aquí) | Media | Plan de dos pasos del ADR-005: paso 1 mapeo explícito + análisis; paso 2, si persiste, marcarlo «Safe» con justificación documentada y re-consultar el Quality Gate. Criterio de cierre único: `new_security_hotspots_reviewed = 100` y QG sin esa condición en rojo |
| RSK-028 | `springdoc 3.3.0` incompatible con Spring Boot 4.2.0: fallo al arrancar el contexto o al generar `/v3/api-docs` | Media | `mvn verify` en Development ejecuta `PingApiIntegrationTest` (contexto completo + `/v3/api-docs` con metadatos) y `ApiDocsDisabledByDefaultTest`; si falla, **no** se degrada el test: se vuelve a Architecture (posible salida: quedarse en 3.2.1 y cerrar el hotspot solo por la vía «Safe») |
| RSK-029 | El salto de versión arrastra transitivas nuevas con avisos no cubiertos por la consulta por artefacto directo | Media | Security ejecuta `mvn -B dependency:tree` + `querybatch` sobre el árbol resuelto (criterio de SECURITY-002) antes de aprobar; un aviso crítico o alto bloquea (CA1) |
| RSK-030 | El contrato OpenAPI cambia más de lo permitido (operación añadida o eliminada, esquema distinto, incluso por el salto de springdoc) | Media | Comparación explícita en Validation con el criterio de la sección «Contrato OpenAPI»; cualquier cambio de operaciones o esquemas detiene el Loop y vuelve a Architecture (Re-validación) |
| RSK-031 | `TRACE` deja de estar cubierto por `/error` al enumerar solo siete verbos | Baja | Spring MVC no despacha `TRACE` a controladores y el contrato nunca lo documentó (`docs/api/openapi.json`); no se observa cambio funcional. Si Review quisiera cubrirlo, habría que añadir la operación al contrato (decisión nueva, no un ajuste) |
| RSK-032 | Sin Docker en el entorno de agentes, DevOps no puede reconstruir ni escanear la imagen; sin `E0-HIST-003` no hay DEPLOYMENT-003 | Media | Guion Windows fijo con criterios de validez (sección 7); la evidencia se versiona antes de invocar DevOps. Si no se aporta, el Loop se bloquea con hallazgo, nunca con estimaciones |
| RSK-033 | La asignación de VAL-012 a HIST-003 no aparece literalmente en la decisión final de REVIEW-001 (dice «requiere asignación explícita») | Baja | La aprobación de este DESIGN por la persona responsable ratifica la asignación; queda registrado aquí y en la trazabilidad. Si no se ratifica, VAL-012 se separa a su propio elemento de origen y el CA5 se recorta |
| RSK-034 | El árbol de trabajo trae `M docs/backlog/HIST-007.md`, ajeno a esta historia; podría colarse en el commit | Baja | Architecture versiona exclusivamente `docs/design` y `docs/adr` (`git add docs/design docs/adr`); Development y los Harness posteriores comprueban `git status --porcelain` antes de commitear |
| RSK-035 | El cierre de Review exigirá una excepción de independencia de firma propia (EXC-004/EXC-005 se declaran no extensibles) y su tramitación puede retrasar el cierre | Baja | Review la redacta con los controles compensatorios de EXC-004/EXC-005 y la persona la aprueba o la rechaza; se planifica en la tarea de Review, no se improvisa al final |
| RSK-036 | El agente de Architecture no puede ejecutar `mvn` ni consultar SonarQube desde su shell; las cifras de CA2, CA4 y CA5 no son verificables por él | Baja | `mvn verify` y el análisis de SonarQube corresponden a Development Backend, Validation y Security, que sí los han ejecutado desde este contenedor; si en su sesión no pueden, la persona aporta `E1-HIST-003` (guion incluido) |
| RSK-037 | La verificación OSV de `springdoc 3.3.0` no se ha podido **re-ejecutar** en la iteración 2 (shell del agente limitado a `date`): la aprobación se apoyaría en una consulta registrada el mismo día en la iteración 1 y no reproducible ahora | Media | Development y Security re-ejecutan la consulta **con control positivo** (`log4j-core 2.14.1`) antes de cerrar sus Harness; si `3.3.0` devolviera avisos, bloquea CA1 y el Loop vuelve a Architecture. La persona puede aportar la salida cruda del `curl` en `docs/evidence/E0-HIST-003.md` |
| RSK-038 | Un `{}` de OSV **no** demuestra que `springdoc-openapi-starter-webmvc-ui 3.3.0` esté publicada (OSV no valida existencia), y este entorno no tiene acceso HTTP a Maven Central para confirmarlo | Media | La existencia se acredita con la **resolución real**: `mvn -B clean verify` (tarea 4) y la comprobación del jar empaquetado (`springdoc-openapi-starter-webmvc-ui-3.3.0.jar`, paso 4 de la sección 7). Si no resuelve, no se sustituye la versión por otra sin volver a Architecture |

Los riesgos se numeran a continuación del último ID global en uso (RSK-026, en REVIEW-001) para no
colisionar entre artefactos.

## Plan de implementación

| # | Tarea | Interviene |
|---|-------|------------|
| 1 | Cambiar `springdoc.version` de `3.2.1` a `3.3.0` en `backend/pom.xml` (una sola propiedad; sin tocar dependencias ni plugins) | Backend |
| 2 | Declarar los siete verbos explícitos en el `@RequestMapping` de `/error` (`RequestMethod`) y documentar la justificación en el Javadoc del método; **sin** tocar el cuerpo ni `resolve*` | Backend |
| 3 | Añadir las pruebas `container400MapsToMalformedRequest` (GET) y `container415MapsToUnsupportedMediaType` (POST) a `ApiErrorControllerTest` | Backend |
| 4 | Ejecutar `mvn -B clean verify` en `backend/`: compilación, 29/29 pruebas, JaCoCo ≥ 80 % y `ApiErrorController` ≥ 85,19 % de línea (esperado 100 %) y ramas ≥ 11/16 (esperado 13/16) | Backend |
| 5 | Ejecutar el análisis de SonarQube (`sonar-maven-plugin 4.0.0.4121`) y cerrar el hotspot según el plan de dos pasos del ADR-005; registrar `new_security_hotspots_reviewed` y `project_status` | Backend |
| 6 | Crear la Pull Request `feature/HIST-003-springdoc-hotspot` → `master` vinculada a HIST-003, con DESIGN-003 y ADR-005 (Git Standard: se abre al terminar el primer Development) | Backend |
| 7 | *(Condicional)* Si Validation/Security no pueden consultar SonarQube desde el entorno, aportar `docs/evidence/E1-HIST-003.md` con las tres consultas a la API | Persona (Windows) |
| 8 | Ejecutar `mvn -B clean verify`, medir cobertura y duplicación (SonarQube), verificar el Quality Gate y el hotspot, regenerar el contrato con el jar en perfil `local` y compararlo con `docs/api/openapi.json`; verificar CA1-CA5 y que el diff se limita al alcance. Emitir VALIDATION-003 | Validation |
| 9 | Re-ejecutar OSV sobre el árbol resuelto (`dependency:tree` + `querybatch`, con consulta de control), búsqueda de secretos y revisión de la dependencia actualizada y del estado del hotspot. Emitir SECURITY-003 | Security |
| 10 | Republicar `docs/api/openapi.json` si el diff es de orden (nunca si cambian operaciones o esquemas), ajustar `backend/README.md` si procede y sincronizar DESIGN-003/ADR-005 con lo implementado sin alterar decisiones. Sin Diagramas que actualizar (el repositorio no tiene ninguno) | Documentation |
| 11 | **Aportar `docs/evidence/E0-HIST-003.md`** ejecutando el guion Windows de la sección 7 (build, `healthy`, ping/readiness, 404/405, jar con springdoc 3.3.0, `osv-scanner scan image`, `docker version`, `git rev-parse HEAD`) | Persona (Windows) |
| 12 | Verificar reproducibilidad de la imagen reconstruida, observabilidad y actividad 7 del Harness (SonarQube operativo y accesible para Validation) citando `E0-HIST-003`; emitir DEPLOYMENT-003 | DevOps |
| 13 | Auditoría integral (diseño/código/documentación, trazabilidad HIST-003 → DESIGN-003 → ADR-005 → informes, ausencia de ampliación de alcance) y preparación de REVIEW-003 con recomendación; **sin decisión final** | Review |
| 14 | Emitir la decisión final de REVIEW-003 y, si procede, aprobar la excepción de independencia de firma propia de HIST-003 (RSK-035) | Persona responsable |

Dependencias del plan: 1-3 son independientes entre sí y forman el cambio; 4 requiere 1-3; 5 requiere 4;
6 requiere 1-5; 8 requiere 6 (y 7 si aplica); 9 requiere 8; 10 requiere 9; 12 requiere 10, 11 y 9; 13
requiere 12; 14 requiere 13. La evidencia `E0-HIST-003` se versiona **antes** de invocar DevOps (reglas
11-12 de `AGENTS.md`).

Retornos: si `mvn verify` falla o el contrato cambia (RSK-028, RSK-030), el Loop vuelve a Architecture por
ser un fallo de diseño o de alcance, conforme al Control de Loops de `governance.md`. Si Validation o
Security encuentran un defecto de implementación, vuelve a Development Backend. Máximo 3 iteraciones por
Harness.

## Harness aplicables

| Harness | Aplica | Motivo si se omite |
|---------|--------|--------------------|
| Development Backend | **Sí** | Es el autor del cambio: `pom.xml`, `ApiErrorController` y `ApiErrorControllerTest`; abre la PR |
| Development Frontend | No | `frontend/` solo contiene `.gitkeep`; no hay código Angular que cambiar (alcance excluido en HIST-003) |
| Validation | **Sí** | Obligatorio: `mvn verify`, cobertura, duplicación, Quality Gate de SonarQube, contrato OpenAPI y CA1-CA5 |
| Security | **Sí** | Obligatorio: dependencia actualizada (OSV sobre el árbol resuelto), hotspot y secretos |
| Documentation | **Sí** | Obligatorio en Feature: contrato OpenAPI publicado y sincronización de DESIGN/ADR |
| DevOps | **Sí** | Obligatorio en Feature porque el cambio modifica **dependencias**; verifica la imagen reconstruida con `E0-HIST-003` (aportada por la persona) y que SonarQube sigue operativo. No modifica Dockerfile ni Compose |
| Review | **Sí** | Decisión final de una persona responsable (con excepción de independencia propia, RSK-035) |

## Trazabilidad de criterios de aceptación

| CA | Criterio de HIST-003 | Elemento del diseño que lo satisface | Evidencia |
|---|---|---|---|
| 1 | `backend/pom.xml` declara springdoc `3.3.0` sin avisos en OSV | Tarea 1; consulta OSV del 2026-12-15 con `3.3.0` → `{}` (control positivo) | `backend/pom.xml`; sección «Verificación OSV»; SECURITY-003 re-ejecuta sobre el árbol |
| 2 | `mvn verify` compila y pasa todas las pruebas con JaCoCo ≥ 80 % | Tareas 1-4: 27 → 29 pruebas, sin exclusiones nuevas en JaCoCo | VALIDATION-003 (Surefire + `jacoco.csv`) |
| 3 | El contrato OpenAPI mantiene `info.title`, `info.version` y las operaciones existentes | Mapeo explícito de los mismos 7 verbos ya publicados; comparación del JSON regenerado en perfil `local` | VALIDATION-003; `docs/api/openapi.json`; E0-HIST-003 (404/405 reales) |
| 4 | Hotspot `java:S3752` resuelto (restringido o «Safe» justificado) y Quality Gate sin errores pendientes | Sección 2 (plan de dos pasos) y ADR-005 | VALIDATION-003 (`/api/hotspots/search`, `/api/qualitygates/project_status`); SECURITY-003 |
| 5 | Pruebas de 400 y 415 en `ApiErrorControllerTest` que cubren las 4 líneas de VAL-012, y cobertura de `ApiErrorController` no inferior a 85,19 % de línea / 11/16 ramas | Sección 3 (dos pruebas, 415 por `POST`) | VALIDATION-003 (`ApiErrorController` esperado 27/27 líneas, 13/16 ramas) |

## Control de iteraciones

| Iteración | Fecha | Disparador | Cambios principales | Resultado |
|---|---|---|---|---|
| 1 | 2026-12-15 | Diseño inicial de HIST-003 en modo Completo (springdoc `3.3.0`, mapeo explícito de `/error`, dos pruebas de 400/415) + ADR-005 | Secciones 1-7 completas; ADR-005 en estado «Propuesto» | Sin aprobación registrada (no consta respuesta de la persona responsable) |
| 2 | 2026-12-15 | Re-ejecución del Harness Architecture sobre el mismo elemento de origen | Adenda §8: orden de Harness confirmado (sin desviación ni ADR de orden), evidencia Docker de la persona (E0) confirmada, límite de la verificación OSV en esta sesión y comprobaciones por lectura; RSK-037 y RSK-038; **sin cambios de decisión** | Aprobado por Luis Miguel — Product Owner (2026-12-15) |

## Aprobación

| Responsable | Fecha | Resultado |
|-------------|--------|------------|
| Luis Miguel — Product Owner | 2026-12-15 | **Aprobado** (iteración 2): alcance (springdoc `3.2.1` → `3.3.0`, mapeo explícito de los siete verbos en `/error`, dos pruebas de 400/415), plan de Harness sin desviación de orden, evidencia Docker a aportar por la persona y ADR-005. Se acepta la verificación OSV registrada el 2026-12-15 (control positivo) como base de la aprobación, con la obligación de **re-ejecutarla en Development y Security** antes de cerrar sus Harness (RSK-037), y con la existencia de `3.3.0` acreditada por la resolución real del build (RSK-038) |

> **Nota de la aprobación.** La aprobación cubre DESIGN-003, ADR-005 y el plan. Cualquier cambio posterior
> en decisiones, criterios de verificación o alcance exige Re-validación conforme a `governance.md`. La
> asignación de VAL-012 a HIST-003 (RSK-033) queda ratificada por este acto, como advertía la sección
> «Definition of Ready».

## Sincronización de la Pull Request (2026-12-15)

Atiende la exigencia del Artifact Standard de referenciar la PR cuando existe. La rama
`feature/HIST-003-springdoc-hotspot` se publicó y la **PR #7** se abrió el 2026-12-15.

| Fichero | Cambio |
|---|---|
| `DESIGN-003` | Metadato «Pull Request»: «Pendiente» → **#7** (con URL, rama y destino) |
| `ADR-005` | Metadato «Pull Request»: «Pendiente» → **#7** (con URL, rama y destino) |

**Evaluación de Architecture: cambio no sustantivo.** No se modifica ninguna decisión, criterio de
aceptación, riesgo, tarea del plan ni criterio de verificación: solo se sustituye un metadato por el valor
que ya existe. La aplicabilidad de las mediciones no se altera. No se abre iteración 3.

| Responsable | Fecha | Resultado |
|---|---|---|
| Luis Miguel — Product Owner | 2026-12-15 | **Convalidada** la sincronización: cambio no sustantivo, no reabre ninguna decisión aprobada |

## Sincronización de Documentation (2026-12-15)

Documentation ha sincronizado este diseño con lo implementado **sin alterar ninguna decisión aprobada**
(Re-validación de `governance.md`). No se abre iteración nueva: no cambia ninguna decisión, criterio de
aceptación, riesgo, tarea del plan ni criterio de verificación.

| Comprobación | Evidencia (solo lectura) | Resultado |
|---|---|---|
| Dependencia | `backend/pom.xml:23` | `<springdoc.version>3.3.0</springdoc.version>` — coincide con la sección 1 |
| Mapeo de `/error` | `backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java:28-46` | Siete verbos explícitos (`GET, HEAD, POST, PUT, PATCH, DELETE, OPTIONS`), sin `TRACE`, con Javadoc de justificación; coincide con la sección 2 |
| Cuerpo y `resolve*` | `git diff master..HEAD -- .../ApiErrorController.java` | El diff es solo el `import RequestMethod`, el Javadoc y la anotación: `resolveStatus`, `resolveCode`, `resolveMessage` y `resolvePath` no cambian |
| Pruebas de 400 y 415 | `backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java` | 5 pruebas: `container400MapsToMalformedRequest` (`GET`, `MALFORMED_REQUEST`) y `container415MapsToUnsupportedMediaType` (`POST`, `UNSUPPORTED_MEDIA_TYPE`), además de las tres previas (500, 404, 405) |
| Contrato OpenAPI | `docs/api/openapi.json` (sin cambios desde `be3b178`, `md5 c3196aa02e11cd2d91beefed626a049e`): `info.title = app-house API`, `info.version = v1`, rutas `/api/v1/ping` y `/error`, operaciones de `/error` = `get, put, post, delete, options, head, patch` | Coincide con la sección 5. No se regeneró el contrato: VALIDATION-003 (CA3) lo regeneró con el jar en perfil `local` y lo comparó, con resultado idéntico salvo `servers.url` (diferencia tolerada) |
| Hotspot y Quality Gate | VALIDATION-003 y SECURITY-003 (citados; este Harness no consulta SonarQube) | El paso 1 no bastó y se ejecutó el **paso 2 previsto**: `java:S3752` queda en `ApiErrorController.java:38` en estado `REVIEWED`/`SAFE` con la justificación del ADR-005, y el Quality Gate en `OK` (`new_security_hotspots_reviewed = 100.0`). No es un cambio de decisión: es la ruta que el ADR-005 y el CA4 ya contemplaban |
| Desviación de medición | VALIDATION-003 (cobertura) | El diseño esperaba 27/27 líneas y 13/16 ramas en `ApiErrorController`; la medición real es 27/27 líneas y **15/16** ramas (93,75 %), superior a la esperada y a la línea base del CA5 (85,19 % / 11/16). Desviación favorable, aceptada por Validation; no altera ningún criterio |
| Evidencia de la persona | `docs/evidence/E0-HIST-003.md`, versionado en `d788a0c`, commit declarado `8d39fdd` | Se cita como aportada por la persona; no se completa ni se estima. La comprobación con Docker (imagen `healthy`, 404/405 con `ErrorResponse`, jar con springdoc `3.3.0`, `No issues found`) es la que preveía la sección 7 |
| Trazabilidad del Loop | `docs/reports/VALIDATION-003.md` (it. 1, Aprobada), `docs/reports/SECURITY-003.md` (it. 1, Aprobado), PR #7 registrada en los metadatos | Sin hallazgos bloqueantes. Sigue abierto, y es ajeno a este Harness, el cambio previo `M docs/backlog/HIST-007.md` (VAL-004/RSK-034) |
| README y guía operativa | `backend/README.md` (APIs, testing, historial), `docs/operations/despliegue.md` (historial y trazabilidad del contrato) | Actualizados para reflejar los siete verbos explícitos, las 5 pruebas de `ApiErrorControllerTest` y la reconstrucción de la imagen con springdoc `3.3.0` |
| Diagramas | `find` de `*.puml`, `*.mmd`, `*.drawio`, `*.svg` y `*.png` en el repositorio | No existen diagramas: no hay ninguno que actualizar |

Pendiente fuera de Documentation: DEPLOYMENT-003 (DevOps), la preparación y decisión final de REVIEW-003
(con la excepción de independencia de firma propia, RSK-035) y la limpieza del cambio ajeno de
`docs/backlog/HIST-007.md`. Esta sección es informativa; su convalidación corresponde a la persona
responsable, igual que en DESIGN-002.

### Evaluación de Architecture y convalidación (2026-12-15)

Architecture declara las adendas de Documentation **no sustantivas**: no se modifica ninguna decisión,
criterio de aceptación, riesgo, tarea del plan ni criterio de verificación, y las dos únicas diferencias
respecto de lo aprobado son la **ejecución del paso 2 ya previsto** en el ADR-005 (el mapeo explícito no
silenció el hotspot) y una **medición de ramas superior** a la estimada (15/16 frente a 13/16, con la línea
base del CA5 en 11/16). La aplicabilidad de VALIDATION-003 y SECURITY-003 se mantiene porque el código y las
dependencias no han cambiado desde `8d39fdd`. **No procede Re-validación ni iteración 3.**

| Responsable | Fecha | Resultado |
|---|---|---|
| Luis Miguel — Product Owner | 2026-12-15 | **Convalidadas** las adendas de Documentation en `DESIGN-003` y `ADR-005`: cambio no sustantivo, no reabre ninguna decisión aprobada |
