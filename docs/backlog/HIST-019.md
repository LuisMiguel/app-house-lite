# HIST-019: Filtros de correo y catálogo de procesadores

Prioridad: Alta. Dependencias: HIST-016, HIST-018.

## Descripción
Permitir que un administrador del módulo `mail-filters` defina filtros con nombre, que seleccionan correos por remitente, asunto y otros criterios, y los asocie a un procesador. El procesador es una interfaz genérica del dominio; sus implementaciones concretas (por ejemplo factura de luz o factura de agua) se registran en un catálogo de código. Cada filtro tiene un solo procesador, y varios filtros pueden compartir procesador.

## Alcance
Incluido: tabla `mail_filter`, interfaz `MailProcessor` y catálogo de implementaciones, CRUD de filtros, vista previa de coincidencias, periodicidad por filtro, pruebas con procesadores de ejemplo.
Excluido: ejecución y reintentos (HIST-020), procesadores reales de facturas, frontend.

## Modelo de datos
- `mail_filter`: id, nombre (único, independiente de los criterios), descripción, account_id (FK a `mail_account`; el grupo es siempre el de la cuenta), criterios, código de procesador, periodicidad, activo, fecha de creación. Pueden existir filtros con nombres distintos y criterios idénticos.
- Criterios: remitente (igual o contiene), asunto (igual, contiene o expresión regular), con adjunto (sí o no), nombre o tipo MIME del adjunto y fecha desde. Se combinan con AND.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Existe en el dominio la interfaz `MailProcessor` con un código estable (`getCode()`) y un método `process(...)` que recibe los datos del correo (metadatos y adjuntos descargados) y devuelve un resultado de éxito o fallo con motivo.
3. Las implementaciones se registran como beans y forman un catálogo; no puede haber dos con el mismo código y el arranque falla indicándolo. Las implementaciones concretas de facturas se definen en historias posteriores.
4. Endpoints bajo `/api/v1/mail-filters`: crear, listar, consultar, modificar, activar o desactivar y eliminar; `GET /api/v1/mail-filters/processors` lista el catálogo disponible.
5. El nombre es obligatorio y único; los errores de validación devuelven 400 y los duplicados 409 por el `@RestControllerAdvice`. Un filtro exige al menos un criterio, un procesador existente en el catálogo y una periodicidad válida con un mínimo configurable.
6. Un filtro pertenece a una cuenta y hereda su grupo: el grupo del filtro debe ser el mismo que el de la cuenta; en otro caso, 409. Cuenta, filtros y los datos que generen (facturas) pertenecen así al grupo propietario y representan el conjunto de sus subgrupos. Los usuarios de los subgrupos no acceden a ellos por el motor de HIST-014; qué ve cada subgrupo se define en las historias de reparto.
7. Un filtro admite criterios idénticos a los de otro filtro con distinto nombre; son independientes entre sí.
8. `GET /api/v1/mail-filters/{id}/matches` devuelve, paginados, los correos ya registrados que coinciden con los criterios, para comprobar el filtro antes de activarlo.
9. Modificar los criterios no borra el estado de procesado ya registrado (HIST-020). Eliminar un filtro con histórico de procesado lo desactiva y conserva el histórico, o lo rechaza con 409 si así se decide al implementar.
10. Alcance y roles según el motor de HIST-014: `ADMIN` gestiona los filtros de su subárbol, `READER` los consulta, sin rol o `NO_ACCESS` 404, sin sesión 401, y un filtro fuera de alcance 404.
11. Las altas, modificaciones y bajas de filtros se registran en `audit_log`.
12. Las pruebas cubren criterios combinados, filtros duplicados con distinto nombre, procesador inexistente, filtro en un grupo distinto al de su cuenta, usuario de un subgrupo sin acceso, alcance, roles y coincidencias.
13. El contrato OpenAPI se genera desde el código e incluye estos endpoints.
14. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
15. Ningún secreto en código ni en configuración.
