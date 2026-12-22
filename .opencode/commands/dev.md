---
description: "Etapa desarrollo (modo manual): /dev ID [notas]"
agent: dev
subagent: true
---
Etapa: desarrollo. Origen: $1. Lee `docs/design/DESIGN-$1.md` (G1 debe estar aprobado) y, si existe, `docs/reports/REPORT-$1.md`. Sigue tu procedimiento.
Al terminar, devuelve tu bloque de resultado e indica el siguiente comando: `/devops $1` si el DESIGN lo marca; si no, `/verify $1`. Si hay bloqueos, indícalo.

Notas (pueden estar vacías): $2
