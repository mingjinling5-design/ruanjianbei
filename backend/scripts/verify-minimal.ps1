Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Get-EnvMap {
    param([string]$EnvFile)

    $values = @{}
    if (-not (Test-Path -LiteralPath $EnvFile)) {
        return $values
    }

    foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
        if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith("#")) {
            continue
        }

        $pair = $line.Split("=", 2)
        if ($pair.Count -eq 2) {
            $values[$pair[0].Trim()] = $pair[1].Trim()
        }
    }

    return $values
}

function Get-ConfigValue {
    param(
        [hashtable]$EnvMap,
        [string]$Name,
        [string]$DefaultValue
    )

    $processValue = [Environment]::GetEnvironmentVariable($Name)
    if (-not [string]::IsNullOrWhiteSpace($processValue)) {
        return $processValue
    }

    if ($EnvMap.ContainsKey($Name) -and -not [string]::IsNullOrWhiteSpace($EnvMap[$Name])) {
        return $EnvMap[$Name]
    }

    return $DefaultValue
}

function Wait-HttpReady {
    param(
        [string]$Url,
        [int]$TimeoutSeconds = 180
    )

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        try {
            Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 10 | Out-Null
            return
        } catch {
            Start-Sleep -Seconds 3
        }
    }

    throw "Timed out waiting for service: $Url"
}

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Split-Path -Parent $scriptDir
$envFile = Join-Path $backendRoot ".env"
$envLocalFile = Join-Path $backendRoot ".env.local"
$effectiveEnvFile = if (Test-Path -LiteralPath $envLocalFile) { $envLocalFile } else { $envFile }
$envMap = Get-EnvMap -EnvFile $effectiveEnvFile

$backendPort = Get-ConfigValue -EnvMap $envMap -Name "BACKEND_PORT" -DefaultValue "8080"
$frontendPort = Get-ConfigValue -EnvMap $envMap -Name "FRONTEND_PORT" -DefaultValue "5173"

$backendBaseUrl = "http://localhost:$backendPort"
$frontendBaseUrl = "http://localhost:$frontendPort"

Write-Host "Waiting for backend health: $backendBaseUrl/api/health"
Wait-HttpReady -Url "$backendBaseUrl/api/health"

Write-Host "Waiting for frontend index: $frontendBaseUrl/"
Wait-HttpReady -Url "$frontendBaseUrl/"

$health = Invoke-RestMethod -Uri "$backendBaseUrl/api/health" -Method Get -TimeoutSec 15
if ($health.code -ne 200 -or $health.data.status -ne "UP") {
    throw "Backend health check failed."
}

$proxyHealth = Invoke-RestMethod -Uri "$frontendBaseUrl/api/health" -Method Get -TimeoutSec 15
if ($proxyHealth.code -ne 200 -or $proxyHealth.data.status -ne "UP") {
    throw "Frontend /api proxy check failed."
}

$loginBody = @{
    username = "admin"
    password = "123456"
} | ConvertTo-Json

$login = Invoke-RestMethod -Uri "$backendBaseUrl/api/auth/login" -Method Post -ContentType "application/json; charset=utf-8" -Body $loginBody -TimeoutSec 30
if ($login.code -ne 200 -or [string]::IsNullOrWhiteSpace($login.data.token)) {
    throw "Login verification failed."
}

$headers = @{
    Authorization = "Bearer $($login.data.token)"
}

$devices = Invoke-RestMethod -Uri "$backendBaseUrl/api/devices" -Method Get -Headers $headers -TimeoutSec 30
if ($devices.code -ne 200 -or $devices.data.Count -lt 1) {
    throw "Devices API verification failed."
}

$chatBody = @{
    question = "Please confirm the minimal system is ready."
} | ConvertTo-Json

$chat = Invoke-RestMethod -Uri "$backendBaseUrl/api/chat" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $chatBody -TimeoutSec 120
if ($chat.code -ne 200 -or [string]::IsNullOrWhiteSpace([string]$chat.data)) {
    throw "Qwen chat verification failed."
}

$indexPage = Invoke-WebRequest -Uri "$frontendBaseUrl/" -UseBasicParsing -TimeoutSec 15
if ($indexPage.StatusCode -ne 200) {
    throw "Frontend index request failed."
}

Write-Host ""
Write-Host "Minimal system verification passed."
Write-Host "Frontend: $frontendBaseUrl"
Write-Host "Backend: $backendBaseUrl"
Write-Host "Demo account: admin 123456"
