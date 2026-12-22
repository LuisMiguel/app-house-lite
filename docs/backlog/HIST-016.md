# HIST-016: Módulos `mailbox` y `mail-filters` en el catálogo

Prioridad: Alta. Dependencias: HIST-011, HIST-014.

## Descripción
Dar de alta en el catálogo los módulos que gobiernan la cuenta de correo y los filtros de correo, de modo que se rijan por el motor de autorización (rol por módulo y alcance de grupo). Los usuarios con rol en estos módulos los verán en el menú de mantenimiento del frontend a través de `GET /api/v1/me/modules`.

## Alcance
Incluido: migración Flyway con los módulos, declaración en código, asignación de rol `ADMIN` en ambos módulos al administrador inicial, pruebas.
Excluido: endpoints de negocio de cada módulo (HIST-017 y HIST-019), frontend y menú de mantenimiento.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas.
2. Una migración Flyway da de alta los módulos `mailbox` y `mail-filters`, activos, con nombre y descripción.
3. Ambos módulos quedan declarados en el código y la verificación de arranque de HIST-011 comprueba que existen en BBDD.
4. El creador del administrador inicial (HIST-009) asigna también el rol `ADMIN` en estos módulos; el arranque sigue siendo idempotente.
5. Los módulos aparecen en `GET /api/v1/me/modules` solo para quienes tienen rol `READER` o `ADMIN` y mientras estén activos.
6. Las pruebas cubren alta de módulos, arranque idempotente y visibilidad según rol.
7. JaCoCo genera informe CSV en `mvn verify`; cobertura >= 80% del código nuevo.
8. Ningún secreto en código ni en configuración.
