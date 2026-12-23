# DESIGN-005

## Metadatos

| Campo | Valor |
|---------|---------|
| Diseño | DESIGN-005 |
| Tipo de Loop | Feature |
| Modo | Completo |
| Elemento de origen | HIST-005 — Completitud y observabilidad de evidencias de despliegue (E1) y consumo de recursos (`docs/backlog/HIST-005.md`). Origen en HIST-002: DEP-001, DEP-003, DEP-004, DEP-007 y DEP-008 (`DEPLOYMENT-002.md`); VAL-007, VAL-009 y VAL-011 (`VALIDATION-002.md`), registrados en `REVIEW-002.md` |
| Pull Request | Pendiente — rama `feature/hist-005-e1-observability` creada desde `master` (`0e59b2f`); no hay Development y la PR la abre la persona al publicar la rama (ver plan) |
| ADR relacionados | Ninguno — el orden estándar del Loop Feature encaja (sin desviación que requiera ADR) |
| Autor | Architecture Harness (agente `architecture`) |
| Fecha | 2026-12-16 |
| Iteración | 1 |

## Resumen

HIST-005 cierra la deuda de evidencia de operación de HIST-002 **sin tocar código de aplicación ni
artefactos de despliegue**. Sustituye el guion de captura E1 por una **ejecución limpia y única** que:

1. declara `docker version`, `docker compose version` y un único `git rev-parse HEAD` (CA1);
2. registra `Id`, `RepoDigests` y tamaño exacto en bytes de la imagen final desplegada (CA2);
3. captura `docker inspect --format "{{json .State.Health}}"` inmediatamente tras el primer sondeo
   `healthy`, dentro de un bloque de código con encabezado (CA3);
4. registra `docker stats --no-stream` y `.State.OOMKilled` en arranque y bajo petición para
   confirmar que `mem_limit: 512m` y `pids_limit: 256` son suficientes (CA4).

El guion vigente se define en este DESIGN-005. La persona lo ejecuta en Windows con Docker Desktop y
pega la salida cruda sustituyendo por completo `docs/evidence/E1-HIST-002.md` (histórico conservado en
Git). Documentation transcribe después el guion a `docs/operations/despliegue.md` y añade una adenda
fechada en `docs/design/DESIGN-002.md` que referencia DESIGN-005, sin cambiar decisiones de HIST-002.

**Orden de Harness.** El orden estándar del Loop Feature encaja: se omiten Development Backend y
Development Frontend porque el alcance excluye código; la evidencia la aporta la persona antes de
Validation; DevOps se ejecuta en **una sola fase** en su posición estándar (después de Documentation)
porque no crea ningún artefacto (a diferencia de HIST-002/HIST-004, donde DevOps Fase A autoraba
`Dockerfile`/`.dockerignore`). No se requiere ADR por desviación de orden.

**Entorno sin Docker.** Este contenedor no tiene Docker ni Docker Compose; las mediciones y
escaneos de imagen los aporta la persona en Windows (regla 12 de `AGENTS.md`). No se estima ni
completa ninguna cifra (regla 7).

**Versiones.** El diseño no fija ni cambia versiones de plataforma, dependencias ni imágenes; solo
registra las versiones del motor que la persona tenga instaladas. La consulta de control OSV no pudo
ejecutarse en esta sesión (`Permission denied: shell`); se registra en RSK-059 y no es bloqueante al no
haber cambio de versiones.

### Definition of Ready

| Criterio | Evidencia en HIST-005 | Estado |
|---|---|---|
| Contexto: elemento de origen | `docs/backlog/HIST-005.md`; origen HIST-002 con hallazgos DEP-001, DEP-003, DEP-004, DEP-007, DEP-008 (`docs/reports/DEPLOYMENT-002.md`), VAL-007, VAL-009, VAL-011 (`docs/reports/VALIDATION-002.md`) y registro en `docs/reports/REVIEW-002.md` | Cumple |
| Alcance: descripción clara | Secciones «Descripción» y «Alcance» con incluido y excluido explícitos | Cumple |
| Aceptación: criterios | 4 criterios de aceptación numerados (CA1–CA4) | Cumple |
| Dependencias | «Dependencias: HIST-002 aprobado». HIST-002 está aprobado y cerrado en `master` (REVIEW-002, decisión final 2026-12-14); sus artefactos de despliegue están versionados y vigentes | Cumple |
| Prioridad | «Prioridad: Media» | Cumple |

### Modo

Loop Feature ⇒ modo **Completo** conforme a `docs/framework/harness/architecture.md`. Se registra
igualmente la evaluación de las cinco condiciones de escalado (más abajo), que confirmarían el modo
Completo si el Loop fuera Bugfix o Refactor.

## Alcance

### Incluido

- Definición del **guion E1 limpio** (PowerShell para Windows) en este DESIGN-005, con los pasos `[0]`–`[8]`
  de una ejecución única y las capturas nuevas de CA1–CA4.
- **Ejecución limpia** por una persona en Windows sobre el commit de la rama, pegando la salida cruda
  en `docs/evidence/E1-HIST-002.md` con encabezados y bloques de código; el fichero **sustituye** su
  contenido anterior (sin restos de ejecuciones previas) y se versiona antes de Validation.
- Actualización del guion de captura E1 en `docs/design/DESIGN-002.md` (adenda fechada que referencia
  DESIGN-005, sin cambiar decisiones aprobadas de HIST-002) y en `docs/operations/despliegue.md`
  (script y resultados de la ejecución limpia), realizada por Documentation.
- Actualización de la trazabilidad e historial de `docs/operations/despliegue.md` y sincronización de
  DESIGN-005 si procede, sin alterar decisiones.
- Informes de los Harness del Loop: `VALIDATION-005`, `SECURITY-005`, `DEPLOYMENT-005` y `REVIEW-005`.
- Verificación de regresión sin cambios de código (`mvn -B clean verify` en `backend/`) como
  comprobación de que el backend no se altera.

### Excluido

