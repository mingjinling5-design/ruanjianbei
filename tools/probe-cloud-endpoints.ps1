param(
    [string[]]$Urls = @(
        "http://***REMOVED***/",
        "https://***REMOVED***/",
        "http://***REMOVED***:5173/",
        "http://***REMOVED***:8080/api/health",
        "http://***REMOVED***/api/health",
        "http://***REMOVED***/aifix/",
        "http://***REMOVED***/proxy/5173/",
        "http://***REMOVED***/proxy/8080/api/health"
    ),
    [string]$OutDir = "tools/out",
    [int]$TimeoutSec = 10
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

function Test-AifixSignal {
    param([string]$Content)

    if ([string]::IsNullOrWhiteSpace($Content)) {
        return "none"
    }

    $signals = @(
        "Aifix",
        "aifix",
        "api/health",
        "ai-knowledge",
        "workbench",
        "maintenance"
    )

    foreach ($signal in $signals) {
        if ($Content.IndexOf($signal, [StringComparison]::OrdinalIgnoreCase) -ge 0) {
            return $signal
        }
    }

    if ($Content.Contains("CodexProxy")) {
        return "not-aifix:CodexProxy"
    }

    return "none"
}

function Invoke-Probe {
    param([string]$Url)

    $startedAt = Get-Date
    try {
        $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec $TimeoutSec
        $content = [string]$response.Content
        $sample = if ($content.Length -gt 240) { $content.Substring(0, 240) } else { $content }
        [PSCustomObject]@{
            url         = $Url
            status      = [int]$response.StatusCode
            ok          = $true
            aifixSignal = Test-AifixSignal -Content $content
            bytes       = [System.Text.Encoding]::UTF8.GetByteCount($content)
            sample      = $sample
            error       = $null
            probedAt    = $startedAt.ToString("yyyy-MM-dd HH:mm:ss")
        }
    } catch {
        $statusCode = $null
        if ($_.Exception.Response) {
            $statusCode = [int]$_.Exception.Response.StatusCode
        }
        [PSCustomObject]@{
            url         = $Url
            status      = $statusCode
            ok          = $false
            aifixSignal = "none"
            bytes       = 0
            sample      = ""
            error       = $_.Exception.Message
            probedAt    = $startedAt.ToString("yyyy-MM-dd HH:mm:ss")
        }
    }
}

$resolvedOutDir = Join-Path (Get-Location) $OutDir
New-Item -ItemType Directory -Path $resolvedOutDir -Force | Out-Null

$results = @()
foreach ($url in $Urls) {
    $row = Invoke-Probe -Url $url
    $results += $row
    $statusText = if ($null -eq $row.status) { "error" } else { [string]$row.status }
    Write-Host "$($row.url) status=$statusText signal=$($row.aifixSignal)"
}

$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$jsonPath = Join-Path $resolvedOutDir "cloud-endpoint-probe-$timestamp.json"
$mdPath = Join-Path $resolvedOutDir "cloud-endpoint-probe-$timestamp.md"

$payload = [PSCustomObject]@{
    generatedAt = (Get-Date).ToString("yyyy-MM-dd HH:mm:ss")
    urls        = $Urls
    results     = $results
}
$payload | ConvertTo-Json -Depth 8 | Set-Content -Path $jsonPath -Encoding UTF8

$aifixHits = @($results | Where-Object { $_.aifixSignal -notin @("none", "not-aifix:CodexProxy") })
$codexProxyHits = @($results | Where-Object { $_.aifixSignal -eq "not-aifix:CodexProxy" })
$available = @($results | Where-Object { $_.ok })

$lines = @()
$lines += "# Cloud Endpoint Probe Report"
$lines += ""
$lines += "- Generated at: $((Get-Date).ToString("yyyy-MM-dd HH:mm:ss"))"
$lines += "- Probed URLs: $($results.Count)"
$lines += "- HTTP reachable: $($available.Count)"
$lines += "- Aifix signals: $($aifixHits.Count)"
$lines += "- Non-project CodexProxy signals: $($codexProxyHits.Count)"
$lines += ""
$lines += "| URL | Status | Signal | Conclusion |"
$lines += "|---|---:|---|---|"
foreach ($row in $results) {
    $statusText = if ($null -eq $row.status) { "error" } else { [string]$row.status }
    $conclusion = if ($row.aifixSignal -eq "not-aifix:CodexProxy") {
        "Reachable but not this project"
    } elseif ($row.aifixSignal -ne "none") {
        "Possible Aifix entry"
    } elseif ($row.ok) {
        "Reachable but no Aifix signal"
    } else {
        "Not reachable"
    }
    $lines += "| $($row.url) | $statusText | $($row.aifixSignal) | $conclusion |"
}
$lines += ""
$lines += "## Conclusion"
if ($aifixHits.Count -gt 0) {
    $lines += "Possible Aifix cloud entry found. Run tools/remote-workbench-smoke.ps1 against the backend URL."
} else {
    $lines += "No usable Aifix cloud entry was found. This is not valid evidence for cloud pass."
}

$lines | Set-Content -Path $mdPath -Encoding UTF8

Write-Host "json_report=$jsonPath"
Write-Host "markdown_report=$mdPath"

if ($aifixHits.Count -eq 0) {
    exit 2
}
