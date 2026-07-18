param(
    [string]$Version = "1.0.0",
    [switch]$SkipBuild,
    [switch]$SkipTests
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$releaseRoot = Join-Path $repoRoot "release"
$installName = "AIFix-V$Version-install"
$sourceName = "AIFix-V$Version-source"
$installRoot = Join-Path $releaseRoot $installName
$sourceRoot = Join-Path $releaseRoot $sourceName
$installZip = Join-Path $releaseRoot "$installName.zip"
$sourceZip = Join-Path $releaseRoot "$sourceName.zip"
$checksumFile = Join-Path $releaseRoot "CHECKSUMS.sha256"

function Assert-ChildPath {
    param([string]$Path, [string]$Parent)

    $fullPath = [System.IO.Path]::GetFullPath($Path)
    $fullParent = [System.IO.Path]::GetFullPath($Parent).TrimEnd([System.IO.Path]::DirectorySeparatorChar)
    if (-not $fullPath.StartsWith($fullParent + [System.IO.Path]::DirectorySeparatorChar, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing to modify path outside release directory: $fullPath"
    }
}

function Remove-GeneratedPath {
    param([string]$Path)

    Assert-ChildPath -Path $Path -Parent $releaseRoot
    if ([System.IO.Directory]::Exists($Path)) {
        [System.IO.Directory]::Delete($Path, $true)
    } elseif ([System.IO.File]::Exists($Path)) {
        [System.IO.File]::Delete($Path)
    }
}

function Invoke-Native {
    param([string]$FilePath, [string[]]$Arguments, [string]$WorkingDirectory)

    Push-Location $WorkingDirectory
    try {
        & $FilePath @Arguments
        if ($LASTEXITCODE -ne 0) {
            throw "$FilePath failed with exit code $LASTEXITCODE."
        }
    } finally {
        Pop-Location
    }
}

function Copy-TrackedSource {
    param([string]$Destination)

    $tracked = @(& git -c core.quotepath=false ls-files)
    if ($LASTEXITCODE -ne 0) {
        throw "git ls-files failed."
    }

    foreach ($relativePath in $tracked) {
        if ([string]::IsNullOrWhiteSpace($relativePath)) {
            continue
        }

        $normalized = $relativePath.Replace("/", [System.IO.Path]::DirectorySeparatorChar)
        if ($normalized -match "(^|[\\/])(release|node_modules|dist|target|del|\.tmp[^\\/]*|verification-screenshots|playwright-report|test-results|screenshots|logs)([\\/]|$)") {
            continue
        }
        if ($normalized -match "(^|[\\/])\.env\.local$" -or $normalized -match "\.(log|png|jpg|jpeg)$") {
            continue
        }

        $sourcePath = Join-Path $repoRoot $normalized
        if (-not (Test-Path -LiteralPath $sourcePath -PathType Leaf)) {
            continue
        }

        $destinationPath = Join-Path $Destination $normalized
        $parent = Split-Path -Parent $destinationPath
        [System.IO.Directory]::CreateDirectory($parent) | Out-Null
        Copy-Item -LiteralPath $sourcePath -Destination $destinationPath -Force
    }

    foreach ($directoryName in @("交付材料", "打包模板")) {
        $directoryPath = Join-Path $repoRoot $directoryName
        if (Test-Path -LiteralPath $directoryPath) {
            Copy-Item -LiteralPath $directoryPath -Destination $Destination -Recurse -Force
        }
    }

    $selfRelative = "tools\build-release.ps1"
    $selfDestination = Join-Path $Destination $selfRelative
    [System.IO.Directory]::CreateDirectory((Split-Path -Parent $selfDestination)) | Out-Null
    Copy-Item -LiteralPath $PSCommandPath -Destination $selfDestination -Force
}

function Test-ZipEntries {
    param([string]$Path)

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [System.IO.Compression.ZipFile]::OpenRead($Path)
    try {
        $badEntries = @($archive.Entries | Where-Object {
            $_.FullName -match "(^|[\\/])(\.env\.local|\.env|node_modules|target|dist|playwright-report|test-results|screenshots)([\\/]|$)" -or
            $_.FullName -match "\.log$"
        })
        if ($badEntries.Count -gt 0) {
            $names = $badEntries.FullName -join ", "
            throw "Excluded content found in archive ${Path}: $names"
        }
        return $archive.Entries.Count
    } finally {
        $archive.Dispose()
    }
}

[System.IO.Directory]::CreateDirectory($releaseRoot) | Out-Null
foreach ($path in @($installRoot, $sourceRoot, $installZip, $sourceZip, $checksumFile)) {
    Remove-GeneratedPath -Path $path
}

$backendRoot = Join-Path $repoRoot "backend"
$frontendRoot = Join-Path $repoRoot "frontend"
if (-not $SkipTests) {
    Invoke-Native -FilePath (Join-Path $backendRoot "mvnw.cmd") -Arguments @("test") -WorkingDirectory $backendRoot
}
if (-not $SkipBuild) {
    Invoke-Native -FilePath "npm" -Arguments @("run", "build") -WorkingDirectory $frontendRoot
    Invoke-Native -FilePath "npm" -Arguments @("run", "audit:entry") -WorkingDirectory $frontendRoot
    Invoke-Native -FilePath (Join-Path $backendRoot "mvnw.cmd") -Arguments @("-DskipTests", "package") -WorkingDirectory $backendRoot
}

$jarPath = Join-Path $backendRoot "target\Aifix-0.0.1-SNAPSHOT.jar"
$frontendDist = Join-Path $frontendRoot "dist"
if (-not (Test-Path -LiteralPath $jarPath -PathType Leaf)) {
    throw "Backend JAR is missing: $jarPath"
}
if (-not (Test-Path -LiteralPath (Join-Path $frontendDist "index.html") -PathType Leaf)) {
    throw "Frontend dist is missing: $frontendDist"
}

foreach ($directory in @(
    $installRoot,
    (Join-Path $installRoot "backend"),
    (Join-Path $installRoot "frontend"),
    (Join-Path $installRoot "nginx"),
    $sourceRoot
)) {
    [System.IO.Directory]::CreateDirectory($directory) | Out-Null
}

Copy-Item -LiteralPath $jarPath -Destination (Join-Path $installRoot "backend\aifix.jar")
Copy-Item -Path (Join-Path $frontendDist "*") -Destination (Join-Path $installRoot "frontend") -Recurse

$templateRoot = Join-Path $repoRoot "打包模板"
Get-ChildItem -Force -File $templateRoot | Copy-Item -Destination $installRoot -Force
Get-ChildItem -Force -File (Join-Path $templateRoot "nginx") | Copy-Item -Destination (Join-Path $installRoot "nginx") -Force
Copy-Item -LiteralPath (Join-Path $repoRoot "交付材料") -Destination $installRoot -Recurse -Force

Copy-TrackedSource -Destination $sourceRoot

Add-Type -AssemblyName System.IO.Compression.FileSystem
[System.IO.Compression.ZipFile]::CreateFromDirectory(
    $installRoot,
    $installZip,
    [System.IO.Compression.CompressionLevel]::Optimal,
    $true
)
[System.IO.Compression.ZipFile]::CreateFromDirectory(
    $sourceRoot,
    $sourceZip,
    [System.IO.Compression.CompressionLevel]::Optimal,
    $true
)

$installEntries = Test-ZipEntries -Path $installZip
$sourceEntries = Test-ZipEntries -Path $sourceZip
$githubLimit = 100MB
if ((Get-Item -LiteralPath $installZip).Length -ge $githubLimit) {
    throw "Install ZIP exceeds GitHub's 100 MiB file limit."
}

$checksumLines = foreach ($path in @($installZip, $sourceZip)) {
    $hash = Get-FileHash -Algorithm SHA256 -LiteralPath $path
    "{0}  {1}" -f $hash.Hash, (Split-Path -Leaf $path)
}
[System.IO.File]::WriteAllLines($checksumFile, $checksumLines, [System.Text.Encoding]::ASCII)

Write-Host ""
Write-Host "Release build completed."
Write-Host ("Install ZIP: {0:N2} MiB, {1} entries" -f ((Get-Item $installZip).Length / 1MB), $installEntries)
Write-Host ("Source ZIP:  {0:N2} MiB, {1} entries" -f ((Get-Item $sourceZip).Length / 1MB), $sourceEntries)
Get-Content -LiteralPath $checksumFile
