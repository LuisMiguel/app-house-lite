# HIST-008: Actualización del BOM padre de Spring Boot

Prioridad: Baja. Dependencias: HIST-006 (mergeada). Origen: SEC-002 (SECURITY-006), REVIEW-006.

## Descripción
Actualizar el padre `spring-boot-starter-parent` de `backend/pom.xml` (hoy 4.2.0) a la última versión
de parche estable de la misma línea 4.2.x, para que el BOM gestione versiones posteriores de las
dependencias transitivas. HIST-006 no tocó `backend/pom.xml` por ser exclusivamente documental, por lo
que SEC-002 (Baja, heredado) quedó abierto con acción planificada.

## Alcance
Incluido: cambio de versión del padre en `backend/pom.xml`, ejecución de `mvn -B clean verify`,
re-ejecución de OSV sobre los artefactos resueltos (con control positivo), actualización de
`backend/README.md` y de la documentación afectada si cambia algún dato de versión, y cierre formal de
SEC-002 en el informe de Security del Loop.
Excluido: salto de línea mayor/menor de Spring Boot (p. ej. a 3.x o a una 4.x posterior), cambios de
código de aplicación, nuevas dependencias, base de datos, Redis, seguridad de usuarios, frontend.

## Criterios de aceptación
1. `backend/pom.xml` usa la última versión de parche estable de 4.2.x como padre; sin cambio de línea.
2. `mvn -B clean verify` en `backend/` compila y pasa las 29 pruebas existentes (o las vigentes).
3. La cobertura global se mantiene >= 80% y `All coverage checks have been met.` (JaCoCo).
4. OSV sobre los artefactos resueltos devuelve 0 avisos, con control positivo que detecta avisos conocidos.
5. SonarQube mantiene Quality Gate `OK` y duplicación dentro del umbral vigente.
6. `docs/api/openapi.json` no cambia (o el cambio se justifica en el diseño).
7. SEC-002 queda cerrado en el informe de Security del Loop; EXC-002 sigue vigente sin cambios.
8. Ningún secreto en código ni en configuración.