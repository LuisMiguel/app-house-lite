# HIST-021: Base del frontend: estructura, layout responsive, menú dinámico, i18n y cliente de API

Prioridad: Alta. Dependencias: HIST-011, HIST-014.

## Descripción
Crear la base del frontend Angular sobre la que se construyen todas las pantallas: estructura, tema, layout adaptable a móvil, menú construido a partir de los módulos visibles del usuario, tratamiento uniforme de errores, internacionalización y cliente de API generado desde OpenAPI. Las decisiones técnicas están en `FRONTEND-STACK.md`.

## Alcance
Incluido: proyecto Angular en `frontend/`, Angular Material, Tailwind sin preflight, layout, menú dinámico, servicio de acceso por módulo, interceptores, pantallas 401/403/404, i18n con Transloco, cliente OpenAPI, componentes compartidos básicos, configuración de pruebas.
Excluido: login y sesión (HIST-022), pantallas de cada módulo, cuadro de mandos y gráficos, streaming de vídeo.

## Criterios de aceptación
1. `npm run verify` en `frontend/` ejecuta lint, pruebas unitarias con cobertura y compilación de producción, y termina sin errores.
2. Proyecto Angular 19 o superior con componentes standalone, `OnPush` por defecto (con regla de lint que lo exija), Signals y `computed()`; carpetas `core/`, `shared/` y `features/` según `FRONTEND-STACK.md`.
3. Angular Material con un único tema y Tailwind CSS sin `preflight`; los dos conviven sin conflictos visibles. Formularios con Typed Reactive Forms.
4. Layout con barra superior y menú lateral. Con `BreakpointObserver`, el menú es permanente desde el breakpoint `md` y se convierte en panel deslizante por debajo. Toda pantalla es usable con 360 px de ancho, sin scroll horizontal de página.
5. El menú se construye con `GET /api/v1/me/modules`: solo aparecen módulos activos con rol `READER` o `ADMIN`. Una tabla de configuración del frontend asocia el código de módulo con ruta, icono y grupo de menú; un módulo sin ruta configurada no se muestra.
6. Los módulos `users`, `groups`, `modules`, `access-logs`, `mailbox` y `mail-filters` se agrupan en el menú "Mantenimiento"; el grupo no se muestra si el usuario no tiene ninguno.
7. Un servicio `AccessService` expone, como signals calculados, el rol del usuario en cada módulo y atajos `canRead(código)` y `canWrite(código)`. Las acciones de modificar se ocultan o deshabilitan para `READER`; esto es solo comodidad, la seguridad real la aplica el backend.
8. El cliente de API se genera desde el OpenAPI del backend con `npm run api:generate`; el código generado vive en una carpeta propia, no se edita a mano y los servicios del frontend lo usan para tipar peticiones y respuestas.
9. Un interceptor HTTP trata los errores del `@RestControllerAdvice`: 401 inicia la salida de sesión (HIST-022), 403 y 404 muestran la pantalla o aviso uniforme, 400 se mapea a errores de campo del formulario cuando hay detalle por campo y 409 muestra el mensaje del backend. Los errores 5xx y de red muestran un aviso genérico.
10. Pantallas de error 403 y 404 y componentes compartidos reutilizables: cabecera de página, diálogo de confirmación, tabla paginada que se convierte en tarjetas en pantallas estrechas, y estados de carga, vacío y error.
11. Internacionalización con Transloco: español por defecto, inglés preparado con la misma estructura de claves, ficheros de traducción por feature y selector de idioma que cambia sin recargar y recuerda la elección. Ningún texto visible va escrito directamente en plantillas o código; fechas y números respetan el idioma activo.
12. `proxy.conf.json` para desarrollo, de modo que frontend y API compartan origen. La URL de la API y cualquier otro ajuste por entorno van en configuración, sin secretos.
13. Playwright configurado con dos proyectos (escritorio y móvil) y comprobación de accesibilidad con axe; un test de humo verifica que la aplicación arranca y el menú se adapta entre ambos tamaños, con la API simulada.
14. Las pruebas unitarias (Vitest) cubren `AccessService`, la construcción del menú, el interceptor y los componentes compartidos; cobertura >= 80% del código nuevo.
15. El README del frontend describe cómo arrancar, probar, regenerar el cliente de API y añadir un idioma.
16. Ningún secreto en código ni en configuración.
