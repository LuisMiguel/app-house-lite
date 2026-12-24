# FRAMEWORK — Reglas normativas

Única fuente de verdad. Los agentes la leen una vez; las reglas de cada etapa están en su propio agente.

## 1. Tipo de cambio y modo

| Loop | Modo de diseño |
|---|---|
| Feature | Completo |
| Bugfix / Refactor / Hotfix | Ligero (nota breve en el DESIGN), salvo escalado |

**Escalado a Completo** si el cambio: modifica contratos de API públicos · cambia el modelo de datos · afecta a seguridad · afecta a más de un módulo o sus límites · requiere una decisión que merezca ADR.
Hotfix = Bugfix urgente: no se omite ninguna etapa ni G1.

## 2. Definition of Ready y de Done

Hay origen registrado, alcance claro, criterios de aceptación y dependencias/prioridad conocidas.
Bugfix: pasos de reproducción y comportamiento esperado. Refactor: comportamiento observable intacto, cobertura igual o mayor.

**Done:** todos los gates aplicables cumplidos (REPORT) · sin hallazgos Crítico/Alto abiertos · README/OpenAPI al día · PR revisada por una persona distinta del autor · G2 en Aprobado o Aprobado con observaciones.

## 3. Etapas

| Etapa | Agente | Aplica | Produce |
|---|---|---|---|
| Diseño | architect | siempre | `DESIGN-<ID>.md` (+ ADR si hay decisión relevante) |
| **G1** | persona | siempre | aprobación del diseño |
| Desarrollo | dev | siempre (backend y/o frontend según el plan) | código, tests, README/OpenAPI si cambian |
| Operación | devops | Feature siempre; Bugfix/Refactor solo si cambia config, Docker, scripts, dependencias o variables de entorno | artefactos de despliegue y sección Operación del REPORT |
| Verificación | verify | siempre | secciones de calidad y seguridad del REPORT |
| Revisión | review | siempre | ficha de decisión del REPORT |
| **G2** | persona | siempre | decisión final |

`devops` va antes de `verify` para que este revise también los ficheros de despliegue.
La documentación la actualiza `dev` como parte de "hecho" y `verify` la comprueba (gate 11): no hay etapa aparte.

## 4. Gates

Cada gate solo se da por cumplido con la **fuente** indicada. Si no se puede medir: hallazgo Alta "no verificable" y el gate falla.

| # | Gate | Umbral | Fuente | Etapa | Si falla vuelve a |
|---|---|---|---|---|---|
| 1 | Compila | 0 errores | `mvn`/`ng build` | verify | dev |
| 2 | Pruebas | 0 fallidas | `mvn test`/`ng test` | verify | dev |
| 3 | Cobertura de código nuevo/modificado | ≥ 80 % (la global es informativa) | JaCoCo vía `scripts/jacoco-coverage.py` (nivel clase) o medidas *new code* de Sonar / `--code-coverage` | verify | dev |
| 4 | Duplicación | ≤ 5 % | SonarQube (MCP `sonarqube` o su API) | verify | dev |
| 5 | Criterios de aceptación | todos con evidencia | test, ejecución o código | verify | dev (architect si el diseño no los cubre) |
| 6 | Secretos | 0 en código, config e imágenes | `grep` + hotspots Sonar | verify, devops | dev |
| 7 | Vulnerabilidades críticas | 0 | OWASP DC / `npm audit` / OSV con consulta de control | verify | dev |
| 8 | Seguridad de código | validación de entrada, errores centralizados, sin datos sensibles en logs/endpoints | lectura con fichero:línea | verify | dev |
| 9 | Bugfix: regresión | el test falla sin el arreglo y pasa con él | worktree en el commit base | verify | dev |
| 10 | Refactor: tests intactos | 0 tests borrados, desactivados o con aserciones cambiadas | `git diff` de tests | verify | dev |
| 11 | Documentación | README/OpenAPI al día si cambió API o comportamiento | `git diff` | verify | dev |
| 12 | Operación (si aplica) | versiones fijadas, no root, servicio healthy, recuperación, build reproducible | lectura estática + `docker build`/`compose` ejecutados (daemon `dind`) | devops | devops |
| 13 | Trazabilidad | origen → DESIGN → código → tests → REPORT → PR | referencias | review | architect |

