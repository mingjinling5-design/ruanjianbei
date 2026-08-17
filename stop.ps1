param(
    [string]$EnvFile
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Join-Path $repoRoot "backend"
$envConfigScript = Join-Path $backendRoot "scripts\env-config.ps1"
if (-not (Test-Path -LiteralPath $envConfigScript)) {
    throw "Shared environment resolver was not found: $envConfigScript"
}
. $envConfigScript

# 本地/Docker 统一使用 backend/.env
$effectiveEnvFile = Resolve-AifixEnvFile -BackendRoot $backendRoot -RequestedPath $EnvFile

Write-Host "=== 一键关闭前后端服务 ===" -ForegroundColor Cyan
Write-Host "项目根目录: $repoRoot"
Write-Host "Backend env file: $effectiveEnvFile"
Write-Host "此操作会停止并关闭所有前端、后端Docker容器" -ForegroundColor Yellow
Write-Host ""
$confirmation = Read-Host "请输入 YES 确认关闭服务"

if ($confirmation -ne "YES") {
    Write-Host "❌ 关闭操作已取消" -ForegroundColor Red
    exit 0
}

Write-Host ""
Write-Host "🔴 正在停止所有服务..." -ForegroundColor Red
Push-Location $backendRoot
try {
    # 干净停止并删除容器/网络（数据保留，不删卷）
    docker compose --env-file $effectiveEnvFile down
    Write-Host ""
    Write-Host "✅ 所有服务已成功关闭！" -ForegroundColor Green
}
catch {
    Write-Host "❌ 关闭失败: $_" -ForegroundColor Red
    exit 1
}
finally {
    Pop-Location
}
