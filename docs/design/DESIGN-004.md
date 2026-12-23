# DESIGN-004

## Metadatos

| Campo | Valor |
|---------|---------|
| Diseño | DESIGN-004 |
| Tipo de Loop | Feature |
| Modo | Completo |
| Elemento de origen | HIST-004 — Endurecimiento de contexto Docker y trazabilidad de evidencia E0-bis (`docs/backlog/HIST-004.md`) |
| Pull Request | #8 — https://github.com/LuisMiguel/app-house/pull/8 (`feature/hist-004-dockerignore-e0-bis` → `master`, abierta el 2026-12-16) |
| ADR relacionados | ADR-006 (nuevo: orden de Harness con DevOps en dos fases para HIST-004); se apoyan ADR-002 (precedente de orden no estándar) y ADR-004 (criterio OSV de la imagen runtime endurecida) |
| Autor | Architecture Harness (agente `architecture`) |
| Fecha | 2026-12-15 |
| Iteración | 2 — adenda de retorno de DevOps Fase B (ver «Adenda de retorno de DevOps Fase B (2026-12-16) — iteración 2») |

## Resumen

HIST-004 cierra hallazgos heredados de HIST-002 mediante un cambio **mínimo y sin código de
aplicación**:

1. **SEC-003 / DEP-005 (Baja)**: `backend/.dockerignore` incorpora reglas explícitas para excluir
   `.env` y `*.env` del contexto de build de Docker. Hoy el `.env` vive en la raíz del repositorio,
   fuera del contexto `./backend`, por lo que la medida es **defensa en profundidad**, no corrige una
   exposición existente.
2. **VAL-006 / SEC-002 / DEP-006 (Baja)**: se estandariza el guion de la evidencia **E0-bis** para que
   declare el commit del repositorio construido (`git rev-parse HEAD`) y se ejecute sobre los
   artefactos versionados —en particular el `backend/Dockerfile` cuya etapa se declara con `AS` en
   mayúsculas—, sin advertencias de sintaxis (`FromAsCasing`).
3. **CA3**: la evidencia E0-bis re-ejecuta `osv-scanner scan image` sobre la imagen runtime endurecida
   `app-house-backend:runtime-hardened` y mantiene el criterio duro de ADR-004: cero críticas y cero
   altas (`No issues found`).

No se modifican `backend/src/**`, `backend/pom.xml`, `backend/Dockerfile`, `docker-compose.yml`,
`.env.example` ni las versiones de plataforma, dependencias o imágenes fijadas. El cambio se limita a
`backend/.dockerignore`, la documentación operativa (`docs/operations/despliegue.md`), la evidencia
aportada por la persona (`docs/evidence/E0-HIST-004.md`) y los artefactos de gobernanza
(DESIGN-004, ADR-006 e informes).

**Orden de Harness.** El orden estándar del Loop Feature no encaja: no hay Development de aplicación y
el único artefacto operativo que cambia (`backend/.dockerignore`) es un artefacto de despliegue que,
conforme al precedente de ADR-002, crea DevOps; sin embargo Validation y Security deben revisarlo y el
Entry Criteria de DevOps exige sus informes sin bloqueos. La desviación se resuelve con **DevOps en dos
fases** (Fase A: autoría de `.dockerignore` y PR; Fase B: verificación y DEPLOYMENT-004), formalizada en
**ADR-006**. Documentation conserva su posición estándar (después de Security) para actualizar la guía
operativa y sincronizar DESIGN/ADR.

### Definition of Ready

| Criterio | Evidencia en HIST-004 | Estado |
|---|---|---|
| Contexto: elemento de origen | `docs/backlog/HIST-004.md`. Origen registrado en la propia historia: hallazgos SEC-002 y SEC-003 (`SECURITY-002.md`), VAL-006 (`VALIDATION-002.md`) y DEP-005 y DEP-006 (`DEPLOYMENT-002.md`), agrupados en `REVIEW-002.md`; REVIEW-003 registra HIST-004 como sucesor de SEC-003/DEP-005 | Cumple |
| Alcance: descripción clara | Secciones «Descripción» y «Alcance» de HIST-004, con incluido y excluido explícitos | Cumple |
| Aceptación: criterios | 3 criterios de aceptación numerados y verificables (CA1-CA3) | Cumple |
| Dependencias | «Dependencias: HIST-002 aprobado». HIST-002 está cerrado en `master` (REVIEW-002 con decisión final el 2026-12-14); los artefactos de despliegue están versionados desde HIST-002 y la imagen se reconstruyó y verificó en HIST-003 | Cumple |
| Prioridad | «Prioridad: Baja» | Cumple |

### Modo

Loop Feature ⇒ modo **Completo** conforme a `docs/framework/harness/architecture.md`. Se registra
igualmente la evaluación de las cinco condiciones de escalado (más abajo), que confirmarían el modo
Completo si el Loop fuera Bugfix o Refactor.

## Alcance

### Incluido

- `backend/.dockerignore`: añadir reglas explícitas `.env` y `*.env` para excluir ficheros de entorno
  del contexto de build (CA1).
- `docs/operations/despliegue.md`: incorporar/actualizar el **guion estandarizado de verificación
  E0-bis** (PowerShell para la persona en Windows), con `git rev-parse HEAD`, construcción de la imagen
  runtime endurecida desde el `backend/Dockerfile` versionado y `osv-scanner scan image`; reflejar las
  nuevas reglas de `.dockerignore` y actualizar las observaciones de SEC-003 / VAL-006 / SEC-002 cuando
  los informes de este Loop lo confirmen.
- `docs/evidence/E0-HIST-004.md`, **aportada por la persona** (regla 12 de `AGENTS.md`): salida cruda de
  la ejecución E0-bis estandarizada sobre el commit de la rama que contiene el `.dockerignore` y el
  `Dockerfile` versionado. Los agentes la citan; no la estiman, completan ni corrigen.
- `docs/design/DESIGN-004.md`, `docs/adr/ADR-006.md` y los informes de los Harness del Loop
  (`VALIDATION-004`, `SECURITY-004`, `DEPLOYMENT-004`, `REVIEW-004`).
