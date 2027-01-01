# HIST-045: Limpieza de deuda técnica pendiente (VAL-034, DEP-015, DEP-012, SEC-017)

Prioridad: Media. Dependencias: HIST-026, HIST-028, HIST-034, HIST-044.

## Descripción
Cerrar la deuda técnica pendiente de pruebas, operación y calidad detectada en REPORT-044 y reportes anteriores:

- **VAL-034 (Media, REPORT-044):** fallo determinista en `e2e/a11y.spec.ts:477` (`mail filters`, proyecto `mobile-chromium`): `getByText('Facturas').first()` resuelve a un `<span matlistitemtitle>` oculto del menú móvil y falla `toBeVisible()`.
- **DEP-015 (Media, REPORT-044) y DEP-014 (Baja, REPORT-034):** la imagen frontend no es reproducible bit a bit: dos builds con el builder reproducible difieren en la capa `RUN apk upgrade --no-cache` (`frontend/Dockerfile:23-24`). Es una limitación preexistente; el backend ya es reproducible con ADR-029.
- **DEP-012 (Baja, REPORT-026) y VAL-024 (Baja, REPORT-028):** `npm run build:prod` emite un warning de presupuesto de bundle Angular; en la última medición (`REPORT-044`) el bundle inicial es de `563.73 kB` frente al umbral de warning de `500 kB` y el límite de error de `1 MB`.
- **Cierre de Sonar (`SEC-001`/`EXC-001` y `SEC-017`):** `java:S3330` en `SecurityConfiguration.java:121` ya ha sido marcado como falso positivo por la persona y el backend queda con 0 issues abiertos y Quality Gate `OK`; queda revisar el triage de `typescript:S6268` en `app-icons.service.ts:42` (preexistente, usa `bypassSecurityTrustHtml` con SVG constante).

## Alcance
Incluido: corregir el selector de `frontend/e2e/a11y.spec.ts`; documentar en `docs/operations/despliegue.md` la limitación de reproducibilidad de la imagen frontend; ajustar o justificar el presupuesto de bundle en `frontend/angular.json`; registrar en `REPORT-045` el cierre de `java:S3330` y el triage de `typescript:S6268`; actualizar documentación afectada y ejecutar las pruebas y análisis aplicables.

Excluido: cambios funcionales en frontend, API, OpenAPI, modelo de datos o migraciones; cambios en `frontend/Dockerfile`, `backend/Dockerfile` o `docker-compose.yml`; actualizaciones mayores de dependencias (`SEC-015`) y actualizaciones informativas de backend (`shedlock`, `bouncycastle`, `springdoc`); retención/borrado de datos personales de facturas (`RSK-249`/`RSK-253`); reescribir historial de git o modificar reportes históricos; commitear PDFs de `docs/evidence` o datos personales.

## Deuda técnica a resolver

### Frontend: VAL-034
- Corregir el selector de `e2e/a11y.spec.ts:477` para que apunte al contenido principal o al heading de la pantalla y no al `<span matlistitemtitle>` oculto del menú móvil.
- Mantener el resto de pruebas y el comportamiento de la pantalla sin cambios.
- Verificar el test en `mobile-chromium` y la suite E2E aplicable.

### Operación: DEP-015 y DEP-014
- Documentar en `docs/operations/despliegue.md` §6.1 que la imagen frontend no es reproducible bit a bit por la capa `RUN apk upgrade --no-cache`, mientras que el backend sí lo es con el builder reproducible de ADR-029.
- Dejar explícito que la referencia de despliegue sigue siendo el digest de la imagen y que el contenido de la capa Angular y de la configuración Nginx sí coincide entre builds.

### Frontend: DEP-012 y VAL-024
- Decidir en el diseño si se ajusta el umbral `maximumWarning` de `frontend/angular.json` con justificación o si se reduce el bundle inicial.
- Conseguir que `npm run build:prod` termine sin el warning de presupuesto, manteniendo el umbral de error y sin cambios funcionales.

### Cierres de Sonar: SEC-001/EXC-001 y SEC-017
- Dejar constancia en `REPORT-045` de que `java:S3330` fue marcado como `FALSE_POSITIVE` conforme a `EXC-001` (cookie `XSRF-TOKEN` legible por el patrón double-submit), con backend en 0 issues abiertos y Quality Gate `OK`.
- Revisar `typescript:S6268` en `app-icons.service.ts:42`: justificar el triage como falso positivo si se confirma que solo usa `ICON_PATHS` constantes, o refactorizarlo si el diseño lo considera necesario.
- Verificar que no aparecen issues nuevos en los ficheros modificados.

## Criterios de aceptación
1. `npm run lint`, `npm run api:check`, `npm run test:ci` y `npm run build:prod` en `frontend/` pasan; el build de producción no emite el warning de presupuesto.
2. **VAL-034:** `npx playwright test e2e/a11y.spec.ts --project=mobile-chromium -g "mail filters"` pasa y la suite E2E aplicable no deja fallos nuevos.
3. **DEP-015 y DEP-014:** `docs/operations/despliegue.md` documenta la limitación de reproducibilidad de la imagen frontend y su alcance, sin contradecir ADR-004 ni ADR-029.
4. **DEP-012 y VAL-024:** el presupuesto de bundle queda justificado o ajustado y `npm run build:prod` termina sin warning de presupuesto y por debajo del umbral de error.
5. **Sonar:** `REPORT-045` registra el cierre de `java:S3330` y el estado o triage de `typescript:S6268`; backend y frontend tienen Quality Gate `OK` y no se introducen violaciones ni hotspots nuevos en los ficheros modificados.
6. No cambian API, OpenAPI, modelo de datos, migraciones ni comportamiento funcional; `frontend/README.md` y `backend/README.md` se actualizan solo si cambia su contenido afectado.
7. No cambian `Dockerfile`, `docker-compose.yml`, variables de entorno ni dependencias; no se añaden secretos.
8. No se commitean los PDFs de `docs/evidence` ni datos personales; `git status` mantiene esos ficheros fuera de los commits del cambio.