Informativos (se registran, no bloquean): complejidad, rendimiento, dependencias desactualizadas sin vulnerabilidad (Media/Baja), warnings.
Nota: dependencias con vulnerabilidad crítica bloquean; desactualizadas sin vulnerabilidad, no.

## 5. Severidad

**Crítica** bloquea producción (pérdida de datos, vulnerabilidad crítica) · **Alta** impacto funcional importante · **Media** impacto limitado · **Baja** mejora recomendada.
Regla única: **cualquier hallazgo Crítico o Alto abierto, o gate fallido, bloquea**. Media y Baja se registran con acción planificada.
IDs: `VAL-` calidad, `SEC-` seguridad, `DEP-` operación, `REV-` revisión, `RSK-` riesgos. La numeración es global (un ID no se repite entre informes); el siguiente ID libre se obtiene con `python3 scripts/next-finding-id.py`.

## 6. Aprobaciones

Una persona responsable decide dos veces; los agentes preparan una **ficha** (primera sección de DESIGN y REPORT) con: qué apruebas, por qué lo decides tú, qué se ha verificado, qué debes mirar tú y cómo responder.

**G1 · Diseño.** Antes de escribir código. Ligero: basta una confirmación breve y explícita sobre la nota de análisis. La revisión técnica de la PR no sustituye a G1.

**G2 · Decisión final.** La toma una persona distinta de quien generó el cambio. El agente solo recomienda.

| Decisión | Condición |
|---|---|
| Aprobado | Sin hallazgos abiertos ni riesgos sin mitigar |
| Aprobado con observaciones | Solo Media/Baja abiertos, cada uno con acción planificada |
| Rechazado | Algún Crítico/Alto abierto, riesgo sin mitigar, gate fallido, evidencia o trazabilidad ausentes |

**Excepciones** a un estándar: documentadas con justificación técnica y aprobadas en G2. El hallazgo mantiene su severidad real ("aceptado por EXC-n").
La PR necesita además un revisor técnico distinto del autor (git.md).

## 7. Control del flujo

- **Retorno ante fallo:** se vuelve a la etapa de la columna "Si falla vuelve a" y se reejecutan solo las comprobaciones afectadas (ver reverificación).
- **Máximo 3 iteraciones por etapa.** Después se para con resumen de bloqueos. Un Crítico irresoluble escala de inmediato.
- **Paradas del agente:** falta información de Ready · el cambio exige excepción a un estándar · el alcance real excede el aprobado · falta G1.
- **Reverificación por diferencias:** tras un cambio se reejecuta solo lo que su diff afecta (código → gates 1-8, 9-11 según Loop; manifiestos de dependencias → gate 7; config/Docker → 6 y 12; solo docs → 11). Un resultado previo se reutiliza citando el commit en que se midió.
- **Se invalida G1** si cambia una decisión de diseño o un ADR después de aprobarse. Sincronizar el REPORT con lo implementado (desviaciones) no lo invalida salvo que cambie una decisión.
- **Se invalida lo verificado** si el código cambia después de verify: review comprueba con `git diff --stat <commit verificado>..HEAD`.

## 8. Políticas resumidas

- **Seguridad:** variables de entorno, validación de entrada, errores centralizados (backend y frontend). Prohibido: secretos o contraseñas en repo, datos sensibles en logs.
- **Pruebas** (`docs/framework/standards/testing.md`): cobertura ≥ 80 % exigida ya en dev; casos felices, erróneos y límite.
- **Git** (`docs/framework/standards/git.md`): la PR se abre tras el primer commit de dev, se actualiza en cada etapa y su merge solo ocurre tras G2.
- **Documentación:** diseño cuando aplique, OpenAPI y README al día cuando aplique.

## 9. Artefactos

| Artefacto | Ruta | Lo escribe | Obligatorio |
|---|---|---|---|
| DESIGN | `docs/design/DESIGN-<ID>.md` | architect | siempre |
| ADR | `docs/adr/ADR-NNN.md` | architect | solo con decisión arquitectónica relevante |
| REPORT | `docs/reports/REPORT-<ID>.md` | verify, devops y review (cada uno su sección); G2 lo registra architect | siempre |

Los artefactos no se borran; la versión vigente es la última y el historial está en git.
