<#
.SYNOPSIS
    Shared environment-file resolution for local Windows scripts.

.DESCRIPTION
    Local Docker development has one canonical environment file:
    backend/.env. A different file may only be selected explicitly with
    -EnvFile. In particular, backend/.env.local is never selected silently.
#>

function Resolve-AifixEnvFile {
    param(
        [Parameter(Mandatory = $true)]
        [string]$BackendRoot,
        [string]$RequestedPath = ""
    )

    $canonicalPath = Join-Path $BackendRoot ".env"
    $legacyPath = Join-Path $BackendRoot ".env.local"

    if (-not [string]::IsNullOrWhiteSpace($RequestedPath)) {
        $candidate = $RequestedPath
        if (-not [System.IO.Path]::IsPathRooted($candidate)) {
            $repoRoot = Split-Path -Parent $BackendRoot
            $repoCandidate = Join-Path $repoRoot $candidate
            $backendCandidate = Join-Path $BackendRoot $candidate
            if (Test-Path -LiteralPath $repoCandidate) {
                $candidate = $repoCandidate
            } else {
                $candidate = $backendCandidate
            }
        }

        if (-not (Test-Path -LiteralPath $candidate)) {
            throw "Requested environment file was not found: $candidate"
        }

        $resolved = (Resolve-Path -LiteralPath $candidate).Path
        $legacyResolved = Resolve-Path -LiteralPath $legacyPath -ErrorAction SilentlyContinue
        if ($null -ne $legacyResolved -and [string]::Equals($resolved, $legacyResolved.Path, [System.StringComparison]::OrdinalIgnoreCase)) {
            Write-Warning "Explicitly using legacy backend/.env.local. This is a temporary override; backend/.env remains canonical."
        }
        return $resolved
    }

    if (-not (Test-Path -LiteralPath $canonicalPath)) {
        throw "Missing canonical backend environment file: $canonicalPath. Copy backend/.env.example to backend/.env and fill in the required values."
    }

    if (Test-Path -LiteralPath $legacyPath) {
        Write-Warning "Ignoring legacy backend/.env.local. The canonical local/Docker configuration is backend/.env. Remove or archive .env.local after migrating any required values."
    }

    return (Resolve-Path -LiteralPath $canonicalPath).Path
}

function Get-AifixEnvMap {
    param(
        [Parameter(Mandatory = $true)]
        [string]$EnvFile
    )

    $values = @{}
    if (-not (Test-Path -LiteralPath $EnvFile)) {
        return $values
    }

    foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
        if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith("#")) {
            continue
        }

        $pair = $line.Split("=", 2)
        if ($pair.Count -ne 2) {
            continue
        }

        $name = $pair[0].Trim()
        if ($name.StartsWith("export ")) {
            $name = $name.Substring(7).Trim()
        }
        if ([string]::IsNullOrWhiteSpace($name)) {
            continue
        }

        $value = $pair[1].Trim()
        if ($value.Length -ge 2) {
            $first = $value.Substring(0, 1)
            $last = $value.Substring($value.Length - 1, 1)
            if (($first -eq '"' -and $last -eq '"') -or ($first -eq "'" -and $last -eq "'")) {
                $value = $value.Substring(1, $value.Length - 2)
            }
        }
        $values[$name] = $value
    }

    return $values
}

function Get-AifixConfigValue {
    param(
        [Parameter(Mandatory = $true)]
        [hashtable]$EnvMap,
        [Parameter(Mandatory = $true)]
        [string]$Name,
        [string]$DefaultValue = ""
    )

    # The selected file is authoritative. Process variables are only a
    # fallback for values intentionally omitted from the file.
    if ($EnvMap.ContainsKey($Name)) {
        return [string]$EnvMap[$Name]
    }

    $processValue = [Environment]::GetEnvironmentVariable($Name)
    if (-not [string]::IsNullOrWhiteSpace($processValue)) {
        return $processValue
    }

    return $DefaultValue
}

function Set-AifixProcessEnvFromMap {
    param(
        [Parameter(Mandatory = $true)]
        [hashtable]$EnvMap
    )

    foreach ($key in $EnvMap.Keys) {
        [Environment]::SetEnvironmentVariable($key, [string]$EnvMap[$key], "Process")
    }
}

function Get-AifixProviderSummary {
    param(
        [Parameter(Mandatory = $true)]
        [hashtable]$EnvMap
    )

    $providerNames = @(
        "AIFIX_AI_DEFAULT_PROVIDER",
        "AIFIX_AI_CHAT_PROVIDER",
        "AIFIX_AI_EMBEDDING_PROVIDER",
        "AIFIX_AI_VISION_PROVIDER",
        "AIFIX_AI_OCR_PROVIDER",
        "AIFIX_AI_OCR_FALLBACK_PROVIDER",
        "AIFIX_AI_IMAGE_DESCRIPTION_PROVIDER",
        "AIFIX_AI_IMAGE_EDIT_PROVIDER",
        "AIFIX_AI_RERANK_PROVIDER",
        "AIFIX_AI_VISUAL_EMBEDDING_PROVIDER"
    )

    $summary = foreach ($name in $providerNames) {
        $value = Get-AifixConfigValue -EnvMap $EnvMap -Name $name -DefaultValue "MISSING"
        "$name=$value"
    }
    return ($summary -join ", ")
}

