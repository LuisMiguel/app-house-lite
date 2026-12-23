# DESIGN-002

## Metadatos

| Campo | Valor |
|---------|---------|
| Diseño | DESIGN-002 |
| Tipo de Loop | Feature |
| Modo | Completo |
| Elemento de origen | HIST-002 — Despliegue del backend (`docs/backlog/HIST-002.md`) |
| Pull Request | #2 — https://github.com/LuisMiguel/app-house/pull/2 (`feature/HIST-002-deployment` → `master`, abierta el 2026-12-14; REV-002 sincronizado) |
| ADR relacionados | ADR-002 (orden no estándar de Harness), ADR-004 (endurecimiento de imagen runtime y criterio OSV; sustituye a ADR-003) |
| Autor | Architecture Harness (agente `architecture`) |
| Fecha | 2026-12-11 |
| Iteración | 8 |

## Resumen

HIST-002 dota al backend de app-house de un despliegue reproducible y observable con Docker, **sin
tocar código de aplicación**. Se añaden cuatro artefactos versionados: `backend/Dockerfile`
(multi-stage, JRE 21 Alpine, usuario no root, versiones de imagen fijadas por tag + digest),
`backend/.dockerignore`, `docker-compose.yml` en la raíz (health check sobre Actuator readiness,
política de reinicio, publicación en `127.0.0.1:8082` por defecto, límites de log y endurecimiento del
contenedor) y `.env.example` (solo variables
no sensibles, con valores por defecto que permiten `docker compose up` sin `.env`).

El cambio es exclusivamente de operación: no hay Development Backend ni Frontend, los artefactos los
crea DevOps y Validation/Security los revisan. El orden estándar del Loop Feature (… → Validation →
Security → Documentation → **DevOps** → Review) no encaja, porque Validation y Security necesitan que
los artefactos existan y DevOps tiene como Entry Criteria los informes de ambos. La desviación se
resuelve ejecutando DevOps en dos fases y queda registrada en **ADR-002**.

Este contenedor no tiene Docker (evidencia en DEPLOYMENT-001: `command -v docker` sin salida), por lo
que las mediciones de build, despliegue y tamaño de imagen las ejecuta una persona en Windows con un
guion fijo de comandos (paquete de evidencia **E1**), y su salida se registra en VALIDATION-002 y
DEPLOYMENT-002. No se estima ninguna métrica. Por la misma limitación, la verificación OSV de las
imágenes base (evidencia **E0**) la aporta una persona antes de DevOps Fase A, y Security verifica el
resultado.

**Iteración 3 (2026-12-11).** E0 se ha ejecutado (`docs/evidence/E0-HIST-002.md`, `osv-scanner 2.7.1`)
y **desmiente la elección de la iteración 2**: la imagen de runtime
`eclipse-temurin:21.0.13_9-jre-alpine` (Alpine 3.24) arrastra `31 known vulnerabilities (1 Critical,
14 High, 15 Medium, 1 Low)`, todas con corrección disponible, lo que incumple el criterio duro. Se
mantiene la familia Alpine (JRE pequeño, `wget` de busybox para el health check) pero se **endurece la
etapa runtime con `apk upgrade --no-cache`**, se traslada el criterio duro a la **imagen final que se
despliega** y se añade una verificación E0-bis sobre la imagen endurecida. La decisión queda en
**ADR-004**, que sustituye a ADR-003. Además se alinea la evidencia con las reglas 11-12 del
`AGENTS.md` vigente: `docs/evidence/E0-<ID>.md` y `docs/evidence/E1-<ID>.md`, aportadas por la persona
y citadas por los agentes.

**Iteración 4 (2026-12-11).** El puerto 8080 está ocupado en la máquina del operador, así que el
**puerto del host por defecto pasa de 8080 a 8082** (`${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080`).
El **puerto del contenedor sigue siendo 8080**: el proceso Java conserva `SERVER_PORT=8080`, `EXPOSE 8080`
y el health check contra `127.0.0.1:8080`, de modo que no se toca configuración de la aplicación ni el
endurecimiento. Solo cambian el valor por defecto de `APP_HOST_PORT` (Compose y `.env.example`) y las URLs
del guion E1 (`localhost:8082`). El puerto sigue siendo configurable, por lo que la decisión no ata el
despliegue a una máquina concreta.

**Iteración 5 (2026-12-13).** La repetición de E1 corrigió VAL-001 (build `--no-cache` 110,18 s,
despliegue 7,32 s, `ping` correcto), pero VAL-002 se repitió: tras `docker kill` el contenedor quedaba
`exited` con `RestartCount 0`. Con `restart: unless-stopped` una **parada manual** no debe reiniciarse
(esa es justamente la diferencia con `always`), así que la comprobación estaba midiendo lo contrario de lo
que se quería demostrar. La verificación de recuperación pasa a provocar una **caída real del proceso
principal (PID 1) desde dentro del contenedor**, que Docker no puede atribuir al operador, y se documenta
explícitamente que `docker kill`, `docker compose kill` y `docker compose stop` son paradas manuales. No
cambian artefactos ni decisiones de imagen, puerto o endurecimiento.

**Iteración 6 (2026-12-13).** La prueba de la iteración 5 no es viable con estos artefactos: el contenedor
no es root y lleva `cap_drop: ALL`, y el PID 1 de un namespace no se deja matar desde dentro, así que
`kill -9 1` no surte efecto (`RestartCount` sigue en 0 y el proceso continúa); `docker kill`/`stop` son
paradas manuales que con `unless-stopped` no reinician. Se acepta que **CA4 es documental** («estrategia de
recuperación documentada»): E1 registra la **política efectiva** de reinicio y DEPLOYMENT-002 documenta la
estrategia, sin exigir una demostración en ejecución. El riesgo de que el reinicio automático no funcione
queda registrado como RSK-022 (Media).

**Iteración 7 (2026-12-13).** VALIDATION-002 (iteración 2) mantiene **VAL-001 (Alta)**: el tiempo de
despliegue de E1 (`7,319042 s` hasta `healthy`) no es verificable, porque el `healthcheck` del Compose tiene
`interval: 10s` (el primer sondeo no llega antes de 10 s) y en ese mismo bloque el contenedor figura
`Up 29 seconds (healthy)`. Dos ejecuciones independientes dan valores casi idénticos (7,098 s y 7,319 s),
así que el defecto es **sistemático en el método de captura**, no un despiste puntual: `Measure-Command`
sobre `docker compose up -d --wait` no acredita el intervalo real entre «se arranca» y «se observa
`healthy`», y puede devolver el tiempo de una operación que no recreó el contenedor. El paso 3 de E1 pasa a
medir **reloj de pared desde `up -d` hasta el primer `healthy` observado por sondeo** (`docker inspect` cada
500 ms), registrando además `Created`/`StartedAt` y las marcas de tiempo de `docker events` para que
Validation pueda contrastar. Se documenta la **cota inferior esperada** (≈ `interval` = 10 s): cualquier
cifra por debajo es medición inválida y debe repetirse, nunca registrarse. No cambian artefactos, imagen,
puerto ni endurecimiento; el riesgo se registra como RSK-023.

**Iteración 8 (2026-12-13).** La E1 reejecutada sobre `dca4bdd` con el sondeo de la iteración 7 registra
**7,8616381 s** hasta `healthy`, coherente con `Created 19:57:13.639` / `StartedAt 19:57:13.906` y con
`Up 7 seconds (healthy)` del paso 4. Tres ejecuciones independientes dan la misma magnitud (7,098 / 7,319 /
7,862 s), así que **la «cota inferior ≈ `interval` = 10 s» que fijé en la iteración 7 no se sostiene**: el
intervalo nominal del `healthcheck` no es una cota inferior verificada del instante en que el motor declara
`healthy`. Se **retira esa regla** y se sustituye por un criterio de **coherencia interna**, que es lo que
Validation puede auditar: la cifra debe cuadrar con `Created`/`StartedAt` y con el **log de sondas**
(`docker inspect --format "{{json .State.Health}}"`, con `Start`/`End`/`ExitCode` de cada sonda), y el
`Up X seconds (healthy)` del paso 4 debe coincidir dentro de ±1 s. E1 incorpora ese volcado del log. Sin
cambios de artefactos; el riesgo se registra como RSK-024.

### Definition of Ready

| Criterio | Evidencia en HIST-002 | Estado |
|---|---|---|
| Contexto: elemento de origen | `docs/backlog/HIST-002.md` | Cumple |
| Alcance: descripción clara | Secciones «Descripción» y «Alcance» con incluido y excluido explícitos | Cumple |
| Aceptación: criterios | 5 criterios de aceptación numerados | Cumple |
| Dependencias | «Dependencias: HIST-001 aprobado»; HIST-001 está cerrado y en `master` (REVIEW-001 con EXC-001 aprobada el 2026-12-10) | Cumple |
| Prioridad | «Prioridad: Media» | Cumple |

### Modo

