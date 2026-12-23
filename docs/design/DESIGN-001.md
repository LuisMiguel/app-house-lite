# DESIGN-001

## Metadatos

| Campo | Valor |
|---------|---------|
| Diseño | DESIGN-001 |
| Tipo de Loop | Feature |
| Modo | Completo |
| Elemento de origen | HIST-001 — Esqueleto del backend (`docs/backlog/HIST-001.md`) |
| Pull Request | Pendiente (se crea en Development Backend; rama `feature/HIST-001-backend-skeleton`) |
| ADR relacionados | ADR-001 |
| Autor | Architecture Harness (agente `architecture`) |
| Fecha | 2026-12-07 |

## Resumen

Creación desde cero del proyecto backend de app-house en `backend/`: proyecto Maven con Java 21 y
Spring Boot 4.2.x, organizado en arquitectura hexagonal por dominios (decisión registrada en ADR-001),
con un endpoint `GET /api/v1/ping`, manejo global de errores mediante `@RestControllerAdvice`,
contrato OpenAPI generado desde el código, pruebas JUnit 5 + Mockito y cobertura medida con JaCoCo
en `mvn verify`. El alcance es exclusivamente backend: no hay persistencia, Redis, seguridad de
usuarios ni frontend.

**Iteración 3 (2026-12-09):** SECURITY-001 rechazó la entrega por 9 avisos críticos en Tomcat
10.1.40 y Spring MVC 6.2.6 (SEC-001, SEC-002), sin corrección en esas líneas. Se actualiza la
plataforma a Spring Boot 4.2.x (Spring Framework ≥ 7.0.9, Tomcat parcheado), se deshabilita
`/v3/api-docs` por defecto y se corrige el `/error` por defecto (SEC-007, SEC-008).

### Definition of Ready

| Criterio | Evidencia en HIST-001 | Estado |
|---|---|---|
| Contexto: elemento de origen | HIST-001 registrada en `docs/backlog/HIST-001.md` | Cumple |
| Alcance: descripción clara | Secciones «Descripción» y «Alcance» (incluido/excluido) | Cumple |
| Aceptación: criterios | 6 criterios de aceptación numerados | Cumple |
| Dependencias | «Dependencias: ninguna» | Cumple |
| Prioridad | «Prioridad: Alta» | Cumple |

### Modo

Loop Feature ⇒ modo Completo conforme a `docs/framework/harness/architecture.md`. La evaluación de
las cinco condiciones de escalado se registra igualmente más abajo.

## Alcance

### Incluido

- Proyecto Maven en `backend/` (Java 21, Spring Boot 4.2.x, Maven).
- Estructura hexagonal por dominios descrita en ADR-001.
- `GET /api/v1/ping` que devuelve `200` con `{"status":"ok"}`.
- Manejo global de errores con `@RestControllerAdvice` y respuesta de error estructurada.
- Contrato OpenAPI definido en el código (anotaciones + springdoc).
- Pruebas unitarias, de integración y de arquitectura.
- JaCoCo configurado en el `pom.xml`: informe CSV y verificación de cobertura ≥ 80 % de línea.
- Health check vía Spring Boot Actuator (`/actuator/health`) para el Harness DevOps.
- README de `backend/` con arranque, endpoints y comandos de verificación.

### Excluido

- Base de datos y Spring Data JPA (sin `DataSource`, sin migraciones).
- Redis y caché.
- Seguridad de usuarios (autenticación/autorización); el endpoint es público por diseño.
- Frontend Angular y cualquier cambio en `frontend/`.
- Docker, Docker Compose y pipeline de CI (los cubre DevOps; ver RSK-005).
- Funcionalidad de negocio distinta del ping.

## Situación actual

El repositorio contiene únicamente el framework documental (`docs/framework/`, `docs/templates/`),
el backlog (`docs/backlog/HIST-001.md`), `AGENTS.md` y `README-fase2.md`. No existe `backend/`, ni
`pom.xml`, ni código fuente, ni artefactos previos en `docs/design/` o `docs/adr/` (verificado por
listado del árbol). No hay por tanto comportamiento previo que preservar: es un proyecto nuevo y la
numeración de artefactos parte de `001`.

> Nota de sincronización (Documentation, 2026-12-10): este apartado describe la situación **previa** al
> Loop. Tras las iteraciones 1–3, `backend/` existe y contiene el esqueleto implementado descrito en
> este diseño; se conserva el texto original como contexto histórico.

