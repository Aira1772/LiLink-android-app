#requires -Version 5.1
<#
.SYNOPSIS
    Runs a scripted UI flow against a real device and asserts on what is actually on screen.

.DESCRIPTION
    Every step is a string: "<verb>:<argument>".

      launch              force-stop, collapse the shade, cold start, wait
      tap:<id>            tap the node whose resource-id ends with <id> (Compose testTag)
      tapText:<text>      tap the node with that exact visible text
      type:<text>         type ASCII text into the focused field (spaces become %s)
      key:<KEYCODE>       send a key event, e.g. key:BACK
      wait:<seconds>      sleep
      expect:<text>       dump the screen and require that exact text
      shot:<name>         save a screenshot to out/<name>.png

    Exits 1 on the first failed assertion and prints what was on screen instead, so a CI log
    alone is enough to see the failure.

.EXAMPLE
    .\flow.ps1 -Serial HQ625X4B01 -Tag login-bad-password -Steps @(
        'launch',
        'tap:login-email',
        'type:probe.test@lilink.invalid',
        'tap:login-password',
        'type:wrongpass1',
        'key:BACK',
        'tap:login-submit',
        'expect:邮箱或密码不正确。'
    )
#>
param(
    [Parameter(Mandatory = $true)][string]$Serial,
    [string]$Tag = 'flow',
    [string[]]$Steps = @(),
    [int]$WaitSeconds = 2,
    [int]$ExpectTimeoutSeconds = 10,
    [switch]$Release
)

$ErrorActionPreference = 'Continue'

$outDir = Join-Path $PSScriptRoot 'out'
$adb = if ($env:ADB) { $env:ADB } else { 'C:\Dev_Env\AndroidSdk\platform-tools\adb.exe' }
$appId = if ($Release) { 'top.lilink.app' } else { 'top.lilink.app.debug' }
$component = "$appId/top.lilink.app.MainActivity"

New-Item -ItemType Directory -Force $outDir | Out-Null
. (Join-Path $PSScriptRoot 'lib\ui.ps1')

function Invoke-Adb {
    param([string[]]$Arguments)
    return & $adb -s $Serial @Arguments 2>&1
}

function Save-Screen {
    param([string]$Name, [switch]$Xml)
    $remote = if ($Xml) { '/sdcard/lilink-flow.xml' } else { '/sdcard/lilink-flow.png' }
    $local = Join-Path $outDir "$Name.$(if ($Xml) { 'xml' } else { 'png' })"
    if ($Xml) {
        Invoke-Adb @('shell', 'uiautomator', 'dump', $remote) | Out-Null
    } else {
        Invoke-Adb @('shell', 'screencap', '-p', $remote) | Out-Null
    }
    Invoke-Adb @('pull', $remote, $local) | Out-Null
    return $local
}

$devices = Invoke-Adb @('devices')
if (-not ($devices | Select-String -Pattern '\sdevice$')) {
    Write-Host "NO DEVICE ($Serial)" -ForegroundColor Red
    exit 2
}

$stepIndex = 0
foreach ($step in $Steps) {
    $stepIndex++
    $colon = $step.IndexOf(':')
    $verb = if ($colon -gt 0) { $step.Substring(0, $colon) } else { $step }
    $arg = if ($colon -gt 0) { $step.Substring($colon + 1) } else { '' }
    Write-Host "[$stepIndex/$($Steps.Count)] $step"

    switch ($verb) {
        'launch' {
            Invoke-Adb @('shell', 'svc', 'power', 'stayon', 'true') | Out-Null
            Invoke-Adb @('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP') | Out-Null
            Invoke-Adb @('shell', 'wm', 'dismiss-keyguard') | Out-Null
            Invoke-Adb @('shell', 'cmd', 'statusbar', 'collapse') | Out-Null
            Invoke-Adb @('shell', 'am', 'force-stop', $appId) | Out-Null
            Start-Sleep -Milliseconds 400
            $start = Invoke-Adb @('shell', 'am', 'start', '-W', '-n', $component)
            ($start | Where-Object { $_ -match 'TotalTime|Error' }) | ForEach-Object { Write-Host "  $_" }
            Start-Sleep -Seconds $WaitSeconds
        }
        'clear' {
            # Wipes the app sandbox: encrypted cookie store, cache, and any saved state.
            Invoke-Adb @('shell', 'pm', 'clear', $appId) | Out-Null
            Write-Host "  cleared $appId"
            Start-Sleep -Milliseconds 500
        }
        'tap' {
            $xml = Save-Screen "$Tag-$stepIndex" -Xml
            $point = Find-NodeCenterById -Path $xml -Id $arg
            if (-not $point) {
                Write-Host "  FAILED: no node with resource-id ending in '$arg'" -ForegroundColor Red
                (Get-VisibleText -Path $xml) | ForEach-Object { Write-Host "  | $_" }
                exit 1
            }
            Invoke-Adb @('shell', 'input', 'tap', $point[0], $point[1]) | Out-Null
            Write-Host "  tap $arg at $($point[0]),$($point[1])"
            Start-Sleep -Seconds 1
        }
        'tapText' {
            $xml = Save-Screen "$Tag-$stepIndex" -Xml
            $point = Find-NodeCenter -Path $xml -Text $arg
            if (-not $point) {
                Write-Host "  FAILED: no node with text '$arg'" -ForegroundColor Red
                (Get-VisibleText -Path $xml) | ForEach-Object { Write-Host "  | $_" }
                exit 1
            }
            Invoke-Adb @('shell', 'input', 'tap', $point[0], $point[1]) | Out-Null
            Write-Host "  tapText $arg at $($point[0]),$($point[1])"
            Start-Sleep -Seconds 1
        }
        'type' {
            $encoded = $arg -replace ' ', '%s'
            Invoke-Adb @('shell', 'input', 'text', $encoded) | Out-Null
            Write-Host "  typed $($arg.Length) chars"
            Start-Sleep -Milliseconds 500
        }
        'key' {
            Invoke-Adb @('shell', 'input', 'keyevent', $arg) | Out-Null
            Write-Host "  key $arg"
            Start-Sleep -Milliseconds 500
        }
        'wait' {
            Start-Sleep -Seconds ([int]$arg)
        }
        'expect' {
            # Poll instead of asserting once: the previous step may still be waiting on the network.
            $deadline = (Get-Date).AddSeconds($ExpectTimeoutSeconds)
            $texts = @()
            do {
                $xml = Save-Screen "$Tag-$stepIndex-after" -Xml
                $texts = Get-VisibleText -Path $xml
                if ($texts -contains $arg) { break }
                Start-Sleep -Milliseconds 700
            } while ((Get-Date) -lt $deadline)

            if ($texts -contains $arg) {
                Write-Host "  ok: '$arg'" -ForegroundColor Green
            } else {
                Write-Host "  FAILED: expected '$arg'" -ForegroundColor Red
                $texts | ForEach-Object { Write-Host "  | $_" }
                Save-Screen "$Tag-$stepIndex-fail" | Out-Null
                exit 1
            }
        }
        'shot' {
            $png = Save-Screen $arg
            Write-Host "  saved $png"
        }
        default {
            Write-Host "  FAILED: unknown step '$step'" -ForegroundColor Red
            exit 1
        }
    }
}

$final = Save-Screen "$Tag-final"
$finalXml = Save-Screen "$Tag-final" -Xml
Write-Host "FLOW OK ($($Steps.Count) steps)" -ForegroundColor Green
Write-Host "  final screenshot: $final"
Write-Host "  final hierarchy:  $finalXml"