- Verificación de CA1-CA3 por Validation, Security, DevOps Fase B y Review, incluyendo la regresión
  sin Docker (`mvn -B clean verify`) para confirmar que la aplicación no cambia.

### Excluido

- Cualquier cambio en `backend/src/**`, `backend/pom.xml`, pruebas de aplicación, configuración de la
  aplicación (`application*.yml`) o `frontend/**`.
- Cambios en `backend/Dockerfile` (incluidas las imágenes base, sus tags o digests), en la selección de
  imágenes, en `docker-compose.yml` o en sus puertos, y en `.env.example`, `.gitattributes` o
  `.gitignore`.
- Cambios en el criterio duro OSV de ADR-004 o en su orden de fallback. Si E0-bis devolviera críticas o
  altas, se detiene el Loop y se vuelve a Architecture; no se cambia el `Dockerfile` dentro de HIST-004.
- Nuevas mediciones E1 de build, despliegue, tamaño final, consumo de recursos o versiones del motor
  Docker (HIST-005) ni cambios de metadatos de PR o normalización de commits (HIST-006).
- Maven Wrapper (HIST-007), CI/CD, base de datos, Redis y despliegue a entornos reales.

## Situación actual

- **`backend/.dockerignore`** tiene 10 líneas (`target/`, `.mvn/`, `*.log`, `logs/`, `.idea/`, `*.iml`,
  `.vscode/`, `.classpath`, `.project`, `.settings/`). No contiene ninguna regla para `.env` ni `*.env`.
  El contexto de build de Compose es `./backend` y el fichero `.env` del proyecto vive en la raíz, por
  lo que hoy no entra en la imagen; la exclusión es una medida de defensa en profundidad
  (SEC-003 y DEP-005). No hay ficheros `*.env` versionados ni presentes en `backend/`.
- **`backend/Dockerfile`** (42 líneas, sin cambios previstos) usa `AS build` en la línea 9 y `AS runtime`
  en la línea 23, ambos en mayúsculas; fija las dos imágenes base por tag exacto + digest
  (`maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…` y
  `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…`), ejecuta `apk upgrade --no-cache` en runtime,
  usa el usuario `10001:10001` y no declara `HEALTHCHECK` (vive en `docker-compose.yml`).
- **Evidencia E0-bis previa**: `docs/evidence/E0-HIST-002.md` contiene una sección E0-bis ejecutada
  sobre una revisión intermedia del `Dockerfile` (`as runtime` en minúsculas): su log muestra el aviso
  `FromAsCasing` y no declara `git rev-parse HEAD` (solo el `commit` de `osv-scanner`). Su resultado
  `No issues found` es coherente con E1, pero VAL-006, SEC-002 y DEP-006 exigen que la próxima E0-bis
  declare el commit construido y use los artefactos versionados. `docs/evidence/` contiene
  `E0-HIST-002.md`, `E1-HIST-002.md` y `E0-HIST-003.md`; no existe todavía evidencia de HIST-004.
- **Documentación operativa**: `docs/operations/despliegue.md` (§8 «Reproducibilidad, versiones y
  digest») cita los resultados de E0-bis, pero **no contiene el guion E0-bis completo y reutilizable**;
  el guion está en `docs/design/DESIGN-002.md`. En §10 figuran como observaciones abiertas SEC-003 y
  VAL-006/SEC-002. La guía cita el contexto `./backend` y que `.dockerignore` excluye `target/`,
  `.mvn/`, logs e IDE; no menciona `.env`/`*.env`.
- **Informes de origen**: SECURITY-002 registra SEC-002 (E0-bis sin commit y sobre revisión intermedia)
  y SEC-003 (`.dockerignore` sin `.env`/`*.env`); VALIDATION-002 registra VAL-006 (mismo asunto que
  SEC-002); DEPLOYMENT-002 registra DEP-005 (mismo asunto que SEC-003) y DEP-006 (E0-bis sin commit).
  REVIEW-002 los agrupa y declara abiertos; REVIEW-003 los mantiene fuera del alcance de HIST-003 y
  registra HIST-004 como sucesor de SEC-003/DEP-005.
- **Estado del repositorio**: la rama `feature/hist-004-dockerignore-e0-bis` se ha creado desde `master`
  (commit `e4d1a3f`, con HIST-003 integrada). El árbol de trabajo está limpio. No existe todavía Pull
  Request para esta rama.
- **Entorno del Harness**: este contenedor no tiene Docker ni Docker Compose, por lo que la ejecución
  E0-bis la aporta una persona en Windows. En esta sesión el shell del agente permitió `date` y `git`,
  pero rechazó las consultas de red (`curl`, `wget`, `python3`) con `Permission denied: shell`; ver
  «Verificación OSV».

## Causa raíz (solo Bugfix)

N/A (Loop Feature).

## Línea base y motivación (solo Refactor)

N/A (Loop Feature).

## Solución propuesta

### 1. Endurecimiento de `backend/.dockerignore` (CA1)

Añadir al final de `backend/.dockerignore`, conservando las 10 reglas existentes y el final de línea LF
(`*.dockerignore text eol=lf` en `.gitattributes`):

```dockerignore
# Entorno local: nunca en el contexto de build (SEC-003 / DEP-005; HIST-004).
.env
*.env
```

Criterios:

- Las reglas son explícitas y legibles: `.env` y `*.env`.
- No se excluye ningún fichero necesario para el build: el contexto solo necesita `pom.xml`, `src/` y
  el `Dockerfile` (este último se lee aparte del contexto). En `backend/` no hay ningún fichero que
  coincida con esos patrones.
- No cambia el contenido de la imagen ni el comportamiento en ejecución: el `.env` del proyecto ya
  estaba fuera del contexto `./backend`; la regla elimina el riesgo futuro de copiar un `.env` si se
  creara dentro de `backend/` o se distribuyera el contexto.

### 2. Evidencia E0-bis estandarizada (CA2 y CA3)

La persona con Docker Desktop en Windows ejecuta el siguiente guion sobre el commit de la rama que
contiene el cambio de `.dockerignore` y el `backend/Dockerfile` versionado (sin modificaciones locales),
y pega la salida cruda completa en `docs/evidence/E0-HIST-004.md` (regla 12 de `AGENTS.md`). Los
agentes citan la evidencia; no la completan, estiman ni corrigen.

