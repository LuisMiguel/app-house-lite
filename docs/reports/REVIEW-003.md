# REVIEW-003

<!-- Preparado por el Harness Review. La "Decisión final" la rellena una persona responsable
     distinta de quien generó el cambio (Governance, Aprobación). -->

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | REVIEW-003 |
| Loop | Feature (`docs/backlog/HIST-003.md`; DESIGN-003 en modo Completo) |
| Elemento de origen | HIST-003 — Actualización de springdoc y resolución de hotspot heredado en `ApiErrorController` (`docs/backlog/HIST-003.md`) |
| Pull Request | #7 — https://github.com/LuisMiguel/app-house/pull/7 (`feature/HIST-003-springdoc-hotspot` → `master`, `OPEN`); `headRefOid` `9041bf54ae3f43b0ac0292b2da1f4b9bc67974fc`; HEAD local `611732b3eefab84f22bb82c8b870b003939c8867` (1 commit por delante del remoto) |
| Iteraciones del Loop (por Harness) | Architecture 2 (DESIGN-003 iteraciones 1-2; iteración 1 sin aprobación, iteración 2 aprobada el 2026-12-15 + convalidaciones); Development Backend 1 (`48efab9`..`8d39fdd`); Development Frontend 0 (omitido: `frontend/` solo contiene `.gitkeep`); Validation 1 (VALIDATION-003, iteración 1); Security 1 (SECURITY-003, iteración 1); Documentation 1 sincronización (`e63907d`, `9041bf5`); DevOps 1 (DEPLOYMENT-003, iteración 1); Review 1 (esta preparación) |
| Fecha | 2026-12-15 |

## Artefactos revisados

| Artefacto | Referencia | Estado |
|-----------|------------|--------|
| DESIGN | DESIGN-003 (iteración 2, aprobada por Luis Miguel — Product Owner el 2026-12-15; sincronización de PR y de Documentation convalidadas sin reabrir decisiones) | Aprobado |
| ADR | ADR-005 (mapeo explícito de los siete verbos en `/error` y cierre de `java:S3752`; Aprobado el 2026-12-15; nota de estado de verificación convalidada) | Aprobado |
| VALIDATION | VALIDATION-003 (iteración 1, sobre `8d39fdd`) | Aprobado |
| SECURITY | SECURITY-003 (iteración 1, sobre `d788a0c`, artefactos de código idénticos a `8d39fdd`) | Aprobado |
| DEPLOYMENT | DEPLOYMENT-003 (iteración 1, Fase única, sobre `9041bf5`) | Aprobado |
| Documentación | `backend/README.md`, `docs/operations/despliegue.md`, sincronización de DESIGN-003 y ADR-005 (`e63907d`, `9041bf5`); `docs/api/openapi.json` sin cambios | Actualizada |

## Omisiones (Bugfix y Refactor)

| Harness | Ejecutado | Motivo si se omitió (el cambio no afecta a...) |
|---------|-----------|-----------------------------------------------|
| Documentation | Sí | N/A — Loop Feature: ejecutado |
| DevOps | Sí | N/A — Loop Feature: ejecutado y obligatorio porque el cambio modifica una dependencia (`springdoc`) |

## Resumen ejecutivo

HIST-003 es un cambio mínimo y acotado al backend: `springdoc-openapi-starter-webmvc-ui`
`3.2.1` → `3.3.0` en `backend/pom.xml:23`, enumeración explícita de los siete verbos ya atendidos en
`@RequestMapping("/error")` con Javadoc de justificación (`ApiErrorController.java:28-46`) y dos pruebas
nuevas en `ApiErrorControllerTest` (400 `MALFORMED_REQUEST` por `GET` y 415 `UNSUPPORTED_MEDIA_TYPE` por
`POST`; total 5 en la clase). No se modifica el cuerpo ni los métodos `resolve*`, ni Dockerfile/Compose,
ni frontend, ni el contrato `docs/api/openapi.json`.

