# HIST-038: Deuda técnica de seguridad y calidad (SEC-010, VAL-016, VAL-017, VAL-019)

Prioridad: Media. Dependencias: HIST-017, HIST-019, HIST-022.

## Descripción
Cerrar los hallazgos de SonarQube y seguridad que quedaron como acción planificada en cambios posteriores:

- **SEC-010 (Media, `docs/reports/REPORT-017.md`):** `java:S4502` en `SecurityConfiguration`: el `ApiCsrfProtectionMatcher` personalizado sustituye al matcher por defecto y deja fuera de CSRF cualquier método mutante fuera de `/api/v1/**`. Hoy no hay superficie mutante fuera de esa ruta, pero conviene usar la protección CSRF por defecto de Spring Security.
- **VAL-016 (Media, `docs/reports/REPORT-019.md`):** `java:S2441` (x2) en `HttpSessionOAuthStateStore`: el `Map<String, StoredState>` guardado en `HttpSession` contiene un record no serializable; si el contenedor serializara sesiones, fallaría.
- **VAL-017 (Baja, `docs/reports/REPORT-019.md`):** `java:S6218` (x2) en `MailboxSettings` y `MailAttachment`: records con campo `byte[]` que no sobrescriben `equals`/`hashCode` para comparar el contenido del array.
- **VAL-019 (Baja, `docs/reports/REPORT-022.md`):** `java:S6218` en `TaskResult` de `MailAttachmentDownloadService`: record privado con `byte[]` sin `equals`/`hashCode`/`toString` acorde al contenido del array.

## Alcance
Incluido: eliminar el matcher CSRF personalizado y usar el de Spring Security; hacer serializable el `state` OAuth2 en sesión; resolver los `byte[]` de `MailboxSettings`, `MailAttachment` y `TaskResult`; adaptar pruebas unitarias, de integración y de serialización; actualizar `backend/README.md`.

Excluido: cambios funcionales en autenticación, autorización, CSRF de la API, OAuth2, adjuntos o descarga; cambios de contrato API, esquema, migraciones, configuración o dependencias; cambios en frontend; otros issues Sonar preexistentes ajenos a estos cuatro hallazgos.

## Criterios de aceptación
1. `mvn verify` en `backend/` compila y pasa todas las pruebas; cobertura >= 80% del código nuevo/modificado (JaCoCo).
2. **SEC-010:** `SecurityConfiguration` deja de usar `ApiCsrfProtectionMatcher` y usa el matcher CSRF por defecto de Spring Security; se elimina `ApiCsrfProtectionMatcher` y su test. Las peticiones `POST`, `PUT`, `PATCH` y `DELETE` sin token CSRF válido siguen devolviendo `403 CSRF_TOKEN_INVALID`; `GET`, `HEAD`, `OPTIONS` y `TRACE` siguen exentos y `GET /api/v1/**` no requiere CSRF. Se añade o ajusta prueba de integración que verifica la protección por defecto y la exención de métodos seguros. El issue `java:S4502` queda resuelto.
3. **VAL-016:** `HttpSessionOAuthStateStore.StoredState` implementa `Serializable` con `serialVersionUID` y el mapa guardado en sesión es serializable. Una prueba serializa y deserializa la sesión con un `state` pendiente y verifica que se consume una sola vez, que mantiene cuenta, actor y caducidad, y que tras consumirlo ya no existe. Se mantienen el TTL, el máximo de 5 entradas y la poda de caducados. Los dos issues `java:S2441` quedan resueltos.
4. **VAL-017:** `MailboxSettings` sobrescribe `equals` y `hashCode` comparando el contenido de `tokenEncryptionKey` con `Arrays.equals`/`Arrays.hashCode`, mantiene las copias defensivas y su `toString` sigue redactando credenciales y clave. `MailAttachment` sobrescribe `equals`/`hashCode` según el contenido de `content`, usa copias defensivas en construcción/lectura y su `toString` no vuelca el contenido binario. Las pruebas cubren igualdad por contenido, aislamiento frente a mutaciones externas y ausencia de secretos/contenido en `toString`. Los dos issues `java:S6218` quedan resueltos.
5. **VAL-019:** `TaskResult` de `MailAttachmentDownloadService` resuelve `java:S6218` (comparando el `byte[]` por contenido o sustituyéndolo por una clase privada) sin cambiar el comportamiento de descarga y sin incluir el contenido binario en `toString` ni en logs. El issue `java:S6218` queda resuelto y las pruebas existentes de descarga siguen pasando.
6. El análisis de SonarQube del cambio no deja abiertos los issues asociados a SEC-010, VAL-016, VAL-017 y VAL-019, y no introduce violaciones ni hotspots nuevos en los ficheros modificados.
7. No cambian el contrato OpenAPI, la base de datos, las variables de entorno ni el frontend. `backend/README.md` actualizado para reflejar el uso del matcher CSRF por defecto.
8. Ningún secreto en código ni configuración; las pruebas no imprimen claves, tokens ni contenido de adjuntos.