# Git Standard

## Objetivo

Garantizar trazabilidad, calidad y gobernanza del código fuente.

Este estándar complementa y nunca sustituye a Governance Standard.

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

1. Se crea al finalizar el primer Development del Loop.
2. Se actualiza con los informes de cada Harness posterior (Validation, Security, Documentation, DevOps cuando se ejecuten).
3. Se revisa durante el Harness Review.
4. Solo se hace merge tras la decisión Aprobado o Aprobado con observaciones.

### Revisiones

Mínimo:

1 revisión técnica, realizada por una persona distinta de quien ha generado el cambio.

### Ready

Toda Pull Request debe referenciar un elemento de origen que cumpla la Definition of Ready según Governance Standard.

### Done

Toda Pull Request debe cumplir:

Definition of Done

según Governance Standard.

### Trazabilidad

Toda funcionalidad debe estar vinculada a un elemento de origen (historia, requisito, incidencia o deuda técnica registrada, según Governance Standard), referenciado en la Pull Request y en los commits.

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

## Quality Gate

✅ Governance Standard

✅ Validation completado

✅ Security completado

✅ Testing completado

✅ Pull Request revisada

✅ Sin conflictos

✅ Sin vulnerabilidades críticas

---

## Métricas

### Flujo

- Lead Time
- Review Time
- Deployment Frequency

### Calidad

- Defectos post-merge

### Seguridad

- Incidentes por secretos expuestos
