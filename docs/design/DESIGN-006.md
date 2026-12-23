# DESIGN-006

## Metadatos

| Campo | Valor |
|---------|---------|
| Diseño | DESIGN-006 |
| Tipo de Loop | Feature |
| Modo | Completo |
| Elemento de origen | HIST-006 — Sincronización de metadatos de PR y normalización de estándar de commits (`docs/backlog/HIST-006.md`). Origen en HIST-002: VAL-004 (`docs/reports/VALIDATION-002.md`); REV-001 y REV-002 (`docs/reports/REVIEW-002.md`) |
| Pull Request | #10 — https://github.com/LuisMiguel/app-house/pull/10 (`feature/hist-006-pr-metadata` → `master`, abierta el 2026-12-17) |
| ADR relacionados | ADR-007 — orden no estándar del Loop Feature para un cambio exclusivamente documental (HIST-006) |
| Autor | Architecture Harness (agente `architecture`) |
| Fecha | 2026-12-17 (fecha del entorno de la sesión; `date +%F` no se pudo ejecutar, ver «Entorno sin shell») |
| Iteración | 1 |

## Resumen

HIST-006 cierra **REV-002** de `REVIEW-002` (los artefactos de HIST-002 no referencian la PR existente)
**sin tocar código, configuración, Docker ni decisiones aprobadas**. El trabajo es exclusivamente
documental: fijar en los artefactos de HIST-002 el número de PR **#2** y el nombre **exacto** de rama
`feature/HIST-002-deployment` (CA1) y garantizar que los commits de esta historia cumplen el formato
`tipo: descripción` sin scope (CA2), sin alterar ninguna decisión aprobada (CA3).

Verificación del estado actual (lectura de los cinco ficheros el 2026-12-17):

