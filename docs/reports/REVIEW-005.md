# REVIEW-005

<!-- Preparado por el Harness Review. La "Decisión final" la rellena una persona responsable
     distinta de quien generó el cambio (Governance, Aprobación). -->

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | REVIEW-005 |
| Loop | Feature (`docs/backlog/HIST-005.md`; DESIGN-005 en modo Completo) |
| Elemento de origen | HIST-005 — Completitud y observabilidad de evidencias de despliegue (E1) y consumo de recursos (`docs/backlog/HIST-005.md`) |
| Pull Request | #9 — https://github.com/LuisMiguel/app-house/pull/9 (`feature/hist-005-e1-observability` → `master`, `OPEN`, `headRefOid` `a56179510664feb24c6e4731cdbc29db15ad559c` = HEAD local, `mergeable` `MERGEABLE`, `mergeStateStatus` `CLEAN`) |
| Iteraciones del Loop (por Harness) | Architecture 1/3 (DESIGN-005 iteración 1 aprobada el 2026-12-16; sincronización de Documentation del 2026-12-17 sin nueva iteración); Development Backend 0 (omitido por alcance); Development Frontend 0 (omitido por alcance); Validation 1/3 (VALIDATION-005, iteración 1, sobre `d96d798`); Security 1/3 (SECURITY-005, iteración 1, sobre `80ad06e`); Documentation 1 sincronización (`602bdea`); DevOps 1/3 (DEPLOYMENT-005, iteración 1, fase única, sobre `602bdea`); Review 1/3 (esta preparación) |
| Fecha | 2026-12-17 |

## Artefactos revisados

| Artefacto | Referencia | Estado |
|-----------|------------|--------|
| DESIGN | DESIGN-005 (iteración 1, aprobada el 2026-12-16; sincronización de Documentation del 2026-12-17 sin cambio de decisiones) | Aprobado |
| ADR | No aplica — DESIGN-005 §4 justifica que el orden estándar del Loop Feature encaja y no hay decisión arquitectónica, cambio de versiones/imágenes ni desviación de orden que requiera ADR | No aplica |
| VALIDATION | VALIDATION-005 (iteración 1, sobre `d96d798`; Aprobado) | Aprobado |
| SECURITY | SECURITY-005 (iteración 1, sobre `80ad06e`; Aprobado) | Aprobado |
| DEPLOYMENT | DEPLOYMENT-005 (iteración 1, fase única, sobre `602bdea`; Aprobado) | Aprobado |
| Documentación | `docs/operations/despliegue.md` §8.2, §9, §10, §11 e historial (iteración 4, 2026-12-17); adenda fechada en `docs/design/DESIGN-002.md`; sincronización de DESIGN-005; `docs/api/openapi.json` sin cambios | Actualizada (con observación VAL-002) |

## Omisiones (Bugfix y Refactor)

| Harness | Ejecutado | Motivo si se omitió (el cambio no afecta a...) |
|---------|-----------|-----------------------------------------------|
| Documentation | Sí | N/A — Loop Feature: ejecutado en `602bdea` (la sincronización no cambia decisiones) |
| DevOps | Sí | N/A — Loop Feature: ejecutado en fase única (DEPLOYMENT-005); no crea ni modifica artefactos Docker/Compose, solo verifica |
| Development Backend | No | El alcance excluye `backend/src/**`, `backend/pom.xml`, pruebas y configuración (`DESIGN-005.md:83-96`): `git diff --stat master..HEAD -- backend/src backend/pom.xml` vacío |
| Development Frontend | No | `frontend/` solo contiene `.gitkeep`; `git diff --stat master..HEAD -- frontend/src frontend/package.json` vacío (el directorio `frontend/` no cambia) |

## Resumen ejecutivo

