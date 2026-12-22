<#
.SYNOPSIS
    Пишет в канал «Маяка»: сообщение придёт уведомлением на телефон.

.DESCRIPTION
    Один скрипт на все случаи: обычное сообщение, вопрос, ошибка и служебная
    строка «сколько осталось контекста». Канал получается из кода маяка:
    код «7q2f9c» превращается в канал «mayak-7q2f9c».

.EXAMPLE
    .\mayak.ps1 -Code 7q2f9c -Text "Собрал каркас проекта" -Title "Готово"

.EXAMPLE
    .\mayak.ps1 -Code 7q2f9c -Kind question -Text "Нужен ли отчёт в Word?"

.EXAMPLE
    .\mayak.ps1 -Code 7q2f9c -Kind error -Text "Сборка упала: CS0246"

.EXAMPLE
    .\mayak.ps1 -Code 7q2f9c -Context 38
#>
param(
    [Parameter(Mandatory = $true)][string]$Code,
    [string]$Text = "",
    [string]$Title = "",
    [ValidateSet('message', 'question', 'error', 'status')][string]$Kind = 'message',
    [int]$Priority = 0,
    [ValidateRange(0, 100)][int]$Context = -1,
    [string]$Server = 'https://ntfy.sh',
    [switch]$Quiet
)

$ErrorActionPreference = 'Stop'

function Get-Topic([string]$code) {
    $clean = ($code.Trim().ToLowerInvariant() -replace '[^a-z0-9-]', '')
    if ([string]::IsNullOrEmpty($clean)) { $clean = 'mayak' }
    if (-not $clean.StartsWith('mayak-')) { $clean = "mayak-$clean" }
    return $clean
}

function Send-Mayak {
    param(
        [string]$Topic,
        [string]$Title,
        [string]$Message,
        [int]$Priority,
        [string[]]$Tags
    )

    $payload = @{
        topic    = $Topic
        title    = $Title
        message  = $Message
        priority = $Priority
        tags     = $Tags
    } | ConvertTo-Json -Depth 4

    $body = [System.Text.Encoding]::UTF8.GetBytes($payload)
    $uri = $Server.TrimEnd('/') + '/'
    $response = Invoke-WebRequest -Uri $uri -Method Post -ContentType 'application/json; charset=utf-8' `
        -Body $body -TimeoutSec 20 -UseBasicParsing

    if (-not $Quiet) {
        Write-Output "  → $Topic  ($($Message.Substring(0, [Math]::Min(60, $Message.Length))))  HTTP $($response.StatusCode)"
    }
}

$topic = Get-Topic $Code

if ($Context -ge 0) {
    Send-Mayak -Topic $topic -Title 'Контекст' -Message "$Context%" -Priority 1 -Tags @('ctx')
    if ($Text -eq '') {
        exit 0
    }
}

if ($Text -eq '') {
    if ($Context -lt 0) {
        Write-Error 'Нужен -Text (сообщение) или -Context (остаток контекста в процентах)'
        exit 2
    }
    exit 0
}

switch ($Kind) {
    'question' {
        if (-not $Title) { $Title = 'Вопрос от агента' }
        if ($Priority -le 0) { $Priority = 5 }
        $tags = @('question', 'warning')
    }
    'error' {
        if (-not $Title) { $Title = 'Ошибка' }
        if ($Priority -le 0) { $Priority = 5 }
        $tags = @('rotating_light')
    }
    'status' {
        if (-not $Title) { $Title = 'Статус проекта' }
        if ($Priority -le 0) { $Priority = 2 }
        $tags = @('robot')
    }
    default {
        if (-not $Title) { $Title = 'Сообщение от агента' }
        if ($Priority -le 0) { $Priority = 3 }
        $tags = @('robot')
    }
}

Send-Mayak -Topic $topic -Title $Title -Message $Text -Priority $Priority -Tags $tags
exit 0
