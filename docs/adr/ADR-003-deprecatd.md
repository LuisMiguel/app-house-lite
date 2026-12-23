# ADR-003

## Metadatos

| Campo | Valor |
|---------|---------|
| ADR ID | ADR-003 |
| Fecha | 2026-12-11 |
| Estado | Sustituido por ADR-004 (2026-12-11) |
| Elemento de origen | HIST-002 — Despliegue del backend (`docs/backlog/HIST-002.md`) |
| Tipo de Loop | Feature |
| DESIGN asociado | DESIGN-002 |
| Pull Request | #2 — https://github.com/LuisMiguel/app-house/pull/2 (`feature/HIST-002-deployment` → `master`, abierta el 2026-12-14) |
| Sustituye a | Ninguno |
| Autor | Architecture Harness (agente `architecture`) |

## Contexto

> **Nota (2026-12-11):** este ADR queda **sustituido por ADR-004**, después de que la evidencia E0
> demostrara que la imagen runtime fijada arrastra 1 vulnerabilidad crítica y 14 altas. Se mantiene como
> registro histórico de la decisión y de su razonamiento; el endurecimiento con `apk upgrade`, el criterio
> duro sobre la imagen runtime endurecida y el orden de fallback vigentes están en ADR-004.

HIST-002 exige un `Dockerfile` multi-stage, con usuario no root y versiones fijadas, y un Compose con
health check sobre Actuator. El backend es un jar de Spring Boot 4.2 sin dependencias nativas ni
estado, escucha en `SERVER_PORT` (por defecto 8080) y expone `/actuator/health`, con sondas
`liveness` y `readiness` habilitadas.

Restricciones relevantes:

- El health check del contenedor debe consultar Actuator, por lo que el runtime necesita algún cliente
  HTTP mínimo.
- El Security Harness prima sobre los Standards tecnológicos y la Política de Seguridad exige
  dependencias sin vulnerabilidades críticas conocidas; menos paquetes implica menos superficie.
- El build y las mediciones se ejecutan en un entorno Windows con Docker Desktop; el contenedor de
  agentes no tiene Docker.
- No se puede publicar ni operar un registro de imágenes propio en este alcance.

## Opciones consideradas

### Opción A

Runtime sobre `gcr.io/distroless/java21-debian12` (sin shell ni gestor de paquetes).

Ventajas:

- Superficie mínima: sin shell, sin busybox, sin gestor de paquetes.
- Imagen pequeña y sin usuario root.

Inconvenientes:

- No hay `wget` ni cliente HTTP: el health check de Compose no puede consultar Actuator sin añadir un
  binario o un proceso Java auxiliar, lo que contradice el requisito de HEALTHCHECK sobre Actuator.
- Diagnóstico en caliente muy limitado; el equipo no tiene experiencia operativa con distroless.

### Opción B (elegida)

Runtime sobre `eclipse-temurin:<TAG_JRE>-jre-alpine` (parche exacto de JDK 21, variante Alpine),
usuario no root, raíz de solo lectura con `tmpfs /tmp`, `cap_drop: ALL`, `no-new-privileges`, digest
fijado y límites de recursos (`mem_limit`, `pids_limit`). Build sobre
`maven:<TAG_MAVEN>-eclipse-temurin-21` (el `3.9.x` más reciente, ≥ `3.9.9`). Ambos tags exactos los
fija la evidencia E0; no se admiten etiquetas de familia como `21-jre-alpine` ni `latest`.

Ventajas:

- Alpine aporta `wget` de busybox: el health check consulta Actuator sin instalar paquetes.
- Imagen final pequeña (solo JRE + jar), sin JDK, Maven ni código fuente.
- Endurecimiento completo con las primitivas de Docker sin dependencias externas.
- Sin instalación de paquetes en runtime: no se añaden CVEs por `apt`/`apk` en el arranque.

Inconvenientes:

