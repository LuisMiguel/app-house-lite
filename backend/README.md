# app-house-backend

## Descripción

Backend de app-house para HIST-001 (esqueleto del backend). Expone `GET /api/v1/ping`, centraliza el
manejo de errores y publica su contrato OpenAPI. Proyecto Maven con Java 21 y Spring Boot 4.2.x,
organizado en arquitectura hexagonal por dominios (ADR-001).

> **Excepción de plataforma:** `docs/framework/standards/spring.md` exige Spring Boot 3.x. Se usa
> Spring Boot 4.2.x por los avisos críticos detectados en la línea 3.x (SECURITY-001). La excepción
> está documentada en DESIGN-001 y **pendiente de aprobación formal en Review** (RSK-011).

## Arquitectura

```text
src/main/java/com/apphouse/
├── Application.java                        bootstrap Spring Boot
├── ping/
│   ├── domain/                             modelo y puertos (Java puro)
│   │   ├── model/PingStatus.java
│   │   └── port/in/PingUseCase.java
│   ├── application/service/PingService.java caso de uso (Java puro)
│   ├── api/
│   │   ├── PingController.java             adaptador de entrada REST
│   │   ├── dto/PingResponse.java
│   │   └── mapper/PingResponseMapper.java
│   └── infrastructure/config/PingConfiguration.java  wiring de beans
└── shared/api/
    ├── docs/OpenApiConfiguration.java      metadatos OpenAPI (título y versión)
    └── error/
        ├── ErrorResponse.java
        ├── ErrorDetail.java
        ├── GlobalExceptionHandler.java     @RestControllerAdvice
        └── ApiErrorController.java         /error fuera del advice (SEC-008)
```

`domain` y `application` no dependen de Spring. Los límites hexagonales se verifican con ArchUnit
(`HexagonalArchitectureTest`).

## Requisitos

- JDK 21
- Maven 3.9.16 se descarga y utiliza mediante Maven Wrapper (`./mvnw` / `.\mvnw.cmd`); no depende
  de la instalación local de Maven

En Linux/macOS se ejecuta `./mvnw`; en Windows PowerShell, `.\mvnw.cmd`, con los mismos argumentos.

## Arranque local

```bash
# Perfil local: habilita /v3/api-docs y Swagger UI
./mvnw spring-boot:run -Dspring-boot.run.profiles=local

# Perfil por defecto (sin Swagger UI ni /v3/api-docs)
./mvnw spring-boot:run
```

La aplicación escucha en `${SERVER_PORT:8080}`.

## Configuración

| Propiedad | Valor |
|---|---|
| `spring.application.name` | `app-house-backend` |
| `server.port` | `${SERVER_PORT:8080}` |
| `management.endpoints.web.exposure.include` | `health,info` |
| `management.endpoint.health.probes.enabled` | `true` |
| `springdoc.api-docs.path` | `/v3/api-docs` |
| `springdoc.api-docs.enabled` | `false` (perfil por defecto) / `true` (perfil `local`) |
| `springdoc.swagger-ui.enabled` | `false` (perfil por defecto) / `true` (perfil `local`) |

No hay credenciales ni secretos en la configuración. Cualquier valor sensible futuro se leerá de
variables de entorno.

## Ejecución

```bash
# Compilar, ejecutar pruebas y verificar cobertura (JaCoCo)
./mvnw verify

# Empaquetar
./mvnw clean package

# Ejecutar el jar
java -jar target/app-house-backend-0.1.0-SNAPSHOT.jar
```

## Testing

```bash
./mvnw verify
```

En Windows PowerShell: `.\mvnw.cmd verify`.