Loop Feature ⇒ modo **Completo** conforme a `docs/framework/harness/architecture.md`. Se registra
igualmente la evaluación de las cinco condiciones de escalado (más abajo), que confirmarían el modo
Completo si el Loop fuera Bugfix o Refactor.

## Alcance

### Incluido

- `backend/Dockerfile` multi-stage (build con Maven + JDK 21, runtime con JRE 21), usuario no root,
  imágenes base fijadas por tag completo exacto y digest.
- `backend/.dockerignore`.
- `docker-compose.yml` en la raíz con un único servicio `backend`: health check sobre
  `/actuator/health/readiness`, política de reinicio, variables por entorno con valores por defecto,
  publicación atada a `127.0.0.1` y puerto de host `8082` por defecto, límites de recursos (`mem_limit`, `pids_limit`),
  límites de log y endurecimiento (`read_only`, `tmpfs`, `cap_drop`, `no-new-privileges`).
- `.env.example` en la raíz con variables no sensibles y sus valores por defecto, incluidas `APP_BIND_ADDR` y
  `APP_HOST_PORT=8082`.
- `.gitattributes` mínimo para forzar EOL `LF` en `Dockerfile` y `*.yml` (ejecución desde Windows).
- Entrada de `.env` en el `.gitignore` raíz si no está ya cubierta.
- `docs/operations/despliegue.md`: guía de despliegue (build, arranque, variables, health check,
  recuperación, métricas y límites conocidos). Es el destino de la documentación de operación, **no**
  `backend/README.md`.
- Estrategia de recuperación documentada (reinicio automático, sin volúmenes porque no hay estado).
- Guion de medición **E1** (Windows) y su registro en VALIDATION-002 y DEPLOYMENT-002.
- Verificación OSV de las imágenes base (informativo en build; duro en la imagen runtime endurecida,
  evidencia **E0-bis**) y de la imagen final que se despliega (criterio duro, evidencia **E1**).

### Excluido

- Cualquier cambio en `backend/src/**`, `backend/pom.xml` o `frontend/` (el backend de HIST-001 está
  cerrado; no se reabre).
- Cambios en `backend/README.md` por motivo de despliegue: la guía de operación vive en
  `docs/operations/despliegue.md` y el README del backend no se usa como manual de despliegue.
- CI/CD, pipelines, registros de imágenes y publicación automática.
- Base de datos, PostgreSQL, migraciones y volúmenes de datos.
- Redis y caché.
- Balanceador, proxy inverso, TLS y secretos de aplicación (no existen en el alcance actual).
- Maven Wrapper (DEP-004): se mantiene abierto y fuera de HIST-002; dentro de la imagen, la
  reproducibilidad del build la aporta la imagen `maven` fijada.
- Orquestadores distintos de Docker Compose (Kubernetes, Swarm).

## Situación actual

- El backend existe y está cerrado: `backend/pom.xml` (Spring Boot `4.2.0`, Java 21, springdoc
  `3.2.1`, ArchUnit `1.5.1`, JaCoCo `0.8.16`), `backend/src/main/**`, pruebas y `backend/README.md`.
  El jar se genera como `backend/target/app-house-backend-0.1.0-SNAPSHOT.jar`.
- Actuator expone `health,info` con sondas habilitadas (`backend/src/main/resources/application.yml`),
  y en ejecución local se verificaron `/actuator/health`, `/actuator/health/readiness` y
  `/actuator/health/liveness` (DEPLOYMENT-001), por lo que existe el endpoint que necesita el health
  check del contenedor.
- No existe ningún artefacto de despliegue. DEPLOYMENT-001 lo acredita con una búsqueda `find` sin
  coincidencias de `Dockerfile*`, `*.dockerignore`, `docker-compose*.yml`, `compose*.yml` o
  `.env.example`, y registra los hallazgos **DEP-001**, **DEP-002** y **DEP-003**, cuya implementación
  EXC-001 trasladó expresamente a HIST-002 (REVIEW-001, 2026-12-10).
- El entorno de agentes no dispone de Docker ni de Docker Compose (DEPLOYMENT-001: `command -v docker`
  y `command -v docker-compose` sin salida), y la ejecución de comandos de red desde este contenedor
  está restringida. En consecuencia, ni el build de imagen, ni el despliegue, ni el escaneo de
  imágenes pueden ejecutarse aquí.

## Causa raíz (solo Bugfix)

N/A (Loop Feature).

## Línea base y motivación (solo Refactor)

N/A (Loop Feature).

## Solución propuesta

### Estructura de artefactos

```text
docker-compose.yml          raíz del repositorio, servicio único `backend`
.env.example                raíz, variables no sensibles con valores por defecto
.gitattributes              raíz, EOL LF para Dockerfile y *.yml
.gitignore                  raíz, añade `.env` (si no está cubierto)
docs/operations/despliegue.md   guía de despliegue, creada por Documentation
backend/
├── Dockerfile              multi-stage: build (Maven + JDK 21) -> runtime (JRE 21 Alpine)
└── .dockerignore           excluye target/, .mvn/, logs e IDE
```

El contexto de build es `backend/` (no la raíz): la imagen no necesita `docs/`, `frontend/` ni `.git`.
Por eso `.dockerignore` vive en `backend/` y Compose declara `build.context: ./backend`.

### Dockerfile (multi-stage)

| Etapa | Imagen base | Contenido |
|---|---|---|
| `build` | `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` | `pom.xml`, resolución de dependencias con caché de BuildKit en `/root/.m2`, `src/`, `mvn -B -DskipTests package` |
| runtime | `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` + `RUN apk upgrade --no-cache` | usuario `app` UID/GID `10001` sin privilegios, `app.jar`, `EXPOSE 8080`, `ENTRYPOINT` con `java -XX:MaxRAMPercentage=75.0 -jar /app/app.jar` |

`<TAG_MAVEN>` y `<TAG_JRE>` son **tags completos y exactos**, no etiquetas de familia, y los fija
**E0** consultando el registro; el `Dockerfile` los escribe literales junto al digest. No se acepta
`21-jre-alpine`, `3.9-eclipse-temurin-21` ni `latest`, porque son etiquetas móviles. Valores vigentes
aportados por E0 (`docs/evidence/E0-HIST-002.md`, 2026-12-11): `maven:3.9.16-eclipse-temurin-21`
(digest `sha256:99e61abc…78320`) y `eclipse-temurin:21.0.13_9-jre-alpine`
(digest `sha256:ac05c3c4…4af474`).

Decisiones concretas:

- **Multi-stage** para que la imagen final no contenga Maven, JDK completo, código fuente ni la caché
  de dependencias.
- **`-DskipTests` en la imagen**: las pruebas se ejecutan en Validation con `mvn verify` (sin cambios
  de código, pero se re-verifica). Se evita duplicar el gate de pruebas y contaminar la métrica de
  tiempo de build (CA5). Se documenta en `docs/operations/despliegue.md`.
- **Copiar solo el jar** con `COPY --from=build --chown=10001:10001 /build/target/app-house-backend-*.jar /app/app.jar`.
- **Endurecimiento de paquetes del sistema (iteración 3)**: en la etapa runtime, antes de crear el
  usuario, `RUN apk upgrade --no-cache && rm -rf /var/cache/apk/*`. Corrige los 31 avisos de la base
  Alpine 3.24 cuyas versiones instaladas tienen arreglo publicado (openssl, sqlite, gnutls, expat,
  busybox, zlib, libfontenc) y evita distribuir una imagen que ya nace vulnerable. La imagen final es la
  que se escanea con criterio duro (E1); la base endurecida se verifica en E0-bis.
- **Usuario no root** creado en la etapa final con busybox (`addgroup -S -g 10001 app`,
  `adduser -S -u 10001 -G app -h /app -s /sbin/nologin app`) y `USER 10001:10001`.
- **Sin `HEALTHCHECK` en el Dockerfile**: el health check se declara una sola vez en
  `docker-compose.yml`, que es el orquestador del alcance (HIST-002 lo exige sobre Compose). Evita dos
  definiciones que puedan divergir.
- **Sin secretos**: no hay `ARG`/`ENV` con credenciales, ni `COPY .env`, ni `RUN` con tokens.
- **Fijado por tag completo exacto + digest**: `<TAG_*>` y `<DIGEST_*>` se resuelven en la evidencia **E0** y se
  escriben literales en el `Dockerfile`. Ningún `latest` ni etiqueta de familia.

### docker-compose.yml

```yaml
name: app-house

services:
  backend:
    image: app-house-backend:${APP_IMAGE_TAG:-0.1.0}
    build:
      context: ./backend
      dockerfile: Dockerfile
    ports:
      - "${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080"
    environment:
      SERVER_PORT: "8080"
      JAVA_TOOL_OPTIONS: "${JAVA_TOOL_OPTIONS:-}"
    healthcheck:
      test: ["CMD-SHELL", "wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness || exit 1"]
      interval: 10s
      timeout: 3s
      retries: 5
      start_period: 60s
    restart: unless-stopped
    mem_limit: 512m
    pids_limit: 256
    read_only: true
    tmpfs:
      - /tmp:rw,noexec,nosuid,size=64m
    cap_drop:
      - ALL
    security_opt:
      - no-new-privileges:true
    logging:
      driver: json-file
      options:
        max-size: "10m"
        max-file: "3"
```

