# 一键建立到龙芯模型的 SSH 隧道（复用现有 ***REMOVED*** SSH，不需要额外樱花隧道）
# 用法：PowerShell 执行  .\start-tunnel-models.ps1
# 转发：28080 rerank / 18081 embedding（可选再加 19530 Milvus）
param(
    [int]$RemotePort = ***REMOVED***,
    [string]$Host = "***REMOVED***",
    [switch]$IncludeMilvus
)
$forward = @("-N", "-L", "28080:127.0.0.1:18080", "-L", "18081:127.0.0.1:18081")
if ($IncludeMilvus) { $forward += "-L"; $forward += "19530:127.0.0.1:19530" }
$forward += "-p"; $forward += "$RemotePort"; $forward += "root@$Host"
Write-Host "启动隧道: $($forward -join ' ')  (Ctrl+C 退出)"
& ssh @forward