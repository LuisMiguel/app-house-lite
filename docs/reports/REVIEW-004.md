# REVIEW-004

<!-- Preparado por el Harness Review. La "Decisión final" la rellena una persona responsable
     distinta de quien generó el cambio (Governance, Aprobación). -->

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | REVIEW-004 |
| Loop | Feature (`docs/backlog/HIST-004.md`; DESIGN-004 en modo Completo) |
| Elemento de origen | HIST-004 — Endurecimiento de contexto Docker y trazabilidad de evidencia E0-bis (`docs/backlog/HIST-004.md`) |
| Pull Request | #8 — https://github.com/LuisMiguel/app-house/pull/8 (`feature/hist-004-dockerignore-e0-bis` → `master`, `OPEN`, `headRefOid` `4fe7cbf3681ce5768a1db1ffcf2d81a938cf39ce` = HEAD local) |
| Iteraciones del Loop (por Harness) | Architecture 2 (DESIGN-004 iteración 1 aprobada el 2026-12-15 e iteración 2 aprobada el 2026-12-16; sincronizaciones convalidadas); Development Backend 0 (omitido por alcance); Development Frontend 0 (omitido por alcance); DevOps Fase A (preparación de ADR-006, sin informe); Validation 1 (VALIDATION-004, iteración 1); Security 1 (SECURITY-004, iteración 1); Documentation 1 sincronización (`5566738`, `1128442`); DevOps Fase B 2 (DEPLOYMENT-004, iteración 1 Aprobado e iteración 2 Rechazado); Review 1 (esta preparación) |
| Fecha | 2026-12-16 |

## Artefactos revisados

| Artefacto | Referencia | Estado |
|-----------|------------|--------|
| DESIGN | DESIGN-004 (iteración 1 aprobada el 2026-12-15; iteración 2 aprobada el 2026-12-16; sincronizaciones de PR y de Documentation convalidadas) | Aprobado |
| ADR | ADR-006 (Aprobado el 2026-12-15; notas de estado convalidadas el 2026-12-16) | Aprobado |
| VALIDATION | VALIDATION-004 (iteración 1, sobre `f0d9595`) | Aprobado |
| SECURITY | SECURITY-004 (iteración 1, sobre `5f755a7`, artefactos evaluados idénticos a `6f85ba7`) | Aprobado |
| DEPLOYMENT | DEPLOYMENT-004 (iteración 1 Aprobado; **iteración 2 Rechazado** sobre `0bfdb8f`, con DEP-001 a DEP-003 en excepción propuesta EXC-008) | Rechazado en su iteración vigente; excepción aprobada |
| Documentación | `docs/operations/despliegue.md` (§8.1, §8, §10, §11 e historial 2026-12-16); `backend/README.md` (no aplica); `docs/api/openapi.json` sin cambios; sincronización de DESIGN-004 y ADR-006 | Actualizada (con observaciones: DEP-007 / REV-002) |

## Omisiones (Bugfix y Refactor)

| Harness | Ejecutado | Motivo si se omitió (el cambio no afecta a...) |
|---------|-----------|-----------------------------------------------|
| Documentation | Sí | N/A — Loop Feature: ejecutado (`5566738`, `1128442`) |
| DevOps | Sí | N/A — Loop Feature: ejecutado en dos fases (ADR-006); Fase A versionó `backend/.dockerignore` y abrió la PR #8; Fase B emitió DEPLOYMENT-004. Obligatorio porque el cambio toca un artefacto Docker (`.dockerignore`) |
| Development Backend | No | No se modifica código de aplicación, `backend/pom.xml`, tests ni configuración: `git diff --stat master..HEAD -- backend/src backend/pom.xml` vacío; `backend/.dockerignore` es artefacto de despliegue (ADR-002/ADR-006) |
| Development Frontend | No | `frontend/` solo contiene `.gitkeep`; `git diff --stat master..HEAD -- frontend/src frontend/package.json` vacío |

## Resumen ejecutivo

HIST-004 es un cambio mínimo y sin código de aplicación: añade las reglas `.env` y `*.env` a
`backend/.dockerignore` (CA1, defensa en profundidad del contexto de build), estandariza y versiona
la evidencia E0-bis aportada por la persona en `docs/evidence/E0-HIST-004.md` (commit declarado
`6f85ba7c262f9ad312d182a45877e443410ce22a`, build `BUILD SUCCESS` sin `FromAsCasing`, imagen runtime
endurecida `sha256:3faae240…c56ab172` de `358923777` bytes, `osv-scanner scan image` → `No issues
found`), sincroniza `docs/operations/despliegue.md` con el guion E0-bis literal de DESIGN-004 §2, y
formaliza el orden de Harness con DevOps en dos fases en ADR-006.

