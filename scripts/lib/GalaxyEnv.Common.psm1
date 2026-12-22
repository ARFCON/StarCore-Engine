#requires -Version 5.1
# GalaxyEnv.Common.psm1 - read-only contract helpers, text preservation, JSON, launch-file discovery.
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
        schema = 1; engineVersion = "0.70.0"
        runtime = [pscustomobject]@{ name = "jdk25"; vendor = "azul-zulu"; version = "25.0.5.1"; major = 25; acceptMinMajor = 25; dir = "jdk-25"; legacyDirs = @("jdk-28+13"); archive = "bundled/jdk25.zip"; archiveName = "jdk25.zip"; upstreamSha256 = "01C1C4CFE8C0E04A22A46D3CD1DDD18B9DB9FB2A1B0A88FFD90E0AA57420845E"; online = @() }
        mod = [pscustomobject]@{ id = "galaxy_kernel"; dir = "mods/galaxy-kernel"; packageDir = "mod/galaxy-kernel"; versionFile = "engine-version.txt"; modInfo = "mod_info.json" }
        launchFiles = [pscustomobject]@{ vmparams = "vmparams"; frVmparams = "fr.vmparams"; miko = @("Miko_Simple.txt", "Miko_Lite.txt"); mikoPattern = "Miko_*.txt"; otherTxtPattern = "*.txt"; bat = "Miko_Rouge.bat"; batTemplateMarker = "GalaxyKernelLauncher.exe" }
        paths = [pscustomobject]@{ tmpDir = ".galaxy-kernel-tmp"; lock = ".galaxy-kernel-tmp/env.lock"; stateDir = "starcore-data/env"; lastApply = "starcore-data/env/last-apply.json"; logsDir = "starcore-data/logs"; disabledMods = "starcore-data/disabled-mods.json"; migrationsState = "starcore-data/migrations-state.json"; compatBackups = "starcore-data/backups" }
        backup = [pscustomobject]@{ suffix = ".bak-galaxykernel-"; keepPerFile = 2 }
        compat = [pscustomobject]@{ rulesFile = "config/migrations.json"; overlapRulesFile = "config/overlap-mod-rules.json"; autoDisableOverlap = $true }
        jar = [pscustomobject]@{ stateFile = "starsector-core/starfarer_obf.jar.galaxy-kernel.state"; converterScript = "scripts/Convert-GalaxyKernel.ps1"; converterJar = "dist/galaxy-converter.jar" }
        agents = @(); components = @()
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

function Get-EnvJavaInfo([string]$JavaExe) {
    if (-not $JavaExe -or -not (Test-Path -LiteralPath $JavaExe)) { return @{ Ok = $false; Major = 0; Text = ""; TimedOut = $false } }
    try {
        $psi = New-Object System.Diagnostics.ProcessStartInfo
        $psi.FileName = $JavaExe; $psi.Arguments = "-version"; $psi.UseShellExecute = $false
        $psi.RedirectStandardOutput = $true; $psi.RedirectStandardError = $true; $psi.CreateNoWindow = $true
        $p = [System.Diagnostics.Process]::Start($psi)
        $errTask = $p.StandardError.ReadToEndAsync(); $outTask = $p.StandardOutput.ReadToEndAsync()
        if (-not $p.WaitForExit(5000)) { try { $p.Kill() } catch { }; return @{ Ok = $false; Major = 0; Text = "timeout"; TimedOut = $true } }
        $text = $outTask.GetAwaiter().GetResult() + $errTask.GetAwaiter().GetResult()
        $major = 0
        if ($text -match 'version\s+"(\d+)(?:\.(\d+))?') { $major = [int]$Matches[1]; if ($major -eq 1 -and $Matches[2]) { $major = [int]$Matches[2] } }
        return @{ Ok = ($major -gt 0); Major = $major; Text = $text.Trim(); TimedOut = $false }
    } catch { return @{ Ok = $false; Major = 0; Text = $_.Exception.Message; TimedOut = $false } }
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

function Get-EnvLaunchFiles([string]$GameRoot, [object]$Manifest) {
    $result = @()
    $launch = $Manifest.launchFiles
    $base = ([System.IO.Path]::GetFullPath($GameRoot)).TrimEnd([char]92, [char]47)
    $names = New-Object System.Collections.Generic.HashSet[string]
    $add = {
        param([string]$full, [string]$kind)
        if (-not (Test-Path -LiteralPath $full -PathType Leaf)) { return }
        if (-not ($names.Add($full.ToLowerInvariant()))) { return }
        $rel = $full.Substring($base.Length).TrimStart([char]92, [char]47).Replace('\', '/')
        $script:__launchResult += @{ Path = $full; Leaf = (Split-Path -Leaf $full); Kind = $kind; Rel = $rel }
    }
    $script:__launchResult = @()
    & $add (Join-Path $GameRoot $launch.vmparams) 'vmparams'
    & $add (Join-Path $GameRoot $launch.frVmparams) 'fr-vmparams'
    & $add (Join-Path $GameRoot 'starsector-core\fr.vmparams') 'fr-vmparams'
    foreach ($name in @($launch.miko)) { & $add (Join-Path $GameRoot $name) 'miko' }
    foreach ($f in @(Get-ChildItem -LiteralPath $GameRoot -Filter $launch.mikoPattern -File -ErrorAction SilentlyContinue)) {
        $text = ''; try { $text = [System.IO.File]::ReadAllText($f.FullName) } catch { }
        if ($text -match 'StarfarerLauncher') { & $add $f.FullName 'miko' }
    }
    foreach ($f in @(Get-ChildItem -LiteralPath $GameRoot -Filter $launch.otherTxtPattern -File -ErrorAction SilentlyContinue)) {
        $text = ''; try { $text = [System.IO.File]::ReadAllText($f.FullName) } catch { }
        if ($text -match 'StarfarerLauncher' -and $text -match '(^|\s)(-classpath|-cp|--class-path)(\s|=)') { & $add $f.FullName 'other-txt' }
    }
    $bat = Join-Path $GameRoot $launch.bat
    if (Test-Path -LiteralPath $bat -PathType Leaf) { $script:__launchResult += @{ Path = $bat; Leaf = (Split-Path -Leaf $bat); Kind = 'bat'; Rel = [string]$launch.bat } }
    return $script:__launchResult
}

function Merge-EnvProperties([string]$DefaultText, [string]$UserText) {
    # User config preservation: keep user text byte-for-byte (values/unknown keys/order/comments/EOL); append only default keys missing from user.
    if (-not $UserText) { return $DefaultText }
    if (-not $DefaultText) { return $UserText }
    $userKeys = New-Object System.Collections.Generic.HashSet[string]
    foreach ($line in @($UserText -split "\r?\n")) {
        $t = $line.Trim()
        if (-not $t -or $t.StartsWith('#') -or $t.StartsWith('!')) { continue }
        $idx = $t.IndexOf('='); if ($idx -lt 1) { continue }
        [void]$userKeys.Add($t.Substring(0, $idx).Trim())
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
    if ($addLines.Count -eq 0) { return $UserText }
    $result = $UserText
    if (-not $result.EndsWith("`n")) { $result += $eol }
    $result += (($addLines -join $eol) + $eol)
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
            $path = ""; try { $path = $p.Path } catch { }
            if ($path -and $path.ToLowerInvariant().StartsWith($root + [string][char]92)) { $hits += ($p.ProcessName + ":" + $p.Id) }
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

Export-ModuleMember -Function *
