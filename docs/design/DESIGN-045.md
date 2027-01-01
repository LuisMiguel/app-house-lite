# DESIGN-045

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Cerrar la deuda técnica pendiente de HIST-045 sin cambios funcionales: corregir el selector E2E de `mail filters` (VAL-034), ajustar justificadamente el presupuesto de bundle a `600 kB` manteniendo el error en `1 MB` (DEP-012/VAL-024), documentar la limitación de reproducibilidad bit a bit de la imagen frontend (DEP-015/DEP-014) y registrar en `REPORT-045` el triage Sonar de `java:S3330` (conforme a `EXC-001`) y de `typescript:S6268` (falso positivo por SVG constante). |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Solo `frontend/e2e/a11y.spec.ts`, `frontend/angular.json`, `frontend/README.md` (nota de presupuestos) y `docs/operations/despliegue.md` §6.1; `REPORT-045` se escribe en las etapas de verificación/revisión. Sin cambios en `backend/`, `src/app/`, API/OpenAPI, modelo de datos, migraciones, Dockerfile, compose, CI ni dependencias. |
| **Riesgos que aceptas** | `RSK-268` (Baja): el nuevo umbral `600 kB` puede retrasar el aviso ante crecimiento futuro; se mantiene el error en `1 MB` y se revisa cuando el bundle lo roce. `RSK-269` (Baja): el selector acotado a `<main>` debe pasar en `desktop-chromium` y `mobile-chromium`. `RSK-270` (Baja): el triage `FALSE_POSITIVE` de `typescript:S6268` depende de que `ICON_PATHS` siga siendo constante. `RSK-271` (Baja): commit accidental de PDFs/datos personales de `docs/evidence` o `utils/` sin seguimiento. |
| **Te señalo** | Sin ADR nuevo: la decisión respeta ADR-004 y ADR-029 sin cambiarlas. Sin cambios de versiones de dependencias o imágenes → OSV no aplica. No se prevén excepciones nuevas; `EXC-001` ya aprobada se invoca para el cierre de `java:S3330`. El triage `FALSE_POSITIVE` de `typescript:S6268` lo ejecuta `verify` en Sonar tras confirmar por código que el SVG solo usa literales constantes. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | La persona que responde a G1 · 2027-01-01 · **Aprobado** |

## Metadatos (L)

Origen: `docs/backlog/HIST-045.md` · Loop: Feature · Modo: Completo · PR: se abrirá tras el primer commit de `dev` · ADR: ninguno · Fecha: 2027-01-01

Definition of Ready: origen registrado, alcance incluido/excluido y 8 criterios de aceptación explícitos; dependencias `HIST-026`, `HIST-028`, `HIST-034` e `HIST-044` cerradas e integradas en `master` (`DESIGN-0{26,28,34,44}.md` y `REPORT-0{26,28,34,44}.md` presentes); prioridad Media. Sin bloqueos de Ready.

## Alcance (L)

Incluido: corregir el selector de `frontend/e2e/a11y.spec.ts:477` para la pantalla `mail filters`; ajustar y justificar el presupuesto `initial.maximumWarning` de `frontend/angular.json` y documentar los umbrales en `frontend/README.md`; documentar en `docs/operations/despliegue.md` §6.1 la limitación de reproducibilidad de la imagen frontend; registrar en `REPORT-045` el cierre de `java:S3330` (`EXC-001`), el triage de `typescript:S6268` y el estado de las Quality Gates; actualizar la documentación afectada y ejecutar las pruebas y análisis aplicables.

Excluido: cambios funcionales en frontend, API, OpenAPI, modelo de datos o migraciones; cambios en `frontend/Dockerfile`, `backend/Dockerfile`, `docker-compose.yml`, CI, variables de entorno o dependencias; actualizaciones de dependencias (`SEC-015` y otras informativas); retención/borrado de datos personales de facturas (`RSK-249`/`RSK-253`); reescribir historial de git o reportes históricos; commitear los PDFs de `docs/evidence`, `docs/backlog/aqualia.pdf` ni `utils/`.

