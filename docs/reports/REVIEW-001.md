<!-- Reemisión 2026-12-14: incorpora EXC-005 (cierre sin revisor independiente, equipo unipersonal),
     actualiza el estado de los hallazgos tras el merge de la PR #1 y de HIST-002, y deja la
     «Decisión final» para la persona responsable. Preparado por el Harness Review. -->

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | REVIEW-001 |
| Loop | Feature |
| Elemento de origen | HIST-001 — Esqueleto del backend (`docs/backlog/HIST-001.md`) |
| Pull Request | #1 — https://github.com/LuisMiguel/app-house/pull/1 (rama `feature/HIST-001-backend-skeleton` → `master`); mergeada (**no verificada** en esta reemisión) |
| Iteraciones del Loop (por Harness) | Architecture 3 (límite alcanzado); Development Backend 3; Validation 3 (límite alcanzado); Security 2; Documentation 1; DevOps 1; Review 2 (esta reemisión) |
| Fecha | 2026-12-14 |

## Artefactos revisados

| Artefacto | Referencia | Estado |
|-----------|------------|--------|
| DESIGN | DESIGN-001 (iteración 3, aprobada el 2026-12-09) | Aprobado |
| ADR | ADR-001 (estructura hexagonal, aprobado el 2026-12-07) | Aprobado |
| VALIDATION | VALIDATION-001 (iteración 3) | Aprobado |
| SECURITY | SECURITY-001 (iteración 2) | Aprobado |
| DEPLOYMENT | DEPLOYMENT-001 (iteración 1) + EXC-001 aprobada el 2026-12-10 | Aprobado |
| Documentación | `backend/README.md`, `docs/api/openapi.json`, DESIGN-001/ADR-001 sincronizados (`20168c6`) | Actualizada |

## Omisiones (Bugfix y Refactor)

| Harness | Ejecutado | Motivo si se omitió (el cambio no afecta a...) |
|---------|-----------|-----------------------------------------------|
| Documentation | Sí | N/A — Feature: ejecutado |
| DevOps | Sí | N/A — Feature: ejecutado; despliegue fuera de alcance con EXC-001 |

## Resumen ejecutivo

HIST-001 crea el esqueleto del backend: Maven, Java 21, Spring Boot 4.2.x (EXC-002), arquitectura
hexagonal por dominios (ADR-001), `GET /api/v1/ping`, manejo global de errores con `/error`
centralizado, contrato OpenAPI publicado y 27 pruebas con cobertura global del 89,61 % de línea
(91,89 % sin el bootstrap), duplicación 0,0 % (VALIDATION-001, iteración 3). SECURITY-001 no deja
vulnerabilidades críticas ni altas. El código está en `master` y es la base sobre la que se
ejecutaron HIST-002 y las mediciones posteriores.

No hay hallazgos Críticos ni Altos abiertos. Quedan hallazgos Medios y Bajos, la mayoría con
elemento de origen sucesor (HIST-003, HIST-004, HIST-005, HIST-006). El defecto de gobernanza
detectado en la reemisión es que la decisión final de Review **nunca se emitió**: la tabla estaba
vacía. Se cubre con **EXC-005** (equipo unipersonal), con riesgo residual **RSK-026**.

## Hallazgos pendientes

| ID | Informe | Severidad | Estado | Acción planificada |
|----|---------|-----------|--------|--------------------|
| VAL-009 / SEC-009 | VALIDATION-001 / SECURITY-001 | Media | **Abierto — transferido a HIST-003** | Hotspot `java:S3752` en `ApiErrorController.java:27`; HIST-003 lo resuelve restringiendo el mapeo a los verbos servidos o marcándolo «Safe» con justificación. Es el mismo asunto que VAL-005/SEC-004 de HIST-002 |
| REV-001 | Review (este informe) | Media | **Abierto — transferido a HIST-006** | La PR #1 incluyó commits ajenos a HIST-001 (`3947688`, `6a40fed`) y un mensaje fuera de formato. El merge ya se produjo; se cierra como desviación de proceso documentada, sin reescribir historial (regla: nunca reescribir historia publicada sin autorización humana) |
| VAL-012 | VALIDATION-001 | Baja | **Abierto — sin dueño asignado** | Añadir pruebas de las ramas 400 `MALFORMED_REQUEST` y 415 `UNSUPPORTED_MEDIA_TYPE` de `ApiErrorController` (4 líneas sin cubrir). No está en el alcance de HIST-003..HIST-006 tal como están redactados: requiere asignación explícita |
| DEP-004 | DEPLOYMENT-001 | Baja | **Abierto — sin dueño asignado** | Maven Wrapper o versión de Maven fijada. HIST-002 lo excluyó expresamente de su alcance |
| VAL-011 | VALIDATION-001 | Baja | **Abierto — no verificable en esta reemisión** | Higiene del árbol de trabajo (cambios de framework/agentes fuera de alcance). Sin shell en el entorno de esta reemisión no se puede comprobar el estado actual; se mantiene abierto |
| DEP-001 | DEPLOYMENT-001 | Baja | **Cerrado de hecho** | `backend/Dockerfile` existe en `master` (HIST-002) |
| DEP-002 | DEPLOYMENT-001 | Baja | **Cerrado de hecho** | `docker-compose.yml` existe en `master` (HIST-002) |
| DEP-003 | DEPLOYMENT-001 | Baja | **Cerrado de hecho** | `.env.example` existe en `master` (HIST-002) |