```powershell
# 0. Commit construido y árbol de trabajo (pegar salida literal en docs/evidence/E0-HIST-004.md)
git rev-parse HEAD
git status --porcelain

# 1. Construir la imagen runtime endurecida desde el Dockerfile versionado
docker build --no-cache --target runtime -t app-house-backend:runtime-hardened ./backend

# 2. Metadatos de la imagen runtime endurecida
docker image inspect app-house-backend:runtime-hardened --format "{{.Id}} {{.Size}}"

# 3. Escaneo OSV (criterio duro ADR-004: cero críticas y cero altas)
osv-scanner --version
osv-scanner scan image app-house-backend:runtime-hardened
```

Criterios de validez de la evidencia:

1. **Trazabilidad del commit (CA2)**: `docs/evidence/E0-HIST-004.md` incluye la salida de
   `git rev-parse HEAD` y de `git status --porcelain` (árbol limpio en la captura) y el commit declarado
   coincide con el commit revisado por Validation/Security. Si entre la evidencia y el commit revisado
   solo hay commits de documentación/evidencia, Validation y Security comprueban que
   `git diff --stat <commit-declarado>..HEAD -- backend/Dockerfile backend/.dockerignore` está **vacío**;
   si no lo está, la evidencia no es válida para los artefactos revisados y debe repetirse.
2. **Sin advertencias de sintaxis (CA2)**: la salida del paso 1 no contiene ninguna advertencia
   `FromAsCasing` (ni otras advertencias de sintaxis del `Dockerfile`). El `backend/Dockerfile`
   versionado declara `AS build` y `AS runtime` en mayúsculas; la construcción debe usar ese fichero y
   no una copia o revisión intermedia. Si aparece `FromAsCasing`, se descarta la evidencia y se repite
   sobre el commit declarado.
3. **Criterio OSV de imagen (CA3)**: `osv-scanner scan image app-house-backend:runtime-hardened`
   devuelve `No issues found` (cero vulnerabilidades críticas y cero altas, criterio duro de ADR-004).
   Las medias y bajas se registran con severidad y acción planificada, sin rebajar el criterio. Si
   aparece una crítica o una alta, **no se relaja el criterio**: se registra el hallazgo, se detiene el
   Loop y se vuelve a Architecture (el fallback de ADR-004 afectaría a `Dockerfile`/imágenes, excluidos
   de HIST-004).
4. **Evidencia íntegra**: la salida se pega sin editar, con encabezado de fecha y comando; el fichero se
   versiona en la rama antes de invocar Validation. No se sustituye por estimaciones ni por resultados
   de HIST-002.

Registro de la evidencia:

| Comprobación | Destino | Quién |
|---|---|---|
| `git rev-parse HEAD`, `git status --porcelain` | `docs/evidence/E0-HIST-004.md`; sección de entorno/commit de VALIDATION-004, SECURITY-004 y DEPLOYMENT-004 | Persona; los Harness la citan |
| Salida del build `docker build --no-cache --target runtime` sin `FromAsCasing` | `docs/evidence/E0-HIST-004.md`; CA2 de VALIDATION-004 y SECURITY-004 | Persona; Validation/Security la citan |
| `Id` y tamaño de la imagen runtime endurecida | `docs/evidence/E0-HIST-004.md`; trazabilidad de DEPLOYMENT-004 | Persona; DevOps Fase B la cita |
| `osv-scanner --version` y `osv-scanner scan image` → `No issues found` | `docs/evidence/E0-HIST-004.md`; CA3 de VALIDATION-004 y SECURITY-004 | Persona; Security/DevOps la citan |

Si la evidencia no se aporta, Validation, Security y DevOps registran el bloqueo y el Loop no avanza:
no se estima ningún resultado (regla 7 de `AGENTS.md`).

### 3. Actualización del guion E0-bis en la documentación operativa

`docs/operations/despliegue.md` incorpora, en §8 «Reproducibilidad, versiones y digest» (o subsección
inmediata), el **mismo guion PowerShell de la sección 2** con los cuatro criterios de validez y el
destino `docs/evidence/E0-HIST-004.md`. Además, Documentation actualiza:

- §10 «Límites conocidos y resolución de problemas»: la fila del contexto de build menciona también la
  exclusión de `.env`/`*.env`; las observaciones SEC-003 y VAL-006/SEC-002 se sustituyen por su
  estado tras los informes de este Loop, sin borrar el histórico.
- §8 y §11 «Trazabilidad»: referencias a DESIGN-004, ADR-006, `docs/evidence/E0-HIST-004.md` y los
  informes de HIST-004.
- «Historial»: nueva fila con la fecha real de la actualización documental y su origen.

La actualización es una sincronización documental: no altera decisiones, umbrales ni criterios
aprobados. El guion de la guía debe coincidir literalmente con el de la sección 2; si Documentation
detecta una divergencia que obligue a cambiar el criterio de evidencia, lo escala a Re-validación
(`governance.md`) en lugar de modificarlo por su cuenta.

### 4. Orden de Harness y ADR-006

Orden estándar del Loop Feature (`docs/framework/loops/feature.md`): Architecture → Development
Backend → Development Frontend → Validation → Security → Documentation → **DevOps** → Review.

HIST-004 no cambia código de aplicación (no aplica Development Backend/Frontend) y su único artefacto
operativo es `backend/.dockerignore`, que por el precedente del proyecto (ADR-002) autoriza DevOps.
Con el orden literal, Validation y Security tendrían que revisar un `.dockerignore` que aún no existe y
DevOps no podría cumplir su Entry Criteria («Validation Report y Security Report sin bloqueos»). Se
aplica el patrón de **DevOps en dos fases**, formalizado para esta historia en **ADR-006**:

```text
Architecture (Completo) → Aprobación de diseño (persona responsable)
→ DevOps Fase A     (autoriza y versiona backend/.dockerignore + abre la PR; no emite informe)
→ E0-bis (persona, Windows): guion de la sección 2 → docs/evidence/E0-HIST-004.md  [evidencia, no Harness]
→ Validation        (CA1-CA3, regresión mvn verify sin Docker, commit y alcance; VALIDATION-004)
→ Security          (revisión de .dockerignore, evidencia OSV de imagen, secretos; SECURITY-004)
→ Documentation     (actualiza docs/operations/despliegue.md y sincroniza DESIGN-004/ADR-006)
→ DevOps Fase B     (verifica y emite DEPLOYMENT-004 citando E0-HIST-004)
→ Review            (preparación de REVIEW-004 + decisión final de la persona responsable)
```

