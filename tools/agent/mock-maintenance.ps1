# Maintenance / rate-limit mock for P1 device checks.
#
# Answers like the real API during a release window
# (`LiLink-main/apps/api/src/common/http/release-maintenance.ts`), so the maintenance page, its
# `/health` polling and the login rate limit can be exercised without touching production.
#
#   pwsh -File tools/agent/mock-maintenance.ps1 -Port 8099
#   adb -s <serial> reverse tcp:8099 tcp:8099
#   .\gradlew.bat :app:assembleDebug "-Plilink.apiBaseUrl=http://127.0.0.1:8099/v1"
#
# Scripted answers (counters reset on every start):
#   GET  /v1/auth/me      -> 401 (no session)
#   POST /v1/auth/login   -> 503 + Retry-After: 4 on the first attempt, then 429 + Retry-After: 6
#   GET  /v1/health       -> 503, 503, then 200 (maintenance lifts on the third probe)
#   anything else         -> 503 + Retry-After: 4
param(
    [int]$Port = 8099,
    [string]$Log = "$PSScriptRoot\out\mock-maintenance.log"
)

$ErrorActionPreference = 'Stop'
$utf8 = [System.Text.Encoding]::UTF8

$logDir = Split-Path -Parent $Log
if ($logDir -and -not (Test-Path $logDir)) { New-Item -ItemType Directory -Path $logDir -Force | Out-Null }

$maintenanceBody = '{"statusCode":503,"message":"系统正在升级，请稍后重试。你的账号和历史记录会保留。"}'
$throttleBody = '{"statusCode":429,"message":"登录尝试次数过多，请稍后再试。"}'
$unauthorizedBody = '{"statusCode":401,"message":"登录状态已失效，请重新登录。"}'

$loginAttempts = 0
$probes = 0

function Write-Log {
    param([string]$Message)
    $line = "[$(Get-Date -Format 'HH:mm:ss')] $Message"
    Add-Content -Path $Log -Value $line -Encoding utf8
    Write-Host $line
}

function Write-Response {
    param($Stream, [int]$Code, [string]$Reason, [string]$Body, [hashtable]$Headers)
    $bytes = $utf8.GetBytes($Body)
    $head = "HTTP/1.1 $Code $Reason`r`nContent-Type: application/json; charset=utf-8`r`nContent-Length: $($bytes.Length)`r`nConnection: close`r`n"
    foreach ($key in $Headers.Keys) { $head += "$key`: $($Headers[$key])`r`n" }
    $headBytes = [System.Text.Encoding]::ASCII.GetBytes($head + "`r`n")
    $Stream.Write($headBytes, 0, $headBytes.Length)
    $Stream.Write($bytes, 0, $bytes.Length)
    $Stream.Flush()
}

$listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $Port)
$listener.Start()
Write-Log "mock listening on 127.0.0.1:$Port"

while ($true) {
    $client = $listener.AcceptTcpClient()
    try {
        $stream = $client.GetStream()
        $reader = [System.IO.StreamReader]::new($stream, [System.Text.Encoding]::ASCII, $false, 1024, $true)
        $requestLine = $reader.ReadLine()
        if ([string]::IsNullOrWhiteSpace($requestLine)) { continue }
        while ($true) {
            $line = $reader.ReadLine()
            if ($null -eq $line -or $line -eq '') { break }
        }
        $parts = $requestLine.Split(' ')
        $method = $parts[0]
        $path = $parts[1]
        $headers = @{}

        switch -Regex ("$method $path") {
            '^GET /v1/health$' {
                $probes++
                if ($probes -lt 3) {
                    $headers['Retry-After'] = '4'
                    Write-Response $stream 503 'Service Unavailable' $maintenanceBody $headers
                    Write-Log "$method $path -> 503 (probe $probes, still down)"
                } else {
                    Write-Response $stream 200 'OK' '{"status":"ok"}' $headers
                    Write-Log "$method $path -> 200 (probe $probes, recovered)"
                }
            }
            '^GET /v1/auth/me$' {
                Write-Response $stream 401 'Unauthorized' $unauthorizedBody $headers
                Write-Log "$method $path -> 401"
            }
            '^POST /v1/auth/login$' {
                $loginAttempts++
                if ($loginAttempts -eq 1) {
                    $headers['Retry-After'] = '4'
                    Write-Response $stream 503 'Service Unavailable' $maintenanceBody $headers
                    Write-Log "$method $path -> 503 Retry-After: 4 (attempt $loginAttempts)"
                } else {
                    $headers['Retry-After'] = '6'
                    Write-Response $stream 429 'Too Many Requests' $throttleBody $headers
                    Write-Log "$method $path -> 429 Retry-After: 6 (attempt $loginAttempts)"
                }
            }
            default {
                $headers['Retry-After'] = '4'
                Write-Response $stream 503 'Service Unavailable' $maintenanceBody $headers
                Write-Log "$method $path -> 503 (unscripted)"
            }
        }
    } catch {
        Write-Log "handler error: $($_.Exception.Message)"
    } finally {
        $client.Close()
    }
}
