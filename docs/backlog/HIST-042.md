# HIST-042: Parseo de facturas Iberdrola por filas de texto y campos obligatorios

Prioridad: Alta. Dependencias: HIST-040.

## Descripción
El procesador `IBERDROLA_ELECTRICITY_BILL` rechaza facturas válidas de Iberdrola porque el parser depende de cómo PDFBox agrupa los fragmentos de texto y de etiquetas literales. En los PDFs reales:

- `PERIODO DE FACTURACIÓN` y `Nº FACTURA` llegan unidos en un mismo fragmento;
- el importe de `Total` puede llevar espacio duro antes de `€`;
- el IVA aparece como `IVA`, `IVA (*)` o `IVA REDUCIDO (*)`, y algunas facturas tienen dos líneas de IVA;
- hay periodos partidos que generan líneas repetidas y facturas sin algunas líneas opcionales.

Además, el parser debe exigir siempre unos campos mínimos para considerar válida la factura: periodo de facturación, número de factura, `TOTAL IMPORTE FACTURA`, si `ENERGÍA CONSUMIDA` del detalle no aparece se considera 0 por defecto.

### Pasos para reproducir
1. Adjuntar al filtro una factura mensual de Iberdrola con las etiquetas de periodo y número de factura unidas en un mismo fragmento.
2. Ejecutar el filtro con el procesador `IBERDROLA_ELECTRICITY_BILL`.
3. Consultar `lastError` en la ejecución.

### Comportamiento actual
- El parser devuelve `NOT_IBERDROLA_INVOICE` aunque el PDF sea una factura de Iberdrola válida.
- El total de cabecera no se extrae cuando el importe lleva espacio duro.
- Las variantes de etiqueta de IVA no se reconocen o solo se tiene en cuenta una de las líneas.
- No se exige que estén presentes el periodo de facturación ni la línea `ENERGÍA CONSUMIDA`.
- Algunas facturas válidas devuelven `INVOICE_TOTALS_MISMATCH` por no sumar todas las líneas de IVA.

### Comportamiento esperado
- El parser extrae la factura a partir de filas de texto normalizadas y búsqueda por patrones, sin depender de que las etiquetas estén en fragmentos separados ni de que el importe use un espacio normal.
- Se reconocen las variantes de IVA `IVA`, `IVA (*)` e `IVA REDUCIDO (*)`, y se suman todas las líneas de IVA para validar los totales.
- Se admiten periodos partidos con líneas repetidas y la ausencia de líneas opcionales de energía, impuestos o servicios.
- Se exigen siempre periodo de facturación, número de factura, `TOTAL IMPORTE FACTURA`; si falta alguno, la factura no es válida y se devuelve un motivo controlado.
- Si `ENERGÍA CONSUMIDA` del detalle no aparece se considera 0 por defecto
- Se mantienen los motivos de fallo, la idempotencia, la contraseña por filtro y la ausencia de datos sensibles en logs y respuestas.

## Alcance
Incluido: refactorizar el parseo de Iberdrola para trabajar con filas de texto normalizadas y patrones; normalizar espacios duros y texto canónico; extraer cabecera, resumen y detalle con patrones tolerantes; reconocer variantes de IVA y sumar todas sus líneas; permitir periodos partidos y líneas repetidas; exigir los campos obligatorios; pruebas unitarias y de integración; actualizar `backend/README.md`, `docs/api/error-codes.md` si se precisa aclarar el motivo, y el fixture anonimizado si se añade una variante.

Excluido: cambios en frontend, API, OpenAPI, modelo de datos, migraciones, dependencias o variables de entorno; nuevos tipos de línea para descuentos de servicios (se mantienen los 15 tipos existentes y el total de servicios se toma de `TOTAL SERVICIOS Y OTROS CONCEPTOS`); reconocer la factura antigua de derechos de enganche/acceso sin periodo ni energía; OCR; cambios en el procesador Aqualia; facturas cifradas sin contraseña.

## Reglas de extracción y validación

### Texto normalizado
- A partir de las líneas de `PdfBoxDocumentReader`, construir filas de texto normalizadas: sustituir espacios duros, colapsar espacios y generar una versión canónica sin acentos para buscar patrones.
- No depender de que una etiqueta esté al inicio de un fragmento ni de que las etiquetas estén en fragmentos distintos.
- Conservar las coordenadas solo para resolver columnas ambiguas de la cabecera cuando sea necesario.
- El detalle se localiza por sección (`DETALLE DE FACTURA` / `INFORMACIÓN ADICIONAL`) y por patrones de concepto e importe, no por posiciones fijas de columnas.

### Campos obligatorios
- **Periodo de facturación:** fechas de inicio y fin extraídas de `PERIODO DE FACTURACIÓN`; ambas deben estar presentes y ser válidas.
- **Nº Factura:** presente y no vacío.
- **TOTAL IMPORTE FACTURA:** línea de detalle `INVOICE_TOTAL` presente con importe, y total de cabecera presente y coincidente.
- Si falta cualquiera de los campos obligatorios, se devuelve `NOT_IBERDROLA_INVOICE` sin guardar datos parciales.

### Importes e IVA
- Aceptar `IVA`, `IVA (*)` e `IVA REDUCIDO (*)` como líneas `VAT`.
- Sumar todas las líneas de IVA del detalle para validar `SUBTOTAL + suma(IVA) = TOTAL IMPORTE FACTURA`.
- Mantener `INVOICE_TOTALS_MISMATCH` cuando la suma no cuadre o el total de cabecera difiera del total de detalle.
- Admitir líneas repetidas cuando el periodo esté partido (por ejemplo, dos bloques de potencia o dos líneas de financiación del bono social), sin sobrescribirlas.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas; cobertura >= 80 % del código nuevo/modificado (JaCoCo).
2. El parser procesa facturas con etiquetas de periodo y número unidas en un mismo fragmento, importes con espacio duro y líneas de detalle variables sin depender de posiciones fijas.
3. Se reconocen `IVA`, `IVA (*)` e `IVA REDUCIDO (*)`; cuando hay dos líneas de IVA se suman ambas y la validación de totales pasa correctamente.
4. Se admiten periodos partidos con líneas repetidas y facturas sin líneas opcionales de energía, impuestos o servicios.
5. Se exigen periodo de facturación, número de factura, `TOTAL IMPORTE FACTURA`; un PDF sin cualquiera de ellos devuelve `NOT_IBERDROLA_INVOICE` y no guarda datos parciales.
6. Si `ENERGÍA CONSUMIDA` del detalle no aparece se considera que tiene un valor de 0.
7. La validación de totales comprueba `SUBTOTAL + suma(IVA) = TOTAL IMPORTE FACTURA` y total de cabecera = total de detalle; una incoherencia devuelve `INVOICE_TOTALS_MISMATCH`.
8. Se conservan los motivos de fallo, la contraseña por filtro, la idempotencia, el fallo aislado por adjunto y la ausencia de datos sensibles en logs y respuestas.
9. Pruebas: casos con etiquetas combinadas, espacio duro, variantes de IVA, dos líneas de IVA, periodos partidos, líneas opcionales ausentes y campos obligatorios ausentes. El test de regresión falla sin el arreglo y pasa con él; los fixtures son anonimizados y no se commitea ningún PDF con datos personales.
10. No hay cambios de modelo de datos, migraciones, frontend, OpenAPI, dependencias ni variables de entorno. `backend/README.md` queda actualizado con los campos obligatorios y las variantes soportadas.
