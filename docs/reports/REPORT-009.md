# REPORT-009

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-009 (modelo de datos de acceso y administrador inicial) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | **Aprobado con observaciones** — gates 1-8, 11 y 12 cumplidos con evidencia en `e08f26a`; sin hallazgos Crítico/Alto abiertos. Abiertos: `VAL-001` (Media, regex de email) y `DEP-001` (Baja, reproducibilidad bit a bit), ambos con acción planificada; procedimentales `REV-001`/`REV-002`/`REV-003` (Media) y `REV-004`/`REV-005` (Baja, informativos). **Condición para el merge:** abrir la PR y obtener la revisión técnica de una persona distinta del autor (`REV-001`). Si se prefiere el rigor estricto de FRAMEWORK §6 (trazabilidad completa como condición de "Aprobado"), la alternativa equivalente es `rechazado` hasta abrir la PR, sin retorno a ninguna etapa de agente. |
| **Verificado (ver Gates)** | 1 compila ✅ · 2 pruebas 115/115 ✅ · 3 cobertura nuevo/modificado 99,0 % (384/388 líneas; Sonar 99,0 % línea / 97,7 % ramas) ✅ · 4 duplicación 0,0 % ✅ · 5 CA1-CA10 con evidencia ✅ · 6 secretos 0 ✅ · 7 vulnerabilidades críticas 0 (OSV en 104 dependencias runtime + 151 de test con control; 0 en paquetes APK de la imagen) ✅ · 8 seguridad de código ✅ · 9/10 n.a. (Feature) · 11 documentación (`backend/README.md` al día) ✅ · 12 operación en `dind` (imágenes por digest, healthy, administrador inicial, idempotencia, usuario 10001, `read_only`, sin secretos) ✅ · 13 trazabilidad: origen → DESIGN → código → tests → REPORT presentes; **PR ausente** (`REV-001`). La revisión se hizo sobre `e08f26a`: `git diff --stat e08f26a..HEAD -- backend/src backend/pom.xml frontend` vacío ⇒ lo verificado sigue vigente. |
| **Debes mirar tú** | 1) Abrir la PR (confirmar el push de `6a2be2f` y `e08f26a`; hoy solo está en `origin` hasta `a9af9a2`) y nombrar un revisor técnico distinto del autor: sin eso no se cumple "Done" (FRAMEWORK §2). 2) Decidir sobre cambios ajenos a HIST-009 que están *staged* sin commit en el árbol de trabajo (`.opencode/agents/*`, `AGENTS.md`, `docs/framework/FRAMEWORK.md`, `docs/framework/standards/spring.md` —que vuelve a Spring Boot 3.x— y `scripts/jacoco-coverage.py`): sacarlos a una rama `chore/*` o descartarlos (`REV-002`). 3) Decidir si el commit `a9af9a2` ("framwork fixed and new histories", ya en `origin`) entra tal cual en el merge contra `master` o se separa en un `chore/` previo (`REV-003`); no se reescribe historia publicada sin tu confirmación. 4) Aceptar el aplazamiento de `VAL-001` (Media): el regex de `User.java:25` solo se alimenta hoy de `APP_INITIAL_ADMIN_EMAIL` y se corregirá al exponer la validación de email por API (HIST-010/011). 5) Aceptar el aplazamiento de `DEP-001` (Baja) y de `REV-004`/`REV-005` (Baja, informativos). |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | **Aprobado con observaciones** · Responsable: Yo, persona responsable (persona responsable de la decisión final) · 2026-12-21 · distinto de quien generó el cambio: Sí · Aprobado con observaciones (condicionado a abrir la PR y obtener revisión técnica de una persona distinta del autor antes del merge; se aceptan los aplazamientos de `VAL-001`, `DEP-001`, `REV-004` y `REV-005`) |

## Metadatos