- musl en lugar de glibc: riesgo teórico de incompatibilidad con librerías nativas (no aplica a este
  backend, que no las usa).
- Diagnóstico algo más pobre que una imagen Debian con utilidades; se compensa con busybox.

### Opción C

Runtime sobre `eclipse-temurin:21-jre-noble` (Ubuntu) instalando `curl` o `wget` en el build.

Ventajas:

- glibc y compatibilidad máxima; herramientas de diagnóstico habituales.
- Health check con `curl` convencional.

Inconvenientes:

- Instalar paquetes añade capas, tamaño y superficie de vulnerabilidades que hay que escanear y
  parchear.
- Imagen mayor que la variante Alpine sin aportar nada al caso de uso.

## Decisión

Se adopta la **Opción B**: build multi-stage (`maven:<TAG_MAVEN>-eclipse-temurin-21`) y runtime
`eclipse-temurin:<TAG_JRE>-jre-alpine`, ambos fijados por **tag completo exacto + digest `sha256`**
(los valores concretos los resuelve E0 en DevOps Fase A y se escriben literales en el `Dockerfile`),
con usuario `10001:10001`, raíz de solo lectura y `/tmp` en `tmpfs`, `cap_drop: ALL`,
`no-new-privileges`, `mem_limit: 512m`, `pids_limit: 256` y health check en Compose mediante el `wget`
de busybox contra `/actuator/health/readiness`.

Se descarta declarar `HEALTHCHECK` en el `Dockerfile` para no duplicar la definición: Compose es el
orquestador del alcance y la historia exige el health check en Compose.

En cuanto a OSV, el criterio duro (cero críticas y cero altas) aplica a la **imagen de runtime** y a la
**imagen final**; el escaneo de la imagen de **build** es informativo, porque no se publica y contiene
JDK y Maven completos.

## Justificación

- Cumple el requisito de health check sobre Actuator sin instalar paquetes adicionales ni renunciar al
  usuario no root.
- Minimiza la superficie de ataque: JRE en lugar de JDK, sin gestor de paquetes en runtime, sin shell
  de login para el usuario de la aplicación.
- El digest elimina la deriva de tags mutables, que es el punto débil de «versiones fijadas» cuando se
  fija solo la etiqueta; el tag completo de parche hace explícito qué versión de JVM se ejecuta.
- El backend no usa librerías nativas, por lo que el riesgo de musl es bajo y verificable en la
  evidencia E1 antes de Validation y Security.
- Los límites de memoria y de procesos acotan el impacto de la JVM en el host sin necesidad de un
  orquestador.

## Consecuencias

### Positivas

- Imagen pequeña, reproducible y con health check funcional sobre Actuator.
- Menos paquetes que escanear y parchear; el escaneo OSV cubre un conjunto reducido.
- Ninguna dependencia de un registro propio ni de utilidades externas.

### Negativas

- Si apareciera una librería nativa glibc en el futuro, habría que revisar la base (variante `noble`).
- El diagnóstico dentro del contenedor se limita a busybox; las trazas se consultan vía `docker logs`.
- El digest y el tag de parche deben actualizarse de forma deliberada en cada parche de seguridad; no
  se actualizan solos.
- La imagen de build no está bajo el criterio duro de OSV: es una decisión consciente que se compensa
  con el escaneo de runtime y de la imagen final, ejecutados en E0 y E1.

## Aprobación

| Responsable | Fecha | Resultado |
|-------------|--------|------------|
| Luis Miguel — Product Owner | 2026-12-11 | Aprobado |

## Referencias

- `docs/design/DESIGN-002.md` (Dockerfile, Compose, endurecimiento y evidencia E1)
- `docs/framework/standards/governance.md` (Política de Seguridad, Jerarquía Normativa)
- `docs/framework/harness/security.md`, `docs/framework/harness/devops.md`
- `docs/reports/DEPLOYMENT-001.md` (ausencia de artefactos de despliegue y entorno sin Docker)
