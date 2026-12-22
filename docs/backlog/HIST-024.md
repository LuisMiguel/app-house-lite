# HIST-024: Base del frontend: estructura, layout responsive, menú dinámico, i18n y cliente de API

Prioridad: Alta. Dependencias: HIST-011, HIST-012, HIST-017.

## Descripción
Crear la base del frontend Angular sobre la que se construyen todas las pantallas: estructura, tema, layout adaptable a móvil, menú construido a partir de los módulos visibles, tratamiento uniforme de errores por código, protección CSRF, internacionalización y cliente de API generado desde OpenAPI. Las decisiones técnicas están en `FRONTEND-STACK.md`.

## Alcance
Incluido: proyecto Angular en `frontend/`, Angular Material, Tailwind sin preflight, layout, menú dinámico, `AccessService`, interceptores (errores y CSRF), pantallas 403/404, i18n con Transloco, cliente OpenAPI, componentes compartidos, configuración de pruebas.
Excluido: login y sesión (HIST-025), pantallas de cada módulo, gráficos.

## Criterios de aceptación
1. `npm run verify` en `frontend/` ejecuta lint, pruebas unitarias con cobertura y compilación de producción, y termina sin errores.
2. Angular 19 o superior, componentes standalone, `OnPush` por defecto (con regla de lint), Signals y `computed()`; carpetas `core/`, `shared/` y `features/` según `FRONTEND-STACK.md`.
3. Angular Material con un único tema y Tailwind CSS sin `preflight`. Formularios con Typed Reactive Forms.
4. Layout con barra superior y menú lateral: permanente desde el breakpoint `md` y panel deslizante por debajo. Toda pantalla es usable con 360 px, sin scroll horizontal de página.
5. El menú se construye con `GET /api/v1/me/modules`: solo módulos activos con rol `READER` o `ADMIN`. Una tabla de configuración asocia código de módulo con ruta, icono y grupo de menú; un módulo sin ruta configurada no se muestra.
6. Los módulos `users`, `groups`, `modules`, `access-logs`, `mailbox` y `mail-filters` se agrupan en "Mantenimiento"; el grupo no se muestra si el usuario no tiene ninguno. Las pantallas de correos (HIST-031) y ejecuciones (HIST-033) cuelgan de `mailbox` y `mail-filters` respectivamente y se alcanzan desde sus pantallas padre.
7. `AccessService` expone, como signals calculados, el rol por módulo y `canRead(código)` y `canWrite(código)`; un módulo ausente en `me/modules` es `NO_ACCESS`. Ocultar acciones es solo comodidad; la seguridad la aplica el backend. Ofrece `reload()` para refrescar tras cambios sobre el propio usuario.
8. El cliente de API se genera con `npm run api:generate` desde el OpenAPI del backend; el código generado vive en carpeta propia, no se edita y tipa peticiones y respuestas.
9. Interceptor de CSRF: lee la cookie `XSRF-TOKEN` y envía `X-XSRF-TOKEN` en todo `POST`, `PUT`, `PATCH` y `DELETE` a `/api/v1/**`. Un 403 `CSRF_TOKEN_INVALID` provoca recargar el token y avisar al usuario.
10. Interceptor de errores sobre el formato de HIST-011: 401 inicia la salida de sesión (HIST-025); 403 y 404 muestran la pantalla o aviso uniforme; 400 mapea `fieldErrors` por `field` y `code` al campo del formulario; 409 y demás errores con `code` se traducen por código a un mensaje del idioma activo (`errors.<CODE>`); un código desconocido muestra un mensaje genérico y nunca el `message` del backend. Los 5xx y errores de red muestran un aviso genérico. El `OPTIMISTIC_LOCK_CONFLICT` ofrece recargar los datos.
11. Un servicio compartido para edición con `version`: los formularios de edición conservan la `version` recibida y la envían al guardar, y tras guardar la sustituyen por la devuelta.
12. Componentes compartidos: cabecera de página, diálogo de confirmación, tabla paginada que pasa a tarjetas en pantallas estrechas, y estados de carga, vacío y error.
13. Transloco: español por defecto, inglés preparado con la misma estructura de claves, ficheros por feature, selector de idioma que cambia sin recargar y recuerda la elección. Ningún texto visible va escrito en plantillas o código; fechas y números respetan el idioma. Una prueba verifica que todos los códigos de `docs/api/error-codes.md` tienen traducción en ambos idiomas.
14. `proxy.conf.json` para desarrollo: frontend y API comparten origen. La configuración por entorno no contiene secretos.
15. Playwright con dos proyectos (escritorio y móvil) y axe; un test de humo verifica que la aplicación arranca y el menú se adapta, con la API simulada.
16. Pruebas unitarias (Vitest) de `AccessService`, menú, interceptores y componentes compartidos; cobertura >= 80% del código nuevo.
17. El README del frontend describe arrancar, probar, regenerar el cliente y añadir un idioma.
18. Ningún secreto en código ni en configuración.
