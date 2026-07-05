param(
    [string]$BaseUrl,
    [string]$Username = "admin",
    [string]$Password = "123456",
    [string]$Query = "DX-2025 E03 temperature rise fan torque mark",
    [string]$DeviceModel = "DX-2025",
    [switch]$RequireModelSuccess
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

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
        [string]$DefaultValue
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

function Assert-ApiOk {
    param(
        [object]$Response,
        [string]$Name
    )

    if ($null -eq $Response -or $Response.code -ne 200) {
        $message = if ($null -eq $Response) { "empty response" } else { $Response.message }
        throw "$Name failed: $message"
    }
}

function Is-ExternalModelFailure {
    param([object]$Response)

    if ($null -eq $Response -or $Response.code -eq 200) {
        return $false
    }
    $message = [string]$Response.message
    return $message.Contains("DASHSCOPE_API_KEY") `
        -or $message.Contains("Qwen") `
        -or $message.Contains("qwen") `
        -or $message.Contains("DashScope") `
        -or $message.Contains("provider") `
        -or $message.Contains("模型") `
        -or $message.Contains("通义")
}

function Get-ArrayCount {
    param([object]$Value)

    if ($null -eq $Value) {
        return 0
    }
    return @($Value).Count
}

function Read-ErrorResponseText {
    param([System.Net.WebException]$Exception)

    $response = $Exception.Response
    if ($null -eq $response) {
        return ""
    }

    $stream = $response.GetResponseStream()
    if ($null -eq $stream) {
        return ""
    }

    $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
    try {
        return $reader.ReadToEnd()
    } finally {
        $reader.Dispose()
        $stream.Dispose()
        $response.Dispose()
    }
}

function Convert-ErrorResponse {
    param([System.Net.WebException]$Exception)

    $text = Read-ErrorResponseText -Exception $Exception
    if ([string]::IsNullOrWhiteSpace($text)) {
        throw $Exception
    }

    try {
        return $text | ConvertFrom-Json
    } catch {
        throw "HTTP error response is not JSON: $text"
    }
}

function Invoke-JsonAllowError {
    param(
        [string]$Uri,
        [string]$Method,
        [hashtable]$Headers,
        [string]$ContentType,
        [string]$Body,
        [int]$TimeoutSec
    )

    try {
        return Invoke-RestMethod -Uri $Uri `
            -Method $Method `
            -Headers $Headers `
            -ContentType $ContentType `
            -Body $Body `
            -TimeoutSec $TimeoutSec
    } catch [System.Net.WebException] {
        return Convert-ErrorResponse -Exception $_.Exception
    }
}

function Get-PropertyValue {
    param(
        [object]$Value,
        [string]$Name
    )

    if ($null -eq $Value) {
        return $null
    }
    $property = $Value.PSObject.Properties[$Name]
    if ($null -eq $property) {
        return $null
    }
    return $property.Value
}

function Invoke-Sse {
    param(
        [string]$Url,
        [hashtable]$Headers,
        [object]$Body,
        [string]$Name
    )

    $json = $Body | ConvertTo-Json -Depth 8
    $sseHeaders = @{}
    foreach ($key in $Headers.Keys) {
        $sseHeaders[$key] = $Headers[$key]
    }
    $sseHeaders["Accept"] = "text/event-stream"

    try {
        $response = Invoke-WebRequest -Uri $Url `
            -Method Post `
            -Headers $sseHeaders `
            -ContentType "application/json; charset=utf-8" `
            -Body $json `
            -TimeoutSec 180 `
            -UseBasicParsing
    } catch [System.Net.WebException] {
        $errorResponse = Convert-ErrorResponse -Exception $_.Exception
        if (Is-ExternalModelFailure -Response $errorResponse -and -not $RequireModelSuccess) {
            Write-Host "$Name model path degraded: $($errorResponse.message)"
            return
        }
        throw
    }

    $content = [string]$response.Content
    $events = @([regex]::Matches($content, "(?m)^event:\s*(\S+)") | ForEach-Object { $_.Groups[1].Value })
    if ($events.Count -eq 0) {
        throw "$Name failed: no SSE events returned."
    }

    $eventText = ($events -join ",")
    Write-Host "$Name SSE events: $eventText"

    if ($events -contains "error") {
        if ($RequireModelSuccess) {
            throw "$Name returned SSE error while -RequireModelSuccess is set."
        }
        Write-Host "$Name model path degraded: server returned SSE error event."
        return
    }

    foreach ($required in @("session", "message", "done")) {
        if (-not ($events -contains $required)) {
            throw "$Name failed: missing SSE event '$required'."
        }
    }
}

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Split-Path -Parent $scriptDir
$envFile = Join-Path $backendRoot ".env"
$envLocalFile = Join-Path $backendRoot ".env.local"
$effectiveEnvFile = if (Test-Path -LiteralPath $envLocalFile) { $envLocalFile } else { $envFile }
$envMap = Get-EnvMap -EnvFile $effectiveEnvFile

if ([string]::IsNullOrWhiteSpace($BaseUrl)) {
    $backendPort = Get-ConfigValue -EnvMap $envMap -Name "BACKEND_PORT" -DefaultValue "8080"
    $BaseUrl = "http://localhost:$backendPort"
}
$BaseUrl = $BaseUrl.TrimEnd("/")

Write-Host "Smoke target: $BaseUrl"

try {
    $health = Invoke-RestMethod -Uri "$BaseUrl/api/health" -Method Get -TimeoutSec 15
} catch {
    throw "Backend is not reachable at $BaseUrl/api/health. Start the minimal system first, for example from repo root: .\start-minimal.ps1"
}
Assert-ApiOk -Response $health -Name "health"
Write-Host "Health OK"

$loginBody = @{
    username = $Username
    password = $Password
} | ConvertTo-Json

$login = Invoke-RestMethod -Uri "$BaseUrl/api/auth/login" `
    -Method Post `
    -ContentType "application/json; charset=utf-8" `
    -Body $loginBody `
    -TimeoutSec 30
Assert-ApiOk -Response $login -Name "login"

if ([string]::IsNullOrWhiteSpace([string]$login.data.token)) {
    throw "login failed: empty JWT token."
}

$headers = @{
    Authorization = "Bearer $($login.data.token)"
}
Write-Host "JWT login OK for user: $Username"

$hybridBody = @{
    text = $Query
    deviceModel = $DeviceModel
    topK = 5
    imageTopK = 3
} | ConvertTo-Json -Depth 8

$hybrid = Invoke-RestMethod -Uri "$BaseUrl/api/knowledge/search/hybrid" `
    -Method Post `
    -Headers $headers `
    -ContentType "application/json; charset=utf-8" `
    -Body $hybridBody `
    -TimeoutSec 120
Assert-ApiOk -Response $hybrid -Name "hybrid retrieval"

$textCount = Get-ArrayCount -Value $hybrid.data.textEvidences
$imageCount = Get-ArrayCount -Value $hybrid.data.imageEvidences
$mergedCount = Get-ArrayCount -Value $hybrid.data.mergedEvidences
Write-Host "Hybrid retrieval OK: text=$textCount image=$imageCount merged=$mergedCount"

if ($mergedCount -gt 0) {
    $firstMerged = @($hybrid.data.mergedEvidences)[0]
    $metadata = Get-PropertyValue -Value $firstMerged -Name "metadata"
    $retrievalScore = Get-PropertyValue -Value $metadata -Name "retrievalScore"
    $rerankScore = Get-PropertyValue -Value $metadata -Name "rerankScore"
    if ($null -eq $retrievalScore) {
        throw "hybrid retrieval failed: merged evidence is missing metadata.retrievalScore."
    }
    if ($null -eq $rerankScore) {
        Write-Host "Rerank degraded or unavailable: no rerankScore in first merged evidence."
    } else {
        Write-Host "Rerank metadata present. With AIFIX_AI_RERANK_PROVIDER=none this is local no-op rerank, not DashScope."
    }
} else {
    Write-Host "Hybrid retrieval returned no evidence. This is acceptable for an empty knowledge base or unavailable vector service."
}

$chatBody = @{
    question = $Query
    conversationId = "smoke-sync"
    useKnowledge = "true"
    topK = "3"
    imageTopK = "2"
    returnEvidence = "true"
} | ConvertTo-Json -Depth 8

$chat = Invoke-JsonAllowError -Uri "$BaseUrl/api/chat" `
    -Method Post `
    -Headers $headers `
    -ContentType "application/json; charset=utf-8" `
    -Body $chatBody `
    -TimeoutSec 180

if ($chat.code -eq 200) {
    if ($null -eq $chat.data) {
        throw "/api/chat failed: empty data."
    }
    Write-Host "/api/chat OK"
} elseif (Is-ExternalModelFailure -Response $chat -and -not $RequireModelSuccess) {
    Write-Host "/api/chat model path degraded: $($chat.message)"
} else {
    throw "/api/chat failed: $($chat.message)"
}

$sseBody = @{
    conversationId = "smoke-sse"
    prompt = $Query
    useKnowledge = $true
    topK = 3
    imageTopK = 2
}

Invoke-Sse -Url "$BaseUrl/api/ai/chat" -Headers $headers -Body $sseBody -Name "/api/ai/chat"
Invoke-Sse -Url "$BaseUrl/api/ai/chat/stream" -Headers $headers -Body $sseBody -Name "/api/ai/chat/stream"

Write-Host ""
Write-Host "Chat and RAG smoke completed."
Write-Host "Use -RequireModelSuccess when DashScope chat must be treated as mandatory."
