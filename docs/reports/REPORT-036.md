# REPORT-036

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-036 (validación lineal de email y build reproducible del backend) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | Pendiente de verify y review |
| **Verificado (ver Gates)** | Pendiente de verify y review |
| **Debes mirar tú** | Pendiente de review |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-036.md` · Loop: Feature (Completo) · DESIGN: `docs/design/DESIGN-036.md` · ADR: `docs/adr/ADR-029.md` · PR: #30 / rama `feature/HIST-036-email-linear-reproducible-build` · Commit verificado: pendiente de verify · Iteraciones: dev 2, devops 2, verify 0, review 0

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅/❌/n.a. | comando | sha |
| 2 | Pruebas (ejecutadas / fallidas) | | | |
| 3 | Cobertura nuevo-modificado (global: informativa) | | | |
| 4 | Duplicación | | | |
| 5 | Criterios de aceptación | | | |
| 6 | Secretos | | | |
| 7 | Vulnerabilidades críticas | | | |
| 8 | Seguridad de código | | | |
| 9 | Regresión (Bugfix) | | | |
| 10 | Tests intactos (Refactor) | | | |
| 11 | Documentación | | | |
| 12 | Operación | ✅ | Ver sección Operación (evidencia en `dind`; medidas sobre árbol de trabajo con `backend/Dockerfile`, `docker-compose.yml` y `docs/operations/despliegue.md`) | árbol de trabajo |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

Ninguno por parte de operación (ver sección Operación).

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna.

## Trazabilidad y PR

Origen `docs/backlog/HIST-036.md` → `docs/design/DESIGN-036.md` → `docs/adr/ADR-029.md` → `backend/src/main/java/com/apphouse/users/domain/model/User.java`, `backend/src/test/java/com/apphouse/users/domain/model/UserTest.java`, `backend/pom.xml`, `backend/Dockerfile`, `docker-compose.yml` → `docs/operations/despliegue.md` y este REPORT. PR: #30.

## Operación (solo si aplica)

Gate 12 **cumplido** con mediciones en `dind` (`DOCKER_HOST=tcp://dind:2375`). Todas las cifras proceden de la salida de los comandos indicados.

### Versiones fijadas y digests sin cambios

- `backend/Dockerfile:9` fija `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` (tag exacto + digest; nunca `latest`).
- `backend/Dockerfile:28` fija `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474`.
- `docker-compose.yml:133` fija `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94`.
- `docker manifest inspect` de las tres referencias resuelve sin cambios:
  - `maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…` → manifiesto amd64 `sha256:80034909d9a9f0b89d3d2c583f07f3b7650309bc4e6b886ad5b860b9e1bfa439`.
  - `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…` → manifiesto amd64 `sha256:b6ea71e690a72ba240b3d1b5c477410014862f9ea2cc73ab40e41ff21b03ba1c`.
  - `postgres:17.6-alpine@sha256:ef257d85…` → manifiesto amd64 `sha256:747d5ed1fdeeb124b880fbe3d7c6557d2c4064ae41d6b6297d417882effce4be`.
- No hay cambios de versiones de dependencias ni de imágenes base en el diff de HIST-036; según DESIGN-036 no se repite la consulta OSV en `devops` (gate 7 corresponde a verify).

### Build reproducible (CA3)

Builder usado: `docker buildx create --name hist036-builder --driver docker-container` (`Driver: docker-container`, BuildKit `v0.35.2`); comando documentado en `docs/operations/despliegue.md` §6.1:

```bash
docker buildx build --builder hist036-builder --no-cache \
  --build-arg SOURCE_DATE_EPOCH=1798502400 \
  --output type=docker,rewrite-timestamp=true \
  -t app-house-backend:0.1.0 ./backend
```

Dos builds consecutivos (`--no-cache`) con el árbol de trabajo actual:

| Medida | Build 1 (`hist036-r1`) | Build 2 (`hist036-r2`) |
|---|---|---|
| Imagen `Id` (`docker image inspect --format '{{.Id}}'`) | `sha256:d13c0786e9389f628fd235781e25c289c9b9523cade2fe1e4870add7feef554e` | `sha256:d13c0786e9389f628fd235781e25c289c9b9523cade2fe1e4870add7feef554e` |
| Tamaño (`docker image inspect --format '{{.Size}}'`) | `290135382` bytes | `290135382` bytes |
| `RootFS.Layers` | 8 capas (`75f1d965…` … `87f8c541…`) idénticas en ambos builds | idénticas |
| `sha256` del jar (`docker run --rm --entrypoint sha256sum <img> /app/app.jar`) | `a872653390c7a02c483b8259496975ff8704dc6dd180c306c067b47ea321484c` | `a872653390c7a02c483b8259496975ff8704dc6dd180c306c067b47ea321484c` |
| Tiempo de build (`time docker buildx build …`) | `2m12.715s` | `2m7.220s` |
| `Created` de la imagen | `2026-12-29T00:00:00Z` | `2026-12-29T00:00:00Z` |

