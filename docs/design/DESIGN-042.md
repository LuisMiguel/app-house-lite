# DESIGN-042

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Bugfix del parser `IBERDROLA_ELECTRICITY_BILL`: parseo por filas de texto normalizadas y patrones tolerantes, variantes y suma de todas las líneas de IVA, periodos partidos con líneas repetidas, campos obligatorios de periodo/número/`TOTAL IMPORTE FACTURA` y valor 0 por defecto para `ENERGÍA CONSUMIDA`. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Solo `invoices.domain.service.IberdrolaBillParser` (backend): normalización de espacios duros/texto, extracción de cabecera/detalle por filas y patrones sin posiciones fijas, validación de totales con suma de IVA y campos obligatorios; pruebas unitarias/de integración y documentación (`backend/README.md`, `docs/api/error-codes.md`). Sin API, OpenAPI, frontend, modelo de datos, migraciones, dependencias ni variables de entorno. |
| **Riesgos que aceptas** | RSK-258 (Media): el refactor del parser puede alterar casos válidos ya soportados; se mitiga manteniendo las pruebas actuales y el fixture anonimizado. RSK-259 (Media): nuevas variantes no descritas en el PDF real seguirán devolviendo `NOT_IBERDROLA_INVOICE`; se documenta la limitación y no se commitean PDFs reales. |
| **Te señalo** | Sin ADR (refactor interno del parser, sin cambio de contrato ni de modelo). Sin dependencias ni imágenes nuevas (no aplica OSV). Decisión concreta a aprobar: si falta la fila `ENERGÍA CONSUMIDA` en el detalle se considera 0 y el parser emite una línea `ENERGY_CONSUMPTION` con importe 0; no se usa ningún PDF de `docs/evidence` ni `docs/backlog/*.pdf` por contener datos personales. Sin excepciones a estándares previstas. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona responsable (G1, no indicó nombre) · 2026-12-31 · **Aprobado** |

## Metadatos (L)

Origen: `docs/backlog/HIST-042.md` · Loop: Bugfix · Modo: Ligero · PR: _(se abre tras el primer commit de dev)_ · ADR: ninguno · Rama: `bugfix/hist-042-iberdrola-parser` · Fecha: 2026-12-31

## Alcance (L)

Incluido: refactorizar `IberdrolaBillParser` para trabajar con filas de texto normalizadas y patrones; normalizar espacios duros y texto canónico; extraer cabecera, resumen y detalle con patrones tolerantes sin posiciones fijas de columnas; reconocer `IVA`, `IVA (*)` e `IVA REDUCIDO (*)` y sumar todas las líneas de IVA; admitir periodos partidos con líneas repetidas y ausencia de líneas opcionales de energía, impuestos o servicios; exigir periodo de facturación (inicio y fin válidos), número de factura y `TOTAL IMPORTE FACTURA` (línea de detalle con importe y total de cabecera coincidente); `ENERGÍA CONSUMIDA` ausente = 0; pruebas unitarias y de integración; actualizar `backend/README.md`, `docs/api/error-codes.md` y el fixture anonimizado solo si se añade una variante. Excluido: frontend, API, OpenAPI, modelo de datos, migraciones, dependencias, variables de entorno, nuevos tipos de línea (se mantienen los 15), descuentos de servicios, factura antigua de derechos de enganche/acceso sin periodo ni energía, OCR, cambios en el procesador `AQUALIA_WATER_BILL` o su parser, facturas cifradas sin contraseña y commit de PDFs con datos personales (`docs/evidence`, `docs/backlog/*.pdf`).

## Situación actual · Causa raíz (Bugfix) (L)

Reproducción: con el `PdfBoxDocumentReader` actual una factura real de Iberdrola entrega `PERIODO DE FACTURACIÓN` y `Nº FACTURA` unidos en un mismo fragmento, el importe de `Total` con espacio duro (`\u00A0`) antes de `€`, etiquetas de IVA `IVA (*)`/`IVA REDUCIDO (*)` o dos líneas de IVA, y periodos partidos con líneas repetidas. `IberdrolaBillParserTest` no cubre esos casos; el fixture anonimizado existente solo reproduce la variante separada y con espacio normal.

Causas raíz identificadas en `backend/src/main/java/com/apphouse/invoices/domain/service/`:

