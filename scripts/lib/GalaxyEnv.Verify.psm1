#requires -Version 5.1
# GalaxyEnv.Verify.psm1 - post-apply invariants and stale transaction detection/recovery.
Set-StrictMode -Off

function Test-EnvPostState([hashtable]$Context, [hashtable]$Plan, [hashtable]$State) {
    $gameRoot = [string]$Context.GameRoot; $manifest = $Context.ManifestInfo.Manifest
    $savesNow = Get-EnvTreeState -Path (Join-Path $gameRoot "saves")
    if ($savesNow.Hash -ne $Plan.SavesState.Hash -or $savesNow.Count -ne $Plan.SavesState.Count) { throw "VERIFY_SAVES_CHANGED" }
    foreach ($h in @($State.ExpectedHashes.Keys)) { if ((Get-EnvFileSha256 ([string]$h)) -ne [string]$State.ExpectedHashes[$h]) { throw ("VERIFY_HASH_MISMATCH " + $h) } }
    foreach ($ph in @($State.PreservedHashes.Keys)) { if ((Get-EnvFileSha256 ([string]$ph)) -ne [string]$State.PreservedHashes[$ph]) { throw ("VERIFY_PRESERVED_CONFIG_CHANGED " + $ph) } }
    if ($null -ne $State.ExpectedEnabledIds) { $en = Read-EnvEnabledMods -GameRoot $gameRoot; if (($en.Ids -join "|") -ne (@($State.ExpectedEnabledIds) -join "|")) { throw "VERIFY_ENABLED_MODS_MISMATCH" } }
    foreach ($ex in @($State.ExpectedExists)) { if (-not (Test-Path -LiteralPath ([string]$ex))) { throw ("VERIFY_TARGET_MISSING " + $ex) } }
    foreach ($a in @($Plan.Actions)) {
        if ($a.Kind -eq "inject-frfix") {
            $jarPath = [string]$a.Data.JarPath; if (-not $jarPath) { $jarPath = Join-Path $gameRoot "starsector-core\starfarer_obf.jar" }
            if (-not (Test-EnvJarHasEntry -JarPath $jarPath -EntryName "frfix/CsvFix.class")) { throw "VERIFY_FRFFIX_CLASS_MISSING" }
            $stPath = [string]$a.Data.StatePath; if (-not $stPath) { $stPath = Join-Path $gameRoot ([string]$manifest.jar.stateFile).Replace("/", "\") }
            try { $stObj = Read-EnvJson $stPath } catch { throw ("VERIFY_FRFFIX_STATE_INVALID " + $_.Exception.Message) }
            if ([string]$stObj.jarSha256 -ne (Get-EnvFileSha256 $jarPath)) { throw "VERIFY_FRFFIX_STATE_MISMATCH" }
        }
        if ($a.Kind -eq "repair-font-dds") {
            $fi = Get-EnvFontDdsStaleEntries -GameRoot $gameRoot
            if ([int]$fi.StaleCount -gt 0) { throw ("VERIFY_FONT_DDS_STALE " + [int]$fi.StaleCount) }
        }
    }
    foreach ($j in @($State.Journal)) {
        if ($j.type -eq "move") { if ((-not $j.allowSource) -and (Test-Path -LiteralPath ([string]$j.from))) { throw ("VERIFY_MOVE_SOURCE_STILL_EXISTS " + $j.from) }; if (-not (Test-Path -LiteralPath ([string]$j.to))) { throw ("VERIFY_MOVE_BACKUP_MISSING " + $j.to) } }
    }
    # ---- B3 global invariants ----
    $coreDir = Join-Path $gameRoot "starsector-core"
    $coreNow = Get-EnvFileHashMap $coreDir; $coreOld = $Plan.StarsectorCoreState; if ($null -eq $coreOld) { $coreOld = @{} }
    $coreAllow = '^(starfarer_obf\.jar.*|fr\.jar.*|fr-resource-cache-agent\.jar.*|fr\.version\.txt.*|fr\.vmparams.*|fr\.exe|fr\.bat|fr\.readme\.txt|fr\.noterminal\.bat|FR_SS\.ico|galaxy-agent\.log|.*\.bak-galaxykernel-.*)$'
    foreach ($rel in @($coreOld.Keys)) { $ok = ($coreNow.ContainsKey($rel) -and ($coreNow[$rel] -eq $coreOld[$rel])); if ((-not $ok) -and ($rel -notmatch $coreAllow)) { throw ("VERIFY_STARSECTOR_CORE_CHANGED " + $rel) } }
    foreach ($rel in @($coreNow.Keys)) { if ((-not $coreOld.ContainsKey($rel)) -and ($rel -notmatch $coreAllow)) { throw ("VERIFY_STARSECTOR_CORE_UNEXPECTED " + $rel) } }
    $sdDir = Join-Path $gameRoot "starcore-data"
    $sdNow = Get-EnvFileHashMap $sdDir; $sdOld = $Plan.StarcoreDataState; if ($null -eq $sdOld) { $sdOld = @{} }
    $sdManaged = '^(env/|logs/|backups/|migrations-state\.json$|disabled-mods\.json$|cache-prev/)'
    foreach ($rel in @($sdOld.Keys)) {
        $full = Join-Path $sdDir $rel.Replace("/", [string][char]92)
        if (-not $sdNow.ContainsKey($rel)) {
            $movedOk = $false; $fullNorm = $full.TrimEnd([char]92).ToLowerInvariant()
            foreach ($j in @($State.Journal)) {
                if ($j.type -ne "move") { continue }
                $frm = ([string]$j.from).TrimEnd([char]92); $to = [string]$j.to; $frmLow = $frm.ToLowerInvariant()
                if ($fullNorm -eq $frmLow -or $fullNorm.StartsWith($frmLow + [string][char]92)) { $tail = $fullNorm.Substring($frmLow.Length).TrimStart([char]92); $dest = $to; if ($tail) { $dest = Join-Path $to $tail }; if (Test-Path -LiteralPath $dest) { $movedOk = $true; break } }
            }
            if (-not $movedOk) { throw ("VERIFY_STARCORE_DATA_LOST " + $rel) }
        } elseif ($sdNow[$rel] -ne $sdOld[$rel]) { if ($rel -notmatch $sdManaged) { throw ("VERIFY_STARCORE_DATA_CHANGED " + $rel) } }
    }
    $wl = @($Plan.ProbeWhitelist)
    foreach ($pf in @(Get-ChildItem -LiteralPath $gameRoot -Recurse -File -Force -ErrorAction SilentlyContinue | Where-Object { $_.Name -like ".gk-preflight-*" -or $_.Name -like ".gk-wtest-*" -or $_.Name -like ".gk-write-probe-*" })) {
        $prel = $pf.FullName.Substring($gameRoot.TrimEnd([char]92, [char]47).Length + 1).Replace([string][char]92, "/")
        if ($prel -match '^(starcore-data/backups/|\.galaxy-kernel-tmp/)') { continue }
        $allowed = $false; foreach ($w in $wl) { if ($prel -eq [string]$w -or $prel.StartsWith([string]$w + [string][char]47)) { $allowed = $true } }
        if (-not $allowed) { throw ("VERIFY_PROBE_FILES_LEFT " + $prel) }
    }
}

function Get-EnvStaleTxnInfo([string]$GameRoot, [object]$Manifest) {
    $lockPath = Join-Path $GameRoot ([string]$Manifest.paths.lock)
    if (Test-Path -LiteralPath $lockPath) {
        $alive = $false; try { $li = Read-EnvJson $lockPath; if ($li.pid -and (Get-Process -Id ([int]$li.pid) -ErrorAction SilentlyContinue)) { $alive = $true } } catch { }
        if ($alive) { return @{ Active = $true; Dirs = @() } }
    }
    $tmpDir = Join-Path $GameRoot ([string]$Manifest.paths.tmpDir)
    $dirs = @(); if (Test-Path -LiteralPath $tmpDir -PathType Container) { $dirs = @(Get-ChildItem -LiteralPath $tmpDir -Directory -ErrorAction SilentlyContinue | Where-Object { $_.Name -like "env-*" } | Sort-Object Name | ForEach-Object { $_.FullName }) }
    return @{ Active = $false; Dirs = $dirs }
}

function Invoke-EnvStaleRecovery([hashtable]$Context, [bool]$DryRunOnly = $false) {
    $gameRoot = [string]$Context.GameRoot; $manifest = $Context.ManifestInfo.Manifest
    $info = Get-EnvStaleTxnInfo -GameRoot $gameRoot -Manifest $manifest
    if ($info.Active) { return @{ Active = $true; Found = 0; Recovered = 0; Failed = 0; Errors = @("ACTIVE_LOCK"); Dirs = @() } }
    $dirs = @($info.Dirs); $errors = @(); $recovered = 0; $failed = 0
    foreach ($d in $dirs) {
        if ($DryRunOnly) { continue }
        $jpath = Join-Path $d "journal.json"
        if (-not (Test-Path -LiteralPath $jpath)) { try { Remove-Item -LiteralPath $d -Recurse -Force; $recovered++ } catch { $failed++; $errors += ("STALE_TXN_REMOVE_FAILED " + $d + ": " + $_.Exception.Message) }; continue }
        try {
            $stRaw = Read-EnvJson $jpath
            $st = @{ Journal = @($stRaw.Journal); GameRoot = $gameRoot }
            if (@($st.Journal).Count -gt 0) {
                $planStub = @{ Stamp = (Split-Path -Leaf $d); Mode = "Recovery" }
                $rb = Invoke-EnvRollback -Context $Context -Plan $planStub -State $st -TxnDir $d
                if ($rb.Incomplete) { $failed++; foreach ($er in @($rb.Errors)) { $errors += ("STALE_TXN " + (Split-Path -Leaf $d) + ": " + [string]$er) }; continue }
            }
            Remove-Item -LiteralPath $d -Recurse -Force
            $recovered++
        } catch { $failed++; $errors += ("STALE_TXN_RECOVERY_ERROR " + (Split-Path -Leaf $d) + ": " + $_.Exception.Message) }
    }
    if (-not $DryRunOnly) {
        $lockPath = Join-Path $gameRoot ([string]$manifest.paths.lock)
        if (Test-Path -LiteralPath $lockPath) { try { Remove-Item -LiteralPath $lockPath -Force } catch { } }
        $tmpDir = Join-Path $gameRoot ([string]$manifest.paths.tmpDir)
        if (Test-Path -LiteralPath $tmpDir) { try { if (@(Get-ChildItem -LiteralPath $tmpDir -Force).Count -eq 0) { Remove-Item -LiteralPath $tmpDir -Force } } catch { } }
    }
    return @{ Active = $false; Found = $dirs.Count; Recovered = $recovered; Failed = $failed; Errors = @($errors); Dirs = @($dirs) }
}

Export-ModuleMember -Function *
