# HIST-025: Login con Google, sesión y guardas de ruta

Prioridad: Alta. Dependencias: HIST-017, HIST-024.

## Descripción
Pantallas y lógica de frontend para autenticarse con Google mediante la sesión de servidor: botón de acceso, carga de la sesión al arrancar, guardas de ruta, cierre de sesión y pantallas para quienes no pueden entrar. El backend ya redirige al frontend (HIST-017).

## Alcance
Incluido: página de login, servicio de sesión, guardas, cierre de sesión, pantallas de acceso denegado, sesión caducada, pruebas.
Excluido: aprobación de usuarios (HIST-028), registro de accesos, módulos de negocio.

## Criterios de aceptación
1. `npm run verify` en `frontend/` pasa sin errores.
2. `/login` muestra "Entrar con Google", que navega por redirección completa a `/oauth2/authorization/google`; accesible y usable en móvil.
3. Al arrancar se consulta `GET /api/v1/auth/me`: con 200 se guarda el usuario (email, nombre, apellidos, grupo) en un signal; con 401 queda sin sesión. Hasta resolverlo se muestra un estado de carga, sin parpadeo de pantallas protegidas.
4. Una guarda protege todas las rutas salvo `/login` y las pantallas de error; sin sesión se va a `/login` conservando la ruta solicitada, a la que se vuelve tras entrar (solo rutas internas).
5. `/login?error=<código>` muestra un mensaje traducido para `PENDING`, `REJECTED`, `DISABLED`, `DOMAIN_NOT_ALLOWED`, `EMAIL_NOT_VERIFIED` y `ERROR`, sin dar acceso a nada más. Un código desconocido muestra el genérico.
6. El cierre de sesión llama a `POST /api/v1/auth/logout` (con `X-XSRF-TOKEN` por el interceptor de HIST-024), limpia el estado y lleva a `/login`.
7. Un 401 con una sesión que parecía activa (caducada o usuario deshabilitado) limpia el estado, lleva a `/login` y muestra el aviso de sesión finalizada.
8. La barra superior muestra el nombre del usuario y un menú con cerrar sesión y selector de idioma, sin desbordar en móvil.
9. La página de inicio da la bienvenida y enlaza a los módulos accesibles.
10. No se guarda token ni dato de sesión en `localStorage` ni `sessionStorage`; la sesión depende solo de la cookie `HttpOnly`.
11. Pruebas unitarias del servicio de sesión, guardas y manejo de 401.
12. Pruebas de Playwright en escritorio y móvil con backend y Google simulados: aprobado, pendiente, rechazado, deshabilitado, dominio no permitido, email no verificado, sesión caducada y cierre de sesión.
13. Cobertura >= 80% del código nuevo. Todos los textos por i18n. Ningún secreto en código ni en configuración.
