Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

if (-not (Test-Path -LiteralPath ".env")) {
    throw "Missing .env. Copy .env.example to .env and replace every CHANGE_ME value."
}

$required = @("MYSQL_ROOT_PASSWORD", "MYSQL_PASSWORD", "AIFIX_JWT_SECRET", "AIFIX_CORS_ALLOWED_ORIGINS", "DASHSCOPE_API_KEY")
$values = @{}
foreach ($line in Get-Content -LiteralPath ".env" -Encoding UTF8) {
    if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith("#")) { continue }
    $pair = $line.Split("=", 2)
    if ($pair.Count -eq 2) { $values[$pair[0].Trim()] = $pair[1].Trim() }
}

foreach ($name in $required) {
    if (-not $values.ContainsKey($name) -or [string]::IsNullOrWhiteSpace($values[$name]) -or $values[$name].StartsWith("CHANGE_ME")) {
        throw "$name must be set to a real value in .env."
    }
}
if ($values["AIFIX_JWT_SECRET"].Length -lt 32) {
    throw "AIFIX_JWT_SECRET must contain at least 32 characters."
}

docker info *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker is not ready." }

docker compose config --quiet
if ($LASTEXITCODE -ne 0) { throw "docker-compose.yml or .env is invalid." }

docker compose up -d
if ($LASTEXITCODE -ne 0) { throw "Docker Compose startup failed." }

$backendPort = if ($values.ContainsKey("BACKEND_PORT")) { $values["BACKEND_PORT"] } else { "8080" }
$frontendPort = if ($values.ContainsKey("FRONTEND_PORT")) { $values["FRONTEND_PORT"] } else { "5173" }
$healthUrl = "http://127.0.0.1:$backendPort/api/health"

Write-Host "Waiting for backend health..."
for ($attempt = 1; $attempt -le 60; $attempt++) {
    try {
        $response = Invoke-RestMethod -Uri $healthUrl -TimeoutSec 5
        if ($response.code -eq 200) {
            Write-Host "AIFix is ready."
            Write-Host "User:  http://localhost:$frontendPort/user/login"
            Write-Host "Admin: http://localhost:$frontendPort/admin/login"
            Write-Host "Health: $healthUrl"
            exit 0
        }
    } catch {
    }
    Start-Sleep -Seconds 3
}

docker compose ps
docker compose logs --tail 80 backend
throw "Backend did not become healthy within 180 seconds."
