# Draft helper for the already authorized Test Local bench. Never installs/signs/clears.
# Root must replace pending source/tree and mark the plan READY only after qualification/admission.
param([Parameter(Mandatory=$true)][string]$Adb,
      [Parameter(Mandatory=$true)][string]$OutputDirectory)
$Plan = Get-Content -Raw (Join-Path $PSScriptRoot 'invocations.json') | ConvertFrom-Json
if ($Plan.status -ne 'READY_AFTER_ROOT_QUALIFICATION' -or
    $Plan.newSource -notmatch '^[0-9a-f]{40}$' -or $Plan.newTree -notmatch '^[0-9a-f]{40}$') {
    throw 'DRAFT_NOT_GO: exact qualified source/tree and root release are still pending'
}
if (Test-Path $OutputDirectory) { throw 'Fresh output directory required' }
New-Item -ItemType Directory -Path $OutputDirectory | Out-Null
if (-not (Test-Path -LiteralPath $Adb -PathType Leaf)) { throw 'Existing ADB executable path required' }
$Source = $Plan.newSource
$Run = 'cw078-' + (Get-Date).ToUniversalTime().ToString('yyyyMMdd-HHmmss').ToLowerInvariant()
$MapRun = $Run + '-map'
$Runner = $Plan.runner
$Package = 'com.programmesport.adaptive.d20'

function Invoke-Cw078Target([string]$Label) {
    $rows = @($Plan.instructions | Where-Object { $_.label -eq $Label })
    if ($rows.Count -ne 1) { throw 'Unknown or ambiguous target label' }
    $row = $rows[0]
    # PowerShell7 native-error preference must not turn a recorded JUnit failure into
    # an implicit campaign abort. It remains an explicit failed verdict in the logs.
    $PSNativeCommandUseErrorActionPreference = $false
    $ErrorActionPreference = 'Continue'
    $actualRun = $null
    $arguments = @('shell','am','instrument','-w','-r','-e','class',[string]$row.selector)
    foreach ($property in $row.arguments.PSObject.Properties) {
        $value = [string]$property.Value
        if ($property.Name -eq 'nativeSourceSha') { $value = $Source }
        elseif ($value -eq 'SAME_UNIQUE_MAP_RUN') { $value = $MapRun; $actualRun = $value }
        elseif ($value -like 'UNIQUE_RUN_*') {
            $suffix = @{ UNIQUE_RUN_P4='p4'; UNIQUE_RUN_C14='c14'; UNIQUE_RUN_C18='c18'; UNIQUE_RUN_STYLES='styles' }[$value]
            if ($null -eq $suffix) { throw 'Unknown run placeholder' }
            $value = $Run + '-' + $suffix; $actualRun = $value
        }
        $arguments += @('-e',[string]$property.Name,$value)
    }
    $arguments += $Runner
    # OS exit and full instrumentation text are evidence, NEVER automatically a JUnit PASS.
    & $Adb @arguments 2>&1 | Tee-Object -FilePath (Join-Path $OutputDirectory ($Label + '.instrumentation.txt'))
    $nativeExit = $LASTEXITCODE
    @{ selector=$row.selector; source=$Source; run=$actualRun; argv=$arguments; mapRun=$MapRun;
       adbExit=$nativeExit; junitVerdict='READ_ORIGINAL_INSTRUMENTATION_TERMINAL';
       performanceVisa=$false; styleVisa=$false } |
        ConvertTo-Json | Set-Content -Encoding UTF8 (Join-Path $OutputDirectory ($Label + '.invocation.json'))
    # Deliberately no throw on cold performance failure: independent next cases remain collectable.
}

function Invoke-Cw078IndependentMapReader {
    $baselinePath = "no_backup/cw065-v1/$Source/$MapRun/reopen-baseline.json"
    $raw = & $Adb exec-out run-as $Package cat $baselinePath
    $readExit = $LASTEXITCODE
    if ($readExit -ne 0) { throw 'NO_VALID_BASELINE: preserve writer failure; reader is NOT_COMPLETED, never PASS' }
    $baseline = ($raw -join "`n") | ConvertFrom-Json
    if ($baseline.source_sha -ne $Source -or $baseline.run -ne $MapRun -or
        $baseline.observation.pixel_observation_window_complete -ne $true -or
        $baseline.observation.basemap_visible_pixel_samples -le 0) {
        throw 'NO_VALID_VISIBLE_BASELINE: all-neutral/partial/foreign-source baseline cannot authorize reader'
    }
    ($raw -join "`n") | Set-Content -Encoding UTF8 (Join-Path $OutputDirectory 'map-baseline-export.json')
    # Run only after writer instrumentation has returned terminal. D20 package only, no clear/reinstall/cache purge.
    & $Adb shell am force-stop $Package
    if ($LASTEXITCODE -ne 0) { throw 'Force-stop failed; preserve evidence, no process-death claim' }
    # Native reader independently checks changed PID and later process birth, source/run and dimensions.
    Invoke-Cw078Target 'map-reader'
}

# No automatic execution: dot-source, then follow the operator sequence in RELAY-DRAFT.md.
