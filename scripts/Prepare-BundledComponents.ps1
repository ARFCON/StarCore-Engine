param(
    [Parameter(Mandatory=$true)][string]$GameRoot,
    [string]$OutDir = '',
    [string]$JdkSource = '',
    [switch]$SkipJdk
)
$ErrorActionPreference = 'Stop'
if (-not $OutDir) { $OutDir = Join-Path (Split-Path -Parent $PSScriptRoot) 'bundled' }
$bundled = Join-Path $OutDir 'bundled'
New-Item -ItemType Directory -Force -Path $bundled,(Join-Path $bundled 'LICENSES') | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem
function New-ZipFromDir([string]$sourceDir, [string]$zipPath) {
    if (Test-Path -LiteralPath $zipPath) { Remove-Item -LiteralPath $zipPath -Force }
    [System.IO.Compression.ZipFile]::CreateFromDirectory($sourceDir, $zipPath, [System.IO.Compression.CompressionLevel]::Optimal, $false)
}
$frZip = Join-Path $bundled 'fr.zip'
if (Test-Path -LiteralPath $frZip) { Remove-Item -LiteralPath $frZip -Force }
$core = Join-Path $GameRoot 'starsector-core'
$frFiles = @(Get-ChildItem -LiteralPath $core -File | Where-Object { $_.Name -like 'fr*' -or $_.Name -eq 'FR_SS.ico' })
if ($frFiles.Count -eq 0) { throw 'FR files not found in starsector-core' }
$archive = [System.IO.Compression.ZipFile]::Open($frZip, [System.IO.Compression.ZipArchiveMode]::Create)
try { foreach ($file in $frFiles) { [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $file.FullName, $file.Name, [System.IO.Compression.CompressionLevel]::Optimal) } } finally { $archive.Dispose() }
New-ZipFromDir (Join-Path $GameRoot 'mods\hypernova_infinite_engine') (Join-Path $bundled 'hypernova.zip')
New-ZipFromDir (Join-Path $GameRoot 'mods\VramOptimizer') (Join-Path $bundled 'vramoptimizer.zip')
New-ZipFromDir (Join-Path $GameRoot 'mikohime') (Join-Path $bundled 'mikohime.zip')
$jdkZip = Join-Path $bundled 'jdk28.zip'
if (-not $SkipJdk) {
    if (-not $JdkSource) { $JdkSource = Join-Path $GameRoot 'jdk-28+13' }
    if (-not (Test-Path -LiteralPath (Join-Path $JdkSource 'bin\java.exe'))) { throw "JDK 28 source not found: $JdkSource" }
    if (Test-Path -LiteralPath $jdkZip) { Remove-Item -LiteralPath $jdkZip -Force }
    $jdkArchive = [System.IO.Compression.ZipFile]::Open($jdkZip, [System.IO.Compression.ZipArchiveMode]::Create)
    try {
        $jdkBase = (Resolve-Path -LiteralPath $JdkSource).Path.TrimEnd('\')
        foreach ($file in (Get-ChildItem -LiteralPath $JdkSource -Recurse -File | Where-Object { $_.Name -ne 'src.zip' -and -not ($_.Name -like 'classes_*.jsa') })) {
            $rel = $file.FullName.Substring($jdkBase.Length + 1).Replace('\','/')
            [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($jdkArchive, $file.FullName, ('jdk-28+13/' + $rel), [System.IO.Compression.CompressionLevel]::Optimal)
        }
    } finally { $jdkArchive.Dispose() }
}
$licenses = Join-Path $bundled 'LICENSES'
if (Test-Path -LiteralPath (Join-Path $GameRoot 'mods\VramOptimizer\LICENSE')) { Copy-Item -LiteralPath (Join-Path $GameRoot 'mods\VramOptimizer\LICENSE') -Destination (Join-Path $licenses 'VramOptimizer-LICENSE.txt') -Force }
if (Test-Path -LiteralPath (Join-Path $core 'fr.readme.txt')) { Copy-Item -LiteralPath (Join-Path $core 'fr.readme.txt') -Destination (Join-Path $licenses 'FR-readme.txt') -Force }
if (Test-Path -LiteralPath (Join-Path $GameRoot 'mods\hypernova_infinite_engine\README-install.txt')) { Copy-Item -LiteralPath (Join-Path $GameRoot 'mods\hypernova_infinite_engine\README-install.txt') -Destination (Join-Path $licenses 'Hypernova-README-install.txt') -Force }
try { Invoke-WebRequest -UseBasicParsing -Uri 'https://raw.githubusercontent.com/f25h-233/Hypernova-Infinite-Engine/main/LICENSE' -OutFile (Join-Path $licenses 'Hypernova-LICENSE.txt') -TimeoutSec 20 } catch { try { Invoke-WebRequest -UseBasicParsing -Uri 'https://raw.githubusercontent.com/f25h-233/Hypernova-Infinite-Engine/master/LICENSE' -OutFile (Join-Path $licenses 'Hypernova-LICENSE.txt') -TimeoutSec 20 } catch { } }
$manifest = [ordered]@{ format = 1; source = 'Galaxy Kernel bundled preset (local game components)'; components = [ordered]@{ fr = @{ archive = 'fr.zip'; version = (Get-Content -LiteralPath (Join-Path $core 'fr.version.txt') -ErrorAction SilentlyContinue | Select-Object -First 1) }; hypernova = @{ archive = 'hypernova.zip' }; mikohime = @{ archive = 'mikohime.zip' }; vramoptimizer = @{ archive = 'vramoptimizer.zip' }; jdk28 = @{ archive = 'jdk28.zip'; version = '28+13' } } }
[System.IO.File]::WriteAllText((Join-Path $bundled 'manifest.json'), ($manifest | ConvertTo-Json -Depth 6), (New-Object System.Text.UTF8Encoding($false)))
$notice = @(
    'Galaxy Kernel bundled component preset',
    '',
    'This folder contains locally packaged copies of installed components for offline/first install:',
    '- FR / Fast Rendering (Halke1986/starsector-render; Unlicense)',
    '- Hypernova Infinite Engine (f25h-233/Hypernova-Infinite-Engine; Apache-2.0)',
    '- VramOptimizer (DeCEll-1/VramOptimizer; MIT)',
    '- Mikohime Unofficial Java 28 Configurator (GaiusCassiusL; license not declared in GitHub API - review before public redistribution)',
    '- Adoptium OpenJDK 28 (jdk-28+13; GPLv2 with Classpath Exception; see legal/ inside jdk28.zip)',
    '',
    'The launcher installs these bundled copies when a component is missing, including the bundled JDK 28 archive, then checks the official GitHub latest release and updates if newer/available.',
    'Third-party components remain subject to their own licenses; see LICENSES/.'
) -join "`r`n"
[System.IO.File]::WriteAllText((Join-Path $bundled 'NOTICE.txt'), $notice + "`r`n", (New-Object System.Text.UTF8Encoding($false)))
Get-ChildItem -LiteralPath $bundled -File | ForEach-Object { $_.Name + ' ' + $_.Length }