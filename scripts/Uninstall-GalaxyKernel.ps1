param(
    [string]$GameRoot = '',
    [switch]$RemoveModFolder,
    [switch]$RestoreJar,
    [switch]$RemoveEngine,
    [switch]$RemoveFr,
    [switch]$RemoveHypernova,
    [switch]$RemoveVram,
    [switch]$DryRun,
    [switch]$PurgeUserConfig,
    [switch]$Legacy
)
# StarCore 0.70.1+: the legacy uninstaller body (JDK25/Miko/vmparams agent-line editing) has been removed.
# Uninstall/cleanup is delegated to Configure-GalaxyEnv.ps1; StarCore no longer manages Java runtimes.
$envScript = Join-Path $PSScriptRoot 'Configure-GalaxyEnv.ps1'
if (-not (Test-Path -LiteralPath $envScript)) { Write-Output 'GK|ENV_SCRIPT_MISSING Configure-GalaxyEnv.ps1 not found'; exit 10 }
if ($Legacy) { Write-Output 'GK|LEGACY_REMOVED legacy uninstaller body removed; forwarding to Configure-GalaxyEnv.ps1' }
$envArgs = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', $envScript, '-Mode', 'Uninstall', '-PackageRoot', (Split-Path -Parent $PSScriptRoot))
if ($GameRoot) { $envArgs += @('-GameRoot', $GameRoot) }
foreach ($map in @(@('RemoveModFolder', '-RemoveModFolder'), @('RestoreJar', '-RestoreJar'), @('RemoveEngine', '-RemoveEngine'), @('RemoveFr', '-RemoveFr'), @('RemoveHypernova', '-RemoveHypernova'), @('RemoveVram', '-RemoveVram'), @('PurgeUserConfig', '-PurgeUserConfig'), @('DryRun', '-DryRun'))) { if ((Get-Variable -Name $map[0] -ValueOnly) -eq $true) { $envArgs += $map[1] } }
& 'powershell.exe' @envArgs
$envCode = $LASTEXITCODE
Write-Output ('GK|LEGACY_FORWARDED env=Configure-GalaxyEnv.ps1 mode=Uninstall exit=' + $envCode)
if ($DryRun -and ($envCode -eq 0 -or $envCode -eq 2 -or $envCode -eq 3)) { Write-Output 'GK|DRY_RUN_DONE'; Write-Output 'GK|UNINSTALL_DONE'; exit 0 }
if ($envCode -eq 0) { Write-Output 'GK|UNINSTALL_DONE' }
exit $envCode