Entry Criteria de Review cumplido: existen VALIDATION-004 (Aprobado, iteración 1), SECURITY-004
(Aprobado, iteración 1), DEPLOYMENT-004 (presente; su iteración 2 es Rechazado por DEP-001 a DEP-003,
todos Media en **excepción propuesta**) y la documentación actualizada; la Pull Request #8 está
`OPEN` (verificado con `gh pr view 8`), autor `LuisMiguel`, rama publicada con upstream
`origin/feature/hist-004-dockerignore-e0-bis` y `headRefOid` igual al HEAD local `4fe7cbf`.

Coherencia y trazabilidad (lectura de ficheros y `git`, sin ejecutar herramientas de medición):

- CA1: `backend/.dockerignore:12-14` contiene el comentario y las reglas `.env` y `*.env`, conserva
  las 10 reglas previas (líneas 1-10) y el final de línea LF declarado en `.gitattributes`.
- CA2/CA3: la evidencia E0 (`docs/evidence/E0-HIST-004.md`, versionada en `0bfdb8f`) declara
  `git rev-parse HEAD` = `6f85ba7…`, no contiene `FromAsCasing` y termina en `No issues found`
  (línea 6789); `git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore
  docker-compose.yml .env.example .gitattributes .gitignore backend/pom.xml backend/src frontend`
  está **vacío** (verificado en esta revisión): los artefactos evaluados no difieren de `HEAD`.
- Sin Re-validación por cambio de código ni de dependencias: `git diff --stat f0d9595..HEAD --
  backend/src backend/pom.xml frontend/src frontend/package.json` está **vacío** (commit validado
  `f0d9595` → HEAD `4fe7cbf`); los únicos cambios posteriores son `docs/`.
- Cadena de trazabilidad completa: HIST-004 (`docs/backlog/HIST-004.md`, CA1-CA3) → DESIGN-004
  (iteraciones 1 y 2 aprobadas) → ADR-006 (aprobado) → `backend/.dockerignore` / documentación /
  evidencia → VALIDATION-004 → SECURITY-004 → DEPLOYMENT-004 → PR #8 → REVIEW-004.
- Los 12 commits de `master..HEAD` cumplen `tipo: descripción` y citan HIST-004; el árbol de trabajo
  está limpio (`git status --porcelain` sin salida).

No hay hallazgos Críticos ni Altos abiertos ni falta de trazabilidad. Quedan abiertos un hallazgo
Medio de Validation ya resuelto operativamente (VAL-001), dos Bajos de forma de la evidencia
(VAL-002/VAL-003, mismo asunto que DEP-006), un Bajo de dependencias fuera de alcance (SEC-001), los
tres Medios de DevOps en **excepción propuesta** (DEP-001 a DEP-003) y un Bajo documental (DEP-007),
más dos hallazgos de Review (REV-001, Medio, descripción de la PR sin actualizar con los informes;
REV-002, Bajo, la guía aún cita DEPLOYMENT-004 en su iteración 1). La iteración 2 de DEPLOYMENT-004 es
**Rechazado** justamente por DEP-001 a DEP-003, cuya única vía de cierre es la aprobación de la
excepción EXC-008 por la persona responsable en la decisión final; si no se aprueba, el Loop retorna a
Architecture (RSK-050).

Excepciones registradas en este informe, **aprobadas en la decisión final**:
**EXC-007** (orden no estándar del Loop con DevOps en dos fases, ADR-006; desviación de orden real ya
registrada: Fase B se ejecutó antes de Documentation), **EXC-008** (exclusión de las mediciones E1 en
HIST-004, diferidas a HIST-005) y **EXC-009** (decisión final y revisión técnica de la PR #8 sin
revisor distinto del autor, equipo unipersonal; riesgo residual RSK-051). EXC-001 a EXC-006 están
limitadas a HIST-001, HIST-002 y HIST-003 y no son extensibles a HIST-004.

La recomendación es **Aprobado con observaciones**, condicionada a que la persona responsable apruebe
las tres excepciones y acepte los riesgos residuales RSK-043 y RSK-051; si no aprueba EXC-008, la
decisión debe ser Rechazado con retorno a Architecture. Esta preparación no emite decisión final.

## Hallazgos pendientes

