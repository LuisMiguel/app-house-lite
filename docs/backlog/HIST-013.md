# HIST-013: Administración y aprobación de usuarios con roles por módulo

<<<<<<< HEAD
Prioridad: Alta. Dependencias: HIST-010, HIST-011, HIST-012.
=======
Prioridad: Alta. Dependencias: HIST-003, HIST-004, HIST-005.
>>>>>>> 893ea06b62abcade59105e8c8268e1b088c716fa

## Descripción
Desde el panel de administración se podrán gestionar los usuarios registrados: ver los pendientes, aprobarlos asignándoles grupo y rol por módulo, rechazarlos, modificarlos o deshabilitarlos (fase 2 del alta). Al aprobar un usuario se le envía un correo indicando que ya forma parte de la plataforma. Cuando entra un usuario nuevo, se avisa por correo a los administradores.

## Alcance
Incluido: API REST de administración de usuarios, transiciones de estado, asignación de grupo y roles por módulo, correo de bienvenida, aviso de nuevos pendientes, pruebas.
Excluido: plantillas de correo avanzadas, frontend.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Endpoints bajo `/api/v1/users`: listar con filtros por estado y grupo, consultar, modificar nombre y apellidos, cambiar grupo y cambiar el rol del usuario en cada módulo.
3. Los usuarios `PENDING` no tienen grupo, por lo que son visibles para los administradores del módulo `users` con alcance sobre el grupo raíz; el resto de usuarios se rige por el alcance de su grupo.
4. `POST /api/v1/users/{id}/approve` exige grupo y, opcionalmente, un mapa módulo-rol; los módulos no indicados quedan en `NO_ACCESS`. Pasa el usuario de `PENDING` a `APPROVED` y registra la fecha de aprobación. Sin grupo, 400.
5. Existen acciones para rechazar (`PENDING` a `REJECTED`) y para deshabilitar o rehabilitar (`APPROVED` a `DISABLED` y viceversa); las transiciones no permitidas devuelven 409.
6. Un administrador del módulo `users` solo gestiona usuarios cuyo grupo esté en su subárbol y solo puede asignar grupos de su subárbol.
7. Un administrador no puede conceder en un módulo un rol superior al que él mismo tiene en ese módulo.
8. Un administrador no puede deshabilitarse ni reducirse el rol en `users` a sí mismo, y no se puede dejar al sistema sin ningún `ADMIN` del módulo `users`.
9. Los cambios de grupo o de rol y las deshabilitaciones se aplican en la siguiente petición del usuario afectado.
10. Al aprobar se envía un correo al usuario indicando que ya forma parte de la plataforma; al registrarse un usuario `PENDING` se envía un correo a los administradores del módulo `users`. El envío pasa por un puerto de dominio y un fallo no revierte la operación, quedando registrado en el log de la aplicación.
11. Las pruebas usan un servidor SMTP simulado y cubren aprobación, rechazo, transiciones inválidas, alcance, tope de roles, protección del último administrador y fallo de correo.
12. El contrato OpenAPI se genera desde el código e incluye estos endpoints.
13. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
14. Credenciales SMTP solo por variables de entorno; ningún secreto en código ni en configuración.
