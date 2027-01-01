# HIST-044: Deuda técnica de calidad y dependencias (VAL-031, VAL-029, VAL-032, SEC-018)

Prioridad: Media. Dependencias: HIST-040, HIST-041, HIST-042, HIST-043.

## Descripción
Cerrar la deuda técnica pendiente de calidad y dependencias detectada en verify/review de las historias de facturas:

- **VAL-031 (Media, REPORT-041):** 8 avisos de SonarQube en el parser de Aqualia: 7 en `AqualiaBillParser` (regex con backtracking superlineal y `CASE_INSENSITIVE` sin `UNICODE_CASE`) y 1 en `InvoicePdfTextSupport` (falta `UNICODE_CASE` en el patrón de unidades). Sin impacto funcional observado, pero mantiene el Quality Gate en error por `new_violations`.
- **VAL-029 (Baja, REPORT-040):** `java:S5863` en `ProcessorPasswordTest.java:63`: la aserción compara la misma expresión consigo misma y no aporta valor.
- **VAL-032 (Baja, REPORT-041) y SEC-018 (Media, REPORT-032):** avisos preexistentes de `npm audit` en dependencias transitivas de la toolchain frontend. Los reportes más recientes los acotan a avisos moderados, sin críticas ni altas, con `package.json`/`package-lock.json` sin cambios respecto a la base; sigue pendiente medir el estado actual y actualizar las dependencias afectadas.
- **Cierres documentales:** VAL-028 (Media) ya no tiene issues abiertos de `IberdrolaBillParser` en Sonar; VAL-030 (Baja) tiene el issue `typescript:S2068` en estado `RESOLVED`; REV-042 (Baja) es histórico porque la PR #34 ya está fusionada.

## Alcance
Incluido: simplificar las expresiones regulares de `AqualiaBillParser` y añadir los flags Unicode necesarios; revisar los patrones de `InvoicePdfTextSupport`; corregir la aserción de `ProcessorPasswordTest`; actualizar dependencias transitivas de frontend para resolver VAL-032/SEC-018; actualizar pruebas y documentación afectada; registrar en `REPORT-044` el cierre documental de VAL-028, VAL-030 y REV-042; validar operación en `dind` por cambio de dependencias.

Excluido: cambios funcionales en parsers, API, OpenAPI, modelo de datos, migraciones o frontend; nuevos procesadores o reglas de extracción; actualizaciones mayores de Angular u otras dependencias que obliguen a cambios funcionales (si fueran imprescindibles, se documenta el aviso residual sin cerrar el hallazgo); reescribir historial de git o modificar reportes históricos; commitear PDFs de `docs/evidence` o datos personales; añadir dependencias, secretos o variables de entorno.

## Deuda técnica a resolver

### Backend: VAL-031
- Simplificar los patrones de `AqualiaBillParser` para eliminar backtracking superlineal:
  - `INVOICE_NUMBER_PATTERN`;
  - `CONTRACT_NUMBER_PATTERN`;
  - `USERS_SUFFIX_PATTERN`;
  - `USERS_IN_FRAGMENT_PATTERN`;
  - eliminación de puntuación final en `parseIssuer`.
- Añadir `Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE` (y `UNICODE_CHARACTER_CLASS` si aplica) donde se procesen letras no ASCII, incluidos `º`, `°`, acentos y `ñ`.
- Revisar `InvoicePdfTextSupport.QUANTITY_UNIT` y los patrones monetarios para usar flags Unicode coherentes.
- Mantener sin cambios el comportamiento de extracción; añadir pruebas con etiquetas con acentos, `º`/`°`, puntos, mayúsculas/minúsculas y entradas largas.

### Backend: VAL-029
- Sustituir en `ProcessorPasswordTest` la aserción `KEEP.isSameAs(KEEP)` por una comprobación significativa del valor o tipo del enum que realmente valide el contrato.

### Frontend: VAL-032 y SEC-018
- Obtener la línea base actual con `npm audit` y `python3 scripts/osv-check-npm.py` antes de tocar versiones.
- Actualizar en `frontend/package-lock.json`, y en `frontend/package.json` solo si es imprescindible, las dependencias transitivas afectadas de la toolchain de desarrollo.
- Mantener versiones fijadas y evitar saltos mayores incompatibles; no cambiar código funcional si no es necesario.
- Repetir las mediciones y ejecutar `npm run verify` y las pruebas Playwright aplicables.

### Cierres documentales
- Dejar constancia en `REPORT-044` de que:
  - VAL-028 no figura como issue abierto en el análisis actual de Sonar y se considera resuelto por HIST-042;
  - VAL-030 está `RESOLVED` en Sonar;
  - REV-042 queda cerrado como histórico al estar fusionada la PR #34, sin reescribir historial.

## Criterios de aceptación
1. `mvn verify` en `backend/` y `npm run verify` en `frontend/` compilan y pasan todas las pruebas; cobertura >= 80 % del código nuevo/modificado en backend y frontend.
2. **VAL-031:** los 8 avisos de SonarQube asociados a `AqualiaBillParser` e `InvoicePdfTextSupport` quedan resueltos; las regex simplificadas mantienen el comportamiento de extracción y las pruebas existentes de Aqualia siguen pasando. Se añaden casos con caracteres Unicode (`º`, `°`, acentos), puntuación final y entradas largas.
3. **VAL-029:** la aserción tautológica de `ProcessorPasswordTest` se sustituye por una comprobación significativa y el issue `java:S5863` queda resuelto.
4. **VAL-032 y SEC-018:** las mediciones finales con `npm audit` y `osv-check-npm.py` no dejan avisos críticos, altos ni moderados en las dependencias afectadas. Si algún aviso no se puede eliminar sin una actualización mayor incompatible, se documenta, no se cierra el hallazgo y se devuelve como pendiente.
5. Las actualizaciones de dependencias no introducen cambios funcionales ni rompen las pruebas unitarias, de build o Playwright aplicables; `package-lock.json` refleja versiones fijadas y deterministas.
6. El análisis de SonarQube de backend y frontend no deja issues nuevos en líneas modificadas ni reabre los hallazgos cerrados; no se añaden `EXC-` ni supresiones sin justificación.
7. No cambian API, OpenAPI, modelo de datos, migraciones ni comportamiento funcional de los procesadores; `backend/README.md` y `frontend/README.md` se actualizan solo si cambia su contenido afectado.
8. `REPORT-044` deja registrados los cierres documentales de VAL-028, VAL-030 y REV-042 con su evidencia, sin modificar reportes históricos ni reescribir git.
9. `devops` valida en `dind` el build, arranque, salud, versiones fijadas y ausencia de secretos tras el cambio de dependencias; no se añaden secretos ni variables de entorno.
10. No se commitean los PDFs de `docs/evidence` ni datos personales; `git status` mantiene esos ficheros fuera de los commits del cambio.