Hallazgos resueltos durante el Loop: VAL-001, VAL-002, VAL-004, VAL-005, VAL-006, VAL-007, VAL-008,
VAL-010, SEC-001 a SEC-008. VAL-003 quedó resuelto operativamente con la publicación de la rama y la
PR #1.

## Riesgos abiertos

| ID | Riesgo | Severidad | Mitigación |
|----|---------|---------|------------|
| RSK-026 | **Autocertificación**: la decisión final de HIST-001 la firma la misma persona que generó el cambio (EXC-005), sin contrapeso humano | Media | Controles compensatorios de EXC-005; si se incorpora un revisor independiente, su revisión prevalece y puede reabrir la decisión. **Aceptado por la persona responsable el 2026-12-14** |

Riesgos cerrados: RSK-001 a RSK-011 (cobertura, springdoc, sin JPA, ArchUnit, EXC-001, API docs solo
en `local`, sin fuga de traza, fixture en test, correcciones de las iteraciones 2 y 3, EXC-002).

### Aceptación formal de riesgos

| Riesgo | Aceptado por | Fecha | Alcance de la aceptación | Justificación | Se re-evalúa si… |
|---|---|---|---|---|---|
| RSK-026 | Luis Miguel — Product Owner | 2026-12-14 | Únicamente HIST-001 (decisión final de REVIEW-001) | Equipo unipersonal: no existe una persona distinta del autor para revisar. Se compensa con gates ejecutados por Harness distintos (VALIDATION-001, SECURITY-001, DEPLOYMENT-001), umbrales medidos por herramienta (27/27, JaCoCo ≥ 80 %, duplicación 0,0 %, OSV 0 avisos), alcance acotado al backend y sin secretos | Se incorpora una persona al equipo; una revisión externa contradice esta decisión; aparece un hallazgo Alto o Crítico sobre HIST-001; o se usa el Quality Gate de SonarQube en CI |

> Declaro que asumo el riesgo residual RSK-026 descrito arriba, en el alcance indicado, y que esta
> aceptación no altera ningún umbral técnico, ni las mediciones de VALIDATION-001 y SECURITY-001,
> ni los hallazgos abiertos, que siguen con su acción planificada.

## Trazabilidad

| Elemento | Referencia | Estado |
|------------|------------|------------|
| Elemento de origen | HIST-001 — `docs/backlog/HIST-001.md` (prioridad Alta, sin dependencias, CA1-CA6) | OK |
| Diseño | DESIGN-001 iteración 3, aprobada el 2026-12-09 | OK |
| ADR | ADR-001, aprobado el 2026-12-07 | OK |
| Código | `backend/src/main/java/com/apphouse/**` | OK |
| Test | `backend/src/test/java/**` (27 pruebas, 0 fallos) | OK |
| Documentación | `backend/README.md`, `docs/api/openapi.json`, DESIGN-001/ADR-001 sincronizados (`20168c6`) | OK |
| Informes | VALIDATION-001, SECURITY-001, DEPLOYMENT-001 | OK |
| Pull Request | #1, `feature/HIST-001-backend-skeleton` → `master`, mergeada | OK (**no verificada** en esta reemisión) |

El código de `backend/src` no cambió desde el commit validado `35bd07d` hasta el merge; los commits
posteriores son documentación y cambios de framework ajenos a la aplicación. Las mediciones de
VALIDATION-001 y SECURITY-001 siguen aplicables.

## Excepciones a estándares