Motivos:

- **Development Backend/Frontend se omiten** porque el alcance excluye `backend/src`, `backend/pom.xml`,
  tests y `frontend/` (solo contiene `.gitkeep`).
- **DevOps Fase A** es preparación (autoría y PR), no verificación: no consume el Entry Criteria de
  DevOps ni emite DEPLOYMENT-004. **DevOps Fase B** es la ejecución formal del Harness y solo puede
  emitir el informe después de VALIDATION-004 y SECURITY-004 sin bloqueos.
- **Documentation** permanece en su posición estándar (después de Security); su actualización de la
  guía no se adelanta. La evidencia E0-bis la ejecuta la persona usando el guion aprobado en este
  DESIGN; Documentation lo transcribe después a la guía.
- **Validation** no necesita Docker: verifica por lectura `backend/.dockerignore`, la evidencia aportada
  y ejecuta `mvn -B clean verify` sin Docker para confirmar que no hay regresión. **Security** verifica
  por lectura la evidencia y el alcance. **DevOps Fase B** cita la evidencia para reproducibilidad y
  observabilidad.

### 5. Verificación OSV

El diseño **no fija ni cambia versiones de plataforma ni dependencias**: Java 21, Spring Boot 4.2.0,
springdoc 3.3.0, ArchUnit 1.5.1, JaCoCo 0.8.16, Maven del build y las versiones de las imágenes fijadas
en `backend/Dockerfile` permanecen intactas (HIST-002/ADR-004, HIST-003). Por tanto no hay artefacto
Maven nuevo que consultar en la API de OSV. Las versiones vigentes ya fueron verificadas en SECURITY-003
(`mvn -B dependency:tree` + `querybatch`: 101 artefactos, 0 avisos; consulta de control
`org.apache.logging.log4j:log4j-core 2.14.1` con 8 avisos) y no cambian.

La API de OSV no evalúa imágenes de contenedor; la imagen runtime endurecida se verifica con
`osv-scanner scan image` en E0-bis (CA3) y su resultado lo valoran Security y DevOps conforme a
ADR-004.

Consulta de control en esta sesión (2026-12-15): se intentó ejecutar en el shell del agente la consulta
`org.apache.logging.log4j:log4j-core` `2.14.1` contra `https://api.osv.dev/v1/query` (ecosistema
Maven); el shell rechazó `curl`, `wget` y `python3` con `Permission denied: shell`, por lo que no se ha
podido registrar la respuesta de control. No se inventa ninguna salida. Se registra en **RSK-045**:
como el diseño no cambia versiones no existe consulta objetivo bloqueante; si durante la
implementación se fijara o cambiara alguna versión, la aprobación quedaría condicionada a ejecutar la
consulta de control y la consulta objetivo antes de continuar. Security re-ejecuta OSV si detecta
cualquier cambio de versiones.

## Componentes afectados

| Componente | Impacto |
|------------|----------|
| `backend/.dockerignore` | Añade las reglas `.env` y `*.env` (defensa en profundidad del contexto de build) |
| `docs/operations/despliegue.md` | Incorpora el guion E0-bis estandarizado, actualiza límites conocidos, trazabilidad e historial |
| `docs/evidence/E0-HIST-004.md` | **Nuevo**, aportado por la persona: salida cruda de E0-bis con `git rev-parse HEAD`, build sin `FromAsCasing` y `osv-scanner scan image` → `No issues found` |
| `docs/design/DESIGN-004.md`, `docs/adr/ADR-006.md` | Artefactos de este Harness |
| `docs/reports/VALIDATION-004.md`, `SECURITY-004.md`, `DEPLOYMENT-004.md`, `REVIEW-004.md` | Informes de los Harness del Loop |
| `backend/src/**`, `backend/pom.xml`, `frontend/**` | **Sin cambios** (alcance excluido) |
| `backend/Dockerfile`, `backend/.dockerignore` (otras reglas), `docker-compose.yml`, `.env.example`, `.gitattributes`, `.gitignore` | Solo cambia el `.dockerignore` en las dos reglas indicadas; el resto **sin cambios** |
| Imagen Docker / contenedor en ejecución | Sin cambio de contenido ni de comportamiento; la imagen runtime endurecida se reconstruye únicamente para la evidencia E0-bis |

## APIs afectadas

| API | Cambio |
|------|---------|
| Ninguna | Sin cambios en endpoints, contrato OpenAPI, health checks ni configuración de red. La aplicación y su contrato (`docs/api/openapi.json`) quedan intactos |

## Modelo de datos

Sin cambios. No hay persistencia, entidades ni migraciones en el alcance.

## Condiciones de escalado (Bugfix y Refactor)

| Condición | ¿Se cumple? |
|-----------|-------------|
| Modifica contratos de API públicos | **No** — no se toca código, rutas ni contrato OpenAPI |
| Cambia el modelo de datos | **No** — sin persistencia |
| Afecta a seguridad | **Sí** — endurece el contexto de build excluyendo ficheros de entorno y mantiene la verificación OSV de la imagen runtime endurecida (Política de Seguridad de `governance.md`) |
| Afecta a más de un módulo o altera sus límites | **No** — cambia configuración de build del backend (`.dockerignore`) y documentación operativa; sin cambios de módulos ni de límites |
| Requiere una decisión que merezca un ADR | **Sí** — ADR-006: desviación del orden estándar del Loop con DevOps en dos fases para una historia sin Development |