## Situación actual · Línea base (L)

Medido en `REPORT-044` (2027-01-01):

- **VAL-034 (Media):** `npx playwright test e2e/a11y.spec.ts --project=mobile-chromium -g "mail filters"` falla determinista en `frontend/e2e/a11y.spec.ts:477`: `page.getByText('Facturas').first()` resuelve al `<span matListItemTitle>` oculto del menú lateral móvil (ítem «Facturas» del módulo `invoices`), no a la tarjeta del filtro «Facturas» del contenido principal, y `toBeVisible()` falla (`Received: hidden`). El menú y el contenido conviven en el layout autenticado (`main-layout.component.ts:68-82`, único `<main>` de la aplicación); las rutas públicas (`login`, `forbidden`, `not-found`) no usan ese layout.
- **DEP-015 (Media) / DEP-014 (Baja):** dos builds `--no-cache` con builder `docker-container`, `SOURCE_DATE_EPOCH=1798502400` y `rewrite-timestamp=true` de la imagen frontend difieren en el `image ID` (`d51205d0…` vs `cdc1d0d5…`) por la capa `RUN apk upgrade --no-cache` (`frontend/Dockerfile:23-24`), que depende del repositorio Alpine vigente; las capas del `dist` Angular y de configuración Nginx coinciden (mismos digests) y el tamaño es el mismo (`63934433` bytes). El backend sí es reproducible bit a bit con el builder de ADR-029.
- **DEP-012 (Baja) / VAL-024 (Baja):** `npm run build:prod` en `frontend/` emite el warning de presupuesto `initial`: `563,73 kB` frente a `maximumWarning` `500 kB` (exceso `63,73 kB`); `maximumError` está en `1 MB` y no se alcanza. El warning es informativo y no rompe el build, pero impide cumplir el criterio 1/4 de HIST-045.
- **Sonar (SEC-001/`EXC-001`, SEC-017):** backend con `java:S3330` en `SecurityConfiguration.java:121` marcado como `FALSE_POSITIVE` por la persona conforme a `EXC-001` (cookie `XSRF-TOKEN` legible por el patrón double-submit), 0 issues abiertos y Quality Gate `OK` según el backlog. Frontend con `typescript:S6268` (`BLOCKER`, `app-icons.service.ts:42`, preexistente) abierto: `AppIconsService` registra iconos con `MatIconRegistry.addSvgIconLiteral` y `DomSanitizer.bypassSecurityTrustHtml` sobre SVG generado exclusivamente a partir de `ICON_PATHS` (constante `Readonly<Record<string, string>>` de rutas literales, sin entrada de usuario); Quality Gate `OK` en `REPORT-044` con `violations=1`.
- Árbol de trabajo con ficheros sin seguimiento ajenos (`docs/backlog/aqualia.pdf`, `docs/evidence/*.pdf`, `utils/`); no deben entrar en los commits del cambio.

## Solución (Completo)

### 1. Frontend · selector E2E de `mail filters` (VAL-034, CA2)

- En `frontend/e2e/a11y.spec.ts`, añadir a la interfaz `Screen` un campo opcional `readyInMain?: boolean` y fijarlo a `true` solo en la entrada `mail filters`; el resto de pantallas queda sin cambios.
- En la aserción de la línea 477, cuando `screen.readyInMain` sea verdadero, localizar el texto listo dentro del contenido principal: `page.getByRole('main').getByText(screen.readyText).first()`; en el resto, mantener `page.getByText(screen.readyText).first()`. La comprobación del heading (`page.getByRole('heading', { name: screen.heading, exact: true })`) y el análisis axe no cambian.
- No tocar componentes, plantillas, traducciones ni el comportamiento de la pantalla `mail filters`. La corrección es solo del selector del test.
- Verificación: `npx playwright test e2e/a11y.spec.ts --project=mobile-chromium -g "mail filters"` pasa; la spec de accesibilidad aplicable en ambos proyectos (`desktop-chromium` y `mobile-chromium`) no deja fallos nuevos. `dev` ejecuta la prueba dirigida; `verify` confirma el resultado y la suite E2E aplicable si el entorno lo permite.

