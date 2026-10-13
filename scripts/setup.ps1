#!/usr/bin/env pwsh
<#
.SYNOPSIS
    Prepares a local development environment for Next Round Prep.

.DESCRIPTION
    Verifies required tooling, creates .env from .env.example with a generated
    JWT secret, installs frontend dependencies and resolves backend
    dependencies. Does not start any service.

.PARAMETER SkipInstall
    Verify prerequisites and write .env, but skip dependency installation.

.EXAMPLE
    ./scripts/setup.ps1
#>
[CmdletBinding()]
param(
    [switch]$SkipInstall
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$issues = @()

function Test-Tool {
    param([string]$Name, [string]$Command, [string]$Hint)

    $resolved = Get-Command $Command -ErrorAction SilentlyContinue
    if ($resolved) {
        Write-Host "  [ok]   $Name" -ForegroundColor Green
        return $true
    }
    Write-Host "  [miss] $Name - $Hint" -ForegroundColor Yellow
    $script:issues += "$Name is not available: $Hint"
    return $false
}

Write-Host "Checking prerequisites" -ForegroundColor Cyan
$hasJava  = Test-Tool -Name 'Java 21'      -Command 'java' -Hint 'install JDK 21 and put it on PATH'
$hasMaven = Test-Tool -Name 'Maven 3.9+'   -Command 'mvn'  -Hint 'install Apache Maven 3.9 or newer'
$hasNode  = Test-Tool -Name 'Node 20.19+'  -Command 'node' -Hint 'install Node.js 20.19 or newer'
Test-Tool -Name 'Docker' -Command 'docker' -Hint 'optional, required only for the Compose stack' | Out-Null

if ($hasJava) {
    $javaVersion = (& java -version 2>&1 | Select-Object -First 1)
    Write-Host "         $javaVersion"
    if ($javaVersion -notmatch '"(2[1-9]|[3-9][0-9])') {
        $issues += "Java 21 or newer is required. JAVA_HOME currently resolves to: $javaVersion"
    }
}

if ($hasNode) {
    $nodeVersion = (& node -v).TrimStart('v')
    Write-Host "         node $nodeVersion"
    $major = [int]($nodeVersion -split '\.')[0]
    if ($major -lt 20) {
        $issues += "Node 20.19 or newer is required. Found $nodeVersion."
    }
}

# --- .env -----------------------------------------------------------------
$envPath = Join-Path $repoRoot '.env'
$envExamplePath = Join-Path $repoRoot '.env.example'

if (Test-Path $envPath) {
    Write-Host "Existing .env left untouched" -ForegroundColor Cyan
}
else {
    Write-Host "Creating .env from .env.example" -ForegroundColor Cyan

    # 48 random bytes -> base64, comfortably above the 32-character minimum.
    $bytes = New-Object byte[] 48
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $secret = [Convert]::ToBase64String($bytes)

    $content = Get-Content -LiteralPath $envExamplePath -Raw
    $content = $content -replace '(?m)^NRP_JWT_SECRET=.*$', "NRP_JWT_SECRET=$secret"
    Set-Content -LiteralPath $envPath -Value $content -NoNewline
    Write-Host "  wrote .env with a freshly generated NRP_JWT_SECRET" -ForegroundColor Green
    Write-Host "  .env is git-ignored. Never commit it." -ForegroundColor Yellow
}

# --- dependencies ---------------------------------------------------------
if (-not $SkipInstall) {
    if ($hasNode) {
        Write-Host "Installing frontend dependencies" -ForegroundColor Cyan
        Push-Location (Join-Path $repoRoot 'frontend')
        try { & npm install --no-fund --no-audit }
        finally { Pop-Location }
    }

    if ($hasMaven) {
        Write-Host "Resolving backend dependencies" -ForegroundColor Cyan
        Push-Location (Join-Path $repoRoot 'backend')
        try { & mvn -B -ntp dependency:go-offline }
        finally { Pop-Location }
    }
}

# --- summary --------------------------------------------------------------
Write-Host ''
if ($issues.Count -gt 0) {
    Write-Host "Setup finished with issues:" -ForegroundColor Yellow
    $issues | ForEach-Object { Write-Host "  - $_" -ForegroundColor Yellow }
}
else {
    Write-Host "Setup complete." -ForegroundColor Green
}

Write-Host ''
Write-Host "Next steps:"
Write-Host "  docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build"
Write-Host "  or run the backend and frontend separately - see README.md"