Los artefactos obligatorios del Loop Feature están presentes y aprobados: VALIDATION-003 (29/29 pruebas,
`ApiErrorController` 27/27 líneas y 15/16 ramas, duplicación 0,0 %, Quality Gate `OK` con
`new_security_hotspots_reviewed = 100`), SECURITY-003 (OSV sobre los 101 artefactos del árbol resuelto con
0 avisos y control positivo de 8 avisos; imagen final `No issues found` según E0 aportado por la persona;
sin secretos) y DEPLOYMENT-003 (reproducibilidad, observabilidad y recuperación verificadas con E0). La
evidencia `docs/evidence/E0-HIST-003.md` está versionada en `d788a0c` y declara el commit `8d39fdd`, sobre
cuyos artefactos de código y dependencias se ejecutaron las mediciones.

Coherencia verificada por lectura: `backend/pom.xml:23` declara `3.3.0`; `ApiErrorController.java:28-46`
enumera `GET, HEAD, POST, PUT, PATCH, DELETE, OPTIONS` sin `TRACE` y conserva el Javadoc de ADR-005;
`ApiErrorControllerTest.java` contiene las cinco pruebas (500, 404, 405, 400 y 415); `docs/api/openapi.json`
publica las siete operaciones de `/error` y `info.title`/`info.version` sin cambios; `backend/README.md`
y `docs/operations/despliegue.md` reflejan los siete verbos, las cinco pruebas y springdoc `3.3.0`.
`git diff --stat 8d39fdd..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` está
**vacío**: ni el código ni las dependencias han cambiado tras Validation y Security, por lo que **no
procede Re-validación**. Los únicos cambios posteriores a `8d39fdd` son `docs/` y `backend/README.md`.

No hay hallazgos Críticos ni Altos abiertos. Quedan hallazgos Medios y Bajos con acción planificada
(métricas de operación no medidas en E0, cuerpo de readiness ilegible, dependencias del BOM
desactualizadas sin vulnerabilidad conocida, `.dockerignore` sin `.env` heredado y fuera de alcance,
modificación ajena en el árbol de trabajo y dos hallazgos nuevos de Review: formato de un commit y PR no
actualizada con DEPLOYMENT-003). La excepción de independencia de firma propia de HIST-003 se registra
como **EXC-006**, pendiente de aprobación de la persona responsable. La recomendación es **Aprobado con
observaciones**. Esta preparación no emite decisión final.

## Hallazgos pendientes

| ID | Informe | Severidad | Estado | Acción planificada |
|----|---------|-----------|--------|--------------------|
| VAL-002 | VALIDATION-003 | Baja | Abierto | En E0 el cuerpo de `GET /actuator/health/readiness` se volcó como códigos de byte. Relanzar en texto legible (`Invoke-WebRequest ... -UseBasicParsing \| Select-Object -ExpandProperty Content`) en la próxima evidencia. Mismo asunto que DEP-004 |
| VAL-004 | VALIDATION-003 | Baja | Abierto | El árbol de trabajo conserva `M docs/backlog/HIST-007.md`, modificación previa y ajena a HIST-003 (RSK-034); sigue presente (`git status --porcelain`). No forma parte del diff `master..HEAD`; retirar o dejar fuera del merge sin tocar su contenido |
| SEC-001 | SECURITY-003 | Baja | Abierto | Dependencias gestionadas por el BOM del padre Spring Boot 4.2.0 con parches posteriores sin vulnerabilidad conocida (OSV 0 avisos). Actualizar el BOM en un cambio aparte; DESIGN-003 lo excluye de HIST-003 |
| DEP-001 | DEPLOYMENT-003 | Media | Abierto | Tiempo de build no medido en E0. Añadir `Measure-Command { docker compose build --no-cache }` (PowerShell) o `time docker compose build --no-cache` a la próxima evidencia |
| DEP-002 | DEPLOYMENT-003 | Media | Abierto | Tiempo de despliegue no medido en E0. Añadir `Measure-Command { docker compose up -d --wait }` tras `docker compose down --remove-orphans` a la próxima evidencia |
| DEP-003 | DEPLOYMENT-003 | Baja | Abierto | Consumo de CPU/memoria no medido. Añadir `docker stats --no-stream app-house-backend-1` a la próxima evidencia |
| DEP-004 | DEPLOYMENT-003 | Baja | Abierto | Cuerpo de readiness ilegible en E0; mismo asunto que VAL-002 |
| DEP-005 | DEPLOYMENT-003 | Baja | Abierto (heredado, fuera del alcance de HIST-003) | `backend/.dockerignore` no excluye `.env`/`*.env`; heredado de SEC-003 (SECURITY-002), defensa en profundidad sin exposición real. Sucesor ya registrado: HIST-004 |
| SEC-003 | SECURITY-002 | Baja | Abierto (heredado, fuera del alcance de HIST-003) | Mismo asunto que DEP-005 (`.dockerignore` sin `.env`); sucesor HIST-004. No se rebaja la severidad |
| REV-001 | Review (este informe) | Media | Abierto | El commit `d788a0c` de la rama tiene el mensaje `Evidencia aportada E0-HIST-003.md`, que no cumple el formato `tipo: descripción` ni cita `(HIST-003)` en el formato del resto de commits (el identificador solo aparece en el nombre del fichero). Los otros 10 commits de `master..HEAD` sí cumplen `tipo: descripción` y citan `(HIST-003)`. Normalizar en commits futuros; no reescribir historial publicado sin confirmación humana |
| REV-002 | Review (este informe) | Media | Abierto | La PR #7 está en `headRefOid` `9041bf5` y la rama local en `611732b` (1 commit por delante): `DEPLOYMENT-003` (`611732b`) no está publicado en la PR. El Git Standard exige actualizar la PR con los informes de cada Harness posterior. Publicar la rama (con confirmación humana, nunca push automático) y completar la descripción de la PR con las referencias a VALIDATION-003, SECURITY-003 y DEPLOYMENT-003 |

