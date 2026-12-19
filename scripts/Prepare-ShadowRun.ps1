param(
    [string]$GameRoot = (Join-Path $PSScriptRoot '..\..\..\Starsector'),
    [string]$AgentJar = '',
    [string]$OutputDir = '',
    [switch]$Aggressive,
    [switch]$Perf,
    [int]$MarketDivisor = 1
)
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
if (-not $AgentJar) { $AgentJar = Join-Path $ProjectRoot 'dist\galaxy-agent.jar' }
if (-not $OutputDir) { $OutputDir = Join-Path $ProjectRoot 'runtime\generated' }
$miko = Join-Path $GameRoot 'Miko_Simple.txt'
$javaExe = Join-Path $GameRoot 'jdk-28+13\bin\java.exe'
$coreDir = Join-Path $GameRoot 'starsector-core'
foreach ($required in @($miko, $AgentJar, $javaExe, $coreDir)) {
    if (-not (Test-Path -LiteralPath $required)) { throw "missing required path: $required" }
}
$lines = @(Get-Content -LiteralPath $miko)
$insertAt = -1
for ($i = 0; $i -lt $lines.Count; $i++) {
    if ($lines[$i] -match '^\s*-classpath\s') { $insertAt = $i; break }
}
if ($insertAt -lt 0) { throw 'classpath line not found in Miko_Simple.txt' }
$injected = @(
    ('-javaagent:' + (Resolve-Path -LiteralPath $AgentJar).Path),
    '-Dstarsector.galaxy.kernel=shadow',
    '-Dstarsector.galaxy.index=true',
    ('-Dstarsector.galaxy.index.shadow=' + $(if ($Aggressive -or $Perf) { 'false' } else { 'true' })),
    '-Dstarsector.galaxy.fastpath=true'
)
if ($Aggressive) {
    $injected += '-Dstarsector.galaxy.schedule=true'
    $injected += ('-Dstarsector.galaxy.marketDivisor=' + [Math]::Max(1, [Math]::Min(16, $MarketDivisor)))
}
$outputLines = @()
if ($insertAt -gt 0) { $outputLines += $lines[0..($insertAt - 1)] }
$outputLines += $injected
$outputLines += $lines[$insertAt..($lines.Count - 1)]
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
if ($Aggressive) { $tag = 'aggressive'; $title = 'Aggressive' }
elseif ($Perf) { $tag = 'index-perf'; $title = 'IndexPerf' }
else { $tag = 'shadow'; $title = 'Shadow' }
$argFile = Join-Path $OutputDir ('Miko_Simple.galaxy-' + $tag + '.txt')
$batFile = Join-Path $OutputDir ('Start-Galaxy' + $title + '.bat')
Set-Content -LiteralPath $argFile -Value $outputLines -Encoding ASCII
$batLines = @(
    '@ECHO OFF',
    ('@TITLE Starsector Galaxy ' + $title + ' Test'),
    ('IF EXIST "' + (Join-Path $coreDir 'starfarer_obf.jar.galaxy-kernel.state') + '" ('),
    '    ECHO Galaxy Kernel: live JAR is already converted to JAR mode.',
    '    ECHO Use the original game launcher, not this agent launcher.',
    '    PAUSE',
    '    EXIT /B 1',
    ')',
    ('CD /D "' + $coreDir + '"'),
    ('"' + $javaExe + '" "@' + $argFile + '"'),
    'if errorlevel 1 pause'
)
Set-Content -LiteralPath $batFile -Value $batLines -Encoding ASCII
Write-Output ('ARG_FILE=' + $argFile)
Write-Output ('BAT_FILE=' + $batFile)
if ($Aggressive -or $Perf) { Write-Output 'PERF_RUN_PREPARED_NOT_LAUNCHED' } else { Write-Output 'SHADOW_RUN_PREPARED_NOT_LAUNCHED' }
