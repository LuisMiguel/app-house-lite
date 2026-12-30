# DESIGN-038

## Ficha de aprobación (G1)

| | |
|---|---|
| **Qué apruebas** | Cerrar SEC-010, VAL-016, VAL-017 y VAL-019: usar el matcher CSRF por defecto de Spring Security (eliminando `ApiCsrfProtectionMatcher`), hacer serializable el `state` OAuth2 guardado en sesión y corregir la semántica de los `byte[]` en `MailboxSettings`, `MailAttachment` y `TaskResult`, con sus pruebas y README. |
| **Por qué lo decides tú** | El agente no aprueba su propio diseño. Tras tu respuesta se construye y verifica hasta G2 sin más paradas. |
| **Qué cambia** | `SecurityConfiguration` (se elimina `ApiCsrfProtectionMatcher` y su test), `HttpSessionOAuthStateStore`, `MailboxSettings`, `MailAttachment`, `MailAttachmentDownloadService` (`TaskResult`), pruebas unitarias/integración y `backend/README.md`. Sin cambios de contrato API/OpenAPI, base de datos, configuración, variables de entorno, dependencias, frontend ni despliegue. |
| **Riesgos que aceptas** | RSK-240 (Baja): el matcher por defecto exige CSRF también en métodos no seguros de rutas fuera de `/api/v1/**` · RSK-241 (Baja): la serialización del `state` en sesión depende de tipos serializables ya usados · RSK-242 (Baja): las copias defensivas de `MailAttachment` cambian la identidad del array devuelto. |
| **Te señalo** | **ADR-030** (matcher CSRF por defecto; revisa el alcance CSRF de ADR-019). Comportamiento por defecto de CSRF de Spring Security consultado con Context7 (protege cualquier método salvo `GET`/`HEAD`/`OPTIONS`/`TRACE`, en todas las rutas). Sin cambios de dependencias ni imágenes: no se requiere nueva consulta OSV. Completo: - API pública: No - Modelo de datos: No - Seguridad: Sí - Más de un módulo: Sí - Merece ADR: Sí (`ADR-030`). Orden estándar sin desviaciones: `dev → devops → verify → review → G2` (`devops` aplica por Feature aunque no cambie despliegue). |
| **Responde** | `aprobado` · `aprobado con cambios: …` · `rechazado: …` |
| **Resultado** | **Aprobado** · Responsable: la persona que responde a G1 · 2026-12-30 |

## Metadatos

Origen: `docs/backlog/HIST-038.md` · Loop: Feature (`/feature HIST-038`) · Modo: Completo · Rama: `feature/HIST-038-security-quality-debt` · PR: se abrirá tras el primer commit de `dev` · ADR: `docs/adr/ADR-030.md` · Fecha: 2026-12-30

## Alcance

Incluido: eliminar el matcher CSRF personalizado y usar el de Spring Security; hacer serializable el `state` OAuth2 en sesión; resolver los `byte[]` de `MailboxSettings`, `MailAttachment` y `TaskResult`; adaptar pruebas unitarias, de integración y de serialización; actualizar `backend/README.md`.

Excluido: cambios funcionales en autenticación, autorización, CSRF de la API, OAuth2, adjuntos o descarga; cambios de contrato API/OpenAPI, esquema, migraciones, configuración, variables de entorno o dependencias; cambios en frontend; otros issues Sonar preexistentes ajenos a estos cuatro hallazgos (p. ej. `java:S3330` en la cookie `XSRF-TOKEN` legible, exigida por HIST-017).

## Situación actual · Análisis

Definition of Ready comprobada: origen registrado `docs/backlog/HIST-038.md`, alcance claro, 8 criterios de aceptación, prioridad Media y dependencias `HIST-017`, `HIST-019` y `HIST-022` completadas (`DESIGN-017`/`DESIGN-019`/`DESIGN-022`). Árbol de trabajo: solo `utils/` sin seguimiento, ajeno a esta historia; no se incluye en commits. Los hallazgos provienen de los informes citados en el backlog y están abiertos como acción planificada.

Estado actual relevante (solo lectura):

