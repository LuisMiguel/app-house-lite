# HIST-041: Procesador de facturas Aqualia en el módulo de facturas

Prioridad: Alta. Dependencias: HIST-040, HIST-022, HIST-023.

## Descripción
Implementar el segundo procesador real de facturas, para los documentos de Aqualia adjuntos en los correos, reutilizando el módulo `invoices`, las tablas de facturas, la pantalla de consulta, el procesador PDF y la contraseña por filtro de HIST-040.

Cada documento de Aqualia contiene dos facturas en un mismo PDF: la factura del agua emitida por FCC Aqualia y la factura de basura emitida por el Ayuntamiento, con un total a pagar conjunto. El procesador extrae los datos del contrato, contador, lecturas, consumos, conceptos, impuestos y totales, y los guarda de forma idempotente.

## Alcance
Incluido: procesador `AQUALIA_WATER_BILL`; extracción de PDF Aqualia con PDFBox y contraseña del filtro de HIST-040; soporte de PDF cifrado; extensión del modelo de facturas para el detalle de agua, bloques de consumo e impuestos; dos facturas por documento; ampliación de la API y pantalla de facturas; migración Flyway; OpenAPI y cliente generado; i18n; pruebas backend, frontend y Playwright; documentación.

Excluido: otros proveedores distintos de Aqualia y del Ayuntamiento emisor del recibo de basura; OCR de facturas escaneadas; importación manual de PDFs; edición o borrado de facturas; cambios en el módulo `invoices`, permisos, contraseña por filtro o procesador PDF ya definidos en HIST-040; almacenamiento del NIF del titular, email, teléfono, historial de consumos, gráficas, datos de cuenta bancaria o códigos QR.

## Modelo de datos

### Reutilización de HIST-040
- Se reutilizan `invoice`, `invoice_line`, el módulo `invoices`, `DeclaredModule.INVOICES`, los permisos, los endpoints `/api/v1/invoices` y `/api/v1/invoices/{id}`, la pantalla `/mantenimiento/facturas` y la columna `mail_filter.processor_password_encrypted`.
- No se crea un módulo ni un catálogo de errores nuevos.

### Ampliaciones de `invoice` e `invoice_line`
- `invoice` añade las columnas nullables `issuer_name`, `issuer_tax_id`, `document_number` y `payment_total_amount`.
- `invoice_line` añade las columnas nullables `limit_quantity`, `tax_base_amount`, `vat_rate`, `vat_amount` y `total_amount`.
- No hay migración de datos existentes.

### `water_invoice_detail`
- Tabla uno a uno con la factura del agua (`invoice_id` como clave y FK a `invoice`).
- Campos: `billing_period_label`, `meter_number`, `caliber`, `max_flow_m3h`, `meter_type`, `previous_reading`, `previous_reading_date`, `current_reading`, `current_reading_date`, `consumption_m3`, `reading_type`, `billed_days`, `tariff`, `category`, `main_activity`, `users`, `average_daily_consumption_m3` y `average_daily_amount`.
- La dirección, población, titular, contrato y fechas comunes se guardan en `invoice`; no se duplican.

### Facturas y líneas
- Se guardan dos filas `invoice` por documento: la factura del agua (`supplier_code=AQUALIA`, `invoice_type=WATER`) y la factura de basura (`supplier_code=AQUALIA`, `invoice_type=WASTE`), ambas con el mismo `document_number`, `source_message_id` y `source_attachment_id`.
- Cada fila guarda su `issuer_name`, `issuer_tax_id`, `invoice_number`, fecha, periodo, importes e IVA. `payment_total_amount` guarda el total a pagar del documento en ambas filas.
- La restricción única `(owner_group_id, supplier_code, invoice_number)` de HIST-040 sigue garantizando la idempotencia.
- Líneas de la factura del agua: `WATER_CONSUMPTION`, `METER_CANON`, `SUPPLY_CONNECTION`, `WATER_SUBTOTAL`, `WATER_VAT`, `WATER_TOTAL`.
- Líneas de la factura de basura: `WASTE_COLLECTION` y `WASTE_TOTAL`.
- Línea de documento: `TOTAL_TO_PAY`.
- Los bloques de consumo guardan `limit_quantity`, cantidad, unidad, precio unitario e importe; los conceptos guardan base imponible, porcentaje y tipo de IVA, importe de IVA e importe total. El recibo de basura exento se guarda con IVA cero.

