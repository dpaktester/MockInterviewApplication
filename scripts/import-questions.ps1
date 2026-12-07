#!/usr/bin/env pwsh
<#
.SYNOPSIS
    Bulk-imports questions into Next Round Prep from a CSV or JSON file.

.DESCRIPTION
    Authenticates against the API, uploads the file to the bulk import
    endpoint and prints the per-row result, including duplicate detection and
    validation failures. The server validates every row; this script is a
    thin, scriptable client.

    Only administrators may import directly into the approved state.
    Candidate-authored imports enter the review workflow. The recruiter role
    cannot author or import questions.

.PARAMETER File
    Path to the CSV or JSON file to import. See question-bank/import-templates.

.PARAMETER BaseUrl
    API base URL. Defaults to http://localhost:8080.

.PARAMETER Email
    Account email used to authenticate.

.PARAMETER Password
    Account password. Prompted securely when omitted.

.PARAMETER DryRun
    Validate the file and report what would happen without persisting.

.EXAMPLE
    ./scripts/import-questions.ps1 -File question-bank/samples/java-core.json -Email admin@nextroundprep.dev
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$File,
    [string]$BaseUrl = 'http://localhost:8080',
    [Parameter(Mandatory = $true)][string]$Email,
    [SecureString]$Password,
    [switch]$DryRun
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

if (-not (Test-Path -LiteralPath $File)) {
    throw "Import file not found: $File"
}

$resolvedFile = (Resolve-Path -LiteralPath $File).Path
$extension = [System.IO.Path]::GetExtension($resolvedFile).ToLowerInvariant()
if ($extension -notin @('.csv', '.json')) {
    throw "Unsupported file type '$extension'. Use .csv or .json."
}

if (-not $Password) {
    $Password = Read-Host -AsSecureString "Password for $Email"
}
$plainPassword = [System.Net.NetworkCredential]::new('', $Password).Password

$baseUrl = $BaseUrl.TrimEnd('/')

Write-Host "Authenticating as $Email" -ForegroundColor Cyan
try {
    $loginResponse = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/v1/auth/login" `
        -ContentType 'application/json' `
        -Body (@{ email = $Email; password = $plainPassword } | ConvertTo-Json)
}
catch {
    throw "Authentication failed: $($_.Exception.Message)"
}
finally {
    $plainPassword = $null
}

$token = $loginResponse.accessToken
if (-not $token) { throw 'Login succeeded but no access token was returned.' }

$endpoint = "$baseUrl/api/v1/questions/import"
if ($DryRun) { $endpoint += '?dryRun=true' }

Write-Host "Uploading $([System.IO.Path]::GetFileName($resolvedFile))" -ForegroundColor Cyan
if ($DryRun) { Write-Host "  dry run - nothing will be persisted" -ForegroundColor Yellow }

try {
    $result = Invoke-RestMethod -Method Post -Uri $endpoint `
        -Headers @{ Authorization = "Bearer $token" } `
        -Form @{ file = Get-Item -LiteralPath $resolvedFile }
}
catch {
    $response = $_.Exception.Response
    if ($response) {
        $reader = New-Object System.IO.StreamReader($response.GetResponseStream())
        Write-Host $reader.ReadToEnd() -ForegroundColor Red
    }
    throw "Import request failed: $($_.Exception.Message)"
}

Write-Host ''
Write-Host "Import batch $($result.batchId)" -ForegroundColor Cyan
Write-Host "  total rows : $($result.totalRows)"
Write-Host "  imported   : $($result.importedCount)" -ForegroundColor Green
Write-Host "  duplicates : $($result.duplicateCount)" -ForegroundColor Yellow
Write-Host "  failed     : $($result.failedCount)" -ForegroundColor $(if ($result.failedCount -gt 0) { 'Red' } else { 'Green' })
Write-Host "  status     : $($result.status)"

if ($result.errors -and $result.errors.Count -gt 0) {
    Write-Host ''
    Write-Host "Row errors:" -ForegroundColor Red
    $result.errors | Select-Object -First 50 | ForEach-Object {
        Write-Host ("  row {0}: [{1}] {2}" -f $_.rowNumber, $_.errorCode, $_.message)
    }
    if ($result.errors.Count -gt 50) {
        Write-Host "  ... and $($result.errors.Count - 50) more. Fetch the full report at:"
        Write-Host "  GET $baseUrl/api/v1/questions/import/$($result.batchId)/errors"
    }
}

if ($result.failedCount -gt 0) { exit 1 }