Justificación de cada bloque:

| Bloque | Decisión | Motivo |
|---|---|---|
| `image` | `app-house-backend:${APP_IMAGE_TAG:-0.1.0}` | Etiqueta fija, nunca `latest` (CA3); permite reconstruir con `docker compose build` |
| `ports` | `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` | El puerto del contenedor es fijo (8080) y no cambia: el backend ya escucha ahí y el health check apunta a él. La publicación se ata a `127.0.0.1` por defecto y el **puerto del host es 8082** porque el 8080 está ocupado en la máquina del operador (iteración 4); sigue siendo configurable con `APP_HOST_PORT` |
| `environment.SERVER_PORT` | `8080` fijo | La aplicación ya lee `SERVER_PORT`; el health check apunta a un puerto estable |
| `healthcheck` | `wget` de busybox contra `/actuator/health/readiness` | Actuator devuelve `503` si no está listo y `wget` falla con código distinto de 0; la sonda de readiness es la semántica correcta para «listo para recibir tráfico». No se instala `curl` (menos superficie de ataque). `start_period: 60s` cubre con margen el arranque medido de 12,372 s en DEPLOYMENT-001 (sección «Rendimiento»: `Started Application in 12.372 seconds`) |
| `restart` | `unless-stopped` | Recuperación automática ante fallo del proceso o reinicio del host, sin resucitar paradas manuales. `always` se descarta porque impide una parada deliberada |
| `mem_limit` | `512m` | Cota de memoria del contenedor: evita que la JVM y el host queden sin recursos y sirve de referencia frente a `MaxRAMPercentage=75`. Valor a confirmar con la medición de E1 |
| `pids_limit` | `256` | Limita la creación de procesos e hilos descontrolados (incluida una posible explosión de hilos de la JVM); el proceso normal usa bastantes menos |
| `read_only` + `tmpfs /tmp` | raíz de solo lectura con `/tmp` escribible | Impide escribir en la capa de la imagen; Spring Boot/Tomcat necesitan `/tmp` para directorios temporales |
| `cap_drop: ALL`, `no-new-privileges` | sin capacidades | JVM en escucha de un puerto no privilegiado (>1024) no necesita ninguna |
| `logging` | `json-file` con rotación 10 MB × 3 | Evita llenar el disco del host; logs por stdout (12-factor), sin ficheros dentro del contenedor |

Sin `version:` (obsoleto en Compose v2) y sin `depends_on` (no hay otros servicios).

### Variables por entorno y `.env.example`

`.env.example` (versionado, sin secretos; `.env` no se versiona):

| Variable | Ámbito | Valor por defecto | Secreto |
|---|---|---|---|
| `APP_BIND_ADDR` | Compose | `127.0.0.1` | No |
| `APP_HOST_PORT` | Compose | `8082` | No |
| `APP_IMAGE_TAG` | Compose | `0.1.0` | No |
| `JAVA_TOOL_OPTIONS` | Contenedor (opcional) | vacío | No |

`APP_BIND_ADDR` por defecto en `127.0.0.1`: el backend solo queda accesible desde el propio host y no
expuesto a la red local salvo que el operador lo cambie de forma explícita (por ejemplo `0.0.0.0`).
`APP_HOST_PORT` por defecto en `8082` desde la iteración 4, porque el 8080 está ocupado en la máquina del
operador; el puerto del contenedor no cambia (8080) y el valor sigue siendo configurable. Ambas variables
se documentan en `docs/operations/despliegue.md` junto con el resto.

Todas las variables usan la sintaxis `${VAR:-valor}`, de modo que `docker compose up` funciona sin
`.env` (arranque reproducible por defecto) y `.env` solo ajusta valores del entorno local. HIST-002 no
introduce ningún secreto: no hay credenciales, claves ni tokens porque base de datos y Redis están
excluidos. `.env` se añade a `.gitignore` para que un `.env` real nunca se versione.

### Estrategia de recuperación

| Aspecto | Decisión |
|---|---|
| Reinicio del proceso | `restart: unless-stopped`; Docker reinicia el contenedor si el proceso termina con error y al arrancar el demonio |
| Fallo de salud | `wget` contra readiness devuelve código distinto de 0; el contenedor queda `unhealthy` y el estado es visible en `docker compose ps` y `docker inspect` |
| Comprobación de recuperación | **Documental (iteración 6)**: E1 registra la política efectiva (`HostConfig.RestartPolicy.Name` y `restart` en `docker compose config`) y DEPLOYMENT-002 documenta la estrategia; **no se exige demostrar el reinicio**. Matar el PID 1 desde dentro no es viable (PID 1 protegido en su namespace, contenedor no root y `cap_drop: ALL`) y `docker kill`/`stop` son paradas manuales que con `unless-stopped` no reinician; demostrarlo exigiría reiniciar el motor de Docker, fuera del alcance de E1 (RSK-022) |
| Persistencia | Ninguna: el backend no tiene estado (sin base de datos ni Redis). No se declaran volúmenes |
| Recuperación tras caída del host | `docker compose up -d --wait` reconstruye el entorno desde la imagen; no hay datos que restaurar |
| Reversión | Volver a una etiqueta anterior de `APP_IMAGE_TAG` y `docker compose up -d --wait`. No hay migraciones ni estado que deshacer |
| Pérdida de logs | Rotación `10m × 3`; los logs son locales al host y no se declaran persistentes (fuera de alcance la agregación centralizada) |

### Verificación OSV (evidencias E0 y E0-bis)

Las versiones de aplicación no cambian en HIST-002 (mismo `pom.xml` que SECURITY-001, ya escaneado con
OSV). Lo que se fija nuevo son **dos imágenes base**, y su verificación requiere descargar la imagen y
generar su inventario (`osv-scanner` sobre imagen), lo que exige Docker. Por eso la evidencia la aporta
una persona en `docs/evidence/E0-HIST-002.md` (regla 12 de `AGENTS.md`); los agentes la citan y nunca la
completan ni la estiman.

Las dependencias de aplicación no se tocan: `backend/pom.xml` conserva las versiones ya verificadas en
SECURITY-001 (Spring Boot `4.2.0`, springdoc `3.2.1`, ArchUnit `1.5.1`, JaCoCo `0.8.16`), por lo que no
hay artefacto Maven nuevo que consultar en la API de OSV. La API de OSV no evalúa imágenes de
contenedor, así que la verificación de las bases y de la imagen final se hace necesariamente con
`osv-scanner scan image` sobre la imagen descargada, que requiere Docker.

#### Resultado de E0 (ejecutado el 2026-12-11)

Aportado por la persona en `docs/evidence/E0-HIST-002.md`, con `osv-scanner 2.7.1` (osv-scalibr 0.5.3):

| Imagen | Tag completo exacto | Digest `sha256` | Resultado OSV | Criterio |
|---|---|---|---|---|
| build | `maven:3.9.16-eclipse-temurin-21` | `99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` | 39 paquetes, 115 avisos (2 críticas, 30 altas) | Informativo |
| runtime | `eclipse-temurin:21.0.13_9-jre-alpine` (Alpine 3.24) | `ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` | 7 paquetes, 31 avisos (**1 crítica, 14 altas**), 31 corregibles | **Duro — incumplido** |

Paquetes afectados en runtime, todos con corrección publicada: `openssl 3.5.9-r0` (12 avisos),
`sqlite 3.53.4-r0` (10), `gnutls 3.8.13-r0` (3), `expat 2.10.0-r0` (3), `busybox 1.37.0-r31` (1),
`libfontenc 1.1.9-r0` (1) y `zlib 1.3.2-r1` (1). El tag fijado arrastra versiones anteriores a los
parches de Alpine 3.24, por lo que fijar solo el tag no basta.

#### Decisión de la iteración 3 (ADR-004)

No se cambia de familia ni se relaja el criterio. Se **endurece la etapa runtime con
`apk upgrade --no-cache`** (los 31 avisos tienen arreglo disponible) y se aplica el criterio duro a la
**imagen final que se despliega**:

- **Duro** — cero críticas y cero altas en la **imagen final** `app-house-backend:<APP_IMAGE_TAG>`
  (E1, `osv-scanner scan image`), que es el artefacto que se ejecuta. Alineado con la Política de
  Seguridad de `governance.md`.
- **Duro** — cero críticas y cero altas en la **imagen runtime endurecida** (E0-bis), que se obtiene
  construyendo la etapa runtime sin el jar o escaneando la imagen final; si E0-bis no puede ejecutarse
  por separado, la imagen final de E1 la sustituye como evidencia.