1. **Dependencia de fragmentos para etiquetas**: `InvoicePdfTextSupport.findLabel` (líneas 187-196) solo reconoce un fragmento que empieza por la etiqueta y `extractValueAfterLabel` (158-185) busca el valor en el mismo fragmento o debajo de esa coordenada. Si `PERIODO DE FACTURA` y `Nº FACTURA` comparten fragmento, `no factura` no se encuentra y `invoiceNumber` queda nulo; el valor del periodo puede capturar la otra etiqueta y no extraer fechas. `IberdrolaBillParser` devuelve `NOT_IBERDROLA_INVOICE` (líneas 60-61 y 77-81).
2. **Espacio duro no tolerado en importes**: `MONEY_IN_TEXT` y `MONEY_FRAGMENT` usan `\\s*` (líneas 31-36), que en Java no incluye `\u00A0`; `lastMoney` y el filtro de importe del detalle trabajan sobre el texto original, así que `65,07\u00A0€` no se reconoce y el total de cabecera o la línea quedan sin importe.
3. **IVA estricto y una sola línea**: `parseDetail` separa izquierda/detalle con la posición fija `x < 200`/`x >= 200` (líneas 217-232), reconoce solo `leftPlain.equals("iva")` (línea 283) y `amountOf` devuelve el primer importe de cada tipo (`findFirst`, 356-362). Las variantes de IVA se ignoran y, con dos líneas de IVA, solo se resta/valida la primera, provocando `INVOICE_TOTALS_MISMATCH`.
4. **Validación de campos obligatorios incompleta**: no se exigen fechas de periodo válidas (solo `invoiceNumber`, `issueDate` y `totalAmount`, líneas 77-81), se exige IVA presente y no se contempla la ausencia de `ENERGÍA CONSUMIDA` como 0; las líneas opcionales ausentes pueden hacer fallar el parseo o dejar el detalle sin valor por defecto.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `backend/src/main/java/com/apphouse/invoices/domain/service/IberdrolaBillParser.java` | Normalizar líneas de entrada (espacio duro → espacio, colapsar espacios) y construir filas con versión canónica sin acentos; localizar secciones y campos por patrones sobre filas buscando la etiqueta en cualquier posición y admitiendo etiquetas unidas; conservar coordenadas solo para bloques/columnas ambiguas de cabecera. Detalle por patrón de concepto e importe (sin umbral fijo de x), incluida la variante de fila con concepto/detalle en el mismo fragmento. Reconocer `IVA`, `IVA (*)` e `IVA REDUCIDO (*)` y sumar todos los importes `VAT` del detalle. Mantener todas las líneas repetidas (potencia, bono social, etc.) sin sobrescribirlas. Exigir periodo inicio/fin válidos, número de factura, línea `INVOICE_TOTAL` con importe y total de cabecera; si falta cualquiera, `NOT_IBERDROLA_INVOICE` sin datos parciales. Si falta `ENERGÍA CONSUMIDA`, emitir una línea `ENERGY_CONSUMPTION` con importe 0. Mantener `INVOICE_TOTALS_MISMATCH` cuando `SUBTOTAL + suma(IVA) != TOTAL IMPORTE FACTURA` o el total de cabecera no coincide. Sin cambios en `AqualiaBillParser` ni en `InvoicePdfTextSupport` (o solo helpers aditivos que no alteren Aqualia). |
| `backend/src/test/java/com/apphouse/invoices/domain/service/IberdrolaBillParserTest.java` | Casos de regresión y aceptación: etiquetas de periodo/número unidas en un fragmento; importe con espacio duro; `IVA`, `IVA (*)`, `IVA REDUCIDO (*)`; dos líneas de IVA sumadas (total válido) y descuadre; periodo partido con líneas repetidas; ausencia de líneas opcionales y de `ENERGÍA CONSUMIDA` (importe 0); falta de periodo (inicio o fin), número, línea `TOTAL IMPORTE FACTURA` y total de cabecera → `NOT_IBERDROLA_INVOICE`; totales incoherentes → `INVOICE_TOTALS_MISMATCH`. Mantener todas las pruebas actuales. |
| `backend/src/test/.../PdfBoxDocumentReaderTest.java` o `InvoiceProcessingIntegrationTest.java` | Prueba de integración con el fixture anonimizado o una variante generada/modificada por código (sin datos personales) que cubra al menos una etiqueta combinada/variante de IVA y el procesado completo; no se commitea ningún PDF real. |
| `backend/README.md` y `docs/api/error-codes.md` | Documentar reglas de extracción (filas normalizadas/patrones), variantes de IVA y suma de líneas, campos obligatorios, `ENERGÍA CONSUMIDA` = 0 por defecto, líneas repetidas/opcionales y aclarar `NOT_IBERDROLA_INVOICE`/`INVOICE_TOTALS_MISMATCH` sin cambiar códigos estables. |

APIs: sin cambios · Modelo de datos: sin cambios · Migraciones: sin cambios · Dependencias/variables de entorno: sin cambios · Fixture: solo el anonimizado existente o una variante anonimizada generada por código.

## Escalado (L, Bugfix/Refactor)

