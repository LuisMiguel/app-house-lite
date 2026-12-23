# DESIGN-007

## Metadatos

| Campo | Valor |
|---------|---------|
| Diseño | DESIGN-007 |
| Tipo de Loop | Feature |
| Modo | Completo |
| Elemento de origen | HIST-007 — Reproducibilidad del build (Maven Wrapper) (`docs/backlog/HIST-007.md`). Origen en HIST-001: hallazgo DEP-004 (`docs/reports/DEPLOYMENT-001.md:127`), asignado a HIST-007 y condicionado a la decisión final de `REVIEW-001` (EXC-005, 2026-12-14) |
| Pull Request | PR **#11** abierta (`chore: pin backend build with Maven Wrapper 3.9.16 (HIST-007)`) sobre `feature/hist-007-maven-wrapper` → `master` (rama creada desde `master` `1a45541` el 2026-12-17) |
| ADR relacionados | ADR-008 — Fijación de Maven 3.9.16 con Maven Wrapper `only-script` en `backend/` |
| Autor | Architecture Harness (agente `architecture`) |
| Fecha | 2026-12-17 (`date +%F`) |
| Iteración | 1 |

## Resumen

HIST-007 fija la versión de Maven del build de `backend/` mediante Maven Wrapper. El cambio crea y
versiona `backend/mvnw`, `backend/mvnw.cmd` y `backend/.mvn/wrapper/maven-wrapper.properties`, con
Maven **3.9.16** fijado en `distributionUrl` (la misma versión que usa la etapa de build de la imagen
Docker, sin modificarla), ajusta `backend/.gitignore` y `.gitattributes` para que el wrapper se versione
correctamente en Linux y Windows, actualiza `backend/README.md` para usar `./mvnw` (y `.\mvnw.cmd`) y
elimina la dependencia de la versión de Maven instalada en cada entorno (DEP-004). No se toca
`backend/pom.xml`, `backend/Dockerfile`, `docker-compose.yml`, código de aplicación, pruebas ni API.

**Orden de Harness.** El orden estándar del Loop Feature **encaja** con el alcance: es un cambio de
herramienta de build del backend, con Development Backend (crea el wrapper y actualiza README), y sin
frontend (Development Frontend se omite). No hay desviación de orden; ADR-008 documenta la decisión de
versión de Maven y formato del wrapper, no una desviación del Loop.

**Versiones y OSV.** El diseño fija Maven **3.9.16** y el plugin/lógica de wrapper **3.3.2**. Ambas
versiones se verificaron con OSV el 2026-12-17, precedidas de la consulta de control
(`org.apache.logging.log4j:log4j-core` 2.14.1, que devolvió avisos): todas las consultas objetivo
devolvieron `{}` (ver «Verificación OSV»). `{}` no acredita la existencia del artefacto; la resolución
real se comprueba en Development con `./mvnw -v` y `./mvnw verify` (RSK-074).

**Docker.** Ningún paso del Loop necesita Docker. El wrapper se genera y se verifica con JDK 21 y red
en el contenedor de agentes; `Dockerfile` y `docker-compose.yml` están excluidos y no se reconstruye
ninguna imagen. No se requiere evidencia E0. La sección «Entorno sin Docker y verificación opcional en
Windows» define los comandos que una persona puede ejecutar en Windows y cómo registrarlos si desea
aportar evidencia de `mvnw.cmd`.

### Definition of Ready

| Criterio | Evidencia en HIST-007 | Estado |
|---|---|---|
| Contexto: elemento de origen | `docs/backlog/HIST-007.md`; origen HIST-001 (DEP-004, `docs/reports/DEPLOYMENT-001.md:127`), asignación explícita en el backlog (`bbe661a`, `c59a974`) y condicionada a la decisión final de `REVIEW-001` (2026-12-14) | Cumple |
| Alcance: descripción clara | Secciones «Descripción» y «Alcance» con incluido (wrapper y `maven-wrapper.properties`, README) y excluido (`pom.xml`, `Dockerfile`, `docker-compose.yml`, código de aplicación) | Cumple |
| Aceptación: criterios | 3 criterios de aceptación numerados (CA1–CA3) | Cumple |
| Dependencias | «Dependencias: HIST-001 aprobado». HIST-001 tiene decisión final **Aprobado con observaciones** el 2026-12-14 (`REVIEW-001`), con EXC-005 y RSK-026 aceptados | Cumple |
| Prioridad | «Prioridad: Baja» | Cumple |

### Modo

Loop Feature ⇒ modo **Completo** conforme a `docs/framework/harness/architecture.md`. Se evalúan
igualmente las cinco condiciones de escalado (más abajo): la decisión de versión de Maven y el formato
del wrapper justifican ADR-008; el modo seguiría siendo Completo si el Loop fuera Bugfix o Refactor.

## Alcance

### Incluido

- Generación y versionado en `backend/` de:
  - `backend/mvnw` (ejecutable, LF);
  - `backend/mvnw.cmd` (CRLF para Windows);
  - `backend/.mvn/wrapper/maven-wrapper.properties` con Maven **3.9.16** fijado y wrapper **3.3.2**
    en modo `only-script`.
- Ajuste de `backend/.gitignore` para dejar de ignorar `.mvn/` y permitir versionar
  `.mvn/wrapper/maven-wrapper.properties` (el fichero actual ignora `.mvn/`).