- **Informativo** — la imagen de **build** (`maven`, con JDK, Maven, git, curl y wget; no se publica):
  se registra y no bloquea por sí sola, como ya preveía el diseño.
- Medias y bajas se registran como hallazgos con severidad y acción planificada.

#### E0-bis: comprobación de la imagen endurecida

```powershell
# Evidencia a pegar en docs/evidence/E0-HIST-002.md (ampliación)
osv-scanner --version
docker build --target runtime -t app-house-backend:runtime-hardened ./backend
osv-scanner scan image app-house-backend:runtime-hardened
docker image inspect app-house-backend:runtime-hardened --format "{{.Id}} {{.Size}}"
```

Criterio de salida de E0-bis: cero críticas y cero altas. Si la imagen endurecida sigue con altas o
críticas, el orden de fallback es: (1) tag de parche superior de la misma familia si E0 demuestra que
existe; (2) `eclipse-temurin:<mismo parche>-jre-noble` con el cliente HTTP que corresponda para el
health check; (3) parada y retorno a Architecture. No se relaja el criterio ni se usa `latest`.

> **Estado:** E0 ejecutado y registrado; E0-bis **pendiente** (requiere Docker y la imagen endurecida).
> DevOps Fase A puede escribir el `Dockerfile` con la base y el endurecimiento definidos, pero no puede
> iniciar E1 hasta que E0-bis esté aportado.

Los resultados se registran también en DEPLOYMENT-002 (cita de la evidencia) y se verifican en
SECURITY-002.

### Medición en Windows (evidencia E1)

Una persona con Docker Desktop ejecuta el siguiente guion sobre el commit de la rama (registrando
`git rev-parse HEAD`) y pega la salida completa en `docs/evidence/E1-HIST-002.md` **antes de
Validation** (regla 12 de `AGENTS.md`). Es la única fuente de las métricas de operación; no se estiman
valores y los agentes no completan la evidencia.

```powershell
# 0. Entorno y versión medida
docker version
docker compose version
git rev-parse HEAD

# 1. Tiempo de build (limpio, sin caché de capas): una sola ejecución, cronometrada
Measure-Command { docker compose build --no-cache } | Select-Object TotalSeconds

# 2. Tamaño de imagen
docker images app-house-backend --format "{{.Repository}}:{{.Tag}} {{.Size}}"
docker image inspect app-house-backend:0.1.0 --format "{{.Size}}"

# 2b. Entorno limpio: no debe existir .env (todas las variables tienen valor por defecto)
Test-Path .env        # debe devolver False; si devuelve True, repetir el arranque sin .env

# 3. Tiempo de despliegue hasta healthy (reloj de pared, sondeo propio)
docker compose down --remove-orphans
docker compose ps -a                                            # debe estar vacío
$t0 = Get-Date
docker compose up -d
do {
  Start-Sleep -Milliseconds 500
  $estado = docker inspect --format "{{.State.Health.Status}}" (docker compose ps -q backend)
} until ($estado -eq "healthy")
$t1 = Get-Date
"Despliegue hasta healthy: {0} s" -f ($t1 - $t0).TotalSeconds
docker inspect --format "{{.Created}} {{.State.StartedAt}} {{.State.Health.Status}}" (docker compose ps -q backend)
docker inspect --format "{{json .State.Health}}" (docker compose ps -q backend)   # log de sondas: Start/End y ExitCode
# Criterio de validez (iteración 8): la cifra debe ser coherente con `StartedAt` y con la última sonda del
# log de health (`End` ≈ `StartedAt` + despliegue), y el `Up X seconds (healthy)` del paso 4 debe coincidir
# dentro de ±1 s. No se fija cota teórica: el `interval` nominal no es una cota inferior verificada.

# 4. Estado y health check
docker compose ps
docker inspect --format "{{.State.Health.Status}}" (docker compose ps -q backend)

# 5. Verificación funcional y de red
docker port (docker compose ps -q backend)                       # debe publicar 127.0.0.1:8082
(Invoke-WebRequest http://localhost:8082/api/v1/ping -UseBasicParsing).Content
(Invoke-WebRequest http://localhost:8082/actuator/health/readiness -UseBasicParsing).Content

# 6. Recuperación: comprobación documental de la política (CA4 no exige demostrar el reinicio)
docker inspect --format "{{.HostConfig.RestartPolicy.Name}}" (docker compose ps -q backend)   # unless-stopped
docker compose config | Select-String -Pattern "restart"                                       # política efectiva
# No se provoca el reinicio: matar el PID 1 desde dentro no es posible (PID 1 protegido en su
# namespace, contenedor no root y cap_drop: ALL) y `docker kill`/`stop` son paradas manuales que
# con unless-stopped no reinician. Demostrarlo exigiría reiniciar el motor de Docker (fuera del
# alcance de E1). La estrategia se documenta en docs/operations/despliegue.md y DEPLOYMENT-002.

# 7. Usuario no root, endurecimiento y límites
docker compose exec backend id
docker compose exec backend sh -c "touch /tmp/probe && echo tmp-ok"
docker compose exec backend sh -c "touch /app/probe"   # debe fallar: raíz de solo lectura
docker inspect --format "{{.HostConfig.Memory}} {{.HostConfig.PidsLimit}}" (docker compose ps -q backend)
docker compose exec backend sh -c "cat /sys/fs/cgroup/memory.max 2>/dev/null || cat /sys/fs/cgroup/memory/memory.limit_in_bytes"

# 8. Ausencia de secretos y configuración efectiva
docker compose config
docker history --no-trunc app-house-backend:0.1.0

# 9. OSV de la imagen final (criterio duro)
osv-scanner --version
osv-scanner scan image app-house-backend:0.1.0
# Alternativa si no hay osv-scanner:
# docker scout cves app-house-backend:0.1.0
```

Registro de la evidencia:

| Métrica / comprobación | Destino | Quién |
|---|---|---|
| Tiempo de build, tiempo de despliegue, tamaño de imagen | Tabla «Métricas» de DEPLOYMENT-002 | DevOps Fase B transcribe la salida de E1 |
| Estado `healthy`, respuesta de `/api/v1/ping` y de readiness, publicación en `127.0.0.1` | Tabla de criterios de aceptación de VALIDATION-002 | Validation |
| Usuario no root, raíz de solo lectura, `tmpfs`, `cap_drop`, `mem_limit` y `pids_limit` efectivos, política de reinicio efectiva | Sección de seguridad operativa de DEPLOYMENT-002 y SECURITY-002 | DevOps Fase B / Security |
| OSV de runtime (E0/E0-bis) e imagen final (E1) — criterio duro; imagen de build — informativo | `docs/evidence/E0-HIST-002.md` y sección de vulnerabilidades de SECURITY-002 | Persona / Security |
| Salida cruda (bloques de código) | `docs/evidence/E1-HIST-002.md` (aportada por la persona); DEPLOYMENT-002 la cita y reproduce las métricas | Persona; DevOps Fase B / Validation la citan |

Si E1 no se ejecuta o no se aporta, Validation y Security registran hallazgo y el Loop se bloquea:
no se sustituye por estimaciones.

> **Adenda de HIST-005 (2026-12-17).** Para la evidencia E1 de HIST-005, el guion vigente es el de
> DESIGN-005 §1 («Guion E1 limpio»), que sustituye al guion de esta sección solo a efectos de esa
> captura. La ejecución limpia se registra en `docs/evidence/E1-HIST-002.md` sustituyendo por completo
> el contenido anterior (histórico conservado en Git) y sus resultados se publican en
> `docs/operations/despliegue.md` §8.2. Esta adenda es informativa y **no altera ninguna decisión
> aprobada de HIST-002** (imagen, puertos, límites `mem_limit: 512m`/`pids_limit: 256`, health check,
> recuperación ni criterios de aceptación); si Documentation detectara un cambio de decisión, se
> detendría y lo escalaría a Re-validación (`governance.md`).

### Orden de Harness (desviación, ADR-002)

Orden estándar del Loop Feature: Architecture → Development Backend → Development Frontend →
Validation → Security → Documentation → **DevOps** → Review.

Orden propuesto para HIST-002:

```text
Architecture (Completo) → Aprobación de diseño
→ E0 (persona): tags exactos, digests y OSV de las bases → docs/evidence/E0-HIST-002.md   [hecho]
→ DevOps Fase A  (crea Dockerfile con base + endurecimiento, .dockerignore, Compose, .env.example, .gitignore, .gitattributes; sin informe)
→ E0-bis (persona): OSV de la imagen runtime endurecida → amplía docs/evidence/E0-HIST-002.md
→ E1 (persona): build, up, mediciones y OSV de la imagen final → docs/evidence/E1-HIST-002.md
→ Validation      (CA1-CA5 con E1; mvn verify; sin cambios de código)
→ Security        (secretos, endurecimiento, OSV, digest, configuración)
→ Documentation   (guía en docs/operations/despliegue.md; sincronización DESIGN/ADR)
→ DevOps Fase B   (verifica y emite DEPLOYMENT-002 citando E0/E1)
→ Review
```

