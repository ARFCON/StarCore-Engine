#requires -Version 5.1
# GalaxyEnv.Common.psm1 - read-only contract helpers, text preservation, JSON, mod discovery.
Set-StrictMode -Off

function Read-EnvJson([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path)) { throw ("ENV_JSON_MISSING " + $Path) }
    $raw = [System.IO.File]::ReadAllText($Path, [System.Text.Encoding]::UTF8)
    try { return ($raw | ConvertFrom-Json) } catch { throw ("ENV_JSON_INVALID " + $Path + ": " + $_.Exception.Message) }
}

function ConvertTo-EnvJson($Value, [switch]$Compress) {
    if ($null -eq $Value) { return 'null' }
    if (($Value -is [System.Array]) -and ($Value.Length -eq 0)) { return '[]' }
    if ($Compress) { return (ConvertTo-Json -InputObject $Value -Depth 20 -Compress) }
    return (ConvertTo-Json -InputObject $Value -Depth 20)
}

function ConvertTo-EnvJsonString([string]$Text) {
    if ($null -eq $Text) { return "" }
    $bs = [string][char]92; $dq = [string][char]34; $s = $Text.Replace($bs, ($bs + $bs)).Replace($dq, ($bs + $dq))
    $s = $s.Replace([string][char]13, ($bs + "r")).Replace([string][char]10, ($bs + "n")).Replace([string][char]9, ($bs + "t"))
    return ('"' + $s + '"')
}

function ConvertTo-EnvJsonArray([string[]]$Items) {
    $parts = @()
    foreach ($item in @($Items)) { $parts += (ConvertTo-EnvJsonString ([string]$item)) }
    return ("[" + ($parts -join ",") + "]")
}

function Get-EnvFileSha256([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path)) { return "" }
    return (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash
}

