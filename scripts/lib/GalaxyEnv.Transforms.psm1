#requires -Version 5.1
# GalaxyEnv.Transforms.psm1 - plan hashing and property/diff helpers for StarCore environment (no launch-file transforms).
Set-StrictMode -Off

function Test-EnvMikoBatStarCoreRewritten([string]$Path) {
    if (-not $Path -or -not (Test-Path -LiteralPath $Path -PathType Leaf)) { return $false }
    $text = ''; try { $text = [System.IO.File]::ReadAllText($Path) } catch { return $false }
    return (($text -match '(?im)^\s*@TITLE\s+StarCore Engine Launcher\s*$') -and ($text -match 'GalaxyKernelLauncher\.exe') -and ($text -notmatch '(?i)jdk-25|Miko_Simple|Miko_Lite|vmparams'))
}

function Get-EnvLatestMikoBatBackup([string]$GameRoot) {
    if (-not $GameRoot) { return $null }
    $root = $GameRoot.TrimEnd([char]92, [char]47)
    if (-not (Test-Path -LiteralPath $root -PathType Container)) { return $null }
    $items = @(Get-ChildItem -LiteralPath $root -File -Filter 'Miko_Rouge.bat.bak-galaxykernel-*' -ErrorAction SilentlyContinue | Sort-Object Name -Descending)
    if ($items.Count -eq 0) { return $null }
    return $items[0]
}

function ConvertTo-EnvActionKey($a) { return ($a.Id + "|" + $a.Kind + "|" + $a.TargetRel + "|" + (ConvertTo-EnvJson $a.Data -Compress)) }

function Get-EnvPlanHash([object[]]$Actions, [string]$Mode, [string]$ManifestSha) {
    $parts = @()
    foreach ($a in @($Actions)) { $parts += (ConvertTo-EnvActionKey $a) }
    $text = $Mode + "|" + $ManifestSha + "|" + ($parts -join "`n")
    $sha = [System.Security.Cryptography.SHA256]::Create().ComputeHash([System.Text.Encoding]::UTF8.GetBytes($text))
    return ([System.BitConverter]::ToString($sha).Replace("-", ""))
}

function Get-EnvPropertiesTransform([string]$Path, [string[]]$Keys, [string]$RuleId) {
    $doc = Read-EnvTextDoc $Path
    $keySet = @{}; foreach ($k in @($Keys)) { $keySet[[string]$k] = $true }
    $outL = New-Object System.Collections.ArrayList; $outE = New-Object System.Collections.ArrayList; $removed = @()
    for ($i = 0; $i -lt $doc.Lines.Count; $i++) {
        $line = [string]$doc.Lines[$i]; $trim = $line.Trim()
        $key = ""
        if ($trim -and -not $trim.StartsWith("#") -and -not $trim.StartsWith("!")) { $eq = $trim.IndexOf("="); if ($eq -ge 1) { $key = $trim.Substring(0, $eq).Trim() } }
        if ($key -and $keySet.ContainsKey($key)) { $removed += @{ ruleId = $RuleId; line = $trim; lineNo = ($i + 1); key = $key }; continue }
        [void]$outL.Add($line); [void]$outE.Add([string]$doc.Endings[$i])
    }
    $newDoc = @{ Exists = $true; Bom = $doc.Bom; Lines = @($outL.ToArray()); Endings = @($outE.ToArray()); Eol = $doc.Eol }
    $changed = ($removed.Count -gt 0)
    return @{ Changed = $changed; Removed = $removed; Doc = $newDoc; Text = (Convert-EnvDocToString $newDoc); Before = (Convert-EnvDocToString $doc) }
}