- **SEC-010 (`java:S4502`, `REPORT-017`, `REPORT-022`):** `SecurityConfiguration.java:119-122` registra `.requireCsrfProtectionMatcher(new ApiCsrfProtectionMatcher())`; `ApiCsrfProtectionMatcher.java:13-40` solo protege `POST`/`PUT`/`PATCH`/`DELETE` bajo `/api/v1/**` y exime `GET`/`HEAD`/`OPTIONS`/`TRACE`, dejando sin CSRF cualquier método mutante fuera de `/api/v1/**`. El matcher por defecto de Spring Security protege cualquier método distinto de `GET`, `HEAD`, `OPTIONS` y `TRACE` en todas las rutas (documentación consultada con Context7). `AuthApiIntegrationTest.java:331-482` cubre `403 CSRF_TOKEN_INVALID` en `/api/v1/**`, cookie `XSRF-TOKEN` legible y `GET` exenta; `ApiCsrfProtectionMatcherTest.java` prueba el matcher personalizado. `CsrfException` ya se traduce de forma uniforme a `403 CSRF_TOKEN_INVALID` vía `AuthAccessDeniedHandler`/`GlobalExceptionHandler`; no cambia.
- **VAL-016 (`java:S2441` x2, `REPORT-019`):** `HttpSessionOAuthStateStore.java:27,62,86` guarda en `HttpSession` un `Map<String, StoredState>` (`LinkedHashMap`), donde `StoredState` (`:130-131`) es un record privado que no implementa `Serializable`. El TTL, el máximo de 5 entradas, la poda y el consumo de un solo uso están implementados y cubiertos en `HttpSessionOAuthStateStoreTest.java`, pero no hay prueba de serialización. `Long`, `Instant` y `LinkedHashMap` son serializables.
- **VAL-017 (`java:S6218` x2, `REPORT-019`):** `MailboxSettings.java:19-49,94-104` ya hace copia defensiva de `tokenEncryptionKey` en construcción y lectura y redacta `toString`, pero el `equals`/`hashCode` heredados del record comparan el array por referencia. `MailAttachment.java:6` es un record sin copias defensivas, sin `equals`/`hashCode` por contenido y con `toString` por defecto. `MailAttachmentContent.java:16-62` es el patrón ya usado en el módulo (copia defensiva, `Arrays.equals`/`Arrays.hashCode`, `toString` redactado).
- **VAL-019 (`java:S6218`, `REPORT-022`):** `MailAttachmentDownloadService.java:574` declara `private record TaskResult(MailAttachmentRecord record, byte[] content)` sin `equals`/`hashCode`/`toString` acordes al contenido; se usa en `:362-380` y `:473` como resultado interno de `FutureTask`, sin compararse ni registrarse.
- **Documentación:** `backend/README.md:103,586-592,1402` describen el matcher personalizado y el alcance solo en `/api/v1/**`; deben reflejar el matcher por defecto.

## Solución (Completo)

1. **SEC-010 · CSRF con el matcher por defecto de Spring Security (CA2, CA6).**
   - En `SecurityConfiguration.securityFilterChain` retirar `.requireCsrfProtectionMatcher(new ApiCsrfProtectionMatcher())`; conservar `CookieCsrfTokenRepository.withHttpOnlyFalse()`, `CsrfTokenRequestAttributeHandler` con `setCsrfRequestAttributeName(null)`, `PUBLIC_PATHS`, `logout().disable()` y el manejo uniforme de `CsrfException` (`CSRF_TOKEN_INVALID`). Actualizar el javadoc de la clase para indicar que la protección CSRF usa el matcher por defecto y cubre los métodos no seguros.
   - Eliminar `backend/src/main/java/com/apphouse/auth/infrastructure/security/ApiCsrfProtectionMatcher.java` y `backend/src/test/java/com/apphouse/auth/infrastructure/security/ApiCsrfProtectionMatcherTest.java`.
   - En `AuthApiIntegrationTest` mantener los tests existentes de `403 CSRF_TOKEN_INVALID` en `POST`/`PUT`/`PATCH`/`DELETE` de `/api/v1/**` y de `GET` exenta, y añadir/ajustar pruebas de integración que verifiquen: (a) la protección por defecto también rechaza sin CSRF un método no seguro de una ruta fuera de `/api/v1/**` (p. ej. `POST /login/oauth2/code/google` devuelve `403 CSRF_TOKEN_INVALID`, sin sesión válida ni efecto); (b) `GET`, `HEAD`, `OPTIONS` y `TRACE` no devuelven `403 CSRF_TOKEN_INVALID` (para `HEAD`/`OPTIONS`/`TRACE` se comprueba explícitamente que no es el error CSRF); (c) `GET /api/v1/**` autenticada sigue funcionando sin CSRF (p. ej. `GET /api/v1/auth/me`).
   - Riesgo conocido y fuera de alcance: `java:S3330` en la cookie `XSRF-TOKEN` legible por JavaScript es preexistente y exigido por el contrato de HIST-017; no se modifica.

