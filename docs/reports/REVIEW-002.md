# REVIEW-002

<!-- Preparado por el Harness Review. La "Decisión final" la rellena una persona responsable
     distinta de quien generó el cambio (Governance, Aprobación). -->

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | REVIEW-002 |
| Loop | Feature (`docs/backlog/HIST-002.md` da origen a un requisito funcional; DESIGN-002 en modo Completo) |
| Elemento de origen | HIST-002 — Despliegue del backend (`docs/backlog/HIST-002.md`) |
| Pull Request | #2 — https://github.com/LuisMiguel/app-house/pull/2 (rama `feature/HIST-002-deployment` → `master`) |
| Iteraciones del Loop (por Harness) | Architecture 8 (DESIGN-002, iteraciones 1-8; máximo de 3 superado con escalado y aprobación humana registrada en cada iteración) + convalidación de adenda 2026-12-14; Development Backend 0 (no aplica: sin cambios en `backend/src` ni `backend/pom.xml`); Development Frontend 0 (no aplica); Validation 3 (límite de 3 alcanzado); Security 1; Documentation 2 sincronizaciones (2026-12-13 y 2026-12-14); DevOps Fase A (autoría) + Fase B (DEPLOYMENT-002, iteración 1); Review 1 (esta preparación) |
| Fecha | 2026-12-14 |
| Commit revisado | `a25a3b6a719eb5f4a989a71d58fc9a03bd809d07` (`a25a3b6 chore(HIST-002): sacar AGENTS.md de la rama`), HEAD de la rama y `headRefOid` de la PR |

## Artefactos revisados

| Artefacto | Referencia | Estado |
|-----------|------------|--------|
| DESIGN | DESIGN-002 (iteración 8, aprobada el 2026-12-13; adenda de sincronización convalidada por la persona el 2026-12-14) | Aprobado |
| ADR | ADR-002 (orden no estándar de Harness) y ADR-004 (imagen runtime endurecida y criterio OSV), aprobados el 2026-12-11; ADR-003 marcado como sustituido por ADR-004 | Aprobado |
| VALIDATION | VALIDATION-002 (iteración 3, última) | Aprobado |
| SECURITY | SECURITY-002 (iteración 1, última) | Aprobado |
| DEPLOYMENT | DEPLOYMENT-002 (iteración 1, última; Fase B) | Aprobado |
| Documentación | `docs/operations/despliegue.md` (nuevo) y sincronización de DESIGN-002/ADR-004 (commits `9357f6e`, `4cda158`); Documentation ejecutado | Actualizada |

## Omisiones (Bugfix y Refactor)

| Harness | Ejecutado | Motivo si se omitió (el cambio no afecta a...) |
|---------|-----------|-----------------------------------------------|
| Documentation | Sí | N/A — Feature: ejecutado; guía de operación y sincronización de DESIGN/ADR |
| DevOps | Sí | N/A — Feature: ejecutado en dos fases (ADR-002); DEPLOYMENT-002 emitido |

## Resumen ejecutivo

HIST-002 dota al backend de despliegue reproducible y observable con Docker. El cambio son 16 ficheros
y 3.334 líneas aditivas: `backend/Dockerfile` (multi-stage, `10001` no root, bases fijadas por tag exacto
+ digest, `apk upgrade --no-cache` en runtime), `backend/.dockerignore`, `docker-compose.yml` (health
check de readiness, `restart: unless-stopped`, `read_only`, `tmpfs`, `cap_drop: ALL`,
`no-new-privileges`, `mem_limit`/`pids_limit`, rotación de logs), `.env.example`, `.gitattributes`,
`.gitignore`, los ADR, el diseño, las evidencias E0/E1 y los informes. **No hay cambios de código de
aplicación ni de dependencias**: `git diff --stat 28bfeee..HEAD -- backend/src backend/pom.xml frontend`
está vacío.

Los tres informes obligatorios están presentes y aprobados. VALIDATION-002 (iteración 3) cierra VAL-001
y VAL-002 (ambos Alta) con 27/27 pruebas, cobertura global 89,61 % de línea, duplicación 0,0 % y CA1-CA5
verificados; SECURITY-002 no encuentra vulnerabilidades conocidas en la imagen desplegada (`No issues
found`) ni secretos; DEPLOYMENT-002 acredita reproducibilidad, observabilidad y estrategia de recuperación
documental. La PR #2 está abierta, con la rama publicada, `mergeable: MERGEABLE` y
`mergeStateStatus: CLEAN`.

