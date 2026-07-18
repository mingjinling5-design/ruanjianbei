param(
    [switch]$SkipPackage,
    [switch]$NoDockerAutoStart,
    [int]$DockerTimeoutSeconds = 240,
    [int]$ServiceTimeoutSeconds = 240
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
if ($PSVersionTable.PSVersion.Major -ge 7) {
    $PSNativeCommandUseErrorActionPreference = $true
}

$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Join-Path $repoRoot "backend"
$frontendRoot = Join-Path $repoRoot "frontend"
$logFile = Join-Path $repoRoot "start-all.last.log"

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
    return "SET"
}

function Test-WeakJwtSecret {
    param([string]$Value)

    if ([string]::IsNullOrWhiteSpace($Value)) {
        return $true
    }

    return $Value.Trim().ToLowerInvariant() -in @(
        "please-change-this-secret-before-production",
        "please-change-this-jwt-secret",
        "change-this-secret",
        "test-secret",
        "test-secret-for-context-load-only"
    )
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
    $previousErrorActionPreference = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        docker info *> $null
        return $LASTEXITCODE -eq 0
    } finally {
        $ErrorActionPreference = $previousErrorActionPreference
    }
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
                & $wrapperPath -q -DskipTests clean package
            } else {
                & sh $wrapperPath -q -DskipTests clean package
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
        mvn -q -DskipTests clean package
    if ($LASTEXITCODE -ne 0) {
        throw "Backend Maven package failed."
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

function Wait-ApplicationHealthUp {
    param(
        [string]$Url,
        [int]$TimeoutSeconds
    )

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    $lastStatus = "UNAVAILABLE"
    while ((Get-Date) -lt $deadline) {
        try {
            $health = Invoke-RestMethod -Uri $Url -Method Get -TimeoutSec 15
            $lastStatus = [string]$health.data.status
            if ($health.code -eq 200 -and $lastStatus -eq "UP") {
                return
            }
        } catch {
            $lastStatus = $_.Exception.Message
        }
        Start-Sleep -Seconds 3
    }

    throw "Timed out waiting for application dependencies: $Url (last status: $lastStatus)"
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

function Test-HttpAvailable {
    param([string]$Url)

    try {
        Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5 | Out-Null
        return $true
    } catch {
        return $false
    }
}

function Invoke-FullDockerComposeStartup {
    param(
        [string]$BackendRoot,
        [string]$EffectiveEnvFile,
        [bool]$UseLocalMilvus
    )

    Push-Location $BackendRoot
    try {
        $profileArgs = if ($UseLocalMilvus) { @("--profile", "vector") } else { @() }
        if ($UseLocalMilvus) {
            Write-Host "Local Milvus mode enabled; starting etcd, MinIO, and Milvus."
        }
        Write-Host "Recreating backend container so Docker DNS/env changes are applied..."
        $previousErrorActionPreference = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        try {
            $cleanupOutput = docker compose @profileArgs --env-file $EffectiveEnvFile rm -sf backend mysql-setup 2>&1
            $cleanupExitCode = $LASTEXITCODE
        } finally {
            $ErrorActionPreference = $previousErrorActionPreference
        }
        if ($cleanupOutput) {
            $cleanupOutput | ForEach-Object { Write-Host $_ }
        }
        $cleanupText = ($cleanupOutput | Out-String).Trim()
        if ($cleanupExitCode -ne 0 -and $cleanupText -notmatch "No stopped containers") {
            throw "Backend container cleanup failed."
        }
        Write-Host "Backend container cleanup finished."

        $previousErrorActionPreference = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        try {
            $composeOutput = docker compose @profileArgs --env-file $EffectiveEnvFile up -d --build --remove-orphans --pull never 2>&1
            $composeExitCode = $LASTEXITCODE
        } finally {
            $ErrorActionPreference = $previousErrorActionPreference
        }
        if ($composeOutput) {
            $composeOutput | ForEach-Object { Write-Host $_ }
        }
        if ($composeExitCode -ne 0) {
            throw "Docker Compose startup failed."
        }
        return $true
    } catch {
        Write-Warning ("Docker Compose full startup failed: {0}" -f $_.Exception.Message)
        Write-Warning "This is usually caused by Docker Hub access failure while pulling mysql/redis/node/nginx/java images."
        return $false
    } finally {
        Pop-Location
    }
}

function Get-ContainerPublishedPort {
    param(
        [string]$ContainerName,
        [int]$ContainerPort,
        [string]$DefaultPort
    )

    $published = docker port $ContainerName "$ContainerPort/tcp" 2>$null | Select-Object -First 1
    if ([string]::IsNullOrWhiteSpace($published)) {
        return $DefaultPort
    }

    $portText = ($published -split ":")[-1].Trim()
    if ($portText -match "^\d+$") {
        return $portText
    }

    return $DefaultPort
}

function Start-DockerDataServicesOffline {
    param(
        [string]$BackendRoot,
        [string]$EffectiveEnvFile
    )

    Push-Location $BackendRoot
    try {
        Write-Host "Starting cached Docker data services only: MySQL, Redis..."
        $existingDataContainers = docker ps -a --format "{{.Names}}" 2>$null
        if ($existingDataContainers -contains "aifix-mysql" -and $existingDataContainers -contains "aifix-redis") {
            docker start aifix-mysql aifix-redis | ForEach-Object { Write-Host $_ }
            if ($LASTEXITCODE -ne 0) {
                throw "Existing MySQL/Redis containers could not be started."
            }
            Write-Host "Reused existing containers: aifix-mysql, aifix-redis."
            return
        }

        $dataOutput = docker compose --env-file $EffectiveEnvFile up -d --no-build --pull never mysql redis mysql-setup 2>&1
        $dataExitCode = $LASTEXITCODE
        if ($dataOutput) {
            $dataOutput | ForEach-Object { Write-Host $_ }
        }
        if ($dataExitCode -ne 0) {
            throw "Cached MySQL/Redis startup failed. Docker needs cached mysql:8.4 and redis:7.4 images, or existing aifix-mysql/aifix-redis containers."
        }
    } finally {
        Pop-Location
    }
}

function Start-LocalBackend {
    param(
        [string]$BackendRoot,
        [string]$BackendPort,
        [string]$MysqlPort,
        [string]$MysqlDatabase,
        [string]$MysqlUser,
        [string]$MysqlPassword,
        [string]$RedisPort
    )

    $jarPath = Join-Path $BackendRoot "target\Aifix-0.0.1-SNAPSHOT.jar"
    if (-not (Test-Path -LiteralPath $jarPath)) {
        throw "Backend jar was not found: $jarPath"
    }
    if ($null -eq (Get-Command java -ErrorAction SilentlyContinue)) {
        throw "Local Java was not found. Install Java 17+ or fix Docker Hub access so the backend container can start."
    }

    Stop-BackendJarProcesses -BackendRoot $BackendRoot

    $uploadDir = Join-Path $BackendRoot "storage\uploads"
    New-Item -ItemType Directory -Force -Path $uploadDir | Out-Null

    [Environment]::SetEnvironmentVariable("SERVER_PORT", $BackendPort, "Process")
    [Environment]::SetEnvironmentVariable("MYSQL_URL", "jdbc:mysql://localhost:${MysqlPort}/${MysqlDatabase}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false", "Process")
    [Environment]::SetEnvironmentVariable("MYSQL_USERNAME", $MysqlUser, "Process")
    [Environment]::SetEnvironmentVariable("MYSQL_PASSWORD", $MysqlPassword, "Process")
    [Environment]::SetEnvironmentVariable("REDIS_HOST", "localhost", "Process")
    [Environment]::SetEnvironmentVariable("REDIS_PORT", $RedisPort, "Process")
    [Environment]::SetEnvironmentVariable("AIFIX_UPLOAD_DIR", $uploadDir, "Process")
    [Environment]::SetEnvironmentVariable("AIFIX_FILE_PUBLIC_PREFIX", "/files", "Process")

    Write-Host "Starting backend locally with Java..."
    $stdout = Join-Path $repoRoot "backend.local.out.log"
    $stderr = Join-Path $repoRoot "backend.local.err.log"
    Start-Process -FilePath "java" `
        -ArgumentList @("-jar", $jarPath) `
        -WorkingDirectory $BackendRoot `
        -RedirectStandardOutput $stdout `
        -RedirectStandardError $stderr `
        -WindowStyle Hidden | Out-Null
}

function Start-LocalFrontend {
    param(
        [string]$FrontendRoot,
        [string]$FrontendPort,
        [string]$BackendPort
    )

    $frontendUrl = "http://localhost:$FrontendPort/"
    if (Test-HttpAvailable -Url $frontendUrl) {
        Write-Host ("Frontend is already running at {0}" -f $frontendUrl)
        return
    }
    if ($null -eq (Get-Command npm.cmd -ErrorAction SilentlyContinue)) {
        throw "npm was not found. Install Node.js/npm or fix Docker Hub access so the frontend container can start."
    }

    Write-Host "Starting frontend locally with Vite..."
    [Environment]::SetEnvironmentVariable("VITE_BACKEND_PROXY_TARGET", "http://localhost:$BackendPort", "Process")
    [Environment]::SetEnvironmentVariable("VITE_FRONTEND_PORT", $FrontendPort, "Process")
    $stdout = Join-Path $repoRoot "frontend.local.out.log"
    $stderr = Join-Path $repoRoot "frontend.local.err.log"
    Start-Process -FilePath "npm.cmd" `
        -ArgumentList @("run", "dev", "--", "--host", "0.0.0.0", "--port", $FrontendPort) `
        -WorkingDirectory $FrontendRoot `
        -RedirectStandardOutput $stdout `
        -RedirectStandardError $stderr `
        -WindowStyle Hidden | Out-Null
}

function Start-LocalFallbackStack {
    param(
        [string]$BackendRoot,
        [string]$FrontendRoot,
        [string]$EffectiveEnvFile,
        [string]$BackendPort,
        [string]$FrontendPort,
        [string]$MysqlPort,
        [string]$MysqlDatabase,
        [string]$MysqlUser,
        [string]$MysqlPassword,
        [string]$RedisPort
    )

    Write-Host ""
    Write-Host "Using local fallback startup to avoid Docker Hub pulls." -ForegroundColor Yellow
    Write-Host "Docker will only run cached MySQL/Redis. Backend and frontend will run locally."
    Start-DockerDataServicesOffline -BackendRoot $BackendRoot -EffectiveEnvFile $EffectiveEnvFile
    $actualMysqlPort = Get-ContainerPublishedPort -ContainerName "aifix-mysql" -ContainerPort 3306 -DefaultPort $MysqlPort
    $actualRedisPort = Get-ContainerPublishedPort -ContainerName "aifix-redis" -ContainerPort 6379 -DefaultPort $RedisPort
    if ($actualMysqlPort -ne $MysqlPort) {
        Write-Warning ("MYSQL_PORT in env is {0}, but existing aifix-mysql is published on {1}. Using {1} for local backend." -f $MysqlPort, $actualMysqlPort)
    }
    if ($actualRedisPort -ne $RedisPort) {
        Write-Warning ("REDIS_PORT in env is {0}, but existing aifix-redis is published on {1}. Using {1} for local backend." -f $RedisPort, $actualRedisPort)
    }
    Start-LocalBackend `
        -BackendRoot $BackendRoot `
        -BackendPort $BackendPort `
        -MysqlPort $actualMysqlPort `
        -MysqlDatabase $MysqlDatabase `
        -MysqlUser $MysqlUser `
        -MysqlPassword $MysqlPassword `
        -RedisPort $actualRedisPort
    Start-LocalFrontend -FrontendRoot $FrontendRoot -FrontendPort $FrontendPort -BackendPort $BackendPort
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
$mysqlPassword = Get-ConfigValue -EnvMap $envMap -Name "MYSQL_PASSWORD" -DefaultValue "aifix123"
$milvusUri = Get-ConfigValue -EnvMap $envMap -Name "MILVUS_URI"
$useLocalMilvus = [string]::IsNullOrWhiteSpace($milvusUri)

Write-Host ""
Write-Host "Aifix full project startup" -ForegroundColor Cyan
Write-Host ("Repo root: {0}" -f $repoRoot)
Write-Host ("Backend env file: {0}" -f $effectiveEnvFile)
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
Write-Host ("- MILVUS_MODE: {0}" -f $(if ($useLocalMilvus) { "local" } else { "external" }))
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
if (Test-WeakJwtSecret -Value $jwtSecret) {
    $randomBytes = New-Object byte[] 48
    $randomGenerator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $randomGenerator.GetBytes($randomBytes)
    } finally {
        $randomGenerator.Dispose()
    }
    $jwtSecret = [Convert]::ToBase64String($randomBytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
    [Environment]::SetEnvironmentVariable("AIFIX_JWT_SECRET", $jwtSecret, "Process")
    Write-Warning "AIFIX_JWT_SECRET is missing or uses the default. A random temporary secret is active for this run. Configure a persistent strong secret for deployment."
}

Start-DockerDesktopIfNeeded -TimeoutSeconds $DockerTimeoutSeconds
Stop-BackendJarProcesses -BackendRoot $backendRoot
Invoke-BackendPackage -BackendRoot $backendRoot

Write-Host ""
Write-Host "Starting Docker Compose services: MySQL, Redis, backend, frontend..."
$composeStarted = Invoke-FullDockerComposeStartup `
    -BackendRoot $backendRoot `
    -EffectiveEnvFile $effectiveEnvFile `
    -UseLocalMilvus $useLocalMilvus
if (-not $composeStarted) {
    Start-LocalFallbackStack `
        -BackendRoot $backendRoot `
        -FrontendRoot $frontendRoot `
        -EffectiveEnvFile $effectiveEnvFile `
        -BackendPort $backendPort `
        -FrontendPort $frontendPort `
        -MysqlPort $mysqlPort `
        -MysqlDatabase $mysqlDatabase `
        -MysqlUser $mysqlUser `
        -MysqlPassword $mysqlPassword `
        -RedisPort $redisPort
}

Write-Host ""
Write-Host "Waiting for backend and frontend..."
$backendBaseUrl = "http://localhost:$backendPort"
$frontendBaseUrl = "http://localhost:$frontendPort"
Wait-HttpReady -Url "$backendBaseUrl/api/health/live" -TimeoutSeconds $ServiceTimeoutSeconds
Wait-HttpReady -Url "$frontendBaseUrl/" -TimeoutSeconds $ServiceTimeoutSeconds
Wait-ApplicationHealthUp -Url "$backendBaseUrl/api/health" -TimeoutSeconds $ServiceTimeoutSeconds

Write-Host ""
Write-Host "Container status" -ForegroundColor Cyan
Show-ContainerStatus -BackendRoot $backendRoot

Write-Host ""
Write-Host "Full project is running." -ForegroundColor Green
Write-Host ("Frontend:      {0}" -f $frontendBaseUrl)
Write-Host ("User login:    {0}/user/login" -f $frontendBaseUrl)
Write-Host ("User page:     {0}/user/dashboard" -f $frontendBaseUrl)
Write-Host ("Admin login:   {0}/admin/login" -f $frontendBaseUrl)
Write-Host ("Admin page:    {0}/admin/overview" -f $frontendBaseUrl)
Write-Host ("Backend:       {0}" -f $backendBaseUrl)
Write-Host ("Liveness:      {0}/api/health/live" -f $backendBaseUrl)
Write-Host ("Dependencies:  {0}/api/health" -f $backendBaseUrl)
Write-Host ("Knife4j docs:  {0}/doc.html" -f $backendBaseUrl)
Write-Host ("MySQL:         localhost:{0} / database={1} / user={2}" -f $mysqlPort, $mysqlDatabase, $mysqlUser)
Write-Host ("Redis:         localhost:{0}" -f $redisPort)
Write-Host ""
if ((Get-ConfigValue -EnvMap $envMap -Name "AIFIX_DEMO_DATA_ENABLED" -DefaultValue "false") -eq "true") {
    Write-Host "Demo accounts enabled by configuration. Change demo passwords before deployment." -ForegroundColor Yellow
} else {
    Write-Host "Demo accounts: disabled"
}

Stop-Transcript | Out-Null