## Causa raíz (solo Bugfix)

N/A (Loop Feature).

## Línea base y motivación (solo Refactor)

N/A (Loop Feature).

## Solución propuesta

### Plataforma y build

| Elemento | Valor |
|---|---|
| Java | 21 (release/toolchain 21) |
| Spring Boot | 4.2.x (`4.2.0` o superior), `spring-boot-starter-parent`; Spring Framework ≥ 7.0.9 y Tomcat con los fixes, verificado con OSV |
| Build | Maven, módulo único, `groupId` `com.apphouse`, `artifactId` `app-house-backend`, versión `0.1.0-SNAPSHOT` |
| Empaquetado | `jar` ejecutable |

**Excepción al estándar Spring:** `spring.md` exige Spring Boot 3.x, pero el Security Harness tiene
rango normativo superior (jerarquía de `governance.md`). SECURITY-001 detectó 9 avisos críticos sin
corrección en Spring MVC 6.2/Tomcat 10.1, por lo que se adopta Boot 4.2.x. La excepción queda
documentada aquí y debe aprobarse en Review (Gestión de Excepciones).

Dependencias (versiones gestionadas por el BOM de Spring Boot salvo indicación):

| Dependencia | Ámbito | Motivo |
|---|---|---|
| `spring-boot-starter-webmvc` | compile | API REST (starter MVC de Spring Boot 4, antes `spring-boot-starter-web`) |
| `spring-boot-starter-validation` | compile | `jakarta.validation` y `@Valid` |
| `spring-boot-starter-actuator` | compile | Health check para DevOps |
| `org.springdoc:springdoc-openapi-starter-webmvc-ui` 3.2.x | compile | Contrato OpenAPI generado desde el código |
| `spring-boot-starter-test` | test | JUnit 5, Mockito, AssertJ |
| `spring-boot-webmvc-test` | test | Utilidades de test MVC de Spring Boot 4 (`@WebMvcTest`) |
| `com.tngtech.archunit:archunit-junit5` 1.5.x | test | Verificación automática de los límites hexagonales |
| `org.jacoco:jacoco-maven-plugin` 0.8.16 | build | Cobertura (soporte Java 21) |

No se incluyen `spring-boot-starter-data-jpa`, driver PostgreSQL, `spring-boot-starter-data-redis`
ni `spring-boot-starter-security`: están fuera de alcance y su presencia provocaría configuración
automática no deseada (RSK-003). No se usa Lombok: los DTO y modelos se resuelven con `record` de
Java 21.

### Estructura hexagonal por dominios (ADR-001)

```text
backend/src/main/java/com/apphouse/
├── Application.java                        bootstrap Spring Boot
├── ping/
│   ├── domain/
│   │   ├── model/PingStatus.java           enum de dominio (OK -> "ok")
│   │   └── port/in/PingUseCase.java        puerto de entrada
│   ├── application/
│   │   └── service/PingService.java        implementación del caso de uso (Java puro)
│   ├── api/
│   │   ├── PingController.java             adaptador de entrada REST
│   │   ├── dto/PingResponse.java           record de respuesta
│   │   └── mapper/PingResponseMapper.java  dominio -> DTO
│   └── infrastructure/
│       └── config/PingConfiguration.java   wiring de beans (adaptador de configuración)
└── shared/
    └── api/
        ├── docs/OpenApiConfiguration.java  metadatos del contrato OpenAPI (bean OpenAPI)
        └── error/
            ├── ErrorResponse.java          record de error
            ├── ErrorDetail.java            detalle de campo
            ├── GlobalExceptionHandler.java @RestControllerAdvice
            └── ApiErrorController.java     mapeo de /error fuera del advice (SEC-008)
```

Reglas de dependencia (verificadas con ArchUnit en el módulo de pruebas):

| Paquete | Puede depender de |
|---|---|
| `..ping.domain..` | Solo JDK |
| `..ping.application..` | `..ping.domain..`, JDK |
| `..ping.api..` | `..ping.application..`, `..ping.domain..`, Spring MVC |
| `..ping.infrastructure..` | `..ping.application..`, `..ping.domain..`, Spring |
| `..shared.api.error..` | Spring (es un adaptador transversal) |
| `com.apphouse.Application` | Spring Boot (bootstrap) |

