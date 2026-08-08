param(
    [switch]$SkipPackage,
    [switch]$NoDockerAutoStart,
    [switch]$Minimal,
    [switch]$SkipVector,
    [switch]$SkipTunnel,
    [int]$DockerTimeoutSeconds = 240,
    [int]$ServiceTimeoutSeconds = 300
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
if ($PSVersionTable.PSVersion.Major -ge 7) {
    $PSNativeCommandUseErrorActionPreference = $true
}

$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Join-Path $repoRoot "backend"
$frontendRoot = Join-Path $repoRoot "frontend"
$logFile = Join-Path $repoRoot "start.last.log"

trap {
    Write-Host ""
    Write-Host "Startup failed." -ForegroundColor Red
    Write-Host ("Full log: {0}" -f $logFile) -ForegroundColor Yellow
    Write-Host $_.Exception.Message -ForegroundColor Red
    try { Stop-Transcript | Out-Null } catch {}
    exit 1
}

Start-Transcript -Path $logFile -Force | Out-Null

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
        [string]$DefaultValue = ""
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

function Set-ProcessEnvFromMap {
    param([hashtable]$EnvMap)

    foreach ($key in $EnvMap.Keys) {
        [Environment]::SetEnvironmentVariable($key, [string]$EnvMap[$key], "Process")
    }
}

function Get-MaskedValue {
    param([string]$Value)

    if ([string]::IsNullOrWhiteSpace($Value)) {
        return "MISSING"
    }

    if ($Value.Length -le 8) {
        return "SET"
    }

    return "{0}***{1}" -f $Value.Substring(0, 4), $Value.Substring($Value.Length - 4)
}

function Stop-BackendJarProcesses {
    param([string]$BackendRoot)

    $jarName = "Aifix-0.0.1-SNAPSHOT.jar"
    $absoluteJarPath = Join-Path $BackendRoot "target\$jarName"
    $jarNamePattern = [regex]::Escape($jarName)
    $absoluteJarPattern = [regex]::Escape($absoluteJarPath)
    $processes = @(Get-CimInstance Win32_Process | Where-Object {
            ($_.Name -eq "java.exe" -or $_.Name -eq "javaw.exe") -and
            -not [string]::IsNullOrWhiteSpace($_.CommandLine) -and
            ($_.CommandLine -match $jarNamePattern) -and
            ($_.CommandLine -match "(^|\s)-jar(\s|$)" -or $_.CommandLine -match $absoluteJarPattern)
        })

    if ($processes.Count -eq 0) {
        return
    }

    Write-Host "Stopping existing backend jar process(es) before packaging..."
    foreach ($process in $processes) {
        Write-Host ("- PID {0}: {1}" -f $process.ProcessId, $process.CommandLine)
        Stop-Process -Id $process.ProcessId -Force -ErrorAction SilentlyContinue
    }
    Start-Sleep -Seconds 2
}

function Test-DockerReady {
    docker info *> $null
    return $LASTEXITCODE -eq 0
}

function Start-DockerDesktopIfNeeded {
    param([int]$TimeoutSeconds)

    if (Test-DockerReady) {
        Write-Host "Docker engine is ready."
        return
    }

    if ($NoDockerAutoStart) {
        throw "Docker is not running. Start Docker Desktop and run this script again."
    }

    $dockerDesktopPath = Join-Path $env:ProgramFiles "Docker\Docker\Docker Desktop.exe"
    if (Test-Path -LiteralPath $dockerDesktopPath) {
        Write-Host "Starting Docker Desktop..."
        Start-Process -FilePath $dockerDesktopPath -WindowStyle Hidden
    } else {
        Write-Warning "Docker Desktop executable was not found at $dockerDesktopPath"
    }

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-DockerReady) {
            Write-Host "Docker engine is ready."
            return
        }
        Start-Sleep -Seconds 5
    }

    throw "Timed out waiting for Docker. Open Docker Desktop manually and make sure the Linux engine is running."
}