function Get-EnvTextLineDiff([string]$OldText, [string]$NewText) {
    $a = @(); $b = @()
    if ($OldText) { $a = @($OldText -split "\r?\n") }
    if ($NewText) { $b = @($NewText -split "\r?\n") }
    $n = $a.Count; $m = $b.Count; $out = @()
    if ($n -eq 0 -and $m -eq 0) { return @() }
    if ($n -gt 400 -or $m -gt 400) {
        foreach ($x in $a) { if ($b -notcontains $x) { $out += ("- " + $x) } }
        foreach ($x in $b) { if ($a -notcontains $x) { $out += ("+ " + $x) } }
        return @($out)
    }
    $dp = New-Object "int[,]" ($n + 1), ($m + 1)
    for ($i = $n - 1; $i -ge 0; $i--) {
        for ($j = $m - 1; $j -ge 0; $j--) {
            if ($a[$i] -eq $b[$j]) { $dp[$i, $j] = $dp[($i + 1), ($j + 1)] + 1 }
            else { $x1 = $dp[($i + 1), $j]; $x2 = $dp[$i, ($j + 1)]; if ($x1 -ge $x2) { $dp[$i, $j] = $x1 } else { $dp[$i, $j] = $x2 } }
        }
    }
    $i = 0; $j = 0
    while (($i -lt $n) -and ($j -lt $m)) {
        if ($a[$i] -eq $b[$j]) { $i++; $j++ }
        elseif ($dp[($i + 1), $j] -ge $dp[$i, ($j + 1)]) { $out += ("- " + $a[$i]); $i++ }
        else { $out += ("+ " + $b[$j]); $j++ }
    }
    while ($i -lt $n) { $out += ("- " + $a[$i]); $i++ }
    while ($j -lt $m) { $out += ("+ " + $b[$j]); $j++ }
    return @($out)
}

