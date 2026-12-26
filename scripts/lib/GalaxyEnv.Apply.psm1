#requires -Version 5.1
# GalaxyEnv.Apply.psm1 - transactional apply, rollback and commit for StarCore environment.
Set-StrictMode -Off

function Add-EnvRemoved($State, [string]$RuleId, [string]$Category, [string]$Path, [long]$Bytes, [string]$BackupPath, [string]$Detail) {
    $State.Removed += @{ ruleId = $RuleId; category = $Category; path = $Path; bytes = $Bytes; backupPath = $BackupPath; detail = $Detail }
}

function Get-EnvRuleCategory([string]$RuleId) {
    if ($RuleId -like "HARM-*") { return "harmful" }
    if ($RuleId -like "DEP-*") { return "deprecated" }
    if ($RuleId -like "OVERLAP-*" -or $RuleId -like "UNINSTALL-*") { return "cleanup" }
    return "cleanup"
}

function Invoke-EnvExternalConverter([hashtable]$Data, [string]$ActionName) {
    $ps = Join-Path $env:SystemRoot "System32\WindowsPowerShell\v1.0\powershell.exe"
    $args2 = @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", [string]$Data.Script, "-Action", $ActionName, "-GameRoot", [string]$Data.GameRoot)
    if ($ActionName -eq "restore") { $args2 += "-Force" }
    $out = & $ps @args2 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) { throw ("CONVERTER_" + $ActionName.ToUpperInvariant() + "_FAILED exit=" + $LASTEXITCODE + " " + $out.Trim()) }
    return $out.Trim()
}

function New-EnvJarStateObject([hashtable]$Context, [string]$ObfPath, [string]$Stamp) {
    $manifest = $Context.ManifestInfo.Manifest
    $obfDir = Split-Path -Parent $ObfPath
    $convBackup = Join-Path $obfDir "starfarer_obf.jar.galaxy-kernel.bak"
    $obj = [ordered]@{
        schema = 1
        engineVersion = [string]$manifest.engineVersion
        jarSha256 = (Get-EnvFileSha256 $ObfPath)
        sourceFingerprint = (Get-EnvJarSourceFingerprint -PackageRoot ([string]$Context.PackageRoot) -Manifest $manifest)
        stamp = $Stamp
        updatedAt = (Get-Date).ToString("o")
        backupFile = "starfarer_obf.jar.galaxy-kernel.bak"
    }
    if (Test-Path -LiteralPath $convBackup -PathType Leaf) { $obj.originalSha256 = (Get-EnvFileSha256 $convBackup) }
    return $obj
}