function Get-EnvJarSourceFingerprint([string]$PackageRoot, $Manifest) {
    $parts = New-Object System.Collections.ArrayList
    $engineVersion = if ($Manifest) { [string]$Manifest.engineVersion } else { "" }
    $convScript = "scripts/Convert-GalaxyKernel.ps1"
    $convJar = "dist/galaxy-converter.jar"
    $modPkg = "mod/galaxy-kernel"
    if ($Manifest) {
        if ($Manifest.jar -and $Manifest.jar.converterScript) { $convScript = [string]$Manifest.jar.converterScript }
        if ($Manifest.jar -and $Manifest.jar.converterJar) { $convJar = [string]$Manifest.jar.converterJar }
        if ($Manifest.mod -and $Manifest.mod.packageDir) { $modPkg = [string]$Manifest.mod.packageDir }
    }
    $rels = @($convScript, $convJar, (($modPkg.TrimEnd('/')) + '/agent/galaxy-kernel-agent.jar'), (($modPkg.TrimEnd('/')) + '/config/galaxy-kernel.properties'))
    foreach ($rel in $rels) {
        $norm = $rel.Replace('/', '\')
        $p = Join-Path $PackageRoot $norm
        $h = "MISSING"
        if (Test-Path -LiteralPath $p -PathType Leaf) { $h = Get-EnvFileSha256 $p }
        [void]$parts.Add($rel + '=' + $h)
    }
    [void]$parts.Add('engineVersion=' + $engineVersion)
    return (Get-EnvTextSha256 ($parts -join "`n"))
}

function Write-EnvTextAtomic([string]$Path, [string]$Text, [bool]$Bom = $false) {
    $dir = Split-Path -Parent $Path
    if ($dir -and -not (Test-Path -LiteralPath $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
    $enc = New-Object System.Text.UTF8Encoding($Bom)
    $tmp = $Path + ".tmp." + [Guid]::NewGuid().ToString("N").Substring(0, 8)
    [System.IO.File]::WriteAllText($tmp, $Text, $enc)
    Move-Item -LiteralPath $tmp -Destination $Path -Force
}

function Write-EnvJsonAtomic([string]$Path, [object]$Value) {
    Write-EnvTextAtomic -Path $Path -Text ((ConvertTo-EnvJson $Value) + [Environment]::NewLine) -Bom $false
}

function Read-EnvTextDoc([string]$Path) {
    $bytes = [System.IO.File]::ReadAllBytes($Path)
    $bom = $false; $offset = 0
    if ($bytes.Length -ge 3 -and $bytes[0] -eq 0xEF -and $bytes[1] -eq 0xBB -and $bytes[2] -eq 0xBF) { $bom = $true; $offset = 3 }
    $text = [System.Text.Encoding]::UTF8.GetString($bytes, $offset, $bytes.Length - $offset)
    $CR = [char]13; $LF = [char]10
    $lines = New-Object System.Collections.ArrayList; $ends = New-Object System.Collections.ArrayList
    $i = 0; $crlf = 0; $lfOnly = 0
    while ($i -lt $text.Length) {
        $j = $i
        while ($j -lt $text.Length -and $text[$j] -ne $CR -and $text[$j] -ne $LF) { $j++ }
        $line = $text.Substring($i, $j - $i)
        $end = ""
        if ($j -lt $text.Length) {
            if ($text[$j] -eq $CR -and ($j + 1) -lt $text.Length -and $text[$j + 1] -eq $LF) { $end = ([string]$CR + [string]$LF); $j += 2; $crlf++ }
            else { $end = [string]$text[$j]; $j++; if ($text[$j - 1] -eq $LF) { $lfOnly++ } }
        }
        [void]$lines.Add($line); [void]$ends.Add($end); $i = $j
    }
    $dominant = ([string]$CR + [string]$LF)
    if ($lfOnly -gt $crlf) { $dominant = [string]$LF }
    return @{ Exists = $true; Bom = $bom; Lines = @($lines.ToArray()); Endings = @($ends.ToArray()); Eol = $dominant }
}

function Convert-EnvDocToString([hashtable]$Doc) {
    $sb = New-Object System.Text.StringBuilder
    $lines = @($Doc.Lines); $ends = @($Doc.Endings)
    for ($i = 0; $i -lt $lines.Count; $i++) {
        [void]$sb.Append([string]$lines[$i])
        if ($i -lt $ends.Count) { [void]$sb.Append([string]$ends[$i]) }
    }
    return $sb.ToString()
}

function Write-EnvTextDoc([string]$Path, [hashtable]$Doc) {
    Write-EnvTextAtomic -Path $Path -Text (Convert-EnvDocToString $Doc) -Bom ([bool]$Doc.Bom)
}

function Copy-EnvDoc([hashtable]$Doc) {
    return @{ Exists = $true; Bom = $Doc.Bom; Lines = @($Doc.Lines); Endings = @($Doc.Endings); Eol = $Doc.Eol }
}

function Get-EnvRelPath([string]$Root, [string]$Path) {
    $r = [System.IO.Path]::GetFullPath($Root).TrimEnd([char]92, [char]47)
    $p = [System.IO.Path]::GetFullPath($Path)
    if ($p.Length -le $r.Length) { return "" }
    if ($p.Substring(0, $r.Length).ToLowerInvariant() -ne $r.ToLowerInvariant()) { return "" }
    return $p.Substring($r.Length).TrimStart([char]92, [char]47).Replace([char]92, [char]47)
}

function Test-EnvPathSafe([string]$Root, [string]$Path) {
    try {
        $rel = Get-EnvRelPath -Root $Root -Path $Path
        if (-not $rel) { return $false }
        $full = [System.IO.Path]::GetFullPath($Path)
        if (-not $full.ToLowerInvariant().StartsWith(([System.IO.Path]::GetFullPath($Root).TrimEnd([char]92, [char]47).ToLowerInvariant() + [string][char]92))) { return $false }
        $segs = $rel.Split([char]47)
        if ($segs -contains "..") { return $false }
        $low = $rel.ToLowerInvariant()
        if ($low -eq "saves" -or $low.StartsWith("saves/")) { return $false }
        if ($low -eq "screenshots" -or $low.StartsWith("screenshots/")) { return $false }
        if ($low.StartsWith("fr-resource-cache/") -or $low -eq "fr-resource-cache") { return $false }
        if ($low.StartsWith("mods/ddscache/") -or $low -eq "mods/ddscache") { return $false }
        if ($low.StartsWith("mods/") -and $low -ne "mods/enabled_mods.json" -and -not $low.StartsWith("mods/galaxy-kernel/")) { return $false }
        return $true
    } catch { return $false }
}

function Get-EnvManifest([string]$PackageRoot, [string]$GameRoot, [string]$ConfigDir) {
    $candidates = @()
    if ($ConfigDir) { $candidates += (Join-Path $ConfigDir "env-manifest.json") }
    if ($PackageRoot) { $candidates += (Join-Path $PackageRoot "config\env-manifest.json") }
    if ($GameRoot) {
        $candidates += (Join-Path $GameRoot "mods\galaxy-kernel\config\env-manifest.json")
        $candidates += (Join-Path $GameRoot "config\env-manifest.json")
    }
    $candidates += (Join-Path $PSScriptRoot "..\..\config\env-manifest.json")
    for ($i = 0; $i -lt $candidates.Count; $i++) {
        if (Test-Path -LiteralPath $candidates[$i]) {
            $m = Read-EnvJson $candidates[$i]
            return @{ Manifest = $m; Path = $candidates[$i]; Sha256 = (Get-EnvFileSha256 $candidates[$i]); Source = "file" }
        }
    }
    $fallback = [pscustomobject]@{
        schema = 1; engineVersion = "0.80.2"
        mod = [pscustomobject]@{ id = "galaxy_kernel"; dir = "mods/galaxy-kernel"; packageDir = "mod/galaxy-kernel"; versionFile = "engine-version.txt"; modInfo = "mod_info.json" }
        paths = [pscustomobject]@{ tmpDir = ".galaxy-kernel-tmp"; lock = ".galaxy-kernel-tmp/env.lock"; stateDir = "starcore-data/env"; lastApply = "starcore-data/env/last-apply.json"; logsDir = "starcore-data/logs"; disabledMods = "starcore-data/disabled-mods.json"; migrationsState = "starcore-data/migrations-state.json"; compatBackups = "starcore-data/backups" }
        backup = [pscustomobject]@{ suffix = ".bak-galaxykernel-"; keepPerFile = 2 }
        compat = [pscustomobject]@{ rulesFile = "config/migrations.json"; overlapRulesFile = "config/overlap-mod-rules.json"; autoDisableOverlap = $true }
        jar = [pscustomobject]@{ stateFile = "starsector-core/starfarer_obf.jar.galaxy-kernel.state"; converterScript = "scripts/Convert-GalaxyKernel.ps1"; converterJar = "dist/galaxy-converter.jar" }
        components = @()
    }
    return @{ Manifest = $fallback; Path = ""; Sha256 = ""; Source = "fallback" }
}

function Get-EnvRulesFile([string]$PackageRoot, [string]$GameRoot, [string]$ConfigDir, [string]$Rel) {
    $candidates = @()
    if ($ConfigDir) { $candidates += (Join-Path $ConfigDir (Split-Path -Leaf $Rel)) }
    if ($PackageRoot) { $candidates += (Join-Path $PackageRoot ($Rel.Replace("/", "\"))) }
    if ($GameRoot) { $candidates += (Join-Path $GameRoot ("mods\galaxy-kernel\" + $Rel.Replace("/", "\"))) }
    $candidates += (Join-Path $PSScriptRoot ("..\..\" + $Rel.Replace("/", "\")))
    foreach ($c in $candidates) { if ($c -and (Test-Path -LiteralPath $c)) { return $c } }
    return ""
}

function Get-EnvMods([string]$GameRoot) {
    $result = @{}
    $modsDir = Join-Path $GameRoot "mods"
    if (-not (Test-Path -LiteralPath $modsDir)) { return $result }
    foreach ($dir in @(Get-ChildItem -LiteralPath $modsDir -Directory -ErrorAction SilentlyContinue)) {
        $info = Join-Path $dir.FullName "mod_info.json"
        if (-not (Test-Path -LiteralPath $info)) { continue }
        try {
            $raw = [System.IO.File]::ReadAllText($info, [System.Text.Encoding]::UTF8)
            $id = ""; $name = ""; $version = ""; $deps = @()
            if ($raw -match '"id"\s*:\s*"([^"]+)"') { $id = $Matches[1] }
            if ($raw -match '"name"\s*:\s*"([^"]+)"') { $name = $Matches[1] }
            if ($raw -match '"version"\s*:\s*"([^"]+)"') { $version = $Matches[1] }
            $dm = [regex]::Match($raw, '"dependencies"\s*:\s*\[(.*?)\]', [System.Text.RegularExpressions.RegexOptions]::Singleline)
            if ($dm.Success) { foreach ($m in [regex]::Matches($dm.Groups[1].Value, '"id"\s*:\s*"([^"]+)"')) { $deps += $m.Groups[1].Value } }
            if ($id) { $result[$id] = @{ Id = $id; Name = $name; Version = $version; Deps = @($deps); Dir = $dir.Name; Path = $dir.FullName } }
        } catch { }
    }
    return $result
}

function Read-EnvEnabledMods([string]$GameRoot) {
    $path = Join-Path (Join-Path $GameRoot "mods") "enabled_mods.json"
    if (-not (Test-Path -LiteralPath $path)) { return @{ Path = $path; Exists = $false; Ids = @(); Raw = "" } }
    $raw = [System.IO.File]::ReadAllText($path, [System.Text.Encoding]::UTF8)
    try { $doc = $raw | ConvertFrom-Json } catch { throw ("ENV_ENABLED_MODS_INVALID " + $path + ": " + $_.Exception.Message) }
    if ($null -eq $doc -or -not ($doc -is [pscustomobject])) { throw ("ENV_ENABLED_MODS_INVALID " + $path + ": root is not an object") }
    $ids = @()
    if ($doc.PSObject.Properties.Name -contains "enabledMods" -and $null -ne $doc.enabledMods) {
        foreach ($x in @($doc.enabledMods)) { if ($null -ne $x) { $ids += [string]$x } }
    }
    return @{ Path = $path; Exists = $true; Ids = @($ids); Raw = $raw; Doc = $doc }
}

function Set-EnvEnabledModsRaw([string]$Path, [string[]]$Ids, [string]$OldRaw) {
    $arr = ConvertTo-EnvJsonArray -Items @($Ids)
    $raw = $OldRaw
    $pat = '("enabledMods"\s*:\s*)\[[^\]]*\]'
    if ([regex]::IsMatch($raw, $pat, [System.Text.RegularExpressions.RegexOptions]::Singleline)) {
        $raw = [regex]::Replace($raw, $pat, { param($m) $m.Groups[1].Value + $arr }, [System.Text.RegularExpressions.RegexOptions]::Singleline)
    } else {
        $member = '"enabledMods": ' + $arr
        $one = "{}"
        if ($raw.Trim() -eq "{}" -or $raw.Trim() -eq "{ }") {
            $raw = "{" + [Environment]::NewLine + "  " + $member + [Environment]::NewLine + "}" + [Environment]::NewLine
        } else {
            $idx = $raw.LastIndexOf("}")
            if ($idx -lt 0) { throw ("ENV_ENABLED_MODS_INVALID " + $Path + ": cannot find closing brace") }
            $before = $raw.Substring(0, $idx).TrimEnd()
            $sep = ","
            if ($before.EndsWith("{")) { $sep = "" }
            $raw = $before + $sep + [Environment]::NewLine + "  " + $member + [Environment]::NewLine + "}" + [Environment]::NewLine
        }
    }
    Write-EnvTextAtomic -Path $Path -Text $raw -Bom $false
}

function Merge-EnvProperties([string]$DefaultText, [string]$UserText) {
    # User config preservation: keep user text (values/unknown keys/order/comments/EOL); append defaults missing from user.
    # Safety keys with new defaults override old shipped defaults (e.g. aggressive FLEET/MARKET parallel false after crash fixes).
    if (-not $UserText) { return $DefaultText }
    if (-not $DefaultText) { return $UserText }
    $forceKeys = @('aggressiveCampaignParallel', 'aggressiveMarketParallel', 'aggressiveManagerParallel', 'aggressiveEntityParallel', 'aggressiveScriptParallel', 'mergeMarketPhases')
    $defaultValues = @{}
    foreach ($line in @($DefaultText -split "\r?\n")) {
        $t = $line.Trim()
        if (-not $t -or $t.StartsWith('#') -or $t.StartsWith('!')) { continue }
        $idx = $t.IndexOf('='); if ($idx -lt 1) { continue }
        $defaultValues[$t.Substring(0, $idx).Trim()] = $t.Substring($idx + 1).Trim()
    }
    $userLines = @($UserText -split "\r?\n")
    $userKeys = New-Object System.Collections.Generic.HashSet[string]
    $changed = $false
    for ($i = 0; $i -lt $userLines.Count; $i++) {
        $line = $userLines[$i]
        $t = $line.Trim()
        if (-not $t -or $t.StartsWith('#') -or $t.StartsWith('!')) { continue }
        $idx = $line.IndexOf('='); if ($idx -lt 1) { continue }
        $k = $line.Substring(0, $idx).Trim()
        [void]$userKeys.Add($k)
        if (($forceKeys -contains $k) -and $defaultValues.ContainsKey($k)) {
            $forced = $line.Substring(0, $idx + 1) + $defaultValues[$k]
            if ($forced -ne $line) { $userLines[$i] = $forced; $changed = $true }
        }
    }
    $eol = "`n"
    if ($UserText.IndexOf("`r`n") -ge 0) { $eol = "`r`n" }
    $addLines = @(); $seenDefault = New-Object System.Collections.Generic.HashSet[string]
    foreach ($line in @($DefaultText -split "\r?\n")) {
        $t = $line.Trim()
        if (-not $t -or $t.StartsWith('#') -or $t.StartsWith('!')) { continue }
        $idx = $t.IndexOf('='); if ($idx -lt 1) { continue }
        $k = $t.Substring(0, $idx).Trim()
        if ($userKeys.Contains($k)) { continue }
        if (-not $seenDefault.Add($k)) { continue }
        $addLines += $line
    }
    if (-not $changed -and $addLines.Count -eq 0) { return $UserText }
    $result = ($userLines -join $eol)
    if ($addLines.Count -gt 0) {
        if (-not $result.EndsWith("`n")) { $result += $eol }
        $result += (($addLines -join $eol) + $eol)
    }
    return $result
}

function Get-EnvTreeState([string]$Path) {
    if (-not $Path -or -not (Test-Path -LiteralPath $Path)) { return @{ Count = 0; Hash = "EMPTY" } }
    $files = @(Get-ChildItem -LiteralPath $Path -Recurse -File -ErrorAction SilentlyContinue | Sort-Object FullName)
    $sb = New-Object System.Text.StringBuilder
    foreach ($f in $files) { [void]$sb.Append($f.FullName.ToLowerInvariant()).Append("|").Append($f.Length).Append("|").Append((Get-FileHash -LiteralPath $f.FullName -Algorithm SHA256).Hash).Append(";") }
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($sb.ToString())
    $sha = [System.Security.Cryptography.SHA256]::Create().ComputeHash($bytes)
    return @{ Count = $files.Count; Hash = ([System.BitConverter]::ToString($sha).Replace("-", "")) }
}

function Get-EnvProcessBlock([string]$GameRoot) {
    $hits = @()
    $root = [System.IO.Path]::GetFullPath($GameRoot).TrimEnd([char]92, [char]47).ToLowerInvariant()
    try {
        foreach ($p in @(Get-Process -ErrorAction SilentlyContinue)) {
            if ($p.Id -eq $PID) { continue }
            $name = [string]$p.ProcessName
            # StarCore's own executables (core console, launcher, silent launcher) must never count as the game.
            if ($name -like 'GalaxyKernel*') { continue }
            $path = ""; try { $path = $p.Path } catch { }
            if (-not ($path -and $path.ToLowerInvariant().StartsWith($root + [string][char]92))) { continue }
            if (($name -eq 'java') -or ($name -eq 'javaw')) {
                $cmd = ''; try { $ci = Get-CimInstance Win32_Process -Filter ('ProcessId=' + $p.Id) -ErrorAction SilentlyContinue; if ($ci) { $cmd = [string]$ci.CommandLine } } catch { }
                if ($cmd -match 'galaxy-converter|GalaxyKernelCore|GalaxyKernelLauncher|galaxy-api') { continue }
            }
            $hits += ($name + ":" + $p.Id)
        }
    } catch { }
    return $hits
}

function Test-EnvFileWritable([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path)) {
        $dir = Split-Path -Parent $Path
        while ($dir -and -not (Test-Path -LiteralPath $dir)) { $dir = Split-Path -Parent $dir }
        if (-not $dir) { return $false }
        $test = Join-Path $dir (".gk-wtest-" + [Guid]::NewGuid().ToString("N").Substring(0, 6))
        try { [System.IO.File]::WriteAllText($test, "x"); Remove-Item -LiteralPath $test -Force; return $true } catch { return $false }
    }
    try {
        $p = [System.IO.File]::Open($Path, [System.IO.FileMode]::Open, [System.IO.FileAccess]::ReadWrite, [System.IO.FileShare]::None)
        $p.Close(); return $true
    } catch { return $false }
}

function Get-EnvBackupPath([string]$Path, [string]$Stamp, [string]$Suffix = ".bak-galaxykernel-") {
    return ($Path + $Suffix + $Stamp)
}

function Prune-EnvBackups([string]$Path, [string]$Suffix, [int]$Keep) {
    $dir = Split-Path -Parent $Path; $leaf = Split-Path -Leaf $Path
    if (-not (Test-Path -LiteralPath $dir)) { return 0 }
    $items = @(Get-ChildItem -LiteralPath $dir -File -ErrorAction SilentlyContinue | Where-Object { $_.Name.StartsWith($leaf + $Suffix) } | Sort-Object Name -Descending)
    $removed = 0
    for ($i = $Keep; $i -lt $items.Count; $i++) { try { Remove-Item -LiteralPath $items[$i].FullName -Force; $removed++ } catch { } }
    return $removed
}

function Get-EnvFileHashMap([string]$Root) {
    $map = @{}
    if (-not $Root -or -not (Test-Path -LiteralPath $Root -PathType Container)) { return $map }
    $base = (Resolve-Path -LiteralPath $Root).Path.TrimEnd([char]92, [char]47)
    foreach ($f in @(Get-ChildItem -LiteralPath $Root -Recurse -File -Force -ErrorAction SilentlyContinue)) {
        $rel = $f.FullName.Substring($base.Length + 1).Replace("\", "/")
        try { $map[$rel] = Get-EnvFileSha256 $f.FullName } catch { }
    }
    return $map
}

function Get-EnvTextSha256([string]$Text) {
    try {
        $sha = [System.Security.Cryptography.SHA256]::Create().ComputeHash([System.Text.Encoding]::UTF8.GetBytes([string]$Text))
        return ([System.BitConverter]::ToString($sha).Replace("-", "").ToLowerInvariant())
    } catch { return "" }
}

function Initialize-EnvZipAssembly {
    try {
        if (-not ('System.IO.Compression.ZipArchive' -as [type])) { Add-Type -AssemblyName System.IO.Compression -ErrorAction Stop }
        if (-not ('System.IO.Compression.ZipFile' -as [type])) { Add-Type -AssemblyName System.IO.Compression.FileSystem -ErrorAction Stop }
    } catch { }
}

function Test-EnvJarHasEntry([string]$JarPath, [string]$EntryName) {
    if (-not $JarPath -or -not (Test-Path -LiteralPath $JarPath -PathType Leaf)) { return $false }
    Initialize-EnvZipAssembly
    try {
        $zip = [System.IO.Compression.ZipFile]::OpenRead($JarPath)
        try { foreach ($entry in $zip.Entries) { if ([string]$entry.FullName -eq $EntryName) { return $true } } } finally { $zip.Dispose() }
    } catch { }
    return $false
}

function Get-EnvJarEntrySha256([string]$JarPath, [string]$EntryName) {
    if (-not $JarPath -or -not (Test-Path -LiteralPath $JarPath -PathType Leaf)) { return "" }
    Initialize-EnvZipAssembly
    try {
        $zip = [System.IO.Compression.ZipFile]::OpenRead($JarPath)
        try {
            foreach ($entry in $zip.Entries) {
                if ([string]$entry.FullName -ne $EntryName) { continue }
                $stream = $entry.Open()
                try {
                    $ms = New-Object System.IO.MemoryStream
                    try { $stream.CopyTo($ms); $bytes = $ms.ToArray() } finally { $ms.Dispose() }
                } finally { $stream.Dispose() }
                $sha = [System.Security.Cryptography.SHA256]::Create().ComputeHash($bytes)
                return ([System.BitConverter]::ToString($sha).Replace('-', '').ToUpperInvariant())
            }
        } finally { $zip.Dispose() }
    } catch { }
    return ""
}

function Test-EnvJarLunaLoaderReferencesFrfix([string]$JarPath) {
    if (-not $JarPath -or -not (Test-Path -LiteralPath $JarPath -PathType Leaf)) { return $false }
    Initialize-EnvZipAssembly
    try {
        $zip = [System.IO.Compression.ZipFile]::OpenRead($JarPath)
        try {
            foreach ($entry in $zip.Entries) {
                if (-not ([string]$entry.FullName).EndsWith('LunaSettingsLoader.class', [System.StringComparison]::OrdinalIgnoreCase)) { continue }
                $stream = $entry.Open()
                try {
                    $ms = New-Object System.IO.MemoryStream
                    try { $stream.CopyTo($ms); $text = [System.Text.Encoding]::ASCII.GetString($ms.ToArray()) } finally { $ms.Dispose() }
                } finally { $stream.Dispose() }
                if ($text.Contains('frfix/CsvFix')) { return $true }
            }
        } finally { $zip.Dispose() }
    } catch { }
    return $false
}

function Get-EnvLunaLibFrfixRequirement([string]$GameRoot) {
    $result = @{ Required = $false; Jars = @(); Errors = @() }
    $modsDir = Join-Path $GameRoot 'mods'
    if (-not (Test-Path -LiteralPath $modsDir -PathType Container)) { return $result }
    $jars = New-Object System.Collections.ArrayList
    foreach ($mod in @(Get-ChildItem -LiteralPath $modsDir -Directory -ErrorAction SilentlyContinue | Where-Object { $_.Name -match '^lunalib$' })) {
        $jarDir = Join-Path $mod.FullName 'jars'
        if (-not (Test-Path -LiteralPath $jarDir -PathType Container)) { continue }
        foreach ($f in @(Get-ChildItem -LiteralPath $jarDir -File -Filter '*.jar' -ErrorAction SilentlyContinue)) {
            try {
                if (Test-EnvJarLunaLoaderReferencesFrfix $f.FullName) { $result.Required = $true; [void]$jars.Add($f.FullName) }
            } catch { [void]$result.Errors.Add('FRFIX_SCAN_ERROR ' + $f.Name + ': ' + $_.Exception.Message) }
        }
    }
    $result.Jars = @($jars.ToArray())
    return $result
}

function Get-EnvFrfixAsset([string]$PackageRoot) {
    $path = Join-Path $PackageRoot 'scripts\lib\frfix\CsvFix.class'
    $r = @{ Path = $path; Exists = $false; Valid = $false; Bytes = 0; Sha256 = ''; Error = '' }
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { $r.Error = 'FRFIX_ASSET_MISSING'; return $r }
    $r.Exists = $true; $r.Bytes = (Get-Item -LiteralPath $path).Length; $r.Sha256 = Get-EnvFileSha256 $path
    try {
        $bytes = [System.IO.File]::ReadAllBytes($path)
        if ($bytes.Length -lt 8 -or $bytes[0] -ne 0xCA -or $bytes[1] -ne 0xFE -or $bytes[2] -ne 0xBA -or $bytes[3] -ne 0xBE) { $r.Error = 'FRFIX_ASSET_INVALID'; return $r }
        $text = [System.Text.Encoding]::ASCII.GetString($bytes)
        if (-not $text.Contains('loadCsv')) { $r.Error = 'FRFIX_ASSET_INVALID'; return $r }
    } catch { $r.Error = 'FRFIX_ASSET_INVALID'; return $r }
    $r.Valid = $true; return $r
}

function Get-EnvPngSize([string]$Path) {
    $r = @{ Ok = $false; Width = 0; Height = 0 }
    try {
        $fs = [System.IO.File]::Open($Path, [System.IO.FileMode]::Open, [System.IO.FileAccess]::Read, [System.IO.FileShare]::ReadWrite)
        try {
            $buf = New-Object byte[] 24
            $n = $fs.Read($buf, 0, 24)
            if ($n -eq 24 -and $buf[0] -eq 0x89 -and $buf[1] -eq 0x50 -and $buf[2] -eq 0x4E -and $buf[3] -eq 0x47) {
                $w = ([int]$buf[16] * 16777216) + ([int]$buf[17] * 65536) + ([int]$buf[18] * 256) + [int]$buf[19]
                $h = ([int]$buf[20] * 16777216) + ([int]$buf[21] * 65536) + ([int]$buf[22] * 256) + [int]$buf[23]
                if ($w -gt 0 -and $h -gt 0) { $r.Width = $w; $r.Height = $h; $r.Ok = $true }
            }
        } finally { $fs.Dispose() }
    } catch { }
    return $r
}

function Get-EnvDdsSize([string]$Path) {
    $r = @{ Ok = $false; Width = 0; Height = 0 }
    try {
        $fs = [System.IO.File]::Open($Path, [System.IO.FileMode]::Open, [System.IO.FileAccess]::Read, [System.IO.FileShare]::ReadWrite)
        try {
            $buf = New-Object byte[] 20
            $n = $fs.Read($buf, 0, 20)
            if ($n -eq 20 -and $buf[0] -eq 0x44 -and $buf[1] -eq 0x44 -and $buf[2] -eq 0x53 -and $buf[3] -eq 0x20) {
                $h = [int]$buf[12] + ([int]$buf[13] * 256) + ([int]$buf[14] * 65536) + ([int]$buf[15] * 16777216)
                $w = [int]$buf[16] + ([int]$buf[17] * 256) + ([int]$buf[18] * 65536) + ([int]$buf[19] * 16777216)
                if ($w -gt 0 -and $h -gt 0) { $r.Width = $w; $r.Height = $h; $r.Ok = $true }
            }
        } finally { $fs.Dispose() }
    } catch { }
    return $r
}

function Get-EnvFontDdsStaleEntries([string]$GameRoot) {
    $meta = Join-Path (Join-Path $GameRoot 'mods\DDSCache\starsector-core') 'dds_metadata.json'
    $result = @{ Applicable = $false; MetadataPath = $meta; Total = 0; FontEntries = 0; Stale = @(); StaleCount = 0; Error = '' }
    if (-not (Test-Path -LiteralPath $meta -PathType Leaf)) { return $result }
    $result.Applicable = $true
    try { $doc = Read-EnvJson $meta } catch { $result.Error = 'FONT_METADATA_INVALID'; return $result }
    if ($null -eq $doc) { $result.Error = 'FONT_METADATA_INVALID'; return $result }
    $entries = @($doc)
    $result.Total = $entries.Count
    $stale = New-Object System.Collections.ArrayList
    $gameFull = [System.IO.Path]::GetFullPath($GameRoot).TrimEnd([char]92, [char]47)
    $ddsBase = ([System.IO.Path]::GetFullPath((Join-Path $GameRoot 'mods\DDSCache')).TrimEnd([char]92, [char]47)) + [string][char]92
    $srcBase = $gameFull + [string][char]92
    for ($i = 0; $i -lt $entries.Count; $i++) {
        $e = $entries[$i]
        if ($null -eq $e) { continue }
        $rel = [string]$e.RelativeImagePath
        $relNorm = $rel.Replace('/', '\')
        if (-not $relNorm.ToLowerInvariant().StartsWith('graphics\fonts\')) { continue }
        $result.FontEntries++
        $reason = ''
        $ddsRaw = [string]$e.DDSFilePath
        $ddsPath = ''
        if ($ddsRaw) {
            try { $ddsPath = [System.IO.Path]::GetFullPath((Join-Path $GameRoot ($ddsRaw.TrimStart([char]92, [char]47)))) } catch { $ddsPath = '' }
        }
        if ($ddsPath -and -not $ddsPath.ToLowerInvariant().StartsWith($ddsBase.ToLowerInvariant())) { $ddsPath = '' }
        if (-not $ddsRaw -or -not $ddsPath -or -not (Test-Path -LiteralPath $ddsPath -PathType Leaf)) {
            $reason = 'DDS_MISSING'
        } else {
            $modFolder = [string]$e.ModFolderName; if (-not $modFolder) { $modFolder = 'starsector-core' }
            if ($modFolder -eq 'starsector-core') { $srcRoot = Join-Path $GameRoot 'starsector-core' } else { $srcRoot = Join-Path (Join-Path $GameRoot 'mods') $modFolder }
            $srcPath = ''
            try { $srcPath = [System.IO.Path]::GetFullPath((Join-Path $srcRoot $relNorm)) } catch { $srcPath = '' }
            if ($srcPath -and $srcPath.ToLowerInvariant().StartsWith($srcBase.ToLowerInvariant()) -and (Test-Path -LiteralPath $srcPath -PathType Leaf)) {
                $ss = Get-EnvPngSize $srcPath
                if ($ss.Ok) {
                    $ddsSize = Get-EnvDdsSize $ddsPath
                    $metaW = 0; $metaH = 0
                    try { if ($null -ne $e.Width) { $metaW = [int]$e.Width }; if ($null -ne $e.Height) { $metaH = [int]$e.Height } } catch { }
                    $mismatch = $false
                    if ($ddsSize.Ok -and ($ddsSize.Width -ne $ss.Width -or $ddsSize.Height -ne $ss.Height)) { $mismatch = $true }
                    if ($metaW -gt 0 -and $metaH -gt 0 -and ($metaW -ne $ss.Width -or $metaH -ne $ss.Height)) { $mismatch = $true }
                    if ($mismatch) { $reason = 'DIMENSION_MISMATCH' }
                }
            } else {
                $bakHint = $relNorm.ToLowerInvariant().Contains('_bak') -or $ddsRaw.ToLowerInvariant().Contains('_bak')
                if ($bakHint) { $reason = 'SOURCE_MISSING_BACKUP' }
            }
        }
        if ($reason) { [void]$stale.Add(@{ Index = $i; RelativeImagePath = $rel; DDSFilePath = $ddsRaw; DdsPath = $ddsPath; Reason = $reason }) }
    }
    $result.Stale = @($stale.ToArray()); $result.StaleCount = $stale.Count
    return $result
}

Export-ModuleMember -Function *