Origen: `docs/backlog/HIST-009.md` · Loop: Feature (`/feature HIST-009`) · DESIGN: `docs/design/DESIGN-009.md` · Rama: `feature/HIST-009-access-data-model` · Commit medido: `e08f26a` (HEAD; árbol de trabajo sin cambios de app al medir) · Iteraciones devops: 1 · Iteraciones verify: 1 · Iteraciones review: 1

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | ✅ | `./mvnw clean verify` en `backend/`: 53 fuentes main + 33 de test compiladas, `BUILD SUCCESS` (`/tmp/verify009/clean-verify.log`, EXIT=0) | `e08f26a` |
| 2 | Pruebas (ejecutadas / fallidas) | ✅ | 115 ejecutadas / 0 fallidas / 0 errores / 0 omitidas (surefire, `mvn clean verify`) | `e08f26a` |
| 3 | Cobertura nuevo-modificado (global: informativa) | ✅ | `python3 scripts/jacoco-coverage.py --base b56c012`: **99.0 %** (384/388 líneas) sobre clases de `src/main` (incluye todo el código de HIST-009: `groups`/`modules`/`users` 100 %; `GlobalExceptionHandler` 90,9 %); global informativa 99,0 %. Sonar `coverage` 98,7 % (línea 99,0 %, ramas 97,7 %) | `e08f26a` |
| 4 | Duplicación | ✅ | SonarQube (MCP): `duplicated_lines_density` 0,0 %, `duplicated_blocks` 0 | `e08f26a` |
| 5 | Criterios de aceptación | ✅ | CA1–CA10 con evidencia (ver Detalle de verificación): tests, ejecución `mvn verify` y arranque medido por devops | `e08f26a` |
| 6 | Secretos | ✅ | `git grep` de secretos en código/config/despliegue: solo comentarios y referencias `${APP_DB_PASSWORD}`/`${APP_INITIAL_ADMIN_EMAIL}`; Sonar `security_hotspots` 0; `.env` ignorado (`.gitignore:4`) | `e08f26a` |
| 7 | Vulnerabilidades críticas | ✅ | OSV `querybatch`: 104 dependencias Maven compile/runtime → 0 avisos; 151 de scope test → 0 avisos; control `log4j-core:2.14.1` → 8 avisos (consulta válida). Paquetes APK de la imagen runtime: 0 (devops) | `e08f26a` |
| 8 | Seguridad de código | ✅ | Validación en dominio (`User.java:27-54`, `Group.java:15-45`); consulta nativa parametrizada (`GroupSpringDataRepository.java:18-30`, `@Param`); errores centralizados (`GlobalExceptionHandler.java:26-94`); logs sin datos sensibles (`InitialAdminRunner.java:36`, `GlobalExceptionHandler.java:92`); credenciales/email solo por entorno (`application.yml:5-7,38`); hallazgo no bloqueante VAL-001 | `e08f26a` |
| 9 | Regresión (Bugfix) | n.a. | Loop Feature | — |
| 10 | Tests intactos (Refactor) | n.a. | Loop Feature | — |
| 11 | Documentación | ✅ | `backend/README.md` actualizado en `e08f26a` (+165/−52): variables de entorno, Flyway y semilla, administrador inicial, pruebas/Testcontainers/`dind`, arquitectura, despliegue e historial; `git grep 'openapi.json' backend/README.md` sin coincidencias (rc=1); sin cambios de API/OpenAPI | `e08f26a` |
| 12 | Operación | ✅ | `docker build`, `docker compose up -d --wait`, `curl`, `psql`, inspección estática en `dind` (ver Operación) | `e08f26a` |
| 13 | Trazabilidad | Parcial: ✅ origen → DESIGN → código → tests → REPORT; PR ausente (`REV-001`) | Lectura con referencias: `docs/backlog/HIST-009.md` (CA1-CA10) → `docs/design/DESIGN-009.md` (G1 **Aprobado** 2026-12-20) → código en `a44418a` (implementación base del modelo) + `6a2be2f` (pom: `spring-boot-starter-flyway`) + `e08f26a` (`backend/README.md`) → tests (115; `GroupPersistenceIntegrationTest`, `UserPersistenceIntegrationTest`, `InitialAdminIntegrationTest`, `HexagonalArchitectureTest`) → `docs/reports/REPORT-009.md`. Falta el último eslabón (PR): rama 2 commits por delante de `origin/feature/HIST-009-access-data-model`, `gh pr list --state all` sin resultados (ver Trazabilidad y PR) | `e08f26a` |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|
| DEP-001 | Baja | La imagen backend no es reproducible bit a bit: dos builds `--no-cache` producen el mismo tamaño (281 517 270 B) y el jar con el mismo contenido (336/336 entradas, 0 diferencias de contenido), pero distinto `image ID`/capas por timestamps de ZIP y de creación OCI. | Mejora planificada fuera del alcance de HIST-009 (el DESIGN fija no cambiar imágenes ni digests): fijar `project.build.outputTimestamp`/`SOURCE_DATE_EPOCH` en un cambio posterior. No bloquea el contenido funcional medido. |
| VAL-001 | Media | SonarQube `java:S8786` (MAJOR, `backend/src/main/java/com/apphouse/users/domain/model/User.java:25`): la expresión regular de email `^[^@\s]+@[^@\s]+\.[^@\s]+$` tiene rendimiento superlineal por backtracking. Hoy solo se alimenta de `APP_INITIAL_ADMIN_EMAIL` (variable de entorno, no entrada HTTP), por lo que el impacto en HIST-009 es limitado; será alcanzable por API cuando se exponga la validación de email (HIST-010/011). | Acción planificada en el siguiente cambio que exponga validación de email: sustituir por validación lineal (p. ej. comprobar `@` y dominio con puntos mediante `split`/longitudes acotadas, o regex sin cuantificadores anidados) y mantener los tests de `UserTest`. No bloquea HIST-009. |
| REV-001 | Media | **PR sin abrir.** La rama `feature/HIST-009-access-data-model` está 2 commits por delante de `origin` (`6a2be2f`, `e08f26a`; en `origin` solo llega hasta `a9af9a2`) y `gh pr list --state all` no devuelve ninguna PR. Falta el último eslabón del gate 13 (origen → DESIGN → código → tests → REPORT → **PR**) y no existe revisor técnico distinto del autor, requisito de "Done" (FRAMEWORK §2) y de `git.md`. | Acción de persona (requiere confirmación para push): `git push -u origin feature/HIST-009-access-data-model` y abrir la PR con el cuerpo que cita origen/DESIGN/REPORT y `a44418a` como commit base de la implementación; designar revisor técnico distinto del autor antes del merge. No hay retorno a ninguna etapa de agente. |
| REV-002 | Media | **Cambios *staged* ajenos al origen en el árbol de trabajo** (no versionados): `.opencode/agents/{architect,dev,devops,verify,review}.md`, `AGENTS.md`, `docs/framework/FRAMEWORK.md` (fuente del gate 3), `docs/framework/standards/spring.md` (vuelve a "Spring Boot 3.x", lo que dejaría la plataforma 4.2.1 fuera de estándar si se commitea), `scripts/jacoco-coverage.py` y `docs/reports/REPORT-009.md`; no versionados `agents-opencode.md` y `backend/.sonar/`. El script `scripts/jacoco-coverage.py` es la fuente citada en el gate 3 y **no existe en `e08f26a`**. | Acción de persona: sacar los cambios de framework/agentes/script a una rama `chore/*` con su propio commit (AGENTS.md regla 7) o descartarlos; dejar el PR de HIST-009 solo con lo del origen. El gate 3 no depende de ese script: SonarQube sobre `e08f26a` (revisión `e08f26a`) da `line_coverage` 99,0 % y `branch_coverage` 97,7 %, evidencia versionada y reproducible. |
| REV-003 | Media | **Commit fuera de estándar y ajeno al origen:** `a9af9a2` "framwork fixed and new histories" no cumple `tipo: descripción`, no cita HIST-009 y mezcla cambios de framework/agentes con el backlog de HIST-009..HIST-015 en la rama `feature/HIST-009-access-data-model` (AGENTS.md regla 7: los cambios del framework van en `chore/*`). Ya está en `origin`, por lo que el PR contra `master` lo arrastra junto con `.opencode/*`, `docs/backlog/HIST-010..015`, `docs/framework/*` y `DESIGN-009`. | Acción de persona en G2: aceptar el commit tal cual (documentado en el REPORT) o separarlo en un `chore/` previo; no se reescribe historia publicada sin confirmación. No requiere volver a `dev`/`verify`: no toca `backend/src`, `pom.xml` ni `frontend`. |
| REV-004 | Baja | **Informativo (rendimiento/índice):** `UserSpringDataRepository.findByEmail`/`existsByEmail` filtran por `email = ?`, mientras el índice único es funcional `ON app_user (lower(email))` (`V1__create_access_model.sql:52`); PostgreSQL no puede usar ese índice para la igualdad sobre `email`. No afecta a CA2 (unicidad e índice de email existen) ni a la evidencia de los gates. | Mejora planificada para un cambio posterior (cuando importe el volumen): indexar `email` (el dominio ya normaliza a minúsculas) o consultar por `lower(email)`. |
| REV-005 | Baja | **Informativo (superficie de puerto):** `GroupRepository.existsByParentIdAndName` (`GroupRepository.java:18`) no se invoca en código de producción, solo en el adaptador y en tests; la unicidad de hermanos la garantiza el índice parcial `ux_app_group_sibling_name` (`V1:13-15`). Coherente con lo descrito en DESIGN-009 (el puerto lo declara). | Mejora planificada para un cambio posterior: usar el puerto en la validación de alta/`moveGroup` o retirarlo. |