- Ajuste mínimo de `.gitattributes` para fijar EOL de `backend/mvnw` (`text eol=lf`) y
  `backend/mvnw.cmd` (`text eol=crlf`).
- Actualización de `backend/README.md` (CA3): requisitos sin dependencia de Maven instalado, comandos
  de arranque/build/testing con `./mvnw` (y `.\mvnw.cmd` en Windows), versión fijada y retirada de
  «No se usa Maven Wrapper».
- Ejecución de `./mvnw -v` y `./mvnw -B clean verify` en `backend/` para CA1 y CA2.
- Sincronización documental, en el Harness Documentation, de las dos referencias obsoletas de
  `docs/operations/despliegue.md` que afirman que no se usa Maven Wrapper (líneas 57-59 y 660), sin
  cambiar decisiones de HIST-002 ni el procedimiento de despliegue (el build de la imagen sigue sin
  usar el wrapper).
- Informes del Loop: `VALIDATION-007`, `SECURITY-007`, `DEPLOYMENT-007`, `REVIEW-007`; este
  `DESIGN-007` y `ADR-008`.

### Excluido

- Cualquier cambio en `backend/pom.xml` (versiones de dependencias, plugins, declaración del
  `maven-wrapper-plugin` o del `spring-boot-maven-plugin`).
- Cualquier cambio en `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`,
  `.env.example` o `docs/operations/despliegue.md` más allá de la sincronización de las dos
  referencias a «No se usa Maven Wrapper» (sin tocar procedimiento, imágenes ni decisiones).
- Cambios en código de aplicación, pruebas, configuración de la aplicación, `docs/api/openapi.json`
  o `frontend/`.
- Fijar o usar una versión de Maven distinta de 3.9.16 (p. ej. 3.8.7 del entorno que ejecutó
  DEPLOYMENT-001) ni actualizar la imagen base `maven:3.9.16-eclipse-temurin-21`.
- Añadir CI/CD, hooks, Maven Toolchains, Enforcer o plugins nuevos al `pom.xml`.
- Reescritura de historial, `git push`, merge o apertura automática de PR desde agentes.

## Situación actual

Leído en la rama `feature/hist-007-maven-wrapper` (base `master` `1a45541`) el 2026-12-17:

| Elemento | Estado actual | Implicación |
|---|---|---|
| `backend/` | Sin `mvnw`, `mvnw.cmd` ni `.mvn/` | No existe constructor fijado; DEP-004 abierto |
| `backend/.gitignore:2` | Ignora `.mvn/` | Si se generase el wrapper sin cambiar esta regla, `.mvn/wrapper/maven-wrapper.properties` no se versionaría (RSK-075) |
| `backend/README.md:42-44` | Requisitos «JDK 21», «Maven 3.6.3+», «No se usa Maven Wrapper en este repositorio» | Contradice CA3 |
| `backend/README.md:50,53,77,80,89,119` | Comandos con `mvn` | Deben pasar a `./mvnw` / `.\mvnw.cmd` (CA3) |
| `backend/pom.xml` | Sin plugin de wrapper; JaCoCo `check` configurado con `LINE >= 0.80` | No se modifica |
| `backend/Dockerfile:9,15-20` | Build con `maven:3.9.16-eclipse-temurin-21` por digest y `mvn -B -DskipTests dependency:go-offline/package`; no copia el wrapper | Excluido de HIST-007; usa ya Maven 3.9.16 |
| `docs/operations/despliegue.md:57-59,660` | Dice «No se usa Maven Wrapper» / «Maven Wrapper fuera de alcance (DEP-004)» | Queda obsoleto tras HIST-007; se sincroniza en Documentation |
| `docs/backlog/HIST-007.md:3` | Dependencia «HIST-001 aprobado» | Satisfecha (`REVIEW-001`, 2026-12-14) |
| `.gitattributes` | Solo fija EOL LF para Dockerfile, `*.dockerignore`, `*.yml`, `*.yaml`, `.env.example` | No cubre `mvnw`/`mvnw.cmd`; se añaden reglas mínimas (RSK-076) |
| Código y pruebas | Sin cambios desde HIST-003/HIST-006; 8 clases de prueba con **29** pruebas en `backend/target/surefire-reports` y 29/29 en `VALIDATION-003`/`VALIDATION-006` | Línea base real para CA2 (ver RSK-073) |
| Entorno | Este contenedor ha permitido `date`, `git` y `curl` a OSV; no dispone de Docker | No se necesita Docker; OSV ejecutado (ver «Verificación OSV») |

**Nota sobre la base de rama.** La rama `feature/hist-007-maven-wrapper` se ha creado desde `master`
(`1a45541`) y no desde `chore/backlog-hist-008`, que solo añade `docs/backlog/HIST-008.md` y queda
fuera de este Loop. `docs/backlog/HIST-007.md` ya está en `master` (`bbe661a`, `c59a974`).

## Causa raíz (solo Bugfix)

N/A (Loop Feature).

## Línea base y motivación (solo Refactor)

N/A (Loop Feature).

## Solución propuesta

### 1. Versión y formato del wrapper

