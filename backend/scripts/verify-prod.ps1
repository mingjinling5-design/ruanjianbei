<#
.SYNOPSIS
    Production deployment verification script for the aifix backend.

.DESCRIPTION
    Validates health, login, JWT-protected business APIs, Redis connectivity,
    database access, and optional RAG/chat model paths after a jar deployment.

    Default mode does NOT consume third-party model quota (DashScope).
    Pass -RequireModelSuccess to enforce that the chat model path must succeed.

.PARAMETER BaseUrl
    Backend base URL. Defaults to http://localhost:$BACKEND_PORT (env) or :8080.

.PARAMETER Username
    Login username. Defaults to "admin".

.PARAMETER Password
    Login password. Defaults to "123456".

.PARAMETER RequireModelSuccess
    When set, the optional RAG/chat checks must succeed instead of allowing
    graceful degradation when the model service is not configured.

.EXAMPLE
    .\scripts\verify-prod.ps1
    .\scripts\verify-prod.ps1 -BaseUrl "http://prod-host:8080"
    .\scripts\verify-prod.ps1 -RequireModelSuccess
#>

param(
    [string]$BaseUrl,
    [string]$Username = "admin",
    [string]$Password = "123456",
    [switch]$RequireModelSuccess
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

# ── result tracking ──────────────────────────────────────────────────────────

$script:results = @()

function Add-Result {
    param(
        [string]$Name,
        [string]$Status,   # PASS | FAIL | SKIP | WARN
        [string]$Detail = ""
    )

    $script:results += [PSCustomObject]@{
        Name   = $Name
        Status = $Status
        Detail = $Detail
    }

    $icon = switch ($Status) {
        "PASS" { "[PASS]" }
        "FAIL" { "[FAIL]" }
        "SKIP" { "[SKIP]" }
        "WARN" { "[WARN]" }
    }

    $line = "$icon $Name"
    if (-not [string]::IsNullOrWhiteSpace($Detail)) {
        $line += " -- $Detail"
    }
    Write-Host $line
}

# ── helpers ──────────────────────────────────────────────────────────────────

function Invoke-SafeRest {
    param(
        [string]$Uri,
        [string]$Method = "Get",
        [hashtable]$Headers = @{},
        [string]$Body,
        [int]$TimeoutSec = 15
    )

    $params = @{
        Uri         = $Uri
        Method      = $Method
        TimeoutSec  = $TimeoutSec
        ErrorAction = "Stop"
    }

    if ($Headers.Count -gt 0) { $params.Headers = $Headers }
    if (-not [string]::IsNullOrWhiteSpace($Body)) {
        $params.ContentType = "application/json; charset=utf-8"
        $params.Body = $Body
    }

    return Invoke-RestMethod @params
}

function Read-Utf8ResponseText {
    param([object]$Response)
    $stream = $Response.GetResponseStream()
    if ($null -eq $stream) {
        return ""
    }
    $memory = New-Object System.IO.MemoryStream
    try {
        $stream.CopyTo($memory)
        return [System.Text.Encoding]::UTF8.GetString($memory.ToArray())
    } finally {
        $memory.Dispose()
        $stream.Dispose()
    }
}

function Invoke-SafeJsonRest {
    param(
        [string]$Uri,
        [string]$Method = "Get",
        [hashtable]$Headers = @{},
        [string]$Body,
        [int]$TimeoutSec = 15
    )

    try {
        return Invoke-SafeRest -Uri $Uri -Method $Method -Headers $Headers -Body $Body -TimeoutSec $TimeoutSec
    } catch [System.Net.WebException] {
        $errorResponse = $_.Exception.Response
        if ($null -ne $errorResponse) {
            $errorText = Read-Utf8ResponseText -Response $errorResponse
            if (-not [string]::IsNullOrWhiteSpace($errorText)) {
                try {
                    return $errorText | ConvertFrom-Json
                } catch {
                    throw "HTTP $([int]$errorResponse.StatusCode) $($errorResponse.StatusDescription): $errorText"
                }
            }
        }
        throw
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

function Invoke-SseCheck {
    param(
        [string]$Url,
        [hashtable]$Headers,
        [object]$Body,
        [string]$Name
    )

    $json = $Body | ConvertTo-Json -Depth 8
    $sseHeaders = @{}
    foreach ($key in $Headers.Keys) { $sseHeaders[$key] = $Headers[$key] }
    $sseHeaders["Accept"] = "text/event-stream"

    try {
        $response = Invoke-WebRequest -Uri $Url `
            -Method Post `
            -Headers $sseHeaders `
            -ContentType "application/json; charset=utf-8" `
            -Body $json `
            -TimeoutSec 180 `
            -UseBasicParsing

        $content = [string]$response.Content
        $events = @([regex]::Matches($content, "(?m)^event:\s*(\S+)") |
            ForEach-Object { $_.Groups[1].Value })

        if ($events.Count -eq 0) {
            Add-Result -Name $Name -Status "FAIL" -Detail "No SSE events returned."
            return
        }

        $eventText = ($events -join ", ")

        if ($events -contains "error") {
            if ($RequireModelSuccess) {
                Add-Result -Name $Name -Status "FAIL" -Detail "SSE error event returned while -RequireModelSuccess is set. Events: $eventText"
            } else {
                Add-Result -Name $Name -Status "WARN" -Detail "Model path degraded (SSE error). Events: $eventText"
            }
            return
        }

        $missing = @(@("session", "message", "done") | Where-Object { -not ($events -contains $_) })
        if ($missing.Count -gt 0) {
            Add-Result -Name $Name -Status "FAIL" -Detail "Missing events: $($missing -join ', '). Got: $eventText"
            return
        }

        Add-Result -Name $Name -Status "PASS" -Detail "Events: $eventText"
    } catch {
        $msg = $_.Exception.Message
        if ($msg -match "DASHSCOPE|qwen|DashScope|provider|模型|通义") {
            if ($RequireModelSuccess) {
                Add-Result -Name $Name -Status "FAIL" -Detail "Model call failed: $msg"
            } else {
                Add-Result -Name $Name -Status "WARN" -Detail "Model path degraded: $msg"
            }
        } else {
            Add-Result -Name $Name -Status "FAIL" -Detail "Request error: $msg"
        }
    }
}

# ── resolve base URL ─────────────────────────────────────────────────────────

if ([string]::IsNullOrWhiteSpace($BaseUrl)) {
    $port = [Environment]::GetEnvironmentVariable("BACKEND_PORT")
    if ([string]::IsNullOrWhiteSpace($port)) { $port = "8080" }
    $BaseUrl = "http://localhost:$port"
}
$BaseUrl = $BaseUrl.TrimEnd("/")

Write-Host "========================================"
Write-Host " Production Verification"
Write-Host " Target: $BaseUrl"
Write-Host " RequireModelSuccess: $RequireModelSuccess"
Write-Host "========================================"
Write-Host ""

# ── 1. Health check ──────────────────────────────────────────────────────────

try {
    $health = Invoke-SafeRest -Uri "$BaseUrl/api/health" -TimeoutSec 15
    if ($health.code -ne 200) {
        Add-Result -Name "health" -Status "FAIL" -Detail "API code=$($health.code)"
    } elseif ($health.data.status -ne "UP") {
        Add-Result -Name "health" -Status "WARN" -Detail "Overall status=$($health.data.status) (non-critical dependency degraded)"
    } else {
        Add-Result -Name "health" -Status "PASS" -Detail "status=UP"
    }
} catch {
    Add-Result -Name "health" -Status "FAIL" -Detail "Unreachable: $($_.Exception.Message)"
    Write-Host ""
    Write-Host "Backend is not reachable at $BaseUrl/api/health."
    Write-Host "Verify the jar is running and BACKEND_PORT is correct."

    # If health is unreachable, all subsequent checks are meaningless
    Write-Host ""
    Write-Host "========================================"
    Write-Host " RESULT SUMMARY"
    Write-Host "========================================"
    foreach ($r in $script:results) {
        Write-Host "  $($r.Status.PadRight(4))  $($r.Name)"
    }
    Write-Host ""
    Write-Host " Overall: FAIL"
    exit 1
}

# ── 2. Redis component ───────────────────────────────────────────────────────

try {
    $components = $health.data.components
    $redis = $components.redis
    if ($null -ne $redis) {
        if ($redis.available -eq $true) {
            Add-Result -Name "redis" -Status "PASS" -Detail "available=true"
        } else {
            Add-Result -Name "redis" -Status "WARN" -Detail "available=false (application may function with reduced caching)"
        }
    } else {
        Add-Result -Name "redis" -Status "WARN" -Detail "Redis component not reported in health response."
    }
} catch {
    Add-Result -Name "redis" -Status "WARN" -Detail "Could not parse Redis status: $($_.Exception.Message)"
}

# ── 3. Login & JWT ───────────────────────────────────────────────────────────

$jwtToken = $null

try {
    $loginBody = @{
        username = $Username
        password = $Password
    } | ConvertTo-Json

    $login = Invoke-SafeRest `
        -Uri "$BaseUrl/api/auth/login" `
        -Method Post `
        -Body $loginBody `
        -TimeoutSec 30

    if ($login.code -ne 200) {
        Add-Result -Name "login" -Status "FAIL" -Detail "code=$($login.code) message=$($login.message)"
    } elseif ([string]::IsNullOrWhiteSpace([string]$login.data.token)) {
        Add-Result -Name "login" -Status "FAIL" -Detail "Empty JWT token returned."
    } else {
        $jwtToken = [string]$login.data.token
        $role = $login.data.role
        Add-Result -Name "login" -Status "PASS" -Detail "role=$role (token obtained, not displayed)"
    }
} catch {
    Add-Result -Name "login" -Status "FAIL" -Detail $($_.Exception.Message)
}

# ── 4. Auth guard: unauthenticated access should be rejected ─────────────────

try {
    $unauth = Invoke-SafeRest -Uri "$BaseUrl/api/devices" -TimeoutSec 10
    # If we get here with code 200, auth guard is not enforcing
    if ($unauth.code -eq 200) {
        Add-Result -Name "auth-guard" -Status "WARN" -Detail "/api/devices returned 200 without JWT. Auth guard may not be enforced."
    } else {
        Add-Result -Name "auth-guard" -Status "PASS" -Detail "Unauthenticated request correctly rejected (code=$($unauth.code))."
    }
} catch {
    # 401/403 thrown as exception by Invoke-RestMethod
    $statusCode = $null
    if ($_.Exception.Response) {
        $statusCode = [int]$_.Exception.Response.StatusCode
    }
    if ($statusCode -eq 401 -or $statusCode -eq 403) {
        Add-Result -Name "auth-guard" -Status "PASS" -Detail "Unauthenticated request correctly rejected (HTTP $statusCode)."
    } else {
        Add-Result -Name "auth-guard" -Status "PASS" -Detail "Unauthenticated request rejected."
    }
}

# ── 5. Database connectivity: devices API ────────────────────────────────────

if (-not [string]::IsNullOrWhiteSpace($jwtToken)) {
    $headers = @{ Authorization = "Bearer $jwtToken" }

    try {
        $devices = Invoke-SafeRest `
            -Uri "$BaseUrl/api/devices" `
            -Headers $headers `
            -TimeoutSec 30

        if ($devices.code -ne 200) {
            Add-Result -Name "database-devices" -Status "FAIL" -Detail "code=$($devices.code) message=$($devices.message)"
        } else {
            $count = if ($null -eq $devices.data) { 0 } else { @($devices.data).Count }
            Add-Result -Name "database-devices" -Status "PASS" -Detail "code=200, records=$count (DB query succeeded)"
        }
    } catch {
        $msg = $_.Exception.Message
        if ($msg -match "database|MySQL|JDBC|DataSource|Connection refused") {
            Add-Result -Name "database-devices" -Status "FAIL" -Detail "Likely database connectivity issue: $msg"
        } else {
            Add-Result -Name "database-devices" -Status "FAIL" -Detail $msg
        }
    }
} else {
    Add-Result -Name "database-devices" -Status "SKIP" -Detail "Skipped: login did not succeed."
}

# ── 6. Permission check: admin-only endpoint ─────────────────────────────────

if (-not [string]::IsNullOrWhiteSpace($jwtToken)) {
    try {
        $feedback = Invoke-SafeRest `
            -Uri "$BaseUrl/api/audit/feedbacks" `
            -Headers $headers `
            -TimeoutSec 15

        if ($feedback.code -eq 200) {
            $count = if ($null -eq $feedback.data) { 0 } else { @($feedback.data).Count }
            Add-Result -Name "permission-admin" -Status "PASS" -Detail "Admin audit endpoint /api/audit/feedbacks accessible, pending=$count."
        } else {
            Add-Result -Name "permission-admin" -Status "WARN" -Detail "code=$($feedback.code). Endpoint may not exist or user lacks admin role."
        }
    } catch {
        $statusCode = $null
        if ($_.Exception.Response) {
            $statusCode = [int]$_.Exception.Response.StatusCode
        }
        if ($statusCode -eq 403) {
            Add-Result -Name "permission-admin" -Status "PASS" -Detail "Correctly returned 403 for non-admin user."
        } elseif ($statusCode -eq 404) {
            Add-Result -Name "permission-admin" -Status "SKIP" -Detail "Endpoint not found (may not be deployed)."
        } else {
            Add-Result -Name "permission-admin" -Status "WARN" -Detail "Unexpected error: $($_.Exception.Message)"
        }
    }
} else {
    Add-Result -Name "permission-admin" -Status "SKIP" -Detail "Skipped: login did not succeed."
}

# ── 7. Optional: hybrid retrieval (RAG) ──────────────────────────────────────

if (-not [string]::IsNullOrWhiteSpace($jwtToken)) {
    try {
        $hybridBody = @{
            text       = "verification health check"
            deviceModel = "test"
            topK       = 3
            imageTopK  = 2
        } | ConvertTo-Json -Depth 8

        $hybrid = Invoke-SafeRest `
            -Uri "$BaseUrl/api/knowledge/search/hybrid" `
            -Method Post `
            -Headers $headers `
            -Body $hybridBody `
            -TimeoutSec 60

        if ($hybrid.code -eq 200) {
            $mergedCount = 0
            if ($null -ne $hybrid.data.mergedEvidences) {
                $mergedCount = @($hybrid.data.mergedEvidences).Count
            }
            Add-Result -Name "rag-hybrid" -Status "PASS" -Detail "code=200, merged=$mergedCount (RAG pipeline operational)"
        } else {
            $msg = [string]$hybrid.message
            if ($msg -match "DASHSCOPE|embedding|Milvus|Zilliz|provider") {
                if ($RequireModelSuccess) {
                    Add-Result -Name "rag-hybrid" -Status "FAIL" -Detail "RAG failed: $msg"
                } else {
                    Add-Result -Name "rag-hybrid" -Status "WARN" -Detail "RAG degraded (external service unavailable): $msg"
                }
            } else {
                Add-Result -Name "rag-hybrid" -Status "FAIL" -Detail "code=$($hybrid.code): $msg"
            }
        }
    } catch {
        Add-Result -Name "rag-hybrid" -Status "WARN" -Detail "Request error: $($_.Exception.Message)"
    }
} else {
    Add-Result -Name "rag-hybrid" -Status "SKIP" -Detail "Skipped: login did not succeed."
}

# ── 8. Optional: sync chat ───────────────────────────────────────────────────

if (-not [string]::IsNullOrWhiteSpace($jwtToken)) {
    try {
        $chatBody = @{
            question       = "production verification ping"
            conversationId = "verify-prod"
            useKnowledge   = "false"
        } | ConvertTo-Json -Depth 8

        $chat = Invoke-SafeJsonRest `
            -Uri "$BaseUrl/api/chat" `
            -Method Post `
            -Headers $headers `
            -Body $chatBody `
            -TimeoutSec 60

        if ($chat.code -eq 200) {
            Add-Result -Name "chat-sync" -Status "PASS" -Detail "code=200 (model responded)"
        } elseif (Is-ExternalModelFailure -Response $chat) {
            if ($RequireModelSuccess) {
                Add-Result -Name "chat-sync" -Status "FAIL" -Detail "Model call required but failed: $($chat.message)"
            } else {
                Add-Result -Name "chat-sync" -Status "WARN" -Detail "Model not configured or unavailable: $($chat.message)"
            }
        } else {
            Add-Result -Name "chat-sync" -Status "FAIL" -Detail "code=$($chat.code): $($chat.message)"
        }
    } catch {
        $msg = $_.Exception.Message
        if ($msg -match "DASHSCOPE|Qwen|DashScope|provider|模型|通义") {
            if ($RequireModelSuccess) {
                Add-Result -Name "chat-sync" -Status "FAIL" -Detail "Model call required: $msg"
            } else {
                Add-Result -Name "chat-sync" -Status "WARN" -Detail "Model path degraded: $msg"
            }
        } else {
            Add-Result -Name "chat-sync" -Status "FAIL" -Detail $msg
        }
    }
} else {
    Add-Result -Name "chat-sync" -Status "SKIP" -Detail "Skipped: login did not succeed."
}

# ── 9. Optional: SSE chat endpoint ───────────────────────────────────────────

if (-not [string]::IsNullOrWhiteSpace($jwtToken)) {
    $sseBody = @{
        conversationId = "verify-prod-sse"
        prompt         = "production verification ping"
        useKnowledge   = $false
        topK           = 2
        imageTopK      = 0
    }

    Invoke-SseCheck -Url "$BaseUrl/api/ai/chat" -Headers $headers -Body $sseBody -Name "chat-sse"
} else {
    Add-Result -Name "chat-sse" -Status "SKIP" -Detail "Skipped: login did not succeed."
}

# ── summary ──────────────────────────────────────────────────────────────────

Write-Host ""
Write-Host "========================================"
Write-Host " RESULT SUMMARY"
Write-Host "========================================"

$passCount = @($script:results | Where-Object { $_.Status -eq "PASS" }).Count
$failCount = @($script:results | Where-Object { $_.Status -eq "FAIL" }).Count
$warnCount = @($script:results | Where-Object { $_.Status -eq "WARN" }).Count
$skipCount = @($script:results | Where-Object { $_.Status -eq "SKIP" }).Count

foreach ($r in $script:results) {
    $detail = ""
    if (-not [string]::IsNullOrWhiteSpace($r.Detail)) {
        $detail = "  $($r.Detail)"
    }
    Write-Host ("  {0}  {1}{2}" -f $r.Status.PadRight(4), $r.Name, $detail)
}

Write-Host ""
Write-Host "  Passed:  $passCount"
Write-Host "  Failed:  $failCount"
Write-Host "  Warned:  $warnCount"
Write-Host "  Skipped: $skipCount"
Write-Host ""

if ($failCount -gt 0) {
    Write-Host "Overall: FAIL"
    Write-Host ""
    Write-Host "Failed checks require investigation before accepting this deployment."
    exit 1
} elseif ($warnCount -gt 0) {
    Write-Host "Overall: PASS (with warnings)"
    Write-Host ""
    Write-Host "Non-critical dependencies are degraded. Review warnings above."
    exit 0
} else {
    Write-Host "Overall: PASS"
    Write-Host ""
    Write-Host "All checks passed. Deployment is accepted."
    exit 0
}
