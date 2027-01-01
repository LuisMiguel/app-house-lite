# DESIGN-044

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Cerrar la deuda técnica de HIST-044: simplificar las 5 expresiones regulares de `AqualiaBillParser` (4 patrones + `parseIssuer`) y unificar flags Unicode en `InvoicePdfTextSupport`, sustituir la aserción tautológica de `ProcessorPasswordTest` (`java:S5863`) y actualizar con versiones fijadas la dependencia transitiva de toolchain `glob` (override a 15.0.21; `minimatch` a 11.0.33) para eliminar los avisos de `npm audit`/OSV (VAL-032/SEC-018), sin cambios funcionales. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta construye hasta G2 sin parar. |
| **Qué cambia** | Backend: `AqualiaBillParser`, `InvoicePdfTextSupport` y 3 ficheros de test (`AqualiaBillParserTest`, `InvoicePdfTextSupportTest`, `ProcessorPasswordTest` de `mailfilters`). Frontend: `package.json` (overrides) y `package-lock.json`; sin código funcional. No cambian API, OpenAPI, modelo de datos, migraciones ni comportamiento de extracción. `REPORT-044` registrará los cierres documentales de VAL-028, VAL-030 y REV-042. |
| **Riesgos que aceptas** | RSK-264 (Media): el override de `glob` 14→15 (mayor) puede romper un consumidor de la toolchain; se valida con `npm run verify` y Playwright y, si rompe, se revierte y se documenta el residual sin cerrar el hallazgo. RSK-265 (Media): la simplificación de regex puede alterar la extracción en casos límite; se cubre con las suites existentes y casos nuevos. RSK-266 (Baja): `npm audit` puede mostrar avisos moderados adicionales fuera de `glob`; se miden y se documentan. RSK-267 (Baja): evitar commitear PDFs de `docs/evidence`. |
| **Te señalo** | Sin ADR (no hay decisión arquitectónica: no cambian API, datos, módulos ni seguridad). Sin excepciones `EXC-`. Versiones verificadas con OSV `querybatch` el 2027-01-01 (control `log4j-core:2.14.1` con 8 avisos → consulta fiable): `glob` 14.0.6/14.0.7/14.0.8/14.0.9 y 13.0.7 con avisos; `glob` 15.0.21, `minimatch` 11.0.33 y `path-scurry` 4.1.8 sin avisos. Subagentes disponibles: sí. |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | Persona responsable (G1, no indicó nombre) · 2027-01-01 · **Aprobado** (se aceptan RSK-264 a RSK-267; sin ADR ni excepciones) |

## Metadatos (L)

Origen: `docs/backlog/HIST-044.md` (HIST-044) · Loop: Feature · Modo: Completo · PR: (se abrirá tras el primer commit de dev) · ADR: ninguno · Fecha: 2027-01-01

## Alcance (L)

**Incluido:** simplificar los patrones de `AqualiaBillParser` (`INVOICE_NUMBER_PATTERN`, `CONTRACT_NUMBER_PATTERN`, `USERS_SUFFIX_PATTERN`, `USERS_IN_FRAGMENT_PATTERN` y eliminación de puntuación final con regex en `parseIssuer`) y añadir flags Unicode; revisar los patrones de `InvoicePdfTextSupport` (`QUANTITY_UNIT` y monetarios); corregir la aserción de `ProcessorPasswordTest`; actualizar las dependencias transitivas de toolchain del frontend para resolver VAL-032/SEC-018 con versiones fijadas; actualizar pruebas y documentación afectada; registrar en `REPORT-044` el cierre documental de VAL-028, VAL-030 y REV-042; validar operación en `dind` por cambio de dependencias.

**Excluido:** cambios funcionales en parsers, API, OpenAPI, modelo de datos, migraciones o frontend; nuevos procesadores o reglas de extracción; actualizaciones mayores de Angular u otras dependencias que obliguen a cambios funcionales (si fueran imprescindibles, se documenta el aviso residual sin cerrar el hallazgo); reescribir historial de git o modificar reportes históricos; commitear PDFs de `docs/evidence` o datos personales; añadir dependencias, secretos o variables de entorno.

## Situación actual · Línea base (L)