- **Maven fijado:** `3.9.16`.
  - Es la versión que ya usa la etapa de build de la imagen (`backend/Dockerfile:9`,
    `maven:3.9.16-eclipse-temurin-21`, verificada en `E0-HIST-002`, `E0-HIST-003`, `E0-HIST-004`), por
    lo que el build local con wrapper queda alineado con el de la imagen sin cambiar el `Dockerfile`.
  - Es compatible con JDK 21 (requisito del proyecto) y no requiere cambiar `pom.xml`.
  - Se descarta fijar `3.8.7` (versión del entorno que ejecutó `DEPLOYMENT-001`) para no mantener dos
    versiones de Maven distintas entre build local e imagen.
- **Wrapper:** Maven Wrapper **3.3.2**, distribución `only-script`.
  - `only-script` genera `mvnw`, `mvnw.cmd` y `maven-wrapper.properties` sin versionar un
    `maven-wrapper.jar` binario; los scripts descargan la distribución fijada desde la URL de
    `maven-wrapper.properties`.
  - El plugin se invoca con versión coordinada explícita y no se declara en `pom.xml` (excluido).

Comando de generación (Development Backend, desde `backend/`, con el Maven local o con cualquier
Maven 3.6.3+ disponible; después el wrapper se usa siempre vía `./mvnw`):

```bash
cd backend
mvn -N org.apache.maven.plugins:maven-wrapper-plugin:3.3.2:wrapper \
  -Dmaven=3.9.16 -Dtype=only-script
```

Contenido esperado de `backend/.mvn/wrapper/maven-wrapper.properties` (las líneas efectivas de
wrapper; el plugin puede añadir comentarios de cabecera, que se conservan):

```properties
wrapperVersion=3.3.2
distributionType=only-script
distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.16/apache-maven-3.9.16-bin.zip
```

Criterio de conformidad: la versión de Maven de `distributionUrl` es exactamente `3.9.16`; no se
sustituye por otra versión sin volver a Architecture. Si el plugin generase un nombre de propiedad o
formato distinto compatible con Maven Wrapper 3.3.2, se conserva el generado siempre que fije Maven
3.9.16 y sea verificable con `./mvnw -v` (CA1); cualquier ambigüedad se escala a Architecture.

### 2. `backend/.gitignore` y `.gitattributes`

`backend/.gitignore` actual:

```text
target/
.mvn/
*.log
```

Cambio propuesto (negar solo el wrapper y mantener ignorado el resto de `.mvn/` local):

```text
target/
.mvn/*
!.mvn/wrapper/
*.log
```

`.gitattributes` — añadir dos líneas al final, sin tocar las existentes:

```text
backend/mvnw text eol=lf
backend/mvnw.cmd text eol=crlf
```

`.gitattributes` está en la raíz y se aplica al checkout; así `mvnw` no recibe CRLF en Windows y
`mvnw.cmd` no recibe LF en clientes que conviertan. Con `.gitignore` ajustado, Git debe versionar los
tres ficheros del wrapper y conservar `backend/mvnw` con modo `100755`.

### 3. `backend/README.md` (CA3)

Cambios acotados:

- **Requisitos:** dejar solo `JDK 21` y sustituir las dos líneas de Maven
  (`backend/README.md:43-44`) por una nota de que Maven **3.9.16** se descarga y usa mediante Maven
  Wrapper (`./mvnw` / `.\mvnw.cmd`), sin depender de la instalación local.
- **Arranque local** (`backend/README.md:48-54`), **Ejecución** (`:75-84`), **Testing** (`:86-90`) y
  regeneración de OpenAPI (`:116-121`): cambiar `mvn ...` por `./mvnw ...` en los bloques de
  comandos. Se añade una línea indicando que en Windows PowerShell se usa `.\mvnw.cmd ...` con los
  mismos argumentos.
- **Historial** (`:144-152`): añadir una fila fechada de HIST-007 (wrapper 3.9.16 y comandos).
- No se cambian endpoints, configuración, arquitectura ni tablas de testing más allá de los comandos.

Verificación CA3: en `backend/README.md` no queda ninguna instrucción de build/arranque con `mvn`
desnudo ni la frase «No se usa Maven Wrapper»; toda instrucción usa `./mvnw` o `.\mvnw.cmd`.

### 4. Verificación de criterios de aceptación

| CA | Verificación prevista | Evidencia |
|---|---|---|
| CA1 | `backend/mvnw`, `backend/mvnw.cmd` y `backend/.mvn/wrapper/maven-wrapper.properties` versionados; `./mvnw -v` desde `backend/` reporta `Apache Maven 3.9.16` (y Java 21) | `git ls-files backend/mvnw backend/mvnw.cmd backend/.mvn/wrapper/maven-wrapper.properties`; salida de `./mvnw -v` en DEVELOPMENT/VALIDATION-007; comprobación de `100755` en `git ls-files -s backend/mvnw` |
| CA2 | Antes del cambio: `mvn -B clean verify` (línea base). Después: `./mvnw -B clean verify` en `backend/`; mismo resultado que la línea base, 29/29 pruebas en el árbol actual (ver RSK-073) y `All coverage checks have been met.` (JaCoCo `LINE >= 0.80`) | Salida de ambos comandos y `target/surefire-reports`/`target/site/jacoco` en VALIDATION-007 |
| CA3 | `backend/README.md` documenta `./mvnw` como comando de build y no exige Maven instalado | Lectura/diff de `backend/README.md`; búsqueda de `mvn ` en comandos; VALIDATION-007 |

