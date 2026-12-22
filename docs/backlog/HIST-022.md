# HIST-022: Login con Google, sesión y guardas de ruta

Prioridad: Alta. Dependencias: HIST-021, HIST-010.

## Descripción
Pantallas y lógica de frontend para autenticarse con la cuenta de Google mediante la sesión de servidor decidida en `FRONTEND-STACK.md`: botón de acceso, carga de la sesión al arrancar, guardas de ruta, cierre de sesión y pantallas para los usuarios que no pueden entrar (pendiente, rechazado, deshabilitado, dominio no permitido).

## Alcance
Incluido: página de login, servicio de sesión, guardas, cierre de sesión, pantallas de acceso denegado, manejo de sesión caducada, ajuste mínimo de backend para devolver al usuario al frontend, pruebas.
Excluido: aprobación de usuarios (HIST-025), registro de accesos, módulos de negocio.

## Cambio requerido en backend (ajuste de HIST-010)
Con `oauth2Login` el navegador recorre la redirección a Google y vuelve al backend; si el handler responde 403 con JSON, el usuario vería un texto en bruto. Para que el frontend muestre una pantalla adecuada:
- Tras un login correcto, el backend redirige a la URL del frontend (variable de entorno `APP_FRONTEND_URL`, no secreta).
- Tras un login denegado, redirige a `${APP_FRONTEND_URL}/login?error=<código>` con códigos `PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED` o `ERROR`, sin sesión válida.
- Las llamadas a la API (`/api/v1/**`) mantienen el 403 uniforme del `@RestControllerAdvice`.
- Las pruebas de HIST-010 se amplían para cubrir estas redirecciones y los eventos de acceso siguen emitiéndose igual.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores; `mvn verify` en `backend/` sigue pasando con el ajuste.
2. La página `/login` muestra el botón "Entrar con Google", que navega por redirección completa a `/oauth2/authorization/google`. Es accesible y usable en móvil.
3. Al arrancar, la aplicación consulta `GET /api/v1/auth/me`: con 200 guarda el usuario (email, nombre, apellidos, grupo) en un signal; con 401 queda sin sesión. Hasta resolverlo se muestra un estado de carga y no un parpadeo de pantallas protegidas.
4. Una guarda de autenticación protege todas las rutas salvo `/login` y las pantallas de error; los usuarios sin sesión van a `/login` conservando la ruta solicitada, a la que vuelven tras entrar.
5. `/login?error=<código>` muestra un mensaje específico y traducido para cada causa (pendiente de aprobación, rechazado, deshabilitado, dominio no permitido, email no verificado, error genérico) y no da acceso a nada más.
6. El cierre de sesión llama a `POST /api/v1/auth/logout` con la cabecera `X-XSRF-TOKEN`, limpia el estado del frontend y lleva a `/login`.
7. Si cualquier petición devuelve 401 con una sesión que parecía activa (caducada, o usuario deshabilitado tras entrar), se limpia el estado, se lleva a `/login` y se muestra un aviso de sesión finalizada.
8. La barra superior muestra el nombre del usuario y un menú con cerrar sesión y selector de idioma; en móvil se adapta sin desbordar.
9. La página de inicio tras entrar da la bienvenida y enlaza a los módulos accesibles del usuario.
10. No se guarda ningún token ni dato de sesión en `localStorage` ni `sessionStorage`; la sesión depende solo de la cookie `HttpOnly`.
11. Pruebas unitarias del servicio de sesión, las guardas y el manejo de 401.
12. Pruebas de Playwright con el backend y Google simulados, en escritorio y móvil: usuario aprobado, pendiente, rechazado, deshabilitado, dominio no permitido, sesión caducada y cierre de sesión.
13. Cobertura >= 80% del código nuevo, frontend y backend.
14. Todos los textos pasan por i18n. Ningún secreto en código ni en configuración.
