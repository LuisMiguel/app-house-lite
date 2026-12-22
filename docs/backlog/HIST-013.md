# HIST-013: Módulo de gestión de grupos jerárquicos

Prioridad: Alta. Dependencias: HIST-009, HIST-010, HIST-011, HIST-012.

## Descripción
Crear el módulo de gestión de grupos. Un grupo delimita los elementos que sus usuarios pueden ver y gestionar. Los grupos forman un árbol: un grupo padre tiene acceso a todos los elementos de sus grupos hijos y descendientes, pero no al revés. Un administrador del módulo `groups` solo gestiona el subárbol de su propio grupo.

## Alcance
Incluido: API REST CRUD de grupos, mover un grupo en el árbol, consulta del subárbol, listado de usuarios de un grupo, validaciones, pruebas.
Excluido: motor de autorización transversal (HIST-015), frontend.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Endpoints bajo `/api/v1/groups`: crear (indicando el padre), listar, consultar, modificar (nombre y descripción, con `version`) y eliminar; `PUT /api/v1/groups/{id}/parent` mueve el grupo; `GET /api/v1/groups/{id}/users` lista sus usuarios, paginado; `GET /api/v1/groups/tree` devuelve el subárbol visible del usuario.
3. El nombre es obligatorio y único entre hermanos; los errores de validación se devuelven por el `@RestControllerAdvice` con 400, y 409 con código `GROUP_NAME_DUPLICATED` en caso de duplicado.
4. Mover un grupo cambia su padre. Se rechaza con 409 `GROUP_CYCLE` si el destino es el propio grupo o uno de sus descendientes, y con 409 `GROUP_MOVE_OUT_OF_SCOPE` si el destino queda fuera del subárbol del usuario.
5. No se puede eliminar un grupo con grupos hijos (409 `GROUP_HAS_CHILDREN`) ni con usuarios asignados (409 `GROUP_HAS_USERS`), ni el grupo raíz (409 `GROUP_ROOT_PROTECTED`); el grupo raíz tampoco se puede mover.
6. Un usuario con rol `ADMIN` en `groups` solo puede crear, modificar, mover y eliminar grupos dentro del subárbol de su grupo; `READER` solo consulta su subárbol; sin rol o `NO_ACCESS`, 404; sin sesión, 401. Estas comprobaciones puntuales las unifica HIST-015.
7. Un grupo fuera del subárbol del usuario responde 404, no 403.
8. Un conflicto de versión devuelve 409 `OPTIMISTIC_LOCK_CONFLICT`.
9. Las pruebas usan un árbol de al menos tres niveles y cubren alcance, ciclos y borrados.
10. El contrato OpenAPI se genera desde el código e incluye estos endpoints. Los códigos de error nuevos se añaden a `docs/api/error-codes.md`.
11. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
12. Ningún secreto en código ni en configuración.