Conclusión: modo **Completo** (ya exigido por el Loop Feature; las condiciones lo confirmarían si el
Loop fuera Bugfix o Refactor).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|----|----------|----------|----------|
| RSK-040 | La evidencia E0-bis no se aporta (no hay Docker en el entorno de agentes) y CA2/CA3 quedan sin verificar | Media | Guion Windows fijo de la sección 2 y destino `docs/evidence/E0-HIST-004.md` antes de Validation; si no se aporta, Validation/Security/DevOps registran bloqueo y no emiten informe. No se estima ni completa la evidencia |
| RSK-041 | La evidencia E0-bis se ejecuta sobre un commit o árbol distinto del revisado (deriva de artefactos) | Media | El guion registra `git rev-parse HEAD` y `git status --porcelain`; Validation/Security comprueban la coincidencia del commit declarado con el revisado y que `git diff --stat <commit>..HEAD -- backend/Dockerfile backend/.dockerignore` esté vacío. Si no lo está, se repite la evidencia |
| RSK-042 | La salida del build muestra `FromAsCasing` u otra advertencia de sintaxis por usar un `Dockerfile` no versionado o una revisión intermedia | Baja | Construir solo con `./backend/Dockerfile` en el commit declarado; el `Dockerfile` versionado usa `AS build` y `AS runtime` en mayúsculas (líneas 9 y 23); Validation/Security revisan que `FromAsCasing` no aparezca en la evidencia y, si aparece, se descarta y repite |
| RSK-043 | Las reglas `.env`/`*.env` excluyen en el futuro un fichero legítimo necesario en el contexto de build, o no cubren un `.env` anidado (`*.env` es relativo a la raíz del contexto) | Baja | Hoy no existe ningún fichero `*.env` en `backend/` y el contexto es `./backend`; E0-bis debe completar el build. Si en el futuro se requiere excluir a cualquier profundidad (`**/*.env`) o admitir una excepción, se decide en una historia nueva con revisión; no se amplía el alcance de HIST-004 |
| RSK-044 | `osv-scanner scan image` sobre la imagen runtime endurecida devuelve críticas o altas y CA3 no se cumple; el alcance excluye cambiar imágenes o `Dockerfile` | Media | E0-bis es puerta previa a Validation/Security; no se relaja el criterio de ADR-004. Si aparece una crítica o una alta, se registra el hallazgo, se detiene el Loop y se vuelve a Architecture para decidir el fallback en una historia con alcance de `Dockerfile`/imágenes |
| RSK-045 | La consulta OSV a la API no se pudo ejecutar en la sesión de Architecture (el shell rechazó `curl`/`wget`/`python3` con `Permission denied: shell`) y no hay consulta de control registrada | Baja | El diseño no fija ni cambia versiones de plataforma, dependencias ni imágenes; las versiones vigentes están cubiertas por SECURITY-003 (control positivo con 8 avisos, 101 artefactos sin avisos) y la imagen por E0-bis (`osv-scanner scan image`). Security re-ejecuta OSV si detecta cualquier cambio de versiones; si el diseño se modificara para fijar o cambiar una versión, la aprobación quedaría condicionada a control + consulta objetivo |
| RSK-046 | Aplicar el orden literal del Loop a una historia sin Development hace que Validation/Security revisen antes de que exista el cambio en `.dockerignore` | Baja | ADR-006 aprueba DevOps en dos fases: Fase A versiona `.dockerignore` y abre la PR; Fase B verifica y emite DEPLOYMENT-004 tras Validation/Security. El plan y la tabla de Harness lo declaran explícitamente |
| RSK-047 | Documentation actualiza `docs/operations/despliegue.md` después de la aprobación y podría divergir del guion aprobado o cambiar una decisión | Baja | Documentation transcribe literalmente el guion y los criterios de la sección 2 sin alterar decisiones; si detecta una divergencia, escala a Re-validación (`governance.md`). Review verifica la coherencia final |
| RSK-048 | El cierre de Review exige su propia excepción de independencia de firma (equipo unipersonal) y puede retrasar el cierre | Baja | Review redacta la excepción con controles compensatorios análogos a EXC-004/EXC-005/EXC-006; la persona responsable la aprueba o rechaza. Se planifica en la tarea 8 |
| RSK-049 | No hay Development que abra la Pull Request y la evidencia/documentación podrían quedar sin PR vinculada | Baja | DevOps Fase A abre la PR al versionar `.dockerignore` (Git Standard, salvado por ADR-006); cada Harness actualiza los metadatos y los artefactos referencian la PR cuando exista |
| RSK-050 | Review no aprueba la excepción de las métricas de operación E1 (DEP-001 a DEP-003, Media) y el Loop no puede cerrarse sin ampliar el alcance con `docs/evidence/E1-HIST-004.md` | Media | La persona responsable ha decidido mantener la exclusión aprobada de mediciones E1 (sección «Alcance > Excluido»); la excepción se aprueba en Review conforme a «Gestión de Excepciones» de `governance.md` y las mediciones quedan planificadas en HIST-005. Si Review la rechaza, el Loop retorna a Architecture para iterar el alcance y re-ejecutar los Harness afectados |

Los riesgos se numeran a continuación del último ID global en uso (RSK-039, en REVIEW-003) para no
colisionar entre artefactos.

## Plan de implementación

