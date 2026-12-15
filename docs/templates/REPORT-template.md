# REPORT-<ID>

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si <ID> (<título>) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Aprobado / Aprobado con observaciones / Rechazado → vuelve a: … · Motivo en una línea |
| **Verificado (ver Gates)** | N de N gates cumplidos · hallazgos abiertos: C/A/M/B = 0/0/n/n |
| **Debes mirar tú** | <máx. 5: excepciones a aprobar, riesgos que aceptas, revisor técnico de la PR, evidencia aportada por personas, lo no medible> |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen · Loop · DESIGN · PR / rama · Commit verificado · Iteraciones (dev n, verify n, devops n)

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅/❌/n.a. | comando | sha |
| 2 | Pruebas (ejecutadas / fallidas) | | | |
| 3 | Cobertura nuevo-modificado (global: informativa) | | | |
| 4 | Duplicación | | | |
| 5 | Criterios de aceptación | | | |
| 6 | Secretos | | | |
| 7 | Vulnerabilidades críticas | | | |
| 8 | Seguridad de código | | | |
| 9 | Regresión (Bugfix) | | | |
| 10 | Tests intactos (Refactor) | | | |
| 11 | Documentación | | | |
| 12 | Operación | | | |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna / lista (si alguna cambia una decisión aprobada → reabre G1).

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: número, autor, revisor técnico, ¿distinto del autor?

## Operación (solo si aplica)

Resumen de gate 12 y métricas "no medido" con el comando para medirlas. Si no aplica: "No aplica: el cambio no toca config, Docker, scripts, dependencias ni variables de entorno".

## Detalle de verificación (solo valores medidos)

Cobertura, duplicación, dependencias (vulnerables / desactualizadas), comandos ejecutados.

## Historial

- it.1 (fecha): resultado y motivo en una línea.
