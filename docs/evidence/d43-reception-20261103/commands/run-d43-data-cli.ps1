param([switch] $CompileOnly, [switch] $SkipDataCompilation, [switch] $PrepareOnly, [switch] $RecompileTools, [switch] $SkipTestCompilation)
$ErrorActionPreference = 'Stop'
$repo = Join-Path $PSScriptRoot 'experience2027-work-20261103'
$out = Join-Path $PSScriptRoot 'd43-cli-evidence'
$cache = 'C:\Users\emman\.gradle\caches\modules-2\files-2.1'
$java = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot\bin\java.exe'
$jdk17 = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot'
$generatedSource = 'C:\Users\emman\Code\programme-sport-banc-d20-93610454\data-local\build\generated\ksp\debug\kotlin\com\programmesport'
New-Item -ItemType Directory -Path $out -Force | Out-Null
function CachedJar([string] $group,[string] $artifact,[string] $version) {
 $found=@(Get-ChildItem -LiteralPath "$cache\$group\$artifact\$version" -Recurse -File -Filter "$artifact-$version.jar")
 if($found.Count -ne 1){throw "Expected one $artifact-$version.jar"};return $found[0].FullName
}
function AarJar([string] $group,[string] $artifact,[string] $version) {
 $found=@(Get-ChildItem -LiteralPath "$cache\$group\$artifact\$version" -Recurse -File -Filter '*.aar')
 if($found.Count -ne 1){throw "Expected one $artifact-$version.aar"}
 $target=Join-Path $out "$artifact-$version-classes.jar"
 $zip=[System.IO.Compression.ZipFile]::OpenRead($found[0].FullName)
 try{
  $classes=$zip.GetEntry('classes.jar')
  if($null -eq $classes){return $null}
  [System.IO.Compression.ZipFileExtensions]::ExtractToFile($classes,$target,$true)
 }finally{$zip.Dispose()}
 return $target
}
$stdlib=CachedJar 'org.jetbrains.kotlin' 'kotlin-stdlib' '2.4.20'
$serializationCore=CachedJar 'org.jetbrains.kotlinx' 'kotlinx-serialization-core-jvm' '1.9.0'
$serializationJson=CachedJar 'org.jetbrains.kotlinx' 'kotlinx-serialization-json-jvm' '1.9.0'
$annotations=CachedJar 'org.jetbrains' 'annotations' '13.0'
$plugin=CachedJar 'org.jetbrains.kotlin' 'kotlin-serialization-compiler-plugin-embeddable' '2.4.20'
$coroutines=CachedJar 'org.jetbrains.kotlinx' 'kotlinx-coroutines-core-jvm' '1.10.2'
$compiler=@((CachedJar 'org.jetbrains.kotlin' 'kotlin-compiler-embeddable' '2.4.20'),$stdlib,
 (CachedJar 'org.jetbrains.kotlin' 'kotlin-script-runtime' '2.4.20'),
 (CachedJar 'org.jetbrains.kotlin' 'kotlin-reflect' '2.4.0'),$coroutines,$annotations)-join ';'
$libraries=@($stdlib,$serializationCore,$serializationJson,$annotations,$coroutines,
 (CachedJar 'org.jetbrains.kotlinx' 'kotlinx-coroutines-android' '1.10.2'),
 (CachedJar 'androidx.annotation' 'annotation-jvm' '1.9.1'),
 (CachedJar 'androidx.room' 'room-common-jvm' '2.8.5'),
 (CachedJar 'androidx.collection' 'collection-jvm' '1.5.0'),
 (AarJar 'androidx.room' 'room-runtime-android' '2.8.5'),
 (AarJar 'androidx.sqlite' 'sqlite-android' '2.6.2'),
 (AarJar 'androidx.sqlite' 'sqlite-framework-android' '2.6.2'),
 (AarJar 'net.zetetic' 'sqlcipher-android' '4.19.0'))
