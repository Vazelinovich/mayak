<#
.SYNOPSIS
    Читает ответы, которые пришли с телефона в канал «Маяка».

.EXAMPLE
    .\mayak-replies.ps1 -Code 7q2f9c
    .\mayak-replies.ps1 -Code 7q2f9c -All
#>
param(
    [Parameter(Mandatory = $true)][string]$Code,
    [switch]$All,
    [string]$Server = 'https://ntfy.sh'
)

$ErrorActionPreference = 'Stop'

$clean = ($Code.Trim().ToLowerInvariant() -replace '[^a-z0-9-]', '')
if (-not $clean.StartsWith('mayak-')) { $clean = "mayak-$clean" }
$topic = "$clean-reply"

$stateDir = Join-Path $env:APPDATA 'mayak'
if (-not (Test-Path $stateDir)) { New-Item -ItemType Directory -Path $stateDir | Out-Null }
$statePath = Join-Path $stateDir "reply-$clean.txt"

$since = 0
if (-not $All -and (Test-Path $statePath)) {
    $raw = (Get-Content -LiteralPath $statePath -Raw).Trim()
    if ($raw -match '^\d+$') { $since = [int64]$raw }
}

$url = $Server.TrimEnd('/') + "/$topic/json?poll=1&since=" + $(if ($since -gt 0) { $since } else { 'all' })
$response = Invoke-WebRequest -Uri $url -TimeoutSec 25 -UseBasicParsing
$raw = $response.Content
if ($raw -is [byte[]]) { $raw = [System.Text.Encoding]::UTF8.GetString($raw) }
$lines = ([string]$raw) -split "`n"

$maxTime = $since
$count = 0
foreach ($line in $lines) {
    $line = $line.Trim()
    if ($line -eq '') { continue }
    try { $item = $line | ConvertFrom-Json } catch { continue }
    if ($item.event -ne 'message') { continue }
    if ($item.time -gt $maxTime) { $maxTime = $item.time }
    if (-not $All -and $item.time -le $since) { continue }
    $time = [DateTimeOffset]::FromUnixTimeSeconds([int64]$item.time).LocalDateTime.ToString('dd.MM HH:mm:ss')
    Write-Output "$time  $($item.message)"
    $count++
}

if ($maxTime -gt $since) { Set-Content -LiteralPath $statePath -Value $maxTime -Encoding ASCII }

if ($count -eq 0) {
    Write-Output 'новых ответов нет'
}
