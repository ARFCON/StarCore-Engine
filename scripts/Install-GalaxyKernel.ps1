param(
    [string]$GameRoot = '',
    [switch]$SkipJarPatch,
    [switch]$NoEnable,
    [switch]$DryRun,
    [switch]$Legacy
)
if (-not $Legacy) {
    $envScript = Join-Path $PSScriptRoot 'Configure-GalaxyEnv.ps1'
    if (Test-Path -LiteralPath $envScript) {
        $envArgs = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', $envScript, '-Mode', 'Auto', '-PackageRoot', (Split-Path -Parent $PSScriptRoot))
        if ($GameRoot) { $envArgs += @('-GameRoot', $GameRoot) }
        if ($SkipJarPatch) { $envArgs += '-SkipJarPatch' }
        if ($NoEnable) { $envArgs += '-NoEnable' }
        if ($DryRun) { $envArgs += '-DryRun' }
        & 'powershell.exe' @envArgs
        $envCode = $LASTEXITCODE
        Write-Output ('GK|LEGACY_FORWARDED env=Configure-GalaxyEnv.ps1 mode=Auto exit=' + $envCode)
        if ($DryRun -and ($envCode -eq 0 -or $envCode -eq 2 -or $envCode -eq 3)) { Write-Output 'GK|INSTALL_DONE'; exit 0 }
        exit $envCode
    }
    Write-Output 'GK|LEGACY_FALLBACK Configure-GalaxyEnv.ps1 not found; using legacy installer body'
}
$ErrorActionPreference = 'Stop'
$NL = [string][char]10
$CRLF = [string][char]13 + [string][char]10
$script:TxnActive = $false
$script:Txn = $null

function Write-Info([string]$text) { Write-Output ('GK|' + $text) }
function Write-Utf8([string]$path, [string]$text) { [System.IO.File]::WriteAllText($path, $text, (New-Object System.Text.UTF8Encoding($false))) }

function Remove-TempDirectoryRobust([string]$path) {
    if (-not $path) { return }
    if (-not (Test-Path -LiteralPath $path)) { return }
    try {
        $rootItem = Get-Item -LiteralPath $path -Force -ErrorAction SilentlyContinue
        if ($rootItem -and (($rootItem.Attributes -band [System.IO.FileAttributes]::ReadOnly) -ne 0)) {
            $rootItem.Attributes = [System.IO.FileAttributes]([int]$rootItem.Attributes -band (-bnot [int][System.IO.FileAttributes]::ReadOnly))
        }
        foreach ($item in @(Get-ChildItem -LiteralPath $path -Recurse -Force -ErrorAction SilentlyContinue)) {
            try { if (($item.Attributes -band [System.IO.FileAttributes]::ReadOnly) -ne 0) { $item.Attributes = [System.IO.FileAttributes]([int]$item.Attributes -band (-bnot [int][System.IO.FileAttributes]::ReadOnly)) } } catch { }
        }
    } catch { }
    for ($attempt = 0; $attempt -lt 5; $attempt++) {
        try { Remove-Item -LiteralPath $path -Recurse -Force -ErrorAction Stop; return }
        catch { Start-Sleep -Milliseconds (200 * ($attempt + 1)) }
    }
    Write-Info ('WARN_TEMP_CLEANUP_FAILED ' + $path)
}

function Get-JavaMajorVersion([string]$javaExe) {
    if (-not $javaExe -or -not (Test-Path -LiteralPath $javaExe)) { return 0 }
    $outFile = Join-Path $env:TEMP ('gk-java-ver-' + $PID + '-' + [Guid]::NewGuid().ToString('N').Substring(0, 6) + '.txt')
    $errFile = $outFile + '.err'
    try {
        $process = Start-Process -FilePath $javaExe -ArgumentList '-version' -NoNewWindow -PassThru -RedirectStandardOutput $outFile -RedirectStandardError $errFile -ErrorAction Stop
        if (-not $process.WaitForExit(5000)) { try { $process.Kill() } catch { }; return -1 }
        $text = ''
        foreach ($file in @($outFile, $errFile)) { if (Test-Path -LiteralPath $file) { try { $text += [System.IO.File]::ReadAllText($file) } catch { } } }
        if ($text -match 'version "1\.(\d+)') { return [int]$Matches[1] }
        if ($text -match 'version "(\d+)') { return [int]$Matches[1] }
        return 0
    } catch { return 0 }
    finally { foreach ($file in @($outFile, $errFile)) { try { Remove-Item -LiteralPath $file -Force -ErrorAction SilentlyContinue } catch { } } }
}

function Find-ExternalJava([string]$gameRoot) {
    $candidates = @()
    $candidates += (Join-Path $gameRoot 'jre\bin\java.exe')
    $candidates += (Join-Path $gameRoot 'starsector-core\jre\bin\java.exe')
    if ($env:JAVA_HOME) { $candidates += (Join-Path $env:JAVA_HOME 'bin\java.exe') }
    $pathJava = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($pathJava) { $candidates += $pathJava.Source }
    foreach ($candidate in $candidates) { if ($candidate -and (Test-Path -LiteralPath $candidate)) { return $candidate } }
    return $null
}