Medido el 2027-01-01 sobre `master` (`fa6c289`, rama de trabajo `feature/hist-044-calidad-dependencias`):

- **VAL-031 (Media, REPORT-041) — 8 avisos SonarQube en código nuevo de HIST-041:**
  - `AqualiaBillParser.java:38,40,42,44` (`java:S8786`, regex con backtracking superlineal): `INVOICE_NUMBER_PATTERN`, `CONTRACT_NUMBER_PATTERN`, `USERS_SUFFIX_PATTERN`, `USERS_IN_FRAGMENT_PATTERN`; todos usan `(?i)` y contienen `\\s*:?\\s*` (dos `\\s*` separados por `:?` opcional → ambigüedad) y en `USERS_SUFFIX_PATTERN` un `(.*?)` perezoso seguido de `\\s+`/`\\s*$`.
  - `AqualiaBillParser.java:903` (`java:S8786`; línea 765 en el informe al ser el código previo a HIST-042): `original.substring(0, matcher.start()).replaceAll("[,:;]+$", "")` en `parseIssuer`.
  - `AqualiaBillParser.java:39,41` (`java:S5866`, `CASE_INSENSITIVE` sin `UNICODE_CASE`): literales de `INVOICE_NUMBER_PATTERN` y `CONTRACT_NUMBER_PATTERN`, con `º`/`°`.
  - `InvoicePdfTextSupport.java:40` (`java:S5866`): `QUANTITY_UNIT` con `días|dias|día|dia` y `Pattern.CASE_INSENSITIVE` sin `Pattern.UNICODE_CASE`.
- **VAL-029 (Baja, REPORT-040):** `ProcessorPasswordTest.java:63` (paquete `mailfilters.domain.model`) contiene `assertThat(ProcessorPasswordChange.KEEP).isSameAs(ProcessorPasswordChange.KEEP);` (`java:S5863`, compara la misma expresión consigo misma).
- **VAL-032 (Baja, REPORT-041) / SEC-018 (Media, REPORT-032):** línea base OSV (`python3 scripts/osv-check-npm.py`, 2027-01-01): `frontend/package-lock.json` con 764 paquetes únicos, control `log4j-core:2.14.1` con 8 avisos, **4 avisos** en `glob@14.0.6`: `GHSA-c2rc-mfgr-7g6v`, `GHSA-hp5p-9wvv-f553`, `GHSA-ph72-6qx5-m2gq` (moderado, corregido en 15.0.5), `GHSA-w4g8-mp59-hhc3` (bajo, corregido en 15.0.14); 0 críticos/altos. `glob@14.0.6` entra por el override `"glob@>=9.0.0 <=14.0.5": "14.0.6"` y cubre peticiones `^13` (`@npmcli/package-json`, `cacache`) y `^10` (`@jsverse/transloco`); queda además un `glob@8.1.0` anidado bajo `replace-in-file`. Línea base `npm audit` según REPORT-041: 16 avisos moderados, 0 críticos/altos; **dev debe repetir `npm audit` antes de tocar versiones** (criterio del backlog).
- **Cierres documentales:** VAL-028 sin issues abiertos de `IberdrolaBillParser` en Sonar; VAL-030 (`typescript:S2068` en `transloco-testing.ts:873`) en estado `RESOLVED`; REV-042 histórico porque la PR #34 ya está fusionada. Deben quedar registrados con evidencia en `REPORT-044`.
- **Sin cambios** en `backend/pom.xml`, `docker-compose.yml`, Dockerfile, CI ni variables de entorno.

## Solución (Completo)

### 1. Backend · regex de `AqualiaBillParser` (VAL-031)

