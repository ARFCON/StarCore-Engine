#requires -Version 5.1
# GalaxyEnv.Plan.psm1 - read-only environment plan generation.
Set-StrictMode -Off

function New-EnvPlan([hashtable]$Context) {
    $manifest = $Context.ManifestInfo.Manifest
    $gameRoot = $Context.GameRoot; $packageRoot = $Context.PackageRoot
    $mode = $Context.Mode; $uninstall = ($mode -eq "Uninstall")
    $stamp = (Get-Date -Format "yyyyMMdd-HHmmss") + "-" + [Guid]::NewGuid().ToString("N").Substring(0, 6)
    $plan = @{ Stamp = $stamp; Mode = $mode; DryRun = [bool]$Context.DryRun; Actions = @(); Warnings = @(); Blockers = @(); Kept = @(); Skipped = @(); Disabled = @(); Restored = @(); ConsentRequired = @(); Source = $(if ($Context.AfterSelfUpdate) { "selfUpdate" } else { "cli" }); ManifestSha = $Context.ManifestInfo.Sha256; EngineVersion = [string]$manifest.engineVersion; PackageVersion = ""; RulesSha = ""; PlanHash = ""; SavesState = @{ Count = 0; Hash = "EMPTY" }; UninstallAgentIds = @(); PlannedComponents = @(); Migrations = $null; Overlap = $null; EnabledExists = $false; EnabledIds = @(); Invariants = @("saves-unchanged","journal-expected-hashes","no-tmp-after-commit","starsector-core-allowlist-only","starcore-data-no-loss","no-probe-files"); SchemaVersion = 1; ActionSchemaVersion = 1; RuleMappings = @(); ModHints = @(); StarsectorCoreState = @{}; StarcoreDataState = @{}; ProbeWhitelist = @() }
    $actions = New-Object System.Collections.ArrayList
    $warnings = New-Object System.Collections.ArrayList; $blockers = New-Object System.Collections.ArrayList
    $kept = New-Object System.Collections.ArrayList; $skipped = New-Object System.Collections.ArrayList
    $disabled = New-Object System.Collections.ArrayList; $restored = New-Object System.Collections.ArrayList; $consentRequired = New-Object System.Collections.ArrayList
    $uninstallAgentIds = New-Object System.Collections.ArrayList
    if (-not (Test-Path -LiteralPath $gameRoot -PathType Container)) { [void]$blockers.Add(@{ code = "INVALID_GAME_ROOT"; message = ("Game root not found: " + $gameRoot); exit = 10 }); $plan.Blockers = @($blockers.ToArray()); return $plan }
    $gameRoot = (Resolve-Path -LiteralPath $gameRoot).Path
    $packageRoot = (Resolve-Path -LiteralPath $packageRoot).Path
    $Context.GameRoot = $gameRoot; $Context.PackageRoot = $packageRoot
    try { $plan.StarsectorCoreState = Get-EnvFileHashMap (Join-Path $gameRoot 'starsector-core'); $plan.StarcoreDataState = Get-EnvFileHashMap (Join-Path $gameRoot 'starcore-data') } catch { }
    $gameBlock = @(Get-EnvProcessBlock -GameRoot $gameRoot)
    if ($gameBlock.Count -gt 0) { [void]$blockers.Add(@{ code = "GAME_RUNNING"; message = ("game/launcher process is running under game root: " + ($gameBlock -join ",")); exit = 21 }) }
    $lockPath = Join-Path $gameRoot $manifest.paths.lock
    if (Test-Path -LiteralPath $lockPath) {
        $lockAlive = $false; try { $li = Read-EnvJson $lockPath; if ($li.pid -and (Get-Process -Id ([int]$li.pid) -ErrorAction SilentlyContinue)) { $lockAlive = $true } } catch { }
        if ($lockAlive) { [void]$blockers.Add(@{ code = "LOCKED"; message = ("env lock held by pid " + $li.pid); exit = 20 }) }
        else { [void]$warnings.Add("WARN_STALE_LOCK " + (Split-Path -Leaf $lockPath)) }
    }
    # stale transaction detection (read-only report; normal apply recovers before any write)
    try {
        if ([int]$Context.StaleRecovered -gt 0) { [void]$warnings.Add("STALE_TXN recovered=" + [int]$Context.StaleRecovered) }
        $staleInfo = Get-EnvStaleTxnInfo -GameRoot $gameRoot -Manifest $manifest
        if (@($staleInfo.Dirs).Count -gt 0) { [void]$warnings.Add("STALE_TXN pending=" + @($staleInfo.Dirs).Count) }
    } catch { }
    try {
        $modsDir0 = Join-Path $gameRoot "mods"
        if (Test-Path -LiteralPath $modsDir0 -PathType Container) {
            foreach ($bd in @(Get-ChildItem -LiteralPath $modsDir0 -Directory -ErrorAction SilentlyContinue | Where-Object { $_.Name -match "\.bak-" })) {
                [void]$warnings.Add("MOD_BACKUP_DIR_PRESENT mods/" + $bd.Name + " (warn-only, not modified)")
                [void]$kept.Add(@{ path = ("mods/" + $bd.Name); reason = "user-backup-dir" })
            }
        }
    } catch { }
    # rules
    $migrations = $null; $overlap = $null
    try {
        $mPath = Get-EnvRulesFile -PackageRoot $packageRoot -GameRoot $gameRoot -ConfigDir $Context.ConfigDir -Rel ([string]$manifest.compat.rulesFile)
        if (-not $mPath) { throw "MIGRATIONS_RULES_MISSING config/migrations.json" }
        $migrations = Read-EnvJson $mPath
        if ([int]$migrations.schemaVersion -ne 1) { throw ("MIGRATIONS_BAD_SCHEMA " + $migrations.schemaVersion) }
        $ids = @{}; foreach ($r in @($migrations.rules)) { if (-not $r.id -or -not $r.reason -or -not $r.evidence) { throw "MIGRATIONS_RULE_INVALID (missing id/reason/evidence)" }; if ($ids.ContainsKey($r.id)) { throw ("MIGRATIONS_DUP_RULE_ID " + $r.id) }; $ids[$r.id] = $true }
        $plan.RulesSha = Get-EnvFileSha256 $mPath
        $oPath = Get-EnvRulesFile -PackageRoot $packageRoot -GameRoot $gameRoot -ConfigDir $Context.ConfigDir -Rel ([string]$manifest.compat.overlapRulesFile)
        if (-not $oPath) { throw "OVERLAP_RULES_MISSING config/overlap-mod-rules.json" }
        $overlap = Read-EnvJson $oPath
        $oids = @{}; foreach ($r in @($overlap.rules)) { if ($oids.ContainsKey($r.id)) { throw ("OVERLAP_DUP_RULE_ID " + $r.id) }; $oids[$r.id] = $true }
    } catch { [void]$blockers.Add(@{ code = "RULES_INVALID"; message = $_.Exception.Message; exit = 10 }) }
    $plan.Migrations = $migrations; $plan.Overlap = $overlap
    if ($migrations) { try { $plan.RuleMappings = @(Get-EnvRuleMappingList -Migrations $migrations) } catch { } }
    if ($blockers.Count -gt 0) { $plan.Actions = @(); $plan.Blockers = @($blockers.ToArray()); return $plan }
    $pkgVersionFile = Join-Path $packageRoot "config\engine-version.txt"
    if (-not (Test-Path -LiteralPath $pkgVersionFile)) { $pkgVersionFile = Join-Path (Join-Path $packageRoot ($manifest.mod.packageDir.Replace("/", "\"))) ([string]$manifest.mod.versionFile) }
    $packageVersion = ""; if (Test-Path -LiteralPath $pkgVersionFile) { $packageVersion = ([System.IO.File]::ReadAllText($pkgVersionFile)).Trim() }
    $plan.PackageVersion = $packageVersion
    $savesDir = Join-Path $gameRoot "saves"; $plan.SavesState = Get-EnvTreeState -Path $savesDir
    $installed = Get-EnvMods -GameRoot $gameRoot
    $enabled = $null; try { $enabled = Read-EnvEnabledMods -GameRoot $gameRoot; $plan.EnabledExists = $enabled.Exists; $plan.EnabledIds = @($enabled.Ids) } catch { [void]$blockers.Add(@{ code = "ENABLED_MODS_INVALID"; message = $_.Exception.Message; exit = 10 }) }
    try {
        $auditIds = @(); if ($enabled -and $enabled.Exists) { $auditIds = @($enabled.Ids) }
        $maAudit = Get-EnvModAdapterAudit -Context $Context -Migrations $migrations -Installed $installed -EnabledIds $auditIds
        $plan.ModHints = @($maAudit.Hints); foreach ($mw in @($maAudit.Warnings)) { if ($mw) { [void]$warnings.Add([string]$mw) } }
    } catch { [void]$warnings.Add("MOD_ADAPTER_AUDIT_ERROR " + $_.Exception.Message) }
    $plannedComponents = New-Object System.Collections.ArrayList
    $ensureModPlanned = $false; $jdkPlanned = $false
    $javaExe = Join-Path (Join-Path $gameRoot ([string]$manifest.runtime.dir)) "bin\java.exe"
    $javaInfo = Get-EnvJavaInfo -JavaExe $javaExe
    $javaOk = ($javaInfo.Ok -and $javaInfo.Major -ge [int]$manifest.runtime.acceptMinMajor)
    if (-not $uninstall) {
        # ---- ensure-jdk ----
        if (-not $javaOk) {
            $zipCandidates = @((Join-Path $packageRoot ([string]$manifest.runtime.archive)), (Join-Path $gameRoot ([string]$manifest.runtime.archiveName)))
            $zip = ""; foreach ($c in $zipCandidates) { if (Test-Path -LiteralPath $c -PathType Leaf) { $zip = $c; break } }
            $onlineUrls = @(); if ($manifest.runtime.online) { $onlineUrls = @($manifest.runtime.online | Where-Object { $_ }) }
            if ($zip) { [void]$actions.Add(@{ Id = "ensure-jdk"; Kind = "ensure-jdk"; TargetRel = [string]$manifest.runtime.dir; Summary = ("install " + $manifest.runtime.name + " from " + (Split-Path -Leaf $zip)); Owned = $true; Reversible = $true; RuleId = ""; Data = @{ Zip = $zip; Source = "bundled"; TargetDir = $javaExe; DirName = [string]$manifest.runtime.dir; AcceptMinMajor = [int]$manifest.runtime.acceptMinMajor } }); $jdkPlanned = $true }
            elseif ($onlineUrls.Count -gt 0) { [void]$actions.Add(@{ Id = "ensure-jdk"; Kind = "ensure-jdk"; TargetRel = [string]$manifest.runtime.dir; Summary = ("install " + $manifest.runtime.name + " from online (sha256 verified)"); Owned = $true; Reversible = $true; RuleId = ""; Data = @{ Zip = ""; Source = "online"; Online = @($onlineUrls); Sha256 = [string]$manifest.runtime.upstreamSha256; TargetDir = $javaExe; DirName = [string]$manifest.runtime.dir; AcceptMinMajor = [int]$manifest.runtime.acceptMinMajor } }); $jdkPlanned = $true; [void]$warnings.Add("JDK_ONLINE_SOURCE planned urls=" + $onlineUrls.Count) }
            elseif ($mode -eq "FirstRun") { [void]$warnings.Add("JDK_SOURCE_MISSING skipped-firstrun") }
            else { [void]$blockers.Add(@{ code = "JDK_SOURCE_MISSING"; message = ("jdk-25 missing and bundled archive not found: " + $manifest.runtime.archive); exit = 10 }) }
        }
        # ---- ensure-mod (galaxy-kernel) ----
        $pkgMod = Join-Path $packageRoot ([string]$manifest.mod.packageDir).Replace("/", "\")
        $liveMod = Join-Path $gameRoot ([string]$manifest.mod.dir).Replace("/", "\")
        if (-not (Test-Path -LiteralPath $pkgMod -PathType Container)) {
            if ($mode -eq "FirstRun") { [void]$warnings.Add("MOD_PACKAGE_MISSING skipped-firstrun") }
            else { [void]$blockers.Add(@{ code = "MOD_PACKAGE_MISSING"; message = ("package mod dir missing: " + $pkgMod); exit = 10 }) }
        } else {
            $liveVersion = ""; try { $lv = Join-Path $liveMod ([string]$manifest.mod.versionFile); if (Test-Path -LiteralPath $lv) { $liveVersion = ([System.IO.File]::ReadAllText($lv)).Trim() } } catch { }
            $pkgModVersion = ""; try { $pv = Join-Path $pkgMod ([string]$manifest.mod.versionFile); if (Test-Path -LiteralPath $pv) { $pkgModVersion = ([System.IO.File]::ReadAllText($pv)).Trim() } } catch { }
            $expectedModVersion = $pkgModVersion; if (-not $expectedModVersion) { $expectedModVersion = $packageVersion }
            $plan.ModVersion = $expectedModVersion
            $needMod = $false;
            if (-not (Test-Path -LiteralPath $liveMod -PathType Container)) { $needMod = $true }
            elseif ($liveVersion -ne $expectedModVersion) { $needMod = $true }
            else {
                foreach ($req in @("agent\galaxy-kernel-agent.jar", "jars\galaxy-kernel-mod.jar", "config\combat_turbo.properties", "mod_info.json")) { if (-not (Test-Path -LiteralPath (Join-Path $liveMod $req))) { $needMod = $true; break } }
            }
            if ($needMod) { [void]$actions.Add(@{ Id = "ensure-mod-galaxy-kernel"; Kind = "ensure-mod"; TargetRel = [string]$manifest.mod.dir; Summary = ("sync mod " + $expectedModVersion + " (live=" + $liveVersion + ")"); Owned = $true; Reversible = $true; RuleId = ""; Data = @{ Mode = "mod-dir"; SourceDir = $pkgMod; TargetDir = $liveMod; MergeFiles = @("config\galaxy-kernel.properties", "config\combat_turbo.properties") } }); $ensureModPlanned = $true; [void]$plannedComponents.Add("mod:" + [string]$manifest.mod.id) }
        }
        # ---- ensure-mod components (FR/HN/Vram from bundled) ----
        foreach ($comp in @($manifest.components)) {
            $marker = Join-Path $gameRoot ([string]$comp.marker).Replace("/", "\")
            $target = Join-Path $gameRoot ([string]$comp.target).Replace("/", "\")
            if (-not (Test-Path -LiteralPath $marker)) {
                $zip = ""; foreach ($c in @((Join-Path $packageRoot ([string]$comp.archive)), (Join-Path $gameRoot (Split-Path -Leaf ([string]$comp.archive))))) { if (Test-Path -LiteralPath $c -PathType Leaf) { $zip = $c; break } }
                if ($zip) {
                    [void]$actions.Add(@{ Id = ("ensure-mod-" + $comp.id); Kind = "ensure-mod-zip"; TargetRel = [string]$comp.target; Summary = ("install component " + $comp.id + " from " + (Split-Path -Leaf $zip)); Owned = $true; Reversible = $true; RuleId = ""; Data = @{ ComponentId = [string]$comp.id; Zip = $zip; TargetDir = $target; TargetRel = [string]$comp.target; Marker = [string]$comp.marker } })
                    [void]$plannedComponents.Add([string]$comp.marker)
                }
            }
        }
    }

    # ---- launch files (C1 edit + C3 harmful rules) ----
    $launchFiles = @(Get-EnvLaunchFiles -GameRoot $gameRoot -Manifest $manifest)
    if ($uninstall) {
        if ($Context.RemoveEngine -or $Context.RemoveModFolder) { [void]$uninstallAgentIds.Add("galaxy-kernel") }
        if ($Context.RemoveFr) { [void]$uninstallAgentIds.Add("fr"); [void]$uninstallAgentIds.Add("fr-cache") }
        if ($Context.RemoveHypernova) { [void]$uninstallAgentIds.Add("hypernova") }
    }
    $plan.UninstallAgentIds = @($uninstallAgentIds.ToArray())
    $plan.PlannedComponents = @($plannedComponents.ToArray())
    $overlapRuleList = @(); if ($overlap) { $overlapRuleList = @($overlap.rules) }
    foreach ($lf in $launchFiles) {
        if ($lf.Kind -eq "bat") {
            if (-not $uninstall) {
                $bt = Get-EnvBatTransform -GameRoot $gameRoot -File $lf -Manifest $manifest
                if ($bt.Warning) { [void]$warnings.Add($bt.Warning) }
                if ($bt.Changed) { [void]$actions.Add(@{ Id = "edit-bat"; Kind = "edit-bat"; TargetRel = $lf.Leaf; Summary = "migrate Miko_Rouge.bat jdk-28+13 -> jdk-25"; Owned = $true; Reversible = $true; RuleId = ""; Data = @{ Path = $lf.Path } }) }
            }
            continue
        }
        $tr = Get-EnvLaunchTransform -GameRoot $gameRoot -File $lf -Manifest $manifest -OverlapRules $overlapRuleList -UninstallMode $uninstall -UninstallAgentIds @($uninstallAgentIds.ToArray()) -PlannedComponents @($plannedComponents.ToArray())
        if ($tr.Warning) { [void]$warnings.Add($tr.Warning) }
        foreach ($tw in @($tr.Warnings)) { if ($tw) { [void]$warnings.Add([string]$tw) } }
        if ($tr.Kept) { foreach ($k in @($tr.Kept)) { [void]$kept.Add($k) } }
        if ($tr.Blocker) { [void]$blockers.Add(@{ code = "LAUNCH_INSERT_BLOCKED"; message = $tr.Blocker; exit = 10 }) }
        if ($tr.Changed) { $lfRel = [string]$lf.Rel; if (-not $lfRel) { $lfRel = [string]$lf.Leaf }; [void]$actions.Add(@{ Id = ("edit-launchfile-" + $lfRel); Kind = "edit-launchfile"; TargetRel = $lfRel; Summary = ("update managed agent lines in " + $lfRel); Owned = $true; Reversible = $true; RuleId = ""; Data = @{ Path = $lf.Path; Leaf = $lf.Leaf; Kind = $lf.Kind; Rel = $lfRel } }) }
    }
    if ((-not $uninstall) -and ($plannedComponents -contains "starsector-core/fr.jar") -and (-not (Test-Path -LiteralPath (Join-Path $gameRoot "starsector-core\fr.vmparams")))) {
        $virtPath = Join-Path $gameRoot "starsector-core\fr.vmparams"
        [void]$actions.Add(@{ Id = "edit-launchfile-starsector-core/fr.vmparams"; Kind = "edit-launchfile"; TargetRel = "starsector-core/fr.vmparams"; Summary = "update managed agent lines in starsector-core/fr.vmparams (created by fr component)"; Owned = $true; Reversible = $true; RuleId = ""; Data = @{ Path = $virtPath; Leaf = "fr.vmparams"; Kind = "fr-vmparams"; Rel = "starsector-core/fr.vmparams"; Deferred = $true } })
    }
    # ---- enabled_mods (C2 + C1) ----
    if ($enabled) {
        if ($uninstall) {
            $removeIds = @()
            if ($Context.RemoveEngine -or $Context.RemoveModFolder) { $removeIds += "galaxy_kernel" }
            if ($Context.RemoveHypernova) { $removeIds += "hypernova_infinite_engine" }
            if ($Context.RemoveVram) { $removeIds += "VramOptimizer" }
            if ($enabled.Exists -and $removeIds.Count -gt 0) {
                $oldIds = @($enabled.Ids); $newIds = @($oldIds | Where-Object { $removeIds -notcontains $_ })
                if ($newIds.Count -ne $oldIds.Count) { [void]$actions.Add(@{ Id = "edit-enabled-mods"; Kind = "edit-enabled-mods"; TargetRel = "mods/enabled_mods.json"; Summary = ("remove enabled ids: " + (($oldIds | Where-Object { $removeIds -contains $_ }) -join ",")); Owned = $true; Reversible = $true; RuleId = ""; Data = @{ NewIds = @($newIds); Removed = @($oldIds | Where-Object { $removeIds -contains $_ }); Added = @(); Disabled = @(); Restored = @() } }) }
            }
        } elseif (-not $enabled.Exists) {
            if ($mode -eq "FirstRun") { [void]$warnings.Add("ENABLED_MODS_MISSING skipped-firstrun") }
            elseif ($Context.NoEnable) { [void]$warnings.Add("ENABLED_MODS_MISSING skipped-noenable") }
            else { [void]$blockers.Add(@{ code = "ENABLED_MODS_MISSING"; message = "mods/enabled_mods.json not found; run Starsector once or pass -NoEnable"; exit = 10 }) }
        } else {
            $oldIds = @($enabled.Ids); $newIds = New-Object System.Collections.ArrayList; foreach ($x in $oldIds) { [void]$newIds.Add($x) }
            $autoDisable = ([bool]$overlap.autoDisableOverlap) -and (-not $Context.NoAutoDisable) -and ([bool]$manifest.compat.autoDisableOverlap)
            foreach ($rule in @($overlap.rules)) {
                foreach ($rid in @($rule.ids)) {
                    if ($oldIds -contains $rid) {
                        $depBy = @(); foreach ($other in $oldIds) { if ($other -ne $rid -and $installed.ContainsKey($other) -and (@($installed[$other].Deps) -contains $rid)) { $depBy += $other } }
                        if ($depBy.Count -gt 0) { [void]$skipped.Add(@{ ruleId = [string]$rule.id; path = "mods/enabled_mods.json"; reason = ("DEPENDENCY_KEEP:" + ($depBy -join ",")) }) }
                        elseif (-not $autoDisable) { [void]$skipped.Add(@{ ruleId = [string]$rule.id; path = "mods/enabled_mods.json"; reason = "NO_AUTO_DISABLE" }); [void]$warnings.Add("OVERLAP_DETECTED id=" + $rid + " rule=" + $rule.id + " (auto-disable off)") }
                        else {
                            $idx = [array]::IndexOf($oldIds, $rid); [void]$newIds.Remove($rid)
                            [void]$disabled.Add(@{ modId = $rid; ruleId = [string]$rule.id; group = [string]$rule.group; originalIndex = $idx; version = $(if ($installed.ContainsKey($rid)) { [string]$installed[$rid].Version } else { "" }); dir = $(if ($installed.ContainsKey($rid)) { [string]$installed[$rid].Dir } else { "" }); backup = "starcore-data/backups" })
                            [void]$warnings.Add("OVERLAP_DISABLED id=" + $rid + " rule=" + $rule.id)
                            if ([bool]$rule.requiresConsent) { [void]$consentRequired.Add(@{ modId = [string]$rid; ruleId = [string]$rule.id; reason = [string]$rule.reason }); [void]$warnings.Add("OVERLAP_REQUIRES_CONSENT id=" + $rid + " rule=" + $rule.id) }
                        }
                    } elseif ($installed.ContainsKey($rid)) { [void]$warnings.Add("OVERLAP_INSTALLED_DISABLED id=" + $rid + " rule=" + $rule.id) }
                }
            }
            foreach ($wo in @($overlap.warnOnly)) { if ($oldIds -contains [string]$wo.id) { [void]$warnings.Add("OVERLAP_WARN_ONLY id=" + $wo.id) } }
            if ($Context.RestoreDisabledMods) {
                $dmPath = Join-Path $gameRoot $manifest.paths.disabledMods
                if (Test-Path -LiteralPath $dmPath) {
                    try { $entries = @(Read-EnvJson $dmPath); foreach ($e in $entries) { $mid = [string]$e.modId; if ($mid -and ($newIds -notcontains $mid) -and $installed.ContainsKey($mid)) { [void]$newIds.Add($mid); [void]$restored.Add($mid) } } } catch { [void]$warnings.Add("DISABLED_MODS_STATE_INVALID") }
                }
            }
            if (-not $Context.NoEnable) {
                $liveModDir = Join-Path $gameRoot ([string]$manifest.mod.dir).Replace("/", "\")
                if ((-not (Test-Path -LiteralPath $liveModDir)) -and -not ($mode -eq "FirstRun" -and (Test-Path -LiteralPath (Join-Path $packageRoot ([string]$manifest.mod.packageDir).Replace("/", "\"))))) { }
                $disabledIds = @(); foreach ($d in $disabled) { $disabledIds += [string]$d.modId }
                $wantAdd = @([string]$manifest.mod.id)
                foreach ($comp in @($manifest.components)) { if ($comp.modId) { $wantAdd += [string]$comp.modId } }
                $plannedMarkers = @($plannedComponents.ToArray())
                foreach ($wid in $wantAdd) {
                    if ($newIds -contains $wid) { continue }
                    if ($wid -ne [string]$manifest.mod.id) { $modDir = Join-Path (Join-Path $gameRoot "mods") $wid; if (-not (Test-Path -LiteralPath $modDir)) { $isPlannedComp = $false; foreach ($mk in $plannedMarkers) { if ([string]$mk -eq ("mods/" + $wid + "/mod_info.json")) { $isPlannedComp = $true } }; if (-not $isPlannedComp) { continue } } }
                    if ($disabledIds -contains $wid) { continue }
                    [void]$newIds.Add($wid)
                }
            }
            $added = @(); foreach ($x in $newIds) { if ($oldIds -notcontains $x) { $added += $x } }
            $removedEnabled = @(); foreach ($x in $oldIds) { if ($newIds -notcontains $x) { $removedEnabled += $x } }
            if ($added.Count -gt 0 -or $removedEnabled.Count -gt 0) {
                [void]$actions.Add(@{ Id = "edit-enabled-mods"; Kind = "edit-enabled-mods"; TargetRel = "mods/enabled_mods.json"; Summary = ("enabled_mods: add=" + ($added -join ",") + " remove=" + ($removedEnabled -join ",")); Owned = $true; Reversible = $true; RuleId = ""; Data = @{ NewIds = @($newIds.ToArray()); Removed = @($removedEnabled); Added = @($added); Disabled = @($disabled.ToArray()); Restored = @($restored.ToArray()) } })
            }
        }
    }
    # ---- C3 cleanup (non-uninstall) ----
    if (-not $uninstall) {
        foreach ($rule in @($migrations.rules)) {
            if ($rule.type -eq "move-dir" -and [string]$rule.path -eq "jdk-28+13") {
                $legacy = Join-Path $gameRoot ([string]$rule.path)
                if (($javaOk -or $jdkPlanned) -and (Test-Path -LiteralPath $legacy -PathType Container)) {
                    [void]$actions.Add(@{ Id = ("cleanup-" + $rule.id); Kind = "cleanup-move"; TargetRel = [string]$rule.path; Summary = ("move legacy dir " + $rule.path + " to compat backup"); Owned = $true; Reversible = $true; RuleId = [string]$rule.id; Data = @{ Source = $legacy; SourceRel = [string]$rule.path; Kind = "dir"; Label = [string]$rule.path; RuleId = [string]$rule.id; Category = [string]$rule.category } })
                }
            }
            if ($rule.type -eq "move-file" -and [string]$rule.path -eq "bundled/jdk28.zip") {
                $oldZip = Join-Path $packageRoot ([string]$rule.path).Replace("/", "\")
                $newZip = Join-Path $packageRoot "bundled\jdk25.zip"
                if ((Test-Path -LiteralPath $oldZip -PathType Leaf) -and (Test-Path -LiteralPath $newZip -PathType Leaf)) {
                    [void]$actions.Add(@{ Id = ("cleanup-" + $rule.id); Kind = "cleanup-move"; TargetRel = [string]$rule.path; Summary = "move retired bundled/jdk28.zip to compat backup"; Owned = $true; Reversible = $true; RuleId = [string]$rule.id; Data = @{ Source = $oldZip; SourceRel = [string]$rule.path; Kind = "file"; Label = "jdk28.zip"; RuleId = [string]$rule.id; Category = [string]$rule.category } })
                }
            }
        }
        foreach ($rule in @($migrations.rules)) {
            if ($rule.type -eq "move-file" -and [string]$rule.id -eq "DEP-MIKO-OLD-MARKER") {
                $mk = Join-Path $gameRoot ([string]$rule.path).Replace("/", "\")
                if ((Test-EnvPathSafe -Root $gameRoot -Path $mk) -and (Test-Path -LiteralPath $mk -PathType Leaf)) { [void]$actions.Add(@{ Id = ("cleanup-" + $rule.id); Kind = "cleanup-move"; TargetRel = [string]$rule.path; Summary = ("move retired mikohime marker " + [string]$rule.path + " to compat backup"); Owned = $true; Reversible = $true; RuleId = [string]$rule.id; Data = @{ Source = $mk; SourceRel = [string]$rule.path; Kind = "file"; Label = (Split-Path -Leaf $mk); RuleId = [string]$rule.id; Category = [string]$rule.category } }) }
            }
            if ($rule.type -eq "cleanup-stale-new") {
                $hours = 24; if ($rule.staleHours) { $hours = [double]$rule.staleHours }
                foreach ($fn in @($rule.files)) {
                    $fp = Join-Path $gameRoot ([string]$fn).Replace("/", "\")
                    if (Test-Path -LiteralPath $fp -PathType Leaf) {
                        $ageH = ((Get-Date) - (Get-Item -LiteralPath $fp).LastWriteTime).TotalHours
                        if ($ageH -ge $hours) { [void]$actions.Add(@{ Id = ("cleanup-" + $rule.id + "-" + $fn); Kind = "cleanup-move"; TargetRel = [string]$fn; Summary = ("move stale " + $fn + " to compat backup"); Owned = $true; Reversible = $true; RuleId = [string]$rule.id; Data = @{ Source = $fp; SourceRel = [string]$fn; Kind = "file"; Label = [string]$fn; RuleId = [string]$rule.id; Category = [string]$rule.category } }) }
                        else { [void]$warnings.Add("HARM_STALE_NEW_FRESH " + $fn + " ageHours=" + [math]::Round($ageH, 1) + " (warn-only, not modified)") }
                    }
                }
            }
            if ($rule.type -eq "cleanup-temp-files") {
                foreach ($pat in @($rule.patterns)) {
                    foreach ($tf in @(Get-ChildItem -LiteralPath $gameRoot -Filter ([string]$pat) -File -Force -ErrorAction SilentlyContinue)) {
                        [void]$actions.Add(@{ Id = ("cleanup-" + $rule.id + "-" + $tf.Name); Kind = "cleanup-move"; TargetRel = $tf.Name; Summary = ("move broken temp " + $tf.Name + " to compat backup"); Owned = $true; Reversible = $true; RuleId = [string]$rule.id; Data = @{ Source = $tf.FullName; SourceRel = $tf.Name; Kind = "file"; Label = $tf.Name; RuleId = [string]$rule.id; Category = [string]$rule.category } })
                    }
                }
            }
            if ($rule.type -eq "warn-only") {
                foreach ($relOld in @($rule.paths)) {
                    $oldP = Join-Path $gameRoot ([string]$relOld).Replace("/", "\")
                    if (Test-Path -LiteralPath $oldP -PathType Container) {
                        [void]$warnings.Add("OLD_PACKAGE_DIR_PRESENT " + $oldP + " (warn-only, outside game root; not moved)")
                        [void]$skipped.Add(@{ ruleId = [string]$rule.id; path = [string]$relOld; reason = "OUTSIDE_GAME_ROOT_WARN_ONLY" })
                    }
                }
            }
        }
        $propMap = @{}
        foreach ($rule in @($migrations.rules)) {
            if ($rule.type -ne "properties-keys") { continue }
            foreach ($f in @($rule.files)) {
                $full = Join-Path $gameRoot ([string]$f).Replace("/", "\")
                if (-not (Test-Path -LiteralPath $full -PathType Leaf)) {
                    if (-not $ensureModPlanned) { continue }
                    $relF = ([string]$f).Replace("/", "\")
                    $modDirRel2 = ([string]$manifest.mod.dir).Replace("/", "\").TrimEnd([char]92)
                    if (-not $relF.StartsWith($modDirRel2 + "\")) { continue }
                    $pkgRelF = $relF.Substring($modDirRel2.Length + 1)
                    $pkgF = Join-Path (Join-Path $packageRoot ([string]$manifest.mod.packageDir).Replace("/", "\")) $pkgRelF
                    if (-not (Test-Path -LiteralPath $pkgF -PathType Leaf)) { continue }
                }
                foreach ($k in @($rule.keys)) { if (-not $propMap.ContainsKey($full)) { $propMap[$full] = @{ Keys = @(); KeyRule = @{}; Files = [string]$f; Category = [string]$rule.category } }; if ($propMap[$full].Keys -notcontains [string]$k) { $propMap[$full].Keys += [string]$k }; $propMap[$full].KeyRule[[string]$k] = [string]$rule.id }
            }
        }
        foreach ($full in $propMap.Keys) {
            $entry = $propMap[$full]
            $ruleKeys = @($entry.Keys)
            $pkgRel = ""
            $modDirRel = ([string]$manifest.mod.dir).Replace("/", "\").TrimEnd([char]92)
            $gameRootRel = $gameRoot.TrimEnd([char]92)
            if ($full.StartsWith($gameRootRel + "\")) { $liveRel = $full.Substring($gameRootRel.Length + 1) } else { $liveRel = "" }
            if ($liveRel -and $liveRel.StartsWith($modDirRel + "\")) { $pkgRel = $liveRel.Substring($modDirRel.Length + 1) }
            $pkgKeys = @()
            if ($pkgRel) {
                $pkgFile = Join-Path (Join-Path $packageRoot ([string]$manifest.mod.packageDir).Replace("/", "\")) $pkgRel
                if (Test-Path -LiteralPath $pkgFile -PathType Leaf) {
                    $pdoc = Read-EnvTextDoc $pkgFile
                    for ($i = 0; $i -lt $pdoc.Lines.Count; $i++) {
                        $t = ([string]$pdoc.Lines[$i]).Trim()
                        if ($t -and -not $t.StartsWith("#") -and -not $t.StartsWith("!")) { $eq = $t.IndexOf("="); if ($eq -ge 1) { $k = $t.Substring(0, $eq).Trim(); if (($ruleKeys -contains $k) -and ($pkgKeys -notcontains $k)) { $pkgKeys += $k } } }
                    }
                }
            }
            foreach ($k in $pkgKeys) { if ($ruleKeys -notcontains $k) { $ruleKeys += $k } }
            $removedPreview = @()
            if (Test-Path -LiteralPath $full -PathType Leaf) {
                $doc = Read-EnvTextDoc $full
                for ($i = 0; $i -lt $doc.Lines.Count; $i++) {
                    $t = ([string]$doc.Lines[$i]).Trim()
                    if ($t -and -not $t.StartsWith("#") -and -not $t.StartsWith("!")) { $eq = $t.IndexOf("="); if ($eq -ge 1) { $k = $t.Substring(0, $eq).Trim(); if ($ruleKeys -contains $k) { $removedPreview += @{ ruleId = [string]$entry.KeyRule[$k]; line = $t; lineNo = ($i + 1); key = $k } } } }
                }
            }
            if ($removedPreview.Count -gt 0 -or ($ensureModPlanned -and $pkgKeys.Count -gt 0)) {
                $countHint = $removedPreview.Count; if ($pkgKeys.Count -gt $countHint) { $countHint = $pkgKeys.Count }
                [void]$actions.Add(@{ Id = ("cleanup-props-" + $entry.Files); Kind = "edit-properties"; TargetRel = $entry.Files; Summary = ("remove retired keys x" + $countHint); Owned = $true; Reversible = $true; RuleId = "DEP-CT-KEYS"; Data = @{ Path = $full; Rel = $entry.Files; Keys = @($ruleKeys); KeyRule = $entry.KeyRule; Category = $entry.Category } })
            }
        }
        foreach ($rule in @($migrations.rules)) {
            if ($rule.type -ne "duplicate-keys") { continue }
            foreach ($f in @($rule.files)) {
                $full = Join-Path $gameRoot ([string]$f).Replace("/", "\")
                if (-not (Test-Path -LiteralPath $full -PathType Leaf)) { continue }
                $doc = Read-EnvTextDoc $full; $cnt = @{}
                for ($i = 0; $i -lt $doc.Lines.Count; $i++) { $t = ([string]$doc.Lines[$i]).Trim(); if ($t -and -not $t.StartsWith("#") -and -not $t.StartsWith("!")) { $eq = $t.IndexOf("="); if ($eq -ge 1) { $k = $t.Substring(0, $eq).Trim(); if ($cnt.ContainsKey($k)) { $cnt[$k] = [int]$cnt[$k] + 1 } else { $cnt[$k] = 1 } } } }
                $dupKeys = @(); foreach ($k in $cnt.Keys) { if ([int]$cnt[$k] -gt 1) { $dupKeys += [string]$k } }
                if ($dupKeys.Count -gt 0) { [void]$actions.Add(@{ Id = ("cleanup-dups-" + ([string]$f).Replace("/", "_")); Kind = "edit-properties-dups"; TargetRel = [string]$f; Summary = ("remove duplicate property keys x" + $dupKeys.Count); Owned = $true; Reversible = $true; RuleId = [string]$rule.id; Data = @{ Path = $full; Rel = [string]$f; RuleId = [string]$rule.id } }) }
            }
        }
        try {
            $extra = Get-EnvCompatCleanupPlan -Context $Context -Migrations $migrations -Stamp $stamp
            foreach ($xa in @($extra.Actions)) { if ($xa) { [void]$actions.Add($xa) } }
            foreach ($xw in @($extra.Warnings)) { if ($xw) { [void]$warnings.Add([string]$xw) } }
            foreach ($xs in @($extra.Skipped)) { if ($xs) { [void]$skipped.Add($xs) } }
        } catch { [void]$warnings.Add("COMPAT_CLEANUP_ERROR " + $_.Exception.Message) }
        try {
            foreach ($cw in @(Get-EnvLaunchChainAudit -GameRoot $gameRoot -Manifest $manifest -LaunchFiles @($launchFiles) -PlannedComponents @($plannedComponents.ToArray()))) { if ($cw) { [void]$warnings.Add([string]$cw) } }
        } catch { [void]$warnings.Add("LAUNCH_CHAIN_AUDIT_ERROR " + $_.Exception.Message) }
        foreach ($protected in @("saves", "fr-resource-cache", "mods\DDSCache")) { $pp = Join-Path $gameRoot $protected; if (Test-Path -LiteralPath $pp) { [void]$kept.Add(@{ path = $protected.Replace("\", "/"); reason = "never-touch" }) } }
    }
    # ---- uninstall remove-path + restore-jar ----
    if ($uninstall) {
        $removeRels = New-Object System.Collections.ArrayList
        $removeEngine = ($Context.RemoveEngine -or $Context.RemoveModFolder)
        if ($removeEngine) { foreach ($r0 in @("mods/galaxy-kernel", "GalaxyKernelLauncher.exe", "GalaxyKernelLauncherSilent.exe", "GalaxyKernelCore.exe", "galaxy-kernel-game-root.txt", "galaxy-kernel-launcher-update.log")) { [void]$removeRels.Add(@{ Rel = $r0; RuleId = "UNINSTALL-ENGINE" }) } }
        if ($Context.RemoveGeneratedMiko) {
            foreach ($pair in @(@("Miko_Simple.txt", "Galaxy Kernel"), @("Miko_Rouge.bat", "GalaxyKernelLauncher.exe"))) {
                $fp = Join-Path $gameRoot $pair[0]
                if (Test-Path -LiteralPath $fp -PathType Leaf) { $txt = ""; try { $txt = [System.IO.File]::ReadAllText($fp) } catch { }; if ($txt.IndexOf($pair[1]) -ge 0) { [void]$removeRels.Add(@{ Rel = $pair[0]; RuleId = "UNINSTALL-GENERATED-MIKO" }) } else { [void]$skipped.Add(@{ ruleId = "UNINSTALL-GENERATED-MIKO"; path = $pair[0]; reason = "SKIP_USER_FILE" }) } }
            }
        }
        if ($Context.RemoveFr) { $frRels = @("starsector-core/fr.jar", "starsector-core/fr-resource-cache-agent.jar", "starsector-core/fr.version.txt"); if ($Context.PurgeUserConfig) { $frRels += "fr-resource-cache" }; foreach ($r0 in $frRels) { [void]$removeRels.Add(@{ Rel = $r0; RuleId = "UNINSTALL-FR" }) } }
        if ($Context.RemoveHypernova) { [void]$removeRels.Add(@{ Rel = "mods/hypernova_infinite_engine"; RuleId = "UNINSTALL-HYPERNOVA" }) }
        if ($Context.RemoveVram) { [void]$removeRels.Add(@{ Rel = "mods/VramOptimizer"; RuleId = "UNINSTALL-VRAM" }) }
        if ($Context.RemoveJdk25 -or $Context.RemoveMiko) { [void]$removeRels.Add(@{ Rel = [string]$manifest.runtime.dir; RuleId = "UNINSTALL-JDK25" }) }
        foreach ($rr in $removeRels) {
            $full = Join-Path $gameRoot ($rr.Rel.Replace("/", "\"))
            if (-not (Test-Path -LiteralPath $full)) { continue }
            if ((-not $Context.PurgeUserConfig) -and (Test-Path -LiteralPath $full -PathType Container)) {
                $nonCfg = 0; $cfgN = 0; $fb = $full.TrimEnd([char]92, [char]47).Length + 1
                foreach ($f in @(Get-ChildItem -LiteralPath $full -Recurse -File -ErrorAction SilentlyContinue)) { $inner = $f.FullName.Substring($fb); if (Test-EnvPreserveExisting $inner) { $cfgN++ } else { $nonCfg++ } }
                if ($cfgN -gt 0) { [void]$kept.Add(@{ path = $rr.Rel; reason = "user-config-preserved" }) }
                if ($nonCfg -eq 0) { continue }
            }
            [void]$actions.Add(@{ Id = ("remove-" + $rr.Rel); Kind = "remove-path"; TargetRel = $rr.Rel; Summary = ("uninstall remove " + $rr.Rel + " -> compat backup"); Owned = $true; Reversible = $true; RuleId = $rr.RuleId; Data = @{ Source = $full; Rel = $rr.Rel; RuleId = $rr.RuleId } })
        }
        if ($Context.RemoveMiko) { if (Test-Path -LiteralPath (Join-Path $gameRoot "mikohime")) { [void]$kept.Add(@{ path = "mikohime"; reason = "SKIP_USER_MIKOHIME" }); [void]$warnings.Add("SKIP_USER_MIKOHIME") } }
        if ($Context.RestoreJar) {
            $conv = Join-Path $packageRoot ([string]$manifest.jar.converterScript).Replace("/", "\")
            $cj = Join-Path $packageRoot ([string]$manifest.jar.converterJar).Replace("/", "\")
            $obf = Join-Path $gameRoot "starsector-core\starfarer_obf.jar"
            if ((Test-Path -LiteralPath $conv -PathType Leaf) -and (Test-Path -LiteralPath $obf -PathType Leaf) -and ((Test-Path -LiteralPath $cj -PathType Leaf) -or (Test-Path -LiteralPath (Join-Path $packageRoot "dist\galaxy-converter.jar") -PathType Leaf))) { [void]$actions.Add(@{ Id = "restore-jar"; Kind = "restore-jar"; TargetRel = "starsector-core/starfarer_obf.jar"; Summary = "restore original starfarer_obf.jar via converter"; Owned = $true; Reversible = $false; RuleId = ""; Data = @{ Script = $conv; GameRoot = $gameRoot } }) }
            else { [void]$skipped.Add(@{ ruleId = "UNINSTALL-RESTORE-JAR"; path = "starsector-core/starfarer_obf.jar"; reason = "CONVERTER_OR_JAR_MISSING" }) }
        }
    }
    # ---- patch-jar ----
    if (-not $uninstall) {
        if ($Context.SkipJarPatch) { [void]$skipped.Add(@{ ruleId = "PATCH-JAR"; path = "starsector-core/starfarer_obf.jar"; reason = "SKIP_JAR_PATCH" }) }
        else {
            $conv = Join-Path $packageRoot ([string]$manifest.jar.converterScript).Replace("/", "\")
            $cj = Join-Path $packageRoot ([string]$manifest.jar.converterJar).Replace("/", "\")
            if (-not (Test-Path -LiteralPath $cj -PathType Leaf)) { $cj = Join-Path $packageRoot "dist\galaxy-converter.jar" }
            $obf = Join-Path $gameRoot "starsector-core\starfarer_obf.jar"
            $statePath = Join-Path $gameRoot ([string]$manifest.jar.stateFile).Replace("/", "\")
            $alreadyPatched = $false
            if ((Test-Path -LiteralPath $statePath -PathType Leaf) -and (Test-Path -LiteralPath $obf -PathType Leaf)) {
                try { $st = Read-EnvJson $statePath; if (([string]$st.engineVersion -eq [string]$manifest.engineVersion) -and ([string]$st.jarSha256 -eq (Get-EnvFileSha256 $obf))) { $alreadyPatched = $true } } catch { }
            }
            if ((Test-Path -LiteralPath $conv -PathType Leaf) -and (Test-Path -LiteralPath $obf -PathType Leaf) -and (Test-Path -LiteralPath $cj -PathType Leaf) -and (-not $alreadyPatched)) { [void]$actions.Add(@{ Id = "patch-jar"; Kind = "patch-jar"; TargetRel = "starsector-core/starfarer_obf.jar"; Summary = "patch starfarer_obf.jar via converter"; Owned = $true; Reversible = $true; RuleId = ""; Data = @{ Script = $conv; GameRoot = $gameRoot } }) }
            elseif ($alreadyPatched) { [void]$skipped.Add(@{ ruleId = "PATCH-JAR"; path = "starsector-core/starfarer_obf.jar"; reason = "ALREADY_PATCHED" }) }
            else { [void]$skipped.Add(@{ ruleId = "PATCH-JAR"; path = "starsector-core/starfarer_obf.jar"; reason = "CONVERTER_OR_JAR_MISSING" }) }
        }
    }
    # ---- read-only preflight (exit 21) ----
    $roCandidates = @()
    foreach ($a in @($actions.ToArray())) {
        if ($a.Kind -in @("edit-launchfile", "edit-bat", "edit-properties", "edit-properties-dups")) { if ($a.Data -and $a.Data.Path) { $roCandidates += [string]$a.Data.Path } }
        if ($a.Kind -eq "edit-enabled-mods") { $roCandidates += (Join-Path $gameRoot "mods\enabled_mods.json") }
    }
    $roList = @(); foreach ($rp in $roCandidates) { if ($rp -and (Test-Path -LiteralPath $rp -PathType Leaf)) { try { $ra = [System.IO.File]::GetAttributes($rp); if (($ra -band [System.IO.FileAttributes]::ReadOnly) -ne 0) { if ($roList -notcontains $rp) { $roList += $rp } } } catch { } } }
    if ($roList.Count -gt 0) { [void]$blockers.Add(@{ code = "FILE_READONLY"; message = ("read-only target(s): " + ($roList -join ", ")); exit = 21 }) }
    $enriched = @()
    foreach ($a in @($actions.ToArray())) {
        try { $extra = Get-EnvActionSchemaFields -Action $a -Plan $plan -Context $Context -Manifest $manifest; $a['Before'] = [string]$extra.Before; $a['After'] = [string]$extra.After; $a['Diff'] = @($extra.Diff); $a['RequiresConsent'] = [bool]$extra.RequiresConsent; $a['Backup'] = [bool]$extra.Backup }
        catch { $a['Before'] = ""; $a['After'] = ""; $a['Diff'] = @(); $a['RequiresConsent'] = $false; $a['Backup'] = $true }
        $enriched += $a
    }
    $plan.Actions = @($enriched); $plan.Warnings = @($warnings); $plan.Kept = @($kept.ToArray()); $plan.Skipped = @($skipped.ToArray()); $plan.Disabled = @($disabled.ToArray()); $plan.Restored = @($restored.ToArray()); $plan.ConsentRequired = @($consentRequired.ToArray())
    $plan.Blockers = @($blockers.ToArray())
    $plan.PlanHash = Get-EnvPlanHash -Actions @($plan.Actions) -Mode $mode -ManifestSha ([string]$plan.ManifestSha)
    return $plan
}

Export-ModuleMember -Function *
