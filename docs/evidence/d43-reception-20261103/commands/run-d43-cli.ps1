param([switch] $SkipMainCompilation, [switch] $SkipBaseCompilation, [string[]] $CompileTestClassNames = @())

$ErrorActionPreference = "Stop"
$repo = Join-Path $PSScriptRoot "experience2027-work-20261103"
$out = Join-Path $PSScriptRoot "d43-cli-evidence"
$cache = "C:\Users\emman\.gradle\caches\modules-2\files-2.1"
$java = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot\bin\java.exe"
$jdk17 = "C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot"
New-Item -ItemType Directory -Path $out -Force | Out-Null

function CachedJar([string] $group, [string] $artifact, [string] $version) {
    $found = @(Get-ChildItem -LiteralPath "$cache\$group\$artifact\$version" -Recurse -File -Filter "$artifact-$version.jar")
    if ($found.Count -ne 1) { throw "Expected one cached $artifact-$version.jar; found $($found.Count)" }
    return $found[0].FullName
}

$stdlib = CachedJar "org.jetbrains.kotlin" "kotlin-stdlib" "2.4.20"
$serializationCore = CachedJar "org.jetbrains.kotlinx" "kotlinx-serialization-core-jvm" "1.9.0"
$serializationJson = CachedJar "org.jetbrains.kotlinx" "kotlinx-serialization-json-jvm" "1.9.0"
$annotations = CachedJar "org.jetbrains" "annotations" "13.0"
$junit = CachedJar "junit" "junit" "4.13.2"
$hamcrest = CachedJar "org.hamcrest" "hamcrest-core" "1.3"
$serializationPlugin = CachedJar "org.jetbrains.kotlin" "kotlin-serialization-compiler-plugin-embeddable" "2.4.20"
$compilerClasspath = @(
    (CachedJar "org.jetbrains.kotlin" "kotlin-compiler-embeddable" "2.4.20"),
    $stdlib,
    (CachedJar "org.jetbrains.kotlin" "kotlin-script-runtime" "2.4.20"),
    (CachedJar "org.jetbrains.kotlin" "kotlin-reflect" "2.4.0"),
    (CachedJar "org.jetbrains.kotlinx" "kotlinx-coroutines-core-jvm" "1.10.2"),
    $annotations
) -join ";"
$runtimeClasspath = @($stdlib, $serializationCore, $serializationJson, $annotations, (CachedJar "org.jetbrains.kotlinx" "kotlinx-coroutines-core-jvm" "1.10.2")) -join ";"
$utf8 = [System.Text.UTF8Encoding]::new($false)
$stages = [System.Collections.Generic.List[object]]::new()

