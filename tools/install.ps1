[CmdletBinding()]
param(
    [string]$Serial,
    [switch]$SkipBuild,
    [switch]$NoLaunch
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

if (-not $SkipBuild) {
    & (Join-Path $PSScriptRoot 'build.ps1')
    if ($LASTEXITCODE -ne 0) {
        throw '构建步骤失败。'
    }
}

$apk = Join-Path $projectRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (-not (Test-Path -LiteralPath $apk)) {
    throw "未找到 APK：$apk"
}

& $adb -s $Serial install -r $apk
if ($LASTEXITCODE -ne 0) {
    throw 'APK 安装失败。'
}

& $adb -s $Serial shell settings put secure enabled_accessibility_services `
    'com.sues.campusassistant/com.sues.campusassistant.ElectricityAutomationService'
& $adb -s $Serial shell settings put secure accessibility_enabled 1

if (-not $NoLaunch) {
    & $adb -s $Serial shell monkey `
        -p com.sues.campusassistant `
        -c android.intent.category.LAUNCHER 1 | Out-Null
}

Write-Output "INSTALLED_SERIAL=$Serial"
Write-Output "APK=$apk"
