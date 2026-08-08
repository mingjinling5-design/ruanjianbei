# ?????????? SSH ??????? ***REMOVED*** SSH???????????
# ???PowerShell ??  .\start-tunnel-models.ps1
# ???18080 rerank / 18081 embedding????? 19530 Milvus?
param(
    [int]$RemotePort = ***REMOVED***,
    [string]$Host = "***REMOVED***",
    [switch]$IncludeMilvus
)
$forward = @("-N", "-L", "28080:127.0.0.1:18080", "-L", "18081:127.0.0.1:18081")
if ($IncludeMilvus) { $forward += "-L"; $forward += "19530:127.0.0.1:19530" }
$forward += "-p"; $forward += "$RemotePort"; $forward += "root@$Host"
Write-Host "????: $($forward -join ' ')  (Ctrl+C ??)"
& ssh @forward

