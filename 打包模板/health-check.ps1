Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

$port = "8080"
if (Test-Path -LiteralPath ".env") {
    $line = Get-Content .env | Where-Object { $_ -match "^BACKEND_PORT=" } | Select-Object -First 1
    if ($line) { $port = $line.Split("=", 2)[1].Trim() }
}
$url = "http://127.0.0.1:$port/api/health"
try {
    $result = Invoke-RestMethod -Uri $url -TimeoutSec 10
    $result | ConvertTo-Json -Depth 8
    if ($result.code -ne 200) { throw "Backend returned a non-200 business code." }
    Write-Host "Health check passed."
} catch {
    docker compose ps
    throw "Health check failed: $($_.Exception.Message)"
}