| ID | Informe | Severidad | Estado | Acción planificada |
|----|---------|-----------|--------|--------------------|
| VAL-002 | VALIDATION-004 | Baja | Abierto | `docs/evidence/E0-HIST-004.md` no incluye encabezado de fecha explícito (verificado: línea 1 solo `# E0 HIST-004 (salida cruda aportada por la persona)`; la fecha es inferible del build). Añadir encabezado de fecha en futuras capturas; no afecta a CA2/CA3. Mismo asunto que DEP-006 |
| VAL-003 | VALIDATION-004 | Baja | Abierto | La evidencia arrastra ruido de formato: registro PowerShell `NativeCommandError` en la cabecera del build, `?? docs/evidence/E0-HIST-004.md` en el `git status --porcelain` de la captura y espacios finales/CRLF; `git diff --check master..HEAD` reporta `trailing whitespace` únicamente en `docs/evidence/E0-HIST-004.md` (verificado). No altera ningún resultado ni CA; evitarlo en futuras capturas sin reescribir el texto aportado por la persona (regla 12). Mismo asunto que DEP-006 |
| SEC-001 | SECURITY-004 | Baja | Abierto | Dependencias gestionadas por el BOM del padre Spring Boot 4.2.0 con versiones posteriores sin vulnerabilidad conocida (OSV: 0 avisos en los 101 artefactos del árbol resuelto). Actualizar el BOM en una historia aparte; fuera del alcance de HIST-004 (DESIGN-004 excluye `pom.xml`) |
| DEP-001 | DEPLOYMENT-004 (iteración 2) | Media | Abierto — **EXC-008 aprobada** en la decisión final (mediciones diferidas a HIST-005) | Tiempo de build no medido (no existe `E1-HIST-004.md`; E0 no incluye cronometraje). Medir con `Measure-Command { docker build --no-cache --target runtime -t app-house-backend:runtime-hardened ./backend }` o `time …` en HIST-005 |
| DEP-002 | DEPLOYMENT-004 (iteración 2) | Media | Abierto — excepción propuesta **EXC-008**, aprobado | Tiempo de despliegue no medido. Aprobar EXC-008 y medir `docker compose down --remove-orphans` + `docker compose up -d --wait` en HIST-005 |
| DEP-003 | DEPLOYMENT-004 (iteración 2) | Media | Abierto — excepción propuesta **EXC-008**, aprobado | Versiones del motor Docker/Compose y consumo de CPU/memoria no medidos (`docker version`, `docker compose version`, `docker stats --no-stream app-house-backend-1`). Aprobar EXC-008 y medirlos en HIST-005 |
| DEP-006 | DEPLOYMENT-004 (iteración 2) | Baja | Abierto | Calidad de forma de la evidencia E0 (sin encabezado de fecha, ruido de PowerShell, CRLF/espacios finales, `??` del propio fichero). No afecta a CA2/CA3; remedio en futuras capturas. Mismo asunto que VAL-002 y VAL-003 |
| DEP-007 | DEPLOYMENT-004 (iteración 2) | Baja | Abierto | `docs/operations/despliegue.md:415-419` sigue registrando DEP-005/DEP-006 «Abiertos» y pide commitear/descartar el cambio de `E0-HIST-004.md`, cuando ya se commiteó en `0bfdb8f` y el árbol está limpio (verificado). Corresponde a **Documentation**: actualizar el texto a DEP-005 cerrado sin tocar decisiones |
| REV-001 | Review (este informe) | Media | resuelto por la persona responsable el 2026-12-16 | El cuerpo de la PR #8 (verificado con `gh pr view 8`) sigue diciendo «Pendientes: SECURITY-004, Documentation, DEPLOYMENT-004 (DevOps Fase B), REVIEW-004» y «guion E0-bis estandarizado (pendiente de Documentation)», cuando SECURITY-004, Documentation y DEPLOYMENT-004 (iteraciones 1 y 2) ya se emitieron. El Git Standard exige actualizar la PR con los informes de cada Harness posterior. Completar la descripción (y reflejar el Rechazado de DEPLOYMENT-004 iteración 2 y la excepción propuesta) con confirmación humana; los agentes no hacen push ni comentan la PR |
| REV-002 | Review (este informe) | Baja | Abierto | Las referencias históricas a `DEPLOYMENT-004` en la sincronización de Documentation citan solo la iteración 1 (Aprobado): `docs/operations/despliegue.md:16,439` (§«Informes de referencia» y §11), `DESIGN-004.md:443` (tabla «Sincronización de Documentation») y `ADR-006.md:166` (§«Estado de verificación (sincronización de Documentation, 2026-12-16)»). La iteración 2 vigente (Rechazado, 2026-12-16, con DEP-001 a DEP-003 en excepción propuesta) sí está recogida en `DESIGN-004.md:400,462` («Adenda de retorno de DevOps Fase B (2026-12-16) — iteración 2») y en `ADR-006.md:184-199` («Retorno de DevOps Fase B y decisión de alcance (2026-12-16)»). Actualizar las referencias históricas de la guía y, si procede, añadir nota de estado en las entradas de DESIGN-004/ADR-006 para que no se lean como estado vigente, sin alterar decisiones aprobadas. Relacionado con DEP-007 |

### Hallazgos de los informes que quedan cerrados o resueltos

