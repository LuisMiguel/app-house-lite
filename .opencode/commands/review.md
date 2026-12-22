---
description: "Etapa revisión (modo manual): /review ID [notas]"
agent: review
subagent: true
---
Etapa: revisión. Origen: $1. Lee `docs/design/DESIGN-$1.md` (G1 debe estar aprobado) y, si existe, `docs/reports/REPORT-$1.md`. Sigue tu procedimiento.
Al terminar, devuelve tu bloque de resultado e indica el siguiente comando: `/resume $1` para que architect presente la ficha G2.

Notas (pueden estar vacías): $2
