$ErrorActionPreference = "Stop"

$Root = $PSScriptRoot
$SdkRoot = "$env:LOCALAPPDATA\Android\Sdk"
$BuildTools = "$SdkRoot\build-tools\35.0.0"
$AndroidJar = "$SdkRoot\platforms\android-35\android.jar"

$JavaBin = "C:\Program Files\Android\Android Studio\jbr\bin"
if (-not (Test-Path "$JavaBin\javac.exe")) {
    $JavaBin = (Split-Path (Get-Command javac).Source)
}

$Aapt2 = "$BuildTools\aapt2.exe"
$D8 = "$BuildTools\d8.bat"
$ZipAlign = "$BuildTools\zipalign.exe"
$ApkSigner = "$BuildTools\apksigner.bat"
$Javac = "$JavaBin\javac.exe"
$Jar = "$JavaBin\jar.exe"
$Keytool = "$JavaBin\keytool.exe"

$SrcDir = "$Root\app\src\main"
$ResDir = "$SrcDir\res"
$Manifest = "$SrcDir\AndroidManifest.xml"
$JavaSrcDir = "$SrcDir\java"

$OutDir = "$Root\build"
$CompiledResZip = "$OutDir\res.zip"
$GenDir = "$OutDir\gen"
$ClassesDir = "$OutDir\classes"
$DexDir = "$OutDir\dex"
$UnalignedApk = "$OutDir\app-unaligned.apk"
$AlignedApk = "$OutDir\app-aligned.apk"
$FinalApk = "$OutDir\KidsLauncher.apk"
$Keystore = "$OutDir\debug.keystore"

if (Test-Path $OutDir) {
    # Keep existing keystore so reinstalls never fail signature mismatch
    Get-ChildItem $OutDir -Exclude "debug.keystore" | Remove-Item -Recurse -Force
} else {
    New-Item -ItemType Directory -Path $OutDir | Out-Null
}
New-Item -ItemType Directory -Path $GenDir, $ClassesDir, $DexDir | Out-Null

Write-Host "[1/6] Compiling resources with aapt2..."
& $Aapt2 compile --dir $ResDir -o $CompiledResZip
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[2/6] Linking resources and generating R.java..."
& $Aapt2 link `
    -o $UnalignedApk `
    -I $AndroidJar `
    --manifest $Manifest `
    --java $GenDir `
    --auto-add-overlay `
    $CompiledResZip
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[3/6] Compiling Java sources..."
$JavaFiles = @()
$JavaFiles += Get-ChildItem -Path $GenDir -Filter "*.java" -Recurse | ForEach-Object { $_.FullName }
$JavaFiles += Get-ChildItem -Path $JavaSrcDir -Filter "*.java" -Recurse | ForEach-Object { $_.FullName }

& $Javac --release 11 -encoding UTF-8 -cp $AndroidJar -d $ClassesDir $JavaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "[4/6] Converting bytecode to DEX with d8..."
$env:JAVA_HOME = (Split-Path $JavaBin -Parent)
$ClassFiles = Get-ChildItem -Path $ClassesDir -Filter "*.class" -Recurse | ForEach-Object { $_.FullName }
& $D8 --lib $AndroidJar --min-api 29 --output $DexDir $ClassFiles
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "[5/6] Packaging classes.dex and aligning APK..."
# Add classes.dex to the APK root using jar uf (pure ZIP update)
Push-Location $DexDir
try {
    & $Jar uf $UnalignedApk classes.dex
    if ($LASTEXITCODE -ne 0) { throw "jar uf failed" }
} finally {
    Pop-Location
}

& $ZipAlign -f -p 4 $UnalignedApk $AlignedApk
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "[6/6] Signing APK..."
if (-not (Test-Path $Keystore)) {
    & $Keytool -genkeypair `
        -v `
        -keystore $Keystore `
        -storepass android `
        -alias kidslauncher `
        -keypass android `
        -keyalg RSA `
        -keysize 2048 `
        -validity 10000 `
        -dname "CN=KidsLauncher,O=Local,C=DE"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}

& $ApkSigner sign `
    --ks $Keystore `
    --ks-pass pass:android `
    --key-pass pass:android `
    --out $FinalApk `
    $AlignedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

& $ApkSigner verify --print-certs $FinalApk | Out-Host
if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed" }

$SizeKB = [math]::Round((Get-Item $FinalApk).Length / 1KB, 1)
Write-Host "BUILD SUCCESS: $FinalApk ($SizeKB KB)"
