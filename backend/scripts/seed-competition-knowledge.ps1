param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$Username = "admin",
    [string]$Password = "123456",
    [string]$KnowledgeDir,
    [int]$TimeoutSec = 600
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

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
        [string]$Body,
        [int]$RequestTimeoutSec = 120
    )
    $request = [System.Net.WebRequest]::Create($Uri)
    $request.Method = $Method
    $request.Timeout = $RequestTimeoutSec * 1000
    $request.Accept = "application/json"
    if ($null -ne $Headers) {
        foreach ($key in $Headers.Keys) {
            $request.Headers[$key] = [string]$Headers[$key]
        }
    }
    if (-not [string]::IsNullOrWhiteSpace($Body)) {
        $request.ContentType = "application/json; charset=utf-8"
        $bytes = [System.Text.Encoding]::UTF8.GetBytes($Body)
        $request.ContentLength = $bytes.Length
        $stream = $request.GetRequestStream()
        try {
            $stream.Write($bytes, 0, $bytes.Length)
        } finally {
            $stream.Dispose()
        }
    }
    try {
        $response = $request.GetResponse()
        try {
            $text = Read-Utf8ResponseText -Response $response
            if ([string]::IsNullOrWhiteSpace($text)) {
                return $null
            }
            return $text | ConvertFrom-Json
        } finally {
            $response.Dispose()
        }
    } catch [System.Net.WebException] {
        $details = ""
        if ($null -ne $_.Exception.Response) {
            $details = Read-Utf8ResponseText -Response $_.Exception.Response
        }
        throw "Request failed: $Method $Uri. $details"
    }
}

function Invoke-MultipartUpload {
    param(
        [string]$CurlPath,
        [string]$Uri,
        [string]$Token,
        [string]$Title,
        [string]$FilePath
    )
    $arguments = @(
        "--silent",
        "--show-error",
        "--request", "POST",
        "--header", "Authorization: Bearer $Token",
        "--form", "title=$Title",
        "--form", "sourceType=COMPETITION_SEED",
        "--form", "file=@$FilePath;type=text/markdown;charset=utf-8",
        $Uri
    )
    $output = & $CurlPath @arguments
    if ($LASTEXITCODE -ne 0) {
        throw "Knowledge upload failed for $FilePath (curl exit code $LASTEXITCODE)."
    }
    $text = @($output) -join "`n"
    if ([string]::IsNullOrWhiteSpace($text)) {
        throw "Knowledge upload returned an empty response for $FilePath."
    }
    try {
        return $text | ConvertFrom-Json
    } catch {
        throw "Knowledge upload returned invalid JSON for $FilePath."
    }
}

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
if ([string]::IsNullOrWhiteSpace($KnowledgeDir)) {
    $KnowledgeDir = Join-Path $scriptDir "demo-knowledge"
}
if (-not (Test-Path -LiteralPath $KnowledgeDir -PathType Container)) {
    throw "Knowledge directory does not exist: $KnowledgeDir"
}

$files = @(Get-ChildItem -LiteralPath $KnowledgeDir -Filter "*.md" -File | Sort-Object Name)
if ($files.Count -eq 0) {
    throw "No Markdown knowledge files found in: $KnowledgeDir"
}

$BaseUrl = $BaseUrl.TrimEnd("/")
$curl = (Get-Command curl.exe -ErrorAction Stop).Source

Write-Host "Competition knowledge target: $BaseUrl"
Write-Host "Knowledge directory: $KnowledgeDir"
Write-Host "Knowledge files: $($files.Count)"

$loginBody = @{ username = $Username; password = $Password } | ConvertTo-Json
$login = Invoke-JsonUtf8 -Uri "$BaseUrl/api/auth/login" -Method "POST" -Body $loginBody -RequestTimeoutSec 30
if ($null -eq $login -or $login.code -ne 200 -or [string]::IsNullOrWhiteSpace([string]$login.data.token)) {
    throw "Administrator login failed."
}
$token = [string]$login.data.token
$headers = @{ Authorization = "Bearer $token" }
Write-Host "Administrator login succeeded for: $Username"

$documentIds = New-Object System.Collections.Generic.List[long]
foreach ($file in $files) {
    $title = [System.IO.Path]::GetFileNameWithoutExtension($file.Name)
    Write-Host "Uploading: $title"
    $upload = Invoke-MultipartUpload `
        -CurlPath $curl `
        -Uri "$BaseUrl/api/knowledge/documents" `
        -Token $token `
        -Title $title `
        -FilePath $file.FullName
    if ($null -eq $upload -or $upload.code -ne 200 -or $null -eq $upload.data.id) {
        throw "Knowledge upload returned an invalid response for $($file.Name)."
    }

    $documentId = [long]$upload.data.id
    $documentIds.Add($documentId)
    if ([string]$upload.data.reviewStatus -ne "APPROVED") {
        $remark = [uri]::EscapeDataString("竞赛知识基线自动导入")
        $approved = Invoke-JsonUtf8 `
            -Uri "$BaseUrl/api/knowledge/documents/$documentId/approve?remark=$remark" `
            -Method "POST" `
            -Headers $headers
        if ($null -eq $approved -or $approved.code -ne 200 -or [string]$approved.data.reviewStatus -ne "APPROVED") {
            throw "Knowledge approval failed for document $documentId."
        }
    }
    Write-Host "Document ready for indexing: id=$documentId title=$title"
}

