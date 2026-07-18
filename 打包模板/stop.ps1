Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root
docker compose down
if ($LASTEXITCODE -ne 0) { throw "Docker Compose stop failed." }
Write-Host "AIFix services stopped. Data volumes were preserved."
