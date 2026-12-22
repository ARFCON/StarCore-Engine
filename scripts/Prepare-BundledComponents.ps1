param(
    [Parameter(Mandatory=$true)][string]$GameRoot,
    [string]$OutDir = '',
    [string]$JdkSource = '',
    [string]$UpstreamDir = '',
    [switch]$SkipJdk,
    [switch]$SkipVram
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
if (-not $OutDir) { $OutDir = $root }
$bundled = Join-Path $OutDir 'bundled'
if (-not $UpstreamDir) { throw '-UpstreamDir is required; pass the directory containing the pinned upstream archives' }
if (-not (Test-Path -LiteralPath $UpstreamDir)) { throw ('upstream directory not found: ' + $UpstreamDir) }
$UpstreamDir = (Resolve-Path -LiteralPath $UpstreamDir).Path
New-Item -ItemType Directory -Force -Path $bundled,(Join-Path $bundled 'LICENSES') | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem
$FrSpec = @{ File = 'fast_rendering_v1.0.10.zip'; Bytes = 844019; Sha256 = 'AE26BCB62645686741CD39F1A466409C550A49E3F804C2F55DB302A8E825C55D'; Version = 'v1.0.10' }
$FrCacheSpec = @{ File = 'FR.Resource.Cache.-v0.6.1.zip'; Bytes = 55050; Sha256 = '542254302E3F3F570FDA7D973F081175358D992A712D8617590B15F83A3FFE8B'; Version = '0.6.1' }
$HypernovaSpec = @{ File = 'hypernova-1.9.11.zip'; Bytes = 11895960; Sha256 = '5B08C1165ECE9BDB9BFC18A9C152A2A00E0FA5FA5047B306DF745F28141BF06B'; Version = '1.9.11' }

function Read-ZipEntryText([string]$ZipPath, [string]$EntryName) {
    $zip = [System.IO.Compression.ZipFile]::OpenRead($ZipPath)
    try {
        $entry = $zip.GetEntry($EntryName)
        if (-not $entry) { return '' }
        $reader = New-Object System.IO.StreamReader($entry.Open())
        try { return $reader.ReadToEnd() } finally { $reader.Dispose() }
    } finally { $zip.Dispose() }
}

function Expand-PinnedZip($Spec, [string]$Dest) {
    $path = Join-Path $UpstreamDir $Spec.File
    if (-not (Test-Path -LiteralPath $path)) { throw ('upstream archive not found: ' + $Spec.File) }
    $item = Get-Item -LiteralPath $path
    if ($item.Length -ne $Spec.Bytes) { throw ('size mismatch for ' + $Spec.File + ': ' + $item.Length + ' != ' + $Spec.Bytes) }
    $hash = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToUpperInvariant()
    if ($hash -ne $Spec.Sha256) { throw ('sha256 mismatch for ' + $Spec.File + ': ' + $hash) }
    if (Test-Path -LiteralPath $Dest) { Remove-Item -LiteralPath $Dest -Recurse -Force }
    [System.IO.Compression.ZipFile]::ExtractToDirectory($path, $Dest)
}

function New-ZipFromDir([string]$sourceDir, [string]$zipPath) {
    if (Test-Path -LiteralPath $zipPath) { Remove-Item -LiteralPath $zipPath -Force }
    [System.IO.Compression.ZipFile]::CreateFromDirectory($sourceDir, $zipPath, [System.IO.Compression.CompressionLevel]::Optimal, $false)
}

function Copy-RequiredSource([string]$Source, [string]$Dest) {
    if (-not (Test-Path -LiteralPath $Source)) { throw ('required file not found: ' + $Source) }
    Copy-Item -LiteralPath $Source -Destination $Dest -Force
}

$stage = Join-Path ([System.IO.Path]::GetTempPath()) ('galaxy-kernel-prepare-' + [Guid]::NewGuid().ToString('N'))
try {
    New-Item -ItemType Directory -Force -Path $stage | Out-Null
    $frStage = Join-Path $stage 'fr'
    $frcStage = Join-Path $stage 'frc'
    $hnStage = Join-Path $stage 'hn'
    Expand-PinnedZip $FrSpec $frStage
    Expand-PinnedZip $FrCacheSpec $frcStage
    Expand-PinnedZip $HypernovaSpec $hnStage

    $frRoot = Join-Path $frStage 'fast_rendering_v1.0.10'
    foreach ($name in @('fr.jar','fr.exe','fr.bat','fr.readme.txt','fr.version.txt','fr.vmparams')) {
        if (-not (Test-Path -LiteralPath (Join-Path $frRoot $name))) { throw ('FR archive missing ' + $name) }
    }
    $frVersion = ([System.IO.File]::ReadAllText((Join-Path $frRoot 'fr.version.txt'))).Trim()
    if ($frVersion -ne $FrSpec.Version) { throw ('FR version mismatch: ' + $frVersion) }
    if ((Read-ZipEntryText (Join-Path $frRoot 'fr.jar') 'META-INF/MANIFEST.MF') -notmatch 'Premain-Class:\s*com\.genir\.renderer\.agent\.Agent') { throw 'FR jar premain mismatch' }
    $frcJar = Join-Path $frcStage 'fr-resource-cache-agent.jar'
    $frcManifest = Read-ZipEntryText $frcJar 'META-INF/MANIFEST.MF'
    if ($frcManifest -notmatch 'Premain-Class:\s*dev\.frresourcecache\.FrResourceCacheAgent') { throw 'FR Resource Cache premain mismatch' }
    if ($frcManifest -notmatch ('Implementation-Version:\s*' + [regex]::Escape($FrCacheSpec.Version))) { throw 'FR Resource Cache version mismatch' }
    $frZip = Join-Path $bundled 'fr.zip'
    if (Test-Path -LiteralPath $frZip) { Remove-Item -LiteralPath $frZip -Force }
    $archive = [System.IO.Compression.ZipFile]::Open($frZip, [System.IO.Compression.ZipArchiveMode]::Create)
    try {
        foreach ($name in @('FR_SS.ico','fr-resource-cache-agent.jar','fr.bat','fr.exe','fr.jar','fr.noterminal.bat','fr.readme.txt','fr.version.txt','fr.vmparams')) {
            if ($name -eq 'FR_SS.ico' -or $name -eq 'fr.noterminal.bat') {
                $src = Join-Path $UpstreamDir ('fr-extra\' + $name)
                if (-not (Test-Path -LiteralPath $src)) { Write-Warning ('FR legacy extra missing: ' + $name); continue }
            } elseif ($name -eq 'fr-resource-cache-agent.jar') { $src = $frcJar } else { $src = Join-Path $frRoot $name }
            [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $src, $name, [System.IO.Compression.CompressionLevel]::Optimal)
        }
    } finally { $archive.Dispose() }

    $hnRoot = Join-Path $hnStage 'hypernova_infinite_engine'
    $hnInfo = Get-Content -Raw -LiteralPath (Join-Path $hnRoot 'mod_info.json') | ConvertFrom-Json
    $hnVersion = '' + $hnInfo.version.major + '.' + $hnInfo.version.minor + '.' + $hnInfo.version.patch
    if ($hnVersion -ne $HypernovaSpec.Version) { throw ('Hypernova version mismatch: ' + $hnVersion) }
    New-ZipFromDir $hnRoot (Join-Path $bundled 'hypernova.zip')

    if (-not $SkipVram) { New-ZipFromDir (Join-Path $GameRoot 'mods\VramOptimizer') (Join-Path $bundled 'vramoptimizer.zip') }
    $jdkZip = Join-Path $bundled 'jdk25.zip'
    if (-not $SkipJdk) {
        if (-not $JdkSource) { $JdkSource = Join-Path $GameRoot 'jdk-25' }
        if (-not (Test-Path -LiteralPath (Join-Path $JdkSource 'bin\java.exe'))) { throw ('JDK 25 source not found: ' + $JdkSource) }
        if (Test-Path -LiteralPath $jdkZip) { Remove-Item -LiteralPath $jdkZip -Force }
        $jdkArchive = [System.IO.Compression.ZipFile]::Open($jdkZip, [System.IO.Compression.ZipArchiveMode]::Create)
        try {
            $jdkBase = (Resolve-Path -LiteralPath $JdkSource).Path.TrimEnd('\')
            foreach ($file in (Get-ChildItem -LiteralPath $JdkSource -Recurse -File | Where-Object { $_.Name -ne 'src.zip' -and -not ($_.Name -like 'classes_*.jsa') })) {
                $rel = $file.FullName.Substring($jdkBase.Length + 1).Replace('\','/')
                [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($jdkArchive, $file.FullName, ('jdk-25/' + $rel), [System.IO.Compression.CompressionLevel]::Optimal)
            }
        } finally { $jdkArchive.Dispose() }
    }
    foreach ($req in @('fr.zip','hypernova.zip','vramoptimizer.zip','jdk25.zip')) {
        if (-not (Test-Path -LiteralPath (Join-Path $bundled $req))) { throw ('missing bundled archive: ' + $req) }
    }

    $licenses = Join-Path $bundled 'LICENSES'
    if (-not $SkipVram -and (Test-Path -LiteralPath (Join-Path $GameRoot 'mods\VramOptimizer\LICENSE'))) { Copy-Item -LiteralPath (Join-Path $GameRoot 'mods\VramOptimizer\LICENSE') -Destination (Join-Path $licenses 'VramOptimizer-LICENSE.txt') -Force }
    Copy-RequiredSource (Join-Path $frRoot 'fr.readme.txt') (Join-Path $licenses 'FR-readme.txt')
    Copy-RequiredSource (Join-Path $UpstreamDir 'fr-LICENSE.txt') (Join-Path $licenses 'FR-UNLICENSE.txt')
    Copy-RequiredSource (Join-Path $UpstreamDir 'FRRC-LICENSE.txt') (Join-Path $licenses 'FRRC-UNLICENSE.txt')
    Copy-RequiredSource (Join-Path $UpstreamDir 'FRRC-README.md') (Join-Path $licenses 'FRRC-README.md')
    Copy-RequiredSource (Join-Path $hnRoot 'README-install.txt') (Join-Path $licenses 'Hypernova-README-install.txt')
    Copy-RequiredSource (Join-Path $UpstreamDir 'Hypernova-LICENSE.txt') (Join-Path $licenses 'Hypernova-LICENSE.txt')
    Copy-RequiredSource (Join-Path $UpstreamDir 'Hypernova-NOTICE.txt') (Join-Path $licenses 'Hypernova-NOTICE.txt')
    $sources = @(
        'Galaxy Kernel bundled component sources (0.63 W3)',
        '',
        'FR / Fast Rendering ' + $FrSpec.Version + ' -> bundled/fr.zip',
        '  release: https://github.com/Halke1986/starsector-render/releases/download/v1.0.10/fast_rendering_v1.0.10.zip',
        '  bytes: ' + $FrSpec.Bytes + '; sha256: ' + $FrSpec.Sha256,
        '  upstream members: fr.jar, fr.exe, fr.bat, fr.readme.txt, fr.version.txt, fr.vmparams (flattened)',
        '  fr.jar Premain-Class: com.genir.renderer.agent.Agent',
        '',
        'FR Resource Cache ' + $FrCacheSpec.Version + ' -> bundled/fr.zip -> fr-resource-cache-agent.jar',
        '  release: https://github.com/GaiusCassiusL/Starsector_FR-Resource-Cache/releases/download/v0.6.1/FR.Resource.Cache.-v0.6.1.zip',
        '  bytes: ' + $FrCacheSpec.Bytes + '; sha256: ' + $FrCacheSpec.Sha256,
        '  jar Premain-Class: dev.frresourcecache.FrResourceCacheAgent; Implementation-Version: 0.6.1',
        '  license: Unlicense (LICENSES/FRRC-UNLICENSE.txt); README: LICENSES/FRRC-README.md',
        '',
        'Hypernova Infinite Engine ' + $HypernovaSpec.Version + ' -> bundled/hypernova.zip',
        '  release: https://github.com/f25h-233/Hypernova-Infinite-Engine/releases/download/v1.9.11/hypernova-1.9.11.zip',
        '  bytes: ' + $HypernovaSpec.Bytes + '; sha256: ' + $HypernovaSpec.Sha256,
        '  repacked from upstream hypernova_infinite_engine/ to archive root; mod_info version 1.9.11',
        '  license: Apache-2.0 (LICENSES/Hypernova-LICENSE.txt); NOTICE and install README in LICENSES/',
        '',
        'Notes',
        '- bundled/fr.zip also carries fr.noterminal.bat and FR_SS.ico from the previous bundled preset for compatibility;',
        '  these two files are not present in the FR v1.0.10 release archive.',
        '- VramOptimizer 1.0.51 and Azul Zulu OpenJDK 25 25.0.5.1 are packaged from local inputs as before',
        '  (see Zulu25-SOURCE-NOTE.txt for JDK provenance).',
        '- Compatibility of FR Resource Cache 0.6.1 with FR 1.0.10 + JDK 25 is not yet verified by in-game G0 testing.'
    ) -join "`n"
    [System.IO.File]::WriteAllText((Join-Path $licenses 'BUNDLED-SOURCES.txt'), $sources + "`n", (New-Object System.Text.UTF8Encoding($false)))

    $manifestLines = @(
        '{',
        '  "format": 1,',
        '  "source": "Galaxy Kernel bundled preset (pinned upstream releases + local game components)",',
        '  "components": {',
        '    "fr": { "archive": "fr.zip", "version": "v1.0.10" },',
        '    "frResourceCache": { "archive": "fr.zip", "version": "0.6.1" },',
        '    "hypernova": { "archive": "hypernova.zip", "version": "1.9.11" },',
        '    "vramoptimizer": { "archive": "vramoptimizer.zip", "version": "1.0.51" },',
        '    "jdk25": { "archive": "jdk25.zip", "version": "25.0.5.1" }',
        '  }',
        '}'
    ) -join "`n"
    [System.IO.File]::WriteAllText((Join-Path $bundled 'manifest.json'), $manifestLines + "`n", (New-Object System.Text.UTF8Encoding($false)))
    $notice = @(
        'Galaxy Kernel bundled component preset',
        '',
        'This folder contains pinned upstream release copies and local game components for offline/first install:',
        '- FR / Fast Rendering v1.0.10 (Halke1986/starsector-render; Unlicense)',
        '- FR Resource Cache v0.6.1 (GaiusCassiusL/Starsector_FR-Resource-Cache; Unlicense)',
        '- Hypernova Infinite Engine v1.9.11 (f25h-233/Hypernova-Infinite-Engine; Apache-2.0)',
        '- VramOptimizer v1.0.51 (DeCEll-1/VramOptimizer; MIT)',
        '- Azul Zulu OpenJDK 25 (25.0.5.1 CA; GPLv2 with Classpath Exception; see legal/ inside jdk25.zip)',
        '',
        'The launcher installs these bundled copies when a component is missing, including the bundled JDK 25 archive, then checks the official GitHub latest release and updates if newer/available.',
        'Third-party components remain subject to their own licenses; see LICENSES/ and LICENSES/BUNDLED-SOURCES.txt.',
        'FR Resource Cache is an unofficial third-party add-on to Fast Rendering and is not affiliated with or endorsed by Fast Rendering''s author, Fractal Softworks, or the Starsector developers.',
        'FR v1.0.10 fr.zip retains fr.noterminal.bat and FR_SS.ico from the previous bundled preset for compatibility; the upstream v1.0.10 release archive does not include these two files.'
    ) -join "`r`n"
    [System.IO.File]::WriteAllText((Join-Path $bundled 'NOTICE.txt'), $notice + "`r`n", (New-Object System.Text.UTF8Encoding($false)))
    Get-ChildItem -LiteralPath $bundled -File | ForEach-Object { $_.Name + ' ' + $_.Length }
} finally {
    if (Test-Path -LiteralPath $stage) { Remove-Item -LiteralPath $stage -Recurse -Force -ErrorAction SilentlyContinue }
}