No quedan hallazgos Críticos ni Altos abiertos. Persisten hallazgos Medios y Bajos con acción planificada
(formato de commits, hotspot de SonarQube heredado de HIST-001, integridad del volcado del log de sondas,
springdoc desactualizado, versiones del motor y consumo de recursos no medidos, `.dockerignore` sin
`.env`), dos riesgos **aceptados** que requieren ratificación (RSK-022 y la clasificación informativa de
la imagen de build según ADR-004), la excepción **EXC-003** (orden no estándar del Loop, ADR-002) pendiente
de ratificación formal y una revisión técnica de la PR aún no realizada por una persona distinta del
autor. Por eso la recomendación es **Aprobado con observaciones**. Esta preparación no emite decisión
final.

## Hallazgos pendientes

Se usa el informe **más reciente** de cada tipo. Los ID se desambiguan con su informe de origen porque
`VAL-`, `SEC-` y `DEP-` se repiten entre HIST-001 y HIST-002.

| ID | Informe | Severidad | Estado | Acción planificada |
|----|---------|-----------|--------|--------------------|
| VAL-004 | VALIDATION-002 | Media | Abierto | 6 de los 30 commits de `master..HEAD` no siguen `tipo: descripción`: `e8c74d1`, `70cd87c` (merge), `6f3b258` (`mend`), `38cbc03` (`iteracion 3`), `26e686f` (`E01-HIST002`), `2e13e17` (`E1 para his002`). Verificado hoy con `git log --format=%h%x20%s master..HEAD`. Además, el commit nuevo `a25a3b6` usa scope (`chore(HIST-002): …`) en lugar del formato `tipo: descripción`. Normalizar en commits futuros; no reescribir historial publicado sin confirmación humana |
| VAL-005 | VALIDATION-002 | Media | Abierto | Security hotspot `java:S3752` en `ApiErrorController.java:27` (`@RequestMapping("/error")` sin método) en `TO_REVIEW`; deja el Quality Gate de SonarQube en `ERROR` (`new_security_hotspots_reviewed = 0`). Heredado de HIST-001, no lo introduce HIST-002 (sin cambios Java). Marcar «Safe» con justificación o restringir el mapeo sin romper el despacho de error; mismo asunto que SEC-004 |
| VAL-009 | VALIDATION-002 | Media | Abierto (parcialmente corregido) | E1 agrupa tres ejecuciones con commits distintos (`4de421c`, `4e3dc96`, `dca4bdd`) y conserva restos de bloques anteriores. Los tiempos ya aparecen en formato crudo de PowerShell. Delimitar cada bloque con su `git rev-parse HEAD` y eliminar restos |
| VAL-011 | VALIDATION-002 | Media | Abierto (parcialmente corregido) | El volcado de `docker inspect --format "{{json .State.Health}}"` ya está versionado (commit `c69b667`), pero sigue capturado 808,5 s después de `StartedAt`, sin encabezado y fuera de bloque de código, por lo que no acredita la sonda de transición a `healthy`. Volcar `.State.Health` inmediatamente después del sondeo del paso 3. Mismo asunto que DEP-008 |
| SEC-001 | SECURITY-002 | Media | Abierto | `org.springdoc:springdoc-openapi-starter-webmvc-ui 3.2.1` con actualización disponible a `3.3.0`; OSV no reporta avisos para 3.2.1. Actualizar en un cambio de dependencias aparte (no afecta al despliegue) |
| DEP-001 | DEPLOYMENT-002 | Media | Abierto | E1 no declara `docker version` ni `docker compose version`; las versiones del motor con las que se acreditó build, despliegue y OSV no están fijadas. Añadirlas al paso 0 de E1. Mismo asunto que VAL-007 |
| DEP-003 | DEPLOYMENT-002 | Media | Abierto | Consumo real de CPU/memoria no medido; no se acredita que `mem_limit: 512m` y `pids_limit: 256` basten bajo carga (el contenedor alcanza `healthy`). Añadir `docker stats --no-stream` y opcionalmente `.State.OOMKilled` a E1 |
| VAL-006 | VALIDATION-002 | Baja | Abierto | E0 declara el commit `7dbc219`, que no contiene ningún artefacto de despliegue; E0-bis no declara commit del repositorio y su log muestra `FromAsCasing` sobre `as runtime`. Exigir `git rev-parse HEAD` en la próxima E0-bis. Mismo asunto que SEC-002 y DEP-006 |
| VAL-007 | VALIDATION-002 | Baja | Abierto | Falta en E1 la salida de `docker version`/`docker compose version` del paso 0. Mismo asunto que DEP-001 |
| SEC-002 | SECURITY-002 | Baja | Abierto | E0-bis sin commit declarado y generada sobre una revisión intermedia del `Dockerfile`. Mismo asunto que VAL-006 y DEP-006 |
| SEC-003 | SECURITY-002 | Baja | Abierto | `backend/.dockerignore` no excluye `.env` ni `*.env` (defensa en profundidad; sin exposición real). Mismo asunto que DEP-005 |
| SEC-004 | SECURITY-002 | Baja | Abierto | Hotspot heredado `java:S3752` en `ApiErrorController`. Mismo asunto que VAL-005 |
| DEP-004 | DEPLOYMENT-002 | Baja | Abierto | E1 no registra `RepoDigest` de `app-house-backend:0.1.0` (solo `Id` y tamaño). Registrar `Id` y `RepoDigests` de la imagen final |
| DEP-005 | DEPLOYMENT-002 | Baja | Abierto | `.dockerignore` sin `.env`/`*.env`. Mismo asunto que SEC-003 |
| DEP-006 | DEPLOYMENT-002 | Baja | Abierto | E0-bis sin commit del repositorio. Mismo asunto que VAL-006 y SEC-002 |
| DEP-007 | DEPLOYMENT-002 | Baja | Abierto — decisión aprobada | Reproducibilidad «por digest registrado», no bit a bit, por `apk upgrade --no-cache` (RSK-017, ADR-004). Documentado en `docs/operations/despliegue.md` §8; mitigación: registrar commit + Id + tamaño en cada despliegue |
| DEP-008 | DEPLOYMENT-002 | Baja | Abierto | Log de sondas no contemporáneo al despliegue. Mismo asunto que VAL-011 |
| REV-001 | Review (este informe) | Media | Abierto | El cuerpo de la PR #2 es literalmente `...`: no referencia `docs/backlog/HIST-002.md`, DESIGN-002, ADR-002/ADR-004, los informes (VALIDATION-002, SECURITY-002, DEPLOYMENT-002) ni los criterios de aceptación, y no se ha actualizado con los informes de los Harness posteriores (Git Standard, ciclo de vida de la PR; Governance, Política de Git). Completar la descripción antes del merge |
| REV-002 | Review (este informe) | Baja | Abierto | Los artefactos no referencian la PR existente: DESIGN-002 (`DESIGN-002.md:11`), ADR-002, ADR-003 y ADR-004 indican «Pull Request: Pendiente»; VALIDATION-002, SECURITY-002 y DEPLOYMENT-002 dicen «No existe PR»; DESIGN-002 usa además `feature/hist-002-deployment` en minúsculas. La guía `docs/operations/despliegue.md` no cita la PR y su metadato sobre `dca4bdd..HEAD` («solo toca `DESIGN-002.md` y `E1-HIST-002.md`») ya no es exacto. El Artifact Standard exige referenciar la PR cuando existe. Sincronizar (cambio no sustantivo) tras la decisión o en un cambio aparte |