| ID | Informe | Severidad | Estado verificado |
|----|---------|-----------|-------------------|
| VAL-001 | VALIDATION-004 | Media | **Cerrado**: la rama `feature/hist-004-dockerignore-e0-bis` tiene upstream `origin/feature/hist-004-dockerignore-e0-bis` (`git branch -vv`) y existe la PR #8 `OPEN` (`gh pr view 8`); DESIGN-004:11 y ADR-006:13 la referencian (sincronización `34d5403`) |
| DEP-004 | DEPLOYMENT-004 (iteración 2) | Media | **Cerrado**: `docs/operations/despliegue.md` §8.1 (líneas 306-349) transcribe literalmente el guion de DESIGN-004 §2 con los cuatro criterios de validez; §8 registra Id `sha256:3faae240…` y `358923777` bytes; §10 documenta `.env`/`*.env` y el estado de SEC-003 y VAL-006/SEC-002; §11 e historial (2026-12-16) actualizados (verificado por lectura) |
| DEP-005 | DEPLOYMENT-004 (iteración 2) | Baja | **Cerrado**: el cambio de `docs/evidence/E0-HIST-004.md` quedó commiteado en `0bfdb8f` (`docs: Evidences HIST-004 normalizado`); `git status --porcelain` sin salida |
| SEC-002 y SEC-003 (heredados de SECURITY-002) | SECURITY-002 | Baja | **Cerrados en SECURITY-004**: E0 declara commit `6f85ba7…`, sin `FromAsCasing`, `No issues found`; `backend/.dockerignore:12-14` excluye `.env` y `*.env` |
| VAL-006 y DEP-006 heredados de VALIDATION-002 / DEPLOYMENT-002 | VALIDATION-002 / DEPLOYMENT-002 | Baja | **Cerrados en DEPLOYMENT-004 (iteración 2) y VALIDATION-004**: E0-bis con commit declarado y `Dockerfile` versionado con `AS build` (línea 9) y `AS runtime` (línea 23). No confundir con el DEP-006 nuevo de DEPLOYMENT-004 (forma de la evidencia, abierto) |
| DEP-005 heredado de DEPLOYMENT-002 | DEPLOYMENT-002 | Baja | **Cerrado en DEPLOYMENT-004 (iteración 2)**: `.dockerignore` con `.env`/`*.env`. No confundir con el DEP-005 nuevo de DEPLOYMENT-004 (cambio no versionado, cerrado) |

## Riesgos abiertos

| ID | Riesgo | Severidad | Mitigación |
|----|---------|-----------|------------|
| RSK-043 (DESIGN-004) | Las reglas `.env`/`*.env` de `.dockerignore` se limitan a la raíz del contexto y podrían no cubrir un `*.env` anidado o excluir en el futuro un fichero legítimo | Baja | **Riesgo residual aceptado por el diseño aprobado**: hoy no existe ningún `*.env` en `backend/` y el contexto es `./backend`; si se requiere `**/*.env` se decide en una historia nueva. Security lo registró como riesgo aceptado por diseño; no requiere acción en HIST-004 |
| RSK-050 (DESIGN-004) | La exclusión aprobada de las mediciones E1 (DEP-001 a DEP-003, Media) deja métricas de operación sin medir y el Loop no puede cerrarse si Review no aprueba la excepción | Media | **Mitigación aplicada por la persona responsable**: EXC-008 aprobada en la decisión final (mediciones diferidas a HIST-005). Si se rechaza, el Loop retorna a **Architecture** para ampliar el alcance con `docs/evidence/E1-HIST-004.md` y re-ejecutar los Harness afectados (RSK-050). Mitigación parcial: DEPLOYMENT-004 acredita el Quality Gate material de DevOps (sin secretos, health check, recuperación, reproducibilidad) |
| RSK-051 (nuevo en Review) | **Autocertificación**: si la persona responsable (única del equipo y autora del cambio) firma la revisión técnica de la PR #8 y la decisión final, un error de criterio o un defecto no detectado podría pasar al merge sin contrapeso humano | Media | **Mitigación redactada en este informe**: **EXC-009** con controles compensatorios (gates por Harness distintos, umbrales medidos por herramienta, evidencia cruda versionada, alcance mínimo sin código de aplicación, checklist de revisión y lectura diferida); si aparece un revisor independiente su revisión prevalece. Riesgo **aceptado** por la persona responsable junto con la decisión final |