**Evidencia (reglas 11-12 de `AGENTS.md`):** la salida cruda la aporta la persona en
`docs/evidence/E0-HIST-002.md` y `docs/evidence/E1-HIST-002.md`; los agentes la citan y nunca la
estiman, completan ni corrigen. E0 y E0-bis preceden a cualquier artefacto dependiente de la imagen y
E1 precede a Validation. La evidencia pendiente de commit en el momento de escribir esto debe
versionarse en la rama de la historia antes de invocarse los Harness que la citan.

**Nota de gobernanza:** el `AGENTS.md` con las reglas 11-12 estaba modificado sin confirmar en
`feature/HIST-002-deployment`. Conforme a la regla 11, ese cambio de framework debe trasladarse a una
rama `chore/*`; no entra en el commit de este diseño (Architecture solo escribe en `docs/design` y
`docs/adr`). **Resuelto el 2026-12-14:** el cambio se retiró de la rama en `a25a3b6` y vive en
`chore/HIST-002-agents-md` (`2985990`); VAL-010 cerrado.

**Prerrequisito de permisos (iteración 2):** DevOps Fase A necesita editar `.gitignore` y `.gitattributes`,
que están fuera del permiso de edición actual del agente `devops`. Antes de iniciar la Fase A se aplica un
parche de permisos al agente `devops` limitado a esos dos ficheros de la raíz; sin el parche, la Fase A no
se inicia (no se deja `.env` sin excluir de Git ni los ficheros sin EOL `LF`) y el bloqueo se registra en
el informe de DevOps.

Por qué no vale el orden literal: Validation necesitaría verificar CA1–CA5 sobre artefactos que aún no
existen, y DevOps no puede emitir DEPLOYMENT sin los informes de Validation y Security (Entry Criteria
del Harness). Por qué no basta con adelantar DevOps completo: el Deployment Report quedaría emitido
antes de que Validation y Security evalúen los artefactos nuevos, y cualquier corrección lo invalidaría.
La solución es partir DevOps en **Fase A** (autoría de artefactos, sin informe ni consumo del gate) y
**Fase B** (verificación y cierre, cumpliendo el Entry Criteria del Harness). La decisión y sus
consecuencias están en **ADR-002**; no se altera el orden de Validation, Security, Documentation ni
Review.

Retornos: si E1 falla, vuelve a DevOps Fase A (máximo 3 iteraciones). Si Validation o Security
bloquean, el Loop retorna a DevOps (artefactos) o a Architecture si el fallo es de diseño, conforme al
Control de Loops de `governance.md`.

### Endurecimiento y cumplimiento de seguridad

| Control | Implementación |
|---|---|
| Usuario no root | UID/GID `10001`, sin shell de login; `USER 10001:10001` |
| Sistema de ficheros | `read_only: true` + `tmpfs /tmp` (`noexec,nosuid`) |
| Capacidades | `cap_drop: ALL` y `no-new-privileges:true` |
| Secretos | Ninguno en imagen, Compose ni scripts; `.env` fuera de Git; `docker history` se revisa en E1 |
| Superficie | JRE en lugar de JDK, sin `curl`, sin utilidades extra; `apk` solo se usa al construir la imagen (upgrade de parches), nunca al arrancar |
| Recursos | `mem_limit: 512m` y `pids_limit: 256` acotan memoria y procesos del contenedor |
| Versiones | Tag completo exacto + digest en ambas bases; etiqueta de imagen de aplicación sin `latest` |
| Observabilidad | Logs por stdout con rotación; Actuator `health,info` únicamente |
| Exposición de red | Un solo puerto publicado, atado a `127.0.0.1` por defecto vía `APP_BIND_ADDR` y con puerto de host `8082` (configurable con `APP_HOST_PORT`) |

## Componentes afectados

| Componente | Impacto |
|------------|----------|
| `backend/Dockerfile` | Nuevo: imagen multi-stage del backend |
| `backend/.dockerignore` | Nuevo: contexto de build mínimo |
| `docker-compose.yml` | Nuevo: servicio `backend`, health check, reinicio, publicación en `127.0.0.1`, límites de recursos y endurecimiento |
| `.env.example` | Nuevo: variables no sensibles con valores por defecto |
| `.gitattributes` | Nuevo: EOL `LF` para `Dockerfile` y `*.yml` (requiere parche de permisos del agente `devops`) |
| `.gitignore` | Añade `.env` si no está cubierto (requiere el mismo parche de permisos) |
| `docs/operations/despliegue.md` | Nuevo: guía de despliegue y operación (Documentation) |
| `backend/src/**`, `backend/pom.xml` | Sin cambios |
| `frontend/**` | Sin cambios |
| `docs/reports/DEPLOYMENT-002.md` | Nuevo: informe de DevOps con las métricas de E1 |
| `docs/design/DESIGN-002.md`, `docs/adr/ADR-002.md`, `docs/adr/ADR-004.md` | Artefactos de este Harness (ADR-004 sustituye a ADR-003) |

## APIs afectadas

| API | Cambio |
|------|---------|
| `GET /api/v1/ping` | Sin cambios; se consume en E1 como prueba funcional del contenedor |
| `GET /actuator/health`, `/actuator/health/readiness` | Sin cambios; el health check del contenedor los consume |
| Contrato OpenAPI (`docs/api/openapi.json`) | Sin cambios: el despliegue no añade ni modifica operaciones |

## Modelo de datos

Sin cambios. No hay base de datos, entidades, migraciones ni volúmenes; el contenedor es sin estado y
por eso no se declara ningún volumen.

## Condiciones de escalado (Bugfix y Refactor)

| Condición | ¿Se cumple? |
|-----------|-------------|
| Modifica contratos de API públicos | No — no se añade ni cambia ninguna operación; el contrato está publicado |
| Cambia el modelo de datos | No — sin persistencia |
| Afecta a seguridad | Sí — usuario no root, raíz de solo lectura, capacidades, versiones de imagen y secretos |
| Afecta a más de un módulo o altera sus límites | Sí — introduce la capa de operación (imagen y Compose) sobre el backend existente |
| Requiere una decisión que merezca un ADR | Sí — ADR-002 (orden de Harness) y ADR-004 (imagen runtime endurecida y criterio OSV) |

