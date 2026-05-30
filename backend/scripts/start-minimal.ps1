Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
if ($PSVersionTable.PSVersion.Major -ge 7) {
    $PSNativeCommandUseErrorActionPreference = $true
}

$startupScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$startupBackendRoot = Split-Path -Parent $startupScriptDir
$startupLogFile = Join-Path $startupBackendRoot "start-minimal.last.log"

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
        [string]$Name
    )

    $processValue = [Environment]::GetEnvironmentVariable($Name)
    if (-not [string]::IsNullOrWhiteSpace($processValue)) {
        return $processValue
    }
    if ($EnvMap.ContainsKey($Name) -and -not [string]::IsNullOrWhiteSpace($EnvMap[$Name])) {
        return $EnvMap[$Name]
    }
    return $null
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

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Split-Path -Parent $scriptDir
$envFile = Join-Path $backendRoot ".env"
$envLocalFile = Join-Path $backendRoot ".env.local"
$effectiveEnvFile = if (Test-Path -LiteralPath $envLocalFile) { $envLocalFile } else { $envFile }
$envMap = Get-EnvMap -EnvFile $effectiveEnvFile

$dashscopeApiKey = Get-ConfigValue -EnvMap $envMap -Name "DASHSCOPE_API_KEY"
if ([string]::IsNullOrWhiteSpace($dashscopeApiKey)) {
    throw "Missing DASHSCOPE_API_KEY. Set it in backend/.env.local or the current process environment."
}

docker version | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw "Docker is not available. Start Docker Desktop and retry."
}

Push-Location $backendRoot
try {
    Write-Host "Using env file: $effectiveEnvFile"
    Write-Host "Packaging backend jar..."
    Invoke-BackendPackage -BackendRoot $backendRoot
    docker compose --env-file $effectiveEnvFile up -d --build --remove-orphans
    if ($LASTEXITCODE -ne 0) {
        throw "Docker Compose startup failed."
    }
    & (Join-Path $scriptDir "verify-minimal.ps1")
} finally {
    Pop-Location
}
Stop-Transcript | Out-Null
