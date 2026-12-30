# REPORT-038

<!-- Un solo informe por cambio. Se actualiza en cada iteración (el historial está en git).
     Aprobado = una línea. Solo se detalla lo que falla o lo que no se pudo medir. -->

## Ficha de decisión (G2)

| | |
|---|---|
| **Qué decides** | Si HIST-038 (Deuda técnica de seguridad y calidad: SEC-010, VAL-016, VAL-017, VAL-019) puede cerrarse y mergearse |
| **Por qué lo decides tú** | Decide alguien distinto de quien generó el cambio; el agente solo recomienda |
| **Recomendación del agente** | _(pendiente de verify/review)_ |
| **Verificado (ver Gates)** | _(pendiente de verify/review)_ |
| **Debes mirar tú** | _(pendiente de verify/review)_ |
| **Responde** | `aprobado` · `aprobado con observaciones: …` · `rechazado: …` |
| **Decisión final** | _(la registra el agente tras tu respuesta)_ Responsable · fecha · distinto de quien generó el cambio: Sí/No · decisión |

## Metadatos

Origen: `docs/backlog/HIST-038.md` · Loop: Feature · DESIGN: `docs/design/DESIGN-038.md` / `docs/adr/ADR-030.md` · Rama: `feature/HIST-038-security-quality-debt` · Commit verificado: `ceb7a34` · Iteraciones: dev 1, devops 1, verify 0

## Gates

| # | Gate | Resultado | Fuente / evidencia | Medido en commit |
|---|---|---|---|---|
| 1 | Compila | | | |
| 2 | Pruebas (ejecutadas / fallidas) | | | |
| 3 | Cobertura nuevo-modificado (global: informativa) | | | |
| 4 | Duplicación | | | |
| 5 | Criterios de aceptación | | | |
| 6 | Secretos | | | |
| 7 | Vulnerabilidades críticas | | | |
| 8 | Seguridad de código | | | |
| 9 | Regresión (Bugfix) | n.a. | Feature | |
| 10 | Tests intactos (Refactor) | n.a. | Feature | |
| 11 | Documentación | | | |
| 12 | Operación | ✅ | Estático (sin cambios de despliegue); ver sección Operación | ceb7a34 |
| 13 | Trazabilidad | | | |

## Hallazgos abiertos

| ID | Severidad | Descripción | Acción / etapa de retorno |
|---|---|---|---|

## Riesgos abiertos y excepciones

| ID | Qué | Severidad | Mitigación / justificación | Aprobada por |
|---|---|---|---|---|

## Desviaciones respecto al DESIGN

Ninguna / lista (si alguna cambia una decisión aprobada → reabre G1).

## Trazabilidad y PR

Origen → DESIGN → código → tests → REPORT. PR: número, autor, revisor técnico, ¿distinto del autor?

## Operación (solo si aplica)

Gate 12 cumplido **estáticamente**: el cambio no toca artefactos de despliegue, configuración, dependencias ni variables de entorno, por lo que no hay mediciones nuevas de build, salud, arranque ni recuperación (DESIGN-038, plan fila 5 y "Sin despliegue").

### Comprobaciones estáticas ejecutadas (commit `ceb7a34`)

- **Ficheros cambiados vs base (`902b5c5`):** `python3 scripts/repo-state.py` → 14 ficheros, todos `backend/src/main/java/**` (6), `backend/src/test/java/**` (4, incluidos 2 borrados), `backend/README.md`, `docs/design/DESIGN-038.md`, `docs/adr/ADR-030.md`. `git diff 902b5c5..HEAD -- backend/src backend/README.md` confirma que el diff no incluye `docker-compose.yml`, `backend/Dockerfile`, `backend/.dockerignore`, `backend/src/main/resources/application*.yml`, `.env.example`, `pom.xml`, frontend ni scripts.
- **Artefactos de despliegue intactos (lectura estática del estado actual, sin cambios en el diff):**
  - Versiones fijadas: `docker-compose.yml:5` (`app-house-backend:${APP_IMAGE_TAG:-0.1.0}`), `docker-compose.yml:94` (`app-house-frontend:${APP_FRONTEND_IMAGE_TAG:-0.1.0}`), `docker-compose.yml:133` (`postgres:17.6-alpine@sha256:…`); `backend/Dockerfile:9` y `backend/Dockerfile:28` (imágenes base con tag exacto + digest; sin `latest`).
  - No root: `backend/Dockerfile:60` (`USER 10001:10001`); `docker-compose.yml:78-84` (`read_only`, `cap_drop: ALL`, `no-new-privileges`).
  - Salud, dependencias y recuperación: `docker-compose.yml:69-75` (healthcheck backend + `restart: unless-stopped`), `docker-compose.yml:11-13` y `98-100` (`depends_on` con `condition: service_healthy`), `docker-compose.yml:104-110` (healthcheck nginx + `restart: unless-stopped`), `docker-compose.yml:140-148` (healthcheck postgres).
  - Build reproducible: `backend/Dockerfile:13,31` (`ARG SOURCE_DATE_EPOCH=1798502400`) y `docker-compose.yml:10` (`SOURCE_DATE_EPOCH` por defecto `1798502400`).
  - Variables por entorno: `backend/src/main/resources/application.yml:5-7,19-20,32-33,79-82` usan placeholders `${...}`; `.env.example` mantiene solo nombres y valores vacíos/no sensibles para credenciales (`APP_DB_PASSWORD=`, `GOOGLE_CLIENT_SECRET=`, `APP_MAILBOX_TOKEN_ENCRYPTION_KEY=`, etc.) y tags fijos `0.1.0` (`:21-22`).
- **Secretos en ficheros modificados:** búsqueda con `grep` de patrones de credenciales (`password=`, `secret=`, `api_key=`, `BEGIN … PRIVATE KEY`, `ghp_…`, `AKIA…`) sobre `backend/src` y `backend/README.md`: sin coincidencias de credenciales reales introducidas por el diff. Los literales de prueba de los ficheros modificados son ficticios y sintéticos: `MailboxSettingsTest.java:14-15` (`0123456789abcdef0123456789abcdef`), `MailboxSettingsTest.java:64-70` (`"secret"`), `MailAttachmentDomainModelTest.java` (bytes `{1,2,3}` / `"secret-name.pdf"`), `HttpSessionOAuthStateStoreTest.java` (ids `10L`/`20L`). Sin secretos en el código ni en el README.

### No medido

- No se ejecutaron `time docker build`, `docker compose up -d --wait`, `docker compose ps`, prueba de recuperación ni segundo build sin caché: el DESIGN-038 (fila 5 y "Sin despliegue") no requiere nuevas medidas al no cambiar ningún artefacto de despliegue, dependencia ni variable de entorno. No se estiman cifras.

## Detalle de verificación (solo valores medidos)

_(sección de verify)_

## Historial

- it.1 (2026-12-30): `devops` — Gate 12 ✅ estático: 0 cambios en `docker-compose.yml`, `backend/Dockerfile`, `application*.yml`, `.env.example`, variables de entorno, dependencias ni imágenes; 0 secretos en los ficheros modificados; sin mediciones nuevas de build/salud/arranque (DESIGN-038, fila 5). Sin hallazgos `DEP-` nuevos.
