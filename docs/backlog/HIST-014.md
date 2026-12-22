# HIST-014: Administración y aprobación de usuarios con roles por módulo

Prioridad: Alta. Dependencias: HIST-010, HIST-011, HIST-012, HIST-013.

## Descripción
Desde el panel de administración se podrán gestionar los usuarios registrados: ver los pendientes, aprobarlos asignándoles grupo y rol por módulo, rechazarlos, reabrir los rechazados, modificarlos o deshabilitarlos (fase 2 del alta). Al aprobar un usuario se le envía un correo indicando que ya forma parte de la plataforma. Cuando entra un usuario nuevo (o se reabre uno rechazado), se avisa por correo a los administradores.

## Alcance
Incluido: API REST de administración de usuarios, transiciones de estado, asignación de grupo y roles por módulo, detalle con la lista de módulos y roles, contador de pendientes, correo de bienvenida, aviso de nuevos pendientes, pruebas.
Excluido: plantillas de correo avanzadas, auditoría (HIST-016), frontend.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Endpoints bajo `/api/v1/users`:
   - `GET` lista paginada con filtros por estado y grupo.
   - `GET /{id}` consulta.
   - `PATCH /{id}` modifica nombre y apellidos (con `version`).
   - `PUT /{id}/group` cambia el grupo (con `version`).
   - `PUT /{id}/modules/{moduleCode}/role` cambia el rol del usuario en un módulo.
3. `GET /api/v1/users/{id}` devuelve los datos del usuario, su `version` y `modules`: todos los módulos activos con código, nombre y rol (`NO_ACCESS` si no hay fila; para un `PENDING`, todos en `NO_ACCESS`). Esta lista es información de catálogo y se devuelve a quien administra `users` aunque no tenga rol en `modules`.
4. Los usuarios `PENDING` no tienen grupo, por lo que son visibles para los administradores del módulo `users` con alcance sobre el grupo raíz; el resto de usuarios se rige por el alcance de su grupo.
5. `GET /api/v1/users/pending-count` devuelve `{"count": n}` con los usuarios `PENDING` visibles para quien consulta (rol `READER` o superior en `users`).
6. `POST /api/v1/users/{id}/approve` exige grupo y, opcionalmente, un mapa módulo-rol; los módulos no indicados quedan en `NO_ACCESS`. Pasa el usuario de `PENDING` a `APPROVED` y registra la fecha de aprobación. Sin grupo, 400 con detalle de campo.
7. Acciones de estado: rechazar (`PENDING` a `REJECTED`), reabrir (`REJECTED` a `PENDING`), deshabilitar (`APPROVED` a `DISABLED`) y rehabilitar (`DISABLED` a `APPROVED`). Cualquier otra transición devuelve 409 `INVALID_STATE_TRANSITION`. Un usuario reabierto queda sin grupo y sin roles, como un nuevo pendiente.
8. Un administrador del módulo `users` solo gestiona usuarios cuyo grupo esté en su subárbol y solo puede asignar grupos de su subárbol; un grupo fuera de su alcance responde 404.
9. Tope de roles: un administrador no puede conceder en un módulo un rol superior al que él mismo tiene en ese módulo (sin fila equivale a `NO_ACCESS`, por lo que no puede conceder nada), ni modificar el rol de otro usuario en un módulo donde ese usuario tiene un rol superior al suyo. Error 403 `ROLE_EXCEEDS_OWN`.
10. Un administrador no puede deshabilitarse (409 `SELF_DISABLE_FORBIDDEN`) ni reducirse el rol en `users` a sí mismo (409 `SELF_ROLE_REDUCTION_FORBIDDEN`), y no se puede dejar al sistema sin ningún `ADMIN` aprobado del módulo `users` (409 `LAST_ADMIN_PROTECTED`).
11. Los cambios de grupo o de rol y las deshabilitaciones se aplican en la siguiente petición del usuario afectado.
12. Al aprobar se envía un correo al usuario indicando que ya forma parte de la plataforma; al registrarse un usuario `PENDING` o reabrirse uno rechazado se envía un correo a los administradores del módulo `users` con alcance sobre el grupo raíz. El envío pasa por un puerto de dominio y un fallo no revierte la operación, quedando registrado en el log de la aplicación.
13. Un conflicto de versión devuelve 409 `OPTIMISTIC_LOCK_CONFLICT`.
14. Las pruebas usan un servidor SMTP simulado y cubren aprobación, rechazo, reapertura, transiciones inválidas, alcance, tope de roles, protección propia y del último administrador, contador de pendientes, conflicto de versión y fallo de correo.
15. El contrato OpenAPI se genera desde el código e incluye estos endpoints. Los códigos de error nuevos se añaden a `docs/api/error-codes.md`.
16. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
17. Credenciales SMTP solo por variables de entorno; ningún secreto en código ni en configuración.