function Get-EnvActionSchemaFields([hashtable]$Action, [hashtable]$Plan, [hashtable]$Context, [object]$Manifest) {
    $gameRoot = [string]$Context.GameRoot; $kind = [string]$Action.Kind
    $before = ""; $after = ""; $diff = @(); $backup = $true; $reqConsent = $false
    $sha = { param($txt) Get-EnvTextSha256 ([string]$txt) }
    $lines = { param($txt) if ($txt) { @([string]$txt -split "\r?\n").Count } else { 0 } }
    switch ($kind) {
        "edit-properties" {
            $path = [string]$Action.Data.Path; $oldText = [System.IO.File]::ReadAllText($path, [System.Text.Encoding]::UTF8)
            $tr = Get-EnvPropertiesTransform -Path $path -Keys @($Action.Data.Keys) -RuleId ([string]$Action.RuleId)
            $newText = [string]$tr.Text
            $before = ("sha256=" + (& $sha $oldText) + " lines=" + (& $lines $oldText)); $after = ("sha256=" + (& $sha $newText) + " lines=" + (& $lines $newText))
            $diff = @(Get-EnvTextLineDiff -OldText $oldText -NewText $newText)
        }
        "edit-properties-dups" {
            $path = [string]$Action.Data.Path; $doc = Read-EnvTextDoc $path; $oldText = Convert-EnvDocToString $doc
            $lastIdx = @{}; for ($i = 0; $i -lt $doc.Lines.Count; $i++) { $t = ([string]$doc.Lines[$i]).Trim(); if ($t -and -not $t.StartsWith("#") -and -not $t.StartsWith("!")) { $eq = $t.IndexOf("="); if ($eq -ge 1) { $lastIdx[$t.Substring(0, $eq).Trim()] = $i } } }
            $outL = New-Object System.Collections.ArrayList; $outE = New-Object System.Collections.ArrayList
            for ($i = 0; $i -lt $doc.Lines.Count; $i++) { $line = [string]$doc.Lines[$i]; $t = $line.Trim(); $key = ""; if ($t -and -not $t.StartsWith("#") -and -not $t.StartsWith("!")) { $eq = $t.IndexOf("="); if ($eq -ge 1) { $key = $t.Substring(0, $eq).Trim() } }; if ($key -and $lastIdx.ContainsKey($key) -and ([int]$lastIdx[$key] -ne $i)) { continue }; [void]$outL.Add($line); [void]$outE.Add([string]$doc.Endings[$i]) }
            $newDoc = @{ Exists = $true; Bom = $doc.Bom; Lines = @($outL.ToArray()); Endings = @($outE.ToArray()); Eol = $doc.Eol }; $newText = Convert-EnvDocToString $newDoc
            $before = ("sha256=" + (& $sha $oldText) + " lines=" + (& $lines $oldText)); $after = ("sha256=" + (& $sha $newText) + " lines=" + (& $lines $newText))
            $diff = @(Get-EnvTextLineDiff -OldText $oldText -NewText $newText)
        }
        "edit-enabled-mods" {
            $en = Read-EnvEnabledMods -GameRoot $gameRoot; $oldIds = @($en.Ids); $newIds = @($Action.Data.NewIds | ForEach-Object { [string]$_ })
            $before = "ids=" + ($oldIds -join ","); $after = "ids=" + ($newIds -join ",")
            foreach ($x in $oldIds) { if ($newIds -notcontains $x) { $diff += ("- " + $x) } }
            foreach ($x in $newIds) { if ($oldIds -notcontains $x) { $diff += ("+ " + $x) } }
            foreach ($d in @($Action.Data.Disabled)) { $rid = [string]$d.ruleId; foreach ($r in @($Plan.Overlap.rules)) { if ([string]$r.id -eq $rid -and [bool]$r.requiresConsent) { $reqConsent = $true } } }
        }
        "ensure-mod" {
            $liveVer = ""; $lv = Join-Path $gameRoot "mods\galaxy-kernel\engine-version.txt"; if (Test-Path -LiteralPath $lv) { try { $liveVer = ([System.IO.File]::ReadAllText($lv)).Trim() } catch { } }
            $pkgVer = ""; $pv = Join-Path ([string]$Action.Data.SourceDir) "engine-version.txt"; if (Test-Path -LiteralPath $pv) { try { $pkgVer = ([System.IO.File]::ReadAllText($pv)).Trim() } catch { } }
            $before = "mod-version=" + $liveVer; $after = "mod-version=" + $pkgVer; $diff = @("- mod-version=" + $liveVer, "+ mod-version=" + $pkgVer)
        }
        "ensure-mod-zip" { $before = "marker=absent"; $after = ("target=" + [string]$Action.Data.TargetRel); $diff = @("+ " + [string]$Action.Data.TargetRel) }
        "rewrite-miko-bat" {
            $pth = [string]$Action.Data.Path; $oldTxt = [System.IO.File]::ReadAllText($pth); $newTxt = [string]$Action.Data.NewContent
            $before = ("sha256=" + (& $sha $oldTxt) + " lines=" + (& $lines $oldTxt)); $after = ("sha256=" + (& $sha $newTxt) + " lines=" + (& $lines $newTxt))
            $diff = @(Get-EnvTextLineDiff -OldText $oldTxt -NewText $newTxt)
        }
        "restore-miko-bat" {
            $pth = [string]$Action.Data.Path; $bak = [string]$Action.Data.Backup
            $oldTxt = ''; if ($pth -and (Test-Path -LiteralPath $pth -PathType Leaf)) { $oldTxt = [System.IO.File]::ReadAllText($pth) }
            $newTxt = ''; if ($bak -and (Test-Path -LiteralPath $bak -PathType Leaf)) { $newTxt = [System.IO.File]::ReadAllText($bak) }
            $before = ("sha256=" + (& $sha $oldTxt) + " lines=" + (& $lines $oldTxt)); $after = ("sha256=" + (& $sha $newTxt) + " lines=" + (& $lines $newTxt))
            $diff = @(Get-EnvTextLineDiff -OldText $oldTxt -NewText $newTxt)
        }
        "cleanup-move" { $before = "exists:" + [string]$Action.Data.SourceRel; $after = "compat-backup"; $diff = @("- " + [string]$Action.Data.SourceRel, "+ compat-backup/" + [string]$Action.Data.Label) }
        "remove-path" { $before = "exists:" + [string]$Action.Data.Rel; $after = "compat-backup"; $diff = @("- " + [string]$Action.Data.Rel, "+ compat-backup/uninstall/" + [string]$Action.Data.Rel) }
        "patch-jar" { $before = "jar=unpatched"; $after = "jar=patched"; $diff = @("~ starfarer_obf.jar (converter patch)") }
        "restore-jar" { $before = "jar=patched"; $after = "jar=original"; $diff = @("~ starfarer_obf.jar (converter restore)"); $backup = $false }
        "inject-frfix" { $before = "jar=missing-frfix"; $after = "jar=frfix-injected"; $diff = @("~ starfarer_obf.jar (inject frfix/CsvFix.class)") }
        "repair-font-dds" { $cnt = [int]$Action.Data.StaleCount; $before = ("font-dds-stale=" + $cnt); $after = "font-dds-removed=" + $cnt; $diff = @("~ dds_metadata.json (remove stale font entries x" + $cnt + ")", "~ DDSCache/starsector-core/graphics/fonts stale .dds") }
        default { }
    }
    return @{ Before = $before; After = $after; Diff = @($diff); RequiresConsent = $reqConsent; Backup = $backup }
}

Export-ModuleMember -Function *
