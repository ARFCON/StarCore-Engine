param(
    [string]$GameRoot = '',
    [string]$JdkHome = '',
    [switch]$SkipTests
)
$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
if (-not $GameRoot) { throw 'GameRoot is required; pass -GameRoot <Starsector directory>' }
$Core = Join-Path $GameRoot 'starsector-core'
if (-not (Test-Path -LiteralPath $Core)) { throw "game core not found: $Core" }
if (-not $JdkHome) {
    foreach ($candidate in @('C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot', $env:JAVA_HOME)) {
        if ($candidate -and (Test-Path -LiteralPath (Join-Path $candidate 'bin\javac.exe'))) { $JdkHome = $candidate; break }