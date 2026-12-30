# HIST-040: Procesador de facturas Iberdrola y módulo de facturas

Prioridad: Alta. Dependencias: HIST-015, HIST-021, HIST-022, HIST-023, HIST-032, HIST-033.

## Descripción
Implementar el primer procesador real de facturas: extrae los datos de las facturas de electricidad de Iberdrola adjuntas en los correos, los guarda de forma idempotente en tablas propias y los expone en un nuevo módulo `invoices` con pantalla de consulta.

La contraseña de los PDF cifrados se asocia a cada filtro de correo, que relaciona una cuenta con un procesador, y se guarda cifrada. El filtro se configura desde la pantalla de filtros existente.

## Alcance
Incluido: procesador `IBERDROLA_ELECTRICITY_BILL`; extracción de texto y datos de PDF Iberdrola con PDFBox; soporte de PDF cifrado con contraseña del filtro cifrada en base de datos; tablas `invoice` e `invoice_line`; módulo `invoices` en backend y frontend; endpoints de consulta paginada y detalle; alta del módulo y permisos iniciales; migraciones Flyway; OpenAPI y cliente generado; formulario de filtro con contraseña opcional; i18n; pruebas backend, frontend y Playwright; documentación.

Excluido: otros proveedores distintos de Iberdrola; OCR de facturas escaneadas; edición o borrado manual de facturas desde la API o la pantalla; importación manual de PDFs; cambios en sincronización, descarga de adjuntos, filtros, ejecuciones o reprocesos salvo lo necesario para la contraseña del filtro; reparto de facturas a subgrupos distinto del alcance de grupo existente.

## Modelo de datos

### `mail_filter`
- Añade la columna nullable `processor_password_encrypted TEXT`, con la contraseña cifrada mediante AES-256-GCM con el cifrador y la clave existentes (`APP_MAILBOX_TOKEN_ENCRYPTION_KEY`).
- No se guarda nunca la contraseña en claro. No hay migración de datos existentes.
- La API de filtros acepta `processorPassword` opcional y de solo escritura al crear y al modificar. En modificación, omitirlo conserva la contraseña actual, un valor no vacío la sustituye y `clearProcessorPassword=true` la elimina; enviar ambos es inválido.
- La respuesta de filtro expone únicamente `hasProcessorPassword`; nunca devuelve la contraseña ni el valor cifrado.
- La contraseña no aparece en auditoría, logs, respuestas ni `toString`. En ejecución, `MailFilterRunProcessor` la descifra solo para el procesador y el contexto la expone redactada.

### `invoice`
- `id`, `owner_group_id`, `supplier_code` (`IBERDROLA`), `invoice_type` (`ELECTRICITY`), `invoice_number`, `holder_name`, `supply_address`, `contracted_plan`, `contract_number`, `peak_power_kw`, `valley_power_kw`, `billing_period_start`, `billing_period_end`, `billed_days`, `issue_date`, `expected_payment_date`, `energy_amount`, `energy_discount_amount`, `regulated_charges_amount`, `services_other_amount`, `vat_amount`, `total_amount`, `currency`, `source_message_id`, `source_attachment_id`, `source_filter_id`, `created_at`.
- Restricción única `(owner_group_id, supplier_code, invoice_number)` para idempotencia.
- Índice `(owner_group_id, issue_date DESC)` para la consulta del módulo.
- Importes con precisión decimal; fechas como `DATE`.

### `invoice_line`
- `id`, `invoice_id`, `line_type`, `concept`, `quantity`, `unit`, `unit_price`, `discount_percent`, `amount`, `period_end_date`, `sort_order`.
- Códigos de línea: `POWER_PEAK`, `POWER_VALLEY`, `POWER_TOTAL`, `ENERGY_CONSUMPTION`, `ENERGY_DISCOUNT`, `REGULATED_BONO_SOCIAL`, `ELECTRICITY_TAX`, `ENERGY_TOTAL`, `SERVICE_METER_RENTAL`, `SERVICE_EMERGENCY_ELECTRIC`, `SERVICE_SMART_HOME`, `SERVICES_TOTAL`, `SUBTOTAL`, `VAT`, `INVOICE_TOTAL`.

### Módulo y permisos
- Se añade `invoices` a `DeclaredModule` y una fila activa en `app_module`.
- Se concede `ADMIN` sobre `invoices` a los administradores actuales, siguiendo el patrón de los módulos existentes.
- No hay migración de facturas existentes.

