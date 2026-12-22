# HIST-007: Reproducibilidad del build (Maven Wrapper)

Prioridad: Baja. Dependencias: HIST-001 aprobado.
Elemento de origen: HIST-001 — Hallazgo DEP-004 (`DEPLOYMENT-001.md`), cuya asignación explícita exige la decisión final de `REVIEW-001.md` (EXC-005, 2026-12-14).

## Descripción
Fijar la versión de Maven del build de `backend/` mediante Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`), eliminando la dependencia del Maven instalado en cada entorno (DEPLOYMENT-001 usó 3.8.7 mientras el README exige 3.6.3+).

## Alcance
Incluido: generación y versionado del wrapper en `backend/`, fijación de la versión de Maven en `maven-wrapper.properties` y actualización de `backend/README.md` para usar `./mvnw`.
Excluido: cambios en `backend/pom.xml` (versiones de dependencias o plugins), cambios en `backend/Dockerfile` y `docker-compose.yml` (el build de imagen no usa el wrapper) y cambios en código de aplicación.

## Criterios de aceptación
1. `backend/mvnw` y `backend/mvnw.cmd` están versionados y `./mvnw -v` reporta la versión de Maven fijada en `maven-wrapper.properties`.
2. `./mvnw verify` en `backend/` produce el mismo resultado que `mvn verify` antes del cambio (27 pruebas en verde y cobertura JaCoCo >= 80 %).
3. `backend/README.md` documenta `./mvnw` como comando de build y ya no depende de la versión de Maven instalada.S