function Get-FileSha256([string]$path) { return (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash }

function Read-Props([string]$path) {
    $map = @{}
    if (-not (Test-Path -LiteralPath $path)) { return $map }
    foreach ($line in [System.IO.File]::ReadAllLines($path)) {
        $trim = $line.Trim()
        if (-not $trim -or $trim.StartsWith('#') -or $trim.StartsWith('!')) { continue }
        $idx = $trim.IndexOf('=')
        if ($idx -lt 1) { continue }
        $map[$trim.Substring(0, $idx).Trim()] = $trim.Substring($idx + 1).Trim()
    }
    return $map
}

function Merge-PropertiesText([string]$defaultText, [hashtable]$userValues) {
    $lines = [regex]::Split($defaultText, '\r?\n')
    $seen = @{}
    $out = New-Object System.Collections.ArrayList
    foreach ($line in $lines) {
        $trim = $line.Trim()
        if ($trim -and -not $trim.StartsWith('#') -and -not $trim.StartsWith('!')) {
            $idx = $line.IndexOf('=')
            if ($idx -ge 1) {
                $key = $line.Substring(0, $idx).Trim()
                $seen[$key] = $true
                if ($userValues.ContainsKey($key)) { [void]$out.Add($key + '=' + [string]$userValues[$key]); continue }
            }
        }
        [void]$out.Add($line)
    }
    foreach ($key in ($userValues.Keys | Sort-Object)) { if (-not $seen.ContainsKey($key)) { [void]$out.Add([string]$key + '=' + [string]$userValues[$key]) } }
    return ((($out -join $NL).TrimEnd([char]13, [char]10)) + $NL)
}

function Get-BlockReason([string]$path) {
    if (-not (Test-Path -LiteralPath $path)) { return '' }
    try {
        $attr = [System.IO.File]::GetAttributes($path)
        if (($attr -band [System.IO.FileAttributes]::ReadOnly) -ne 0) { return 'readonly' }
        $stream = [System.IO.File]::Open($path, [System.IO.FileMode]::Open, [System.IO.FileAccess]::ReadWrite, [System.IO.FileShare]::None)
        $stream.Close()
    } catch { return 'locked' }
    return ''
}

function Assert-WritableFile([string]$path, [string]$label) {
    $reason = Get-BlockReason $path
    if ($reason -eq 'readonly') { throw ('file is read-only: ' + $path + '；' + $label + '，请取消只读属性后重试。') }
    if ($reason -eq 'locked') { throw ('file is in use: ' + $path + ' (close Starsector before install)；' + $label + '，请关闭 Starsector/启动器/占用程序后重试。') }
}

function Assert-FileUnlocked([string]$path) {
    if (-not (Test-Path -LiteralPath $path)) { return }
    $reason = Get-BlockReason $path
    if ($reason -eq 'locked') { throw ('file is in use: ' + $path + ' (close Starsector before install)；文件被占用，请关闭 Starsector/启动器/占用程序后重试。') }
}

function Backup-BeforeWrite([string]$path) {
    if (-not $script:TxnActive) { return }
    if ($script:Txn.Backups.ContainsKey($path)) { return }
    $backup = $path + '.bak-galaxykernel-' + $stamp
    Copy-Item -LiteralPath $path -Destination $backup -Force -ErrorAction Stop
    $script:Txn.Backups[$path] = $backup
    [void]$script:Txn.BackupList.Add($backup)
}

function Save-TxnSnapshot([string]$path) {
    if (-not $script:TxnActive) { return }
    if ($script:Txn.Snapshots.ContainsKey($path)) { return }
    if (Test-Path -LiteralPath $path) {
        $snap = Join-Path $script:Txn.Dir ('snap-' + $script:Txn.Snapshots.Count)
        Copy-Item -LiteralPath $path -Destination $snap -Force -ErrorAction Stop
        $script:Txn.Snapshots[$path] = @{ Existed = $true; Backup = $snap }
    } else {
        $script:Txn.Snapshots[$path] = @{ Existed = $false; Backup = '' }
    }
}

function Save-TxnNewFile([string]$path) {
    if ($script:TxnActive -and -not $script:Txn.NewFiles.Contains($path)) { [void]$script:Txn.NewFiles.Add($path) }
}

function Restore-InstallTransaction {
    if ($null -eq $script:Txn) { return }
    $errors = 0; $restored = 0
    foreach ($path in @($script:Txn.Snapshots.Keys)) {
        $s = $script:Txn.Snapshots[$path]
        try {
            if ($s.Existed) {
                if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path -Force -ErrorAction SilentlyContinue }
                if (Test-Path -LiteralPath $s.Backup) { Copy-Item -LiteralPath $s.Backup -Destination $path -Force -ErrorAction Stop; $restored++ } else { $errors++ }
            } elseif (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path -Force -ErrorAction Stop }
        } catch { $errors++; Write-Info ('ROLLBACK_WARN snapshot ' + $path) }
    }
    foreach ($path in @($script:Txn.Backups.Keys)) {
        $bak = $script:Txn.Backups[$path]
        try {
            if (Test-Path -LiteralPath $bak) { Copy-Item -LiteralPath $bak -Destination $path -Force -ErrorAction Stop; $restored++ } else { $errors++ }
        } catch { $errors++; Write-Info ('ROLLBACK_WARN backup ' + $path) }
    }
    foreach ($path in @($script:Txn.NewFiles)) { if (Test-Path -LiteralPath $path) { try { Remove-Item -LiteralPath $path -Force -ErrorAction SilentlyContinue } catch { $errors++ } } }
    foreach ($bak in @($script:Txn.BackupList)) { if (Test-Path -LiteralPath $bak) { try { Remove-Item -LiteralPath $bak -Force -ErrorAction SilentlyContinue } catch { } } }
    if ($script:Txn.OldModMoved -and (Test-Path -LiteralPath $script:Txn.OldModBackup)) {
        try {
            if (Test-Path -LiteralPath $modTarget) { Remove-Item -LiteralPath $modTarget -Recurse -Force -ErrorAction Stop }
            Move-Item -LiteralPath $script:Txn.OldModBackup -Destination $modTarget -ErrorAction Stop
            $restored++
        } catch { $errors++; Write-Info ('ROLLBACK_WARN oldmod ' + $_.Exception.Message) }
    } elseif (-not $script:Txn.OldModExisted -and (Test-Path -LiteralPath $modTarget)) {
        try { Remove-Item -LiteralPath $modTarget -Recurse -Force -ErrorAction SilentlyContinue } catch { $errors++ }
    }
    if ($script:Txn.JdkInstalled -and (Test-Path -LiteralPath $jdkTarget)) { try { Remove-TempDirectoryRobust $jdkTarget } catch { $errors++ } }
    if ($script:Txn.OldJdkBackup -and (Test-Path -LiteralPath $script:Txn.OldJdkBackup)) {
        try {
            if (Test-Path -LiteralPath $jdkTarget) { Remove-TempDirectoryRobust $jdkTarget }
            Move-Item -LiteralPath $script:Txn.OldJdkBackup -Destination $jdkTarget -ErrorAction Stop
            $restored++
        } catch { $errors++; Write-Info ('ROLLBACK_WARN oldjdk ' + $_.Exception.Message) }
    }
    if ($script:Txn.Dir -and (Test-Path -LiteralPath $script:Txn.Dir)) { Remove-TempDirectoryRobust $script:Txn.Dir }
    $tempRoot = Join-Path $GameRoot '.galaxy-kernel-tmp'
    if (Test-Path -LiteralPath $tempRoot) { try { if (@(Get-ChildItem -LiteralPath $tempRoot -Force -ErrorAction SilentlyContinue).Count -eq 0) { Remove-Item -LiteralPath $tempRoot -Force -ErrorAction SilentlyContinue } } catch { } }
    if ($errors -eq 0) { Write-Info ('ROLLBACK_OK restored=' + $restored) } else { Write-Info ('ROLLBACK_PARTIAL restored=' + $restored + ' errors=' + $errors) }
}

function Remove-OldJdkBackups([string]$keepBackup) {
    $all = @(Get-ChildItem -LiteralPath $GameRoot -Directory -Filter 'jdk-25.bak-galaxykernel-*' -ErrorAction SilentlyContinue | Sort-Object Name -Descending)
    $removed = 0
    foreach ($d in $all) {
        if ($keepBackup -and ($d.FullName -ieq $keepBackup)) { continue }
        Remove-TempDirectoryRobust $d.FullName
        $removed++
    }
    Write-Info ('PRUNED_JDK_BACKUPS count=' + $removed + ' kept=' + $(if ($keepBackup) { Split-Path -Leaf $keepBackup } else { 'none' }))
}

