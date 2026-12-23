# DEPLOYMENT-001

## Metadatos

| Campo | Valor |
|---------|---------|
| Informe | DEPLOYMENT-001 |
| Loop | Feature |
| Elemento de origen | HIST-001 — Esqueleto del backend (`docs/backlog/HIST-001.md`) |
| Pull Request / rama | Sin PR (bloqueo externo VAL-003). Rama `feature/HIST-001-backend-skeleton` |
| Commit revisado | `20168c6aee694956e2e9643c583063294ec444e0` (`20168c6 docs: publish OpenAPI and sync DESIGN/ADR with implementation (HIST-001)`) |
| Iteración | 1 |
| Fecha | 2026-12-10 |

Entradas: DESIGN-001 (iteración 3, aprobada), ADR-001, VALIDATION-001 (iteración 3, Aprobado) y
SECURITY-001 (iteración 2, Aprobado). El despliegue queda fuera del alcance aprobado de HIST-001 y se
aborda en HIST-002 (`docs/backlog/HIST-002.md`). No se crean Dockerfile ni Compose en esta ejecución.

## Entorno revisado

| Servicio | Versión / imagen | Aplica |
|----------|------------------|--------|
| Docker | No instalado en el contenedor: `command -v docker` sin salida y `docker version` → `command not found` | No |
| Docker Compose | No instalado: `command -v docker-compose` sin salida | No |
| PostgreSQL | No aplica: excluido en DESIGN-001 (`docs/design/DESIGN-001.md:61`) | No |
| Redis (solo si el diseño lo incluye) | No aplica: excluido en DESIGN-001 (`docs/design/DESIGN-001.md:62`) | No |
| SonarQube | `9.9.8.100196`; `GET http://sonarqube:9000/api/system/status` → `200` `{"status":"UP"}` | Sí (herramienta de métricas) |

No existe ningún artefacto de despliegue en el repositorio. Búsqueda ejecutada:

```bash
find . -maxdepth 4 \( -iname 'Dockerfile*' -o -iname '*.dockerignore' \
  -o -iname 'docker-compose*.yml' -o -iname 'compose*.yml' \
  -o -iname '*.env.example' -o -iname '*.env' \) \
  -not -path '*/target/*' -not -path './node_modules/*'
```

Resultado: **sin coincidencias**. Tampoco existen `deploy/`, `scripts/`, `.github/` ni `.gitlab/`.
El único artefacto ejecutable es el jar de Spring Boot generado por Maven.

Entorno de build usado: OpenJDK `21.0.13.1`, Maven `3.8.7`.

## Reproducibilidad

- **Build Maven:** reproducible desde el repositorio. `mvn -B -DskipTests package` finaliza con
  `BUILD SUCCESS` en `10,152 s` y genera `backend/target/app-house-backend-0.1.0-SNAPSHOT.jar`.
- **Versiones fijadas en el `pom.xml`:** Spring Boot `4.2.0` (`backend/pom.xml:10`), Java `21`
  (`backend/pom.xml:22`), springdoc `3.2.1` (`backend/pom.xml:23`), ArchUnit `1.5.1`
  (`backend/pom.xml:24`) y JaCoCo `0.8.16` (`backend/pom.xml:25`). Las dependencias restantes se
  gestionan por el BOM del parent.
- **Despliegue no reproducible desde el repositorio:** no hay Dockerfile, Compose, `.dockerignore` ni
  `.env.example`; no se puede reconstruir un entorno desplegable solo con los ficheros versionados
  (DEP-001, DEP-002, DEP-003).
- **Versión de Maven no fijada:** no existe `mvnw` ni `.mvn/wrapper`; el README exige Maven
  `3.6.3+` y el entorno usado tiene `3.8.7`. La reproducibilidad del build depende de la instalación
  externa de Maven (DEP-004).
- **Sin estado que reconstruir:** HIST-001 no incluye base de datos ni Redis; no hay volúmenes,
  migraciones ni datos que restaurar.

## Observabilidad

| Control | Resultado |
|----------|----------|
| Logs | SLF4J. `GlobalExceptionHandler.java:92` registra la URI y la excepción; no se registran cuerpos de petición. Sin configuración de logging propia: se usa el formato de consola por defecto de Spring Boot |
| Métricas | Actuator expone solo `health,info` (`backend/src/main/resources/application.yml:12`). No se expone `/actuator/metrics`; no es un requisito de HIST-001 |
| Health Checks (por servicio) | Verificados en ejecución local del jar (puerto 18086): `/actuator/health` → `200 {"groups":["liveness","readiness"],"status":"UP"}`; `/actuator/health/readiness` → `UP`; `/actuator/health/liveness` → `UP`; `/actuator/info` → `200`; `/actuator/env` → `404`. No existe healthcheck de contenedor porque no hay Docker/Compose (DEP-002) |

## Seguridad operativa

| Control | Resultado |
|----------|----------|
| Secrets (imágenes, Compose, scripts) | Sin hallazgos. `grep` de patrones de credenciales en `backend/` y `docs/` (excluyendo `target/`) sin coincidencias; no existen `.env`, `.pem` ni scripts de despliegue. No hay imágenes ni Compose que revisar |
| Variables | Única variable externa: `server.port=${SERVER_PORT:8080}` (`backend/src/main/resources/application.yml:6`). Sin credenciales ni valores sensibles |
| Configuración | Superficie mínima: Actuator limitado a `health,info` (`application.yml:12`), `/v3/api-docs` deshabilitado por defecto (`application.yml:21`) y Swagger UI deshabilitada (`application.yml:23`). `backend/.gitignore` excluye `target/`, `.mvn/` y `*.log` |

