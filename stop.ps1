Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

# 复用原脚本的路径/环境文件逻辑（保证定位准确）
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

# 1. 定位项目路径和环境配置（和启动/重启脚本完全一致）
$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Join-Path $repoRoot "backend"
$envFile = Join-Path $backendRoot ".env"
$envLocalFile = Join-Path $backendRoot ".env.local"
$effectiveEnvFile = if (Test-Path -LiteralPath $envLocalFile) { $envLocalFile } else { $envFile }
$envMap = Get-EnvMap -EnvFile $effectiveEnvFile

# 2. 关闭确认（防止误操作）
Write-Host "=== 一键关闭前后端服务 ===" -ForegroundColor Cyan
Write-Host "项目根目录: $repoRoot"
Write-Host "此操作会停止并关闭所有前端、后端Docker容器" -ForegroundColor Yellow
Write-Host ""
$confirmation = Read-Host "请输入 YES 确认关闭服务"

if ($confirmation -ne "YES") {
    Write-Host "❌ 关闭操作已取消" -ForegroundColor Red
    exit 0
}

# 3. 核心：停止所有服务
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