`domain` y `application` no dependen de Spring; el service se registra como bean desde
`PingConfiguration`, no con `@Service`, para mantener esas capas libres de framework.

### Endpoint

| Atributo | Valor |
|---|---|
| Método y ruta | `GET /api/v1/ping` |
| Autenticación | Ninguna (seguridad de usuarios excluida del alcance) |
| Cuerpo/parámetros | Sin cuerpo ni parámetros |
| Respuesta 200 | `Content-Type: application/json`, cuerpo exacto `{"status":"ok"}` |
| Respuesta 500 | Error estructurado vía `GlobalExceptionHandler` |
| Documentación | `@Operation` y `@ApiResponse` en el controller; contrato en `/v3/api-docs` (perfil `local`) |

Flujo: `PingController` → `PingUseCase` (`PingService`) → `PingStatus.OK` → `PingResponseMapper` →
`PingResponse`. El controller no contiene lógica de negocio; el dominio se mantiene libre de HTTP.

### Manejo global de errores

- `@RestControllerAdvice` en `shared.api.error.GlobalExceptionHandler`.
- Modelo de error: `ErrorResponse(code, message, details[], timestamp, path)` y
  `ErrorDetail(field, message)`.
- Manejadores previstos (iteración 2, corrige VAL-001):

| Excepción | HTTP | `code` | Detalles |
|---|---|---|---|
| `MethodArgumentNotValidException` | `400` | `VALIDATION_ERROR` | Un `ErrorDetail` por campo |
| `ConstraintViolationException` | `400` | `VALIDATION_ERROR` | Un `ErrorDetail` por restricción |
| `HttpMessageNotReadableException` | `400` | `MALFORMED_REQUEST` | Sin detalles |
| `NoResourceFoundException` | `404` | `NOT_FOUND` | Sin detalles |
| `HttpRequestMethodNotSupportedException` | `405` | `METHOD_NOT_ALLOWED` | Sin detalles |
| `HttpMediaTypeNotSupportedException` | `415` | `UNSUPPORTED_MEDIA_TYPE` | Sin detalles |
| `Exception` | `500` | `INTERNAL_ERROR` | Mensaje fijo «Error interno»; traza solo en log |

- El catch-all de `Exception` se mantiene como último recurso, pero los errores de framework se
  manejan con handlers específicos para preservar la semántica HTTP. La traza se registra solo en
  el log del servidor con SLF4J, nunca en la respuesta (RSK-007).
- Los handlers de framework no exponen el mensaje interno de la excepción; solo el `code` y el
  mensaje funcional.
- SEC-008 (iteración 3): los errores del contenedor fuera del `@RestControllerAdvice` se mapean en
  `/error` a `ErrorResponse` con `ErrorController` propio (sin Whitelabel, sin traza) y se cubren
  con prueba.
- Como la historia no define ningún endpoint con entrada validable, el caso de error de validación se
  prueba con un controller *fixture* en `src/test` con `@Valid @RequestBody` y un DTO con
  `@NotBlank`, invocado con MockMvc en configuración *standalone*. Así se cumple el criterio de
  aceptación 3 sin añadir endpoints ficticios a producción (RSK-008).
- Sin datos sensibles en logs; no se registran cuerpos de petición.

### OpenAPI

- El contrato se define en el código con anotaciones springdoc; `/v3/api-docs` queda **deshabilitado
  por defecto** (`springdoc.api-docs.enabled=false`) y se habilita solo en el perfil `local`
  (SEC-007). La publicación del contrato la realiza Documentation con ese perfil.
- Requisito (corrige VAL-004): metadatos `info.title = "app-house API"` e `info.version = "v1"`.
- Implementación (iteraciones 2 y 3): springdoc no expone propiedades `info.*`; los metadatos se
  fijan con un bean `OpenAPI` en `shared/api/docs/OpenApiConfiguration`. No altera la decisión
  aprobada: mismo contrato y mismos valores, verificado en el test de integración con perfil `local`.
- El test de integración comprueba que `/v3/api-docs` expone `info.title = "app-house API"` e
  `info.version = "v1"`, además de la ruta `/api/v1/ping`.
- Swagger UI deshabilitada por defecto (`springdoc.swagger-ui.enabled=false`) y habilitada solo en el
  perfil `local` (RSK-006).
- La publicación del contrato (JSON versionado) corresponde al Harness Documentation. Contrato
  publicado en `docs/api/openapi.json`, generado con la aplicación arrancada con el perfil `local`
  y el puerto por defecto `8080`.