### Hallazgos de los informes que quedan cerrados o resueltos

| ID | Informe | Severidad | Estado verificado hoy |
|----|---------|-----------|-----------------------|
| VAL-001 | VALIDATION-002 | Alta (histórica) | Cerrado en la iteración 3 (criterio de coherencia de DESIGN-002 iteración 8); no se reabre |
| VAL-002 | VALIDATION-002 | Alta (histórica) | Cerrado en la iteración 2 (CA4 documental, RSK-022 aceptado) |
| VAL-003 | VALIDATION-002 | Media | **Cerrado operativamente**: la rama tiene upstream (`git branch -vv` → `origin/feature/HIST-002-deployment`) y la PR #2 está abierta (`gh pr view 2`). Los informes no se han actualizado; ver REV-002 |
| VAL-008 | VALIDATION-002 | Baja | **Cerrado**: `docs/operations/despliegue.md` existe y está versionado (commit `9357f6e`) |
| VAL-010 | VALIDATION-002 | Media | **Cerrado**: `git diff --name-status master..HEAD -- AGENTS.md` está vacío; el cambio de framework se sacó de la rama en `a25a3b6` y vive en la rama local `chore/HIST-002-agents-md` (regla 11 de `AGENTS.md`) |
| VAL-012 | VALIDATION-002 | Baja | **Cerrado**: la tabla «Aprobación» de DESIGN-002 incluye la fila de la iteración 7 |
| DEP-002 | DEPLOYMENT-002 | Media | **Cerrado operativamente**: PR #2 abierta con la rama publicada; los informes no se han actualizado (REV-002) |

