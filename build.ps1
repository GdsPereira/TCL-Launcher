$ErrorActionPreference = "Stop"

$ProjectDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$BuildDir   = Join-Path $ProjectDir "build"
$LocalSdk   = "$env:LOCALAPPDATA\Android\Sdk"

# Resolve build-tools (prefer local project copy, fallback to %LOCALAPPDATA%\Android\Sdk)
$BuildToolsCandidates = @(
    (Join-Path $ProjectDir "build-tools\34.0.0"),
    (Join-Path $ProjectDir "build-tools\36.0.0"),
    (Join-Path $LocalSdk   "build-tools\34.0.0"),
    (Join-Path $LocalSdk   "build-tools\36.0.0")
)
$BuildTools = $BuildToolsCandidates | Where-Object { Test-Path (Join-Path $_ "aapt2.exe") } | Select-Object -First 1
if (-not $BuildTools) {
    throw "build-tools não encontrado no projeto nem em $LocalSdk"
}

# Resolve android.jar (prefer local project copy, fallback to %LOCALAPPDATA%\Android\Sdk)
$PlatformJarCandidates = @(
    (Join-Path $ProjectDir "android-34\android.jar"),
    (Join-Path $ProjectDir "platforms\android-34\android.jar"),
    (Join-Path $LocalSdk   "platforms\android-34\android.jar")
)
$PlatformJar = $PlatformJarCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $PlatformJar) {
    throw "android.jar (android-34) não encontrado no projeto nem em $LocalSdk"
}

# Locate JDK
$JdkBin = $null
if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\javac.exe"))) {
    $JdkBin = Join-Path $env:JAVA_HOME "bin"
}
if (-not $JdkBin) {
    $JdkBin = Get-ChildItem -Path "C:\Program Files\Eclipse Adoptium" -Filter "javac.exe" -Recurse -ErrorAction SilentlyContinue |
        Select-Object -First 1 -ExpandProperty DirectoryName
}
if (-not $JdkBin) {
    $javacCmd = Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($javacCmd) {
        $JdkBin = Split-Path -Parent $javacCmd.Source
    }
}
if (-not $JdkBin) {
    throw "JDK não encontrado (JAVA_HOME, C:\Program Files\Eclipse Adoptium ou PATH)"
}

$env:JAVA_HOME = Split-Path -Parent $JdkBin
$env:PATH = "$JdkBin;$env:PATH"

$aapt2     = Join-Path $BuildTools "aapt2.exe"
$d8        = Join-Path $BuildTools "d8.bat"
$zipalign  = Join-Path $BuildTools "zipalign.exe"
$apksigner = Join-Path $BuildTools "apksigner.bat"
$javac     = Join-Path $JdkBin "javac.exe"
$jar       = Join-Path $JdkBin "jar.exe"
$keytool   = Join-Path $JdkBin "keytool.exe"

# Validate all required tools and inputs before deleting build/
$RequiredPaths = @(
    $PlatformJar,
    $aapt2,
    $d8,
    $zipalign,
    $apksigner,
    $javac,
    $jar,
    $keytool,
    (Join-Path $ProjectDir "AndroidManifest.xml"),
    (Join-Path $ProjectDir "res"),
    (Join-Path $ProjectDir "src\com\gp\tcllauncher\MainActivity.java")
)
$MissingPaths = $RequiredPaths | Where-Object { -not (Test-Path $_) }
if ($MissingPaths) {
    throw ("Arquivos/ferramentas ausentes antes do build:`n - " + ($MissingPaths -join "`n - "))
}

Write-Host "Usando build-tools: $BuildTools"
Write-Host "Usando android.jar: $PlatformJar"
Write-Host "Usando JDK:         $JdkBin"

if (Test-Path $BuildDir) { Remove-Item -Recurse -Force $BuildDir }
New-Item -ItemType Directory -Path "$BuildDir\gen", "$BuildDir\obj", "$BuildDir\dex", "$BuildDir\res_compiled" | Out-Null

Write-Host "[1/5] Compilando recursos (aapt2)..."
& $aapt2 compile --dir "$ProjectDir\res" -o "$BuildDir\res_compiled\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile falhou" }

& $aapt2 link -o "$BuildDir\unsigned.apk" `
    -I $PlatformJar `
    --manifest "$ProjectDir\AndroidManifest.xml" `
    --java "$BuildDir\gen" `
    --auto-add-overlay `
    "$BuildDir\res_compiled\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 link falhou" }

Write-Host "[2/5] Compilando Java (javac)..."
$javaFiles = @(
    "$BuildDir\gen\com\gp\tcllauncher\R.java",
    "$ProjectDir\src\com\gp\tcllauncher\MainActivity.java"
)
& $javac -encoding UTF-8 -source 11 -target 11 -classpath $PlatformJar -d "$BuildDir\obj" $javaFiles
if ($LASTEXITCODE -ne 0) { throw "javac falhou" }

Write-Host "[3/5] Convertendo bytecode para DEX (d8)..."
$classFiles = Get-ChildItem -Path "$BuildDir\obj" -Filter "*.class" -Recurse | Select-Object -ExpandProperty FullName
& $d8 --min-api 26 --lib $PlatformJar --output "$BuildDir\dex" $classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 falhou" }

Write-Host "[4/5] Empacotando classes.dex e alinhando APK..."
Push-Location "$BuildDir\dex"
& "$JdkBin\jar.exe" uf "$BuildDir\unsigned.apk" classes.dex
Pop-Location
if ($LASTEXITCODE -ne 0) { throw "jar uf falhou" }

& $zipalign -f 4 "$BuildDir\unsigned.apk" "$BuildDir\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign falhou" }

Write-Host "[5/5] Assinando APK..."
$keystore = Join-Path $ProjectDir "debug.keystore"
if (-not (Test-Path $keystore)) {
    & $keytool -genkey -v -keystore $keystore -storepass android -alias tclhome -keypass android `
        -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=TCL Home,O=GP,C=BR" | Out-Null
}

$finalApk = Join-Path $BuildDir "TCLHome.apk"
& $apksigner sign --ks $keystore --ks-pass pass:android --key-pass pass:android --out $finalApk "$BuildDir\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner falhou" }

Write-Host "Build concluído com sucesso: $finalApk"
Get-Item $finalApk | Select-Object Name, Length
