param(
    [string]$TvIp = "10.0.0.97:5555"
)

$ErrorActionPreference = "Stop"
$ProjectDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$AdbCandidates = @(
    (Join-Path $ProjectDir "platform-tools\adb.exe"),
    "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
)
$Adb = $AdbCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $Adb) {
    throw "adb.exe não encontrado em platform-tools do projeto nem em $env:LOCALAPPDATA\Android\Sdk"
}

Write-Host "=== Compilando TCL Home ==="
& powershell -ExecutionPolicy Bypass -File (Join-Path $ProjectDir "build.ps1")
if ($LASTEXITCODE -ne 0) { throw "Build falhou" }

Write-Host "=== Instalando na TV ($TvIp) ==="
& $Adb connect $TvIp | Out-Null
& $Adb -s $TvIp install -r (Join-Path $ProjectDir "build\TCLHome.apk")
if ($LASTEXITCODE -ne 0) { throw "Instalacao falhou" }

& $Adb -s $TvIp shell appops set com.gp.tcllauncher WRITE_SETTINGS allow
& $Adb -s $TvIp shell am start -a android.intent.action.MAIN -c android.intent.category.HOME
Write-Host "Deploy concluido com sucesso!"