- Cualquier cambio en `backend/src/**`, `backend/pom.xml`, pruebas, configuración de la aplicación
  (`application*.yml`) o `frontend/**`.
- Cambios en `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`,
  `.gitattributes`, `.gitignore`, imágenes base, puertos, health check o política de reinicio.
- Cambiar `mem_limit: 512m` o `pids_limit: 256` **salvo que la medición demuestre insuficiencia**
  (en ese caso se detiene el Loop y se vuelve a Architecture para aprobar el cambio; no se cambia
  directamente).
- Nuevos endpoints o métricas de aplicación (Actuator sigue exponiendo `health,info`); CI/CD, registro
  de imágenes, publicación/`push` de la imagen o digest de registro; base de datos, PostgreSQL, Redis.
- Publicar/commitear desde agentes o tocar historial publicado; la rama y la PR las publica/abre la
  persona.
- Cambios de PR/metadatos o normalización de commits (HIST-006) y Maven Wrapper (HIST-007).

## Situación actual

- `docs/evidence/E1-HIST-002.md` (372 líneas, versionado) mezcla **tres ejecuciones** con commits
  distintos (`4de421c`, `4e3dc96`, `dca4bdd`) sin delimitar, conserva restos de bloques anteriores y
  repite el bloque de recuperación (VAL-009). No contiene `docker version` ni
  `docker compose version` (VAL-007 / DEP-001), ni `RepoDigests` (DEP-004), ni `docker stats` ni
  `.State.OOMKilled` (DEP-003). El último volcado de `.State.Health` está pegado al final sin bloque de
  código ni encabezado, fuera de una ejecución limpia y capturado 808,5 s después de `StartedAt`
  (VAL-011 / DEP-008).
- `docs/design/DESIGN-002.md` contiene el guion E1 anterior en la sección «Medición en Windows
  (evidencia E1)» (líneas 389–475); `docs/operations/despliegue.md` documenta métricas, límites y
  reproducibilidad por digest, pero **no contiene el guion E1 completo**; sus §4.3/§4.4 y §9 citan los
  valores de E1.
