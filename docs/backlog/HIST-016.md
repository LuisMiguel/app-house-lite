# HIST-016: Registro de accesos y auditoría de cambios administrativos

Prioridad: Alta. Dependencias: HIST-010, HIST-012, HIST-013, HIST-014, HIST-015.

## Descripción
Registrar en la BBDD los intentos de acceso a la aplicación, correctos y denegados, y las acciones administrativas sobre usuarios, grupos y módulos. Ambos registros son consultables por los administradores del módulo `access-logs`. El registro de auditoría es extensible: las historias de correo añaden sus propias acciones.

## Alcance
Incluido: tablas `access_log` y `audit_log`, persistencia de los eventos emitidos por login y administración, puerto de auditoría reutilizable, consulta paginada con filtros, retención configurable, pruebas.
Excluido: auditoría de operaciones de módulos de negocio futuros (cada historia registra las suyas con este puerto), exportación, alertas, frontend.

## Modelo de datos
- `access_log`: id, user_id (nulo si el email no está registrado), email, tipo de evento (`LOGIN_OK`, `LOGIN_DENIED_PENDING`, `LOGIN_DENIED_REJECTED`, `LOGIN_DENIED_DISABLED`, `LOGIN_DENIED_DOMAIN`, `LOGIN_DENIED_EMAIL_NOT_VERIFIED`, `LOGIN_FAILED`, `LOGOUT`), fecha y hora, IP, user agent.
- `audit_log`: id, actor_id, tipo de acción (código estable), tipo de entidad afectada, id de la entidad, group_id (grupo propietario del elemento en el momento de la acción; nulo si no tiene), valor anterior y nuevo (JSON), fecha y hora.
- Acciones iniciales: aprobar, rechazar, reabrir, deshabilitar, rehabilitar y editar usuario; cambiar grupo; cambiar rol; crear, modificar, mover y eliminar grupo; editar módulo.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Se registra un evento en `access_log` por cada login correcto, cada login denegado (según su causa), cada login fallido y cada logout, con email, fecha y hora, IP y user agent.
3. Se registra una entrada en `audit_log` por cada acción administrativa de HIST-012, HIST-013 y HIST-014, con el actor y los valores anterior y nuevo.
4. Existe un puerto de dominio de auditoría reutilizable; las historias posteriores registran sus acciones con él y añaden sus códigos de acción al catálogo documentado, sin cambiar el esquema.
5. Ningún registro incluye tokens, códigos de autorización, contraseñas ni otros datos sensibles.
6. Un fallo al escribir el log no impide el login, el logout ni la operación administrativa, y el error queda en el log de la aplicación.
7. Al iniciar sesión correctamente se actualiza la fecha de último acceso del usuario.
8. `GET /api/v1/access-logs` y `GET /api/v1/audit-logs` devuelven los eventos paginados y ordenados por fecha descendente, con los parámetros de filtro `userId`, `type` (o `action`), `from` y `to`, documentados en OpenAPI.
9. Los usuarios con rol en el módulo `access-logs` solo ven los eventos de usuarios de su subárbol y las acciones sobre elementos de su subárbol (`group_id`), según el motor de HIST-015. Los accesos de emails no registrados, de usuarios sin grupo y las auditorías sin grupo solo los ven los administradores con alcance sobre el grupo raíz.
10. Una tarea programada elimina los registros anteriores al periodo de retención configurable (por defecto, 12 meses); es idempotente y segura aunque se ejecute dos veces a la vez.
11. El contrato OpenAPI se genera desde el código e incluye los endpoints.
12. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
13. Ningún secreto en código ni en configuración.
