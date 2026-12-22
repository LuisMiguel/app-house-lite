# HIST-015: Registro de accesos y auditoría de cambios administrativos

<<<<<<< HEAD
Prioridad: Alta. Dependencias: HIST-009, HIST-010, HIST-011, HIST-012, HIST-013 , HIST-014.
=======
Prioridad: Media. Dependencias: HIST-002, HIST-003, HIST-006, HIST-007.
>>>>>>> 893ea06b62abcade59105e8c8268e1b088c716fa

## Descripción
Registrar en la BBDD los intentos de acceso a la aplicación, correctos y denegados, y las acciones administrativas sobre usuarios, grupos y módulos. Ambos registros son consultables por los administradores del módulo `access-logs`.

## Alcance
Incluido: tablas `access_log` y `audit_log`, persistencia de los eventos emitidos por login y administración, consulta paginada con filtros, retención configurable, pruebas.
Excluido: auditoría de operaciones de módulos de negocio futuros, exportación, alertas, frontend.

## Modelo de datos
- `access_log`: id, user_id (nulo si el email no está registrado), email, tipo de evento (`LOGIN_OK`, `LOGIN_DENIED_PENDING`, `LOGIN_DENIED_REJECTED`, `LOGIN_DENIED_DISABLED`, `LOGIN_DENIED_DOMAIN`, `LOGIN_FAILED`, `LOGOUT`), fecha y hora, IP, user agent.
- `audit_log`: id, actor_id, tipo de acción (aprobar, rechazar, deshabilitar, rehabilitar, cambiar grupo, cambiar rol, crear, mover o eliminar grupo, editar módulo), entidad afectada y su id, valor anterior y nuevo (JSON), fecha y hora.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Se registra un evento en `access_log` por cada login correcto, cada login denegado (según su causa), cada login fallido y cada logout, con email, fecha y hora, IP y user agent.
<<<<<<< HEAD
3. Se registra una entrada en `audit_log` por cada acción administrativa de HIST-012 y HIST-013, con el actor y los valores anterior y nuevo.
=======
3. Se registra una entrada en `audit_log` por cada acción administrativa de HIST-005 y HIST-006, con el actor y los valores anterior y nuevo.
>>>>>>> 893ea06b62abcade59105e8c8268e1b088c716fa
4. Ningún registro incluye tokens, códigos de autorización ni otros datos sensibles.
5. Un fallo al escribir el log no impide el login, el logout ni la operación administrativa, y el error queda en el log de la aplicación.
6. Al iniciar sesión correctamente se actualiza la fecha de último acceso del usuario.
7. `GET /api/v1/access-logs` y `GET /api/v1/audit-logs` devuelven los eventos paginados y ordenados por fecha descendente, con filtros por usuario, tipo y rango de fechas.
8. Los usuarios con rol en el módulo `access-logs` solo ven eventos de usuarios y acciones dentro del alcance de su grupo, según el motor de HIST-007; los accesos de emails no registrados solo los ven los administradores del grupo raíz.
9. Una tarea programada elimina los registros anteriores al periodo de retención configurable (por defecto, 12 meses).
10. El contrato OpenAPI se genera desde el código e incluye los endpoints.
11. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
12. Ningún secreto en código ni en configuración.