2. **VAL-016 · `StoredState` y mapa serializables (CA3).**
   - `HttpSessionOAuthStateStore.StoredState` (`private record`) declara `implements Serializable` y `private static final long serialVersionUID = 1L`; sus componentes (`Long`, `Long`, `Instant`) ya son serializables. El atributo de sesión sigue siendo un `LinkedHashMap<String, StoredState>` serializable.
   - Sin cambios de comportamiento: mismo TTL, máximo de 5 entradas, poda de caducadas, consumo único, clave aleatoria y limpieza del atributo cuando queda vacío.
   - Prueba en `HttpSessionOAuthStateStoreTest`: con un `state` pendiente, serializar y deserializar el atributo de sesión (`Map`) con `ObjectOutputStream`/`ObjectInputStream` (el `MockHttpSession` de pruebas no es serializable; el mapa es lo que persiste la sesión), reinyectarlo en una sesión nueva y verificar que se consume una sola vez, conserva `accountId`, `actorId` y caducidad (consumo antes de expirar devuelve el `OAuthState`; segundo consumo vacío; atributo eliminado) y que tras la caducidad el `state` deserializado se rechaza y se consume. Verificar explícitamente que `StoredState` es `Serializable` (la serialización del mapa lo demuestra).

3. **VAL-017 · `byte[]` con igualdad por contenido y redacción (CA4).**
   - `MailboxSettings`: sobrescribir `equals`/`hashCode` con `Objects.equals` para los campos no array y `Arrays.equals`/`Arrays.hashCode` para `tokenEncryptionKey`; mantener la copia defensiva en el constructor canónico y en el accesor `tokenEncryptionKey()` y el `toString` actual, que redacta `clientId`, `clientSecret` y `tokenEncryptionKey` con `***`.
   - `MailAttachment`: en el constructor compacto clonar `content` solo si no es nulo (se mantiene la aceptación de nulo actual, comprobada en `MailAttachmentDownloadService`); el accesor `content()` devuelve una copia defensiva (o `null`); `equals`/`hashCode` comparan `filename`, `mimeType` y `content` con `Objects.equals` y `Arrays.equals`/`Arrays.hashCode`; `toString` no vuelca el contenido binario (`content=***`, sin lanzar con nulo).
   - Pruebas: `MailboxSettingsTest` (igualdad por contenido, distinta clave no es igual, `hashCode` coherente, clave ausente en `toString`, copias defensivas existentes); `MailboxDomainModelTest`/`MailboxDomainModelTest` de `MailAttachment` (igualdad por contenido, desigual por contenido/filename/mimeType, `hashCode` coherente, mutar el array de entrada o el devuelto no altera el registro, `toString` sin bytes ni contenido literal). Mantener sin cambios de aserciones las pruebas existentes.

4. **VAL-019 · `TaskResult` sin contrato de array (CA5).**
   - Sustituir el `private record TaskResult(MailAttachmentRecord record, byte[] content)` por una clase privada estática `TaskResult` con campos `MailAttachmentRecord record` y `byte[] content`, constructor y accesores `record()`/`content()`; los usos existentes en `executeDownloadAndWait`/`downloadTask` no cambian. No sobrescribe `equals`/`hashCode`/`toString` (el `toString` de `Object` no incluye el contenido binario) y no se registra en logs; se elimina la violación `java:S6218` sin alterar la descarga.
   - Mantener intactas las pruebas existentes de descarga (`MailAttachmentDownloadServiceTest`, `MailAttachmentDownloadApiIntegrationTest`, `MailAttachmentSchedulerIntegrationTest`) y comprobar que siguen pasando; si alguna cubre logs, conservar la ausencia de contenido.

