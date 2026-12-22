# HIST-017: Ajustes de login para el frontend y seguridad de sesión

Prioridad: Alta. Dependencias: HIST-010, HIST-011, HIST-016.

## Descripción
Ajustar el login con Google de HIST-010 para que funcione con un frontend en el navegador: tras el flujo OAuth2 el usuario vuelve a la aplicación web con una redirección y no ve JSON en bruto. Se concretan además la cookie de sesión y la protección CSRF, que hasta ahora no estaban especificadas. En lo que se refiere a las respuestas de error del login, esta historia prevalece sobre HIST-010.

## Alcance
Incluido: redirecciones tras login correcto y denegado, variable `APP_FRONTEND_URL`, atributos de la cookie de sesión, protección CSRF por cookie y cabecera, completar nombre y apellidos del administrador inicial, pruebas.
Excluido: pantallas de frontend (HIST-025), aprobación de usuarios (HIST-014).

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas, incluidas las de HIST-010.
2. `APP_FRONTEND_URL` (no secreta) define la URL base del frontend; en el perfil `local` tiene un valor por defecto y en los demás perfiles el arranque falla si falta.
3. Tras un login correcto, el backend redirige a `APP_FRONTEND_URL`.
4. Tras un login denegado, redirige a `${APP_FRONTEND_URL}/login?error=<código>` con los códigos `PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED` o `ERROR`, sin dejar una sesión válida.
5. Las redirecciones solo apuntan a `APP_FRONTEND_URL`; ningún parámetro de la petición puede cambiar el destino.
6. Las llamadas a `/api/v1/**` mantienen las respuestas 401 y 403 uniformes en JSON del `@RestControllerAdvice`.
7. Los eventos de acceso se siguen emitiendo por el puerto de dominio y se persisten en HIST-016; el email no verificado genera `LOGIN_DENIED_EMAIL_NOT_VERIFIED`.
8. La cookie de sesión es `HttpOnly`, con `SameSite=Lax` y `Secure` configurable (`APP_SESSION_COOKIE_SECURE`, verdadero por defecto salvo en el perfil `local`). Duración y caducidad por inactividad configurables y documentadas.
9. Protección CSRF: el backend emite el token en la cookie `XSRF-TOKEN` (legible por JavaScript) y exige la cabecera `X-XSRF-TOKEN` en todo `POST`, `PUT`, `PATCH` y `DELETE` de `/api/v1/**`, incluido el cierre de sesión. Sin token válido, 403 con código `CSRF_TOKEN_INVALID`. Las peticiones `GET` quedan exentas.
10. No se habilita CORS: frontend y API comparten origen (proxy en desarrollo, Nginx en despliegue). Queda documentado.
11. Un usuario existente con nombre y apellidos vacíos, como el administrador inicial creado en HIST-009, los recibe de Google en su primer login correcto; los ya informados no se sobrescriben.
12. Las pruebas cubren redirección correcta, cada código de denegación, destino fijo, atributos de la cookie, CSRF presente y ausente, y completado de nombre.
13. El contrato OpenAPI refleja los endpoints de autenticación y la exigencia de `X-XSRF-TOKEN`; los códigos nuevos se añaden a `docs/api/error-codes.md`.
14. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
15. Ningún secreto en código ni en configuración.
