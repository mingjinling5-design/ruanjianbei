param(
    [string]$BackendBaseUrl = $env:BACKEND_BASE_URL,
    [string]$Username = $(if ($env:AIFIX_SMOKE_USERNAME) { $env:AIFIX_SMOKE_USERNAME } else { "worker" }),
    [string]$Password = $(if ($env:AIFIX_SMOKE_PASSWORD) { $env:AIFIX_SMOKE_PASSWORD } else { "123456" })
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

if ([string]::IsNullOrWhiteSpace($BackendBaseUrl)) {
    $BackendBaseUrl = "http://localhost:8080"
}
$BackendBaseUrl = $BackendBaseUrl.TrimEnd("/")

function Invoke-AifixJson {
    param(
        [string]$Method,
        [string]$Path,
        [hashtable]$Headers = @{},
        [object]$Body = $null,
        [int]$TimeoutSec = 15
    )

    $params = @{
        Uri         = "$BackendBaseUrl$Path"
        Method      = $Method
        TimeoutSec  = $TimeoutSec
        ErrorAction = "Stop"
    }
    if ($Headers.Count -gt 0) {
        $params.Headers = $Headers
    }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 8 -Compress
        $params.ContentType = "application/json; charset=utf-8"
        $params.Body = [System.Text.Encoding]::UTF8.GetBytes($json)
    }

    Invoke-RestMethod @params
}

Write-Host "target=$BackendBaseUrl"

try {
    $login = Invoke-AifixJson -Method Post -Path "/api/auth/login" -Body @{
        username = $Username
        password = $Password
    } -TimeoutSec 10
} catch {
    $statusCode = $null
    if ($_.Exception.Response) {
        $statusCode = [int]$_.Exception.Response.StatusCode
    }
    $label = if ($statusCode) { $statusCode } else { "error" }
    Write-Host "/api/auth/login status=$label error=$($_.Exception.Message)"
    exit 1
}

$token = [string]($login.data.token)
if ([string]::IsNullOrWhiteSpace($token)) {
    Write-Host "login_failed $($login | ConvertTo-Json -Depth 6 -Compress)"
    exit 1
}

Write-Host "login_ok username=$Username"
$headers = @{ Authorization = "Bearer $token" }

foreach ($path in @("/api/dashboard", "/api/work-orders/my", "/api/knowledge", "/api/devices", "/api/health")) {
    try {
        $response = Invoke-AifixJson -Method Get -Path $path -Headers $headers -TimeoutSec 15
        $json = $response | ConvertTo-Json -Depth 8 -Compress
        $sample = if ($json.Length -gt 180) { $json.Substring(0, 180) } else { $json }
        Write-Host "$path status=200 bytes=$([System.Text.Encoding]::UTF8.GetByteCount($json))"
        Write-Host $sample
    } catch {
        $statusCode = $null
        if ($_.Exception.Response) {
            $statusCode = [int]$_.Exception.Response.StatusCode
        }
        $label = if ($statusCode) { $statusCode } else { "error" }
        Write-Host "$path status=$label error=$($_.Exception.Message)"
        exit 1
    }
}
