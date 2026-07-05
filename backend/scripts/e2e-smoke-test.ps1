<#
.SYNOPSIS
    P0-7: End-to-end smoke test covering the full MVP backend pipeline.

.DESCRIPTION
    Validates the 10-step acceptance chain in order:
      1. Health check
      2. User login (JWT)
      3. Device list (>= 3 devices)
      4. Knowledge document upload (multipart)
      5. Document approve
      6. Hybrid search (retry loop waiting for index)
      7. AI chat SSE (session/message/done events)
      8. Work order creation
      9. Dashboard statistics
     10. Quality regression script

    Each step outputs [PASS]/[FAIL]/[WARN]/[SKIP]. A failure stops execution
    and prints a summary table (X/10 passed).

    Model-dependent steps (7, 10) allow graceful degradation when
    DASHSCOPE_API_KEY is not configured. Use -RequireModelSuccess to enforce.

.PARAMETER BaseUrl
    Backend base URL. Defaults to http://localhost:$BACKEND_PORT or :8080.

.PARAMETER Username
    Login username. Defaults to "admin".

.PARAMETER Password
    Login password. Defaults to "123456".

.PARAMETER MinPassRate
    Minimum pass rate for the quality regression step (0-1). Defaults to 0.8.

.PARAMETER RequireModelSuccess
    When set, AI chat must succeed (no graceful degradation on model errors).

.PARAMETER MaxIndexWaitSec
    Max seconds to wait for document indexing before hybrid search.
    Defaults to 120 (retry every 10s, up to 12 attempts).

.EXAMPLE
    .\scripts\e2e-smoke-test.ps1
    .\scripts\e2e-smoke-test.ps1 -BaseUrl "http://localhost:8080"
    .\scripts\e2e-smoke-test.ps1 -RequireModelSuccess -MinPassRate 0.9
#>

param(
    [string]$BaseUrl,
    [string]$Username = "admin",
    [string]$Password = "123456",
    [double]$MinPassRate = 0.8,
    [switch]$RequireModelSuccess,
    [int]$MaxIndexWaitSec = 120
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

# ── result tracking ──────────────────────────────────────────────────────────

$script:results = @()
$script:abort   = $false
$script:docId   = $null
$script:woId    = $null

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

    if ($Status -eq "FAIL") {
        $script:abort = $true
    }
}

# ── helpers ──────────────────────────────────────────────────────────────────

function Test-ApiSuccess {
    param([object]$Response)
    if ($null -eq $Response) { return $false }
    $code = $Response.code
    return ($code -eq 200 -or $code -eq 0)
}

function Is-ExternalModelFailure {
    param([object]$Response)
    if ($null -eq $Response -or (Test-ApiSuccess $Response)) { return $false }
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
    if ($null -eq $Value) { return 0 }
    return @($Value).Count
}

# ── env resolution (matches smoke-chat-rag.ps1 / verify-prod.ps1) ───────────

function Get-EnvMap {
    param([string]$EnvFile)
    $values = @{}
    if (-not (Test-Path -LiteralPath $EnvFile)) { return $values }
    foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
        if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith("#")) { continue }
        $pair = $line.Split("=", 2)
        if ($pair.Count -eq 2) { $values[$pair[0].Trim()] = $pair[1].Trim() }
    }
    return $values
}

function Get-ConfigValue {
    param([hashtable]$EnvMap, [string]$Name, [string]$DefaultValue)
    $processValue = [Environment]::GetEnvironmentVariable($Name)
    if (-not [string]::IsNullOrWhiteSpace($processValue)) { return $processValue }
    if ($EnvMap.ContainsKey($Name) -and -not [string]::IsNullOrWhiteSpace($EnvMap[$Name])) { return $EnvMap[$Name] }
    return $DefaultValue
}

# ── summary ──────────────────────────────────────────────────────────────────

