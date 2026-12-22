# HIST-035: Calidad y seguridad de dependencias del frontend

Prioridad: Media. Dependencias: HIST-024.

## Descripción
Aplicar al frontend los controles de calidad y seguridad que ya se exigen al backend (HIST-003, HIST-008): análisis de SonarQube, escaneo de dependencias y reproducibilidad del build.

## Alcance
Incluido: configuración de SonarQube para `frontend/`, escaneo de dependencias, versiones fijadas, documentación.
Excluido: cambios funcionales, CI/CD.

## Criterios de aceptación
1. El análisis de SonarQube cubre `frontend/` con el informe de cobertura de Vitest; el Quality Gate pasa y la cobertura del código nuevo es >= 80%.
2. `npm audit` (nivel alto o superior) y OSV sobre `package-lock.json` devuelven 0 avisos, con control positivo que detecta avisos conocidos; las excepciones justificadas se registran.
3. La versión de Node se fija (`.nvmrc` y `engines`), `package-lock.json` está versionado y el build usa `npm ci`.
4. `npm run verify` incluye lint, pruebas con cobertura y build de producción; el README documenta además cómo ejecutar los escaneos.
5. Se verifica que el cliente de API generado (`api:generate`) coincide con `docs/api/openapi.json`; una diferencia hace fallar la comprobación.
6. Playwright con axe se ejecuta como comprobación documentada de accesibilidad, sin violaciones críticas ni graves en las pantallas existentes.
7. Ningún secreto en código ni en configuración.
