param(
    [string]$BaseUrl,
    [string]$OutputDir,
    [switch]$FailOnRegression,
    [string]$Username = "admin",
    [string]$Password = "123456",
    [string]$CasesFile,
    [double]$MinPassRate = -1,
    [switch]$AllowExternalProviders,
    [switch]$SkipPersist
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
            $values[$pair[0].Trim()] = $pair[1].Trim().Trim('"').Trim("'")
        }
    }
    return $values
}

function Get-ConfigValue {
    param([hashtable]$EnvMap, [string]$Name, [string]$DefaultValue)
    $processValue = [Environment]::GetEnvironmentVariable($Name)
    if (-not [string]::IsNullOrWhiteSpace($processValue)) {
        return $processValue
    }
    if ($EnvMap.ContainsKey($Name) -and -not [string]::IsNullOrWhiteSpace($EnvMap[$Name])) {
        return $EnvMap[$Name]
    }
    return $DefaultValue
}

function Get-PropertyValue {
    param([object]$Value, [string]$Name, [object]$DefaultValue = $null)
    if ($null -eq $Value) {
        return $DefaultValue
    }
    $property = $Value.PSObject.Properties[$Name]
    if ($null -eq $property) {
        return $DefaultValue
    }
    return $property.Value
}

function Get-FirstProperty {
    param([object]$Value, [string[]]$Names, [object]$DefaultValue = $null)
    foreach ($name in $Names) {
        $propertyValue = Get-PropertyValue -Value $Value -Name $name
        if ($null -ne $propertyValue -and -not [string]::IsNullOrWhiteSpace([string]$propertyValue)) {
            return $propertyValue
        }
    }
    return $DefaultValue
}

