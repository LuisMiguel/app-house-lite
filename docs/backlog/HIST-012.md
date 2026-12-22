# HIST-012: Catálogo de módulos

Prioridad: Alta. Dependencias: HIST-009, HIST-010, HIST-011.

## Descripción
Gestionar el catálogo de módulos de la aplicación, dados de alta en BBDD. Cada usuario tendrá un rol sobre cada módulo (`NO_ACCESS`, `READER`, `ADMIN`); `NO_ACCESS` oculta el módulo al usuario. Esta historia cubre el catálogo y la consulta de módulos visibles; la asignación de roles a usuarios se hace en HIST-014.

## Alcance
Incluido: alta de módulos por migración Flyway, API para consultar y editar módulos, protección de los módulos del sistema, verificación de coherencia entre código y BBDD al arrancar, endpoint de módulos visibles del usuario, pruebas.
Excluido: crear o borrar módulos desde la API, asignación de roles (HIST-014), motor de autorización completo (HIST-015), frontend.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Los módulos se dan de alta mediante migraciones Flyway; la API no permite crearlos ni borrarlos.
3. Endpoints bajo `/api/v1/modules`: listar y consultar; modificar nombre, descripción y estado activo, enviando `version` (HIST-011). El código del módulo es inmutable.
4. El acceso al módulo `modules` se rige por el rol del usuario: `READER` consulta, `ADMIN` modifica. Esta comprobación puntual la sustituye HIST-015.
5. Un módulo desactivado queda oculto para todos los usuarios, con independencia de sus roles.
6. Los módulos del sistema (`users`, `groups`, `modules`, `access-logs`) no se pueden desactivar: 409 con código `SYSTEM_MODULE_PROTECTED`. Los módulos de negocio sí.
7. Al arrancar, todo módulo declarado en el código debe existir en BBDD; si falta alguno, el arranque falla indicando cuál.
8. `GET /api/v1/me/modules` devuelve solo los módulos activos sobre los que el usuario tiene rol `READER` o `ADMIN`, con su rol. Un módulo sin fila de rol se trata como `NO_ACCESS`.
9. Un conflicto de versión devuelve 409 `OPTIMISTIC_LOCK_CONFLICT`.
10. El contrato OpenAPI se genera desde el código e incluye estos endpoints. Los códigos de error nuevos se añaden a `docs/api/error-codes.md`.
11. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
12. Ningún secreto en código ni en configuración.