No se añaden pruebas unitarias nuevas: no hay código de aplicación nuevo ni modificado; la
verificación es de ejecución del build y de documentación (cobertura del código nuevo/modificado N/A).
Se conserva la cobertura global y el `check` de JaCoCo sin exclusiones nuevas.

### 5. Verificación OSV

Ejecutada por Architecture el **2026-12-17** con `curl -s https://api.osv.dev/v1/query -d '{...}'`
(ecosistema `Maven`):

1. **Consulta de control** — `org.apache.logging.log4j:log4j-core` `2.14.1`:
   respuesta **no vacía**, con múltiples avisos (entre ellos `GHSA-3pxv-7cmr-fjr4`,
   `GHSA-7rjr-3q55-vv33`, `GHSA-jfh8-c2jp-5v3q`). Confirma que el endpoint y los nombres de paquete
   responden correctamente.
2. **Consulta objetivo** — `org.apache.maven:maven-core` `3.9.16`: `{}`.
3. **Consulta objetivo** — `org.apache.maven:apache-maven` `3.9.16`: `{}`.
4. **Consulta objetivo** — `org.apache.maven.plugins:maven-wrapper-plugin` `3.3.2`: `{}`.
5. **Consulta objetivo** — `org.apache.maven.wrapper:maven-wrapper` `3.3.2`: `{}`.

Resultado registrado: sin avisos conocidos en OSV para las coordenadas consultadas. Limitaciones:
OSV no valida que la versión exista; la existencia y descarga real se acreditan en Development con
`./mvnw -v`/`./mvnw verify` (RSK-074). Security re-ejecutará control + consulta objetivo si el
wrapper o las versiones cambian, y verificará que el build no incorpora dependencias nuevas al
`pom.xml` (no se modifica).

### 6. Orden de Harness

Orden estándar del Loop Feature, sin desviación:

```text
Architecture (Completo) → Aprobación (persona) → Development Backend → Validation → Security
→ Documentation → DevOps → Review
```

| Harness | Posición | Alcance en HIST-007 |
|---|---|---|
| Architecture | 1.º | DESIGN-007 y ADR-008; rama `feature/hist-007-maven-wrapper`; commit solo de `docs/design` y `docs/adr` tras aprobación |
| Development Backend | 2.º | Línea base, generación del wrapper, `.gitignore`, `.gitattributes`, `backend/README.md`, verificación CA1–CA3, commit y apertura de PR (con confirmación humana para push/PR) |
| Development Frontend | Omitido | Sin cambios de frontend (`feature.md` permite omitirlo indicándolo) |
| Validation | 3.º | CA1–CA3 con `./mvnw -v` y `./mvnw -B clean verify`; 29/29 y JaCoCo; ausencia de cambios en código/`pom.xml`/Docker; emite VALIDATION-007 |
| Security | 4.º | Re-ejecución OSV con control, revisión de `maven-wrapper.properties`, URL HTTPS fijada, ausencia de secretos y de cambios en `pom.xml`; emite SECURITY-007 |
| Documentation | 5.º | Verifica README (CA3) y sincroniza las dos referencias obsoletas de `docs/operations/despliegue.md` (sin cambiar decisiones); registra trazabilidad |
| DevOps | 6.º | Obligatorio en Feature; revisión estática de que `Dockerfile`, `docker-compose.yml`, `.dockerignore` y variables no cambian; confirma reproducibilidad del build local con Maven 3.9.16; **no ejecuta Docker**; emite DEPLOYMENT-007 |
| Review | 7.º | Auditoría, trazabilidad y decisión final de la persona responsable (con excepción de independencia de firma si aplica, RSK-082) |

Retornos (Control de Loops): fallo de wrapper, versión no resoluble o CA incumplido → Architecture si
implica cambiar versión/decisión; Development Backend si es corrección de ficheros/README; tras
corregir se re-ejecutan Validation, Security y siguientes. Máximo 3 iteraciones por Harness.

### 7. Entorno sin Docker y verificación opcional en Windows

- **Ningún paso requiere Docker**: no se construye ni se ejecuta ninguna imagen, no se usa Compose y
  los artefactos de despliegue están excluidos. El contenedor de agentes tiene shell para `git`,
  `date`, `curl` (OSV) y podrá ejecutar `./mvnw` en Development/Validation/Security. Por tanto **no
  aplica la regla 12** de `AGENTS.md` para este Loop: no hay `E0-HIST-007` que aportar antes de
  DevOps.
- **Comandos opcionales de una persona en Windows (PowerShell)** para acreditar `mvnw.cmd` y el
  árbol versionado (se ejecutan desde la raíz del repositorio, en la rama y commit del Loop, con JDK
  21 y conexión a Maven Central; no requieren Docker):