### Hallazgos de los informes que quedan cerrados o resueltos

| ID | Informe | Severidad | Estado verificado |
|----|---------|-----------|-------------------|
| VAL-001 | VALIDATION-003 | Media | **Cerrado**: `docs/evidence/E0-HIST-003.md` está versionado en `d788a0c` (aparece como `A docs/evidence/E0-HIST-003.md` en `git diff --name-status 8d39fdd..HEAD`) |
| VAL-003 | VALIDATION-003 | Media | **Cerrado**: existen la PR #7 abierta (`gh pr view 7` → `state: OPEN`) y las referencias en DESIGN-003 y ADR-005 (`f0c03be`) |
| SEC-001 (heredado) y SEC-004 (heredado) | SECURITY-002 | Media / Baja | **Cerrados en SECURITY-003**: `springdoc` en `3.3.0` verificado por `dependency:tree` y OSV; hotspot `java:S3752` en `REVIEWED`/`SAFE` y Quality Gate `OK` |
| VAL-005 / VAL-009 / VAL-012 (heredados) | VALIDATION-002 / VALIDATION-001 | Media / Baja | **Resueltos**: hotspot `REVIEWED`/`SAFE` con justificación versionada (ADR-005, DESIGN-003 y Javadoc) y pruebas 400/415 con cobertura 27/27 líneas y 15/16 ramas |

## Riesgos abiertos

| ID | Riesgo | Severidad | Mitigación |
|----|---------|-----------|------------|
| RSK-034 | El árbol de trabajo trae `M docs/backlog/HIST-007.md`, ajeno a HIST-003; podría colarse en el commit de cierre | Baja | No forma parte del diff `master..HEAD`; retirarlo o mantenerlo fuera del commit de cierre. Se mantiene abierto hasta la limpieza del árbol |
| RSK-035 | El cierre de Review exige una excepción de independencia de firma propia (EXC-004/EXC-005 se declaran no extensibles) y su tramitación puede retrasar el cierre | Baja | **Mitigación redactada en este informe**: EXC-006 con controles compensatorios. Queda pendiente la aprobación de la persona responsable |
| RSK-039 | **Autocertificación**: la revisión técnica de la PR #7 y la decisión final de REVIEW-003 las firma la misma persona que generó el cambio (LuisMiguel), sin revisor distinto del autor | Media | Controles compensatorios de EXC-006 (gates de Harness distintos, umbrales medidos por herramienta, evidencia cruda versionada, alcance mínimo, ausencia de conflictos declarada por escrito, lectura diferida y checklist); si aparece un revisor independiente, su revisión prevalece. **Pendiente de aceptación de la persona responsable** junto con la decisión final |