## Riesgos abiertos y excepciones

Ninguno nuevo. Ningún riesgo del DESIGN queda sin mitigar:

| Riesgo | Estado | Evidencia |
|---|---|---|
| RSK-001 (Media) Testcontainers/`dind` | **Comprobado/mitigado** | Las pruebas de integración conectaron con PostgreSQL 17.6 efímero en `dind:32773` y pasaron (115/115, gate 2); `APP_TEST_POSTGRES_IMAGE` permite sobrescribir la imagen (`PostgresTestSupport.java:22-24`) y README documenta `TESTCONTAINERS_HOST_OVERRIDE=dind`. |
| RSK-002 (Media) imagen Postgres por digest | **Comprobado/mitigado** | `docker pull` y `docker manifest inspect` correctos sobre `postgres:17.6-alpine@sha256:ef257d…ee94`; usado en las pruebas y en `docker compose up` (ver Operación). |
| RSK-003 (Baja) referencias a artefactos de Loops anteriores | **Mitigado en README; residual informativo (Baja)** | `backend/README.md` ya no cita `openapi.json` ni `DESIGN-001`/`ADR-001` (`git grep 'openapi.json' backend/README.md` sin coincidencias). Quedan comentarios que citan artefactos ausentes: `pom.xml:137` ("ver DESIGN-001"), `HexagonalArchitectureTest.java:13` ("ADR-001") y `backend/Dockerfile:1-6,25,46` / `docker-compose.yml:44-46` (señalado por devops). Acción futura: limpiar esos comentarios; no afecta a código, gates ni comportamiento. |
| RSK-004 (Baja) idempotencia por rol `ADMIN` | **Mitigado/documentado** | `InitialAdminService.java:55-57` corta si existe rol `ADMIN` sobre `users`; documentado en `backend/README.md:132-134` y en DESIGN-009; cubierto por `InitialAdminIntegrationTest.isIdempotentAndDoesNotModifyExistingData` y por el reinicio `IDEMPOTENT_SAME` de devops. |

**Excepciones a aprobar en G2:** ninguna (`EXC-n`). Los hallazgos `VAL-001` (Media), `DEP-001` (Baja), `REV-004` y `REV-005` (Baja) conservan su severidad real y no se presentan como excepción: son mejoras con acción planificada. Tampoco se requiere excepción de plataforma: `docs/framework/standards/spring.md` en `HEAD` fija Spring Boot 4.2.x y el proyecto usa 4.2.1.

## Desviaciones respecto al DESIGN

Ninguna que cambie una decisión aprobada en G1: no se modificaron `backend/Dockerfile`, `docker-compose.yml`, `.env.example`, `backend/.dockerignore`, versiones ni digests, y `api/` no cambia. La única desviación de hecho es que el commit `a9af9a2`, ya presente en `origin` antes de `dev`, incorpora cambios de framework/agentes y el backlog HIST-010..015 fuera del alcance de HIST-009; está registrado como `REV-003` (Media) y no altera el diseño ni el código de la Historia. El estado del árbol de trabajo (cambios *staged* ajenos al origen, `REV-002`) no es una desviación de diseño y no afecta a lo verificado en `e08f26a` (`git diff --stat e08f26a..HEAD -- backend/src backend/pom.xml frontend` vacío).

## Trazabilidad y PR

### Cadena de trazabilidad (gate 13)

| Eslabón | Referencia | Estado |
|---|---|---|
| Origen | `docs/backlog/HIST-009.md` (prioridad Alta, dependencia HIST-001, CA1-CA10) | ✅ |
| Diseño | `docs/design/DESIGN-009.md` — G1 **Aprobado** (2026-12-20), sin ADR, modo Completo | ✅ |
| Código | Implementación base en `a44418a` (Init version: `domain`/`application`/`infrastructure` de `groups`, `modules`, `users`, migraciones `V1`/`V2`, `application.yml`); `6a2be2f` (`backend/pom.xml`: `spring-boot-starter-flyway`); `e08f26a` (`backend/README.md`). `git diff --stat a44418a..e08f26a -- backend/src` vacío (el código no se tocó en el Loop) | ✅ |
| Tests | 115 pruebas en 32 clases; cobertura de HIST-009: `GroupTest`, `GroupHierarchyServiceTest`, `GroupPersistenceIntegrationTest`, `UserTest`, `UserPersistenceIntegrationTest`, `InitialAdminServiceTest`, `InitialAdminIntegrationTest`, `InitialAdminRunnerTest`, `HexagonalArchitectureTest` | ✅ |
| Informe | `docs/reports/REPORT-009.md` (secciones Operación, Detalle de verificación, este apartado) | ✅ |
| PR | **No existe.** `gh pr list --state all` sin resultados; rama local 2 commits por delante de `origin/feature/HIST-009-access-data-model` (`a9af9a2` es el último en `origin`) | ❌ (`REV-001`, Media) |

