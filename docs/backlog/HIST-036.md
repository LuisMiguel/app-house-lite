# HIST-031: Deuda técnica de HIST-010: validación de email lineal y build reproducible

Prioridad: Media. Dependencias: HIST-009, HIST-010.

## Descripción
Resolver los dos hallazgos no bloqueantes que quedaron fuera del alcance de HIST-010 (ver `docs/reports/REPORT-010.md`):

- **VAL-001 (Media, heredado de REPORT-009):** SonarQube `java:S8786` en `backend/src/main/java/com/apphouse/users/domain/model/User.java:25`; la expresión regular de email tiene rendimiento superlineal por backtracking y es alcanzable desde el claim `email` de Google (`GoogleAuthenticationService` y `AuthMeService`).
- **DEP-002 (Baja):** la imagen backend no es reproducible bit a bit; dos builds `--no-cache` producen el mismo tamaño y el mismo contenido del jar (394/394 entradas idénticas), pero distinto `image ID` y distinto `sha256` del jar por timestamps de ZIP/OCI.

## Alcance
Incluido: sustituir la validación del email por una comprobación lineal equivalente (sin retroceso catastrófico) manteniendo el comportamiento y los tests de `UserTest`; fijar `project.build.outputTimestamp` en `backend/pom.xml` y/o `SOURCE_DATE_EPOCH` en el build para que la imagen sea reproducible bit a bit; pruebas y medición en `dind`.

Excluido: cambios funcionales en autenticación o en el contrato de la API, otros hallazgos de HIST-010 (`SEC-001`/`EXC-001` ya aceptados en G2), nuevas Historias de producto, frontend.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. La validación de email en `User` no usa una expresión regular con backtracking superlineal (`java:S8786` deja de aparecer en SonarQube) y mantiene el mismo comportamiento de normalización y validación cubierto por `UserTest` y las pruebas de autenticación.
3. Dos builds consecutivos `docker build --no-cache` del backend en `dind` producen el mismo `image ID` y el mismo `sha256` de imagen (reproducibilidad bit a bit), con el jar de contenido idéntico.
4. `docker compose up -d --wait` sigue arrancando `healthy` y `/actuator/health/readiness` responde 200 con la imagen reconstruida.
5. Cobertura >= 80% del código nuevo/modificado (JaCoCo).
6. Ningún secreto en código, configuración ni imagen; variables solo por entorno.