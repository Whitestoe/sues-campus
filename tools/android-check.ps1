[CmdletBinding()]
param(
    [string]$Serial
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$workspaceRoot = Split-Path -Parent $projectRoot
$adb = Join-Path $workspaceRoot '.android-sdk\platform-tools\adb.exe'

if (-not (Test-Path -LiteralPath $adb)) {
    throw "未找到 adb：$adb"
}

if (-not $Serial) {
    $devices = @(
        & $adb devices |
            Select-String -Pattern '^(\S+)\s+device$' |
            ForEach-Object { $_.Matches[0].Groups[1].Value }
    )
    if ($devices.Count -ne 1) {
        throw '请通过 -Serial 指定唯一设备。'
    }
    $Serial = $devices[0]
}

Write-Output "SERIAL=$Serial"
& $adb -s $Serial shell dumpsys window |
    Select-String -Pattern 'mCurrentFocus'
& $adb -s $Serial shell dumpsys package com.sues.campusassistant |
    Select-String -Pattern 'versionName|versionCode' |
    Select-Object -First 4
& $adb -s $Serial shell dumpsys accessibility |
    Select-String -Pattern 'Bound services|Crashed services' -Context 0,1

$automationXml = (& $adb -s $Serial shell run-as com.sues.campusassistant `
    cat shared_prefs/electricity-automation.xml 2>$null) -join "`n"
if ($automationXml -match '<string name="status">([^<]*)</string>') {
    Write-Output "AUTOMATION_STATUS=$($Matches[1])"
}