Riesgos mitigados o cerrados en este Loop: **RSK-027** (paso 2 del ADR-005 ejecutado: hotspot
`REVIEWED`/`SAFE`, Quality Gate `OK`), **RSK-028** (springdoc `3.3.0` resuelto y 29/29 pruebas con
`mvn verify`), **RSK-029** (OSV sobre los 101 artefactos del árbol resuelto con control positivo),
**RSK-030** (contrato OpenAPI regenerado e idéntico salvo `servers.url`), **RSK-032** (E0 aportada y
versionada antes de DevOps), **RSK-033** (asignación de VAL-012 ratificada en la aprobación de DESIGN-003
del 2026-12-15), **RSK-036** (Validation y Security ejecutaron `mvn` y consultaron SonarQube),
**RSK-037** (OSV re-ejecutado en Security con control positivo), **RSK-038** (`dependency:tree` y jar
empaquetado acreditan `springdoc-openapi-starter-webmvc-ui-3.3.0.jar`). **RSK-031** (`TRACE` fuera del
mapeo) queda como riesgo residual **Baja aceptado por el diseño aprobado** (ADR-005: no estaba en el
contrato ni se despacha a controladores por Spring MVC).

## Trazabilidad

| Elemento | Referencia | Estado |
|------------|------------|------------|
| Elemento de origen | HIST-003 — `docs/backlog/HIST-003.md` (prioridad Media; dependencias HIST-001 y HIST-002 aprobadas; CA1-CA5) | OK |
| Diseño | DESIGN-003, iteración 2 aprobada el 2026-12-15; sincronizaciones de PR y Documentation convalidadas sin reabrir decisiones | OK |
| ADR | ADR-005, Aprobado el 2026-12-15 (mapa explícito de los siete verbos y cierre de `java:S3752` en dos pasos) | OK |
| Código | `backend/pom.xml:23` (`springdoc.version = 3.3.0`); `backend/src/main/java/com/apphouse/shared/api/error/ApiErrorController.java:28-46` (siete verbos explícitos + Javadoc; `resolve*` intactos) | OK |
| Test | `backend/src/test/java/com/apphouse/shared/api/error/ApiErrorControllerTest.java` (5 pruebas: 500, 404, 405, 400 por `GET` y 415 por `POST`); 29/29 en verde según VALIDATION-003 | OK |
| Documentación | `backend/README.md`, `docs/operations/despliegue.md`, sincronización de DESIGN-003 y ADR-005 (`e63907d`, `9041bf5`); `docs/api/openapi.json` sin cambios (siete operaciones de `/error`) | OK |
| Evidencia | `docs/evidence/E0-HIST-003.md`, versionada en `d788a0c`, commit declarado `8d39fdd`; **aportada por la persona** (no reproducida, completada ni estimada por este agente) | OK |
| Informes | VALIDATION-003 (it. 1), SECURITY-003 (it. 1), DEPLOYMENT-003 (it. 1) | OK (DEPLOYMENT-003 aún no publicado en la PR: REV-002) |
| Pull Request | #7, `feature/HIST-003-springdoc-hotspot` → `master`, `OPEN`; `headRefOid` `9041bf5`; HEAD local `611732b` | OK con observación (REV-002) |
| Coherencia tras medición | `git diff --stat 8d39fdd..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío; `git diff --stat 8d39fdd..HEAD -- backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` vacío (citado por DEPLOYMENT-003) | OK; no procede Re-validación |

## Excepciones a estándares

| Excepción | Justificación técnica | Aprobada por |
|-----------|-----------------------|--------------|
| EXC-002 — Spring Boot 4.2.x frente al 3.x de `spring.md` | Adoptada en HIST-001 para eliminar avisos críticos; verificada con OSV sin avisos. HIST-003 no modifica la versión de Spring Boot ni incorpora dependencias críticas, por lo que sigue vigente | Luis Miguel — Product Owner (2026-12-10) |
| **EXC-006 — Decisión final de Review y revisión técnica de la PR #7 sin revisor distinto del autor (equipo unipersonal)** | `governance.md` (Aprobación → Decisión final de Review) y el Git Standard (mínimo 1 revisión técnica por persona distinta de quien generó el cambio) exigen independencia. El equipo lo forman **una sola persona** (`LuisMiguel`, también autor de la PR #7 y de los commits `lld16f`) y no hay revisor disponible; la alternativa sería bloquear indefinidamente un cambio ya validado, securizado y verificado. **No se relaja ningún umbral técnico** (cobertura, OSV, secretos, pruebas y CA1-CA5 siguen exigiéndose íntegros); la excepción afecta solo al **control de independencia de la firma**, compensado con los controles de abajo y con el riesgo residual RSK-039. Se declara como desviación visible y auditable y se limita a HIST-003; **no crea precedente automático** | **Aprobada** por Luis Miguel (Product Owner) el 2026-12-15 en «Decisión final», con RSK-039 aceptado |

EXC-001, EXC-003, EXC-004 y EXC-005 están limitadas a HIST-001 y HIST-002 (así se declara en
REVIEW-001/REVIEW-002) y **no son extensibles** a HIST-003; por eso se registra EXC-006 propia.

### Controles compensatorios de EXC-006

No sustituyen a un revisor independiente; acotan el riesgo de autocontrol y quedan acreditados en los
informes existentes:

| Control | Evidencia |
|---|---|
| Gates ejecutados por Harness distintos del autor del cambio | VALIDATION-003 (it. 1), SECURITY-003 (it. 1), DEPLOYMENT-003 (it. 1), sincronización de Documentation (`e63907d`, `9041bf5`) |
| Umbrales medidos por herramienta, no por juicio | `mvn -B clean verify` 29/29 y `All coverage checks have been met.` (JaCoCo 0.8.16); `ApiErrorController` 27/27 líneas y 15/16 ramas; duplicación 0,0 % y Quality Gate `OK` (`new_security_hotspots_reviewed = 100.0`) en SonarQube 9.9.8; OSV 0 avisos sobre 101 artefactos con control positivo de 8 avisos; `osv-scanner scan image` → `No issues found` según E0 aportado por la persona |
| Evidencia cruda versionada y citada, nunca estimada | `docs/evidence/E0-HIST-003.md` (commit `d788a0c`) con `git rev-parse HEAD = 8d39fdd`; artefactos evaluados idénticos a HEAD |
| Alcance acotado y trazado | Solo `backend/pom.xml`, `ApiErrorController`, `ApiErrorControllerTest` y documentación/informes; `frontend/` sin cambios; Dockerfile/Compose sin cambios; `git diff --stat 8d39fdd..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío |
| Ausencia de conflictos declarada por escrito | **Pendiente**: `gh pr view 7` devuelve `mergeable: UNKNOWN` y `mergeStateStatus: UNKNOWN`; la persona debe declararlo y comprobarlo antes de firmar |
| Lectura diferida del informe antes de firmar | Recomendada a la persona responsable: revisar REVIEW-003 completo y firmar en fecha posterior a su redacción |
| Completada en «Decisión final» (2026-12-15): checklist de once puntos sobre el HEAD publicado de la PR |
| Auditoría externa posterior | Compromiso de revisión externa cuando exista; si contradice la decisión, se abre el retorno que corresponda |