- El contrato publicado incluye la ruta funcional `GET /api/v1/ping` y la ruta técnica `/error`
  expuesta por `ApiErrorController` para todos los verbos (el despacho de error del contenedor puede
  originarse en cualquier método). Las respuestas de `/error` aparecen con el esquema `ErrorResponse`
  y código `200` por generación automática de springdoc, porque el controlador no declara
  `@ApiResponse` por estado; el comportamiento real (400/404/405/415/500) está cubierto por pruebas.
  Es una limitación conocida del contrato publicado, no una decisión de diseño.

### Configuración

`backend/src/main/resources/application.yml`:

| Propiedad | Valor |
|---|---|
| `spring.application.name` | `app-house-backend` |
| `server.port` | `${SERVER_PORT:8080}` |
| `management.endpoints.web.exposure.include` | `health,info` |
| `management.endpoint.health.probes.enabled` | `true` |
| `springdoc.api-docs.path` | `/v3/api-docs` |
| `springdoc.api-docs.enabled` | `false` (solo `true` en perfil `local`) |
| `springdoc.swagger-ui.enabled` | `false` |

`application-local.yml`: `springdoc.swagger-ui.enabled=true` y
`springdoc.api-docs.enabled=true`. No hay credenciales ni secretos en
ningún fichero de configuración; cualquier valor sensible futuro se leerá de variables de entorno.

### Testing y cobertura

JUnit 5 + Mockito conforme a `docs/framework/standards/testing.md`, sin dependencias de servicios
externos (no se usa Testcontainers porque no hay base de datos en este alcance):

| Prueba | Tipo | Qué verifica |
|---|---|---|
| `PingServiceTest` | Unitaria (JUnit puro) | Devuelve `PingStatus.OK` |
| `PingResponseMapperTest` | Unitaria | Mapeo dominio → DTO |
| `PingControllerTest` | `@WebMvcTest` | `200` y JSON exacto, con el caso de uso simulado |
| `PingApiIntegrationTest` | `@SpringBootTest` + MockMvc, perfil `local` | Contexto completo, `GET /api/v1/ping`, `/v3/api-docs` contiene la ruta y los metadatos `app-house API` / `v1`, `/actuator/health` = `UP`, `404 NOT_FOUND` en ruta inexistente, `405 METHOD_NOT_ALLOWED` y `/error` centralizado |
| `ApiDocsDisabledByDefaultTest` | `@SpringBootTest` (perfil por defecto) | `/v3/api-docs` no se expone por defecto (SEC-007) |
| `GlobalExceptionHandlerTest` | MockMvc standalone | Validación → `400 VALIDATION_ERROR` con detalle de campo; `ConstraintViolation` → `400`; `404 NOT_FOUND`, `405 METHOD_NOT_ALLOWED`, `415 UNSUPPORTED_MEDIA_TYPE`, `400 MALFORMED_REQUEST`; excepción genérica → `500` sin fuga de mensaje |
| `ApiErrorControllerTest` | MockMvc standalone | `/error` de contenedor → `ErrorResponse` para `500`, `404` y `405`, sin traza ni mensaje interno (SEC-008) |
| `HexagonalArchitectureTest` | ArchUnit | Reglas de dependencia de la tabla anterior |

JaCoCo: `prepare-agent`, `report` con formatos `CSV`, `HTML` y `XML`, y `check` con
`COVERAGE/LINE ≥ 0.80` a nivel de bundle, ejecutado en `mvn verify`. Única exclusión del check:
`com.apphouse.Application` (bootstrap sin lógica), documentada en el `pom.xml`. No se excluye código
de negocio ni se añaden pruebas sin valor para inflar la métrica.

### Trazabilidad de criterios de aceptación

| CA | Criterio | Elemento del diseño que lo satisface |
|---|---|---|
| 1 | `mvn verify` compila y pasa pruebas | `pom.xml`, plan tareas 1–9 |
| 2 | `GET /api/v1/ping` → `200 {"status":"ok"}` | `PingController` + `PingApiIntegrationTest` |
| 3 | `@RestControllerAdvice` con test de validación | `GlobalExceptionHandler` + fixture de test |
| 4 | OpenAPI generado desde el código | springdoc + anotaciones + test de `/v3/api-docs` |
| 5 | JaCoCo CSV y cobertura ≥ 80 % | `jacoco-maven-plugin` (`report` CSV + `check`) |
| 6 | Sin secretos en código ni configuración | `application.yml` sin credenciales, revisión en Security |

