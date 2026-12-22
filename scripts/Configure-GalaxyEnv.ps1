#requires -Version 5.1
<#
.SYNOPSIS
StarCore unified environment entry (C1/C2/C3): Configure-GalaxyEnv.ps1
Exit codes: 0 ok/noop; 2 dry-run has actions; 3 dry-run empty; 10 preflight/rules error; 11 failed+rolled back; 12 failed+rollback incomplete; 20 lock; 21 busy/readonly; 22 silent needs consent.
#>
param(
    [ValidateSet('Auto','Install','Upgrade','Repair','FirstRun','Uninstall')][string]$Mode = 'Auto',
    [string]$GameRoot = '',
    [string]$PackageRoot = '',
    [string]$ConfigDir = '',
    [switch]$DryRun,
    [switch]$Json,
    [switch]$Silent,
    [switch]$NoAutoDisable,
    [switch]$NoEnable,
    [switch]$SkipJarPatch,
    [switch]$RestoreDisabledMods,
    [switch]$RemoveEngine,
    [switch]$RemoveFr,
    [switch]$RemoveHypernova,
    [switch]$RemoveMiko,
    [switch]$RemoveJdk25,
    [switch]$RemoveVram,
    [switch]$RemoveGeneratedMiko,
    [switch]$RemoveModFolder,
    [switch]$RestoreJar,
    [switch]$PurgeUserConfig,
    [switch]$AfterSelfUpdate,
    [switch]$RecoverStaleTxn,
    [switch]$Consent,
    [switch]$Confirm,
    [switch]$Strict,
    [string]$TestConsentAnswer = '',
    [int]$TestFailAfter = -1,
    [int]$TestAbortAfter = -1
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Off
$script:EnvScriptRoot = $PSScriptRoot
Import-Module (Join-Path $PSScriptRoot 'lib\GalaxyEnv.Common.psm1') -Force -DisableNameChecking
Import-Module (Join-Path $PSScriptRoot 'lib\GalaxyEnv.Transforms.psm1') -Force -DisableNameChecking
Import-Module (Join-Path $PSScriptRoot 'lib\GalaxyEnv.Compat.psm1') -Force -DisableNameChecking
Import-Module (Join-Path $PSScriptRoot 'lib\GalaxyEnv.Verify.psm1') -Force -DisableNameChecking
Import-Module (Join-Path $PSScriptRoot 'lib\GalaxyEnv.Apply.psm1') -Force -DisableNameChecking
Import-Module (Join-Path $PSScriptRoot 'lib\GalaxyEnv.Plan.psm1') -Force -DisableNameChecking
$script:EnvExitCode = 0
try { [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false) } catch { }

function Write-EnvOut([object]$Result) {
    if ($Json) { Write-Output (ConvertTo-EnvJson -Value $Result -Compress); return }
    $code = [int]$Result.exitCode
    if ($Result.blockers -and @($Result.blockers).Count -gt 0) {
        foreach ($b in @($Result.blockers)) { Write-Output ("ENV_BLOCKED code=" + $b.code + " message=" + $b.message) }
        Write-Output ("ENV_BLOCKED exit=" + $code); return
    }
    if ($Result.dryRun) {
        Write-Output ("ENV_DRYRUN mode=" + $Result.mode + " actions=" + @($Result.actions).Count + " stamp=" + $Result.stamp + " planHash=" + $Result.planHash)
        foreach ($a in @($Result.actions)) { Write-Output ("ACTION id=" + $a.id + " kind=" + $a.kind + " target=" + $a.target + " summary=" + $a.summary) }
        if ($Result.Contains('consentRequired')) { foreach ($cr in @($Result.consentRequired)) { Write-Output ("CONSENT_REQUIRED id=" + $cr.modId + " rule=" + $cr.ruleId) } }
        if (@($Result.actions).Count -eq 0) { Write-Output "ENV_DRYRUN_EMPTY" }
        Write-Output ("ENV_DRYRUN_EXIT exit=" + $code); return
    }
    foreach ($w in @($Result.warnings)) { if ($w) { Write-Output ("WARN " + $w) } }
    if ($Result.noop) { Write-Output ("ENV_NOOP mode=" + $Result.mode + " planHash=" + $Result.planHash); Write-Output ("MIGRATIONS removed=0 kept=" + @($Result.kept).Count + " skipped=" + @($Result.skipped).Count + " backup=") }
    elseif ($Result.ok) {
        Write-Output ("ENV_OK stamp=" + $Result.stamp + " mode=" + $Result.mode + " actions=" + @($Result.actions).Count + " removed=" + $Result.totals.removed + " kept=" + $Result.totals.kept + " skipped=" + $Result.totals.skipped + " disabled=" + @($Result.disabledMods).Count + " restored=" + @($Result.restoredMods).Count + " backup=" + $Result.backupRoot)
        Write-Output ("MIGRATIONS removed=" + $Result.totals.removed + " kept=" + $Result.totals.kept + " skipped=" + $Result.totals.skipped + " backup=" + $Result.backupRoot)
        Write-Output ("ENV_REPORT env=" + $Result.envReportPath + " compat=" + $Result.compatReportPath)
    }
    elseif ($code -eq 11) { Write-Output ("ENV_ROLLBACK_OK error=" + $Result.error + " txn=" + $Result.txnDir) }
    elseif ($code -eq 12) { Write-Output ("ENV_ROLLBACK_PARTIAL error=" + $Result.error + " errors=" + (@($Result.rollbackErrors) -join ";") + " txn=" + $Result.txnDir) }
    else { Write-Output ("ENV_FAILED exit=" + $code + " error=" + $Result.error) }
}

function Resolve-EnvMode([string]$Requested, [string]$GameRoot, [string]$PackageRoot) {
    if ($Requested -ne 'Auto') { return $Requested }
    if ($RemoveEngine -or $RemoveFr -or $RemoveHypernova -or $RemoveMiko -or $RemoveJdk25 -or $RemoveVram -or $RemoveGeneratedMiko -or $RemoveModFolder -or $RestoreJar) { return 'Uninstall' }
    $pkgVer = ''; $pfile = Join-Path $PackageRoot 'config\engine-version.txt'; if (Test-Path -LiteralPath $pfile) { $pkgVer = ([System.IO.File]::ReadAllText($pfile)).Trim() }
    $liveMod = Join-Path $GameRoot 'mods\galaxy-kernel'
    if (-not (Test-Path -LiteralPath $liveMod -PathType Container)) { return "Install" }
    if ((-not (Test-Path -LiteralPath (Join-Path $liveMod 'engine-version.txt'))) -and (-not (Test-Path -LiteralPath (Join-Path $liveMod 'mod_info.json')))) { return "Install" }
    $liveVer = ''; $lfile = Join-Path $liveMod 'engine-version.txt'; if (Test-Path -LiteralPath $lfile) { $liveVer = ([System.IO.File]::ReadAllText($lfile)).Trim() }
    $pkgModVer = ''; $pm = Join-Path $PackageRoot 'mod\galaxy-kernel\engine-version.txt'; if (Test-Path -LiteralPath $pm) { $pkgModVer = ([System.IO.File]::ReadAllText($pm)).Trim() }
    if ($pkgModVer -and $liveVer -ne $pkgModVer) { return 'Upgrade' }
    if ((-not $pkgModVer) -and $pkgVer -and $liveVer -ne $pkgVer) { return 'Upgrade' }
    return 'Repair'
}

function Invoke-ConfigureGalaxyEnv {
    try {
        if (-not $PackageRoot) { $PackageRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path }
        $PackageRoot = (Resolve-Path -LiteralPath $PackageRoot).Path
        if (-not $GameRoot) {
            $cand = Join-Path $PackageRoot 'starsector-core\starfarer_obf.jar'
            if (Test-Path -LiteralPath $cand) { $GameRoot = $PackageRoot }
            else { $sib = Join-Path (Split-Path -Parent $PackageRoot) "Starsector"; if (Test-Path -LiteralPath (Join-Path $sib "starsector-core\starfarer_obf.jar")) { $GameRoot = $sib } else { $GameRoot = $PackageRoot } }
        }
        $resolvedMode = Resolve-EnvMode -Requested $Mode -GameRoot $GameRoot -PackageRoot $PackageRoot
        $manifestInfo = Get-EnvManifest -PackageRoot $PackageRoot -GameRoot $GameRoot -ConfigDir $ConfigDir
        if ($AfterSelfUpdate -and $resolvedMode -ne 'Uninstall' -and $resolvedMode -ne 'Upgrade') { $resolvedMode = 'Upgrade' }
        $ctx = @{
            GameRoot = $GameRoot; PackageRoot = $PackageRoot; ConfigDir = $ConfigDir; Mode = $resolvedMode; RequestedMode = $Mode;
            DryRun = [bool]$DryRun; Json = [bool]$Json; Silent = [bool]$Silent; NoAutoDisable = [bool]$NoAutoDisable; NoEnable = [bool]$NoEnable; SkipJarPatch = [bool]$SkipJarPatch;
            RestoreDisabledMods = [bool]$RestoreDisabledMods;
            RemoveEngine = [bool]$RemoveEngine; RemoveFr = [bool]$RemoveFr; RemoveHypernova = [bool]$RemoveHypernova; RemoveMiko = [bool]$RemoveMiko; RemoveJdk25 = [bool]$RemoveJdk25;
            RemoveVram = [bool]$RemoveVram; RemoveGeneratedMiko = [bool]$RemoveGeneratedMiko; RemoveModFolder = [bool]$RemoveModFolder; RestoreJar = [bool]$RestoreJar; PurgeUserConfig = [bool]$PurgeUserConfig;
            TestFailAfter = [int]$TestFailAfter; TestAbortAfter = [int]$TestAbortAfter; AfterSelfUpdate = [bool]$AfterSelfUpdate; Consent = ([bool]$Consent -or [bool]$Confirm); Strict = [bool]$Strict; TestConsentAnswer = [string]$TestConsentAnswer; ManifestInfo = $manifestInfo
        }
        if ($RecoverStaleTxn) {
            $rec = Invoke-EnvStaleRecovery -Context $ctx -DryRunOnly ([bool]$DryRun)
            if ($rec.Active) {
                $result = [ordered]@{ exitCode = 20; ok = $false; dryRun = [bool]$DryRun; mode = 'RecoverStaleTxn'; blockers = @(@{ code = 'LOCKED'; message = 'env lock held by another process'; exit = 20 }); error = 'LOCKED' }
                Write-EnvOut $result; $script:EnvExitCode = 20; return
            }
            $recExit = 0; if ([int]$rec.Failed -gt 0) { $recExit = 12 } elseif ($DryRun) { if ([int]$rec.Found -gt 0) { $recExit = 2 } else { $recExit = 3 } }
            if ([int]$rec.Failed -gt 0) {
                $result = [ordered]@{ exitCode = 12; ok = $false; dryRun = [bool]$DryRun; mode = 'RecoverStaleTxn'; blockers = @(@{ code = 'STALE_TXN_RECOVERY_FAILED'; message = (@($rec.Errors) -join '; '); exit = 12 }); error = (@($rec.Errors) -join '; '); staleTxn = $rec }
                Write-EnvOut $result; $script:EnvExitCode = 12; return
            }
            if ($Json) { Write-Output (ConvertTo-EnvJson -Value ([ordered]@{ exitCode = $recExit; ok = $true; dryRun = [bool]$DryRun; mode = 'RecoverStaleTxn'; staleTxn = @{ found = [int]$rec.Found; recovered = [int]$rec.Recovered; failed = [int]$rec.Failed; dryRun = [bool]$DryRun; dirs = @($rec.Dirs) } }) -Compress) }
            else { Write-Output ('STALE_TXN found=' + [int]$rec.Found + ' recovered=' + [int]$rec.Recovered + ' failed=' + [int]$rec.Failed + ' dryRun=' + [bool]$DryRun) }
            $script:EnvExitCode = $recExit; return
        }
        if (-not $DryRun) {
            $preInfo = Get-EnvStaleTxnInfo -GameRoot $ctx.GameRoot -Manifest $manifestInfo.Manifest
            if ($preInfo.Active) {
                $result = [ordered]@{ exitCode = 20; ok = $false; dryRun = $false; mode = $resolvedMode; blockers = @(@{ code = 'LOCKED'; message = 'env lock held by another process'; exit = 20 }); error = 'LOCKED' }
                Write-EnvOut $result; $script:EnvExitCode = 20; return
            }
            if (@($preInfo.Dirs).Count -gt 0) {
                $preStale = Invoke-EnvStaleRecovery -Context $ctx -DryRunOnly $false
                if ([int]$preStale.Failed -gt 0) {
                    $msg = 'STALE_TXN_RECOVERY_FAILED errors=' + (@($preStale.Errors) -join '; ')
                    $result = [ordered]@{ exitCode = 12; ok = $false; dryRun = $false; mode = $resolvedMode; blockers = @(@{ code = 'STALE_TXN_RECOVERY_FAILED'; message = $msg; exit = 12 }); error = $msg; staleTxn = $preStale }
                    Write-EnvOut $result; $script:EnvExitCode = 12; return
                }
                $ctx['StaleRecovered'] = [int]$preStale.Recovered
            }
        }
        $plan = New-EnvPlan -Context $ctx
        if (@($plan.Blockers).Count -gt 0) {
            $b = $plan.Blockers[0]; $exit = [int]$b.exit; if ($Silent -and $b.code -eq 'NEEDS_CONSENT') { $exit = 22 }
            $result = [ordered]@{ exitCode = $exit; ok = $false; dryRun = [bool]$DryRun; mode = $resolvedMode; planHash = [string]$plan.PlanHash; blockers = @($plan.Blockers); error = [string]$b.message; stamp = [string]$plan.Stamp }
            Write-EnvOut $result; $script:EnvExitCode = $exit; return
        }
        if ($Strict -and (@($plan.Warnings).Count -gt 0)) {
            $firstW = [string]@($plan.Warnings)[0]
            $smsg = 'warnings=' + @($plan.Warnings).Count + ' first=' + $firstW
            $result = [ordered]@{ exitCode = 10; ok = $false; dryRun = [bool]$DryRun; mode = $resolvedMode; planHash = [string]$plan.PlanHash; blockers = @(@{ code = 'STRICT_WARNINGS'; message = $smsg; exit = 10 }); error = $smsg; warnings = @($plan.Warnings); stamp = [string]$plan.Stamp; source = [string]$plan.Source; invariants = @($plan.Invariants) }
            Write-EnvOut $result; $script:EnvExitCode = 10; return
        }
        if ((-not $DryRun) -and (@($plan.ConsentRequired).Count -gt 0) -and (-not ([bool]$Consent -or [bool]$Confirm))) {
            $ids = @($plan.ConsentRequired | ForEach-Object { [string]$_.modId + ':' + [string]$_.ruleId }) -join ', '
            $noTty = ([Console]::IsInputRedirected) -or (-not [Environment]::UserInteractive)
            $simulated = ($TestConsentAnswer -ne '') -or $PSBoundParameters.ContainsKey('TestConsentAnswer')
            $consented = $false
            if ($simulated -and -not $Silent) {
                $ans = [string]$TestConsentAnswer
                if ($ans -and ($ans.Trim() -match '^(y|yes)$')) { $consented = $true }
            } elseif (-not $Silent -and -not $noTty) {
                [Console]::Write(('These overlap mods need confirmation to auto-disable: ' + $ids + ' [y/N]: '))
                $ans = [Console]::ReadLine()
                if ($ans -and ($ans.Trim() -match '^(y|yes)$')) { $consented = $true }
            }

            if (-not $consented) {
                $msg = ('consent required for auto-disable: ' + $ids + '; pass -Consent or -Confirm')
                if ($Silent) { $msg = 'SILENT_NEEDS_CONSENT ' + $msg }
                $result = [ordered]@{ exitCode = 22; ok = $false; dryRun = [bool]$DryRun; mode = $resolvedMode; planHash = [string]$plan.PlanHash; blockers = @(@{ code = 'NEEDS_CONSENT'; message = $msg; exit = 22 }); error = $msg; consentRequired = @($plan.ConsentRequired); stamp = [string]$plan.Stamp }
                Write-EnvOut $result; $script:EnvExitCode = 22; return
            }
        }
        $consentGranted = ([bool]$Consent -or [bool]$Confirm) -or (($TestConsentAnswer -ne '') -and ($TestConsentAnswer.Trim() -match '^(?i)(y|yes)$') -and (-not $Silent))
        if ((@($plan.ConsentRequired).Count -gt 0) -and $consentGranted) { $plan.Warnings = @($plan.Warnings) + @('CONSENT_GRANTED count=' + @($plan.ConsentRequired).Count) }
        if ($DryRun) {
            $actionsOut = @(); foreach ($a in @($plan.Actions)) { $actionsOut += [ordered]@{ id = [string]$a.Id; kind = [string]$a.Kind; target = [string]$a.TargetRel; summary = [string]$a.Summary; before = [string]$a.Before; after = [string]$a.After; diff = @($a.Diff); requiresConsent = [bool]$a.RequiresConsent; backup = [bool]$a.Backup } }
            $exit = 2; if (@($plan.Actions).Count -eq 0) { $exit = 3 }
            $result = [ordered]@{ schemaVersion = 1; actionSchemaVersion = 1; exitCode = $exit; ok = $true; dryRun = $true; noop = (@($plan.Actions).Count -eq 0); mode = $resolvedMode; stamp = [string]$plan.Stamp; planHash = [string]$plan.PlanHash; manifestSha256 = [string]$plan.ManifestSha; actions = $actionsOut; removed = @(); kept = @($plan.Kept); skipped = @($plan.Skipped); totals = @{ removed = 0; kept = @($plan.Kept).Count; skipped = @($plan.Skipped).Count; backupBytes = 0 }; warnings = @($plan.Warnings); disabledMods = @($plan.Disabled | ForEach-Object { [string]$_.modId }); consentRequired = @($plan.ConsentRequired); source = [string]$plan.Source; invariants = @($plan.Invariants); ruleMappings = @($plan.RuleMappings); modHints = @($plan.ModHints); blockers = @() }
            Write-EnvOut $result; $script:EnvExitCode = $exit; return
        }
        $apply = Invoke-EnvApply -Context $ctx -Plan $plan
        Write-EnvOut $apply.Report
        $script:EnvExitCode = [int]$apply.ExitCode; return
    } catch {
        $msg = $_.Exception.Message
        $result = [ordered]@{ exitCode = 10; ok = $false; dryRun = [bool]$DryRun; mode = $Mode; blockers = @(@{ code = 'ENV_EXCEPTION'; message = $msg; exit = 10 }); error = $msg }
        Write-EnvOut $result; $script:EnvExitCode = 10; return
    }
}

Invoke-ConfigureGalaxyEnv
exit $script:EnvExitCode