Nota de atribución: el grueso del código de HIST-009 ya estaba en `a44418a` (commit base del repositorio) y no en un commit de `dev` de este Loop, por lo que el cuerpo de la PR debe citar `a44418a` como commit de la implementación, además de `6a2be2f`, `e08f26a` y `DESIGN-009`/`REPORT-009`.

### Coherencia diseño ↔ código ↔ documentación (lectura de ficheros)

- `DESIGN-009` §Solución 1 ↔ `pom.xml:45-54`: `spring-boot-starter-flyway` + `flyway-database-postgresql`; `application.yml:5-7,9-15` con datasource por entorno, `ddl-auto: validate` y Flyway habilitado.
- §2 (modelo) ↔ `V1__create_access_model.sql:1-67`: las cuatro tablas del backlog con PK, CHECK de estado (`:46-47`) y de rol (`:63-64`), FKs, unicidad de hermanos (`:13-15`), raíz única (`:21-23`), email único sobre `lower(email)` (`:52`) e índices `parent_id`/`group_id`/`module_id` (`:11,50,67`); semilla `V2` con los cuatro módulos (`V2:5-11`).
- §3 y CA7 ↔ `grep` de dependencias y `HexagonalArchitectureTest`: `groups.domain`/`modules.domain`/`users.domain` solo dependen de `java..` y de su propio dominio; `InitialAdminService` (users.application) usa puertos de `groups.domain`/`modules.domain`; adaptadores y entidades JPA solo en `infrastructure/persistence`.
- §4 y CA3/CA4 ↔ `Group.java:34-45` (rechaza padre nulo, propio grupo y descendiente), `GroupHierarchyService.java:25-40` (obtiene el subárbol por el puerto y delega la validación en dominio) y `GroupSpringDataRepository.java:18-30` (CTE `WITH RECURSIVE … UNION`, incluye el propio grupo y evita bucles).
- §5 y CA5/CA6 ↔ `InitialAdminService.java:54-102` (corte por rol `ADMIN` en `users`, email obligatorio y validado, conflicto si el email existe sin ser admin, grupo raíz y módulos obligatorios, alta `APPROVED` con rol `ADMIN` en todos los módulos) y `InitialAdminRunner.java:33-37` (transacción única); la creación y la idempotencia están medidas además en ejecución real (Operación).
- §6 y CA10 ↔ `application.yml:5-7,38` sin valores por defecto de credenciales; `docker-compose.yml` exige `APP_DB_USERNAME`/`APP_DB_PASSWORD` (gate 12).
- §8 y gate 11 ↔ `backend/README.md`: variables de entorno, Flyway/semilla, administrador inicial (incluida la interpretación RSK-004 en `:132-134`), pruebas con `dind` (`:188-196`), arquitectura, despliegue e historial; sin cambios de API (`:212-213`).
- Sin contradicciones entre diseño, código y documentación. Observaciones informativas de la lectura: `REV-004` (índice funcional `lower(email)` frente a consulta `email = ?`) y `REV-005` (`existsByParentIdAndName` sin uso en producción).

### Estado de la PR y comandos para abrirla

- Autor de los commits del Loop: el agente `dev` en la rama `feature/HIST-009-access-data-model`. **Revisores:** ninguno (no hay PR). **Estado:** no abierta, rama no empujada más allá de `a9af9a2`.
- Sin PR no hay revisor técnico distinto del autor; ese requisito de `git.md` y de "Done" (FRAMEWORK §2) queda pendiente de una persona.

```bash
# 1) (opcional, tras responder G2) commitear solo el REPORT, sin arrastrar el índice ajeno:
git add docs/reports/REPORT-009.md
git commit -m "docs: update REPORT-009 with review and G2 (HIST-009)"

# 2) con confirmación de la persona, empujar la rama y abrir la PR:
git push -u origin feature/HIST-009-access-data-model
gh pr create --base master --head feature/HIST-009-access-data-model \
  --title "feat: access data model and initial admin (HIST-009)" \
  --body "Origen: docs/backlog/HIST-009.md · Diseño: docs/design/DESIGN-009.md · Informe: docs/reports/REPORT-009.md · Código: a44418a (base), 6a2be2f (pom), e08f26a (README) · Gates 1-8, 11-12 ✅ · Hallazgos abiertos: VAL-001 (Media), REV-001/002/003 (Media), DEP-001/REV-004/REV-005 (Baja) · Revisor técnico distinto del autor: pendiente"

# 3) comprobación: añadir como revisor a una persona distinta del autor y esperar su revisión antes del merge.
gh pr view --web
```

## Operación (solo si aplica)

### Entorno y versiones de imágenes

- Daemon: `DOCKER_HOST=tcp://dind:2375` · Docker cliente `29.10.2`, servidor `27.5.1` · Docker Compose `v5.8.1`.
- Comandos de comprobación de manifiestos:

```bash
docker manifest inspect maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320
docker manifest inspect eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474
docker manifest inspect postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94
```

| Uso | Referencia fijada (tag + digest de índice) | Manifiesto linux/amd64 | Tamaño local |
|---|---|---|---|
| Build multi-etapa | `maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320` | `sha256:80034909d9a9f0b89d3d2c583f07f3b7650309bc4e6b886ad5b860b9e1bfa439` | (etapa build, no persiste) |
| Runtime | `eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474` | `sha256:b6ea71e690a72ba240b3d1b5c477410014862f9ea2cc73ab40e41ff21b03ba1c` | (etapa build, no persiste) |
| Base de datos | `postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94` | `sha256:747d5ed1fdeeb124b880fbe3d7c6557d2c4064ae41d6b6297d417882effce4be` | 278 212 934 B (`docker image inspect --format '{{.Size}}'`, ID `d741b3768746`) |
| Aplicación construida | `app-house-backend:0.1.0` | n/a (local) | 281 517 270 B, ID `sha256:59932366c14b6874f9d391cac304e4a223c6ece4882e29b3f6413ea8c394c65a` |

