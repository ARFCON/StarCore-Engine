param(
    [string]$GameRoot = (Join-Path $PSScriptRoot '..\..\..\Starsector'),
    [string]$LogDir = ''
)
$ErrorActionPreference = 'Stop'
if (-not $LogDir) { $LogDir = Join-Path $GameRoot 'starsector-core' }
$agentLog = Join-Path $LogDir 'galaxy-agent.log'
$shadowLog = Join-Path $LogDir 'galaxy-index-shadow.log'
if (-not (Test-Path -LiteralPath $agentLog)) { throw "missing agent log: $agentLog" }
$agentText = Get-Content -LiteralPath $agentLog -Raw
$errors = New-Object 'System.Collections.Generic.List[string]'
$required = @(
    'transformer installed',
    'index patch installed on com/fs/starfarer/campaign/BaseLocation',
    'index patch installed on com/fs/starfarer/campaign/CampaignEngine',
    'index patch installed on com/fs/starfarer/campaign/StarSystem'
)
foreach ($needle in $required) {
    if (-not $agentText.Contains($needle)) { $errors.Add('missing agent log: ' + $needle) }
}
if (($agentText -match 'fastpath=true') -and -not $agentText.Contains('fastpath patch installed on com/fs/starfarer/campaign/econ/CommodityOnMarket')) {
    $errors.Add('fastpath=true but CommodityOnMarket patch is not logged')
}
if (($agentText -match 'schedule=true') -and -not $agentText.Contains('schedule patch installed on com/fs/starfarer/campaign/econ/Economy')) {
    $errors.Add('schedule=true but Economy patch is not logged')
}
$mismatchLines = 0
if (Test-Path -LiteralPath $shadowLog) {
    $mismatchLines = @(Get-Content -LiteralPath $shadowLog).Count
    if ($mismatchLines -gt 0) { $errors.Add('shadow mismatch lines: ' + $mismatchLines) }
}
if ($errors.Count -gt 0) {
    foreach ($item in $errors) { Write-Output ('FAIL ' + $item) }
    Write-Output ('SHADOW_MISMATCH_LINES=' + $mismatchLines)
    exit 1
}
Write-Output 'AGENT_LOG_OK'
Write-Output ('SHADOW_MISMATCH_LINES=' + $mismatchLines)
Write-Output 'SHADOW_AUDIT_OK'