| Prueba | Tipo |
|---|---|
| `PingServiceTest`, `PingResponseMapperTest` | Unitaria (JUnit 5 puro) |
| `PingControllerTest` | `@WebMvcTest` |
| `GlobalExceptionHandlerTest`, `ApiErrorControllerTest` (500, 404, 405, 400 y 415) | MockMvc standalone (manejo de errores) |
| `PingApiIntegrationTest`, `ApiDocsDisabledByDefaultTest` | `@SpringBootTest` + MockMvc |
| `HexagonalArchitectureTest` | ArchUnit |

JaCoCo genera CSV, HTML y XML en `target/site/jacoco/` y comprueba una cobertura de línea `>= 0.80`
en `verify`. La única exclusión del check es `com.apphouse.Application` (bootstrap sin lógica).

## APIs

| Método y ruta | Respuesta |
|---|---|
| `GET /api/v1/ping` | `200` con `{"status":"ok"}` |
| `GET /actuator/health` | Health check (`UP`) |
| `GET /v3/api-docs` | Contrato OpenAPI (`app-house API`, versión `v1`); solo perfil `local` |
| `/error` (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`) | Error centralizado (`ErrorResponse`), sin Whitelabel ni traza. Los siete verbos se declaran explícitamente en `ApiErrorController` (ADR-005) |

El contrato OpenAPI publicado está en [`docs/api/openapi.json`](../docs/api/openapi.json). Se genera
con la aplicación arrancada en el perfil `local` sobre el puerto por defecto (`8080`); el bloque
`servers` refleja ese origen y debe ajustarse al entorno que consuma el contrato.

Para regenerarlo:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
curl -s http://localhost:8080/v3/api-docs | python3 -m json.tool > ../docs/api/openapi.json
```

El contrato incluye también `/error`, expuesto por `ApiErrorController` con los siete verbos que el
despacho de error atiende, declarados explícitamente (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`, `DELETE` y
`OPTIONS`; sin `TRACE`). Sus respuestas aparecen con código `200` por generación automática de springdoc;
el comportamiento real (400/404/405/415/500) está cubierto por las pruebas de manejo de errores.

## Despliegue

HIST-001 no incluye Docker, Docker Compose ni pipeline de CI; el artefacto es un jar ejecutable. La
validación operativa corresponde al Harness DevOps (DEPLOYMENT-001).

## Observabilidad

- `GET /actuator/health` con grupos `liveness` y `readiness`.
- `GET /actuator/info` expuesto; el resto de endpoints de Actuator no se publica.
- Logs con SLF4J; no se registran cuerpos de petición ni datos sensibles.

## Contactos

Equipo de desarrollo de app-house. Trazabilidad de los cambios en `docs/backlog/` (HIST-001, HIST-003),
`docs/design/` (DESIGN-001, DESIGN-003) y `docs/adr/` (ADR-001, ADR-005).

## Historial

| Fecha | Cambio |
|---|---|
| 2026-12-17 | Development Backend (HIST-008): padre `spring-boot-starter-parent` actualizado de `4.2.0` a `4.2.1` (última versión de parche estable de 4.2.x); DESIGN-008 y ADR-009 |
| 2026-12-17 | Development Backend (HIST-007): Maven Wrapper 3.3.2 `only-script` con Maven 3.9.16 (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`); comandos con `./mvnw` y `.\mvnw.cmd` en Windows; README sin dependencia del Maven instalado |
| 2026-12-15 | Documentation (HIST-003): `springdoc-openapi-starter-webmvc-ui` `3.3.0`, `/error` con los siete verbos explícitos y pruebas de 400/415 (5 pruebas en `ApiErrorControllerTest`, 29 en el backend); contrato OpenAPI sin cambios |
| 2026-12-10 | Documentation: contrato OpenAPI publicado y README sincronizado con la implementación (VAL-010) |
| 2026-12-09 | Iteración 3: Spring Boot 4.2.x, `/error` centralizado y `/v3/api-docs` solo en `local` |
| 2026-12-08 | Iteración 2: handlers de error específicos y metadatos OpenAPI |
| 2026-12-07 | Iteración 1: esqueleto inicial del backend |