No aparece `latest` en `backend/Dockerfile:9,23` ni en `docker-compose.yml:5,47` (la etiqueta de app es `${APP_IMAGE_TAG:-0.1.0}`).

### Build y reproducibilidad

Comandos ejecutados en `backend/`:

```bash
start=$(date +%s)
DOCKER_BUILDKIT=1 docker build --progress=plain -t app-house-backend:0.1.0 .
end=$(date +%s)   # rc=0, 159 s (incluye primeras descargas/caché fría)
docker image inspect app-house-backend:0.1.0 --format '{{.Id}} {{.Size}}'
# sha256:59932366c14b6874f9d391cac304e4a223c6ece4882e29b3f6413ea8c394c65a 281517270

start=$(date +%s)
DOCKER_BUILDKIT=1 docker build --no-cache --progress=plain -t app-house-backend:0.1.0-nocache2 .
end=$(date +%s)   # rc=0, 109 s
docker image inspect app-house-backend:0.1.0-nocache2 --format '{{.Id}} {{.Size}}'
# sha256:07b4b5d0fa51eaf78c05d87912c963af7afb17122bf02bba1694efda9646b9f9 281517270
```

- Segundo build sin caché: OK, mismo tamaño `281 517 270 B`.
- Contenido del jar extraído de ambas imágenes: 336/336 entradas con contenido idéntico (0 diferencias); `sha256` del jar difiere por timestamps de entradas ZIP (120 entradas con `date_time` distinto). Los IDs de imagen/layers difieren por esos timestamps y el `Created` OCI (ver DEP-001).
- No se cambió el `Dockerfile`; las referencias de imagen y digests coinciden con el DESIGN.

### Arranque, salud y recuperación

Credenciales de prueba sintéticas pasadas solo por entorno (no se leyó ni imprimió `.env`), con `APP_BIND_ADDR=0.0.0.0` y `APP_HOST_PORT=18082` para alcanzar el puerto publicado en `dind`:

```bash
APP_BIND_ADDR=0.0.0.0 APP_HOST_PORT=18082 APP_DB_NAME=appdb \
APP_DB_USERNAME=<APP_DB_USERNAME> APP_DB_PASSWORD=<APP_DB_PASSWORD> \
APP_INITIAL_ADMIN_EMAIL=admin@example.com APP_IMAGE_TAG=0.1.0 \
docker compose up -d --wait   # rc=0, 23 s
docker compose ps
# app-house-backend-1   app-house-backend:0.1.0   Up ... (healthy)   0.0.0.0:18082->8080/tcp
# app-house-postgres-1  postgres:17.6-alpine@...  Up ... (healthy)   5432/tcp (sin publicar)
```

Health y endpoints contra `http://dind:18082`:

| Comando | Salida medida |
|---|---|
| `curl -sS http://dind:18082/actuator/health` | `{"groups":["liveness","readiness"],"status":"UP"}` |
| `curl -sS http://dind:18082/actuator/health/readiness` | `{"status":"UP"}` |
| `curl -sS http://dind:18082/actuator/health/liveness` | `{"status":"UP"}` |
| `curl -sS http://dind:18082/api/v1/ping` | `{"status":"ok"}` |
| `curl -sS http://dind:18082/actuator/info` | `{}` |

Recuperación:

```bash
APP_BIND_ADDR=0.0.0.0 APP_HOST_PORT=18082 APP_DB_NAME=appdb \
APP_DB_USERNAME=<APP_DB_USERNAME> APP_DB_PASSWORD=<APP_DB_PASSWORD> \
APP_INITIAL_ADMIN_EMAIL=admin@example.com APP_IMAGE_TAG=0.1.0 \
docker compose restart backend   # rc=0; healthy en 11 s
curl -sS http://dind:18082/actuator/health/readiness   # {"status":"UP"}
```

### Administrador inicial e idempotencia

Comando de comprobación (`docker compose exec -T postgres psql ...`):

- Flyway: `flyway_schema_history` con versiones `1` (`create access model`, success=t) y `2` (`seed access reference data`, success=t).
- Semilla: `app_group` id=1 `Root` (`parent_id` nulo); `app_module` 4 filas (`users`, `groups`, `modules`, `access-logs`, todas `active=t`).
- Administrador: `app_user` 1 fila, `id=1`, email `admin@example.com`, `status=APPROVED`, `group_id=1`, `created_at` y `approved_at` no nulos.
- Roles: `user_module_role` 4 filas, `(user_id=1, module_id=1..4, role=ADMIN)`.
- Tras `docker compose restart backend` y nuevo `healthy` (11 s), la consulta devolvió exactamente los mismos valores (`count`, `id`, `email`, `status`, `group_id`, `created_at`, `approved_at` y suma de roles) y `diff` entre antes/después vacío: `IDEMPOTENT_SAME`. Logs del arranque reiniciado: `InitialAdminRunner ... Initial admin bootstrap completed` sin altas nuevas.

### Variables obligatorias por entorno

```bash
env -u APP_DB_USERNAME -u APP_DB_PASSWORD docker compose --env-file /dev/null config
# rc=1: required variable APP_DB_USERNAME/APP_DB_PASSWORD is missing a value: ...
env -u APP_DB_PASSWORD APP_DB_USERNAME=<APP_DB_USERNAME> docker compose --env-file /dev/null config
# rc=1: required variable APP_DB_PASSWORD is missing a value: ...
```

- Base vacía sin `APP_INITIAL_ADMIN_EMAIL`: se creó `appdb_empty`, se ejecutó la imagen con `APP_DB_URL=jdbc:postgresql://postgres:5432/appdb_empty`, `APP_DB_USERNAME`, `APP_DB_PASSWORD` y sin `APP_INITIAL_ADMIN_EMAIL`: `rc=1` con `InitialAdminException: APP_INITIAL_ADMIN_EMAIL is required to create the initial ADMIN user for module 'users'`. Base `appdb_empty` eliminada después.
- Contenedor sin `APP_DB_PASSWORD`: `docker run ... -e APP_DB_URL=... -e APP_DB_USERNAME=... app-house-backend:0.1.0` termina `rc=1` (no arranca; fallo de autenticación contra PostgreSQL).