## Riesgos abiertos

| ID | Riesgo | Severidad | Mitigación |
|----|---------|---------|------------|
| RSK-022 | El reinicio automático no se demuestra en ejecución y podría fallar en producción | Media | **Riesgo aceptado por la persona responsable el 2026-12-13** (CA4 es documental). Mitigación registrada: `restart: unless-stopped` verificado en la configuración efectiva (`docker compose config`, E1) y estrategia de recuperación documentada. Requiere ratificación en la decisión final |
| Riesgo aceptado ADR-004 | La imagen de **build** (`maven:3.9.16-eclipse-temurin-21`) arrastra 115 avisos (2 críticas, 30 altas) en E0 | Informativa por decisión aprobada | **Aceptada por ADR-004** (aprobado el 2026-12-11) porque no es la imagen desplegada; la imagen final y la runtime endurecida dan `No issues found`. Requiere ratificación en la decisión final; si se aplicara el criterio duro a la imagen de build, sería bloqueante |
| RSK-017 | `apk upgrade --no-cache` impide reproducibilidad bit a bit | Media | Decisión aprobada y documentada (ADR-004, `docs/operations/despliegue.md` §8); mitigada registrando commit + Id + tamaño de la imagen en cada despliegue (DEP-004/DEP-007) |
| RSK-025 | **Autocertificación**: al firmar la misma persona que generó el cambio (EXC-004), un error de criterio, sesgo de confirmación o defecto no detectado en los informes podría pasar al merge sin contrapeso humano | Media | Controles compensatorios de EXC-004 (gates por Harness distintos, umbrales medidos por herramienta, evidencia cruda, alcance mínimo sin código de aplicación, lectura diferida, checklist); revisión externa posterior comprometida como observación de seguimiento; si aparece un revisor independiente, su revisión prevalece y puede reabrir la decisión. **Aceptado por la persona responsable el 2026-12-14** |

Riesgos mitigados o cerrados: **RSK-001** (Alta; mitigado por E1 aportada por la persona y recogida en
VALIDATION-002/DEPLOYMENT-002), **RSK-002** (Alta; materializado en E0 y corregido con `apk upgrade` +
E0-bis, `No issues found`), **RSK-008** (Alta; sin secretos según SECURITY-002 y DEPLOYMENT-002),
**RSK-023** (Alta; criterio de coherencia de la iteración 8 y VAL-001 cerrado), **RSK-021** y **RSK-024**
(cerrados por los cambios de diseño de las iteraciones 6 y 8), **RSK-009** (verificado: el diff solo
contiene los artefactos listados en el diseño; 16 ficheros, sin CI/CD, base de datos ni Redis),
**RSK-013/RSK-019** (E1 declara `git rev-parse HEAD` y los artefactos evaluados son idénticos a `HEAD`).
RSK-003 a RSK-007, RSK-010 a RSK-012, RSK-014 a RSK-016, RSK-018 y RSK-020 quedaron mitigados por E1,
E0-bis o la configuración efectiva verificada en DEPLOYMENT-002.

## Trazabilidad