### 2. Frontend · presupuesto de bundle (DEP-012 / VAL-024, CA1 y CA4)

- Se elige **ajustar el presupuesto con justificación** en lugar de reducir el bundle inicial: reducir por debajo de `500 kB` exigiría refactorizar carga diferida/dependencias de la aplicación, fuera del alcance aprobado y con riesgo funcional, mientras que el warning es informativo y el error (`1 MB`) no se alcanza.
- En `frontend/angular.json`, configuración `production.budgets`: cambiar solo `initial.maximumWarning` de `500kB` a `600kB`; mantener `initial.maximumError` en `1MB` y `anyComponentStyle` (`4kB`/`8kB`) sin cambios.
- Justificación del valor: el build medido en `REPORT-044` da `563,73 kB` iniciales con Angular 21 + Angular Material 21 + Transloco; `600 kB` deja un margen del 6,4 % sobre esa medición, evita el falso positivo sin ocultar crecimientos relevantes y conserva el límite duro de `1 MB`.
- Documentar en `frontend/README.md` §Scripts (`npm run build:prod`) los umbrales vigentes (`initial`: warning `600 kB`, error `1 MB`) y la razón del ajuste; sin otros cambios en el README.
- Verificación: `npm run build:prod` en `frontend/` termina sin warning de presupuesto y con el bundle inicial por debajo de `1 MB`; `npm run lint`, `npm run api:check` y `npm run test:ci` pasan.

### 3. Operación · reproducibilidad de la imagen frontend (DEP-015 / DEP-014, CA3)

- Actualizar `docs/operations/despliegue.md` §6.1 (sección de construcción reproducible) añadiendo la limitación de la imagen frontend: la capa `RUN apk upgrade --no-cache` de `frontend/Dockerfile:23-24` toma el repositorio Alpine vigente y hace que dos builds `--no-cache` con el mismo estado del repositorio puedan diferir en `image ID`/digest de esa capa (evidencia de `REPORT-044`: `d51205d0…` vs `cdc1d0d5…`, mismo tamaño `63934433` bytes y mismas capas del `dist` Angular y de configuración Nginx).
- Dejar explícito que el backend sí es reproducible bit a bit con el builder de ADR-029, que la referencia de despliegue sigue siendo el digest de la imagen (ADR-004/ADR-029) y que el contenido de la capa Angular y de la configuración Nginx sí coincide entre builds. Mantener la redacción sin contradecir ADR-004 ni ADR-029 y sin proponer cambios en `frontend/Dockerfile`/Compose.
- No se requiere cambiar `frontend/README.md` §Despliegue: no afirma reproducibilidad bit a bit de la imagen frontend y remite a `docs/operations/despliegue.md`.

### 4. Cierres Sonar (SEC-001/`EXC-001` y SEC-017, CA5)

- `verify` confirma en Sonar (MCP `sonarqube`) el estado del backend: `java:S3330` en `SecurityConfiguration.java:121` en estado `FALSE_POSITIVE` conforme a `EXC-001`, 0 issues abiertos y Quality Gate `OK`; lo registra en `REPORT-045` con la fecha y la justificación de `EXC-001` (cookie `XSRF-TOKEN` legible por el patrón double-submit).
- `verify` revisa `frontend/src/app/core/icons/app-icons.service.ts`: confirma que `ICON_PATHS` es una constante de rutas SVG literales y que `bypassSecurityTrustHtml` solo recibe el SVG construido con esas rutas. Con esa evidencia, marca `typescript:S6268` como `FALSE_POSITIVE` en Sonar mediante MCP `sonarqube` (`change_sonar_issue_status`) con la justificación «SVG constante generado a partir de `ICON_PATHS`; sin entrada de usuario ni HTML externo; `MatIconRegistry.addSvgIconLiteral` exige `SafeHtml`» y referencia a `HIST-045`/`DESIGN-045`.
- Si la herramienta MCP no permite cambiar el estado o el análisis vigente no refleja el cambio, `verify` documenta el estado real y el triage justificado en `REPORT-045` y lo devuelve como pendiente de persona, sin afirmar un cierre no medido.
- `verify` comprueba las Quality Gates de backend y frontend tras los análisis correspondientes y que no aparecen issues ni hotspots nuevos en los ficheros modificados por este cambio. No se modifica ningún código de `src/app` ni de backend.