## Extracción Iberdrola
- El procesador solo considera adjuntos PDF (`application/pdf` o extensión `.pdf`).
- Con PDFBox 3.x se extrae texto por líneas y posición; el parseo usa etiquetas tolerantes a acentos, espacios, `Nº/N°`, puntos de relleno y formato español de números y fechas. No se usa OCR.
- Datos de cabecera y resumen: titular, potencia punta y valle, dirección de suministro, plan contratado (`Plan A Tu Medida Contratado`), nº de contrato, periodo de facturación, nº de factura, días facturados, fecha de emisión, energía, descuentos energía, cargos normativos, servicios y otros conceptos, IVA, total y fecha prevista de cobro.
- Datos de detalle: potencia facturada punta y valle, total importe potencia hasta fecha, energía consumida, descuento sobre consumo, financiación bono social fijo, impuesto sobre electricidad, alquiler equipos medida, servicio urgente eléctricas, asistente Smart Hogar, total servicios y otros conceptos, importe total, IVA y total importe factura.
- Se valida coherencia entre resumen y detalle (importe total + IVA = total factura y total de cabecera = total factura). Si no cuadra, fallo controlado.
- Motivos de fallo estables, sin contenido del correo ni del PDF: `NO_PDF_ATTACHMENT`, `NOT_IBERDROLA_INVOICE`, `PDF_TEXT_UNAVAILABLE`, `PDF_PASSWORD_REQUIRED`, `PDF_PASSWORD_INVALID`, `PROCESSOR_PASSWORD_UNAVAILABLE`, `INVOICE_TOTALS_MISMATCH`.
- Un PDF sin contraseña se procesa intentando primero sin contraseña; si está cifrado se usa la contraseña descifrada del filtro.
- Varios PDFs válidos en un mismo correo se guardan de forma independiente. Un fallo en uno no revierte los válidos.
- Reprocesar el mismo correo o filtro no duplica facturas: si existe la clave única, se devuelve éxito sin insertar de nuevo.
- Los logs solo incluyen ids, estados y códigos de motivo; nunca importes, nombres, direcciones, contraseñas ni contenido de adjuntos.

## Criterios de aceptación
1. `mvn verify` en `backend/` y `npm run verify` en `frontend/` compilan y pasan todas las pruebas; cobertura >= 80 % del código nuevo/modificado en backend (JaCoCo) y frontend.
2. `mail_filter` añade solo `processor_password_encrypted`; la contraseña se guarda cifrada, nunca en claro, y el arranque con `ddl-auto=validate` sigue pasando.
3. `POST /api/v1/mail-filters` acepta `processorPassword` opcional; `PUT /api/v1/mail-filters/{id}` conserva la contraseña si se omite, la sustituye si se envía no vacía y la elimina con `clearProcessorPassword=true`, rechazando ambos a la vez. Las respuestas solo incluyen `hasProcessorPassword` y nunca la contraseña ni el cifrado.
4. La contraseña del filtro no aparece en respuestas, auditoría, logs ni `toString`; las pruebas lo verifican. El formulario de filtro permite introducir, indicar si está configurada y eliminarla, con textos i18n.
5. Existe el procesador registrado `IBERDROLA_ELECTRICITY_BILL` y PDFBox 3.x fijado en `pom.xml`; procesa PDF normales y cifrados y devuelve los motivos de fallo estables sin incluir datos sensibles.
6. La extracción obtiene todos los datos de cabecera, resumen y detalle del PDF Iberdrola de ejemplo, incluido `Impuesto sobre electricidad`, con importes, fechas y textos españoles correctamente convertidos, y valida la coherencia de totales.
7. Las migraciones crean `invoice` e `invoice_line` con la restricción única y el índice indicados; no modifican ni migran datos existentes. Las pruebas de persistencia PostgreSQL verifican guardado, clave única e idempotencia.
8. Un correo con una factura válida crea una fila `invoice` y sus líneas; reprocesarlo no duplica nada; un correo con varios PDFs válidos guarda varias facturas; un fallo en un adjunto no revierte los demás.
9. Se registra el módulo `invoices` activo y se concede `ADMIN` inicial a los administradores actuales; `ModuleCatalogVerifier` sigue arrancando correctamente.
10. `GET /api/v1/invoices` devuelve una página ordenada por fecha de emisión descendente, con filtros por proveedor, nº de factura y rango de fechas y paginación validada. `GET /api/v1/invoices/{id}` devuelve cabecera y líneas. El contrato OpenAPI y el cliente generado del frontend se actualizan.
11. Los endpoints de facturas exigen rol `READER` o `ADMIN` en `invoices` y alcance de grupo: sin sesión 401, sin módulo o fuera de alcance 404. No existen endpoints de escritura.
12. La pantalla `/mantenimiento/facturas` está en el menú con guarda `invoices`, muestra listado paginado con filtros, tabla en escritorio y tarjetas en móvil, estados de carga, vacío, error y 404, y enlace al detalle `/mantenimiento/facturas/{id}` con todos los datos de cabecera y el desglose agrupado de líneas. Todos los textos están traducidos por i18n.
13. Las pruebas frontend unitarias y Playwright en escritorio y móvil con API simulada cubren listado, filtros, paginación, detalle, estados, roles y 404, incluida comprobación de accesibilidad y 360 px sin desbordamiento; las pruebas existentes de filtros se actualizan con el campo de contraseña.
14. Las pruebas backend cubren extracción con fixture anonimizado, PDF cifrado con contraseña correcta, incorrecta y ausente, procesador, idempotencia, persistencia, contraseña de filtro, API, alcance y roles, y comprueban que no hay secretos ni datos personales en logs, respuestas o auditoría.
15. `backend/README.md` y `frontend/README.md` documentan el procesador, la contraseña por filtro, el módulo de facturas, los endpoints, la pantalla y las limitaciones. No hay secretos en código, configuración ni imágenes.
16. `devops` valida en `dind` el build y arranque con la nueva dependencia y migraciones, servicio healthy y ausencia de secretos; no se añade un secreto de entorno nuevo si se reutiliza la clave de cifrado existente.