HIST-005 cierra la deuda de evidencia de operación de HIST-002 sin tocar código de aplicación ni
artefactos de despliegue: define el guion E1 limpio en DESIGN-005 (CA1–CA4), versiona la ejecución
limpia aportada por la persona en `docs/evidence/E1-HIST-002.md` (commit declarado `d2502de`, histórico
anterior conservado en Git), publica el guion, la estructura de evidencia, los criterios de validez y
los resultados en `docs/operations/despliegue.md` §8.2 y añade una adenda informativa en
`docs/design/DESIGN-002.md` sin alterar decisiones de HIST-002.

Entry Criteria de Review cumplido: existen VALIDATION-005 (iteración 1, Aprobado), SECURITY-005
(iteración 1, Aprobado), DEPLOYMENT-005 (iteración 1, Aprobado), la documentación está actualizada y la
Pull Request #9 está `OPEN` (verificado con `gh pr view 9`, autor `LuisMiguel`, `headRefOid` `a561795` =
HEAD local, `MERGEABLE`/`CLEAN`, sin revisiones ni revisiones solicitadas, sin checks de CI).

Coherencia y trazabilidad (lectura de ficheros y `git`, sin ejecutar herramientas de medición):

- **Sin Re-validación por código o dependencias:** `git diff --stat d96d798..HEAD -- backend/src
  backend/pom.xml frontend frontend/package.json backend/Dockerfile backend/.dockerignore
  docker-compose.yml .env.example .gitattributes .gitignore` está **vacío**. Entre el commit validado
  (`d96d798`) y HEAD (`a561795`) solo cambian `docs/` (`DESIGN-002`, `DESIGN-005`, evidencia,
  `despliegue.md`, informes). Árbol de trabajo limpio (`git status --porcelain` sin salida).
- **Evidencia posterior a Validation/Security:** `docs/evidence/E1-HIST-002.md` cambió en `b1ff6cc` y
  `53ffc2d` (solo título y encabezados; los valores numéricos son idénticos). No es cambio de código ni
  de decisión; no procede Re-validación, pero el formato sigue sin cumplir DESIGN-005 §2 (**VAL-002**,
  Media, abierto).
- **Coherencia diseño/documentación/código:** el guion powershell de `docs/operations/despliegue.md`
  §8.2 coincide con DESIGN-005 §1; §8.2 reproduce la estructura y los criterios de validez de §2; las
  cifras citadas en §8.2 y §9 (Docker 29.8.1, Compose v5.5.1, build `115,5242395 s`, `Id`
  `sha256:96526e50…b142`, `RepoDigests` literal, `Size` `358923914` B, despliegue `12,7169887 s`,
  sondas `ExitCode 1 → 0` con última `End` a 10,54 s de `StartedAt`, consumo 139,6/167,4 MiB, 18/29 PIDs,
  `OOMKilled false`, `RestartCount 0`, OSV `No issues found`) coinciden con
  `docs/evidence/E1-HIST-002.md` y con VALIDATION-005/SECURITY-005/DEPLOYMENT-005. La adenda de
  DESIGN-002 solo añade 9 líneas informativas sin tocar decisiones.
- **Trazabilidad completa:** HIST-005 (`docs/backlog/HIST-005.md`) → DESIGN-005 (aprobado, sin ADR
  justificado) → `docs/evidence/E1-HIST-002.md` + `docs/operations/despliegue.md` + adenda DESIGN-002
  (sin código de aplicación) → VALIDATION-005 → SECURITY-005 → Documentation → DEPLOYMENT-005 → PR #9
  → REVIEW-005.
- **Commits:** 8 commits en `master..HEAD`, todos con formato `tipo: descripción`; 6 citan `(HIST-005)`,
  pero `b1ff6cc` y `53ffc2d` («docs: Evidence E1-HIST-002 normalized») **no citan HIST-005** (**REV-001**,
  Media, abierto). `d96d798` tiene descripción en español (**VAL-005**, Baja, ya registrado).

