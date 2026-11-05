#requires -Version 5.1
<#
    probe.ps1 — launch the app and collect machine-checkable evidence.

    Usage:
        .\tools\agent\probe.ps1
        .\tools\agent\probe.ps1 -Release -Tag after-login -Activity top.lilink.app.debug/.MainActivity

    Writes into tools/agent/out/:
        <tag>.png   screenshot
        <tag>.xml   uiautomator hierarchy (assert on text / content-desc, not pixels)
        <tag>.log   crash + app logcat window

    Exit 1 when the launch crashed, ANR'd, or the activity never came to the foreground.
#>
[CmdletBinding()]
param(
    [switch]$Release,
    [string]$Tag = 'probe',
    [string]$Activity,
    [int]$WaitSeconds = 3,
    [switch]$NoWake
)

$ErrorActionPreference = 'Continue'

$repoRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$outDir = Join-Path $PSScriptRoot 'out'
$adb = if ($env:ADB) { $env:ADB } else { 'C:\Dev_Env\AndroidSdk\platform-tools\adb.exe' }

$appId = if ($Release) { 'top.lilink.app' } else { 'top.lilink.app.debug' }
$component = if ($Activity) { $Activity } else { "$appId/top.lilink.app.MainActivity" }

New-Item -ItemType Directory -Force $outDir | Out-Null

$devices = & $adb devices | Select-String -Pattern '\sdevice$'
if (-not $devices) {
    Write-Host 'NO DEVICE' -ForegroundColor Red
    exit 2
}

if (-not $NoWake) {
    # A sleeping screen yields an all-black screencap even though the app renders fine.
    & $adb shell svc power stayon true | Out-Null
    & $adb shell input keyevent KEYCODE_WAKEUP | Out-Null
    & $adb shell wm dismiss-keyguard | Out-Null
}

& $adb logcat -c

$start = & $adb shell am start -W -n $component 2>&1
$start | ForEach-Object { Write-Host "  $_" }

Start-Sleep -Seconds $WaitSeconds

$png = Join-Path $outDir "$Tag.png"
$xml = Join-Path $outDir "$Tag.xml"
$log = Join-Path $outDir "$Tag.log"

& $adb shell screencap -p /sdcard/lilink-probe.png | Out-Null
& $adb pull /sdcard/lilink-probe.png $png | Out-Null
& $adb shell uiautomator dump /sdcard/lilink-probe.xml | Out-Null
& $adb pull /sdcard/lilink-probe.xml $xml | Out-Null

$logcat = & $adb logcat -d -v time 2>&1
$crash = & $adb logcat -d -v time -b crash 2>&1
($logcat + '--- crash buffer ---' + $crash) | Set-Content -Path $log -Encoding utf8

# --- verdict -------------------------------------------------------------
$failures = @()
if ($logcat -match 'FATAL EXCEPTION') { $failures += 'FATAL EXCEPTION in logcat' }
if ($logcat -match 'ANR in ') { $failures += 'ANR in logcat' }
if ("$start" -notmatch 'Status: ok') { $failures += "am start did not return ok" }

$focus = & $adb shell "dumpsys window | grep mCurrentFocus" 2>&1
if ("$focus" -notmatch [regex]::Escape($appId)) { $failures += "activity not focused: $focus" }

# --- report --------------------------------------------------------------
if (Test-Path $xml) {
    $doc = Get-Content $xml -Raw -Encoding UTF8
    $texts = [regex]::Matches($doc, "text=['""]([^'""]+)['""]") | ForEach-Object { $_.Groups[1].Value }
    Write-Host 'visible text:' -ForegroundColor Cyan
    $texts | Select-Object -First 25 | ForEach-Object { Write-Host "  $_" }
}

Write-Host "artifacts: $png / $xml / $log"

if ($failures.Count -gt 0) {
    Write-Host 'PROBE FAILED' -ForegroundColor Red
    $failures | ForEach-Object { Write-Host "  - $_" }
    exit 1
}

Write-Host 'PROBE OK' -ForegroundColor Green
