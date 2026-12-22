# HIST-010: Autenticación con cuenta de Google y alta en estado pendiente

Prioridad: Alta. Dependencias: HIST-002.

## Descripción
Permitir que los usuarios se autentiquen con su cuenta de Gmail mediante OAuth2/OpenID Connect. La primera vez que un usuario inicia sesión se registra automáticamente en estado `PENDING` con su nombre y apellidos tomados de Google, pero no obtiene acceso hasta ser aprobado (fase 1 del alta).

## Alcance
Incluido: integración OAuth2/OIDC con Google, restricción de dominios, alta automática de usuario pendiente, bloqueo de acceso a usuarios no aprobados, endpoint `GET /api/v1/auth/me`, cierre de sesión, pruebas.
Excluido: aprobación, grupo y roles (HIST-013), autorización por módulo (HIST-014), registro de accesos (HIST-015), frontend.


## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Un usuario con cuenta de Google puede iniciar sesión; si su email no existe en `app_user`, se crea con estado `PENDING`, guardando email, nombre y apellidos.
3. Solo se aceptan cuentas con email verificado por Google y cuyo dominio esté en una lista configurable (por defecto `gmail.com` y `googlemail.com`); el resto recibe 403.
4. Un usuario `PENDING`, `REJECTED` o `DISABLED` no obtiene sesión válida y recibe 403 con un mensaje de error uniforme (gestionado por el `@RestControllerAdvice`).
5. Un usuario `APPROVED` obtiene sesión válida y `GET /api/v1/auth/me` devuelve su email, nombre, apellidos y grupo.
6. Existe endpoint de cierre de sesión que invalida la sesión o el token.
7. Los eventos de acceso se emiten a través de un puerto de dominio para que HIST-015 los persista, sin acoplar el login al log.
8. Las pruebas simulan el proveedor Google (sin llamadas reales) y cubren: usuario nuevo, pendiente, rechazado, aprobado, deshabilitado, email no verificado y dominio no permitido.
9. El contrato OpenAPI refleja los endpoints de autenticación y sus errores.
10. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
11. `client-id` y `client-secret` de Google solo por variables de entorno; ningún secreto en código ni en configuración.
