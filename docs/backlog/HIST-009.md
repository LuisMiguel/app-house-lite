# HIST-009: Modelo de datos de usuarios, grupos jerárquicos, módulos y roles, y administrador inicial

Prioridad: Alta. Dependencias: HIST-001.

## Descripción
Incorporar PostgreSQL al backend y crear el modelo de datos del módulo de acceso y gestión de usuarios: grupos con jerarquía padre-hijo, catálogo de módulos, usuarios y rol de cada usuario sobre cada módulo. Las migraciones se versionan con Flyway. Se define además el administrador inicial, necesario para poder aprobar al primer usuario.

## Alcance
Incluido: configuración de la conexión a PostgreSQL, migraciones Flyway, entidades y puertos de persistencia en la arquitectura hexagonal (dominios `users`, `groups` y `modules`), datos semilla (grupo raíz y módulos del sistema), creación del administrador inicial, pruebas de persistencia.
<<<<<<< HEAD
Excluido: autenticación, endpoints de negocio, tablas de log y auditoría (HIST-015), Redis, frontend.
=======
Excluido: autenticación, endpoints de negocio, tablas de log y auditoría (HIST-008), Redis, frontend.
>>>>>>> 893ea06b62abcade59105e8c8268e1b088c716fa

## Modelo de datos
- `app_group`: id, nombre, descripción, parent_id (FK a `app_group`, nulo solo en el grupo raíz), fecha de creación. El nombre es único entre grupos con el mismo padre.
- `app_module`: id, código (único, estable, usado por el código), nombre, descripción, activo.
- `app_user`: id, email (único, cuenta Gmail), nombre, apellidos, estado (`PENDING`, `APPROVED`, `REJECTED`, `DISABLED`), group_id (FK, nulo hasta la aprobación), fecha de alta, fecha de aprobación, fecha de último acceso.
- `user_module_role`: user_id, module_id, rol (`NO_ACCESS`, `READER`, `ADMIN`), clave primaria (user_id, module_id). La ausencia de fila equivale a `NO_ACCESS`.

## Datos semilla
- Grupo raíz, que actúa como grupo padre de todos los demás.
- Módulos del sistema: `users`, `groups`, `modules`, `access-logs`.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Las migraciones Flyway crean las tablas con claves, restricciones de unicidad e índices (email, parent_id, user_id + module_id).
3. Un usuario pertenece como máximo a un grupo; un grupo no puede ser su propio ancestro (comprobado en dominio y cubierto por pruebas).
4. Existe un puerto de dominio que devuelve los descendientes de un grupo (incluido él mismo) mediante consulta recursiva, con pruebas sobre un árbol de al menos tres niveles.
5. Al arrancar, si no existe ningún usuario `ADMIN` del módulo `users`, se crea el usuario cuyo email se define en la variable de entorno `APP_INITIAL_ADMIN_EMAIL`, en estado `APPROVED`, en el grupo raíz y con rol `ADMIN` en los módulos del sistema. Si la variable no está definida y no hay administrador, el arranque falla con un mensaje claro.
6. El arranque es idempotente: reiniciar no duplica ni modifica datos existentes.
7. Los puertos de persistencia están en el dominio y las implementaciones JPA en infraestructura, sin dependencias del dominio hacia Spring Data.
8. Las pruebas de persistencia usan PostgreSQL efímero (Testcontainers) y cubren alta, consulta por email, restricciones y árbol de grupos.
9. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
10. Credenciales de la BBDD y el email del administrador inicial solo por variables de entorno; ningún secreto en código ni en configuración.
