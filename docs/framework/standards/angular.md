# Angular Development Standard

## Objetivo

Definir los estándares obligatorios para el desarrollo frontend Angular.

Este estándar complementa y nunca sustituye a Governance Standard.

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

Cumplir Security Harness.

### Testing

Cumplir Testing Standard.

### Decisiones arquitectónicas

Toda decisión arquitectónica relevante debe estar respaldada por:

ADR-XXX.md

según Governance Standard.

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

## Quality Gate

✅ Governance Standard

✅ Security Harness

✅ Testing Standard

✅ Tipado estricto

✅ Gestión centralizada de errores presente

✅ Lazy Loading aplicado cuando corresponda

✅ ADR generado cuando aplique

---

## Métricas

### Calidad

- Complejidad
- Duplicación

### Rendimiento

- Bundle Size
- Tiempo de renderizado

### Seguridad

- Vulnerabilidades abiertas

### Operación

- Errores de compilación
