# HIST-021: Filtros de correo, componente de coincidencia y catálogo de procesadores

Prioridad: Alta. Dependencias: HIST-015, HIST-016, HIST-019, HIST-020.

## Descripción
Permitir que un administrador del módulo `mail-filters` defina filtros con nombre que seleccionan correos por remitente, asunto y otros criterios, y los asocie a un procesador. El procesador es una interfaz genérica del dominio; sus implementaciones (por ejemplo factura de luz o de agua) se registran en un catálogo de código. Cada filtro tiene un solo procesador y varios filtros pueden compartir procesador. Existe un único componente de coincidencia que reutilizan la vista previa, la descarga de adjuntos (HIST-022) y la ejecución (HIST-023).

## Alcance
Incluido: tabla `mail_filter`, componente de coincidencia, interfaz `MailProcessor` y catálogo, CRUD, vista previa, periodicidad, pruebas con procesadores de ejemplo.
Excluido: descarga de adjuntos, ejecución y reintentos, procesadores reales de facturas, frontend (HIST-032).

## Modelo de datos
- `mail_filter`: id, nombre, descripción, account_id (FK a `mail_account`; el grupo es siempre el de la cuenta y no se almacena), criterios, código de procesador, periodicidad, activo (por defecto falso al crear), eliminado (borrado lógico), fecha de creación, `version`. El nombre es único **por cuenta entre filtros no eliminados**; pueden existir filtros con nombres distintos y criterios idénticos.
- Criterios (combinados con AND): remitente (igual o contiene), asunto (igual, contiene o expresión regular), con adjunto (sí o no), nombre o tipo MIME del adjunto y fecha desde.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Existe en el dominio `MailMatcher` (único componente de coincidencia): dado un filtro y un correo con sus adjuntos decide si coincide, y permite consultar los correos coincidentes de una cuenta. Vista previa, descarga y ejecución lo reutilizan sin duplicar lógica.
3. Las expresiones regulares se validan al guardar (400 `INVALID_REGEX`), con longitud máxima del patrón y tiempo máximo de evaluación configurable para evitar ReDoS; un patrón que lo excede se trata como no coincidente y queda en el log.
4. Existe en el dominio la interfaz `MailProcessor` con un código estable `getCode()` y un método `process(contexto)` que recibe el correo, sus adjuntos descargados y el contexto de propiedad (grupo propietario y filtro), y devuelve éxito o fallo con motivo. Los procesadores son idempotentes por contrato.
5. Las implementaciones se registran como beans y forman un catálogo; dos con el mismo código hacen fallar el arranque. Las implementaciones de facturas se definen en historias posteriores.
6. Endpoints bajo `/api/v1/mail-filters`: crear, listar (paginado, con filtros por cuenta y estado), consultar, modificar (con `version`), activar o desactivar y eliminar; `GET /processors` lista el catálogo.
7. El nombre es obligatorio y único por cuenta (409 `MAIL_FILTER_NAME_DUPLICATED`); exige al menos un criterio, un procesador del catálogo (`PROCESSOR_NOT_FOUND`) y una periodicidad válida con un mínimo configurable (`INVALID_PERIODICITY`).
8. La API recibe `accountId` y nunca un grupo; el grupo del filtro es el de su cuenta. Cuenta, filtros y datos generados pertenecen al grupo propietario; los usuarios de los subgrupos no acceden a ellos hasta las historias de reparto. Una cuenta fuera del alcance del usuario responde 404.
9. Un filtro nuevo se crea siempre inactivo. Solo puede activarse si su cuenta existe y no está `DISABLED`.
10. `GET /api/v1/mail-filters/{id}/matches` devuelve, paginados, los correos ya registrados que coinciden con los criterios actuales, también para filtros inactivos.
11. Modificar criterios no borra el estado de procesado ya registrado (HIST-023).
12. Eliminar: un filtro sin histórico de procesado se borra; con histórico se marca como eliminado y desactivado, se conserva el histórico, deja libre su nombre y deja de listarse. Ambos casos responden 204.
13. Alcance y roles según HIST-015: `ADMIN` gestiona, `READER` consulta, sin rol 404, fuera de alcance 404, sin sesión 401.
14. Altas, modificaciones, activaciones y bajas se registran en `audit_log` (`MAIL_FILTER_CREATED`, `MAIL_FILTER_UPDATED`, `MAIL_FILTER_ACTIVATED`, `MAIL_FILTER_DEACTIVATED`, `MAIL_FILTER_DELETED`).
15. Las pruebas cubren criterios combinados, regex inválida y costosa, nombres duplicados por cuenta y repetidos entre cuentas, criterios idénticos con distinto nombre, procesador inexistente, borrado con y sin histórico, vista previa de un filtro inactivo, alcance y roles.
16. El contrato OpenAPI se genera desde el código; los códigos nuevos se añaden a `docs/api/error-codes.md`.
17. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
18. Ningún secreto en código ni en configuración.
