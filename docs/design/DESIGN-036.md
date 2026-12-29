# DESIGN-036

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Sustituir la regex de email de `User` por una validación lineal equivalente (sin backtracking superlineal) y hacer reproducible bit a bit la imagen backend con `project.build.outputTimestamp`, `SOURCE_DATE_EPOCH` y normalización de timestamps, con medición en `dind`. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta se construye y verifica hasta G2 sin más paradas. |
| **Qué cambia** | `User`/`UserTest` (validación y pruebas), `backend/pom.xml` (`outputTimestamp`), `backend/Dockerfile` y `docker-compose.yml` (epoch de build y timestamps, lo edita `devops`), `backend/README.md` y `docs/operations/despliegue.md`. Sin cambios de API, contrato, modelo de datos ni autenticación. |
| **Riesgos que aceptas** | RSK-237 (Media): la reproducibilidad bit a bit depende de que el repositorio Alpine no cambie entre builds por `apk upgrade` · RSK-238 (Media): soporte de `rewrite-timestamp` en el `docker build` de `dind` · RSK-239 (Baja): equivalencia de casos límite de email. |
| **Te señalo** | **ADR-029** (reproducibilidad bit a bit; revisa el punto 4 de ADR-004). Comportamiento de Maven `project.build.outputTimestamp` y de BuildKit `SOURCE_DATE_EPOCH`/`rewrite-timestamp` consultado con Context7. Sin cambios de versiones de dependencias ni de imágenes: no se requiere nueva consulta OSV. Completo: - API pública: No - Modelo de datos: No - Seguridad: Sí (endurece validación de entrada; sin cambio de contrato) - Más de un módulo: No - Merece ADR: Sí (`ADR-029`). Orden estándar sin desviaciones: `dev → devops → verify → review → G2`. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | **Aprobado** · Responsable: la persona que responde a G1 (rol: persona responsable de la aprobación) · 2026-12-29 |

## Metadatos

Origen: `docs/backlog/HIST-036.md` (el título interno del fichero dice `HIST-031`; se usa el ID `HIST-036` del nombre del fichero y de la petición) · Loop: Feature (`/feature HIST-036`) · Modo: Completo · Rama: `feature/HIST-036-email-linear-reproducible-build` · PR: se abrirá tras el primer commit de `dev` · ADR: `docs/adr/ADR-029.md` · Fecha: 2026-12-29

## Alcance

Incluido: validación lineal equivalente del email en `User` sin expresión regular con backtracking superlineal, manteniendo la normalización y los tests de `UserTest`; fijar `project.build.outputTimestamp` en `backend/pom.xml` y el epoch `SOURCE_DATE_EPOCH=1798502400` (`2026-12-29T00:00:00Z`) en el build de la imagen backend, con normalización de timestamps para que dos builds consecutivos `docker build --no-cache` produzcan el mismo `image ID` y el mismo `sha256` de imagen y jar de contenido idéntico; pruebas, medición en `dind`, documentación y actualización de `docs/operations/despliegue.md`.

Excluido: cambios funcionales en autenticación o en el contrato de la API, otros hallazgos de HIST-010 (`SEC-001`/`EXC-001` ya aceptados en G2), nuevas Historias de producto, frontend, cambios de versiones/digests de dependencias o imágenes, cambios en el modelo de datos y cambio del criterio de endurecimiento de Alpine de ADR-004.

## Situación actual · Análisis

Definition of Ready comprobada: origen `docs/backlog/HIST-036.md` (deuda técnica registrada), alcance claro, seis criterios de aceptación, prioridad Media y dependencias `HIST-009`/`HIST-010` ya completadas (`DESIGN-010`/`REPORT-010`). Árbol de trabajo: solo `utils/` sin seguimiento, ajeno a esta historia; no se incluirá.

Estado actual relevante (solo lectura):

