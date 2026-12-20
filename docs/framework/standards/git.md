# Git Standard

## Objetivo

Garantizar trazabilidad, calidad y gobernanza del código fuente.

Este estándar complementa y nunca sustituye a `FRAMEWORK.md`.

---

## Alcance

Aplica a:

- Repositorios
- Branches
- Commits
- Pull Requests
- Releases

---

## Principios

- Trazabilidad
- Revisabilidad
- Reproducibilidad
- Seguridad

---

## Obligatorio

### Branching

feature/*
bugfix/*
refactor/*
hotfix/*
release/*

Correspondencia con Loops:

- feature/* → Loop Feature.
- bugfix/* → Loop Bugfix.
- refactor/* → Loop Refactor.
- hotfix/* → Loop Bugfix con prioridad urgente.
- release/* → fuera del alcance de los Loops (gestión de versiones).

### Commits

Formato:

tipo: descripción

Tipos permitidos:

feat, fix, refactor, docs, test, chore

Ejemplos:

feat: add patient search

fix: correct pagination

refactor: simplify service layer

docs: update OpenAPI

### Pull Requests

Toda funcionalidad debe pasar por Pull Request.

Ciclo de vida:

1. La abre `dev` tras su primer commit (con confirmación), vinculada al origen y al DESIGN.
2. Se actualiza con el estado de cada etapa (devops, verify, review), enlazando `REPORT-<ID>.md`.
3. La evalúa `review` (recomendación) y la revisa técnicamente una persona distinta del autor.
4. Solo se hace merge tras G2 con Aprobado o Aprobado con observaciones, y el merge lo hace una persona.

### Revisiones

Mínimo:

1 revisión técnica, realizada por una persona distinta de quien ha generado el cambio.

### Ready

Toda Pull Request debe referenciar un elemento de origen que cumpla la Definition of Ready (`FRAMEWORK.md` §2).

### Done

Toda Pull Request debe cumplir:

Definition of Done

(`FRAMEWORK.md` §2).

### Trazabilidad

Toda funcionalidad debe estar vinculada a un elemento de origen (historia, requisito, incidencia o deuda técnica registrada, según `FRAMEWORK.md`), referenciado en la Pull Request y en los commits.

---

## Recomendado

### Commits

Pequeños y atómicos.

### Pull Requests

Menos de 500 líneas modificadas cuando sea posible.

### Historial

Mantener historial limpio.

---

## Prohibido

### Repositorio

Commits directos a main.

### Seguridad

Secrets en commits.

### Calidad

Merge con pruebas fallidas.

Merge con validaciones fallidas.

Merge con vulnerabilidades críticas.

---

---

## Antes del merge

- G2 aprobado por una persona (`REPORT-<ID>.md`).
- Gates aplicables cumplidos, sin hallazgos Crítico/Alto abiertos y sin vulnerabilidades críticas.
- Pull Request revisada por una persona distinta del autor.
- Sin conflictos.

Las métricas de flujo (lead time, frecuencia de despliegue) no se exigen ni se miden en este framework.