## Componentes afectados

| Componente | Impacto |
|------------|----------|
| `backend/pom.xml` | Nuevo: build, dependencias, JaCoCo, ArchUnit |
| `backend/src/main/java/com/apphouse/Application.java` | Nuevo bootstrap |
| `backend/src/main/java/com/apphouse/ping/**` | Nuevo dominio, aplicación y adaptador REST |
| `backend/src/main/java/com/apphouse/shared/api/error/**` | Nuevo manejo global de errores |
| `backend/src/main/resources/application.yml`, `application-local.yml` | Nueva configuración sin secretos |
| `backend/src/test/java/**` | Nuevas pruebas y reglas ArchUnit |
| `backend/README.md` | Nuevo, lo completa Development y lo valida Documentation |
| `docs/api/openapi.json` | Nuevo: contrato OpenAPI publicado por Documentation desde el perfil `local` |
| `docs/design/DESIGN-001.md`, `docs/adr/ADR-001.md` | Artefactos de este Harness |

## APIs afectadas

| API | Cambio |
|------|---------|
| `GET /api/v1/ping` | Nueva operación pública de versión `v1`; `200` con `{"status":"ok"}`; documentada en OpenAPI |
| `GET /v3/api-docs` | Nueva exposición del contrato OpenAPI generado desde el código |
| `GET /actuator/health` | Nuevo health check para DevOps |
| `/error` (cualquier verbo) | Endpoint técnico de error centralizado (`ErrorResponse`), sin Whitelabel ni traza (SEC-008); incluido en el contrato publicado |

## Modelo de datos

Sin cambios. No se introduce persistencia, entidades JPA, repositorios ni migraciones: la base de
datos está explícitamente excluida del alcance de HIST-001.

## Condiciones de escalado (Bugfix y Refactor)

Evaluación registrada aun siendo un Loop Feature (modo Completo por defecto):

| Condición | ¿Se cumple? |
|-----------|-------------|
| Modifica contratos de API públicos | Sí — crea el contrato público `v1` (`/api/v1/ping`) |
| Cambia el modelo de datos | No — sin persistencia |
| Afecta a seguridad | Sí — define el tratamiento de errores y la exposición de información en respuestas |
| Afecta a más de un módulo o altera sus límites | Sí — fija los límites y paquetes del nuevo backend |
| Requiere una decisión que merezca un ADR | Sí — ADR-001 (estructura hexagonal) |

Conclusión: modo Completo (ya exigido por el Loop Feature; las condiciones lo confirmarían si el
Loop fuera Bugfix o Refactor).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|----|----------|----------|----------|
| RSK-001 | Cobertura por debajo del 80 % porque el esqueleto tiene pocas clases de negocio y mucho bootstrap/configuración | Media | Pruebas de contexto, handler y controller; única exclusión del check `Application` (bootstrap), documentada en el `pom.xml`; no se excluye lógica ni se crean tests vacíos |
| RSK-002 | Incompatibilidad de versión entre springdoc y Spring Boot que rompa `/v3/api-docs` | Media | Fijar una versión de springdoc compatible con la plataforma elegida (Spring Boot 4.2.x; springdoc 3.2.x) y cubrirla con test de integración de `/v3/api-docs`; si falla, se ajusta versión, no se elimina el test |
| RSK-003 | Contaminación del esqueleto con JPA/DataSource (alcance excluido) que rompa el arranque o el `mvn verify` | Media | Solo starters web, validation y actuator; revisión explícita en Review; test de carga de contexto |
| RSK-004 | Reglas ArchUnit con falsos positivos que bloqueen el build al crecer el código | Baja | Limitar las reglas a dominio/aplicación sin Spring, sin `api` y sin `infrastructure`, con paquetes permitidos explícitos |
| RSK-005 | DevOps es obligatorio en Feature, pero HIST-001 no incluye Docker, Compose ni CI | Media | DevOps registra en DEPLOYMENT-001 que no hay cambios operativos; si exige imagen o pipeline, se escala como ampliación de alcance antes de implementarla (parada de Governance) |
| RSK-006 | Exposición de Swagger UI o del contrato en entornos no locales | Baja | Swagger UI deshabilitada por defecto, habilitada solo en perfil `local`; Security y DevOps lo verifican en despliegue |
| RSK-007 | Fuga de detalles internos (traza, mensajes de excepción) en respuestas de error | Media | Mensaje fijo en `500`, detalles solo de validación, traza únicamente en log; test que verifica que el mensaje del `Exception` no aparece en la respuesta |
| RSK-008 | Controller *fixture* de validación filtrándose a código de producción | Baja | Fixture en `src/test`, no se añaden endpoints de validación en `main`; revisión en Review |
| RSK-009 | El catch-all clasifica errores de framework (404/405/415) como 500 | Alta | Handlers específicos por excepción, tests de cada caso y verificación con peticiones reales en Validation. Materializado en iteración 1 (VAL-001) y corregido en iteración 2 |
| RSK-010 | La actualización mayor a Spring Boot 4.x rompe compatibilidad de APIs, anotaciones o arranque | Alta | Ejecutar `mvn verify`, pruebas de contexto e integración y escaneo OSV; el esqueleto es pequeño y los cambios quedan acotados. Si no estabiliza, se escala antes de entregar |
| RSK-011 | La excepción a `spring.md` (Boot 4.x) no se aprueba en Review | Media | Justificación de Security documentada en DESIGN-001 y SECURITY-001; aprobación explícita en Review. Alternativa: volver a 3.x con excepción formal por CVEs críticos |