## Extracción Aqualia
- Solo se consideran adjuntos PDF (`application/pdf` o extensión `.pdf`).
- Se reutiliza PDFBox y el patrón de extracción por líneas y posición de HIST-040, con parseo tolerante a acentos, espacios y formato español de números y fechas. No se usa OCR.
- Datos del contrato y suministro: titular, dirección de suministro, población, nº de contrato, documento, periodo de facturación y fecha de emisión.
- Datos del contador: nº de contador, calibre, caudal permisible, tipo de contador, lectura anterior y fecha, lectura actual y fecha, consumo, tipo de consumo, días, tarifa, categoría, actividad principal, usuarios, consumo medio diario e importe medio diario.
- Facturas del documento: factura del agua con emisor, CIF del emisor, nº de factura, conceptos, base imponible, IVA y total; factura de basura con emisor, CIF del emisor, nº de factura, concepto y total; total a pagar del documento.
- Desglose de consumo por bloques: bloque, límite, m³, euros/m³ e importe.
- Se validan los totales: base imponible + IVA = total de la factura del agua; suma de las facturas del documento = total a pagar. Si no cuadra, fallo controlado `INVOICE_TOTALS_MISMATCH`.
- Se reutilizan los motivos de fallo de HIST-040 (`NO_PDF_ATTACHMENT`, `NOT_IBERDROLA_INVOICE` no aplica: se añade `NOT_AQUALIA_INVOICE`, `PDF_TEXT_UNAVAILABLE`, `PDF_PASSWORD_REQUIRED`, `PDF_PASSWORD_INVALID`, `PROCESSOR_PASSWORD_UNAVAILABLE`, `INVOICE_TOTALS_MISMATCH`).
- Reprocesar el mismo correo o filtro no duplica facturas ni líneas; si el documento ya existe, se devuelve éxito sin insertar de nuevo.
- Los logs solo incluyen ids, estados y códigos de motivo; nunca importes, nombres, direcciones, consumos, contraseñas ni contenido de adjuntos.

## Criterios de aceptación
1. `mvn verify` en `backend/` y `npm run verify` en `frontend/` compilan y pasan todas las pruebas; cobertura >= 80 % del código nuevo/modificado en backend (JaCoCo) y frontend.
2. Existe el procesador registrado `AQUALIA_WATER_BILL` en el catálogo de procesadores; procesa PDF de Aqualia cifrados y sin cifrar usando la contraseña del filtro de HIST-040 y devuelve los motivos de fallo estables sin incluir datos sensibles.
3. La extracción obtiene del PDF de ejemplo el titular, dirección de suministro, población, contrato, documento, periodo, fecha de emisión, contador, calibre, caudal, tipo de contador, lecturas y fechas, consumo, tipo de consumo, días, tarifa, categoría, actividad, usuarios, consumos/importes medios, ambas facturas con emisor y CIF, conceptos, base, IVA y totales, y el total a pagar.
4. Se extrae el desglose por bloques de consumo con límite, m³, euros/m³ e importe, y el desglose de conceptos con m³ facturados, importe, porcentaje y tipo de IVA, base imponible, importe de IVA e importe total, incluido el recibo de basura exento.
5. La validación de totales comprueba base + IVA = total del agua y suma de facturas = total a pagar; un PDF con totales incoherentes devuelve `INVOICE_TOTALS_MISMATCH` y no guarda datos parciales.
6. Un PDF de Aqualia genera dos filas `invoice` (agua y basura) con el mismo documento y adjunto de origen, su detalle de agua y sus líneas; reprocesarlo es idempotente y no duplica filas; un fallo en un adjunto no revierte otros PDFs válidos del correo.
7. La migración Flyway solo añade columnas nullables a `invoice` e `invoice_line` y crea `water_invoice_detail`; `ddl-auto=validate` sigue pasando y no se migran datos existentes.
8. `GET /api/v1/invoices` permite filtrar por proveedor `AQUALIA` y por documento, y `GET /api/v1/invoices/{id}` devuelve la cabecera, el detalle de agua, las líneas y los importes fiscales. Se mantienen alcance, permisos, paginación, códigos de error y endpoints de HIST-040; OpenAPI y cliente generado se actualizan.
9. La pantalla de facturas muestra las facturas de Aqualia en el listado, agrupadas o identificadas por documento y con su total a pagar, y en el detalle muestra contrato, contador, lecturas, bloques de consumo, conceptos, base, IVA, basura y total a pagar. Todos los textos están traducidos por i18n y se mantienen estados de carga, vacío, error, 404, tabla/tarjetas y accesibilidad.
10. Las pruebas backend cubren extracción con fixture anonimizado, PDF cifrado con contraseña correcta, incorrecta y ausente, dos facturas por documento, bloques, IVA exento, idempotencia, totales incoherentes, persistencia PostgreSQL, API, alcance y roles, y comprueban que no hay secretos ni datos personales en logs, respuestas o auditoría.
11. Las pruebas frontend unitarias y Playwright en escritorio y móvil con API simulada cubren listado y detalle de Aqualia, filtros, documento, dos facturas, desglose por bloques y conceptos, roles, 404, accesibilidad y 360 px sin desbordamiento.
12. `backend/README.md` y `frontend/README.md` documentan el procesador Aqualia, sus campos, el documento con dos facturas y sus limitaciones; no hay secretos en código, configuración ni imágenes.
13. `devops` valida en `dind` el build y arranque con la migración nueva, el servicio healthy y la ausencia de secretos; no se añaden dependencias ni variables de entorno nuevas respecto a HIST-040.
