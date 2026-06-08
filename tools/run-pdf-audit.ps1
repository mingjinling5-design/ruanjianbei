param(
    [Parameter(Mandatory = $true)]
    [string] $PdfPath,

    [string[]] $Keywords = @()
)

$ErrorActionPreference = "Stop"

$repoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
$toolSource = Join-Path $repoRoot "tools\PdfAuditTool.java"
$toolOut = Join-Path ([IO.Path]::GetTempPath()) ("aifix-pdf-audit-" + [Guid]::NewGuid().ToString("N"))
$m2 = Join-Path $env:USERPROFILE ".m2\repository"
$classpathItems = @(
    (Join-Path $m2 "org\apache\pdfbox\pdfbox\3.0.7\pdfbox-3.0.7.jar"),
    (Join-Path $m2 "org\apache\pdfbox\fontbox\3.0.7\fontbox-3.0.7.jar"),
    (Join-Path $m2 "org\apache\pdfbox\pdfbox-io\3.0.7\pdfbox-io-3.0.7.jar"),
    (Join-Path $m2 "commons-logging\commons-logging\1.3.6\commons-logging-1.3.6.jar")
)

foreach ($item in $classpathItems) {
    if (!(Test-Path $item)) {
        throw "Missing dependency: $item. Run backend Maven compile first."
    }
}

try {
    New-Item -ItemType Directory -Force $toolOut | Out-Null
    $classpath = $classpathItems -join [IO.Path]::PathSeparator

    $javac = (Get-Command javac).Source
    $java = Join-Path (Split-Path $javac -Parent) "java.exe"
    if (!(Test-Path $java)) {
        $java = (Get-Command java).Source
    }

    & $javac -encoding UTF-8 -cp $classpath -d $toolOut $toolSource
    & $java -cp "$toolOut$([IO.Path]::PathSeparator)$classpath" PdfAuditTool $PdfPath @Keywords
} finally {
    if (Test-Path $toolOut) {
        Remove-Item -LiteralPath $toolOut -Recurse -Force
    }
}
