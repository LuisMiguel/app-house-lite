# REVIEW-008

<!-- Preparado por el Harness Review. La "Decisión final" la rellena una persona responsable
     distinta de quien generó el cambio (Governance, Aprobación). -->

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | REVIEW-008 |
| Loop | Feature (`docs/backlog/HIST-008.md`; DESIGN-008 en modo Completo, ADR-009) |
| Elemento de origen | HIST-008 — Actualización del BOM padre de Spring Boot (`docs/backlog/HIST-008.md`). Origen: SEC-002 (Baja) de `SECURITY-006`/`SECURITY-007` y `REVIEW-006` |
| Pull Request | #12 — https://github.com/LuisMiguel/app-house/pull/12 (`feature/hist-008-spring-boot-bom-update` → `master`, `OPEN`, `MERGEABLE`/`CLEAN`, `headRefOid` `bc6c9cf` = HEAD local y publicado) |
| Iteraciones del Loop (por Harness) | Architecture 1/3 (DESIGN-008 iteración 1 aprobada el 2026-12-17; ADR-009 aprobado); Development Backend 1/3 (`3e4ab1e`, sin retrabajo); Development Frontend 0 (omitido por alcance: `frontend/` solo contiene `.gitkeep`); Validation 1/3 (VALIDATION-008, iteración 1); Security 1/3 (SECURITY-008, iteración 1); Documentation 1 (sin informe propio, constancia en `docs/operations/despliegue.md`, DESIGN-008 y PR #12); DevOps 1/3 (DEPLOYMENT-008, iteración 1); Review 1/3 (este informe) |
| Fecha | 2026-12-18 |

## Artefactos revisados

| Artefacto | Referencia | Estado |
|-----------|------------|--------|
| DESIGN | DESIGN-008 (iteración 1, aprobada el 2026-12-17; adenda `VAL-001` y sincronizaciones «Versión determinada»/documental del 2026-12-18, declaradas no sustantivas) | Aprobado |
| ADR | ADR-009 — Política de actualización del padre Spring Boot dentro de la línea 4.2.x (aprobado el 2026-12-17; sincronizaciones no sustantivas) | Aprobado |
| VALIDATION | VALIDATION-008 (iteración 1, sobre `c0a3565`; Aprobado; VAL-001 y VAL-002 abiertos) | Aprobado |
| SECURITY | SECURITY-008 (iteración 1, sobre `4ec825d`; Aprobado; SEC-002 cerrado; SEC-001 y SEC-003 abiertos) | Aprobado |
| DEPLOYMENT | DEPLOYMENT-008 (iteración 1, fase única, sobre `12ecd8a`; Aprobado; DEP-001 y DEP-002 en «excepción propuesta») | Aprobado |
| Documentación | `backend/README.md` (fila de Historial, CA de documentación) y `docs/operations/despliegue.md` sincronizada (iteración 8: metadatos, §1, §3, §10, §11 e Historial); `docs/design/DESIGN-008.md` y `docs/adr/ADR-009.md` sincronizados sin cambio de decisiones; sin informe propio según el plan (tarea 12) | Actualizada |

## Omisiones (Bugfix y Refactor)

| Harness | Ejecutado | Motivo si se omitió (el cambio no afecta a...) |
|---------|-----------|-----------------------------------------------|
| Documentation | Sí | N/A — Loop Feature; ejecutado (constancia en `docs/operations/despliegue.md`, DESIGN-008 y PR #12; sin informe propio según el plan) |
| DevOps | Sí | N/A — Loop Feature; ejecutado en fase única (DEPLOYMENT-008), obligatorio en Feature |

Otras omisiones del alcance: Development Frontend no aplica (`frontend/` solo contiene `.gitkeep`, indicado en DESIGN-008 §6). No existe `docs/evidence/E1-HIST-008.md` y sí `E0-HIST-008.md`, ambas **opcionales** por diseño (el contenedor no tiene Docker).

## Resumen ejecutivo

HIST-008 actualiza el padre `spring-boot-starter-parent` de `backend/pom.xml` de **4.2.0** a **4.2.1**
(última versión de parche estable de la misma línea 4.2.x, ADR-009), con el objetivo de que el BOM gestione
versiones posteriores de dependencias transitivas y cerrar **SEC-002** (Baja). El cambio funcional es una
línea de `backend/pom.xml:10` (commit `3e4ab1e`), más una fila de Historial en `backend/README.md`, y el
resto es verificación y sincronización documental. No se modifica código de aplicación, pruebas,
configuración, `Dockerfile`, Compose, `.env.example`, `docs/api/openapi.json` ni `frontend/`.

**Entry Criteria cumplido:** existen los informes aplicables al Loop Feature (`VALIDATION-008`,
`SECURITY-008` y `DEPLOYMENT-008`, todos iteración 1 y Aprobados; Documentation ejecutado con constancia
documental) y la Pull Request #12 está `OPEN` (`gh pr view 12`: `MERGEABLE`/`CLEAN`, `headRefOid`
`bc6c9cf` = HEAD local y `origin/feature/hist-008-spring-boot-bom-update`, base `master` `6a517f2`).

Coherencia y trazabilidad (lectura de ficheros y `git`, sin ejecutar herramientas de medición):

- **Sin Re-validación por código, dependencias ni configuración.** `git diff --stat c0a3565..HEAD --
  backend/src backend/pom.xml frontend/src frontend/package.json` (commit validado), `git diff --stat
  4ec825d..HEAD -- …` (commit revisado por Security) y `git diff --stat 12ecd8a..HEAD -- …` (commit
  revisado por DevOps) están **vacíos**. Los commits posteriores son exclusivamente documentales:
  `4e7dda1` (cabecera de E0), `8ead00d` (SECURITY-008), `12ecd8a` (guía de despliegue, DESIGN-008 y
  ADR-009), `dd67e2f` (DEPLOYMENT-008) y `bc6c9cf` (registro de DEPLOYMENT-008 en DESIGN-008).
- **Coherencia diseño–código–documentación.** `backend/pom.xml:10` fija `4.2.1` y el resto del `pom.xml`
  no cambia (`git diff master..HEAD -- backend/pom.xml`: 1 línea); `backend/README.md:152` registra la
  fila de Historial con `4.2.1`, HIST-008, DESIGN-008 y ADR-009; `docs/operations/despliegue.md`
  (metadatos, §1, §3, §10, §11 e Historial, iteración 8) describe el padre `4.2.1` y que la etapa `build`
  de la imagen descarga el padre/BOM de Central (RSK-090) sin cambiar `Dockerfile`/Compose; ADR-009 y
  DESIGN-008 recogen la política aprobada y la versión determinada sin alterar decisiones; `md5` de
  `docs/api/openapi.json` = `c3196aa02e11cd2d91beefed626a049e` (sin cambios, CA6).
- **Diff acotado al alcance aprobado.** `git diff --stat master..HEAD` = 9 ficheros (1673 inserciones,
  22 eliminaciones): `backend/pom.xml`, `backend/README.md`, `docs/adr/ADR-009.md`,
  `docs/design/DESIGN-008.md`, `docs/evidence/E0-HIST-008.md`, `docs/operations/despliegue.md` y los tres
  informes del Loop. Sin ficheros ajenos ni cambios en código, pruebas, Docker, Compose o API.
- **Commits.** 11 commits en `master..HEAD`; los 11 referencian HIST-008 (9 con `(HIST-008)` explícito y
  `4ec825d`/`4e7dda1` mediante el nombre `E0-HIST-008.md`). 10 usan `docs:` y `3e4ab1e` usa `build:`, tipo
  no admitido por Git Standard (**VAL-001**, Baja, heredado). Ningún commit es ajeno al elemento de origen
  ni hay commits en `master`.
- **Pull Request.** Autor `LuisMiguel`; commits firmados por `lld16f <luis-miguel.lopez@getronics.com>`
  (misma persona según los antecedentes de equipo unipersonal de REVIEW-001 a REVIEW-007); **sin revisores
  asignados ni revisiones en GitHub** (`reviewRequests: []`, `reviews: []`, `latestReviews: []`,
  `reviewDecision: ""`); sin checks de CI (`statusCheckRollup: []`). El cuerpo de la PR describe el
  elemento de origen, el diseño, los cambios y la verificación de Development, pero **no incorpora los
  informes** VALIDATION-008, SECURITY-008 ni DEPLOYMENT-008 (**REV-001**, Media).
- **Árbol de trabajo.** Limpio salvo un untracked ajeno a la rama:
  `scripts/generate-e0-hist-008-evidence.ps1` (**REV-002**, Baja; aparece también en la salida cruda de
  E0 como ruta del host que la generó).

No hay hallazgos Críticos ni Altos abiertos, ni falta de informes, ni falta de trazabilidad. Los hallazgos
abiertos son **Medios y Bajos** con acción planificada, y los riesgos pendientes tienen mitigación
verificada o propuesta de excepción. Recomendación: **Aprobado con observaciones**, condicionada a que la
persona responsable apruebe **EXC-014** (independencia de firma, RSK-092), **EXC-015** (tipo de commit
`build:` de `3e4ab1e`, VAL-001) y **EXC-016** (métricas de build/despliegue no medidas, DEP-001/DEP-002), y
convalide la ratificación tardía del gate G1 (VAL-002).

## Hallazgos pendientes

| ID | Informe | Severidad | Estado | Acción planificada |
|----|---------|-----------|--------|--------------------|
| VAL-001 | VALIDATION-008 | Baja | Abierto | **Tipo de commit fuera de la lista permitida por Git Standard:** `3e4ab1e` es `build: bump spring-boot-starter-parent to 4.2.1 (HIST-008)`; `docs/framework/standards/git.md:56-58` solo admite `feat, fix, refactor, docs, test, chore`. El formato `tipo: descripción` y la cita del elemento de origen son correctos y el mensaje fue **prescrito por la tarea 9 del plan aprobado** (`DESIGN-008.md:410`), por lo que el defecto es del diseño, no de la implementación. Se mantiene con su severidad real (**no se rebaja**); se somete a la persona como **EXC-015** (propuesta, no aprobada por el agente). No se reescribe historial ya publicado |
| VAL-002 | VALIDATION-008 | Media | Abierto | **Desviación del gate G1 del diseño (confirmación humana posterior al commit):** la ratificación explícita de la versión `4.2.1` es del **2026-12-18**, un día después de `3e4ab1e` (`2026-12-17T23:38:22Z`), mientras el gate G1 aprobado exigía confirmarla antes de commitear (`DESIGN-008.md:336-341`). El número se determinó con herramienta online (G0) y se verificó con OSV antes del commit; no altera contenido técnico, criterios ni umbrales. **Acción:** la persona convalida la ratificación tardía en la decisión final (sin reescribir historial) o el Loop retorna a **Architecture** si considera no convalidable el gate |
| SEC-001 | SECURITY-008 | Baja | Abierto | **Delta residual de «Dependency Management»:** tras `4.2.1` persisten 687 líneas de artefactos gestionados por el BOM con versión posterior sin vulnerabilidad conocida (OSV: 0 avisos en 101 artefactos, control positivo de 8 avisos). Materializa RSK-088; el criterio de cierre de SEC-002 se cumplió. **Acción:** planificar la actualización de esos parches en una historia aparte (sin fijar transitivas en este Loop, `DESIGN-008.md:90-94`); la persona valora si basta para «Aprobado con observaciones» |
| SEC-003 | SECURITY-008 | Baja | Abierto (parcialmente atendido) | **Inconsistencias de la evidencia opcional E0:** la cabecera se corrigió a `4.2.1` en `4e7dda1` (`docs/evidence/E0-HIST-008.md:6`), pero permanecen el health check sin acreditar (`curl` con cuerpo vacío y `exit 52`, contenedor en `health: starting`) y el build en `CACHED`, que no acredita una descarga limpia del nuevo padre; la cabecera corregida conserva además un defecto de codificación («VersiÃ³n»). No bloquea: el health check de readiness existe en Compose y el log de arranque muestra `Spring Boot :: (v4.2.1)`. **Acción:** si se rehace la evidencia opcional, esperar `healthy`, pegar la respuesta del health check y el cronometraje; no editar E0 con datos estimados |
| DEP-001 | DEPLOYMENT-008 | Media | Excepción propuesta (**EXC-016**) | **Tiempo de build no medido:** E0 no cronometra el build y sus capas figuran en `CACHED`; no existe `E1-HIST-008.md`. `DESIGN-008.md:276-319,343-345` declara E0/E1 opcionales y el fallback sin Docker no bloqueante. Comandos de medición incluidos en `DEPLOYMENT-008.md:209`. La excepción **no la concede este informe**: la aprueba o rechaza la persona responsable en la decisión final |
| DEP-002 | DEPLOYMENT-008 | Media | Excepción propuesta (**EXC-016**) | **Tiempo de despliegue no medido:** E0 no cronometra `docker compose down` + `up -d --wait` hasta `healthy`. Mismo fundamento y comandos que DEP-001 (`DEPLOYMENT-008.md:210`). Pendiente de aprobación de la persona |
| REV-001 | Review (este informe) | Media | Abierto | **El cuerpo de la PR #12 no incorpora los informes del Loop:** `gh pr view 12` muestra el elemento de origen, el diseño, los cambios y la verificación de Development, pero no `VALIDATION-008`, `SECURITY-008`, `DEPLOYMENT-008` ni `REVIEW-008` (Git Standard: la PR «se actualiza con los informes de cada Harness posterior»). **Acción:** actualizar el cuerpo de la PR con los informes y la decisión final antes del merge (lo hace la persona; los agentes no comentan ni editan la PR) |
| REV-002 | Review (este informe) | Baja | Abierto | **Fichero sin versionar ajeno a la rama:** `scripts/generate-e0-hist-008-evidence.ps1` aparece como untracked (`git status --porcelain` → `?? scripts/`) y no pertenece a la PR #12; es el script con el que la persona generó E0. **Acción:** versionarlo en su propia rama `chore/*` o retirarlo del árbol de trabajo, fuera de este Loop |

No hay hallazgos Críticos ni Altos. Los hallazgos Medios y Bajos se registran con su severidad real y no
justifican por sí solos un Rechazado; la decisión final corresponde a la persona responsable.

### Hallazgos de los informes que quedan cerrados o resueltos

| ID | Informe | Severidad | Estado verificado |
|----|---------|-----------|-------------------|
| SEC-002 | SECURITY-006 / SECURITY-007 (origen de HIST-008) | Baja | **Cerrado en SECURITY-008** (CA7) con el criterio de `DESIGN-008.md:218-227`: padre `4.2.1` (última 4.2.x), sin dependencias directas desactualizadas y OSV 0 avisos con control positivo; el residual se registra como SEC-001 (Baja) |
| VAL-003 | VALIDATION-007 | Baja | **Cerrado:** `docs/backlog/HIST-008.md` está versionado en `master` (`6a517f2`) y el árbol de trabajo no lo contiene como untracked |
| SEC-001 (wrapper) | SECURITY-007 | Baja | **No pertenece a HIST-008:** `backend/.mvn/wrapper/maven-wrapper.properties` no cambia en la rama; permanece abierto en SECURITY-007 sin renumerarse aquí |

## Riesgos abiertos

| ID | Riesgo | Severidad | Mitigación |
|----|---------|---------|------------|
| RSK-092 (DESIGN-008) | **Equipo unipersonal:** la revisión técnica de la PR #12 y la decisión final de Review recaen en la misma persona que generó el cambio (`LuisMiguel`; commits de `lld16f <luis-miguel.lopez@getronics.com>`), sin revisor distinto del autor | Media | **Mitigación redactada en este informe: EXC-014** (propuesta, con controles compensatorios abajo) más RSK-092 asumido por la persona. El agente **no concede** la excepción. Si no se aprueba, el Loop no puede cerrarse con una decisión válida (Rechazado → Architecture). Si aparece un revisor independiente, su revisión prevalece |
| RSK-088 (DESIGN-008) | **Cierre de SEC-002 discutible:** el BOM `4.2.1` sigue gestionando artefactos con parche posterior | Media | Criterio de cierre explícito aplicado en `SECURITY-008` (acción ejecutada) y residual registrado como **SEC-001 (Baja)**; la persona valora en la decisión final si procede «Aprobado con observaciones» y planifica la actualización futura en otra historia |
| RSK-089 (DESIGN-008) | La imagen Docker no se reconstruye de forma limpia en este Loop (contenedor sin Docker) y un fallo del build de imagen pasaría inadvertido | Baja | Evidencia opcional `E0-HIST-008` aportada por la persona (build exit 0, log con `Spring Boot :: (v4.2.1)`), con las limitaciones registradas en **SEC-003** (build en `CACHED`, health check no acreditado); `Dockerfile`/Compose no cambian y la etapa de build ya resuelve el padre de Central |
| RSK-091 (DESIGN-008) | `backend/README.md:9-11` afirma que EXC-002 está «pendiente de aprobación formal en Review» (RSK-011), cuando EXC-002 está aprobada desde el 2026-12-10 | Baja | **Fuera de alcance por diseño** (CA7 exige mantener EXC-002 sin cambios; no se modifica el README en este Loop). Verificado que el texto sigue presente (`backend/README.md:9-11`). **Acción:** corregirlo en la próxima sincronización documental o en una historia aparte |

Riesgos de DESIGN-008 **mitigados o cerrados** con la evidencia de los informes: **RSK-083** (G0 online
demostró que existe parche `4.2.x` > `4.2.0`: `4.2.1` es la última), **RSK-084** (determinación por
herramienta + OSV del número + resolución real en `clean verify`; la ratificación humana tardía queda como
VAL-002), **RSK-085** (`clean verify` 29/29, sin degradar pruebas ni versión, según VALIDATION-008),
**RSK-086** (`md5` de `docs/api/openapi.json` sin cambios, CA6), **RSK-087** (JaCoCo
`All coverage checks have been met.`, cobertura global 94,81 %), **RSK-090** (documentado en
`docs/operations/despliegue.md:115-121` y en DEPLOYMENT-008: el primer build descarga el padre/BOM de
Central sin cambios de fichero).

## Trazabilidad

| Elemento | Referencia | Estado |
|------------|------------|------------|
| Elemento de origen | HIST-008 — `docs/backlog/HIST-008.md` (Prioridad Baja; CA1–CA8); origen SEC-002 (`SECURITY-006`, re-registrado en `SECURITY-007`) y `REVIEW-006` | OK |
| Diseño | DESIGN-008 (iteración 1 aprobada el 2026-12-17, modo Completo); ADR-009 (aprobado el 2026-12-17) | OK |
| Código | `3e4ab1e`: `backend/pom.xml:10` (`4.2.0` → `4.2.1`) y `backend/README.md:152` (fila de Historial); `git diff --stat c0a3565..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío | OK |
| Test | Sin pruebas nuevas (no hay código de aplicación nuevo ni modificado); `./mvnw -B clean verify` → `BUILD SUCCESS`, 29/29 y `All coverage checks have been met.` (JaCoCo `LINE >= 0.80`), según VALIDATION-008 (no re-ejecutado por Review) | OK |
| Documentación | `backend/README.md` (Historial) y `docs/operations/despliegue.md` (iteración 8); `DESIGN-008`/`ADR-009` sincronizados con PR #12; `docs/api/openapi.json` sin cambios (`md5 c3196aa02e11cd2d91beefed626a049e`); `docs/evidence/E0-HIST-008.md` (opcional, aportada por la persona; sin E1) | OK |
| Informes | VALIDATION-008 (it. 1, Aprobado), SECURITY-008 (it. 1, Aprobado, SEC-002 cerrado), DEPLOYMENT-008 (it. 1, Aprobado), Documentation (constancia en `despliegue.md`, DESIGN-008 y PR), REVIEW-008 (it. 1, este informe) | OK |
| Pull Request | #12, `feature/hist-008-spring-boot-bom-update` → `master`, `OPEN`, autor `LuisMiguel`, `MERGEABLE`/`CLEAN`, `headRefOid` `bc6c9cf` = HEAD local = `origin/…`, sin revisiones ni checks de CI; cuerpo sin los informes (REV-001) | OK con observaciones (REV-001) |
| Coherencia tras medición | `git diff --stat c0a3565..HEAD`, `4ec825d..HEAD` y `12ecd8a..HEAD` vacíos sobre `backend/src backend/pom.xml frontend/src frontend/package.json`; los commits posteriores solo tocan `docs/` | OK; no procede Re-validación |

## Excepciones a estándares

| Excepción | Justificación técnica | Aprobada por |
|-----------|-----------------------|--------------|
| **EXC-014 — Decisión final de Review y revisión técnica de la PR #12 sin revisor distinto del autor (equipo unipersonal)** — *propuesta, pendiente* | `governance.md` (Aprobación → Decisión final de Review) exige que la decisión la tome una persona distinta de quien generó el cambio y el Git Standard exige mínimo 1 revisión técnica por persona distinta del autor. El equipo lo forma una sola persona (`LuisMiguel`, autor de la PR #12; commits de `lld16f <luis-miguel.lopez@getronics.com>`, misma persona según los antecedentes de REVIEW-001 a REVIEW-007). **No se relaja ningún umbral técnico** (CA1–CA8, pruebas, cobertura, OSV, secretos, documentación y operación se exigen íntegros); afecta solo al control de independencia de la firma, con los controles compensatorios de abajo y el riesgo residual RSK-092. Se limita a HIST-008 y **no crea precedente automático** (precedentes EXC-005, EXC-010, EXC-012 y EXC-013, todos limitados a su historia) | **Pendiente** — la persona responsable decide en la decisión final |
| **EXC-015 — Aceptación del tipo de commit `build:` en `3e4ab1e` (VAL-001)** — *propuesta, pendiente* | Git Standard solo admite `feat, fix, refactor, docs, test, chore`. El mensaje `build: bump spring-boot-starter-parent to 4.2.1 (HIST-008)` fue **prescrito por la tarea 9 del plan aprobado** (`DESIGN-008.md:410`), cumple `tipo: descripción` y cita el elemento de origen; es un defecto de proceso del diseño, no del cambio. No se reescribe historial ya publicado (Git Standard prohíbe cambios de historial sin confirmación humana). Desde la adenda del 2026-12-18, los commits del Loop usan solo tipos admitidos. **No altera ningún umbral ni criterio técnico** | **Pendiente** — la persona responsable decide en la decisión final |
| **EXC-016 — Métricas de tiempo de build y de despliegue no medidas (DEP-001 y DEP-002)** — *propuesta, pendiente* | `DESIGN-008.md:276-319,343-345` declara la evidencia E0/E1 **opcional** (el contenedor no tiene Docker) y el fallback sin Docker no bloqueante; `DEPLOYMENT-008` registra «no medido» sin estimar, cita el tamaño de imagen de E0 y deja los comandos de medición. Governance trata las métricas sin umbral como informativas. **No afecta al Quality Gate**: el entorno es reproducible, hay health checks y estrategia de recuperación, y el log de arranque de E0 muestra `Spring Boot :: (v4.2.1)`. Si la persona lo rechaza, la acción es repetir E0 en Windows con cronometraje (no bloquea el cambio) | **Pendiente** — la persona responsable decide en la decisión final |
| EXC-002 — Spring Boot 4.2.x frente al 3.x de `spring.md` | Adoptada en HIST-001; HIST-008 **no la modifica** (CA7) y mantiene la línea 4.2.x (`4.2.1`), por lo que sigue vigente sin cambios | Luis Miguel — Product Owner (2026-12-10) |

EXC-001, EXC-003 y EXC-004 (HIST-001/HIST-002), EXC-005 (HIST-002), EXC-006 (HIST-003), EXC-007, EXC-008
y EXC-009 (HIST-004), EXC-010 (HIST-005), EXC-011 y EXC-012 (HIST-006) y EXC-013 (HIST-007) están limitadas
a sus historias y **no son extensibles** a HIST-008; por eso se registra EXC-014.

### Controles compensatorios de EXC-014

No sustituyen a un revisor independiente; acotan el riesgo de autocontrol y quedan acreditados en los
informes existentes:

| Control | Evidencia |
|---|---|
| Gates ejecutados por Harness distintos del autor del cambio | VALIDATION-008 (it. 1, Aprobado), SECURITY-008 (it. 1, Aprobado, SEC-002 cerrado), DEPLOYMENT-008 (it. 1, Aprobado), Documentation (iteración 1) |
| Umbrales medidos por herramienta, no por juicio | `./mvnw -B clean verify` 29/29 y `All coverage checks have been met.` (JaCoCo 0.8.16); cobertura global 94,81 %; duplicación 0,0 % y Quality Gate `OK` en SonarQube 9.9.8; OSV 0 avisos en 101 artefactos con control positivo de 8 avisos (citado de VALIDATION-008 y SECURITY-008) |
| Alcance acotado y trazado | `git diff --stat master..HEAD` = 9 ficheros, todos de HIST-008; `git diff --stat master..HEAD -- backend/src backend/src/test frontend docs/api` vacío; 11/11 commits citan el elemento de origen |
| Ausencia de conflictos | `gh pr view 12` → `mergeable` `MERGEABLE`, `mergeStateStatus` `CLEAN` |
| Lectura diferida del informe antes de firmar | Este informe se prepara el 2026-12-18 y la decisión se firma después de su lectura |
| Checklist de revisión técnica de la PR #12 | Debe emitirla la persona responsable al amparo de EXC-014 si la aprueba; GitHub no registra revisiones (`reviews: []`) |
| Auditoría externa posterior | Compromiso de revisión externa cuando exista; si contradice la decisión, se abre el retorno que corresponda |

**Alcance de EXC-014.** Se limita a la decisión final de Review y a la revisión técnica de la PR #12 de
HIST-008 y **no crea precedente automático**: cada Loop futuro que la necesite debe registrar su propia
excepción o tramitar el cambio de framework en una rama `chore/*` (regla 11 de `AGENTS.md`). EXC-014 no
modifica `governance.md`, DESIGN-008, ADR-009 ni código, por lo que no procede Re-validación.

## Pull Request

| Campo | Valor |
|----------|----------|
| PR | #12 — https://github.com/LuisMiguel/app-house/pull/12, `feature/hist-008-spring-boot-bom-update` → `master`, `OPEN`, `headRefOid` `bc6c9cf` (= HEAD local y publicado), `mergeable` `MERGEABLE`, `mergeStateStatus` `CLEAN`, sin checks de CI (`statusCheckRollup: []`) |
| Autor del cambio | `LuisMiguel` (`gh pr view 12` → `author.login`); commits de la rama firmados por `lld16f <luis-miguel.lopez@getronics.com>`, misma persona según los antecedentes de equipo unipersonal de REVIEW-001 a REVIEW-007 |
| Revisor técnico | **Ninguno asignado en GitHub**: `reviewRequests` vacío, `reviews` vacío, `latestReviews` vacío, `reviewDecision` vacío. La revisión técnica debe asumirla la persona responsable bajo **EXC-014** si la aprueba |
| Revisor distinto del autor | **No** — equipo unipersonal; cubierto por **EXC-014 (pendiente de aprobación)** y **RSK-092** |
| Resultado de la revisión | **Sin revisión registrada en GitHub** (`reviews: []`). PR abierta y sin conflictos (`MERGEABLE`/`CLEAN`); la decisión final queda pendiente de la persona responsable |
| Cuerpo de la PR | Describe elemento de origen, diseño/ADR, cambios, criterios de aceptación y verificación de Development; **no incorpora** VALIDATION-008, SECURITY-008, DEPLOYMENT-008 ni REVIEW-008 (**REV-001**, Media). `updatedAt` 2026-12-18T10:21:39Z |
| Alcance en la PR (`bc6c9cf`) | 9 ficheros, todos de HIST-008: `backend/pom.xml` (1 línea), `backend/README.md` (1 línea), `docs/adr/ADR-009.md`, `docs/design/DESIGN-008.md`, `docs/evidence/E0-HIST-008.md`, `docs/operations/despliegue.md`, `docs/reports/VALIDATION-008.md`, `docs/reports/SECURITY-008.md` y `docs/reports/DEPLOYMENT-008.md`. Sin código, pruebas, Docker, Compose ni API |

## Recomendación del agente

Recomendación: **Aprobado con observaciones**

Motivo: no existen hallazgos Críticos ni Altos abiertos, ni falta de informes obligatorios, ni falta de
trazabilidad. Los informes del Loop Feature (VALIDATION-008, SECURITY-008 y DEPLOYMENT-008) existen, están
Aprobados y siguen vigentes porque ni el código, ni las dependencias, ni la configuración han cambiado tras
los commits medidos (`git diff --stat c0a3565..HEAD`, `4ec825d..HEAD` y `12ecd8a..HEAD` vacíos sobre
`backend/src backend/pom.xml frontend/src frontend/package.json`), por lo que **no procede Re-validación**.
La trazabilidad HIST-008 → DESIGN-008 → ADR-009 → implementación `3e4ab1e` → VALIDATION-008 → SECURITY-008
→ Documentation → DEPLOYMENT-008 → PR #12 → REVIEW-008 está completa, y diseño, código y documentación son
coherentes (una línea en `backend/pom.xml:10` a `4.2.1`, README con su fila de Historial, guía de
despliegue sincronizada, OpenAPI sin cambios). Los hallazgos abiertos son **Medios y Bajos** con acción
planificada: VAL-002 (Media), DEP-001 y DEP-002 (Media, con excepción propuesta), REV-001 (Media), VAL-001,
SEC-001, SEC-003 y REV-002 (Bajas); SEC-002 queda cerrado y VAL-003 (VALIDATION-007) cerrado.

Condiciones de esta recomendación:

1. **Aprobar EXC-014** (independencia de firma de la decisión final y de la revisión técnica de la PR #12)
   y **asumir RSK-092**. Sin EXC-014 el Loop no puede cerrarse con una decisión válida: la decisión
   debería ser **Rechazado con retorno a Architecture**.
2. **Convalidar la ratificación tardía del gate G1** (VAL-002) o, si se considera no convalidable, retorno
   a **Architecture**. En ningún caso se reescribe historial ya publicado.
3. **Aprobar o rechazar EXC-015** (tipo de commit `build:` de `3e4ab1e`, VAL-001) y **EXC-016** (tiempos
   de build y despliegue no medidos, DEP-001/DEP-002).
4. **Actualizar el cuerpo de la PR #12** con los informes del Loop y la decisión final antes del merge
   (REV-001).
5. Planificar SEC-001 (actualización de los parches residuales del BOM en otra historia), SEC-003
   (evidencia E0 opcional: health check y cronometraje) y RSK-091 (nota obsoleta de `backend/README.md:9-11`);
   retirar o versionar en su rama el untracked `scripts/generate-e0-hist-008-evidence.ps1` (REV-002).

Harness de retorno (si Rechazado): **Architecture** (solo si no se aprueba EXC-014 o no se convalida el
gate G1).

## Decisión final (persona responsable)

| Campo | Valor |
|----------|----------|
| Responsable | luis miguel |
| Fecha | 2026-12-18 |
| Distinto de quien generó el cambio | No - aprobado EXC-014 y asumido RISK-092|
| Decisión | Aprobado |

## Observaciones

- **Iteraciones:** Architecture 1/3 (DESIGN-008 iteración 1 aprobada el 2026-12-17; ADR-009 aprobado);
  Development Backend 1/3 (`3e4ab1e`, sin retrabajo); Development Frontend 0 (omitido por alcance);
  Validation 1/3 (VALIDATION-008 iteración 1); Security 1/3 (SECURITY-008 iteración 1); Documentation 1
  (constancia en `despliegue.md`, DESIGN-008 y PR #12, sin informe propio según el plan); DevOps 1/3
  (DEPLOYMENT-008 iteración 1); Review 1/3 (este informe). Ningún Harness supera el máximo de 3.
- **Estado de los hallazgos:** abiertos VAL-001 (Baja), VAL-002 (Media), SEC-001 (Baja), SEC-003 (Baja),
  DEP-001 y DEP-002 (Media, excepción propuesta), REV-001 (Media) y REV-002 (Baja); cerrados SEC-002
  (SECURITY-008) y VAL-003 (VALIDATION-007). SEC-001 de SECURITY-007 (wrapper sin `distributionSha256Sum`)
  no pertenece a HIST-008 y permanece abierto en su informe.
- **Excepciones:** EXC-014, EXC-015 y EXC-016 quedan **propuestas** por este agente y pendientes de
  aprobación de la persona responsable; el agente no concede excepciones. EXC-002 sigue vigente sin
  cambios.
- **Cambios documentales tras las mediciones:** `4e7dda1` (corrección de la cabecera de E0), `8ead00d`
  (SECURITY-008), `12ecd8a` (guía de despliegue, DESIGN-008 y ADR-009), `dd67e2f` (DEPLOYMENT-008) y
  `bc6c9cf` (registro de DEPLOYMENT-008 en DESIGN-008) son cambios en `docs/` sin cambio de decisiones ni
  de código/artefactos de build. Conforme a Governance (Re-validación), no invalidan Validation/Security/
  DevOps; el diff de código, dependencias y configuración sigue vacío.
- **Evidencia de la persona:** existe `docs/evidence/E0-HIST-008.md` (aportada por la persona, commit
  declarado `690d5a2`, válida para los artefactos evaluados) y no existe `E1-HIST-008.md`; ambas son
  opcionales por diseño. Review no estima ni completa evidencia: cita la aportada y sus limitaciones
  (SEC-003, DEP-001, DEP-002).
- **Comprobaciones no ejecutadas por este agente:** Review no ejecuta pruebas ni análisis (no repite las
  mediciones de Validation, Security ni DevOps). Las cifras de pruebas, cobertura, SonarQube, OSV y árbol
  de dependencias se citan de VALIDATION-008 y SECURITY-008; los datos de despliegue, de DEPLOYMENT-008 y
  de E0. El estado de la PR se consultó con `gh pr view 12` (2026-12-18) y el repositorio con `git`
  (`log`, `diff`, `status`, `rev-parse`).
- **Límites de esta preparación:** no se ha hecho merge, no se ha aprobado ni comentado la PR, no se han
  modificado otros artefactos y no se ha ejecutado ninguna herramienta de medición. El único fichero
  creado es este `docs/reports/REVIEW-008.md`; no se ha hecho commit ni push (lo commitea la persona
  responsable con formato `tipo: descripción` citando HIST-008).

### Historial de iteraciones de Review

| Iteración | Fecha | Motivo | Resultado |
|---|---|---|---|
| 1 | 2026-12-18 | Preparación inicial de REVIEW-008: auditoría integral de HIST-008 sobre `bc6c9cf`, verificación de los informes del Loop y de la ausencia de cambios de código/dependencias tras Validation, Security y DevOps; excepciones EXC-014, EXC-015 y EXC-016 propuestas | Aprobado con observaciones (recomendación del agente; decisión final pendiente de la persona responsable) |