function Test-TcpPort {
    param(
        [int]$Port,
        [int]$TimeoutMs = 1500
    )

    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect("127.0.0.1", $Port, $null, $null)
        if (-not $async.AsyncWaitHandle.WaitOne($TimeoutMs)) {
            return $false
        }
        $client.EndConnect($async)
        return $true
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

function Ensure-ModelTunnel {
    param([hashtable]$EnvMap)

    # 本地后端经 SSH 隧道访问龙芯模型（约定映射：28080->18080 rerank, 18081->18081 embedding）
    $rerankPort = 28080
    $embedPort = 18081
    $tunnelHost = Get-ConfigValue -EnvMap $EnvMap -Name "AIFIX_TUNNEL_HOST" -DefaultValue "***REMOVED***"

    if ((Test-TcpPort -Port $rerankPort) -and (Test-TcpPort -Port $embedPort)) {
        Write-Host "Model SSH tunnel is ready (rerank 28080, embedding 18081)."
        return
    }

    if ($SkipTunnel) {
        Write-Warning "Model SSH tunnel is not reachable and -SkipTunnel is set. Local rerank/embedding will fail."
        return
    }

    Write-Host "Model SSH tunnel is not reachable, checking key-based SSH access to $tunnelHost ..."
    $previousErrorAction = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        & ssh -o BatchMode=yes -o ConnectTimeout=8 $tunnelHost "true" 2>$null
    } finally {
        $ErrorActionPreference = $previousErrorAction
    }
    if ($LASTEXITCODE -ne 0) {
        Write-Warning "Key-based SSH to $tunnelHost failed. Start the tunnel manually (see START_ALL.md) or fix SSH keys."
        return
    }

    Write-Host "Starting model SSH tunnel to $tunnelHost ..."
    $proc = Start-Process ssh `
        -ArgumentList "-N", "-L", "28080:127.0.0.1:18080", "-L", "18081:127.0.0.1:18081", `
            "-o", "ExitOnForwardFailure=yes", $tunnelHost `
        -WindowStyle Hidden -PassThru
    Write-Host ("SSH tunnel process started (PID {0}), waiting for ports..." -f $proc.Id)

    $deadline = (Get-Date).AddSeconds(30)
    while ((Get-Date) -lt $deadline) {
        if ((Test-TcpPort -Port $rerankPort) -and (Test-TcpPort -Port $embedPort)) {
            Write-Host "Model SSH tunnel is ready."
            return
        }
        Start-Sleep -Seconds 2
    }

    Write-Warning "Model SSH tunnel did not become ready in 30s. Check connectivity to $tunnelHost; local rerank/embedding may fail."
}

function Invoke-BackendPackage {
    param([string]$BackendRoot)

    if ($SkipPackage) {
        Write-Host "Skipping backend package step."
        return
    }

    $isWindows = [System.IO.Path]::DirectorySeparatorChar -eq "\"
    $wrapperName = if ($isWindows) { "mvnw.cmd" } else { "mvnw" }
    $wrapperPath = Join-Path $BackendRoot $wrapperName
    $hasJava = $null -ne (Get-Command java -ErrorAction SilentlyContinue)

    if ((Test-Path -LiteralPath $wrapperPath) -and $hasJava) {
        Write-Host "Packaging backend jar with Maven wrapper..."
        Push-Location $BackendRoot
        try {
            if ($isWindows) {
                & $wrapperPath -q -DskipTests package
            } else {
                & sh $wrapperPath -q -DskipTests package
            }
            if ($LASTEXITCODE -ne 0) {
                throw "Backend Maven package failed."
            }
            return
        } finally {
            Pop-Location
        }
    }

    Write-Host "Local Java was not found. Packaging backend jar with Docker Maven builder..."
    $workspaceMount = "{0}:/workspace" -f $BackendRoot
    docker run --rm `
        -v $workspaceMount `
        -v "aifix_maven_cache:/root/.m2" `
        -w /workspace `
        maven:3.9.11-eclipse-temurin-17 `
        mvn -q -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw "Backend Maven package failed."
    }
}

function Start-VectorServices {
    param([string]$BackendRoot, [string]$EnvFile)

    if ($SkipVector) {
        Write-Host "Skipping vector services (etcd/minio/milvus)."
        return
    }

    Write-Host "Starting vector services (etcd/minio/milvus)..."
    Push-Location $BackendRoot
    try {
        docker compose --env-file $EnvFile --profile vector up -d etcd minio milvus
        if ($LASTEXITCODE -ne 0) {
            throw "Docker Compose vector services startup failed."
        }
    } finally {
        Pop-Location
    }
}

