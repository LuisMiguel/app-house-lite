# DESIGN-008

## Metadatos

| Campo | Valor |
|---------|---------|
| Diseño | DESIGN-008 |
| Tipo de Loop | Feature |
| Modo | Completo |
| Elemento de origen | HIST-008 — Actualización del BOM padre de Spring Boot (`docs/backlog/HIST-008.md`). Origen: **SEC-002** (Baja) de `SECURITY-006` (heredado de `SECURITY-004`/`SECURITY-005` y re-registrado como SEC-002 en `SECURITY-007`) y `REVIEW-006` (hallazgo pendiente y condición 3 de la recomendación) |
| Pull Request | **#12** — `build: bump spring-boot-starter-parent to 4.2.1 (HIST-008)` (`feature/hist-008-spring-boot-bom-update` → `master`, abierta el 2026-12-18; rama creada por Architecture desde `master` `6a517f2` el 2026-12-17) |
| ADR relacionados | ADR-009 — Política de actualización del padre Spring Boot dentro de la línea 4.2.x |
| Autor | Architecture Harness (agente `architecture`) |
| Fecha | 2026-12-17 (`date +%F`) |
| Iteración | 1 |

## Resumen

HIST-008 actualiza el padre `spring-boot-starter-parent` de `backend/pom.xml` de **4.2.0** a la
**última versión de parche estable de la misma línea 4.2.x**, para que el BOM gestione versiones
posteriores de las dependencias transitivas y quede cerrado **SEC-002** (Baja). El cambio funcional es
**una línea** de `backend/pom.xml`; el resto del trabajo es verificación (build, pruebas, cobertura,
OSV, SonarQube, OpenAPI) y sincronización documental. No se toca código de aplicación, pruebas,
configuración, Docker, Compose, `docs/api/openapi.json` ni `frontend/`.

**Versión objetivo: política, no número inventado.** El diseño fija la **política** (última 4.2.x
estable, sin cambio de línea) y delega la **determinación del número exacto** en Development con una
herramienta real (`./mvnw -B versions:display-parent-updates`, **online**), con **confirmación humana
del número antes del commit** (decisión de la persona responsable, 2026-12-17). Motivo: este contenedor
solo puede consultar `api.osv.dev`; `repo1.maven.org`/`search.maven.org` están bloqueados, y las
mediciones previas que afirman «4.2.0 es la última» se hicieron en modo **offline** (`-o`), por lo que
no son concluyentes. Inventar un número sería una decisión sin evidencia; ver RSK-083 y RSK-084.

**Orden de Harness.** El orden estándar del Loop Feature **encaja** con el alcance: Architecture →
Aprobación → Development Backend → Validation → Security → Documentation → DevOps → Review, con
Development Frontend omitido (no hay frontend). **No hay desviación de orden**, por lo que no se crea
ADR de desviación; ADR-009 documenta la **decisión de versión/política**, no el orden.

**Docker.** Ningún paso **obligatorio** del Loop requiere Docker: el build, las pruebas, JaCoCo, OSV y
SonarQube (servicio `sonarqube:9000`) se ejecutan sin Docker. La reconstrucción de la imagen sí se ve
afectada (la etapa de build descarga el nuevo padre de Central) y, como este contenedor no tiene
Docker, se define como **verificación opcional de la persona en Windows** con evidencia
`docs/evidence/E0-HIST-008.md` (antes de DevOps) y `E1-HIST-008.md` (antes de Validation); si no se
aporta, DevOps lo registra como limitación y sigue en revisión estática (decisión de la persona,
2026-12-17). Ver «Entorno sin Docker y evidencia de la persona».

### Definition of Ready