function Write-Summary {
    Write-Host ""
    Write-Host "========================================"
    Write-Host " RESULT SUMMARY"
    Write-Host "========================================"

    foreach ($r in $script:results) {
        $detail = ""
        if (-not [string]::IsNullOrWhiteSpace($r.Detail)) {
            $detail = "  $($r.Detail)"
        }
        Write-Host ("  {0}  {1}{2}" -f $r.Status.PadRight(4), $r.Name, $detail)
    }

    $passCount = @($script:results | Where-Object { $_.Status -eq "PASS" }).Count
    $failCount = @($script:results | Where-Object { $_.Status -eq "FAIL" }).Count
    $warnCount = @($script:results | Where-Object { $_.Status -eq "WARN" }).Count
    $skipCount = @($script:results | Where-Object { $_.Status -eq "SKIP" }).Count
    $total     = $script:results.Count

    Write-Host ""
    Write-Host "  Passed:  $passCount / $total"
    Write-Host "  Failed:  $failCount"
    Write-Host "  Warned:  $warnCount"
    Write-Host "  Skipped: $skipCount"
    Write-Host ""

    if (-not [string]::IsNullOrWhiteSpace($script:docId) -or -not [string]::IsNullOrWhiteSpace($script:woId)) {
        Write-Host "  Test data created:"
        if (-not [string]::IsNullOrWhiteSpace($script:docId)) {
            Write-Host "    Document ID:  $($script:docId)"
        }
        if (-not [string]::IsNullOrWhiteSpace($script:woId)) {
            Write-Host "    WorkOrder ID: $($script:woId)"
        }
        Write-Host ""
    }

    if ($failCount -gt 0) {
        Write-Host "Overall: FAIL ($passCount/$total passed)"
        exit 1
    } elseif ($warnCount -gt 0) {
        Write-Host "Overall: PASS with warnings ($passCount/$total passed)"
        exit 0
    } else {
        Write-Host "Overall: PASS ($passCount/$total passed)"
        exit 0
    }
}

# ── resolve base URL ─────────────────────────────────────────────────────────

$scriptDir     = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot   = Split-Path -Parent $scriptDir
$envFile       = Join-Path $backendRoot ".env"
$envLocalFile  = Join-Path $backendRoot ".env.local"
$effectiveEnvFile = if (Test-Path -LiteralPath $envLocalFile) { $envLocalFile } else { $envFile }
$envMap        = Get-EnvMap -EnvFile $effectiveEnvFile

if ([string]::IsNullOrWhiteSpace($BaseUrl)) {
    $backendPort = Get-ConfigValue -EnvMap $envMap -Name "BACKEND_PORT" -DefaultValue "8080"
    $BaseUrl = "http://localhost:$backendPort"
}
$BaseUrl = $BaseUrl.TrimEnd("/")

Write-Host "========================================"
Write-Host " E2E Smoke Test (P0-7)"
Write-Host " Target:            $BaseUrl"
Write-Host " MinPassRate:       $MinPassRate"
Write-Host " RequireModel:      $RequireModelSuccess"
Write-Host " MaxIndexWait:      ${MaxIndexWaitSec}s"
Write-Host "========================================"
Write-Host ""

# ── main test chain ──────────────────────────────────────────────────────────