$androidJar='C:\Users\emman\AppData\Local\Android\Sdk\platforms\android-37.0\android.jar'
$domain=Join-Path $out 'domain-model-classes'
$engine=Join-Path $out 'engine-core-classes'
$content=Join-Path $out 'content-classes'
$data=Join-Path $out 'data-local-classes'
$utf8=[System.Text.UTF8Encoding]::new($false)
function Compile([string] $name,[string[]] $sources,[string] $classpath,[string[]] $extra=@()) {
 $classes=Join-Path $out "$name-classes";New-Item -ItemType Directory -Path $classes -Force | Out-Null
 $argfile=Join-Path $out "$name.args";$log=Join-Path $out "$name-compile.log"
 $args=@('-jvm-target','17','-jdk-home',$jdk17,'-no-stdlib','-no-reflect','-module-name',$name,'-classpath',$classpath,"-Xplugin=$plugin",'-d',$classes)+$extra+$sources
 [System.IO.File]::WriteAllLines($argfile,@($args|ForEach-Object {'"'+$_.Replace('\','/').Replace('"','\"')+'"'}),$utf8)
 $timer=[System.Diagnostics.Stopwatch]::StartNew()
 & $java '-Xmx2g' '-Dfile.encoding=UTF-8' '-cp' $compiler 'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler' "@$argfile" *> $log
 $code=$LASTEXITCODE;$timer.Stop()
 [pscustomobject]@{Stage=$name;ExitCode=$code;Seconds=$timer.Elapsed.TotalSeconds;Files=$sources.Count;Log=$log}|ConvertTo-Json|Set-Content -LiteralPath (Join-Path $out "$name-stage.json") -Encoding utf8
 if($code -ne 0){Get-Content -LiteralPath $log -Tail 80;throw "$name failed ($code)"}
 Write-Output "$name compilation PASS ($($sources.Count) sources,$([math]::Round($timer.Elapsed.TotalSeconds,1))s)"
}
# Reuse generated SOURCE only after verifying the DAO contract and schema against its real generating checkout.
$oldSource=Get-Content -LiteralPath 'C:\Users\emman\Code\programme-sport-banc-d20-93610454\data-local\src\main\kotlin\com\programmesport\LocalStore.kt' -Raw
$currentSource=Get-Content -LiteralPath "$repo\data-local\src\main\kotlin\com\programmesport\LocalStore.kt" -Raw
$pattern='(?s)interface EventDao \{(.*?)\n\}\s*\n@Database'
if([regex]::Match($oldSource,$pattern).Value.Replace("`r`n","`n") -ne [regex]::Match($currentSource,$pattern).Value.Replace("`r`n","`n")){throw 'Generated Room DAO source contract differs'}
$schema="$repo\data-local\schemas\com.programmesport.LocalDatabase\18.json"
$oldSchema='C:\Users\emman\Code\programme-sport-banc-d20-93610454\data-local\schemas\com.programmesport.LocalDatabase\18.json'
if((Get-FileHash -LiteralPath $schema).Hash -ne (Get-FileHash -LiteralPath $oldSchema).Hash){throw 'Generated Room schema differs'}
$generated=Join-Path $out 'generated-room-source';New-Item -ItemType Directory -Path $generated -Force|Out-Null
Copy-Item -LiteralPath "$generatedSource\EventDao_Impl.kt","$generatedSource\LocalDatabase_Impl.kt" -Destination $generated -Force
Get-FileHash -LiteralPath "$generated\EventDao_Impl.kt","$generated\LocalDatabase_Impl.kt",$schema | Format-Table | Out-String | Set-Content -LiteralPath (Join-Path $out 'generated-room-source-hashes.txt') -Encoding utf8
$dataSources=@(Get-ChildItem -LiteralPath "$repo\data-local\src\main" -Recurse -File -Filter '*.kt'|ForEach-Object {$_.FullName})+
 @(Get-ChildItem -LiteralPath $generated -File -Filter '*.kt'|ForEach-Object {$_.FullName})
$cp=@($libraries)+@($androidJar,$domain,$engine)
if(-not $SkipDataCompilation -and -not $PrepareOnly){
 Compile 'data-local' $dataSources ($cp -join ';')
 Compile 'chemin-tools' @("$repo\app-ui\src\main\kotlin\com\programmesport\adaptive\CheminTool.kt") ((@($cp)+@($data)) -join ';')
}
elseif($RecompileTools -and -not $PrepareOnly){
 Compile 'chemin-tools' @("$repo\app-ui\src\main\kotlin\com\programmesport\adaptive\CheminTool.kt") ((@($cp)+@($data)) -join ';')
}
if($CompileOnly){exit 0}
# Use the checked-in, pinned unit-test runtime lock. Every binary comes from the existing cache.
$runtimeLibraries=[System.Collections.Generic.List[string]]::new()
foreach($line in (Get-Content -LiteralPath "$repo\app-ui\gradle.lockfile")){
 if($line -notmatch '^([^:#][^:]*):([^:]+):([^=]+)=(.*debugUnitTestRuntimeClasspath.*)$'){continue}
 $group=$Matches[1];$artifact=$Matches[2];$version=$Matches[3]
 $location="$cache\$group\$artifact\$version"
 if(-not(Test-Path -LiteralPath $location)){continue}
 $jars=@(Get-ChildItem -LiteralPath $location -Recurse -File -Filter '*.jar'|Where-Object {$_.Name -notmatch '-sources|-javadoc'})
 foreach($jar in $jars){$runtimeLibraries.Add($jar.FullName)}
 $aars=@(Get-ChildItem -LiteralPath $location -Recurse -File -Filter '*.aar')
 if($aars.Count -eq 1){$jar=AarJar $group $artifact $version;if($jar){$runtimeLibraries.Add($jar)}}
}
$tools=Join-Path $out 'chemin-tools-classes'
$testClasspath=(@($runtimeLibraries)+@($androidJar,$domain,$engine,$content,$data,$tools)) -join ';'
$testNames=@('AuthorizedAmbitionFactsRepositoryTest.kt','CheminD43ToolTest.kt','PourquoiCheminToolContractTest.kt')
$testSources=@(Get-ChildItem -LiteralPath "$repo\app-ui\src\test" -Recurse -File -Filter '*.kt'|Where-Object {$testNames -contains $_.Name}|ForEach-Object {$_.FullName})
if($PrepareOnly){
 [System.IO.File]::WriteAllLines((Join-Path $out 'd43-room-runtime-jars.txt'),@($runtimeLibraries),$utf8)
 Write-Output "Room test runtime prepared from $($runtimeLibraries.Count) pinned cached binaries; no test compilation/execution."
 exit 0
}
if(-not $SkipTestCompilation){Compile 'd43-room-tests' $testSources $testClasspath @("-Xfriend-paths=$tools")}
$tests=@('com.programmesport.adaptive.AuthorizedAmbitionFactsRepositoryTest','com.programmesport.adaptive.CheminD43ToolTest','com.programmesport.adaptive.PourquoiCheminToolContractTest')
$testClasses=Join-Path $out 'd43-room-tests-classes'
$testRuntime=(@($testClasses,$data,$tools,$engine,$content,$domain,$androidJar)+@($runtimeLibraries)+@("$repo\content\src\main\resources","$repo\domain-model\src\main\resources","$repo\engine-core\src\main\resources"))-join ';'
$sdkCache='C:\Users\emman\.m2\repository\org\robolectric\android-all-instrumented\14-robolectric-10818077-i7'
$javaArgs=@('-Xmx2g','-Dfile.encoding=UTF-8','-Drobolectric.offline=true',"-Drobolectric.dependency.dir=$sdkCache",'-cp',$testRuntime,'org.junit.runner.JUnitCore')+$tests
$runArgs=Join-Path $out 'd43-room-junit.args'
[System.IO.File]::WriteAllLines($runArgs,@($javaArgs|ForEach-Object {'"'+$_.Replace('\','/').Replace('"','\"')+'"'}),$utf8)
Push-Location -LiteralPath $repo
try{& $java "@$runArgs" 2>&1|Tee-Object -FilePath (Join-Path $out 'd43-room-junit.log');$code=$LASTEXITCODE}finally{Pop-Location}
exit $code
