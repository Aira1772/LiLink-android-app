#requires -Version 5.1
<#
    deploy.ps1 — install the newest built APK on the connected device.

    Usage:
        .\tools\agent\deploy.ps1                              # debug build, adb install -r
        .\tools\agent\deploy.ps1 -Release                     # release APK
        .\tools\agent\deploy.ps1 -Root                        # su -c pm install (skips the "unknown sources" sheet)
        .\tools\agent\deploy.ps1 -Serial 0123456789ABCDEF     # pick a device when several are attached

    Exits 2 when the device is missing, 3 when there is no APK, non-zero when the install fails.
#>
[CmdletBinding()]
param(
    [switch]$Release,
    [switch]$Root,
    [string]$Serial
)

$ErrorActionPreference = 'Continue'

$repoRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$adb = if ($env:ADB) { $env:ADB } else { 'C:\Dev_Env\AndroidSdk\platform-tools\adb.exe' }
$adbPrefix = @()
if ($Serial) { $adbPrefix = @('-s', $Serial) }

$devices = & $adb @adbPrefix devices | Select-String -Pattern '\sdevice$'
if (-not $devices) {
    Write-Host 'NO DEVICE — plug the phone in, unlock it, and accept the USB debugging prompt.' -ForegroundColor Red
    exit 2
}

$flavor = if ($Release) { 'release' } else { 'debug' }
$apk = Get-ChildItem "$repoRoot\app\build\outputs\apk\$flavor" -Recurse -Filter *.apk -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1

if (-not $apk) {
    Write-Host "NO APK — run .\tools\agent\build.ps1$(if ($Release) { ' -Release' }) first." -ForegroundColor Red
    exit 3
}

Write-Host "installing $($apk.Name) ($([math]::Round($apk.Length / 1KB)) KB)"

if ($Root) {
    # Push then install as root: avoids the per-app "install unknown apps" sheet.
    $remote = '/data/local/tmp/lilink-install.apk'
    & $adb @adbPrefix push $apk.FullName $remote | Out-Null
    $out = & $adb @adbPrefix shell "su -c 'pm install -r $remote'" 2>&1
    $code = $LASTEXITCODE
} else {
    $out = & $adb @adbPrefix install -r $apk.FullName 2>&1
    $code = $LASTEXITCODE
}

$out | ForEach-Object { Write-Host "  $_" }

if ($code -ne 0 -or ($out -join ' ') -notmatch 'Success') {
    Write-Host 'INSTALL FAILED' -ForegroundColor Red
    exit $code
}

Write-Host 'INSTALL OK' -ForegroundColor Green