### Usuario no root, solo lectura y secretos

```bash
docker inspect app-house-backend-1 --format 'User={{.Config.User}} ReadonlyRootfs={{.HostConfig.ReadonlyRootfs}} CapDrop={{json .HostConfig.CapDrop}} SecurityOpt={{json .HostConfig.SecurityOpt}} RestartPolicy={{.HostConfig.RestartPolicy.Name}} Tmpfs={{json .HostConfig.Tmpfs}} Health={{.State.Health.Status}}'
# User=10001:10001 ReadonlyRootfs=true CapDrop=["ALL"] SecurityOpt=["no-new-privileges:true"] RestartPolicy=unless-stopped Tmpfs={"/tmp":"rw,noexec,nosuid,size=64m"} Health=healthy
docker exec app-house-backend-1 sh -c 'id; touch /app/probe; touch /tmp/probe'
# uid=10001(app) gid=10001(app) groups=10001(app)
# touch: cannot touch '/app/probe': Read-only file system
# /tmp escribible
```

- Secretos: `git grep` sobre ficheros versionados solo encuentra comentarios (`no es un secreto`) y referencias `${APP_DB_PASSWORD}`/`${APP_INITIAL_ADMIN_EMAIL}`; `docker history --no-trunc` de la imagen sin coincidencias de `password|secret|token`; `Config.Env` de la imagen solo contiene variables base del JRE (`PATH`, `JAVA_HOME`, `LANG`, `LANGUAGE`, `LC_ALL`, `JAVA_VERSION`). `.env` no está versionado (solo `.env.example`); `backend/.dockerignore:12-14` excluye `.env` y `*.env`. En ejecución las credenciales llegan solo por variables de entorno de Compose.
- Estático: `docker-compose.yml:9-11` `depends_on` con `condition: service_healthy`; `:12-13` publica solo backend `${APP_BIND_ADDR:-127.0.0.1}:${APP_HOST_PORT:-8082}:8080` (Postgres sin `ports`); `:21-26` healthcheck backend sobre `/actuator/health/readiness`; `:27` y `:60` `restart: unless-stopped`; `:30-36` `read_only`, `tmpfs`, `cap_drop: ALL`, `no-new-privileges`; `:52-53` y `:69-70` volumen `postgres-data`; `:54-59` healthcheck `pg_isready`; `backend/Dockerfile:27-30` crea usuario/grupo `10001`; `:37` `USER 10001:10001`; `:35` solo copia el jar. Observación informativa: comentarios de `backend/Dockerfile:1-6,25,46` y `docker-compose.yml:44-46` citan evidencias/ADR de Loops anteriores ausentes en el repo (mismo patrón que RSK-003, Baja).

### Vulnerabilidades OSV (imagen runtime)

- `command -v osv-scanner` → sin salida (no instalado en el entorno); se consultó la API OSV igualmente:
  - `POST https://api.osv.dev/v1/querybatch` con los 73 paquetes APK instalados en `app-house-backend:0.1.0` (`Alpine:v3.24`): **0 vulnerabilidades**.
  - Consulta de control: `POST https://api.osv.dev/v1/query` para Maven `org.apache.logging.log4j:log4j-core` `2.14.1` → **8 avisos** (p. ej. `GHSA-3pxv-7cmr-fjr4`), lo que confirma la consulta.
- No detectadas críticas/altas en los paquetes APK de la imagen runtime. La JRE de Adoptium no se consulta como paquete OSV de distribución; no se ejecutó un escáner de imagen completo (no instalado), por lo que no se afirma cobertura fuera de los paquetes APK.

### Limpieza

```bash
docker compose down   # sin -v; contenedores y red app-house_default eliminados
docker volume ls      # conserva app-house_postgres-data (no se borra)
docker rmi app-house-backend:0.1.0-nocache2   # imagen temporal de la medición de reproducibilidad
```

Sin `prune` ni borrado de volúmenes ajenos.

## Detalle de verificación (solo valores medidos)

Commit medido `e08f26a` (HEAD); el árbol de trabajo no tenía cambios en `backend/`, `docker-compose.yml` ni `.env.example` al medir (`git diff --stat HEAD -- backend/ docker-compose.yml .env.example` vacío; único no versionado `backend/.sonar/`). Base de código del Loop: `a44418a` (Init version) contiene la implementación parcial; `6a2be2f` añade `spring-boot-starter-flyway` y `e08f26a` actualiza el README. Fuente del diff de código: `a44418a..e08f26a`.

### Gates 1-3 · Pruebas y cobertura

Comando (en `backend/`): `./mvnw clean verify` — log `/tmp/verify009/clean-verify.log`, EXIT=0:

- Compilación: `Compiling 53 source files` (main) y `33 source files` (test); `BUILD SUCCESS`.
- Surefire: `Tests run: 115, Failures: 0, Errors: 0, Skipped: 0` en 32 clases.
- Flyway en integración: `Migrating schema "public" to version "1 - create access model"`, `... version "2 - seed access reference data"`, `Successfully applied 2 migrations ... now at version v2`.
- JaCoCo: `All coverage checks have been met.`; CSV generado en `backend/target/site/jacoco/jacoco.csv` (4 144 B).
- PostgreSQL efímero: `jdbc:postgresql://dind:32773/test (PostgreSQL 17.6)`.

Cobertura del código nuevo/modificado (gate 3), clase por clase con `python3 scripts/jacoco-coverage.py --csv backend/target/site/jacoco/jacoco.csv --base b56c012 --min 80` (se usa la base inicial del repo como referente de alcance HIST-009 porque el código ya estaba en `a44418a` sin diff posterior de `src/main`):

