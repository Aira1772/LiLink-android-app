#requires -Version 5.1
<#
    root.ps1 — device-state helpers that need Magisk root (or plain adb settings).

    Usage:
        .\tools\agent\root.ps1 -Action stayon          # keep the screen awake while on USB
        .\tools\agent\root.ps1 -Action time -At '2026-11-10 20:59:30'   # jump the clock (reveal countdown)
        .\tools\agent\root.ps1 -Action reset-time      # back to network time
        .\tools\agent\root.ps1 -Action offline         # disable data + wifi
        .\tools\agent\root.ps1 -Action online
        .\tools\agent\root.ps1 -Action clear           # pm clear the app (debug + release)
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('stayon', 'time', 'reset-time', 'offline', 'online', 'clear')]
    [string]$Action,

    [string]$At
)

$ErrorActionPreference = 'Continue'
$adb = if ($env:ADB) { $env:ADB } else { 'C:\Dev_Env\AndroidSdk\platform-tools\adb.exe' }

function Invoke-Root([string]$command) {
    & $adb shell "su -c '$command'"
}

switch ($Action) {
    'stayon' {
        & $adb shell svc power stayon true
        & $adb shell settings put system screen_off_timeout 1800000
        Write-Host 'screen stays on while charging'
    }
    'time' {
        if (-not $At) { throw '-At is required, e.g. -At "2026-11-10 20:59:30"' }
        # Magisk root is required: the shell user cannot set the clock.
        Invoke-Root "settings put global auto_time 0"
        Invoke-Root "date '$At'"
        Invoke-Root "date"
    }
    'reset-time' {
        Invoke-Root 'settings put global auto_time 1'
        Write-Host 'clock back to network time'
    }
    'offline' {
        Invoke-Root 'svc wifi disable'
        Invoke-Root 'svc data disable'
        Write-Host 'network off'
    }
    'online' {
        Invoke-Root 'svc wifi enable'
        Invoke-Root 'svc data enable'
        Write-Host 'network on'
    }
    'clear' {
        & $adb shell pm clear top.lilink.app.debug
        & $adb shell pm clear top.lilink.app
        Write-Host 'app data cleared'
    }
}
