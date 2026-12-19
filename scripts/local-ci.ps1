<#
.SYNOPSIS
    Rejoue le pipeline "en local", sur le poste hote (sans Jenkins).
    Utile pour valider la chaine : tests -> jar -> image -> conteneur -> smoke test.
#>
[CmdletBinding()]
param(
    [string]$JdkHome,
    [int]$Port = 18080
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

# JDK 17+ requis par Spring Boot 3
if (-not $JdkHome) {
    $candidate = Get-ChildItem 'C:\Program Files\Java' -Directory -ErrorAction SilentlyContinue |
        Where-Object Name -Match 'jdk-(17|21|23|25)|jdk1[7-9]' |
        Sort-Object Name -Descending | Select-Object -First 1
    if ($candidate) { $JdkHome = $candidate.FullName }
}
if ($JdkHome) {
    $env:JAVA_HOME = $JdkHome
    $env:PATH = "$JdkHome\bin;$env:PATH"
}
Write-Host "[local-ci] JAVA_HOME=$env:JAVA_HOME" -ForegroundColor Cyan

$build = (git -C $root rev-parse --short HEAD 2>$null)
if (-not $build) { $build = 'local' }

Write-Host '[local-ci] 1/4 Tests Maven + couverture' -ForegroundColor Cyan
& mvn -B -ntp -f app/pom.xml clean verify

Write-Host '[local-ci] 2/4 Image Docker' -ForegroundColor Cyan
& docker build --build-arg "APP_BUILD=$build" -t tp30-cicd-service:local app

Write-Host '[local-ci] 3/4 Demarrage du conteneur' -ForegroundColor Cyan
& docker rm -f tp30-local-ci 2>$null | Out-Null
& docker run -d --name tp30-local-ci -p "${Port}:8080" tp30-cicd-service:local | Out-Null

Write-Host '[local-ci] 4/4 Smoke test' -ForegroundColor Cyan
$up = $false
for ($i = 0; $i -lt 40; $i++) {
    if ((& curl.exe -s -o NUL -w '%{http_code}' "http://localhost:$Port/actuator/health") -eq '200') { $up = $true; break }
    Start-Sleep -Seconds 2
}
& docker rm -f tp30-local-ci | Out-Null

if (-not $up) { throw "L'application n'est pas devenue UP sur le port $Port" }
Write-Host "[local-ci] OK : image tp30-cicd-service:local validee (build=$build)" -ForegroundColor Green
