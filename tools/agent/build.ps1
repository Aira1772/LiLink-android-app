#requires -Version 5.1
<#
    build.ps1 — compile the app and print only what matters.

    Usage:
        .\tools\agent\build.ps1              # debug
        .\tools\agent\build.ps1 -Release     # release
        .\tools\agent\build.ps1 -Quiet       # exit code only

    Exit code is Gradle's. On failure the first compiler error / FAILURE block is
    echoed, so an agent does not have to parse 200 lines of task output.
#>
[CmdletBinding()]
param(
    [switch]$Release,
    [switch]$Quiet
)

$ErrorActionPreference = 'Continue'

$repoRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$env:JAVA_HOME = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Dev_Env\Jdk21' }
$env:ANDROID_HOME = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { 'C:\Dev_Env\AndroidSdk' }

$task = if ($Release) { ':app:assembleRelease' } else { ':app:assembleDebug' }

Push-Location $repoRoot
try {
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $output = & .\gradlew.bat $task --console=plain 2>&1
    $code = $LASTEXITCODE
    $sw.Stop()

    if ($code -ne 0) {
        Write-Host "BUILD FAILED ($task) in $([int]$sw.Elapsed.TotalSeconds)s" -ForegroundColor Red
        $output | Where-Object { "$_" -match '^\s*(e:|FAILURE:|\* What went wrong|Caused by:)' } |
            Select-Object -First 25 | ForEach-Object { Write-Host "  $_" }
        exit $code
    }

    $flavor = if ($Release) { 'release' } else { 'debug' }
    $apk = Get-ChildItem "$repoRoot\app\build\outputs\apk\$flavor" -Recurse -Filter *.apk -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1

    if (-not $Quiet) {
        if ($apk) {
            $kb = [math]::Round($apk.Length / 1KB)
            Write-Host "BUILD OK  $task  $([int]$sw.Elapsed.TotalSeconds)s  $kb KB" -ForegroundColor Green
            Write-Host "          $($apk.FullName)"
        } else {
            Write-Host "BUILD OK  $task  $([int]$sw.Elapsed.TotalSeconds)s (no APK found)" -ForegroundColor Yellow
        }
    }
}
finally {
    Pop-Location
}
