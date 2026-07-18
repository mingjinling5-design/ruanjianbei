param(
    [switch]$Force
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Get-EnvMap {
    param([string]$EnvFile)
    $values = @{}
    if (-not (Test-Path -LiteralPath $EnvFile)) { return $values }
    foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
        if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith("#")) { continue }
        $pair = $line.Split("=", 2)
        if ($pair.Count -eq 2) { $values[$pair[0].Trim()] = $pair[1].Trim() }
    }
    return $values
}

function Stop-LocalProjectProcesses {
    param([string]$RepoRoot)
    $escapedRoot = [regex]::Escape($RepoRoot)
    $processes = @(Get-CimInstance Win32_Process | Where-Object {
        -not [string]::IsNullOrWhiteSpace($_.CommandLine) -and
        $_.CommandLine -match $escapedRoot -and
        ($_.Name -in @("java.exe", "javaw.exe", "node.exe", "npm.exe", "npm.cmd"))
    })
    foreach ($process in $processes) {
        Write-Host ("Stopping local process PID {0}: {1}" -f $process.ProcessId, $process.Name)
        Stop-Process -Id $process.ProcessId -Force -ErrorAction SilentlyContinue
    }
}

$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Join-Path $repoRoot "backend"
$envFile = Join-Path $backendRoot ".env"
$envLocalFile = Join-Path $backendRoot ".env.local"
$effectiveEnvFile = if (Test-Path -LiteralPath $envLocalFile) { $envLocalFile } else { $envFile }
$envMap = Get-EnvMap -EnvFile $effectiveEnvFile
$useLocalMilvus = -not $envMap.ContainsKey("MILVUS_URI") -or [string]::IsNullOrWhiteSpace($envMap["MILVUS_URI"])

Write-Host "=== Stop project services ===" -ForegroundColor Cyan
Write-Host ("Repo root: {0}" -f $repoRoot)
Write-Host "This stops project containers and local fallback processes. Data volumes are preserved." -ForegroundColor Yellow

if (-not $Force) {
    $confirmation = Read-Host "Type YES to continue"
    if ($confirmation -ne "YES") {
        Write-Host "Stop cancelled." -ForegroundColor Yellow
        exit 0
    }
}

if (Test-Path -LiteralPath $backendRoot) {
    Push-Location $backendRoot
    try {
        if (Get-Command docker -ErrorAction SilentlyContinue) {
            $profileArgs = if ($useLocalMilvus) { @("--profile", "vector") } else { @() }
            docker compose @profileArgs --env-file $effectiveEnvFile down
            if ($LASTEXITCODE -ne 0) { throw "Docker Compose stop failed with exit code $LASTEXITCODE" }
        } else {
            Write-Warning "Docker command was not found. Only local processes will be stopped."
        }
    } finally {
        Pop-Location
    }
}

Stop-LocalProjectProcesses -RepoRoot $repoRoot
Write-Host "All project services are stopped. Data volumes were preserved." -ForegroundColor Green
