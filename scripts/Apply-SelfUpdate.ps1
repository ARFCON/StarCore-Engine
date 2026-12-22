param(
    [int]$WaitPid,
    [string]$Staging,
    [string]$PackageRoot,
    [string]$GameRoot,
    [string]$LogPath,
    [switch]$NoRestart,
    [switch]$NoEnvConfig
)
$ErrorActionPreference = 'Stop'
$NL = [string][char]10
$ConfigNames = @('galaxy-kernel.properties', 'combat_turbo.properties')

function Write-UpdateLog([string]$message) {
    try {
        $dir = Split-Path -Parent $LogPath
        if ($dir -and -not (Test-Path -LiteralPath $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
        Add-Content -LiteralPath $LogPath -Value ((Get-Date -Format 'yyyy-MM-dd HH:mm:ss') + ' ' + $message) -Encoding UTF8
    } catch { }
}

function Write-Utf8File([string]$Path, [string]$Text) {
    $dir = Split-Path -Parent $Path
    if ($dir -and -not (Test-Path -LiteralPath $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
    [System.IO.File]::WriteAllText($Path, $Text, (New-Object System.Text.UTF8Encoding($false)))
}

function Read-Properties([string]$Path) {
    $map = @{}
    if (-not (Test-Path -LiteralPath $Path)) { return $map }
    foreach ($line in [System.IO.File]::ReadAllLines($Path)) {
        $trim = $line.Trim()
        if (-not $trim -or $trim.StartsWith('#') -or $trim.StartsWith('!')) { continue }
        $idx = $trim.IndexOf('=')
        if ($idx -lt 1) { continue }
        $map[$trim.Substring(0, $idx).Trim()] = $trim.Substring($idx + 1).Trim()
    }
    return $map
}

function Merge-PropertiesText([string]$DefaultText, [hashtable]$UserValues) {
    $lines = [regex]::Split($DefaultText, '\r?\n')
    $seen = @{}
    $out = New-Object System.Collections.ArrayList
    foreach ($line in $lines) {
        $trim = $line.Trim()
        if ($trim -and -not $trim.StartsWith('#') -and -not $trim.StartsWith('!')) {
            $idx = $line.IndexOf('=')
            if ($idx -ge 1) {
                $key = $line.Substring(0, $idx).Trim()
                $seen[$key] = $true
                if ($UserValues.ContainsKey($key)) {
                    [void]$out.Add($key + '=' + [string]$UserValues[$key])
                    continue
                }
            }
        }
        [void]$out.Add($line)
    }
    foreach ($key in ($UserValues.Keys | Sort-Object)) {
        if (-not $seen.ContainsKey($key)) { [void]$out.Add([string]$key + '=' + [string]$UserValues[$key]) }
    }
    return ((($out -join $NL).TrimEnd([char]13, [char]10)) + $NL)
}

function Get-TextDefault([string]$RootDir, [string]$Name) {
    $path = Join-Path $RootDir ('mod\galaxy-kernel\config\' + $Name)
    if (-not (Test-Path -LiteralPath $path)) { $path = Join-Path $RootDir ('config\' + $Name) }
    if (-not (Test-Path -LiteralPath $path)) { return $null }
    return [System.IO.File]::ReadAllText($path)
}

function Write-PackageConfigCopies([string]$Name, [string]$Text, [string]$PkgRoot) {
    Write-Utf8File (Join-Path $PkgRoot ('mod\galaxy-kernel\config\' + $Name)) $Text
    $top = Join-Path $PkgRoot ('config\' + $Name)
    if (Test-Path -LiteralPath (Split-Path -Parent $top)) {
        if (Test-Path -LiteralPath $top) { Write-Utf8File $top $Text }
    }
}

function Get-BlockReason([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path)) { return '' }
    try {
        $attr = [System.IO.File]::GetAttributes($Path)
        if (($attr -band [System.IO.FileAttributes]::ReadOnly) -ne 0) { return 'readonly' }
        $fs = [System.IO.File]::Open($Path, [System.IO.FileMode]::Open, [System.IO.FileAccess]::ReadWrite, [System.IO.FileShare]::None)
        $fs.Close()
    } catch { return 'locked' }
    return ''
}

function Copy-StagedFiles([string]$Source, [string]$Target, [string]$BackupRoot, $BackedUp, $CreatedFiles, $CreatedDirs) {
    $base = (Resolve-Path -LiteralPath $Source).Path.TrimEnd('\')
    foreach ($dir in (Get-ChildItem -LiteralPath $Source -Recurse -Directory | Sort-Object { $_.FullName.Length })) {
        $rel = $dir.FullName.Substring($base.Length + 1)
        $destDir = Join-Path $Target $rel
        if (-not (Test-Path -LiteralPath $destDir)) {
            New-Item -ItemType Directory -Force -Path $destDir | Out-Null
            [void]$CreatedDirs.Add($rel)
        }
    }
    foreach ($file in (Get-ChildItem -LiteralPath $Source -Recurse -File | Sort-Object FullName)) {
        $rel = $file.FullName.Substring($base.Length + 1)
        $dest = Join-Path $Target $rel
        if (Test-Path -LiteralPath $dest) {
            $bak = Join-Path (Join-Path $BackupRoot 'files') $rel
            $bakDir = Split-Path -Parent $bak
            if (-not (Test-Path -LiteralPath $bakDir)) { New-Item -ItemType Directory -Force -Path $bakDir | Out-Null }
            Copy-Item -LiteralPath $dest -Destination $bak -Force
            [void]$BackedUp.Add($rel)
        } else {
            [void]$CreatedFiles.Add($rel)
        }
        Copy-Item -LiteralPath $file.FullName -Destination $dest -Force
    }
}

function Restore-StagedFiles([string]$Target, [string]$BackupRoot, $BackedUp, $CreatedFiles, $CreatedDirs) {
    foreach ($rel in @($CreatedFiles)) {
        $dest = Join-Path $Target $rel
        if (Test-Path -LiteralPath $dest) { Remove-Item -LiteralPath $dest -Force -ErrorAction SilentlyContinue }
    }
    foreach ($rel in @($BackedUp)) {
        $bak = Join-Path (Join-Path $BackupRoot 'files') $rel
        $dest = Join-Path $Target $rel
        if (Test-Path -LiteralPath $bak) {
            try { Copy-Item -LiteralPath $bak -Destination $dest -Force -ErrorAction Stop }
            catch { Write-UpdateLog ('SELF_UPDATE_ROLLBACK_WARN restore_failed ' + $rel) }
        } else {
            Write-UpdateLog ('SELF_UPDATE_ROLLBACK_WARN backup_missing ' + $rel)
        }
    }
    foreach ($rel in (@($CreatedDirs) | Sort-Object { $_.Length } -Descending)) {
        $dir = Join-Path $Target $rel
        if (Test-Path -LiteralPath $dir) {
            try { Remove-Item -LiteralPath $dir -Force -ErrorAction SilentlyContinue } catch { }
        }
    }
}

function Restore-LiveConfigs([hashtable]$Snapshots, [string]$LiveDir) {
    foreach ($name in $ConfigNames) {
        $snap = $Snapshots[$name]
        if ($null -eq $snap) { continue }
        $livePath = Join-Path $LiveDir $name
        try {
            if ($snap.Existed) { [System.IO.File]::WriteAllBytes($livePath, $snap.Bytes) }
            elseif (Test-Path -LiteralPath $livePath) { Remove-Item -LiteralPath $livePath -Force -ErrorAction SilentlyContinue }
        } catch {
            Write-UpdateLog ('SELF_UPDATE_CONFIG_RESTORE_WARN ' + $name + ' ' + $_.Exception.Message)
        }
    }
}

$exitCode = 1
try {
    Write-UpdateLog "SELF_UPDATE_WAIT pid=$WaitPid"
    if ($WaitPid -gt 0) {
        $deadline = (Get-Date).AddSeconds(90)
        while ((Get-Date) -lt $deadline) {
            $proc = Get-Process -Id $WaitPid -ErrorAction SilentlyContinue
            if (-not $proc) { break }
            Start-Sleep -Milliseconds 300
        }
    }
    Start-Sleep -Milliseconds 800
    $stageInstaller = Join-Path $Staging 'scripts\Install-GalaxyKernel.ps1'
    if (-not (Test-Path -LiteralPath $stageInstaller)) { throw "staging incomplete: $Staging" }
    if (-not (Test-Path -LiteralPath $PackageRoot)) { throw "package root missing: $PackageRoot" }
    if (-not (Test-Path -LiteralPath (Join-Path $GameRoot 'starsector-core\starfarer_obf.jar'))) { throw "game root invalid: $GameRoot" }
    $pkgInstaller = Join-Path $PackageRoot 'scripts\Install-GalaxyKernel.ps1'
    $pkgIsPackage = Test-Path -LiteralPath $pkgInstaller
    $sameRoot = $false
    try { $sameRoot = [string]::Equals((Resolve-Path -LiteralPath $PackageRoot).Path.TrimEnd('\'), (Resolve-Path -LiteralPath $GameRoot).Path.TrimEnd('\'), [StringComparison]::OrdinalIgnoreCase) } catch { }

    $liveConfigDir = Join-Path $GameRoot 'mods\galaxy-kernel\config'
    $pkgConfigDir = Join-Path $PackageRoot 'config'
    $pkgModConfigDir = Join-Path $PackageRoot 'mod\galaxy-kernel\config'
    $userConfig = @{}
    $configFound = @()
    $liveSnapshots = @{}
    foreach ($name in $ConfigNames) {
        $values = @{}
        $found = $false
        foreach ($cand in @((Join-Path $liveConfigDir $name), (Join-Path $pkgConfigDir $name), (Join-Path $pkgModConfigDir $name))) {
            if (-not (Test-Path -LiteralPath $cand)) { continue }
            $vals = Read-Properties $cand
            if (-not $found) {
                foreach ($k in $vals.Keys) { $values[$k] = $vals[$k] }
                $found = $true
            } else {
                foreach ($k in $vals.Keys) { if (-not $values.ContainsKey($k)) { $values[$k] = $vals[$k] } }
            }
        }
        $userConfig[$name] = $values
        if ($found) { $configFound += $name }
        $livePath = Join-Path $liveConfigDir $name
        if (Test-Path -LiteralPath $livePath) { $liveSnapshots[$name] = @{ Existed = $true; Bytes = [System.IO.File]::ReadAllBytes($livePath) } }
        else { $liveSnapshots[$name] = @{ Existed = $false; Bytes = $null } }
    }

    $mergedTexts = @{}
    foreach ($name in $ConfigNames) {
        if ($configFound -notcontains $name) { continue }
        $defaultText = Get-TextDefault $Staging $name
        if ($null -eq $defaultText) { throw ("staging default config missing: " + $name) }
        $mergedTexts[$name] = Merge-PropertiesText $defaultText $userConfig[$name]
    }

    $copyNeeded = $pkgIsPackage -and -not $sameRoot
    $blocked = @()
    if ($copyNeeded) {
        $stageBase = (Resolve-Path -LiteralPath $Staging).Path.TrimEnd('\')
        foreach ($file in (Get-ChildItem -LiteralPath $Staging -Recurse -File)) {
            $rel = $file.FullName.Substring($stageBase.Length + 1)
            $reason = Get-BlockReason (Join-Path $PackageRoot $rel)
            if ($reason) { $blocked += ($rel + ':' + $reason) }
        }
        $probe = Join-Path $PackageRoot ('.gk-write-probe-' + $PID)
        try {
            [System.IO.File]::WriteAllText($probe, 'probe')
            Remove-Item -LiteralPath $probe -Force
        } catch { $blocked += 'package-root:write-denied' }
    }
    foreach ($name in $ConfigNames) {
        if ($mergedTexts.ContainsKey($name)) {
            $reason = Get-BlockReason (Join-Path $liveConfigDir $name)
            if ($reason) { $blocked += ('live-config/' + $name + ':' + $reason) }
        }
    }
    if ($blocked.Count -gt 0) { throw ('precheck blocked: ' + (@($blocked) -join '; ')) }
    Write-UpdateLog 'SELF_UPDATE_PRECHECK_OK'

    $bundledDir = Join-Path $PackageRoot 'bundled'
    $bundledBefore = 0
    if (Test-Path -LiteralPath $bundledDir) { $bundledBefore = @(Get-ChildItem -LiteralPath $bundledDir -Recurse -File | Where-Object { $_.Name -ne 'jdk28.zip' }).Count }
    Write-UpdateLog ("SELF_UPDATE_PRESERVE bundledFiles=$bundledBefore config=" + ($configFound -join ','))

    $installer = $stageInstaller
    $newPkgRoot = $Staging
    $backupRoot = ''
    $backedUp = New-Object System.Collections.ArrayList
    $createdFiles = New-Object System.Collections.ArrayList
    $createdDirs = New-Object System.Collections.ArrayList
    if ($copyNeeded) {
        $stamp = (Get-Date -Format 'yyyyMMdd-HHmmss')
        $backupRoot = Join-Path ([System.IO.Path]::GetTempPath()) ('gk-selfupdate-backup-' + $PID + '-' + $stamp + '-' + [Guid]::NewGuid().ToString('N').Substring(0, 6))
        New-Item -ItemType Directory -Force -Path (Join-Path $backupRoot 'files') | Out-Null
        try {
            Copy-StagedFiles $Staging $PackageRoot $backupRoot $backedUp $createdFiles $createdDirs
        } catch {
            Restore-StagedFiles $PackageRoot $backupRoot $backedUp $createdFiles $createdDirs
            Write-UpdateLog ('SELF_UPDATE_ROLLED_BACK stage=copy restored=' + $backedUp.Count + ' removed=' + $createdFiles.Count + ' ' + $_.Exception.Message)
            if (Test-Path -LiteralPath $backupRoot) { Remove-Item -LiteralPath $backupRoot -Recurse -Force -ErrorAction SilentlyContinue }
            throw
        }
        Write-UpdateLog ("SELF_UPDATE_PACKAGE_COPY $Staging -> $PackageRoot")
        Write-UpdateLog ('SELF_UPDATE_BACKUP files=' + $backedUp.Count + ' created=' + $createdFiles.Count)
        if (Test-Path -LiteralPath $pkgInstaller) { $installer = $pkgInstaller }
        $newPkgRoot = $PackageRoot
    } elseif ($sameRoot) {
        Write-UpdateLog "SELF_UPDATE_SAME_ROOT $PackageRoot"
    }
    $bundledAfterCopy = 0
    if (Test-Path -LiteralPath $bundledDir) { $bundledAfterCopy = @(Get-ChildItem -LiteralPath $bundledDir -Recurse -File | Where-Object { $_.Name -ne 'jdk28.zip' }).Count }
    if ($bundledBefore -gt 0 -and $bundledAfterCopy -lt $bundledBefore) { throw ("bundled lost during package copy: before=$bundledBefore after=$bundledAfterCopy") }
    if ($bundledBefore -gt 0) { Write-UpdateLog "SELF_UPDATE_BUNDLED_PRESERVED files=$bundledAfterCopy dir=$bundledDir" }

    try {
        foreach ($name in $ConfigNames) {
            if (-not $mergedTexts.ContainsKey($name)) { continue }
            Write-PackageConfigCopies $name $mergedTexts[$name] $newPkgRoot
            Write-UpdateLog ("SELF_UPDATE_CONFIG_PRESERVED name=$name keys=" + $userConfig[$name].Count)
        }
    } catch {
        if ($copyNeeded) {
            Restore-StagedFiles $PackageRoot $backupRoot $backedUp $createdFiles $createdDirs
            Write-UpdateLog ('SELF_UPDATE_ROLLED_BACK stage=config restored=' + $backedUp.Count + ' removed=' + $createdFiles.Count)
            if (Test-Path -LiteralPath $backupRoot) { Remove-Item -LiteralPath $backupRoot -Recurse -Force -ErrorAction SilentlyContinue }
        }
        throw
    }

    $installOk = $false
    $installError = ''
    Write-UpdateLog "SELF_UPDATE_INSTALL game=$GameRoot installer=$installer"
    try {
        $global:LASTEXITCODE = 0
        & $installer -GameRoot $GameRoot *>> $LogPath
        if ($LASTEXITCODE -ne 0) { $installError = 'installer_exit=' + $LASTEXITCODE } else { $installOk = $true }
    } catch { $installError = $_.Exception.Message }
    if (-not $installOk) {
        Write-UpdateLog ('SELF_UPDATE_INSTALL_ERROR ' + $installError)
        Restore-LiveConfigs $liveSnapshots $liveConfigDir
        Write-UpdateLog 'SELF_UPDATE_CONFIG_RESTORED mode=failure'
        if ($copyNeeded) {
            Restore-StagedFiles $PackageRoot $backupRoot $backedUp $createdFiles $createdDirs
            Write-UpdateLog ('SELF_UPDATE_ROLLED_BACK stage=install restored=' + $backedUp.Count + ' removed=' + $createdFiles.Count)
            if (Test-Path -LiteralPath $backupRoot) { Remove-Item -LiteralPath $backupRoot -Recurse -Force -ErrorAction SilentlyContinue }
            Write-UpdateLog 'SELF_UPDATE_BACKUP_CLEANED'
        }
        $bundledFinal = 0
        if (Test-Path -LiteralPath $bundledDir) { $bundledFinal = @(Get-ChildItem -LiteralPath $bundledDir -Recurse -File | Where-Object { $_.Name -ne 'jdk28.zip' }).Count }
        if ($bundledBefore -gt 0 -and $bundledFinal -lt $bundledBefore) { Write-UpdateLog ("SELF_UPDATE_BUNDLED_LOST before=$bundledBefore after=$bundledFinal") }
        throw ('installer failed: ' + $installError)
    }
    Write-UpdateLog 'SELF_UPDATE_INSTALL_OK'
    foreach ($name in $ConfigNames) {
        if (-not $mergedTexts.ContainsKey($name)) { continue }
        Write-Utf8File (Join-Path $liveConfigDir $name) $mergedTexts[$name]
    }
    if ($mergedTexts.Count -gt 0) { Write-UpdateLog ("SELF_UPDATE_CONFIG_KEPT names=" + (($mergedTexts.Keys | Sort-Object) -join ',')) }
    $bundledFinal = 0
    if (Test-Path -LiteralPath $bundledDir) { $bundledFinal = @(Get-ChildItem -LiteralPath $bundledDir -Recurse -File | Where-Object { $_.Name -ne 'jdk28.zip' }).Count }
    if ($bundledBefore -gt 0 -and $bundledFinal -lt $bundledBefore) { throw ("bundled missing after update: before=$bundledBefore after=$bundledFinal") }
    if ($bundledBefore -gt 0) { Write-UpdateLog "SELF_UPDATE_BUNDLED_KEPT files=$bundledFinal dir=$bundledDir" }

    if (-not $NoEnvConfig) {
        $envScript = Join-Path $PSScriptRoot 'Configure-GalaxyEnv.ps1'
        if (Test-Path -LiteralPath $envScript) {
            & 'powershell.exe' -NoProfile -ExecutionPolicy Bypass -File $envScript -Mode Upgrade -AfterSelfUpdate -GameRoot $GameRoot -PackageRoot $PackageRoot -Silent | Out-Null
            $envCode = $LASTEXITCODE
            Write-UpdateLog ('ENV_UPGRADE exit=' + $envCode)
            if ($envCode -ne 0) {
                Restore-LiveConfigs $liveSnapshots $liveConfigDir
                Write-UpdateLog 'SELF_UPDATE_CONFIG_RESTORED mode=env-failure'
                if ($copyNeeded) {
                    Restore-StagedFiles $PackageRoot $backupRoot $backedUp $createdFiles $createdDirs
                    Write-UpdateLog ('SELF_UPDATE_ROLLED_BACK stage=env restored=' + $backedUp.Count + ' removed=' + $createdFiles.Count)
                    if (Test-Path -LiteralPath $backupRoot) { Remove-Item -LiteralPath $backupRoot -Recurse -Force -ErrorAction SilentlyContinue }
                    Write-UpdateLog 'SELF_UPDATE_BACKUP_CLEANED'
                }
                throw ('Configure-GalaxyEnv Upgrade failed exit=' + $envCode)
            }
        } else {
            Write-UpdateLog 'ENV_UPGRADE_SKIPPED env script missing'
        }
    }
    if ($copyNeeded -and (Test-Path -LiteralPath $backupRoot)) { Remove-Item -LiteralPath $backupRoot -Recurse -Force -ErrorAction SilentlyContinue; Write-UpdateLog 'SELF_UPDATE_BACKUP_CLEANED' }
    $oldArchive = Join-Path (Join-Path $PackageRoot 'bundled') 'jdk28.zip'
    if (Test-Path -LiteralPath $oldArchive) {
        $oldBakDir = Join-Path (Join-Path $GameRoot 'starcore-data\backups') 'old-bundled'
        if (-not (Test-Path -LiteralPath $oldBakDir)) { New-Item -ItemType Directory -Force -Path $oldBakDir | Out-Null }
        $oldDest = Join-Path $oldBakDir ('jdk28.zip.' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
        try { Move-Item -LiteralPath $oldArchive -Destination $oldDest -Force; Write-UpdateLog ('SELF_UPDATE_OLD_ARCHIVE_REMOVED bundled/jdk28.zip -> ' + $oldDest) }
        catch { Write-UpdateLog ('SELF_UPDATE_OLD_ARCHIVE_REMOVE_FAILED ' + $_.Exception.Message) }
    }
    $core = Join-Path $GameRoot 'GalaxyKernelCore.exe'
    if (-not (Test-Path -LiteralPath $core)) { $core = Join-Path $PackageRoot 'GalaxyKernelCore.exe' }
    if (-not (Test-Path -LiteralPath $core)) { $core = Join-Path $Staging 'GalaxyKernelCore.exe' }
    if (-not (Test-Path -LiteralPath $core)) { throw 'new GalaxyKernelCore.exe not found after update' }
    if ($NoRestart) {
        Write-UpdateLog "SELF_UPDATE_RESTART_SKIPPED core=$core"
    } else {
        Write-UpdateLog "SELF_UPDATE_RESTART $core"
        Start-Process -FilePath $core -ArgumentList @('--game-root', $GameRoot, '--package-root', $PackageRoot) -WorkingDirectory (Split-Path -Parent $core)
    }
    Write-UpdateLog 'SELF_UPDATE_DONE'
    $exitCode = 0
} catch {
    Write-UpdateLog ('SELF_UPDATE_FAILED ' + $_.Exception.Message)
    $exitCode = 1
    if (-not $NoRestart) {
        try { Add-Type -AssemblyName System.Windows.Forms; [System.Windows.Forms.MessageBox]::Show(('软件更新应用失败，请查看日志: ' + $LogPath + [Environment]::NewLine + [Environment]::NewLine + $_.Exception.Message), 'StarCore Engine 更新失败', 'OK', 'Error') | Out-Null } catch { }
    }
}
exit $exitCode