function Invoke-E2ETest {

    # ── 1. Health check ──────────────────────────────────────────────────────
    try {
        $health = Invoke-RestMethod -Uri "$BaseUrl/api/health" -Method Get -TimeoutSec 15
        if (-not (Test-ApiSuccess $health)) {
            Add-Result -Name "1-Health" -Status "FAIL" -Detail "code=$($health.code) message=$($health.message)"
            return
        }
        $status = $health.data.status
        if ($status -ne "UP") {
            Add-Result -Name "1-Health" -Status "FAIL" -Detail "status=$status (expected UP)"
            return
        }
        Add-Result -Name "1-Health" -Status "PASS" -Detail "status=UP"
    } catch {
        Add-Result -Name "1-Health" -Status "FAIL" -Detail "Unreachable: $($_.Exception.Message)"
        return
    }
    if ($script:abort) { return }

    # ── 2. User login ────────────────────────────────────────────────────────
    $jwtToken = $null
    try {
        $loginBody = @{ username = $Username; password = $Password } | ConvertTo-Json
        $login = Invoke-RestMethod -Uri "$BaseUrl/api/auth/login" `
            -Method Post `
            -ContentType "application/json; charset=utf-8" `
            -Body $loginBody `
            -TimeoutSec 30

        if (-not (Test-ApiSuccess $login)) {
            Add-Result -Name "2-Login" -Status "FAIL" -Detail "code=$($login.code) message=$($login.message)"
            return
        }
        $jwtToken = [string]$login.data.token
        if ([string]::IsNullOrWhiteSpace($jwtToken)) {
            Add-Result -Name "2-Login" -Status "FAIL" -Detail "Empty JWT token returned."
            return
        }
        $role = $login.data.role
        Add-Result -Name "2-Login" -Status "PASS" -Detail "role=$role"
    } catch {
        Add-Result -Name "2-Login" -Status "FAIL" -Detail $_.Exception.Message
        return
    }
    if ($script:abort) { return }

    $headers = @{ Authorization = "Bearer $jwtToken" }

    # ── 3. Device list ───────────────────────────────────────────────────────
    try {
        $devices = Invoke-RestMethod -Uri "$BaseUrl/api/devices" `
            -Headers $headers `
            -TimeoutSec 30

        if (-not (Test-ApiSuccess $devices)) {
            Add-Result -Name "3-Devices" -Status "FAIL" -Detail "code=$($devices.code) message=$($devices.message)"
            return
        }
        $devCount = Get-ArrayCount -Value $devices.data
        if ($devCount -lt 3) {
            Add-Result -Name "3-Devices" -Status "FAIL" -Detail "Expected >= 3 devices, got $devCount"
            return
        }
        Add-Result -Name "3-Devices" -Status "PASS" -Detail "$devCount devices returned"
    } catch {
        Add-Result -Name "3-Devices" -Status "FAIL" -Detail $_.Exception.Message
        return
    }
    if ($script:abort) { return }

    # ── 4. Knowledge document upload ─────────────────────────────────────────
    $testContent = @"
DX-2025 控制柜维护手册
设备型号：DX-2025
故障代码：E03
温升异常排查步骤：
1. 检查风扇运转状态，确认无异响
2. 测量电机扭矩值，正常范围 15-25 N·m
3. 检查散热片清洁度，必要时清理灰尘
4. 验证温控传感器读数，对比出厂标定值
5. 检查控制柜内部接线端子紧固状态
安全注意事项：操作前务必断电并挂牌，佩戴绝缘手套
"@

    $tempFile = Join-Path $env:TEMP "e2e-smoke-test-doc.txt"
    try {
        [System.IO.File]::WriteAllText($tempFile, $testContent, [System.Text.Encoding]::UTF8)

        # Build multipart body (works in both PS 5.1 and 7+)
        $boundary = [System.Guid]::NewGuid().ToString()
        $LF = "`r`n"

        $partTitle = "--$boundary$LF" +
            "Content-Disposition: form-data; name=`"title`"$LF$LF" +
            "E2E Smoke Test Document$LF"

        $partFile = "--$boundary$LF" +
            "Content-Disposition: form-data; name=`"file`"; filename=`"e2e-smoke-test-doc.txt`"$LF" +
            "Content-Type: text/plain; charset=utf-8$LF$LF" +
            "$testContent$LF"

        $partEnd = "--$boundary--$LF"

        $bodyText = $partTitle + $partFile + $partEnd
        $bodyBytes = [System.Text.Encoding]::UTF8.GetBytes($bodyText)

        $uploadResp = Invoke-RestMethod -Uri "$BaseUrl/api/knowledge/documents" `
            -Method Post `
            -Headers $headers `
            -ContentType "multipart/form-data; boundary=$boundary" `
            -Body $bodyBytes `
            -TimeoutSec 60

        if (-not (Test-ApiSuccess $uploadResp)) {
            Add-Result -Name "4-Upload" -Status "FAIL" -Detail "code=$($uploadResp.code) message=$($uploadResp.message)"
            return
        }

        $script:docId = $uploadResp.data.id
        if ([string]::IsNullOrWhiteSpace([string]$script:docId)) {
            Add-Result -Name "4-Upload" -Status "FAIL" -Detail "No document ID in response."
            return
        }
        Add-Result -Name "4-Upload" -Status "PASS" -Detail "docId=$($script:docId)"
    } catch {
        Add-Result -Name "4-Upload" -Status "FAIL" -Detail $_.Exception.Message
        return
    } finally {
        if (Test-Path -LiteralPath $tempFile) {
            Remove-Item -LiteralPath $tempFile -Force -ErrorAction SilentlyContinue
        }
    }
    if ($script:abort) { return }

    # ── 5. Approve document ──────────────────────────────────────────────────
    try {
        $approveResp = Invoke-RestMethod `
            -Uri "$BaseUrl/api/knowledge/documents/$($script:docId)/approve" `
            -Method Post `
            -Headers $headers `
            -TimeoutSec 30

        if (-not (Test-ApiSuccess $approveResp)) {
            Add-Result -Name "5-Approve" -Status "FAIL" -Detail "code=$($approveResp.code) message=$($approveResp.message)"
            return
        }

        # reviewStatus is the field on KnowledgeDocument
        $docStatus = if ($null -ne $approveResp.data.reviewStatus) {
            $approveResp.data.reviewStatus
        } else {
            $approveResp.data.status
        }
        if ($docStatus -eq "已通过") {
            Add-Result -Name "5-Approve" -Status "PASS" -Detail "reviewStatus=$docStatus"
        } else {
            Add-Result -Name "5-Approve" -Status "PASS" -Detail "reviewStatus=$docStatus (approve succeeded)"
        }
    } catch {
        Add-Result -Name "5-Approve" -Status "FAIL" -Detail $_.Exception.Message
        return
    }
    if ($script:abort) { return }

    # ── 6. Hybrid search (retry loop for indexing) ───────────────────────────
    $retryInterval = 10
    $maxRetries    = [Math]::Max(1, [Math]::Floor($MaxIndexWaitSec / $retryInterval))
    $searchPassed  = $false

    for ($attempt = 1; $attempt -le $maxRetries; $attempt++) {
        try {
            $hybridBody = @{
                text        = "DX-2025 E03 温升异常 风扇 扭矩"
                deviceModel = "DX-2025"
                topK        = 5
                imageTopK   = 3
            } | ConvertTo-Json -Depth 8

            $hybrid = Invoke-RestMethod -Uri "$BaseUrl/api/knowledge/search/hybrid" `
                -Method Post `
                -Headers $headers `
                -ContentType "application/json; charset=utf-8" `
                -Body $hybridBody `
                -TimeoutSec 120

            if (-not (Test-ApiSuccess $hybrid)) {
                Add-Result -Name "6-Search" -Status "FAIL" -Detail "code=$($hybrid.code) message=$($hybrid.message)"
                return
            }

            $mergedCount = Get-ArrayCount -Value $hybrid.data.mergedEvidences
            if ($mergedCount -ge 1) {
                $textCount  = Get-ArrayCount -Value $hybrid.data.textEvidences
                $imageCount = Get-ArrayCount -Value $hybrid.data.imageEvidences
                Add-Result -Name "6-Search" -Status "PASS" `
                    -Detail "text=$textCount image=$imageCount merged=$mergedCount (attempt $attempt/$maxRetries)"
                $searchPassed = $true
                break
            }

            if ($attempt -lt $maxRetries) {
                Write-Host "  Indexing not ready (attempt $attempt/$maxRetries), waiting ${retryInterval}s..."
                Start-Sleep -Seconds $retryInterval
            }
        } catch {
            Add-Result -Name "6-Search" -Status "FAIL" -Detail $_.Exception.Message
            return
        }
    }

    if (-not $searchPassed -and -not $script:abort) {
        Add-Result -Name "6-Search" -Status "FAIL" `
            -Detail "No results after $maxRetries attempts (${MaxIndexWaitSec}s). Indexing may be slow or knowledge base is empty."
        return
    }
    if ($script:abort) { return }

    # ── 7. AI chat SSE ───────────────────────────────────────────────────────
    try {
        $sseBody = @{
            conversationId = "e2e-smoke-$(Get-Date -Format 'yyyyMMddHHmmss')"
            prompt         = "DX-2025 E03 报警，温升异常，简要说明排查步骤"
            useKnowledge   = $true
            topK           = 3
            imageTopK      = 2
        } | ConvertTo-Json -Depth 8

        $sseHeaders = @{}
        foreach ($key in $headers.Keys) {
            $sseHeaders.Add($key, $headers[$key])
        }
        $sseHeaders.Add("Accept", "text/event-stream")

        $sseResp = Invoke-WebRequest -Uri "$BaseUrl/api/ai/chat/stream" `
            -Method Post `
            -Headers $sseHeaders `
            -ContentType "application/json; charset=utf-8" `
            -Body $sseBody `
            -TimeoutSec 180 `
            -UseBasicParsing

        $content = [string]$sseResp.Content
        $events  = [regex]::Matches($content, "(?m)^event:\s*(\S+)") |
            ForEach-Object { $_.Groups[1].Value }

        if ($events.Count -eq 0) {
            Add-Result -Name "7-AI-Chat-SSE" -Status "FAIL" -Detail "No SSE events returned."
            return
        }

        $eventList = ($events -join ", ")

        if ($events -contains "error") {
            if ($RequireModelSuccess) {
                Add-Result -Name "7-AI-Chat-SSE" -Status "FAIL" -Detail "SSE error event (model required). Events: $eventList"
            } else {
                Add-Result -Name "7-AI-Chat-SSE" -Status "WARN" -Detail "Model path degraded (SSE error event). Events: $eventList"
            }
            # WARN does not abort; continue to next steps
        } else {
            $missing = @("session", "message", "done") | Where-Object { -not ($events -contains $_) }
            if ($missing.Count -gt 0) {
                Add-Result -Name "7-AI-Chat-SSE" -Status "FAIL" -Detail "Missing events: $($missing -join ', '). Got: $eventList"
                return
            }
            Add-Result -Name "7-AI-Chat-SSE" -Status "PASS" -Detail "Events: $eventList"
        }
    } catch {
        $msg = $_.Exception.Message
        if ($msg -match "DASHSCOPE|Qwen|DashScope|provider|模型|通义") {
            if ($RequireModelSuccess) {
                Add-Result -Name "7-AI-Chat-SSE" -Status "FAIL" -Detail "Model required but unavailable: $msg"
                return
            }
            Add-Result -Name "7-AI-Chat-SSE" -Status "WARN" -Detail "Model path degraded: $msg"
        } else {
            Add-Result -Name "7-AI-Chat-SSE" -Status "FAIL" -Detail "Request error: $msg"
            return
        }
    }
    if ($script:abort) { return }

    # ── 8. Work order creation ───────────────────────────────────────────────
    try {
        $woBody = @{
            deviceModel     = "DX-2025"
            faultCode       = "E03"
            faultDescription = "E2E smoke test - 温升异常自动验收工单 (可安全删除)"
            priority        = "medium"
            status          = "待处理"
        } | ConvertTo-Json -Depth 8

        $woResp = Invoke-RestMethod -Uri "$BaseUrl/api/work-orders" `
            -Method Post `
            -Headers $headers `
            -ContentType "application/json; charset=utf-8" `
            -Body $woBody `
            -TimeoutSec 30

        if (-not (Test-ApiSuccess $woResp)) {
            Add-Result -Name "8-WorkOrder" -Status "FAIL" -Detail "code=$($woResp.code) message=$($woResp.message)"
            return
        }

        $script:woId = $woResp.data.id
        if ($null -eq $script:woId) {
            # Some responses may nest the ID differently
            $script:woId = $woResp.data.workOrderId
        }
        if ([string]::IsNullOrWhiteSpace([string]$script:woId)) {
            Add-Result -Name "8-WorkOrder" -Status "FAIL" -Detail "No work order ID in response."
            return
        }
        Add-Result -Name "8-WorkOrder" -Status "PASS" -Detail "workOrderId=$($script:woId)"
    } catch {
        Add-Result -Name "8-WorkOrder" -Status "FAIL" -Detail $_.Exception.Message
        return
    }
    if ($script:abort) { return }

    # ── 9. Dashboard statistics ──────────────────────────────────────────────
    try {
        $dashboard = Invoke-RestMethod -Uri "$BaseUrl/api/dashboard" `
            -Headers $headers `
            -TimeoutSec 30

        if (-not (Test-ApiSuccess $dashboard)) {
            Add-Result -Name "9-Dashboard" -Status "FAIL" -Detail "code=$($dashboard.code) message=$($dashboard.message)"
            return
        }

        $data = $dashboard.data
        if ($null -eq $data) {
            Add-Result -Name "9-Dashboard" -Status "FAIL" -Detail "Empty data returned."
            return
        }

        # Report some stats keys if present
        $keys = @()
        if ($data -is [PSCustomObject]) {
            $keys = $data.PSObject.Properties.Name | Select-Object -First 5
        } elseif ($data -is [hashtable]) {
            $keys = $data.Keys | Select-Object -First 5
        }
        $keySummary = if ($keys.Count -gt 0) { ($keys -join ", ") } else { "data present" }
        Add-Result -Name "9-Dashboard" -Status "PASS" -Detail "Keys: $keySummary"
    } catch {
        Add-Result -Name "9-Dashboard" -Status "FAIL" -Detail $_.Exception.Message
        return
    }
    if ($script:abort) { return }

    # ── 10. Quality regression ───────────────────────────────────────────────
    $regressionScript = Join-Path $scriptDir "run-quality-regression.ps1"
    if (-not (Test-Path -LiteralPath $regressionScript)) {
        Add-Result -Name "10-QualityRegression" -Status "SKIP" -Detail "run-quality-regression.ps1 not found in scripts/"
        return
    }

    try {
        Write-Host ""
        Write-Host "  Running quality regression (MinPassRate=$MinPassRate)..."
        Write-Host ""

        $regressionArgs = @(
            "-BaseUrl", $BaseUrl,
            "-MinPassRate", $MinPassRate.ToString([System.Globalization.CultureInfo]::InvariantCulture),
            "-Username", $Username,
            "-Password", $Password
        )

        & $regressionScript @regressionArgs

        if ($LASTEXITCODE -ne 0) {
            Add-Result -Name "10-QualityRegression" -Status "FAIL" `
                -Detail "Script exited with code $LASTEXITCODE (pass_rate < $MinPassRate)"
            return
        }
        Add-Result -Name "10-QualityRegression" -Status "PASS" -Detail "pass_rate >= $MinPassRate"
    } catch {
        $msg = $_.Exception.Message
        if ($msg -match "DASHSCOPE|Qwen|DashScope|provider|模型|通义|embedding|Milvus|Zilliz") {
            if ($RequireModelSuccess) {
                Add-Result -Name "10-QualityRegression" -Status "FAIL" -Detail "Model required: $msg"
            } else {
                Add-Result -Name "10-QualityRegression" -Status "WARN" -Detail "Model/RAG degraded: $msg"
            }
        } else {
            Add-Result -Name "10-QualityRegression" -Status "FAIL" -Detail $msg
        }
    }
}

# ── execute ──────────────────────────────────────────────────────────────────

Invoke-E2ETest
Write-Summary