- Sustituir el flag inline `(?i)` por `Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE` en los cuatro patrones; añadir `Pattern.UNICODE_CHARACTER_CLASS` donde se procesen letras no ASCII o clases Unicode (`º`, `°`, acentos, `ñ`).
- Reescribir los patrones para que sean lineales y no ambiguos (objetivo: 0 issues `java:S8786`):
  - eliminar la ambigüedad `\\s*:?\\s*` por una forma sin cuantificadores de espacio adyacentes (p. ej. cuantificadores posesivos o una única clase de espacios con `:?` opcional no solapado);
  - en `USERS_SUFFIX_PATTERN` eliminar el `(.*?)` perezoso con cuantificadores de espacio solapados, conservando los grupos de captura (texto de actividad y número de usuarios) y el anclaje `^...$`;
  - en `INVOICE_NUMBER_PATTERN`, `CONTRACT_NUMBER_PATTERN` y `USERS_IN_FRAGMENT_PATTERN` conservar exactamente los grupos, anclas y el tratamiento de `n`/`nº`/`n°`/`n.º`/`N.º`/`:`, mayúsculas y minúsculas.
  - La forma exacta la valida `dev` contra Sonar (`java:S8786` = 0 en líneas modificadas) y la suite existente; el comportamiento de extracción no debe cambiar.
- `parseIssuer`: sustituir `replaceAll("[,:;]+$", "")` por un bucle que recorte los caracteres finales `,`, `:`, `;` (sin regex). Mismo resultado sobre el nombre del emisor.
- No se toca `IberdrolaBillParser` (VAL-028 cerrado documentalmente) ni ninguna firma pública.

### 2. Backend · flags Unicode de `InvoicePdfTextSupport` (VAL-031)

- `QUANTITY_UNIT`: añadir `Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS` a `Pattern.CASE_INSENSITIVE` (cobertura de `DÍAS`/`días`/`Día` y de `\\b` con letras acentuadas).
- `MONEY_IN_TEXT` y `MONEY_FRAGMENT`: añadir `Pattern.UNICODE_CASE` a `Pattern.CASE_INSENSITIVE` para coherencia Unicode (símbolo `€` y `EUR`/`eur`); sin cambio de semántica.
- Resto de patrones (`NUMBER`, `UNIT_PRICE`, `PERCENT`, `DATE_IN_TEXT`) sin cambios.

### 3. Backend · pruebas (VAL-031 y VAL-029)

- `AqualiaBillParserTest` e `InvoicePdfTextSupportTest`: añadir casos que mantienen el comportamiento y cubren:
  - etiquetas con `º`, `°`, `N.º`, `N°`, acentos y `ñ` en mayúsculas/minúsculas (p. ej. `Factura N.º: F-2026/001`, `N° CONTRATO`, `Usuarios: 12`, `USUARIOS 5`);
  - nombres de emisor con puntuación final (`Aqualia, S.A.,`, `Ayuntamiento de X;`, `Emisor:`) y entradas con acentos;
  - cadenas largas con espacios repetidos y actividades largas con sufijo `usuarios` (sin retroceso superlineal);
  - `QUANTITY_UNIT` con `DÍAS`, `días`, `Día`, `dias`, `kWh`, `kW` y patrones monetarios con `€`/`EUR`/`eur`.
- Mantener intactas todas las pruebas existentes de Aqualia e Iberdrola; cobertura ≥ 80 % del código nuevo/modificado (gate 3).
- VAL-029 en `backend/src/test/java/com/apphouse/mailfilters/domain/model/ProcessorPasswordTest.java`: sustituir `assertThat(ProcessorPasswordChange.KEEP).isSameAs(ProcessorPasswordChange.KEEP);` por una comprobación significativa del contrato: tipo `ProcessorPasswordChange.Keep` y/o que `CreateMailFilterCommand` acepta `ProcessorPasswordChange.KEEP` sin lanzar (valor admitido). No borrar ni debilitar otras aserciones.

### 4. Frontend · dependencias transitivas de toolchain (VAL-032 / SEC-018)

- Antes de tocar versiones: medir `npm audit` y `python3 scripts/osv-check-npm.py` en `frontend/` y dejar la línea base registrada.
- Cambio mínimo y fijado en `frontend/package.json` (bloque `overrides`) y `frontend/package-lock.json`:
  - `glob@>=8.0.0 <16.0.0` → `15.0.21` (cubre `14.0.6`, el `glob@8.1.0` anidado y futuras peticiones); es la línea sin avisos (corregido en ≥15.0.14).
  - `minimatch@>=7.0.0 <11.0.8` → `11.0.33` (glob 15.0.21 exige `minimatch ^11.0.33`; el override actual 11.0.29 es incompatible).
  - `path-scurry` 4.1.8 entra como transitiva de glob 15 (elimina `minipass`/`lru-cache` de esa rama), sin override explícito necesario.
