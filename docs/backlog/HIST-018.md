# HIST-018: Módulos `mailbox` y `mail-filters` en el catálogo y bloqueo de tareas programadas

Prioridad: Alta. Dependencias: HIST-012, HIST-015.

## Descripción
Dar de alta en el catálogo los módulos que gobiernan la cuenta de correo y los filtros, asegurar que el administrador inicial tiene rol en ellos aunque la BBDD ya exista, e incorporar la infraestructura común de las tareas programadas (bloqueo distribuido), que usarán las historias de sincronización, retención y ejecución de filtros.

## Alcance
Incluido: migración Flyway con los módulos, declaración en código, roles `ADMIN` del administrador inicial, ShedLock sobre PostgreSQL, pruebas.
Excluido: endpoints de negocio de cada módulo, frontend.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Una migración Flyway da de alta los módulos `mailbox` y `mail-filters`, activos, con nombre y descripción. Son módulos de negocio, no del sistema: pueden desactivarse.
3. Ambos quedan declarados en el código y la verificación de arranque de HIST-012 comprueba que existen.
4. Una migración Flyway concede el rol `ADMIN` en ambos módulos a los usuarios que ya sean `ADMIN` de `users` y estén `APPROVED` (cubre bases de datos existentes). El arranque del administrador inicial (HIST-009) asigna también estos roles cuando lo crea. Ambos caminos son idempotentes y no pisan roles ya existentes.
5. Los módulos aparecen en `GET /api/v1/me/modules` solo con rol `READER` o `ADMIN` y mientras estén activos.
6. Una migración crea la tabla de bloqueos de ShedLock en PostgreSQL y el backend configura el bloqueo para tareas programadas, sin Redis ni otra infraestructura. Dos instancias no ejecutan a la vez la misma tarea; cada tarea define tiempos mínimo y máximo de bloqueo configurables.
7. La retención de registros de HIST-016 adopta este bloqueo.
8. Las pruebas cubren alta de módulos, migración de roles sobre datos existentes, arranque idempotente, visibilidad según rol y exclusión mutua del bloqueo con PostgreSQL efímero.
9. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
10. Ningún secreto en código ni en configuración.
