[CmdletBinding()]
param(
    [switch]$SkipLint
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$workspaceRoot = Split-Path -Parent $projectRoot

$androidSdk = if ($env:ANDROID_SDK_ROOT) {
    $env:ANDROID_SDK_ROOT
} else {
    Join-Path $workspaceRoot '.android-sdk'
}
$javaHome = if ($env:JAVA_HOME) {
    $env:JAVA_HOME
} else {
    'C:\Program Files\Java\jdk-21'
}
$gradleHome = if ($env:GRADLE_USER_HOME) {
    $env:GRADLE_USER_HOME
} else {
    Join-Path $env:USERPROFILE '.gradle'
}

$standaloneGradle = Join-Path $workspaceRoot '.gradle-8.13\gradle-8.13\bin\gradle.bat'
$wrapperGradle = Join-Path $projectRoot 'gradlew.bat'
$gradle = if (Test-Path -LiteralPath $standaloneGradle) {
    $standaloneGradle
} elseif (Test-Path -LiteralPath $wrapperGradle) {
    $wrapperGradle
} else {
    throw '未找到 Gradle。'
}

if (-not (Test-Path -LiteralPath $androidSdk)) {
    throw "Android SDK 不存在：$androidSdk"
}
if (-not (Test-Path -LiteralPath (Join-Path $javaHome 'bin\java.exe'))) {
    throw "JDK 不存在：$javaHome"
}

$env:ANDROID_SDK_ROOT = $androidSdk
$env:ANDROID_HOME = $androidSdk
$env:JAVA_HOME = $javaHome
$env:GRADLE_USER_HOME = $gradleHome

$tasks = @(':app:testDebugUnitTest', ':app:assembleDebug')
if (-not $SkipLint) {
    $tasks += ':app:lintDebug'
}

& $gradle --offline @tasks
if ($LASTEXITCODE -ne 0) {
    throw "Gradle 构建失败，退出码：$LASTEXITCODE"
}

$apk = Join-Path $projectRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (-not (Test-Path -LiteralPath $apk)) {
    throw "构建成功但未找到 APK：$apk"
}

Write-Output "APK=$apk"