API pública: No · Modelo de datos: No · Seguridad: No (se mantiene la ausencia de datos sensibles en logs y respuestas) · Más de un módulo: No (solo dominio `invoices` y documentación) · Merece ADR: No. **Se mantiene Modo Ligero.**

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-258 | El refactor de extracción por filas/patrones puede alterar la extracción de facturas actualmente válidas (cabecera, resumen, 15 líneas y totales). | Media | Mantener sin cambios las pruebas actuales y el fixture anonimizado; ejecutar `mvn verify`; no modificar `AqualiaBillParser` ni helpers compartidos de forma incompatible; comparar los 15 tipos de línea y totales en las pruebas de regresión. |
| RSK-259 | Variantes reales no descritas (nuevas etiquetas, formatos o estructuras) sigan devolviendo `NOT_IBERDROLA_INVOICE` o importes no reconocidos. | Media | Patrones tolerantes a acentos/mayúsculas/espacios duros/etiquetas unidas; documentar limitaciones y no commitear PDFs reales; pruebas con todos los casos del backlog. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | TANDA |
|---|---|---|---|
| 1 | Refactorizar `IberdrolaBillParser` (filas normalizadas y patrones: cabecera/resumen/detalle, variantes y suma de IVA, líneas repetidas/opcionales, campos obligatorios y `ENERGÍA CONSUMIDA` = 0) y actualizar/ampliar `IberdrolaBillParserTest` con el test de regresión y todos los criterios de aceptación. | Backend | 1 |
| 2 | Añadir prueba de integración con variante anonimizada/generada por código (sin PDFs reales) y verificar que las pruebas de Iberdrola, Aqualia, PDFBox y procesado existentes siguen pasando; cobertura ≥ 80 % del código nuevo/modificado. | Backend | 1 |
| 3 | Actualizar `backend/README.md` y `docs/api/error-codes.md` con las reglas de extracción, campos obligatorios, variantes de IVA y motivos estables. | Backend | 1 |

Etapas: dev ✔ · devops: No (sin cambios en config, Docker, scripts, dependencias ni variables de entorno) · verify ✔ · review ✔. Sin despliegue: `devops` no aplica y no hay medidas de imagen/salud que realizar.

---

## Adenda 2026-12-31 · Iteración 2 (bugfix de etiquetas de procesador sin traducir)

Origen confirmado por la persona: `docs/backlog/HIST-042.md` (se mantiene el ID). Esta iteración amplía el alcance originalmente excluido en HIST-042 (frontend) por petición expresa de la persona: en la pantalla de Filtros de correo las etiquetas de los procesadores se muestran como códigos crudos sin traducir.

### Ficha de aprobación (G1 · iteración 2)

| | |
|---|---|
| **Qué apruebas** | Bugfix frontend para mostrar los procesadores del catálogo con etiquetas traducidas (`es`/`en`) en el desplegable del formulario y en tabla/tarjetas del listado de Filtros de correo, manteniendo el código como valor enviado a la API y el fallback al código crudo para procesadores desconocidos. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño y esta iteración amplía el alcance excluido de HIST-042 (frontend); tras tu respuesta se construye hasta G2 sin parar. |
| **Qué cambia** | Solo frontend `mail-filters` y sus textos/pruebas: helper de etiqueta de procesador en `mail-filter.ts`, uso en `mail-filters-page.component.ts` y `mail-filter-form-dialog.component.ts`, claves `mailFilters.processors.*` en `public/i18n/{es,en}/mail-filters.json`, catálogo/mock de traducciones y `frontend/README.md`. Sin cambios de API, backend, OpenAPI, modelo, migraciones, dependencias ni variables de entorno. |
| **Riesgos que aceptas** | RSK-260 (Baja): un procesador futuro sin clave i18n se mostrará con su código crudo; mitigado con fallback explícito y documentado. RSK-261 (Baja): los códigos de prueba desconocidos siguen mostrándose como código; es el comportamiento esperado. |
| **Te señalo** | Sin ADR (cambio de presentación/i18n en un componente existente). Sin dependencias ni imágenes nuevas (no aplica OSV). Se amplía el alcance de HIST-042 para incluir frontend `mail-filters` solo en estas etiquetas; se mantiene el resto excluido. Sin excepciones a estándares previstas. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona responsable (G1 iteración 2, no indicó nombre) · 2026-12-31 · **Aprobado** |

### Alcance (iteración 2)

Incluido: traducir en `es` y `en` las etiquetas de los procesadores reales `IBERDROLA_ELECTRICITY_BILL` y `AQUALIA_WATER_BILL`; aplicarlas en el selector de procesador del formulario y en la columna/tarjeta de procesador del listado; conservar `processorCode` como valor de formulario y payload; fallback al código crudo si el procesador no es conocido y al texto vacío `mailFilters.values.empty` si no hay código; actualizar pruebas unitarias, catálogo de traducciones, mock de pruebas, pruebas e2e si aplica y `frontend/README.md`. Excluido: backend, API, OpenAPI, modelo, migraciones, dependencias, variables de entorno, otras pantallas, cambios en el catálogo de módulos y renombrado de códigos estables de procesador.

