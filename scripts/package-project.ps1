#!/usr/bin/env pwsh
<#
.SYNOPSIS
    Creates the next-round-prep.zip distribution archive.

.DESCRIPTION
    Packages the complete source project -- source, configuration, migrations,
    seed data, scripts and documentation -- while excluding dependencies,
    build output, coverage reports and local secrets.

.PARAMETER OutputPath
    Destination archive path. Defaults to <repo root>/next-round-prep.zip.

.PARAMETER SkipVerify
    Skip the post-build verification pass.

.EXAMPLE
    ./scripts/package-project.ps1
#>
[CmdletBinding()]
param(
    [string]$OutputPath,
    [switch]$SkipVerify
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
if (-not $OutputPath) {
    $OutputPath = Join-Path $repoRoot 'next-round-prep.zip'
}

# Directory names excluded anywhere in the tree.
$excludedDirectories = @(
    'node_modules', 'target', 'dist', 'build', 'coverage', '.git', '.idea',
    '.vscode', '.gradle', '.mvn', 'test-results', 'playwright-report',
    'blob-report', '.vite', '.turbo', '.nyc_output', '__pycache__'
)

# File patterns excluded anywhere in the tree. Note that .env.example files
# are deliberately kept: they are the configuration contract, not secrets.
$excludedFilePatterns = @(
    '*.class', '*.jar', '*.war', '*.log', '*.tmp', '*.swp',
    '.DS_Store', 'Thumbs.db', 'next-round-prep.zip', '*.tsbuildinfo'
)

function Test-Excluded {
    param([System.IO.FileInfo]$File)

    $relative = $File.FullName.Substring($repoRoot.Length).TrimStart('\', '/')
    $segments = $relative -split '[\\/]'

    # Exclude by directory segment.
    foreach ($segment in $segments[0..($segments.Length - 2)]) {
        if ($excludedDirectories -contains $segment) { return $true }
    }

    # Keep every *.env.example; drop any other dotenv file.
    if ($File.Name -like '*.env*' -and $File.Name -notlike '*.env.example') {
        return $true
    }

    foreach ($pattern in $excludedFilePatterns) {
        if ($File.Name -like $pattern) { return $true }
    }

    return $false
}

Write-Host "Packaging Next Round Prep" -ForegroundColor Cyan
Write-Host "  source : $repoRoot"
Write-Host "  archive: $OutputPath"

$staging = Join-Path ([System.IO.Path]::GetTempPath()) ("nrp-package-" + [guid]::NewGuid().ToString('N'))
$stagingRoot = Join-Path $staging 'next-round-prep'
New-Item -ItemType Directory -Path $stagingRoot -Force | Out-Null

try {
    $copied = 0
    Get-ChildItem -Path $repoRoot -Recurse -File -Force | ForEach-Object {
        if (Test-Excluded -File $_) { return }

        $relative = $_.FullName.Substring($repoRoot.Length).TrimStart('\', '/')
        $destination = Join-Path $stagingRoot $relative
        $destinationDir = Split-Path -Parent $destination
        if (-not (Test-Path $destinationDir)) {
            New-Item -ItemType Directory -Path $destinationDir -Force | Out-Null
        }
        Copy-Item -LiteralPath $_.FullName -Destination $destination -Force
        $script:copied++
    }

    Write-Host "  staged $copied file(s)"

    # Fail loudly rather than shipping a stale archive.
    if (Test-Path $OutputPath) { Remove-Item -LiteralPath $OutputPath -Force }

    # Compress-Archive opens every staged file with a share mode that an
    # on-access virus scanner can lose a race with, which fails the whole
    # archive over one transiently locked file. ZipFile reads the tree in one
    # pass and is also several times faster on a few hundred files.
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::CreateFromDirectory(
        $stagingRoot, $OutputPath, [System.IO.Compression.CompressionLevel]::Optimal, $false)

    if (-not (Test-Path $OutputPath)) {
        throw "Archive was not created at $OutputPath"
    }

    $sizeMb = [math]::Round((Get-Item $OutputPath).Length / 1MB, 2)
    Write-Host "  created $OutputPath ($sizeMb MB)" -ForegroundColor Green

    if (-not $SkipVerify) {
        Write-Host "Verifying archive contents" -ForegroundColor Cyan
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        $zip = [System.IO.Compression.ZipFile]::OpenRead($OutputPath)
        try {
            $entries = $zip.Entries | ForEach-Object { $_.FullName -replace '\\', '/' }

            $required = @(
                'README.md',
                'LICENSE',
                '.env.example',
                'docker-compose.yml',
                'backend/pom.xml',
                'backend/Dockerfile',
                'frontend/package.json',
                'frontend/Dockerfile',
                'backend/src/main/resources/db/migration/V1__extensions_and_identity.sql',
                'scripts/package-project.ps1'
            )

            $missing = $required | Where-Object { $entries -notcontains $_ }
            if ($missing) {
                throw "Archive is missing required entries:`n  " + ($missing -join "`n  ")
            }

            $forbidden = $entries | Where-Object {
                $_ -match '(^|/)node_modules/' -or
                $_ -match '(^|/)target/' -or
                $_ -match '(^|/)dist/' -or
                $_ -match '(^|/)\.git/' -or
                ($_ -match '(^|/)\.env$')
            }
            if ($forbidden) {
                throw "Archive contains excluded entries:`n  " + (($forbidden | Select-Object -First 10) -join "`n  ")
            }

            Write-Host "  $($entries.Count) entries, all required files present, no excluded paths" -ForegroundColor Green
        }
        finally {
            $zip.Dispose()
        }
    }

    Write-Host "Done." -ForegroundColor Green
}
finally {
    if (Test-Path $staging) {
        Remove-Item -LiteralPath $staging -Recurse -Force -ErrorAction SilentlyContinue
    }
}
