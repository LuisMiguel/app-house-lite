# HIST-011: Catálogo de módulos

<<<<<<< HEAD
Prioridad: Alta. Dependencias: HIST-009, HIST-010.

## Descripción
Gestionar el catálogo de módulos de la aplicación, dados de alta en BBDD. Cada usuario tendrá un rol sobre cada módulo (`NO_ACCESS`, `READER`, `ADMIN`); `NO_ACCESS` oculta el módulo al usuario. Esta historia cubre el catálogo y la consulta de módulos visibles; la asignación de roles a usuarios se hace en HIST-013.

## Alcance
Incluido: alta de módulos por migración Flyway, API para consultar y editar módulos, verificación de coherencia entre código y BBDD al arrancar, endpoint de módulos visibles del usuario, pruebas.
Excluido: crear o borrar módulos desde la API, asignación de roles (HIST-013), motor de autorización completo (HIST-014), frontend.
=======
Prioridad: Alta. Dependencias: HIST-002, HIST-003.

## Descripción
Gestionar el catálogo de módulos de la aplicación, dados de alta en BBDD. Cada usuario tendrá un rol sobre cada módulo (`NO_ACCESS`, `READER`, `ADMIN`); `NO_ACCESS` oculta el módulo al usuario. Esta historia cubre el catálogo y la consulta de módulos visibles; la asignación de roles a usuarios se hace en HIST-006.

## Alcance
Incluido: alta de módulos por migración Flyway, API para consultar y editar módulos, verificación de coherencia entre código y BBDD al arrancar, endpoint de módulos visibles del usuario, pruebas.
Excluido: crear o borrar módulos desde la API, asignación de roles (HIST-006), motor de autorización completo (HIST-007), frontend.
>>>>>>> 893ea06b62abcade59105e8c8268e1b088c716fa

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Los módulos se dan de alta mediante migraciones Flyway; la API no permite crearlos ni borrarlos.
3. Endpoints bajo `/api/v1/modules`: listar y consultar; modificar nombre, descripción y estado activo. El código del módulo es inmutable.
4. El acceso al módulo `modules` se rige por el rol del usuario: `READER` consulta, `ADMIN` modifica.
5. Un módulo desactivado queda oculto para todos los usuarios, con independencia de sus roles.
6. Al arrancar, todo módulo declarado en el código debe existir en BBDD; si falta alguno, el arranque falla indicando cuál.
7. `GET /api/v1/me/modules` devuelve solo los módulos activos sobre los que el usuario tiene rol `READER` o `ADMIN`, con su rol. Un módulo sin fila de rol se trata como `NO_ACCESS`.
8. El contrato OpenAPI se genera desde el código e incluye estos endpoints.
9. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
10. Ningún secreto en código ni en configuración.