- Versionado verificado con OSV `querybatch` (2027-01-01, control con 8 avisos): `glob@15.0.21`, `minimatch@11.0.33`, `path-scurry@4.1.8` → 0 avisos; `glob@14.0.6/14.0.7/14.0.8/14.0.9` y `13.0.7` siguen con avisos.
- Compatibilidad: glob 15 elimina APIs de stream y cambia tipos de iterador; los consumidores (`@npmcli/package-json`, `cacache`, `@jsverse/transloco`, `replace-in-file`) son toolchain/desarrollo. `dev` valida con `npm run verify` (lint, `api:check`, `test:ci`, `build:prod`) y Playwright aplicable. Si algún consumidor rompe por el salto mayor, se revierte el override y **no se cierra** VAL-032/SEC-018: se documenta el residual en `REPORT-044` y se devuelve como pendiente (criterio 4).
- Si `npm audit` muestra otros avisos moderados/altos fuera de `glob`, solo se actualizan transitivas de toolchain dentro de las mismas reglas (versiones fijadas, sin saltos mayores incompatibles ni cambios funcionales); lo no resoluble se documenta sin cerrar el hallazgo.
- Sin cambios en código funcional del frontend (`src/`), sin añadir dependencias directas ni scripts.
- `README.md`/OpenAPI: sin cambios esperados (no cambia API ni comportamiento); `dev` los revisa y solo actualiza si verify detecta contenido afectado.

### 5. Cierres documentales y evidencias

- `verify` registra en `REPORT-044` (sin modificar reportes históricos): `VAL-028` sin issues abiertos de `IberdrolaBillParser` en el análisis sonar actual (resuelto por HIST-042), `VAL-030` issue `typescript:S2068` en estado `RESOLVED`, y `REV-042` cerrado como histórico al estar fusionada la PR #34. Aporta la evidencia medida (API/MCP de Sonar y estado de la PR).
- No se commitean PDFs de `docs/evidence` ni datos personales; `git status` no debe incluir esos ficheros en los commits del cambio.
- Tras el cambio de dependencias, `devops` valida en `dind` (criterio 9): build reproducible de imágenes, arranque, salud (`healthy`), versiones fijadas de imagen, tamaños/tiempos de arranque y ausencia de secretos; sin cambios en compose/Dockerfile/CI/variables de entorno.

## Componentes, APIs y datos afectados (L)

| Elemento | Cambio |
|---|---|
| `backend/src/main/java/com/apphouse/invoices/domain/service/AqualiaBillParser.java` | Regex simplificadas y flags Unicode en 4 patrones; `parseIssuer` sin regex |
| `backend/src/main/java/com/apphouse/invoices/domain/service/InvoicePdfTextSupport.java` | Flags Unicode en `QUANTITY_UNIT` y patrones monetarios |
| `backend/src/test/java/com/apphouse/invoices/domain/service/AqualiaBillParserTest.java` | Casos nuevos Unicode, puntuación final, mayúsculas/minúsculas, entradas largas |
| `backend/src/test/java/com/apphouse/invoices/domain/service/InvoicePdfTextSupportTest.java` | Casos nuevos de unidades/monetarios con flags Unicode |
| `backend/src/test/java/com/apphouse/mailfilters/domain/model/ProcessorPasswordTest.java` | Aserción significativa de `ProcessorPasswordChange.KEEP` (VAL-029) |
| `frontend/package.json`, `frontend/package-lock.json` | Overrides `glob` 15.0.21 y `minimatch` 11.0.33; lock regenerado con versiones fijadas |
| `docs/reports/REPORT-044.md` | Gates, mediciones y cierres documentales (lo escriben verify/devops/review) |

Sin cambios en: API REST, OpenAPI, DTOs, modelo de datos, migraciones, `backend/pom.xml`, `IberdrolaBillParser`, código funcional frontend, `docker-compose.yml`, Dockerfile, CI, `.env.example`, variables de entorno.

## Modo y escalado (cinco condiciones evaluadas)