- **Email (`VAL-001`, Media heredada):** `backend/src/main/java/com/apphouse/users/domain/model/User.java:25-26` declara `Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")`; `normalizeEmail` (`:270-278`) hace `trim`, pasa a minúsculas con `Locale.ROOT`, rechaza nulo/blanco con `InvalidEmailException("Email is required")` y valida con la regex lanzando `InvalidEmailException("Email format is not valid")`. Es alcanzable desde `GoogleAuthenticationService.java:78`, `AuthMeService.java:28-37`, `ApprovedUserFilter.java:86` e `InitialAdminService.java:66`. SonarQube mantiene `java:S8786` (MAJOR) en `User.java:25` y es el `VAL-001` de `REPORT-010.md:46`.
- **Reproducibilidad (`DEP-002`, Baja):** `backend/pom.xml` no fija `project.build.outputTimestamp`. `backend/Dockerfile:19-20` empaqueta con Maven y `:39` copia el jar; la etapa runtime ejecuta `apk upgrade --no-cache` (`:29-34`). En `REPORT-010.md:45` dos builds `--no-cache` dieron el mismo tamaño y 394/394 entradas del jar con contenido idéntico, pero distinto `image ID` y distinto `sha256` del jar por timestamps de ZIP/OCI. `ADR-004` fijaba reproducibilidad «por digest registrado» por el coste de `apk upgrade`; HIST-036 pide reproducibilidad bit a bit y ADR-029 precisa ese punto sin cambiar el endurecimiento.
- **Pruebas y documentos:** `UserTest` cubre normalización, límite `a@b.co`, nulo/blanco y formatos inválidos; no hay tests específicos de `@` múltiple ni de espacios ASCII internos. `backend/README.md` y `docs/operations/despliegue.md` describen build y despliegue pero no un comando de build reproducible con epoch fijo.

**Modo y escalado (condiciones evaluadas):** Loop Feature ⇒ Modo Completo. API pública: **No** (sin endpoints ni DTOs nuevos). Modelo de datos: **No** (sin migraciones ni entidades). Seguridad: **Sí** (la validación de entrada deja de depender de una regex con rendimiento superlineal; no cambia autenticación ni secretos). Más de un módulo: **No** (solo cambia el dominio `users`; `auth` y los consumidores no se tocan). Merece ADR: **Sí** → `ADR-029` (reproducibilidad bit a bit y relación con ADR-004).

## Solución (Completo)

1. **Validación lineal de email en `User` (comportamiento equivalente a la regex actual).**
   - Retirar `java.util.regex.Pattern` y `EMAIL_PATTERN`. `normalizeEmail` conserva `null`/`isBlank`, `trim().toLowerCase(Locale.ROOT)` y los mensajes de `InvalidEmailException`; sustituye solo el `matcher().matches()` por un método privado lineal `isValidEmail(String)`.
   - Conjunto aceptado equivalente al de `^[^@\s]+@[^@\s]+\.[^@\s]+$` en una pasada: exactamente un `@` que no sea el primer ni el último carácter; ningún carácter de espacio ASCII de regex (`' '`, `'\t'`, `'\n'`, `'\u000B'`, `'\f'`, `'\r'`) en ninguna posición; y en el dominio (tras el `@`) al menos un punto que no sea el primer ni el último carácter del dominio (es decir, con al menos un carácter antes y otro después). Esto acepta y rechaza exactamente los mismos casos que la regex: acepta puntos en el dominio como `a@b..c` o `a@.b.c` (y puntos en la parte local, p. ej. `a.b@c.co`) y rechaza `user@domain`, `user@domain.`, `user@.domain`, `a@@b.co` y `a@b@c.co`.
   - Complejidad O(n) con un recorrido de la cadena y `indexOf`/`lastIndexOf`; sin retroceso ni estructuras adicionales.
2. **Build Maven reproducible.**
   - En `backend/pom.xml`, añadir `<project.build.outputTimestamp>2026-12-29T00:00:00Z</project.build.outputTimestamp>` en `<properties>`. No se cambian versiones de Spring Boot, plugins, dependencias ni Java; los plugins gestionados por el parent usan el timestamp fijo para las entradas del jar.
   - El jar resultante tendrá entradas y metadatos ZIP deterministas; su `sha256` será idéntico entre builds consecutivos.
