# HIST-001: Esqueleto del backend

Prioridad: Alta. Dependencias: ninguna.

## Descripción
Crear el proyecto backend de app-house (Java 21, Spring Boot 3.x, Maven) en `backend/`,
con arquitectura hexagonal por dominios y un endpoint mínimo para validar la cadena completa.

## Alcance
Incluido: proyecto Maven, un endpoint `GET /api/v1/ping` que devuelve `{"status":"ok"}`,
manejo global de errores, contrato OpenAPI en el código, pruebas y cobertura JaCoCo.
Excluido: base de datos, Redis, seguridad de usuarios, frontend.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. `GET /api/v1/ping` responde 200 con `{"status":"ok"}`.
3. Existe `@RestControllerAdvice` con un test de un error de validación.
4. El contrato OpenAPI se genera desde el código.
5. JaCoCo está configurado en el pom y genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
6. Ningún secreto en código ni en configuración.