Conclusión: modo Completo (ya exigido por el Loop Feature; las condiciones lo confirmarían si el Loop
fuera Bugfix o Refactor).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|----|----------|----------|----------|
| RSK-001 | Sin Docker en el entorno de agentes, CA1 (estado `healthy`) y CA5 (métricas) no son verificables por los agentes | Alta | Evidencia E1 ejecutada por una persona en Windows con guion fijo y salida cruda registrada en DEPLOYMENT-002; si falta, Validation bloquea por criterio no verificado (nunca se estima) |
| RSK-002 | **Materializado en E0**: la imagen runtime fijada (`21.0.13_9-jre-alpine`, Alpine 3.24) arrastra 1 crítica y 14 altas con el tag fijado | Alta | Endurecimiento `apk upgrade --no-cache` en la etapa runtime + verificación E0-bis con criterio duro; fallback a `-jre-noble` con el parche JDK equivalente; si nada cumple, parada y retorno a Architecture. Security bloquea el Loop en SECURITY-002 si persiste |
| RSK-003 | Incompatibilidad de la JVM con musl (Alpine): DNS, locales o librerías nativas | Media | La aplicación es Spring Boot puro sin librerías nativas; E1 arranca y llama a `/api/v1/ping` y Actuator. Si falla por musl, se cambia a `<TAG_JRE>-jre-noble` (misma familia y mismo parche, sin cambiar la decisión), antes de Validation y Security |
| RSK-004 | `read_only: true` rompe el arranque por directorios temporales de Tomcat | Media | `tmpfs /tmp` escribible declarado; E1 comprueba escritura en `/tmp` y arranque completo. Si aun así falla, se retira `read_only` con justificación registrada en DEPLOYMENT-002 antes de Validation/Security |
| RSK-005 | El health check no detecta degradación real (por ejemplo, `wget` ausente en la imagen) | Media | Se usa el `wget` de busybox, presente en Alpine; E1 verifica el estado `healthy` y la respuesta de readiness. Alternativa documentada: `CMD-SHELL` con `nc -z` sobre el puerto |
| RSK-006 | `start_period` insuficiente en host lento provoca `unhealthy` falso | Baja | `start_period: 60s` frente a los 12,372 s de arranque medidos en DEPLOYMENT-001 («Rendimiento»); `retries: 5`; valor revisable con la evidencia de E1 |
| RSK-007 | Imagen o build más lentos de lo razonable por copiar contexto innecesario | Baja | `.dockerignore` y caché de BuildKit en `/root/.m2`; se mide en E1 y se registra el tamaño real |
| RSK-008 | Secretos introducidos en `.env.example`, Compose o el `Dockerfile` | Alta | Solo variables no sensibles con valores por defecto; `.env` en `.gitignore`; Security revisa `docker history`, `docker compose config` y el diff completo |
| RSK-009 | Ampliación de alcance encubierta (CI/CD, base de datos, Redis) | Media | Excluido explícitamente; Review comprueba que el diff solo contiene los artefactos listados |
| RSK-010 | El orden no estándar de Harness (ADR-002) no se aprueba y el Loop queda bloqueado | Media | ADR-002 se aprueba junto con el diseño; si se rechaza, se aplica el orden literal y DevOps Fase A pasa a ser un Development de operación, con el mismo resultado técnico |
| RSK-011 | Deriva de la imagen base con el tiempo (tags mutables) pese a fijar versión | Media | Doble fijación: tag completo de parche + digest `sha256` literal en el `Dockerfile`; el digest se registra en DEPLOYMENT-002 |
| RSK-012 | Diferencias Windows/Linux (CRLF) rompen el `Dockerfile` o el Compose al ejecutarse en Windows | Baja | `.gitattributes` con `eol=lf` para `Dockerfile` y `*.yml`; sin scripts con shebang; health check inline |
| RSK-013 | La evidencia E1 se ejecuta sobre un commit distinto del revisado | Media | E1 registra `git rev-parse HEAD`; Validation compara con el commit de la rama y bloquea si no coincide |
| RSK-014 | `docker compose up` depende de un `.env` ausente y falla en un entorno limpio | Baja | Todas las variables con `${VAR:-valor}`; E1 incluye `Test-Path .env` (debe dar `False`) antes del paso 3 |
| RSK-015 | El agente `devops` no tiene permiso de edición sobre `.gitignore` y `.gitattributes`; sin ellos `.env` podría versionarse o romperse por CRLF en Windows | Media | Parche de permisos del agente `devops` limitado a esos dos ficheros antes de la Fase A; si no se aplica, la Fase A no se inicia y el bloqueo se registra en el informe de DevOps |
| RSK-016 | `mem_limit: 512m` insuficiente para la JVM (heap al 75 %) o `pids_limit: 256` bajo para los hilos de Tomcat | Baja | Valores medidos en E1 (`HostConfig.Memory`, `PidsLimit` y límite real del cgroup); si el contenedor arranca con dificultad, se ajustan ambos valores antes de Validation/Security y se registra en DEPLOYMENT-002 |
| RSK-017 | `apk upgrade --no-cache` hace que la imagen dependa del estado del repositorio Alpine: dos builds del mismo commit pueden diferir | Media | Se fija el digest de la base y se registra el **Id y digest de la imagen final** en E1/DEPLOYMENT-002; se documenta en `docs/operations/despliegue.md` que la reproducibilidad es «por digest registrado», no bit a bit. La seguridad (cero críticas/altas) prevalece, conforme a la jerarquía de Governance |
| RSK-018 | El upgrade de paquetes Alpine rompe el JRE o retira `wget`/busybox y deja el health check inservible | Media | E0-bis y E1 comprueban arranque, `/api/v1/ping`, readiness y estado `healthy`; si falla, se fija la versión de los paquetes problemáticos con `apk add --no-cache <paquete>=<versión>` o se pasa al fallback `-jre-noble` antes de Validation/Security |
| RSK-019 | La evidencia E0/E1 se cita sin estar versionada, o declara un commit distinto del revisado | Media | La evidencia se commitea antes de invocar el Harness que la cita; cada fichero declara `Commit:` y Validation compara con `HEAD` de la rama |
| RSK-020 | El puerto de host por defecto `8082` también puede estar ocupado en otra máquina, o dos instancias del Compose compiten por él | Baja | `APP_HOST_PORT` sigue siendo variable de entorno: E1 comprueba la publicación real con `docker port` y, si `8082` está ocupado, se arranca con otro valor sin tocar el diseño (la aplicación y el health check usan el 8080 interno) |
| RSK-021 | El motor puede tratar `docker kill`/`kill`/`stop` como parada manual y no reiniciar, de modo que una prueba de recuperación mida lo contrario de lo que se quiere demostrar (VALIDATION-002, VAL-002) | Media | Se retira la prueba de reinicio del criterio de aceptación (iteración 6) y se documenta la semántica de `unless-stopped`; la política efectiva se verifica en E1 y la estrategia en DEPLOYMENT-002 |
| RSK-022 | El reinicio automático no se demuestra en ejecución: podría no funcionar y descubrirse en producción | Media | Riesgo **aceptado** por la persona responsable el 2026-12-13 (CA4 es documental). Mitigación: `restart: unless-stopped` verificada en la configuración efectiva; si se quiere evidencia real, una comprobación opcional (no bloqueante) consiste en reiniciar el motor de Docker y confirmar que el contenedor vuelve `running`/`healthy` sin intervención, registrándola en DEPLOYMENT-002 |
| RSK-023 | El tiempo de despliegue se mide con un método que no acredita el intervalo real (VAL-001, reabierto en VALIDATION-002 iteración 2): cifras por debajo de `healthcheck.interval` (10 s) son imposibles y dejan CA5 sin verificar | Alta | Paso 3 de E1 por reloj de pared con sondeo propio cada 500 ms hasta `healthy`, registro de `Created`/`StartedAt` y del log de sondas (iteraciones 7 y 8); Validation contrasta `StartedAt` y la última sonda del health log con el valor medido |
| RSK-024 | La semántica real del motor de health checks no coincide con el intervalo nominal: la cota teórica que fijé en la iteración 7 invalidaba evidencia correcta (7,098 / 7,319 / 7,862 s) | Media | Se retira la cota teórica (iteración 8) y el criterio pasa a coherencia interna con `Created`/`StartedAt`, `docker compose ps` y el log de sondas del propio contenedor |

## Plan de implementación

| # | Tarea | Interviene |
|---|-------|------------|
| 1 | **E0 (persona, Windows)** — tags completos exactos (`maven:3.9.16-eclipse-temurin-21` y `eclipse-temurin:21.0.13_9-jre-alpine`), digests y OSV de las bases; salida cruda en `docs/evidence/E0-HIST-002.md` | Persona (Windows) — **hecho 2026-12-11** |
| 2 | Aplicar el parche de permisos del agente `devops` sobre `.gitignore` y `.gitattributes` (prerrequisito de las tareas 6 y 7; el cambio de framework va en una rama `chore/*`, fuera de esta historia) | Persona / mantenedor del framework |
| 3 | Crear `backend/Dockerfile` multi-stage: digest de E0 en ambas bases, `apk upgrade --no-cache` en la etapa runtime, usuario `10001`, `-DskipTests` y `ENTRYPOINT` con `MaxRAMPercentage` | DevOps Fase A |
| 4 | Crear `backend/.dockerignore` (`target/`, `.mvn/`, `*.log`, IDE) | DevOps Fase A |
| 5 | Crear `docker-compose.yml` en la raíz (health check, `restart: unless-stopped`, `mem_limit`, `pids_limit`, publicación en `127.0.0.1:8082` vía `APP_BIND_ADDR`/`APP_HOST_PORT`, endurecimiento, rotación de logs, variables con valores por defecto) | DevOps Fase A |
| 6 | Crear `.env.example` (incluye `APP_BIND_ADDR`) y añadir `.env` a `.gitignore` | DevOps Fase A (requiere tarea 2) |
| 7 | Crear `.gitattributes` con EOL `LF` para `Dockerfile` y `*.yml` | DevOps Fase A (requiere tarea 2) |
| 8 | Crear la Pull Request de `feature/HIST-002-deployment` vinculada a HIST-002 (no hay Development; la PR se abre al cerrar DevOps Fase A). **Hecho:** PR #2 | DevOps Fase A |
| 9 | **E0-bis (persona, Windows)** — `docker build --target runtime` y `osv-scanner scan image` sobre la imagen runtime endurecida; criterio duro (cero críticas y cero altas); amplía `docs/evidence/E0-HIST-002.md`. Bloqueante de la tarea 10 | Persona (Windows) |
| 10 | **E1 (persona, Windows)** — build sin caché cronometrado una sola vez, `Test-Path .env` = False, tiempo de despliegue por **reloj de pared hasta el primer `healthy` observado** con log de sondas y coherencia con `Created`/`StartedAt` (iteraciones 7-8), ping, readiness, puerto en `127.0.0.1:8082`, `id`, `/tmp`, raíz de solo lectura, `mem_limit`/`pids_limit`, política de reinicio efectiva (comprobación **documental**, sin prueba de reinicio), `docker compose config`, `docker history`, Id/tamaño/digest de la imagen final y OSV de la imagen final; salida cruda en `docs/evidence/E1-HIST-002.md` con `git rev-parse HEAD` | Persona (Windows) |
| 11 | Ejecutar `mvn verify` en `backend/` para confirmar que no hay regresión (código sin cambios) y verificar CA1–CA5 con E1; emitir VALIDATION-002 | Validation |
| 12 | Revisar secretos, endurecimiento, límites de recursos, digests y resultados OSV (runtime endurecida y final con criterio duro; build informativo); emitir SECURITY-002 | Security |
| 13 | Redactar `docs/operations/despliegue.md` (build, arranque, variables incluida `APP_BIND_ADDR`, health check, recuperación, reproducibilidad por digest, métricas y límites conocidos) y sincronizar DESIGN/ADR sin alterar decisiones aprobadas | Documentation |
| 14 | Verificar reproducibilidad, recuperación, observabilidad y métricas de E1; emitir DEPLOYMENT-002 citando la evidencia cruda | DevOps Fase B |
| 15 | Review integral (coherencia diseño/código/artefactos, trazabilidad, ausencia de ampliación de alcance) y decisión final de la persona responsable | Review |