## Recuperación ante fallos

**No verificable / no medido.** Al no existir Dockerfile ni Compose no hay política de reinicio,
volúmenes, healthcheck de contenedor ni estrategia de backups que revisar (DEP-002). HIST-001 no tiene
persistencia, por lo que no hay datos que recuperar. La estrategia debe definirse en HIST-002
(`docs/backlog/HIST-002.md:17`), que exige política de reinicio y volúmenes si aplican.

## Herramienta de métricas

SonarQube **operativo**:

```text
GET http://sonarqube:9000/api/system/status → 200
{"id":"46AF5D23-AaJP8SLgdJA_veCzCAik","version":"9.9.8.100196","status":"UP"}
```

La API de medidas sin credenciales responde `401`:

```text
GET http://sonarqube:9000/api/measures/component?component=app-house-backend&metricKeys=coverage → 401
```

No se dispone de token en este entorno y no se prueban credenciales. La provisión de un token para
automatizar la lectura de medidas corresponde a CI/Validation; VALIDATION-001 ya declara esta
limitación. El servicio está accesible y operativo para Validation.

## Rendimiento

- **Jar:** `27.790.929` bytes (27,8 MB), medido con `ls -la`; no es el tamaño de una imagen.
- **Build Maven:** `10,152 s` con `mvn -B -DskipTests package` (sin pruebas).
- **Arranque local:** `Started Application in 12.372 seconds (process running for 14.293)` en el
  puerto 18086.
- **Imagen y despliegue:** no medidos. No hay Dockerfile ni Compose, por lo que no se puede analizar
  número de capas, tamaño de imagen ni tiempo de despliegue. No se estiman cifras.

## Métricas

| Métrica | Valor |
|---------|-------|
| Tiempo de build | `10,152 s` (Maven `package` sin tests, OpenJDK 21.0.13.1 / Maven 3.8.7). No incluye build de imagen |
| Tiempo de despliegue | **No medido** — sin Docker/Compose |
| Tamaño de imagen | **No medido** — sin Docker/Compose. Jar medido: 27.790.929 bytes |
| Servicios monitorizados | 1 (backend; `/actuator/health`, readiness y liveness verificados). Sin métricas de aplicación expuestas |

## Hallazgos

| ID | Severidad | Descripción | Estado |
|----|----|----|----|
| DEP-001 | Baja | No existe `Dockerfile` ni `.dockerignore` en el repositorio. No se crean en esta ejecución porque el despliegue está excluido del alcance de HIST-001 (`docs/design/DESIGN-001.md:65`) y se aborda en HIST-002 (`docs/backlog/HIST-002.md:9-10`). | Abierto — **excepción propuesta EXC-001: fuera de alcance, ver HIST-002** |
| DEP-002 | Baja | No existe `docker-compose.yml` ni `compose*.yml`; por tanto no hay healthcheck de contenedor, política de reinicio ni volúmenes. Planificado en HIST-002 (`docs/backlog/HIST-002.md:9-10,17`). | Abierto — **excepción propuesta EXC-001: fuera de alcance, ver HIST-002** |
| DEP-003 | Baja | No existe `.env.example` ni directorio `deploy/` o `scripts/` con artefactos de despliegue. `.env.example` está incluido en HIST-002 (`docs/backlog/HIST-002.md:10`). | Abierto — **excepción propuesta EXC-001: fuera de alcance, ver HIST-002** |
| DEP-004 | Baja | Build local no fijado: no hay Maven Wrapper (`mvnw`) ni toolchain; el README exige Maven `3.6.3+` y el entorno usado es `3.8.7`. No impide el build actual, pero reduce la reproducibilidad entre entornos. | Abierto |

## Recomendaciones

- Aprobar **EXC-001** en Review para cerrar HIST-001 sin artefactos de despliegue y ejecutar HIST-002
  para incorporar Dockerfile multi-stage con usuario no root y versiones fijadas, `.dockerignore`,
  `docker-compose.yml` con healthcheck sobre Actuator, política de reinicio y `.env.example`.
- Añadir Maven Wrapper o fijar la versión de Maven en la documentación/CI para reforzar la
  reproducibilidad del build (DEP-004).
- Medir en HIST-002 el tiempo de build de imagen, el tiempo de despliegue y el tamaño de imagen; en
  este informe quedan como **no medido** porque no hay Docker en el entorno.
- Mantener fuera de HIST-001 cualquier adición de CI/CD, base de datos o Redis; HIST-002 también
  excluye CI/CD, base de datos y Redis (`docs/backlog/HIST-002.md:11`).
- Provisionar un token de SonarQube para la lectura automatizada de medidas si CI/Validation lo
  necesita; el servicio ya está operativo.

## Resultado

Resultado: **Aprobado**

Justificación: los controles aplicables a HIST-001 en este entorno cumplen. El build Maven es
reproducible con versiones fijadas, los health checks de Actuator están verificados, no hay secretos
en código ni configuración, la configuración expone solo lo necesario y SonarQube está operativo. Los
controles de despliegue (Docker/Compose, recuperación, tiempos y tamaño de imagen) **no son
evaluables** porque no existen artefactos y están expresamente fuera del alcance aprobado; se
registran como DEP-001, DEP-002 y DEP-003 con **excepción propuesta EXC-001: fuera de alcance, ver
HIST-002**, pendiente de aprobación en Review. Si Review no aprueba EXC-001, el Loop debe volver a
Architecture/DevOps para ampliar el alcance; no hay defecto de código que devolver a Development.

Harness de retorno (si Rechazado): N/A — no aplica. La excepción propuesta se resuelve en Review.
