#requires -Version 5.1
# GalaxyEnv.Compat.psm1 - rule mapping, cleanup retention extras, read-only mod adapter hints.
Set-StrictMode -Off

function Get-EnvRuleMappingList([object]$Migrations) {
    $out = @()
    foreach ($r in @($Migrations.rules)) {
        $type = [string]$r.type; $status = "implemented"; $mapsTo = @()
        if ($type -eq "mapped-existing") { $status = "mapped"; $mapsTo = @($r.mapsTo) }
        elseif ($type -eq "report-only") { $status = "report-only" }
        $out += [ordered]@{ id = [string]$r.id; type = $type; category = [string]$r.category; status = $status; mapsTo = @($mapsTo) }
    }
    return $out
}

function Get-EnvCompatCleanupPlan([hashtable]$Context, [object]$Migrations, [string]$Stamp) {
    $gameRoot = [string]$Context.GameRoot; $packageRoot = [string]$Context.PackageRoot; $manifest = $Context.ManifestInfo.Manifest
    $actions = New-Object System.Collections.ArrayList; $warnings = New-Object System.Collections.ArrayList; $skipped = New-Object System.Collections.ArrayList
    $ret = $Migrations.retention; if (-not $ret) { $ret = @{} }
    $idx = 0
    function Add-MoveAction([string]$ruleId, [string]$category, [string]$src, [string]$sourceRel, [string]$kind, [string]$label) {
        $script:__envCompatIdx = [int]$script:__envCompatIdx + 1
        [void]$actions.Add(@{ Id = ("cleanup-" + $ruleId + "-" + $script:__envCompatIdx); Kind = "cleanup-move"; TargetRel = $sourceRel; Summary = ("retain " + $sourceRel + " -> compat backup"); Owned = $true; Reversible = $true; RuleId = $ruleId; Data = @{ Source = $src; SourceRel = $sourceRel; Kind = $kind; Label = $label; RuleId = $ruleId; Category = $category } })
    }
    $script:__envCompatIdx = 0
    foreach ($rule in @($Migrations.rules)) {
        $rid = [string]$rule.id; $cat = [string]$rule.category
        if ($rule.type -eq "prune-backups") {
            $keep = [int]$rule.keepLatest; if ($keep -le 0) { $keep = [int]$ret.keepPerFile }; if ($keep -le 0) { $keep = 2 }
            $days = [double]$rule.maxAgeDays; if ($days -le 0) { $days = [double]$ret.oldDays }; if ($days -le 0) { $days = 30 }
            $dirs = @($gameRoot, (Join-Path $gameRoot "starsector-core"), (Join-Path $gameRoot "mods"), (Join-Path $gameRoot "mikohime"))
            foreach ($d in $dirs) {
                if (-not (Test-Path -LiteralPath $d -PathType Container)) { continue }
                $files = @(Get-ChildItem -LiteralPath $d -File -Filter "*.bak-galaxykernel-*" -ErrorAction SilentlyContinue)
                $groups = @{}
                foreach ($f in $files) { $base = ($f.Name -replace "\.bak-galaxykernel-.*$", ""); if (-not $groups.ContainsKey($base)) { $groups[$base] = New-Object System.Collections.ArrayList }; [void]$groups[$base].Add($f) }
                foreach ($base in @($groups.Keys)) {
                    $sorted = @($groups[$base] | Sort-Object @{ Expression = { $_.LastWriteTime }; Descending = $true }, @{ Expression = { $_.Name }; Descending = $true })
                    for ($i = $keep; $i -lt $sorted.Count; $i++) {
                        $f = $sorted[$i]; $age = ((Get-Date) - $f.LastWriteTime).TotalDays
                        if ($age -le $days) { continue }
                        $rel = $f.FullName.Substring($gameRoot.TrimEnd([char]92, [char]47).Length + 1).Replace("\", "/")
                        $label = ($rid + "-" + $f.Name)
                        Add-MoveAction $rid $cat $f.FullName $rel "file" $label
                    }
                }
            }
        }
        elseif ($rule.type -eq "prune-bake-backups") {
            $keep = [int]$rule.keepLatest; if ($keep -le 0) { $keep = 2 }; $days = [double]$rule.maxAgeDays; if ($days -le 0) { $days = 30 }
            $bakRoot = Join-Path $gameRoot "starcore-data\backups"
            if (Test-Path -LiteralPath $bakRoot -PathType Container) {
                $dirs = @(Get-ChildItem -LiteralPath $bakRoot -Directory -Filter "*-bake" -ErrorAction SilentlyContinue | Sort-Object @{ Expression = { $_.LastWriteTime }; Descending = $true }, @{ Expression = { $_.Name }; Descending = $true })
                for ($i = $keep; $i -lt $dirs.Count; $i++) { $d = $dirs[$i]; if (((Get-Date) - $d.LastWriteTime).TotalDays -le $days) { continue }; $rel = $d.FullName.Substring($gameRoot.TrimEnd([char]92, [char]47).Length + 1).Replace("\", "/"); Add-MoveAction $rid $cat $d.FullName $rel "dir" ($rid + "-" + $d.Name) }
            }
        }
        elseif ($rule.type -eq "prune-mod-backup-dirs") {
            $keep = [int]$rule.keepLatest; if ($keep -le 0) { $keep = 1 }; $days = [double]$rule.maxAgeDays; if ($days -le 0) { $days = 30 }
            $modsDir = Join-Path $gameRoot "mods"
            if (Test-Path -LiteralPath $modsDir -PathType Container) {
                $dirs = @(Get-ChildItem -LiteralPath $modsDir -Directory -ErrorAction SilentlyContinue | Where-Object { $_.Name -match "^(hypernova_infinite_engine|VramOptimizer)\.bak-galaxykernel-" } | Sort-Object @{ Expression = { $_.LastWriteTime }; Descending = $true }, @{ Expression = { $_.Name }; Descending = $true })
                for ($i = $keep; $i -lt $dirs.Count; $i++) { $d = $dirs[$i]; if (((Get-Date) - $d.LastWriteTime).TotalDays -le $days) { continue }; $rel = $d.FullName.Substring($gameRoot.TrimEnd([char]92, [char]47).Length + 1).Replace("\", "/"); Add-MoveAction $rid $cat $d.FullName $rel "dir" ($rid + "-" + $d.Name) }
            }
        }
        elseif ($rule.type -eq "cleanup-package-archive") {
            $days = [double]$rule.minAgeDays; if ($days -le 0) { $days = 7 }
            $complete = $true; $need = @(); if ($manifest.runtime.archive) { $need += (Split-Path -Leaf ([string]$manifest.runtime.archive)) }; foreach ($c in @($manifest.components)) { $need += (Split-Path -Leaf ([string]$c.archive)) }
            foreach ($n in $need) { if (-not (Test-Path -LiteralPath (Join-Path (Join-Path $packageRoot "bundled") $n) -PathType Leaf)) { $complete = $false } }
            if ($complete) {
                foreach ($f in @(Get-ChildItem -LiteralPath $packageRoot -File -Filter ([string]$rule.pattern) -ErrorAction SilentlyContinue)) {
                    if (((Get-Date) - $f.LastWriteTime).TotalDays -le $days) { continue }
                    Add-MoveAction $rid $cat $f.FullName ("package/" + $f.Name) "file" ($rid + "-" + $f.Name)
                }
            }
        }
        elseif ($rule.type -eq "orphan-cache-dirs") {
            $days = [double]$rule.minAgeDays; if ($days -le 0) { $days = 30 }
            $cacheRoot = Join-Path $gameRoot ([string]$rule.root).Replace("/", "\")
            if (Test-Path -LiteralPath $cacheRoot -PathType Container) {
                foreach ($d in @(Get-ChildItem -LiteralPath $cacheRoot -Directory -ErrorAction SilentlyContinue)) {
                    $modDir = Join-Path (Join-Path $gameRoot "mods") $d.Name
                    if (Test-Path -LiteralPath $modDir -PathType Container) { continue }
                    if (((Get-Date) - $d.LastWriteTime).TotalDays -le $days) { continue }
                    $rel = $d.FullName.Substring($gameRoot.TrimEnd([char]92, [char]47).Length + 1).Replace("\", "/")
                    Add-MoveAction $rid $cat $d.FullName $rel "dir" ($rid + "-" + $d.Name)
                }
            }
        }
        elseif ($rule.type -eq "our-logs") {
            $days = [double]$rule.minAgeDays; if ($days -le 0) { $days = 14 }; $maxBytes = [long]$rule.maxBytes; if ($maxBytes -le 0) { $maxBytes = 5242880 }
            foreach ($rf in @($rule.files)) {
                $fp = Join-Path $gameRoot ([string]$rf).Replace("/", "\")
                if (-not (Test-Path -LiteralPath $fp -PathType Leaf)) { continue }
                $fi = Get-Item -LiteralPath $fp
                if ((((Get-Date) - $fi.LastWriteTime).TotalDays -le $days) -and ($fi.Length -le $maxBytes)) { continue }
                Add-MoveAction $rid $cat $fp ([string]$rf).Replace("\", "/") "file" ($rid + "-" + (Split-Path -Leaf $fp))
            }
        }
        elseif ($rule.type -eq "stale-cache-gens") {
            $keep = [int]$rule.keepLatest; if ($keep -le 0) { $keep = 1 }; $days = [double]$rule.maxAgeDays; if ($days -le 0) { $days = 7 }
            $root2 = Join-Path $gameRoot ([string]$rule.root).Replace("/", "\")
            if (Test-Path -LiteralPath $root2 -PathType Container) {
                $dirs = @(Get-ChildItem -LiteralPath $root2 -Directory -ErrorAction SilentlyContinue | Sort-Object @{ Expression = { $_.LastWriteTime }; Descending = $true }, @{ Expression = { $_.Name }; Descending = $true })
                for ($i = $keep; $i -lt $dirs.Count; $i++) { $d = $dirs[$i]; if (((Get-Date) - $d.LastWriteTime).TotalDays -le $days) { continue }; $rel = $d.FullName.Substring($gameRoot.TrimEnd([char]92, [char]47).Length + 1).Replace("\", "/"); Add-MoveAction $rid $cat $d.FullName $rel "dir" ($rid + "-" + $d.Name) }
            }
        }
    }
    return @{ Actions = @($actions.ToArray()); Warnings = @($warnings.ToArray()); Skipped = @($skipped.ToArray()) }
}

function Get-EnvModAdapterAudit([hashtable]$Context, [object]$Migrations, [object]$Installed, [string[]]$EnabledIds) {
    $gameRoot = [string]$Context.GameRoot; $ma = $Migrations.modAdapters; if (-not $ma) { return @{ Hints = @(); Warnings = @() } }
    $descriptor = [string]$ma.descriptorFile; if (-not $descriptor) { $descriptor = "galaxy-compat.json" }
    $hostVer = [string]$ma.apiVersion; if (-not $hostVer) { $hostVer = "1.0" }
    $hostMajor = 1; $hostMinor = 0; if ($hostVer -match "^(\d+)\.(\d+)") { $hostMajor = [int]$Matches[1]; $hostMinor = [int]$Matches[2] }
    $maxBytes = [int]$ma.maxBytes; if ($maxBytes -le 0) { $maxBytes = 262144 }
    $known = @($ma.knownFields); if ($known.Count -eq 0) { $known = @("schemaVersion","id","name","version","apiVersion","adapterJar","yields","requires","conflicts","parallel","batch","render","patches") }
    $features = @($ma.knownFeatures); if ($features.Count -eq 0) { $features = @("campaign.parallel","campaign.market.parallel","combat.ai.parallel","render.genir-batch","render.frame-probe","agent.instrument","converter.market","converter.collision-grid") }
    $hints = New-Object System.Collections.ArrayList; $warnings = New-Object System.Collections.ArrayList
    foreach ($mid in @($EnabledIds)) {
        if (-not $Installed.ContainsKey($mid)) { continue }
        $modPath = [string]$Installed[$mid].Path; $dp = Join-Path $modPath $descriptor
        if (-not (Test-Path -LiteralPath $dp -PathType Leaf)) { continue }
        $fi = Get-Item -LiteralPath $dp
        if ($fi.Length -gt $maxBytes) { [void]$warnings.Add("MOD_ADAPTER_INVALID " + $mid + " descriptor-too-large bytes=" + $fi.Length); continue }
        $doc = $null; try { $doc = Read-EnvJson $dp } catch { [void]$warnings.Add("MOD_ADAPTER_INVALID " + $mid + " invalid-json"); continue }
        if ($null -eq $doc) { [void]$warnings.Add("MOD_ADAPTER_INVALID " + $mid + " empty"); continue }
        $props = @($doc.PSObject.Properties | ForEach-Object { $_.Name })
        foreach ($p in $props) { if ($known -notcontains $p) { [void]$warnings.Add("WARN_UNKNOWN_MOD_HINT " + $mid + " unknown-field=" + $p) } }
        $did = [string]$doc.id; if ($did -and ($did -ne $mid)) { [void]$warnings.Add("MOD_ADAPTER_ID_MISMATCH " + $mid + " id=" + $did) }
        $av = [string]$doc.apiVersion; if ($av) { if ($av -notmatch "^(\d+)\.(\d+)") { [void]$warnings.Add("MOD_ADAPTER_UNSUPPORTED_API " + $mid + " apiVersion=" + $av) } else { $amaj = [int]$Matches[1]; $amin = [int]$Matches[2]; if (($amaj -ne $hostMajor) -or ($amin -gt $hostMinor)) { [void]$warnings.Add("MOD_ADAPTER_UNSUPPORTED_API " + $mid + " apiVersion=" + $av) } } }
        if ($null -ne $doc.schemaVersion -and [int]$doc.schemaVersion -ne 1) { [void]$warnings.Add("MOD_ADAPTER_UNSUPPORTED_SCHEMA " + $mid + " schemaVersion=" + [string]$doc.schemaVersion) }
        foreach ($y in @($doc.yields)) { $ys = [string]$y; if ($ys -and ($features -notcontains $ys)) { [void]$warnings.Add("WARN_UNKNOWN_MOD_HINT " + $mid + " unknown-feature=" + $ys) } }
        $conf = @(); foreach ($c in @($doc.conflicts)) { if ($c) { $cid = [string]$c.id; $act = [string]$c.action; $conf += @{ id = $cid; action = $act }; if ($cid -and (-not ($Installed.ContainsKey($cid)))) { [void]$warnings.Add("WARN_UNKNOWN_MOD_HINT " + $mid + " unknown-conflict-mod=" + $cid) } } }
        $hints += [ordered]@{ modId = $mid; descriptor = ($modPath.Substring($gameRoot.TrimEnd([char]92, [char]47).Length + 1).Replace("\", "/") + "/" + $descriptor); id = $did; version = [string]$doc.version; apiVersion = $av; yields = @($doc.yields | ForEach-Object { [string]$_ }); conflicts = @($conf); adapterJar = [string]$doc.adapterJar }
    }
    return @{ Hints = @($hints); Warnings = @($warnings.ToArray()) }
}

Export-ModuleMember -Function *