### Situación actual · Causa raíz (iteración 2)

- `mail-filter-form-dialog.component.ts` (líneas 346-348) pinta `{{ processor }}` con el código crudo en `<mat-option [value]="processor">`.
- `mail-filters-page.component.ts` (`processorLabel`, líneas 766-770) devuelve `filter.processorCode` sin traducción en la tabla y las tarjetas.
- `frontend/public/i18n/{es,en}/mail-filters.json` no contiene claves para los códigos de procesador (`IBERDROLA_ELECTRICITY_BILL`, `AQUALIA_WATER_BILL`); el backend solo expone `code` en `GET /api/v1/mail-filters/processors` (`ProcessorResponse`). Las pruebas usaban códigos ficticios, por lo que no se detectó.
- Reproducción: con un filtro que usa `IBERDROLA_ELECTRICITY_BILL` o `AQUALIA_WATER_BILL`, la tabla/tarjetas y el desplegable del formulario muestran el código en mayúsculas con guiones bajos en lugar de una etiqueta legible en el idioma activo.

### Escalado (iteración 2)

API pública: No · Modelo de datos: No · Seguridad: No · Más de un módulo: No (solo frontend `mail-filters` y documentación) · Merece ADR: No. **Se mantiene Modo Ligero.**

### Componentes afectados (iteración 2)

| Elemento | Cambio |
|---|---|
| `frontend/src/app/features/mail-filters/mail-filter.ts` | Helper puro de clave de etiqueta para códigos de procesador conocidos (`IBERDROLA_ELECTRICITY_BILL`, `AQUALIA_WATER_BILL`), devolviendo `mailFilters.processors.<CODE>`; `null` para desconocidos/vacíos. |
| `frontend/src/app/features/mail-filters/mail-filters-page.component.ts` | `processorLabel` traduce el código conocido con `TranslocoService`; desconocido → código crudo; vacío → `mailFilters.values.empty`. |
| `frontend/src/app/features/mail-filters/mail-filter-form-dialog.component.ts` | Inyecta `TranslocoService`; el texto de cada `mat-option` usa la etiqueta traducida manteniendo `[value]="processor"` y la validación/payload con el código. |
| `frontend/public/i18n/{es,en}/mail-filters.json` | Nuevo bloque `mailFilters.processors` con `IBERDROLA_ELECTRICITY_BILL` y `AQUALIA_WATER_BILL` en ambos idiomas. |
| `frontend/src/app/core/i18n/translation-catalog.spec.ts`, `frontend/src/testing/transloco-testing.ts` | Claves nuevas en el catálogo y traducciones del mock de pruebas. |
| `frontend/src/app/features/mail-filters/*.spec.ts`, `frontend/e2e/mail-filters.spec.ts` | Pruebas de helper, listado (tabla/tarjetas con etiqueta traducida y fallback), formulario (opción traducida y payload con código), catálogo i18n y e2e si aplica. |
| `frontend/README.md` | Documentar las etiquetas traducidas de procesadores, el fallback al código crudo y la ampliación de alcance de la iteración. |

APIs: sin cambios · Modelo/migraciones: sin cambios · Dependencias/entorno: sin cambios.

### Riesgos (iteración 2)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-260 | Un procesador nuevo sin clave i18n se muestre con su código crudo. | Baja | Fallback explícito al código crudo; helper y prueba que cubren desconocidos; documentado en README. |
| RSK-261 | Los códigos de prueba existentes (`EXAMPLE_LIGHT_INVOICE`, `NOOP`, etc.) sigan viéndose como código crudo y confundan una prueba manual. | Baja | Es el comportamiento esperado para desconocidos; las pruebas nuevas usan los códigos reales y verifican la etiqueta traducida. |

### Plan y etapas (iteración 2)

| # | Tarea | Backend/Frontend | TANDA |
|---|---|---|---|
| 1 | Helper de etiqueta de procesador, claves i18n `es`/`en`, actualización de `mail-filters-page` y `mail-filter-form-dialog`, catálogo/mock de traducciones. | Frontend | 1 |
| 2 | Pruebas unitarias de helper, listado y formulario (etiqueta traducida, fallback, valor de payload con código) y prueba e2e de filtros si aplica; `npm run verify` en verde y cobertura ≥ 80 % del código nuevo/modificado. | Frontend | 1 |
| 3 | Actualizar `frontend/README.md` con el comportamiento de traducción de procesadores y la ampliación de alcance. | Frontend | 1 |

Etapas: dev ✔ · devops: No (sin cambios en config, Docker, scripts, dependencias ni variables de entorno) · verify ✔ · review ✔. Sin despliegue: `devops` no aplica.

