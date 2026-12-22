param(
    [string]$GameRoot = '',
    [switch]$RemoveModFolder,
    [switch]$RestoreJar,
    [switch]$RemoveEngine,
    [switch]$RemoveFr,
    [switch]$RemoveHypernova,
    [switch]$RemoveMiko,
    [switch]$RemoveJdk25,
    [switch]$RemoveVram,
    [switch]$RemoveGeneratedMiko,
    [switch]$DryRun,
    [switch]$PurgeUserConfig,
    [switch]$Legacy
)
if (-not $Legacy) {
    $envScript = Join-Path $PSScriptRoot 'Configure-GalaxyEnv.ps1'
    if (Test-Path -LiteralPath $envScript) {
        $envArgs = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', $envScript, '-Mode', 'Uninstall', '-PackageRoot', (Split-Path -Parent $PSScriptRoot))
        if ($GameRoot) { $envArgs += @('-GameRoot', $GameRoot) }
        foreach ($map in @(@('RemoveModFolder', '-RemoveModFolder'), @('RestoreJar', '-RestoreJar'), @('RemoveEngine', '-RemoveEngine'), @('RemoveFr', '-RemoveFr'), @('RemoveHypernova', '-RemoveHypernova'), @('RemoveMiko', '-RemoveMiko'), @('RemoveJdk25', '-RemoveJdk25'), @('RemoveVram', '-RemoveVram'), @('RemoveGeneratedMiko', '-RemoveGeneratedMiko'), @('PurgeUserConfig', '-PurgeUserConfig'), @('DryRun', '-DryRun'))) { if ((Get-Variable -Name $map[0] -ValueOnly) -eq $true) { $envArgs += $map[1] } }
        & 'powershell.exe' @envArgs
        $envCode = $LASTEXITCODE
        Write-Output ('GK|LEGACY_FORWARDED env=Configure-GalaxyEnv.ps1 mode=Uninstall exit=' + $envCode)
        if ($DryRun -and ($envCode -eq 0 -or $envCode -eq 2 -or $envCode -eq 3)) { Write-Output 'GK|DRY_RUN_DONE'; Write-Output 'GK|UNINSTALL_DONE'; exit 0 }
        exit $envCode
    }
    Write-Output 'GK|LEGACY_FALLBACK Configure-GalaxyEnv.ps1 not found; using legacy uninstaller body'
}
$ErrorActionPreference = 'Stop'
$converterHost = $null
try { $converterHost = (Get-Process -Id $PID -ErrorAction Stop).Path } catch { }
if (-not $converterHost -or -not (Test-Path -LiteralPath $converterHost)) { $converterHost = 'powershell.exe' }
$packageRoot = Split-Path -Parent $PSScriptRoot
if (-not $GameRoot) {
    $sibling = Join-Path (Split-Path -Parent $packageRoot) 'Starsector'
    if (Test-Path -LiteralPath (Join-Path $sibling 'starsector-core\starfarer_obf.jar')) { $GameRoot = $sibling }
}
if (-not $GameRoot) { throw 'Game root not found; pass -GameRoot <Starsector directory>' }
$core = Join-Path $GameRoot 'starsector-core'
$mods = Join-Path $GameRoot 'mods'
if (-not (Test-Path -LiteralPath (Join-Path $core 'starfarer_obf.jar'))) { throw "not a Starsector root: $GameRoot" }
if (-not (Test-Path -LiteralPath $mods)) { throw "mods directory not found: $mods" }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$componentMode = $RemoveEngine -or $RemoveFr -or $RemoveHypernova -or $RemoveMiko -or $RemoveJdk25 -or $RemoveVram -or $RemoveGeneratedMiko
if (-not $componentMode -and -not $RestoreJar) { $RemoveEngine = $true }
if ($RemoveModFolder) { $RemoveEngine = $true }
function Write-Info([string]$text) { Write-Output ('GK|' + $text) }
function Write-Utf8([string]$path, [string]$text) { [System.IO.File]::WriteAllText($path, $text, (New-Object System.Text.UTF8Encoding($false))) }
function Assert-Unlocked([string]$path) {
    if (-not (Test-Path -LiteralPath $path)) { return }
    try {
        $stream = [System.IO.File]::Open($path, [System.IO.FileMode]::Open, [System.IO.FileAccess]::ReadWrite, [System.IO.FileShare]::None)
        $stream.Close()
    } catch {
        throw "file is in use: $path (close Starsector before uninstall)"
    }
}
function Remove-PathSafe([string]$path) {
    if (-not (Test-Path -LiteralPath $path)) { return }
    if ($DryRun) { Write-Info ('WOULD_REMOVE ' + $path); return }
    Remove-Item -LiteralPath $path -Recurse -Force
    Write-Info ('REMOVED ' + $path)
}
if ($RestoreJar) { Assert-Unlocked (Join-Path $core 'starfarer_obf.jar') }
$agentPatterns = @()
if ($RemoveEngine) { $agentPatterns += 'galaxy-kernel-agent\.jar'; $agentPatterns += 'combat-turbo-agent\.jar' }
if ($RemoveFr) { $agentPatterns += 'fr\.jar'; $agentPatterns += 'fr-resource-cache-agent\.jar' }
if ($RemoveHypernova) { $agentPatterns += 'hypernova\.agent\.jar' }
$launchFiles = @()
foreach ($name in @('vmparams', 'fr.vmparams', 'starsector-core\fr.vmparams', 'Miko_Simple.txt', 'Miko_Lite.txt')) {
    $file = Join-Path $GameRoot $name
    if (Test-Path -LiteralPath $file) { $launchFiles += $file }
}
Get-ChildItem -LiteralPath $GameRoot -File -Filter '*.txt' | ForEach-Object {
    if ($launchFiles -notcontains $_.FullName) {
        try { if ([System.IO.File]::ReadAllText($_.FullName) -match 'StarfarerLauncher') { $launchFiles += $_.FullName } } catch { }
    }
}
$launchFiles = @($launchFiles | Select-Object -Unique)
if ($agentPatterns.Count -gt 0) {
    $pattern = '(' + ($agentPatterns -join '|') + ')'
    foreach ($path in $launchFiles) {
        $lines = @([System.IO.File]::ReadAllLines($path))
        $kept = @($lines | Where-Object { $_ -notmatch $pattern })
        if ($kept.Count -eq $lines.Count) { continue }
        if ($DryRun) { Write-Info ('WOULD_REMOVE_AGENT ' + (Split-Path -Leaf $path)); continue }
        $backup = $path + '.bak-galaxykernel-' + $stamp
        Copy-Item -LiteralPath $path -Destination $backup -Force
        Write-Utf8 $path (($kept -join [Environment]::NewLine) + [Environment]::NewLine)
        Write-Info ('REMOVED_AGENT ' + (Split-Path -Leaf $path) + ' backup=' + (Split-Path -Leaf $backup))
    }
}
$enabledPath = Join-Path $mods 'enabled_mods.json'
if (Test-Path -LiteralPath $enabledPath) {
    $removeIds = @()
    if ($RemoveEngine) { $removeIds += 'galaxy_kernel' }
    if ($RemoveHypernova) { $removeIds += 'hypernova_infinite_engine' }
    if ($RemoveVram) { $removeIds += 'VramOptimizer' }
    if ($removeIds.Count -gt 0) {
        $json = Get-Content -LiteralPath $enabledPath -Raw | ConvertFrom-Json
        $old = @($json.enabledMods)
        $list = @($old | Where-Object { $removeIds -notcontains $_ })
        if ($list.Count -ne $old.Count) {
            if ($DryRun) { Write-Info ('WOULD_UPDATE_ENABLED_MODS remove=' + ($removeIds -join ',')) }
            else {
                $backup = $enabledPath + '.bak-galaxykernel-' + $stamp
                Copy-Item -LiteralPath $enabledPath -Destination $backup -Force
                $json.enabledMods = $list
                Write-Utf8 $enabledPath (($json | ConvertTo-Json -Depth 10) + [Environment]::NewLine)
                Write-Info ('UPDATED_ENABLED_MODS backup=' + (Split-Path -Leaf $backup))
            }
        }
    }
}
if ($RemoveEngine) {
    Remove-PathSafe (Join-Path $mods 'galaxy-kernel')
    foreach ($name in @('GalaxyKernelCore.exe', 'GalaxyKernelLauncher.exe', 'GalaxyKernelLauncherSilent.exe')) {
        Remove-PathSafe (Join-Path $GameRoot $name)
        Remove-PathSafe (Join-Path $GameRoot ($name + '.new'))
    }
    Remove-PathSafe (Join-Path $GameRoot 'galaxy-kernel-game-root.txt')
    Remove-PathSafe (Join-Path $GameRoot 'galaxy-launcher.log')
}
if ($RemoveGeneratedMiko) {
    $mikoSimple = Join-Path $GameRoot 'Miko_Simple.txt'
    if (Test-Path -LiteralPath $mikoSimple) {
        $first = (Get-Content -LiteralPath $mikoSimple -TotalCount 1 -ErrorAction SilentlyContinue)
        if ($first -match 'Galaxy Kernel generated') { Remove-PathSafe $mikoSimple } else { Write-Info 'SKIP_USER_MIKO Miko_Simple.txt' }
    }
    $mikoBat = Join-Path $GameRoot 'Miko_Rouge.bat'
    if (Test-Path -LiteralPath $mikoBat) {
        $text = Get-Content -LiteralPath $mikoBat -Raw -ErrorAction SilentlyContinue
        if ($text -match 'Galaxy Kernel Launcher') { Remove-PathSafe $mikoBat } else { Write-Info 'SKIP_USER_MIKO Miko_Rouge.bat' }
    }
}
if ($RemoveFr) {
    foreach ($name in @('fr.jar', 'fr-resource-cache-agent.jar', 'fr.exe', 'fr.bat', 'fr.noterminal.bat', 'fr.readme.txt', 'fr.version.txt', 'fr.vmparams', 'FR_SS.ico')) { Remove-PathSafe (Join-Path $core $name) }
    Remove-PathSafe (Join-Path $GameRoot 'fr-resource-cache')
}
if ($RemoveHypernova) { Remove-PathSafe (Join-Path $mods 'hypernova_infinite_engine') }
if ($RemoveVram) { Remove-PathSafe (Join-Path $mods 'VramOptimizer') }
if ($RemoveJdk25 -or $RemoveMiko) {
    Remove-PathSafe (Join-Path $GameRoot 'jdk-25')
    if (Test-Path -LiteralPath (Join-Path $GameRoot 'mikohime')) { Write-Info 'SKIP_USER_MIKOHIME mikohime directory preserved (user-installed)' }
}
if ($RestoreJar) {
    if ($DryRun) { Write-Info 'WOULD_RESTORE_GAME_JAR' }
    else {
        & $converterHost -NoProfile -ExecutionPolicy Bypass -File (Join-Path $packageRoot 'scripts\Convert-GalaxyKernel.ps1') -Action restore -GameRoot $GameRoot
        if ($LASTEXITCODE -ne 0) { throw 'converter restore failed' }
        Write-Info 'RESTORED_GAME_JAR'
    }
}
if ($DryRun) { Write-Info 'DRY_RUN_DONE' }
Write-Info 'UNINSTALL_DONE'