3. **Imagen backend reproducible bit a bit (lo implementa `devops`).**
   - Epoch fijo común `SOURCE_DATE_EPOCH=1798502400` (`2026-12-29T00:00:00Z`, coherente con `project.build.outputTimestamp`).
   - `backend/Dockerfile`: declarar `ARG SOURCE_DATE_EPOCH=1798502400` en las etapas que lo usen; tras `mvn package` fijar el `mtime` del jar en la etapa build antes del `COPY`; en la etapa runtime ejecutar el `apk upgrade`/alta de usuario/creación de `/app` y `/data/attachments` y normalizar los timestamps de esa capa al epoch; conservar intactos los digests de las bases, el endurecimiento de ADR-004, usuario `10001:10001`, `read_only`, `cap_drop` y health check de `docker-compose.yml`.
   - Usar el soporte de BuildKit para builds reproducibles: pasar `--build-arg SOURCE_DATE_EPOCH=1798502400` y, para el export local a la imagen Docker, `rewrite-timestamp=true` en el exportador (`--output type=docker,rewrite-timestamp=true` o la forma equivalente que acepte el `docker build`/`docker buildx` de `dind`, sin cambiar las imágenes base). Si el motor de `dind` no aceptara esa opción, la normalización explícita de mtimes en el `Dockerfile` es la alternativa obligatoria y `devops` debe reportar el comando exacto medido; si aun así los `image ID` difieren, devuelve `BLOQUEADO` a `architect` sin estimar.
   - `docker-compose.yml`: añadir en `build.args` del backend `SOURCE_DATE_EPOCH: "${SOURCE_DATE_EPOCH:-1798502400}"` para que `docker compose build` use el mismo epoch; sin nuevas variables de entorno de runtime ni secretos.
   - Comando reproducible documentado: dos ejecuciones consecutivas de `docker build --no-cache --build-arg SOURCE_DATE_EPOCH=1798502400 ... ./backend` (con el exportador indicado) deben producir el mismo `image ID`, el mismo `sha256` de imagen (y del tar exportado si se compara) y el mismo `sha256` del jar. Límite conocido: con `apk upgrade --no-cache`, si el repositorio Alpine cambia entre builds el contenido de paquetes puede cambiar; la garantía bit a bit de CA3 es para builds consecutivos con el mismo estado de repositorio y se documenta en `docs/operations/despliegue.md`.
4. **Documentación y pruebas.**
   - `backend/README.md`: sección de build reproducible con el epoch fijo, el comando y el límite de `apk upgrade`; sin cambios de contrato OpenAPI.
   - `docs/operations/despliegue.md`: actualizar comandos de construcción con el epoch y la reproducibilidad bit a bit, manteniendo el digest registrado como referencia.
   - `UserTest`: conservar todos los tests existentes sin cambios de aserciones y añadir casos límite de la validación lineal: `@` múltiple/posición inválida, espacios ASCII (`\t`, `\n`, `\u000B`, `\f`, `\r`), dominio sin punto, punto inicial/final, puntos consecutivos y una entrada larga (p. ej. 20 000 caracteres) que demuestre recorrido lineal determinista sin aserciones de tiempo.

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `backend/src/main/java/com/apphouse/users/domain/model/User.java` | Retirar `Pattern`; validación lineal equivalente en `normalizeEmail`; mismos mensajes de excepción. |
| `backend/src/test/java/com/apphouse/users/domain/model/UserTest.java` | Nuevos tests de casos límite y entrada larga; tests existentes intactos. |
| `backend/pom.xml` | Añadir propiedad `project.build.outputTimestamp=2026-12-29T00:00:00Z`; sin cambios de versiones. |
| `backend/Dockerfile` | `ARG SOURCE_DATE_EPOCH` y normalización de timestamps para build reproducible; mismas bases/digests y endurecimiento. |
| `docker-compose.yml` | `build.args.SOURCE_DATE_EPOCH` con default `1798502400`; sin cambios de runtime. |
| `backend/README.md`, `docs/operations/despliegue.md` | Documentar comando de build reproducible, epoch y límite de `apk upgrade`. |
| APIs / OpenAPI | Sin cambios: `normalizeEmail` mantiene comportamiento y errores; no hay endpoints nuevos. |
| Modelo de datos / migraciones | Sin cambios. |
| Consumidores (`auth`, `InitialAdminService`) | Sin cambios de código; se reejecutan sus pruebas existentes. |

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-237 | `apk upgrade --no-cache` depende del repositorio Alpine: builds separados en el tiempo pueden incorporar paquetes distintos y diferir en contenido. | Media | Fijar digests de base y epoch; CA3 mide dos builds consecutivos con el mismo estado de repositorio; documentar el límite y mantener el digest registrado. |
| RSK-238 | El `docker build` de `dind` no acepte `--output`/`rewrite-timestamp` o el export local no aplique los timestamps. | Media | Normalizar mtimes explícitamente en `Dockerfile` (jar y capa runtime) además de `SOURCE_DATE_EPOCH`; `devops` mide y reporta el comando exacto; si no hay reproducibilidad bit a bit, `BLOQUEADO` a `architect`. |
| RSK-239 | La nueva validación lineal no sea equivalente en algún caso límite y cambie el comportamiento de normalización/validación. | Baja | Implementar el conjunto aceptado exacto de la regex en una pasada y cubrir casos límite en `UserTest` manteniendo intactos los tests existentes y las pruebas de autenticación. |

