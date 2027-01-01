# DESIGN-043

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Adaptar `AqualiaBillParser` para reconocer cabeceras de conceptos con rótulos combinados y reconstruir las columnas faltantes a partir de las filas de datos, sin cambiar API, modelo ni reglas de negocio. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Solo el parser de dominio de Aqualia, sus pruebas unitarias/fixture anonimizado y la documentación backend si aplica. |
| **Riesgos que aceptas** | RSK-262 (Media): la inferencia de columnas puede asignar mal valores en una variante futura con columnas numéricas opcionales. RSK-263 (Baja): el fixture anonimizado puede no reproducir exactamente la agrupación de PDFBox del PDF real. |
| **Te señalo** | Sin ADR: es una corrección interna del parser que mantiene la arquitectura de ADR-032. Sin dependencias, versiones ni variables de entorno nuevas; no aplica OSV/Context7. Sin excepciones a estándares. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona usuaria que aprueba G1 · 2027-01-01 · Aprobado |

## Metadatos (L)

Origen: HIST-043 · Loop: Feature · Modo: Completo · PR: pendiente · ADR: ninguno · Fecha: 2027-01-01

## Alcance (L)

Incluido: detectar por texto normalizado los rótulos de las columnas de conceptos aunque compartan fragmento; reconstruir las posiciones de las columnas que falten a partir de los valores numéricos de las filas de datos; aplicar la lógica a las dos secciones de conceptos (agua y basura); mantener el comportamiento con cabeceras separadas; pruebas unitarias y de integración con fixture anonimizado; actualizar `backend/README.md` solo si cambia la documentación del parser.

Excluido: cambios de API/OpenAPI, modelo de datos, migraciones, frontend, dependencias o variables de entorno; nuevos motivos de fallo; cambios en validación de totales, bloques de consumo, contraseña por filtro o procesador Iberdrola; OCR; convertir la factura completa a texto plano sin coordenadas; almacenar datos personales adicionales; commitear los PDFs de `docs/evidence`.

## Situación actual (L)

- `AqualiaBillParser.parseColumns` busca cada columna en fragmentos separados de la fila de cabecera. En los tres PDFs de Aqualia de `docs/evidence` (facturas reales no versionadas), PDFBox entrega las dos cabeceras de conceptos con las tres últimas columnas en un único fragmento: `Base Imponible Importe I .V.A. Importe Total`.
- `base` se resuelve por el inicio del fragmento, pero `vat` y `total` quedan sin posición. El fallback actual `inferRightmostColumnX` solo infiere `total` si `vat` existe por separado, así que lanza `Missing concept columns`; `parse` lo convierte en `NOT_AQUALIA_INVOICE` para los tres PDFs.
- Simulación con los tres PDFs: al separar la cabecera combinada en tres posiciones de columna, los tres pasan, generan dos facturas cada uno, 7 líneas de agua, 2 de basura y validan totales. No hay espacios duros problemáticos ni otras diferencias de formato detectadas.
- El fixture unitario existente `AqualiaBillParserTest.baseLines()` usa la cabecera con siete fragmentos separados, por lo que no cubre la variante combinada.

## Solución (Completo)

1. En `AqualiaBillParser`:
   - Normalizar el texto de los fragmentos de cabecera con los helpers de `InvoicePdfTextSupport` (`plainLower`/`canonical`) para localizar los rótulos `m3 fac`, `importe`, `% i.v.a.`, `tipo i.v.a.`, `base imponible`, `importe i.v.a.` e `importe total` aunque estén dentro de un fragmento compuesto.
   - Mantener las coordenadas para asignar cada valor a su columna. No convertir la tabla a texto plano sin posiciones, porque las filas de conceptos tienen columnas opcionales.
   - Si falta la posición de una o varias columnas de la zona derecha de la tabla (en particular `base`, `vat` y `total` cuando llegan en el mismo fragmento), reconstruirlas desde los fragmentos numéricos de las filas de datos de esa sección, ordenadas por `x` y respetando el orden de columnas del documento. Mantener el comportamiento actual cuando las columnas ya llegan separadas.
   - Aplicar la reconstrucción de forma independiente a cada sección (cabecera de agua y cabecera de basura) y no mezclar posiciones entre secciones.
   - Si no hay suficientes valores numéricos para determinar las columnas necesarias, lanzar la misma excepción controlada actual para que el resultado siga siendo `NOT_AQUALIA_INVOICE`, sin guardar datos parciales.
2. No se crean tipos, excepciones externas, motivos de fallo ni helpers de dominio nuevos fuera de lo necesario en el parser. No se modifica la validación de totales ni el modelo de facturas.
3. Pruebas:
   - Caso de regresión en `AqualiaBillParserTest` con las dos cabeceras de conceptos en un único fragmento `Base Imponible Importe I.V.A. Importe Total` y valores en las mismas columnas; debe verificar agua, basura, importes, impuestos y totales. Debe fallar sin el arreglo y pasar con él.
   - Mantener el caso existente de cabeceras separadas sin cambios de aserciones.
   - Caso negative con cabecera combinada sin valores suficientes para inferir columnas: `NOT_AQUALIA_INVOICE`.
   - Fixture anonimizado (sin datos personales) con la variante combinada y prueba de lectura PDF + parser; los PDFs reales de `docs/evidence` se usan solo para verificación local.
4. Documentación: actualizar `backend/README.md` solo si la descripción del parser Aqualia necesita reflejar la tolerancia a cabeceras combinadas.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `com.apphouse.invoices.domain.service.AqualiaBillParser` | Detección normalizada de rótulos de cabecera y reconstrucción de columnas faltantes por sección. |
| `AqualiaBillParserTest` y fixture PDF anonimizado | Regresión con cabecera combinada, caso negativo y conservación del formato existente. |
| `backend/README.md` | Actualización solo si cambia la descripción del parser; sin cambios de API, modelo ni datos. |

## Escalado (L, Bugfix/Refactor)

No aplica: Loop Feature en modo Completo. Condiciones evaluadas: API pública No · Modelo de datos No · Seguridad No · Más de un módulo No · Merece ADR No.

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-262 | La inferencia de columnas desde valores numéricos puede asignar mal un valor si una variante futura añade columnas numéricas opcionales en la misma zona. | Media | Inferir solo columnas cuya posición falta, respetar el orden y las columnas conocidas, mantener el formato separado existente y cubrir con tests de cabecera combinada/separable y de inferencia imposible. |
| RSK-263 | El fixture anonimizado podría no reproducir la misma agrupación de fragmentos que PDFBox genera con el PDF real. | Baja | Mantener el test unitario con el fragmento combinado explícito y verificar localmente los tres PDFs de evidencia; el fixture anonimizado complementa la cobertura de lectura PDF. |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Tanda |
|---|---|---|---|
| 1 | `AqualiaBillParser`: detección normalizada de rótulos de columna y reconstrucción de posiciones faltantes en ambas secciones; pruebas unitarias de regresión, formato existente y caso sin columnas determinables. | Backend | 1 |
| 2 | Fixture anonimizado con cabecera combinada y prueba de lectura PDF + parser; verificación local de los PDFs de evidencia sin versionarlos; actualizar `backend/README.md` si aplica. | Backend | 1 |

Etapas: dev ✔ · devops: Sí (Feature; sin artefactos de despliegue nuevos: valida build/arranque, salud y ausencia de secretos en `dind`) · verify ✔ · review ✔