| # | Tarea | Interviene |
|---|-------|------------|
| 1 | **DevOps Fase A (autoría):** añadir las reglas `.env` y `*.env` a `backend/.dockerignore` con comentario breve, sin tocar las demás reglas ni el EOL LF; abrir la Pull Request `feature/hist-004-dockerignore-e0-bis` → `master` vinculada a HIST-004, DESIGN-004 y ADR-006. No emitir informe ni declarar gates | DevOps Fase A (ADR-006) |
| 2 | **Aportar `docs/evidence/E0-HIST-004.md`**: ejecutar en Windows el guion de la sección 2 sobre el commit de la rama que contiene el `.dockerignore` y el `Dockerfile` versionado; pegar la salida cruda (`git rev-parse HEAD`, `git status --porcelain`, build sin `FromAsCasing`, `docker image inspect`, `osv-scanner scan image` → `No issues found`). Versionar la evidencia sin editarla | Persona (Windows) |
| 3 | Verificar CA1-CA3 por lectura y evidencia: reglas `.env`/`*.env` en `backend/.dockerignore`, commit declarado frente al revisado (`git diff --stat <commit>..HEAD -- backend/Dockerfile backend/.dockerignore` vacío), ausencia de `FromAsCasing` y `No issues found`; ejecutar `mvn -B clean verify` (sin Docker) para regresión y confirmar que `backend/src`, `backend/pom.xml` y `frontend/` no cambian. Emitir VALIDATION-004 | Validation |
| 4 | Revisar `.dockerignore` como defensa en profundidad, comprobar ausencia de secretos y de regresiones de contexto, verificar la evidencia OSV de la imagen runtime endurecida con el criterio duro de ADR-004 y el alcance del diff. Emitir SECURITY-004 | Security |
| 5 | Actualizar `docs/operations/despliegue.md`: guion E0-bis estandarizado idéntico a la sección 2, mención de las reglas `.env`/`*.env`, actualización de §10 y de la trazabilidad/historial con DESIGN-004, ADR-006, E0-HIST-004, VALIDATION-004 y SECURITY-004. Sincronizar DESIGN-004 y ADR-006 con lo implementado sin alterar decisiones | Documentation |
| 6 | **DevOps Fase B (verificación):** revisar reproducibilidad, observabilidad, configuración y seguridad de la configuración; comprobar que `backend/Dockerfile`, `docker-compose.yml`, `.env.example` y puertos no cambian; citar `docs/evidence/E0-HIST-004.md` y emitir DEPLOYMENT-004 | DevOps Fase B (ADR-006) |
| 7 | Auditoría integral (alcance, trazabilidad HIST-004 → DESIGN-004 → ADR-006 → informes, evidencia E0-HIST-004 y coherencia documental) y preparación de REVIEW-004 con recomendación; **sin decisión final** | Review |
| 8 | Emitir la decisión final de REVIEW-004 y, si procede, aprobar la excepción de independencia de firma propia de HIST-004 (RSK-048) | Persona responsable |

Dependencias del plan: 1 precede a 2; 2 es bloqueante para 3; 3 precede a 4; 4 precede a 5 y 6; 5
precede a 6 (orden estándar Documentation → DevOps Fase B); 6 precede a 7; 7 precede a 8. La evidencia
E0-HIST-004 se versiona en la rama antes de invocar Validation (reglas 11-12 de `AGENTS.md`).

Retornos: si E0-bis devuelve críticas o altas (RSK-044), el Loop se detiene y vuelve a Architecture por
ser una decisión de alcance/imagen; si Validation o Security detectan un defecto en `.dockerignore` o
en la guía, vuelve al Harness responsable (DevOps Fase A o Documentation). Máximo 3 iteraciones por
Harness.

## Harness aplicables

| Harness | Aplica | Motivo si se omite |
|---------|--------|--------------------|
| Development Backend | No | No se modifica código de aplicación, `pom.xml`, tests ni configuración de la aplicación; `backend/.dockerignore` es un artefacto de despliegue que autoriza DevOps Fase A (ADR-002/ADR-006) |
| Development Frontend | No | `frontend/` solo contiene `.gitkeep`; no hay código Angular en el alcance |
| Validation | **Sí** | Obligatorio en Feature: verifica CA1-CA3, la evidencia E0-HIST-004, la coincidencia del commit y la regresión `mvn -B clean verify` sin Docker. Emite VALIDATION-004 |
| Security | **Sí** | Obligatorio en Feature: revisa `.dockerignore` como defensa en profundidad, evidencia OSV de la imagen runtime endurecida (criterio duro ADR-004), secretos y alcance. Emite SECURITY-004 |
| Documentation | **Sí** | Obligatorio en Feature: actualiza la guía operativa con el guion E0-bis estandarizado y sincroniza DESIGN-004/ADR-006 sin alterar decisiones |
| DevOps | **Sí** | Obligatorio en Feature porque el cambio modifica un artefacto de Docker (`.dockerignore`): Fase A autoriza y abre la PR; Fase B verifica y emite DEPLOYMENT-004 tras Validation/Security (ADR-006). No modifica `Dockerfile` ni Compose |
| Review | **Sí** | Auditoría integral y decisión final de una persona responsable (con excepción de independencia de firma propia, RSK-048) |

## Trazabilidad de criterios de aceptación

| CA | Criterio de HIST-004 | Elemento del diseño que lo satisface | Evidencia |
|---|---|---|---|
| 1 | `backend/.dockerignore` incluye reglas explícitas para excluir `.env` y `*.env` | Sección 1: reglas `.env` y `*.env` al final de `backend/.dockerignore`; tarea 1 | `backend/.dockerignore`; verificación de lectura en VALIDATION-004 y SECURITY-004 |
| 2 | La evidencia E0-bis declara `git rev-parse HEAD` coincidente con el commit revisado y se ejecuta sin advertencias de sintaxis (`FromAsCasing`) | Sección 2: guion con `git rev-parse HEAD`/`git status --porcelain` y build desde el `Dockerfile` versionado (`AS` en mayúsculas); sección 3: guion en la guía; criterios 1 y 2 de validez | `docs/evidence/E0-HIST-004.md` (aportada por la persona); comprobación de commit/diff en VALIDATION-004 y SECURITY-004; revisión de `FromAsCasing` en ambos |
| 3 | `osv-scanner scan image` sobre la imagen runtime endurecida mantiene 0 críticas y 0 altas (`No issues found`) | Sección 2: paso 3 del guion; criterio 3 de validez; criterio duro de ADR-004 sin cambios | `docs/evidence/E0-HIST-004.md` (salida cruda de `osv-scanner scan image app-house-backend:runtime-hardened`); VALIDATION-004, SECURITY-004 y DEPLOYMENT-004 la citan |

## Control de iteraciones

| Iteración | Fecha | Disparador | Cambios principales | Resultado |
|---|---|---|---|---|
| 1 | 2026-12-15 | Diseño inicial de HIST-004 en modo Completo | Reglas `.env`/`*.env` en `.dockerignore`; guion E0-bis estandarizado con `git rev-parse HEAD`, build desde el `Dockerfile` versionado sin `FromAsCasing` y `osv-scanner scan image`; orden de Harness con DevOps en dos fases (ADR-006); riesgos RSK-040 a RSK-049 | Aprobado por Luis Miguel — Product Owner (2026-12-15) |
| 2 | 2026-12-16 | Retorno de DevOps Fase B (DEPLOYMENT-004 iteración 2, Rechazado por DEP-001 a DEP-003 Media sin `E1-HIST-004.md`) | Adenda de alcance: se mantiene la exclusión aprobada de mediciones E1 (diferidas a HIST-005); no se incorpora `docs/evidence/E1-HIST-004.md`; RSK-050; DEP-007 vuelve a Documentation; sin cambios en decisiones, criterios, plan ni alcance | Aprobado por Luis Miguel — Product Owner (2026-12-16) |

