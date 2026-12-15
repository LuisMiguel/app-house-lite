---
description: "Estado de un Loop y siguiente paso (solo lectura): /status ID"
agent: architect
subagent: false
---
Sin modificar ficheros ni hacer commits, informa del estado del Loop de $1 leyendo `docs/backlog/$1.md`, `DESIGN-$1.md`, `REPORT-$1.md`, `docs/evidence/$1.md` y `git status` / `git log` (la PR no es consultable aquí: indícala como "no verificado").

Responde solo con:
1. Tabla: etapa · ejecutada (sí/no/n.a.) · iteración · resultado.
2. Qué necesita una persona (G1, G2, evidencia, excepciones) y etapas con 3 iteraciones agotadas.
3. El siguiente comando exacto (normalmente `/resume $1`).