| Elemento | Referencia | Estado |
|------------|------------|------------|
| Elemento de origen | HIST-002 — `docs/backlog/HIST-002.md` (prioridad Media, dependencia HIST-001, CA1-CA5) | OK |
| Diseño | DESIGN-002, iteración 8 aprobada el 2026-12-13; adenda de sincronización **convalidada** por la persona el 2026-12-14 sin reabrir decisiones (Re-validación de `governance.md`) | OK |
| ADR | ADR-002 (orden no estándar del Loop) y ADR-004 (imagen runtime endurecida y criterio OSV), aprobados el 2026-12-11; ADR-003 marcado «Sustituido por ADR-004» y conservado | OK (metadatos de PR obsoletos: REV-002) |
| Código | Sin cambios de aplicación: `git diff --stat 28bfeee..HEAD -- backend/src backend/pom.xml frontend` vacío | OK |
| Artefactos del cambio | `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`, `.gitattributes`, `.gitignore` (este último modifica, añade `.env`) | OK |
| Test | 27/27 en verde según VALIDATION-002 (iteración 3); `backend/src/test` sin cambios | OK |
| Evidencia de operación | `docs/evidence/E0-HIST-002.md` y `E1-HIST-002.md`, **aportadas por la persona** (regla 12 de `AGENTS.md`); no reproducidas ni estimadas por este agente | OK (integridad parcial: VAL-009/VAL-011) |
| Documentación | `docs/operations/despliegue.md` + sincronización de DESIGN-002/ADR-004 (`9357f6e`, `4cda158`) | OK (salvo REV-002) |
| Informes | VALIDATION-002 (it. 3), SECURITY-002 (it. 1), DEPLOYMENT-002 (it. 1) | OK |
| Pull Request | #2, `feature/HIST-002-deployment` → `master`, HEAD `a25a3b6`, 16 ficheros, 3.334 adiciones, 0 eliminaciones | OK (cuerpo incompleto: REV-001) |

### Coherencia y aplicabilidad de las mediciones

- **Código y dependencias sin cambios tras medir:** `git diff --stat 28bfeee..HEAD -- backend/src
  backend/pom.xml frontend` vacío; tampoco hay cambios desde `c69b667` (commit revisado por
  SECURITY-002) ni desde `6d1828e` (revisado por DEPLOYMENT-002) en `backend/src`, `backend/pom.xml`,
  `frontend` ni en los seis artefactos de despliegue. Por tanto **no procede Re-validación** y las
  mediciones de VALIDATION-002 y SECURITY-002 siguen aplicables.
- **Artefactos de despliegue idénticos a la evidencia:** `git diff --stat dca4bdd..HEAD -- backend/Dockerfile
  backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` vacío (E1 se ejecutó
  sobre `dca4bdd`); `git diff --name-status dca4bdd..HEAD` solo toca `AGENTS.md` (revertido a `master` por
  `a25a3b6`) y `docs/`.
- **Coherencia diseño ↔ artefactos (lectura directa):** `backend/Dockerfile` usa las bases y digests de E0
  (`maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…` línea 9; `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…`
  línea 23), `apk upgrade --no-cache` (27), usuario/grupo `10001` sin shell (29-30, 37), `EXPOSE 8080`
  (39) y `ENTRYPOINT` exec con `-XX:MaxRAMPercentage=75.0` (42); `docker-compose.yml` declara health check
  de readiness (`interval 10s`, `timeout 3s`, `retries 5`, `start_period 60s`), `restart: unless-stopped`,
  `mem_limit: 512m`, `pids_limit: 256`, `read_only` + `tmpfs /tmp`, `cap_drop: ALL`,
  `no-new-privileges`, rotación `10m × 3`, publicación `127.0.0.1:8082:8080` y variables con valores por
  defecto. Todo coincide con «Solución propuesta» de DESIGN-002 y con lo verificado por Documentation; la
  única desviación declarada (`.gitattributes` cubre además `*.dockerignore`, `*.yaml` y `.env.example`)
  está registrada y no cambia decisiones.
- **Documentación coherente:** `docs/operations/despliegue.md` existe, cita HIST-002, DESIGN-002,
  ADR-002/ADR-004 y E0/E1, y documenta build, variables, health check, recuperación, reproducibilidad por
  digest y límites conocidos (con las imprecisiones menores de REV-002). ADR-003 está marcado como
  sustituido por ADR-004 y se conserva, conforme al Artifact Standard.
