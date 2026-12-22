# HIST-015: Motor de autorización por rol de módulo y alcance de grupo

Prioridad: Alta. Dependencias: HIST-012, HIST-013, HIST-014.

## Descripción
Implementar el control de permisos transversal. El rol del usuario en cada módulo (`NO_ACCESS`, `READER`, `ADMIN`) determina qué operaciones puede hacer en él, y el grupo del usuario determina sobre qué elementos: los de su grupo y los de sus grupos descendientes. Esta historia unifica y reutiliza lo aplicado de forma puntual en HIST-012, HIST-013 y HIST-014.

## Alcance
Incluido: servicio de permisos efectivos, anotación o regla de seguridad por módulo y operación, mecanismo reutilizable para filtrar consultas por subárbol, validación de elementos individuales, invalidación inmediata de permisos, precedencia de errores, pruebas sobre un recurso de ejemplo.
Excluido: reglas concretas de los módulos de negocio futuros, frontend, protección CSRF y cookies de sesión (HIST-017).

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Los permisos efectivos se resuelven en cada petición a partir de la BBDD (o con una caché de vida muy corta, definida y configurable); un cambio de rol, grupo o estado surte efecto en la siguiente petición, sin requerir nuevo login.
3. `READER` solo puede realizar operaciones de lectura; `ADMIN` puede leer y modificar. Una operación de escritura con `READER` sobre un elemento dentro de su alcance devuelve 403.
4. Con `NO_ACCESS`, sin fila de rol o con el módulo desactivado, cualquier endpoint del módulo devuelve 404.
5. Sin sesión válida, cualquier endpoint protegido devuelve 401; `/api/v1/ping` y el flujo de login permanecen públicos. Un usuario cuyo estado no sea `APPROVED` pierde el acceso inmediatamente (401).
6. Precedencia de las comprobaciones, documentada y probada: sesión (401), acceso al módulo (404), alcance del elemento (404) y, por último, rol de escritura (403).
7. Existe un mecanismo reutilizable (especificación, filtro de consulta o equivalente) que limita cualquier consulta a los elementos de los grupos del subárbol del usuario autenticado. Un usuario del grupo padre ve y gestiona los elementos de los hijos; un usuario de un hijo no ve los del padre ni los de sus hermanos.
8. El acceso directo por id a un elemento fuera del alcance devuelve 404. La creación de un elemento, o la referencia a un grupo en el cuerpo de una petición, solo se permite en un grupo del subárbol del usuario; en otro caso, 404.
9. Los módulos del sistema (`users`, `groups`, `modules`, `access-logs`) usan este mismo motor, sustituyendo cualquier comprobación puntual previa. Se mantienen los códigos de error específicos ya definidos (por ejemplo, `GROUP_MOVE_OUT_OF_SCOPE`).
10. La regla se documenta y se verifica con un recurso de ejemplo (solo en pruebas) y pruebas con al menos tres niveles de grupos, dos módulos y los tres roles.
11. Las respuestas 401, 403 y 404 se devuelven en formato uniforme, con código estable, por el `@RestControllerAdvice`.
12. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
13. Ningún secreto en código ni en configuración.