## Plan de implementación

| # | Tarea | Interviene |
|---|-------|------------|
| 1 | Crear rama `feature/HIST-001-backend-skeleton` y `backend/pom.xml` (parent Spring Boot 3.4.x en iteración 1; actualizado a 4.2.x en iteración 3, Java 21, dependencias, JaCoCo, ArchUnit) | Backend |
| 2 | Crear `Application.java` y `application.yml` / `application-local.yml` sin secretos | Backend |
| 3 | Implementar dominio: `PingStatus` y puerto `PingUseCase` (Java puro) | Backend |
| 4 | Implementar `PingService` y su wiring en `PingConfiguration` | Backend |
| 5 | Implementar `PingController`, `PingResponse` y `PingResponseMapper` con anotaciones OpenAPI | Backend |
| 6 | Implementar `ErrorResponse`, `ErrorDetail` y `GlobalExceptionHandler` | Backend |
| 7 | Crear pruebas unitarias, `@WebMvcTest`, integración (ping, `/v3/api-docs`, `/actuator/health`) y fixture de validación | Backend |
| 8 | Añadir `HexagonalArchitectureTest` con las reglas de dependencia | Backend |
| 9 | Ejecutar `mvn verify` en `backend/`, comprobar CSV de JaCoCo y cobertura ≥ 80 % | Backend |
| 10 | Escribir `backend/README.md` (requisitos, arranque, endpoints, `mvn verify`) | Backend |
| 11 | Crear la Pull Request vinculada a HIST-001 (o actualizarla) | Backend |
| 12 | Ejecutar Validation y emitir VALIDATION-001 | Validation |
| 13 | Ejecutar Security y emitir SECURITY-001 (secretos, dependencias, errores centralizados) | Security |
| 14 | Publicar OpenAPI y sincronizar README/DESIGN/ADR sin alterar decisiones aprobadas | Documentation |
| 15 | Ejecutar DevOps y emitir DEPLOYMENT-001 (o registrar ausencia de cambios operativos) | DevOps |
| 16 | Ejecutar Review y emitir REVIEW-001 | Review |

### Iteración 2 (retorno desde Validation por VALIDATION-001)

| # | Tarea | Interviene |
|---|-------|------------|
| 17 | Añadir handlers específicos en `GlobalExceptionHandler`: `404 NOT_FOUND`, `405 METHOD_NOT_ALLOWED`, `415 UNSUPPORTED_MEDIA_TYPE`, `400 MALFORMED_REQUEST`; mantener `500` como último recurso (VAL-001) | Backend |
| 18 | Configurar metadatos OpenAPI (`info.title=app-house API`, `info.version=v1`) y verificarlos en el test de integración (VAL-004) | Backend |
| 19 | Inyectar `PingResponseMapper` por constructor en `PingController` (VAL-006) | Backend |
| 20 | Ampliar `GlobalExceptionHandlerTest` con 404/405/415 y ajustar la integración (VAL-001, VAL-007) | Backend |
| 21 | Corregir `.gitignore` y la referencia al Maven Wrapper del README (VAL-005) | Backend |
| 22 | Versionar `DESIGN-001.md`, `ADR-001.md` y `VALIDATION-001.md` en la rama (VAL-002) | Backend |
| 23 | Publicar la rama y crear la PR vinculada a HIST-001, previa autorización humana (VAL-003) | Backend |
| 24 | Re-ejecutar Validation y emitir VALIDATION-001 actualizado (iteración 2) | Validation |
| 25 | Re-ejecutar Security, Documentation, DevOps y Review tras la corrección | Harness respectivos |

