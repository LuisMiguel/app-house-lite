$RepoUrl = "https://github.com/LuisMiguel/open-code-framework-lite.git"
$TempDir = Join-Path $env:TEMP ("framework-sync-" + [guid]::NewGuid().ToString())

Write-Host "Descargando última versión desde open-code-framework..." -ForegroundColor Cyan
git clone --depth 1 $RepoUrl $TempDir --quiet

if ($LASTEXITCODE -ne 0) {
    Write-Error "Error al clonar el repositorio. Verifica tu conexión o autenticación con GitHub."
    exit 1
}

# 1. Eliminar versiones anteriores de las carpetas del núcleo (si existen)
$CarpetasNucleo = @(".opencode", "docs\framework", "docs\templates")
foreach ($Carpeta in $CarpetasNucleo) {
    if (Test-Path $Carpeta) {
        Remove-Item -Path $Carpeta -Recurse -Force
    }
}

# Asegurar que existe la carpeta docs
if (-not (Test-Path "docs")) {
    New-Item -ItemType Directory -Path "docs" | Out-Null
}

# 2. Copiar las carpetas actualizadas desde open-code-framework
$CarpetasOrigen = @(
    @{ Origen = ".opencode"; Destino = "." },
    @{ Origen = "docs\framework"; Destino = "docs\" },
    @{ Origen = "docs\templates"; Destino = "docs\" }
)

foreach ($Item in $CarpetasOrigen) {
    $RutaOrigen = Join-Path $TempDir $Item.Origen
    if (Test-Path $RutaOrigen) {
        Copy-Item -Path $RutaOrigen -Destination $Item.Destino -Recurse -Force
    }
}

# 3. Sobrescribir los archivos individuales de la raíz (incluye el propio script)
$ArchivosNucleo = @("AGENTS.md", "README-fase2.md", "sync-framework.ps1")
foreach ($Archivo in $ArchivosNucleo) {
    $Origen = Join-Path $TempDir $Archivo
    if (Test-Path $Origen) {
        Copy-Item -Path $Origen -Destination "." -Force
    }
}

# 4. Limpiar carpeta temporal
Remove-Item -Path $TempDir -Recurse -Force

Write-Host "¡Framework actualizado! Revisa los cambios con 'git status' o 'git diff'." -ForegroundColor Green