$deadline = (Get-Date).AddSeconds($TimeoutSec)
$completed = @{}
$requeued = @{}
while ((Get-Date) -lt $deadline -and $completed.Count -lt $documentIds.Count) {
    $dispatch = Invoke-JsonUtf8 `
        -Uri "$BaseUrl/api/knowledge/index-tasks/run-pending" `
        -Method "POST" `
        -Headers $headers `
        -RequestTimeoutSec 180
    if ($null -eq $dispatch -or $dispatch.code -ne 200) {
        throw "Pending index task dispatch failed."
    }

    foreach ($documentId in $documentIds) {
        if ($completed.ContainsKey([string]$documentId)) {
            continue
        }
        $detail = Invoke-JsonUtf8 `
            -Uri "$BaseUrl/api/knowledge/documents/$documentId" `
            -Method "GET" `
            -Headers $headers
        if ($null -eq $detail -or $detail.code -ne 200) {
            throw "Knowledge detail query failed for document $documentId."
        }
        $document = $detail.data
        Write-Host "Index state: id=$documentId parse=$($document.parseStatus) vector=$($document.vectorStatus) chunks=$($document.chunkCount)"
        if ([string]$document.parseStatus -eq "PARSED" -and [string]$document.vectorStatus -eq "INDEXED" -and [int]$document.chunkCount -gt 0) {
            $completed[[string]$documentId] = $true
        } elseif ([string]$document.parseStatus -eq "PARSE_FAILED" -or [string]$document.vectorStatus -eq "FAILED") {
            $tasks = Invoke-JsonUtf8 `
                -Uri "$BaseUrl/api/knowledge/index-tasks?documentId=$documentId" `
                -Method "GET" `
                -Headers $headers
            $failedTasks = @($tasks.data | Where-Object { $_.taskStatus -eq "FAILED" })
            $retryableTasks = @($failedTasks | Where-Object { [int]$_.retryCount -lt [int]$_.maxRetry })
            if ($retryableTasks.Count -eq 0) {
                if (-not $requeued.ContainsKey([string]$documentId)) {
                    $errors = @($failedTasks | ForEach-Object { "task=$($_.id) type=$($_.taskType) error=$($_.errorMessage)" })
                    Write-Host "Requeueing document after exhausted task: id=$documentId reason=$($errors -join '; ')"
                    $reindex = Invoke-JsonUtf8 `
                        -Uri "$BaseUrl/api/knowledge/documents/$documentId/reindex" `
                        -Method "POST" `
                        -Headers $headers
                    if ($null -eq $reindex -or $reindex.code -ne 200) {
                        throw "Knowledge reindex request failed for document $documentId."
                    }
                    $requeued[[string]$documentId] = $true
                    continue
                }
                $errors = @($failedTasks | ForEach-Object { "task=$($_.id) type=$($_.taskType) error=$($_.errorMessage)" })
                throw "Knowledge indexing failed after requeue for document $documentId. $($errors -join '; ')"
            }
            foreach ($task in $retryableTasks) {
                Write-Host "Retrying index task: id=$($task.id) type=$($task.taskType) attempt=$([int]$task.retryCount + 1)/$($task.maxRetry)"
                $retry = Invoke-JsonUtf8 `
                    -Uri "$BaseUrl/api/knowledge/index-tasks/$($task.id)/retry" `
                    -Method "POST" `
                    -Headers $headers
                if ($null -eq $retry -or $retry.code -ne 200) {
                    throw "Index task retry request failed for task $($task.id)."
                }
            }
        }
    }

    if ($completed.Count -lt $documentIds.Count) {
        Start-Sleep -Seconds 2
    }
}

if ($completed.Count -ne $documentIds.Count) {
    $pendingIds = @($documentIds | Where-Object { -not $completed.ContainsKey([string]$_) })
    throw "Knowledge indexing timed out after $TimeoutSec seconds. Pending document ids: $($pendingIds -join ', ')"
}

Write-Host ""
Write-Host "Competition knowledge seed completed: documents=$($documentIds.Count), indexed=$($completed.Count)"
Write-Host "Document ids: $($documentIds -join ', ')"