- API pública: **No** · Modelo de datos: **No** · Seguridad: **No** (se corrigen avisos de dependencias y flags de regex; no cambia la política ni la superficie de seguridad) · Más de un módulo: **Sí** (backend `invoices`, test de `mailfilters` y toolchain `frontend`, sin tocar límites ni contratos) · Merece ADR: **No**.
- Loop declarado: Feature → **Modo Completo** (cumple el mínimo; la condición de más de un módulo no fuerza salto, ya es Feature).

## Riesgos (L)

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-264 | El override mayor `glob` 14→15 (APIs de stream eliminadas, tipos de iterador cambiados) rompa algún consumidor de la toolchain (`@npmcli/package-json`, `cacache`, `transloco`, `replace-in-file`) | Media | `npm run verify` + Playwright aplicable; si rompe, revertir override y documentar el residual sin cerrar VAL-032/SEC-018 |
| RSK-265 | La simplificación de regex altere la extracción en casos límite (espacios, `º`/`°`, puntuación final, mayúsculas) | Media | Conservar grupos y anclas; suites existentes de Aqualia/Iberdrola + casos nuevos; Sonar 0 `java:S8786`/`java:S5866` en líneas modificadas |
| RSK-266 | `npm audit` muestre avisos moderados/altos adicionales fuera de `glob` no cubiertos por OSV | Baja | Medir línea base y final; actualizar solo transitivas de toolchain fijadas; documentar pendientes sin cierres indebidos |
| RSK-267 | Commit accidental de PDFs de `docs/evidence` o datos personales | Baja | `git status` limpio de esos ficheros; stage selectivo; sin commits de `docs/evidence` |

## Plan y etapas (L)

| # | Tarea | Backend/Frontend | Etapa | Tanda |
|---|---|---|---|---|
| 1 | Simplificar los 4 patrones de `AqualiaBillParser` (`INVOICE_NUMBER`, `CONTRACT_NUMBER`, `USERS_SUFFIX`, `USERS_IN_FRAGMENT`) y `parseIssuer` sin regex; flags `CASE_INSENSITIVE` + `UNICODE_CASE` (+ `UNICODE_CHARACTER_CLASS` si aplica); revisar flags Unicode de `InvoicePdfTextSupport` (`QUANTITY_UNIT` y monetarios) | Backend | dev | 1 |
| 2 | Añadir pruebas backend de VAL-031 en `AqualiaBillParserTest` e `InvoicePdfTextSupportTest` (Unicode `º`/`°`/acentos, mayúsculas/minúsculas, puntuación final, entradas largas, unidades/monetarios) manteniendo las suites existentes | Backend | dev | 1 |
| 3 | VAL-029: sustituir la aserción tautológica de `ProcessorPasswordTest` (dominio `mailfilters`) por una comprobación significativa del contrato de `ProcessorPasswordChange.KEEP` | Backend | dev | 1 |
| 4 | Medir línea base (`npm audit`, `osv-check-npm.py`); actualizar overrides `glob` 15.0.21 y `minimatch` 11.0.33 en `frontend/package.json` y regenerar `frontend/package-lock.json`; repetir mediciones, `npm run verify` y Playwright aplicable | Frontend | dev | 2 |
| 5 | Validación operativa en `dind` tras el cambio de dependencias: build de imágenes, arranque, salud, versiones fijadas de imagen, tamaños, tiempos de arranque y ausencia de secretos; sin cambios previstos en `docker-compose.yml`/Dockerfile/CI | — | devops | devops |

Etapas: dev ✔ · devops: **Sí** (cambio de dependencias npm; el criterio 9 exige validación en `dind`; sin cambios previstos en ficheros de despliegue) · verify ✔ (medirá Sonar de VAL-031/VAL-029 y cierres documentales) · review ✔.

Si hay despliegue, qué mide devops: versiones fijadas de imágenes, estado `healthy` de los servicios tras el arranque, tamaños de imagen, tiempo de arranque, ausencia de secretos en imágenes/compose y que el build sea reproducible en `dind`.

## Trazabilidad

`HIST-044` → `DESIGN-044` → commits `(HIST-044)` de dev → pruebas y código → `REPORT-044` (verify, devops, review) → PR y G2.
