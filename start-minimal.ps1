Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
if ($PSVersionTable.PSVersion.Major -ge 7) {
    $PSNativeCommandUseErrorActionPreference = $true
}

$startupScriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$startupLogFile = Join-Path $startupScriptRoot "start-minimal.last.log"

trap {
    Write-Host ""
    Write-Host "Startup failed." -ForegroundColor Red
    Write-Host ("Full log: {0}" -f $startupLogFile) -ForegroundColor Yellow
    Write-Host $_.Exception.Message -ForegroundColor Red
    try {
        Stop-Transcript | Out-Null
    } catch {
    }
    Read-Host "Press Enter to exit"
    exit 1
}

Start-Transcript -Path $startupLogFile -Force | Out-Null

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

function Test-DefaultJwtSecret {
    param([string]$Value)

    if ([string]::IsNullOrWhiteSpace($Value)) {
        return $false
    }

    $defaultSecrets = @(
        "please-change-this-secret-before-production",
        "please-change-this-jwt-secret",
        "change-this-secret",
        "test-secret",
        "test-secret-for-context-load-only"
    )

    return $defaultSecrets.Contains($Value.Trim().ToLowerInvariant())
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

function Invoke-BackendPackage {
    param([string]$BackendRoot)

    $isWindows = [System.IO.Path]::DirectorySeparatorChar -eq "\"
    $wrapperName = if ($isWindows) { "mvnw.cmd" } else { "mvnw" }
    $wrapperPath = Join-Path $BackendRoot $wrapperName
    $hasJava = $null -ne (Get-Command java -ErrorAction SilentlyContinue)

    if ((Test-Path -LiteralPath $wrapperPath) -and $hasJava) {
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

$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Join-Path $repoRoot "backend"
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
$qwenChatModel = Get-ConfigValue -EnvMap $envMap -Name "QWEN_CHAT_MODEL" -DefaultValue "qwen3.6-flash"

Write-Host ""
Write-Host "Minimal system startup check"
Write-Host "Repo root: $repoRoot"
Write-Host "Backend env file: $effectiveEnvFile"
Write-Host ""
Write-Host "Required config summary"
Write-Host ("- DASHSCOPE_API_KEY: {0}" -f (Get-MaskedValue -Value $dashscopeApiKey))
Write-Host ("- AIFIX_JWT_SECRET: {0}" -f (Get-MaskedValue -Value $jwtSecret))
Write-Host ("- BACKEND_PORT: {0}" -f $backendPort)
Write-Host ("- FRONTEND_PORT: {0}" -f $frontendPort)
Write-Host ("- MYSQL_PORT: {0}" -f $mysqlPort)
Write-Host ("- REDIS_PORT: {0}" -f $redisPort)
Write-Host ("- MYSQL_DATABASE: {0}" -f $mysqlDatabase)
Write-Host ("- MYSQL_USER: {0}" -f $mysqlUser)
Write-Host ("- QWEN_CHAT_MODEL: {0}" -f $qwenChatModel)
Write-Host ""

if ([string]::IsNullOrWhiteSpace($dashscopeApiKey)) {
    throw "Missing DASHSCOPE_API_KEY. Configure backend/.env.local or set it in the current process environment before startup."
}

if ([string]::IsNullOrWhiteSpace($jwtSecret) -or (Test-DefaultJwtSecret -Value $jwtSecret)) {
    Write-Warning "AIFIX_JWT_SECRET is blank or still using the default placeholder."
}

$confirmation = Read-Host "Type YES to continue startup"
if ($confirmation -ne "YES") {
    throw "Startup cancelled by user."
}

Write-Host ""
Write-Host "Checking Docker availability..."
docker version | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw "Docker is not available. Start Docker Desktop and retry."
}

Stop-BackendJarProcesses -BackendRoot $backendRoot

Write-Host "Packaging backend jar..."
Invoke-BackendPackage -BackendRoot $backendRoot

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

& (Join-Path $repoRoot "verify-minimal.ps1")
Stop-Transcript | Out-Null
