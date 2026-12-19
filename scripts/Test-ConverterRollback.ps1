param(
    [Parameter(Mandatory = $true)][string]$SourceJar,
    [Parameter(Mandatory = $true)][string]$Java,
    [Parameter(Mandatory = $true)][string]$ConverterJar
)
$ErrorActionPreference = 'Stop'

function Invoke-Converter([string[]]$Arguments) {
    $output = & $Java -jar $ConverterJar @Arguments 2>&1
    $code = $LASTEXITCODE
    return [pscustomobject]@{ Code = $code; Output = ($output -join [Environment]::NewLine) }
}

function Read-State([string]$path) {
    $values = @{}
    foreach ($line in Get-Content -LiteralPath $path) {
        $index = $line.IndexOf('=')
        if ($index -gt 0) { $values[$line.Substring(0, $index)] = $line.Substring($index + 1) }
    }
    return $values
}

$temp = Join-Path $env:TEMP ('galaxy-kernel-rollback-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $temp | Out-Null
try {
    $sourceHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $SourceJar).Hash
    $a = Join-Path $temp 'a.jar'
    Copy-Item -LiteralPath $SourceJar -Destination $a
    $check = Invoke-Converter @('check', '--jar', $a)
    if ($check.Code -ne 0) { throw ('check failed: ' + $check.Output) }
    $patch = Invoke-Converter @('patch', '--jar', $a)
    if ($patch.Code -ne 0) { throw ('patch failed: ' + $patch.Output) }
    $backup = $a + '.galaxy-kernel.bak'
    $state = $a + '.galaxy-kernel.state'
    if (-not (Test-Path -LiteralPath $backup) -or -not (Test-Path -LiteralPath $state)) { throw 'backup/state missing after patch' }
    $metadata = Read-State $state
    if ($metadata['originalSha256'] -ne $sourceHash) { throw 'state original hash mismatch' }
    if ($metadata['patchedSha256'] -ne (Get-FileHash -Algorithm SHA256 -LiteralPath $a).Hash) { throw 'state patched hash mismatch' }
    if ((Get-FileHash -Algorithm SHA256 -LiteralPath $backup).Hash -ne $sourceHash) { throw 'backup hash mismatch' }
    $restore = Invoke-Converter @('restore', '--jar', $a)
    if ($restore.Code -ne 0) { throw ('restore failed: ' + $restore.Output) }
    if ((Get-FileHash -Algorithm SHA256 -LiteralPath $a).Hash -ne $sourceHash) { throw 'restore hash mismatch' }
    if ((Test-Path -LiteralPath $backup) -or (Test-Path -LiteralPath $state)) { throw 'backup/state not removed after restore' }
    $b = Join-Path $temp 'b.jar'
    Copy-Item -LiteralPath $SourceJar -Destination $b
    $patchB = Invoke-Converter @('patch', '--jar', $b)
    if ($patchB.Code -ne 0) { throw ('patch B failed: ' + $patchB.Output) }
    Add-Content -LiteralPath $b -Value 'tamper'
    $refused = Invoke-Converter @('restore', '--jar', $b)
    if ($refused.Code -eq 0) { throw 'restore should refuse changed current jar' }
    $forced = Invoke-Converter @('restore', '--jar', $b, '--force')
    if ($forced.Code -ne 0) { throw ('force restore failed: ' + $forced.Output) }
    if ((Get-FileHash -Algorithm SHA256 -LiteralPath $b).Hash -ne $sourceHash) { throw 'force restore hash mismatch' }
    $c = Join-Path $temp 'c.jar'
    Copy-Item -LiteralPath $SourceJar -Destination $c
    $patchC = Invoke-Converter @('patch', '--jar', $c)
    if ($patchC.Code -ne 0) { throw ('patch C failed: ' + $patchC.Output) }
    Add-Content -LiteralPath ($c + '.galaxy-kernel.bak') -Value 'tamper'
    $corrupt = Invoke-Converter @('restore', '--jar', $c)
    if ($corrupt.Code -eq 0) { throw 'restore should refuse corrupted backup' }
    if (-not (Test-Path -LiteralPath ($c + '.galaxy-kernel.bak')) -or -not (Test-Path -LiteralPath ($c + '.galaxy-kernel.state'))) { throw 'corrupt backup test lost state' }
    Write-Output 'CONVERTER_ROLLBACK_OK'
    Write-Output 'ROLLBACK_CASES=4'
} finally {
    Remove-Item -LiteralPath $temp -Recurse -Force -ErrorAction SilentlyContinue
}