### 5. Sin cambios fuera de alcance

- No cambian API, OpenAPI (`docs/api/openapi.json`), DTOs, modelo de datos, migraciones, comportamiento funcional, `backend/`, `src/app/`, `Dockerfile`, `docker-compose.yml`, CI, `.env.example` ni dependencias. No se añaden secretos.
- `backend/README.md` no cambia; `frontend/README.md` solo incorpora la nota de presupuestos del apartado 2.
- Los PDFs de `docs/evidence`, `docs/backlog/aqualia.pdf` y `utils/` permanecen fuera de los commits del cambio.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `frontend/e2e/a11y.spec.ts` | Campo opcional `readyInMain` en `Screen` y aserción de texto listo acotada a `<main>` para `mail filters` (VAL-034) |
| `frontend/angular.json` | `production.budgets.initial.maximumWarning` `500kB` → `600kB`; sin cambios en `maximumError` ni `anyComponentStyle` (DEP-012/VAL-024) |
| `frontend/README.md` | Nota en §Scripts con los umbrales de presupuesto y su justificación |
| `docs/operations/despliegue.md` | Ampliación de §6.1 con la limitación de reproducibilidad de la imagen frontend, alcance y referencia por digest (DEP-015/DEP-014) |
| `docs/reports/REPORT-045.md` | Evidencias de gates, cierres Sonar, secciones de Operación, Verificación y Revisión (lo escriben `devops`, `verify` y `review`) |

Sin cambios en: API REST, OpenAPI, DTOs, modelo de datos, migraciones, `backend/`, `frontend/src/`, `frontend/package.json`, `frontend/package-lock.json`, `frontend/Dockerfile`, `backend/Dockerfile`, `docker-compose.yml`, CI, `.env.example` ni variables de entorno.

## Modo y escalado (cinco condiciones evaluadas)