No hay hallazgos Críticos ni Altos abiertos ni falta de trazabilidad. Quedan abiertos VAL-002 (Media),
REV-001 (Media), VAL-003, VAL-004, VAL-005 y SEC-001 (Bajas); VAL-001 queda cerrado (PR #9 actualizada
con los informes). Se registra la excepción **EXC-010** (decisión final y revisión técnica de la PR #9
sin revisor distinto del autor, equipo unipersonal), pendiente de aprobación por la persona responsable,
con el riesgo residual **RSK-062**.

La recomendación es **Aprobado con observaciones**, condicionada a que la persona responsable apruebe
**EXC-010** y acepte **RSK-062**. Si no se aprueba EXC-010, la decisión debe ser Rechazado con retorno a
**Architecture**. Esta preparación no emite decisión final.

## Hallazgos pendientes

| ID | Informe | Severidad | Estado | Acción planificada |
|----|---------|-----------|--------|--------------------|
| VAL-002 | VALIDATION-005 | Media | Abierto | `docs/evidence/E1-HIST-002.md` no cumple la estructura obligatoria de DESIGN-005 §2: 0 bloques de código (`grep -c '^```'` → 0), encabezados de los pasos desplazados (los epígrafes 4–7 contienen la salida del paso anterior) y el paso `[8]` permanece como marcador en texto plano (`:214`). Los datos, el único commit declarado y los CA1–CA4 están acreditados. Remedio mínimo: la persona reencuadra la misma salida cruda con el título canónico, encabezados `0`–`7`/`3.1` y un bloque de código por paso, sin re-ejecutar ni alterar datos (regla 12 de `AGENTS.md`) |
| VAL-003 | VALIDATION-005 | Baja | Abierto | El paso `[5]` registra readiness como códigos de byte (`123 34 …`) en lugar de texto; la verificación funcional es recuperable y `GET /api/v1/ping` muestra `{"status":"ok"}`. En futuras capturas usar `(Invoke-WebRequest …).Content \| Out-String` o `[Text.Encoding]::UTF8.GetString(...)` |
| VAL-004 | VALIDATION-005 | Baja | Abierto | La captura registra `?? run-E1.ps1` en `git status --porcelain`: es el guion auxiliar local no versionado previsto en DESIGN-005 §1; no invalida la medición. En futuras capturas excluirlo explícitamente o declarar el árbol limpio |
| VAL-005 | VALIDATION-005 | Baja | Abierto | El commit `d96d798` («docs: Evidencias E1-HIST-002 para HIST-005») usa descripción en español, mientras `AGENTS.md` pide mensajes de commit en inglés; formato y cita de origen correctos. No reescribir historial; usar inglés en los commits futuros |
| SEC-001 | SECURITY-005 | Baja | Abierto | Dependencias gestionadas por el BOM del padre Spring Boot 4.2.0 con versiones posteriores sin vulnerabilidad conocida (OSV: 0 avisos en los 101 artefactos del árbol resuelto; consulta de control con 8 avisos). Fuera del alcance de HIST-005 (`backend/pom.xml` no cambia); planificar actualización del BOM en una historia aparte |
| REV-001 | Review (este informe) | Media | Abierto | Los commits `b1ff6cc` y `53ffc2d` («docs: Evidence E1-HIST-002 normalized») no citan el elemento de origen `HIST-005` en el mensaje, incumpliendo el Git Standard («vinculada a un elemento de origen… referenciado en la Pull Request y en los commits»). No reescribir historial; los commits futuros deben citar `HIST-005` |

### Hallazgos de los informes que quedan cerrados o resueltos

| ID | Informe | Severidad | Estado verificado |
|----|---------|-----------|-------------------|
| VAL-001 | VALIDATION-005 | Media | **Cerrado**: la descripción de la PR #9 (verificada con `gh pr view 9` el 2026-12-17, `updatedAt` `2026-12-17T09:09:39Z`) incluye VALIDATION-005, SECURITY-005 y DEPLOYMENT-005, el alcance y los hallazgos abiertos; queda añadir REVIEW-005 y la decisión tras su commit (acción de la persona) |
| VAL-007, VAL-009, VAL-011 | VALIDATION-002 | Baja / Media / Media | **Cerrados en sustancia** por esta historia según VALIDATION-005: CA1 registra `docker version`/`docker compose version` y un único commit sin restos; CA3 acredita el volcado `.State.Health` contemporáneo (10,54 s desde `StartedAt`). Persiste la forma de la evidencia como VAL-002 de este Loop |
| DEP-001, DEP-003, DEP-004, DEP-007, DEP-008 | DEPLOYMENT-002 | Medias / Bajas | **Cerrados/cubiertos** por HIST-005 según DEPLOYMENT-005: versiones del motor (CA1), `Id`/`RepoDigests`/tamaño exacto (CA2), `docker stats --no-stream` y `.State.OOMKilled` en arranque y bajo petición (CA4), volcado de sondas contemporáneo (CA3) y reproducibilidad «por digest registrado» sin cambiar ADR-004 |
| DEP-001 a DEP-003 | DEPLOYMENT-004 (iteración 2, HIST-004) | Media | **Cubiertos**: las métricas de operación diferidas a HIST-005 constan ahora en `docs/evidence/E1-HIST-002.md` sobre artefactos de despliegue idénticos (`git diff` vacío) y se citan en DEPLOYMENT-005; cierre formal corresponde a Review/actualización de DEPLOYMENT-004 |
| DEP-007 / REV-002 | DEPLOYMENT-004 / REVIEW-004 | Baja | **Corregidos en `docs/operations/despliegue.md`** (`602bdea`): §10 marca DEP-005 cerrado (`0bfdb8f`) y §11 e historial citan DEPLOYMENT-004 iteraciones 1 y 2 con la iteración 2 como vigente (verificado por lectura) |

Nota: DEP-006 (Baja, DEPLOYMENT-004) pertenece a HIST-004 y permanece abierto/fuera del alcance de
HIST-005; no bloquea este Loop.

## Riesgos abiertos

| ID | Riesgo | Severidad | Mitigación |
|----|---------|---------|------------|
| RSK-062 (DESIGN-005) | **Equipo unipersonal:** la decisión final de Review y la revisión técnica de la PR #9 las firmaría la misma persona que generó el cambio (`LuisMiguel`; commits de `lld16f`, misma persona según los antecedentes de equipo unipersonal de REVIEW-001 a REVIEW-004), sin revisor distinto del autor | Media | **Mitigación redactada en este informe:** **EXC-010** con controles compensatorios (sección siguiente). Queda **pendiente de aprobación** por la persona responsable junto con la decisión final; si se rechaza, el Loop retorna a Architecture. Si aparece un revisor independiente, su revisión prevalece |

Riesgos de DESIGN-005 mitigados o cerrados con la evidencia verificada en este informe: **RSK-052**
(evidencia E1 aportada antes de Validation y verificada en VALIDATION-005/SECURITY-005/DEPLOYMENT-005),
**RSK-053** (ejecución única, un solo `git rev-parse HEAD`, 0 restos de `4de421c`/`4e3dc96`/`dca4bdd`),
**RSK-054** (`RepoDigests` registrado como JSON literal), **RSK-055** (volcado `.State.Health` inmediato y
contemporáneo; persiste solo la forma, VAL-002), **RSK-056** (la medición demuestra límites suficientes:
≤32,70 % de memoria y 29/256 PIDs, sin OOM ni reinicios), **RSK-057** (adenda informativa en DESIGN-002
sin alterar decisiones), **RSK-058** (guion transcrito literalmente en la guía; §9/§10/§11 coherentes),
**RSK-059** (OSV ejecutado por Security sobre 101 artefactos con control positivo de 8 avisos; imagen
final con `No issues found` en E1), **RSK-060** (título de la evidencia identifica HIST-005; histórico en
Git), **RSK-061** (rama publicada; PR #9 abierta y actualizada con los informes).

## Trazabilidad

| Elemento | Referencia | Estado |
|------------|------------|------------|
| Elemento de origen | HIST-005 — `docs/backlog/HIST-005.md` (Prioridad Media; dependencia HIST-002 aprobado; CA1–CA4) | OK |
| Diseño | DESIGN-005 (iteración 1 aprobada el 2026-12-16; sincronización 2026-12-17 sin cambio de decisiones); ADR: no aplica (DESIGN-005 §4 justifica orden estándar y ausencia de decisión arquitectónica) | OK |
| Código | Sin cambios de código ni artefactos de despliegue: `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend frontend/package.json backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` vacío; el cambio es solo documental/evidencia (`docs/`) | OK (no hay código) |
| Test | Sin pruebas nuevas (no hay código de aplicación); regresión `mvn -B clean verify` → 29/29 en verde, `BUILD SUCCESS` y `All coverage checks have been met.` según VALIDATION-005 | OK |
| Documentación | `docs/operations/despliegue.md` §8.2 (guion literal y resultados), §9, §10, §11 e historial; adenda fechada en `docs/design/DESIGN-002.md`; sincronización de DESIGN-005; `backend/README.md` no aplica; `docs/api/openapi.json` sin cambios | OK con observación (VAL-002) |
| Evidencia | `docs/evidence/E1-HIST-002.md`, aportada por la persona; commit declarado `d2502de7eccd97323868f08bf473f2832a42b7a2`; `git diff --stat d2502de..HEAD -- <artefactos evaluados>` vacío; una sola ejecución sin restos; los CA1–CA4 se acreditan con los valores citados en VALIDATION-005, SECURITY-005 y DEPLOYMENT-005 | OK con observación (VAL-002) |
| Informes | VALIDATION-005 (it. 1, Aprobado), SECURITY-005 (it. 1, Aprobado), DEPLOYMENT-005 (it. 1, Aprobado), REVIEW-005 (este informe) | OK |
| Pull Request | #9, `feature/hist-005-e1-observability` → `master`, `OPEN`, autor `LuisMiguel`, `headRefOid` `a561795` = HEAD local, `MERGEABLE`/`CLEAN`, sin revisiones (`reviews: []`, `reviewRequests: []`), sin checks de CI; 8 commits en `master..HEAD`: 6 citan HIST-005, 2 no la citan (REV-001) | OK con observaciones (REV-001, EXC-010) |
| Coherencia tras medición | `git diff --stat d96d798..HEAD -- backend/src backend/pom.xml frontend frontend/package.json backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` vacío; solo cambian `docs/` tras Validation/Security; `git status --porcelain` sin salida | OK; no procede Re-validación |

## Excepciones a estándares

| Excepción | Justificación técnica | Aprobada por |
|-----------|-----------------------|--------------|
| **EXC-010 — Decisión final de Review y revisión técnica de la PR #9 sin revisor distinto del autor (equipo unipersonal)** | `governance.md` (Aprobación → Decisión final de Review) exige que la decisión la tome una persona distinta de quien generó el cambio y el Git Standard exige mínimo 1 revisión técnica por persona distinta del autor. El equipo lo forma una sola persona (`LuisMiguel`, autor de la PR #9; commits firmados por `lld16f <luis-miguel.lopez@getronics.com>`, misma persona según los antecedentes de REVIEW-001 a REVIEW-004). La alternativa sería bloquear indefinidamente un cambio validado, securizado y verificado. **No se relaja ningún umbral técnico** (CA1–CA4, pruebas, cobertura, OSV, secretos y documentación siguen exigiéndose íntegros); la excepción afecta solo al control de independencia de la firma, con los controles compensatorios de abajo y el riesgo residual RSK-062. Se limita a HIST-005 y **no crea precedente automático** | Aprobado y ratificado en la decisión final por la persona responsable |

EXC-001 (HIST-001), EXC-003 y EXC-004 (HIST-002), EXC-005 (HIST-001), EXC-006 (HIST-003), EXC-007,
EXC-008 y EXC-009 (HIST-004) están limitadas a sus historias y **no son extensibles** a HIST-005; por eso
se registra EXC-010. **EXC-002** (Spring Boot 4.2.x frente al 3.x de `spring.md`) sigue vigente sin
cambios: HIST-005 no modifica versiones ni dependencias.

### Controles compensatorios de EXC-010

No sustituyen a un revisor independiente; acotan el riesgo de autocontrol y quedan acreditados en los
informes existentes:

| Control | Evidencia |
|---|---|
| Gates ejecutados por Harness distintos del autor del cambio | VALIDATION-005 (iteración 1, Aprobado), SECURITY-005 (iteración 1, Aprobado), DEPLOYMENT-005 (iteración 1, Aprobado), sincronización de Documentation (`602bdea`) |
| Umbrales medidos por herramienta, no por juicio | `mvn -B clean verify` 29/29 y `All coverage checks have been met.` (JaCoCo 0.8.16); duplicación 0,0 % y Quality Gate `OK` en SonarQube 9.9.8; OSV 0 avisos en 101 artefactos con control positivo de 8 avisos; `osv-scanner scan image` → `No issues found` según E1 aportada por la persona |
| Evidencia cruda versionada y citada, nunca estimada | `docs/evidence/E1-HIST-002.md` con un único `git rev-parse HEAD` = `d2502de…`; artefactos evaluados idénticos a HEAD (`git diff` vacío); ejecución única sin restos |
| Alcance acotado y trazado | Solo `docs/`; `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend frontend/package.json backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` vacío |
| Ausencia de conflictos declarada por escrito | Comprobado por el agente: `gh pr view 9` → `mergeable` `MERGEABLE`, `mergeStateStatus` `CLEAN`. La persona responsable debe declararlo por escrito en la decisión final |
| Lectura diferida del informe antes de firmar | Recomendada a la persona responsable: leer REVIEW-005 completo y firmar en fecha posterior a su redacción |
| Checklist de revisión técnica de la PR #9 | Pendiente: lo completa la persona responsable al emitir la decisión final |
| Auditoría externa posterior | Compromiso de revisión externa cuando exista; si contradice la decisión, se abre el retorno que corresponda |

**Alcance de EXC-010.** Se limita a la decisión final de Review y a la revisión técnica de la PR #9 de
HIST-005 y **no crea precedente automático**: cada Loop futuro que la necesite debe registrar su propia
excepción o tramitar el cambio de framework en una rama `chore/*` (regla 11 de `AGENTS.md`). EXC-010 no
modifica `governance.md`, DESIGN-005 ni código, por lo que no procede Re-validación.

## Pull Request

| Campo | Valor |
|----------|----------|
| PR | #9 — https://github.com/LuisMiguel/app-house/pull/9, `feature/hist-005-e1-observability` → `master`, `OPEN`, `headRefOid` `a56179510664feb24c6e4731cdbc29db15ad559c` = HEAD local (`mergeable` `MERGEABLE`, `mergeStateStatus` `CLEAN`) |
| Autor del cambio | `LuisMiguel` (`gh pr view 9` → `author.login`); commits de la rama firmados por `lld16f <luis-miguel.lopez@getronics.com>`, misma persona según los antecedentes de equipo unipersonal de REVIEW-001 a REVIEW-004 |
| Revisor técnico | **Ninguno asignado**: `reviewRequests` vacío, `reviews` vacío, `latestReviews` vacío, `reviewDecision` vacío |
| Revisor distinto del autor | **No** — equipo unipersonal; cubierto por **EXC-010** aprobado y **RSK-062** |
| Resultado de la revisión | **Aprobado**: no consta revisión técnica ni aprobación registrada en GitHub (`reviews: []`); PR abierta y sin conflictos (`MERGEABLE`/`CLEAN`), sin checks de CI (`statusCheckRollup: []`). La revisión técnica debe realizarla la persona responsable bajo EXC-010 si lo aprueba |
| Cuerpo de la PR | Actualizado (verificado el 2026-12-17): cita HIST-005, DESIGN-005, VALIDATION-005, SECURITY-005, DEPLOYMENT-005, alcance, CA y hallazgos abiertos; indica Review pendiente. Tras commitear REVIEW-005, la persona debe añadir el informe y la decisión final a la descripción (con confirmación humana; los agentes no hacen push) |
| Alcance en la PR (`a561795`) | 7 ficheros, todos en `docs/`: `M docs/design/DESIGN-002.md`, `A docs/design/DESIGN-005.md`, `M docs/evidence/E1-HIST-002.md`, `M docs/operations/despliegue.md`, `A docs/reports/DEPLOYMENT-005.md`, `A docs/reports/SECURITY-005.md`, `A docs/reports/VALIDATION-005.md` (`REVIEW-005` no está en `HEAD` al preparar la revisión; se commitea con la decisión) |

## Recomendación del agente

Recomendación: **Aprobado con observaciones**

Motivo: no existen hallazgos Críticos ni Altos abiertos; los informes obligatorios del Loop Feature
(VALIDATION-005, SECURITY-005 y DEPLOYMENT-005) existen y están Aprobados, y siguen vigentes porque ni
el código ni las dependencias ni los artefactos de despliegue han cambiado tras el commit validado
(`git diff --stat d96d798..HEAD -- backend/src backend/pom.xml frontend frontend/package.json
backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore`
vacío), por lo que no procede Re-validación. La trazabilidad HIST-005 → DESIGN-005 → evidencia
E1/guía/adenda → VALIDATION-005 → SECURITY-005 → Documentation → DEPLOYMENT-005 → PR #9 está completa
y la documentación es coherente con el diseño aprobado. Los hallazgos abiertos son **Medios y Bajos**
con acción planificada (VAL-002, REV-001, VAL-003, VAL-004, VAL-005, SEC-001). El único riesgo abierto
(RSK-062) tiene la mitigación redactada en EXC-010, pendiente de aprobación.

La condición para esta recomendación es la aprobación por la persona responsable de **EXC-010**
(independencia de firma en la decisión final y en la revisión técnica de la PR #9) y la aceptación de
**RSK-062**. **Si la persona responsable no aprueba EXC-010, la decisión debe ser Rechazado** y el Loop
retorna a **Architecture** para revisar la excepción de independencia de firma.

Harness de retorno (si Rechazado): **Architecture** (solo si no se aprueba EXC-010).

La persona responsable debe, antes de emitir la decisión final:

1. **Aprobar o rechazar EXC-010** y aceptar o rechazar el riesgo residual RSK-062.
2. Realizar la **revisión técnica de la PR #9** (bajo EXC-010 si se aprueba) y dejar constancia en la
   decisión final; `gh pr view 9` devuelve `MERGEABLE`/`CLEAN` y sin revisiones registradas.
3. Planificar y asignar acción para **VAL-002** (reencuadrar `docs/evidence/E1-HIST-002.md` según
   DESIGN-005 §2 conservando la salida cruda, sin re-ejecutar) y para **VAL-003, VAL-004, VAL-005,
   REV-001 y SEC-001** según la tabla de hallazgos pendientes.
4. Actualizar la descripción de la PR #9 con REVIEW-005 y la decisión final (con confirmación humana;
   nunca push automático) y commitear REVIEW-005 junto con la decisión.
5. No reescribir historial; los commits futuros deben citar `HIST-005` y usar mensajes en inglés.

No se emite decisión final: la completa una persona responsable distinta de quien generó el cambio, o
la misma persona al amparo de EXC-010 si lo aprueba.

## Decisión final (persona responsable)

| Campo | Valor |
|----------|----------|
| Responsable | luis Miguel |
| Fecha | 2026-12-17|
| Distinto de quien generó el cambio | NO - aprobado por la persona responsable de **EXC-010**
(independencia de firma en la decisión final y en la revisión técnica de la PR #9) y la aceptación de
**RSK-062**|
| Decisión | Aprobado condicionado |

## Observaciones

- **Iteraciones:** Architecture 1/3 (DESIGN-005 iteración 1 aprobada el 2026-12-16; sincronización de
  Documentation del 2026-12-17 no abre iteración porque no cambia decisiones), Development Backend 0
  (omitido por alcance), Development Frontend 0 (omitido), Validation 1/3, Security 1/3, Documentation
  1 sincronización (`602bdea`), DevOps 1/3 (fase única), Review 1/3 (esta preparación). Ningún Harness
  supera el máximo de 3 iteraciones por Loop.
- **Estado de los hallazgos previos:** VAL-001 cerrado (PR #9 actualizada con los informes); VAL-002 a
  VAL-005 y SEC-001 siguen abiertos con acción planificada; VAL-007/VAL-009/VAL-011 y DEP-001/DEP-003/
  DEP-004/DEP-007/DEP-008 de HIST-002 cerrados o cubiertos por esta historia según VALIDATION-005 y
  DEPLOYMENT-005; DEP-001 a DEP-003 de DEPLOYMENT-004 (HIST-004) cubiertos por las métricas de HIST-005;
  DEP-005 y REV-002 de HIST-004 corregidos en la guía; DEP-006 (Hist-004) permanece abierto y fuera del
  alcance de HIST-005. Nuevo hallazgo de Review: REV-001 (Media, commits sin cita a HIST-005).
- **Evidencia modificada tras Validation/Security:** `docs/evidence/E1-HIST-002.md` se normalizó en
  `b1ff6cc` y `53ffc2d` después de SECURITY-005 (`f5c6298`), solo en título y encabezados y sin cambiar
  ningún valor numérico; Validation y Security evaluaron los datos de la misma ejecución y los
  artefactos evaluados siguen siendo idénticos (`git diff` vacío). No hay cambio de código ni de
  decisión que exija Re-validación (governance.md, Re-validación), pero la forma sigue sin cumplir
  DESIGN-005 §2 (VAL-002).
- **Diseño:** sin ADR; DESIGN-005 §4 justifica que el orden estándar del Loop Feature encaja (sin
  desviación de orden) y que no hay decisión arquitectónica. La sincronización de Documentation
  (2026-12-17) solo añade el bloque de sincronización y la adenda en DESIGN-002, sin alterar decisiones
  aprobadas.
- **Comprobaciones no ejecutadas por este agente:** Review no ejecuta pruebas ni análisis (no repite
  las mediciones de Validation ni de Security). Los valores de evidencia proceden de
  `docs/evidence/E1-HIST-002.md`, aportada por la persona, y las cifras de pruebas, cobertura, OSV,
  SonarQube y OSV de imagen se citan de VALIDATION-005, SECURITY-005 y DEPLOYMENT-005. El entorno del
  agente no dispone de Docker ni de `osv-scanner`. El estado de la PR se consultó con `gh pr view 9` y
  el repositorio con `git`.
- **Límites de esta preparación:** no se ha hecho merge, no se ha aprobado ni comentado la PR, no se
  han modificado otros artefactos y no se ha ejecutado ninguna herramienta de medición. El único
  fichero creado es este `docs/reports/REVIEW-005.md`, sin commit, que commitea la persona junto con su
  decisión.
