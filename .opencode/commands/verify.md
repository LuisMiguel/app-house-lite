---
description: "Etapa verificación (modo manual): /verify ID [notas]"
agent: verify
subagent: true
---
Etapa: verificación. Origen: $1. Lee `docs/design/DESIGN-$1.md` (G1 debe estar aprobado) y, si existe, `docs/reports/REPORT-$1.md`. Sigue tu procedimiento.
Al terminar, devuelve tu bloque de resultado e indica el siguiente comando: `/review $1` si todo está OK; si no, `/dev $1` con los hallazgos.

Notas (pueden estar vacías): $2
