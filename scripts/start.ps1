<#
.SYNOPSIS
    Demarre la stack du TP 30 : Jenkins + proxy Docker + ngrok.

.EXAMPLE
    .\scripts\start.ps1                       # avec ngrok (NGROK_AUTHTOKEN dans .env)
    .\scripts\start.ps1 -NoNgrok              # Jenkins seulement
    .\scripts\start.ps1 -RepoUrl "file:///C:/dev/tp30-cicd"
#>
[CmdletBinding()]
param(
    [switch]$NoNgrok,
    [switch]$Rebuild,
    [string]$RepoUrl,
    [string]$NgrokToken
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (-not (Test-Path '.env') -and (Test-Path '.env.example')) {
    Copy-Item '.env.example' '.env'
    Write-Host "[TP30] .env cree a partir de .env.example : renseignez NGROK_AUTHTOKEN." -ForegroundColor Yellow
}

# URL du depot cloneable depuis le conteneur Jenkins
if (-not $RepoUrl) {
    $RepoUrl = "file:///$($root -replace '\\','/')"
}
$env:TP30_REPO_URL = $RepoUrl

if ($NgrokToken) { $env:NGROK_AUTHTOKEN = $NgrokToken }
$services = @('docker-proxy', 'jenkins')
if (-not $NoNgrok) { $services += 'ngrok' }

$upArgs = @('compose', 'up', '-d')
if ($Rebuild) { $upArgs += '--build' }
$upArgs += $services

Write-Host "[TP30] docker $($upArgs -join ' ')" -ForegroundColor Cyan
& docker @upArgs

Write-Host "[TP30] Attente de Jenkins..." -ForegroundColor Cyan
$ready = $false
for ($i = 0; $i -lt 90; $i++) {
    $code = (& curl.exe -s -o NUL -w '%{http_code}' http://localhost:8081/login) 2>$null
    if ($code -eq '200') { $ready = $true; break }
    Start-Sleep -Seconds 2
}

if ($ready) {
    Write-Host "[TP30] Jenkins pret : http://localhost:8081  (admin / admin)" -ForegroundColor Green
} else {
    Write-Warning "Jenkins n'a pas repondu en 3 min. Verifiez : docker compose logs jenkins"
}

if (-not $NoNgrok) {
    Start-Sleep -Seconds 5
    $public = (& curl.exe -s http://localhost:4040/api/tunnels | ConvertFrom-Json).tunnels |
        Where-Object proto -eq 'https' | Select-Object -First 1 -ExpandProperty public_url
    if ($public) {
        Write-Host "[TP30] URL publique ngrok : $public" -ForegroundColor Green
        Write-Host "[TP30] Webhook GitHub  : $public/github-webhook/" -ForegroundColor Green
    } else {
        Write-Warning "Tunnel ngrok non disponible. Verifiez NGROK_AUTHTOKEN : docker compose logs ngrok"
    }
}