**Alcance de EXC-006.** Se limita a la decisión final de Review y a la revisión técnica de la PR #7 de
HIST-003 y **no crea precedente automático**: cada Loop futuro que la necesite debe registrar su propia
excepción o tramitar el cambio de framework en una rama `chore/*` (regla 11 de `AGENTS.md`). EXC-006 no
modifica `governance.md`, DESIGN-003, ADR-005 ni código, por lo que no procede Re-validación.

## Pull Request

| Campo | Valor |
|----------|----------|
| PR | #7 — https://github.com/LuisMiguel/app-house/pull/7, `feature/HIST-003-springdoc-hotspot` → `master` |
| Autor del cambio | `LuisMiguel` (autor de la PR; commits de la rama firmados por `lld16f <luis-miguel.lopez@getronics.com>`, misma persona según los antecedentes de equipo unipersonal de REVIEW-001/REVIEW-002) |
| Revisor técnico | **Ninguno asignado**: `reviewRequests` vacío, `reviews` vacío, `latestReviews` vacío, `reviewDecision` vacío |
| Revisor distinto del autor | **No** — equipo unipersonal; cubierto por **EXC-006** (aprobado) y **RSK-039** aceptado |
| Resultado de la revisión | Revisada bajo EXC-006 el 2026-12-15; sin conflictos; apruebo el merge.. PR `OPEN`, `mergeable: UNKNOWN`, `mergeStateStatus: UNKNOWN`; sin checks de CI reportados |
| Cuerpo de la PR | Referencia HIST-003, DESIGN-003, ADR-005, alcance y CA1-CA5; no nombra VALIDATION-003, SECURITY-003 ni DEPLOYMENT-003 (REV-002) |
| Alcance en la PR (`9041bf5`) | 10 ficheros, 6.473 adiciones, 10 eliminaciones; el commit local `611732b` añade DEPLOYMENT-003 y no está publicado |