## Aprobación

| Responsable | Fecha | Resultado |
|-------------|--------|------------|
| Luis Miguel — Product Owner | 2026-12-15 | **Aprobado** (iteración 1): alcance (reglas `.env`/`*.env` en `backend/.dockerignore`, guion E0-bis estandarizado con `git rev-parse HEAD` y build desde el `Dockerfile` versionado sin `FromAsCasing`, evidencia en `docs/evidence/E0-HIST-004.md` con `osv-scanner scan image` → `No issues found`), plan de Harness con DevOps en dos fases (ADR-006) y exclusión de cambios en código, `pom.xml`, `Dockerfile`, imágenes, Compose, puertos y frontend. Se acepta la limitación de la sesión para la consulta OSV (RSK-045) porque el diseño no fija ni cambia versiones; la imagen se verifica por E0-bis |
| Luis Miguel — Product Owner | 2026-12-16 | **Aprobado** (iteración 2): se mantiene el alcance de la iteración 1 y la exclusión aprobada de las mediciones E1 (diferidas a HIST-005); no se incorpora `docs/evidence/E1-HIST-004.md`; DEP-001 a DEP-003 quedan como excepción propuesta para aprobar en Review |

## Sincronización de la Pull Request (2026-12-16)

La rama `feature/hist-004-dockerignore-e0-bis` se publicó y la **PR #8** se abrió el 2026-12-16:
https://github.com/LuisMiguel/app-house/pull/8 (`feature/hist-004-dockerignore-e0-bis` → `master`).
Se actualiza el metadato «Pull Request» de DESIGN-004 y ADR-006, que figuraba como pendiente.

| Fichero | Cambio |
|---|---|
| `DESIGN-004` | Metadato «Pull Request»: «Pendiente» → **#8** (URL, rama y destino) |
| `ADR-006` | Metadato «Pull Request»: «Pendiente» → **#8** (URL, rama y destino) |

**Evaluación de Architecture: cambio no sustantivo.** No se modifica ninguna decisión, criterio de
aceptación, riesgo, tarea del plan ni criterio de verificación: solo se sustituye un metadato por el
valor que ya existe. No se abre una nueva iteración del diseño.

| Responsable | Fecha | Resultado |
|---|---|---|
| Luis Miguel — Product Owner | 2026-12-16 | **Convalidada** la sincronización: cambio no sustantivo, no reabre ninguna decisión aprobada |

## Sincronización de Documentation (2026-12-16)

Documentation ha sincronizado este diseño y ADR-006 con lo implementado **sin alterar ninguna decisión
aprobada** (Re-validación de `governance.md`). No se abre iteración nueva: no cambia ninguna decisión,
criterio de aceptación, riesgo, tarea del plan ni criterio de verificación.

| Comprobación | Evidencia (solo lectura) | Resultado |
|---|---|---|
| CA1 — reglas del contexto de build | `backend/.dockerignore:12-14` | Comentario y reglas `.env` y `*.env`; conserva las 10 reglas previas (líneas 1-10) y LF. Coincide con la sección 1 |
| CA2 — commit y sintaxis de E0-bis | `docs/evidence/E0-HIST-004.md` (`git rev-parse HEAD` = `6f85ba7c262f9ad312d182a45877e443410ce22a`); `git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore` vacío; `grep -ic FromAsCasing` = 0; `backend/Dockerfile` con `AS build` (línea 9) y `AS runtime` (línea 23) | Coincide con la sección 2 y los criterios 1-2 de validez. Confirmado por VALIDATION-004 y SECURITY-004 |
| CA3 — OSV de la imagen runtime endurecida | E0-HIST-004: `osv-scanner 2.7.1`, `scan image app-house-backend:runtime-hardened` → `No issues found`; Id `sha256:3faae240…c56ab172`, tamaño `358923777` bytes | Criterio duro de ADR-004 sin cambios; confirmado por VALIDATION-004, SECURITY-004 y DEPLOYMENT-004 |
| Guion E0-bis en la guía operativa | `docs/operations/despliegue.md` §8.1 | Guion PowerShell transcrito literalmente de la sección 2, con los cuatro criterios de validez y el destino `docs/evidence/E0-HIST-004.md`; §8, §9, §10 y §11 actualizados e historial con fecha 2026-12-16 |
| Alcance sin cambios | `git diff --stat master..HEAD -- backend/src backend/pom.xml backend/Dockerfile docker-compose.yml .env.example .gitattributes .gitignore frontend` | Vacío: no hay cambios en código de aplicación, `pom.xml`, `Dockerfile`, Compose, `.env.example`, atributos ni frontend |
| Contrato de API | `git diff --stat master..HEAD -- backend/src docs/api` (vacío); `md5sum docs/api/openapi.json` = `c3196aa02e11cd2d91beefed626a049e` | La API no cambió: no se regenera el contrato (sección «APIs afectadas»). README no requiere actualización: no hay cambio de API ni de comportamiento |
| Diagramas | `find` de `*.puml`, `*.mmd`, `*.drawio`, `*.svg` y `*.png` en el repositorio | No existen diagramas: no hay ninguno que actualizar |
| Informes del Loop | VALIDATION-004 (it. 1, Aprobado), SECURITY-004 (it. 1, Aprobado), DEPLOYMENT-004 (it. 1, Aprobado) | Sin hallazgos Críticos ni Altos. DEP-004 (Media, guía sin sincronizar) queda cerrado por esta actualización; VAL-002, VAL-003, DEP-005, DEP-006 y SEC-001 siguen abiertos y no son de Documentation |

### Desviaciones registradas (no alteran decisiones)