function CompileKotlin([string] $name, [string[]] $sources, [string] $classpath, [string[]] $extra = @()) {
    $classes = Join-Path $out "$name-classes"
    New-Item -ItemType Directory -Path $classes -Force | Out-Null
    $argsFile = Join-Path $out "$name.args"
    $log = Join-Path $out "$name-compile.log"
    $compilerArgs = @("-jvm-target", "17", "-jdk-home", $jdk17, "-no-stdlib", "-no-reflect", "-module-name", $name, "-classpath", $classpath, "-Xplugin=$serializationPlugin", "-d", $classes) + $extra + $sources
    $escaped = @($compilerArgs | ForEach-Object { '"' + $_.Replace('\', '/').Replace('"', '\"') + '"' })
    [System.IO.File]::WriteAllLines($argsFile, $escaped, $utf8)
    @($sources | ForEach-Object { [pscustomobject]@{Path=$_.Substring($repo.Length+1).Replace('\','/');SHA256=(Get-FileHash -LiteralPath $_ -Algorithm SHA256).Hash} }) | ConvertTo-Json -Depth 3 | Set-Content -LiteralPath (Join-Path $out "$name-source-hashes.json") -Encoding utf8
    Write-Output "Compiling $name ($($sources.Count) Kotlin files)..."
    $clock = [System.Diagnostics.Stopwatch]::StartNew()
    & $java "-Xmx3g" "-Dfile.encoding=UTF-8" "-cp" $compilerClasspath "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler" "@$argsFile" *> $log
    $code = $LASTEXITCODE
    $clock.Stop()
    $stages.Add([pscustomobject]@{Stage=$name;Files=$sources.Count;ExitCode=$code;Seconds=$clock.Elapsed.TotalSeconds;Log=$log})
    if ($code -ne 0) {
        Get-Content -LiteralPath $log -Tail 100
        $stages | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $out "stages.json") -Encoding utf8
        throw "$name compilation failed with exit $code"
    }
    Write-Output "$name compiled in $([math]::Round($clock.Elapsed.TotalSeconds, 1)) seconds."
}

$domainClasses = Join-Path $out "domain-model-classes"
$contentClasses = Join-Path $out "content-classes"
$engineClasses = Join-Path $out "engine-core-classes"
if (-not $SkipMainCompilation) {
    $domainSources = @(Get-ChildItem -LiteralPath "$repo\domain-model\src\main" -Recurse -File -Filter "*.kt" | ForEach-Object { $_.FullName })
    $contentSources = @(Get-ChildItem -LiteralPath "$repo\content\src\main" -Recurse -File -Filter "*.kt" | ForEach-Object { $_.FullName })
    $engineSources = @(Get-ChildItem -LiteralPath "$repo\engine-core\src\main" -Recurse -File -Filter "*.kt" | ForEach-Object { $_.FullName })
    if (-not $SkipBaseCompilation) {
        CompileKotlin "domain-model" $domainSources $runtimeClasspath
        CompileKotlin "content" $contentSources "$runtimeClasspath;$domainClasses"
    }
    CompileKotlin "engine-core" $engineSources "$runtimeClasspath;$domainClasses"
}

$testClasses = @(
    "com.programmesport.UltraRunningProgramsTest",
    "com.programmesport.chemin.c5.D41UltraMethodsTest",
    "com.programmesport.chemin.AmbitionD42UnderstandingTest",
    "com.programmesport.chemin.c4.D42CoverageRoutingTest",
    "com.programmesport.chemin.c4.D42OfficialRoadEvidenceTest",
    "com.programmesport.chemin.c4.D42C2RoutingIntegrationTest",
    "com.programmesport.chemin.c4.D43RoadAndSupervisionTest",
    "com.programmesport.chemin.c4.composition.PathComposerTest",
    "com.programmesport.RunningGoalsTest",
    "com.programmesport.OfflineCheminTest",
    "com.programmesport.chemin.c4.CheminVoiceTest",
    "com.programmesport.chemin.c4.CheminRevisionVoiceTest",
    "com.programmesport.chemin.c4.CheminVoiceContractTest",
    "com.programmesport.chemin.c4.AssistantPathFactsTest",
    "com.programmesport.chemin.CheminC2UnderstandingTest",
    "com.programmesport.chemin.c6.HeldPathCodecTest"
)
$classesToCompile = if ($CompileTestClassNames.Count -gt 0) { $CompileTestClassNames } else { $testClasses }
$testNames = @($classesToCompile | ForEach-Object { (($_ -split '\.')[-1] + ".kt").Replace("CheminRevisionVoiceTest.kt", "CheminVoiceTest.kt") })
$testSources = @(Get-ChildItem -LiteralPath "$repo\engine-core\src\test" -Recurse -File -Filter "*.kt" | Where-Object { $testNames -contains $_.Name } | ForEach-Object { $_.FullName })
CompileKotlin "d43-tests" $testSources "$runtimeClasspath;$domainClasses;$contentClasses;$engineClasses;$junit;$hamcrest" @("-Xfriend-paths=$engineClasses")

$testClassesDirectory = Join-Path $out "d43-tests-classes"
$testRuntime = @($testClassesDirectory, $engineClasses, $contentClasses, $domainClasses, $runtimeClasspath, $junit, $hamcrest, "$repo\domain-model\src\main\resources", "$repo\content\src\main\resources", "$repo\engine-core\src\main\resources", "$repo\engine-core\src\test\resources", "$repo\docs\evidence\assistant-benchmark", "$repo\tools\assistant-bench\corpus") -join ";"
Write-Output "Running $($testClasses.Count) JUnit test classes..."
$testClock = [System.Diagnostics.Stopwatch]::StartNew()
Push-Location -LiteralPath $repo
try {
    & $java "-Xmx2g" "-Dfile.encoding=UTF-8" "-cp" $testRuntime "org.junit.runner.JUnitCore" @testClasses 2>&1 | Tee-Object -FilePath (Join-Path $out "junit.log")
    $testExitCode = $LASTEXITCODE
} finally {
    Pop-Location
}
$testClock.Stop()
$stages.Add([pscustomobject]@{Stage="JUnitCore";Classes=$testClasses.Count;ExitCode=$testExitCode;Seconds=$testClock.Elapsed.TotalSeconds;Log=(Join-Path $out "junit.log")})
$stages | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $out "stages.json") -Encoding utf8
$testClasses | Set-Content -LiteralPath (Join-Path $out "test-classes.txt") -Encoding utf8
exit $testExitCode