Riesgos de DESIGN-004 mitigados o cerrados con la evidencia verificada en este informe:
**RSK-040** (E0-bis aportada en `docs/evidence/E0-HIST-004.md`, versionada en `0bfdb8f`),
**RSK-041** (commit declarado `6f85ba7…`; `git diff --stat 6f85ba7..HEAD -- backend/Dockerfile
backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/pom.xml
backend/src frontend` vacío, verificado), **RSK-042** (`FromAsCasing` ausente; `Dockerfile`
versionado con `AS build`/`AS runtime`), **RSK-044** (`No issues found` en E0 línea 6789; CA3),
**RSK-045** (SECURITY-004 ejecutó OSV `querybatch` sobre 101 artefactos con consulta de control
positiva de 8 avisos), **RSK-046** (orden en dos fases formalizado en ADR-006; desviación de orden
registrada y convalidada), **RSK-047** (la guía transcribe literalmente el guion de DESIGN-004 §2 y
sus cuatro criterios), **RSK-049** (PR #8 abierta y publicada). **RSK-048** queda recogido en
EXC-009/RSK-051.

## Trazabilidad

| Elemento | Referencia | Estado |
|------------|------------|--------|
| Elemento de origen | HIST-004 — `docs/backlog/HIST-004.md` (Prioridad Baja; dependencia HIST-002 aprobada; CA1-CA3) | OK |
| Diseño | DESIGN-004 (iteración 1 aprobada el 2026-12-15; iteración 2 aprobada el 2026-12-16); ADR-006 (Aprobado el 2026-12-15; notas convalidadas el 2026-12-16) | OK |
| Código | `backend/.dockerignore:12-14` (reglas `.env` y `*.env`; sin cambios en `backend/src`, `backend/pom.xml`, `backend/Dockerfile`, `docker-compose.yml`, `.env.example`, `.gitattributes`, `.gitignore` ni `frontend/`) | OK |
| Test | Sin pruebas nuevas de aplicación (no hay código de aplicación); regresión `mvn -B clean verify` → 29/29 en verde según VALIDATION-004; `git diff --stat f0d9595..HEAD -- backend/src backend/pom.xml` vacío | OK |
| Documentación | `docs/operations/despliegue.md` §8.1, §8, §10, §11 e historial (2026-12-16); `backend/README.md` no aplica (sin cambio de API ni de comportamiento); `docs/api/openapi.json` sin cambios; sincronización de DESIGN-004/ADR-006 | OK con observaciones (DEP-007, REV-002) |
| Evidencia | `docs/evidence/E0-HIST-004.md`, versionada en `0bfdb8f`, aportada por la persona; commit declarado `6f85ba7…`; commit revisado/HEAD de la rama `4fe7cbf`; artefactos evaluados idénticos (`git diff --stat 6f85ba7..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore backend/pom.xml backend/src frontend` vacío) | OK |
| Informes | VALIDATION-004 (iteración 1, Aprobado), SECURITY-004 (iteración 1, Aprobado), DEPLOYMENT-004 (iteración 2, Rechazado; DEP-001 a DEP-003 en excepción propuesta EXC-008), REVIEW-004 (este informe) | OK con excepción aprobada en la decisión final (EXC-008) |
| Pull Request | #8, `feature/hist-004-dockerignore-e0-bis` → `master`, `OPEN`, autor `LuisMiguel`, `headRefOid` `4fe7cbf3681ce5768a1db1ffcf2d81a938cf39ce` = HEAD local; 12 commits `master..HEAD`, todos `tipo: descripción` y citan HIST-004 | OK con observación (REV-001) |
| Coherencia tras medición | `git diff --stat f0d9595..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío (sin cambios de código ni dependencias tras Validation/Security); `git status --porcelain` sin salida | OK; no procede Re-validación |

## Excepciones a estándares

| Excepción | Justificación técnica | Aprobada por |
|-----------|-----------------------|--------------|
| **EXC-007 — Orden no estándar del Loop Feature: DevOps en dos fases (ADR-006)** | El Loop Feature fija Development → Validation → Security → Documentation → DevOps → Review. HIST-004 no modifica código de aplicación (Development omitido) y su único artefacto operativo es `backend/.dockerignore`, que autoriza DevOps (ADR-002). Con el orden literal, Validation y Security revisarían un `.dockerignore` inexistente y DevOps no cumpliría su Entry Criteria («Validation Report y Security Report sin bloqueos»). ADR-006 adopta Fase A (autoría + PR, sin informe) antes de Validation y Fase B (verificación y DEPLOYMENT-004) tras Documentation. Es una desviación de **orden de ejecución**, no de responsabilidades, umbrales ni gates. En la práctica la Fase B se ejecutó antes de la sincronización de Documentation (desviación de orden registrada en DESIGN-004 y ADR-006, convalidada el 2026-12-16); DEPLOYMENT-004 iteración 2 evaluó la guía ya sincronizada | **Aprobada** en la decisión final por Luis Miguel — Product Owner (2026-12-16); ratifica ADR-006 (aprobado el 2026-12-15) |
| **EXC-008 — Exclusión de las mediciones E1 en HIST-004 (DEP-001 a DEP-003, Media)** | No existe `docs/evidence/E1-HIST-004.md`: las métricas de operación (tiempo de build, tiempo de despliegue, versiones del motor y consumo de recursos) no están medidas. DESIGN-004 (iteraciones 1 y 2 aprobadas el 2026-12-15 y 2026-12-16) excluye expresamente nuevas mediciones E1 de este alcance y las difiere a HIST-005. CA1-CA3 no exigen E1 y el Quality Gate material de DevOps se cumple (sin secretos, health check, recuperación, reproducibilidad verificada con E0). La excepción cubre solo las métricas de operación, no relaja ningún umbral de calidad, seguridad ni CA | **Aprobada** en la decisión final por Luis Miguel — Product Owner (2026-12-16); mediciones diferidas a HIST-005 |
| **EXC-009 — Decisión final de Review y revisión técnica de la PR #8 sin revisor distinto del autor (equipo unipersonal)** | `governance.md` (Aprobación → Decisión final de Review) exige que la decisión la tome una persona distinta de quien generó el cambio y el Git Standard exige mínimo 1 revisión técnica por persona distinta del autor. El equipo lo forma una sola persona (`LuisMiguel`, autor de la PR #8; commits firmados por `lld16f <luis-miguel.lopez@getronics.com>`, misma persona). La alternativa sería bloquear indefinidamente un cambio validado, securizado y verificado. **No se relaja ningún umbral técnico**; la excepción afecta solo al control de independencia de la firma, con los controles compensatorios de abajo y el riesgo residual RSK-051. Se limita a HIST-004 y **no crea precedente automático** | **Aprobada** en la decisión final por Luis Miguel — Product Owner (2026-12-16); controles compensatorios y RSK-051 aceptado |

EXC-001 (HIST-001), EXC-002 (Spring Boot 4.2.x; sigue vigente sin cambios), EXC-003 (HIST-002),
EXC-004 (HIST-002), EXC-005 (HIST-001) y EXC-006 (HIST-003) están limitadas a sus historias y **no son
extensibles** a HIST-004; por eso se registran excepciones propias.

### Controles compensatorios de EXC-009

No sustituyen a un revisor independiente; acotan el riesgo de autocontrol y quedan acreditados en los
informes existentes:

| Control | Evidencia |
|---|---|
| Gates ejecutados por Harness distintos del autor del cambio | VALIDATION-004 (iteración 1, Aprobado), SECURITY-004 (iteración 1, Aprobado), DEPLOYMENT-004 (iteraciones 1 y 2), sincronización de Documentation (`5566738`, `1128442`) |
| Umbrales medidos por herramienta, no por juicio | `mvn -B clean verify` 29/29 y `All coverage checks have been met.` (JaCoCo 0.8.16); duplicación 0,0 % y Quality Gate `OK` en SonarQube 9.9.8; OSV 0 avisos en 101 artefactos con control positivo de 8 avisos; `osv-scanner scan image` → `No issues found` según E0 aportado por la persona |
| Evidencia cruda versionada y citada, nunca estimada | `docs/evidence/E0-HIST-004.md` (commit `0bfdb8f`) con `git rev-parse HEAD` = `6f85ba7…`; artefactos evaluados idénticos a `HEAD` |
| Alcance acotado y trazado | Solo `backend/.dockerignore` (2 reglas) y `docs/`; `git diff --stat master..HEAD -- backend/Dockerfile docker-compose.yml .env.example .gitattributes .gitignore backend/src backend/pom.xml frontend` vacío; `git diff --stat f0d9595..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío |
| Ausencia de conflictos declarada por escrito | **Comprobado y declarado por la persona responsable** en la decisión final (2026-12-16); sin conflictos. |
| Lectura diferida del informe antes de firmar | Recomendada a la persona responsable: leer REVIEW-004 completo y firmar en fecha posterior a su redacción |
| Checklist de revisión técnica de la PR #8 | Completado por la persona responsable (2026-12-16; sección «Decisión final») |
| Auditoría externa posterior | Compromiso de revisión externa cuando exista; si contradice la decisión, se abre el retorno que corresponda |

**Alcance de EXC-009.** Se limita a la decisión final de Review y a la revisión técnica de la PR #8 de
HIST-004 y **no crea precedente automático**: cada Loop futuro que la necesite debe registrar su propia
excepción o tramitar el cambio de framework en una rama `chore/*` (regla 11 de `AGENTS.md`). EXC-009
no modifica `governance.md`, DESIGN-004, ADR-006 ni código, por lo que no procede Re-validación.

## Pull Request

| Campo | Valor |
|----------|----------|
| PR | #8 — https://github.com/LuisMiguel/app-house/pull/8, `feature/hist-004-dockerignore-e0-bis` → `master`, `OPEN`, `headRefOid` `4fe7cbf3681ce5768a1db1ffcf2d81a938cf39ce` = HEAD local |
| Autor del cambio | `LuisMiguel` (`gh pr view 8` → `author.login`); commits de la rama firmados por `lld16f <luis-miguel.lopez@getronics.com>`, misma persona según los antecedentes de equipo unipersonal de REVIEW-001/REVIEW-002/REVIEW-003 |
| Revisor técnico | **Ninguno asignado**: `reviewRequests` vacío, `reviews` vacío, `latestReviews` vacío, `reviewDecision` vacío |
| Revisor distinto del autor | **No** — equipo unipersonal; cubierto por **EXC-009** (aprobada en la decisión final) y **RSK-051** |
| Resultado de la revisión | Revisión técnica realizada por la persona responsable bajo EXC-009; checklist completado; PR OPEN; estado de conflictos comprobado; sin checks de CI reportados. |
| Cuerpo de la PR | Referencia HIST-004, DESIGN-004, ADR-006, alcance y CA1-CA3; **desactualizado** (REV-001): no cita SECURITY-004, DEPLOYMENT-004, VALIDATION-004 actualizado ni REVIEW-004 |
| Alcance en la PR (`4fe7cbf`) | 8 ficheros: `M backend/.dockerignore`, `A docs/adr/ADR-006.md`, `A docs/design/DESIGN-004.md`, `A docs/evidence/E0-HIST-004.md`, `M docs/operations/despliegue.md`, `A docs/reports/DEPLOYMENT-004.md`, `A docs/reports/SECURITY-004.md`, `A docs/reports/VALIDATION-004.md` (`REVIEW-004` no está en `HEAD` al preparar la revisión; se commitea con la decisión) |

## Recomendación del agente

Recomendación: **Aprobado con observaciones**

Motivo: no existen hallazgos Críticos ni Altos abiertos; los informes obligatorios del Loop Feature
(VALIDATION-004, SECURITY-004 y DEPLOYMENT-004) existen, y los aprobados de Validation y Security
siguen vigentes porque ni el código ni las dependencias han cambiado tras el commit validado
(`git diff --stat f0d9595..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json`
vacío), por lo que no procede Re-validación. La trazabilidad HIST-004 → DESIGN-004 → ADR-006 →
`backend/.dockerignore`/documentación/evidencia → VALIDATION-004 → SECURITY-004 → DEPLOYMENT-004 →
PR #8 está completa y la documentación es coherente con el diseño. Los hallazgos abiertos son **Medios
y Bajos** con acción planificada (VAL-002, VAL-003, SEC-001, DEP-001 a DEP-003, DEP-006, DEP-007,
REV-001, REV-002).

La condición para esta recomendación es la aprobación por la persona responsable de **EXC-007**
(orden en dos fases), **EXC-008** (mediciones E1 diferidas a HIST-005, que cubre DEP-001 a DEP-003 y el
Rechazado de la iteración 2 de DEPLOYMENT-004) y **EXC-009** (independencia de firma, con RSK-051), y
la aceptación de RSK-043 y RSK-051. **Si la persona responsable no aprueba EXC-008, la decisión debe
ser Rechazado** y el Loop retorna a **Architecture** para incorporar `docs/evidence/E1-HIST-004.md`
al alcance y re-ejecutar los Harness afectados (RSK-050).

La persona responsable debe, antes de emitir la decisión final:

1. **Aprobar o rechazar EXC-007, EXC-008 y EXC-009** y aceptar o rechazar los riesgos residuales
   RSK-043 y RSK-051.
2. Realizar la **revisión técnica de la PR #8** (bajo EXC-009) y comprobar el estado de conflictos,
   que `gh pr view 8` devuelve como `UNKNOWN`.
3. Resolver **REV-001**: actualizar la descripción de la PR #8 con SECURITY-004, DEPLOYMENT-004
   (iteraciones 1 y 2), Documentation y REVIEW-004, y reflejar la excepción propuesta (con confirmación
   humana; nunca push automático).
4. Resolver **DEP-007 / REV-002**: sincronizar `docs/operations/despliegue.md:415-419` (DEP-005
   cerrado) y la referencia a DEPLOYMENT-004 iteración 2 en la guía y en la trazabilidad de
   DESIGN-004/ADR-006, sin alterar decisiones aprobadas.
5. Planificar en HIST-005 las mediciones de **DEP-001, DEP-002, DEP-003** y en futuras capturas el
   encabezado de fecha y formato limpio (**VAL-002, VAL-003, DEP-006**); planificar en historia aparte
   la actualización del BOM (**SEC-001**). No se estiman ni sustituyen por estimaciones.
6. No reescribir historial; mantener los commits ya conformes con `tipo: descripción` citando HIST-004.

Harness de retorno (si Rechazado): **Architecture** (solo si no se aprueba EXC-008: ampliar el alcance
con `docs/evidence/E1-HIST-004.md` y re-ejecutar Validation, Security, Documentation y DevOps; ver
RSK-050). Un rechazo de EXC-007 o EXC-009 también devolvería el Loop a Architecture para revisar la
excepción de orden o de independencia de firma.

No se emite decisión final: la completa una persona responsable distinta de quien generó el cambio, o
la misma persona al amparo de EXC-009 si la aprueba.

## Decisión final (persona responsable)

| Campo | Valor |
|----------|----------|
| Responsable | Luis Miguel |
| Fecha | 2026-12-16 |
| Distinto de quien generó el cambio | **No** — equipo unipersonal; amparado en **EXC-009** (aprobada en esta decisión), al igual que **EXC-007** y **EXC-008**, y con **RSK-043** y **RSK-051** aceptados |
| Decisión | Aprobado con observaciones  |

> **Checklist de revisión técnica de la PR #8** (control compensatorio de EXC-009; marcar tras
> comprobar realmente la PR, no de memoria):
>
> - [X] El diff `master..HEAD` se limita a `backend/.dockerignore` (2 reglas) y a `docs/`; sin cambios
>       en `backend/src`, `backend/pom.xml`, `backend/Dockerfile`, `docker-compose.yml`, `.env.example`,
>       `.gitattributes`, `.gitignore` ni `frontend/`.
> - [X] `backend/.dockerignore:12-14` contiene las reglas `.env` y `*.env` y conserva las 10 reglas
>       previas y LF.
> - [X] `docs/evidence/E0-HIST-004.md` declara `git rev-parse HEAD` = `6f85ba7…` y `No issues found`,
>       sin `FromAsCasing`; commit declarado y HEAD coherentes con los artefactos revisados.
> - [x] `docs/operations/despliegue.md` §8.1 transcribe literalmente el guion E0-bis y sus criterios.
> - [x] Sin secretos ni `.env` versionados; `docs/evidence/E0-HIST-004.md` aportado por la persona y
>       citado sin estimar.
> - [x] Trazabilidad HIST-004 → DESIGN-004 (it. 2) → ADR-006 → artefactos/evidencia → VALIDATION-004,
>       SECURITY-004, DEPLOYMENT-004 → PR #8 → REVIEW-004.
> - [x] Excepciones EXC-007, EXC-008 y EXC-009 aprobadas o rechazadas explícitamente; RSK-043 y
>       RSK-051 aceptados o rechazados.
> - [x] Estado de conflictos de la PR comprobado y sin conflictos (`mergeable` distinto de
>       `CONFLICTING`).
> - [x] Descripción de la PR #8 actualizada con todos los informes (REV-001).
> - [x] DEP-007 / REV-002 corregidos o con acción planificada asignada.

