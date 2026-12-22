---
description: "Retoma un Loop tras una parada o tras aportar evidencia: /resume ID [notas]"
agent: architect
subagent: false
---
Retoma el Loop del origen $1. Sin modificar nada todavía, deduce el estado: `DESIGN-$1.md` (¿G1 aprobado?), `REPORT-$1.md` (gates, iteraciones, hallazgos abiertos, decisión) y `git status`/`git log` de la rama.
Continúa desde la primera etapa pendiente según tu Fase 2 (o pide G1/G2 si toca). No repitas etapas cuyo resultado sigue vigente.
Si no tienes la herramienta `subagent`, en lugar de invocar un subagente indica el siguiente comando manual (`/dev`, `/devops`, `/verify`, `/review`); si la etapa pendiente es G2, presenta la ficha.

Notas de la persona (decisión, excepción concedida, etc.): $2