## Plan y etapas

| # | Tarea | Backend/Frontend | TANDA |
|---|---|---|---|
| 1 | `dev`: sustituir la regex de email en `User` por validación lineal equivalente y ampliar `UserTest` (casos límite y entrada larga) sin modificar los tests existentes. | Backend | 1 |
| 2 | `dev`: fijar `project.build.outputTimestamp=2026-12-29T00:00:00Z` en `backend/pom.xml` (sin cambiar versiones de dependencias ni plugins). | Backend | 1 |
| 3 | `dev`: documentar en `backend/README.md` el epoch fijo `1798502400`, el comando de build reproducible y el límite de `apk upgrade`. | Backend/docs | 2 |
| 4 | `devops`: en `backend/Dockerfile` añadir `ARG SOURCE_DATE_EPOCH=1798502400`, normalizar mtimes del jar y de la capa runtime y habilitar el export reproducible con `rewrite-timestamp`; añadir `build.args.SOURCE_DATE_EPOCH` en `docker-compose.yml`; actualizar `docs/operations/despliegue.md`; medir en `dind` dos `docker build --no-cache` consecutivos con el epoch fijo (mismo `image ID`, `sha256` de imagen y jar idéntico), `docker compose up -d --wait` healthy, `/actuator/health/readiness` 200, versiones/digests sin cambios, tamaño y arranque, no root/`read_only` y 0 secretos. | Backend/Operación | — |
| 5 | `verify`: ejecutar gates aplicables (1-8, 11-13; 9-10 no aplican) y comprobar CA1-CA6 con evidencia. | Backend | — |
| 6 | `review`: auditar REPORT, trazabilidad y preparar la ficha G2. | — | — |

Etapas: dev ✔ · devops: Sí (Feature siempre; cambia `Dockerfile`, `docker-compose.yml` y documentación de operación) · verify ✔ · review ✔.

Si hay despliegue, qué mide `devops` (daemon `dind`): dos builds consecutivos `docker build --no-cache` del backend con `SOURCE_DATE_EPOCH=1798502400` y el export reproducible: mismo `image ID`, mismo `sha256` de imagen y mismo `sha256` del jar (contenido idéntico); `docker compose up -d --wait`: `backend`/`postgres`/`nginx` healthy, `GET /actuator/health/readiness` 200; etiquetas/digests de imágenes base y `postgres:17.6-alpine` sin cambios; tamaño de imagen y tiempo de arranque; usuario `10001:10001`, `read_only`, `cap_drop: ALL`; ausencia de secretos en código/config/imagen; y registro de cualquier limitación de reproducibilidad debida a `apk upgrade`.