function Assert-AifixProviderConfig {
    param(
        [Parameter(Mandatory = $true)]
        [hashtable]$EnvMap
    )

    $providerNames = @(
        "AIFIX_AI_DEFAULT_PROVIDER",
        "AIFIX_AI_CHAT_PROVIDER",
        "AIFIX_AI_EMBEDDING_PROVIDER",
        "AIFIX_AI_VISION_PROVIDER",
        "AIFIX_AI_OCR_PROVIDER",
        "AIFIX_AI_OCR_FALLBACK_PROVIDER",
        "AIFIX_AI_IMAGE_DESCRIPTION_PROVIDER",
        "AIFIX_AI_IMAGE_EDIT_PROVIDER",
        "AIFIX_AI_RERANK_PROVIDER",
        "AIFIX_AI_VISUAL_EMBEDDING_PROVIDER"
    )

    $missing = @($providerNames | Where-Object {
        -not $EnvMap.ContainsKey($_) -or [string]::IsNullOrWhiteSpace([string]$EnvMap[$_])
    })
    if ($missing.Count -gt 0) {
        throw "Missing explicit AI provider configuration: $($missing -join ', ')"
    }

    $allowedProviders = @{
        AIFIX_AI_DEFAULT_PROVIDER = @("qwen", "openai-compatible", "mimo")
        AIFIX_AI_CHAT_PROVIDER = @("qwen", "openai-compatible", "mimo")
        AIFIX_AI_EMBEDDING_PROVIDER = @("qwen", "openai-compatible", "mimo", "local", "local-hash")
        AIFIX_AI_VISION_PROVIDER = @("qwen", "openai-compatible", "mimo")
        AIFIX_AI_OCR_PROVIDER = @("qwen", "baidu", "baidu-ocr", "ocrspace", "ocr-space", "local-http", "local-ocr", "tesseract", "none")
        AIFIX_AI_OCR_FALLBACK_PROVIDER = @("qwen", "baidu", "baidu-ocr", "ocrspace", "ocr-space", "local-http", "local-ocr", "tesseract", "none")
        AIFIX_AI_IMAGE_DESCRIPTION_PROVIDER = @("qwen", "openai-compatible", "mimo", "none")
        AIFIX_AI_IMAGE_EDIT_PROVIDER = @("qwen", "openai-compatible", "mimo", "none")
        AIFIX_AI_RERANK_PROVIDER = @("qwen", "local", "local-lexical", "local-http", "local-rerank", "llama", "none")
        AIFIX_AI_VISUAL_EMBEDDING_PROVIDER = @("none", "local-http", "dashscope")
    }
    foreach ($name in $providerNames) {
        $value = [string]$EnvMap[$name]
        if (-not ($allowedProviders[$name] -contains $value)) {
            throw "Unsupported value for ${name}: $value. Allowed values: $($allowedProviders[$name] -join ', ')"
        }
    }

    $providers = @($providerNames | ForEach-Object { [string]$EnvMap[$_] })
    if ($providers -contains "qwen" -and [string]::IsNullOrWhiteSpace((Get-AifixConfigValue -EnvMap $EnvMap -Name "DASHSCOPE_API_KEY"))) {
        throw "DASHSCOPE_API_KEY is required because a Qwen provider is explicitly selected."
    }
    if ($providers -contains "openai-compatible" -and [string]::IsNullOrWhiteSpace((Get-AifixConfigValue -EnvMap $EnvMap -Name "OPENAI_API_KEY"))) {
        throw "OPENAI_API_KEY is required because an openai-compatible provider is explicitly selected."
    }

    $endpointChecks = @(
        @{ Provider = "AIFIX_AI_RERANK_PROVIDER"; Endpoint = "AIFIX_AI_RERANK_BASE_URL"; Values = @("local-http", "local-rerank", "llama") },
        @{ Provider = "AIFIX_AI_VISUAL_EMBEDDING_PROVIDER"; Endpoint = "VISUAL_EMBEDDING_BASE_URL"; Values = @("local-http", "dashscope") },
        @{ Provider = "AIFIX_AI_OCR_PROVIDER"; Endpoint = "AIFIX_AI_OCR_BASE_URL"; Values = @("local-http", "local-ocr", "tesseract") }
    )
    foreach ($check in $endpointChecks) {
        $selected = [string]$EnvMap[$check.Provider]
        if ($check.Values -contains $selected -and [string]::IsNullOrWhiteSpace((Get-AifixConfigValue -EnvMap $EnvMap -Name $check.Endpoint))) {
            throw "$($check.Endpoint) is required when $($check.Provider)=$selected."
        }
    }
}
