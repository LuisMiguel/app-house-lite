# HIST-043: Parseo de facturas Aqualia con cabeceras de conceptos combinadas

Prioridad: Alta. Dependencias: HIST-040, HIST-041, HIST-042.

## Descripción
El procesador `AQUALIA_WATER_BILL` rechaza facturas válidas de Aqualia porque el parser depende de que PDFBox entregue por separado las etiquetas de las columnas de la tabla de conceptos.

En los PDFs reales, la cabecera de cada sección de conceptos llega como un único fragmento:

```text
Base Imponible Importe I .V.A. Importe Total
```

`AqualiaBillParser.parseColumns` espera fragmentos distintos para `Base Imponible`, `Importe I.V.A.` e `Importe Total`. Solo reconoce `base`; `vat` y `total` quedan sin posición y se lanza `Missing concept columns`, que `parse` convierte en `NOT_AQUALIA_INVOICE`. El fallback actual solo infiere `Importe Total` cuando `Importe I.V.A.` existe por separado, por lo que no cubre este caso.

### Pasos para reproducir
1. Adjuntar al filtro una factura de Aqualia cuyo desglose de conceptos esté en la página 2.
2. Ejecutar el filtro con el procesador `AQUALIA_WATER_BILL`.
3. Consultar `lastError` en la ejecución.

### Comportamiento actual
- El parser devuelve `NOT_AQUALIA_INVOICE` aunque el PDF sea una factura de Aqualia válida.
- El error interno es `Missing concept columns` en `AqualiaBillParser.parseColumns`.
- Las dos cabeceras de conceptos del documento se ven afectadas: la del agua y la de basura.

### Comportamiento esperado
- El parser reconoce las columnas `Base Imponible`, `Importe I.V.A.` e `Importe Total` aunque lleguen unidas en un mismo fragmento.
- Se reconstruyen las posiciones de las columnas faltantes a partir de las filas de datos de la sección, sin depender de coordenadas fijas.
- La factura del agua y la de basura se extraen completas, con sus conceptos, impuestos y totales coherentes.
- Se conservan los motivos de fallo, la idempotencia, la contraseña por filtro y la ausencia de datos sensibles en logs y respuestas.

## Alcance
Incluido: adaptar `AqualiaBillParser` para detectar cabeceras de conceptos con rótulos combinados; normalizar el texto de las filas para localizar los rótulos; reconstruir las columnas de `base`, `vat` y `total` cuando falten posiciones; mantener el resto de columnas y reglas de extracción; pruebas unitarias y de integración; actualizar `backend/README.md` si se documenta alguna limitación nueva.

Excluido: cambios en frontend, API, OpenAPI, modelo de datos, migraciones, dependencias o variables de entorno; nuevos motivos de fallo; cambios en las reglas de negocio, validación de totales, bloques de consumo, contraseña por filtro o procesador `IBERDROLA_ELECTRICITY_BILL`; OCR; cambios en el formato de la factura de Aqualia; almacenar datos personales adicionales; convertir toda la factura a texto plano eliminando las coordenadas.

## Reglas de extracción

### Texto normalizado para cabeceras
- A partir de las líneas de `PdfBoxDocumentReader`, normalizar espacios (incluidos espacios duros), colapsar espacios y generar una versión canónica sin acentos para buscar patrones.
- Localizar los rótulos de columna por patrones dentro de un fragmento, aunque no estén al inicio y aunque compartan fragmento con otros rótulos.
- Mantener el enfoque híbrido: las coordenadas se conservan para asignar valores a columnas, porque las filas de conceptos tienen columnas opcionales.

### Columnas de la tabla de conceptos
- Reconocer `m3 fac`, `importe`, `% i.v.a.`, `tipo i.v.a.`, `base imponible`, `importe i.v.a.` e `importe total` por texto normalizado.
- Si una o varias posiciones de columna no están disponibles porque los rótulos llegaron combinados, inferirlas a partir de las posiciones de los valores numéricos de las filas de datos de la sección.
- La inferencia debe respetar las columnas ya conocidas y el orden de columnas del documento; si no se pueden determinar las columnas necesarias, mantener el fallo controlado `NOT_AQUALIA_INVOICE`.
- Aplicar la misma lógica a las dos secciones de conceptos: factura del agua y factura de basura.
- No exigir nuevas condiciones de presencia de campos ni modificar la validación de totales existente.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas; cobertura >= 80 % del código nuevo/modificado (JaCoCo).
2. Una cabecera de conceptos con `Base Imponible`, `Importe I.V.A.` e `Importe Total` en un único fragmento se reconoce correctamente y permite extraer los conceptos de agua y basura.
3. Las posiciones de las columnas faltantes se reconstruyen a partir de las filas de datos, sin coordenadas fijas, y la inferencia falla de forma controlada si no es posible determinar las columnas necesarias.
4. Los PDFs de Aqualia de ejemplo con esta variante se procesan correctamente: se generan dos facturas, el desglose de agua y basura, sus impuestos y el total a pagar, y la validación de totales pasa.
5. Se mantiene el comportamiento con el fixture anonimizado existente y con cabeceras de columnas separadas; los casos sin columnas determinables siguen devolviendo `NOT_AQUALIA_INVOICE` sin guardar datos parciales.
6. Se conservan los motivos de fallo, la contraseña por filtro, la idempotencia, el fallo aislado por adjunto y la ausencia de datos sensibles en logs y respuestas.
7. Pruebas: caso de regresión con cabecera de conceptos combinada, secciones de agua y basura, valores en columnas, totales y cabecera sin columnas determinables. El test de regresión falla sin el arreglo y pasa con él. Los fixtures son anonimizados y no se commitea ningún PDF con datos personales.
8. No hay cambios de modelo de datos, migraciones, frontend, OpenAPI, dependencias ni variables de entorno. `backend/README.md` queda actualizado si cambia la documentación del parser.