| Criterio | Evidencia en HIST-008 | Estado |
|---|---|---|
| Contexto: elemento de origen | `docs/backlog/HIST-008.md` (historia registrada en `master` `6a517f2`); origen SEC-002 de `SECURITY-006` (`SECURITY-006.md:171`) y `REVIEW-006.md:92,203` | Cumple |
| Alcance: descripción clara | Secciones «Descripción» y «Alcance»: incluido (padre en `backend/pom.xml`, `mvn -B clean verify`, OSV con control, README y documentación afectada, cierre de SEC-002) y excluido (salto de línea mayor/menor, código, dependencias nuevas, BD, Redis, seguridad de usuarios, frontend) | Cumple |
| Aceptación: criterios | 8 criterios numerados (CA1–CA8) | Cumple |
| Dependencias | «Dependencias: HIST-006 (mergeada)». Verificado: `a6d1d9a`/`1a45541` en `master` (PR #10 y #11 mergeadas); no hay dependencia pendiente | Cumple |
| Prioridad | «Prioridad: Baja» | Cumple |

No falta información de la historia. La única decisión abierta (número exacto del parche) se resolvió
con la persona el 2026-12-17 mediante la política de determinación descrita; no bloquea la aprobación
del diseño.

### Modo

Loop Feature ⇒ modo **Completo** conforme a `docs/framework/harness/architecture.md`. Se evalúan
igualmente las cinco condiciones de escalado (tabla «Condiciones de escalado»): el modo seguiría siendo
Completo si el Loop fuera Bugfix o Refactor (afecta a seguridad y requiere ADR).

## Alcance

### Incluido

- Actualización de la versión del padre en `backend/pom.xml` (`spring-boot-starter-parent`) a la última
  versión de parche estable de 4.2.x. **Una sola línea**; nada más del `pom.xml` cambia.
- Determinación del número exacto con `./mvnw -B versions:display-parent-updates` (online) y
  **confirmación humana** del número antes del commit (gate G0 y G1 de la solución propuesta).
- Ejecución de `./mvnw -B clean verify` (CA2, CA3) y registro de la salida.
- Re-ejecución de OSV sobre los artefactos resueltos con consulta de control positiva (CA4).
- Re-ejecución de SonarQube y lectura del Quality Gate y de la duplicación (CA5).
- Verificación de que `docs/api/openapi.json` no cambia (CA6).
- Actualización de `backend/README.md` (fila de Historial y cualquier dato de versión afectado) y de la
  documentación afectada (`docs/operations/despliegue.md`: metadatos, §11 Trazabilidad e Historial).
- Cierre formal de **SEC-002** en el informe de Security de este Loop (`SECURITY-008`) con el criterio
  de cierre definido en este diseño (CA7).
- Informes del Loop: `VALIDATION-008`, `SECURITY-008`, `DEPLOYMENT-008`, `REVIEW-008`; este `DESIGN-008`
  y `ADR-009`.
- Evidencia **opcional** de la persona en Windows: `docs/evidence/E1-HIST-008.md` (build y determinación
  de versión) y `docs/evidence/E0-HIST-008.md` (imagen Docker y health check).

### Excluido

- Salto de línea de Spring Boot: 3.x, 4.3+, 5.x o cualquier otra línea mayor/menor (requeriría nueva
  historia, nueva evaluación OSV y, previsiblemente, nuevo ADR y revisión de EXC-002).
- Fijar versiones de dependencias transitivas con `<dependencyManagement>`, `<properties>` o
  `dependencyManagement` importado para «cerrar» los parches que el BOM no gestione (decisión distinta,
  ver ADR-009 opción C).
- Cambios en código de aplicación, pruebas, `application*.yml`, `docs/api/openapi.json`, `frontend/`,
  `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`, `backend/mvnw*` y
  `.mvn/wrapper/maven-wrapper.properties`.
- Cambios en los umbrales de JaCoCo (`LINE >= 0.80`), en la exclusión `com/apphouse/Application` o en la
  configuración de SonarQube.
- Corrección de la nota obsoleta de `backend/README.md:9-11` («pendiente de aprobación formal en Review
  (RSK-011)»): EXC-002 ya fue aprobada el 2026-12-10 y CA7 exige mantenerla **sin cambios**; la
  corrección queda como observación para Review (RSK-091), no como tarea de este Loop.
- Reescritura de historial, `git push`, merge o apertura automática de PR desde agentes.

## Situación actual

Leído en la rama `feature/hist-008-spring-boot-bom-update` (base `master` `6a517f2`) el 2026-12-17:

| Elemento | Estado actual | Implicación |
|---|---|---|
| `backend/pom.xml:7-12` | Padre `org.springframework.boot:spring-boot-starter-parent` **4.2.0**, `relativePath` vacío | Único punto de cambio de la historia (CA1) |
| `backend/pom.xml:21-26` | `java.version` 21, `springdoc.version` 3.3.0, `archunit.version` 1.5.1, `jacoco.version` 0.8.16 | No se tocan |
| `backend/pom.xml:65-123` | JaCoCo `report`+`check` en `verify`, `LINE >= 0.80`, única exclusión `com/apphouse/Application` | No se toca; sostiene CA3 |
| Pruebas | 29 pruebas en 8 clases (`target/surefire-reports`; 29/29 en `VALIDATION-003`, `VALIDATION-006`, `VALIDATION-007`) | Línea base de CA2 |
| Cobertura / duplicación | Global **94,81 %** y duplicación **0,0 %**, Quality Gate `OK` en SonarQube 9.9.8 (`VALIDATION-006`, `VALIDATION-007`) | Línea base informativa de CA3/CA5 |
| Árbol Maven | **101** artefactos de terceros (incluidas transitivas y `test`), **0 avisos OSV** con control positivo de 8 avisos (`SECURITY-007`) | Línea base de CA4 |
| `docs/api/openapi.json` | Sin cambios desde HIST-002; `md5` = `c3196aa02e11cd2d91beefed626a049e` (`VALIDATION-004` a `VALIDATION-007`) | Línea base de CA6 |
| `backend/README.md:6,10,155` | Dice «Spring Boot 4.2.x» de forma genérica; **no hay literal `4.2.0`** | CA de README: solo Historial (y dato exacto si se decide registrarlo) |
| `backend/README.md:9-11` | Nota de EXC-002 «pendiente de aprobación formal en Review (RSK-011)» | Obsoleta; **fuera de alcance** (RSK-091) |
| `backend/Dockerfile:9,15-20` | Etapa de build `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…` con `mvn -B -DskipTests dependency:go-offline/package`; descarga el padre de Central | Afectado indirectamente; el fichero no cambia (RSK-089) |
| `docs/operations/despliegue.md` | Sin dato de versión de Spring Boot; §1/§10, metadatos, §11 y Historial referencian HIST-007 | Sincronización condicional (Documentation) |
| Informes de Security | **SEC-002 (Baja)** abierto en `SECURITY-006:171` y re-registrado en `SECURITY-007:176` | Se cierra en `SECURITY-008` (CA7) |
| EXC-002 | Aprobada el 2026-12-10 (`REVIEW-001:106`); vigente y sin cambios en `REVIEW-005:151`, `REVIEW-006:140`, `REVIEW-007:100` | Sigue vigente; este diseño no la modifica (CA7) |
| Entorno de agentes | `git`, `date` y `curl` a `api.osv.dev` disponibles; `repo1.maven.org`, `search.maven.org`, `ls`, `mvn`, `java` y Docker **no** disponibles en esta sesión | Determina §1 (determinación de versión) y §7 (evidencia de la persona) |

## Causa raíz (solo Bugfix)

N/A (Loop Feature).

## Línea base y motivación (solo Refactor)

N/A (Loop Feature).

## Solución propuesta

### 1. Determinación y fijación de la versión objetivo

**Regla de versión (política aprobada).** La versión objetivo es la **última versión de parche estable
publicada de la línea 4.2.x**. Se excluye explícitamente cualquier cambio de línea (3.x, 4.3+, 5.x) y
cualquier versión `-M*`, `-RC*`, `-SNAPSHOT` o no publicada. Esta política es la decisión de ADR-009.

**Gate G0 — determinación por herramienta (Development Backend, primer paso).** Desde `backend/`:

```bash
./mvnw -B versions:display-parent-updates
```

- **Online obligatorio:** no se admite `-o`/offline (las mediciones previas de `SECURITY-006`/`SECURITY-007`
  se hicieron con `-o` y por eso no son concluyentes: RSK-084).
- La salida debe identificar la última versión disponible del padre. Criterio de aceptación de G0: existe
  una versión `4.2.x` **estrictamente mayor** que `4.2.0`.
- **Si no existe** (la salida indica que 4.2.0 es la última), el Loop **se detiene** y se escala a la
  persona: no se inventa una versión, no se cambia de línea y no se toca `pom.xml`. Opciones que decide
  la persona: (a) cerrar HIST-008 sin cambio, dejando constancia de la comprobación online y cerrando
  SEC-002 por la vía «no hay actualización disponible»; o (b) re-scopear a otra línea en una historia
  nueva con su propio ADR. Ver RSK-083.

**Gate G1 — confirmación humana del número.** Antes de commitear, Development comunica a la persona
responsable el número exacto determinado y **espera confirmación explícita**. El número confirmado se
registra en la sección «Versión determinada» de este DESIGN (sincronización no sustantiva: no altera la
política aprobada) y en la fila de Historial de `backend/README.md`.

**Verificación OSV del número antes del commit (CA4, parte de Architecture/Security).** Con el número
confirmado:

```bash
curl -s https://api.osv.dev/v1/query -d '{"package":{"name":"org.springframework.boot:spring-boot-starter-parent","ecosystem":"Maven"},"version":"<4.2.x>"}'
curl -s https://api.osv.dev/v1/query -d '{"package":{"name":"org.springframework.boot:spring-boot-dependencies","ecosystem":"Maven"},"version":"<4.2.x>"}'
```

precedidas de la consulta de control (`org.apache.logging.log4j:log4j-core` `2.14.1`), que debe devolver
avisos. `{}` **no acredita** que la versión exista (limitación de OSV): la existencia se acredita con la
resolución real de Maven en G0 y en `clean verify`.

### 2. `backend/pom.xml`

Cambio único y mínimo:

```diff
     <parent>
         <groupId>org.springframework.boot</groupId>
         <artifactId>spring-boot-starter-parent</artifactId>
-        <version>4.2.0</version>
+        <version>4.2.N</version>   <!-- última 4.2.x confirmada (G0/G1) -->
         <relativePath/>
     </parent>
```

Prohibido en este Loop: modificar `properties` (Java 21, springdoc, ArchUnit, JaCoCo), añadir o cambiar
dependencias, plugins, `<dependencyManagement>`, exclusiones de JaCoCo o el `relativePath`. Si el parche
exigiera alguno de esos cambios, el Loop **se detiene y vuelve a Architecture** (no se improvisa).

### 3. `backend/README.md` y documentación afectada

- `backend/README.md`: **no** contiene el literal `4.2.0` (dice «4.2.x»), por lo que no hay dato de
  versión incorrecto que corregir. Se añade **una fila de Historial** con la fecha, la versión del padre
  aplicada y la referencia a HIST-008/DESIGN-008. No se toca nada más (en particular, la nota de
  EXC-002 de las líneas 9-11 queda fuera de alcance: RSK-091).
- `docs/operations/despliegue.md` (Documentation): no contiene dato de versión de Spring Boot. Se
  sincronizan **solo** metadatos, §11 Trazabilidad y Historial (HIST-008, DESIGN-008, ADR-009, rama, PR,
  `VALIDATION-008`, `SECURITY-008`) y se deja constancia de que el build de la imagen descarga el nuevo
  padre desde Central sin cambios en `Dockerfile`/Compose. No se altera el procedimiento de HIST-002.
- `docs/api/openapi.json`: **no se regenera** salvo que CA6 lo exija (ver abajo).

### 4. Verificación de criterios de aceptación

| CA | Verificación prevista | Evidencia |
|---|---|---|
| CA1 | `backend/pom.xml` usa la última 4.2.x como padre, sin cambio de línea. `./mvnw -B versions:display-parent-updates` no propone actualización del padre y `./mvnw -B help:evaluate -Dexpression=project.parent.version -q -DforceStdout` devuelve la versión confirmada; la versión es `4.2.x` con `x` ≥ 1 | Salida de los comandos en `VALIDATION-008`; diff de una línea en `backend/pom.xml` |
| CA2 | `./mvnw -B clean verify` en `backend/`: `BUILD SUCCESS` y **29/29** pruebas (o las vigentes en el árbol) | `target/surefire-reports` + salida del comando en `VALIDATION-008` |
| CA3 | Cobertura global ≥ 80 % y mensaje `All coverage checks have been met.` (JaCoCo `LINE >= 0.80`). Código nuevo/modificado: **N/A** (no hay código nuevo; Governance exige 80 % sobre código nuevo o modificado) | `target/site/jacoco/index.html`/`jacoco.csv` y salida de JaCoCo en `VALIDATION-008`; global como métrica informativa (línea base 94,81 %) |
| CA4 | OSV sobre los artefactos del árbol resuelto: `./mvnw -B dependency:tree -DoutputFile=target/tree-hist008.txt` (o `-o` si el árbol ya está resuelto) + `POST /v1/querybatch` (Maven) sobre las coordenadas de terceros (línea base 101 artefactos) → **0 avisos**; consulta de control `log4j-core` 2.14.1 → avisos | Tabla de dependencias en `SECURITY-008` (y comprobación previa en Development) |
| CA5 | SonarQube: `./mvnw -B sonar:sonar` (token desde `SONAR_TOKEN`, nunca en ficheros) y lectura de `/api/qualitygates/project_status?projectKey=app-house-backend` (`OK`) y `/api/measures/component?metricKeys=duplicated_lines_density` (≤ 5 %; línea base 0,0 %) | `VALIDATION-008` |
| CA6 | `git diff --stat master..HEAD -- docs/api backend/src` vacío y `md5` de `docs/api/openapi.json` = `c3196aa02e11cd2d91beefed626a049e`. Si springdoc regenerase metadatos distintos, **no se regenera el contrato**: se detiene y se justifica/escala (cambio de diseño) | `VALIDATION-008`; sección de API de este diseño |
| CA7 | `SECURITY-008` cierra **SEC-002** (criterio de cierre abajo) y declara EXC-002 vigente sin cambios | `SECURITY-008` |
| CA8 | Sin secretos: `git grep` de patrones sensibles sobre el diff y búsqueda de alta confianza en el repositorio; el diff solo toca `backend/pom.xml` (una línea), `backend/README.md` y documentación | `VALIDATION-008` y `SECURITY-008` |

**Criterio de cierre de SEC-002 (CA7).** SEC-002 es «dependencias gestionadas por el BOM del padre con
versiones posteriores sin vulnerabilidad conocida; acción: actualizar el BOM». Se cierra cuando: (a) el
padre es la última 4.2.x publicada y `versions:display-parent-updates` no propone actualización del
padre; (b) `versions:display-dependency-updates` no informa dependencias directas desactualizadas; y
(c) OSV sobre el árbol resuelto sigue en 0 avisos con control positivo. Si tras la actualización
persisten deltas en «Dependency Management» que el último parche no haya incorporado (p. ej. un artefacto
gestionado con parche posterior aún no incluido en el BOM), **SEC-002 se cierra igualmente** por haberse
ejecutado su acción planificada y el delta residual se registra como **hallazgo nuevo de severidad Baja**
en `SECURITY-008`, evaluado por Review. La persona responsable decide en Review si ese residual es
suficiente para «Aprobado con observaciones» (RSK-088).

### 5. Verificación OSV

Ejecutada por Architecture el **2026-12-17** con `curl -s https://api.osv.dev/v1/query -d '{...}'`
(ecosistema `Maven`), desde este contenedor (único host accesible: `api.osv.dev`):

1. **Consulta de control** — `org.apache.logging.log4j:log4j-core` `2.14.1`: respuesta **no vacía**, con
   **8 avisos** (`GHSA-3pxv-7cmr-fjr4`, `GHSA-6hg6-v5c8-fphq`, `GHSA-7rjr-3q55-vv33`,
   `GHSA-8489-44mv-ggj8`, `GHSA-h383-gmxw-35v2`, `GHSA-jfh8-c2jp-5v3q`, `GHSA-p6xc-xr62-6r2g`,
   `GHSA-vc5p-v9hr-52mj`). Confirma endpoint, nombres de paquete y ecosistema: un `{}` no es un fallo.
2. **Estado actual (línea base)** — `org.springframework.boot:spring-boot-starter-parent` `4.2.0`: `{}`.
3. **Estado actual (BOM)** — `org.springframework.boot:spring-boot-dependencies` `4.2.0`: `{}`.
4. **Candidatas de parche** — `spring-boot-starter-parent` `4.2.1`: `{}`; `4.2.2`: `{}` (consultadas
   para anticipar el resultado si la persona confirma cualquiera de ellas; **no** acreditan que existan).

En la aprobación (2026-12-17) este diseño no fijaba un número: fijaba la política y los gates G0/G1. El
número determinado con posterioridad (Maven online + ratificación de la persona) y su verificación OSV se
registran en «Versión determinada» (sincronización del 2026-12-18). Protocolo vinculante (CA4): Security
**repite** control + consulta objetivo sobre el árbol resuelto en `SECURITY-008`. Si alguna consulta
devuelve avisos, el Loop se detiene y vuelve a Architecture (no se elige una versión con avisos).

### 6. Orden de Harness

**El orden estándar del Loop Feature encaja con el alcance; no hay desviación** (por tanto, no procede
ADR de orden). Development Backend ejecuta el cambio; Development Frontend se omite por alcance
(`feature.md` permite omitirlo indicándolo en el plan).

```text
Architecture (Completo) → Aprobación (persona) → Development Backend → Validation → Security
→ Documentation → DevOps → Review
```

| Harness | Posición | Alcance en HIST-008 |
|---|---|---|
| Architecture | 1.º | DESIGN-008 y ADR-009; rama `feature/hist-008-spring-boot-bom-update`; commit solo de `docs/design` y `docs/adr` tras aprobación |
| Development Backend | 2.º | G0 (determinación online) → G1 (confirmación humana) → cambio de una línea en `backend/pom.xml` → OSV del número → `./mvnw -B clean verify` → Historial del README → commit y PR (push/PR con confirmación humana) |
| Development Frontend | Omitido | `frontend/` solo contiene `.gitkeep`; sin cambios de frontend |
| Validation | 3.º | CA1–CA3, CA5 y CA6: build, 29/29, JaCoCo, SonarQube (Quality Gate y duplicación), OpenAPI sin cambios; emite `VALIDATION-008` |
| Security | 4.º | CA4 y CA7: OSV con control sobre el árbol resuelto, revisión de dependencias desactualizadas, secretos, cierre de SEC-002 y vigencia de EXC-002; emite `SECURITY-008` |
| Documentation | 5.º | README (verificación) y `docs/operations/despliegue.md` (metadatos, §11, Historial); sincronización de DESIGN/ADR sin alterar decisiones; sin informe propio |
| DevOps | 6.º | **Obligatorio en Feature**: revisión estática de `Dockerfile`, Compose, `.dockerignore`, variables, health check y recuperación; registra si existe `E0-HIST-008`; no ejecuta Docker; emite `DEPLOYMENT-008` |
| Review | 7.º | Auditoría, trazabilidad y recomendación; la decisión final la firma la persona responsable (equipo unipersonal: excepción de independencia si aplica, RSK-092) |

Retornos (Control de Loops): fallo de resolución del parche, incompatibilidad con springdoc o CA
incumplido por causa del diseño → **Architecture**; error de fichero, README o commit → **Development
Backend**; documentación incoherente → **Documentation**. Tras corregir, se re-ejecutan Validation,
Security y los Harness siguientes. Máximo 3 iteraciones por Harness.

### 7. Entorno sin Docker y evidencia de la persona

- **Ningún paso obligatorio requiere Docker.** Build, pruebas, JaCoCo, OSV y SonarQube (`sonarqube:9000`,
  servicio del entorno, no Docker del contenedor) se ejecutan sin Docker. Por tanto **no hay evidencia
  E0 obligatoria** y el Loop no se bloquea por su ausencia.
- **Verificación opcional en Windows** (recomendada por la persona el 2026-12-17). Se ejecuta en la rama
  y commit del Loop, con JDK 21, red a Maven Central y, para la parte de imagen, Docker Desktop.

  **E1 — antes de Validation** (build y determinación de versión; pegar salida cruda en
  `docs/evidence/E1-HIST-008.md`):

```powershell
git rev-parse HEAD
git status --porcelain
cd backend
.\mvnw.cmd -v
.\mvnw.cmd -B versions:display-parent-updates
.\mvnw.cmd -B clean verify
```

  **E0 — antes de DevOps** (imagen y health check; pegar salida cruda en `docs/evidence/E0-HIST-008.md`):

```powershell
cd backend
docker build -t app-house-backend:hist008 .
cd ..
docker compose up -d --build
docker compose ps
curl.exe -s http://127.0.0.1:8082/actuator/health
docker compose logs --tail 50 backend
docker image ls app-house-backend
docker compose down
```

- **Formato de la evidencia:** cabecera con fecha, commit (`git rev-parse HEAD`), autor y versión del
  padre aplicada; después la salida **cruda** de cada comando, sin editar ni resumir. **No** se pega el
  contenido de `.env` ni ningún valor sensible (las variables de Compose —`APP_BIND_ADDR`,
  `APP_HOST_PORT`, `APP_IMAGE_TAG`, `JAVA_TOOL_OPTIONS`— no son secretas, pero solo se pegan si aparecen
  en la salida).
- **Regla 12 de `AGENTS.md`:** la evidencia la aporta **la persona**; los agentes la citan y **nunca** la
  completan ni la estiman. Si no se aporta, `DEPLOYMENT-008`/`VALIDATION-008` lo registran como
  limitación y no se emiten métricas de imagen ni tiempos no medidos.
- **Fallback si no hay Docker en Windows:** el build de la imagen queda sin verificar en este Loop; se
  registra como limitación en `DEPLOYMENT-008` y no bloquea (los artefactos de despliegue no cambian).

## Versión determinada (sincronización 2026-12-18)

Sincronización **no sustantiva**, expresamente prevista en el §1 («el número confirmado se registra en la
sección «Versión determinada» de este DESIGN»). **No altera** la política aprobada el 2026-12-17, el
alcance, los criterios de aceptación, los riesgos, el plan ni la aprobación.

| Campo | Valor |
|---|---|
| Versión determinada | **`4.2.1`** para `org.springframework.boot:spring-boot-starter-parent` |
| G0 — determinación online | `./mvnw -B versions:display-parent-updates` en `backend/`: «The parent project is the latest version: org.springframework.boot:spring-boot-starter-parent … 4.2.1», `BUILD SUCCESS` (Development Backend, 2026-12-18). Existe parche `4.2.x` > `4.2.0`: G0 superado |
| G1 — confirmación humana | **Ratificada el 2026-12-18** por Luis Miguel — Product Owner, con la evidencia de G0, OSV y `clean verify`. Ver «Nota de gobernanza (G1)» |
| OSV del número | `spring-boot-starter-parent` `4.2.1` → `{}` y `spring-boot-dependencies` `4.2.1` → `{}` (Architecture, 2026-12-18); consulta de control del Loop (`log4j-core` 2.14.1) con 8 avisos (2026-12-17) |
| Implementación | `backend/pom.xml:10` → `4.2.1` (una línea; resto del `pom.xml` intacto) y `backend/README.md:152` (fila de Historial). Commit `3e4ab1e`; PR #12 |
| Verificación del cambio | `./mvnw -B clean verify`: **29/29**, `All coverage checks have been met.` (JaCoCo `LINE >= 0.80`), cobertura global **94,81 %**; `md5` de `docs/api/openapi.json` = `c3196aa02e11cd2d91beefed626a049e` (sin cambios) (Development Backend, 2026-12-18) |

**Nota de gobernanza (G1).** El gate G1 del diseño aprobado exigía la confirmación humana del número
**antes** del commit. El número se determinó con herramienta online y se verificó con OSV antes del
commit, pero la confirmación explícita de la persona responsable se produce el **2026-12-18**, un día
después de `3e4ab1e`. La ratificación es explícita y posterior; no cambia ninguna decisión técnica ni
relaja umbrales, y **no se reescribe historial**. **Review debe evaluarla** como desviación del gate G1
(punto para `REVIEW-008`), sin que ello altere la aprobación del diseño del 2026-12-17.

**Evidencia de la persona.** No existen `docs/evidence/E1-HIST-008.md` ni `E0-HIST-008.md` en la fecha de
esta sincronización; siguen siendo **opcionales** (no hay Docker en el contenedor). `VALIDATION-008`,
`SECURITY-008` y `DEPLOYMENT-008` deben citar su ausencia como limitación, sin estimar métricas de imagen.

## Componentes afectados

| Componente | Impacto |
|---|---|
| `backend/pom.xml` | **Cambio**: versión del padre 4.2.0 → última 4.2.x (una línea). Resto del fichero sin cambios |
| Árbol de dependencias Maven | **Indirecto**: el BOM del nuevo parche puede actualizar versiones gestionadas (transitivas). Sin dependencias directas nuevas |
| `backend/README.md` | **Cambio**: fila de Historial con la versión aplicada (CA de documentación) |
| `docs/operations/despliegue.md` | **Sincronización**: metadatos, §11 y Historial (Documentation); sin cambios de procedimiento |
| `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example` | **Sin cambios**; la imagen descarga el nuevo padre desde Central al construir |
| `backend/src/**`, `backend/src/test/**`, `docs/api/openapi.json`, `frontend/**` | **Sin cambios** |
| `docs/design/DESIGN-008.md`, `docs/adr/ADR-009.md` | Nuevos |

## APIs afectadas

| API | Cambio |
|------|---------|
| Ninguna | Sin cambios. `docs/api/openapi.json` no se regenera; `md5` de referencia `c3196aa02e11cd2d91beefed626a049e` (CA6) |

## Modelo de datos

Ninguno.

## Condiciones de escalado (Bugfix y Refactor)

| Condición | ¿Se cumple? |
|-----------|-------------|
| Modifica contratos de API públicos | No (CA6 exige que el contrato no cambie) |
| Cambia el modelo de datos | No |
| Afecta a seguridad | Sí: cambia la plataforma y el conjunto de versiones gestionadas; obliga a re-ejecutar OSV con control positivo y a cerrar SEC-002. No introduce credenciales ni superficie nueva |
| Afecta a más de un módulo o altera sus límites | No: solo `backend/` (build) y documentación asociada |
| Requiere una decisión que merezca un ADR | Sí: ADR-009 (política de actualización del padre dentro de 4.2.x, determinación por herramienta con confirmación humana, prohibición de fijar transitivas) |

Nota: el Loop es Feature ⇒ modo **Completo** con independencia de esta tabla.

## Riesgos

Los riesgos continúan la numeración global (el último ID en uso es **RSK-082**, en DESIGN-007).

| ID | Riesgo | Severidad | Mitigación |
|----|----------|----------|----------|
| RSK-083 | **No existe parche 4.2.x posterior a 4.2.0** y CA1 no es realizable. Las mediciones previas («4.2.0 es la última») se hicieron en modo offline y no son concluyentes | Media | Gate **G0** con `versions:display-parent-updates` **online** como primer paso de Development; si 4.2.0 es la última, el Loop **se detiene** y decide la persona (cierre sin cambio o re-scope). No se inventa versión ni se cambia de línea |
| RSK-084 | **Versión no acreditable por Architecture**: sin acceso a Maven Central, OSV `{}` no prueba existencia y `versions:display-parent-updates` en `-o` da falsos «última versión» | Media | Determinación por herramienta online (G0) + **confirmación humana del número** (G1) + verificación OSV del número antes del commit + resolución real en `clean verify`. El número queda registrado en DESIGN y README |
| RSK-085 | **Incompatibilidad del parche** con `springdoc 3.3.0` o con el comportamiento de `/v3/api-docs`/contexto (`PingApiIntegrationTest`, `ApiDocsDisabledByDefaultTest`) | Media | `./mvnw -B clean verify` en Development y Validation; si falla, **no** se degrada ningún test ni se baja la versión en silencio: retorno a Architecture |
| RSK-086 | El parche altera metadatos que springdoc publica y `docs/api/openapi.json` cambiaría (CA6) | Media | Verificación por `git diff --stat` y `md5` (`c3196aa02e11cd2d91beefed626a049e`); si cambia, no se regenera: se detiene y se justifica/escala como cambio de diseño |
| RSK-087 | El nuevo BOM cambia versiones transitivas y alguna prueba o la cobertura JaCoCo falla (`LINE >= 0.80`) | Baja | `clean verify` completo en Development y Validation; umbral y exclusiones intactos; retorno a Development/Architecture con evidencia |
| RSK-088 | **Cierre de SEC-002 discutible**: aunque el padre sea el último parche, el BOM puede seguir gestionando artefactos con parche posterior | Media | Criterio de cierre explícito (§4): se cierra por acción ejecutada y el delta residual se registra como hallazgo Baja nuevo; la persona decide en Review. Si se considera el mismo hallazgo, el Loop vuelve a Architecture |
| RSK-089 | La imagen Docker no se reconstruye en este Loop (contenedor sin Docker) y un fallo del build de la imagen pasaría inadvertido | Baja | Evidencia **opcional** `E0-HIST-008` en Windows (build + `compose up` + health); si no se aporta, `DEPLOYMENT-008` lo registra como limitación. `Dockerfile`/Compose no cambian y la etapa de build ya resuelve el padre de Central |
| RSK-090 | El build de la imagen depende de red: `maven:3.9.16-eclipse-temurin-21` debe descargar el nuevo `spring-boot-starter-parent` de Central (sin caché previa de esa versión) | Baja | Es el comportamiento vigente del `Dockerfile` (caché en `/root/.m2`); sin cambios de fichero. Se documenta en `despliegue.md` (Documentation) y en `DEPLOYMENT-008` |
| RSK-091 | `backend/README.md:9-11` afirma que EXC-002 está «pendiente de aprobación formal en Review», lo que contradice CA7 (EXC-002 vigente desde 2026-12-10) | Baja | **Fuera de alcance**: no se modifica (evita ampliar el alcance y tocar una decisión ajena). Se registra como observación para Review, que puede planificarla en una historia aparte |
| RSK-092 | Equipo unipersonal: la revisión técnica de la PR y la decisión final de Review recaen en la misma persona que genera el cambio (precedentes EXC-005, EXC-010, EXC-012) | Media | Review redacta la excepción con controles compensatorios y la persona la aprueba o rechaza en la decisión final; el agente no concede la excepción |

## Plan de implementación

| # | Tarea | Interviene |
|---|-------|------------|
| 1 | **Rama del Loop:** `feature/hist-008-spring-boot-bom-update` creada por Architecture desde `master` (`6a517f2`) el 2026-12-17; verificar que se trabaja en ella y no en `master` | Architecture (hecho) / Development Backend (verifica) |
| 2 | **Aprobar** DESIGN-008, ADR-009 y el plan. Tras la aprobación explícita, Architecture rellena «Aprobación» y el Estado del ADR y hace el commit `docs: add DESIGN-008 and ADR-009 (HIST-008)` con `git add docs/design docs/adr` | Persona responsable / Architecture |
| 3 | **G0 — determinación online:** desde `backend/`, `./mvnw -B versions:display-parent-updates` (sin `-o`). Registrar la salida. Si no hay 4.2.x > 4.2.0: **parar** y escalar (RSK-083) | Development Backend |
| 4 | **G1 — confirmación humana:** comunicar a la persona el número exacto y obtener confirmación explícita antes de editar el `pom.xml`. Registrarlo en DESIGN-008 («Versión determinada») | Development Backend / Persona |
| 5 | **OSV del número confirmado:** control (`log4j-core` 2.14.1) + `spring-boot-starter-parent` y `spring-boot-dependencies` en la versión confirmada. Si hay avisos, parar y volver a Architecture | Development Backend |
| 6 | **Cambio mínimo:** `backend/pom.xml:10` → versión confirmada. Nada más del `pom.xml`. Verificar `git diff --stat` = 1 fichero, 1 línea | Development Backend |
| 7 | **CA2/CA3:** `./mvnw -B clean verify` (29/29, `All coverage checks have been met.`) y registrar la salida | Development Backend |
| 8 | **Documentación de Development:** añadir fila de Historial en `backend/README.md` (fecha, versión, HIST-008/DESIGN-008) | Development Backend |
| 9 | **Commit y PR:** commit `build: bump spring-boot-starter-parent to <versión> (HIST-008)` (formato `tipo: descripción`, sin scope, citando el elemento de origen), sin mezclar ficheros ajenos; publicar la rama y abrir PR → `master` vinculada a HIST-008/DESIGN-008/ADR-009 (`git push`/`gh pr create` con confirmación humana; nunca merge) | Development Backend / Persona |
| 10 | **Validation-008:** CA1 (versión y `versions:display-parent-updates`), CA2 (29/29), CA3 (JaCoCo), CA5 (SonarQube Quality Gate `OK` y duplicación ≤ 5 %), CA6 (OpenAPI `md5` y diff), diff acotado, sin secretos; citar `E1-HIST-008` si existe. Emite `VALIDATION-008` | Validation |
| 11 | **Security-008:** CA4 (OSV con control sobre el árbol resuelto) y CA7 (**cierre de SEC-002** con el criterio de §4, EXC-002 vigente sin cambios); revisar secretos y dependencias desactualizadas; citar `E1-HIST-008` si existe. Emite `SECURITY-008` | Security |
| 12 | **Documentation:** verificar el Historial del README y sincronizar `docs/operations/despliegue.md` (metadatos, §11, Historial) sin alterar el procedimiento de HIST-002; sincronizar DESIGN-008/ADR-009 con lo implementado sin cambiar decisiones; registrar la versión determinada si no se hizo antes | Documentation |
| 13 | **DevOps-008 (obligatorio en Feature):** revisión estática de `Dockerfile`, `.dockerignore`, Compose, variables, health check y recuperación (sin cambios); comprobar si existe `E0-HIST-008` y citarla o registrar su ausencia como limitación; **no ejecuta Docker**; no estima tiempos ni tamaño de imagen. Emite `DEPLOYMENT-008` | DevOps |
| 14 | **Review-008:** auditoría integral (DESIGN/ADR, diff de una línea, README, documentación, informes), trazabilidad HIST-008 → DESIGN-008 → ADR-009 → `VALIDATION-008`/`SECURITY-008`/`DEPLOYMENT-008` → PR; recomendación y, si aplica, excepción de independencia de firma (RSK-092); **sin decisión final** | Review |
| 15 | **Decisión final de REVIEW-008** por la persona responsable y merge de la PR solo tras decisión Aprobado o Aprobado con observaciones | Persona responsable |

## Harness aplicables

| Harness | Aplica | Motivo si se omite |
|---------|--------|--------------------|
| Development Backend | Sí | G0/G1, cambio de una línea en `backend/pom.xml`, OSV del número, `clean verify`, Historial del README |
| Development Frontend | No | `frontend/` solo contiene `.gitkeep`; sin cambios de frontend (`feature.md`: se omite y se indica en el plan) |
| Validation | Sí | CA1–CA3, CA5 y CA6 con evidencia medida (build, pruebas, JaCoCo, SonarQube, OpenAPI) |
| Security | Sí | CA4 y CA7: OSV con control sobre el árbol resuelto y cierre de SEC-002 |
| Documentation | Sí | README y `docs/operations/despliegue.md`; sincronización de DESIGN/ADR |
| DevOps | Sí (obligatorio en Feature) | Revisión estática de despliegue y observabilidad; cita `E0-HIST-008` o registra su ausencia; no ejecuta Docker |
| Review | Sí | Auditoría, trazabilidad y decisión final de la persona responsable |

## Trazabilidad

| Elemento | Referencia |
|---|---|
| Elemento de origen | `docs/backlog/HIST-008.md` (CA1–CA8) |
| Origen de los hallazgos | SEC-002 (`docs/reports/SECURITY-006.md:171`, re-registrado en `SECURITY-007.md:176`), heredado de `SECURITY-004`/`SECURITY-005`; `REVIEW-006.md:92,203` |
| Excepción vigente | EXC-002 — Spring Boot 4.2.x frente al 3.x de `spring.md` (aprobada 2026-12-10, `REVIEW-001.md:106`); sigue vigente sin cambios |
| Diseño | `docs/design/DESIGN-008.md` (este documento) |
| Decisión arquitectónica | `docs/adr/ADR-009.md` |
| Rama | `feature/hist-008-spring-boot-bom-update` (creada desde `master` `6a517f2` el 2026-12-17) |
| Pull Request | **#12** — `build: bump spring-boot-starter-parent to 4.2.1 (HIST-008)` (`feature/hist-008-spring-boot-bom-update` → `master`) |
| Informes previstos | VALIDATION-008, SECURITY-008, DEPLOYMENT-008, REVIEW-008 |
| Evidencia de la persona | `docs/evidence/E1-HIST-008.md` y `docs/evidence/E0-HIST-008.md` (opcionales) |

## Aprobación

Respuesta explícita de la persona responsable obtenida el 2026-12-17 (pregunta de aprobación con opciones
aprobar / aprobar con cambios / rechazar), tras presentar el resumen del diseño, el orden de Harness, la
política de determinación de versión, el resultado de OSV y los riesgos.

| Responsable | Fecha | Resultado |
|-------------|--------|------------|
| Luis Miguel — Product Owner | 2026-12-17 | **Aprobado** DESIGN-008, ADR-009 y el plan de implementación en la iteración 1 |

## Control de iteraciones

| Iteración | Fecha | Cambio | Resultado |
|---|---|---|---|
| 1 | 2026-12-17 | Diseño inicial de HIST-008 en modo Completo: política de versión 4.2.x con determinación por herramienta (G0) y confirmación humana (G1), cambio de una línea en `backend/pom.xml`, verificación CA1–CA8, OSV con control positivo, evidencia opcional E0/E1 en Windows, riesgos RSK-083 a RSK-092, ADR-009 | **Aprobado** por Luis Miguel — Product Owner el 2026-12-17 |

## Adenda (2026-12-18) — tipo de commit de la tarea 9 (`VAL-001`)

**No sustantiva.** `VALIDATION-008` (iteración 1, **Aprobado**) abre **VAL-001 (Baja)**: el commit
`3e4ab1e` usa el tipo `build:`, que `docs/framework/standards/git.md:58` **no admite** (tipos admitidos:
`feat, fix, refactor, docs, test, chore`). Ese tipo lo prescribió la **tarea 9 del plan de este diseño**,
por lo que **el defecto es de DESIGN-008**, no de la implementación.

Posición de Architecture:

- **No se reescribe historial ni se rehace el commit** (`git.md` prohíbe cambios de historial sin
  confirmación; el defecto es cosmético y no afecta a contenido, trazabilidad, criterios ni gates).
- **No cambia ninguna decisión aprobada**: ni la versión (`4.2.1`), ni el alcance, ni los criterios
  CA1–CA8, ni los riesgos RSK-083 a RSK-092, ni las tareas ya ejecutadas.
- Desde esta adenda, los commits de este Loop usan solo tipos admitidos (`docs:` para Architecture,
  Documentation y sincronizaciones; `feat|fix|refactor|test|chore` cuando corresponda).
- `VAL-001` permanece **abierto (Baja)** para evaluación de Review; su cierre o aceptación corresponde a
  Review y a la persona responsable. Esta adenda se somete a su convalidación, igual que la
  sincronización «Versión determinada».

La aprobación del **2026-12-17** se mantiene: la adenda no altera decisiones y no requiere Re-validación
de los Harness posteriores.

## Sincronización documental (2026-12-18)

**No sustantiva.** Sincroniza este DESIGN con lo implementado y con los informes emitidos, sin alterar
decisiones, gates, alcance ni criterios aprobados:

- **Implementación:** `backend/pom.xml:10` = `4.2.1` (commit `3e4ab1e`) y `backend/README.md:152`
  (fila de Historial de HIST-008); `docs/api/openapi.json` sin cambios (`git diff --stat master..HEAD --
  backend/src docs/api` vacío, `md5 c3196aa02e11cd2d91beefed626a049e`; no se regenera). La rama
  incorpora además `DESIGN-008`, `ADR-009`, `VALIDATION-008`, `SECURITY-008` y `E0-HIST-008`.
- **`VALIDATION-008` (iteración 1, Aprobado):** CA1–CA3, CA5, CA6 y CA8 cumplidos (29/29 pruebas,
  cobertura global 94,81 %, Quality Gate SonarQube `OK`, duplicación 0,0 %). Abre **VAL-001 (Baja)**,
  ya recogido en la adenda anterior (tipo de commit `build:`), y **VAL-002 (Media)**, ya reflejado en
  «Versión determinada» (desviación del gate G1: ratificación humana posterior al commit), para
  evaluación de Review.
- **`SECURITY-008` (iteración 1, Aprobado):** CA4 y CA7 cumplidos (101 artefactos del árbol resuelto
  con 0 avisos OSV y control positivo de 8 avisos; `4.2.1` última 4.2.x). **SEC-002 queda cerrado**
  con el criterio de §4; el delta residual se registra como **SEC-001 (Baja, abierto)** —materializa
  RSK-088 y se evalúa en Review—. **SEC-003 (Baja, abierto)** registra inconsistencias de la evidencia
  opcional E0-HIST-008: cabecera «Versión del padre aplicada: 1.0.0» (corregida a `4.2.1` en
  `4e7dda1` con posterioridad a `SECURITY-008`), build en `CACHED` y health check sin respuesta
  (`exit 52`, `health: starting`). EXC-002 sigue vigente sin cambios.
- **Evidencia de la persona:** existe `docs/evidence/E0-HIST-008.md` (aportada por la persona, commit
  `4ec825d`; declara commit `690d5a2` y el log muestra `Spring Boot :: (v4.2.1)`), por lo que la
  afirmación de «Versión determinada» sobre su ausencia corresponde al estado previo a su aportación;
  no existe `docs/evidence/E1-HIST-008.md` y sigue siendo evidencia **opcional** (§7).
- **`docs/operations/despliegue.md`:** sincronizada en su iteración 8 (metadatos, §1, §3, §10, §11 e
  Historial) sin cambio de procedimiento ni de decisiones de HIST-002.
- **`DEPLOYMENT-008` (iteración 1, Aprobado, commit `dd67e2f`):** emitido con posterioridad a esta
  sincronización. Artefactos de despliegue sin cambios (`Dockerfile`, `.dockerignore`,
  `docker-compose.yml`, `.env.example`, `backend/src`, `frontend`, `docs/api`) y E0 válida para los
  artefactos evaluados (`git diff --stat 690d5a2..HEAD` vacío sobre ellos). Quality Gate de DevOps
  cumplido: sin secretos, health check de readiness en Compose, `restart: unless-stopped` y reversión
  por etiqueta. **No hay hallazgos bloqueantes.** Propone **DEP-001 (Media)** y **DEP-002 (Media)** como
  excepciones por tiempos de build y de despliegue **no medidos** (comandos de medición incluidos en el
  informe); su concesión o rechazo corresponde a Review y a la persona responsable, no a este diseño.
  `SEC-001` y `SEC-003` (Baja) siguen abiertos para Review; `SEC-002` cerrado.
- **Informes del Loop:** `REVIEW-008` emitido en su iteración 1 (recomendación del agente «Aprobado con
  observaciones»); su **decisión final** la firma la persona responsable (ver «Convalidación del gate G1
  y decisión final»).

No se modifica ninguna decisión aprobada el 2026-12-17 ni se requiere Re-validación por esta
sincronización ni por el registro de `DEPLOYMENT-008` (`governance.md` §«Política de Documentación» y
§«Re-validación»).

## Convalidación del gate G1 y decisión final (2026-12-18)

**No sustantiva respecto a la política aprobada.** Registra decisiones de la persona responsable tras
`REVIEW-008` (iteración 1, recomendación del agente «Aprobado con observaciones»). **No altera** la
política de versión de ADR-009, el alcance, los criterios CA1–CA8 ni los riesgos; no modifica la
aprobación del 2026-12-17.

| Decisión | Resultado |
|---|---|
| Convalidación del gate G1 (`VAL-002`, Media) | **Convalidado** por Luis Miguel — Product Owner el 2026-12-18: la ratificación de `4.2.1` se registró el 2026-12-18, después del commit `3e4ab1e`, con la evidencia de Maven online (G0), OSV (`{}` para `spring-boot-starter-parent` y `spring-boot-dependencies` `4.2.1`) y `clean verify` (29/29, `All coverage checks have been met.`). **No se reescribe historial.** El defecto de secuencia queda aceptado, no oculto |
| Decisión final de `REVIEW-008` | **Aprobado** (sin observaciones) por Luis Miguel — Product Owner el 2026-12-18. Las observaciones del informe (`SEC-001`, `SEC-003`, `RSK-091`, `REV-001`, `REV-002`) quedan asumidas por la persona |
| `EXC-014` | **Concedida**: decisión final y revisión técnica de la PR #12 sin revisor distinto del autor (equipo unipersonal, `RSK-092`), con los controles compensatorios descritos en `REVIEW-008` |
| `EXC-015` | **Concedida**: se acepta el tipo de commit `build:` del commit `3e4ab1e` (`VAL-001`), sin reescribir historial. Los commits posteriores de este Loop usan solo tipos admitidos por `git.md:58` |
| `EXC-016` | **Concedida**: se aceptan como no medidas las métricas de tiempo de build y de despliegue (`DEP-001`/`DEP-002`), al ser la evidencia E0/E1 opcional según el §7. No se estiman valores |
| `EXC-002` | Vigente sin cambios (Spring Boot 4.2.x frente al 3.x de `spring.md`) |

**Alcance de este registro.** La convalidación de G1 y la constancia de las excepciones se anotan aquí
por afectar a gates y decisiones de este diseño. La **cumplimentación de la sección «Decisión final» de
`docs/reports/REVIEW-008.md`** y su commit corresponden a la persona responsable (Architecture solo
escribe en `docs/design/` y `docs/adr/`). El merge de la PR #12 queda igualmente en manos de la persona.