```powershell
git rev-parse HEAD
git status --porcelain
cd backend
.\mvnw.cmd -v
.\mvnw.cmd -B clean verify
git ls-files mvnw mvnw.cmd .mvn/wrapper/maven-wrapper.properties
git ls-files -s mvnw
```

  Si la persona ejecuta estos comandos y quiere dejar constancia, pega la salida cruda en
  `docs/evidence/E1-HIST-007.md` **antes de Validation** (regla 12: la aporta la persona; los agentes
  la citan y nunca la completan ni estiman). Si `.\mvnw.cmd` falla, se registra como hallazgo y el
  Loop retorna a Development Backend/Architecture; no se sustituye la versión sin aprobación.
- **OSV desde Windows (opcional, si Security necesita re-ejecutar y el agente no puede)**: misma
  consulta con `curl.exe` y consulta de control `log4j-core` 2.14.1; su salida se pega literal en
  `docs/evidence/E1-HIST-007.md`.

## Componentes afectados

| Componente | Impacto |
|---|---|
| `backend/mvnw` | Nuevo: script Unix del wrapper Maven 3.3.2 `only-script`; ejecutable (LF) |
| `backend/mvnw.cmd` | Nuevo: script Windows del wrapper (CRLF) |
| `backend/.mvn/wrapper/maven-wrapper.properties` | Nuevo: `wrapperVersion=3.3.2`, `distributionType=only-script`, `distributionUrl` de Maven 3.9.16 |
| `backend/.gitignore` | Deja de ignorar `.mvn/` completo para versionar `.mvn/wrapper/` (RSK-075) |
| `.gitattributes` | Añade EOL LF para `backend/mvnw` y CRLF para `backend/mvnw.cmd` (RSK-076) |
| `backend/README.md` | Requisitos y comandos con `./mvnw` / `.\mvnw.cmd`; historial (CA3) |
| `docs/operations/despliegue.md` | Sincronización documental de dos referencias obsoletas a «No se usa Maven Wrapper» (Documentation) |
| `backend/pom.xml`, `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `backend/src/**`, `frontend/**` | **Sin impacto** (excluidos) |
| `docs/design/DESIGN-007.md`, `docs/adr/ADR-008.md` | Nuevos |

## APIs afectadas

| API | Cambio |
|------|---------|
| Ninguna | Sin cambios. `docs/api/openapi.json` no se toca ni se regenera |

## Modelo de datos

Ninguno.

## Condiciones de escalado (Bugfix y Refactor)

| Condición | ¿Se cumple? |
|-----------|-------------|
| Modifica contratos de API públicos | No |
| Cambia el modelo de datos | No |
| Afecta a seguridad | Sí (superficie de build): introduce la descarga de la distribución Maven 3.9.16 desde una URL HTTPS fijada; sin credenciales, autenticación ni datos. Mitigación y revisión en Security y RSK-081 |
| Afecta a más de un módulo o altera sus límites | No: solo herramienta de build de `backend/` y documentación asociada |
| Requiere una decisión que merezca un ADR | Sí: ADR-008 (versión Maven 3.9.16, wrapper 3.3.2 `only-script`, alineación con la imagen sin cambiar el Dockerfile) |

Nota: el Loop es Feature ⇒ modo **Completo** con independencia de esta tabla.

## Riesgos

Los riesgos se numeran a continuación del último ID global en uso (RSK-072, en DESIGN-006/REVIEW-006)
para no colisionar con los existentes.

| ID | Riesgo | Severidad | Mitigación |
|----|----------|----------|----------|
| RSK-073 | **Discrepancia en CA2:** HIST-007 exige «27 pruebas en verde», pero el árbol actual tiene **29** pruebas (8 clases en `backend/target/surefire-reports`; 29/29 en `VALIDATION-003` y `VALIDATION-006`). Cumplir literalmente 27 obligaría a borrar pruebas | Baja | Se interpreta CA2 como «mismo resultado que `mvn verify` antes del cambio»: 29/29 actuales (siempre ≥ 27) y JaCoCo ≥ 80 %. No se elimina ninguna prueba. Validation lo hace constar expresamente; si la persona exige el literal 27, indica «aprobar con cambios» |
| RSK-074 | `maven-wrapper-plugin 3.3.2` o Maven `3.9.16` no resuelven/descargan (OSV `{}` no prueba existencia; red restringida) | Media | Development ejecuta la generación y `./mvnw -v` + `./mvnw verify` con resolución real; si falla la descarga o la versión no existe, se detiene el Loop y se vuelve a Architecture (no se cambia de versión sin aprobación). Persona puede aportar salida de Windows en `E1-HIST-007` |
| RSK-075 | `backend/.gitignore` ignora `.mvn/` y el wrapper queda sin versionar, incumpliendo CA1 | Media | Cambio explícito de `.gitignore` (`.mvn/*` + `!.mvn/wrapper/`); Validation comprueba `git ls-files` de los tres ficheros y que `git check-ignore` no los excluye |
| RSK-076 | EOL incorrecto o pérdida del bit ejecutable de `mvnw` (fallo en Linux/macOS o en Windows) | Media | Reglas de `.gitattributes` (`mvnw` LF, `mvnw.cmd` CRLF); verificación de `git ls-files -s backend/mvnw` = `100755`; ejecución real de `./mvnw -v` y `./mvnw verify` en el contenedor; opcional en Windows con `.\mvnw.cmd` |
| RSK-077 | `mvnw` descarga Maven en la primera ejecución: build dependiente de red/Maven Central en entornos nuevos | Baja | Es el comportamiento estándar del wrapper; la URL y versión quedan fijadas y verificadas; documentado en README; Validation ejecuta con red |
| RSK-078 | Divergencia local/imagen: la imagen sigue usando `mvn` dentro de `maven:3.9.16-eclipse-temurin-21` sin el wrapper (excluido por HIST-007) | Baja | Ambas usan Maven 3.9.16 (misma versión fijada); DevOps confirma por diff que `Dockerfile`/Compose no cambian y documenta que el build de imagen no usa el wrapper; no se amplía alcance |
| RSK-079 | `docs/operations/despliegue.md` afirma «No se usa Maven Wrapper» y contradice el nuevo estado | Baja | Documentation sincroniza solo las dos referencias obsoletas (líneas 57-59 y 660) sin cambiar el procedimiento ni decisiones de HIST-002; si se interpreta como ampliación de alcance, se deja constancia como observación de Review |
| RSK-080 | Actualización incompleta del README: queda algún comando `mvn` o falta la indicación de Windows, incumpliendo CA3 | Baja | Lista cerrada de líneas a cambiar en `backend/README.md`; Validation busca `mvn ` en comandos y verifica `./mvnw`/`.\mvnw.cmd` y ausencia de «No se usa Maven Wrapper» |
| RSK-081 | La distribución de Maven se descarga sin `distributionSha256Sum` en `maven-wrapper.properties` | Baja | URL HTTPS fijada a `repo.maven.apache.org` y versión exacta 3.9.16; Security revisa la propiedad y la ausencia de secretos. Si se dispone del checksum SHA-256 oficial de `apache-maven-3.9.16-bin.zip`, puede añadirse `distributionSha256Sum` en el mismo fichero sin cambiar el diseño; si no se dispone, se registra como recomendación |
| RSK-082 | Equipo unipersonal: revisión técnica de la PR y decisión final de Review recaen en la misma persona que generó el cambio (precedentes EXC-005, EXC-010, EXC-012) | Media | Review redacta la excepción con controles compensatorios; la persona responsable la aprueba o rechaza en la decisión final. El agente no concede la excepción |

## Plan de implementación

| # | Tarea | Interviene |
|---|-------|------------|
| 1 | **Rama del Loop:** `feature/hist-007-maven-wrapper` creada por Architecture desde `master` (`1a45541`) el 2026-12-17; confirmar que se trabaja en ella y no en `chore/backlog-hist-008` | Architecture (hecho) / Development Backend (verifica) |
| 2 | **Aprobar** DESIGN-007, ADR-008 y el plan; tras la aprobación explícita, Architecture rellena la sección «Aprobación» y el Estado del ADR y hace el commit `docs: add DESIGN-007 and ADR-008 (HIST-007)` con `git add docs/design docs/adr` | Persona responsable / Architecture |
| 3 | **Línea base CA2:** desde `backend/`, ejecutar `mvn -B clean verify` y registrar la salida (esperado: `BUILD SUCCESS`, 29/29 pruebas, `All coverage checks have been met.`) | Development Backend |
| 4 | **Generar el wrapper:** `cd backend && mvn -N org.apache.maven.plugins:maven-wrapper-plugin:3.3.2:wrapper -Dmaven=3.9.16 -Dtype=only-script`. Verificar que `maven-wrapper.properties` fija `distributionUrl` de `apache-maven-3.9.16-bin.zip`, `wrapperVersion=3.3.2` y `distributionType=only-script`; no crear `maven-wrapper.jar` | Development Backend |
| 5 | **Versionado y EOL:** ajustar `backend/.gitignore` a `target/`, `.mvn/*`, `!.mvn/wrapper/`, `*.log`; añadir a `.gitattributes` `backend/mvnw text eol=lf` y `backend/mvnw.cmd text eol=crlf`; asegurar `backend/mvnw` ejecutable (`100755`) | Development Backend |
| 6 | **CA3 en README:** actualizar `backend/README.md` (requisitos JDK 21 + Maven 3.9.16 vía wrapper; retirar «No se usa Maven Wrapper»; cambiar los 6 comandos `mvn` a `./mvnw` e indicar `.\mvnw.cmd` en Windows; fila de historial) | Development Backend |
| 7 | **Verificar CA1 y CA2:** `./mvnw -v` (Apache Maven 3.9.16, Java 21); `./mvnw -B clean verify` (29/29, `All coverage checks have been met.`, mismo resultado que la línea base); `git ls-files backend/mvnw backend/mvnw.cmd backend/.mvn/wrapper/maven-wrapper.properties`; `git ls-files -s backend/mvnw` (`100755`) | Development Backend |
| 8 | **Commit y PR:** commit con formato `tipo: descripción` citando HIST-007 (p. ej. `chore: pin backend build with Maven Wrapper 3.9.16 (HIST-007)`), sin mezclar otros ficheros; publicar la rama y abrir PR `feature/hist-007-maven-wrapper` → `master` vinculada a HIST-007, DESIGN-007 y ADR-008 (`git push`/`gh pr create` con confirmación humana; nunca merge) | Development Backend / Persona |
| 9 | **Validation-007:** ejecutar `./mvnw -v` y `./mvnw -B clean verify`; comprobar CA1–CA3 (ficheros versionados, 29/29, JaCoCo ≥ 80 %, bit ejecutable, README sin `mvn` ni «No se usa Maven Wrapper»); comprobar diff acotado (sin `pom.xml`, `Dockerfile`, `docker-compose.yml`, código, tests, API); cobertura de código nuevo/modificado N/A; duplicación informativa; citar `E1-HIST-007` si existe. Emite `VALIDATION-007` | Validation |
| 10 | **Security-007:** re-ejecutar OSV con control positivo (`log4j-core` 2.14.1) y consulta objetivo de las versiones fijadas; revisar `maven-wrapper.properties` (URL HTTPS, versión 3.9.16), ausencia de secretos, ausencia de cambios en `pom.xml`/árbol de dependencias; citar `E1-HIST-007` si existe. Emite `SECURITY-007` | Security |
| 11 | **Documentation:** verificar README (CA3) y sincronizar las dos referencias obsoletas de `docs/operations/despliegue.md` (líneas 57-59 y 660) sin alterar procedimiento ni decisiones de HIST-002; registrar el cambio en Historial; sin informe propio (constancia en `DESIGN-007`/PR) | Documentation |
| 12 | **DevOps-007 (obligatorio en Feature):** revisión estática: confirmar que no cambian `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`, variables, health checks ni recuperación; que el build de imagen sigue usando Maven 3.9.16 sin wrapper y el build local queda fijado a 3.9.16; **no requiere Docker**; métricas de imagen no aplican y no se estiman. Emite `DEPLOYMENT-007` | DevOps |
| 13 | **Review-007:** auditoría integral (DESIGN/ADR, wrapper, README, documentación, diff acotado), trazabilidad HIST-007 → DESIGN-007 → ADR-008 → informes y PR; recomendación y, si aplica, excepción de independencia de firma (RSK-082); **sin decisión final** | Review |
| 14 | **Decisión final de REVIEW-007** por la persona responsable y merge de la PR solo tras decisión Aprobado o Aprobado con observaciones | Persona responsable |

## Harness aplicables

| Harness | Aplica | Motivo si se omite |
|---------|--------|--------------------|
| Development Backend | Sí | Crea el wrapper, ajusta `.gitignore`/`.gitattributes` y actualiza `backend/README.md`; ejecuta CA1–CA3 |
| Development Frontend | No | Sin cambios de frontend (`feature.md`: se omite y se indica en el plan) |
| Validation | Sí | Ejecuta `./mvnw -v` y `./mvnw -B clean verify`, verifica CA1–CA3 y el diff acotado; cobertura nueva/modificada N/A |
| Security | Sí | OSV con control, propiedades del wrapper, secretos y ausencia de cambios en dependencias |
| Documentation | Sí | Verifica CA3 y sincroniza las dos referencias obsoletas de `docs/operations/despliegue.md` |
| DevOps | Sí (obligatorio en Feature) | Revisión estática de que Docker/Compose, health check y recuperación no cambian; no ejecuta Docker ni métricas de imagen |
| Review | Sí | Auditoría, trazabilidad y decisión final de la persona responsable |

## Trazabilidad

| Elemento | Referencia |
|---|---|
| Elemento de origen | `docs/backlog/HIST-007.md` (CA1–CA3) |
| Origen de los hallazgos | HIST-001: DEP-004 (`docs/reports/DEPLOYMENT-001.md:127`), cierre condicionado a la decisión final de `REVIEW-001` (2026-12-14) |
| Diseño | `docs/design/DESIGN-007.md` (este documento) |
| Decisión arquitectónica | `docs/adr/ADR-008.md` |
| Rama | `feature/hist-007-maven-wrapper` (creada desde `master` `1a45541` el 2026-12-17) |
| Pull Request | PR **#11** (`feature/hist-007-maven-wrapper` → `master`) |
| Informes previstos | VALIDATION-007, SECURITY-007, DEPLOYMENT-007, REVIEW-007 |

## Aprobación

Respuesta explícita de la persona responsable obtenida el 2026-12-17 (pregunta de aprobación con opciones aprobar / aprobar con cambios / rechazar).

| Responsable | Fecha | Resultado |
|-------------|--------|------------|
| Luis Miguel — Product Owner | 2026-12-17 | **Aprobado** DESIGN-007, ADR-008 y el plan de implementación en la iteración 1 |

## Control de iteraciones

| Iteración | Fecha | Cambio | Resultado |
|---|---|---|---|
| 1 | 2026-12-17 | Diseño inicial de HIST-007 en modo Completo: Maven Wrapper 3.3.2 `only-script` con Maven 3.9.16, ajuste de `.gitignore`/`.gitattributes`, README con `./mvnw`, OSV con control positivo, riesgos RSK-073 a RSK-082, ADR-008 | **Aprobado** por Luis Miguel — Product Owner el 2026-12-17 |

## Sincronización de metadatos (2026-12-17)

**No sustantiva.** Cierra `VAL-001` de `VALIDATION-007`: se actualiza el campo «Pull Request» de
DESIGN-007 y de ADR-008 de «Pendiente» a la **PR #11** (`feature/hist-007-maven-wrapper` → `master`).
No cambia ninguna decisión, alcance, riesgo, plan ni aprobación; la aprobación del 2026-12-17 sigue
vigente. El resto de hallazgos corresponde a Documentation (`VAL-002`, `docs/operations/despliegue.md`)
y es ajeno al Loop (`VAL-003`, `docs/backlog/HIST-008.md`).

## Sincronización de Documentation (2026-12-17)

Documentation ha sincronizado la documentación con lo implementado **sin alterar ninguna decisión
aprobada** (Re-validación de `governance.md`). No se abre iteración nueva: no cambia ninguna decisión,
criterio de aceptación, riesgo ni tarea del plan. Conforme al plan (tarea 11), Documentation no emite
informe propio; la constancia queda en esta sección y en la PR #11.

Entry Criteria: funcionalidad implementada en `183d92f`; DESIGN-007 y ADR-008 aprobados el 2026-12-17;
`VALIDATION-007` iteración 1 Aprobado y `SECURITY-007` iteración 1 Aprobado. No existe iteración previa
de Documentation para HIST-007 ni informe de Documentation en `docs/reports/`.

| Comprobación | Evidencia | Resultado |
|---|---|---|
| CA3 — `backend/README.md` | Lectura de `backend/README.md:40-152`: requisitos con JDK 21 y Maven 3.9.16 vía wrapper (`./mvnw` / `.\mvnw.cmd`); comandos de arranque, ejecución, testing y regeneración de OpenAPI con `./mvnw`; indicación de `.\mvnw.cmd` en Windows; fila de Historial de HIST-007; sin la frase «No se usa Maven Wrapper» ni comando `mvn` desnudo (`grep -n -E "mvn( |$)|mvnw|Maven Wrapper" backend/README.md`) | Cumple; no requiere cambios en esta iteración |
| Guía operativa — `VAL-002` (Baja, VALIDATION-007) | `docs/operations/despliegue.md`: §1 (referencia a «No se usa Maven Wrapper»), §10 (fila «No hay `./mvnw` en el repositorio»), metadatos, §11 Trazabilidad e Historial (iteración 7) | Atendido en documentación: §1 y §10 reflejan Maven Wrapper 3.3.2 `only-script` con Maven 3.9.16 para el build local y que el build de la imagen sigue usando `mvn` en `maven:3.9.16-eclipse-temurin-21` sin el wrapper; sin cambios de procedimiento ni de decisiones de HIST-002. El cierre formal corresponde a Validation/Review |
| Guía operativa — metadatos y trazabilidad | `docs/operations/despliegue.md` (cabecera, §11 y Historial): HIST-007, DESIGN-007, ADR-008, rama `feature/hist-007-maven-wrapper`, PR #11, `VALIDATION-007` y `SECURITY-007`; evidencia E0/E1 no aplica (sin Docker) | Actualizada sin alterar decisiones ni el procedimiento de HIST-002 |
| API / OpenAPI | `git diff --stat 1a45541..HEAD -- backend/src docs/api` vacío; `md5sum docs/api/openapi.json` = `c3196aa02e11cd2d91beefed626a049e` | La API no cambió (coherente con «APIs afectadas»): no se regenera el contrato ni se arranca la aplicación |
| Diagramas | Búsqueda de `*.puml`, `*.mmd`, `*.drawio` y `*.svg` en el repositorio | No existen diagramas que actualizar |
| Evidencia de la persona | `ls docs/evidence/` → `E0-HIST-002.md`, `E0-HIST-003.md`, `E0-HIST-004.md`, `E1-HIST-002.md`; no existe `E0-HIST-007.md` ni `E1-HIST-007.md` | Coherente con DESIGN-007 (ningún paso requiere Docker); no hay evidencia que citar ni estimar |
| Sincronización DESIGN/ADR | DESIGN-007 y ADR-008: implementación y metadatos de PR #11 coinciden con el diseño y el ADR; no se detecta ninguna desviación de decisión | Sin cambios en decisiones; no procede Re-validación. `VAL-001` (Baja, VALIDATION-007) ya quedó cerrado en `8f38c76` con la PR #11 en DESIGN-007 y ADR-008 |
| Hallazgos abiertos ajenos | `VAL-003` (Baja, VALIDATION-007): `docs/backlog/HIST-008.md` sin versionar, ajeno a la rama; `SEC-001` y `SEC-002` (Baja, SECURITY-007): recomendaciones de seguridad/futuras historias | No corresponden a Documentation; se conservan abiertos para Review/persona |
| Alcance de la iteración | Solo se modifican `docs/operations/despliegue.md` y esta sección de `docs/design/DESIGN-007.md`; sin cambios en código, tests, configuración, Docker, Compose, API ni `docs/backlog/` | Sin cambios fuera de documentación; árbol de trabajo con el untracked ajeno `docs/backlog/HIST-008.md` que no se incluye |

### Historial de iteraciones de Documentation

| Iteración | Fecha | Disparador | Resultado |
|---|---|---|---|
| 1 | 2026-12-17 | Primera ejecución de Documentation para HIST-007 tras `VALIDATION-007` iteración 1 (Aprobado) y `SECURITY-007` iteración 1 (Aprobado); verificación CA3 y atención de `VAL-002` | **Aprobado**: README verificado; `docs/operations/despliegue.md` sincronizada (dos referencias obsoletas, metadatos, §11 e Historial); API/OpenAPI sin cambios; sin diagramas; sin evidencia E0/E1; sin desviaciones de diseño |