- API pública: **No** · Modelo de datos: **No** · Seguridad: **No** (no cambia la política ni la superficie de seguridad; solo se documenta el triage de un hallazgo preexistente y se confirma un cierre ya aprobado en `EXC-001`) · Más de un módulo: **No** (solo E2E/configuración del frontend y documentación de operación) · Merece ADR: **No** (respeta ADR-004 y ADR-029 sin modificarlas).
- Loop declarado: Feature → **Modo Completo** (es el mínimo para Feature; ninguna condición de escalado cambia el modo).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-268 | El umbral `600 kB` retrase el aviso ante crecimiento futuro del bundle | Baja | Mantener `maximumError` en `1 MB`; documentar el valor y el margen actual (`563,73 kB`); revisar el presupuesto si el bundle se acerca al umbral |
| RSK-269 | El selector acotado a `<main>` siga resolviendo a un elemento incorrecto u oculto en `mobile-chromium` | Baja | Ejecutar la prueba dirigida y la spec de accesibilidad aplicable en `desktop-chromium` y `mobile-chromium`; no modificar la pantalla `mail filters` |
| RSK-270 | El triage `FALSE_POSITIVE` de `typescript:S6268` oculte un riesgo si en el futuro se pasara entrada dinámica a `bypassSecurityTrustHtml` | Baja | Confirmar por lectura que `ICON_PATHS` es constante y solo se construye SVG con literales; dejar la justificación en `REPORT-045` y no cambiar `AppIconsService` |
| RSK-271 | Commit accidental de PDFs de `docs/evidence`, `docs/backlog/aqualia.pdf` o `utils/` sin seguimiento | Baja | `stage` selectivo de los ficheros del alcance y comprobación del estado del repositorio antes de cada commit (CA8) |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Etapa | Tanda |
|---|---|---|---|---|
| 1 | Corregir `frontend/e2e/a11y.spec.ts` (`readyInMain` y selector de texto listo dentro de `<main>` para `mail filters`); ejecutar la prueba dirigida en `mobile-chromium` y la spec aplicable en ambos proyectos | Frontend | dev | 1 |
| 2 | Ajustar `frontend/angular.json` (`initial.maximumWarning` a `600kB`, mantener `maximumError` `1MB`), actualizar la nota de presupuestos en `frontend/README.md` §Scripts y ejecutar `lint`, `api:check`, `test:ci` y `build:prod` en `frontend/` | Frontend | dev | 1 |
| 3 | Documentar en `docs/operations/despliegue.md` §6.1 la limitación de reproducibilidad de la imagen frontend (DEP-015/DEP-014) conforme a ADR-004 y ADR-029 | — (documentación de operación) | dev | 1 |
| 4 | Revisar la nota de `docs/operations/despliegue.md` §6.1 frente a ADR-004/ADR-029 y las mediciones de `REPORT-044`; confirmar que no cambian Dockerfile, Compose, CI ni variables de entorno, y que no hay secretos en los ficheros modificados; registrar la sección de Operación en `REPORT-045` | — | devops | devops |
| 5 | Ejecutar gates 1-8 y 11-12 aplicables, Playwright aplicable y análisis Sonar; confirmar `java:S3330` `FALSE_POSITIVE`/backend 0 issues/QG `OK`, marcar `typescript:S6268` como `FALSE_POSITIVE` justificado (o documentar su estado real) y registrar evidencias y CA en `REPORT-045` | — | verify | verify |
| 6 | Auditar coherencia DESIGN ↔ cambio ↔ REPORT, trazabilidad y estados finales de Sonar; preparar ficha de decisión G2 en `REPORT-045` | — | review | review |

Etapas: dev ✔ · devops: **Sí** (Feature siempre; no cambian artefactos de despliegue, así que no requiere rebuild en `dind`: valida la documentación de operación, el diff vacío de Dockerfile/compose/CI/env y la ausencia de secretos) · verify ✔ · review ✔.

Si hay despliegue, qué mide devops: al no cambiar `Dockerfile`, `docker-compose.yml`, CI ni variables de entorno, no hay imágenes nuevas que medir; `devops` comprueba que el diff de artefactos de despliegue está vacío, que `docs/operations/despliegue.md` §6.1 no contradice ADR-004/ADR-029 y recoge la limitación de la capa `apk` frontend, y que no hay secretos en los ficheros modificados. Si detecta cualquier cambio real en artefactos de despliegue, lo devuelve como hallazgo antes de `verify`.

## Trazabilidad

- Origen: `docs/backlog/HIST-045.md` (VAL-034, DEP-015, DEP-014, DEP-012, VAL-024, SEC-001/EXC-001, SEC-017).
- Criterios: CA1 → tareas 2 y 5; CA2 → tareas 1 y 5; CA3 → tareas 3, 4 y 5; CA4 → tareas 2 y 5; CA5 → tareas 4, 5 y 6; CA6 → tareas 1-3 y 5; CA7 → tareas 2-4 y 5; CA8 → tarea 5 y commits selectivos de `dev`.
- Referencias: `REPORT-044.md` (mediciones base y hallazgos VAL-034/DEP-015/DEP-012/VAL-024/SEC-017), `ADR-004.md`, `ADR-029.md`, `REPORT-010.md` (`EXC-001`), `docs/operations/despliegue.md` §6.1.
