---
description: "Etapa operación (modo manual): /devops ID [notas]"
agent: devops
subagent: true
---
Etapa: operación. Origen: $1. Lee `docs/design/DESIGN-$1.md` (G1 debe estar aprobado) y, si existe, `docs/reports/REPORT-$1.md`. Sigue tu procedimiento.
Al terminar, devuelve tu bloque de resultado e indica el siguiente comando: `/verify $1`.

Notas (pueden estar vacías): $2
