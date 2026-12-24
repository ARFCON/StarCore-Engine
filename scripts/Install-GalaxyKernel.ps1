param(
    [string]$GameRoot = '',
    [switch]$SkipJarPatch,
    [switch]$NoEnable,
    [switch]$DryRun,
    [switch]$Legacy
)
# StarCore 0.70.1+: the legacy installer body (JDK25 download/extract, Miko/vmparams generation,
# agent-line editing) has been removed. All installation/repair work is delegated to Configure-GalaxyEnv.ps1.
$envScript = Join-Path $PSScriptRoot 'Configure-GalaxyEnv.ps1'
if (-not (Test-Path -LiteralPath $envScript)) { Write-Output 'GK|ENV_SCRIPT_MISSING Configure-GalaxyEnv.ps1 not found'; exit 10 }
if ($Legacy) { Write-Output 'GK|LEGACY_REMOVED legacy installer body removed; forwarding to Configure-GalaxyEnv.ps1' }
$envArgs = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', $envScript, '-Mode', 'Auto', '-PackageRoot', (Split-Path -Parent $PSScriptRoot))
if ($GameRoot) { $envArgs += @('-GameRoot', $GameRoot) }
if ($SkipJarPatch) { $envArgs += '-SkipJarPatch' }
if ($NoEnable) { $envArgs += '-NoEnable' }
if ($DryRun) { $envArgs += '-DryRun' }
& 'powershell.exe' @envArgs
$envCode = $LASTEXITCODE
Write-Output ('GK|LEGACY_FORWARDED env=Configure-GalaxyEnv.ps1 mode=Auto exit=' + $envCode)
if ($DryRun -and ($envCode -eq 0 -or $envCode -eq 2 -or $envCode -eq 3)) { Write-Output 'GK|DRY_RUN_DONE'; Write-Output 'GK|INSTALL_DONE'; exit 0 }
if ($envCode -eq 0) { Write-Output 'GK|INSTALL_DONE' }
exit $envCode