- `NUEVO/MODIFICADO (nivel clase): 99.0% (384/388 líneas) umbral 80% -> CUMPLE`.
- Paquetes HIST-009 con cobertura de línea 100 %: `groups` (18/18, 15/15, 2/2, 2/2, 4/4, 14/14, 13/13, 11/11 por clase) y `modules` (6/6, 3/3, 14/14, 13/13, 9/9); `users` 100 % en todas sus clases con datos (p. ej. `InitialAdminService` 31/31, `User` 17/17, `InitialAdminRunner` 10/10, mappers y adaptadores). Fuera de alcance: `GlobalExceptionHandler` 90,9 % (20/22) y `Application` 33,3 % (1/3, excluida en el check de JaCoCo y bootstrap sin lógica). Interfaces/Spring Data sin datos JaCoCo (lista aparte del script).
- Global (informativa): `99.0% (384/388 líneas)`.
- SonarQube (MCP, proyecto `app-house-backend`, revisión `e08f26a`): `coverage` 98,7 %, `line_coverage` 99,0 %, `branch_coverage` 97,7 %, `tests` 115, `test_failures` 0, `test_errors` 0.

### Gate 4 · Duplicación y calidad

- SonarQube MCP `sonarqube_get_component_measures` (`app-house-backend`, `e08f26a`): `duplicated_lines_density` **0.0**, `duplicated_blocks` 0; `quality gate` **OK**.
- Informativo: `bugs` 0, `vulnerabilities` 0, `security_hotspots` 0, `code_smells` 1 (`java:S8786` MAJOR en `User.java:25`, VAL-001), `sqale_index` 20 min, `complexity` 170, `cognitive_complexity` 40.
- Análisis ejecutado con `mvn sonar:sonar` (`/tmp/verify009/sonar.log`, `ANALYSIS SUCCESSFUL`, `SCM revision ID 'e08f26a8678d216f2cddf446abea119cac33aa11'`).

### Gate 5 · Criterios de aceptación

| CA | Evidencia medida |
|---|---|
| 1 | `mvn clean verify` en `backend/`: compila y 115/115 pruebas en verde (log arriba). |
| 2 | `V1__create_access_model.sql:1-67`: PKs, FK `fk_app_user_group`/`fk_app_group_parent`/`fk_user_module_role_*`, CHECKs de estado y rol, `ux_app_user_email` sobre `lower(email)`, `ux_app_module_code`, `ux_app_group_sibling_name`, `ux_app_group_single_root`, índices `ix_app_group_parent_id`, `ix_app_user_group_id`, `ix_user_module_role_module_id`; aplicadas en `mvn verify` (Flyway v2) y `flyway_schema_history` (devops). |
| 3 | Usuario en un solo grupo: una única columna `app_user.group_id` con FK a `app_group` (`V1:40,44-45`), de modo que cada usuario referencia como máximo un grupo. Ciclos: `Group.changeParent` rechaza nulo, propio grupo y descendientes (`Group.java:34-45`); tests `GroupTest.changeParentRejectsSelf/RejectsDescendantInThreeLevelSubtree`, `GroupHierarchyServiceTest.moveGroupRejectsCycleIntoOwnSubtree`, `GroupPersistenceIntegrationTest.moveGroupRejectsCyclesAndAllowsValidMove`. |
| 4 | Puerto `GroupRepository.findSubtreeIncludingSelf` (`GroupRepository.java:16`) y CTE `WITH RECURSIVE` (`GroupSpringDataRepository.java:18-30`); test `GroupPersistenceIntegrationTest.recursiveQueryReturnsSelfAndDescendantsOnThreeLevels` (3 niveles) y `GroupHierarchyServiceTest.findSubtreeReturnsDescendantsIncludingSelf`. |
| 5 | `InitialAdminService.ensureInitialAdmin` (`InitialAdminService.java:54-102`) crea `APPROVED` en grupo raíz con rol `ADMIN` en todos los módulos; `InitialAdminIntegrationTest.createsApprovedAdminInRootGroupWithAdminRoleInAllSystemModules` y `failsWithClearMessageWhenEmailIsMissingAndNoAdminExists`; en ejecución real: `app_user` `admin@example.com` `APPROVED`, 4 filas `ADMIN` y arranque `rc=1` con mensaje claro sin `APP_INITIAL_ADMIN_EMAIL` (Operación). |
| 6 | Corte temprano si existe rol `ADMIN` sobre `users` (`InitialAdminService.java:55-57`); `InitialAdminIntegrationTest.isIdempotentAndDoesNotModifyExistingData`; reinicio real `IDEMPOTENT_SAME` (Operación). |
| 7 | `Domain`/`Application` sin Spring/JPA: `HexagonalArchitectureTest` (6 tests: `domainDependsOnlyOnJdk`, `domainDoesNotDependOnSpringOrJpa`, `applicationDependsOnlyOnDomain`, `apiDoesNotDependOnInfrastructure`, `infrastructureDependsOnlyOnAllowedPackages`, `sharedErrorIsTransversal`), 6/6 en verde; puertos en `domain/port` y adaptadores en `infrastructure/persistence`. |
| 8 | `PostgresTestSupport` + `GroupPersistenceIntegrationTest` (4 tests: semilla, árbol recursivo, unicidad de hermanos, ciclos), `UserPersistenceIntegrationTest` (5: alta/consulta normalizada, aprobado con grupo raíz, email duplicado ignorando mayúsculas, FK de grupo, PK/FK de roles), `InitialAdminIntegrationTest` (5); PostgreSQL efímero en `dind:32773`. |
| 9 | JaCoCo genera CSV/HTML/XML en `verify` (`pom.xml:116-129`) y `check` global (`pom.xml:130-154`); cobertura medida 99,0 % (384/388) y clase por clase (ver gate 3). |
| 10 | `application.yml:5-7` (`${APP_DB_URL}`, `${APP_DB_USERNAME}`, `${APP_DB_PASSWORD}`) y `:38` (`${APP_INITIAL_ADMIN_EMAIL:}`) sin valores por defecto de credenciales; `git grep` sin secretos en código/config/despliegue (gate 6); `docker history`/`Config.Env` e `.env` ignorado verificados por devops (Operación); tests de arranque con `rc=1` si faltan variables. |

### Gates 6-8 · Seguridad

