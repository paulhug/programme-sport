#Requires -Version 7.2
[CmdletBinding()]
param([Parameter(Mandatory)][string]$ConfigPath, [Parameter(Mandatory)][ValidateRange(1,[long]::MaxValue)][long]$RunId)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
if (-not $IsWindows) { throw 'WINDOWS_ONLY' }
$identity = [Security.Principal.WindowsIdentity]::GetCurrent()
$principal = [Security.Principal.WindowsPrincipal]::new($identity)
if ($principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) { throw 'ELEVATED_ACCOUNT_REFUSED' }
$config = Get-Content -LiteralPath $ConfigPath -Raw | ConvertFrom-Json
if ($config.disabled -ne $false) { throw 'DISABLED' }
foreach ($name in @('controlRoot','pythonExe','ghExe','ghConfigDir','stateRoot')) {
    if (-not [IO.Path]::IsPathFullyQualified($config.$name) -or -not (Test-Path -LiteralPath $config.$name)) { throw 'LOCAL_PATH_MISSING' }
}
$worker = Join-Path $config.controlRoot 'worker.py'
foreach ($item in @(@('worker.py','workerSha256'),@('contract.py','contractSha256'),@('result_receiver.py','receiverSha256'))) {
    $actual = (Get-FileHash -LiteralPath (Join-Path $config.controlRoot $item[0]) -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actual -cne $config.($item[1])) { throw 'CONTROL_HASH_MISMATCH' }
}
# One run ID, not a command/ref/script/serial. No loop, scheduled task or service.
& $config.pythonExe -I $worker --config $ConfigPath --run-id $RunId
exit $LASTEXITCODE
