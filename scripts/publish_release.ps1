param(
    [string]$ReleaseNotes = "• New Pokémon FireRed theme & DEX-OS improvements!"
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$appDir   = Join-Path $repoRoot "pokecomm-app"
$apkPath  = Join-Path $repoRoot "Pokemon_FireRed_S24Ultra_AllInOne.apk"

$bt  = Join-Path $env:LOCALAPPDATA "Android\Sdk\build-tools\35.0.0"
$jar = Join-Path $env:LOCALAPPDATA "Android\Sdk\platforms\android-35\android.jar"

$aapt2     = Join-Path $bt "aapt2.exe"
$d8        = Join-Path $bt "d8.bat"
$zipalign  = Join-Path $bt "zipalign.exe"
$apksigner = Join-Path $bt "apksigner.bat"

$buildDir = Join-Path $appDir "build"
$resFlat  = Join-Path $buildDir "res_flat"
$genDir   = Join-Path $buildDir "gen"
$objDir   = Join-Path $buildDir "obj"
$dexDir   = Join-Path $buildDir "dex"
Remove-Item -Path $buildDir -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $resFlat, $genDir, $objDir, $dexDir | Out-Null

Write-Output "[1/7] Compiling Android resources..."
& $aapt2 compile --dir (Join-Path $appDir "res") -o (Join-Path $resFlat "resources.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Output "[2/7] Linking APK..."
$unalignedApk = Join-Path $buildDir "unaligned.apk"
& $aapt2 link -I $jar --manifest (Join-Path $appDir "AndroidManifest.xml") --java $genDir --auto-add-overlay -A (Join-Path $appDir "assets") -o $unalignedApk (Join-Path $resFlat "resources.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Output "[3/7] Compiling Java..."
$javaFiles = @()
$javaFiles += (Get-ChildItem -Path (Join-Path $appDir "src") -Filter "*.java" -Recurse | Select-Object -ExpandProperty FullName)
$javaFiles += (Get-ChildItem -Path $genDir -Filter "*.java" -Recurse | Select-Object -ExpandProperty FullName)
& javac -encoding UTF-8 --release 11 -classpath $jar -d $objDir $javaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Output "[4/7] Building classes.dex..."
$classesJar = Join-Path $buildDir "classes.jar"
& jar cf $classesJar -C $objDir .
& $d8 --min-api 26 --lib $jar --output $dexDir $classesJar
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Output "[5/7] Zipaligning & signing APK..."
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($unalignedApk, [System.IO.Compression.ZipArchiveMode]::Update)
try {
    [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, (Join-Path $dexDir "classes.dex"), "classes.dex", [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
} finally { $zip.Dispose() }

$alignedApk = Join-Path $buildDir "aligned.apk"
& $zipalign -f -p 4 $unalignedApk $alignedApk
$ksPath = Join-Path $appDir "pokecomm-release.jks"
if (-not (Test-Path $ksPath)) { throw "Signing keystore not found at $ksPath" }
$ksPass = $env:POKECOMM_KS_PASS
if ([string]::IsNullOrEmpty($ksPass)) {
    $sec = Read-Host "Enter pokecomm-release.jks keystore password" -AsSecureString
    $ksPass = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec))
}
& $apksigner sign --ks $ksPath --ks-key-alias pokecomm --ks-pass "pass:$ksPass" --key-pass "pass:$ksPass" --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out $apkPath $alignedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

Write-Output "[6/7] Updating update.json with exact SHA-256..."
$manifestRaw = Get-Content (Join-Path $appDir "AndroidManifest.xml") -Raw
$vCode = [int]([regex]::Match($manifestRaw, 'android:versionCode="(\d+)"').Groups[1].Value)
$vName = [regex]::Match($manifestRaw, 'android:versionName="([^"]+)"').Groups[1].Value
$sha256 = (Get-FileHash -Path $apkPath -Algorithm SHA256).Hash.ToLower()

$updateObj = [ordered]@{
    versionCode  = $vCode
    versionName  = $vName
    apkUrl       = "https://github.com/Light742/pokemon-firered-s24u-theme/releases/latest/download/Pokemon_FireRed_S24Ultra_AllInOne.apk"
    releaseNotes = $ReleaseNotes
    mandatory    = $false
    sha256       = $sha256
}
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText((Join-Path $repoRoot "update.json"), ($updateObj | ConvertTo-Json -Depth 4), $utf8NoBom)

Write-Output "[7/7] Committing, pushing, and publishing GitHub Release v$vName..."
Push-Location $repoRoot
try {
    git add -A
    git commit -m "Release v$vName (Build #$vCode)"
    git push origin main
    gh release create "v$vName" $apkPath --title "Pokémon FireRed S24 Ultra v$vName (Build #$vCode)" --notes $ReleaseNotes
} finally {
    Pop-Location
}
Write-Output "DONE! Users will automatically receive the v$vName update prompt."