- **DESIGN-002** ya cumple CA1 (metadato de PR #2 con URL y rama exacta); no requiere cambio.
- **ADR-002, ADR-003 y ADR-004** referencian la PR #2 con URL pero **sin el nombre de rama**.
- **`docs/operations/despliegue.md`** **no menciona la PR #2** en ningún punto.

**Orden de Harness.** El orden estándar del Loop Feature (Architecture → Development Backend →
Development Frontend → Validation → Security → Documentation → DevOps → Review) **no encaja**: el
objeto del cambio son documentos que produce el propio Harness Documentation, y Validation/Security/
DevOps tienen que verificar ese cambio ya existente. Se omiten ambos Development (permitido por
`docs/framework/loops/feature.md`: «si el alcance no incluye frontend o backend, se omite el Development
correspondiente, indicándolo en el plan») y **Documentation pasa a autoría antes de Validation**, con
Validation, Security y DevOps en **alcance documental**. Es una desviación de orden y se formaliza en
**ADR-007**.

**Entorno sin shell y sin Docker.** Esta sesión rechazó el shell (`Permission denied: shell`), por lo que
no se pudo ejecutar `date +%F` (se usa la fecha del entorno de la sesión: 2026-12-17), ni `git`, ni la
consulta OSV. **Ningún paso del Loop requiere Docker** (no hay imagen, build, Compose ni contenedor):
no hay guion Windows ni evidencia `E0/E1` que aportar; solo hay comandos opcionales de verificación en
Windows (sección «Entorno sin shell y sin Docker»).

**Versiones.** El diseño **no fija ni cambia** versiones de plataforma, dependencias ni imágenes, por lo
que OSV no es aplicable; la consulta de control tampoco se pudo ejecutar (RSK-065). Si el diseño se
modificara para fijar o cambiar una versión, la aprobación quedaría condicionada a control + consulta
objetivo.

### Definition of Ready

| Criterio | Evidencia en HIST-006 | Estado |
|---|---|---|
| Contexto: elemento de origen | `docs/backlog/HIST-006.md`; origen HIST-002 (VAL-004 en `docs/reports/VALIDATION-002.md:261`; REV-001 y REV-002 en `docs/reports/REVIEW-002.md:87-88`) | Cumple |
| Alcance: descripción clara | Secciones «Descripción» y «Alcance» con incluido (5 ficheros) y excluido (no reescribir historial, sin cambios funcionales ni de despliegue) | Cumple |
| Aceptación: criterios | 3 criterios de aceptación numerados (CA1–CA3) | Cumple |
| Dependencias | «Dependencias: HIST-002 aprobado». HIST-002 tiene decisión final **Aprobado con observaciones** el 2026-12-14 (`docs/reports/REVIEW-002.md:225-232`) y está en `master` | Cumple |
| Prioridad | «Prioridad: Baja» | Cumple |

### Modo

Loop Feature ⇒ modo **Completo** conforme a `docs/framework/harness/architecture.md`. Se registra
igualmente la evaluación de las cinco condiciones de escalado (más abajo): las cinco son «No», y el
modo sería Completo también si el Loop fuera Bugfix o Refactor.

## Alcance

### Incluido

- **CA1 — metadatos de PR #2 y rama exacta** en los cinco ficheros que nombra la historia:
  1. `docs/adr/ADR-002.md` — fila «Pull Request» de los metadatos: añadir la rama `feature/HIST-002-deployment` y la fecha de apertura (2026-12-14).
  2. `docs/adr/ADR-003.md` — ídem (ADR sustituido por ADR-004; se conserva su estado y su texto).
  3. `docs/adr/ADR-004.md` — ídem.
  4. `docs/operations/despliegue.md` — añadir la referencia de la PR #2 y la rama en los **metadatos** y en la **trazabilidad (§11)**; entrada en el **Historial** de la edición.
  5. `docs/design/DESIGN-002.md` — **verificación** de CA1; si ya cumple, **no se cambia** (es el caso: ver «Situación actual»).
- **CA2 — formato de commits**: regla explícita y verificable para todos los commits que genere esta
  historia (sección «CA2 — formato de los commits»), sin scope y citando `HIST-006`.
- **Informes del Loop**: `DESIGN-006`, `ADR-007`, y los informes de Validation, Security, DevOps y
  Review que se emitan con sufijo `-006`.
- **Trazabilidad**: este DESIGN y `ADR-007` referencian HIST-006, el origen (HIST-002 y sus hallazgos) y
  la PR cuando exista.

### Excluido

- **Reescritura de historial Git publicado** (`rebase`, `filter`, `force-push`): VAL-004 se aplica de
  forma **prospectiva** (HIST-006, «Excluido»). Los 6 commits ya publicados señalados en
  `VALIDATION-002:261` no se tocan.
- **Cualquier cambio de código, tests, configuración, `pom.xml`, Docker, Compose, `.env.example`,
  scripts o variables de entorno**; cualquier cambio en `backend/` o `frontend/`.
- **Cambiar decisiones, criterios, plan o riesgos** de `DESIGN-002`, `ADR-002`, `ADR-003` (sustituido),
  `ADR-004` ni de las guías: solo metadatos de PR y trazabilidad.
- **Modificar informes** (`docs/reports/VALIDATION-002.md`, `SECURITY-002.md`, `DEPLOYMENT-002.md`,
  `REVIEW-002.md`), aunque citen «No existe PR» / «Pull Request: Pendiente»: CA1 nombra cinco ficheros y
  los informes son evidencia puntual de su fecha (RSK-069).
- **REV-001 de REVIEW-002** (cuerpo de la PR #2 en GitHub): requiere acción de una persona en GitHub
  (los agentes no hacen push ni comentan PR). No es criterio de aceptación de HIST-006.
- **Actualizar `docs/backlog/`** u otros ficheros con referencias ajenas (p. ej. `ADR-001.md` y
  `DESIGN-001.md` de HIST-001, con su propio bloqueo externo VAL-003).
- **Cambiar/eliminar el registro histórico** `feature/hist-002-deployment` en minúsculas de
  `DESIGN-002.md:765` (es el registro del cambio de nombre; RSK-070).
- **Corregir el metadato de `despliegue.md:13`** sobre `dca4bdd..HEAD` (observación de REV-002 no exigida
  por CA1; no se amplía alcance).
- **Herramientas de refuerzo del formato de commits** (hooks, CI, *commitlint*): no las pide la historia y
  añadirían configuración fuera de alcance.
- `git push`, merge y publicación de ramas/PR desde agentes.

## Situación actual

Ficheros leídos el 2026-12-17 (árbol de la rama `feature/hist-005-e1-observability`, ver `.git/HEAD`):

| Fichero | Estado vigente | ¿Cumple CA1? | Cambio previsto |
|---|---|---|---|
| `docs/design/DESIGN-002.md` (línea 11) | Metadato «Pull Request» con `#2`, URL `https://github.com/LuisMiguel/app-house/pull/2` y rama `feature/HIST-002-deployment` → `master` (abierta el 2026-12-14; «REV-002 sincronizado») | **Sí** (número, URL y rama exacta) | **Ninguno** (verificación) |
| `docs/adr/ADR-002.md` (línea 13) | Fila de la tabla de metadatos, campo «Pull Request» = `#2 — https://github.com/LuisMiguel/app-house/pull/2`. Sin nombre de rama | Parcial: falta la rama | Añadir rama exacta y fecha de apertura |
| `docs/adr/ADR-003.md` (línea 13) | Ídem (Estado: «Sustituido por ADR-004») | Parcial: falta la rama | Ídem |
| `docs/adr/ADR-004.md` (línea 13) | Ídem | Parcial: falta la rama | Ídem |
| `docs/operations/despliegue.md` | Fila «Rama» (línea 12) con `feature/HIST-002-deployment` en grafía correcta; **0 coincidencias** de `Pull Request`, `PR #2` o `pull/2` en todo el fichero | **No** | Añadir fila «Pull Request» en metadatos, fila en §11 Trazabilidad y entrada en Historial |

Contexto documental:

- La sincronización de REV-002 se hizo **parcialmente** el 2026-12-14 (registrada en
  `DESIGN-002.md:758-774`): se actualizaron `DESIGN-002` y los metadatos de `ADR-002/003/004` con la PR #2,
  pero **no** se añadió el nombre de rama en los ADR ni se tocó `docs/operations/despliegue.md`.
- `docs/design/DESIGN-002.md:765` conserva `feature/hist-002-deployment` en minúsculas dentro de la tabla
  de cambios de REV-002: es el **registro** de la normalización, no una referencia vigente.
- Los informes `VALIDATION-002.md:11`, `SECURITY-002.md:10` y `DEPLOYMENT-002.md:12` dicen «No existe PR»
  y `REVIEW-002.md:88` (REV-002) lo registra: están **fuera de alcance** (ver «Excluido»).
- Formato de commits: `VALIDATION-002.md:261` (VAL-004) contabiliza 6 de 22 commits fuera de formato en
  HIST-002; `REVIEW-003.md:82` (REV-001) y `REVIEW-005.md:97` (REV-001) registran el mismo tipo de
  incumplimiento en HIST-003 y HIST-005 (commits que no citan el elemento de origen). No se reescribe
  historial: la regla es prospectiva.
- Estado de Git que no se puede comprobar sin shell: HEAD está en `feature/hist-005-e1-observability`
  (`.git/HEAD`); la PR #9 (HIST-005) tiene decisión **Aprobado con observaciones** el 2026-12-17
  (`REVIEW-005.md:229-233`) y no consta merge. La rama de HIST-006 debe crearse desde `master`
  (convención `feature/<id>`), lo que depende de que PR #9 esté mergeada (RSK-063).

## Causa raíz (solo Bugfix)

N/A (Loop Feature).

## Línea base y motivación (solo Refactor)

N/A (Loop Feature).

## Solución propuesta

### CA1 — cambios exactos

Estilo tomado de `ADR-005.md:13` y `ADR-006.md:13` (`#N — URL (rama → master)`). Fila exacta
que debe quedar en los metadatos de `ADR-002.md`, `ADR-003.md` y `ADR-004.md` (sustituye a la línea 13
actual, que solo contiene `#2` y la URL):

```markdown
| Pull Request | #2 — https://github.com/LuisMiguel/app-house/pull/2 (`feature/HIST-002-deployment` → `master`, abierta el 2026-12-14) |
```

En `docs/operations/despliegue.md`:

- Nueva fila en la tabla de metadatos, inmediatamente después de la fila «Rama»:

```markdown
| Pull Request | #2 — https://github.com/LuisMiguel/app-house/pull/2 (`feature/HIST-002-deployment` → `master`, abierta el 2026-12-14) |
```

- Nueva fila en §11 Trazabilidad:

```markdown
| Pull Request | #2 — https://github.com/LuisMiguel/app-house/pull/2 (`feature/HIST-002-deployment` → `master`) |
```

- Nueva entrada en «Historial» (y la fila «Fecha» de metadatos pasa a «iteración 5» con la fecha de la
  edición; la fecha no la inventa el agente si no puede ejecutar `date +%F`: se toma del entorno de la
  sesión o la confirma la persona):

```markdown
| <fecha de la edición> | Iteración 5: metadatos de PR #2 y nombre exacto de rama (HIST-006); sin cambios técnicos ni de decisiones | HIST-006 — DESIGN-006 |
```

Resumen por fichero:

| # | Fichero | Acción (CA1) |
|---|---|---|
| 1 | `docs/adr/ADR-002.md` | Sustituir la línea 13 por la fila exacta de arriba |
| 2 | `docs/adr/ADR-003.md` | Ídem; no se toca el Estado «Sustituido por ADR-004» ni ninguna decisión |
| 3 | `docs/adr/ADR-004.md` | Ídem |
| 4 | `docs/operations/despliegue.md` | Filas de metadatos y de §11 Trazabilidad + entrada en Historial + fila «Fecha» |
| 5 | `docs/design/DESIGN-002.md` | Ya conforme: **sin cambio** |

Reglas de la edición (Documentation):

- Solo se añade la referencia; **ninguna frase de decisión, criterio, plan, riesgo, tabla de métricas ni
  aprobación se modifica**. No se borra ningún texto existente.
- La fecha de apertura de la PR (`2026-12-14`) procede de `DESIGN-002.md:11`; no se inventa.
- Grafía **exacta** en todas las referencias: `feature/HIST-002-deployment` (HIST en mayúsculas).
- Si Documentation detecta que un fichero ya no se parece a la tabla (por ejemplo, porque se mergeó
  HIST-005 y cambió la numeración de líneas), localiza la fila por su contenido, no por el número de
  línea; si el contenido cambió de fondo, se detiene y escala a Architecture (Re-validación).
- El cambio es **no sustantivo**: no reabre aprobaciones de HIST-002 (precedente: convalidación de la
  sincronización de REV-002, `DESIGN-002.md:772-774`). El registro y la verificación de la no alteración
  se hacen en **este** DESIGN-006 (sección «Trazabilidad»), **no** con una adenda en `DESIGN-002`, para
  no editar texto aprobado sin necesidad (RSK-066).

### CA2 — formato de los commits

Regla única para todos los commits de esta historia (`docs/framework/standards/git.md` y AGENTS.md):

- Formato: `tipo: descripción`, con `tipo` ∈ {`feat`, `fix`, `refactor`, `docs`, `test`, `chore`}.
- **Sin scope**: prohibido `tipo(scope): …` (p. ej. `docs(HIST-006): …` queda expresamente excluido por
  CA2) y prohibido cualquier otro prefijo fuera de formato (`E01-…`, `mend`, `iteracion 3`, etc.).
- Trazabilidad: la descripción **cita `HIST-006`**, conforme al Git Standard («elemento de origen…
  referenciado en la Pull Request y en los commits») y al precedente de `REVIEW-005` REV-001.
- Mensajes previstos (los únicos de esta historia, en inglés, `AGENTS.md` idioma):
  1. `docs: add DESIGN-006 and ADR-007 (HIST-006)` — Architecture (solo `docs/design/DESIGN-006.md` y `docs/adr/ADR-007.md`).
  2. `docs: sync PR 2 metadata in HIST-002 artifacts (HIST-006)` — Documentation (`ADR-002`, `ADR-003`, `ADR-004`, `docs/operations/despliegue.md`).
- Verificación objetiva (Validation): `git log --format='%h %s' master..HEAD` y comprobar que **cada**
  línea casa con `^(feat|fix|refactor|docs|test|chore): [^(]` y contiene `HIST-006`. Un commit que no
  cumpla es hallazgo (no se corrige con `rebase` sin autorización humana).
- Alcance de la regla: commits de esta rama; el historial publicado no se reescribe (excluido).

### CA3 — no alteración de decisiones

- Se verifica por diff: en `ADR-002/003/004` solo cambia la línea 13 (metadatos); en `despliegue.md`
  solo se añaden filas de metadatos/trazabilidad/historial; `DESIGN-002.md` no cambia.
- Ningún fichero de `backend/`, `frontend/`, Docker, Compose o configuración se toca:
  `git diff --stat master..HEAD -- backend frontend docker-compose.yml .env.example .gitignore .gitattributes` vacío.
- Validación adicional: `git diff` de las secciones «Decisión / Solución propuesta / Plan / Riesgos» de
  `ADR-002`, `ADR-004` y `DESIGN-002` vacío.

### Orden de Harness

El orden estándar del Loop Feature (`docs/framework/loops/feature.md`) es:
Architecture → Development Backend → Development Frontend → Validation → Security → Documentation →
DevOps → Review. Para HIST-006 **no encaja** por dos motivos: no hay código (Development) y el entregable
son documentos que **produce Documentation**, por lo que Validation/Security deben ejecutarse **después**
del cambio documental (si no, validarían un estado que aún no contiene la corrección de REV-002).

Orden efectivo (desviación formalizada en **ADR-007**):

```text
Architecture (Completo) → Aprobación (persona) → Documentation (autoría)
→ Validation (documental) → Security (documental) → DevOps (documental) → Review
```

| Harness | Posición | Alcance en HIST-006 |
|---|---|---|
| Architecture | 1.º (estándar) | Este DESIGN-006 y ADR-007; commits de artefactos de diseño |
| Development Backend | **Omitido** | Sin código (`feature.md` permite omitirlo indicándolo) |
| Development Frontend | **Omitido** | Sin código |
| Documentation | **2.º — adelantado** (estándar: 6.º) | Autoría de CA1 sobre ADR-002/003/004 y `despliegue.md`; verificación de DESIGN-002; **no** toca decisiones |
| Validation | 3.º | Alcance **documental**: CA1–CA3, diff acotado, formato de commits. Cobertura/tests: N/A (sin código nuevo o modificado). Regresión `mvn -B clean verify` opcional si hay shell |
| Security | 4.º | Alcance **documental**: sin secretos/credenciales en el diff, sin cambios de dependencias/configuración → OSV no aplica |
| DevOps | 5.º (estándar; Feature lo exige) | Alcance **documental**: confirma que no cambia Docker, Compose, scripts, dependencias ni variables de entorno; **sin Docker**; emite DEPLOYMENT-006 |
| Review | 6.º (último) | Auditoría, coherencia, trazabilidad y decisión final de la persona responsable |

Retornos (Control de Loops): un commit fuera de formato o una referencia incompleta → Development no
aplica; retorna a **Documentation** (autoría) y se re-ejecutan Validation, Security y DevOps. Un
hallazgo de decisión alterada → Architecture (Re-validación). Máximo 3 iteraciones por Harness.

### Entorno sin shell y sin Docker

- **Shell rechazado en esta sesión** (`Permission denied: shell`): no se ejecutaron `date +%F` (fecha
  tomada del entorno de la sesión: **2026-12-17**), `git` (estado del árbol, creación de rama, commits) ni
  la consulta OSV. Por eso la creación de la rama, los commits y la apertura de la PR los ejecuta la
  persona con los comandos del plan; los agentes no inventan fechas ni salidas.
- **Docker no es necesario en ningún paso**: HIST-006 no construye imágenes, no usa Compose, no arranca
  contenedores y no modifica artefactos de despliegue. **No hay guion Windows ni fichero de evidencia
  `E0/E1`** que aportar (no aplica la regla 12 de `AGENTS.md` para este Loop). DevOps verifica por
  lectura/diff, no por ejecución.
- **Comandos opcionales para una persona en Windows (PowerShell)** — solo si quiere dejar constancia
  adicional; su salida, si se ejecuta, se pega literal en `docs/evidence/E0-HIST-006.md` (regla 12:
  la aporta la persona; los agentes la citan, no la completan) y Security la cita:

```powershell
# CA1 — las cinco referencias vigentes (debe mostrar pull/2 y feature/HIST-002-deployment en las 5)
Select-String -Path docs\design\DESIGN-002.md,docs\adr\ADR-002.md,docs\adr\ADR-003.md,docs\adr\ADR-004.md,docs\operations\despliegue.md -Pattern 'pull/2','feature/HIST-002-deployment'
# CA2 — mensajes de los commits de la rama (todos tipo: descripción sin scope y con HIST-006)
git log --format='%h %s' master..HEAD
# CA3 — sin cambios de código ni de artefactos de despliegue/configuración (debe salir vacío)
git diff --stat master..HEAD -- backend frontend docker-compose.yml .env.example .gitignore .gitattributes
# Estado del árbol y de la rama
git status --porcelain
git branch -vv
```

- **Consulta OSV (no bloqueante)**: no se fijó ni cambió ninguna versión. Si se quisiera registrar la
  consulta de control, en Windows con `curl.exe`:

```powershell
'{"package":{"name":"org.apache.logging.log4j:log4j-core","ecosystem":"Maven"},"version":"2.14.1"}' | Out-File -Encoding ascii osv-control.json
curl.exe -s https://api.osv.dev/v1/query --data-binary "@osv-control.json"
```

  La respuesta de control **debe** devolver avisos; una respuesta vacía también ocurre con un nombre mal
  escrito. Precedentes de la misma limitación: RSK-045 (DESIGN-004) y RSK-059 (DESIGN-005).

## Componentes afectados

| Componente | Impacto |
|---|---|
| `docs/adr/ADR-002.md` | Metadatos, fila «Pull Request»: añade la rama exacta y la fecha de apertura. Sin cambio de decisión |
| `docs/adr/ADR-003.md` | Ídem (ADR sustituido; se conserva su estado) |
| `docs/adr/ADR-004.md` | Ídem |
| `docs/operations/despliegue.md` | Metadatos (fila «Pull Request», fila «Fecha» → iteración 5), §11 Trazabilidad (fila de PR) e Historial (entrada de HIST-006). Sin cambio técnico |
| `docs/design/DESIGN-002.md` | Verificado; sin cambios (ya cumple CA1) |
| `docs/design/DESIGN-006.md`, `docs/adr/ADR-007.md` | Nuevos (este diseño y el ADR de la desviación) |
| Código, tests, `pom.xml`, `Dockerfile`, `docker-compose.yml`, `.env.example`, `frontend/` | **Sin impacto** |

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
| Afecta a seguridad | No (solo se añade una URL pública de PR ya existente a documentos) |
| Afecta a más de un módulo o altera sus límites | No (mismo tipo de artefacto documental; no hay módulos de código) |
| Requiere una decisión que merezca un ADR | No por sí mismo; el ADR-007 existe por la desviación de orden del Loop, no por estas condiciones |

Nota: el Loop es Feature ⇒ modo **Completo** con independencia de esta tabla.

## Riesgos

Los riesgos se numeran a continuación del último ID global en uso (RSK-062, en DESIGN-005) para no
colisionar con los existentes.

| ID | Riesgo | Severidad | Mitigación |
|----|----------|----------|----------|
| RSK-063 | La base de la rama de HIST-006 no está resuelta: HEAD está en `feature/hist-005-e1-observability` y la PR #9 (HIST-005) no consta mergeada; crear la rama desde `master` antes del merge deja `docs/operations/despliegue.md` en una versión anterior y puede generar conflictos en la edición de CA1 | Media | **Decisión confirmada en la aprobación del 2026-12-17:** la rama se crea desde `master` **tras mergear la PR #9**; el merge previo de HIST-005 queda como precondición de la tarea 1 del plan. Los cambios de CA1 localizan las filas por contenido, no por número de línea |
| RSK-064 | Esta sesión no tiene shell (`Permission denied: shell`): no se ejecutaron `date +%F`, `git` ni la consulta OSV; la rama, los commits y la PR dependen de la persona | Baja | Fecha 2026-12-17 tomada del entorno de la sesión (declarada en metadatos); comandos exactos de rama/commits/PR en el plan; Validation puede repetir las comprobaciones de CA1–CA3 y el estado del árbol |
| RSK-065 | La consulta de control OSV no se pudo ejecutar (`Permission denied: shell` para `curl`) y no hay salida registrada | Baja | El diseño no fija ni cambia versiones de plataforma, dependencias ni imágenes; precedentes RSK-045/RSK-059. Si se modificara el diseño para fijar o cambiar una versión, la aprobación quedaría condicionada a control + consulta objetivo y Security re-ejecutaría OSV. Comandos Windows en «Entorno sin shell y sin Docker» |
| RSK-066 | Editar metadatos de `ADR-002/003/004` y de la guía aprobados se interprete como cambio de diseño y exija Re-validación | Baja | Solo se añade la referencia de PR/rama (fila de metadatos, trazabilidad e historial); ninguna decisión, criterio, plan, riesgo ni aprobación cambia. Precedente: convalidación de la sincronización de REV-002 (2026-12-14). El registro se hace en DESIGN-006 (no se abre adenda en DESIGN-002); Documentation declara el cambio no sustantivo y Review lo verifica; ante duda de fondo, escala a Architecture |
| RSK-067 | El commit mezcle cambios ajenos presentes en el árbol de trabajo (precedente: `M docs/backlog/HIST-007.md` en VALIDATION-003/REVIEW-003) | Baja | `git add` explícito por ruta: `docs/design/DESIGN-006.md`, `docs/adr/ADR-007.md` (Architecture); `docs/adr/ADR-002.md docs/adr/ADR-003.md docs/adr/ADR-004.md docs/operations/despliegue.md` (Documentation). Nunca `git add -A`/`git add .`; `git status --porcelain` antes y después |
| RSK-068 | Algún commit de la historia use scope (`docs(HIST-006): …`) u otra forma fuera de `tipo: descripción`, o no cite HIST-006 (precedentes: VAL-004 y REV-001 de REVIEW-003/REVIEW-005) | Baja | Mensajes fijados en «CA2 — formato de los commits» (solo dos commits); verificación en Validation con `git log --format='%h %s' master..HEAD`; no se corrige con `rebase` sin confirmación humana |
| RSK-069 | Los informes históricos (`VALIDATION-002.md:11`, `SECURITY-002.md:10`, `DEPLOYMENT-002.md:12`) siguen diciendo «No existe PR» y un lector lo considere incumplimiento de CA1 | Baja | CA1 nombra cinco ficheros y no incluye los informes; son evidencia puntual de su fecha (Artifact Standard: se conservan). Se deja constancia en DESIGN-006, en el informe de Documentation y en el de Review; actualizarlos exigiría ampliar alcance |
| RSK-070 | CA1 se interprete como que debe eliminarse el registro histórico `feature/hist-002-deployment` de `DESIGN-002.md:765` | Baja | Se conserva: es el registro de la normalización, no una referencia vigente. CA1 se verifica sobre las referencias vigentes; si la persona exige su eliminación, lo indica como «aprobar con cambios» |
| RSK-071 | Sin Development, la Pull Request puede no abrirse antes de Review (el Entry Criteria de Review exige PR abierta) | Baja | Tarea explícita del plan: la persona publica la rama y abre la PR tras el commit de Documentation y antes de Validation (mismo patrón que DESIGN-005, RSK-061). Los agentes no hacen `git push` |
| RSK-072 | Equipo unipersonal: la revisión técnica de la PR y la decisión final de Review recaen en la misma persona que generó el cambio (precedentes EXC-004, EXC-010) | Media | Review redacta la excepción con controles compensatorios; la persona responsable la aprueba o rechaza en la decisión final. El agente no concede la excepción |

## Plan de implementación

| # | Tarea | Interviene |
|---|-------|------------|
| 1 | **Confirmar base y crear la rama** `feature/hist-006-pr-metadata` **desde `master` tras mergear la PR #9 (HIST-005)** (base confirmada en la aprobación del 2026-12-17; RSK-063). En este contenedor no hay shell: la ejecuta la persona (o un agente con shell): `git switch master && git pull --ff-only && git switch -c feature/hist-006-pr-metadata` | Persona (sin Development) |
| 2 | **Aprobar** DESIGN-006 y ADR-007 (estado del ADR → Aprobado; sección «Aprobación» de este DESIGN) | Persona responsable |
| 3 | **Commit de Architecture**: `git add docs/design/DESIGN-006.md docs/adr/ADR-007.md` y `git commit -m "docs: add DESIGN-006 and ADR-007 (HIST-006)"` | Architecture (commit de artefactos de diseño) |
| 4 | **CA1 en los ADR**: en `ADR-002.md`, `ADR-003.md` y `ADR-004.md`, sustituir la fila «Pull Request» de metadatos por la fila exacta de la sección «CA1 — cambios exactos» (añade la rama `feature/HIST-002-deployment` y la fecha de apertura). Solo esa línea por ADR; ninguna decisión cambia | Documentation |
| 5 | **CA1 en la guía de operación**: en `docs/operations/despliegue.md`, nueva fila «Pull Request» en metadatos, nueva fila en §11 Trazabilidad, entrada en Historial y fila «Fecha» → iteración 5 (fecha de la edición). Verificar además que `DESIGN-002.md:11` ya cumple y **no** modificarlo si cumple | Documentation |
| 6 | **Commit de Documentation**: `git add docs/adr/ADR-002.md docs/adr/ADR-003.md docs/adr/ADR-004.md docs/operations/despliegue.md` y `git commit -m "docs: sync PR 2 metadata in HIST-002 artifacts (HIST-006)"`. **No** incluir `docs/design/DESIGN-002.md` si no cambia | Documentation |
| 7 | **Publicar la rama y abrir la PR** vinculada a HIST-006 (descripción con HIST-006, DESIGN-006, ADR-007 y el alcance); apuntar el número de PR en los artefactos que proceda. Sin `git push` automático desde agentes | Persona (al no haber Development, Git Standard) |
| 8 | **Validation-006 (alcance documental)**: CA1 (`Select-String`/lectura de las 5 referencias), CA2 (`git log --format='%h %s'` del rango), CA3 (diff solo de metadatos; sin cambios en `backend/`, `frontend/`, Docker, Compose, configuración), diff acotado y árbol de trabajo. Cobertura, complejidad y duplicación: **N/A** (sin código nuevo o modificado). Regresión `mvn -B clean verify` **opcional** si hay shell (regla de métricas honestas: si no se ejecuta, se declara). Emite `VALIDATION-006` | Validation |
| 9 | **Security-006 (alcance documental)**: sin secretos, tokens, credenciales ni datos sensibles en el diff (solo URL pública `github.com/LuisMiguel/app-house/pull/2`); sin cambios de dependencias ni de configuración ⇒ OSV no aplica; cita la evidencia de persona si existe `docs/evidence/E0-HIST-006.md`. Emite `SECURITY-006` | Security |
| 10 | **DevOps-006 (alcance documental, Feature lo exige)**: confirma por diff que no cambia `Dockerfile`, `docker-compose.yml`, `.dockerignore`, `.env.example`, scripts, dependencias ni variables de entorno; **no ejecuta Docker**; health check y recuperación de HIST-002 siguen vigentes sin cambios. Emite `DEPLOYMENT-006` sin métricas de build/despliegue (no aplican; no se estiman) | DevOps |
| 11 | **Review-006**: coherencia entre DESIGN-006, ADR-007, artefactos editados y CA1–CA3; trazabilidad HIST-006 → DESIGN-006 → ADR-007 → commits/PR → informes; estado de REV-002 (cerrado en los cinco ficheros de CA1; informes históricos fuera de alcance) y de VAL-004 (prospectivo). Prepara recomendación y, si aplica, excepción de independencia de firma (RSK-072) | Review |
| 12 | **Decisión final de REVIEW-006** por la persona responsable; merge de la PR solo tras decisión Aprobado o Aprobado con observaciones | Persona responsable |

## Harness aplicables

| Harness | Aplica | Motivo si se omite |
|---------|--------|--------------------|
| Development Backend | **No** | Sin cambios de código (`feature.md`: se omite y se indica en el plan) |
| Development Frontend | **No** | Sin cambios de frontend |
| Validation | Sí (alcance documental) | CA1–CA3, formato de commits y diff acotado; cobertura/tests N/A sin código nuevo o modificado |
| Security | Sí (alcance documental) | Sin secretos en el diff; sin cambios de dependencias/configuración (OSV no aplica) |
| Documentation | Sí (**autoría**, antes de Validation — ADR-007) | Es quien redacta CA1 sobre ADR y guía operativa y verifica DESIGN-002 |
| DevOps | Sí (condicional en alcance; **obligatorio en Feature**, en modo documental) | Confirma que no cambia nada de operación; no ejecuta Docker ni emite métricas que no aplican |
| Review | Sí | Auditoría, trazabilidad y decisión final de la persona responsable |

## Trazabilidad

| Elemento | Referencia |
|---|---|
| Elemento de origen | `docs/backlog/HIST-006.md` (CA1–CA3) |
| Origen de los hallazgos | HIST-002: VAL-004 (`docs/reports/VALIDATION-002.md:261`); REV-001 y REV-002 (`docs/reports/REVIEW-002.md:87-88`) |
| Diseño | `docs/design/DESIGN-006.md` (este documento) |
| Decisión de desviación | `docs/adr/ADR-007.md` |
| Artefactos que se editan | `docs/adr/ADR-002.md`, `docs/adr/ADR-003.md`, `docs/adr/ADR-004.md`, `docs/operations/despliegue.md` |
| Artefacto verificado sin cambio | `docs/design/DESIGN-002.md:11` (PR #2 + `feature/HIST-002-deployment`) |
| Pull Request | #10 — https://github.com/LuisMiguel/app-house/pull/10 (`feature/hist-006-pr-metadata` → `master`) |
| Informes previstos | VALIDATION-006, SECURITY-006, DEPLOYMENT-006, REVIEW-006 |

## Aprobación

Aprobación obtenida de forma explícita por la persona responsable el 2026-12-17 (respuesta a la
solicitud de aprobación de este Harness):

| Responsable | Fecha | Resultado |
|-------------|--------|------------|
| Luis Miguel — Product Owner | 2026-12-17 | Aprobado |

Se aprueban DESIGN-006, ADR-007 y el plan (modo Completo). Aprobada además la base de rama:
`feature/hist-006-pr-metadata` se crea **desde `master` tras mergear la PR #9 (HIST-005)** (RSK-063).

## Control de iteraciones

| Iteración | Fecha | Cambio | Resultado |
|---|---|---|---|
| 1 | 2026-12-17 | Diseño inicial de HIST-006 en modo Completo: verificación del estado de los cinco ficheros de CA1 (DESIGN-002 ya conforme; ADR-002/003/004 sin rama; guía sin PR), edición mínima de metadatos, regla CA2 para commits, orden de Harness con Documentation adelantado (ADR-007), riesgos RSK-063 a RSK-072 | Aprobado (2026-12-17) — Luis Miguel, Product Owner |

## Sincronización de Documentation (2026-12-17)

Documentation ha sincronizado la documentación con lo implementado **sin alterar ninguna decisión
aprobada** (Re-validación de `governance.md`). No se abre iteración nueva: no cambia ninguna decisión,
criterio de aceptación, riesgo ni tarea del plan.

| Comprobación | Evidencia | Resultado |
|---|---|---|
| CA1 — ADR-002, ADR-003 y ADR-004 | `docs/adr/ADR-002.md:13`, `ADR-003.md:13`, `ADR-004.md:13` | Fila «Pull Request» con `#2`, URL, `feature/HIST-002-deployment` → `master` y fecha de apertura `2026-12-14`; ninguna otra línea cambia (diff de 1 línea por fichero) |
| CA1 — guía operativa | `docs/operations/despliegue.md:13`, `:717` y «Historial» (iteración 5) | Nueva fila «Pull Request» en metadatos, fila en §11 Trazabilidad, entrada en Historial y fila «Fecha» → iteración 5; sin cambios técnicos ni de decisiones |
| CA1 — DESIGN-002 | `docs/design/DESIGN-002.md:11` | Ya referenciaba PR #2 y `feature/HIST-002-deployment`; verificado y sin cambios |
| CA2 — formato de commits de HIST-006 | `1e5c61c docs: add DESIGN-006 and ADR-007 (HIST-006)` (Architecture); commit de Documentation `docs: sync PR 2 metadata in HIST-002 artifacts (HIST-006)` | Ambos con formato `tipo: descripción` sin scope y citando HIST-006 |
| CA3 — alcance | `git diff --stat master..HEAD -- backend frontend docker-compose.yml .env.example .gitignore .gitattributes` vacío; esta edición solo toca `docs/adr/ADR-002.md`, `ADR-003.md`, `ADR-004.md`, `docs/operations/despliegue.md` y este `DESIGN-006.md` | Sin cambios en código, artefactos de despliegue ni configuración; `DESIGN-002.md` no cambia; ninguna decisión, criterio, plan o riesgo se modifica |
| API / OpenAPI | `git diff --stat master..HEAD -- backend/src docs/api` vacío; `md5sum docs/api/openapi.json` = `c3196aa02e11cd2d91beefed626a049e` | La API no cambió: no se regenera el contrato (coherente con «APIs afectadas») |
| README | `backend/README.md` sin cambios; el cambio no altera API, comportamiento, configuración ni operación | No aplica: no hay contenido que actualizar en el README |
| Diagramas | Búsqueda de `*.puml`, `*.mmd`, `*.drawio` y `*.svg` en el repositorio | No existen diagramas que actualizar |
| Evidencia | No existe `docs/evidence/E0-HIST-006.md` ni `E1-HIST-006.md` | No aplica: sin Docker, build ni capturas que aportar (RSK-064) |
| Hallazgos abiertos previos | Sin iteración previa de Documentation para HIST-006; origen REV-002 (`docs/reports/REVIEW-002.md`) | REV-002 queda atendido en los cinco ficheros de CA1; los informes históricos `VALIDATION-002.md:11`, `SECURITY-002.md:10` y `DEPLOYMENT-002.md:12` no se tocan (RSK-069). REV-001 de `REVIEW-002` (cuerpo de la PR #2) no es criterio de HIST-006 |
| Desviación de base de rama | `git log --oneline master..HEAD` muestra los commits de HIST-005 antes del commit de Documentation y `master`/`origin/master` en `0e59b2f`; `1e5c61c` desciende de `a7375f6` (`feature/hist-005-e1-observability`), no de `master` | RSK-063/tarea 1 fijaban base desde `master` tras mergear PR #9. Documentation no reescribe ramas ni historial; se registra para Validation, Review y la persona responsable |
| Decisiones | Ninguna | No procede Re-validación: solo se añaden referencias de PR/rama |

### Sincronización de metadatos de PR (2026-12-17)

Atiende **VAL-002** (Baja, `VALIDATION-006`): se sustituye «Pendiente» por la referencia de la PR #10
en los metadatos de este diseño y de `ADR-007` y en la tabla «Trazabilidad» de este diseño.

| Fichero | Cambio |
|---|---|
| `DESIGN-006` | Metadato «Pull Request» (cabecera y «Trazabilidad») → `#10 — https://github.com/LuisMiguel/app-house/pull/10` (rama `feature/hist-006-pr-metadata` → `master`) |
| `ADR-007` | Metadato «Pull Request» → el mismo valor. Estado «Aprobado» y aprobación intactos |

Cambio **no sustantivo**: no altera decisiones, criterios de aceptación, riesgos, plan ni aprobación.
Su convalidación corresponde a la persona responsable en la decisión final de Review. La referencia en
`docs/operations/despliegue.md` corresponde a Documentation (fuera de este archivo).

### Sincronización de Documentation — iteración 2 (2026-12-17)

Segunda ejecución de Documentation sobre HIST-006 (Entry Criteria: DESIGN-006 y ADR-007 aprobados;
`VALIDATION-006` iteración 3, Aprobado; `SECURITY-006` iteración 2, Aprobado). No se abre iteración
nueva de Architecture ni cambia ninguna decisión, criterio, riesgo, plan ni aprobación.

| Comprobación | Evidencia | Resultado |
|---|---|---|
| Hallazgo previo que corresponde a Documentation | **VAL-002** (Baja, `VALIDATION-006`): referencias de la PR #10 como «Pendiente» en `DESIGN-006.md:11`, `:388` y `ADR-007.md:15`, y guía sin registrar la PR de HIST-006 | **Atendido en documentación.** La primera parte ya estaba corregida en `857aa68` (metadatos de `DESIGN-006` y `ADR-007` con la PR #10). En esta iteración se actualiza `docs/operations/despliegue.md` (metadatos, §11 Trazabilidad e Historial, iteración 6) para registrar la PR #10 y la rama `feature/hist-006-pr-metadata`, y se registra el estado de `VALIDATION-006` y `SECURITY-006`. El cierre formal de VAL-002 corresponde a Validation/Review |
| CA1 en los cinco ficheros | `ADR-002.md:13`, `ADR-003.md:13`, `ADR-004.md:13`, `docs/operations/despliegue.md` (metadatos y §11) y `DESIGN-002.md:11` | Sin cambios en la referencia de la PR #2 y `feature/HIST-002-deployment`; se conserva la fila «Pull Request» de cada ADR y la guía mantiene PR #2 y rama exacta. `DESIGN-002.md` no se modifica |
| CA2 en esta iteración | Commit de Documentation de esta iteración | `tipo: descripción` sin scope y citando `HIST-006`, conforme a la regla CA2 y al Git Standard |
| CA3 — alcance de esta iteración | `git diff --stat origin/master..HEAD -- backend frontend docker-compose.yml .env.example .gitignore .gitattributes docs/api` vacío; `docs/api/openapi.json` con `md5 c3196aa02e11cd2d91beefed626a049e` | Sin cambios de código, configuración, Docker, Compose ni OpenAPI; solo se añaden referencias de trazabilidad en `docs/operations/despliegue.md` y esta sección, sin alterar decisiones aprobadas |
| API / OpenAPI | `git diff --stat origin/master..HEAD -- backend/src docs/api` vacío; `md5sum docs/api/openapi.json` = `c3196aa02e11cd2d91beefed626a049e` | La API no cambió: no se regenera el contrato (coherente con «APIs afectadas») y no se arranca la aplicación |
| README | `backend/README.md` sin cambios en HIST-006; el cambio no altera API, comportamiento, configuración ni operación | No aplica: no hay contenido que actualizar en el README |
| Diagramas | Sin ficheros `*.puml`, `*.mmd`, `*.drawio` ni `*.svg` en el repositorio | No existen diagramas que actualizar |
| Evidencia de persona | No existe `docs/evidence/E0-HIST-006.md` ni `E1-HIST-006.md` | No aplica: sin Docker, build ni capturas que aportar (RSK-064) |
| Decisiones | Ninguna | No procede Re-validación: solo se añaden referencias de trazabilidad de la PR #10 y de los informes del Loop |

### Sincronización de Documentation — historial de iteraciones

| Iteración | Fecha | Disparador | Resultado |
|---|---|---|---|
| 1 | 2026-12-17 | Autoría de CA1 en `ADR-002/003/004` y `docs/operations/despliegue.md`; verificación de `DESIGN-002.md` | Atendidos REV-002 y CA1; sin cambios de decisión |
| 2 | 2026-12-17 | Re-ejecución tras `VALIDATION-006` iteración 3 (Aprobado) y `SECURITY-006` iteración 2 (Aprobado); estado de VAL-002 (Baja) | **Aprobado**: VAL-002 atendido en documentación (PR #10 registrada en la guía y en `DESIGN-006`/`ADR-007`); CA1–CA3 preservados; API/OpenAPI sin cambios; README y diagramas no aplican |