function Complete-InstallTransaction {
    if ($script:Txn.Dir -and (Test-Path -LiteralPath $script:Txn.Dir)) { Remove-TempDirectoryRobust $script:Txn.Dir }
    $tempRoot = Join-Path $GameRoot '.galaxy-kernel-tmp'
    if (Test-Path -LiteralPath $tempRoot) { try { if (@(Get-ChildItem -LiteralPath $tempRoot -Force -ErrorAction SilentlyContinue).Count -eq 0) { Remove-Item -LiteralPath $tempRoot -Force -ErrorAction SilentlyContinue } } catch { } }
    if ($script:Txn.OldJdkBackup) { Remove-OldJdkBackups $script:Txn.OldJdkBackup }
    $script:TxnActive = $false
    Write-Info 'TXN_COMMIT'
}

function Get-MikoArgFiles {
    $found = @()
    foreach ($name in @('Miko_Simple.txt', 'Miko_Lite.txt')) { $file = Join-Path $GameRoot $name; if (Test-Path -LiteralPath $file) { $found += $file } }
    Get-ChildItem -LiteralPath $GameRoot -File -Filter 'Miko_*.txt' | ForEach-Object {
        if ($found -notcontains $_.FullName) {
            try { if ([System.IO.File]::ReadAllText($_.FullName) -match 'StarfarerLauncher') { $found += $_.FullName } } catch { }
        }
    }
    return @($found | Select-Object -Unique)
}

function Remove-LegacyVerifyFlags([string]$text) {
    if ($null -eq $text) { return '' }
    $text = [regex]::Replace($text, '(?<!\S)-noverify(?!\S)', '')
    $text = [regex]::Replace($text, '(?<!\S)-Xincgc(?!\S)', '')
    $text = [regex]::Replace($text, '(?<!\S)-Xverify:none(?!\S)', '')
    $text = [regex]::Replace($text, '(?<!\S)-XX:ShenandoahGCMode(?:=\S+)?(?!\S)', '')
    $text = [regex]::Replace($text, '(?<!\S)-XX:MaxPermSize=\S+(?!\S)', '')
    $text = [regex]::Replace($text, '(?<!\S)-XX:[+-](?:UseXMMForArrayCopy|UseXMMForArrayCopyStub|UseVectorStubs|AlwaysCompileLoopMethods|UseCompressedClassPointers|ParallelRefProcEnabled|AlwaysAtomicAccesses|UseConcMarkSweepGC|UseParNewGC)(?!\S)', '')
    return $text.Trim()
}

function Get-MikoLinesFromVmparams([string]$vmparams) {
    $out = @('# Galaxy Kernel generated Miko fallback')
    foreach ($line in [System.IO.File]::ReadAllLines($vmparams)) {
        $trim = $line.Trim()
        if (-not $trim) { continue }
        if ($trim -match '^(?:"?[^"\s]*[\\/])?java(?:\.exe)?"?\s+(.+)$') {
            $argsText = Remove-LegacyVerifyFlags $Matches[1]
            if ($argsText) { $out += $argsText }
        } else {
            $clean = Remove-LegacyVerifyFlags $trim
            if ($clean) { $out += $clean }
        }
    }
    return $out
}

function Test-HasInsertionPoint([string[]]$lines) {
    foreach ($l in $lines) {
        if ($l -match '^\s*-javaagent' -or $l -match '^\s*(-classpath|-cp|--class-path)\b' -or $l -match 'com\.fs\.starfarer\.StarfarerLauncher') { return $true }
    }
    return $false
}

function Get-AgentLinePlan([string]$path) {
    $lines = @([System.IO.File]::ReadAllLines($path))
    $leaf = Split-Path -Leaf $path
    if ($leaf -eq 'vmparams' -or $leaf -eq 'fr.vmparams') {
        $changed = @($lines | Where-Object { $_ -match 'galaxy-kernel-agent\.jar|combat-turbo-agent\.jar' }).Count -gt 0
        return @{ Kind = 'clean'; Needed = $changed; Target = -1 }
    }
    $newCount = @($lines | Where-Object { $_ -match 'galaxy-kernel-agent\.jar' }).Count
    $oldCount = @($lines | Where-Object { $_ -match 'combat-turbo-agent\.jar' }).Count
    if ($newCount -eq 1 -and $oldCount -eq 0) { return @{ Kind = 'agent'; Needed = $false; Target = -1 } }
    $filtered = @($lines | Where-Object { $_ -notmatch '(combat-turbo-agent|galaxy-kernel-agent)\.jar' })
    $target = -1
    for ($i = 0; $i -lt $filtered.Count; $i++) { if ($filtered[$i] -match '^\s*-javaagent') { $target = $i; break } }
    if ($target -lt 0) { for ($i = 0; $i -lt $filtered.Count; $i++) { if ($filtered[$i] -match '^\s*(-classpath|-cp|--class-path)\b') { $target = $i; break } } }
    if ($target -lt 0) { for ($i = 0; $i -lt $filtered.Count; $i++) { if ($filtered[$i] -match 'com\.fs\.starfarer\.StarfarerLauncher') { $target = $i; break } } }
    return @{ Kind = 'agent'; Needed = $true; Target = $target; Lines = $filtered }
}

