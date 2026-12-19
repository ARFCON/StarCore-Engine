param(
    [string]$GameRoot = '',
    [switch]$RemoveModFolder,
    [switch]$RestoreJar
)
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
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
function Write-Info([string]$text) { Write-Output ('GK|' + $text) }
function Write-Utf8([string]$path, [string]$text) { [System.IO.File]::WriteAllText($path, $text, (New-Object System.Text.UTF8Encoding($false))) }
foreach ($name in @('vmparams', 'fr.vmparams', 'Miko_Simple.txt', 'Miko_Lite.txt')) {
    $path = Join-Path $GameRoot $name
    if (-not (Test-Path -LiteralPath $path)) { continue }
    $lines = @([System.IO.File]::ReadAllLines($path))
    $kept = @($lines | Where-Object { $_ -notmatch '(combat-turbo-agent|galaxy-kernel-agent)\.jar' })
    if ($kept.Count -ne $lines.Count) {
        $backup = $path + '.bak-galaxykernel-' + $stamp
        Copy-Item -LiteralPath $path -Destination $backup -Force
        Write-Utf8 $path (($kept -join [Environment]::NewLine) + [Environment]::NewLine)
        Write-Info ('REMOVED_AGENT ' + $name)
    }
}
$enabledPath = Join-Path $mods 'enabled_mods.json'
if (Test-Path -LiteralPath $enabledPath) {
    $json = Get-Content -LiteralPath $enabledPath -Raw | ConvertFrom-Json
    $list = @($json.enabledMods | Where-Object { $_ -ne 'galaxy_kernel' })
    if ($list.Count -ne @($json.enabledMods).Count) {
        $backup = $enabledPath + '.bak-galaxykernel-' + $stamp
        Copy-Item -LiteralPath $enabledPath -Destination $backup -Force
        $json.enabledMods = $list
        Write-Utf8 $enabledPath (($json | ConvertTo-Json -Depth 10) + [Environment]::NewLine)
        Write-Info 'DISABLED_MOD galaxy_kernel'
    }
}
if ($RemoveModFolder) {
    $modTarget = Join-Path $mods 'galaxy-kernel'
    if (Test-Path -LiteralPath $modTarget) { Remove-Item -LiteralPath $modTarget -Recurse -Force; Write-Info 'REMOVED_MOD_FOLDER' }
}
if ($RestoreJar) {
    & $converterHost -NoProfile -ExecutionPolicy Bypass -File (Join-Path $packageRoot 'scripts\Convert-GalaxyKernel.ps1') -Action restore -GameRoot $GameRoot
    if ($LASTEXITCODE -ne 0) { throw 'converter restore failed' }
    Write-Info 'RESTORED_GAME_JAR'
}
Write-Info 'UNINSTALL_DONE'