Dependencias del plan: la tarea 1 está cerrada y sus digests alimentan la 3; la 2 bloquea la 6 y la 7; la 9
requiere la 3 y bloquea la 10; la 10 requiere 3–8; la 11 requiere 10; la 12 requiere 11; la 14 requiere 11
y 12; la 15 requiere 14. La evidencia (E0, E0-bis, E1) se versiona en la rama de la historia antes de
invocar el Harness que la cita (reglas 11-12 de `AGENTS.md`).

## Harness aplicables

| Harness | Aplica | Motivo si se omite |
|---------|--------|--------------------|
| Development Backend | No | HIST-002 no cambia código de aplicación; el backend está cerrado en `master` |
| Development Frontend | No | Sin cambios en `frontend/` |
| Validation | Sí | Obligatorio; verifica CA1–CA5 con E1 y confirma ausencia de regresión con `mvn verify` |
| Security | Sí | Obligatorio; secretos, endurecimiento del contenedor, versiones fijadas y OSV |
| Documentation | Sí | Obligatorio en Feature: guía de despliegue y sincronización de DESIGN/ADR |
| DevOps | Sí (dos fases) | Obligatorio en Feature y autor del cambio; ver ADR-002 para el orden |
| Review | Sí | Decisión final por una persona distinta de quien generó el cambio |

## Trazabilidad de criterios de aceptación

| CA | Criterio de HIST-002 | Elemento del diseño que lo satisface | Evidencia |
|---|---|---|---|
| 1 | `docker compose build` y `docker compose up` dejan el backend `healthy` | Dockerfile + Compose con health check de readiness | E1 pasos 1, 3 y 4; VALIDATION-002 |
| 2 | Ningún secreto en imágenes, Compose ni scripts | Sin secretos por diseño; `.env` fuera de Git; solo variables no sensibles | E1 paso 8; SECURITY-002 |
| 3 | Versiones de imagen fijadas (sin `latest`) | Tag completo exacto + digest en las dos bases; `APP_IMAGE_TAG` para la imagen de aplicación | `Dockerfile`, `docker-compose.yml`; SECURITY-002 |
| 4 | Estrategia de recuperación documentada | `restart: unless-stopped`, sin volúmenes, reversión por etiqueta, pérdida de logs acotada | Sección «Estrategia de recuperación»; política efectiva en E1 paso 6; DEPLOYMENT-002 (documental, RSK-022) |
| 5 | Tiempo de build, tiempo de despliegue y tamaño de imagen medidos | Guion E1 (paso 3 por reloj de pared, sondeo y log de sondas desde las iteraciones 7-8) y su registro | Tabla de métricas de DEPLOYMENT-002 |

## Control de iteraciones

| Iteración | Fecha | Disparador | Cambios principales | Resultado |
|---|---|---|---|---|
| 1 | 2026-12-11 | Diseño inicial para HIST-002 | Diseño en modo Completo, ADR-002 y ADR-003 | Rechazado por Luis Miguel — Product Owner (2026-12-11) |
| 2 | 2026-12-11 | Rechazo de la iteración 1 | Tags completos exactos y digest fijados por E0 (incluida comprobación de un Maven 3.9.x posterior a 3.9.9); guía en `docs/operations/despliegue.md`; parche de permisos del agente `devops` antes de Fase A; publicación en `127.0.0.1` vía `APP_BIND_ADDR`; `mem_limit` y `pids_limit`; guion E1 sin build duplicado y recuperación por `RestartCount`; criterio OSV duro solo en runtime y imagen final; cita de DEPLOYMENT-001 | Aprobado por Luis Miguel — Product Owner (2026-12-11) |
| 3 | 2026-12-11 | E0 ejecutado con `osv-scanner 2.7.1` y DevOps Fase A bloqueada: la imagen runtime fijada en la iteración 2 incumple el criterio duro (1 crítica y 14 altas, todas corregibles) | Endurecimiento de la etapa runtime con `apk upgrade --no-cache`; criterio duro sobre la imagen final y E0-bis sobre la imagen runtime endurecida; ADR-004 sustituye a ADR-003; evidencia en `docs/evidence/E0/E1-HIST-002.md` según las reglas 11-12; plan reordenado (E0-bis como puerta de E1 y de Validation); RSK-002 materializado y RSK-017 a RSK-019 añadidos | Aprobado por Luis Miguel — Product Owner (2026-12-11) |
| 4 | 2026-12-11 | El puerto 8080 está ocupado en la máquina del operador | Puerto de host por defecto `8082` (`127.0.0.1:8082:8080`); el puerto del contenedor sigue en 8080 y no se toca `SERVER_PORT`, `EXPOSE` ni el health check; actualización de `APP_HOST_PORT`, `.env.example`, URLs de E1 y RSK-020 | Aprobado por Luis Miguel — Product Owner (2026-12-11) |
| 5 | 2026-12-13 | VALIDATION-002 rechaza por VAL-002: `docker kill` es una parada manual y con `unless-stopped` no reinicia | Verificación de recuperación por caída real de PID 1 (`kill -9 1` desde dentro), comprobación negativa de parada manual, RSK-021 y actualización del guion E1; sin cambios de artefactos | Aprobado por Luis Miguel — Product Owner (2026-12-13) |
| 6 | 2026-12-13 | La prueba de PID 1 de la iteración 5 no es viable (`RestartCount` sigue en 0: PID 1 protegido, no root y `cap_drop: ALL`) | CA4 pasa a **documental**: E1 registra la política de reinicio efectiva y no se exige demostrar el reinicio; se documenta la semántica de `unless-stopped` y se añade RSK-022 (riesgo aceptado); se ajustan guion E1, plan y trazabilidad | Aprobado por Luis Miguel — Product Owner (2026-12-13) |
| 7 | 2026-12-13 | VALIDATION-002 iteración 2 rechaza por VAL-001: el tiempo de despliegue (7,319 s) es imposible con `healthcheck.interval: 10s`; dos ejecuciones dan valores casi idénticos | Paso 3 de E1 medido por reloj de pared con sondeo propio hasta el primer `healthy`, registro de `Created`/`StartedAt` y cota inferior documentada (≈10 s); RSK-023 (Alta); trazabilidad de CA5 y plan actualizados; sin cambios de artefactos | Aprobado por Luis Miguel — Product Owner (2026-12-13) |
| 8 | 2026-12-13 | DevOps Fase B bloqueado; la E1 nueva (7,862 s) vuelve a quedar por debajo de la cota de 10 s que fijé en la iteración 7, y tres ejecuciones dan la misma magnitud | Se retira la cota teórica (no es una garantía del motor) y el criterio pasa a **coherencia interna**: `Created`/`StartedAt`, log de sondas del health check y `Up X seconds (healthy)` del paso 4; E1 incorpora ese volcado; RSK-024; sin cambios de artefactos | Aprobado por Luis Miguel — Product Owner (2026-12-13) |

## Aprobación

| Responsable | Fecha | Resultado |
|-------------|--------|------------|
| Luis Miguel — Product Owner | 2026-12-11 | Rechazado (iteración 1) |
| Luis Miguel — Product Owner | 2026-12-11 | Aprobado (iteración 2) |
| Luis Miguel — Product Owner | 2026-12-11 | Aprobado (iteración 3): ADR-004 sustituye a ADR-003 y E0-bis es puerta de E1 |
| Luis Miguel — Product Owner | 2026-12-11 | Aprobado (iteración 4): puerto de host por defecto 8082, contenedor en 8080 |
| Luis Miguel — Product Owner | 2026-12-13 | Aprobado (iteración 5): recuperación verificada por caída real de PID 1 |
| Luis Miguel — Product Owner | 2026-12-13 | Aprobado (iteración 6): CA4 documental; se retira la prueba de reinicio de la iteración 5 |
| Luis Miguel — Product Owner | 2026-12-13 | Aprobado (iteración 7): paso 3 de E1 por reloj de pared con sondeo propio (fila añadida por Documentation en la sincronización de 2026-12-13; la aprobación ya constaba en «Control de iteraciones», ver VAL-012) |
| Luis Miguel — Product Owner | 2026-12-13 | Aprobado (iteración 8): criterio de coherencia interna; se retira la cota teórica de 10 s |

