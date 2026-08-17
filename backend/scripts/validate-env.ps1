param(
    [string]$EnvFile
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Split-Path -Parent $scriptDir
$envConfigScript = Join-Path $scriptDir "env-config.ps1"
if (-not (Test-Path -LiteralPath $envConfigScript)) {
    throw "Shared environment resolver was not found: $envConfigScript"
}
. $envConfigScript

$effectiveEnvFile = Resolve-AifixEnvFile -BackendRoot $backendRoot -RequestedPath $EnvFile
$envMap = Get-AifixEnvMap -EnvFile $effectiveEnvFile
Assert-AifixProviderConfig -EnvMap $envMap

$required = @("MYSQL_ROOT_PASSWORD", "MYSQL_PASSWORD", "AIFIX_JWT_SECRET")
$missing = @($required | Where-Object {
    -not $envMap.ContainsKey($_) -or [string]::IsNullOrWhiteSpace([string]$envMap[$_])
})
if ($missing.Count -gt 0) {
    throw "Missing required infrastructure configuration: $($missing -join ', ')"
}

Write-Host "Environment configuration is valid." -ForegroundColor Green
Write-Host "Env file: $effectiveEnvFile"
Write-Host "AI providers: $(Get-AifixProviderSummary -EnvMap $envMap)"