function Start-StagedReplace([string]$staged, [string]$dest) {
    $timeoutSec = 300
    if ($env:GK_LAUNCHER_UPDATE_TIMEOUT_SEC -match '^\d+$' -and [int]$env:GK_LAUNCHER_UPDATE_TIMEOUT_SEC -gt 0) { $timeoutSec = [int]$env:GK_LAUNCHER_UPDATE_TIMEOUT_SEC }
    $pollMs = 500
    if ($env:GK_LAUNCHER_UPDATE_POLL_MS -match '^\d+$' -and [int]$env:GK_LAUNCHER_UPDATE_POLL_MS -gt 0) { $pollMs = [int]$env:GK_LAUNCHER_UPDATE_POLL_MS }
    $attempts = [int][Math]::Ceiling(($timeoutSec * 1000.0) / $pollMs)
    $safeSrc = $staged.Replace("'", "''")
    $safeDst = $dest.Replace("'", "''")
    $safeLog = (Join-Path $GameRoot 'galaxy-kernel-launcher-update.log').Replace("'", "''")
    $helperLines = @(
        '$ErrorActionPreference = "SilentlyContinue"',
        ('$src = ''' + $safeSrc + ''''),
        ('$dst = ''' + $safeDst + ''''),
        ('$log = ''' + $safeLog + ''''),
        ('for ($i = 0; $i -lt ' + $attempts + '; $i++) {'),
        ('    try { Move-Item -LiteralPath $src -Destination $dst -Force -ErrorAction Stop; Add-Content -LiteralPath $log -Value ((Get-Date -Format o) + '' applied '' + $dst); break } catch { Start-Sleep -Milliseconds ' + $pollMs + ' }'),
        '}',
        ('if (Test-Path -LiteralPath $src) { Add-Content -LiteralPath $log -Value ((Get-Date -Format o) + '' timed out waiting for '' + $dst + '' after ' + $timeoutSec + 's''); }')
    )
    $encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes(($helperLines -join $CRLF)))
    try {
        Start-Process -FilePath $converterHost -ArgumentList @('-NoProfile', '-EncodedCommand', $encoded) -WindowStyle Hidden | Out-Null
        Write-Info ('STAGED_REPLACE_QUEUED ' + (Split-Path -Leaf $dest) + ' timeoutSec=' + $timeoutSec)
    } catch {
        Write-Info ('STAGED_REPLACE_QUEUE_FAILED ' + (Split-Path -Leaf $dest) + ' ' + $_.Exception.Message)
    }
}

function New-MikoPrerequisite {
    $mikoSimple = Join-Path $GameRoot 'Miko_Simple.txt'
    if (-not (Test-Path -LiteralPath $mikoSimple)) {
        $vmparams = Join-Path $GameRoot 'vmparams'
        if (-not (Test-Path -LiteralPath $vmparams)) { throw 'cannot create Miko_Simple.txt: vmparams not found；无法生成 Miko_Simple.txt（缺少 vmparams），请先运行一次 Starsector 或修复安装。' }
        $out = @(Get-MikoLinesFromVmparams $vmparams)
        if ($out.Count -le 1 -or -not (Test-HasInsertionPoint $out)) { throw 'cannot create Miko_Simple.txt: vmparams has no usable JVM arguments；无法生成 Miko_Simple.txt（vmparams 为空或没有可用启动参数），请检查/修复游戏启动参数。' }
        Save-TxnNewFile $mikoSimple
        Write-Utf8 $mikoSimple (($out -join [Environment]::NewLine) + [Environment]::NewLine)
        Write-Info 'CREATED_MIKO_ARGFILE Miko_Simple.txt from vmparams'
    }
    $mikoBat = Join-Path $GameRoot 'Miko_Rouge.bat'
    if (-not (Test-Path -LiteralPath $mikoBat)) {
        $bat = @(
            '@ECHO OFF',
            '@TITLE Galaxy Kernel Launcher',
            'CD /D %~dp0',
            'IF EXIST "%~dp0GalaxyKernelLauncher.exe" (',
            '    "%~dp0GalaxyKernelLauncher.exe" --game-root "%~dp0."',
            '    IF ERRORLEVEL 1 pause',
            '    EXIT /B',
            ')',
            'CD starsector-core',
            '"..\jdk-25\bin\java.exe" @..\Miko_Simple.txt',
            'if errorlevel 1 pause'
        ) -join $CRLF
        Save-TxnNewFile $mikoBat
        Write-Utf8 $mikoBat ($bat + $CRLF)
        Write-Info 'CREATED_MIKO_LAUNCHER Miko_Rouge.bat'
    }
}

function Remove-GalaxyAgentLines([string]$path) {
    $lines = @([System.IO.File]::ReadAllLines($path))
    $kept = @($lines | Where-Object { $_ -notmatch 'galaxy-kernel-agent\.jar|combat-turbo-agent\.jar' })
    if ($kept.Count -eq $lines.Count) { return }
    if ($DryRun) { Write-Info ('WOULD_CLEAN_OFFICIAL_ARGS ' + (Split-Path -Leaf $path)); return }
    Backup-BeforeWrite $path
    Write-Utf8 $path (($kept -join [Environment]::NewLine) + [Environment]::NewLine)
    Write-Info ('CLEANED_OFFICIAL_ARGS ' + (Split-Path -Leaf $path) + ' backup=' + (Split-Path -Leaf ($path + '.bak-galaxykernel-' + $stamp)))
}

function Add-AgentLine([string]$path) {
    $plan = Get-AgentLinePlan $path
    if (-not $plan.Needed) { Write-Info ('AGENT_ALREADY ' + (Split-Path -Leaf $path)); return }
    if ($plan.Target -lt 0) { throw ('cannot find JVM argument insertion point: ' + $path) }
    if ($DryRun) { Write-Info ('WOULD_PATCH ' + (Split-Path -Leaf $path) + ' at ' + ($plan.Target + 1)); return }
    Backup-BeforeWrite $path
    $newLines = @()
    for ($i = 0; $i -lt $plan.Target; $i++) { $newLines += $plan.Lines[$i] }
    $newLines += $agentLine
    for ($i = $plan.Target; $i -lt $plan.Lines.Count; $i++) { $newLines += $plan.Lines[$i] }
    Write-Utf8 $path (($newLines -join [Environment]::NewLine) + [Environment]::NewLine)
    Write-Info ('PATCHED_AGENT ' + (Split-Path -Leaf $path) + ' backup=' + (Split-Path -Leaf ($path + '.bak-galaxykernel-' + $stamp)))
}

$converterHost = $null
try { $converterHost = (Get-Process -Id $PID -ErrorAction Stop).Path } catch { }
if (-not $converterHost -or -not (Test-Path -LiteralPath $converterHost)) { $converterHost = 'powershell.exe' }
$packageRoot = Split-Path -Parent $PSScriptRoot
$modSource = Join-Path $packageRoot 'mod\galaxy-kernel'
if (-not (Test-Path -LiteralPath $modSource)) { throw "mod source not found: $modSource；安装包缺少 mod\galaxy-kernel，请使用完整发布包。" }
if (-not $GameRoot) {
    $sibling = Join-Path (Split-Path -Parent $packageRoot) 'Starsector'
    if (Test-Path -LiteralPath (Join-Path $sibling 'starsector-core\starfarer_obf.jar')) { $GameRoot = $sibling }
}
if (-not $GameRoot) { throw 'Game root not found; pass -GameRoot <Starsector directory>；未找到游戏根目录，请传入 -GameRoot <Starsector 目录> 后重试。' }
$core = Join-Path $GameRoot 'starsector-core'
$jarPath = Join-Path $core 'starfarer_obf.jar'
if (-not (Test-Path -LiteralPath $jarPath)) { throw "not a Starsector root: $GameRoot；不是有效的 Starsector 游戏根（缺少 starsector-core\starfarer_obf.jar）。" }
$converterScript = Join-Path $packageRoot 'scripts\Convert-GalaxyKernel.ps1'
if (-not (Test-Path -LiteralPath $converterScript)) { throw "converter script not found: $converterScript；安装包缺少转换脚本，请使用完整发布包。" }
$converterJarFound = $false
foreach ($cj in @((Join-Path $packageRoot 'scripts\galaxy-converter.jar'), (Join-Path $packageRoot 'dist\galaxy-converter.jar'), (Join-Path $packageRoot 'lib\galaxy-converter.jar'))) { if (Test-Path -LiteralPath $cj) { $converterJarFound = $true; break } }
if (-not $converterJarFound) { throw 'galaxy-converter.jar not found in package (scripts/dist/lib)；安装包缺少 galaxy-converter.jar，请使用完整发布包。' }

$jdkTarget = Join-Path $GameRoot 'jdk-25'
$gameJava = Join-Path $jdkTarget 'bin\java.exe'
$bundledJdk = Join-Path $packageRoot 'bundled\jdk25.zip'
$gameJavaExists = Test-Path -LiteralPath $gameJava
$gameJavaMajor = 0
if ($gameJavaExists) { $gameJavaMajor = Get-JavaMajorVersion $gameJava }
$oldGameJava = $gameJavaExists -and ($gameJavaMajor -gt 0) -and ($gameJavaMajor -lt 25)
$needBundled = (Test-Path -LiteralPath $bundledJdk) -and ((-not $gameJavaExists) -or $oldGameJava)
if ($oldGameJava -and (-not (Test-Path -LiteralPath $bundledJdk))) {
    throw ('检测到游戏根 jdk-25 为旧 Java ' + $gameJavaMajor + '（旧 Java 17/8 不兼容），且本包缺少 bundled\jdk25.zip；请在星核控制台执行“一键安装 / 修复”或使用完整包安装 JDK 25。旧 JDK 未被修改。')
}
$javaFound = $gameJavaExists -or $needBundled
if (-not $javaFound) {
    $externalJava = Find-ExternalJava $GameRoot
    if (-not $externalJava) { throw 'Java 25 not found; install/repair Java 25 first (bundled jdk25.zip not found)；未找到可用的 Java 25（游戏根 jdk-25 与 bundled\jdk25.zip 均缺失）。请在星核控制台执行“一键安装 / 修复”，或使用完整包后重试。' }
    $externalMajor = Get-JavaMajorVersion $externalJava
    if ($externalMajor -eq -1) { throw ('Java 版本探测超时（5 秒）: ' + $externalJava + '；可能被占用、挂起或不是有效 Java。请关闭占用程序，或安装/修复 JDK 25 后重试。') }
    if ($externalMajor -gt 0 -and $externalMajor -lt 18) { throw ('检测到旧 Java ' + $externalMajor + '（旧 Java 17/8 不兼容）: ' + $externalJava + '；请使用含 bundled\jdk25.zip 的完整包，或先在星核控制台安装/修复 JDK 25 后再安装。') }
    if ($externalMajor -gt 0 -and $externalMajor -lt 25) { Write-Info ('WARN_OLD_JAVA ' + $externalMajor + ' ; 检测到旧 Java ' + $externalMajor + '，仅用于安装转换；游戏启动需要 JDK 25（jdk-25），请使用完整包或运行一键安装/修复。') }
    else { Write-Info ('WARN_JDK25_MISSING ' + $externalJava + ' ; 游戏根缺少 jdk-25，本包无 bundled\jdk25.zip；安装可继续，但启动游戏前请安装/修复 JDK 25。') }
    $javaFound = $true
}
if (-not $javaFound) { throw 'Java 25 not found; install/repair Java 25 first (bundled jdk25.zip not found)；未找到可用的 Java 25。' }

$mods = Join-Path $GameRoot 'mods'
if (-not (Test-Path -LiteralPath $mods)) { throw "mods directory not found: $mods；未找到 mods 目录，请先运行一次 Starsector 或创建 mods 目录后重试。" }
$modTarget = Join-Path $mods 'galaxy-kernel'
$agentLine = '-javaagent:../mods/galaxy-kernel/agent/galaxy-kernel-agent.jar=../mods/galaxy-kernel/config/combat_turbo.properties'
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'

# ---------- Preflight (read-only) ----------
$launchFiles = @()
foreach ($name in @('vmparams', 'fr.vmparams', 'Miko_Simple.txt', 'Miko_Lite.txt')) { $p = Join-Path $GameRoot $name; if (Test-Path -LiteralPath $p) { $launchFiles += $p } }
Get-ChildItem -LiteralPath $GameRoot -File -Filter '*.txt' -ErrorAction SilentlyContinue | ForEach-Object {
    if ($launchFiles -notcontains $_.FullName) {
        try { $text = [System.IO.File]::ReadAllText($_.FullName); if ($text -match 'StarfarerLauncher' -and $text -match '(-classpath|-cp|--class-path)') { $launchFiles += $_.FullName } } catch { }
    }
}
$launchFiles = @($launchFiles | Select-Object -Unique)
$launchPlans = @{}
foreach ($launch in $launchFiles) { $launchPlans[$launch] = Get-AgentLinePlan $launch }
$preMiko = @(Get-MikoArgFiles)
$autoCreateMiko = $false
if ($preMiko.Count -eq 0) {
    $vmparams = Join-Path $GameRoot 'vmparams'
    if (-not (Test-Path -LiteralPath $vmparams)) { throw 'Miko launch parameters missing and vmparams not found; cannot create Miko_Simple.txt；未找到 Miko 启动参数且缺少 vmparams，无法自动生成 Miko_Simple.txt；请先运行一次 Starsector 或修复安装。' }
    $mikoLines = @(Get-MikoLinesFromVmparams $vmparams)
    if ($mikoLines.Count -le 1 -or -not (Test-HasInsertionPoint $mikoLines)) { throw 'cannot create Miko_Simple.txt: vmparams has no usable JVM arguments；无法生成 Miko_Simple.txt（vmparams 为空或没有可用启动参数），请检查/修复游戏启动参数。' }
    $autoCreateMiko = $true
}
$enabledPath = Join-Path $mods 'enabled_mods.json'
$needEnable = $false
if (-not $NoEnable) {
    if (-not (Test-Path -LiteralPath $enabledPath)) { throw "enabled_mods.json not found: $enabledPath; launch Starsector once to create it；未找到 enabled_mods.json，请先启动一次 Starsector 或使用 -NoEnable。" }
    $preJson = Get-Content -LiteralPath $enabledPath -Raw | ConvertFrom-Json
    if ($null -eq $preJson.enabledMods) { throw "enabled_mods.json has no enabledMods array: $enabledPath" }
    if (@($preJson.enabledMods) -notcontains 'galaxy_kernel') { $needEnable = $true; Assert-WritableFile $enabledPath '无法修改 enabled_mods.json' }
}
if (-not $SkipJarPatch) {
    $jarReason = Get-BlockReason $jarPath
    if ($jarReason -eq 'readonly') { throw ('file is read-only: ' + $jarPath + '；游戏 JAR 只读，请取消只读属性后重试。') }
    if ($jarReason -eq 'locked') { throw ('file is in use: ' + $jarPath + ' (close Starsector before install)；游戏 JAR 被占用，请关闭 Starsector 后重试。') }
    $statePathPre = Join-Path $core 'starfarer_obf.jar.galaxy-kernel.state'
    if (Test-Path -LiteralPath $statePathPre) {
        $stateInfoPre = Read-Props $statePathPre
        if (-not $stateInfoPre['backupFile']) { throw ('JAR state malformed: missing backupFile (' + $statePathPre + '); restore game files before install；JAR 状态文件损坏，请先在控制台执行“一键修复/恢复游戏文件”。') }
        $backupPre = Join-Path $core $stateInfoPre['backupFile']
        if (-not (Test-Path -LiteralPath $backupPre)) { throw "JAR backup missing: $backupPre; restore game files before install" }
        if ($stateInfoPre['originalSha256']) {
            $backupHashPre = Get-FileSha256 $backupPre
            if ($backupHashPre -ne $stateInfoPre['originalSha256']) { throw ('JAR backup hash mismatch: ' + $backupPre + '; restore game files before install；JAR 备份与状态哈希不符，请先在控制台执行“一键修复/恢复游戏文件”。') }
        }
        if ($stateInfoPre['patchedSha256']) {
            $liveHashPre = Get-FileSha256 $jarPath
            if ($liveHashPre -ne $stateInfoPre['patchedSha256']) { throw ('live JAR hash differs from converted state; restore game files before install；当前游戏 JAR 与转换状态不一致，请先在控制台执行“一键修复/恢复游戏文件”。') }
        }
        Assert-WritableFile $statePathPre 'JAR 状态文件不可写'
        Assert-WritableFile $backupPre 'JAR 备份文件不可写'
    }
}
if (Test-Path -LiteralPath $modTarget) {
    foreach ($f in @(Get-ChildItem -LiteralPath $modTarget -Recurse -File -ErrorAction SilentlyContinue)) {
        $r = Get-BlockReason $f.FullName
        if ($r -eq 'locked') { throw ('file is in use: ' + $f.FullName + ' (close Starsector before install)；旧版 mod 文件被占用，请关闭占用程序后重试。') }
    }
} elseif (-not (Test-Path -LiteralPath $mods)) { throw "mods directory not found: $mods" }
foreach ($launch in $launchFiles) {
    $plan = $launchPlans[$launch]
    if ($plan.Needed) {
        if ($plan.Target -lt 0) { throw ('cannot find JVM argument insertion point: ' + $launch) }
        Assert-WritableFile $launch '启动参数文件不可写'
    }
}
if ($autoCreateMiko) {
    $mikoSimplePre = Join-Path $GameRoot 'Miko_Simple.txt'
    if (Test-Path -LiteralPath $mikoSimplePre) { Assert-WritableFile $mikoSimplePre 'Miko_Simple.txt 不可写' }
}
if (-not $DryRun) {
    $probe = Join-Path $GameRoot ('.gk-preflight-' + $PID)
    try { [System.IO.File]::WriteAllText($probe, 'probe'); Remove-Item -LiteralPath $probe -Force -ErrorAction Stop }
    catch { throw ('game root not writable: ' + $GameRoot + '；游戏根目录不可写（权限不足或只读），请检查权限后重试。' + $_.Exception.Message) }
}
$launcherDist = Join-Path $packageRoot 'dist'
$launcherPlan = @()
foreach ($launcherName in @('GalaxyKernelLauncher.exe', 'GalaxyKernelLauncherSilent.exe', 'GalaxyKernelCore.exe')) {
    $launcherSource = Join-Path $launcherDist $launcherName
    if (-not (Test-Path -LiteralPath $launcherSource)) { continue }
    $launcherDest = Join-Path $GameRoot $launcherName
    $destExists = Test-Path -LiteralPath $launcherDest
    $sameLauncher = $false
    if ($destExists) { try { $sameLauncher = ((Get-FileSha256 $launcherSource) -eq (Get-FileSha256 $launcherDest)) } catch { } }
    if (-not $sameLauncher) {
        if ($destExists) {
            $destReason = Get-BlockReason $launcherDest
            if ($destReason -eq 'readonly') { throw ('file is read-only: ' + $launcherDest + '；启动器只读，请取消只读属性后重试。') }
        }
        $stagedProbe = $launcherDest + '.new'
        if (Test-Path -LiteralPath $stagedProbe) { Assert-WritableFile $stagedProbe '无法写入暂存启动器 .new' }
    }
    $launcherPlan += @{ Name = $launcherName; Src = $launcherSource; Dest = $launcherDest; Same = $sameLauncher; Exists = $destExists }
}
Write-Info ('GAME_ROOT ' + (Resolve-Path -LiteralPath $GameRoot).Path)

if ($DryRun) {
    if ($needBundled) {
        if (-not (Test-Path -LiteralPath $bundledJdk)) { throw ('JDK 25 内置包缺失: ' + $bundledJdk + '；请重新解压完整发布包或联网重试安装。') }
        Write-Info ('WOULD_INSTALL_BUNDLED_JDK jdk-25 from ' + $bundledJdk)
    }
    Write-Info ('WOULD_COPY_MOD ' + $modSource + ' -> ' + $modTarget)
    foreach ($launch in $launchFiles) {
        $leaf = Split-Path -Leaf $launch
        if ($leaf -eq 'vmparams' -or $leaf -eq 'fr.vmparams') { Remove-GalaxyAgentLines $launch } else { Add-AgentLine $launch }
    }
    if ($autoCreateMiko) { Write-Info 'WOULD_CREATE_MIKO_ARGFILE Miko_Simple.txt from vmparams'; Write-Info 'WOULD_CREATE_MIKO_LAUNCHER Miko_Rouge.bat' }
    if (-not $NoEnable) { if ($needEnable) { Write-Info 'WOULD_ENABLE_MOD galaxy_kernel' } else { Write-Info 'MOD_ALREADY_ENABLED galaxy_kernel' } }
    if (-not $SkipJarPatch) { if (Test-Path -LiteralPath (Join-Path $core 'starfarer_obf.jar.galaxy-kernel.state')) { Write-Info 'WOULD_RESTORE_AND_REPATCH_GAME_JAR profile=all' } else { Write-Info 'WOULD_PATCH_GAME_JAR profile=all' } }
    Write-Info 'DRY_RUN_DONE'
    Write-Info 'INSTALL_DONE'
    return
}

# ---------- Transaction phase ----------
$tempRoot = Join-Path $GameRoot '.galaxy-kernel-tmp'
New-Item -ItemType Directory -Force -Path $tempRoot | Out-Null
$txnDir = Join-Path $tempRoot ('install-' + $stamp + '-' + [Guid]::NewGuid().ToString('N').Substring(0, 6))
New-Item -ItemType Directory -Force -Path $txnDir | Out-Null
$script:Txn = @{
    Dir = $txnDir; Snapshots = @{}; Backups = @{}; BackupList = (New-Object System.Collections.ArrayList)
    NewFiles = (New-Object System.Collections.ArrayList); OldModMoved = $false
    OldModExisted = (Test-Path -LiteralPath $modTarget); OldModBackup = (Join-Path $txnDir 'old-mod')
    OldJdkBackup = $null; JdkInstalled = $false
}
$script:TxnActive = $true
Write-Info ('TXN_BEGIN dir=' + (Split-Path -Leaf $txnDir))
$pendingReplaces = New-Object System.Collections.ArrayList
try {
    if (-not $SkipJarPatch) {
        Save-TxnSnapshot $jarPath
        Save-TxnSnapshot ($jarPath + '.bak')
        Save-TxnSnapshot ($jarPath + '.galaxy-kernel.state')
    }
    if ($script:Txn.OldModExisted) {
        Move-Item -LiteralPath $modTarget -Destination $script:Txn.OldModBackup -ErrorAction Stop
        $script:Txn.OldModMoved = $true
    }
    $mergedTexts = @{}
    $oldAggressive = $null
    foreach ($cfgName in @('galaxy-kernel.properties', 'combat_turbo.properties')) {
        $newDefault = Join-Path $modSource ('config\' + $cfgName)
        $oldCfg = Join-Path $script:Txn.OldModBackup ('config\' + $cfgName)
        if ((Test-Path -LiteralPath $oldCfg) -and (Test-Path -LiteralPath $newDefault)) {
            $uv = Read-Props $oldCfg
            $mergedTexts[$cfgName] = Merge-PropertiesText ([System.IO.File]::ReadAllText($newDefault)) $uv
            if ($cfgName -eq 'galaxy-kernel.properties' -and $uv.ContainsKey('aggressiveCampaignParallel')) { $oldAggressive = $uv['aggressiveCampaignParallel'] }
        }
    }
    if ($needBundled) {
        Add-Type -AssemblyName System.IO.Compression
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        $jdkExtract = Join-Path $txnDir 'jdk-extract'
        [void][System.IO.Directory]::CreateDirectory($jdkExtract)
        try { [System.IO.Compression.ZipFile]::ExtractToDirectory($bundledJdk, $jdkExtract) }
        catch { throw ('JDK 25 内置包解压失败（权限不足、文件被占用或路径含特殊字符）: ' + $jdkExtract + '；' + $_.Exception.Message) }
        $bundledJava = Get-ChildItem -LiteralPath $jdkExtract -Recurse -File -Filter 'java.exe' -ErrorAction SilentlyContinue | Where-Object { $_.Directory.Name -eq 'bin' } | Select-Object -First 1
        if (-not $bundledJava) { throw ('JDK 25 内置包中未找到 bin/java.exe: ' + $bundledJdk) }
        $jdkHome = Split-Path -Parent (Split-Path -Parent $bundledJava.FullName)
        if (Test-Path -LiteralPath $jdkTarget) {
            $oldJdkBackup = $jdkTarget + '.bak-galaxykernel-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + [Guid]::NewGuid().ToString('N').Substring(0, 6)
            try { Move-Item -LiteralPath $jdkTarget -Destination $oldJdkBackup -ErrorAction Stop }
            catch { throw ('无法备份旧 JDK 25（权限不足或文件被占用）: ' + $jdkTarget + '；请关闭占用 Java 的程序后重试；' + $_.Exception.Message) }
            $script:Txn.OldJdkBackup = $oldJdkBackup
        }
        try {
            Move-Item -LiteralPath $jdkHome -Destination $jdkTarget -ErrorAction Stop
            if (-not (Test-Path -LiteralPath $gameJava)) { throw ('移动后的 JDK 25 缺少 bin/java.exe: ' + $jdkTarget) }
            $script:Txn.JdkInstalled = $true
            Write-Info 'EXTRACTED_BUNDLED_JDK25 jdk-25'
        } catch {
            throw ('安装内置 JDK 25 失败（权限不足、文件被占用或路径不可写）: ' + $jdkTarget + '；' + $_.Exception.Message)
        }
    }
    New-Item -ItemType Directory -Force -Path $modTarget | Out-Null
    Copy-Item -Path (Join-Path $modSource '*') -Destination $modTarget -Recurse -Force
    foreach ($cfgName in $mergedTexts.Keys) {
        $dstCfg = Join-Path $modTarget ('config\' + $cfgName)
        if (Test-Path -LiteralPath (Split-Path -Parent $dstCfg)) { Write-Utf8 $dstCfg $mergedTexts[$cfgName] }
    }
    Write-Info ('DEFAULT_AGGRESSIVE ' + $(if ($oldAggressive) { $oldAggressive } else { 'true' }) + ' previous=' + $(if ($oldAggressive) { $oldAggressive } else { 'none' }))
    foreach ($cfgName in $mergedTexts.Keys) { Write-Info ('CONFIG_MERGED ' + $cfgName) }
    if ($script:Txn.OldModMoved -and (Test-Path -LiteralPath $script:Txn.OldModBackup)) {
        $ob = (Resolve-Path -LiteralPath $script:Txn.OldModBackup).Path.TrimEnd('\')
        foreach ($f in @(Get-ChildItem -LiteralPath $script:Txn.OldModBackup -Recurse -File -ErrorAction SilentlyContinue)) {
            $rel = $f.FullName.Substring($ob.Length + 1)
            $segs = $rel -split '\\'
            if ($segs -contains 'logs') { continue }
            if ($rel -ieq 'config\galaxy-kernel.properties' -or $rel -ieq 'config\combat_turbo.properties') { continue }
            $ext = $f.Extension.ToLowerInvariant()
            if (@('.log', '.tmp', '.bak', '.orig', '.new') -contains $ext) { continue }
            if ($f.Name -like '*.bak-*' -or $f.Name -like '*.bak.*') { continue }
            $dstFile = Join-Path $modTarget $rel
            if (-not (Test-Path -LiteralPath $dstFile)) {
                $d = Split-Path -Parent $dstFile
                if (-not (Test-Path -LiteralPath $d)) { New-Item -ItemType Directory -Force -Path $d | Out-Null }
                Copy-Item -LiteralPath $f.FullName -Destination $dstFile -Force
                Write-Info ('PRESERVED_USER_FILE ' + $rel.Replace('\', '/'))
            }
        }
    }
    Write-Info ('COPIED_MOD ' + $modTarget)
    foreach ($lp in $launcherPlan) {
        if ($lp.Same) {
            Write-Info ('SAME_LAUNCHER ' + $lp.Name)
            $stagedStale = $lp.Dest + '.new'
            if (Test-Path -LiteralPath $stagedStale) { Remove-Item -LiteralPath $stagedStale -Force -ErrorAction SilentlyContinue; Write-Info ('CLEANED_STALE_STAGED_LAUNCHER ' + $lp.Name) }
            continue
        }
        $destLocked = $false
        if ($lp.Exists) { $destLocked = ((Get-BlockReason $lp.Dest) -eq 'locked') }
        if (-not $destLocked) {
            Save-TxnSnapshot $lp.Dest
            try {
                Copy-Item -LiteralPath $lp.Src -Destination $lp.Dest -Force -ErrorAction Stop
                Write-Info ('COPIED_LAUNCHER ' + $lp.Name)
                $staleStaged = $lp.Dest + '.new'
                if (Test-Path -LiteralPath $staleStaged) { Remove-Item -LiteralPath $staleStaged -Force -ErrorAction SilentlyContinue; Write-Info ('CLEANED_STALE_STAGED_LAUNCHER ' + $lp.Name) }
                continue
            } catch { }
        }
        $staged = $lp.Dest + '.new'
        Copy-Item -LiteralPath $lp.Src -Destination $staged -Force -ErrorAction Stop
        Save-TxnNewFile $staged
        Write-Info ('STAGED_LAUNCHER_UPDATE ' + $lp.Name + ' -> ' + (Split-Path -Leaf $staged))
        Write-Info ('CLOSE_CONSOLE_AND_REPLACE ' + $lp.Name + ' is currently in use; auto replace will be queued after verify')
        [void]$pendingReplaces.Add(@{ Staged = $staged; Dest = $lp.Dest })
    }
    foreach ($launch in $launchFiles) {
        $leaf = Split-Path -Leaf $launch
        if ($leaf -eq 'vmparams' -or $leaf -eq 'fr.vmparams') { Remove-GalaxyAgentLines $launch } else { Add-AgentLine $launch }
    }
    if ($preMiko.Count -eq 0) {
        New-MikoPrerequisite
        $mikoArgFiles = @(Get-MikoArgFiles)
        if ($mikoArgFiles.Count -eq 0) { throw 'failed to create Miko prerequisite launch files' }
        foreach ($mikoFile in $mikoArgFiles) { Add-AgentLine $mikoFile }
    }
    if (-not $NoEnable) {
        if ($needEnable) {
            $json = Get-Content -LiteralPath $enabledPath -Raw | ConvertFrom-Json
            $list = @($json.enabledMods)
            Backup-BeforeWrite $enabledPath
            $json.enabledMods = @($list + 'galaxy_kernel')
            Write-Utf8 $enabledPath (($json | ConvertTo-Json -Depth 10) + [Environment]::NewLine)
            Write-Info ('ENABLED_MOD galaxy_kernel backup=' + (Split-Path -Leaf ($enabledPath + '.bak-galaxykernel-' + $stamp)))
        } else { Write-Info 'MOD_ALREADY_ENABLED galaxy_kernel' }
    }
    if (-not $SkipJarPatch) {
        $state = Join-Path $core 'starfarer_obf.jar.galaxy-kernel.state'
        if (Test-Path -LiteralPath $state) {
            & $converterHost -NoProfile -ExecutionPolicy Bypass -File $converterScript -Action restore -GameRoot $GameRoot
            if ($LASTEXITCODE -ne 0) { throw 'converter restore failed before update' }
            Write-Info 'RESTORED_GAME_JAR_FOR_UPDATE'
        }
        & $converterHost -NoProfile -ExecutionPolicy Bypass -File $converterScript -Action patch -GameRoot $GameRoot
        if ($LASTEXITCODE -ne 0) { throw 'converter patch failed' }
        Write-Info 'PATCHED_GAME_JAR profile=all'
    }
    $requiredFiles = @(
        (Join-Path $modTarget 'mod_info.json'), (Join-Path $modTarget 'jars\galaxy-kernel-mod.jar'),
        (Join-Path $modTarget 'agent\galaxy-kernel-agent.jar'), (Join-Path $modTarget 'config\combat_turbo.properties'),
        (Join-Path $modTarget 'engine-version.txt')
    )
    foreach ($required in $requiredFiles) { if (-not (Test-Path -LiteralPath $required)) { throw "post-install verify failed: missing $required" } }
    if (-not $SkipJarPatch) {
        $verifyState = Join-Path $core 'starfarer_obf.jar.galaxy-kernel.state'
        if (-not (Test-Path -LiteralPath $verifyState)) { throw 'post-install verify failed: JAR state missing' }
        $stateInfo = Read-Props $verifyState
        if ($stateInfo['profile'] -ne 'all') { throw "post-install verify failed: JAR profile=$($stateInfo['profile'])" }
        if ((Get-FileSha256 $jarPath) -ne $stateInfo['patchedSha256']) { throw 'post-install verify failed: live JAR hash does not match state' }
        if (-not $stateInfo['backupFile'] -or -not (Test-Path -LiteralPath (Join-Path $core $stateInfo['backupFile']))) { throw 'post-install verify failed: JAR backup missing' }
    }
    if (-not $NoEnable) {
        $checkJson = Get-Content -LiteralPath $enabledPath -Raw | ConvertFrom-Json
        if (@($checkJson.enabledMods) -notcontains 'galaxy_kernel') { throw 'post-install verify failed: galaxy_kernel is not enabled' }
    }
    foreach ($mikoFile in @(Get-MikoArgFiles)) {
        if (-not ([System.IO.File]::ReadAllText($mikoFile) -match 'galaxy-kernel-agent\.jar')) { throw ("post-install verify failed: agent line missing in " + (Split-Path -Leaf $mikoFile)) }
    }
    foreach ($lp in $launcherPlan) {
        $dest = $lp.Dest; $staged = $dest + '.new'
        if (-not (Test-Path -LiteralPath $dest) -and -not (Test-Path -LiteralPath $staged)) { throw ("post-install verify failed: launcher missing " + $lp.Name) }
        $srcHash = Get-FileSha256 $lp.Src
        $destMatch = $false
        if (Test-Path -LiteralPath $dest) { try { $destMatch = ((Get-FileSha256 $dest) -eq $srcHash) } catch { } }
        if (-not $destMatch) {
            $stagedMatch = $false
            if (Test-Path -LiteralPath $staged) { try { $stagedMatch = ((Get-FileSha256 $staged) -eq $srcHash) } catch { } }
            if ($stagedMatch) { Write-Info ('WARN_LAUNCHER_UPDATE_PENDING ' + $lp.Name + '; close console then replace .new with the target file') }
            else { throw ("post-install verify failed: launcher hash mismatch " + $lp.Name) }
        }
    }
    $mikoBat = Join-Path $GameRoot 'Miko_Rouge.bat'
    if (Test-Path -LiteralPath $mikoBat) {
        try { if (-not ([System.IO.File]::ReadAllText($mikoBat) -match 'GalaxyKernelLauncher\.exe')) { Write-Info 'WARN_LEGACY_MIKO_BAT Miko_Rouge.bat does not invoke GalaxyKernelLauncher; launch from GalaxyKernelCore.exe or update the bat' } } catch { }
    }
    foreach ($pr in $pendingReplaces) { Start-StagedReplace $pr.Staged $pr.Dest }
    Complete-InstallTransaction
    Write-Info 'VERIFY_OK'
} catch {
    $errMsg = $_.Exception.Message
    Write-Info ('INSTALL_ERROR ' + $errMsg.Replace([string][char]13, ' ').Replace([string][char]10, ' '))
    Restore-InstallTransaction
    $script:TxnActive = $false
    throw $errMsg
}
Write-Info 'INSTALL_DONE'
