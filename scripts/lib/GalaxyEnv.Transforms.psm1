#requires -Version 5.1
# GalaxyEnv.Transforms.psm1 - launch-file transforms and plan hashing helpers for StarCore environment.
Set-StrictMode -Off

#requires -Version 5.1
# GalaxyEnv.Engine.psm1 - detect, plan, transaction apply/verify/rollback/commit for StarCore environment.
Set-StrictMode -Off

function ConvertTo-EnvActionKey($a) { return ($a.Id + "|" + $a.Kind + "|" + $a.TargetRel + "|" + (ConvertTo-EnvJson $a.Data -Compress)) }

function Get-EnvPlanHash([object[]]$Actions, [string]$Mode, [string]$ManifestSha) {
    $parts = @()
    foreach ($a in @($Actions)) { $parts += (ConvertTo-EnvActionKey $a) }
    $text = $Mode + "|" + $ManifestSha + "|" + ($parts -join "`n")
    $sha = [System.Security.Cryptography.SHA256]::Create().ComputeHash([System.Text.Encoding]::UTF8.GetBytes($text))
    return ([System.BitConverter]::ToString($sha).Replace("-", ""))
}

function Test-EnvRequires([string]$Requires, [string]$GameRoot, [object[]]$PlannedComponents) {
    if (-not $Requires) { return $true }
    $parts = $Requires.Split(":")
    if ($parts.Length -lt 2) { return $false }
    $kind = $parts[0]; $value = $parts[1]
    if ($kind -eq "mod") {
        if (Test-Path -LiteralPath (Join-Path $GameRoot ("mods\" + $value))) { return $true }
        if (Test-Path -LiteralPath (Join-Path $GameRoot ("mods\" + $value.Replace("_", "-")))) { return $true }
        foreach ($c in @($PlannedComponents)) { if ([string]$c -eq ("mod:" + $value)) { return $true } }
        return $false
    }
    if ($kind -eq "dir") { if (Test-Path -LiteralPath (Join-Path $GameRoot ($value.Replace("/", "\")))) { return $true } }
    if ($kind -eq "file") { if (Test-Path -LiteralPath (Join-Path $GameRoot ($value.Replace("/", "\")))) { return $true } }
    foreach ($c in @($PlannedComponents)) {
        if (-not $c) { continue }
        if ($c.Contains($value) -or $value.Contains($c)) { return $true }
    }
    return $false
}

function Get-EnvAgentMatch([object]$Agent, [string]$Line, [string]$LineKind) {
    if ($Line -notmatch "^\s*-javaagent:") { return $false }
    if ($LineKind -eq "vmparams" -or $LineKind -eq "fr-vmparams" -or $LineKind -eq "miko") { }
    if ($Agent.match -and ($Line -match $Agent.match)) { return $true }
    return $false
}

function Get-EnvInsertIndex([string[]]$Lines) {
    for ($i = 0; $i -lt $Lines.Count; $i++) { if ($Lines[$i].Trim().StartsWith("-javaagent:")) { return $i } }
    for ($i = 0; $i -lt $Lines.Count; $i++) {
        $t = $Lines[$i].Trim()
        if ($t -match "^-classpath(\s|=)" -or $t -match "^-cp(\s|=)" -or $t -match "^--class-path(\s|=)") { return $i }
    }
    for ($i = 0; $i -lt $Lines.Count; $i++) { if ($Lines[$i] -match "StarfarerLauncher") { return $i } }
    return -1
}

function Add-EnvLineAt($Lines, $Ends, [int]$Index, [string]$Text, [string]$Eol) {
    $insertEnd = $Eol
    if ($Index -ge $Lines.Count) {
        if ($Lines.Count -gt 0 -and $Ends[$Ends.Count - 1] -eq "") { $Ends[$Ends.Count - 1] = $Eol; $insertEnd = "" }
        [void]$Lines.Add($Text); [void]$Ends.Add($insertEnd); return
    }
    if ($Index -gt 0 -and $Ends[$Index - 1] -eq "") { $Ends[$Index - 1] = $Eol; $insertEnd = "" }
    $Lines.Insert($Index, $Text); $Ends.Insert($Index, $insertEnd)
}

function Get-EnvJarToken([string]$Line) {
    $t = $Line.Trim()
    if ($t -notmatch "^-javaagent:(.+)$") { return "" }
    $body = $Matches[1]
    $eq = $body.IndexOf("=")
    if ($eq -ge 0) { $body = $body.Substring(0, $eq) }
    return $body.Trim().Trim([char]34).ToLowerInvariant()
}

# Transform a launch file (Miko_* / fr.vmparams / vmparams). Returns @{ Changed; Text; Bom; Removed; Kept; Warning; Warnings; Blocker; Doc }
# Unified managed agent order: galaxy-kernel-agent -> hypernova.agent.jar -> fr-resource-cache-agent.jar -> fr.jar; user custom agents keep original relative order; no duplicates.
function Get-EnvLaunchTransform([string]$GameRoot, [hashtable]$File, [object]$Manifest, [object[]]$OverlapRules, [bool]$UninstallMode, [string[]]$UninstallAgentIds, [string[]]$PlannedComponents) {
    $doc = Read-EnvTextDoc $File.Path
    $lines = New-Object System.Collections.ArrayList; foreach ($x in $doc.Lines) { [void]$lines.Add([string]$x) }
    $ends = New-Object System.Collections.ArrayList; foreach ($x in $doc.Endings) { [void]$ends.Add([string]$x) }
    $removed = @(); $kept = @(); $warnings = New-Object System.Collections.ArrayList; $agents = @($Manifest.agents)
    $leaf = [string]$File.Leaf; if ($File.ContainsKey('Rel') -and $File.Rel) { $leaf = [string]$File.Rel }
    $isMiko = ($File.Kind -eq 'miko'); $isFrVm = ($File.Kind -eq 'fr-vmparams'); $isVmRoot = ($File.Kind -eq 'vmparams')
    $isVm = ($isVmRoot -or $isFrVm)
    $canInsert = (($isMiko -or $isFrVm) -and (-not $UninstallMode))
    if ($File.Kind -eq 'other-txt') { return @{ Changed = $false; Removed = @(); Kept = @(@{ path = $leaf; reason = 'third-party-launch-file-readonly' }); Warning = ('third-party launch file kept read-only: ' + $leaf); Warnings = @(); Blocker = ''; Doc = $doc } }
    $conflictPatterns = @()
    if (-not $UninstallMode) { foreach ($rule in @($OverlapRules)) { foreach ($p in @($rule.agentPatterns)) { if ($p) { $conflictPatterns += $p } } } }
    $seenAgents = @{}; $seenTokens = @{}
    $outLines = New-Object System.Collections.ArrayList; $outEnds = New-Object System.Collections.ArrayList
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $line = [string]$lines[$i]; $end = [string]$ends[$i]; $trim = $line.Trim()
        if ($isMiko -or $isFrVm) {
            if ($UninstallMode -and $trim -match '^-javaagent:') {
                foreach ($aid in @($UninstallAgentIds)) {
                    $agent = $null; foreach ($a in $agents) { if ($a.id -eq $aid) { $agent = $a; break } }
                    if ($agent -and (($line -match $agent.match) -or ($agent.legacyMatch -and ($line -match $agent.legacyMatch)))) { $removed += @{ ruleId = 'UNINSTALL-AGENT'; line = $trim; lineNo = ($i + 1) }; $line = $null; break }
                }
            } elseif ($trim -match '^-javaagent:') {
                $isConflict = $false
                foreach ($cp in $conflictPatterns) { if ($cp -and ($line -match $cp)) { $isConflict = $true; break } }
                if ($isConflict) { $removed += @{ ruleId = 'HARM-CONFLICT-AGENT'; line = $trim; lineNo = ($i + 1) }; $line = $null }
                else {
                    $matchedAgent = $null; $isLegacy = $false
                    foreach ($a in $agents) {
                        if ($a.match -and ($line -match $a.match)) { $matchedAgent = $a; break }
                        if ($a.legacyMatch -and ($line -match $a.legacyMatch)) { $matchedAgent = $a; $isLegacy = $true; break }
                    }
                    if ($matchedAgent) {
                        $reqOk = Test-EnvRequires -Requires $matchedAgent.requires -GameRoot $GameRoot -PlannedComponents $PlannedComponents
                        $matchedId = [string]$matchedAgent.id
                        $jarOk = Test-EnvManagedJarAvailable -GameRoot $GameRoot -JarToken (Get-EnvJarToken $line) -Agent $matchedAgent -Manifest $Manifest -PlannedComponents $PlannedComponents
                        if (-not $jarOk) { $removed += @{ ruleId = 'HARM-BAD-AGENT-PATH'; line = $trim; lineNo = ($i + 1) }; [void]$warnings.Add('HARM_BAD_AGENT_PATH ' + $leaf + ' ' + $matchedId + ' jar=' + (Get-EnvJarToken $line)); $seenAgents[$matchedId] = $true; $line = $null }
                        elseif ($seenAgents.ContainsKey($matchedId)) { $removed += @{ ruleId = 'HARM-DUP-JAVAAGENT'; line = $trim; lineNo = ($i + 1) }; $line = $null }
                        elseif (-not $reqOk) { $kept += @{ path = $leaf; reason = ('agent-kept-component-absent:' + $matchedId) } }
                        else {
                            $seenAgents[$matchedId] = $true
                            if ($isLegacy -or ($matchedAgent.owned -and ($trim -ne ([string]$matchedAgent.line).Trim()))) { $line = $matchedAgent.line }
                            if ($trim -match '^-javaagent:') { $seenTokens[(Get-EnvJarToken $line)] = $true }
                        }
                    } else {
                        $tok = Get-EnvJarToken $line
                        if ($tok -and $seenTokens.ContainsKey($tok)) { $removed += @{ ruleId = 'HARM-DUP-JAVAAGENT'; line = $trim; lineNo = ($i + 1) }; $line = $null }
                        elseif ($tok) { $seenTokens[$tok] = $true }
                    }
                }
            } elseif ($line -match '-Dhypernova\.frameProbe=true\b') { $removed += @{ ruleId = 'HARM-HYPERNOVA-FRAMEPROBE'; line = $trim; lineNo = ($i + 1) }; $line = $null }
        } elseif ($isVmRoot) {
            if ($trim -match '^-javaagent:') {
                $isConflict = $false
                foreach ($cp in $conflictPatterns) { if ($cp -and ($line -match $cp)) { $isConflict = $true; break } }
                if ($isConflict) { $removed += @{ ruleId = 'HARM-CONFLICT-AGENT'; line = $trim; lineNo = ($i + 1) }; $line = $null }
                else {
                    $isOwned = $false
                    if (-not $UninstallMode) { foreach ($a in $agents) { if ($a.owned -and (($a.match -and ($line -match $a.match)) -or ($a.legacyMatch -and ($line -match $a.legacyMatch)))) { $isOwned = $true; break } } }
                    if ($isOwned) { $removed += @{ ruleId = 'OWNED-AGENT-VMPARAMS'; line = $trim; lineNo = ($i + 1) }; $line = $null }
                    elseif ($UninstallMode) {
                        foreach ($aid in @($UninstallAgentIds)) { $agent = $null; foreach ($a in $agents) { if ($a.id -eq $aid) { $agent = $a; break } }
                            if ($agent -and (($line -match $agent.match) -or ($agent.legacyMatch -and ($line -match $agent.legacyMatch)))) { $removed += @{ ruleId = 'UNINSTALL-AGENT'; line = $trim; lineNo = ($i + 1) }; $line = $null; break } }
                    }
                    if ($null -ne $line -and $trim -match '^-javaagent:') {
                        $matchedVm = $null; foreach ($a in $agents) { if (($a.match -and ($line -match $a.match)) -or ($a.legacyMatch -and ($line -match $a.legacyMatch))) { $matchedVm = $a; break } }
                        if ($matchedVm -and (-not $UninstallMode) -and (-not (Test-EnvManagedJarAvailable -GameRoot $GameRoot -JarToken (Get-EnvJarToken $line) -Agent $matchedVm -Manifest $Manifest -PlannedComponents $PlannedComponents))) { $removed += @{ ruleId = 'HARM-BAD-AGENT-PATH'; line = $trim; lineNo = ($i + 1) }; [void]$warnings.Add('HARM_BAD_AGENT_PATH ' + $leaf + ' ' + [string]$matchedVm.id + ' jar=' + (Get-EnvJarToken $line)); $line = $null }
                        elseif ($null -ne $line) {
                            $tok = Get-EnvJarToken $line
                            if ($tok -and $seenTokens.ContainsKey($tok)) { $removed += @{ ruleId = 'HARM-DUP-JAVAAGENT'; line = $trim; lineNo = ($i + 1) }; $line = $null }
                            elseif ($tok) { $seenTokens[$tok] = $true }
                        }
                    }
                }
            } elseif ($line -match '-Dhypernova\.frameProbe=true\b') { $removed += @{ ruleId = 'HARM-HYPERNOVA-FRAMEPROBE'; line = $trim; lineNo = ($i + 1) }; $line = $null }
        }
        if ($null -ne $line) { [void]$outLines.Add($line); [void]$outEnds.Add($end) }
    }
    if ($canInsert) {
        # 1) normalize order of existing managed agent lines among their slots (custom agents keep position)
        $slotOf = @{}; $slotIdx = New-Object System.Collections.ArrayList
        for ($i = 0; $i -lt $outLines.Count; $i++) {
            $t = ([string]$outLines[$i]).Trim(); if ($t -notmatch '^-javaagent:') { continue }
            foreach ($a in $agents) {
                if (($a.match -and ($t -match $a.match)) -or ($a.legacyMatch -and ($t -match $a.legacyMatch))) { $slotOf[[string]$a.id] = $i; [void]$slotIdx.Add($i); break }
            }
        }
        $movedOrder = $false; $fill = 0; $newLines = @{}; $newEnds = @{}
        foreach ($a in $agents) {
            $aid = [string]$a.id
            if (-not $slotOf.ContainsKey($aid)) { continue }
            $src = [int]$slotOf[$aid]; $dst = [int]$slotIdx[$fill]; $fill++
            if ($src -ne $dst) { $movedOrder = $true }
            $newLines[$dst] = [string]$outLines[$src]; $newEnds[$dst] = [string]$outEnds[$src]
        }
        if ($movedOrder) {
            foreach ($dst in @($newLines.Keys)) { $outLines[[int]$dst] = $newLines[$dst]; $outEnds[[int]$dst] = $newEnds[$dst] }
            [void]$warnings.Add('MANAGED_AGENT_ORDER_FIXED ' + $leaf)
        }
        # 2) insert missing managed agents in manifest order, relative to existing managed agent lines
        foreach ($a in $agents) {
            $aid = [string]$a.id
            if ($seenAgents.ContainsKey($aid)) { continue }
            $reqOk = Test-EnvRequires -Requires $a.requires -GameRoot $GameRoot -PlannedComponents $PlannedComponents
            if (-not $reqOk) { continue }
            if (-not (Test-EnvManagedJarAvailable -GameRoot $GameRoot -JarToken (Get-EnvJarToken ([string]$a.line)) -Agent $a -Manifest $Manifest -PlannedComponents $PlannedComponents)) { continue }
            $posA = -1; for ($k = 0; $k -lt $agents.Count; $k++) { if ([string]$agents[$k].id -eq $aid) { $posA = $k; break } }
            $insertIdx = -1; $lastManaged = -1
            for ($i = 0; $i -lt $outLines.Count; $i++) {
                $t = ([string]$outLines[$i]).Trim(); if ($t -notmatch '^-javaagent:') { continue }
                $matchedId = ''; foreach ($b in $agents) { if (($b.match -and ($t -match $b.match)) -or ($b.legacyMatch -and ($t -match $b.legacyMatch))) { $matchedId = [string]$b.id; break } }
                if (-not $matchedId) { continue }
                $posB = -1; for ($k = 0; $k -lt $agents.Count; $k++) { if ([string]$agents[$k].id -eq $matchedId) { $posB = $k; break } }
                $lastManaged = $i
                if ($posB -gt $posA) { $insertIdx = $i; break }
            }
            if ($insertIdx -lt 0 -and $lastManaged -ge 0) { $insertIdx = $lastManaged + 1 }
            if ($insertIdx -lt 0) { $insertIdx = Get-EnvInsertIndex -Lines @($outLines.ToArray()) }
            if ($insertIdx -lt 0) { return @{ Changed = $false; Removed = $removed; Kept = $kept; Warning = ('NO_INSERTION_POINT ' + $leaf); Warnings = @($warnings); Blocker = ('NO_INSERTION_POINT ' + $leaf); Doc = $doc } }
            Add-EnvLineAt -Lines $outLines -Ends $outEnds -Index $insertIdx -Text ([string]$a.line) -Eol $doc.Eol
            $seenAgents[$aid] = $true
        }
    }
    $newDoc = @{ Exists = $true; Bom = $doc.Bom; Lines = @($outLines.ToArray()); Endings = @($outEnds.ToArray()); Eol = $doc.Eol }
    $oldText = Convert-EnvDocToString $doc; $newText = Convert-EnvDocToString $newDoc
    $changed = ($oldText -ne $newText)
    return @{ Changed = $changed; Removed = $removed; Kept = $kept; Warning = ''; Warnings = @($warnings); Blocker = ''; Doc = $newDoc; Text = $newText; Before = $oldText }
}

function Get-EnvBatTransform([string]$GameRoot, [hashtable]$File, [object]$Manifest) {
    $raw = [System.IO.File]::ReadAllText($File.Path, [System.Text.Encoding]::UTF8)
    $marker = [string]$Manifest.launchFiles.batTemplateMarker
    $newDir = [string]$Manifest.runtime.dir
    if (-not $marker -or $raw.IndexOf($marker) -lt 0) { return @{ Changed = $false; Warning = "Miko_Rouge.bat is user-customized; not modified"; Doc = $null } }
    if ($raw.IndexOf("jdk-28+13") -lt 0) { return @{ Changed = $false; Warning = ""; Doc = $null } }
    $newRaw = $raw.Replace("jdk-28+13", $newDir)
    return @{ Changed = $true; Warning = ""; Text = $newRaw; Bom = $false; Doc = $null }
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

Export-ModuleMember -Function *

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

function Test-EnvManagedJarAvailable([string]$GameRoot, [string]$JarToken, [object]$Agent, [object]$Manifest, [string[]]$PlannedComponents) {
    $token = ([string]$JarToken).Trim().Trim([char]34)
    if (-not $token) { return $true }
    $rel = $token.Replace("/", "\")
    $cands = @()
    if ([System.IO.Path]::IsPathRooted($rel)) { $cands += $rel }
    else { $cands += (Join-Path (Join-Path $GameRoot "starsector-core") $rel); $cands += (Join-Path $GameRoot $rel) }
    foreach ($c in $cands) { try { $full = [System.IO.Path]::GetFullPath($c); if (Test-Path -LiteralPath $full -PathType Leaf) { return $true } } catch { } }
    if ($Agent) {
        $aid = [string]$Agent.id
        if ($aid -eq "galaxy-kernel" -and (@($PlannedComponents) -contains ("mod:" + [string]$Manifest.mod.id))) { return $true }
        foreach ($comp in @($Manifest.components)) {
            if (@($PlannedComponents) -contains [string]$comp.marker) {
                if ($aid -eq "hypernova" -and [string]$comp.id -eq "hypernova") { return $true }
                if (($aid -eq "fr" -or $aid -eq "fr-cache") -and [string]$comp.id -eq "fr") { return $true }
            }
        }
    }
    return $false
}

function Get-EnvLaunchChainAudit([string]$GameRoot, [object]$Manifest, [object[]]$LaunchFiles, [string[]]$PlannedComponents) {
    $warnings = New-Object System.Collections.ArrayList
    $agents = @($Manifest.agents)
    $expected = @(); foreach ($a in $agents) { if (Test-EnvRequires -Requires $a.requires -GameRoot $GameRoot -PlannedComponents $PlannedComponents) { $expected += [string]$a.id } }
    $known = @{}; foreach ($lf in @($LaunchFiles)) { if ($lf -and $lf.Path) { $known[$lf.Path.ToLowerInvariant()] = $true } }
    $targets = @()
    foreach ($lf in @($LaunchFiles)) {
        if (-not $lf) { continue }
        if ([string]$lf.Kind -eq "other-txt") { continue }
        if ([string]$lf.Kind -eq "bat") { $targets += @{ Path = [string]$lf.Path; Rel = "Miko_Rouge.bat"; Kind = "bat"; Known = $true } }
        else { $rel = $(if ($lf.ContainsKey("Rel") -and $lf.Rel) { [string]$lf.Rel } else { [string]$lf.Leaf }); $targets += @{ Path = [string]$lf.Path; Rel = $rel; Kind = [string]$lf.Kind; Known = $true } }
    }
    foreach ($cd in @($GameRoot, (Join-Path $GameRoot "starsector-core"))) {
        if (-not (Test-Path -LiteralPath $cd -PathType Container)) { continue }
        foreach ($cf in @(Get-ChildItem -LiteralPath $cd -File -ErrorAction SilentlyContinue | Where-Object { $_.Extension -eq ".bat" -or $_.Extension -eq ".txt" })) {
            if ($known.ContainsKey($cf.FullName.ToLowerInvariant())) { continue }
            $targets += @{ Path = $cf.FullName; Rel = $cf.FullName.Substring($GameRoot.TrimEnd([char]92, [char]47).Length + 1).Replace("\\", "/"); Kind = "chain"; Known = $false }
        }
    }
    foreach ($tf in $targets) {
        if (-not (Test-Path -LiteralPath $tf.Path -PathType Leaf)) { continue }
        $txt = ""; try { $txt = [System.IO.File]::ReadAllText($tf.Path, [System.Text.Encoding]::UTF8) } catch { continue }
        $hasLauncher = ($txt.IndexOf("StarfarerLauncher") -ge 0)
        if ($tf.Kind -eq "chain") { if (-not $hasLauncher) { continue } }
        if ($tf.Kind -eq "bat") { if (-not ($hasLauncher -or ($txt.IndexOf("-javaagent:") -ge 0))) { continue } }
        $counts = @{}; $ranks = @(); $tokens = @{}
        foreach ($ln in @($txt -split "\r?\n")) {
            foreach ($jm in [regex]::Matches($ln, '-javaagent:([^\s"'']+)')) {
                $tok = $jm.Value; $hit = $null
                foreach ($a in $agents) { if (($a.match -and ($tok -match $a.match)) -or ($a.legacyMatch -and ($tok -match $a.legacyMatch))) { $hit = $a; break } }
                if ($hit) { $hid = [string]$hit.id; if ($counts.ContainsKey($hid)) { $counts[$hid] = [int]$counts[$hid] + 1 } else { $counts[$hid] = 1; $ranks += [array]::IndexOf(@($agents | ForEach-Object { [string]$_.id }), $hid) }; $tk = (Get-EnvJarToken $tok); if ($tk) { if ($tokens.ContainsKey($tk)) { $tokens[$tk] = [int]$tokens[$tk] + 1 } else { $tokens[$tk] = 1 } } }
            }
        }
        $missing = @(); foreach ($eid in $expected) { if (-not $counts.ContainsKey($eid)) { $missing += $eid } }
        $dups = @(); foreach ($k in @($counts.Keys)) { if ([int]$counts[$k] -gt 1) { $dups += ([string]$k + ":" + [int]$counts[$k]) } }
        foreach ($tk in @($tokens.Keys)) { if ([int]$tokens[$tk] -gt 1 -and ($dups -join ",") -notmatch [regex]::Escape($tk)) { $dups += ("jar:" + $tk + ":" + [int]$tokens[$tk]) } }
        $orderBad = $false; for ($ri = 1; $ri -lt $ranks.Count; $ri++) { if ($ranks[$ri] -lt $ranks[$ri - 1]) { $orderBad = $true } }
        $checkMissing = ($tf.Kind -ne "vmparams")
        if ($checkMissing -and (($missing.Count -gt 0) -or ($dups.Count -gt 0) -or $orderBad)) {
            $mStr = $(if ($missing.Count -gt 0) { $missing -join "," } else { "none" })
            $dStr = $(if ($dups.Count -gt 0) { ($dups | Sort-Object) -join "," } else { "none" })
            $oStr = $(if ($orderBad) { "bad" } else { "ok" })
            if ($tf.Known) { [void]$warnings.Add("WARN_LAUNCH_CHAIN " + $tf.Rel + " missing=" + $mStr + " order=" + $oStr + " dup=" + $dStr + " (audit)") }
            else { [void]$warnings.Add("WARN_ONLY_LAUNCH_CHAIN " + $tf.Rel + " missing=" + $mStr + " order=" + $oStr + " dup=" + $dStr + " (not modified)") }
        } elseif (-not $checkMissing -and (($dups.Count -gt 0) -or $orderBad)) {
            $dStr = $(if ($dups.Count -gt 0) { ($dups | Sort-Object) -join "," } else { "none" }); $oStr = $(if ($orderBad) { "bad" } else { "ok" })
            if ($tf.Known) { [void]$warnings.Add("WARN_LAUNCH_CHAIN " + $tf.Rel + " missing=none order=" + $oStr + " dup=" + $dStr + " (audit)") }
            else { [void]$warnings.Add("WARN_ONLY_LAUNCH_CHAIN " + $tf.Rel + " missing=none order=" + $oStr + " dup=" + $dStr + " (not modified)") }
        }
    }
    return @($warnings.ToArray())
}

function Get-EnvActionSchemaFields([hashtable]$Action, [hashtable]$Plan, [hashtable]$Context, [object]$Manifest) {
    $gameRoot = [string]$Context.GameRoot; $kind = [string]$Action.Kind
    $before = ""; $after = ""; $diff = @(); $backup = $true; $reqConsent = $false
    $sha = { param($txt) Get-EnvTextSha256 ([string]$txt) }
    $lines = { param($txt) if ($txt) { @([string]$txt -split "\r?\n").Count } else { 0 } }
    switch ($kind) {
        "edit-launchfile" {
            $path = [string]$Action.Data.Path; $leaf = [string]$Action.Data.Leaf; $kindLf = [string]$Action.Data.Kind; $rel = [string]$Action.Data.Rel
            if (Test-Path -LiteralPath $path -PathType Leaf) {
                $oldText = [System.IO.File]::ReadAllText($path, [System.Text.Encoding]::UTF8)
                $lf = @{ Path = $path; Leaf = $leaf; Kind = $kindLf; Rel = $rel }
                $tr = Get-EnvLaunchTransform -GameRoot $gameRoot -File $lf -Manifest $Manifest -OverlapRules @($Plan.Overlap.rules) -UninstallMode ($Plan.Mode -eq "Uninstall") -UninstallAgentIds @($Plan.UninstallAgentIds) -PlannedComponents @($Plan.PlannedComponents)
                $newText = [string]$tr.Text
                $before = ("sha256=" + (& $sha $oldText) + " lines=" + (& $lines $oldText))
                $after = ("sha256=" + (& $sha $newText) + " lines=" + (& $lines $newText))
                $diff = @(Get-EnvTextLineDiff -OldText $oldText -NewText $newText)
            } else {
                $before = "missing:" + $rel; $after = "created by deferred action:" + $rel
                $diff = @("+ " + $rel + " (managed agents)")
            }
        }
        "edit-bat" {
            $path = [string]$Action.Data.Path; $oldText = [System.IO.File]::ReadAllText($path, [System.Text.Encoding]::UTF8)
            $bt = Get-EnvBatTransform -GameRoot $gameRoot -File @{ Path = $path; Leaf = "Miko_Rouge.bat"; Kind = "bat" } -Manifest $Manifest
            $newText = [string]$bt.Text
            $before = ("sha256=" + (& $sha $oldText) + " lines=" + (& $lines $oldText)); $after = ("sha256=" + (& $sha $newText) + " lines=" + (& $lines $newText))
            $diff = @(Get-EnvTextLineDiff -OldText $oldText -NewText $newText)
        }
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
        "ensure-jdk" { $before = "java-missing-or-old"; $after = ("jdk=" + [string]$Action.Data.DirName); $diff = @("+ " + [string]$Action.Data.DirName) }
        "ensure-mod" {
            $liveVer = ""; $lv = Join-Path $gameRoot "mods\galaxy-kernel\engine-version.txt"; if (Test-Path -LiteralPath $lv) { try { $liveVer = ([System.IO.File]::ReadAllText($lv)).Trim() } catch { } }
            $pkgVer = ""; $pv = Join-Path ([string]$Action.Data.SourceDir) "engine-version.txt"; if (Test-Path -LiteralPath $pv) { try { $pkgVer = ([System.IO.File]::ReadAllText($pv)).Trim() } catch { } }
            $before = "mod-version=" + $liveVer; $after = "mod-version=" + $pkgVer; $diff = @("- mod-version=" + $liveVer, "+ mod-version=" + $pkgVer)
        }
        "ensure-mod-zip" { $before = "marker=absent"; $after = ("target=" + [string]$Action.Data.TargetRel); $diff = @("+ " + [string]$Action.Data.TargetRel) }
        "cleanup-move" { $before = "exists:" + [string]$Action.Data.SourceRel; $after = "compat-backup"; $diff = @("- " + [string]$Action.Data.SourceRel, "+ compat-backup/" + [string]$Action.Data.Label) }
        "remove-path" { $before = "exists:" + [string]$Action.Data.Rel; $after = "compat-backup"; $diff = @("- " + [string]$Action.Data.Rel, "+ compat-backup/uninstall/" + [string]$Action.Data.Rel) }
        "patch-jar" { $before = "jar=unpatched"; $after = "jar=patched"; $diff = @("~ starfarer_obf.jar (converter patch)") }
        "restore-jar" { $before = "jar=patched"; $after = "jar=original"; $diff = @("~ starfarer_obf.jar (converter restore)"); $backup = $false }
        default { }
    }
    return @{ Before = $before; After = $after; Diff = @($diff); RequiresConsent = $reqConsent; Backup = $backup }
}

Export-ModuleMember -Function *