## Observaciones

- **Iteraciones:** Architecture 2/3 (iteración 1 aprobada el 2026-12-15; iteración 2 aprobada el
  2026-12-16; sincronizaciones convalidadas), Development Backend 0 (omitido por alcance),
  Development Frontend 0 (omitido), Validation 1/3, Security 1/3, Documentation 1 sincronización,
  DevOps Fase B 2/3 (iteración 1 Aprobado, iteración 2 Rechazado), Review 1/3. Ningún Harness supera
  el máximo de 3 iteraciones por Loop.
- **Estado de los hallazgos previos:** VAL-001 queda cerrado (PR #8 abierta y rama publicada);
  DEP-004 y DEP-005 de DEPLOYMENT-004 (iteración 2) cerrados; SEC-002, SEC-003, VAL-006 y DEP-005/DEP-006
  heredados de HIST-002 cerrados según SECURITY-004 y DEPLOYMENT-004 (iteración 2). Siguen abiertos
  VAL-002, VAL-003, SEC-001, DEP-001 a DEP-003, DEP-006 y DEP-007, más los nuevos REV-001 y REV-002.
- **Desviación de orden de ejecución:** la Fase B de DevOps se ejecutó antes de la sincronización de
  Documentation (`9a97fed`), mientras ADR-006 y DESIGN-004 §4 sitúan Documentation antes de la Fase B.
  Está registrada y convalidada por la persona responsable el 2026-12-16 como desviación de orden no
  sustantiva; no invalida decisiones. Se evalúa dentro de EXC-007.
- **Comprobaciones no ejecutadas por este agente:** Review no ejecuta pruebas ni análisis (no repite
  las mediciones de Validation ni de Security). Los valores de E0 proceden de la evidencia aportada
  por la persona; las cifras de pruebas, cobertura, OSV, SonarQube y OSV de imagen se citan de
  VALIDATION-004, SECURITY-004 y DEPLOYMENT-004. El entorno del agente no dispone de Docker ni de
  `osv-scanner`. El estado de la PR se consultó con `gh pr view 8` y el repositorio con `git`.
- **Límites de esta preparación:** no se ha hecho merge, no se ha aprobado ni comentado la PR, no se
  han modificado otros artefactos y no se ha ejecutado ninguna herramienta de medición. El único
  fichero creado es este `docs/reports/REVIEW-004.md`, sin commit, que commitea la persona junto con
  su decisión.