## Recomendación del agente

Recomendación: **Aprobado con observaciones**

Motivo: no existen hallazgos Críticos ni Altos abiertos; los informes obligatorios del Loop Feature
(VALIDATION-003, SECURITY-003, DEPLOYMENT-003) están presentes y aprobados; Documentation se ejecutó y
sincronizó; la trazabilidad HIST-003 → DESIGN-003 → ADR-005 → código/tests → evidencia → informes → PR #7
está completa; y ni el código ni las dependencias han cambiado después del commit validado (`git diff
--stat 8d39fdd..HEAD -- backend/src backend/pom.xml frontend/src frontend/package.json` vacío), por lo que
no procede Re-validación. Los hallazgos abiertos son **Medios y Bajos** con acción planificada.

La persona responsable debe, antes de emitir la decisión final:

1. **Aprobar o rechazar EXC-006** (independencia de firma en equipo unipersonal) y aceptar o rechazar el
   riesgo residual **RSK-039**.
2. Realizar la **revisión técnica de la PR #7** (bajo EXC-006) y comprobar el estado de conflictos, que
   `gh pr view 7` devuelve como `UNKNOWN`.
3. Resolver **REV-002**: publicar el commit `611732b` (DEPLOYMENT-003) y completar la descripción de la PR
   con las referencias a los informes (con confirmación humana; nunca push automático).
4. Decidir la limpieza de **VAL-004 / RSK-034** (`M docs/backlog/HIST-007.md`) antes del merge.
5. No reescribir historial por **REV-001**; aplicar el formato `tipo: descripción` en commits futuros.
6. Planificar la medición de **DEP-001, DEP-002 y DEP-003** y la evidencia legible de **VAL-002 /
   DEP-004** en la próxima evidencia con Docker; no se sustituyen por estimaciones.

Harness de retorno (si Rechazado): — (no procede; sin bloqueos de diseño, código, documentación ni
despliegue).

No se emite decisión final: la completa una persona responsable distinta de quien generó el cambio, o la
misma persona al amparo de EXC-006 si la aprueba.

## Decisión final (persona responsable)

| Campo | Valor |
|----------|----------|
| Responsable | Luis Miguel |
| Fecha | 2026-12-15 |
| Distinto de quien generó el cambio | **No** — equipo unipersonal; amparado en **EXC-006** (aprobada en esta decisión) y con **RSK-039** aceptado |
| Decisión | Aprobado con observaciones apruebo EXC-006 y acepto RSK-039 |

> **Declaración del firmante (EXC-006).** Hago constar que soy la única persona del equipo y autor de la
> PR #7 y de los commits de esta rama, por lo que esta decisión **no cumple, en su forma ordinaria, el
> control de independencia** de `governance.md` ni el mínimo de una revisión técnica por persona distinta
> de quien generó el cambio del Git Standard. La emito al amparo de **EXC-006**, con sus controles
> compensatorios, y **acepto RSK-039** (autocertificación, Media) como riesgo residual consciente, con
> compromiso de revisión externa posterior: si esa revisión contradice esta decisión, se abre el retorno
> que corresponda. **No se relaja ningún umbral técnico**: cobertura, OSV, secretos, pruebas y CA1-CA5
> mantienen íntegros los resultados de VALIDATION-003, SECURITY-003 y DEPLOYMENT-003, y no procede
> Re-validación porque código y dependencias no cambian desde `8d39fdd`. EXC-006 se limita a HIST-003 y no
> crea precedente automático.

**Checklist de revisión técnica de la PR #7** (control compensatorio de EXC-006; marcar tras comprobar
realmente la PR, no de memoria):