### Iteración 3 (retorno desde Security por SECURITY-001)

| # | Tarea | Interviene |
|---|-------|------------|
| 26 | Actualizar plataforma: Spring Boot 4.2.x, Spring Framework ≥ 7.0.9, Tomcat parcheado, springdoc 3.2.x, ArchUnit 1.5.x, JaCoCo 0.8.16 y AssertJ corregido; adaptar código y pruebas (SEC-001, SEC-002, SEC-005, SEC-006) | Backend |
| 27 | Deshabilitar `/v3/api-docs` por defecto y habilitarlo solo en perfil `local`; ajustar el test de integración (SEC-007) | Backend |
| 28 | Mapear `/error` a `ErrorResponse` con `ErrorController` propio, sin Whitelabel ni traza, con prueba (SEC-008) | Backend |
| 29 | Ejecutar `mvn clean verify` y escaneo OSV de las versiones resultantes; verificar ausencia de críticos y reevaluar altos/medios (SEC-003, SEC-004) | Backend |
| 30 | Re-ejecutar Validation y emitir VALIDATION-001 iteración 3 | Validation |
| 31 | Re-ejecutar Security y emitir SECURITY-001 iteración 2 | Security |
| 32 | Re-ejecutar Documentation, DevOps y Review tras la corrección | Harness respectivos |

## Harness aplicables

| Harness | Aplica | Motivo si se omite |
|---------|--------|--------------------|
| Development Backend | Sí | Es el único desarrollo del alcance |
| Development Frontend | No | HIST-001 excluye expresamente el frontend |
| Validation | Sí | Obligatorio en el Loop |
| Security | Sí | Obligatorio; incluye comprobación de secretos y dependencias |
| Documentation | Sí | Obligatorio en Feature (OpenAPI, README, sincronización de DESIGN/ADR) |
| DevOps | Sí | Obligatorio en Feature; sin Docker/Compose en el alcance (RSK-005) |
| Review | Sí | Decisión final de una persona distinta de quien generó el cambio |

## Control de iteraciones

| Iteración | Fecha | Disparador | Cambios principales | Resultado |
|---|---|---|---|---|
| 1 | 2026-12-07 / 2026-12-08 | Implementación inicial de este diseño | — | Rechazada por VALIDATION-001; causa raíz de diseño VAL-001 (errores de framework como 500) |
| 2 | 2026-12-08 / 2026-12-09 | Retorno a Architecture por VAL-001 | Handlers 404/405/415/400, metadatos OpenAPI, mapper inyectado, tests de error, versionado de artefactos y PR | Aprobada el 2026-12-09; validada (VALIDATION-001 iteración 2) |
| 3 | 2026-12-09 | Retorno a Architecture por SEC-001/SEC-002 (9 avisos críticos) | Actualización a Spring Boot 4.2.x, springdoc 3.2.x, ArchUnit 1.5.x, JaCoCo 0.8.16; API docs deshabilitada por defecto; `/error` estructurado | Aprobada e implementada; validada en VALIDATION-001 iteración 3 (Aprobado) y aprobada en SECURITY-001 iteración 2 (Aprobado) |

## Aprobación

| Responsable | Fecha | Resultado |
|-------------|--------|------------|
| Luis Miguel — Product Owner | 2026-12-07 | Aprobado (iteración 1; invalidado por el cambio de diseño de la iteración 2) |
| Luis Miguel — Product Owner | 2026-12-09 | Aprobado (iteración 2; invalidado por el cambio de plataforma de la iteración 3) |
| Luis Miguel — Product Owner | 2026-12-09 | Aprobado (iteración 3) |

La aprobación de la iteración 1 queda invalidada conforme a la Re-validación de `governance.md`.
ADR-001 no cambia: la estructura hexagonal no se ve afectada por VAL-001, por lo que mantiene su
aprobación.
