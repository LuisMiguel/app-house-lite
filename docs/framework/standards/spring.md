# Spring Development Standard

## Objetivo

Definir los estándares obligatorios para el desarrollo backend basado en Java y Spring Boot.

Este estándar complementa y nunca sustituye a Governance Standard.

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
- Spring Boot 3.x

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

- El contrato se define en el código durante Development (anotaciones o generación automática).
- Se verifica y publica en Documentation.

### Decisiones arquitectónicas

Toda decisión arquitectónica relevante debe estar respaldada por:

ADR-XXX.md

según Governance Standard.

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

Incumplir Security Harness.

### Secretos

- API Keys hardcodeadas
- Passwords hardcodeados

---

## Quality Gate

Cada ítem se evalúa en el Harness indicado entre paréntesis; sin indicación, en Development Backend.

Debe cumplir:

✅ Governance Standard

✅ Security Harness

✅ Testing Standard

✅ Contrato OpenAPI definido en el código (Development) y publicado (Documentation)

✅ DTOs utilizados

✅ Global Exception Handler presente

✅ ADR generado cuando aplique

---

## Métricas

### Calidad

- Complejidad
- Duplicación

### Rendimiento

- Tiempo de respuesta
- Throughput

### Operación

- Health Checks implementados

### Seguridad

- Vulnerabilidades abiertas