- [X] El diff de la rama frente a `master` se limita a `backend/pom.xml`, `ApiErrorController.java`,
      `ApiErrorControllerTest.java`, `docs/` y `backend/README.md`; sin cambios en `frontend/` ni en
      artefactos de despliegue (`Dockerfile`, Compose).
- [X] `backend/pom.xml` fija `springdoc.version` = `3.3.0` y no hay otras versiones alteradas.
- [X] `ApiErrorController` enumera los siete verbos (`GET, HEAD, POST, PUT, PATCH, DELETE, OPTIONS`), sin
      `TRACE`, con Javadoc de justificación, y el cuerpo del método y `resolve*` no cambian.
- [X] `ApiErrorControllerTest` contiene las pruebas de 400 (GET) y 415 (POST), además de 500/404/405.
- [X] Sin secretos, credenciales ni `.env` versionados en ningún fichero del diff.
- [X] Contrato OpenAPI sin cambios: `docs/api/openapi.json` intacto, `info.title = app-house API`,
      `info.version = v1` y siete operaciones en `/error`; única diferencia tolerada `servers`.
- [X] Quality Gate de SonarQube `OK` con `new_security_hotspots_reviewed = 100` y hotspot
      `AaJ5ViK1nsZ_u5pO2il3` (`ApiErrorController.java:38`) en `REVIEWED`/`SAFE`, con justificación en
      ADR-005, DESIGN-003 y el Javadoc.
- [X] OSV sobre el árbol resuelto sin avisos, con control positivo verificado (SECURITY-003).
- [X] Trazabilidad completa: HIST-003 → DESIGN-003 (it. 2, aprobada) → ADR-005 (aprobado) →
      `8d39fdd` → VALIDATION-003 → SECURITY-003 → DEPLOYMENT-003 → `E0-HIST-003` → PR #7 → REVIEW-003.
- [X] Hallazgos abiertos con acción planificada o sucesor: REV-001, REV-002, VAL-002/DEP-004,
      VAL-004/RSK-034, DEP-001/002/003, SEC-001 (BOM) y DEP-005/SEC-003 (`.dockerignore`).
- [X] Descripción de la PR #7 actualizada con las referencias a VALIDATION-003, SECURITY-003 y
      DEPLOYMENT-003 (cierre de REV-002) y rama publicada sin commits locales pendientes.
- [X] Estado de conflictos de la PR comprobado y sin conflictos (`mergeable` distinto de `CONFLICTING`).

## Observaciones

- **Iteraciones:** Architecture 2/3 (iteración 1 sin aprobación; iteración 2 aprobada y convalidada),
  Development Backend 1/3, Validation 1/3, Security 1/3, Documentation 1 sincronización, DevOps 1/3,
  Review 1/3. Ningún Harness supera el máximo de 3 iteraciones por Loop.
- **Hallazgos previos de los informes:** VAL-001 y VAL-003 de VALIDATION-003 quedan cerrados en esta
  revisión (E0 versionada en `d788a0c`; PR #7 abierta); VAL-002 y VAL-004 siguen abiertos. SEC-001 de
  SECURITY-002 y SEC-004 de SECURITY-002 quedaron cerrados en SECURITY-003. Los hallazgos de HIST-002 que
  permanecen abiertos (SEC-003 y DEP-005 del `.dockerignore`) están fuera del alcance de HIST-003 y tienen
  sucesor en HIST-004.
- **Métricas de operación:** los valores de Docker/evidencia proceden de `docs/evidence/E0-HIST-003.md`,
  **aportada por la persona** (regla 12 de `AGENTS.md`); este agente no ejecuta Docker, pruebas ni
  análisis y no los estima ni completa. Las métricas sin umbral definido en Governance son informativas;
  DEP-001/DEP-002/DEP-003 se registran como no medidas.
- **Límites de esta preparación:** no se ha hecho merge, no se ha aprobado ni comentado la PR, no se han
  modificado otros artefactos y no se ha ejecutado ninguna herramienta de medición. Las comprobaciones de
  estado se hicieron con `git` y `gh pr view 7`; el único fichero creado es este `REVIEW-003.md`, sin
  commit, que commitea la persona junto con su decisión.
