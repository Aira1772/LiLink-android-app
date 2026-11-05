#requires -Version 5.1
<#
    probe.ps1 鈥?launch the app and collect machine-checkable evidence.

    Usage:
        .\tools\agent\probe.ps1
        .\tools\agent\probe.ps1 -Serial 0123456789ABCDEF -Tag api25
        .\tools\agent\probe.ps1 -Tag api25 -TapText '妫€鏌ュ悗绔繛閫氭€? -Expect 'HTTP 200' -Fresh

    Writes into tools/agent/out/:
        <tag>.png / <tag>.xml / <tag>.log          right after launch
        <tag>-after.png / <tag>-after.xml          only when -TapText is used

    Exit 1 when the launch crashed, ANR'd, the activity never came to the foreground,
    or -Expect was not found on screen afterwards.
#>
[CmdletBinding()]
param(
    [switch]$Release,
    [string]$Tag = 'probe',
    [string]$Activity,
    [int]$WaitSeconds = 3,
    [string]$Serial,
    [string]$TapText,
    [int]$TapWaitSeconds = 4,
    [string]$Expect,
    [switch]$Fresh,
    [switch]$NoWake
)

$ErrorActionPreference = 'Continue'

$repoRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$outDir = Join-Path $PSScriptRoot 'out'
$adb = if ($env:ADB) { $env:ADB } else { 'C:\Dev_Env\AndroidSdk\platform-tools\adb.exe' }
$adbPrefix = @()
if ($Serial) { $adbPrefix = @('-s', $Serial) }

$appId = if ($Release) { 'top.lilink.app' } else { 'top.lilink.app.debug' }
$component = if ($Activity) { $Activity } else { "$appId/top.lilink.app.MainActivity" }

New-Item -ItemType Directory -Force $outDir | Out-Null

$devices = & $adb @adbPrefix devices | Select-String -Pattern '\sdevice$'
if (-not $devices) {
    Write-Host 'NO DEVICE' -ForegroundColor Red
    exit 2
}

function Get-VisibleText {
    param([string]$Path)
    if (-not (Test-Path $Path)) { return @() }
    $doc = Get-Content $Path -Raw -Encoding UTF8
    [regex]::Matches($doc, "text=['`"]([^'`"]+)['`"]") | ForEach-Object { $_.Groups[1].Value }
}

function Find-NodeCenter {
    param([string]$Path, [string]$Text)
    if (-not (Test-Path $Path)) { return $null }
    $doc = Get-Content $Path -Raw -Encoding UTF8
    $escaped = [regex]::Escape($Text)
    $node = [regex]::Match($doc, "<node[^>]*text=['`"]$escaped['`"][^>]*>")
    if (-not $node.Success) { return $null }
    $bounds = [regex]::Match($node.Value, "bounds=['`"]\[(\d+),(\d+)\]\[(\d+),(\d+)\]['`"]")
    if (-not $bounds.Success) { return $null }
    return @(
        [int](([int]$bounds.Groups[1].Value + [int]$bounds.Groups[3].Value) / 2),
        [int](([int]$bounds.Groups[2].Value + [int]$bounds.Groups[4].Value) / 2)
    )
}

if (-not $NoWake) {
    # A sleeping screen yields an all-black screencap even though the app renders fine.
    & $adb @adbPrefix shell svc power stayon true | Out-Null
    & $adb @adbPrefix shell input keyevent KEYCODE_WAKEUP | Out-Null
    & $adb @adbPrefix shell wm dismiss-keyguard | Out-Null
}

& $adb @adbPrefix logcat -c

if ($Fresh) {
    # Cold start: without this, `am start` may just bring an old task forward with stale state.
    & $adb @adbPrefix shell am force-stop $appId | Out-Null
    Start-Sleep -Milliseconds 400
}

$start = & $adb @adbPrefix shell am start -W -n $component 2>&1
$start | ForEach-Object { Write-Host "  $_" }

Start-Sleep -Seconds $WaitSeconds

$png = Join-Path $outDir "$Tag.png"
$xml = Join-Path $outDir "$Tag.xml"
$log = Join-Path $outDir "$Tag.log"

& $adb @adbPrefix shell screencap -p /sdcard/lilink-probe.png | Out-Null
& $adb @adbPrefix pull /sdcard/lilink-probe.png $png 2>&1 | Out-Null
& $adb @adbPrefix shell uiautomator dump /sdcard/lilink-probe.xml | Out-Null
& $adb @adbPrefix pull /sdcard/lilink-probe.xml $xml 2>&1 | Out-Null

$afterPng = Join-Path $outDir "$Tag-after.png"
$afterXml = Join-Path $outDir "$Tag-after.xml"

if ($TapText) {
    $point = Find-NodeCenter -Path $xml -Text $TapText
    if (-not $point) {
        Write-Host "  tap target not found: $TapText" -ForegroundColor Yellow
    } else {
        Write-Host "  tap '$TapText' at $($point[0]),$($point[1])"
        & $adb @adbPrefix shell input tap $point[0] $point[1] | Out-Null
        Start-Sleep -Seconds $TapWaitSeconds
        & $adb @adbPrefix shell screencap -p /sdcard/lilink-after.png | Out-Null
        & $adb @adbPrefix pull /sdcard/lilink-after.png $afterPng 2>&1 | Out-Null
        & $adb @adbPrefix shell uiautomator dump /sdcard/lilink-after.xml | Out-Null
        & $adb @adbPrefix pull /sdcard/lilink-after.xml $afterXml 2>&1 | Out-Null
    }
}

$logcat = & $adb @adbPrefix logcat -d -v time 2>&1
$crash = & $adb @adbPrefix logcat -d -v time -b crash 2>&1
($logcat + '--- crash buffer ---' + $crash) | Set-Content -Path $log -Encoding utf8

# --- verdict -------------------------------------------------------------
$failures = @()
if ($logcat -match 'FATAL EXCEPTION') { $failures += 'FATAL EXCEPTION in logcat' }
if ($logcat -match 'ANR in ') { $failures += 'ANR in logcat' }
if ("$start" -notmatch 'Status: ok') { $failures += 'am start did not return ok' }

$focus = & $adb @adbPrefix shell "dumpsys window | grep mCurrentFocus" 2>&1
if ("$focus" -notmatch [regex]::Escape($appId)) { $failures += "activity not focused: $focus" }

# --- report --------------------------------------------------------------
if (Test-Path $xml) {
    Write-Host 'visible text:' -ForegroundColor Cyan
    Get-VisibleText -Path $xml | Select-Object -First 25 | ForEach-Object { Write-Host "  $_" }
}

if ($TapText -and (Test-Path $afterXml)) {
    Write-Host 'visible text after tap:' -ForegroundColor Cyan
    Get-VisibleText -Path $afterXml | Select-Object -First 25 | ForEach-Object { Write-Host "  $_" }
}

if ($Expect) {
    $source = if (Test-Path $afterXml) { $afterXml } else { $xml }
    $visible = Get-VisibleText -Path $source
    if (-not ($visible -match [regex]::Escape($Expect))) {
        $failures += "expected text not found on screen: $Expect"
    }
}

$artifacts = @($png, $xml, $log)
if (Test-Path $afterPng) { $artifacts += $afterPng }
if (Test-Path $afterXml) { $artifacts += $afterXml }
Write-Host ('artifacts: ' + ($artifacts -join ' / '))

if ($failures.Count -gt 0) {
    Write-Host 'PROBE FAILED' -ForegroundColor Red
    $failures | ForEach-Object { Write-Host "  - $_" }
    exit 1
}

Write-Host 'PROBE OK' -ForegroundColor Green