function Test-EnvPreserveExisting([string]$Rel) {
    $r = $Rel.Replace('/', '\')
    if ($r -match '(^|\\)config\\') { return $true }
    return $false
}

function New-EnvDirJournaled([hashtable]$State, [string]$Dir) {
    if (-not $Dir) { return }
    $key = $Dir.ToLowerInvariant()
    if ($State.CreatedDirs.ContainsKey($key)) { return }
    if (-not (Test-Path -LiteralPath $Dir)) {
        New-Item -ItemType Directory -Force -Path $Dir | Out-Null
        $State.Journal.Add(@{ type = 'dir'; path = $Dir }) | Out-Null
    }
    $State.CreatedDirs[$key] = $true
}

function Copy-EnvPreservingTree([hashtable]$State, [string]$SourceRoot, [string]$TargetRoot, [string]$Stamp, [string]$Suffix) {
    $baseLen = $SourceRoot.TrimEnd([char]92, [char]47).Length + 1
    foreach ($f in @(Get-ChildItem -LiteralPath $SourceRoot -Recurse -File)) {
        $rel = $f.FullName.Substring($baseLen)
        $relFwd = $rel.Replace('\', '/')
        $dest = Join-Path $TargetRoot $rel
        $dir = Split-Path -Parent $dest
        if ($dir) { New-EnvDirJournaled -State $State -Dir $dir }
        $preserve = Test-EnvPreserveExisting $rel
        if (Test-Path -LiteralPath $dest -PathType Leaf) {
            if ($preserve) {
                if ($rel -like '*.properties') {
                    $defText = [System.IO.File]::ReadAllText($f.FullName, [System.Text.Encoding]::UTF8)
                    $usrText = [System.IO.File]::ReadAllText($dest, [System.Text.Encoding]::UTF8)
                    $merged = Merge-EnvProperties -DefaultText $defText -UserText $usrText
                    if ($merged -ne $usrText) { $backup = Backup-EnvFile -Path $dest -Stamp $Stamp -Suffix $Suffix; $State.Backups.Add(@{ kind = 'file'; source = $dest; backup = $backup }) | Out-Null; Write-EnvTextAtomic -Path $dest -Text $merged -Bom $false; $State.Journal.Add(@{ type = 'file'; path = $dest; backupPath = $backup; created = $false }) | Out-Null; $State.ExpectedHashes[$dest] = Get-EnvFileSha256 $dest }
                }
                if (-not $State.PreservedRel.ContainsKey($relFwd)) { $State.PreservedRel[$relFwd] = $true }
                if (-not $State.PreservedHashes.ContainsKey($dest)) { if ($rel -notlike '*.properties') { $State.PreservedHashes[$dest] = Get-EnvFileSha256 $dest }; $relGame = $dest.Substring(([string]$State.GameRoot).TrimEnd([char]92, [char]47).Length + 1).Replace('\', '/'); [void]$State.Preserved.Add(@{ path = $relGame; reason = 'user-config-preserved' }) }
                continue
            }
            if ((Get-EnvFileSha256 $dest) -eq (Get-EnvFileSha256 $f.FullName)) { continue }
            $backup = Backup-EnvFile -Path $dest -Stamp $Stamp -Suffix $Suffix; $State.Backups.Add(@{ kind = 'file'; source = $dest; backup = $backup }) | Out-Null
            Copy-Item -LiteralPath $f.FullName -Destination $dest -Force
            $State.Journal.Add(@{ type = 'file'; path = $dest; backupPath = $backup; created = $false }) | Out-Null
        } else {
            Copy-Item -LiteralPath $f.FullName -Destination $dest -Force
            $State.Journal.Add(@{ type = 'file'; path = $dest; backupPath = ''; created = $true }) | Out-Null
        }
        $State.ExpectedHashes[$dest] = Get-EnvFileSha256 $dest
    }
}

function Invoke-EnvAction([hashtable]$Context, [hashtable]$Plan, [hashtable]$State, [hashtable]$Action, [string]$TxnDir, [int]$Index) {
    $gameRoot = [string]$Context.GameRoot; $manifest = $Context.ManifestInfo.Manifest; $stamp = [string]$Plan.Stamp
    $suffix = [string]$manifest.backup.suffix
    switch ($Action.Kind) {
        "ensure-mod" {
            $src = [string]$Action.Data.SourceDir; $dst = [string]$Action.Data.TargetDir
            $baseLen = $src.TrimEnd([char]92, [char]47).Length + 1
            foreach ($f in @(Get-ChildItem -LiteralPath $src -Recurse -File)) {
                $rel = $f.FullName.Substring($baseLen)
                $relFwd = $rel.Replace('\', '/')
                $dest = Join-Path $dst $rel
                $dir = Split-Path -Parent $dest
                if ($dir) { New-EnvDirJournaled -State $State -Dir $dir }
                $mergedFile = @($Action.Data.MergeFiles) -contains $rel
                $preserve = Test-EnvPreserveExisting $rel
                if (Test-Path -LiteralPath $dest -PathType Leaf) {
                    if ($preserve) {
                        if ($mergedFile -or ($rel -like '*.properties')) {
                            $defText = [System.IO.File]::ReadAllText($f.FullName, [System.Text.Encoding]::UTF8)
                            $usrText = [System.IO.File]::ReadAllText($dest, [System.Text.Encoding]::UTF8)
                            $newText = Merge-EnvProperties -DefaultText $defText -UserText $usrText
                            if ($newText -ne $usrText) {
                                $backup = Backup-EnvFile -Path $dest -Stamp $stamp -Suffix $suffix; $State.Backups.Add(@{ kind = 'file'; source = $dest; backup = $backup }) | Out-Null
                                Write-EnvTextAtomic -Path $dest -Text $newText -Bom $false
                                $State.Journal.Add(@{ type = 'file'; path = $dest; backupPath = $backup; created = $false }) | Out-Null
                                $State.ExpectedHashes[$dest] = Get-EnvFileSha256 $dest
                            }
                        }
                        if (-not $State.PreservedRel.ContainsKey($relFwd)) { $State.PreservedRel[$relFwd] = $true }
                        if (-not $State.PreservedHashes.ContainsKey($dest)) { if ($rel -notlike '*.properties') { $State.PreservedHashes[$dest] = Get-EnvFileSha256 $dest }; $relGame = $dest.Substring(([string]$State.GameRoot).TrimEnd([char]92, [char]47).Length + 1).Replace('\', '/'); [void]$State.Preserved.Add(@{ path = $relGame; reason = 'user-config-preserved' }) }
                        continue
                    }
                    if ((Get-EnvFileSha256 $dest) -eq (Get-EnvFileSha256 $f.FullName)) { continue }
                    $backup = Backup-EnvFile -Path $dest -Stamp $stamp -Suffix $suffix; $State.Backups.Add(@{ kind = 'file'; source = $dest; backup = $backup }) | Out-Null
                    Copy-Item -LiteralPath $f.FullName -Destination $dest -Force
                    $State.Journal.Add(@{ type = 'file'; path = $dest; backupPath = $backup; created = $false }) | Out-Null
                } else {
                    Copy-Item -LiteralPath $f.FullName -Destination $dest -Force
                    $State.Journal.Add(@{ type = 'file'; path = $dest; backupPath = ''; created = $true }) | Out-Null
                }
                $State.ExpectedHashes[$dest] = Get-EnvFileSha256 $dest
            }
        }
        "ensure-mod-zip" {
            $extract = Join-Path $TxnDir ("extract-" + [string]$Action.Data.ComponentId)
            Add-Type -AssemblyName System.IO.Compression.FileSystem
            [System.IO.Compression.ZipFile]::ExtractToDirectory([string]$Action.Data.Zip, $extract)
            $target = [string]$Action.Data.TargetDir
            if ([string]$Action.Data.TargetRel -eq 'starsector-core') {
                Copy-EnvPreservingTree -State $State -SourceRoot $extract -TargetRoot $target -Stamp $stamp -Suffix $suffix
            } else {
                $entries = @(Get-ChildItem -LiteralPath $extract -Force)
                $srcRoot = $extract
                if ($entries.Count -eq 1 -and $entries[0].PSIsContainer) { $srcRoot = $entries[0].FullName }
                Copy-EnvPreservingTree -State $State -SourceRoot $srcRoot -TargetRoot $target -Stamp $stamp -Suffix $suffix
                $State.ExpectedExists += $target
            }
            $marker = Join-Path $gameRoot ([string]$Action.Data.Marker).Replace('/', '\')
            if (-not (Test-Path -LiteralPath $marker)) { throw ("COMPONENT_MARKER_MISSING " + $marker) }
        }
        "edit-properties" {
            $path = [string]$Action.Data.Path; $doc = Read-EnvTextDoc $path; $keys = @($Action.Data.Keys)
            $outL = New-Object System.Collections.ArrayList; $outE = New-Object System.Collections.ArrayList; $removed = @()
            for ($i = 0; $i -lt $doc.Lines.Count; $i++) {
                $line = [string]$doc.Lines[$i]; $trim = $line.Trim(); $key = ""
                if ($trim -and -not $trim.StartsWith("#") -and -not $trim.StartsWith("!")) { $eq = $trim.IndexOf("="); if ($eq -ge 1) { $key = $trim.Substring(0, $eq).Trim() } }
                if ($key -and ($keys -contains $key)) { $removed += @{ ruleId = [string]$Action.Data.KeyRule[$key]; key = $key; line = $trim; lineNo = ($i + 1) }; continue }
                [void]$outL.Add($line); [void]$outE.Add([string]$doc.Endings[$i])
            }
            if ($removed.Count -eq 0) { return }
            $newDoc = @{ Exists = $true; Bom = $doc.Bom; Lines = @($outL.ToArray()); Endings = @($outE.ToArray()); Eol = $doc.Eol }
            $backup = Backup-EnvFile -Path $path -Stamp $stamp -Suffix $suffix; $State.Backups.Add(@{ kind = "file"; source = $path; backup = $backup }) | Out-Null
            Write-EnvTextDoc -Path $path -Doc $newDoc
            $State.Journal.Add(@{ type = "file"; path = $path; backupPath = $backup; created = $false }) | Out-Null
            $State.ExpectedHashes[$path] = Get-EnvFileSha256 $path
            foreach ($r in $removed) { Add-EnvRemoved -State $State -RuleId ([string]$r.ruleId) -Category ([string]$Action.Data.Category) -Path ([string]$Action.Data.Rel) -Bytes ([string]$r.line).Length -BackupPath $backup -Detail ("line " + [string]$r.lineNo + ": " + [string]$r.line) }
        }
        "edit-properties-dups" {
            $path = [string]$Action.Data.Path; $doc = Read-EnvTextDoc $path
            $lastIdx = @{}; for ($i = 0; $i -lt $doc.Lines.Count; $i++) { $t = ([string]$doc.Lines[$i]).Trim(); if ($t -and -not $t.StartsWith("#") -and -not $t.StartsWith("!")) { $eq = $t.IndexOf("="); if ($eq -ge 1) { $lastIdx[$t.Substring(0, $eq).Trim()] = $i } } }
            $outL = New-Object System.Collections.ArrayList; $outE = New-Object System.Collections.ArrayList; $removed = @()
            for ($i = 0; $i -lt $doc.Lines.Count; $i++) {
                $line = [string]$doc.Lines[$i]; $trim = $line.Trim(); $key = ""
                if ($trim -and -not $trim.StartsWith("#") -and -not $trim.StartsWith("!")) { $eq = $trim.IndexOf("="); if ($eq -ge 1) { $key = $trim.Substring(0, $eq).Trim() } }
                if ($key -and $lastIdx.ContainsKey($key) -and ([int]$lastIdx[$key] -ne $i)) { $removed += @{ ruleId = [string]$Action.Data.RuleId; key = $key; line = $trim; lineNo = ($i + 1) }; continue }
                [void]$outL.Add($line); [void]$outE.Add([string]$doc.Endings[$i])
            }
            if ($removed.Count -eq 0) { return }
            $newDoc = @{ Exists = $true; Bom = $doc.Bom; Lines = @($outL.ToArray()); Endings = @($outE.ToArray()); Eol = $doc.Eol }
            $backup = Backup-EnvFile -Path $path -Stamp $stamp -Suffix $suffix; $State.Backups.Add(@{ kind = "file"; source = $path; backup = $backup }) | Out-Null
            Write-EnvTextDoc -Path $path -Doc $newDoc
            $State.Journal.Add(@{ type = "file"; path = $path; backupPath = $backup; created = $false }) | Out-Null
            $State.ExpectedHashes[$path] = Get-EnvFileSha256 $path
            foreach ($r in $removed) { Add-EnvRemoved -State $State -RuleId ([string]$r.ruleId) -Category "harmful" -Path ([string]$Action.Data.Rel) -Bytes ([string]$r.line).Length -BackupPath $backup -Detail ("duplicate key kept-last line " + [string]$r.lineNo + ": " + [string]$r.line) }
        }
        "rewrite-miko-bat" {
            $target = [string]$Action.Data.Path
            if (-not (Test-Path -LiteralPath $target -PathType Leaf)) { return }
            $newContent = [string]$Action.Data.NewContent
            $oldBytes = (Get-Item -LiteralPath $target).Length
            $backup = Backup-EnvFile -Path $target -Stamp $stamp -Suffix $suffix
            $State.Backups.Add(@{ kind = 'file'; source = $target; backup = $backup }) | Out-Null
            [System.IO.File]::WriteAllText($target, $newContent, [System.Text.Encoding]::Default)
            $State.Journal.Add(@{ type = 'file'; path = $target; backupPath = $backup; created = $false }) | Out-Null
            $State.ExpectedHashes[$target] = Get-EnvFileSha256 $target
            Add-EnvRemoved -State $State -RuleId ([string]$Action.RuleId) -Category 'deprecated' -Path ([string]$Action.Data.Rel) -Bytes ([long]$oldBytes) -BackupPath $backup -Detail 'legacy Miko_Rouge.bat backed up and rewritten to GalaxyKernelLauncher.exe'
        }
        "restore-miko-bat" {
            $target = [string]$Action.Data.Path; $backupPath = [string]$Action.Data.Backup
            if ((-not (Test-Path -LiteralPath $target -PathType Leaf)) -or (-not (Test-Path -LiteralPath $backupPath -PathType Leaf))) { throw "MIKO_BAT_IO_MISSING" }
            if (-not (Test-EnvMikoBatStarCoreRewritten $target)) { throw "MIKO_BAT_SIGNATURE_MISMATCH" }; if ($Action.Data.ExpectedSha256 -and ((Get-EnvFileSha256 $target) -ne [string]$Action.Data.ExpectedSha256)) { throw "MIKO_BAT_CHANGED" }
            $txnBackup = Join-Path $TxnDir 'restore-miko-bat.previous.bat'
            Move-Item -LiteralPath $target -Destination $txnBackup -Force; $State.Journal.Add(@{ type = 'file-swap'; path = $target; backupPath = $txnBackup }) | Out-Null
            Copy-Item -LiteralPath $backupPath -Destination $target -Force
            $oldBytes = (Get-Item -LiteralPath $txnBackup).Length; $State.ExpectedHashes[$target] = Get-EnvFileSha256 $target
            Add-EnvRemoved -State $State -RuleId ([string]$Action.RuleId) -Category 'cleanup' -Path ([string]$Action.Data.Rel) -Bytes ([long]$oldBytes) -BackupPath $backupPath -Detail ('restored original from backup ' + [string]$Action.Data.BackupName)
        }
        "edit-enabled-mods" {
            $enabled = Read-EnvEnabledMods -GameRoot $gameRoot
            if (-not $enabled.Exists) { throw "ENABLED_MODS_MISSING_AT_APPLY" }
            $newIds = @($Action.Data.NewIds | ForEach-Object { [string]$_ })
            $backup = Backup-EnvFile -Path $enabled.Path -Stamp $stamp -Suffix $suffix; $State.Backups.Add(@{ kind = "file"; source = $enabled.Path; backup = $backup }) | Out-Null
            Set-EnvEnabledModsRaw -Path $enabled.Path -Ids $newIds -OldRaw ([string]$enabled.Raw)
            $verify = Read-EnvEnabledMods -GameRoot $gameRoot
            if (($verify.Ids -join "|") -ne ($newIds -join "|")) { throw "ENABLED_MODS_VERIFY_FAILED" }
            $State.Journal.Add(@{ type = "file"; path = $enabled.Path; backupPath = $backup; created = $false }) | Out-Null
            $State.ExpectedHashes[$enabled.Path] = Get-EnvFileSha256 $enabled.Path
            $State.ExpectedEnabledIds = @($newIds)
            foreach ($d in @($Action.Data.Disabled)) { $State.Disabled += @{ modId = [string]$d.modId; ruleId = [string]$d.ruleId; group = [string]$d.group; originalIndex = [int]$d.originalIndex; version = [string]$d.version; dir = [string]$d.dir } ; Add-EnvRemoved -State $State -RuleId ([string]$d.ruleId) -Category "overlap" -Path "mods/enabled_mods.json" -Bytes 0 -BackupPath $backup -Detail ("auto-disabled mod " + [string]$d.modId) }
            foreach ($x in @($Action.Data.Restored)) { $State.Restored += [string]$x }
        }
        "cleanup-move" {
            $src = [string]$Action.Data.Source; $label = [string]$Action.Data.Label
            if (-not (Test-Path -LiteralPath $src)) { [void]$State.Skipped.Add(@{ ruleId = [string]$Action.RuleId; path = [string]$Action.Data.SourceRel; reason = "ALREADY_GONE" }); return }
            $backupDir = Join-Path (Join-Path $gameRoot $manifest.paths.compatBackups) ($stamp + "-compat")
            if (-not (Test-Path -LiteralPath $backupDir)) { New-Item -ItemType Directory -Force -Path $backupDir | Out-Null }
            $dest = Join-Path $backupDir $label
            $bytes = 0
            if (Test-Path -LiteralPath $src -PathType Leaf) { $bytes = (Get-Item -LiteralPath $src).Length } else { $bytes = (Get-ChildItem -LiteralPath $src -Recurse -File -ErrorAction SilentlyContinue | Measure-Object -Property Length -Sum).Sum }
            Move-Item -LiteralPath $src -Destination $dest -Force
            $State.Journal.Add(@{ type = "move"; from = $src; to = $dest }) | Out-Null
            $State.Backups.Add(@{ kind = "dir"; source = $src; backup = $dest }) | Out-Null
            Add-EnvRemoved -State $State -RuleId ([string]$Action.Data.RuleId) -Category ([string]$Action.Data.Category) -Path ([string]$Action.Data.SourceRel) -Bytes ([long]$bytes) -BackupPath $dest -Detail "moved to compat backup"
        }
        "remove-path" {
            $src = [string]$Action.Data.Source; $rel = [string]$Action.Data.Rel; $purge = [bool]$Context.PurgeUserConfig
            if (-not (Test-Path -LiteralPath $src)) { return }
            $backupDir = Join-Path (Join-Path $gameRoot $manifest.paths.compatBackups) ($stamp + '-compat')
            $dest = Join-Path (Join-Path $backupDir 'uninstall') ($rel.Replace('/', '\'))
            $parent = Split-Path -Parent $dest; if ($parent -and -not (Test-Path -LiteralPath $parent)) { New-Item -ItemType Directory -Force -Path $parent | Out-Null }
            if (Test-Path -LiteralPath $src -PathType Container) {
                if ((-not $purge) -and ($rel -eq 'fr-resource-cache')) { [void]$State.Kept.Add(@{ path = $rel; reason = 'user-config-preserved' }); return }
                $bytes = 0; foreach ($f in @(Get-ChildItem -LiteralPath $src -Recurse -File -ErrorAction SilentlyContinue)) { $inner = $f.FullName.Substring($src.TrimEnd([char]92, [char]47).Length + 1); if ($purge -or (-not (Test-EnvPreserveExisting $inner))) { $bytes += $f.Length } }
                Move-Item -LiteralPath $src -Destination $dest -Force
                $j = @{ type = 'move'; from = $src; to = $dest; allowSource = $false }
                $State.Journal.Add($j) | Out-Null
                $preserved = 0
                if (-not $purge) {
                    $destBase = $dest.TrimEnd([char]92, [char]47)
                    foreach ($f in @(Get-ChildItem -LiteralPath $dest -Recurse -File -ErrorAction SilentlyContinue)) {
                        $inner = $f.FullName.Substring($destBase.Length + 1)
                        if (-not (Test-EnvPreserveExisting $inner)) { continue }
                        $out = Join-Path $src $inner; $od = Split-Path -Parent $out
                        if ($od -and -not (Test-Path -LiteralPath $od)) { New-Item -ItemType Directory -Force -Path $od | Out-Null }
                        Copy-Item -LiteralPath $f.FullName -Destination $out -Force
                        $preserved++
                    }
                    if ($preserved -gt 0) { $j['allowSource'] = $true; [void]$State.Kept.Add(@{ path = $rel; reason = 'user-config-preserved' }) }
                }
                $detail = 'uninstall removed to compat backup'; if ($preserved -gt 0) { $detail = $detail + ' (user-config preserved files=' + $preserved + ')' }
                Add-EnvRemoved -State $State -RuleId ([string]$Action.Data.RuleId) -Category 'cleanup' -Path $rel -Bytes ([long]$bytes) -BackupPath $dest -Detail $detail
            } else {
                $bytes = (Get-Item -LiteralPath $src).Length
                Move-Item -LiteralPath $src -Destination $dest -Force
                $State.Journal.Add(@{ type = 'move'; from = $src; to = $dest; allowSource = $false }) | Out-Null
                Add-EnvRemoved -State $State -RuleId ([string]$Action.Data.RuleId) -Category 'cleanup' -Path $rel -Bytes ([long]$bytes) -BackupPath $dest -Detail 'uninstall removed to compat backup'
            }
        }
        "patch-jar" {
            $State.Journal.Add(@{ type = "external"; name = "patch-jar"; gameRoot = [string]$Action.Data.GameRoot }) | Out-Null
            [void](Invoke-EnvExternalConverter -Data $Action.Data -ActionName "patch")
            $obfPath = Join-Path $gameRoot "starsector-core\starfarer_obf.jar"
            $stPath = Join-Path $gameRoot ([string]$Context.ManifestInfo.Manifest.jar.stateFile).Replace("/", "\")
            $stObj = New-EnvJarStateObject -Context $Context -ObfPath $obfPath -Stamp $stamp
            Write-EnvJsonAtomic -Path $stPath -Value $stObj
            $State.ExpectedHashes[$stPath] = Get-EnvFileSha256 $stPath
        }
        "repatch-jar" {
            $State.Journal.Add(@{ type = "external"; name = "repatch-jar"; gameRoot = [string]$Action.Data.GameRoot }) | Out-Null
            [void](Invoke-EnvExternalConverter -Data $Action.Data -ActionName "restore")
            [void](Invoke-EnvExternalConverter -Data $Action.Data -ActionName "patch")
            $obfPath = Join-Path $gameRoot "starsector-core\starfarer_obf.jar"
            $stPath = Join-Path $gameRoot ([string]$Context.ManifestInfo.Manifest.jar.stateFile).Replace("/", "\")
            $stObj = New-EnvJarStateObject -Context $Context -ObfPath $obfPath -Stamp $stamp
            Write-EnvJsonAtomic -Path $stPath -Value $stObj
            $State.ExpectedHashes[$stPath] = Get-EnvFileSha256 $stPath
        }
        "restore-jar" {
            $State.Journal.Add(@{ type = "external"; name = "restore-jar"; gameRoot = [string]$Action.Data.GameRoot }) | Out-Null
            [void](Invoke-EnvExternalConverter -Data $Action.Data -ActionName "restore")
            $stPath2 = Join-Path $gameRoot ([string]$Context.ManifestInfo.Manifest.jar.stateFile).Replace("/", "\")
            if (Test-Path -LiteralPath $stPath2) { Remove-Item -LiteralPath $stPath2 -Force }
        }
        "inject-frfix" {
            $jarPath = [string]$Action.Data.JarPath
            if (-not $jarPath) { $jarPath = Join-Path $gameRoot "starsector-core\starfarer_obf.jar" }
            $statePath = [string]$Action.Data.StatePath
            if (-not $statePath) { $statePath = Join-Path $gameRoot ([string]$manifest.jar.stateFile).Replace("/", "\") }
            $asset = [string]$Action.Data.Asset
            if (-not $asset -or -not (Test-Path -LiteralPath $asset -PathType Leaf)) { throw "FRFIX_ASSET_MISSING" }
            $assetSha = Get-EnvFileSha256 $asset
            if ($Action.Data.AssetSha256 -and ($assetSha -ne [string]$Action.Data.AssetSha256)) { throw "FRFIX_ASSET_CHANGED" }
            if (-not (Test-Path -LiteralPath $jarPath -PathType Leaf)) { throw "FRFIX_JAR_MISSING" }
            if (Test-EnvJarHasEntry -JarPath $jarPath -EntryName "frfix/CsvFix.class") { return }
            $jarBackup = Backup-EnvFile -Path $jarPath -Stamp $stamp -Suffix $suffix
            $State.Backups.Add(@{ kind = "file"; source = $jarPath; backup = $jarBackup }) | Out-Null
            $State.Journal.Add(@{ type = "file"; path = $jarPath; backupPath = $jarBackup; created = $false }) | Out-Null
            $stateExisted = Test-Path -LiteralPath $statePath -PathType Leaf
            if ($stateExisted) {
                $stateBackup = Backup-EnvFile -Path $statePath -Stamp $stamp -Suffix $suffix
                $State.Backups.Add(@{ kind = "file"; source = $statePath; backup = $stateBackup }) | Out-Null
                $State.Journal.Add(@{ type = "file"; path = $statePath; backupPath = $stateBackup; created = $false }) | Out-Null
            } else {
                $State.Journal.Add(@{ type = "file"; path = $statePath; backupPath = ""; created = $true }) | Out-Null
            }
            Initialize-EnvZipAssembly
            $zip = [System.IO.Compression.ZipFile]::Open($jarPath, [System.IO.Compression.ZipArchiveMode]::Update)
            try {
                $existsEntry = $false
                foreach ($entry in $zip.Entries) { if ([string]$entry.FullName -eq "frfix/CsvFix.class") { $existsEntry = $true; break } }
                if (-not $existsEntry) { [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $asset, "frfix/CsvFix.class") }
            } finally { $zip.Dispose() }
            $entrySha = Get-EnvJarEntrySha256 -JarPath $jarPath -EntryName "frfix/CsvFix.class"
            if (-not $entrySha -or ($entrySha -ne $assetSha)) { throw ("FRFIX_INJECT_VERIFY_FAILED asset=" + $assetSha + " entry=" + $entrySha) }
            $newJarSha = Get-EnvFileSha256 $jarPath
            $stObj = New-EnvJarStateObject -Context $Context -ObfPath $jarPath -Stamp $stamp
            Write-EnvJsonAtomic -Path $statePath -Value $stObj
            $State.ExpectedHashes[$jarPath] = $newJarSha
            $State.ExpectedHashes[$statePath] = Get-EnvFileSha256 $statePath
            $State.ExpectedExists += $jarPath
            $State.ExpectedExists += $statePath
        }
        "repair-font-dds" {
            $metaPath = [string]$Action.Data.MetadataPath
            if (-not $metaPath) { $metaPath = Join-Path $gameRoot "mods\DDSCache\starsector-core\dds_metadata.json" }
            if (-not (Test-Path -LiteralPath $metaPath -PathType Leaf)) { return }
            $metaSha = Get-EnvFileSha256 $metaPath
            if ($Action.Data.MetadataSha256 -and ($metaSha -ne [string]$Action.Data.MetadataSha256)) { throw "FONT_METADATA_CHANGED" }
            $fi = Get-EnvFontDdsStaleEntries -GameRoot $gameRoot
            if ([int]$fi.StaleCount -eq 0) { return }
            $entries = @(Read-EnvJson $metaPath)
            $backupDir = Join-Path (Join-Path $gameRoot $manifest.paths.compatBackups) ($stamp + "-compat")
            $metaBackup = Backup-EnvFile -Path $metaPath -Stamp $stamp -Suffix $suffix
            $State.Backups.Add(@{ kind = "file"; source = $metaPath; backup = $metaBackup }) | Out-Null
            $State.Journal.Add(@{ type = "file"; path = $metaPath; backupPath = $metaBackup; created = $false }) | Out-Null
            $staleIdx = @{}
            foreach ($s in @($fi.Stale)) {
                $staleIdx[[int]$s.Index] = $true
                if ($s.DdsPath -and (Test-Path -LiteralPath ([string]$s.DdsPath) -PathType Leaf)) {
                    $ddsDir = Join-Path $backupDir "font-dds"
                    if (-not (Test-Path -LiteralPath $ddsDir)) { New-Item -ItemType Directory -Force -Path $ddsDir | Out-Null }
                    $dest = Join-Path $ddsDir ([string]$s.Index + "-" + (Split-Path -Leaf ([string]$s.DdsPath)))
                    Move-Item -LiteralPath ([string]$s.DdsPath) -Destination $dest -Force
                    $State.Journal.Add(@{ type = "move"; from = [string]$s.DdsPath; to = $dest }) | Out-Null
                    $State.Backups.Add(@{ kind = "file"; source = [string]$s.DdsPath; backup = $dest }) | Out-Null
                }
            }
            $newEntries = New-Object System.Collections.ArrayList
            for ($i = 0; $i -lt $entries.Count; $i++) { if (-not $staleIdx.ContainsKey($i)) { [void]$newEntries.Add($entries[$i]) } }
            $newJson = (ConvertTo-EnvJson -Value @($newEntries.ToArray())) + [Environment]::NewLine
            Write-EnvTextAtomic -Path $metaPath -Text $newJson -Bom $false
            $State.ExpectedHashes[$metaPath] = Get-EnvFileSha256 $metaPath
            $after = Get-EnvFontDdsStaleEntries -GameRoot $gameRoot
            if ([int]$after.StaleCount -ne 0) { throw ("FONT_DDS_VERIFY_FAILED stale=" + [int]$after.StaleCount) }
        }
        default { throw ("ENV_ACTION_UNKNOWN " + $Action.Kind) }
    }
}

function Backup-EnvFile([string]$Path, [string]$Stamp, [string]$Suffix) {
    $backup = Get-EnvBackupPath -Path $Path -Stamp $Stamp -Suffix $Suffix
    $n = 2
    while (Test-Path -LiteralPath $backup) { $backup = (Get-EnvBackupPath -Path $Path -Stamp $Stamp -Suffix $Suffix) + '-' + $n; $n++ }
    Copy-Item -LiteralPath $Path -Destination $backup -Force
    return $backup
}

function Setup-FrCopy([hashtable]$State, [string]$Extract, [string]$Target, [string]$Stamp, [string]$Suffix) {
    if (-not (Test-Path -LiteralPath $Target)) { New-Item -ItemType Directory -Force -Path $Target | Out-Null; $State.Journal.Add(@{ type = "dir"; path = $Target }) | Out-Null }
    $baseLen = $Extract.TrimEnd([char]92, [char]47).Length + 1
    foreach ($f in @(Get-ChildItem -LiteralPath $Extract -Recurse -File)) {
        $rel = $f.FullName.Substring($baseLen); $dest = Join-Path $Target $rel; $dir = Split-Path -Parent $dest
        if ($dir -and -not (Test-Path -LiteralPath $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
        if (Test-Path -LiteralPath $dest -PathType Leaf) {
            if ((Get-EnvFileSha256 $dest) -eq (Get-EnvFileSha256 $f.FullName)) { continue }
            $backup = Backup-EnvFile -Path $dest -Stamp $Stamp -Suffix $Suffix; $State.Backups.Add(@{ kind = "file"; source = $dest; backup = $backup }) | Out-Null
            Copy-Item -LiteralPath $f.FullName -Destination $dest -Force
            $State.Journal.Add(@{ type = "file"; path = $dest; backupPath = $backup; created = $false }) | Out-Null
        } else {
            Copy-Item -LiteralPath $f.FullName -Destination $dest -Force
            $State.Journal.Add(@{ type = "file"; path = $dest; backupPath = ""; created = $true }) | Out-Null
        }
        $State.ExpectedHashes[$dest] = Get-EnvFileSha256 $dest
    }
}

function Invoke-EnvRollback([hashtable]$Context, [hashtable]$Plan, [hashtable]$State, [string]$TxnDir) {
    $errors = @(); $rolled = 0
    $journal = @($State.Journal)
    for ($i = $journal.Count - 1; $i -ge 0; $i--) {
        $j = $journal[$i]
        try {
            switch ($j.type) {
                "file" {
                    if ($j.created) { if (Test-Path -LiteralPath ([string]$j.path)) { Remove-Item -LiteralPath ([string]$j.path) -Force } }
                    else {
                        if (-not $j.backupPath -or -not (Test-Path -LiteralPath ([string]$j.backupPath))) { throw ("BACKUP_MISSING " + [string]$j.path) }
                        $parent = Split-Path -Parent ([string]$j.path); if ($parent -and -not (Test-Path -LiteralPath $parent)) { New-Item -ItemType Directory -Force -Path $parent | Out-Null }
                        Copy-Item -LiteralPath ([string]$j.backupPath) -Destination ([string]$j.path) -Force
                        Remove-Item -LiteralPath ([string]$j.backupPath) -Force
                    }
                    $rolled++
                }
                "file-swap" {
                    if (-not $j.backupPath -or -not (Test-Path -LiteralPath ([string]$j.backupPath))) { throw ("BACKUP_MISSING " + [string]$j.path) }
                    $parent = Split-Path -Parent ([string]$j.path); if ($parent -and -not (Test-Path -LiteralPath $parent)) { New-Item -ItemType Directory -Force -Path $parent | Out-Null }
                    if (Test-Path -LiteralPath ([string]$j.path)) { Remove-Item -LiteralPath ([string]$j.path) -Force }; Move-Item -LiteralPath ([string]$j.backupPath) -Destination ([string]$j.path) -Force
                    $rolled++
                }
                "dir" { if (Test-Path -LiteralPath ([string]$j.path)) { Remove-Item -LiteralPath ([string]$j.path) -Recurse -Force -ErrorAction SilentlyContinue }; $rolled++ }
                "moddir" { if (Test-Path -LiteralPath ([string]$j.target)) { Remove-Item -LiteralPath ([string]$j.target) -Recurse -Force }; if ($j.oldPath -and (Test-Path -LiteralPath ([string]$j.oldPath))) { Move-Item -LiteralPath ([string]$j.oldPath) -Destination ([string]$j.target) -Force }; $rolled++ }
                "move" { if (Test-Path -LiteralPath ([string]$j.to)) { $parent = Split-Path -Parent ([string]$j.from); if ($parent -and -not (Test-Path -LiteralPath $parent)) { New-Item -ItemType Directory -Force -Path $parent | Out-Null }; if (Test-Path -LiteralPath ([string]$j.from)) { Remove-Item -LiteralPath ([string]$j.from) -Recurse -Force }; Move-Item -LiteralPath ([string]$j.to) -Destination ([string]$j.from) -Force }; $rolled++ }
                "external" {
                    if ($j.name -eq "patch-jar" -or $j.name -eq "repatch-jar") {
                        try { $data = @{ Script = (Join-Path ([string]$Context.PackageRoot) ([string]$Context.ManifestInfo.Manifest.jar.converterScript).Replace("/", "\")); GameRoot = [string]$j.gameRoot }; [void](Invoke-EnvExternalConverter -Data $data -ActionName "restore") } catch { $errors += ("ROLLBACK_CONVERTER_RESTORE_FAILED: " + $_.Exception.Message) }
                        try { $stPath = Join-Path ([string]$Context.GameRoot) ([string]$Context.ManifestInfo.Manifest.jar.stateFile).Replace("/", "\"); if (Test-Path -LiteralPath $stPath) { Remove-Item -LiteralPath $stPath -Force } } catch { }
                    }
                    $rolled++
                }
            }
        } catch { $errors += ($j.type + ": " + $_.Exception.Message) }
    }
    return @{ Incomplete = ($errors.Count -gt 0); Errors = @($errors); RolledBack = $rolled }
}

function Complete-EnvCommit([hashtable]$Context, [hashtable]$Plan, [hashtable]$State, [string]$TxnDir) {
    $gameRoot = [string]$Context.GameRoot; $manifest = $Context.ManifestInfo.Manifest; $stamp = [string]$Plan.Stamp; $mode = [string]$Plan.Mode
    $totalBytes = 0; foreach ($r in @($State.Removed)) { $totalBytes += [long]$r.bytes }
    $keptAll = @($State.Kept); foreach ($p in @($State.Preserved)) { $keptAll += $p }
    $totals = @{ removed = @($State.Removed).Count; kept = $keptAll.Count; skipped = @($State.Skipped).Count; backupBytes = $totalBytes }
    $removedArr = @($State.Removed); $keptArr = @($keptAll); $skippedArr = @($State.Skipped); $warnArr = @($Plan.Warnings)
    $disabledIds = @(); foreach ($d in @($State.Disabled)) { $disabledIds += [string]$d.modId }
    $restoredIds = @($State.Restored)
    $now = (Get-Date).ToString("o")
    $compat = [ordered]@{ stamp = $stamp; trigger = $mode; source = [string]$Plan.Source; engineVersion = [string]$Plan.EngineVersion; schemaVersion = 1; rulesSha256 = [string]$Plan.RulesSha; dryRun = $false; removed = $removedArr; kept = $keptArr; skipped = $skippedArr; totals = $totals }
    $lastApply = [ordered]@{ schema = 1; schemaVersion = 1; actionSchemaVersion = 1; stamp = $stamp; mode = $mode; source = [string]$Plan.Source; engineVersion = [string]$Plan.EngineVersion; packageVersion = [string]$Plan.PackageVersion; manifestSha256 = [string]$Plan.ManifestSha; rulesSha256 = [string]$Plan.RulesSha; planHash = [string]$Plan.PlanHash; ruleMappings = @($Plan.RuleMappings); modHints = @($Plan.ModHints); invariants = @($Plan.Invariants); ok = $true; noop = $false; actionsCount = @($Plan.Actions).Count; actions = @($Plan.Actions | ForEach-Object { @{ id = [string]$_.Id; kind = [string]$_.Kind; target = [string]$_.TargetRel; status = "applied"; before = [string]$_.Before; after = [string]$_.After; diff = @($_.Diff); requiresConsent = [bool]$_.RequiresConsent; backup = [bool]$_.Backup } }); removedCount = $totals.removed; keptCount = $totals.kept; skippedCount = $totals.skipped; warningsCount = $warnArr.Count; backupRoot = ("starcore-data/backups/" + $stamp + "-compat"); disabled = $disabledIds; restored = $restoredIds; createdAt = $now }
    $envReport = [ordered]@{ schemaVersion = 1; actionSchemaVersion = 1; stamp = $stamp; mode = $mode; source = [string]$Plan.Source; dryRun = $false; exitCode = 0; ok = $true; engineVersion = [string]$Plan.EngineVersion; packageVersion = [string]$Plan.PackageVersion; manifestSha256 = [string]$Plan.ManifestSha; rulesSha256 = [string]$Plan.RulesSha; planHash = [string]$Plan.PlanHash; ruleMappings = @($Plan.RuleMappings); modHints = @($Plan.ModHints); invariants = @($Plan.Invariants); actions = $lastApply.actions; removed = $removedArr; kept = $keptArr; skipped = $skippedArr; totals = $totals; warnings = $warnArr; disabledMods = $disabledIds; restoredMods = $restoredIds; backupRoot = $lastApply.backupRoot; createdAt = $now }
    $logsDir = Join-Path $gameRoot $manifest.paths.logsDir; if (-not (Test-Path -LiteralPath $logsDir)) { New-Item -ItemType Directory -Force -Path $logsDir | Out-Null }
    Write-EnvJsonAtomic -Path (Join-Path $gameRoot $manifest.paths.lastApply) -Value $lastApply
    Write-EnvJsonAtomic -Path (Join-Path $logsDir ("env-" + $stamp + ".json")) -Value $envReport
    Write-EnvJsonAtomic -Path (Join-Path $logsDir ("compat-" + $stamp + ".json")) -Value $compat
    Write-EnvJsonAtomic -Path (Join-Path $gameRoot $manifest.paths.migrationsState) -Value ([ordered]@{ schemaVersion = 1; engineVersion = [string]$Plan.EngineVersion; packageVersion = [string]$Plan.PackageVersion; rulesSha256 = [string]$Plan.RulesSha; lastStamp = $stamp; removedCount = $totals.removed; updatedAt = $now })
    # disabled-mods state
    if (@($State.Disabled).Count -gt 0 -or @($State.Restored).Count -gt 0) {
        $dmPath = Join-Path $gameRoot $manifest.paths.disabledMods; $existing = @(); if (Test-Path -LiteralPath $dmPath) { try { $existing = @(Read-EnvJson $dmPath) } catch { $existing = @() } }
        $keptEntries = @(); foreach ($e in $existing) { if (($restoredIds -notcontains [string]$e.modId) -and ($disabledIds -notcontains [string]$e.modId)) { $keptEntries += $e } }
        foreach ($d in @($State.Disabled)) { $keptEntries += @{ modId = [string]$d.modId; version = [string]$d.version; dir = [string]$d.dir; ruleId = [string]$d.ruleId; group = [string]$d.group; originalIndex = [int]$d.originalIndex; stamp = $stamp; backup = ("starcore-data/backups/" + $stamp + "-compat") } }
        Write-EnvJsonAtomic -Path $dmPath -Value $keptEntries
    }
    # backup manifest (persist inside compat backup dir if any backups)
    $backupDir = Join-Path (Join-Path $gameRoot $manifest.paths.compatBackups) ($stamp + "-compat")
    if (@($State.Backups).Count -gt 0) { if (-not (Test-Path -LiteralPath $backupDir)) { New-Item -ItemType Directory -Force -Path $backupDir | Out-Null }; Write-EnvJsonAtomic -Path (Join-Path $backupDir "backup-manifest.json") -Value @($State.Backups) }
    # prune per-file backups
    foreach ($p in @($State.ExpectedHashes.Keys)) { [void](Prune-EnvBackups -Path ([string]$p) -Suffix ([string]$manifest.backup.suffix) -Keep ([int]$manifest.backup.keepPerFile)) }
    if (Test-Path -LiteralPath $TxnDir) { Remove-Item -LiteralPath $TxnDir -Recurse -Force -ErrorAction SilentlyContinue }
    $tmpParent = Split-Path -Parent $TxnDir
    if ($tmpParent -and (Test-Path -LiteralPath $tmpParent)) { try { if (@(Get-ChildItem -LiteralPath $tmpParent -Force).Count -eq 0) { Remove-Item -LiteralPath $tmpParent -Force } } catch { } }
    $report = [ordered]@{ schemaVersion = 1; actionSchemaVersion = 1; exitCode = 0; ok = $true; noop = $false; stamp = $stamp; mode = $mode; planHash = [string]$Plan.PlanHash; actions = @($lastApply.actions); removed = $removedArr; kept = $keptArr; skipped = $skippedArr; totals = $totals; warnings = $warnArr; disabledMods = $disabledIds; restoredMods = $restoredIds; backupRoot = $lastApply.backupRoot; lastApplyPath = (Join-Path $gameRoot $manifest.paths.lastApply); envReportPath = (Join-Path $logsDir ("env-" + $stamp + ".json")); compatReportPath = (Join-Path $logsDir ("compat-" + $stamp + ".json")) }
    return $report
}

function Invoke-EnvApply([hashtable]$Context, [hashtable]$Plan) {
    $gameRoot = [string]$Context.GameRoot; $manifest = $Context.ManifestInfo.Manifest; $stamp = [string]$Plan.Stamp
    if (@($Plan.Blockers).Count -gt 0) { $b = $Plan.Blockers[0]; return @{ ExitCode = [int]$b.exit; Ok = $false; Blockers = @($Plan.Blockers); Error = [string]$b.message } }
    $tmpDir = Join-Path $gameRoot $manifest.paths.tmpDir
    $lockPath = Join-Path $gameRoot $manifest.paths.lock
    $lockAlive = $false; if (Test-Path -LiteralPath $lockPath) { try { $li0 = Read-EnvJson $lockPath; if ($li0.pid -and (Get-Process -Id ([int]$li0.pid) -ErrorAction SilentlyContinue)) { $lockAlive = $true } } catch { } }
    if ($lockAlive) { return @{ ExitCode = 20; Ok = $false; Error = "LOCKED"; Report = [ordered]@{ exitCode = 20; ok = $false; blockers = @(@{ code = "LOCKED"; message = "env lock held by another process"; exit = 20 }); error = "LOCKED"; mode = [string]$Plan.Mode; stamp = $stamp } } }
    $staleInfo = Get-EnvStaleTxnInfo -GameRoot $gameRoot -Manifest $manifest
    if (@($staleInfo.Dirs).Count -gt 0) {
        $rec = Invoke-EnvStaleRecovery -Context $Context -DryRunOnly $false
        if ([int]$rec.Failed -gt 0) {
            $msg = "STALE_TXN_RECOVERY_FAILED errors=" + (@($rec.Errors) -join "; ")
            $report = [ordered]@{ exitCode = 12; ok = $false; noop = $false; stamp = $stamp; mode = [string]$Plan.Mode; planHash = [string]$Plan.PlanHash; error = $msg; blockers = @(@{ code = "STALE_TXN_RECOVERY_FAILED"; message = $msg; exit = 12 }); staleDirs = @($rec.Dirs); warnings = @() }
            return @{ ExitCode = 12; Ok = $false; Noop = $false; Report = $report; StaleFailed = $true }
        }
        if ([int]$rec.Recovered -gt 0) { $Plan.Warnings = @($Plan.Warnings) + @("STALE_TXN recovered=" + [int]$rec.Recovered) }
    }
    if (@($Plan.Actions).Count -eq 0) { return @{ ExitCode = 0; Ok = $true; Noop = $true; Report = [ordered]@{ schemaVersion = 1; actionSchemaVersion = 1; exitCode = 0; ok = $true; noop = $true; stamp = $stamp; mode = [string]$Plan.Mode; source = [string]$Plan.Source; planHash = [string]$Plan.PlanHash; ruleMappings = @($Plan.RuleMappings); modHints = @($Plan.ModHints); invariants = @($Plan.Invariants); actions = @(); removed = @(); kept = @($Plan.Kept); skipped = @($Plan.Skipped); totals = @{ removed = 0; kept = @($Plan.Kept).Count; skipped = @($Plan.Skipped).Count; backupBytes = 0 }; warnings = @($Plan.Warnings); disabledMods = @(); restoredMods = @() } } }
    if (-not (Test-Path -LiteralPath $tmpDir)) { New-Item -ItemType Directory -Force -Path $tmpDir | Out-Null }
    if (Test-Path -LiteralPath $lockPath) { try { Remove-Item -LiteralPath $lockPath -Force } catch { } }
    $lockText = (ConvertTo-EnvJson ([ordered]@{ pid = $PID; startedAt = (Get-Date).ToString("o"); host = $env:COMPUTERNAME }) -Compress)
    Write-EnvTextAtomic -Path $lockPath -Text $lockText -Bom $false
    $txnDir = Join-Path $tmpDir ("env-" + $stamp); New-Item -ItemType Directory -Force -Path $txnDir | Out-Null
    Write-EnvJsonAtomic -Path (Join-Path $txnDir "plan.json") -Value $Plan
    $stateKept0 = New-Object System.Collections.ArrayList; foreach ($k0 in @($Plan.Kept)) { [void]$stateKept0.Add($k0) }
    $state = @{ Journal = (New-Object System.Collections.ArrayList); Backups = (New-Object System.Collections.ArrayList); ExpectedHashes = @{}; PreservedHashes = @{}; PreservedRel = @{}; Preserved = (New-Object System.Collections.ArrayList); CreatedDirs = @{}; GameRoot = $gameRoot; Removed = @(); Kept = $stateKept0; Skipped = @($Plan.Skipped); Warnings = @($Plan.Warnings); Disabled = @(); Restored = @(); ExpectedExists = @(); ExpectedEnabledIds = $null }
    Write-EnvJsonAtomic -Path (Join-Path $txnDir "journal.json") -Value @{ Journal = @(); GameRoot = $gameRoot; Stamp = $stamp }
    $written = 0
    try {
        for ($i = 0; $i -lt @($Plan.Actions).Count; $i++) {
            if ([int]$Context.TestFailAfter -ge 0 -and $i -eq [int]$Context.TestFailAfter) { throw ("INJECTED_TEST_FAILURE at action index " + $i) }
            Invoke-EnvAction -Context $Context -Plan $Plan -State $state -Action $Plan.Actions[$i] -TxnDir $txnDir -Index $i
            $written++
            Write-EnvJsonAtomic -Path (Join-Path $txnDir "journal.json") -Value @{ Journal = @($state.Journal); GameRoot = $gameRoot; Stamp = $stamp }
            if ([int]$Context.TestAbortAfter -ge 0 -and $i -eq [int]$Context.TestAbortAfter) { [Environment]::Exit(99) }
        }
        Test-EnvPostState -Context $Context -Plan $Plan -State $state
        $report = Complete-EnvCommit -Context $Context -Plan $Plan -State $state -TxnDir $txnDir
        try { if (Test-Path -LiteralPath $txnDir) { Remove-Item -LiteralPath $txnDir -Recurse -Force } } catch { }
        return @{ ExitCode = 0; Ok = $true; Noop = $false; Report = $report }
    } catch {
        $err = $_.Exception.Message
        $rb = Invoke-EnvRollback -Context $Context -Plan $Plan -State $state -TxnDir $txnDir
        $code = 11; if ($rb.Incomplete) { $code = 12 }
        if (-not $rb.Incomplete) { try { if (Test-Path -LiteralPath $txnDir) { Remove-Item -LiteralPath $txnDir -Recurse -Force } } catch { } }
        $report = [ordered]@{ schemaVersion = 1; actionSchemaVersion = 1; exitCode = $code; ok = $false; noop = $false; stamp = $stamp; mode = [string]$Plan.Mode; planHash = [string]$Plan.PlanHash; error = $err; rolledBack = (-not $rb.Incomplete); rolledBackActions = $rb.RolledBack; rollbackErrors = @($rb.Errors); txnDir = $txnDir; removed = @($state.Removed); kept = @($state.Kept); skipped = @($state.Skipped); totals = @{ removed = @($state.Removed).Count; kept = @($state.Kept).Count; skipped = @($state.Skipped).Count; backupBytes = 0 }; warnings = @($state.Warnings) }
        try { $logsDir = Join-Path $gameRoot $manifest.paths.logsDir; if (-not (Test-Path -LiteralPath $logsDir)) { New-Item -ItemType Directory -Force -Path $logsDir | Out-Null }; Write-EnvJsonAtomic -Path (Join-Path $logsDir ("env-" + $stamp + "-failed.json")) -Value $report } catch { }
        return @{ ExitCode = $code; Ok = $false; Noop = $false; Report = $report; RolledBack = (-not $rb.Incomplete) }
    } finally {
        try { if (Test-Path -LiteralPath $lockPath) { Remove-Item -LiteralPath $lockPath -Force } } catch { }
        try { if (Test-Path -LiteralPath $tmpDir) { if (@(Get-ChildItem -LiteralPath $tmpDir -Force).Count -eq 0) { Remove-Item -LiteralPath $tmpDir -Force } } } catch { }
    }
}

Export-ModuleMember -Function *