function Wait-HttpReady {
    param(
        [string]$Url,
        [int]$TimeoutSeconds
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

function Invoke-MinimalVerification {
    param(
        [string]$BackendBaseUrl,
        [string]$FrontendBaseUrl,
        [hashtable]$EnvMap
    )

    Write-Host ""
    Write-Host "Running minimal system verification..." -ForegroundColor Cyan

    $proxyHealth = Invoke-RestMethod -Uri "$FrontendBaseUrl/api/health" -Method Get -TimeoutSec 15
    if ($proxyHealth.code -ne 200 -or $proxyHealth.data.status -ne "UP") {
        throw "Frontend /api proxy check failed."
    }

    $loginBody = @{
        username = "admin"
        password = "123456"
    } | ConvertTo-Json

    $login = Invoke-RestMethod -Uri "$BackendBaseUrl/api/auth/login" -Method Post -ContentType "application/json; charset=utf-8" -Body $loginBody -TimeoutSec 30
    if ($login.code -ne 200 -or [string]::IsNullOrWhiteSpace($login.data.token)) {
        throw "Login verification failed."
    }

    $headers = @{
        Authorization = "Bearer $($login.data.token)"
    }

    $devices = Invoke-RestMethod -Uri "$BackendBaseUrl/api/devices" -Method Get -Headers $headers -TimeoutSec 30
    if ($devices.code -ne 200 -or $devices.data.Count -lt 1) {
        throw "Devices API verification failed."
    }

    $chatBody = @{
        question = "Please confirm the minimal system is ready."
    } | ConvertTo-Json

    $chat = Invoke-RestMethod -Uri "$BackendBaseUrl/api/chat" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $chatBody -TimeoutSec 120
    if ($chat.code -ne 200 -or [string]::IsNullOrWhiteSpace([string]$chat.data)) {
        throw "Chat verification failed."
    }

    Write-Host "Minimal system verification passed."
}

function Show-ContainerStatus {
    param([string]$BackendRoot)

    Push-Location $BackendRoot
    try {
        docker compose ps
    } finally {
        Pop-Location
    }
}

$envFile = Join-Path $backendRoot ".env"
$envLocalFile = Join-Path $backendRoot ".env.local"
$effectiveEnvFile = if (Test-Path -LiteralPath $envLocalFile) { $envLocalFile } else { $envFile }
$envMap = Get-EnvMap -EnvFile $effectiveEnvFile
Set-ProcessEnvFromMap -EnvMap $envMap

$dashscopeApiKey = Get-ConfigValue -EnvMap $envMap -Name "DASHSCOPE_API_KEY"
$jwtSecret = Get-ConfigValue -EnvMap $envMap -Name "AIFIX_JWT_SECRET"
$backendPort = Get-ConfigValue -EnvMap $envMap -Name "BACKEND_PORT" -DefaultValue "8080"
$frontendPort = Get-ConfigValue -EnvMap $envMap -Name "FRONTEND_PORT" -DefaultValue "5173"
$mysqlPort = Get-ConfigValue -EnvMap $envMap -Name "MYSQL_PORT" -DefaultValue "3306"
$redisPort = Get-ConfigValue -EnvMap $envMap -Name "REDIS_PORT" -DefaultValue "6379"
$mysqlDatabase = Get-ConfigValue -EnvMap $envMap -Name "MYSQL_DATABASE" -DefaultValue "aifix"
$mysqlUser = Get-ConfigValue -EnvMap $envMap -Name "MYSQL_USER" -DefaultValue "aifix"

Write-Host ""
Write-Host "Aifix project startup" -ForegroundColor Cyan
Write-Host ("Repo root: {0}" -f $repoRoot)
Write-Host ("Backend env file: {0}" -f $effectiveEnvFile)
Write-Host ("Mode: {0}" -f $(if ($Minimal) { "minimal" } else { "full" }))
Write-Host ""
Write-Host "Config summary"
Write-Host ("- DASHSCOPE_API_KEY: {0}" -f (Get-MaskedValue -Value $dashscopeApiKey))
Write-Host ("- AIFIX_JWT_SECRET: {0}" -f (Get-MaskedValue -Value $jwtSecret))
Write-Host ("- BACKEND_PORT: {0}" -f $backendPort)
Write-Host ("- FRONTEND_PORT: {0}" -f $frontendPort)
Write-Host ("- MYSQL_PORT: {0}" -f $mysqlPort)
Write-Host ("- REDIS_PORT: {0}" -f $redisPort)
Write-Host ("- MYSQL_DATABASE: {0}" -f $mysqlDatabase)
Write-Host ("- MYSQL_USER: {0}" -f $mysqlUser)
Write-Host ""

if (-not (Test-Path -LiteralPath $backendRoot)) {
    throw "Backend directory was not found: $backendRoot"
}
if (-not (Test-Path -LiteralPath $frontendRoot)) {
    throw "Frontend directory was not found: $frontendRoot"
}
if (-not (Test-Path -LiteralPath $effectiveEnvFile)) {
    throw "Missing backend env file. Create backend/.env.local first."
}
if ([string]::IsNullOrWhiteSpace($dashscopeApiKey)) {
    throw "Missing DASHSCOPE_API_KEY in backend/.env.local or process environment."
}
if ([string]::IsNullOrWhiteSpace($jwtSecret) -or $jwtSecret -eq "please-change-this-jwt-secret") {
    Write-Warning "AIFIX_JWT_SECRET is blank or still using the default placeholder. Local startup can continue, but change it before real deployment."
}

if ($Minimal) {
    $confirmation = Read-Host "Type YES to continue startup"
    if ($confirmation -ne "YES") {
        throw "Startup cancelled by user."
    }
}

Start-DockerDesktopIfNeeded -TimeoutSeconds $DockerTimeoutSeconds
Ensure-ModelTunnel -EnvMap $envMap
Stop-BackendJarProcesses -BackendRoot $backendRoot
Invoke-BackendPackage -BackendRoot $backendRoot
Start-VectorServices -BackendRoot $backendRoot -EnvFile $effectiveEnvFile

Write-Host ""
Write-Host "Starting Docker Compose services: MySQL, Redis, backend, frontend..."
Push-Location $backendRoot
try {
    Write-Host "Recreating backend container so Docker DNS/env changes are applied..."
    docker compose --env-file $effectiveEnvFile rm -sf backend
    if ($LASTEXITCODE -ne 0) {
        throw "Docker Compose backend cleanup failed."
    }

    docker compose --env-file $effectiveEnvFile up -d --build --remove-orphans
    if ($LASTEXITCODE -ne 0) {
        throw "Docker Compose startup failed."
    }
} finally {
    Pop-Location
}

Write-Host ""
Write-Host "Waiting for backend and frontend..."
$backendBaseUrl = "http://localhost:$backendPort"
$frontendBaseUrl = "http://localhost:$frontendPort"
Wait-HttpReady -Url "$backendBaseUrl/api/health" -TimeoutSeconds $ServiceTimeoutSeconds
Wait-HttpReady -Url "$frontendBaseUrl/" -TimeoutSeconds $ServiceTimeoutSeconds

$health = Invoke-RestMethod -Uri "$backendBaseUrl/api/health" -Method Get -TimeoutSec 15
if ($health.code -ne 200 -or $health.data.status -ne "UP") {
    throw "Backend health check failed."
}

if ($Minimal) {
    Invoke-MinimalVerification -BackendBaseUrl $backendBaseUrl -FrontendBaseUrl $frontendBaseUrl -EnvMap $envMap
}

Write-Host ""
Write-Host "Container status" -ForegroundColor Cyan
Show-ContainerStatus -BackendRoot $backendRoot

Write-Host ""
Write-Host "Project is running." -ForegroundColor Green
Write-Host ("Frontend:      {0}" -f $frontendBaseUrl)
Write-Host ("User login:    {0}/user/login" -f $frontendBaseUrl)
Write-Host ("User page:     {0}/user/dashboard" -f $frontendBaseUrl)
Write-Host ("Admin login:   {0}/admin/login" -f $frontendBaseUrl)
Write-Host ("Admin page:    {0}/admin/overview" -f $frontendBaseUrl)
Write-Host ("Backend:       {0}" -f $backendBaseUrl)
Write-Host ("Health check:  {0}/api/health" -f $backendBaseUrl)
Write-Host ("Knife4j docs:  {0}/doc.html" -f $backendBaseUrl)
Write-Host ("Milvus:        http://localhost:9091 (attu), grpc 19530")
Write-Host ("MySQL:         localhost:{0} / database={1} / user={2}" -f $mysqlPort, $mysqlDatabase, $mysqlUser)
Write-Host ("Redis:         localhost:{0}" -f $redisPort)
Write-Host ""
Write-Host "Default demo accounts: admin / 123456, auditor / 123456, worker / 123456"

Stop-Transcript | Out-Null
