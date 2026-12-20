param(
    [string]$GameRoot = '',
    [switch]$SkipJarPatch,
    [switch]$NoEnable,
    [switch]$DryRun
)
$ErrorActionPreference = 'Stop'
$converterHost = $null
try { $converterHost = (Get-Process -Id $PID -ErrorAction Stop).Path } catch { }
if (-not $converterHost -or -not (Test-Path -LiteralPath $converterHost)) { $converterHost = 'powershell.exe' }
$packageRoot = Split-Path -Parent $PSScriptRoot
$modSource = Join-Path $packageRoot 'mod\galaxy-kernel'
if (-not (Test-Path -LiteralPath $modSource)) { throw "mod source not found: $modSource" }
if (-not $GameRoot) {
    $sibling = Join-Path (Split-Path -Parent $packageRoot) 'Starsector'
    if (Test-Path -LiteralPath (Join-Path $sibling 'starsector-core\starfarer_obf.jar')) { $GameRoot = $sibling }
}
if (-not $GameRoot) { throw 'Game root not found; pass -GameRoot <Starsector directory>' }
$core = Join-Path $GameRoot 'starsector-core'
if (-not (Test-Path -LiteralPath (Join-Path $core 'starfarer_obf.jar'))) { throw "not a Starsector root: $GameRoot" }
$converterScript = Join-Path $packageRoot 'scripts\Convert-GalaxyKernel.ps1'
if (-not (Test-Path -LiteralPath $converterScript)) { throw "converter script not found: $converterScript" }
$converterJarFound = $false
foreach ($cj in @((Join-Path $packageRoot 'scripts\galaxy-converter.jar'), (Join-Path $packageRoot 'dist\galaxy-converter.jar'), (Join-Path $packageRoot 'lib\galaxy-converter.jar'))) { if (Test-Path -LiteralPath $cj) { $converterJarFound = $true; break } }
if (-not $converterJarFound) { throw 'galaxy-converter.jar not found in package (scripts/dist/lib)' }
$javaFound = (Test-Path -LiteralPath (Join-Path $GameRoot 'jdk-28+13\bin\java.exe')) -or (Test-Path -LiteralPath (Join-Path $GameRoot 'jre\bin\java.exe')) -or (Test-Path -LiteralPath (Join-Path $GameRoot 'starsector-core\jre\bin\java.exe')) -or ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) -or [bool](Get-Command java.exe -ErrorAction SilentlyContinue)
if (-not $javaFound) { throw 'Java 17+ not found; install/repair Java 28 first' }
$mods = Join-Path $GameRoot 'mods'
if (-not (Test-Path -LiteralPath $mods)) { throw "mods directory not found: $mods" }
$modTarget = Join-Path $mods 'galaxy-kernel'
$agentLine = '-javaagent:../mods/galaxy-kernel/agent/galaxy-kernel-agent.jar=../mods/galaxy-kernel/config/combat_turbo.properties'
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
function Write-Info([string]$text) { Write-Output ('GK|' + $text) }
function Write-Utf8([string]$path, [string]$text) { [System.IO.File]::WriteAllText($path, $text, (New-Object System.Text.UTF8Encoding($false))) }
function Add-AgentLine([string]$path) {
    $lines = @([System.IO.File]::ReadAllLines($path))
    $newAgentCount = @($lines | Where-Object { $_ -match 'galaxy-kernel-agent\.jar' }).Count
    $oldAgentCount = @($lines | Where-Object { $_ -match 'combat-turbo-agent\.jar' }).Count
    if ($newAgentCount -eq 1 -and $oldAgentCount -eq 0) { Write-Info ('AGENT_ALREADY ' + (Split-Path -Leaf $path)); return }
    $lines = @($lines | Where-Object { $_ -notmatch '(combat-turbo-agent|galaxy-kernel-agent)\.jar' })
    $target = -1
    if ((Split-Path -Leaf $path) -like '*.vmparams' -or (Split-Path -Leaf $path) -eq 'vmparams') { $target = 0 }
    else {
        for ($i = 0; $i -lt $lines.Count; $i++) { if ($lines[$i] -match '^\s*-javaagent') { $target = $i; break } }
        if ($target -lt 0) { for ($i = 0; $i -lt $lines.Count; $i++) { if ($lines[$i] -match '^\s*(-classpath|-cp|--class-path)\b') { $target = $i; break } } }
        if ($target -lt 0) { for ($i = 0; $i -lt $lines.Count; $i++) { if ($lines[$i] -match 'com\.fs\.starfarer\.StarfarerLauncher') { $target = $i; break } } }
    }
    if ($target -lt 0) { throw "cannot find JVM argument insertion point: $path" }
    if ($DryRun) { Write-Info ('WOULD_PATCH ' + (Split-Path -Leaf $path) + ' at ' + ($target + 1)); return }
    $backup = $path + '.bak-galaxykernel-' + $stamp
    Copy-Item -LiteralPath $path -Destination $backup -Force
    $newLines = @()
    for ($i = 0; $i -lt $target; $i++) { $newLines += $lines[$i] }
    $newLines += $agentLine
    for ($i = $target; $i -lt $lines.Count; $i++) { $newLines += $lines[$i] }
    Write-Utf8 $path (($newLines -join [Environment]::NewLine) + [Environment]::NewLine)
    Write-Info ('PATCHED_AGENT ' + (Split-Path -Leaf $path) + ' backup=' + (Split-Path -Leaf $backup))
}
Write-Info ('GAME_ROOT ' + (Resolve-Path -LiteralPath $GameRoot).Path)
if ($DryRun) { Write-Info ('WOULD_COPY_MOD ' + $modSource + ' -> ' + $modTarget) }
else {
    if (Test-Path -LiteralPath $modTarget) { Remove-Item -LiteralPath $modTarget -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $modTarget | Out-Null
    Copy-Item -Path (Join-Path $modSource '*') -Destination $modTarget -Recurse -Force
    Write-Info ('COPIED_MOD ' + $modTarget)
    $launcherDist = Join-Path $packageRoot 'dist'
    foreach ($launcherName in @('GalaxyKernelLauncher.exe', 'GalaxyKernelLauncherSilent.exe', 'GalaxyKernelCore.exe')) {
        $launcherSource = Join-Path $launcherDist $launcherName
        if (Test-Path -LiteralPath $launcherSource) {
            $launcherDest = Join-Path $GameRoot $launcherName
            $sameLauncher = $false
            if (Test-Path -LiteralPath $launcherDest) {
                try { $sameLauncher = ((Get-FileHash -LiteralPath $launcherSource -Algorithm SHA256).Hash -eq (Get-FileHash -LiteralPath $launcherDest -Algorithm SHA256).Hash) } catch { }
            }
            if ($sameLauncher) {
                Write-Info ('SAME_LAUNCHER ' + $launcherName)
                continue
            }
            try {
                Copy-Item -LiteralPath $launcherSource -Destination $launcherDest -Force -ErrorAction Stop
                Write-Info ('COPIED_LAUNCHER ' + $launcherName)
            } catch {
                $staged = $launcherDest + '.new'
                Copy-Item -LiteralPath $launcherSource -Destination $staged -Force -ErrorAction Stop
                Write-Info ('STAGED_LAUNCHER_UPDATE ' + $launcherName + ' -> ' + (Split-Path -Leaf $staged))
                Write-Info ('CLOSE_CONSOLE_AND_REPLACE ' + $launcherName + ' is currently in use')
            }
        }
    }
}
$launchFiles = @()
foreach ($name in @('vmparams', 'fr.vmparams', 'Miko_Simple.txt', 'Miko_Lite.txt')) {
    $p = Join-Path $GameRoot $name
    if (Test-Path -LiteralPath $p) { $launchFiles += $p }
}
Get-ChildItem -LiteralPath $GameRoot -File -Filter '*.txt' | ForEach-Object {
    if ($launchFiles -notcontains $_.FullName) {
        $text = [System.IO.File]::ReadAllText($_.FullName)
        if ($text -match 'StarfarerLauncher' -and $text -match '(-classpath|-cp|--class-path)') { $launchFiles += $_.FullName }
    }
}
$launchFiles = @($launchFiles | Select-Object -Unique)
$mikoArgFiles = @($launchFiles | Where-Object { (Split-Path -Leaf $_) -like 'Miko_*.txt' })
if ($mikoArgFiles.Count -eq 0) { Write-Info 'WARN_MIKO_ARGFILE_MISSING no Miko_Simple.txt/Miko_Lite.txt; install Miko prerequisite before launching' }
foreach ($launch in $launchFiles) { Add-AgentLine $launch }
if (-not $NoEnable) {
    $enabledPath = Join-Path $mods 'enabled_mods.json'
    if (Test-Path -LiteralPath $enabledPath) {
        $json = Get-Content -LiteralPath $enabledPath -Raw | ConvertFrom-Json
        $list = @($json.enabledMods)
        if ($list -notcontains 'galaxy_kernel') {
            if ($DryRun) { Write-Info 'WOULD_ENABLE_MOD galaxy_kernel' }
            else {
                $backup = $enabledPath + '.bak-galaxykernel-' + $stamp
                Copy-Item -LiteralPath $enabledPath -Destination $backup -Force
                $json.enabledMods = @($list + 'galaxy_kernel')
                Write-Utf8 $enabledPath (($json | ConvertTo-Json -Depth 10) + [Environment]::NewLine)
                Write-Info ('ENABLED_MOD galaxy_kernel backup=' + (Split-Path -Leaf $backup))
            }
        } else { Write-Info 'MOD_ALREADY_ENABLED galaxy_kernel' }
    } else { Write-Info 'ENABLED_MODS_MISSING (enable galaxy_kernel in launcher)' }
}
if (-not $SkipJarPatch) {
    $state = Join-Path $core 'starfarer_obf.jar.galaxy-kernel.state'
    if ($DryRun) {
        if (Test-Path -LiteralPath $state) { Write-Info 'WOULD_RESTORE_AND_REPATCH_GAME_JAR profile=all' }
        else { Write-Info 'WOULD_PATCH_GAME_JAR profile=all' }
    }
    else {
        if (Test-Path -LiteralPath $state) {
            & $converterHost -NoProfile -ExecutionPolicy Bypass -File $converterScript -Action restore -GameRoot $GameRoot
            if ($LASTEXITCODE -ne 0) { throw 'converter restore failed before update' }
            Write-Info 'RESTORED_GAME_JAR_FOR_UPDATE'
        }
        & $converterHost -NoProfile -ExecutionPolicy Bypass -File $converterScript -Action patch -GameRoot $GameRoot
        if ($LASTEXITCODE -ne 0) { throw 'converter patch failed' }
        Write-Info 'PATCHED_GAME_JAR profile=all'
    }
}
Write-Info 'INSTALL_DONE'
