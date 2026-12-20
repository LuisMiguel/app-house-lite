# Spring Standard

## Objetivo

Definir los estándares obligatorios para el desarrollo backend basado en Java y Spring Boot.

Este estándar complementa y nunca sustituye a `FRAMEWORK.md`.

---

## Alcance

Aplica a:

- APIs REST
- Servicios
- Persistencia
- Integraciones
- Procesos batch
- Eventos

---

## Principios

- Clean Code
- SOLID
- Arquitectura Hexagonal
- Domain Driven Design (DDD) ligero
- Alta cohesión
- Bajo acoplamiento
- Testabilidad
- Observabilidad

---

## Obligatorio

### Plataforma

- Java 21
- Spring Boot 4.2.x

### Estructura

Organización por dominios funcionales.

Se recomienda:

domain
application
infrastructure
api

o estructura equivalente.

### Inyección de Dependencias

Utilizar siempre:

Constructor Injection

### DTO

Todas las APIs exponen DTOs.

Nunca entidades JPA.

### Persistencia

Usar:

- PostgreSQL
- Spring Data JPA

### Caché

Redis solo cuando el diseño lo requiera, justificado en DESIGN-XXX o ADR-XXX.

### Validación

Usar:

- jakarta.validation
- @Valid

### Gestión de Errores

Implementar:

@RestControllerAdvice

Global Exception Handler obligatorio.

### Logging

Usar:

SLF4J

Sin datos sensibles en logs.

### APIs

Toda API pública debe estar documentada mediante OpenAPI:

- El contrato se define en el código (anotaciones o generación automática).
- `dev` lo mantiene al día junto al README (gate 11); `verify` lo comprueba.

### Decisiones arquitectónicas

Toda decisión arquitectónica relevante debe estar respaldada por:

ADR-XXX.md

(los redacta `architect`, ver `FRAMEWORK.md` §1).

### Testing

Toda estrategia de pruebas debe cumplir:

Testing Standard

---

## Recomendado

### Arquitectura

- Arquitectura Hexagonal
- Casos de uso explícitos
- Adaptadores desacoplados

### Persistencia

- Specifications
- Query Objects

### Observabilidad

- Health Checks
- Métricas
- Correlation IDs

### Integraciones

- Retries controlados
- Circuit Breakers

---

## Prohibido

### Dependencias

- Dependencias circulares

### Código

- Field Injection
- Lógica de negocio en Controller
- SQL en Controller

### Persistencia

- Acceso Repository desde Controller

### Seguridad

Incumplir las políticas de seguridad (`FRAMEWORK.md` §8) y los gates 6-8.

### Secretos

- API Keys hardcodeadas
- Passwords hardcodeados

---

---

## Verificación

La hace `verify` con los gates de `FRAMEWORK.md` §4 (compilación, pruebas, cobertura, duplicación, seguridad de código, documentación).
Además, sobre el diff, una desviación de este estándar es hallazgo **Media** (Alta si afecta a seguridad):

- DTOs en las APIs, nunca entidades JPA.
- Global Exception Handler (`@RestControllerAdvice`) presente.
- Constructor Injection; sin lógica de negocio ni SQL en Controller.
- ADR cuando haya decisión arquitectónica relevante.
- Health checks si el DESIGN los pide.

Rendimiento (tiempo de respuesta, throughput) y complejidad son **informativos**: solo se exigen si el DESIGN fija un objetivo medible.