5. **Documentación (CA7).**
   - `backend/README.md`: actualizar el párrafo de «Sesión, cookies y CSRF» (matcher por defecto de Spring Security: protege los métodos no seguros en todas las rutas, con `GET`/`HEAD`/`OPTIONS`/`TRACE` exentos y el mismo contrato `XSRF-TOKEN`/`X-XSRF-TOKEN` y `403 CSRF_TOKEN_INVALID`); retirar `ApiCsrfProtectionMatcher` del árbol de arquitectura y de la descripción de pruebas; mencionar que el `state` OAuth2 en sesión es serializable y que los records con `byte[]` comparan/redactan por contenido si se documenta en las secciones de `mailbox`; añadir entrada en el historial de cambios si el documento lo mantiene.
   - No se toca OpenAPI (`docs/api/*`), `application*.yml`, `.env.example`, `docker-compose.yml`, `Dockerfile` ni frontend.

6. **Pruebas y verificación (CA1, CA6, CA8).**
   - `mvn verify` en `backend/` compila y pasa todas las pruebas; cobertura ≥ 80 % del código nuevo/modificado (JaCoCo, gate 3); sin duplicación ni issues nuevos en los ficheros tocados (gate 4/6); todos los CA con evidencia (gate 5).
   - Pruebas deterministas, sin secretos reales ni impresión de claves, tokens o contenido de adjuntos; los datos de prueba de adjuntos son arrays sintéticos y las contraseñas/claves siguen siendo ficticias.
   - `verify` comprobará el análisis Sonar del cambio (CA6) y la ausencia de cambios en contrato OpenAPI, BD, variables de entorno y frontend (CA7).

## Componentes, APIs y datos afectados

| Elemento | Cambio |
|---|---|
| `auth/infrastructure/security/SecurityConfiguration.java` | Retirar `requireCsrfProtectionMatcher(new ApiCsrfProtectionMatcher())`; CSRF con matcher por defecto de Spring Security; javadoc actualizado. |
| `auth/infrastructure/security/ApiCsrfProtectionMatcher.java` y su test | Se eliminan (CA2). |
| `auth/api/AuthApiIntegrationTest.java` | Pruebas de protección por defecto fuera de `/api/v1/**` y de exención de `GET`/`HEAD`/`OPTIONS`/`TRACE`; se conservan las de `403 CSRF_TOKEN_INVALID` en mutantes de `/api/v1/**`. |
| `mailbox/infrastructure/oauth/HttpSessionOAuthStateStore.java` | `StoredState` implementa `Serializable` con `serialVersionUID`; sin cambios de TTL, límite, poda ni consumo. |
| `mailbox/infrastructure/oauth/HttpSessionOAuthStateStoreTest.java` | Prueba de serialización/deserialización del mapa de sesión y consumo único conservando cuenta, actor y caducidad. |
| `mailbox/infrastructure/config/MailboxSettings.java` | `equals`/`hashCode` con `Arrays.*`; se mantienen copias defensivas y `toString` redactado. |
| `mailbox/domain/model/MailAttachment.java` | Copias defensivas de `content`, `equals`/`hashCode` por contenido y `toString` sin contenido binario. |
| `mailbox/application/service/MailAttachmentDownloadService.java` | `TaskResult` pasa de record a clase privada estática con accesores; sin cambios de comportamiento. |
| `MailboxSettingsTest`, `MailboxDomainModelTest` (u otra prueba de modelo `mailbox`) | Nuevas pruebas de igualdad por contenido, aislamiento y redacción; tests existentes intactos. |
| `backend/README.md` | CSRF con matcher por defecto, árbol de arquitectura y descripción de pruebas actualizados; historial si aplica. |
| APIs / OpenAPI / BD / configuración / despliegue / frontend | Sin cambios. |
| Dependencias | Sin cambios (no aplica consulta OSV). |

## Modo y escalado (cinco condiciones evaluadas)

Feature ⇒ Modo Completo.

- API pública: **No** — sin endpoints, DTOs ni OpenAPI nuevos; el contrato de CSRF de la API (`/api/v1/**`) no cambia y solo se amplía la protección por defecto a métodos no seguros de otras rutas.
- Modelo de datos: **No** — sin migraciones ni entidades.
- Seguridad: **Sí** — se refuerza CSRF con el matcher por defecto, se hace serializable el estado OAuth2 en sesión y se evita exponer `byte[]` en igualdad/`toString`.
- Más de un módulo: **Sí** — `auth` (seguridad/CSRF), `mailbox` (oauth, configuración, dominio, aplicación), pruebas y documentación.
- Merece ADR: **Sí** — `ADR-030` revisa el alcance CSRF fijado en ADR-019.

