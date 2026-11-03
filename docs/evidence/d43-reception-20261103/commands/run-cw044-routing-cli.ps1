$ErrorActionPreference = "Stop"
$repo = Join-Path $PSScriptRoot "experience2027-work-20261103"
$coreOut = Join-Path $PSScriptRoot "d43-cli-evidence"
$out = Join-Path $PSScriptRoot "cw044-routing-evidence"
$cache = "C:\Users\emman\.gradle\caches\modules-2\files-2.1"
$java = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot\bin\java.exe"
$jdk17 = "C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot"
function CachedJar([string] $group, [string] $artifact, [string] $version) {
    $found = @(Get-ChildItem -LiteralPath "$cache\$group\$artifact\$version" -Recurse -File -Filter "$artifact-$version.jar")
    if ($found.Count -ne 1) { throw "Expected one cached $artifact-$version.jar; found $($found.Count)" }
    return $found[0].FullName
}
$stdlib = CachedJar "org.jetbrains.kotlin" "kotlin-stdlib" "2.4.20"
$coroutines = CachedJar "org.jetbrains.kotlinx" "kotlinx-coroutines-core-jvm" "1.10.2"
$serializationCore = CachedJar "org.jetbrains.kotlinx" "kotlinx-serialization-core-jvm" "1.9.0"
$serializationJson = CachedJar "org.jetbrains.kotlinx" "kotlinx-serialization-json-jvm" "1.9.0"
$annotations = CachedJar "org.jetbrains" "annotations" "13.0"
$junit = CachedJar "junit" "junit" "4.13.2"
$hamcrest = CachedJar "org.hamcrest" "hamcrest-core" "1.3"
$compilerClasspath = @((CachedJar "org.jetbrains.kotlin" "kotlin-compiler-embeddable" "2.4.20"),$stdlib,
    (CachedJar "org.jetbrains.kotlin" "kotlin-script-runtime" "2.4.20"),
    (CachedJar "org.jetbrains.kotlin" "kotlin-reflect" "2.4.0"),$coroutines,$annotations) -join ";"
$classpath = @($stdlib,$coroutines,$serializationCore,$serializationJson,$annotations,$junit,$hamcrest,
    "$coreOut\domain-model-classes","$coreOut\content-classes","$coreOut\engine-core-classes") -join ";"
$sources = @("$repo\app-ui\src\main\kotlin\com\programmesport\adaptive\CloudAssistantRouting.kt",
    "$repo\app-ui\src\test\kotlin\com\programmesport\adaptive\CloudFallbackMessageTest.kt")
New-Item -ItemType Directory -Path "$out\classes" -Force | Out-Null
$compilerArgs = @("-jvm-target","17","-jdk-home",$jdk17,"-no-stdlib","-no-reflect","-module-name","cw044-routing",
    "-classpath",$classpath,"-d","$out\classes") + $sources
$escaped = @($compilerArgs | ForEach-Object { '"' + $_.Replace('\','/').Replace('"','\"') + '"' })
$utf8 = [System.Text.UTF8Encoding]::new($false)
[System.IO.File]::WriteAllLines("$out\compile.args",$escaped,$utf8)
$clock = [System.Diagnostics.Stopwatch]::StartNew()
& $java "-Xmx2g" "-Dfile.encoding=UTF-8" "-cp" $compilerClasspath "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler" "@$out\compile.args" *> "$out\compile.log"
$compileExit = $LASTEXITCODE
if ($compileExit -ne 0) { Get-Content -LiteralPath "$out\compile.log"; throw "Routing compile exit $compileExit" }
$resources = @("$repo\domain-model\src\main\resources","$repo\content\src\main\resources","$repo\engine-core\src\main\resources") -join ";"
& $java "-Xmx1g" "-Dfile.encoding=UTF-8" "-cp" "$out\classes;$classpath;$resources" "org.junit.runner.JUnitCore" "com.programmesport.adaptive.CloudFallbackMessageTest" 2>&1 | Tee-Object -FilePath "$out\junit.log"
$testExit = $LASTEXITCODE
$clock.Stop()
[pscustomobject]@{Mode="Real production routers, synthetic backends, host JVM";CompileExit=$compileExit;TestExit=$testExit;Seconds=$clock.Elapsed.TotalSeconds;
    Sources=@($sources | ForEach-Object { [pscustomobject]@{Path=$_;Sha256=(Get-FileHash -LiteralPath $_ -Algorithm SHA256).Hash.ToLowerInvariant()} })
} | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath "$out\receipt.json" -Encoding utf8
exit $testExit
