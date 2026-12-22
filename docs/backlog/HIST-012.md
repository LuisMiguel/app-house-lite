# HIST-012: Módulo de gestión de grupos jerárquicos

<<<<<<< HEAD
Prioridad: Alta. Dependencias: HIST-009, HIST-010, HIST-011.
=======
Prioridad: Alta. Dependencias: HIST-002, HIST-003, HIST-004.
>>>>>>> 893ea06b62abcade59105e8c8268e1b088c716fa

## Descripción
Crear el módulo de gestión de grupos. Un grupo delimita los elementos que sus usuarios pueden ver y gestionar. Los grupos forman un árbol: un grupo padre tiene acceso a todos los elementos de sus grupos hijos y descendientes, pero no al revés. Un administrador del módulo `groups` solo gestiona el subárbol de su propio grupo.

## Alcance
Incluido: API REST CRUD de grupos, mover un grupo en el árbol, consulta del subárbol, listado de usuarios de un grupo, validaciones, pruebas.
<<<<<<< HEAD
Excluido: aplicación del filtrado por grupo en otros módulos (HIST-013), frontend.
=======
Excluido: aplicación del filtrado por grupo en otros módulos (HIST-007), frontend.
>>>>>>> 893ea06b62abcade59105e8c8268e1b088c716fa

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Endpoints bajo `/api/v1/groups`: crear (indicando el padre), listar, consultar, modificar y eliminar; `GET /api/v1/groups/{id}/users` lista sus usuarios; `GET /api/v1/groups/tree` devuelve el subárbol visible del usuario.
3. El nombre es obligatorio y único entre hermanos; los errores de validación se devuelven por el `@RestControllerAdvice` con 400, y 409 en caso de duplicado.
4. Mover un grupo cambia su padre; se rechaza con 409 si el destino es el propio grupo o uno de sus descendientes (ciclo), o si queda fuera del subárbol del usuario.
5. No se puede eliminar un grupo con grupos hijos o con usuarios asignados (409), ni el grupo raíz.
6. Un usuario con rol `ADMIN` en `groups` solo puede crear, modificar, mover y eliminar grupos dentro del subárbol de su grupo; `READER` solo consulta su subárbol; sin rol o `NO_ACCESS`, 404; sin sesión, 401.
7. Un grupo fuera del subárbol del usuario responde 404, no 403.
8. Las pruebas usan un árbol de al menos tres niveles y cubren alcance, ciclos y borrados.
9. El contrato OpenAPI se genera desde el código e incluye estos endpoints.
10. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
11. Ningún secreto en código ni en configuración.
