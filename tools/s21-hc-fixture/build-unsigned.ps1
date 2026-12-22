param(
    [Parameter(Mandatory=$true)][string]$SdkPath,
    [Parameter(Mandatory=$true)][string]$JdkPath,
    [Parameter(Mandatory=$true)][string]$PlatformVersion,
    [Parameter(Mandatory=$true)][string]$BuildToolsVersion,
    [switch]$TotalsProbe
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$FixtureRoot = $PSScriptRoot
$FixtureSourceRoot = $FixtureRoot
$FixtureOut = Join-Path $FixtureRoot 'out-windows'
$FixtureApkName = 's21-hc-fixture-unsigned.apk'
if ($TotalsProbe) {
    $FixtureSourceRoot = Join-Path $FixtureRoot 'probe'
    $FixtureOut = Join-Path $FixtureRoot 'out-windows-probe'
    $FixtureApkName = 's21-hc-totals-probe-unsigned.apk'
}
$FixtureClasses = Join-Path $FixtureOut 'classes'
$FixtureDex = Join-Path $FixtureOut 'dex'
$FixturePlatform = Join-Path $SdkPath "platforms\$PlatformVersion\android.jar"
$FixtureTools = Join-Path $SdkPath "build-tools\$BuildToolsVersion"
$FixtureJavac = Join-Path $JdkPath 'bin\javac.exe'
$FixtureJava = Join-Path $JdkPath 'bin\java.exe'
$FixtureD8 = Join-Path $FixtureTools 'd8.bat'
$FixtureAapt = Join-Path $FixtureTools 'aapt2.exe'
$FixtureAlign = Join-Path $FixtureTools 'zipalign.exe'
foreach ($FixtureRequired in @($FixturePlatform,$FixtureJavac,$FixtureJava,$FixtureD8,$FixtureAapt,$FixtureAlign)) {
    if (!(Test-Path -LiteralPath $FixtureRequired -PathType Leaf)) { throw "Outil SDK/JDK existant manquant : $FixtureRequired" }
}
New-Item -ItemType Directory -Force -Path $FixtureClasses,$FixtureDex | Out-Null
$FixtureSources = @(Get-ChildItem -LiteralPath (Join-Path $FixtureSourceRoot 'src') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
if ($FixtureSources.Count -eq 0) { throw 'Sources Java absentes' }
& $FixtureJavac '--release' '17' '-encoding' 'UTF-8' '-classpath' $FixturePlatform '-d' $FixtureClasses @FixtureSources
if ($LASTEXITCODE -ne 0) { throw 'Compilation Java échouée' }
$FixtureClassFiles = @(Get-ChildItem -LiteralPath $FixtureClasses -Recurse -Filter '*.class' | ForEach-Object { $_.FullName })
$FixturePreviousPath = $env:PATH
$FixturePreviousJavaHome = $env:JAVA_HOME
try {
    $env:PATH = (Join-Path $JdkPath 'bin') + [IO.Path]::PathSeparator + $FixturePreviousPath
    $env:JAVA_HOME = $JdkPath
    & $FixtureD8 '--release' '--min-api' '34' '--lib' $FixturePlatform '--output' $FixtureDex @FixtureClassFiles
    if ($LASTEXITCODE -ne 0) { throw 'Conversion D8 échouée' }
} finally {
    $env:PATH = $FixturePreviousPath
    $env:JAVA_HOME = $FixturePreviousJavaHome
}
$FixtureResources = Join-Path $FixtureOut 'resources-unsigned.apk'
& $FixtureAapt 'link' '-I' $FixturePlatform '--manifest' (Join-Path $FixtureSourceRoot 'AndroidManifest.xml') '--min-sdk-version' '34' '--target-sdk-version' '34' '-o' $FixtureResources
if ($LASTEXITCODE -ne 0) { throw 'Assemblage manifest échoué' }
$FixtureUnaligned = Join-Path $FixtureOut 'fixture-unaligned-unsigned.apk'
Copy-Item -LiteralPath $FixtureResources -Destination $FixtureUnaligned -Force
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$FixtureZip = [IO.Compression.ZipFile]::Open($FixtureUnaligned, [IO.Compression.ZipArchiveMode]::Update)
try {
    foreach ($FixtureDexFile in @(Get-ChildItem -LiteralPath $FixtureDex -Filter 'classes*.dex')) {
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($FixtureZip,$FixtureDexFile.FullName,$FixtureDexFile.Name,[IO.Compression.CompressionLevel]::Optimal) | Out-Null
    }
} finally { $FixtureZip.Dispose() }
$FixtureApk = Join-Path $FixtureOut $FixtureApkName
& $FixtureAlign '-f' '4' $FixtureUnaligned $FixtureApk
if ($LASTEXITCODE -ne 0) { throw 'Alignement APK échoué' }
Write-Output $FixtureApk
# Aucun accès à une clé, aucune signature, installation, suppression de données ou connexion réseau.