| Excepción | Justificación técnica | Aprobada por |
|-----------|-----------------------|--------------|
| EXC-001 — Despliegue fuera del alcance de HIST-001 | El alcance aprobado excluye Docker, Compose y CI (`DESIGN-001:65`); DEP-001..DEP-003 se atendieron en HIST-002, ya en `master` | Luis Miguel — Product Owner (2026-12-10) |
| EXC-002 — Spring Boot 4.2.x frente al 3.x de `spring.md` | SECURITY-001 detectó 9 avisos críticos en Spring MVC 6.2/Tomcat 10.1; se adopta Boot 4.2.0 con Spring Framework 7.1.0 y Tomcat 11.0.27, verificados con OSV sin avisos. Se ampara en la jerarquía normativa (Security > Standards tecnológicos) | Luis Miguel — Product Owner (2026-12-10) |
| **EXC-005 — Decisión final de Review sin revisor distinto del autor (equipo unipersonal)** | `governance.md` exige que la decisión la tome una persona distinta de quien generó el cambio. El equipo lo forman **una sola persona** (`LuisMiguel`, autor de la PR #1) y no hay revisor disponible. **No se relaja ningún umbral técnico**; solo el control de independencia de la firma, compensado con los controles de abajo y con RSK-026. Se limita a HIST-001 y **no crea precedente automático** | Luis Miguel — Product Owner (2026-12-14) |

### Controles compensatorios de EXC-005

| Control | Evidencia |
|---|---|
| Gates ejecutados por Harness distintos del autor | VALIDATION-001 (it. 3), SECURITY-001 (it. 2), DEPLOYMENT-001 (it. 1), Documentation (`20168c6`) |
| Umbrales medidos por herramienta | `mvn verify` 27/27; JaCoCo `check` ≥ 0,80; cobertura 89,61 % global (91,89 % sin bootstrap); duplicación 0,0 % (SonarQube); OSV 0 avisos en los artefactos consultados (SECURITY-001) |
| Alcance acotado | Backend exclusivamente; sin frontend, base de datos ni Redis |
| Sin secretos | Búsquedas de SECURITY-001 sin coincidencias; sin credenciales en configuración |
| Declaración del firmante | Sección «Decisión final» |
| Auditoría externa posterior | Revisión por persona ajena al equipo cuando exista; su resultado prevalece |

## Pull Request

| Campo | Valor |
|----------|----------|
| PR | #1 — https://github.com/LuisMiguel/app-house/pull/1, `feature/HIST-001-backend-skeleton` → `master` |
| Autor del cambio | `LuisMiguel` (commits de código por `luis-miguel-getronics`; commits de Harness por Documentation y DevOps) |
| Revisor técnico | **Ninguno asignado** (no existe otra persona en el equipo) |
| Revisor distinto del autor | **No** — cubierto por EXC-005 y RSK-026 |
| Resultado de la revisión | Mergeada en `master`; estado de la PR **no verificado** en esta reemisión (sin acceso a GitHub desde el entorno) |

## Recomendación del agente

Recomendación: **Aprobado con observaciones**

Motivo: no existen hallazgos Críticos ni Altos abiertos; los informes obligatorios del Loop Feature
están presentes y aprobados; la trazabilidad HIST-001 → DESIGN-001 → ADR-001 → código → pruebas →
informes → PR #1 está completa; el código está en `master` y sostiene HIST-002. Los hallazgos
abiertos son Medios y Bajos, con acción planificada y, en su mayoría, elemento de origen sucesor.
La decisión final queda condicionada a que la persona responsable la emita al amparo de EXC-005.

## Decisión final (persona responsable)

| Campo | Valor |
|----------|----------|
| Responsable | Luis Miguel |
| Fecha | 2026-12-14 |
| Distinto de quien generó el cambio | **No** — amparado en **EXC-005** (equipo unipersonal); **RSK-026** aceptado por Luis Miguel el 2026-12-14 |
| Decisión | **Aprobado con observaciones**, conforme a la recomendación del informe: se ratifican EXC-001 y EXC-002 (aprobadas el 2026-12-10) y se aprueba EXC-005 con su riesgo residual RSK-026. Los hallazgos abiertos (VAL-009/SEC-009, REV-001, VAL-011, VAL-012, DEP-004) quedan con acción planificada y sucesor asignado, salvo VAL-012 y DEP-004, que requieren asignación explícita antes de la siguiente historia |

> **Declaración del firmante.** Hago constar que soy la única persona del equipo y autor de la PR #1, por lo que esta decisión no cumple el control de independencia de `governance.md` en su forma ordinaria; la emito al amparo de EXC-005, con los controles compensatorios y RSK-026 registrados, sin alterar ningún umbral técnico ni las mediciones de VALIDATION-001 y SECURITY-001.

## Observaciones

- **Cierre tardío:** la decisión final de HIST-001 nunca se emitió; el Loop se dio por cerrado de
  hecho al mergearse la PR #1 y al usarse el código como base de HIST-002. Esta reemisión regulariza
  el cierre con EXC-005 y RSK-026. No cambia ninguna decisión técnica ni ninguna medición.
- **Iteraciones agotadas:** Architecture 3/3 y Validation 3/3. Cualquier corrección nueva debe
  escalarse a una persona, no abrir una cuarta iteración.
- **Hallazgos sin dueño:** VAL-012 y DEP-004 no están en el alcance de HIST-003..HIST-006; requieren
  asignación explícita o un elemento de origen nuevo.
- **Desviaciones de proceso recurrentes:** commits directos en `master` (`1b7bc1d`, `1a1b446`,
  `1017ce`, `24cdcd6`) y mensajes fuera de formato. Se acumulan en HIST-006.
- **Límites de esta reemisión:** no se ha consultado la PR ni el estado del árbol de trabajo (el
  entorno no dispone de shell ni de acceso a GitHub en esta sesión); las cifras proceden de los
  informes y del código leído.