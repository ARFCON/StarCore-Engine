param(
    [string]$GameRoot = '',
    [string]$JdkHome = '',
    [switch]$SkipTests
)
$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
if (-not $GameRoot) { throw 'GameRoot is required; pass -GameRoot <Starsector directory>' }
$Core = Join-Path $GameRoot 'starsector-core'
if (-not (Test-Path -LiteralPath $Core)) { throw "game core not found: $Core" }
if (-not $JdkHome) {
    foreach ($candidate in @('C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot', $env:JAVA_HOME)) {
        if ($candidate -and (Test-Path -LiteralPath (Join-Path $candidate 'bin\javac.exe'))) { $JdkHome = $candidate; break }
    }
    if (-not $JdkHome) {
        $cmd = Get-Command javac.exe -ErrorAction SilentlyContinue
        if ($cmd) { $JdkHome = Split-Path -Parent (Split-Path -Parent $cmd.Source) }
    }
}
if (-not $JdkHome) { throw 'JDK not found; pass -JdkHome <full JDK>' }
$javac = Join-Path $JdkHome 'bin\javac.exe'
$java = Join-Path $JdkHome 'bin\java.exe'
$jarTool = Join-Path $JdkHome 'bin\jar.exe'
foreach ($tool in @($javac, $java, $jarTool)) {
    if (-not (Test-Path -LiteralPath $tool)) { throw "missing tool: $tool" }
}
$Asm = Join-Path $Root 'lib/asm-9.11.1/asm-9.11.1.jar'
$AsmTree = Join-Path $Root 'lib/asm-9.11.1/asm-tree-9.11.1.jar'
foreach ($dependency in @($Asm, $AsmTree)) {
    if (-not (Test-Path -LiteralPath $dependency)) { throw "missing dependency: $dependency" }
}
$Build = Join-Path $Root 'build'
$Classes = Join-Path $Build 'classes'
$TestClasses = Join-Path $Build 'test-classes'
$Fat = Join-Path $Build 'fat'
$ModClasses = Join-Path $Build 'mod-classes'
$ApiClasses = Join-Path $Build 'api-classes'
$CtClasses = Join-Path $Build 'ct-agent-classes'
$CtModClasses = Join-Path $Build 'ct-mod-classes'
$UpstreamCt = Join-Path $Root 'upstream\combat-turbo-0.9.5'
$Dist = Join-Path $Root 'dist'
foreach ($dir in @($Classes, $TestClasses, $Fat, $ModClasses, $ApiClasses, $CtClasses, $CtModClasses)) {
    if (Test-Path -LiteralPath $dir) {
        $resolved = (Resolve-Path -LiteralPath $dir).Path
        if (-not $resolved.StartsWith($Build, [System.StringComparison]::OrdinalIgnoreCase)) {
            throw "refusing to clean outside build: $resolved"
        }
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}
$CoreJar = Join-Path $Core 'starfarer_obf.jar'
$CoreBackup = $CoreJar + '.galaxy-kernel.bak'
$TestCore = $Core
if (Test-Path -LiteralPath $CoreBackup) {
    $OriginalCoreDir = Join-Path $Build 'original-core'
    if (Test-Path -LiteralPath $OriginalCoreDir) { Remove-Item -LiteralPath $OriginalCoreDir -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $OriginalCoreDir | Out-Null
    Copy-Item -LiteralPath $CoreBackup -Destination (Join-Path $OriginalCoreDir 'starfarer_obf.jar') -Force
    $CoreCp = (Join-Path $OriginalCoreDir 'starfarer_obf.jar') + ';' + $Core + '\*'
    $TestCore = $OriginalCoreDir
} else {
    $CoreCp = $Core + '\*'
}
New-Item -ItemType Directory -Force -Path $Dist | Out-Null
$ApiSources = @(Get-ChildItem -LiteralPath (Join-Path $Root 'api') -Recurse -File -Filter '*.java' | ForEach-Object { $_.FullName })
if ($ApiSources.Count -eq 0) { throw 'no API sources' }
& $javac --release 17 -encoding UTF-8 -Xlint:all -Werror -d $ApiClasses @ApiSources
if ($LASTEXITCODE -ne 0) { throw 'API compile failed' }
$apiJar = Join-Path $Dist 'galaxy-api-1.0.0.jar'
if (Test-Path -LiteralPath $apiJar) { Remove-Item -LiteralPath $apiJar -Force }
& $jarTool cf $apiJar -C $ApiClasses .
if ($LASTEXITCODE -ne 0) { throw 'API jar packaging failed' }
$apiModDir = Join-Path $Root 'mod/galaxy-kernel/api'
New-Item -ItemType Directory -Force -Path $apiModDir | Out-Null
Copy-Item -LiteralPath $apiJar -Destination (Join-Path $apiModDir 'galaxy-api-1.0.0.jar') -Force
Write-Output ("API_JAR_OK jar=" + $apiJar + " sources=" + $ApiSources.Count)
Copy-Item -Path (Join-Path $ApiClasses '*') -Destination $Classes -Recurse -Force
$classpath = "$Asm;$AsmTree;$ApiClasses;$CoreCp"
$sources = @(Get-ChildItem -LiteralPath (Join-Path $Root 'src') -Recurse -File -Filter '*.java' | ForEach-Object { $_.FullName })
if ($sources.Count -eq 0) { throw 'no source files' }
& $javac --release 17 -encoding UTF-8 -Xlint:all -Werror -cp $classpath -d $Classes @sources
if ($LASTEXITCODE -ne 0) { throw 'main compile failed' }
$configSource = Join-Path $Root 'config\galaxy-kernel.properties'
if (-not (Test-Path -LiteralPath $configSource)) { throw "missing single-source config: $configSource" }
$configTarget = Join-Path $Classes 'perf\galaxy\optimization.properties'
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $configTarget) | Out-Null
Copy-Item -LiteralPath $configSource -Destination $configTarget -Force
$modConfigDir = Join-Path $Root 'mod\galaxy-kernel\config'
New-Item -ItemType Directory -Force -Path $modConfigDir | Out-Null
Copy-Item -LiteralPath $configSource -Destination (Join-Path $modConfigDir 'galaxy-kernel.properties') -Force
Copy-Item -LiteralPath $configSource -Destination (Join-Path $modConfigDir 'combat_turbo.properties') -Force
$versionSource = Join-Path $Root 'config\engine-version.txt'
if (-not (Test-Path -LiteralPath $versionSource)) { throw "missing engine version: $versionSource" }
Copy-Item -LiteralPath $versionSource -Destination (Join-Path $Root 'mod\galaxy-kernel\engine-version.txt') -Force
$jar = Join-Path $Dist 'galaxy-kernel.jar'
if (Test-Path -LiteralPath $jar) { Remove-Item -LiteralPath $jar -Force }
& $jarTool cf $jar -C $Classes .
if ($LASTEXITCODE -ne 0) { throw 'jar packaging failed' }
Write-Output ("MAIN_COMPILE_OK sources=" + $sources.Count + " jar=" + $jar)
$frfixClass = Join-Path $Classes 'frfix\CsvFix.class'
if (-not (Test-Path -LiteralPath $frfixClass)) { throw 'frfix/CsvFix.class missing after main compile' }
$frfixAsset = Join-Path $Root 'scripts\lib\frfix\CsvFix.class'
$frfixAssetDir = Split-Path -Parent $frfixAsset
if (-not (Test-Path -LiteralPath $frfixAssetDir)) { New-Item -ItemType Directory -Force -Path $frfixAssetDir | Out-Null }
Copy-Item -LiteralPath $frfixClass -Destination $frfixAsset -Force
Write-Output ("FRFIX_CLASS_OK class=" + $frfixAsset + " bytes=" + (Get-Item -LiteralPath $frfixAsset).Length + " sha256=" + (Get-FileHash -LiteralPath $frfixAsset -Algorithm SHA256).Hash)
$AgentJar = Join-Path $Dist 'galaxy-agent.jar'
if (Test-Path -LiteralPath $AgentJar) { Remove-Item -LiteralPath $AgentJar -Force }
New-Item -ItemType Directory -Force -Path $Fat | Out-Null
Copy-Item -Path (Join-Path $Classes '*') -Destination $Fat -Recurse -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
foreach ($asmJar in @($Asm, $AsmTree)) {
    $zip = [System.IO.Compression.ZipFile]::OpenRead($asmJar)
    try {
        foreach ($entry in $zip.Entries) {
            if ($entry.FullName -notlike 'org/objectweb/asm/*' -or $entry.Length -le 0) { continue }
            $target = Join-Path $Fat $entry.FullName
            $targetDir = Split-Path -Parent $target
            if (-not (Test-Path -LiteralPath $targetDir)) {
                New-Item -ItemType Directory -Force -Path $targetDir | Out-Null
            }
            [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $target, $true)
        }
    } finally {
        $zip.Dispose()
    }
}
$Manifest = Join-Path $Root 'manifest.txt'
if (-not (Test-Path -LiteralPath $Manifest)) { throw "missing manifest: $Manifest" }
& $jarTool cfm $AgentJar $Manifest -C $Fat .
if ($LASTEXITCODE -ne 0) { throw 'agent jar packaging failed' }
Write-Output ("AGENT_JAR_OK jar=" + $AgentJar + " bytes=" + (Get-Item -LiteralPath $AgentJar).Length)
$ConverterManifest = Join-Path $Root 'converter-manifest.txt'
if (-not (Test-Path -LiteralPath $ConverterManifest)) { throw ("missing converter manifest: " + $ConverterManifest) }
$ConverterJar = Join-Path $Dist 'galaxy-converter.jar'
if (Test-Path -LiteralPath $ConverterJar) { Remove-Item -LiteralPath $ConverterJar -Force }
& $jarTool cfm $ConverterJar $ConverterManifest -C $Fat .
if ($LASTEXITCODE -ne 0) { throw 'converter jar packaging failed' }
Write-Output ("CONVERTER_JAR_OK jar=" + $ConverterJar + " bytes=" + (Get-Item -LiteralPath $ConverterJar).Length)
$converterCheckJar = Join-Path $Core 'starfarer_obf.jar'
$converterBackup = $converterCheckJar + '.galaxy-kernel.bak'
if (Test-Path -LiteralPath $converterBackup) { $converterCheckJar = $converterBackup }
$converterCheck = & $java "-Dstarsector.galaxy.compat=off" -jar $ConverterJar check --jar $converterCheckJar 2>&1
if ($LASTEXITCODE -ne 0) { throw ("converter check failed: " + ($converterCheck -join ' ')) }
Write-Output 'CONVERTER_CHECK_OK'
$converterAggressiveCheck = & $java "-Dstarsector.galaxy.compat=off" -jar $ConverterJar check --jar $converterCheckJar --profile aggressive 2>&1
if ($LASTEXITCODE -ne 0) { throw ("converter aggressive check failed: " + ($converterAggressiveCheck -join ' ')) }
Write-Output 'CONVERTER_AGGRESSIVE_CHECK_OK'
$converterAllCheck = & $java "-Dstarsector.galaxy.compat=off" -jar $ConverterJar check --jar $converterCheckJar --profile all 2>&1
if ($LASTEXITCODE -ne 0) { throw ("converter all check failed: " + ($converterAllCheck -join ' ')) }
Write-Output 'CONVERTER_ALL_CHECK_OK'
$ctSourceList = Join-Path $UpstreamCt 'SOURCE-COMPILE.txt'
if (-not (Test-Path -LiteralPath $ctSourceList)) { throw "missing CT source list: $ctSourceList" }
$ctListed = @(Get-Content -LiteralPath $ctSourceList | ForEach-Object { $_.Trim() } | Where-Object { $_ -and -not $_.StartsWith('#') })
if ($ctListed.Count -eq 0) { throw 'CT source list is empty' }
$ctAgentSources = @($ctListed | ForEach-Object { Join-Path (Join-Path $UpstreamCt 'src') $_ })
foreach ($ctSource in $ctAgentSources) { if (-not (Test-Path -LiteralPath $ctSource)) { throw "missing CT source: $ctSource" } }
$vendorAgent = Join-Path $Root 'vendor\combat-turbo-agent.jar'
if (-not (Test-Path -LiteralPath $vendorAgent)) { throw "missing upstream agent jar: $vendorAgent" }
& $javac --release 17 -encoding UTF-8 -Xlint:none -cp ("$Classes;$CoreCp;$vendorAgent") -d $CtClasses @ctAgentSources
if ($LASTEXITCODE -ne 0) { throw 'CT agent source compile failed' }
Write-Output ("CT_AGENT_SOURCE_COMPILE_OK sources=" + $ctAgentSources.Count + " classes=" + (@(Get-ChildItem -LiteralPath $CtClasses -Recurse -File -Filter '*.class').Count))
$ctModSources = @(Get-ChildItem -LiteralPath (Join-Path $UpstreamCt 'mod-src') -Recurse -File -Filter '*.java' | ForEach-Object { $_.FullName })
if ($ctModSources.Count -eq 0) { throw 'no CT mod sources' }
& $javac --release 17 -encoding UTF-8 -Xlint:none -cp ("$CoreCp;$CtClasses;$vendorAgent") -d $CtModClasses @ctModSources
if ($LASTEXITCODE -ne 0) { throw 'CT mod source compile failed' }
Write-Output ("CT_MOD_SOURCE_COMPILE_OK sources=" + $ctModSources.Count + " classes=" + (@(Get-ChildItem -LiteralPath $CtModClasses -Recurse -File -Filter '*.class').Count))
$modSources = @(Get-ChildItem -LiteralPath (Join-Path $Root 'modsrc') -Recurse -File -Filter '*.java' | ForEach-Object { $_.FullName })
if ($modSources.Count -eq 0) { throw 'no mod frontend sources' }
& $javac --release 17 -encoding UTF-8 -Xlint:all -Werror -cp ("$CoreCp;$CtModClasses;$CtClasses;$vendorAgent") -d $ModClasses @modSources
if ($LASTEXITCODE -ne 0) { throw 'mod frontend compile failed' }
Copy-Item -Path (Join-Path $CtModClasses 'io') -Destination $ModClasses -Recurse -Force
$modJar = Join-Path $Root 'mod\galaxy-kernel\jars\galaxy-kernel-mod.jar'
if (Test-Path -LiteralPath $modJar) { Remove-Item -LiteralPath $modJar -Force }
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $modJar) | Out-Null
& $jarTool cf $modJar -C $ModClasses .
if ($LASTEXITCODE -ne 0) { throw 'mod jar packaging failed' }
Write-Output ("MOD_FRONTEND_JAR_OK jar=" + $modJar + " bytes=" + (Get-Item -LiteralPath $modJar).Length)
$agentSources = @(Get-ChildItem -LiteralPath (Join-Path $Root 'agentsrc') -Recurse -File -Filter '*.java' | ForEach-Object { $_.FullName })
if ($agentSources.Count -eq 0) { throw 'no combined agent sources' }
$CombinedAgentClasses = Join-Path $Build 'combined-agent-classes'
if (Test-Path -LiteralPath $CombinedAgentClasses) { Remove-Item -LiteralPath $CombinedAgentClasses -Recurse -Force }
New-Item -ItemType Directory -Force -Path $CombinedAgentClasses | Out-Null
& $javac --release 17 -encoding UTF-8 -Xlint:all -Werror -cp ("$Classes;$CoreCp;$CtClasses;$vendorAgent") -d $CombinedAgentClasses @agentSources
if ($LASTEXITCODE -ne 0) { throw 'combined agent compile failed' }
$agentMerge = Join-Path $Build 'agent-merge'
$upstreamAgentMerge = Join-Path $Build 'upstream-agent-merge'
if (Test-Path -LiteralPath $agentMerge) { Remove-Item -LiteralPath $agentMerge -Recurse -Force }
if (Test-Path -LiteralPath $upstreamAgentMerge) { Remove-Item -LiteralPath $upstreamAgentMerge -Recurse -Force }
[System.IO.Compression.ZipFile]::ExtractToDirectory($AgentJar, $agentMerge)
[System.IO.Compression.ZipFile]::ExtractToDirectory($vendorAgent, $upstreamAgentMerge)
New-Item -ItemType Directory -Force -Path (Join-Path $agentMerge 'io\combatturbo') | Out-Null
Copy-Item -Path (Join-Path $upstreamAgentMerge 'io\combatturbo\shaded') -Destination (Join-Path $agentMerge 'io\combatturbo') -Recurse -Force
Remove-Item -LiteralPath (Join-Path $agentMerge 'META-INF') -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path (Join-Path $agentMerge 'META-INF') | Out-Null
$asmNotice = Join-Path $Root 'mod\galaxy-kernel\THIRD-PARTY-ASM.txt'
if (-not (Test-Path -LiteralPath $asmNotice)) { throw "missing ASM notice: $asmNotice" }
Copy-Item -LiteralPath $asmNotice -Destination (Join-Path $agentMerge 'META-INF\THIRD-PARTY-ASM.txt') -Force
Copy-Item -Path (Join-Path $CtClasses '*') -Destination $agentMerge -Recurse -Force
Copy-Item -Path (Join-Path $CombinedAgentClasses '*') -Destination $agentMerge -Recurse -Force
$combinedManifest = Join-Path $Build 'combined-agent-manifest.txt'
[System.IO.File]::WriteAllText($combinedManifest, "Manifest-Version: 1.0`r`nImplementation-Version: 0.9.5`r`nPremain-Class: perf.galaxy.agent.GalaxyCombinedAgent`r`nCan-Redefine-Classes: true`r`nCan-Retransform-Classes: true`r`n", (New-Object System.Text.UTF8Encoding($false)))
$modAgentJar = Join-Path $Root 'mod\galaxy-kernel\agent\galaxy-kernel-agent.jar'
if (Test-Path -LiteralPath $modAgentJar) { Remove-Item -LiteralPath $modAgentJar -Force }
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $modAgentJar) | Out-Null
& $jarTool cfm $modAgentJar $combinedManifest -C $agentMerge .
if ($LASTEXITCODE -ne 0) { throw 'combined agent jar packaging failed' }
Write-Output ("COMBINED_AGENT_JAR_OK jar=" + $modAgentJar + " bytes=" + (Get-Item -LiteralPath $modAgentJar).Length)
$sharedSources = @(Get-ChildItem -LiteralPath (Join-Path $Root 'shared') -Recurse -File -Filter '*.cs' | ForEach-Object { $_.FullName })
$launcherSources = @(Get-ChildItem -LiteralPath (Join-Path $Root 'launcher') -Recurse -File -Filter '*.cs' | ForEach-Object { $_.FullName }) + $sharedSources
if ($launcherSources.Count -eq 0) { throw 'missing launcher sources' }
$csc = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe'
if (-not (Test-Path -LiteralPath $csc)) { throw "missing .NET csc.exe: $csc" }
$launcherExe = Join-Path $Dist 'GalaxyKernelLauncher.exe'
$launcherSilentExe = Join-Path $Dist 'GalaxyKernelLauncherSilent.exe'
$launcherRefs = @(
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.Windows.Forms.dll')),
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.Drawing.dll')),
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.IO.Compression.FileSystem.dll')),
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.IO.Compression.dll')),
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.Web.Extensions.dll')))
& $csc /nologo /optimize+ /target:exe @launcherRefs /out:$launcherExe @launcherSources
if ($LASTEXITCODE -ne 0) { throw 'launcher console compile failed' }
& $csc /nologo /optimize+ /target:winexe @launcherRefs /out:$launcherSilentExe @launcherSources
if ($LASTEXITCODE -ne 0) { throw 'launcher silent compile failed' }
Write-Output ("LAUNCHER_EXE_OK exe=" + $launcherExe + " silent=" + $launcherSilentExe)
$coreExe = Join-Path $Dist 'GalaxyKernelCore.exe'
$coreVersionSource = Join-Path $Root 'config\engine-version.txt'
if (-not (Test-Path -LiteralPath $coreVersionSource)) { throw "missing engine version: $coreVersionSource" }
$coreVersionValue = (Get-Content -LiteralPath $coreVersionSource -Raw).Trim()
if (-not $coreVersionValue) { throw "empty engine version: $coreVersionSource" }
$coreVersionLiteral = $coreVersionValue.Replace('\', '\\').Replace('"', '\"').Replace("`r", '').Replace("`n", '')
$generatedVersion = Join-Path $Build 'EngineVersion.Generated.cs'
$generatedVersionText = @(
    '// <auto-generated> from config/engine-version.txt by build.ps1',
    'namespace GalaxyKernelCore',
    '{',
    '    internal static class EngineVersionGenerated',
    '    {',
    ('        public const string Version = "' + $coreVersionLiteral + '";'),
    '    }',
    '}') -join [Environment]::NewLine
[System.IO.File]::WriteAllText($generatedVersion, $generatedVersionText, (New-Object System.Text.UTF8Encoding($false)))
$coreSources = @(Get-ChildItem -LiteralPath (Join-Path $Root 'core') -Recurse -File -Filter '*.cs' | ForEach-Object { $_.FullName }) + @($generatedVersion) + $sharedSources
if ($coreSources.Count -eq 0) { throw 'missing core sources' }
$coreRefs = @('/nologo', '/optimize+', '/target:winexe',
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.Windows.Forms.dll')),
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.Drawing.dll')),
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.IO.Compression.FileSystem.dll')),
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.IO.Compression.dll')),
    ('/r:' + (Join-Path 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319' 'System.Web.Extensions.dll')),
    ('/win32manifest:' + (Join-Path $Root 'app.manifest')),
    ('/out:' + $coreExe)) + $coreSources
& $csc @coreRefs
if ($LASTEXITCODE -ne 0) { throw 'core manager compile failed' }
Write-Output ("CORE_EXE_OK exe=" + $coreExe + " bytes=" + (Get-Item -LiteralPath $coreExe).Length)
if (-not $SkipTests) {
    $testSources = @(Get-ChildItem -LiteralPath (Join-Path $Root 'test') -Recurse -File -Filter '*.java' | ForEach-Object { $_.FullName })
    if ($testSources.Count -eq 0) { throw 'no test sources' }
    & $javac --release 17 -encoding UTF-8 -Xlint:all -Werror -cp ("$Classes;$CtClasses;$CombinedAgentClasses;$vendorAgent;$Asm;$AsmTree;$CoreCp") -d $TestClasses @testSources
    if ($LASTEXITCODE -ne 0) { throw 'test compile failed' }
    # Match game launch (-noverify): vanilla classes contain illegal method names (e.g. BaseCampaignEntity "while.super");
    # new entity-parallel policy tests load that hierarchy.
    & $java "-noverify" ("-Dstarsector.core=" + $TestCore) -cp ("$TestClasses;$Classes;$modAgentJar;$Asm;$AsmTree;$CoreCp") perf.galaxy.test.TestMain
    if ($LASTEXITCODE -ne 0) { throw 'tests failed' }
    Write-Output ("TEST_COMPILE_OK sources=" + $testSources.Count)
    $agentLog = Join-Path $Build 'agent-smoke-logs'
    if (Test-Path -LiteralPath $agentLog) { Remove-Item -LiteralPath $agentLog -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $agentLog | Out-Null
    $smokeOutput = & $java ("-Dstarsector.galaxy.kernel=shadow") ("-Dstarsector.galaxy.probe=true") ("-Dcom.fs.starfarer.settings.paths.logs=" + $agentLog) ("-javaagent:" + $AgentJar) -cp ("$TestClasses;$Classes;$CoreCp") perf.galaxy.test.AgentSmokeMain 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("agent smoke failed: " + ($smokeOutput -join ' ')) }
    $smokeText = $smokeOutput -join [Environment]::NewLine
    if ($smokeText -notmatch 'AGENT_CLASS_LOAD_OK=com\.fs\.starfarer\.campaign\.BaseLocation') { throw ("agent smoke: class load marker missing: " + $smokeText) }
    $agentLogFile = Join-Path $agentLog 'galaxy-agent.log'
    if (-not (Test-Path -LiteralPath $agentLogFile)) { throw 'agent smoke: log file missing' }
    $agentLogText = Get-Content -LiteralPath $agentLogFile -Raw
    if ($agentLogText -notmatch 'transformer installed') { throw 'agent smoke: install log missing' }
    if ($agentLogText -notmatch 'probe installed on com/fs/starfarer/campaign/BaseLocation') { throw 'agent smoke: BaseLocation transform not logged' }
    Write-Output 'AGENT_SMOKE_OK'
    $indexLog = Join-Path $Build 'agent-index-smoke-logs'
    if (Test-Path -LiteralPath $indexLog) { Remove-Item -LiteralPath $indexLog -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $indexLog | Out-Null
    $indexOutput = & $java ("-Dstarsector.galaxy.kernel=shadow") ("-Dstarsector.galaxy.index=true") ("-Dcom.fs.starfarer.settings.paths.logs=" + $indexLog) ("-javaagent:" + $AgentJar) -cp ("$TestClasses;$Classes;$CoreCp") perf.galaxy.test.AgentSmokeMain com.fs.starfarer.campaign.BaseLocation com.fs.starfarer.campaign.CampaignEngine com.fs.starfarer.campaign.StarSystem 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("agent index smoke failed: " + ($indexOutput -join ' ')) }
    $indexText = $indexOutput -join [Environment]::NewLine
    foreach ($expectedClass in @('BaseLocation', 'CampaignEngine', 'StarSystem')) {
        if ($indexText -notmatch ('AGENT_CLASS_LOAD_OK=com\.fs\.starfarer\.campaign\.' + $expectedClass)) { throw ("agent index smoke: class load marker missing for " + $expectedClass + ": " + $indexText) }
    }
    $indexLogFile = Join-Path $indexLog 'galaxy-agent.log'
    if (-not (Test-Path -LiteralPath $indexLogFile)) { throw 'agent index smoke: log file missing' }
    $indexLogText = Get-Content -LiteralPath $indexLogFile -Raw
    foreach ($expectedClass in @('BaseLocation', 'CampaignEngine', 'StarSystem')) {
        if ($indexLogText -notmatch ('index patch installed on com/fs/starfarer/campaign/' + $expectedClass)) { throw ("agent index smoke: index patch not logged for " + $expectedClass) }
    }
    Write-Output 'AGENT_INDEX_SMOKE_OK'
    $fastLog = Join-Path $Build 'agent-fastpath-smoke-logs'
    if (Test-Path -LiteralPath $fastLog) { Remove-Item -LiteralPath $fastLog -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $fastLog | Out-Null
    $fastOutput = & $java ("-Dstarsector.galaxy.kernel=shadow") ("-Dstarsector.galaxy.fastpath=true") ("-Dcom.fs.starfarer.settings.paths.logs=" + $fastLog) ("-javaagent:" + $AgentJar) -cp ("$TestClasses;$Classes;$CoreCp") perf.galaxy.test.AgentSmokeMain com.fs.starfarer.campaign.econ.CommodityOnMarket 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("agent fastpath smoke failed: " + ($fastOutput -join ' ')) }
    $fastText = $fastOutput -join [Environment]::NewLine
    if ($fastText -notmatch 'AGENT_CLASS_LOAD_OK=com\.fs\.starfarer\.campaign\.econ\.CommodityOnMarket') { throw ("agent fastpath smoke: class load marker missing: " + $fastText) }
    $fastLogFile = Join-Path $fastLog 'galaxy-agent.log'
    if (-not (Test-Path -LiteralPath $fastLogFile)) { throw 'agent fastpath smoke: log file missing' }
    $fastLogText = Get-Content -LiteralPath $fastLogFile -Raw
    if ($fastLogText -notmatch 'fastpath patch installed on com/fs/starfarer/campaign/econ/CommodityOnMarket') { throw 'agent fastpath smoke: fastpath patch not logged' }
    Write-Output 'AGENT_FASTPATH_SMOKE_OK'
    $scheduleLog = Join-Path $Build 'agent-schedule-smoke-logs'
    if (Test-Path -LiteralPath $scheduleLog) { Remove-Item -LiteralPath $scheduleLog -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $scheduleLog | Out-Null
    $scheduleOutput = & $java ("-Dstarsector.galaxy.kernel=shadow") ("-Dstarsector.galaxy.schedule=true") ("-Dstarsector.galaxy.marketDivisor=4") ("-Dcom.fs.starfarer.settings.paths.logs=" + $scheduleLog) ("-javaagent:" + $AgentJar) -cp ("$TestClasses;$Classes;$CoreCp") perf.galaxy.test.AgentSmokeMain com.fs.starfarer.campaign.econ.Economy 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("agent schedule smoke failed: " + ($scheduleOutput -join ' ')) }
    $scheduleText = $scheduleOutput -join [Environment]::NewLine
    if ($scheduleText -notmatch 'AGENT_CLASS_LOAD_OK=com\.fs\.starfarer\.campaign\.econ\.Economy') { throw ("agent schedule smoke: class load marker missing: " + $scheduleText) }
    $scheduleLogFile = Join-Path $scheduleLog 'galaxy-agent.log'
    if (-not (Test-Path -LiteralPath $scheduleLogFile)) { throw 'agent schedule smoke: log file missing' }
    $scheduleLogText = Get-Content -LiteralPath $scheduleLogFile -Raw
    if ($scheduleLogText -notmatch 'schedule patch installed on com/fs/starfarer/campaign/econ/Economy') { throw 'agent schedule smoke: schedule patch not logged' }
    Write-Output 'AGENT_SCHEDULE_SMOKE_OK'
    $combinedLog = Join-Path $Build 'agent-combined-smoke-logs'
    if (Test-Path -LiteralPath $combinedLog) { Remove-Item -LiteralPath $combinedLog -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $combinedLog | Out-Null
    $combinedClasses = @('com.fs.starfarer.campaign.BaseLocation', 'com.fs.starfarer.campaign.CampaignEngine', 'com.fs.starfarer.campaign.StarSystem', 'com.fs.starfarer.campaign.econ.CommodityOnMarket', 'com.fs.starfarer.campaign.econ.Economy')
    $combinedOutput = & $java ("-Dstarsector.galaxy.kernel=shadow") ("-Dstarsector.galaxy.index=true") ("-Dstarsector.galaxy.fastpath=true") ("-Dstarsector.galaxy.schedule=true") ("-Dstarsector.galaxy.marketDivisor=4") ("-Dcom.fs.starfarer.settings.paths.logs=" + $combinedLog) ("-javaagent:" + $AgentJar) -cp ("$TestClasses;$Classes;$CoreCp") perf.galaxy.test.AgentSmokeMain @combinedClasses 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("agent combined smoke failed: " + ($combinedOutput -join ' ')) }
    $combinedText = $combinedOutput -join [Environment]::NewLine
    foreach ($expectedClass in $combinedClasses) {
        if ($combinedText -notmatch ('AGENT_CLASS_LOAD_OK=' + [regex]::Escape($expectedClass))) { throw ("agent combined smoke: class load marker missing for " + $expectedClass + ": " + $combinedText) }
    }
    $combinedLogFile = Join-Path $combinedLog 'galaxy-agent.log'
    if (-not (Test-Path -LiteralPath $combinedLogFile)) { throw 'agent combined smoke: log file missing' }
    $combinedLogText = Get-Content -LiteralPath $combinedLogFile -Raw
    if (-not $combinedLogText.Contains('index patch installed on com/fs/starfarer/campaign/BaseLocation')) { throw 'agent combined smoke: BaseLocation index patch not logged' }
    if (-not $combinedLogText.Contains('index patch installed on com/fs/starfarer/campaign/CampaignEngine')) { throw 'agent combined smoke: CampaignEngine index patch not logged' }
    if (-not $combinedLogText.Contains('index patch installed on com/fs/starfarer/campaign/StarSystem')) { throw 'agent combined smoke: StarSystem index patch not logged' }
    if (-not $combinedLogText.Contains('fastpath patch installed on com/fs/starfarer/campaign/econ/CommodityOnMarket')) { throw 'agent combined smoke: fastpath patch not logged' }
    if (-not $combinedLogText.Contains('schedule patch installed on com/fs/starfarer/campaign/econ/Economy')) { throw 'agent combined smoke: schedule patch not logged' }
    Write-Output 'AGENT_COMBINED_SMOKE_OK'
    $ctSmokeLog = Join-Path $Build 'agent-ct095-smoke-logs'
    if (Test-Path -LiteralPath $ctSmokeLog) { Remove-Item -LiteralPath $ctSmokeLog -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $ctSmokeLog | Out-Null
    $ctSmokeClasses = @(
        'com.fs.starfarer.campaign.BaseLocation',
        'com.fs.starfarer.campaign.CampaignEngine',
        'com.fs.starfarer.campaign.StarSystem',
        'com.fs.starfarer.campaign.econ.Market',
        'com.fs.starfarer.campaign.econ.Economy',
        'com.fs.starfarer.campaign.econ.CommodityOnMarket',
        'com.fs.starfarer.campaign.rules.Memory',
        'com.fs.starfarer.campaign.Hyperspace',
        'com.fs.starfarer.campaign.Faction',
        'com.fs.starfarer.combat.entities.ContrailEmitter',
        'com.fs.starfarer.combat.entities.BaseEntity',
        'com.fs.starfarer.util.Tesselator',
        'com.fs.starfarer.util.DynamicStats',
        'com.fs.starfarer.combat.ai.FighterAI',
        'com.fs.starfarer.api.combat.MutableStat',
        'com.fs.starfarer.api.combat.StatBonus',
        'com.fs.starfarer.api.util.TimeoutTrackerMap',
        'com.fs.starfarer.loading.specs.FighterWingSpec',
        'com.fs.starfarer.renderers.JitterRenderer',
        'com.fs.starfarer.combat.entities.CustomCombatEntity')
    $ctSmokeArgs = @("-Dstarsector.galaxy.kernel=shadow") + @("-Dcom.fs.starfarer.settings.paths.logs=" + $ctSmokeLog) + @("-Dcombatturbo.log.path=" + (Join-Path $ctSmokeLog 'combat-turbo.log')) + @("-javaagent:" + $modAgentJar) + @('-cp', ("$TestClasses;$Classes;$CoreCp"), 'perf.galaxy.test.AgentSmokeMain') + $ctSmokeClasses
    $ctSmokeOutput = & $java @ctSmokeArgs 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("agent ct095 smoke failed: " + ($ctSmokeOutput -join ' ')) }
    $ctSmokeText = $ctSmokeOutput -join [Environment]::NewLine
    foreach ($expectedClass in $ctSmokeClasses) {
        if ($ctSmokeText -notmatch ('AGENT_CLASS_LOAD_OK=' + [regex]::Escape($expectedClass))) { throw ("agent ct095 smoke: class load marker missing for " + $expectedClass + ": " + $ctSmokeText) }
    }
    if ($ctSmokeText -match 'ClassFormatError|VerifyError|ClassNotFoundException|NoClassDefFoundError') { throw ("agent ct095 smoke: linkage error in output: " + $ctSmokeText) }
    $ctAgentLogFile = Join-Path $ctSmokeLog 'galaxy-agent.log'
    if (-not (Test-Path -LiteralPath $ctAgentLogFile)) { throw 'agent ct095 smoke: galaxy-agent.log missing' }
    $ctAgentLogText = Get-Content -LiteralPath $ctAgentLogFile -Raw
    if ($ctAgentLogText -notmatch 'combat-turbo entry active=true') { throw ("agent ct095 smoke: CT entry not active: " + $ctAgentLogText) }
    if ($ctAgentLogText -notmatch 'loaded=true') { throw ("agent ct095 smoke: CT loaded flag missing: " + $ctAgentLogText) }
    if ($ctAgentLogText -notmatch 'conflictDisabled=false') { throw ("agent ct095 smoke: unexpected CT conflict: " + $ctAgentLogText) }
    if ($ctAgentLogText -notmatch 'version=0\.9\.5') { throw ("agent ct095 smoke: CT version 0.9.5 missing: " + $ctAgentLogText) }
    if ($ctAgentLogText -notmatch 'BVH_GUARD certified marker=galaxy-bvh-ai-readonly') { throw ("agent ct095 smoke: BVH guard certification missing: " + $ctAgentLogText) }
    $ctLogFile = Join-Path $ctSmokeLog 'combat-turbo.log'
    if (-not (Test-Path -LiteralPath $ctLogFile)) { throw 'agent ct095 smoke: combat-turbo.log missing' }
    $ctLogText = Get-Content -LiteralPath $ctLogFile -Raw
    if ($ctLogText -notmatch 'Startup summary: Combat Turbo 0\.9\.5') { throw ("agent ct095 smoke: CT 0.9.5 startup summary missing: " + $ctLogText) }
    if ($ctLogText -notmatch 'CflhNameVerifierProbe: strict=') { throw ("agent ct095 smoke: CFLH probe line missing: " + $ctLogText) }
    foreach ($appliedPatch in @('damage-color-cache', 'wave4-ai-guard-bounds', 'tesselator-bounds-cache', 'wave4-ai-guard-dynamic-stats', 'fighter-ai-target-wing-fastpath', 'fighter-ai-returning-race-guard', 'fighter-ai-missile-squad-cache', 'wave4-ai-guard-mutable-stat', 'wave4-ai-guard-stat-bonus', 'wave4-ai-guard-timeout-map')) {
        if ($ctLogText -notmatch ($appliedPatch + ' Entry\[state=APPLIED')) { throw ("agent ct095 smoke: CT patch not APPLIED: " + $appliedPatch) }
    }
    if ($ctLogText -match 'state=FAILED_VERIFY') { throw ("agent ct095 smoke: FAILED_VERIFY present: " + $ctLogText) }
    Write-Output 'AGENT_CT095_SMOKE_OK'
    $patchedDir = Join-Path $Build 'patched-classes'
    if (Test-Path -LiteralPath $patchedDir) { Remove-Item -LiteralPath $patchedDir -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $patchedDir | Out-Null
    & $java ("-Dstarsector.core=" + $TestCore) -cp ("$TestClasses;$Classes;$Asm;$AsmTree;$CoreCp") perf.galaxy.test.PatchDumpMain $patchedDir
    if ($LASTEXITCODE -ne 0) { throw 'patch dump failed' }
    $behaviorCp = "$patchedDir;$TestClasses;$Classes;$CoreCp"
    $mikoDir = Join-Path $GameRoot 'mikohime'
    if (Test-Path -LiteralPath $mikoDir) { $behaviorCp = $behaviorCp + ";$mikoDir\*" }
    $behaviorLogs = Join-Path $Build 'behavior-logs'
    if (Test-Path -LiteralPath $behaviorLogs) { Remove-Item -LiteralPath $behaviorLogs -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $behaviorLogs | Out-Null
    $behaviorOutput = & $java '-XX:+UnlockDiagnosticVMOptions' '-XX:-BytecodeVerificationLocal' '-XX:-BytecodeVerificationRemote' '-Dstarsector.galaxy.index.shadow=true' ("-Dstarsector.core=" + $TestCore) ("-Dcom.fs.starfarer.settings.paths.logs=" + $behaviorLogs) -cp $behaviorCp perf.galaxy.test.LocationIndexBehaviorMain 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("index behavior test failed: " + ($behaviorOutput -join ' ')) }
    $behaviorText = $behaviorOutput -join [Environment]::NewLine
    if ($behaviorText -notmatch 'INDEX_BEHAVIOR_OK') { throw ("index behavior marker missing: " + $behaviorText) }
    if ($behaviorText -notmatch 'INDEX_SHADOW_MISMATCHES=0') { throw ("index shadow mismatch: " + $behaviorText) }
    if ($behaviorText -notmatch 'STAR_SYSTEM_SHADOW_MISMATCHES=0') { throw ("star system shadow mismatch: " + $behaviorText) }
    Write-Output 'INDEX_BEHAVIOR_OK'
    Write-Output 'INDEX_SHADOW_OK'
    if ($behaviorText -notmatch 'TAG_SHADOW_MISMATCHES=0') { throw ("tag shadow mismatch: " + $behaviorText) }
    Write-Output 'STAR_SYSTEM_SHADOW_OK'
    Write-Output 'TAG_SHADOW_OK'
    $starBehaviorOutput = & $java '-XX:+UnlockDiagnosticVMOptions' '-XX:-BytecodeVerificationLocal' '-XX:-BytecodeVerificationRemote' '-Dstarsector.galaxy.index.shadow=true' ("-Dstarsector.core=" + $TestCore) ("-Dcom.fs.starfarer.settings.paths.logs=" + $behaviorLogs) -cp $behaviorCp perf.galaxy.test.StarSystemIndexBehaviorMain 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("star system behavior failed: " + ($starBehaviorOutput -join ' ')) }
    $starBehaviorText = $starBehaviorOutput -join [Environment]::NewLine
    if ($starBehaviorText -notmatch 'STAR_SYSTEM_BEHAVIOR_OK') { throw ("star system behavior marker missing: " + $starBehaviorText) }
    if ($starBehaviorText -notmatch 'STAR_SYSTEM_REAL_MISMATCHES=0') { throw ("star system real shadow mismatch: " + $starBehaviorText) }
    Write-Output 'STAR_SYSTEM_BEHAVIOR_OK'
    $commodityOutput = & $java '-XX:+UnlockDiagnosticVMOptions' '-XX:-BytecodeVerificationLocal' '-XX:-BytecodeVerificationRemote' ("-Dstarsector.core=" + $TestCore) -cp $behaviorCp perf.galaxy.test.CommodityEventModBehaviorMain 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("commodity behavior test failed: " + ($commodityOutput -join ' ')) }
    if (($commodityOutput -join [Environment]::NewLine) -notmatch 'COMMODITY_BEHAVIOR_OK') { throw ("commodity behavior marker missing: " + ($commodityOutput -join ' ')) }
    Write-Output 'COMMODITY_BEHAVIOR_OK'
    $campaignIdOutput = & $java '-XX:+UnlockDiagnosticVMOptions' '-XX:-BytecodeVerificationLocal' '-XX:-BytecodeVerificationRemote' ("-Dstarsector.core=" + $TestCore) -cp $behaviorCp perf.galaxy.test.CampaignEntityIdMapBehaviorMain 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("campaign id map behavior failed: " + ($campaignIdOutput -join ' ')) }
    if (($campaignIdOutput -join [Environment]::NewLine) -notmatch 'CAMPAIGN_ID_MAP_BEHAVIOR_OK') { throw ("campaign id map behavior marker missing: " + ($campaignIdOutput -join ' ')) }
    Write-Output 'CAMPAIGN_ID_MAP_BEHAVIOR_OK'
    $batchOutput = & $java ("-Dstarsector.galaxy.marketDivisor=4") -cp ("$TestClasses;$Classes;$CoreCp") perf.galaxy.test.MarketBatchBehaviorMain 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("market batch behavior failed: " + ($batchOutput -join ' ')) }
    if (($batchOutput -join [Environment]::NewLine) -notmatch 'MARKET_BATCH_BEHAVIOR_OK') { throw ("market batch marker missing: " + ($batchOutput -join ' ')) }
    Write-Output 'MARKET_BATCH_BEHAVIOR_OK'
}
