param(
    [ValidateSet('check', 'patch', 'restore')]
    [string]$Action = 'check',
    [string]$GameRoot = '',
    [string]$Jar = '',
    [ValidateSet('safe', 'aggressive', 'all')]
    [string]$Profile = '',
    [switch]$Force
)
$ErrorActionPreference = 'Stop'

function Find-ConverterJar {
    $candidates = @(
        (Join-Path $PSScriptRoot 'galaxy-converter.jar'),
        (Join-Path $PSScriptRoot '..\dist\galaxy-converter.jar'),
        (Join-Path $PSScriptRoot '..\lib\galaxy-converter.jar')
    )
    foreach ($candidate in $candidates) {
        if (Test-Path -LiteralPath $candidate) { return (Resolve-Path -LiteralPath $candidate).Path }
    }
    throw 'galaxy-converter.jar not found next to this script or in ..\dist'
}

function Find-Java([string]$root) {
    $candidates = @()
    if ($env:STARCORE_JAVA -and (Test-Path -LiteralPath $env:STARCORE_JAVA)) { $candidates += $env:STARCORE_JAVA }
    if ($root) {
        $candidates += (Join-Path $root 'jre\bin\java.exe')
        $candidates += (Join-Path $root 'starsector-core\jre\bin\java.exe')
        $candidates += (Get-ChildItem -LiteralPath $root -Directory -Filter 'jdk*' -ErrorAction SilentlyContinue | ForEach-Object { Join-Path $_.FullName 'bin\java.exe' })
    }
    if ($env:JAVA_HOME) { $candidates += (Join-Path $env:JAVA_HOME 'bin\java.exe') }
    $pathJava = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($pathJava) { $candidates += $pathJava.Source }
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate)) { return $candidate }
    }
    throw 'Java 17+ not found; install any Java 17+ (JRE/JDK), set JAVA_HOME, or pass -GameRoot with a jre/ directory'
}

function Find-GameRoot {
    $bases = @($PSScriptRoot, (Join-Path $PSScriptRoot '..'), (Join-Path $PSScriptRoot '..\..'), (Get-Location).Path)
    foreach ($base in $bases) {
        $candidate = Join-Path $base 'starsector-core\starfarer_obf.jar'
        if (Test-Path -LiteralPath $candidate) { return (Resolve-Path -LiteralPath (Join-Path $base '.')).Path }
    }
    return ''
}

if (-not $GameRoot -and -not $Jar) { $GameRoot = Find-GameRoot }
if (-not $GameRoot -and -not $Jar) { throw 'Starsector game root not found; pass -GameRoot <dir> or -Jar <starfarer_obf.jar>' }
if (-not $Jar -and $GameRoot) { $Jar = Join-Path $GameRoot 'starsector-core\starfarer_obf.jar' }
$converterJar = Find-ConverterJar
$java = Find-Java $GameRoot
$configPath = Join-Path (Split-Path -Parent $PSScriptRoot) 'config\galaxy-kernel.properties'
$arguments = @('-jar', $converterJar, $Action)
if (Test-Path -LiteralPath $configPath) { $arguments = @('-Dstarsector.galaxy.config=' + $configPath) + $arguments }
if ($Jar) { $arguments += @('--jar', $Jar) } else { $arguments += @('--game-root', $GameRoot) }
if ($Action -eq 'patch' -and $Profile) { $arguments += @('--profile', $Profile) }
if ($Action -eq 'restore' -and $Force) { $arguments += '--force' }
Write-Output ('JAVA=' + $java)
Write-Output ('CONVERTER=' + $converterJar)
Write-Output ('JAR=' + $Jar)
& $java @arguments
exit $LASTEXITCODE