- Los artefactos de despliegue están cerrados y no cambian desde HIST-004: `backend/Dockerfile`,
  `backend/.dockerignore` (con `.env` y `*.env`), `docker-compose.yml` (`mem_limit: 512m`,
  `pids_limit: 256`, health check de readiness, `restart: unless-stopped`), `.env.example`,
  `.gitattributes` y `.gitignore`. La rama de trabajo se creó en `0e59b2f` (último commit de `master`,
  PR #8 de HIST-004); árbol limpio y sin PR todavía para HIST-005.
- En este contenedor no hay Docker ni Docker Compose (`command -v docker` sin salida en informes
  previos) y el shell de esta sesión rechazó `curl` con `Permission denied: shell`; no se pueden
  ejecutar ni el guion E1 ni la consulta OSV desde aquí.

## Causa raíz (solo Bugfix)

N/A (Loop Feature).

## Línea base y motivación (solo Refactor)

N/A (Loop Feature).

## Solución propuesta

### 1. Guion E1 limpio (ejecución única en Windows)

Norma para esta ejecución: se ejecuta **una sola vez**, desde la raíz del repositorio, en PowerShell
con Docker Desktop iniciado, sobre el commit de la rama con el árbol limpio y sin `.env`. Si algún paso
falla o la evidencia resulta inválida, se repite la ejecución completa y se sustituye el fichero entero
(no se mezclan ejecuciones). El guion llama a `git rev-parse HEAD` **una sola vez**.

```powershell
# run-E1.ps1 (local, no versionado) — ejecutar desde la raíz de app-house en Windows PowerShell.
# Requisitos: rama feature/hist-005-e1-observability en el commit a medir, árbol limpio, Docker Desktop
# iniciado, sin .env. Si algo falla, repetir la ejecución completa; no mezclar salidas.

$image   = 'app-house-backend:0.1.0'
$baseUrl = 'http://127.0.0.1:8082'

# [0] Entorno y commit (CA1): un único git rev-parse HEAD en toda la ejecución
Write-Output '=== [0] Commit, estado del arbol, entorno y versiones del motor ==='
git rev-parse HEAD
git status --porcelain
Test-Path .env
docker version
docker compose version

# [1] Limpieza previa y build limpio cronometrado (paso E1 existente)
Write-Output '=== [1] Limpieza previa y build limpio cronometrado ==='
docker compose down --remove-orphans
docker compose ps -a
$sw = [System.Diagnostics.Stopwatch]::StartNew()
docker compose build --no-cache
$buildExit = $LASTEXITCODE
$sw.Stop()
Write-Output ("Build ExitCode: {0}" -f $buildExit)
Write-Output ("Build TotalSeconds: {0}" -f $sw.Elapsed.TotalSeconds)
if ($buildExit -ne 0) { throw 'Build fallido' }

# [2] Metadatos de la imagen final (CA2)
Write-Output '=== [2] Metadatos de la imagen final y tamano exacto en bytes ==='
docker image inspect $image --format "{{.Id}}"
docker image inspect $image --format "{{json .RepoDigests}}"
docker image inspect $image --format "{{.Size}}"
docker images app-house-backend --format "{{.Repository}}:{{.Tag}} {{.Size}}"

# [3] Despliegue limpio hasta healthy y log de sondas inmediato (CA3)
Write-Output '=== [3] Despliegue limpio hasta healthy ==='
docker compose down --remove-orphans
docker compose ps -a
$t0 = Get-Date
docker compose up -d --force-recreate
$id = docker compose ps -q backend

# Muestra de docker stats concurrente al arranque (CA4, escenario arranque)
$startupStats = Start-Job -ScriptBlock { param($cid) docker stats --no-stream $cid } -ArgumentList $id

$deadline = (Get-Date).AddSeconds(180)
do {
  Start-Sleep -Milliseconds 500
  $status = docker inspect --format "{{.State.Health.Status}}" $id 2>$null
} until ($status -eq 'healthy' -or (Get-Date) -gt $deadline)
$t1 = Get-Date
Write-Output ("Despliegue hasta healthy: {0} s" -f ($t1 - $t0).TotalSeconds)
if ($status -ne 'healthy') { throw 'El contenedor no alcanzo healthy en 180 s' }

# Volcado inmediato del log de sondas: justo tras detectar healthy
Write-Output '=== [3.1] .State.Health inmediatamente tras healthy ==='
docker inspect --format "{{json .State.Health}}" $id
Write-Output '=== [3.2] Referencias temporales y estado ==='
docker inspect --format "{{.Created}} {{.State.StartedAt}} {{.State.Health.Status}}" $id

# [3.3] Consumo en arranque: resultado de la muestra lanzada durante el arranque
Write-Output '=== [3.3] Consumo en arranque (docker stats --no-stream) ==='
Wait-Job $startupStats | Out-Null
Receive-Job $startupStats
Remove-Job $startupStats

# [4] Estado, política de reinicio y límites efectivos
Write-Output '=== [4] Estado, politica de reinicio, limites y OOMKilled ==='
docker compose ps
docker inspect --format "{{.HostConfig.RestartPolicy.Name}} {{.RestartCount}} {{.State.OOMKilled}} {{.State.Status}} {{.State.Health.Status}}" $id
docker inspect --format "{{.HostConfig.Memory}} {{.HostConfig.PidsLimit}}" $id
docker inspect --format "{{.State.OOMKilled}}" $id

# [5] Red y verificación funcional
Write-Output '=== [5] Red y verificacion funcional ==='
docker port $id
(Invoke-WebRequest "$baseUrl/api/v1/ping" -UseBasicParsing).Content
(Invoke-WebRequest "$baseUrl/actuator/health/readiness" -UseBasicParsing).Content

# [6] Carga de peticiones y consumo bajo petición (CA4, escenario bajo petición)
Write-Output '=== [6] Carga de peticiones y consumo bajo peticion ==='
$jobs = @()
1..4 | ForEach-Object {
  $jobs += Start-Job -ScriptBlock {
    param($uri, $seconds)
    $end = (Get-Date).AddSeconds($seconds)
    $ok = 0; $err = 0
    while ((Get-Date) -lt $end) {
      try {
        Invoke-WebRequest -Uri $uri -UseBasicParsing -TimeoutSec 5 | Out-Null
        $ok++
      } catch { $err++ }
    }
    "OK=$ok ERR=$err"
  } -ArgumentList "$baseUrl/api/v1/ping", 10
}
Start-Sleep -Seconds 2
Write-Output '=== [6.1] docker stats --no-stream bajo peticion ==='
docker stats --no-stream $id
$jobs | Wait-Job | Out-Null
$jobs | Receive-Job
$jobs | Remove-Job
Write-Output '=== [6.2] OOMKilled y estado tras la carga ==='
docker inspect --format "{{.State.OOMKilled}} {{.RestartCount}} {{.State.Status}} {{.State.Health.Status}}" $id
docker inspect --format "{{.State.OOMKilled}}" $id

# [7] Endurecimiento, configuración efectiva y ausencia de secretos (paso E1 existente)
Write-Output '=== [7] Endurecimiento, configuracion efectiva y secretos ==='
docker compose exec -T backend id
docker compose exec -T backend sh -c "touch /tmp/probe && echo tmp-ok"
docker compose exec -T backend sh -c "touch /app/probe"   # debe fallar: Read-only file system
docker compose config
docker history --no-trunc $image

# [8] OSV de la imagen final (paso E1 existente)
Write-Output '=== [8] OSV de la imagen final ==='
osv-scanner --version
osv-scanner scan image $image
# Alternativa si osv-scanner no está instalado: docker scout cves app-house-backend:0.1.0
```

Notas de ejecución:

- La muestra de arranque es un `docker stats --no-stream` lanzado en segundo plano inmediatamente tras
  `docker compose up -d`; se imprime en `[3.3]` para no demorar el sondeo ni el volcado `[3.1]`. El
  sondeo de salud sigue siendo cada 500 ms y el volcado `.State.Health` se hace en cuanto se observa
  `healthy`.
- La carga de `[6]` son 4 trabajos en paralelo durante 10 s contra `GET /api/v1/ping`; la muestra
  `docker stats --no-stream` se toma durante la carga. No escribe datos ni cambia el estado.
- `docker compose down --remove-orphans` y `touch /app/probe` pueden escribir avisos de PowerShell en
  el flujo de error (`NativeCommandError`); son ruido de formato y no alteran la salida. Se pega igual
  que se obtiene.
- `osv-scanner` es el de la evidencia previa (`2.7.1` en E1-HIST-002); si no está instalado se usa la
  alternativa `docker scout cves app-house-backend:0.1.0`.

### 2. Formato de `docs/evidence/E1-HIST-002.md` (ejecución limpia)

El fichero se **sustituye por completo** con la salida cruda de la ejecución limpia. Se conserva el
histórico anterior solo en Git (la versión previa está commiteada; `git show <commit>:
docs/evidence/E1-HIST-002.md`). La estructura obligatoria es encabezados Markdown con un bloque de
código por paso, sin texto de ejecuciones anteriores:

````markdown
# E1-HIST-002 — Ejecución limpia HIST-005 (aportada por la persona)

## 0. Commit, estado del árbol, entorno y versiones del motor
```text
<salida de [0]: un único git rev-parse HEAD; git status --porcelain; Test-Path .env;
 docker version; docker compose version>
```

## 1. Limpieza previa y build limpio cronometrado
```text
<salida de [1]>
```

## 2. Metadatos de la imagen final y tamaño exacto en bytes
```text
<salida de [2]: Id, RepoDigests (JSON literal, aunque sea []), Size en bytes>
```

## 3. Despliegue limpio hasta `healthy`
```text
<salida de [3]: tiempo, Created/StartedAt/Status>
```
### 3.1 Log de sondas `.State.Health` inmediatamente tras `healthy`
```json
<salida literal de docker inspect --format "{{json .State.Health}}" ...>
```
### 3.2 Consumo en arranque (`docker stats --no-stream`) y `.State.OOMKilled`
```text
<salida de [3.3] y [4]>
```

## 4. Red y verificación funcional
```text
<salida de [5]>
```

## 5. Consumo bajo petición (`docker stats --no-stream`) y `.State.OOMKilled`
```text
<salida de [6]: stats durante la carga, OK/ERR de los trabajos y OOMKilled/RestartCount tras la carga>
```

## 6. Endurecimiento, configuración efectiva y secretos
```text
<salida de [7]>
```

## 7. OSV de la imagen final
```text
<salida de [8]>
```
````

Criterios de validez de la evidencia (Validation y Security los comprueban):

1. **Unicidad y limpieza (CA1 / VAL-009)**: el fichero contiene una sola ejecución, un único commit
   declarado (salida de un solo `git rev-parse HEAD`), un solo bloque `docker version` y uno de
   `docker compose version`, y **ningún resto** de ejecuciones anteriores. Si falta una sección o
   aparece un segundo commit, la evidencia no es válida y se repite completa.
2. **Coherencia de artefactos**: el commit declarado debe corresponder a la rama revisada; entre ese
   commit y `HEAD` solo puede haber cambios en `docs/` (evidencia/documentación/informes), nunca en
   `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`,
   `.gitattributes`, `.gitignore`, `backend/pom.xml`, `backend/src` ni `frontend`. Se comprueba con
   `git diff --stat <commit>..HEAD -- …` vacío para esos artefactos.
3. **Imagen final (CA2)**: deben constar `Id` (`sha256`), `RepoDigests` (JSON literal; si la imagen
   local no se ha publicado puede ser `[]`, y se registra tal cual, sin inventar) y `Size` en bytes
   exactos. `Id` y tamaño deben ser coherentes con los de la imagen desplegada en `[4]`.
4. **Log de sondas (CA3 / VAL-011 / DEP-008)**: el volcado `.State.Health` está bajo el encabezado
   `3.1` y dentro de un bloque de código; debe incluir `"Status":"healthy"`, las sondas con
   `Start`/`End`/`ExitCode`, y la última sonda debe ser `ExitCode 0` y estar dentro de la ventana de
   despliegue (su `End` no puede ser cientos de segundos posterior a `StartedAt`/`t1`). Si falta la
   sonda de transición o el volcado no es contemporáneo, se repite la ejecución.
5. **Recursos (CA4)**: debe constar `docker stats --no-stream` en arranque y bajo petición y
   `.State.OOMKilled` (en ambos escenarios) con `RestartCount 0`; `HostConfig.Memory` = `536870912`
   (512 MiB) y `HostConfig.PidsLimit` = `256`. La memoria y PIDs observados deben quedar por debajo de
   los límites y sin OOM. Si el consumo demuestra insuficiencia (`OOMKilled: true`, reinicios, o
   valores que agotan el límite), **no se cambian los límites en este Loop**: se registra el hallazgo,
   se detiene el Loop y se vuelve a Architecture para decidir el ajuste (el alcance excluye cambiarlos
   salvo que la medición demuestre insuficiencia).
6. **Integridad**: la salida se pega literal, sin editar cifras ni completar huecos; la aporta la
   persona (regla 12 de `AGENTS.md`) y se versiona en la rama antes de invocar Validation. Los agentes
   la citan; no la estiman, completan ni corrigen.

### 3. Actualización documental (Documentation, sin cambiar decisiones)

- `docs/operations/despliegue.md`: publicar el guion E1 de la sección 1 (idéntico al aprobado), la
  estructura de evidencia de la sección 2 y los valores de la ejecución limpia (citando
  `docs/evidence/E1-HIST-002.md` como aportada por la persona); actualizar §9 (métricas), §10 (límites
  conocidos: versiones del motor, digest/Id, stats/OOM) y §11/trazabilidad/historial.
- `docs/design/DESIGN-002.md`: añadir una **adenda fechada** que indique que, para la evidencia E1
  nueva de HIST-005, el guion vigente es el de DESIGN-005; conservar el texto y las decisiones
  históricas de HIST-002. No se altera ninguna decisión aprobada de HIST-002 (imagen, puertos, límites,
  health check, recuperación, criterios). Si Documentation detecta que eso cambia una decisión, se
  detiene y escala a Re-validación (`governance.md`) en lugar de modificarla.
- Sincronización de DESIGN-005 con lo implementado por Documentation (tarea de cierre), sin alterar
  decisiones.

### 4. Orden de Harness (sin desviación)

Orden estándar del Loop Feature (`docs/framework/loops/feature.md`):

```text
Architecture (Completo) → Aprobación de diseño (persona responsable)
→ Persona (Windows): ejecución limpia E1 → docs/evidence/E1-HIST-002.md   [evidencia, no Harness]
→ Persona: publicar rama y abrir PR vinculada a HIST-005                  [Git Standard; no hay Development]
→ Validation        (verifica CA1–CA4 y regresión `mvn -B clean verify`; VALIDATION-005)
→ Security          (revisa integridad, secretos, versiones/imágenes; SECURITY-005)
→ Documentation     (guion y resultados en docs/operations/despliegue.md; adenda en DESIGN-002; sincroniza DESIGN-005)
→ DevOps            (fase única: verifica y emite DEPLOYMENT-005)
→ Review            (prepara REVIEW-005 y recomendación; sin decisión final)
→ Persona responsable: decisión final de REVIEW-005 y merge (si procede)
```

Motivos y no desviación:

- **Development Backend y Frontend se omiten** porque el alcance excluye `backend/src`, `backend/pom.xml`,
  pruebas, configuración y `frontend/` (`feature.md`: si no incluye backend/frontend, se omite el
  Development correspondiente indicándolo en el plan).
- **La ejecución E1 la hace la persona antes de Validation** usando el guion aprobado en DESIGN-005:
  Validation necesita la evidencia para verificar CA1–CA4 y el contenedor de agentes no tiene Docker.
  No es un Harness.
- **DevOps en fase única** en su posición estándar: no hay artefacto Docker/Compose/script versionado
  que DevOps deba crear; el guion E1 vive en DESIGN-005 y la guía la actualiza Documentation. Por eso
  DevOps no necesita adelantarse a Validation/Security (a diferencia de HIST-002/HIST-004, DevOps Fase
  A de ADR-002/ADR-006), y su Entry Criteria (Validation y Security sin bloqueos) se cumple en orden.
- **Documentation** conserva su posición estándar después de Security; publica el guion y los
  resultados y añade la adenda a DESIGN-002 sin alterar decisiones.
- **PR**: no hay Development; la persona publica la rama y abre la PR tras commitear la evidencia
  (antes de Validation) para que cada Harness actualice la PR; los agentes no hacen `git push`.
- No se requiere ADR: no hay cambio de arquitectura, de versiones ni desviación de orden. Las
  decisiones de captura se recogen en este DESIGN-005.

### 5. Verificación OSV

Este diseño **no fija ni cambia versiones** de plataforma, dependencias ni imágenes: Java 21, Spring
Boot 4.2.0, springdoc 3.3.0, ArchUnit 1.5.1, JaCoCo 0.8.16 y las imágenes fijadas en
`backend/Dockerfile` (`maven:3.9.16-eclipse-temurin-21@sha256:99e61abc…78320`,
`eclipse-temurin:21.0.13_9-jre-alpine@sha256:ac05c3c4…4af474`) permanecen intactas. Las versiones del
motor Docker/Compose que se registren en E1 son **medidas**, no fijadas por ningún artefacto. No hay
artefacto Maven nuevo que consultar en la API de OSV.

Se intentó la consulta de control habitual contra `https://api.osv.dev/v1/query` (paquete
`org.apache.logging.log4j:log4j-core`, versión `2.14.1`, ecosistema Maven) en esta sesión
(2026-12-16); el shell la rechazó con `Permission denied: shell` y no se ha podido registrar respuesta.
No se inventa ninguna salida. Al no cambiar versiones no hay consulta objetivo bloqueante; se registra
en RSK-059. Si durante la implementación se fijara o cambiara alguna versión, la aprobación quedaría
condicionada a ejecutar control + consulta objetivo, y Security re-ejecutaría OSV. La imagen final se
verifica con `osv-scanner scan image` en el paso `[8]` del guion (equivalente al paso 9 de E1
anterior), que aporta la persona.

## Componentes afectados

| Componente | Impacto |
|------------|----------|
| `docs/evidence/E1-HIST-002.md` | **Sustituido** por la ejecución limpia única aportada por la persona (histórico en Git) |
| `docs/design/DESIGN-005.md` | Nuevo: este diseño (guion E1, criterios, riesgos, plan) |
| `docs/design/DESIGN-002.md` | Adenda fechada de Documentation que referencia DESIGN-005 para el guion E1 vigente de HIST-005; sin cambiar decisiones históricas |
| `docs/operations/despliegue.md` | Documentation publica guion y resultados; actualiza métricas, límites conocidos, trazabilidad e historial |
| `docs/reports/VALIDATION-005.md`, `SECURITY-005.md`, `DEPLOYMENT-005.md`, `REVIEW-005.md` | Informes de los Harness del Loop |
| `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `.env.example`, `.gitattributes`, `.gitignore` | **Sin cambios** |
| `backend/src/**`, `backend/pom.xml`, `backend/src/test/**`, `frontend/**` | **Sin cambios** (alcance excluido) |
| Imagen y contenedor | Sin cambio de configuración; se reconstruye y despliega solo para la captura de evidencia |

## APIs afectadas

| API | Cambio |
|------|---------|
| `GET /api/v1/ping` | Sin cambios; se consume en E1 como verificación funcional y carga de peticiones |
| `GET /actuator/health/readiness`, `/actuator/health` | Sin cambios; el health check del contenedor y E1 los consumen |
| Contrato OpenAPI (`docs/api/openapi.json`) | Sin cambios: no se añade ni modifica ninguna operación |

## Modelo de datos

Sin cambios. No hay persistencia, entidades ni migraciones; la carga de peticiones a `/api/v1/ping` no
escribe datos.

## Condiciones de escalado (Bugfix y Refactor)

| Condición | ¿Se cumple? |
|-----------|-------------|
| Modifica contratos de API públicos | **No** — no se toca código ni el contrato OpenAPI; solo se consume `ping` y readiness |
| Cambia el modelo de datos | **No** — sin persistencia |
| Afecta a seguridad | **No** — no cambia autenticación, secretos, imágenes, dependencias ni endurecimiento; solo se registra evidencia de límites de recursos existentes (si la medición demuestra insuficiencia se vuelve a Architecture) |
| Afecta a más de un módulo o altera sus límites | **No** — solo documentación, evidencia y guion de captura; sin cambios en módulos de aplicación |
| Requiere una decisión que merezca un ADR | **No** — el orden estándar encaja; no hay decisión arquitectónica ni cambio de versiones/imágenes |

Conclusión: modo **Completo** (ya exigido por el Loop Feature; las condiciones lo confirmarían si el
Loop fuera Bugfix o Refactor).

## Riesgos

| ID | Riesgo | Severidad | Mitigación |
|----|----------|----------|----------|
| RSK-052 | Este contenedor no tiene Docker: CA1–CA4 no son verificables por agentes sin la ejecución de una persona | Alta | Guion fijo de la sección 1 y evidencia cruda en `docs/evidence/E1-HIST-002.md` antes de Validation; si falta, Validation/Security/DevOps bloquean y no se estima ninguna cifra |
| RSK-053 | La evidencia mezcla ejecuciones o conserva restos anteriores (VAL-009) | Media | Ejecución única; el guion llama a `git rev-parse HEAD` una sola vez; el fichero se sustituye por completo con encabezados y bloques de código; Validation y Security comprueban un único commit y ausencia de restos; histórico en Git |
| RSK-054 | `RepoDigests` puede ser `[]` en una imagen construida localmente (no publicada) y CA2 exige registrarlo | Media | Se registra el valor JSON literal (incluido `[]`), sin inventar; la trazabilidad se apoya en `Id`, tamaño exacto y digests de las bases fijados en el `Dockerfile`; si Review exige un digest de registro, sería necesario publicar en un registro (fuera de alcance) y volver a Architecture |
| RSK-055 | El volcado `.State.Health` no incluye la sonda de transición o no queda en bloque con encabezado (VAL-011/DEP-008) | Media | Volcado inmediato tras detectar `healthy` (antes de cualquier otra inspección), bajo el encabezado `3.1` y bloque de código; Validation/Security verifican `Status healthy`, `ExitCode 0` y timestamps dentro de la ventana de despliegue; si no, se repite la ejecución |
| RSK-056 | La medición demuestra que `mem_limit: 512m` o `pids_limit: 256` son insuficientes | Media | Se registra el hallazgo con evidencia; **se detiene el Loop y se vuelve a Architecture** para evaluar el ajuste de límites (el alcance solo permite cambiarlos si la medición demuestra insuficiencia); no se cambian directamente en DevOps/Development |
| RSK-057 | Actualizar el guion en `DESIGN-002` después de su aprobación se interpreta como cambio de decisión de HIST-002 y exige Re-validación | Media | Solo se añade una adenda fechada que referencia DESIGN-005 (sin borrar ni alterar decisiones de HIST-002); el nuevo guion se aprueba con DESIGN-005; Documentation no modifica decisiones y, si detecta un cambio, escala a Re-validación |
| RSK-058 | `docs/operations/despliegue.md` diverge del guion aprobado o de los resultados de la evidencia | Baja | Documentation transcribe literalmente el guion de la sección 1 y cita la evidencia sin estimar; Review comprueba coincidencia; si surge divergencia que cambie una decisión, se escala a Re-validación |
| RSK-059 | La consulta de control OSV no pudo ejecutarse en esta sesión (`Permission denied: shell` para `curl`) | Baja | El diseño no fija ni cambia versiones, dependencias ni imágenes; las existentes están cubiertas por SECURITY-003/SECURITY-004 y la imagen final se escanea en `[8]` de E1; si se cambiara alguna versión, la aprobación quedaría condicionada a control + consulta objetivo y Security re-ejecutaría OSV |
| RSK-060 | Reutilizar `docs/evidence/E1-HIST-002.md` en lugar de crear `E1-HIST-005.md` puede confundir la trazabilidad entre Loops | Baja | La historia exige ese fichero; el título indica «Ejecución limpia HIST-005» y los informes lo citan con HIST-005; la versión histórica permanece en Git y las afirmaciones históricas siguen en VALIDATION-002/DEPLOYMENT-002; la evidencia es aportada por la persona (regla 12) |
| RSK-061 | Sin Development, la PR puede no abrirse o actualizarse a tiempo (Git Standard) | Baja | Plan: la persona publica la rama y abre la PR vinculada a HIST-005 tras commitear la evidencia y antes de Validation; cada Harness actualiza metadatos e informes; los agentes no hacen `git push` |
| RSK-062 | Equipo unipersonal: Review no dispondría de revisor distinto del autor para la decisión final | Media | Review prepara la recomendación y, si no hay revisor independiente, registra la excepción con controles compensatorios análogos a EXC-009; la persona responsable la aprueba o rechaza; el agente no concede la excepción |

Los riesgos se numeran a continuación del último ID global en uso (RSK-051, en REVIEW-004) para no
colisionar entre artefactos.

## Trazabilidad de criterios de aceptación y hallazgos de origen

| CA | Criterio de HIST-005 | Elemento del diseño que lo satisface | Evidencia / verificación |
|---|---|---|---|
| 1 | El bloque E1 declara `docker version`, `docker compose version` y un único `git rev-parse HEAD` sin restos | Paso `[0]` del guion (un solo `git rev-parse HEAD`); formato de la sección 2; criterios de validez 1–2 | `docs/evidence/E1-HIST-002.md`; VALIDATION-005 y SECURITY-005 |
| 2 | Se registran `Id` y `RepoDigests` de la imagen final y su tamaño exacto en bytes | Paso `[2]` (`docker image inspect … Id`, `RepoDigests`, `Size`); criterio de validez 3 | `docs/evidence/E1-HIST-002.md`; VALIDATION-005; DEPLOYMENT-005 |
| 3 | Volcado `.State.Health` inmediatamente tras `healthy`, en bloque de código con encabezado, acreditando la transición de sondas | Paso `[3]`/`[3.1]` (volcado tras el bucle de sondeo); encabezado `3.1` y bloque de la sección 2; criterio de validez 4 | `docs/evidence/E1-HIST-002.md`; VALIDATION-005; SECURITY-005 |
| 4 | Se registra `docker stats --no-stream` y `.State.OOMKilled` confirmando `mem_limit: 512m` y `pids_limit: 256` en arranque y bajo petición | Pasos `[3]`/`[3.3]` (muestra concurrente al arranque), `[4]` y `[6]`/`[6.1]`/`[6.2]` (carga y OOMKilled); criterio de validez 5 | `docs/evidence/E1-HIST-002.md`; VALIDATION-005; DEPLOYMENT-005; si insuficiencia, retorno a Architecture (RSK-056) |

Hallazgos de origen cubiertos:

| Hallazgo | Origen | Severidad | Cubierto por |
|---|---|---|---|
| DEP-001 / VAL-007 | DEPLOYMENT-002 / VALIDATION-002 | Media / Baja | CA1 (paso `[0]`: `docker version` y `docker compose version`) |
| DEP-003 | DEPLOYMENT-002 | Media | CA4 (pasos `[3.3]`, `[4]`, `[6]`: `docker stats --no-stream` y `.State.OOMKilled` en arranque y bajo petición) |
| DEP-004 | DEPLOYMENT-002 | Baja | CA2 (paso `[2]`: `Id`, `RepoDigests`, `Size` en bytes) |
| DEP-007 | DEPLOYMENT-002 | Baja (decisión aprobada ADR-004) | CA1/CA2: la ejecución limpia registra commit único + `Id` + tamaño + `RepoDigests`; no se cambia la reproducibilidad «por digest registrado» |
| DEP-008 / VAL-011 | DEPLOYMENT-002 / VALIDATION-002 | Baja / Media | CA3 (paso `[3.1]`: volcado inmediato de `.State.Health` con encabezado y bloque) |
| VAL-009 | VALIDATION-002 | Media | CA1: ejecución única con un solo `git rev-parse HEAD` y fichero sin restos; criterios de validez 1–2 |

## Plan de implementación

| # | Tarea | Interviene |
|---|-------|------------|
| 1 | **Emitir DESIGN-005** con el guion E1 limpio, formato de evidencia, riesgos y trazabilidad (este documento) | Architecture (Completo) — hecho |
| 2 | **Aprobación de diseño**: confirmar explícitamente DESIGN-005 (alcance, guion, riesgos y plan) | Persona responsable |
| 3 | **Ejecución limpia E1 (Windows, Docker Desktop)**: ejecutar el guion de la sección 1 sobre el commit de la rama con árbol limpio; pegar la salida cruda **sustituyendo** `docs/evidence/E1-HIST-002.md` según la sección 2 (encabezados, bloques de código, único commit; sin restos); commitear la evidencia en la rama antes de Validation | Persona (Windows) |
| 4 | **Publicar rama y abrir PR** vinculada a HIST-005/DESIGN-005 (Git Standard; no hay Development; los agentes no hacen `git push`); actualizarla en cada Harness | Persona (con confirmación humana) |
| 5 | **Validation**: comprobar CA1–CA4 con la evidencia y los criterios de validez (un único commit/versiones; `Id`/`RepoDigests`/bytes; `.State.Health` inmediato en bloque con encabezado; `docker stats` y `.State.OOMKilled` en arranque y bajo petición; `mem_limit`/`pids_limit` efectivos); comprobar que no cambian código ni artefactos (`git diff` vacío en `backend/src`, `backend/pom.xml`, `frontend`, `Dockerfile`, Compose, etc.); ejecutar `mvn -B clean verify` en `backend/` como regresión; emitir `VALIDATION-005`. Si la evidencia no es válida o faltan datos, bloquear y devolver a la persona (repetir) o a Architecture si es diseño | Validation |
| 6 | **Security**: revisar integridad de la evidencia aportada, ausencia de secretos, que no cambian imágenes/versiones/endurecimiento/límites y que los resultados OSV de la imagen final constan; verificar el alcance del diff; emitir `SECURITY-005` | Security |
| 7 | **Documentation**: publicar en `docs/operations/despliegue.md` el guion de la sección 1 (literal), la estructura de evidencia y los resultados de E1 (citando la evidencia como aportada por la persona, sin estimar); actualizar §9, §10, §11 e historial; añadir la adenda fechada en `docs/design/DESIGN-002.md` que referencia DESIGN-005 sin alterar decisiones; sincronizar DESIGN-005 con lo implementado | Documentation |
| 8 | **DevOps (fase única)**: verificar reproducibilidad (commit + Id + tamaño/`RepoDigests`), observabilidad (health check y log de sondas), consumo de recursos y ausencia de secretos con la evidencia y los informes sin bloqueos; confirmar que no hay cambios de artefactos Docker/Compose; emitir `DEPLOYMENT-005` citando `docs/evidence/E1-HIST-002.md` | DevOps |
| 9 | **Review**: auditoría integral (alcance, trazabilidad HIST-005 → DESIGN-005 → informes, coherencia guion/evidencia/documentación, riesgos y excepciones); preparar `REVIEW-005` y recomendación; **sin decisión final** | Review |
| 10 | **Decisión final de REVIEW-005** y merge solo si procede; aprobar o rechazar la excepción de independencia de firma si es necesaria (RSK-062) | Persona responsable |

Dependencias del plan: 1 precede a 2; 2 es obligatoria antes de 3; 3 es bloqueante para 5 y debe estar
commiteada en la rama antes de invocar Validation; 4 se hace tras 3 y antes de 5 (para que los
informes actualicen la PR); 5 precede a 6; 6 precede a 7 y 8; 7 precede a 8 (orden estándar
Documentation → DevOps); 8 precede a 9; 9 precede a 10. La evidencia se versiona en la rama antes de
Validation (reglas 11–12 de `AGENTS.md`).

Retornos: si la evidencia es inválida o incompleta, Validation bloquea y la persona repite la
ejecución (máximo 3 iteraciones por Harness; después se escala a una persona). Si la medición demuestra
insuficiencia de límites (RSK-056), el Loop se detiene y vuelve a Architecture para decidir el ajuste
(con re-ejecución de los Harness afectados). Si Validation o Security detectan un fallo de guion o de
documentación, se devuelve a Architecture o Documentation según corresponda. Máximo 3 iteraciones por
Harness.

## Harness aplicables

| Harness | Aplica | Motivo si se omite |
|---------|--------|--------------------|
| Development Backend | No | El alcance excluye `backend/src/**`, `backend/pom.xml`, pruebas y configuración; no hay código que implementar (la evidencia la aporta la persona) |
| Development Frontend | No | Sin cambios en `frontend/` |
| Validation | **Sí** | Obligatorio en Feature: verifica CA1–CA4 con la evidencia, comprueba alcance/artefactos y ejecuta `mvn -B clean verify` como regresión; emite VALIDATION-005 |
| Security | **Sí** | Obligatorio en Feature: integridad de evidencia, secretos, ausencia de cambios de versiones/imágenes y revisión del alcance; emite SECURITY-005 |
| Documentation | **Sí** | Obligatorio en Feature: actualiza `docs/operations/despliegue.md` con guion y resultados y añade la adenda en DESIGN-002; sincroniza DESIGN-005 sin cambiar decisiones |
| DevOps | **Sí (fase única)** | Obligatorio en Feature: verifica reproducibilidad, observabilidad, recursos y ausencia de secretos, y emite DEPLOYMENT-005. No hay artefacto Docker/Compose que crear; posición estándar tras Documentation (ver sección 4) |
| Review | **Sí** | Auditoría integral y decisión final por una persona responsable distinta de quien generó el cambio (si no hay revisor independiente, excepción con controles compensatorios, RSK-062) |

## Control de iteraciones

| Iteración | Fecha | Disparador | Cambios principales | Resultado |
|---|---|---|---|---|
| 1 | 2026-12-16 | Diseño inicial de HIST-005 en modo Completo | Guion E1 limpio con `docker version`/`docker compose version`, único `git rev-parse HEAD`, `Id`/`RepoDigests`/tamaño, `.State.Health` inmediato en bloque con encabezado, `docker stats --no-stream` y `.State.OOMKilled` en arranque y bajo petición; evidencia única en `E1-HIST-002.md`; sin ADR (orden estándar); riesgos RSK-052 a RSK-062 | Aprobado (2026-12-16) |

## Aprobación

| Responsable | Fecha | Resultado |
|-------------|--------|------------|
| Luis Miguel — Product Owner | 2026-12-16 | Aprobado |

## Sincronización de Documentation (2026-12-17)

Documentation ha sincronizado la documentación con lo implementado **sin alterar ninguna decisión
aprobada** (Re-validación de `governance.md`): no se abre iteración nueva porque no cambia ninguna
decisión, criterio de aceptación, riesgo ni plan.

| Comprobación | Resultado |
|---|---|
| Guion E1 | Transcrito literalmente de §1 a `docs/operations/despliegue.md` §8.2 (mismo contenido y orden de pasos `[0]`–`[8]`) |
| Estructura y criterios de validez | Publicados en `docs/operations/despliegue.md` §8.2 conforme a §2 (título canónico, encabezados `0`–`7` y `3.1`, bloques de código y criterios 1–6) |
| Resultados de la ejecución limpia | Publicados en `docs/operations/despliegue.md` §8.2 y §9 citando `docs/evidence/E1-HIST-002.md` como aportada por la persona (commit declarado `d2502de`): Docker 29.8.1 y Compose v5.5.1; build `115,5242395 s`; `Id` `sha256:96526e50…`, `RepoDigests` `["app-house-backend@sha256:96526e50…"]`, `358923914` B; despliegue `12,7169887 s`; sondas `ExitCode 1 → 0` con última `End` a 10,54 s de `StartedAt`; `docker stats` en arranque (139,6 MiB, 18 PIDs) y bajo petición (167,4 MiB, 29 PIDs; 4×10 s `ERR=0`); `OOMKilled false`, `RestartCount 0`; límites 512 MiB/256 PIDs; OSV `No issues found`. Ningún valor se estima ni completa |
| Adenda en DESIGN-002 | Añadida adenda fechada (2026-12-17) que remite a DESIGN-005 §1 para el guion E1 de HIST-005, conserva el texto y las decisiones históricas de HIST-002 y no altera ninguna decisión aprobada |
| Trazabilidad y alcance | `docs/operations/despliegue.md` §11 e historial actualizados con HIST-005, DESIGN-005, VALIDATION-005 y SECURITY-005; `git diff --stat master..HEAD -- backend/src backend/pom.xml frontend backend/Dockerfile backend/.dockerignore docker-compose.yml .env.example .gitattributes .gitignore` vacío |
| API / OpenAPI | Sin cambios, como preveía §«APIs afectadas»: `git diff --stat master..HEAD -- backend/src docs/api` vacío y `md5 c3196aa02e11cd2d91beefed626a049e` de `docs/api/openapi.json`; no se regenera (VALIDATION-005) |
| README | `backend/README.md` no aplica: no cambian API, comportamiento ni configuración; la documentación de operación vive en `docs/operations/despliegue.md` (decisión de HIST-002) |
| Diagramas | No existen diagramas en el repositorio (0 ficheros `.puml`, `.mmd`, `.drawio`; 0 bloques Mermaid), por lo que no hay ninguno que actualizar; la topología se describe en texto en la guía |
| Desviación registrada (forma de la evidencia) | En HEAD (`53ffc2d`) `docs/evidence/E1-HIST-002.md` está normalizado solo en título y encabezados (`b1ff6cc`, `53ffc2d`): no incluye bloques de código, los encabezados 4–7 quedan desplazados respecto al contenido y el paso `[8]` permanece como marcador en texto plano. Persiste **VAL-002 (Media)** de VALIDATION-005; los datos de la ejecución y los CA acreditados no cambian. Es aportada por la persona (regla 12 de `AGENTS.md`) y Documentation no la edita |
| Evidencia modificada tras Security | `docs/evidence/E1-HIST-002.md` cambió en `b1ff6cc` y `53ffc2d` después de SECURITY-005 (`f5c6298`), solo en `docs/` y solo en encabezados; `git diff d96d798..HEAD -- <artefactos evaluados>` está vacío y los valores numéricos no cambian. No hay cambio de código ni de decisión que exija Re-validación |
| Hallazgos previos que corresponden a Documentation | **DEP-007 (Baja, DEPLOYMENT-004/REVIEW-004)**: corregido en `docs/operations/despliegue.md` §10 — DEP-005 cerrado (`0bfdb8f`), árbol limpio. **REV-002 (Baja, REVIEW-004)**: actualizadas las referencias de la guía (metadatos y §11) para citar DEPLOYMENT-004 iteraciones 1 y 2, con la iteración 2 como vigente. **DEP-001 a DEP-003 (Medias, DEPLOYMENT-004)**: cerrados por HIST-005. **VAL-002 a VAL-005 (VALIDATION-005)**: siguen abiertos y se registran en la guía; corresponden a la persona y no bloquean el Quality Gate |
| Decisiones | Ninguna decisión cambia: no se modifica el guion aprobado de §1, ni los criterios de §2, ni riesgos, plan, alcance o límites. No procede Re-validación |