El orden estándar `dev → devops → verify → review → G2` encaja sin desviaciones. `devops` aplica por ser Feature (siempre) aunque no haya cambios de artefactos de despliegue.

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|---|---|---|---|
| RSK-240 | El matcher CSRF por defecto exige token también en métodos no seguros distintos de `GET`/`HEAD`/`OPTIONS`/`TRACE` fuera de `/api/v1/**` (p. ej. un `POST` a `/login/oauth2/code/google` o `/error`), donde antes no se exigía. | Baja | Es la protección deseada por SEC-010; los flujos OAuth2 y de salud usan `GET`; se cubre con prueba de integración que verifica la protección por defecto y la exención de métodos seguros sin cambiar el contrato de `/api/v1/**`. |
| RSK-241 | La serialización del `state` en sesión podría fallar si en el futuro se añaden tipos no serializables al mapa. | Baja | `StoredState` implementa `Serializable` con `serialVersionUID` y solo contiene `Long`/`Instant`; prueba de ida y vuelta del mapa de sesión con consumo único y caducidad. |
| RSK-242 | Las copias defensivas de `MailAttachment.content()` cambian la identidad del array devuelto y podrían afectar a un consumidor que esperase la misma referencia. | Baja | Ningún consumidor muta el array devuelto (se comprueba en descarga y procesadores); se mantiene la aceptación de `content` nulo y las pruebas existentes de descarga/procesador se ejecutan sin cambios. |

## Plan y etapas

| # | Tarea | Backend/Frontend | TANDA |
|---|---|---|---|
| 1 | `dev`: SEC-010 — retirar `ApiCsrfProtectionMatcher` de `SecurityConfiguration`, eliminar `ApiCsrfProtectionMatcher.java` y su test, ajustar/añadir pruebas de integración de protección por defecto y exención de métodos seguros en `AuthApiIntegrationTest`. | Backend | 1 |
| 2 | `dev`: VAL-016 — `StoredState` serializable con `serialVersionUID` y prueba de serialización/deserialización y consumo único del estado en sesión. | Backend | 1 |
| 3 | `dev`: VAL-017 y VAL-019 — `equals`/`hashCode`/`toString` y copias defensivas en `MailboxSettings`, `MailAttachment` y `TaskResult` (clase privada), con pruebas unitarias de igualdad, aislamiento y redacción; sin cambiar el comportamiento de descarga. | Backend | 1 |
| 4 | `dev`: documentación — actualizar `backend/README.md` (CSRF por defecto, árbol y pruebas; `state` serializable y records si procede) e historial si aplica. | Backend/docs | 1 |
| 5 | `devops`: confirmar que `docker-compose.yml`, `Dockerfile`, `application*.yml`, `.env.example`, variables de entorno e imágenes no cambian y que no hay secretos; registrar la sección Operación del REPORT (sin medición de despliegue por no haber cambios). | Operación/docs | — |
| 6 | `verify`: gates aplicables (1-8, 11; 9-10 no aplican en Feature), cobertura JaCoCo ≥ 80 % en nuevo/modificado, Sonar del cambio (CA6), contraste de CA1-CA8 y secciones de calidad/seguridad del REPORT. | Backend/docs | — |
| 7 | `review`: auditar REPORT, coherencia, riesgos y trazabilidad, y preparar la ficha G2 con recomendación. | — | — |

Etapas: dev ✔ · devops: Sí (Feature siempre; sin cambios de despliegue, confirma estáticamente la ausencia de cambios en artefactos de despliegue y secretos; sección Operación del REPORT) · verify ✔ · review ✔.

Sin despliegue: no hay medidas de imagen, salud ni arranque nuevas que fijar; `devops` solo verifica que no se modifican los artefactos de despliegue ni variables de entorno.

## Trazabilidad

Origen `docs/backlog/HIST-038.md` (SEC-010 de `REPORT-017`, VAL-016/VAL-017 de `REPORT-019`, VAL-019 de `REPORT-022`) → este `DESIGN-038` / `ADR-030` → implementación en `auth` y `mailbox` + pruebas → `docs/reports/REPORT-038.md` → PR.