- Secretos (gate 6): `git grep -n -I -i -E '(password|passwd|secret|token|api[_-]?key|private[_-]?key|BEGIN [A-Z ]*PRIVATE KEY)'` sobre ficheros versionados (código, config, `docker-compose.yml`, `Dockerfile`, `.env.example`, `dockerignore`): solo comentarios (`backend/README.md:97,244`, `.env.example:3`), el wrapper de Maven (`MVNW_*`) y referencias `${APP_DB_PASSWORD}`/`${APP_INITIAL_ADMIN_EMAIL}`; ningún valor. Sonar `security_hotspots` 0. `.env` en `.gitignore:4`.
- Vulnerabilidades (gate 7): `./mvnw -o dependency:list` (runtime/compile: 104 coordenadas; test: 151) y `querybatch` a `https://api.osv.dev/v1/querybatch` (script `/tmp/HIST-009/osv_query.py`, fuentes `/tmp/verify009/deps-runtime.txt`, `/tmp/HIST-009/deps-test.txt`): **0 avisos** en ambas; consulta de control `org.apache.logging.log4j:log4j-core:2.14.1` → **8 avisos** (la consulta funciona). Imagen runtime: 0 en paquetes APK (Operación). Informativo: no se ejecutó plugin de versiones desactualizadas (versiones gestionadas por BOM Boot 4.2.1; `springdoc` 3.3.0, `ArchUnit` 1.5.1, `JaCoCo` 0.8.16); sin avisos OSV.
- Código (gate 8): validación de entrada en dominio (`User.normalizeEmail` `User.java:45-54`; `Group` `Group.java:15-25`); consulta nativa con parámetro enlazado (`@Param("groupId")`, `GroupSpringDataRepository.java:18-30`, sin concatenación); errores centralizados con handlers específicos y catch-all que no expone traza (`GlobalExceptionHandler.java:26-94`); logs sin emails ni credenciales (`InitialAdminRunner.java:36` «Initial admin bootstrap completed»; `GlobalExceptionHandler.java:92` solo URI y traza en log); credenciales y email del administrador solo por entorno (`application.yml:5-7,38`). Único hallazgo: VAL-001 (Media, no bloqueante).

### Gate 11 · Documentación

- `git diff --stat a44418a..e08f26a -- backend/README.md`: `1 file changed, 165 insertions(+), 52 deletions(-)`.
- `README` documenta `APP_DB_URL`/`APP_DB_USERNAME`/`APP_DB_PASSWORD`/`APP_INITIAL_ADMIN_EMAIL`, Flyway V1/V2 y semilla, administrador inicial, pruebas unitarias/integración con `dind`, arquitectura de los dominios, despliegue con Docker y entrada de historial HIST-009; `git grep -n 'openapi.json' -- backend/README.md` sin coincidencias (la referencia inexistente se corrigió). Sin endpoints nuevos ni cambio de contrato OpenAPI.

### Gate 12 · Correspondencia con devops

`git diff --stat e08f26a..HEAD -- backend/Dockerfile docker-compose.yml .env.example backend/.dockerignore` sin salida (vacío): la sección Operación de `devops`, medida en `e08f26a`, corresponde a los ficheros de despliegue actuales.

### Informativo (no bloquea)

- Complejidad: Sonar `complexity` 170, `cognitive_complexity` 40; deuda técnica 20 min (VAL-001).
- Warning de compilación de tests: API deprecada en `PingApiIntegrationTest.java` (código de HIST-001, fuera de alcance).
- Restricciones de entorno: en esta máquina no hay `osv-scanner` ni `dependency-check` instalados; la medición de vulnerabilidades se hizo por la API OSV (misma fuente y con consulta de control). El análisis Sonar se subió sobre la rama `master` del proyecto `app-house-backend` (sin `sonar.branch.name`), revisión `e08f26a`.

## Historial

- it.1 (2026-12-20): operación verificada en `dind` sobre `e08f26a`; gate 12 ✅ con DEP-001 Baja (reproducibilidad bit a bit) y sin cambios en artefactos de despliegue.
- it.1 (2026-12-21): verificación completa sobre `e08f26a`: gates 1-8 y 11 ✅ (compila; 115/115 tests; cobertura 99,0 % —384/388 líneas—; duplicación 0,0 %; CA1-CA10 con evidencia; 0 secretos; OSV 0 vulnerabilidades en 104 deps runtime + 151 de test con control válido; revisión de seguridad sin bloqueantes); gates 9-10 n.a. (Feature); gate 12 corresponde a `e08f26a` y gate 13 pendiente de review. Hallazgo VAL-001 (Media, regex superlineal `User.java:25`, no bloqueante). Sin Crítico/Alto.
- it.1 (2026-12-21): revisión (`review`) sobre `e08f26a`: reverificación ✅ (`git diff --stat e08f26a..HEAD -- backend/src backend/pom.xml frontend` vacío); coherencia diseño ↔ código ↔ documentación por lectura sin contradicciones; gate 13 **parcial** (cadena origen → DESIGN → código → tests → REPORT completa, PR ausente: `REV-001` Media). Hallazgos añadidos: `REV-001` (PR sin abrir), `REV-002` (cambios *staged* ajenos al origen, incluido `scripts/jacoco-coverage.py`, ausente en `e08f26a`), `REV-003` (commit `a9af9a2` fuera de estándar/ajeno al origen, ya en `origin`), `REV-004` y `REV-005` (Baja, informativos); se conservan `VAL-001` (Media) y `DEP-001` (Baja); sin Crítico/Alto y sin excepciones (`EXC-n`). Riesgos RSK-001/002 comprobados, RSK-003 residual Baja en comentarios, RSK-004 documentado. **Recomendación: Aprobado con observaciones**, condicionado a abrir la PR y obtener revisión técnica de una persona distinta del autor antes del merge. Ficha G2 completada; "Decisión final" pendiente de la persona.
- G2 (2026-12-21): **Aprobado con observaciones** por la persona responsable (distinta de quien generó el cambio), condicionado a abrir la PR y obtener revisión técnica de una persona distinta del autor antes del merge; se aceptan los aplazamientos de `VAL-001`, `DEP-001`, `REV-004` y `REV-005`.
