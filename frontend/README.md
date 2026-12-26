# app-house-lite-frontend

Frontend Angular de App House Lite.

## Cliente OpenAPI

El cliente tipado se genera con `ng-openapi-gen` a partir del contrato OpenAPI 3.1 real del
backend (`/v3/api-docs`, disponible con el perfil `local`) y se versiona en
`src/app/core/api/generated/`. No se edita a mano.

1. Arranca el backend con PostgreSQL y las variables de entorno indicadas en `backend/README.md`
   (perfil `local`):

   ```bash
   cd backend
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```

2. Con el backend escuchando en `http://localhost:8080`, regenera el cliente:

   ```bash
   cd frontend
   npm run api:generate
   ```

`ng-openapi-gen.json` fija la entrada y la salida. `ng-openapi-gen-templates/` corrige tres
limitaciones de la versión 0.50.0 con TypeScript estricto: escribe la ruta de cada operación
en las funciones generadas, evita el identificador reservado `delete` como nombre de función
y exporta los modelos con `export type` (compatible con `isolatedModules`). El código generado
queda excluido de ESLint y de la cobertura, y la aplicación sobrescribe
`ApiConfiguration.rootUrl` con cadena vacía para consumir el mismo origen.