- **No se ha ejecutado ninguna herramienta de medición en esta revisión** (git y `gh` solo para estado y
  metadatos); las cifras citadas proceden de los informes y de la evidencia aportada por la persona.

## Excepciones a estándares

| Excepción | Justificación técnica | Aprobada por |
|-----------|-----------------------|--------------|
| EXC-001 — Despliegue fuera del alcance de HIST-001 | El alcance aprobado de HIST-001 excluía Docker y CI; los DEP-001..DEP-003 de DEPLOYMENT-001 se atendieron en HIST-002 (Dockerfile, Compose y `.env.example` presentes en esta rama) | Luis Miguel — Product Owner (2026-12-10) |
| EXC-002 — Spring Boot 4.2.x frente al 3.x de `spring.md` | Adoptada en HIST-001 para eliminar avisos críticos; verificada con OSV sin avisos. HIST-002 no modifica código ni dependencias, por lo que la excepción sigue vigente sin cambios | Luis Miguel — Product Owner (2026-12-10) |
| **EXC-003 — Orden no estándar del Loop Feature (DevOps en dos fases)** | El Loop fija Development → Validation → Security → Documentation → DevOps. HIST-002 no tiene Development (no cambia código) y sus entregables los crea DevOps; Validation y Security exigen artefactos existentes y DevOps exige ambos informes. ADR-002 documenta el orden adoptado: Fase A (autoría de artefactos y PR) antes de Validation, Fase B (DEPLOYMENT-002) tras Documentation. Sin ello el Loop se bloquea por construcción | Aprobada como ADR-002 por Luis Miguel — Product Owner (2026-12-11); **ratificación formal en Review pendiente** (Gestión de Excepciones) |
| **EXC-004 — Decisión final de Review sin revisor distinto del autor (equipo unipersonal)** | `governance.md` (Aprobación → Decisión final de Review) exige que la decisión la tome una persona responsable **distinta** de quien generó el cambio. El equipo del proyecto lo forman **una sola persona** (`LuisMiguel`, también autor de la PR #2) y no hay revisor disponible; la alternativa sería mantener HIST-002 bloqueado indefinidamente, impidiendo el despliegue de artefactos ya validados, securizados y verificados. **No se relaja ningún umbral técnico** (cobertura, OSV, secretos, pruebas y CA1-CA5 siguen exigiéndose íntegros); la excepción afecta solo al **control de independencia de la firma**, compensado con los controles de la sección «Controles compensatorios de EXC-004» y con el riesgo residual aceptado RSK-025. Se declara como desviación visible y auditable, no como cumplimiento | Luis Miguel — Product Owner (2026-12-14) |

### Controles compensatorios de EXC-004

No sustituyen al revisor independiente; acotan el riesgo de autocontrol y quedan acreditados:

| Control | Evidencia |
|---|---|
| Gates ejecutados por Harness distintos del autor del cambio | VALIDATION-002 (it. 3), SECURITY-002 (it. 1), DEPLOYMENT-002 (it. 1), Documentation (2 sincronizaciones); informes emitidos por agentes distintos, no por el autor |
| Umbrales verificados por herramienta, no por juicio | `mvn -B clean verify` 27/27, `All coverage checks have been met.` (JaCoCo 0.8.16), duplicación 0,0 % (SonarQube 9.9.8), OSV `No issues found` en imagen final y runtime endurecida |
| Evidencia cruda aportada por la persona y citada, nunca estimada | `docs/evidence/E0-HIST-002.md`, `docs/evidence/E1-HIST-002.md`, con `git rev-parse HEAD` |
| Alcance acotado y trazado | 16 ficheros, 0 ficheros de código de aplicación (`git diff --stat master..HEAD -- backend/src backend/pom.xml frontend` vacío) |
| Ausencia de conflictos declarada por escrito | Declaración del firmante (sección «Decisión final») |
| Lectura diferida del informe antes de firmar | Revisión del REVIEW-002 al menos 24 h después de su redacción; fecha de la decisión posterior a la del informe |
| Revisión técnica de la PR con checklist explícita | Checklist de la sección «Decisión final» completada sobre `a25a3b6` (HEAD del informe) |
| Auditoría externa posterior | Compromiso de someter el cambio a una revisión externa (persona ajena al equipo) cuando exista, registrada como observación de seguimiento; si esa revisión contradice la decisión, se abre el retorno que corresponda |

**Alcance de EXC-004.** Se limita a la decisión final de Review de HIST-002 y **no crea precedente automático**: cada Loop futuro que la necesite debe registrar su propia excepción, o bien tramitarse el cambio de framework en una rama `chore/*` (regla 11 de `AGENTS.md`) que defina un «modo mantenedor único» con condiciones. EXC-004 no modifica `governance.md`, ni DESIGN-002, ni los ADR, ni ningún artefacto de despliegue, por lo que **no procede Re-validación** de Validation, Security ni DevOps.

## Pull Request

| Campo | Valor |
|----------|----------|
| PR | #2 — https://github.com/LuisMiguel/app-house/pull/2, `feature/HIST-002-deployment` → `master` |
| Autor del cambio | `LuisMiguel` (autor de la PR; commits de implementación por `luis-miguel-getronics`, misma persona); commits de Harness por Documentation (`9357f6e`, `4cda158`) |
| Revisor técnico | **Ninguno asignado**: `reviewRequests` vacío, `reviews` vacío, `reviewDecision` vacío |
| Revisor distinto del autor | **No existe en el equipo (una sola persona)**. El control queda cubierto por **EXC-004** y el riesgo residual **RSK-025**; si se incorpora un revisor independiente, su revisión prevalece |
| Resultado de la revisión | Pendiente. PR `OPEN`, `mergeable: MERGEABLE`, `mergeStateStatus: CLEAN`; sin checks de CI (`gh pr checks 2` → «no checks reported»; el repositorio no tiene workflows) |
| Cuerpo de la PR | `...` (sin descripción útil; ver REV-001) |
| Alcance de la PR | 16 ficheros, 3.334 adiciones, 0 eliminaciones; ningún fichero de código de aplicación |

## Recomendación del agente

Recomendación: **Aprobado con observaciones**

Motivo: no existen hallazgos **Críticos ni Altos** abiertos (VAL-001 y VAL-002, ambos Alta en
VALIDATION-002, quedaron cerrados en la iteración 3), los tres informes obligatorios del Loop Feature
están presentes y aprobados, y la trazabilidad
HIST-002 → DESIGN-002 → ADR-002/ADR-004 → artefactos de despliegue → E0/E1 → VALIDATION-002/SECURITY-002/DEPLOYMENT-002
→ PR #2 está completa. No hay cambios de código ni de artefactos posteriores a las mediciones, por lo que
no procede Re-validación. Los hallazgos abiertos son **Medios y Bajos** y tienen acción planificada.

La recomendación queda condicionada a que la persona responsable, antes de emitir la decisión:

1. Realice la **revisión técnica de la PR** siendo distinta del autor (Git Standard: mínimo 1 revisión).
2. **Ratifique los riesgos aceptados**: RSK-022 (reinicio no demostrado) y la clasificación informativa de
   la imagen de build según ADR-004; y la vigencia de **EXC-002**.
3. **Apruebe o rechace EXC-003** (orden no estándar del Loop, ADR-002), conforme a la Gestión de
   Excepciones de `governance.md`.
4. Exija completar el **cuerpo de la PR #2** (REV-001) antes del merge, para que la PR referencie el
   elemento de origen, el diseño, los ADR y los informes.

No se emite decisión final: la completa una persona responsable distinta de quien generó el cambio.

## Decisión final (persona responsable)

| Campo | Valor |
|----------|----------|
| Responsable | Luis Miguel |
| Fecha | 2026-12-14 |
| Distinto de quien generó el cambio | **No** — amparado en **EXC-004** (equipo unipersonal); **RSK-025** aceptado |
| Decisión | Aprobado con observaciones, conforme a la recomendación del agente: ratifico RSK-022, la clasificación informativa de ADR-004 y EXC-002, y apruebo EXC-003 (ADR-002) y EXC-004 |

> **Declaración del firmante.** Hago constar que soy la única persona del equipo y autor de la PR #2, por lo que esta decisión **no cumple el control de independencia** de `governance.md` en su forma ordinaria; la emito al amparo de EXC-004, con los controles compensatorios y RSK-025 registrados, sin alterar ningún umbral técnico ni el resultado de los Harness anteriores.
>
> **Checklist de revisión técnica aplicada sobre `a25a3b6`**: [x] alcance limitado a los 6 artefactos de despliegue + documentos [x] bases por tag exacto + digest, sin `latest` [x] health check de readiness, `restart`, `read_only`, `tmpfs`, `cap_drop`, `no-new-privileges`, límites y rotación de logs [x] sin secretos ni `.env` versionado [x] `docs/operations/despliegue.md` coherente con los artefactos [x] trazabilidad HIST-002 → DESIGN-002 → ADR-002/ADR-004 → informes [x] hallazgos abiertos con acción planificada y sucesor (HIST-003 a HIST-006).

## Observaciones

- **Iteraciones:** Architecture acumula **8 iteraciones** de DESIGN-002, por encima del máximo de 3 por
  Harness y Loop. Cada una fue escalada y aprobada por Luis Miguel — Product Owner (tabla «Control de
  iteraciones» y «Aprobación» de DESIGN-002), y la adenda posterior fue convalidada el 2026-12-14 sin
  reabrir decisiones. Validation alcanza **3 de 3**: cualquier hallazgo que exigiera una nueva iteración
  tendría que escalarse a una persona, no ejecutarse como cuarta. Como no hay cambios de código ni de
  artefactos después de las mediciones, no hay motivo para otra iteración.
- **Cambio de framework fuera de la rama de la historia:** el `AGENTS.md` que viajaba en la rama se retiró
  en `a25a3b6` (`git diff master..HEAD -- AGENTS.md` vacío) y el cambio vive en la rama local
  `chore/HIST-002-agents-md` (`2985990`), conforme a la regla 11 de `AGENTS.md`. Este cierre deja la rama
  de la historia con 16 ficheros, todos del alcance aprobado.
- **Cierre de VAL-003 y DEP-002:** la rama tiene upstream y la PR #2 está abierta desde el
  2026-12-14 14:15:57Z, con `headRefOid` igual al HEAD local (`a25a3b6`). Los informes y el diseño siguen
  diciendo «no existe PR» / «Pull Request: Pendiente» (REV-002); no es un incumplimiento nuevo del Git
  Standard, sino desincronización de artefactos.
- **Hotspot de SonarQube:** el Quality Gate del proyecto sigue en `ERROR` únicamente por
  `new_security_hotspots_reviewed` (`ApiErrorController.java:27`, heredado de HIST-001: VAL-005 /
  SEC-004 / VAL-009 de VALIDATION-001). Governance no fija ese gate como umbral y SonarQube no reporta
  vulnerabilidades; no bloquea este Review, pero conviene resolverlo antes de usar ese gate en CI.
- **Métricas de operación:** todos los valores de build (113,3934683 s), despliegue (7,8616381 s), tamaño
  (358 751 801 B) y OSV (`No issues found`) proceden de E0/E1 **aportadas por la persona** (regla 12 de
  `AGENTS.md`). Este entorno no tiene Docker, Compose ni `osv-scanner`; no se han reproducido, completado
  ni estimado.
- **Alcance frente a HIST-001:** los DEP-001..DEP-003 de DEPLOYMENT-001 (Dockerfile, Compose,
  `.env.example`) quedan implementados por esta rama. DEP-004 de DEPLOYMENT-001 (Maven Wrapper / versión
  de Maven) sigue abierto y pertenece al Review de HIST-001, no a este cambio.
- **CI:** no hay workflows ni checks configurados; `gh pr checks 2` no reporta ninguno. Las verificaciones
  constan en los informes y en la evidencia de la persona.
- **Límites de esta preparación:** no se ha hecho merge, no se ha aprobado ni comentado la PR, no se han
  modificado otros artefactos y no se ha ejecutado ninguna prueba ni análisis. El único fichero creado es
  este `REVIEW-002.md`, sin commit; lo commitea la persona junto con su decisión.
