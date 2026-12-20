# Angular Standard

## Objetivo

Definir los estándares obligatorios para el desarrollo frontend Angular.

Este estándar complementa y nunca sustituye a `FRAMEWORK.md`.

---

## Alcance

Aplica a:

- Componentes
- Servicios
- Routing
- Estado
- Integraciones API

---

## Principios

- Clean Code
- Single Responsibility
- Componentes reutilizables
- Tipado estricto
- Accesibilidad
- Mantenibilidad

---

## Obligatorio

### Plataforma

Angular 19 o superior (versión mínima). La versión concreta del proyecto se fija en package.json y su actualización se justifica en un ADR.

### Arquitectura

Standalone Components.

### Estado

Priorizar:

Signals

### Formularios

Reactive Forms.

### Tipado

TypeScript estricto.

### UI

Angular Material.

### Estructura

core
shared
features

### Routing

Lazy Loading cuando sea posible.

### Servicios

Toda llamada HTTP debe estar encapsulada.

### Gestión de Errores

Gestión centralizada de errores:

- HTTP Interceptor para errores de API.
- ErrorHandler global.

Sin datos sensibles en mensajes de error ni en logs.

### Seguridad

Cumplir las políticas de seguridad (`FRAMEWORK.md` §8) y los gates 6-8.

### Testing

Cumplir `testing.md`.

### Decisiones arquitectónicas

Toda decisión arquitectónica relevante debe estar respaldada por:

ADR-XXX.md

(los redacta `architect`, ver `FRAMEWORK.md` §1).

---

## Recomendado

### Estado

Signals + Computed.

### Componentes

Separar:

- Smart Components
- Dumb Components

### Rendimiento

OnPush cuando aplique.

### Accesibilidad

Cumplir WCAG.

---

## Prohibido

### Código

Uso excesivo de any.

### Componentes

Lógica de negocio compleja.

### Seguridad

- Tokens hardcodeados
- Secrets embebidos
- Credenciales en código

### DOM

Manipulación directa cuando exista alternativa Angular.

---

---

## Verificación

La hace `verify` con los gates de `FRAMEWORK.md` §4 (compilación, pruebas, cobertura, duplicación, seguridad de código, documentación).
Además, sobre el diff, una desviación de este estándar es hallazgo **Media** (Alta si afecta a seguridad):

- Tipado estricto, sin `any` injustificado.
- Gestión centralizada de errores (HTTP Interceptor y ErrorHandler global).
- Lazy Loading cuando corresponda.
- ADR cuando haya decisión arquitectónica relevante.

Antes de escribir, `dev` consulta las buenas prácticas de la versión del proyecto con el MCP `angular-cli` (`get_best_practices`).
Tamaño de bundle y tiempo de renderizado son **informativos**: solo se exigen si el DESIGN fija un objetivo medible.
