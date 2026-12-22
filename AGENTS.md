# AGENTS.md — Reglas del proyecto

Framework ligero: **5 agentes, 1 documento normativo, 2 paradas humanas**.
Todo lo normativo (gates, severidades, aprobaciones) está en `docs/framework/FRAMEWORK.md`.
Ante conflicto: FRAMEWORK > seguridad > testing > Spring/Angular/Git.

## Flujo

`/feature ID` · `/bugfix ID` · `/refactor ID` → **architect** diseña → **G1: tú apruebas el diseño** → **dev** → **devops** (si aplica) → **verify** → **review** → **G2: tú decides**.

Entre G1 y G2 los agentes trabajan solos: si una etapa falla, vuelven a la etapa responsable y reintentan (máx. 3 por etapa). Solo te interrumpen para lo de la tabla siguiente.
Si la sesión se corta o tras una parada: `/resume ID`. Si tu opencode no deja a `architect` lanzar subagentes, ejecuta tú cada etapa: `/dev ID` → `/devops ID` (si aplica) → `/verify ID` → `/review ID` → `/resume ID` (G2). Para ver el estado: `/status ID`.

## Qué aprueba una persona, por qué y cómo

| Qué | Por qué lo decide una persona | Cuándo | Cómo se aprueba |
|---|---|---|---|
| **G1 · Diseño** (DESIGN, ADR, plan) | Un agente no aprueba su propio diseño; todo lo posterior se construye sobre él | Antes de escribir código | Ficha al inicio del DESIGN. Responde `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **G2 · Decisión final** | Independencia: decide alguien distinto de quien generó el cambio | Tras `review`, antes del merge | Ficha al inicio del REPORT. Mismas tres respuestas |
| Excepciones a un estándar y riesgos aceptados | Rompen una regla permanente o asumen impacto | Se listan en la ficha de G2 | Se aprueban junto con G2 |
| `git push`, PR, merge | Acciones compartidas o irreversibles | Cuando el agente las necesita | Confirmación en el momento; el merge es siempre tuyo |

Todo lo demás es autónomo: ramas, commits locales, ejecutar pruebas, construir y levantar contenedores en `dind`, corregir fallos, actualizar README/OpenAPI.

## Reglas comunes

1. **Origen.** Todo trabajo parte de `docs/backlog/<ID>.md` (historia, requisito, incidencia o deuda técnica). Sin origen o sin Definition of Ready: parar y preguntar.
2. **Artefactos por ID de origen**, sin numeración: `DESIGN-<ID>.md`, `REPORT-<ID>.md` (uno por cambio, se actualiza en cada iteración). Solo los ADR son secuenciales (`ADR-001`…) porque sobreviven al cambio.
3. **Git.** Ramas `feature|bugfix|refactor|hotfix/<id>-resumen`. Nunca commits en `main`. Commits `tipo: descripción` (feat, fix, refactor, docs, test, chore) citando el origen, en inglés. Nunca push, merge ni reescribir historia sin confirmación.
4. **Secretos** solo por variables de entorno. No leer ni imprimir `.env`.
5. **Métricas honestas.** Cobertura, duplicación, vulnerabilidades y resultados de pruebas salen solo de la salida de una herramienta ejecutada. Si no se puede medir: hallazgo, nunca estimación.
6. **Subagentes** no preguntan a la persona: si falta algo, se detienen y lo devuelven en su bloque de resultado.
7. **Cambios del framework** (agentes, plantillas, estándares) en su propia rama `chore/*`.

## Carga bajo demanda

No cargues todo. Lee `FRAMEWORK.md` una vez y, según el alcance: `docs/framework/standards/{spring,angular,testing,git}.md`. Formatos en `docs/templates/`.

## Estructura asumida

```text
backend/  frontend/  scripts/  docs/{backlog,design,adr,reports,framework,templates}/
```

## Entorno

Servicios (desde este contenedor, no `localhost`): `postgres:5432` (`appdb`), `redis:6379` (con contraseña), `sonarqube:9000` (Community Build 26.12). Angular: `ng serve --host 0.0.0.0`.
Docker: CLI contra el daemon aislado `dind` (`DOCKER_HOST=tcp://dind:2375`); no es el Docker del host y no se cambia. Los puertos de lo que se lance publican en `dind`: usa `http://dind:<puerto>`. Testcontainers: si no alcanza los puertos, prueba `TESTCONTAINERS_HOST_OVERRIDE=dind` (no verificado).
MCP por agente: `context7` (architect, dev), `playwright` (dev, verify; solo localhost o `dind`, nunca webs externas), `sonarqube` (verify), `angular-cli` (dev). `devops` y `review` no usan ninguno. Ningún agente lee ni imprime tokens (`SONAR_TOKEN*`, `GH_TOKEN`).

## Idioma

Documentación y respuestas en español; identificadores y commits en inglés.