function Get-StringList {
    param([object]$Value)
    if ($null -eq $Value) {
        return @()
    }
    if ($Value -is [string]) {
        return @($Value.Split(",") | ForEach-Object { $_.Trim() } | Where-Object { -not [string]::IsNullOrWhiteSpace($_) })
    }
    return @($Value | ForEach-Object { [string]$_ } | ForEach-Object { $_.Trim() } | Where-Object { -not [string]::IsNullOrWhiteSpace($_) })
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

function Invoke-JsonUtf8 {
    param(
        [string]$Uri,
        [string]$Method = "GET",
        [hashtable]$Headers,
        [string]$ContentType,
        [string]$Body,
        [int]$TimeoutSec = 30
    )
    $request = [System.Net.WebRequest]::Create($Uri)
    $request.Method = $Method
    $request.Timeout = $TimeoutSec * 1000
    $request.Accept = "application/json"
    if (-not [string]::IsNullOrWhiteSpace($ContentType)) {
        $request.ContentType = $ContentType
    }
    if ($null -ne $Headers) {
        foreach ($key in $Headers.Keys) {
            $request.Headers[[string]$key] = [string]$Headers[$key]
        }
    }
    if (-not [string]::IsNullOrEmpty($Body)) {
        $bytes = [System.Text.Encoding]::UTF8.GetBytes($Body)
        $request.ContentLength = $bytes.Length
        $requestStream = $request.GetRequestStream()
        try {
            $requestStream.Write($bytes, 0, $bytes.Length)
        } finally {
            $requestStream.Dispose()
        }
    }
    try {
        $response = $request.GetResponse()
    } catch [System.Net.WebException] {
        $errorResponse = $_.Exception.Response
        if ($null -ne $errorResponse) {
            $errorText = Read-Utf8ResponseText -Response $errorResponse
            throw "HTTP $([int]$errorResponse.StatusCode) $($errorResponse.StatusDescription): $errorText"
        }
        throw
    }
    try {
        $text = Read-Utf8ResponseText -Response $response
    } finally {
        $response.Dispose()
    }
    if ([string]::IsNullOrWhiteSpace($text)) {
        return $null
    }
    return $text | ConvertFrom-Json
}

function Get-ArrayCount {
    param([object]$Value)
    if ($null -eq $Value) {
        return 0
    }
    return @($Value).Count
}

function Test-TextContains {
    param([string]$Haystack, [string]$Needle)
    if ([string]::IsNullOrWhiteSpace($Needle)) {
        return $true
    }
    if ($null -eq $Haystack) {
        return $false
    }
    return $Haystack.IndexOf($Needle, [System.StringComparison]::OrdinalIgnoreCase) -ge 0
}

function Join-EvidenceText {
    param([object[]]$Evidences)
    $parts = New-Object System.Collections.Generic.List[string]
    foreach ($evidence in @($Evidences)) {
        foreach ($name in @("title", "content", "imageUrl")) {
            $value = Get-PropertyValue -Value $evidence -Name $name
            if ($null -ne $value) {
                $parts.Add([string]$value)
            }
        }
        $sourceLocation = Get-PropertyValue -Value $evidence -Name "sourceLocation"
        foreach ($name in @("fileName", "fileType", "sourceType", "sourceUrl", "viewerUrl", "sectionTitle")) {
            $value = Get-PropertyValue -Value $sourceLocation -Name $name
            if ($null -ne $value) {
                $parts.Add([string]$value)
            }
        }
    }
    return ($parts -join "`n")
}

function Join-ActualAnswer {
    param([object[]]$PrimaryEvidences, [object[]]$FallbackEvidences)
    $parts = New-Object System.Collections.Generic.List[string]
    foreach ($evidence in @($PrimaryEvidences)) {
        $content = Get-PropertyValue -Value $evidence -Name "content"
        if (-not [string]::IsNullOrWhiteSpace([string]$content)) {
            $parts.Add([string]$content)
        }
    }
    if ($parts.Count -eq 0) {
        foreach ($evidence in @($FallbackEvidences)) {
            $content = Get-PropertyValue -Value $evidence -Name "content"
            if (-not [string]::IsNullOrWhiteSpace([string]$content)) {
                $parts.Add([string]$content)
            }
        }
    }
    return ($parts -join "`n`n")
}

function Get-ActualSources {
    param([object[]]$Evidences)
    $sources = New-Object System.Collections.Generic.List[object]
    foreach ($evidence in @($Evidences)) {
        $sourceLocation = Get-PropertyValue -Value $evidence -Name "sourceLocation"
        $sources.Add([pscustomobject]@{
            evidenceType = Get-PropertyValue -Value $evidence -Name "evidenceType"
            documentId = Get-PropertyValue -Value $evidence -Name "documentId"
            chunkId = Get-PropertyValue -Value $evidence -Name "chunkId"
            imageId = Get-PropertyValue -Value $evidence -Name "imageId"
            title = Get-PropertyValue -Value $evidence -Name "title"
            pageNo = Get-PropertyValue -Value $evidence -Name "pageNo"
            score = Get-PropertyValue -Value $evidence -Name "score"
            fileName = Get-PropertyValue -Value $sourceLocation -Name "fileName"
            fileType = Get-PropertyValue -Value $sourceLocation -Name "fileType"
            sourceType = Get-PropertyValue -Value $sourceLocation -Name "sourceType"
            viewerUrl = Get-PropertyValue -Value $sourceLocation -Name "viewerUrl"
        })
    }
    return @($sources.ToArray())
}

function Get-ForbiddenHits {
    param([string]$Haystack, [object]$ForbiddenText)
    $forbiddenTexts = Get-StringList -Value $ForbiddenText
    $hits = @()
    foreach ($text in $forbiddenTexts) {
        if (Test-TextContains -Haystack $Haystack -Needle $text) {
            $hits += $text
        }
    }
    return @($hits)
}

function Match-ExpectedSource {
    param([object]$Expected, [object[]]$Evidences)
    if ($null -eq $Expected) {
        return $true
    }
    if ($Expected -is [string]) {
        foreach ($evidence in @($Evidences)) {
            if (Test-TextContains -Haystack (Join-EvidenceText -Evidences @($evidence)) -Needle ([string]$Expected)) {
                return $true
            }
        }
        return $false
    }

    foreach ($evidence in @($Evidences)) {
        $matched = $true
        foreach ($field in @("documentId", "chunkId", "imageId", "pageNo")) {
            $expectedValue = Get-PropertyValue -Value $Expected -Name $field
            if ($null -ne $expectedValue) {
                $actualValue = Get-PropertyValue -Value $evidence -Name $field
                if ([string]$actualValue -ne [string]$expectedValue) {
                    $matched = $false
                    break
                }
            }
        }
        if ($matched) {
            $titleContains = Get-PropertyValue -Value $Expected -Name "titleContains"
            if ($null -ne $titleContains -and -not (Test-TextContains -Haystack ([string](Get-PropertyValue -Value $evidence -Name "title")) -Needle ([string]$titleContains))) {
                $matched = $false
            }
        }
        if ($matched) {
            $contentContains = Get-PropertyValue -Value $Expected -Name "contentContains"
            if ($null -ne $contentContains -and -not (Test-TextContains -Haystack ([string](Get-PropertyValue -Value $evidence -Name "content")) -Needle ([string]$contentContains))) {
                $matched = $false
            }
        }
        if ($matched) {
            return $true
        }
    }
    return $false
}

function Get-CasesFromResponse {
    param([object]$Response)
    if ($null -eq $Response) {
        return @()
    }
    $data = Get-PropertyValue -Value $Response -Name "data"
    if ($null -eq $data) {
        $data = $Response
    }
    $cases = Get-PropertyValue -Value $data -Name "cases"
    if ($null -eq $cases) {
        $cases = Get-PropertyValue -Value $data -Name "records"
    }
    if ($null -eq $cases) {
        $cases = Get-PropertyValue -Value $data -Name "list"
    }
    if ($null -eq $cases) {
        $cases = $data
    }
    return @($cases | Where-Object {
        $enabled = Get-PropertyValue -Value $_ -Name "enabled" -DefaultValue $true
        $enabled -ne $false -and [string]$enabled -ne "false"
    })
}

function Get-EvalCases {
    param([string]$BaseUrl, [hashtable]$Headers, [string]$CasesFile)
    if (-not [string]::IsNullOrWhiteSpace($CasesFile) -and (Test-Path -LiteralPath $CasesFile)) {
        $json = Get-Content -LiteralPath $CasesFile -Raw -Encoding UTF8 | ConvertFrom-Json
        return @{ source = (Resolve-Path -LiteralPath $CasesFile).Path; cases = @(Get-CasesFromResponse -Response $json) }
    }

    $candidateUrls = @(
        "$BaseUrl/api/eval/cases/enabled",
        "$BaseUrl/api/eval/cases?enabled=true",
        "$BaseUrl/api/eval-cases?enabled=true"
    )
    foreach ($url in $candidateUrls) {
        try {
            $response = Invoke-JsonUtf8 -Uri $url -Method Get -Headers $Headers -TimeoutSec 30
            $cases = Get-CasesFromResponse -Response $response
            if (@($cases).Count -gt 0) {
                return @{ source = $url; cases = @($cases) }
            }
        } catch {
            # EvalCaseService endpoints are optional in this MVP snapshot.
        }
    }
    throw "No enabled eval cases found from API and no local cases file exists: $CasesFile"
}

function Assert-OfflineProviders {
    param([hashtable]$EnvMap, [switch]$AllowExternalProviders)
    $defaultProvider = Get-ConfigValue -EnvMap $EnvMap -Name "AIFIX_AI_DEFAULT_PROVIDER" -DefaultValue "qwen"
    $embeddingProvider = Get-ConfigValue -EnvMap $EnvMap -Name "AIFIX_AI_EMBEDDING_PROVIDER" -DefaultValue $defaultProvider
    $rerankProvider = Get-ConfigValue -EnvMap $EnvMap -Name "AIFIX_AI_RERANK_PROVIDER" -DefaultValue $defaultProvider
    $chatProvider = Get-ConfigValue -EnvMap $EnvMap -Name "AIFIX_AI_CHAT_PROVIDER" -DefaultValue $defaultProvider
    $rerankModel = Get-ConfigValue -EnvMap $EnvMap -Name "QWEN_RERANK_MODEL" -DefaultValue "qwen3-rerank"
    $summary = @{
        defaultProvider = $defaultProvider
        chatProvider = $chatProvider
        embeddingProvider = $embeddingProvider
        rerankProvider = $rerankProvider
        rerankModel = $rerankModel
        allowExternalProviders = [bool]$AllowExternalProviders
    }
    if (-not $AllowExternalProviders) {
        $unsafe = @()
        if ($embeddingProvider -notin @("none", "local", "local-hash")) {
            $unsafe += "AIFIX_AI_EMBEDDING_PROVIDER=$embeddingProvider"
        }
        if ($rerankProvider -notin @("none", "local", "local-lexical")) {
            $unsafe += "AIFIX_AI_RERANK_PROVIDER=$rerankProvider"
        }
        if ($unsafe.Count -gt 0) {
            throw "Quality regression refused to run because it may call external AI providers: $($unsafe -join ', '). Use local embedding/rerank providers before starting the backend, or pass -AllowExternalProviders intentionally."
        }
    }
    return $summary
}

function Invoke-HybridCase {
    param([string]$BaseUrl, [hashtable]$Headers, [object]$Case)
    $query = [string](Get-FirstProperty -Value $Case -Names @("query", "text", "question"))
    if ([string]::IsNullOrWhiteSpace($query)) {
        throw "eval case is missing query/text/question"
    }
    $body = @{
        text = $query
        deviceModel = Get-PropertyValue -Value $Case -Name "deviceModel"
        documentId = Get-PropertyValue -Value $Case -Name "documentId"
        fileType = Get-PropertyValue -Value $Case -Name "fileType"
        sourceType = Get-PropertyValue -Value $Case -Name "sourceType"
        topK = Get-PropertyValue -Value $Case -Name "topK" -DefaultValue 5
        imageTopK = Get-PropertyValue -Value $Case -Name "imageTopK" -DefaultValue 3
    }
    $bodyJson = $body | ConvertTo-Json -Depth 8
    return Invoke-JsonUtf8 `
        -Uri "$BaseUrl/api/knowledge/search/hybrid" `
        -Method Post `
        -Headers $Headers `
        -ContentType "application/json; charset=utf-8" `
        -Body $bodyJson `
        -TimeoutSec 120
}

function Measure-CaseResult {
    param([object]$Case, [object]$Response, [int]$LatencyMs, [string]$FailureReason)
    $id = [string](Get-FirstProperty -Value $Case -Names @("id", "caseId", "name") -DefaultValue "case")
    $title = [string](Get-FirstProperty -Value $Case -Names @("title", "name") -DefaultValue $id)
    $query = [string](Get-FirstProperty -Value $Case -Names @("query", "text", "question") -DefaultValue "")
    $minKeywordCoverage = [double](Get-PropertyValue -Value $Case -Name "minKeywordCoverage" -DefaultValue 0.5)
    $minCitationCoverage = [double](Get-PropertyValue -Value $Case -Name "minCitationCoverage" -DefaultValue 0.5)
    $expectNoEvidenceRaw = Get-PropertyValue -Value $Case -Name "expectNoEvidence" -DefaultValue $false
    $expectNoEvidence = $expectNoEvidenceRaw -eq $true -or [string]$expectNoEvidenceRaw -eq "true"
    $apiCode = Get-PropertyValue -Value $Response -Name "code"
    $responseOk = $null -ne $Response -and $apiCode -eq 200
    $data = Get-PropertyValue -Value $Response -Name "data"
    $textEvidences = @((Get-PropertyValue -Value $data -Name "textEvidences") | Where-Object { $null -ne $_ })
    $imageEvidences = @((Get-PropertyValue -Value $data -Name "imageEvidences") | Where-Object { $null -ne $_ })
    $mergedEvidences = @((Get-PropertyValue -Value $data -Name "mergedEvidences") | Where-Object { $null -ne $_ })
    $allEvidences = @($mergedEvidences + $textEvidences + $imageEvidences)
    $haystack = Join-EvidenceText -Evidences $allEvidences
    $actualAnswer = Join-ActualAnswer -PrimaryEvidences $mergedEvidences -FallbackEvidences $allEvidences
    $evaluationText = "$actualAnswer`n$haystack"
    $actualSources = Get-ActualSources -Evidences $allEvidences
    $expectedKeywords = @(Get-StringList -Value (Get-FirstProperty -Value $Case -Names @("expectedKeywords", "keywords")))
    $foundKeywords = @()
    $missingKeywords = @()
    foreach ($keyword in $expectedKeywords) {
        if (Test-TextContains -Haystack $evaluationText -Needle $keyword) {
            $foundKeywords += $keyword
        } else {
            $missingKeywords += $keyword
        }
    }
    $keywordCoverage = if ($expectedKeywords.Count -eq 0) { 1.0 } else { $foundKeywords.Count / [double]$expectedKeywords.Count }
    $expectedCitationsRaw = Get-FirstProperty -Value $Case -Names @("expectedCitations", "expectedSources", "requiredSources")
    $expectedCitations = @()
    if ($null -ne $expectedCitationsRaw) {
        $expectedCitations = @($expectedCitationsRaw)
    }
    $foundCitations = New-Object System.Collections.Generic.List[object]
    $missingCitations = New-Object System.Collections.Generic.List[object]
    foreach ($expected in $expectedCitations) {
        if (Match-ExpectedSource -Expected $expected -Evidences $allEvidences) {
            $foundCitations.Add($expected)
        } else {
            $missingCitations.Add($expected)
        }
    }
    $citationCoverage = if ($expectedCitations.Count -eq 0) { 1.0 } else { $foundCitations.Count / [double]$expectedCitations.Count }
    $forbiddenHits = @(Get-ForbiddenHits -Haystack $evaluationText -ForbiddenText (Get-FirstProperty -Value $Case -Names @("forbiddenTexts", "forbiddenText")))
    $evidenceCount = (Get-ArrayCount -Value $mergedEvidences) + (Get-ArrayCount -Value $textEvidences) + (Get-ArrayCount -Value $imageEvidences)
    $noEvidencePassed = -not $expectNoEvidence -or $evidenceCount -eq 0
    $answerNonEmptyPassed = $expectNoEvidence -or -not [string]::IsNullOrWhiteSpace($actualAnswer)
    $expectedKeywordHitPassed = $keywordCoverage -ge $minKeywordCoverage
    $sourceHitPassed = $citationCoverage -ge $minCitationCoverage
    $noForbiddenTextPassed = $forbiddenHits.Count -eq 0
    $answerNonEmptyScore = if ($answerNonEmptyPassed) { 1.0 } else { 0.0 }
    $noForbiddenTextScore = if ($noForbiddenTextPassed) { 1.0 } else { 0.0 }
    $noEvidenceScore = if ($noEvidencePassed) { 1.0 } else { 0.0 }
    $scores = [pscustomobject]@{
        answer_non_empty = [pscustomobject]@{
            passed = [bool]$answerNonEmptyPassed
            score = $answerNonEmptyScore
        }
        expected_keyword_hit = [pscustomobject]@{
            passed = [bool]$expectedKeywordHitPassed
            score = [math]::Round($keywordCoverage, 4)
            threshold = $minKeywordCoverage
            found = @($foundKeywords)
            missing = @($missingKeywords)
        }
        source_hit = [pscustomobject]@{
            passed = [bool]$sourceHitPassed
            score = [math]::Round($citationCoverage, 4)
            threshold = $minCitationCoverage
            missing = @($missingCitations.ToArray())
        }
        no_forbidden_text = [pscustomobject]@{
            passed = [bool]$noForbiddenTextPassed
            score = $noForbiddenTextScore
            forbiddenHits = @($forbiddenHits)
        }
        no_evidence_expected = [pscustomobject]@{
            passed = [bool]$noEvidencePassed
            score = $noEvidenceScore
            expected = [bool]$expectNoEvidence
            evidenceCount = $evidenceCount
        }
    }
    $failedMetrics = @()
    if (-not $answerNonEmptyPassed) {
        $failedMetrics += "answer_non_empty"
    }
    if (-not $expectedKeywordHitPassed) {
        $failedMetrics += "expected_keyword_hit"
    }
    if (-not $sourceHitPassed) {
        $failedMetrics += "source_hit"
    }
    if (-not $noForbiddenTextPassed) {
        $failedMetrics += "no_forbidden_text"
    }
    if (-not $noEvidencePassed) {
        $failedMetrics += "no_evidence_expected"
    }
    $failure = $FailureReason
    if ([string]::IsNullOrWhiteSpace($failure)) {
        if (-not $responseOk) {
            $failure = "API response code was not 200"
        } elseif ($failedMetrics.Count -gt 0) {
            $failure = "caseId=$id failed metrics: $($failedMetrics -join ', ')"
        }
    }
    return [pscustomobject]@{
        id = $id
        caseId = $id
        title = $title
        query = $query
        deviceModel = Get-PropertyValue -Value $Case -Name "deviceModel"
        responseOk = [bool]$responseOk
        passed = [string]::IsNullOrWhiteSpace($failure)
        latencyMs = $LatencyMs
        keywordCoverage = [math]::Round($keywordCoverage, 4)
        foundKeywords = @($foundKeywords)
        missingKeywords = @($missingKeywords)
        citationCoverage = [math]::Round($citationCoverage, 4)
        missingCitations = @($missingCitations.ToArray())
        textEvidenceCount = Get-ArrayCount -Value $textEvidences
        imageEvidenceCount = Get-ArrayCount -Value $imageEvidences
        mergedEvidenceCount = Get-ArrayCount -Value $mergedEvidences
        failureReason = $failure
        actual_answer = $actualAnswer
        actual_sources_json = @($actualSources)
        scores_json = $scores
        failure_reason = $failure
    }
}

function Get-Average {
    param([object[]]$Values, [string]$PropertyName)
    if ($Values.Count -eq 0) {
        return 0.0
    }
    $sum = 0.0
    foreach ($value in $Values) {
        $sum += [double](Get-PropertyValue -Value $value -Name $PropertyName -DefaultValue 0.0)
    }
    return [math]::Round($sum / [double]$Values.Count, 4)
}

function Find-BaselineReport {
    param([string]$OutputDir, [string]$CurrentJsonPath)
    if (-not (Test-Path -LiteralPath $OutputDir)) {
        return $null
    }
    $currentFullPath = if (Test-Path -LiteralPath $CurrentJsonPath) { (Resolve-Path -LiteralPath $CurrentJsonPath).Path } else { $CurrentJsonPath }
    $reports = Get-ChildItem -LiteralPath $OutputDir -Filter "quality-regression-*.json" -File |
        Where-Object { $_.FullName -ne $currentFullPath } |
        Sort-Object LastWriteTimeUtc -Descending
    if (@($reports).Count -eq 0) {
        return $null
    }
    return $reports[0].FullName
}

function New-MarkdownReport {
    param([object]$Report)
    $lines = New-Object System.Collections.Generic.List[string]
    $lines.Add("# Chat RAG Quality Regression")
    $lines.Add("")
    $lines.Add("- Generated at: $($Report.generatedAt)")
    $lines.Add("- Base URL: $($Report.baseUrl)")
    $lines.Add("- Case source: $($Report.caseSource)")
    $lines.Add("- Result: $($Report.status)")
    $lines.Add("- Min pass rate: $($Report.thresholds.minPassRate)")
    $lines.Add("- Provider mode: embedding=$($Report.providerSafety.embeddingProvider), rerank=$($Report.providerSafety.rerankProvider), rerankModel=$($Report.providerSafety.rerankModel)")
    $lines.Add("")
    $lines.Add("## Summary")
    $lines.Add("")
    $lines.Add("| Metric | Value |")
    $lines.Add("| --- | ---: |")
    $lines.Add("| Total cases | $($Report.summary.totalCases) |")
    $lines.Add("| Passed cases | $($Report.summary.passedCases) |")
    $lines.Add("| Failed cases | $($Report.summary.failedCases) |")
    $lines.Add("| Pass rate | $($Report.summary.pass_rate) |")
    $lines.Add("| Response success rate | $($Report.summary.responseSuccessRate) |")
    $lines.Add("| Average keyword coverage | $($Report.summary.averageKeywordCoverage) |")
    $lines.Add("| Average citation coverage | $($Report.summary.averageCitationCoverage) |")
    $lines.Add("")
    $lines.Add("## Cases")
    $lines.Add("")
    $lines.Add("| ID | Result | Keywords | Citations | Evidence | Latency | Failure |")
    $lines.Add("| --- | --- | ---: | ---: | ---: | ---: | --- |")
    foreach ($case in @($Report.cases)) {
        $result = if ($case.passed) { "PASS" } else { "FAIL" }
        $failure = if ([string]::IsNullOrWhiteSpace($case.failureReason)) { "" } else { $case.failureReason.Replace("|", "/") }
        $lines.Add("| $($case.id) | $result | $($case.keywordCoverage) | $($case.citationCoverage) | $($case.mergedEvidenceCount) | $($case.latencyMs)ms | $failure |")
    }
    $failures = @($Report.failures)
    if ($failures.Count -gt 0) {
        $lines.Add("")
        $lines.Add("## Failures")
        $lines.Add("")
        foreach ($failedCase in $failures) {
            $failureCaseId = [string](Get-FirstProperty -Value $failedCase -Names @("caseId", "id") -DefaultValue "case")
            $failureReason = [string](Get-PropertyValue -Value $failedCase -Name "failureReason" -DefaultValue "")
            $lines.Add("- ``$failureCaseId``: $failureReason")
        }
    }
    if ($null -ne $Report.baselineComparison) {
        $lines.Add("")
        $lines.Add("## Baseline Comparison")
        $lines.Add("")
        $lines.Add("- Baseline file: $($Report.baselineComparison.baselineFile)")
        $lines.Add("- Regression detected: $($Report.baselineComparison.regressionDetected)")
        $notesText = [string]($Report.baselineComparison.notes -join "; ")
        if ([string]::IsNullOrWhiteSpace($notesText)) {
            $notesText = "none"
        }
        $lines.Add("- Notes: $notesText")
    }
    return ($lines -join "`n")
}

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendRoot = Split-Path -Parent $scriptDir
$envFile = Join-Path $backendRoot ".env"
$envLocalFile = Join-Path $backendRoot ".env.local"
$effectiveEnvFile = if (Test-Path -LiteralPath $envLocalFile) { $envLocalFile } else { $envFile }
$envMap = Get-EnvMap -EnvFile $effectiveEnvFile
if ($MinPassRate -lt 0) {
    $MinPassRate = [double](Get-ConfigValue -EnvMap $envMap -Name "MIN_PASS_RATE" -DefaultValue "0.8")
}
if ($MinPassRate -lt 0 -or $MinPassRate -gt 1) {
    throw "MIN_PASS_RATE must be between 0 and 1. Actual value: $MinPassRate"
}

if ([string]::IsNullOrWhiteSpace($BaseUrl)) {
    $backendPort = Get-ConfigValue -EnvMap $envMap -Name "BACKEND_PORT" -DefaultValue "8080"
    $BaseUrl = "http://localhost:$backendPort"
}
$BaseUrl = $BaseUrl.TrimEnd("/")

if ([string]::IsNullOrWhiteSpace($OutputDir)) {
    $OutputDir = Join-Path $backendRoot "quality-reports"
}
if ([string]::IsNullOrWhiteSpace($CasesFile)) {
    $CasesFile = Join-Path $scriptDir "eval_cases.sample.json"
}

$providerSafety = Assert-OfflineProviders -EnvMap $envMap -AllowExternalProviders:$AllowExternalProviders
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null

Write-Host "Quality regression target: $BaseUrl"
Write-Host "Report output: $OutputDir"
Write-Host "Min pass rate: $MinPassRate"
Write-Host "Provider mode: embedding=$($providerSafety.embeddingProvider), rerank=$($providerSafety.rerankProvider), rerankModel=$($providerSafety.rerankModel)"

try {
    $health = Invoke-JsonUtf8 -Uri "$BaseUrl/api/health" -Method Get -TimeoutSec 15
    if ($health.code -ne 200) {
        throw "health returned code $($health.code)"
    }
} catch {
    throw "Backend is not reachable at $BaseUrl/api/health. Start the minimal system first, for example from repo root: .\start.ps1 -Minimal"
}
Write-Host "Health OK"

$loginBody = @{ username = $Username; password = $Password } | ConvertTo-Json
$login = Invoke-JsonUtf8 -Uri "$BaseUrl/api/auth/login" `
    -Method Post `
    -ContentType "application/json; charset=utf-8" `
    -Body $loginBody `
    -TimeoutSec 30

if ($null -eq $login -or $login.code -ne 200 -or [string]::IsNullOrWhiteSpace([string]$login.data.token)) {
    throw "login failed: empty JWT token or non-200 response."
}

$headers = @{ Authorization = "Bearer $($login.data.token)" }
Write-Host "JWT login OK for user: $Username"

$caseLoad = Get-EvalCases -BaseUrl $BaseUrl -Headers $headers -CasesFile $CasesFile
$cases = @($caseLoad.cases)
if ($cases.Count -eq 0) {
    throw "No enabled eval cases loaded."
}
Write-Host "Loaded eval cases: $($cases.Count) from $($caseLoad.source)"

$caseResults = New-Object System.Collections.Generic.List[object]
$index = 0
foreach ($case in $cases) {
    $index++
    $caseId = [string](Get-FirstProperty -Value $case -Names @("id", "caseId", "name") -DefaultValue "case-$index")
    Write-Host "Running case $index/$($cases.Count): $caseId"
    $stopwatch = [System.Diagnostics.Stopwatch]::StartNew()
    $response = $null
    $failure = $null
    try {
        $response = Invoke-HybridCase -BaseUrl $BaseUrl -Headers $headers -Case $case
    } catch {
        $failure = $_.Exception.Message
    } finally {
        $stopwatch.Stop()
    }
    $caseResults.Add((Measure-CaseResult -Case $case -Response $response -LatencyMs ([int]$stopwatch.ElapsedMilliseconds) -FailureReason $failure))
}

$caseResultsArray = @($caseResults.ToArray())
$totalCases = $caseResults.Count
$responseOkCases = @($caseResultsArray | Where-Object { $_.responseOk }).Count
$passedCases = @($caseResultsArray | Where-Object { $_.passed }).Count
$failedCases = $totalCases - $passedCases
$passRate = if ($totalCases -eq 0) { 0.0 } else { [math]::Round($passedCases / [double]$totalCases, 4) }
$runStatus = if ($passRate -ge $MinPassRate) { "PASS" } else { "FAIL" }
$responseSuccessRate = if ($totalCases -eq 0) { 0.0 } else { [math]::Round($responseOkCases / [double]$totalCases, 4) }
$averageKeywordCoverage = Get-Average -Values $caseResultsArray -PropertyName "keywordCoverage"
$averageCitationCoverage = Get-Average -Values $caseResultsArray -PropertyName "citationCoverage"
$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$jsonPath = Join-Path $OutputDir "quality-regression-$timestamp.json"
$mdPath = Join-Path $OutputDir "quality-regression-$timestamp.md"
$baselineComparison = $null
$baselineFile = Find-BaselineReport -OutputDir $OutputDir -CurrentJsonPath $jsonPath

if ($null -ne $baselineFile) {
    try {
        $baseline = Get-Content -LiteralPath $baselineFile -Raw -Encoding UTF8 | ConvertFrom-Json
        $notes = New-Object System.Collections.Generic.List[string]
        if ($responseSuccessRate -lt [double]$baseline.summary.responseSuccessRate) {
            $notes.Add("responseSuccessRate dropped from $($baseline.summary.responseSuccessRate) to $responseSuccessRate")
        }
        if ($averageKeywordCoverage -lt [double]$baseline.summary.averageKeywordCoverage) {
            $notes.Add("averageKeywordCoverage dropped from $($baseline.summary.averageKeywordCoverage) to $averageKeywordCoverage")
        }
        if ($averageCitationCoverage -lt [double]$baseline.summary.averageCitationCoverage) {
            $notes.Add("averageCitationCoverage dropped from $($baseline.summary.averageCitationCoverage) to $averageCitationCoverage")
        }
        $baselineComparison = [pscustomobject]@{ baselineFile = $baselineFile; regressionDetected = $notes.Count -gt 0; notes = @($notes.ToArray()) }
    } catch {
        $baselineComparison = [pscustomobject]@{ baselineFile = $baselineFile; regressionDetected = $false; notes = @("baseline could not be parsed: $($_.Exception.Message)") }
    }
}

$report = [pscustomobject]@{
    runId = "quality-regression-$timestamp"
    generatedAt = (Get-Date).ToString("o")
    baseUrl = $BaseUrl
    caseSource = $caseLoad.source
    providerSafety = $providerSafety
    status = $runStatus
    thresholds = [pscustomobject]@{ minPassRate = $MinPassRate; defaultMinKeywordCoverage = 0.5; defaultMinCitationCoverage = 0.5 }
    summary = [pscustomobject]@{
        total = $totalCases
        passed = $passedCases
        failed = $failedCases
        pass_rate = $passRate
        status = $runStatus
        totalCases = $totalCases
        passedCases = $passedCases
        responseOkCases = $responseOkCases
        responseSuccessRate = $responseSuccessRate
        averageKeywordCoverage = $averageKeywordCoverage
        averageCitationCoverage = $averageCitationCoverage
        failedCases = $failedCases
    }
    cases = @($caseResultsArray)
    failures = @($caseResultsArray | Where-Object { -not $_.passed })
    baselineComparison = $baselineComparison
    reportJsonPath = $jsonPath
    reportMdPath = $mdPath
}

$report | ConvertTo-Json -Depth 16 | Set-Content -LiteralPath $jsonPath -Encoding UTF8
New-MarkdownReport -Report $report | Set-Content -LiteralPath $mdPath -Encoding UTF8

if (-not $SkipPersist) {
    $persistCases = @($caseResultsArray | ForEach-Object {
        [pscustomobject]@{
            caseId = $_.caseId
            title = $_.title
            queryText = $_.query
            responseOk = $_.responseOk
            passed = $_.passed
            latencyMs = $_.latencyMs
            keywordCoverage = $_.keywordCoverage
            citationCoverage = $_.citationCoverage
            actualAnswer = $_.actual_answer
            actualSources = $_.actual_sources_json
            scores = $_.scores_json
            failureReason = $_.failureReason
        }
    })
    $persistPayload = [pscustomobject]@{
        runId = $report.runId
        status = $report.status
        caseSource = $report.caseSource
        generatedAt = $report.generatedAt
        thresholds = $report.thresholds
        summary = [pscustomobject]@{
            total = $report.summary.total
            passed = $report.summary.passed
            failed = $report.summary.failed
            passRate = $report.summary.pass_rate
            responseOkCases = $report.summary.responseOkCases
            responseSuccessRate = $report.summary.responseSuccessRate
            averageKeywordCoverage = $report.summary.averageKeywordCoverage
            averageCitationCoverage = $report.summary.averageCitationCoverage
        }
        reportJsonPath = $report.reportJsonPath
        reportMdPath = $report.reportMdPath
        failureReason = $null
        cases = $persistCases
    }
    $persistResponse = Invoke-JsonUtf8 `
        -Uri "$BaseUrl/api/eval/runs" `
        -Method Post `
        -Headers $headers `
        -ContentType "application/json; charset=utf-8" `
        -Body ($persistPayload | ConvertTo-Json -Depth 16) `
        -TimeoutSec 60
    if ($persistResponse.code -ne 200 -or [string]::IsNullOrWhiteSpace([string]$persistResponse.data.runId)) {
        throw "Quality regression report persistence failed: /api/eval/runs returned an invalid response."
    }
    Write-Host "Persisted run: $($persistResponse.data.runId)"
}

Write-Host ""
Write-Host "Quality regression completed."
Write-Host "JSON report: $jsonPath"
Write-Host "Markdown report: $mdPath"
Write-Host "Summary: status=$runStatus total=$totalCases passed=$passedCases failed=$failedCases passRate=$passRate minPassRate=$MinPassRate responseSuccessRate=$responseSuccessRate keywordCoverage=$averageKeywordCoverage citationCoverage=$averageCitationCoverage"

if ($passRate -lt $MinPassRate) {
    throw "Quality regression failed: pass_rate=$passRate is below MIN_PASS_RATE=$MinPassRate. See report: $mdPath"
}

if ($FailOnRegression) {
    $hasRegression = $false
    if ($failedCases -gt 0) {
        $hasRegression = $true
    }
    if ($null -ne $baselineComparison -and $baselineComparison.regressionDetected) {
        $hasRegression = $true
    }
    if ($hasRegression) {
        throw "Quality regression failed. See report: $mdPath"
    }
}
