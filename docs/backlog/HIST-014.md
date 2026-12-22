# HIST-014: Motor de autorización por rol de módulo y alcance de grupo

<<<<<<< HEAD
Prioridad: Alta. Dependencias: HIST-011, HIST-012, HIST-013.

## Descripción
Implementar el control de permisos transversal. El rol del usuario en cada módulo (`NO_ACCESS`, `READER`, `ADMIN`) determina qué operaciones puede hacer en él, y el grupo del usuario determina sobre qué elementos: los de su grupo y los de sus grupos descendientes. Esta historia unifica y reutiliza lo aplicado de forma puntual en HIST-011, HIST-012 y HIST-013.
=======
Prioridad: Alta. Dependencias: HIST-004, HIST-005, HIST-006.

## Descripción
Implementar el control de permisos transversal. El rol del usuario en cada módulo (`NO_ACCESS`, `READER`, `ADMIN`) determina qué operaciones puede hacer en él, y el grupo del usuario determina sobre qué elementos: los de su grupo y los de sus grupos descendientes. Esta historia unifica y reutiliza lo aplicado de forma puntual en HIST-004, HIST-005 y HIST-006.
>>>>>>> 893ea06b62abcade59105e8c8268e1b088c716fa

## Alcance
Incluido: servicio de permisos efectivos, anotación o regla de seguridad por módulo y operación, mecanismo reutilizable para filtrar consultas por subárbol, validación de elementos individuales, invalidación inmediata de permisos, pruebas sobre un recurso de ejemplo.
Excluido: reglas concretas de los módulos de negocio futuros, frontend.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Los permisos efectivos se resuelven en cada petición a partir de la BBDD (o con una caché de vida muy corta y definida); un cambio de rol, grupo o estado surte efecto en la siguiente petición, sin requerir nuevo login.
3. `READER` solo puede realizar operaciones de lectura; `ADMIN` puede leer y modificar. Una operación de escritura con `READER` devuelve 403.
4. Con `NO_ACCESS`, sin fila de rol o con el módulo desactivado, cualquier endpoint del módulo devuelve 404.
5. Sin sesión válida, cualquier endpoint protegido devuelve 401; `/api/v1/ping` y el flujo de login permanecen públicos. Un usuario cuyo estado no sea `APPROVED` pierde el acceso inmediatamente.
6. Existe un mecanismo reutilizable (especificación, filtro de consulta o equivalente) que limita cualquier consulta a los elementos de los grupos del subárbol del usuario autenticado. Un usuario del grupo padre ve y gestiona los elementos de los hijos; un usuario de un hijo no ve los del padre ni los de sus hermanos.
7. El acceso directo por id a un elemento fuera del alcance devuelve 404, y la creación de un elemento solo se permite en un grupo del subárbol del usuario.
8. Los módulos del sistema (`users`, `groups`, `modules`, `access-logs`) usan este mismo motor, sustituyendo cualquier comprobación puntual previa.
9. La regla se documenta y se verifica con un recurso de ejemplo y pruebas con al menos tres niveles de grupos, dos módulos y los tres roles.
10. Las respuestas 401, 403 y 404 se devuelven en formato uniforme por el `@RestControllerAdvice`.
11. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
12. Ningún secreto en código ni en configuración.