> **Iteración 8 aprobada el 2026-12-13.** El criterio de validez del tiempo de despliegue queda fijado por
> coherencia interna con `Created`/`StartedAt`, el log de sondas y el paso 4 de E1; cualquier cambio
> posterior exige Re-validación conforme a `governance.md`. Las aprobaciones anteriores siguen vigentes para
> sus decisiones (imagen endurecida, puerto 8082, CA4 documental, medición por reloj de pared).

## Sincronización de Documentation (2026-12-13 y 2026-12-14)

Documentation ha sincronizado este diseño con lo implementado **sin alterar ninguna decisión aprobada**
(Re-validación de `governance.md`): no se abre iteración nueva porque no cambia ninguna decisión.

### Iteración 1 — 2026-12-13 (commit `9357f6e`)

| Comprobación | Resultado |
|---|---|
| Artefactos frente al diseño | `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`, `.gitattributes` y `.gitignore` coinciden con la sección «Solución propuesta»: bases y digests de E0, `apk upgrade --no-cache` en runtime, usuario `10001`, `-DskipTests`, publicación `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080`, health check de readiness (`interval 10s`, `timeout 3s`, `retries 5`, `start_period 60s`), `restart: unless-stopped`, `mem_limit 512m`, `pids_limit 256`, `read_only` + `tmpfs /tmp`, `cap_drop: ALL`, `no-new-privileges` y rotación de logs `10m × 3` |
| Desviación menor registrada | `.gitattributes` cubre además `*.dockerignore`, `*.yaml` y `.env.example`, más amplio que el mínimo «`Dockerfile` y `*.yml`» del diseño. No cambia decisiones ni comportamiento |
| API / OpenAPI | Sin cambios, como preveía el diseño. `docs/api/openapi.json` se contrastó con `/v3/api-docs` generado por el backend en ejecución: idéntico salvo la URL de `servers`, con título `app-house API`, versión `v1` y operaciones `/api/v1/ping` y `/error` |
| Guía de operación | Creada en `docs/operations/despliegue.md` (tarea 13 del plan), con build, arranque, variables, health check, recuperación documental, reproducibilidad por digest, métricas de E1 y límites conocidos. Resuelve VAL-008 |
| Hallazgo documental | Añadida la fila de la iteración 7 en la tabla «Aprobación», que faltaba (VAL-012) |
| Diagramas | No existen diagramas en el repositorio (sin `.puml`, `.mmd`, `.drawio` ni bloques Mermaid), por lo que no hay ninguno que actualizar; la topología de despliegue se describe en texto en la guía |

### Iteración 2 — 2026-12-14 (verificación de cierre documental)

Re-ejecución de Documentation sobre `9357f6e` con el árbol de trabajo limpio (`git status --porcelain`
vacío) y sin cambios posteriores a la iteración 1. No cambia ninguna decisión aprobada ni se abre
iteración de diseño.

| Comprobación | Resultado |
|---|---|
| Hallazgos de la iteración anterior que me corresponden | **VAL-008 (Baja)**: cerrado de hecho — `docs/operations/despliegue.md` existe, está versionado en `9357f6e` y cubre build, variables (`APP_BIND_ADDR`, `APP_HOST_PORT`), health check, recuperación documental, reproducibilidad por digest y límites conocidos. **VAL-012 (Baja)**: cerrado de hecho — la tabla «Aprobación» incluye la fila de la iteración 7. VALIDATION-002 no se ha actualizado (el informe no es editable por este Harness); el estado queda registrado aquí para Review |
| Trazabilidad y alcance | `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend` vacío; `git diff dca4bdd..HEAD` solo toca `DESIGN-002.md` y `E1-HIST-002.md`, por lo que la evidencia E1 sigue siendo aplicable a los artefactos evaluados |
| Fidelidad de la guía | Corregidas dos imprecisiones sin efecto en decisiones: §1 no citaba `.gitignore` (único fichero existente modificado, añade `.env`) y §6 daba `GET /actuator/health` como `{"status":"UP"}` cuando el cuerpo real es `{"groups":["liveness","readiness"],"status":"UP"}` (probes habilitadas). Se advierte además que el bloque `servers` del contrato lo genera springdoc y depende del entorno |
| Verificación propia de API | Backend arrancado con el jar (`app-house-backend-0.1.0-SNAPSHOT.jar`) el 2026-12-14: perfil `local` → `GET /v3/api-docs` `200` con `info.title = app-house API` y `info.version = v1`, idéntico a `docs/api/openapi.json` salvo `servers`; perfil por defecto → `/v3/api-docs` y `/swagger-ui/index.html` `404`; `/api/v1/ping` `{"status":"ok"}`, `/actuator/health/readiness` `{"status":"UP"}`, `/actuator/health` `{"groups":["liveness","readiness"],"status":"UP"}`, `/actuator/info` `{}`. El título y la versión coinciden con el diseño: no hay hallazgo que devolver a Development |
| ADR | ADR-002 y ADR-004 siguen coherentes con lo implementado y con lo verificado (E0-bis y E1 `No issues found`, revisado en SECURITY-002). Se añade a ADR-004 una nota de estado de verificación, sin alterar la decisión |
| README | No existe `README.md` en la raíz del repositorio (`README-fase2.md` es la guía del framework, no del proyecto) y el diseño excluye explícitamente `backend/README.md` como manual de despliegue. La Política de Documentación de `governance.md` exige README «cuando aplique»: en HIST-002 la operación se documenta en `docs/operations/despliegue.md`, decisión aprobada. Se recomienda un README de proyecto en un elemento de origen propio (no se crea aquí para no ampliar el alcance aprobado) |
| Diagramas | Sigue sin haber diagramas en el repositorio (0 ficheros `.puml`, `.mmd`, `.drawio`; 0 bloques `mermaid`), por lo que no hay ninguno que actualizar |

### Convalidación de adenda (2026-12-14)

Cambios posteriores a la aprobación: `DESIGN-002` (esta sección de sincronización, 37 líneas aditivas y la
fila de la iteración 7 en «Aprobación», que reproduce una aprobación ya registrada en «Control de
iteraciones») y `ADR-004` (subsección «Estado de verificación», informativa).

Evaluación de Architecture: **ningún cambio sustantivo**. No se modifican decisiones, criterios de
aceptación, plan, riesgos ni criterios de verificación; todo lo añadido cita evidencia ya aportada
(E0/E0-bis/E1) o resultados ya aprobados (VALIDATION-002 iteración 3, SECURITY-002 iteración 1). La
aplicabilidad de E1 se mantiene: `git diff --stat <commit E1>..HEAD -- backend/Dockerfile
backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` sigue vacío, porque estos
ficheros son de `docs/`.

| Responsable | Fecha | Resultado |
|---|---|---|
| Luis Miguel — Product Owner | 2026-12-14 | **Convalidada** la adenda: se declara no sustantiva y **no se reabre** ninguna decisión aprobada. Cualquier cambio posterior de decisión sí exige Re-validación conforme a `governance.md` |

No se abre iteración 9: la convalidación no altera el contenido aprobado, solo ratifica que las adendas son
informativas.

Pendiente fuera de Documentation: DEPLOYMENT-002 (DevOps Fase B), la publicación de la rama y la PR
(VAL-003), la limpieza del cambio de `AGENTS.md` en una rama `chore/*` (VAL-010) y la integridad del
volcado del log de sondas de E1 (VAL-011). **Estado al 2026-12-14:** DEPLOYMENT-002 emitido (`a65451c`),
PR #2 abierta y `AGENTS.md` fuera de la rama (`a25a3b6`, rama `chore/HIST-002-agents-md`): VAL-003, DEP-002
y VAL-010 cerrados. Sigue abierto VAL-011/DEP-008 (integridad del volcado de sondas).

### Sincronización de REV-002 (2026-12-14)

Atiende el hallazgo **REV-002** de REVIEW-002 (Baja): los artefactos no referenciaban la PR existente.
Cambios, todos **no sustantivos** (no tocan decisiones, plan, riesgos ni criterios de verificación):

| Fichero | Cambio |
|---|---|
| `DESIGN-002` | Metadato «Pull Request» → PR #2; `feature/hist-002-deployment` → `feature/HIST-002-deployment`; tarea 8 marcada como hecha; nota de gobernanza del `AGENTS.md` marcada como resuelta (VAL-010); estado de los pendientes de Documentation actualizado (DEPLOYMENT-002, PR y VAL-010 cerrados) |
| `ADR-002`, `ADR-003`, `ADR-004` | Metadato «Pull Request: Pendiente» → PR #2. Ninguna decisión cambia |

No se reabre ninguna aprobación: la aplicabilidad de E1 se mantiene (`git diff --stat <commit E1>..HEAD --
backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` sigue
vacío) y no se toca ningún artefacto de despliegue ni de código.

| Responsable | Fecha | Resultado |
|---|---|---|
| Luis Miguel — Product Owner | 2026-12-14 | **Convalidada** la sincronización de REV-002: cambio no sustantivo, no reabre ninguna decisión aprobada |