Hallazgo operativo registrado en la guía: con el driver `docker` por defecto, `docker build --output type=docker,rewrite-timestamp=true` acepta la opción pero no normaliza timestamps de capas; con el builder `--driver docker-container` sí (mtime `2026-12-29 00:00` y whiteouts `1970-01-01`), y es el comando documentado en `docs/operations/despliegue.md` §6.1.

Límite conocido (RSK-237, documentado en `docs/operations/despliegue.md` §6.1 y `backend/README.md`): `apk upgrade --no-cache` toma el repositorio Alpine vigente; la reproducibilidad bit a bit aplica a builds consecutivos con el mismo estado de repositorio. El digest registrado sigue siendo referencia de despliegue (ADR-004/ADR-029).

### Despliegue, salud y recuperación

Comando: `docker compose -p hist036 --env-file /tmp/HIST-036/compose-vars.txt up -d --wait` con variables sintéticas (sin secretos reales): `APP_IMAGE_TAG=hist036`, `APP_FRONTEND_IMAGE_TAG=hist035`, `APP_HOST_PORT=18036`, `APP_BIND_ADDR=0.0.0.0`.

- `time docker compose … up -d --wait`: `real 0m27.385s`; los tres servicios terminan `healthy` (`docker compose -p hist036 … ps`: `postgres` healthy, `backend` healthy, `nginx` healthy; `postgres` 17.6, `backend` `app-house-backend:hist036`, `nginx` `app-house-frontend:hist035`).
- Estado de salud de `backend` (`docker compose … exec -T backend wget -S -O - http://127.0.0.1:8080/actuator/health/readiness`): `HTTP/1.1 200`, body `{"status":"UP"}`. Nota: `GET http://dind:18036/actuator/health/readiness` devuelve `200` pero es el fallback SPA de Nginx (`Content-Type: text/html`, 24706 bytes); Nginx no reenvía `/actuator/` (solo `/api/`, `/oauth2/`, `/login/oauth2/`, `/logout`), por eso la readiness real se mide dentro del contenedor `backend`. El arranque del backend en logs informa `Started Application in 10.24 seconds`.
- Reinicio y recuperación (`docker compose -p hist036 … restart backend`, luego sondeo de readiness y health): `restart=1s`, `readiness 200=12s`, `healthy=17s`; los tres servicios vuelven a `healthy`.
- Endurecimiento (`docker inspect hist036-backend-1`): `User=10001:10001`, `ReadonlyRootfs=true`, `CapDrop=["ALL"]`, `SecurityOpt=["no-new-privileges:true"]`, `Restart=unless-stopped`, `Health=healthy`; `docker run --rm --entrypoint id app-house-backend:hist036-r1` → `uid=10001(app) gid=10001(app)`. `nginx`: `User=101:101`, `ReadonlyRootfs=true`, `CapDrop=["ALL"]`, `healthy`. `postgres`: `healthy`, `Restart=unless-stopped`.
- Arranque fallido con configuración inválida (una llamada): `timeout 60 docker compose -p hist036 … run --rm --no-deps -e LOGGING_LEVEL_ROOT=ERROR -e SPRING_MAIN_BANNER_MODE=off -e APP_FRONTEND_URL=not-a-url backend` termina con código `1` y mensaje `app.auth.frontend-url (APP_FRONTEND_URL) must be an absolute http/https URL with host, without credentials, query or fragment`.
- Logs (`docker compose -p hist036 … logs --tail 40 backend|nginx|postgres`): sin secretos ni datos sensibles; solo migraciones Flyway, arranque Tomcat/Hibernate, verificación de catálogo, bootstrap de admin y peticiones a `/actuator/health/readiness`.
- Secretos: `docker image inspect app-house-backend:hist036-r1 --format '{{json .Config.Env}}'` solo muestra `PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`; `backend/.dockerignore:13-14` excluye `.env` y `*.env`; `python3 scripts/secret-scan.py` sobre todo el repo reporta 1 falso positivo preexistente en `backend/src/test/java/com/apphouse/mailbox/infrastructure/config/MailboxSettingsTest.java:84` (literal de test `"http://user:pass@example.com/cb"` de URL inválida), ajeno a HIST-036; el escaneo de líneas añadidas vs `origin/master` da 0 secretos confirmados y 0 ficheros de entorno versionados.
- Limpieza: `docker compose -p hist036 --env-file /tmp/HIST-036/compose-vars.txt down` (sin `-v`), `docker rm` de contenedores temporales `hist036-r1`/`hist036-r2`, `docker rmi` de `app-house-backend:hist036`, `hist036-r1`, `hist036-r2` y `hist036-probe:*`, y `docker buildx rm hist036-builder`; sin `prune` ni volúmenes ajenos.

## Detalle de verificación (solo valores medidos)

Se completa en `verify`.

## Historial

- it.1 (2026-12-29): intento de `devops` incompleto; árbol de trabajo con `backend/Dockerfile` y `docker-compose.yml` sin commit.
- it.2 (2026-12-29): `devops` completa medición y documentación de operación (gate 12 ✅).