| Desviación | Origen | Registro |
|---|---|---|
| La evidencia E0-HIST-004 no incluye encabezado de fecha explícito y arrastra ruido de formato (CRLF, espacios finales, aviso `NativeCommandError` de PowerShell); el árbol de la captura registra el propio fichero como `??` | VALIDATION-004 (VAL-002, VAL-003) y DEPLOYMENT-004 (DEP-006) | No afecta a CA2/CA3 ni al criterio de validez; se documenta como observación abierta en la guía (§8.1). No se modifica la evidencia: es de la persona (regla 12) |
| Existe un cambio no versionado en `docs/evidence/E0-HIST-004.md` (añade un encabezado de título) | DEPLOYMENT-004 (DEP-005); observado también por Security | Documentation no toca la evidencia ni `docs/reports/`; queda para la persona commitearlo o descartarlo antes de Review |
| DevOps Fase B (DEPLOYMENT-004, commit `9a97fed`) se ejecutó **antes** de Documentation, mientras ADR-006 y la sección 4 sitúan Documentation antes de la Fase B | Orden real de commits de la rama | Es una desviación de **orden de ejecución**, no de decisión: ADR-006 y el plan no se modifican. DEPLOYMENT-004 ya registró la guía como pendiente (DEP-004) y no evaluó su contenido; Review debe valorarlo. No procede Re-validación por este acto de sincronización |
| El `README` del backend no se actualiza | Sin cambio de API, comportamiento ni configuración de la aplicación | Se declara «no aplica» conforme a la Política de Documentación (`governance.md`): no hay funcionalidad nueva ni contrato modificado |

Pendiente fuera de Documentation: la preparación y decisión final de REVIEW-004 y la limpieza del cambio
no versionado de la evidencia (DEP-005). Esta sección es informativa y no reabre ninguna decisión
aprobada.

| Responsable | Fecha | Resultado |
|---|---|---|
| Luis Miguel — Product Owner | 2026-12-16 | **Convalidada** la sincronización de Documentation: cambio no sustantivo, no reabre ninguna decisión aprobada |

## Adenda de retorno de DevOps Fase B (2026-12-16) — iteración 2

Esta adenda atiende el retorno de **DevOps Fase B (iteración 2)** registrado en
`docs/reports/DEPLOYMENT-004.md` (commit `7810517`). **No cambia las decisiones, los criterios de
aceptación, el plan ni el alcance aprobados en la iteración 1**; confirma ese alcance y registra la
decisión de la persona responsable sobre la evidencia E1.

### Motivo del retorno

- `DEPLOYMENT-004` iteración 2 emite **Rechazado** porque no existe `docs/evidence/E1-HIST-004.md` y,
  por tanto, las métricas de operación quedan «no medido»: **DEP-001** (tiempo de build, Media),
  **DEP-002** (tiempo de despliegue, Media) y **DEP-003** (versiones del motor Docker/Compose y consumo
  de CPU/memoria, Media). Los tres quedan en estado **excepción propuesta**.
- El **Quality Gate material de DevOps** se cumple (sin secretos, health check de readiness,
  estrategia de recuperación y entorno reproducible); DEP-004 y DEP-005 están cerrados.
- Los criterios de aceptación de HIST-004 (CA1-CA3) no exigen mediciones E1: se satisfacen con
  `backend/.dockerignore` y con `docs/evidence/E0-HIST-004.md` (commit, build sin `FromAsCasing`,
  `osv-scanner scan image` → `No issues found`).
- La iteración 1 de este diseño ya excluye expresamente «Nuevas mediciones E1 de build, despliegue,
  tamaño final, consumo de recursos o versiones del motor Docker (HIST-005)» (sección «Alcance >
  Excluido»), y `docs/backlog/HIST-005.md` recoge la completitud de evidencias E1 y observabilidad.

### Decisión de alcance (persona responsable, 2026-12-16)

Se **mantiene la exclusión aprobada de las mediciones E1** en HIST-004: no se incorpora
`docs/evidence/E1-HIST-004.md` al alcance ni se modifica el plan. **DEP-001 a DEP-003** permanecen como
excepción propuesta para su aprobación en Review conforme a «Gestión de Excepciones» de
`governance.md`, con la acción planificada de medirlas en HIST-005. Architecture no concede la
excepción: corresponde a la persona responsable en Review. Si Review no la aprueba, el Loop retorna a
Architecture para ampliar el alcance con E1 y re-ejecutar los Harness afectados (RSK-050).

Estado de los hallazgos tras el retorno:

| Hallazgo | Severidad | Estado y responsable |
|---|---|---|
| DEP-001, DEP-002, DEP-003 | Media | Excepción propuesta, pendiente de aprobación en Review (mediciones diferidas a HIST-005); no cambia el alcance |
| DEP-004 | Media | Cerrado por Documentation (`docs/operations/despliegue.md` §8.1, §8, §10, §11 e historial) |
| DEP-005 | Baja | Cerrado: `docs/evidence/E0-HIST-004.md` normalizado y commiteado en `0bfdb8f`; árbol limpio |
| DEP-006 | Baja | Abierto; forma de la evidencia E0 (VAL-002/VAL-003); no bloqueante |
| DEP-007 | Baja | Abierto; `docs/operations/despliegue.md:415-419` sigue declarando DEP-005/DEP-006 «Abiertos» y pide commitear el cambio ya commiteado. Corresponde a **Documentation** |

### Siguientes pasos

1. **Documentation**: corregir DEP-007 en `docs/operations/despliegue.md` (estado de DEP-005 cerrado),
   sin tocar decisiones.
2. **DevOps Fase B**: valorar la iteración 3 (máximo 3) a la luz de la guía ya corregida y de la
   excepción propuesta, o dejar constancia de su posición para Review.
3. **Review**: preparar `REVIEW-004` con los hallazgos abiertos y evaluar la excepción de DEP-001 a
   DEP-003; la persona responsable emite la decisión final y aprueba, si procede, la excepción (y la de
   independencia de firma, RSK-048).

Evaluación de Re-validación: esta adenda no cambia ninguna decisión aprobada y mantiene el alcance de
la iteración 1, por lo que no invalida las aprobaciones de Validation, Security y Documentation ni
reabre las comprobaciones de DevOps. Artefactos evaluados sin cambios desde el commit medido en E0:
`git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/pom.xml backend/src frontend` sin salida (vacío).
